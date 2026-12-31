package dev.hyperarmor.client;

import dev.hyperarmor.combat.Caldera;
import dev.hyperarmor.combat.Cut;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/** Lava on the ground and in the air: the cracks the magma knight's sword opens, the trail of his surge, the eruption and the rocks it throws. Real geometry that shines, only to be seen; what it does to anybody is decided in {@link Caldera}. */
final class Rifts {
    private static final int LAVA = 13, STONE = 0xFF0B0A0C;
    private static final float LASTS = Caldera.BURNS / 20f, JOINT = .13f, TILE = .26f, FOUNTAIN = 1.3f;
    private static final List<Rifts> ALL = new ArrayList<>();
    private static final Map<Integer, Rifts> TRAILS = new HashMap<>();
    private static int serial;

    /** A joint of a crack: middle, across, the ragged half widths left and right, seconds until the crack gets there, how high its lip stands. */
    private record Joint(float x, float y, float z, float ax, float az, float left, float right, float when, float lip) {}
    private record Tongue(float x, float y, float z, float tall, float turn, float when) {}
    /** A slab of the crust, broken up and tilted. */
    private record Slab(float x, float y, float z, float ax, float az, float size, float tilt, float when, float turn) {}
    private record Drop(float vx, float vy, float vz, float size, long shape) {}

    final Vec3d at;
    final int id = serial++ & 0xFFFFF, owner;
    private final long start, cutStart;
    private final Random dice;
    private final List<List<Joint>> cracks = new ArrayList<>();
    private final List<Tongue> tongues = new ArrayList<>();
    private final List<Slab> slabs = new ArrayList<>();
    private final List<Drop> drops = new ArrayList<>();
    private Vec3d to;
    private float flight;
    private int handle = -1;

    private Rifts(LivingEntity e, long cutStart, float late) {
        at = e.getPos();
        owner = e.getId();
        this.cutStart = cutStart;
        start = cutStart + (long) (late * 1e9);
        dice = Random.create(cutStart ^ owner);
    }

    /** Called for everybody seen making the stroke, once it has landed. */
    static void open(LivingEntity e, Cut cut, long cutStart) {
        for (Rifts r : ALL) if (r.owner == e.getId() && r.cutStart == cutStart) return;
        Rifts r = new Rifts(e, cutStart, cut.hit / 20f);
        ClientWorld w = (ClientWorld) e.getWorld();
        float yaw = -e.getYaw() * MathHelper.RADIANS_PER_DEGREE, first = (float) Caldera.BEGINS - .5f;
        if (cut == Cut.RIFT) r.grow(w, 0, 0, yaw, first, Caldera.LONG + .5f, .125f, 0, 0);
        else if (cut == Cut.TORRENT) for (int i = -1; i <= 1; i++) r.grow(w, 0, 0, yaw - i * Caldera.FAN * MathHelper.RADIANS_PER_DEGREE, first, Caldera.SHORT + .4f, .085f, 0, 0);
        else {
            float turn = r.dice.nextFloat() * MathHelper.TAU;
            for (int i = 0; i < 9; i++) r.grow(w, 0, 0, turn + (i + r.dice.nextFloat() * .5f) * MathHelper.TAU / 9, .25f, 3.4f + r.dice.nextFloat() * 1.3f, .105f, 0, 0);
            for (int i = 0; i < 26; i++) {
                float a = r.dice.nextFloat() * MathHelper.TAU, v = 1.2f + r.dice.nextFloat() * 2.6f;
                r.drops.add(new Drop(MathHelper.sin(a) * v, 4.2f + r.dice.nextFloat() * 4.2f, MathHelper.cos(a) * v, .028f + .055f * r.dice.nextFloat() * r.dice.nextFloat(), r.dice.nextLong()));
            }
            for (int i = 0; i < 16; i++) {      // a ring of fire around him, never through him
                float a = (i + r.dice.nextFloat() * .6f) * MathHelper.TAU / 16, d = .95f + r.dice.nextFloat() * .75f, x = MathHelper.sin(a) * d, z = MathHelper.cos(a) * d, y = Cracks.floor(w, r.at, x, z, 0);
                if (!Float.isNaN(y)) r.tongues.add(new Tongue(x, y, z, .75f + r.dice.nextFloat() * .85f, r.dice.nextFloat() * MathHelper.TAU, r.dice.nextFloat() * .12f));
            }
        }
        ALL.add(r);
    }

