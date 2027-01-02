package dev.hyperarmor.client;

import dev.hyperarmor.Hyperarmor;
import dev.hyperarmor.combat.Stance;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;

/**
 * Developer harness (-Dhyperarmor.autotest=tag): "look..." photographs a suit on a stand, "move..." the player; anything else does both. "move" means walking, sneaking, cutting,
 * from outside and in first person, then quits. "fight" goes through the guards and strokes and logs what they do to a dummy and to the player. "night" in a tag uses lamps instead of the sun.
 */
final class AutoTest {
    private static final Vec3d C = new Vec3d(.5, -60, .5);
    /** x, eye height, z, yaw, pitch; the stand looks to +z */
    private static final float[][] LOOK = {{.9f, 1.35f, 2.3f, 158.5f, 9f}, {-.55f, 1.70f, .85f, 213f, 3f}, {.25f, 1.40f, 1.15f, 167f, 10f}, {-1.6f, 1.5f, -2.0f, 321f, 10f},
        {1.25f, 1.15f, .55f, 113f, 2f}, {.75f, .55f, 1.35f, 151f, 8f}, {.7f, 1.15f, 3.4f, 168.4f, 0f}, {-1.6f, 1.6f, -3.2f, 333.5f, 7f}, {0, 1.2f, 4.6f, 180f, 2f}};
    /** "both" in a tag: the same views again by lamplight. */
    private static boolean both;
    /** Which of the views; "quick" in a tag takes three. */
    private static int[] views;
    private static final int WARMUP = 160, SETTLE = 45;
    private static int ticks = -1, titleTicks;
    private static boolean running, holdGuard;
    /** Whose armour is on trial: "king" in a tag means the crystal suit, "gold" the gilded one. */
    private static String suit;

    private AutoTest() {}

    static boolean holdsGuard() { return holdGuard; }
    static boolean running() { return running; }

