package dev.hyperarmor.client;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.client.util.Window;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeWin32;

/** Development only, "screen": full screen on and off from a small and a maximised window; "screenstorm": Windows changes the size from outside all the time as well. */
final class ScreenTest {
    private static long last;
    private static int toggles, resizes;
    private static volatile boolean storm;

    static boolean run(MinecraftClient client, String tag, int t) {
        Window w = client.getWindow();
        boolean mini = tag.contains("mini"), wild = mini || tag.contains("storm");
        if (t == 0 && wild) {
            WinDef.HWND h = new WinDef.HWND(new Pointer(GLFWNativeWin32.glfwGetWin32Window(w.getHandle())));
            storm = true;
            Thread s = new Thread(() -> {
                java.util.Random r = new java.util.Random(5);
                while (storm && mini && resizes < 8) {
                    try {
                        Thread.sleep(1500 + r.nextInt(1500));
                        User32.INSTANCE.ShowWindow(h, 6);
                        Thread.sleep(1500 + r.nextInt(1000));
                        User32.INSTANCE.ShowWindow(h, 9);
                        User32.INSTANCE.SetForegroundWindow(h);
                        resizes++;
                    } catch (InterruptedException e) { return; }
                }
                while (storm && !mini && resizes < 40) {
                    User32.INSTANCE.SetWindowPos(h, null, 60, 60, 1000 + 300 * r.nextInt(2), 800, 0x14);
                    resizes++;
                    try { Thread.sleep(60 + r.nextInt(900)); } catch (InterruptedException e) { return; }
                }
            }, "window storm");
            s.setDaemon(true);
            s.start();
        }
        long now = System.nanoTime();
        if (last != 0 && now - last > 400_000_000L) System.out.printf("[hyperarmor] screen: tick %d waited %.2f s, window %dx%d, full screen %s%n", t, (now - last) / 1e9, w.getFramebufferWidth(), w.getFramebufferHeight(), w.isFullscreen());
        last = now;
        int end = wild ? 330 : 440;
        if (t == 200 && !wild) GLFW.glfwMaximizeWindow(w.getHandle());
        int gap = wild ? 60 : t < 100 || t >= 220 && t < 300 ? 25 : t % 50 < 12 ? 3 : 1000;      // calmly, then hectically
        if (t > 0 && t < end - 60 && t % gap == 0) {
            w.toggleFullscreen();
            client.options.getFullscreen().setValue(w.isFullscreen());
            toggles++;
            System.out.println("[hyperarmor] screen: tick " + t + " switched to full screen " + w.isFullscreen() + ", focused " + GLFW.glfwGetWindowAttrib(w.getHandle(), GLFW.GLFW_FOCUSED) + ", minimised " + GLFW.glfwGetWindowAttrib(w.getHandle(), GLFW.GLFW_ICONIFIED));
        }
        if (t == end - 60) storm = false;
        if (t == end - 50 && w.isFullscreen()) { w.toggleFullscreen(); toggles++; }
        if (t == end - 20 || t == end - 4) {
            int[] x = new int[1], y = new int[1];
            GLFW.glfwGetFramebufferSize(w.getHandle(), x, y);
            System.out.println("[hyperarmor] screen: " + toggles + " switches, " + resizes + " sizes from outside, window " + x[0] + "x" + y[0] + ", game " + w.getFramebufferWidth() + "x" + w.getFramebufferHeight()
                + ", picture " + client.getFramebuffer().textureWidth + "x" + client.getFramebuffer().textureHeight + ", full screen " + w.isFullscreen() + ", " + client.getCurrentFps() + " fps");
            ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_" + tag + ".png", client.getFramebuffer(), m -> {});
        }
        return t < end;
    }
}
