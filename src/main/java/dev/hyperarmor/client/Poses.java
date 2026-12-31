package dev.hyperarmor.client;

import dev.hyperarmor.combat.Cut;
import dev.hyperarmor.combat.Stance;
import java.util.EnumMap;
import java.util.Map;
import org.joml.Vector3f;

/**
 * Guards and strokes as whole-body poses. A pose is twenty-one numbers: where the right fist holds the sword (0-2), which way the blade (3-5) and its edge (6-8) point,
 * how far the trunk turns (9) and leans (10), how low the hips sit (11), where the feet stand (12, 13 left; 14, 15 right: x, z) and whether the left hand is on the hilt (16)
 * or at the scabbard; and, for strokes, how far the hips turn (17), where they carry the weight to (18 left, 19 ahead) and how the trunk bends to the side (20). Space as in {@link Rig}: x to the wearer's left, y up, z ahead.
 */
final class Poses {
    static final int N = 21;
    /** A key of a stroke: its time in seconds and the pose. */
    private record Key(float t, float[] p) {}

    static final Map<Stance, float[]> STANCE = new EnumMap<>(Stance.class), STANCE_FP = new EnumMap<>(Stance.class);
    private static final Map<Cut, Key[]> CUTS = new EnumMap<>(Cut.class);

    /** The blade carried upright at the right shoulder. */
    static final float[] RUN = p(-.16f, 1.22f, .31f, -.24f, .93f, -.22f, 0, .3f, .95f, -.10f, .03f, .02f, .10f, 0, -.10f, 0, 1),
        /** Hilt high, blade sloping down across the body: blows slide off it. */
        BLOCK = p(-.13f, 1.60f, .37f, .72f, -.60f, .34f, .30f, .10f, .95f, -.32f, -.02f, .13f, .19f, .27f, -.20f, -.27f, 1),
        BROKEN = p(-.10f, .92f, .30f, .20f, -.55f, .80f, 0, -.8f, -.5f, .10f, .34f, .12f, .15f, -.16f, -.13f, .16f, 1);
    static final float[] RUN_FP = f(-.21f, -.20f, .46f, -.22f, .86f, .42f, .1f, -.45f, .88f), BLOCK_FP = f(-.23f, -.035f, .50f, .92f, -.26f, .28f, .28f, .20f, .90f), BROKEN_FP = f(-.12f, -.34f, .36f, .40f, .10f, .90f, 0, -1, 0);

    /** The great blade: planted in front with the hands stacked on the grip, carried over the shoulder on the move, and held ready in the eyes' view. */
    static final float[] PLANTED = p(0, 1.212f, .375f, 0, -1, .02f, 1, 0, 0, 0, -.02f, .012f, .17f, .03f, -.17f, .03f, 1),
        SHOULDERED = p(-.19f, 1.16f, .37f, -.26f, .90f, -.34f, .25f, .40f, .88f, -.12f, .04f, .03f, .12f, 0, -.12f, 0, 1);
    static final float[] SHOULDERED_FP = f(-.25f, -.235f, .47f, -.16f, .90f, .40f, .92f, .22f, -.12f);
    /** The slim sword of the gilded suit, in the right hand alone. At rest and on the move it hangs reversed at the hip, point down and back; for a while after a blow it stays raised. */
    static final float[] HIP = p(-.335f, .925f, .115f, -.30f, -.64f, -.71f, 0, -.74f, .67f, -.10f, -.02f, .012f, .13f, .09f, -.13f, -.07f, 0),
        RAISED = p(-.27f, 1.12f, .33f, .10f, .50f, .86f, 0, -.86f, .50f, -.22f, .03f, .05f, .13f, .20f, -.14f, -.18f, 0);
    /** The black knight at rest: blade slanting down across the front to the left foot; walking, it points ahead and down beside the right leg. */
    static final float[] LOW = p(-.315f, .900f, .235f, .600f, -.715f, .360f, .60f, .69f, .38f, -.06f, -.02f, .012f, .15f, .06f, -.15f, -.02f, 0),
        TRAILED = p(-.350f, .930f, .150f, -.10f, -.52f, .85f, 0, -.85f, -.52f, -.06f, 0, .012f, .13f, .06f, -.13f, -.04f, 0);
    /** The reaver's: blade out to the side, its point just above the ground; on the move it follows a little behind. The grim guard, and the hilt as the bearer's own eyes see it. */
    static final float[] OPEN = p(-.385f, .930f, .165f, -.520f, -.800f, .300f, -.62f, .60f, .50f, .10f, -.03f, .010f, .16f, .03f, -.16f, .02f, 0),
        DRAWN = p(-.385f, .945f, .090f, -.440f, -.775f, .455f, -.5f, .40f, .60f, .04f, 0, .012f, .13f, .05f, -.13f, -.03f, 0),
        GRIM = p(-.205f, 1.055f, .470f, .500f, .845f, .190f, .10f, -.25f, .96f, -.20f, -.03f, .025f, .14f, .13f, -.14f, -.12f, 0);
    static final float[] LOW_FP = f(-.285f, -.262f, .46f, .42f, .40f, .81f, .30f, -.85f, .42f), OPEN_FP = f(-.315f, -.255f, .44f, -.42f, .22f, .88f, -.6f, -.75f, -.1f), GRIM_FP = f(-.27f, -.205f, .50f, .60f, .77f, .21f, .1f, -.2f, .95f);
    static final float[] SLIM_FP = f(-.27f, -.215f, .47f, .16f, .62f, .77f, .10f, -.77f, .62f);
    /** For somebody who has the sword but not the whole suit: its first guard's strokes, one after the other. */
    static final Cut[] SLIM = {Cut.FALLING, Cut.RETURNING, Cut.LUNGE};
    /** The great blade's strokes, one after the other: down from the right, back across, straight down. */
    static final Cut[] HEAVY = {Cut.WRATH, Cut.ATHWART, Cut.CRUSHER};

