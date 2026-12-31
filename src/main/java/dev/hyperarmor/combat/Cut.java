package dev.hyperarmor.combat;

/** The strokes. Times are in ticks; the arc is the half angle, in degrees, in which a stroke finds its targets. */
public enum Cut {
    /** Down from the right shoulder to the left hip, along the line of a monk's robe. */
    KESA(5, 12, .95f, 3.2, 45, .24f),
    /** The same line back up, edge turned over. */
    GYAKU_KESA(5, 11, .90f, 3.2, 45, .20f),
    /** Thrust at the gaps between the plates. */
    TSUKI(5, 12, 1.15f, 3.9, 9, .42f),
    /** Straight down from overhead. */
    SHOMEN(7, 15, 1.60f, 3.3, 18, .26f),
    /** Level, right to left. */
    YOKO(6, 14, .90f, 3.3, 85, .16f),
    /** Level, left to right. */
    YOKO_BACK(5, 12, .90f, 3.3, 85, .16f),
    /** Up out of the hidden guard. */
    KIRIAGE(5, 12, 1.15f, 3.3, 42, .30f),
    /** Drawing and cutting in one motion. */
    IAI(4, 14, 1.70f, 3.6, 75, .48f),
    /** The answer to a deflected blow. */
    RIPOSTE(5, 12, 2.00f, 3.5, 45, .30f),

    // The great blade of the crystal king.
    /** The wrath hew: down from the right shoulder with the whole weight behind it. */
    WRATH(9, 20, 1.20f, 3.9, 50, .30f),
    /** Back across at the height of the ribs. */
    ATHWART(9, 19, 1.05f, 4.0, 90, .22f),
    /** Straight down; the ground bursts where it lands. */
    CRUSHER(12, 26, 1.70f, 3.9, 22, .30f),
    /** Level sweeps to the left and to the right, for a crowd. */
    SWEEP(9, 18, .85f, 4.1, 100, .18f),
    SWEEP_BACK(9, 18, .85f, 4.1, 100, .18f),
    /** Once round with the blade at arm's length. */
    WHIRL(11, 25, 1.25f, 4.2, 180, .25f),
    /** The charged crystal let go: the sword is driven into the ground and everything around is thrown back. */
    SHATTER(13, 30, 1.50f, 5.5, 180, 0),

    // The gilded longsword, in one hand.
    /** Down from the right and back from the left, from the wrist and elbow. */
    FALLING(4, 9, .72f, 3.2, 48, .20f),
    RETURNING(4, 9, .72f, 3.2, 62, .18f),
    /** A quick thrust, and the long one with the whole body behind the point. */
    THRUST(4, 8, .70f, 3.7, 9, .30f),
    LUNGE(6, 14, 1.30f, 4.5, 9, .85f),
    /** After a turned blow. */
    ANSWER(4, 11, 1.70f, 3.9, 30, .40f),
    /** Out of the leap, point and weight first. It waits for the ground. */
    PLUNGE(6, 18, 1.80f, 3.0, 180, 0),
    /** The sword raised to the sky, then brought down: a wave of light runs ahead of it. */
    JUDGEMENT(14, 28, 1.40f, 3.4, 45, 0),

    // The black longsword: slow to start, never hurried.
    /** Up from the ground on the right. */
    REAP(9, 18, 1.00f, 3.5, 48, .14f),
    /** Level, left to right, with the back of the hand. */
    BACKHAND(9, 18, .95f, 3.5, 75, .12f),
    /** Both hands, straight down; the more somebody is wounded, the harder it falls. */
    DOOM(12, 27, 1.60f, 3.4, 20, .20f),
    /** Long cuts drawn through a crowd; what they touch goes on bleeding. */
    DRAG(9, 18, .72f, 3.7, 100, .10f),
    DRAG_BACK(9, 18, .72f, 3.7, 100, .10f),
    CARVE(10, 22, 1.00f, 3.7, 110, .14f),
    /** The sword goes into the ground, the ground cracks and holds everybody near, and then it opens. */
    EXECUTION(16, 46, 1.90f, 5.0, 180, 0),

