package dev.hyperarmor.client;

import dev.hyperarmor.combat.Colossus;
import dev.hyperarmor.combat.Cut;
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
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Rock that the golem sets in motion: the boulder in the air, and the crags that come up out of the ground where he or it has struck. All of them are the same few meshes, placed many times. */
final class Boulders {
    static final String BOULDER = "golem/boulder";
    static final List<String> MESHES = List.of(BOULDER, "golem/crag", "golem/cragb", "golem/cragc");
    /** Seconds a crag takes to come up, and to sink again. */
    private static final float UP = .11f, DOWN = .75f;

    record Shown(int id, String mesh, Vec3d at, Matrix4f pose, int owner) {}

    private record Flight(int id, int owner, Vec3d from, Vec3d to, float lasts, long start, Quaternionf turn, float ax, float az) {}
    private record Crag(int id, int owner, String mesh, Vec3d at, Quaternionf turn, float size, long rises, float stays) {}

    private static final List<Flight> FLIGHTS = new ArrayList<>();
    private static final List<Crag> CRAGS = new ArrayList<>();
    private static final Map<Integer, Long> SEEN = new HashMap<>();
    private static int next;

    private Boulders() {}

    static void forget() {
        FLIGHTS.clear();
        CRAGS.clear();
        SEEN.clear();
    }

    private static int id() { return next = next + 1 & 0xFFFFF; }

    /** News from the server: one has been thrown, or (no time to go) has burst there. */
    static void boulder(int owner, Vec3d from, Vec3d to, int flight) {
        FLIGHTS.removeIf(f -> f.owner == owner);
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null) return;
        long now = System.nanoTime();
        if (flight > 0) {
            Vec3d way = to.subtract(from).normalize();
            FLIGHTS.add(new Flight(id(), owner, from, to, flight / 20f, now, new Quaternionf().rotationXYZ(now % 7, now % 5, 0), (float) way.z, (float) -way.x));
            return;
        }
        // where it bursts near the ground, that breaks up as well
        float y = Cracks.floor(world, to, 0, 0, 0);
        if (Float.isNaN(y)) y = Cracks.floor(world, to, 0, 0, -1.2f);
        if (!Float.isNaN(y)) circle(world, owner, to.add(0, y, 0), .62f, 6, .52f, .55f, now, 1.3f);
    }

    /** Called for everybody seen making the stroke, from the moment it lands. */
    static void open(LivingEntity e, Cut cut, long cutStart) {
        Long last = SEEN.put(e.getId(), cutStart);
        if (last != null && last == cutStart) return;
        ClientWorld world = (ClientWorld) e.getWorld();
        long now = System.nanoTime();
        if (cut == Cut.POUND) {
            circle(world, e.getId(), e.getPos().add(Vec3d.fromPolar(0, e.getYaw()).multiply(1.25 * HyperarmorClient.size(e))), .85f, 8, .55f, .60f, now, 1.1f);
            return;
        }
        for (int i = 0; i < Colossus.RINGS.length; i++) circle(world, e.getId(), e.getPos(), (float) Colossus.RINGS[i], 7 + 5 * i, .95f + .22f * i, .34f, now + i * Colossus.APART * 50_000_000L, 1.7f - .2f * i);
    }

    private static void circle(ClientWorld world, int owner, Vec3d middle, float radius, int n, float size, float tilt, long when, float stays) {
        Random r = Random.create(when + n);
        float first = r.nextFloat() * MathHelper.TAU;
        for (int i = 0; i < n; i++) {
            float a = first + (i + (r.nextFloat() - .5f) * .55f) * MathHelper.TAU / n, d = radius * (.88f + r.nextFloat() * .24f), x = MathHelper.sin(a) * d, z = MathHelper.cos(a) * d, y = Cracks.floor(world, middle, x, z, 0);
            if (Float.isNaN(y)) continue;
            float s = size * (.55f + r.nextFloat() * .80f), t = tilt * (.3f + r.nextFloat() * 1.3f);
            if (r.nextInt(5) < 3) {        // rubble beside it
                float bx = x + (r.nextFloat() - .5f) * .55f * size, bz = z + (r.nextFloat() - .5f) * .55f * size, by = Cracks.floor(world, middle, bx, bz, 0);
                if (!Float.isNaN(by)) CRAGS.add(new Crag(id(), owner, MESHES.get(1 + r.nextInt(3)), middle.add(bx, by, bz), new Quaternionf().rotationXYZ(r.nextFloat() - .5f, r.nextFloat() * MathHelper.TAU, r.nextFloat() - .5f), s * (.25f + r.nextFloat() * .30f), when + (long) (r.nextFloat() * 70_000_000L), stays + r.nextFloat() * .3f));
            }
            Quaternionf q = new Quaternionf().rotationAxis(t, MathHelper.cos(a), 0, -MathHelper.sin(a)).rotateY(r.nextFloat() * MathHelper.TAU);     // leaning outwards
            CRAGS.add(new Crag(id(), owner, MESHES.get(1 + r.nextInt(3)), middle.add(x, y, z), q, s, when + (long) (r.nextFloat() * 50_000_000L), stays + r.nextFloat() * .25f));
        }
    }

    static List<Shown> all() {
        long now = System.nanoTime();
        List<Shown> all = new ArrayList<>();
        FLIGHTS.removeIf(f -> now - f.start > (f.lasts + .5f) * 1e9);
        CRAGS.removeIf(c -> now - c.rises > (UP + c.stays + DOWN) * 1e9);
        for (Flight f : FLIGHTS) {
            float t = (now - f.start) / 1e9f, k = t / f.lasts;
            if (k > 1) continue;
            all.add(new Shown(f.id, BOULDER, Colossus.way(f.from, f.to, k), new Matrix4f().rotate(t * 9, f.ax, 0, f.az).rotate(f.turn).scale(1 + (HyperarmorClient.size("golem") - 1) * MathHelper.clamp(k * 6, 0, 1)), f.owner));
        }
        for (Crag c : CRAGS) {
            float t = (now - c.rises) / 1e9f;
            if (t <= 0) continue;
            float up = t < UP ? 1.08f * (float) Math.sin(t / UP * MathHelper.HALF_PI) : 1 + .08f * (float) Math.exp(-(t - UP) * 14), sinks = Motion.ramp(UP + c.stays, UP + c.stays + DOWN, t);
            all.add(new Shown(c.id, c.mesh, c.at, new Matrix4f().rotate(c.turn).scale(c.size).translate(0, -.07f - .72f * (1 - up * (1 - sinks)), 0), c.owner));
        }
        return all;
    }
}
