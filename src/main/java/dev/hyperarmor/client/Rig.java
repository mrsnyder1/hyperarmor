package dev.hyperarmor.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Poses the human-proportioned suit. On foot nothing is taken from the game's box figure but where it looks: feet are planted and lifted by {@link Motion}, legs and arms are
 * solved from where feet and fists have to be. Space: metres, feet at the origin, x to the wearer's left, y up, z ahead (as in scripts/samurai.py).
 */
final class Rig {
    static final float SX = .222f, SY = 1.405f, SZ = -.01f, UPPER = .28f, LOWER = .253f;
    private static final float HX = .098f, HY = .93f, KY = .50f, AY = .095f, AZ = -.012f, THIGH = HY - KY, SHIN = KY - AY, LEG = THIGH + SHIN - .003f, BALL = .11f, HEEL = -.07f;
    private static final Vector3f WAIST = new Vector3f(0, .97f, 0), NECK = new Vector3f(0, 1.475f, -.005f), CAPE = new Vector3f(0, 1.425f, -.165f);
    /** Fist centre from the wrist; x is mirrored for the right hand. */
    private static final Vector3f GRIP = new Vector3f(-.030f, -.083f, .002f);
    /** How far behind the right fist the left one holds. */
    static final float SPREAD = .128f;
    /** The scabbard's mouth, where the left hand rests, and the way it points (see saya() in samurai.py). */
    private static final Vector3f SCABBARD = new Vector3f(.193f, .991f, .128f), SCABBARD_WAY = new Vector3f(-.30f, .36f, .88f).normalize();

    /** Everything but the hanging panels, which need memory (see {@link #panels}). Matrices take rest-pose coordinates to the posed ones. */
    static final class Pose {
        final Map<String, Matrix4f> bones = new HashMap<>();
        final Matrix4f[] hands = new Matrix4f[2];
        final boolean[] open = new boolean[2];      // an empty hand hangs loose; the other mesh is a fist
        final Matrix4f torso = new Matrix4f(), pelvis = new Matrix4f();
        final Vector3f[] thigh = {new Vector3f(), new Vector3f()}, knee = {new Vector3f(), new Vector3f()};
        float shift;

        Matrix4f get(String bone) { return bones.get(bone); }
    }

    private Rig() {}

    /** A model part's turn, from the game's model space (y down, z back) to ours. */
    private static Quaternionf turn(ModelPart p) { return new Quaternionf().rotationZYX(-p.roll, -p.yaw, p.pitch); }

    private static Matrix4f around(Vector3f at, Quaternionf q, float x, float y, float z) { return new Matrix4f().translation(at).rotate(q).translate(-x, -y, -z); }

    private static Quaternionf yaw(float a) { return new Quaternionf().rotationY(a); }

