package dev.hyperarmor.client;

import dev.hyperarmor.combat.Cut;
import java.util.EnumMap;
import java.util.Map;
import org.joml.Vector3f;

/**
 * The strokes of the eight suits, made the way a body makes them. A cut is a swing in a plane: the hands go round the shoulders on an arc, the blade hangs back behind them until late and then whips through,
 * so that it is fastest where it meets its target, and its edge always lies in the plane. The hips are ahead of the shoulders, the foot is down a moment before the blade arrives.
 * How much each part does and when is taken from recorded people (scripts/swings.py): with both hands the hips go round 70 to 115 degrees, the chest 120 to 150, and the hands only 20 to 60 beyond it;
 * the hips are fastest 130 ms before the hands, the chest 50 ms.
 * Each suit has its own hand in this: how long it gathers, how hard it stops, how far the weight carries it on, and what the free arm does.
 */
final class Strokes {
    /**
     * @param load when the sword is all the way back, as a share of the time to the blow
     * @param after seconds from the blow to the end of the swing
     * @param over how far the weight carries it past the end, as a share of the way
     * @param drift how far it comes back towards the guard by itself before the stroke is over
     * @param whip how long the wrist holds the blade back, as a share of the way down
     * @param creep how much the sword still draws back while it waits
     * @param rise how much of the bent knees he has straightened again at the end
     * @param roll how the bearer's own view leans with it, degrees; bite: how long the blade sticks in what it hits, seconds
     * @param whole how much of the work the hips and the trunk do; 1 as people swing something heavy with both hands
     */
    record Hand(float load, float after, float over, float drift, float whip, float creep, float rise, float roll, float bite, float whole, Vector3f back, Vector3f out) {}

    private static Vector3f v(float x, float y, float z) { return new Vector3f(x, y, z); }

    // The free arm, from the left shoulder: while the sword goes back, and when it has struck.
    static final Hand
        /** Clean and upright; it stops dead where it should, and he stays there: zanshin. */
        SAMURAI = new Hand(.44f, .10f, .025f, .04f, .40f, .06f, .35f, 1.0f, .070f, .80f, null, null),
        /** The sword leads and the man follows: long gathering, a blow that has to be caught again. */
        KNIGHT = new Hand(.60f, .20f, .12f, .10f, .55f, .10f, .55f, 1.9f, .125f, 1, null, null),
        /** Never quite still: every cut runs into the next, the open hand balances it. */
        PALADIN = new Hand(.44f, .12f, .05f, .16f, .30f, .02f, .70f, .9f, .055f, .70f, v(.19f, -.12f, .30f), v(.30f, -.20f, -.20f)),
        /** Unhurried. The blade is let fall, not thrown; the free hand hangs. */
        DREAD = new Hand(.66f, .19f, 0, .11f, .50f, .12f, .20f, 1.3f, .110f, .85f, v(.13f, -.46f, .12f), v(.17f, -.45f, -.03f)),
        /** Small, from behind the shield. */
        WARDEN = new Hand(.48f, .12f, .03f, .14f, .35f, .04f, .60f, .9f, .070f, .50f, null, null),
        /** A fencer: hardly any preparation, a flick, and back on guard; the left hand rests in the small of the back. */
        PRISM = new Hand(.52f, .08f, .02f, .30f, .55f, .02f, .80f, .5f, .050f, .42f, v(.015f, -.37f, -.235f), v(.03f, -.36f, -.245f)),
        /** Everything into every blow, and then he has to find his feet again. */
        CALDERA = new Hand(.64f, .17f, .16f, .12f, .50f, .14f, .45f, 2.0f, .130f, 1.1f, v(.19f, -.27f, .30f), v(.27f, -.42f, .04f)),
        /** Nothing, then all of it at once, and it stops as if it had been switched off. */
        ZERO = new Hand(.52f, .085f, .012f, .06f, .62f, 0, .10f, .8f, .045f, .70f, v(.10f, -.40f, .06f), v(.11f, -.41f, -.05f));

    /** A number over time through points, never swinging past one. */
    static final class Track {
        final float[] t, x, m;

