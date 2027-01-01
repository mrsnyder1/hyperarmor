package dev.hyperarmor.combat;

import dev.hyperarmor.Hyperarmor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.block.Blocks;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** The fighting of everybody who wears a whole suit and holds its sword (see {@link School}). This is the server's side. */
public final class Kenjutsu {
    private static final Identifier SLOW = Hyperarmor.id("guard"), POISE = Hyperarmor.id("poise"), ROOT = Hyperarmor.id("root"), HEAT = Hyperarmor.id("heat");
    private static final Map<UUID, Duelist> DUELISTS = new HashMap<>();
    private static boolean easing;

    private Kenjutsu() {}

    private static final class Duelist implements Fighter.Events {
        final Fighter fighter = new Fighter();
        ServerPlayerEntity player;
        boolean active, firm;
        float sentKi = 100, sentCharge;
        /** Whom the charge has already run into; the wave of light on its way: where, which way, ticks left, whom it has passed. */
        final Set<Entity> rammed = new HashSet<>(), lit = new HashSet<>();
        Vec3d wave, course;
        int waveTime;
        final Dread dread = new Dread();
        final Warden warden = new Warden();
        final Prism prism = new Prism();
        final Caldera caldera = new Caldera();
        final Zero zero = new Zero();
        final Colossus colossus = new Colossus();
        boolean rooted, hot;

