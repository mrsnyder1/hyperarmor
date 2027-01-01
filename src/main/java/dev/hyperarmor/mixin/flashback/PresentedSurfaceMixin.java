package dev.hyperarmor.mixin.flashback;

import dev.hyperarmor.client.FlashbackBridge;
import net.minecraft.client.gl.Framebuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The moment Radiance copies the finished OpenGL picture into the one Vulkan shows. */
@Mixin(targets = "com.radiance.client.opengl_ui.OpenGLUiBridge$SurfaceResources", remap = false)
public abstract class PresentedSurfaceMixin {
    @Shadow @Final private int width;
    @Shadow @Final private int height;
    @Shadow @Final private int framebuffer;

    @Inject(method = "copyFramebufferToExternal", at = @At("HEAD"), cancellable = true)
    private void hyperarmor$drawReplayEditor(Framebuffer game, CallbackInfo ci) {
        if (FlashbackBridge.present(game, width, height, framebuffer)) ci.cancel();
    }
}
