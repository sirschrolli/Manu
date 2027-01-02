package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.embassy.Embargoes;
import io.github.sirschrolli.kingdomsatwar.embassy.Embassies;
import io.github.sirschrolli.kingdomsatwar.embassy.Gifts;
import io.github.sirschrolli.kingdomsatwar.embassy.Smugglers;
import io.github.sirschrolli.kingdomsatwar.embassy.Wards;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenEnvoyPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.Deque;
import java.util.List;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Vorführungen zu den Gesandtschaften: der Zug mit der Truhe, die Gabe, das Geschenk vor dem Gesandten eines Reichs, und das Mündel. */
final class EmbassyShowcase {
    private static final int HALL = 40;
    private static final Realm REALM = Realm.EISENMARK;

    private EmbassyShowcase() {}

    private static ServerPlayer lord() {
        return CourtShowcase.LORD[0];
    }

    private static MinecraftServer server() {
        return Minecraft.getInstance().getSingleplayerServer();
    }

    private static Town town() {
        return Towns.of(server()).byOwner(lord().getUUID());
    }

    private static Vec3 rel(int[] y, Vec3 at) {
        return at.subtract(HonourShowcase.OX, y[0], HonourShowcase.OZ);
    }

    private static void film(Deque<Step> steps, int[] y, String name, int ticks, DoubleFunction<Vec3[]> path) {
        HonourShowcase.film(steps, y, name, ticks, f -> { }, path);
    }

    private static void stand(ServerPlayer who, double x, double y, double z, float yaw) {
        who.stopRiding();
        who.snapTo(x, y, z, yaw, 0.0f);
        who.setYHeadRot(yaw);
        who.setYBodyRot(yaw);
        who.setOnGround(true);
    }

    private static void begin(Deque<Step> steps, int[] y) {
        CourtShowcase.town(steps, y, true, 1, BallShowcase::dress);
        steps.add(Step.command("time set 2400"));
        steps.add(Step.command("kill @e[type=item]"));
        steps.add(Step.server(level -> {
            BallShowcase.mantle(lord());
            Goodwill.set(level, REALM, lord().getUUID(), 70);
            stand(lord(), HonourShowcase.OX + 0.5, y[0], HonourShowcase.OZ + 4.5, 180.0f);
        }));
        steps.add(Step.waitTicks(30));
    }

    private static Step leave() {
        return Step.server(level -> {
            Embassies.reset(level.getServer());
            Wards.reset(level.getServer());
            Gifts.reset(level.getServer());
            Smugglers.stop();
            Smugglers.around = 0;
            Embargoes.reset(level.getServer());
            Embassies.edge = 58.0;
            ShowcaseGuest.leave(level, lord());
        });
    }

