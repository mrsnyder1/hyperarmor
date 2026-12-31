package dev.hyperarmor.client;

import dev.hyperarmor.combat.Cut;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * How the stone golem moves when he fights: no sword leads, so each fist has a way of its own and the trunk throws them.
 * Seventeen numbers: right and left wrist from their shoulders (left, up, ahead); the trunk's turn and lean, how far he sinks, the turn of the hips, how far they go ahead; then both wrists as his own eyes see them.
 */
final class Fists {
    static final int N = 17;
    private static final Map<Cut, Strokes.Track[]> ALL = new EnumMap<>(Cut.class);

    /** Heavy, hands low; and quick, hands before him. */
    static final float[] MOUNTAIN = even(-.04f, -.35f, .22f, .12f, .06f, 0, -.30f, -.255f, .33f), AVALANCHE = p(-.02f, -.17f, .27f, .02f, -.13f, .35f, -.22f, .12f, .08f, -.14f, 0, -.25f, -.215f, .34f, .23f, -.20f, .40f);
    /** Forearms crossed before the face. */
    static final float[] BRACE = p(.19f, .03f, .33f, -.19f, .09f, .42f, 0, .20f, .13f, 0, -.02f, .10f, -.15f, .40f, -.10f, -.19f, .34f);
    static final float[] BROKEN = p(-.20f, -.40f, -.02f, .24f, -.36f, .10f, .22f, .34f, .12f, .10f, -.06f, -.42f, -.40f, .26f, .44f, -.36f, .28f);
    private static final Strokes.Track[] THROW;

    private static float[] p(float... v) { return v; }

    /** The same on both sides, given for the right. */
    private static float[] even(float x, float y, float z, float lean, float sink, float ahead, float ex, float ey, float ez) { return p(x, y, z, -x, y, z, 0, lean, sink, 0, ahead, ex, ey, ez, -ex, ey, ez); }

    private static float[] mirror(float[] v) {
        return p(-v[3], v[4], v[5], -v[0], v[1], v[2], -v[6], v[7], v[8], -v[9], v[10], -v[14], v[15], v[16], -v[11], v[12], v[13]);
    }

    private record Key(float t, float[] v) {}

    private static Strokes.Track[] way(Key... keys) {
        Strokes.Track[] all = new Strokes.Track[N];
        for (int i = 0; i < N; i++) {
            float[] tx = new float[keys.length * 2];
            for (int k = 0; k < keys.length; k++) {
                tx[2 * k] = keys[k].t;
                tx[2 * k + 1] = keys[k].v[i];
            }
            all[i] = new Strokes.Track(tx);
        }
        return all;
    }

    private static void stroke(Cut cut, Cut other, Key... keys) {
        ALL.put(cut, way(keys));
        if (other == null) return;
        List<Key> turned = new ArrayList<>();
        for (Key k : keys) turned.add(new Key(k.t, mirror(k.v)));
        ALL.put(other, way(turned.toArray(Key[]::new)));
    }

