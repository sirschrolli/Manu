package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.army.FeudOfferScreen;
import io.github.sirschrolli.kingdomsatwar.client.army.RealmChartScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.network.RealmChartPayload;
import io.github.sirschrolli.kingdomsatwar.war.feud.RealmChart;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.network.OpenFeudPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Warfields;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.feud.BattleRelicBlock;
import io.github.sirschrolli.kingdomsatwar.war.feud.BattleWreckBlock;
import io.github.sirschrolli.kingdomsatwar.war.feud.Battlefields;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feud;
import io.github.sirschrolli.kingdomsatwar.war.feud.FeudTestAccess;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feuds;
import io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Die Kriege der Reiche untereinander im Bild (seit 2.0, Teil 10): Feldschlacht, was danach bleibt, und der Bote. */
final class FeudShowcase {
    private static final int OX = 7000;
    private static final int OZ = 7000;

    private FeudShowcase() {}

    /** Eine Wiese mit sanften Hügeln und ein paar Bäumen am Rand. */
    private static void meadow(Deque<Step> steps, int[] y, int time) {
        boolean[] ready = {false};
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(9);
            minecraft.options.gamma().set(0.6);
            minecraft.options.fov().set(55);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "difficulty normal", "gamerule advance_time false", "time set " + time, "weather clear", "gamemode spectator",
                "tp @s " + OX + " 100 " + OZ}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            Feuds.reset(level);
            int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, OX, OZ);
            RandomSource random = RandomSource.create(5L);
            for (int x = -84; x <= 84; x++) {
                for (int z = -84; z <= 84; z++) {
                    double r = Math.hypot(x, z);
                    int h = (int) Math.round(Math.max(0.0, (r - 44.0) / 11.0) + 0.9 * Math.sin(x / 13.0) * Math.cos(z / 17.0) + 0.9);
                    BlockPos foot = new BlockPos(OX + x, base - 1, OZ + z);
                    for (int i = -2; i < h; i++) {
                        level.setBlock(foot.above(i), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                    level.setBlock(foot.above(h), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    int plant = random.nextInt(100);
                    if (plant < 20) {
                        level.setBlock(foot.above(h + 1), Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (plant < 23) {
                        level.setBlock(foot.above(h + 1), (plant == 20 ? Blocks.DANDELION : plant == 21 ? Blocks.AZURE_BLUET : Blocks.OXEYE_DAISY).defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (r > 50.0 && random.nextInt(46) == 0) {
                        tree(level, foot.above(h + 1), random);
                    }
                }
            }
            y[0] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, OX, OZ);
            // saftiges Gras statt der fahlen Ebene
            for (int x = -96; x < 96; x += 32) {
                for (int z = -96; z < 96; z += 32) {
                    level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(),
                            "fillbiome " + (OX + x) + " " + (base - 8) + " " + (OZ + z) + " " + (OX + x + 31) + " " + (base + 23) + " " + (OZ + z + 31) + " minecraft:meadow");
                }
            }
            ready[0] = true;
        }));
        steps.add(Step.until(() -> ready[0], 4000));
        steps.add(Step.waitTicks(20));
    }

    private static void tree(ServerLevel level, BlockPos foot, RandomSource random) {
        int high = 5 + random.nextInt(3);
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-3, high - 3, -3), foot.offset(3, high + 2, 3))) {
            double d = Math.pow(pos.getX() - foot.getX(), 2) + Math.pow((pos.getY() - foot.getY() - high + 0.4) * 1.25, 2) + Math.pow(pos.getZ() - foot.getZ(), 2);
            if (d < 7.6 + random.nextInt(3) && level.getBlockState(pos).isAir()) {
                level.setBlock(pos, leaves, Block.UPDATE_CLIENTS);
            }
        }
        for (int i = 0; i < high; i++) {
            level.setBlock(foot.above(i), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void eye(int[] y, Vec3 eye, Vec3 target) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        player.setDeltaMovement(Vec3.ZERO);
        player.snapTo(OX + eye.x, y[0] + eye.y - player.getEyeHeight(), OZ + eye.z, yaw, pitch);
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    private static Step stand(int[] y, double ex, double ey, double ez, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            eye(y, new Vec3(ex, ey, ez), new Vec3(tx, ty, tz));
            LocalPlayer player = minecraft.player;
            player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
        });
    }

    private static void film(Deque<Step> steps, int[] y, String name, int ticks, IntConsumer before, DoubleFunction<Vec3[]> path) {
        steps.add(Step.record(name, ticks, before, f -> 2, t -> {
            Vec3[] now = path.apply(Math.clamp(t / ticks, 0.0, 1.0));
            eye(y, now[0], now[1]);
        }));
    }

    /** Eine lange Fahrt durch mehrere Punkte: je Zeile Tick, Auge (x, y, z), Ziel (x, y, z). */
    private static Vec3[] ride(double tick, double[][] keys) {
        int i = 0;
        while (i < keys.length - 2 && tick > keys[i + 1][0]) {
            i++;
        }
        double[] p0 = keys[Math.max(0, i - 1)];
        double[] p1 = keys[i];
        double[] p2 = keys[i + 1];
        double[] p3 = keys[Math.min(keys.length - 1, i + 2)];
        double t = Math.clamp((tick - p1[0]) / (p2[0] - p1[0]), 0.0, 1.0);
        double[] out = new double[6];
        for (int k = 0; k < 6; k++) {
            // Hermite mit Steigungen je Tick: keine Ecken in der Fahrt, auch bei ungleichen Abständen
            double m1 = i == 0 ? 0.0 : (p2[k + 1] - p0[k + 1]) / (p2[0] - p0[0]);
            double m2 = i == keys.length - 2 ? 0.0 : (p3[k + 1] - p1[k + 1]) / (p3[0] - p1[0]);
            double span = p2[0] - p1[0];
            double tt = t * t;
            double ttt = tt * t;
            out[k] = (2 * ttt - 3 * tt + 1) * p1[k + 1] + (ttt - 2 * tt + t) * m1 * span + (-2 * ttt + 3 * tt) * p2[k + 1] + (ttt - tt) * m2 * span;
        }
        return new Vec3[] {new Vec3(out[0], out[1], out[2]), new Vec3(out[3], out[4], out[5])};
    }

    private static Vec3 mix(Vec3 a, Vec3 b, double t) {
        double s = t * t * (3.0 - 2.0 * t);
        return a.add(b.subtract(a).scale(s));
    }

    private static void later(Consumer<ServerLevel> job) {
        Minecraft.getInstance().getSingleplayerServer().execute(() -> job.accept(Minecraft.getInstance().getSingleplayerServer().overworld()));
    }

    /** Was eine Feldschlacht kostet: die leere Wiese, der Aufmarsch, das Getümmel, und danach das Schlachtfeld mit Krähen und Plünderern. */
    static void pace(Deque<Step> steps) {
        int[] y = new int[1];
        Feud[] feud = {null};
        meadow(steps, y, 4200);
        steps.add(stand(y, 0.0, 9.0, 27.0, 0.0, 0.0, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1200));
        RealmTroopShowcase.measure(steps, "Leere Wiese", 120);
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> feud[0] = Feuds.force(level, Realm.EISENMARK, Realm.RABENSTEIN, new BlockPos(OX, y[0], OZ), 0.0f)));
        steps.add(Step.until(() -> feud[0] != null && feud[0].stage() == Feud.Stage.BATTLE, 600));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.until(() -> FeudTestAccess.act(feud[0]).equals("STAND"), 900));
        RealmTroopShowcase.measure(steps, "Feldschlacht, Aufmarsch", 100);
        steps.add(Step.server(level -> FeudTestAccess.hurry(level, feud[0])));
        steps.add(Step.until(() -> FeudTestAccess.charged(feud[0]), 900));
        steps.add(Step.waitTicks(60));
        RealmTroopShowcase.measure(steps, "Feldschlacht, Getümmel", 160);
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Noch {} gegen {}", FeudTestAccess.men(level, feud[0], 1).size(), FeudTestAccess.men(level, feud[0], -1).size())));
        steps.add(Step.screenshot("feld_tempo"));
        steps.add(Step.server(level -> FeudTestAccess.rout(level, feud[0], -1, 3)));
        steps.add(Step.waitTicks(200));
        RealmTroopShowcase.measure(steps, "Nach der Schlacht", 160);
        steps.add(Step.server(Feuds::reset));
    }

    /** Zwei Heere ziehen auf, dann prallen sie aufeinander. */
    static void battle(Deque<Step> steps) {
        int[] y = new int[1];
        Feud[] feud = {null};
        meadow(steps, y, 4200);
        steps.add(stand(y, 0.0, 14.0, 44.0, 0.0, 0.0, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.command("gamemode creative"));                                         // (Zuschauer zählen nicht als Publikum)
        steps.add(Step.server(level -> feud[0] = Feuds.force(level, Realm.EISENMARK, Realm.RABENSTEIN, new BlockPos(OX, y[0], OZ), 0.0f)));
        steps.add(Step.until(() -> feud[0] != null && feud[0].stage() == Feud.Stage.BATTLE, 600));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Aufmarsch: {} gegen {}", FeudTestAccess.men(level, feud[0], 1).size(), FeudTestAccess.men(level, feud[0], -1).size())));
        // sie ziehen ein: die Kamera geht neben der vorderen Reihe her und öffnet sich zum Feld
        film(steps, y, "film_einmarsch", 170, f -> { }, t -> new Vec3[] {mix(new Vec3(-24.5, 1.9, 7.5), new Vec3(-7.0, 3.4, 15.5), t), mix(new Vec3(-37.0, 1.9, -1.5), new Vec3(-16.0, 1.2, -1.0), t)});
        steps.add(Step.until(() -> FeudTestAccess.act(feud[0]).equals("STAND"), 900));
        steps.add(stand(y, 0.0, 9.0, 27.0, 0.0, 0.0, 0.0));
        steps.add(Step.waitTicks(50));
        steps.add(Step.screenshot("feld_aufmarsch"));
        // die ganze Schlacht in einer Fahrt: hinter den Schützen, unter den Pfeilen, dann seitlich zum Sturm und mitten ins Getümmel
        double[][] keys = {{0, -27.5, 3.1, 6.5, -10, 2.4, -1}, {55, -27.0, 3.3, 6.0, -9, 6.0, -1}, {120, -17.0, 6.6, 16.5, 3, 5.6, -1}, {190, -1.0, 5.2, 23.5, 0, 3.0, 0},
                {245, 0.0, 3.0, 19.0, 0, 1.8, 0}, {305, 0.5, 2.2, 10.5, 0, 1.4, 0}, {380, 5.5, 2.5, 8.0, -0.5, 1.2, 0}, {460, 9.0, 2.1, 1.5, 0, 1.2, 0}};
        steps.add(Step.record("film_schlacht", 460, f -> {
            if (f == 2) {
                later(level -> FeudTestAccess.hurry(level, feud[0]));
            }
        }, f -> 2, t -> {
            Vec3[] now = ride(t, keys);
            eye(y, now[0], now[1]);
        }));
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Nach dem Sturm ({}): {} gegen {}, gefallen {}", FeudTestAccess.act(feud[0]), FeudTestAccess.men(level, feud[0], 1).size(),
                FeudTestAccess.men(level, feud[0], -1).size(), FeudTestAccess.fallen(feud[0]))));
        steps.add(stand(y, 5.0, 12.0, 14.0, 0.0, 0.0, 0.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("feld_schlacht"));
        // die einen laufen davon, die anderen jubeln
        steps.add(Step.server(level -> FeudTestAccess.rout(level, feud[0], -1, 3)));
        film(steps, y, "film_sieg", 130, f -> { }, t -> new Vec3[] {mix(new Vec3(12.0, 2.4, 9.0), new Vec3(8.0, 3.4, 12.0), t), new Vec3(-1.0, 1.2, 0.0)});
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Am Ende: {} gegen {}, gefallen {}", FeudTestAccess.men(level, feud[0], 1).size(), FeudTestAccess.men(level, feud[0], -1).size(),
                FeudTestAccess.fallen(feud[0]))));
        steps.add(Step.server(Feuds::reset));
    }

    /** Was bleibt: Fundstücke und Krähen, die Gräber, und wie das Gras darüberwächst. */
    static void after(Deque<Step> steps) {
        int[] y = new int[1];
        Battlefields.Field[] field = {null};
        meadow(steps, y, 3600);
        steps.add(stand(y, 0.0, 9.0, 27.0, 0.0, 0.0, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1200));
        // jedes Fundstück einmal, dazu überwachsen
        steps.add(Step.server(level -> {
            BattleRelicBlock.Kind[] kinds = BattleRelicBlock.Kind.values();
            for (int i = 0; i < kinds.length; i++) {
                for (int grown = 0; grown < 2; grown++) {
                    BlockPos at = top(level, -54 + i * 2, -2 + grown * 3);
                    level.setBlock(at, Warfields.BATTLE_RELIC.get().defaultBlockState().setValue(BattleRelicBlock.KIND, kinds[i]).setValue(BattleRelicBlock.FACING, Direction.SOUTH)
                            .setValue(BattleRelicBlock.COLOR, i % 2 == 0 ? DyeColor.PURPLE : DyeColor.RED).setValue(BattleRelicBlock.GROWN, grown == 0), Block.UPDATE_ALL);
                }
            }
        }));
        steps.add(Step.once(minecraft -> eye(y, new Vec3(-47.0, 7.0, 8.0), new Vec3(-47.0, 1.6, -0.6))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("feld_fundstuecke"));
        // die großen Trümmer, einmal frisch und einmal überwachsen
        steps.add(Step.server(level -> {
            BattleWreckBlock.Kind[] kinds = BattleWreckBlock.Kind.values();
            DyeColor[] colors = {DyeColor.RED, DyeColor.PURPLE, DyeColor.RED, DyeColor.RED, DyeColor.RED, DyeColor.BLUE, DyeColor.GREEN};
            for (int i = 0; i < kinds.length; i++) {
                for (int grown = 0; grown < 2; grown++) {
                    BlockPos at = top(level, -15 + i * 5, 34 - grown * 7);
                    for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 0, 1))) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                    level.setBlock(at, Warfields.BATTLE_WRECK.get().defaultBlockState().setValue(BattleWreckBlock.KIND, kinds[i]).setValue(BattleWreckBlock.FACING, Direction.SOUTH)
                            .setValue(BattleWreckBlock.COLOR, colors[i]).setValue(BattleWreckBlock.GROWN, grown == 1), Block.UPDATE_ALL);
                }
            }
        }));
        steps.add(Step.once(minecraft -> eye(y, new Vec3(-7.5, 4.6, 42.5), new Vec3(-7.5, 1.6, 33.0))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("feld_truemmer_1"));
        steps.add(Step.once(minecraft -> eye(y, new Vec3(8.0, 4.6, 42.5), new Vec3(8.0, 1.6, 33.0))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("feld_truemmer_2"));
        steps.add(Step.server(level -> {
            for (BlockPos pos : BlockPos.betweenClosed(top(level, -18, 34).offset(0, -2, 0), top(level, 18, 25).offset(0, 3, 0))) {
                if (level.getBlockState(pos).is(Warfields.BATTLE_WRECK.get())) {
                    level.setBlock(pos.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }));
        steps.add(Step.command("time set 11500"));
        steps.add(Step.command("gamemode creative"));
        steps.add(stand(y, 0.0, 9.0, 27.0, 0.0, 0.0, 0.0));
        steps.add(Step.server(level -> {
            field[0] = FeudTestAccess.fought(level, Realm.EISENMARK, Realm.SILBERAU, new BlockPos(OX, y[0], OZ), 21, 16);
            for (ServerPlayer player : level.players()) {
                FeudTestAccess.own(level, field[0], player, List.of("Berthold", "Kunigunde", "Wilhelm"));
            }
            for (int i = 0; i < 40; i++) {
                Battlefields.devSecond(level);
            }
        }));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.waitTicks(260));
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Feld: {} Fundstücke, {} Stellen, {} Krähen", field[0].relics().size(), field[0].trampled(), FeudTestAccess.crows(level, field[0]))));
        steps.add(Step.screenshot("feld_danach"));
        film(steps, y, "film_danach", 190, f -> { }, t -> new Vec3[] {mix(new Vec3(-17.0, 2.2, 14.0), new Vec3(11.0, 2.6, 8.0), t), mix(new Vec3(-4.0, 1.2, 0.0), new Vec3(4.0, 1.4, -5.0), t)});
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("gamemode creative"));
        steps.add(stand(y, 0.0, 12.0, 36.0, 0.0, 0.0, 0.0));                                    // (die Gräber entstehen nicht vor aller Augen)
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> {
            Battlefields.devAge(level, field[0], 6000L);
            Battlefields.devSecond(level);
            Battlefields.devSecond(level);
            KingdomsAtWar.LOGGER.info("[Showcase] Gräber: {}", field[0].graves());
        }));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> {
            BlockPos grave = field[0].graves().getFirst();
            Vec3 at = new Vec3(grave.getX() + 0.5 - OX, 0.0, grave.getZ() + 0.5 - OZ);
            eye(y, at.add(2.6, 3.0, -4.6), at.add(0.0, 0.7, 0.6));
        }));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("feld_graeber"));
        steps.add(Step.once(minecraft -> {
            BlockPos grave = field[0].graves().getLast();
            Vec3 at = new Vec3(grave.getX() + 0.5 - OX, 0.0, grave.getZ() + 0.5 - OZ);
            eye(y, at.add(-2.2, 2.6, 4.2), at.add(0.0, 0.7, -0.6));
        }));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("feld_grab_eigene"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            Battlefields.devAge(level, field[0], 64000L);
            for (int i = 0; i < 90; i++) {
                Battlefields.devSecond(level);
            }
        }));
        steps.add(Step.command("gamemode spectator"));
        steps.add(stand(y, 2.0, 6.0, 17.0, 0.0, 0.0, -2.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("feld_gras"));
        steps.add(Step.server(level -> {
            FeudTestAccess.discardCrows(level, field[0]);
            Feuds.reset(level);
        }));
    }

    private static BlockPos top(ServerLevel level, int x, int z) {
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(OX + x, 0, OZ + z));
        level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        return at;
    }

    /** Die Karte der Reiche in einer echten Welt, mit zwei Kriegen und zwei Vasallen. */
    static void chart(Deque<Step> steps) {
        RealmChartPayload[] view = {null};
        steps.add(Step.hud(false));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> {
            Feuds.reset(level);
            ServerPlayer player = level.players().getFirst();
            List<io.github.sirschrolli.kingdomsatwar.war.RealmMap.Site> sites = io.github.sirschrolli.kingdomsatwar.war.RealmMap.around(level, player.blockPosition(), 4);
            KingdomsAtWar.LOGGER.info("[Showcase] {} kleinere Reiche ringsum", sites.size());
            List<String> seen = new java.util.ArrayList<>();
            for (int i = 0; i < sites.size(); i++) {
                if (i % 5 != 4) {
                    seen.add(sites.get(i).realm().id());
                }
            }
            for (Realm realm : Realm.values()) {
                seen.add(realm.id());
            }
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.REALMS_SEEN, seen);
            if (sites.size() >= 9) {
                FeudTestAccess.take(level, sites.get(2).realm(), sites.get(3).realm());
                FeudTestAccess.take(level, sites.get(5).realm(), sites.get(3).realm());
                FeudTestAccess.score(FeudTestAccess.between(level, sites.get(0), sites.get(1)), 1, 0, 1);
                FeudTestAccess.score(FeudTestAccess.between(level, sites.get(6), sites.get(8)), 1, 1, 3);
            }
            long since = System.nanoTime();
            view[0] = RealmChart.now(level, player, player.getBlockX(), player.getBlockZ());
            KingdomsAtWar.LOGGER.info("[Showcase] Karte gezeichnet in {} ms, {} Reiche", (System.nanoTime() - since) / 1_000_000L, view[0].seats().size());
        }));
        steps.add(Step.until(() -> view[0] != null, 2400));
        steps.add(Step.screen(minecraft -> new RealmChartScreen(view[0])));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("fenster_karte"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.server(Feuds::reset));
    }

    /** Der Bote und sein Fenster. */
    static void messenger(Deque<Step> steps) {
        int[] y = new int[1];
        int[] id = new int[1];
        meadow(steps, y, 3600);
        steps.add(stand(y, 1.6, 2.0, 4.4, 0.0, 1.3, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            Feud feud = FeudTestAccess.quarrel(level, Realm.SILBERAU, Realm.DORNFELS, new BlockPos(OX, y[0], OZ));
            MessengerEntity messenger = io.github.sirschrolli.kingdomsatwar.registry.Envoys.MESSENGER.get().create(level, EntitySpawnReason.EVENT);
            messenger.snapTo(OX + 0.5, y[0], OZ + 0.5, -20.0f, 0.0f);
            messenger.send(feud, 1, level.players().getFirst());
            messenger.setNoAi(true);
            messenger.setYBodyRot(-20.0f);
            messenger.setYHeadRot(-20.0f);
            level.addFreshEntity(messenger);
            id[0] = messenger.getId();
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("feld_bote"));
        OpenFeudPayload[] views = {new OpenFeudPayload(0, Realm.SILBERAU.id(), Realm.DORNFELS.id(), 6, 216, false, false, false, 4, 4, 420),
                new OpenFeudPayload(0, Realm.SILBERAU.id(), Realm.DORNFELS.id(), 4, 324, true, true, true, 4, 2, 1260)};
        for (int i = 0; i < views.length; i++) {
            OpenFeudPayload v = views[i];
            steps.add(Step.screen(minecraft -> new FeudOfferScreen(new OpenFeudPayload(id[0], v.realm(), v.foe(), v.cause(), v.price(), v.haggled(), v.war(), v.both(), v.strength(), v.foeStrength(),
                    v.distance()))));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(14));
            steps.add(Step.screenshot("fenster_bote_" + i));
            steps.add(Step.screen(minecraft -> null));
            steps.add(Step.waitTicks(3));
        }
        steps.add(Step.server(Feuds::reset));
    }
}
