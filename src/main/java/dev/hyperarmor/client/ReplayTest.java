package dev.hyperarmor.client;

import dev.hyperarmor.Hyperarmor;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Developer harness for the Flashback mod: records a short fight before all the suits, or takes the recording named by -Dhyperarmor.replay, then opens it, looks at it
 * from outside and through the fighter's eyes, stops, skips and exports it. Flashback is only reached by name. "[snap] name" asks the surrounding script for a picture of
 * the real window, because Minecraft's own screenshots do not show what reaches the screen.
 */
final class ReplayTest {
    private final String tag;
    private int recordTicks, t, exportTicks, look, reopenedAt = -1;
    private boolean opened, checked;
    private File exported;
    private static Path current;

    ReplayTest(String tag) { this.tag = tag; }

    static Object flashback(String type, String method, Object... args) {
        try {
            for (Method m : Class.forName("com.moulberry.flashback." + type).getDeclaredMethods()) {
                if (!m.getName().equals(method) || m.getParameterCount() != args.length) continue;
                m.setAccessible(true);
                return m.invoke(null, args);
            }
            throw new NoSuchMethodException(type + "." + method);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void open(Path replay) {
        current = replay;
        log("opening " + replay);
        flashback("Flashback", "openReplayWorld", replay);
    }

    private static void log(String s) { System.out.println("[hyperarmor] " + s); }

    void run(MinecraftClient client) {
        client.options.pauseOnLostFocus = false;
        if ((boolean) flashback("Flashback", "isInReplay")) replay(client);
        else if (!opened) record(client);
    }

    private void record(MinecraftClient client) {
        int t = recordTicks++;
        if (client.currentScreen != null) client.setScreen(null);
        client.options.hudHidden = false;
        if (t == 20) client.getServer().execute(() -> AutoTest.scene(client));
        if (t == 160) flashback("Flashback", "startRecordingReplay");
        if (t == 175 || t == 190 || t == 205) Swordplay.cut();
        if (t == 206) log("recording, fighting " + Swordplay.fighting() + ", stroke " + Swordplay.me().cut);
        if (t == 240) { Swordplay.raise(); AutoTest.holds(true); }
        if (t == 262) AutoTest.holds(false);
        client.options.backKey.setPressed(t >= 270 && t < 300);
        if (t == 330) flashback("Flashback", "finishRecordingReplay");
        if (t < 420) return;
        opened = true;
        File[] replays = new File(client.runDirectory, "flashback/replays").listFiles((d, n) -> n.endsWith(".zip"));
        Path newest = Arrays.stream(replays).max(Comparator.comparingLong(File::lastModified)).orElseThrow().toPath();
        client.world.disconnect();
        client.disconnect();
        client.send(() -> open(newest));
    }

    private void picture(MinecraftClient client, String name) {
        log(name + ": " + state(client));
        ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_" + tag + "_" + name + ".png", client.getFramebuffer(), text -> {});
    }

    private static PlayerEntity fighter(MinecraftClient client) {
        for (PlayerEntity p : client.world.getPlayers()) if (p != client.player) return p;
        return null;
    }

    private static String state(MinecraftClient client) {
        Object server = flashback("Flashback", "getReplayServer");
        int stands = 0, told = 0, aloft = 0;
        for (Entity e : client.world.getEntities())
            if (e instanceof ArmorStandEntity s) {
                stands++;
                if (s.isOnGround()) told++;
                if (Motion.known(s) instanceof Motion m && m.air > .02f) aloft++;
            }
        String who = "nobody";
        if (fighter(client) instanceof PlayerEntity p) {
            Swordplay.View v = Swordplay.view(p);
            Motion m = Motion.known(p);
            who = String.format("fighter told of ground %s, aloft %.2f, stroke %s at %.3f s, guard %s, %s", p.isOnGround(), m == null ? -1 : m.air, v.cut, (v.now() - v.cutStart) / 1e9, v.guard, v.active ? v.stance : "not fighting");
        }
        return String.format("tick %s, %d fps, editor %s, camera on %s; %d stands, %d told of ground, %d aloft; %s", call(server, "getReplayTick"), client.getCurrentFps(), flashback("editor.ui.ReplayUI", "isActive"),
            client.getCameraEntity().getName().getString(), stands, told, aloft, who);
    }

    /** Lets it run from one tick to another and stop there; true two seconds after that. */
    private boolean stretch(Object server, int since, int from, int to) {
        if (t == since) { pause(server, true); call(server, "goToReplayTick", from); }
        if (t == since + 25) pause(server, false);
        if (t > since + 25 && look == 0 && (int) call(server, "getReplayTick") >= to) { pause(server, true); look = t; }
        return look > 0;
    }

    private void replay(MinecraftClient client) {
        if ((boolean) flashback("Flashback", "isExporting")) {
            if (++exportTicks == 30) System.out.println("[snap] " + tag + "_exporting");
            return;
        }
        Object server = flashback("Flashback", "getReplayServer");
        if (server == null || client.player == null || client.world == null) return;
        client.options.hudHidden = false;
        boolean user = System.getProperty("hyperarmor.replay") != null;
        if (reopenedAt >= 0) {
            if (++reopenedAt == 60) picture(client, "reopened");
            if (reopenedAt == 61) System.out.println("[snap] " + tag + "_reopened");
            if (reopenedAt == 80) { log("test finished"); client.scheduleStop(); }
            return;
        }
        t++;
        if (t == 100) picture(client, "opened");
        if (t == 101) System.out.println("[snap] " + tag + "_opened");
        if (t == 115) client.getServer().execute(() -> viewer(client).networkHandler.requestTeleport(user ? client.player.getX() : 5.0, client.player.getY() + (user ? 1.5 : .6), user ? client.player.getZ() : 9.5, user ? client.player.getYaw() : 143, 12));
        if (t == 150) picture(client, "outside");
        if (t == 151) System.out.println("[snap] " + tag + "_outside");
        if (t < 170) return;
        int cut = user ? 400 : 22, seat = 1000;
        if (t < seat && !checked) {      // stopped in the middle of a stroke: nothing may go on
            if (!stretch(server, 170, cut - 18, cut)) return;
            if (t == look + 12) picture(client, "stroke");
            if (t == look + 40) picture(client, "still");
            if (t == look + 41) {
                client.getServer().execute(() -> { if (watched(client) instanceof ServerPlayerEntity p) viewer(client).setCameraEntity(p); });
                client.options.setPerspective(Perspective.FIRST_PERSON);
            }
            if (t == look + 60) { checked = true; look = 0; t = seat - 1; }
            return;
        }
        if (t >= seat && t < 2000) {
            if (!stretch(server, seat, cut - 18, cut)) return;
            if (t == look + 12) picture(client, "eyes");
            if (t == look + 13) System.out.println("[snap] " + tag + "_eyes");
            if (t == look + 20) { look = 0; t = 1999; }
            return;
        }
        if (t < 3000) {
            if (!stretch(server, 2000, user ? 600 : 70, user ? 620 : 88)) return;
            if (t == look + 12) picture(client, "guard");
            if (t == look + 20) client.getServer().execute(() -> { ServerPlayerEntity v = viewer(client); v.setCameraEntity(v); });
            if (t == look + 40) { look = 0; t = 3000; }
            return;
        }
        if (t == 3010) client.getServer().execute(() -> viewer(client).networkHandler.requestTeleport(user ? client.player.getX() : 5.0, user ? client.player.getY() : -59.4, user ? client.player.getZ() : 9.5, user ? client.player.getYaw() : 143, 12));
        if (t == 3030) export(client, cut - 16, cut + (user ? 100 : 130));
        if (t == 3060) log("exported " + exported.length() + " bytes");
        if (t == 3062) picture(client, "exported");
        if (t == 3063) System.out.println("[snap] " + tag + "_exported");
        if (t < 3080) return;
        reopenedAt = 0;
        client.world.disconnect();
        client.disconnect();
        Path path = current;
        client.send(() -> open(path));
    }

    private static ServerPlayerEntity viewer(MinecraftClient client) {
        return client.getServer().getPlayerManager().getPlayerList().stream().filter(p -> p.getUuid().equals(client.player.getUuid())).findFirst().orElseThrow();
    }

    private static ServerPlayerEntity watched(MinecraftClient client) {
        ServerPlayerEntity v = viewer(client);
        for (ServerPlayerEntity p : v.getServerWorld().getPlayers()) if (p != v) return p;
        log("ERROR: nobody to watch");
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void export(MinecraftClient client, int from, int to) {
        try {
            exported = new File(client.runDirectory, "flashback/" + tag + ".mp4");
            exported.delete();
            String base = "com.moulberry.flashback.";
            Class<?> type = Class.forName(base + "exporting.ExportSettings");
            Class<? extends Enum> container = (Class) Class.forName(base + "combo_options.VideoContainer"), video = (Class) Class.forName(base + "combo_options.VideoCodec"),
                audio = (Class) Class.forName(base + "combo_options.AudioCodec");
            Object codec = Enum.valueOf(video, "H264"), state = call(flashback("state.EditorStateManager", "getCurrent"), "copy");
            String[] encoders = (String[]) call(codec, "getEncoders");
            log("exporting with " + encoders[0]);
            Object settings = type.getDeclaredConstructors()[0].newInstance(null, state, client.player.getPos(), client.player.getYaw(), client.player.getPitch(), 1920, 1080,
                from, to, 60.0, false, Enum.valueOf(container, "MP4"), codec, encoders[0], 20_000_000, false, false, true, true, true,
                Enum.valueOf(audio, "AAC"), exported.toPath(), null);
            Class<?> queue = Class.forName(base + "exporting.ExportJobQueue");
            ((java.util.List) queue.getField("queuedJobs").get(null)).add(settings);
            queue.getField("drainingQueue").set(null, true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void pause(Object server, boolean paused) {
        try {
            server.getClass().getField("replayPaused").set(server, paused);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object call(Object on, String method, Object... args) {
        try {
            for (Method m : on.getClass().getMethods()) if (m.getName().equals(method) && m.getParameterCount() == args.length) return m.invoke(on, args);
            throw new NoSuchMethodException(method);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
