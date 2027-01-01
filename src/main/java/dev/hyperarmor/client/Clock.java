package dev.hyperarmor.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.integrated.IntegratedServer;

/**
 * The time everything of ours moves by. While playing that is simply real time. In a replay of the Flashback mod it is the replay's: it stands
 * still when the replay is paused, runs at the replay's speed, and goes frame by frame while a video is exported.
 */
final class Clock {
    private static final long TICK = 50_000_000L;
    private static boolean replay;
    /** Added to either time, so that going from one to the other is not a leap. */
    private static long shift, ticks, latest;
    private static int jumps, at;
    private static java.lang.reflect.Method where;

    private Clock() {}

    static void register() { ClientTickEvents.END_CLIENT_TICK.register(Clock::tick); }

    /** Are we looking at a recording? */
    static boolean replay() { return replay; }

    /** Changes whenever somebody has skipped to another place in the replay. */
    static int jumps() { return jumps; }

    /** Is this the server that plays a recording? What happens in it has happened already. */
    static boolean plays(net.minecraft.server.MinecraftServer server) { return dev.hyperarmor.combat.Kenjutsu.recording(server); }

    static long now() {
        if (!replay) return latest = System.nanoTime() + shift;
        // a frozen world is shown at the end of its tick, and may then start again from the beginning of it
        return latest = Math.max(latest, shift + (long) ((ticks + (double) MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(false)) * TICK));
    }

    private static void tick(MinecraftClient client) {
        IntegratedServer server = client.getServer();
        boolean now = plays(server);
        if (now != replay) {
            long was = now();
            replay = now;
            ticks = 0;
            at = 0;
            shift = now ? was : was - System.nanoTime();
            jumps++;
        }
        if (!replay) return;
        if (client.world != null && !client.isPaused() && client.world.getTickManager().shouldTick()) ticks++;
        int place = place(server);
        if (place < at || place > at + 12) {
            jumps++;
            Swordplay.skipped();
        }
        at = place;
    }

    private static int place(IntegratedServer server) {
        try {
            if (where == null) where = server.getClass().getMethod("getReplayTick");
            return (int) where.invoke(server);
        } catch (ReflectiveOperationException e) {
            return at;      // another version of Flashback: skipping about looks a little rough, nothing else
        }
    }
}
