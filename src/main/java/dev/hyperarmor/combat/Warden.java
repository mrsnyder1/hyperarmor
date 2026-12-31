package dev.hyperarmor.combat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** What only the emerald knight does: the shield that keeps the blows it stops and gives them back, the rush behind it, and the wall of crystals. */
final class Warden {
    /** Ticks the crystals stand, their distance from the shield's point, how far round they go (cosine), and how high they reach. */
    static final int STANDS = 80;
    static final double RING = 2.3, ROUND = -.08, TALL = 2.4;
    /** Ticks of the rush, and the most charge one blow of the shield gives back. */
    static final int RUSH = 13;
    private static final float GIVES = 35;
    private static final DustParticleEffect GREEN = new DustParticleEffect(0x36F08A, .8f);

    private final Map<LivingEntity, Integer> stunned = new HashMap<>();
    private final Set<Entity> met = new HashSet<>(), felled = new HashSet<>();
    private float given;
    private Vec3d wall, ahead;
    private ServerWorld where;
    private int stands;
    /** For the test's log. */
    int turned, down;

    /** The share of a full gift the shield has to give now, 0-1. */
    static float gift(Fighter f) { return Math.min(f.charge, GIVES) / GIVES; }

    static float weight(Fighter f, Cut cut) { return cut == Cut.BOSS ? 1 + 1.4f * gift(f) : 1; }

    /** Takes the gift out of the shield. A full one is kept whole for the bastion. */
    private static float release(Fighter f) {
        float g = gift(f);
        if (f.charge < 100) f.charge -= GIVES * g;
        return g;
    }

