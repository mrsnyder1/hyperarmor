package dev.hyperarmor.client;

import dev.hyperarmor.Hyperarmor;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.ResourceTexture;
import net.minecraft.client.texture.TextureContents;
import net.minecraft.resource.ResourceManager;
import org.lwjgl.system.MemoryUtil;

/** Fetches suits in the background: files are read, pictures unpacked and meshes laid out on other threads, and only the finished pieces are handed over, a few milliseconds' worth each frame. */
final class Wardrobe {
    private static final int HANDS = Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 4), WAITING = 6;
    private static final long BUDGET = 3_000_000;
    /** Seconds a mesh is kept that nobody shows. */
    static int unused = 90;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(HANDS, r -> {
        Thread t = new Thread(r, "Hyperarmor wardrobe");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 2);
        return t;
    });

    /** One bone's mesh on its way, or there. */
    private static final class Mesh {
        final String name;
        CompletableFuture<ByteBuffer[][]> laid;
        /** One for each portion; null until all are there. */
        int[] handles;
        int[] taken;
        int count;
        long used;

        Mesh(String name) { this.name = name; }
    }

    private static final Map<String, Mesh> MESHES = new LinkedHashMap<>();
    private static final ArrayDeque<Mesh> WANTED = new ArrayDeque<>();
    private static final Map<String, CompletableFuture<ArmorModel>> MODELS = new HashMap<>();
    private static final Map<String, CompletableFuture<NativeImage>> PICTURES = new LinkedHashMap<>();
    private static final Set<String> HUNG = new HashSet<>();
    private static long now, spare;

    private Wardrobe() {}

    private static final int[] NONE = {};

    /** The portions of the mesh "suit/bone", or null while it is still on its way. */
    static int[] mesh(String name) {
        Mesh m = MESHES.get(name);
        if (m == null) {
            MESHES.put(name, m = new Mesh(name));
            WANTED.add(m);
        }
        m.used = now;
        return m.handles;
    }

    /** Asks for all of them ahead of time. */
    static void fetch(Iterable<String> names) {
        for (String n : names) mesh(n);
    }

    /** The pictures of that name are there. Asks for them otherwise. */
    static boolean pictures(String... names) {
        boolean all = true;
        for (String n : names) all &= picture(n);
        return all;
    }

    private static boolean picture(String name) {
        if (name.isEmpty() || HUNG.contains(name)) return true;
        if (!PICTURES.containsKey(name) && PICTURES.size() < WAITING) PICTURES.put(name, CompletableFuture.supplyAsync(() -> unpack(name), POOL));
        return false;
    }

    /** Radiance indexes its textures by the id the game hands out. Unpacks the picture here and now when nobody asked for it before. */
    static int texture(String name) {
        if (name.isEmpty()) return 0;
        if (!HUNG.contains(name)) {
            CompletableFuture<NativeImage> on = PICTURES.remove(name);
            hang(name, on != null ? on.join() : unpack(name));
        }
        return MinecraftClient.getInstance().getTextureManager().getTexture(path(name)).getGlId();
    }

    private static net.minecraft.util.Identifier path(String name) { return Hyperarmor.id("textures/armor/" + name + ".png"); }

    private static NativeImage unpack(String name) {
        try (InputStream in = Wardrobe.class.getResourceAsStream("/assets/hyperarmor/textures/armor/" + name + ".png")) {
            return NativeImage.read(in);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void hang(String name, NativeImage image) {
        HUNG.add(name);
        MinecraftClient.getInstance().getTextureManager().registerTexture(path(name), new ResourceTexture(path(name)) {
            private NativeImage ready = image;

            @Override
            public TextureContents loadContents(ResourceManager manager) throws IOException {
                NativeImage first = ready;
                ready = null;
                return first != null ? new TextureContents(first, null) : super.loadContents(manager);      // null once the game reloads everything
            }
        });
    }

    /** Hands over what is finished; called once a frame. */
    static void tick() {
        now = System.nanoTime();
        long end = now + BUDGET;
        for (var i = PICTURES.entrySet().iterator(); i.hasNext() && System.nanoTime() < end;) {
            var e = i.next();
            if (!e.getValue().isDone()) continue;
            i.remove();
            hang(e.getKey(), e.getValue().join());
        }
        int laying = 0;
        for (Mesh m : MESHES.values()) {
            if (m.laid == null) continue;
            if (!m.laid.isDone() || System.nanoTime() >= end) { laying++; continue; }
            ByteBuffer[][] portions = m.laid.join();
            if (m.taken == null) m.taken = new int[portions.length];
            while (m.count < portions.length && System.nanoTime() < end) m.taken[m.count] = ArmorMesh.update(-1, portions[m.count++]);
            if (m.count < portions.length) { laying++; continue; }
            m.handles = m.taken;
            m.laid = null;
        }
        for (int n = WANTED.size(); n > 0 && laying < WAITING; n--) {
            Mesh m = WANTED.poll();
            if (now - m.used > 1_000_000_000L) {      // no longer
                MESHES.remove(m.name);
                continue;
            }
            CompletableFuture<ArmorModel> model = MODELS.computeIfAbsent(m.name.substring(0, m.name.indexOf('/')), k -> CompletableFuture.supplyAsync(() -> ArmorModel.read(k), POOL));
            ArmorModel.Bone bone = model.isDone() ? model.join().bones.get(Outfit.bone(m.name)) : null;
            if (model.isDone() && bone == null) {
                m.handles = NONE;
                continue;
            }
            boolean ready = bone != null;
            if (ready) for (ArmorModel.Group g : bone.groups()) ready &= picture(g.texture()) & picture(g.detail());
            if (!ready) {
                WANTED.add(m);
                continue;
            }
            int[][] ids = new int[bone.groups().length][];
            for (int g = 0; g < ids.length; g++) ids[g] = new int[] {texture(bone.groups()[g].texture()), texture(bone.groups()[g].detail())};
            m.laid = CompletableFuture.supplyAsync(() -> ArmorMesh.lay(bone, ids), POOL);
            laying++;
        }
        if (WANTED.isEmpty() && laying == 0) MODELS.clear();      // the graphics card has it all now
        if (now < spare) return;
        spare = now + 1_000_000_000L;
        // suits nobody has worn for a while make room for others
        List<Mesh> old = new ArrayList<>();
        for (Mesh m : MESHES.values()) if (m.handles != null && now - m.used > unused * 1_000_000_000L) old.add(m);
        for (Mesh m : old) {
            for (int h : m.handles) ArmorMesh.release(h);
            MESHES.remove(m.name);
        }
    }

    /** The world is gone, and with it every mesh; the pictures stay. */
    static void forget() {
        for (Mesh m : MESHES.values()) if (m.laid != null) {
            int gone = m.count;
            m.laid.thenAccept(all -> { for (int i = gone; i < all.length; i++) for (ByteBuffer b : all[i]) MemoryUtil.memFree(b); });
        }
        MESHES.clear();
        WANTED.clear();
    }

    static int count() { return MESHES.size(); }

    /** For the tests: nothing is on its way any more. */
    static boolean idle() { return WANTED.isEmpty() && PICTURES.isEmpty() && MESHES.values().stream().noneMatch(m -> m.laid != null); }
}
