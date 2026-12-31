package dev.hyperarmor.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A value on a critically damped spring: it sets off and arrives without a jerk, however its goal jumps. Solved exactly, so the frame rate does not matter. */
final class Spring {
    float x, v;

    Spring(float x) { this.x = x; }

    float to(float goal, float stiff, float dt) {
        float d = x - goal, y = v + stiff * d, e = (float) Math.exp(-stiff * dt);
        x = goal + (d + y * dt) * e;
        v = (v - stiff * y * dt) * e;
        return x;
    }

    /** With less damping than it takes to stop dead: swings over once and settles. */
    float swing(float goal, float stiff, float damping, float dt) {
        for (float left = dt; left > 1e-6f; left -= .004f) {
            float h = Math.min(left, .004f);
            v += (stiff * stiff * (goal - x) - 2 * damping * stiff * v) * h;
            x += v * h;
        }
        return x;
    }

    void set(float to) {
        x = to;
        v = 0;
    }

    /** An offset that dies away: what is left of the old movement after a new one has taken over. {@code o} is the offset, {@code v} its speed. */
    static void fade(float[] o, float[] v, int i, float stiff, float dt) {
        float y = v[i] + stiff * o[i], e = (float) Math.exp(-stiff * dt);
        o[i] = (o[i] + y * dt) * e;
        v[i] = (v[i] - stiff * y * dt) * e;
    }

    /** The shorter way from one turn to another as axis times angle. */
    static Vector3f way(Quaternionf from, Quaternionf to) {
        Quaternionf q = new Quaternionf(to).mul(new Quaternionf(from).conjugate());
        if (q.w < 0) q.set(-q.x, -q.y, -q.z, -q.w);
        float s = (float) Math.sqrt(q.x * q.x + q.y * q.y + q.z * q.z);
        return s < 1e-6f ? new Vector3f(2 * q.x, 2 * q.y, 2 * q.z) : new Vector3f(q.x, q.y, q.z).mul(2 * (float) Math.atan2(s, q.w) / s);
    }

    static Quaternionf turn(float x, float y, float z) {
        float a = (float) Math.sqrt(x * x + y * y + z * z);
        return a < 1e-6f ? new Quaternionf() : new Quaternionf().rotationAxis(a, x / a, y / a, z / a);
    }

    /** A movement made of sources that take over from each other: follows whichever is current exactly, and lets position and speed of the last one fade into it. */
    static final class Blend {
        final float[] at, off, was, goal;
        final float[] speed, fade;
        final Quaternionf turn, turned = new Quaternionf(), aim = new Quaternionf();
        final Vector3f spin = new Vector3f(), bent = new Vector3f(), bending = new Vector3f();
        private boolean started;
        private long source;

        Blend(float[] at, Quaternionf turn) {
            this.at = at;
            this.turn = turn;
            int n = at.length;
            off = new float[n];
            was = new float[n];
            goal = new float[n];
            speed = new float[n];
            fade = new float[n];
        }

        /** @param stiff how fast the old movement dies, for each number and, last, for the turn */
        void step(float[] to, Quaternionf aimed, long from, float[] stiff, float dt) {
            boolean change = started && from != source;
            source = from;
            if (!started) {
                started = true;
                System.arraycopy(at, 0, was, 0, at.length);
                for (int i = 0; i < at.length; i++) off[i] = at[i] - to[i];
                bent.set(way(aimed, turn));
            } else if (change) {
                for (int i = 0; i < at.length; i++) {
                    off[i] = at[i] - to[i];
                    fade[i] = speed[i];
                }
                bent.set(way(aimed, turn));
                bending.set(spin);
            }
            if (dt <= 0) return;
            for (int i = 0; i < at.length; i++) {
                fade(off, fade, i, stiff[i], dt);
                float x = to[i] + off[i];
                speed[i] = clamp((x - at[i]) / dt, 14);
                at[i] = x;
            }
            float s = stiff[at.length], e = (float) Math.exp(-s * dt);
            Vector3f y = new Vector3f(bent).mul(s).add(bending);
            bent.fma(dt, y).mul(e);
            bending.fma(-s * dt, y).mul(e);
            Quaternionf q = turn(bent.x, bent.y, bent.z).mul(aimed).normalize();
            spin.set(way(turn, q)).div(dt);
            if (spin.length() > 40) spin.normalize(40);
            turn.set(q);
        }

        private static float clamp(float v, float most) { return Math.max(-most, Math.min(most, v)); }
    }
}