    /** A blow comes in. True when it is to be felt. */
    boolean meets(ServerPlayerEntity player, Fighter f, DamageSource source, float amount, Fighter.Events events, IntConsumer news) {
        Vec3d at = source.getPosition();
        if (amount <= 0 || at == null || f.broken > 0 || !f.guarding && !f.rushing() || source.isIn(DamageTypeTags.BYPASSES_SHIELD)) return true;
        Vec3d to = at.subtract(player.getPos()).multiply(1, 0, 1), look = Vec3d.fromPolar(0, player.getYaw());
        if (to.lengthSquared() > 1e-4 && to.normalize().dotProduct(look) < f.school.front) return true;
        ServerWorld world = player.getServerWorld();
        Vec3d face = player.getPos().add(look.multiply(.75)).add(0, 1.15, 0);
        LivingEntity attacker = source.isDirect() && source.getAttacker() instanceof LivingEntity l ? l : null;
        boolean axe = attacker != null && attacker.disablesShield();
        if (f.guarding && f.deflects() && !axe) {       // met with the shield still rising: they run into it
            f.ki = Math.min(100, f.ki + 10);
            f.gather(MathHelper.clamp(25 + amount * 3, 30, 60));
            world.spawnParticles(GREEN, face.x, face.y, face.z, 26, .28, .34, .28, 0);
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, face.x, face.y, face.z, 18, .1, .1, .1, .35);
            Kenjutsu.sound(player, SoundEvents.ITEM_SHIELD_BLOCK, 1, 1.25f);
            Kenjutsu.sound(player, SoundEvents.BLOCK_BELL_USE, .7f, .75f);
            if (attacker != null) {
                attacker.takeKnockback(.75, -to.x, -to.z);
                stun(player, attacker, 24);
            }
            news.accept(Wire.State.DEFLECT);
            return false;
        }
        f.gather(MathHelper.clamp(amount * 4.5f, 6, 45));
        f.spend(amount * f.school.cost * (f.stance == Stance.RAMPART ? .75f : 1.3f));
        if (amount >= 6 && to.lengthSquared() > 1e-4) {      // it holds, but he gives ground
            player.takeKnockback(Math.min(.12 + amount * .03, .7), to.x, to.z);
            player.velocityModified = true;
        }
        world.spawnParticles(GREEN, face.x, face.y, face.z, 9, .22, .28, .22, 0);
        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, face.x, face.y, face.z, 5, .06, .06, .06, .2);
        Kenjutsu.sound(player, SoundEvents.ITEM_SHIELD_BLOCK, 1, .8f);
        Kenjutsu.sound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.1f, .6f + f.charge / 100);
        if (axe || f.ki <= 0) {
            f.stagger(axe ? 60 : 40, events);
            f.ki = Math.max(f.ki, 25);
            Kenjutsu.sound(player, SoundEvents.ITEM_SHIELD_BREAK, .9f, .8f);
        }
        news.accept(Wire.State.BLOCK);
        return false;
    }

    void struck(ServerPlayerEntity player, Fighter f, Cut cut, List<LivingEntity> hit) {
        if (cut != Cut.BOSS || hit.isEmpty()) return;
        float g = release(f);
        Vec3d look = Vec3d.fromPolar(0, player.getYaw());
        for (LivingEntity e : hit) {
            e.takeKnockback(.45 + .9 * g, -look.x, -look.z);
            stun(player, e, 18 + Math.round(12 * g));
            player.getServerWorld().spawnParticles(GREEN, e.getX(), e.getBodyY(.65), e.getZ(), 6 + Math.round(26 * g), .25, .3, .25, 0);
        }
        Kenjutsu.sound(player, SoundEvents.ITEM_SHIELD_BLOCK, 1, .65f);
        if (g > .3f) Kenjutsu.sound(player, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 1.2f, .7f);
    }

    /** Off balance: for a moment they neither walk nor strike with any force. */
    private void stun(ServerPlayerEntity player, LivingEntity e, int ticks) {
        e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ticks, 5, false, false), player);
        e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, ticks, 2, false, false), player);
        if (!Dread.great(e)) stunned.merge(e, ticks, Math::max);
    }

    /** The shield goes ahead and takes whoever stands there along; a wall behind them ends it. */
    private void rush(ServerPlayerEntity player, Fighter f) {
        if (f.stepTime <= 1) {
            met.clear();
            felled.clear();
            given = release(f);
        }
        ServerWorld world = player.getServerWorld();
        Vec3d way = Vec3d.fromPolar(0, player.getYaw());
        for (Entity e : world.getOtherEntities(player, player.getBoundingBox().expand(.4, 0, .4).offset(way.multiply(.8)), e -> Kenjutsu.mayHit(player, e))) {
            LivingEntity l = (LivingEntity) e;
            if (met.add(e)) {
                Kenjutsu.hurt(player, l, Cut.BOSS, 4 + 7 * given, 0);
                world.spawnParticles(GREEN, e.getX(), e.getBodyY(.6), e.getZ(), 8 + Math.round(20 * given), .25, .3, .25, 0);
                Kenjutsu.sound(player, SoundEvents.ITEM_SHIELD_BLOCK, 1, .7f);
            }
            if (Dread.great(l) || l.getWidth() > 1.9f) continue;
            e.setVelocity(way.x * .56, Math.min(e.getVelocity().y, .02), way.z * .56);
            e.velocityModified = true;
            if (world.isSpaceEmpty(e, e.getBoundingBox().contract(.05).offset(way.multiply(.45)).offset(0, .62, 0)) || !felled.add(e)) continue;
            down++;
            Kenjutsu.hurt(player, l, Cut.BOSS, 4 + 5 * given, 0);
            stun(player, l, 40);
            e.setVelocity(0, 0, 0);
            world.spawnParticles(ParticleTypes.CLOUD, e.getX(), e.getBodyY(.4), e.getZ(), 10, .3, .4, .3, .03);
            Kenjutsu.sound(e, SoundEvents.ITEM_MACE_SMASH_GROUND, .8f, .9f);
        }
    }

    /** The point is in the ground: crystals burst out ahead, throw everybody back and stay. */
    void raise(ServerPlayerEntity player) {
        where = player.getServerWorld();
        ahead = Vec3d.fromPolar(0, player.getYaw());
        wall = player.getPos().add(ahead.multiply(.5));
        stands = STANDS;
        double reach = Cut.BASTION.reach;
        for (Entity e : where.getOtherEntities(player, new Box(wall, wall).expand(reach, 1.8, reach), e -> Kenjutsu.mayHit(player, e))) {
            Vec3d to = e.getPos().subtract(wall).multiply(1, 0, 1);
            double far = Math.max(to.horizontalLength() - e.getWidth() / 2, 0);
            if (far > reach || to.lengthSquared() > .04 && to.normalize().dotProduct(ahead) < ROUND || !player.canSee(e)) continue;
            LivingEntity l = (LivingEntity) e;
            Kenjutsu.hurt(player, l, Cut.BASTION, Kenjutsu.base(player, Cut.BASTION) * (float) (1 - .35 * far / reach), 0);
            if (to.lengthSquared() < .04) to = ahead;
            l.takeKnockback(1.35, -to.x, -to.z);
            l.addVelocity(0, .24, 0);
            l.velocityModified = true;
        }
        splinters(26);
        Kenjutsu.sound(player, SoundEvents.ITEM_MACE_SMASH_GROUND, 1, .8f);
        Kenjutsu.sound(player, SoundEvents.BLOCK_AMETHYST_CLUSTER_PLACE, 2, .5f);
        Kenjutsu.sound(player, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), .4f, 1.4f);
    }

    private void splinters(int each) {
        BlockStateParticleEffect p = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.EMERALD_BLOCK.getDefaultState());
        for (int i = -4; i <= 4; i++) {
            Vec3d at = wall.add(ahead.rotateY((float) (i * Math.PI / 9)).multiply(RING));
            where.spawnParticles(p, at.x, at.y + .8, at.z, each, .22, .6, .22, .12);
        }
    }

    private boolean stops(Vec3d flat) { return flat.lengthSquared() > 1e-4 && flat.normalize().dotProduct(ahead) >= ROUND; }

    /** Nothing hostile comes through from outside. No block is touched: the crystals only push, and arrows fall off them. */
    private void hold(ServerPlayerEntity player) {
        Box around = new Box(wall, wall).expand(RING + 4, 3, RING + 4);
        for (Entity e : new ArrayList<>(where.getOtherEntities(player, around))) {
            if (e.getY() > wall.y + TALL || e.getY() + e.getHeight() < wall.y) continue;
            Vec3d flat = e.getPos().subtract(wall).multiply(1, 0, 1);
            if (e instanceof ProjectileEntity shot) {
                if (shot.getOwner() == player || shot.isRemoved()) continue;
                Vec3d next = flat.add(shot.getVelocity().multiply(1, 0, 1)), v = shot.getVelocity();
                if (v.lengthSquared() < .01 || flat.length() < RING - .15) continue;
                // where its way this tick comes nearest to the shield
                Vec3d way = next.subtract(flat);
                double t = MathHelper.clamp(-flat.dotProduct(way) / Math.max(way.lengthSquared(), 1e-6), 0, 1);
                if (flat.add(way.multiply(t)).length() > RING || !stops(flat)) continue;
                turned++;
                Vec3d edge = wall.add(flat.normalize().multiply(RING + .25));
                where.spawnParticles(GREEN, edge.x, shot.getY(), edge.z, 8, .1, .1, .1, 0);
                where.playSound(null, edge.x, shot.getY(), edge.z, SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, net.minecraft.sound.SoundCategory.PLAYERS, 1, 1.2f);
                if (shot instanceof PersistentProjectileEntity) {
                    shot.setPosition(edge.x, shot.getY(), edge.z);
                    shot.setVelocity(v.multiply(-.08));
                    shot.velocityModified = true;
                } else shot.discard();
                continue;
            }
            if (!Kenjutsu.mayHit(player, e) || e.hasVehicle()) continue;
            double half = e.getWidth() / 2, far = flat.length(), keep = RING + .30 + half;
            if (far >= keep || far < RING - .5 || !stops(flat)) continue;
            Vec3d out = flat.normalize(), to = wall.add(out.multiply(keep)), v = e.getVelocity();
            double in = Math.min(v.x * out.x + v.z * out.z, 0);
            if (where.isSpaceEmpty(e, e.getBoundingBox().offset(to.x - e.getX(), 0, to.z - e.getZ()))) {
                if (e instanceof ServerPlayerEntity) e.requestTeleport(to.x, e.getY(), to.z);
                else e.setPosition(to.x, e.getY(), to.z);
            }
            e.setVelocity(v.x - out.x * in, v.y, v.z - out.z * in);
            e.velocityModified = true;
        }
    }

    void tick(ServerPlayerEntity player, Fighter f, boolean active) {
        for (var i = stunned.entrySet().iterator(); i.hasNext();) {
            var s = i.next();
            LivingEntity e = s.getKey();
            s.setValue(s.getValue() - 1);
            if (e instanceof MobEntity m) m.getNavigation().stop();
            if (s.getValue() <= 0 || !e.isAlive()) i.remove();
        }
        if (active && f.rushing()) rush(player, f);
        if (stands > 0) {
            if (player.getServerWorld() != where) stands = 0;
            else {
                hold(player);
                if (--stands == 0) {
                    splinters(34);
                    where.playSound(null, wall.x, wall.y + 1, wall.z, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, net.minecraft.sound.SoundCategory.PLAYERS, 2, .6f);
                }
            }
        }
    }

    void forget() {
        stunned.clear();
        met.clear();
        felled.clear();
        stands = 0;
        where = null;
    }
}
