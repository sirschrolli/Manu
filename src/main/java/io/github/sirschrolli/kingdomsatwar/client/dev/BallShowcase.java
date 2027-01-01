package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.court.Nobles;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.festival.ball.BallFloor;
import io.github.sirschrolli.kingdomsatwar.festival.ball.BallProbe;
import io.github.sirschrolli.kingdomsatwar.festival.ball.Balls;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Revel;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.Deque;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Vorführungen zum Hofball: der Einzug, der Schreittanz, der Springtanz, mit einem Spieler, die Gäste von nahem, ein Gespräch und die beiden Zwischenfälle. */
final class BallShowcase {
    private static final int HALL = 40;

    private BallShowcase() {}

    private static ServerPlayer lord() {
        return CourtShowcase.LORD[0];
    }

    private static void server(Runnable run) {
        Minecraft.getInstance().getSingleplayerServer().execute(run);
    }

    /** Eine Stelle im Saal: so weit von der Mitte der Tanzfläche zur Tür hin, nach rechts (vom Thron aus), über dem Boden. */
    private static Vec3 at(int[] y, double along, double side, double up) {
        BallFloor floor = Balls.floor(lord().getUUID());
        Vec3 center = floor == null ? new Vec3(HonourShowcase.OX + 0.5, y[0] + 3.0, HonourShowcase.OZ + HALL) : floor.center();
        Vec3 a = floor == null ? new Vec3(0.0, 0.0, -1.0) : floor.along();
        Vec3 b = floor == null ? new Vec3(1.0, 0.0, 0.0) : floor.beside();
        return center.add(a.scale(along)).add(b.scale(side)).add(0.0, up, 0.0).subtract(HonourShowcase.OX, y[0], HonourShowcase.OZ);
    }

    private static void film(Deque<Step> steps, int[] y, String name, int ticks, IntConsumer every, DoubleFunction<Vec3[]> path) {
        HonourShowcase.film(steps, y, name, ticks, every, path);
    }

    /** Abends im Thronsaal; der Gastgeber sitzt auf seinem Thron, und die Gäste kommen ({@code beat}: −2 mit Einzug, −1 sie sind schon da, sonst tanzen sie schon ab diesem Achtel). */
    private static void begin(Deque<Step> steps, int[] y, double beat) {
        CourtShowcase.town(steps, y, true);
        steps.add(HonourShowcase.look(y, 0.5, 5.6, HALL - 6.0, 0.5, 3.0, HALL + 6.0));
        steps.add(Step.command("time set 13600"));
        steps.add(Step.waitTicks(50));
        steps.add(Step.waitForChunks(900));
        steps.add(Step.command("kill @e[type=item]"));
        steps.add(Step.server(level -> {
            Nobles.swear(lord(), "goldbach", null);
            Nobles.swear(lord(), "schwanau", null);
            Goodwill.set(level, Realm.byId("eisenmark"), lord().getUUID(), 30);
            Goodwill.set(level, Realm.byId("rabenstein"), lord().getUUID(), -25);
            BlockPos throne = new BlockPos(HonourShowcase.OX, y[0] + 4, HonourShowcase.OZ + HALL + 8);
            lord().stopRiding();
            SeatEntity.sit(level, throne, ModBlocks.THRONE.get().seatHeight(), Direction.NORTH, lord());
            Component why = Balls.invite(lord(), true);
            BallFloor floor = Balls.floor(lord().getUUID());
            KingdomsAtWar.LOGGER.info("[Showcase] Ball: {} {}", why == null ? "beginnt" : why.getString(), floor);
            if (beat >= -1.0) {
                Balls.hurry(lord(), beat);
            }
        }));
        steps.add((minecraft, t) -> t > 100 || Balls.floor(lord().getUUID()) != null);
        steps.add(Step.waitTicks(30));
    }

    private static Step leave() {
        return Step.server(level -> {
            Balls.reset(level.getServer());
            ShowcaseGuest.leave(level, lord());
        });
    }

    // =====================================================================================
    // Der Einzug
    // =====================================================================================

