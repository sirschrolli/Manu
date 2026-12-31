package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.HeroMovesShowcase.item;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.HeroFilmShowcase.Set;
import io.github.sirschrolli.kingdomsatwar.client.dev.HeroMovesShowcase.Puppet;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Prüfstand der Spielerbewegungen (2.0): jede Waffenart mit ihrer ganzen Hiebfolge, jede Gangart, jede mit 60 echten Bildern je Sekunde. */
final class MoveChecksShowcase {
    private MoveChecksShowcase() {}

    /** Gegenstand (leer: bloße Hände), Schläge je Sekunde, Hiebe der Folge. */
    private record Arm(String item, float speed, int hits) {
        int delay() {
            return Math.max(6, Math.round(20.0f / this.speed));
        }
    }

    private static final Arm[][] ARMS = {
            {new Arm("steel_sword", 1.6f, 5), new Arm("abyssite_greatsword", 0.9f, 4), new Arm("steel_axe", 1.0f, 3)},
            {new Arm("nightsteel_dagger", 2.6f, 8), new Arm("steel_rapier", 1.9f, 6), new Arm("", 4.0f, 9)},
            {new Arm("draconium_warhammer", 0.8f, 3), new Arm("steel_halberd", 1.1f, 4), new Arm("battle_staff", 1.4f, 5)},
            {new Arm("aetherit_staff", 1.4f, 5), new Arm("blowgun", 1.6f, 4), new Arm("blunderbuss", 1.2f, 4)}};

    /** Die Wiese ohne Blumen und Gras vor der Kamera. */
    private static void open(Deque<Step> steps, Set set) {
        HeroFilmShowcase.open(steps, set);
        steps.add(Step.server(level -> {
            int y = (int) Math.floor(set.stage.y);
            for (int x = -8; x <= 8; x++) {
                for (int z = -2; z <= 9; z++) {
                    BlockPos pos = new BlockPos(OX + x, y, OZ + z);
                    HeroFilmShowcase.set(level, pos, Blocks.AIR.defaultBlockState());
                    HeroFilmShowcase.set(level, pos.above(), Blocks.AIR.defaultBlockState());
                    HeroFilmShowcase.set(level, pos.below(), Blocks.SMOOTH_STONE.defaultBlockState());
                }
            }
        }));
    }