        Track(float... tx) {
            int n = tx.length / 2;
            t = new float[n];
            x = new float[n];
            m = new float[n];
            for (int i = 0; i < n; i++) {
                t[i] = tx[2 * i];
                x[i] = tx[2 * i + 1];
            }
            for (int i = 1; i < n - 1; i++) {
                float a = (x[i] - x[i - 1]) / (t[i] - t[i - 1]), b = (x[i + 1] - x[i]) / (t[i + 1] - t[i]);
                if (a * b > 0) m[i] = 2 * a * b / (a + b);
            }
        }

        float at(float s) {
            int n = t.length, i = 0;
            if (s <= t[0]) return x[0];
            if (s >= t[n - 1]) return x[n - 1];
            while (s > t[i + 1]) i++;
            float h = t[i + 1] - t[i], u = (s - t[i]) / h, u2 = u * u, u3 = u2 * u;
            return (2 * u3 - 3 * u2 + 1) * x[i] + (u3 - 2 * u2 + u) * h * m[i] + (3 * u2 - 2 * u3) * x[i + 1] + (u3 - u2) * h * m[i + 1];
        }
    }

    private static final class Stroke {
        Hand hand;
        /** Of a cut: the way it comes from, the middle its hands go round, and how wide. Of a thrust: from, to, and the point. */
        Vector3f from, middle, start, end, way0, way1;
        float across, ahead, view;
        float[] both = {1};
        Track arc, blade, turn, lean, sink, step, free, hips, left, on, bend;
        float[] feet;
        float hit;
        /** Which way the view leans with it: to the side, and down. */
        float tips, nods;
        boolean one;
    }

    private static final Map<Cut, Stroke> ALL = new EnumMap<>(Cut.class);

    static boolean has(Cut cut) { return ALL.containsKey(cut); }

    static Hand hand(Cut cut) {
        Stroke s = ALL.get(cut);
        return s != null ? s.hand : switch (cut) {
            case IAI, RIPOSTE -> SAMURAI;
            case WHIRL, SHATTER, JOLT, JOLT_BACK, POUND, HOOK, HOOK_BACK, CLAP, QUAKE -> KNIGHT;
            case PLUNGE, JUDGEMENT -> PALADIN;
            case EXECUTION -> DREAD;
            case BOSS, OVER_RIM, BASTION -> WARDEN;
            case RESONANCE -> PRISM;
            case ERUPTION -> CALDERA;
            default -> ZERO;
        };
    }

    private static final float DEG = (float) Math.PI / 180;

    /** The times all of a stroke hangs on: set off, blow, end of the swing, at rest, over. */
    private static float[] times(Cut cut, Hand h) {
        float hit = cut.hit / 20f, all = cut.total / 20f, end = Math.min(hit + h.after, all - .06f), rest = Math.min(end + .08f + h.over * 1.2f, all - .02f);
        return new float[] {hit * h.load, hit, end, rest, Math.max(all, rest + .01f)};
    }

    private static void body(Stroke s, float[] t, float turn0, float turn1, float lean0, float lean1, float sink, float... feet) {
        Hand h = s.hand;
        float go = t[0], hit = t[1], end = t[2], rest = t[3], all = t[4], way = turn1 - turn0, lead = (hit - go) * .22f;
        s.hit = hit;
        // the hips drive it and are there first, the trunk most of the way before the blade arrives
        float w = h.whole, hip0 = turn0 * .64f, hip1 = turn1 * .66f, hips = hip1 - hip0, wind = Math.max(go - lead * 1.7f, .03f);
        s.hips = new Track(0, hip0 * .7f, wind, hip0, hit - (hit - wind) * .22f, hip0 + hips * .80f, hit + .03f, hip1, all, hip1 - hips * h.drift);
        s.turn = new Track(0, turn0 * .72f, go - lead, turn0, hit, turn0 + way * .70f, end, turn1 + way * h.over * .4f, rest, turn1, all, turn1 - way * h.drift);
        // the weight goes back over the rear leg, then into the front one, a little ahead of the blow
        float back = Math.signum(turn0) * Math.min(Math.abs(turn0), 1) * w;
        s.on = new Track(0, 0, wind, -.075f * w, hit, .070f * w, end, .085f * w, all + .02f, .085f * w * (1 - h.rise * .7f));
        s.left = new Track(0, 0, wind, .045f * back, hit, -.030f * back, end, -.045f * back, all + .02f, -.045f * back * (1 - h.rise * .7f));
        float tilt = s.from == null ? 0 : s.from.x * w;     // away from the blade as it is raised, over the front leg as it falls
        s.bend = new Track(0, 0, go, tilt * .13f, hit, -tilt * .09f, end + .02f, -tilt * .17f, all + .02f, -tilt * .17f * (1 - h.rise * .7f));
        s.lean = new Track(0, lean0 * .5f, go, lean0, hit, lean0 + (lean1 - lean0) * .60f, end + .02f, lean1 * (1 + h.over), rest + .02f, lean1 * .92f, all + .02f, lean1 * (1 - h.rise * .6f));
        s.sink = new Track(0, .03f, go, .045f, hit + .015f, sink, end + .03f, sink * .96f, all + .03f, sink * (1 - h.rise * .6f));
        // foot, then blade
        s.step = new Track(go * .55f, 0, Math.max(hit - .03f, go * .55f + .08f), 1);
        s.free = new Track(0, 0, go, 0, hit + .02f, .85f, end + .04f, 1, all + .04f, 1 - h.drift);
        s.feet = feet;
    }

