package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.HeroFilmShowcase.Set;
import io.github.sirschrolli.kingdomsatwar.client.dev.HeroMovesShowcase.Puppet;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Drei Fassungen der Spielerbewegungen zur Auswahl (2.0, nach dem Urteil vom 31.12.): dieselbe Szene – stehen, gehen, rennen, das Schwert ziehen, vier Hiebe –
 * mit 60 echten Bildern je Sekunde.
 */
final class MoveStylesShowcase {
    private MoveStylesShowcase() {}

    private static final int GO = 8;
    private static final int RUN = 36;
    private static final int STOP = 74;
    private static final int DRAW = 82;
    private static final int[] BLOWS = {94, 107, 120, 133};
    private static final int END = 160;

    /** Wo er in jedem Tick ist (nach Osten). */
    private static double[] way() {
        double[] x = new double[END + 3];
        double speed = 0.0;
        x[0] = -12.0;
        for (int f = 1; f < x.length; f++) {
            double want = f < GO ? 0.0 : f < RUN ? 0.216 : f < STOP ? 0.281 : 0.0;
            speed += (want - speed) * (want > speed ? 0.35 : 0.30);
            x[f] = x[f - 1] + (speed < 0.004 ? 0.0 : speed);
        }
        return x;
    }

    /** Erst von der Seite (alles), dann die Hiebe noch einmal schräg von vorn. */
    static void scene(Deque<Step> steps, String style) {
        scene(steps, style, 0, false);
        front(steps, style);
    }

    static void side(Deque<Step> steps, String style) {
        scene(steps, style, 0, false);
    }

    static void front(Deque<Step> steps, String style) {
        scene(steps, style, 80, true);
    }

    private static void scene(Deque<Step> steps, String style, int from, boolean front) {
        Set set = new Set();
        HeroFilmShowcase.open(steps, set);
        steps.add(Step.server(level -> {
            int y = (int) Math.floor(set.stage.y);
            for (int x = -20; x <= 20; x++) {
                for (int z = 1; z <= 9; z++) {
                    BlockPos pos = new BlockPos(OX + x, y, OZ + z);
                    if (!level.getBlockState(pos).isAir()) {
                        HeroFilmShowcase.set(level, pos, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }));
        double[] way = way();
        double end = way[END];
        HeroFilmShowcase.foe(steps, set, 0, end + 2.05, 0.45, 90.0f, 60.0f);
        steps.add(Step.once(minecraft -> {
            HeroMoves.devMoves("held/stil_" + style);
            HeroMoves.devClock = 100.0f;
            HeroFilmShowcase.add(minecraft, set, 15, way[from], 0.5, -90.0f);
            RulerShowcase.look(minecraft, HeroFilmShowcase.at(set, front ? FRONT_EYE.add(end, 0.0, 0.0) : eye(way, end, 0.0)),
                    HeroFilmShowcase.at(set, front ? FRONT_AIM.add(end, 0.0, 0.0) : aim(way, end, 0.0)));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.record((front ? "film_vorn_" : "film_stil_") + style, END - from, tick -> {
            int f = tick + from;
            Puppet hero = set.cast.getFirst();
            HeroFilmShowcase.quiet(Minecraft.getInstance());
            hero.setSprinting(way[f + 1] - way[f] > 0.23 && f >= RUN);
            if (f == DRAW) {
                hero.hold(HeroMovesShowcase.item("steel_sword"), 1.6f);
            }
            for (int i = 0; i < BLOWS.length; i++) {
                if (f == BLOWS[i]) {
                    HeroMovesShowcase.swing(hero);
                }
                if (f == BLOWS[i] + 2) {
                    boolean last = i == BLOWS.length - 1;
                    var server = Minecraft.getInstance().getSingleplayerServer();
                    server.execute(() -> {
                        if (server.overworld().getEntity(set.foes[0]) instanceof LivingEntity foe && foe.isAlive()) {
                            foe.setInvulnerableTime(0);
                            foe.damageCooldownTime = 0;
                            foe.hurtServer(server.overworld(), server.overworld().damageSources().generic(), last ? 200.0f : 6.0f);
                            foe.setDeltaMovement(last ? 0.2 : 0.03, 0.0, 0.0);
                        }
                    });
                }
            }
        }, f -> 3, at -> {
            double t = at + from;
            // (als Spieler tickt er auch in der stehenden Welt: Ort und Tempo stehen darum für jedes Bild fest)
            Puppet hero = set.cast.getFirst();
            hero.setPos(OX + x(way, t), set.stage.y, OZ + 0.5);
            hero.setOldPosAndRot();
            HeroMoves.devWay = new Vec3(x(way, t + 0.5) - x(way, t - 0.5), 0.0, 0.0);
            HeroMoves.devClock = 101.0f + (float) t;
            RulerShowcase.look(Minecraft.getInstance(), HeroFilmShowcase.at(set, front ? FRONT_EYE.add(end, 0.0, 0.0) : eye(way, end, t)),
                    HeroFilmShowcase.at(set, front ? FRONT_AIM.add(end, 0.0, 0.0) : aim(way, end, t)));
        }));
        steps.add(Step.once(minecraft -> {
            HeroMoves.devWay = null;
            HeroMoves.devMoves("held/held");
            set.cast.forEach(p -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        }));
        HeroFilmShowcase.close(steps, set);
    }

    /** Schräg von vorn, über die Schulter des Untoten. */
    private static final Vec3 FRONT_EYE = new Vec3(3.05, 1.75, 2.05);
    private static final Vec3 FRONT_AIM = new Vec3(0.15, 0.95, 0.35);

    private static double x(double[] way, double t) {
        double c = Math.clamp(t, 0.0, way.length - 1.001);
        int i = (int) c;
        return way[i] + (way[i + 1] - way[i]) * (c - i);
    }

    private static double soft(double k) {
        double u = Math.clamp(k, 0.0, 1.0);
        return u * u * (3.0 - 2.0 * u);
    }

    private static Vec3 eye(double[] way, double end, double t) {
        double x = x(way, t);
        Vec3 beside = new Vec3(x + 0.9, 1.2, 3.3);
        Vec3 fight = new Vec3(end + 1.55, 1.40, 3.25);
        return beside.lerp(fight, soft((t - 70.0) / 22.0));
    }

    private static Vec3 aim(double[] way, double end, double t) {
        return new Vec3(x(way, t) + 0.2, 0.98, 0.5).lerp(new Vec3(end + 0.85, 1.02, 0.4), soft((t - 70.0) / 22.0));
    }
}
