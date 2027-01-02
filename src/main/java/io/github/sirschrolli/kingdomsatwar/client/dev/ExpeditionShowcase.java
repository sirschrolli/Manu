package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.world.expedition.ExpeditionLeg;
import io.github.sirschrolli.kingdomsatwar.world.expedition.ExpeditionTrails;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.ExpeditionCamp;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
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
 * Die verschollene Expedition im Bild ({@code expedition}, 3.3.10): das Basislager am Waldrand mit Aldrics Ecke, das Lager in Eile in
 * der Taiga, das letzte Lager unter dem Felsen, das Lager im Regen; Aldrics letztes Tagebuch aufgeschlagen; das Kartenblatt und die
 * entzifferte Karte mit dem roten X in der Hand (aus den eigenen Augen), Falko mit beidem (von schräg vorn).
 */
final class ExpeditionShowcase {
    /** Die vier Lager (je der erste freie Block über dem Boden), nebeneinander statt 200 Blöcke auseinander. */
    private static final BlockPos[] CAMPS = {new BlockPos(11000, 150, -12600), new BlockPos(11300, 150, -12600), new BlockPos(11600, 150, -12600),
            new BlockPos(11900, 150, -12600)};
    /** Samen, mit denen die Lager nicht gedreht sind (so blickt die Kamera, wie geplant). */
    private static final long[] SEEDS = {0L, 8192L, 16384L, 24576L};
    private static final long TRAIL_SEED = 0x3310L;
    /** Das Gelände um jedes Lager: weit nach hinten (dorthin blickt die Kamera), nach vorn weniger. */
    private static final int BACK = 92;
    private static final int FRONT = 50;

