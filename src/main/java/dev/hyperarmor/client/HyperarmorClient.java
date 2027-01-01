package dev.hyperarmor.client;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

public class HyperarmorClient implements ClientModInitializer {
    public static final boolean RADIANCE = FabricLoader.getInstance().isModLoaded("radiance");

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void onInitializeClient() {
        if (RADIANCE) WorldRenderEvents.AFTER_ENTITIES.register(ArmorFrame::submit);
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer.getModel() instanceof BipedEntityModel) helper.register(new SimpleArmor((FeatureRendererContext) renderer));
        });
        Clock.register();
        ShaderPack.register();
        Swordplay.register();
        String autotest = System.getProperty("hyperarmor.autotest");
        if (autotest != null) AutoTest.start(autotest);
    }

    /** Is the ray tracer gathering the world right now? (ArmorFrame touches Radiance's classes, so it must not load without it.) */
    static boolean collecting() { return RADIANCE && ArmorFrame.collecting; }

    /** Is a screen drawing its little figure of somebody right now? */
    public static boolean portrait;

    /** How much larger than it was modelled a suit is worn, by the piece on the chest or else below: all of them stand taller than the wearer without it (1.88 blocks), the golem over everybody. */
    static float size(String suit) {
        return suit == null ? 1 : switch (suit) {
            case "samurai" -> 1.21f;
            case "knight", "gold", "quartz" -> 1.13f;
            case "golem" -> 1.34f;
            default -> 1.18f;
        };
    }

    /** The same for somebody as he is seen now. The little figure in the inventory has to fit its frame, and his own eyes must stay above his own chest. */
    static float size(LivingEntity e) {
        net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
        if (portrait || e == client.getCameraEntity() && client.options.getPerspective().isFirstPerson()) return 1;
        for (net.minecraft.entity.EquipmentSlot s : new net.minecraft.entity.EquipmentSlot[] {net.minecraft.entity.EquipmentSlot.CHEST, net.minecraft.entity.EquipmentSlot.LEGS, net.minecraft.entity.EquipmentSlot.FEET})
            if (dev.hyperarmor.Hyperarmor.suit(e.getEquippedStack(s)) instanceof String suit) return size(suit);
        return 1;
    }

    /** From the size a suit was modelled in to the size it is worn in: from the ground up, or about the hips of a rider. */
    static Matrix4f grown(BipedEntityRenderState state) {
        float s = motion(state).size;
        return new Matrix4f().translation(0, state.hasVehicle ? (1 - s) * .70f : 0, 0).scale(s);
    }

    /** Keeps track of how a wearer moves. */
    public static void follow(LivingEntity entity, BipedEntityRenderState state) {
        Outfit outfit = Outfit.of(state);
        Motion m = outfit.any() ? Motion.of(entity, state.bodyYaw, state.handSwingProgress, state.age - entity.age) : null;
        if (m != null) m.guards = outfit.twoHanded();
        ((HeldStacks) state).hyperarmor$move(m);
    }

    /** What a figure is shown to hold. An armour stand has no way to take a sword, so a whole suit other than the samurai's brings its own along, for show only. */
    public static net.minecraft.item.ItemStack held(net.minecraft.entity.LivingEntity e, Arm arm) {
        net.minecraft.item.ItemStack stack = e.getStackInArm(arm);
        if (!(e instanceof net.minecraft.entity.decoration.ArmorStandEntity) || !e.getStackInArm(Arm.RIGHT).isEmpty() || !e.getStackInArm(Arm.LEFT).isEmpty()) return stack;
        String suit = dev.hyperarmor.Hyperarmor.suit(e.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST));
        if (suit == null || suit.equals("samurai") || suit.equals("golem")) return stack;
        for (net.minecraft.item.ItemStack worn : e.getArmorItems()) if (!suit.equals(dev.hyperarmor.Hyperarmor.suit(worn))) return stack;
        if (arm != Arm.RIGHT) return suit.equals("emerald") ? SHOWN_SHIELD : stack;
        return suit.equals("cyborg") ? SHOWN_CYBER : suit.equals("magma") ? SHOWN_MAGMA : suit.equals("quartz") ? SHOWN_QUARTZ : suit.equals("emerald") ? SHOWN_EMERALD : suit.equals("black") ? SHOWN_BLACK : suit.equals("gold") ? SHOWN_SLIM : SHOWN;
    }

    private static final net.minecraft.item.ItemStack SHOWN = new net.minecraft.item.ItemStack(dev.hyperarmor.Hyperarmor.GREATSWORD), SHOWN_SLIM = new net.minecraft.item.ItemStack(dev.hyperarmor.Hyperarmor.LONGSWORD), SHOWN_BLACK = new net.minecraft.item.ItemStack(dev.hyperarmor.Hyperarmor.DREAD_SWORD),
        SHOWN_EMERALD = new net.minecraft.item.ItemStack(dev.hyperarmor.Hyperarmor.EMERALD_SWORD), SHOWN_QUARTZ = new net.minecraft.item.ItemStack(dev.hyperarmor.Hyperarmor.QUARTZ_SWORD), SHOWN_MAGMA = new net.minecraft.item.ItemStack(dev.hyperarmor.Hyperarmor.MAGMA_SWORD), SHOWN_CYBER = new net.minecraft.item.ItemStack(dev.hyperarmor.Hyperarmor.CYBER_KATANA), SHOWN_SHIELD = new net.minecraft.item.ItemStack(dev.hyperarmor.Hyperarmor.EMERALD_SHIELD);

    static Motion motion(BipedEntityRenderState state) {
        Motion m = ((HeldStacks) state).hyperarmor$motion();
        return m == null ? Motion.STILL : m;
    }

    /** The boxes a suit can stand in for, including the sticks of an armour stand. */
    public static ModelPart[] bodyParts(BipedEntityModel<?> m) {
        List<ModelPart> parts = new ArrayList<>(List.of(m.head, m.body, m.leftArm, m.rightArm, m.leftLeg, m.rightLeg));
        for (String stick : new String[] {"right_body_stick", "left_body_stick", "shoulder_stick"}) if (m.getRootPart().hasChild(stick)) parts.add(m.getRootPart().getChild(stick));
        return parts.toArray(ModelPart[]::new);
    }

    /** Takes the boxes out of the picture wherever the suit stands in for them. */
    public static void hideBody(BipedEntityModel<?> model, BipedEntityRenderState state, boolean player) {
        if (state.baby) return;
        Outfit outfit = Outfit.of(state);
        if (outfit.helmet()) model.head.visible = false;
        if (!outfit.robe()) return;
        for (ModelPart p : bodyParts(model)) if (p != model.head) p.visible = false;
        if (outfit.helmet()) return;
        // a bare head sits on the taller neck
        Rig.Pose pose = Rig.pose(model, state, outfit, motion(state));
        float y = grown(state).transformPosition(pose.torso.transformPosition(new org.joml.Vector3f(0, 1.455f, 0))).y;
        model.head.pivotY = (1.501f - y / (player ? .9375f : 1)) * 16;
        model.head.xScale = model.head.yScale = model.head.zScale = .64f * motion(state).size;
    }

    /** Draws a held item in the rig's fist. Returns false when the game should do it itself. */
    public static boolean holdItem(BipedEntityModel<?> model, BipedEntityRenderState state, ItemRenderState item, Arm arm, MatrixStack matrices, VertexConsumerProvider consumers, int light, boolean player) {
        HeldStacks held = (HeldStacks) state;
        net.minecraft.item.ItemStack stack = arm == Arm.RIGHT ? held.hyperarmor$right() : held.hyperarmor$left();
        if (state.baby || stack == null) return false;
        if (dev.hyperarmor.Hyperarmor.isSword(stack) || arm == Arm.LEFT && dev.hyperarmor.Hyperarmor.isShield(stack)) return true;    // already part of the suit's bones
        Outfit outfit = Outfit.of(state);
        if (!outfit.robe() || item.isEmpty()) return false;
        int i = arm == Arm.LEFT ? 0 : 1;
        Matrix4f grip = Rig.grip(Rig.pose(model, state, outfit, motion(state)).hands[i], i == 0 ? 1 : -1);
        matrices.push();
        matrices.multiplyPositionMatrix(SimpleArmor.toModel(player ? .9375f : 1).mul(grown(state)).mul(grip).rotateX(MathHelper.PI).rotateX(-MathHelper.HALF_PI).rotateY(MathHelper.PI));
        item.render(matrices, consumers, light, net.minecraft.client.render.OverlayTexture.DEFAULT_UV);
        matrices.pop();
        return true;
    }
}
