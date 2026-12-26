package io.github.sirschrolli.kingdomsatwar.economy.town;

import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.barrel;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.beam;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.bracketLantern;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.facing;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.fieldstone;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.frame;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.litCampfire;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.pane;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.planks;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.s;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.seat;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.step;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.wallBanner;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.waterCauldron;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.window;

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
 * Häuser, wie man sie nur im Norden baut (seit 1.0 Beta 17, nur in Dörfern): das Langhaus mit dem geschwungenen First, das Grassodenhaus, der
 * Speicher auf Findlingen und die Stabhalle. Wie bei {@link Blueprints}: vorn ist −z, y = 0 ist der Fußboden eine Lage über dem Gelände;
 * Bretter, Balken und Dachfarbe bekommt jedes Dorf durch seinen Anstrich ({@link VillagePlans}).
 */
final class NordicHouses {
    private NordicHouses() {}

    /**
     * Ein Drachenkopf am Ende eines Firsts, der bei (x, y, z) endet: Der Balken schwingt sich zwei Blöcke hoch und reckt den Kopf nach
     * {@code out}.
     */
    private static void dragonHead(PlanBuilder b, int x, int y, int z, Direction out) {
        int ox = out.getStepX();
        int oz = out.getStepZ();
        Block stairs = Blocks.SPRUCE_STAIRS;
        b.set(x - ox, y + 1, z - oz, PlanBuilder.stairs(stairs, out, Half.BOTTOM));
        b.set(x, y + 1, z, planks());
        b.set(x + ox, y + 1, z + oz, PlanBuilder.stairs(stairs, out.getOpposite(), Half.TOP));
        b.set(x, y + 2, z, PlanBuilder.stairs(stairs, out, Half.BOTTOM));
        b.set(x + ox, y + 2, z + oz, planks());
        b.set(x + 2 * ox, y + 2, z + 2 * oz, PlanBuilder.stairs(stairs, out.getOpposite(), Half.TOP));
        b.set(x + ox, y + 3, z + oz, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
    }

    // =====================================================================================
    // Langhaus
    // =====================================================================================

    /**
     * Langhaus: ein langer, niedriger Raum unter einem Dach, dessen First zu den Enden hin ansteigt wie der Bord eines Schiffs und in
     * Drachenköpfen ausläuft. Drinnen brennt in der Mitte das Feuer unter dem Kessel, die Betten stehen an den Enden, am Giebel liegt das
     * Brennholz unter dem Dachüberstand.
     */
    static void longhouse(PlanBuilder b) {
        BuildingSet roof = ModBlocks.RED_ROOF_TILES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, planks(), roof.slab().get(), 1);
        Facade f = new Facade(b);
        b.footing(-7, -3, 7, 3, fieldstone());
        CountryHouses.plinth(b, -7, -3, 7, 3, Ornaments.FIELD);
        b.fill(-6, 0, -2, 6, 0, 2, planks());
        f.front(-3, -7, 3, "===============", "|fof|f|_|f|fof|", "|fff|f|_|f|fff|");
        f.back(3, -7, 3, "===============", "|fff|fofof|fff|", "|fff|fffff|fff|");
        f.left(-7, -3, 3, "=======", "|fffff|", "|fffff|");
        f.right(7, -3, 3, "=======", "|fffff|", "|fffff|");
        b.air(-6, 1, -2, 6, 3, 2);
        b.roof(RoofShape.GABLE_X, -7, -3, 7, 3, 4, roof, frame(), trim);
        int top = b.roofs();
        for (int side = -1; side <= 1; side += 2) {
            Direction out = side < 0 ? Direction.WEST : Direction.EAST;
            dragonHead(b, 8 * side, top, 0, out);
            b.set(6 * side, top + 1, 0, PlanBuilder.slab(roof.slab().get(), SlabType.BOTTOM));
            // Giebel: zwei Fenster nebeneinander unter einem Balken
            b.set(7 * side, 5, -1, pane());
            b.set(7 * side, 5, 1, pane());
            b.set(7 * side, 5, 0, beam(Direction.Axis.Y));
            for (int z = -2; z <= 2; z++) {
                b.set(7 * side, 4, z, beam(Direction.Axis.Z));
            }
        }
        // vor den Pfosten tragen Knaggen die Traufe; die Tür zwischen geschnitzten Pfosten, daneben Banner
        f.front(-4, -7, 3, "^   ^     ^   ^");
        f.back(4, -7, 3, "^   ^  ^  ^   ^");
        for (int x : new int[] {-1, 1}) {
            b.fill(x, 1, -4, x, 3, -4, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
            b.set(x, 0, -4, Ornaments.FIELD.at(x, 0, -4));
        }
        b.set(-2, 3, -4, wallBanner(Blocks.WALL_BANNER.red(), Direction.NORTH));
        b.set(2, 3, -4, wallBanner(Blocks.WALL_BANNER.red(), Direction.NORTH));
        b.hangingLantern(0, 3, -4, Blocks.LANTERN);
        b.door(0, 1, -3, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        step(b, 0, -4, Direction.SOUTH, ModBlocks.ROUGH_FIELDSTONE.stairs().get());
        // der Rauch zieht durch ein Loch im First
        Ornaments.smoke(b, -1, top + 1, 0);
        // das Feuer in der Mitte: zwei Glutstellen zwischen Steinplatten, darüber hängt der Kessel
        for (int x : new int[] {-2, 2}) {
            b.set(x, 1, 0, PlanBuilder.slab(ModBlocks.ROUGH_FIELDSTONE.slab().get(), SlabType.BOTTOM));
        }
        b.set(-1, 1, 0, litCampfire());
        b.set(0, 1, 0, PlanBuilder.slab(ModBlocks.ROUGH_FIELDSTONE.slab().get(), SlabType.BOTTOM));
        b.set(1, 1, 0, litCampfire());
        b.set(1, 2, 0, waterCauldron());
        for (int y = 3; y < top; y++) {
            b.set(1, y, 0, s(Blocks.IRON_CHAIN));
        }
        b.set(-2, 1, -1, seat(ModBlocks.OAK_BENCH.get(), Direction.SOUTH));
        b.set(2, 1, -1, seat(ModBlocks.OAK_BENCH.get(), Direction.SOUTH));
        for (int x : new int[] {-1, 1, 2}) {
            b.set(x, 1, 1, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        }
        // links wohnen die Hausleute, rechts stehen Vorräte, Webstuhl und ein Bett für Gäste
        b.bed(-5, 1, -2, Blocks.BED.red(), Direction.WEST);
        b.bed(-5, 1, 2, Blocks.BED.red(), Direction.WEST);
        b.chestAt(-6, 1, 0, Direction.EAST);
        Ornaments.rug(b, -5, 1, -1, -4, 1, Blocks.CARPET.red());
        b.bed(5, 1, 2, Blocks.BED.gray(), Direction.EAST);
        b.set(6, 1, -2, barrel(Direction.UP));
        b.set(5, 1, -2, barrel(Direction.UP));
        b.set(6, 2, -2, barrel(Direction.WEST));
        b.set(5, 2, -2, Ornaments.candles(3));
        b.set(6, 1, 0, facing(Blocks.LOOM, Direction.WEST));
        b.set(3, 1, 2, s(Blocks.CRAFTING_TABLE));
        b.set(-3, 1, 2, facing(Blocks.SMOKER, Direction.NORTH));
        b.set(-2, 1, 2, barrel(Direction.UP));
        b.set(-2, 2, 2, s(Blocks.POTTED_FERN));
        for (int x : new int[] {-4, 4}) {
            b.fill(x, 4, -2, x, 4, 2, beam(Direction.Axis.Z));
            b.hangingLantern(x, 3, 0, Blocks.LANTERN);
        }
        // unter dem Überstand am Giebel: Brennholz, gegenüber Fässer
        b.yard(-8, -4, -8, 4).yard(8, -4, 8, 4);
        Ornaments.woodpileZ(b, -8, -2, 2, 0, 3);
        b.set(8, 0, 1, barrel(Direction.UP));
        b.set(8, 0, 2, barrel(Direction.UP));
        b.set(8, 1, 2, barrel(Direction.EAST));
        b.set(8, 0, -2, s(Blocks.CRAFTING_TABLE));
        Ornaments.shrubs(b, Blocks.SPRUCE_LEAVES, -5, -4, 5, -4, -6, -4);
        b.workAt(3, 1, 0);
        b.mark(-3, 1, 0);
        b.entranceAt(0, 0, -5);
        b.anchor("camera", 5, 2, 0).anchor("look", -6, 1, 0);
    }

    // =====================================================================================
    // Grassodenhaus
    // =====================================================================================

    /** Höhe des Rasens nach dem Abstand von der Mitte. */
    private static final int[] TURF = {5, 5, 4, 3, 1};

    /**
     * Grassodenhaus: Vorn steht ein bunter Bretterschwibbogen mit Tür und Fenstern, dahinter liegt das ganze Haus unter einem Hügel aus
     * Gras, auf dem Blumen blühen; nur der Schornstein schaut heraus. Drinnen ist es klein und warm.
     */
    static void turfHouse(PlanBuilder b) {
        BuildingSet roof = ModBlocks.RED_ROOF_TILES;
        b.foundation(-3, -4, 3, 3, fieldstone());
        b.yard(-5, -5, 5, 5);
        for (int x = -4; x <= 4; x++) {
            int side = Math.abs(x);
            for (int z = -3; z <= 4; z++) {
                int h = Math.min(TURF[side], z == 4 ? 2 : z == 3 ? 4 : 9);
                for (int y = 0; y < h; y++) {
                    b.set(x, y, z, side == 4 || z == 4 ? s(Blocks.DIRT) : Ornaments.FIELD.at(x, y, z));
                }
                b.set(x, h, z, s(Blocks.GRASS_BLOCK));
                // auf dem Dach wächst, was der Wind bringt
                int pick = Math.floorMod(x * 31 + z * 17 + x * z * 7, 11);
                Block plant = switch (pick) {
                    case 0, 5 -> Blocks.SHORT_GRASS;
                    case 1 -> Blocks.FERN;
                    case 2 -> Blocks.OXEYE_DAISY;
                    case 3 -> Blocks.DANDELION;
                    default -> null;
                };
                if (plant != null && z > -3) {
                    b.set(x, h + 1, z, s(plant));
                }
            }
        }
        // die Stube: Dielen, Wände aus Feldstein, eine Bretterdecke, die in der Mitte höher ist
        b.fill(-2, 0, -3, 2, 0, 2, planks());
        b.air(-2, 1, -3, 2, 2, 2).air(-1, 3, -3, 1, 3, 2);
        b.fill(-1, 4, -3, 1, 4, 2, planks());
        for (int x : new int[] {-2, 2}) {
            b.fill(x, 3, -3, x, 3, 2, beam(Direction.Axis.Z));
        }
        // der Giebel vorn aus Brettern, mit Windbrettern und einem Knauf
        b.fill(-3, 0, -4, 3, 0, -4, fieldstone());
        b.fill(-3, 1, -4, 3, 2, -4, frame());
        b.roof(RoofShape.GABLE_Z, -3, -4, 3, -4, 2, roof, frame(), Ornaments.small(Ornaments.spruceTrim()));
        int top = b.roofs();
        b.set(0, top + 1, -5, s(Blocks.SPRUCE_FENCE));
        for (int x : new int[] {-3, 3}) {
            b.fill(x, 1, -4, x, 2, -4, beam(Direction.Axis.Y));
        }
        window(b, -2, 2, -4, 1, Direction.NORTH, Direction.EAST, ModBlocks.GREEN_SHUTTERS.get());
        window(b, 2, 2, -4, 1, Direction.NORTH, Direction.EAST, ModBlocks.GREEN_SHUTTERS.get());
        b.set(0, 4, -4, pane());
        b.door(0, 1, -4, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        step(b, 0, -5, Direction.SOUTH, ModBlocks.ROUGH_FIELDSTONE.stairs().get());
        b.hangingLantern(0, 3, -5, Blocks.LANTERN);
        b.set(0, 4, -5, s(Blocks.IRON_CHAIN));
        // drinnen
        b.bed(-2, 1, 1, Blocks.BED.gray(), Direction.SOUTH);
        b.bed(-1, 1, 1, Blocks.BED.gray(), Direction.SOUTH);
        b.chestAt(0, 1, 2, Direction.NORTH);
        b.set(2, 1, 2, facing(Blocks.FURNACE, Direction.NORTH));
        Ornaments.chimney(b, 2, 2, 2, 6, Ornaments.FIELD);
        b.set(1, 1, 2, waterCauldron());
        b.set(2, 1, 0, barrel(Direction.UP));
        b.set(2, 2, 0, Ornaments.candles(2));
        b.set(-2, 1, -2, ModBlocks.OAK_TABLE.get());
        b.set(-2, 2, -2, s(Blocks.POTTED_FERN));
        b.set(-2, 1, -3, seat(ModBlocks.OAK_CHAIR.get(), Direction.SOUTH));
        b.set(-2, 1, -1, seat(ModBlocks.OAK_CHAIR.get(), Direction.NORTH));
        b.set(2, 1, -3, s(Blocks.CRAFTING_TABLE));
        b.hangingLantern(0, 3, 0, Blocks.LANTERN);
        Ornaments.rug(b, 0, 1, -1, 1, 0, Blocks.CARPET.green());
        // davor eine Bank, ein Hackklotz und Blumen
        b.set(-2, 0, -5, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
        b.set(3, 0, -5, barrel(Direction.UP));
        b.set(3, 1, -5, s(Blocks.POTTED_FERN));
        Ornaments.shrubs(b, Blocks.SPRUCE_LEAVES, -4, -4, 4, -4);
        b.set(-5, 0, 0, s(Blocks.FERN));
        b.set(5, 0, 2, s(Blocks.OXEYE_DAISY));
        b.workAt(1, 1, -1);
        b.entranceAt(0, 0, -6);
        b.anchor("camera", 1, 2, -2).anchor("look", -1, 1, 2);
    }

    // =====================================================================================
    // Speicher auf Findlingen
    // =====================================================================================

    /**
     * Der Speicher auf Findlingen („Stabbur“): unten eine kleine Vorratskammer aus liegenden Stämmen, die auf Steinen steht, damit keine Maus
     * hineinkommt, darüber weit auskragend die Schlafkammer; hinauf geht es über eine Außentreppe.
     */
    static void loft(PlanBuilder b) {
        BuildingSet roof = ModBlocks.RED_ROOF_TILES;
        Facade f = new Facade(b);
        b.foundation(-2, -2, 2, 2, fieldstone());
        b.yard(-4, -5, 5, 4);
        // die Findlinge
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if ((x + 2) % 2 == 0 && (z + 2) % 2 == 0 || Math.abs(x) <= 1 && Math.abs(z) <= 1) {
                    b.set(x, 0, z, Ornaments.FIELD.at(x, 0, z));
                }
            }
        }
        // die Kammer: Stämme, an den Ecken über Kreuz
        BlockState dark = s(Blocks.SPRUCE_LOG);
        for (int y = 1; y <= 4; y++) {
            for (int i = -2; i <= 2; i++) {
                b.set(i, y, -2, PlanBuilder.log(dark.getBlock(), Direction.Axis.X));
                b.set(i, y, 2, PlanBuilder.log(dark.getBlock(), Direction.Axis.X));
            }
            for (int i = (y & 1) == 0 ? -2 : -1; i <= ((y & 1) == 0 ? 2 : 1); i++) {
                b.set(-2, y, i, PlanBuilder.log(dark.getBlock(), Direction.Axis.Z));
                b.set(2, y, i, PlanBuilder.log(dark.getBlock(), Direction.Axis.Z));
            }
        }
        b.fill(-1, 1, -1, 1, 1, 1, planks());
        b.air(-1, 2, -1, 1, 4, 1);
        b.door(0, 2, -2, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        b.set(0, 0, -3, fieldstone());
        b.set(0, 1, -3, PlanBuilder.stairs(ModBlocks.ROUGH_FIELDSTONE.stairs().get(), Direction.SOUTH, Half.BOTTOM));
        b.set(0, 0, -4, PlanBuilder.stairs(ModBlocks.ROUGH_FIELDSTONE.stairs().get(), Direction.SOUTH, Half.BOTTOM));
        b.set(-2, 3, 0, pane());
        b.set(0, 3, 2, pane());
        b.chestAt(-1, 2, 1, Direction.NORTH);
        b.set(1, 2, 1, barrel(Direction.UP));
        b.set(1, 3, 1, barrel(Direction.NORTH));
        b.set(1, 2, 0, barrel(Direction.UP));
        b.set(-1, 2, 0, s(Blocks.HAY_BLOCK));
        b.hangingLantern(0, 4, 0, Blocks.LANTERN);
        // das Obergeschoss kragt ringsum aus, getragen von Knaggen
        b.fill(-3, 5, -3, 3, 5, 3, planks());
        for (int i = -3; i <= 3; i++) {
            b.set(i, 5, -3, beam(Direction.Axis.X)).set(i, 5, 3, beam(Direction.Axis.X));
            b.set(-3, 5, i, beam(Direction.Axis.Z)).set(3, 5, i, beam(Direction.Axis.Z));
        }
        for (int i : new int[] {-2, 2}) {
            b.set(i, 4, -3, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH, Half.TOP));
            b.set(i, 4, 3, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH, Half.TOP));
            b.set(-3, 4, i, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.EAST, Half.TOP));
            b.set(3, 4, i, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.WEST, Half.TOP));
        }
        f.front(-3, -3, 8, "|=====|", "|o|o|o|", "|f|f|f|");
        f.back(3, -3, 8, "|=====|", "|ffoff|", "|fffff|");
        f.left(-3, -3, 8, "|=====|", "|fofof|", "|fffff|");
        f.right(3, -3, 8, "|=====|", "|offf_|", "|ffff_|");
        b.air(-2, 6, -2, 2, 8, 2);
        b.roof(RoofShape.GABLE_Z, -3, -3, 3, 3, 9, roof, frame(), Ornaments.spruceTrim());
        int top = b.roofs();
        b.set(0, 10, -3, pane());
        b.set(0, 11, -3, pane());
        b.set(0, 10, 3, pane());
        dragonHead(b, 0, top, -4, Direction.NORTH);
        // die Außentreppe steigt an der rechten Seite von vorn nach hinten
        b.flight(4, 0, -4, Direction.SOUTH, 6, Blocks.SPRUCE_STAIRS);
        for (int i = 1; i < 6; i++) {
            b.set(4, i - 1, -4 + i, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH, Half.TOP));
        }
        for (int z = 2; z <= 3; z++) {
            b.set(4, 5, z, planks());
        }
        b.fill(4, 0, 3, 4, 4, 3, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
        b.set(4, 6, 3, s(Blocks.SPRUCE_FENCE));
        b.standingLantern(4, 7, 3, Blocks.LANTERN);
        b.air(4, 6, 2, 4, 8, 2);
        b.door(3, 6, 2, Blocks.SPRUCE_DOOR, Direction.WEST);
        // die Schlafkammer
        b.bed(-2, 6, 1, Blocks.BED.red(), Direction.SOUTH);
        b.bed(-1, 6, 1, Blocks.BED.red(), Direction.SOUTH);
        b.set(0, 6, 2, barrel(Direction.UP));
        b.set(0, 7, 2, Ornaments.candles(2));
        b.set(-2, 6, -2, ModBlocks.OAK_TABLE.get());
        b.set(-2, 7, -2, s(Blocks.POTTED_FERN));
        b.set(-1, 6, -2, seat(ModBlocks.OAK_CHAIR.get(), Direction.WEST));
        b.set(2, 6, -2, facing(Blocks.LOOM, Direction.WEST));
        b.fill(-2, 9, 0, 2, 9, 0, beam(Direction.Axis.X));
        b.hangingLantern(0, 8, 0, Blocks.LANTERN);
        Ornaments.rug(b, 0, 6, -1, 1, 0, Blocks.CARPET.red());
        // im Schutz der Auskragung lagert Holz, daneben ein Hackklotz
        Ornaments.woodpileZ(b, -3, -1, 1, 0, 2);
        b.set(-4, 0, -3, PlanBuilder.log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
        Ornaments.path(b, 0, -5, 4, -5, Ornaments.PATH);
        Ornaments.shrubs(b, Blocks.SPRUCE_LEAVES, -4, 3, -3, 4);
        b.workAt(1, 6, 0);
        b.mark(0, 2, 0);
        b.entranceAt(0, 0, -6);
        b.anchor("camera", 2, 7, 0).anchor("look", -2, 6, 1);
    }

    // =====================================================================================
    // Stabhalle
    // =====================================================================================

    /**
     * Stabhalle: das Haus eines reichen Jarls. Um eine hohe Mitte läuft ein niedriger Umgang mit eigenem Dach, darüber ragt steil das obere
     * Dach mit Drachenköpfen und einem Dachreiter auf; vorn liegt eine offene Laube mit geschnitzten Pfosten.
     */
    static void staveHall(PlanBuilder b) {
        BuildingSet roof = ModBlocks.RED_ROOF_TILES;
        Trim trim = Ornaments.spruceTrim();
        Facade f = new Facade(b);
        b.footing(-5, -4, 5, 4, fieldstone());
        CountryHouses.plinth(b, -5, -4, 5, 4, Ornaments.FIELD);
        b.fill(-4, 0, -3, 4, 0, 3, planks());
        // die Laube vorn und die Wände des Umgangs
        f.front(-3, -4, 3, "f=ff=ff=f", "f|of_fo|f", "f|ff_ff|f");
        f.back(4, -5, 3, "|=========|", "|fofo|ofof|", "|ffff|ffff|");
        f.left(-5, -4, 3, "|=======|", "|ffofoff|", "|fffffff|");
        f.right(5, -4, 3, "|=======|", "|ffofoff|", "|fffffff|");
        b.air(-4, 1, -2, 4, 3, 3);
        b.roof(RoofShape.HIP, -5, -4, 5, 4, 4, roof, frame(), Ornaments.plain(roof));
        b.roofs();
        b.upToRoof(-4, -3, 4, -3, 4, frame());
        // die hohe Mitte: Wände mit Fenstern über dem Umgang, darauf das steile Dach
        b.air(-3, 5, -2, 3, 9, 2);
        f.front(-2, -3, 8, "|=|=|=|", "|o|o|o|", "|f|f|f|");
        f.back(2, -3, 8, "|=|=|=|", "|o|o|o|", "|f|f|f|");
        f.left(-3, -2, 8, "|===|", "|ofo|", "|fff|");
        f.right(3, -2, 8, "|===|", "|ofo|", "|fff|");
        b.roof(RoofShape.GABLE_X, -3, -2, 3, 2, 9, 2, 2, roof, frame(), trim);
        int top = b.roofs();
        for (int side = -1; side <= 1; side += 2) {
            b.set(3 * side, 11, 0, pane());
            b.set(3 * side, 12, 0, pane());
            dragonHead(b, 4 * side, top, 0, side < 0 ? Direction.WEST : Direction.EAST);
            // die untere Laube trägt kleine Knäufe an den Ecken
            b.set(6 * side, 5, -5, s(Blocks.SPRUCE_FENCE));
        }
        // der Dachreiter
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                boolean post = x != 0 && z != 0;
                if (post) {
                    b.fill(x, top - 1, z, x, top + 2, z, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
                }
            }
        }
        b.hangingLantern(0, top + 2, 0, Blocks.LANTERN);
        b.set(0, top + 3, 0, planks());
        int tip = b.hipRoof(-2, -2, 2, 2, top + 3, roof.stairs().get(), s(roof.base().get()));
        b.set(0, tip + 1, 0, s(Blocks.SPRUCE_FENCE));
        b.set(0, tip + 2, 0, s(Blocks.LIGHTNING_ROD.weathering().unaffected()));
        // die vier Stützen der Mitte, dazwischen Kopfbänder
        for (int x : new int[] {-3, 3}) {
            for (int z : new int[] {-2, 2}) {
                b.fill(x, 1, z, x, 5, z, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
            }
            b.fill(x, 5, -1, x, 5, 1, beam(Direction.Axis.Z));
        }
        for (int z : new int[] {-2, 2}) {
            b.fill(-2, 5, z, 2, 5, z, beam(Direction.Axis.X));
        }
        // die Laube: geschnitzte Pfosten, Geländer, Bänke
        for (int x = -5; x <= 5; x += 2) {
            b.fill(x, 1, -4, x, 3, -4, PlanBuilder.log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
        }
        for (int x = -4; x <= 4; x += 2) {
            b.set(x, 3, -4, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
            if (x != 0) {
                b.set(x, 1, -4, s(Blocks.SPRUCE_FENCE));
            }
        }
        b.set(0, 1, -4, s(Blocks.AIR)).set(0, 2, -4, s(Blocks.AIR));
        b.door(0, 1, -3, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        step(b, 0, -5, Direction.SOUTH, ModBlocks.ROUGH_FIELDSTONE.stairs().get());
        for (int x : new int[] {-1, 1}) {
            b.set(x, 0, -5, Ornaments.FIELD.at(x, 0, -5));
            b.standingLantern(x, 1, -5, Blocks.LANTERN);
        }
        // drinnen: das Feuer in der Mitte, Bänke, Betten in den Seiten des Umgangs, hinten die Küche
        b.set(0, 1, 0, litCampfire());
        for (int x : new int[] {-1, 1}) {
            b.set(x, 1, 0, PlanBuilder.slab(ModBlocks.ROUGH_FIELDSTONE.slab().get(), SlabType.BOTTOM));
            b.set(2 * x, 1, 0, seat(ModBlocks.OAK_BENCH.get(), x < 0 ? Direction.EAST : Direction.WEST));
            b.set(2 * x, 1, 1, seat(ModBlocks.OAK_BENCH.get(), x < 0 ? Direction.EAST : Direction.WEST));
            Ornaments.chainLantern(b, 2 * x, 9, 0, 3, Blocks.LANTERN);
            b.fill(2 * x, 9, -1, 2 * x, 9, 1, beam(Direction.Axis.Z));
        }
        b.bed(-4, 1, -1, Blocks.BED.red(), Direction.NORTH);
        b.bed(-4, 1, 2, Blocks.BED.red(), Direction.SOUTH);
        b.bed(4, 1, 2, Blocks.BED.red(), Direction.SOUTH);
        b.set(4, 1, -2, facing(Blocks.LOOM, Direction.WEST));
        b.set(4, 1, -1, barrel(Direction.UP));
        b.set(4, 2, -1, Ornaments.candles(3));
        b.chestAt(-2, 1, 3, Direction.NORTH);
        b.set(-1, 1, 3, barrel(Direction.UP));
        b.set(0, 1, 3, facing(Blocks.FURNACE, Direction.NORTH));
        b.set(1, 1, 3, waterCauldron());
        b.set(2, 1, 3, s(Blocks.CRAFTING_TABLE));
        b.set(-1, 2, 3, s(Blocks.POTTED_FERN));
        for (int x : new int[] {-4, 4}) {
            b.hangingLantern(x, 3, 0, Blocks.LANTERN);
            b.set(x, 4, 0, beam(Direction.Axis.X));
        }
        b.yard(-6, -6, 6, -5);
        Ornaments.path(b, 0, -6, 0, -5, Ornaments.PATH);
        Ornaments.shrubs(b, Blocks.SPRUCE_LEAVES, -5, -5, 5, -5, -4, -5, 4, -5);
        b.workAt(0, 1, 2);
        b.mark(-2, 1, -1).mark(2, 1, -1);
        b.entranceAt(0, 0, -7);
        b.anchor("camera", 2, 2, 2).anchor("look", -3, 3, -2);
        b.anchor("camera2", 0, 7, -1).anchor("look2", 0, 1, 3);
    }

    /** Laterne an einem Ausleger neben einer Tür (für die Höfe). */
    static void lantern(PlanBuilder b, int x, int y, int z, Direction out) {
        bracketLantern(b, x, y, z, out, Blocks.LANTERN);
    }
}