    /**
     * A cut. The clock says where it comes from, in degrees: 0 from above, 90 from the wearer's right, 180 from below, 270 from his left.
     * @param reach how far the hands go from the middle, to the side and ahead; hands and blade in degrees from straight ahead, back and at the end
     */
    private static void cut(Cut cut, Hand h, boolean two, float clock, Vector3f middle, float across, float ahead, float hands0, float blade0, float hands1, float blade1,
                            float turn0, float turn1, float lean0, float lean1, float sink, float... feet) {
        Stroke s = new Stroke();
        s.hand = h;
        s.one = !two;
        s.both[0] = two ? 1 : 0;
        s.from = new Vector3f(-(float) Math.sin(clock * DEG), (float) Math.cos(clock * DEG), 0);
        s.middle = middle;
        s.across = across;
        s.ahead = ahead;
        // the hands stay before the chest, and the chest goes round: the more level the cut, the wider the arc
        float w = h.whole, level = Math.abs(s.from.x) * Math.min(w, 1), lag = Math.min(blade0 - hands0, 46), past = Math.min(hands1 - blade1, 28);
        s.view = across;
        s.across = across + (.46f - across) * level;
        s.ahead = ahead + (.37f - ahead) * level;
        // one arm alone does not get as far round on the other side, across its own chest
        boolean ends = !two && s.from.x < 0, starts = !two && s.from.x > 0;
        hands0 = Math.min(hands0 + (starts ? 8 : 32) * level, starts ? 76 : 98);
        hands1 = Math.max(hands1 - (ends ? 0 : 26) * level, ends ? -62 : -88);
        if (ends) past = Math.min(past, 16);
        if (starts) lag = Math.min(lag, 40);
        blade0 += (hands0 + lag - blade0) * level;
        blade1 += (hands1 - past - blade1) * level;
        float much = 1 + .55f * w + (two ? 0 : .55f * w * Math.abs(s.from.x)), plumb = Math.max(0, .5f - Math.abs(s.from.x)) * .36f * w;
        turn0 = Math.max(-1.25f, Math.min(1.25f, turn0 * much - plumb));
        turn1 = Math.max(-1.10f, Math.min(1.10f, turn1 * much + plumb * .8f));
        float[] t = times(cut, h);
        float go = t[0], hit = t[1], end = t[2], rest = t[3], all = t[4], way = hands1 - hands0, wide = blade1 - blade0;
        s.arc = new Track(0, hands0 + way * .10f, go * .5f, hands0, go, hands0 - way * h.creep * .5f, hit, hands0 + way * .60f, end, hands1 + way * h.over, rest, hands1, all, hands1 - way * h.drift);
        // held back by the wrist until the hands are well on their way, a little short of straight ahead when it bites, and it goes on turning after the hands have stopped
        float late = go + (hit - go) * h.whip;
        s.blade = new Track(0, blade0 * .80f, go, blade0, late, blade0 + wide * (.06f + .06f * h.whip), hit, 9, end + .015f, blade1 + wide * h.over * 1.2f, rest + .02f, blade1, all + .02f, blade1 - wide * h.drift);
        body(s, t, turn0, turn1, lean0, lean1, sink, feet);
        s.tips = s.from.x;
        s.nods = s.from.y;
        ALL.put(cut, s);
    }

