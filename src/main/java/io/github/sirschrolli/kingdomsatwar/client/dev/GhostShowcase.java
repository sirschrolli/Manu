package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.ghost.VillageGhost;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.world.ghost.GhostBell;
import io.github.sirschrolli.kingdomsatwar.world.ghost.GhostStories;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.GhostVillage;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Das Geisterdorf im Bild ({@code geisterdorf}, 3.3.11): Nebelgrund im dunklen Wald bei Tag (nur Ruinen) und bei Nacht (die Geister
 * leuchten), die Bäckerin erzählt (der Chat zeigt ihre Sätze), der Pfarrer vor dem Altar der Kapelle, das Kind im Wohnhaus, und die
 * Glocke läutet: Die Geister sagen Lebewohl und steigen auf.
 */
final class GhostShowcase {
    /** Der Brunnen in der Mitte des Dorfs (der erste freie Block über dem Pflaster). */
    private static final BlockPos VILLAGE = new BlockPos(12500, 150, -13000);
    private static final int REACH = 64;

    private GhostShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile java.util.UUID self;
    }

    static void geisterdorf(Deque<Step> steps) {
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
                "gamerule max_block_modifications 2000000", "time set 5000", "weather clear", "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (VILLAGE.getX() + 2000) + " " + (VILLAGE.getY() + 6) + " " + VILLAGE.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Geisterdorf: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (VILLAGE.getX() - REACH) >> 4; cx <= (VILLAGE.getX() + REACH) >> 4; cx++) {
                for (int cz = (VILLAGE.getZ() - REACH) >> 4; cz <= (VILLAGE.getZ() + REACH) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 9000));
        steps.add(Step.until(() -> stage.lit, 9000));
        steps.add(Step.waitTicks(40));

        Vec3 v = Vec3.atBottomCenterOf(VILLAGE);
        // ---- bei Tag: nur Ruinen
        steps.add(Step.server(level -> tp(level, stage, v.add(1.5, 14.0, 27.0), v.add(0.0, 0.0, -5.0))));
        settle(steps, "geisterdorf_tag", 80);
        // ---- bei Nacht: die Geister leuchten (der Schultheiß am Brunnen, der Schmied in der Schmiede)
        steps.add(Step.command("time set 18000"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> home(level, VillageGhost.MAYOR)));
        steps.add(Step.server(level -> home(level, VillageGhost.SMITH)));
        steps.add(Step.server(level -> tp(level, stage, v.add(-2.5, 6.5, 16.0), v.add(0.5, 0.8, -3.0))));
        settle(steps, "geisterdorf_nacht", 20);
        // ---- der Pfarrer vor dem Altar
        steps.add(Step.server(level -> home(level, VillageGhost.PRIEST)));
        steps.add(Step.server(level -> tp(level, stage, v.add(0.5, 1.9, -9.3), v.add(0.0, 1.2, -16.0))));
        settle(steps, "geisterdorf_kapelle", 20);
        // ---- das Kind im Wohnhaus, am Bett
        steps.add(Step.server(level -> home(level, VillageGhost.CHILD)));
        steps.add(Step.server(level -> tp(level, stage, v.add(-7.4, 1.5, 10.4), v.add(-10.0, 0.6, 7.6))));
        settle(steps, "geisterdorf_kind", 20);
        // ---- der Friedhof bei Nacht, dahinter die Kapelle
        steps.add(Step.server(level -> tp(level, stage, v.add(18.5, 4.0, -13.5), v.add(9.0, 0.8, -14.5))));
        settle(steps, "geisterdorf_friedhof", 20);

        // ---- die Bäckerin erzählt, in ihrer Backstube (man hört sie nur, wenn man kein Zuschauer ist)
        steps.add(Step.server(level -> home(level, VillageGhost.BAKER)));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.getInventory().clearContent();
            look(player, v.x - 8.0, v.y + 0.0, v.z + 2.4, v.x - 11.0, v.y + 1.0, v.z - 0.5);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        steps.add(clearHud());
        steps.add(Step.server(level -> ghost(level, VillageGhost.BAKER, g -> g.begin(self(level, stage)))));
        steps.add(Step.waitTicks(150));
        steps.add(Step.screenshot("geisterdorf_erzaehlt"));

        // ---- die Glocke läutet: Lebewohl
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setData(ModAttachments.GHOST_STORIES, GhostStories.ALL);
            look(player, v.x + 2.0, v.y + 1.0, v.z + 10.0, v.x - 0.5, v.y + 2.2, v.z - 1.0);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(clearHud());
        steps.add(Step.server(level -> GhostBell.rung(level, VILLAGE.offset(GhostVillage.BELL), self(level, stage))));
        steps.add(Step.waitTicks(28));
        steps.add(Step.screenshot("geisterdorf_abschied"));
        steps.add(Step.waitTicks(80));
        steps.add(Step.hud(false));
        steps.add(Step.server(level -> {
            ServerPlayer player = self(level, stage);
            player.setData(ModAttachments.GHOST_STORIES, 0);
            for (VillageGhost ghost : level.getEntitiesOfClass(VillageGhost.class, new AABB(VILLAGE).inflate(40.0), Entity::isAlive)) {
                ghost.discard();
            }
        }));
        steps.add(Step.quit());
    }

    /** Holt einen Geist an seinen Platz (er schwebt sonst bis zwei Blöcke weit umher, auch durch Wände). */
    private static void home(ServerLevel level, int role) {
        ghost(level, role, g -> {
            if (g.home() != null) {
                g.setPos(Vec3.atBottomCenterOf(g.home()));
            }
        });
    }

    private static void ghost(ServerLevel level, int role, java.util.function.Consumer<VillageGhost> action) {
        for (VillageGhost ghost : level.getEntitiesOfClass(VillageGhost.class, new AABB(VILLAGE).inflate(40.0), g -> g.role() == role)) {
            action.accept(ghost);
            return;
        }
        KingdomsAtWar.LOGGER.warn("[Showcase] Geisterdorf: kein Geist {}", VillageGhost.key(role));
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.server(GhostShowcase::tidy));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    private static void tidy(ServerLevel level) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(VILLAGE).inflate(REACH, 24.0, REACH))) {
            item.discard();
        }
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static void build(ServerLevel level) {
        RandomSource random = RandomSource.create(3311L);
        BlockPos c = VILLAGE;
        // der Waldboden: eben um das Dorf, weiter draußen sanfte Hügel
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                double t = Math.min(1.0, Math.max(0.0, (r - 28.0) / 24.0));
                double far = t * t * (3.0 - 2.0 * t);
                double wave = 1.3 * Math.sin(0.071 * dx + 0.043 * dz + 0.5) + 1.1 * Math.sin(-0.052 * dx + 0.089 * dz + 1.7)
                        + 0.7 * Math.sin(0.11 * dx - 0.07 * dz + 2.9);
                int hill = (int) Math.round(Math.max(0.0, far * (wave + 1.4)));
                double patch = 0.5 + 0.25 * Math.sin(0.31 * dx + 0.17 * dz) + 0.25 * Math.sin(-0.23 * dx + 0.29 * dz + 2.0);
                BlockState top = r > 26 && patch > 0.8 ? Blocks.PODZOL.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
                for (int y = -8; y <= hill - 1; y++) {
                    BlockState state = y == hill - 1 ? top : y < -4 ? Blocks.STONE.defaultBlockState() : Blocks.DIRT.defaultBlockState();
                    level.setBlock(c.offset(dx, y, dz), state, Block.UPDATE_CLIENTS);
                }
                for (int y = hill; y <= 26; y++) {
                    level.setBlock(c.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // das Dorf (nicht gedreht)
        SitePiece piece = GhostVillage.piece(c, 0L);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), all,
                ChunkPos.containing(c), c);
        // der dunkle Wald ringsum
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        List<ResourceKey<Feature>> kinds = List.of(TreeFeatures.DARK_OAK, TreeFeatures.DARK_OAK, TreeFeatures.BIRCH, TreeFeatures.OAK);
        List<BlockPos> trees = new ArrayList<>();
        for (int k = 0; k < 1200 && trees.size() < 40; k++) {
            int dx = random.nextInt(2 * REACH - 8) - REACH + 4;
            int dz = random.nextInt(2 * REACH - 8) - REACH + 4;
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r < 29 || r > 60 || dz > 14 && dx > 0 && dx < 30) {
                continue;
            }
            BlockPos at = surface(level, c.offset(dx, 0, dz));
            if (at == null || trees.stream().anyMatch(o -> o.distSqr(at) < 36.0) || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)
                    && !level.getBlockState(at.below()).is(Blocks.PODZOL)) {
                continue;
            }
            if (features.getOrThrow(kinds.get(random.nextInt(kinds.size()))).value().place(level, level.getChunkSource().getGenerator(), random, at)) {
                trees.add(at);
            }
        }
        for (int k = 0; k < 1400; k++) {
            int dx = random.nextInt(2 * REACH) - REACH;
            int dz = random.nextInt(2 * REACH) - REACH;
            if (dx * dx + dz * dz < 26 * 26) {
                continue;
            }
            BlockPos at = surface(level, c.offset(dx, 0, dz));
            if (at == null || !level.getBlockState(at).isAir()) {
                continue;
            }
            BlockState below = level.getBlockState(at.below());
            int f = random.nextInt(20);
            Block plant = null;
            if (below.is(Blocks.GRASS_BLOCK)) {
                plant = f < 12 ? Blocks.SHORT_GRASS : f < 15 ? Blocks.FERN : f < 16 ? Blocks.BROWN_MUSHROOM : f < 17 ? Blocks.RED_MUSHROOM
                        : f < 18 ? Blocks.LILY_OF_THE_VALLEY : null;
            } else if (below.is(Blocks.PODZOL) && f < 8) {
                plant = Blocks.FERN;
            }
            if (plant != null) {
                level.setBlock(at, plant.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT, "fillbiome %d %d %d %d %d %d minecraft:dark_forest",
                c.getX() - REACH, c.getY() - 10, c.getZ() - REACH, c.getX() + REACH, c.getY() + 26, c.getZ() + REACH));
    }

    private static BlockPos surface(ServerLevel level, BlockPos column) {
        for (int y = 26; y >= -6; y--) {
            BlockPos pos = new BlockPos(column.getX(), column.getY() + y, column.getZ());
            BlockState below = level.getBlockState(pos.below());
            if ((level.getBlockState(pos).isAir() || level.getBlockState(pos).canBeReplaced()) && level.getFluidState(pos).isEmpty()
                    && !below.isAir() && below.getFluidState().isEmpty() && !below.canBeReplaced()) {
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
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f", player.getScoreboardName(),
                eye.x, eye.y - 1.62, eye.z, yaw, pitch);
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
    private static Step sync(java.util.function.Consumer<ServerLevel> action) {
        java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Geisterdorf: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }
}
