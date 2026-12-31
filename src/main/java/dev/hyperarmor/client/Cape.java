package dev.hyperarmor.client;

import java.nio.ByteBuffer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A heavy cloth hung from the shoulders: points held together by their distances, kept off body and floor, rebuilt as a fine mesh every frame. */
final class Cape {
    private static final int W = 15, H = 21, FINE = 3, FW = (W - 1) * FINE + 1, FH = (H - 1) * FINE + 1, BEADS = 2 * FH + FW;
    private static final float STEP = 1 / 120f, TOP = 1.425f, LENGTH = 1.56f;
    private static final int BEAD = 0x3C002E66;      // half floats: metal 1, roughness .1
    private static final int BRIGHT = 9;     // CAR_BRIGHT in scene/materials/car_window.glsl
    /** Points relative to the wearer, axes of the world. */
    private final float[] p = new float[W * H * 3], old = new float[W * H * 3];
    private final float[] fine = new float[FW * FH * 3], normal = new float[FW * FH * 3];
    private Vec3d last;
    private float left;
    /** From the first to the last point of the seam, level. */
    private float acrossX, acrossZ;
    private int handle = -1;
    final String suit;
    private final Torn torn;
    /** The long cloth in front of the black knight's legs, hung from the belt behind the shield plate; everything else is a cape. */
    private final boolean front;
    private final float top, length, belt;
    /** The green knight's: one woven picture from edge to edge. */
    private final boolean green;
    /** The quartz knight's tabard: smoky glass with a broken hem. */
    private final boolean glass;
    /** The magma knight's: burnt rags, one before the legs, one from the belt round his back. */
    private final boolean burnt, waist;
    /** Gold cord sewn on, as lines across and down the cloth, 0 to 1; null for the beaded and the torn cloth. */
    private final float[][] cords;

    Cape(String suit) { this(suit, false); }

    Cape(String suit, boolean front) {
        this.suit = suit;
        this.front = front;
        burnt = suit.equals("magma");
        waist = burnt && !front;
        torn = suit.equals("gold") ? Torn.shape() : burnt ? front ? Torn.strips() : Torn.rags() : null;
        top = front ? .93f : waist ? .965f : TOP;
        green = suit.equals("emerald");
        glass = suit.equals("quartz");
        length = waist ? RAGS : front ? burnt ? STRIPS : glass ? .78f : green ? .80f : .735f : LENGTH;
        belt = front ? ArmorModel.simple(suit).pivots.get("kz0").z : 0;
        cords = green ? EDGE : !suit.equals("black") ? null : front ? TABARD : BORDER;
    }

    private static final float[][] EDGE = {{0, 0, 0, 1, 1, 1, 1, 0}};
    private static final float[][] BORDER = {{0, 0, 0, 1, 1, 1, 1, 0}, {.030f, 0, .030f, .982f, .970f, .982f, .970f, 0}},
        TABARD = {{0, 0, 0, 1, 1, 1, 1, 0}, scroll(false, 0), scroll(true, 0), scroll(false, 1), scroll(true, 1), {.42f, .925f, .50f, .900f, .58f, .925f, .50f, .965f, .42f, .925f}};

    /** One half of the ornament over the hem: a stem that leaves the edge, runs down and curls in below. */
    private static float[] scroll(boolean other, int which) {
        float[] out = new float[52];
        for (int i = 0; i < 26; i++) {
            float t = i / 25f, u = which == 0 ? .10f + .34f * t * t : .10f + .06f * t + .20f * MathHelper.sin(t * 3.0f) * t, v = which == 0 ? .52f + .40f * (float) Math.pow(t, .8f) - .10f * t * t * t : .80f + .15f * MathHelper.sin(t * 2.4f);
            out[i * 2] = other ? 1 - u : u;
            out[i * 2 + 1] = v;
        }
        return out;
    }

    private float wide(float v) { return waist ? round(v) : front ? burnt ? strip(v) : glass ? .096f + .012f * v : green ? .094f + .010f * v : .092f + .014f * v : half(v); }

    /** The hem of the tabard runs down to a blunt point. */
    private float longer(int i) {
        float u = Math.abs(i / (W - 1f) * 2 - 1);
        if (glass || burnt) return 1;
        if (front && green) return 1 - .085f * u;
        return front ? 1.035f - .045f * u - .050f * u * u * u * u * u * u : 1;
    }

    private Vector3f sewn(int i) {
        float u = i / (W - 1f) * 2 - 1;
        if (waist) return new Vector3f(MathHelper.sin(u * ROUND) * .243f, top - .012f * u * u, -MathHelper.cos(u * ROUND) * .222f - (i % 2) * .008f);
        if (!front) return seam(i);
        return new Vector3f(u * wide(0), top, belt + .004f - .010f * u * u);
    }

    long seen;

    private static final float RAGS = .80f, STRIPS = .80f, ROUND = 1.30f;

    /** Half widths of the magma knight's rags, down the cloth. */
    private static float round(float v) { return .302f + .13f * v; }

    private static float strip(float v) { return .105f + .014f * v; }

    private static float half(float v) { return MathHelper.lerp((float) Math.pow(v, .8), .225f, .56f); }

    /** Row 0 is sewn along the back plate, in gathers. */
    private static Vector3f seam(int i) {
        float u = i / (W - 1f) * 2 - 1;
        return new Vector3f(u * .215f, TOP - .016f * u * u, -.200f + .040f * u * u - (i % 2) * .016f);
    }

    /** The pictures a suit's cloth needs; none when it has no such cloth. */
    static String[] pictures(String suit, boolean front) {
        String[] none = {};
        return switch (suit) {
            case "knight" -> front ? none : new String[] {"foil", "foil_pbr"};
            case "gold" -> front ? none : new String[] {"burlap", "burlap_pbr"};
            case "black" -> new String[] {"damask", "damask_pbr", "trimgold", "trimgold_pbr"};
            case "emerald" -> new String[] {front ? "emtabard" : "emcape", front ? "emtabard_pbr" : "emcape_pbr", "rosegold", "rosegold_pbr"};
            case "quartz" -> front ? new String[] {"smokeglass", "smokeglass_pbr"} : none;
            case "magma" -> new String[] {"bloodcloth", "bloodcloth_pbr"};
            default -> none;
        };
    }

