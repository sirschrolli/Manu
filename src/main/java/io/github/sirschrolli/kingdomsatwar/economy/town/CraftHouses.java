package io.github.sirschrolli.kingdomsatwar.economy.town;

import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.barrel;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.beam;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.bracketLantern;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.doubleChest;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.facing;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.fieldstone;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.flowerBox;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.frame;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.lanternPost;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.litCampfire;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.openTrapdoor;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.pane;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.planks;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.s;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.seat;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.step;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.stone;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.wallBanner;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.waterCauldron;
import static io.github.sirschrolli.kingdomsatwar.economy.town.CountryHouses.plinth;

import io.github.sirschrolli.kingdomsatwar.economy.town.PlanBuilder.RoofShape;
import io.github.sirschrolli.kingdomsatwar.economy.town.PlanBuilder.Trim;
import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Die Werkstätten und Höfe seit 1.0 Beta 17: Holzfäller, Lager, Schmiede, Brunnen und Markt. Wie bei {@link Blueprints}: vorn ist −z, y = 0
 * ist der Fußboden eine Lage über dem Gelände.
 */
final class CraftHouses {
    private CraftHouses() {}

    private static BlockState logY(Block log) {
        return PlanBuilder.log(log, Direction.Axis.Y);
    }

    private static BlockState logX(Block log) {
        return PlanBuilder.log(log, Direction.Axis.X);
    }

    private static BlockState logZ(Block log) {
        return PlanBuilder.log(log, Direction.Axis.Z);
    }

    // =====================================================================================
    // Holzfäller: Sägehof
    // =====================================================================================