    // The emerald sword and the great shield.
    /** Up from the low pose, past the shield. */
    HEW(7, 15, .85f, 3.4, 50, .14f),
    /** A thrust along the shield's edge. */
    JAB(6, 13, .90f, 3.8, 9, .22f),
    /** The boss of the shield in the face; it gives back what the shield has kept. */
    BOSS(6, 16, .75f, 2.8, 38, .34f),
    /** Wide, with a long step; and the long thrust. */
    FLANK(5, 11, .85f, 3.9, 66, .24f),
    PIERCE(5, 11, .90f, 4.4, 9, .42f),
    /** Over the rim, without lowering the shield. */
    OVER_RIM(5, 13, .60f, 3.5, 9, .08f),
    /** The shield's point goes into the ground and a wall of crystals comes out of it. */
    BASTION(14, 34, 1.60f, 4.6, 180, 0),

    // The notched sword of the quartz knight; what it touches keeps a splinter of it.
    /** Down across the body, and a thrust that leaves two. */
    ETCH(6, 13, .80f, 3.5, 50, .16f),
    NEEDLE(6, 13, .85f, 4.0, 9, .28f),
    /** Straight down; the splinters already there burst. */
    SUNDER(9, 20, 1.15f, 3.5, 24, .20f),
    /** Level, for a crowd; the last throws splinters on to whoever stands near. */
    GLANCE(7, 15, .68f, 3.8, 95, .12f),
    GLANCE_BACK(7, 15, .68f, 3.8, 95, .12f),
    SCATTER(9, 19, .85f, 3.8, 110, .16f),
    /** The sword is held up and rings; all splinters answer. */
    RESONANCE(16, 36, 1.00f, 4.0, 180, 0),

    // The hooked sword of the magma knight.
    /** Down from the shoulder, back across, and straight into the ground, which splits. */
    QUARRY(10, 21, 1.10f, 3.5, 50, .18f),
    HAMMER(10, 21, 1.05f, 3.5, 75, .16f),
    RIFT(13, 28, 1.45f, 3.4, 22, .20f),
    /** Level, for a crowd; the last throws fire ahead in three ways. */
    LICK(7, 15, .68f, 3.8, 95, .14f),
    LICK_BACK(7, 15, .68f, 3.8, 95, .14f),
    TORRENT(9, 20, .85f, 3.8, 110, .16f),
    /** The sword goes into the ground and the ground comes up. */
    ERUPTION(16, 46, 1.50f, 5.0, 180, 0),

    // The cyborg's katana: no preparation to be seen.
    /** Down from the right and back up, from the elbow. */
    SWIFT(4, 9, .68f, 3.3, 45, .22f),
    CROSS(4, 9, .66f, 3.3, 50, .20f),
    /** From the left hip, level, in one motion; it uses up the marks. */
    UNSHEATHE(6, 16, 1.10f, 3.8, 45, .46f),
    /** Level, for a crowd; the last goes through all their marks. */
    ARC(5, 11, .60f, 3.7, 95, .14f),
    ARC_BACK(5, 11, .60f, 3.7, 95, .14f),
    SEVER(7, 17, .85f, 3.9, 115, .20f),
    /** In passing, at the speed of the blink. */
    FLICK(1, 6, .75f, 2.0, 180, 0),
    /** Everybody near is held fast, each marked one is cut in turn, and nothing happens until the sword is back at the hip. */
    ZERO_HOUR(46, 58, 1.00f, 10, 180, 0),

    // The golem's fists.
    /** Straight, right and left, with the whole back behind it. */
    JOLT(7, 16, 1.00f, 3.3, 28, .26f),
    JOLT_BACK(7, 16, 1.00f, 3.3, 28, .26f),
    /** Both together from overhead; the ground breaks. */
    POUND(12, 26, 1.60f, 3.2, 35, .22f),
    /** Wide, from either side, and both hands shut on whoever is between them. */
    HOOK(6, 13, .72f, 3.2, 95, .16f),
    HOOK_BACK(6, 13, .72f, 3.2, 95, .16f),
    CLAP(9, 20, 1.00f, 3.3, 75, .20f),
    /** Both fists go into the ground, and it comes up in three rings. */
    QUAKE(16, 44, 1.90f, 6.4, 180, 0);

    public final int hit, total;
    public final float power, lunge;
    public final double reach;
    public final int arc;

    Cut(int hit, int total, float power, double reach, int arc, float lunge) {
        this.hit = hit;
        this.total = total;
        this.power = power;
        this.reach = reach;
        this.arc = arc;
        this.lunge = lunge;
    }

    public boolean wide() { return arc > 60; }
}