    /** The surge: a joint more for every stretch he covers. */
    static void trail(LivingEntity e, long stepStart) {
        Rifts r = TRAILS.get(e.getId());
        if (r == null || r.cutStart != stepStart) {
            TRAILS.put(e.getId(), r = new Rifts(e, stepStart, 0));
            r.cracks.add(new ArrayList<>());
            ALL.add(r);
        }
        List<Joint> c = r.cracks.getFirst();
        Vec3d now = e.getPos().subtract(r.at);
        float x = (float) now.x, z = (float) now.z, dx, dz;
        if (c.isEmpty()) {
            Vec3d way = Vec3d.fromPolar(0, e.getYaw());
            dx = (float) way.x;
            dz = (float) way.z;
        } else {
            Joint j = c.getLast();
            dx = x - j.x;
            dz = z - j.z;
        }
        float l = MathHelper.sqrt(dx * dx + dz * dz);
        if (!c.isEmpty() && (l < JOINT || l > 3)) return;
        int n = c.isEmpty() ? 1 : (int) (l / JOINT);
        Joint from = c.isEmpty() ? null : c.getLast();
        for (int i = 1; i <= n; i++) {
            float px = from == null ? x : from.x + dx * i / n, pz = from == null ? z : from.z + dz * i / n, y = Cracks.floor((ClientWorld) e.getWorld(), r.at, px, pz, from == null ? 0 : c.getLast().y);
            if (Float.isNaN(y)) return;
            float wide = .20f + .10f * MathHelper.sin(c.size() * .7f) * r.dice.nextFloat();
            r.joint(c, px, y, pz, dx / l, dz / l, wide, r.age());
        }
    }

    /** A rock on its way; it starts where the sword went in. */
    static void rock(int from, Vec3d to, int ticks) {
        ClientWorld w = MinecraftClient.getInstance().world;
        if (w == null || !(w.getEntityById(from) instanceof LivingEntity e)) return;
        Rifts r = new Rifts(e, System.nanoTime(), 0);
        r.to = to.subtract(r.at);
        r.flight = ticks / 20f;
        ALL.add(r);
    }

    static List<Rifts> all() {
        ALL.removeIf(r -> r.age() > (r.to != null ? r.flight : LASTS) && r.drop());
        TRAILS.values().removeIf(r -> !ALL.contains(r));
        return ALL;
    }

    /** The renderer has thrown all geometry away with the world. */
    static void forget() {
        ALL.clear();
        TRAILS.clear();
    }

    private float age() { return (System.nanoTime() - start) / 1e9f; }

    /** Below 0 the stream skins over (see CAR_LAVA): hot when it opens, dark before it closes. */
    float temper() {
        float t = age();
        return to != null ? .4f : .55f * (float) Math.exp(-Math.max(t, 0) * 2.5f) - .80f * Motion.ramp(LASTS - 2.1f, LASTS - .3f, t);
    }

    private boolean drop() {
        if (handle != -1) ArmorMesh.release(handle);
        handle = -1;
        return true;
    }

    private void joint(List<Joint> c, float x, float y, float z, float dx, float dz, float wide, float when) {
        c.add(new Joint(x, y, z, dz, -dx, wide * (.55f + .75f * dice.nextFloat()), wide * (.55f + .75f * dice.nextFloat()), when, .012f + .030f * dice.nextFloat()));
        if (dice.nextFloat() < .24f) tongues.add(new Tongue(x + dz * (dice.nextFloat() - .5f) * wide, y, z - dx * (dice.nextFloat() - .5f) * wide, .13f + .30f * dice.nextFloat() * (.4f + wide * 5), dice.nextFloat() * MathHelper.TAU, when));
        if (dice.nextFloat() < .42f) {
            float side = dice.nextBoolean() ? 1 : -1, off = wide * (1.05f + .5f * dice.nextFloat());
            slabs.add(new Slab(x + dz * side * off, y, z - dx * side * off, dz * side, -dx * side, (.05f + .10f * dice.nextFloat()) * (.5f + wide * 4), .35f + .75f * dice.nextFloat(), when, (dice.nextFloat() - .5f) * 1.3f));
        }
    }

