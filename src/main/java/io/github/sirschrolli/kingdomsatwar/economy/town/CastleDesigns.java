package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.block.BattlementBlock;
import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;

/**
 * Die Bausteine des Burgplans (seit 3.2.0): eckiger und runder Mauerturm, Mauerstück mit Schießscharten, Mauerstück mit
 * Treppe, Torhaus. Alle passen in das Raster von {@link CastleGrid}: Türme (7 × 7) stehen auf den Kreuzungen, Mauern und
 * Tore (17 lang) dazwischen, und sie berühren einander genau. Der Wehrgang liegt überall auf derselben Höhe (Boden bei y =
 * {@link #WALK}, man steht eine Lage darüber), entlang der Linie z = 0 der Mauern; die Türme haben auf dieser Höhe in der
 * Mitte jeder Seite eine Tür – so läuft der Wehrgang durch sie hindurch rundum. Vorn (−z) ist die Innenseite der Burg (zum
 * Stadtbanner hin), hinten (+z) die Feldseite mit den Zinnen.
 */
final class CastleDesigns {
    /** Boden des Wehrgangs (man steht eine Lage darüber). */
    static final int WALK = 6;
    /** Boden der Plattform (des Dachbodens beim runden Turm). */
    static final int TOP = 12;
    /** Die Bausteine in der Reihenfolge der Entwürfe des Burgplans. */
    static final int SQUARE_TOWER = 0;
    static final int ROUND_TOWER = 1;
    static final int WALL = 2;
    static final int STAIR_WALL = 3;
    static final int GATEHOUSE = 4;

    private CastleDesigns() {}

    // =====================================================================================
    // Baustoffe
    // =====================================================================================

    private static BlockState s(Block block) {
        return block.defaultBlockState();
    }

    /** Mauerwerk aus Burgstein, hier und da ein verwitterter, bemooster Quader. */
    private static BlockState stone(int x, int y, int z) {
        int h = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        return Math.floorMod(h, 13) == 0 ? s(ModBlocks.WEATHERED_STONE_BRICKS.base().get()) : s(ModBlocks.MEDIEVAL_STONE.base().get());
    }

    /** Der Sockel aus groben Feldsteinen (und das Fundament darunter). */
    private static BlockState plinth() {
        return s(ModBlocks.ROUGH_FIELDSTONE.base().get());
    }

    /** Eckquader, Gesimse und Torgewände aus dunklem Stein. */
    private static BlockState trim() {
        return s(ModBlocks.DARK_STONE_BRICKS.base().get());
    }

    private static BlockState battlement(Direction out) {
        return ModBlocks.MEDIEVAL_STONE_BATTLEMENT.get().defaultBlockState().setValue(BattlementBlock.FACING, out);
    }

    /** Die niedrige Brüstung an der Innenseite des Wehrgangs. */
    private static BlockState parapet() {
        return s(ModBlocks.MEDIEVAL_STONE.wall().get());
    }