    private ExpeditionShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile java.util.UUID self;
        volatile ServerPlayer falko;
    }

    static void expedition(Deque<Step> steps) {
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
                "gamerule max_block_modifications 2000000", "time set 4000", "weather clear", "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (CAMPS[0].getX() + 2000) + " " + (CAMPS[0].getY() + 6) + " " + CAMPS[0].getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Expedition: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            for (BlockPos c : CAMPS) {
                lightOf(level, c, pending);
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 9000));
        steps.add(Step.until(() -> stage.lit, 9000));
        steps.add(Step.waitTicks(40));

        Vec3 c1 = Vec3.atBottomCenterOf(CAMPS[0]);
        Vec3 c2 = Vec3.atBottomCenterOf(CAMPS[1]);
        Vec3 c3 = Vec3.atBottomCenterOf(CAMPS[2]);
        Vec3 c4 = Vec3.atBottomCenterOf(CAMPS[3]);
        // ---- das Basislager am Waldrand, dann Aldrics Ecke (Truhe, Kartentisch, Lesepult)
        steps.add(Step.server(level -> tp(level, stage, c1.add(-7.0, 4.2, 8.5), c1.add(1.0, 0.5, -2.0))));
        settle(steps, "expedition_basislager", 80);
        steps.add(Step.server(level -> tp(level, stage, c1.add(-2.4, 1.9, 4.8), c1.add(-6.0, 0.7, 1.6))));
        settle(steps, "expedition_pult", 20);
        // ---- das Lager in Eile, am Nachmittag in der Taiga
        steps.add(Step.command("time set 9000"));
        steps.add(Step.server(level -> tp(level, stage, c3.add(5.2, 3.3, 6.4), c3.add(1.2, 0.3, -1.0))));
        settle(steps, "expedition_eile", 60);
        // ---- das letzte Lager unter dem Felsen: von vorn in die Höhlung, dann der ganze Felsen
        steps.add(Step.command("time set 4000"));
        steps.add(Step.server(level -> tp(level, stage, c4.add(1.0, 1.9, 5.0), c4.add(-0.2, 0.6, -2.5))));
        settle(steps, "expedition_letztes", 40);
        steps.add(Step.server(level -> tp(level, stage, c4.add(6.5, 4.0, 8.0), c4.add(0.0, 1.5, -3.0))));
        settle(steps, "expedition_felsen", 20);
        // ---- das Lager im Regen (zuletzt: Regen in der Höhe macht anderswo Schnee)
        steps.add(Step.command("weather rain"));
        steps.add(Step.server(level -> tp(level, stage, c2.add(5.0, 3.6, 6.5), c2.add(-1.0, 0.0, -1.5))));
        settle(steps, "expedition_regen", 80);
        steps.add(Step.command("weather clear"));

        // ---- Aldrics letztes Tagebuch, aufgeschlagen
        steps.add(Step.once(minecraft -> {
            BookViewScreen.BookAccess book = BookViewScreen.BookAccess.fromItem(ExpeditionCamp.diary(ExpeditionCamp.LAST));
            if (book != null) {
                minecraft.gui.setScreen(new BookViewScreen(book));
            }
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("expedition_tagebuch_1"));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof BookViewScreen screen) {
                screen.setPage(2);
            }
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("expedition_tagebuch_3"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.hud(false));

        // ---- in der Hand, aus den eigenen Augen (mit der Leiste): das Kartenblatt, dann die entzifferte Karte (der Blick geht hinab)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, ExpeditionCamp.note(CAMPS[0], TRAIL_SEED, 1));
            player.getInventory().setItem(1, ExpeditionTrails.decipher(level, new ExpeditionLeg(CAMPS[0], TRAIL_SEED, 1)));
            player.getInventory().setItem(2, ExpeditionCamp.diary(ExpeditionCamp.LAST));
            player.getInventory().setSelectedSlot(0);
            look(player, c1.x + 2.5, c1.y + 0.2, c1.z + 6.5, c1.x - 1.0, c1.y + 1.2, c1.z - 2.0);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(100));
        steps.add(Step.once(minecraft -> {
            minecraft.player.getInventory().setSelectedSlot(0);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(Step.waitTicks(40));
        steps.add(clearHud());
        steps.add(Step.screenshot("expedition_hand_blatt"));
        steps.add(sync(level -> look(self(level, stage), c1.x + 2.5, c1.y + 0.2, c1.z + 6.5, c1.x + 2.5, c1.y - 3.6, c1.z + 3.2)));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(1)));
        steps.add(Step.waitTicks(60));
        steps.add(clearHud());
        steps.add(Step.screenshot("expedition_hand_karte"));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.hud(false));

        // ---- Falko mit Kartenblatt und Karte, von schräg vorn (rechts: was er in der rechten Hand hält, zeigt die Fläche)
        Vec3 falkoAt = c1.add(-3.5, 0.0, 6.5);
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.getInventory().clearContent();
            player.setGameMode(GameType.SPECTATOR);
            stage.falko = ShowcaseGuest.join(level, "Falko", falkoAt, 0.0f, ExpeditionCamp.note(CAMPS[0], TRAIL_SEED, 1), GameType.SURVIVAL);
            stage.falko.setItemSlot(EquipmentSlot.OFFHAND, ExpeditionTrails.decipher(level, new ExpeditionLeg(CAMPS[0], TRAIL_SEED, 1)));
            stage.falko.setXRot(20.0f);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> tp(level, stage, falkoAt.add(-1.3, 2.7, 1.9), falkoAt.add(0.0, 0.75, 0.2))));
        settle(steps, "expedition_dritte_person", 20);
        steps.add(sync(level -> {
            ServerPlayer falko = stage.falko;
            if (falko != null) {
                ItemStack note = falko.getMainHandItem().copy();
                falko.setItemSlot(EquipmentSlot.MAINHAND, falko.getOffhandItem().copy());
                falko.setItemSlot(EquipmentSlot.OFFHAND, note);
            }
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("expedition_dritte_person_karte"));

        steps.add(Step.server(level -> {
            if (stage.falko != null) {
                ShowcaseGuest.leave(level, stage.falko);
            }
            ExpeditionTrails.forget(level, CAMPS[0]);
        }));
        steps.add(Step.quit());
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.server(ExpeditionShowcase::tidy));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    /** Vor jedem Bild: nichts liegt herum. */
    private static void tidy(ServerLevel level) {
        for (BlockPos c : CAMPS) {
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(96.0, 24.0, 96.0))) {
                item.discard();
            }
        }
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static void build(ServerLevel level) {
        RandomSource random = RandomSource.create(3310L);
        String[] biomes = {"minecraft:forest", "minecraft:plains", "minecraft:taiga", "minecraft:windswept_hills"};
        for (int i = 0; i < CAMPS.length; i++) {
            BlockPos c = CAMPS[i];
            land(level, c, i);
            if (i == 3) {
                // Felsbrocken auf der kargen Höhe
                for (int k = 0, placed = 0; k < 200 && placed < 9; k++) {
                    int dx = random.nextInt(120) - 80;
                    int dz = random.nextInt(120) - 80;
                    double r = Math.sqrt(dx * dx + dz * dz);
                    if (r < 18 || r > 60 || dz > 8 && Math.abs(dx) < 18) {
                        continue;
                    }
                    BlockPos at = surface(level, c.offset(dx, 0, dz));
                    if (at != null) {
                        boulder(level, at, 1.4 + random.nextDouble() * 1.4, random);
                        placed++;
                    }
                }
            }
            // das Lager (wie auf der Spur gebaut, aber mit festem Samen: nicht gedreht)
            SitePiece piece = ExpeditionCamp.piece(c, SEEDS[i], i + 1, CAMPS[0], TRAIL_SEED);
            BoundingBox box = piece.getBoundingBox();
            BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), all,
                    ChunkPos.containing(c), c);
            trees(level, c, i, random);
            plants(level, c, i, random);
            var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
            level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT, "fillbiome %d %d %d %d %d %d %s",
                    c.getX() - BACK, c.getY() - 10, c.getZ() - BACK, c.getX() + FRONT, c.getY() + 26, c.getZ() + FRONT, biomes[i]));
        }
    }

    /**
     * Das Land um ein Lager: eben um den Platz, weiter draußen sanfte Hügel. Am Waldrand und im Regen Gras; in der Taiga Podsol mit
     * Gras und grober Erde; auf der kargen Höhe Gras mit Stein, Andesit und Kies.
     */
    private static void land(ServerLevel level, BlockPos c, int i) {
        for (int dx = -BACK; dx <= FRONT; dx++) {
            for (int dz = -BACK; dz <= FRONT; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                double t = Math.min(1.0, Math.max(0.0, (r - 16.0) / 22.0));
                double far = t * t * (3.0 - 2.0 * t);
                double wave = 1.3 * Math.sin(0.071 * dx + 0.043 * dz + 0.5 + i) + 1.1 * Math.sin(-0.052 * dx + 0.089 * dz + 1.7)
                        + 0.7 * Math.sin(0.11 * dx - 0.07 * dz + 2.9 + i);
                int hill = (int) Math.round(Math.max(0.0, far * (wave + 1.4)));
                double patch = 0.5 + 0.25 * Math.sin(0.31 * dx + 0.17 * dz + i) + 0.25 * Math.sin(-0.23 * dx + 0.29 * dz + 2.0 * i);
                BlockState top = Blocks.GRASS_BLOCK.defaultBlockState();
                if (i == 2) {
                    top = r < 14 || patch < 0.55 ? Blocks.PODZOL.defaultBlockState() : patch < 0.8 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : Blocks.COARSE_DIRT.defaultBlockState();
                } else if (i == 3 && r >= 14) {
                    top = patch > 0.8 ? Blocks.STONE.defaultBlockState() : patch > 0.72 ? Blocks.ANDESITE.defaultBlockState()
                            : patch < 0.14 ? Blocks.GRAVEL.defaultBlockState() : top;
                }
                for (int y = -7; y <= hill - 1; y++) {
                    BlockState state = y == hill - 1 ? top
                            : y < -3 || i == 3 && y < hill - 2 ? Blocks.STONE.defaultBlockState() : Blocks.DIRT.defaultBlockState();
                    level.setBlock(c.offset(dx, y, dz), state, Block.UPDATE_CLIENTS);
                }
                for (int y = hill; y <= 26; y++) {
                    level.setBlock(c.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Ein Felsbrocken (Stein, Andesit, bemooster Bruchstein), halb im Boden. */
    private static void boulder(ServerLevel level, BlockPos at, double r, RandomSource random) {
        int reach = (int) Math.ceil(r);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = -1; dy <= reach; dy++) {
                    double d = (dx * dx + dz * dz) / (r * r) + dy * dy / (r * r * 0.7);
                    if (d <= 1.0 + (random.nextDouble() - 0.5) * 0.3) {
                        int n = random.nextInt(10);
                        BlockState rock = (n < 5 ? Blocks.STONE : n < 7 ? Blocks.ANDESITE : n < 9 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE)
                                .defaultBlockState();
                        level.setBlock(at.offset(dx, dy, dz), rock, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Bäume ringsum (nicht im Vordergrund vor der Kamera): Eichen und Birken am Waldrand, Fichten in der Taiga. */
    private static void trees(ServerLevel level, BlockPos c, int i, RandomSource random) {
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        List<ResourceKey<Feature>> kinds = switch (i) {
            case 0 -> List.of(TreeFeatures.OAK, TreeFeatures.BIRCH, TreeFeatures.OAK, TreeFeatures.FANCY_OAK);
            case 1 -> List.of(TreeFeatures.OAK, TreeFeatures.OAK, TreeFeatures.BIRCH);
            case 2 -> List.of(TreeFeatures.SPRUCE, TreeFeatures.SPRUCE, TreeFeatures.MEGA_SPRUCE);
            default -> List.of(TreeFeatures.SPRUCE, TreeFeatures.SPRUCE, TreeFeatures.OAK);
        };
        int want = switch (i) {
            case 0 -> 26;
            case 2 -> 24;
            default -> 7;
        };
        List<BlockPos> trees = new ArrayList<>();
        for (int k = 0; k < 900 && trees.size() < want; k++) {
            int dx = random.nextInt(BACK + FRONT - 6) - BACK + 3;
            int dz = random.nextInt(BACK + FRONT - 6) - BACK + 3;
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r < 16 || dz > 4 && dx > -12 || r > 75) {
                continue;
            }
            BlockPos at = surface(level, c.offset(dx, 0, dz));
            if (at == null || trees.stream().anyMatch(t -> t.distSqr(at) < 42.0)) {
                continue;
            }
            BlockState below = level.getBlockState(at.below());
            if (!below.is(Blocks.GRASS_BLOCK) && !below.is(Blocks.PODZOL) && !below.is(Blocks.COARSE_DIRT)) {
                continue;
            }
            if (features.getOrThrow(kinds.get(random.nextInt(kinds.size()))).value().place(level, level.getChunkSource().getGenerator(), random, at)) {
                trees.add(at);
            }
        }
    }

    /** Gras, Farne, Blumen, Beeren und Pilze (nicht auf dem Platz). */
    private static void plants(ServerLevel level, BlockPos c, int i, RandomSource random) {
        int count = i == 3 ? 300 : 1100;
        for (int k = 0; k < count; k++) {
            int dx = random.nextInt(BACK + FRONT) - BACK;
            int dz = random.nextInt(BACK + FRONT) - BACK;
            if (dx * dx + dz * dz < 13 * 13) {
                continue;
            }
            BlockPos at = surface(level, c.offset(dx, 0, dz));
            if (at == null || !level.getBlockState(at).isAir()) {
                continue;
            }
            BlockState below = level.getBlockState(at.below());
            int f = random.nextInt(20);
            BlockState plant = null;
            if (below.is(Blocks.GRASS_BLOCK)) {
                plant = switch (i) {
                    case 0 -> f < 11 ? Blocks.SHORT_GRASS.defaultBlockState() : f < 14 ? Blocks.FERN.defaultBlockState()
                            : f < 16 ? Blocks.POPPY.defaultBlockState() : f < 18 ? Blocks.LILY_OF_THE_VALLEY.defaultBlockState()
                            : Blocks.DANDELION.defaultBlockState();
                    case 1 -> f < 11 ? Blocks.SHORT_GRASS.defaultBlockState() : f < 13 ? Blocks.DANDELION.defaultBlockState()
                            : f < 15 ? Blocks.POPPY.defaultBlockState() : f < 17 ? Blocks.OXEYE_DAISY.defaultBlockState()
                            : f < 19 ? Blocks.AZURE_BLUET.defaultBlockState() : Blocks.CORNFLOWER.defaultBlockState();
                    case 2 -> f < 10 ? Blocks.FERN.defaultBlockState() : Blocks.SHORT_GRASS.defaultBlockState();
                    default -> f < 12 ? Blocks.SHORT_GRASS.defaultBlockState() : null;
                };
            } else if (below.is(Blocks.PODZOL)) {
                plant = f < 8 ? Blocks.FERN.defaultBlockState() : f < 11 ? Blocks.SWEET_BERRY_BUSH.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 3)
                        : f < 12 ? Blocks.BROWN_MUSHROOM.defaultBlockState() : null;
            }
            if (plant != null) {
                level.setBlock(at, plant, Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Der erste freie Platz über dem Boden in dieser Säule (bis 26 Blöcke über {@code column}); {@code null}: keiner. */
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Expedition: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }

    private static void lightOf(ServerLevel level, BlockPos center, List<CompletableFuture<?>> pending) {
        var light = level.getChunkSource().getLightEngine();
        for (int cx = (center.getX() - BACK) >> 4; cx <= (center.getX() + FRONT) >> 4; cx++) {
            for (int cz = (center.getZ() - BACK) >> 4; cz <= (center.getZ() + FRONT) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
    }
}
