package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.court.Nobles;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.festival.ball.BallFloor;
import io.github.sirschrolli.kingdomsatwar.festival.ball.BallProbe;
import io.github.sirschrolli.kingdomsatwar.festival.ball.Balls;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Revel;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.Deque;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.Vec3;

/** Vorführungen zum Hofball: der Einzug, der Schreittanz, der Springtanz, mit einem Spieler, die Gäste von nahem, ein Gespräch und die beiden Zwischenfälle. */
final class BallShowcase {
    private static final int HALL = 40;

    private BallShowcase() {}

    private static ServerPlayer lord() {
        return CourtShowcase.LORD[0];
    }

    /** Im Festgewand: Krone und Wams statt der Rüstung (der Mantel kommt dazu, wenn er da ist). */
    static void dress(ServerPlayer lord) {
        lord.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.GEMSTONE_CROWN.get()));
        lord.setItemSlot(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, 0x24408F));
        lord.setItemSlot(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, 0x25232E));
        lord.setItemSlot(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS, 0x4A2E1B));
    }

    static void mantle(ServerPlayer lord) {
        WornAccessories.set(lord, WornAccessories.of(lord).with(AccessorySlot.CLOAK.first(), new ItemStack(Crowning.ROYAL_MANTLE.get())));
    }

    private static ItemStack dyed(Item item, int color) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
        return stack;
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
        CourtShowcase.town(steps, y, true, 1, BallShowcase::dress);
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
            mantle(lord());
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
        film(steps, y, "film_einzug", 330, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, -6.6, 1.1, 5.0), at(y, -5.2, 0.5, 2.5), t), HonourShowcase.mix(at(y, 7.0, 0.0, 2.4), at(y, 0.0, 0.0, 1.2), t)});
        steps.add(Step.screenshot("einzug_throngang"));
        film(steps, y, "film_verneigt", 200, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, -5.9, -1.2, 2.2), at(y, -5.3, 1.0, 1.9), t), at(y, -2.4, 0.0, 1.05)});
        steps.add(Step.screenshot("einzug_verneigt"));
        steps.add(leave());
    }

    // =====================================================================================
    // Der Tanz
    // =====================================================================================

    /** Der Tanz springt zu diesem Achtel, und von dort an wird gefilmt (im Protokoll steht, wo genau: So passt im Film die Musik dazu). */
    private static void dance(Deque<Step> steps, int[] y, String name, double beat, int ticks, IntConsumer every, DoubleFunction<Vec3[]> path) {
        steps.add(Step.once(minecraft -> server(() -> BallProbe.skip(lord(), beat - 0.6))));
        steps.add((minecraft, t) -> {
            server(BallShowcase::led);
            return t > 2;
        });
        film(steps, y, name, ticks, f -> {
            if (f == 0) {
                server(() -> KingdomsAtWar.LOGGER.info("[Showcase] {} beginnt bei Achtel {}", name, BallProbe.beat(lord())));
            }
            every.accept(f);
        }, path);
        steps.add(Step.screenshot(name.replace("film_", "tanz_")));
    }

    static void dance(Deque<Step> steps) {
        int[] y = new int[1];
        begin(steps, y, 6.0);
        steps.add(at2(y, 7.6, -2.4, 4.6, -2.0, 0.0, 0.6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("tanz_weit"));
        IntConsumer none = f -> { };
        dance(steps, y, "film_schreiten", 32.0, 228, none, t -> new Vec3[] {HonourShowcase.mix(at(y, 7.6, -2.6, 4.6), at(y, 6.4, 2.2, 3.2), t), at(y, -1.2, 0.0, 0.9)});
        dance(steps, y, "film_drehen", 64.0, 120, none, t -> new Vec3[] {HonourShowcase.mix(at(y, -6.6, 2.4, 4.0), at(y, -5.8, 0.9, 3.2), t), at(y, 0.8, 0.0, 0.7)});
        dance(steps, y, "film_verbeugen", 240.0, 116, none, t -> follow(y, 1, 3.5, 1.6));
        dance(steps, y, "film_springtanz", 256.0, 130, none, t -> new Vec3[] {HonourShowcase.mix(at(y, 6.9, 2.5, 3.5), at(y, 6.3, -1.9, 2.9), t), at(y, 0.2, 0.0, 1.0)});
        dance(steps, y, "film_tausch", 285.76, 110, none, t -> follow(y, 2, 3.5, 1.6));
        dance(steps, y, "film_wirbel", 315.52, 110, none, t -> new Vec3[] {HonourShowcase.mix(at(y, 1.9, 2.5, 6.6), at(y, -1.3, 2.3, 7.0), t), at(y, 0.0, 0.3, 0.4)});
        dance(steps, y, "film_schluss", 352.72, 236, none, t -> new Vec3[] {HonourShowcase.mix(at(y, 6.4, -2.4, 3.0), at(y, 7.6, 1.7, 4.2), t), at(y, -0.2, 0.0, 0.9)});
        steps.add(leave());
    }

    /** Der festlich geschmückte Saal, ehe die Gäste da sind: vom Tor hinauf zum Thron. */
    static void hall(Deque<Step> steps) {
        int[] y = new int[1];
        begin(steps, y, -2.0);
        film(steps, y, "film_saal", 110, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 7.4, 0.9, 2.3), at(y, 2.6, -0.5, 2.9), t), HonourShowcase.mix(at(y, -4.0, -0.6, 2.4), at(y, -8.0, 0.0, 3.5), t)});
        steps.add(Step.screenshot("saal"));
        steps.add(HonourShowcase.look(y, 3.0, 3.0, HALL + 2.0, -4.6, 2.2, HALL - 1.0));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("saal_leuchter"));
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
        return follow(y, pair, all.get(pair * 2).position(), all.get(pair * 2 + 1).position(), far, high);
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
        dance(steps, y, "film_gastgeber", 96.0, 180, moves, t -> host(y, 3.5, 3.3));
        dance(steps, y, "film_mittanz", 300.64, 150, moves, t -> host(y, 3.5, 1.7));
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
        // (innen im Kreis ist Platz: Von dort aus schwenkt sie mit dem Paar mit; weiter außen ginge das nächste Paar mitten durch sie hindurch)
        Vec3 in = floor.center().subtract(middle).multiply(1.0, 0.0, 1.0);
        Vec3 from = middle.add(in.normalize().scale(Math.min(far, in.length() + 0.35)));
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
        film(steps, y, "film_reden", 160, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 8.4, -2.0, 2.9), at(y, 6.6, 1.8, 2.3), t), HonourShowcase.mix(at(y, 0.0, 1.6, 1.0), at(y, 0.0, -1.2, 1.1), t)});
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
            BallProbe.clear(lord(), floor.center(), 3.6);
        }));
        steps.add(Step.waitTicks(70));
        steps.add(Step.server(level -> {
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
        steps.add(Step.waitTicks(70));
        film(steps, y, "film_streit", 190, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 2.3, 0.8, 1.95), at(y, 2.25, -0.6, 1.75), t), at(y, 0.0, 0.0, 1.25)});
        steps.add(Step.screenshot("streit"));
        steps.add(Step.once(minecraft -> server(() -> Balls.answered(lord(), BallProbe.quarrellers(lord().getUUID()).getFirst(), 2))));
        film(steps, y, "film_versoehnt", 90, f -> { }, t -> new Vec3[] {HonourShowcase.mix(at(y, 2.25, -0.6, 1.75), at(y, 2.3, -1.0, 1.85), t), at(y, 0.0, 0.0, 1.25)});
        steps.add(leave());
    }
}
