package dev.hyperarmor.client;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

/** The thin cyan lines on whoever the cyborg fights: a short one around the body for each mark, and the long straight one his blade leaves behind until the blow is felt. */
final class Lines {
    static final int CYAN = 0xFFFFA018;       // red in the lowest byte
    private static final int STEPS = 9;
    private static final float DRAWN = .13f, GONE = .22f;
    private static final Map<Integer, Lines> ALL = new HashMap<>();

    private record Slash(long start, float lasts, float turn, float tilt, float high) {}

    final int bearer;
    private final long[] born = new long[8];
    private final List<Slash> slashes = new ArrayList<>();
    private int count, was, handle = -1, cuts;
    private long left;
    private float facing;
    private boolean settled;

    private Lines(int bearer) { this.bearer = bearer; }

    /** Marks face whoever looks at them when the first is made. */
    static void mark(int entity, int count) {
        Lines l = ALL.computeIfAbsent(entity, Lines::new);
        count = MathHelper.clamp(count, 0, l.born.length);
        MinecraftClient client = MinecraftClient.getInstance();
        if (l.count == 0 && client.world != null && client.world.getEntityById(entity) instanceof Entity e && client.player != null) l.facing = (float) Math.atan2(client.player.getX() - e.getX(), client.player.getZ() - e.getZ());
        for (int i = l.count; i < count; i++) l.born[i] = System.nanoTime();
        if (count < l.count) {
            l.was = l.count;
            l.left = System.nanoTime();
        }
        l.count = count;
        l.settled = false;
    }

    static void slash(int entity, int ticks) {
        Lines l = ALL.computeIfAbsent(entity, Lines::new);
        MinecraftClient client = MinecraftClient.getInstance();
        float turn = client.world != null && client.world.getEntityById(entity) instanceof Entity e && client.player != null ? (float) Math.atan2(client.player.getX() - e.getX(), client.player.getZ() - e.getZ()) : 0;
        int k = l.cuts++;
        l.slashes.add(new Slash(System.nanoTime(), ticks / 20f, turn + ((k * 37 + entity * 13) % 50 - 25) * .012f, (((k + entity) & 1) == 0 ? 1 : -1) * (.35f + .11f * ((k * 5 + entity) % 5)), .56f + .03f * ((k * 3 + entity) % 4)));
        l.settled = false;
    }

    static Collection<Lines> all(net.minecraft.client.world.ClientWorld world) {
        long now = System.nanoTime();
        ALL.values().removeIf(l -> {
            l.slashes.removeIf(s -> (now - s.start) / 1e9f > s.lasts + GONE);
            if (l.count == 0 && l.was > 0 && (now - l.left) / 1e9f > GONE) l.was = 0;
            return (l.count == 0 && l.was == 0 && l.slashes.isEmpty() || !(world.getEntityById(l.bearer) instanceof LivingEntity e) || e.isRemoved()) && l.drop();
        });
        return ALL.values();
    }

    static void forget() { ALL.clear(); }

    private boolean drop() {
        if (handle != -1) ArmorMesh.release(handle);
        handle = -1;
        return true;
    }

    int upload(LivingEntity e) {
        if (settled && handle != -1) return handle;
        long now = System.nanoTime();
        settled = slashes.isEmpty() && count > 0;
        int shown = Math.max(count, was);
        ByteBuffer b = ArmorMesh.quads((shown * 2 + slashes.size()) * STEPS * 3);
        int n = 0;
        float wide = e.getWidth(), tall = e.getHeight(), girth = wide * .5f + .07f;
        float going = was > 0 ? 1 - Motion.ramp(0, GONE, (now - left) / 1e9f) : 0;
        if (was > 0) settled = false;
        for (int i = 0; i < shown; i++) {
            float grown = i < count ? Motion.ramp(0, DRAWN, (now - born[i]) / 1e9f) : 1, thick = i < count ? 1 : going;
            if (grown < 1) settled = false;
            float lean = (i % 2 == 0 ? 1 : -1) * (.10f + .02f * (i % 3)), high = tall * (.47f + .078f * i), middle = facing + (i % 2 == 0 ? .16f : -.16f);
            for (int side = 0; side < 2; side++) {      // the same line comes out again behind him
                Vector3f[] at = new Vector3f[STEPS + 1];
                float[] r = new float[STEPS + 1];
                for (int k = 0; k <= STEPS; k++) {
                    float u = k / (float) STEPS * grown * 2 - 1, a = middle + side * MathHelper.PI + u * .72f;
                    at[k] = new Vector3f(MathHelper.sin(a) * girth, high + u * lean * (side == 0 ? 1 : -1), MathHelper.cos(a) * girth);
                    r[k] = .0105f * thick * (1 - .92f * Math.abs(k / (float) STEPS * 2 - 1));
                }
                n = rod(b, n, at, r);
            }
        }
        for (Slash s : slashes) {
            float t = (now - s.start) / 1e9f, out = Motion.ramp(0, .07f, t), end = t - s.lasts, flare = end < 0 ? 0 : 1 - Motion.ramp(0, GONE, end);
            float half = (wide * .5f + 1.0f) * (end < 0 ? 1 : 1 + .25f * (1 - flare)), thick = end < 0 ? .0085f : .034f * flare;
            Vector3f way = new Vector3f(MathHelper.cos(s.turn) * MathHelper.cos(s.tilt), MathHelper.sin(s.tilt), -MathHelper.sin(s.turn) * MathHelper.cos(s.tilt));
            Vector3f[] at = new Vector3f[STEPS + 1];
            float[] r = new float[STEPS + 1];
            for (int k = 0; k <= STEPS; k++) {
                float u = k / (float) STEPS * 2 * out - 1;
                at[k] = new Vector3f(way).mul(u * half).add(0, tall * s.high, 0);
                r[k] = thick * (1 - .97f * u * u);
            }
            n = rod(b, n, at, r);
        }
        return handle = ArmorMesh.update(handle, new ByteBuffer[] {b});
    }

    /** A glowing rod of three sides along the points. */
    private static int rod(ByteBuffer b, int n, Vector3f[] at, float[] r) {
        Vector3f way = new Vector3f(at[at.length - 1]).sub(at[0]), side = new Vector3f(way.z, 0, -way.x), up = new Vector3f();
        if (side.lengthSquared() < 1e-8f) side.set(1, 0, 0);
        side.normalize();
        side.cross(way, up).normalize();
        for (int i = 1; i < at.length; i++) for (int k = 0; k < 3; k++) {
            n = put(b, n, at[i - 1], r[i - 1], k, side, up);
            n = put(b, n, at[i - 1], r[i - 1], k + 1, side, up);
            n = put(b, n, at[i], r[i], k + 1, side, up);
            n = put(b, n, at[i], r[i], k, side, up);
        }
        return n;
    }

    private static int put(ByteBuffer b, int n, Vector3f c, float r, int k, Vector3f side, Vector3f up) {
        float a = k * MathHelper.TAU / 3;
        Vector3f m = new Vector3f(side).mul(MathHelper.cos(a)).fma(MathHelper.sin(a), up);
        ArmorMesh.tinted(b, n, c.x + m.x * r, c.y + m.y * r, c.z + m.z * r, m.x, m.y, m.z, Cracks.EMBER, CYAN, Cracks.HOT);
        return n + 1;
    }
}
