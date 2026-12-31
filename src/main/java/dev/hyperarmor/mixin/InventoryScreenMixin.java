package dev.hyperarmor.mixin;

import dev.hyperarmor.client.HyperarmorClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every screen draws its little figure through here. */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
    private static final String DRAW = "drawEntity(Lnet/minecraft/client/gui/DrawContext;FFFLorg/joml/Vector3f;Lorg/joml/Quaternionf;Lorg/joml/Quaternionf;Lnet/minecraft/entity/LivingEntity;)V";

    @Inject(method = DRAW, at = @At("HEAD"))
    private static void hyperarmor$begin(DrawContext context, float x, float y, float size, Vector3f at, Quaternionf turn, Quaternionf camera, LivingEntity entity, CallbackInfo ci) { HyperarmorClient.portrait = true; }

    @Inject(method = DRAW, at = @At("RETURN"))
    private static void hyperarmor$end(DrawContext context, float x, float y, float size, Vector3f at, Quaternionf turn, Quaternionf camera, LivingEntity entity, CallbackInfo ci) { HyperarmorClient.portrait = false; }
}
