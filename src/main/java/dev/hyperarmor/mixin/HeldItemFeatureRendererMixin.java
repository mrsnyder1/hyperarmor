package dev.hyperarmor.mixin;

import dev.hyperarmor.client.HyperarmorClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemFeatureRenderer.class)
public abstract class HeldItemFeatureRendererMixin {
    @Inject(method = "renderItem", at = @At("HEAD"), cancellable = true)
    private void hyperarmor$inTheGauntlet(ArmedEntityRenderState state, ItemRenderState item, Arm arm, MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
        if (((FeatureRenderer<?, ?>) (Object) this).getContextModel() instanceof BipedEntityModel<?> model && state instanceof BipedEntityRenderState s
            && HyperarmorClient.holdItem(model, s, item, arm, matrices, consumers, light, model instanceof PlayerEntityModel)) ci.cancel();
    }
}