    /** One crack from "first" to "length" metres off the middle. It wanders but comes back to its way, for that is where it burns. */
    private void grow(ClientWorld world, float x0, float z0, float way, float first, float length, float wide, float when, int depth) {
        List<Joint> c = new ArrayList<>();
        cracks.add(c);
        float off = 0, drift = 0, y = 0, px = x0 + MathHelper.sin(way) * first, pz = z0 + MathHelper.cos(way) * first;
        for (float d = first; d < length; d += JOINT) {
            drift = drift * .82f + (dice.nextFloat() - .5f) * .075f - off * .05f;
            off += drift;
            float x = x0 + MathHelper.sin(way) * d + MathHelper.cos(way) * off, z = z0 + MathHelper.cos(way) * d - MathHelper.sin(way) * off, ny = Cracks.floor(world, at, x, z, y);
            if (Float.isNaN(ny) || Math.abs(ny - y) > .6f && d > first) return;
            y = ny;
            float dx = x - px, dz = z - pz, l = MathHelper.sqrt(dx * dx + dz * dz);
            if (l < 1e-4f) { dx = MathHelper.sin(way); dz = MathHelper.cos(way); l = 1; }
            float part = (d - first) / (length - first), w = wide * Math.min(1, .35f + part * 6) * (1 - .8f * part * part * part), t = when + (d - first) / 20;
            joint(c, x, y, z, dx / l, dz / l, w, t);
            if (depth == 0 && dice.nextFloat() < .13f) grow(world, x, z, way + (dice.nextBoolean() ? 1 : -1) * (.6f + dice.nextFloat() * .6f), 0, (.35f + dice.nextFloat() * .65f), wide * .38f, t, 1);
            px = x;
            pz = z;
        }
    }

    int upload(Vec3d camera) {
        float t = Math.max(age(), 0);
        if (to != null) return rock(t, camera.subtract(at));
        float shut = Motion.ramp(LASTS - 1.1f, LASTS, t), cool = 1;
        int strips = 0;
        for (List<Joint> c : cracks) strips += Math.max(c.size() - 1, 0) * 6;
        ByteBuffer b = ArmorMesh.quads(strips + slabs.size() * 5 + tongues.size() * 18 + drops.size() * 24);
        int n = 0, colour = ArmorMesh.texture("lavapool"), detail = ArmorMesh.texture("lavapool_pbr"), bank = ArmorMesh.texture("lavaflow"), bankDetail = ArmorMesh.texture("lavaflow_pbr");
        float[][] a = new float[7][3], z = new float[7][3];
        for (List<Joint> c : cracks) for (int i = 0; i + 1 < c.size(); i++) {
            Joint p = c.get(i), q = c.get(i + 1);
            if (q.when > t) continue;
            float fresh = (float) Math.exp(-(t - q.when) * 2.2f);
            ring(p, (float) Math.sqrt(Math.min((t - p.when) / .16f, 1)) * (1 - shut) * (1 + .35f * fresh), a);
            ring(q, (float) Math.sqrt(Math.min((t - q.when) / .16f, 1)) * (1 - shut) * (1 + .35f * fresh), z);
            for (int k = 0; k < 6; k++) {
                int rim = Math.min(k, 5 - k);
                int skin = hot((rim == 0 ? .015f : rim == 1 ? .42f : .86f) * cool + (rim > 0 ? .14f * fresh : 0), rim == 0 ? .8f : .35f);
                float up = a[k + 1][1] - a[k][1], over = Math.max(MathHelper.sqrt((a[k + 1][0] - a[k][0]) * (a[k + 1][0] - a[k][0]) + (a[k + 1][2] - a[k][2]) * (a[k + 1][2] - a[k][2])), 1e-4f), l = MathHelper.sqrt(up * up + over * over);
                float nx = -p.ax * up / l, ny = over / l, nz = -p.az * up / l;
                if (rim == 2) {      // the stream itself: molten texture that creeps outwards
                    float u0 = (i * JOINT - t * .05f) / TILE, u1 = u0 + JOINT / TILE, v0 = (k - 3) * .5f * (p.left + p.right) / TILE + p.when * 7, v1 = v0 + .5f * (p.left + p.right) / TILE;
                    float[][] c4 = {a[k], z[k], z[k + 1], a[k + 1]}, uv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
                    for (int m = 0; m < 4; m++) ArmorMesh.vertex(b, n++, c4[m][0], c4[m][1], c4[m][2], nx, ny, nz, uv[m][0], uv[m][1], skin, colour, detail, LAVA);
                    continue;
                }
                if (rim == 1) {      // the banks: cold ridge outside, eaten into from the hot side
                    float v0 = i * JOINT / .5f + p.when * 3, v1 = v0 + JOINT / .5f, out = k == 1 ? .12f : .90f, in = k == 1 ? .90f : .12f;
                    float[][] c4 = {a[k], z[k], z[k + 1], a[k + 1]}, uv = {{out, v0}, {out, v1}, {in, v1}, {in, v0}};
                    for (int m = 0; m < 4; m++) ArmorMesh.vertex(b, n++, c4[m][0], c4[m][1], c4[m][2], nx, ny, nz, uv[m][0], uv[m][1], skin, bank, bankDetail, LAVA);
                    continue;
                }
                n = put(b, n, a[k], nx, ny, nz, skin);
                n = put(b, n, z[k], nx, ny, nz, skin);
                n = put(b, n, z[k + 1], nx, ny, nz, skin);
                n = put(b, n, a[k + 1], nx, ny, nz, skin);
            }
        }
        for (Slab s : slabs) if (s.when < t) n = slab(b, n, s, Math.min((t - s.when) / .12f, 1) * (1 - shut), cool);
        for (Tongue f : tongues) {
            float old = t - f.when;
            if (old <= 0) continue;
            float beat = .55f + .45f * MathHelper.sin(t * 7 + f.turn * 5) * MathHelper.sin(t * 4.3f + f.turn), burst = 1.9f * (float) Math.exp(-old * 3.2f), near = MathHelper.clamp(((float) Math.hypot(camera.x - at.x - f.x, camera.z - at.z - f.z) - .5f) / 2, 0, 1);
            float tall = f.tall * Math.min(old / .08f, 1) * (burst + (drops.isEmpty() || f.tall < .6f ? .75f * beat : .16f * beat)) * (1 - shut);
            n = tongue(b, n, f.x, f.y - .01f, f.z, tall, (.012f + tall * .055f) * near, f.turn, t);
        }
        for (Drop d : drops) {
            float y = d.vy * t - 9 * t * t;
            if (t > FOUNTAIN || y < -.05f) continue;
            n = lump(b, n, d.vx * t, y + .2f, d.vz * t, d.size * Math.min(1, t * 12), d.shape, 6, 4, .55f);
        }
        return handle = ArmorMesh.update(handle, new ByteBuffer[] {b});
    }

