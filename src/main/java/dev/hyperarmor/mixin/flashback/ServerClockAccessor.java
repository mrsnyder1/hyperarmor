package dev.hyperarmor.mixin.flashback;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MinecraftServer.class)
public interface ServerClockAccessor {
    @Accessor("tickStartTimeNanos") void hyperarmor$setTickStart(long nanos);
    @Accessor("tickEndTimeNanos") void hyperarmor$setTickEnd(long nanos);
}
