package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.embassy.Embargoes;
import io.github.sirschrolli.kingdomsatwar.embassy.Embassies;
import io.github.sirschrolli.kingdomsatwar.embassy.GiftChestEntity;
import io.github.sirschrolli.kingdomsatwar.embassy.Gifts;
import io.github.sirschrolli.kingdomsatwar.embassy.Pledges;
import io.github.sirschrolli.kingdomsatwar.embassy.Smugglers;
import io.github.sirschrolli.kingdomsatwar.embassy.Wards;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Geschenke, Gesandtschaften, Mündel und Pfänder (seit 2.0). */
final class EmbassyGameTests {
    private EmbassyGameTests() {}

    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VISIT = test("embassy_visit", EmbassyGameTests::visit);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GIFTS = test("embassy_gifts", EmbassyGameTests::gifts);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WARD = test("embassy_ward", EmbassyGameTests::ward);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TREASON = test("embassy_treason", EmbassyGameTests::treason);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLEDGE = test("embassy_pledge", EmbassyGameTests::pledge);

    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EMBARGO = test("embassy_embargo", EmbassyGameTests::embargo);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SMUGGLERS = test("embassy_smugglers", EmbassyGameTests::smugglers);

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, VISIT, "embassy_visit", 1600);
        TownGameTests.own(event, GIFTS, "embassy_gifts", 300);
        TownGameTests.own(event, WARD, "embassy_ward", 2400);
        TownGameTests.own(event, TREASON, "embassy_treason", 300);
        TownGameTests.own(event, PLEDGE, "embassy_pledge", 400);
        TownGameTests.own(event, EMBARGO, "embassy_embargo", 2400);
        TownGameTests.own(event, SMUGGLERS, "embassy_smugglers", 900);
    }

    private static final Realm REALM = Realm.EISENMARK;

    private record Home(ServerPlayer host, Town town) {
        UUID id() {
            return this.host.getUUID();
        }
    }

    private static Home home(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        int ground = TownGameTests.ground(helper);
        ServerPlayer host = TownGameTests.player(helper, new BlockPos(24, ground, 20));
        TownGameTests.clearTowns(server);
        forget(server);
        for (Realm realm : RealmState.of(server.overworld()).known()) {
            Goodwill.set(level, realm, host.getUUID(), 0);
        }
        return new Home(host, TownGameTests.found(helper, host, new BlockPos(24, ground, 24)));
    }

    private static void forget(MinecraftServer server) {
        Embassies.edge = 58.0;
        Embassies.reset(server);
        Gifts.reset(server);
        Wards.reset(server);
        Pledges.reset(server);
        Smugglers.stop();
        Embargoes.reset(server);
    }

    private static void over(GameTestHelper helper, Home home) {
        MinecraftServer server = helper.getLevel().getServer();
        forget(server);
        RealmState.of(server.overworld()).makePeace(REALM, home.id());
        TownManager.disband(server, home.town);
        TownGameTests.leave(helper, home.host);
        helper.succeed();
    }

    /** Ein Zug kommt ins Dorf, die Truhe zwischen den Trägern, und der Burgherr sucht sich etwas aus. */
    private static void visit(GameTestHelper helper) {
        Home home = home(helper);
        ServerLevel level = helper.getLevel();
        Embassies.edge = 17.0;
        Goodwill.set(level, REALM, home.id(), 60);
        helper.assertTrue(Embassies.send(home.host, home.town, REALM, true), "Es macht sich niemand auf den Weg");
        List<Entity> cast = Embassies.cast(home.id());
        helper.assertTrue(cast.size() == 4 && cast.get(3) instanceof GiftChestEntity, "Es fehlt jemand: " + cast);
        GiftChestEntity chest = (GiftChestEntity) cast.get(3);
        for (int t = 30; t < 400; t += 10) {
            helper.runAfterDelay(t, () -> {
                if (Embassies.stage(home.id()).equals("COMES")) {
                    Vec3 front = cast.get(1).position();
                    Vec3 back = cast.get(2).position();
                    double apart = front.subtract(back).horizontalDistance();
                    helper.assertTrue(apart > 1.9 && apart < 3.1, "Die Träger gehen " + apart + " Blöcke auseinander");
                    helper.assertTrue(chest.position().subtract(front.add(back).scale(0.5)).horizontalDistance() < 0.4, "Die Truhe hängt nicht zwischen ihnen");
                    helper.assertTrue(chest.poles() && chest.getY() < front.y + 0.8, "Die Truhe schwebt");
                }
            });
        }
        ModGameTests.await(helper, () -> Embassies.stage(home.id()).equals("WAITS"), 700, () -> "Sie kommen nicht an: " + Embassies.stage(home.id()) + " " + cast.getFirst().position(), () -> {
            helper.assertTrue(cast.getFirst().distanceToSqr(Vec3.atCenterOf(home.town.banner())) < 9.0 * 9.0, "Sie stehen nicht beim Banner");
            helper.assertTrue(Embassies.talk(home.host, (RevellerEntity) cast.getFirst()), "Der Gesandte redet nicht");
            int before = Coins.total(home.host);
            Embassies.answered(home.host, (RevellerEntity) cast.getFirst(), 0);
            helper.assertTrue(Coins.total(home.host) > before, "Der Beutel war leer");
            helper.assertTrue(chest.open() && Goodwill.of(level, REALM, home.id()) == 62, "Die Truhe ist zu, oder niemand freut sich: " + Goodwill.of(level, REALM, home.id()));
            helper.runAfterDelay(30, () -> helper.assertFalse(chest.gift().isEmpty(), "Man sieht die Gabe nicht"));
            ModGameTests.await(helper, () -> Embassies.stage(home.id()).equals("LEAVES"), 200, () -> "Sie gehen nicht: " + Embassies.stage(home.id()),
                    () -> ModGameTests.await(helper, () -> Embassies.stage(home.id()).isEmpty(), 600, () -> "Sie sind noch da", () -> {
                        helper.assertTrue(chest.isRemoved(), "Die Truhe steht noch da");
                        over(helper, home);
                    }));
        });
    }

    private static RealmEnvoyEntity envoy(GameTestHelper helper, Vec3 at) {
        RealmEnvoyEntity envoy = Envoys.REALM_ENVOY.get().create(helper.getLevel(), EntitySpawnReason.EVENT);
        helper.assertTrue(envoy != null, "kein Gesandter");
        envoy.snapTo(at.x, at.y, at.z);
        envoy.setRealm(REALM);
        helper.getLevel().addFreshEntity(envoy);
        return envoy;
    }

    private static Diplomacy.Option option(GameTestHelper helper, ServerPlayer player, Diplomacy.Offer offer) {
        return Diplomacy.options(helper.getLevel(), player, REALM).stream().filter(option -> option.offer() == offer).findFirst()
                .orElseThrow(() -> helper.assertionException("Das Angebot fehlt: " + offer));
    }

    private static void act(GameTestHelper helper, ServerPlayer player, RealmEnvoyEntity envoy, Diplomacy.Offer offer) {
        Diplomacy.Result result = Diplomacy.act(helper.getLevel(), player, envoy, offer);
        helper.assertTrue(result.success(), offer + " ging nicht: " + result.message().getString());
    }

    /** Der Herzenswunsch gefällt mehr als Geld, und zwei Geschenke am selben Tag nimmt niemand an. */
    private static void gifts(GameTestHelper helper) {
        Home home = home(helper);
        ServerLevel level = helper.getLevel();
        RealmEnvoyEntity envoy = envoy(helper, home.host.position().add(0.0, 0.0, 3.0));
        Gifts.Wish wish = Gifts.wish(level.getServer(), REALM);
        helper.assertFalse(option(helper, home.host, Diplomacy.Offer.GIFT_WISH).enabled(), "Er kann schenken, was er nicht hat");
        home.host.getInventory().add(new ItemStack(wish.item(), wish.count() + 1));
        act(helper, home.host, envoy, Diplomacy.Offer.GIFT_WISH);
        helper.assertValueEqual(Goodwill.of(level, REALM, home.id()), Gifts.WISH, "nach dem Herzenswunsch");
        helper.assertTrue(home.host.getInventory().contains(stack -> stack.is(wish.item()) && stack.getCount() == 1), "Es ist nicht genau eins übrig");
        Coins.give(home.host, 2000);
        helper.assertFalse(option(helper, home.host, Diplomacy.Offer.GIFT_CHEST).enabled(), "Sie nehmen am selben Tag noch eines an");
        Gifts.reset(level.getServer());
        int purse = Coins.total(home.host);
        act(helper, home.host, envoy, Diplomacy.Offer.GIFT_CHEST);
        helper.assertValueEqual(purse - Coins.total(home.host), Gifts.chestPrice(REALM), "Preis der Truhe");
        helper.assertValueEqual(Goodwill.of(level, REALM, home.id()), Gifts.WISH + Gifts.CHEST, "nach der Prunktruhe");
        helper.runAfterDelay(30, () -> {
            List<GiftChestEntity> chests = level.getEntitiesOfClass(GiftChestEntity.class, envoy.getBoundingBox().inflate(4.0));
            helper.assertTrue(chests.size() == 1 && chests.getFirst().open(), "Die Truhe steht nicht offen vor ihm");
            helper.runAfterDelay(110, () -> {
                helper.assertTrue(chests.getFirst().isRemoved(), "Die Truhe steht immer noch da");
                envoy.discard();
                over(helper, home);
            });
        });
    }

    /** Zehn Tage am Hof: Er kommt zu Fuß, wünscht sich etwas, lässt sich etwas zeigen, hört zu und reist glücklich heim. */
    private static void ward(GameTestHelper helper) {
        Home home = home(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Embassies.edge = 16.0;
        int ground = TownGameTests.ground(helper);
        TownManager.buildInstantly(level, home.town, BuildingType.WELL, helper.absolutePos(new BlockPos(33, ground, 30)), Rotation.NONE);
        long clock = server.overworld().getOverworldClockTime();
        helper.assertTrue(Math.floorMod(clock, 24_000L) < 12_000L, "Es ist schon Abend: " + Math.floorMod(clock, 24_000L));
        Wards.take(level, home.id(), REALM);
        helper.assertTrue(Wards.binds(level, REALM, home.id()), "Sein Reich hält sich nicht an den Frieden");
        // (ganz früh am Morgen schläft er noch)
        ModGameTests.await(helper, () -> Wards.here(server, home.id(), REALM) != null, 740, () -> "Er kommt nicht: " + Math.floorMod(server.overworld().getOverworldClockTime(), 24_000L), () -> {
            RevellerEntity who = Wards.here(server, home.id(), REALM);
            helper.assertTrue(who.getCustomName() != null && !who.garb().isEmpty(), "Er hat keinen Namen oder trägt nicht die Farben seines Reichs");
            int mood = Wards.mood(server, home.id(), REALM);
            Wards.want(server, home.id(), REALM, "item:minecraft:book");
            helper.assertTrue(Wards.talk(home.host, who), "Er redet nicht");
            Wards.answered(home.host, who, 0);
            helper.assertValueEqual(Wards.mood(server, home.id(), REALM), mood, "ohne Buch freut er sich nicht");
            home.host.getInventory().add(new ItemStack(Items.BOOK));
            Wards.talk(home.host, who);
            Wards.answered(home.host, who, 0);
            helper.assertTrue(Wards.mood(server, home.id(), REALM) > mood && !home.host.getInventory().contains(stack -> stack.is(Items.BOOK)), "Das Buch hat ihn nicht gefreut");
            // die Geschichte, die zu ihm passt
            int then = Wards.mood(server, home.id(), REALM);
            Wards.want(server, home.id(), REALM, "story:");
            Wards.talk(home.host, who);
            Wards.answered(home.host, who, Wards.heart(server, home.id(), REALM));
            helper.assertTrue(Wards.mood(server, home.id(), REALM) >= Math.min(100, then + 18), "Die Geschichte hat ihm nicht gefallen");
            // und der Brunnen
            Wards.want(server, home.id(), REALM, "sight:WELL");
            Wards.talk(home.host, who);
            Wards.answered(home.host, who, 0);
            BlockPos well = helper.absolutePos(new BlockPos(33, ground, 30));
            home.host.snapTo(well.getX() + 0.5, well.getY(), well.getZ() - 3.5, 0.0f, 0.0f);
            int last = Wards.mood(server, home.id(), REALM);
            ModGameTests.await(helper, () -> Wards.mood(server, home.id(), REALM) > last || last >= 100, 700, () -> "Er kommt nicht mit zum Brunnen: " + who.position() + " " + home.host.position(), () -> {
                Wards.age(server, home.id(), REALM, Wards.DAYS);
                int before = Goodwill.of(level, REALM, home.id());
                ModGameTests.await(helper, () -> !Wards.binds(level, REALM, home.id()), 100, () -> "Er reist nicht ab", () -> {
                    helper.assertTrue(Goodwill.of(level, REALM, home.id()) >= before + 16, "Zu Hause erzählt er nichts Gutes: " + before + " " + Goodwill.of(level, REALM, home.id()));
                    helper.assertTrue(Wards.why(level, home.host, REALM) != null, "Gleich darauf schicken sie wieder jemanden");
                    over(helper, home);
                });
            });
        });
    }

    /** Wer das Reich angreift, dessen Mündel er hat, macht sich überall unbeliebt. */
    private static void treason(GameTestHelper helper) {
        Home home = home(helper);
        ServerLevel level = helper.getLevel();
        Wards.take(level, home.id(), REALM);
        Diplomacy.war(level.getServer().overworld(), REALM, home.id());
        helper.assertFalse(Wards.binds(level, REALM, home.id()), "Er bleibt trotz des Kriegs");
        helper.assertTrue(Goodwill.of(level, REALM, home.id()) <= -40 && Goodwill.of(level, Realm.SILBERAU, home.id()) <= -12, "Niemand ist empört");
        RealmState.of(level.getServer().overworld()).makePeace(REALM, home.id());
        // greift aber das Reich an, holt es ihn vorher heim, und niemand nimmt es dem Spieler übel
        Goodwill.set(level, REALM, home.id(), 0);
        Wards.take(level, home.id(), REALM);
        Diplomacy.war(level.getServer().overworld(), REALM, home.id(), true);
        helper.assertFalse(Wards.binds(level, REALM, home.id()), "Sie lassen ihn da");
        helper.assertValueEqual(Goodwill.of(level, REALM, home.id()), 0, "Wohlwollen, wenn sie selbst angreifen");
        over(helper, home);
    }

    /** Der Druck wächst jeden Tag, mit Freunden schneller; ist er voll, kommen Gesandte und geben nach. */
    private static void embargo(GameTestHelper helper) {
        Home home = home(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Embassies.edge = 17.0;
        int ground = TownGameTests.ground(helper);
        RealmEnvoyEntity envoy = envoy(helper, home.host.position().add(0.0, 0.0, 3.0));
        helper.assertFalse(option(helper, home.host, Diplomacy.Offer.EMBARGO).enabled(), "Ohne Markt geht das auch");
        TownManager.buildInstantly(level, home.town, BuildingType.MARKET, helper.absolutePos(new BlockPos(10, ground, 34)), Rotation.NONE);
        act(helper, home.host, envoy, Diplomacy.Offer.EMBARGO);
        helper.assertValueEqual(Embargoes.pressure(server, home.id(), REALM), 0, "Druck am ersten Tag");
        Embargoes.age(server, home.id(), REALM, 1);
        ModGameTests.await(helper, () -> Embargoes.pressure(server, home.id(), REALM) > 0, 220, () -> "Es drückt nicht", () -> {
            int alone = Embargoes.pressure(server, home.id(), REALM);
            // ein Freund macht mit
            Goodwill.set(level, Realm.SILBERAU, home.id(), 40);
            envoy.setRealm(Realm.SILBERAU);
            Diplomacy.Result joins = Diplomacy.act(level, home.host, envoy, Diplomacy.Offer.EMBARGO_JOIN);
            helper.assertTrue(joins.success(), "Silberau macht nicht mit: " + joins.message().getString());
            // (sonst käme von dort zuerst eine ganz gewöhnliche Gesandtschaft)
            Goodwill.set(level, Realm.SILBERAU, home.id(), 5);
            Embargoes.age(server, home.id(), REALM, 1);
            ModGameTests.await(helper, () -> Embargoes.pressure(server, home.id(), REALM) > alone, 220, () -> "Es drückt nicht weiter", () -> {
                helper.assertTrue(Embargoes.pressure(server, home.id(), REALM) - alone > alone, "Zu zweit drückt es nicht mehr: " + alone + " " + Embargoes.pressure(server, home.id(), REALM));
                Embargoes.press(server, home.id(), REALM, 100);
                ModGameTests.await(helper, () -> Embassies.stage(home.id()).equals("WAITS"), 1700, () -> "Niemand kommt, um nachzugeben: " + Embassies.stage(home.id())
                        + (Embassies.cast(home.id()).isEmpty() ? "" : " " + helper.relativeVec(Embassies.cast(home.id()).getFirst().position())), () -> {
                    RevellerEntity leader = (RevellerEntity) Embassies.cast(home.id()).getFirst();
                    Embassies.talk(home.host, leader);
                    Embassies.answered(home.host, leader, 1);
                    helper.assertTrue(RealmState.of(server.overworld()).pact(REALM, home.id()).tributary(), "Sie zahlen keinen Tribut");
                    helper.assertValueEqual(Embargoes.pressure(server, home.id(), REALM), -1, "die Sperre ist vorbei");
                    envoy.discard();
                    RealmState.of(server.overworld()).pact(REALM, home.id()).setTributary(false);
                    over(helper, home);
                });
            });
        });
    }

    /** Wer Schmuggler stellt, bekommt ihre Ware, und es drückt mehr. */
    private static void smugglers(GameTestHelper helper) {
        Home home = home(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Embassies.edge = 18.0;
        Embargoes.impose(level, home.id(), REALM);
        helper.assertTrue(Smugglers.send(home.host, home.town, REALM, 0.4), "Sie schleichen nicht los");
        List<Entity> cast = Smugglers.cast(home.id());
        Vec3 start = cast.getFirst().position();
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(cast.getFirst().position().distanceTo(start) > 3.0, "Sie kommen nicht vom Fleck");
            helper.assertValueEqual(lights(helper, home), 1, "Lichter der Laterne unterwegs");
            helper.assertTrue(Smugglers.talk(home.host, cast.get(1)), "Sie lassen sich nicht aufhalten");
            Vec3 stopped = cast.getFirst().position();
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(cast.getFirst().position().distanceTo(stopped) < 1.0, "Sie gehen einfach weiter");
                Smugglers.answered(home.host, (RevellerEntity) cast.getFirst(), 0);
                helper.assertTrue(Embargoes.pressure(server, home.id(), REALM) > 8, "Es drückt nicht mehr: " + Embargoes.pressure(server, home.id(), REALM));
                helper.assertTrue(cast.get(3).isRemoved(), "Die Kiste steht noch da");
                helper.assertValueEqual(lights(helper, home), 0, "Lichter der Laterne, als sie davonrennen");
                helper.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, cast.getFirst().getBoundingBox().inflate(7.0)).size() >= 3, "In der Kiste war nichts");
                ModGameTests.await(helper, () -> cast.stream().allMatch(Entity::isRemoved), 300, () -> "Sie laufen nicht davon", () -> {
                    level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, home.host.getBoundingBox().inflate(40.0)).forEach(Entity::discard);
                    over(helper, home);
                });
            });
        });
    }

    private static int lights(GameTestHelper helper, Home home) {
        int found = 0;
        for (BlockPos pos : BlockPos.betweenClosed(home.town.banner().offset(-26, -4, -26), home.town.banner().offset(26, 8, 26))) {
            if (helper.getLevel().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.LIGHT)) {
                found++;
            }
        }
        return found;
    }

    /** Ein Soldat geht als Pfand: Es ist Frieden, und er kommt mit einem Rang mehr zurück. */
    private static void pledge(GameTestHelper helper) {
        Home home = home(helper);
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        RealmEnvoyEntity envoy = envoy(helper, home.host.position().add(0.0, 0.0, 3.0));
        Diplomacy.war(overworld, REALM, home.id());
        helper.assertFalse(option(helper, home.host, Diplomacy.Offer.PLEDGE).enabled(), "Ohne Soldaten geht das nicht");
        SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        helper.assertTrue(soldier != null, "kein Soldat");
        soldier.snapTo(home.host.getX() + 1.0, home.host.getY(), home.host.getZ());
        soldier.setOwner(home.host);
        soldier.giveRandomName();
        soldier.setRank(1);
        level.addFreshEntity(soldier);
        helper.runAfterDelay(2, () -> {
            act(helper, home.host, envoy, Diplomacy.Offer.PLEDGE);
            helper.assertTrue(soldier.isRemoved() && Pledges.away(level.getServer(), home.id(), REALM), "Er ist noch da");
            helper.assertFalse(RealmState.of(overworld).atWar(REALM, home.id()), "Es ist immer noch Krieg");
            Pledges.hurry(level.getServer(), home.id(), REALM);
            home.host.setOnGround(true);
            ModGameTests.await(helper, () -> {
                home.host.setOnGround(true);
                return !Pledges.away(level.getServer(), home.id(), REALM);
            }, 220, () -> "Er kommt nicht zurück", () -> {
                List<SoldierEntity> back = level.getEntitiesOfClass(SoldierEntity.class, home.host.getBoundingBox().inflate(8.0), one -> home.id().equals(one.getOwnerId()));
                helper.assertTrue(back.size() == 1 && back.getFirst().getRank() == 2, "Er hat nichts gelernt: " + back);
                back.forEach(Entity::discard);
                envoy.discard();
                over(helper, home);
            });
        });
    }
}
