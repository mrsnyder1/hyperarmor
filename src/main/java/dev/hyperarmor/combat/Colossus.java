package dev.hyperarmor.combat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** What only the stone golem does: he makes the ground shake, throws a boulder out of it, and his moss grows back over the cracks when he is left alone. Nothing here breaks or places a block. */
public final class Colossus {
    /** Ticks until the boulder leaves his hands, and until these are free again. */
    public static final int RELEASE = 13, THROW = 21;
    /** The rings of the quake: how far out, and ticks between them. */
    public static final double[] RINGS = {1.7, 3.6, 5.5};
    public static final int APART = 4;
    private static final double FAR = 22;
    private static final BlockStateParticleEffect STONE = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.COBBLED_DEEPSLATE.getDefaultState()), MOSS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.MOSS_BLOCK.getDefaultState());

    private static final class Boulder {
        final Vec3d from, to;
        final int flight;
        int time;

        Boulder(Vec3d from, Vec3d to, int flight) {
            this.from = from;
            this.to = to;
            this.flight = flight;
        }
    }

    private final List<Boulder> boulders = new ArrayList<>();
    private final Set<Entity> shaken = new HashSet<>();
    private ServerWorld where;
    private Vec3d middle;
    private int quake = -1;
    private boolean lifts;
    private long hurtAt = Long.MIN_VALUE / 2;
    /** For the test's log. */
    int thrown, met, healed;

    /** The more they have hit him, the harder he hits. */
    static float weight(Fighter f) { return 1 + .30f * f.charge / 100; }

    /** Where a boulder is after that share of its way. */
    public static Vec3d way(Vec3d from, Vec3d to, double t) { return from.lerp(to, t).add(0, 4 * t * (1 - t) * from.distanceTo(to) * .07, 0); }

    private static void at(ServerWorld w, Vec3d p, SoundEvent s, float volume, float pitch) { w.playSound(null, p.x, p.y, p.z, s, SoundCategory.PLAYERS, volume, pitch); }

    void struck(ServerPlayerEntity player, Fighter f, Cut cut, List<LivingEntity> hit) {
        ServerWorld world = player.getServerWorld();
        if (!hit.isEmpty()) f.gather(8 + 3 * Math.min(hit.size() - 1, 3));
        for (LivingEntity e : hit) {
            world.spawnParticles(STONE, e.getX(), e.getBodyY(.6), e.getZ(), 10, .2, .25, .2, .12);
            if (cut == Cut.CLAP && !Dread.great(e)) {       // deaf and dizzy
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 4, false, false), player);
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 30, 1, false, false), player);
            }
        }
        if (!hit.isEmpty()) Kenjutsu.sound(player, SoundEvents.ENTITY_IRON_GOLEM_ATTACK, .9f, .65f);
        if (cut == Cut.CLAP) {
            Vec3d p = player.getEyePos().add(Vec3d.fromPolar(0, player.getYaw()).multiply(1.1));
            world.spawnParticles(ParticleTypes.CLOUD, p.x, p.y - .3, p.z, 14, .1, .25, .1, .16);
            Kenjutsu.sound(player, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), .5f, 1.7f);
        }
        if (cut != Cut.POUND) return;
        Vec3d at = player.getPos().add(Vec3d.fromPolar(0, player.getYaw()).multiply(1.3));
        for (LivingEntity e : Caldera.around(player, at, 2.8, 1.8)) {
            if (hit.contains(e) || !player.canSee(e)) continue;
            double far = Math.max(0, e.getPos().subtract(at).horizontalLength() - e.getWidth() / 2);
            if (!Kenjutsu.hurt(player, e, cut, Kenjutsu.base(player, cut) * weight(f) * .5f * (float) (1 - .4 * far / 2.8), 0)) continue;
            fling(e, player.getPos(), .5, .3);
            f.gather(4);
        }
        world.spawnParticles(STONE, at.x, at.y + .15, at.z, 60, .9, .1, .9, .2);
        world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y + .1, at.z, 12, .7, .05, .7, .05);
        at(world, at, SoundEvents.ITEM_MACE_SMASH_GROUND, 1.1f, .6f);
    }

    private static void fling(LivingEntity e, Vec3d from, double away, double up) {
        if (Dread.great(e)) return;
        e.takeKnockback(away, from.x - e.getX(), from.z - e.getZ());
        e.addVelocity(0, up, 0);
        e.velocityModified = true;
    }

    /** Both fists are in the ground. */
    void quake(ServerPlayerEntity player) {
        where = player.getServerWorld();
        middle = player.getPos();
        quake = 0;
        shaken.clear();
        Kenjutsu.sound(player, SoundEvents.ITEM_MACE_SMASH_GROUND_HEAVY, 1.4f, .5f);
        Kenjutsu.sound(player, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), .9f, .5f);
    }

    private void ring(ServerPlayerEntity player, int n) {
        double r = RINGS[n];
        for (LivingEntity e : Caldera.around(player, middle, r + .95, 2)) {
            if (shaken.contains(e) || !player.canSee(e)) continue;
            shaken.add(e);
            Kenjutsu.hurt(player, e, Cut.QUAKE, Kenjutsu.base(player, Cut.QUAKE) * (1 - .15f * n), 0);
            fling(e, middle, .45, .52);
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 50, 2, false, false), player);
        }
        for (int i = 0; i < 10 + 6 * n; i++) {
            double a = i * Math.PI * 2 / (10 + 6 * n), x = middle.x + Math.cos(a) * r, z = middle.z + Math.sin(a) * r, y = Caldera.floor(where, x, middle.y, z);
            if (Double.isNaN(y)) continue;
            where.spawnParticles(STONE, x, y + .2, z, 9, .25, .2, .25, .2);
            if (i % 3 == 0) where.spawnParticles(MOSS, x, y + .4, z, 4, .2, .2, .2, .1);
        }
        at(where, middle, SoundEvents.BLOCK_DEEPSLATE_BREAK, 2, .5f);
        at(where, middle, SoundEvents.ITEM_MACE_SMASH_GROUND, 1, .55f - .05f * n);
    }

    /** He bends down for a piece of the ground. */
    void lift(ServerPlayerEntity player) {
        lifts = true;
        where = player.getServerWorld();
        Vec3d p = player.getPos().add(Vec3d.fromPolar(0, player.getYaw()).multiply(.8));
        where.spawnParticles(STONE, p.x, p.y + .1, p.z, 30, .3, .1, .3, .12);
        Kenjutsu.sound(player, SoundEvents.BLOCK_ROOTED_DIRT_BREAK, 1.4f, .6f);
        Kenjutsu.sound(player, SoundEvents.BLOCK_DEEPSLATE_BREAK, 1.4f, .6f);
    }

    private void release(ServerPlayerEntity player) {
        lifts = false;
        Vec3d eye = player.getEyePos(), look = player.getRotationVec(1), from = eye.add(Vec3d.fromPolar(0, player.getYaw()).multiply(.7)).add(0, .25, 0), end = eye.add(look.multiply(FAR));
        HitResult wall = where.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getPos();
        else {      // it does not fly for ever
            BlockHitResult ground = where.raycast(new RaycastContext(end, end.add(0, -30, 0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
            end = ground.getPos();
        }
        double near = end.squaredDistanceTo(eye);
        for (Entity e : where.getOtherEntities(player, new Box(eye, end).expand(1), e -> Kenjutsu.mayHit(player, e))) {
            var hit = e.getBoundingBox().expand(.35).raycast(eye, eye.add(look.multiply(FAR)));
            if (hit.isPresent() && hit.get().squaredDistanceTo(eye) < near) {
                near = hit.get().squaredDistanceTo(eye);
                end = e.getPos().add(0, e.getHeight() * .55, 0);
            }
        }
        Boulder b = new Boulder(from, end, MathHelper.clamp((int) Math.round(from.distanceTo(end) / 1.15), 3, 30));
        boulders.add(b);
        thrown++;
        tell(player, from, end, b.flight);
        Kenjutsu.sound(player, SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 1, .5f);
        Kenjutsu.sound(player, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, .8f, .5f);
    }

    private static void tell(ServerPlayerEntity player, Vec3d from, Vec3d to, int flight) {
        Wire.Boulder news = new Wire.Boulder(player.getId(), from.x, from.y, from.z, to.x, to.y, to.z, flight);
        Set<ServerPlayerEntity> all = new HashSet<>(PlayerLookup.tracking(player));
        all.add(player);
        for (ServerPlayerEntity p : all) if (ServerPlayNetworking.canSend(p, Wire.Boulder.ID)) ServerPlayNetworking.send(p, news);
    }

    /** One tick of its way; false once it has burst. */
    private boolean fly(ServerPlayerEntity player, Fighter f, Boulder b) {
        Vec3d was = way(b.from, b.to, b.time / (double) b.flight), now = way(b.from, b.to, ++b.time / (double) b.flight), stop = b.time >= b.flight ? now : null;
        BlockHitResult wall = where.raycast(new RaycastContext(was, now, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) stop = wall.getPos();
        for (Entity e : where.getOtherEntities(player, new Box(was, now).expand(.5), e -> Kenjutsu.mayHit(player, e)))
            if (e.getBoundingBox().expand(.3).raycast(was, now).isPresent() || e.getBoundingBox().expand(.3).contains(now)) stop = now;
        if (stop == null) return true;
        Vec3d at = stop;
        for (LivingEntity e : Caldera.around(player, at.add(0, -.8, 0), 2.1, 2.2)) {
            double far = Math.max(0, e.getPos().subtract(at).horizontalLength() - e.getWidth() / 2);
            if (!Kenjutsu.hurt(player, e, Cut.POUND, Kenjutsu.base(player, Cut.JOLT) * weight(f) * 1.1f * (float) (1 - .5 * far / 2.1), 0)) continue;
            fling(e, b.from, .8, .22);
            f.gather(9);
            met++;
        }
        where.spawnParticles(STONE, at.x, at.y, at.z, 80, .35, .3, .35, .3);
        where.spawnParticles(MOSS, at.x, at.y, at.z, 20, .3, .3, .3, .2);
        at(where, at, SoundEvents.BLOCK_DEEPSLATE_BREAK, 2, .5f);
        at(where, at, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), .5f, 1.1f);
        tell(player, at, at, 0);
        return false;
    }

    /** Something has got through to him, or into his arms: it all adds to his weight. */
    void bears(ServerPlayerEntity player, Fighter f, float amount, boolean caught) {
        hurtAt = player.getServerWorld().getTime();
        f.gather(Math.min(amount, 12) * (caught ? 3 : 1.5f));
        Vec3d p = player.getEyePos().add(player.getRotationVec(1).multiply(.5));
        player.getServerWorld().spawnParticles(STONE, p.x, p.y - .3, p.z, 8, .2, .25, .2, .08);
        Kenjutsu.sound(player, SoundEvents.BLOCK_DEEPSLATE_HIT, 1.5f, .6f);
    }

    void tick(ServerPlayerEntity player, Fighter f, boolean active) {
        if (where != null && where != player.getServerWorld() || !player.isAlive()) forget();
        if (active) {
            f.forgets();
            if (f.broken > 0) lifts = false;
            if (lifts && f.stepTime >= RELEASE) release(player);
            // left alone, the moss closes over the cracks, twice as fast in the rain
            long quiet = player.getServerWorld().getTime() - hurtAt;
            boolean wet = player.isTouchingWaterOrRain();
            if (quiet > 140 && player.getHealth() < player.getMaxHealth() && player.age % (wet ? 20 : 40) == 0) {
                player.heal(1);
                healed++;
                player.getServerWorld().spawnParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getBodyY(.75), player.getZ(), 5, .35, .4, .35, 0);
                Kenjutsu.sound(player, SoundEvents.BLOCK_MOSS_PLACE, .5f, .9f);
            }
        } else lifts = false;
        if (where == null) return;
        if (quake >= 0) {
            if (quake % APART == 0) ring(player, quake / APART);
            if (++quake > APART * (RINGS.length - 1)) quake = -1;
        }
        boulders.removeIf(b -> !fly(player, f, b));
    }

    void forget() {
        boulders.clear();
        shaken.clear();
        quake = -1;
        lifts = false;
        where = null;
    }
}