    static void entry(Deque<Step> steps) {
        int[] y = new int[1];
        begin(steps, y, -2.0);
        film(steps, y, "film_einzug", 300, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, -5.2, 1.9, 2.5), at(y, -4.4, 1.5, 2.1), t), HonourShowcase.mix(at(y, 6.0, 0.0, 1.5), at(y, 2.0, 0.0, 1.2), t)});
        steps.add(Step.screenshot("einzug_throngang"));
        film(steps, y, "film_verneigt", 200, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, -2.6, -3.4, 1.9), at(y, -3.8, -3.2, 1.8), t), at(y, -4.0, 0.0, 1.0)});
        steps.add(Step.screenshot("einzug_verneigt"));
        steps.add(leave());
    }

    // =====================================================================================
    // Der Tanz
    // =====================================================================================

    static void dance(Deque<Step> steps) {
        int[] y = new int[1];
        begin(steps, y, 6.0);
        steps.add(at2(y, 7.0, -3.6, 4.2, -1.0, 0.0, 0.8));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("tanz_weit"));
        film(steps, y, "film_schreiten", 200, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 7.0, -3.6, 4.2), at(y, 6.0, 3.4, 3.4), t), at(y, -0.5, 0.0, 0.9)});
        film(steps, y, "film_nahe", 130, f -> { }, t -> follow(y, 0, 2.6, 1.5));
        steps.add(Step.screenshot("tanz_paar"));
        steps.add(Step.once(minecraft -> server(() -> BallProbe.skip(lord(), 66.0))));
        steps.add(Step.waitTicks(4));
        film(steps, y, "film_drehen", 150, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 5.6, 3.2, 2.9), at(y, 5.0, 2.2, 2.4), t), at(y, 0.4, 0.0, 0.9)});
        steps.add(Step.screenshot("tanz_drehen"));
        steps.add(Step.once(minecraft -> server(() -> BallProbe.skip(lord(), 241.0))));
        steps.add(Step.waitTicks(4));
        film(steps, y, "film_springtanz", 260, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 6.4, -3.3, 3.2), at(y, 5.2, 0.4, 2.2), t), at(y, 0.0, 0.0, 1.0)});
        steps.add(Step.screenshot("tanz_sprung"));
        film(steps, y, "film_tausch", 200, f -> { }, t -> follow(y, 1, 3.1, 1.6));
        steps.add(Step.screenshot("tanz_tausch"));
        steps.add(Step.once(minecraft -> server(() -> BallProbe.skip(lord(), 364.0))));
        steps.add(Step.waitTicks(4));
        film(steps, y, "film_schluss", 160, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 6.2, 3.3, 2.7), at(y, 5.0, 1.0, 2.1), t), at(y, 0.0, 0.0, 1.0)});
        steps.add(leave());
    }

    private static Step at2(int[] y, double a, double s, double u, double ta, double ts, double tu) {
        return Step.once(minecraft -> HonourShowcase.eye(y, at(y, a, s, u), at(y, ta, ts, tu)));
    }

    /** Die Kamera geht neben einem Paar her, innen vor ihm. */
    private static Vec3[] follow(int[] y, int pair, double far, double high) {
        List<RevellerEntity> all = BallProbe.guests(lord().getUUID());
        BallFloor floor = Balls.floor(lord().getUUID());
        if (floor == null || all.size() < pair * 2 + 2) {
            return new Vec3[] {at(y, 5.0, 0.0, 2.0), at(y, 0.0, 0.0, 1.0)};
        }
        Vec3 middle = all.get(pair * 2).position().add(all.get(pair * 2 + 1).position()).scale(0.5);
        Vec3 in = floor.center().subtract(middle).multiply(1.0, 0.0, 1.0);
        Vec3 side = new Vec3(in.z, 0.0, -in.x).normalize();
        Vec3 from = middle.add(in.normalize().scale(far * 0.8)).add(side.scale(-far * 0.62));
        return new Vec3[] {from.add(0.0, high, 0.0).subtract(HonourShowcase.OX, y[0], HonourShowcase.OZ), middle.add(0.0, 1.05, 0.0).subtract(HonourShowcase.OX, y[0], HonourShowcase.OZ)};
    }

    /** Der Gastgeber tanzt mit der Herzogin. */
    static void host(Deque<Step> steps) {
        int[] y = new int[1];
        begin(steps, y, -1.0);
        steps.add(Step.server(level -> {
            RevellerEntity with = BallProbe.guests(lord().getUUID()).stream().filter(who -> who.garb().equals("rabenstein|r")).findFirst().orElse(BallProbe.guests(lord().getUUID()).get(1));
            lord().stopRiding();
            BallFloor floor = Balls.floor(lord().getUUID());
            lord().snapTo(floor.center().x, floor.center().y, floor.center().z, 0.0f, 0.0f);
            KingdomsAtWar.LOGGER.info("[Showcase] sie tanzt mit ihm: {}", BallProbe.ask(lord(), with));
            Balls.hurry(lord(), 8.0);
        }));
        IntConsumer moves = f -> server(BallShowcase::led);
        steps.add((minecraft, t) -> {
            server(BallShowcase::led);
            return t > 30;
        });
        film(steps, y, "film_gastgeber", 180, moves, t -> host(y, 2.9, 1.7));
        steps.add(Step.screenshot("tanz_gastgeber"));
        steps.add(Step.once(minecraft -> server(() -> BallProbe.skip(lord(), 256.0))));
        steps.add((minecraft, t) -> {
            server(BallShowcase::led);
            return t > 6;
        });
        film(steps, y, "film_gastgeber_springt", 190, moves, t -> host(y, 3.1, 1.8));
        steps.add(Step.screenshot("tanz_gastgeber_springt"));
        steps.add(leave());
    }

    /** Was sonst das Spiel des Spielers macht: Er bleibt auf seinem Platz. */
    private static void led() {
        Revel revel = Revel.of(lord());
        if (revel.is(Revel.Kind.BALL)) {
            var step = revel.step(lord().level().getGameTime() - revel.since());
            lord().snapTo(step.at().x, step.at().y, step.at().z, step.yaw(), 0.0f);
            lord().setYHeadRot(step.yaw());
            lord().setYBodyRot(step.yaw());
            lord().setOnGround(true);
        }
    }

    private static Vec3[] host(int[] y, double far, double high) {
        Revel revel = Revel.of(lord());
        for (int i = 0; revel.is(Revel.Kind.BALL) && i < BallProbe.guests(lord().getUUID()).size(); i++) {
            if (BallProbe.guests(lord().getUUID()).get(i).slot() == revel.slot()) {
                return follow(y, i / 2, lord().position(), BallProbe.guests(lord().getUUID()).get(i ^ 1).position(), far, high);
            }
        }
        return new Vec3[] {at(y, 5.0, 0.0, 2.0), at(y, 0.0, 0.0, 1.0)};
    }

    private static Vec3[] follow(int[] y, int pair, Vec3 one, Vec3 two, double far, double high) {
        BallFloor floor = Balls.floor(lord().getUUID());
        Vec3 middle = one.add(two).scale(0.5);
        Vec3 in = floor.center().subtract(middle).multiply(1.0, 0.0, 1.0);
        Vec3 side = new Vec3(in.z, 0.0, -in.x).normalize();
        Vec3 from = middle.add(in.normalize().scale(far * 0.8)).add(side.scale(-far * 0.62));
        return new Vec3[] {from.add(0.0, high, 0.0).subtract(HonourShowcase.OX, y[0], HonourShowcase.OZ), middle.add(0.0, 1.05, 0.0).subtract(HonourShowcase.OX, y[0], HonourShowcase.OZ)};
    }

    // =====================================================================================
    // Reden, trinken, streiten
    // =====================================================================================

    /** Jeder Herrscher von nahem, dann ein Gespräch. */
    static void talk(Deque<Step> steps) {
        int[] y = new int[1];
        begin(steps, y, -1.0);
        steps.add(Step.waitTicks(90));
        film(steps, y, "film_reden", 160, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 6.0, 0.6, 2.2), at(y, 3.4, -0.6, 1.9), t), HonourShowcase.mix(at(y, -2.0, 3.4, 1.2), at(y, -2.0, -3.4, 1.2), t)});
        for (int i = 0; i < 8; i++) {
            int number = i;
            steps.add(Step.command("tick freeze"));
            steps.add(Step.once(minecraft -> {
                List<RevellerEntity> all = BallProbe.guests(lord().getUUID());
                if (number < all.size()) {
                    RevellerEntity who = all.get(number);
                    Vec3 ahead = Vec3.directionFromRotation(0.0f, who.yBodyRot + 24.0f);
                    Vec3 rel = who.position().subtract(HonourShowcase.OX, y[0], HonourShowcase.OZ);
                    HonourShowcase.eye(y, rel.add(ahead.scale(2.5)).add(0.0, 1.55, 0.0), rel.add(0.0, 1.12, 0.0));
                }
            }));
            steps.add(Step.waitTicks(7));
            steps.add(Step.screenshot("gast_" + i));
            steps.add(Step.command("tick unfreeze"));
            steps.add(Step.waitTicks(3));
        }
        steps.add(Step.server(level -> {
            ServerPlayer me = level.getServer().getPlayerList().getPlayer(Minecraft.getInstance().player.getUUID());
            RevellerEntity king = BallProbe.guests(lord().getUUID()).stream().filter(who -> who.garb().equals("eisenmark|r")).findFirst().orElseThrow();
            Goodwill.set(level, Realm.byId("eisenmark"), me.getUUID(), 30);
            Balls.talk(me, king);
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("gespraech"));
        steps.add(Step.server(level -> {
            ServerPlayer me = level.getServer().getPlayerList().getPlayer(Minecraft.getInstance().player.getUUID());
            RevellerEntity king = BallProbe.guests(lord().getUUID()).stream().filter(who -> who.garb().equals("eisenmark|r")).findFirst().orElseThrow();
            Balls.answered(me, king, 0);
        }));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("gespraech_lob"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(leave());
    }

    static void cup(Deque<Step> steps) {
        int[] y = new int[1];
        begin(steps, y, -1.0);
        steps.add(Step.server(level -> {
            lord().stopRiding();
            BallFloor floor = Balls.floor(lord().getUUID());
            lord().snapTo(floor.center().x, floor.center().y, floor.center().z, 180.0f, 0.0f);
            lord().setYHeadRot(180.0f);
            lord().setYBodyRot(180.0f);
            Balls.trouble(lord(), "gift");
            BallProbe.hurryTrouble(lord());
        }));
        steps.add(Step.waitTicks(16));
        film(steps, y, "film_kelch", 150, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 1.9, -2.6, 1.9), at(y, 1.7, -1.9, 1.75), t), at(y, 1.0, 0.0, 1.35)});
        steps.add(Step.screenshot("kelch"));
        steps.add(Step.once(minecraft -> server(() -> Balls.answered(lord(), BallProbe.stranger(lord().getUUID()), 1))));
        film(steps, y, "film_gefasst", 150, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 2.6, -3.0, 2.0), at(y, 2.0, -3.2, 2.2), t), at(y, 1.4, 0.0, 1.1)});
        steps.add(Step.screenshot("kelch_gefasst"));
        steps.add(leave());
    }

    static void quarrel(Deque<Step> steps) {
        int[] y = new int[1];
        begin(steps, y, -1.0);
        steps.add(Step.server(level -> {
            Balls.trouble(lord(), "streit");
            BallProbe.hurryTrouble(lord());
        }));
        steps.add(Step.waitTicks(24));
        film(steps, y, "film_streit", 190, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 3.4, 0.9, 1.9), at(y, 2.7, -0.7, 1.7), t), at(y, 0.0, 0.0, 1.2)});
        steps.add(Step.screenshot("streit"));
        steps.add(Step.once(minecraft -> server(() -> Balls.answered(lord(), BallProbe.quarrellers(lord().getUUID()).getFirst(), 2))));
        film(steps, y, "film_versoehnt", 90, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 2.7, -0.7, 1.7), at(y, 3.2, -1.2, 1.8), t), at(y, 0.0, 0.0, 1.2)});
        steps.add(leave());
    }
}
