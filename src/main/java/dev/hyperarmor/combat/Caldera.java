package dev.hyperarmor.combat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

/** What only the magma knight does: he heats up as he fights, opens the ground with his sword, lets his crust burst, and in the end erupts. Nothing here places a block or sets one on fire. */
public final class Caldera {
    /** Ticks the surge carries him, and those a crack goes on burning. */
    public static final int SURGE = 8, BURNS = 70;
    /** How far the long crack runs and the three short ones, in blocks (it runs one a tick), where they begin, and how far the outer ones turn away, in degrees. */
    public static final int LONG = 8, SHORT = 4;
    public static final double BEGINS = 1.2;
    public static final float FAN = 28;
    private static final int ROCKS = 10;
    private static final BlockStateParticleEffect CRUST = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.MAGMA_BLOCK.getDefaultState()), STONE = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.BASALT.getDefaultState());

    /** Not the game's own lava particle: that one trails black smoke over everything. */
    private static final DustParticleEffect EMBER = new DustParticleEffect(0xFF5A12, .8f);

    private static final class Pool {
        final Vec3d at;
        final double wide;
        int left = BURNS;

        Pool(Vec3d at, double wide) {
            this.at = at;
            this.wide = wide;
        }
    }

    private static final class Run {
        Vec3d at;
        final Vec3d way;
        final Set<Entity> met;
        final Cut cut;
        int left;

        Run(Vec3d at, Vec3d way, int left, Cut cut, Collection<LivingEntity> spared) {
            this.at = at;
            this.way = way;
            this.left = left;
            this.cut = cut;
            met = new HashSet<>(spared);
        }
    }

    private static final class Rock {
        final Vec3d to;
        int wait, flight;

        Rock(Vec3d to, int wait, int flight) {
            this.to = to;
            this.wait = wait;
            this.flight = flight;
        }
    }

    private final List<Pool> pools = new ArrayList<>();
    private final List<Run> runs = new ArrayList<>();
    private final List<Rock> rocks = new ArrayList<>();
    private final Set<Entity> washed = new HashSet<>();
    private ServerWorld where;
    private float kept;
    /** For the test's log. */
    int landed, burnt;
    float burst;

    /** The hotter, the harder. */
    static float weight(Fighter f) { return 1 + .35f * f.charge / 100; }

    /** Height of the floor there, near a known one; not a number where there is none or it is too steep. */
    static double floor(ServerWorld world, double x, double near, double z) {
        for (int d = 1; d >= -1; d--) {
            BlockPos p = BlockPos.ofFloored(x, near + d - .02, z);
            BlockState s = world.getBlockState(p);
            VoxelShape shape = s.getCollisionShape(world, p);
            if (shape.isEmpty()) continue;
            double top = p.getY() + shape.getMax(Direction.Axis.Y);
            return top - near > .6 ? Double.NaN : top;
        }
        return Double.NaN;
    }

    static List<LivingEntity> around(ServerPlayerEntity player, Vec3d at, double radius, double tall) {
        List<LivingEntity> all = new ArrayList<>();
        for (Entity e : player.getServerWorld().getOtherEntities(player, new Box(at.x - radius, at.y - .6, at.z - radius, at.x + radius, at.y + tall, at.z + radius), e -> Kenjutsu.mayHit(player, e)))
            if (e.getPos().subtract(at).horizontalLength() - e.getWidth() / 2 <= radius) all.add((LivingEntity) e);
        return all;
    }

    private static void at(ServerWorld w, Vec3d p, net.minecraft.sound.SoundEvent s, float volume, float pitch) { w.playSound(null, p.x, p.y, p.z, s, SoundCategory.PLAYERS, volume, pitch); }

    void struck(ServerPlayerEntity player, Fighter f, Cut cut, List<LivingEntity> met) {
        ServerWorld world = player.getServerWorld();
        boolean flow = f.stance == Stance.FLOW;
        if (!met.isEmpty()) f.gather(9 + 3 * Math.min(met.size() - 1, 3));
        for (LivingEntity e : met) {
            e.setOnFireFor((flow ? 4 : 2) + (f.charge > 50 ? 2 : 0));
            world.spawnParticles(ParticleTypes.FLAME, e.getX(), e.getBodyY(.6), e.getZ(), 8, .2, .3, .2, .04);
            world.spawnParticles(EMBER, e.getX(), e.getBodyY(.6), e.getZ(), 6, .1, .2, .1, 0);
        }
        if (cut != Cut.RIFT && cut != Cut.TORRENT) return;
        where = world;
        for (int i = -1; i <= 1; i++) {
            if (cut == Cut.RIFT && i != 0) continue;
            Vec3d way = Vec3d.fromPolar(0, player.getYaw() + i * FAN);
            runs.add(new Run(player.getPos().add(way.multiply(BEGINS - 1)), way, cut == Cut.RIFT ? LONG : SHORT, cut, met));
        }
        Vec3d at = player.getPos().add(Vec3d.fromPolar(0, player.getYaw()).multiply(1.6));
        world.spawnParticles(STONE, at.x, at.y + .1, at.z, 24, .4, .1, .4, .1);
        at(world, at, SoundEvents.ITEM_MACE_SMASH_GROUND, cut == Cut.RIFT ? 1 : .6f, .6f);
        at(world, at, SoundEvents.ITEM_FIRECHARGE_USE, .9f, .6f);
    }

    /** One tick of a crack on its way: a block further, and up go those who stand there. */
    private boolean run(ServerPlayerEntity player, Run r) {
        Vec3d next = r.at.add(r.way);
        double y = floor(where, next.x, r.at.y, next.z);
        if (Double.isNaN(y) || Math.abs(y - r.at.y) > 1.1) return false;
        r.at = new Vec3d(next.x, y, next.z);
        pools.add(new Pool(r.at, .6));
        for (LivingEntity e : around(player, r.at, .75, 1.6)) {
            if (!r.met.add(e)) continue;
            Kenjutsu.hurt(player, e, r.cut, Kenjutsu.base(player, r.cut) * (r.cut == Cut.RIFT ? .60f : .45f), 0);
            e.setOnFireFor(4);
            if (!Dread.great(e)) e.addVelocity(0, .32, 0);
            e.velocityModified = true;
        }
        where.spawnParticles(EMBER, r.at.x, r.at.y + .1, r.at.z, 6, .2, .05, .2, 0);
        where.spawnParticles(STONE, r.at.x, r.at.y + .1, r.at.z, 6, .25, .05, .25, .08);
        at(where, r.at, SoundEvents.BLOCK_BASALT_BREAK, 1, .6f);
        return --r.left > 0;
    }

    /** What the crust has taken it throws back when it bursts. */
    void keep(ServerPlayerEntity player, Fighter f, float amount, LivingEntity attacker) {
        kept = Math.min(kept + amount, 30);
        f.gather(amount * 2);
        if (attacker != null) attacker.setOnFireFor(3);
        Vec3d p = player.getEyePos().add(player.getRotationVec(1).multiply(.6));
        player.getServerWorld().spawnParticles(CRUST, p.x, p.y - .3, p.z, 12, .2, .25, .2, .08);
        Kenjutsu.sound(player, SoundEvents.BLOCK_BASALT_HIT, 1.4f, .6f);
    }

    /** The guard comes down. */
    void crack(ServerPlayerEntity player, Fighter f) {
        float was = kept;
        kept = 0;
        if (was <= 0 || f.broken > 0) return;
        burst = Math.min(3 + was * .7f, 16);
        ServerWorld world = player.getServerWorld();
        for (LivingEntity e : around(player, player.getPos(), 3.2, 2)) {
            if (!player.canSee(e)) continue;
            Kenjutsu.hurt(player, e, Cut.QUARRY, burst, 0);
            e.takeKnockback(.5 + burst * .04, player.getX() - e.getX(), player.getZ() - e.getZ());
            e.velocityModified = true;
            e.setOnFireFor(3);
        }
        world.spawnParticles(CRUST, player.getX(), player.getY() + 1.1, player.getZ(), 90, .35, .5, .35, .3);
        world.spawnParticles(EMBER, player.getX(), player.getY() + 1.1, player.getZ(), 30, .3, .4, .3, 0);
        Kenjutsu.sound(player, SoundEvents.BLOCK_BASALT_BREAK, 1.6f, .5f);
        Kenjutsu.sound(player, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), .45f, 1.3f);
    }

    void surge(ServerPlayerEntity player) {
        washed.clear();
        where = player.getServerWorld();
        Kenjutsu.sound(player, SoundEvents.ENTITY_BLAZE_SHOOT, .8f, .6f);
        Kenjutsu.sound(player, SoundEvents.ITEM_BUCKET_EMPTY_LAVA, 1.2f, .8f);
    }

    /** He goes over the ground like a wave of it, and it stays hot behind him. */
    private void wash(ServerPlayerEntity player, Fighter f) {
        double y = floor(where, player.getX(), player.getY(), player.getZ());
        if (!Double.isNaN(y)) pools.add(new Pool(new Vec3d(player.getX(), y, player.getZ()), .7));
        Vec3d way = Vec3d.fromPolar(0, player.getYaw());
        for (LivingEntity e : around(player, player.getPos().add(way.multiply(.6)), 1, 2)) {
            if (!washed.add(e)) continue;
            Kenjutsu.hurt(player, e, Cut.LICK, 5, 0);
            f.gather(8);
            e.setOnFireFor(5);
            Vec3d to = e.getPos().subtract(player.getPos());
            double side = Math.signum(to.x * -way.z + to.z * way.x);
            if (side == 0) side = 1;
            e.takeKnockback(.7, way.z * side, -way.x * side);
            e.velocityModified = true;
        }
        where.spawnParticles(EMBER, player.getX(), player.getY() + .2, player.getZ(), 6, .3, .1, .3, 0);
    }

    /** The sword is in the ground: everything around goes up, and then it comes down again. */
    void erupt(ServerPlayerEntity player) {
        where = player.getServerWorld();
        landed = 0;
        Vec3d middle = player.getPos();
        double reach = Cut.ERUPTION.reach;
        for (LivingEntity e : around(player, middle, reach, 2)) {
            if (!player.canSee(e)) continue;
            double far = Math.max(0, e.getPos().subtract(middle).horizontalLength() - e.getWidth() / 2);
            Kenjutsu.hurt(player, e, Cut.ERUPTION, Kenjutsu.base(player, Cut.ERUPTION) * (float) (1 - .4 * far / reach), 0);
            e.takeKnockback(.6, middle.x - e.getX(), middle.z - e.getZ());
            if (!Dread.great(e)) e.addVelocity(0, .45, 0);
            e.velocityModified = true;
            e.setOnFireFor(6);
        }
        List<LivingEntity> aims = around(player, middle, 10, 4);
        aims.removeIf(e -> !player.canSee(e));
        for (int i = 0; i < ROCKS; i++) {
            Vec3d to;
            if (i < aims.size()) to = aims.get(i).getPos();
            else {
                double a = player.getRandom().nextDouble() * Math.PI * 2, r = 2.5 + player.getRandom().nextDouble() * 5;
                to = middle.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            }
            double y = floor(where, to.x, middle.y, to.z);
            rocks.add(new Rock(new Vec3d(to.x, Double.isNaN(y) ? middle.y : y, to.z), 1 + i * 2, 20 + player.getRandom().nextInt(6)));
        }
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            for (double r = 1.2; r < 4; r += 1.2) pools.add(new Pool(middle.add(Math.cos(a) * r, 0, Math.sin(a) * r), .7));
        }
        where.spawnParticles(EMBER, middle.x, middle.y + .4, middle.z, 120, 1, .3, 1, 0);
        where.spawnParticles(STONE, middle.x, middle.y + .2, middle.z, 90, 1.4, .2, 1.4, .25);
        Kenjutsu.sound(player, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.1f, .55f);
        Kenjutsu.sound(player, SoundEvents.ITEM_MACE_SMASH_GROUND_HEAVY, 1, .6f);
        Kenjutsu.sound(player, SoundEvents.ENTITY_BLAZE_SHOOT, 1, .5f);
    }

    private void fly(ServerPlayerEntity player) {
        rocks.removeIf(r -> {
            if (r.wait > 0) {
                if (--r.wait > 0) return false;
                Wire.Rock news = new Wire.Rock(player.getId(), r.to.x, r.to.y, r.to.z, r.flight);
                Set<ServerPlayerEntity> all = new HashSet<>(PlayerLookup.tracking(player));
                all.add(player);
                for (ServerPlayerEntity p : all) if (ServerPlayNetworking.canSend(p, Wire.Rock.ID)) ServerPlayNetworking.send(p, news);
                return false;
            }
            if (--r.flight > 0) return false;
            landed++;
            for (LivingEntity e : around(player, r.to, 1.8, 2.2)) {
                double far = Math.max(0, e.getPos().subtract(r.to).horizontalLength() - e.getWidth() / 2);
                Kenjutsu.hurt(player, e, Cut.ERUPTION, Kenjutsu.base(player, Cut.ERUPTION) * .45f * (float) (1 - .5 * far / 1.8), 0);
                e.setOnFireFor(4);
            }
            pools.add(new Pool(r.to, .8));
            where.spawnParticles(CRUST, r.to.x, r.to.y + .2, r.to.z, 26, .25, .15, .25, .2);
            where.spawnParticles(EMBER, r.to.x, r.to.y + .2, r.to.z, 15, .2, .1, .2, 0);
            at(where, r.to, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), .4f, 1.1f + player.getRandom().nextFloat() * .3f);
            return true;
        });
    }

    void tick(ServerPlayerEntity player, Fighter f, boolean active) {
        if (where != null && where != player.getServerWorld() || !player.isAlive()) forget();
        if (active) {
            boolean wet = player.isTouchingWaterOrRain();
            f.cools(wet);
            if (player.isOnFire() && !player.isInLava()) player.extinguish();
            if (wet && f.charge > 0) {
                if (player.age % 3 == 0) player.getServerWorld().spawnParticles(ParticleTypes.CLOUD, player.getX(), player.getBodyY(.7), player.getZ(), 2, .3, .4, .3, .02);
                if (player.age % 24 == 0) Kenjutsu.sound(player, SoundEvents.BLOCK_LAVA_EXTINGUISH, .5f, 1.1f);
            }
            if (where != null && f.stepTime >= 1 && f.stepTime <= SURGE && !washedOut(f)) wash(player, f);
        } else kept = 0;
        if (where == null) return;
        runs.removeIf(r -> !run(player, r));
        fly(player);
        pools.removeIf(p -> --p.left <= 0);
        if (pools.isEmpty() || player.age % 10 != 0) return;
        Set<LivingEntity> hot = new HashSet<>();
        for (Pool p : pools) hot.addAll(around(player, p.at, p.wide, .6));
        for (LivingEntity e : hot) {
            Vec3d was = e.getVelocity();
            e.timeUntilRegen = 0;
            if (!e.damage(where, player.getDamageSources().indirectMagic(player, player), 1.5f)) continue;
            e.setVelocity(was);       // heat pushes nobody
            e.setOnFireFor(2);
            burnt++;
        }
        Pool p = pools.get(player.getRandom().nextInt(pools.size()));
        at(where, p.at, SoundEvents.BLOCK_LAVA_POP, .8f, .8f + player.getRandom().nextFloat() * .4f);
    }

    /** A stroke ends the surge. */
    private static boolean washedOut(Fighter f) { return f.cut != null; }

    void forget() {
        pools.clear();
        runs.clear();
        rocks.clear();
        washed.clear();
        kept = 0;
        where = null;
    }
}
