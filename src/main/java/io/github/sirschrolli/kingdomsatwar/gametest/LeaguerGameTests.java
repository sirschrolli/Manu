package io.github.sirschrolli.kingdomsatwar.gametest;

import com.mojang.serialization.DynamicOps;
import io.github.sirschrolli.kingdomsatwar.camp.Camp;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import io.github.sirschrolli.kingdomsatwar.siege.SiegeWagonEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarPlans;
import io.github.sirschrolli.kingdomsatwar.war.WarState.Stage;
import io.github.sirschrolli.kingdomsatwar.war.WarState.War;
import io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity;
import io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguer;
import io.github.sirschrolli.kingdomsatwar.war.leaguer.LeaguerTestAccess;
import io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Belagerungen (Teil 10): Die Vorräte schwinden, ein Zug bringt neue oder wird abgefangen, in der Nacht brennen die Zelte, am Ende weht die weiße Fahne – und das Heer vor der Siedlung. */
final class LeaguerGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HUNGER = test("leaguer_hunger", LeaguerGameTests::hunger);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRAIN = test("leaguer_train", LeaguerGameTests::train);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SORTIE = test("leaguer_sortie", LeaguerGameTests::sortie);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN = test("leaguer_town", LeaguerGameTests::town);

    private LeaguerGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, HUNGER, "leaguer_hunger", 100);
        TownGameTests.own(event, TRAIN, "leaguer_train", 200);
        TownGameTests.own(event, SORTIE, "leaguer_sortie", 900);
        TownGameTests.own(event, TOWN, "leaguer_town", 1200);
    }

    private static Leaguer before(GameTestHelper helper, ServerPlayer player, Realm realm) {
        ServerLevel level = helper.getLevel();
        Leaguers.reset(level);
        RealmState.of(level).reset(realm);
        RealmState.of(level).declareWar(realm, player.getUUID());
        int ground = TownGameTests.ground(helper);
        return LeaguerTestAccess.fake(level, realm, player, helper.absolutePos(new BlockPos(8, ground, 24)), helper.absolutePos(new BlockPos(42, ground, 24)),
                helper.absolutePos(new BlockPos(30, ground, 24)), 8);
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        TownGameTests.clearArea(helper);
        return Fix11WesenGameTests.player(helper, name, helper.absoluteVec(new Vec3(10.5, TownGameTests.ground(helper), 24.5)), 0.0f);
    }

    /** Tag um Tag wird es weniger; mit leeren Speichern kommt die weiße Fahne und ein Herold, und wer annimmt, bekommt Gold und Tribut. */
    private static void hunger(GameTestHelper helper) {
        ServerPlayer player = player(helper, "Belagerer");
        ServerLevel level = helper.getLevel();
        Realm realm = Realm.RABENSTEIN;
        Leaguer leaguer = before(helper, player, realm);
        helper.assertTrue(Leaguers.besieged(level, realm) && !Leaguers.besieged(level, Realm.EISENMARK), "Die falsche Burg gilt als belagert");
        helper.assertTrue(Leaguers.strength(level, realm) == 1.0f && leaguer.hunger() == 0, "Sie hungern vom ersten Tag an");
        float full = leaguer.stores();
        LeaguerTestAccess.pass(level, leaguer, 1.0f);
        helper.assertTrue(Math.abs(full - leaguer.stores() - 1.0f) < 0.05f, "Nach einem Tag fehlen " + (full - leaguer.stores()) + " Tage Vorrat");
        LeaguerTestAccess.stores(leaguer, full * 0.3f);
        LeaguerTestAccess.pass(level, leaguer, 0.0f);
        helper.assertTrue(leaguer.hunger() == 2 && Leaguers.strength(level, realm) < 0.8f, "Wer hungert, schlägt so hart zu wie zuvor");
        // es übersteht das Speichern
        DynamicOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Leaguers.Book now = level.getServer().overworld().getData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.LEAGUERS);
        Tag tag = Leaguers.Book.CODEC.encodeStart(ops, now).getOrThrow();
        helper.assertTrue(tag.equals(Leaguers.Book.CODEC.encodeStart(ops, Leaguers.Book.CODEC.parse(ops, tag).getOrThrow()).getOrThrow()), "Nach dem Laden steht es anders um die Burg");
        // leer
        LeaguerTestAccess.stores(leaguer, 0.01f);
        LeaguerTestAccess.pass(level, leaguer, 0.5f);
        helper.assertTrue(leaguer.flag() && Leaguers.truce(level, realm, player.getUUID()), "Keine weiße Fahne");
        helper.assertTrue(LeaguerTestAccess.cloth(leaguer) >= 12, "Von der Fahne sieht man nur " + LeaguerTestAccess.cloth(leaguer) + " Blöcke");
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.war.Diplomacy.welcome(level, realm, player), "Unter der weißen Fahne greifen sie an");
        LeaguerTestAccess.pass(level, leaguer, 0.0f);
        MessengerEntity herald = LeaguerTestAccess.herald(level, leaguer);
        helper.assertTrue(herald != null && herald.realm().equals(realm) && herald.errand() == MessengerEntity.TERMS, "Kein Herold");
        int before = Coins.total(player);
        Leaguers.answer(player, herald, Leaguers.SUBMIT);
        RealmState.Pact pact = RealmState.of(level).pactIfPresent(realm, player.getUUID());
        helper.assertTrue(Coins.total(player) - before == LeaguerTestAccess.ransom(realm), "Lösegeld: " + (Coins.total(player) - before));
        helper.assertTrue(pact != null && pact.tributary() && !RealmState.of(level).atWar(realm, player.getUUID()), "Kein Tribut oder noch immer Krieg");
        helper.assertTrue(Leaguers.all(level).isEmpty() && LeaguerTestAccess.cloth(leaguer) == 0, "Die Belagerung ist nicht vorbei");
        int wool = 0;
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 0, 0)), helper.absolutePos(new BlockPos(47, 20, 47)))) {
            wool += level.getBlockState(pos).is(Blocks.WOOL.pick(DyeColor.WHITE)) ? 1 : 0;
        }
        helper.assertTrue(wool == 0, wool + " Blöcke der Fahne hängen noch");
        // wer unter der Fahne zuschlägt, bekommt es mit allen zu tun
        Leaguer second = before(helper, player, realm);
        LeaguerTestAccess.flag(level, second, player);
        RealmWarriorEntity guard = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.REALM_WARRIORS.get(io.github.sirschrolli.kingdomsatwar.war.WarriorRole.FOOTMAN).get()
                .create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        guard.setRealm(realm);
        guard.snapTo(player.getX() + 2.0, player.getY(), player.getZ());
        level.addFreshEntity(guard);
        guard.hurtServer(level, level.damageSources().playerAttack(player), 1.0f);
        helper.assertTrue(!second.flag() && !Leaguers.truce(level, realm, player.getUUID()) && Leaguers.besieged(level, realm), "Der Verrat bleibt ohne Folgen");
        guard.discard();
        herald.discard();
        Leaguers.reset(level);
        RealmState.of(level).reset(realm);
        Fix11WesenGameTests.leave(player);
        helper.succeed();
    }

    /** Ein Zug, der ankommt, bringt Vorräte; einer ohne Wachen gehört samt Ladung dem Belagerer. */
    private static void train(GameTestHelper helper) {
        ServerPlayer player = player(helper, "Wegelagerer");
        ServerLevel level = helper.getLevel();
        Realm realm = Realm.SILBERAU;
        Leaguer leaguer = before(helper, player, realm);
        int ground = TownGameTests.ground(helper);
        LeaguerTestAccess.stores(leaguer, 2.0f);
        SiegeWagonEntity wagon = LeaguerTestAccess.train(level, leaguer, player, helper.absolutePos(new BlockPos(14, ground, 40)), -90.0f);
        helper.assertTrue(wagon != null && wagon.usedSlots() >= 7, "Der Wagen ist leer");
        List<RealmWarriorEntity> guards = LeaguerTestAccess.guards(level, leaguer);
        helper.assertTrue(guards.size() >= 5, "Nur " + guards.size() + " Wachen");
        helper.assertTrue(wagon.getLeashHolder() != null, "Niemand zieht den Wagen");
        helper.assertTrue(guards.stream().allMatch(man -> io.github.sirschrolli.kingdomsatwar.war.RealmRaids.underway(level, man.raid())), "Die Wachen lösen sich gleich wieder auf");
        for (RealmWarriorEntity man : guards) {
            net.minecraft.world.entity.Entity horse = man.getRootVehicle();
            man.damageCooldownTime = 0;
            man.hurtServer(level, level.damageSources().generic(), 100_000.0f);
            if (horse != man) {
                horse.discard();
            }
        }
        LeaguerTestAccess.pass(level, leaguer, 0.0f);
        helper.assertTrue(leaguer.caught() == 1 && leaguer.stores() < 1.7f, "Abgefangen, aber sie merken nichts davon: " + leaguer.stores());
        helper.assertTrue(wagon.isAlive() && player.getUUID().equals(wagon.owner()) && wagon.usedSlots() >= 7, "Der Wagen ist nicht seiner");
        wagon.discard();
        // der nächste kommt durch
        float before = leaguer.stores();
        SiegeWagonEntity next = LeaguerTestAccess.train(level, leaguer, player, helper.absolutePos(new BlockPos(24, ground, 24)), -90.0f);
        helper.assertTrue(next != null, "Kein zweiter Zug");
        next.snapTo(leaguer.gate().getX() + 0.5, leaguer.gate().getY(), leaguer.gate().getZ() + 0.5);
        LeaguerTestAccess.pass(level, leaguer, 0.0f);
        helper.assertTrue(leaguer.came() == 1 && leaguer.stores() > before + 0.9f, "Der Zug ist am Tor, und sie haben nicht mehr zu essen: " + leaguer.stores());
        helper.assertTrue(next.isRemoved() && LeaguerTestAccess.guards(level, leaguer).isEmpty(), "Der Zug steht noch vor dem Tor");
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(leaguer.camp()).inflate(50.0)).forEach(net.minecraft.world.entity.Entity::discard);
        Leaguers.reset(level);
        RealmState.of(level).reset(realm);
        Fix11WesenGameTests.leave(player);
        helper.succeed();
    }

    private static void tent(GameTestHelper helper, int x, int z) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(x, TownGameTests.ground(helper), z));
        BlockState state = Camps.TENT.get().defaultBlockState().setValue(AbstractBedBlock.FACING, Direction.NORTH);
        level.setBlock(foot, state.setValue(AbstractBedBlock.PART, BedPart.FOOT), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(foot.north(), state.setValue(AbstractBedBlock.PART, BedPart.HEAD), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** In der Nacht schleicht sich die Besatzung ins Lager und steckt die Zelte an; am Morgen zieht sie sich zurück. */
    private static void sortie(GameTestHelper helper) {
        ServerPlayer player = player(helper, "Nachtwache");
        ServerLevel level = helper.getLevel();
        Realm realm = Realm.DORNFELS;
        Leaguer leaguer = before(helper, player, realm);
        for (int i = 0; i < 4; i++) {
            tent(helper, 4 + i * 3, 30);
        }
        player.snapTo(player.getX(), player.getY() + 40.0, player.getZ());                  // (er sieht nur zu)
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        int before = Camp.tents(level, leaguer.camp(), 40).size();
        helper.assertTrue(before == 4, before + " Zelte stehen");
        int count = LeaguerTestAccess.sortie(level, leaguer, player);
        helper.assertTrue(count >= 6 && LeaguerTestAccess.raiders(level, leaguer).size() == count, "Der Ausfall zählt nur " + count);
        ModGameTests.await(helper, () -> {
            if (helper.getLevel().getGameTime() % 20 == 0) {
                LeaguerTestAccess.night(level, leaguer, player, 15000L);
            }
            return leaguer.burnt() >= 2;
        }, 600, () -> "Kein Zelt brennt (" + leaguer.burnt() + ")", () -> {
            helper.assertTrue(Camp.tents(level, leaguer.camp(), 40).size() <= before - 2, "Die Zelte stehen noch");
            LeaguerTestAccess.night(level, leaguer, player, 23000L);
            helper.assertTrue(LeaguerTestAccess.raiders(level, leaguer).stream().allMatch(man -> leaguer.gate().equals(man.raidGoal())), "Am Morgen bleiben sie im Lager");
            int fallen = RealmState.of(level).fallen(realm);
            RealmWarriorEntity one = LeaguerTestAccess.raiders(level, leaguer).getFirst();
            one.damageCooldownTime = 0;
            one.hurtServer(level, level.damageSources().generic(), 100_000.0f);
            helper.assertTrue(RealmState.of(level).fallen(realm) == fallen + 1, "Wer beim Ausfall fällt, fehlt niemandem");
            for (RealmWarriorEntity man : LeaguerTestAccess.raiders(level, leaguer)) {
                man.snapTo(leaguer.gate().getX() + 0.5, leaguer.gate().getY(), leaguer.gate().getZ() + 0.5);
            }
            LeaguerTestAccess.night(level, leaguer, player, 23000L);
            LeaguerTestAccess.night(level, leaguer, player, 23000L);
            helper.assertTrue(!LeaguerTestAccess.sallying(leaguer), "Der Ausfall endet nicht");
            Leaguers.reset(level);
            RealmState.of(level).reset(realm);
            Fix11WesenGameTests.leave(player);
            helper.succeed();
        });
    }

    /** Das Heer legt sich vor die Siedlung, sperrt die Wege, zählt die Tage – und zieht gegen Gold wieder ab. */
    private static void town(GameTestHelper helper) {
        RaidGameTests.Site[] site = {null};
        War[] war = {null};
        helper.startSequence()
                .thenExecute(() -> site[0] = RaidGameTests.site(helper, 4, new Vec3(0.0, 0.0, 1.5)))
                .thenWaitUntil(() -> helper.assertTrue(ModGameTests.awaitLoading(site[0].loaded()), "Chunks laden nicht"))
                .thenExecute(() -> {
                    ServerLevel level = site[0].level();
                    ServerPlayer owner = site[0].owner();
                    RealmState.of(level).declareWar(Realm.DORNFELS, owner.getUUID());
                    war[0] = WarPlans.force(level, owner.getUUID(), site[0].town(), List.of(Realm.DORNFELS, Realm.SILBERAU), Stage.SIEGE, 150);
                    if (war[0].camp() != null) {
                        helper.assertTrue(war[0].stage() == Stage.SIEGE && war[0].siege() == 0, "Sie belagern nicht: " + war[0].stage());
                        helper.assertTrue(WarPlans.surrounded(level, site[0].town().id()), "Die Siedlung gilt als frei");
                        WarPlans.devDawn(level, war[0]);
                        helper.assertTrue(war[0].siege() == 1 && war[0].stage() == Stage.SIEGE, "Der erste Tag zählt nicht");
                        MessengerEntity herald = WarPlans.devHerald(level, war[0]);
                        if (herald != null) {
                            helper.assertTrue(herald.errand() == MessengerEntity.RANSOM, "Der Herold weiß nicht, was er will");
                            owner.getInventory().clearContent();
                            WarPlans.answer(owner, herald, 0);
                            helper.assertTrue(WarPlans.against(level, site[0].town().id()) != null, "Sie ziehen ab, ohne Gold zu sehen");
                            Coins.give(owner, 2000);
                            int before = Coins.total(owner);
                            WarPlans.answer(owner, herald, 0);
                            helper.assertTrue(Coins.total(owner) < before && WarPlans.against(level, site[0].town().id()) == null, "Bezahlt, und sie bleiben");
                            herald.discard();
                        }
                    }
                    WarPlans.reset(level);
                    WarPlans.restoreAll(level);
                    site[0].close(helper);
                })
                .thenSucceed();
    }
}