    /** The crystal king's guard, upright before the body like a wall; his charge, left shoulder first. */
    static final float[] WALL = p(-.06f, 1.03f, .47f, .16f, .97f, .16f, -.25f, -.10f, .96f, -.16f, .08f, .13f, .18f, .20f, -.19f, -.24f, 1),
        RAM = p(-.27f, 1.12f, .25f, -.30f, .72f, -.62f, .1f, .6f, .75f, -.85f, .34f, .16f, .13f, .30f, -.15f, -.34f, 1);
    static final float[] WALL_FP = f(-.17f, -.215f, .50f, .34f, .92f, .20f, -.2f, -.1f, .95f), RAM_FP = f(-.26f, -.25f, .42f, -.45f, .85f, .20f, 0, -.2f, .98f);
    /** The gilded suit's parry, blade across and up; and in the air, sword drawn back over the head. */
    static final float[] WARD = p(-.24f, 1.30f, .47f, .74f, .62f, .26f, .10f, .25f, .95f, -.26f, -.02f, .08f, .15f, .20f, -.16f, -.20f, 0),
        LEAP = p(-.34f, 1.60f, .12f, -.30f, .62f, -.72f, 0, .75f, .65f, -.40f, .12f, .04f, .14f, .20f, -.15f, -.24f, 0);
    static final float[] WARD_FP = f(-.26f, -.13f, .50f, .86f, .42f, .24f, .1f, .25f, .95f);

    /** The great shield: from the left shoulder to the bar behind the boss, its turn to the left, its tilt. Raised; higher and squarer; at ease before the left side; out of the sword's way; dipped for a stab over it;
     * drawn back and driven out; before the runner; knocked aside. */
    static final float[] PLATE = f(-.085f, -.255f, .375f, .40f, -.06f), HIGH = f(-.120f, -.190f, .385f, .30f, -.04f), RESTING = f(.015f, -.330f, .325f, .62f, -.05f), ASIDE = f(.070f, -.310f, .315f, .80f, -.05f), DIPPED = f(-.085f, -.300f, .370f, .42f, .02f),
        DRAWN_BACK = f(-.020f, -.270f, .235f, .45f, .02f), PUNCH = f(-.150f, -.140f, .455f, .22f, -.16f), CHARGE = f(-.140f, -.120f, .420f, .26f, -.40f), KNOCKED = f(.300f, -.260f, .180f, 1.45f, -.30f);
    static final float[] PLATE_FP = f(-.105f, -.115f, .350f, .20f, -.06f), HIGH_FP = f(-.125f, -.085f, .355f, .14f, -.04f), RESTING_FP = f(.080f, -.270f, .345f, .55f, -.05f), ASIDE_FP = f(.130f, -.255f, .330f, .85f, -.05f), DIPPED_FP = f(-.075f, -.200f, .355f, .24f, .02f),
        DRAWN_BACK_FP = f(-.020f, -.200f, .270f, .40f, .02f), PUNCH_FP = f(-.190f, -.060f, .455f, .08f, -.14f), CHARGE_FP = f(-.130f, -.165f, .370f, .12f, .06f), KNOCKED_FP = f(.260f, -.220f, .260f, 1.35f, -.25f);
    /** The vanguard: sword ahead at the height of the belt, shield hanging at the side. */
    static final float[] VAN = p(-.285f, 1.06f, .315f, .10f, .34f, .94f, 0, -.94f, .34f, .16f, .02f, .05f, .14f, -.05f, -.14f, .20f, 0);