    /** Across a crack: crust, lip, the glowing slope, the stream. */
    private static void ring(Joint j, float open, float[][] out) {
        float[] far = {-1.50f, -1.12f, -.50f, 0, .50f, 1.12f, 1.50f}, high = {.003f, 1, .30f, .18f, .30f, 1, .003f};
        for (int k = 0; k < 7; k++) {
            float w = (k < 3 ? j.left : j.right) * far[k] * open;
            out[k][0] = j.x + j.ax * w;
            out[k][1] = j.y + (k == 0 || k == 6 ? .003f : .004f + j.lip * high[k] * open);
            out[k][2] = j.z + j.az * w;
        }
    }

    private static int slab(ByteBuffer b, int n, Slab s, float up, float cool) {
        float c = MathHelper.cos(s.turn), k = MathHelper.sin(s.turn), ax = s.ax * c - s.az * k, az = s.ax * k + s.az * c, bx = -az, bz = ax, tilt = s.tilt * up, r = s.size * Math.min(up * 2, 1), rise = MathHelper.sin(tilt) * r, run = MathHelper.cos(tilt) * r, th = r * .28f;
        // the edge at the crack stands up, the other stays down
        float[][] low = {{s.x + bx * r * .6f, s.y + rise, s.z + bz * r * .6f}, {s.x - bx * r * .5f, s.y + rise * .9f, s.z - bz * r * .5f}, {s.x + ax * run - bx * r * .35f, s.y, s.z + az * run - bz * r * .35f}, {s.x + ax * run + bx * r * .45f, s.y, s.z + az * run + bz * r * .45f}};
        int stone = hot(.01f, .85f), ember = hot(.40f * cool, .5f);
        float ux = ax * MathHelper.sin(tilt), uy = MathHelper.cos(tilt), uz = az * MathHelper.sin(tilt);
        for (int i : new int[] {0, 3, 2, 1}) n = put(b, n, new float[] {low[i][0] + ux * th, low[i][1] + uy * th, low[i][2] + uz * th}, ux, uy, uz, stone);
        for (int i = 0; i < 4; i++) {
            float[] p = low[i], q = low[(i + 1) % 4];
            float ex = q[0] - p[0], ez = q[2] - p[2], l = Math.max(MathHelper.sqrt(ex * ex + ez * ez), 1e-4f), mx = (p[0] + q[0]) / 2 - s.x - ax * run / 2, mz = (p[2] + q[2]) / 2 - s.z - az * run / 2, nx = ez / l, nz = -ex / l;
            if (nx * mx + nz * mz < 0) { nx = -nx; nz = -nz; }
            int skin = i == 0 ? ember : stone;
            n = put(b, n, p, nx, 0, nz, skin);
            n = put(b, n, q, nx, 0, nz, skin);
            n = put(b, n, new float[] {q[0] + ux * th, q[1] + uy * th, q[2] + uz * th}, nx, 0, nz, skin);
            n = put(b, n, new float[] {p[0] + ux * th, p[1] + uy * th, p[2] + uz * th}, nx, 0, nz, skin);
        }
        return n;
    }

