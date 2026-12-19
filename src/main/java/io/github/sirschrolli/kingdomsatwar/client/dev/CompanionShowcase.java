package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Die zähmbaren Begleiter ({@code begleiter}, 2.0): Glutsalamander, Pilzling und Schneeleopard – je einer, der dem Herrn
 * folgt, und einer, der auf Befehl sitzt (der Salamander sonnt sich dabei flach, der Pilzling duckt sich unter seinen Hut).
 */
final class CompanionShowcase {
    private CompanionShowcase() {}

    private static final UUID OWNER = UUID.fromString("6f1a3c2e-9a43-4b1e-8d55-2a4c1f0e7b12");
    private static final int OZ = 5300;

    private static void tame(TamableAnimal animal, boolean sit) {
        animal.setOwnerReference(EntityReference.of(OWNER));
        animal.setTame(true, true);
        if (sit) {
            animal.setOrderedToSit(true);
            animal.setInSittingPose(true);
        }
    }

    static void companions(Deque<Step> steps) {
        steps.add(Step.server(level -> {
            int ground = Showcase.ground;
            Showcase.fill(level, new BlockPos(-12, ground - 1, OZ - 10), new BlockPos(12, ground - 1, OZ + 10), Blocks.GRASS_BLOCK.defaultBlockState());
            Showcase.fill(level, new BlockPos(-12, ground, OZ - 10), new BlockPos(12, ground + 8, OZ + 10), Blocks.AIR.defaultBlockState());
            decorate(level, ground);
            Showcase.spawnCreature(level, BiomeBeasts.EMBER_SALAMANDER.get(), -4, OZ, 25, m -> tame(m, false));
            Showcase.spawnCreature(level, BiomeBeasts.EMBER_SALAMANDER.get(), -2, OZ - 2, -20, m -> tame(m, true));
            Showcase.spawnCreature(level, ModEntities.MUSHROOMLING.get(), 0, OZ + 1, 0, m -> tame(m, false));
            Showcase.spawnCreature(level, ModEntities.MUSHROOMLING.get(), 1, OZ - 2, 30, m -> tame(m, true));
            Showcase.spawnCreature(level, BiomeBeasts.SNOW_LEOPARD.get(), 4, OZ, -30, m -> tame(m, false));
        }));
        steps.add(Showcase.tp(0.5, 1.9 - 1.62, OZ + 7.5, 180, 14));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("companions_all"));
        // näher: der Salamander und der Pilzling
        steps.add(Showcase.tp(-1.5, 1.15 - 1.62, OZ + 3.2, 180, 18));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("companions_close"));
    }

    /** Ein wenig Wiese: Gras, Blumen, ein Pilz am Rand und ein Baumstumpf. */
    private static void decorate(ServerLevel level, int ground) {
        BlockState[] flora = {Blocks.SHORT_GRASS.defaultBlockState(), Blocks.FERN.defaultBlockState(), Blocks.POPPY.defaultBlockState(),
                Blocks.DANDELION.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState()};
        for (int x = -12; x <= 12; x++) {
            for (int z = OZ - 10; z <= OZ + 10; z++) {
                long h = (x * 341873128712L + z * 132897987541L) ^ 0x5DEECE66DL;
                int n = (int) ((h >>> 16) & 0xFF);
                boolean stage = Math.abs(x) <= 6 && z >= OZ - 4 && z <= OZ + 3;
                if (stage || n > 70) {
                    continue;
                }
                level.setBlock(new BlockPos(x, ground, z), flora[n % flora.length], 2);
            }
        }
        level.setBlock(new BlockPos(-7, ground, OZ - 5), Blocks.OAK_LOG.defaultBlockState(), 2);
        level.setBlock(new BlockPos(-7, ground + 1, OZ - 5), Blocks.MOSS_CARPET.defaultBlockState(), 2);
        level.setBlock(new BlockPos(6, ground, OZ - 6), Blocks.RED_MUSHROOM_BLOCK.defaultBlockState(), 2);
    }
}
