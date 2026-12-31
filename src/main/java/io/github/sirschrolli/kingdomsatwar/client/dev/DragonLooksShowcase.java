package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Vorführung der Drachen von 2.0: jede Art ausgewachsen in ihrer Gegend, dazu alle Altersstufen nebeneinander und am Hang. */
final class DragonLooksShowcase {
    private DragonLooksShowcase() {}

    private static Block[] ground(DragonType type) {
        return switch (type) {
            case FIRE -> new Block[] {Blocks.BLACKSTONE, Blocks.BASALT, Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE};
            case ICE -> new Block[] {Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.SNOW_BLOCK};
            case LIGHTNING -> new Block[] {Blocks.DEEPSLATE, Blocks.TUFF, Blocks.COBBLED_DEEPSLATE, Blocks.STONE};
            case NATURE -> new Block[] {Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK, Blocks.GRASS_BLOCK, Blocks.PODZOL};
            case EARTH -> new Block[] {Blocks.STONE, Blocks.ANDESITE, Blocks.COARSE_DIRT, Blocks.GRAVEL};
            case WATER -> new Block[] {Blocks.SAND, Blocks.SAND, Blocks.PRISMARINE, Blocks.GRAVEL};
        };
    }

    private static void floor(ServerLevel level, Stage stage, Block[] blocks, int wide, boolean hills) {
        for (int x = -wide; x <= wide; x++) {
            for (int z = -wide; z <= wide; z++) {
                double r = Math.sqrt(x * x + z * z);
                int rise = !hills || r < 9 ? 0 : (int) Math.max(0, (r - 9) * 0.35 + 1.6 * Math.sin(x * 0.37 + z * 0.11) + 1.2 * Math.cos(z * 0.31 - x * 0.17));
                int pick = Math.floorMod((x * 73856093) ^ (z * 19349663) ^ (x * z * 83492791) >> 3, 7);
                Block block = blocks[pick < 3 ? 0 : pick < 5 ? 1 : pick < 6 ? 3 : r > 5 ? 2 : 0];
                for (int y = -1; y < rise; y++) {
                    level.setBlock(new BlockPos(OX + x, stage.y + y, OZ + z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    static DragonEntity put(ServerLevel level, Stage stage, DragonType type, DragonStage age, double x, double y, double z, float yaw) {
        DragonEntity d = ModEntities.DRAGONS.get(type).get().create(level, EntitySpawnReason.COMMAND);
        d.setNoAi(true);
        d.setPersistenceRequired();
        d.applyStage(age, false);
        RulerShowcase.place(level, d, new Vec3(OX + x, stage.y + y, OZ + z), yaw, true);
        return d;
    }

    static void kinds(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (DragonType type : DragonType.values()) {
            String id = type.id();
            if (!Step.wanted("drache_" + id)) {
                continue;
            }
            DragonEntity[] who = {null};
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(type), 26, true);
                who[0] = put(level, stage, type, DragonStage.ADULT, 0.0, 0.0, 0.0, 0.0f);
            }));
            steps.add(RulerShowcase.at(stage, 6.5, 3.0, 8.5, 0.0, 2.7, 1.2));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("drache_" + id));
            steps.add(RulerShowcase.at(stage, 11.5, 3.4, -0.5, 0.0, 2.2, -0.5));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("drache_" + id + "_seite"));
            steps.add(RulerShowcase.at(stage, 3.0, 4.6, 7.2, 0.3, 4.2, 3.6));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("drache_" + id + "_kopf"));
            steps.add(RulerShowcase.at(stage, 7.5, 5.0, 10.5, 0.0, 3.4, 0.5));
            steps.add(Step.server(level -> who[0].roar()));
            steps.add(Step.waitTicks(26));
            steps.add(Step.screenshot("drache_" + id + "_bruellt"));
            steps.add(Step.waitTicks(40));
        }
    }

    static void ages(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (DragonType type : DragonType.values()) {
            if (!Step.wanted("drache_alter_" + type.id())) {
                continue;
            }
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(type), 26, false);
                double[] at = {-10.0, -7.4, -3.6, 1.8, 9.4};
                for (DragonStage age : DragonStage.values()) {
                    put(level, stage, type, age, at[age.ordinal()], 0.0, 0.0, -38.0f);
                }
            }));
            steps.add(RulerShowcase.at(stage, -1.0, 4.4, 17.0, 0.0, 2.2, 0.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("drache_alter_" + type.id()));
            steps.add(RulerShowcase.at(stage, -8.6, 1.3, 3.2, -9.0, 0.6, 0.0));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("drache_junge_" + type.id()));
        }
    }

    /** Auf Stufen und am Hang: Jeder Fuß steht auf seinem Block. */
    static void slopes(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            floor(level, stage, ground(DragonType.EARTH), 24, false);
            for (int x = -12; x <= 12; x++) {
                for (int z = -10; z <= 10; z++) {
                    int rise = x < 0 ? Math.max(0, z + 4) / 2 : (x > 4 ? (z + 20) % 3 : 0);
                    for (int y = 0; y < Math.min(rise, 5); y++) {
                        level.setBlock(new BlockPos(OX + x, stage.y + y, OZ + z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            put(level, stage, DragonType.ICE, DragonStage.ADULT, -6.0, 2.0, 0.0, 0.0f);
            put(level, stage, DragonType.FIRE, DragonStage.ADULT, 7.5, 2.0, 0.0, 20.0f);
        }));
        steps.add(RulerShowcase.at(stage, 1.0, 5.0, 14.0, 0.5, 2.6, 0.0));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("drache_hang"));
        steps.add(RulerShowcase.at(stage, -16.0, 4.0, 1.0, -6.0, 3.0, 0.0));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("drache_hang_seite"));
    }
}