    /** A flame: broad at the foot, drawn out and cooler towards its tip. */
    private static int tongue(ByteBuffer b, int n, float x, float y, float z, float tall, float wide, float turn, float time) {
        float[][] was = null;
        for (int j = 0; j <= 6; j++) {
            float t = j / 6f, r = wide * (1 - t) * (.6f + 1.7f * t), s = time * 6 - t * 4 + turn;
            float[][] ring = new float[3][];
            for (int k = 0; k < 3; k++) {
                float a = turn + k * MathHelper.TAU / 3;
                ring[k] = new float[] {x + MathHelper.sin(s) * tall * .10f * t + MathHelper.cos(a) * r, y + tall * t, z + MathHelper.cos(s * .8f) * tall * .10f * t + MathHelper.sin(a) * r};
            }
            if (was != null) for (int k = 0; k < 3; k++) {
                int l = (k + 1) % 3, skin = hot(.80f - .55f * t, .4f);
                float a = turn + (k + .5f) * MathHelper.TAU / 3, nx = MathHelper.cos(a), nz = MathHelper.sin(a);
                n = put(b, n, was[k], nx, 0, nz, skin);
                n = put(b, n, was[l], nx, 0, nz, skin);
                n = put(b, n, ring[l], nx, 0, nz, skin);
                n = put(b, n, ring[k], nx, 0, nz, skin);
            }
            was = ring;
        }
        return n;
    }

    /** A rough ball, dark crust here and there over the glow. */
    private static int lump(ByteBuffer b, int n, float x, float y, float z, float size, long shape, int round, int high, float crust) {
        Random r = Random.create(shape);
        float[][][] p = new float[high + 1][round][];
        for (int i = 0; i <= high; i++) for (int k = 0; k < round; k++) {
            float v = i * MathHelper.PI / high, u = k * MathHelper.TAU / round, w = size * (i == 0 || i == high ? .85f : .72f + .5f * r.nextFloat());
            p[i][k] = new float[] {MathHelper.sin(v) * MathHelper.cos(u) * w, MathHelper.cos(v) * w, MathHelper.sin(v) * MathHelper.sin(u) * w};
        }
        for (int i = 0; i < high; i++) for (int k = 0; k < round; k++) {
            float[][] q = {p[i][k], p[i][(k + 1) % round], p[i + 1][(k + 1) % round], p[i + 1][k]};
            float nx = 0, ny = 0, nz = 0;
            for (float[] c : q) { nx += c[0]; ny += c[1]; nz += c[2]; }
            float l = Math.max(MathHelper.sqrt(nx * nx + ny * ny + nz * nz), 1e-6f);
            int skin = r.nextFloat() < crust ? hot(.03f + .05f * r.nextFloat(), .8f) : hot(.55f + .4f * r.nextFloat(), .4f);
            for (float[] c : q) n = put(b, n, new float[] {x + c[0], y + c[1], z + c[2]}, nx / l, ny / l, nz / l, skin);
        }
        return n;
    }

    /** It breaks out of the ground beside him, not through him. */
    private Vec3d path(float u) {
        double far = Math.max(Math.hypot(to.x, to.z), .01), ax = to.x / far * 1.5, az = to.z / far * 1.5;
        return new Vec3d(MathHelper.lerp(u, ax, to.x), -.2 + (to.y + .2) * u + 17 * u * (1 - u), MathHelper.lerp(u, az, to.z));
    }

