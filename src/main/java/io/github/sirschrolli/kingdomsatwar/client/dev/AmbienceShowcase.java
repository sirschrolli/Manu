package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;

/**
 * Nur zur Prüfung der Umgebungsklänge: der Spieler steht nacheinander in mehreren eigenen Biomen, je eine Weile am Tag und
 * in der Nacht. Mit {@code ALSOFT_CONF} (Ausgabe in eine WAV-Datei) lässt sich so aufnehmen, was das Spiel wirklich spielt;
 * die Zeitmarken stehen im Log ("[Ambience]").
 */
final class AmbienceShowcase {
    private AmbienceShowcase() {}

    static void listen(Deque<Step> steps, String only) {
        List<String> biomes = only.isEmpty()
                ? List.of("primeval_forest", "royal_meadows", "mist_moor", "storm_coast", "frost_peaks", "ash_fields")
                : List.of(only.split("\\+"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0);
            minecraft.options.getSoundSourceOptionInstance(SoundSource.AMBIENT).set(1.0);
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(1.0);
        }));
        int i = 0;
        for (String biome : biomes) {
            int x = 40000 + i * 600;
            steps.add(Showcase.tp(x + 0.5, 2, 0.5, 0, 0));
            steps.add(Step.waitTicks(10));
            steps.add(Step.waitForChunks(400));
            steps.add(Step.server(level -> {
                int g = Showcase.ground;
                Showcase.fill(level, new BlockPos(x - 6, g - 1, -6), new BlockPos(x + 6, g - 1, 6), Blocks.GRASS_BLOCK.defaultBlockState());
                Showcase.fill(level, new BlockPos(x - 6, g, -6), new BlockPos(x + 6, g + 8, 6), Blocks.AIR.defaultBlockState());
            }));
            steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format("fillbiome %d %d %d %d %d %d kingdomsatwar:%s",
                    x - 12, Showcase.ground - 8, -12, x + 12, Showcase.ground + 20, 12, biome))));
            steps.add(Step.waitTicks(40));
            steps.add(Step.command("time set 6000"));
            steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Ambience] {} Tag {} – Biom am Spieler {}", biome, System.currentTimeMillis(),
                    minecraft.level.getBiome(minecraft.player.blockPosition()).unwrapKey().orElse(null))));
            steps.add(Step.waitTicks(320));
            steps.add(Step.command("time set 18000"));
            steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Ambience] {} Nacht {}", biome, System.currentTimeMillis())));
            steps.add(Step.waitTicks(320));
            i++;
        }
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Ambience] Ende {}", System.currentTimeMillis())));
    }

    /**
     * Dach oder Himmel (seit 1.0 Beta 11, {@code klang11}; mit {@code -Dkingdomsatwar.ambienceDebug=true}): im Urwald nacheinander
     * auf der Wiese, unter einem Baum, in einem Haus mit Fenstern und offener Tür und in einer Höhle unter der Erde – je eine halbe
     * Minute. Das Log nennt, ob die Mod dort ein Dach erkennt, wie sehr sie „draußen“ annimmt, und woher jeder Einzelklang kommt
     * (über oder neben den Augen).
     */
    static void roofs(Deque<Step> steps) {
        int x = 46000;
        steps.add(Step.once(minecraft -> {
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0);
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(1.0);
        }));
        steps.add(Step.command("gamemode creative"));
        steps.add(Showcase.tp(x + 0.5, 2, 0.5, 0, 0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.server(level -> {
            int g = Showcase.ground;
            Showcase.fill(level, new BlockPos(x - 20, g - 14, -12), new BlockPos(x + 20, g - 1, 12), Blocks.STONE.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 20, g - 1, -12), new BlockPos(x + 20, g - 1, 12), Blocks.GRASS_BLOCK.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 20, g, -12), new BlockPos(x + 20, g + 12, 12), Blocks.AIR.defaultBlockState());
            // ein Baum: Stamm und eine breite Krone aus Laub
            Showcase.fill(level, new BlockPos(x - 10, g, 0), new BlockPos(x - 10, g + 4, 0), Blocks.OAK_LOG.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 13, g + 4, -3), new BlockPos(x - 7, g + 6, 3), Blocks.OAK_LEAVES.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
            // ein Haus: Steinwände, ein Dach aus Brettern, zwei Fenster und eine offene Tür
            Showcase.fill(level, new BlockPos(x + 6, g, -3), new BlockPos(x + 12, g + 3, 3), Blocks.STONE_BRICKS.defaultBlockState());
            Showcase.fill(level, new BlockPos(x + 7, g, -2), new BlockPos(x + 11, g + 3, 2), Blocks.AIR.defaultBlockState());
            Showcase.fill(level, new BlockPos(x + 6, g + 4, -3), new BlockPos(x + 12, g + 4, 3), Blocks.OAK_PLANKS.defaultBlockState());
            Showcase.fill(level, new BlockPos(x + 6, g, 0), new BlockPos(x + 6, g + 1, 0), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x + 9, g + 1, -3), Blocks.GLASS_PANE.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x + 9, g + 1, 3), Blocks.AIR.defaultBlockState());
            // eine Höhle zehn Blöcke unter der Wiese
            Showcase.fill(level, new BlockPos(x - 3, g - 12, -3), new BlockPos(x + 3, g - 9, 3), Blocks.AIR.defaultBlockState());
        }));
        steps.add(Step.once(minecraft -> minecraft.player.connection.sendCommand(String.format("fillbiome %d %d %d %d %d %d kingdomsatwar:primeval_forest",
                x - 24, Showcase.ground - 16, -16, x + 24, Showcase.ground + 20, 16))));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.waitTicks(40));
        String[] names = {"Wiese", "unter dem Baum", "im Haus", "in der Höhle"};
        double[][] places = {{x + 0.5, 0, 6.5}, {x - 9.5, 0, 1.5}, {x + 9.5, 0, 0.5}, {x + 0.5, -12, 0.5}};
        for (int i = 0; i < places.length; i++) {
            String name = names[i];
            steps.add(Showcase.tp(places[i][0], places[i][1], places[i][2], 0, 0));
            steps.add(Step.waitTicks(80));
            steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Ambience] Ort {}: unter Dach {}, draußen {}", name,
                    io.github.sirschrolli.kingdomsatwar.client.ambience.BiomeAmbience.roofed(),
                    String.format(java.util.Locale.ROOT, "%.2f", io.github.sirschrolli.kingdomsatwar.client.ambience.BiomeAmbience.outdoor()))));
            steps.add(Step.waitTicks(600));
        }
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Ambience] Ende")));
    }
}
