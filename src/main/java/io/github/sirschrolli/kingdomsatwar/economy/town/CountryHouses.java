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
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.waterCauldron;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.window;

import io.github.sirschrolli.kingdomsatwar.economy.town.PlanBuilder.RoofShape;
import io.github.sirschrolli.kingdomsatwar.economy.town.PlanBuilder.Trim;
import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Die Wohnhäuser seit 1.0 Beta 17 (je zwei Betten): Fachwerk mit Tiefe, Erker, Gauben, Lauben, rauchende Schornsteine und Gärten. Wie bei
 * {@link Blueprints}: vorn ist −z, y = 0 ist der Fußboden eine Lage über dem Gelände.
 */
final class CountryHouses {
    private CountryHouses() {}

    /** Der Sockel: die Lage y = 0 aus gemischtem Stein; innen kommen Dielen darauf. */
    static void plinth(PlanBuilder b, int x0, int z0, int x1, int z1, Ornaments.Mix mix) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                b.set(x, 0, z, mix.at(x, 0, z));
            }
        }
    }

    // =====================================================================================
    // Dieselben Häuser in anderen Farben, spiegelverkehrt
    // =====================================================================================

    /** Das Erkerhaus mit ockerfarbenem Putz unter braunen Ziegeln. */
    static void orielOchre(PlanBuilder b) {
        Paint.variant(CountryHouses::oriel, true, new Paint().set(ModBlocks.RED_ROOF_TILES, ModBlocks.BROWN_ROOF_TILES).plaster(ModBlocks.CLAY_PLASTER)
                .bricksToStone().swap(Blocks.BED.red(), Blocks.BED.orange()).swap(Blocks.CARPET.red(), Blocks.CARPET.orange())
                .swap(Blocks.POPPY, Blocks.ORANGE_TULIP).swap(Blocks.CORNFLOWER, Blocks.DANDELION)
                .swap(Blocks.POTTED_RED_TULIP, Blocks.POTTED_ORANGE_TULIP)).accept(b);
    }

    /** Die Kate mit Laube, weiß gekalkt, unter roten Ziegeln. */
    static void verandaWhite(PlanBuilder b) {
        Paint.variant(CountryHouses::veranda, true, new Paint().set(ModBlocks.WOODEN_SHINGLES, ModBlocks.RED_ROOF_TILES)
                .set(ModBlocks.CLAY_PLASTER, ModBlocks.WHITE_PLASTER).swap(Blocks.BED.green(), Blocks.BED.blue())
                .swap(Blocks.CARPET.green(), Blocks.CARPET.blue()).swap(Blocks.SPRUCE_LEAVES, Blocks.OAK_LEAVES)
                .swap(Blocks.POTTED_DANDELION, Blocks.POTTED_CORNFLOWER)).accept(b);
    }

    /** Das Giebelhaus mit Balkon: unten heller Kalkstein, oben ein Schieferdach mit heller Kante und rote Läden. */
    static void balconySlate(PlanBuilder b) {
        Paint.variant(CountryHouses::balcony, true, new Paint().set(ModBlocks.BROWN_ROOF_TILES, ModBlocks.DARK_SLATE_SHINGLES).darkToSpruce()
                .weatheredToLime().shutters().swap(Blocks.BED.blue(), Blocks.BED.red()).swap(Blocks.CARPET.lightBlue(), Blocks.CARPET.red())
                .swap(Blocks.CORNFLOWER, Blocks.OXEYE_DAISY)).accept(b);
    }

    /** Das Haus mit Turm aus Ziegeln unter Schiefer, der Helm des Turms braun. */
    static void turretBrick(PlanBuilder b) {
        Paint.variant(CountryHouses::turret, true, new Paint().set(ModBlocks.RED_ROOF_TILES, ModBlocks.DARK_SLATE_SHINGLES)
                .set(ModBlocks.DARK_SLATE_SHINGLES, ModBlocks.BROWN_ROOF_TILES).limeToBrick().shutters().swap(Blocks.BED.yellow(), Blocks.BED.green())
                .swap(Blocks.CARPET.yellow(), Blocks.CARPET.green())).accept(b);
    }

    /** Das Blockhaus aus dunkler Eiche unter Schiefer. */
    static void logCabinDark(PlanBuilder b) {
        Paint.variant(CountryHouses::logCabin, true, new Paint().set(ModBlocks.WOODEN_SHINGLES, ModBlocks.DARK_SLATE_SHINGLES)
                .swap(Blocks.SPRUCE_LOG, Blocks.DARK_OAK_LOG).swap(Blocks.STRIPPED_SPRUCE_LOG, Blocks.STRIPPED_OAK_LOG)
                .swap(Blocks.SPRUCE_FENCE, Blocks.DARK_OAK_FENCE).swap(Blocks.SPRUCE_DOOR, Blocks.DARK_OAK_DOOR)
                .swap(Blocks.BED.brown(), Blocks.BED.gray()).swap(Blocks.CARPET.brown(), Blocks.CARPET.gray())).accept(b);
    }

    // =====================================================================================
    // Fachwerkhaus mit Erker
    // =====================================================================================

    /**
     * Fachwerkhaus mit Erker: Die weißen Gefache liegen hinter dunklen Pfosten, vorn wölbt sich ein Erker mit hohen Fenstern aus der Stube,
     * daneben die Haustür in einer Nische. Rotes Dach mit Holzkante, vorn eine Gaube, an der rechten Seite ein gemauerter Kamin, davor ein
     * Garten mit Zaun, Beeten und einem Weg.
     */
    static void oriel(PlanBuilder b) {
        BuildingSet roof = ModBlocks.RED_ROOF_TILES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), roof.slab().get(), 2);
        Facade f = new Facade(b);
        b.footing(-5, -4, 5, 4, fieldstone());
        plinth(b, -5, -4, 5, 4, Ornaments.FIELD);
        b.fill(-3, 0, -2, 3, 0, 2, planks());
        // die Wände: erst die Gefache, dann Pfosten und Rähm davor
        f.front(-3, -4, 4, "=========", "|___|=|o|", "|___| |o|", "#___# #S#");
        f.front(-4, -5, 4, "|=========|", " |ooo|^  | ", " |ooo|   | ", "||===|   ||");
        f.set(-5, 1, -4, 3, '|').set(5, 1, -4, 3, '|');
        f.back(3, -4, 4, "=========", "|/oxfxo/|", "|fof/fof|", "#########");
        f.back(4, -5, 4, "|=========|", "|    |    |", "|    |    |", "|    |    |");
        f.left(-4, -3, 4, "=======", "|/ofo/|", "|foxof|", "#######");
        f.left(-5, -4, 4, "|=======|", "|       |", "|       |", "|       |");
        f.right(4, -3, 4, "=======", "|o/_/x|", "|of_ff|", "##___##");
        f.right(5, -4, 4, "|=======|", "|       |", "|       |", "|       |");
        b.air(-3, 1, -2, 3, 4, 2);
        // das Dach: First entlang x, Fachwerkgiebel, vorn eine Gaube über dem Erker
        b.roof(RoofShape.GABLE_X, -4, -3, 4, 3, 5, roof, frame(), trim);
        b.dormer(Direction.NORTH, -2, 1, -3, 3, 7, roof, frame(), pane(), Ornaments.small(trim));
        int top = b.roofs();
        for (int x : new int[] {-4, 4}) {
            b.set(x, 6, 0, pane());
            b.set(x, 7, 0, pane());
        }
        // Tür in der Nische, Laterne am Rähm, ein Blumenkasten vor dem Fenster
        b.door(1, 1, -3, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        b.hangingLantern(2, 3, -4, Blocks.LANTERN);
        flowerBox(b, 3, 1, -3, 1, Direction.EAST, Direction.NORTH, Blocks.POPPY);
        // Kamin an der rechten Wand
        Ornaments.breast(b, Direction.EAST, 0, 4, 0, 3, top + 1, Ornaments.BRICK, Blocks.BRICK_STAIRS);
        Ornaments.hearth(b, 4, 1, 0, Direction.WEST, Ornaments.BRICK);
        // Stube: Tisch im Erker, Betten hinten links, Küche hinten rechts
        b.set(-2, 1, -3, ModBlocks.OAK_TABLE.get());
        b.set(-2, 2, -3, s(Blocks.POTTED_RED_TULIP));
        b.set(-3, 1, -3, seat(ModBlocks.OAK_CHAIR.get(), Direction.EAST));
        b.set(-1, 1, -3, seat(ModBlocks.OAK_CHAIR.get(), Direction.WEST));
        b.set(-2, 1, -2, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.bed(-3, 1, 1, Blocks.BED.red(), Direction.SOUTH);
        b.bed(-2, 1, 1, Blocks.BED.red(), Direction.SOUTH);
        b.chestAt(-1, 1, 2, Direction.NORTH);
        b.set(0, 1, 2, barrel(Direction.UP));
        b.set(1, 1, 2, facing(Blocks.FURNACE, Direction.NORTH));
        b.set(2, 1, 2, waterCauldron());
        b.set(3, 1, 2, s(Blocks.CRAFTING_TABLE));
        b.set(3, 1, -2, barrel(Direction.UP));
        b.set(3, 2, -2, Ornaments.candles(3));
        Ornaments.rug(b, 0, 1, -1, 2, 0, Blocks.CARPET.red());
        b.fill(-3, 5, 0, 3, 5, 0, beam(Direction.Axis.X));
        b.hangingLantern(0, 4, 0, Blocks.LANTERN);
        // der Garten
        b.yard(-5, -8, 5, -5);
        Ornaments.path(b, 1, -8, 1, -5, Ornaments.PATH);
        Ornaments.fence(b, -5, -8, 5, -5, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_FENCE_GATE, 1, -8, Direction.NORTH);
        for (int x = -4; x <= 4; x++) {
            b.set(x, 0, -5, s(Blocks.AIR));
        }
        Ornaments.bed(b, -4, -7, -1, -7, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.POPPY);
        Ornaments.bed(b, 3, -7, 4, -6, ModBlocks.GARDEN_ROSE.get(), ModBlocks.LAVENDER.get());
        Ornaments.shrubs(b, Blocks.OAK_LEAVES, -5, -5, -4, -5, 5, -5);
        b.set(-2, 0, -5, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        step(b, 1, -5, Direction.SOUTH, ModBlocks.MEDIEVAL_STONE.stairs().get());
        b.entranceAt(1, 0, -9);
        b.workAt(0, 1, 0);
        b.anchor("camera", 3, 1, 1).anchor("look", -3, 1, -2);
        b.anchor("camera2", -3, 1, 0).anchor("look2", 4, 1, 1);
    }

    // =====================================================================================
    // Kate mit Laube
    // =====================================================================================

    /**
     * Kate mit Laube: ein niedriges Haus aus ockerfarbenem Lehmputz unter einem tief heruntergezogenen, abgewalmten Schindeldach. Das Dach
     * reicht vorn über eine Laube mit Geländer, Bank und Laterne; links steigt der Kamin aus Feldstein auf, rechts liegt ein kleiner
     * Gemüsegarten mit Bienenstock.
     */
    static void veranda(PlanBuilder b) {
        BuildingSet roof = ModBlocks.WOODEN_SHINGLES;
        Facade f = new Facade(b);
        b.footing(-4, -5, 4, 3, fieldstone());
        plinth(b, -4, -5, 4, 3, Ornaments.FIELD);
        b.fill(-3, 0, -4, 3, 0, 2, planks());
        f.front(-2, -4, 3, "=========", "|coc coc|", "|#S# #S#|");
        f.back(3, -4, 3, "=========", "|cocccoc|", "|#######|");
        f.left(-4, -2, 3, "======", "|cccc|", "|####|");
        f.right(4, -2, 3, "======", "|cooc|", "|#SS#|");
        b.air(-3, 1, -1, 3, 3, 2);
        b.roof(RoofShape.HALF_HIP_X, -4, -5, 4, 3, 4, roof, planks(), Ornaments.plain(roof));
        int top = b.roofs();
        b.upToRoof(-3, -2, 3, -2, 4, s(ModBlocks.CLAY_PLASTER.base().get()));
        // die Laube: Pfosten, Rähm und Geländer
        b.fill(-4, 4, -5, 4, 4, -5, beam(Direction.Axis.X));
        for (int x : new int[] {-4, -1, 1, 4}) {
            b.fill(x, 1, -5, x, 3, -5, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
        }
        for (int x : new int[] {-3, -2, 2, 3}) {
            b.set(x, 1, -5, s(Blocks.SPRUCE_FENCE));
        }
        for (int x : new int[] {-4, 4}) {
            for (int z = -4; z <= -3; z++) {
                b.set(x, 1, z, s(Blocks.SPRUCE_FENCE));
                b.set(x, 4, z, beam(Direction.Axis.Z));
            }
        }
        b.set(-3, 1, -3, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.set(-2, 1, -3, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.set(3, 1, -3, barrel(Direction.UP));
        b.set(3, 2, -3, s(Blocks.POTTED_AZALEA));
        b.set(2, 1, -3, s(Blocks.POTTED_FERN));
        b.hangingLantern(0, 3, -5, Blocks.LANTERN);
        b.door(0, 1, -2, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        // Kamin links aus Feldstein
        Ornaments.breast(b, Direction.WEST, 0, -4, 0, 2, top + 1, Ornaments.FIELD, ModBlocks.ROUGH_FIELDSTONE.stairs().get());
        Ornaments.hearth(b, -4, 1, 0, Direction.EAST, Ornaments.FIELD);
        // innen: Betten rechts hinten, Tisch, Küche links hinten
        b.bed(3, 1, 1, Blocks.BED.green(), Direction.SOUTH);
        b.bed(2, 1, 1, Blocks.BED.green(), Direction.SOUTH);
        b.chestAt(1, 1, 2, Direction.NORTH);
        b.set(3, 1, -1, barrel(Direction.UP));
        b.set(3, 2, -1, Ornaments.candles(2));
        b.set(-3, 1, 2, facing(Blocks.FURNACE, Direction.NORTH));
        b.set(-2, 1, 2, s(Blocks.CRAFTING_TABLE));
        b.set(-1, 1, 2, waterCauldron());
        b.set(-1, 1, 0, ModBlocks.OAK_TABLE.get());
        b.set(-1, 2, 0, s(Blocks.POTTED_DANDELION));
        b.set(-2, 1, 0, seat(ModBlocks.OAK_CHAIR.get(), Direction.EAST));
        b.set(-1, 1, 1, seat(ModBlocks.OAK_CHAIR.get(), Direction.NORTH));
        Ornaments.rug(b, 0, 1, 0, 2, 0, Blocks.CARPET.green());
        b.fill(-3, 4, 1, 3, 4, 1, beam(Direction.Axis.X));
        b.hangingLantern(0, 3, 1, Blocks.LANTERN);
        // Gemüsegarten rechts: Zaun, Kürbisse, Kräuter, Bienenstock
        b.yard(5, -5, 9, 1);
        Ornaments.fence(b, 6, -5, 9, 1, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_FENCE_GATE, 7, -5, Direction.NORTH);
        b.set(8, 0, -3, s(Blocks.PUMPKIN));
        b.set(8, 0, -2, s(Blocks.MELON));
        b.set(7, 0, 0, facing(Blocks.BEEHIVE, Direction.NORTH));
        b.set(8, 0, 0, ModBlocks.LAVENDER.get());
        b.set(8, 0, -1, ModBlocks.LAVENDER.get());
        b.set(8, 0, -4, Blocks.CORNFLOWER);
        Ornaments.path(b, 7, -5, 7, -1, Ornaments.PATH);
        Ornaments.shrubs(b, Blocks.SPRUCE_LEAVES, 5, -2, 5, 2, -5, -3, -5, 2);
        step(b, 0, -6, Direction.SOUTH, Blocks.SPRUCE_STAIRS);
        b.entranceAt(0, 0, -7);
        b.workAt(0, 1, -1);
        b.anchor("camera", 3, 1, 0).anchor("look", -4, 1, 1);
        b.anchor("camera2", -2, 1, -1).anchor("look2", 3, 1, 2);
    }

    // =====================================================================================
    // Giebelhaus mit Balkon
    // =====================================================================================

    /**
     * Giebelhaus mit Balkon: unten Mauerwerk mit Eckquadern, darüber kragt ringsum ein Fachwerkgeschoss auf Knaggen vor; ein steiles braunes
     * Dach mit Holzkante, vorn ein Balkon auf Pfosten, unter dem man trocken zur Haustür kommt. Unten Küche und Stube, oben die Kammer.
     */
    static void balcony(PlanBuilder b) {
        BuildingSet roof = ModBlocks.BROWN_ROOF_TILES;
        Trim trim = new Trim(Blocks.DARK_OAK_STAIRS, s(Blocks.DARK_OAK_PLANKS), roof.slab().get(), 1);
        Facade f = new Facade(b).shutters(ModBlocks.GREEN_SHUTTERS.get());
        Block shutter = ModBlocks.GREEN_SHUTTERS.get();
        b.footing(-3, -3, 3, 3, fieldstone());
        plinth(b, -3, -3, 3, 3, Ornaments.FIELD);
        b.fill(-2, 0, -2, 2, 0, 2, planks());
        // Erdgeschoss
        f.front(-3, -3, 3, "SWWWWWS", "SoW WoS", "SWW WWS");
        f.back(3, -3, 3, "SWWWWWS", "SWoWWWS", "SWWWWWS");
        f.left(-3, -3, 3, "SWWWWWS", "SWWWWWS", "SWWWWWS");
        f.right(3, -3, 3, "SWWWWWS", "SWWoWWS", "SWWWWWS");
        b.air(-2, 1, -2, 2, 3, 2);
        // Balkenlage mit Knaggen, darüber das Fachwerkgeschoss
        b.fill(-4, 4, -4, 4, 4, 4, planks());
        f.front(-4, -4, 3, "^ ^   ^ ^").back(4, -4, 3, "^ ^ ^ ^ ^").left(-4, -4, 3, "  ^ ^ ^  ").right(4, -4, 3, "  ^ ^ ^  ");
        f.front(-4, -4, 7, "|=======|", "|/oxxxo/|", "|foffffo|").back(4, -4, 7, "|=======|", "|/off|o/|", "|foxx|of|");
        f.left(-4, -4, 7, "|=======|", "|/ff|ff/|", "|xoo|oox|").right(4, -4, 7, "|=======|", "|/of|fo/|", "|xof|fox|");
        f.front(-4, -4, 7, "|=======|", "|/o|_|o/|", "|fo| |of|");
        b.air(-3, 5, -3, 3, 7, 3);
        b.roof(RoofShape.GABLE_Z, -4, -4, 4, 4, 8, roof, frame(), trim);
        b.dormer(Direction.WEST, 1, 1, -4, 4, 10, roof, frame(), pane(), Ornaments.small(trim));
        int top = b.roofs();
        b.fill(-3, 8, -4, 3, 8, -4, beam(Direction.Axis.X));
        b.fill(0, 9, -4, 0, 10, -4, pane());
        b.fill(0, 9, 4, 0, 10, 4, pane());
        // Balkon auf Pfosten, darunter die Haustür
        b.fill(-2, 4, -6, 2, 4, -5, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
        for (int x : new int[] {-2, 2}) {
            b.fill(x, 0, -6, x, 3, -6, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
            b.set(x, 4, -6, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
            b.set(x, 5, -5, s(Blocks.SPRUCE_FENCE));
        }
        for (int x = -2; x <= 2; x++) {
            b.set(x, 5, -6, s(Blocks.SPRUCE_FENCE));
        }
        b.set(-1, 5, -5, s(Blocks.POTTED_RED_TULIP));
        b.door(0, 5, -4, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        b.door(0, 1, -3, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        b.fill(0, 4, -6, 0, 4, -5, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z));
        b.hangingLantern(0, 3, -5, Blocks.LANTERN);
        flowerBox(b, -2, 5, -4, 1, Direction.EAST, Direction.NORTH, Blocks.POPPY);
        window(b, 4, 5, -2, 2, Direction.EAST, Direction.SOUTH, shutter);
        window(b, 4, 5, 2, 2, Direction.EAST, Direction.SOUTH, shutter);
        flowerBox(b, 2, 1, -3, 1, Direction.EAST, Direction.NORTH, ModBlocks.LAVENDER.get());
        flowerBox(b, -2, 1, -3, 1, Direction.EAST, Direction.NORTH, Blocks.CORNFLOWER);
        // Schornstein in der Rückwand
        Ornaments.breast(b, Direction.SOUTH, 1, 3, 0, 2, 3, Ornaments.WEATHERED, ModBlocks.WEATHERED_STONE_BRICKS.stairs().get());
        for (int y = 3; y <= top; y++) {
            b.set(1, y, 4, Ornaments.WEATHERED.at(1, y, 4));
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (b.get(1 + side.getStepX(), 4, 4 + side.getStepZ()) != null && side == Direction.SOUTH) {
                b.set(1, 4, 5, s(Blocks.AIR));
            }
        }
        b.set(1, top + 1, 4, Ornaments.WEATHERED.at(1, top + 1, 4));
        Ornaments.smoke(b, 1, top + 2, 4);
        Ornaments.hearth(b, 1, 1, 3, Direction.NORTH, Ornaments.WEATHERED);
        // innen unten: Treppe links, Tisch, Küche
        b.flight(-2, 1, -1, Direction.SOUTH, 4, Blocks.SPRUCE_STAIRS);
        b.set(-2, 1, 0, barrel(Direction.UP));
        b.set(-2, 1, 1, barrel(Direction.UP));
        b.fill(-2, 1, 2, -2, 2, 2, barrel(Direction.UP));
        b.set(2, 1, -2, ModBlocks.OAK_TABLE.get());
        b.set(2, 1, -1, seat(ModBlocks.OAK_CHAIR.get(), Direction.NORTH));
        b.set(1, 1, -2, seat(ModBlocks.OAK_CHAIR.get(), Direction.EAST));
        b.set(2, 2, -2, s(Blocks.POTTED_OXEYE_DAISY));
        b.set(2, 1, 1, waterCauldron());
        b.set(2, 1, 0, s(Blocks.CRAFTING_TABLE));
        b.set(-1, 1, 2, facing(Blocks.SMOKER, Direction.NORTH));
        b.hangingLantern(0, 3, 0, Blocks.LANTERN);
        // oben: zwei Betten unter dem Dach, Truhe, Schreibtisch, Geländer am Treppenloch
        for (int z = -1; z <= 1; z++) {
            b.set(-1, 5, z, s(Blocks.SPRUCE_FENCE));
        }
        b.set(-2, 5, -2, s(Blocks.SPRUCE_FENCE));
        b.bed(2, 5, 2, Blocks.BED.blue(), Direction.SOUTH);
        b.bed(3, 5, 2, Blocks.BED.blue(), Direction.SOUTH);
        b.chestAt(0, 5, 3, Direction.NORTH);
        b.set(-1, 5, 3, barrel(Direction.UP));
        b.set(-1, 6, 3, Ornaments.candles(3));
        b.set(3, 5, -3, ModBlocks.OAK_TABLE.get());
        b.set(3, 5, -2, seat(ModBlocks.OAK_CHAIR.get(), Direction.NORTH));
        b.set(3, 6, -3, Ornaments.candles(1));
        b.fill(-3, 5, -3, -3, 6, -3, s(Blocks.BOOKSHELF));
        Ornaments.rug(b, 0, 5, -1, 2, 1, Blocks.CARPET.lightBlue());
        b.fill(-3, 8, 0, 3, 8, 0, beam(Direction.Axis.X));
        b.hangingLantern(0, 7, 0, Blocks.LANTERN);
        // vor dem Haus
        b.yard(-4, -7, 4, -4);
        Ornaments.path(b, 0, -7, 0, -4, Ornaments.PATH);
        Ornaments.shrubs(b, Blocks.OAK_LEAVES, -3, -5, 3, -5, 4, -4);
        b.set(-3, 0, -6, Blocks.OXEYE_DAISY);
        b.set(3, 0, -6, Blocks.POPPY);
        b.set(-4, 0, -4, barrel(Direction.UP));
        step(b, 0, -4, Direction.SOUTH, ModBlocks.MEDIEVAL_STONE.stairs().get());
        b.entranceAt(0, 0, -8);
        b.workAt(0, 1, -1);
        b.anchor("camera", -1, 1, -2).anchor("look", 1, 1, 3);
        b.anchor("camera2", 1, 5, -3).anchor("look2", 2, 5, 3);
    }

    // =====================================================================================
    // Haus mit Turm
    // =====================================================================================

    /**
     * Haus mit Turm: ein helles Kalksteinhaus unter rotem Dach, vorn links ein kleiner Turm mit spitzem Schieferhelm. Durch den Turm geht es
     * ins Haus, über eine Leiter in die Turmstube mit Büchern und einem Ausblick nach allen Seiten.
     */
    static void turret(PlanBuilder b) {
        BuildingSet roof = ModBlocks.RED_ROOF_TILES;
        BuildingSet slate = ModBlocks.DARK_SLATE_SHINGLES;
        Trim trim = new Trim(Blocks.DARK_OAK_STAIRS, s(Blocks.DARK_OAK_PLANKS), roof.slab().get(), 1);
        Facade f = new Facade(b).shutters(ModBlocks.RED_SHUTTERS.get());
        Block shutter = ModBlocks.RED_SHUTTERS.get();
        b.footing(-2, -3, 5, 3, fieldstone());
        b.footing(-6, -5, -2, -1, fieldstone());
        plinth(b, -2, -3, 5, 3, Ornaments.FIELD);
        plinth(b, -6, -5, -2, -1, Ornaments.FIELD);
        b.fill(-1, 0, -2, 4, 0, 2, planks());
        b.fill(-5, 0, -4, -3, 0, -2, planks());
        // das Haus
        f.front(-3, -2, 4, "========", "SLLoLLLS", "SLLoLLLS", "SLLSLLLS");
        f.back(3, -2, 4, "========", "SLoLLoLS", "SLoLLoLS", "SLSLLSLS");
        f.left(-2, -3, 4, "=======", "SLLoLLS", "SLLoLLS", "SLLSLLS");
        f.right(5, -3, 4, "=======", "SLLLLLS", "SLLLLLS", "SLLLLLS");
        b.air(-1, 1, -2, 4, 4, 2);
        b.roof(RoofShape.GABLE_X, -2, -3, 5, 3, 5, roof, frame(), trim);
        b.dormer(Direction.NORTH, 3, 1, -3, 3, 7, roof, frame(), pane(), Ornaments.small(trim));
        int top = b.roofs();
        b.set(-2, 6, 1, pane());
        b.set(-2, 7, 0, pane());
        // der Turm: unten Quader, oben Fachwerk auf einem Gesims
        for (int y = 1; y <= 4; y++) {
            for (int i = 0; i < 5; i++) {
                boolean corner = i == 0 || i == 4;
                for (int[] p : new int[][] {{-6 + i, -5}, {-6 + i, -1}, {-6, -5 + i}, {-2, -5 + i}}) {
                    b.set(p[0], y, p[1], corner ? stone() : Ornaments.LIME.at(p[0], y, p[1]));
                }
            }
        }
        b.air(-5, 1, -4, -3, 4, -2);
        b.ring(-6, -5, -2, -1, 5, 5, stone());
        b.fill(-5, 5, -4, -3, 5, -2, planks());
        f.front(-5, -6, 9, "|===|", "|/o/|", "|fof|", "|===|").back(-1, -6, 9, "|===|", "|/o/|", "|fof|", "|===|");
        f.left(-6, -5, 9, "|===|", "|/o/|", "|fof|", "|===|").right(-2, -5, 9, "|===|", "|/o/|", "|fof|", "|===|");
        b.air(-5, 6, -4, -3, 9, -2);
        b.roof(RoofShape.HIP, -6, -5, -2, -1, 10, 2, 2, slate, frame());
        int spire = b.roofs();
        b.set(-4, spire + 1, -3, s(Blocks.SPRUCE_FENCE));
        b.set(-4, spire + 2, -3, s(Blocks.LIGHTNING_ROD.weathering().unaffected()));
        for (int[] c : new int[][] {{-4, -6, 0}, {-4, 0, 1}, {-7, -3, 2}}) {
            Direction out = c[2] == 0 ? Direction.NORTH : c[2] == 1 ? Direction.SOUTH : Direction.WEST;
            b.set(c[0], 5, c[1], PlanBuilder.stairs(ModBlocks.MEDIEVAL_STONE.stairs().get(), out.getOpposite(), Half.TOP));
        }
        // Turmtür unter einem Steinbogen, Durchgang ins Haus, Leiter in die Turmstube
        b.door(-4, 1, -5, ModBlocks.CASTLE_DOOR.get(), Direction.SOUTH);
        b.set(-4, 3, -5, s(Blocks.CHISELED_STONE_BRICKS));
        bracketLantern(b, -5, 2, -5, Direction.NORTH, Blocks.LANTERN);
        b.set(-6, 2, -3, pane());
        b.set(-6, 3, -3, pane());
        b.air(-2, 1, -2, -2, 2, -2);
        b.set(-2, 3, -2, stone());
        for (int y = 1; y <= 5; y++) {
            b.set(-5, y, -2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        }
        b.set(-3, 1, -4, barrel(Direction.UP));
        b.set(-3, 2, -4, s(Blocks.POTTED_FERN));
        // Turmstube
        b.fill(-3, 6, -2, -3, 7, -2, s(Blocks.BOOKSHELF));
        b.set(-3, 6, -4, facing(Blocks.LECTERN, Direction.WEST));
        b.set(-5, 6, -4, ModBlocks.OAK_TABLE.get());
        b.set(-5, 7, -4, Ornaments.candles(3));
        b.hangingLantern(-4, 9, -3, Blocks.LANTERN);
        b.set(-4, 10, -3, beam(Direction.Axis.X));
        b.set(-5, 10, -3, beam(Direction.Axis.X));
        b.set(-3, 10, -3, beam(Direction.Axis.X));
        // Kamin an der rechten Giebelwand
        Ornaments.breast(b, Direction.EAST, 0, 5, 0, 3, top + 1, Ornaments.BRICK, Blocks.BRICK_STAIRS);
        Ornaments.hearth(b, 5, 1, 0, Direction.WEST, Ornaments.BRICK);
        // Fensterläden und Blumen
        window(b, 1, 2, -3, 2, Direction.NORTH, Direction.EAST, shutter);
        window(b, 0, 2, 3, 2, Direction.SOUTH, Direction.EAST, shutter);
        window(b, 3, 2, 3, 2, Direction.SOUTH, Direction.EAST, shutter);
        flowerBox(b, 1, 1, -3, 1, Direction.EAST, Direction.NORTH, ModBlocks.GARDEN_ROSE.get());
        // die Stube
        b.bed(-1, 1, 1, Blocks.BED.yellow(), Direction.SOUTH);
        b.bed(0, 1, 1, Blocks.BED.yellow(), Direction.SOUTH);
        b.chestAt(1, 1, 2, Direction.NORTH);
        b.set(2, 1, 2, barrel(Direction.UP));
        b.set(3, 1, 2, facing(Blocks.FURNACE, Direction.NORTH));
        b.set(4, 1, 2, waterCauldron());
        b.set(4, 1, -2, s(Blocks.CRAFTING_TABLE));
        b.set(1, 1, -1, ModBlocks.OAK_TABLE.get());
        b.set(2, 1, -1, ModBlocks.OAK_TABLE.get());
        b.set(1, 1, -2, seat(ModBlocks.OAK_BENCH.get(), Direction.SOUTH));
        b.set(2, 1, -2, seat(ModBlocks.OAK_BENCH.get(), Direction.SOUTH));
        b.set(2, 2, -1, s(Blocks.POTTED_BLUE_ORCHID));
        b.set(1, 2, -1, Ornaments.candles(2));
        Ornaments.rug(b, 1, 1, 0, 3, 0, Blocks.CARPET.yellow());
        b.fill(-1, 5, 0, 4, 5, 0, beam(Direction.Axis.X));
        b.hangingLantern(1, 4, 0, Blocks.LANTERN);
        // vor dem Haus: Weg, Büsche, ein Rosenbeet im Winkel
        b.yard(-1, -5, 5, -4);
        Ornaments.bed(b, 2, -5, 4, -5, ModBlocks.GARDEN_ROSE.get(), Blocks.OXEYE_DAISY);
        Ornaments.shrubs(b, Blocks.OAK_LEAVES, -1, -4, 5, -4, 3, -4);
        step(b, -4, -6, Direction.SOUTH, ModBlocks.LIMESTONE_BRICKS.stairs().get());
        b.entranceAt(-4, 0, -7);
        b.workAt(0, 1, 0);
        b.anchor("camera", 4, 1, 1).anchor("look", -1, 1, -1);
        b.anchor("camera2", -5, 6, -3).anchor("look2", -3, 6, -2);
    }

    // =====================================================================================
    // Blockhaus
    // =====================================================================================

    /**
     * Blockhaus: dicke Fichtenstämme, deren Enden sich an den Ecken überkreuzen, auf einem Sockel aus Feldstein; ein Schindeldach, das vorn
     * weit über eine Veranda reicht, ein Kamin aus Feldstein, ein Holzstoß an der Seite und ein Hackklotz im Hof.
     */
    static void logCabin(PlanBuilder b) {
        BuildingSet roof = ModBlocks.WOODEN_SHINGLES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), roof.slab().get(), 1);
        b.footing(-4, -5, 4, 3, fieldstone());
        plinth(b, -4, -5, 4, 3, Ornaments.FIELD);
        b.fill(-3, 0, -4, 3, 0, 2, planks());
        for (int y = 1; y <= 4; y++) {
            for (int z : new int[] {-2, 3}) {
                b.fill((y & 1) == 1 ? -5 : -4, y, z, (y & 1) == 1 ? 5 : 4, y, z, PlanBuilder.log(Blocks.SPRUCE_LOG, Direction.Axis.X));
            }
            for (int x : new int[] {-4, 4}) {
                b.fill(x, y, (y & 1) == 0 ? -3 : -1, x, y, (y & 1) == 0 ? 4 : 2, PlanBuilder.log(Blocks.SPRUCE_LOG, Direction.Axis.Z));
            }
        }
        b.air(-3, 1, -1, 3, 4, 2);
        BlockState boards = PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y);
        b.roof(RoofShape.GABLE_Z, -4, -5, 4, 3, 5, roof, boards, trim);
        int top = b.roofs();
        // vorn ist der Giebel offen bis zur Hauswand: ein Sprengwerk aus Balken
        for (int x = -3; x <= 3; x++) {
            for (int y = 6; y < b.roofTop(x, -5); y++) {
                b.set(x, y, -5, s(Blocks.AIR));
            }
        }
        b.fill(-4, 5, -5, 4, 5, -5, beam(Direction.Axis.X));
        b.fill(0, 6, -5, 0, b.roofTop(0, -5) - 1, -5, beam(Direction.Axis.Y));
        b.upToRoof(-3, -2, 3, -2, 5, boards);
        b.fill(0, 6, -2, 0, 7, -2, pane());
        b.fill(0, 6, 3, 0, 7, 3, pane());
        for (int x : new int[] {-4, 4}) {
            b.fill(x, 1, -5, x, 4, -5, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
            b.fill(x, 5, -4, x, 5, -3, beam(Direction.Axis.Z));
            b.set(x, 1, -4, s(Blocks.SPRUCE_FENCE));
        }
        for (int x : new int[] {-1, 1}) {
            b.fill(x, 1, -5, x, 4, -5, s(Blocks.SPRUCE_FENCE));
        }
        for (int x : new int[] {-3, -2, 2, 3}) {
            b.set(x, 1, -5, s(Blocks.SPRUCE_FENCE));
        }
        b.door(0, 1, -2, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        for (int x : new int[] {-2, 2}) {
            b.fill(x, 2, -2, x, 3, -2, pane());
        }
        b.set(-2, 2, 3, pane());
        b.set(2, 2, 3, pane());
        b.set(4, 2, 1, pane());
        b.set(4, 2, -1, pane());
        Ornaments.chainLantern(b, 0, 5, -4, 0, Blocks.LANTERN);
        b.set(0, 5, -4, beam(Direction.Axis.X));
        b.fill(-3, 5, -4, 3, 5, -4, beam(Direction.Axis.X));
        b.set(-3, 1, -3, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.set(3, 1, -3, barrel(Direction.UP));
        b.set(3, 2, -3, s(Blocks.POTTED_FERN));
        // Kamin links
        Ornaments.breast(b, Direction.WEST, 0, -4, 0, 3, top + 1, Ornaments.FIELD, ModBlocks.ROUGH_FIELDSTONE.stairs().get());
        Ornaments.hearth(b, -4, 1, 0, Direction.EAST, Ornaments.FIELD);
        // innen
        b.bed(3, 1, 1, Blocks.BED.brown(), Direction.SOUTH);
        b.bed(2, 1, 1, Blocks.BED.brown(), Direction.SOUTH);
        b.chestAt(1, 1, 2, Direction.NORTH);
        b.set(-3, 1, 2, facing(Blocks.FURNACE, Direction.NORTH));
        b.set(-2, 1, 2, barrel(Direction.UP));
        b.set(-1, 1, 2, s(Blocks.CRAFTING_TABLE));
        b.set(-1, 1, 0, ModBlocks.OAK_TABLE.get());
        b.set(-1, 2, 0, Ornaments.candles(3));
        b.set(-2, 1, 0, seat(ModBlocks.OAK_CHAIR.get(), Direction.EAST));
        b.set(-1, 1, 1, seat(ModBlocks.OAK_CHAIR.get(), Direction.NORTH));
        b.set(3, 1, -1, barrel(Direction.UP));
        Ornaments.rug(b, 0, 1, 0, 2, 0, Blocks.CARPET.brown());
        b.fill(-3, 5, 1, 3, 5, 1, beam(Direction.Axis.X));
        b.hangingLantern(0, 4, 1, Blocks.LANTERN);
        // Hof: Holzstoß rechts unter der Traufe, Hackklotz, Büsche
        b.yard(5, -4, 6, 3);
        Ornaments.woodpileZ(b, 5, -1, 3, 0, 2);
        b.set(6, 0, -3, PlanBuilder.log(Blocks.STRIPPED_OAK_LOG, Direction.Axis.Y));
        Ornaments.shrubs(b, Blocks.SPRUCE_LEAVES, -5, -4, -5, 3, 5, -4);
        step(b, 0, -6, Direction.SOUTH, Blocks.SPRUCE_STAIRS);
        b.entranceAt(0, 0, -7);
        b.workAt(0, 1, -1);
        b.anchor("camera", 3, 1, 0).anchor("look", -4, 1, 0);
        b.anchor("camera2", -2, 1, -1).anchor("look2", 3, 1, 2);
    }
}
