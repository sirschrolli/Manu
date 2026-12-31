package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.CrawlPath;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawler;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider.Look;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
            case "film_spinnen_klettern" -> climb(steps, stage, scene);
            case "film_spinnen_kante" -> edges(steps, stage, scene);
            default -> throw new IllegalArgumentException(scene);
        }
    }

    /** Eine Halle aus Stein, nach vorn offen: Boden bei 0, Decke bei {@code high}, Wände bei −{@code wide} und {@code wide}, hinten bei z = −5. */
    private static void hall(ServerLevel level, Stage stage, int wide, int high, Block block) {
        RulerShowcase.clear(level, stage);
        for (int x = -wide - 3; x <= wide + 3; x++) {
            for (int z = -8; z <= 1; z++) {
                for (int y = -1; y <= high + 1; y++) {
                    boolean solid = y < 0 || y >= high || Math.abs(x) >= wide || z <= -5;
                    level.setBlock(new BlockPos(OX + x, stage.y + y, OZ + z), (solid ? block : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Ein Weg über Flächen bis zu diesem Platz. */
    static void go(ServerLevel level, Stage stage, WildSpider mob, int x, int y, int z, Direction face, double speed) {
        Crawler crawler = mob.crawler();
        BlockPos goal = new BlockPos(OX + x, stage.y + y, OZ + z);
        CrawlPath.Spot from = crawler.spot(level);
        List<CrawlPath.Spot> way = from == null ? null : CrawlPath.find(level, from, Vec3.atCenterOf(goal), s -> s.face() == face && s.cell().equals(goal), 3000);
        if (way == null) {
            KingdomsAtWar.LOGGER.warn("Kein Weg für {} nach {} {} {}", mob.getLook(), x, y, z);
            return;
        }
        crawler.follow(way, speed);
    }

    private static WildSpider crawler(ServerLevel level, Stage stage, Look look, double x, double y, double z, float yaw) {
        WildSpider mob = (WildSpider) put(level, stage, look.ordinal(), x, y, z, yaw, false);
        mob.removeAllGoals(goal -> true);
        return mob;
    }

    /** Die Schwarze Witwe klettert die Wand hinauf und über die Decke, lauert, seilt sich ab, zieht sich hoch, steigt über einen Balken und lässt sich fallen. */
    private static void climb(Deque<Step> steps, Stage stage, String name) {
        WildSpider[] mob = new WildSpider[2];
        steps.add(Step.server(level -> {
            hall(level, stage, 7, 5, Blocks.COBBLED_DEEPSLATE);
            for (int z = -5; z <= 1; z++) {
                level.setBlock(new BlockPos(OX + 1, stage.y + 4, OZ + z), Blocks.DARK_OAK_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            mob[0] = crawler(level, stage, Look.WITWE, -3.5, 0.0, -1.5, 90.0f);
            mob[1] = crawler(level, stage, Look.WALD, 5.5, 0.0, -2.5, -90.0f);
        }));
        steps.add(RulerShowcase.at(stage, -1.2, 2.4, 7.4, -1.2, 2.45, -2.0));
        int[] t = {0};
        record(steps, name, 560, level -> {
            Crawler c = mob[0].crawler();
            Combat.pause(mob[0], 100000);
            Combat.pause(mob[1], 100000);
            switch (t[0]++) {
                case 1 -> go(level, stage, mob[0], -2, 4, -2, Direction.UP, 0.14);
                case 3 -> go(level, stage, mob[1], 4, 4, -3, Direction.UP, 0.10);
                case 14 -> c.play(io.github.sirschrolli.kingdomsatwar.entity.crawl.SpiderAct.LURK);
                case 20 -> c.descend(stage.y + 1.5, null);
                case 34 -> c.ascend();
                case 42 -> go(level, stage, mob[0], 4, 4, -1, Direction.UP, 0.16);
                case 50 -> mob[1].crawler().drop(null);
                case 58 -> c.drop(null);
                default -> { }
            }
        }, minecraft -> { });
    }

    /** Eine Springspinne läuft rund um einen freistehenden Block: über jede Kante. */
    private static void edges(Deque<Step> steps, Stage stage, String name) {
        WildSpider[] mob = new WildSpider[1];
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            floor(level, stage, Blocks.GRASS_BLOCK, -10, 10);
            for (int x = -1; x <= 1; x++) {
                for (int y = 1; y <= 2; y++) {
                    for (int z = -1; z <= 1; z++) {
                        level.setBlock(new BlockPos(OX + x, stage.y + y, OZ + z), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            level.setBlock(new BlockPos(OX, stage.y, OZ), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            mob[0] = crawler(level, stage, Look.DSCHUNGEL, 3.5, 0.0, 0.5, 90.0f);
        }));
        steps.add(RulerShowcase.at(stage, 2.2, 2.8, 6.4, 0.2, 1.3, 0.0));
        int[] t = {0};
        record(steps, name, 330, level -> {
            Combat.pause(mob[0], 100000);
            switch (t[0]++) {
                case 1 -> go(level, stage, mob[0], 2, 1, 0, Direction.WEST, 0.12);
                case 8 -> go(level, stage, mob[0], 0, 3, 0, Direction.DOWN, 0.12);
                case 17 -> go(level, stage, mob[0], -2, 2, 1, Direction.EAST, 0.12);
                case 25 -> go(level, stage, mob[0], -1, 0, 1, Direction.UP, 0.12);
                case 33 -> go(level, stage, mob[0], 1, 0, 1, Direction.UP, 0.12);
                default -> { }
            }
        }, minecraft -> { });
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