    /** Drei Waffen nebeneinander, jede in ihrem Takt. */
    static void combos(Deque<Step> steps, int group) {
        Arm[] arms = ARMS[group];
        Set set = new Set();
        open(steps, set);
        steps.add(Step.once(minecraft -> {
            HeroMoves.devClock = 100.0f;
            for (int i = 0; i < arms.length; i++) {
                Puppet hero = HeroFilmShowcase.add(minecraft, set, new int[] {15, 0, 3}[i], (i - 1) * 2.7, 0.5, 26.0f);
                hero.hold(arms[i].item.isEmpty() ? ItemStack.EMPTY : item(arms[i].item), arms[i].speed);
            }
            // (sie schlagen nach links vorn: Dort braucht das Bild mehr Platz)
            RulerShowcase.look(minecraft, HeroFilmShowcase.at(set, new Vec3(-0.5, 1.85, 6.2)), HeroFilmShowcase.at(set, new Vec3(-0.5, 1.0, 0.0)));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.record("film_schau" + (group + 1), 104, f -> {
            HeroFilmShowcase.quiet(Minecraft.getInstance());
            for (int i = 0; i < arms.length; i++) {
                int since = f - 12;
                if (since >= 0 && since % arms[i].delay() == 0 && since / arms[i].delay() < arms[i].hits) {
                    HeroMovesShowcase.swing(set.cast.get(i));
                }
            }
        }, f -> 3, t -> {
            HeroMoves.devWay = Vec3.ZERO;
            HeroMoves.devClock = 101.0f + (float) t;
            set.cast.forEach(Puppet::setOldPosAndRot);
        }));
        end(steps, set);
    }

    /** Dieselben Hiebe durch die eigenen Augen, drei je Waffe. */
    static void own(Deque<Step> steps, int from, int to) {
        RulerShowcase.Stage stage = new RulerShowcase.Stage();
        HeroMovesShowcase.eyes(steps, stage);
        Arm[] all = java.util.Arrays.stream(ARMS).flatMap(java.util.Arrays::stream).toArray(Arm[]::new);
        for (int i = from; i < to; i++) {
            Arm arm = all[i];
            String name = arm.item.isEmpty() ? "faust" : arm.item;
            float[] start = {100.0f};
            steps.add(Step.server(level -> level.players().getFirst().setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, arm.item.isEmpty() ? ItemStack.EMPTY : item(arm.item))));
            steps.add(Step.waitTicks(16));
            steps.add(Step.record("film_ich_" + name, 14 + 3 * arm.delay() + 6, f -> {
                if (f == 0) {
                    start[0] = HeroMoves.devClock;
                }
                if (f >= 14 && (f - 14) % arm.delay() == 0 && (f - 14) / arm.delay() < 3) {
                    HeroMovesShowcase.swing(Minecraft.getInstance().player);
                }
            }, f -> f < 12 ? 1 : 3, t -> HeroMoves.devClock = start[0] + 0.01f + (float) t));
        }
    }

    private static void end(Deque<Step> steps, Set set) {
        steps.add(Step.once(minecraft -> HeroMoves.devWay = null));
        HeroFilmShowcase.close(steps, set);
    }

    /** Vier laufen auf der Stelle – vorwärts, rückwärts, nach links, nach rechts –, erst gehend, dann rennend, dann geduckt; dazu ein Sprung. */
    static void gaits(Deque<Step> steps, String weapon, String name) {
        Set set = new Set();
        open(steps, set);
        float[] yaws = {-90.0f, 90.0f, 0.0f, 180.0f};
        steps.add(Step.once(minecraft -> {
            HeroMoves.devClock = 100.0f;
            for (int i = 0; i < yaws.length; i++) {
                Puppet hero = HeroFilmShowcase.add(minecraft, set, new int[] {15, 0, 3, 7}[i], (i - 1.5) * 2.0, 0.5, yaws[i]);
                hero.hold(weapon.isEmpty() ? ItemStack.EMPTY : item(weapon), 1.6f);
            }
            RulerShowcase.look(minecraft, HeroFilmShowcase.at(set, new Vec3(0.0, 1.6, 5.6)), HeroFilmShowcase.at(set, new Vec3(0.0, 1.05, 0.0)));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.record(name, 132, f -> {
            HeroFilmShowcase.quiet(Minecraft.getInstance());
            for (int i = 0; i < yaws.length; i++) {
                Puppet hero = set.cast.get(i);
                hero.setSprinting(i == 0 && f >= 34 && f < 64);
                boolean ducks = f >= 74 && f < 104;
                hero.setPose(ducks ? Pose.CROUCHING : Pose.STANDING);
                hero.setShiftKeyDown(ducks);
            }
        }, f -> 3, t -> {
            double speed = t < 4 ? 0.0 : t < 34 ? 0.216 : t < 64 ? 0.281 : t < 74 ? 0.0 : t < 104 ? 0.065 : 0.0;
            HeroMoves.devWay = new Vec3(speed, 0.0, 0.0);
            HeroMoves.devClock = 101.0f + (float) t;
            for (int i = 0; i < set.cast.size(); i++) {
                Puppet hero = set.cast.get(i);
                // ein Sprung wie im Spiel: 0,42 Blöcke im ersten Tick, dann die Schwerkraft
                double u = t - 110.0 - i * 1.5;
                double now = height(u);
                hero.setPos(hero.getX(), set.stage.y + now, hero.getZ());
                hero.setOldPosAndRot();
                hero.yo = set.stage.y + height(u - 1.0);
                hero.setOnGround(now <= 0.0);
            }
        }));
        end(steps, set);
    }

    /** Kämpfen im Laufen: einer rennt vorwärts, einer weicht zurück, zwei gehen seitwärts – alle schlagen dabei Hieb auf Hieb, zuletzt aus dem Sprung. */
    static void fights(Deque<Step> steps, String weapon, float speed, String name) {
        Set set = new Set();
        open(steps, set);
        float[] yaws = {-90.0f, 90.0f, 0.0f, 180.0f};
        int delay = Math.max(6, Math.round(20.0f / speed));
        steps.add(Step.once(minecraft -> {
            HeroMoves.devClock = 100.0f;
            for (int i = 0; i < yaws.length; i++) {
                Puppet hero = HeroFilmShowcase.add(minecraft, set, new int[] {15, 0, 3, 7}[i], (i - 1.5) * 2.1, 0.5, yaws[i]);
                hero.hold(weapon.isEmpty() ? ItemStack.EMPTY : item(weapon), speed);
            }
            RulerShowcase.look(minecraft, HeroFilmShowcase.at(set, new Vec3(0.0, 1.7, 5.7)), HeroFilmShowcase.at(set, new Vec3(0.0, 1.1, 0.0)));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.record(name, 126, f -> {
            HeroFilmShowcase.quiet(Minecraft.getInstance());
            for (int i = 0; i < yaws.length; i++) {
                Puppet hero = set.cast.get(i);
                hero.setSprinting(i == 0 && f >= 54 && f < 92);
                boolean strikes = f >= 10 && f < 84 && (f - 10) % delay == 0 || f == 104 + i;
                if (strikes) {
                    HeroMovesShowcase.swing(hero);
                }
            }
        }, f -> 3, t -> {
            HeroMoves.devWay = new Vec3(t < 4 ? 0.0 : t < 54 ? 0.216 : t < 92 ? 0.281 : 0.12, 0.0, 0.0);
            HeroMoves.devClock = 101.0f + (float) t;
            for (int i = 0; i < set.cast.size(); i++) {
                Puppet hero = set.cast.get(i);
                double u = t - 97.0 - i;
                double now = height(u);
                hero.setPos(hero.getX(), set.stage.y + now, hero.getZ());
                hero.setOldPosAndRot();
                hero.yo = set.stage.y + height(u - 1.0);
                hero.setOnGround(now <= 0.0);
            }
        }));
        end(steps, set);
    }

    /** Wie hoch man {@code t} Ticks nach dem Absprung ist. */
    private static double height(double t) {
        if (t <= 0.0) {
            return 0.0;
        }
        double y = 0.0;
        double v = 0.42;
        for (double at = 0.0; at < t; at += 1.0) {
            y += v * Math.min(1.0, t - at);
            v = (v - 0.08) * 0.98;
        }
        return Math.max(0.0, y);
    }
}
