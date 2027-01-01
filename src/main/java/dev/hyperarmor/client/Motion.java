package dev.hyperarmor.client;

import dev.hyperarmor.combat.Cut;
import dev.hyperarmor.combat.Stance;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What the animation remembers about one wearer: how they really move over the ground, and the sword's way from one pose to the next. */
public final class Motion {
    private static final Map<Integer, Motion> ALL = new HashMap<>();
    /** The figures in the inventory. They face the mouse, so they must not share feet with the wearer in the world. */
    private static final Map<Integer, Motion> PORTRAITS = new HashMap<>();
    /** For figures nobody has seen move. */
    void shield(boolean up) { board = true; shielding = up; }

    /** The strokes of the sword he holds, for somebody without the suit. */
    Cut[] series;

    static final Motion STILL = new Motion();

    /** Footfalls: one per left and right step together. A foot is planted while its half of the cycle is below {@link #duty()}. */
    float phase;
    /** Metres a second over the ground and the way they go, in the wearer's frame. */
    float speed, left, ahead = 1;
    /** How much larger than modelled he is worn; everything else in here is in the measure of the model. */
    float size = 1;
    float air, running, turning, rise;
    /** Sword and body, eased; see {@link Poses}. */
    final float[] pose = Poses.STANCE.get(Stance.CHUDAN).clone();
    final Quaternionf sword = orient(pose);
    final float[] seen = Poses.STANCE_FP.get(Stance.CHUDAN).clone();
    final Quaternionf seenSword = orient(seen);
    /** How fast each foot shifts in the guard, to lift it. */
    final float[] lift = new float[2];
    float jolt;
    /** Turn of each elbow, eased so that it glides around the armour instead of snapping; and the time gone by since it was last moved. */
    final float[] swivel = new float[2];
    private boolean bentOnce;

    private final Vector3f[] near = new Vector3f[2], elbows = new Vector3f[2];

    /** Lets the elbow swing round to where it is wanted, seen from the trunk, instead of being there at once. */
    void elbow(int arm, Vector3f out, org.joml.Quaternionf trunk, Vector3f line, float dt) {
        Vector3f goal = trunk.transformInverse(new Vector3f(out)), axis = trunk.transformInverse(new Vector3f(line));
        if (elbows[arm] == null) {
            near[arm] = new Vector3f(goal);
            elbows[arm] = goal;
            return;
        }
        round(near[arm], goal, axis, dt);
        round(elbows[arm], near[arm], axis, dt);
        out.set(trunk.transform(new Vector3f(elbows[arm])));
        out.sub(new Vector3f(line).mul(out.dot(line))).normalize();
    }

    private final Quaternionf[] nearly = new Quaternionf[4], wrists = new Quaternionf[4];
    private final float[] turned = new float[4];

    /** A fist rolls round the handle; it does not flip from one hold to another. Remembered as it sits on the sword; the last two are the hands his own eyes see. */
    void wrist(int hand, Quaternionf sword, Quaternionf q) {
        Quaternionf on = new Quaternionf(sword).conjugate().mul(q);
        float dt = Math.min(time - turned[hand], .1f), k = 1 - (float) Math.exp(-42 * dt);
        turned[hand] = time;
        if (wrists[hand] == null) {
            nearly[hand] = new Quaternionf(on);
            wrists[hand] = on;
            return;
        }
        nearly[hand].slerp(on, k).normalize();
        wrists[hand].slerp(nearly[hand], k).normalize();
        q.set(sword).mul(wrists[hand]);
    }

    private static void round(Vector3f from, Vector3f to, Vector3f axis, float dt) {
        Vector3f a = new Vector3f(from).sub(new Vector3f(axis).mul(from.dot(axis))), b = new Vector3f(to).sub(new Vector3f(axis).mul(to.dot(axis)));
        if (a.lengthSquared() < 1e-6f || b.lengthSquared() < 1e-6f) return;
        a.normalize();
        b.normalize();
        float way = (float) Math.atan2(new Vector3f(a).cross(b).dot(axis), a.dot(b)), step = MathHelper.clamp(way * (1 - (float) Math.exp(-80 * dt)), -30 * dt, 30 * dt);
        from.set(a.rotateAxis(step, axis.x, axis.y, axis.z));
    }

    float glide(int arm, float goal, float dt) {
        if (!bentOnce && arm == 1) bentOnce = true;
        else if (!bentOnce) swivel[0] = goal;
        return swivel[arm] = soft(13 + arm, swivel[arm], goal, 22, dt);
    }

    float since = 1;
    /** An armour stand, which does not breathe. */
    boolean wood;
    /** The great blade is in hand; how firmly it stands planted (0-1); how long its bearer has stood still. */
    boolean heavy;
    /** The slim one-handed sword; its plant is how far it hangs reversed at the hip. */
    boolean slim;
    /** The black knight's blade: also in one hand, but lowered across the front instead of reversed. */
    boolean low;
    /** The green knight's sword: low as well, but out to the side, clear of the shield. */
    boolean aside;
    /** A great shield on the left arm, and how far it is raised (0-1). */
    boolean board;
    float raised;
    private boolean shielding, up;
    /** Where the raised shield is held, from the left shoulder, and its turn and tilt; the same for the bearer's own eyes. */
    final float[] plate = Poses.PLATE.clone(), plateSeen = Poses.PLATE_FP.clone();
    /** The shield stands on its point before him, held by its upper edge (0-1), and how high above the ground (metres). */
    float drive, heave;
    float plant, idle = 9;
    /** Both fists on an upright handle, point down; and how far the free hand reaches out for somebody (0-1), then draws in (its second number). */
    float stab;
    /** Turn of the wrist on the grip of a lowered sword, in radians: a steady hold, wherever the blade swings. */
    float hold;
    float grasp, draw;
    /** A turn of the whole body, in radians, on top of where the wearer faces. */
    float spin;
    private boolean grounded = true;
    private Stance taken;
    private float stroke = -1, swung;
    private int strokes = -1;
    private float vx, vz, bodyYaw = Float.NaN;
    private long last;
    private int jump;
    private int world, hurt;
    private net.minecraft.item.Item held;

    /** Sword and arms thrown back by a blow, on a spring, so that it neither starts nor stops in a frame. What is still to come of it: the push itself takes a few hundredths of a second. */
    private final Spring recoil = new Spring(0), flinchTurn = new Spring(0), flinchLean = new Spring(0), rolls = new Spring(0), nods = new Spring(0);
    private float pushed, pushedTurn, pushedLean;
    /** The body's answer to a blow it has taken: turned and bent, radians. The bearer's view: leaning, nodding, degrees. */
    float reelTurn, reelLean, viewRoll, viewNod;
    /** The free arm in a stroke: where, from its shoulder, and how much it does that. */
    final Vector3f loose = new Vector3f();
    float loosened;
    /** Down on his knee, or however his suit does it: which way, how far, and the shield before him. The sword's rest without it. */
    Crouch crouch, wears;
    private boolean changes;
    float kneel, brace;
    /** The stone giant, heavy and broad; with empty hands he strikes with them, one after the other. For each fist: how far it is drawn back and how far out (0-1). */
    boolean giant, bare, both;
    final float[] drawn = new float[2], thrown = new float[2];
    private final float[] sincePunch = {9, 9};
    private int fist;
    private float swinging;

    void punch() {
        fist = both ? 1 - fist : 1;
        sincePunch[fist] = 0;
    }

    /** Whether that hand is a fist. */
    boolean clenched(int i) { return bare && sincePunch[i] < 1.4f; }

    /** The golem's fighting (see {@link Fists}) and how much of it shows; the boulder between his hands, 0-1 from the ground up, below 0 for none. */
    final float[] fists = Fists.MOUNTAIN.clone();
    private final Spring.Blend fighting = new Spring.Blend(fists, new Quaternionf());
    private final float[] firm = new float[Fists.N + 1];
    float fistsOn, holdsRock = -1;
    private Stance shown;

    float fist(int i) { return fistsOn * fists[i]; }

