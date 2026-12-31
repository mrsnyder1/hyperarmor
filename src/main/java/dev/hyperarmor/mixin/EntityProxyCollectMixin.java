package dev.hyperarmor.mixin;

import com.radiance.client.proxy.world.EntityProxy;
import dev.hyperarmor.client.ArmorFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityProxy.class, remap = false)
public abstract class EntityProxyCollectMixin {
    @Inject(method = "queueEntitiesBuild", at = @At("HEAD"))
    private static void hyperarmor$begin(CallbackInfo ci) { ArmorFrame.collecting = true; }

    @Inject(method = "queueEntitiesBuild", at = @At("RETURN"))
    private static void hyperarmor$end(CallbackInfo ci) { ArmorFrame.collecting = false; }
}
