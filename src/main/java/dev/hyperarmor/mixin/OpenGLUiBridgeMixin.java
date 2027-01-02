package dev.hyperarmor.mixin;

import com.radiance.client.opengl_ui.OpenGLUiBridge;
import dev.hyperarmor.client.LateResize;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = OpenGLUiBridge.class, remap = false)
public abstract class OpenGLUiBridgeMixin {
    @Inject(method = "processPendingResize", at = @At("RETURN"), cancellable = true)
    private static void hyperarmor$now(CallbackInfoReturnable<Boolean> cir) {
        if (LateResize.run()) cir.setReturnValue(false);      // no picture this time: Radiance has to adapt to the new size first
    }
}