    /** The quartz knight: point ahead at the height of the belt; and his guard, the flat of the clear blade turned outward. */
    static final float[] POISED = p(-.300f, 1.10f, .330f, .10f, .40f, .91f, 0, -.91f, .40f, -.16f, .01f, .04f, .13f, .16f, -.14f, -.16f, 0),
        FLAT = p(-.235f, 1.13f, .475f, .46f, .87f, .18f, -.10f, -.15f, .98f, -.24f, -.01f, .05f, .14f, .17f, -.15f, -.16f, 0);
    /** The magma knight: heavy on his feet, blade ahead and up; and hunched behind it while his crust hardens. */
    static final float[] SMOULDER = p(-.310f, 1.08f, .345f, .06f, .56f, .83f, 0, -.83f, .56f, -.18f, .05f, .07f, .15f, .19f, -.16f, -.19f, 0),
        HUNCHED = p(-.225f, 1.08f, .490f, .50f, .845f, .19f, .10f, -.25f, .96f, -.22f, .06f, .10f, .16f, .20f, -.17f, -.20f, 0);
    static final float[] FLAT_FP = f(-.27f, -.175f, .50f, .62f, .76f, .20f, -.1f, -.17f, .98f);

    /** The cyborg: gone before the eye follows, low and with the blade drawn back; sagging while he cools down. */
    static final float[] DASH = p(-.360f, .985f, .060f, -.40f, -.20f, -.89f, -.5f, -.70f, .40f, -.34f, .36f, .15f, .13f, .30f, -.14f, -.32f, 0),
        SAGGING = p(-.350f, .900f, .230f, -.10f, -.74f, .66f, 0, -.66f, -.74f, -.04f, .24f, .06f, .15f, .10f, -.15f, -.08f, 0);
    static final float[] DASH_FP = f(-.31f, -.22f, .42f, -.72f, .22f, .62f, -.2f, -.95f, .1f);