    private void colossus(Cut cut, float t, float dt, Swordplay.View view) {
        float stepped = view.stepped(), stiff = 13;
        boolean throwing = stepped < 1.12f && cut == null && !view.broken();
        long source;
        float[] to;
        idle = cut != null || throwing || view.guard || view.broken() || shown != view.stance ? 0 : idle + dt;
        shown = view.stance;
        if (cut != null && Fists.has(cut)) {
            to = Fists.at(cut, t);
            source = 1000 + view.cutStart;
            stiff = 24;
        } else if (view.broken()) {
            to = Fists.BROKEN;
            source = 1;
        } else if (throwing) {
            to = Fists.thrown(stepped);
            source = 1001 + view.stepStart;
            stiff = 24;
        } else if (view.guard) {
            to = Fists.BRACE;
            source = 2;
            stiff = 21;
        } else {
            to = view.stance == Stance.AVALANCHE ? Fists.AVALANCHE : Fists.MOUNTAIN;
            source = 3 + view.stance.ordinal();
            stiff = 9;
        }
        java.util.Arrays.fill(firm, stiff);
        for (int i = 6; i < 11; i++) firm[i] = stiff * .9f;
        fighting.step(to, new Quaternionf(), source, firm, dt);
        boolean on = idle < 4.5f && !(idle > .7f && (pace > 2.5f || down));
        fistsOn = soft(40, fistsOn, on ? 1 : 0, idle == 0 ? 22 : 5, dt);
        if (fistsOn < .002f) fistsOn = 0;
        holdsRock = throwing && stepped > .15f && stepped < dev.hyperarmor.combat.Colossus.RELEASE / 20f + .02f ? ramp(.15f, .34f, stepped) : -1;
        viewRoll = rolls.to(cut == null ? 0 : -fists[6] * 2.2f, 16, dt);
        viewNod = nods.to(cut == null ? 0 : fists[7] * 2.4f, 16, dt) + jolt * .55f;
    }

    private void punches(float dt) {
        for (int i = 0; i < 2; i++) {
            float t = sincePunch[i] += dt;
            boolean on = bare && t < 1;
            drawn[i] = soft(36 + 2 * i, drawn[i], on ? ramp(0, .06f, t) * (1 - ramp(.06f, .13f, t)) : 0, 38, dt);
            thrown[i] = soft(37 + 2 * i, thrown[i], on ? ramp(.05f, .15f, t) * (1 - ramp(.24f, .62f, t)) : 0, 45, dt);
        }
    }

    private float rests;
    private boolean down;
    /** In a stroke the free hand is a fist, or hangs where it is put. */
    boolean clenched, placed;

    /** A number of the crouch as it applies now, for somebody whose sword is not in his hands. */
    float knelt(int i) { return crouch == null ? 0 : kneel * MathHelper.lerp(ramp(.05f, 1.1f, pace), crouch.still()[i], crouch.prowl()[i]); }

    /** How much of a stroke is in him. */
    float striking;
    private final Spring[] arm = {new Spring(0), new Spring(0), new Spring(0)};

    /** @param side 1 if it came from his left, @param front 1 if from ahead */
    void struck(float side, float front) {
        pushedTurn += side * 5.5f + (front > 0 ? 1.6f : -1.6f);
        pushedLean -= front * 5.0f;
        pushed += 14;
    }

    private void shaken(float dt, Swordplay.View view) {
        if (view.takeJolt()) pushed += 46;
        float bit = view.takeBite();
        if (bit > 0) pushed += 15 * bit;
        float part = 1 - (float) Math.exp(-60 * dt);
        recoil.v += pushed * part;
        flinchTurn.v += pushedTurn * part;
        flinchLean.v += pushedLean * part;
        pushed -= pushed * part;
        pushedTurn -= pushedTurn * part;
        pushedLean -= pushedLean * part;
        jolt = MathHelper.clamp(recoil.swing(0, 21, .58f, dt), -.4f, 1.6f);
        reelTurn = MathHelper.clamp(flinchTurn.swing(0, 13, .55f, dt), -.4f, .4f);
        reelLean = MathHelper.clamp(flinchLean.swing(0, 13, .55f, dt), -.35f, .35f);
    }

    static Motion pictured(LivingEntity e) { return PORTRAITS.get(e.getId()); }

    static Motion known(LivingEntity e) { return ALL.get(e.getId()); }

