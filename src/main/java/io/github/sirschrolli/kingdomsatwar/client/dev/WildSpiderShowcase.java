package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider.Look;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Vorführung der Spinnen von 2.0: alle elf Arten aus der Nähe, von hinten, von oben; dazu Filme vom Gang über Stufen, an Wänden und an der Decke. */
final class WildSpiderShowcase {
    /** Die zehn Arten der Spinne und (−1) die Höhlenspinne. */
    private static final int COUNT = Look.values().length + 1;

    private WildSpiderShowcase() {}

    private static String name(int i) {
        return i < Look.values().length ? Look.values()[i].id() : "hoehle";
    }

    private static Block ground(int i) {
        return i >= Look.values().length ? Blocks.STONE : switch (Look.values()[i]) {
            case WALD, DSCHUNGEL, WIESE, BLUETE -> Blocks.GRASS_BLOCK;
            case WUESTE -> Blocks.SAND;
            case SCHNEE -> Blocks.SNOW_BLOCK;
            case SUMPF -> Blocks.MUD;
            case DUNKEL -> Blocks.PODZOL;
            case WITWE -> Blocks.COBBLESTONE;
            case TIEFE -> Blocks.DEEPSLATE;
        };
    }

    private static void floor(ServerLevel level, Stage stage, Block block, int x0, int x1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = -10; z <= 12; z++) {
                level.setBlock(new BlockPos(OX + x, stage.y - 1, OZ + z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static Spider put(ServerLevel level, Stage stage, int i, double x, double y, double z, float yaw, boolean still) {
        Spider mob;
        if (i < Look.values().length) {
            WildSpider spider = ModEntities.SPIDER.get().create(level, EntitySpawnReason.COMMAND);
            spider.setLook(Look.values()[i]);
            mob = spider;
        } else {
            mob = ModEntities.CAVE_SPIDER.get().create(level, EntitySpawnReason.COMMAND);
        }
        RulerShowcase.place(level, mob, new Vec3(OX + x, stage.y + y, OZ + z), yaw, still);
        Combat.pause(mob, 100000);
        return mob;
    }

    static void portraits(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (int row = 0; row < 3; row++) {
            int from = row * 4;
            int count = Math.min(4, COUNT - from);
            String name = "spinnen_reihe" + (row + 1);
            if (!Step.wanted(name)) {
                continue;
            }
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                for (int i = 0; i < count; i++) {
                    floor(level, stage, ground(from + i), i * 4 - 8, i * 4 - 5);
                    put(level, stage, from + i, i * 4 - 6, 0.0, 0.0, 24.0f, true);
                }
            }));
            steps.add(RulerShowcase.at(stage, 0.0, 3.4, 11.0, 0.0, 0.5, 0.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot(name));
            for (int i = 0; i < count; i++) {
                double x = i * 4 - 6;
                String id = name(from + i);
                double high = id.equals("dunkel") ? 0.9 : 0.0;
                steps.add(RulerShowcase.at(stage, x + 0.2, 1.25 + high, 2.7 + high, x, 0.38 + high, 0.0));
                steps.add(Step.waitTicks(14));
                steps.add(Step.screenshot("spinne_" + id));
                steps.add(RulerShowcase.at(stage, x - 1.9, 1.9 + high, -2.0 - high, x, 0.38 + high * 0.7, 0.0));
                steps.add(Step.waitTicks(14));
                steps.add(Step.screenshot("spinne_" + id + "_hinten"));
                steps.add(RulerShowcase.at(stage, x, 3.5 + high * 2.0, 0.9, x, 0.2, 0.0));
                steps.add(Step.waitTicks(14));
                steps.add(Step.screenshot("spinne_" + id + "_oben"));
            }
        }
        // bei Nacht: Die Augen werfen das Licht zurück
        if (Step.wanted("spinnen_nacht")) {
            steps.add(Step.command("time set 18000"));
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, Blocks.GRASS_BLOCK, -10, 10);
                for (int i = 0; i < COUNT; i++) {
                    put(level, stage, i, i % 6 * 2.4 - 6.0 + i / 6 * 1.2, 0.0, -i / 6 * 2.6, 0.0f, true);
                }
            }));
            steps.add(RulerShowcase.at(stage, 0.0, 2.2, 7.6, 0.0, 0.5, -0.8));
            steps.add(Step.waitTicks(80));
            steps.add(Step.screenshot("spinnen_nacht"));
        }
    }

    static void film(Deque<Step> steps, String scene) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        switch (scene) {
            case "film_spinnen_gang1" -> walk(steps, stage, scene, 0, 4);
            case "film_spinnen_gang2" -> walk(steps, stage, scene, 4, 8);
            case "film_spinnen_gang3" -> walk(steps, stage, scene, 8, 11);
            default -> throw new IllegalArgumentException(scene);
        }
    }

    private static void record(Deque<Step> steps, String name, int frames, Consumer<ServerLevel> each, Consumer<Minecraft> camera) {
        steps.add(Step.waitTicks(50));
        steps.add(Step.waitForChunks(800));
        int[] frame = {0};
        steps.add(Step.record(name, frames, minecraft -> {
            if (frame[0]++ % 8 == 0) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> each.accept(server.overworld()));
            }
            camera.accept(minecraft);
        }));
    }

    /** Eine nach der anderen läuft vorbei, über Stufen hinauf und wieder hinunter. */
    private static void walk(Deque<Step> steps, Stage stage, String name, int from, int to) {
        List<Spider> mobs = new ArrayList<>();
        steps.add(Step.server(level -> {
            floor(level, stage, Blocks.GRASS_BLOCK, -18, 18);
            int[] high = {1, 1, 2, 2, 2, 1, 1};
            for (int i = 0; i < high.length; i++) {
                for (int y = 0; y < high[i]; y++) {
                    for (int z = -2; z <= 1; z++) {
                        level.setBlock(new BlockPos(OX + i - 1, stage.y + y, OZ + z), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            for (int i = from; i < to; i++) {
                Spider mob = put(level, stage, i, -4.5 - (i - from) * 3.6, 0.0, 0.0, -90.0f, true);
                mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.26);
                mob.removeAllGoals(goal -> true);
                mobs.add(mob);
            }
        }));
        steps.add(RulerShowcase.at(stage, 1.0, 2.1, 6.2, 0.6, 1.0, 0.0));
        record(steps, name, 260, level -> mobs.forEach(m -> {
            m.setNoAi(false);
            Combat.pause(m, 100000);
            m.getNavigation().moveTo(m.getX() + 8.0, m.getY(), OZ, 1.0);
        }), minecraft -> { });
    }
}
