package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.giantturtle.GiantTurtle;
import io.github.sirschrolli.kingdomsatwar.inn.TravelerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Die Riesenschildkröte im Bild ({@code giant_turtle}, 3.4.5): eine Lagune mit klarem, warmem Wasser über einem Korallenriff, ringsum ein
 * Sandstrand und Dschungelbüsche. Die Schildkröte über dem Riff, ihr Gesicht unter Wasser, wie sie am Strand liegt und sich in den
 * Panzer zieht, aus eigener Sicht mit Seegras in der Hand beim Zähmen, gesattelt mit zwei Reitern, aus eigener Sicht auf ihrem Rücken
 * beim Abtauchen (den Dreizack in der Hand), eine Mutter mit ihrem Jungen und der Flossenschlag.
 */
final class GiantTurtleShowcase {
    /** Die Mitte der Lagune, auf Höhe des Wasserspiegels (das oberste Wasser liegt einen Block darunter). */
    private static final BlockPos LAGOON = new BlockPos(25800, 100, -6400);
    private static final int WIDE = 58;
    private static final int DEEP = 50;
    private static final double RX = 30.0;
    private static final double RZ = 26.0;

    private GiantTurtleShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        volatile UUID swimmer;
        volatile UUID crawler;
        volatile UUID mount;
        final List<UUID> riders = new ArrayList<>();
        volatile Vec3 c = Vec3.atBottomCenterOf(LAGOON);
    }

    static void giantTurtle(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "gamerule max_block_modifications 2000000", "time set 6000", "weather clear", "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + LAGOON.getX() + " " + (LAGOON.getY() + 8) + " " + (LAGOON.getZ() + 30) + " 180 15"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Riesenschildkröte: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (LAGOON.getX() - WIDE) >> 4; cx <= (LAGOON.getX() + WIDE) >> 4; cx++) {
                for (int cz = (LAGOON.getZ() - DEEP) >> 4; cz <= (LAGOON.getZ() + DEEP) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 9000));
        steps.add(Step.until(() -> stage.lit, 9000));
        steps.add(Step.waitTicks(40));

        // (einmal kurz im Überlebensmodus: das Biom ist entdeckt, die Anzeige der Heldenerfahrung verschwindet bis zu den Bildern)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            Vec3 c = stage.c;
            look(player, c.x, c.y + 2.0, c.z + 30.0, c.x, c.y, c.z);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SPECTATOR)));
        steps.add(Step.waitTicks(100));

        // ---- in der Lagune: eine taucht zum Atmen auf (vom Strand aus), eine andere gleitet über das Riff
        steps.add(sync(level -> {
            turtle(level, stage.c.add(-1.0, -1.7, 10.0), 150.0f, 0.0f);
            GiantTurtle swimmer = turtle(level, stage.c.add(-4.0, -3.6, -2.0), 60.0f, -8.0f);
            stage.swimmer = swimmer.getUUID();
        }));
        steps.add(Step.server(level -> tp(level, stage, stage.c.add(2.2, 2.2, 16.2), stage.c.add(-1.0, -1.2, 10.0))));
        settle(steps, "turtle_lagune", 40);

        // ---- unter Wasser: über dem Korallenriff
        steps.add(Step.server(level -> tp(level, stage, stage.c.add(0.8, -4.3, 3.0), stage.c.add(-4.2, -3.1, -2.0))));
        settle(steps, "turtle_riff", 30);

        // ---- ihr Gesicht
        steps.add(Step.server(level -> {
            Vec3 face = ahead(60.0f);
            Vec3 head = stage.c.add(-4.0, -3.0, -2.0).add(face.scale(1.9));
            Vec3 side = new Vec3(face.z, 0.0, -face.x);
            tp(level, stage, head.add(face.scale(2.4)).add(side.scale(0.9)).add(0.0, 0.4, 0.0), head.add(0.0, 0.1, 0.0));
        }));
        settle(steps, "turtle_gesicht", 20);

        // ---- Mutter und Junges
        steps.add(sync(level -> {
            turtle(level, stage.c.add(6.0, -3.6, -6.0), -40.0f, -4.0f);
            GiantTurtle baby = turtle(level, stage.c.add(9.2, -3.0, -6.6), -30.0f, -4.0f);
            baby.setAge(-24000);
        }));
        steps.add(Step.server(level -> tp(level, stage, stage.c.add(11.2, -2.6, 1.2), stage.c.add(7.0, -3.2, -5.0))));
        settle(steps, "turtle_jung", 30);

        // ---- am Strand: sie liegt im Sand …
        steps.add(sync(level -> {
            Vec3 beach = beachSpot(stage);
            GiantTurtle crawler = turtle(level, beach, 115.0f, 0.0f);
            stage.crawler = crawler.getUUID();
        }));
        steps.add(Step.server(level -> tp(level, stage, surface(beachSpot(stage).add(-3.0, 0.0, 1.2)).add(0.0, 1.0, 0.0),
                beachSpot(stage).add(-0.5, 0.5, 0.0))));
        settle(steps, "turtle_strand", 30);

        // ---- … und zieht sich in den Panzer zurück
        steps.add(sync(level -> withTurtle(level, stage.crawler, GiantTurtle::hide)));
        steps.add(Step.server(level -> tp(level, stage, surface(beachSpot(stage).add(-2.6, 0.0, 1.0)).add(0.0, 0.9, 0.0),
                beachSpot(stage).add(-0.3, 0.5, 0.0))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("turtle_panzer"));
        steps.add(Step.waitTicks(110));

        // ---- aus eigener Sicht: mit Seegras zähmen (Herzen)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.SEAGRASS, 23));
            player.getInventory().setItem(1, new ItemStack(Items.SADDLE));
            player.getInventory().setItem(2, new ItemStack(Items.TRIDENT));
            player.getInventory().setItem(3, new ItemStack(Items.COOKED_COD, 9));
            player.getInventory().setSelectedSlot(0);
            Vec3 beach = beachSpot(stage);
            look(player, beach.x - 2.2, beach.y, beach.z + 2.8, beach.x, beach.y + 0.6, beach.z - 0.8);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(120));
        steps.add(clearHud());
        steps.add(sync(level -> withTurtle(level, stage.crawler, turtle -> level.broadcastEntityEvent(turtle, (byte) 7))));
        steps.add(Step.waitTicks(5));
        steps.add(sync(level -> withTurtle(level, stage.crawler, turtle -> level.broadcastEntityEvent(turtle, (byte) 7))));
        steps.add(Step.waitTicks(6));
        steps.add(clearHud());
        steps.add(Step.screenshot("turtle_zaehmen"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SPECTATOR)));
        steps.add(Step.waitTicks(20));

        // ---- gesattelt, zwei Reiter, an der Oberfläche
        steps.add(sync(level -> {
            Vec3 m = mountSpot(stage);
            GiantTurtle mount = turtle(level, m, 90.0f, 0.0f);
            mount.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
            stage.mount = mount.getUUID();
            ServerPlayer player = self(level, stage);
            mount.tame(player);
            String[] names = {"Marisol", "Joaquín"};
            TravelerEntity.Kind[] kinds = {TravelerEntity.Kind.MERCHANT, TravelerEntity.Kind.PILGRIM};
            for (int i = 0; i < 2; i++) {
                TravelerEntity rider = Inns.TRAVELER.get().create(level, EntitySpawnReason.COMMAND);
                rider.setup(kinds[i], i == 0 ? 2 : 0, names[i], null, null, Long.MAX_VALUE);
                rider.snapTo(m.x, m.y + 2.0, m.z, 90.0f, 0.0f);
                rider.setNoAi(true);
                rider.setPersistenceRequired();
                rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(i == 0 ? Items.TRIDENT : Items.FISHING_ROD));
                level.addFreshEntity(rider);
                rider.startRiding(mount, true, false);
                stage.riders.add(rider.getUUID());
            }
        }));
        steps.add(Step.server(level -> tp(level, stage, mountSpot(stage).add(-1.4, 1.9, 4.8), mountSpot(stage).add(-0.3, 1.3, 0.0))));
        settle(steps, "turtle_sattel", 30);

        // ---- aus eigener Sicht auf ihrem Rücken: abtauchen über dem Riff, den Dreizack in der Hand (erst die Schildkröte hinab, die
        // Kamera dazu, dann aufsitzen – sonst hält der Client sie noch an der alten Stelle)
        steps.add(sync(level -> {
            for (UUID id : stage.riders) {
                if (level.getEntity(id) instanceof TravelerEntity rider) {
                    rider.discard();
                }
            }
            stage.riders.clear();
            withTurtle(level, stage.mount, mount -> {
                Vec3 dive = stage.c.add(-2.0, -5.2, 6.5);
                mount.teleportTo(dive.x, dive.y, dive.z);
                turn(mount, 140.0f, 0.0f);
            });
        }));
        steps.add(Step.server(level -> tp(level, stage, stage.c.add(-1.0, -3.0, 8.0), stage.c.add(-2.0, -5.0, 6.5))));
        steps.add(Step.waitTicks(30));
        steps.add(sync(level -> withTurtle(level, stage.mount, mount -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().setSelectedSlot(2);
            player.startRiding(mount, true, true);
        })));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            minecraft.player.getInventory().setSelectedSlot(2);
            minecraft.player.setYRot(140.0f);
            minecraft.player.yRotO = 140.0f;
            minecraft.player.setXRot(36.0f);
            minecraft.player.xRotO = 36.0f;
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(80));
        steps.add(clearHud());
        steps.add(Step.screenshot("turtle_tauchen"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.stopRiding();
            player.setGameMode(GameType.SPECTATOR);
        }));
        steps.add(Step.waitTicks(20));

        // ---- der Flossenschlag: ein Schwall, und sie schießt voran
        steps.add(sync(level -> withTurtle(level, stage.swimmer, swimmer -> {
            turn(swimmer, 60.0f, -8.0f);
            swimmer.teleportTo(stage.c.x - 1.0, stage.c.y - 3.6, stage.c.z - 4.0);
        })));
        steps.add(Step.server(level -> tp(level, stage, stage.c.add(1.4, -3.2, -0.2), stage.c.add(-2.6, -3.4, -3.1))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        steps.add(sync(level -> withTurtle(level, stage.swimmer, swimmer -> {
            swimmer.setDashing(true);
            swimmer.setDeltaMovement(ahead(60.0f).scale(0.9));
            ShowcaseRunner.freezeAt(level.getGameTime() + 3);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("turtle_flossenschlag"));
        steps.add(Step.thaw());
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Die Schildkröten
    // =====================================================================================

    private static Vec3 beachSpot(Stage stage) {
        return surface(stage.c.add(5.0, 0.0, 29.5));
    }

    private static Vec3 mountSpot(Stage stage) {
        return stage.c.add(-3.0, -0.75, 13.0);
    }

    /** Wohin sie schaut (nach ihrem Blickwinkel). */
    private static Vec3 ahead(float yaw) {
        double rad = Math.toRadians(yaw);
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
    }

    private static GiantTurtle turtle(ServerLevel level, Vec3 at, float yaw, float pitch) {
        GiantTurtle turtle = Legends.GIANT_TURTLE.get().create(level, EntitySpawnReason.COMMAND);
        turtle.snapTo(at.x, at.y, at.z, yaw, pitch);
        turn(turtle, yaw, pitch);
        turtle.setNoAi(true);
        turtle.setPersistenceRequired();
        level.addFreshEntity(turtle);
        return turtle;
    }

    private static void turn(Mob mob, float yaw, float pitch) {
        mob.setYRot(yaw);
        mob.yRotO = yaw;
        mob.setXRot(pitch);
        mob.xRotO = pitch;
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.yHeadRotO = yaw;
        mob.yBodyRotO = yaw;
    }

    private static void withTurtle(ServerLevel level, UUID id, Consumer<GiantTurtle> action) {
        if (id != null && level.getEntity(id) instanceof GiantTurtle turtle && turtle.isAlive()) {
            action.accept(turtle);
            return;
        }
        KingdomsAtWar.LOGGER.warn("[Showcase] Riesenschildkröte: keine Schildkröte");
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    // =====================================================================================
    // Bauen: eine Lagune mit Riff, Strand und Dschungelbüschen
    // =====================================================================================

    /** Die Höhe des Bodens (oberster fester Block) an dieser Stelle. */
    private static int floor(int dx, int dz) {
        double r = Math.sqrt((dx / RX) * (dx / RX) + (dz / RZ) * (dz / RZ));
        double wave = 0.8 * Math.sin(dx * 0.31 + 0.5) * Math.cos(dz * 0.27 + 0.2) + 0.5 * Math.sin((dx + dz) * 0.17);
        int sea = LAGOON.getY() - 1;
        if (r < 1.0) {
            double depth = 2.0 + 10.0 * Math.pow(1.0 - r, 1.1) + wave;
            return Math.min(sea - 1, (int) Math.round(sea - depth));
        }
        if (r < 1.25) {
            return sea + (int) Math.round((r - 1.0) / 0.25 * 2.0);
        }
        double dune = 2.0 + (r - 1.25) * 6.0 + wave * 1.2;
        if (r > 1.7) {
            dune += (r - 1.7) * 30.0;
        }
        return sea + (int) Math.round(Math.max(2.0, dune));
    }

    private static void build(ServerLevel level) {
        RandomSource random = RandomSource.create(3450L);
        int sea = LAGOON.getY() - 1;
        BlockState sand = Blocks.SAND.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState[] corals = {Blocks.BRAIN_CORAL_BLOCK.defaultBlockState(), Blocks.TUBE_CORAL_BLOCK.defaultBlockState(),
                Blocks.FIRE_CORAL_BLOCK.defaultBlockState(), Blocks.HORN_CORAL_BLOCK.defaultBlockState(), Blocks.BUBBLE_CORAL_BLOCK.defaultBlockState()};
        Block[] plants = {Blocks.BRAIN_CORAL, Blocks.TUBE_CORAL, Blocks.FIRE_CORAL, Blocks.HORN_CORAL, Blocks.BUBBLE_CORAL,
                Blocks.BRAIN_CORAL_FAN, Blocks.TUBE_CORAL_FAN, Blocks.FIRE_CORAL_FAN, Blocks.HORN_CORAL_FAN, Blocks.BUBBLE_CORAL_FAN};
        List<BlockPos> bushes = new ArrayList<>();
        for (int dx = -WIDE; dx <= WIDE; dx++) {
            for (int dz = -DEEP; dz <= DEEP; dz++) {
                double r = Math.sqrt((dx / RX) * (dx / RX) + (dz / RZ) * (dz / RZ));
                if (r > 1.95) {
                    continue;
                }
                int top = floor(dx, dz);
                BlockPos column = new BlockPos(LAGOON.getX() + dx, 0, LAGOON.getZ() + dz);
                for (int y = sea - 16; y <= top; y++) {
                    BlockState state;
                    if (y >= top - 3) {
                        state = r > 1.25 && y == top ? Blocks.GRASS_BLOCK.defaultBlockState() : r > 1.25 && y >= top - 2
                                ? Blocks.DIRT.defaultBlockState() : sand;
                    } else {
                        state = random.nextInt(5) == 0 ? Blocks.SANDSTONE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    }
                    if (r < 1.0 && y == top && random.nextInt(9) == 0) {
                        state = random.nextBoolean() ? Blocks.GRAVEL.defaultBlockState() : Blocks.CLAY.defaultBlockState();
                    }
                    level.setBlock(column.atY(y), state, Block.UPDATE_CLIENTS);
                }
                for (int y = top + 1; y <= sea; y++) {
                    level.setBlock(column.atY(y), water, Block.UPDATE_CLIENTS);
                }
                for (int y = Math.max(top + 1, sea + 1); y <= sea + 40; y++) {
                    if (!level.getBlockState(column.atY(y)).isAir()) {
                        level.setBlock(column.atY(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                if (r < 1.0) {
                    int depth = sea - top;
                    double reef = Math.sin(dx * 0.23 + 1.3) * Math.cos(dz * 0.29 + 0.4) + 0.4 * Math.sin(dz * 0.11);
                    if (depth >= 3 && depth <= 9 && reef > 0.15 && random.nextInt(3) != 0) {
                        // das Riff: Korallenblöcke, oben Korallen und Fächer
                        int h = 1 + random.nextInt(depth >= 6 ? 3 : 2);
                        BlockState coral = corals[random.nextInt(corals.length)];
                        for (int k = 1; k <= h && top + k < sea - 1; k++) {
                            level.setBlock(column.atY(top + k), coral, Block.UPDATE_CLIENTS);
                        }
                        int cap = Math.min(top + h + 1, sea - 1);
                        if (random.nextInt(3) != 0) {
                            level.setBlock(column.atY(cap), plants[random.nextInt(plants.length)].defaultBlockState(), Block.UPDATE_CLIENTS);
                        } else {
                            level.setBlock(column.atY(cap), Blocks.SEA_PICKLE.defaultBlockState()
                                    .setValue(SeaPickleBlock.PICKLES, 1 + random.nextInt(4)), Block.UPDATE_CLIENTS);
                        }
                    } else if (depth >= 8 && random.nextInt(7) == 0) {
                        // Seetang in der Tiefe
                        int h = 3 + random.nextInt(Math.max(1, depth - 4));
                        for (int k = 1; k <= h && top + k < sea - 1; k++) {
                            BlockState kelp = k == h || top + k + 1 >= sea - 1 ? Blocks.KELP.defaultBlockState().setValue(KelpBlock.AGE, 25)
                                    : Blocks.KELP_PLANT.defaultBlockState();
                            level.setBlock(column.atY(top + k), kelp, Block.UPDATE_CLIENTS);
                        }
                    } else if (random.nextInt(3) == 0) {
                        level.setBlock(column.atY(top + 1), Blocks.SEAGRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                } else if (r > 1.35 && r < 1.75 && random.nextInt(14) == 0) {
                    bushes.add(column.atY(top + 1));
                } else if (r > 1.3 && random.nextInt(4) == 0) {
                    level.setBlock(column.atY(top + 1), Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // Dschungelbüsche und ein paar hohe Bäume auf den Dünen
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        int trees = 0;
        for (BlockPos at : bushes) {
            double bx = (at.getX() - LAGOON.getX()) / RX;
            double bz = (at.getZ() - LAGOON.getZ()) / RZ;
            boolean tall = random.nextInt(4) == 0 && Math.sqrt(bx * bx + bz * bz) > 1.55;
            if (features.getOrThrow(tall ? TreeFeatures.JUNGLE_TREE_NO_VINE : TreeFeatures.JUNGLE_BUSH).value()
                    .place(level, level.getChunkSource().getGenerator(), random, at)) {
                trees++;
            }
        }
        // das Biom: warmes Meer (für das türkise Wasser); erst alle Chunks laden, dann in Streifen füllen
        for (int cx = (LAGOON.getX() - WIDE - 8) >> 4; cx <= (LAGOON.getX() + WIDE + 8) >> 4; cx++) {
            for (int cz = (LAGOON.getZ() - DEEP - 8) >> 4; cz <= (LAGOON.getZ() + DEEP + 8) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        var source = level.getServer().createCommandSourceStack().withLevel(level);
        for (int x = LAGOON.getX() - WIDE - 8; x <= LAGOON.getX() + WIDE + 8; x += 32) {
            level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                    "fillbiome %d %d %d %d %d %d minecraft:warm_ocean", x, LAGOON.getY() - 24, LAGOON.getZ() - DEEP - 8,
                    Math.min(x + 31, LAGOON.getX() + WIDE + 8), LAGOON.getY() + 40, LAGOON.getZ() + DEEP + 8));
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Riesenschildkröte: Biom {}, {} Büsche", level.getBiome(LAGOON.below(3)).getRegisteredName(), trees);
    }

    /** Der Boden an dieser Stelle (auf dem Sand). */
    private static Vec3 surface(Vec3 at) {
        int dx = (int) Math.floor(at.x) - LAGOON.getX();
        int dz = (int) Math.floor(at.z) - LAGOON.getZ();
        return new Vec3(at.x, floor(dx, dz) + 1.0, at.z);
    }

    // =====================================================================================
    // Kamera
    // =====================================================================================

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void tp(ServerLevel level, Stage stage, Vec3 eye, Vec3 target) {
        ServerPlayer player = self(level, stage);
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f",
                player.getScoreboardName(), eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void look(ServerPlayer player, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - (y + 1.62);
        double dz = tz - z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    /** Wie {@code Step.server}, aber der Ablauf wartet, bis der Server es getan hat. */
    private static Step sync(Consumer<ServerLevel> action) {
        java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Riesenschildkröte: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get();
        };
    }
}
