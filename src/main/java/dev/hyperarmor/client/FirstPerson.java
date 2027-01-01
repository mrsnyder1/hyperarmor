package dev.hyperarmor.client;

import dev.hyperarmor.Hyperarmor;
import java.util.function.BiConsumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Your own armoured arms and the katana, in camera space. */
public final class FirstPerson {
    private static final String[] ARM = {"armc", "arm", "forec", "elbow", "fore", "handc", "hand", "openc", "open"};
    private static final java.util.Set<String> SPLIT = java.util.Set.of("fore");
    private static float drawn;
    private static String held;

    private static float trailYaw, trailPitch;

    private FirstPerson() {}

    /** Whose arms are seen: the player's, or in a replay those of the one it is watched through. */
    static AbstractClientPlayerEntity eyes(MinecraftClient client) { return Clock.replay() && client.getCameraEntity() instanceof AbstractClientPlayerEntity p ? p : client.player; }

    /** Whether this mod draws the hand instead of the game. */
    public static boolean replaces(net.minecraft.entity.player.PlayerEntity player, Hand hand, ItemStack item) {
        if (Hyperarmor.isSword(item) || Hyperarmor.isShield(item) && (hand == Hand.OFF_HAND) == (player.getMainArm() == net.minecraft.util.Arm.RIGHT)) return true;
        return hand == Hand.MAIN_HAND && item.isEmpty() && Hyperarmor.suit(player.getEquippedStack(EquipmentSlot.CHEST)) != null;
    }

    static void collect(MinecraftClient client, float delta, float dt, BiConsumer<String, Matrix4f> out) {
        AbstractClientPlayerEntity player = eyes(client);
        if (player == null || client.getCameraEntity() != player || !client.options.getPerspective().isFirstPerson() || client.options.hudHidden && !AutoTest.running() || player.isSleeping()
            || player.isSpectator()) return;
        ItemStack main = player.getMainHandStack(), off = player.getOffHandStack();
        String suit = Hyperarmor.suit(player.getEquippedStack(EquipmentSlot.CHEST)), sword = Outfit.sword(main);
        boolean chest = suit != null, katana = sword != null;
        if (!java.util.Objects.equals(sword, held)) drawn = 0;
        held = sword;
        drawn = Math.min(1, drawn + dt * 3.2f);
        boolean board = Hyperarmor.isShield(player.getStackInArm(net.minecraft.util.Arm.LEFT)), right = katana || chest && main.isEmpty();
        if (!right && !board) return;
        float t = player.getHandSwingProgress(delta), yaw, pitch;
        if (player instanceof ClientPlayerEntity own) {
            yaw = own.getYaw(delta) - MathHelper.lerp(delta, own.lastRenderYaw, own.renderYaw);
            pitch = own.getPitch(delta) - MathHelper.lerp(delta, own.lastRenderPitch, own.renderPitch);
        } else {       // the hands of somebody else come after his look by the same measure
            float ease = 1 - (float) Math.exp(-dt * 13.9f);
            yaw = MathHelper.wrapDegrees(player.getYaw(delta) - trailYaw);
            pitch = player.getPitch(delta) - trailPitch;
            if (Math.abs(yaw) > 60 || Math.abs(pitch) > 60) ease = 1;
            trailYaw += yaw * ease;
            trailPitch += pitch * ease;
            yaw *= 1 - ease;
            pitch *= 1 - ease;
        }
        Motion m = Motion.of(player, MathHelper.lerpAngleDegrees(delta, player.prevBodyYaw, player.bodyYaw), t, delta);
        float down = (1 - drawn) * (1 - drawn), breath = MathHelper.sin((player.age + delta) * .067f);
        Matrix4f view = new Matrix4f().rotateX(-pitch * .06f * MathHelper.RADIANS_PER_DEGREE).rotateY(-yaw * .06f * MathHelper.RADIANS_PER_DEGREE).rotateY(MathHelper.PI).rotateY(m.spin);
        Rig.Pose p = new Rig.Pose();
        arms(p, m, katana, chest, down, breath, t);
        if (p.get("boulder") != null) out.accept(Boulders.BOULDER, new Matrix4f(view).mul(p.get("boulder")));
        for (String b : bones(sword, suit, board, right)) if (p.get(Outfit.bone(b)) != null) out.accept(b, new Matrix4f(view).mul(p.get(Outfit.bone(b))));
    }

