package dev.hyperarmor.combat;

/** Guards. Each has its own series of three strokes. */
public enum Stance {
    /** Middle guard, point at the throat: quick and balanced. */
    CHUDAN(School.SAMURAI, "中段", 1f, 6, Cut.KESA, Cut.GYAKU_KESA, Cut.TSUKI),
    /** High guard: slow, the hardest cuts. */
    JODAN(School.SAMURAI, "上段", 1.15f, 5, Cut.SHOMEN, Cut.KESA, Cut.SHOMEN),
    /** Ox guard, hilt beside the head: thrusts, long reach, the most forgiving parry. */
    KASUMI(School.SAMURAI, "霞", 1f, 9, Cut.TSUKI, Cut.YOKO, Cut.TSUKI),
    /** Hidden guard, blade trailing: wide cuts for being surrounded. */
    WAKI(School.SAMURAI, "脇", 1f, 5, Cut.KIRIAGE, Cut.YOKO, Cut.YOKO_BACK),

    /** The roof: blade up at the shoulder, for one enemy at a time. */
    ROOF(School.KNIGHT, "\u16cf", 1f, -1, Cut.WRATH, Cut.ATHWART, Cut.CRUSHER),
    /** The tail: blade trailing, for a crowd. */
    TAIL(School.KNIGHT, "\u16df", 1f, -1, Cut.SWEEP, Cut.SWEEP_BACK, Cut.WHIRL),

    /** The falcon: sword over the head, fast cuts. */
    FALCON(School.PALADIN, "\u2600", 1f, 6, Cut.FALLING, Cut.RETURNING, Cut.LUNGE),
    /** The long point: thrusts, better against armour. */
    LONG_POINT(School.PALADIN, "\u271d", 1f, 8, Cut.THRUST, Cut.THRUST, Cut.LUNGE),

    /** The headsman: blade low across the front, heavy cuts for one enemy. */
    HEADSMAN(School.DREAD, "\u2020", 1f, -1, Cut.REAP, Cut.BACKHAND, Cut.DOOM),
    /** The reaver: blade low and out to the side, dragging cuts that leave a crowd bleeding. */
    REAVER(School.DREAD, "\u263e", 1f, -1, Cut.DRAG, Cut.DRAG_BACK, Cut.CARVE),

    /** The rampart: shield high, slow steps, the strongest wall. */
    RAMPART(School.WARDEN, "\u26e8", 1f, 7, Cut.HEW, Cut.JAB, Cut.BOSS),
    /** The vanguard: shield at the side, longer and quicker cuts, a weaker wall. */
    VANGUARD(School.WARDEN, "\u2694", 1f, 5, Cut.FLANK, Cut.PIERCE, Cut.BOSS),

    /** The facet: point ahead, for one enemy; the third stroke breaks what the first two have left in him. */
    FACET(School.PRISM, "\u25c7", 1f, -1, Cut.ETCH, Cut.NEEDLE, Cut.SUNDER),
    /** The lattice: blade out to the side, for a crowd. */
    LATTICE(School.PRISM, "\u25c8", 1f, -1, Cut.GLANCE, Cut.GLANCE_BACK, Cut.SCATTER),

    /** Basalt: slow and crushing, for one enemy; the third stroke splits the ground ahead of him. */
    BASALT(School.CALDERA, "\u25b2", 1f, -1, Cut.QUARRY, Cut.HAMMER, Cut.RIFT),
    /** Flow: wide cuts that set a crowd alight; the third throws three short cracks. */
    FLOW(School.CALDERA, "\u2248", 1f, -1, Cut.LICK, Cut.LICK_BACK, Cut.TORRENT),

    /** Single: two quick cuts for one enemy, and a third drawn from the hip that spends what he has learnt. */
    SINGLE(School.ZERO, "\u4e00", 1f, -1, Cut.SWIFT, Cut.CROSS, Cut.UNSHEATHE),
    /** Swarm: wide cuts that mark everybody they touch. */
    SWARM(School.ZERO, "\u5186", 1f, -1, Cut.ARC, Cut.ARC_BACK, Cut.SEVER),

    /** The mountain: one straight blow after the other, then both fists into the ground. */
    MOUNTAIN(School.COLOSSUS, "\u5c71", 1f, -1, Cut.JOLT, Cut.JOLT_BACK, Cut.POUND),
    /** The avalanche: wide swings through a crowd, and a clap that leaves it dizzy. */
    AVALANCHE(School.COLOSSUS, "\u5d29", 1f, -1, Cut.HOOK, Cut.HOOK_BACK, Cut.CLAP);

    public final School school;
    /** The sign on the display. */
    public final String kanji;
    public final float power;
    /** Ticks after raising the guard in which a blow is deflected instead of blocked; -1 for never. */
    public final int parry;
    public final Cut[] series;

    Stance(School school, String kanji, float power, int parry, Cut... series) {
        this.school = school;
        this.kanji = kanji;
        this.power = power;
        this.parry = parry;
        this.series = series;
    }

    public Stance next(int by) {
        java.util.List<Stance> all = school.stances();
        return all.get(Math.floorMod(all.indexOf(this) + by, all.size()));
    }
}
