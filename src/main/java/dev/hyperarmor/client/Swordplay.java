package dev.hyperarmor.client;

import dev.hyperarmor.combat.Cut;
import dev.hyperarmor.combat.Fighter;
import dev.hyperarmor.combat.KatanaItem;
import dev.hyperarmor.combat.School;
import dev.hyperarmor.combat.Stance;
import dev.hyperarmor.combat.Wire;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/** The client's half of the fighting: keys, the player's own prediction, what everybody else is doing, and the display. */
public final class Swordplay {
    /** What the animation needs to know about a swordsman. */
    static class View {
        Stance stance = Stance.CHUDAN;
        Cut cut;
        long cutStart, brokenUntil, stepStart = Long.MIN_VALUE / 2;
        boolean guard, active;
        private boolean jolt;
        /** When, in the stroke's own time, the blade has stuck in somebody, for how long; and whether that is still to be felt. */
        private float biteAt = -1, bites, bite;
        /** How full the black sword is, 0-1, and the same as it is shown: it rises and sinks without haste. */
        float fed;
        private float shownFed, temper, visor = 1;
        /** Until when the cyborg is overheated; how many images his last blink has left so far. */
        long hotUntil;
        int images = 9;

        School school() { return stance.school; }

        void warm(float dt) {
            shownFed += (fed - shownFed) * (1 - (float) Math.exp(-dt * 3.5f));
            boolean hot = now() < hotUntil;
            float flicker = hot && (now() / 60_000_000L * 2654435761L >> 7 & 3) == 0 ? .22f : 0;
            visor += ((hot ? .10f + flicker : cut == Cut.ZERO_HOUR ? 1 : .84f + .10f * fed) - visor) * (1 - (float) Math.exp(-dt * (hot ? 20 : 5)));
            boolean fire = active && school() == School.CALDERA;
            temper += ((!fire ? 0 : guard ? -.9f : cut == Cut.ERUPTION ? 1 : fed) - temper) * (1 - (float) Math.exp(-dt * (guard ? 9 : 4)));
        }

        /** Light of the cyborg's visor, 0-1: nearly out and unsteady while he cools down. */
        float visor() { return visor; }

        /** How hot the magma knight is: 0 as he stands there, 1 about to erupt, below 0 under a crust. */
        float temper() { return temper; }

        /** Full, it breathes. */
        float warmth() { return shownFed * (1 - .20f * MathHelper.clamp((shownFed - .92f) / .08f, 0, 1) * (.5f + .5f * MathHelper.sin((now() / 1_000_000L % 3400) / 3400f * MathHelper.TAU))); }

        long now() { return Clock.now(); }
        boolean broken() { return now() < brokenUntil; }

        /** Seconds since the last step, leap or charge. */
        float stepped() { return (now() - stepStart) / 1e9f; }

        void begin(Cut c) {
            cut = c;
            cutStart = now();
            biteAt = -1;
        }

        /** The blade has met something. */
        void bites() {
            if (cut == null || biteAt >= 0) return;
            biteAt = (now() - cutStart) / 1e9f;
            bites = Strokes.hand(cut).bite();
            bite = bites / .07f;
        }

        /** The stroke's time as it looks: it sticks for a moment in what it has hit, and makes up for that afterwards. */
        float stuck(float t) {
            float s = t - biteAt;
            return biteAt < 0 || s <= 0 ? t : t - .60f * bites * Motion.ramp(0, bites, s) * (1 - Motion.ramp(bites, bites + .24f, s));
        }

        float takeBite() {
            float b = bite;
            bite = 0;
            return b;
        }

        boolean takeJolt() {
            boolean j = jolt;
            jolt = false;
            return j;
        }
    }

    private static final Map<Integer, View> VIEWS = new HashMap<>();
    private static final KeyBinding STANCE = new KeyBinding("key.hyperarmor.stance", GLFW.GLFW_KEY_R, "itemGroup.hyperarmor"), STEP = new KeyBinding("key.hyperarmor.step", GLFW.GLFW_KEY_V, "itemGroup.hyperarmor");
    private static final Fighter ME = new Fighter();
    private static boolean active, guardKey;
    private static float shown;
    private static Vec3d blink = Vec3d.ZERO;
    private static int stanceShown;

