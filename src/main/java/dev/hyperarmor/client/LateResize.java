package dev.hyperarmor.client;

import org.lwjgl.glfw.GLFW;

/**
 * While Radiance adapts to a new window size, which takes seconds, it has taken OpenGL away from the game. If Windows reports one more size in
 * that time (F11 pressed twice, a window that gets maximised), the game would rebuild its picture without OpenGL and crash: "Window resize,
 * glCheckFramebufferStatus returned unknown status:0". So that report waits until Radiance is done. Only the last one counts.
 */
public final class LateResize {
    private static Runnable waiting;

    public static boolean defer(Runnable resize) {
        if (GLFW.glfwGetCurrentContext() != 0) return false;
        String test = System.getProperty("hyperarmor.autotest");
        if (test != null) System.out.println("[hyperarmor] screen: a size came while Radiance was busy");
        if (test != null && test.contains("unfixed")) return false;
        waiting = resize;
        return true;
    }

    /** True if there was one. */
    public static boolean run() {
        Runnable r = waiting;
        if (r == null || GLFW.glfwGetCurrentContext() == 0) return false;
        waiting = null;
        r.run();
        return true;
    }
}
