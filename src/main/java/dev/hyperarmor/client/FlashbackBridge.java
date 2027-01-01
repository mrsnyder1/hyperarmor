package dev.hyperarmor.client;

import com.radiance.client.opengl_ui.OpenGLUiBridge;
import dev.hyperarmor.mixin.flashback.ServerClockAccessor;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL30C;

/**
 * Makes the Flashback replay editor work on top of Radiance. Flashback draws its windows straight to the OpenGL screen after the game's
 * picture, but Radiance never shows that screen: it takes the game's framebuffer and presents it with Vulkan. So the replay looked as if
 * nothing had opened. Here the editor is drawn earlier, into the picture Radiance is about to take.
 *
 * <p>Flashback is looked up by name, so it is not needed to compile or to play.
 */
public final class FlashbackBridge {
    private static final MethodHandle ACTIVE, DRAW;
    private static final VarHandle FRAME_X, FRAME_Y, FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH, VIEW_HEIGHT;
    private static Framebuffer screen;
    private static boolean drawing, drawn;

    static {
        try {
            Class<?> ui = Class.forName("com.moulberry.flashback.editor.ui.ReplayUI");
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            ACTIVE = lookup.findStatic(ui, "isActive", MethodType.methodType(boolean.class));
            DRAW = lookup.findStatic(ui, "drawOverlay", MethodType.methodType(void.class));
            FRAME_X = lookup.findStaticVarHandle(ui, "frameX", int.class);
            FRAME_Y = lookup.findStaticVarHandle(ui, "frameY", int.class);
            FRAME_WIDTH = lookup.findStaticVarHandle(ui, "frameWidth", int.class);
            FRAME_HEIGHT = lookup.findStaticVarHandle(ui, "frameHeight", int.class);
            VIEW_WIDTH = lookup.findStaticVarHandle(ui, "viewportSizeX", int.class);
            VIEW_HEIGHT = lookup.findStaticVarHandle(ui, "viewportSizeY", int.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private FlashbackBridge() {}

    /** Puts the game's picture in its place inside the editor, the editor around it, and the result in {@code target}. */
    public static boolean present(Framebuffer game, int width, int height, int target) {
        try {
            if (!(boolean) ACTIVE.invokeExact()) return false;
            if (screen == null) screen = new SimpleFramebuffer(width, height, false);
            else if (screen.textureWidth != width || screen.textureHeight != height) screen.resize(width, height);
            screen.setClearColor(0, 0, 0, 1);
            screen.clear();

            float scaleX = (float) width / Math.max(1, (int) VIEW_WIDTH.get()), scaleY = (float) height / Math.max(1, (int) VIEW_HEIGHT.get());
            int left = Math.round((int) FRAME_X.get() * scaleX), top = height - Math.round((int) FRAME_Y.get() * scaleY);
            int right = left + Math.max(1, Math.round((int) FRAME_WIDTH.get() * scaleX));
            int bottom = top - Math.max(1, Math.round((int) FRAME_HEIGHT.get() * scaleY));
            blit(game.fbo, game.textureWidth, game.textureHeight, screen.fbo, left, bottom, right, top);

            screen.beginWrite(true);
            drawing = true;
            try {
                DRAW.invokeExact();
            } finally {
                drawing = false;
                drawn = true;
            }
            // Vulkan's picture is upside down compared to OpenGL's.
            blit(screen.fbo, width, height, target, 0, height, width, 0);
            GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, 0);
            return true;
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    private static void blit(int from, int width, int height, int to, int x0, int y0, int x1, int y1) {
        GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, from);
        GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, to);
        boolean sameSize = Math.abs(x1 - x0) == width && Math.abs(y1 - y0) == height;
        GL30C.glBlitFramebuffer(0, 0, width, height, x0, y0, x1, y1, GL30C.GL_COLOR_BUFFER_BIT, sameSize ? GL30C.GL_NEAREST : GL30C.GL_LINEAR);
    }

    /** Flashback always draws to framebuffer 0. That stays right for panels dragged out into windows of their own. */
    public static int editorTarget(int framebuffer) {
        boolean gameWindow = GLFW.glfwGetCurrentContext() == MinecraftClient.getInstance().getWindow().getHandle();
        return drawing && gameWindow ? screen.fbo : framebuffer;
    }

    /** Flashback's own call comes later in the same frame; drawing twice would handle every click twice. */
    public static boolean skipOwnDraw() {
        if (drawing || !drawn) return false;
        drawn = false;
        return true;
    }

    /** Video export renders frames outside the normal loop, so nobody tells Radiance that a frame is finished. */
    public static void finishExportedFrame(Framebuffer frame) {
        OpenGLUiBridge.submitCompositedFrame(frame);
    }

    /**
     * An export plays the replay faster than real time, after which its server waits for the clock to catch up. Flashback draws nothing
     * until then, which would leave the window black for up to the length of the clip.
     */
    public static void resumeAfterExport() {
        if (!(MinecraftClient.getInstance().getServer() instanceof ServerClockAccessor clock)) return;
        long now = Util.getMeasuringTimeNano();
        clock.hyperarmor$setTickStart(now);
        clock.hyperarmor$setTickEnd(now);
    }
}
