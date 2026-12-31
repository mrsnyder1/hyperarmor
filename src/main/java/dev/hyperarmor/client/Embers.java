package dev.hyperarmor.client;

import java.nio.ByteBuffer;
import java.util.Random;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** What rises from the magma knight: sparks that drift up and cool, and thin tongues of fire on shoulders, elbows and sword. Real geometry, so it lights him. */
final class Embers {
    private static final int LAVA = 13, WHITE = 0xFFFFFFFF, SPARKS = 46, TONGUES = 14, JOINTS = 8;       // CAR_LAVA in scene/materials/car_window.glsl
    private static final float TALL = .17f;
    /** Bone, where on it, how far around that a spark may start. The mesh of the tongues stands on the first ones. */
    private record Vent(String bone, float x, float y, float z, float wide) {}
    private static final Vent[] VENTS = {new Vent("sodey", -.27f, 1.50f, -.05f, .07f), new Vent("sodey", -.33f, 1.44f, .04f, .05f), new Vent("sodey", -.22f, 1.53f, .03f, .05f), new Vent("sodey", -.36f, 1.40f, -.05f, .05f), new Vent("sodex", .27f, 1.50f, -.02f, .06f), new Vent("sodex", .33f, 1.43f, .03f, .05f), new Vent("fore_r", -.225f, 1.13f, -.09f, .03f), new Vent("fore", .225f, 1.13f, -.09f, .03f),
        new Vent("magmasword", 0, .03f, .30f, .06f), new Vent("magmasword", 0, .03f, .62f, .16f), new Vent("magmasword", 0, .02f, .92f, .10f), new Vent("head", .02f, 1.83f, -.03f, .05f), new Vent("head", -.03f, 1.82f, -.06f, .05f), new Vent("open", .24f, .80f, 0, .03f), new Vent("magmasword", 0, 0, .55f, .30f)};

    long seen;
    private final Random dice = new Random();
    private final float[] x = new float[SPARKS], y = new float[SPARKS], z = new float[SPARKS], age = new float[SPARKS], life = new float[SPARKS], size = new float[SPARKS], turn = new float[SPARKS];
    private final Vector3f[] roots = new Vector3f[TONGUES];
    private Vec3d last;
    private float time, windX, windZ, heat = 1;
    private int handle = -1;

    void step(Outfit outfit, Rig.Pose pose, Matrix4f root, Vec3d at, float dt, float temper) {
        heat = 1 + (temper < 0 ? .9f : 1.1f) * temper;
        boolean far = last == null || at.squaredDistanceTo(last) > 9;
        float dx = far ? 0 : (float) (at.x - last.x), dy = far ? 0 : (float) (at.y - last.y), dz = far ? 0 : (float) (at.z - last.z);
        last = at;
        time += dt;
        float ease = Math.min(1, dt * 6), quick = dt > 0 ? 1 / dt : 0;
        windX += (MathHelper.clamp(-dx * quick, -6, 6) - windX) * ease;
        windZ += (MathHelper.clamp(-dz * quick, -6, 6) - windZ) * ease;
        for (int i = 0; i < TONGUES; i++) roots[i] = place(VENTS[i], outfit, pose, root, 0);
        for (int i = 0; i < SPARKS; i++) {
            age[i] += dt;
            if (far || age[i] >= life[i]) {
                Vector3f p = place(VENTS[dice.nextInt(VENTS.length)], outfit, pose, root, 1);
                boolean first = far || life[i] == 0;
                life[i] = .7f + 1.3f * dice.nextFloat();
                age[i] = first ? dice.nextFloat() * life[i] : 0;
                size[i] = p == null || dice.nextFloat() > heat ? 0 : Math.min(heat, 1.5f) * .0016f + .0026f * dice.nextFloat() * dice.nextFloat();
                turn[i] = dice.nextFloat() * MathHelper.TAU;
                if (p == null) continue;
                x[i] = p.x;
                y[i] = p.y;
                z[i] = p.z;
                continue;
            }
            // they stay behind in the world while he walks on
            float sway = turn[i] + time * 3.1f;
            x[i] += -dx + (MathHelper.sin(sway) * .10f + .02f) * dt;
            y[i] += -dy + (.26f + .22f * MathHelper.sin(turn[i] * 3)) * dt;
            z[i] += -dz + MathHelper.cos(sway * 1.3f) * .10f * dt;
        }
    }

    /** Null while that bone is not there, or a number went wrong. */
    private Vector3f place(Vent v, Outfit outfit, Rig.Pose pose, Matrix4f root, float spread) {
        Matrix4f m = pose.get(v.bone);
        boolean blade = v.bone.equals("magmasword");
        if (m == null || blade && !"magma".equals(outfit.sword()) || v.bone.equals("head") && !"magma".equals(outfit.head())) return null;
        float a = (dice.nextFloat() * 2 - 1) * v.wide * spread, b = (dice.nextFloat() * 2 - 1) * v.wide * spread;
        Vector3f p = root.transformPosition(m.transformPosition(new Vector3f(v.x + (blade ? 0 : a), v.y, v.z + b)));
        return p.isFinite() ? p : null;
    }