    static {
        STANCE.put(Stance.SINGLE, POISED);
        STANCE.put(Stance.SWARM, OPEN);
        STANCE_FP.put(Stance.SINGLE, SLIM_FP);
        STANCE_FP.put(Stance.SWARM, OPEN_FP);
        STANCE.put(Stance.BASALT, SMOULDER);
        STANCE.put(Stance.FLOW, OPEN);
        STANCE_FP.put(Stance.BASALT, SLIM_FP);
        STANCE_FP.put(Stance.FLOW, OPEN_FP);
        STANCE.put(Stance.FACET, POISED);
        STANCE.put(Stance.LATTICE, OPEN);
        STANCE_FP.put(Stance.FACET, SLIM_FP);
        STANCE_FP.put(Stance.LATTICE, OPEN_FP);
        STANCE.put(Stance.RAMPART, OPEN);
        STANCE.put(Stance.VANGUARD, VAN);
        STANCE_FP.put(Stance.RAMPART, OPEN_FP);
        STANCE_FP.put(Stance.VANGUARD, SLIM_FP);
        STANCE.put(Stance.HEADSMAN, LOW);
        STANCE.put(Stance.REAVER, OPEN);
        STANCE_FP.put(Stance.HEADSMAN, LOW_FP);
        STANCE_FP.put(Stance.REAVER, OPEN_FP);
        STANCE.put(Stance.ROOF, p(-.20f, 1.30f, .33f, -.24f, .90f, -.36f, 0, .36f, .93f, -.36f, .02f, .09f, .15f, .24f, -.17f, -.26f, 1));
        STANCE.put(Stance.TAIL, p(-.25f, 1.00f, .20f, -.42f, -.16f, -.89f, -.35f, -.90f, .30f, -.80f, .10f, .15f, .15f, .34f, -.19f, -.35f, 1));
        STANCE.put(Stance.FALCON, p(-.29f, 1.64f, .20f, -.10f, .74f, -.66f, 0, .66f, .75f, -.34f, .02f, .06f, .13f, .24f, -.15f, -.24f, 0));
        STANCE.put(Stance.LONG_POINT, p(-.24f, 1.26f, .47f, .10f, .07f, .99f, 0, -1, .07f, -.44f, .06f, .10f, .13f, .32f, -.15f, -.32f, 0));
        STANCE_FP.put(Stance.ROOF, f(-.24f, -.205f, .47f, -.20f, .94f, .26f, 0, -.26f, .96f));
        STANCE_FP.put(Stance.TAIL, f(-.20f, -.215f, .47f, -.84f, .16f, .52f, -.2f, -.95f, -.1f));
        STANCE_FP.put(Stance.FALCON, f(-.28f, -.11f, .47f, .02f, .93f, .36f, 0, -.36f, .93f));
        STANCE_FP.put(Stance.LONG_POINT, f(-.26f, -.18f, .50f, .13f, .24f, .96f, 0, -.97f, .24f));
        STANCE.put(Stance.CHUDAN, p(-.02f, 1.05f, .36f, .02f, .44f, .90f, 0, -.9f, .44f, .14f, .03f, .07f, .12f, -.25f, -.10f, .22f, 1));
        STANCE.put(Stance.JODAN, p(-.04f, 1.77f, .30f, -.26f, .84f, -.47f, -.1f, .48f, .87f, -.34f, -.03f, .06f, .11f, .24f, -.13f, -.24f, 1));
        STANCE.put(Stance.KASUMI, p(-.20f, 1.49f, .39f, .26f, -.05f, .96f, .30f, .95f, 0, -.62f, .06f, .17f, .13f, .38f, -.17f, -.36f, 1));
        STANCE.put(Stance.WAKI, p(-.22f, .96f, .12f, -.30f, -.24f, -.92f, -.35f, -.90f, .30f, -.88f, .10f, .15f, .12f, .34f, -.17f, -.35f, 1));
        STANCE_FP.put(Stance.CHUDAN, f(-.125f, -.170f, .50f, .07f, .40f, .91f, 0, -.9f, .40f));
        STANCE_FP.put(Stance.JODAN, f(-.17f, -.10f, .47f, -.10f, .95f, .10f, 0, -.1f, 1));
        STANCE_FP.put(Stance.KASUMI, f(-.25f, -.115f, .47f, .30f, .10f, .94f, .10f, .98f, 0));
        STANCE_FP.put(Stance.WAKI, f(-.13f, -.205f, .48f, -.86f, .10f, .50f, -.2f, -.95f, -.1f));
        // The golem holds no sword. These are for the moment in which he has just taken a piece off or a sword in hand and still stands his own way.
        for (Stance fists : Stance.values()) {
            STANCE.putIfAbsent(fists, STANCE.get(Stance.CHUDAN));
            STANCE_FP.putIfAbsent(fists, STANCE_FP.get(Stance.CHUDAN));
        }

        // Most strokes are made in {@link Strokes}; these are set out key by key.
        cut(Cut.YOKO, k(.14f, -.22f, 1.20f, .22f, -.82f, .12f, -.55f, -.5f, 0, .85f, -.74f, .04f, .13f, .16f, .20f, -.18f, -.22f, 1), k(.24f, -.13f, 1.18f, .40f, -.62f, .05f, .78f, 0, 0, 0, -.28f, .08f, .15f, .17f, .02f, -.17f, .10f, 1),
            k(.30f, .02f, 1.17f, .47f, .12f, 0, .99f, 0, 0, 0, .10f, .11f, .16f, .17f, -.16f, -.16f, .28f, 1), k(.37f, .16f, 1.16f, .37f, .80f, -.03f, .60f, 0, 0, 0, .50f, .11f, .16f, .17f, -.22f, -.16f, .32f, 1), k(.55f, .19f, 1.14f, .28f, .93f, -.06f, .30f, 0, 0, 0, .64f, .10f, .15f, .17f, -.22f, -.16f, .32f, 1));
        // Out of the scabbard: the right hand alone, the left pulls the scabbard back.
        cut(Cut.IAI, k(.07f, .08f, 1.04f, .29f, .42f, -.34f, -.84f, .2f, .9f, 0, .40f, .12f, .15f, .13f, -.14f, -.11f, .14f, 0), k(.16f, .04f, 1.18f, .40f, .92f, -.06f, .38f, 0, 0, 0, .22f, .14f, .17f, .14f, -.30f, -.11f, .38f, 0),
            k(.22f, -.16f, 1.25f, .52f, -.02f, .04f, 1, 0, 0, 0, -.06f, .14f, .18f, .14f, -.36f, -.11f, .44f, 0), k(.30f, -.42f, 1.26f, .36f, -.86f, .08f, .50f, 0, 0, 0, -.42f, .10f, .17f, .14f, -.36f, -.11f, .44f, 0), k(.50f, -.44f, 1.24f, .30f, -.90f, .06f, .42f, 0, 0, 0, -.46f, .08f, .16f, .14f, -.34f, -.11f, .42f, 0),
            k(.64f, -.14f, 1.14f, .34f, -.30f, .40f, .86f, 0, -.9f, .4f, -.10f, .05f, .10f, .13f, -.28f, -.10f, .30f, .6f));
        // The deflected blade slides off, the sword whirls over the head and falls.
        cut(Cut.RIPOSTE, k(.05f, -.14f, 1.72f, .38f, .82f, .12f, -.55f, .3f, .3f, .9f, -.38f, -.04f, .09f, .15f, .22f, -.16f, -.24f, 1), k(.11f, -.15f, 1.74f, .36f, -.12f, .72f, -.68f, .2f, .6f, .75f, -.46f, -.05f, .06f, .13f, .10f, -.13f, -.14f, 1),
            k(.20f, -.05f, 1.52f, .43f, -.10f, .66f, .74f, 0, 0, 0, -.14f, .08f, .10f, .13f, -.16f, -.11f, .24f, 1), k(.27f, .07f, 1.16f, .44f, .36f, -.12f, .92f, 0, 0, 0, .26f, .22f, .16f, .13f, -.34f, -.10f, .44f, 1), k(.35f, .16f, .94f, .30f, .66f, -.64f, .38f, 0, 0, 0, .52f, .30f, .20f, .13f, -.38f, -.10f, .46f, 1), k(.50f, .15f, .94f, .28f, .64f, -.66f, .36f, 0, 0, 0, .50f, .27f, .19f, .13f, -.36f, -.10f, .44f, 1));
    }