    private static final Fighter.Events MINE = new Fighter.Events() {
        @Override
        public void began(Cut cut) {
            ClientPlayerEntity p = MinecraftClient.getInstance().player;
            View v = view(p);
            if (cut != Cut.OVER_RIM) v.guard = false;
            v.begin(cut);
            // The body goes with the blade when you are already moving in.
            if (cut == Cut.PLUNGE) {      // point first, down and ahead
                Vec3d was = p.getVelocity(), to = Vec3d.fromPolar(0, p.getYaw()).multiply(.32);
                p.setVelocity(was.x * .6 + to.x, Math.min(was.y, 0) - .75, was.z * .6 + to.z);
            } else if (p.isOnGround() && p.input.movementForward > 0) {
                Vec3d to = Vec3d.fromPolar(0, p.getYaw()).multiply(cut.lunge);
                p.addVelocity(to.x, 0, to.z);
            }
        }

        @Override
        public void lands(Cut cut) {      // felt at once, without asking the server
            MinecraftClient client = MinecraftClient.getInstance();
            ClientPlayerEntity p = client.player;
            boolean ground = switch (cut) { case CRUSHER, SHATTER, PLUNGE, EXECUTION, BASTION, RIFT, ERUPTION, POUND, QUAKE -> true; default -> false; };
            if (ground || cut != Cut.ZERO_HOUR && cut != Cut.RESONANCE && cut != Cut.JUDGEMENT && !dev.hyperarmor.combat.Kenjutsu.targets(p, cut).isEmpty()) view(p).bites();
        }
        @Override public void guard(boolean up) { view(MinecraftClient.getInstance().player).guard = up; }
    };

    private Swordplay() {}

    /** Somebody has skipped to another place in a replay: strokes begun on the way there are not going on. */
    static void skipped() { VIEWS.values().forEach(v -> v.cut = null); }

    static View view(Entity e) { return VIEWS.computeIfAbsent(e.getId(), k -> new View()); }

    static Fighter me() { return ME; }

    private static void send(int what) { ClientPlayNetworking.send(new Wire.Action(what)); }

    /** Left click. True when it was a stroke and the game should do nothing. */
    public static boolean attack(MinecraftClient client) {
        if (!active || client.player == null) return false;
        if (client.crosshairTarget instanceof EntityHitResult hit && !(hit.getEntity() instanceof LivingEntity)) return false;     // boats, frames, crystals
        if (digs(client)) return false;
        cut();
        return true;
    }

    /** Bare hands are for digging too, as long as nobody stands before them. */
    private static boolean digs(MinecraftClient client) {
        ClientPlayerEntity p = client.player;
        return ME.school == School.COLOSSUS && ME.cut == null && client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && !(p.isSneaking() && ME.charge >= 100)
            && dev.hyperarmor.combat.Kenjutsu.targets(p, Cut.HOOK).isEmpty();
    }

    /** Whether holding the button must not dig. */
    public static boolean keepsFromDigging() { return active && !digs(MinecraftClient.getInstance()); }