    /** What it hung on last time: the seam, both legs, the shield plate, the place in the world. Then for how long nothing of that moved, and time owed. */
    private float[] held = {};
    private float calm, owed;
    private static final float ASLEEP = 3;

    /** Moves the cloth on and returns its mesh. One on somebody who has not stirred for a while, an armour stand above all, has come to rest and costs nothing. rest: seconds it may be left as it is. */
    int hang(Rig.Pose pose, Matrix4f root, Vec3d at, boolean ground, float dt, float rest) {
        owed += dt;
        float[] now = holds(pose, root);
        float most = now.length != held.length || last == null ? 1 : (float) at.squaredDistanceTo(last);
        for (int i = 0; i < now.length && most < 1; i++) most = Math.max(most, Math.abs(now[i] - held[i]));
        if (most > 2e-5f) {
            calm = 0;
            held = now;
        } else calm += dt;
        if (handle != -1 && (calm > ASLEEP && (still() || calm > 3 * ASLEEP) || owed < rest)) {
            if (calm > ASLEEP) owed = 0;
            return handle;
        }
        step(pose, root, at, ground, Math.min(owed, .1f));
        owed = 0;
        return upload();
    }

    private float[] holds(Rig.Pose pose, Matrix4f root) {
        Matrix4f[] all = {pose.torso, pose.get("leg"), pose.get("leg_r"), pose.get("shin"), pose.get("shin_r"), front ? pose.get("kz0") : pose.torso};
        float[] out = new float[all.length * 16];
        Matrix4f m = new Matrix4f();
        for (int i = 0; i < all.length; i++) root.mul(all[i], m).get(out, i * 16);
        return out;
    }

    /** No point moves more than a hair's breadth a second. */
    private boolean still() {
        for (int k = 0; k < p.length; k++) if (Math.abs(p[k] - old[k]) > 4e-5f) return false;
        return true;
    }

