package dev.hyperarmor.combat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** What only the quartz knight does: splinters that stay in whoever he cuts until he breaks them, shots sent back where they came from, and a likeness of himself that draws the others off. */
final class Prism {
    /** The most splinters one body holds, and the ticks they stay in. */
    static final int MOST = 6, STAYS = 240;
    /** Ticks a likeness stands, and how long somebody has to be at it to break it. */
    static final int STANDS = 70, TOUCH = 9;
    /** How far the ringing sword is heard. */
    static final double HEARD = 16;
    private static final BlockStateParticleEffect DUST = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.QUARTZ_BLOCK.getDefaultState());

    private static final class Wound { int count, left; }

    private final Map<LivingEntity, Wound> wounds = new HashMap<>();
    private final Map<ProjectileEntity, Vec3d> thrown = new HashMap<>();
    private final Set<MobEntity> fooled = new HashSet<>();
    private Vec3d likeness;
    private ServerWorld where;
    private int stands, touched;
    /** For the test's log. */
    int returned, deceived;

    int in(LivingEntity e) { return wounds.get(e) instanceof Wound w ? w.count : 0; }

    private static void tell(ServerPlayerEntity player, LivingEntity e, int count) {
        Wire.Splinters news = new Wire.Splinters(e.getId(), count);
        Set<ServerPlayerEntity> all = new HashSet<>(PlayerLookup.tracking(e));
        all.add(player);
        if (e instanceof ServerPlayerEntity self) all.add(self);
        for (ServerPlayerEntity p : all) if (ServerPlayNetworking.canSend(p, Wire.Splinters.ID)) ServerPlayNetworking.send(p, news);
    }

    void plant(ServerPlayerEntity player, Fighter f, LivingEntity e, int n) {
        if (!e.isAlive()) return;
        Wound w = wounds.computeIfAbsent(e, k -> new Wound());
        int was = w.count;
        w.count = Math.min(MOST, was + n);
        w.left = STAYS;
        f.gather(5 * (w.count - was) + 2);
        tell(player, e, w.count);
        player.getServerWorld().spawnParticles(DUST, e.getX(), e.getBodyY(.6), e.getZ(), 5, .2, .3, .2, .05);
        Kenjutsu.sound(e, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, .9f, .8f + .15f * w.count);
    }

    /** All the splinters in one body burst at once. Returns how many there were. */
    private int shatter(ServerPlayerEntity player, LivingEntity e, float each) {
        Wound w = wounds.remove(e);
        if (w == null) return 0;
        ServerWorld world = player.getServerWorld();
        e.timeUntilRegen = 0;
        e.damage(world, player.getDamageSources().indirectMagic(player, player), each * w.count);
        world.spawnParticles(DUST, e.getX(), e.getBodyY(.6), e.getZ(), 12 * w.count, .3, .45, .3, .2);
        world.spawnParticles(ParticleTypes.END_ROD, e.getX(), e.getBodyY(.6), e.getZ(), 3 * w.count, .15, .25, .15, .12);
        Kenjutsu.sound(e, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 1.3f, .6f + .06f * w.count);
        tell(player, e, 0);
        return w.count;
    }

    void struck(ServerPlayerEntity player, Fighter f, Cut cut, List<LivingEntity> met) {
        for (LivingEntity e : met) if (e instanceof MobEntity m) fooled.remove(m);        // whoever is cut knows which one is real
        for (LivingEntity e : met) switch (cut) {
            case SUNDER, SCATTER -> {
                int n = shatter(player, e, cut == Cut.SUNDER ? 2.2f : 1.6f);
                if (n == 0) plant(player, f, e, 1);
                else {
                    f.gather(3 * n);
                    if (cut == Cut.SCATTER) for (LivingEntity near : around(player, e.getPos(), 3.5)) if (!met.contains(near)) plant(player, f, near, 1);
                }
            }
            case NEEDLE -> plant(player, f, e, 2);
            default -> plant(player, f, e, 1);
        }
    }

    private static List<LivingEntity> around(ServerPlayerEntity player, Vec3d at, double radius) {
        List<LivingEntity> all = new ArrayList<>();
        for (Entity e : player.getServerWorld().getOtherEntities(player, new Box(at, at).expand(radius, 2, radius), e -> Kenjutsu.mayHit(player, e)))
            if (e.getPos().subtract(at).horizontalLength() - e.getWidth() / 2 <= radius) all.add((LivingEntity) e);
        return all;
    }

    /** The sword rings, and every splinter answers it, however far off its bearer has got. */
    void ring(ServerPlayerEntity player, Fighter f) {
        ServerWorld world = player.getServerWorld();
        for (LivingEntity e : around(player, player.getPos(), Cut.RESONANCE.reach)) {
            if (!player.canSee(e)) continue;
            Kenjutsu.hurt(player, e, Cut.RESONANCE, Kenjutsu.base(player, Cut.RESONANCE), 0);
            e.takeKnockback(.6, player.getX() - e.getX(), player.getZ() - e.getZ());
        }
        for (LivingEntity e : List.copyOf(wounds.keySet())) {
            if (!e.isAlive() || e.getWorld() != world || e.squaredDistanceTo(player) > HEARD * HEARD) continue;
            shatter(player, e, 5);
            e.addVelocity(0, .25, 0);
            e.velocityModified = true;
        }
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24;
            for (double r = 1.2; r < 5; r += 1.2) world.spawnParticles(ParticleTypes.END_ROD, player.getX() + Math.cos(a) * r, player.getY() + 1.1, player.getZ() + Math.sin(a) * r, 0, Math.cos(a), 0, Math.sin(a), .22);
        }
        Kenjutsu.sound(player, SoundEvents.BLOCK_BELL_USE, 1.6f, 1.7f);
        Kenjutsu.sound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 2, 1.2f);
    }

    /** A shot meets the raised stone and goes back the way it came. The game first lets it bounce, so it is sent off at the end of the tick. */
    boolean returns(ServerPlayerEntity player, Fighter f, Entity from) {
        if (!(from instanceof ProjectileEntity shot)) return false;
        double pace = Math.max(shot.getVelocity().length(), 1.2);
        Entity owner = shot.getOwner();
        Vec3d to = owner != null && owner != player && owner.isAlive() ? new Vec3d(owner.getX(), owner.getBodyY(.6), owner.getZ()).subtract(player.getEyePos()) : shot.getVelocity().multiply(-1);
        if (to.lengthSquared() < 1e-4) to = player.getRotationVec(1);
        double far = to.horizontalLength();
        thrown.put(shot, to.normalize().multiply(pace).add(0, Math.min(far * .025 / pace, .35), 0));
        f.gather(12);
        f.spend(6);
        Vec3d at = player.getEyePos().add(player.getRotationVec(1).multiply(.7));
        player.getServerWorld().spawnParticles(DUST, at.x, at.y - .2, at.z, 14, .2, .2, .2, .1);
        Kenjutsu.sound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, 1.4f, 1.5f);
        return true;
    }

    /** Leaves himself standing where he was. Whoever was after him now is after that. */
    void leave(ServerPlayerEntity player) {
        if (stands > 0) fall(player, null);
        where = player.getServerWorld();
        likeness = player.getPos();
        stands = STANDS;
        touched = 0;
        fooled.clear();
        for (MobEntity m : where.getEntitiesByClass(MobEntity.class, player.getBoundingBox().expand(18, 6, 18), m -> m.isAlive() && m.getTarget() == player && !Dread.great(m))) fooled.add(m);
        deceived = fooled.size();
        Kenjutsu.sound(player, SoundEvents.BLOCK_AMETHYST_CLUSTER_PLACE, 1.4f, .7f);
    }

    private void fall(ServerPlayerEntity player, Fighter f) {
        stands = 0;
        fooled.clear();
        where.spawnParticles(DUST, likeness.x, likeness.y + 1, likeness.z, 160, .3, .55, .3, .22);
        where.spawnParticles(ParticleTypes.END_ROD, likeness.x, likeness.y + 1, likeness.z, 24, .25, .5, .25, .12);
        where.playSound(null, likeness.x, likeness.y + 1, likeness.z, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, net.minecraft.sound.SoundCategory.PLAYERS, 2, .55f);
        if (f == null || player.getServerWorld() != where) return;
        for (LivingEntity e : around(player, likeness, 3)) {
            Kenjutsu.hurt(player, e, Cut.ETCH, 3, 0);
            plant(player, f, e, 2);
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 2, false, false), player);
        }
    }

    /** True when the likeness has just gone and everybody should be told. */
    boolean tick(ServerPlayerEntity player, Fighter f, boolean active) {
        thrown.forEach((shot, way) -> {
            if (shot.isRemoved()) return;
            Vec3d at = player.getEyePos().add(way.normalize().multiply(.9)).add(0, -.1, 0);
            shot.setOwner(player);
            shot.setPosition(at);
            shot.setVelocity(way);
            shot.velocityModified = true;
            returned++;
        });
        thrown.clear();
        for (var i = wounds.entrySet().iterator(); i.hasNext();) {
            var w = i.next();
            if (w.getKey().isAlive() && !w.getKey().isRemoved() && --w.getValue().left > 0) continue;
            tell(player, w.getKey(), 0);
            i.remove();
        }
        if (stands <= 0) return false;
        boolean met = false;
        for (var i = fooled.iterator(); i.hasNext();) {
            MobEntity m = i.next();
            if (!m.isAlive() || m.getWorld() != where) {
                i.remove();
                continue;
            }
            m.setTarget(null);
            m.getLookControl().lookAt(likeness.x, likeness.y + 1.5, likeness.z);
            if (m.getPos().subtract(likeness).horizontalLength() - m.getWidth() / 2 < 1.1) {
                m.getNavigation().stop();
                if (touched % 5 == 4) m.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                met = true;
            } else if (stands % 8 == 0) m.getNavigation().startMovingTo(likeness.x, likeness.y, likeness.z, 1.1);
        }
        if (met) touched++;
        if (--stands > 0 && touched < TOUCH) return false;
        fall(player, active ? f : null);
        return true;
    }

    void forget() {
        wounds.clear();
        thrown.clear();
        fooled.clear();
        stands = 0;
        where = null;
    }
}