    static {
        // straight from the hip, the whole back behind it: drawn back while the other hand reaches out, then they change places
        stroke(Cut.JOLT, Cut.JOLT_BACK, new Key(0, p(-.10f, -.28f, .08f, .04f, -.24f, .30f, -.28f, .08f, .07f, -.16f, -.02f, -.33f, -.25f, .24f, .25f, -.22f, .38f)),
            new Key(.17f, p(-.17f, -.17f, -.17f, .00f, -.12f, .40f, -.66f, .05f, .10f, -.36f, -.06f, -.37f, -.22f, .14f, .20f, -.19f, .43f)),
            new Key(.26f, p(-.04f, -.20f, .20f, .09f, -.22f, .22f, .02f, .15f, .13f, .06f, .04f, -.23f, -.20f, .36f, .27f, -.24f, .32f)),
            new Key(.35f, p(.17f, -.03f, .50f, .16f, -.28f, .02f, .66f, .24f, .15f, .46f, .13f, -.05f, -.135f, .58f, .34f, -.27f, .22f)),
            new Key(.44f, p(.20f, -.05f, .49f, .17f, -.28f, .00f, .72f, .26f, .16f, .50f, .14f, -.04f, -.145f, .59f, .35f, -.27f, .21f)),
            new Key(.80f, p(-.02f, -.30f, .27f, .06f, -.33f, .18f, .12f, .14f, .08f, .08f, .02f, -.26f, -.25f, .36f, .31f, -.26f, .31f)));
        // up over the head with both, and down with everything he weighs
        float[] top = even(.13f, .47f, -.03f, -.27f, -.01f, -.05f, -.12f, .24f, .30f), down = even(.12f, -.43f, .31f, .80f, .36f, .07f, -.085f, -.185f, .50f);
        stroke(Cut.POUND, null, new Key(0, even(-.02f, -.24f, .30f, .10f, .10f, 0, -.24f, -.20f, .36f)), new Key(.19f, even(.05f, .12f, .44f, -.08f, .05f, -.02f, -.15f, -.03f, .42f)), new Key(.38f, top), new Key(.45f, top), new Key(.525f, even(.10f, .10f, .49f, .22f, .14f, .02f, -.10f, .06f, .50f)),
            new Key(.60f, down), new Key(.78f, even(.12f, -.44f, .30f, .82f, .38f, .07f, -.09f, -.20f, .49f)), new Key(1.28f, even(-.03f, -.34f, .24f, .16f, .08f, .01f, -.28f, -.25f, .34f)));
        // wide and flat, out of the turn of the hips
        stroke(Cut.HOOK, Cut.HOOK_BACK, new Key(0, p(-.18f, -.18f, .18f, .02f, -.15f, .33f, -.35f, .12f, .09f, -.20f, 0, -.33f, -.20f, .30f, .23f, -.20f, .39f)),
            new Key(.15f, p(-.44f, -.10f, -.14f, -.02f, -.13f, .30f, -.88f, .08f, .13f, -.50f, -.03f, -.50f, -.15f, .22f, .22f, -.21f, .36f)),
            new Key(.30f, p(-.06f, -.03f, .51f, .06f, -.18f, .20f, .32f, .18f, .15f, .30f, .06f, -.13f, -.12f, .54f, .28f, -.22f, .32f)),
            new Key(.41f, p(.29f, -.06f, .39f, .10f, -.20f, .10f, .92f, .18f, .13f, .52f, .06f, .12f, -.16f, .47f, .33f, -.24f, .28f)),
            new Key(.64f, p(.06f, -.17f, .33f, .05f, -.16f, .24f, .28f, .13f, .09f, .16f, .02f, -.20f, -.21f, .38f, .26f, -.21f, .33f)));
        // arms wide open, and shut
        stroke(Cut.CLAP, null, new Key(0, even(-.16f, -.16f, .24f, .10f, .08f, 0, -.28f, -.20f, .34f)), new Key(.25f, even(-.47f, .02f, -.02f, -.16f, .06f, -.06f, -.52f, -.12f, .26f)), new Key(.29f, even(-.47f, .02f, -.04f, -.17f, .06f, -.06f, -.53f, -.12f, .25f)),
            new Key(.45f, even(.155f, -.03f, .46f, .28f, .15f, .10f, -.075f, -.12f, .52f)), new Key(.58f, even(.15f, -.05f, .45f, .30f, .16f, .10f, -.08f, -.13f, .51f)), new Key(1.0f, even(-.02f, -.17f, .31f, .13f, .08f, .01f, -.24f, -.21f, .36f)));
        // the same as the pound, slower, higher and all the way down; there he stays while the ground goes up around him
        float[] high = even(.12f, .49f, -.06f, -.34f, -.03f, -.07f, -.11f, .27f, .27f), deep = even(.10f, -.44f, .27f, .98f, .42f, .03f, -.10f, -.27f, .47f);
        stroke(Cut.QUAKE, null, new Key(0, even(-.02f, -.24f, .30f, .10f, .10f, 0, -.24f, -.20f, .36f)), new Key(.26f, even(.05f, .14f, .44f, -.10f, .04f, -.02f, -.15f, -.02f, .42f)), new Key(.52f, high), new Key(.63f, high), new Key(.715f, even(.09f, .10f, .49f, .28f, .18f, .01f, -.10f, .05f, .50f)),
            new Key(.80f, deep), new Key(1.55f, deep), new Key(2.18f, even(-.03f, -.34f, .24f, .16f, .08f, .01f, -.28f, -.25f, .34f)));
        THROW = way(new Key(0, MOUNTAIN), new Key(.21f, even(.02f, -.43f, .27f, .86f, .34f, .02f, -.17f, -.34f, .37f)), new Key(.27f, even(.02f, -.43f, .26f, .84f, .34f, .01f, -.17f, -.33f, .37f)), new Key(.385f, even(.00f, .02f, .43f, .26f, .19f, -.03f, -.17f, -.06f, .40f)), new Key(.50f, even(-.02f, .46f, -.05f, -.32f, .02f, -.08f, -.17f, .22f, .30f)),
            new Key(.65f, even(.05f, .20f, .47f, .30f, .12f, .10f, -.12f, .02f, .55f)), new Key(.78f, even(.08f, -.12f, .48f, .46f, .15f, .12f, -.13f, -.18f, .53f)), new Key(1.10f, MOUNTAIN));
    }

    private Fists() {}

    static boolean has(Cut cut) { return ALL.containsKey(cut); }

    static float[] at(Cut cut, float t) { return at(ALL.get(cut), t); }

    static float[] thrown(float t) { return at(THROW, t); }

    private static float[] at(Strokes.Track[] tracks, float t) {
        float[] v = new float[N];
        for (int i = 0; i < N; i++) v[i] = tracks[i].at(t);
        return v;
    }
}