    void step(Rig.Pose pose, Matrix4f root, Vec3d at, boolean ground, float dt) {
        Matrix4f torso = new Matrix4f(root).mul(pose.torso);
        float scale = root.getScale(new Vector3f()).x;
        boolean fresh = last == null || at.squaredDistanceTo(last) > 9;
        limit = (9 + (fresh || dt <= 0 ? 0 : Math.min((float) Math.sqrt(at.squaredDistanceTo(last)) / dt, 90))) * STEP;
        if (fresh) {
            Matrix4f body = waist ? torso : new Matrix4f(root).mul(pose.get(front ? "tabard" : "cape"));
            for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) {
                float v = j / (H - 1f), u = i / (W - 1f) * 2 - 1;
                Vector3f q = body.transformPosition(front ? new Vector3f(u * wide(v), top - length * v, belt + .004f + .02f * v) : new Vector3f(u * half(v), Math.max(TOP - LENGTH * v, .02f), -.20f - .22f * v - (i % 2) * .03f));
                if (waist) q = body.transformPosition(sewn(i).mul(1 + .40f * v, 1, 1 + .40f * v).sub(0, length * v, 0));
                put(p, j * W + i, q);
                put(old, j * W + i, q);
            }
        } else {
            float dx = (float) (at.x - last.x), dy = (float) (at.y - last.y), dz = (float) (at.z - last.z);
            if (!front) {       // going backwards he takes it along, or it would be thrown round to his side
                Vector3f ahead = torso.transformDirection(new Vector3f(0, 0, 1));
                ahead.y = 0;
                ahead.normalize();
                float back = Math.min(dx * ahead.x + dz * ahead.z, 0) * .8f;
                dx -= ahead.x * back;
                dz -= ahead.z * back;
            }
            for (int k = 0; k < p.length; k += 3) {
                p[k] -= dx; old[k] -= dx;
                p[k + 1] -= dy; old[k + 1] -= dy;
                p[k + 2] -= dz; old[k + 2] -= dz;
            }
        }
        last = at;
        // what it lies on: the back (an upright oval) and both legs
        Matrix4f into = torso.invert(new Matrix4f());
        Vector3f[][] legs = new Vector3f[front ? 4 : 6][];
        for (int s = 0; s < 2; s++) {
            String r = s == 0 ? "" : "_r";
            float x = s == 0 ? .098f : -.098f;
            Matrix4f thigh = new Matrix4f(root).mul(pose.get("leg" + r)), shin = new Matrix4f(root).mul(pose.get("shin" + r));
            legs[s * 2] = new Vector3f[] {thigh.transformPosition(new Vector3f(x, .93f, 0)), thigh.transformPosition(new Vector3f(x, .50f, 0))};
            legs[s * 2 + 1] = new Vector3f[] {shin.transformPosition(new Vector3f(x, .50f, 0)), shin.transformPosition(new Vector3f(x, .06f, -.02f))};
            if (front) continue;
            // behind a knee on the ground the foot stands on its toes, under the cape
            Matrix4f foot = new Matrix4f(root).mul(pose.get("foot" + r));
            Vector3f heel = foot.transformPosition(new Vector3f(x, .05f, -.085f)), toes = foot.transformPosition(new Vector3f(x, .03f, .08f));
            float up = Motion.ramp(.06f, .16f, heel.y - toes.y);
            legs[4 + s] = new Vector3f[] {new Vector3f(legs[s * 2 + 1][1]).lerp(heel, up), new Vector3f(legs[s * 2 + 1][1]).lerp(toes, up).add(0, 1e-3f, 0)};
        }
        Vector3f[] pinned = new Vector3f[W];
        for (int i = 0; i < W; i++) pinned[i] = torso.transformPosition(sewn(i));
        acrossX = pinned[W - 1].x - pinned[0].x;
        acrossZ = pinned[W - 1].z - pinned[0].z;
        float seam = Math.max(MathHelper.sqrt(acrossX * acrossX + acrossZ * acrossZ), 1e-4f);
        acrossX /= seam;
        acrossZ /= seam;
        left = fresh ? .8f : Math.min(left + dt, .1f);
        plate = front ? new Matrix4f(root).mul(pose.get("kz0")) : null;
        off = front ? plate.invert(new Matrix4f()) : null;
        for (; left >= STEP; left -= STEP) tick(pinned, legs, torso, into, ground, scale);
        for (int i = 0; i < W; i++) put(p, i, pinned[i]);
        if (!fresh && !sound(scale)) {
            rehung++;
            last = null;
            step(pose, root, at, ground, dt);
        }
    }

    /** The most a point may move in one tick: what the wearer does, and a good swing on top. Legs and shield plate squeezing the cloth between them would otherwise speed it up without end. */
    private float limit, brake;

    private float slow(int k) {
        float x = p[k] - old[k], y = p[k + 1] - old[k + 1], z = p[k + 2] - old[k + 2], l = x * x + y * y + z * z;
        return l > limit * limit ? limit / MathHelper.sqrt(l) : 1;
    }

    /** All of it is where a cloth of this size can be. */
    private boolean sound(float scale) {
        float far = (length * 1.6f + 1) * scale;
        for (int k = 0; k < p.length; k += 3) {
            float x = p[k] - p[0], y = p[k + 1] - p[1], z = p[k + 2] - p[2];
            if (!(x * x + y * y + z * z < far * far)) return false;      // also when it is no number at all
        }
        return true;
    }

    /** How often a cloth had to be hung afresh; for the tests. */
    static int rehung;

    /** The shield that hangs before the tabard, and the way back into its space. */
    private Matrix4f plate, off;

    private void tick(Vector3f[] pinned, Vector3f[][] legs, Matrix4f torso, Matrix4f into, boolean ground, float scale) {
        for (int k = W * 3; k < p.length; k += 3) for (int a = 0, once = 0; a < 3; a++) {
            if (once++ == 0) brake = slow(k);
            float v = (p[k + a] - old[k + a]) * brake;
            old[k + a] = p[k + a];
            p[k + a] += v * .986f - (a == 1 ? 9.8f * STEP * STEP : 0);
        }
        for (int i = 0; i < W; i++) {
            put(p, i, pinned[i]);
            put(old, i, pinned[i]);
        }
        float drop = length / (H - 1) * scale;
        for (int round = 0; round < 7; round++) {
            for (int j = 0; j < H; j++) {
                float across = 2 * wide(j / (H - 1f)) / (W - 1) * (front ? 1.02f : 1.10f) * scale;
                for (int i = 0; i < W; i++) {
                    int k = j * W + i;
                    float down = drop * longer(i);
                    if (j > 0) link(k - W, k, down, 1, j == 1);
                    if (j > 0 && i + 1 < W) link(k, k + 1, across, .8f, false);
                    if (j > 0 && i + 1 < W) {
                        float d = MathHelper.sqrt(across * across + down * down);
                        link(k - W, k + 1, d, .25f, j == 1);
                        link(k - W + 1, k, d, .25f, j == 1);
                    }
                    if (j > 1) link(k - 2 * W, k, 2 * down, .10f, j == 2);
                    if (j > 0 && i >= 4) spread(k - 4, k, across * 4 * (front ? .94f : .74f), .10f);
                    if (j > 0 && i >= 10) spread(k - 10, k, across * 10 * (front ? .93f : .70f), .05f);
                }
            }
            if (round % 2 == 0) collide(legs, torso, into, ground, scale);
        }
    }

    /** Draws two points to their distance; the first may be sewn on. */
    private void link(int a, int b, float rest, float stiff, boolean fixed) {
        a *= 3;
        b *= 3;
        float x = p[b] - p[a], y = p[b + 1] - p[a + 1], z = p[b + 2] - p[a + 2], l = MathHelper.sqrt(x * x + y * y + z * z);
        if (l < 1e-6f) return;
        float f = (l - rest) / l * stiff * (fixed ? 1 : .5f);
        p[b] -= x * f; p[b + 1] -= y * f; p[b + 2] -= z * f;
        if (fixed) return;
        p[a] += x * f; p[a + 1] += y * f; p[a + 2] += z * f;
    }

    /** Thick cloth does not stay bunched up: pushes two points of a row apart when they are too close, sideways and back only. */
    private void spread(int a, int b, float least, float stiff) {
        a *= 3;
        b *= 3;
        float x = p[b] - p[a], z = p[b + 2] - p[a + 2], y = p[b + 1] - p[a + 1], l = MathHelper.sqrt(x * x + y * y + z * z);
        if (l >= least) return;
        float ax = acrossX, az = acrossZ, f = (least - l) * stiff * .5f;
        p[a] -= ax * f; p[a + 2] -= az * f;
        p[b] += ax * f; p[b + 2] += az * f;
    }

    private void collide(Vector3f[][] legs, Matrix4f torso, Matrix4f into, boolean ground, float scale) {
        Vector3f q = new Vector3f(), c = new Vector3f(), ahead = torso.transformDirection(new Vector3f(0, 0, 1));
        ahead.y = 0;
        ahead.normalize();
        for (int k = W; k < W * H; k++) {
            q.set(p[k * 3], p[k * 3 + 1], p[k * 3 + 2]);
            into.transformPosition(q, c);
            boolean moved = false;
            if (front) {
                if (c.y > .62f && c.z < belt - .012f) {
                    c.z = belt - .012f;
                    torso.transformPosition(c, q);
                    moved = true;
                }
            } else if (c.y > .62f && c.y < 1.5f) {     // cuirass, and the flared plates on the hips
                float flare = Math.max(.97f - c.y, 0) * .28f, a = .235f + flare, b = .200f + flare, e = MathHelper.sqrt(c.x * c.x / (a * a) + c.z * c.z / (b * b));
                if (e < 1 && e > 1e-4f) {
                    if (c.z > -.05f) c.z = Math.min(c.z, 0);        // it hangs behind: never let it slip round to the front
                    c.x /= e;
                    c.z /= e;
                    torso.transformPosition(c, q);
                    moved = true;
                }
            }
            for (Vector3f[] leg : legs) {
                Vector3f way = new Vector3f(leg[1]).sub(leg[0]);
                float t = MathHelper.clamp(new Vector3f(q).sub(leg[0]).dot(way) / way.lengthSquared(), 0, 1), r = .115f * scale;
                Vector3f off = new Vector3f(q).sub(new Vector3f(leg[0]).fma(t, way));
                float l = off.length();
                if (l >= r || l < 1e-5f) continue;
                if (front) {        // the thighs lift it ahead, they do not sweep it aside
                    float b = off.dot(ahead);
                    q.fma(-b + MathHelper.sqrt(Math.max(b * b + r * r - l * l, 0)), ahead);
                } else q.fma((r - l) / l, off);
                moved = true;
            }
            if (front) {
                into.transformPosition(q, c);
                float middle = (k % W / (W - 1f) * 2 - 1) * wide(k / W / (H - 1f)), least = middle - .035f, far = middle + .035f;
                if (c.x < least || c.x > far) {
                    c.x = MathHelper.clamp(c.x, least, far);
                    torso.transformPosition(c, q);
                    moved = true;
                }
            }
            if (front) {        // last word to the shield: the cloth stays behind it
                off.transformPosition(q, c);
                float x = Math.min(Math.abs(c.x), .14f);        // the plate is no wider; its curve carried on would fling away whatever strays
                float most = belt + .012f + .030f * MathHelper.clamp((.95f - c.y) / .4f, 0, 1) - (green ? 3.2f * x * x : glass ? .34f * x + 1.4f * x * x : 0);
                if (c.y > .575f && c.z > most) {
                    c.z = most;
                    plate.transformPosition(c, q);
                    moved = true;
                }
            }
            if (ground && q.y < .012f) {
                q.y = .012f;
                // the train drags over the floor
                old[k * 3] += (q.x - old[k * 3]) * .25f;
                old[k * 3 + 2] += (q.z - old[k * 3 + 2]) * .25f;
                moved = true;
            }
            if (moved) put(p, k, q);
        }
    }

    private static void put(float[] to, int k, Vector3f q) {
        to[k * 3] = q.x;
        to[k * 3 + 1] = q.y;
        to[k * 3 + 2] = q.z;
    }

    private static float spline(float a, float b, float c, float d, float t) { return b + .5f * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a))); }

    /** The fine surface through the points, and which way it faces. */
    void shape() {
        float[] rows = new float[FW * H * 3];
        for (int j = 0; j < H; j++) for (int f = 0; f < FW; f++) {
            int i = Math.min(f / FINE, W - 2), o = j * W;
            float t = f / (float) FINE - i;
            for (int a = 0; a < 3; a++) rows[(j * FW + f) * 3 + a] = spline(p[(o + Math.max(i - 1, 0)) * 3 + a], p[(o + i) * 3 + a], p[(o + i + 1) * 3 + a], p[(o + Math.min(i + 2, W - 1)) * 3 + a], t);
        }
        for (int g = 0; g < FH; g++) {
            int j = Math.min(g / FINE, H - 2);
            float t = g / (float) FINE - j;
            for (int f = 0; f < FW * 3; f++) fine[g * FW * 3 + f] = spline(rows[Math.max(j - 1, 0) * FW * 3 + f], rows[j * FW * 3 + f], rows[(j + 1) * FW * 3 + f], rows[Math.min(j + 2, H - 1) * FW * 3 + f], t);
        }
        Vector3f x = new Vector3f(), y = new Vector3f();
        for (int g = 0; g < FH; g++) for (int f = 0; f < FW; f++) {
            between(g * FW + Math.max(f - 1, 0), g * FW + Math.min(f + 1, FW - 1), x);
            between(Math.max(g - 1, 0) * FW + f, Math.min(g + 1, FH - 1) * FW + f, y);
            x.cross(y);
            if (x.lengthSquared() > 1e-20f) x.normalize();
            else x.set(0, 0, front ? 1 : -1);      // folded flat: no side to face
            put(normal, g * FW + f, x);
        }
    }

    /** Buffers kept from one frame to the next. */
    private final ByteBuffer[] rooms = new ByteBuffer[2];

    private ByteBuffer room(int i, int quads) {
        if (rooms[i] == null || rooms[i].capacity() != quads * 4 * ArmorMesh.STRIDE) {
            org.lwjgl.system.MemoryUtil.memFree(rooms[i]);
            rooms[i] = ArmorMesh.quads(quads);
        }
        return rooms[i];
    }

    void free() {
        for (int i = 0; i < rooms.length; i++) {
            org.lwjgl.system.MemoryUtil.memFree(rooms[i]);
            rooms[i] = null;
        }
    }

    /** Hands the current shape to Radiance. */
    int upload() {
        shape();
        for (float v : fine) if (!Float.isFinite(v)) return handle;       // the last good shape, or the stiff one; never the ray tracer's refusal
        if (torn != null) return handle = ArmorMesh.refresh(handle, new ByteBuffer[] {torn.mesh(fine, normal, room(0, torn.quads.length / 4))});
        if (glass) return handle = ArmorMesh.refresh(handle, pane());
        if (cords != null) return handle = ArmorMesh.refresh(handle, brocade());
        int foil = ArmorMesh.texture("foil"), relief = ArmorMesh.texture("foil_pbr");
        ByteBuffer cloth = room(0, (FW - 1) * (FH - 1)), beads = room(1, BEADS * 4);
        int n = 0;
        for (int g = 0; g < FH - 1; g++) for (int f = 0; f < FW - 1; f++) for (int c = 0; c < 4; c++) {
            int gg = g + (c == 1 || c == 2 ? 1 : 0), ff = f + (c > 1 ? 1 : 0), k = (gg * FW + ff) * 3;
            float v = gg / (FH - 1f);
            ArmorMesh.vertex(cloth, n++, fine[k], fine[k + 1], fine[k + 2], normal[k], normal[k + 1], normal[k + 2], (ff / (FW - 1f) - .5f) * 2 * half(v) / .45f, v * LENGTH / .45f, 0, foil, relief, BRIGHT);
        }
        n = 0;
        for (int b = 0; b < BEADS; b++) {
            int k = b < FH ? b * FW : b < 2 * FH ? (b - FH) * FW + FW - 1 : (FH - 1) * FW + b - 2 * FH;
            n = bead(beads, n, fine[k * 3], fine[k * 3 + 1], fine[k * 3 + 2], .0058f);
        }
        return handle = ArmorMesh.refresh(handle, new ByteBuffer[] {cloth, beads});
    }

    /** The broken lower edge of the glass: across from -1 to 1, and how far down it still hangs. The same as HEM in scripts/quartz.py. */
    private static final float[][] HEM = {{-1, .86f}, {-.90f, 1}, {-.74f, .90f}, {-.60f, .72f}, {-.46f, .84f}, {-.16f, .955f}, {-.02f, .80f}, {.14f, .90f}, {.34f, .97f}, {.56f, .78f}, {.70f, .92f}, {.88f, .985f}, {1, .84f}};
    private static final float[][] BROKEN = broken();
    private static final int QUARTZ = 12, RIM = 0xFFE1E0D7, SKIN = 0x2FAE291F;       // CAR_QUARTZ in scene/materials/car_window.glsl; pale colour, red in the lowest byte; half floats: clear .12, roughness .04

    /** Every column of the fine mesh and every corner of the edge: across and down, 0 to 1. */
    private static float[][] broken() {
        java.util.TreeSet<Float> at = new java.util.TreeSet<>();
        for (int f = 0; f < FW; f++) at.add(f / (FW - 1f));
        for (float[] h : HEM) at.add((h[0] + 1) / 2);
        return at.stream().map(u -> {
            float x = u * 2 - 1;
            int i = 0;
            while (i < HEM.length - 2 && HEM[i + 1][0] < x) i++;
            return new float[] {u, MathHelper.lerp(MathHelper.clamp((x - HEM[i][0]) / (HEM[i + 1][0] - HEM[i][0]), 0, 1), HEM[i][1], HEM[i + 1][1])};
        }).toArray(float[][]::new);
    }

    /** The sheet of glass, cut along its edge, and the bright rim all round it. */
    private ByteBuffer[] pane() {
        int picture = ArmorMesh.texture("smokeglass"), relief = ArmorMesh.texture("smokeglass_pbr"), columns = BROKEN.length, n = 0;
        float[][] at = new float[columns * FH][];
        for (int i = 0; i < columns; i++) for (int g = 0; g < FH; g++) at[g * columns + i] = on(BROKEN[i][0], BROKEN[i][1] * g / (FH - 1f));
        ByteBuffer sheet = room(0, (columns - 1) * (FH - 1));
        for (int g = 0; g < FH - 1; g++) for (int i = 0; i < columns - 1; i++) for (int c = 0; c < 4; c++) {
            int gg = g + (c == 1 || c == 2 ? 1 : 0), ii = i + (c > 1 ? 1 : 0);
            float[] q = at[gg * columns + ii];
            ArmorMesh.vertex(sheet, n++, q[0], q[1], q[2], q[3], q[4], q[5], .001f + .998f * BROKEN[ii][0], .001f + .998f * BROKEN[ii][1] * gg / (FH - 1f), 0, picture, relief, QUARTZ);
        }
        float[] round = new float[(2 * (FH - 1) + columns) * 6];
        int k = 0;
        for (int g = 0; g < FH; g++, k += 6) System.arraycopy(at[g * columns], 0, round, k, 6);
        for (int i = 1; i < columns; i++, k += 6) System.arraycopy(at[(FH - 1) * columns + i], 0, round, k, 6);
        for (int g = FH - 2; g >= 0; g--, k += 6) System.arraycopy(at[g * columns + columns - 1], 0, round, k, 6);
        ByteBuffer rim = room(1, (round.length / 6 - 1) * SIDES);
        int count = cord(rim, 0, round, .0026f, 0, 0);
        for (int i = 0; i < count; i++) rim.putInt(i * ArmorMesh.STRIDE + 24, RIM).putInt(i * ArmorMesh.STRIDE + 36, SKIN).putInt(i * ArmorMesh.STRIDE + 44, ArmorMesh.MARKER | QUARTZ | ArmorMesh.DRY);
        return new ByteBuffer[] {sheet, rim};
    }

    /** Embossed cloth with gold cord along the border. */
    private ByteBuffer[] brocade() {
        String picture = !green ? "damask" : front ? "emtabard" : "emcape", metal = green ? "rosegold" : "trimgold";
        int weave = ArmorMesh.texture(picture), relief = ArmorMesh.texture(picture + "_pbr"), gold = ArmorMesh.texture(metal), worn = ArmorMesh.texture(metal + "_pbr"), n = 0;
        ByteBuffer cloth = room(0, (FW - 1) * (FH - 1));
        for (int g = 0; g < FH - 1; g++) for (int f = 0; f < FW - 1; f++) for (int c = 0; c < 4; c++) {
            int gg = g + (c == 1 || c == 2 ? 1 : 0), ff = f + (c > 1 ? 1 : 0), k = (gg * FW + ff) * 3;
            float v = gg / (FH - 1f);
            ArmorMesh.vertex(cloth, n++, fine[k], fine[k + 1], fine[k + 2], normal[k], normal[k + 1], normal[k + 2], green ? .001f + .998f * ff / (FW - 1f) : (ff / (FW - 1f) - .5f) * 2 * wide(v) / TILE,
                green ? .001f + .998f * v * (front ? 1 - .085f * Math.abs(ff / (FW - 1f) * 2 - 1) : 1) : v * length / TILE, 0, weave, relief, ArmorMesh.KIND_TRIM);
        }
        java.util.List<float[]> paths = new java.util.ArrayList<>();
        int quads = 0;
        for (float[] c : cords) {
            float[] p = finer(c);
            paths.add(p);
            quads += (p.length / 6 - 1) * SIDES;
        }
        ByteBuffer cord = room(1, quads);
        n = 0;
        for (int l = 0; l < paths.size(); l++) n = cord(cord, n, paths.get(l), l == 0 ? front ? .0026f : .0036f : front ? .0015f : .0018f, gold, worn);
        return new ByteBuffer[] {cloth, cord};
    }

    private static final int SIDES = 6;
    private static final float TILE = .44f;

    /** Places and normals along a line on the cloth, a point every step of the fine mesh. */
    private float[] finer(float[] line) {
        java.util.List<float[]> out = new java.util.ArrayList<>();
        for (int i = 0; i + 3 < line.length; i += 2) {
            float du = line[i + 2] - line[i], dv = line[i + 3] - line[i + 1];
            int steps = Math.max(1, MathHelper.ceil(Math.max(Math.abs(du) * (FW - 1), Math.abs(dv) * (FH - 1))));
            for (int s = i == 0 ? 0 : 1; s <= steps; s++) out.add(on(line[i] + du * s / steps, line[i + 1] + dv * s / steps));
        }
        float[] flat = new float[out.size() * 6];
        for (int i = 0; i < out.size(); i++) System.arraycopy(out.get(i), 0, flat, i * 6, 6);
        return flat;
    }

    private float[] on(float u, float v) {
        float x = MathHelper.clamp(u, 0, 1) * (FW - 1), y = MathHelper.clamp(v, 0, 1) * (FH - 1);
        int i = Math.min((int) x, FW - 2), j = Math.min((int) y, FH - 2), o = (j * FW + i) * 3;
        x -= i;
        y -= j;
        float[] r = new float[6];
        for (int q = 0; q < 3; q++) {
            r[q] = MathHelper.lerp(y, MathHelper.lerp(x, fine[o + q], fine[o + 3 + q]), MathHelper.lerp(x, fine[o + FW * 3 + q], fine[o + FW * 3 + 3 + q]));
            r[3 + q] = MathHelper.lerp(y, MathHelper.lerp(x, normal[o + q], normal[o + 3 + q]), MathHelper.lerp(x, normal[o + FW * 3 + q], normal[o + FW * 3 + 3 + q]));
        }
        return r;
    }

    private static int cord(ByteBuffer out, int n, float[] p, float r, int gold, int worn) {
        int count = p.length / 6;
        float[] ring = new float[count * SIDES * 6], along = new float[count];
        Vector3f t = new Vector3f(), up = new Vector3f(), b = new Vector3f();
        for (int i = 0; i < count; i++) {
            int a = Math.max(i - 1, 0) * 6, c = Math.min(i + 1, count - 1) * 6, o = i * 6;
            t.set(p[c] - p[a], p[c + 1] - p[a + 1], p[c + 2] - p[a + 2]);
            if (t.lengthSquared() < 1e-12f) t.set(0, 1, 0);
            t.normalize();
            up.set(p[o + 3], p[o + 4], p[o + 5]);
            up.sub(new Vector3f(t).mul(up.dot(t)));
            if (up.lengthSquared() < 1e-8f) up.set(t.y, t.z, t.x).cross(t);
            up.normalize();
            t.cross(up, b);
            if (i > 0) along[i] = along[i - 1] + MathHelper.sqrt((p[o] - p[o - 6]) * (p[o] - p[o - 6]) + (p[o + 1] - p[o - 5]) * (p[o + 1] - p[o - 5]) + (p[o + 2] - p[o - 4]) * (p[o + 2] - p[o - 4]));
            for (int s = 0; s < SIDES; s++) {
                float w = s * MathHelper.TAU / SIDES, x = MathHelper.cos(w), y = MathHelper.sin(w);
                int k = (i * SIDES + s) * 6;
                for (int q = 0; q < 3; q++) ring[k + q] = p[o + q] + r * (ring[k + 3 + q] = up.get(q) * x + b.get(q) * y);
            }
        }
        for (int i = 0; i < count - 1; i++) for (int s = 0; s < SIDES; s++) for (int c = 0; c < 4; c++) {
            int ii = i + (c == 1 || c == 2 ? 1 : 0), ss = s + (c > 1 ? 1 : 0), k = (ii * SIDES + ss % SIDES) * 6;
            ArmorMesh.vertex(out, n++, ring[k], ring[k + 1], ring[k + 2], ring[k + 3], ring[k + 4], ring[k + 5], ss * .01f, along[ii] / .4f, 0, gold, worn, BRIGHT);
        }
        return n;
    }

    private void between(int a, int b, Vector3f out) { out.set(fine[b * 3] - fine[a * 3], fine[b * 3 + 1] - fine[a * 3 + 1], fine[b * 3 + 2] - fine[a * 3 + 2]); }

    /** A small bright drop: a cube's four sides, shaded round. */
    private static int bead(ByteBuffer out, int n, float x, float y, float z, float r) {
        for (int s = 0; s < 4; s++) for (int c = 0; c < 4; c++) {
            float a = (s + (c > 1 ? 1 : 0)) * MathHelper.HALF_PI, h = c == 1 || c == 2 ? -1 : 1, nx = MathHelper.sin(a), nz = MathHelper.cos(a);
            ArmorMesh.vertex(out, n++, x + nx * r, y + h * r * .8f, z + nz * r, nx * .8f, h * .6f, nz * .8f, 0, 0, BEAD, 0, 0, BRIGHT);
        }
        return n;
    }

    /** Gives the mesh back; always true. */
    boolean drop() {
        if (handle != -1) ArmorMesh.release(handle);
        handle = -1;
        free();
        return true;
    }

    /** Old burlap: the outline of holes, slits and a ragged hem, cut out of the cloth once, and the loose threads along it. */
    private static final class Torn {
        private static final int PART = 3, GU = (FW - 1) * PART, GV = (FH - 1) * PART;     // each cell of the fine mesh in so many parts, but only where an edge runs through it
        private static Torn only, rags, strips;
        private final java.util.function.UnaryOperator<Float> half;
        private final float length, tatter;
        private final int salt;
        private final float[][] slits, holes;
        private final String picture;
        /** Points on the cloth, across and down, 0 to 1; four indices to a quad. */
        private final float[] at;
        private final int[] quads;

        static Torn shape() { return only == null ? only = new Torn(Cape::half, LENGTH, 1, 0, SLITS, HOLES, "burlap") : only; }

        /** The magma knight's skirt: long tatters, burnt through here and there. */
        static Torn rags() {
            return rags == null ? rags = new Torn(Cape::round, RAGS, 1.5f, 40, new float[][] {{.05f, .34f, .030f}, {.15f, .22f, .018f}, {.24f, .47f, .020f}, {.36f, .26f, .026f}, {.45f, .52f, .016f}, {.55f, .30f, .024f}, {.66f, .45f, .020f}, {.75f, .20f, .022f}, {.85f, .50f, .018f}, {.95f, .36f, .030f}},
                new float[][] {{.12f, .55f, .022f, .040f}, {.31f, .62f, .026f, .050f}, {.50f, .44f, .014f, .026f}, {.60f, .70f, .024f, .044f}, {.71f, .52f, .018f, .034f}, {.90f, .48f, .024f, .030f}, {.40f, .80f, .018f, .036f}}, "bloodcloth") : rags;
        }

        /** What is left of his tabard: three long strips. */
        static Torn strips() {
            return strips == null ? strips = new Torn(Cape::strip, STRIPS, 1.1f, 80, new float[][] {{.10f, .22f, .10f}, {.34f, .50f, .045f}, {.52f, .14f, .07f}, {.69f, .58f, .040f}, {.90f, .30f, .09f}},
                new float[][] {{.50f, .58f, .010f, .026f}, {.20f, .50f, .009f, .020f}, {.84f, .40f, .008f, .018f}}, "bloodcloth") : strips;
        }

        private static float hash(int n) {
            n = (n << 13) ^ n;
            return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / 2147483647f;
        }

        private static float noise(float x, int seed) {
            int i = MathHelper.floor(x);
            float t = x - i;
            return MathHelper.lerp(t * t * (3 - 2 * t), hash(i + seed * 971), hash(i + 1 + seed * 971));
        }

        /** Across, depth in metres, half width of each slit in the hem; and across, down, half sizes (metres) of each hole. */
        private static final float[][] SLITS = {{.09f, .20f, .020f}, {.23f, .09f, .012f}, {.36f, .31f, .016f}, {.52f, .11f, .022f}, {.64f, .24f, .014f}, {.79f, .13f, .018f}, {.91f, .28f, .022f}},
            HOLES = {{.18f, .74f, .035f, .055f}, {.83f, .80f, .045f, .034f}, {.45f, .86f, .022f, .030f}, {.70f, .62f, .016f, .028f}, {.31f, .56f, .012f, .020f}, {.93f, .52f, .020f, .045f}, {.58f, .925f, .030f, .018f}};

        /** Metres from the nearest edge, positive on the cloth. */
        private float inside(float u, float v) {
            float wide = 2 * half.apply(v), down = (1 - v) * length;
            float side = .012f + .020f * v * noise(v * 34, 1 + salt) + .034f * v * v * noise(v * 9, 2 + salt), other = .012f + .020f * v * noise(v * 31, 3 + salt) + .034f * v * v * noise(v * 8, 4 + salt);
            float hem = .028f + tatter * (.070f * noise(u * 9, 5 + salt) + .030f * noise(u * 37, 6 + salt) + .012f * noise(u * 90, 7 + salt));
            for (float[] s : slits) hem += s[1] * (float) Math.pow(Math.max(0, 1 - Math.abs(u - s[0] + .010f * (noise(v * 26, 8 + salt) - .5f)) / s[2]), .7);
            float d = Math.min(Math.min(u * wide - side, (1 - u) * wide - other), down - hem);
            for (float[] h : holes) {
                float x = (u - h[0]) * wide / h[2], y = (v - h[1]) * length / h[3], a = (float) Math.atan2(y, x), r = MathHelper.sqrt(x * x + y * y);
                d = Math.min(d, (r - .72f - .45f * noise((a + MathHelper.PI) * 2.2f, 11) - .20f * noise((a + MathHelper.PI) * 7, 12)) * Math.min(h[2], h[3]));
            }
            return d;
        }

        private Torn(java.util.function.UnaryOperator<Float> half, float length, float tatter, int salt, float[][] slits, float[][] holes, String picture) {
            this.half = half;
            this.length = length;
            this.tatter = tatter;
            this.salt = salt;
            this.slits = slits;
            this.holes = holes;
            this.picture = picture;
            java.util.List<float[]> points = new java.util.ArrayList<>();
            java.util.List<int[]> faces = new java.util.ArrayList<>();
            java.util.Map<Long, Integer> known = new java.util.HashMap<>();
            java.util.List<float[]> rim = new java.util.ArrayList<>();
            float[] d = new float[(GU + 1) * (GV + 1)];
            for (int j = 0; j <= GV; j++) for (int i = 0; i <= GU; i++) d[j * (GU + 1) + i] = inside(i / (float) GU, j / (float) GV);
            int[] poly = new int[8];
            boolean[] whole = new boolean[GU * GV];
            for (int j = 0; j < GV; j += PART) for (int i = 0; i < GU; i += PART) {
                boolean[] on = new boolean[PART * PART];
                boolean all = true;
                for (int y = 0; y < PART; y++) for (int x = 0; x < PART; x++) {
                    int o = (j + y) * (GU + 1) + i + x;
                    all &= on[y * PART + x] = d[o] > 0 && d[o + 1] > 0 && d[o + GU + 1] > 0 && d[o + GU + 2] > 0;
                }
                if (all) faces.add(block(points, known, i, j, PART, PART));
                else for (int y = 0; y < PART; y++) for (int x = 0; x < PART; x++) {        // what is whole beside the edge, in strips
                    int far = x;
                    while (far < PART && on[y * PART + far]) far++;
                    if (far == x) continue;
                    faces.add(block(points, known, i + x, j + y, far - x, 1));
                    x = far;
                }
                for (int y = 0; y < PART; y++) for (int x = 0; x < PART; x++) whole[(j + y) * GU + i + x] = on[y * PART + x];
            }
            for (int j = 0; j < GV; j++) for (int i = 0; i < GU; i++) {
                if (whole[j * GU + i]) continue;
                int[] c = {j * (GU + 1) + i, (j + 1) * (GU + 1) + i, (j + 1) * (GU + 1) + i + 1, j * (GU + 1) + i + 1};
                int n = 0, cuts = 0;
                float[][] cut = new float[4][];
                for (int k = 0; k < 4; k++) {
                    int a = c[k], b = c[(k + 1) % 4];
                    if (d[a] > 0) poly[n++] = point(points, known, a, a, 0);
                    if (d[a] > 0 == d[b] > 0) continue;
                    int lo = Math.min(a, b), hi = Math.max(a, b);
                    poly[n] = point(points, known, lo, hi, d[lo] / (d[lo] - d[hi]));
                    cut[cuts++] = points.get(poly[n++]);
                }
                for (int k = 1; k + 1 < n; k += 2) faces.add(new int[] {poly[0], poly[k], poly[k + 1], poly[Math.min(k + 2, n - 1)]});
                if (cuts == 2) rim.add(new float[] {cut[0][0], cut[0][1], cut[1][0], cut[1][1]});
            }
            int seed = 0;
            for (float[] r : rim) for (int k = 0; k < 2; k++) {
                if (hash(seed * 41 + 5) > .82f && seed++ >= 0) continue;      // as many as with the coarser edge they were made for
                float t = hash(++seed * 7), u = MathHelper.lerp(t, r[0], r[2]), v = MathHelper.lerp(t, r[1], r[3]), wide = 2 * half.apply(v), e = .004f;
                float gx = -(inside(u + e / wide, v) - inside(u - e / wide, v)), gy = -(inside(u, v + e / length) - inside(u, v - e / length)), l = MathHelper.sqrt(gx * gx + gy * gy);
                if (l < 1e-6f) continue;
                float a = (hash(seed * 13) - .5f) * 1.5f, ca = MathHelper.cos(a), sa = MathHelper.sin(a), x = (gx * ca - gy * sa) / l, y = (gx * sa + gy * ca) / l + .25f, far = .006f + .024f * (float) Math.pow(hash(seed * 29), 3), w = .0008f;
                int o = points.size();
                float[][] q = {{-.004f, 1}, {-.004f, -1}, {far, -.5f}, {far, .5f}};
                for (float[] s : q) points.add(new float[] {MathHelper.clamp(u + (x * s[0] - y * w * s[1]) / wide, 0, 1), MathHelper.clamp(v + (y * s[0] + x * w * s[1]) / length, 0, 1)});
                faces.add(new int[] {o, o + 1, o + 2, o + 3});
            }
            at = new float[points.size() * 2];
            for (int k = 0; k < points.size(); k++) System.arraycopy(points.get(k), 0, at, k * 2, 2);
            quads = new int[faces.size() * 4];
            for (int k = 0; k < faces.size(); k++) System.arraycopy(faces.get(k), 0, quads, k * 4, 4);
        }

        private static int[] block(java.util.List<float[]> points, java.util.Map<Long, Integer> known, int i, int j, int wide, int high) {
            int a = j * (GU + 1) + i, b = (j + high) * (GU + 1) + i;
            return new int[] {point(points, known, a, a, 0), point(points, known, b, b, 0), point(points, known, b + wide, b + wide, 0), point(points, known, a + wide, a + wide, 0)};
        }

        private static int point(java.util.List<float[]> points, java.util.Map<Long, Integer> known, int a, int b, float t) {
            return known.computeIfAbsent((long) a << 32 | b, k -> {
                float u = a % (GU + 1), v = a / (GU + 1), u1 = b % (GU + 1), v1 = b / (GU + 1);
                points.add(new float[] {MathHelper.lerp(t, u, u1) / GU, MathHelper.lerp(t, v, v1) / GV});
                return points.size() - 1;
            });
        }

        ByteBuffer mesh(float[] fine, float[] normal, ByteBuffer out) {
            int n = at.length / 2, weave = ArmorMesh.texture(picture), relief = ArmorMesh.texture(picture + "_pbr");
            float[] p = new float[n * 6];
            for (int k = 0; k < n; k++) {
                float x = at[k * 2] * (FW - 1), y = at[k * 2 + 1] * (FH - 1);
                int i = Math.min((int) x, FW - 2), j = Math.min((int) y, FH - 2), o = (j * FW + i) * 3;
                x -= i;
                y -= j;
                float a = (1 - x) * (1 - y), b = x * (1 - y), c = (1 - x) * y, e = x * y;
                for (int q = 0; q < 3; q++) {
                    p[k * 6 + q] = a * fine[o + q] + b * fine[o + 3 + q] + c * fine[o + FW * 3 + q] + e * fine[o + FW * 3 + 3 + q];
                    p[k * 6 + 3 + q] = a * normal[o + q] + b * normal[o + 3 + q] + c * normal[o + FW * 3 + q] + e * normal[o + FW * 3 + 3 + q];
                }
            }
            for (int c = 0; c < quads.length; c++) {
                int k = quads[c], o = k * 6;
                float v = at[k * 2 + 1], l = MathHelper.sqrt(p[o + 3] * p[o + 3] + p[o + 4] * p[o + 4] + p[o + 5] * p[o + 5]) + 1e-6f;
                ArmorMesh.vertex(out, c, p[o], p[o + 1], p[o + 2], p[o + 3] / l, p[o + 4] / l, p[o + 5] / l, (at[k * 2] - .5f) * 2 * half.apply(v) / .8f, v * length / .8f, 0, weave, relief, ArmorMesh.KIND_TRIM);
            }
            return out;
        }
    }
}