    /** A thrust: drawn back in line, the body behind the point, the fist turning over on the way, and out again at once. */
    private static void thrust(Cut cut, Hand h, boolean two, Vector3f start, Vector3f end, Vector3f way0, Vector3f way1, float turn0, float turn1, float lean1, float sink, float... feet) {
        Stroke s = new Stroke();
        s.hand = h;
        s.one = !two;
        s.both[0] = two ? 1 : 0;
        s.start = start;
        s.end = end;
        s.way0 = way0.normalize();
        s.way1 = way1.normalize();
        float[] t = times(cut, h);
        float go = t[0], hit = t[1], all = t[4], out = Math.min(hit + .05f + h.bite * .4f, all - .10f);
        s.arc = new Track(0, .12f, go, -h.creep, hit, .97f, out, 1, Math.max(all - .03f, out + .06f), .36f - h.over);
        s.blade = new Track(0, 0, go + (hit - go) * .15f, 0, hit, 1, out, 1, all, .5f);
        body(s, t, turn0 * (1 + .4f * h.whole), turn1 * (1 + .4f * h.whole), -.02f, lean1, sink, feet);
        s.nods = .25f;
        ALL.put(cut, s);
    }

    static {
        // Samurai, both hands. Feet: left x, z, right x, z, before and after; the right foot stamps forward, then the left passes, then all of it goes into the point.
        cut(Cut.KESA, SAMURAI, true, 36, v(-0.010f, 1.290f, 0.160f), .36f, .34f, 76, 142, -66, -58, -.52f, .46f, -.04f, .18f, .14f, .13f, .08f, -.13f, -.18f, .13f, -.31f, -.10f, .39f);
        cut(Cut.GYAKU_KESA, SAMURAI, true, 222, v(-0.020f, 1.270f, 0.170f), .33f, .33f, 66, 112, -62, -70, .52f, -.44f, .14f, .00f, .10f, .13f, -.24f, -.10f, .36f, .12f, .34f, -.14f, -.28f);
        cut(Cut.SHOMEN, SAMURAI, true, 0, v(-.02f, 1.40f, .15f), .43f, .38f, 78, 138, -66, -20, -.06f, .08f, -.10f, .26f, .18f, .12f, .10f, -.12f, -.14f, .13f, -.34f, -.10f, .42f);
        cut(Cut.YOKO, SAMURAI, true, 84, v(-.02f, 1.18f, .16f), .27f, .32f, 66, 122, -52, -66, -.72f, .58f, .02f, .10f, .16f, .16f, .20f, -.18f, -.22f, .17f, -.22f, -.16f, .33f);
        cut(Cut.YOKO_BACK, SAMURAI, true, 276, v(-.03f, 1.19f, .16f), .27f, .32f, 60, 104, -62, -74, .66f, -.58f, .04f, .07f, .14f, .17f, -.18f, -.16f, .28f, .16f, .31f, -.17f, -.24f);
        cut(Cut.KIRIAGE, SAMURAI, true, 142, v(-.03f, 1.24f, .13f), .37f, .34f, 62, 122, -68, -84, -.76f, .48f, .16f, -.04f, .17f, .13f, .30f, -.17f, -.30f, .12f, -.20f, -.11f, .34f);
        thrust(Cut.TSUKI, SAMURAI, true, v(-.13f, 1.14f, .27f), v(-.02f, 1.31f, .585f), v(.10f, .10f, .99f), v(.02f, .08f, .99f), -.58f, .34f, .20f, .16f, .13f, -.10f, -.14f, -.08f, .13f, -.40f, -.10f, .47f);

        // Crystal knight: from far behind, off the back foot, and the great blade drags him after it.
        cut(Cut.WRATH, KNIGHT, true, 44, v(-0.040f, 1.270f, 0.220f), .37f, .34f, 84, 158, -72, -74, -.80f, .66f, -.14f, .32f, .22f, .16f, .30f, -.19f, -.32f, .18f, -.34f, -.13f, .44f);
        cut(Cut.ATHWART, KNIGHT, true, 262, v(-0.060f, 1.200f, 0.280f), .27f, .32f, 58, 116, -68, -92, .78f, -.72f, .12f, .14f, .20f, .18f, -.30f, -.16f, .40f, .18f, .40f, -.18f, -.30f);
        cut(Cut.CRUSHER, KNIGHT, true, 4, v(-0.030f, 1.380f, 0.290f), .44f, .38f, 92, 142, -60, -14, -.16f, .10f, -.20f, 0.3f, .24f, .16f, .32f, -.18f, -.24f, .18f, -.34f, -.14f, .46f);
        cut(Cut.SWEEP, KNIGHT, true, 100, v(-0.040f, 1.170f, 0.270f), .28f, .33f, 68, 140, -56, -88, -.85f, .74f, .06f, .16f, .22f, .18f, .32f, -.20f, -.34f, .20f, -.24f, -.18f, .38f);
        cut(Cut.SWEEP_BACK, KNIGHT, true, 280, v(-0.050f, 1.180f, 0.240f), .27f, .33f, 58, 118, -70, -94, .80f, -.76f, .10f, .12f, .20f, .20f, -.24f, -.18f, .36f, .18f, .34f, -.19f, -.32f);

        // Gold paladin, one hand: quick figures of eight on light feet, then the long reach.
        cut(Cut.FALLING, PALADIN, false, 32, v(-0.220f, 1.330f, 0.190f), .34f, .39f, 74, 128, -54, -76, -.44f, .30f, -.05f, .10f, .07f, .13f, .20f, -.15f, -.20f, .14f, .26f, -.14f, -.12f);
        cut(Cut.RETURNING, PALADIN, false, 236, v(-0.210f, 1.280f, 0.270f), .27f, .35f, 46, 98, -60, -70, .28f, -.42f, .08f, -.04f, .05f, .14f, .26f, -.14f, -.12f, .13f, .20f, -.15f, -.24f);
        thrust(Cut.THRUST, PALADIN, false, v(-0.340f, 1.240f, 0.410f), v(-.17f, 1.34f, .56f), v(.14f, .16f, .97f), v(.05f, .02f, 1), -.46f, -.02f, .10f, .08f, .13f, .24f, -.15f, -.24f, .13f, .38f, -.15f, -.26f);
        thrust(Cut.LUNGE, PALADIN, false, v(-0.390f, 1.300f, 0.310f), v(-.14f, 1.37f, .60f), v(.12f, .10f, .98f), v(.03f, -.02f, 1), -.50f, -.22f, .26f, .23f, .13f, .20f, -.15f, -.24f, .14f, .58f, -.17f, -.40f);
        cut(Cut.ANSWER, PALADIN, false, 58, v(-0.210f, 1.320f, 0.190f), .33f, .39f, 82, 148, -52, -70, -.50f, .44f, -.06f, .20f, .14f, .15f, .20f, -.16f, -.20f, .15f, -.24f, -.13f, .38f);

        // Black knight: upright, no step wasted. The blade is brought up and let go.
        cut(Cut.REAP, DREAD, false, 152, v(-.24f, 1.20f, .20f), .33f, .34f, 44, 78, -78, -96, -.36f, .24f, .03f, -.05f, .05f, .15f, .10f, -.16f, -.10f, .14f, -.06f, -.13f, .24f);
        cut(Cut.BACKHAND, DREAD, false, 268, v(-.19f, 1.22f, .21f), .27f, .34f, 48, 100, -76, -88, .40f, -.40f, 0, .02f, .06f, .14f, -.06f, -.13f, .24f, .15f, .22f, -.15f, -.10f);
        cut(Cut.DOOM, DREAD, true, 6, v(-.06f, 1.38f, .20f), .41f, .37f, 86, 150, -70, -30, -.12f, .06f, -.09f, .20f, .15f, .15f, .14f, -.14f, -.10f, .15f, -.14f, -.13f, .28f);
        cut(Cut.DRAG, DREAD, false, 112, v(-.22f, 1.16f, .20f), .30f, .35f, 62, 116, -50, -104, -.50f, .40f, .02f, .05f, .09f, .16f, .12f, -.16f, -.12f, .16f, -.12f, -.15f, .22f);
        cut(Cut.DRAG_BACK, DREAD, false, 256, v(-.20f, 1.19f, .21f), .27f, .34f, 48, 108, -78, -104, .42f, -.46f, .04f, .02f, .08f, .16f, -.12f, -.15f, .22f, .16f, .20f, -.16f, -.14f);
        cut(Cut.CARVE, DREAD, false, 140, v(-.23f, 1.19f, .20f), .35f, .36f, 58, 110, -80, -112, -.62f, .44f, .06f, -.06f, .10f, .16f, .20f, -.17f, -.14f, .15f, -.12f, -.14f, .28f);

        // Emerald knight: past the shield's edge, the left foot always in front.
        cut(Cut.HEW, WARDEN, false, 138, v(-0.350f, 1.170f, 0.220f), .30f, .35f, 48, 96, -66, -74, -.14f, .20f, .06f, 0, .08f, .15f, .14f, -.15f, -.14f, .15f, .22f, -.14f, -.04f);
        thrust(Cut.JAB, WARDEN, false, v(-.40f, 1.06f, .12f), v(-.27f, 1.24f, .54f), v(.10f, .12f, .98f), v(.08f, .03f, 1), -.30f, .16f, .14f, .10f, .15f, .18f, -.15f, -.16f, .15f, .36f, -.15f, -.18f);
        cut(Cut.FLANK, WARDEN, false, 66, v(-0.310f, 1.230f, 0.190f), .29f, .37f, 72, 132, -40, -72, -.26f, .34f, 0, .12f, .12f, .15f, -.05f, -.14f, .20f, .16f, .40f, -.15f, -.20f);
        thrust(Cut.PIERCE, WARDEN, false, v(-.38f, 1.20f, .10f), v(-.24f, 1.32f, .575f), v(.12f, .10f, .98f), v(.06f, -.02f, 1), -.36f, .20f, .24f, .18f, .15f, .30f, -.15f, -.20f, .15f, .54f, -.16f, -.34f);

        // Quartz knight: a fencer, side on, right foot in front, all from wrist and elbow.
        cut(Cut.ETCH, PRISM, false, 44, v(-0.260f, 1.300f, 0.320f), .22f, .32f, 60, 116, -48, -52, .20f, .42f, -.02f, .05f, .07f, .14f, -.14f, -.13f, .18f, .14f, -.20f, -.12f, .34f);
        thrust(Cut.NEEDLE, PRISM, false, v(-.29f, 1.22f, .36f), v(-.13f, 1.36f, .63f), v(.10f, .14f, .98f), v(.02f, -.02f, 1), .26f, .70f, .18f, .18f, .14f, -.20f, -.12f, .30f, .14f, -.36f, -.11f, .56f);
        cut(Cut.SUNDER, PRISM, false, 2, v(-0.230f, 1.360f, 0.260f), .33f, .34f, 76, 136, -62, -24, .16f, .34f, -.06f, .12f, .11f, .14f, -.14f, -.13f, .20f, .14f, -.22f, -.12f, .40f);
        cut(Cut.GLANCE, PRISM, false, 78, v(-0.270f, 1.240f, 0.300f), .22f, .33f, 66, 126, -48, -84, .02f, .44f, 0, .04f, .07f, .15f, -.10f, -.14f, .16f, .15f, -.16f, -.13f, .28f);
        cut(Cut.GLANCE_BACK, PRISM, false, 262, v(-0.240f, 1.260f, 0.270f), .22f, .33f, 46, 96, -72, -92, .44f, -.10f, .02f, .02f, .07f, .15f, -.16f, -.13f, .28f, .15f, -.10f, -.14f, .20f);
        cut(Cut.SCATTER, PRISM, false, 128, v(-0.290f, 1.240f, 0.300f), .30f, .35f, 66, 124, -62, -86, -.10f, .46f, .05f, -.05f, .09f, .15f, -.10f, -.14f, .18f, .15f, -.24f, -.12f, .36f);

        // Magma knight: hurled from the ground up, and he staggers after it.
        cut(Cut.QUARRY, CALDERA, false, 34, v(-0.250f, 1.300f, 0.270f), .37f, .37f, 86, 158, -58, -74, -.70f, .52f, -.18f, .38f, .22f, .18f, .28f, -.19f, -.28f, .19f, -.26f, -.15f, .44f);
        cut(Cut.HAMMER, CALDERA, false, 292, v(-0.190f, 1.240f, 0.260f), .28f, .35f, 48, 116, -80, -98, .56f, -.62f, .26f, .16f, .20f, .19f, -.26f, -.15f, .42f, .19f, .34f, -.18f, -.24f);
        cut(Cut.RIFT, CALDERA, true, 0, v(-0.050f, 1.370f, 0.370f), .44f, .37f, 92, 148, -54, -10, -.10f, .08f, -.24f, 0.35f, .24f, .18f, .30f, -.18f, -.22f, .19f, -.26f, -.16f, .46f);
        cut(Cut.LICK, CALDERA, false, 102, v(-0.290f, 1.170f, 0.340f), .30f, .36f, 70, 130, -52, -82, -.62f, .54f, .08f, .22f, .18f, .18f, .20f, -.18f, -.22f, .19f, -.18f, -.16f, .34f);
        cut(Cut.LICK_BACK, CALDERA, false, 272, v(-.20f, 1.22f, .23f), .28f, .35f, 48, 108, -80, -104, .52f, -.60f, .20f, .12f, .17f, .19f, -.18f, -.16f, .34f, .19f, .28f, -.18f, -.24f);
        cut(Cut.TORRENT, CALDERA, false, 134, v(-0.350f, 1.200f, 0.380f), .37f, .37f, 68, 138, -60, -78, -.74f, .56f, .28f, -.12f, .22f, .18f, .28f, -.19f, -.26f, .18f, -.22f, -.15f, .38f);

        // Cyborg: the shortest way.
        cut(Cut.SWIFT, ZERO, false, 40, v(-.21f, 1.29f, .22f), .26f, .35f, 66, 128, -54, -56, -.28f, .26f, .02f, .10f, .10f, .13f, .16f, -.14f, -.16f, .13f, -.14f, -.13f, .26f);
        cut(Cut.CROSS, ZERO, false, 228, v(-.20f, 1.26f, .22f), .25f, .35f, 50, 100, -66, -76, .28f, -.28f, .08f, .04f, .09f, .13f, -.14f, -.13f, .26f, .13f, .24f, -.14f, -.16f);
        cut(Cut.UNSHEATHE, ZERO, false, 268, v(-0.200f, 1.140f, 0.260f), .26f, .38f, 56, 138, -82, -88, .50f, -.56f, .14f, .16f, .20f, .14f, .10f, -.13f, .16f, .15f, -.30f, -.12f, .46f);
        cut(Cut.ARC, ZERO, false, 86, v(-.22f, 1.22f, .22f), .26f, .36f, 70, 128, -54, -86, -.42f, .40f, .04f, .08f, .11f, .15f, .14f, -.15f, -.16f, .15f, -.14f, -.14f, .26f);
        cut(Cut.ARC_BACK, ZERO, false, 270, v(-.20f, 1.23f, .22f), .26f, .36f, 48, 98, -76, -90, .40f, -.42f, .06f, .06f, .10f, .15f, -.14f, -.14f, .26f, .15f, .24f, -.15f, -.18f);
        cut(Cut.SEVER, ZERO, false, 90, v(-.22f, 1.17f, .22f), .28f, .38f, 80, 156, -56, -98, -.66f, .60f, .10f, .18f, .21f, .15f, .24f, -.16f, -.26f, .16f, -.28f, -.13f, .44f);
    }

