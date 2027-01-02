package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.item.ParoleItem;
import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastlePlan;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zum Verhandeln (3.0.2): Preise nach Größe und Verlusten; Frieden gegen Sühnegeld und Wortbruch; Handelsvertrag, Bündnis (erst
 * nach drei Tagen), Rabatt und Waffenhilfe, Krieg bricht alles; die Unterwerfung eines geschlagenen Reichs und sein Tribut; die weiße
 * Fahne und Verrat; Gefangene (Austausch gegen Ehrenworte, Freikaufen, Lösegeld); ein Ritter, der sich ergibt.
 */
final class DiplomacyGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRICES =
            ModGameTests.TEST_FUNCTIONS.register("diplomacy_prices", () -> DiplomacyGameTests::prices);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PEACE =
            ModGameTests.TEST_FUNCTIONS.register("diplomacy_peace", () -> DiplomacyGameTests::peace);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TREATIES =
            ModGameTests.TEST_FUNCTIONS.register("diplomacy_treaties", () -> DiplomacyGameTests::treaties);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUBMIT =
            ModGameTests.TEST_FUNCTIONS.register("diplomacy_submit", () -> DiplomacyGameTests::submit);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FLAG =
            ModGameTests.TEST_FUNCTIONS.register("diplomacy_white_flag", () -> DiplomacyGameTests::flag);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRISONERS =
            ModGameTests.TEST_FUNCTIONS.register("diplomacy_prisoners", () -> DiplomacyGameTests::prisoners);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> YIELD =
            ModGameTests.TEST_FUNCTIONS.register("diplomacy_yield", () -> DiplomacyGameTests::yieldTest);

    private DiplomacyGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(PRICES, PEACE, TREATIES, SUBMIT, FLAG, PRISONERS, YIELD)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein kleineres Reich in der Nähe des Tests (frisch: kein Zustand). */
    private static Realm realm(GameTestHelper helper, int dx, int dz) {
        ServerLevel level = helper.getLevel();
        Realm realm = RealmMap.owner(level, helper.absolutePos(new BlockPos(dx, 0, dz)));
        RealmState.of(level).reset(realm);
        return realm;
    }

    /** Ein Spieler im Überlebensmodus (die Testhilfe gäbe ihm sonst die Fähigkeiten des Kreativmodus) mit {@code coins} Bronze. */
    private static ServerPlayer player(GameTestHelper helper, int coins) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.getAbilities().invulnerable = false;
        player.getAbilities().instabuild = false;
        Coins.give(player, coins);
        return player;
    }

    private static RealmEnvoyEntity envoy(GameTestHelper helper, Realm realm) {
        RealmEnvoyEntity envoy = Envoys.REALM_ENVOY.get().create(helper.getLevel(), EntitySpawnReason.EVENT);
        if (envoy == null) {
            throw helper.assertionException("kein Gesandter");
        }
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        envoy.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        envoy.setRealm(realm);
        helper.getLevel().addFreshEntity(envoy);
        return envoy;
    }

    private static Diplomacy.Option option(ServerLevel level, ServerPlayer player, Realm realm, Diplomacy.Offer offer) {
        for (Diplomacy.Option option : Diplomacy.options(level, player, realm)) {
            if (option.offer() == offer) {
                return option;
            }
        }
        return null;
    }

    private static void act(GameTestHelper helper, ServerPlayer player, RealmEnvoyEntity envoy, Diplomacy.Offer offer) {
        Diplomacy.Result result = Diplomacy.act(helper.getLevel(), player, envoy, offer);
        helper.assertTrue(result.success(), offer + " ging nicht: " + result.message().getString());
    }

    // =====================================================================================
    // Tests
    // =====================================================================================

    /** Preise nach Größe des Sitzes; das Sühnegeld sinkt mit den Verlusten, bei der Hälfte ist das Reich geschlagen. */
    private static void prices(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Realm realm = realm(helper, 300, 300);
        int size = Diplomacy.size(realm);
        helper.assertValueEqual(Diplomacy.size(Realm.EISENMARK), 4, "Größe einer Stammburg");
        helper.assertValueEqual(Diplomacy.tradePrice(realm), 27 * size, "Handelsvertrag");
        helper.assertValueEqual(Diplomacy.alliancePrice(realm), 81 * size, "Bündnis");
        helper.assertValueEqual(Diplomacy.peacePrice(level, realm), 36 * size, "Sühnegeld ohne Verluste");
        helper.assertTrue(!Diplomacy.beaten(level, realm), "ohne Verluste geschlagen");
        int garrison = CastlePlan.of(realm).garrison(realm).size();
        RealmState state = RealmState.of(level);
        for (int i = 0; i < (garrison + 3) / 4; i++) {
            state.warriorFallen(realm);
        }
        int quarter = Diplomacy.peacePrice(level, realm);
        helper.assertTrue(quarter < 36 * size && quarter > 0, "Sühnegeld bei einem Viertel Verlust: " + quarter);
        for (int i = 0; i < garrison; i++) {
            state.warriorFallen(realm);
        }
        helper.assertValueEqual(Diplomacy.peacePrice(level, realm), 0, "Sühnegeld eines geschlagenen Reichs");
        helper.assertTrue(Diplomacy.beaten(level, realm), "nicht geschlagen");
        helper.assertTrue(Diplomacy.tributePerDay(realm) >= 1 && Diplomacy.ransom(realm, WarriorRole.CAPTAIN) > Diplomacy.ransom(realm,
                WarriorRole.KNIGHT), "Tribut und Lösegeld");
        state.reset(realm);
        helper.succeed();
    }

    /** Frieden gegen Sühnegeld; wer gleich wieder Krieg führt, ist wortbrüchig – das Reich verhandelt nicht mehr. */
    private static void peace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Realm realm = realm(helper, -300, 300);
        ServerPlayer player = player(helper, 2000);
        RealmEnvoyEntity envoy = envoy(helper, realm);
        RealmState state = RealmState.of(level);
        Diplomacy.war(level, realm, player.getUUID());
        helper.assertTrue(state.atWar(realm, player.getUUID()), "kein Krieg");
        Diplomacy.Option peace = option(level, player, realm, Diplomacy.Offer.PEACE);
        // (wer den Krieg erklärt hat, den mag man dort nicht mehr: Das Sühnegeld ist entsprechend höher)
        helper.assertTrue(peace != null && peace.enabled() && peace.price() == Goodwill.price(level, realm, player.getUUID(), Diplomacy.peacePrice(level, realm))
                && peace.price() > Diplomacy.peacePrice(level, realm), "kein Frieden angeboten: " + peace);
        int before = Coins.total(player);
        act(helper, player, envoy, Diplomacy.Offer.PEACE);
        helper.assertValueEqual(before - Coins.total(player), peace.price(), "Sühnegeld");
        helper.assertTrue(!state.atWar(realm, player.getUUID()), "noch Krieg");
        helper.assertValueEqual(Diplomacy.standing(level, realm, player.getUUID()), Diplomacy.Standing.PEACE, "Stand");
        // Wortbruch: gleich wieder Krieg
        Diplomacy.war(level, realm, player.getUUID());
        helper.assertTrue(Diplomacy.refusesUntil(level, realm, player.getUUID()) > level.getGameTime(), "kein Wortbruch");
        Diplomacy.Option again = option(level, player, realm, Diplomacy.Offer.PEACE);
        helper.assertTrue(again != null && !again.enabled(), "der Wortbrüchige darf gleich wieder verhandeln");
        state.reset(realm);
        envoy.discard();
        player.discard();
        helper.succeed();
    }

    /** Handelsvertrag (Rabatt, willkommen), Bündnis erst nach drei Tagen, Waffenhilfe, und Krieg bricht alles. */
    private static void treaties(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Realm realm = realm(helper, 300, -300);
        ServerPlayer player = player(helper, 5000);
        RealmEnvoyEntity envoy = envoy(helper, realm);
        RealmState state = RealmState.of(level);
        helper.assertTrue(!Diplomacy.welcome(level, realm, player), "willkommen ohne Vertrag");
        Diplomacy.Option alliance = option(level, player, realm, Diplomacy.Offer.ALLIANCE);
        helper.assertTrue(alliance != null && !alliance.enabled(), "Bündnis ohne Handelsvertrag");
        act(helper, player, envoy, Diplomacy.Offer.TRADE);
        helper.assertValueEqual(Diplomacy.standing(level, realm, player.getUUID()), Diplomacy.Standing.TRADE, "kein Handelsvertrag");
        helper.assertValueEqual(Diplomacy.discount(level, realm, player.getUUID()), Diplomacy.TRADE_DISCOUNT, "Rabatt");
        helper.assertTrue(Diplomacy.welcome(level, realm, player), "Handelspartner nicht willkommen");
        alliance = option(level, player, realm, Diplomacy.Offer.ALLIANCE);
        helper.assertTrue(alliance != null && !alliance.enabled(), "Bündnis gleich nach dem Handelsvertrag");
        state.pact(realm, player.getUUID()).setSince(level.getGameTime() - Diplomacy.ALLIANCE_AFTER);
        act(helper, player, envoy, Diplomacy.Offer.ALLIANCE);
        helper.assertTrue(Diplomacy.allied(level, realm, player.getUUID()), "kein Bündnis");
        helper.assertValueEqual(Diplomacy.discount(level, realm, player.getUUID()), Diplomacy.ALLIANCE_DISCOUNT, "Rabatt im Bündnis");
        // Waffenhilfe: Krieger, die ihm folgen und ihn nicht angreifen
        act(helper, player, envoy, Diplomacy.Offer.AID);
        List<RealmWarriorEntity> aid = level.getEntitiesOfClass(RealmWarriorEntity.class, envoy.getBoundingBox().inflate(6.0),
                w -> player.getUUID().equals(w.escortOf()));
        helper.assertValueEqual(aid.size(), Diplomacy.aidSize(realm), "Waffenhilfe");
        helper.assertTrue(aid.stream().noneMatch(w -> w.isIntruder(player)), "die Waffenhilfe greift ihren Herrn an");
        Diplomacy.Option more = option(level, player, realm, Diplomacy.Offer.AID);
        helper.assertTrue(more != null && !more.enabled(), "gleich noch einmal Waffenhilfe");
        // Krieg: alles nichtig (kein Wortbruch: es gab keinen Frieden)
        Diplomacy.war(level, realm, player.getUUID());
        helper.assertTrue(!Diplomacy.allied(level, realm, player.getUUID()) && Diplomacy.discount(level, realm, player.getUUID()) == 0,
                "Bündnis übersteht den Krieg");
        helper.assertTrue(Diplomacy.refusesUntil(level, realm, player.getUUID()) <= level.getGameTime(), "Wortbruch ohne Frieden");
        aid.forEach(RealmWarriorEntity::discard);
        state.reset(realm);
        envoy.discard();
        player.discard();
        helper.succeed();
    }

    /** Ein geschlagenes Reich unterwirft sich und zahlt Tribut, beim Gesandten abzuholen. */
    private static void submit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Realm realm = realm(helper, -300, -300);
        ServerPlayer player = player(helper, 0);
        RealmEnvoyEntity envoy = envoy(helper, realm);
        RealmState state = RealmState.of(level);
        Diplomacy.war(level, realm, player.getUUID());
        helper.assertTrue(option(level, player, realm, Diplomacy.Offer.SUBMIT) == null, "Unterwerfung ohne Verluste");
        int garrison = CastlePlan.of(realm).garrison(realm).size();
        for (int i = 0; i < (garrison + 1) / 2; i++) {
            state.warriorFallen(realm);
        }
        act(helper, player, envoy, Diplomacy.Offer.SUBMIT);
        helper.assertTrue(!state.atWar(realm, player.getUUID()) && state.pact(realm, player.getUUID()).tributary(), "nicht unterworfen");
        helper.assertTrue(Diplomacy.welcome(level, realm, player), "der Herr des unterworfenen Reichs ist nicht willkommen");
        Diplomacy.Option nothing = option(level, player, realm, Diplomacy.Offer.TRIBUTE);
        helper.assertTrue(nothing != null && !nothing.enabled(), "Tribut gleich nach der Unterwerfung");
        state.pact(realm, player.getUUID()).setTributeFrom(level.getGameTime() - 3 * Diplomacy.DAY - 100);
        act(helper, player, envoy, Diplomacy.Offer.TRIBUTE);
        helper.assertValueEqual(Coins.total(player), 3 * Diplomacy.tributePerDay(realm), "Tribut für drei Tage");
        helper.assertTrue(Diplomacy.tributeDays(level, realm, player.getUUID()) == 0, "Tribut doppelt");
        state.reset(realm);
        envoy.discard();
        player.discard();
        helper.succeed();
    }

    /** Unter der weißen Fahne greifen die Krieger nicht an; wer unter ihr zuschlägt, begeht Verrat. */
    private static void flag(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Realm realm = realm(helper, 600, 600);
        ServerPlayer player = player(helper, 0);
        BlockPos at = helper.absolutePos(new BlockPos(2, 1, 2));
        player.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        RealmWarriorEntity warrior = ModEntities.REALM_WARRIORS.get(WarriorRole.FOOTMAN).get().create(level, EntitySpawnReason.EVENT);
        if (warrior == null) {
            throw helper.assertionException("kein Krieger");
        }
        warrior.setRealm(realm);
        warrior.snapTo(at.getX() + 4.5, at.getY(), at.getZ() + 0.5);
        level.addFreshEntity(warrior);
        Diplomacy.war(level, realm, player.getUUID());
        helper.assertTrue(warrior.isIntruder(player), "im Krieg kein Feind");
        ItemStack white = new ItemStack(Items.BANNER.pick(DyeColor.WHITE));
        player.setItemInHand(InteractionHand.MAIN_HAND, white);
        helper.assertTrue(Diplomacy.whiteFlag(player) && !warrior.isIntruder(player), "die weiße Fahne gilt nicht");
        // ein weißes Banner mit Muster ist keine weiße Fahne
        ItemStack painted = white.copy();
        painted.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder()
                .addIfRegistered(level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN), BannerPatterns.BORDER, DyeColor.RED).build());
        player.setItemInHand(InteractionHand.MAIN_HAND, painted);
        helper.assertTrue(!Diplomacy.whiteFlag(player), "ein bemaltes Banner gilt als weiße Fahne");
        // Verrat: unter der Fahne zuschlagen
        player.setItemInHand(InteractionHand.MAIN_HAND, white);
        warrior.hurtServer(level, level.damageSources().playerAttack(player), 1.0f);
        RealmState.Pact pact = RealmState.of(level).pact(realm, player.getUUID());
        helper.assertTrue(pact.faithlessUntil() > level.getGameTime() && pact.refuseUntil() > level.getGameTime(), "kein Verrat");
        helper.assertTrue(warrior.isIntruder(player), "die Fahne des Verräters gilt noch");
        warrior.discard();
        RealmState.of(level).reset(realm);
        player.discard();
        helper.succeed();
    }

    /** Gefangene: gegen ein Ehrenwort zurück (mit Namen und Rang), freikaufen, und Lösegeld für Ehrenworte. */
    private static void prisoners(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Realm realm = realm(helper, -600, 600);
        ServerPlayer player = player(helper, 2000);
        RealmEnvoyEntity envoy = envoy(helper, realm);
        RealmState state = RealmState.of(level);
        SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (soldier == null) {
            throw helper.assertionException("kein Soldat");
        }
        BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
        soldier.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        soldier.setOwner(player);
        soldier.giveRandomName();
        soldier.setRank(1);
        level.addFreshEntity(soldier);
        String name = soldier.getPersonalName();
        Diplomacy.imprison(level, soldier, realm);
        helper.assertTrue(soldier.isRemoved(), "der Gefangene steht noch da");
        helper.assertValueEqual(state.prisoners(realm, player.getUUID()).size(), 1, "Gefangene");
        // ohne Ehrenwort: kein Austausch, aber freikaufen
        helper.assertTrue(option(level, player, realm, Diplomacy.Offer.EXCHANGE) == null, "Austausch ohne Ehrenwort");
        Diplomacy.Option buy = option(level, player, realm, Diplomacy.Offer.BUYBACK);
        helper.assertTrue(buy != null && buy.price() == 27 * 2, "Freikaufen kostet " + (buy == null ? "-" : buy.price()));
        // mit einem Ehrenwort: Austausch
        player.getInventory().add(ParoleItem.of(realm, WarriorRole.KNIGHT, "Konrad"));
        act(helper, player, envoy, Diplomacy.Offer.EXCHANGE);
        helper.assertTrue(state.prisoners(realm, player.getUUID()).isEmpty(), "noch gefangen");
        List<SoldierEntity> back = level.getEntitiesOfClass(SoldierEntity.class, new AABB(envoy.blockPosition()).inflate(6.0),
                s -> name.equals(s.getPersonalName()));
        helper.assertTrue(back.size() == 1 && back.getFirst().isOwnedBy(player) && back.getFirst().getRank() == 1, "nicht zurück: " + back);
        helper.assertTrue(Diplomacy.paroles(player, realm).isEmpty(), "das Ehrenwort ist noch da");
        // noch einmal gefangen, dann freigekauft
        Diplomacy.imprison(level, back.getFirst(), realm);
        int before = Coins.total(player);
        act(helper, player, envoy, Diplomacy.Offer.BUYBACK);
        helper.assertValueEqual(before - Coins.total(player), 27 * 2, "Preis beim Freikaufen");
        helper.assertTrue(state.prisoners(realm, player.getUUID()).isEmpty(), "nicht freigekauft");
        // Lösegeld für einen Hauptmann
        player.getInventory().add(ParoleItem.of(realm, WarriorRole.CAPTAIN, "Gunther"));
        before = Coins.total(player);
        act(helper, player, envoy, Diplomacy.Offer.RANSOM);
        helper.assertValueEqual(Coins.total(player) - before, Diplomacy.ransom(realm, WarriorRole.CAPTAIN), "Lösegeld");
        for (SoldierEntity s : level.getEntitiesOfClass(SoldierEntity.class, new AABB(envoy.blockPosition()).inflate(8.0))) {
            s.discard();
        }
        state.reset(realm);
        envoy.discard();
        player.discard();
        helper.succeed();
    }

    /** Ein Ritter ergibt sich: Er kniet, der Spieler hat sein Ehrenwort, das Reich liegt mit ihm im Krieg, und dann zieht er ab. */
    private static void yieldTest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Realm realm = realm(helper, 600, -600);
        ServerPlayer player = player(helper, 0);
        RealmWarriorEntity knight = ModEntities.REALM_WARRIORS.get(WarriorRole.KNIGHT).get().create(level, EntitySpawnReason.EVENT);
        if (knight == null) {
            throw helper.assertionException("kein Ritter");
        }
        BlockPos at = helper.absolutePos(new BlockPos(2, 1, 2));
        knight.setRealm(realm);
        knight.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        level.addFreshEntity(knight);
        knight.yieldTo(level, player);
        helper.assertTrue(knight.isAlive() && knight.hasYielded(), "der Ritter ergibt sich nicht");
        List<ItemStack> paroles = Diplomacy.paroles(player, realm);
        helper.assertTrue(paroles.size() == 1 && ParoleItem.role(paroles.getFirst()) == WarriorRole.KNIGHT, "kein Ehrenwort");
        helper.assertTrue(RealmState.of(level).atWar(realm, player.getUUID()), "kein Krieg nach dem Kampf");
        helper.assertTrue(!knight.hurtServer(level, level.damageSources().playerAttack(player), 10.0f), "wer sich ergab, wird verwundet");
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(knight.isRemoved(), "der Ritter zieht nicht ab");
            RealmState.of(level).reset(realm);
            player.discard();
            helper.succeed();
        });
    }
}
