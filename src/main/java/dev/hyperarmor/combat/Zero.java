package dev.hyperarmor.combat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** What only the cyborg does: he marks whoever he fights and strikes the marked harder, goes through people instead of around them, and in his hour holds everybody still while he cuts them one after the other. */
public final class Zero {
    /** Ticks a blink carries him, and those he needs to cool down. */
    public static final int BLINK = 4, HOT = 70;
    /** The most marks one body bears, and the ticks they stay. */
    static final int MOST = 5, STAYS = 240;
    /** In his hour: the first cut, the ticks between two, and how many there are at most. */
    private static final int FIRST = 11, EACH = 3, CUTS = 10;
    private static final DustParticleEffect SPARK = new DustParticleEffect(0x35C8FF, .7f);

    private static final class Mark { int count, left; }

    private final Map<LivingEntity, Mark> marks = new HashMap<>();
    private final Set<Entity> met = new HashSet<>(), held = new HashSet<>();
    private final List<LivingEntity> turn = new ArrayList<>();
    private Vec3d last;
    private ServerWorld where;
    /** For the test's log. */
    int stopped, passed, cut;

    int on(LivingEntity e) { return marks.get(e) instanceof Mark m ? m.count : 0; }

    /** Is this one held fast in his hour? */
    boolean holds(Entity e) { return e != null && held.contains(e); }

    /** The better he knows somebody, the harder; most of all with a stroke that spends the marks. */
    float weight(Fighter f, Cut cut, LivingEntity e) { return (1 + on(e) * (spends(cut) ? .26f : .06f)) * (f.hot > 0 ? .7f : 1); }

    private static boolean spends(Cut cut) { return cut == Cut.UNSHEATHE || cut == Cut.SEVER; }

    private static void tell(ServerPlayerEntity player, LivingEntity e, CustomPayload news) {
        Set<ServerPlayerEntity> all = new HashSet<>(PlayerLookup.tracking(e));
        all.add(player);
        if (e instanceof ServerPlayerEntity self) all.add(self);
        for (ServerPlayerEntity p : all) if (ServerPlayNetworking.canSend(p, news.getId())) ServerPlayNetworking.send(p, news);
    }