    /** Ein Zug kommt ins Dorf, stellt die Truhe vor dem Banner ab, und der Burgherr sucht sich etwas aus. */
    static void visit(Deque<Step> steps) {
        int[] y = new int[1];
        begin(steps, y);
        steps.add(Step.server(level -> {
            Embassies.edge = 27.0;
            KingdomsAtWar.LOGGER.info("[Showcase] Gesandtschaft unterwegs: {}", Embassies.send(lord(), town(), REALM, false, -Math.PI / 2.0));
        }));
        steps.add((minecraft, t) -> t > 60 || !Embassies.cast(lord().getUUID()).isEmpty());
        steps.add(Step.waitTicks(20));
        film(steps, y, "film_zug", 200, t -> new Vec3[] {off(y, HonourShowcase.mix(new Vec3(5.6, 1.5, 3.6), new Vec3(1.2, 1.9, 5.2), t)), off(y, new Vec3(1.2, 0.8, 0.0))});
        steps.add(Step.screenshot("zug"));
        steps.add((minecraft, t) -> t > 700 || Embassies.stage(lord().getUUID()).equals("WAITS"));
        steps.add(Step.server(level -> {
            // der Burgherr steht schräg vor der Truhe und schaut den Gesandten an
            Vec3 at = off(y, new Vec3(2.5, 0.0, 2.5)).add(HonourShowcase.OX, 0.0, HonourShowcase.OZ);
            Vec3 to = Embassies.cast(lord().getUUID()).getFirst().position();
            stand(lord(), at.x, y[0], at.z, (float) Math.toDegrees(Math.atan2(to.z - at.z, to.x - at.x)) - 90.0f);
        }));
        steps.add(Step.waitTicks(50));
        film(steps, y, "film_wartet", 90, t -> new Vec3[] {off(y, HonourShowcase.mix(new Vec3(-2.6, 1.9, 4.0), new Vec3(-1.6, 1.8, 4.2), t)), off(y, new Vec3(1.1, 1.0, 0.3))});
        steps.add(Step.server(level -> {
            // das Fenster (für die Kamera: als stünde sie an seiner Stelle)
            ServerPlayer me = server().getPlayerList().getPlayer(Minecraft.getInstance().player.getUUID());
            Embassies.peek(me, lord().getUUID());
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("fenster_gabe"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> server().execute(() -> Embassies.answered(lord(), (RevellerEntity) Embassies.cast(lord().getUUID()).getFirst(), 2))));
        film(steps, y, "film_truhe", 110, t -> new Vec3[] {off(y, HonourShowcase.mix(new Vec3(-1.5, 1.8, 2.6), new Vec3(-0.6, 2.0, 3.0), t)), off(y, new Vec3(0.3, 0.95, 0.0))});
        steps.add(Step.screenshot("truhe"));
        steps.add((minecraft, t) -> t > 200 || Embassies.stage(lord().getUUID()).equals("LEAVES"));
        steps.add(Step.waitTicks(40));
        film(steps, y, "film_abschied", 120, t -> new Vec3[] {off(y, HonourShowcase.mix(new Vec3(4.8, 1.7, -4.0), new Vec3(-4.6, 2.2, -4.4), t)), off(y, new Vec3(0.9, 0.8, 0.0))});
        steps.add(leave());
    }

    /** Von der Truhe aus gerechnet: so weit in Laufrichtung (x), so hoch (y), so weit vor ihre schöne Seite (z). */
    private static Vec3 off(int[] y, Vec3 by) {
        List<Entity> cast = Embassies.cast(lord().getUUID()).size() == 4 ? Embassies.cast(lord().getUUID()) : Smugglers.cast(lord().getUUID());
        if (cast.size() == 4) {
            last = rel(y, cast.get(3).position());
            lastYaw = cast.get(3).getYRot();
        }
        Vec3 along = Vec3.directionFromRotation(0.0f, lastYaw);
        return last.add(along.x * by.x + along.z * by.z, by.y, along.z * by.x - along.x * by.z);
    }

    private static float lastYaw;

    private static Vec3 last = Vec3.ZERO;


    /** Nachts: Schmuggler schleichen vorbei, der Burgherr stellt sie, und sie rennen davon. */
    static void smugglers(Deque<Step> steps) {
        int[] y = new int[1];
        begin(steps, y);
        steps.add(Step.command("time set 17500"));
        steps.add(Step.once(minecraft -> minecraft.options.gamma().set(1.0)));
        steps.add(Step.server(level -> {
            // die Bäume im Norden stünden der Kamera im Weg
            for (BlockPos pos : BlockPos.betweenClosed(HonourShowcase.OX - 27, y[0], HonourShowcase.OZ - 32, HonourShowcase.OX + 27, y[0] + 15, HonourShowcase.OZ - 13)) {
                if (level.getBlockState(pos).is(net.minecraft.tags.BlockTags.LOGS) || level.getBlockState(pos).is(net.minecraft.tags.BlockTags.LEAVES)) {
                    level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                }
            }
            // (sonst käme ausgerechnet jetzt noch eine ganz gewöhnliche Gesandtschaft)
            Goodwill.set(level, REALM, lord().getUUID(), 0);
            Embassies.reset(level.getServer());
            Embassies.edge = 26.0;
            Smugglers.around = 1;
            Embargoes.impose(level, lord().getUUID(), REALM);
            KingdomsAtWar.LOGGER.info("[Showcase] Schmuggler unterwegs: {}", Smugglers.send(lord(), town(), REALM, -2.5));
        }));
        steps.add((minecraft, t) -> t > 60 || !Smugglers.cast(lord().getUUID()).isEmpty());
        steps.add(Step.waitTicks(30));
        film(steps, y, "film_schleichen", 180, t -> new Vec3[] {off(y, HonourShowcase.mix(new Vec3(5.4, 1.4, 3.4), new Vec3(1.0, 1.7, 5.0), t)), off(y, new Vec3(1.2, 0.85, 0.0))});
        steps.add(Step.server(level -> {
            Vec3 at = Smugglers.cast(lord().getUUID()).getFirst().position();
            Vec3 ahead = Vec3.directionFromRotation(0.0f, Smugglers.cast(lord().getUUID()).getFirst().getYRot());
            stand(lord(), at.x + ahead.x * 2.4, at.y, at.z + ahead.z * 2.4, Smugglers.cast(lord().getUUID()).getFirst().getYRot() + 180.0f);
            Smugglers.talk(lord(), Smugglers.cast(lord().getUUID()).getFirst());
        }));
        steps.add(Step.waitTicks(16));
        film(steps, y, "film_gestellt", 80, t -> new Vec3[] {off(y, HonourShowcase.mix(new Vec3(-1.4, 1.9, 4.4), new Vec3(-0.4, 1.8, 4.6), t)), off(y, new Vec3(1.9, 1.05, 0.0))});
        steps.add(Step.server(level -> Smugglers.peek(server().getPlayerList().getPlayer(Minecraft.getInstance().player.getUUID()), lord().getUUID())));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("fenster_schmuggler"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.hud(false));
        steps.add(Step.server(level -> Smugglers.answered(lord(), (RevellerEntity) Smugglers.cast(lord().getUUID()).getFirst(), 0)));
        film(steps, y, "film_davon", 90, t -> new Vec3[] {off(y, HonourShowcase.mix(new Vec3(-1.2, 2.3, 4.8), new Vec3(-1.6, 2.9, 6.0), t)), off(y, new Vec3(1.2, 0.7, 0.0))});
        steps.add(leave());
    }

    /** Im Saal eines Reichs: das Fenster des Gesandten mit den neuen Angeboten, und die Prunktruhe geht vor ihm auf. */
    static void gift(Deque<Step> steps) {
        int[] y = new int[1];
        RealmEnvoyEntity[] envoy = new RealmEnvoyEntity[1];
        begin(steps, y);
        steps.add(Step.server(level -> {
            envoy[0] = Envoys.REALM_ENVOY.get().create(level, EntitySpawnReason.EVENT);
            envoy[0].snapTo(HonourShowcase.OX + 0.5, y[0] + 1.07, HonourShowcase.OZ + HALL + 3.0, 180.0f, 0.0f);
            envoy[0].setRealm(REALM);
            envoy[0].setHome(envoy[0].blockPosition());
            level.addFreshEntity(envoy[0]);
            stand(lord(), HonourShowcase.OX + 0.5, y[0] + 1.07, HonourShowcase.OZ + HALL - 0.6, 0.0f);
            Coins.give(lord(), 3000);
            ServerPlayer me = server().getPlayerList().getPlayer(Minecraft.getInstance().player.getUUID());
            Goodwill.set(level, REALM, me.getUUID(), 24);
            Coins.give(me, 2000);
        }));
        steps.add(HonourShowcase.look(y, 3.4, 3.0, HALL - 1.4, 0.5, 1.9, HALL + 1.6));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            ServerPlayer me = server().getPlayerList().getPlayer(Minecraft.getInstance().player.getUUID());
            ModNetwork.send(me, OpenEnvoyPayload.of(level, me, envoy[0], null, false));
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("fenster_gesandter"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.hud(false));
        steps.add(Step.server(level -> {
            Diplomacy.Result result = Diplomacy.act(level, lord(), envoy[0], Diplomacy.Offer.GIFT_CHEST);
            KingdomsAtWar.LOGGER.info("[Showcase] Geschenk: {}", result.message().getString());
        }));
        film(steps, y, "film_geschenk", 130, t -> new Vec3[] {HonourShowcase.mix(new Vec3(3.2, 3.0, HALL + 0.2), new Vec3(2.4, 3.1, HALL - 0.6), t), new Vec3(0.5, 1.95, HALL + 1.6)});
        steps.add(Step.screenshot("geschenk"));
        steps.add(Step.server(level -> envoy[0].discard()));
        steps.add(leave());
    }

    /** Ein Mündel lebt sich ein: Es schaut den Leuten zu, liest, staunt – und bekommt seinen Wunsch. */
    static void ward(Deque<Step> steps) {
        int[] y = new int[1];
        begin(steps, y);
        steps.add(Step.server(level -> {
            Embassies.edge = 20.0;
            Wards.take(level, lord().getUUID(), REALM);
        }));
        steps.add((minecraft, t) -> t > 100 || Wards.here(server(), lord().getUUID(), REALM) != null);
        steps.add(Step.waitTicks(30));
        film(steps, y, "film_kommt", 110, t -> beside(y, HonourShowcase.mix(new Vec3(2.0, 1.5, 3.2), new Vec3(-1.6, 1.6, 3.0), t)));
        steps.add(Step.waitTicks(160));
        film(steps, y, "film_bummelt", 200, t -> beside(y, HonourShowcase.mix(new Vec3(2.6, 1.7, 2.6), new Vec3(2.0, 1.9, -2.8), t)));
        steps.add(Step.server(level -> {
            RevellerEntity who = Wards.here(level.getServer(), lord().getUUID(), REALM);
            who.send(null, 0.4);
            who.snapTo(HonourShowcase.OX + 0.5, y[0], HonourShowcase.OZ + 1.4, 0.0f, 0.0f);
            stand(lord(), HonourShowcase.OX + 0.5, y[0], HonourShowcase.OZ + 3.4, 180.0f);
            Wards.want(level.getServer(), lord().getUUID(), REALM, "item:minecraft:book");
            lord().getInventory().add(new ItemStack(net.minecraft.world.item.Items.BOOK));
        }));
        // (das Fenster geht gleich wieder zu, wenn man zu weit weg steht)
        steps.add(HonourShowcase.look(y, 2.2, 1.7, 3.6, 0.5, 1.2, 1.6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> Wards.peek(server().getPlayerList().getPlayer(Minecraft.getInstance().player.getUUID()), lord().getUUID(), REALM)));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("fenster_muendel"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> server().execute(() -> {
            RevellerEntity who = Wards.here(server(), lord().getUUID(), REALM);
            Wards.talk(lord(), who);
            Wards.answered(lord(), who, 0);
        })));
        film(steps, y, "film_wunsch", 130, t -> beside(y, HonourShowcase.mix(new Vec3(1.9, 1.6, 2.1), new Vec3(1.2, 1.55, 2.5), t)));
        steps.add(Step.screenshot("wunsch"));
        steps.add(leave());
    }

    private static Vec3[] beside(int[] y, Vec3 off) {
        RevellerEntity who = Wards.here(server(), lord().getUUID(), REALM);
        Vec3 at = who == null ? last : rel(y, who.position());
        last = at;
        return new Vec3[] {at.add(off), at.add(0.0, 1.15, 0.0)};
    }
}
