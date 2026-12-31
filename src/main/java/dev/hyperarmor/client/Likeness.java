package dev.hyperarmor.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** The quartz knight's likeness: every plate of him as it was at the moment he stepped away, standing on its own until it breaks. */
final class Likeness {
    /** The server breaks it before this; the clock is for the case that its word gets lost. */
    private static final long LASTS = 3_900_000_000L;
    private static final Map<Integer, Likeness> ALL = new HashMap<>();

    record Part(String mesh, Matrix4f pose) {}

    final int owner;
    final List<Part> parts = new ArrayList<>();
    Vec3d at;
    int light;
    private final long start = System.nanoTime();

    private Likeness(int owner) { this.owner = owner; }

    static void leave(int owner) { ALL.put(owner, new Likeness(owner)); }

    static void fall(int owner) { ALL.remove(owner); }

    /** One that has been left but not been seen yet: the next picture of the knight fills it. */
    static Likeness empty(int owner) { return ALL.get(owner) instanceof Likeness l && l.at == null ? l : null; }

    static List<Likeness> all() {
        ALL.values().removeIf(l -> System.nanoTime() - l.start > LASTS);
        return ALL.values().stream().filter(l -> l.at != null).toList();
    }

    static void forget() { ALL.clear(); }
}