    private static BlockState ladder(Direction facing) {
        return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing);
    }

    private static BlockState air() {
        return Blocks.AIR.defaultBlockState();
    }

    // =====================================================================================
    // Türme
    // =====================================================================================

    /**
     * Eckiger Mauerturm: Mauern aus Burgstein mit dunklen Eckquadern und zwei Gesimsen (auf Höhe des Wehrgangs und unter der
     * Plattform), Schießscharten, unten die Tür zum Hof, auf Höhe des Wehrgangs vier Türen, eine Leiter bis hinauf auf die
     * Plattform mit Zinnenkranz und Fahne.
     */
    static void squareTower(PlanBuilder b) {
        b.foundation(-3, -3, 3, 3, plinth());
        // der Boden innen liegt auf Höhe des Geländes (man geht ebenerdig hinein), außen ein Sockel aus Feldstein
        b.fill(-3, -1, -3, 3, -1, 3, plinth());
        b.fill(-2, -1, -2, 2, -1, 2, s(Blocks.COBBLESTONE));
        for (int y = 0; y <= TOP; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3;
                    boolean corner = Math.abs(x) == 3 && Math.abs(z) == 3;
                    if (!edge) {
                        b.set(x, y, z, air());
                    } else {
                        b.set(x, y, z, y == 0 ? plinth() : corner || y == WALK || y == TOP ? trim() : stone(x, y, z));
                    }
                }
            }
        }
        b.fill(-2, WALK, -2, 2, WALK, 2, s(Blocks.SPRUCE_PLANKS));
        b.fill(-2, TOP, -2, 2, TOP, 2, s(ModBlocks.MEDIEVAL_STONE.base().get()));
        towerInside(b);
        // der Zinnenkranz, an den Ecken volle Quader, in der Mitte die Fahne
        for (int i = -2; i <= 2; i++) {
            b.set(i, TOP + 1, -3, battlement(Direction.NORTH));
            b.set(i, TOP + 1, 3, battlement(Direction.SOUTH));
            b.set(-3, TOP + 1, i, battlement(Direction.WEST));
            b.set(3, TOP + 1, i, battlement(Direction.EAST));
        }
        for (int x : new int[] {-3, 3}) {
            for (int z : new int[] {-3, 3}) {
                b.set(x, TOP + 1, z, trim());
            }
        }
        b.set(-1, TOP + 1, -1, s(Blocks.SPRUCE_FENCE));
        b.set(-1, TOP + 2, -1, s(Blocks.SPRUCE_FENCE));
        b.set(-1, TOP + 3, -1, Blocks.BANNER.red().defaultBlockState());
        towerDoors(b);
        slits(b, true);
        b.entranceAt(0, 0, -4);
    }

    /**
     * Runder Mauerturm: ein Kreis aus Burgstein (sieben Blöcke breit) mit denselben Böden, Türen und Schießscharten wie der
     * eckige, oben ein spitzes Kegeldach aus Schieferschindeln mit Fahne.
     */
    static void roundTower(PlanBuilder b) {
        for (int z = -3; z <= 3; z++) {
            int w = half(z, 3.5);
            b.foundation(-w, z, w, z, plinth());
            b.fill(-w, -1, z, w, -1, z, plinth());
        }
        // die Mauer reicht eine Lage über den Boden des Dachbodens (dort hat man unter dem Kegel Kopffreiheit)
        for (int y = 0; y <= TOP + 1; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    if (!in(x, z, 3.5)) {
                        continue;
                    }
                    if (in(x, z, 2.5)) {
                        b.set(x, y, z, air());
                    } else {
                        b.set(x, y, z, y == 0 ? plinth() : y == WALK || y == TOP ? trim() : stone(x, y, z));
                    }
                }
            }
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (in(x, z, 2.5)) {
                    b.set(x, -1, z, s(Blocks.COBBLESTONE));
                    b.set(x, WALK, z, s(Blocks.SPRUCE_PLANKS));
                    b.set(x, TOP, z, s(Blocks.SPRUCE_PLANKS));
                }
            }
        }
        towerInside(b);
        cone(b, TOP + 2, ModBlocks.DARK_SLATE_SHINGLES);
        towerDoors(b);
        slits(b, false);
        b.entranceAt(0, 0, -4);
    }

    /** Halbe Breite der Reihe z eines Kreises mit Radius r (in ganzen Blöcken). */
    private static int half(int z, double r) {
        return (int) Math.floor(Math.sqrt(Math.max(0.0, r * r - z * z)));
    }

    private static boolean in(int x, int z, double r) {
        return x * x + z * z <= r * r;
    }

    /** Leiter vom Boden bis zur Plattform (an der Rückwand neben der Tür), Laternen, ein paar Fässer. */
    private static void towerInside(PlanBuilder b) {
        for (int y = 0; y <= TOP; y++) {
            b.set(1, y, 2, ladder(Direction.NORTH));
        }
        b.hangingLantern(-1, WALK - 1, -1, ModBlocks.STEEL_LANTERN.get());
        b.hangingLantern(-1, TOP - 1, 0, ModBlocks.STEEL_LANTERN.get());
        b.set(-2, 0, 1, Blueprints.barrel(Direction.UP));
        b.set(-1, 0, 2, Blueprints.barrel(Direction.UP));
        b.set(-2, 1, 1, Blueprints.barrel(Direction.UP));
        b.set(-2, WALK + 1, 1, Blueprints.barrel(Direction.UP));
    }

    /** Unten die Tür (ebenerdig), auf Höhe des Wehrgangs eine Tür in der Mitte jeder Seite. */
    private static void towerDoors(PlanBuilder b) {
        Block door = ModBlocks.CASTLE_DOOR.get();
        b.door(0, 0, -3, door, Direction.SOUTH);
        b.door(0, WALK + 1, -3, door, Direction.SOUTH);
        b.door(0, WALK + 1, 3, door, Direction.NORTH);
        b.door(-3, WALK + 1, 0, door, Direction.EAST);
        b.door(3, WALK + 1, 0, door, Direction.WEST);
    }

    /** Schießscharten: unten an den Seiten und hinten, oben über den Türen des Wehrgangs (der eckige Turm auch neben ihnen). */
    private static void slits(PlanBuilder b, boolean square) {
        BlockState bars = s(Blocks.IRON_BARS);
        for (int y = 3; y <= 4; y++) {
            b.set(-3, y, 0, bars);
            b.set(3, y, 0, bars);
            b.set(0, y, 3, bars);
        }
        for (int y = 9; y <= 10; y++) {
            b.set(0, y, -3, bars);
            b.set(0, y, 3, bars);
            b.set(-3, y, 0, bars);
            b.set(3, y, 0, bars);
        }
        if (square) {
            for (int y = 3; y <= 4; y++) {
                b.set(-2, y, -3, bars);
                b.set(2, y, -3, bars);
            }
        }
    }

    /**
     * Kegeldach über dem runden Turm: Ringe aus Dachtreppen, je Lage einen Block enger (die Treppen steigen zur Mitte hin an),
     * oben eine Spitze mit Fahne. Innen bleibt es hohl (ein Dachboden).
     */
    private static void cone(PlanBuilder b, int y0, BuildingSet roof) {
        double[] radii = {3.5, 2.5, 1.5};
        for (int k = 0; k < radii.length; k++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    if (in(x, z, radii[k]) && !in(x, z, radii[k] - 1.0)) {
                        // die Schrägen des untersten Rings haben keine Nachbarn, an denen sie Ecke würden: dort volle Schindeln
                        boolean lonelyCorner = k == 0 && Math.abs(x) == Math.abs(z);
                        b.set(x, y0 + k, z, lonelyCorner ? s(roof.base().get()) : coneStairs(roof.stairs().get(), x, z));
                    }
                }
            }
        }
        b.set(0, y0 + 2, 0, s(roof.base().get()));
        b.set(0, y0 + 3, 0, s(roof.base().get()));
        b.set(0, y0 + 4, 0, s(Blocks.SPRUCE_FENCE));
        b.set(0, y0 + 5, 0, Blocks.BANNER.red().defaultBlockState());
    }

    /** Die Dachtreppe an (x, z) eines Kegels: steigt zur Mitte hin an; genau auf der Diagonale eine Außenecke. */
    private static BlockState coneStairs(Block stairs, int x, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        if (ax > az) {
            return PlanBuilder.stairs(stairs, x > 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM);
        }
        if (az > ax) {
            return PlanBuilder.stairs(stairs, z > 0 ? Direction.NORTH : Direction.SOUTH, Half.BOTTOM);
        }
        if (z < 0) {
            return PlanBuilder.stairs(stairs, Direction.SOUTH, Half.BOTTOM, x < 0 ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT);
        }
        return PlanBuilder.stairs(stairs, Direction.NORTH, Half.BOTTOM, x > 0 ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT);
    }

    // =====================================================================================
    // Mauern
    // =====================================================================================

    /** Mauerstück mit Schießscharten: vier Blöcke dick, außen Zinnen, innen eine Brüstung, dazwischen der Wehrgang. */
    static void wall(PlanBuilder b) {
        wallBody(b, -HALF_WALL, HALF_WALL);
        BlockState bars = s(Blocks.IRON_BARS);
        for (int x : new int[] {-6, -2, 2, 6}) {
            b.set(x, 3, 1, bars);
            b.set(x, 4, 1, bars);
        }
        for (int x : new int[] {-4, 4}) {
            b.standingLantern(x, WALK + 2, -2, ModBlocks.STEEL_LANTERN.get());
        }
        b.entranceAt(0, 0, -3);
    }

    /**
     * Mauerstück mit Treppe: wie das andere, dazu innen eine Treppe aus Burgstein vom Boden (sie beginnt auf Höhe des Geländes)
     * hinauf zum Wehrgang.
     */
    static void stairWall(PlanBuilder b) {
        wallBody(b, -HALF_WALL, HALF_WALL);
        BuildingSet set = ModBlocks.MEDIEVAL_STONE;
        int x0 = -6;
        b.foundation(x0, -3, x0 + WALK, -3, plinth());
        for (int i = 0; i <= WALK; i++) {
            int x = x0 + i;
            for (int f = 0; f < i; f++) {
                b.set(x, f, -3, f == 0 ? plinth() : stone(x, f, -3));
            }
            b.set(x, i, -3, PlanBuilder.stairs(set.stairs().get(), Direction.EAST, Half.BOTTOM));
        }
        // oben der Durchlass in der Brüstung, Schießscharten, Laternen
        b.set(x0 + WALK, WALK + 1, -2, air());
        BlockState bars = s(Blocks.IRON_BARS);
        for (int x : new int[] {-6, -2, 2, 6}) {
            b.set(x, 3, 1, bars);
            b.set(x, 4, 1, bars);
        }
        b.standingLantern(-8, WALK + 2, -2, ModBlocks.STEEL_LANTERN.get());
        b.standingLantern(4, WALK + 2, -2, ModBlocks.STEEL_LANTERN.get());
        b.entranceAt(x0 - 1, 0, -3);
    }

    /** Halbe Länge eines Mauerstücks (zwischen zwei Türmen). */
    static final int HALF_WALL = (CastleGrid.PITCH - 7) / 2;

    /**
     * Der Leib einer Mauer von x0 bis x1: Sockel, Mauerwerk bis zum Wehrgang, außen Gesims und Zinnen, innen die Brüstung (z von
     * −2 innen bis 1 außen; der Wehrgang bei z = −1 und 0).
     */
    private static void wallBody(PlanBuilder b, int x0, int x1) {
        b.foundation(x0, -2, x1, 1, plinth());
        b.fill(x0, 0, -2, x1, 0, 1, plinth());
        for (int y = 1; y <= WALK; y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = -2; z <= 1; z++) {
                    b.set(x, y, z, y == WALK && z == 1 ? trim() : stone(x, y, z));
                }
            }
        }
        for (int x = x0; x <= x1; x++) {
            b.set(x, WALK + 1, 1, battlement(Direction.SOUTH));
            b.set(x, WALK + 1, -2, parapet());
        }
    }

    // =====================================================================================
    // Torhaus
    // =====================================================================================

    /**
     * Torhaus: ein Torweg durch die Mauer (drei breit, vier hoch) mit Gewände und Schlussstein aus dunklem Stein, das
     * hochgezogene Fallgitter (seine Spitzen schauen heraus), offene Torflügel, eine Laterne. Darüber der Wehrgang mit Zinnen und
     * die Torstube unter einem Satteldach, durch die der Wehrgang hindurchführt; an ihr die Fahne.
     */
    static void gatehouse(PlanBuilder b) {
        // links und rechts ein Stück Mauer bis zu den Türmen, in der Mitte das Torhaus (sieben tief)
        wallBody(b, -HALF_WALL, -5);
        wallBody(b, 5, HALF_WALL);
        b.foundation(-4, -3, 4, 3, plinth());
        // der Torweg liegt auf Höhe des Geländes (gepflastert), daneben der Sockel
        b.fill(-1, -1, -3, 1, -1, 3, s(Blocks.COBBLESTONE));
        for (int y = 0; y <= WALK; y++) {
            for (int x = -4; x <= 4; x++) {
                for (int z = -3; z <= 3; z++) {
                    boolean passage = Math.abs(x) <= 1 && y <= 4;
                    b.set(x, y, z, passage ? air() : y == 0 ? plinth() : y == WALK && Math.abs(z) == 3 ? trim() : stone(x, y, z));
                }
            }
        }
        // Gewände, Sturz und Schlussstein an beiden Seiten des Torwegs
        for (int z : new int[] {-3, 3}) {
            for (int y = 0; y <= 4; y++) {
                b.set(-2, y, z, trim());
                b.set(2, y, z, trim());
            }
            for (int x = -2; x <= 2; x++) {
                b.set(x, 5, z, trim());
            }
            b.set(0, 5, z, s(Blocks.CHISELED_STONE_BRICKS));
        }
        // das Fallgitter hochgezogen, die Torflügel offen, eine Laterne im Torweg
        for (int x = -1; x <= 1; x++) {
            b.set(x, 4, 2, s(Blocks.IRON_BARS));
        }
        openLeaf(b, -1, -2, true);
        openLeaf(b, 1, -2, false);
        // (die Torflügel stehen ebenerdig: unten auf dem Pflaster)
        b.hangingLantern(0, 4, 1, ModBlocks.STEEL_LANTERN.get());
        // der Wehrgang: außen Zinnen (auch an den Seiten, wo das Torhaus vor die Mauer tritt), innen Brüstung
        for (int x = -4; x <= 4; x++) {
            b.set(x, WALK + 1, 3, battlement(Direction.SOUTH));
            b.set(x, WALK + 1, -3, parapet());
        }
        b.set(-4, WALK + 1, 2, battlement(Direction.WEST));
        b.set(4, WALK + 1, 2, battlement(Direction.EAST));
        // die Torstube: Mauern bis unter das Dach, Türen für den Wehrgang, Fenster, innen die Winde
        for (int y = WALK + 1; y <= WALK + 4; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean edge = Math.abs(x) == 3 || Math.abs(z) == 2;
                    b.set(x, y, z, edge ? (Math.abs(x) == 3 && Math.abs(z) == 2 ? trim() : stone(x, y, z)) : air());
                }
            }
        }
        b.fill(-2, WALK, -1, 2, WALK, 1, s(Blocks.SPRUCE_PLANKS));
        Block door = ModBlocks.CASTLE_DOOR.get();
        b.door(-3, WALK + 1, 0, door, Direction.EAST);
        b.door(3, WALK + 1, 0, door, Direction.WEST);
        b.set(-1, WALK + 2, -2, s(ModBlocks.LEADED_GLASS_PANE.get()));
        b.set(1, WALK + 2, -2, s(ModBlocks.LEADED_GLASS_PANE.get()));
        for (int x : new int[] {-2, 2}) {
            b.set(x, WALK + 2, 2, s(Blocks.IRON_BARS));
            b.set(x, WALK + 3, 2, s(Blocks.IRON_BARS));
        }
        // die Winde des Fallgitters, ein Fass, vom First an einer Kette die Laterne
        b.set(1, WALK + 1, 1, Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR)
                .setValue(GrindstoneBlock.FACING, Direction.EAST));
        b.set(-2, WALK + 1, 1, Blueprints.barrel(Direction.UP));
        b.fill(0, WALK + 5, 0, 0, WALK + 7, 0, s(Blocks.IRON_CHAIN));
        b.hangingLantern(0, WALK + 4, 0, ModBlocks.STEEL_LANTERN.get());
        // durch ein Loch in der Decke des Torwegs (die Pechnase) führt eine Leiter hinauf in die Torstube
        for (int y = 0; y <= WALK; y++) {
            b.set(-1, y, 0, ladder(Direction.EAST));
        }
        b.set(0, WALK + 3, 3, Blueprints.wallBanner(Blocks.WALL_BANNER.red(), Direction.SOUTH));
        b.gableAlongX(-3, 3, -2, 2, WALK + 5, ModBlocks.DARK_SLATE_SHINGLES.stairs().get(), Blueprints.roofBlock(ModBlocks.DARK_SLATE_SHINGLES),
                s(ModBlocks.MEDIEVAL_STONE.base().get()));
        b.entranceAt(0, 0, -4);
    }

    /**
     * Ein offener Torflügel (eine Burgtür), dessen Angel an der Seite des Torwegs sitzt (mit Blick nach Süden liegt links
     * Osten: der westliche Flügel hat die Angel rechts).
     */
    private static void openLeaf(PlanBuilder b, int x, int z, boolean rightHinge) {
        Blueprints.door(b, x, 0, z, ModBlocks.CASTLE_DOOR.get(), Direction.SOUTH, rightHinge);
        b.set(x, 0, z, b.get(x, 0, z).setValue(DoorBlock.OPEN, true));
        b.set(x, 1, z, b.get(x, 1, z).setValue(DoorBlock.OPEN, true));
    }
}