    /** The whole body, the way {@link Poses} counts it, t seconds into a stroke. */
    static float[] at(Cut cut, float t, float[] out) {
        Stroke s = ALL.get(cut);
        if (s.from != null) {
            float a = s.arc.at(t) * DEG, b = s.blade.at(t) * DEG, sa = (float) Math.sin(a), ca = (float) Math.cos(a);
            for (int i = 0; i < 3; i++) out[i] = s.middle.get(i) + s.from.get(i) * s.across * sa + (i == 2 ? s.ahead * ca : 0);
            float up = Math.max(0, s.from.y) * Motion.ramp(0, 1, Math.max(0, 1 - t / (s.hit * s.hand.load + .04f)));
            out[2] += .16f * up * up;        // on the way up the hands go round in front of the face, not past the shoulder
            swing(s, b, out);
        } else {
            float a = s.arc.at(t);
            for (int i = 0; i < 3; i++) out[i] = s.start.get(i) + (s.end.get(i) - s.start.get(i)) * a;
            point(s, t, out);
        }
        out[9] = s.turn.at(t);
        out[10] = s.lean.at(t);
        out[11] = s.sink.at(t);
        float k = s.step.at(t);
        for (int i = 0; i < 4; i++) out[12 + i] = s.feet[i] + (s.feet[4 + i] - s.feet[i]) * k;
        out[16] = s.both[0];
        out[17] = s.hips.at(t);
        out[18] = s.left.at(t);
        out[19] = s.on.at(t);
        out[20] = s.bend.at(t);
        return out;
    }

