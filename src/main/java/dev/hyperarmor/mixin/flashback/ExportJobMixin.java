package dev.hyperarmor.mixin.flashback;

import dev.hyperarmor.client.FlashbackBridge;
import net.minecraft.client.gl.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.moulberry.flashback.exporting.ExportJob", remap = false)
public abstract class ExportJobMixin {
    @Shadow private long lastRenderMillis;

    /** Flashback writes the progress text at most every 16 ms, but here every exported frame is shown, so it would flicker. */
    @Inject(method = "finishFrame", at = @At("HEAD"))
    private void hyperarmor$alwaysShowProgress(Framebuffer frame, int current, int total, CallbackInfoReturnable<Boolean> cir) {
        lastRenderMillis = 0;
    }

    @Inject(method = "run", at = @At("RETURN"))
    private void hyperarmor$resume(CallbackInfo ci) {
        FlashbackBridge.resumeAfterExport();
    }

    /** Warm-up frames, which are only shown. */
    @Redirect(method = "doExport", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gl/Framebuffer;endWrite()V", ordinal = 0, remap = true))
    private void hyperarmor$finishWarmUpFrame(Framebuffer frame) {
        FlashbackBridge.finishExportedFrame(frame);
    }

    /** Exported frames: by now the picture is saved and the progress text is on top of it. */
    @Inject(method = "finishFrame", at = @At("RETURN"))
    private void hyperarmor$finishFrame(Framebuffer frame, int current, int total, CallbackInfoReturnable<Boolean> cir) {
        FlashbackBridge.finishExportedFrame(frame);
    }
}