    static {
        // Once round: wound up to the right, then the body turns (Motion.spin) and the outstretched blade goes with it.
        cut(Cut.WHIRL, k(.20f, -.22f, 1.18f, .22f, -.82f, .10f, -.55f, -.5f, 0, .85f, -.80f, .06f, .15f, .17f, .20f, -.19f, -.24f, 1), k(.38f, -.12f, 1.16f, .42f, -.58f, .02f, .81f, .8f, 0, .5f, -.30f, .10f, .17f, .17f, .10f, -.18f, -.02f, 1),
            k(.60f, -.06f, 1.14f, .45f, -.36f, -.02f, .93f, .93f, 0, .36f, -.12f, .12f, .18f, .16f, -.06f, -.17f, .12f, 1), k(.88f, .03f, 1.14f, .45f, .22f, -.02f, .97f, .97f, 0, -.22f, .12f, .12f, .17f, .16f, -.12f, -.16f, .22f, 1),
            k(1.02f, .16f, 1.15f, .36f, .82f, 0, .57f, .57f, 0, -.82f, .50f, .10f, .15f, .16f, -.18f, -.15f, .30f, 1), k(1.22f, .17f, 1.14f, .32f, .88f, -.04f, .46f, .5f, 0, -.88f, .54f, .09f, .14f, .16f, -.18f, -.15f, .30f, 1));
        // Hands over head, point down, then the whole man follows the sword into the ground.
        cut(Cut.SHATTER, k(.18f, 0, 1.30f, .48f, 0, -.98f, .18f, 1, 0, 0, 0, -.04f, .02f, .16f, .06f, -.16f, .02f, 1), k(.46f, 0, 1.60f, .54f, 0, -.99f, .10f, 1, 0, 0, 0, -.12f, 0, .16f, .08f, -.16f, -.02f, 1),
            k(.55f, 0, 1.61f, .54f, 0, -.99f, .10f, 1, 0, 0, 0, -.12f, 0, .16f, .08f, -.16f, -.02f, 1), k(.65f, 0, 1.10f, .47f, 0, -1, .02f, 1, 0, 0, 0, .28f, .24f, .18f, .20f, -.18f, -.24f, 1),
            k(1.15f, 0, 1.09f, .44f, 0, -1, .02f, 1, 0, 0, 0, .26f, .23f, .18f, .20f, -.18f, -.24f, 1), k(1.50f, 0, 1.20f, .40f, 0, -1, .02f, 1, 0, 0, 0, .02f, .05f, .17f, .06f, -.17f, .02f, 1));
        // Raised without haste, point down before the face, held there for a breath, then let into the ground. He bows over it until the ground opens, and rises again.
        cut(Cut.EXECUTION, k(.24f, -.10f, 1.22f, .44f, .22f, -.96f, .20f, 1, 0, 0, 0, -.02f, .01f, .15f, .05f, -.15f, .02f, 1), k(.52f, 0, 1.53f, .47f, 0, -.995f, .08f, 1, 0, 0, 0, -.07f, 0, .15f, .05f, -.15f, .01f, 1),
            k(.68f, 0, 1.56f, .47f, 0, -.995f, .08f, 1, 0, 0, 0, -.08f, 0, .15f, .05f, -.15f, .01f, 1), k(.80f, 0, 1.00f, .45f, 0, -1, .02f, 1, 0, 0, 0, .20f, .13f, .16f, .15f, -.16f, -.14f, 1),
            k(1.00f, 0, .99f, .44f, 0, -1, .02f, 1, 0, 0, 0, .22f, .15f, .16f, .15f, -.16f, -.14f, 1), k(1.62f, 0, .99f, .44f, 0, -1, .02f, 1, 0, 0, 0, .20f, .14f, .16f, .15f, -.16f, -.14f, 1),
            k(2.05f, 0, 1.13f, .42f, 0, -1, .03f, 1, 0, 0, 0, .01f, .03f, .15f, .06f, -.15f, .01f, 1), k(2.30f, -.12f, 1.12f, .40f, .25f, -.95f, .15f, 1, .2f, 0, 0, 0, .02f, .15f, .06f, -.15f, 0, 1));
        cut(Cut.BOSS, k(.14f, -.385f, .940f, .070f, -.500f, -.780f, .360f, -.6f, .5f, .5f, .34f, -.02f, .06f, .15f, -.08f, -.15f, .12f, 0), k(.29f, -.390f, .960f, .020f, -.480f, -.780f, .400f, -.6f, .5f, .5f, -.42f, .18f, .11f, .15f, .30f, -.15f, -.18f, 0),
            k(.42f, -.390f, .960f, .030f, -.480f, -.780f, .400f, -.6f, .5f, .5f, -.40f, .17f, .11f, .15f, .30f, -.15f, -.18f, 0), k(.78f, -.385f, .935f, .140f, -.510f, -.790f, .340f, -.62f, .6f, .5f, 0, .01f, .03f, .15f, .08f, -.15f, 0, 0));
        // The hilt comes up beside the helmet, the point goes down over the rim.
        cut(Cut.OVER_RIM, k(.10f, -.330f, 1.44f, .160f, .16f, -.10f, .98f, .1f, .99f, .1f, -.16f, 0, .05f, .14f, .14f, -.14f, -.16f, 0), k(.24f, -.230f, 1.50f, .500f, .16f, -.26f, .95f, .1f, .96f, .26f, .16f, .12f, .07f, .14f, .16f, -.14f, -.18f, 0),
            k(.33f, -.230f, 1.50f, .500f, .16f, -.26f, .95f, .1f, .96f, .26f, .15f, .12f, .07f, .14f, .16f, -.14f, -.18f, 0), k(.62f, -.330f, 1.30f, .200f, 0, .20f, .98f, 0, .98f, -.2f, 0, .02f, .05f, .14f, .14f, -.14f, -.16f, 0));
        // The shield lifted before him, a breath, and the whole man goes down with it; he stays there while the crystals come.
        cut(Cut.BASTION, k(.20f, -.385f, .950f, .110f, -.500f, -.790f, .350f, -.62f, .6f, .5f, -.10f, -.02f, .01f, .15f, .06f, -.15f, .02f, 0), k(.46f, -.390f, .980f, .060f, -.500f, -.780f, .370f, -.62f, .6f, .5f, -.14f, -.07f, 0, .15f, .08f, -.15f, 0, 0),
            k(.57f, -.390f, .980f, .060f, -.500f, -.780f, .370f, -.62f, .6f, .5f, -.14f, -.07f, 0, .15f, .08f, -.15f, 0, 0), k(.70f, -.400f, .900f, -.020f, -.520f, -.640f, -.200f, -.62f, .6f, .5f, -.34f, .30f, .20f, .15f, .26f, -.16f, -.22f, 0),
            k(1.15f, -.400f, .900f, -.010f, -.520f, -.660f, -.150f, -.62f, .6f, .5f, -.32f, .28f, .19f, .15f, .26f, -.16f, -.22f, 0), k(1.60f, -.385f, .930f, .150f, -.520f, -.800f, .300f, -.62f, .6f, .5f, 0, 0, .02f, .15f, .06f, -.15f, .02f, 0));
        // The blade upright before the visor like a tuning fork, a breath of stillness, one short stroke downward, and it rings.
        cut(Cut.RESONANCE, k(.20f, -.300f, 1.10f, .400f, -.10f, .80f, .59f, 0, -.59f, .80f, -.08f, -.01f, .01f, .14f, .05f, -.14f, .01f, 0), k(.44f, -.170f, 1.30f, .455f, .03f, .998f, .03f, 0, -.03f, 1, -.02f, -.04f, 0, .14f, .03f, -.14f, .02f, 0),
            k(.72f, -.165f, 1.33f, .455f, .03f, .998f, .02f, 0, -.02f, 1, 0, -.05f, 0, .14f, .03f, -.14f, .02f, 0), k(.80f, -.170f, 1.21f, .465f, .03f, .998f, .05f, 0, -.05f, 1, 0, .02f, .03f, .14f, .04f, -.14f, .01f, 0),
            k(1.30f, -.170f, 1.22f, .460f, .03f, .998f, .05f, 0, -.05f, 1, 0, .01f, .02f, .14f, .04f, -.14f, .01f, 0), k(1.72f, -.330f, 1.00f, .300f, -.30f, .10f, .95f, -.2f, -.97f, .1f, .04f, -.01f, .01f, .15f, .04f, -.15f, .02f, 0));
        // The sword turned over and held up in both hands, then he goes down with it, and stays down while the ground comes up.
        like(Cut.ERUPTION, Cut.EXECUTION, 1, 1.35f);
        like(Cut.FLICK, Cut.YOKO, .5f, .6f);
        // Down to the left hip, a breath; one cut that nobody sees; the blade stays where it ended while the others are cut; then it is brought home without haste.
        cut(Cut.ZERO_HOUR, k(.20f, -.02f, 1.05f, .33f, .46f, -.34f, -.82f, .2f, .9f, 0, .34f, .12f, .14f, .14f, -.14f, -.13f, .16f, 0), k(.44f, -.02f, 1.03f, .33f, .46f, -.34f, -.82f, .2f, .9f, 0, .40f, .15f, .17f, .14f, -.15f, -.13f, .18f, 0),
            k(.50f, -.10f, 1.18f, .46f, .50f, -.02f, .86f, 0, 0, 0, .10f, .14f, .17f, .14f, -.22f, -.13f, .28f, 0), k(.55f, -.38f, 1.24f, .38f, -.80f, .06f, .60f, 0, 0, 0, -.36f, .11f, .17f, .14f, -.30f, -.13f, .38f, 0),
            k(.66f, -.42f, 1.24f, .28f, -.92f, .05f, .38f, 0, 0, 0, -.42f, .10f, .17f, .14f, -.32f, -.13f, .40f, 0), k(1.62f, -.42f, 1.23f, .28f, -.92f, .04f, .38f, 0, 0, 0, -.42f, .10f, .17f, .14f, -.32f, -.13f, .40f, 0),
            k(1.92f, -.20f, 1.18f, .45f, .10f, .30f, .95f, 0, -.95f, .30f, -.04f, .05f, .10f, .14f, -.14f, -.13f, .20f, 0), k(2.28f, -.02f, 1.05f, .33f, .46f, -.34f, -.82f, .2f, .9f, 0, .30f, .06f, .06f, .14f, -.04f, -.13f, .06f, 0),
            k(2.50f, -.02f, 1.05f, .33f, .46f, -.34f, -.82f, .2f, .9f, 0, .28f, .05f, .05f, .14f, -.03f, -.13f, .05f, 0), k(2.88f, -.30f, .95f, .30f, .30f, -.40f, .85f, .3f, .69f, .38f, 0, 0, .02f, .15f, .06f, -.15f, -.02f, 0));
        cut(Cut.PLUNGE, k(.10f, -.26f, 1.66f, .22f, -.10f, .60f, -.79f, 0, .79f, .60f, -.36f, -.02f, .04f, .14f, .20f, -.15f, -.20f, 0), k(.24f, -.20f, 1.72f, .30f, -.04f, .70f, -.71f, 0, .71f, .70f, -.30f, -.04f, .04f, .14f, .22f, -.15f, -.22f, 0),
            k(.31f, -.12f, 1.10f, .50f, .03f, -.34f, .94f, 0, -.94f, -.34f, .06f, .36f, .28f, .15f, .34f, -.15f, -.36f, 0), k(.60f, -.12f, 1.06f, .48f, .03f, -.36f, .93f, 0, -.93f, -.36f, .06f, .34f, .29f, .15f, .34f, -.15f, -.36f, 0), k(.88f, -.20f, 1.18f, .42f, .06f, .10f, .99f, 0, -1, .1f, -.20f, .10f, .12f, .14f, .28f, -.15f, -.28f, 0));
        cut(Cut.JUDGEMENT, k(.18f, -.24f, 1.50f, .34f, .04f, .98f, .14f, 0, -.14f, .98f, -.16f, -.04f, .02f, .12f, .08f, -.13f, -.10f, 0), k(.36f, -.19f, 1.84f, .22f, .03f, 1, .02f, 0, 0, 1, -.12f, -.12f, 0, .12f, .08f, -.13f, -.12f, 0),
            k(.58f, -.19f, 1.86f, .20f, .02f, .97f, -.22f, 0, .22f, .97f, -.14f, -.13f, 0, .12f, .08f, -.13f, -.12f, 0), k(.66f, -.14f, 1.50f, .46f, .03f, .60f, .80f, 0, -.8f, .6f, -.04f, .06f, .08f, .13f, .20f, -.13f, -.24f, 0),
            k(.74f, -.10f, 1.02f, .48f, .05f, -.42f, .91f, 0, -.9f, -.42f, .10f, .30f, .20f, .14f, .30f, -.14f, -.36f, 0), k(1.05f, -.10f, 1.02f, .47f, .05f, -.42f, .91f, 0, -.9f, -.42f, .10f, .28f, .20f, .14f, .30f, -.14f, -.36f, 0), k(1.38f, -.22f, 1.16f, .40f, .08f, .20f, .97f, 0, -.97f, .2f, -.20f, .06f, .08f, .14f, .24f, -.14f, -.24f, 0));
    }

