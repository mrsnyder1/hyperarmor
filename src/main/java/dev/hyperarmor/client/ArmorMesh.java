package dev.hyperarmor.client;

import com.radiance.client.proxy.world.EntityProxy;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.lwjgl.system.MemoryUtil;

/** Hands a bone's geometry to Radiance: one prebuilt mesh per bone, uploaded once, posed every frame. */
final class ArmorMesh {
    static final int STRIDE = 64, ENTITY_PBR_TRIANGLE = 12, MARKER = 0xCA520000, KIND_TRIM = 2, DRY = 32, HAS_COLOR = 64, HAS_DETAIL = 128;
    private static final MethodHandle UPDATE, RELEASE;

    static {
        try {
            Method update = EntityProxy.class.getDeclaredMethod("updatePrebuiltGeometryNative", int.class, int.class, int[].class, ByteBuffer[].class);
            Method release = EntityProxy.class.getDeclaredMethod("releasePrebuiltGeometryNative", int.class);
            update.setAccessible(true);
            release.setAccessible(true);
            UPDATE = MethodHandles.lookup().unreflect(update);
            RELEASE = MethodHandles.lookup().unreflect(release);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private ArmorMesh() {}

    /** Quads to a portion: taking one over costs a few milliseconds. */
    private static final int PORTION = 24_000;

    /** The bone as Radiance wants it, in portions, given each group's two texture ids. Any thread may do this. */
    static ByteBuffer[][] lay(ArmorModel.Bone bone, int[][] ids) {
        java.util.List<ByteBuffer[]> portions = new java.util.ArrayList<>();
        java.util.List<ByteBuffer> now = new java.util.ArrayList<>();
        int room = PORTION;
        for (int g = 0; g < ids.length; g++) for (int from = 0, all = bone.groups()[g].quads(); from < all;) {
            int count = Math.min(all - from, room);
            now.add(expand(bone.groups()[g], from, count, bone.mirrored(), ids[g][0], ids[g][1]));
            from += count;
            room -= count;
            if (room > 0) continue;
            portions.add(now.toArray(ByteBuffer[]::new));
            now.clear();
            room = PORTION;
        }
        if (!now.isEmpty()) portions.add(now.toArray(ByteBuffer[]::new));
        return portions.toArray(ByteBuffer[][]::new);
    }

    /** Room for quads that change every frame; never none at all, for Radiance refuses an empty mesh and the game goes down with it. */
    static ByteBuffer quads(int count) { return MemoryUtil.memCalloc(Math.max(count, 1) * 4 * STRIDE).order(ByteOrder.nativeOrder()); }

    static void vertex(ByteBuffer b, int i, float x, float y, float z, float nx, float ny, float nz, float u, float v, int roughMetal, int texture, int detail, int kind) {
        int o = i * STRIDE;
        if (!Float.isFinite(x + y + z)) x = y = z = 0;      // Radiance refuses the whole mesh, and with it the game, for one such point
        b.putFloat(o, x).putFloat(o + 4, y).putFloat(o + 8, z).putInt(o + 12, ArmorModel.pack(nx, ny, nz)).putFloat(o + 16, u).putFloat(o + 20, v).putInt(o + 24, 0xffffffff);
        b.putInt(o + 32, detail).putInt(o + 36, roughMetal).putInt(o + 40, texture).putInt(o + 44, MARKER | kind | DRY | (texture != 0 ? HAS_COLOR : 0) | (detail != 0 ? HAS_DETAIL : 0)).putInt(o + 60, 1 | 16);
    }

    /** The same in a plain colour. */
    static void tinted(ByteBuffer b, int i, float x, float y, float z, float nx, float ny, float nz, int kind, int colour, int roughMetal) {
        vertex(b, i, x, y, z, nx, ny, nz, 0, 0, roughMetal, 0, 0, kind);
        b.putInt(i * STRIDE + 24, colour);
    }

    /** Builds a mesh, or replaces the one with the given handle. Frees the buffers. */
    static int update(int handle, ByteBuffer[] buffers) {
        try {
            return refresh(handle, buffers);
        } finally {
            for (ByteBuffer b : buffers) if (b != null) MemoryUtil.memFree(b);
        }
    }

    /** The same, but the buffers stay the caller's. */
    static int refresh(int handle, ByteBuffer[] buffers) {
        int[] types = new int[buffers.length];
        java.util.Arrays.fill(types, 1);
        try {
            return (int) UPDATE.invokeExact(handle, ENTITY_PBR_TRIANGLE, types, buffers);
        } catch (Throwable t) {
            throw new IllegalStateException("Radiance rejected the armour mesh", t);
        }
    }

    /** Radiance's EntityPBRVertex, four per quad. The fields after the marker are read by the pack's scene/materials/car.glsl. */
    private static ByteBuffer expand(ArmorModel.Group g, int from, int quads, boolean mirrored, int texture, int detail) {
        int color = g.color(), roughMetal = g.roughMetal();
        int kind = MARKER | (g.kind() == 0 ? KIND_TRIM : g.kind()) | DRY | (texture != 0 ? HAS_COLOR : 0) | (detail != 0 ? HAS_DETAIL : 0);
        ByteBuffer b = MemoryUtil.memCalloc(quads * 4 * STRIDE).order(ByteOrder.nativeOrder());
        for (int i = 0, o = 0; i < quads * 4; i++, o += STRIDE) {
            // a mirror image turns the winding round
            int c = from * 4 + (mirrored ? i ^ 3 : i), v = g.index(c);
            b.putFloat(o, mirrored ? -g.x(v) : g.x(v)).putFloat(o + 4, g.y(v)).putFloat(o + 8, g.z(v));
            b.putInt(o + 12, mirrored ? ArmorModel.mirrorNormal(g.normal(c)) : g.normal(c));
            b.putFloat(o + 16, g.u(v)).putFloat(o + 20, g.v(v)).putInt(o + 24, color).putInt(o + 32, detail).putInt(o + 36, roughMetal);
            b.putInt(o + 40, texture).putInt(o + 44, kind).putInt(o + 60, 1 | 16);
        }
        return b;
    }

    static void release(int handle) {
        try {
            RELEASE.invokeExact(handle);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    static int texture(String name) { return Wardrobe.texture(name); }
}
