package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.army.Garrison;
import io.github.sirschrolli.kingdomsatwar.army.Provisions;
import io.github.sirschrolli.kingdomsatwar.army.Recruitment;
import io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CatchUp;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Coronation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Material;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownFood;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownStorage;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownEdge;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownTier;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownView;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.network.OpenTownPayload;
import io.github.sirschrolli.kingdomsatwar.network.OpenTradePayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.world.SealState;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der eigenen Siedlung: Banner setzen (gründen, versetzen, zu nah), Bürger anheuern (Lohn, Betten, Werkstätten),
 * Baupläne (alle Gebäude in allen Drehungen), der Baumeister baut eine Baustelle Block für Block, Handel mit Grenze und
 * Echtzeit-Pause, Speichern der Bürger und die Krönung.
 *
 * <p>Jeder Test mit einer Siedlung läuft in einer eigenen Testumgebung (also in einem eigenen Durchgang) und räumt vorher
 * alle Siedlungen weg – so kommen sich die Siedlungen der Tests nicht in die Quere (Mindestabstand).
 */
final class TownGameTests {
    static final Identifier TOWN = KingdomsAtWar.id("test_town");
    /** Mitte der Testfläche (48 × 48, Steinboden). */
    static final BlockPos CENTER = new BlockPos(24, 1, 24);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_FOUND =
            ModGameTests.TEST_FUNCTIONS.register("town_found", () -> TownGameTests::townFound);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_BLUEPRINTS =
            ModGameTests.TEST_FUNCTIONS.register("town_blueprints", () -> TownGameTests::townBlueprints);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_BUILDER =
            ModGameTests.TEST_FUNCTIONS.register("town_builder", () -> TownGameTests::townBuilder);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_BUILDER_TALL =
            ModGameTests.TEST_FUNCTIONS.register("town_builder_tall", () -> TownGameTests::townBuilderTall);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_STORAGE =
            ModGameTests.TEST_FUNCTIONS.register("town_storage", () -> TownGameTests::townStorage);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_EVENING =
            ModGameTests.TEST_FUNCTIONS.register("town_evening", () -> TownGameTests::townEvening);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_TRADE =
            ModGameTests.TEST_FUNCTIONS.register("town_trade", () -> TownGameTests::townTrade);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_CROWN =
            ModGameTests.TEST_FUNCTIONS.register("town_crown", () -> TownGameTests::townCrown);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_FOOD =
            ModGameTests.TEST_FUNCTIONS.register("town_food", () -> TownGameTests::townFood);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_GARRISON =
            ModGameTests.TEST_FUNCTIONS.register("town_garrison", () -> TownGameTests::townGarrison);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_LUMBERJACK =
            ModGameTests.TEST_FUNCTIONS.register("town_lumberjack", () -> TownGameTests::townLumberjack);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_COUNCIL =
            ModGameTests.TEST_FUNCTIONS.register("town_council", () -> TownGameTests::townCouncil);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_PLAN_IN_FRONT =
            ModGameTests.TEST_FUNCTIONS.register("town_plan_in_front", () -> TownGameTests::townPlanInFront);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_FENCE_GATE =
            ModGameTests.TEST_FUNCTIONS.register("town_fence_gate", () -> TownGameTests::townFenceGate);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_UNSTUCK =
            ModGameTests.TEST_FUNCTIONS.register("town_unstuck", () -> TownGameTests::townUnstuck);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_BED_LATE =
            ModGameTests.TEST_FUNCTIONS.register("town_bed_late", () -> TownGameTests::townBedLate);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_ROUTINE =
            ModGameTests.TEST_FUNCTIONS.register("town_routine", () -> TownGameTests::townRoutine);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_WORKDAY =
            ModGameTests.TEST_FUNCTIONS.register("town_workday", () -> TownGameTests::townWorkday);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_CATCH_UP =
            ModGameTests.TEST_FUNCTIONS.register("town_catch_up", () -> TownGameTests::townCatchUp);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_RELOAD =
            ModGameTests.TEST_FUNCTIONS.register("town_reload", () -> TownGameTests::townReload);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_FIELD_REPAIR =
            ModGameTests.TEST_FUNCTIONS.register("town_field_repair", () -> TownGameTests::townFieldRepair);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN_EDGE =
            ModGameTests.TEST_FUNCTIONS.register("town_edge", () -> TownGameTests::townEdge);