    /** A stroke along the lines of another, at another pace, with the body put into it more or less. */
    private static void like(Cut cut, Cut model, float pace, float body) {
        Key[] from = CUTS.get(model), to = new Key[from.length];
        for (int i = 0; i < from.length; i++) {
            float[] p = from[i].p.clone();
            for (int j = 9; j < 16; j++) p[j] *= j == 12 || j == 14 ? 1 : body;
            p[9] = Math.max(-.85f, Math.min(.85f, p[9]));
            p[11] = Math.min(p[11], .24f);
            p[17] = p[9] * .5f;
            to[i] = new Key(from[i].t * pace, p);
        }
        CUTS.put(cut, to);
    }

    private Poses() {}

    private static float[] p(float... v) {
        if (v.length != 17) throw new IllegalArgumentException("pose of " + v.length);
        v = java.util.Arrays.copyOf(v, N);
        v[17] = v[9] * .5f;
        return v;
    }

    private static float[] f(float... v) { return v; }

    private static Key k(float t, float... v) { return new Key(t, p(v)); }

    /** Stores a stroke; where a key leaves the edge open, it faces the way the blade is travelling. */
    private static void cut(Cut cut, Key... keys) {
        for (int i = 1; i < keys.length; i++) {
            float[] v = keys[i].p;
            if (v[6] != 0 || v[7] != 0 || v[8] != 0) continue;
            float[] a = keys[i - 1].p, b = i + 1 < keys.length ? keys[i + 1].p : v;
            Vector3f d = new Vector3f(b[3] - a[3], b[4] - a[4], b[5] - a[5]);
            // after the stroke the edge stays where it was
            if (d.lengthSquared() < .08f) d.set(a[6], a[7], a[8]);
            d.normalize();
            v[6] = d.x;
            v[7] = d.y;
            v[8] = d.z;
        }
        CUTS.put(cut, keys);
    }