    /**
     * Sägehof (1 Bett): links ein kleines Blockhaus mit Kamin, rechts unter einem weit überstehenden Schleppdach die offene Sägehalle mit
     * einem Stamm auf dem Sägebock, davor Holzstöße, Hackklotz und ein Bretterstapel, hinten die Setzlinge.
     */
    static void sawmillYard(PlanBuilder b) {
        BuildingSet roof = ModBlocks.WOODEN_SHINGLES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), roof.slab().get(), 1);
        b.footing(-5, -2, 0, 3, fieldstone());
        plinth(b, -5, -2, 0, 3, Ornaments.FIELD);
        b.fill(-4, 0, -1, -1, 0, 2, planks());
        // das Blockhaus
        for (int y = 1; y <= 3; y++) {
            boolean odd = (y & 1) == 1;
            for (int z : new int[] {-2, 3}) {
                b.fill(odd ? -6 : -5, y, z, odd ? 1 : 0, y, z, logX(Blocks.SPRUCE_LOG));
            }
            for (int x : new int[] {-5, 0}) {
                b.fill(x, y, odd ? -1 : -3, x, y, odd ? 2 : 4, logZ(Blocks.SPRUCE_LOG));
            }
        }
        b.air(-4, 1, -1, -1, 3, 2);
        // ein gemeinsames Dach: First über dem Haus, die rechte Seite läuft als Schleppdach über die Sägehalle
        b.roof(RoofShape.GABLE_Z, -5, -2, 5, 3, 4, roof, logY(Blocks.STRIPPED_SPRUCE_LOG), trim);
        int top = b.roofs();
        b.fill(0, 6, -2, 0, 7, -2, pane());
        b.fill(0, 6, 3, 0, 7, 3, pane());
        b.upToRoof(0, -1, 0, 2, 4, logY(Blocks.STRIPPED_SPRUCE_LOG));
        // die Sägehalle: Pfosten, Rähm, Knaggen
        for (int z : new int[] {-2, 3}) {
            b.fill(5, 0, z, 5, 3, z, logY(Blocks.STRIPPED_SPRUCE_LOG));
            b.fill(1, 4, z, 5, 4, z, beam(Direction.Axis.X));
            b.set(4, 3, z, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.EAST, Half.TOP));
        }
        b.set(1, 3, -2, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.WEST, Half.TOP));
        b.fill(5, 4, -1, 5, 4, 2, beam(Direction.Axis.Z));
        b.fill(-5, 4, -2, 0, 4, -2, beam(Direction.Axis.X));
        b.fill(-5, 4, 3, 0, 4, 3, beam(Direction.Axis.X));
        b.yard(1, -5, 7, 4);
        b.yard(-6, -5, 0, -3);
        for (int x = 1; x <= 5; x++) {
            for (int z = -2; z <= 3; z++) {
                b.set(x, -1, z, s(((x * 5 + z * 3) & 3) == 0 ? Blocks.PODZOL : Blocks.COARSE_DIRT));
            }
        }
        // Säge mit einem Stamm auf Böcken, Truhe, Schleifstein, Bretter
        b.set(3, 0, 0, facing(Blocks.STONECUTTER, Direction.EAST));
        b.set(2, 0, 0, s(Blocks.SPRUCE_FENCE));
        b.set(4, 0, 0, s(Blocks.SPRUCE_FENCE));
        b.set(2, 1, 0, logX(Blocks.OAK_LOG));
        b.set(4, 1, 0, logX(Blocks.OAK_LOG));
        b.chestAt(1, 0, 2, Direction.EAST);
        b.set(2, 0, 3, s(Blocks.GRINDSTONE));
        b.fill(4, 0, 3, 4, 1, 3, s(Blocks.OAK_PLANKS));
        b.set(4, 2, 3, PlanBuilder.slab(Blocks.OAK_SLAB, SlabType.BOTTOM));
        b.set(3, 0, 3, s(Blocks.SPRUCE_PLANKS));
        b.set(3, 1, 3, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
        b.fill(1, 5, 1, 3, 5, 1, beam(Direction.Axis.X));
        b.hangingLantern(2, 4, 1, Blocks.LANTERN);
        // Haus: Tür, Fenster, Kamin links, Bett, Werkbank
        b.door(-3, 1, -2, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        b.set(-1, 2, -2, pane());
        b.set(-2, 2, 3, pane());
        b.door(0, 1, 0, Blocks.SPRUCE_DOOR, Direction.EAST);
        b.set(1, 0, 0, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.WEST, Half.BOTTOM));
        Ornaments.breast(b, Direction.WEST, 1, -5, 0, 2, top - 1, Ornaments.FIELD, ModBlocks.ROUGH_FIELDSTONE.stairs().get());
        Ornaments.hearth(b, -5, 1, 1, Direction.EAST, Ornaments.FIELD);
        b.bed(-2, 1, 2, Blocks.BED.green(), Direction.EAST);
        b.set(-3, 1, 2, barrel(Direction.UP));
        b.set(-3, 2, 2, Ornaments.candles(2));
        b.set(-1, 1, -1, s(Blocks.CRAFTING_TABLE));
        b.set(-4, 1, -1, barrel(Direction.UP));
        b.fill(-4, 4, 0, -1, 4, 0, beam(Direction.Axis.X));
        b.hangingLantern(-3, 3, 0, Blocks.LANTERN);
        step(b, -3, -3, Direction.SOUTH, Blocks.SPRUCE_STAIRS);
        bracketLantern(b, -4, 2, -2, Direction.NORTH, Blocks.LANTERN);
        // der Hof: Holzstöße, Hackklotz
        Ornaments.woodpileZ(b, 7, -1, 3, 0, 3);
        Ornaments.woodpileX(b, -4, 3, 5, 0, 2);
        b.set(0, 0, -5, logY(Blocks.STRIPPED_OAK_LOG));
        Ornaments.shrubs(b, Blocks.SPRUCE_LEAVES, -6, -4, -5, -3, 6, 4);
        Blueprints.grove(b, Blocks.SPRUCE_SAPLING, Blocks.OAK_SAPLING, Blocks.SPRUCE_SAPLING);
        b.workAt(3, 0, -1);
        b.entranceAt(-3, 0, -5);
        b.anchor("camera", 4, 0, -4).anchor("look", 2, 1, 1);
        b.anchor("camera2", -1, 1, 0).anchor("look2", -5, 1, 1);
    }

    // =====================================================================================
    // Holzfäller: Nurdachhütte
    // =====================================================================================

    /**
     * Nurdachhütte (1 Bett): ein steiles Dach, das bis fast auf den Boden reicht, mit Moos auf den Schindeln; vorn ein Giebel aus Brettern
     * mit Tür, Fenstern und einer kleinen Veranda, hinten ein Kamin. Rundum Holzstöße, Pilze und die Setzlinge des Försters.
     */
    static void forester(PlanBuilder b) {
        BuildingSet roof = ModBlocks.WOODEN_SHINGLES;
        Trim trim = new Trim(Blocks.DARK_OAK_STAIRS, s(Blocks.DARK_OAK_PLANKS), null, 2);
        b.footing(-3, -2, 3, 3, fieldstone());
        plinth(b, -3, -2, 3, 3, Ornaments.FIELD);
        b.fill(-2, 0, -4, 2, 0, 2, planks());
        b.fill(-2, 1, -2, 2, 8, -2, logY(Blocks.STRIPPED_SPRUCE_LOG));
        b.fill(-2, 1, 3, 2, 8, 3, logY(Blocks.STRIPPED_SPRUCE_LOG));
        // das Dach beginnt auf dem Sockel und steigt doppelt so steil
        b.roof(RoofShape.GABLE_Z, -3, -2, 3, 3, 1, 2, 2, roof, logY(Blocks.STRIPPED_SPRUCE_LOG), trim);
        int top = b.roofs();
        for (int z : new int[] {-2, 3}) {
            for (int x = -3; x <= 3; x++) {
                for (int y = b.roofTop(x, z) + 1; y <= 9; y++) {
                    b.set(x, y, z, s(Blocks.AIR));
                }
            }
        }
        b.air(-1, 1, -1, 1, 5, 2);
        b.air(-2, 1, -1, 2, 2, 2);
        // ein Zwischenbalken trennt Stube und Spitze, daran die Laterne
        b.fill(-1, 5, 0, 1, 5, 0, beam(Direction.Axis.X));
        b.hangingLantern(0, 4, 0, Blocks.LANTERN);
        // vorn: Tür, Fenster, Veranda mit Geländer
        b.door(0, 1, -2, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        b.set(-1, 5, -2, pane());
        b.set(0, 5, -2, pane());
        b.set(1, 5, -2, pane());
        b.set(0, 6, -2, pane());
        b.set(-1, 4, -2, beam(Direction.Axis.X));
        b.set(0, 4, -2, beam(Direction.Axis.X));
        b.set(1, 4, -2, beam(Direction.Axis.X));
        b.footing(-3, -4, 3, -3, fieldstone());
        b.fill(-3, 0, -4, 3, 0, -3, s(Blocks.SPRUCE_PLANKS));
        for (int x : new int[] {-3, 3}) {
            b.fill(x, 1, -4, x, 1, -3, s(Blocks.SPRUCE_FENCE));
        }
        for (int x : new int[] {-2, 2}) {
            b.set(x, 1, -4, s(Blocks.SPRUCE_FENCE));
        }
        b.set(-2, 1, -3, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.set(2, 1, -3, barrel(Direction.UP));
        b.set(2, 2, -3, s(Blocks.POTTED_FERN));
        b.standingLantern(-3, 2, -4, Blocks.LANTERN);
        // Moos auf den Schindeln
        for (int[] m : new int[][] {{-3, 1}, {-2, 0}, {3, 2}, {2, -1}, {-1, 2}}) {
            int y = b.roofTop(m[0], m[1]) + 1;
            if (b.get(m[0], y, m[1]) == null) {
                b.set(m[0], y - 1, m[1], s(Blocks.MOSS_BLOCK));
            }
        }
        // Kamin in der Rückwand
        Ornaments.breast(b, Direction.SOUTH, 0, 3, 0, 3, top + 1, Ornaments.FIELD, ModBlocks.ROUGH_FIELDSTONE.stairs().get());
        Ornaments.hearth(b, 0, 1, 3, Direction.NORTH, Ornaments.FIELD);
        // innen
        b.bed(-2, 1, 1, Blocks.BED.lime(), Direction.SOUTH);
        b.chestAt(2, 1, 2, Direction.WEST);
        b.set(2, 1, 1, s(Blocks.CRAFTING_TABLE));
        b.set(2, 1, 0, barrel(Direction.UP));
        b.set(-2, 1, -1, barrel(Direction.UP));
        b.set(-2, 2, -1, Ornaments.candles(2));
        Ornaments.rug(b, -1, 1, 0, 1, 1, Blocks.CARPET.green());
        // draußen: Holzstöße unter der Traufe, Pilze, Hackklotz
        b.yard(-6, -5, 6, 4);
        b.fill(-3, -1, -5, 3, -1, -5, s(Blocks.GRASS_BLOCK));
        Ornaments.woodpileZ(b, 5, -1, 2, 0, 2);
        Ornaments.woodpileZ(b, -5, 0, 2, 0, 2);
        b.set(5, 0, -4, logY(Blocks.STRIPPED_OAK_LOG));
        b.set(-5, 0, -3, s(Blocks.POTTED_RED_MUSHROOM));
        Ornaments.path(b, 0, -5, 0, -5, Ornaments.PATH);
        Ornaments.shrubs(b, Blocks.SPRUCE_LEAVES, -6, 3, 6, 3, -4, -4, 6, -5);
        Blueprints.grove(b, Blocks.BIRCH_SAPLING, Blocks.SPRUCE_SAPLING, Blocks.OAK_SAPLING);
        step(b, 0, -5, Direction.SOUTH, Blocks.SPRUCE_STAIRS);
        b.workAt(4, 0, -4);
        b.entranceAt(0, 0, -6);
        b.anchor("camera", 1, 1, -1).anchor("look", -1, 1, 3);
    }

    // =====================================================================================
    // Lager: Speicher mit Kran
    // =====================================================================================

    /**
     * Speicher mit Kran: ein hohes Haus aus Feldstein und Fachwerk. Unten ein breites Tor zwischen zwei Laternen, oben unter dem steilen
     * Giebel die Ladeluke mit dem Kranbalken, an dessen Kette gerade ein Fass hängt. Innen Truhen und Fässer an den Wänden, eine Treppe
     * führt auf den Speicherboden.
     */
    static void craneStore(PlanBuilder b) {
        BuildingSet roof = ModBlocks.BROWN_ROOF_TILES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), roof.slab().get(), 1);
        Facade f = new Facade(b);
        b.footing(-4, -4, 4, 5, fieldstone());
        plinth(b, -4, -4, 4, 5, Ornaments.FIELD);
        b.fill(-3, 0, -3, 3, 0, 4, planks());
        // unten Mauerwerk mit einem breiten Tor, oben Fachwerk
        f.front(-4, -4, 4, "S#=====#S", "S#|___|#S", "S#|___|#S", "S#|___|#S");
        f.back(5, -4, 4, "S#######S", "S#o###o#S", "S#######S", "S#######S");
        f.left(-4, -4, 4, "S########S", "S##o##o##S", "S########S", "S########S");
        f.right(4, -4, 4, "S########S", "S##o##o##S", "S########S", "S########S");
        b.air(-3, 1, -3, 3, 4, 4);
        b.fill(-4, 5, -5, 4, 5, 5, planks());
        f.front(-5, -4, 4, "^       ^");
        f.front(-5, -4, 8, "|=======|", "|/f___f/|", "|ff___ff|").back(5, -4, 8, "|=======|", "|/off|o/|", "|fffffff|");
        f.left(-4, -5, 8, "|=========|", "|/ofxofxo/|", "|fffffffff|").right(4, -5, 8, "|=========|", "|/ofxofxo/|", "|fffffffff|");
        b.air(-3, 6, -4, 3, 8, 4);
        b.roof(RoofShape.GABLE_Z, -4, -5, 4, 5, 9, roof, frame(), trim);
        int top = b.roofs();
        // Ladeluke mit Geländer, Kranbalken mit Kette und Fass
        b.fill(-1, 6, -5, 1, 6, -5, s(Blocks.SPRUCE_FENCE));
        b.fill(-3, 9, -5, 3, 9, -5, beam(Direction.Axis.X));
        b.fill(0, 11, -5, 0, 12, -5, pane());
        b.fill(0, 11, 5, 0, 12, 5, pane());
        for (int z = -8; z <= -5; z++) {
            b.set(0, 10, z, logZ(Blocks.STRIPPED_DARK_OAK_LOG));
        }
        b.set(0, 9, -6, PlanBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, Half.TOP));
        b.fill(0, 6, -8, 0, 9, -8, s(Blocks.IRON_CHAIN));
        b.set(0, 5, -8, barrel(Direction.UP));
        bracketLantern(b, -2, 3, -4, Direction.NORTH, Blocks.LANTERN);
        bracketLantern(b, 2, 3, -4, Direction.NORTH, Blocks.LANTERN);
        // innen unten: links Doppeltruhen, rechts Fässer, hinten die Treppe
        doubleChest(b, -3, 1, -2, Direction.EAST);
        doubleChest(b, -3, 1, 0, Direction.EAST);
        b.chest(-3, 1, -2);
        for (int z = -3; z <= 1; z++) {
            b.fill(3, 1, z, 3, 2, z, barrel(Direction.WEST));
        }
        b.set(-3, 1, -3, barrel(Direction.EAST));
        b.flight(-2, 1, 4, Direction.EAST, 5, Blocks.SPRUCE_STAIRS);
        b.fill(0, 1, 4, 0, 2, 4, barrel(Direction.NORTH));
        b.fill(1, 1, 4, 1, 3, 4, barrel(Direction.NORTH));
        b.fill(2, 1, 4, 2, 4, 4, planks());
        for (int x : new int[] {-1, 1}) {
            b.fill(x, 1, 2, x, 4, 2, logY(Blocks.STRIPPED_SPRUCE_LOG));
        }
        b.hangingLantern(0, 4, -1, Blocks.LANTERN);
        b.hangingLantern(0, 4, 3, Blocks.LANTERN);
        // oben: Säcke, Heu, Fässer, Geländer am Treppenloch
        for (int x = -2; x <= 1; x++) {
            b.set(x, 6, 3, s(Blocks.SPRUCE_FENCE));
        }
        b.set(-3, 6, 4, s(Blocks.SPRUCE_FENCE));
        b.fill(-3, 6, -2, -3, 7, 1, s(Blocks.HAY_BLOCK));
        b.fill(-2, 6, 0, -2, 6, 1, s(Blocks.HAY_BLOCK));
        doubleChest(b, 3, 6, 0, Direction.WEST);
        b.fill(3, 6, -4, 3, 7, -3, barrel(Direction.WEST));
        b.set(3, 6, -2, s(Blocks.WOOL.white()));
        b.set(-3, 6, -4, s(Blocks.WOOL.brown()));
        b.fill(-3, 9, 0, 3, 9, 0, beam(Direction.Axis.X));
        b.hangingLantern(0, 8, 0, Blocks.LANTERN);
        // vor dem Tor: Pflaster, eine Karre mit Heu, Fässer, eine Waage
        b.yard(-5, -8, 5, -5);
        for (int x = -2; x <= 2; x++) {
            for (int z = -8; z <= -5; z++) {
                b.set(x, -1, z, Ornaments.PAVING.at(x, -1, z));
            }
        }
        for (int x = -1; x <= 1; x++) {
            step(b, x, -5, Direction.SOUTH, ModBlocks.MEDIEVAL_STONE.stairs().get());
        }
        cart(b, 3, 0, -7);
        b.set(-4, 0, -5, barrel(Direction.UP));
        b.set(-4, 1, -5, barrel(Direction.UP));
        b.set(-3, 0, -5, barrel(Direction.NORTH));
        b.set(-5, 0, -5, s(Blocks.HAY_BLOCK));
        b.workAt(0, 1, -2);
        b.entranceAt(1, 0, -9);
        b.anchor("camera", 1, 1, -3).anchor("look", -2, 1, 4);
        b.anchor("camera2", 1, 6, -3).anchor("look2", -2, 6, 3);
    }

    /** Der Schmiedehof unter roten Ziegeln, spiegelverkehrt, das Haus dahinter ockerfarben verputzt. */
    static void forgeCourtRed(PlanBuilder b) {
        Paint.variant(CraftHouses::forgeCourt, true, new Paint().set(ModBlocks.DARK_SLATE_SHINGLES, ModBlocks.RED_ROOF_TILES)
                .plaster(ModBlocks.CLAY_PLASTER).swap(Blocks.BED.gray(), Blocks.BED.red())).accept(b);
    }

    /** Derselbe Speicher, spiegelverkehrt: unten heller Kalkstein, oben Schiefer. */
    static void craneStoreSlate(PlanBuilder b) {
        Paint.variant(CraftHouses::craneStore, true, new Paint().set(ModBlocks.BROWN_ROOF_TILES, ModBlocks.DARK_SLATE_SHINGLES)
                .swap(ModBlocks.ROUGH_FIELDSTONE.base().get(), ModBlocks.LIMESTONE_BRICKS.base().get())
                .swap(Blocks.COBBLESTONE, ModBlocks.LIMESTONE_BRICKS.base().get()).swap(ModBlocks.MOSSY_WALL_STONES.base().get(), Blocks.CALCITE)
                .swap(Blocks.STONE, ModBlocks.HEWN_SANDSTONE.base().get())).accept(b);
    }

    /** Ein Handkarren entlang x: eine Ladefläche aus Platten auf zwei Rädern, vorn die Deichsel, darauf Heu und ein Fass. */
    static void cart(PlanBuilder b, int x, int y, int z) {
        for (int i = 0; i <= 2; i++) {
            b.set(x + i, y, z, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
        }
        b.set(x, y + 1, z, s(Blocks.HAY_BLOCK));
        b.set(x + 1, y + 1, z, barrel(Direction.UP));
        b.set(x + 1, y, z - 1, openTrapdoor(Blocks.DARK_OAK_TRAPDOOR, Direction.NORTH));
        b.set(x + 1, y, z + 1, openTrapdoor(Blocks.DARK_OAK_TRAPDOOR, Direction.SOUTH));
        b.set(x - 1, y, z, s(Blocks.SPRUCE_FENCE));
    }

    // =====================================================================================
    // Lager: große Scheune
    // =====================================================================================

    /**
     * Große Scheune: rotbraune Bretterwände zwischen hellen Balken auf einem Sockel aus Feldstein, ein geknicktes Dach (unten steil, oben
     * flach), ein hohes Tor mit Andreaskreuzen, an der Seite ein offener Anbau mit Karren und Heu. Innen Truhen, Fässer und ein Heuboden.
     */
    static void greatBarn(PlanBuilder b) {
        BuildingSet roof = ModBlocks.WOODEN_SHINGLES;
        BlockState boards = s(Blocks.MANGROVE_PLANKS);
        BlockState post = logY(Blocks.STRIPPED_BIRCH_LOG);
        b.footing(-4, -5, 4, 5, fieldstone());
        plinth(b, -4, -5, 4, 5, Ornaments.FIELD);
        b.fill(-3, 0, -4, 3, 0, 4, planks());
        Facade f = new Facade(b).key('m', boards).key('w', post).key('e', (x, y, z, out) -> PlanBuilder.log(Blocks.STRIPPED_BIRCH_LOG,
                out.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z));
        f.front(-5, -4, 5, "weeeeeeew", "wmw___wmw", "wmw___wmw", "wmw___wmw", "##w___w##");
        f.back(5, -4, 5, "weeeeeeew", "wmmmwmmmw", "wmommmomw", "wmmmwmmmw", "#########");
        f.left(-4, -5, 5, "weeeeeeeeew", "wmmmmwmmmmw", "wmommwmmomw", "wmmmmwmmmmw", "###########");
        f.right(4, -5, 5, "weeeeeeeeew", "wmmmmwmmmmw", "wmmmmwmmomw", "wmmmmwmmmmw", "###########");
        b.air(-3, 1, -4, 3, 5, 4);
        // das geknickte Dach: zwei steile Reihen, darüber ein flacherer Giebel
        for (int z = -6; z <= 6; z++) {
            boolean edge = Math.abs(z) == 6;
            boolean wall = Math.abs(z) == 5;
            Block st = edge ? Blocks.BIRCH_STAIRS : roof.stairs().get();
            BlockState full = edge ? s(Blocks.BIRCH_PLANKS) : s(roof.base().get());
            for (int side = -1; side <= 1; side += 2) {
                Direction up = side < 0 ? Direction.EAST : Direction.WEST;
                b.set(5 * side, 6, z, PlanBuilder.stairs(st, up, Half.BOTTOM));
                b.set(6 * side, 5, z, PlanBuilder.slab(edge ? Blocks.BIRCH_SLAB : roof.slab().get(), SlabType.TOP));
                b.set(4 * side, 7, z, full);
                b.set(4 * side, 8, z, PlanBuilder.stairs(st, up, Half.BOTTOM));
                b.set(3 * side, 9, z, PlanBuilder.stairs(st, up, Half.BOTTOM));
                b.set(2 * side, 9, z, PlanBuilder.slab(edge ? Blocks.BIRCH_SLAB : roof.slab().get(), SlabType.TOP));
                b.set(2 * side, 10, z, PlanBuilder.slab(edge ? Blocks.BIRCH_SLAB : roof.slab().get(), SlabType.BOTTOM));
                b.set(side, 10, z, PlanBuilder.slab(edge ? Blocks.BIRCH_SLAB : roof.slab().get(), SlabType.TOP));
                b.set(4 * side, 6, z, full);
                if (wall) {
                    b.fill(3 * side, 6, z, 3 * side, 8, z, boards);
                    b.fill(2 * side, 6, z, 2 * side, 8, z, boards);
                    b.fill(side, 6, z, side, 9, z, boards);
                }
            }
            b.set(0, 11, z, PlanBuilder.slab(edge ? Blocks.BIRCH_SLAB : roof.slab().get(), SlabType.BOTTOM));
            b.set(0, 10, z, full);
            if (wall) {
                b.fill(0, 6, z, 0, 9, z, boards);
            }
        }
        // Torflügel: aufgeschlagen, mit Kreuzen; darüber die Heuluke
        for (int side = -1; side <= 1; side += 2) {
            for (int y = 1; y <= 4; y++) {
                b.set(3 * side, y, -6, openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.NORTH).setValue(
                        net.minecraft.world.level.block.TrapDoorBlock.HALF, (y & 1) == 0 ? Half.BOTTOM : Half.TOP));
            }
        }
        b.fill(-1, 7, -5, 1, 8, -5, s(Blocks.AIR));
        b.fill(-1, 6, -5, 1, 6, -5, PlanBuilder.log(Blocks.STRIPPED_BIRCH_LOG, Direction.Axis.X));
        b.fill(-1, 7, -5, 1, 7, -5, s(Blocks.SPRUCE_FENCE));
        b.set(0, 9, -6, s(Blocks.SPRUCE_FENCE));
        b.hangingLantern(0, 8, -6, Blocks.LANTERN);
        b.fill(0, 7, 5, 0, 8, 5, pane());
        // Heuboden hinten, Leiter, Geländer
        b.fill(-3, 5, 0, 3, 5, 4, planks());
        for (int x : new int[] {-2, 2}) {
            b.fill(x, 1, 0, x, 4, 0, post);
        }
        b.fill(0, 1, -1, 0, 5, -1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        b.fill(0, 1, 0, 0, 4, 0, post);
        for (int x = -3; x <= 3; x++) {
            if (x != 0) {
                b.set(x, 6, 0, s(Blocks.SPRUCE_FENCE));
            }
        }
        b.fill(-3, 6, 2, 3, 6, 4, s(Blocks.HAY_BLOCK));
        b.fill(-2, 7, 3, 2, 7, 4, s(Blocks.HAY_BLOCK));
        b.set(0, 6, 2, s(Blocks.AIR));
        b.hangingLantern(0, 9, 1, Blocks.LANTERN);
        // Truhen links, Fässer rechts, hinten Vorräte
        doubleChest(b, -3, 1, -3, Direction.EAST);
        doubleChest(b, -3, 1, -1, Direction.EAST);
        b.chest(-3, 1, -3);
        for (int z = -4; z <= -1; z++) {
            b.fill(3, 1, z, 3, 2, z, barrel(Direction.WEST));
        }
        doubleChest(b, 0, 1, 4, Direction.NORTH);
        b.fill(2, 1, 4, 3, 1, 4, barrel(Direction.UP));
        b.set(3, 1, 3, barrel(Direction.UP));
        b.set(3, 2, 4, barrel(Direction.UP));
        b.fill(-3, 1, 3, -2, 1, 4, s(Blocks.HAY_BLOCK));
        b.set(-3, 2, 4, s(Blocks.HAY_BLOCK));
        b.hangingLantern(0, 4, 2, Blocks.LANTERN);
        // Anbau rechts: Pultdach auf Pfosten, darunter der Karren und Heu
        b.yard(5, -4, 9, 4);
        for (int z = -3; z <= 3; z += 3) {
            b.fill(9, 0, z, 9, 2, z, post);
        }
        for (int z = -4; z <= 4; z++) {
            boolean edge = Math.abs(z) == 4;
            for (int x = 6; x <= 10; x++) {
                boolean low = x >= 9;
                b.set(x, low ? 3 : 4, z, PlanBuilder.slab(edge ? Blocks.BIRCH_SLAB : roof.slab().get(), x == 6 || x == 9 ? SlabType.TOP : SlabType.BOTTOM));
            }
            b.set(5, 5, z, PlanBuilder.slab(edge ? Blocks.BIRCH_SLAB : roof.slab().get(), SlabType.BOTTOM));
            b.set(8, 3, z, PlanBuilder.slab(edge ? Blocks.BIRCH_SLAB : roof.slab().get(), SlabType.TOP));
        }
        for (int x = 5; x <= 9; x++) {
            for (int z = -4; z <= 4; z++) {
                b.set(x, -1, z, s(((x * 3 + z * 7) & 3) == 0 ? Blocks.GRAVEL : Blocks.COARSE_DIRT));
            }
        }
        cart(b, 6, 0, -2);
        b.fill(5, 0, 2, 6, 1, 3, s(Blocks.HAY_BLOCK));
        b.set(7, 0, 3, s(Blocks.HAY_BLOCK));
        b.set(8, 0, 1, waterCauldron());
        // vor dem Tor
        b.yard(-4, -7, 4, -6);
        for (int x = -1; x <= 1; x++) {
            step(b, x, -6, Direction.SOUTH, ModBlocks.ROUGH_FIELDSTONE.stairs().get());
            b.set(x, -1, -7, Ornaments.PATH.at(x, -1, -7));
        }
        b.set(-4, 0, -6, barrel(Direction.UP));
        b.set(4, 0, -6, s(Blocks.HAY_BLOCK));
        b.workAt(0, 1, -3);
        b.entranceAt(0, 0, -8);
        b.anchor("camera", 2, 1, -4).anchor("look", -2, 2, 3);
        b.anchor("camera2", 8, 0, -4).anchor("look2", 5, 1, 2);
    }

    // =====================================================================================
    // Schmiede: Hof mit großer Esse
    // =====================================================================================

    /**
     * Schmiedehof (1 Bett): hinten ein Fachwerkhaus auf Feldstein, davor unter einem großen Schieferdach auf dicken Pfosten die offene
     * Werkstatt mit einer mannshohen Esse, deren Schornstein durch das Dach raucht, Amboss auf einem Eichenklotz, Löschtrog, Werkbänke und
     * einem Schild mit Schwert.
     */
    static void forgeCourt(PlanBuilder b) {
        BuildingSet roof = ModBlocks.DARK_SLATE_SHINGLES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), roof.slab().get(), 1);
        Facade f = new Facade(b);
        b.footing(-5, -4, 5, 5, fieldstone());
        plinth(b, -5, -4, 5, 5, Ornaments.PAVING);
        b.fill(-4, 0, 2, 4, 0, 4, planks());
        // hinten die Kammer (z 1..5)
        f.front(1, -5, 4, "|=========|", "|/oxf|foff|", "|fo ff|off|", "S## ##S###S");
        f.back(5, -5, 4, "|=========|", "|/off|ffo/|", "|fofx|xfof|", "S####S####S");
        f.left(-5, 1, 4, "|===|", "|/o/|", "|fof|", "S###S").right(5, 1, 4, "|===|", "|/o/|", "|fof|", "S###S");
        b.air(-4, 1, 2, 4, 4, 4);
        b.door(-2, 1, 1, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        // das Dach über Haus und Werkstatt: First entlang x, vorn ein Zwerchgiebel über dem Eingang
        b.roof(RoofShape.GABLE_X, -5, -4, 5, 5, 5, roof, frame(), trim);
        b.roof(RoofShape.GABLE_Z, -2, -5, 2, 0, 5, roof, frame(), Ornaments.small(trim));
        int top = b.roofs();
        b.upToRoof(-4, 1, 4, 1, 5, frame());
        for (int x : new int[] {-5, 5}) {
            b.fill(x, 1, -4, x, 4, -4, beam(Direction.Axis.Y));
            b.fill(x, 5, -3, x, 5, 0, beam(Direction.Axis.Z));
            b.set(x, 4, -3, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH, Half.TOP));
            b.set(x, 7, 0, pane());
            b.set(x, 7, 1, pane());
        }
        for (int x : new int[] {-2, 2}) {
            b.fill(x, 0, -5, x, 4, -5, beam(Direction.Axis.Y));
            b.set(x + (x < 0 ? 1 : -1), 4, -5, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, x < 0 ? Direction.WEST : Direction.EAST, Half.TOP));
        }
        b.fill(-2, 5, -5, 2, 5, -5, beam(Direction.Axis.X));
        b.fill(-5, 5, -4, 5, 5, -4, beam(Direction.Axis.X));
        // die Esse: links hinten, zwei Blöcke tief, mit Rauchfang und Schornstein durchs Dach
        for (int x = -5; x <= -3; x++) {
            for (int z = -2; z <= 0; z++) {
                b.set(x, 1, z, Ornaments.BRICK.at(x, 1, z));
                b.set(x, 3, z, Ornaments.BRICK.at(x, 3, z));
                if (x == -5 || z != -1) {
                    b.set(x, 2, z, Ornaments.BRICK.at(x, 2, z));
                }
            }
        }
        b.set(-3, 1, -1, litCampfire());
        b.set(-4, 1, -1, s(Blocks.MAGMA_BLOCK));
        b.set(-4, 2, -1, s(Blocks.AIR));
        b.set(-3, 2, -1, s(Blocks.AIR));
        for (int z = -2; z <= 0; z++) {
            b.set(-3, 4, z, PlanBuilder.stairs(Blocks.BRICK_STAIRS, Direction.WEST, Half.BOTTOM));
            b.fill(-5, 4, z, -4, 4, z, s(Blocks.BRICKS));
        }
        Ornaments.chimney(b, -4, -1, 5, top + 1, Ornaments.BRICK);
        b.set(-3, 1, -3, s(Blocks.BLAST_FURNACE).setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.EAST));
        // Werkstatt: Amboss auf dem Klotz, Löschtrog, Werkbänke, Truhe
        b.set(0, 1, -2, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.EAST));
        b.set(1, 1, 0, waterCauldron());
        b.set(4, 1, -3, s(Blocks.GRINDSTONE));
        b.set(4, 1, -1, s(Blocks.SMITHING_TABLE));
        b.set(4, 1, 0, s(Blocks.CRAFTING_TABLE));
        b.chestAt(4, 1, -2, Direction.WEST);
        b.set(3, 1, 0, barrel(Direction.UP));
        b.fill(-4, 5, -2, 4, 5, -2, beam(Direction.Axis.X));
        b.set(-4, 5, -2, Ornaments.BRICK.at(-4, 5, -2));
        b.hangingLantern(2, 4, -2, Blocks.LANTERN);
        Ornaments.chainLantern(b, 0, 5, -4, 0, Blocks.LANTERN);
        // Schild über dem Eingang
        b.set(0, 6, -6, wallBanner(Blocks.WALL_BANNER.black(), Direction.NORTH));
        // Kammer: Bett, Tisch, Regal
        b.bed(3, 1, 3, Blocks.BED.gray(), Direction.EAST);
        b.set(4, 1, 2, barrel(Direction.UP));
        b.set(4, 2, 2, Ornaments.candles(2));
        b.set(0, 1, 4, ModBlocks.OAK_TABLE.get());
        b.set(-1, 1, 4, seat(ModBlocks.OAK_CHAIR.get(), Direction.EAST));
        b.set(0, 1, 3, seat(ModBlocks.OAK_CHAIR.get(), Direction.SOUTH));
        b.set(0, 2, 4, s(Blocks.POTTED_DANDELION));
        b.set(-4, 1, 4, facing(Blocks.FURNACE, Direction.NORTH));
        b.set(-3, 1, 4, barrel(Direction.UP));
        b.set(-4, 1, 2, s(Blocks.BOOKSHELF));
        b.fill(-4, 5, 3, 4, 5, 3, beam(Direction.Axis.X));
        b.hangingLantern(0, 4, 3, Blocks.LANTERN);
        // vor der Werkstatt: Stufen, Kohlen, Eisen, ein Karren
        b.yard(-5, -8, 5, -5);
        b.yard(-5, -8, 5, -5);
        for (int x = -1; x <= 1; x++) {
            for (int z = -8; z <= -5; z++) {
                b.set(x, -1, z, Ornaments.PAVING.at(x, -1, z));
            }
            step(b, x, -5, Direction.SOUTH, ModBlocks.MEDIEVAL_STONE.stairs().get());
        }
        cart(b, 3, 0, -7);
        // (nur dem Aussehen nach Kohle und Roheisen: Ein Haus kostet Stein, abgerissen darf es keine neun Barren je Block einbringen)
        b.set(-4, 0, -5, s(Ornaments.COAL));
        b.set(-3, 0, -5, s(Ornaments.IRON_LUMPS));
        b.set(-4, 0, -6, s(Ornaments.COAL));
        b.anchor("anvil", 0, 1, -2);
        b.workAt(0, 1, -3);
        b.entranceAt(0, 0, -9);
        b.anchor("camera", 2, 1, -4).anchor("look", -3, 1, 0);
        b.anchor("camera2", -3, 1, 2).anchor("look2", 2, 1, 4);
    }

    // =====================================================================================
    // Schmiede: Waffenschmiede
    // =====================================================================================

    /**
     * Waffenschmiede (1 Bett): ein gedrungenes Haus aus dunklem Stein mit zwei Rundbögen zur Straße, darüber Fachwerk und ein steiler
     * Giebel; im Bogen die Werkstatt mit Esse, Amboss und Waffenständer, oben unter dem Dach die Kammer, zu der eine Treppe führt.
     */
    static void armourer(PlanBuilder b) {
        BuildingSet roof = ModBlocks.BROWN_ROOF_TILES;
        Trim trim = new Trim(Blocks.DARK_OAK_STAIRS, s(Blocks.DARK_OAK_PLANKS), roof.slab().get(), 1);
        Facade f = new Facade(b).shutters(ModBlocks.RED_SHUTTERS.get());
        b.footing(-4, -3, 4, 4, fieldstone());
        plinth(b, -4, -3, 4, 4, Ornaments.DARK);
        b.fill(-3, 0, -2, 3, 0, 3, s(Blocks.POLISHED_ANDESITE));
        f.front(-3, -4, 4, "SDDDSDDDS", "SDDDSDDDS", "S___S___S", "S___S___S");
        f.back(4, -4, 4, "SDDDDDDDS", "SDoDDDoDS", "SDDDDDDDS", "SDDDDDDDS");
        f.left(-4, -3, 4, "SDDDDDDS", "SDDDDDDS", "SDDDDDDS", "SDDDDDDS").right(4, -3, 4, "SDDDDDDS", "SDDoDoDS", "SDDDDDDS", "SDDDDDDS");
        // zwei Bögen: umgedrehte Treppen in den Zwickeln
        for (int c : new int[] {-2, 2}) {
            b.set(c - 1, 3, -3, PlanBuilder.stairs(ModBlocks.DARK_STONE_BRICKS.stairs().get(), Direction.WEST, Half.TOP));
            b.set(c, 3, -3, s(Blocks.AIR));
            b.set(c + 1, 3, -3, PlanBuilder.stairs(ModBlocks.DARK_STONE_BRICKS.stairs().get(), Direction.EAST, Half.TOP));
            b.set(c, 4, -3, s(Blocks.CHISELED_STONE_BRICKS));
        }
        b.air(-3, 1, -2, 3, 4, 3);
        b.fill(-4, 5, -4, 4, 5, 4, planks());
        f.front(-4, -4, 4, "^   ^   ^");
        f.front(-4, -4, 8, "|=======|", "|/o|x|o/|", "|fo|f|of|").back(4, -4, 8, "|=======|", "|/off|o/|", "|foxx|of|");
        f.left(-4, -4, 8, "|=======|", "|/ff|ff/|", "|xofffox|").right(4, -4, 8, "|=======|", "|/ff|ff/|", "|xofffox|");
        b.air(-3, 6, -3, 3, 8, 3);
        b.roof(RoofShape.GABLE_Z, -4, -4, 4, 4, 9, roof, frame(), trim);
        int top = b.roofs();
        b.fill(-3, 9, -4, 3, 9, -4, beam(Direction.Axis.X));
        b.fill(0, 10, -4, 0, 11, -4, pane());
        b.fill(0, 10, 4, 0, 11, 4, pane());
        flowerBox(b, -2, 6, -4, 1, Direction.EAST, Direction.NORTH, Blocks.POPPY);
        flowerBox(b, 2, 6, -4, 1, Direction.EAST, Direction.NORTH, Blocks.POPPY);
        b.set(0, 4, -5, wallBanner(Blocks.WALL_BANNER.red(), Direction.NORTH));
        bracketLantern(b, -4, 2, -3, Direction.NORTH, ModBlocks.STEEL_LANTERN.get());
        bracketLantern(b, 4, 2, -3, Direction.NORTH, ModBlocks.STEEL_LANTERN.get());
        // Esse an der linken Wand, Schornstein außen
        Ornaments.breast(b, Direction.WEST, 1, -4, 0, 4, top + 1, Ornaments.DARK, ModBlocks.DARK_STONE_BRICKS.stairs().get());
        for (int z = 0; z <= 2; z++) {
            b.set(-3, 3, z, PlanBuilder.stairs(Blocks.BRICK_STAIRS, Direction.WEST, Half.TOP));
        }
        b.set(-4, 1, 1, s(Blocks.MAGMA_BLOCK));
        b.set(-4, 2, 1, s(Blocks.AIR));
        b.set(-3, 1, 1, litCampfire());
        b.set(-3, 1, 0, s(Blocks.BRICKS));
        b.set(-3, 1, 2, s(Blocks.BRICKS));
        b.set(-3, 1, -1, s(Blocks.BLAST_FURNACE).setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.EAST));
        // Werkstatt
        b.set(-1, 1, 0, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.EAST));
        b.set(-1, 1, 2, waterCauldron());
        b.set(1, 1, -1, s(Blocks.GRINDSTONE));
        b.set(3, 1, -2, s(Blocks.SMITHING_TABLE));
        b.chestAt(0, 1, 3, Direction.NORTH);
        b.set(-2, 1, 3, barrel(Direction.UP));
        b.hangingLantern(-1, 4, -1, ModBlocks.STEEL_LANTERN.get());
        b.hangingLantern(2, 4, 1, ModBlocks.STEEL_LANTERN.get());
        // Treppe rechts hinten hinauf
        b.flight(3, 1, 0, Direction.SOUTH, 3, Blocks.SPRUCE_STAIRS);
        b.set(3, 3, 3, planks());
        b.fill(3, 1, 3, 3, 2, 3, planks());
        b.air(3, 4, 3, 3, 6, 3);
        b.flight(2, 4, 3, Direction.WEST, 2, Blocks.SPRUCE_STAIRS);
        b.fill(2, 1, 3, 2, 3, 3, barrel(Direction.NORTH));
        b.fill(1, 1, 3, 1, 4, 3, planks());
        for (int[] rail : new int[][] {{2, 0}, {2, 1}, {2, 2}, {1, 2}}) {
            b.set(rail[0], 6, rail[1], s(Blocks.SPRUCE_FENCE));
        }
        b.air(3, 5, 0, 3, 5, 2);
        // Kammer
        b.bed(-3, 6, 2, Blocks.BED.red(), Direction.SOUTH);
        b.set(-2, 6, 3, barrel(Direction.UP));
        b.set(-2, 7, 3, Ornaments.candles(3));
        b.set(-3, 6, -3, ModBlocks.OAK_TABLE.get());
        b.set(-3, 6, -2, seat(ModBlocks.OAK_CHAIR.get(), Direction.NORTH));
        b.set(-3, 7, -3, s(Blocks.POTTED_RED_TULIP));
        b.fill(3, 6, -3, 3, 7, -3, s(Blocks.BOOKSHELF));
        Ornaments.rug(b, -2, 6, -1, 0, 0, Blocks.CARPET.red());
        b.fill(-3, 9, 0, 3, 9, 0, beam(Direction.Axis.X));
        b.hangingLantern(0, 8, 0, Blocks.LANTERN);
        // Stufen vor den Bögen
        for (int x : new int[] {-3, -2, -1, 1, 2, 3}) {
            step(b, x, -4, Direction.SOUTH, ModBlocks.DARK_STONE_BRICKS.stairs().get());
        }
        b.anchor("anvil", -1, 1, 0);
        b.workAt(-1, 1, -1);
        b.entranceAt(-2, 0, -5);
        b.anchor("camera", 2, 1, -2).anchor("look", -3, 1, 2);
        b.anchor("camera2", 1, 6, -2).anchor("look2", -3, 6, 3);
    }

    // =====================================================================================
    // Brunnen: Dorfbrunnen
    // =====================================================================================

    /**
     * Dorfbrunnen: ein runder Schacht aus bemoosten Steinen, darüber auf vier Pfosten ein geschwungenes Schieferdach; daneben Tränke, Bank und
     * Blumenbeete auf einem runden Pflaster.
     */
    static void villageWell(PlanBuilder b) {
        BuildingSet roof = ModBlocks.DARK_SLATE_SHINGLES;
        b.foundation(-2, -2, 2, 2, stone());
        b.yard(-5, -5, 5, 5);
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                if (x * x + z * z <= 22) {
                    b.set(x, -1, z, Ornaments.PAVING.at(x, -1, z));
                }
            }
        }
        b.fill(-2, -7, -2, 2, -7, 2, stone());
        for (int y = -6; y <= -1; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean in = Math.abs(x) <= 1 && Math.abs(z) <= 1 && Math.abs(x) + Math.abs(z) < 2;
                    b.set(x, y, z, in ? s(Blocks.WATER) : Ornaments.FIELD.at(x, y, z));
                }
            }
        }
        // die Brüstung: ein Ring aus Steinen, an den Ecken abgeschrägt
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                int ax = Math.abs(x);
                int az = Math.abs(z);
                if (ax + az == 2 && ax != 2 && az != 2) {
                    b.set(x, 0, z, Ornaments.FIELD.at(x, 0, z));
                } else if (ax == 2 && az == 0 || az == 2 && ax == 0) {
                    Direction in = ax == 2 ? x < 0 ? Direction.EAST : Direction.WEST : z < 0 ? Direction.SOUTH : Direction.NORTH;
                    b.set(x, 0, z, PlanBuilder.stairs(ModBlocks.ROUGH_FIELDSTONE.stairs().get(), in.getOpposite(), Half.TOP));
                }
            }
        }
        for (int x : new int[] {-2, 2}) {
            for (int z : new int[] {-2, 2}) {
                b.set(x, 0, z, stone());
                b.fill(x, 1, z, x, 2, z, logY(Blocks.STRIPPED_DARK_OAK_LOG));
                b.set(x, 2, z + (z < 0 ? 1 : -1), PlanBuilder.stairs(Blocks.DARK_OAK_STAIRS, z < 0 ? Direction.NORTH : Direction.SOUTH, Half.TOP));
                b.set(x + (x < 0 ? 1 : -1), 2, z, PlanBuilder.stairs(Blocks.DARK_OAK_STAIRS, x < 0 ? Direction.WEST : Direction.EAST, Half.TOP));
            }
        }
        b.set(-2, 0, -1, s(ModBlocks.ROUGH_FIELDSTONE.wall().get()));
        b.set(-2, 0, 1, s(ModBlocks.ROUGH_FIELDSTONE.wall().get()));
        b.set(2, 0, -1, s(ModBlocks.ROUGH_FIELDSTONE.wall().get()));
        b.set(2, 0, 1, s(ModBlocks.ROUGH_FIELDSTONE.wall().get()));
        for (int x : new int[] {-1, 1}) {
            b.set(x, 0, -2, s(ModBlocks.ROUGH_FIELDSTONE.wall().get()));
            b.set(x, 0, 2, s(ModBlocks.ROUGH_FIELDSTONE.wall().get()));
        }
        b.ring(-2, -2, 2, 2, 3, 3, s(Blocks.DARK_OAK_PLANKS));
        b.fill(-1, 3, 0, 1, 3, 0, logX(Blocks.STRIPPED_DARK_OAK_LOG));
        b.roof(RoofShape.HIP, -1, -1, 1, 1, 4, 2, 2, roof, null, Ornaments.plain(roof));
        int top = b.roofs();
        b.set(0, top, 0, s(Blocks.LIGHTNING_ROD.weathering().unaffected()));
        b.fill(0, 0, 0, 0, 2, 0, s(Blocks.IRON_CHAIN));
        // Tränke, Bänke, Beete, Laternen
        for (int z = -1; z <= 1; z++) {
            b.set(4, 0, z, waterCauldron());
        }
        b.set(-4, 0, -1, seat(ModBlocks.OAK_BENCH.get(), Direction.EAST));
        b.set(-4, 0, 0, seat(ModBlocks.OAK_BENCH.get(), Direction.EAST));
        b.set(-4, 0, 1, seat(ModBlocks.OAK_BENCH.get(), Direction.EAST));
        for (int[] c : new int[][] {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            Ornaments.bed(b, Math.min(c[0], c[0] + (c[0] < 0 ? 1 : -1)), c[1], Math.max(c[0], c[0] + (c[0] < 0 ? 1 : -1)), c[1],
                    Blocks.CORNFLOWER, ModBlocks.GARDEN_ROSE.get(), Blocks.OXEYE_DAISY);
            b.set(c[0], 0, c[1] + (c[1] < 0 ? 1 : -1), Blueprints.bush(Blocks.OAK_LEAVES));
        }
        lanternPost(b, -3, 0, 3, 2, Blocks.LANTERN);
        lanternPost(b, 3, 0, -3, 2, Blocks.LANTERN);
        b.workAt(0, 0, -3);
        b.entranceAt(0, 0, -6);
    }

    // =====================================================================================
    // Brunnen: Springbrunnen
    // =====================================================================================

    /**
     * Springbrunnen: ein achteckiges Becken aus Kalkstein, in der Mitte eine Säule mit einer Schale, aus der das Wasser in alle vier
     * Richtungen fällt; ringsum Pflaster, Bänke und vier Kübel mit Blumen.
     */
    static void fountain(PlanBuilder b) {
        BlockState rim = s(ModBlocks.LIMESTONE_BRICKS.base().get());
        Block stairs = ModBlocks.LIMESTONE_BRICKS.stairs().get();
        b.foundation(-4, -4, 4, 4, stone());
        b.yard(-6, -6, 6, 6);
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                int d = x * x + z * z;
                if (d <= 34) {
                    b.set(x, -1, z, d > 26 ? s(Blocks.STONE_BRICKS) : Ornaments.PAVING.at(x, -1, z));
                }
            }
        }
        // das Becken: achteckig, einen Block tief, am Rand eine Lippe
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                int ax = Math.abs(x);
                int az = Math.abs(z);
                if (ax + az > 6 || ax > 4 || az > 4) {
                    continue;
                }
                b.set(x, -2, z, stone());
                boolean edge = ax == 4 || az == 4 || ax + az == 6;
                if (edge) {
                    b.set(x, -1, z, rim);
                    b.set(x, 0, z, ax + az == 6 ? rim : PlanBuilder.slab(ModBlocks.LIMESTONE_BRICKS.slab().get(), SlabType.BOTTOM));
                } else {
                    b.set(x, -1, z, s(Blocks.WATER));
                }
            }
        }
        // die Säule mit der Schale; oben eine Quelle, die nach vier Seiten überläuft
        b.fill(0, -1, 0, 0, 1, 0, s(ModBlocks.STONE_PILLAR.get()));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            b.set(side.getStepX(), -1, side.getStepZ(), rim);
            b.set(side.getStepX(), 0, side.getStepZ(), PlanBuilder.stairs(stairs, side.getOpposite(), Half.BOTTOM));
            b.set(side.getStepX(), 2, side.getStepZ(), PlanBuilder.stairs(stairs, side, Half.TOP));
        }
        b.set(0, 2, 0, rim);
        b.set(0, 3, 0, s(Blocks.WATER));
        for (int x : new int[] {-1, 1}) {
            for (int z : new int[] {-1, 1}) {
                b.set(x, 2, z, PlanBuilder.slab(ModBlocks.LIMESTONE_BRICKS.slab().get(), SlabType.TOP));
            }
        }
        // Bänke und Kübel
        b.set(-1, 0, 5, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.set(0, 0, 5, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.set(1, 0, 5, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        for (int[] c : new int[][] {{-5, -2}, {5, -2}, {-5, 2}, {5, 2}}) {
            b.set(c[0], 0, c[1], barrel(Direction.UP));
            b.set(c[0], 1, c[1], s(c[1] < 0 ? Blocks.POTTED_FLOWERING_AZALEA : Blocks.POTTED_AZALEA));
        }
        for (int[] c : new int[][] {{-5, -5}, {5, -5}, {-5, 5}, {5, 5}}) {
            b.set(c[0], 0, c[1], Blueprints.bush(Blocks.FLOWERING_AZALEA_LEAVES));
            int sx = c[0] < 0 ? 1 : -1;
            b.set(c[0] + sx, 0, c[1], ModBlocks.LAVENDER.get());
            b.set(c[0], 0, c[1] + (c[1] < 0 ? 1 : -1), ModBlocks.GARDEN_ROSE.get());
        }
        lanternPost(b, -4, 0, -4, 2, Blocks.LANTERN);
        lanternPost(b, 4, 0, -4, 2, Blocks.LANTERN);
        b.workAt(0, 0, -5);
        b.entranceAt(0, 0, -7);
    }

    // =====================================================================================
    // Markt: Marktplatz
    // =====================================================================================

    /** Ein Stand: Theke, vier Pfosten und eine gestreifte Markise, die vorn tiefer hängt; {@code goods} liegen auf der Theke. */
    private static void booth(PlanBuilder b, int cx, int z, Block a, Block c, Block slabA, Block slabC, BlockState... goods) {
        for (int x : new int[] {cx - 2, cx + 2}) {
            b.fill(x, 0, z, x, 1, z, s(Blocks.SPRUCE_FENCE));
            b.fill(x, 0, z + 2, x, 2, z + 2, s(Blocks.SPRUCE_FENCE));
        }
        for (int x = cx - 2; x <= cx + 2; x++) {
            boolean even = ((x - cx) & 1) == 0;
            b.set(x, 2, z - 1, PlanBuilder.slab(even ? slabA : slabC, SlabType.BOTTOM));
            b.set(x, 2, z, PlanBuilder.slab(even ? slabA : slabC, SlabType.TOP));
            b.set(x, 3, z + 1, PlanBuilder.slab(even ? slabA : slabC, SlabType.BOTTOM));
            b.set(x, 3, z + 2, PlanBuilder.slab(even ? slabA : slabC, SlabType.TOP));
            b.set(x, 3, z + 3, PlanBuilder.slab(even ? slabA : slabC, SlabType.BOTTOM));
        }
        for (int i = 0; i < 3; i++) {
            b.set(cx - 1 + i, 0, z, i == 1 ? s(ModBlocks.OAK_TABLE.get()) : barrel(Direction.NORTH));
            if (i < goods.length && goods[i] != null) {
                b.set(cx - 1 + i, 1, z, goods[i]);
            }
        }
    }

    /**
     * Marktplatz (2 Händler): ein gepflasterter Platz mit vier bunten Ständen – Gemüse, Stoffe, Töpferwaren und Blumen –, Kisten, Säcken
     * und einem Handkarren; in der Mitte ein Maibaum mit bunten Bändern und Laternen.
     */
    static void marketSquare(PlanBuilder b) {
        b.yard(-8, -5, 8, 6);
        for (int x = -8; x <= 8; x++) {
            for (int z = -5; z <= 6; z++) {
                boolean corner = Math.abs(x) + Math.abs(z - 0.5) > 12.0;
                if (!corner) {
                    b.set(x, -1, z, Math.abs(x) == 8 || z == -5 || z == 6 ? s(Blocks.STONE_BRICKS) : Ornaments.PAVING.at(x, -1, z));
                }
            }
        }
        booth(b, -5, 2, Blocks.WOOL.red(), Blocks.WOOL.white(), Blocks.WOOL_SLAB.red(), Blocks.WOOL_SLAB.white(), s(Blocks.PUMPKIN), null, s(Blocks.MELON));
        booth(b, 5, 2, Blocks.WOOL.blue(), Blocks.WOOL.white(), Blocks.WOOL_SLAB.blue(), Blocks.WOOL_SLAB.white(), s(Blocks.WOOL.purple()), null,
                s(Blocks.WOOL.yellow()));
        booth(b, 0, 3, Blocks.WOOL.green(), Blocks.WOOL.yellow(), Blocks.WOOL_SLAB.green(), Blocks.WOOL_SLAB.yellow(), s(Blocks.DECORATED_POT),
                s(Blocks.POTTED_FERN), s(Blocks.POTTED_RED_TULIP));
        // Maibaum in der Mitte
        b.foundation(0, -1, 0, -1, stone());
        b.set(0, 0, -1, stone());
        b.fill(0, 1, -1, 0, 5, -1, logY(Blocks.STRIPPED_BIRCH_LOG));
        b.fill(0, 6, -1, 0, 8, -1, s(Blocks.BIRCH_FENCE));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            b.set(side.getStepX(), 0, -1 + side.getStepZ(), PlanBuilder.stairs(ModBlocks.MEDIEVAL_STONE.stairs().get(), side.getOpposite(), Half.BOTTOM));
            b.set(side.getStepX(), 4, -1 + side.getStepZ(), wallBanner(side.getAxis() == Direction.Axis.X ? Blocks.WALL_BANNER.red()
                    : Blocks.WALL_BANNER.yellow(), side));
        }
        // der Kranz aus Blüten, daran bunte Bänder, oben ein grüner Büschel
        for (int x = -1; x <= 1; x++) {
            for (int z = -2; z <= 0; z++) {
                if (x != 0 || z != -1) {
                    b.set(x, 6, z, Blueprints.bush(((x + z) & 1) == 0 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES));
                }
            }
        }
        b.set(0, 9, -1, Blueprints.bush(Blocks.FLOWERING_AZALEA_LEAVES));
        // Kisten, Säcke, Karren, Laternen
        b.chestAt(-7, 0, 5, Direction.EAST);
        b.set(-6, 0, 5, barrel(Direction.UP));
        b.set(-5, 0, 5, s(Blocks.HAY_BLOCK));
        b.set(6, 0, 5, s(Blocks.WOOL.brown()));
        b.set(5, 0, 5, s(Blocks.LOOM));
        b.set(7, 0, 5, barrel(Direction.UP));
        cart(b, 4, 0, -3);
        b.set(-6, 0, -3, barrel(Direction.UP));
        b.set(-6, 1, -3, barrel(Direction.UP));
        b.set(-5, 0, -3, barrel(Direction.UP));
        b.set(-7, 0, -3, s(Blocks.PUMPKIN));
        for (int[] c : new int[][] {{-8, -2}, {8, -2}, {-3, 6}, {3, 6}}) {
            lanternPost(b, c[0], 0, c[1], 2, Blocks.LANTERN);
        }
        b.workAt(-5, 0, 3);
        b.mark(5, 0, 3);
        b.entranceAt(0, 0, -6);
        b.anchor("camera", 1, 0, -4).anchor("look", -4, 1, 2);
    }

    // =====================================================================================
    // Markt: Markthalle mit Glockentürmchen
    // =====================================================================================

    /**
     * Markthalle (2 Händler): eine offene Halle, deren Fachwerkgeschoss auf steinernen Pfeilern mit Bögen ruht, darüber ein rotes Walmdach
     * mit einem Glockentürmchen. Unter den Bögen stehen die Tische der Händler, Fässer und Säcke; Laternen hängen in jedem Joch.
     */
    static void arcadeHall(PlanBuilder b) {
        BuildingSet roof = ModBlocks.RED_ROOF_TILES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), null, 1);
        Block arch = ModBlocks.MEDIEVAL_STONE.stairs().get();
        Facade f = new Facade(b);
        b.footing(-6, -3, 6, 3, fieldstone());
        for (int x = -6; x <= 6; x++) {
            for (int z = -3; z <= 3; z++) {
                b.set(x, -1, z, Ornaments.PAVING.at(x, -1, z));
            }
        }
        // Pfeiler mit Bögen: vorn und hinten vier, an den Seiten je einer in der Mitte
        for (int z : new int[] {-3, 3}) {
            for (int x : new int[] {-6, -2, 2, 6}) {
                b.set(x, 0, z, s(Blocks.CHISELED_STONE_BRICKS));
                b.fill(x, 1, z, x, 3, z, s(ModBlocks.STONE_PILLAR.get()));
            }
            for (int c : new int[] {-4, 0, 4}) {
                b.set(c - 1, 3, z, PlanBuilder.stairs(arch, Direction.WEST, Half.TOP));
                b.set(c + 1, 3, z, PlanBuilder.stairs(arch, Direction.EAST, Half.TOP));
            }
        }
        for (int x : new int[] {-6, 6}) {
            b.set(x, 0, 0, s(Blocks.CHISELED_STONE_BRICKS));
            b.fill(x, 1, 0, x, 3, 0, s(ModBlocks.STONE_PILLAR.get()));
            for (int z : new int[] {-2, 1}) {
                b.set(x, 3, z, PlanBuilder.stairs(arch, Direction.NORTH, Half.TOP));
                b.set(x, 3, z + 1, PlanBuilder.stairs(arch, Direction.SOUTH, Half.TOP));
            }
        }
        b.ring(-6, -3, 6, 3, 4, 4, stone());
        // darüber ein Kranz aus Fachwerk mit Fenstern; innen sieht man bis unter das Dach
        f.front(-3, -6, 6, "|===========|", "|/ofxofoxfo/|").back(3, -6, 6, "|===========|", "|/ofxofoxfo/|");
        f.left(-6, -3, 6, "|=====|", "|/ofo/|").right(6, -3, 6, "|=====|", "|/ofo/|");
        b.roof(RoofShape.HIP, -6, -3, 6, 3, 7, roof, frame(), Ornaments.plain(roof));
        b.roof(RoofShape.GABLE_Z, -2, -3, 2, 0, 7, roof, frame(), trim);
        int top = b.roofs();
        b.set(0, 8, -3, pane());
        b.set(0, 4, -4, wallBanner(Blocks.WALL_BANNER.red(), Direction.NORTH));
        for (int x : new int[] {-4, 0, 4}) {
            b.fill(x, 5, -2, x, 5, 2, beam(Direction.Axis.Z));
            Ornaments.chainLantern(b, x, 5, 0, 1, Blocks.LANTERN);
        }
        // Glockentürmchen: vier Pfosten auf dem First, ein spitzer Helm aus Schiefer
        for (int x : new int[] {-1, 1}) {
            for (int z : new int[] {-1, 1}) {
                b.fill(x, b.roofTop(x, z) + 1, z, x, top + 2, z, logY(Blocks.STRIPPED_SPRUCE_LOG));
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            b.set(side.getStepX(), top + 1, side.getStepZ(), s(Blocks.SPRUCE_FENCE));
        }
        b.fill(-1, top + 3, -1, 1, top + 3, 1, planks());
        b.set(0, top + 2, 0, Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT,
                net.minecraft.world.level.block.state.properties.BellAttachType.CEILING));
        b.roof(RoofShape.HIP, -1, -1, 1, 1, top + 3, 2, 2, ModBlocks.DARK_SLATE_SHINGLES, planks());
        int spire = b.roofs();
        b.fill(0, top + 4, 0, 0, spire - 1, 0, planks()); // kein dunkler Hohlraum im Helm
        b.set(0, spire + 1, 0, s(Blocks.LIGHTNING_ROD.weathering().unaffected()));
        // Stände: links Gemüse, rechts Stoffe; dahinter Truhe, Fässer, Säcke
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 3; i++) {
                b.set(side * (3 + i), 0, 0, i == 1 ? s(ModBlocks.OAK_TABLE.get()) : barrel(Direction.NORTH));
            }
        }
        b.set(-3, 1, 0, s(Blocks.PUMPKIN));
        b.set(-5, 1, 0, s(Blocks.MELON));
        b.set(-4, 1, 0, s(Blocks.POTTED_RED_MUSHROOM));
        b.set(3, 1, 0, s(Blocks.WOOL.red()));
        b.set(5, 1, 0, s(Blocks.WOOL.blue()));
        b.set(4, 1, 0, s(Blocks.POTTED_BLUE_ORCHID));
        b.chestAt(-5, 0, 2, Direction.NORTH);
        b.set(-3, 0, 2, barrel(Direction.UP));
        b.set(5, 0, 2, s(Blocks.LOOM));
        b.set(3, 0, 2, s(Blocks.WOOL.yellow()));
        b.set(-1, 0, 2, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.set(0, 0, 2, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.set(1, 0, 2, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        for (int[] c : new int[][] {{-7, -3}, {7, -3}, {-7, 3}, {7, 3}}) {
            b.set(c[0], 0, c[1], barrel(Direction.UP));
            b.set(c[0], 1, c[1], s(Blocks.POTTED_AZALEA));
        }
        b.yard(-7, -5, 7, -4);
        b.yard(-7, -3, -7, 3);
        b.yard(7, -3, 7, 3);
        for (int x = -2; x <= 2; x++) {
            b.set(x, -1, -4, Ornaments.PAVING.at(x, -1, -4));
            b.set(x, -1, -5, Ornaments.PAVING.at(x, -1, -5));
        }
        b.workAt(-4, 0, 1);
        b.mark(4, 0, 1);
        b.entranceAt(0, 0, -5);
        b.anchor("camera", 1, 0, -2).anchor("look", -4, 1, 2);
    }
}