    /** Blade and edge of a cut: both in its plane. */
    private static void swing(Stroke s, float b, float[] out) {
        float sb = (float) Math.sin(b), cb = (float) Math.cos(b);
        for (int i = 0; i < 3; i++) {
            float f = i == 2 ? 1 : 0;
            out[3 + i] = s.from.get(i) * sb + f * cb;
            out[6 + i] = f * sb - s.from.get(i) * cb;
        }
    }

    private static void point(Stroke s, float t, float[] out) {
        float w = s.blade.at(t), over = w * (s.one ? 1.25f : .8f);      // the fist turns over as the arm grows long
        for (int i = 0; i < 3; i++) out[3 + i] = s.way0.get(i) + (s.way1.get(i) - s.way0.get(i)) * w;
        out[6] = (float) Math.sin(over);
        out[7] = -(float) Math.cos(over);
        out[8] = 0;
    }

    /** What the bearer's own eyes see of it: the same swing about a middle of its own, near enough to stay in view. */
    static float[] seen(Cut cut, float t, float[] out) {
        Stroke s = ALL.get(cut);
        if (s.from != null) {
            float a = s.arc.at(t) * DEG, b = s.blade.at(t) * DEG, sa = (float) Math.sin(a), ca = (float) Math.cos(a), wide = (s.view + (s.across - s.view) * .2f) * .54f, x = s.one ? -.185f : -.135f;
            // the blade never points back past the eye
            float up = s.from.y * (float) Math.tanh(b * 3), most = ((s.hand == CALDERA ? 66 : 84) + 26 * up) * DEG;      // least where it would hang down out of sight
            b = most * (float) Math.tanh(b / most);
            out[0] = x + s.from.x * wide * sa;
            float high = s.from.y * wide * sa, k = .5f + .5f * (float) Math.tanh(high * 30);
            out[1] = -.165f + high * (.42f + .58f * k);      // the fists stay in view at the bottom of a cut
            out[2] = .335f + .165f * ca;
            swing(s, b, out);
            out[4] += .13f;     // seen from behind the hilt, a level blade would hide behind the fists
        } else {
            float a = s.arc.at(t);
            out[0] = (s.one ? -.265f : -.215f) + a * (s.one ? .10f : .115f);
            out[1] = -.235f + a * .085f;
            out[2] = .335f + a * .285f;
            point(s, t, out);
            out[4] += .13f - .05f * a;
        }
        return out;
    }

