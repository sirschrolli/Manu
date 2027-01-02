package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.item.BlueprintItem;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.Deque;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Vorführung „Siedlungsrand“ (1.1.1, {@code grenzland_bauplan}): eine Siedlung in welligem Land, in der Hand der Bauplan eines Hauses – der Rand vor einem, ein Haus, das
 * hineinpasst, eins, das hinausragt, der ganze Kreis von oben und alles noch einmal bei Nacht.
 */
final class TownEdgeShowcase {
    /** 0..2 Banner, 3 bereit, 4/5 Richtung vom Banner zum schönsten Stück des Rands, 6 Reichweite. */
    private static final double[] AT = new double[7];

    private TownEdgeShowcase() {}

    private static int floor(ServerLevel level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
    }

    static void edge(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(TownEdgeShowcase::settle));
        steps.add(Step.until(() -> AT[3] != 0, 6000));
        // er bleibt in der Luft stehen, wo er hingestellt wird, und zeigt weiter als fünf Blöcke
        steps.add(Step.command("attribute @s minecraft:gravity base set 0"));
        steps.add(Step.command("attribute @s minecraft:block_interaction_range base set 64"));
        // (erst muss das Land auch beim Zuschauer angekommen sein)
        steps.add(Step.once(minecraft -> BordersShowcase.look(minecraft, AT[0] + 0.5, AT[1] + 20.0, AT[2] + 0.5, AT[0] + 10.0, AT[1], AT[2] + 10.0)));
        steps.add(Step.waitTicks(200));
        steps.add(Step.waitForChunks(3000));
        steps.add(Step.once(minecraft -> ShowcaseRunner.bareHud = true));
        steps.add(Step.hud(true));
        // vom Boden aus, zehn Blöcke vor dem Rand: So sieht man ihn beim Umhergehen
        shot(steps, "rand_nah", -10.0, 1.62, 3.0, 4.0, 0.8, -3.0);
        // von etwas weiter oben: ein Haus, das gerade noch hineinpasst, und eins, das hinausragt
        shot(steps, "rand_haus_passt", -34.0, 13.0, 0.0, -15.0, 0.0, 0.0);
        shot(steps, "rand_haus_ragt", -30.0, 13.0, 0.0, -6.0, 0.0, 0.0);
        // der ganze Kreis
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.once(minecraft -> BordersShowcase.look(minecraft, AT[0] + 0.5 - AT[4] * 62.0, AT[1] + 44.0, AT[2] + 0.5 - AT[5] * 62.0, AT[0] + 0.5, AT[1] - 6.0, AT[2] + 0.5)));
        steps.add(Step.waitTicks(50));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("rand_oben"));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        // bei Nacht
        steps.add(Step.command("time set 18000"));
        shot(steps, "rand_nacht", -12.0, 3.0, 2.0, 6.0, 0.6, -4.0);
        steps.add(Step.once(minecraft -> ShowcaseRunner.bareHud = false));
        steps.add(Step.hud(false));
    }

    /** Die Kamera {@code from} Blöcke vom Rand (nach außen gezählt), {@code up} über dem Boden, {@code side} daneben; sie blickt auf die Stelle bei {@code to}. */
    private static void shot(Deque<Step> steps, String name, double from, double up, double side, double to, double lift, double aside) {
        double[] eye = new double[7];
        steps.add(Step.server(level -> {
            double r = AT[6] + 0.5;
            double ex = AT[0] + 0.5 + AT[4] * (r + from) - AT[5] * side;
            double ez = AT[2] + 0.5 + AT[5] * (r + from) + AT[4] * side;
            double tx = AT[0] + 0.5 + AT[4] * (r + to) - AT[5] * aside;
            double tz = AT[2] + 0.5 + AT[5] * (r + to) + AT[4] * aside;
            eye[0] = ex;
            eye[1] = floor(level, ex, ez) + up;
            eye[2] = ez;
            eye[3] = tx;
            eye[4] = floor(level, tx, tz) + lift;
            eye[5] = tz;
            eye[6] = 1;
        }));
        steps.add(Step.until(() -> eye[6] != 0, 400));
        steps.add(Step.once(minecraft -> BordersShowcase.look(minecraft, eye[0], eye[1], eye[2], eye[3], eye[4], eye[5])));
        steps.add(Step.waitTicks(50));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot(name));
    }

    /** Sucht welliges, offenes Land, gründet dort die Siedlung und wählt das Stück des Rands, an dem kaum Bäume stehen. */
    private static void settle(ServerLevel level) {
        BiomeResolver biomes = level.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(level.getChunkSource().randomState());
        int bx = 0;
        int bz = 0;
        double best = Double.MAX_VALUE;
        for (int r = 100, tried = 0; r <= 4000 && tried < 14; r += 90) {
            for (int a = 0; a < 20 && tried < 14; a++) {
                int x = (int) Math.round(Math.cos(a * Math.PI / 10) * r);
                int z = (int) Math.round(Math.sin(a * Math.PI / 10) * r);
                if (!BordersShowcase.open(level, biomes, x, z) || !BordersShowcase.open(level, biomes, x - 40, z) || !BordersShowcase.open(level, biomes, x + 40, z)
                        || !BordersShowcase.open(level, biomes, x, z - 40) || !BordersShowcase.open(level, biomes, x, z + 40)) {
                    continue;
                }
                int[] land = BordersShowcase.terrain(level, x, z, 40, 10);
                int relief = land[2] - land[1];
                if (land[0] > 4 || relief < 4 || relief > 18) {
                    continue;
                }
                tried++;
                double score = BordersShowcase.leafy(level, x, z, 40, 4) + Math.abs(relief - 9) * 0.02;
                if (score < best) {
                    best = score;
                    bx = x;
                    bz = z;
                }
            }
        }
        BordersShowcase.load(level, bx, bz, 110);
        BlockPos banner = new BlockPos(bx, floor(level, bx, bz), bz);
        ServerPlayer player = BordersShowcase.player(level);
        var lower = ModBlocks.TOWN_BANNER.get().defaultBlockState();
        level.setBlock(banner, lower, Block.UPDATE_ALL);
        level.setBlock(banner.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        TownManager.FoundResult result = TownManager.placeBanner(player, level, banner);
        Town town = Towns.of(level.getServer()).byOwner(player.getUUID());
        if (town == null) {
            KingdomsAtWar.LOGGER.error("[Showcase] Siedlungsrand: keine Siedlung ({})", result);
            AT[3] = -1;
            return;
        }
        double free = Double.MAX_VALUE;
        for (int a = 0; a < 48; a++) {
            double dx = Math.cos(a * Math.PI / 24);
            double dz = Math.sin(a * Math.PI / 24);
            int leaves = 0;
            int lo = Integer.MAX_VALUE;
            int hi = Integer.MIN_VALUE;
            for (int along = -36; along <= 8; along += 2) {
                for (int side = -14; side <= 14; side += 2) {
                    int x = (int) Math.floor(bx + 0.5 + dx * (town.radius() + along) - dz * side);
                    int z = (int) Math.floor(bz + 0.5 + dz * (town.radius() + along) + dx * side);
                    int ground = floor(level, x, z);
                    lo = Math.min(lo, ground);
                    hi = Math.max(hi, ground);
                    if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) > ground) {
                        leaves++;
                    }
                }
            }
            double cost = leaves + Math.max(0, hi - lo - 6) * 3.0 + Math.max(0, 3 - (hi - lo)) * 4.0;
            if (cost < free) {
                free = cost;
                AT[4] = dx;
                AT[5] = dz;
            }
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, BlueprintItem.of(BuildingType.HOUSE, BuildingType.HOUSE.firstOffered()));
        AT[0] = banner.getX();
        AT[1] = banner.getY();
        AT[2] = banner.getZ();
        AT[6] = town.radius();
        AT[3] = 1;
        KingdomsAtWar.LOGGER.info("[Showcase] Siedlungsrand: {} bei {}, Reichweite {}, Richtung {}/{} (Hindernisse {})", town.name(), banner, town.radius(), AT[4], AT[5], free);
    }
}