    private static final float[] TAPS = {-1.8f, -.9f, 0, .9f, 1.8f}, WEIGHTS = {.08f, .24f, .36f, .24f, .08f};

    /**
     * The same, as a body does it: no part stops dead at a key, and they do not all move at once. The feet and hips go first, then the trunk, then the hands, and the blade is drawn along behind them.
     */
    static float[] flow(Cut cut, float t, float[] out) {
        float pace = Math.max(.6f, Math.min(1.5f, cut.total / 14f)), wide = .015f * pace;
        float[] p = new float[N];
        java.util.Arrays.fill(out, 0);
        for (int part = 0; part < 4; part++) {
            float early = (part == 0 ? .036f : part == 1 ? .016f : part == 2 ? 0 : -.008f) * pace;
            for (int k = 0; k < TAPS.length; k++) {
                at(cut, t + early + TAPS[k] * wide, p);
                for (int j = 0; j < N; j++) if (part == (j < 3 || j == 16 ? 2 : j < 9 ? 3 : j < 11 || j == 20 ? 1 : 0)) out[j] += p[j] * WEIGHTS[k];
            }
        }
        return out;
    }

    /** The body t seconds into a stroke: a smooth curve through its keys. */
    static float[] at(Cut cut, float t, float[] out) {
        if (Strokes.has(cut)) return Strokes.at(cut, t, out);
        Key[] k = CUTS.get(cut);
        if (k == null) return copy(STANCE.get(Stance.CHUDAN), out);      // no stroke of a sword
        int n = k.length;
        if (t <= k[0].t) return copy(k[0].p, out);
        if (t >= k[n - 1].t) return copy(k[n - 1].p, out);
        int i = 0;
        while (t > k[i + 1].t) i++;
        Key a = k[i], b = k[i + 1], z = k[Math.max(i - 1, 0)], c = k[Math.min(i + 2, n - 1)];
        float h = b.t - a.t, s = (t - a.t) / h, s2 = s * s, s3 = s2 * s;
        for (int j = 0; j < N; j++) {
            float ma = i == 0 ? 0 : (b.p[j] - z.p[j]) / (b.t - z.t) * h, mb = i + 2 >= n ? 0 : (c.p[j] - a.p[j]) / (c.t - a.t) * h, d = b.p[j] - a.p[j];
            // no swinging past a key where the movement turns
            if (ma * d <= 0) ma = 0;
            if (mb * d <= 0) mb = 0;
            out[j] = (2 * s3 - 3 * s2 + 1) * a.p[j] + (s3 - 2 * s2 + s) * ma + (3 * s2 - 2 * s3) * b.p[j] + (s3 - s2) * mb;
        }
        return out;
    }

    /** What the eyes see of a stroke, t seconds into it. */
    static float[] eyes(Cut cut, float t, float[] p, float[] out) {
        if (!Strokes.has(cut)) return seen(p, out);
        float wide = .012f * Math.max(.6f, Math.min(1.5f, cut.total / 14f));
        float[] q = new float[9];
        java.util.Arrays.fill(out, 0);
        for (int k = 0; k < TAPS.length; k++) {
            Strokes.seen(cut, t + TAPS[k] * wide, q);
            for (int j = 0; j < 9; j++) out[j] += q[j] * WEIGHTS[k];
        }
        return out;
    }

    /** What the eyes see of a stroke: the same movement, raised and drawn together so that it stays in view. */
    static float[] seen(float[] p, float[] out) {
        out[0] = p[0] * .95f;
        out[1] = (p[1] - 1.62f) * .46f + .06f;
        out[2] = p[2] * .60f + .27f;
        System.arraycopy(p, 3, out, 3, 6);
        out[4] += .16f;     // seen from behind the hilt, a level blade would hide behind the fists
        return out;
    }

    static float[] copy(float[] from, float[] to) {
        System.arraycopy(from, 0, to, 0, from.length);
        return to;
    }
}
