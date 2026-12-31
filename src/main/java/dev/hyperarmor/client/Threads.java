package dev.hyperarmor.client;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** The dread grasp made visible: a few hair-thin glowing threads from the black knight's open hand to whoever he has hold of. */
final class Threads {
    private static final int STRANDS = 5, STEPS = 22;
    private static final float GONE = 1.25f;
    static final Map<Integer, Threads> ALL = new HashMap<>();

    final int target;
    private final long start = System.nanoTime();
    private int handle = -1;

    private Threads(int target) { this.target = target; }

    static void take(int owner, int target) {
        Threads old = ALL.put(owner, new Threads(target));
        if (old != null) old.drop();
    }

    float age() { return (System.nanoTime() - start) / 1e9f; }

    boolean over() { return age() > GONE; }

    boolean drop() {
        if (handle != -1) ArmorMesh.release(handle);
        handle = -1;
        return true;
    }

    /** Built around the hand; "to" is where the other end lies from there. */
    int upload(Vec3d to) {
        float t = age(), out = Motion.ramp(.08f, .30f, t), fade = 1 - Motion.ramp(.80f, GONE, t);
        Vector3f way = to.toVector3f(), side = new Vector3f(way.z, 0, -way.x), up = new Vector3f();
        float length = Math.max(way.length(), .01f);
        if (side.lengthSquared() < 1e-6f) side.set(1, 0, 0);
        side.normalize();
        side.cross(way, up).normalize();
        ByteBuffer b = ArmorMesh.quads(STRANDS * STEPS * 3);
        int n = 0;
        Vector3f[] ring = new Vector3f[6];
        for (int s = 0; s < STRANDS; s++) {
            float phase = s * 2.4f, wide = Math.min(length * .055f, .17f) * (1 - .55f * Motion.ramp(.30f, .55f, t)), radius = (s == 0 ? .0042f : .0026f) * fade;
            for (int i = 0; i <= STEPS; i++) {
                float u = i / (float) STEPS * out, belly = MathHelper.sin(u * MathHelper.PI) * wide, a = phase + u * 5.5f - t * 3.2f;
                Vector3f c = new Vector3f(way).mul(u).fma(belly * MathHelper.cos(a), side).fma(belly * MathHelper.sin(a), up);
                Vector3f[] next = new Vector3f[6];
                for (int k = 0; k < 3; k++) {
                    float r = k * MathHelper.TAU / 3;
                    next[k + 3] = new Vector3f(side).mul(MathHelper.cos(r)).fma(MathHelper.sin(r), up);
                    next[k] = new Vector3f(c).fma(radius * (1 - .55f * u), next[k + 3]);
                }
                if (i > 0) for (int k = 0; k < 3; k++) {
                    int l = (k + 1) % 3;
                    n = put(b, n, ring[k], ring[k + 3]);
                    n = put(b, n, ring[l], ring[l + 3]);
                    n = put(b, n, next[l], next[l + 3]);
                    n = put(b, n, next[k], next[k + 3]);
                }
                ring = next;
            }
        }
        return handle = ArmorMesh.update(handle, new ByteBuffer[] {b});
    }

    private static int put(ByteBuffer b, int n, Vector3f p, Vector3f normal) {
        ArmorMesh.tinted(b, n, p.x, p.y, p.z, normal.x, normal.y, normal.z, Cracks.EMBER, Cracks.RED, Cracks.HOT);
        return n + 1;
    }
}