    static void start(String tag) {
        running = true;
        suit = tag.contains("golem") ? "golem" : tag.contains("cyborg") ? "cyborg" : tag.contains("magma") ? "magma" : tag.contains("quartz") ? "quartz" : tag.contains("emerald") ? "emerald" : tag.contains("black") ? "black" : tag.contains("gold") ? "gold" : tag.contains("king") ? "knight" : "samurai";
        both = tag.contains("both");
        golem = suit.equals("golem");
        views = tag.contains("three") ? new int[] {8, 6} : tag.contains("quick") ? new int[] {1, 2, 6} : java.util.stream.IntStream.range(0, 8).toArray();
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick(client, tag));
    }

    private static ReplayTest replay;

    static void holds(boolean guard) { holdGuard = guard; }

    /** For a recording: all the suits in a row, and before them the player with somebody to strike. */
    static void scene(MinecraftClient client) {
        setup(client, "fight");
        ServerPlayerEntity p = player(client);
        ServerWorld w = p.getServerWorld();
        String mine = suit;
        for (int i = 0; i < SUITS.length; i++) {
            ArmorStandEntity e = new ArmorStandEntity(EntityType.ARMOR_STAND, w);
            e.refreshPositionAndAngles(C.x + (i - 4) * 1.4, C.y, C.z, 0, 0);
            suit = SUITS[i];
            equip(e, Hyperarmor.KABUTO);
            w.spawnEntity(e);
        }
        suit = mine;
        equip(p, Hyperarmor.KABUTO);
        p.setStackInHand(Hand.MAIN_HAND, new ItemStack(sword()));
        p.setStackInHand(Hand.OFF_HAND, new ItemStack(suit.equals("emerald") ? Hyperarmor.EMERALD_SHIELD : Items.AIR));
        HuskEntity h = new HuskEntity(EntityType.HUSK, w);
        h.setAiDisabled(true);
        h.setSilent(true);
        h.refreshPositionAndAngles(C.x, C.y, C.z + 3.6, 0, 0);
        w.spawnEntity(h);
        p.getAbilities().flying = false;
        p.sendAbilitiesUpdate();
        p.networkHandler.requestTeleport(C.x, C.y, C.z + 6, 180, 6);
    }

    private static void tick(MinecraftClient client, String tag) {
        if (client.getOverlay() != null) return;
        if (tag.startsWith("replay")) {
            if (replay == null) replay = new ReplayTest(tag);
            if (client.world != null && client.player != null && client.getServer() != null) replay.run(client);
            else if (ticks == -1 && client.currentScreen instanceof TitleScreen && ++titleTicks > 40) {
                ticks = 0;
                if (System.getProperty("hyperarmor.replay") != null) ReplayTest.open(java.nio.file.Path.of(System.getProperty("hyperarmor.replay")));
                else createWorld(client, tag);
            }
            return;
        }
        if (client.world == null) {
            if (ticks == -1 && client.currentScreen instanceof TitleScreen && ++titleTicks > 40) {
                if (tag.startsWith("start")) {
                    ticks = 0;
                    System.out.println("[hyperarmor] title screen, test finished");
                    client.scheduleStop();
                    return;
                }
                ticks = 0;
                createWorld(client, tag);
            }
            return;
        }
        if (client.player == null || client.getServer() == null) return;
        client.options.pauseOnLostFocus = false;
        client.options.hudHidden = !tag.startsWith("fight");
        if (client.currentScreen != null && !(client.currentScreen instanceof InventoryScreen) && !((tag.contains("strip") || tag.contains("salsa")) && client.currentScreen instanceof net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen)) client.setScreen(null);
        int t = ticks++;
        if (t == 20) client.getServer().execute(() -> setup(client, tag));
        if (t < WARMUP) return;
        int shot = (t - WARMUP) / SETTLE, phase = (t - WARMUP) % SETTLE;
        int first = tag.startsWith("move") || tag.startsWith("duck") ? 0 : views.length * (both ? 2 : 1);
        if (tag.startsWith("movestrip") || tag.startsWith("movesalsa") || tag.startsWith("movesize")) {
            if (tag.contains("size") ? size(client, tag, t - WARMUP) : tag.contains("salsa") ? salsa(client, tag, t - WARMUP) : strip(client, tag, t - WARMUP)) return;
            System.out.println("[hyperarmor] test finished");
            client.scheduleStop();
            return;
        }
        if (tag.startsWith("gallery")) {
            if (gallery(client, tag, t - WARMUP)) return;
            System.out.println("[hyperarmor] test finished");
            client.scheduleStop();
            return;
        }
        if (tag.startsWith("screen")) {
            if (ScreenTest.run(client, tag, t - WARMUP)) return;
            System.out.println("[hyperarmor] test finished");
            client.scheduleStop();
            return;
        }
        if (tag.startsWith("bench")) {
            if (tag.contains("nether") ? nether(client, tag, t - WARMUP) : tag.contains("drop") ? drop(client, tag, t - WARMUP) : bench(client, tag, t - WARMUP)) return;
            System.out.println("[hyperarmor] test finished");
            client.scheduleStop();
            return;
        }
        boolean more = tag.startsWith("duck") ? duck(client, shot, phase) : tag.startsWith("fight") ? golem ? colossus(client, shot, phase) : suit.equals("samurai") ? fight(client, shot, phase) : suit.equals("emerald") ? warden(client, shot, phase) : suit.equals("quartz") ? prism(client, shot, phase) : suit.equals("magma") ? caldera(client, shot, phase) : suit.equals("cyborg") ? zero(client, shot, phase) : school(client, shot, phase) : shot < first ? look(client, shot, phase) : !tag.startsWith("look") && move(client, shot - first, phase);
        if (!more) {
            System.out.println("[hyperarmor] test finished");
            client.scheduleStop();
            return;
        }
        if (phase == SETTLE - 2) {
            System.out.printf("[hyperarmor] shot %d: %d fps%n", shot, client.getCurrentFps());
            ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_" + tag + "_" + shot + ".png", client.getFramebuffer(), text -> {});
        }
    }

    /** There and back four times in a full magma suit, once while it is still being fetched. */
    private static boolean nether(MinecraftClient client, String tag, int t) {
        int[] at = {5, 60, 75, 140, 200, 260};
        for (int i = 0; i < at.length; i++) if (t == at[i]) {
            boolean there = i % 2 == 1;
            int k = i;
            client.getServer().execute(() -> {
                ServerPlayerEntity p = player(client);
                suit = k < 4 ? "magma" : "gold";
                equip(p, Hyperarmor.KABUTO);
                ServerWorld to = client.getServer().getWorld(there ? net.minecraft.world.World.NETHER : net.minecraft.world.World.OVERWORLD);
                p.getAbilities().flying = true;
                p.sendAbilitiesUpdate();
                p.teleport(to, C.x, there ? 200 : C.y + .1, C.z, java.util.Set.of(), 0, 10, false);
            });
        }
        client.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
        if (t == 58 || t == 130 || t == 195 || t == 255 || t == 330) {
            System.out.printf("[hyperarmor] in %s: %d meshes, idle %b%n", client.world.getRegistryKey().getValue(), Wardrobe.count(), Wardrobe.idle());
            ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_" + tag + "_" + t + ".png", client.getFramebuffer(), text -> {});
        }
        return t < 335;
    }

    /** All suits at once, then none until they have been put away, then all again. */
    private static boolean drop(MinecraftClient client, String tag, int t) {
        int step = t / 160, phase = t % 160;
        if (step > 2) return false;
        Wardrobe.unused = 4;
        client.options.getFov().setValue(60);
        if (phase == 0) client.getServer().execute(() -> {
            ServerWorld w = client.getServer().getOverworld();
            ServerPlayerEntity p = player(client);
            p.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(.25);
            p.networkHandler.requestTeleport(C.x, C.y + .9, C.z + 7.5, 180, 3);
            w.getEntitiesByType(EntityType.ARMOR_STAND, e -> true).forEach(net.minecraft.entity.Entity::discard);
            for (int i = 0; i < SUITS.length && step != 1; i++) {
                ArmorStandEntity stand = new ArmorStandEntity(EntityType.ARMOR_STAND, w);
                stand.refreshPositionAndAngles(C.x + (i - 4) * 1.15, C.y, C.z, 0, 0);
                suit = SUITS[i];
                equip(stand, Hyperarmor.KABUTO);
                w.spawnEntity(stand);
            }
        });
        if (phase % 20 == 19 && phase < 80 || phase == 159) System.out.printf("[hyperarmor] drop step %d: %d meshes, idle %b%n", step, Wardrobe.count(), Wardrobe.idle());
        if (phase == 14 && step == 0 || phase == 159) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_" + tag + "_" + (phase == 14 ? 9 : step) + ".png", client.getFramebuffer(), text -> {});
        return true;
    }

    /** All suits in a row between two husks shrunk to a player's height; then the player in one of them, from outside, walking, and through his own eyes. */
    /** Pictures for the mod's page: all nine in a courtyard, then one after the other. */
    private static boolean gallery(MinecraftClient client, String tag, int t) {
        int shot = Math.max(0, t - 260) / 80, phase = t < 260 ? t : (t - 260) % 80 + (t < 340 ? 1 : 0);
        if (shot > SUITS.length) return false;
        if (phase == 0) {
            client.options.setPerspective(Perspective.FIRST_PERSON);
            client.options.getFov().setValue(shot == 0 ? 50 : 45);
            client.getServer().execute(() -> {
                ServerPlayerEntity p = player(client);
                ServerWorld w = p.getServerWorld();
                if (shot == 0) {
                    java.util.Random r = new java.util.Random(4);
                    for (BlockPos b : BlockPos.iterate(-16, -61, -12, 16, -61, 14)) w.setBlockState(b, (r.nextInt(5) == 0 ? Blocks.CRACKED_STONE_BRICKS : r.nextInt(6) == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).getDefaultState());
                    for (BlockPos b : BlockPos.iterate(-16, -60, -9, 16, -54, -9)) {
                        boolean pillar = Math.floorMod(b.getX(), 5) == 0;
                        if (pillar || b.getY() == -54 || b.getY() == -60) w.setBlockState(pillar ? b.south() : b, (pillar ? Blocks.POLISHED_ANDESITE : r.nextInt(4) == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).getDefaultState());
                        w.setBlockState(b.north(2), Blocks.OAK_LEAVES.getDefaultState().with(net.minecraft.block.LeavesBlock.PERSISTENT, true));
                    }
                }
                w.getEntitiesByType(EntityType.ARMOR_STAND, e -> true).forEach(net.minecraft.entity.Entity::discard);
                for (int i = 0; i < SUITS.length; i++) {
                    if (shot > 0 && i != shot - 1) continue;
                    ArmorStandEntity e = new ArmorStandEntity(EntityType.ARMOR_STAND, w);
                    int k = i - 4;
                    e.refreshPositionAndAngles(C.x + (shot > 0 ? 0 : k * 1.25), C.y, C.z - (shot > 0 ? 0 : Math.abs(k) * .5), shot > 0 ? 0 : k * 4, 0);
                    e.setHideBasePlate(true);
                    suit = SUITS[i];
                    equip(e, Hyperarmor.KABUTO);
                    w.spawnEntity(e);
                }
                p.getAbilities().flying = false;
                p.sendAbilitiesUpdate();
                if (shot == 0) p.networkHandler.requestTeleport(C.x, C.y, C.z + 6.6, 180, 4);
                else p.networkHandler.requestTeleport(C.x + .9, C.y, C.z + 3.4, 165.2f, 8);
            });
        }
        client.options.hudHidden = true;
        if (phase == 76 && t > 260) {
            ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_" + tag + "_" + shot + ".png", client.getFramebuffer(), text -> {});
            log("shot " + shot + ": " + client.getCurrentFps() + " fps");
        }
        return true;
    }

    private static boolean size(MinecraftClient client, String tag, int t) {
        int shot = Math.max(0, t - 240) / 50, phase = t < 240 ? t : (t - 240) % 50 + (t < 290 ? 1 : 0);      // all nine have to be fetched first
        if (shot > 8) return false;
        var o = client.options;
        if (phase == 0) {
            o.setPerspective(shot < 3 || shot == 7 || shot == 8 ? Perspective.FIRST_PERSON : shot == 5 ? Perspective.THIRD_PERSON_BACK : Perspective.THIRD_PERSON_FRONT);
            o.getFov().setValue(shot == 0 ? 62 : 55);
            o.forwardKey.setPressed(shot == 5);
            client.getServer().execute(() -> {
                ServerPlayerEntity p = player(client);
                ServerWorld w = p.getServerWorld();
                if (shot == 0) {
                    client.getServer().setDifficulty(Difficulty.NORMAL, true);
                    w.getEntitiesByType(EntityType.ARMOR_STAND, e -> true).forEach(net.minecraft.entity.Entity::discard);
                    for (int i = 0; i < SUITS.length + 2; i++) {
                        net.minecraft.entity.LivingEntity e = i % 10 == 0 ? new HuskEntity(EntityType.HUSK, w) : new ArmorStandEntity(EntityType.ARMOR_STAND, w);
                        e.refreshPositionAndAngles(C.x + (i - 5) * 1.35, C.y, C.z, 0, 0);
                        if (e instanceof HuskEntity h) {
                            h.setAiDisabled(true);
                            h.setPersistent();
                            h.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(.9375 / 1.0625);
                        } else {
                            suit = SUITS[i - 1];
                            equip(e, Hyperarmor.KABUTO);
                        }
                        w.spawnEntity(e);
                    }
                }
                p.getAbilities().flying = false;
                p.sendAbilitiesUpdate();
                if (shot >= 3) {
                    suit = shot == 4 || shot == 7 ? "cyborg" : shot == 6 ? "samurai" : "golem";
                    equip(p, Hyperarmor.KABUTO);
                    if (shot == 6) p.equipStack(EquipmentSlot.HEAD, ItemStack.EMPTY);
                    p.setStackInHand(Hand.MAIN_HAND, new ItemStack(shot == 6 ? Items.TORCH : sword()));
                }
                if (shot == 0) p.networkHandler.requestTeleport(C.x, C.y, C.z + 7.6, 180, 2);
                else if (shot == 1) p.networkHandler.requestTeleport(C.x - 4.6, C.y, C.z + 5, 180, 4);
                else if (shot == 2) p.networkHandler.requestTeleport(C.x + 4.6, C.y, C.z + 5, 180, 4);
                else p.networkHandler.requestTeleport(C.x + (shot == 5 ? 3 : 5.4), C.y, C.z + (shot == 5 ? -14 : 1.2), shot == 5 ? 20 : 0, shot >= 7 ? 62 : 4);
            });
        }
        o.hudHidden = true;
        if (phase == 46 && t > 240) {
            ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_" + tag + "_" + shot + ".png", client.getFramebuffer(), text -> {});
            log("shot " + shot + ": " + client.getCurrentFps() + " fps");
        }
        return true;
    }

    private static float shuffled;
    private static float[] stood;

    /** Every suit standing still with the inventory open: how far its feet go, which should be nowhere. */
    private static boolean salsa(MinecraftClient client, String tag, int t) {
        int which = t / 60, phase = t % 60;
        if (which >= SUITS.length) return false;
        if (phase == 0) {
            client.setScreen(null);
            client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            client.getServer().execute(() -> {
                ServerPlayerEntity q = player(client);
                q.networkHandler.requestTeleport(C.x + 3, C.y, C.z - 14, 20, 5);
                suit = SUITS[which];
                equip(q, Hyperarmor.KABUTO);
                q.setStackInHand(Hand.MAIN_HAND, new ItemStack(sword()));
                q.setStackInHand(Hand.OFF_HAND, new ItemStack(suit.equals("emerald") ? Hyperarmor.EMERALD_SHIELD : Items.AIR));
            });
            shuffled = 0;
            stood = null;
        }
        if (phase == 20) client.setScreen(new InventoryScreen(client.player));
        if (phase == 23 && client.currentScreen != null) {       // the chest at the lower right: the tab with the wearer in it
            double x = client.currentScreen.width * .675, y = client.currentScreen.height * .792;
            client.currentScreen.mouseClicked(x, y, 0);
            client.currentScreen.mouseReleased(x, y, 0);
        }
        if (phase >= 32) {
            Motion m = Motion.known(client.player);
            float[] now = new float[6];
            for (int i = 0; i < 2; i++) System.arraycopy(m.feet[i].at, 0, now, 3 * i, 3);
            if (phase == 32 && Motion.pictured(client.player) == null) log("ERROR: no figure in the inventory");
            if (stood != null) for (int i = 0; i < 6; i++) shuffled += Math.abs(now[i] - stood[i]);
            stood = now;
        }
        if (phase == 50) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_" + tag + "_" + which + ".png", client.getFramebuffer(), text -> {});
        if (phase == 59) log(String.format("%s: feet went %.1f cm in 1.35 s with the inventory open", SUITS[which], shuffled * 100));
        return true;
    }

    /** Every suit, in the middle of a stroke, taken off in the creative inventory piece by piece, beginning with each of the four; then once with another sword put into the hand instead. */
    private static boolean strip(MinecraftClient client, String tag, int t) {
        int step = t / 34, phase = t % 34, which = step / 5, first = step % 5;
        if (which >= SUITS.length) return false;
        var p = client.player;
        String mine = SUITS[SUITS.length - 1 - which], other = SUITS[(SUITS.length - which) % SUITS.length];
        if (phase == 0) {
            client.setScreen(null);
            client.options.setPerspective(first % 2 == 0 ? Perspective.THIRD_PERSON_FRONT : Perspective.FIRST_PERSON);
            client.getServer().execute(() -> {
                ServerPlayerEntity q = player(client);
                q.networkHandler.requestTeleport(C.x + 3, C.y, C.z - 14, 20, 5);
                suit = mine;
                equip(q, Hyperarmor.KABUTO);
                q.setStackInHand(Hand.MAIN_HAND, new ItemStack(sword()));
                q.setStackInHand(Hand.OFF_HAND, new ItemStack(mine.equals("emerald") ? Hyperarmor.EMERALD_SHIELD : Items.AIR));
            });
        }
        if (phase == 8) {
            if (!Swordplay.fighting()) log("ERROR: " + mine + " does not fight");
            else Swordplay.take(Swordplay.me().stance.next(first % 2));
        }
        if (phase == 11 && Swordplay.fighting()) Swordplay.cut();
        if (phase == 13 && first < 4) client.setScreen(new InventoryScreen(p));
        if (first < 4 && phase >= 15 && phase < 31 && (phase - 15) % 4 == 0) {
            int slot = 5 + (first + (phase - 15) / 4) % 4;        // as the bin in the creative inventory does it
            p.playerScreenHandler.getSlot(slot).setStack(ItemStack.EMPTY);
            client.interactionManager.clickCreativeStack(ItemStack.EMPTY, slot);
        }
        if (first == 4 && phase == 15) {
            suit = other;
            ItemStack blade = new ItemStack(sword());
            suit = mine;
            p.playerScreenHandler.getSlot(36 + p.getInventory().selectedSlot).setStack(blade);
            client.interactionManager.clickCreativeStack(blade, 36 + p.getInventory().selectedSlot);
        }
        if (phase == 17 && first == 0) {
            log(mine + ": " + (client.currentScreen == null ? "no screen" : client.currentScreen.getClass().getSimpleName()));
            ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_" + tag + "_" + which + ".png", client.getFramebuffer(), text -> {});
        }
        if (phase == 33 && first < 4) {
            boolean bare = true;
            for (ItemStack worn : p.getArmorItems()) bare &= worn.isEmpty();
            if (!bare) log("ERROR: " + mine + " still wears something");
        }
        return true;
    }

    private static final String[] SUITS = {"samurai", "knight", "gold", "black", "emerald", "quartz", "magma", "cyborg", "golem"};

    /** All eight suits, one after the other: how long the game stops for each, what it costs to have them there; then all of them near, far and out of sight. */
    private static boolean bench(MinecraftClient client, String tag, int t) {
        int step = t / 160, phase = t % 160;
        if (step > SUITS.length + 3) return false;
        client.options.getFov().setValue(60);
        if (phase == 0) client.getServer().execute(() -> {
            ServerWorld w = client.getServer().getOverworld();
            ServerPlayerEntity p = player(client);
            p.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(.25);
            p.getAbilities().flying = true;
            p.sendAbilitiesUpdate();
            if (step <= SUITS.length + 1) p.networkHandler.requestTeleport(C.x, C.y + .9, C.z + 7.5, 180, 3);
            if (step == SUITS.length + 2) p.networkHandler.requestTeleport(C.x, C.y + .9, C.z + 7.5, 0, 3);
            if (step == SUITS.length + 3) p.networkHandler.requestTeleport(C.x, C.y + .9, C.z + 32, 180, 0);
            if (step == 0) w.getEntitiesByType(EntityType.ARMOR_STAND, e -> true).forEach(net.minecraft.entity.Entity::discard);
            if (step >= 1 && step <= SUITS.length) {
                ArmorStandEntity stand = new ArmorStandEntity(EntityType.ARMOR_STAND, w);
                stand.refreshPositionAndAngles(C.x + (step - 5) * 1.15, C.y, C.z, 0, 0);
                suit = SUITS[step - 1];
                equip(stand, Hyperarmor.KABUTO);
                w.spawnEntity(stand);
            }
        });
        if (phase == 0 || phase == 110) { ArmorFrame.frames = ArmorFrame.longest = ArmorFrame.spent = 0; benchStart = System.nanoTime(); }
        if (phase == 109) hitch = ArmorFrame.longest / 1e6;
        if (phase == 159) {
            Runtime r = Runtime.getRuntime();
            String what = step == 0 ? "empty" : step <= SUITS.length ? SUITS[step - 1] : step == SUITS.length + 1 ? "all" : step == SUITS.length + 2 ? "behind" : "far";
            System.out.printf("[hyperarmor] bench %-8s stop %5.0f ms, then %5.1f fps, longest %4.1f ms, armour code %.2f ms a frame, java memory %d MB%n", what, hitch, ArmorFrame.frames * 1e9 / (System.nanoTime() - benchStart), ArmorFrame.longest / 1e6,
                ArmorFrame.spent / 1e6 / Math.max(ArmorFrame.frames, 1), (r.totalMemory() - r.freeMemory()) >> 20);
            if (step >= SUITS.length) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_" + tag + "_" + step + ".png", client.getFramebuffer(), text -> {});
        }
        return true;
    }

    private static double hitch;
    private static long benchStart;

    private static boolean look(MinecraftClient client, int shot, int phase) {
        client.options.getFov().setValue(50);
        if (phase == 0) client.getServer().execute(() -> {
            ServerPlayerEntity p = player(client);
            // A quarter-size flying player puts the eye anywhere without a body in the picture.
            p.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(.25);
            p.getAbilities().flying = true;
            p.sendAbilitiesUpdate();
            if (both && shot == views.length) lamps(client, client.getServer().getOverworld());
            float[] v = LOOK[views[shot % views.length]];
            p.networkHandler.requestTeleport(C.x + v[0], C.y + v[1] - 1.62 * .25, C.z + v[2], v[3], v[4]);
        });
        return true;
    }

    /** Every suit crouching: from ahead, from behind, on the move; then without a sword, and in the bearer's own eyes. */
    private static boolean golem;

    private static boolean duck(MinecraftClient client, int shot, int phase) {
        if (golem) { if (shot >= 3) return false; }
        String[] who = golem ? new String[] {"golem"} : new String[] {"knight", "gold", "black", "emerald", "quartz", "magma", "cyborg"};
        if (shot >= 23) return false;
        var o = client.options;
        int kind = shot < 21 ? shot % 3 : 3;
        if (phase == 0) {
            suit = shot < 21 ? who[shot / 3] : shot == 21 ? "gold" : "emerald";
            o.setPerspective(shot == 22 ? Perspective.FIRST_PERSON : kind == 1 ? Perspective.THIRD_PERSON_BACK : Perspective.THIRD_PERSON_FRONT);
            o.getFov().setValue(shot == 22 ? 70 : 52);
            o.forwardKey.setPressed(kind == 2);
            o.sneakKey.setPressed(false);
            client.getServer().execute(() -> {
                ServerPlayerEntity p = player(client);
                p.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(1);
                p.getAbilities().flying = false;
                p.sendAbilitiesUpdate();
                p.networkHandler.requestTeleport(C.x + 3, C.y, C.z - 14, 20, 5);
                p.setStackInHand(Hand.MAIN_HAND, new ItemStack(shot == 21 ? Items.AIR : sword()));
                p.setStackInHand(Hand.OFF_HAND, new ItemStack(suit.equals("emerald") ? Hyperarmor.EMERALD_SHIELD : Items.AIR));
                equip(p, Hyperarmor.KABUTO);
            });
        }
        if (phase == 8) o.sneakKey.setPressed(true);
        o.useKey.setPressed(shot == 22 && phase > 15);
        // turned a little, to be seen from the side as well
        if (phase == 10 && kind != 2 && shot != 22) client.player.setYaw(client.player.getYaw() + 1);
        return true;
    }

    private static boolean move(MinecraftClient client, int shot, int phase) {
        if (shot >= 12) return false;
        var o = client.options;
        if (phase == 0) {
            boolean first = shot >= 7 && shot <= 10;
            o.setPerspective(first ? Perspective.FIRST_PERSON : shot % 2 == 0 ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK);
            o.getFov().setValue(first ? 70 : 38);
            o.forwardKey.setPressed(shot == 1 || shot == 2 || shot == 5);
            o.sprintKey.setPressed(shot == 2);
            o.sneakKey.setPressed(shot == 3);
            client.getServer().execute(() -> {
                ServerPlayerEntity p = player(client);
                p.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(1);
                p.getAbilities().flying = false;
                p.sendAbilitiesUpdate();
                boolean sword = shot >= 4 && shot <= 8;
                p.networkHandler.requestTeleport(C.x + 3, C.y, C.z - 14, shot == 10 ? 180 : 20, shot == 10 ? 60 : 5);
                p.setStackInHand(Hand.MAIN_HAND, new ItemStack(sword ? sword() : shot == 3 ? Items.TORCH : Items.AIR));
                if (suit.equals("emerald")) p.setStackInHand(Hand.OFF_HAND, new ItemStack(shot >= 4 && shot <= 9 ? Hyperarmor.EMERALD_SHIELD : Items.AIR));
                equip(p, shot < 9 && shot % 2 == 0 ? Hyperarmor.HORNED_KABUTO : Hyperarmor.KABUTO);
                if (shot == 0) p.equipStack(EquipmentSlot.HEAD, ItemStack.EMPTY);
            });
        }
        if (shot == 11 && phase == 5) client.getServer().execute(() -> player(client).changeGameMode(GameMode.SURVIVAL));
        if (shot == 11 && phase == 20) {
            client.setScreen(new InventoryScreen(client.player));
            org.lwjgl.glfw.GLFW.glfwSetCursorPos(client.getWindow().getHandle(), client.getWindow().getWidth() * .42, client.getWindow().getHeight() * .30);
        }
        // the shield goes up from outside, from behind and in the bearer's eyes
        if (suit.equals("emerald")) o.useKey.setPressed((shot == 4 || shot == 8 || shot == 9) && phase > 12);
        if (suit.equals("emerald") && shot == 9 && (phase == 5 || phase == 30 || phase == 38)) client.getServer().execute(() -> {     // does the shield stop a blow from ahead, and only that?
            ServerPlayerEntity p = player(client);
            if (phase == 5) {
                p.changeGameMode(GameMode.SURVIVAL);
                client.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
                return;
            }
            HuskEntity d = new HuskEntity(EntityType.HUSK, p.getServerWorld());
            Vec3d at = p.getPos().add(Vec3d.fromPolar(0, p.getYaw()).multiply(phase == 30 ? 2 : -2));
            d.setPosition(at);
            float h = p.getHealth();
            p.timeUntilRegen = 0;
            p.damage(p.getServerWorld(), p.getDamageSources().mobAttack(d), 8);
            log((phase == 30 ? "ahead" : "behind") + ", blocking " + p.isBlocking() + ": blow of 8 cost " + (h - p.getHealth()));
        });
        // catch the blade half way through the cut
        if ((shot == 6 || shot == 8) && phase == SETTLE - 5) client.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    private static final java.util.List<HuskEntity> DUMMIES = new java.util.ArrayList<>();
    private static float before;
    private static Vec3d from;

    private static void log(String text) { System.out.println("[hyperarmor] fight: " + text); }

    private static float health() {
        float h = 0;
        for (HuskEntity d : DUMMIES) h += d.getHealth();
        return h;
    }

    /** A blow from the first dummy, as the game would deal it. */
    private static void struck(ServerPlayerEntity p, float amount) { p.damage(p.getServerWorld(), p.getDamageSources().mobAttack(DUMMIES.getFirst()), amount); }

    private static boolean fight(MinecraftClient client, int shot, int phase) {
        if (shot >= 19) return false;
        var o = client.options;
        var server = client.getServer();
        int hit = SETTLE - (shot == 15 || shot == 16 ? 10 : 8);       // the picture follows six ticks later; the slowest cut takes seven to land
        if (phase == 0) {
            boolean eyes = shot >= 4 && shot <= 8 || shot == 12 || shot == 16;
            o.setPerspective(eyes ? Perspective.FIRST_PERSON : shot < 4 || shot == 9 ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK);
            o.getFov().setValue(eyes ? 70 : 42);
            holdGuard = false;
            Swordplay.lower();
            server.execute(() -> {
                ServerPlayerEntity p = player(client);
                if (shot == 0) p.changeGameMode(GameMode.SURVIVAL);
                DUMMIES.forEach(d -> d.discard());
                DUMMIES.clear();
                p.setHealth(20);
                p.timeUntilRegen = 0;
                p.networkHandler.requestTeleport(C.x + 3, C.y, C.z - 14, 20, shot < 4 ? 38 : 5);     // looking down puts the front camera low
                equip(p, shot % 2 == 0 ? Hyperarmor.HORNED_KABUTO : Hyperarmor.KABUTO);
                if (shot == 18) p.equipStack(EquipmentSlot.FEET, ItemStack.EMPTY);
                p.setStackInHand(Hand.MAIN_HAND, shot == 17 ? ItemStack.EMPTY : new ItemStack(Hyperarmor.KATANA));
                float[][] places = shot < 10 ? new float[0][] : shot == 14 ? new float[][] {{0, 2}, {1.6f, 1.2f}, {-1.6f, 1.2f}} : new float[][] {{0, 2}};
                for (float[] at : places) {
                    HuskEntity d = new HuskEntity(EntityType.HUSK, p.getServerWorld());
                    float a = 20 * net.minecraft.util.math.MathHelper.RADIANS_PER_DEGREE, c = net.minecraft.util.math.MathHelper.cos(a), s = net.minecraft.util.math.MathHelper.sin(a);
                    d.refreshPositionAndAngles(C.x + 3 + at[0] * c - at[1] * s, C.y, C.z - 14 + at[0] * s + at[1] * c, 200, 0);
                    d.setAiDisabled(true);
                    d.setPersistent();
                    d.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(200);
                    d.setHealth(200);
                    p.getServerWorld().spawnEntity(d);
                    DUMMIES.add(d);
                }
            });
        }
        if (phase == 3) {
            Stance stance = shot < 8 ? Stance.values()[shot % 4] : shot == 14 ? Stance.WAKI : shot == 15 || shot == 16 ? Stance.JODAN : Stance.CHUDAN;
            if (Swordplay.fighting()) Swordplay.take(stance);
        }
        if (phase == 30 && shot >= 10) server.execute(() -> before = health());
        switch (shot) {
            case 8, 9 -> { if (phase == 25) holdGuard = Swordplay.raise(); }
            case 10, 14, 15, 16 -> { if (phase == hit) client.execute(() -> log(shot + " stroke taken by the mod: " + Swordplay.attack(client))); }
            case 11, 12 -> {     // deflect, then answer
                if (phase == 26) holdGuard = Swordplay.raise();
                if (phase == 29) server.execute(() -> {
                    ServerPlayerEntity p = player(client);
                    struck(p, 8);
                    log("deflected blow of 8: health " + p.getHealth() + ", attacker slowed " + DUMMIES.getFirst().hasStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS));
                });
                if (phase == hit) Swordplay.cut();
            }
            case 13 -> {         // blocks until the guard breaks
                if (phase == 5) holdGuard = Swordplay.raise();
                if (phase >= 20 && phase <= 40 && phase % 10 == 0) server.execute(() -> {
                    ServerPlayerEntity p = player(client);
                    float h = p.getHealth();
                    p.timeUntilRegen = 0;
                    struck(p, 8);
                    log("blocked blow of 8 cost " + (h - p.getHealth()) + " health");
                });
                if (phase == 42) log("spirit left " + Swordplay.me().ki + ", guard broken for " + Swordplay.me().broken);
            }
            case 17 -> {
                if (phase == 20) server.execute(() -> player(client).setStackInHand(Hand.MAIN_HAND, new ItemStack(Hyperarmor.KATANA)));
                if (phase == hit) {
                    Swordplay.cut();
                    log("first stroke after drawing: " + Swordplay.me().cut);
                }
            }
            default -> {}
        }
        if (shot == 18) {        // without the shins the sword is only a sword; and with nobody near, the step
            if (phase == 10) log("incomplete armour fights: " + Swordplay.fighting());
            if (phase == 12) server.execute(() -> equip(player(client), Hyperarmor.KABUTO));
            if (phase == 20) {
                from = client.player.getPos();
                Swordplay.step(client.player);
            }
            if (phase == 23) server.execute(() -> {
                ServerPlayerEntity p = player(client);
                float h = p.getHealth();
                p.timeUntilRegen = 0;
                struck(p, 8);
                log("blow during the step cost " + (h - p.getHealth()));
            });
            if (phase == 40) log("step went " + client.player.getPos().distanceTo(from) + " m, spirit " + Swordplay.me().ki);
        }
        if (phase == SETTLE - 1 && shot >= 10 && shot != 13 && shot != 18) server.execute(() -> log("shot " + shot + " took " + (before - health()) + " health from " + DUMMIES.size() + " dummies"));
        return true;
    }

    /** The other two suits: guards, every stroke of every guard, blocking, the step and the finisher. */
    private static boolean school(MinecraftClient client, int shot, int phase) {
        if (shot >= 19) return false;
        var o = client.options;
        var server = client.getServer();
        boolean gold = suit.equals("gold"), black = suit.equals("black");
        Stance[] all = black ? new Stance[] {Stance.HEADSMAN, Stance.REAVER} : gold ? new Stance[] {Stance.FALCON, Stance.LONG_POINT} : new Stance[] {Stance.ROOF, Stance.TAIL};
        int stroke = shot >= 6 && shot < 12 ? (shot - 6) % 3 : -1;
        Stance stance = shot < 6 ? all[shot % 2] : shot < 12 ? all[(shot - 6) / 3] : all[0];
        dev.hyperarmor.combat.Cut cut = shot == 14 || black && shot == 15 ? all[0].school.finisher : stroke >= 0 ? stance.series[stroke] : null;
        int begin = cut == null ? 0 : SETTLE - 4 - cut.hit - (shot == 14 ? 1 : 0);        // the picture catches the blow landing
        if (black) begin = shot == 14 ? 8 : shot == 15 ? 15 : shot == 9 ? 13 : begin;      // the ground opening; the cracks creeping; and time to bleed
        if (phase == 0) {
            boolean eyes = shot >= 2 && shot <= 4 || shot == 17;
            o.setPerspective(eyes ? Perspective.FIRST_PERSON : shot < 6 || black && shot >= 13 && shot <= 15 ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK);
            o.getFov().setValue(eyes ? 70 : shot == 14 || shot == 15 && black ? 60 : 46);
            holdGuard = false;
            o.sneakKey.setPressed(false);
            o.hudHidden = black && (shot < 2 || shot >= 13 && shot <= 15);
            Swordplay.lower();
            server.execute(() -> {
                ServerPlayerEntity p = player(client);
                if (shot == 0) p.changeGameMode(GameMode.SURVIVAL);
                DUMMIES.forEach(d -> d.discard());
                DUMMIES.clear();
                p.setHealth(shot == 14 ? 10 : 20);
                p.timeUntilRegen = 0;
                p.networkHandler.requestTeleport(C.x + 3, C.y, C.z - 14, black && shot == 13 ? -6 : 20, shot < 6 || black && shot >= 13 && shot <= 15 ? 18 : 8);
                equip(p, Hyperarmor.KABUTO);
                p.setStackInHand(Hand.MAIN_HAND, new ItemStack(sword()));
                boolean crowd = shot == 14 || shot == 15 && black || cut != null && cut.wide();
                float[][] places = shot < 6 ? new float[0][] : (shot == 14 || shot == 15) && black ? new float[][] {{2.3f, 1.2f}, {-2.3f, 1.2f}, {-2.2f, -1.6f}, {2.2f, -1.6f}} : shot == 14 && !gold ? new float[][] {{0, 2}, {2.4f, 1}, {-2.4f, 1}, {0, -3}} : shot == 14 ? new float[][] {{0, 2.2f}, {.6f, 4}, {-.5f, 5.5f}} : crowd ? new float[][] {{0, 2.4f}, {1.9f, 1.2f}, {-1.9f, 1.2f}} : shot == 13 ? new float[][] {{black ? 2.2f : 0, gold ? 5 : black ? 4.5f : 3.5f}} : shot == 16 && black ? new float[][] {{0, 4}, {1.5f, 4}, {-1.5f, 4}, {.8f, 5}} : new float[][] {{0, 2.1f}};
                for (float[] at : places) {
                    HuskEntity d = new HuskEntity(EntityType.HUSK, p.getServerWorld());
                    float a = 20 * net.minecraft.util.math.MathHelper.RADIANS_PER_DEGREE, c = net.minecraft.util.math.MathHelper.cos(a), s = net.minecraft.util.math.MathHelper.sin(a);
                    d.refreshPositionAndAngles(C.x + 3 + at[0] * c - at[1] * s, C.y, C.z - 14 + at[0] * s + at[1] * c, 200, 0);
                    d.setAiDisabled(!(black && (shot == 13 || shot == 16)));
                    d.setPersistent();
                    d.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(black && shot == 16 ? 20 : 200);
                    d.setHealth(black && shot == 16 ? 20 : black && shot == 14 && !DUMMIES.isEmpty() && DUMMIES.size() < 3 ? 40 : 200);
                    p.getServerWorld().spawnEntity(d);
                    DUMMIES.add(d);
                }
            });
        }
        if (phase == 3 && Swordplay.fighting()) Swordplay.take(stance);
        if (black && phase == 4) server.execute(() -> {
            var f = dev.hyperarmor.combat.Kenjutsu.fighter(player(client));
            f.charge = 0;
            f.gather(shot < 6 ? new float[] {0, 50, 30, 100, 70, 100}[shot] : shot >= 14 && shot < 18 ? 100 : 0);
        });
        if (black && phase == 4 && (shot == 14 || shot == 15)) Swordplay.me().charge = 100;
        if (black && shot == 15) {
            if (black && phase == SETTLE - 2) server.execute(() -> log("execution: " + dev.hyperarmor.combat.Kenjutsu.dread(player(client), DUMMIES.getFirst()) + ", health " + player(client).getHealth()));
            if (phase == begin - 3) o.sneakKey.setPressed(true);
            if (phase == begin) Swordplay.cut();
        }
        if (black && shot == 16) {
            if (phase == 5) server.execute(() -> DUMMIES.forEach(d -> d.setTarget(player(client))));
            if (phase > 5 && phase % 8 == 0) server.execute(() -> {
                StringBuilder b = new StringBuilder("facing a full sword, at tick " + phase + ":");
                for (HuskEntity d : DUMMIES) b.append(String.format(java.util.Locale.ROOT, " %.1f m%s", d.distanceTo(player(client)), dev.hyperarmor.combat.Kenjutsu.dread(player(client), d).endsWith("true") ? " (backs off)" : ""));
                log(b.toString());
            });
        }
        if (black && shot == 17 && phase == SETTLE - 8) Swordplay.step(client.player);
        if (black && shot == 13 && phase >= 29 && phase % 5 == 4) server.execute(() -> log("dragged: now " + DUMMIES.getFirst().distanceTo(player(client)) + " m away"));
        if (phase == 12) server.execute(() -> before = health());
        if (shot == 4 && phase == 25 || shot == 5 && phase == 25) holdGuard = Swordplay.raise();
        if (stroke >= 0 && phase == begin) {
            Swordplay.me().skip(stroke);
            server.submit(() -> dev.hyperarmor.combat.Kenjutsu.fighter(player(client)).skip(stroke)).join();
            Swordplay.cut();
            log(shot + " " + stance + " stroke " + Swordplay.me().cut);
        }
        if (shot == 12) {         // knight: the wall; paladin: deflect, answer
            if (phase == 26) holdGuard = Swordplay.raise();
            if (phase == 30) server.execute(() -> {
                ServerPlayerEntity p = player(client);
                p.setHealth(15);
                struck(p, 8);
                log("met blow of 8 in guard: health 15 -> " + p.getHealth() + ", attacker lost " + (200 - DUMMIES.getFirst().getHealth()) + ", charge " + dev.hyperarmor.combat.Kenjutsu.fighter(p).charge);
            });
            if (phase == 37 && gold) {
                Swordplay.cut();
                log("answer: " + Swordplay.me().cut);
            }
        }
        if (shot == 13) {         // the charge, or the leap and the blow out of it
            if (phase == 10) from = client.player.getPos();
            if (phase == (gold ? 20 : black ? 27 : 30)) Swordplay.step(client.player);
            if (gold && phase == 31) {
                Swordplay.cut();
                log("in the air at " + (client.player.getY() - C.y) + " m: " + Swordplay.me().cut);
            }
            if (phase == SETTLE - 1) log("moved " + client.player.getPos().distanceTo(from) + " m, health " + client.player.getHealth());
        }
        if (shot == 14) {
            if (phase == 15 && !black) {
                Swordplay.me().charge = 100;
                server.execute(() -> dev.hyperarmor.combat.Kenjutsu.fighter(player(client)).charge = 100);
            }
            if (phase == begin - 3) o.sneakKey.setPressed(true);
            if (phase == begin) {
                Swordplay.cut();
                log("finisher: " + Swordplay.me().cut);
            }
        }
        if (shot == 15 && phase == 10) log("health after the finisher " + client.player.getHealth());
        // from the top of a tower: only the leaper lands softly
        if (shot == 16 && phase == 20 && gold) Swordplay.step(client.player);
        if (shot == 18 && phase == 5) server.execute(() -> player(client).equipStack(EquipmentSlot.FEET, ItemStack.EMPTY));
        if (shot == 18 && phase == 20) {
            log("incomplete armour fights: " + Swordplay.fighting());
            client.player.swingHand(Hand.MAIN_HAND);
        }
        if (phase == SETTLE - 1 && shot >= 6 && shot < 17) server.execute(() -> log("shot " + shot + " took " + (before - health()) + " health from " + DUMMIES.size() + " dummies"));
        return true;
    }

    private static Vec3d spot(float right, float ahead) {
        float a = 20 * net.minecraft.util.math.MathHelper.RADIANS_PER_DEGREE, c = net.minecraft.util.math.MathHelper.cos(a), s = net.minecraft.util.math.MathHelper.sin(a);
        return new Vec3d(C.x + 3 + right * c - ahead * s, C.y, C.z - 14 + right * s + ahead * c);
    }

    private static void arrow(ServerPlayerEntity p, float ahead) {
        ServerWorld w = p.getServerWorld();
        var arrow = new net.minecraft.entity.projectile.ArrowEntity(w, DUMMIES.getFirst(), new ItemStack(Items.ARROW), null);
        Vec3d at = spot(0, ahead).add(0, 1.3, 0);
        arrow.setPosition(at);
        Vec3d way = p.getPos().add(0, 1.2, 0).subtract(at);
        arrow.setVelocity(way.x, way.y + .1, way.z, 1.8f, 0);
        w.spawnEntity(arrow);
    }

    /** The magma knight: both stances, every stroke, the crack and what it does afterwards, the crust, fire and water, the surge, the eruption with its rocks. */
    private static boolean caldera(MinecraftClient client, int shot, int phase) {
        if (shot >= 22) return false;
        var o = client.options;
        var server = client.getServer();
        int stroke = shot >= 5 && shot < 11 ? (shot - 5) % 3 : -1;
        Stance stance = shot == 1 || shot == 3 || shot >= 8 && shot < 11 ? Stance.FLOW : Stance.BASALT;
        dev.hyperarmor.combat.Cut cut = stroke >= 0 ? stance.series[stroke] : null;
        int begin = cut == null ? 0 : SETTLE - 8 - cut.hit;
        boolean later = shot == 11 || shot == 18 || shot == 20;       // what the shot before has left
        if (phase == 0) {
            boolean eyes = shot == 2 || shot == 3 || shot == 7 || shot == 13 || shot >= 19 && shot < 21;
            o.setPerspective(eyes ? Perspective.FIRST_PERSON : shot < 5 || shot == 21 ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK);
            o.getFov().setValue(eyes ? 70 : shot >= 16 && shot < 21 ? 75 : shot > 4 && shot < 12 ? 60 : 44);
            o.sneakKey.setPressed(false);
            holdGuard = false;
            Swordplay.lower();
            if (!later) server.execute(() -> {
                ServerPlayerEntity p = player(client);
                ServerWorld w = p.getServerWorld();
                if (shot == 0) p.changeGameMode(GameMode.SURVIVAL);
                DUMMIES.forEach(d -> d.discard());
                DUMMIES.clear();
                p.setHealth(20);
                p.timeUntilRegen = 0;
                p.networkHandler.requestTeleport(C.x + 3, C.y, C.z - 14, 20, 14);
                equip(p, Hyperarmor.KABUTO);
                p.setStackInHand(Hand.MAIN_HAND, new ItemStack(sword()));
                float[][] places = shot < 5 || shot == 14 || shot == 21 ? new float[0][] : shot == 10 ? new float[][] {{0, 2.4f}, {1.9f, 3.4f}, {-1.9f, 3.4f}} : shot == 16 ? new float[][] {{.3f, 3}, {0, 9}} : shot >= 17 ? new float[][] {{0, 2.6f}, {2.4f, 2}, {-2, 5}, {1, 9}} : shot == 7 ? new float[][] {{0, 2.2f}, {0, 5}, {.3f, 8}, {3, 5}} : cut != null && cut.wide() ? new float[][] {{0, 2.4f}, {1.9f, 1.4f}, {-1.9f, 1.4f}, {0, 5}} : new float[][] {{0, 2.1f}};
                for (float[] at : places) {
                    HuskEntity d = new HuskEntity(EntityType.HUSK, w);
                    Vec3d v = spot(at[0], at[1]);
                    d.refreshPositionAndAngles(v.x, v.y, v.z, 200, 0);
                    d.setAiDisabled(shot != 16);
                    d.setPersistent();
                    d.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(200);
                    d.setHealth(200);
                    w.spawnEntity(d);
                    DUMMIES.add(d);
                }
            });
        }
        o.hudHidden = shot < 2 || shot == 4 || shot >= 16 && shot != 19;
        if (phase == 3 && Swordplay.fighting() && !later) Swordplay.take(stance);
        if (phase == 4 && !later) server.execute(() -> {
            var f = dev.hyperarmor.combat.Kenjutsu.fighter(player(client));
            f.ki = 100;
            f.charge = shot == 17 || shot == 19 || shot == 21 ? 100 : shot == 15 ? 60 : 0;
        });
        if (phase == 6 && (shot == 17 || shot == 19)) Swordplay.me().charge = 100;
        if (phase == 12 && !later) server.execute(() -> before = health());
        if (shot == 4 && phase == 8 || (shot == 12 || shot == 13) && phase == 12) holdGuard = Swordplay.raise();
        if (stroke >= 0 && phase == begin) {
            Swordplay.me().skip(stroke);
            server.submit(() -> dev.hyperarmor.combat.Kenjutsu.fighter(player(client)).skip(stroke)).join();
            Swordplay.cut();
            log(shot + " " + stance + " stroke " + Swordplay.me().cut);
        }
        if ((shot == 12 || shot == 13) && phase == 28) server.execute(() -> {
            ServerPlayerEntity p = player(client);
            p.timeUntilRegen = 0;
            float h = p.getHealth();
            struck(p, 8);
            log("blocked: cost " + (h - p.getHealth()) + " health, attacker burns " + DUMMIES.getFirst().isOnFire() + ", " + dev.hyperarmor.combat.Kenjutsu.caldera(p));
        });
        if (shot == 12 && phase == SETTLE - 6) {
            holdGuard = false;
            Swordplay.lower();
        }
        if (shot == 14 && phase == 20) server.execute(() -> {
            ServerPlayerEntity p = player(client);
            float h = p.getHealth();
            p.setOnFireFor(5);
            p.damage(p.getServerWorld(), p.getDamageSources().onFire(), 4);
            p.timeUntilRegen = 0;
            p.damage(p.getServerWorld(), p.getDamageSources().hotFloor(), 4);
            float fire = h - p.getHealth();
            p.timeUntilRegen = 0;
            p.damage(p.getServerWorld(), p.getDamageSources().lava(), 4);
            log("fire cost " + fire + " health, lava " + (h - fire - p.getHealth()));
        });
        if (shot == 15 && (phase == 15 || phase == 35)) server.execute(() -> {
            ServerPlayerEntity p = player(client);
            log("water at the feet " + (phase == 15) + ", " + dev.hyperarmor.combat.Kenjutsu.caldera(p));
            p.getServerWorld().setBlockState(p.getBlockPos(), phase == 15 ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState());
        });
        if (shot == 16) {
            if (phase == 24) {
                from = client.player.getPos();
                Swordplay.step(client.player);
            }
            if (phase == 42) log("surged " + client.player.getPos().distanceTo(from) + " m");
        }
        if (shot == 17 || shot == 19) {
            int at = SETTLE - 21;
            if (phase == at - 3) o.sneakKey.setPressed(true);
            if (phase == at) {
                Swordplay.cut();
                log("finisher: " + Swordplay.me().cut);
            }
            if (phase == at + 6) o.sneakKey.setPressed(false);
        }
        if ((shot == 18 || shot == 20) && phase == 12) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_fightmagma_" + shot + "_early.png", client.getFramebuffer(), text -> {});
        if (phase == SETTLE - 1 && shot >= 5 && shot < 21 && shot != 13 && shot != 14) server.execute(() -> log("shot " + shot + " took " + (before - health()) + " health from " + DUMMIES.size() + " dummies, " + dev.hyperarmor.combat.Kenjutsu.caldera(player(client))));
        return true;
    }

    /** The golem: both ways of standing, every blow, arms up under blows, the boulder, the quake from outside and through his own eyes, moss, and hands that still dig. */
    private static boolean colossus(MinecraftClient client, int shot, int phase) {
        if (shot >= 25) return false;      // the last one: seven quiet seconds after the blow, too hungry to heal by himself
        var o = client.options;
        var server = client.getServer();
        int stroke = shot >= 5 && shot < 11 ? (shot - 5) % 3 : shot == 11 ? 2 : -1;
        Stance stance = shot == 1 || shot == 3 || shot >= 8 && shot < 11 ? Stance.AVALANCHE : Stance.MOUNTAIN;
        dev.hyperarmor.combat.Cut cut = stroke >= 0 ? stance.series[stroke] : null;
        int begin = cut == null ? 0 : SETTLE - (shot == 11 ? 11 : 4) - cut.hit;
        boolean later = shot == 16;
        boolean quake = shot == 18 || shot == 19 || shot == 20;
        if (phase == 0) {
            boolean eyes = shot == 2 || shot == 3 || shot == 6 || shot == 9 || shot == 13 || shot == 17 || shot == 20 || shot >= 22;
            o.setPerspective(eyes ? Perspective.FIRST_PERSON : shot < 6 || shot == 14 || shot == 19 || shot == 21 ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK);
            o.getFov().setValue(eyes ? 70 : quake || shot == 15 || shot == 16 ? 80 : 58);
            o.sneakKey.setPressed(false);
            o.attackKey.setPressed(false);
            o.useKey.setPressed(false);
            holdGuard = false;
            Swordplay.lower();
            if (!later) server.execute(() -> {
                ServerPlayerEntity p = player(client);
                ServerWorld w = p.getServerWorld();
                p.changeGameMode(GameMode.SURVIVAL);
                DUMMIES.forEach(d -> d.discard());
                DUMMIES.clear();
                p.setHealth(shot == 21 || shot == 24 ? 8 : 20);
                p.getHungerManager().setFoodLevel(shot == 24 ? 10 : 20);
                p.timeUntilRegen = 0;
                p.networkHandler.requestTeleport(C.x + 3, C.y, C.z - 14, 20, shot == 22 ? 60 : shot == 16 || shot == 17 || shot == 15 ? 3 : 12);
                equip(p, Hyperarmor.KABUTO);
                p.setStackInHand(Hand.MAIN_HAND, new ItemStack(shot == 23 ? Items.STONE_PICKAXE : Items.AIR));
                float[][] places = shot < 5 || shot == 14 || shot == 21 || shot == 22 ? new float[0][] : shot == 24 ? new float[0][] : quake ? new float[][] {{0, 2}, {2.4f, 2.4f}, {-2, -3}, {1, 6}} : shot == 15 || shot == 17 ? new float[][] {{0, 11}, {1.2f, 11.6f}, {-4, 11}} : shot >= 7 && shot < 12 ? new float[][] {{0, 2.2f}, {1.9f, 2.2f}, {-1.9f, 2.4f}} : new float[][] {{0, 2.3f}};
                for (float[] at : places) {
                    HuskEntity d = new HuskEntity(EntityType.HUSK, w);
                    Vec3d v = spot(at[0], at[1]);
                    d.refreshPositionAndAngles(v.x, v.y, v.z, 200, 0);
                    d.setAiDisabled(true);
                    d.setPersistent();
                    d.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(200);
                    d.setHealth(200);
                    w.spawnEntity(d);
                    DUMMIES.add(d);
                }
            });
        }
        o.hudHidden = shot < 2 || shot == 4 || shot >= 14 && shot != 17 && shot != 20 && shot != 22;
        if (phase == 3 && Swordplay.fighting()) Swordplay.take(stance);
        if (phase == 4) log(shot + " fighting " + Swordplay.fighting());
        if (phase == 4 && !later) server.execute(() -> {
            var f = dev.hyperarmor.combat.Kenjutsu.fighter(player(client));
            f.ki = 100;
            f.charge = quake || shot == 1 ? 100 : 0;
            f.stepTime = 999;
            f.cut = null;
        });
        if (phase == 4) {
            Swordplay.me().stepTime = 999;
            Swordplay.me().cut = null;
        }
        if (phase == 6 && quake) Swordplay.me().charge = 100;
        if (phase == 16 && !later) server.execute(() -> before = health());
        if (shot == 16 && (phase == 4 || phase == 9)) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_fightgolem_16_" + phase + ".png", client.getFramebuffer(), text -> {});
        if (shot == 4 && phase == 8) holdGuard = Swordplay.raise();
        if (shot == 12 || shot == 13) o.useKey.setPressed(phase >= 12 && phase < SETTLE - 1);        // the way the player does it, with nothing in his hand
        if (stroke >= 0 && phase == begin) {
            Swordplay.me().skip(stroke);
            server.submit(() -> dev.hyperarmor.combat.Kenjutsu.fighter(player(client)).skip(stroke)).join();
            log(shot + " " + stance + " click taken " + Swordplay.attack(client) + ", stroke " + Swordplay.me().cut);
        }
        if ((shot == 12 || shot == 13) && phase == SETTLE - 8) server.execute(() -> {
            ServerPlayerEntity p = player(client);
            p.timeUntilRegen = 0;
            float h = p.getHealth();
            struck(p, 8);
            log("blocked: cost " + (h - p.getHealth()) + " health, " + dev.hyperarmor.combat.Kenjutsu.colossus(p));
        });
        if (shot == 14 && phase == SETTLE - 10 || shot == 15 && phase == SETTLE - 20 || shot == 17 && phase == SETTLE - 10) Swordplay.step(client.player);
        if (quake) {
            int at = SETTLE - (shot == 19 ? 13 : 28);
            if (phase == at - 3) o.sneakKey.setPressed(true);
            if (phase == at) log("finisher taken " + Swordplay.attack(client) + ": " + Swordplay.me().cut);
            if (phase == at + 6) o.sneakKey.setPressed(false);
        }
        if (shot == 21 && phase == 6) server.execute(() -> {
            ServerPlayerEntity p = player(client);
            p.timeUntilRegen = 0;
            p.damage(p.getServerWorld(), p.getDamageSources().mobAttack(new HuskEntity(EntityType.HUSK, p.getServerWorld())), 3);
            log("unguarded blow of 3: health " + p.getHealth() + ", " + dev.hyperarmor.combat.Kenjutsu.colossus(p));
        });
        if (shot == 22) {
            if (phase == 5) o.attackKey.setPressed(true);
            if (phase == SETTLE - 3) log("digging " + client.interactionManager.isBreakingBlock() + ", stroke " + Swordplay.me().cut);
        }
        if (shot == 23 && phase == 20) {
            log("with a pickaxe: click taken " + Swordplay.attack(client));
            server.execute(() -> log("pickaxe attribute " + player(client).getAttributeValue(EntityAttributes.ATTACK_DAMAGE)));
        }
        if (phase == SETTLE - 1 && shot >= 5) server.execute(() -> log("shot " + shot + " took " + (before - health()) + " health from " + DUMMIES.size() + " dummies, " + dev.hyperarmor.combat.Kenjutsu.colossus(player(client)) + ", health " + player(client).getHealth()));
        return true;
    }

    /** The cyborg: both stances, every stroke, marks spent, blows and shots caught, the blink, overheating, and his hour from outside and through his own eyes. */
    private static boolean zero(MinecraftClient client, int shot, int phase) {
        if (shot >= 24) return false;
        var o = client.options;
        var server = client.getServer();
        int stroke = shot >= 5 && shot < 11 ? (shot - 5) % 3 : shot == 11 ? 2 : -1;
        Stance stance = shot == 1 || shot == 3 || shot >= 8 && shot < 11 ? Stance.SWARM : Stance.SINGLE;
        dev.hyperarmor.combat.Cut cut = stroke >= 0 ? stance.series[stroke] : null;
        int begin = cut == null ? 0 : SETTLE - 3 - cut.hit;
        boolean later = shot == 18 || shot == 20, hour = shot == 17 || shot == 19;
        if (phase == 0) {
            boolean eyes = shot == 2 || shot == 3 || shot == 7 || shot == 13 || shot == 19 || shot == 20 || shot == 22;
            o.setPerspective(eyes ? Perspective.FIRST_PERSON : shot < 5 || shot == 16 ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK);
            o.getFov().setValue(eyes ? 70 : shot == 15 || shot >= 17 ? 75 : shot > 4 && shot < 15 ? 55 : 44);
            o.sneakKey.setPressed(false);
            holdGuard = false;
            Swordplay.lower();
            if (!later) server.execute(() -> {
                ServerPlayerEntity p = player(client);
                ServerWorld w = p.getServerWorld();
                if (shot == 0) p.changeGameMode(GameMode.SURVIVAL);
                DUMMIES.forEach(d -> d.discard());
                DUMMIES.clear();
                p.setHealth(20);
                p.timeUntilRegen = 0;
                p.networkHandler.requestTeleport(C.x + 3, C.y, C.z - 14, 20, 12);
                equip(p, Hyperarmor.KABUTO);
                p.setStackInHand(Hand.MAIN_HAND, new ItemStack(sword()));
                float[][] places = shot < 5 || shot == 16 ? new float[0][] : shot == 14 ? new float[][] {{0, 8}} : shot == 15 || shot == 22 || shot == 23 ? new float[][] {{0, 2.6f}, {.3f, 4.2f}} : shot >= 17 && shot < 21 ? new float[][] {{0, 2.6f}, {2.4f, 2.4f}, {-2, 5}, {1, 8}, {-3, -2}} : cut != null && cut.wide() ? new float[][] {{0, 2.4f}, {1.9f, 1.4f}, {-1.9f, 1.4f}} : new float[][] {{0, 2.2f}};
                for (float[] at : places) {
                    HuskEntity d = new HuskEntity(EntityType.HUSK, w);
                    Vec3d v = spot(at[0], at[1]);
                    d.refreshPositionAndAngles(v.x, v.y, v.z, 200, 0);
                    d.setAiDisabled(shot != 17 && shot != 19);
                    d.setPersistent();
                    d.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(200);
                    d.setHealth(200);
                    w.spawnEntity(d);
                    DUMMIES.add(d);
                }
            });
        }
        o.hudHidden = shot < 2 || shot == 4 || shot >= 15 && shot != 19 && shot != 16;
        if (phase == 3 && Swordplay.fighting() && !later) Swordplay.take(stance);
        if (phase == 4 && !later) server.execute(() -> {
            ServerPlayerEntity p = player(client);
            var f = dev.hyperarmor.combat.Kenjutsu.fighter(p);
            f.hot = 0;
            f.ki = shot == 16 ? 12 : 100;
            f.charge = hour ? 100 : 0;
            if (shot == 11 || shot == 21) dev.hyperarmor.combat.Kenjutsu.mark(p, DUMMIES.getFirst(), 5);
            if (hour) for (int i = 0; i < 4; i++) dev.hyperarmor.combat.Kenjutsu.mark(p, DUMMIES.get(i), 1 + i);
        });
        if (phase == 6 && hour) Swordplay.me().charge = 100;
        if (phase == 6 && shot == 16) Swordplay.me().ki = 12;
        if (phase == 7 && !later) server.execute(() -> before = health());
        if (shot == 4 && phase == 8 || shot >= 12 && shot < 15 && phase == 12) holdGuard = Swordplay.raise();
        if (stroke >= 0 && phase == begin) {
            Swordplay.me().skip(stroke);
            server.submit(() -> dev.hyperarmor.combat.Kenjutsu.fighter(player(client)).skip(stroke)).join();
            Swordplay.cut();
            log(shot + " " + stance + " stroke " + Swordplay.me().cut);
        }
        if ((shot == 12 || shot == 13) && phase == 36) server.execute(() -> {
            ServerPlayerEntity p = player(client);
            p.timeUntilRegen = 0;
            float h = p.getHealth();
            struck(p, 8);
            log("blocked: cost " + (h - p.getHealth()) + " health, " + dev.hyperarmor.combat.Kenjutsu.zero(p, DUMMIES.getFirst()));
        });
        if (shot == 14 && phase == 20) server.execute(() -> arrow(player(client), 7));
        if (shot == 14 && phase == SETTLE - 2) server.execute(() -> log("arrow cost " + (20 - player(client).getHealth()) + " health, " + dev.hyperarmor.combat.Kenjutsu.zero(player(client), DUMMIES.getFirst())));
        if (shot == 15 || shot == 16 || shot == 22 || shot == 23) {
            int at = shot == 16 ? 12 : shot == 23 ? SETTLE - 4 : SETTLE - 8;
            if (phase == at) {
                from = client.player.getPos();
                Swordplay.step(client.player);
            }
            if (phase == at + 3) shoot(client, "fightcyborg_" + shot + "_early");
            if (phase == at + 7) {
                log("blinked " + client.player.getPos().distanceTo(from) + " m, overheated " + Swordplay.me().hot);
            }
            if (shot == 16 && phase == 30) {
                int was = Swordplay.me().stepTime;
                Swordplay.step(client.player);
                log("blink while overheated: " + (Swordplay.me().stepTime < was) + ", speed " + client.player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED));
            }
        }
        if (hour) {
            if (phase == 7) o.sneakKey.setPressed(true);
            if (phase == 10) {
                Swordplay.cut();
                log("finisher: " + Swordplay.me().cut);
            }
            if (phase == 16) o.sneakKey.setPressed(false);
            if (phase == 24 || phase == 30 || phase == 36) shoot(client, "fightcyborg_" + shot + "_" + phase);
            if (phase == 40) server.execute(() -> {
                ServerPlayerEntity p = player(client);
                float h = p.getHealth();
                p.timeUntilRegen = 0;
                struck(p, 8);
                log("before the sword is home: " + (before - health()) + " health taken, a blow by one who is held costs " + (h - p.getHealth()) + ", they move at " + DUMMIES.getFirst().getAttributeValue(EntityAttributes.MOVEMENT_SPEED));
            });
        }
        if (later && (phase == 11 || phase == 13 || phase == 16)) shoot(client, "fightcyborg_" + shot + "_" + phase);
        if (phase == SETTLE - 1 && shot >= 5 && shot != 16) server.execute(() -> log("shot " + shot + " took " + (before - health()) + " health from " + DUMMIES.size() + " dummies, " + dev.hyperarmor.combat.Kenjutsu.zero(player(client), DUMMIES.getFirst())));
        return true;
    }

    private static void shoot(MinecraftClient client, String name) { ScreenshotRecorder.saveScreenshot(client.runDirectory, "hyperarmor_" + name + ".png", client.getFramebuffer(), text -> {}); }

    /** The quartz knight: both stances, every stroke, splinters broken, shots returned, the likeness, and the ringing sword. */
    private static boolean prism(MinecraftClient client, int shot, int phase) {
        if (shot >= 21) return false;
        var o = client.options;
        var server = client.getServer();
        int stroke = shot >= 5 && shot < 11 ? (shot - 5) % 3 : shot == 11 || shot == 12 ? 2 : -1;
        Stance stance = shot == 1 || shot == 3 || shot >= 8 && shot < 11 || shot == 12 ? Stance.LATTICE : Stance.FACET;
        dev.hyperarmor.combat.Cut cut = stroke >= 0 ? stance.series[stroke] : null;
        int begin = cut == null ? 0 : SETTLE - 4 - cut.hit;
        boolean later = shot == 16 || shot == 17;       // the likeness of shot 15 is still standing
        if (phase == 0) {
            boolean eyes = shot == 2 || shot == 3 || shot == 13 || shot == 20;
            o.setPerspective(eyes ? Perspective.FIRST_PERSON : shot < 5 || shot == 18 ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK);
            o.getFov().setValue(eyes ? 70 : shot >= 15 ? 60 : 44);
            o.sneakKey.setPressed(false);
            if (!later) {
                holdGuard = false;
                Swordplay.lower();
                server.execute(() -> {
                    ServerPlayerEntity p = player(client);
                    ServerWorld w = p.getServerWorld();
                    if (shot == 0) p.changeGameMode(GameMode.SURVIVAL);
                    DUMMIES.forEach(d -> d.discard());
                    DUMMIES.clear();
                    p.setHealth(20);
                    p.timeUntilRegen = 0;
                    p.networkHandler.requestTeleport(C.x + 3, C.y, C.z - 14, 20, 12);
                    equip(p, Hyperarmor.KABUTO);
                    p.setStackInHand(Hand.MAIN_HAND, new ItemStack(sword()));
                    float[][] places = shot < 5 ? new float[0][] : shot == 14 ? new float[][] {{0, 8}} : shot == 15 ? new float[][] {{0, 6}, {3, 6}, {-3, 6}} : shot >= 18 ? new float[][] {{0, 2.6f}, {2.4f, 2}, {-2, 5}, {1, 9}} : shot == 12 || cut != null && cut.wide() ? new float[][] {{0, 2.4f}, {1.9f, 1.4f}, {-1.9f, 1.4f}, {0, 5}} : new float[][] {{0, 2.1f}};
                    for (float[] at : places) {
                        HuskEntity d = new HuskEntity(EntityType.HUSK, w);
                        Vec3d v = spot(at[0], at[1]);
                        d.refreshPositionAndAngles(v.x, v.y, v.z, 200, 0);
                        d.setAiDisabled(shot != 15);
                        d.setPersistent();
                        d.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(200);
                        d.setHealth(200);
                        w.spawnEntity(d);
                        DUMMIES.add(d);
                    }
                });
            }
        }
        o.hudHidden = shot < 2 || shot == 4 || shot >= 15 && shot != 20;
        if (phase == 3 && Swordplay.fighting() && !later) Swordplay.take(stance);
        if (phase == 4 && !later) server.execute(() -> {
            ServerPlayerEntity p = player(client);
            var f = dev.hyperarmor.combat.Kenjutsu.fighter(p);
            f.ki = 100;
            f.charge = 0;
            if (shot == 11) dev.hyperarmor.combat.Kenjutsu.plant(p, DUMMIES.getFirst(), 4);
            if (shot == 12) dev.hyperarmor.combat.Kenjutsu.plant(p, DUMMIES.getFirst(), 3);
            if (shot >= 18) for (int i = 0; i < 4; i++) dev.hyperarmor.combat.Kenjutsu.plant(p, DUMMIES.get(i), i == 3 ? 6 : 2 + i);
            f.charge = shot >= 18 ? 100 : 0;
        });
        if (phase == 6 && shot >= 18) Swordplay.me().charge = 100;
        if (phase == 12) server.execute(() -> before = health());
        if (shot == 4 && phase == 15 || (shot == 13 || shot == 14) && phase == 20) holdGuard = Swordplay.raise();
        if (stroke >= 0 && phase == begin) {
            Swordplay.me().skip(stroke);
            server.submit(() -> dev.hyperarmor.combat.Kenjutsu.fighter(player(client)).skip(stroke)).join();
            Swordplay.cut();
            log(shot + " " + stance + " stroke " + Swordplay.me().cut);
        }
        if (shot == 13 && phase == 32) server.execute(() -> {
            ServerPlayerEntity p = player(client);
            p.timeUntilRegen = 0;
            float h = p.getHealth();
            struck(p, 8);
            log("blocked: cost " + (h - p.getHealth()) + " health, charge " + dev.hyperarmor.combat.Kenjutsu.fighter(p).charge + ", attacker " + dev.hyperarmor.combat.Kenjutsu.prism(p, DUMMIES.getFirst()));
        });
        if (shot == 14 && phase == 30) server.execute(() -> arrow(player(client), 5));
        if (shot == 15) {
            if (phase == 5) server.execute(() -> DUMMIES.forEach(d -> d.setTarget(player(client))));
            if (phase == 14) {
                from = client.player.getPos();
                Swordplay.step(client.player);
            }
            if (phase == 26) log("slid " + client.player.getPos().distanceTo(from) + " m");
        }
        if (shot >= 15 && shot <= 17 && phase % 9 == 8) server.execute(() -> {
            StringBuilder b = new StringBuilder("tick " + ((shot - 15) * SETTLE + phase) + ", from the likeness / from him:");
            for (HuskEntity d : DUMMIES) b.append(String.format(java.util.Locale.ROOT, " %.1f/%.1f", d.getPos().distanceTo(from == null ? d.getPos() : from), d.distanceTo(player(client))));
            log(b + ", " + dev.hyperarmor.combat.Kenjutsu.prism(player(client), DUMMIES.getFirst()) + ", health " + player(client).getHealth());
        });
        if (shot >= 18) {
            int at = shot == 18 ? SETTLE - 14 : SETTLE - 20;
            if (phase == at - 3) o.sneakKey.setPressed(true);
            if (phase == at) {
                Swordplay.cut();
                log("finisher: " + Swordplay.me().cut);
            }
            if (phase == at + 6) o.sneakKey.setPressed(false);
        }
        if (phase == SETTLE - 1 && shot >= 5 && shot < 21 && shot != 13) server.execute(() -> log("shot " + shot + " took " + (before - health()) + " health from " + DUMMIES.size() + " dummies, " + dev.hyperarmor.combat.Kenjutsu.prism(player(client), DUMMIES.getFirst())));
        return true;
    }

    /** The emerald knight: both stances, every stroke, all the ways of being struck, the rush against a wall, and the bastion with enemies and arrows outside it. */
    private static boolean warden(MinecraftClient client, int shot, int phase) {
        if (shot >= 24) return false;
        var o = client.options;
        var server = client.getServer();
        int stroke = shot >= 5 && shot < 11 ? (shot - 5) % 3 : shot == 18 ? 2 : -1;
        Stance stance = shot == 1 || shot == 3 || shot >= 8 && shot < 11 ? Stance.VANGUARD : Stance.RAMPART;
        dev.hyperarmor.combat.Cut cut = stroke >= 0 ? stance.series[stroke] : null;
        int begin = cut == null ? 0 : SETTLE - 4 - cut.hit;
        boolean later = shot == 21 || shot == 22;       // the wall of shot 20 is still standing
        if (phase == 0) {
            boolean eyes = shot == 2 || shot == 3 || shot == 11 || shot == 12 || shot == 22;
            o.setPerspective(eyes ? Perspective.FIRST_PERSON : shot < 5 ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK);
            o.getFov().setValue(eyes ? 70 : shot >= 19 ? 62 : 46);
            o.sneakKey.setPressed(false);
            if (!later) {
                holdGuard = false;
                Swordplay.lower();
                server.execute(() -> {
                    ServerPlayerEntity p = player(client);
                    ServerWorld w = p.getServerWorld();
                    if (shot == 0) p.changeGameMode(GameMode.SURVIVAL);
                    DUMMIES.forEach(d -> d.discard());
                    DUMMIES.clear();
                    p.setHealth(20);
                    p.timeUntilRegen = 0;
                    p.networkHandler.requestTeleport(C.x + 3, C.y, C.z - 14, 20, shot < 5 || shot == 19 || shot == 20 ? 16 : 8);
                    equip(p, Hyperarmor.KABUTO);
                    p.setStackInHand(Hand.MAIN_HAND, new ItemStack(sword()));
                    p.setStackInHand(Hand.OFF_HAND, new ItemStack(shot == 23 ? Items.AIR : Hyperarmor.EMERALD_SHIELD));
                    if (shot == 17) for (int k = -2; k <= 2; k++) for (int y = 0; y < 3; y++) w.setBlockState(BlockPos.ofFloored(spot(k, 6.6f).add(0, y, 0)), Blocks.STONE_BRICKS.getDefaultState());
                    if (shot == 18) for (BlockPos b : BlockPos.iterate(-10, -60, -13, 10, -58, 4)) w.setBlockState(b, Blocks.AIR.getDefaultState());
                    float[][] places = shot < 5 ? new float[0][] : shot == 13 ? new float[][] {{0, -2}} : shot == 14 ? new float[][] {{0, 8}} : shot == 17 ? new float[][] {{0, 2.6f}} : shot == 19 ? new float[][] {{0, 2.1f}, {1.7f, 1.6f}, {-1.7f, 1.6f}, {0, -2.4f}}
                        : shot == 20 ? new float[][] {{0, 5}, {2, 5}, {-2, 5}} : cut != null && cut.wide() ? new float[][] {{0, 2.4f}, {1.9f, 1.4f}, {-1.9f, 1.4f}} : new float[][] {{0, 2.1f}};
                    for (float[] at : places) {
                        HuskEntity d = new HuskEntity(EntityType.HUSK, w);
                        Vec3d v = spot(at[0], at[1]);
                        d.refreshPositionAndAngles(v.x, v.y, v.z, 200, 0);
                        d.setAiDisabled(shot != 17 && shot != 20);
                        d.setPersistent();
                        d.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(200);
                        d.setHealth(200);
                        if (shot == 15) d.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
                        w.spawnEntity(d);
                        DUMMIES.add(d);
                    }
                });
            }
        }
        o.hudHidden = shot < 2 || shot == 4 || shot >= 19 && shot != 22;
        if (phase == 3 && Swordplay.fighting() && !later) Swordplay.take(stance);
        if (phase == 4 && !later) server.execute(() -> {
            var f = dev.hyperarmor.combat.Kenjutsu.fighter(player(client));
            f.ki = 100;
            f.charge = shot < 5 ? new float[] {0, 60, 45, 100, 100}[shot] : shot == 18 ? 40 : shot == 19 || shot == 20 ? 100 : 0;
        });
        if (phase == 4 && (shot == 19 || shot == 20)) Swordplay.me().charge = 100;
        if (phase == 4 && (shot == 16 || shot == 17)) server.execute(() -> dev.hyperarmor.combat.Kenjutsu.fighter(player(client)).broken = 0);
        if (phase == 4 && (shot == 16 || shot == 17)) Swordplay.me().broken = 0;
        if (phase == 12) server.execute(() -> before = health());
        if ((shot == 2 || shot == 4) && phase == 15 || shot >= 11 && shot <= 16 && phase == 24) holdGuard = Swordplay.raise();
        if (stroke >= 0 && phase == begin) {
            Swordplay.me().skip(stroke);
            server.submit(() -> dev.hyperarmor.combat.Kenjutsu.fighter(player(client)).skip(stroke)).join();
            Swordplay.cut();
            log(shot + " " + stance + " stroke " + Swordplay.me().cut);
        }
        if (shot >= 11 && shot <= 16 && (phase == (shot == 12 ? 28 : 34) || shot == 16 && phase > 34 && phase < 40)) server.execute(() -> {
            ServerPlayerEntity p = player(client);
            if (shot == 14) {
                arrow(p, 5);
                return;
            }
            p.timeUntilRegen = 0;
            float h = p.getHealth();
            struck(p, shot == 16 ? 10 : 8);
            var f = dev.hyperarmor.combat.Kenjutsu.fighter(p);
            log(new String[] {"blocked", "met at the last moment", "from behind", "", "with an axe", "heavy blow after heavy blow"}[shot - 11] + ": cost " + (h - p.getHealth()) + " health, charge " + f.charge + ", spirit " + f.ki + ", shield knocked aside for " + f.broken + ", guard " + f.guarding);
        });
        if (shot == 14 && phase == SETTLE - 2) server.execute(() -> log("arrow: health " + player(client).getHealth() + ", charge " + dev.hyperarmor.combat.Kenjutsu.fighter(player(client)).charge));
        if (shot == 11 && phase == 36) {
            Swordplay.cut();
            log("struck over the rim: " + Swordplay.me().cut + ", shield still up: " + Swordplay.me().guarding);
        }
        if (shot == 17) {
            if (phase == 10) from = client.player.getPos();
            if (phase == 20) Swordplay.step(client.player);
            if (phase == SETTLE - 1) server.execute(() -> log("rushed " + player(client).getPos().distanceTo(from) + " m, took the husk along to " + DUMMIES.getFirst().getPos().distanceTo(from) + " m, " + dev.hyperarmor.combat.Kenjutsu.warden(player(client))));
        }
        if (shot == 19 || shot == 20) {
            int at = shot == 19 ? SETTLE - 19 : 20;
            if (phase == at - 3) o.sneakKey.setPressed(true);
            if (phase == at) {
                Swordplay.cut();
                log("finisher: " + Swordplay.me().cut);
            }
            if (phase == at + 6) o.sneakKey.setPressed(false);
        }
        if (shot == 20 && phase == 40) server.execute(() -> DUMMIES.forEach(d -> d.setTarget(player(client))));
        if (shot >= 20 && shot <= 22 && phase % 15 == 14) server.execute(() -> {
            StringBuilder b = new StringBuilder("outside the crystals, " + ((shot - 20) * SETTLE + phase - 34) + " ticks in:");
            for (HuskEntity d : DUMMIES) b.append(String.format(java.util.Locale.ROOT, " %.1f m", d.distanceTo(player(client))));
            log(b + ", " + dev.hyperarmor.combat.Kenjutsu.warden(player(client)) + ", health " + player(client).getHealth());
        });
        if (shot == 21 && (phase == 5 || phase == 15)) server.execute(() -> arrow(player(client), 7));
        if (shot == 23 && phase == 20) log("without the shield fights: " + Swordplay.fighting());
        if (phase == SETTLE - 1 && shot >= 5 && shot < 20) server.execute(() -> log("shot " + shot + " took " + (before - health()) + " health from " + DUMMIES.size() + " dummies"));
        return true;
    }

    private static Item sword() { return suit.equals("golem") ? Items.AIR : suit.equals("cyborg") ? Hyperarmor.CYBER_KATANA : suit.equals("magma") ? Hyperarmor.MAGMA_SWORD : suit.equals("quartz") ? Hyperarmor.QUARTZ_SWORD : suit.equals("emerald") ? Hyperarmor.EMERALD_SWORD : suit.equals("black") ? Hyperarmor.DREAD_SWORD : suit.equals("gold") ? Hyperarmor.LONGSWORD : suit.equals("knight") ? Hyperarmor.GREATSWORD : Hyperarmor.KATANA; }

    private static void equip(net.minecraft.entity.LivingEntity e, Item helmet) {
        if (suit.equals("golem")) {
            e.equipStack(EquipmentSlot.HEAD, new ItemStack(Hyperarmor.GOLEM_HELM));
            e.equipStack(EquipmentSlot.CHEST, new ItemStack(Hyperarmor.GOLEM_CUIRASS));
            e.equipStack(EquipmentSlot.LEGS, new ItemStack(Hyperarmor.GOLEM_TASSETS));
            e.equipStack(EquipmentSlot.FEET, new ItemStack(Hyperarmor.GOLEM_GREAVES));
            return;
        }
        if (suit.equals("cyborg")) {
            e.equipStack(EquipmentSlot.HEAD, new ItemStack(Hyperarmor.CYBER_HELM));
            e.equipStack(EquipmentSlot.CHEST, new ItemStack(Hyperarmor.CYBER_CUIRASS));
            e.equipStack(EquipmentSlot.LEGS, new ItemStack(Hyperarmor.CYBER_TASSETS));
            e.equipStack(EquipmentSlot.FEET, new ItemStack(Hyperarmor.CYBER_GREAVES));
            return;
        }
        if (suit.equals("magma")) {
            e.equipStack(EquipmentSlot.HEAD, new ItemStack(Hyperarmor.MAGMA_HELM));
            e.equipStack(EquipmentSlot.CHEST, new ItemStack(Hyperarmor.MAGMA_CUIRASS));
            e.equipStack(EquipmentSlot.LEGS, new ItemStack(Hyperarmor.MAGMA_TASSETS));
            e.equipStack(EquipmentSlot.FEET, new ItemStack(Hyperarmor.MAGMA_GREAVES));
            return;
        }
        if (suit.equals("quartz")) {
            e.equipStack(EquipmentSlot.HEAD, new ItemStack(Hyperarmor.QUARTZ_HELM));
            e.equipStack(EquipmentSlot.CHEST, new ItemStack(Hyperarmor.QUARTZ_CUIRASS));
            e.equipStack(EquipmentSlot.LEGS, new ItemStack(Hyperarmor.QUARTZ_TASSETS));
            e.equipStack(EquipmentSlot.FEET, new ItemStack(Hyperarmor.QUARTZ_GREAVES));
            return;
        }
        if (suit.equals("emerald")) {
            e.equipStack(EquipmentSlot.HEAD, new ItemStack(Hyperarmor.EMERALD_HELM));
            e.equipStack(EquipmentSlot.CHEST, new ItemStack(Hyperarmor.EMERALD_CUIRASS));
            e.equipStack(EquipmentSlot.LEGS, new ItemStack(Hyperarmor.EMERALD_TASSETS));
            e.equipStack(EquipmentSlot.FEET, new ItemStack(Hyperarmor.EMERALD_GREAVES));
            return;
        }
        if (suit.equals("black")) {
            e.equipStack(EquipmentSlot.HEAD, new ItemStack(Hyperarmor.DREAD_HELM));
            e.equipStack(EquipmentSlot.CHEST, new ItemStack(Hyperarmor.DREAD_CUIRASS));
            e.equipStack(EquipmentSlot.LEGS, new ItemStack(Hyperarmor.DREAD_TASSETS));
            e.equipStack(EquipmentSlot.FEET, new ItemStack(Hyperarmor.DREAD_GREAVES));
            return;
        }
        if (suit.equals("gold")) {
            e.equipStack(EquipmentSlot.HEAD, new ItemStack(Hyperarmor.WINGED_HELM));
            e.equipStack(EquipmentSlot.CHEST, new ItemStack(Hyperarmor.GILDED_CUIRASS));
            e.equipStack(EquipmentSlot.LEGS, new ItemStack(Hyperarmor.GILDED_TASSETS));
            e.equipStack(EquipmentSlot.FEET, new ItemStack(Hyperarmor.GILDED_GREAVES));
            return;
        }
        if (suit.equals("knight")) {
            e.equipStack(EquipmentSlot.HEAD, new ItemStack(Hyperarmor.CROWN_HELM));
            e.equipStack(EquipmentSlot.CHEST, new ItemStack(Hyperarmor.CRYSTAL_CUIRASS));
            e.equipStack(EquipmentSlot.LEGS, new ItemStack(Hyperarmor.CRYSTAL_TASSETS));
            e.equipStack(EquipmentSlot.FEET, new ItemStack(Hyperarmor.CRYSTAL_GREAVES));
            return;
        }
        e.equipStack(EquipmentSlot.HEAD, new ItemStack(helmet));
        e.equipStack(EquipmentSlot.CHEST, new ItemStack(Hyperarmor.DO));
        e.equipStack(EquipmentSlot.LEGS, new ItemStack(Hyperarmor.HAIDATE));
        e.equipStack(EquipmentSlot.FEET, new ItemStack(Hyperarmor.SUNEATE));
    }

    private static void setup(MinecraftClient client, String tag) {
        ServerWorld w = client.getServer().getOverworld();
        w.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false, client.getServer());
        w.getGameRules().get(GameRules.DO_WEATHER_CYCLE).set(false, client.getServer());
        w.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, client.getServer());
        boolean night = tag.contains("night");
        w.setTimeOfDay(Integer.getInteger("hyperarmor.time", 2500));
        for (BlockPos b : BlockPos.iterate(-12, -61, -20, 12, -61, 12)) w.setBlockState(b, Blocks.SMOOTH_STONE.getDefaultState());
        if (night) lamps(client, w);
        if (!tag.startsWith("move") && !tag.startsWith("fight")) {
            ArmorStandEntity stand = new ArmorStandEntity(EntityType.ARMOR_STAND, w);
            stand.refreshPositionAndAngles(C.x, C.y, C.z, 0, 0);
            equip(stand, tag.contains("horn") ? Hyperarmor.HORNED_KABUTO : Hyperarmor.KABUTO);
            if (tag.contains("sword")) {
                stand.setShowArms(true);
                stand.equipStack(EquipmentSlot.MAINHAND, new ItemStack(sword()));
            }
            w.spawnEntity(stand);
            // "three": beside it the crystal suit (with "king", without its helm) and the samurai
            for (int side = -1; tag.contains("three") && side < 2; side += 2) {
                ArmorStandEntity other = new ArmorStandEntity(EntityType.ARMOR_STAND, w);
                other.refreshPositionAndAngles(C.x + side * 1.7, C.y, C.z, 0, 0);
                String main = suit;
                suit = side > 0 ? "samurai" : "knight";
                equip(other, Hyperarmor.KABUTO);
                if (side < 0 && main.equals("knight")) other.equipStack(EquipmentSlot.HEAD, ItemStack.EMPTY);
                suit = main;
                w.spawnEntity(other);
            }
        }
    }

    private static void lamps(MinecraftClient client, ServerWorld w) {
        w.setTimeOfDay(18000);
        for (BlockPos b : BlockPos.iterate(-12, -61, -20, 12, -61, 12)) w.setBlockState(b, Blocks.POLISHED_BLACKSTONE.getDefaultState());
        for (BlockPos b : BlockPos.iterate(-5, -60, -5, 5, -56, -5)) w.setBlockState(b, Blocks.BLACK_CONCRETE.getDefaultState());
        for (BlockPos b : new BlockPos[] {new BlockPos(3, -58, 2), new BlockPos(-3, -59, 1), new BlockPos(2, -57, -3)}) w.setBlockState(b, Blocks.SEA_LANTERN.getDefaultState());
        for (BlockPos b : BlockPos.iterate(-4, -60, -3, -4, -58, -2)) w.setBlockState(b, Blocks.REDSTONE_BLOCK.getDefaultState());
    }

    private static ServerPlayerEntity player(MinecraftClient client) { return client.getServer().getPlayerManager().getPlayerList().getFirst(); }

    private static void createWorld(MinecraftClient client, String tag) {
        LevelInfo info = new LevelInfo("hyperarmor_" + tag, GameMode.CREATIVE, false, tag.startsWith("fight") || tag.startsWith("replay") ? Difficulty.NORMAL : Difficulty.PEACEFUL, true,
            new GameRules(DataConfiguration.SAFE_MODE.enabledFeatures()), DataConfiguration.SAFE_MODE);
        client.createIntegratedServerLoader().createAndStart("hyperarmor_" + tag + "_" + System.currentTimeMillis(), info,
            new GeneratorOptions(264L, false, false), WorldPresets::createTestOptions, client.currentScreen);
    }
}
