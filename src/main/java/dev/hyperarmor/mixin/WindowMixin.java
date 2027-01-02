package dev.hyperarmor.mixin;

import dev.hyperarmor.client.LateResize;
import net.minecraft.client.util.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public abstract class WindowMixin {
    @Shadow
    private void onFramebufferSizeChanged(long window, int width, int height) {}

    /** See {@link LateResize}. */
    @Inject(method = "onFramebufferSizeChanged", at = @At("HEAD"), cancellable = true)
    private void hyperarmor$later(long window, int width, int height, CallbackInfo ci) {
        if (LateResize.defer(() -> onFramebufferSizeChanged(window, width, height))) ci.cancel();
    }
}
