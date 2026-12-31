package dev.hyperarmor.client;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;

/** The ground torn open by an execution: glowing cracks that creep outwards from the sword, flare when they burst, and close again. Real geometry, so they light what stands over them. */
final class Cracks {
    static final int EMBER = 10, TRIM = 2, RED = 0xFF0306FF, BLACK = 0xFF040303;       // colours as the vertices want them: red in the lowest byte
    static final int SOOT = 0x00003B33, HOT = 0x00003266;     // half floats: roughness .9 and .2, no metal
    /** Seconds until the cracks have grown out, until they burst, and until they have closed. */
    private static final float GROWN = .75f, BURST = .80f, GONE = 3.4f;
    private static final Map<Integer, Cracks> ALL = new HashMap<>();

    /** A piece of a crack, relative to the middle: ends, how far from the sword along the crack each lies (0-1), half width. */
    private record Piece(float x0, float y0, float z0, float x1, float y1, float z1, float a, float b, float w0, float w1) {}
    /** Where light shoots up when the ground opens. */
    private record Thorn(float x, float y, float z, float tall, float turn, float late) {}

    final Vec3d at;
    final int owner;
    private final long start;
    private final List<Piece> pieces = new ArrayList<>();
    private final List<Thorn> thorns = new ArrayList<>();
    private int handle = -1;

    private Cracks(LivingEntity e, long start) {
        owner = e.getId();
        this.start = start;
        at = e.getPos().add(Vec3d.fromPolar(0, e.getYaw()).multiply(.55 * HyperarmorClient.size(e)));
        Random r = Random.create(start);
        float turn = r.nextFloat() * MathHelper.TAU;
        for (int i = 0; i < 9; i++) grow((ClientWorld) e.getWorld(), r, 0, 0, turn + (i + r.nextFloat() * .55f) * MathHelper.TAU / 9, 0, 3.7f + r.nextFloat() * 1.3f, .021f, 0);
    }

    /** One crack: it wanders, forks, and ends at a wall or an edge. */
    private void grow(ClientWorld world, Random r, float x, float z, float way, float from, float length, float wide, int depth) {
        float gone = 0, y = ground(world, x, z, 0);
        if (Float.isNaN(y)) return;
        float total = from + length, bend = way;
        while (gone < length) {
            float step = Math.min(.13f + r.nextFloat() * .17f, length - gone + .01f);
            bend = way + (bend - way) * .45f + (r.nextFloat() - .5f) * 1.15f;
            float nx = x + MathHelper.sin(bend) * step, nz = z + MathHelper.cos(bend) * step, ny = ground(world, nx, nz, y);
            if (Float.isNaN(ny) || Math.abs(ny - y) > .55f) return;
            float w0 = wide * (1 - gone / length), w1 = wide * Math.max(1 - (gone + step) / length, 0);
            pieces.add(new Piece(x, y, z, nx, ny, nz, (from + gone) / 5, (from + gone + step) / 5, w0 * (.75f + r.nextFloat() * .5f) + .0015f, w1 + .0012f));
            if (depth == 0 && r.nextFloat() < .34f || depth == 1 && r.nextFloat() < .10f) thorns.add(new Thorn(nx, ny, nz, .45f + r.nextFloat() * 1.05f, r.nextFloat() * MathHelper.PI, r.nextFloat() * .12f));
            gone += step;
            x = nx;
            y = ny;
            z = nz;
            if (depth < 2 && r.nextFloat() < (depth == 0 ? .42f : .22f)) grow(world, r, x, z, bend + (r.nextBoolean() ? 1 : -1) * (.5f + r.nextFloat() * .6f), from + gone, (length - gone) * (.35f + r.nextFloat() * .35f), wide * .62f * (1 - gone / length), depth + 1);
        }
    }

    /** Height of the floor there, near a known height; not a number where there is none. */
    private float ground(ClientWorld world, float x, float z, float near) { return floor(world, at, x, z, near); }

    static float floor(ClientWorld world, Vec3d at, float x, float z, float near) {
        double wx = at.x + x, wz = at.z + z;
        for (int d = 1; d >= -1; d--) {
            BlockPos p = BlockPos.ofFloored(wx, at.y + near + d - .02, wz);
            BlockState s = world.getBlockState(p);
            VoxelShape shape = s.getCollisionShape(world, p);
            if (shape.isEmpty()) continue;
            float top = (float) (p.getY() + shape.getMax(Direction.Axis.Y) - at.y);
            return top - near > .6f ? Float.NaN : top;
        }
        return Float.NaN;
    }

    /** Called for everybody seen making the stroke, once the sword is in the ground. */
    static void open(LivingEntity e, long cutStart) {
        Cracks old = ALL.get(e.getId());
        if (old != null) {
            if (old.start == cutStart) return;
            old.drop();
        }
        ALL.put(e.getId(), new Cracks(e, cutStart));
    }

