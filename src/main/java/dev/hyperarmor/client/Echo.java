package dev.hyperarmor.client;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The cyborg as he was a moment ago, in splinters of cyan light that go out one by one: left behind by a blink, and seen beside each of those he cuts in his hour. */
final class Echo {
    static final float GONE = .42f;
    /** How many of the light model's quads one image is made of. */
    private static final int MOST = 3600;
    private static final List<Echo> ALL = new ArrayList<>();
    /** Images asked for before the next picture of their owner is there to make them from: where, and which way they look (degrees). */
    private record Wish(Vec3d at, float yaw) {}
    private static final Map<Integer, List<Wish>> WISHES = new HashMap<>();
    /** Corners of a mesh's largest quads, twelve numbers each. */
    private static final Map<String, float[]> FACES = new HashMap<>();
    private static int next;

    final int owner, id = next++ & 0xFFFF;
    final Vec3d at;
    private final long start = System.nanoTime();
    private final float[] corners;
    private int handle = -1;

    private Echo(int owner, Vec3d at, float[] corners) {
        this.owner = owner;
        this.at = at;
        this.corners = corners;
    }

    static void wish(int owner, Vec3d at, float yaw) { WISHES.computeIfAbsent(owner, k -> new ArrayList<>()).add(new Wish(at, yaw)); }

    /** The owner has just been drawn: this is how he stands, and which way he looks (degrees). */
    static void fill(int owner, List<String> bones, Rig.Pose pose, Matrix4f root, float yaw) {
        List<Wish> wishes = WISHES.remove(owner);
        if (wishes == null) return;
        for (Wish w : wishes) ALL.add(new Echo(owner, w.at, corners(bones, pose, new Matrix4f().rotateY((yaw - w.yaw) * MathHelper.RADIANS_PER_DEGREE).mul(root))));
    }

    static List<Echo> all() {
        for (Iterator<Echo> i = ALL.iterator(); i.hasNext();) {
            Echo e = i.next();
            if (e.age() < GONE) continue;
            if (e.handle != -1) ArmorMesh.release(e.handle);
            i.remove();
        }
        return ALL;
    }

    static void forget() {
        ALL.clear();
        WISHES.clear();
    }

    private float age() { return (System.nanoTime() - start) / 1e9f; }

    /** Bright when it is left, then darker as it falls apart. */
    float glow() { return .56f - .30f * age() / GONE; }

    private static float[] faces(String mesh) {
        ArmorModel.Bone bone = ArmorModel.mesh(mesh);
        if (bone == null) return new float[0];
        List<float[]> all = new ArrayList<>();
        for (ArmorModel.Group g : bone.groups()) for (int q = 0; q < g.quads(); q++) {
            float[] c = new float[13];
            for (int i = 0; i < 4; i++) {
                int v = g.index(q * 4 + i);
                c[i * 3] = bone.mirrored() ? -g.x(v) : g.x(v);
                c[i * 3 + 1] = g.y(v);
                c[i * 3 + 2] = g.z(v);
            }
            c[12] = new Vector3f(c[6] - c[0], c[7] - c[1], c[8] - c[2]).cross(new Vector3f(c[9] - c[3], c[10] - c[4], c[11] - c[5])).length();
            all.add(c);
        }
        all.sort((a, b) -> Float.compare(b[12], a[12]));
        float[] out = new float[all.size() * 12];
        for (int i = 0; i < all.size(); i++) System.arraycopy(all.get(i), 0, out, i * 12, 12);
        return out;
    }

    private static float[] corners(List<String> bones, Rig.Pose pose, Matrix4f root) {
        int total = 0;
        for (String b : bones) if (pose.get(Outfit.bone(b)) != null) total += FACES.computeIfAbsent(b, Echo::faces).length / 12;
        float share = Math.min(1, MOST / (float) Math.max(total, 1));
        float[] out = new float[(MOST + 500 + bones.size()) * 12];
        int n = 0;
        Vector3f v = new Vector3f();
        for (String b : bones) {
            Matrix4f m = pose.get(Outfit.bone(b));
            if (m == null) continue;
            Matrix4f all = new Matrix4f(root).mul(m);
            float[] f = FACES.get(b);
            int whole = f.length / 12, take = Math.min(b.endsWith("/cykatana") ? Math.min(whole, 500) : (int) Math.ceil(whole * share), (out.length - n) / 12);      // of the thin blade too few would be left
            for (int i = 0; i < take * 4; i++) {
                all.transformPosition(v.set(f[i * 3], f[i * 3 + 1], f[i * 3 + 2]));
                out[n++] = v.x;
                out[n++] = v.y;
                out[n++] = v.z;
            }
        }
        return java.util.Arrays.copyOf(out, n);
    }

    int upload() {
        float t = age() / GONE;
        int quads = corners.length / 12;
        ByteBuffer b = ArmorMesh.quads(quads);
        Vector3f m = new Vector3f(), c = new Vector3f();
        for (int q = 0, n = 0; q < quads; q++) {
            int o = q * 12;
            float late = ((q * 7919) & 1023) / 1023f * .55f, size = .86f * (1 - Motion.ramp(late, late + .45f, t));       // each goes out at its own time
            c.set(corners[o] + corners[o + 3] + corners[o + 6] + corners[o + 9], corners[o + 1] + corners[o + 4] + corners[o + 7] + corners[o + 10], corners[o + 2] + corners[o + 5] + corners[o + 8] + corners[o + 11]).mul(.25f);
            m.set(corners[o + 6] - corners[o], corners[o + 7] - corners[o + 1], corners[o + 8] - corners[o + 2]).cross(corners[o + 9] - corners[o + 3], corners[o + 10] - corners[o + 4], corners[o + 11] - corners[o + 5]);
            if (m.lengthSquared() < 1e-16f) m.set(0, 1, 0);
            m.normalize();
            for (int i = 0; i < 4; i++) ArmorMesh.tinted(b, n++, c.x + (corners[o + i * 3] - c.x) * size, c.y + (corners[o + i * 3 + 1] - c.y) * size, c.z + (corners[o + i * 3 + 2] - c.z) * size, m.x, m.y, m.z, Cracks.EMBER, Lines.CYAN, Cracks.HOT);
        }
        return handle = ArmorMesh.update(handle, new ByteBuffer[] {b});
    }
}
