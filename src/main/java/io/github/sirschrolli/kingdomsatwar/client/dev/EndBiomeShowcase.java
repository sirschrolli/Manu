package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.datafixers.util.Pair;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.end.EndRealms;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Die End-Biome ({@code endbiomes}, 2.0): Im echten Ende sucht die Vorführung je Biom eine Stelle mitten im Gebiet (über
 * Land, ringsum dasselbe Biom) und fotografiert sie von zwei Seiten – erhöht im Überblick und näher auf Augenhöhe.
 */
final class EndBiomeShowcase {
    private EndBiomeShowcase() {}

    private static boolean land(ChunkGenerator generator, ServerLevel end, RandomState random, int x, int z) {
        return generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, end, random) > 45;
    }

    /** Eine Stelle mitten im Biom: von der nächsten Fundstelle aus die Umgebung absuchen, wo ringsum Land desselben Bioms ist. */
    private static BlockPos center(ServerLevel end, ResourceKey<Biome> key, BlockPos found) {
        ChunkGenerator generator = end.getChunkSource().getGenerator();
        RandomState random = end.getChunkSource().randomState();
        BiomeResolver resolver = generator.getBiomeSource().createUncachedResolver(random);
        BlockPos best = found;
        int bestScore = -1;
        for (int gx = -8; gx <= 8; gx++) {
            for (int gz = -8; gz <= 8; gz++) {
                int x = found.getX() + gx * 16;
                int z = found.getZ() + gz * 16;
                int score = 0;
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        int sx = x + dx * 12;
                        int sz = z + dz * 12;
                        Holder<Biome> biome = resolver.getNoiseBiome(QuartPos.fromBlock(sx), QuartPos.fromBlock(64), QuartPos.fromBlock(sz));
                        if (biome.is(key) && land(generator, end, random, sx, sz)) {
                            score++;
                        }
                    }
                }
                if (score > bestScore) {
                    bestScore = score;
                    best = new BlockPos(x, 64, z);
                }
            }
        }
        return best;
    }

    static void endBiomes(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(10)));
        steps.add(Step.command("gamemode spectator"));
        for (ResourceKey<Biome> key : EndRealms.ALL) {
            List<double[]> views = new ArrayList<>();
            int[] state = {0};
            steps.add(Step.server(any -> {
                ServerLevel end = any.getServer().getLevel(Level.END);
                long started = System.currentTimeMillis();
                Pair<BlockPos, Holder<Biome>> found = end.findClosestBiome3d(h -> h.is(key), new BlockPos(1600, 64, 300), 12_000, 64, 64);
                if (found == null) {
                    KingdomsAtWar.LOGGER.info("[Showcase] Biom {} nicht gefunden", key.identifier());
                    state[0] = -1;
                    return;
                }
                BlockPos c = center(end, key, found.getFirst());
                for (int cx = (c.getX() >> 4) - 3; cx <= (c.getX() >> 4) + 3; cx++) {
                    for (int cz = (c.getZ() >> 4) - 3; cz <= (c.getZ() >> 4) + 3; cz++) {
                        end.getChunk(cx, cz, ChunkStatus.FULL, true);
                    }
                }
                int ground = end.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
                // Überblick von Südwesten (erhöht), dann näher von Nordosten auf Augenhöhe
                views.add(new double[] {c.getX() - 17.5, ground + 13.0, c.getZ() + 17.5, c.getX(), ground + 2.0, c.getZ()});
                views.add(new double[] {c.getX() + 9.5, ground + 3.5, c.getZ() - 9.5, c.getX() - 4, ground + 3.0, c.getZ() + 4});
                KingdomsAtWar.LOGGER.info("[Showcase] Biom {} bei {} (Boden {}), {} ms", key.identifier(), c, ground, System.currentTimeMillis() - started);
                state[0] = 1;
            }));
            steps.add(Step.until(() -> state[0] != 0, 12_000));
            for (int n = 0; n < 2; n++) {
                int slot = n;
                steps.add(Step.once(minecraft -> {
                    if (slot < views.size()) {
                        double[] v = views.get(slot);
                        double lx = v[3] - v[0];
                        double ly = v[4] - (v[1] + 1.62);
                        double lz = v[5] - v[2];
                        float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
                        float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
                        minecraft.player.connection.sendCommand(String.format(Locale.ROOT,
                                "execute in minecraft:the_end run tp @s %.2f %.2f %.2f %.1f %.1f", v[0], v[1], v[2], yaw, pitch));
                    }
                }));
                steps.add((minecraft, ticks) -> slot >= views.size() || ticks > (slot == 0 ? 200 : 60));
                steps.add((minecraft, ticks) -> slot >= views.size() || Step.waitForChunks(1500).run(minecraft, ticks));
                Step shot = Step.screenshot("endbiome_" + key.identifier().getPath() + "_" + n);
                steps.add((minecraft, ticks) -> slot >= views.size() || shot.run(minecraft, ticks));
            }
        }
    }
}