        void tick() {
            School now = School.of(player);
            if ((now != null) != active || now != null && now != fighter.school) {
                active = now != null;
                slow(false);
                if (active) fighter.ready(now);
                if (!active || now != School.KNIGHT) firm(false);
                if (rooted) root(false);
                send(Wire.State.SYNC);
            }
            if (wave != null) light();
            boolean black = active && fighter.school == School.DREAD;
            dread.tick(player, fighter, black);
            if (black) {
                fighter.hunger();
                boolean kneels = fighter.cut == Cut.EXECUTION;
                firm(kneels);
                if (kneels != rooted) root(kneels);
            } else if (active && fighter.school == School.WARDEN) {
                fighter.forgets();
                boolean plants = fighter.cut == Cut.BASTION;
                firm(plants || fighter.rushing());
                if (plants != rooted) root(plants);
            } else if (active && fighter.school == School.PRISM) {
                boolean rings = fighter.cut == Cut.RESONANCE;
                firm(rings);
                if (rings != rooted) root(rings);
            } else if (active && fighter.school == School.CALDERA) {
                boolean kneels = fighter.cut == Cut.ERUPTION;
                firm(kneels || fighter.guarding || fighter.stepTime < Caldera.SURGE);
                if (kneels != rooted) root(kneels);
            } else if (active && fighter.school == School.ZERO) {
                boolean still = fighter.cut == Cut.ZERO_HOUR;
                firm(still);
                if (still != rooted) root(still);
            } else if (active && fighter.school == School.COLOSSUS) {
                firm(true);
                boolean kneels = fighter.cut == Cut.QUAKE;
                if (kneels != rooted) root(kneels);
            } else if (rooted) root(false);
            if (prism.tick(player, fighter, active && fighter.school == School.PRISM)) send(Wire.State.FELL);
            warden.tick(player, fighter, active && fighter.school == School.WARDEN);
            caldera.tick(player, fighter, active && fighter.school == School.CALDERA);
            zero.tick(player, fighter, active && fighter.school == School.ZERO);
            colossus.tick(player, fighter, active && fighter.school == School.COLOSSUS);
            boolean heat = active && fighter.hot > 0;
            if (heat != hot) {
                hot = heat;
                EntityAttributeInstance speed = player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
                speed.removeModifier(HEAT);
                if (heat) {
                    speed.addTemporaryModifier(new EntityAttributeModifier(HEAT, -.4, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    sound(player, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.2f, 1.4f);
                } else if (active) sound(player, SoundEvents.BLOCK_BEACON_ACTIVATE, .7f, 2);
                send(Wire.State.SYNC);
            }
            if (!active) {
                fighter.rest();
                return;
            }
            if (player.age % 40 == 0 && fighter.cut == null && fighter.broken <= 0) send(Wire.State.SYNC);      // for recordings, which may begin at any time and only know what is said after that
            fighter.aloft = !player.isOnGround() && !player.isTouchingWater() && !player.getAbilities().flying;
            fighter.tick(this);
            if (fighter.school == School.KNIGHT) {
                firm(fighter.cut != null || fighter.guarding || fighter.stepTime < 10);
                if (fighter.stepTime >= 1 && fighter.stepTime < 9) ram();
            }
            if (Math.abs(fighter.charge - sentCharge) >= 4 || fighter.charge >= 100 && sentCharge < 100 || fighter.charge <= 0 && sentCharge > 0) {
                if (black || fighter.school == School.WARDEN || fighter.school == School.CALDERA || fighter.school == School.COLOSSUS) send(Wire.State.SYNC);        // everybody sees the sword fill
                else tell(player, state(Wire.State.SYNC));
            } else if (Math.abs(fighter.ki - sentKi) >= 5 || fighter.ki >= 100 && sentKi < 100) tell(player, state(Wire.State.SYNC));
        }

        Wire.State state(int news) {
            return new Wire.State(player.getId(), news, fighter.stance.ordinal(), fighter.cut == null ? -1 : fighter.cut.ordinal(), fighter.guarding, fighter.ki, fighter.riposte, fighter.broken, fighter.charge, fighter.hot);
        }

        void send(int news) {
            Wire.State s = state(news);
            for (ServerPlayerEntity p : PlayerLookup.tracking(player)) tell(p, s);
            tell(player, s);
        }

        void tell(ServerPlayerEntity to, Wire.State s) {
            if (to == player) {
                sentKi = s.ki();
                sentCharge = s.charge();
            }
            if (ServerPlayNetworking.canSend(to, Wire.State.ID)) ServerPlayNetworking.send(to, s);
        }

        void slow(boolean on) {
            EntityAttributeInstance speed = player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
            speed.removeModifier(SLOW);
            if (on) speed.addTemporaryModifier(new EntityAttributeModifier(SLOW, fighter.stance == Stance.RAMPART ? -.5 : fighter.stance == Stance.VANGUARD ? -.25 : -.4, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }

        /** While his sword is in the ground he stays with it. */
        void root(boolean on) {
            rooted = on;
            EntityAttributeInstance speed = player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
            speed.removeModifier(ROOT);
            if (on) speed.addTemporaryModifier(new EntityAttributeModifier(ROOT, -.95, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }

        /** Nothing pushes the crystal king about while he is at work. */
        void firm(boolean on) {
            if (on == firm) return;
            firm = on;
            EntityAttributeInstance a = player.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
            a.removeModifier(POISE);
            if (on) a.addTemporaryModifier(new EntityAttributeModifier(POISE, 1, EntityAttributeModifier.Operation.ADD_VALUE));
        }

        /** Shoulder first through whoever stands in the way. */
        void ram() {
            ServerWorld world = player.getServerWorld();
            Vec3d way = Vec3d.fromPolar(0, player.getYaw());
            for (Entity e : world.getOtherEntities(player, player.getBoundingBox().expand(.45, 0, .45).offset(way.multiply(.7)), e -> mayHit(player, e))) {
                if (!rammed.add(e)) continue;
                e.timeUntilRegen = 0;
                if (!e.damage(world, player.getDamageSources().playerAttack(player), 6)) continue;
                LivingEntity l = (LivingEntity) e;
                l.takeKnockback(1.3, -way.x, -way.z);
                l.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 3, false, false), player);
                fighter.gather(10);
                shards(world, e.getX(), e.getBodyY(.6), e.getZ(), 16, .3);
                sound(player, SoundEvents.ITEM_SHIELD_BLOCK, 1, .7f);
            }
        }

        /** One tick of the wave of light: it hugs the ground and passes through everybody once. */
        void light() {
            ServerWorld world = player.getServerWorld();
            for (int i = 0; i < 2; i++) {
                wave = wave.add(course.multiply(.5));
                Vec3d side = new Vec3d(-course.z, 0, course.x);
                for (int k = -4; k <= 4; k++) {
                    Vec3d at = wave.add(side.multiply(k * .3)).add(course.multiply(-Math.abs(k) * .12));
                    world.spawnParticles(ParticleTypes.WAX_ON, at.x, at.y + .9, at.z, 2, .05, .55, .05, 2);
                    if (k % 2 == 0) world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 1, .05, .6, .05, .01);
                }
                for (Entity e : world.getOtherEntities(player, new Box(wave, wave).expand(1.3, 0, 1.3).stretch(0, 2.2, 0), e -> mayHit(player, e))) {
                    if (!lit.add(e)) continue;
                    LivingEntity l = (LivingEntity) e;
                    boolean undead = l.getType().isIn(EntityTypeTags.UNDEAD);
                    if (hurt(player, l, Cut.JUDGEMENT, base(player, Cut.JUDGEMENT) * (undead ? 1.5f : 1), .5f) && undead) l.setOnFireFor(5);
                }
            }
            if (--waveTime <= 0 || world.getBlockState(BlockPos.ofFloored(wave.add(0, 1, 0))).isSolidBlock(world, BlockPos.ofFloored(wave.add(0, 1, 0)))) wave = null;
        }

        @Override
        public void guard(boolean up) {
            slow(up);
            if (!up && fighter.school == School.CALDERA) caldera.crack(player, fighter);
            send(Wire.State.SYNC);
        }

        @Override
        public void began(Cut cut) {
            send(Wire.State.CUT);
            if (cut == Cut.IAI) sound(player, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN.value(), .8f, 1.7f);
            if (cut == Cut.SHATTER) sound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.2f, .6f);
            if (cut == Cut.JUDGEMENT) sound(player, SoundEvents.BLOCK_BELL_RESONATE, 1, 1.3f);
            if (cut == Cut.EXECUTION) {
                sound(player, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.8f, .6f);
                return;
            }
            if (cut == Cut.RESONANCE) {
                sound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.6f, .9f);
                return;
            }
            if (cut == Cut.ERUPTION) {
                sound(player, SoundEvents.BLOCK_LAVA_AMBIENT, 2, .5f);
                sound(player, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.4f, .5f);
                return;
            }
            if (cut == Cut.ZERO_HOUR) {
                sound(player, SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.3f, .5f);
                return;
            }
            if (cut == Cut.QUAKE) {
                sound(player, SoundEvents.ENTITY_IRON_GOLEM_REPAIR, 1.2f, .4f);
                sound(player, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.6f, .5f);
                return;
            }
            if (cut == Cut.BASTION) {
                sound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.6f, .5f);
                return;
            }
            float pitch = fighter.school == School.COLOSSUS ? fighter.stance == Stance.MOUNTAIN ? .5f : .65f : fighter.school == School.ZERO ? cut == Cut.UNSHEATHE || cut == Cut.SEVER ? 1.25f : 1.6f : fighter.school == School.CALDERA ? cut == Cut.RIFT ? .5f : fighter.stance == Stance.BASALT ? .6f : .85f : fighter.school == School.PRISM ? cut == Cut.SUNDER ? .85f : 1.2f : fighter.school == School.WARDEN ? cut == Cut.BOSS ? .6f : .95f : fighter.school == School.DREAD ? cut == Cut.DOOM ? .5f : .7f : fighter.school == School.KNIGHT ? .62f : fighter.school == School.PALADIN ? 1.3f : cut == Cut.SHOMEN ? .75f : cut == Cut.TSUKI ? 1.5f : 1.1f;
            sound(player, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, .55f, pitch + player.getRandom().nextFloat() * .15f);
        }