    static java.util.Collection<Cracks> all() {
        ALL.values().removeIf(c -> c.age() > GONE && c.drop());
        return ALL.values();
    }

    /** The renderer has thrown all geometry away with the world. */
    static void forget() { ALL.clear(); }

    private float age() { return (System.nanoTime() - start) / 1e9f - dev.hyperarmor.combat.Cut.EXECUTION.hit / 20f; }

    /** 0-1: creeping, then a flare, then dying down. */
    float glow() {
        float t = age();
        return t < BURST ? .45f + .25f * Math.max(t, 0) / BURST : Math.max(.10f, (float) Math.exp(-(t - BURST) * 1.5f));
    }

    private boolean drop() {
        if (handle != -1) ArmorMesh.release(handle);
        handle = -1;
        return true;
    }

    int upload() {
        float t = Math.max(age(), 0), reach = 1 - (float) Math.pow(1 - Math.min(t / GROWN, 1), 2.2), shut = 1 - Motion.ramp(BURST + .7f, GONE, t), wide = shut * (t < BURST ? .7f : 1 + .9f * (float) Math.exp(-(t - BURST) * 5));
        ByteBuffer hot = ArmorMesh.quads(pieces.size() + thorns.size() * 2), soot = ArmorMesh.quads(pieces.size());
        int n = 0, m = 0;
        for (Piece p : pieces) {
            float in = MathHelper.clamp((reach * 1.1f - p.a) / Math.max(p.b - p.a, .001f), 0, 1);     // unborn pieces have no size
            float x1 = MathHelper.lerp(in, p.x0, p.x1), y1 = MathHelper.lerp(in, p.y0, p.y1), z1 = MathHelper.lerp(in, p.z0, p.z1), w0 = in > 0 ? p.w0 * wide : 0, w1 = p.w1 * wide * in;
            float dx = p.x1 - p.x0, dz = p.z1 - p.z0, l = Math.max(MathHelper.sqrt(dx * dx + dz * dz), 1e-4f);
            dx /= l;
            dz /= l;
            n = strip(hot, n, p.x0, p.y0 + .0075f, p.z0, x1, y1 + .0075f, z1, dz, -dx, w0, w1, EMBER, RED, HOT);
            m = strip(soot, m, p.x0, p.y0 + .0045f, p.z0, x1, y1 + .0045f, z1, dz, -dx, w0 * 2.3f + (in > 0 ? .004f * shut : 0), w1 * 2.3f + .004f * shut * in, TRIM, BLACK, SOOT);
        }
        Vec3d eye = net.minecraft.client.MinecraftClient.getInstance().gameRenderer.getCamera().getPos().subtract(at);
        for (Thorn h : thorns) {
            float near = MathHelper.clamp(((float) Math.hypot(eye.x - h.x, eye.z - h.z) - .5f) / 3.5f, 0, 1);     // close to the eye a thread must not become a beam
            float u = (t - BURST - h.late) / .55f, tall = u <= 0 || u >= 1 ? 0 : h.tall * (float) Math.pow(Math.sin(Math.PI * Math.pow(u, .45)), 1.3), w = tall > 0 ? .009f * near * (1 - u) : 0;
            for (int k = 0; k < 2; k++) {
                float c = MathHelper.cos(h.turn + k * MathHelper.HALF_PI), s = MathHelper.sin(h.turn + k * MathHelper.HALF_PI);
                float[][] q = {{-w, 0}, {w, 0}, {w * .05f, tall}, {-w * .05f, tall}};
                for (float[] v : q) ArmorMesh.tinted(hot, n++, h.x + c * v[0], h.y + v[1], h.z + s * v[0], -s, 0, c, EMBER, RED, HOT);
            }
        }
        return handle = ArmorMesh.update(handle, new ByteBuffer[] {hot, soot});
    }

    /** A level ribbon that faces the sky. */
    private static int strip(ByteBuffer b, int n, float x0, float y0, float z0, float x1, float y1, float z1, float sx, float sz, float w0, float w1, int kind, int colour, int roughMetal) {
        ArmorMesh.tinted(b, n++, x0 + sx * w0, y0, z0 + sz * w0, 0, 1, 0, kind, colour, roughMetal);
        ArmorMesh.tinted(b, n++, x1 + sx * w1, y1, z1 + sz * w1, 0, 1, 0, kind, colour, roughMetal);
        ArmorMesh.tinted(b, n++, x1 - sx * w1, y1, z1 - sz * w1, 0, 1, 0, kind, colour, roughMetal);
        ArmorMesh.tinted(b, n++, x0 - sx * w0, y0, z0 - sz * w0, 0, 1, 0, kind, colour, roughMetal);
        return n;
    }
}
