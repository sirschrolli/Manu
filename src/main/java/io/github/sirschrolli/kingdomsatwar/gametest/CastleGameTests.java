package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.BattlementBlock;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.CastleGrid;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownTier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Burgbausteine (seit 3.2.0): das Raster (Türme auf die Kreuzungen, Mauern und Tore auf die Kanten, die Innenseite
 * zum Banner), und ein ganzer Mauerring, Stück für Stück aufgestellt wie mit dem Burgplan: alle auf einer Höhe, Bausteine
 * berühren einander, andere Bauten nicht; der Wehrgang läuft durch alle Türme rundum, das Tor lässt hinein, die Zinnen zeigen
 * nach außen.
 */
final class CastleGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GRID =
            ModGameTests.TEST_FUNCTIONS.register("castle_grid", () -> CastleGameTests::grid);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RING =
            ModGameTests.TEST_FUNCTIONS.register("castle_ring", () -> CastleGameTests::ring);

    /** Die Bausteine des Burgplans (Entwürfe). */
    private static final int SQUARE = 0;
    private static final int ROUND = 1;
    private static final int WALL = 2;
    private static final int STAIRS = 3;
    private static final int GATE = 4;

    private CastleGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        event.registerTest(GRID.getId(), new FunctionGameTestInstance(GRID.key(),
                new TestData<>(environment, Level.OVERWORLD, TOWN, 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        // der Ring gründet eine Siedlung: eigene Umgebung, damit keine andere Siedlung dazwischenkommt
        Holder<TestEnvironmentDefinition<?>> own = event.registerEnvironment(KingdomsAtWar.id("castle_ring"));
        event.registerTest(RING.getId(), new FunctionGameTestInstance(RING.key(),
                new TestData<>(own, Level.OVERWORLD, TOWN, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Das Raster
    // =====================================================================================

    private static void grid(GameTestHelper helper) {
        int p = CastleGrid.PITCH;
        BlockPos a = new BlockPos(100, 64, -50);
        List<String> problems = new ArrayList<>();
        // Türme: auf die nächste Kreuzung, die Tür zum Banner (Ecktürme: ihre Pforte nach draußen, nach Norden oder Süden)
        expect(problems, "Turm Nordost", CastleGrid.snap(SQUARE, a.offset(p - 3, 0, -p - 2), a, null, 0, 0), a.offset(p, 0, -p), Rotation.NONE);
        expect(problems, "Turm Süd", CastleGrid.snap(ROUND, a.offset(4, 0, p + 5), a, null, 0, 0), a.offset(0, 0, p), Rotation.NONE);
        expect(problems, "Turm West", CastleGrid.snap(ROUND, a.offset(-2 * p + 6, 0, 3), a, null, 0, 0), a.offset(-2 * p, 0, 0),
                Rotation.CLOCKWISE_90);
        // Mauern: auf die nächste Kante, die Innenseite (vorn) zum Banner
        expect(problems, "Mauer Nord", CastleGrid.snap(WALL, a.offset(p / 2 - 3, 0, -p + 2), a, null, 0, 0), a.offset(p / 2, 0, -p),
                Rotation.CLOCKWISE_180);
        expect(problems, "Mauer Süd", CastleGrid.snap(STAIRS, a.offset(-p / 2 + 4, 0, p - 3), a, null, 0, 0), a.offset(-p / 2, 0, p),
                Rotation.NONE);
        expect(problems, "Mauer Ost", CastleGrid.snap(GATE, a.offset(p - 2, 0, p / 2 + 3), a, null, 0, 0), a.offset(p, 0, p / 2),
                Rotation.COUNTERCLOCKWISE_90);
        expect(problems, "Mauer West", CastleGrid.snap(WALL, a.offset(-p + 1, 0, -p / 2 - 2), a, null, 0, 0), a.offset(-p, 0, -p / 2),
                Rotation.CLOCKWISE_90);
        // die Höhe der Burg gilt für alle Bausteine
        expect(problems, "Höhe", CastleGrid.snap(WALL, a.offset(p / 2, 9, -p), a, 64, 0, 0), a.offset(p / 2, 0, -p), Rotation.CLOCKWISE_180);
        // auf der Linie durch das Banner entscheidet, wer zuschaut
        expect(problems, "Mauer auf der Mittellinie", CastleGrid.snap(WALL, a.offset(p / 2, 0, 1), a, null, a.getX() + p / 2.0, a.getZ() - 20.0),
                a.offset(p / 2, 0, 0), Rotation.NONE);
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    private static void expect(List<String> problems, String what, CastleGrid.Spot spot, BlockPos origin, Rotation rotation) {
        if (!spot.origin().equals(origin) || spot.rotation() != rotation) {
            problems.add(what + ": " + spot.origin() + " " + spot.rotation() + " statt " + origin + " " + rotation);
        }
    }

    // =====================================================================================
    // Ein ganzer Mauerring
    // =====================================================================================

    /** Ein Baustein des Rings: Entwurf und Stelle (vom Banner aus, in Vielfachen des halben Rasters). */
    private record Piece(int design, int hx, int hz) {}

    private static void ring(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        TownGameTests.clearTowns(server);
        int p = CastleGrid.PITCH;
        int h = p / 2;
        BlockPos rel = new BlockPos(24, 60, 24);
        BlockPos o = helper.absolutePos(rel);
        BoundingBox all = BoundingBox.fromCorners(o.offset(-p - 12, -6, -p - 12), o.offset(p + 12, 26, p + 12));
        DeepLairGameTests.clearBox(level, all);
        for (int x = all.minX(); x <= all.maxX(); x++) {
            for (int z = all.minZ(); z <= all.maxZ(); z++) {
                for (int y = o.getY() - 4; y <= o.getY() - 1; y++) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), 2 | 16);
                }
            }
        }
        ServerPlayer owner = TownGameTests.player(helper, rel.offset(3, 0, 4));
        List<String> problems = new ArrayList<>();
        try {
            Town town = TownGameTests.found(helper, owner, rel);
            for (int i = 0; i < TownTier.VILLAGE.residents(); i++) {
                helper.assertTrue(TownManager.spawnCitizen(level, town, Profession.BUILDER) != null, "Bürger Nr. " + (i + 1));
            }
            helper.assertTrue(town.tier().ordinal() >= TownTier.VILLAGE.ordinal(), "Stufe " + town.tier());
            Coins.give(owner, 9000);
            // acht Türme (Ecken und Mitten), sechs Mauern, eine mit Treppe, ein Torhaus im Süden
            Piece[] ring = {
                    new Piece(SQUARE, -2, -2), new Piece(ROUND, 0, -2), new Piece(SQUARE, 2, -2), new Piece(ROUND, 2, 0),
                    new Piece(SQUARE, 2, 2), new Piece(ROUND, 0, 2), new Piece(SQUARE, -2, 2), new Piece(ROUND, -2, 0),
                    new Piece(STAIRS, -1, -2), new Piece(WALL, 1, -2), new Piece(WALL, 2, -1), new Piece(WALL, 2, 1),
                    new Piece(GATE, 1, 2), new Piece(WALL, -1, 2), new Piece(WALL, -2, 1), new Piece(WALL, -2, -1)};
            List<Town.Building> placed = new ArrayList<>();
            for (int k = 0; k < ring.length; k++) {
                Piece piece = ring[k];
                BlockPos spot = o.offset(piece.hx() * h, 0, piece.hz() * h);
                // daneben geklickt (eine Wand des Plans weiter innen), einmal auch höher – der Plan rastet ein
                BlockPos click = spot.offset(-Integer.signum(piece.hx()) * 2, k == 5 ? 3 : 0, -Integer.signum(piece.hz()) * 2);
                TownManager.PlaceResult result = TownManager.placeProject(owner, BuildingType.CASTLE, piece.design(), click, Rotation.NONE);
                if (result != TownManager.PlaceResult.PLACED) {
                    problems.add("Baustein " + k + " (" + piece + "): " + result);
                    continue;
                }
                Town.Project project = town.projects().getLast();
                if (!project.origin.equals(spot)) {
                    problems.add("Baustein " + k + " (" + piece + ") bei " + helper.relativePos(project.origin) + " statt " + helper.relativePos(spot));
                }
                // gleich fertig bauen (die Baustelle aufheben – der Preis kommt zurück – und den Bau sofort aufstellen)
                TownManager.cancelProject(owner, town, town.projects().size() - 1);
                TownManager.buildInstantly(level, town, BuildingType.CASTLE, piece.design(), project.origin, project.rotation);
                placed.add(new Town.Building(BuildingType.CASTLE, project.origin, project.rotation, piece.design()));
            }
            // was nicht geht: ein Haus an die Mauer, ein zweiter Turm auf denselben Platz, eine Mauer weit draußen
            helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.HOUSE, 0, o.offset(-h, 0, -p + 3), Rotation.NONE),
                    TownManager.PlaceResult.OVERLAP, "Haus an der Mauer");
            helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.CASTLE, SQUARE, o.offset(p - 1, 0, p + 1), Rotation.NONE),
                    TownManager.PlaceResult.OVERLAP, "Zweiter Turm am selben Platz");
            // (geklickt noch im Gebiet, aber die nächste Kante liegt schon jenseits des Rands)
            helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.CASTLE, WALL, o.offset(2 * p + 6, 0, 0), Rotation.NONE),
                    TownManager.PlaceResult.OUTSIDE, "Mauer jenseits des Rands");
            // die Zinnen zeigen nach außen, die Brüstung nach innen
            for (Town.Building b : placed) {
                if (CastleGrid.tower(b.design())) {
                    continue;
                }
                BlockPos out = Blueprint.world(b.origin(), b.rotation(), new BlockPos(b.design() == GATE ? 6 : 0, 7, 1));
                BlockPos in = Blueprint.world(b.origin(), b.rotation(), new BlockPos(b.design() == GATE ? 6 : 0, 7, -2));
                if (!(level.getBlockState(out).getBlock() instanceof BattlementBlock) || out.distSqr(o) <= in.distSqr(o)) {
                    problems.add("Zinnen nicht außen bei " + helper.relativePos(out));
                }
            }
            // zu Fuß: von der Treppe auf den Wehrgang und rundum durch alle Türme, hinauf auf jeden Turm, in die Torstube
            BoundingBox castle = BoundingBox.fromCorners(o.offset(-p - 8, -1, -p - 8), o.offset(p + 8, 22, p + 8));
            Town.Building stairs = placed.stream().filter(b -> b.design() == STAIRS).findFirst().orElseThrow();
            BlockPos foot = Blueprint.world(stairs.origin(), stairs.rotation(), STAIRS_FOOT);
            WalkCheck walk = new WalkCheck(level, castle).walkFrom(foot.getX(), foot.getZ(), foot.getY());
            for (Town.Building b : placed) {
                List<BlockPos> spots = CastleGrid.tower(b.design()) ? List.of(new BlockPos(0, 7, 0), new BlockPos(0, 13, 0))
                        : b.design() == GATE ? List.of(new BlockPos(-6, 7, -1), new BlockPos(6, 7, 0), new BlockPos(0, 7, 0))
                        : List.of(new BlockPos(-7, 7, -1), new BlockPos(7, 7, 0));
                for (BlockPos local : spots) {
                    BlockPos at = Blueprint.world(b.origin(), b.rotation(), local);
                    if (!walk.reachesSpot(at)) {
                        problems.add("nicht erreicht: " + b.design() + " bei " + helper.relativePos(at));
                    }
                }
            }
            // durch das Tor von draußen in den Hof
            Town.Building gate = placed.stream().filter(b -> b.design() == GATE).findFirst().orElseThrow();
            BlockPos outside = Blueprint.world(gate.origin(), gate.rotation(), new BlockPos(0, 0, 6));
            BlockPos yard = Blueprint.world(gate.origin(), gate.rotation(), new BlockPos(0, 0, -6));
            WalkCheck through = new WalkCheck(level, castle).walkFrom(outside.getX(), outside.getZ(), outside.getY());
            if (!through.reachesSpot(yard)) {
                problems.add("durch das Tor kommt man nicht in den Hof (" + through.explain() + ")");
            }
            KingdomsAtWar.LOGGER.info("[Test] Burgring: {} Bausteine, Wehrgang {}", placed.size(), walk.explain());
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            helper.succeed();
        } finally {
            TownGameTests.clearTowns(server);
            TownGameTests.leave(helper, owner);
            DeepLairGameTests.clearBox(level, all);
        }
    }

    /** Wo man vor der Treppe der Mauer steht (lokal). */
    private static final BlockPos STAIRS_FOOT = new BlockPos(-7, 0, -3);
}