        @Override
        public void lands(Cut cut) {
            ServerWorld world = player.getServerWorld();
            Vec3d ahead = Vec3d.fromPolar(0, player.getYaw());
            switch (cut) {
                case SHATTER -> {
                    burst(cut, player.getPos(), cut.reach, 1, .9f, .38);
                    for (int i = 0; i < 40; i++) {
                        double a = i * Math.PI / 20;
                        for (double r = 1; r <= 5; r += 1) shards(world, player.getX() + Math.cos(a) * r, player.getY() + .15, player.getZ() + Math.sin(a) * r, 2, .12);
                    }
                    world.spawnParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + .6, player.getZ(), 60, .3, .3, .3, .35);
                    sound(player, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 1.6f, .5f);
                    sound(player, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), .5f, 1.5f);
                }
                case PLUNGE -> {
                    Vec3d at = player.getPos().add(ahead.multiply(.9));
                    fighter.gather(12 * burst(cut, at, cut.reach, 1, .5f, .15));
                    world.spawnParticles(ParticleTypes.WAX_ON, at.x, at.y + .2, at.z, 50, 1.1, .1, 1.1, 6);
                    world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y + .1, at.z, 14, .7, .05, .7, .06);
                    sound(player, SoundEvents.ITEM_MACE_SMASH_GROUND, .8f, 1.25f);
                }
                case JUDGEMENT -> {
                    course = ahead;
                    wave = player.getPos().add(ahead.multiply(.8));
                    waveTime = 9;
                    lit.clear();
                    player.heal(6);
                    sound(player, SoundEvents.ITEM_TRIDENT_THUNDER.value(), .45f, 1.7f);
                    sound(player, SoundEvents.BLOCK_BELL_USE, 1.2f, 1.1f);
                }
                case EXECUTION -> dread.plunge(player);
                case BASTION -> warden.raise(player);
                case RESONANCE -> prism.ring(player, fighter);
                case ERUPTION -> caldera.erupt(player);
                case ZERO_HOUR -> zero.release(player);
                case QUAKE -> colossus.quake(player);
                default -> {
                    List<LivingEntity> met = strike(player, cut, fighter.stance.power, fighter, zero);
                    if (!met.isEmpty()) {
                        Wire.State bit = state(Wire.State.HIT);
                        for (ServerPlayerEntity p : PlayerLookup.tracking(player)) if (p != player) tell(p, bit);      // he himself has felt it already
                    }
                    if (fighter.school == School.DREAD) {
                        dread.struck(fighter, cut, met, world);
                        return;
                    }
                    if (fighter.school == School.WARDEN) {
                        warden.struck(player, fighter, cut, met);
                        return;
                    }
                    if (fighter.school == School.CALDERA) {
                        caldera.struck(player, fighter, cut, met);
                        return;
                    }
                    if (fighter.school == School.COLOSSUS) {
                        colossus.struck(player, fighter, cut, met);
                        return;
                    }
                    if (fighter.school == School.ZERO) {
                        zero.struck(player, fighter, cut, met);
                        return;
                    }
                    if (fighter.school == School.PRISM) {
                        prism.struck(player, fighter, cut, met);
                        return;
                    }
                    if (!met.isEmpty()) fighter.gather(fighter.school == School.KNIGHT ? 9 : 8);
                    if (fighter.school == School.PALADIN) for (LivingEntity e : met) world.spawnParticles(ParticleTypes.WAX_ON, e.getX(), e.getBodyY(.6), e.getZ(), 6, .25, .3, .25, 3);
                    if (fighter.school == School.KNIGHT) for (LivingEntity e : met) shards(world, e.getX(), e.getBodyY(.6), e.getZ(), 8, .25);
                    if (cut == Cut.CRUSHER) {        // whoever stood beside the blow is shaken by it
                        Vec3d at = player.getPos().add(ahead.multiply(2.2));
                        burst(cut, at, 2.4, .4f, .35f, .2, met);
                        shards(world, at.x, at.y + .1, at.z, 40, .7);
                        sound(player, SoundEvents.ITEM_MACE_SMASH_GROUND, .7f, .8f);
                    }
                }
            }
        }

        /** Strikes everybody around a point, weaker towards the rim. */
        int burst(Cut cut, Vec3d at, double radius, float share, float push, double up, List<LivingEntity> spared) {
            int n = 0;
            for (Entity e : player.getWorld().getOtherEntities(player, new Box(at, at).expand(radius, 1.6, radius), e -> mayHit(player, e) && !spared.contains(e))) {
                double d = Math.max(0, e.getPos().subtract(at).horizontalLength() - e.getWidth() / 2);
                if (d > radius || !player.canSee(e)) continue;
                LivingEntity l = (LivingEntity) e;
                if (!hurt(player, l, cut, base(player, cut) * share * (float) (1 - .4 * d / radius), 0)) continue;
                Vec3d away = e.getPos().subtract(player.getPos());
                l.takeKnockback(push, -away.x, -away.z);
                l.addVelocity(0, up, 0);
                if (cut == Cut.SHATTER) l.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2, false, true), player);
                n++;
            }
            return n;
        }

        int burst(Cut cut, Vec3d at, double radius, float share, float push, double up) { return burst(cut, at, radius, share, push, up, List.of()); }
    }

    static void sound(Entity at, SoundEvent s, float volume, float pitch) { at.getWorld().playSound(null, at.getX(), at.getBodyY(.6), at.getZ(), s, SoundCategory.PLAYERS, volume, pitch); }

    /** Splinters of crystal. */
    private static void shards(ServerWorld w, double x, double y, double z, int n, double spread) { w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.DIAMOND_BLOCK.getDefaultState()), x, y, z, n, spread, spread, spread, .15); }

    /** Somebody a sword may strike: alive, not the own mount, pet or team mate. */
    static boolean mayHit(PlayerEntity player, Entity e) {
        return e instanceof LivingEntity && e.isAlive() && e.isAttackable() && !e.isSpectator() && e != player.getVehicle() && !e.hasPassenger(player) && !(e instanceof PlayerEntity p && !player.shouldDamagePlayer(p))
            && !(e instanceof TameableEntity t && t.isOwner(player)) && !player.isTeammate(e);
    }

    /** Everything within the stroke's reach and arc, nearest first. */
    public static List<LivingEntity> targets(PlayerEntity player, Cut cut) {
        Vec3d eye = player.getEyePos(), look = player.getRotationVec(1), end = eye.add(look.multiply(cut.reach));
        List<LivingEntity> found = new ArrayList<>();
        for (Entity e : player.getWorld().getOtherEntities(player, player.getBoundingBox().expand(cut.reach + .5), e -> mayHit(player, e))) {
            Box b = e.getBoundingBox();
            Vec3d near = new Vec3d(MathHelper.clamp(eye.x, b.minX, b.maxX), MathHelper.clamp(eye.y, b.minY, b.maxY), MathHelper.clamp(eye.z, b.minZ, b.maxZ));
            if (near.squaredDistanceTo(eye) > cut.reach * cut.reach) continue;
            Optional<Vec3d> straight = b.expand(.2).raycast(eye, end);
            boolean hit = straight.isPresent() || b.contains(eye);
            if (!hit && cut.arc > 15) {
                Vec3d to = b.getCenter().subtract(eye);
                double across = Math.toDegrees(Math.acos(MathHelper.clamp((to.x * look.x + to.z * look.z) / (Math.max(to.horizontalLength() * look.horizontalLength(), 1e-6)), -1, 1)));
                double upDown = Math.toDegrees(Math.abs(Math.atan2(near.y - eye.y, Math.max(to.horizontalLength(), .3)) - Math.asin(MathHelper.clamp(look.y, -1, 1))));
                double half = Math.toDegrees(Math.atan2(b.getLengthX() * .5, Math.max(to.horizontalLength(), .3)));
                hit = across - half <= cut.arc && upDown <= 50;
            }
            if (hit && player.canSee(e)) found.add((LivingEntity) e);
        }
        found.sort((a, b) -> Double.compare(a.squaredDistanceTo(player), b.squaredDistanceTo(player)));
        return found;
    }

    static float base(ServerPlayerEntity player, Cut cut) { return (float) player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE) * cut.power; }

    /** One body struck once. */
    static boolean hurt(ServerPlayerEntity player, LivingEntity e, Cut cut, float amount, float shove) {
        ServerWorld world = player.getServerWorld();
        ItemStack sword = player.getMainHandStack();
        DamageSource source = player.getDamageSources().playerAttack(player);
        if (AttackEntityCallback.EVENT.invoker().interact(player, world, Hand.MAIN_HAND, e, null) != ActionResult.PASS || e.handleAttack(player)) return false;
        // a point finds the gaps that an edge slides off
        boolean point = cut == Cut.TSUKI || cut == Cut.THRUST || cut == Cut.LUNGE || cut == Cut.JAB || cut == Cut.PIERCE || cut == Cut.OVER_RIM || cut == Cut.NEEDLE;
        e.timeUntilRegen = 0;
        if (!e.damage(world, source, EnchantmentHelper.getDamage(world, sword, e, source, amount) * (point ? 1 + Math.min(e.getArmor(), 20) * .025f : 1))) return false;
        float yaw = player.getYaw() * MathHelper.RADIANS_PER_DEGREE, push = shove > 0 ? EnchantmentHelper.modifyKnockback(world, sword, e, source, shove) : 0;
        if (push > 0) e.takeKnockback(push * .6, MathHelper.sin(yaw), -MathHelper.cos(yaw));
        EnchantmentHelper.onTargetDamaged(world, e, source, sword);
        world.spawnParticles(ParticleTypes.CRIT, e.getX(), e.getBodyY(.6), e.getZ(), cut.power > 1.5f ? 14 : 6, .25, .3, .25, .25);
        return true;
    }

    private static List<LivingEntity> strike(ServerPlayerEntity player, Cut cut, float stancePower, Fighter fighter, Zero zero) {
        ItemStack sword = player.getMainHandStack();
        float base = base(player, cut) * stancePower;
        List<LivingEntity> struck = new ArrayList<>();
        float shove = switch (cut) {
            case SHOMEN, RIPOSTE, ANSWER, LUNGE -> .45f;
            case WRATH, ATHWART, SWEEP, SWEEP_BACK -> .55f;
            case CRUSHER, WHIRL, POUND -> .95f;
            case JOLT, JOLT_BACK, CLAP -> .65f;
            case HOOK, HOOK_BACK -> .5f;
            case REAP, BACKHAND, FLANK, HEW -> .25f;
            case OVER_RIM -> .3f;
            case DOOM, SUNDER, RIFT -> .55f;
            case QUARRY, HAMMER, UNSHEATHE, SEVER -> .45f;
            case DRAG, DRAG_BACK, CARVE -> -.25f;
            default -> .15f;
        };
        for (LivingEntity e : targets(player, cut)) {
            if (!hurt(player, e, cut, base * (struck.isEmpty() ? 1 : .75f) * (fighter.school == School.DREAD ? Dread.weight(fighter, cut, e) : fighter.school == School.WARDEN ? Warden.weight(fighter, cut) : fighter.school == School.CALDERA ? Caldera.weight(fighter) : fighter.school == School.COLOSSUS ? Colossus.weight(fighter) : fighter.school == School.ZERO ? zero.weight(fighter, cut, e) : 1), shove)) continue;
            if (shove < 0 && !Dread.great(e)) e.takeKnockback(-shove, e.getX() - player.getX(), e.getZ() - player.getZ());
            if (cut == Cut.KIRIAGE) e.addVelocity(0, .22, 0);
            if (struck.isEmpty()) {
                sword.postHit(e, player);
                sword.postDamageEntity(e, player);
                player.onAttacking(e);
                player.addExhaustion(.1f);
            }
            struck.add(e);
        }
        if (!struck.isEmpty()) sound(player, cut.power > 1.5f ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, .9f, 1.05f);
        return struck;
    }

    /** A blow comes in: step out of it, turn it aside or catch it on the blade. */
    private static boolean allow(LivingEntity victim, DamageSource source, float amount) {
        if (easing || !(victim instanceof ServerPlayerEntity player) || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        Duelist d = DUELISTS.get(player.getUuid());
        if (d == null || !d.active) return true;
        if (source.isIn(DamageTypeTags.IS_FALL)) return d.fighter.soft <= 0;
        if (d.fighter.school == School.CALDERA && source.isIn(DamageTypeTags.IS_FIRE) && !source.isOf(net.minecraft.entity.damage.DamageTypes.LAVA)) return false;      // fire is his element; a lake of lava is not
        if (d.fighter.school == School.WARDEN) return d.warden.meets(player, d.fighter, source, amount, d, d::send);
        if (d.fighter.school == School.ZERO && d.zero.holds(source.getAttacker())) return false;      // whoever stands still in his hour does not strike
        if (d.fighter.school == School.COLOSSUS && !d.fighter.guarding && player.timeUntilRegen <= 10 && source.getAttacker() != null) d.colossus.bears(player, d.fighter, amount, false);
        Entity from = source.getSource();
        if (from == null || source.isIn(DamageTypeTags.IS_EXPLOSION)) return true;
        Fighter f = d.fighter;
        if (f.evades()) return false;
        if (!f.guarding || player.timeUntilRegen > 10 || source.isIn(DamageTypeTags.BYPASSES_SHIELD)) return true;
        Vec3d to = from.getPos().subtract(player.getPos()).multiply(1, 0, 1), look = Vec3d.fromPolar(0, player.getYaw());
        if (to.lengthSquared() > 1e-4 && to.normalize().dotProduct(look) < f.school.front) return true;
        ServerWorld world = player.getServerWorld();
        Vec3d spark = player.getEyePos().add(look.multiply(.7)).add(0, -.15, 0);
        LivingEntity attacker = source.isDirect() && source.getAttacker() instanceof LivingEntity l ? l : null;
        if (f.school == School.PRISM && d.prism.returns(player, f, from)) {
            d.send(Wire.State.BLOCK);
            return false;
        }
        if (f.school == School.ZERO && d.zero.parries(player, f, from)) {
            d.send(Wire.State.BLOCK);
            return false;
        }
        if (f.deflects()) {
            f.ki = Math.min(100, f.ki + 15);
            f.riposte = 25;
            if (f.school == School.PALADIN) {      // the light mends what it guards
                f.gather(20);
                player.heal(2);
                world.spawnParticles(ParticleTypes.WAX_ON, spark.x, spark.y, spark.z, 24, .3, .4, .3, 5);
                sound(player, SoundEvents.BLOCK_BELL_USE, .5f, 1.9f);
            }
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, spark.x, spark.y, spark.z, 22, .08, .08, .08, .35);
            world.spawnParticles(ParticleTypes.CRIT, spark.x, spark.y, spark.z, 10, .05, .05, .05, .4);
            sound(player, SoundEvents.BLOCK_ANVIL_LAND, .35f, 1.9f);
            sound(player, SoundEvents.ITEM_TRIDENT_HIT, .9f, 1.6f);
            if (attacker != null) {
                attacker.takeKnockback(.55, -to.x, -to.z);
                attacker.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 28, 4, false, false), player);
                attacker.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 28, 1, false, false), player);
                if (attacker instanceof ServerPlayerEntity other && DUELISTS.get(other.getUuid()) instanceof Duelist o && o.active) {
                    o.fighter.stagger(12, o);
                    o.send(Wire.State.SYNC);
                }
            }
            d.send(Wire.State.DEFLECT);
            return false;
        }
        f.spend(amount * f.school.cost);
        float through = amount * f.school.through;
        if (f.school == School.KNIGHT) {       // the crystal drinks the blow and spits splinters back
            f.gather(amount * 3);
            shards(world, spark.x, spark.y, spark.z, 14, .2);
            sound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.4f, .8f);
            if (attacker != null) attacker.damage(world, player.getDamageSources().thorns(player), Math.min(amount * .35f, 6));
        }
        if (f.school == School.PRISM) {        // whoever strikes the stone gets some of it back
            f.gather(amount * 2);
            if (attacker != null) d.prism.plant(player, f, attacker, 1);
        }
        if (f.school == School.ZERO) {        // every blow he catches tells him something
            f.gather(6);
            if (attacker != null) d.zero.mark(player, attacker, 1);
        }
        if (f.school == School.COLOSSUS) d.colossus.bears(player, f, amount, true);
        if (f.school == School.CALDERA) d.caldera.keep(player, f, amount, attacker);
        if (f.school == School.DREAD) {        // what the blade lets through, it drinks
            f.gather(amount * 3.5f);
            world.spawnParticles(new net.minecraft.particle.DustParticleEffect(0xFF1C10, .7f), spark.x, spark.y, spark.z, 10, .12, .2, .12, 0);
        }
        if (f.ki <= 0) {
            f.stagger(30, d);
            through = amount * .7f;
            sound(player, SoundEvents.ITEM_SHIELD_BREAK, .8f, .9f);
        } else sound(player, SoundEvents.BLOCK_ANVIL_LAND, .22f, 1.45f);
        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, spark.x, spark.y, spark.z, 6, .06, .06, .06, .2);
        d.send(Wire.State.BLOCK);
        easing = true;
        try {
            player.damage(world, source, through);
        } finally {
            easing = false;
        }
        return false;
    }

    /** For tests. */
    public static Fighter fighter(ServerPlayerEntity p) { return of(p).fighter; }

    /** For tests. */
    public static String dread(ServerPlayerEntity p, LivingEntity e) { return "kills " + of(p).dread.kills + ", gives ground " + of(p).dread.fears(e); }

    /** For tests. */
    public static String prism(ServerPlayerEntity p, LivingEntity e) { return "splinters " + of(p).prism.in(e) + ", shots returned " + of(p).prism.returned + ", deceived " + of(p).prism.deceived; }

    /** For tests. */
    public static void plant(ServerPlayerEntity p, LivingEntity e, int n) { of(p).prism.plant(p, of(p).fighter, e, n); }

    /** For tests. */
    public static String caldera(ServerPlayerEntity p) { return "heat " + of(p).fighter.charge + ", burst " + of(p).caldera.burst + ", rocks landed " + of(p).caldera.landed + ", burnt by the ground " + of(p).caldera.burnt; }

    /** For tests. */
    public static String zero(ServerPlayerEntity p, LivingEntity e) { return "marks " + of(p).zero.on(e) + ", shots stopped " + of(p).zero.stopped + ", run through " + of(p).zero.passed + ", cut in the hour " + of(p).zero.cut + ", power " + of(p).fighter.ki + ", hot " + of(p).fighter.hot + ", charge " + of(p).fighter.charge; }

    /** For tests. */
    public static String colossus(ServerPlayerEntity p) { return "weight " + of(p).fighter.charge + ", boulders " + of(p).colossus.thrown + ", met " + of(p).colossus.met + ", healed " + of(p).colossus.healed + ", spirit " + of(p).fighter.ki; }

    /** For tests. */
    public static void mark(ServerPlayerEntity p, LivingEntity e, int n) { of(p).zero.mark(p, e, n); }

    /** For tests. */
    public static String warden(ServerPlayerEntity p) { return "shots turned " + of(p).warden.turned + ", knocked down " + of(p).warden.down; }

    private static Duelist of(ServerPlayerEntity p) {
        Duelist d = DUELISTS.computeIfAbsent(p.getUuid(), k -> new Duelist());
        d.player = p;
        return d;
    }

    private static void act(ServerPlayerEntity player, int what) {
        Duelist d = of(player);
        if (!d.active && what < Wire.Action.STANCE) return;
        switch (what) {
            case Wire.Action.CUT -> d.fighter.click(d);
            case Wire.Action.GUARD_UP -> d.fighter.holdGuard(true, d);
            case Wire.Action.GUARD_DOWN -> d.fighter.holdGuard(false, d);
            case Wire.Action.FINISH -> d.fighter.finish(d);
            case Wire.Action.STEP -> {
                if (!d.fighter.step()) return;
                d.rammed.clear();
                d.send(Wire.State.STEP);
                if (d.fighter.school == School.PALADIN) sound(player, SoundEvents.ENTITY_ENDER_DRAGON_FLAP, .5f, 1.6f);
                if (d.fighter.school == School.KNIGHT) sound(player, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE.value(), 1, .7f);
                if (d.fighter.school == School.WARDEN) sound(player, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE.value(), 1, .85f);
                if (d.fighter.school == School.PRISM) d.prism.leave(player);
                if (d.fighter.school == School.CALDERA) d.caldera.surge(player);
                if (d.fighter.school == School.ZERO) d.zero.blink(player);
                if (d.fighter.school == School.COLOSSUS) d.colossus.lift(player);
                if (d.fighter.school == School.DREAD) d.dread.grasp(player);
                else if (d.fighter.school != School.ZERO) sound(player, SoundEvents.ITEM_ARMOR_EQUIP_LEATHER.value(), .6f, 1.3f);
            }
            default -> {
                if (what < Wire.Action.STANCE || what >= Wire.Action.STANCE + Stance.values().length) return;
                Stance s = Stance.values()[what - Wire.Action.STANCE];
                if (d.active && s.school != d.fighter.school) return;
                d.fighter.take(s);
                d.send(Wire.State.SYNC);
            }
        }
    }

    /** Is that the server on which the Flashback mod plays a recording? Whatever anybody does there has been done, and must not be done again. */
    public static boolean recording(net.minecraft.server.MinecraftServer server) { return server != null && server.getClass().getName().startsWith("com.moulberry.flashback."); }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Wire.Action.ID, Wire.Action.CODEC);
        PayloadTypeRegistry.playS2C().register(Wire.State.ID, Wire.State.CODEC);
        PayloadTypeRegistry.playS2C().register(Wire.Grasp.ID, Wire.Grasp.CODEC);
        PayloadTypeRegistry.playS2C().register(Wire.Splinters.ID, Wire.Splinters.CODEC);
        PayloadTypeRegistry.playS2C().register(Wire.Rock.ID, Wire.Rock.CODEC);
        PayloadTypeRegistry.playS2C().register(Wire.Boulder.ID, Wire.Boulder.CODEC);
        PayloadTypeRegistry.playS2C().register(Wire.Marks.ID, Wire.Marks.CODEC);
        PayloadTypeRegistry.playS2C().register(Wire.Slash.ID, Wire.Slash.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Wire.Action.ID, (action, context) -> act(context.player(), action.what()));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!recording(server)) server.getPlayerManager().getPlayerList().forEach(p -> of(p).tick());
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(Kenjutsu::allow);
        EntityTrackingEvents.START_TRACKING.register((entity, watcher) -> {
            if (entity instanceof ServerPlayerEntity p && DUELISTS.get(p.getUuid()) instanceof Duelist d && d.active) d.tell(watcher, d.state(Wire.State.SYNC));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Duelist gone = DUELISTS.remove(handler.player.getUuid());
            if (gone != null) {
                gone.dread.forget();
                gone.warden.forget();
                gone.prism.forget();
                gone.caldera.forget();
                gone.zero.forget();
                gone.colossus.forget();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> DUELISTS.clear());
    }
}
