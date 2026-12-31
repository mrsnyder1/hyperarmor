package dev.hyperarmor.mixin;

import dev.hyperarmor.client.FirstPerson;
import dev.hyperarmor.client.HyperarmorClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
    private void hyperarmor$ownArms(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swing, ItemStack item, float equip,
                                    MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
        if (HyperarmorClient.RADIANCE && FirstPerson.replaces(player, hand, item)) ci.cancel();
    }
}
