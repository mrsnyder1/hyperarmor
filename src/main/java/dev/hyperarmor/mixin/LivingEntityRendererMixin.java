package dev.hyperarmor.mixin;

import dev.hyperarmor.client.HeldStacks;
import dev.hyperarmor.client.HyperarmorClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Shadow protected EntityModel<?> model;
    @Unique private boolean[] hyperarmor$shown;

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void hyperarmor$rememberItems(LivingEntity entity, LivingEntityRenderState state, float delta, CallbackInfo ci) {
        ((HeldStacks) state).hyperarmor$set(HyperarmorClient.held(entity, Arm.RIGHT), HyperarmorClient.held(entity, Arm.LEFT));
        if (state instanceof BipedEntityRenderState biped) HyperarmorClient.follow(entity, biped);
    }

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/model/EntityModel;setAngles(Lnet/minecraft/client/render/entity/state/EntityRenderState;)V", shift = At.Shift.AFTER))
    private void hyperarmor$hide(LivingEntityRenderState state, MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
        hyperarmor$shown = null;
        if (!(model instanceof BipedEntityModel<?> biped) || !(state instanceof BipedEntityRenderState s)) return;
        ModelPart[] parts = HyperarmorClient.bodyParts(biped);
        hyperarmor$shown = new boolean[parts.length];
        for (int i = 0; i < parts.length; i++) hyperarmor$shown[i] = parts[i].visible;
        HyperarmorClient.hideBody(biped, s, (Object) this instanceof PlayerEntityRenderer);
    }

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V", at = @At("RETURN"))
    private void hyperarmor$show(LivingEntityRenderState state, MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
        if (hyperarmor$shown == null) return;
        ModelPart[] parts = HyperarmorClient.bodyParts((BipedEntityModel<?>) model);
        for (int i = 0; i < parts.length; i++) parts[i].visible = hyperarmor$shown[i];
    }
}
