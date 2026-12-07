package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.datafixers.util.Pair;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import io.github.sirschrolli.kingdomsatwar.temple.BrittleTileBlock;
import io.github.sirschrolli.kingdomsatwar.temple.RollingBoulderEntity;
import io.github.sirschrolli.kingdomsatwar.temple.SymbolStoneBlock;
import io.github.sirschrolli.kingdomsatwar.temple.TempleTraps;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.TrapTemple;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung „falle“ (3.3.0): der Fallentempel mitten in einer echten Wüste – die Pyramide mit Allee und Düne, die Vorhalle mit der
 * Lösung über dem Treppenbogen, Giftpfeile im Pfeilgang, gebrochene Platten über der Grube, die Pendelhalle, Symbolsteine und das
 * sinkende Tor, die Schatzkammer mit dem Idol, das Idol in der Hand (aus den eigenen Augen und von vorn) und der rollende Felsen, erst
 * an der Nische, dann im Fluchtgang.
 */
final class TempleShowcase {
    /** Wo gebaut wird, wenn keine Wüste zu finden ist (am Himmel, auf einer Sandfläche). */
    private static final BlockPos FALLBACK = new BlockPos(6400, 240, -7600);
    private static final int W = TrapTemple.W;

    private TempleShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile BlockPos origin = FALLBACK;
    }

    static void falle(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "difficulty peaceful", "gamerule advance_time false", "weather clear",
                "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(sync(level -> clock(level, 3800)));
        steps.add(sync(level -> {
            long started = System.currentTimeMillis();
            try {
                stage.origin = desert(level);
                KingdomsAtWar.LOGGER.info("[Showcase] Falle: Wüste bei {} ({} ms)", stage.origin, System.currentTimeMillis() - started);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Falle: keine Wüste", e);
            }
        }));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %d %d %d 0 20",
                stage.origin.getX(), stage.origin.getY() + 30, stage.origin.getZ() - 40))));
        steps.add(Step.waitForChunks(1500));
        steps.add(sync(level -> {
            long started = System.currentTimeMillis();
            try {
                build(level, stage);
                KingdomsAtWar.LOGGER.info("[Showcase] Falle: gebaut bei {} in {} ms", stage.origin, System.currentTimeMillis() - started);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Falle: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 8000));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));

        // 1. von außen: Obelisken, Sphingen, Torbau, Pyramide, die Düne an der Ostseite
        steps.add(at(stage, 25.0, 13.0, -52.0, 0.0, 5.0, -8.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("falle_aussen"));
        steps.add(at(stage, -14.0, 3.5, -44.0, 0.0, 6.0, -14.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("falle_allee"));
        // 2. die Vorhalle: über dem Treppenbogen die drei Zeichen der Lösung
        steps.add(at(stage, 0.0, W + 1.7, 1.6, 0.0, W + 3.4, -7.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("falle_vorhalle"));
        // 3. der Pfeilgang: jemand tritt auf eine Platte – Giftpfeile fliegen quer über den Gang
        steps.add(at(stage, -11.0, W + 1.6, -4.6, -11.0, W + 1.1, 8.0));
        steps.add(Step.waitTicks(30));
        steps.add(sync(level -> TempleTraps.spring(level, stage.origin.offset(-11, W - 1, 1))));
        steps.add(Step.waitTicks(1));
        steps.add(Step.screenshot("falle_pfeile"));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("falle_pfeile_wand"));
        // 4. der Grubengang: drei Platten sind schon gebrochen, eine knirscht – unten die Spitzen
        steps.add(sync(level -> {
            for (int[] p : new int[][] {{-12, 15}, {-11, 15}, {-12, 16}, {-10, 13}}) {
                BlockPos pos = stage.origin.offset(p[0], W - 1, p[1]);
                level.setBlock(pos, TempleGear.BRITTLE_TILE.get().defaultBlockState().setValue(BrittleTileBlock.STAGE, BrittleTileBlock.Stage.FALLEN), 3);
            }
            BlockPos cracking = stage.origin.offset(-10, W - 1, 17);
            level.setBlock(cracking, TempleGear.BRITTLE_TILE.get().defaultBlockState().setValue(BrittleTileBlock.STAGE,
                    BrittleTileBlock.Stage.CRACKING), 3);
        }));
        steps.add(at(stage, -11.0, W + 2.3, 9.4, -11.2, W - 2.5, 17.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("falle_grube"));
        // 5. die Pendelhalle: der Steg, vier Beile im Schwung
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(75)));
        steps.add(at(stage, -8.6, W + 1.9, 24.5, 6.0, W + 1.0, 24.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("falle_pendel"));
        steps.add(at(stage, -3.5, W + 4.4, 20.4, 2.0, W + 0.6, 26.0));
        steps.add(Step.waitTicks(17));
        steps.add(Step.screenshot("falle_pendel_oben"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        // 6. der Vorraum: drei Symbolsteine unter der goldenen Sonne, rechts die Rätseltür
        steps.add(at(stage, 11.6, W + 1.7, 27.6, 10.2, W + 1.6, 19.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("falle_raetsel"));
        // 7. die Steine stimmen: das Tor sinkt Reihe für Reihe in den Boden
        steps.add(at(stage, 8.6, W + 1.7, 24.5, 13.0, W + 1.9, 24.5));
        steps.add(Step.waitTicks(20));
        steps.add(sync(level -> {
            for (BlockPos rel : TrapTemple.STONES) {
                BlockPos pos = stage.origin.offset(rel);
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof SymbolStoneBlock) {
                    level.setBlock(pos, state.setValue(SymbolStoneBlock.GLYPH, state.getValue(SymbolStoneBlock.TARGET)), 3);
                }
            }
            TempleTraps.checkPuzzles(level, stage.origin.offset(TrapTemple.STONES[1]));
        }));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("falle_tor"));
        steps.add(Step.waitTicks(40));
        // 8. die Schatzkammer: der Altar mit dem Idol, Säulen, Gold, Truhen, die Sonne an der Wand
        steps.add(at(stage, 13.6, W + 2.3, 24.6, 20.0, W + 1.2, 23.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("falle_schatz"));
        steps.add(at(stage, 23.0, W + 3.8, 17.0, 18.0, W + 0.5, 25.5));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("falle_schatz_oben"));
        // 9. das Idol in der Hand: aus den eigenen Augen vor dem Altar, dann von vorn
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            player.getAbilities().invulnerable = true;
            player.onUpdateAbilities();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(TempleGear.GOLDEN_IDOL.get()));
            player.getInventory().setItem(1, new ItemStack(TempleGear.DART_WALL.get(), 8));
            player.getInventory().setItem(2, new ItemStack(TempleGear.TRAP_PLATE.get(), 6));
            player.getInventory().setItem(3, new ItemStack(TempleGear.BRITTLE_TILE.get(), 16));
            player.getInventory().setItem(4, new ItemStack(TempleGear.BOULDER_TRAP.get(), 2));
            player.getInventory().setItem(5, new ItemStack(TempleGear.PENDULUM.get(), 4));
            player.getInventory().setSelectedSlot(0);
            look(player, stage.origin.getX() + 17.5, stage.origin.getY() + W, stage.origin.getZ() + 20.5, stage.origin.getX() + 20.5,
                    stage.origin.getY() + W + 1.5, stage.origin.getZ() + 23.5);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.player.getInventory().setSelectedSlot(0);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(Step.waitTicks(30));
        steps.add(clearHud());
        steps.add(Step.screenshot("falle_hand"));
        steps.add(sync(level -> look(player(level), stage.origin.getX() + 16.5, stage.origin.getY() + W, stage.origin.getZ() + 24.5,
                stage.origin.getX() + 11.0, stage.origin.getY() + W + 1.6, stage.origin.getZ() + 24.5)));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("falle_hand_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(sync(level -> look(player(level), stage.origin.getX() + 15.5, stage.origin.getY() + W, stage.origin.getZ() + 19.5,
                stage.origin.getX() + 20.5, stage.origin.getY() + W + 1.0, stage.origin.getZ() + 23.5)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("falle_hand_hinten"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        // 10. das Idol wird genommen: die Nische öffnet sich, der Felsen bricht heraus
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.command("gamemode spectator"));
        steps.add(at(stage, 21.6, W + 2.6, 18.8, 15.5, W + 1.4, 30.0));
        steps.add(Step.waitTicks(20));
        steps.add(sync(level -> {
            BlockPos idol = stage.origin.offset(TrapTemple.IDOL);
            level.removeBlock(idol, false);
            TempleTraps.idolTaken(level, idol, null);
        }));
        steps.add(Step.until(() -> boulderZ(stage) < stage.origin.getZ() + 30.6, 400));
        steps.add(Step.screenshot("falle_felsen_nische"));
        // 11. im Fluchtgang: der Felsen rollt heran
        steps.add(at(stage, 15.0, W + 1.7, -5.0, 15.0, W + 1.3, 12.0));
        steps.add(Step.until(() -> boulderZ(stage) < stage.origin.getZ() + 9.0, 600));
        steps.add(Step.screenshot("falle_felsen"));
        steps.add(Step.until(() -> boulderZ(stage) < stage.origin.getZ() + 3.0, 300));
        steps.add(Step.screenshot("falle_felsen_nah"));
        // 12. der Ausgang: die Treppe hinauf ins Freie, das Fluchttor offen
        steps.add(at(stage, 15.0, 4.0, -26.5, 15.0, -2.0, -15.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("falle_ausgang"));
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    /** Eine Stelle mitten in einer Wüste (ringsum 80 Blöcke Wüste), y der erste freie Block über dem Sand. */
    private static BlockPos desert(ServerLevel level) {
        Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(h -> h.is(Biomes.DESERT), new BlockPos(0, 70, 0), 9000, 32, 64);
        if (found == null) {
            return FALLBACK;
        }
        BlockPos p = found.getFirst();
        BlockPos best = null;
        search:
        for (int r = 0; r <= 384; r += 64) {
            for (int dx = -r; dx <= r; dx += 64) {
                for (int dz = -r; dz <= r; dz += 64) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    BlockPos c = p.offset(dx, 0, dz);
                    boolean all = true;
                    for (int ox = -96; ox <= 96 && all; ox += 48) {
                        for (int oz = -96; oz <= 96 && all; oz += 48) {
                            all = level.getBiome(new BlockPos(c.getX() + ox, 70, c.getZ() + oz)).is(Biomes.DESERT);
                        }
                    }
                    if (all) {
                        best = c;
                        break search;
                    }
                }
            }
        }
        if (best == null) {
            best = p;
        }
        force(level, best, 80);
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, best.getX(), best.getZ());
        return new BlockPos(best.getX(), y, best.getZ());
    }

    private static void build(ServerLevel level, Stage stage) {
        BlockPos o = stage.origin;
        force(level, o, 80);
        if (o == FALLBACK) {
            for (int x = -96; x <= 96; x++) {
                for (int z = -96; z <= 96; z++) {
                    set(level, o, x, -1, z, Blocks.SAND.defaultBlockState());
                    for (int y = -4; y <= -2; y++) {
                        set(level, o, x, y, z, Blocks.SANDSTONE.defaultBlockState());
                    }
                }
            }
        }
        SitePiece piece = SiteSamples.trapTemple(o);
        BoundingBox box = SiteSamples.trapTempleBox(o);
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), box,
                ChunkPos.containing(o), o);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(o).inflate(90))) {
            mob.discard();
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Wo der rollende Felsen gerade ist (z; ohne Felsen weit im Süden). */
    private static double boulderZ(Stage stage) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getSingleplayerServer() == null) {
            return Double.MAX_VALUE;
        }
        ServerLevel level = minecraft.getSingleplayerServer().overworld();
        List<RollingBoulderEntity> list = level.getEntitiesOfClass(RollingBoulderEntity.class, new AABB(stage.origin).inflate(64));
        return list.isEmpty() ? Double.MAX_VALUE : list.getFirst().getZ();
    }

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    /** Stellt die Uhr dieser Welt (seit 26.x hat jede Welt ihre Uhren). */
    private static void clock(ServerLevel level, int ticks) {
        level.dimensionTypeRegistration().value().defaultClock().ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
    }

    /** Der Spieler bei ({@code x}, {@code y}, {@code z}), der Blick auf ({@code tx}, {@code ty}, {@code tz}). */
    private static void look(ServerPlayer player, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - (y + 1.62);
        double dz = tz - z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Falle: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }

    /** Hält die Chunks ringsum geladen. */
    private static void force(ServerLevel level, BlockPos at, int r) {
        for (int cx = (at.getX() - r) >> 4; cx <= (at.getX() + r) >> 4; cx++) {
            for (int cz = (at.getZ() - r) >> 4; cz <= (at.getZ() + r) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }
    }

    private static void set(ServerLevel level, BlockPos origin, int x, int y, int z, BlockState state) {
        level.setBlock(origin.offset(x, y, z), state, 2 | 16);
    }

    /** Kamera (Augenhöhe) am Punkt (dx, dy, dz) über dem Ursprung des Tempels, Blick auf (tx, ty, tz). */
    private static Step at(Stage stage, double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            BlockPos origin = stage.origin;
            Vec3 eye = new Vec3(origin.getX() + dx + 0.5, origin.getY() + dy, origin.getZ() + dz + 0.5);
            Vec3 look = new Vec3(origin.getX() + tx + 0.5, origin.getY() + ty, origin.getZ() + tz + 0.5).subtract(eye);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw,
                    pitch));
        });
    }
}
