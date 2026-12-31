package dev.hyperarmor.client;

import org.joml.Vector3f;

/**
 * How each suit goes down when its wearer sneaks: a pose of its own to wait in, and a low walk that goes with it. The samurai keeps his fighting stance and is not in here.
 * @param still the whole body, the way {@link Poses} counts it, while he waits; the fist's height counts from where it would be standing
 * @param prowl the same on the move
 * @param feet turn and pitch of the left and of the right foot, radians; a heel far up is a foot behind a knee on the ground
 * @param plant 1 if the sword stands on or hangs towards the ground and does not follow the eyes; waiting, and on the move
 * @param rest what the free left hand does, and where
 * @param fist whether it is closed
 */
record Crouch(float[] still, float[] prowl, float[] feet, float plant, float plantOn, int rest, Vector3f at, boolean fist) {
    /** On the raised left knee (and how far from it); at a place over the ground; at a place from the shoulder, also on the move. */
    static final int KNEE = 0, GROUND = 1, SHOULDER = 2;

    /** Sworn in: on one knee, both hands on the sword that stands before him. */
    static final Crouch KNIGHT = new Crouch(b(0, 1.37f, .36f, 0, -.90f, .43f, 1, 0, 0, 0, .14f, .43f, .15f, .38f, -.14f, -.44f, 1, 0, 0, 0, 0),
        walk(Poses.SHOULDERED, 0, 0.27f, 0.16f), new float[] {.16f, 0, -.10f, 1.15f}, 1, 0, KNEE, new Vector3f(), true);
    /** The vow: upright on one knee, the sword on its point beside him, the forearm on the other knee. */
    static final Crouch GOLD = new Crouch(b(-.31f, 1.23f, .27f, -.10f, -.97f, .22f, 0, -.22f, -.97f, -.10f, .03f, .43f, .15f, .38f, -.14f, -.44f, 0, -.05f, 0, 0, 0),
        walk(Poses.HIP, -.10f, 0.25f, 0.16f), new float[] {.18f, 0, -.10f, 1.15f}, 1, 1, KNEE, new Vector3f(.02f, .09f, .0f), false);
    /** In wait: a long low step, the sword drawn back behind him. */
    static final Crouch BLACK = new Crouch(b(-.40f, .96f, -.02f, -.36f, -.44f, -.82f, -.12f, -.88f, .46f, -.46f, .20f, .29f, .15f, .42f, -.17f, -.42f, 0, -.30f, 0, .02f, 0),
        walk(Poses.TRAILED, -.22f, 0.29f, 0.18f), new float[] {.10f, 0, -.55f, .60f}, 1, 1, KNEE, new Vector3f(.0f, .09f, -.02f), false);
    /** A wall: on one knee behind the standing shield, the sword ready beside its rim. */
    static final Crouch EMERALD = new Crouch(b(-.36f, 1.30f, .10f, .10f, .05f, .99f, 0, -1, .05f, -.16f, .10f, .43f, .14f, .28f, -.16f, -.50f, 0, -.10f, 0, 0, 0),
        walk(Poses.DRAWN, .04f, 0.27f, 0.14f), new float[] {.16f, 0, -.14f, 1.15f}, 0, 1, SHOULDER, new Vector3f(.1f, -.4f, .1f), true);
    /** A fencer's lunge, side on: right foot and point ahead, the left hand in the small of the back. */
    static final Crouch QUARTZ = new Crouch(b(-.22f, 1.27f, .47f, .08f, .10f, .99f, 0, -.99f, .10f, .46f, .10f, .27f, .13f, -.42f, -.10f, .42f, 0, .34f, 0, .02f, 0),
        walk(Poses.POISED, .10f, 0.23f, 0.17f), new float[] {.95f, .12f, -.02f, 0}, 0, 0, SHOULDER, new Vector3f(.015f, -.37f, -.235f), true);
    /** A beast at rest: legs wide, bent low over a fist on the knee, the sword's point in the ground. */
    static final Crouch MAGMA = new Crouch(b(-.44f, .93f, .17f, -.42f, -.60f, .68f, -.40f, .79f, .45f, .14f, .44f, .34f, .27f, .36f, -.27f, -.30f, 0, .10f, 0, -.02f, 0),
        walk(Poses.DRAWN, .06f, 0.39f, 0.18f), new float[] {.42f, 0, -.70f, .35f}, 1, 1, KNEE, new Vector3f(.02f, .07f, .0f), true);
    /** Landed: weight on the right leg, the left one stretched out, fingertips on the ground, the blade up behind him. */
    static final Crouch CYBORG = new Crouch(b(-.38f, 1.14f, -.02f, -.30f, .30f, -.90f, 0, -.95f, -.31f, -.30f, .76f, .455f, .60f, -.12f, -.13f, .10f, 0, -.10f, -.08f, -.02f, -.24f),
        walk(Poses.TRAILED, -.18f, 0.41f, 0.20f), new float[] {.45f, 0, -.20f, .30f}, 0, 1, GROUND, new Vector3f(.19f, .115f, .42f), false);

    /** A boulder again: down on both feet, wide, bent over, a fist on either knee. */
    static final Crouch GOLEM = new Crouch(b(-.38f, 1.14f, -.02f, -.30f, .30f, -.90f, 0, -.95f, -.31f, 0, .46f, .36f, .27f, .10f, -.27f, .04f, 0, 0, 0, -.06f, 0),
        walk(Poses.TRAILED, 0, 0.36f, 0.20f), new float[] {.55f, 0, -.55f, 0}, 0, 0, KNEE, new Vector3f(.045f, .135f, .01f), true);

    static Crouch of(String suit) {
        return suit == null ? null : switch (suit) {
            case "knight" -> KNIGHT;
            case "gold" -> GOLD;
            case "black" -> BLACK;
            case "emerald" -> EMERALD;
            case "quartz" -> QUARTZ;
            case "magma" -> MAGMA;
            case "cyborg" -> CYBORG;
            case "golem" -> GOLEM;
            default -> null;
        };
    }

    private static float[] b(float... v) { return v; }

    private static float[] walk(float[] like, float turn, float lean, float sink) {
        float[] v = java.util.Arrays.copyOf(like, Poses.N);
        v[9] = turn;
        v[10] = lean;
        v[11] = sink;
        v[17] = turn * .5f;
        return v;
    }
}