    static Pose pose(BipedEntityModel<?> model, BipedEntityRenderState s, Outfit outfit, Motion m) {
        Pose p = new Pose();
        for (int i = 0; i < 2; i++) p.open[i] = !holds(s, i == 0);
        // the cyborg does not breathe, sway or bounce; the samurai glides over the ground, as he was taught
        boolean machine = "cyborg".equals(outfit.chest()), glides = "samurai".equals(outfit.chest()) && outfit.twoHanded();
        float alive = m.wood ? 0 : machine ? .15f : 1, bounce = machine ? .45f : glides ? .60f : m.giant ? 1.35f : 1, twist = machine ? .60f : 1;
        float breath = MathHelper.sin(s.age * .067f) * alive;
        // nobody stands like a post: the weight wanders a little from one foot to the other
        float idle = alive * (1 - Motion.ramp(.1f, .8f, m.pace)), drift = idle * (.6f * MathHelper.sin(m.time * .71f) + .4f * MathHelper.sin(m.time * 1.13f + 1)), drift2 = idle * (.6f * MathHelper.sin(m.time * .53f + 2) + .4f * MathHelper.sin(m.time * .97f));
        boolean floating = s.isSwimming || s.isGliding || s.leaningPitch > .01f, afoot = !floating && !s.hasVehicle, guard = outfit.twoHanded();
        float go = afoot ? Motion.ramp(.05f, 1.1f, m.pace) : 0, run = afoot ? Motion.ramp(1.8f, 5f, m.pace) : 0, turnYaw, lean, roll = 0, sway = 0;
        float trunk = guard ? m.pose[9] * (1 - .45f * go * (1 - .75f * m.striking)) : afoot ? m.knelt(9) : 0, low = afoot ? m.low01 * (1 - m.kneel) : 0, forward = Motion.ramp(-.3f, .3f, m.ahead), calm = guard ? .55f : 1;
        float faceYaw = Float.isNaN(m.lookYaw) ? -model.head.yaw : m.aimYaw.x, facePitch = Float.isNaN(m.lookYaw) ? model.head.pitch : m.aimPitch.x;
        float blow = afoot && m.bare ? m.thrown[1] - m.thrown[0] - .45f * (m.drawn[1] - m.drawn[0]) : 0, struck = m.bare ? Math.max(m.thrown[0], m.thrown[1]) : 0;       // the whole trunk goes into it
        if (afoot) {
            float bodyYaw = Float.isNaN(m.lookYaw) ? faceYaw : m.trunkYaw.x, bodyPitch = Float.isNaN(m.lookYaw) ? facePitch : m.trunkPitch.x, w = go * twist * (.55f + .45f * Math.abs(m.ahead)) * (1 - .7f * m.air);
            Quaternionf hips = yaw((guard ? m.pose[17] : m.knelt(17) + .45f * blow + m.fist(9)) * (1 - .45f * go) + wave(m, Gait.HIP_YAW) * w * (2 * forward - 1)).rotateX(.35f * go * .10f * run + wave(m, Gait.HIP_PITCH) * w + low * .12f).rotateZ(wave(m, Gait.HIP_ROLL) * w * .75f - drift * .020f);
            legs(p, m, go, run, guard, low, hips, breath, bounce, drift);
            // a swordsman turns and tips the whole trunk towards what he faces, not just his arms
            turnYaw = m.reelTurn + trunk + .62f * blow + m.fist(6) + (guard ? aimYaw(bodyYaw) * (1 - m.plant) : 0) + wave(m, Gait.YAW) * w * calm * (2 * forward - 1) + drift2 * .025f;
            lean = m.reelLean + .13f * struck + m.fist(7) + (guard ? m.pose[10] : .01f + m.knelt(10)) + go * (.05f + .13f * run + .06f * m.running) * MathHelper.lerp(forward, -.35f, 1) + wave(m, Gait.PITCH) * w * calm + m.leanAhead + low * .34f + breath * .010f + m.air * .10f + m.give * .7f + (guard ? MathHelper.clamp(bodyPitch * .28f, -.22f, .30f) * (1 - m.plant) : 0);
            roll = (guard ? m.pose[20] : m.knelt(20)) - m.left * go * .10f - m.leanLeft + wave(m, Gait.ROLL) * w * calm + drift * .012f;
        } else {
            legsByModel(p, model, s, floating);
            turnYaw = 0;
            lean = 0;
        }
        Quaternionf bend = floating ? turn(model.body) : yaw(turnYaw).rotateX(lean).rotateZ(roll);
        p.torso.translation(p.pelvis.transformPosition(new Vector3f(WAIST))).rotate(bend).translate(-WAIST.x, -WAIST.y, -WAIST.z);
        for (String b : new String[] {"body", "bodyc", "saya"}) p.bones.put(b, p.torso);
        // head
        Quaternionf look = yaw(-m.trail).mul(turn(model.head));
        if (outfit.robe()) p.bones.put("head", around(p.torso.transformPosition(new Vector3f(NECK)), look, NECK.x, NECK.y, NECK.z));
        else p.bones.put("head", new Matrix4f().translation(0, 1.40f - model.head.pivotY / 16f * .9375f, 0).rotate(look).scale(1.42f).translate(-NECK.x, -NECK.y, -NECK.z));
        p.bones.put("oxhorns", p.bones.get("head"));
        p.bones.put("hips", p.pelvis);
        p.bones.put("headc", p.bones.get("head"));
        p.bones.put("cape", around(p.torso.transformPosition(new Vector3f(CAPE)), yaw(turnYaw).rotateX(lean * .3f), CAPE.x, CAPE.y, CAPE.z));
        if (guard) guard(p, m, breath, go, run, faceYaw, facePitch, outfit.swordLeft());
        else {
            for (int i = 0; i < 2; i++) {
                int side = i == 0 ? 1 : -1;
                ModelPart part = i == 0 ? model.leftArm : model.rightArm;
                boolean holds = holds(s, i == 0);
                boolean byModel = !afoot || part.pitch < -1.1f || s.isUsingItem || s.handSwingProgress > 0 && !m.bare;
                Vector3f shoulder = p.torso.transformPosition(new Vector3f(side * SX, SY, SZ));
                Matrix4f upper, fore;
                if (byModel) {
                    boolean aiming = part.pitch < -1.1f;
                    Quaternionf q = new Quaternionf().rotationZ(side * (aiming ? .02f : .15f)).mul(turn(part));
                    upper = around(shoulder, q, side * SX, SY, SZ);
                    fore = new Matrix4f(upper).translate(side * SX, 1.125f, SZ).rotateX(aiming ? -.12f : -.35f).translate(-side * SX, -1.125f, -SZ);
                    arm(p, i, upper, fore, fore);
                } else {
                    // hanging, then swinging as recorded; the armour keeps it off the ribs
                    float ph = m.phase + i * .5f, hang = holds ? .45f : 1, off = .065f + .020f * run + (m.giant ? .035f : 0);
                    Vector3f w = new Vector3f(wave(m, Gait.WRIST, ph), wave(m, Gait.WRIST + 1, ph), wave(m, Gait.WRIST + 2, ph)), e = new Vector3f(wave(m, Gait.ELBOW, ph), wave(m, Gait.ELBOW + 1, ph), wave(m, Gait.ELBOW + 2, ph));
                    Vector3f restW = new Vector3f(.075f, -.505f, .085f), restE = new Vector3f(.075f, -.275f, -.020f);
                    if (m.giant) { restW.set(.135f, -.485f, .095f); restE.set(.135f, -.265f, -.020f); }
                    if (holds) {
                        w.lerp(new Vector3f(.05f, -.44f, .20f), 1 - hang);
                        restW.set(.075f, -.45f, .22f);
                    }
                    w.x += off;
                    e.x += off;
                    w = restW.lerp(w, go);
                    e = restE.lerp(e, go);
                    w.add(.05f * m.air, .10f * m.air, .04f * m.air + drift2 * .008f - m.leanAhead * .35f).add(0, -m.give * .3f + breath * .003f, 0);
                    w.x *= side;
                    e.x *= side;
                    Quaternionf from = p.torso.getNormalizedRotation(new Quaternionf());
                    // shoulders carry the swing, but hands hang plumb, not square to a leaning chest
                    from.slerp(yaw(turnYaw), .45f * (1 - run * .5f));
                    from.transform(w).add(shoulder);
                    if (i == 0 && !holds && m.kneel > 0) {
                        rest(p, m, shoulder, p.torso.getNormalizedRotation(new Quaternionf()), w, null);
                        p.open[0] = !(m.crouch.fist() && m.kneel > .5f && m.pace < .4f);
                    }
                    Vector3f bent = from.transform(new Vector3f(e.x, e.y, e.z - .06f));
                    if (m.giant && i == 1 && !holds && m.kneel > 0) {
                        w.lerp(new Vector3f(p.knee[1]).add(-m.crouch.at().x, m.crouch.at().y, m.crouch.at().z), m.kneel * (1 - go));
                        p.open[1] = !(m.kneel > .5f && m.pace < .4f);
                    }
                    if (m.fistsOn > 0 && !holds) {
                        int at = i == 0 ? 3 : 0;
                        Quaternionf aim = yaw(aimYaw(faceYaw)).rotateX(facePitch * .4f);
                        w.lerp(aim.transform(new Vector3f(m.fists[at], m.fists[at + 1] + breath * .004f, m.fists[at + 2] - .05f * m.jolt)).add(shoulder), m.fistsOn);
                        w.lerp(outside(p, new Vector3f(w)), m.fistsOn);
                        float raised = Motion.ramp(-.05f, .35f, m.fists[at + 1]);
                        bent.normalize().lerp(aim.transform(new Vector3f(side * .9f, MathHelper.lerp(raised, -.65f, .05f), MathHelper.lerp(raised, -.15f, .55f))), m.fistsOn);
                        if (m.fistsOn > .3f) p.open[i] = false;
                    }
                    if (m.bare && !holds) {
                        Quaternionf aim = yaw(aimYaw(faceYaw)).rotateX(facePitch * .8f);
                        w.lerp(aim.transform(new Vector3f(side * .13f, -.20f, -.08f)).add(shoulder), m.drawn[i]);
                        w.lerp(aim.transform(new Vector3f(-side * .13f, -.03f, .50f)).add(shoulder), m.thrown[i]);
                        bent.normalize().lerp(aim.transform(new Vector3f(side * .8f, -.6f, -.1f)), Math.max(m.thrown[i], m.drawn[i]));
                        if (m.clenched(i)) p.open[i] = false;
                    }
                    reach(p, i, shoulder, w, bent, null);
                    upper = p.get(i == 0 ? "arm" : "arm_r");
                    fore = p.get(i == 0 ? "elbow" : "elbow_r");
                }
                // A free left hand stays on the scabbard, as it must on anyone who runs with two swords in the belt.
                if (i == 0 && "samurai".equals(outfit.chest()) && !holds && !byModel) onScabbard(p, 1 - .85f * m.air, bend, fore, shoulder);
                if (outfit.katana() && !outfit.robe() && (i == 0) == outfit.swordLeft()) {
                    // no suit: the sword goes into the box figure's own fist
                    p.bones.put("katana", new Matrix4f().translation(side * .293f, 1.289f - (part.pivotY - 2) / 16f * .9375f, 0).rotate(turn(part)).translate(side * .04f, -.60f, .03f));
                } else if (outfit.katana() && (i == 0) == outfit.swordLeft()) p.bones.put("katana", grip(p.hands[i], side));
            }
        }
        if (outfit.shield() && !guard) {
            if (outfit.robe() && !floating) {
                Vector3f shoulder = p.torso.transformPosition(new Vector3f(SX, SY, SZ)), w = new Vector3f();
                Quaternionf turned = p.torso.getNormalizedRotation(new Quaternionf()), q = board(p, m, shoulder, turned, w, false);
                reach(p, 0, shoulder, w, pole(0, w, shoulder, turned), q);
            } else if (outfit.robe()) p.bones.put("emshield", grip(p.hands[0], 1).rotateX(MathHelper.HALF_PI).rotateY(MathHelper.HALF_PI));
            else p.bones.put("emshield", new Matrix4f().translation(.293f, 1.289f - (model.leftArm.pivotY - 2) / 16f * .9375f, 0).rotate(turn(model.leftArm)).translate(.06f, -.45f, .03f).rotateY(1.25f * (1 - m.raised)));
        }
        alias(p);
        return p;
    }

