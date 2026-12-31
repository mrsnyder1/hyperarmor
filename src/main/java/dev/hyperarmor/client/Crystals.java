package dev.hyperarmor.client;

import dev.hyperarmor.combat.Cut;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The emerald bastion: a half ring of green crystals that shoots out of the ground before the shield, stands for a while and bursts. Real geometry, but no blocks. */
final class Crystals {
    private static final int CRYSTAL = 8, WHITE = 0xFFFFFFFF, POLISH = 0x00001000;
    /** Seconds the wall stands (as long as the server's), and that it takes to go. */
    private static final float STANDS = 4, GOING = .22f;
    private static final Map<Integer, Crystals> ALL = new HashMap<>();

    /** A six-sided stone: foot, the way it leans, its turn, height, half width, and when it comes. */
    private record Stone(Vector3f foot, Vector3f way, float turn, float tall, float wide, float late, float[] cut) {}

    final Vec3d at;
    final int owner;
    private final long start;
    private final List<Stone> stones = new ArrayList<>();
    private int handle = -1;

    private Crystals(LivingEntity e, long start) {
        owner = e.getId();
        this.start = start;
        Vec3d ahead = Vec3d.fromPolar(0, e.getBodyYaw());
        at = e.getPos().add(ahead.multiply(.5));
        Random r = Random.create(start);
        float yaw = (float) Math.atan2(ahead.x, ahead.z);
        for (int i = 0; i < 13; i++) {
            float a = (i - 6) / 6f * 1.62f, middle = 1 - .30f * Math.abs(i - 6) / 6f;
            stone(e, r, yaw + a + (r.nextFloat() - .5f) * .10f, 2.3f + (r.nextFloat() - .5f) * .22f, (1.55f + r.nextFloat() * .75f) * middle, .165f + r.nextFloat() * .075f, .16f + r.nextFloat() * .16f, Math.abs(a) * .05f);
            for (int k = 0; k < 4; k++)
                stone(e, r, yaw + a + (r.nextFloat() - .5f) * .34f, 2.3f + (r.nextFloat() - .45f) * .75f, (.35f + r.nextFloat() * .85f) * middle, .055f + r.nextFloat() * .075f, .25f + r.nextFloat() * .50f, .03f + Math.abs(a) * .05f + r.nextFloat() * .07f);
        }
        // a few small ones break out where the shield went in
        for (int k = 0; k < 9; k++) stone(e, r, yaw + (r.nextFloat() - .5f) * 2.8f, .35f + r.nextFloat() * 1.3f, .10f + r.nextFloat() * .24f, .025f + r.nextFloat() * .03f, .3f + r.nextFloat() * .5f, 0);
    }

    private void stone(LivingEntity e, Random r, float a, float far, float tall, float wide, float lean, float late) {
        float x = MathHelper.sin(a) * far, z = MathHelper.cos(a) * far, y = Cracks.floor((net.minecraft.client.world.ClientWorld) e.getWorld(), at, x, z, 0);
        if (Float.isNaN(y)) return;
        Vector3f way = new Vector3f(MathHelper.sin(a + (r.nextFloat() - .5f)) * lean, 1, MathHelper.cos(a + (r.nextFloat() - .5f)) * lean).normalize();
        float[] cut = new float[13];
        for (int i = 0; i < 13; i++) cut[i] = r.nextFloat();
        stones.add(new Stone(new Vector3f(x, y, z), way, r.nextFloat() * MathHelper.TAU, tall, wide, late, cut));
    }

    static void open(LivingEntity e, long cutStart) {
        Crystals old = ALL.get(e.getId());
        if (old != null) {
            if (old.start == cutStart) return;
            old.drop();
        }
        ALL.put(e.getId(), new Crystals(e, cutStart));
    }

    static java.util.Collection<Crystals> all() {
        ALL.values().removeIf(c -> c.age() > STANDS + GOING && c.drop());
        return ALL.values();
    }

    static void forget() { ALL.clear(); }

    private float age() { return (System.nanoTime() - start) / 1e9f - Cut.BASTION.hit / 20f; }

    /** They flash as they break out, glow faintly while they stand and flare up before they burst. */
    float glow() {
        float t = age();
        return MathHelper.clamp(.28f + .72f * (float) Math.exp(-Math.max(t, 0) * 2.6f) + .55f * Motion.ramp(STANDS - .5f, STANDS, t), 0, 1);
    }

    private boolean drop() {
        if (handle != -1) ArmorMesh.release(handle);
        handle = -1;
        return true;
    }

    int upload() {
        float t = Math.max(age(), 0), gone = Motion.ramp(STANDS, STANDS + GOING, t);
        ByteBuffer b = ArmorMesh.quads(stones.size() * 12);
        int n = 0;
        Vector3f[] low = new Vector3f[6], high = new Vector3f[6];
        for (Stone s : stones) {
            float u = MathHelper.clamp((t - s.late) / .16f, 0, 1), out = u >= 1 ? 1 + .07f * (float) Math.exp(-(t - s.late - .16f) * 14) : 1.07f * (1 - (1 - u) * (1 - u) * (1 - u));
            float tall = s.tall * out * (1 - .75f * gone), wide = s.wide * Math.min(out, 1) * (1 - gone);
            Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), s.way);
            for (int i = 0; i < 6; i++) {
                float a = s.turn + (i + (s.cut[i] - .5f) * .35f) * MathHelper.TAU / 6, w = wide * (.86f + .28f * s.cut[i + 6]);
                low[i] = q.transform(new Vector3f(MathHelper.cos(a) * w * .84f, -.12f, MathHelper.sin(a) * w * .84f)).add(s.foot);
                high[i] = q.transform(new Vector3f(MathHelper.cos(a) * w, tall * (.70f + .13f * s.cut[i]), MathHelper.sin(a) * w)).add(s.foot);
            }
            Vector3f tip = q.transform(new Vector3f((s.cut[12] - .5f) * wide, tall, (s.cut[11] - .5f) * wide)).add(s.foot);
            for (int i = 0; i < 6; i++) {
                int j = (i + 1) % 6;
                n = quad(b, n, low[i], high[i], high[j], low[j], s.foot, s.way);
                n = quad(b, n, high[i], tip, tip, high[j], s.foot, s.way);
            }
        }
        return handle = ArmorMesh.update(handle, new ByteBuffer[] {b});
    }

    private static int quad(ByteBuffer b, int n, Vector3f p, Vector3f q, Vector3f r, Vector3f s, Vector3f foot, Vector3f way) {
        Vector3f m = new Vector3f(q).sub(p).cross(new Vector3f(s).sub(p)), from = new Vector3f(p).add(s).mul(.5f).sub(foot);
        if (m.lengthSquared() < 1e-12f) m.set(0, 1, 0);
        m.normalize();
        from.fma(-from.dot(way), way);
        boolean turned = m.dot(from) < 0;
        if (turned) m.negate();
        Vector3f[] all = turned ? new Vector3f[] {s, r, q, p} : new Vector3f[] {p, q, r, s};
        for (Vector3f v : all) ArmorMesh.tinted(b, n++, v.x, v.y, v.z, m.x, m.y, m.z, CRYSTAL, WHITE, POLISH);
        return n;
    }
}