    private TownGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        event.registerTest(TOWN_BLUEPRINTS.getId(), new FunctionGameTestInstance(TOWN_BLUEPRINTS.key(),
                new TestData<>(environment, Level.OVERWORLD, TOWN, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        // jede Siedlung in einem eigenen Durchgang
        own(event, TOWN_FOUND, "town_found", 200);
        own(event, TOWN_BUILDER, "town_builder", 4000);
        own(event, TOWN_BUILDER_TALL, "town_builder_tall", 12000);
        own(event, TOWN_STORAGE, "town_storage", 200);
        own(event, TOWN_EVENING, "town_evening", 1200);
        own(event, TOWN_TRADE, "town_trade", 4000);
        own(event, TOWN_CROWN, "town_crown", 1000);
        own(event, TOWN_FOOD, "town_food", 200);
        own(event, TOWN_GARRISON, "town_garrison", 300);
        own(event, TOWN_LUMBERJACK, "town_lumberjack", 4000);
        own(event, TOWN_COUNCIL, "town_council", 200);
        own(event, TOWN_PLAN_IN_FRONT, "town_plan_in_front", 100);
        own(event, TOWN_FENCE_GATE, "town_fence_gate", 600);
        own(event, TOWN_UNSTUCK, "town_unstuck", 400);
        own(event, TOWN_BED_LATE, "town_bed_late", 200);
        own(event, TOWN_ROUTINE, "town_routine", 2400);
        own(event, TOWN_WORKDAY, "town_workday", 2700);
        own(event, TOWN_CATCH_UP, "town_catch_up", 1200);
        own(event, TOWN_RELOAD, "town_reload", 2800);
        own(event, TOWN_FIELD_REPAIR, "town_field_repair", 1600);
        own(event, TOWN_EDGE, "town_edge", 200);
    }

    /**
     * Seit 1.1.1 (gewünscht: „soll man mit einem Bauplan für ein Haus in der Siedlung auch den Siedlungsrand sehen können“): Wer einen Bauplan in der Hand hält, erfährt,
     * wo der Rand seiner Siedlung verläuft – auch der Mitregent, auch wenn er gerade davor steht, und niemand, den die Siedlung nichts angeht. Der Rand wächst mit ihr.
     * Und die Vorschau färbt ihren Rahmen genau dort rot, wo der Server den Bau als „außerhalb“ ablehnt.
     */
    private static void townEdge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        io.netty.channel.embedded.EmbeddedChannel[] channels = new io.netty.channel.embedded.EmbeddedChannel[3];
        ServerPlayer lord = MageGameTests.survivalPlayer(helper, "edge-lord", channels, 0);
        ServerPlayer friend = MageGameTests.survivalPlayer(helper, "edge-friend", channels, 1);
        ServerPlayer guest = MageGameTests.survivalPlayer(helper, "edge-guest", channels, 2);
        try {
            for (ServerPlayer p : List.of(lord, friend, guest)) {
                Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(p == lord ? 22 : p == friend ? 26 : 28, 1, 22)));
                p.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), 0.0f, 0.0f, true);
            }
            Town town = found(helper, lord, new BlockPos(24, 1, 24));
            helper.assertValueEqual(TownManager.appoint(lord, town, friend), TownManager.CouncilResult.APPOINTED, "Ernennen");
            ItemStack plan = io.github.sirschrolli.kingdomsatwar.item.BlueprintItem.of(BuildingType.HOUSE);
            helper.assertTrue(TownEdge.of(lord) == null, "Ohne Bauplan in der Hand kommt der Rand");
            var edge = new io.github.sirschrolli.kingdomsatwar.network.TownEdgePayload(town.banner(), TownTier.CAMP.radius(), town.name());
            lord.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, plan.copy());
            helper.assertValueEqual(TownEdge.of(lord), edge, "Bauplan in der Nebenhand");
            for (ServerPlayer p : List.of(lord, friend, guest)) {
                p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, plan.copy());
            }
            helper.assertValueEqual(TownEdge.of(lord), edge, "Der Herr");
            helper.assertValueEqual(TownEdge.of(friend), edge, "Der Mitregent");
            helper.assertTrue(TownEdge.of(guest) == null, "Ein Gast sieht den Rand einer fremden Siedlung");
            for (ServerPlayer p : List.of(lord, friend)) {
                p.teleportTo(level, town.banner().getX() + 60.5, town.banner().getY(), town.banner().getZ() + 0.5, java.util.Set.of(), 0.0f, 0.0f, true);
                helper.assertValueEqual(TownEdge.of(p), edge, "Vor der Siedlung: " + p.getName().getString());
            }
            // (hat niemand ein Spiel, das die Nachricht versteht, geht sie nur nicht hinaus)
            TownEdge.show(server);

            // vier Bürger mehr, und der Rand rückt hinaus
            for (int i = 0; i < TownTier.HAMLET.residents(); i++) {
                helper.assertTrue(TownManager.spawnCitizen(level, town, Profession.BUILDER) != null, "Kein Bürger");
            }
            var grown = TownEdge.of(lord);
            helper.assertTrue(grown != null && grown.radius() == TownTier.HAMLET.radius() && grown.radius() == town.radius(), "Nach vier Bürgern: " + grown);

            // Rahmen und Server sind sich an jeder Stelle einig, in jeder Drehung
            int inside = 0;
            int outside = 0;
            for (Rotation rotation : Rotation.values()) {
                for (int dx = -48; dx <= 48; dx += 4) {
                    for (int dz = -48; dz <= 48; dz += 4) {
                        BlockPos origin = town.banner().offset(dx, 0, dz);
                        BoundingBox box = io.github.sirschrolli.kingdomsatwar.item.BlueprintItem.outline(plan, BuildingType.HOUSE, origin, rotation);
                        boolean allowed = TownEdge.allows(grown.banner(), grown.radius(), box, origin, false, false);
                        TownManager.PlaceResult result = TownManager.check(level, town, BuildingType.HOUSE, 0, origin, rotation);
                        helper.assertTrue(allowed == (result != TownManager.PlaceResult.OUTSIDE), "Haus bei " + dx + "/" + dz + " (" + rotation + "): Der Rahmen ist "
                                + (allowed ? "golden" : "rot") + ", der Server sagt " + result);
                        boolean corners = town.contains(level.dimension(), new BlockPos(box.minX(), 0, box.minZ())) && town.contains(level.dimension(), new BlockPos(box.maxX(), 0, box.maxZ()))
                                && town.contains(level.dimension(), new BlockPos(box.minX(), 0, box.maxZ())) && town.contains(level.dimension(), new BlockPos(box.maxX(), 0, box.minZ()));
                        helper.assertValueEqual(allowed, corners, "Vier Ecken in der Siedlung, bei " + dx + "/" + dz);
                        if (allowed) {
                            inside++;
                        } else {
                            outside++;
                        }
                    }
                }
            }
            helper.assertTrue(inside > 200 && outside > 200, "Der Versuch taugt nichts: " + inside + " drinnen, " + outside + " draußen");
            // ein Burgbaustein steht auf dem Rand, ein Haus an derselben Stelle ragte hinaus
            BlockPos onEdge = town.banner().offset(town.radius() - 1, 0, 0);
            BoundingBox wide = new BoundingBox(onEdge.getX() - 5, onEdge.getY(), onEdge.getZ() - 5, onEdge.getX() + 5, onEdge.getY() + 8, onEdge.getZ() + 5);
            helper.assertTrue(TownEdge.allows(town.banner(), town.radius(), wide, onEdge, true, false) && !TownEdge.allows(town.banner(), town.radius(), wide, onEdge, false, false),
                    "Burgbaustein auf dem Rand");
            helper.succeed();
        } finally {
            clearTowns(server);
            leave(helper, lord, friend, guest);
        }
    }

    /**
     * Seit 1.0 Beta 15 (beim Testen gewünscht: „Auch wenn man das Spiel verlässt, soll der Baumeister etc. weiterarbeiten“):
     * Die Siedlung war einen Tag lang nicht geladen. Kommt der Herr zurück, holt sie die verpasste Arbeit nach – der Baumeister
     * baut sein Haus mit den Baustoffen aus dem Lager fertig, Bauer, Holzfäller und Bergmann legen ihre Ausbeute in ihre Truhen.
     * Wer die ganze Zeit da war, holt nichts nach (auch nicht, wenn die Zeit springt), eine kurze Abwesenheit auch nicht, und
     * fehlen Baustoffe, wartet die nächste Baustelle darauf. Damit nur das Nachholen zählt, stehen die Bürger still – und im Lager
     * liegt Brot, denn wer hungert, hat beim Nachholen nichts geschafft (nur Bauer und Baumeister).
     */
    private static void townCatchUp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        clearArea(helper);
        helper.setTime(1000);
        ServerPlayer owner = player(helper, new BlockPos(20, 1, 22));
        Town town = found(helper, owner, CENTER);
        Coins.give(owner, 6000);
        BlockPos fieldOrigin = originFor(helper, BuildingType.FIELD, 10, 10);
        BlockPos hutOrigin = originFor(helper, BuildingType.LUMBER_HUT, 38, 10);
        BlockPos mineOrigin = originFor(helper, BuildingType.MINE, 10, 38);
        BlockPos houseOrigin = originFor(helper, BuildingType.HOUSE, 36, 36);
        TownManager.buildInstantly(level, town, BuildingType.FIELD, fieldOrigin, Rotation.NONE);
        TownManager.buildInstantly(level, town, BuildingType.LUMBER_HUT, hutOrigin, Rotation.NONE);
        TownManager.buildInstantly(level, town, BuildingType.MINE, mineOrigin, Rotation.NONE);
        helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.HOUSE, houseOrigin, Rotation.NONE), TownManager.PlaceResult.PLACED,
                "Baustelle");
        TownStorage.supply(level, helper.absolutePos(CENTER.offset(3, 0, 0)), BuildingType.HOUSE.costs());
        int supplied = sum(TownStorage.counts(level, town));
        // Brot für alle: Gleich springt die Zeit einen Tag weiter, und wer dann nichts zu essen findet, hungert. Ohne Brot hing es an der
        // Nummer des Bürgers, ob er schon vor dem Sprung zum ersten Mal nach seiner Mahlzeit sah (alle hundert Ticks; der erste Tag ist
        // frei) – dann kamen Holzfäller oder Bergmann mit leeren Händen, und der Test scheiterte je nach Reihenfolge der anderen Tests.
        helper.assertTrue(TownStorage.store(level, town, new ItemStack(Items.BREAD, 64), town.banner()).isEmpty(), "Kein Platz für das Brot");
        long today = Math.floorDiv(level.getOverworldClockTime(), 24000L);
        CitizenEntity builder = null;
        List<CitizenEntity> staff = new java.util.ArrayList<>();
        for (Profession p : List.of(Profession.BUILDER, Profession.FARMER, Profession.LUMBERJACK, Profession.MINER)) {
            CitizenEntity c = TownManager.spawnCitizen(level, town, p);
            helper.assertTrue(c != null, "Kein " + p.id());
            helper.assertTrue(p == Profession.BUILDER || c.getWork() != null, "Kein Arbeitsplatz für " + p.id());
            c.setNoAi(true);
            c.setFedDay(today); // heute schon gegessen: Nach dem Sprung braucht jeder seine Mahlzeit, ganz gleich, wann er nachsieht
            staff.add(c);
            if (p == Profession.BUILDER) {
                builder = c;
            }
        }
        CitizenEntity theBuilder = builder;
        Town.Building field = town.building(fieldOrigin);
        Town.Building hut = town.building(hutOrigin);
        Town.Building mine = town.building(mineOrigin);
        helper.assertTrue(field != null && hut != null && mine != null, "Werkstätten fehlen");
        Town.Project house = town.projects().getFirst();
        long[] mark = new long[1];
        boolean[] failed = new boolean[1];
        BlockPos secondOrigin = originFor(helper, BuildingType.HOUSE, 38, 24);
        helper.startSequence()
                // die Siedlung merkt sich, wann sie lief
                .thenWaitUntil(() -> helper.assertTrue(town.lastActive() > 0, "Die Siedlung merkt sich nicht, wann sie lief"))
                // wer da ist, wenn die Zeit springt (Schlafen, Zeitbefehl), hat nichts verpasst
                .thenExecute(() -> helper.setTime(level.getOverworldClockTime() + 24000))
                .thenIdle(120)
                .thenExecute(unlessFailed(failed, () -> {
                    for (CitizenEntity c : staff) {
                        helper.assertFalse(c.isHungry(), c.getProfession().id() + " hungert, obwohl Brot im Lager liegt");
                    }
                    helper.assertValueEqual(house.progress, 0, "Nachgeholt, obwohl die Siedlung die ganze Zeit da war");
                    helper.assertValueEqual(chestItems(level, hut) + chestItems(level, mine) + chestItems(level, field), 0,
                            "Ausbeute, obwohl die Siedlung die ganze Zeit da war");
                    // eine kurze Abwesenheit: nichts nachholen
                    town.setLastActive(level.getOverworldClockTime() - CatchUp.GAP / 2);
                    CatchUp.forget(town);
                }))
                .thenIdle(120)
                .thenExecute(unlessFailed(failed, () -> {
                    helper.assertValueEqual(house.progress, 0, "Nach einer kurzen Abwesenheit nachgeholt");
                    // ein ganzer Tag fort: beim Zurückkommen wird nachgeholt
                    mark[0] = level.getOverworldClockTime();
                    town.setLastActive(mark[0] - 24000);
                    CatchUp.forget(town);
                }))
                .thenWaitUntil(() -> helper.assertTrue(town.lastActive() >= mark[0], "Die Siedlung holt nicht nach"))
                .thenExecute(unlessFailed(failed, () -> {
                    Town.Building built = town.building(houseOrigin);
                    int used = supplied - sum(TownStorage.counts(level, town));
                    int harvest = chestItems(level, field);
                    int wood = chestItems(level, hut);
                    int ore = chestItems(level, mine);
                    KingdomsAtWar.LOGGER.info("[Test] Nachholen nach einem Tag: Haus {} (Fortschritt {} von {}), {} Einheiten Baustoff verbraucht, "
                            + "Ernte {}, Holz {}, Erz {}", built != null ? "fertig" : "im Bau", house.progress, house.steps().size(), used,
                            harvest, wood, ore);
                    helper.assertTrue(built != null && built.type() == BuildingType.HOUSE && town.projects().isEmpty(),
                            "Der Baumeister hat sein Haus nicht fertig gebaut: " + house.progress + " von " + house.steps().size());
                    helper.assertTrue(used >= supplied / 2, "Kaum Baustoffe verbraucht: " + used + " von " + supplied);
                    helper.assertTrue(harvest >= 15, "Der Bauer hat kaum geerntet: " + harvest);
                    helper.assertTrue(wood >= 20 && wood <= 40, "Holz des Holzfällers: " + wood);
                    helper.assertTrue(ore >= (CitizenEntity.WORK_UNTIL - CitizenEntity.WORK_FROM) / CatchUp.MINE_TICKS, "Erz des Bergmanns: " + ore);
                    // die nächste Baustelle: Das Lager ist leer (je nach Entwurf bliebe sonst genug übrig) – sie wartet auf Baustoffe
                    for (BlockPos chest : TownStorage.containers(level, town)) {
                        if (level.getBlockEntity(chest) instanceof net.minecraft.world.Container box) {
                            box.clearContent();
                        }
                    }
                    TownManager.unload(theBuilder); // auch was er noch bei sich trägt (bis zu vier Stapel je Baustoff)
                    helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.HOUSE, secondOrigin, Rotation.NONE),
                            TownManager.PlaceResult.PLACED, "Zweite Baustelle");
                    mark[0] = level.getOverworldClockTime();
                    town.setLastActive(mark[0] - 24000);
                    CatchUp.forget(town);
                }))
                .thenWaitUntil(() -> helper.assertTrue(town.lastActive() >= mark[0], "Die Siedlung holt nicht nach"))
                .thenExecute(unlessFailed(failed, () -> {
                    helper.assertTrue(!town.projects().isEmpty(), "Ohne Baustoffe fertig gebaut");
                    Town.Project second = town.projects().getFirst();
                    helper.assertTrue(second.waiting != null, "Die Baustelle wartet nicht auf Baustoffe");
                    helper.assertValueEqual(theBuilder.stock(second.waiting) + TownStorage.counts(level, town)[second.waiting.ordinal()], 0,
                            "Wartet auf " + second.waiting.name() + ", obwohl er noch da ist");
                    helper.assertTrue(second.progress < second.steps().size(), "Ohne Baustoffe fertig gebaut");
                    // höchstens zwei Arbeitstage, nur die Arbeitszeit
                    helper.assertValueEqual(CatchUp.workTicks(0, 10 * 24000L, 500, 9000), 2 * 8500L, "Höchstens zwei Arbeitstage");
                    helper.assertValueEqual(CatchUp.workTicks(8000, 10000, 500, 9000), 1000L, "Bis zum Feierabend");
                    helper.assertValueEqual(CatchUp.workTicks(23000, 25000, 500, 9000), 500L, "Über Mitternacht");
                    helper.assertValueEqual(CatchUp.workTicks(12000, 24000, 500, 9000), 0L, "Nachts");
                    clearTowns(server);
                    leave(helper, owner);
                }))
                .thenSucceed();
    }

    /**
     * Ein Schritt einer Testfolge, der entfällt, wenn ein früherer gescheitert ist. {@code thenExecute} macht nach einem Fehler einfach mit
     * dem nächsten Schritt weiter, und dessen Fehler überschreibt den ersten – im Protokoll stünde dann eine Folge statt der Ursache.
     */
    static Runnable unlessFailed(boolean[] failed, Runnable step) {
        return () -> {
            if (failed[0]) {
                return;
            }
            failed[0] = true; // bleibt so, wenn der Schritt scheitert
            step.run();
            failed[0] = false;
        };
    }

    static int sum(int[] values) {
        int n = 0;
        for (int v : values) {
            n += v;
        }
        return n;
    }

    /** Wie viele Gegenstände in der Truhe einer Werkstatt liegen. */
    static int chestItems(ServerLevel level, Town.Building building) {
        BlockPos chest = building.plan().chest();
        int n = 0;
        if (chest != null && level.getBlockEntity(building.world(chest)) instanceof net.minecraft.world.Container c) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                n += c.getItem(i).getCount();
            }
        }
        return n;
    }

    /**
     * Seit 1.0 Beta 15 (beim Testen gewünscht: „bei Versionswechseln soll so etwas nicht passieren“): Speichern und Laden mitten
     * in der Arbeit, wie beim Verlassen und Wiederbetreten der Welt. Zuerst mit Siedlungsdaten, wie eine ältere Version sie
     * geschrieben hat (ohne die neuen Angaben), dann noch einmal wie gewohnt. Danach arbeiten alle weiter, während der Herr
     * zusieht: der Bauer erntet ohne zu trampeln, der Baumeister baut mit dem weiter, was er bei sich trug, nichts geht
     * verloren – und weil das Spiel nur kurz aus war, wird auch nichts nachgeholt (kein Sprung im Bau).
     */
    private static void townReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        clearArea(helper);
        helper.setTime(1000);
        ServerPlayer owner = player(helper, new BlockPos(20, 1, 22));
        Town first = found(helper, owner, CENTER);
        Coins.give(owner, 3000);
        BlockPos fieldOrigin = originFor(helper, BuildingType.FIELD, 11, 11);
        TownManager.buildInstantly(level, first, BuildingType.FIELD, fieldOrigin, Rotation.NONE);
        Blueprint fieldPlan = BuildingType.FIELD.blueprint();
        for (Blueprint.Entry e : fieldPlan.blocks()) {
            if (e.state().getBlock() instanceof net.minecraft.world.level.block.CropBlock crop) {
                level.setBlock(Blueprint.world(fieldOrigin, Rotation.NONE, e.pos()), crop.getStateForAge(crop.getMaxAge()), Block.UPDATE_ALL);
            }
        }
        BoundingBox fieldBox = fieldPlan.worldBounds(fieldOrigin, Rotation.NONE).inflatedBy(1);
        int farmland = countFarmland(level, fieldBox);
        BlockPos houseOrigin = originFor(helper, BuildingType.HOUSE, 35, 33);
        helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.HOUSE, houseOrigin, Rotation.NONE), TownManager.PlaceResult.PLACED,
                "Baustelle");
        TownStorage.supply(level, helper.absolutePos(CENTER.offset(3, 0, 0)), BuildingType.HOUSE.costs());
        helper.assertValueEqual(TownManager.hire(owner, first, Profession.FARMER), TownManager.HireResult.HIRED, "Bauer");
        helper.assertValueEqual(TownManager.hire(owner, first, Profession.BUILDER), TownManager.HireResult.HIRED, "Baumeister");
        int total = first.projects().getFirst().steps().size();
        Town[] town = {first};
        // Fortschritt jetzt / beim Laden, Stillstand jetzt / längster seit dem Laden
        int[] progress = {0, 0};
        int[] stall = {0, 0};
        int[] harvested = {0};
        int runs = CatchUp.runs();
        helper.onEachTick(() -> {
            int now = town[0].projects().isEmpty() ? total : town[0].projects().getFirst().progress;
            if (now > progress[0] || now >= total) {
                stall[0] = 0;
            } else {
                stall[1] = Math.max(stall[1], ++stall[0]);
            }
            progress[0] = now;
        });
        Runnable check = () -> {
            int now = harvested(level, fieldPlan, fieldOrigin);
            KingdomsAtWar.LOGGER.info("[Test] Nach dem Laden: Baumeister {} → {} von {} Schritten (längster Stillstand {} Ticks), geerntet {} → {}, "
                    + "Ackerboden {} → {}", progress[1], progress[0], total, stall[1], harvested[0], now, farmland, countFarmland(level, fieldBox));
            helper.assertTrue(progress[0] >= Math.min(total, progress[1] + 40),
                    "Der Baumeister baut nach dem Laden kaum weiter: " + progress[1] + " → " + progress[0] + " von " + total);
            helper.assertTrue(stall[1] < 700, "Der Baumeister stockte nach dem Laden " + stall[1] + " Ticks lang");
            helper.assertTrue(now >= harvested[0] + 6 || now >= 60, "Der Bauer erntet nach dem Laden kaum: " + harvested[0] + " → " + now);
            helper.assertValueEqual(countFarmland(level, fieldBox), farmland, "Ackerboden zertrampelt");
        };
        Runnable mark = () -> {
            progress[1] = progress[0];
            stall[0] = 0;
            stall[1] = 0;
            harvested[0] = harvested(level, fieldPlan, fieldOrigin);
        };
        helper.startSequence()
                .thenIdle(300)
                // 1. Speichern und Laden mit Daten einer älteren Version
                .thenExecute(() -> {
                    mark.run();
                    town[0] = reload(helper, town[0], true);
                    helper.assertValueEqual(town[0].lastActive(), 0L, "Ältere Daten: unbekannt, wann die Siedlung lief");
                })
                .thenIdle(900)
                .thenExecute(() -> {
                    check.run();
                    helper.assertTrue(town[0].lastActive() > 0, "Nach dem Laden merkt sich die Siedlung nicht, wann sie lief");
                    // 2. noch einmal, wie gewohnt (mit der Uhrzeit): das Spiel war nur kurz aus – nichts nachholen
                    mark.run();
                    town[0] = reload(helper, town[0], false);
                    helper.assertTrue(town[0].lastActive() > 0, "Die Uhrzeit wurde nicht gespeichert");
                })
                .thenIdle(900)
                .thenExecute(() -> {
                    check.run();
                    helper.assertValueEqual(CatchUp.runs(), runs, "Nachgeholt, obwohl das Spiel nur kurz aus war");
                    clearTowns(server);
                    leave(helper, owner);
                })
                .thenSucceed();
    }

    /** Wie viele Pflanzen des Feldes nicht (mehr) reif sind – also geerntet wurden. */
    private static int harvested(ServerLevel level, Blueprint fieldPlan, BlockPos fieldOrigin) {
        int n = 0;
        for (Blueprint.Entry e : fieldPlan.blocks()) {
            BlockState state = level.getBlockState(Blueprint.world(fieldOrigin, Rotation.NONE, e.pos()));
            if (e.state().getBlock() instanceof net.minecraft.world.level.block.CropBlock crop && state.getBlock() == crop && !crop.isMaxAge(state)) {
                n++;
            }
        }
        return n;
    }

    /**
     * Speichert die Siedlungen und Bürger und lädt sie neu – wie beim Verlassen und Wiederbetreten der Welt (die Bürger werden
     * mit ihrem Stück Welt entladen). {@code older}: die Siedlungsdaten so, wie eine ältere Version sie geschrieben hat.
     */
    static Town reload(GameTestHelper helper, Town town, boolean older) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        // die Bürger: speichern und entladen
        List<CompoundTag> saved = new java.util.ArrayList<>();
        List<String> before = new java.util.ArrayList<>();
        for (Town.Resident r : town.residents()) {
            CitizenEntity c = citizen(helper, r);
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            c.saveWithoutId(out);
            saved.add(out.buildResult());
            before.add(describe(c));
            c.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
        }
        // die Siedlungen: speichern (ältere Version: ohne die neuen Angaben) und laden
        net.minecraft.nbt.Tag data = Towns.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, Towns.of(server)).getOrThrow();
        if (older) {
            for (net.minecraft.nbt.Tag t : (net.minecraft.nbt.ListTag) data) {
                ((CompoundTag) t).remove("last_active");
                ((CompoundTag) t).remove("life");   // seit 1.0 Beta 17
            }
        }
        Towns loaded = Towns.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, data).getOrThrow();
        server.overworld().setData(ModAttachments.TOWNS, loaded);
        Town again = loaded.byId(town.id());
        helper.assertTrue(again != null && again != town, "Siedlung nach dem Laden fehlt");
        CatchUp.forget(again); // wie nach einem Neustart
        // die Bürger: wieder laden
        for (int i = 0; i < saved.size(); i++) {
            CitizenEntity c = ModEntities.CITIZEN.get().create(level, EntitySpawnReason.LOAD);
            helper.assertTrue(c != null, "Bürger lässt sich nicht erzeugen");
            c.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.get(i)));
            helper.assertTrue(level.addFreshEntity(c), "Bürger lässt sich nicht wieder in die Welt setzen");
            helper.assertValueEqual(describe(c), before.get(i), "Bürger nach dem Laden");
        }
        helper.assertValueEqual(again.residents().size(), town.residents().size(), "Bewohner nach dem Laden");
        helper.assertValueEqual(again.projects().size(), town.projects().size(), "Baustellen nach dem Laden");
        if (!town.projects().isEmpty()) {
            helper.assertValueEqual(again.projects().getFirst().progress, town.projects().getFirst().progress, "Baufortschritt nach dem Laden");
        }
        return again;
    }

    /** Was von einem Bürger erhalten bleiben muss: Beruf, Siedlung, Werkstatt, Bett, mitgetragene Baustoffe und Gegenstände. */
    private static String describe(CitizenEntity c) {
        StringBuilder s = new StringBuilder(c.getUUID() + " " + c.getProfession().id() + " " + c.getTownId() + " " + c.getWork() + " " + c.getBed());
        for (Material m : Material.values()) {
            s.append(' ').append(c.stock(m));
        }
        for (int i = 0; i < c.carried().getContainerSize(); i++) {
            s.append(' ').append(c.carried().getItem(i).getCount());
        }
        return s.toString();
    }

    /** Seit 1.0 Beta 15: Zertrampelten Ackerboden (zu Erde geworden) gräbt der Bauer wieder um und sät neu. */
    private static void townFieldRepair(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        clearArea(helper);
        helper.setTime(1000);
        ServerPlayer owner = player(helper, new BlockPos(20, 1, 22));
        Town town = found(helper, owner, CENTER);
        Coins.give(owner, 3000);
        BlockPos fieldOrigin = originFor(helper, BuildingType.FIELD, 11, 11);
        TownManager.buildInstantly(level, town, BuildingType.FIELD, fieldOrigin, Rotation.NONE);
        List<BlockPos> trampled = new java.util.ArrayList<>();
        int index = 0;
        for (Blueprint.Entry e : BuildingType.FIELD.blueprint().blocks()) {
            if (e.state().getBlock() instanceof net.minecraft.world.level.block.CropBlock && index++ % 11 == 0 && trampled.size() < 5) {
                BlockPos p = Blueprint.world(fieldOrigin, Rotation.NONE, e.pos());
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(p.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
                trampled.add(p);
            }
        }
        helper.assertTrue(trampled.size() >= 3, "Zu wenig Pflanzen auf dem Feld");
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.FARMER), TownManager.HireResult.HIRED, "Bauer");
        helper.startSequence()
                .thenWaitUntil(() -> {
                    for (BlockPos p : trampled) {
                        helper.assertTrue(level.getBlockState(p.below()).is(Blocks.FARMLAND)
                                && level.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.CropBlock,
                                "Noch nicht umgegraben und besät: " + p);
                    }
                })
                .thenExecute(() -> {
                    clearTowns(server);
                    leave(helper, owner);
                })
                .thenSucceed();
    }

    /**
     * Seit 1.0 Beta 13 (beim Testen gemeldet: „die Bewohner machen ihre Jobs nicht mehr“, „Farmer machen ihr Farmland kaputt“,
     * „der Bauarbeiter arbeitet nicht richtig“): ein Vormittag in der Siedlung, während der Herr daneben steht und zusieht (bei
     * Zuschauern springt keiner heimlich ans Ziel – so wie im Spiel). Der Bauer erntet sein reifes Feld, ohne einen Block
     * Ackerboden zu zertrampeln, und der Baumeister kommt mit seinem Haus stetig voran.
     */
    private static void townWorkday(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        clearArea(helper);
        helper.setTime(1000);
        ServerPlayer owner = player(helper, new BlockPos(20, 1, 22));
        Town town = found(helper, owner, CENTER);
        Coins.give(owner, 3000);
        // das Feld: alles reif
        BlockPos fieldOrigin = originFor(helper, BuildingType.FIELD, 11, 11);
        TownManager.buildInstantly(level, town, BuildingType.FIELD, fieldOrigin, Rotation.NONE);
        Blueprint fieldPlan = BuildingType.FIELD.blueprint();
        int crops = 0;
        for (Blueprint.Entry e : fieldPlan.blocks()) {
            if (e.state().getBlock() instanceof net.minecraft.world.level.block.CropBlock crop) {
                level.setBlock(Blueprint.world(fieldOrigin, Rotation.NONE, e.pos()), crop.getStateForAge(crop.getMaxAge()), Block.UPDATE_ALL);
                crops++;
            }
        }
        BoundingBox fieldBox = fieldPlan.worldBounds(fieldOrigin, Rotation.NONE).inflatedBy(1);
        int farmland = countFarmland(level, fieldBox);
        int ripe = crops;
        helper.assertTrue(ripe > 6 && farmland > 6, "Feld ohne Pflanzen oder Ackerboden: " + ripe + " / " + farmland);
        // die Baustelle: ein Wohnhaus, alle Baustoffe im Lager
        helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.HOUSE, originFor(helper, BuildingType.HOUSE, 35, 33), Rotation.NONE),
                TownManager.PlaceResult.PLACED, "Baustelle");
        TownStorage.supply(level, helper.absolutePos(CENTER.offset(3, 0, 0)), BuildingType.HOUSE.costs());
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.FARMER), TownManager.HireResult.HIRED, "Bauer");
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.BUILDER), TownManager.HireResult.HIRED, "Baumeister");
        Town.Project project = town.projects().getFirst();
        int total = project.steps().size();
        int[] stalled = {0};
        int[] last = {0};
        int[] longest = {0};
        helper.onEachTick(() -> {
            if (town.projects().isEmpty()) {
                return;
            }
            int progress = town.projects().getFirst().progress;
            if (progress > last[0]) {
                last[0] = progress;
                stalled[0] = 0;
            } else if (++stalled[0] > longest[0]) {
                longest[0] = stalled[0];
            }
        });
        helper.runAfterDelay(2400, () -> {
            int harvested = 0;
            for (Blueprint.Entry e : fieldPlan.blocks()) {
                BlockState state = level.getBlockState(Blueprint.world(fieldOrigin, Rotation.NONE, e.pos()));
                if (e.state().getBlock() instanceof net.minecraft.world.level.block.CropBlock crop && state.getBlock() == crop
                        && !crop.isMaxAge(state)) {
                    harvested++;
                }
            }
            int nowFarmland = countFarmland(level, fieldBox);
            boolean done = town.projects().isEmpty();
            KingdomsAtWar.LOGGER.info("[Test] Arbeitstag: {} von {} Pflanzen geerntet, Ackerboden {} → {}, Haus {} ({} von {} Schritten), "
                    + "längster Stillstand {} Ticks", harvested, ripe, farmland, nowFarmland, done ? "fertig" : "im Bau", last[0], total, longest[0]);
            helper.assertValueEqual(nowFarmland, farmland, "Ackerboden zertrampelt");
            helper.assertTrue(harvested >= Math.min(8, ripe), "Der Bauer erntet kaum: " + harvested + " von " + ripe);
            helper.assertTrue(done || last[0] >= total / 3, "Der Baumeister kommt kaum voran: " + last[0] + " von " + total + " Schritten");
            helper.assertTrue(done || longest[0] < 900, "Der Baumeister stockte " + longest[0] + " Ticks lang");
            clearTowns(server);
            leave(helper, owner);
            helper.succeed();
        });
    }

    private static int countFarmland(ServerLevel level, BoundingBox box) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY() - 2, box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockState(p).is(Blocks.FARMLAND)) {
                n++;
            }
        }
        return n;
    }

    /**
     * Seit 1.0 Beta 13 (beim Testen gemeldet: „in den eigenen Siedlungen haben die Bewohner keine Tagesabläufe“): Der Tag eines
     * Holzfällers wie in den Dörfern – am Nachmittag nach der Arbeit steht er am Banner bei den anderen, gegen Abend geht er heim
     * an sein Bett (und legt sich noch nicht hin), ab halb sieben schläft er.
     */
    private static void townRoutine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        clearArea(helper);
        helper.setTime(1000);
        ServerPlayer owner = player(helper, new BlockPos(40, 1, 40));
        Town town = found(helper, owner, CENTER);
        Coins.give(owner, 500);
        TownManager.buildInstantly(level, town, BuildingType.LUMBER_HUT, originFor(helper, BuildingType.LUMBER_HUT, 24, 10), Rotation.NONE);
        TownManager.buildInstantly(level, town, BuildingType.HOUSE, originFor(helper, BuildingType.HOUSE, 24, 38), Rotation.NONE);
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.LUMBERJACK), TownManager.HireResult.HIRED, "Holzfäller anheuern");
        CitizenEntity lumberjack = citizen(helper, town.residents().getFirst());
        helper.assertTrue(lumberjack.getBed() != null, "Der Holzfäller hat kein Bett");
        Vec3 banner = Vec3.atBottomCenterOf(town.banner());
        Vec3 bed = Vec3.atBottomCenterOf(lumberjack.getBed());
        helper.startSequence()
                // am Nachmittag: Feierabend, Treffen am Banner
                .thenExecute(() -> helper.setTime((int) CitizenEntity.WORK_UNTIL + 200))
                .thenWaitUntil(() -> helper.assertTrue(lumberjack.position().distanceTo(banner) < 8.5,
                        "Nach der Arbeit nicht am Banner: " + Math.round(lumberjack.position().distanceTo(banner)) + " Blöcke weg"))
                // gegen Abend: heim ans Bett, aber noch wach
                .thenExecute(() -> helper.setTime((int) CitizenEntity.HOME_FROM + 50))
                .thenWaitUntil(() -> helper.assertTrue(lumberjack.position().distanceTo(bed) < 3.0,
                        "Abends nicht daheim: " + Math.round(lumberjack.position().distanceTo(bed)) + " Blöcke vom Bett"))
                .thenExecute(() -> helper.assertFalse(lumberjack.isSleeping(), "Schläft schon vor halb sieben"))
                // ab halb sieben: schlafen
                .thenExecute(() -> helper.setTime((int) CitizenEntity.SLEEP_FROM + 50))
                .thenWaitUntil(() -> helper.assertTrue(lumberjack.isSleeping(), "Schläft nachts nicht"))
                .thenExecute(() -> {
                    KingdomsAtWar.LOGGER.info("[Test] Tagesablauf: Arbeit, Banner, daheim, Bett nach {} Ticks", helper.getTick());
                    helper.setTime(1000);
                    clearTowns(server);
                    leave(helper, owner);
                })
                .thenSucceed();
    }

    /** Ein Bürger oder Dorfbewohner ohne eigenen Willen (nur das Öffnen der Zauntore bleibt), auf einem Platz der Testfläche. */
    private static <T extends net.minecraft.world.entity.PathfinderMob> T walker(GameTestHelper helper, net.minecraft.world.entity.EntityType<T> type,
            BlockPos relative) {
        T mob = type.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(relative));
        mob.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        helper.getLevel().addFreshEntity(mob);
        mob.goalSelector.removeAllGoals(goal -> !(goal instanceof io.github.sirschrolli.kingdomsatwar.entity.FenceGates.OpenGoal));
        mob.targetSelector.removeAllGoals(goal -> true);
        return mob;
    }

    /**
     * Seit 1.0 Beta 13 (beim Testen gemeldet: „Dorfbewohner können keine Zauntore öffnen“): Ein Bürger und ein Dorfbewohner
     * stehen je in einem Pferch aus Zaun mit geschlossenem Tor und wollen zu einer Stelle draußen. Beide öffnen das Tor, gehen
     * hindurch und schließen es hinter sich wieder.
     */
    private static void townFenceGate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearTowns(level.getServer());
        clearArea(helper);
        int g = ground(helper);
        List<net.minecraft.world.entity.PathfinderMob> walkers = new java.util.ArrayList<>();
        List<BlockPos> gates = new java.util.ArrayList<>();
        List<Vec3> targets = new java.util.ArrayList<>();
        for (int k = 0; k < 2; k++) {
            int x0 = 8 + k * 20;
            int z0 = 8;
            List<BlockPos> ring = new java.util.ArrayList<>();
            for (int dx = 0; dx <= 4; dx++) {
                for (int dz = 0; dz <= 4; dz++) {
                    if (dx == 0 || dx == 4 || dz == 0 || dz == 4) {
                        ring.add(helper.absolutePos(new BlockPos(x0 + dx, g, z0 + dz)));
                    }
                }
            }
            BlockPos gate = helper.absolutePos(new BlockPos(x0 + 2, g, z0 + 4));
            for (BlockPos p : ring) {
                level.setBlock(p, p.equals(gate) ? Blocks.OAK_FENCE_GATE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.FenceGateBlock.FACING, Direction.SOUTH) : Blocks.OAK_FENCE.defaultBlockState(),
                        Block.UPDATE_ALL);
            }
            // die Zaunpfosten verbinden (sonst passt man zwischen ihnen hindurch)
            for (BlockPos p : ring) {
                level.setBlock(p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), Block.UPDATE_ALL);
            }
            gates.add(gate);
            targets.add(helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(x0 + 2, g, z0 + 10))));
            if (k == 0) {
                walkers.add(walker(helper, ModEntities.CITIZEN.get(), new BlockPos(x0 + 2, g, z0 + 2)));
            } else {
                walkers.add(walker(helper, ModEntities.VILLAGER.get(), new BlockPos(x0 + 2, g, z0 + 2)));
            }
        }
        boolean[] opened = {false, false};
        helper.onEachTick(() -> {
            for (int k = 0; k < 2; k++) {
                net.minecraft.world.entity.PathfinderMob w = walkers.get(k);
                Vec3 t = targets.get(k);
                if (level.getBlockState(gates.get(k)).getValue(net.minecraft.world.level.block.FenceGateBlock.OPEN)) {
                    opened[k] = true;
                }
                if (w.position().distanceToSqr(t) > 1.0 && (w.getNavigation().isDone() || helper.getTick() % 40 == 0)) {
                    w.getNavigation().moveTo(t.x, t.y, t.z, 0.8);
                }
            }
        });
        helper.succeedWhen(() -> {
            for (int k = 0; k < 2; k++) {
                String who = k == 0 ? "Bürger" : "Dorfbewohner";
                net.minecraft.world.entity.PathfinderMob w = walkers.get(k);
                helper.assertTrue(w.position().distanceToSqr(targets.get(k)) <= 1.5 * 1.5, who + " noch nicht draußen: bei "
                        + helper.relativePos(w.blockPosition()));
                helper.assertTrue(opened[k], who + ": das Tor war nie offen");
                helper.assertTrue(!level.getBlockState(gates.get(k)).getValue(net.minecraft.world.level.block.FenceGateBlock.OPEN),
                        who + ": das Tor steht noch offen");
            }
            KingdomsAtWar.LOGGER.info("[Test] Bürger und Dorfbewohner durch das Zauntor nach {} Ticks", helper.getTick());
            walkers.forEach(net.minecraft.world.entity.Entity::discard);
        });
    }

    /**
     * Seit 1.0 Beta 13 (beim Testen gemeldet: „Bewohner bleiben an Kanten hängen“): Ein Bürger will zu einer Stelle, kommt aber
     * nicht vom Fleck (hier: er kann nicht laufen). Er hilft sich selbst – springt, sucht neu, tritt einen Block weiter und kommt
     * schließlich ans Ende seines Wegs (es sieht ja niemand zu).
     */
    private static void townUnstuck(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearTowns(level.getServer());
        clearArea(helper);
        int g = ground(helper);
        CitizenEntity citizen = walker(helper, ModEntities.CITIZEN.get(), new BlockPos(8, g, 24));
        citizen.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Vec3 target = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(30, g, 24)));
        double startX = citizen.getX();
        boolean[] stepped = {false};
        helper.onEachTick(() -> {
            if (citizen.position().distanceToSqr(target) > 1.0 && citizen.getNavigation().isDone()) {
                citizen.getNavigation().moveTo(target.x, target.y, target.z, 1.0);
            }
            // vor dem Sprung ans Ende: ein Tritt von einem Block (er selbst läuft ja nicht)
            if (citizen.getX() > startX + 0.9 && citizen.getX() < startX + 3.5) {
                stepped[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(citizen.position().distanceToSqr(target) <= 1.5 * 1.5, "hängt noch fest: bei "
                    + helper.relativePos(citizen.blockPosition()));
            helper.assertTrue(stepped[0], "ist nie einen Block weitergetreten");
            KingdomsAtWar.LOGGER.info("[Test] Festgehangen und angekommen nach {} Ticks", helper.getTick());
            citizen.discard();
        });
    }

    /**
     * Seit 1.0 Beta 13: Um Mitternacht liegt jeder im Bett – auch wer keinen Weg hinfindet. Ein Bürger und ein Dorfbewohner, deren
     * Betten in einer Kammer ohne Tür stehen, liegen kurz nach Mitternacht darin.
     */
    private static void townBedLate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearTowns(level.getServer());
        clearArea(helper);
        int g = ground(helper);
        BlockPos[] beds = new BlockPos[2];
        for (int k = 0; k < 2; k++) {
            int x0 = 28 + k * 8;
            int z0 = 8;
            // eine geschlossene Kammer aus Stein (innen 3 × 3), darin ein Bett
            for (int dx = 0; dx <= 4; dx++) {
                for (int dz = 0; dz <= 4; dz++) {
                    for (int dy = 0; dy <= 3; dy++) {
                        boolean shell = dx == 0 || dx == 4 || dz == 0 || dz == 4 || dy == 3;
                        level.setBlock(helper.absolutePos(new BlockPos(x0 + dx, g + dy, z0 + dz)),
                                shell ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
            BlockPos head = helper.absolutePos(new BlockPos(x0 + 2, g, z0 + 1));
            BlockPos foot = head.south();
            BlockState bed = Blocks.BED.red().defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.NORTH);
            level.setBlock(foot, bed.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT),
                    Block.UPDATE_ALL);
            level.setBlock(head, bed.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD),
                    Block.UPDATE_ALL);
            beds[k] = head;
        }
        helper.setTime(18100);
        CitizenEntity citizen = ModEntities.CITIZEN.get().create(level, EntitySpawnReason.COMMAND);
        Vec3 a = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(6, g, 30)));
        citizen.snapTo(a.x, a.y, a.z, 0.0f, 0.0f);
        citizen.assign(java.util.UUID.randomUUID(), beds[0], null);
        level.addFreshEntity(citizen);
        io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity villager = ModEntities.VILLAGER.get().create(level, EntitySpawnReason.COMMAND);
        Vec3 b = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(10, g, 30)));
        villager.snapTo(b.x, b.y, b.z, 0.0f, 0.0f);
        villager.setup(io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession.BAKER, 0, "Agnes", null, "Testdorf", beds[1], null, 1L);
        villager.setTimeOverride(18100);
        level.addFreshEntity(villager);
        helper.succeedWhen(() -> {
            helper.assertTrue(citizen.isSleeping() && beds[0].equals(citizen.getSleepingPos().orElse(null)),
                    "Bürger nicht im Bett: bei " + helper.relativePos(citizen.blockPosition()));
            helper.assertTrue(villager.isSleeping() && beds[1].equals(villager.getSleepingPos().orElse(null)),
                    "Dorfbewohner nicht im Bett: bei " + helper.relativePos(villager.blockPosition()));
            KingdomsAtWar.LOGGER.info("[Test] Um Mitternacht im Bett nach {} Ticks", helper.getTick());
            // wieder Tag: die Tests danach rechnen nicht mit der Nacht
            helper.setTime(1000);
            citizen.discard();
            villager.discard();
        });
    }

    /**
     * Seit 1.0 Beta 13 (beim Testen gemeldet: „man steht im Rahmen“): Der Rahmen eines Bauplans steht vor dem Spieler, nicht um
     * die Stelle herum, auf die er zeigt – für jedes Gebäude und jeden Entwurf, jede Blickrichtung, jede Drehung und jeden
     * Abstand. Der Spieler steht nie darin, die nahe Seite liegt an der Stelle, auf die er zeigt (wenn sie vor ihm liegt), und
     * quer dazu steht der Bau mittig vor dem Blick.
     */
    private static void townPlanInFront(GameTestHelper helper) {
        List<String> problems = new java.util.ArrayList<>();
        BlockPos feet = new BlockPos(1000, 64, 1000);
        int checked = 0;
        for (BuildingType type : BuildingType.standard()) {
            if (type.castle()) {
                continue;
            }
            for (int design = 0; design < type.designs(); design++) {
                ItemStack stack = io.github.sirschrolli.kingdomsatwar.item.BlueprintItem.of(type, design);
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    for (int turn = 0; turn < 4; turn++) {
                        Rotation rotation = io.github.sirschrolli.kingdomsatwar.item.BlueprintItem.rotation(facing, turn);
                        for (int dist = 0; dist <= 6; dist += 2) {
                            for (double off : new double[] {0.05, 0.5, 0.95}) {
                                double px = feet.getX() + off;
                                double pz = feet.getZ() + 1.0 - off;
                                BlockPos at = feet.relative(facing, dist);
                                BlockPos origin = io.github.sirschrolli.kingdomsatwar.item.BlueprintItem.inFront(stack, type, at, rotation, facing, px, pz);
                                BoundingBox box = io.github.sirschrolli.kingdomsatwar.item.BlueprintItem.outline(stack, type, origin, rotation);
                                String what = type.id() + " (Entwurf " + design + ") Blick " + facing + ", Drehung " + turn + ", Abstand " + dist
                                        + ", im Block bei " + off;
                                checked++;
                                if (px + 0.3 > box.minX() && px - 0.3 < box.maxX() + 1 && pz + 0.3 > box.minZ() && pz - 0.3 < box.maxZ() + 1) {
                                    problems.add(what + ": der Spieler steht im Rahmen " + box);
                                }
                                if (origin.getY() != at.getY()) {
                                    problems.add(what + ": Höhe verändert");
                                }
                                boolean alongZ = facing.getAxis() == Direction.Axis.Z;
                                int near = switch (facing) {
                                    case NORTH -> box.maxZ();
                                    case SOUTH -> box.minZ();
                                    case WEST -> box.maxX();
                                    default -> box.minX();
                                };
                                int pointed = alongZ ? at.getZ() : at.getX();
                                if (dist >= 2 && near != pointed) {
                                    problems.add(what + ": die nahe Seite liegt bei " + near + " statt bei " + pointed);
                                }
                                int lo = alongZ ? box.minX() : box.minZ();
                                int hi = alongZ ? box.maxX() : box.maxZ();
                                int across = alongZ ? at.getX() : at.getZ();
                                if (Math.abs(lo + hi - 2 * across) > 1) {
                                    problems.add(what + ": nicht mittig (" + lo + " bis " + hi + " um " + across + ")");
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!problems.isEmpty()) {
            problems.forEach(p -> KingdomsAtWar.LOGGER.error("[Bauplan vor dem Spieler] {}", p));
        }
        helper.assertTrue(problems.isEmpty(), problems.size() + " Fehler, z. B. " + (problems.isEmpty() ? "" : problems.getFirst()));
        KingdomsAtWar.LOGGER.info("[Test] Bauplan vor dem Spieler: {} Stellungen geprüft", checked);
        helper.succeed();
    }

    /**
     * Mehrspieler: Der Herr ernennt einen Freund, der bei ihm am Banner steht, zum Mitregenten. Der verwaltet mit (darf
     * anheuern), darf aber weder umbenennen noch selbst ernennen; ihre Soldaten sind Verbündete (auch wenn PvP an ist), ein
     * Gast nicht; das Stadtfenster zeigt dem Herrn, wen er ernennen kann, und dem Mitregenten sein Amt; der Rat übersteht
     * das Speichern; abgesetzt oder zurückgetreten verwaltet niemand mehr mit.
     */
    private static void townCouncil(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        io.netty.channel.embedded.EmbeddedChannel[] channels = new io.netty.channel.embedded.EmbeddedChannel[4];
        ServerPlayer lord = MageGameTests.survivalPlayer(helper, "council-lord", channels, 0);
        ServerPlayer friend = MageGameTests.survivalPlayer(helper, "council-friend", channels, 1);
        ServerPlayer guest = MageGameTests.survivalPlayer(helper, "council-guest", channels, 2);
        ServerPlayer far = MageGameTests.survivalPlayer(helper, "council-far", channels, 3);
        try {
            for (ServerPlayer p : List.of(lord, friend, guest, far)) {
                Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(p == lord ? 4 : p == friend ? 6 : 8, 1, 4)));
                p.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), 0.0f, 0.0f, true);
            }
            Vec3 away = helper.absoluteVec(new Vec3(4.5, 1.0, 4.5)).add(200.0, 0.0, 0.0);
            far.teleportTo(level, away.x, away.y, away.z, java.util.Set.of(), 0.0f, 0.0f, true);
            Town town = found(helper, lord, new BlockPos(5, 1, 7));
            // der Herr sieht, wen er ernennen kann: wer bei ihm am Banner steht
            TownView view = TownView.of(lord, town);
            helper.assertTrue(view.lord() && view.isOwner() && view.council().isEmpty(), "Fenster des Herrn");
            helper.assertTrue(view.candidates().containsAll(List.of("council-friend", "council-guest")) && !view.candidates().contains("council-far"),
                    "Wer ernannt werden kann: " + view.candidates());
            helper.assertValueEqual(TownManager.appoint(friend, town, guest), TownManager.CouncilResult.NOT_LORD, "Ein Fremder ernennt");
            helper.assertValueEqual(TownManager.appoint(lord, town, far), TownManager.CouncilResult.NOT_NEAR, "Ernennen aus der Ferne");
            helper.assertValueEqual(TownManager.appoint(lord, town, friend), TownManager.CouncilResult.APPOINTED, "Ernennen");
            helper.assertValueEqual(TownManager.appoint(lord, town, friend), TownManager.CouncilResult.ALREADY, "Zweimal ernennen");
            helper.assertTrue(town.mayManage(friend.getUUID()) && !town.mayManage(guest.getUUID()), "Wer verwalten darf");
            // das Fenster des Mitregenten
            TownView mine = TownView.of(friend, town);
            helper.assertTrue(mine.isOwner() && !mine.lord() && mine.council().equals(List.of("council-friend")) && mine.candidates().isEmpty(),
                    "Fenster des Mitregenten");
            helper.assertTrue(!TownView.of(guest, town).isOwner(), "Ein Gast verwaltet mit");
            // er verwaltet mit – umbenennen und ernennen darf er nicht
            helper.assertTrue(TownManager.hire(friend, town, Profession.BUILDER) != TownManager.HireResult.NOT_OWNER, "Der Mitregent darf nicht anheuern");
            helper.assertValueEqual(TownManager.hire(guest, town, Profession.BUILDER), TownManager.HireResult.NOT_OWNER, "Ein Gast heuert an");
            String name = town.name();
            TownManager.rename(friend, town, "Freistadt");
            helper.assertValueEqual(town.name(), name, "Der Mitregent benennt um");
            helper.assertValueEqual(TownManager.appoint(friend, town, guest), TownManager.CouncilResult.NOT_LORD, "Der Mitregent ernennt");
            // Siedlung und Bündnis
            Towns towns = Towns.of(server);
            helper.assertTrue(towns.ruledBy(friend.getUUID()) == town && towns.ruledBy(guest.getUUID()) == null, "Wer die Siedlung regiert");
            helper.assertTrue(towns.allied(lord.getUUID(), friend.getUUID()) && !towns.allied(lord.getUUID(), guest.getUUID()), "Verbündete");
            SoldierEntity lordSoldier = helper.spawn(ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get(), new BlockPos(3, 1, 2));
            lordSoldier.setOwner(lord);
            SoldierEntity friendSoldier = helper.spawn(ModEntities.SOLDIERS.get(SoldierType.ARCHER).get(), new BlockPos(7, 1, 2));
            friendSoldier.setOwner(friend);
            helper.assertTrue(lordSoldier.isAlliedTo(friend) && lordSoldier.isAlliedTo(friendSoldier) && friendSoldier.isAlliedTo(lord),
                    "Die Heere von Herr und Mitregent sind keine Verbündeten");
            helper.assertTrue(!lordSoldier.canAttack(friend) && !lordSoldier.canAttack(friendSoldier), "Ein Soldat greift Verbündete an");
            helper.assertTrue(!lordSoldier.isAlliedTo(guest), "Ein Gast gilt als Verbündeter");
            // der Rat übersteht das Speichern
            Town copy = Town.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, Town.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, town)
                    .getOrThrow()).getOrThrow();
            helper.assertTrue(copy.isCoRuler(friend.getUUID()) && copy.coRulers().getFirst().name().equals("council-friend"),
                    "Der Rat geht beim Speichern verloren");
            // absetzen darf nur der Herr – zurücktreten jeder selbst
            helper.assertValueEqual(TownManager.depose(guest, town, friend.getUUID()), TownManager.CouncilResult.NOT_LORD, "Ein Gast setzt ab");
            helper.assertValueEqual(TownManager.depose(lord, town, friend.getUUID()), TownManager.CouncilResult.DEPOSED, "Absetzen");
            helper.assertTrue(!town.mayManage(friend.getUUID()) && !lordSoldier.isAlliedTo(friend), "Abgesetzt verwaltet er weiter");
            helper.assertValueEqual(TownManager.appoint(lord, town, guest), TownManager.CouncilResult.APPOINTED, "Den Gast ernennen");
            helper.assertValueEqual(TownManager.depose(guest, town, guest.getUUID()), TownManager.CouncilResult.DEPOSED, "Zurücktreten");
            helper.assertTrue(town.coRulers().isEmpty(), "Nach dem Rücktritt sitzt noch jemand im Rat");
            lordSoldier.discard();
            friendSoldier.discard();
            helper.succeed();
        } finally {
            clearTowns(server);
            leave(helper, lord, friend, guest, far);
        }
    }

    static void own(RegisterGameTestsEvent event, DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test,
            String name, int maxTicks) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(KingdomsAtWar.id(name));
        event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                new TestData<>(env, Level.OVERWORLD, TOWN, maxTicks, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Spieler im Überlebensmodus (bezahlt also mit Münzen), an einer Stelle der Testfläche. */
    @SuppressWarnings("removal")
    static ServerPlayer player(GameTestHelper helper, BlockPos relative) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(relative));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        return player;
    }

    static void leave(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer p : players) {
            helper.getLevel().getServer().getPlayerList().remove(p);
        }
    }

    static void clearTowns(MinecraftServer server) {
        for (Town town : Towns.of(server).all()) {
            TownManager.disband(server, town);
        }
    }

    /** Setzt das Banner (beide Hälften) als Block. */
    private static void bannerBlocks(ServerLevel level, BlockPos pos) {
        BlockState lower = ModBlocks.TOWN_BANNER.get().defaultBlockState();
        level.setBlock(pos, lower, Block.UPDATE_ALL);
        level.setBlock(pos.above(), lower.setValue(TownBannerBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    static Town found(GameTestHelper helper, ServerPlayer owner, BlockPos relative) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(relative);
        bannerBlocks(level, pos);
        TownManager.FoundResult result = TownManager.placeBanner(owner, level, pos);
        helper.assertValueEqual(result, TownManager.FoundResult.FOUNDED, "Banner setzen");
        Town town = Towns.of(level.getServer()).byOwner(owner.getUUID());
        helper.assertTrue(town != null, "Siedlung nicht angelegt");
        return town;
    }

    /** Ursprung eines Plans, sodass sein Grundriss mit der Mitte bei (x, z) liegt. */
    static BlockPos originFor(GameTestHelper helper, BuildingType type, int x, int z) {
        return originFor(helper, type.blueprint(), x, z);
    }

    static BlockPos originFor(GameTestHelper helper, Blueprint plan, int x, int z) {
        BoundingBox b = plan.bounds();
        return helper.absolutePos(new BlockPos(x - (b.minX() + b.maxX()) / 2, ground(helper), z - (b.minZ() + b.maxZ()) / 2));
    }

    /**
     * Räumt die Testfläche: über dem Boden alles weg, darunter (Fundamente, Schächte, Brunnen) wieder der Boden aus der
     * Testfläche – damit jeder Entwurf auf frischem Boden steht.
     */
    static void clearArea(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int ground = ground(helper);
        BlockState floor = helper.getBlockState(new BlockPos(1, ground - 1, 1));
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 48; x++) {
            for (int z = 0; z < 48; z++) {
                for (int y = ground - 14; y <= ground + 30; y++) {
                    BlockPos abs = helper.absolutePos(new BlockPos(x, y, z));
                    pos.set(abs);
                    BlockState want = y < ground ? floor : air;
                    if (!level.getBlockState(pos).equals(want)) {
                        level.setBlock(pos, want, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                    }
                }
            }
        }
    }

    /**
     * Die erste Lage über dem Boden der Testfläche – dorthin setzt auch der Bauplan im Spiel den Ursprung (Rechtsklick auf
     * den Boden). Gemessen in einer Ecke, wo nie gebaut wird.
     */
    static int ground(GameTestHelper helper) {
        int y = 2;
        while (y > -4 && helper.getBlockState(new BlockPos(1, y - 1, 1)).isAir()) {
            y--;
        }
        return y;
    }

    static CitizenEntity citizen(GameTestHelper helper, Town.Resident r) {
        CitizenEntity c = TownManager.citizen(helper.getLevel(), r.entity());
        helper.assertTrue(c != null, "Bürger " + r.name() + " nicht in der Welt");
        return c;
    }

    // =====================================================================================
    // Gründen, Anheuern, Betten und Werkstätten
    // =====================================================================================

    private static void townFound(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        ServerPlayer owner = player(helper, new BlockPos(24, 1, 20));
        ServerPlayer other = player(helper, new BlockPos(30, 1, 20));
        Town town = found(helper, owner, CENTER);
        BlockPos banner = helper.absolutePos(CENTER);
        helper.assertTrue(town.hasBanner() && town.banner().equals(banner), "Banner der Siedlung falsch");
        helper.assertTrue(!town.name().isBlank(), "Siedlung ohne Namen");
        helper.assertValueEqual(town.tier(), TownTier.CAMP, "Stufe am Anfang");
        helper.assertValueEqual(town.capacity(), Town.CAMP_BEDS, "Betten im Lager am Banner");

        // ein zweites Banner geht nicht, eine fremde Siedlung so nah auch nicht
        helper.assertValueEqual(TownManager.placeBanner(owner, level, banner.offset(6, 0, 0)), TownManager.FoundResult.HAS_BANNER,
                "Zweites Banner");
        helper.assertValueEqual(TownManager.placeBanner(other, level, banner.offset(12, 0, 0)), TownManager.FoundResult.TOO_CLOSE,
                "Fremde Siedlung zu nah");
        helper.assertTrue(Towns.of(server).byOwner(other.getUUID()) == null, "Fremde Siedlung trotzdem gegründet");
        // (der Hinweis, dass man dort auch mitregieren kann, nennt diese Siedlung; der eigenen ist man nie zu nah)
        helper.assertTrue(TownManager.tooClose(level, banner.offset(12, 0, 0), null) == town && TownManager.tooClose(level, banner.offset(12, 0, 0), town) == null,
                "Die Siedlung nebenan wird nicht erkannt");

        // Banner abbauen (die obere Hälfte): die untere fällt mit, das Banner fällt als Gegenstand heraus
        level.destroyBlock(banner.above(), true);
        helper.assertTrue(level.getBlockState(banner).isAir(), "Untere Hälfte des Banners steht noch");
        helper.assertTrue(!town.hasBanner(), "Siedlung hat nach dem Abbau noch ein Banner");
        int drops = 0;
        for (var item : helper.getEntities(EntityTypes.ITEM)) {
            if (item.getItem().is(ModBlocks.TOWN_BANNER.get().asItem())) {
                drops += item.getItem().getCount();
                item.discard();
            }
        }
        helper.assertValueEqual(drops, 1, "Abgebautes Banner als Gegenstand");
        // wieder aufstellen: die Siedlung bleibt dieselbe
        bannerBlocks(level, banner);
        helper.assertValueEqual(TownManager.placeBanner(owner, level, banner), TownManager.FoundResult.MOVED, "Banner wieder aufstellen");
        helper.assertTrue(Towns.of(server).byOwner(owner.getUUID()) == town && town.hasBanner(), "Siedlung nach dem Aufstellen");

        // Anheuern: ohne Geld nicht, mit Geld ein Baumeister (Lohn 40 Bronze)
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.BUILDER), TownManager.HireResult.NOT_ENOUGH, "Ohne Geld anheuern");
        Coins.give(owner, 1000);
        helper.assertValueEqual(TownManager.hire(other, town, Profession.BUILDER), TownManager.HireResult.NOT_OWNER, "Fremder heuert an");
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.BUILDER), TownManager.HireResult.HIRED, "Baumeister anheuern");
        helper.assertValueEqual(Coins.total(owner), 1000 - Profession.BUILDER.price(), "Lohn des Baumeisters");
        helper.assertValueEqual(Reputation.points(owner), Reputation.HIRE, "Ansehen fürs Anheuern");
        Town.Resident builder = town.residents().getFirst();
        CitizenEntity builderEntity = citizen(helper, builder);
        helper.assertValueEqual(builderEntity.getProfession(), Profession.BUILDER, "Beruf des Bürgers");
        helper.assertTrue(builderEntity.hasCustomName() && builderEntity.getCustomName().getString().equals(builder.name()), "Name des Bürgers");
        helper.assertTrue(builderEntity.distanceToSqr(Vec3.atCenterOf(banner)) < 6 * 6, "Bürger erscheint nicht am Banner");
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.BUILDER), TownManager.HireResult.NO_WORKPLACE,
                "Im Lager gibt es nur einen Baumeister");
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.FARMER), TownManager.HireResult.NO_WORKPLACE, "Bauer ohne Feld");

        // Feld und Haus: Arbeitsplatz für den Bauern, zwei Betten mehr
        BlockPos field = originFor(helper, BuildingType.FIELD, 10, 10);
        BlockPos house = originFor(helper, BuildingType.HOUSE, 38, 10);
        TownManager.buildInstantly(level, town, BuildingType.FIELD, field, Rotation.NONE);
        TownManager.buildInstantly(level, town, BuildingType.HOUSE, house, Rotation.NONE);
        helper.assertValueEqual(town.capacity(), Town.CAMP_BEDS + 2, "Betten mit Haus");
        helper.assertTrue(town.residents().getFirst().bed().isPresent(), "Baumeister bekommt kein Bett im Haus");
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.FARMER), TownManager.HireResult.HIRED, "Bauer anheuern");
        Town.Resident farmer = town.residents().get(1);
        helper.assertTrue(farmer.work().isPresent() && farmer.work().get().equals(field), "Bauer arbeitet nicht auf dem Feld");
        helper.assertTrue(farmer.bed().isPresent(), "Bauer bekommt kein Bett");
        helper.assertTrue(field.equals(citizen(helper, farmer).getWork()), "Bürger kennt sein Feld nicht");
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.FARMER), TownManager.HireResult.NO_WORKPLACE, "Zweiter Bauer");
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.LUMBERJACK), TownManager.HireResult.NO_WORKPLACE, "Holzfäller ohne Hütte");
        // das Fenster: Abbild der Siedlung übers Netz
        TownView view = TownView.of(owner, town);
        helper.assertValueEqual(view.residents().size(), 2, "Bewohner im Fenster");
        helper.assertTrue(view.isOwner() && view.hires().get(Profession.FARMER.ordinal()).blocked() == 1, "Fenster: Bauer nicht gesperrt");
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
        OpenTownPayload payload = new OpenTownPayload(banner, view, Optional.of(Component.literal("x")), true);
        OpenTownPayload.STREAM_CODEC.encode(buf, payload);
        OpenTownPayload copy = OpenTownPayload.STREAM_CODEC.decode(buf);
        helper.assertTrue(copy.view().equals(view) && copy.banner().equals(banner), "Stadtfenster übers Netz verändert");

        // entlassen: der Bauer geht, sein Bett wird frei
        TownManager.dismiss(owner, town, farmer.entity());
        helper.assertTrue(town.resident(farmer.entity()) == null, "Entlassener Bürger wohnt noch hier");
        helper.assertTrue(TownManager.citizen(level, farmer.entity()) == null, "Entlassener Bürger steht noch da");
        helper.assertValueEqual(town.residents().size(), 1, "Bewohner nach dem Entlassen");
        // stirbt ein Bürger, wird er ausgetragen
        builderEntity.kill(level);
        helper.assertTrue(town.residents().isEmpty(), "Gestorbener Bürger wohnt noch hier");
        clearTowns(server);
        leave(helper, owner, other);
        helper.succeed();
    }

    // =====================================================================================
    // Baupläne
    // =====================================================================================

    /**
     * Jeder Entwurf jedes Gebäudes lässt sich vollständig setzen; Betten, Truhen, Eingang und Bauablauf stimmen, alles ist
     * begehbar und verbunden; Wohn- und Bürgerhäuser auch in allen vier Drehungen.
     */
    private static void townBlueprints(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // alle Entwürfe prüfen und die Fehler sammeln, statt beim ersten aufzuhören
        List<String> problems = new java.util.ArrayList<>();
        for (BuildingType type : BuildingType.standard()) {
          if (type.wonder()) {
            continue;                                                                          // (die Wunder sind größer als dieses Feld; sie haben eigene Prüfungen, siehe GamesGameTests)
          }
          for (int design = 0; design < type.designs(); design++) {
            Blueprint plan = type.blueprint(design);
            String what = type.id() + (type.designs() > 1 ? " (Entwurf " + design + ")" : "");
            BoundingBox b = plan.bounds();
            clearArea(helper);
            try {
            helper.assertTrue(!plan.blocks().isEmpty(), what + ": leerer Bauplan");
            helper.assertTrue(b.getXSpan() <= 46 && b.getZSpan() <= 46 && b.maxY() < 28, what + ": zu groß für die Testfläche " + b);
            // die Herberge (seit 3.2.6) hat vier Gästebetten, aber keine Betten für Bewohner
            helper.assertValueEqual(plan.beds().size(), type == BuildingType.INN ? 4 : type.beds(), what + ": Betten");
            if (type == BuildingType.FIELD || type == BuildingType.LUMBER_HUT || type == BuildingType.MINE || type == BuildingType.STOREHOUSE
                    || type == BuildingType.MARKET || type == BuildingType.SMITHY) {
                helper.assertTrue(plan.chest() != null, what + ": Truhe für die Arbeit fehlt");
            }
            if (type.jobs() > 0) {
                helper.assertTrue(plan.workSpot() != null, what + ": kein Arbeitsplatz");
            }
            helper.assertTrue(b.inflatedBy(1).isInside(plan.entrance()), what + ": Eingang außerhalb");
            BlockPos origin = originFor(helper, plan, 24, 24);
            helper.assertTrue(!plan.steps(origin, Rotation.NONE).isEmpty(), what + ": kein Bauablauf");
            plan.placeAll(level, origin, Rotation.NONE);
            helper.assertTrue(plan.complete(level, origin, Rotation.NONE), what + ": nach dem Bauen unvollständig");
            assertConnected(helper, plan, origin, Rotation.NONE, what);
            assertWalkable(helper, plan, origin, Rotation.NONE, what);
            assertStanding(helper, plan, origin, Rotation.NONE, what);
            for (BlockPos bed : plan.beds()) {
                helper.assertTrue(level.getBlockState(Blueprint.world(origin, Rotation.NONE, bed)).getBlock()
                        instanceof net.minecraft.world.level.block.BedBlock, what + ": Bett fehlt bei " + bed);
            }
            if (plan.chest() != null) {
                helper.assertTrue(level.getBlockEntity(Blueprint.world(origin, Rotation.NONE, plan.chest()))
                        instanceof net.minecraft.world.Container, what + ": Truhe ist kein Behälter");
            }
            } catch (RuntimeException e) {
                problems.add(e.getMessage());
                KingdomsAtWar.LOGGER.error("[Baupläne] {}", e.getMessage());
            }
          }
        }
        // Drehungen: alle Wohn- und Bürgerhäuser in allen vier Richtungen, dazu die Gärten mit Rosenbogen, Statue und Formschnitt
        for (BuildingType type : new BuildingType[] {BuildingType.HOUSE, BuildingType.TOWNHOUSE, BuildingType.ROSE_GARDEN,
                BuildingType.HEDGE_GARDEN}) {
            for (int design = 0; design < type.designs(); design++) {
                Blueprint plan = type.blueprint(design);
                for (Rotation rotation : Rotation.values()) {
                    clearArea(helper);
                    BlockPos origin = originFor(helper, plan, 24, 24);
                    String what = type.id() + " (Entwurf " + design + ") gedreht " + rotation;
                    try {
                        plan.placeAll(level, origin, rotation);
                        helper.assertTrue(plan.complete(level, origin, rotation), what + " unvollständig");
                        assertConnected(helper, plan, origin, rotation, what);
                        assertWalkable(helper, plan, origin, rotation, what);
                    } catch (RuntimeException e) {
                        problems.add(e.getMessage());
                        KingdomsAtWar.LOGGER.error("[Baupläne] {}", e.getMessage());
                    }
                }
            }
        }
        clearArea(helper);
        helper.assertTrue(problems.isEmpty(), problems.size() + " Fehler in den Bauplänen: " + String.join(" ¦ ", problems));
        helper.succeed();
    }

    /**
     * Was im Plan steht, bleibt auch stehen: Pflanzen, Laternen, Leitern, Ketten, Kronleuchter, Banner und Glocken haben
     * nach dem Bauen ihren Halt (sonst wären sie gleich wieder abgefallen).
     */
    static void assertStanding(GameTestHelper helper, Blueprint plan, BlockPos origin, Rotation rotation, String what) {
        ServerLevel level = helper.getLevel();
        for (Blueprint.Entry e : plan.blocks()) {
            BlockPos pos = Blueprint.world(origin, rotation, e.pos());
            BlockState state = level.getBlockState(pos);
            // Feldfrüchte: nur der Ackerboden zählt (ihr Lichtbedarf hängt davon ab, wie weit die Beleuchtung nachgerechnet
            // ist – unter Last hinkt sie im Testserver hinterher)
            boolean standing = state.getBlock() instanceof net.minecraft.world.level.block.CropBlock
                    ? level.getBlockState(pos.below()).getBlock() instanceof net.minecraft.world.level.block.FarmlandBlock
                    : state.canSurvive(level, pos);
            if (!state.isAir() && !standing) {
                helper.fail(what + ": " + state.getBlock().getName().getString() + " bei " + helper.relativePos(pos) + " hat keinen Halt");
            }
        }
    }

    /**
     * Begehbar wie für einen Spieler, der nicht springt: vom Eingang aus erreicht man jeden Raum, jedes Bett, die Truhe und den
     * Arbeitsplatz (Treppen enden auf Höhe des Bodens darüber, mit Kopffreiheit).
     */
    static void assertWalkable(GameTestHelper helper, Blueprint plan, BlockPos origin, Rotation rotation, String what) {
        ServerLevel level = helper.getLevel();
        WalkCheck walk = new WalkCheck(level, plan.worldBounds(origin, rotation));
        BlockPos door = Blueprint.world(origin, rotation, plan.entrance());
        walk.walkFrom(door.getX(), door.getZ(), door.getY());
        if (Boolean.getBoolean("kingdomsatwar.debugWalk")) {
            StringBuilder line = new StringBuilder("[Walk] " + what + " Eingang:");
            for (int d = 0; d <= 6; d++) {
                BlockPos p = door.relative(rotation.rotate(Direction.SOUTH), d);
                line.append(" | ").append(d).append(": ").append(walk.column(p.getX(), p.getZ()));
            }
            KingdomsAtWar.LOGGER.info(line.toString());
        }
        for (BlockPos bed : plan.beds()) {
            // ein Bett erreicht man am Kopf- oder am Fußende
            BlockPos head = Blueprint.world(origin, rotation, bed);
            BlockState state = level.getBlockState(head);
            BlockPos foot = state.getBlock() instanceof net.minecraft.world.level.block.BedBlock
                    ? head.relative(state.getValue(net.minecraft.world.level.block.BedBlock.FACING).getOpposite()) : head;
            if (!(walk.reachesBlock(head) || walk.reachesBlock(foot)) && Boolean.getBoolean("kingdomsatwar.debugWalk")) {
                BoundingBox box = plan.worldBounds(origin, rotation);
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    StringBuilder line = new StringBuilder("[Walk] z=" + (z - origin.getZ()) + ":");
                    for (int x = box.minX(); x <= box.maxX(); x++) {
                        line.append(" | ").append(x - origin.getX()).append(":").append(walk.column(x, z).replaceAll("^[^:]*:", ""));
                    }
                    KingdomsAtWar.LOGGER.info(line.toString());
                }
            }
            helper.assertTrue(walk.reachesBlock(head) || walk.reachesBlock(foot), what + ": Bett bei " + helper.relativePos(head)
                    + " nicht zu Fuß erreichbar (" + walk.explain() + ")");
        }
        if (plan.chest() != null) {
            BlockPos pos = Blueprint.world(origin, rotation, plan.chest());
            helper.assertTrue(walk.reachesBlock(pos), what + ": Truhe bei " + helper.relativePos(pos) + " nicht zu Fuß erreichbar");
        }
        if (plan.workSpot() != null && plan.workSpot().getY() >= 0) {
            BlockPos pos = Blueprint.world(origin, rotation, plan.workSpot());
            helper.assertTrue(walk.reachesSpot(pos) || walk.reachesBlock(pos), what + ": Arbeitsplatz bei " + helper.relativePos(pos)
                    + " nicht zu Fuß erreichbar");
        }
        BlockPos room = walk.unreachedRoom(4, origin.getY());
        helper.assertTrue(room == null, what + ": Raum bei " + (room == null ? "" : helper.relativePos(room))
                + " nicht zu Fuß erreichbar (Treppe zu kurz, keine Kopffreiheit oder kein Zugang; " + walk.explain() + ")");
    }

    /**
     * Scheiben, Gitter, Zäune, Mauern und Treppen sind mit ihren Nachbarn verbunden, wie sie es beim Setzen von Hand wären
     * (keine einzelnen Scheiben-Pfosten im Fenster, Dachecken als Ecken), und keine Fensterscheibe steht frei.
     */
    static void assertConnected(GameTestHelper helper, Blueprint plan, BlockPos origin, Rotation rotation, String what) {
        ServerLevel level = helper.getLevel();
        for (Blueprint.Entry e : plan.blocks()) {
            BlockPos pos = Blueprint.world(origin, rotation, e.pos());
            BlockState state = level.getBlockState(pos);
            Block block = state.getBlock();
            if (block instanceof net.minecraft.world.level.block.CrossCollisionBlock || block instanceof net.minecraft.world.level.block.StairBlock
                    || block instanceof net.minecraft.world.level.block.WallBlock) {
                BlockState settled = Block.updateFromNeighbourShapes(state, level, pos);
                helper.assertTrue(settled.equals(state), what + ": " + block.getName().getString() + " bei " + helper.relativePos(pos)
                        + " nicht mit den Nachbarn verbunden (" + state + " statt " + settled + ")");
            }
            if (block instanceof net.minecraft.world.level.block.IronBarsBlock) {
                boolean any = false;
                for (var property : java.util.List.of(net.minecraft.world.level.block.CrossCollisionBlock.NORTH,
                        net.minecraft.world.level.block.CrossCollisionBlock.EAST, net.minecraft.world.level.block.CrossCollisionBlock.SOUTH,
                        net.minecraft.world.level.block.CrossCollisionBlock.WEST)) {
                    any |= state.getValue(property);
                }
                helper.assertTrue(any, what + ": Fensterscheibe ohne Halt bei " + helper.relativePos(pos));
            }
        }
    }

    // =====================================================================================
    // Der Baumeister baut
    // =====================================================================================

    /** Eine Baustelle (Feld) wird bezahlt und eingerichtet; der Baumeister läuft hin und baut sie Block für Block fertig. */
    private static void townBuilder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        helper.setTime(1000);
        ServerPlayer owner = player(helper, new BlockPos(24, 1, 22));
        Town town = found(helper, owner, new BlockPos(24, 1, 34));
        Coins.give(owner, 500);
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.BUILDER), TownManager.HireResult.HIRED, "Baumeister anheuern");
        BlockPos origin = originFor(helper, BuildingType.FIELD, 24, 12);
        // falsche Plätze: zu weit weg, auf einer anderen Baustelle, Gebäude zu groß für die Stufe
        helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.FIELD, origin.offset(80, 0, 0), Rotation.NONE),
                TownManager.PlaceResult.OUTSIDE, "Baustelle außerhalb");
        helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.MARKET, origin, Rotation.NONE),
                TownManager.PlaceResult.TIER, "Markt im Lager");
        int before = Coins.total(owner);
        helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.FIELD, origin, Rotation.NONE),
                TownManager.PlaceResult.PLACED, "Baustelle einrichten");
        helper.assertValueEqual(Coins.total(owner), before - BuildingType.FIELD.price(), "Preis des Felds");
        helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.HOUSE, origin, Rotation.NONE),
                TownManager.PlaceResult.OVERLAP, "Zweite Baustelle am selben Platz");
        helper.assertValueEqual(town.projects().size(), 1, "Baustellen");
        Town.Project project = town.projects().getFirst();
        int total = project.steps().size();
        int[] maxProgress = {0};
        // erst gibt es kein Lager: der Baumeister wartet auf Holz (für den Zaun); dann kommt eine Truhe mit Baustoffen ans Banner
        boolean[] waited = {false};
        int[] stuckAt = {-1};
        helper.onEachTick(() -> {
            if (!town.projects().isEmpty()) {
                Town.Project open = town.projects().getFirst();
                maxProgress[0] = Math.max(maxProgress[0], open.progress);
                if (!waited[0] && open.waiting != null) {
                    if (stuckAt[0] < 0) {
                        stuckAt[0] = open.progress;
                    } else if (helper.getTick() % 100 == 0) {
                        helper.assertValueEqual(open.progress, stuckAt[0], "Baustelle ohne Baustoffe weitergebaut");
                        if (helper.getTick() > 600) {
                            // seit 1.0 Beta 13: man sieht, was fehlt – im Stadtfenster (alles für den Rest des Baus) und über dem Kopf
                            TownView.Lack lack = TownView.lack(level, town, open);
                            int[] rest = open.remaining(level);
                            for (Material m : Material.values()) {
                                helper.assertValueEqual(lack.units(m), Math.max(rest[m.ordinal()], open.waiting == m ? 1 : 0),
                                        "Fehlt (ohne Lager alles, was noch zu bauen ist): " + m);
                            }
                            helper.assertTrue(lack.units(open.waiting) > 0, "Was fehlt, nennt den Baustoff, auf den er wartet");
                            helper.assertTrue(TownView.of(owner, town).projects().getFirst().lack().any(), "Stadtfenster: Zeile „Fehlt:“");
                            CitizenEntity waiting = TownManager.citizen(level, town.residents().getFirst().entity());
                            helper.assertTrue(waiting != null && ItemStack.isSameItem(waiting.lacking(), open.waiting.icon()),
                                    "Über dem Kopf schwebt, was fehlt: " + (waiting == null ? "kein Baumeister" : waiting.lacking()));
                            waited[0] = true;
                            TownStorage.supply(level, helper.absolutePos(new BlockPos(27, 1, 34)), BuildingType.FIELD.costs());
                        }
                    }
                }
            }
        });
        helper.succeedWhen(() -> {
            if (!town.projects().isEmpty()) {
                Town.Project open = town.projects().getFirst();
                String detail = "";
                if (open.progress < open.steps().size()) {
                    var step = open.steps().get(open.progress);
                    detail = " – Schritt " + step.state() + " bei " + helper.relativePos(step.pos()) + " (dort: "
                            + level.getBlockState(step.pos()) + ")";
                }
                CitizenEntity builder = TownManager.citizen(level, town.residents().getFirst().entity());
                detail += builder == null ? " – kein Baumeister" : " – Baumeister bei " + helper.relativePos(builder.blockPosition())
                        + (builder.isWorking() ? " (arbeitet)" : "");
                helper.assertTrue(false, "Baustelle noch offen: " + open.progress + " von " + total + " Schritten" + detail);
            }
            helper.assertTrue(waited[0], "Die Baustelle hat nie auf Baustoffe gewartet");
            CitizenEntity done = TownManager.citizen(level, town.residents().getFirst().entity());
            helper.assertTrue(done == null || done.lacking().isEmpty(), "Nach dem Bau schwebt nichts mehr über dem Kopf: "
                    + (done == null ? "" : done.lacking()));
            helper.assertValueEqual(town.count(BuildingType.FIELD), 1, "Fertige Felder");
            helper.assertTrue(BuildingType.FIELD.blueprint().complete(level, origin, Rotation.NONE), "Feld unvollständig gebaut");
            helper.assertTrue(Reputation.points(owner) >= Reputation.HIRE + Reputation.BUILDING, "Ansehen fürs fertige Gebäude");
            KingdomsAtWar.LOGGER.info("[Test] Der Baumeister hat das Feld nach {} Ticks fertig gebaut ({} Bauschritte)", helper.getTick(), total);
            clearTowns(server);
            leave(helper, owner);
        });
    }

    /**
     * Ein zweistöckiges Bürgerhaus: Der Baumeister baut es ganz fertig, und zwar aus der Nähe (fast jeder Block in
     * Reichweite vom Stehplatz, auch oben am Dach – dafür stellt er sich Gerüste auf). Danach steht kein Gerüst mehr.
     */
    private static void townBuilderTall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        helper.setTime(1000);
        ServerPlayer owner = player(helper, new BlockPos(24, 1, 40));
        Town town = found(helper, owner, new BlockPos(24, 1, 42));
        Coins.give(owner, 500);
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.BUILDER), TownManager.HireResult.HIRED, "Baumeister anheuern");
        BlockPos origin = originFor(helper, BuildingType.TOWNHOUSE, 24, 18);
        int[] costs = BuildingType.TOWNHOUSE.costs();
        TownStorage.supply(level, helper.absolutePos(new BlockPos(20, 1, 42)), costs);
        int[] before = TownStorage.counts(level, town);
        for (Material m : Material.values()) {
            helper.assertTrue(before[m.ordinal()] >= costs[m.ordinal()], "Lager zu klein für " + m.id());
        }
        Town.Project project = TownManager.startProject(level, town, BuildingType.TOWNHOUSE, origin, Rotation.NONE);
        List<Blueprint.Step> steps = project.steps();
        int[] last = {0};
        int[] near = {0};
        int[] placed = {0};
        double[] worst = {0};
        String[] worstAt = {""};
        boolean[] scaffold = {false};
        helper.onEachTick(() -> {
            if (town.projects().isEmpty()) {
                return;
            }
            Town.Project open = town.projects().getFirst();
            CitizenEntity builder = TownManager.citizen(level, town.residents().getFirst().entity());
            if (builder != null && open.progress == last[0] + 1 && open.progress > 0) {
                Blueprint.Step step = steps.get(open.progress - 1);
                if (!step.state().isAir() && !step.foundation()) {
                    double dx = builder.getX() - (step.pos().getX() + 0.5);
                    double dz = builder.getZ() - (step.pos().getZ() + 0.5);
                    double h = Math.sqrt(dx * dx + dz * dz);
                    double dy = step.pos().getY() + 0.5 - builder.getY();
                    placed[0]++;
                    if (h <= 5.0 && dy <= 5.5 && dy >= -4.0) {
                        near[0]++;
                    }
                    double far = Math.max(h, Math.abs(dy));
                    if (far > worst[0]) {
                        worst[0] = far;
                        worstAt[0] = step.state().getBlock() + " bei " + helper.relativePos(step.pos()) + ", Baumeister bei "
                                + helper.relativePos(builder.blockPosition());
                    }
                }
            }
            last[0] = open.progress;
            if (!scaffold[0] && builder != null && level.getBlockState(builder.blockPosition().below()).is(ModBlocks.BUILDER_SCAFFOLD.get())) {
                scaffold[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            if (!town.projects().isEmpty()) {
                Town.Project open = town.projects().getFirst();
                CitizenEntity builder = TownManager.citizen(level, town.residents().getFirst().entity());
                String detail = open.progress < steps.size() ? " – Schritt " + steps.get(open.progress).state() + " bei "
                        + helper.relativePos(steps.get(open.progress).pos()) : " – Gerüste abbauen";
                detail += builder == null ? " – kein Baumeister" : " – Baumeister bei " + helper.relativePos(builder.blockPosition());
                helper.assertTrue(false, "Bürgerhaus noch offen: " + open.progress + " von " + steps.size() + detail);
            }
            helper.assertValueEqual(town.count(BuildingType.TOWNHOUSE), 1, "Fertige Bürgerhäuser");
            helper.assertTrue(BuildingType.TOWNHOUSE.blueprint().complete(level, origin, Rotation.NONE), "Bürgerhaus unvollständig gebaut");
            assertConnected(helper, BuildingType.TOWNHOUSE.blueprint(), origin, Rotation.NONE, "Bürgerhaus vom Baumeister");
            var box = project.bounds().inflatedBy(6, 0, 6);
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY() - 1, box.minZ(), box.maxX(), box.maxY() + 4, box.maxZ())) {
                helper.assertTrue(!level.getBlockState(p).is(ModBlocks.BUILDER_SCAFFOLD.get()), "Gerüst stehen geblieben bei " + helper.relativePos(p));
            }
            helper.assertTrue(scaffold[0], "Baumeister stand nie auf einem Gerüst");
            // die Baustoffe kamen aus dem Lager (höchstens ein paar Stämme mehr, als gebraucht wurden)
            int[] after = TownStorage.counts(level, town);
            for (Material m : Material.values()) {
                int used = before[m.ordinal()] - after[m.ordinal()];
                helper.assertTrue(used >= costs[m.ordinal()] * 0.6 && used <= costs[m.ordinal()] + 72, "Verbrauch an " + m.id() + ": "
                        + used + " statt etwa " + costs[m.ordinal()]);
            }
            helper.assertTrue(placed[0] > 100 && near[0] >= placed[0] * 0.95, "Baumeister zu weit weg: nur " + near[0] + " von "
                    + placed[0] + " Blöcken aus der Nähe gesetzt (am weitesten " + String.format("%.1f", worst[0]) + ": " + worstAt[0] + ")");
            KingdomsAtWar.LOGGER.info("[Test] Bürgerhaus nach {} Ticks fertig ({} Bauschritte, {} von {} Blöcken aus der Nähe, am weitesten {}: {})",
                    helper.getTick(), steps.size(), near[0], placed[0], String.format("%.1f", worst[0]), worstAt[0]);
            clearTowns(server);
            leave(helper, owner);
        });
    }

    // =====================================================================================
    // Lager und Baustoffe
    // =====================================================================================

    /**
     * Das Lager: Truhen bis vier Blöcke um das Banner und in Lagerhäusern zählen, weiter weg nicht; Einheiten je Baustoff
     * (Stamm vier, Brett eins, Stahl zwei), Nehmen (erst Bretter, dann Stämme) und Einlagern; jeder Bau außer dem Lagerhaus
     * kostet Holz und Stein.
     */
    private static void townStorage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        ServerPlayer owner = player(helper, new BlockPos(24, 1, 30));
        Town town = found(helper, owner, CENTER);
        helper.assertTrue(!TownStorage.exists(level, town), "Lager ohne Truhe");
        // eine Truhe zu weit weg zählt nicht, eine nah am Banner schon
        BlockPos far = helper.absolutePos(CENTER.offset(6, 0, 0));
        BlockPos near = helper.absolutePos(CENTER.offset(3, 0, 1));
        level.setBlock(far, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(!TownStorage.exists(level, town), "Truhe sechs Blöcke weg zählt zum Lager");
        level.setBlock(near, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(TownStorage.exists(level, town), "Fass am Banner zählt nicht zum Lager");
        net.minecraft.world.Container barrel = (net.minecraft.world.Container) level.getBlockEntity(near);
        barrel.setItem(0, new ItemStack(Items.OAK_LOG, 3));
        barrel.setItem(1, new ItemStack(Items.SPRUCE_PLANKS, 5));
        barrel.setItem(2, new ItemStack(Items.COBBLESTONE, 10));
        barrel.setItem(3, new ItemStack(Items.SAND, 2));
        barrel.setItem(4, new ItemStack(Items.IRON_INGOT, 1));
        barrel.setItem(5, new ItemStack(ModItems.STEEL_INGOT.get(), 1));
        barrel.setItem(6, new ItemStack(Items.WHEAT, 20));
        ((net.minecraft.world.Container) level.getBlockEntity(far)).setItem(0, new ItemStack(Items.OAK_LOG, 64));
        int[] counts = TownStorage.counts(level, town);
        helper.assertValueEqual(counts[Material.WOOD.ordinal()], 17, "Holz im Lager");
        helper.assertValueEqual(counts[Material.STONE.ordinal()], 12, "Stein im Lager");
        helper.assertValueEqual(counts[Material.METAL.ordinal()], 3, "Metall im Lager");
        // sechs Einheiten Holz: fünf Bretter, dann ein Stamm (vier) – zusammen neun
        helper.assertValueEqual(TownStorage.take(level, town, Material.WOOD, 6), 9, "Genommenes Holz");
        helper.assertValueEqual(TownStorage.counts(level, town)[Material.WOOD.ordinal()], 8, "Holz danach");
        helper.assertValueEqual(TownStorage.take(level, town, Material.METAL, 10), 3, "Nur so viel Metall, wie da ist");
        // ein Lagerhaus: seine Truhen und Fässer gehören dazu, Eingelagertes kommt in den nächsten Behälter
        BlockPos storehouse = originFor(helper, BuildingType.STOREHOUSE, 24, 10);
        TownManager.buildInstantly(level, town, BuildingType.STOREHOUSE, storehouse, Rotation.NONE);
        int containers = TownStorage.containers(level, town).size();
        helper.assertTrue(containers >= 10, "Behälter im Lagerhaus: " + containers);
        ItemStack rest = TownStorage.store(level, town, new ItemStack(Items.COBBLESTONE, 64), storehouse);
        helper.assertTrue(rest.isEmpty(), "Einlagern ging nicht");
        helper.assertValueEqual(TownStorage.counts(level, town)[Material.STONE.ordinal()], 12 + 64, "Stein nach dem Einlagern");
        BlockPos nearest = TownStorage.nearest(level, town, storehouse);
        helper.assertTrue(nearest != null && BuildingType.STOREHOUSE.blueprint().worldBounds(storehouse, Rotation.NONE).isInside(nearest),
                "Nächster Behälter liegt nicht im Lagerhaus");
        // Baukosten
        for (BuildingType type : BuildingType.standard()) {
            int[] c = type.costs();
            if (type == BuildingType.STOREHOUSE) {
                helper.assertTrue(c[0] == 0 && c[1] == 0 && c[2] == 0, "Das Lagerhaus kostet Baustoffe");
            } else {
                helper.assertTrue(c[Material.WOOD.ordinal()] > 0 && c[Material.STONE.ordinal()] > 0 || type == BuildingType.FIELD,
                        type.id() + " kostet keine Baustoffe");
            }
            KingdomsAtWar.LOGGER.info("[Test] Baukosten {}: {} Holz, {} Stein, {} Metall", type.id(), c[0], c[1], c[2]);
        }
        helper.assertTrue(BuildingType.FIELD.costs()[Material.WOOD.ordinal()] > 0, "Der Zaun ums Feld kostet nichts");
        // das Fenster zeigt das Lager
        TownView view = TownView.of(owner, town);
        helper.assertTrue(view.storage() && view.stock(Material.STONE) == 76, "Fenster: Lager falsch");
        // die Baukosten im Fenster: das Meiste und das Wenigste, was einer der Entwürfe braucht
        TownView.BuildView house = view.builds().get(BuildingType.HOUSE.ordinal());
        helper.assertValueEqual(house.cost(Material.WOOD), BuildingType.HOUSE.maxCosts()[0], "Fenster: höchste Baukosten");
        helper.assertValueEqual(house.minCost(Material.WOOD), BuildingType.HOUSE.minCosts()[0], "Fenster: niedrigste Baukosten");
        helper.assertTrue(house.minCost(Material.STONE) < house.cost(Material.STONE), "Fenster: die Entwürfe kosten alle gleich viel Stein");
        // die Entwürfe unterscheiden sich wirklich (seit 1.0 Beta 17 verglichen nach ihren Blöcken: ein Haus in anderen Farben kostet gleich viel)
        for (BuildingType type : BuildingType.standard()) {
            for (int a = 0; a < type.designs(); a++) {
                for (int b2 = a + 1; b2 < type.designs(); b2++) {
                    helper.assertTrue(!type.blueprint(a).blocks().equals(type.blueprint(b2).blocks()),
                            type.id() + ": Entwurf " + a + " und " + b2 + " sind gleich");
                }
            }
        }
        clearTowns(server);
        leave(helper, owner);
        helper.succeed();
    }

    /**
     * Abends bringt der Holzfäller alles ins Lager: was in der Truhe seiner Hütte liegt und was er bei sich trägt. Ohne Lager
     * bleibt es in der Hütte.
     */
    private static void townEvening(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        helper.setTime(1000);
        ServerPlayer owner = player(helper, new BlockPos(24, 1, 30));
        Town town = found(helper, owner, CENTER);
        Coins.give(owner, 500);
        BlockPos hut = originFor(helper, BuildingType.LUMBER_HUT, 24, 12);
        TownManager.buildInstantly(level, town, BuildingType.LUMBER_HUT, hut, Rotation.NONE);
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.LUMBERJACK), TownManager.HireResult.HIRED, "Holzfäller anheuern");
        CitizenEntity lumberjack = citizen(helper, town.residents().getFirst());
        BlockPos hutChest = Blueprint.world(hut, Rotation.NONE, BuildingType.LUMBER_HUT.blueprint().chest());
        ((net.minecraft.world.Container) level.getBlockEntity(hutChest)).setItem(0, new ItemStack(Items.SPRUCE_LOG, 10));
        lumberjack.carried().addItem(new ItemStack(Items.SPRUCE_LOG, 5));
        BlockPos store = helper.absolutePos(CENTER.offset(2, 0, 2));
        level.setBlock(store, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        // kurz vor dem Feierabend (seit 1.0 Beta 13 am Nachmittag)
        helper.setTime((int) (CitizenEntity.WORK_UNTIL - 850));
        helper.succeedWhen(() -> {
            int stored = TownStorage.counts(level, town)[Material.WOOD.ordinal()] / 4;
            helper.assertValueEqual(stored, 15, "Stämme im Lager");
            helper.assertTrue(((net.minecraft.world.Container) level.getBlockEntity(hutChest)).isEmpty(), "Truhe der Hütte nicht geleert");
            helper.assertTrue(lumberjack.carried().isEmpty(), "Holzfäller trägt noch etwas");
            // wieder Tag: die Tests danach rechnen nicht mit dem Abend
            helper.setTime(1000);
            clearTowns(server);
            leave(helper, owner);
        });
    }

    /**
     * Der Holzfäller bei der Arbeit: Er findet einen ausgewachsenen Baum im Baumgarten hinter seiner Hütte und einen
     * draußen auf der Wiese, fällt beide ganz (Stamm und Äste), pflanzt an ihrem Fuß wieder einen Setzling und trägt das
     * Holz bei sich oder hat es schon in die Truhe gebracht.
     */
    private static void townLumberjack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        helper.setTime(1000);
        ServerPlayer owner = player(helper, new BlockPos(24, 1, 40));
        Town town = found(helper, owner, new BlockPos(24, 1, 42));
        Coins.give(owner, 500);
        BlockPos hut = originFor(helper, BuildingType.LUMBER_HUT, 24, 14);
        TownManager.buildInstantly(level, town, BuildingType.LUMBER_HUT, hut, Rotation.NONE);
        var oak = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.FEATURE)
                .getOrThrow(net.minecraft.data.worldgen.features.TreeFeatures.OAK).value();
        // ein Baum im Baumgarten (an Stelle des mittleren Setzlings), einer draußen rechts neben der Hütte
        BlockPos grove = hut.offset(0, 0, 8);
        BlockPos meadow = hut.offset(13, 0, 2);
        List<BlockPos> trees = new java.util.ArrayList<>();
        for (BlockPos at : List.of(grove, meadow)) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(at.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            boolean placed = false;
            for (int attempt = 0; attempt < 6 && !placed; attempt++) {
                placed = oak.place(level, level.getChunkSource().getGenerator(), net.minecraft.util.RandomSource.create(11L + attempt), at);
            }
            helper.assertTrue(placed && level.getBlockState(at).is(net.minecraft.tags.BlockTags.LOGS), "kein Baum bei " + helper.relativePos(at));
            trees.add(at);
        }
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.LUMBERJACK), TownManager.HireResult.HIRED, "Holzfäller anheuern");
        CitizenEntity lumberjack = citizen(helper, town.residents().getFirst());
        BlockPos hutChest = Blueprint.world(hut, Rotation.NONE, BuildingType.LUMBER_HUT.blueprint().chest());
        helper.succeedWhen(() -> {
            for (BlockPos at : trees) {
                // beim Baumgarten nicht bis an die Rückwand der Hütte zählen (deren Balken sind auch Holz)
                int back = at.equals(grove) ? -3 : -5;
                int left = 0;
                for (BlockPos p : BlockPos.betweenClosed(at.offset(-5, 0, back), at.offset(5, 12, 5))) {
                    if (level.getBlockState(p).is(net.minecraft.tags.BlockTags.LOGS)) {
                        left++;
                    }
                }
                helper.assertValueEqual(left, 0, "Holz übrig am Baum bei " + helper.relativePos(at));
                helper.assertTrue(level.getBlockState(at).is(net.minecraft.tags.BlockTags.SAPLINGS), "kein neuer Setzling bei " + helper.relativePos(at));
            }
            int logs = 0;
            for (int i = 0; i < lumberjack.carried().getContainerSize(); i++) {
                if (lumberjack.carried().getItem(i).is(net.minecraft.tags.ItemTags.LOGS)) {
                    logs += lumberjack.carried().getItem(i).getCount();
                }
            }
            var chest = (net.minecraft.world.Container) level.getBlockEntity(hutChest);
            for (int i = 0; i < chest.getContainerSize(); i++) {
                if (chest.getItem(i).is(net.minecraft.tags.ItemTags.LOGS)) {
                    logs += chest.getItem(i).getCount();
                }
            }
            helper.assertTrue(logs >= 8, "zu wenig Holz geschlagen: " + logs);
            clearTowns(server);
            leave(helper, owner);
        });
    }

    // =====================================================================================
    // Handel
    // =====================================================================================

    /** Kaufen und verkaufen beim Händler; nach der Handelsgrenze schließt der Laden in Echtzeit, danach öffnet er wieder. */
    private static void townTrade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        ServerPlayer owner = player(helper, new BlockPos(24, 1, 30));
        Town town = found(helper, owner, CENTER);
        // Markt (2 Händler) braucht ein Dorf: für den Test sofort gebaut
        BlockPos market = originFor(helper, BuildingType.MARKET, 24, 10);
        TownManager.buildInstantly(level, town, BuildingType.MARKET, market, Rotation.NONE);
        Coins.give(owner, 1000);
        helper.assertValueEqual(TownManager.hire(owner, town, Profession.MERCHANT), TownManager.HireResult.HIRED, "Händler anheuern");
        CitizenEntity merchant = citizen(helper, town.residents().getFirst());
        owner.snapTo(merchant.getX() + 1.5, merchant.getY(), merchant.getZ(), 0.0f, 0.0f);

        List<Trading.Offer> offers = Trading.offers(owner, merchant);
        int glass = -1;
        int wheat = -1;
        int torch = -1;
        for (int i = 0; i < offers.size(); i++) {
            Trading.Offer o = offers.get(i);
            if (o.get().is(Items.GLASS)) {
                glass = i;
            } else if (o.give().is(Items.WHEAT)) {
                wheat = i;
            } else if (o.get().is(Items.TORCH)) {
                torch = i;
            }
        }
        helper.assertTrue(glass >= 0 && wheat >= 0 && torch >= 0, "Angebote des Händlers fehlen");
        // kaufen
        int coins = Coins.total(owner);
        helper.assertValueEqual(Trading.trade(owner, merchant.getId(), glass), Trading.Result.DONE, "Glas kaufen");
        helper.assertValueEqual(owner.getInventory().countItem(Items.GLASS), offers.get(glass).get().getCount(), "Gekauftes Glas");
        helper.assertValueEqual(Coins.total(owner), coins - offers.get(glass).giveCoins(), "Preis des Glases");
        // verkaufen: ohne Ware nicht, mit Ware gegen Münzen
        helper.assertValueEqual(Trading.trade(owner, merchant.getId(), wheat), Trading.Result.MISSING_ITEMS, "Verkaufen ohne Ware");
        owner.getInventory().add(new ItemStack(Items.WHEAT, offers.get(wheat).give().getCount()));
        coins = Coins.total(owner);
        helper.assertValueEqual(Trading.trade(owner, merchant.getId(), wheat), Trading.Result.DONE, "Weizen verkaufen");
        helper.assertValueEqual(owner.getInventory().countItem(Items.WHEAT), 0, "Weizen nach dem Verkauf");
        helper.assertValueEqual(Coins.total(owner), coins + offers.get(wheat).getCoins(), "Erlös für den Weizen");
        // bis zur Grenze handeln: dann schließt der Laden
        int limit = Trading.limit();
        for (int i = 2; i < limit; i++) {
            helper.assertValueEqual(Trading.trade(owner, merchant.getId(), torch), Trading.Result.DONE, "Handel Nr. " + (i + 1));
        }
        helper.assertTrue(merchant.isClosed(), "Laden nach " + limit + " Handeln nicht geschlossen");
        long remaining = merchant.closedUntil() - System.currentTimeMillis();
        helper.assertTrue(Math.abs(remaining - Trading.pauseMillis()) < 5_000, "Pause des Ladens: " + remaining + " ms");
        helper.assertValueEqual(Trading.trade(owner, merchant.getId(), torch), Trading.Result.CLOSED, "Handel im geschlossenen Laden");
        // das Handelsfenster übers Netz
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
        OpenTradePayload payload = new OpenTradePayload(merchant.getId(), merchant.skinTexture(), merchant.face(), merchant.professionKey(), merchant.traderName(),
                Trading.offers(owner, merchant), 0, remaining, 0, false, limit, 180);
        OpenTradePayload.STREAM_CODEC.encode(buf, payload);
        OpenTradePayload copy = OpenTradePayload.STREAM_CODEC.decode(buf);
        helper.assertValueEqual(copy.offers().size(), payload.offers().size(), "Angebote übers Netz");
        helper.assertTrue(ItemStack.matches(copy.offers().get(glass).get(), payload.offers().get(glass).get()), "Angebot übers Netz verändert");

        // Speichern und Laden: Beruf, Siedlung, Werkstatt und Pause bleiben
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        merchant.saveWithoutId(out);
        CompoundTag tag = out.buildResult();
        CitizenEntity loaded = ModEntities.CITIZEN.get().create(level, EntitySpawnReason.LOAD);
        helper.assertTrue(loaded != null, "Bürger lässt sich nicht erzeugen");
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        helper.assertValueEqual(loaded.getProfession(), Profession.MERCHANT, "Beruf nach dem Laden");
        helper.assertTrue(town.id().equals(loaded.getTownId()) && market.equals(loaded.getWork()), "Siedlung/Werkstatt nach dem Laden");
        helper.assertTrue(loaded.isClosed() && loaded.closedUntil() == merchant.closedUntil(), "Pause nach dem Laden");
        loaded.discard();

        // Echtzeit: eine kurze Pause läuft ab, dann ist der Laden wieder offen und die Zählung beginnt von vorn
        CitizenEntity second = TownManager.spawnCitizen(level, town, Profession.MERCHANT);
        helper.assertTrue(second != null, "Zweiter Händler");
        second.recordTrade(1, 60);
        helper.assertTrue(second.isClosed(), "Kurze Pause beginnt nicht");
        long start = System.currentTimeMillis();
        helper.succeedWhen(() -> {
            helper.assertTrue(System.currentTimeMillis() - start >= 100, "Pause läuft noch");
            helper.assertTrue(!second.isClosed() && second.tradesUsed() == 0, "Laden nach der Pause noch zu");
            clearTowns(server);
            leave(helper, owner);
        });
    }

    // =====================================================================================
    // Krönung
    // =====================================================================================

    /**
     * Die Krönung: erst wenn Nyxar besiegt ist (das gebrochene Siegel allein genügt seit 1.0 Beta 17 nicht mehr), die Siedlung eine Stadt
     * ist, das Ansehen legendär, ein Thronsaal steht und der Spieler die Königskrone trägt, beginnt sie auf dem Thron – danach ist bei den
     * eigenen Bürgern alles umsonst.
     */
    private static void townCrown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        SealState seal = SealState.of(server.overworld());
        boolean sealBefore = seal.isBroken();
        ServerPlayer owner = player(helper, new BlockPos(40, 1, 44));
        Town town = found(helper, owner, new BlockPos(44, 1, 44));
        // hat ein anderer Spieltest Nyxar schon in dieser Welt besiegt, gilt das für alle
        boolean nyxar = seal.won(io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.NYXAR_DEFEATED);
        seal.setBroken(true);
        seal.save(server.overworld());
        helper.assertValueEqual(Coronation.requirements(owner, town), nyxar ? TownView.CROWN_SEAL : 0, "Am Anfang ist nichts erfüllt");
        // Stadt: 22 Bewohner
        for (int i = 0; i < TownTier.CITY.residents(); i++) {
            helper.assertTrue(TownManager.spawnCitizen(level, town, Profession.BUILDER) != null, "Bürger Nr. " + (i + 1));
        }
        helper.assertValueEqual(town.tier(), TownTier.CITY, "Stufe mit 22 Bewohnern");
        owner.setData(ModAttachments.REPUTATION, Reputation.Rank.LEGENDARY.points());
        BlockPos hall = originFor(helper, BuildingType.THRONE_HALL, 22, 18);
        TownManager.buildInstantly(level, town, BuildingType.THRONE_HALL, hall, Rotation.NONE);
        owner.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.GEMSTONE_CROWN.get()));
        int bits = Coronation.requirements(owner, town);
        helper.assertValueEqual(bits, nyxar ? Coronation.ALL : Coronation.ALL & ~TownView.CROWN_SEAL, "Alles außer Nyxar");
        // der Thron: solange Nyxar herrscht, keine Krönung
        BlockPos throne = Blueprint.world(hall, Rotation.NONE, BuildingType.THRONE_HALL.blueprint().marks().getFirst());
        helper.assertTrue(level.getBlockState(throne).is(ModBlocks.THRONE.get()), "Thron steht nicht an seinem Platz");
        BlockState throneState = level.getBlockState(throne);
        helper.assertTrue(SeatEntity.sit(level, throne, ((io.github.sirschrolli.kingdomsatwar.block.SeatBlock) ModBlocks.THRONE.get()).seatHeight(),
                throneState.getValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING), owner), "Auf den Thron setzen");
        helper.assertTrue(owner.getVehicle() instanceof SeatEntity, "Spieler sitzt nicht");
        Coronation.onSit(owner, throne);
        io.github.sirschrolli.kingdomsatwar.story.Story.progress(owner)
                .set(io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.NYXAR_DEFEATED);
        helper.assertValueEqual(Coronation.requirements(owner, town), Coronation.ALL, "Alle Voraussetzungen");
        // jetzt beginnt die Zeremonie
        Coronation.onSit(owner, throne);
        int price = TownManager.hirePrice(town, Profession.SMITH, owner);
        helper.assertTrue(price > 0, "Vor der Krönung kostet Anheuern etwas");
        helper.succeedWhen(() -> {
            helper.assertTrue(town.crowned(), "Noch nicht gekrönt");
            helper.assertValueEqual(TownManager.hirePrice(town, Profession.SMITH, owner), 0, "Anheuern nach der Krönung");
            helper.assertValueEqual(TownManager.buildPrice(town, BuildingType.TOWNHOUSE, owner), 0, "Bauen nach der Krönung");
            helper.assertTrue((Coronation.requirements(owner, town) & TownView.CROWN_DONE) != 0, "Krönung nicht vermerkt");
            io.github.sirschrolli.kingdomsatwar.festival.crown.Crownings.reset(server);
            seal.setBroken(sealBefore);
            seal.save(server.overworld());
            owner.stopRiding();
            clearTowns(server);
            leave(helper, owner);
        });
    }

    // =====================================================================================
    // Essen, Garnison und Schlachtzug
    // =====================================================================================

    /**
     * Essen im Stadtlager: Es zählt der Nährwert (Verdorbenes und Goldenes nicht). Ein neuer Bürger kommt satt an; an
     * einem neuen Tag isst er eine Mahlzeit – das Einfache zuerst. Ist nicht genug da, hungert er (die Übersicht zeigt es);
     * bringt man Essen, isst er beim nächsten Nachschauen.
     */
    private static void townFood(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        ServerPlayer owner = player(helper, new BlockPos(24, 1, 30));
        Town town = found(helper, owner, CENTER);
        BlockPos chestPos = helper.absolutePos(CENTER.offset(3, 0, 1));
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        net.minecraft.world.Container chest = (net.minecraft.world.Container) level.getBlockEntity(chestPos);
        chest.setItem(0, new ItemStack(Items.BREAD, 1));             // 5
        chest.setItem(1, new ItemStack(Items.CARROT, 2));            // 2 × 3
        chest.setItem(2, new ItemStack(Items.ROTTEN_FLESH, 8));      // verdorben: zählt nicht
        chest.setItem(3, new ItemStack(Items.GOLDEN_CARROT, 4));     // zu kostbar
        chest.setItem(5, new ItemStack(Items.WHEAT, 3));             // 3 × 2: das backen die Bürger selbst
        helper.assertValueEqual(TownFood.pantry(level, town), 17, "Nährwert im Lager");
        CitizenEntity citizen = TownManager.spawnCitizen(level, town, Profession.FARMER);
        helper.assertTrue(citizen != null, "Bürger nicht erschienen");
        long day = Provisions.day(level);
        citizen.mealTick(level);
        helper.assertTrue(!citizen.isHungry() && citizen.fedDay() == day, "neuer Bürger kommt nicht satt an");
        helper.assertValueEqual(TownFood.pantry(level, town), 17, "neuer Bürger hat schon gegessen");
        // ein neuer Tag: er isst – das Einfache zuerst (den Weizen), Möhren und Brot bleiben
        citizen.setFedDay(day - 1);
        citizen.mealTick(level);
        helper.assertTrue(!citizen.isHungry() && citizen.fedDay() == day, "Bürger hat nicht gegessen");
        helper.assertTrue(chest.getItem(5).isEmpty() && chest.getItem(1).getCount() == 2, "nicht den Weizen zuerst gegessen: "
                + chest.getItem(5) + ", " + chest.getItem(1));
        helper.assertValueEqual(TownFood.pantry(level, town), 11, "Nährwert nach der ersten Mahlzeit");
        // noch ein Tag: die Möhren, das Brot bleibt
        citizen.setFedDay(day - 1);
        citizen.mealTick(level);
        helper.assertTrue(chest.getItem(1).isEmpty() && chest.getItem(0).getCount() == 1, "nicht das Einfache zuerst gegessen: "
                + chest.getItem(0) + ", " + chest.getItem(1) + ", Lager " + TownFood.pantry(level, town));
        helper.assertValueEqual(TownFood.pantry(level, town), 5, "Nährwert nach der Mahlzeit");
        // noch ein Tag: zu wenig im Lager – er hungert, und die Übersicht zeigt es
        citizen.setFedDay(day - 1);
        citizen.mealTick(level);
        helper.assertTrue(citizen.isHungry(), "Bürger hungert nicht ohne Essen");
        helper.assertValueEqual(TownFood.pantry(level, town), 5, "hungriger Bürger hat trotzdem genommen");
        TownView view = TownView.of(owner, town);
        helper.assertValueEqual(view.residents().getFirst().state(), 4, "Übersicht zeigt den Hunger nicht");
        helper.assertValueEqual(view.foodDays(), 0, "Essen für Tage ohne Mahlzeit");
        // Essen gebracht: beim nächsten Nachschauen isst er
        chest.setItem(4, new ItemStack(Items.COOKED_BEEF, 3));       // 3 × 8
        helper.assertValueEqual(TownView.of(owner, town).foodDays(), 4, "Tage mit Brot und Braten");
        citizen.mealTick(level);
        helper.assertTrue(!citizen.isHungry() && citizen.fedDay() == day, "Bürger isst nicht, obwohl wieder Essen da ist");
        leave(helper, owner);
        helper.succeed();
    }

    /**
     * Garnison und Schlachtzug: Ein angeworbener Soldat zieht in die Siedlung und geht vor dem Tor der Kaserne Streife; er
     * zählt zur Armee und isst in der Garnison aus dem Stadtlager. Am Feldherrentisch bekommt er Proviant – erst aus dem
     * Lager, dann aus dem Gepäck –, zieht mit auf den Schlachtzug (lebt dort von seinem Proviant) und kehrt am Tisch oder
     * mit dem Kommandostab heim.
     */
    private static void townGarrison(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        clearTowns(server);
        ServerPlayer owner = player(helper, new BlockPos(24, 1, 30));
        Town town = found(helper, owner, CENTER);
        BlockPos barracks = originFor(helper, BuildingType.BARRACKS, 24, 10);
        TownManager.buildInstantly(level, town, BuildingType.BARRACKS, barracks, Rotation.NONE);
        BlockPos table = helper.absolutePos(CENTER.offset(-3, 0, 3));
        level.setBlock(table, ModBlocks.RECRUITMENT_TABLE.get().defaultBlockState(), Block.UPDATE_ALL);
        BlockPos chestPos = helper.absolutePos(CENTER.offset(3, 0, 1));
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        net.minecraft.world.Container chest = (net.minecraft.world.Container) level.getBlockEntity(chestPos);
        chest.setItem(0, new ItemStack(Items.BREAD, 4));             // 4 × 5
        int pantry = TownFood.pantry(level, town);
        helper.assertValueEqual(pantry, 20, "Nährwert im Lager");
        // angeworben: er zieht in die Garnison und geht vor der Kaserne Streife
        SoldierEntity soldier = helper.spawn(ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get(), new BlockPos(30, 1, 30));
        soldier.recruitBy(owner);
        helper.assertTrue(soldier.isOwnedBy(owner) && !soldier.isOnCampaign(), "Soldat zieht nicht in die Garnison");
        helper.assertValueEqual(soldier.getMode(), SoldierEntity.MODE_PATROL, "Modus in der Garnison");
        BlockPos gate = Blueprint.world(barracks, Rotation.NONE, BuildingType.BARRACKS.blueprint().entrance());
        BlockPos post = soldier.getPost();
        helper.assertTrue(post != null && Math.abs(post.getX() - gate.getX()) <= 2 && Math.abs(post.getZ() - gate.getZ()) <= 2
                && Math.abs(post.getY() - gate.getY()) <= 2, "Posten nicht vor der Kaserne: " + post + ", Tor " + gate);
        helper.assertTrue(level.getBlockState(post).getCollisionShape(level, post).isEmpty()
                && level.getBlockState(post.below()).isFaceSturdy(level, post.below(), Direction.UP), "Posten nicht auf festem Boden: " + post);
        helper.assertValueEqual(Recruitment.armySize(level, owner.getUUID()), 1, "Armee nach dem Anwerben");
        helper.assertValueEqual(soldier.getRations(), Provisions.START_RATIONS, "Proviant beim Anwerben");
        // in der Garnison isst er aus dem Stadtlager – sein Proviant bleibt
        long day = Provisions.day(level);
        soldier.setFedDay(day - 1);
        soldier.rationTick(level);
        helper.assertTrue(!soldier.isHungry(), "Soldat in der Garnison hat nicht gegessen");
        helper.assertValueEqual(soldier.getRations(), Provisions.START_RATIONS, "in der Garnison vom Proviant gegessen");
        helper.assertValueEqual(TownFood.pantry(level, town), 10, "Mahlzeit nicht aus dem Stadtlager");
        // Proviant am Feldherrentisch: erst aus dem Lager, dann aus dem Gepäck (Verdorbenes nimmt keiner)
        owner.getInventory().clearContent();
        owner.getInventory().add(new ItemStack(Items.APPLE, 5));      // 5 × 4
        owner.getInventory().add(new ItemStack(Items.ROTTEN_FLESH, 9));
        helper.assertTrue(Provisions.supply(owner, table) == Recruitment.Result.SUPPLIED, "Proviant zuteilen klappt nicht");
        helper.assertValueEqual(soldier.getRations(), Provisions.MAX_RATIONS, "Proviant nach dem Zuteilen");
        helper.assertValueEqual(TownFood.pantry(level, town), 0, "das Lager zuerst");
        helper.assertValueEqual(owner.getInventory().countItem(Items.APPLE), 1, "Äpfel aus dem Gepäck");
        helper.assertValueEqual(owner.getInventory().countItem(Items.ROTTEN_FLESH), 9, "Verdorbenes zugeteilt");
        helper.assertTrue(Provisions.supply(owner, table) == Recruitment.Result.NOTHING_NEEDED, "voller Proviant");
        // Lager leer: in der Garnison isst er nun von seinem Proviant
        soldier.setFedDay(day - 1);
        soldier.rationTick(level);
        helper.assertTrue(!soldier.isHungry() && soldier.getRations() == Provisions.MAX_RATIONS - 1, "leeres Lager: nicht vom Proviant gegessen");
        // auf zum Schlachtzug: er folgt dem Spieler und lebt von seinem Proviant, auch wenn das Lager wieder voll ist
        helper.assertTrue(Garrison.march(owner, table) == Recruitment.Result.MARCHED, "Schlachtzug klappt nicht");
        helper.assertTrue(soldier.isOnCampaign() && soldier.getMode() == SoldierEntity.MODE_FOLLOW, "Soldat zieht nicht mit");
        helper.assertTrue(Garrison.march(owner, table) == Recruitment.Result.NO_SOLDIERS, "alle sind schon unterwegs");
        chest.setItem(0, new ItemStack(Items.BREAD, 10));
        soldier.setFedDay(day - 1);
        soldier.rationTick(level);
        helper.assertValueEqual(soldier.getRations(), Provisions.MAX_RATIONS - 2, "auf dem Schlachtzug nicht vom Proviant gegessen");
        helper.assertValueEqual(TownFood.pantry(level, town), 50, "auf dem Schlachtzug aus dem Stadtlager gegessen");
        // Heimkehr am Tisch: wieder Streife vor der Kaserne
        helper.assertTrue(Garrison.returnHome(owner, table) == Recruitment.Result.RETURNED, "Heimkehr klappt nicht");
        helper.assertTrue(!soldier.isOnCampaign() && soldier.getMode() == SoldierEntity.MODE_PATROL && post.equals(soldier.getPost()),
                "Soldat kehrt nicht auf seinen Posten heim: " + soldier.getPost());
        helper.assertTrue(Garrison.returnHome(owner, table) == Recruitment.Result.NO_SOLDIERS, "niemand ist mehr unterwegs");
        // mit dem Kommandostab (Schleichen und in den Himmel zeigen) heim
        soldier.setCampaign(true);
        soldier.setMode(SoldierEntity.MODE_FOLLOW, null);
        helper.assertValueEqual(Garrison.sendHome(owner), 1, "Kommandostab schickt niemanden heim");
        helper.assertTrue(!soldier.isOnCampaign() && soldier.getMode() == SoldierEntity.MODE_PATROL, "Kommandostab: nicht heimgekehrt");
        // gefallen: aus der Stammrolle
        soldier.discard();
        helper.assertValueEqual(Recruitment.armySize(level, owner.getUUID()), 0, "Armee nach dem Ende des Soldaten");
        leave(helper, owner);
        helper.succeed();
    }
}
