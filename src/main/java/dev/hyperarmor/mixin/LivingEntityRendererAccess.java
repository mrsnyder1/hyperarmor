package dev.hyperarmor.mixin;

import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererAccess {
    @Invoker("setupTransforms")
    void hyperarmor$setupTransforms(LivingEntityRenderState state, MatrixStack matrices, float bodyYaw, float baseHeight);
}