    /** A wrist kept clear of the golem's chest, with room for the forearm behind it. */
    private static Vector3f outside(Pose p, Vector3f wrist) {
        Vector3f q = new Matrix4f(p.torso).invert().transformPosition(new Vector3f(wrist));
        float ax = .345f, az = .335f, n = Math.max((float) Math.hypot(q.x / ax, q.z / az), .05f), h = Math.max(.35f - Math.abs(n - 1), 0) / .35f, to = Math.max(n, 1) + h * h * .35f / 4;
        float at = Motion.ramp(.86f, 1.02f, q.y) * (1 - Motion.ramp(1.44f, 1.58f, q.y)), k = 1 + (to / n - 1) * at;
        return p.torso.transformPosition(new Vector3f(q.x * k, q.y, q.z * k));
    }

    private static void alias(Pose p) { for (String sword : new String[] {"greatsword", "longsword", "blacksword", "emsword", "qsword", "magmasword", "cykatana"}) p.bones.put(sword, p.bones.get("katana")); }

    /** Where the hanging shield is held: over its upper edge, a little ahead of the middle of its weight. Then the turn from the wearer to its face, hanging and raised. */
    private static final Vector3f EDGE = new Vector3f(.110f, .252f, .064f);

    /** Wrist and turn of a left hand with the great shield, whose place is set as well: hung at the side by its edge, or up before the body with the fist on the bar. */
    private static Quaternionf board(Pose p, Motion m, Vector3f shoulder, Quaternionf trunk, Vector3f wrist, boolean eyes) {
        float up = Motion.ramp(0, 1, m.raised), run = Motion.ramp(1.8f, 5f, m.pace), ahead = swing(m, 1) * (1 - up);
        float[] at = eyes ? m.plateSeen : m.plate;
        Quaternionf hung = new Quaternionf(trunk).rotateY(1.30f).rotateX(-.09f - .10f * run).rotateZ(ahead * .10f - .16f * run), held = new Quaternionf(trunk).rotateY(at[3]).rotateX(at[4]);
        Vector3f edge = trunk.transform(eyes ? new Vector3f(.125f, -.215f, .33f) : new Vector3f(.150f + .02f * run, -.520f + .05f * run + .02f * ahead * ahead, .060f + .05f * run + ahead * .055f)).add(shoulder);
        Vector3f low = new Vector3f(edge).sub(hung.transform(new Vector3f(EDGE))), high = trunk.transform(new Vector3f(at[0], at[1], at[2])).add(shoulder);
        Quaternionf turn = new Quaternionf(hung).slerp(held, up);
        Vector3f place = new Vector3f(low).lerp(high, up);
        // hanging, the thumb points ahead along the edge; raised, it points up the bar and the forearm lies behind the shield
        Quaternionf hand = lowered(hung.transform(new Vector3f(-1, 0, 0)));
        Vector3f z = held.transform(new Vector3f(0, 1, 0)), y = held.transform(new Vector3f(1, -.28f, -.35f));
        y.sub(new Vector3f(z).mul(y.dot(z))).normalize();
        hand.slerp(new Quaternionf().setFromNormalized(new Matrix3f(y.cross(z, new Vector3f()), y, z)), up);
        Vector3f fist = new Vector3f(edge).lerp(high, up);
        float drive = eyes ? m.drive : Math.max(m.drive, m.brace);
        if (drive > 0) {      // on its point before him, whichever way the trunk bends: the hand on the upper edge
            float d = Motion.ramp(0, 1, drive);
            Quaternionf stands = new Quaternionf().rotationYXZ(.04f, -.03f, 0);
            Vector3f planted = eyes ? new Vector3f(.04f, -.66f + m.heave * 1.1f, .52f) : new Vector3f(.03f, .545f + m.heave, .47f + .17f * m.brace), rim = stands.transform(new Vector3f(EDGE)).add(planted);
            // the wrist stays straight: the hand comes the way the arm does, and lies a little askew on the edge if it must
            Vector3f rise = new Vector3f(shoulder).add(.10f, -.06f, 0).sub(rim).normalize(), along = stands.transform(new Vector3f(-1, 0, 0));
            along.sub(new Vector3f(rise).mul(along.dot(rise) * .7f)).normalize();
            rise.sub(new Vector3f(along).mul(rise.dot(along))).normalize();
            float round = eyes ? 0 : .12f * MathHelper.sin(d * MathHelper.PI);      // out before the chest on the way
            place.lerp(planted, d).add(0, 0, round);
            turn.slerp(stands, d);
            fist.lerp(rim, d).add(0, 0, round);
            hand.slerp(new Quaternionf().setFromNormalized(new Matrix3f(rise.cross(along, new Vector3f()), rise, along)), d);
        }
        p.bones.put("emshield", new Matrix4f().translation(place).rotate(turn));
        wrist.set(fist).sub(hand.transform(new Vector3f(GRIP)));
        return hand;
    }

    /** The same in the wearer's own eyes, with nothing or something of the game's in the other hand. */
    static void boardArm(Pose p, Motion m, Vector3f shoulder) {
        Vector3f w = new Vector3f();
        Quaternionf q = board(p, m, shoulder, new Quaternionf(), w, true);
        reach(p, 0, shoulder, w, pole(0, w, shoulder, new Quaternionf()), q);
    }

    private static boolean holds(Object state, boolean left) { return state instanceof HeldStacks h && !(left ? h.hyperarmor$left() : h.hyperarmor$right()).isEmpty(); }

    private static float wave(Motion m, int curve) { return Gait.body(curve, m.phase, m.pace); }

    /** Of the left side; for the right one half a stride later. Without the mean of the arms' height this is a movement about zero. */
    private static float wave(Motion m, int curve, float phase) { return Gait.body(curve, phase, m.pace); }

    /** The lower of two heights, without a corner where they meet. */
    private static float least(float a, float b, float soft) {
        float h = MathHelper.clamp(.5f + .5f * (b - a) / soft, 0, 1);
        return MathHelper.lerp(h, b, a) - soft * h * (1 - h);
    }