    private int rock(float t, Vec3d eye) {
        float u = MathHelper.clamp(t / flight, 0, 1);
        Vec3d p = path(u);
        ByteBuffer b = ArmorMesh.quads(ROUND * HIGH + 24);
        float near = MathHelper.clamp(((float) p.distanceTo(eye) - .8f) / 2.2f, 0, 1);       // none of them fills the view
        int n = boulder(b, p, .21f * near, t);
        float[][] was = null;       // the fire it draws after it
        for (int j = 0; j <= 6; j++) {
            float s = j / 6f, r = .10f * near * (1 - s) * (1 + .25f * MathHelper.sin(t * 40 + j * 2));
            Vec3d q = path(Math.max(u - s * .13f, 0));
            float[][] ring = new float[4][];
            for (int k = 0; k < 4; k++) ring[k] = new float[] {(float) q.x + MathHelper.cos(k * MathHelper.HALF_PI) * r, (float) q.y, (float) q.z + MathHelper.sin(k * MathHelper.HALF_PI) * r};
            if (was != null) for (int k = 0; k < 4; k++) {
                int l = (k + 1) % 4, skin = hot(.70f - .50f * s, .4f);
                float a = (k + .5f) * MathHelper.HALF_PI, nx = MathHelper.cos(a), nz = MathHelper.sin(a);
                n = put(b, n, was[k], nx, 0, nz, skin);
                n = put(b, n, was[l], nx, 0, nz, skin);
                n = put(b, n, ring[l], nx, 0, nz, skin);
                n = put(b, n, ring[k], nx, 0, nz, skin);
            }
            was = ring;
        }
        return handle = ArmorMesh.update(handle, new ByteBuffer[] {b});
    }

    private static final int ROUND = 20, HIGH = 12;

    /** Cracked rock, still molten inside, tumbling. */
    private int boulder(ByteBuffer b, Vec3d at, float size, float t) {
        Random r = Random.create(cutStart);
        org.joml.Quaternionf q = new org.joml.Quaternionf().rotationAxis(t * 5, new org.joml.Vector3f(r.nextFloat() - .5f, r.nextFloat() - .5f, r.nextFloat() - .5f).add(.01f, 0, 0).normalize());
        org.joml.Vector3f[] bumps = new org.joml.Vector3f[7];
        for (int i = 0; i < bumps.length; i++) bumps[i] = new org.joml.Vector3f(r.nextFloat() - .5f, r.nextFloat() - .5f, r.nextFloat() - .5f).add(0, .01f, 0).normalize();
        org.joml.Vector3f[][] p = new org.joml.Vector3f[HIGH + 1][ROUND + 1], way = new org.joml.Vector3f[HIGH + 1][ROUND + 1];
        for (int i = 0; i <= HIGH; i++) for (int k = 0; k <= ROUND; k++) {
            float v = i * MathHelper.PI / HIGH, u = k % ROUND * MathHelper.TAU / ROUND, w = .80f;
            org.joml.Vector3f d = new org.joml.Vector3f(MathHelper.sin(v) * MathHelper.cos(u), MathHelper.cos(v), MathHelper.sin(v) * MathHelper.sin(u));
            for (int m = 0; m < bumps.length; m++) w += (m % 2 == 0 ? .34f : -.24f) * Motion.ramp(.55f, .95f, d.dot(bumps[m]));
            way[i][k] = q.transform(new org.joml.Vector3f(d));
            p[i][k] = new org.joml.Vector3f(way[i][k]).mul(size * w);
        }
        int colour = ArmorMesh.texture("magmacrack"), detail = ArmorMesh.texture("magmacrack_pbr"), skin = hot(.5f, .6f), n = 0;
        for (int i = 0; i < HIGH; i++) for (int k = 0; k < ROUND; k++) for (int m = 0; m < 4; m++) {
            int y = i + (m > 1 ? 1 : 0), x = k + (m == 1 || m == 2 ? 1 : 0);
            org.joml.Vector3f c = p[y][x], d = way[y][x];
            ArmorMesh.vertex(b, n++, (float) at.x + c.x, (float) at.y + c.y, (float) at.z + c.z, d.x, d.y, d.z, x * 1.6f / ROUND, y * .8f / HIGH, skin, colour, detail, LAVA);
        }
        return n;
    }

    private static int hot(float heat, float rough) { return Float.floatToFloat16(heat) << 16 | Float.floatToFloat16(rough) & 0xFFFF; }

    private static int put(ByteBuffer b, int n, float[] p, float nx, float ny, float nz, int skin) {
        ArmorMesh.tinted(b, n, p[0], p[1], p[2], nx, ny, nz, LAVA, STONE, skin);
        return n + 1;
    }
}
