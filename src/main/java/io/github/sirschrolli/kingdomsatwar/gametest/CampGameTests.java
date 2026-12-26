package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.army.Provisions;
import io.github.sirschrolli.kingdomsatwar.army.Recruitment;
import io.github.sirschrolli.kingdomsatwar.army.Training;
import io.github.sirschrolli.kingdomsatwar.camp.Camp;
import io.github.sirschrolli.kingdomsatwar.camp.FieldKitchenBlock;
import io.github.sirschrolli.kingdomsatwar.camp.FieldKitchenBlockEntity;
import io.github.sirschrolli.kingdomsatwar.camp.TentBlock;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zum Heerlager (3.0.6): das Zelt (zwei Teile, als Merkpunkt zu finden, nur einmal zurück beim Abbauen, man liegt auf der
 * Bettrolle), die Nachtruhe der Soldaten (nachts ins Zelt, morgens geheilt heraus), die Feldküche (Essen hinein, Eintopf heraus,
 * warmes Frühstück für die Soldaten), der Feldscher (verbindet Verwundete) und der Verband, die Ausbildung zum Feldscher und
 * der Nachlass beim Heilen am Feldherrentisch.
 */
final class CampGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TENT =
            ModGameTests.TEST_FUNCTIONS.register("camp_tent", () -> CampGameTests::tent);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NIGHT =
            ModGameTests.TEST_FUNCTIONS.register("camp_night", () -> CampGameTests::night);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KITCHEN =
            ModGameTests.TEST_FUNCTIONS.register("camp_kitchen", () -> CampGameTests::kitchen);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SURGEON =
            ModGameTests.TEST_FUNCTIONS.register("camp_surgeon", () -> CampGameTests::surgeon);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BANDAGE =
            ModGameTests.TEST_FUNCTIONS.register("camp_bandage", () -> CampGameTests::bandage);

    private CampGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> plain = event.registerEnvironment(KingdomsAtWar.id("camp"));
        // eigener Durchgang: der Test stellt die Uhr auf Mitternacht und später auf den Morgen
        Holder<TestEnvironmentDefinition<?>> night = event.registerEnvironment(KingdomsAtWar.id("camp_night"));
        add(event, plain, TENT, 100);
        add(event, night, NIGHT, 1600);
        add(event, plain, KITCHEN, 100);
        add(event, plain, SURGEON, 400);
        add(event, plain, BANDAGE, 100);
    }

    private static void add(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment,
            DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test, int maxTicks) {
        event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                new TestData<>(environment, Level.OVERWORLD, ARENA, maxTicks, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
    }

    private static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.connection.markClientLoaded();
        player.getAbilities().instabuild = false;
        player.getAbilities().invulnerable = true;
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        return player;
    }

    private static SoldierEntity soldier(ServerLevel level, SoldierType type, Vec3 at, ServerPlayer owner, int mode) {
        SoldierEntity soldier = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.COMMAND);
        soldier.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(soldier.blockPosition()), EntitySpawnReason.COMMAND, null);
        level.addFreshEntity(soldier);
        soldier.setOwner(owner);
        soldier.setMode(mode, soldier.blockPosition());
        return soldier;
    }

    /** Ein Zelt mit dem Kopfteil bei {@code head}, der Eingang (das Fußteil) zur Seite {@code facing.getOpposite()}. */
    private static BlockPos tent(GameTestHelper helper, BlockPos head, Direction facing) {
        BlockState state = Camps.TENT.get().defaultBlockState().setValue(AbstractBedBlock.FACING, facing).setValue(AbstractBedBlock.PART, BedPart.HEAD);
        helper.setBlock(head, state);
        helper.setBlock(head.relative(facing.getOpposite()), state.setValue(AbstractBedBlock.PART, BedPart.FOOT));
        return helper.absolutePos(head);
    }

    /** Das Fußteil zum Kopfteil {@code head} (absolut). */
    private static BlockPos foot(ServerLevel level, BlockPos head) {
        return head.relative(level.getBlockState(head).getValue(AbstractBedBlock.FACING).getOpposite());
    }

    /** Stellt die Uhr der Oberwelt (die Helligkeit folgt im nächsten Tick). */
    private static void time(GameTestHelper helper, int ticks) {
        ServerLevel level = helper.getLevel();
        level.dimensionType().defaultClock().ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
    }

    private static void leave(ServerPlayer player) {
        if (player.isSleeping()) {
            player.stopSleeping();
        }
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    // =====================================================================================
    // Zelt
    // =====================================================================================

    /**
     * Das Zelt: das Kopfteil ist ein Merkpunkt (das Fußteil nicht), man liegt auf der Bettrolle; baut man es am Fußteil ab,
     * kommt genau ein Zelt zurück.
     */
    private static void tent(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos head = tent(helper, new BlockPos(4, 1, 3), Direction.NORTH);
        BlockPos foot = head.south();
        helper.assertTrue(Camp.isTentHead(level.getBlockState(head)) && !Camp.isTentHead(level.getBlockState(foot)), "Kopf- und Fußteil verwechselt");
        List<BlockPos> found = Camp.tents(level, head, 8);
        helper.assertValueEqual(found, List.of(head), "Merkpunkte der Zelte");
        TentBlock block = (TentBlock) Camps.TENT.get();
        helper.assertTrue(block.getSleepHeight(level.getBlockState(head), level, head).orElse(-1) == 1.5 / 16.0, "man liegt nicht auf der Bettrolle");
        level.destroyBlock(foot, true);
        helper.runAfterDelay(2, () -> {
            helper.assertBlockNotPresent(Camps.TENT.get(), new BlockPos(4, 1, 3));
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(head).inflate(3), e -> e.getItem().is(Camps.TENT.get().asItem()));
            int count = drops.stream().mapToInt(e -> e.getItem().getCount()).sum();
            helper.assertValueEqual(count, 1, "Zelte nach dem Abbauen");
            drops.forEach(ItemEntity::discard);
            helper.succeed();
        });
    }

    // =====================================================================================
    // Nachtruhe
    // =====================================================================================

    /**
     * Mitternacht: Der Spieler legt sich in ein Zelt (auf die Bettrolle); wer ihm folgt, sucht sich ein freies Zelt und legt sich
     * auch hin – und steht mit ihm wieder auf. Ein verwundeter Soldat der Wache (auf Patrouille) sucht sich das dritte Zelt, geht
     * zum Eingang und schläft. Am Morgen steht er auf – geheilt –, das Zelt ist wieder frei.
     */
    private static void night(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        time(helper, 18000);
        BlockPos mine = tent(helper, new BlockPos(1, 1, 2), Direction.NORTH);
        BlockPos spare = tent(helper, new BlockPos(4, 1, 2), Direction.NORTH);
        BlockPos theirs = tent(helper, new BlockPos(7, 1, 2), Direction.NORTH);
        ServerPlayer player = player(helper, helper.absoluteVec(new Vec3(1.5, 1, 5.5)));
        SoldierEntity soldier = soldier(level, SoldierType.SWORDSMAN, helper.absoluteVec(new Vec3(7.5, 1, 7.5)), player, SoldierEntity.MODE_PATROL);
        soldier.setHealth(soldier.getMaxHealth() / 2);
        SoldierEntity follower = soldier(level, SoldierType.ARCHER, helper.absoluteVec(new Vec3(4.5, 1, 6.5)), player, SoldierEntity.MODE_FOLLOW);
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            helper.assertTrue(level.isDarkOutside(), "um Mitternacht ist es nicht dunkel");
            // der Spieler im eigenen Zelt
            level.getBlockState(mine).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(mine), Direction.UP, mine, false));
            helper.assertTrue(player.isSleeping() && player.getSleepingPos().map(mine::equals).orElse(false), "der Spieler schläft nicht im Zelt");
            // wie im Bett: Schlafhöhe (die Oberkante der Bettrolle) und Minecrafts eigener Zuschlag von 0,125
            helper.assertTrue(Math.abs(player.getY() - (mine.getY() + 1.5 / 16.0 + 0.125)) < 0.01, "der Spieler liegt nicht auf der Bettrolle: "
                    + (player.getY() - mine.getY()));
        }).thenWaitUntil(() -> helper.assertTrue(follower.isSleeping(), "wer dem Herrn folgt, legt sich nicht hin, während er schläft"))
                .thenExecute(() -> {
                    helper.assertTrue(follower.getSleepingPos().map(spare::equals).orElse(false), "das Gefolge liegt im falschen Zelt");
                    player.stopSleeping();
                    helper.assertFalse(level.getBlockState(mine).getValue(AbstractBedBlock.OCCUPIED), "das Zelt bleibt belegt");
                })
                .thenWaitUntil(() -> helper.assertFalse(follower.isSleeping(), "das Gefolge steht nicht mit dem Herrn auf"))
                .thenWaitUntil(() -> helper.assertTrue(soldier.isSleeping(), "der Soldat legt sich nicht ins Zelt"))
                .thenExecute(() -> {
                    helper.assertTrue(soldier.getSleepingPos().map(theirs::equals).orElse(false), "der Soldat liegt im falschen Zelt");
                    helper.assertTrue(level.getBlockState(theirs).getValue(AbstractBedBlock.OCCUPIED), "das Zelt ist nicht belegt");
                    // beide Teile zeigen die Decke über dem Schläfer
                    helper.assertTrue(level.getBlockState(foot(level, theirs)).getValue(AbstractBedBlock.OCCUPIED), "das Fußteil weiß nichts vom Schläfer");
                    helper.assertTrue(soldier.getHealth() < soldier.getMaxHealth(), "schon vor dem Morgen geheilt");
                })
                .thenIdle(60)
                .thenExecute(() -> time(helper, 24000 + 1000))
                .thenWaitUntil(() -> helper.assertFalse(soldier.isSleeping(), "der Soldat steht am Morgen nicht auf"))
                .thenExecute(() -> {
                    helper.assertValueEqual(soldier.getHealth(), soldier.getMaxHealth(), "Gesundheit nach der Nacht im Zelt");
                    helper.assertFalse(level.getBlockState(theirs).getValue(AbstractBedBlock.OCCUPIED), "das Zelt bleibt nach dem Aufstehen belegt");
                    helper.assertFalse(level.getBlockState(foot(level, theirs)).getValue(AbstractBedBlock.OCCUPIED), "die Decke bleibt liegen");
                    leave(player);
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Feldküche
    // =====================================================================================

    /**
     * Brot hinein (mit Schleichen der ganze Stapel): Eintopf im Kessel; mit einer Schüssel schöpft man einen Feldeintopf;
     * ein Soldat in der Nähe isst morgens hier warm (die Ration im Gepäck bleibt) und heilt an dem Tag schneller.
     */
    private static void kitchen(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(4, 1, 4), Camps.FIELD_KITCHEN.get());
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        FieldKitchenBlockEntity kitchen = (FieldKitchenBlockEntity) level.getBlockEntity(pos);
        helper.assertTrue(kitchen != null && kitchen.meals() == 0 && !level.getBlockState(pos).getValue(FieldKitchenBlock.STEW), "neue Küche nicht leer");
        ServerPlayer player = player(helper, helper.absoluteVec(new Vec3(4.5, 1, 2.5)));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 16));
        player.setShiftKeyDown(true);
        level.getBlockState(pos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
        player.setShiftKeyDown(false);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "das Brot ist nicht im Kessel");
        helper.assertValueEqual(kitchen.stock(), 16 * 5, "Vorrat im Kessel");
        helper.assertValueEqual(kitchen.meals(), 16 * 5 / 6, "Mahlzeiten im Kessel");
        helper.assertTrue(level.getBlockState(pos).getValue(FieldKitchenBlock.STEW), "kein Eintopf zu sehen");
        // eine Schüssel Eintopf
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL));
        level.getBlockState(pos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(player.getMainHandItem().is(Camps.FIELD_STEW.get()), "kein Feldeintopf geschöpft");
        helper.assertValueEqual(kitchen.meals(), 16 * 5 / 6 - 1, "Mahlzeiten nach dem Schöpfen");
        // Eintopf geht nicht wieder hinein
        level.getBlockState(pos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(player.getMainHandItem().is(Camps.FIELD_STEW.get()), "Feldeintopf wieder in den Kessel gekippt");
        // warmes Frühstück für einen Soldaten
        SoldierEntity soldier = soldier(level, SoldierType.ARCHER, helper.absoluteVec(new Vec3(6.5, 1, 6.5)), player, SoldierEntity.MODE_HOLD);
        long day = Provisions.day(level);
        soldier.setRations(3);
        int rations = soldier.getRations();
        int meals = kitchen.meals();
        soldier.setFedDay(day - 1);
        soldier.rationTick(level);
        helper.assertTrue(soldier.hadHotMeal(level), "der Soldat hat nicht warm gegessen");
        helper.assertValueEqual(soldier.getRations(), rations, "Rationen im Gepäck");
        helper.assertValueEqual(kitchen.meals(), meals - 1, "Mahlzeiten nach dem Frühstück");
        // leer: wieder aus dem Gepäck
        kitchen.setStock(0);
        helper.assertFalse(level.getBlockState(pos).getValue(FieldKitchenBlock.STEW), "leerer Kessel zeigt Eintopf");
        soldier.setFedDay(day - 1);
        soldier.rationTick(level);
        helper.assertValueEqual(soldier.getRations(), rations - 1, "ohne Eintopf keine Ration aus dem Gepäck gegessen");
        leave(player);
        helper.succeed();
    }

    // =====================================================================================
    // Feldscher und Verband
    // =====================================================================================

    /** Der Feldscher (mit einem Verband in der Hand) verbindet einen verwundeten Kameraden. */
    private static void surgeon(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
        SoldierEntity surgeon = soldier(level, SoldierType.FIELD_SURGEON, helper.absoluteVec(new Vec3(3.5, 1, 4.5)), player, SoldierEntity.MODE_HOLD);
        SoldierEntity wounded = soldier(level, SoldierType.SWORDSMAN, helper.absoluteVec(new Vec3(5.5, 1, 4.5)), player, SoldierEntity.MODE_HOLD);
        helper.assertTrue(surgeon.getMainHandItem().is(Camps.BANDAGE.get()), "der Feldscher hat keinen Verband in der Hand");
        float start = wounded.getMaxHealth() - 10;
        wounded.setHealth(start);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(wounded.getHealth() >= start + SoldierEntity.SURGEON_HEAL - 0.01f,
                        "der Feldscher verbindet nicht: " + wounded.getHealth()))
                .thenExecute(() -> leave(player))
                .thenSucceed();
    }

    /**
     * Verband aus der Hand: heilt einen eigenen Verwundeten (ein Verband geht drauf), an einem Unverletzten nicht. Am
     * Feldherrentisch wird ein Bogenschütze mit acht Verbänden zum Feldscher; mit ihm im Lager kostet das Heilen die Hälfte.
     */
    private static void bandage(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(4, 1, 4), ModBlocks.RECRUITMENT_TABLE.get());
        BlockPos table = helper.absolutePos(new BlockPos(4, 1, 4));
        ServerPlayer player = player(helper, helper.absoluteVec(new Vec3(4.5, 1, 2.5)));
        SoldierEntity swordsman = soldier(level, SoldierType.SWORDSMAN, helper.absoluteVec(new Vec3(2.5, 1, 4.5)), player, SoldierEntity.MODE_HOLD);
        float start = swordsman.getMaxHealth() - 10;
        swordsman.setHealth(start);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Camps.BANDAGE.get(), 2));
        swordsman.interact(player, InteractionHand.MAIN_HAND, swordsman.position());
        helper.assertValueEqual(swordsman.getHealth(), start + SoldierEntity.BANDAGE_HEAL, "Gesundheit nach dem Verband");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "Verbände nach dem Verbinden");
        swordsman.setHealth(swordsman.getMaxHealth());
        swordsman.interact(player, InteractionHand.MAIN_HAND, swordsman.position());
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "Verband an einem Unverletzten verbraucht");
        // die Ausbildung zum Feldscher
        helper.assertValueEqual(Training.promotions(SoldierType.ARCHER), List.of(SoldierType.CROSSBOWMAN, SoldierType.FIELD_SURGEON),
                "Wege des Bogenschützen");
        Training.Cost cost = Training.promoteCost(SoldierType.ARCHER, SoldierType.FIELD_SURGEON);
        helper.assertTrue(cost != null && cost.coins() == 36, "Preis der Ausbildung zum Feldscher");
        SoldierEntity archer = soldier(level, SoldierType.ARCHER, helper.absoluteVec(new Vec3(6.5, 1, 4.5)), player, SoldierEntity.MODE_HOLD);
        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(ModItems.GOLD_COIN.get(), 1));
        helper.assertTrue(Training.train(player, table, archer.getId(), Training.Action.PROMOTE, SoldierType.FIELD_SURGEON)
                == Recruitment.Result.NOT_ENOUGH, "Feldscher ohne Verbände");
        player.getInventory().add(new ItemStack(Camps.BANDAGE.get(), 8));
        int coins = Coins.total(player);
        helper.assertTrue(Training.train(player, table, archer.getId(), Training.Action.PROMOTE, SoldierType.FIELD_SURGEON)
                == Recruitment.Result.PROMOTED, "Ausbildung zum Feldscher klappt nicht");
        helper.assertValueEqual(Coins.total(player), coins - 36, "Münzen nach der Ausbildung zum Feldscher");
        helper.assertValueEqual(player.getInventory().countItem(Camps.BANDAGE.get()), 0, "Verbände nach der Ausbildung");
        List<SoldierEntity> camp = Training.camp(player, table);
        SoldierEntity surgeon = camp.stream().filter(s -> s.getSoldierType() == SoldierType.FIELD_SURGEON).findFirst().orElse(null);
        helper.assertTrue(surgeon != null && surgeon.getMainHandItem().is(Camps.BANDAGE.get()), "kein Feldscher mit Verband im Lager");
        helper.assertTrue(Training.surgeonIn(camp), "der Feldscher zählt nicht");
        // der Nachlass beim Heilen
        swordsman.setHealth(4);
        int full = Training.healCost(swordsman, false);
        int half = Training.healCost(swordsman, true);
        helper.assertTrue(full > 2 && half == (full + 1) / 2, "Nachlass mit Feldscher: " + full + " → " + half);
        leave(player);
        helper.succeed();
    }
}