    private static void legs(Pose p, Motion m, float go, float run, boolean guard, float low, Quaternionf hips, float breath, float bounce, float drift) {
        float still = 1 - go, up = 1 - .7f * m.air;
        float height = HY - .014f - go * (.016f + .030f * run) - low * .17f - (guard ? m.pose[11] : m.knelt(11) + m.fist(8)) * (1 - .35f * go) + wave(m, Gait.RISE) * go * bounce * up * (guard ? .85f : 1) + breath * .002f - m.give;
        float sway = m.hipLeft + (guard ? m.pose[18] : m.knelt(18)) + (wave(m, Gait.SWAY) * go * (guard ? .6f : .9f) + drift * .010f) * bounce, ahead = m.hipAhead + (guard ? m.pose[19] : m.knelt(19) + m.fist(10)) + wave(m, Gait.SURGE) * go * bounce * .8f;
        float[][] at = {m.feet[0].at, m.feet[1].at};        // x, z, height, pitch, turn
        Vector3f[] hip = new Vector3f[2], ankle = new Vector3f[2];
        Quaternionf[] foot = new Quaternionf[2];
        float[] tilt = new float[2];
        float free = height;
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;
            float[] f = at[i];
            foot[i] = yaw(f[4]).rotateX(f[3]);
            // it rolls over the ball of the foot, or back onto the heel
            float pivot = f[3] >= 0 ? BALL : HEEL;
            ankle[i] = yaw(f[4]).transform(new Vector3f(0, 0, pivot)).add(f[0], f[2] + Math.max(f[3], 0) * .040f, f[1]).add(foot[i].transform(new Vector3f(0, AY, AZ - pivot)));
            hip[i] = hips.transform(new Vector3f(side * HX, 0, 0));
            tilt[i] = hip[i].y;
            hip[i].add(sway, 0, ahead);
            float dx = ankle[i].x - hip[i].x, dz = ankle[i].z - hip[i].z;
            // a leg never locks straight; one in the air may trail behind, the one that carries sets how high he stands
            float most = ankle[i].y - tilt[i] + MathHelper.sqrt(Math.max(LEG * LEG * .978f - dx * dx - dz * dz, .05f)) + f[2] * 1.5f + Math.max(f[3], 0) * .40f;
            height = least(height, most, .035f);
        }
        height = free - m.reach(free - height);
        p.shift = height - HY;
        p.pelvis.translation(sway, height, ahead).rotate(hips).translate(0, -HY, 0);
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;
            hip[i].y = height + tilt[i];
            Vector3f to = new Vector3f(ankle[i]).sub(hip[i]);
            float d = Math.max(least(to.length(), LEG, .075f), .25f);
            to.normalize();
            float a = (THIGH * THIGH - SHIN * SHIN + d * d) / (2 * d), h = MathHelper.sqrt(Math.max(THIGH * THIGH - a * a, 0));
            // the knee goes where the foot points, a little outwards
            Vector3f pole = yaw(at[i][4] * .8f).transform(new Vector3f(side * MathHelper.lerp(still, .04f, guard ? .16f : .06f), 0, 1));
            pole.sub(new Vector3f(to).mul(pole.dot(to))).normalize();
            Vector3f knee = new Vector3f(to).mul(a).add(new Vector3f(pole).mul(h)).add(hip[i]), end = new Vector3f(to).mul(d).add(hip[i]);
            Matrix4f thigh = around(hip[i], limb(hip[i], knee, pole), side * HX, HY, 0), shin = around(knee, limb(knee, end, pole), side * HX, KY, 0);
            Vector3f joint = shin.transformPosition(new Vector3f(side * HX, AY, 0));
            String r = i == 0 ? "" : "_r";
            both(p, "leg", r, thigh);
            both(p, "shin", r, shin);
            both(p, "foot", r, around(joint, foot[i], side * HX, AY, AZ));
            for (String b : LOWER_LIMB) p.bones.put(b + (i == 0 ? "x" : "y"), p.bones.get(b + r));
            p.thigh[i].set(knee).sub(hip[i]).normalize();
            p.knee[i].set(knee);
        }
    }

    /** The turn of a limb that hangs straight at rest and bends towards the pole. */
    private static Quaternionf limb(Vector3f from, Vector3f to, Vector3f pole) {
        Vector3f y = new Vector3f(from).sub(to).normalize(), z = new Vector3f(pole).sub(new Vector3f(y).mul(pole.dot(y))).normalize();
        return new Quaternionf().setFromNormalized(new Matrix3f(y.cross(z, new Vector3f()), y, z));
    }

    /** Riding, swimming and gliding keep the game's own angles. */
    private static void legsByModel(Pose p, BipedEntityModel<?> model, BipedEntityRenderState s, boolean floating) {
        float amp = s.hasVehicle ? 0 : Math.min(s.limbAmplitudeMultiplier, 1), phase = s.limbFrequency * .6662f;
        p.shift = s.hasVehicle ? -.20f : 0;
        p.pelvis.translation(0, p.shift, 0);
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;
            ModelPart part = i == 0 ? model.leftLeg : model.rightLeg;
            float thigh = s.hasVehicle ? -1.32f : part.pitch * .62f - .10f * amp, bend = s.hasVehicle ? 1.25f : .05f + amp * (.22f + Math.max(0, MathHelper.sin(i == 0 ? phase + MathHelper.PI : phase)));
            Quaternionf q = new Quaternionf();
            if (s.hasVehicle) q.rotateY(side * .20f).rotateX(thigh);
            else q.rotateZ(side * .055f * (1 - amp * .6f)).rotateY(side * .12f * (1 - amp * .5f) - part.yaw).rotateX(thigh);
            Matrix4f hip = around(new Vector3f(side * HX, HY, 0), q, side * HX, HY, 0), knee = new Matrix4f(hip).translate(side * HX, KY, 0).rotateX(bend).translate(-side * HX, -KY, 0);
            Matrix4f ankle = new Matrix4f(knee).translate(side * HX, AY, AZ).rotateX(floating ? .5f : .05f).translate(-side * HX, -AY, -AZ);
            q.transform(p.thigh[i].set(0, -1, 0));
            String r = i == 0 ? "" : "_r";
            both(p, "leg", r, hip.translateLocal(0, p.shift, 0));
            both(p, "shin", r, knee.translateLocal(0, p.shift, 0));
            both(p, "foot", r, ankle.translateLocal(0, p.shift, 0));
            for (String b : LOWER_LIMB) p.bones.put(b + (i == 0 ? "x" : "y"), p.bones.get(b + r));
        }
    }

    private static final String[] LOWER_LIMB = {"leg", "shin", "foot"};

    private static void both(Pose p, String bone, String suffix, Matrix4f m) {
        p.bones.put(bone + suffix, m);
        p.bones.put(bone + "c" + suffix, m);
    }

    private static void arm(Pose p, int i, Matrix4f upper, Matrix4f fore, Matrix4f hand) {
        String r = i == 0 ? "" : "_r";
        int side = i == 0 ? 1 : -1;
        both(p, "arm", r, upper);
        p.bones.put("elbow" + r, fore);
        // the bones of the forearm cross over: it turns with the hand, the elbow's plates do not
        Quaternionf rel = fore.getNormalizedRotation(new Quaternionf()).conjugate().mul(hand.getNormalizedRotation(new Quaternionf()));
        float twist = 2 * (float) Math.atan2(rel.y, rel.w);
        if (twist > MathHelper.PI) twist -= MathHelper.TAU;
        if (twist < -MathHelper.PI) twist += MathHelper.TAU;
        both(p, "fore", r, new Matrix4f(fore).translate(side * SX, 0, SZ).rotateY(twist * .92f).translate(-side * SX, 0, -SZ));
        both(p, p.open[i] ? "open" : "hand", r, hand);
        p.bones.put(i == 0 ? "forex" : "forey", p.bones.get("fore" + r));
        p.hands[i] = hand;
        // the shoulder guard hangs from the straps and follows the arm half way
        Quaternionf base = p.torso.getNormalizedRotation(new Quaternionf()), q = upper.getNormalizedRotation(new Quaternionf());
        p.bones.put("sode" + r, around(upper.transformPosition(new Vector3f(side * SX, SY, SZ)), base.slerp(q, .5f), side * SX, SY, SZ));
        p.bones.put(i == 0 ? "sodex" : "sodey", p.bones.get("sode" + r));
    }

    /** Where something held sits: origin in the fist, z along the handle. */
    static Matrix4f grip(Matrix4f hand, int side) { return new Matrix4f(hand).translate(side * SX + side * GRIP.x, .872f + GRIP.y, SZ + GRIP.z); }

    private static float aimYaw(float headYaw) { return MathHelper.clamp(headYaw * .6f, -.7f, .7f); }

    /** Something arms cannot pass through: the cuirass (an upright oval drum) or the helmet with its neck guard (an egg). Sizes from the mesh. */
    static final class Solid {
        private final Matrix4f in;
        private final Quaternionf out;
        private final boolean helmet;
        private final Vector3f v = new Vector3f();

        Solid(Matrix4f bone, boolean helmet) {
            in = bone.invert(new Matrix4f());
            out = bone.getNormalizedRotation(new Quaternionf());
            this.helmet = helmet;
        }

        /** How deep a ball sits inside; the way out goes to normal if that is given. */
        float depth(Vector3f at, float radius, Vector3f normal) {
            in.transformPosition(at, v);
            float a, b, y = 0, deepest = 9;
            if (helmet) {
                a = b = .225f + radius;
                y = (v.y - 1.66f) / (.22f + radius);
            } else {
                a = .200f + radius;
                b = .180f + radius;
                v.z += .005f;
                deepest = Math.min(1.45f - v.y, v.y - .86f);
                if (deepest <= 0) return 0;
            }
            float x = v.x / a, z = v.z / b, e = MathHelper.sqrt(x * x + y * y + z * z);
            if (e >= 1) return 0;
            if (normal != null) {
                normal.set(x / a, 0, z / b);
                if (normal.lengthSquared() < 1e-5f) normal.set(0, 0, 1);
                out.transform(normal.normalize());
            }
            return Math.min((1 - e) * b, deepest);
        }
    }

    private static final int BALLS = 7;

    /** Ball n of an arm: three down the upper arm, three down the forearm, one in the fist. Returns its radius. */
    private static float ball(int n, Vector3f shoulder, Vector3f elbow, Vector3f wrist, Vector3f fist, Vector3f out) {
        switch (n) {
            case 0 -> shoulder.lerp(elbow, .62f, out);
            case 1 -> shoulder.lerp(elbow, .82f, out);
            case 2 -> out.set(elbow);
            case 3 -> elbow.lerp(wrist, .33f, out);
            case 4 -> elbow.lerp(wrist, .67f, out);
            case 5 -> out.set(wrist);
            default -> out.set(fist);
        }
        return n == 0 ? .030f : n == 1 ? .048f : n < 5 ? .060f : .050f;
    }

    private static Vector3f elbow(Vector3f shoulder, Vector3f wrist, Vector3f pole, float swivel, Vector3f out) {
        Vector3f to = new Vector3f(wrist).sub(shoulder);
        float dist = MathHelper.clamp(to.length(), .12f, UPPER + LOWER - .004f), a = (UPPER * UPPER - LOWER * LOWER + dist * dist) / (2 * dist), h = MathHelper.sqrt(Math.max(UPPER * UPPER - a * a, 0));
        to.normalize();
        out.set(pole).sub(new Vector3f(to).mul(pole.dot(to))).normalize().rotateAxis(swivel, to.x, to.y, to.z);
        return out.mul(h).fma(a, to).add(shoulder);
    }

    /** The turn of the elbow about the line from shoulder to wrist that best keeps the arm out of the armour, staying near the natural one. */
    private static float swivel(Vector3f shoulder, Vector3f wrist, Vector3f fist, Vector3f pole, Solid[] solids) {
        int n = 14;
        float step = .15f, best = Float.MAX_VALUE;
        float[] cost = new float[2 * n + 1];
        int at = n;
        Vector3f e = new Vector3f(), c = new Vector3f();
        for (int k = 0; k <= 2 * n; k++) {
            float a = (k - n) * step;
            elbow(shoulder, wrist, pole, a, e);
            float sum = a * a * .00012f;
            for (int b = 0; b < 5; b++) {
                float rad = ball(b, shoulder, e, wrist, fist, c);
                for (Solid s : solids) {
                    float d = s.depth(c, rad, null);
                    sum += d * d;
                }
            }
            cost[k] = sum;
            if (sum < best) {
                best = sum;
                at = k;
            }
        }
        float fine = 0;
        if (at > 0 && at < 2 * n) {
            float l = cost[at - 1], g = cost[at + 1], q = l - 2 * best + g;
            if (q > 1e-9f) fine = MathHelper.clamp(.5f * (l - g) / q, -.5f, .5f);
        }
        return (at - n + fine) * step;
    }

    /** Sword in both hands, in the pose that {@link Motion} has reached; it follows the eyes. */
    private static void guard(Pose p, Motion m, float breath, float go, float run, float headYaw, float headPitch, boolean left) {
        float bounce = go * MathHelper.cos(m.phase * 2 * MathHelper.TAU - m.duty() * MathHelper.TAU) * (.006f + .012f * run), kick = m.jolt;
        Vector3f g = new Vector3f(m.pose[0], m.pose[1] + p.shift * .9f + breath * .004f - bounce, m.pose[2] - .045f * kick), d = new Vector3f(0, 0, 1);
        float free = 1 - m.plant;       // a sword planted in the ground does not follow the eyes
        Quaternionf aim = yaw(aimYaw(headYaw) * free).rotateX(MathHelper.clamp(headPitch * .55f, -.6f, .5f) * free), sword = new Quaternionf(aim).rotateX(-.10f * kick).mul(m.sword);
        if (m.slim) {
            float ahead = swing(m, -1) * m.plant;
            g.add(0, .02f * ahead * ahead + .05f * run * m.plant, ahead * (.09f + .07f * run));
            sword.rotateLocalX(-ahead * (.16f + .10f * run) + .10f * run * m.plant);
        }
        Vector3f c = p.torso.transformPosition(new Vector3f(0, 1.30f, 0));
        g.sub(0, 1.30f + p.shift * .9f, 0).rotate(aim).add(c.x, 1.30f + p.shift * .9f, c.z - .02f);
        hold(p, g, sword, new Vector3f[] {p.torso.transformPosition(new Vector3f(SX, SY, SZ)), p.torso.transformPosition(new Vector3f(-SX, SY, SZ))}, left, m.board ? 0 : m.pose[16], p.torso.getNormalizedRotation(new Quaternionf()), m, new Solid[] {new Solid(p.torso, false), new Solid(p.get("head"), true)});
    }

    /**
     * Puts the fists on a sword and solves the arms. Shoulders give a little; what they cannot reach is pulled in, so that no hand ever leaves the hilt.
     * @param both 1 with the left hand on the hilt, 0 with it at the scabbard
     */
    static void hold(Pose p, Vector3f g, Quaternionf sword, Vector3f[] shoulders, boolean left, float both, Quaternionf trunk, Motion m, Solid... solids) {
        Vector3f d = sword.transform(new Vector3f(0, 0, 1));
        Quaternionf[] wrist = new Quaternionf[2];
        Vector3f[] offset = new Vector3f[2];
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;
            wrist[i] = new Quaternionf(sword).rotateX(-.42f).rotateZ(-side * .22f);
            if (solids.length > 0 && m.plant > 0) wrist[i].slerp(m.low ? new Quaternionf(sword).rotateZ(m.hold).slerp(new Quaternionf(trunk).mul(overhand(side)), m.stab) : m.slim ? reversed(d) : new Quaternionf(trunk).mul(overhand(side)), m.plant);
            offset[i] = held(d, wrist[i], i, left);
        }
        float most = UPPER + LOWER - .012f;
        float[] give = {.05f, .05f};
        float onHilt = Motion.ramp(.25f, .95f, both), glide = Math.min(m.since, .1f);
        if (solids.length > 0) m.since = 0;
        if (solids.length > 0) for (int i = 0; i < 2; i++) {      // reaching across the chest draws the shoulder blade forward
            Vector3f to = trunk.transformInverse(new Vector3f(g).add(offset[i]).sub(shoulders[i]));
            float across = Motion.ramp(.12f, .42f, i == 0 ? -to.x : to.x) * (i == 0 ? both : 1);
            shoulders[i].add(trunk.transform(new Vector3f((i == 0 ? -.015f : .015f) * across, 0, .085f * across)));
        }
        Vector3f[] elbow = {new Vector3f(), new Vector3f()}, pole = new Vector3f[2];
        Vector3f c = new Vector3f(), n = new Vector3f(), push = new Vector3f();
        for (int round = 0; round < (solids.length > 0 ? 10 : 6); round++) {
            for (int i = 0; i < 2; i++) {       // the fists turn on the handle until they lie in line with the forearms
                Vector3f w = new Vector3f(g).add(offset[i]);
                Vector3f e = elbow(shoulders[i], w, pole(i, w, shoulders[i], trunk), solids.length > 0 ? m.swivel[i] : 0, new Vector3f());
                align(wrist[i], d, e.sub(w).normalize());
                offset[i] = held(d, wrist[i], i, left);
            }
            for (int i = 0; i < 2; i++) {
                float bound = i == 0 ? onHilt : 1;
                if (bound <= 0) continue;
                Vector3f to = new Vector3f(g).add(offset[i]).sub(shoulders[i]);
                float over = (to.length() - most) * bound;
                if (over <= 0) continue;
                to.normalize();
                float part = Math.min(over, give[i]);
                give[i] -= part;
                shoulders[i].fma(part, to);
                g.fma(-(over - part), to);
            }
            if (solids.length == 0 || round == 9) continue;
            // where no turn of the elbows is enough, the hands go further out
            float most1 = 0;
            for (int i = 0; i < 2; i++) {
                float bound = i == 0 ? onHilt : 1;
                if (bound <= 0) continue;
                Vector3f w = new Vector3f(g).add(offset[i]), fist = new Vector3f(g).fma((i == 0) == left ? 0 : -SPREAD, d);
                pole[i] = pole(i, w, shoulders[i], trunk);
                elbow(shoulders[i], w, pole[i], swivel(shoulders[i], w, fist, pole[i], solids), elbow[i]);
                for (int b = 3; b < BALLS; b++) {
                    float rad = ball(b, shoulders[i], elbow[i], w, fist, c);
                    for (Solid s : solids) {
                        float deep = s.depth(c, rad, n) * bound;
                        if (deep <= most1) continue;
                        most1 = deep;
                        push.set(n);
                    }
                }
            }
            if (most1 < .002f) break;
            g.fma(most1 * .8f, push);
        }
        p.bones.put("katana", new Matrix4f().translation(g).rotate(sword));
        alias(p);
        for (int i = 0; i < 2; i++) {
            Vector3f w = new Vector3f(g).add(offset[i]), fist = new Vector3f(g).fma((i == 0) == left ? 0 : -SPREAD, d);
            p.open[i] = i == 0 && both < .5f && m.slim && !m.board && !(m.grasp > .05f && m.draw > .25f) && !(m.loosened > .35f && m.clenched);
            if (i == 0 && both < .98f) {
                Vector3f s = new Vector3f();
                Quaternionf q = m.board ? board(p, m, shoulders[0], trunk, s, solids.length == 0) : m.slim ? idle(m, shoulders[0], trunk, s) : scabbard(p, trunk, s);
                if (m.grasp > 0) {      // the free hand goes out at the height of the shoulder, closes, and draws in to the hip
                    Vector3f to = trunk.transform(new Vector3f(MathHelper.lerp(m.draw, -.02f, .10f), MathHelper.lerp(m.draw, solids.length > 0 ? .02f : .13f, -.22f), MathHelper.lerp(m.draw, .515f, .27f))).add(shoulders[0]);
                    s.lerp(to, m.grasp);        // (never with a shield)
                    q.slerp(new Quaternionf(trunk).rotateX(-1.50f + .15f * m.draw).rotateY(.5f - 1.1f * m.draw), m.grasp);
                }
                if (m.kneel > 0 && !m.board && solids.length > 0 && m.slim) {
                    rest(p, m, shoulders[0], trunk, s, q);
                    if (m.crouch.fist() && m.kneel > .5f && m.pace < .4f) p.open[0] = false;
                }
                w.lerp(s, 1 - both);
                wrist[i].slerp(q, 1 - both);
                fist.set(w);
            }
            boolean free = i == 1 || both > .98f;
            if (free) for (int k = 0; k < 3; k++) {
                align(wrist[i], d, elbow(shoulders[i], w, pole(i, w, shoulders[i], trunk), solids.length > 0 ? m.swivel[i] : 0, new Vector3f()).sub(w).normalize());
                w.set(g).add(held(d, wrist[i], i, left));
            }
            Vector3f out = pole(i, w, shoulders[i], trunk);
            if (solids.length > 0) {
                float a = swivel(shoulders[i], w, fist, out, solids);
                m.glide(i, a, glide);
                Vector3f to = new Vector3f(w).sub(shoulders[i]).normalize();
                out.sub(new Vector3f(to).mul(out.dot(to))).normalize().rotateAxis(a, to.x, to.y, to.z);
                m.elbow(i, out, trunk, to, glide);
            }
            if (free) {     // once more with the elbow where it really is
                align(wrist[i], d, elbow(shoulders[i], w, out, 0, new Vector3f()).sub(w).normalize());
                m.wrist(solids.length > 0 ? i : 2 + i, sword, wrist[i]);
                w.set(g).add(held(d, wrist[i], i, left));
            }
            reach(p, i, shoulders[i], w, out, wrist[i]);
        }
    }

    /** From the sword's place to the wrist of a hand that holds it. */
    private static Vector3f held(Vector3f d, Quaternionf hand, int i, boolean left) {
        return new Vector3f(d).mul((i == 0) == left ? 0 : -SPREAD).sub(hand.transform(new Vector3f(i == 0 ? GRIP.x : -GRIP.x, GRIP.y, GRIP.z)));
    }

    /** How far a handle may lie aslant in the fist, radians. */
    private static final float ASLANT = .66f;

    /** Rolls a fist about the handle it holds, so that its back goes on in the line of the forearm; what is left after that the wrist gives towards thumb or little finger. */
    private static void align(Quaternionf hand, Vector3f handle, Vector3f up) {
        Vector3f was = hand.transform(new Vector3f(0, 1, 0));
        float way = hand.transform(new Vector3f(0, 0, 1)).dot(handle), sure = Motion.ramp(.2f, .7f, Math.abs(way));
        if (sure <= 0) return;
        Vector3f a = new Vector3f(handle).mul(Math.signum(way)), across = new Vector3f(was).sub(new Vector3f(a).mul(was.dot(a))).normalize();
        float along = up.dot(a), slant = MathHelper.clamp((float) Math.asin(MathHelper.clamp(along, -1, 1)), -ASLANT, ASLANT);
        across.mul(.08f + .8f * (1 - Motion.ramp(.15f, .65f, MathHelper.sqrt(Math.max(1 - along * along, 0)))));      // a blade in the line of the arm leaves the roll open: keep what it was
        across.add(up).sub(new Vector3f(a).mul(along)).normalize();
        Vector3f y = new Vector3f(across).mul(MathHelper.cos(slant)).fma(MathHelper.sin(slant), a), z = new Vector3f(a).mul(MathHelper.cos(slant)).fma(-MathHelper.sin(slant), across);
        hand.slerp(new Quaternionf().setFromNormalized(new Matrix3f(y.cross(z, new Vector3f()), y, z)), sure);
    }

    /** A fist round an upright handle, thumb on top, as on a sword that stands on its point. */
    private static Quaternionf overhand(int side) {
        Vector3f z = new Vector3f(0, 1, 0), y = new Vector3f(side * .62f, .20f, -.76f);
        z.sub(new Vector3f(y.normalize()).mul(z.dot(y))).normalize();
        return new Quaternionf().setFromNormalized(new Matrix3f(y.cross(z, new Vector3f()), y, z));
    }

    /** A hanging fist whose blade leaves it on the side of the little finger. */
    private static Quaternionf reversed(Vector3f blade) {
        Vector3f z = new Vector3f(blade).negate(), y = new Vector3f(0, 1, 0);
        y.sub(new Vector3f(z).mul(y.dot(z))).normalize();
        return new Quaternionf().setFromNormalized(new Matrix3f(y.cross(z, new Vector3f()), y, z));
    }

    /** A hanging fist whose blade leaves it on the side of the thumb. */
    static Quaternionf lowered(Vector3f blade) {
        Vector3f z = new Vector3f(blade), y = new Vector3f(-.25f, 1, -.25f);
        y.sub(new Vector3f(z).mul(y.dot(z))).normalize();
        return new Quaternionf().setFromNormalized(new Matrix3f(y.cross(z, new Vector3f()), y, z));
    }

    /** How far an arm is ahead in its swing (-1 to 1), and wrist and turn of a free left arm. */
    private static float swing(Motion m, int side) {
        float mean = GaitData.BODY[0][Gait.WRIST + 2][0], run = Motion.ramp(1.6f, 5f, m.pace), z = Gait.body(Gait.WRIST + 2, m.phase + (side > 0 ? 0 : .5f), m.pace);
        return MathHelper.clamp((z - mean * (1 - run) - .105f * run) / MathHelper.lerp(run, .22f, .115f), -1.1f, 1.1f) * Motion.ramp(.05f, 1.1f, m.pace) * (1 - m.air);
    }

    private static Quaternionf idle(Motion m, Vector3f shoulder, Quaternionf trunk, Vector3f wrist) {
        float run = Motion.ramp(1.8f, 5f, m.pace), ahead = swing(m, 1);
        float up = 1 - m.plant;        // with the sword up it is carried bent and away from the body, for balance
        wrist.set(.105f - .04f * run + .075f * up, -.505f + .16f * run + .03f * ahead * ahead + .13f * up * (1 - run), .055f + .13f * run + ahead * (.13f + .10f * run) + .09f * up * (1 - run));
        Quaternionf hand = new Quaternionf(trunk).rotateX(-.22f - run * .75f - ahead * .30f - .55f * up * (1 - run)).rotateZ(.10f + .22f * up);
        if (m.loosened > 0) {       // in a stroke: out for balance, or wherever his school keeps it; the hand goes on in the line of the arm
            Vector3f l = m.loose;
            float level = (float) Math.atan2(l.z, -Math.min(l.y, -.05f)), out = (float) Math.atan2(l.x, .45f);
            wrist.lerp(l, m.loosened);
            if (m.placed) hand.slerp(new Quaternionf(trunk).rotateX(-level * .9f - .15f).rotateZ(.10f + out * .9f), m.loosened);
            else {
                Vector3f w = trunk.transform(new Vector3f(wrist)).add(shoulder);
                hand.slerp(onwards(shoulder, w, trunk, m), m.loosened);
            }
        }
        trunk.transform(wrist).add(shoulder);
        return hand;
    }

    /** A left hand that goes on in the line of its forearm, thumb up when that is level. */
    private static Quaternionf onwards(Vector3f shoulder, Vector3f wrist, Quaternionf trunk, Motion m) {
        Vector3f up = elbow(shoulder, wrist, pole(0, wrist, shoulder, trunk), m.swivel[0], new Vector3f()).sub(wrist).normalize();
        return new Quaternionf().rotationTo(trunk.transform(new Vector3f(0, 1, 0)), up).mul(trunk);
    }

    /** Moves a free left hand to where it rests in a crouch: on the knee, on the ground, behind the back. */
    private static void rest(Pose p, Motion m, Vector3f shoulder, Quaternionf trunk, Vector3f wrist, Quaternionf hand) {
        Crouch c = m.crouch;
        float k = m.kneel * (c.rest() == Crouch.SHOULDER ? 1 : 1 - Motion.ramp(.05f, 1.1f, m.pace));
        Vector3f to = c.rest() == Crouch.KNEE ? new Vector3f(p.knee[0]).add(c.at()) : c.rest() == Crouch.GROUND ? new Vector3f(c.at()) : trunk.transform(new Vector3f(c.at())).add(shoulder);
        wrist.lerp(to, k);
        if (hand != null) hand.slerp(onwards(shoulder, wrist, trunk, m), k);
    }

    /** Where an elbow wants to be: below a low guard, opened outwards under a raised one. */
    private static Vector3f pole(int i, Vector3f wrist, Vector3f shoulder, Quaternionf trunk) {
        float side = i == 0 ? 1 : -1, high = Motion.ramp(-.08f, .30f, wrist.y - shoulder.y);
        return trunk.transform(new Vector3f(side * MathHelper.lerp(high, .55f, 1), MathHelper.lerp(high, -1, -.35f), MathHelper.lerp(high, -.30f, .45f)));
    }

    /** Wrist position and turn of a left hand on the scabbard. */
    private static Quaternionf scabbard(Pose p, Quaternionf trunk, Vector3f wrist) {
        Vector3f z = new Vector3f(SCABBARD_WAY), x = new Vector3f(0, 1, 0).cross(z).normalize();
        Quaternionf q = new Quaternionf(trunk).mul(new Quaternionf().setFromNormalized(new Matrix3f(x, new Vector3f(z).cross(x), z))).rotateX(-.25f).rotateZ(-.45f);
        p.torso.transformPosition(wrist.set(SCABBARD)).sub(q.transform(new Vector3f(GRIP)));
        return q;
    }

    private static void onScabbard(Pose p, float weight, Quaternionf trunk, Matrix4f free, Vector3f shoulder) {
        Vector3f there = new Vector3f(), here = free.transformPosition(new Vector3f(SX, .872f, SZ));
        Quaternionf q = scabbard(p, trunk, there);
        here.lerp(there, weight);
        reach(p, 0, shoulder, here, trunk.transform(new Vector3f(1, -.25f, -.75f)), free.getNormalizedRotation(new Quaternionf()).slerp(q, weight));
    }

    /** Two-bone arm from shoulder to wrist. A null hand keeps the fist in line with the forearm. */
    static void reach(Pose p, int i, Vector3f shoulder, Vector3f wrist, Vector3f pole, Quaternionf hand) {
        int side = i == 0 ? 1 : -1;
        Vector3f to = new Vector3f(wrist).sub(shoulder);
        float dist = MathHelper.clamp(to.length(), .12f, UPPER + LOWER - .004f);
        to.normalize();
        float a = (UPPER * UPPER - LOWER * LOWER + dist * dist) / (2 * dist), h = (float) Math.sqrt(Math.max(UPPER * UPPER - a * a, 0));
        Vector3f out = new Vector3f(pole).sub(new Vector3f(to).mul(pole.dot(to))).normalize();
        Vector3f elbow = new Vector3f(to).mul(a).add(new Vector3f(out).mul(h)).add(shoulder), end = new Vector3f(to).mul(dist).add(shoulder);
        Vector3f n = new Vector3f(elbow).sub(shoulder).cross(new Vector3f(end).sub(elbow));
        if (n.lengthSquared() < 1e-8f) n.set(-1, 0, 0);
        n.normalize();
        Matrix4f upper = around(shoulder, bone(shoulder, elbow, n), side * SX, SY, SZ), fore = around(elbow, bone(elbow, end, n), side * SX, 1.125f, SZ);
        Matrix4f fist = hand == null ? fore : around(end, hand, side * SX, .872f, SZ);
        arm(p, i, upper, fore, fist);
    }

    private static Quaternionf bone(Vector3f from, Vector3f to, Vector3f n) {
        Vector3f y = new Vector3f(from).sub(to).normalize(), x = new Vector3f(n).negate(), z = x.cross(y, new Vector3f()).normalize();
        return new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
    }

    private static final float[] SAMURAI = new float[7], KNIGHT = {0, 50, 128, 180, -128, -50};

    static {
        for (int k = 0; k < 7; k++) SAMURAI[k] = k * MathHelper.TAU / 7;
        for (int k = 0; k < KNIGHT.length; k++) KNIGHT[k] *= MathHelper.RADIANS_PER_DEGREE;
    }

    /** The cyborg wears no skirt. */
    private static final float[] NONE = {};

    /** Which way each hanging panel of a skirt faces: 0 is ahead, positive to the wearer's left. */
    static float[] panelAngles(String suit) { return suit.equals("samurai") ? SAMURAI : suit.equals("cyborg") || suit.equals("golem") ? NONE : KNIGHT; }

    /** How far each hanging panel is pushed out by the thighs, in radians. */
    static void panelTargets(Pose p, float[] around, float[] out) {
        for (int k = 0; k < around.length; k++) {
            float a = hinge(p, around, k), nx = MathHelper.sin(a), nz = MathHelper.cos(a), push = 0;
            for (int i = 0; i < 2; i++) {
                float side = i == 0 ? nx : -nx, weight = MathHelper.clamp(.62f + side * 1.1f, 0, 1);
                Vector3f t = p.thigh[i];
                push = Math.max(push, (float) Math.atan2(t.x * nx + t.z * nz, -t.y) * weight * .96f - .03f);
            }
            out[k] = push;
        }
    }

    /** A thigh plate over a thigh that is lifted far lies along it, instead of standing out to the side: the way it swings. */
    private static float hinge(Pose p, float[] around, int k) {
        float a = around[k];
        if (around.length != 6 || Math.abs(a) < .1f || Math.abs(a) > 1.2f) return a;
        Vector3f t = p.thigh[a > 0 ? 0 : 1];
        float flat = MathHelper.sqrt(t.x * t.x + t.z * t.z), way = MathHelper.clamp((float) Math.atan2(t.x, t.z), -1.3f, 1.3f);
        return MathHelper.lerp(Motion.ramp(.45f, 1.15f, (float) Math.atan2(flat, -t.y)) * Motion.ramp(0, .4f, t.z), a, way);
    }

    static void panels(Pose p, float[] around, float[] angles, Map<String, Vector3f> pivots) {
        // the skirt hangs from the cuirass, but plumb
        Quaternionf q = p.torso.getNormalizedRotation(new Quaternionf()), half = new Quaternionf().slerp(q, .35f);
        for (int k = 0; k < around.length; k++) {
            float a = hinge(p, around, k);
            Vector3f c = pivots.get("kz" + k), axis = new Vector3f(0, -1, 0).cross(MathHelper.sin(a), 0, MathHelper.cos(a));
            p.bones.put("kz" + k, around(p.torso.transformPosition(new Vector3f(c)), new Quaternionf(half).rotateAxis(angles[k], axis), c.x, c.y, c.z));
        }
        p.bones.put("tabard", p.bones.get("kz0"));
    }
}
