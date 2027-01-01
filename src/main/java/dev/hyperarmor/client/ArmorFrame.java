package dev.hyperarmor.client;

import static org.lwjgl.system.MemoryUtil.memAddress;

import com.radiance.client.constant.Constants;
import com.radiance.client.proxy.world.EntityProxy;
import com.radiance.client.vertex.TransferredBuildBuffer;
import dev.hyperarmor.mixin.LivingEntityRendererAccess;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;

/** Submits every worn suit to Radiance each frame, one instance of a shared mesh per bone. */
public final class ArmorFrame {
    private static final int WORLD = Constants.RayTracingFlags.WORLD.getValue(), PLAYER = Constants.RayTracingFlags.PLAYER.getValue(), HAND = Constants.RayTracingFlags.HAND.getValue();
    private static final int MATERIAL_BYTES = 48;
    private static final long KEY_PREFIX = 0x7A00000000000000L;
    private static final double RANGE = 128;
    private static final Pattern SEEN_BELOW = Pattern.compile("(bodyc?|hips|saya|tabard|kz\\d|(leg|shin|foot)[cxy]?(_r)?)");
    private static final MethodHandle QUEUE;
    private static final Map<String, Integer> IDS = new HashMap<>();
    private static final Map<Integer, Panels> PANELS = new HashMap<>();
    private static final Map<Integer, Float> LIGHT = new HashMap<>();
    private static final Map<Integer, Cape> CAPES = new HashMap<>();
    private static final Map<Integer, Embers> EMBERS = new HashMap<>();
    private static final double CAPE_RANGE = 48;
    private static ClientWorld world;
    private static long lastFrame;
    private static long lastClock;
    private static int jumps;
    /** True while Radiance collects the world's entities: then the ray traced suit replaces the simple one. */
    public static boolean collecting;

