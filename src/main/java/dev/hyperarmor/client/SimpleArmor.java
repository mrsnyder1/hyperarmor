package dev.hyperarmor.client;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A light version drawn the ordinary way: in the inventory screen, and in the world when Radiance is not there. */
public final class SimpleArmor<S extends BipedEntityRenderState, M extends BipedEntityModel<S>> extends FeatureRenderer<S, M> {
    private static final RenderLayer LAYER = RenderLayer.getEntityCutoutNoCull(Identifier.ofVanilla("textures/misc/white.png"));
    private final float scale;

    SimpleArmor(FeatureRendererContext<S, M> context) {
        super(context);
        scale = context instanceof PlayerEntityRenderer ? .9375f : 1;
    }

    /** Undoes what LivingEntityRenderer did to the matrices, so that ours apply. */
    public static Matrix4f toModel(float scale) { return new Matrix4f().translate(0, 1.501f, 0).scale(1 / scale).scale(-1, -1, 1).rotateY(MathHelper.PI); }

    /** Black lacquer lives off its reflections; without them it needs lighter paint to show its shape. */
    private static int lift(int c) { return (int) (255 * Math.pow(c / 255.0, .62)); }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, S state, float limbAngle, float limbDistance) {
        if (HyperarmorClient.collecting() || state.invisible || state.baby) return;
        Outfit outfit = Outfit.of(state);
        if (!outfit.any()) return;
        Rig.Pose pose = Rig.pose(getContextModel(), state, outfit, HyperarmorClient.motion(state));
        if (outfit.legs() != null) {
            float[] around = Rig.panelAngles(outfit.legs()), angles = new float[around.length];
            Rig.panelTargets(pose, around, angles);
            for (int i = 0; i < angles.length; i++) angles[i] = Math.max(angles[i], 0);
            Rig.panels(pose, around, angles, ArmorModel.simple(outfit.legs()).pivots);
        }
        matrices.push();
        matrices.multiplyPositionMatrix(toModel(scale).mul(HyperarmorClient.grown(state)));
        VertexConsumer out = consumers.getBuffer(LAYER);
        Matrix4f base = matrices.peek().getPositionMatrix();
        Vector3f v = new Vector3f(), n = new Vector3f();
        for (String name : outfit.bones()) {
            Matrix4f m = pose.get(Outfit.bone(name));
            ArmorModel.Bone bone = ArmorModel.mesh(name);
            if (m == null || bone == null) continue;
            Matrix4f full = new Matrix4f(base).mul(m);
            for (ArmorModel.Group g : bone.groups()) {
                int color = g.color(), argb = color & 0xff000000 | lift(color & 0xff) << 16 | lift(color >> 8 & 0xff) << 8 | lift(color >> 16 & 0xff);
                for (int i = 0; i < g.quads() * 4; i++) {
                    int k = g.index(i);
                    float mirror = bone.mirrored() ? -1 : 1;
                    full.transformPosition(v.set(g.x(k) * mirror, g.y(k), g.z(k)));
                    n.set(ArmorModel.normal(g.normal(i)));
                    n.x *= mirror;
                    full.transformDirection(n).normalize();
                    out.vertex(v.x, v.y, v.z, argb, 0, 0, OverlayTexture.DEFAULT_UV, light, n.x, n.y, n.z);
                }
            }
        }
        matrices.pop();
    }
}