    void mark(ServerPlayerEntity player, LivingEntity e, int n) {
        if (!e.isAlive()) return;
        Mark m = marks.computeIfAbsent(e, k -> new Mark());
        int was = m.count;
        m.count = Math.min(MOST, was + n);
        m.left = STAYS;
        if (m.count == was) return;
        tell(player, e, new Wire.Marks(e.getId(), m.count));
        Kenjutsu.sound(e, SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), .35f, .9f + .2f * m.count);
    }

    private int spend(ServerPlayerEntity player, LivingEntity e) {
        Mark m = marks.remove(e);
        if (m == null) return 0;
        player.getServerWorld().spawnParticles(SPARK, e.getX(), e.getBodyY(.6), e.getZ(), 6 * m.count, .3, .4, .3, 0);
        player.getServerWorld().spawnParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getBodyY(.6), e.getZ(), 5 * m.count, .2, .3, .2, .3);
        tell(player, e, new Wire.Marks(e.getId(), 0));
        return m.count;
    }

    void struck(ServerPlayerEntity player, Fighter f, Cut cut, List<LivingEntity> met) {
        if (!met.isEmpty()) f.gather(7 + 2 * Math.min(met.size() - 1, 3));
        for (LivingEntity e : met) {
            if (!spends(cut)) mark(player, e, 1);
            else if (spend(player, e) > 0) tell(player, e, new Wire.Slash(player.getId(), e.getId(), 5, false));
        }
    }

    /** The raised blade meets a shot; the game lets it bounce off and drop. */
    boolean parries(ServerPlayerEntity player, Fighter f, Entity from) {
        if (!(from instanceof ProjectileEntity shot)) return false;
        f.gather(4);
        f.spend(4);
        stopped++;
        if (shot.getOwner() instanceof LivingEntity archer && archer != player) mark(player, archer, 1);
        Vec3d at = player.getEyePos().add(player.getRotationVec(1).multiply(.7));
        player.getServerWorld().spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y - .15, at.z, 14, .1, .1, .1, .35);
        Kenjutsu.sound(player, SoundEvents.ITEM_TRIDENT_HIT, .8f, 1.9f);
        return true;
    }

    void blink(ServerPlayerEntity player) {
        met.clear();
        passed = 0;
        last = player.getPos();
        where = player.getServerWorld();
        Kenjutsu.sound(player, SoundEvents.ITEM_TRIDENT_THROW.value(), 1, 1.7f);
        Kenjutsu.sound(player, SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, .6f, 1.8f);
    }

    /** Everybody between where he was and where he is. */
    private void pass(ServerPlayerEntity player, Fighter f) {
        Vec3d now = player.getPos(), up = new Vec3d(0, player.getHeight() * .5, 0);
        for (Entity e : where.getOtherEntities(player, new Box(last, now.add(0, player.getHeight(), 0)).expand(1), e -> Kenjutsu.mayHit(player, e))) {
            Box b = e.getBoundingBox().expand(.55, .3, .55);
            if (met.contains(e) || !b.contains(now.add(up)) && !b.contains(last.add(up)) && b.raycast(last.add(up), now.add(up)).isEmpty()) continue;
            met.add(e);
            LivingEntity l = (LivingEntity) e;
            if (!Kenjutsu.hurt(player, l, Cut.FLICK, Kenjutsu.base(player, Cut.FLICK) * weight(f, Cut.FLICK, l), 0)) continue;
            passed++;
            f.gather(8);
            mark(player, l, 1);
            tell(player, l, new Wire.Slash(player.getId(), l.getId(), 5, false));
        }
        last = now;
    }

    private static List<LivingEntity> around(ServerPlayerEntity player, double radius) {
        List<LivingEntity> all = new ArrayList<>();
        for (Entity e : player.getServerWorld().getOtherEntities(player, player.getBoundingBox().expand(radius, 3, radius), e -> Kenjutsu.mayHit(player, e)))
            if (e.distanceTo(player) <= radius && player.canSee(e)) all.add((LivingEntity) e);
        all.sort((a, b) -> Double.compare(a.squaredDistanceTo(player), b.squaredDistanceTo(player)));
        return all;
    }

    /** His hour begins: time runs on for him alone. Whoever stands close is marked if he was not yet. */
    private void begin(ServerPlayerEntity player) {
        turn.clear();
        cut = 0;
        for (LivingEntity e : around(player, Cut.ZERO_HOUR.reach)) {
            held.add(e);
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, Cut.ZERO_HOUR.hit + 4, Dread.great(e) ? 3 : 9, false, false), player);
            if (on(e) == 0 && e.distanceTo(player) < 5) mark(player, e, 1);
            if (on(e) > 0 && turn.size() < CUTS) turn.add(e);
        }
        player.getServerWorld().spawnParticles(SPARK, player.getX(), player.getY() + .1, player.getZ(), 60, 2.5, .05, 2.5, 0);
    }

    /** The sword clicks home, and all of it happens at once. */
    void release(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        for (int i = 0; i < Math.min(cut, turn.size()); i++) {
            LivingEntity e = turn.get(i);
            if (!e.isAlive() || e.getWorld() != world) continue;
            Kenjutsu.hurt(player, e, Cut.ZERO_HOUR, Kenjutsu.base(player, Cut.ZERO_HOUR) * (.8f + .45f * on(e)), 0);
            spend(player, e);
            world.spawnParticles(ParticleTypes.SWEEP_ATTACK, e.getX(), e.getBodyY(.6), e.getZ(), 1, 0, 0, 0, 0);
        }
        Kenjutsu.sound(player, SoundEvents.ITEM_ARMOR_EQUIP_IRON.value(), 1.6f, 2);
        Kenjutsu.sound(player, SoundEvents.ITEM_TRIDENT_THUNDER.value(), .35f, 2);
        held.clear();
        turn.clear();
    }

    void tick(ServerPlayerEntity player, Fighter f, boolean active) {
        for (var i = marks.entrySet().iterator(); i.hasNext();) {
            var m = i.next();
            if (m.getKey().isAlive() && !m.getKey().isRemoved() && --m.getValue().left > 0) continue;
            tell(player, m.getKey(), new Wire.Marks(m.getKey().getId(), 0));
            i.remove();
        }
        // the client moves him, and its word comes a little late
        if (last != null && (f.stepTime > BLINK + 3 || !active || where != player.getServerWorld())) last = null;
        if (last != null) pass(player, f);
        if (active && f.hot > 0 && player.age % 4 == 0) player.getServerWorld().spawnParticles(ParticleTypes.WHITE_SMOKE, player.getX(), player.getBodyY(.75), player.getZ(), 1, .18, .2, .18, .02);
        if (!active || f.cut != Cut.ZERO_HOUR) {
            held.clear();
            turn.clear();
            return;
        }
        if (f.time == 0) begin(player);
        for (Entity e : held) {
            e.setVelocity(e.getVelocity().multiply(.15, 1, .15));
            if (e instanceof MobEntity m) m.getNavigation().stop();
        }
        int n = f.time - FIRST;
        if (n < 0 || n % EACH != 0 || n / EACH >= turn.size()) return;
        LivingEntity e = turn.get(n / EACH);
        cut++;
        if (!e.isAlive()) return;
        tell(player, e, new Wire.Slash(player.getId(), e.getId(), Cut.ZERO_HOUR.hit - f.time, true));
        Kenjutsu.sound(e, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, .8f, 1.9f);
    }

    void forget() {
        marks.clear();
        met.clear();
        held.clear();
        turn.clear();
        last = null;
        where = null;
    }
}
