package dev.hyperarmor.mixin;

import dev.hyperarmor.client.Swordplay;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void hyperarmor$cut(CallbackInfoReturnable<Boolean> cir) {
        if (Swordplay.attack((MinecraftClient) (Object) this)) cir.setReturnValue(true);
    }

    /** The sword is not a pickaxe: holding the button must not dig. */
    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void hyperarmor$noDigging(boolean breaking, CallbackInfo ci) {
        if (Swordplay.keepsFromDigging()) ci.cancel();
    }
}
