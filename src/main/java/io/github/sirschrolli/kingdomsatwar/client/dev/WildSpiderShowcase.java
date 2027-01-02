package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Family;
import io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Style;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Temper;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.CrawlPath;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawler;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider.Look;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.CrawlingSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbed;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbing;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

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

    /** Spinnen oder (für alle, die keine sehen mögen) Geckos und Echsen. */
    static void look(Deque<Step> steps, boolean lizards) {
        steps.add(Step.once(minecraft -> ModClientConfig.SPIDER_LOOK.set(lizards ? ModClientConfig.SpiderLook.MOOSLING : ModClientConfig.SpiderLook.DETAILED)));
    }

    static void portraits(Deque<Step> steps, boolean lizards) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        look(steps, lizards);
        String one = lizards ? "echse_" : "spinne_";
        for (int row = 0; row < 3; row++) {
            int from = row * 4;
            int count = Math.min(4, COUNT - from);
            String name = (lizards ? "echsen_reihe" : "spinnen_reihe") + (row + 1);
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
                steps.add(Step.screenshot(one + id));
                steps.add(RulerShowcase.at(stage, x - 1.9, 1.9 + high, -2.0 - high, x, 0.38 + high * 0.7, 0.0));
                steps.add(Step.waitTicks(14));
                steps.add(Step.screenshot(one + id + "_hinten"));
                steps.add(RulerShowcase.at(stage, x, 3.5 + high * 2.0, 0.9, x, 0.2, 0.0));
                steps.add(Step.waitTicks(14));
                steps.add(Step.screenshot(one + id + "_oben"));
            }
        }
        // bei Nacht: Die Augen werfen das Licht zurück
        if (!lizards && Step.wanted("spinnen_nacht")) {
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

    /** Wie viel Rechenzeit viele Spinnen kosten: in einer Höhle mit Decke, alle hinter drei Rittern her (und einmal ganz ohne Spinnen). */
    static void pace(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        look(steps, false);
        Sampler[] sampler = new Sampler[1];
        int[] frames = new int[2];
        for (int size : new int[] {0, 15, 30, 60}) {
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                SpiderStage.cavern(level, stage.y, 13, 6, false);
                List<LivingEntity> prey = new ArrayList<>();
                for (int i = 0; i < 3; i++) {
                    LivingEntity knight = dummy(level, stage, i * 7.0 - 7.0, -1.0, 0.0f);
                    knight.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 100000, 4));
                    prey.add(knight);
                }
                for (int i = 0; i < size; i++) {
                    Spider mob = put(level, stage, i % COUNT, i % 12 * 2.0 - 11.0, 0.0, i / 12 * 1.4 - 4.0, i * 40.0f, false);
                    Combat.pause(mob, 1);
                    mob.setTarget(prey.get(i % 3));
                }
            }));
            steps.add(RulerShowcase.at(stage, 9.0, 3.2, 10.0, 0.0, 2.0, -2.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.once(minecraft -> sampler[0] = Sampler.start("Spinnen " + size, Thread.currentThread(), minecraft.getSingleplayerServer().getRunningThread())));
            steps.add((minecraft, ticks) -> {
                frames[0]++;
                frames[1] += minecraft.getFps();
                return ticks >= 200;
            });
            steps.add(Step.once(minecraft -> {
                sampler[0].stop();
                KingdomsAtWar.LOGGER.info("[Showcase] {} Spinnen: im Mittel {} Bilder je Sekunde, ein Server-Tick {} µs", size, frames[1] / Math.max(1, frames[0]),
                        minecraft.getSingleplayerServer().getAverageTickTimeNanos() / 1_000);
                frames[0] = frames[1] = 0;
            }));
            steps.add(Step.screenshot("spinnen_tempo_" + size));
        }
    }

    /** Jede Art in ihrer Heimat, von vorn und von der Seite. */
    static void nature(Deque<Step> steps, boolean lizards) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        look(steps, lizards);
        for (int i = 0; i < COUNT; i++) {
            int index = i;
            String id = name(i);
            Spider[] mob = new Spider[1];
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                SpiderStage.dress(level, stage.y, id, 0);
                for (int x = -2; x <= 2; x++) {
                    for (int z = -1; z <= 4; z++) {
                        level.setBlock(new BlockPos(OX + x, stage.y, OZ + z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                mob[0] = put(level, stage, index, 0.0, 0.0, 0.0, 30.0f, true);
            }));
            steps.add(RulerShowcase.at(stage, 0.0, 2.0, 5.0, 0.0, 0.5, 0.0));
            steps.add(Step.waitTicks(50));
            steps.add(Step.waitForChunks(800));
            for (int view = 0; view < 2; view++) {
                double w = Math.toRadians(view == 0 ? -12.0 : 48.0);
                double up = view == 0 ? 0.40 : 0.24;
                steps.add(Step.once(minecraft -> {
                    double far = (id.equals("dunkel") ? 3.4 : id.equals("wueste") ? 2.2 : 1.85) * mob[0].getBbWidth() + 0.25;
                    Vec3 to = mob[0].position().add(0.0, mob[0].getBbHeight() * (id.equals("dunkel") ? 0.62 : 0.5), 0.0);
                    RulerShowcase.look(minecraft, to.add(Math.sin(w) * far, far * up, Math.cos(w) * far), to);
                }));
                steps.add(Step.waitTicks(14));
                steps.add(Step.screenshot((lizards ? "natur_echse_" : "natur_spinne_") + id + (view == 0 ? "" : "_seite")));
            }
        }
    }

    /** Eingesponnen: was man selbst sieht (mit Leiste) und wie es von vorn aussieht; dazu ein Ritter im Gespinst und im Netz. */
    static void webbed(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        look(steps, false);
        Spider[] mob = new Spider[1];
        LivingEntity[] targets = new LivingEntity[2];
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            SpiderStage.dress(level, stage.y, "wald", 0);
            mob[0] = put(level, stage, Look.WITWE.ordinal(), 0.5, 0.0, -2.0, 0.0f, true);
            targets[0] = dummy(level, stage, -2.2, -1.6, -20.0f);
            targets[1] = dummy(level, stage, 3.0, -1.6, 20.0f);
        }));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("effect give @s minecraft:resistance infinite 4 true"));
        steps.add(Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f 180 6", OX + 0.5, (double) stage.y, OZ + 2.6));
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(800));
        for (Webbed.Kind kind : Webbed.Kind.values()) {
            String name = kind.name().toLowerCase(java.util.Locale.ROOT);
            steps.add(Step.server(level -> level.players().forEach(player -> {
                Webbing.free(player);
                Webbing.wrap(player, kind, 400, mob[0]);
            })));
            steps.add(Step.waitTicks(14));
            steps.add(Step.screenshot("netz_ich_" + name));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(6));
            steps.add(Step.screenshot("netz_vorn_" + name));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)));
            steps.add(Step.waitTicks(4));
        }
        steps.add(Step.server(level -> {
            level.players().forEach(Webbing::free);
            Webbing.wrap(targets[0], Webbed.Kind.COCOON, 100000, mob[0]);
            Webbing.wrap(targets[1], Webbed.Kind.NET, 100000, mob[0]);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("netz_ritter"));
        steps.add(Step.hud(false));
        steps.add(Step.command("gamemode spectator"));
    }

    /** Die Jagdspinne (oder der Basilisk) läuft über einen Teich. */
    private static void water(Deque<Step> steps, Stage stage, String name) {
        WildSpider[] mob = new WildSpider[1];
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            SpiderStage.dress(level, stage.y, "sumpf", 0);
            for (int x = -6; x <= 6; x++) {
                for (int z = -3; z <= 5; z++) {
                    if (x * x / 36.0 + (z - 1.0) * (z - 1.0) / 14.0 < 1.0) {
                        level.setBlock(new BlockPos(OX + x, stage.y, OZ + z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        level.setBlock(new BlockPos(OX + x, stage.y - 1, OZ + z), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (z >= 0) {
                        level.setBlock(new BlockPos(OX + x, stage.y, OZ + z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            mob[0] = (WildSpider) put(level, stage, Look.SUMPF.ordinal(), -6.5, 0.0, 1.0, -90.0f, false);
            mob[0].removeAllGoals(goal -> true);
        }));
        steps.add(RulerShowcase.at(stage, -4.0, 1.5, 5.4, -5.0, 0.2, 1.0));
        Rig rig = new Rig();
        List<Cue> cues = List.of(new Cue(8, level -> mob[0].getNavigation().moveTo(OX + 6.5, stage.y, OZ + 1.0, 0.8)));
        film(steps, name, 130, cues, minecraft -> {
            Vec3 at = mob[0].position();
            rig.follow(minecraft, new Vec3(at.x + 1.0, stage.y + 1.15, OZ + 4.4), new Vec3(at.x + 0.2, stage.y + 0.25, at.z), 0.14);
        });
    }

    static void film(Deque<Step> steps, String film) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        // (dieselben Filme gibt es mit Echsen: film_echsen_…)
        look(steps, film.startsWith("film_echsen_"));
        String scene = film.replace("film_echsen_", "film_spinnen_");
        switch (scene) {
            case "film_spinnen_gang1" -> walk(steps, stage, film, 0, 4);
            case "film_spinnen_gang2" -> walk(steps, stage, film, 4, 8);
            case "film_spinnen_gang3" -> walk(steps, stage, film, 8, 11);
            case "film_spinnen_klettern" -> climb(steps, stage, film);
            case "film_spinnen_kante" -> edges(steps, stage, film);
            case "film_spinnen_angriff1" -> attacks(steps, stage, film, Look.WALD, Look.WUESTE, Look.DSCHUNGEL);
            case "film_spinnen_angriff2" -> attacks(steps, stage, film, Look.SCHNEE, Look.SUMPF, Look.WIESE);
            case "film_spinnen_angriff3" -> attacks(steps, stage, film, Look.BLUETE, Look.DUNKEL, Look.WITWE);
            case "film_spinnen_angriff4" -> attacks(steps, stage, film, Look.TIEFE, null);
            case "film_spinnen_falltuer" -> trapdoor(steps, stage, film);
            case "film_spinnen_decke" -> ceiling(steps, stage, film);
            case "film_spinnen_faden" -> thread(steps, stage, film);
            case "film_spinnen_wasser" -> water(steps, stage, film);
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

    /** Eine Kamera, die weich hinterherfährt. */
    static final class Rig {
        private Vec3 eye;
        private Vec3 to;

        void follow(Minecraft minecraft, Vec3 eye, Vec3 to, double soft) {
            this.eye = this.eye == null ? eye : this.eye.lerp(eye, soft);
            this.to = this.to == null ? to : this.to.lerp(to, soft * 1.4);
            RulerShowcase.look(minecraft, this.eye, this.to);
        }
    }

    /** Aus der Nähe: Eine Wespenspinne klettert die Wand hinauf und über die Decke; eine Wolfsspinne lauert dort und lässt sich auf einen Ritter fallen. */
    private static void ceiling(Deque<Step> steps, Stage stage, String name) {
        WildSpider[] mob = new WildSpider[2];
        LivingEntity[] prey = new LivingEntity[1];
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            SpiderStage.cavern(level, stage.y, 6, 5, false);
            mob[0] = crawler(level, stage, Look.WIESE, -3.0, 0.0, 0.5, 90.0f);
            mob[1] = crawler(level, stage, Look.WALD, 3.5, 0.0, -1.5, -90.0f);
            mob[0].getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
            mob[1].getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        }));
        steps.add(RulerShowcase.at(stage, -1.4, 1.5, 4.0, -3.0, 0.6, 0.5));
        List<Cue> cues = List.of(new Cue(2, level -> go(level, stage, mob[1], 2, 4, 0, Direction.UP, 0.16)),
                new Cue(6, level -> go(level, stage, mob[0], -2, 4, 0, Direction.UP, 0.11)),
                new Cue(118, level -> go(level, stage, mob[0], 0, 4, 1, Direction.UP, 0.09)),
                new Cue(120, level -> mob[1].crawler().play(io.github.sirschrolli.kingdomsatwar.entity.crawl.SpiderAct.LURK)),
                new Cue(170, level -> prey[0] = dummy(level, stage, 2.5, 0.5, 90.0f)),
                new Cue(196, level -> {
                    mob[1].setTarget(prey[0]);
                    mob[1].crawler().drop(prey[0]);
                }));
        Rig rig = new Rig();
        int[] frame = {0};
        film(steps, name, 250, cues, minecraft -> {
            int now = frame[0]++;
            Vec3 at = mob[0].getBoundingBox().getCenter();
            double floor = stage.y;
            if (now < 160) {
                double up = Mth.clamp((at.y - floor) / 4.0, 0.0, 1.0);
                rig.follow(minecraft, new Vec3(at.x + 1.6, floor + 1.35 + up * 1.0, Math.max(at.z + 2.9, OZ + 3.0)), at, 0.10);
            } else {
                rig.follow(minecraft, new Vec3(OX + 0.7, floor + 1.7, OZ + 4.6), new Vec3(OX + 2.3, floor + (now < 200 ? 2.6 : 1.5), OZ + 0.5), 0.12);
            }
        });
    }

    /** Ganz nah: Sie seilt sich ab, hängt kopfüber, zieht sich wieder hoch; die Kamera wandert um sie herum. */
    private static void thread(Deque<Step> steps, Stage stage, String name) {
        WildSpider[] mob = new WildSpider[1];
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            SpiderStage.cavern(level, stage.y, 6, 5, true);
            mob[0] = crawler(level, stage, Look.WITWE, -4.0, 0.0, 0.5, 90.0f);
            mob[0].getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
            go(level, stage, mob[0], 0, 4, 0, Direction.UP, 0.4);
        }));
        steps.add(RulerShowcase.at(stage, 0.5, 1.9, 4.2, 0.5, 2.9, 0.5));
        List<Cue> cues = List.of(new Cue(6, level -> mob[0].crawler().descend(stage.y + 1.4, null)), new Cue(150, level -> mob[0].crawler().ascend()));
        Rig rig = new Rig();
        int[] frame = {0};
        film(steps, name, 210, cues, minecraft -> {
            int now = frame[0]++;
            Vec3 at = mob[0].getBoundingBox().getCenter();
            double w = Math.toRadians(28.0 + now * 0.52);
            rig.follow(minecraft, at.add(Math.sin(w) * 2.6, 0.12, Math.cos(w) * 2.6), at.add(0.0, 0.05, 0.0), 0.16);
        });
    }

    /** Etwas, das zu einem bestimmten Bild geschieht. */
    record Cue(int at, Consumer<ServerLevel> what) {}

    static void film(Deque<Step> steps, String name, int frames, List<Cue> cues, Consumer<Minecraft> camera) {
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        int[] frame = {0};
        steps.add(Step.record(name, frames, minecraft -> {
            int now = frame[0]++;
            for (Cue cue : cues) {
                if (cue.at() == now) {
                    var server = minecraft.getSingleplayerServer();
                    server.execute(() -> cue.what().accept(server.overworld()));
                }
            }
            camera.accept(minecraft);
        }));
    }

    /** Ein Ritter, der stillhält und viel aushält (aber nicht so viel, dass ihn Spinnenseide nicht mehr hält). */
    static LivingEntity dummy(ServerLevel level, Stage stage, double x, double z, float yaw) {
        Mob mob = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.COMMAND);
        RulerShowcase.place(level, mob, new Vec3(OX + x, stage.y, OZ + z), yaw, false);
        mob.removeFreeWill();
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(290.0);
        mob.setHealth(290.0f);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.75);
        return mob;
    }

    /** So weit stehen sie für ihren Angriff auseinander, so viele Bilder dauert er. */
    private static double gap(@Nullable Look look) {
        return look == null ? 2.8 : switch (look) {
            case WALD -> 4.5;
            case WUESTE, DSCHUNGEL -> 7.0;
            case SCHNEE -> 7.5;
            case SUMPF -> 7.0;
            case WIESE, WITWE -> 5.0;
            case BLUETE -> 2.4;
            case DUNKEL -> 2.6;
            case TIEFE -> 3.8;
        };
    }

    private static int lasts(@Nullable Look look) {
        return look == null ? 60 : switch (look) {
            case WALD -> 120;
            case WUESTE -> 130;
            case DSCHUNGEL -> 80;
            case SUMPF, BLUETE, DUNKEL -> 100;
            case WITWE -> 110;
            default -> 80;
        };
    }

    /** Eine Art nach der anderen zeigt ihren eigenen Angriff an einem Ritter ({@code null}: die Höhlenspinne). */
    private static void attacks(Deque<Step> steps, Stage stage, String name, @Nullable Look... looks) {
        List<CrawlingSpider> mobs = new ArrayList<>();
        List<LivingEntity> targets = new ArrayList<>();
        int[] starts = new int[looks.length + 1];
        for (int i = 0; i < looks.length; i++) {
            starts[i + 1] = starts[i] + lasts(looks[i]);
        }
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (int i = 0; i < looks.length; i++) {
                int x = (i - 1) * SpiderStage.HALF * 2;
                Look look = looks[i];
                SpiderStage.dress(level, stage.y, look == null ? "hoehle" : look.id(), x);
                double gap = gap(look);
                targets.add(dummy(level, stage, x + gap / 2.0, 0.0, 90.0f));
                CrawlingSpider mob = (CrawlingSpider) put(level, stage, look == null ? Look.values().length : look.ordinal(), x - gap / 2.0, 0.0, 0.0, -90.0f, false);
                mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
                mob.removeAllGoals(goal -> goal.getClass().getName().contains("CrawlGoals") || goal.getClass().getName().contains("SpiderGoals"));
                Combat.setStyle(mob, new Style(Temper.ZAEH, Family.of(mob).pool(false), 1.0f));
                mobs.add(mob);
            }
        }));
        steps.add(RulerShowcase.at(stage, -SpiderStage.HALF * 2.0, 2.0, 5.0, -SpiderStage.HALF * 2.0, 0.95, 0.0));
        List<Cue> cues = new ArrayList<>();
        for (int i = 0; i < looks.length; i++) {
            int index = i;
            cues.add(new Cue(starts[i] + 8, level -> {
                MoveKind kind = Family.of(mobs.get(index)).pool(false).getFirst();
                mobs.get(index).setTarget(targets.get(index));
                Combat.force(mobs.get(index), kind, targets.get(index));
            }));
            cues.add(new Cue(starts[i + 1] - 1, level -> mobs.get(index).discard()));
        }
        int[] frame = {0};
        Rig[] rig = new Rig[1];
        int[] seen = {0};
        film(steps, name, starts[looks.length], cues, minecraft -> {
            int now = frame[0]++;
            int i = 0;
            while (i < looks.length - 1 && now >= starts[i + 1]) {
                i++;
            }
            double from = mobs.get(i).getX();
            double to = targets.get(i).getX();
            double x = (from + to) / 2.0;
            double far = Math.max(3.1, 1.9 + Math.abs(to - from) * 0.47) + (looks[i] == Look.DUNKEL ? 1.6 : 0.0);
            if (rig[0] == null || i != seen[0]) {
                rig[0] = new Rig();
                seen[0] = i;
            }
            rig[0].follow(minecraft, new Vec3(x + 1.3, stage.y + 0.95 + far * 0.16, OZ + far), new Vec3(x + 0.1, stage.y + (looks[i] == Look.DUNKEL ? 1.2 : 0.8), OZ), 0.12);
        });
    }

    /** Die Falltür im Sand: Der Deckel hebt sich einen Spalt, dann kommt jemand zu nahe. */
    private static void trapdoor(Deque<Step> steps, Stage stage, String name) {
        WildSpider[] mob = new WildSpider[1];
        LivingEntity[] prey = new LivingEntity[1];
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            SpiderStage.dress(level, stage.y, "wueste", 0);
            mob[0] = crawler(level, stage, Look.WUESTE, 0.5, 0.0, 0.5, 0.0f);
        }));
        steps.add(RulerShowcase.at(stage, 2.5, 1.45, 4.2, 0.4, 0.45, 0.3));
        List<Cue> cues = List.of(new Cue(8, level -> mob[0].motor().hide(false)),
                new Cue(170, level -> prey[0] = dummy(level, stage, -1.7, -0.7, -62.0f)),
                new Cue(178, level -> mob[0].motor().rise(prey[0])));
        film(steps, name, 225, cues, minecraft -> { });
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
