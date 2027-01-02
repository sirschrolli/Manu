package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code tiefer_kerker}, seit 3.1.2): der Tiefe Kerker in der flachen Testwelt – der Hungerturm auf einer Lichtung, der
 * Blick die Wendeltreppe hinab, dann Ebene um Ebene: die Wachstube, ein Zellengang, die Mannschaftsstube; das Verlies mit seinem
 * Zellengang (darin eine Falle) und der Zisterne; die Folterkammer, die Gebeinkammer, die Kammer der Spinnen; die Halle der Ketten
 * mit den Lavarinnen und den Trollen, die Schatzkammer. Zuletzt der Name der Ebene groß im Bild, wenn man sie betritt.
 */
final class DeepDungeonShowcase {
    private static final int OX = 0;
    private static final int OZ = 1500;

    private DeepDungeonShowcase() {}

    private static final class Stage {
        BlockPos origin;
        boolean ready;
    }

    static void dungeon(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_wardens false", "gamerule spawner_blocks_enabled false",
                "difficulty normal", "gamerule advance_time false", "time set 3000", "weather clear", "gamemode spectator",
                "gamerule max_block_modifications 4000000"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> build(level, stage)));
        steps.add(Step.until(() -> stage.ready, 6000));

        // der Hungerturm auf seiner Lichtung (von Südwesten, rechts der Galgen)
        steps.add(at(stage, -3.0, 2.4, 12.5, -1.6, 3.8, 0.0));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kerker_turm"));
        // im Turm: die Brüstung um das Loch, die Wendeltreppe hinab
        steps.add(at(stage, 0.0, 1.7, 2.7, 0.0, -4.0, -0.4));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kerker_treppe"));
        int f0 = SiteSamples.deepDungeonFloor(0);
        int f1 = SiteSamples.deepDungeonFloor(1);
        int f2 = SiteSamples.deepDungeonFloor(2);
        int f3 = SiteSamples.deepDungeonFloor(3);
        // erste Ebene: die Wachstube, der westliche Zellengang, die Mannschaftsstube
        steps.add(at(stage, 4.5, f0 + 3.4, -4.5, -2.5, f0, 2.5));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("kerker_wachstube"));
        steps.add(at(stage, -5.0, f0 + 1.6, 0.0, -13.0, f0 + 0.8, 0.0));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("kerker_zellen"));
        steps.add(at(stage, 7.5, f0 + 2.8, 4.5, 12.5, f0 + 0.5, -3.0));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("kerker_mannschaft"));
        // zweite Ebene: der lange Zellengang (die Falle zwischen den Zellen), die Zisterne
        steps.add(at(stage, -4.5, f1 + 1.6, -8.0, 9.0, f1 + 0.8, -8.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("kerker_verlies"));
        steps.add(at(stage, 2.5, f1 + 1.5, -7.3, 6.0, f1 + 0.9, -8.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kerker_falle"));
        steps.add(at(stage, 0.0, f1 + 3.6, -1.0, -2.0, f1, 6.0));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("kerker_zisterne"));
        // dritte Ebene: die Folterkammer, die Gebeinkammer, die Kammer der Spinnen
        steps.add(at(stage, 4.6, f2 + 3.2, 4.6, -2.5, f2 + 0.5, -2.5));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("kerker_folterkammer"));
        steps.add(at(stage, 0.0, f2 + 2.4, -6.6, 0.0, f2 + 0.8, -12.5));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("kerker_gebeine"));
        steps.add(at(stage, 6.0, f2 + 1.6, 0.0, 11.5, f2 + 0.6, -3.5));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("kerker_spinnen"));
        // die tiefste Ebene: die Halle der Ketten mit den Lavarinnen und den Trollen, die Schatzkammer
        steps.add(at(stage, -8.6, f3 + 3.6, -0.4, 8.0, f3 + 1.0, 2.5));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("kerker_halle"));
        steps.add(at(stage, 7.6, f3 + 2.4, 7.4, 10.5, f3 + 1.0, 12.0));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("kerker_schatz"));

        // der Name der Ebene groß im Bild: als Spieler die Treppe hinab in das Verlies
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.getAbilities().invulnerable = true;
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }));
        steps.add(tp(stage, -9.5, f1, -9.5, -90.0f, 6.0f));
        steps.add(Step.waitTicks(140));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(Step.waitTicks(5));
        // (hier nur nachgebaut, ohne Bauwerk in der Welt: die Meldung kommt daher von Hand)
        steps.add(Step.server(level -> io.github.sirschrolli.kingdomsatwar.worldgen.site.DeepDungeonWatch.announce(
                level.getServer().getPlayerList().getPlayers().getFirst(), 1)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("kerker_titel"));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(10));
        steps.add(Step.quit());
    }

    /**
     * Baut eine Lichtung im Wald (Gras statt des Bodens der flachen Testwelt, Biom Wald), darauf den Hungerturm, darunter den Kerker.
     */
    private static void build(ServerLevel level, Stage stage) {
        long started = System.currentTimeMillis();
        stage.origin = new BlockPos(OX, Showcase.ground, OZ);
        BlockPos o = stage.origin;
        int r = 72;
        for (int cx = (o.getX() - r) >> 4; cx <= (o.getX() + r) >> 4; cx++) {
            for (int cz = (o.getZ() - r) >> 4; cz <= (o.getZ() + r) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                level.setBlock(p.set(o.getX() + x, o.getY() - 1, o.getZ() + z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS | 16);
                for (int y = 2; y <= 4; y++) {
                    level.setBlock(p.set(o.getX() + x, o.getY() - y, o.getZ() + z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS | 16);
                }
            }
        }
        var biome = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME)
                .getOrThrow(net.minecraft.world.level.biome.Biomes.FOREST);
        net.minecraft.server.commands.FillBiomeCommand.fill(level, o.offset(-r, -50, -r), o.offset(r, 30, r), biome);
        int e = SiteSamples.DEEP_DUNGEON_EDGE + 4;
        BoundingBox all = BoundingBox.fromCorners(o.offset(-e, SiteSamples.deepDungeonFloor(SiteSamples.DEEP_DUNGEON_LEVELS - 1) - 6, -e),
                o.offset(e, 16, e));
        SitePiece piece = SiteSamples.deepDungeon(o);
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), all, ChunkPos.containing(o), o);
        // ein lichter Wald ringsum (nicht vor der Tür im Süden)
        var features = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.FEATURE);
        var random = net.minecraft.util.RandomSource.create(3112L);
        int trees = 0;
        for (int gx = -r + 4; gx <= r - 4; gx += 7) {
            for (int gz = -r + 4; gz <= r - 4; gz += 7) {
                int x = gx + random.nextInt(5) - 2;
                int z = gz + random.nextInt(5) - 2;
                double d = Math.sqrt(x * x + z * z);
                if (d < 14.0 || Math.abs(x) < 7 && z > 3 || d < 26.0 && random.nextInt(3) != 0) {
                    continue;
                }
                var tree = random.nextInt(4) == 0 ? net.minecraft.data.worldgen.features.TreeFeatures.BIRCH
                        : net.minecraft.data.worldgen.features.TreeFeatures.OAK;
                if (features.getOrThrow(tree).value().place(level, level.getChunkSource().getGenerator(), random, o.offset(x, 0, z))) {
                    trees++;
                }
            }
        }
        for (int k = 0; k < 2000; k++) {
            int x = random.nextInt(2 * r - 4) - r + 2;
            int z = random.nextInt(2 * r - 4) - r + 2;
            if (Math.abs(x) <= 4 && Math.abs(z) <= 4) {
                continue;
            }
            BlockPos at = o.offset(x, 0, z);
            if (!level.getBlockState(at).isAir() || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)) {
                continue;
            }
            int roll = random.nextInt(10);
            BlockState plant = roll < 7 ? Blocks.SHORT_GRASS.defaultBlockState() : roll < 8 ? Blocks.FERN.defaultBlockState()
                    : roll < 9 ? Blocks.DANDELION.defaultBlockState() : Blocks.POPPY.defaultBlockState();
            level.setBlock(at, plant, Block.UPDATE_CLIENTS);
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Tiefer Kerker bei {}: {} Bäume, {} ms", o, trees, System.currentTimeMillis() - started);
        stage.ready = true;
    }

    /** Ein Punkt des Kerkers (Mitte des Turms bei 0, 0, 0; im Turm steht man auf y = 0; die Tür liegt bei +z) in Weltkoordinaten. */
    private static Vec3 local(Stage stage, double x, double y, double z) {
        return new Vec3(stage.origin.getX() + x + 0.5, stage.origin.getY() + y, stage.origin.getZ() + z + 0.5);
    }

    /** Der Spieler selbst an den Punkt (x, y, z), mit Blick (Grad). */
    private static Step tp(Stage stage, double x, double y, double z, float yaw, float pitch) {
        return Step.once(minecraft -> {
            if (stage.origin == null) {
                return;
            }
            Vec3 p = local(stage, x, y, z);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", p.x, p.y, p.z, yaw, pitch));
        });
    }

    /** Kamera am Punkt (dx, dy, dz) des Kerkers (Augenhöhe), Blick auf (tx, ty, tz). */
    private static Step at(Stage stage, double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            if (stage.origin == null) {
                return;
            }
            Vec3 eye = local(stage, dx, dy, dz);
            Vec3 target = local(stage, tx, ty, tz);
            Vec3 look = target.subtract(eye);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw,
                    pitch));
        });
    }
}
