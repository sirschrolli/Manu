package io.github.sirschrolli.kingdomsatwar.economy.town;

import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.barrel;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.beam;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.bracketLantern;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.facing;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.fieldstone;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.flowerBox;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.frame;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.pane;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.planks;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.s;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.seat;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.step;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.stone;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.wallBanner;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.waterCauldron;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.window;
import static io.github.sirschrolli.kingdomsatwar.economy.town.CountryHouses.plinth;

import io.github.sirschrolli.kingdomsatwar.economy.town.PlanBuilder.RoofShape;
import io.github.sirschrolli.kingdomsatwar.economy.town.PlanBuilder.Trim;
import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Bürgerhäuser und Gasthäuser seit 1.0 Beta 17: Laubengang, Eckturm, drei Geschosse unter Schiefer, eine Schenke mit Weinlaube. Wie bei
 * {@link Blueprints}: vorn ist −z, y = 0 ist der Fußboden eine Lage über dem Gelände.
 */
final class StatelyHouses {
    private StatelyHouses() {}

    /** Ein Rahmen aus Balken auf Höhe y um das Rechteck (die sichtbare Balkenlage eines Obergeschosses). */
    private static void beams(PlanBuilder b, int x0, int z0, int x1, int z1, int y) {
        b.fill(x0, y, z0, x1, y, z0, beam(Direction.Axis.X)).fill(x0, y, z1, x1, y, z1, beam(Direction.Axis.X));
        b.fill(x0, y, z0 + 1, x0, y, z1 - 1, beam(Direction.Axis.Z)).fill(x1, y, z0 + 1, x1, y, z1 - 1, beam(Direction.Axis.Z));
    }

    // =====================================================================================
    // Dieselben Häuser in anderen Farben, spiegelverkehrt
    // =====================================================================================

    /** Das Haus mit Laubengang unter Schiefer, die Gefache ockerfarben verputzt. */
    static void arcadeSlate(PlanBuilder b) {
        Paint.variant(StatelyHouses::arcade, true, new Paint().set(ModBlocks.RED_ROOF_TILES, ModBlocks.DARK_SLATE_SHINGLES)
                .plaster(ModBlocks.CLAY_PLASTER).shutters().swap(Blocks.BED.red(), Blocks.BED.orange()).swap(Blocks.BED.blue(), Blocks.BED.cyan())
                .swap(Blocks.CARPET.red(), Blocks.CARPET.orange()).swap(Blocks.WALL_BANNER.blue(), Blocks.WALL_BANNER.red())).accept(b);
    }

    /** Das Haus mit Eckturm unter roten Ziegeln, unten Feldstein. */
    static void cornerTurretRed(PlanBuilder b) {
        Paint.variant(StatelyHouses::cornerTurret, true, new Paint().set(ModBlocks.BROWN_ROOF_TILES, ModBlocks.RED_ROOF_TILES).bricksToStone().swap(Blocks.BED.green(), Blocks.BED.red())
                .swap(Blocks.CARPET.green(), Blocks.CARPET.red())).accept(b);
    }

    /** Das hohe Haus unter braunen Ziegeln, unten heller Kalkstein, mit grünen Läden. */
    static void tallHouseBrown(PlanBuilder b) {
        Paint.variant(StatelyHouses::tallHouse, true, new Paint().set(ModBlocks.DARK_SLATE_SHINGLES, ModBlocks.BROWN_ROOF_TILES).spruceToDark()
                .weatheredToLime().shutters().swap(Blocks.BED.purple(), Blocks.BED.lime()).swap(Blocks.CARPET.purple(), Blocks.CARPET.lime())).accept(b);
    }

    /** Die Schenke mit Weinlaube unter Schiefer, die Gefache ockerfarben. */
    static void vineTavernSlate(PlanBuilder b) {
        Paint.variant(StatelyHouses::vineTavern, true, new Paint().set(ModBlocks.RED_ROOF_TILES, ModBlocks.DARK_SLATE_SHINGLES)
                .plaster(ModBlocks.CLAY_PLASTER).shutters().swap(Blocks.BED.red(), Blocks.BED.green()).swap(Blocks.CARPET.red(), Blocks.CARPET.green()))
                .accept(b);
    }

    // =====================================================================================
    // Bürgerhaus mit Laubengang
    // =====================================================================================