    /** Leans the wearer's own view with his strokes and shakes it a little when something hits; nothing for those who have switched the view's bobbing off. */
    public static void lean(net.minecraft.entity.Entity e, Quaternionf view) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (e != eyes(client) || !HyperarmorClient.RADIANCE || !client.options.getBobView().getValue() || !(e instanceof AbstractClientPlayerEntity p) || !Hyperarmor.isSword(p.getMainHandStack()) && !((e == client.player ? Swordplay.fighting() : Swordplay.view(e).active) && p.getMainHandStack().isEmpty())) return;
        Motion m = Motion.known(p);
        if (m != null) view.rotateZ(m.viewRoll * MathHelper.RADIANS_PER_DEGREE).rotateX(-m.viewNod * MathHelper.RADIANS_PER_DEGREE);
    }

    static java.util.List<String> bones(String sword, String suit, boolean board, boolean right) {
        java.util.List<String> all = new java.util.ArrayList<>();
        if (sword != null) all.add(sword);
        if (board) all.add(Outfit.SHIELD);
        for (String b : ARM) {
            if (suit == null && !b.endsWith("c")) continue;
            String mesh = (suit == null ? "samurai" : suit) + "/" + b;
            boolean golem = "golem".equals(suit);
            if (sword != null || board || golem && right) all.add(mesh);
            if (right) all.add(mesh + "_r");
            if (golem && right && SPLIT.contains(b)) { all.add(mesh + "x"); all.add(mesh + "y"); }
        }
        return all;
    }

    /** Where a boulder lies between two hands that reach for it from there. */
    static Matrix4f rock(Rig.Pose p, Vector3f from, float ahead) {
        Vector3f middle = Rig.grip(p.hands[0], 1).getTranslation(new Vector3f()).add(Rig.grip(p.hands[1], -1).getTranslation(new Vector3f())).mul(.5f), way = new Vector3f(middle).sub(from);
        return new Matrix4f().translation(middle.fma(ahead / Math.max(way.length(), .1f), way));
    }

    /** Arms and sword as the wearer sees them, relative to the eye: x left, y up, z ahead. */
    static void arms(Rig.Pose p, Motion m, boolean katana, boolean chest, float down, float breath, float punching) {
        float go = Motion.ramp(.05f, 1.1f, m.pace) * (1 - m.air), run = Motion.ramp(1.8f, 5f, m.pace), cycle = m.phase * MathHelper.TAU, middle = 2 * (cycle - m.duty() * MathHelper.PI);
        // the hands ride on the hips: side to side with each step, down as each foot takes the weight
        Vector3f sway = new Vector3f(MathHelper.cos(cycle - m.duty() * MathHelper.PI) * go * .010f, -MathHelper.cos(middle) * go * (.004f + .007f * run) + breath * .0025f - down * .5f - m.air * MathHelper.clamp(m.rise, -6, 6) * .004f, 0);
        p.torso.translation(0, -1.62f, -.10f);
        Vector3f[] shoulders = {new Vector3f(Rig.SX, -.30f, .04f), new Vector3f(-Rig.SX, -.30f, .04f)};
        if (katana) {
            Vector3f g = new Vector3f(m.seen[0], m.seen[1], m.seen[2] - .045f * m.jolt).add(sway);
            Quaternionf sword = new Quaternionf().rotationZ(MathHelper.cos(cycle) * go * .018f).rotateX(-.10f * m.jolt + down * .8f + MathHelper.cos(middle) * go * .010f).mul(m.seenSword);
            Rig.hold(p, g, sword, shoulders, false, m.board ? 0 : m.pose[16], new Quaternionf(), m);
        } else if (m.giant) {
            // two fists of rock, low in the picture until they strike
            for (int i = m.board || !m.both ? 1 : 0; i < 2; i++) {
                float side = i == 0 ? 1 : -1, out = m.thrown[i], back = m.drawn[i], other = m.thrown[1 - i];
                Vector3f s = new Vector3f(shoulders[i]).add(side * .05f, -.07f, -.16f).add(-side * .06f * out, .06f * out, .20f * out - .06f * back - .06f * other);
                Vector3f w = new Vector3f(side * .30f, -.265f, .33f).lerp(new Vector3f(side * .34f, -.25f, .18f), back).lerp(new Vector3f(side * .075f, -.135f, .56f), out).add(0, -.05f * other, -.04f * other).add(sway).add(sway);
                if (m.fistsOn > 0) {
                    int at = i == 0 ? 14 : 11;
                    w.lerp(new Vector3f(m.fists[at], m.fists[at + 1], m.fists[at + 2] - .04f * m.jolt).add(sway).add(sway), m.fistsOn);
                    out = Math.max(out, m.fistsOn * Motion.ramp(.40f, .56f, m.fists[at + 2]));
                    s.y += Math.max(w.y + .05f, 0) * .5f;
                }
                Vector3f gap = new Vector3f(w).sub(s);
                if (gap.length() > .50f) s.set(w).sub(gap.normalize(.50f));       // the shoulder goes with it
                p.open[i] = false;
                // knuckles ahead, the back of the hand turning up as it goes out
                Vector3f d = new Vector3f(-side * .12f, .30f - .22f * out, 1).normalize(), x = new Vector3f(side * (.55f - .40f * out), 1, 0).mul(side), y = new Vector3f(d).negate();
                x.sub(new Vector3f(y).mul(x.dot(y))).normalize();
                Rig.reach(p, i, s, w, new Vector3f(side * .9f, -1, -.2f), new Quaternionf().setFromNormalized(new org.joml.Matrix3f(x, y, new Vector3f(x).cross(y))));
            }
            if (m.board) Rig.boardArm(p, m, shoulders[0].add(sway));
            if (m.holdsRock >= 0 && p.hands[0] != null && p.hands[1] != null) p.bones.put("boulder", rock(p, new Vector3f(0, -.30f, .05f), .27f).translate(0, -.30f * (1 - m.holdsRock), 0).scale(.80f));
        } else {
            float punch = MathHelper.sin(MathHelper.sqrt(punching) * MathHelper.PI);
            Vector3f w = new Vector3f(-.25f + .15f * punch, -.225f + .08f * punch, .36f + .12f * punch).add(sway);
            Rig.reach(p, 1, shoulders[1].add(0, -.02f, -.20f), w, new Vector3f(-.9f, -1, -.2f), null);
            if (m.board) Rig.boardArm(p, m, shoulders[0].add(sway));
        }
    }
}