    /** eye: the camera, from the wearer. */
    int upload(Vector3f eye) {
        ByteBuffer b = ArmorMesh.quads(SPARKS * 4 + TONGUES * JOINTS * 3);
        int n = 0;
        for (int i = 0; i < SPARKS; i++) {
            float t = age[i] / life[i], r = size[i] * Math.min(1, t * 8) * (1 - t * t);
            r *= MathHelper.clamp((eye.distance(x[i], y[i], z[i]) - .6f) / 1.2f, 0, 1);       // none drifts large across the view
            float h = r * 2.2f;
            if (!(r > 0)) r = h = 0;
            int skin = hot(MathHelper.lerp(t, 1f, .45f));
            for (int s = 0; s < 4; s++) {
                float c0 = MathHelper.cos(s * MathHelper.HALF_PI + turn[i]), s0 = MathHelper.sin(s * MathHelper.HALF_PI + turn[i]), c1 = MathHelper.cos((s + 1) * MathHelper.HALF_PI + turn[i]), s1 = MathHelper.sin((s + 1) * MathHelper.HALF_PI + turn[i]);
                n = put(b, n, x[i], y[i] - h, z[i], 0, -1, 0, skin);
                n = put(b, n, x[i] + c0 * r, y[i], z[i] + s0 * r, c0, 0, s0, skin);
                n = put(b, n, x[i], y[i] + h, z[i], 0, 1, 0, skin);
                n = put(b, n, x[i] + c1 * r, y[i], z[i] + s1 * r, c1, 0, s1, skin);
            }
        }
        for (int i = 0; i < TONGUES; i++) {
            if (roots[i] == null) continue;
            float beat = .5f + .5f * MathHelper.sin(time * (2.3f + .37f * i) + i * 2.1f) * MathHelper.sin(time * (3.9f + .23f * i) + i), tall = TALL * heat * (.25f + .75f * beat) * (i < 6 ? 1.25f : 1), wide = (.0042f + .0022f * beat) * (i < 6 ? 1.2f : 1);
            float[] was = null;
            for (int j = 0; j <= JOINTS; j++) {
                float t = j / (float) JOINTS, r = wide * (1 - t) * (.55f + 1.6f * t), s = time * 5 - t * 4 + i * 1.7f, lean = t * t * tall * .22f;
                float px = roots[i].x + MathHelper.sin(s) * .016f * t + windX * lean, py = roots[i].y - .012f + tall * t, pz = roots[i].z + MathHelper.cos(s * .8f) * .016f * t + windZ * lean;
                float[] ring = new float[9];
                for (int k = 0; k < 3; k++) {
                    float a = k * MathHelper.TAU / 3 + i;
                    ring[k * 3] = px + MathHelper.cos(a) * r;
                    ring[k * 3 + 1] = py;
                    ring[k * 3 + 2] = pz + MathHelper.sin(a) * r;
                }
                if (was != null) for (int k = 0; k < 3; k++) {
                    int l = (k + 1) % 3, low = hot(.72f - .52f * (t - 1f / JOINTS)), high = hot(.72f - .52f * t);
                    float a = (k + .5f) * MathHelper.TAU / 3 + i, nx = MathHelper.cos(a), nz = MathHelper.sin(a);
                    n = put(b, n, was[k * 3], was[k * 3 + 1], was[k * 3 + 2], nx, 0, nz, low);
                    n = put(b, n, was[l * 3], was[l * 3 + 1], was[l * 3 + 2], nx, 0, nz, low);
                    n = put(b, n, ring[l * 3], ring[l * 3 + 1], ring[l * 3 + 2], nx, 0, nz, high);
                    n = put(b, n, ring[k * 3], ring[k * 3 + 1], ring[k * 3 + 2], nx, 0, nz, high);
                }
                was = ring;
            }
        }
        return handle = ArmorMesh.update(handle, new ByteBuffer[] {b});
    }

    /** Half floats: how hot in place of the metal, roughness .4. */
    private static int hot(float heat) { return Float.floatToFloat16(heat) << 16 | Float.floatToFloat16(.4f) & 0xFFFF; }

    private static int put(ByteBuffer b, int n, float x, float y, float z, float nx, float ny, float nz, int skin) {
        ArmorMesh.tinted(b, n, x, y, z, nx, ny, nz, LAVA, WHITE, skin);
        return n + 1;
    }

    /** Gives the mesh back; always true. */
    boolean drop() {
        if (handle != -1) ArmorMesh.release(handle);
        handle = -1;
        return true;
    }
}
