package dev.hyperarmor.mixin.flashback;

import dev.hyperarmor.client.FlashbackBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.moulberry.flashback.editor.ui.ReplayUI", remap = false)
public abstract class ReplayUIMixin {
    @Inject(method = "drawOverlay", at = @At("HEAD"), cancellable = true)
    private static void hyperarmor$onlyOnce(CallbackInfo ci) {
        if (FlashbackBridge.skipOwnDraw()) ci.cancel();
    }
}