    /**
     * Haus mit Laubengang (4 Betten): Das Fachwerk des Obergeschosses ruht vorn auf drei steinernen Säulen; darunter liegt trocken ein Gang mit
     * Bank, Kübeln und Laternen, dahinter die Haustür. Rotes Dach mit dunkler Kante und Gauben zu beiden Seiten. Unten Küche und Tafel, die
     * Treppe steigt an der linken Wand zu den vier Betten hinauf.
     */
    static void arcade(PlanBuilder b) {
        BuildingSet roof = ModBlocks.RED_ROOF_TILES;
        Trim trim = new Trim(Blocks.DARK_OAK_STAIRS, s(Blocks.DARK_OAK_PLANKS), roof.slab().get(), 1);
        Block shutter = ModBlocks.GREEN_SHUTTERS.get();
        Facade f = new Facade(b).shutters(shutter);
        b.footing(-4, -4, 4, 4, fieldstone());
        plinth(b, -4, -4, 4, 4, Ornaments.FIELD);
        for (int x = -4; x <= 4; x++) {
            b.set(x, 0, -4, Ornaments.PAVING.at(x, 0, -4));
            b.set(x, 0, -3, Ornaments.PAVING.at(x, 0, -3));
        }
        b.fill(-3, 0, -1, 3, 0, 3, planks());
        // Erdgeschoss: heller Kalkstein hinter dem Gang
        f.front(-2, -4, 4, "LLLLLLLLL", "SLoLSLLoS", "SLoLL_LoS", "SLLLL_LLS");
        f.back(4, -4, 4, "LLLLLLLLL", "SLoLLLLLS", "SLoLLLLLS", "SLLLLLLLS");
        f.left(-4, -2, 4, "LLLLLLL", "SLLLLoS", "SLLLLoS", "SLLLLLS");
        f.right(4, -2, 4, "LLLLLLL", "SLoLoLS", "SLoLoLS", "SLLLLLS");
        b.air(-3, 1, -1, 3, 4, 3);
        // die Säulen mit Bögen
        b.fill(-4, 4, -4, 4, 4, -4, stone());
        b.set(-4, 4, -3, stone());
        b.set(4, 4, -3, stone());
        for (int x : new int[] {-4, 0, 4}) {
            b.fill(x, 1, -4, x, 3, -4, s(ModBlocks.STONE_PILLAR.get()));
        }
        Block arch = ModBlocks.MEDIEVAL_STONE.stairs().get();
        for (int c : new int[] {-2, 2}) {
            b.set(c - 1, 4, -4, PlanBuilder.stairs(arch, Direction.WEST, Half.TOP));
            b.set(c, 4, -4, s(Blocks.AIR));
            b.set(c + 1, 4, -4, PlanBuilder.stairs(arch, Direction.EAST, Half.TOP));
        }
        // Obergeschoss: Balkenlage, Fachwerk
        b.fill(-4, 5, -4, 4, 5, 4, planks());
        beams(b, -4, -4, 4, 4, 5);
        f.front(-4, -4, 9, "|=======|", "|/o|o|o/|", "|fo|o|of|", "|xf|x|fx|");
        f.back(4, -4, 9, "|=======|", "|/of|fo/|", "|fof|fof|", "|xff|ffx|");
        f.left(-4, -4, 9, "|=======|", "|/of|fo/|", "|fof|fof|", "|xff|ffx|").right(4, -4, 9, "|=======|", "|/of|fo/|", "|fof|fof|", "|xff|ffx|");
        b.air(-3, 6, -3, 3, 9, 3);
        b.roof(RoofShape.GABLE_Z, -4, -4, 4, 4, 10, roof, frame(), trim);
        b.dormer(Direction.WEST, 0, 1, -4, 4, 12, roof, frame(), pane(), Ornaments.small(trim));
        b.dormer(Direction.EAST, 0, 1, 4, 4, 12, roof, frame(), pane(), Ornaments.small(trim));
        int top = b.roofs();
        b.fill(-3, 10, -4, 3, 10, -4, beam(Direction.Axis.X));
        b.fill(0, 11, -4, 0, 12, -4, pane());
        b.fill(0, 11, 4, 0, 12, 4, pane());
        window(b, -2, 7, -4, 2, Direction.NORTH, Direction.EAST, shutter);
        window(b, 2, 7, -4, 2, Direction.NORTH, Direction.EAST, shutter);
        flowerBox(b, -2, 6, -4, 1, Direction.EAST, Direction.NORTH, ModBlocks.GARDEN_ROSE.get());
        flowerBox(b, 2, 6, -4, 1, Direction.EAST, Direction.NORTH, Blocks.OXEYE_DAISY);
        window(b, -2, 2, 4, 2, Direction.SOUTH, Direction.EAST, shutter);
        // Haustür im Gang, Bank, Kübel, Laternen
        b.door(1, 1, -2, Blocks.DARK_OAK_DOOR, Direction.SOUTH);
        b.set(-3, 1, -3, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.set(-2, 1, -3, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.set(3, 1, -3, barrel(Direction.UP));
        b.set(3, 2, -3, s(Blocks.POTTED_AZALEA));
        b.hangingLantern(-2, 4, -3, Blocks.LANTERN);
        b.hangingLantern(2, 4, -3, Blocks.LANTERN);
        b.set(0, 4, -5, wallBanner(Blocks.WALL_BANNER.blue(), Direction.NORTH));
        for (int x : new int[] {-3, -2, -1, 1, 2, 3}) {
            step(b, x, -5, Direction.SOUTH, ModBlocks.MEDIEVAL_STONE.stairs().get());
        }
        // Kamin in der Rückwand
        Ornaments.breast(b, Direction.SOUTH, 2, 4, 0, 3, top + 1, Ornaments.BRICK, Blocks.BRICK_STAIRS);
        Ornaments.hearth(b, 2, 1, 4, Direction.NORTH, Ornaments.BRICK);
        // unten: Treppe links (darunter Bücher und Fässer), Küche hinten, Tafel in der Mitte
        b.flight(-3, 1, 2, Direction.NORTH, 5, Blocks.SPRUCE_STAIRS);
        b.set(-3, 1, 1, barrel(Direction.EAST));
        b.fill(-3, 1, 0, -3, 2, 0, s(Blocks.BOOKSHELF));
        b.fill(-3, 1, -1, -3, 3, -1, s(Blocks.BOOKSHELF));
        b.set(0, 1, 3, facing(Blocks.SMOKER, Direction.NORTH));
        b.set(-1, 1, 3, barrel(Direction.UP));
        b.set(-1, 2, 3, Ornaments.candles(2));
        b.set(3, 1, 2, waterCauldron());
        b.set(3, 1, 1, s(Blocks.CRAFTING_TABLE));
        b.chestAt(3, 1, -1, Direction.WEST);
        Ornaments.tableX(b, 0, 1, 1, 2, ModBlocks.OAK_CHAIR.get(), s(Blocks.POTTED_RED_TULIP), Ornaments.candles(3));
        b.hangingLantern(0, 4, 1, Blocks.LANTERN);
        // oben: vier Betten, Truhe, Geländer am Treppenloch
        for (int z = -1; z <= 1; z++) {
            b.set(-2, 6, z, s(Blocks.SPRUCE_FENCE));
        }
        b.set(-3, 6, 2, s(Blocks.SPRUCE_FENCE));
        b.bed(0, 6, 2, Blocks.BED.red(), Direction.SOUTH);
        b.bed(2, 6, 2, Blocks.BED.red(), Direction.SOUTH);
        b.bed(1, 6, -2, Blocks.BED.blue(), Direction.NORTH);
        b.bed(3, 6, -2, Blocks.BED.blue(), Direction.NORTH);
        b.set(1, 6, 3, facing(Blocks.CHEST, Direction.NORTH));
        b.set(3, 6, 3, barrel(Direction.UP));
        b.set(3, 7, 3, Ornaments.candles(3));
        b.set(2, 6, -3, barrel(Direction.UP));
        b.set(2, 7, -3, s(Blocks.POTTED_BLUE_ORCHID));
        b.set(-1, 6, 3, s(Blocks.BOOKSHELF));
        Ornaments.rug(b, 0, 6, 0, 2, 0, Blocks.CARPET.red());
        b.fill(-3, 10, 0, 3, 10, 0, beam(Direction.Axis.X));
        b.hangingLantern(0, 9, 0, Blocks.LANTERN);
        b.entranceAt(1, 0, -6);
        b.workAt(1, 1, -1);
        b.anchor("camera", 2, 1, -1).anchor("look", -2, 1, 3);
        b.anchor("camera2", -1, 6, -3).anchor("look2", 2, 6, 3);
    }

    // =====================================================================================
    // Bürgerhaus mit Eckturm
    // =====================================================================================

    /**
     * Haus mit Eckturm (4 Betten): unten Ziegel mit Eckquadern, darüber heller Putz zwischen fast schwarzen Balken; an der linken vorderen Ecke
     * kragt auf Knaggen ein achteckiges Türmchen vor, das mit spitzem Schieferhelm das Dach überragt. Oben sitzt man darin am Fenster.
     */
    static void cornerTurret(PlanBuilder b) {
        BuildingSet roof = ModBlocks.BROWN_ROOF_TILES;
        BuildingSet slate = ModBlocks.DARK_SLATE_SHINGLES;
        Trim trim = new Trim(Blocks.DARK_OAK_STAIRS, s(Blocks.DARK_OAK_PLANKS), roof.slab().get(), 1);
        BlockState post = PlanBuilder.log(Blocks.DARK_OAK_LOG, Direction.Axis.Y);
        BlockState dark = s(Blocks.DARK_OAK_PLANKS);
        BlockState white = s(ModBlocks.WHITE_PLASTER.base().get());
        Facade f = new Facade(b);
        b.footing(-4, -4, 4, 4, fieldstone());
        plinth(b, -4, -4, 4, 4, Ornaments.FIELD);
        b.fill(-3, 0, -3, 3, 0, 3, planks());
        f.front(-4, -4, 4, "ttttttttt", "SBoBSBooS", "SBoB_BooS", "SBBB_BBBS");
        f.back(4, -4, 4, "ttttttttt", "SBoBBBoBS", "SBoBBBoBS", "SBBBBBBBS");
        f.left(-4, -4, 4, "ttttttttt", "SBoBBBBBS", "SBoBBBBBS", "SBBBBBBBS").right(4, -4, 4, "ttttttttt", "SBBBBBBBS", "SBBBBBBBS", "SBBBBBBBS");
        b.air(-3, 1, -3, 3, 4, 3);
        b.fill(-4, 5, -4, 4, 5, 4, dark);
        f.front(-4, -4, 9, "ttttttttt", "ippiooipi", "ippiooipi", "ippippipi");
        f.back(4, -4, 9, "ttttttttt", "ipoipiopi", "ipoipiopi", "ippipippi");
        f.left(-4, -4, 9, "ttttttttt", "ippioiopi", "ippioiopi", "ippipippi").right(4, -4, 9, "ttttttttt", "ipoipiopi", "ipoipiopi", "ippipippi");
        b.air(-3, 6, -3, 3, 9, 3);
        b.roof(RoofShape.GABLE_X, -4, -4, 4, 4, 10, roof, white, trim);
        b.dormer(Direction.NORTH, 2, 1, -4, 4, 12, roof, white, pane(), Ornaments.small(trim));
        int top = b.roofs();
        for (int z = -3; z <= 3; z += 3) {
            b.fill(4, 10, z, 4, b.roofTop(4, z) - 1, z, post);
        }
        b.set(4, 12, 1, pane());
        b.set(4, 12, -1, pane());
        b.set(-4, 12, 1, pane());
        // das Türmchen: acht Pfosten um eine 3 × 3 große Stube, vier hohe Fenster, darunter ein Kegel aus Knaggen
        int cx = -4;
        int cz = -4;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int ax = Math.abs(dx);
                int az = Math.abs(dz);
                boolean indoors = dx >= 1 && dz >= 1;
                if (ax == 2 && az == 2 || indoors) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                boolean ring = ax == 2 || az == 2;
                b.set(x, 5, z, dark);
                if (ring) {
                    // die beiden Stellen, an denen das Türmchen in die Hauswände läuft, bleiben geschlossen
                    boolean joint = dx == 2 && dz == 0 || dx == 0 && dz == 2;
                    boolean middle = ax == 0 || az == 0;
                    for (int y = 6; y <= 12; y++) {
                        boolean beam = y == 9 || y == 12;
                        b.set(x, y, z, beam ? PlanBuilder.log(Blocks.DARK_OAK_LOG, ax == 2 ? Direction.Axis.Z : Direction.Axis.X)
                                : !middle ? post : joint || y == 6 || y == 10 ? white : pane());
                    }
                } else {
                    b.fill(x, 6, z, x, 12, z, s(Blocks.AIR));
                    if (dx < 0 || dz < 0) {
                        // der Kegel darunter: Knaggen, die zur Hausecke hin ansteigen
                        Direction toHouse = dz < 0 && (dx >= 0 || az >= ax) ? Direction.SOUTH : Direction.EAST;
                        b.set(x, 4, z, PlanBuilder.stairs(Blocks.DARK_OAK_STAIRS, toHouse, Half.TOP));
                    }
                }
            }
        }
        b.fill(-4, 1, -4, -4, 4, -4, stone());
        b.roof(RoofShape.HIP, -6, -6, -2, -2, 13, 2, 2, slate, dark);
        int spire = b.roofs();
        Ornaments.finial(b, -4, spire + 1, -4);
        b.fill(-5, 13, -4, -3, 13, -4, PlanBuilder.log(Blocks.DARK_OAK_LOG, Direction.Axis.X));
        b.hangingLantern(-4, 12, -4, Blocks.LANTERN);
        // Haustür mit Laternen, Stufe
        b.door(0, 1, -4, Blocks.DARK_OAK_DOOR, Direction.SOUTH);
        b.set(0, 4, -5, s(Blocks.DARK_OAK_FENCE));
        b.hangingLantern(0, 3, -5, Blocks.LANTERN);
        flowerBox(b, 2, 1, -4, 2, Direction.EAST, Direction.NORTH, ModBlocks.GARDEN_ROSE.get(), ModBlocks.LAVENDER.get());
        flowerBox(b, 0, 6, -4, 2, Direction.EAST, Direction.NORTH, Blocks.POPPY, Blocks.WHITE_TULIP);
        // Kamin an der linken Wand
        Ornaments.breast(b, Direction.WEST, 1, -4, 0, 3, top + 1, Ornaments.BRICK, Blocks.BRICK_STAIRS);
        Ornaments.hearth(b, -4, 1, 1, Direction.EAST, Ornaments.BRICK);
        // unten: Treppe rechts, darunter Regale; Tafel vor dem Kamin, Küche hinten
        b.flight(3, 1, 2, Direction.NORTH, 5, Blocks.DARK_OAK_STAIRS);
        b.set(3, 1, 1, barrel(Direction.WEST));
        b.fill(3, 1, 0, 3, 2, 0, s(Blocks.BOOKSHELF));
        b.fill(3, 1, -1, 3, 3, -1, s(Blocks.BOOKSHELF));
        b.fill(3, 1, -2, 3, 4, -2, dark);
        Ornaments.tableX(b, -1, 1, 0, 2, ModBlocks.OAK_CHAIR.get(), Ornaments.candles(3), s(Blocks.POTTED_WHITE_TULIP));
        b.set(-3, 1, 3, facing(Blocks.SMOKER, Direction.NORTH));
        b.set(-2, 1, 3, barrel(Direction.UP));
        b.set(-1, 1, 3, s(Blocks.CRAFTING_TABLE));
        b.set(0, 1, 3, waterCauldron());
        b.chestAt(-3, 1, -3, Direction.SOUTH);
        b.set(2, 1, -3, s(Blocks.POTTED_FERN));
        b.hangingLantern(0, 4, 0, Blocks.LANTERN);
        // oben: drei Betten hinten, eins vorn, ein Tisch im Türmchen
        for (int z = -1; z <= 1; z++) {
            b.set(2, 6, z, s(Blocks.DARK_OAK_FENCE));
        }
        b.set(3, 6, 2, s(Blocks.DARK_OAK_FENCE));
        b.bed(-3, 6, 2, Blocks.BED.green(), Direction.SOUTH);
        b.bed(-1, 6, 2, Blocks.BED.green(), Direction.SOUTH);
        b.bed(1, 6, 2, Blocks.BED.green(), Direction.SOUTH);
        b.bed(0, 6, -2, Blocks.BED.white(), Direction.NORTH);
        b.set(-2, 6, 3, facing(Blocks.CHEST, Direction.NORTH));
        b.set(0, 6, 3, barrel(Direction.UP));
        b.set(0, 7, 3, Ornaments.candles(2));
        b.set(1, 6, -3, s(Blocks.BOOKSHELF));
        b.set(-5, 6, -5, ModBlocks.OAK_TABLE.get());
        b.set(-5, 7, -5, Ornaments.candles(3));
        b.set(-4, 6, -5, seat(ModBlocks.OAK_CHAIR.get(), Direction.WEST));
        b.set(-5, 6, -4, seat(ModBlocks.OAK_CHAIR.get(), Direction.NORTH));
        Ornaments.rug(b, -2, 6, 0, 0, 0, Blocks.CARPET.green());
        b.fill(-3, 10, 0, 3, 10, 0, PlanBuilder.log(Blocks.DARK_OAK_LOG, Direction.Axis.X));
        b.hangingLantern(0, 9, 0, Blocks.LANTERN);
        step(b, 0, -5, Direction.SOUTH, ModBlocks.MEDIEVAL_STONE.stairs().get());
        b.entranceAt(0, 0, -6);
        b.workAt(0, 1, -2);
        b.anchor("camera", 2, 1, -2).anchor("look", -3, 1, 2);
        b.anchor("camera2", 1, 6, 1).anchor("look2", -5, 7, -5);
    }