    static Motion of(LivingEntity e, float bodyYaw, float swing, float delta) {
        int w = System.identityHashCode(e.getWorld());
        boolean portrait = HyperarmorClient.portrait;
        Map<Integer, Motion> all = portrait ? PORTRAITS : ALL;
        if (all.size() > 512) all.clear();
        Motion m = all.computeIfAbsent(e.getId(), k -> new Motion());
        if (portrait && m.last != 0 && Clock.now() - m.last > 300_000_000L) all.put(e.getId(), m = new Motion());      // the screen has been closed in between
        boolean fresh = portrait && m.last == 0;
        if (m.world != w) {
            m.world = w;
            m.last = 0;
        }
        long now = Clock.now();
        float dt = m.last == 0 ? 0 : (now - m.last) / 1e9f;
        boolean settle = Clock.replay() && !portrait && (m.last == 0 || m.jump != Clock.jumps());      // perhaps in a replay that stands still
        if (m.last != 0 && dt < .0004f && !settle) return m;
        m.jump = Clock.jumps();
        m.last = now;
        if (MinecraftClient.getInstance().isPaused()) dt = 0;
        float size = HyperarmorClient.size(e);
        if (size != m.size) {
            m.size = size;
            m.wasX = Double.NaN;       // another measure for the ground: his feet are put down afresh
        }
        Swordplay.View view = Swordplay.view(e);
        boolean stand = e instanceof net.minecraft.entity.decoration.ArmorStandEntity, before = m.heavy || m.slim;
        net.minecraft.item.ItemStack held = stand ? HyperarmorClient.held(e, e.getMainArm()) : e.getMainHandStack();
        m.heavy = held.isOf(dev.hyperarmor.Hyperarmor.GREATSWORD);
        m.aside = held.isOf(dev.hyperarmor.Hyperarmor.EMERALD_SWORD) || held.isOf(dev.hyperarmor.Hyperarmor.QUARTZ_SWORD) || held.isOf(dev.hyperarmor.Hyperarmor.MAGMA_SWORD);
        m.low = m.aside || held.isOf(dev.hyperarmor.Hyperarmor.DREAD_SWORD) || held.isOf(dev.hyperarmor.Hyperarmor.CYBER_KATANA);
        m.board = dev.hyperarmor.Hyperarmor.isShield(stand ? HyperarmorClient.held(e, net.minecraft.util.Arm.LEFT) : e.getStackInArm(net.minecraft.util.Arm.LEFT));
        m.shielding = m.board && e.isUsingItem() && dev.hyperarmor.Hyperarmor.isShield(e.getActiveItem());
        m.slim = m.low || held.isOf(dev.hyperarmor.Hyperarmor.LONGSWORD);
        m.wood = stand;
        if (m.held != held.getItem()) {
            m.held = held.getItem();
            m.series = m.board && m.aside ? Stance.VANGUARD.series : held.isOf(dev.hyperarmor.Hyperarmor.QUARTZ_SWORD) ? Stance.FACET.series : held.isOf(dev.hyperarmor.Hyperarmor.MAGMA_SWORD) ? Stance.BASALT.series : held.isOf(dev.hyperarmor.Hyperarmor.DREAD_SWORD) ? Stance.HEADSMAN.series
                : held.isOf(dev.hyperarmor.Hyperarmor.CYBER_KATANA) ? Stance.SINGLE.series : held.isOf(dev.hyperarmor.Hyperarmor.EMERALD_SWORD) ? Stance.VANGUARD.series : null;
        }
        if (e.hurtTime > m.hurt && e.hurtTime > 5) {      // struck: the body gives, away from where it came from
            float from = (e.getDamageTiltYaw() + 90) * MathHelper.RADIANS_PER_DEGREE;
            m.struck(MathHelper.sin(from), MathHelper.cos(from));
        }
        m.hurt = e.hurtTime;
        // a stand does not take up its pose, it stands in it
        if (stand && (m.heavy || m.slim) && !before) for (int i = 0; i < 60; i++) m.advance(0, 0, 0, bodyYaw * MathHelper.RADIANS_PER_DEGREE, true, .05f, view, 0);
        boolean still = e.hasVehicle();
        m.atX = MathHelper.lerp((double) delta, e.lastRenderX, e.getX()) / size;
        m.atZ = MathHelper.lerp((double) delta, e.lastRenderZ, e.getZ()) / size;
        m.ducks = e.isInSneakingPose();
        String suit = dev.hyperarmor.Hyperarmor.suit(e.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST));
        m.giant = "golem".equals(suit);
        m.bare = m.giant && held.isEmpty() && !stand;
        m.both = m.bare && e.getOffHandStack().isEmpty();
        if (m.bare && swing > 0 && (swing < m.swinging || m.swinging == 0)) m.punch();
        m.swinging = swing;
        m.wears = suit == null ? null : Crouch.of(dev.hyperarmor.Hyperarmor.isSword(held) ? dev.hyperarmor.Hyperarmor.suit(held) : suit);
        m.changes = m.wears != m.crouch;        // other armour or another sword: up first, then down the new way
        if (m.changes && (m.kneel < .02f || m.crouch == null)) {
            m.crouch = m.wears;
            m.changes = false;
        }
        m.lookYaw = MathHelper.wrapDegrees(bodyYaw - MathHelper.lerpAngleDegrees(delta, e.prevHeadYaw, e.headYaw)) * MathHelper.RADIANS_PER_DEGREE;
        m.lookPitch = e.getLerpedPitch(delta) * MathHelper.RADIANS_PER_DEGREE;
        if (portrait) {       // on a floor of its own that turns with it
            m.atX = m.atZ = 0;
            for (int i = 0; i < (fresh ? 60 : 1); i++) m.advance(0, 0, 0, 0, true, fresh ? .05f : Math.min(dt, .1f), view, swing);
            return m;
        }
        boolean ground = stands(e) || still || e.isTouchingWater() || e instanceof PlayerEntity p && p.getAbilities().flying;
        for (int i = 0; settle && i < 40; i++) m.advance(still ? 0 : (float) (e.getX() - e.prevX) * 20 / size, still ? 0 : (float) (e.getZ() - e.prevZ) * 20 / size, (float) (e.getY() - e.prevY) * 20,
            bodyYaw * MathHelper.RADIANS_PER_DEGREE, ground, .05f, view, swing);
        m.advance(still ? 0 : (float) (e.getX() - e.prevX) * 20 / size, still ? 0 : (float) (e.getZ() - e.prevZ) * 20 / size, (float) (e.getY() - e.prevY) * 20,
            bodyYaw * MathHelper.RADIANS_PER_DEGREE, ground, Math.min(dt, .1f), view, swing);
        return m;
    }

    /**
     * Has he ground under his feet? The game only says so of what moves: an armour stand that was there before us never heard of any ground, and in a replay
     * neither has anybody who stands still.
     */
    static boolean stands(LivingEntity e) {
        if (e.isOnGround() || e instanceof net.minecraft.entity.decoration.ArmorStandEntity) return true;
        return Clock.replay() && Math.abs(e.getY() - e.prevY) < .02 && e.getWorld().getBlockCollisions(e, e.getBoundingBox().offset(0, -.06, 0)).iterator().hasNext();
    }

    private final float[] speeds = new float[44];

    /** Moves a number to its goal in about the time a plain easing of that rate would take, but gathers speed first. */
    private float soft(int slot, float x, float goal, float rate, float dt) {
        float stiff = 1.8f * rate, d = x - goal, y = speeds[slot] + stiff * d, e = (float) Math.exp(-stiff * dt);
        speeds[slot] = (speeds[slot] - stiff * y * dt) * e;
        return goal + (d + y * dt) * e;
    }

    private static float ease(float rate, float dt) { return 1 - (float) Math.exp(-rate * dt); }

    static float ramp(float a, float b, float x) {
        float t = MathHelper.clamp((x - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Ground covered in two steps, in metres. */
    float stride() { return Math.max(pace, .35f) * Gait.period(pace) * (1 - .22f * Math.abs(left)) * MathHelper.lerp(ramp(-.3f, .3f, ahead), .85f, 1); }

    /** Share of the cycle a foot spends on the ground: more than half is walking, less is running. */
    float duty() { return Gait.duty(pace); }

    /** Where the wearer is, if that is known better than by adding up speeds; whether he holds a sword in both hands or one of the suits', and ducks; where he looks, from where his body faces. */
    double atX = Double.NaN, atZ;
    boolean guards, ducks;
    float lookYaw = Float.NaN, lookPitch;
    private double wasX = Double.NaN, wasZ, placeX, placeZ;
    private final Spring vxs = new Spring(0), vzs = new Spring(0), face = new Spring(0), ax = new Spring(0), az = new Spring(0), hipX = new Spring(0), hipZ = new Spring(0), sag = new Spring(0), duck = new Spring(0);
    final Spring aimYaw = new Spring(0), aimPitch = new Spring(0), trunkYaw = new Spring(0), trunkPitch = new Spring(0);
    private float facing;
    /** How far the body still lags behind where the game turns it, radians; the lean into a change of speed; the hips over the feet; how deep the knees give after a jump; how low he ducks; seconds alive. */
    float trail, leanAhead, leanLeft, hipLeft, hipAhead, give, low01, time;

    /** The whole turn of the figure on top of where the game faces it. */
    float turn() { return spin + trail; }

    void advance(float wx, float wz, float wy, float yaw, boolean ground, float dt, Swordplay.View view, float swing) {
        if (Math.abs(wx) + Math.abs(wz) > 24) wx = wz = 0;
        time += dt;
        sinceReach += dt;
        wanted = MathHelper.sqrt(wx * wx + wz * wz);
        float px = vxs.v, pz = vzs.v;
        vx = vxs.to(wx, 17, dt);
        vz = vzs.to(wz, 17, dt);
        rise += (wy - rise) * ease(14, dt);
        speed = MathHelper.sqrt(vx * vx + vz * vz);
        pace = paces.to(speed, speed > pace ? 9 : 12, dt);
        // the game turns bodies twenty times a second; this one has weight
        boolean known = !Float.isNaN(bodyYaw);
        if (known) facing += MathHelper.wrapDegrees((yaw - bodyYaw) * MathHelper.DEGREES_PER_RADIAN) * MathHelper.RADIANS_PER_DEGREE;
        else {
            facing = yaw;
            face.set(yaw);
        }
        bodyYaw = yaw;
        face.to(facing, 15, dt);
        if (Math.abs(facing - face.x) > 1.2f) face.x = facing - 1.2f * Math.signum(facing - face.x);
        trail = facing - face.x;
        float c = MathHelper.cos(face.x), s = MathHelper.sin(face.x);
        if (speed > .08f) {
            float a = (-vx * s + vz * c) / speed, l = (vx * c + vz * s) / speed;
            ahead = soft(9, ahead, a, 10, dt);
            left = soft(10, left, l, 10, dt);
        }
        leanAhead = MathHelper.clamp(az.to(-vxs.v * s + vzs.v * c, 9, dt) * .010f, -.15f, .15f);
        leanLeft = MathHelper.clamp(ax.to(vxs.v * c + vzs.v * s, 9, dt) * .008f, -.12f, .12f);
        if (!Float.isNaN(lookYaw)) {
            aimYaw.to(lookYaw - trail, 24, dt);
            aimPitch.to(lookPitch, 24, dt);
            trunkYaw.to(lookYaw - trail, 12, dt);
            trunkPitch.to(lookPitch, 12, dt);
        }
        air = soft(1, air, ground ? 0 : 1, ground ? 13 : 8, dt);
        running = soft(2, running, ramp(4.7f, 5.4f, speed * size), 6, dt);
        turning = soft(0, turning, 0, 9, dt);
        if (ground && !grounded && rise < -2) shock += Math.min(-rise, 12) * .15f;
        float part = shock * (1 - (float) Math.exp(-32 * dt));
        shock -= part;
        sag.v += part;
        give = MathHelper.clamp(sag.swing(0, 13, .62f, dt), -.02f, .20f);
        low01 = duck.to(ducks ? 1 : 0, 13, dt);
        shaken(dt, view);
        raised = soft(3, raised, shielding || up ? 1 : 0, shielding ? 16 : up ? 13 : 7, dt);
        if (raised < .002f) raised = 0;
        since += dt;
        punches(dt);
        grounded = ground;
        sword(dt, view, swing);
        kneel = soft(33 + 1, kneel, down ? 1 : 0, down ? 7 : 9, dt);
        if (kneel < .002f) kneel = 0;
        brace = soft(33 + 2, brace, down && board && crouch == Crouch.EMERALD && speed < .4f ? 1 : 0, 8, dt);
        if (brace < .002f) brace = 0;
        // over the ground exactly as far as the picture shows
        if (!Double.isNaN(atX)) {
            double dx = atX - wasX, dz = atZ - wasZ;
            if (!Double.isNaN(wasX) && dx * dx + dz * dz < 9) {
                placeX += dx;
                placeZ += dz;
            } else feet[0].fresh = feet[1].fresh = true;
            wasX = atX;
            wasZ = atZ;
        } else {
            placeX += wx * dt;
            placeZ += wz * dt;
        }
        walk(ground, dt, view.cut != null || stroke >= 0, c, s);
    }

    /** One foot: where it is and how it stands, in the wearer's frame (left, ahead, height, pitch with toes down positive, turn), and where on the ground it was put down. */
    static final class Foot {
        final float[] at, speed = new float[5], off = new float[5], fade = new float[5], from = new float[4];
        double x, z;
        float turn, step = -1, takes, reach;
        int kind = -1;
        boolean fresh = true;

        Foot(int side) { at = new float[] {side * .108f, side * .018f, 0, 0, side * .17f}; }
    }

    final Foot[] feet = {new Foot(1), new Foot(-1)};
    private static final int PLANTED = 0, SWINGS = 1, STEPS = 2, DRIVEN = 3, FLIES = 4;
    private boolean walks;
    private float wanted, sinceReach, shock;
    /** The speed he has settled into: his first steps are short ones. */
    float pace;
    private final Spring paces = new Spring(0);

    /** Strides a second: enough to keep up with the ground. */
    private float cadence() { return MathHelper.clamp(speed / stride(), .8f / Gait.period(pace), 2.0f); }

    private final Spring stoop = new Spring(0);

    /** How much lower than he would like the hips have to be for both feet to reach the ground. */
    float reach(float want) {
        stoop.to(want, 38, Math.min(sinceReach, .1f));
        sinceReach = 0;
        return stoop.x;
    }

    private void walk(boolean ground, float dt, boolean fights, float c, float s) {
        boolean went = walks;
        walks = (ground || walks && air < .30f) && (wanted > .55f && speed > .02f || walks && speed > .30f);
        float go = ramp(.15f, 1.0f, speed), run = ramp(1.8f, 5, speed), away = guards ? 1 - .82f * go : 1 - go, duty = duty(), fall = ramp(-1, -7, rise);
        if (walks && !went && go < .5f && air < .2f) {       // the foot that is behind goes first
            float l = feet[0].at[0] * left + feet[0].at[1] * ahead, r = feet[1].at[0] * left + feet[1].at[1] * ahead;
            phase = feet[1].kind == STEPS || feet[0].kind != STEPS && r < l - .02f ? duty + .5f : duty;
        }
        if (walks) phase += dt * cadence();
        else if (!ground && speed > 1) phase += dt * .25f;
        phase -= (float) Math.floor(phase);
        float[][] wants = new float[2][];
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;
            wants[i] = new float[] {MathHelper.lerp(away, side * (.105f - .045f * run), guards ? pose[12 + 2 * i] : side * .108f), MathHelper.lerp(away, 0, guards ? pose[13 + 2 * i] : side * .018f), 0, 0, side * (.17f - .11f * run)};
        }
        if (giant && !guards) for (int i = 0; i < 2; i++) wants[i][0] += (i == 0 ? 1 : -1) * .032f;       // legs of stone need room
        if (guards) for (int i = 0; i < 2; i++) wants[i][4] += (i == 0 ? 1 : -1) * .75f * MathHelper.clamp((wants[1 - i][1] - wants[i][1]) * 1.5f, 0, 1) * away;      // the rear foot turns out
        if (guards) for (int i = 0; i < 2; i++) {       // the feet go round with the hips; the one that is left behind does it on its ball
            float round = pose[17] * away * striking, side = i == 0 ? 1 : -1;
            wants[i][4] = MathHelper.clamp(wants[i][4] + round * .62f, -1.1f, 1.1f);
            wants[i][3] = .55f * ramp(.18f, .75f, -side * round) * ramp(-.08f, .14f, wants[1 - i][1] - wants[i][1]);
        }
        if (kneel > 0 && crouch != null) for (int i = 0; i < 2; i++) {
            float k = kneel * (1 - go);
            if (!guards) for (int j = 0; j < 2; j++) wants[i][j] = MathHelper.lerp(k, wants[i][j], crouch.still()[12 + 2 * i + j]);
            wants[i][4] = MathHelper.lerp(k, wants[i][4], crouch.feet()[2 * i]);
            wants[i][3] = MathHelper.lerp(k, wants[i][3], crouch.feet()[2 * i + 1]);
            wants[i][2] = k * .035f * crouch.feet()[2 * i + 1];        // toes do not bend, so the tips would go into the ground
        }
        for (int i = 0; i < 2; i++) {
            Foot f = feet[i], other = feet[1 - i];
            float[] w = wants[i];
            float cyc = phase + i * .5f;
            cyc -= (float) Math.floor(cyc);
            int kind;
            float bump = 0;
            if (!ground && !walks) {
                kind = FLIES;
                float[] tuck = i == 0 ? new float[] {.11f, .17f - .10f * fall, .20f - .10f * fall, .35f} : new float[] {-.11f, -.20f + .14f * fall, .24f - .16f * fall, .75f - .4f * fall};
                System.arraycopy(tuck, 0, w, 0, 4);
            } else if (walks) {
                float soft = .034f;
                kind = cyc > soft * 1.9f && cyc < duty - soft * 1.9f ? PLANTED : SWINGS;
                float[] base = w.clone();
                stride(cyc, duty, soft, go, run, w);
                if (kind == SWINGS && f.kind != SWINGS && dt > 0) {     // how fast the step itself is, to take over without a jerk
                    stride(cyc - dt * cadence(), duty, soft, go, run, base);
                    for (int j = 0; j < 5; j++) going[j] = (w[j] - base[j]) / dt;
                }
            } else if (fights) {
                kind = DRIVEN;
                w[2] = lift[i];
            } else {
                double[] g = {placeX + w[0] * c - w[1] * s, placeZ + w[0] * s + w[1] * c};
                if (f.kind != STEPS && (f.fresh || f.kind == SWINGS || f.kind == FLIES && f.at[2] > .06f || other.step < 0 || other.step > .8f)) {
                    float miss = (float) Math.hypot(f.at[0] - w[0], f.at[1] - w[1]), round = Math.abs(f.at[4] - w[4]), theirs = (float) Math.hypot(other.at[0] - wants[1 - i][0], other.at[1] - wants[1 - i][1]) + Math.abs(other.at[4] - wants[1 - i][4]) * .15f;
                    if (f.kind == SWINGS || f.kind == FLIES && f.at[2] > .06f || (miss > .045f || round > .28f) && (miss + round * .15f >= theirs - .02f || other.step > .8f)) {
                        f.step = 0;
                        f.reach = Math.min(1, (miss + round * .10f) / .30f);
                        f.takes = (.27f + .20f * f.reach) * (guards ? .85f : 1);
                        float ox = f.at[0] + f.speed[0] * dt, oz = f.at[1] + f.speed[1] * dt;
                        f.from[0] = (float) (ox * c - oz * s);
                        f.from[1] = (float) (ox * s + oz * c);
                        f.x = placeX + f.from[0];
                        f.z = placeZ + f.from[1];
                        boolean moving = f.kind == SWINGS || f.kind == FLIES;
                        f.from[2] = moving ? f.speed[0] * c - f.speed[1] * s + vx : 0;
                        f.from[3] = moving ? f.speed[0] * s + f.speed[1] * c + vz : 0;
                        f.turn = f.at[4] - face.x;
                    }
                }
                if (f.step >= 0) {
                    kind = STEPS;
                    f.step += dt / f.takes;
                    float t = Math.min(f.step, 1), q = t * t * t * (t * (t * 6 - 15) + 10), on = t * (1 - t) * (1 - t) * (1 - t) * f.takes;
                    double x = MathHelper.lerp((double) q, f.x, g[0]) + f.from[2] * on - placeX, z = MathHelper.lerp((double) q, f.z, g[1]) + f.from[3] * on - placeZ;
                    w[0] = (float) (x * c + z * s);
                    w[1] = (float) (-x * s + z * c);
                    bump = 16 * t * t * (1 - t) * (1 - t);
                    w[2] = w[2] * q + bump * (guards ? .030f + .045f * f.reach : .035f + .075f * f.reach);
                    w[3] = w[3] * q + f.reach * 9.48f * (.42f * t * (1 - t) * (1 - t) * (1 - t) * Math.min(1, t * 6) - .16f * t * t * t * (1 - t));
                    w[4] = MathHelper.lerp(q, f.turn + face.x, w[4]);
                    if (f.step >= 1) {
                        f.step = -1;
                        kind = PLANTED;
                    }
                } else kind = PLANTED;
            }
            if (kind != STEPS) f.step = -1;
            if (f.fresh) {
                f.fresh = false;
                f.kind = kind;
                System.arraycopy(w, 0, f.at, 0, 5);
                java.util.Arrays.fill(f.off, 0);
                java.util.Arrays.fill(f.fade, 0);
                if (kind == PLANTED) put(f, c, s);
            } else if (kind != f.kind) {

                for (int j = 0; j < 5; j++) {
                    f.at[j] += f.speed[j] * dt;      // where it would be by now
                    f.off[j] = f.at[j] - w[j];
                    f.fade[j] = kind == SWINGS ? f.speed[j] - going[j] : kind == PLANTED && j > 1 ? 0 : f.speed[j];
                }
                if (kind == STEPS) f.off[0] = f.off[1] = f.off[4] = f.fade[0] = f.fade[1] = f.fade[4] = 0;
                if (kind == PLANTED) put(f, c, s);
                f.kind = kind;
            }
            float stiff = kind == SWINGS ? Math.max(5.5f * cadence() / (1 - duty), 12) : kind == PLANTED ? 34 : kind == FLIES ? 11 : 20;
            for (int j = 0; j < 5; j++) Spring.fade(f.off, f.fade, j, stiff, dt);
            float[] was = f.at.clone();
            for (int j = 0; j < 5; j++) f.at[j] = w[j] + f.off[j];
            if (kind == PLANTED) {
                double x = f.x - placeX, z = f.z - placeZ;
                f.at[0] = (float) (x * c + z * s);
                f.at[1] = (float) (-x * s + z * c);
                f.at[4] = f.turn + face.x;
                float dx = w[0] - f.at[0], dz = w[1] - f.at[1], far = MathHelper.sqrt(dx * dx + dz * dz), pull = (1 - (float) Math.exp(-7 * dt)) * ramp(.10f, .40f, far), about = MathHelper.clamp(f.at[4] - w[4], -.6f, .6f);
                f.x += (dx * c - dz * s) * pull;        // left too far behind it has to give
                f.z += (dx * s + dz * c) * pull;
                f.at[4] = w[4] + about;
                f.turn = f.at[4] - face.x;
            }
            f.at[2] = Math.max(f.at[2], 0);
            if (dt > 0) for (int j = 0; j < 5; j++) f.speed[j] = MathHelper.clamp((f.at[j] - was[j]) / dt, -9, 9);
        }
        // the hips stay over what carries them: between the feet, more over the one that stands while the other steps
        float x = 0, z = 0;
        if (!walks && ground) {
            x = (feet[0].at[0] + feet[1].at[0]) * .30f;
            z = (feet[0].at[1] + feet[1].at[1]) * .40f;
            for (int i = 0; i < 2; i++) if (feet[i].kind == STEPS) {
                x += .30f * feet[1 - i].at[0];
                z += .15f * feet[1 - i].at[1];
            }
        } else if (guards) z = (wants[0][1] + wants[1][1]) * .5f * away * .4f;
        hipLeft = hipX.to(x, 15, dt);
        hipAhead = hipZ.to(z, 15, dt);
    }

    private final float[] path = new float[3], going = new float[5];

    /** Adds one foot's step at that point of the stride to the place it would stand in. */
    private void stride(float cyc, float duty, float soft, float go, float run, float[] w) {
        tread(cyc, duty, soft, path);
        float dist = path[0] * duty * stride() / 2 + Gait.middle(pace) * go * ramp(-.3f, .3f, ahead);
        w[0] += left * dist;
        w[1] += ahead * dist;
        w[2] = path[1] * (1 - .25f * run) * (guards ? .80f : 1) * go;
        w[3] = path[2] * (.35f + .65f * Math.abs(ahead)) * (1 - .18f * run) * go * (guards ? .9f : 1);
    }

    /** Way along the stride (1 to -1 on the ground and back through the air), height and pitch of a foot; rounded a little in time, since no foot meets the ground or leaves it in an instant. */
    private void tread(float cyc, float duty, float soft, float[] out) {
        float back = ramp(.3f, -.3f, ahead), slope = -2 / duty * (1 - duty);
        out[0] = out[1] = out[2] = 0;
        for (int k = -2; k <= 2; k++) {
            float c = cyc + k * soft * .9f, weight = k == 0 ? .36f : Math.abs(k) == 1 ? .24f : .08f;
            c -= (float) Math.floor(c);
            boolean stands = c < duty;
            float t = stands ? c / duty : (c - duty) / (1 - duty), u = stands ? t / 2 : .5f + t / 2;
            out[0] += weight * (stands ? 1 - 2 * t : MathHelper.lerp(back, Gait.arc(t, pace, slope), -Gait.arc(1 - t, pace, slope)));
            out[1] += weight * (stands ? 0 : MathHelper.lerp(back, Gait.lift(t, pace), Gait.lift(1 - t, pace)));
            out[2] += weight * MathHelper.lerp(back, Gait.pitch(u, pace), Gait.pitch(1.5f - u, pace) * .7f);
        }
    }

    private void put(Foot f, float c, float s) {
        f.x = placeX + f.at[0] * c - f.at[1] * s;
        f.z = placeZ + f.at[0] * s + f.at[1] * c;
        f.turn = f.at[4] - face.x;
    }

    private void sword(float dt, Swordplay.View view, float swing) {
        float[] goal = new float[Poses.N], eyes = new float[9];
        Cut cut = view.cut;
        from = view;
        float t = cut == null ? 0 : (view.now() - view.cutStart) / 1e9f, rate = 9;
        if (cut != null && t > cut.total / 20f + .02f) cut = view.cut = null;
        if (cut != null) t = view.stuck(t);
        if (cut != null && !giant && Fists.has(cut)) cut = null;      // the stone fists have come off in the middle of a blow
        at = cut == null ? stroke : t;
        spin = 0;
        boolean point = low && view.active && (cut == Cut.EXECUTION || cut == Cut.ERUPTION);
        stab = soft(4, stab, point ? 1 : 0, point ? 9 : 6, dt);
        if (stab < .002f) stab = 0;
        float since = low && !aside && view.active && view.school() == dev.hyperarmor.combat.School.DREAD ? view.stepped() : 9;
        grasp = soft(5, grasp, since < .95f && cut == null ? 1 : 0, since < .95f ? 12 : 5, dt);
        if (grasp < .002f) grasp = 0;
        draw = soft(6, draw, since > .45f && since < .95f ? 1 : 0, 9, dt);
        if (giant) {
            Poses.copy(Poses.SHOULDERED, goal);
            Poses.copy(Poses.SHOULDERED_FP, eyes);
            boolean fights = view.active && view.school() == dev.hyperarmor.combat.School.COLOSSUS;
            settle(goal, eyes, 9, dt);
            if (fights) colossus(cut, t, dt, view);
            else {
                fistsOn = soft(40, fistsOn, 0, 8, dt);
                holdsRock = -1;
            }
            return;
        }
        fistsOn = 0;
        holdsRock = -1;
        if (aside && board && view.active) {
            warden(cut, t, dt, view, goal, eyes);
            return;
        }
        if (aside && !board && view.active && view.school() == dev.hyperarmor.combat.School.PRISM) {
            prism(cut, t, dt, view, goal, eyes);
            return;
        }
        if (aside && !board && view.active && view.school() == dev.hyperarmor.combat.School.CALDERA) {
            caldera(cut, t, dt, view, goal, eyes);
            return;
        }
        up = false;
        drive = soft(8, drive, 0, 8, dt);
        carry(Poses.PLATE, Poses.PLATE_FP, 10, dt);
        if (low && view.active && view.school() == dev.hyperarmor.combat.School.ZERO) {
            zero(cut, t, dt, view, goal, eyes);
            return;
        }
        if (low && view.active) {
            dread(cut, t, dt, view, goal, eyes);
            return;
        }
        if ((heavy || slim) && view.active) {
            school(cut, t, dt, view, goal, eyes);
            return;
        }
        if (heavy || slim) {
            if (swing > 0 && (swung <= 0 || swing < swung)) {
                strokes = stroke >= 0 || idle < .6f ? strokes + 1 : 0;
                stroke = .05f;
            }
            swung = swing;
            idle = !slim && (speed > .25f || air > .4f) || stroke >= 0 ? 0 : idle + dt;
            Cut[] all = series != null ? series : slim ? Poses.SLIM : Poses.HEAVY;
            Cut blow = all[Math.floorMod(strokes, all.length)];
            float length = blow.total / 20f;
            if (stroke >= 0) {      // falls fast, then the weight carries it on and has to be caught
                stroke += dt * (stroke < blow.hit / 20f ? Math.max(1, blow.hit / 20f / .22f) : .9f);
                if (stroke > length) stroke = -1;
            }
            boolean standing = idle > (slim ? 1.6f : .45f);
            rests = soft(7, rests, standing ? 1 : 0, standing ? 6 : 13, dt);
            if (rests < .002f) rests = 0;
            if (stroke >= 0) {
                Poses.flow(blow, stroke, goal);
                Poses.eyes(blow, stroke, goal, eyes);
                if (slim) goal[16] = 0;
                rate = stroke < .12f ? 22 : 50;
            } else {
                Poses.copy(slim ? standing ? Poses.HIP : Poses.RAISED : standing ? Poses.PLANTED : Poses.SHOULDERED, goal);
                if (low && standing) {      // on the move the point swings out of the way of the knees
                    float go = Math.max(ramp(.2f, 1.8f, pace), air);
                    for (int i = 0; i < goal.length; i++) goal[i] = MathHelper.lerp(go, (aside ? Poses.OPEN : Poses.LOW)[i], (aside ? Poses.DRAWN : Poses.TRAILED)[i]);
                }
                Poses.copy(slim ? Poses.SLIM_FP : Poses.SHOULDERED_FP, eyes);
                rate = standing ? 6 : 8;
            }
            settle(goal, eyes, rate, dt);
            return;
        }
        rests = 0;
        guest = 0;
        if (cut == null && !view.active && swing > 0) {      // somebody without the harness, or a mob: the game's own swing
            cut = Cut.KESA;
            t = swing * cut.total / 20f;
            guest = 1;
        }
        if (cut != null) {
            Poses.flow(cut, t, goal);
            Poses.eyes(cut, t, goal, eyes);
            if (!Strokes.has(cut)) goal[2] += .025f;
            rate = t < .10f ? 26 : 60;
        } else if (view.broken()) {
            Poses.copy(Poses.BROKEN, goal);
            Poses.copy(Poses.BROKEN_FP, eyes);
            rate = 14;
        } else if (view.guard) {
            Poses.copy(Poses.BLOCK, goal);
            Poses.copy(Poses.BLOCK_FP, eyes);
            rate = 24;
        } else {
            Stance stance = view.stance;
            float r = running * (view.stance == Stance.WAKI ? 0 : 1);
            float[] a = Poses.STANCE.get(stance), b = Poses.STANCE_FP.get(stance);
            for (int i = 0; i < goal.length; i++) goal[i] = MathHelper.lerp(r, a[i], Poses.RUN[i]);
            for (int i = 0; i < 9; i++) eyes[i] = MathHelper.lerp(r, b[i], Poses.RUN_FP[i]);
        }
        settle(goal, eyes, rate, dt);
    }

    /** The great blade and the longsword in the hands of somebody who wears the whole suit: guards, strokes, and at ease again a while after the last of them. */
    private void school(Cut cut, float t, float dt, Swordplay.View view, float[] goal, float[] eyes) {
        float rate, stepped = view.stepped(), planted = 0;
        boolean ram = heavy && stepped < .5f, leap = slim && stepped < 3 && !grounded;
        if (view.stance != taken) {
            if (taken != null) idle = 0;
            taken = view.stance;
        }
        idle = cut != null || view.guard || view.broken() || ram || leap ? 0 : idle + dt;
        if (cut != null) {
            if (cut == Cut.PLUNGE && !grounded && t > .24f && t < 4) {       // hangs over the head until the ground is there
                view.cutStart = view.now() - 240_000_000L;
                t = .24f;
            }
            Poses.flow(cut, t, goal);
            Poses.eyes(cut, t, goal, eyes);
            if (cut == Cut.WHIRL) goal[2] += .14f;
            if (cut == Cut.PLUNGE || cut == Cut.JUDGEMENT) goal[2] += .13f;
            if (cut == Cut.SHATTER) planted = 1;
            if (cut == Cut.WHIRL) {
                spin = MathHelper.TAU * ramp(.30f, 1.0f, t);
            }
            rate = t < .10f ? 24 : 55;
        } else if (view.broken()) {
            Poses.copy(Poses.BROKEN, goal);
            Poses.copy(Poses.BROKEN_FP, eyes);
            rate = 14;
        } else if (view.guard) {
            Poses.copy(heavy ? Poses.WALL : Poses.WARD, goal);
            Poses.copy(heavy ? Poses.WALL_FP : Poses.WARD_FP, eyes);
            rate = 22;
        } else if (ram) {
            Poses.copy(Poses.RAM, goal);
            Poses.copy(Poses.RAM_FP, eyes);
            rate = 20;
        } else if (leap) {
            Poses.copy(Poses.LEAP, goal);
            Poses.copy(Poses.STANCE_FP.get(Stance.FALCON), eyes);
            rate = 14;
        } else {
            boolean ready = idle < 4, still = speed < .25f && air < .4f;
            float r = running;
            float[] rest = slim ? Poses.HIP : still ? Poses.PLANTED : Poses.SHOULDERED, a = ready ? Poses.STANCE.get(view.stance) : rest, b = slim ? Poses.HIP : Poses.SHOULDERED;
            if (ready && slim) r = 0;       // a light blade can be kept up at a run
            for (int i = 0; i < goal.length; i++) goal[i] = MathHelper.lerp(ready ? r : 0, a[i], b[i]);
            Poses.copy(ready ? Poses.STANCE_FP.get(view.stance) : slim ? Poses.SLIM_FP : Poses.SHOULDERED_FP, eyes);
            planted = !ready && (slim || still) ? 1 : 0;
            rate = planted > 0 ? 6 : 9;
        }
        if (slim) goal[16] = 0;
        rests = soft(7, rests, planted, planted > 0 ? cut != null ? 24 : 6 : 14, dt);
        if (rests < .002f) rests = 0;
        settle(goal, eyes, rate, dt);
    }

    /** The black knight: between two strokes he always comes back to standing upright with the sword low, whatever is in front of him. */
    private void dread(Cut cut, float t, float dt, Swordplay.View view, float[] goal, float[] eyes) {
        float rate, planted = 0;
        idle = 9;
        if (cut != null) {
            Poses.flow(cut, t, goal);
            Poses.eyes(cut, t, goal, eyes);
            boolean two = cut == Cut.DOOM || cut == Cut.EXECUTION;
            if (cut != Cut.EXECUTION) {
                goal[16] = two ? ramp(.02f, .30f, t) * (1 - ramp(1.05f, 1.35f, t)) : 0;
            } else {
                planted = 1;
                goal[16] = ramp(.10f, .42f, t) * (1 - ramp(2.0f, 2.3f, t));
            }
            rate = t < .16f ? 12 : 48;       // no jerk at the start: the blade is already moving when it is noticed
        } else if (view.broken()) {
            Poses.copy(Poses.BROKEN, goal);
            Poses.copy(Poses.BROKEN_FP, eyes);
            goal[16] = 0;
            rate = 9;
        } else if (view.guard) {
            Poses.copy(Poses.GRIM, goal);
            Poses.copy(Poses.GRIM_FP, eyes);
            rate = 13;
        } else {
            boolean wide = view.stance == Stance.REAVER;
            float go = Math.max(ramp(.2f, 1.8f, pace), air);
            float[] a = wide ? Poses.OPEN : Poses.LOW, b = wide ? Poses.DRAWN : Poses.TRAILED;
            for (int i = 0; i < goal.length; i++) goal[i] = MathHelper.lerp(go, a[i], b[i]);
            Poses.copy(wide ? Poses.OPEN_FP : Poses.LOW_FP, eyes);
            planted = 1;
            rate = 5.5f;
        }
        goal[9] -= .26f * grasp * (1 - 1.5f * draw);      // the shoulder goes out with the hand, and comes back with it
        rests = soft(7, rests, planted, planted > 0 ? cut != null ? 16 : 5.5f : 14, dt);
        if (rests < .002f) rests = 0;
        settle(goal, eyes, rate, dt);
    }

    private void carry(float[] to, float[] eyes, float rate, float dt) {
        for (int i = 0; i < plate.length; i++) {
            plate[i] = soft(16 + i, plate[i], to[i], rate, dt);
            plateSeen[i] = soft(24 + i, plateSeen[i], eyes[i], rate, dt);
        }
    }

    /** The emerald knight: the shield leads in whatever he does, the sword waits low beside it. */
    private void warden(Cut cut, float t, float dt, Swordplay.View view, float[] goal, float[] eyes) {
        float rate, planted = 0, quick = 12, go = Math.max(ramp(.2f, 1.8f, pace), air);
        float[] at = Poses.PLATE, seenAt = Poses.PLATE_FP;
        boolean rush = view.stepped() < .68f, wall = view.stance == Stance.RAMPART;
        if (view.stance != taken) {
            if (taken != null) idle = 0;
            taken = view.stance;
        }
        idle = cut != null || view.guard || view.broken() || rush ? 0 : idle + dt;
        boolean ready = idle < 4.5f, down = cut == Cut.BASTION && t > .10f && t < 1.22f;
        drive = soft(8, drive, down ? 1 : 0, down ? 14 : 7, dt);
        if (drive < .002f) drive = 0;
        heave = .34f * ramp(.08f, .38f, t) * (1 - ramp(.58f, .69f, t));
        if (cut != null) {
            Poses.flow(cut, t, goal);
            Poses.eyes(cut, t, goal, eyes);
            goal[16] = 0;
            rate = t < .10f ? 22 : 50;
            up = cut != Cut.FLANK && cut != Cut.PIERCE;
            if (cut == Cut.BOSS) {
                boolean out = t > .17f && t < .46f;
                at = out ? Poses.PUNCH : Poses.DRAWN_BACK;
                seenAt = out ? Poses.PUNCH_FP : Poses.DRAWN_BACK_FP;
                quick = out ? 34 : 18;
                System.arraycopy(Poses.OPEN_FP, 0, eyes, 0, 9);
            } else if (cut == Cut.OVER_RIM) {
                at = Poses.DIPPED;
                seenAt = Poses.DIPPED_FP;
            } else if (cut == Cut.BASTION) System.arraycopy(Poses.OPEN_FP, 0, eyes, 0, 9);
            else {
                at = Poses.ASIDE;
                seenAt = Poses.ASIDE_FP;
            }
        } else if (view.broken()) {
            Poses.copy(Poses.BROKEN, goal);
            Poses.copy(Poses.BROKEN_FP, eyes);
            goal[16] = 0;
            goal[0] = -.24f;
            up = true;
            at = Poses.KNOCKED;
            seenAt = Poses.KNOCKED_FP;
            rate = quick = 15;
        } else {
            up = view.guard || rush || ready && wall;
            float[] a = ready && !wall && !view.guard && !rush ? Poses.VAN : Poses.OPEN, b = ready && !wall && !view.guard && !rush ? Poses.VAN : Poses.DRAWN;
            for (int i = 0; i < goal.length; i++) goal[i] = MathHelper.lerp(go, a[i], b[i]);
            Poses.copy(a == Poses.VAN ? Poses.SLIM_FP : Poses.OPEN_FP, eyes);
            if (rush) {
                goal[9] = -.30f;
                goal[10] = .24f;
                goal[11] = .11f;
                at = Poses.CHARGE;
                seenAt = Poses.CHARGE_FP;
                quick = 18;
            } else if (view.guard) {
                goal[11] += .04f;
                at = wall ? Poses.HIGH : Poses.PLATE;
                seenAt = wall ? Poses.HIGH_FP : Poses.PLATE_FP;
                quick = 20;
            } else if (ready && wall) {
                at = Poses.RESTING;
                seenAt = Poses.RESTING_FP;
                quick = 8;
            }
            planted = a == Poses.VAN ? 0 : 1;
            rate = rush || view.guard ? 14 : 6;
        }
        carry(at, seenAt, quick, dt);
        rests = soft(7, rests, planted, planted > 0 ? 7 : 14, dt);
        if (rests < .002f) rests = 0;
        settle(goal, eyes, rate, dt);
    }

    /** The quartz knight: upright and still; the sword does the moving. */
    private void prism(Cut cut, float t, float dt, Swordplay.View view, float[] goal, float[] eyes) {
        float rate, planted = 0;
        if (view.stance != taken) {
            if (taken != null) idle = 0;
            taken = view.stance;
        }
        boolean slides = view.stepped() < .32f;
        idle = cut != null || view.guard || view.broken() || slides ? 0 : idle + dt;
        if (cut != null) {
            Poses.flow(cut, t, goal);
            Poses.eyes(cut, t, goal, eyes);
            goal[16] = 0;
            rate = t < .12f ? 18 : 50;
        } else if (view.broken()) {
            Poses.copy(Poses.BROKEN, goal);
            Poses.copy(Poses.BROKEN_FP, eyes);
            goal[0] = -.24f;
            goal[16] = 0;
            rate = 13;
        } else if (view.guard) {
            Poses.copy(Poses.FLAT, goal);
            Poses.copy(Poses.FLAT_FP, eyes);
            rate = 18;
        } else {
            boolean point = idle < 4.5f && view.stance == Stance.FACET;
            float go = Math.max(ramp(.2f, 1.8f, pace), air);
            float[] a = point ? Poses.POISED : Poses.OPEN, b = point ? Poses.POISED : Poses.DRAWN;
            for (int i = 0; i < goal.length; i++) goal[i] = MathHelper.lerp(go, a[i], b[i]);
            Poses.copy(point ? Poses.SLIM_FP : Poses.OPEN_FP, eyes);
            if (slides) goal[11] += .09f;
            if (!point) goal[2] += .08f * go;       // running, the fist stays ahead of the hip, or the forearm would sink into it
            planted = point ? 0 : 1;
            rate = slides ? 14 : 7;
        }
        rests = soft(7, rests, planted, planted > 0 ? 6 : 14, dt);
        if (rests < .002f) rests = 0;
        settle(goal, eyes, rate, dt);
    }

    /** The magma knight: slow and heavy, low behind his crust, lower still when he goes over the ground. */
    private void caldera(Cut cut, float t, float dt, Swordplay.View view, float[] goal, float[] eyes) {
        float rate, planted = 0;
        if (view.stance != taken) {
            if (taken != null) idle = 0;
            taken = view.stance;
        }
        boolean surges = view.stepped() < .42f;
        idle = cut != null || view.guard || view.broken() || surges ? 0 : idle + dt;
        if (cut != null) {
            Poses.flow(cut, t, goal);
            Poses.eyes(cut, t, goal, eyes);
            if (cut == Cut.ERUPTION) {
                planted = 1;
                goal[2] += .07f;
                goal[16] = ramp(.10f, .42f, t) * (1 - ramp(2.0f, 2.3f, t));
            } else {
                goal[16] = cut == Cut.RIFT ? ramp(.02f, .30f, t) * (1 - ramp(.98f, 1.30f, t)) : 0;
            }
            rate = t < .14f ? 14 : 48;
        } else if (view.broken()) {
            Poses.copy(Poses.BROKEN, goal);
            Poses.copy(Poses.BROKEN_FP, eyes);
            goal[0] = -.24f;
            goal[16] = 0;
            rate = 11;
        } else if (view.guard) {
            Poses.copy(Poses.HUNCHED, goal);
            Poses.copy(Poses.GRIM_FP, eyes);
            rate = 14;
        } else {
            boolean ahead = !surges && idle < 4.5f && view.stance == Stance.BASALT;
            float go = Math.max(ramp(.2f, 1.8f, pace), air);
            float[] a = ahead ? Poses.SMOULDER : Poses.OPEN, b = ahead ? Poses.SMOULDER : Poses.DRAWN;
            for (int i = 0; i < goal.length; i++) goal[i] = MathHelper.lerp(go, a[i], b[i]);
            Poses.copy(ahead ? Poses.SLIM_FP : Poses.OPEN_FP, eyes);
            if (!ahead) goal[2] += .08f * go;
            if (surges) {
                goal[10] += .30f;
                goal[11] += .15f;
            }
            planted = ahead ? 0 : 1;
            rate = surges ? 13 : 6;
        }
        rests = soft(7, rests, planted, planted > 0 ? cut != null ? 16 : 6 : 14, dt);
        if (rests < .002f) rests = 0;
        settle(goal, eyes, rate, dt);
    }

    /** The cyborg: he stands still, and then he has already moved. */
    private void zero(Cut cut, float t, float dt, Swordplay.View view, float[] goal, float[] eyes) {
        float rate, planted = 0;
        if (view.stance != taken) {
            if (taken != null) idle = 0;
            taken = view.stance;
        }
        float stepped = view.stepped();
        boolean gone = stepped < .34f, hot = view.now() < view.hotUntil;
        idle = cut != null || view.guard || view.broken() || gone ? 0 : idle + dt;
        if (cut != null) {
            Poses.flow(cut, t, goal);
            Poses.eyes(cut, t, goal, eyes);
            if (!Strokes.has(cut)) {
                goal[2] += cut == Cut.ZERO_HOUR ? .10f : .21f;
                if (cut != Cut.ZERO_HOUR) goal[0] = Math.min(goal[0] - .09f, .02f);
            }
            goal[16] = 0;
            rate = cut == Cut.ZERO_HOUR && t < .40f ? 13 : t < .08f ? 30 : 62;
        } else if (view.broken()) {
            Poses.copy(Poses.BROKEN, goal);
            Poses.copy(Poses.BROKEN_FP, eyes);
            goal[0] = -.24f;
            goal[16] = 0;
            rate = 15;
        } else if (gone) {
            Poses.copy(stepped < .22f ? Poses.DASH : Poses.RAISED, goal);       // the cut in passing
            Poses.copy(stepped < .22f ? Poses.DASH_FP : Poses.OPEN_FP, eyes);
            rate = 34;
        } else if (view.guard) {
            Poses.copy(Poses.FLAT, goal);
            Poses.copy(Poses.FLAT_FP, eyes);
            rate = 26;
        } else {
            boolean ready = idle < 4.5f && view.stance == Stance.SINGLE && !hot, wide = view.stance == Stance.SWARM && idle < 4.5f;
            float go = Math.max(ramp(.2f, 1.8f, pace), air);
            float[] a = hot ? Poses.SAGGING : ready ? Poses.POISED : wide ? Poses.OPEN : Poses.LOW, b = hot ? Poses.SAGGING : ready ? Poses.POISED : wide ? Poses.DRAWN : Poses.TRAILED;
            for (int i = 0; i < goal.length; i++) goal[i] = MathHelper.lerp(go, a[i], b[i]);
            Poses.copy(ready || hot ? Poses.SLIM_FP : wide ? Poses.OPEN_FP : Poses.LOW_FP, eyes);
            if (hot) eyes[1] -= .07f;
            planted = ready ? 0 : 1;
            rate = hot ? 7 : 11;
        }
        rests = soft(7, rests, planted, planted > 0 ? 7 : 16, dt);
        if (rests < .002f) rests = 0;
        settle(goal, eyes, rate, dt);
    }

    private void settle(float[] goal, float[] eyes, float rate, float dt) {
        down = ducks && crouch != null && !changes && grounded && from.cut == null && stroke < 0 && guest == 0 && !from.broken() && (!from.guard || board && crouch == Crouch.EMERALD) && !(from.active && from.stepped() < .95f);
        if (down && guards) {
            float go = ramp(.05f, 1.1f, pace);
            for (int i = 0; i < goal.length; i++) goal[i] = MathHelper.lerp(go, crouch.still()[i], crouch.prowl()[i]);
            rate = 6.5f;
        }
        plant = crouch == null ? rests : MathHelper.lerp(kneel, rests, MathHelper.lerp(ramp(.05f, 1.1f, pace), crouch.plant(), crouch.plantOn()));
        if (board) {
            goal[16] = 0;       // behind a raised shield the left shoulder comes forward and the knees give
            float behind = raised * (1 - drive) * (1 - brace);
            goal[9] -= .30f * behind;
            goal[10] += .05f * behind;
            goal[11] += .05f * behind;
        }
        float k = ease(rate, dt);
        Quaternionf aimed = orient(goal);
        if (low && plant > 0 && (goal[4] < -.4f && stab == 0)) {
            Quaternionf turn = aimed.conjugate(new Quaternionf()).mul(Rig.lowered(aimed.transform(new Vector3f(0, 0, 1))));
            hold += MathHelper.wrapDegrees((2 * (float) Math.atan2(turn.z, turn.w) - hold) * MathHelper.DEGREES_PER_RADIAN) * MathHelper.RADIANS_PER_DEGREE * k;
        }
        for (int i = 0; i < 2; i++) {
            int j = 12 + 2 * i;
            float moves = Math.abs(body.speed[j]) + Math.abs(body.speed[j + 1]);
            lift[i] = soft(11 + i, lift[i], Math.min(moves * .022f, .05f), 14, dt);
        }
        // what he does now follows its own curve exactly; whatever he did before dies away in it, hips first and the blade last
        Cut cut = from.cut;
        boolean strikes = cut != null || stroke >= 0 || guest > 0;
        if (strikes && cut != null && at < last01 - .05f && cut != Cut.PLUNGE) blows++;
        last01 = strikes ? at : 0;
        long source = strikes ? 1000L + (cut != null ? cut.ordinal() : guest > 0 ? 400 : 500 + strokes) + 10_000L * blows : java.util.Objects.hash(down, from.guard, from.broken(), from.stance, rate, idle > 1.6f, idle > 4, idle > 4.5f, from.active, from.stepped() < .22f, from.stepped() < .34f);
        float base = strikes ? 32 : MathHelper.clamp(rate * 1.7f, 9, 34);
        for (int i = 0; i < stiff.length; i++) stiff[i] = base * (i == 11 ? 1.20f : i == 9 || i == 10 || i == 20 ? 1.05f : i > 11 && i < 16 || i > 16 && i < 20 ? 1.15f : i == Poses.N ? .92f : i < 3 ? 1.25f : 1);
        java.util.Arrays.fill(stiffSeen, base);
        for (int i = 0; i < goal.length; i++) if (i > 2 && i < 9) goal[i] = 0;
        body.step(goal, aimed, source, stiff, dt);
        striking = soft(33, striking, strikes ? 1 : 0, 12, dt);
        // the free arm keeps the balance
        Cut done = cut != null ? cut : stroke >= 0 && slim ? (series != null ? series : Poses.SLIM)[Math.floorMod(strokes, 3)] : null;
        boolean goes = done != null && !board && Strokes.free(done, at, reaches);
        loosened = soft(31, loosened, goes ? 1 : 0, goes ? 11 : 5, dt);
        if (loosened < .002f) loosened = 0;
        if (goes) {
            clenched = Strokes.hand(done) == Strokes.CALDERA;
            placed = Strokes.hand(done) == Strokes.PRISM;
        }
        for (int i = 0; i < 3; i++) {
            if (goes && loosened < .02f) arm[i].x = reaches.get(i);
            if (goes) arm[i].to(reaches.get(i), 22, dt);
        }
        loose.set(arm[0].x, arm[1].x, arm[2].x);
        // and the head goes a little with the shoulders
        float[] leans = cut == null || cut == Cut.ZERO_HOUR ? new float[2] : Strokes.view(cut, at);
        viewRoll = rolls.to(leans[0], 16, dt);
        viewNod = nods.to(leans[1], 16, dt) + jolt * .55f;
        float[] three = {eyes[0], eyes[1], eyes[2]};
        sight.step(three, orient(eyes), source, stiffSeen, dt);
        System.arraycopy(sight.at, 0, seen, 0, 3);
    }

    private final Spring.Blend body = new Spring.Blend(pose, sword), sight = new Spring.Blend(new float[] {seen[0], seen[1], seen[2]}, seenSword);
    private final float[] stiff = new float[Poses.N + 1], stiffSeen = new float[4];
    private Swordplay.View from;
    private float at, last01, guest;
    private long blows;
    private final Vector3f reaches = new Vector3f();

    /** The turn that points a sword (blade along z, edge down) along a pose's directions. */
    static Quaternionf orient(float[] p) {
        Vector3f d = new Vector3f(p[3], p[4], p[5]).normalize(), y = new Vector3f(p[6], p[7], p[8]).negate();
        y.sub(new Vector3f(d).mul(y.dot(d)));
        if (y.lengthSquared() < 1e-4f) y.set(0, 1, 0).sub(new Vector3f(d).mul(d.y));
        y.normalize();
        return new Quaternionf().setFromNormalized(new Matrix3f(y.cross(d, new Vector3f()), y, d));
    }
}