    /** Where the free hand is, from its shoulder. */
    static boolean free(Cut cut, float t, Vector3f out) {
        Stroke s = ALL.get(cut);
        if (s == null || s.hand.back == null || s.both[0] > 0) return false;
        // against the sword: ahead while that is behind him on the right, and the other way about in a cut from the left
        boolean turned = s.hand == CALDERA && s.from != null && s.from.x > 0;
        s.hand.back.lerp(s.hand.out, turned ? 1 - s.free.at(t) : s.free.at(t), out);
        return true;
    }

    /** How the bearer's view goes with a stroke, degrees: leaning to the side, and nodding. */
    static float[] view(Cut cut, float t) {
        Stroke s = ALL.get(cut);
        Hand h = hand(cut);
        if (s == null) return new float[] {0, 0};
        float far = s.from == null ? 1 : .85f, w = s.turn.at(t), back = s.turn.x[1], on = s.turn.x[3], k = Math.abs(on - back) < .2f ? s.free.at(t) : (w - back) / (on - back), ends = Math.max(0, Math.min(1, (t - s.hit) / (.05f + h.after + .15f)));
        float go = (k * 1.45f - .45f) * far * (1 - ends * ends * (3 - 2 * ends));
        return new float[] {-s.tips * h.roll * go, s.nods * h.roll * .45f * go};
    }

    private Strokes() {}
}