    static {
        try {
            Method found = null;
            for (Method m : EntityProxy.class.getDeclaredMethods()) if (m.getName().equals("queueBuildNative")) found = m;
            found.setAccessible(true);
            QUEUE = MethodHandles.lookup().unreflect(found);
        } catch (IllegalAccessException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** handle 0: the shared mesh of that name */
    /** handle: a mesh of its own, or -1 for the shared one of that name (0 is a real handle). */
    private record Piece(long key, String mesh, int handle, int flag, double x, double y, double z, Matrix4f pose, int light, float temper) {
        Piece(long key, String mesh, int handle, int flag, double x, double y, double z, Matrix4f pose, int light) { this(key, mesh, handle, flag, x, y, z, pose, light, 0); }
    }

    /** The skirt's panels as damped pendulums that the thighs push outwards. */
    private static final class Panels {
        final String suit;
        final float[] around, angle, speed, target;
        Vec3d last, velocity = Vec3d.ZERO;
        long seen;

        Panels(String suit) {
            this.suit = suit;
            around = Rig.panelAngles(suit);
            angle = new float[around.length];
            speed = new float[around.length];
            target = new float[around.length];
        }

        void step(Rig.Pose pose, Vec3d at, float yaw, float dt) {
            Rig.panelTargets(pose, around, target);
            Vec3d v = last == null || dt <= 0 || at.squaredDistanceTo(last) > 9 ? Vec3d.ZERO : at.subtract(last).multiply(1 / dt);
            Vec3d pull = dt > 0 ? v.subtract(velocity).multiply(Math.min(1, dt * 8)) : Vec3d.ZERO;
            velocity = velocity.add(pull);
            last = at;
            float c = MathHelper.cos(yaw), s = MathHelper.sin(yaw);
            // drag from moving, in the wearer's frame (ahead, left), plus the fall
            float ahead = (float) (-velocity.x * s + velocity.z * c), left = (float) (velocity.x * c + velocity.z * s), fall = (float) Math.max(-velocity.y, 0);
            for (int k = 0; k < around.length; k++) {
                float a = around[k], wind = -(ahead * MathHelper.cos(a) + left * MathHelper.sin(a)) * .055f + Math.min(fall * .05f, .6f);
                float want = Math.max(target[k], MathHelper.clamp(wind, -.02f, .7f));
                for (int n = 0; n < 4; n++) {
                    float h = Math.min(dt, .05f) / 4;
                    speed[k] += ((want - angle[k]) * 150 - speed[k] * 11) * h;
                    angle[k] += speed[k] * h;
                }
                if (angle[k] < target[k] * .92f) { angle[k] = target[k] * .92f; speed[k] = Math.max(speed[k], 0); }
                if (angle[k] < -.03f) { angle[k] = -.03f; speed[k] *= -.2f; }
            }
        }
    }

    /** For the benchmark: frames, the longest gap between two of them and the time spent in here, in nanoseconds. */
    static long frames, longest, spent;

    private ArmorFrame() {}

    static void submit(WorldRenderContext context) {
        ClientWorld current = context.world();
        if (current != world) {
            // Radiance drops all prebuilt geometry with the world, so old handles must not be released afterwards.
            Wardrobe.forget();
            PANELS.clear();
            CAPES.values().forEach(Cape::free);
            CAPES.clear();
            EMBERS.clear();
            LIGHT.clear();
            Cracks.forget();
            Crystals.forget();
            Splinters.forget();
            Rifts.forget();
            Boulders.forget();
            Likeness.forget();
            Lines.forget();
            Echo.forget();
            Threads.ALL.clear();
            world = current;
        }
        long now = System.nanoTime();
        frames++;
        longest = Math.max(longest, now - lastFrame);
        long clock = Clock.now();
        float dt = MathHelper.clamp((clock - lastClock) / 1e9f, 0, .1f), delta = context.tickCounter().getTickDelta(false);
        lastFrame = now;
        lastClock = clock;
        if (jumps != Clock.jumps()) {       // the cloth is hung afresh where everybody is now
            jumps = Clock.jumps();
            CAPES.values().forEach(Cape::drop);
            CAPES.clear();
            PANELS.clear();
        }
        Wardrobe.tick();
        MinecraftClient client = MinecraftClient.getInstance();
        Vec3d eye = context.camera().getPos();
        List<Piece> pieces = new ArrayList<>();
        for (Entity e : current.getEntities())
            if (e instanceof LivingEntity living && !e.isInvisible() && !e.isSpectator() && e.squaredDistanceTo(eye) < RANGE * RANGE) collect(client, context, living, client.isPaused() ? 1 : delta, dt, now, pieces);
        for (Cracks c : Cracks.all())
            if (c.at.squaredDistanceTo(eye) < RANGE * RANGE && current.getEntityById(c.owner) instanceof LivingEntity owner)
                pieces.add(new Piece(KEY_PREFIX | (long) c.owner << 12 | id("cracks"), "cracks", c.upload(), WORLD, c.at.x, c.at.y, c.at.z, new Matrix4f(), light(owner) | fed(c.glow(), false)));
        for (Crystals c : Crystals.all())
            if (c.at.squaredDistanceTo(eye) < RANGE * RANGE && current.getEntityById(c.owner) instanceof LivingEntity owner)
                pieces.add(new Piece(KEY_PREFIX | (long) c.owner << 12 | id("crystals"), "crystals", c.upload(), WORLD, c.at.x, c.at.y, c.at.z, new Matrix4f(), light(owner) | fed(c.glow(), false)));
        for (Splinters s : Splinters.all(current))
            if (current.getEntityById(s.bearer) instanceof LivingEntity bearer && bearer.squaredDistanceTo(eye) < RANGE * RANGE) {
                Vec3d at = bearer.getLerpedPos(delta);
                pieces.add(new Piece(KEY_PREFIX | (long) s.bearer << 12 | id("splinters"), "splinters", s.upload(bearer), WORLD, at.x, at.y, at.z, Splinters.stance(bearer, delta), light(bearer)));
            }
        for (Lines l : Lines.all(current))
            if (current.getEntityById(l.bearer) instanceof LivingEntity bearer && bearer.squaredDistanceTo(eye) < RANGE * RANGE) {
                Vec3d at = bearer.getLerpedPos(delta);
                pieces.add(new Piece(KEY_PREFIX | (long) l.bearer << 12 | id("lines"), "lines", l.upload(bearer), WORLD, at.x, at.y, at.z, new Matrix4f(), light(bearer) | fed(.66f, false)));
            }
        for (Echo e : Echo.all())
            if (e.at.squaredDistanceTo(eye) < RANGE * RANGE && current.getEntityById(e.owner) instanceof LivingEntity owner)
                pieces.add(new Piece(KEY_PREFIX | (5L << 28 | e.id) << 12 | id("echo"), "echo", e.upload(), WORLD, e.at.x, e.at.y, e.at.z, new Matrix4f(), light(owner) | fed(e.glow(), false)));
        for (Rifts r : Rifts.all())
            if (r.at.squaredDistanceTo(eye) < RANGE * RANGE && current.getEntityById(r.owner) instanceof LivingEntity owner)
                pieces.add(new Piece(KEY_PREFIX | (3L << 28 | r.id) << 12 | id("rift"), "rift", r.upload(eye), WORLD, r.at.x, r.at.y, r.at.z, new Matrix4f(), light(owner) | smoulder(), r.temper()));
        for (Boulders.Shown b : Boulders.all())
            if (b.at().squaredDistanceTo(eye) < RANGE * RANGE && current.getEntityById(b.owner()) instanceof LivingEntity owner)
                pieces.add(new Piece(KEY_PREFIX | (7L << 28 | b.id()) << 12 | id(b.mesh()), b.mesh(), -1, WORLD, b.at().x, b.at().y, b.at().z, b.pose(), light(owner)));
        for (Likeness l : Likeness.all())
            if (l.at.squaredDistanceTo(eye) < RANGE * RANGE)
                for (Likeness.Part p : l.parts) pieces.add(new Piece(KEY_PREFIX | (1L << 30 | l.owner) << 12 | id(p.mesh()), p.mesh(), -1, WORLD, l.at.x, l.at.y, l.at.z, p.pose(), l.light));
        Threads.ALL.values().removeIf(t -> t.over() && t.drop());
        queue(pieces);
        PANELS.values().removeIf(p -> p.seen != now);
        CAPES.values().removeIf(c -> c.seen != now && c.drop());
        EMBERS.values().removeIf(e -> e.seen != now && e.drop());
        pieces.clear();
        // Radiance takes ready-made meshes in world coordinates only, so the arms are placed at the camera and turned with it.
        Matrix4f view = new Matrix4f().rotation(context.camera().getRotation());
        FirstPerson.collect(client, delta, dt, (bone, pose) -> pieces.add(new Piece(KEY_PREFIX | 0xFFFFFFL << 24 | id(bone), bone, -1, HAND, eye.x, eye.y, eye.z, new Matrix4f(view).mul(pose), light(FirstPerson.eyes(client)) | glow(FirstPerson.eyes(client), bone), temper(FirstPerson.eyes(client), bone))));
        queue(pieces);
        spent += System.nanoTime() - now;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void collect(MinecraftClient client, WorldRenderContext context, LivingEntity entity, float delta, float dt, long now, List<Piece> pieces) {
        if (!(client.getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer renderer) || !(renderer.getModel() instanceof BipedEntityModel model)) return;
        if (!(renderer.getAndUpdateRenderState(entity, delta) instanceof BipedEntityRenderState state)) return;
        Outfit outfit = Outfit.of(state);
        if (!outfit.any() || state.baby) return;
        if (entity == client.player && outfit.chest() != null) Wardrobe.fetch(FirstPerson.bones(null, outfit.chest(), false, true));      // so that the bare hands are there when he needs them
        model.setAngles(state);
        MatrixStack stack = new MatrixStack();
        Vec3d offset = renderer.getPositionOffset(state);
        if (state.isInSneakingPose) offset = Vec3d.ZERO;    // the rig bends its own knees
        if (state.isInPose(EntityPose.SLEEPING) && state.sleepingDirection != null) {
            Direction d = state.sleepingDirection;
            float h = state.standingEyeHeight - .1f;
            stack.translate(-d.getOffsetX() * h, 0, -d.getOffsetZ() * h);
        }
        stack.scale(state.baseScale, state.baseScale, state.baseScale);
        ((LivingEntityRendererAccess) renderer).hyperarmor$setupTransforms(state, stack, state.bodyYaw, state.baseScale);
        Matrix4f root = new Matrix4f(stack.peek().getPositionMatrix()).rotateY(MathHelper.PI).mul(HyperarmorClient.grown(state));
        Rig.Pose pose = Rig.pose(model, state, outfit, HyperarmorClient.motion(state));
        double x = MathHelper.lerp(delta, entity.lastRenderX, entity.getX()) + offset.x, y = MathHelper.lerp(delta, entity.lastRenderY, entity.getY()) + offset.y, z = MathHelper.lerp(delta, entity.lastRenderZ, entity.getZ()) + offset.z;
        if (outfit.legs() != null) {
            Panels p = PANELS.compute(entity.getId(), (k, old) -> old != null && old.suit.equals(outfit.legs()) ? old : new Panels(outfit.legs()));
            p.seen = now;
            p.step(pose, new Vec3d(x, y, z), state.bodyYaw * MathHelper.RADIANS_PER_DEGREE, dt);
            Rig.panels(pose, p.around, p.angle, ArmorModel.simple(outfit.legs()).pivots);
        }
        if (Likeness.empty(entity.getId()) instanceof Likeness l) {
            Matrix4f turned = new Matrix4f(root).rotateY(HyperarmorClient.motion(state).turn());
            for (String bone : outfit.bones()) if (pose.get(Outfit.bone(bone)) instanceof Matrix4f m) l.parts.add(new Likeness.Part(bone, new Matrix4f(turned).mul(m)));
            l.light = light(entity);
            l.at = new Vec3d(x, y, z);
        }
        Swordplay.View seen = Swordplay.view(entity);
        if (seen.images < 3 && seen.stepped() >= seen.images * .06f) {     // three images along the way of a blink
            seen.images++;
            Echo.wish(entity.getId(), new Vec3d(x, y, z), state.bodyYaw);
        }
        Echo.fill(entity.getId(), outfit.bones(), pose, new Matrix4f(root).rotateY(HyperarmorClient.motion(state).turn()), state.bodyYaw);
        // Your own body in first person: helmet and arms only cast shadows and reflect, the rest is there when you look down, a step behind the eye.
        boolean own = entity == context.camera().getFocusedEntity() && !context.camera().isThirdPerson();
        // A replay opens with the camera in the recorded player's head, where the rays would only meet the inside of his armour.
        boolean within = Clock.replay() && !own && entity.getBoundingBox().expand(.45, .35, .45).contains(context.camera().getPos());
        boolean upright = !state.isSwimming && !state.isGliding && state.leaningPitch < .01f && !state.isInPose(EntityPose.SLEEPING) && outfit.robe();
        if (own && upright) root.translate(0, 0, -.33f);
        root.rotateY(HyperarmorClient.motion(state).turn());
        int light = light(entity);
        if (Threads.ALL.get(entity.getId()) instanceof Threads threads && !threads.over() && ((ClientWorld) entity.getWorld()).getEntityById(threads.target) instanceof LivingEntity victim) {
            Vec3d from;
            if (own) {      // his own eyes see the hand somewhere else than the others do
                Vector3f h = context.camera().getRotation().transform(new Vector3f(-.19f, -.15f, -.60f));
                from = context.camera().getPos().add(h.x, h.y, h.z);
            } else {
                Vector3f h = new Matrix4f(root).mul(Rig.grip(pose.hands[0], 1)).getTranslation(new Vector3f());
                from = new Vec3d(x + h.x, y + h.y, z + h.z);
            }
            Vec3d to = victim.getLerpedPos(delta).add(0, victim.getHeight() * .68, 0);
            pieces.add(new Piece(KEY_PREFIX | (long) entity.getId() << 12 | id("threads"), "threads", threads.upload(to.subtract(from)), WORLD, from.x, from.y, from.z, new Matrix4f(), light | fed(.62f, false)));
        }
        if (outfit.smoulders() && Wardrobe.mesh("magma/body") != null && entity.squaredDistanceTo(eye(context)) < CAPE_RANGE * CAPE_RANGE) {
            Embers embers = EMBERS.computeIfAbsent(entity.getId(), k -> new Embers());
            embers.seen = now;
            embers.step(outfit, pose, root, new Vec3d(x, y, z), dt, Swordplay.view(entity).temper());
            pieces.add(new Piece(KEY_PREFIX | (long) entity.getId() << 12 | id("embers"), "embers", embers.upload(eye(context).subtract(x, y, z).toVector3f()), own ? PLAYER : WORLD, x, y, z, new Matrix4f(), light | smoulder()));
        }
        Swordplay.View view = Swordplay.view(entity);
        view.warm(dt);
        if (view.cut == dev.hyperarmor.combat.Cut.EXECUTION && view.now() - view.cutStart > view.cut.hit * 50_000_000L) Cracks.open(entity, view.cutStart);
        if (view.cut == dev.hyperarmor.combat.Cut.BASTION && view.now() - view.cutStart > view.cut.hit * 50_000_000L) Crystals.open(entity, view.cutStart);
        if (view.active && view.school() == dev.hyperarmor.combat.School.COLOSSUS && outfit.chest() != null) {
            Wardrobe.fetch(Boulders.MESHES);
            if ((view.cut == dev.hyperarmor.combat.Cut.POUND || view.cut == dev.hyperarmor.combat.Cut.QUAKE) && view.now() - view.cutStart > view.cut.hit * 50_000_000L) Boulders.open(entity, view.cut, view.cutStart);
            Motion m = HyperarmorClient.motion(state);
            if (m.holdsRock >= 0 && !own && pose.hands[0] != null && pose.hands[1] != null) {
                Matrix4f held = FirstPerson.rock(pose, new Vector3f(0, 1.25f, .10f), .24f);
                Vector3f to = held.getTranslation(new Vector3f());
                held.setTranslation(new Vector3f(0, -.22f, .95f).lerp(to, m.holdsRock));      // out of the ground
                pieces.add(new Piece(KEY_PREFIX | (long) entity.getId() << 12 | id(Boulders.BOULDER), Boulders.BOULDER, -1, WORLD, x, y, z, new Matrix4f(root).mul(held), light));
            }
        }
        if (view.active && view.school() == dev.hyperarmor.combat.School.CALDERA) {
            if ((view.cut == dev.hyperarmor.combat.Cut.RIFT || view.cut == dev.hyperarmor.combat.Cut.TORRENT || view.cut == dev.hyperarmor.combat.Cut.ERUPTION) && view.now() - view.cutStart > view.cut.hit * 50_000_000L) Rifts.open(entity, view.cut, view.cutStart);
            if (view.stepped() < dev.hyperarmor.combat.Caldera.SURGE / 20f + .1f) Rifts.trail(entity, view.stepStart);
        }
        for (String bone : outfit.bones()) {
            String part = Outfit.bone(bone);
            Matrix4f m = pose.get(part);
            if (m == null) continue;
            int flag = within ? PLAYER : !own ? WORLD : upright && SEEN_BELOW.matcher(part).matches() ? WORLD : PLAYER;
            long key = KEY_PREFIX | (long) entity.getId() << 12 | id(bone);
            boolean apron = part.equals("tabard");
            if ((apron || part.equals("cape")) && entity.squaredDistanceTo(context.camera().getPos()) < CAPE_RANGE * CAPE_RANGE) {
                String suit = apron || outfit.skirt() && bone.startsWith("magma/") ? outfit.legs() : outfit.chest();
                int which = apron ? ~entity.getId() : bone.startsWith("magma/") ? 1 << 30 | entity.getId() : entity.getId();
                if (!Wardrobe.pictures(Cape.pictures(suit, apron)) | Wardrobe.mesh(suit + (apron || suit == outfit.legs() && !suit.equals(outfit.chest()) ? "/leg" : "/body")) == null) continue;      // no cloth before there is somebody in it
                Cape cape = CAPES.compute(which, (k, old) -> old != null && old.suit.equals(suit) || old != null && !old.drop() ? old : new Cape(suit, apron));
                cape.seen = now;
                Vec3d to = entity.getPos().subtract(context.camera().getPos());
                double far = to.length(), aside = to.dotProduct(Vec3d.fromPolar(context.camera().getPitch(), context.camera().getYaw()));
                // far away, or behind the camera where only its shadow and mirror image show, fewer steps look the same
                float rest = far > 28 || far > 4 && aside < 0 ? 1 / 40f : far > 14 ? 1 / 70f : 0;
                pieces.add(new Piece(key, bone, cape.hang(pose, root, new Vec3d(x, y, z), Motion.stands(entity), dt, rest), flag, x, y, z, new Matrix4f(), light));
                continue;
            }
            pieces.add(new Piece(key, bone, -1, flag, x, y, z, new Matrix4f(root).mul(m), light | glow(entity, bone), temper(entity, bone)));
        }
    }

    private static Vec3d eye(WorldRenderContext context) { return context.camera().getPos(); }

    /** Where the fire in the magma knight's cracks is on its slow round: 1 to 63, read by CAR_LAVA in scene/materials/car.glsl. */
    private static int smoulder() { return 1 + (int) (Clock.now() / 1_000_000L % 25_200 / 400) << 8; }

    /** How full the black knight's sword is, for the red parts of his suit; nothing for everybody else, whose red shines evenly. */
    private static int glow(LivingEntity e, String bone) {
        Swordplay.View v = Swordplay.view(e);
        if (bone.startsWith("magma/")) return smoulder();
        if (bone.startsWith("cyborg/")) return v.active && v.school() == dev.hyperarmor.combat.School.ZERO ? fed(v.visor(), false) : 0;
        if (bone.equals("golem/head")) return v.active && v.school() == dev.hyperarmor.combat.School.COLOSSUS ? fed(.60f + .40f * v.warmth(), false) : 0;
        if (bone.equals(Outfit.SHIELD)) return v.active && v.school() == dev.hyperarmor.combat.School.WARDEN ? fed(v.warmth(), false) : 0;
        return v.active && v.school() == dev.hyperarmor.combat.School.DREAD && bone.startsWith("black/") ? fed(v.warmth(), bone.endsWith("/blacksword")) : 0;
    }

    private static float temper(LivingEntity e, String bone) { return bone.startsWith("magma/") ? Swordplay.view(e).temper() : 0; }

    /** Packed above the light: 1-63 for a level, 64 more on the blade, where it climbs. */
    private static int fed(float level, boolean blade) { return (blade ? 64 : 0) + 1 + Math.round(MathHelper.clamp(level, 0, 1) * 62) << 8; }

    /** Brightness of the wearer's surroundings in 24 steps, by day, by lamplight, underground. */
    private static int light(Entity e) {
        net.minecraft.util.math.BlockPos at = net.minecraft.util.math.BlockPos.ofFloored(e.getX(), e.getY() + 1.2, e.getZ());
        ClientWorld w = (ClientWorld) e.getWorld();
        float day = MathHelper.clamp((w.getSkyBrightness(1) - .2f) / .8f, 0, 1), sky = w.getLightLevel(net.minecraft.world.LightType.SKY, at) / 15f, lamp = w.getLightLevel(net.minecraft.world.LightType.BLOCK, at) / 15f;
        float want = Math.max(sky * sky * day * 24, lamp * 7), was = LIGHT.getOrDefault(e.getId(), want);
        LIGHT.put(e.getId(), was += (want - was) * .03f);
        return Math.round(was);
    }

    private static int id(String bone) { return IDS.computeIfAbsent(bone, k -> IDS.size()); }

    private static void queue(List<Piece> whole) {
        // each portion of a mesh goes in by itself; those still on their way are left out
        List<Piece> pieces = new ArrayList<>(whole.size() * 2);
        for (Piece p : whole) {
            int[] portions = p.handle != -1 ? null : Wardrobe.mesh(p.mesh);
            if (p.handle != -1) pieces.add(p);
            else if (portions != null) for (int i = 0; i < portions.length; i++) pieces.add(new Piece(p.key | (long) i << 48, p.mesh, portions[i], p.flag, p.x, p.y, p.z, p.pose, p.light, p.temper));
        }
        int n = pieces.size();
        if (n == 0) return;
        try (MemoryStack stack = MemoryStack.create(1024 + n * 256).push()) {
            LongBuffer keys = stack.mallocLong(n);
            DoubleBuffer xs = stack.mallocDouble(n), ys = stack.mallocDouble(n), zs = stack.mallocDouble(n);
            IntBuffer flags = stack.mallocInt(n), zeros = stack.callocInt(n), meshes = stack.mallocInt(n);
            FloatBuffer transforms = stack.mallocFloat(n * 16);
            ByteBuffer materials = stack.calloc(16, n * MATERIAL_BYTES);
            for (int i = 0; i < n; i++) {
                Piece p = pieces.get(i);
                meshes.put(i, p.handle);
                keys.put(i, p.key);
                xs.put(i, p.x);
                ys.put(i, p.y);
                zs.put(i, p.z);
                flags.put(i, p.flag);
                p.pose.get(i * 16, transforms);
                // EntityInstanceMaterial: color = 1, uvTransform = (1, 1, 0, 0), no overrides
                for (int f = 0; f < 6; f++) materials.putFloat(i * MATERIAL_BYTES + f * 4, 1f);
                // more than opaque: read by CAR_LAVA as how hot the wearer is
                if (p.temper != 0) materials.putFloat(i * MATERIAL_BYTES + 12, 2 + MathHelper.clamp(p.temper, -.95f, 1));
                // whole tiles: no texture notices, but crystal.glsl reads them as the light around the wearer
                materials.putFloat(i * MATERIAL_BYTES + 24, 32f * (p.light & 255));
                materials.putFloat(i * MATERIAL_BYTES + 28, 8f * (p.light >> 8));
            }
            QUEUE.invokeExact(1f, Constants.Coordinates.WORLD.getValue(), false, n, memAddress(keys), memAddress(xs), memAddress(ys),
                memAddress(zs), memAddress(flags), memAddress(zeros), memAddress(meshes), memAddress(transforms),
                memAddress(materials), memAddress(zeros), memAddress(zeros),
                0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, (TransferredBuildBuffer[]) null);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }
}