    /** Something an empty hand opens or switches rather than hides behind. */
    private static boolean opens(MinecraftClient client) {
        if (client.crosshairTarget instanceof EntityHitResult e) return !(e.getEntity() instanceof net.minecraft.entity.mob.Monster) && !(e.getEntity() instanceof net.minecraft.entity.player.PlayerEntity);
        if (!(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
        net.minecraft.block.BlockState s = client.world.getBlockState(hit.getBlockPos());
        net.minecraft.block.Block b = s.getBlock();
        return s.createScreenHandlerFactory(client.world, hit.getBlockPos()) != null || b instanceof net.minecraft.block.BlockEntityProvider || b instanceof net.minecraft.block.DoorBlock || b instanceof net.minecraft.block.TrapdoorBlock || b instanceof net.minecraft.block.FenceGateBlock
            || b instanceof net.minecraft.block.ButtonBlock || b instanceof net.minecraft.block.LeverBlock || b instanceof net.minecraft.block.BedBlock;
    }

    static void cut() {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p.isSneaking() && ME.finish(MINE)) {
            send(Wire.Action.FINISH);
            return;
        }
        send(Wire.Action.CUT);
        ME.click(MINE);
    }

    public static boolean fighting() { return active; }

    static boolean raise() {
        if (!active) return false;
        if (!guardKey) {
            guardKey = true;
            send(Wire.Action.GUARD_UP);
            ME.holdGuard(true, MINE);
        }
        return true;
    }

    static void lower() {
        if (!guardKey) return;
        guardKey = false;
        send(Wire.Action.GUARD_DOWN);
        ME.holdGuard(false, MINE);
    }

    static void take(Stance s) {
        ME.take(s);
        view(MinecraftClient.getInstance().player).stance = s;
        stanceShown = 50;
        send(Wire.Action.STANCE + s.ordinal());
    }

    static void step(ClientPlayerEntity p) {
        if (!p.isOnGround() || !ME.step()) return;
        send(Wire.Action.STEP);
        view(p).stepStart = Clock.now();
        if (ME.school == School.ZERO) {      // straight ahead, or where the keys point
            View v = view(p);
            v.cut = null;
            v.images = 0;
            v.hotUntil = v.now() + ME.hot * 50_000_000L;
            float f = p.input.movementForward, s = p.input.movementSideways, n = MathHelper.sqrt(f * f + s * s);
            Vec3d ahead = Vec3d.fromPolar(0, p.getYaw());
            blink = n < .01f ? ahead : ahead.multiply(f / n).add(new Vec3d(ahead.z, 0, -ahead.x).multiply(s / n));
            return;
        }
        if (ME.school == School.PRISM) Likeness.leave(p.getId());
        if (ME.school == School.DREAD || ME.school == School.WARDEN || ME.school == School.CALDERA || ME.school == School.COLOSSUS) return;       // the hand moves, not the feet; the rush goes on in tick()
        if (ME.school != School.SAMURAI && ME.school != School.PRISM) {
            boolean leap = ME.school == School.PALADIN;
            Vec3d to = Vec3d.fromPolar(0, p.getYaw()).multiply(leap ? .62 : 1.15);
            p.addVelocity(to.x, leap ? .62 : .04, to.z);
            return;
        }
        float f = p.input.movementForward, s = p.input.movementSideways, n = MathHelper.sqrt(f * f + s * s), yaw = p.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        boolean far = ME.school == School.PRISM;
        if (n < .01f) {
            f = -1;
            s = 0;
            n = 1;
        }
        float c = MathHelper.cos(yaw), sn = MathHelper.sin(yaw), v = (far ? .95f : .62f) / n;
        p.addVelocity((s * c - f * sn) * v, .06, (f * c + s * sn) * v);
    }

    private static void tick(MinecraftClient client) {
        ClientPlayerEntity p = client.player;
        if (p == null || client.world == null) return;
        School school = School.of(p);
        boolean now = school != null && ClientPlayNetworking.canSend(Wire.Action.ID);
        if (now != active || now && school != ME.school) {
            active = now;
            guardKey = false;
            View v = view(p);
            v.guard = false;
            v.active = now;
            if (now) {
                ME.ready(school);
                take(ME.stance);     // a new life or a new server starts from its own idea of the guard
            }
        }
        while (STANCE.wasPressed()) if (active) take(ME.stance.next(p.isSneaking() ? -1 : 1));
        while (STEP.wasPressed()) if (active) step(p);
        if (!active) {
            ME.rest();
            return;
        }
        // no item in the hand that could be used, so the key itself raises the arms
        if (ME.school == School.COLOSSUS && !guardKey && client.currentScreen == null && client.options.useKey.isPressed() && !opens(client)) raise();
        if (guardKey && !client.options.useKey.isPressed() && !AutoTest.holdsGuard()) lower();
        ME.aloft = !p.isOnGround() && !p.isTouchingWater() && !p.getAbilities().flying;
        ME.tick(MINE);
        if (ME.rushing() && ME.cut == null) {     // straight on behind the shield, wherever he looks
            Vec3d way = Vec3d.fromPolar(0, p.getYaw()).multiply(ME.stepTime < 3 ? .34 : .44);
            p.setVelocity(way.x, p.getVelocity().y, way.z);
        }
        if (ME.school == School.CALDERA && ME.stepTime < dev.hyperarmor.combat.Caldera.SURGE && ME.cut == null) {
            Vec3d way = Vec3d.fromPolar(0, p.getYaw()).multiply(ME.stepTime < 2 ? .40 : .62);
            p.setVelocity(way.x, p.getVelocity().y, way.z);
        }
        if (ME.school == School.ZERO && ME.cut == null && ME.stepTime <= dev.hyperarmor.combat.Zero.BLINK) {      // gone, and there; no sliding to a halt
            Vec3d way = blink.multiply(ME.stepTime < dev.hyperarmor.combat.Zero.BLINK ? 1.45 : .12);
            p.setVelocity(way.x, p.getVelocity().y, way.z);
        }
        // the winged suit rides the air a little on the way down
        if (ME.leap > 0 && ME.cut == null && p.getVelocity().y < -.12) p.setVelocity(p.getVelocity().multiply(1, .82, 1));
        if (stanceShown > 0) stanceShown--;
    }

    private static void receive(Wire.State s) {
        MinecraftClient client = MinecraftClient.getInstance();
        View v = VIEWS.computeIfAbsent(s.entity(), k -> new View());
        Cut cut = s.cut() < 0 ? null : Cut.values()[s.cut()];
        boolean mine = client.player != null && client.player.getId() == s.entity();
        if (s.broken() > 0) {
            v.brokenUntil = v.now() + s.broken() * 50_000_000L;
            v.cut = null;
        }
        if (s.news() == Wire.State.DEFLECT || s.news() == Wire.State.BLOCK) v.jolt = true;
        if (s.news() == Wire.State.HIT) {
            v.bites();
            return;
        }
        if (s.news() == Wire.State.FELL) Likeness.fall(s.entity());
        if (mine) {
            ME.ki = s.ki();
            ME.riposte = s.riposte();
            ME.charge = s.charge();
            ME.hot = s.hot();
            v.hotUntil = v.now() + s.hot() * 50_000_000L;
            v.fed = s.charge() / 100;
            if (s.broken() > ME.broken) ME.stagger(s.broken(), MINE);
            // the server chose another stroke than we guessed
            if (s.news() == Wire.State.CUT && cut != null && ME.cut != null && ME.cut != cut) {
                ME.cut = cut;
                v.cut = cut;
            }
            return;
        }
        v.active = true;
        v.stance = Stance.values()[s.stance()];
        v.guard = s.guard();
        v.fed = s.charge() / 100;
        v.hotUntil = v.now() + s.hot() * 50_000_000L;
        if (s.news() == Wire.State.CUT && cut != null) v.begin(cut);
        if (s.news() == Wire.State.STEP) {
            v.stepStart = v.now();
            if (v.school() == School.PRISM) Likeness.leave(s.entity());
            if (v.school() == School.ZERO) {
                v.cut = null;
                v.images = 0;
            }
        }
    }

    /** Tile, its edge, and the bars, for each school. */
    private static final int[][] COLOURS = {{0xB0140808, 0xFFB01818, 0xFFD8B04A}, {0xB00A1018, 0xFF9CC8E8, 0xFFBFE6FF}, {0xB0181206, 0xFFD8A840, 0xFFFFD98A}, {0xC0070505, 0xFF6E0E0E, 0xFFE8281C}, {0xB0051409, 0xFFB98458, 0xFF45E08A}, {0xB0141517, 0xFF9A7446, 0xFFDCE9EA}, {0xC00A0504, 0xFF7E2C10, 0xFFFF7A1E}, {0xB0060A0E, 0xFF5E6B76, 0xFF35C8FF}, {0xC0101410, 0xFF5E7A3C, 0xFF9BD05A}};

    private static void draw(DrawContext g, MinecraftClient client) {
        if (!active || client.options.hudHidden && !AutoTest.running() || client.player == null) return;
        int w = g.getScaledWindowWidth(), h = g.getScaledWindowHeight(), x = w / 2 - 91 - 34, y = h - 21;
        shown += (ME.ki - shown) * .2f;
        // the guard's sign beside the hotbar, on a tile in the suit's colours
        int back = COLOURS[ME.school.ordinal()][0], edge = COLOURS[ME.school.ordinal()][1], full1 = COLOURS[ME.school.ordinal()][2];
        g.fill(x - 14, y - 1, x + 26, y + 18, back);
        g.fill(x - 14, y - 1, x + 26, y, edge);
        String kanji = ME.stance.kanji;
        g.drawText(client.textRenderer, kanji, x + 6 - client.textRenderer.getWidth(kanji) / 2, y + 3, ME.riposte > 0 ? 0xFFFFD25A : 0xFFF2E6D8, false);
        int full = 36, now = Math.round(full * shown / 100);
        g.fill(x - 12, y + 14, x - 12 + full, y + 16, 0xFF3A1512);
        g.fill(x - 12, y + 14, x - 12 + now, y + 16, ME.hot > 0 ? 0xFFE03A2A : ME.broken > 0 ? 0xFF777777 : shown < 25 ? 0xFFE0762A : full1);
        if (ME.school.finisher != null) {
            boolean ready = ME.charge >= 100;
            g.fill(x - 12, y + 17, x - 12 + Math.round(full * ME.charge / 100), y + 18, ready && client.player.age / 4 % 2 == 0 ? 0xFFFFFFFF : full1);
            if (ready && ME.cut == null) {
                Text t = Text.translatable("hint.hyperarmor." + ME.school.finisher.name().toLowerCase());
                g.drawText(client.textRenderer, t, (w - client.textRenderer.getWidth(t)) / 2, h - 60, full1, true);
            }
        }
        if (stanceShown > 0) {
            Text name = Text.translatable("stance.hyperarmor." + ME.stance.name().toLowerCase());
            int a = MathHelper.clamp(stanceShown * 14, 8, 255);
            g.drawText(client.textRenderer, name, (w - client.textRenderer.getWidth(name)) / 2, h - 72, a << 24 | 0xF2E6D8, true);
        }
        if (ME.hot > 0) {
            Text t = Text.translatable("hint.hyperarmor.hot");
            g.drawText(client.textRenderer, t, (w - client.textRenderer.getWidth(t)) / 2, h - 60, 0xFFE8503C, true);
        }
        if (ME.riposte > 0) {
            Text t = Text.translatable("hint.hyperarmor.riposte");
            g.drawText(client.textRenderer, t, (w - client.textRenderer.getWidth(t)) / 2, h / 2 + 14, 0xFFFFD25A, true);
        }
    }

    /** The cyborg's blade went through somebody. In his hour he is seen there for a moment, just past him. */
    private static void slashed(Wire.Slash s) {
        MinecraftClient client = MinecraftClient.getInstance();
        Lines.slash(s.to(), s.lasts());
        if (!s.image() || client.world == null || !(client.world.getEntityById(s.from()) instanceof Entity from) || !(client.world.getEntityById(s.to()) instanceof Entity to)) return;
        Vec3d way = to.getPos().subtract(from.getPos()).multiply(1, 0, 1);
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z)) + ((s.to() & 1) == 0 ? 70 : -70);
        Echo.wish(s.from(), to.getPos().add(Vec3d.fromPolar(0, yaw).multiply(to.getWidth() * .5 + .75)), yaw);
    }

    static void register() {
        KeyBindingHelper.registerKeyBinding(STANCE);
        KeyBindingHelper.registerKeyBinding(STEP);
        KatanaItem.raiseGuard = Swordplay::raise;
        ClientTickEvents.END_CLIENT_TICK.register(Swordplay::tick);
        ClientPlayNetworking.registerGlobalReceiver(Wire.State.ID, (state, context) -> receive(state));
        ClientPlayNetworking.registerGlobalReceiver(Wire.Grasp.ID, (g, context) -> Threads.take(g.from(), g.to()));
        ClientPlayNetworking.registerGlobalReceiver(Wire.Splinters.ID, (s, context) -> Splinters.set(s.in(), s.count()));
        ClientPlayNetworking.registerGlobalReceiver(Wire.Rock.ID, (r, context) -> Rifts.rock(r.from(), new Vec3d(r.x(), r.y(), r.z()), r.flight()));
        ClientPlayNetworking.registerGlobalReceiver(Wire.Boulder.ID, (r, context) -> Boulders.boulder(r.from(), new Vec3d(r.x(), r.y(), r.z()), new Vec3d(r.tx(), r.ty(), r.tz()), r.flight()));
        ClientPlayNetworking.registerGlobalReceiver(Wire.Marks.ID, (m, context) -> Lines.mark(m.on(), m.count()));
        ClientPlayNetworking.registerGlobalReceiver(Wire.Slash.ID, (s, context) -> slashed(s));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            VIEWS.clear();
            active = guardKey = false;
        }));
        HudRenderCallback.EVENT.register((g, counter) -> draw(g, MinecraftClient.getInstance()));
    }
}
