package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.yeti.IceChunk;
import io.github.sirschrolli.kingdomsatwar.entity.creature.yeti.Yeti;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.overworld.OverworldFeatures;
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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Der Yeti im Bild ({@code yeti}, 3.4.3): ein verschneites Hochtal vor der Wand eines Gletschers, mit Eisnadeln und Raureiffelsen. Der
 * Yeti vor dem Gletscher, sein Gesicht, wie er sich auf die Brust trommelt und brüllend die Arme hochreißt, wie er einen Eisbrocken über
 * den Kopf stemmt und schleudert, im Schneesturm, aus eigener Sicht mit einem Eisbrocken in der Hand (und der Kälte im Bild), und was
 * von ihm bleibt.
 */
final class YetiShowcase {
    /** Der Boden des Hochtals (der erste freie Block darüber). */
    private static final BlockPos GLEN = new BlockPos(17200, 120, -13200);
    private static final int WIDE = 50;
    private static final int NORTH = 46;
    private static final int SOUTH = 44;

    private YetiShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        volatile UUID yeti;
        volatile Vec3 at = Vec3.atBottomCenterOf(GLEN);
    }

    static void yeti(Deque<Step> steps) {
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
                "gamerule max_block_modifications 2000000", "time set 5200", "weather clear", "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + GLEN.getX() + " " + (GLEN.getY() + 6) + " " + (GLEN.getZ() + 10) + " 180 10"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Yeti: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (GLEN.getX() - WIDE) >> 4; cx <= (GLEN.getX() + WIDE) >> 4; cx++) {
                for (int cz = (GLEN.getZ() - NORTH) >> 4; cz <= (GLEN.getZ() + SOUTH) >> 4; cz++) {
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
            Vec3 g = Vec3.atBottomCenterOf(GLEN);
            look(player, g.x, g.y + 1.0, g.z + 8.0, g.x, g.y + 2.0, g.z);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SPECTATOR)));
        steps.add(Step.waitTicks(120));

        // ---- der Yeti vor der Wand des Gletschers
        steps.add(sync(level -> {
            BlockPos stand = surface(level, GLEN.offset(0, 0, -3));
            stage.at = Vec3.atBottomCenterOf(stand == null ? GLEN.offset(0, 0, -3) : stand);
            Yeti yeti = Legends.YETI.get().create(level, EntitySpawnReason.COMMAND);
            Vec3 y = stage.at;
            yeti.snapTo(y.x, y.y, y.z, 14.0f, 0.0f);
            turn(yeti, 14.0f);
            yeti.setNoAi(true);
            yeti.setPersistenceRequired();
            level.addFreshEntity(yeti);
            stage.yeti = yeti.getUUID();
        }));
        steps.add(Step.server(level -> tp(level, stage, stage.at.add(-4.4, 1.15, 7.0), stage.at.add(0.2, 2.5, -1.2))));
        settle(steps, "yeti_gletscher", 40);

        // ---- sein Gesicht
        steps.add(sync(level -> withYeti(level, stage, yeti -> turn(yeti, 0.0f))));
        steps.add(Step.server(level -> tp(level, stage, stage.at.add(0.6, 2.25, 3.2), stage.at.add(0.0, 2.05, 0.7))));
        settle(steps, "yeti_gesicht", 20);

        // ---- er trommelt sich auf die Brust …
        steps.add(sync(level -> withYeti(level, stage, yeti -> turn(yeti, -10.0f))));
        steps.add(Step.server(level -> tp(level, stage, stage.at.add(-1.7, 1.5, 3.9), stage.at.add(0.0, 2.15, 0.3))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> withYeti(level, stage, yeti -> {
            yeti.roar(level);
            ShowcaseRunner.freezeAt(level.getGameTime() + 9);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("yeti_trommeln"));
        steps.add(Step.thaw());
        steps.add(Step.waitTicks(60));

        // ---- … und reißt brüllend die Arme hoch (von vorn, ein wenig von unten)
        steps.add(sync(level -> withYeti(level, stage, yeti -> turn(yeti, 6.0f))));
        steps.add(Step.server(level -> tp(level, stage, stage.at.add(-0.9, 1.25, 4.8), stage.at.add(0.0, 2.45, 0.2))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> withYeti(level, stage, yeti -> {
            yeti.roar(level);
            ShowcaseRunner.freezeAt(level.getGameTime() + 27);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("yeti_bruellen"));
        steps.add(Step.thaw());
        steps.add(Step.waitTicks(60));

        // ---- er reißt einen Brocken Eis aus dem Boden und stemmt ihn über den Kopf
        steps.add(sync(level -> withYeti(level, stage, yeti -> {
            turn(yeti, -25.0f);
            level.broadcastEntityEvent(yeti, Yeti.EVENT_GRAB);
        })));
        steps.add(Step.server(level -> tp(level, stage, stage.at.add(2.4, 1.35, 4.0), stage.at.add(0.1, 2.8, 0.3))));
        steps.add(Step.waitTicks(8));
        steps.add(sync(level -> withYeti(level, stage, yeti -> yeti.rip(level))));
        settle(steps, "yeti_brocken", 30);

        // ---- und schleudert ihn (von der Seite: der Brocken fliegt nach rechts aus dem Bild)
        steps.add(sync(level -> withYeti(level, stage, yeti -> turn(yeti, -17.0f))));
        steps.add(Step.server(level -> tp(level, stage, stage.at.add(6.0, 2.0, 1.6), stage.at.add(0.9, 3.0, 2.2))));
        steps.add(Step.waitTicks(20));
        steps.add(sync(level -> withYeti(level, stage, yeti -> {
            for (IceChunk chunk : level.getEntitiesOfClass(IceChunk.class, yeti.getBoundingBox().inflate(4.0))) {
                if (chunk.isHeld()) {
                    yeti.hurl(level, chunk, stage.at.add(4.0, 0.0, 13.0));
                }
            }
            ShowcaseRunner.freezeAt(level.getGameTime() + 4);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("yeti_wurf"));
        steps.add(Step.thaw());

        // ---- im Schneesturm: kaum zu sehen, nur die Augen – und er brüllt
        steps.add(sync(level -> {
            tidy(level);
            withYeti(level, stage, yeti -> turn(yeti, -8.0f));
        }));
        steps.add(Step.server(level -> tp(level, stage, stage.at.add(-0.9, 1.45, 3.5), stage.at.add(0.0, 2.3, 0.0))));
        steps.add(Step.command("weather rain"));
        steps.add(Step.waitTicks(300));
        steps.add(Step.server(level -> withYeti(level, stage, yeti -> {
            yeti.roar(level);
            ShowcaseRunner.freezeAt(level.getGameTime() + 27);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("yeti_sturm"));
        steps.add(Step.thaw());
        steps.add(Step.command("weather clear"));
        steps.add(Step.waitTicks(200));

        // ---- aus eigener Sicht: einen Eisbrocken in der Hand – der Yeti stemmt schon den nächsten, und die Kälte des letzten steckt in den
        // Gliedern
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Legends.ICE_CHUNK_ITEM.get(), 3));
            player.getInventory().setItem(1, new ItemStack(Items.IRON_SWORD));
            player.getInventory().setItem(2, new ItemStack(Items.TORCH, 18));
            player.getInventory().setItem(3, new ItemStack(Items.BREAD, 7));
            player.getInventory().setSelectedSlot(0);
            Vec3 y = stage.at;
            look(player, y.x + 0.8, y.y, y.z + 6.2, y.x, y.y + 2.5, y.z);
            withYeti(level, stage, yeti -> turn(yeti, 6.0f));
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        // (im Überlebensmodus meldet sich bald das Reich, in dem die Welt liegt – erst abwarten, dann die Anzeige leeren)
        steps.add(Step.waitTicks(120));
        steps.add(clearHud());
        steps.add(sync(level -> withYeti(level, stage, yeti -> yeti.rip(level))));
        steps.add(Step.waitTicks(14));
        steps.add(sync(level -> self(level, stage).setTicksFrozen(150)));
        steps.add(Step.waitTicks(3));
        steps.add(clearHud());
        steps.add(Step.screenshot("yeti_frost"));

        // ---- zurück an den Absender: der Yeti brüllt, und der Eisbrocken fliegt ihm entgegen
        steps.add(sync(level -> {
            tidy(level);
            ServerPlayer player = self(level, stage);
            player.setTicksFrozen(0);
            Vec3 y = stage.at;
            look(player, y.x + 0.7, y.y, y.z + 5.4, y.x, y.y + 2.0, y.z);
            withYeti(level, stage, yeti -> turn(yeti, 6.0f));
        }));
        steps.add(clearHud());
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> withYeti(level, stage, yeti -> yeti.roar(level))));
        steps.add(Step.waitTicks(20));
        steps.add(clearHud());
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.getMainHandItem().use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
            player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            ShowcaseRunner.freezeAt(level.getGameTime() + 4);
        }));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(clearHud());
        steps.add(Step.screenshot("yeti_zurueck"));
        steps.add(Step.thaw());
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Der Yeti
    // =====================================================================================

    private static void turn(Yeti yeti, float yaw) {
        yeti.setYRot(yaw);
        yeti.yRotO = yaw;
        yeti.setYHeadRot(yaw);
        yeti.setYBodyRot(yaw);
        yeti.yHeadRotO = yaw;
        yeti.yBodyRotO = yaw;
    }

    private static void withYeti(ServerLevel level, Stage stage, Consumer<Yeti> action) {
        UUID id = stage.yeti;
        if (id != null && level.getEntity(id) instanceof Yeti yeti && yeti.isAlive()) {
            action.accept(yeti);
            return;
        }
        KingdomsAtWar.LOGGER.warn("[Showcase] Yeti: kein Yeti");
    }

    /** Die Eisbrocken, die noch fliegen oder gehalten werden, und liegengebliebene Dinge fort. */
    private static void tidy(ServerLevel level) {
        AABB area = new AABB(GLEN).inflate(WIDE, 30.0, NORTH);
        for (IceChunk chunk : level.getEntitiesOfClass(IceChunk.class, area)) {
            chunk.discard();
        }
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area)) {
            item.discard();
        }
        for (var yeti : level.getEntitiesOfClass(Yeti.class, area)) {
            yeti.setHolding(false);
        }
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    /** Wie hoch der Boden an dieser Stelle liegt: das Tal eben und leicht gewellt, im Norden die Wand des Gletschers, Hügel zu den Seiten. */
    private static int height(int dx, int dz) {
        double wave = 1.2 * Math.sin(dx * 0.21 + 0.7) * Math.cos(dz * 0.17 + 0.3) + 0.8 * Math.sin((dx + dz) * 0.09);
        double north = dz < -9 ? Math.min(28.0, Math.pow(-9.0 - dz, 1.2) * 1.3) : 0.0;
        double side = Math.max(0.0, Math.abs(dx) - 15.0) * 0.55 + Math.max(0.0, Math.abs(dx) - 30.0) * 0.4;
        double south = Math.max(0.0, dz - 26.0) * 0.5;
        boolean valley = Math.abs(dx) < 15 && dz > -9 && dz < 26;
        return (int) Math.round(Math.max(0.0, north + side + south + (wave + 1.0) * (valley ? 0.4 : 1.0)));
    }

    private static void build(ServerLevel level) {
        RandomSource random = RandomSource.create(3430L);
        int w = WIDE * 2 + 1;
        int d = NORTH + SOUTH + 1;
        int[][] heights = new int[w][d];
        for (int dx = -WIDE; dx <= WIDE; dx++) {
            for (int dz = -NORTH; dz <= SOUTH; dz++) {
                heights[dx + WIDE][dz + NORTH] = height(dx, dz);
            }
        }
        BlockState snow = Blocks.SNOW_BLOCK.defaultBlockState();
        BlockState glacier = ModBlocks.GLACIER_ICE.get().defaultBlockState();
        BlockState rime = ModBlocks.RIME_STONE.base().get().defaultBlockState();
        for (int dx = -WIDE; dx <= WIDE; dx++) {
            for (int dz = -NORTH; dz <= SOUTH; dz++) {
                int h = heights[dx + WIDE][dz + NORTH];
                int steep = 0;
                for (int[] n : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int x = dx + n[0] + WIDE;
                    int z = dz + n[1] + NORTH;
                    if (x >= 0 && x < w && z >= 0 && z < d) {
                        steep = Math.max(steep, h - heights[x][z]);
                    }
                }
                boolean ice = dz < -9;
                for (int y = -10; y < h; y++) {
                    BlockState state;
                    if (y >= h - 1 && steep < 2) {
                        state = snow;
                    } else if (ice) {
                        // das Eis des Gletschers: Gletschereis, darin senkrechte Spalten aus Packeis und hier und da blaues Eis
                        boolean crevasse = Math.floorMod(dx * 7 + (dz >> 2) * 3, 13) == 0;
                        boolean blue = Math.floorMod(dx * 31 + y * 17 + dz * 13, 23) == 0;
                        state = blue ? Blocks.BLUE_ICE.defaultBlockState() : crevasse ? Blocks.PACKED_ICE.defaultBlockState() : glacier;
                    } else if (y >= h - 2 && steep < 3) {
                        state = snow;
                    } else {
                        int r = random.nextInt(10);
                        state = r < 5 ? rime : r < 8 ? Blocks.STONE.defaultBlockState() : Blocks.ANDESITE.defaultBlockState();
                    }
                    level.setBlock(GLEN.offset(dx, y, dz), state, Block.UPDATE_CLIENTS);
                }
                // Neuschnee auf dem Boden des Tals und auf flachen Hängen
                if (steep < 2 && random.nextInt(10) < 2) {
                    level.setBlock(GLEN.offset(dx, h, dz), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1),
                            Block.UPDATE_CLIENTS);
                }
            }
        }
        // Eisnadeln und Raureiffelsen, wie auf den Frostgipfeln
        Feature spikes = feature(level, "frost_peaks/ice_spikes");
        Feature boulders = feature(level, "frost_peaks/boulders");
        int[][] spikeSpots = {{-15, -4}, {13, -7}, {-24, 9}, {23, 15}, {-6, -14}, {29, -2}};
        for (int k = 0; k < spikeSpots.length; k++) {
            placeSome(level, spikes, GLEN.offset(spikeSpots[k][0], 0, spikeSpots[k][1]), 431L + k);
        }
        placeSome(level, boulders, GLEN.offset(9, 0, 7), 441L);
        placeSome(level, boulders, GLEN.offset(-10, 0, 13), 442L);
        placeSome(level, boulders, GLEN.offset(-19, 0, -2), 443L);
        // das Biom: vereiste Gipfel (für die Farben, den Schnee – und den Sturm); in Streifen, damit keiner zu groß für den Befehl wird
        var source = level.getServer().createCommandSourceStack().withLevel(level);
        for (int x = GLEN.getX() - WIDE - 8; x <= GLEN.getX() + WIDE + 8; x += 32) {
            level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                    "fillbiome %d %d %d %d %d %d minecraft:frozen_peaks", x, GLEN.getY() - 16, GLEN.getZ() - NORTH - 8,
                    Math.min(x + 31, GLEN.getX() + WIDE + 8), GLEN.getY() + 48, GLEN.getZ() + SOUTH + 8));
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Yeti: Biom im Tal {}, vor dem Tal {}", level.getBiome(GLEN.above(2)).getRegisteredName(),
                level.getBiome(GLEN.offset(0, 2, 12)).getRegisteredName());
    }

    private static Feature feature(ServerLevel level, String name) {
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        OverworldFeatures.Entry entry = OverworldFeatures.entries().stream().filter(e -> e.name().equals(name)).findFirst().orElseThrow();
        return features.getOrThrow(entry.featureKey()).value();
    }

    private static void placeSome(ServerLevel level, Feature feature, BlockPos at, long seed) {
        BlockPos spot = surface(level, at);
        if (spot == null) {
            return;
        }
        for (int k = 0; k < 12; k++) {
            if (feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed + k * 7919L), spot)) {
                return;
            }
        }
    }

    /** Der erste freie Block über dem Boden (Neuschnee zählt als frei). */
    private static BlockPos surface(ServerLevel level, BlockPos column) {
        for (int y = 40; y >= -10; y--) {
            BlockPos pos = new BlockPos(column.getX(), column.getY() + y, column.getZ());
            BlockState state = level.getBlockState(pos);
            BlockState below = level.getBlockState(pos.below());
            if ((state.isAir() || state.is(Blocks.SNOW)) && !below.isAir() && !below.is(Blocks.SNOW)) {
                return pos;
            }
        }
        return null;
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Yeti: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get();
        };
    }
}
