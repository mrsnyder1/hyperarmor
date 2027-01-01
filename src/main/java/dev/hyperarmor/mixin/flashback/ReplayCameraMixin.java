package dev.hyperarmor.mixin.flashback;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.radiance.client.proxy.world.EntityProxy;
import java.util.List;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityProxy.class, remap = false)
public abstract class ReplayCameraMixin {
    /** The viewer's own floating body must not cast shadows or show up in polished steel. */
    @Inject(method = "queueEntitiesBuild", at = @At("HEAD"))
    private static void hyperarmor$hideViewer(Camera camera, List<Entity> entities, EntityRenderDispatcher dispatcher, RenderTickCounter counter, boolean outlines, CallbackInfo ci) {
        if (camera.getFocusedEntity() instanceof ClientPlayerEntity viewer && viewer.isSpectator() && !camera.isThirdPerson()) entities.remove(viewer);
    }

    /** Rays also hit the inside of a model, so a camera in somebody's head sees only black, and a replay starts exactly there: he is seen in reflections, not directly. */
    @ModifyExpressionValue(method = "queueEntitiesBuild", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;equals(Ljava/lang/Object;)Z", remap = true))
    private static boolean hyperarmor$seeThroughHeads(boolean own, @Local(argsOnly = true) Camera camera, @Local Entity entity) {
        return own || entity instanceof LivingEntity && camera.getFocusedEntity() instanceof ClientPlayerEntity viewer && viewer.isSpectator() && entity.getBoundingBox().expand(.15).contains(camera.getPos());
    }
}
