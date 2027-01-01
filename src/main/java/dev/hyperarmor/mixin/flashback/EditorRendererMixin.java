package dev.hyperarmor.mixin.flashback;

import dev.hyperarmor.client.FlashbackBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "com.moulberry.flashback.editor.ui.CustomImGuiImplGl3", remap = false)
public abstract class EditorRendererMixin {
    @ModifyArg(method = "setupRenderState", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL30;glBindFramebuffer(II)V"), index = 1)
    private int hyperarmor$drawIntoPicture(int screen) {
        return FlashbackBridge.editorTarget(screen);
    }
}
