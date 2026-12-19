package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.BorderStoneBlock;
import io.github.sirschrolli.kingdomsatwar.block.entity.BorderStoneBlockEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Borders;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.LandWatch;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmBorders;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmTowers;
import io.github.sirschrolli.kingdomsatwar.war.TownLand;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmTowerPiece;
import java.util.ArrayList;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zu Land und Grenzen (3.0.1): Die Grenzsteine stehen an den Kreuzungen von Grenze und Raster und zeigen mit der Vorderseite
 * ins Land ihres vorderen Reichs; die Wachtürme stehen im Land ihres Reichs, ein Stück von der Grenze; das eigene Land ist die Hülle
 * der Grenzsteine (mit Reichweite, Warnung vor der Landnahme und Krieg); wer einen Grenzstein der Reiche bricht, liegt mit beiden
 * Reichen im Krieg; ein Wachturm steht mit Glocke, Truhe, Bannern und Turmwache, die Feinde sieht, läutet und eine Streife schickt;
 * und eine Wache im eigenen Land meldet Eindringlinge.
 */
final class BorderGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CROSSINGS =
            ModGameTests.TEST_FUNCTIONS.register("borders_crossings", () -> BorderGameTests::crossings);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWER_SITES =
            ModGameTests.TEST_FUNCTIONS.register("borders_tower_sites", () -> BorderGameTests::towerSites);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPOT =
            ModGameTests.TEST_FUNCTIONS.register("borders_spot", () -> BorderGameTests::spot);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HULL =
            ModGameTests.TEST_FUNCTIONS.register("borders_hull", () -> BorderGameTests::hull);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STONE =
            ModGameTests.TEST_FUNCTIONS.register("borders_stone", () -> BorderGameTests::stone);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LAND =
            ModGameTests.TEST_FUNCTIONS.register("borders_land", () -> BorderGameTests::land);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWER =
            ModGameTests.TEST_FUNCTIONS.register("borders_watchtower", () -> BorderGameTests::tower);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WATCH =
            ModGameTests.TEST_FUNCTIONS.register("borders_land_watch", () -> BorderGameTests::watch);

    private BorderGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(CROSSINGS, TOWER_SITES, SPOT, HULL, STONE, LAND, TOWER, WATCH)) {
            boolean big = test == TOWER || test == LAND;
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, big ? 1200 : 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Grenzen und Raster
    // =====================================================================================

    /**
     * Die Kreuzungen: An einer geraden, einer schrägen und einer gekrümmten Grenze liegt jede Marke auf der Grenze, vor ihr liegt das
     * Land des vorderen, hinter ihr das des hinteren Reichs, und kein Abschnitt meldet eine Kreuzung doppelt.
     */
    private static void crossings(GameTestHelper helper) {
        Realm a = RealmsGameTests.pick(Realm.Seat.KEEP, r -> true);
        Realm b = RealmsGameTests.pick(Realm.Seat.CASTLE, r -> true);
        List<RealmBorders.Owners> lands = List.of(
                (x, z) -> x < 100 ? a : b,
                (x, z) -> x + z < 100 ? a : b,
                (x, z) -> z < 3 * (x - 50) ? b : a,
                (x, z) -> (x - 30.0) * (x - 30.0) + (z + 20.0) * (z + 20.0) < 150.0 * 150.0 ? a : b);
        List<String> problems = new ArrayList<>();
        int total = 0;
        for (int l = 0; l < lands.size(); l++) {
            RealmBorders.Owners owners = lands.get(l);
            for (int dir = 0; dir < 2; dir++) {
                boolean vertical = dir == 0;
                for (int line = -6; line <= 6; line++) {
                    for (int seg = -6; seg <= 6; seg++) {
                        for (RealmBorders.Mark mark : RealmBorders.crossings(owners, vertical, line, seg)) {
                            total++;
                            int sx = mark.facing().getStepX();
                            int sz = mark.facing().getStepZ();
                            Realm before = owners.at(mark.x() + sx * 3, mark.z() + sz * 3);
                            Realm behind = owners.at(mark.x() - sx * 3, mark.z() - sz * 3);
                            if (before != mark.front() || behind != mark.back() || mark.front() == mark.back()) {
                                problems.add("Land " + l + ": Marke " + mark.x() + "/" + mark.z() + " " + mark.facing() + " – vorn " + before.id()
                                        + " statt " + mark.front().id() + ", hinten " + behind.id());
                            }
                            int along = vertical ? mark.z() : mark.x();
                            if (Math.floorDiv(along, RealmBorders.GRID) != seg && along != (seg + 1) * RealmBorders.GRID) {
                                problems.add("Land " + l + ": Marke außerhalb ihres Abschnitts");
                            }
                        }
                    }
                }
            }
        }
        helper.assertTrue(total >= 20, "zu wenige Kreuzungen: " + total);
        helper.assertTrue(problems.isEmpty(), problems.size() + " Fehler, etwa " + problems.subList(0, Math.min(4, problems.size())));
        // eine Kennung je Abschnitt (senkrecht und waagrecht verschieden)
        helper.assertTrue(RealmBorders.key(true, 3, -2) != RealmBorders.key(false, 3, -2)
                && RealmBorders.key(true, -3, 2) != RealmBorders.key(true, 3, -2), "Kennungen der Abschnitte");
        helper.succeed();
    }

    /**
     * Die Wachtürme: An einer langen Grenze steht etwa an jeder zweiten Kreuzung mit dem Raster ein Turm, immer im Land seines Reichs,
     * zehn bis neunzehn Blöcke von der Grenze, mit der Tür ins Land – und nie dort, wo etwas anderes steht.
     */
    private static void towerSites(GameTestHelper helper) {
        Realm a = RealmsGameTests.pick(Realm.Seat.KEEP, r -> true);
        Realm b = RealmsGameTests.pick(Realm.Seat.FORTRESS, r -> true);
        RealmBorders.Owners owners = (x, z) -> x < 1000 ? a : b;
        List<String> problems = new ArrayList<>();
        int towers = 0;
        int crossings = 0;
        int sideA = 0;
        for (int j = -40; j <= 40; j++) {
            int chunkZ = j * RealmTowers.GRID / 16;
            for (int chunkX = 60; chunkX <= 64; chunkX++) {
                RealmTowers.Site site = RealmTowers.at(owners, 1234567L, chunkX, chunkZ, (x, z) -> false);
                if (chunkX == 62) {
                    crossings++;
                }
                if (site == null) {
                    continue;
                }
                towers++;
                if (site.realm() == a) {
                    sideA++;
                }
                int depth = Math.abs(site.x() - 1000);
                if (owners.at(site.x(), site.z()) != site.realm() || depth < 9 || depth > 20) {
                    problems.add("Turm bei " + site.x() + "/" + site.z() + " (" + site.realm().id() + ", " + depth + " Blöcke)");
                }
                Direction expected = site.realm() == a ? Direction.WEST : Direction.EAST;
                if (site.inward() != expected) {
                    problems.add("Tür bei " + site.x() + " zeigt " + site.inward() + " statt " + expected);
                }
            }
        }
        helper.assertTrue(problems.isEmpty(), problems.toString());
        helper.assertTrue(towers >= crossings / 4 && towers <= crossings * 3 / 4, towers + " Türme an " + crossings + " Kreuzungen");
        helper.assertTrue(sideA > 0 && sideA < towers, "alle Türme auf einer Seite: " + sideA + " von " + towers);
        // wo etwas anderes steht, kein Turm
        int blocked = 0;
        for (int j = -40; j <= 40; j++) {
            if (RealmTowers.at(owners, 1234567L, 62, j * RealmTowers.GRID / 16, (x, z) -> true) != null) {
                blocked++;
            }
        }
        helper.assertValueEqual(blocked, 0, "Türme trotz Sperre");
        helper.succeed();
    }

    /**
     * Wo ein Grenzstein der Reiche hin darf: auf Wiese zwischen Blumen und Gras (die Blume weicht), nicht auf einen Acker, nicht
     * zwischen Gebautes, nicht ins Wasser.
     */
    private static void spot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Realm a = RealmsGameTests.pick(Realm.Seat.KEEP, r -> true);
        Realm b = RealmsGameTests.pick(Realm.Seat.CASTLE, r -> true);
        BlockPos base = helper.absolutePos(new BlockPos(-5200, 0, -5200));
        load(level, base, 40);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base.getX(), base.getZ());
        // vier Felder nebeneinander: Wiese mit Blumen, ein Acker, zwischen Zaunpfählen, ein Teich
        BlockState[] flowers = {Blocks.POPPY.defaultBlockState(), Blocks.DANDELION.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState()};
        List<String> problems = new ArrayList<>();
        for (int field = 0; field < 4; field++) {
            BlockPos center = new BlockPos(base.getX() + field * 16, y, base.getZ());
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos ground = center.offset(dx, -1, dz);
                    level.setBlock(ground, field == 3 && Math.abs(dx) <= 1 && Math.abs(dz) <= 1 ? Blocks.WATER.defaultBlockState()
                            : Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(ground.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(ground.above(2), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos plant = center.offset(dx, 0, dz);
                    if (field == 0 && (dx + dz) % 2 == 0) {
                        level.setBlock(plant, flowers[Math.floorMod(dx * 3 + dz, flowers.length)], Block.UPDATE_ALL);
                    }
                    if (field == 1) {
                        level.setBlock(plant.below(), Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_ALL);
                        level.setBlock(plant, Blocks.WHEAT.defaultBlockState(), Block.UPDATE_ALL);
                    }
                    if (field == 2 && dx % 2 == 0 && dz % 2 == 0) {
                        level.setBlock(plant, Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
            // die Marke in der Mitte (im Feld der Zaunpfähle stößt jeder Platz ringsum an einen)
            RealmBorders.Mark mark = new RealmBorders.Mark(center.getX(), center.getZ(), Direction.NORTH, a, b);
            boolean placed = RealmBorders.placeMark(level, mark);
            boolean expected = field == 0;
            if (placed != expected) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ());
                problems.add("Feld " + field + (placed ? ": Stein gesetzt" : ": kein Stein") + " (Höhe " + top + " statt " + y + ", unten "
                        + level.getBlockState(center.below()) + ", Platz " + level.getBlockState(center) + ", Stelle "
                        + RealmBorders.spot(level, center.getX(), center.getZ()) + ", geladen " + level.hasChunk(center.getX() >> 4, center.getZ() >> 4)
                        + ", Siedlung " + TownLand.at(level, center) + ")");
            }
        }
        helper.assertTrue(problems.isEmpty(), problems.toString());
        helper.succeed();
    }

    /** Die Hülle: ein Viereck mit einem Stein innen, Fläche, Punkte innen und außen; weniger als drei Ecken ist kein Land. */
    private static void hull(GameTestHelper helper) {
        List<BlockPos> stones = List.of(new BlockPos(0, 64, 0), new BlockPos(100, 64, 0), new BlockPos(100, 64, 100), new BlockPos(0, 64, 100),
                new BlockPos(50, 64, 40));
        TownLand.Hull hull = TownLand.hullOf(stones);
        helper.assertTrue(hull != null && hull.size() == 4, "Hülle mit vier Ecken");
        helper.assertTrue(Math.abs(hull.area() - 10000.0) < 1.0, "Fläche " + hull.area());
        helper.assertTrue(hull.contains(50.5, 50.5) && hull.contains(1, 99) && hull.contains(99.9, 0.6), "Punkte innen");
        helper.assertTrue(!hull.contains(-1, 50) && !hull.contains(150, 50) && !hull.contains(50, 101.5), "Punkte außen");
        helper.assertTrue(TownLand.hullOf(List.of(new BlockPos(0, 0, 0), new BlockPos(10, 0, 10))) == null, "zwei Steine sind kein Land");
        helper.assertTrue(TownLand.hullOf(List.of(new BlockPos(0, 0, 0), new BlockPos(10, 0, 10), new BlockPos(20, 0, 20))) == null,
                "drei Steine in einer Reihe sind kein Land");
        TownLand.Hull triangle = TownLand.hullOf(List.of(new BlockPos(0, 0, 0), new BlockPos(60, 0, 0), new BlockPos(0, 0, 60)));
        helper.assertTrue(triangle != null && triangle.contains(10, 10) && !triangle.contains(40, 40), "Dreieck");
        helper.succeed();
    }

    // =====================================================================================
    // Der Grenzstein
    // =====================================================================================

    /**
     * Ein Grenzstein der Reiche: kennt beide Seiten, gibt beim Abbauen nichts her, und wer ihn bricht, liegt mit beiden Reichen im
     * Krieg (im Kreativmodus nicht); der Stein eines eigenen Landes kommt zurück.
     */
    private static void stone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Realm a = RealmsGameTests.pick(Realm.Seat.KEEP, r -> r.seed() % 3 == 1);
        Realm b = RealmsGameTests.pick(Realm.Seat.CASTLE, r -> r.seed() % 3 == 2);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        RealmBorders.set(level, pos, Direction.EAST, a.id(), b.id(), null);
        BlockState state = level.getBlockState(pos);
        helper.assertTrue(state.is(Borders.BORDER_STONE.get()) && state.getValue(BorderStoneBlock.FACING) == Direction.EAST, "Stein gesetzt");
        if (!(level.getBlockEntity(pos) instanceof BorderStoneBlockEntity stone)) {
            throw helper.assertionException("kein Grenzstein");
        }
        helper.assertTrue(stone.betweenRealms() && stone.front().equals(a.id()) && stone.back().equals(b.id()), "Seiten des Steins");
        helper.assertTrue(Block.getDrops(state, level, pos, stone).isEmpty(), "ein Grenzstein der Reiche gibt etwas her");
        ServerPlayer creative = helper.makeMockServerPlayerInLevel();
        RealmBorders.desecrate(level, creative, stone);
        RealmState realms = RealmState.of(level);
        helper.assertTrue(!realms.atWar(a, creative.getUUID()) && !realms.atWar(b, creative.getUUID()), "Krieg im Kreativmodus");
        ServerPlayer player = MageGameTests.survivalPlayer(helper);
        RealmBorders.describe(level, player, pos);
        RealmBorders.desecrate(level, player, stone);
        helper.assertTrue(realms.atWar(a, player.getUUID()) && realms.atWar(b, player.getUUID()), "Grenzfrevel ohne Krieg");
        realms.makePeace(a, player.getUUID());
        realms.makePeace(b, player.getUUID());
        // der Stein eines eigenen Landes
        BlockPos own = pos.offset(2, 0, 0);
        RealmBorders.set(level, own, Direction.WEST, BorderStoneBlockEntity.townSide(player.getUUID()), a.id(), player.getUUID());
        List<ItemStack> drops = Block.getDrops(level.getBlockState(own), level, own, level.getBlockEntity(own));
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(Borders.BORDER_STONE.get().asItem()), "eigener Stein kommt nicht zurück: " + drops);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(own, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.succeed();
    }

    // =====================================================================================
    // Das eigene Land
    // =====================================================================================

    /** Wo zuletzt ein Stein gesetzt wurde (von {@link #set}). */
    private static BlockPos last = BlockPos.ZERO;

    /** Ein Spieler setzt einen Grenzstein, als hätte er ihn aus der Hand gesetzt. Gibt zurück, ob er stehen bleibt. */
    private static boolean set(ServerLevel level, ServerPlayer player, BlockPos pos) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        BlockPos at = new BlockPos(pos.getX(), y, pos.getZ());
        last = at;
        level.setBlock(at, Borders.BORDER_STONE.get().defaultBlockState(), Block.UPDATE_ALL);
        TownLand.place(player, level, at, new ItemStack(Borders.BORDER_STONE.get()));
        return level.getBlockState(at).is(Borders.BORDER_STONE.get());
    }

    private static void load(ServerLevel level, BlockPos center, int radius) {
        for (int cx = (center.getX() - radius) >> 4; cx <= (center.getX() + radius) >> 4; cx++) {
            for (int cz = (center.getZ() - radius) >> 4; cz <= (center.getZ() + radius) >> 4; cz++) {
                level.getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
    }

    /**
     * Das Land einer Siedlung: Ohne Siedlung kein Land; zu weit vom Banner nicht; ab drei Steinen ist die Hülle Land der Siedlung (die
     * Steine schauen ins Land, hinten das Reich); fällt ein Stein, schrumpft es; und wer fremdes Land absteckt, wird erst gewarnt und
     * liegt dann im Krieg.
     */
    private static void land(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer stranger = MageGameTests.survivalPlayer(helper);
        BlockPos far = helper.absolutePos(new BlockPos(5200, 0, 5200));
        load(level, far, 100);
        helper.assertTrue(!set(level, stranger, far.offset(10, 0, 0)), "Grenzstein ohne Siedlung");

        ServerPlayer owner = MageGameTests.survivalPlayer(helper);
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, far.getX(), far.getZ());
        BlockPos banner = new BlockPos(far.getX(), ground, far.getZ());
        Town town = TownGameTests.found(helper, owner, banner.subtract(helper.absolutePos(BlockPos.ZERO)));
        Realm realm = RealmMap.owner(level, banner);
        RealmState realms = RealmState.of(level);
        realms.declareWar(realm, owner.getUUID());
        List<String> problems = new ArrayList<>();
        // zu weit vom Banner (ein Lager reicht 80 Blöcke)
        if (set(level, owner, banner.offset(95, 0, 0))) {
            problems.add("Stein in 95 Blöcken angenommen");
        }
        boolean first = set(level, owner, banner.offset(60, 0, 0));
        BlockPos east = last;
        boolean[] placed = {first, set(level, owner, banner.offset(0, 0, 60)), set(level, owner, banner.offset(-55, 0, -40))};
        for (int i = 0; i < placed.length; i++) {
            if (!placed[i]) {
                problems.add("Stein " + i + " abgelehnt");
            }
        }
        helper.assertTrue(problems.isEmpty(), problems.toString());
        helper.assertValueEqual(TownLand.stones(level.getServer(), town.id()).size(), 3, "Steine im Land");
        BlockPos inside = banner.offset(40, 0, 12);
        BlockPos outside = banner.offset(70, 0, 70);
        helper.assertTrue(TownLand.at(level, inside) == town, "innen nicht Land der Siedlung");
        helper.assertTrue(TownLand.at(level, outside) == null, "außen Land der Siedlung");
        if (!(level.getBlockEntity(east) instanceof BorderStoneBlockEntity stone)) {
            throw helper.assertionException("kein Stein bei " + east);
        }
        helper.assertTrue(level.getBlockState(east).getValue(BorderStoneBlock.FACING) == Direction.WEST, "Stein schaut nicht ins Land");
        helper.assertTrue(stone.front().equals(BorderStoneBlockEntity.townSide(town.id())) && stone.back().equals(realm.id())
                && town.id().equals(stone.town()), "Seiten: " + stone.front() + " / " + stone.back());
        // ein Stein fällt: nur noch zwei – das Land ist wieder nur die Siedlung
        level.setBlock(east, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertValueEqual(TownLand.stones(level.getServer(), town.id()).size(), 2, "Steine nach dem Abbau");
        helper.assertTrue(TownLand.at(level, inside) == null, "Land ohne drei Steine");
        helper.assertTrue(TownLand.at(level, banner.offset(5, 0, 5)) == town, "die Siedlung selbst ist kein Land mehr");
        realms.makePeace(realm, owner.getUUID());

        // Landnahme: erst gewarnt (der Stein kommt zurück), beim zweiten Mal angenommen – und Krieg
        ServerPlayer settler = MageGameTests.survivalPlayer(helper);
        BlockPos other = far.offset(-400, 0, 0);
        load(level, other, 100);
        int ground2 = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, other.getX(), other.getZ());
        BlockPos banner2 = new BlockPos(other.getX(), ground2, other.getZ());
        TownGameTests.found(helper, settler, banner2.subtract(helper.absolutePos(BlockPos.ZERO)));
        Realm realm2 = RealmMap.owner(level, banner2);
        helper.assertTrue(!realms.atWar(realm2, settler.getUUID()), "schon im Krieg");
        helper.assertTrue(!set(level, settler, banner2.offset(50, 0, 0)), "Landnahme ohne Warnung");
        helper.assertTrue(!realms.atWar(realm2, settler.getUUID()), "Krieg schon nach der Warnung");
        helper.assertTrue(set(level, settler, banner2.offset(50, 0, 0)), "Landnahme beim zweiten Mal abgelehnt");
        helper.assertTrue(realms.atWar(realm2, settler.getUUID()), "Landnahme ohne Krieg");
        realms.makePeace(realm2, settler.getUUID());
        helper.succeed();
    }

    // =====================================================================================
    // Der Wachturm
    // =====================================================================================

    /** Einen Wachturm bauen (beide Entwürfe, verschiedene Drehungen) und prüfen; die Turmwache läutet und schickt eine Streife. */
    private static void tower(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        Rotation[] rotations = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};
        RealmWarriorEntity alarmed = null;
        RealmTowerPiece alarmedPiece = null;
        for (int i = 0; i < 4; i++) {
            BlockPos base = helper.absolutePos(new BlockPos(-5200 - i * 64, 0, 5200));
            load(level, base, 24);
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base.getX(), base.getZ());
            BlockPos center = new BlockPos(base.getX(), ground, base.getZ());
            Realm realm = RealmMap.owner(level, center);
            var design = RealmTowerPiece.Design.values()[i % 2];
            long seed = 0x5EEDL + i * 977L;
            RealmTowerPiece piece = new RealmTowerPiece(realm, center, rotations[i], seed, CastleStyle.Climate.TEMPERATE, design);
            BoundingBox box = piece.getBoundingBox();
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    BoundingBox chunkBox = new BoundingBox(cx << 4, level.getMinY(), cz << 4, (cx << 4) + 15, level.getMaxY(), (cz << 4) + 15);
                    piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(1), chunkBox,
                            new ChunkPos(cx, cz), center);
                }
            }
            List<RealmWarriorEntity> watch = level.getEntitiesOfClass(RealmWarriorEntity.class, AABB.of(box), w -> w.watch() != null);
            String name = design + " " + rotations[i];
            if (watch.size() != 1) {
                problems.add(name + ": " + watch.size() + " Turmwachen");
                continue;
            }
            RealmWarriorEntity watchman = watch.get(0);
            BlockPos feet = watchman.blockPosition();
            if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                    || level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty()
                    || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) {
                problems.add(name + ": die Turmwache steht nicht frei auf der Plattform (" + level.getBlockState(feet) + ")");
            }
            if (feet.getY() < center.getY() + 10) {
                problems.add(name + ": die Turmwache steht nur " + (feet.getY() - center.getY()) + " hoch");
            }
            if (!(level.getBlockState(watchman.watch()).getBlock() instanceof BellBlock)) {
                problems.add(name + ": keine Glocke bei " + watchman.watch());
            }
            if (watchman.role() != WarriorRole.ARCHER || watchman.realm() != realm) {
                problems.add(name + ": Turmwache " + watchman.role() + " von " + watchman.realm().id());
            }
            int chests = 0;
            int banners = 0;
            int doors = 0;
            int ladders = 0;
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), center.getY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                BlockState state = level.getBlockState(pos);
                if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                    chests++;
                    if (chest.getLootTable() == null || !chest.getLootTable().equals(ModLootTables.REALM_WATCHTOWER)) {
                        problems.add(name + ": Truhe ohne Beute der Wachstube");
                    }
                }
                if (state.getBlock() instanceof WallBannerBlock) {
                    banners++;
                }
                if (state.is(net.minecraft.tags.BlockTags.DOORS)) {
                    doors++;
                }
                if (state.is(Blocks.LADDER)) {
                    ladders++;
                }
            }
            if (chests != 1 || banners < 2 || doors != 2 || ladders < 8) {
                problems.add(name + ": " + chests + " Truhen, " + banners + " Banner, " + doors + " Türhälften, " + ladders + " Leitersprossen");
            }
            if (alarmed == null) {
                alarmed = watchman;
                alarmedPiece = piece;
            } else {
                watchman.discard();
            }
        }
        helper.assertTrue(problems.isEmpty(), problems.toString());
        if (alarmed == null || alarmedPiece == null) {
            throw helper.assertionException("keine Turmwache");
        }
        // die Turmwache: wer in Frieden kommt, ist kein Feind; im Krieg schon – sie läutet, und die Streife zieht aus
        ServerPlayer player = MageGameTests.survivalPlayer(helper);
        // die Testhilfe gibt jedem Spieler die Fähigkeiten des Kreativmodus (unverwundbar: kein Ziel) – hier nicht
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.getAbilities().invulnerable = false;
        player.getAbilities().instabuild = false;
        // nah genug, dass jeder Krieger der Streife ihn sieht (sie jagen bis 28 Blöcke weit)
        BlockPos near = alarmedPiece.center().offset(0, 0, 16);
        player.snapTo(near.getX() + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, near.getX(), near.getZ()), near.getZ() + 0.5);
        Realm realm = alarmed.realm();
        RealmState realms = RealmState.of(level);
        helper.assertTrue(!alarmed.isIntruder(player), "Feind ohne Krieg");
        realms.declareWar(realm, player.getUUID());
        helper.assertTrue(alarmed.isIntruder(player), "kein Feind trotz Krieg");
        alarmed.setTarget(player);
        AABB area = AABB.of(alarmedPiece.getBoundingBox()).inflate(12.0);
        List<RealmWarriorEntity> patrol = level.getEntitiesOfClass(RealmWarriorEntity.class, area, RealmWarriorEntity::onPatrol);
        helper.assertValueEqual(patrol.size(), RealmTowers.patrol(realm).size(), "Krieger auf Streife (Ziel " + alarmed.getTarget()
                + ", Alarm " + alarmed.alarmAt() + " / " + level.getGameTime() + ", " + level.getDifficulty() + ", angreifbar "
                + alarmed.canAttack(player) + ", Wache bei " + alarmed.blockPosition() + ", Turm " + alarmed.castle() + ")");
        helper.assertTrue(patrol.stream().allMatch(w -> w.realm() == realm && RealmWarriorEntity.PATROL.equals(w.raid()) && w.isIntruder(player)),
                "Streife jagt nicht");
        helper.assertTrue(alarmed.alarmAt() == level.getGameTime(), "kein Alarm vermerkt");
        // gleich noch einmal: kein zweiter Alarm, keine zweite Streife
        alarmed.setTarget(null);
        alarmed.setTarget(player);
        helper.assertValueEqual(level.getEntitiesOfClass(RealmWarriorEntity.class, area, RealmWarriorEntity::onPatrol).size(), patrol.size(),
                "zweite Streife gleich nach der ersten");
        realms.makePeace(realm, player.getUUID());
        for (RealmWarriorEntity warrior : level.getEntitiesOfClass(RealmWarriorEntity.class, area)) {
            warrior.discard();
        }
        helper.succeed();
    }

    // =====================================================================================
    // Wachen im eigenen Land
    // =====================================================================================

    /** Eine Wache im Land der Siedlung greift einen Krieger an: Die Siedlung wird gewarnt, die Glocke daneben läutet. */
    private static void watch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos base = helper.absolutePos(new BlockPos(5200, 0, -5200));
        load(level, base, 40);
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base.getX(), base.getZ());
        BlockPos banner = new BlockPos(base.getX(), ground, base.getZ());
        Town town = TownGameTests.found(helper, owner, banner.subtract(helper.absolutePos(BlockPos.ZERO)));
        BlockPos post = banner.offset(8, 0, 0);
        BlockPos bell = post.offset(1, 2, 0);
        level.setBlock(bell.above(), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.CEILING),
                Block.UPDATE_ALL);
        SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.ARCHER).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        RealmWarriorEntity warrior = ModEntities.REALM_WARRIORS.get(WarriorRole.FOOTMAN).get().create(level, EntitySpawnReason.EVENT);
        if (soldier == null || warrior == null) {
            throw helper.assertionException("Wesen nicht erzeugt");
        }
        soldier.snapTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        soldier.setOwner(owner);
        soldier.setMode(SoldierEntity.MODE_HOLD, post);
        level.addFreshEntity(soldier);
        warrior.snapTo(post.getX() + 12.5, post.getY(), post.getZ() + 0.5);
        warrior.setRealm(Realm.RABENSTEIN);
        level.addFreshEntity(warrior);
        helper.assertTrue(LandWatch.intruder(warrior) && !LandWatch.intruder(owner), "Eindringlinge");
        soldier.setTarget(warrior);
        helper.assertValueEqual(LandWatch.lastReport(town.id()), level.getGameTime(), "keine Meldung der Wache");
        helper.assertTrue(level.getBlockEntity(bell) instanceof BellBlockEntity entity && entity.shaking, "die Glocke läutet nicht");
        soldier.discard();
        warrior.discard();
        helper.succeed();
    }
}