    // =====================================================================================
    // Hohes Haus
    // =====================================================================================

    /**
     * Hohes Haus (4 Betten): schmal und drei Geschosse hoch, jedes kragt vorn ein wenig weiter vor als das darunter; unter dem steilen
     * Schieferdach ein Kranbalken. Unten Diele und Küche, darüber die Stube, ganz oben die Kammern.
     */
    static void tallHouse(PlanBuilder b) {
        BuildingSet roof = ModBlocks.DARK_SLATE_SHINGLES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), roof.slab().get(), 1);
        Block shutter = ModBlocks.RED_SHUTTERS.get();
        Facade f = new Facade(b).shutters(shutter);
        b.footing(-3, -3, 3, 4, fieldstone());
        plinth(b, -3, -3, 3, 4, Ornaments.FIELD);
        b.fill(-2, 0, -2, 2, 0, 3, planks());
        f.front(-3, -3, 4, "SWWWWWS", "SoWSWoS", "SoW_WoS", "SWW_WWS");
        f.back(4, -3, 4, "SWWWWWS", "SWoWWWS", "SWoWWWS", "SWWWWWS");
        f.left(-3, -3, 4, "SWWWWWWS", "SWWWWWWS", "SWWWWWWS", "SWWWWWWS").right(3, -3, 4, "SWWWWWWS", "SWoWWoWS", "SWoWWoWS", "SWWWWWWS");
        b.air(-2, 1, -2, 2, 4, 3);
        // zweites Geschoss: kragt einen Block vor, drittes noch einen
        b.fill(-3, 5, -4, 3, 5, 4, planks());
        f.front(-4, -3, 4, "^  ^  ^").front(-4, -3, 8, "|=====|", "|/o|o/|", "|fo|of|");
        f.back(4, -3, 8, "|=====|", "|/o|f/|", "|fo|ff|");
        f.left(-3, -4, 8, "|=======|", "|/f|x|f/|", "|ff|f|ff|").right(3, -4, 8, "|=======|", "|/o|x|o/|", "|fo|f|of|");
        b.air(-2, 6, -3, 2, 8, 3);
        b.fill(-3, 9, -5, 3, 9, 4, planks());
        f.front(-5, -3, 8, "^  ^  ^").front(-5, -3, 12, "|=====|", "|/ooo/|", "|fxxxf|");
        f.back(4, -3, 12, "|=====|", "|/o|f/|", "|fo|ff|");
        f.left(-3, -5, 12, "|========|", "|/o|ff|o/|", "|fo|xx|of|").right(3, -5, 12, "|========|", "|/o|ff|o/|", "|fo|xx|of|");
        b.air(-2, 10, -4, 2, 12, 3);
        b.roof(RoofShape.GABLE_Z, -3, -5, 3, 4, 13, 1, 2, roof, frame(), trim);
        int top = b.roofs();
        b.fill(-2, 13, -5, 2, 13, -5, beam(Direction.Axis.X));
        b.set(0, 14, -5, pane());
        b.set(0, 15, -5, pane());
        b.set(0, 14, 4, pane());
        b.set(0, top - 1, -6, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z));
        b.set(0, top - 1, -7, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z));
        Ornaments.chainLantern(b, 0, top - 1, -7, 1, Blocks.LANTERN);
        for (int x : new int[] {-1, 1}) {
            flowerBox(b, x, 5, -4, 1, Direction.EAST, Direction.NORTH, x < 0 ? Blocks.POPPY : Blocks.CORNFLOWER);
        }
        // Tür mit Vordach
        b.door(0, 1, -3, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        bracketLantern(b, 1, 2, -3, Direction.NORTH, Blocks.LANTERN);
        step(b, 0, -4, Direction.SOUTH, ModBlocks.MEDIEVAL_STONE.stairs().get());
        window(b, -1, 2, 4, 2, Direction.SOUTH, Direction.EAST, shutter);
        window(b, 3, 2, -1, 2, Direction.EAST, Direction.SOUTH, shutter);
        window(b, 3, 2, 2, 2, Direction.EAST, Direction.SOUTH, shutter);
        // Kamin in der Rückwand
        Ornaments.breast(b, Direction.SOUTH, 1, 4, 0, 4, top + 1, Ornaments.WEATHERED, ModBlocks.WEATHERED_STONE_BRICKS.stairs().get());
        Ornaments.hearth(b, 1, 1, 4, Direction.NORTH, Ornaments.WEATHERED);
        // Diele und Küche; die Treppe links: von hinten nach vorn, darüber die nächste ebenso
        b.flight(-2, 1, 2, Direction.NORTH, 5, Blocks.SPRUCE_STAIRS);
        b.set(-2, 1, 1, barrel(Direction.EAST));
        b.fill(-2, 1, 0, -2, 2, 0, barrel(Direction.EAST));
        b.fill(-2, 1, -1, -2, 3, -1, planks());
        b.fill(-2, 1, -2, -2, 4, -2, planks());
        b.set(2, 1, 2, waterCauldron());
        b.set(2, 1, 1, s(Blocks.CRAFTING_TABLE));
        b.set(0, 1, 3, barrel(Direction.UP));
        b.set(2, 1, -1, ModBlocks.OAK_TABLE.get());
        b.set(2, 2, -1, s(Blocks.POTTED_DANDELION));
        b.set(2, 1, -2, seat(ModBlocks.OAK_CHAIR.get(), Direction.SOUTH));
        b.set(1, 1, -1, seat(ModBlocks.OAK_CHAIR.get(), Direction.EAST));
        b.hangingLantern(0, 4, 0, Blocks.LANTERN);
        // die Stube im zweiten Geschoss: Schreibtisch, Bücher, Webstuhl; Geländer
        for (int z = -1; z <= 1; z++) {
            b.set(-1, 6, z, s(Blocks.SPRUCE_FENCE));
        }
        b.flight(2, 6, 2, Direction.NORTH, 4, Blocks.SPRUCE_STAIRS);
        b.set(2, 6, 1, barrel(Direction.WEST));
        b.fill(2, 6, 0, 2, 7, 0, s(Blocks.BOOKSHELF));
        b.fill(2, 6, -1, 2, 8, -1, planks());
        b.set(-2, 6, 3, facing(Blocks.LOOM, Direction.EAST));
        b.set(-2, 6, 2, s(Blocks.SPRUCE_FENCE));
        b.set(0, 6, 3, facing(Blocks.CHEST, Direction.NORTH));
        b.set(0, 6, -3, facing(Blocks.LECTERN, Direction.SOUTH));
        b.set(2, 6, -3, ModBlocks.OAK_TABLE.get());
        b.set(2, 7, -3, Ornaments.candles(3));
        b.set(1, 6, -3, seat(ModBlocks.OAK_CHAIR.get(), Direction.EAST));
        Ornaments.rug(b, 0, 6, 0, 1, 1, Blocks.CARPET.purple());
        b.hangingLantern(0, 8, 1, Blocks.LANTERN);
        // die Kammern unter dem Dach
        for (int z = 0; z <= 2; z++) {
            b.set(1, 10, z, s(Blocks.SPRUCE_FENCE));
        }
        b.set(2, 10, 3, barrel(Direction.UP));
        b.bed(-2, 10, 2, Blocks.BED.purple(), Direction.SOUTH);
        b.bed(-1, 10, 2, Blocks.BED.purple(), Direction.SOUTH);
        b.bed(-2, 10, -3, Blocks.BED.purple(), Direction.NORTH);
        b.bed(-1, 10, -3, Blocks.BED.purple(), Direction.NORTH);
        b.set(0, 10, 3, barrel(Direction.UP));
        b.set(0, 11, 3, Ornaments.candles(2));
        b.chestAt(0, 10, -4, Direction.SOUTH);
        b.fill(-2, 13, 0, 2, 13, 0, beam(Direction.Axis.X));
        b.hangingLantern(-1, 12, 0, Blocks.LANTERN);
        b.entranceAt(0, 0, -5);
        b.workAt(0, 1, -2);
        b.anchor("camera", 0, 6, -3).anchor("look", -1, 6, 3);
        b.anchor("camera2", 1, 10, -3).anchor("look2", -2, 10, 3);
    }

    // =====================================================================================
    // Schenke mit Weinlaube
    // =====================================================================================

    /**
     * Schenke mit Weinlaube (Wirt, 2 Betten): links ein zweigeschossiger Flügel, der mit seinem Giebel zur Straße schaut, rechts die niedrige
     * Gaststube unter tief gezogenem Dach. Davor sitzt man an zwei Tafeln unter einer Laube aus Balken und Ranken; über der Tür hängt als
     * Zeichen ein Fass an der Kette. Innen Kamin, Kronleuchter und Theke, über der Treppe die Kammer des Wirts.
     */
    static void vineTavern(PlanBuilder b) {
        BuildingSet roof = ModBlocks.RED_ROOF_TILES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), roof.slab().get(), 1);
        Block shutter = ModBlocks.GREEN_SHUTTERS.get();
        Facade f = new Facade(b).shutters(shutter);
        b.footing(-6, -5, 0, 5, fieldstone());
        b.footing(0, -1, 7, 5, fieldstone());
        plinth(b, -6, -5, 0, 5, Ornaments.FIELD);
        plinth(b, 0, -1, 7, 5, Ornaments.FIELD);
        b.fill(-5, 0, -4, -1, 0, 4, planks());
        b.fill(0, 0, 0, 6, 0, 4, planks());
        // die Gaststube rechts: Fachwerk auf Feldstein, das Dach mit First entlang x
        f.front(-1, 0, 4, "S======|", "Sfxf|oo|", "Sf_f|oo|", "S#_#|##|");
        f.back(5, 0, 4, "S======|", "S/offfo|", "Sfofffo|", "S######|");
        f.right(7, -1, 4, "|=====|", "|/ofo/|", "|fofof|", "|#####|");
        b.air(1, 1, 0, 6, 4, 4);
        b.roof(RoofShape.GABLE_X, 1, -1, 7, 5, 5, roof, frame(), trim);
        int low = b.roofs();
        b.set(7, 6, 2, pane());
        b.set(7, 7, 2, pane());
        // der Flügel links: unten Mauerwerk, oben Fachwerk, das vorn vorkragt
        f.front(-5, -6, 4, "WWWWWWW", "SWoooWS", "SWoooWS", "SWWWWWS");
        f.back(5, -6, 4, "WWWWWWW", "SWoWoWS", "SWWWWWS", "SWWWWWS");
        f.left(-6, -5, 4, "WWWWWWWWWWW", "SWWWWWWoWWS", "SWWWWWWoWWS", "SWWWWWWWWWS");
        f.right(0, -5, 4, "WWWWS====WS", "SWoWS____WS", "SWoWS____WS", "SWWWS____WS");
        b.air(-5, 1, -4, -1, 4, 4);
        b.fill(-6, 5, -6, 0, 5, 5, planks());
        f.front(-6, -6, 4, "^  ^  ^").front(-6, -6, 8, "|=====|", "|/ooo/|", "|fxxxf|").back(5, -6, 8, "|=====|", "|/o|o/|", "|ff|ff|");
        f.left(-6, -6, 8, "|==========|", "|/of|ff|fo/|", "|xff|xx|ffx|").right(0, -6, 8, "|==========|", "|/of|ff|ff/|", "|xff|xx|ffx|");
        b.air(-5, 6, -5, -1, 8, 4);
        b.roof(RoofShape.GABLE_Z, -6, -6, 0, 5, 9, roof, frame(), trim);
        int top = b.roofs();
        b.fill(-5, 9, -6, -1, 9, -6, beam(Direction.Axis.X));
        b.fill(-3, 10, -6, -3, 11, -6, pane());
        b.fill(-3, 10, 5, -3, 11, 5, pane());
        flowerBox(b, -4, 6, -6, 3, Direction.EAST, Direction.NORTH, Blocks.POPPY, Blocks.OXEYE_DAISY, ModBlocks.GARDEN_ROSE.get());
        window(b, -6, 2, 2, 2, Direction.WEST, Direction.SOUTH, shutter);
        flowerBox(b, -4, 1, -5, 3, Direction.EAST, Direction.NORTH, ModBlocks.LAVENDER.get());
        // das Zeichen der Schenke: ein Fass an der Kette
        b.set(1, 4, -5, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
        b.set(1, 3, -5, s(Blocks.IRON_CHAIN));
        b.set(1, 2, -5, barrel(Direction.NORTH));
        // Kamin in der Rückwand der Gaststube
        Ornaments.breast(b, Direction.SOUTH, 4, 5, 0, 3, low + 1, Ornaments.WEATHERED, ModBlocks.WEATHERED_STONE_BRICKS.stairs().get());
        Ornaments.hearth(b, 4, 1, 5, Direction.NORTH, Ornaments.WEATHERED);
        b.door(2, 1, -1, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        b.fill(1, 5, 2, 6, 5, 2, beam(Direction.Axis.X));
        b.set(4, 4, 2, s(ModBlocks.CHANDELIER.get()));
        Ornaments.tableX(b, 4, 1, 1, 2, ModBlocks.OAK_BENCH.get(), Ornaments.candles(2), s(Blocks.POTTED_RED_TULIP));
        b.set(1, 1, 4, ModBlocks.OAK_TABLE.get());
        b.set(2, 1, 4, seat(ModBlocks.OAK_CHAIR.get(), Direction.WEST));
        b.set(1, 1, 3, seat(ModBlocks.OAK_CHAIR.get(), Direction.SOUTH));
        b.set(1, 2, 4, Ornaments.candles(1));
        b.set(6, 1, 4, barrel(Direction.UP));
        b.set(6, 2, 4, s(Blocks.POTTED_FERN));
        // die Theke im Flügel, dahinter Fässer, Truhe und Räucherofen
        b.set(-4, 1, 1, barrel(Direction.NORTH));
        b.set(-3, 1, 1, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
        b.set(-2, 1, 1, barrel(Direction.NORTH));
        b.set(-4, 2, 1, s(Blocks.POTTED_DANDELION));
        b.set(-2, 2, 1, Ornaments.candles(2));
        b.fill(-5, 1, 4, -4, 1, 4, barrel(Direction.NORTH));
        b.set(-4, 2, 4, barrel(Direction.NORTH));
        b.set(-3, 1, 4, facing(Blocks.SMOKER, Direction.NORTH));
        b.chestAt(-2, 1, 4, Direction.NORTH);
        b.fill(-1, 1, 4, -1, 2, 4, barrel(Direction.NORTH));
        b.hangingLantern(-3, 4, 2, Blocks.LANTERN);
        // vorn im Flügel ein Tisch am Fenster, links die Treppe in die Kammer
        Ornaments.tableX(b, -3, 1, -3, 2, ModBlocks.OAK_BENCH.get(), s(Blocks.POTTED_OXEYE_DAISY), Ornaments.candles(3));
        b.hangingLantern(-2, 4, -2, Blocks.LANTERN);
        b.flight(-5, 1, 0, Direction.NORTH, 5, Blocks.SPRUCE_STAIRS);
        b.set(-5, 1, -1, barrel(Direction.EAST));
        b.fill(-5, 1, -2, -5, 2, -2, barrel(Direction.EAST));
        b.fill(-5, 1, -3, -5, 3, -3, planks());
        b.fill(-5, 1, -4, -5, 4, -4, planks());
        for (int z = -3; z <= -1; z++) {
            b.set(-4, 6, z, s(Blocks.SPRUCE_FENCE));
        }
        b.set(-5, 6, 0, s(Blocks.SPRUCE_FENCE));
        b.bed(-4, 6, 3, Blocks.BED.red(), Direction.SOUTH);
        b.bed(-2, 6, 3, Blocks.BED.red(), Direction.SOUTH);
        b.set(-3, 6, 4, barrel(Direction.UP));
        b.set(-3, 7, 4, Ornaments.candles(3));
        b.set(-1, 6, -5, ModBlocks.OAK_TABLE.get());
        b.set(-2, 6, -5, seat(ModBlocks.OAK_CHAIR.get(), Direction.EAST));
        b.set(-1, 7, -5, Ornaments.candles(1));
        b.fill(-1, 6, 0, -1, 7, 0, s(Blocks.BOOKSHELF));
        Ornaments.rug(b, -3, 6, 0, -2, 1, Blocks.CARPET.red());
        b.fill(-5, 9, 0, -1, 9, 0, beam(Direction.Axis.X));
        b.hangingLantern(-3, 8, 0, Blocks.LANTERN);
        // die Laube vor der Gaststube: Pfosten, Balken, Ranken; darunter zwei Tafeln
        b.yard(1, -7, 8, -2);
        for (int x = 1; x <= 8; x++) {
            for (int z = -7; z <= -2; z++) {
                boolean path = x <= 3 || z >= -6 && x <= 7;
                if (path) {
                    b.set(x, -1, z, Ornaments.PAVING.at(x, -1, z));
                }
            }
        }
        for (int x : new int[] {3, 7}) {
            for (int z : new int[] {-6, -3}) {
                b.fill(x, 0, z, x, 2, z, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
            }
        }
        for (int z : new int[] {-6, -3}) {
            b.fill(2, 3, z, 8, 3, z, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
        }
        for (int x = 3; x <= 7; x++) {
            for (int z = -5; z <= -4; z++) {
                b.set(x, 3, z, (x & 1) == 1 ? PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z)
                        : Blueprints.bush(z == -5 ? Blocks.OAK_LEAVES : Blocks.AZALEA_LEAVES));
            }
        }
        for (int[] leaf : new int[][] {{3, -6}, {4, -6}, {7, -5}, {6, -4}, {8, -6}}) {
            b.set(leaf[0], 4, leaf[1], Blueprints.bush(((leaf[0] + leaf[1]) & 1) == 0 ? Blocks.OAK_LEAVES : Blocks.FLOWERING_AZALEA_LEAVES));
        }
        Ornaments.tableX(b, 4, 0, -5, 3, ModBlocks.OAK_BENCH.get(), s(Blocks.POTTED_POPPY), Ornaments.candles(3), null);
        b.hangingLantern(5, 2, -4, Blocks.LANTERN);
        b.set(5, 3, -4, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z));
        for (int x = 4; x <= 6; x++) {
            b.set(x, 0, -2, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        }
        b.set(7, 0, -2, barrel(Direction.UP));
        b.set(7, 1, -2, s(Blocks.POTTED_FLOWERING_AZALEA));
        b.set(1, 0, -2, barrel(Direction.UP));
        b.set(1, 1, -2, barrel(Direction.UP));
        Ornaments.shrubs(b, Blocks.OAK_LEAVES, 8, -7, 8, -3);
        Ornaments.bed(b, 4, -7, 7, -7, Blocks.CORNFLOWER, Blocks.POPPY, ModBlocks.LAVENDER.get());
        Blueprints.lanternPost(b, 1, 0, -7, 2, Blocks.LANTERN);
        step(b, 2, -2, Direction.SOUTH, ModBlocks.MEDIEVAL_STONE.stairs().get());
        b.workAt(-3, 1, 2);
        b.entranceAt(2, 0, -8);
        b.anchor("camera", 5, 1, 3).anchor("look", -3, 1, 2);
        b.anchor("camera2", -2, 6, -4).anchor("look2", -3, 6, 4);
    }
}
