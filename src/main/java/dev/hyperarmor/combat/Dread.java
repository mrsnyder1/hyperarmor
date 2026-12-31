package dev.hyperarmor.combat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** What only the black knight does: wounds that keep bleeding, the hand that drags people closer, the fear he spreads, and the execution. */
final class Dread {
    /** Ticks from the sword entering the ground until the cracks burst open. */
    static final int HELD = 16;
    static final double REACH = 8;
    private static final DustParticleEffect BLOOD = new DustParticleEffect(0xA00C08, .8f), GLOW = new DustParticleEffect(0xFF1C10, .7f);

    private final Map<LivingEntity, Integer> bleeding = new HashMap<>(), cowed = new HashMap<>();
    private final List<LivingEntity> held = new ArrayList<>();
    private LivingEntity dragged;
    private int dragTime, burst;
    private Vec3d grave;
    /** For the test's log. */
    int kills;

    /** Bosses and players are never pulled off their feet by force of numbers or killed outright. */
    static boolean great(LivingEntity e) { return e.getType().isIn(ConventionalEntityTypeTags.BOSSES) || e instanceof WardenEntity; }

    /** How much harder a fed sword strikes, and the chop on somebody already wounded. */
    static float weight(Fighter f, Cut cut, LivingEntity e) {
        float w = 1 + .4f * f.charge / 100;
        return cut == Cut.DOOM ? w * (1 + .6f * (1 - MathHelper.clamp(e.getHealth() / e.getMaxHealth(), 0, 1))) : w;
    }

    void struck(Fighter f, Cut cut, List<LivingEntity> met, ServerWorld world) {
        if (met.isEmpty()) return;
        f.gather(9 + 3 * Math.min(met.size() - 1, 3));
        for (LivingEntity e : met) {
            world.spawnParticles(BLOOD, e.getX(), e.getBodyY(.6), e.getZ(), 5, .15, .24, .15, 0);
            if (cut == Cut.DRAG || cut == Cut.DRAG_BACK || cut == Cut.CARVE) bleeding.put(e, 80);
        }
    }

