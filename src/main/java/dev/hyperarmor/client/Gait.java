package dev.hyperarmor.client;

import net.minecraft.util.math.MathHelper;

/** How people really walk and run: smooth curves over one stride, between the three recorded gaits of {@link GaitData}. */
final class Gait {
    static final int SWAY = 0, RISE = 1, SURGE = 2, HIP_YAW = 3, HIP_PITCH = 4, HIP_ROLL = 5, YAW = 6, PITCH = 7, ROLL = 8, WRIST = 9, ELBOW = 12;

    private Gait() {}

    private static float jog(float speed) { return Motion.ramp(1.6f, 3.0f, speed); }

    private static float sprint(float speed) { return Motion.ramp(3.4f, 5.6f, speed); }

    /** Seconds for a stride, both steps. */
    static float period(float speed) { return speed < 1.2f ? 1.45f - .25f * speed : speed < 3 ? 1.15f - .206f * (speed - 1.2f) : Math.max(.78f - .045f * (speed - 3), .62f); }

    static float duty(float speed) { return MathHelper.lerp(Motion.ramp(1.1f, 3.0f, speed), .62f, .34f) - .10f * Motion.ramp(3, 5.6f, speed); }

    /** One of the body's curves at a phase of the stride. */
    static float body(int curve, float phase, float speed) {
        float a = jog(speed), b = sprint(speed), sum = 0;
        for (int g = 0; g < 3; g++) {
            float w = g == 0 ? 1 - a : g == 1 ? a * (1 - b) : a * b;
            if (w <= 0) continue;
            float[] c = GaitData.BODY[g][curve];
            float x = c[0], at = phase * MathHelper.TAU;
            for (int h = 1; h < c.length; h += 2) {
                float n = at * (h + 1) / 2;
                x += c[h] * (float) Math.cos(n) + c[h + 1] * (float) Math.sin(n);
            }
            sum += x * w;
        }
        return sum;
    }

    static float middle(float speed) { return mix(GaitData.MIDDLE[0], GaitData.MIDDLE[1], GaitData.MIDDLE[2], speed); }

    private static float mix(float walk, float jog, float run, float speed) { return MathHelper.lerp(jog(speed), walk, MathHelper.lerp(sprint(speed), jog, run)); }

    /** A foot's way through the air, t from 0 to 1: -1 where it left the ground, 1 where it comes down. {@code slope} is its speed at both ends. */
    static float arc(float t, float speed, float slope) {
        return mix(through(GaitData.ARC[0], t, -1, 1, slope), through(GaitData.ARC[1], t, -1, 1, slope), through(GaitData.ARC[2], t, -1, 1, slope), speed);
    }

    static float lift(float t, float speed) { return mix(through(GaitData.LIFT[0], t, 0, 0, 0), through(GaitData.LIFT[1], t, 0, 0, 0), through(GaitData.LIFT[2], t, 0, 0, 0), speed); }

    /** u: 0 to .5 on the ground, .5 to 1 in the air. */
    static float pitch(float u, float speed) { return mix(round(GaitData.PITCH[0], u), round(GaitData.PITCH[1], u), round(GaitData.PITCH[2], u), speed); }

    private static float round(float[] c, float u) {
        int n = c.length;
        float x = (u - MathHelper.floor(u)) * n;
        int i = Math.min((int) x, n - 1);
        return cubic(c[(i + n - 1) % n], c[i], c[(i + 1) % n], c[(i + 2) % n], x - i);
    }

    private static float through(float[] c, float t, float from, float to, float slope) {
        int n = c.length;
        float x = MathHelper.clamp(t, 0, 1) * n;
        int i = Math.min((int) x, n - 1);
        float a = i == 0 ? from : c[i], b = i + 1 >= n ? to : c[i + 1], z = i == 0 ? b - 2 * slope / n : i == 1 ? from : c[i - 1], d = i + 2 > n ? a + 2 * slope / n : i + 2 == n ? to : c[i + 2];
        return cubic(z, a, b, d, x - i);
    }

    private static float cubic(float z, float a, float b, float c, float s) { return a + .5f * s * (b - z + s * (2 * z - 5 * a + 4 * b - c + s * (3 * (a - b) + c - z))); }
}
