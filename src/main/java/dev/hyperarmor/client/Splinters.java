package dev.hyperarmor.client;

import java.nio.ByteBuffer;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The points of quartz that stick out of whoever the quartz knight has cut. */
final class Splinters {
    private static final int QUARTZ = 12, PALE = 0xFFE1E0D7, SKIN = 0x3000291F;       // CAR_QUARTZ; colour with red in the lowest byte; half floats: clear .125, roughness .04
    private static final float GROWS = .16f;
    private static final Map<Integer, Splinters> ALL = new HashMap<>();

    final int bearer;
    private final long[] born = new long[8];
    private int count, handle = -1;
    private boolean grown;

    private Splinters(int bearer) { this.bearer = bearer; }

    static void set(int entity, int count) {
        Splinters s = ALL.computeIfAbsent(entity, Splinters::new);
        count = MathHelper.clamp(count, 0, s.born.length);
        for (int i = s.count; i < count; i++) s.born[i] = System.nanoTime();
        s.count = count;
        s.grown = false;
    }

    /** Those still in somebody; what has nobody left to stick in goes. */
    static Collection<Splinters> all(net.minecraft.client.world.ClientWorld world) {
        ALL.values().removeIf(s -> (s.count == 0 || !(world.getEntityById(s.bearer) instanceof LivingEntity e) || e.isRemoved()) && s.drop());
        return ALL.values();
    }

    static void forget() { ALL.clear(); }

    private boolean drop() {
        if (handle != -1) ArmorMesh.release(handle);
        handle = -1;
        return true;
    }

    static Matrix4f stance(LivingEntity e, float delta) { return new Matrix4f().rotateY(-MathHelper.lerpAngleDegrees(delta, e.prevBodyYaw, e.bodyYaw) * MathHelper.RADIANS_PER_DEGREE); }

    int upload(LivingEntity e) {
        if (grown && handle != -1) return handle;
        long now = System.nanoTime();
        grown = true;
        Random r = Random.create(bearer * 7919L);
        ByteBuffer b = ArmorMesh.quads(count * 3 * 12);
        int n = 0;
        float girth = Math.min(e.getWidth() * .30f, .9f), tall = e.getHeight();
        for (int i = 0; i < count; i++) {
            float t = (now - born[i]) / 1e9f / GROWS, out = t >= 1 ? 1 : 1 - (1 - t) * (1 - t);
            if (t < 1) grown = false;
            float a = i * 2.4f + r.nextFloat() * .5f, y = tall * (.50f + .30f * r.nextFloat());      // the golden angle: never two in one place
            for (int k = 0; k < 3; k++) {
                float size = (k == 0 ? 1 : .35f + .3f * r.nextFloat()) * out, turn = a + (k == 0 ? 0 : (r.nextFloat() - .5f) * .7f);
                Vector3f way = new Vector3f(MathHelper.sin(turn), .15f + .55f * r.nextFloat(), MathHelper.cos(turn)).normalize(), foot = new Vector3f(MathHelper.sin(a) * girth, y + (k == 0 ? 0 : (r.nextFloat() - .5f) * .09f), MathHelper.cos(a) * girth);
                n = point(b, n, foot, way, (.27f + .15f * r.nextFloat()) * size, .034f * (.6f + .4f * size), r.nextFloat() * MathHelper.TAU);
            }
        }
        return handle = ArmorMesh.update(handle, new ByteBuffer[] {b});
    }

    private static int point(ByteBuffer b, int n, Vector3f foot, Vector3f way, float tall, float wide, float turn) {
        Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way);
        Vector3f[] low = new Vector3f[6], high = new Vector3f[6];
        for (int i = 0; i < 6; i++) {
            float a = turn + i * MathHelper.TAU / 6, x = MathHelper.cos(a) * wide, z = MathHelper.sin(a) * wide;
            low[i] = q.transform(new Vector3f(x * .8f, -.05f, z * .8f)).add(foot);
            high[i] = q.transform(new Vector3f(x, tall * (i % 2 == 0 ? .70f : .78f), z)).add(foot);
        }
        Vector3f tip = q.transform(new Vector3f(wide * .2f, tall, 0)).add(foot);
        for (int i = 0; i < 6; i++) {
            int j = (i + 1) % 6;
            n = quad(b, n, low[i], high[i], high[j], low[j], foot, way);
            n = quad(b, n, high[i], tip, tip, high[j], foot, way);
        }
        return n;
    }

    private static int quad(ByteBuffer b, int n, Vector3f p, Vector3f q, Vector3f r, Vector3f s, Vector3f foot, Vector3f way) {
        Vector3f m = new Vector3f(q).sub(p).cross(new Vector3f(s).sub(p)), from = new Vector3f(p).add(s).mul(.5f).sub(foot);
        if (m.lengthSquared() < 1e-14f) m.set(way);
        m.normalize();
        from.fma(-from.dot(way), way);
        boolean turned = m.dot(from) < 0;
        if (turned) m.negate();
        for (Vector3f v : turned ? new Vector3f[] {s, r, q, p} : new Vector3f[] {p, q, r, s}) ArmorMesh.tinted(b, n++, v.x, v.y, v.z, m.x, m.y, m.z, QUARTZ, PALE, SKIN);
        return n;
    }
}