    /** Whoever stands nearest to where he looks is taken hold of. */
    void grasp(ServerPlayerEntity player) {
        Vec3d eye = player.getEyePos(), look = player.getRotationVec(1);
        double best = .93;
        dragged = null;
        for (Entity e : player.getWorld().getOtherEntities(player, player.getBoundingBox().expand(REACH), e -> Kenjutsu.mayHit(player, e))) {
            Vec3d to = e.getBoundingBox().getCenter().subtract(eye);
            double d = to.length(), near = to.normalize().dotProduct(look);
            if (d > REACH || near < best || !player.canSee(e)) continue;
            best = near;
            dragged = (LivingEntity) e;
        }
        dragTime = 0;
        Kenjutsu.sound(player, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.4f, .8f);
        if (dragged == null) return;
        dragged.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 4, false, false), player);
        Kenjutsu.sound(dragged, SoundEvents.BLOCK_CHAIN_PLACE, .9f, .6f);
        Wire.Grasp news = new Wire.Grasp(player.getId(), dragged.getId());
        for (ServerPlayerEntity p : PlayerLookup.tracking(player)) if (p != player && ServerPlayNetworking.canSend(p, Wire.Grasp.ID)) ServerPlayNetworking.send(p, news);
        if (ServerPlayNetworking.canSend(player, Wire.Grasp.ID)) ServerPlayNetworking.send(player, news);
    }

    /** The sword is in the ground: everybody near is held where they stand. */
    void plunge(ServerPlayerEntity player) {
        Vec3d ahead = Vec3d.fromPolar(0, player.getYaw());
        grave = player.getPos().add(ahead.multiply(.55));
        burst = HELD;
        held.clear();
        for (Entity e : around(player, Cut.EXECUTION.reach)) {
            LivingEntity l = (LivingEntity) e;
            if (!great(l)) held.add(l);
            l.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, HELD + 10, 5, false, false), player);
        }
        Kenjutsu.sound(player, SoundEvents.ITEM_MACE_SMASH_GROUND, .8f, .6f);
        Kenjutsu.sound(player, SoundEvents.BLOCK_BELL_RESONATE, .9f, .5f);
    }

    private List<Entity> around(ServerPlayerEntity player, double radius) {
        return player.getWorld().getOtherEntities(player, new Box(grave, grave).expand(radius, 1.8, radius), e -> Kenjutsu.mayHit(player, e) && e.getPos().subtract(grave).horizontalLength() - e.getWidth() / 2 <= radius && player.canSee(e));
    }

    private void erupt(ServerPlayerEntity player, Fighter f) {
        ServerWorld world = player.getServerWorld();
        for (Entity e : around(player, Cut.EXECUTION.reach)) {
            LivingEntity l = (LivingEntity) e;
            boolean doomed = !great(l) && !(l instanceof PlayerEntity) && l.getHealth() <= l.getMaxHealth() * .25f;
            Kenjutsu.hurt(player, l, Cut.EXECUTION, doomed ? l.getMaxHealth() * 20 : Kenjutsu.base(player, Cut.EXECUTION), 0);
            world.spawnParticles(BLOOD, l.getX(), l.getBodyY(.5), l.getZ(), 24, .25, .5, .25, 0);
            world.spawnParticles(ParticleTypes.LARGE_SMOKE, l.getX(), l.getY() + .1, l.getZ(), 6, .2, .1, .2, .02);
            if (l.isAlive()) l.addVelocity(0, .28, 0);
            else {
                kills++;
                player.heal(4);
                for (int i = 1; i < 12; i++) {        // what is left of them goes into the sword
                    Vec3d at = l.getPos().add(0, .9, 0).lerp(grave.add(0, .7, 0), i / 12.0);
                    world.spawnParticles(GLOW, at.x, at.y, at.z, 2, .04, .04, .04, 0);
                }
            }
        }
        Kenjutsu.sound(player, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), .55f, .6f);
        Kenjutsu.sound(player, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 2, .6f);
        held.clear();
    }

    void tick(ServerPlayerEntity player, Fighter f, boolean active) {
        ServerWorld world = player.getServerWorld();
        for (Iterator<Map.Entry<LivingEntity, Integer>> i = bleeding.entrySet().iterator(); i.hasNext();) {
            Map.Entry<LivingEntity, Integer> b = i.next();
            LivingEntity e = b.getKey();
            int left = b.getValue() - 1;
            b.setValue(left);
            if (left % 16 == 0 && e.isAlive() && e.getWorld() == world) {
                Vec3d was = e.getVelocity();
                e.timeUntilRegen = 0;
                e.damage(world, player.getDamageSources().indirectMagic(player, player), 1.2f);
                e.setVelocity(was);       // a wound pushes nobody
                world.spawnParticles(BLOOD, e.getX(), e.getBodyY(.55), e.getZ(), 5, .12, .2, .12, 0);
            }
            if (left <= 0 || !e.isAlive()) i.remove();
        }
        if (dragged != null) drag(player, world);
        if (burst > 0) {
            for (LivingEntity e : held) {
                e.setVelocity(0, Math.min(e.getVelocity().y, 0), 0);
                e.velocityModified = true;
            }
            if (player.isAlive() && active && f.cut == Cut.EXECUTION) {
                if (--burst == 0) erupt(player, f);
            } else {
                burst = 0;
                held.clear();
            }
        }
        if (active) menace(player, f, world);
        else cowed.clear();
    }

    private void drag(ServerPlayerEntity player, ServerWorld world) {
        dragTime++;
        if (!dragged.isAlive() || dragged.getWorld() != world || dragTime > 22) {
            dragged = null;
            return;
        }
        if (dragTime < 7 || great(dragged) || dragged.getWidth() > 1.9f) return;        // the hand closes first; the greatest are only slowed
        Vec3d way = player.getPos().add(Vec3d.fromPolar(0, player.getYaw()).multiply(1.5 + dragged.getWidth() / 2)).subtract(dragged.getPos());
        double far = way.horizontalLength();
        if (far < .35) {
            dragged.setVelocity(0, dragged.getVelocity().y, 0);
            dragged.velocityModified = true;
            dragged = null;
            return;
        }
        double pace = Math.min(far * .45, .95);
        dragged.setVelocity(way.x / far * pace, MathHelper.clamp(way.y * .4, -.3, .42) + (dragged.isOnGround() ? .08 : -.02), way.z / far * pace);
        dragged.velocityModified = true;
        dragged.fallDistance = 0;
    }

    /** A full sword is felt: the lesser of his enemies falter, some give ground for a moment, never taking their eyes off him. */
    private void menace(ServerPlayerEntity player, Fighter f, ServerWorld world) {
        cowed.entrySet().removeIf(c -> {
            LivingEntity e = c.getKey();
            c.setValue(c.getValue() - 1);
            Vec3d away = e.getPos().subtract(player.getPos()).multiply(1, 0, 1);
            if (c.getValue() > 100 && e.isAlive() && e.isOnGround() && away.lengthSquared() > .01) {
                away = away.normalize().multiply(.10);
                e.setVelocity(away.x, e.getVelocity().y, away.z);
            }
            return c.getValue() <= 0 || !e.isAlive();
        });
        if (f.charge < 100) return;
        if (player.age % 34 == 0) player.playSoundToPlayer(SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.PLAYERS, .55f, .7f);
        if (player.age % 10 != 0) return;
        for (HostileEntity e : world.getEntitiesByClass(HostileEntity.class, player.getBoundingBox().expand(6, 2, 6), e -> e.isAlive() && e.getMaxHealth() <= 30 && !great(e) && e.getTarget() == player && !cowed.containsKey(e))) {
            boolean yields = player.getRandom().nextFloat() < .5f;
            cowed.put(e, yields ? 125 : 100);      // it steps back for the first 25 ticks, then finds its courage again
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, yields ? 30 : 45, 2, false, false), player);
        }
    }

    boolean fears(LivingEntity e) { return cowed.getOrDefault(e, 0) > 100; }

    void forget() {
        bleeding.clear();
        cowed.clear();
        held.clear();
        dragged = null;
        burst = 0;
    }
}
