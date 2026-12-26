package io.github.sirschrolli.kingdomsatwar.economy.town;

import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.barrel;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.beam;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.bracketLantern;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.bush;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.facing;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.fieldstone;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.flowerBox;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.frame;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.lanternPost;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.litCampfire;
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
import io.github.sirschrolli.kingdomsatwar.glass.GlassBenchBlock;
import io.github.sirschrolli.kingdomsatwar.glass.WindowPattern;
import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.Glassworks;
import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import io.github.sirschrolli.kingdomsatwar.registry.Jails;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Öffentliche Bauten und Höfe seit 1.0 Beta 17: Kaserne mit Wehrgang, Sternwarte, Königshalle, Kerkerhof, Herberge mit Laubengang, Glashütte
 * mit Kegelofen, Stollen im Fels, Weingarten und Kornfeld. Wie bei {@link Blueprints}: vorn ist −z, y = 0 ist der Fußboden eine Lage über
 * dem Gelände.
 */
final class CivicDesigns {
    private CivicDesigns() {}

    private static BlockState logY(Block log) {
        return PlanBuilder.log(log, Direction.Axis.Y);
    }

    private static BlockState logX(Block log) {
        return PlanBuilder.log(log, Direction.Axis.X);
    }

    private static BlockState logZ(Block log) {
        return PlanBuilder.log(log, Direction.Axis.Z);
    }

    private static BlockState ladder(Direction facing) {
        return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing);
    }

    /** Ein Buntglasfenster in den Farben seines Musters. */
    private static BlockState glass(WindowPattern pattern, Direction.Axis axis) {
        return Glassworks.STAINED_WINDOW.get().with(pattern, pattern.ground(), pattern.figure(), axis);
    }

    /** Ein Zeichen für ein Buntglasfenster in einer Wand (siehe {@link Facade}). */
    private static Facade.Key glassKey(WindowPattern pattern) {
        return (x, y, z, out) -> glass(pattern, out.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z);
    }

    /** Eine Pritsche der Kaserne: ein Bett, das nicht als Schlafplatz für Bewohner zählt. */
    private static void bunk(PlanBuilder b, int x, int y, int z, Block bed, Direction facing) {
        BlockState state = bed.defaultBlockState().setValue(BedBlock.FACING, facing);
        b.set(x, y, z, state.setValue(BedBlock.PART, BedPart.FOOT));
        b.set(x + facing.getStepX(), y, z + facing.getStepZ(), state.setValue(BedBlock.PART, BedPart.HEAD));
    }

    // =====================================================================================
    // Dieselben Bauten in anderen Farben, spiegelverkehrt
    // =====================================================================================

    /** Die Kaserne mit Wehrgang aus hellem Mauerstein, das Fachwerk weiß, die Dächer rot. */
    static void armouryRed(PlanBuilder b) {
        Paint.variant(CivicDesigns::armoury, true, new Paint().set(ModBlocks.DARK_SLATE_SHINGLES, ModBlocks.RED_ROOF_TILES)
                .set(ModBlocks.DARK_STONE_BRICKS, ModBlocks.WEATHERED_STONE_BRICKS).swap(Blocks.DEEPSLATE_BRICKS, Blocks.STONE_BRICKS)
                .swap(Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.CRACKED_STONE_BRICKS)
                .swap(ModBlocks.DARK_STONE_BRICK_BATTLEMENT.get(), ModBlocks.MEDIEVAL_STONE_BATTLEMENT.get())
                .swap(ModBlocks.DARK_TIMBER_FRAME.get(), ModBlocks.TIMBER_FRAME.get())
                .swap(ModBlocks.DARK_TIMBER_FRAME_CROSS.get(), ModBlocks.TIMBER_FRAME_CROSS.get())
                .swap(Blocks.WALL_BANNER.red(), Blocks.WALL_BANNER.blue()).swap(Blocks.BANNER.red(), Blocks.BANNER.blue())
                .swap(Blocks.BED.red(), Blocks.BED.blue()).swap(Blocks.CARPET.red(), Blocks.CARPET.blue())).accept(b);
    }

    /** Die Sternwarte aus Ziegeln mit einer Kuppel aus Schiefer. */
    static void starTowerBrick(PlanBuilder b) {
        Paint.variant(CivicDesigns::starTower, true, new Paint().set(ModBlocks.COPPER_ROOF, ModBlocks.DARK_SLATE_SHINGLES)
                .set(ModBlocks.DARK_SLATE_SHINGLES, ModBlocks.RED_ROOF_TILES).limeToBrick().shutters().swap(Blocks.BED.cyan(), Blocks.BED.purple())
                .swap(Blocks.CARPET.cyan(), Blocks.CARPET.purple())).accept(b);
    }

    /** Der Kerkerhof aus hellem Mauerwerk unter braunen Ziegeln. */
    static void jailYardBrown(PlanBuilder b) {
        Paint.variant(CivicDesigns::jailYard, true, new Paint().set(ModBlocks.DARK_SLATE_SHINGLES, ModBlocks.BROWN_ROOF_TILES)
                .set(ModBlocks.DARK_STONE_BRICKS, ModBlocks.WEATHERED_STONE_BRICKS).swap(Blocks.DEEPSLATE_BRICKS, Blocks.STONE_BRICKS)
                .swap(Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.CRACKED_STONE_BRICKS)
                .swap(ModBlocks.DARK_STONE_BRICK_BATTLEMENT.get(), ModBlocks.MEDIEVAL_STONE_BATTLEMENT.get())).accept(b);
    }

    /** Die Herberge mit Laubengang: rotes Dach, die Gefache ockerfarben verputzt. */
    static void galleryInnRed(PlanBuilder b) {
        Paint.variant(CivicDesigns::galleryInn, true, new Paint().set(ModBlocks.BROWN_ROOF_TILES, ModBlocks.RED_ROOF_TILES)
                .plaster(ModBlocks.CLAY_PLASTER).weatheredToLime().spruceToDark()).accept(b);
    }

    /** Die Glashütte mit Kegelofen unter Schiefer. */
    static void kilnHouseSlate(PlanBuilder b) {
        Paint.variant(CivicDesigns::kilnHouse, true, new Paint().set(ModBlocks.RED_ROOF_TILES, ModBlocks.DARK_SLATE_SHINGLES).spruceToDark()
                .swap(Blocks.BED.orange(), Blocks.BED.cyan())).accept(b);
    }

    // =====================================================================================
    // Kaserne mit Wehrgang
    // =====================================================================================

    /**
     * Kaserne mit Wehrgang (acht Soldaten mehr): unten die Waffenkammer aus dunklem Stein, darüber ringsum vorkragend ein Schlafsaal aus
     * dunklem Fachwerk mit Schießscharten; an der rechten vorderen Ecke ein Wachturm mit Zinnen unter einem eigenen Dach. Vor dem Tor ein
     * eingezäunter Übungsplatz mit Strohpuppen, Zielscheibe und Laternen.
     */
    static void armoury(PlanBuilder b) {
        BuildingSet roof = ModBlocks.DARK_SLATE_SHINGLES;
        Trim trim = new Trim(Blocks.DARK_OAK_STAIRS, s(Blocks.DARK_OAK_PLANKS), roof.slab().get(), 1);
        BlockState dark = s(Blocks.DARK_OAK_PLANKS);
        Block battlement = ModBlocks.DARK_STONE_BRICK_BATTLEMENT.get();
        Block steel = ModBlocks.STEEL_LANTERN.get();
        Facade f = new Facade(b).key('r', s(Blocks.IRON_BARS)).key('v', Facade.bracket(ModBlocks.DARK_STONE_BRICKS.stairs().get()));
        b.footing(-6, -3, 4, 3, fieldstone());
        b.footing(2, -6, 6, -2, fieldstone());
        plinth(b, -6, -3, 4, 3, Ornaments.DARK);
        plinth(b, 2, -6, 6, -2, Ornaments.DARK);
        b.fill(-5, 0, -2, 3, 0, 2, s(Blocks.STONE_BRICKS));
        // unten: dunkler Stein mit Eckquadern und Schießscharten, vorn das zweiflüglige Tor
        f.front(-3, -6, 4, "SDDDDDDDDDS", "SDrSSSSrDDS", "SDrS__SrDDS", "SDDS__SDDDS");
        f.back(3, -6, 4, "SDDDDDDDDDS", "SDrDDrDDrDS", "SDDDDDDDDDS", "SDDDDDDDDDS");
        f.left(-6, -3, 4, "SDDDDDS", "SDrDrDS", "SDDDDDS", "SDDDDDS").right(4, -3, 4, "SDDDDDS", "SDDDrDS", "SDDDDDS", "SDDDDDS");
        b.air(-5, 1, -2, 3, 4, 2);
        // oben: der Schlafsaal kragt auf Konsolen ringsum vor
        b.fill(-7, 5, -4, 5, 5, 4, dark);
        f.front(-4, -7, 4, "v v v v v v v").back(4, -7, 4, "v v v v v v v").left(-7, -4, 4, " v v v v ").right(5, -4, 4, " v v v v ");
        f.front(-4, -7, 8, "ittttttttttti", "iXrXiXrXiXrXi", "iFFFiFFFiFFFi").back(4, -7, 8, "ittttttttttti", "iXrXiXrXiXrXi", "iFFFiFFFiFFFi");
        f.left(-7, -4, 8, "ittttttti", "iXrXiXrXi", "iFFFiFFFi").right(5, -4, 8, "ittttttti", "iXrXiXrXi", "iFFFiFFFi");
        b.air(-6, 6, -3, 4, 8, 3);
        b.roof(RoofShape.HALF_HIP_X, -7, -4, 5, 4, 9, roof, s(ModBlocks.DARK_TIMBER_FRAME.get()), trim);
        b.roofs();
        // der Wachturm: vier Geschosse, Zinnen, darüber ein Dach auf Pfosten
        for (int y = 1; y <= 12; y++) {
            for (int x = 2; x <= 6; x++) {
                for (int z = -6; z <= -2; z++) {
                    boolean ring = x == 2 || x == 6 || z == -6 || z == -2;
                    boolean corner = (x == 2 || x == 6) && (z == -6 || z == -2);
                    b.set(x, y, z, corner ? stone() : ring ? Ornaments.DARK.at(x, y, z) : s(Blocks.AIR));
                }
            }
        }
        b.fill(3, 0, -5, 5, 0, -3, s(Blocks.STONE_BRICKS));
        b.fill(3, 5, -5, 5, 5, -3, dark);
        b.fill(1, 13, -7, 7, 13, -1, stone());
        f.front(-7, 1, 12, "v v v v").back(-1, 1, 12, "v v v v").left(1, -7, 12, " v v v ").right(7, -7, 12, " v v v ");
        Ornaments.battlements(b, 1, -7, 7, -1, 14, battlement, s(ModBlocks.DARK_STONE_BRICKS.base().get()));
        for (int x : new int[] {2, 6}) {
            for (int z : new int[] {-6, -2}) {
                b.fill(x, 14, z, x, 16, z, logY(Blocks.DARK_OAK_LOG));
            }
        }
        b.air(3, 14, -5, 5, 16, -3);
        b.roof(RoofShape.HIP, 2, -6, 6, -2, 17, roof, null);
        int spire = b.roofs();
        b.set(4, spire + 1, -4, s(Blocks.DARK_OAK_FENCE));
        b.set(4, spire + 2, -4, Blocks.BANNER.red().defaultBlockState());
        // ein Balkenkranz auf den Pfosten: ohne ihn klaffte unter der Traufe ein Schlitz
        b.fill(2, 17, -6, 6, 17, -6, logX(Blocks.DARK_OAK_LOG));
        b.fill(2, 17, -2, 6, 17, -2, logX(Blocks.DARK_OAK_LOG));
        for (int x : new int[] {2, 6}) {
            b.fill(x, 17, -5, x, 17, -3, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS,
                    Direction.Axis.Z));
        }
        b.fill(3, 17, -4, 5, 17, -4, logX(Blocks.DARK_OAK_LOG));
        b.hangingLantern(4, 16, -4, steel);
        b.fill(5, 1, -5, 5, 13, -5, ladder(Direction.WEST));
        for (int[] slit : new int[][] {{4, 3, -6}, {6, 3, -4}, {4, 8, -6}, {6, 8, -4}, {4, 11, -6}, {6, 11, -4}, {2, 11, -4}}) {
            b.set(slit[0], slit[1], slit[2], s(Blocks.IRON_BARS));
            b.set(slit[0], slit[1] - 1, slit[2], s(Blocks.IRON_BARS));
        }
        b.door(3, 1, -2, Blocks.DARK_OAK_DOOR, Direction.NORTH);
        b.door(3, 6, -2, Blocks.DARK_OAK_DOOR, Direction.NORTH);
        b.hangingLantern(4, 4, -4, steel);
        b.hangingLantern(4, 12, -4, steel);
        b.set(3, 1, -5, barrel(Direction.UP));
        b.set(3, 6, -5, barrel(Direction.UP));
        // Tor, Banner, Laternen
        Blueprints.door(b, -2, 1, -3, ModBlocks.CASTLE_DOOR.get(), Direction.SOUTH, false);
        Blueprints.door(b, -1, 1, -3, ModBlocks.CASTLE_DOOR.get(), Direction.SOUTH, true);
        for (int x : new int[] {-2, -1}) {
            step(b, x, -4, Direction.SOUTH, ModBlocks.DARK_STONE_BRICKS.stairs().get());
        }
        bracketLantern(b, -3, 2, -3, Direction.NORTH, steel);
        bracketLantern(b, 0, 2, -3, Direction.NORTH, steel);
        b.set(-3, 8, -5, wallBanner(Blocks.WALL_BANNER.red(), Direction.NORTH));
        b.set(1, 8, -5, wallBanner(Blocks.WALL_BANNER.red(), Direction.NORTH));
        // Waffenkammer: Speere an der Rückwand, Werkbänke, Tisch mit Bänken
        for (int x = -5; x <= -3; x++) {
            Ornaments.spear(b, x, 1, 2);
        }
        b.set(-2, 1, 2, s(Blocks.SMITHING_TABLE));
        b.chestAt(-1, 1, 2, Direction.NORTH);
        b.fill(0, 1, 2, 0, 2, 2, barrel(Direction.NORTH));
        b.set(1, 1, 2, barrel(Direction.NORTH));
        b.set(3, 1, 2, s(Blocks.GRINDSTONE));
        Ornaments.tableX(b, -4, 1, 0, 2, ModBlocks.OAK_BENCH.get(), Ornaments.candles(2), null);
        b.hangingLantern(-3, 4, 0, steel);
        b.hangingLantern(1, 4, 0, steel);
        b.set(-5, 3, 0, wallBanner(Blocks.WALL_BANNER.black(), Direction.EAST));
        // Schlafsaal: sechs Pritschen, dazwischen Fässer mit Kerzen
        for (int x = -6; x <= 4; x += 2) {
            bunk(b, x, 6, 2, Blocks.BED.red(), Direction.SOUTH);
            if (x < 4) {
                b.set(x + 1, 6, 3, barrel(Direction.UP));
                if (x % 4 != 0) {
                    b.set(x + 1, 7, 3, Ornaments.candles(2));
                }
            }
        }
        b.set(-6, 6, -3, facing(Blocks.CHEST, Direction.EAST));
        Ornaments.spear(b, -4, 6, -3);
        Ornaments.spear(b, -3, 6, -3);
        b.set(-1, 6, -2, ModBlocks.OAK_TABLE.get());
        b.set(-2, 6, -2, seat(ModBlocks.OAK_CHAIR.get(), Direction.EAST));
        b.set(-1, 7, -2, Ornaments.candles(3));
        Ornaments.rug(b, -5, 6, 0, 1, 0, Blocks.CARPET.red());
        b.fill(-6, 9, 0, 4, 9, 0, logX(Blocks.DARK_OAK_LOG));
        b.hangingLantern(-4, 8, 0, steel);
        b.hangingLantern(1, 8, 0, steel);
        // der Übungsplatz
        b.yard(-7, -10, 7, -4);
        for (int x = -6; x <= 1; x++) {
            for (int z = -9; z <= -4; z++) {
                b.set(x, -1, z, s(Math.floorMod(x * 5 + z * 3, 4) == 0 ? Blocks.GRAVEL : Blocks.COARSE_DIRT));
            }
        }
        for (int x = -7; x <= 7; x++) {
            if (x != -2 && x != -1) {
                b.set(x, 0, -10, s(Blocks.DARK_OAK_FENCE));
            }
        }
        b.fill(-7, 0, -9, -7, 0, -5, s(Blocks.DARK_OAK_FENCE));
        b.fill(7, 0, -9, 7, 0, -8, s(Blocks.DARK_OAK_FENCE));
        for (int x : new int[] {-3, 0}) {
            b.fill(x, 0, -10, x, 2, -10, logY(Blocks.DARK_OAK_LOG));
            b.standingLantern(x, 3, -10, steel);
        }
        b.set(-2, -1, -10, s(Blocks.COARSE_DIRT));
        b.set(-1, -1, -10, s(Blocks.COARSE_DIRT));
        Ornaments.dummy(b, -5, 0, -8, Direction.SOUTH);
        Ornaments.target(b, 3, 0, -8);
        b.set(5, 0, -8, barrel(Direction.UP));
        b.set(6, 0, -8, s(Blocks.HAY_BLOCK));
        b.set(-6, 0, -5, s(Blocks.HAY_BLOCK));
        Ornaments.shrubs(b, Blocks.SPRUCE_LEAVES, 7, -5, 5, -9);
        b.workAt(-1, 1, -1);
        b.entranceAt(-1, 0, -6);
        b.anchor("camera", 2, 1, 0).anchor("look", -4, 1, 2);
        b.anchor("camera2", 1, 6, -1).anchor("look2", -5, 6, 3);
    }

    // =====================================================================================
    // Kartenhaus: Sternwarte
    // =====================================================================================

    /** Gehört die Stelle zu einem achteckigen Turm mit Halbmesser 3 (0 außen, 1 Mauer, 2 innen)? */
    private static int octagon(int dx, int dz) {
        int ax = Math.abs(dx);
        int az = Math.abs(dz);
        if (ax > 3 || az > 3 || ax + az > 4) {
            return 0;
        }
        return ax == 3 || az == 3 || ax + az == 4 ? 1 : 2;
    }

    /**
     * Sternwarte (Kartograf, 1 Bett): ein achteckiger Turm aus hellem Kalkstein mit kupferner Kuppel, daneben ein niedriges Haus mit der
     * Bücherei. Unten im Turm steht der Kartentisch, darüber die Studierstube, ganz oben unter der Kuppel das Fernrohr mit Blick nach allen
     * Seiten.
     */
    static void starTower(PlanBuilder b) {
        BuildingSet roof = ModBlocks.DARK_SLATE_SHINGLES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), roof.slab().get(), 1);
        BlockState dark = s(Blocks.DARK_OAK_PLANKS);
        Block shutter = ModBlocks.GREEN_SHUTTERS.get();
        Facade f = new Facade(b).shutters(shutter);
        // die Bücherei rechts
        b.footing(0, -3, 6, 3, fieldstone());
        plinth(b, 0, -3, 6, 3, Ornaments.FIELD);
        b.fill(1, 0, -2, 5, 0, 2, dark);
        f.front(-3, 0, 4, "SLLLLLS", "SLoLoLS", "SLoLoLS", "SLLLLLS").back(3, 0, 4, "SLLLLLS", "SLoLoLS", "SLoLoLS", "SLLLLLS");
        f.right(6, -3, 4, "SLLLLLS", "SLLLLLS", "SLLLLLS", "SLLLLLS").left(0, -3, 4, "SLLLLLS", "SLLLLLS", "SLLLLLS", "SLLLLLS");
        b.air(1, 1, -2, 5, 4, 2);
        b.roof(RoofShape.GABLE_X, 0, -3, 6, 3, 5, roof, frame(), trim);
        b.dormer(Direction.NORTH, 3, 1, -3, 3, 7, roof, frame(), pane(), Ornaments.small(trim));
        int low = b.roofs();
        // der Turm
        int cx = -3;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int kind = octagon(dx, dz);
                if (kind == 0) {
                    continue;
                }
                int x = cx + dx;
                b.foundation(x, dz, x, dz, fieldstone());
                b.set(x, 0, dz, kind == 1 ? Ornaments.FIELD.at(x, 0, dz) : dark);
                for (int y = 1; y <= 13; y++) {
                    boolean band = y == 5 || y == 10;
                    boolean rib = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                    b.set(x, y, dz, kind == 1 ? band || rib ? stone() : Ornaments.LIME.at(x, y, dz) : band ? dark : s(Blocks.AIR));
                }
            }
        }
        // Gesimse: kleine Konsolen unter den beiden Bändern
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int ox = cx + side.getStepX() * 4;
            int oz = side.getStepZ() * 4;
            Direction along = side.getClockWise();
            for (int i = -1; i <= 1; i++) {
                int x = ox + along.getStepX() * i;
                int z = oz + along.getStepZ() * i;
                if (x <= 0 || z != 0 && x > 0) {
                    b.set(x, 10, z, PlanBuilder.stairs(ModBlocks.MEDIEVAL_STONE.stairs().get(), side.getOpposite(), Half.TOP));
                }
            }
        }
        int top = Ornaments.dome(b, cx, 0, 14, 3, ModBlocks.COPPER_ROOF);
        b.set(cx, top + 1, 0, s(Blocks.LIGHTNING_ROD.waxed().unaffected()));
        // Fenster: unten schmal, in der Studierstube und der Sternkammer groß
        b.fill(cx, 2, 3, cx, 3, 3, pane());
        b.fill(cx - 3, 2, 0, cx - 3, 3, 0, pane());
        b.fill(cx - 3, 7, 0, cx - 3, 8, 0, pane());
        b.fill(cx, 7, -3, cx, 8, -3, pane());
        b.fill(cx - 1, 12, -3, cx + 1, 13, -3, pane());
        b.fill(cx - 1, 12, 3, cx + 1, 13, 3, pane());
        b.fill(cx - 3, 12, -1, cx - 3, 13, 1, pane());
        b.fill(cx + 3, 12, -1, cx + 3, 13, 1, pane());
        flowerBox(b, cx, 6, -3, 1, Direction.EAST, Direction.NORTH, ModBlocks.LAVENDER.get());
        // Turmtür, Durchgang zur Bücherei, Leiter an der Rückwand
        b.door(cx, 1, -3, Blocks.DARK_OAK_DOOR, Direction.SOUTH);
        b.set(cx, 3, -3, s(Blocks.CHISELED_STONE_BRICKS));
        bracketLantern(b, cx + 1, 2, -3, Direction.NORTH, Blocks.LANTERN);
        step(b, cx, -4, Direction.SOUTH, ModBlocks.LIMESTONE_BRICKS.stairs().get());
        b.air(0, 1, 0, 0, 2, 0);
        b.set(0, 0, 0, dark);
        b.set(cx, 2, 3, Ornaments.LIME.at(cx, 2, 3));
        b.set(cx, 3, 3, Ornaments.LIME.at(cx, 3, 3));
        b.fill(cx, 1, 2, cx, 10, 2, ladder(Direction.NORTH));
        // unten: Kartentisch, Lesepult, Regale
        b.set(cx - 1, 1, 1, s(Blocks.CARTOGRAPHY_TABLE));
        b.set(cx - 2, 1, -1, s(Blocks.CHISELED_BOOKSHELF));
        b.set(cx - 2, 1, 1, s(Blocks.BOOKSHELF));
        b.set(cx + 2, 1, 1, barrel(Direction.UP));
        b.set(cx + 2, 2, 1, s(Blocks.POTTED_FERN));
        b.hangingLantern(cx, 4, 0, Blocks.LANTERN);
        // die Studierstube
        b.fill(cx - 2, 6, 1, cx - 2, 7, 1, s(Blocks.BOOKSHELF));
        b.fill(cx - 2, 6, -1, cx - 2, 7, -1, s(Blocks.BOOKSHELF));
        b.set(cx - 1, 6, -2, facing(Blocks.LECTERN, Direction.SOUTH));
        b.set(cx + 1, 6, -2, ModBlocks.OAK_TABLE.get());
        b.set(cx + 1, 7, -2, Ornaments.candles(3));
        b.set(cx + 1, 6, -1, seat(ModBlocks.OAK_CHAIR.get(), Direction.NORTH));
        b.fill(cx + 2, 6, 1, cx + 2, 7, 1, s(Blocks.BOOKSHELF));
        Ornaments.rug(b, cx - 1, 6, 0, cx + 1, 0, Blocks.CARPET.cyan());
        b.hangingLantern(cx, 9, 0, Blocks.LANTERN);
        // die Sternkammer: das Fernrohr auf einem Bock, ein Tisch mit Kerzen
        b.set(cx, 11, -1, s(Blocks.DARK_OAK_FENCE));
        b.set(cx, 12, -1, Blocks.LIGHTNING_ROD.waxed().unaffected().defaultBlockState()
                .setValue(net.minecraft.world.level.block.LightningRodBlock.FACING, Direction.NORTH));
        b.set(cx, 12, -2, Blocks.LIGHTNING_ROD.waxed().unaffected().defaultBlockState()
                .setValue(net.minecraft.world.level.block.LightningRodBlock.FACING, Direction.NORTH));
        b.set(cx + 2, 11, 0, ModBlocks.OAK_TABLE.get());
        b.set(cx + 2, 12, 0, Ornaments.candles(3));
        b.set(cx - 2, 11, 0, seat(ModBlocks.OAK_BENCH.get(), Direction.EAST));
        b.set(cx - 1, 11, 2, s(Blocks.LECTERN));
        b.fill(cx - 2, 14, 0, cx + 2, 14, 0, logX(Blocks.STRIPPED_DARK_OAK_LOG));
        b.hangingLantern(cx + 1, 13, 0, Blocks.LANTERN);
        // die Bücherei: Regale, Schreibtisch, Bett, Kamin
        Ornaments.breast(b, Direction.EAST, 0, 6, 0, 3, low + 1, Ornaments.WEATHERED, ModBlocks.WEATHERED_STONE_BRICKS.stairs().get());
        Ornaments.hearth(b, 6, 1, 0, Direction.WEST, Ornaments.WEATHERED);
        b.fill(1, 1, 2, 1, 3, 2, s(Blocks.BOOKSHELF));
        b.fill(2, 1, 2, 2, 1, 2, s(Blocks.CHISELED_BOOKSHELF));
        b.fill(1, 1, -2, 1, 3, -2, s(Blocks.BOOKSHELF));
        b.bed(4, 1, 2, Blocks.BED.cyan(), Direction.EAST);
        b.set(3, 1, 2, barrel(Direction.UP));
        b.set(3, 2, 2, Ornaments.candles(2));
        b.set(3, 1, -2, ModBlocks.OAK_TABLE.get());
        b.set(2, 1, -2, ModBlocks.OAK_TABLE.get());
        b.set(3, 1, -1, seat(ModBlocks.OAK_CHAIR.get(), Direction.NORTH));
        b.set(2, 2, -2, s(Blocks.POTTED_BLUE_ORCHID));
        b.chestAt(5, 1, -2, Direction.WEST);
        Ornaments.rug(b, 2, 1, 0, 4, 0, Blocks.CARPET.cyan());
        b.fill(1, 5, 0, 5, 5, 0, beam(Direction.Axis.X));
        b.hangingLantern(3, 4, 0, Blocks.LANTERN);
        window(b, 2, 2, -3, 2, Direction.NORTH, Direction.EAST, shutter);
        window(b, 4, 2, -3, 2, Direction.NORTH, Direction.EAST, shutter);
        // Vorgarten mit Lavendel und einer Sonnenuhr
        b.yard(0, -6, 6, -4);
        Ornaments.bed(b, 1, -5, 5, -4, ModBlocks.LAVENDER.get(), ModBlocks.LAVENDER.get(), Blocks.ALLIUM);
        b.set(3, 0, -5, s(ModBlocks.LIMESTONE_BRICKS.wall().get()));
        b.set(3, 1, -5, s(Blocks.STONE_PRESSURE_PLATE));
        b.set(3, 0, -4, s(Blocks.AIR));
        Ornaments.shrubs(b, Blocks.OAK_LEAVES, 6, -4, 0, -5);
        b.workAt(cx - 1, 1, 0);
        b.entranceAt(cx, 0, -5);
        b.anchor("camera", 5, 1, -1).anchor("look", 1, 1, 2);
        b.anchor("camera2", cx + 1, 11, 1).anchor("look2", cx, 12, -2);
    }

    // =====================================================================================
    // Königshalle
    // =====================================================================================

    /**
     * Königshalle (Ort der Krönung): zwei schlanke Türme mit spitzen Helmen flankieren den Giebel mit der großen Fensterrose, davor ein Portal
     * auf Säulen. An den Seiten tragen abgestufte Strebepfeiler die Halle, dazwischen stehen hohe Buntglasfenster mit den Wappen des Reichs;
     * auf dem First sitzt ein Laternentürmchen. Innen führt der rote Teppich zwischen Säulen unter dem offenen Dachstuhl zum Thron, über dem
     * ein Baldachin hängt.
     */
    static void royalHall(PlanBuilder b) {
        BuildingSet roof = ModBlocks.DARK_SLATE_SHINGLES;
        BlockState lime = s(ModBlocks.LIMESTONE_BRICKS.base().get());
        Block limeStairs = ModBlocks.LIMESTONE_BRICKS.stairs().get();
        Block stoneStairs = ModBlocks.MEDIEVAL_STONE.stairs().get();
        Trim trim = new Trim(limeStairs, lime, roof.slab().get(), 1);
        BlockState pillar = s(ModBlocks.STONE_PILLAR.get());
        BlockState chiseled = s(Blocks.CHISELED_STONE_BRICKS);
        Facade f = new Facade(b).key('g', glassKey(WindowPattern.LOZENGE)).key('k', glassKey(WindowPattern.CROWN)).key('d', glassKey(WindowPattern.DRAGON))
                .key('z', glassKey(WindowPattern.SHIELD)).key('l', glassKey(WindowPattern.LILY)).key('R', glassKey(WindowPattern.ROSE));
        b.footing(-6, -10, 6, 10, fieldstone());
        plinth(b, -6, -10, 6, 10, Ornaments.WEATHERED);
        b.fill(-5, 0, -9, 5, 0, 9, s(Blocks.POLISHED_DIORITE));
        for (int z = -9; z <= 5; z++) {
            for (int x : new int[] {-4, 4}) {
                b.set(x, 0, z, s(Blocks.POLISHED_ANDESITE));
            }
        }
        // die Langseiten: hohe Fenster zwischen den Strebepfeilern
        String[] side = {"SLLLLLLLLLLLLLLLLLLLS", "SLLLRLLLRLLLRLLLRLLLS", "SLLgkgLgdgLgzgLglgLLS", "SLLgggLgggLgggLgggLLS", "SLLgggLgggLgggLgggLLS",
                "SLLgggLgggLgggLgggLLS", "SSSSSSSSSSSSSSSSSSSSS", "SLLLLLLLLLLLLLLLLLLLS", "SLLLLLLLLLLLLLLLLLLLS"};
        f.left(-6, -10, 9, side).right(6, -10, 9, side);
        f.front(-10, -6, 9, "SLLLLLLLLLLLS", "SLLLLLLLLLLLS", "SLLLLLLLLLLLS", "SLLLLLLLLLLLS", "SLLLLLLLLLLLS", "SLLLLSSSLLLLS", "SLLLSSSSSLLLS",
                "SLLLS___SLLLS", "SLLLS___SLLLS");
        f.back(10, -6, 9, "SLLLLLLLLLLLS", "SLRLLLLLLLRLS", "SLgLLLLLLLgLS", "SLgLLLLLLLgLS", "SLgLLLLLLLgLS", "SLLLLLLLLLLLS", "SSSSSSSSSSSSS",
                "SLLLLLLLLLLLS", "SLLLLLLLLLLLS");
        b.air(-5, 1, -9, 5, 9, 9);
        for (int z = -8; z <= 8; z += 4) {
            for (int sx = -1; sx <= 1; sx += 2) {
                Direction in = sx < 0 ? Direction.EAST : Direction.WEST;
                b.foundation(Math.min(7 * sx, 8 * sx), z, Math.max(7 * sx, 8 * sx), z, fieldstone());
                for (int y = 0; y <= 7; y++) {
                    b.set(7 * sx, y, z, Ornaments.WEATHERED.at(7 * sx, y, z));
                    if (y <= 3) {
                        b.set(8 * sx, y, z, Ornaments.WEATHERED.at(8 * sx, y, z));
                    }
                }
                b.set(8 * sx, 4, z, PlanBuilder.stairs(stoneStairs, in, Half.BOTTOM));
                b.set(7 * sx, 8, z, PlanBuilder.stairs(stoneStairs, in, Half.BOTTOM));
            }
        }
        b.roof(RoofShape.GABLE_Z, -6, -10, 6, 10, 10, roof, lime, trim);
        int ridge = b.roofs();
        // die Fensterrose im vorderen Giebel, ein kleines Fenster im hinteren
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                int d = dx * dx + dy * dy;
                if (d <= 5) {
                    b.set(dx, 9 + dy, -10, glass(d == 0 ? WindowPattern.SUN : d <= 2 ? WindowPattern.LOZENGE : WindowPattern.ROSE, Direction.Axis.X));
                } else if (d <= 10) {
                    b.set(dx, 9 + dy, -10, stone());
                }
            }
        }
        b.set(0, 14, -10, glass(WindowPattern.STAR, Direction.Axis.X));
        b.set(0, 12, 10, glass(WindowPattern.STAR, Direction.Axis.X));
        // die beiden Türme: massiv, mit Bändern und blinden Fenstern
        for (int sx = -1; sx <= 1; sx += 2) {
            int x0 = sx < 0 ? -8 : 6;
            b.foundation(x0, -12, x0 + 2, -10, fieldstone());
            for (int y = 0; y <= 15; y++) {
                for (int x = x0; x <= x0 + 2; x++) {
                    for (int z = -12; z <= -10; z++) {
                        boolean corner = x != x0 + 1 && z != -11;
                        boolean band = y == 0 || y == 5 || y == 10 || y == 15;
                        b.set(x, y, z, band ? Ornaments.WEATHERED.at(x, y, z) : corner ? stone() : Ornaments.LIME.at(x, y, z));
                    }
                }
            }
            for (int y : new int[] {2, 7, 12}) {
                b.set(x0 + 1, y, -12, glass(WindowPattern.LOZENGE, Direction.Axis.X));
                b.set(x0 + 1, y + 1, -12, glass(WindowPattern.FRAME, Direction.Axis.X));
            }
            b.roof(RoofShape.HIP, x0, -12, x0 + 2, -10, 16, 2, 2, roof, stone());
            int spire = b.roofs();
            b.fill(x0 + 1, 16, -11, x0 + 1, spire - 1, -11, stone()); // kein dunkler Hohlraum im Helm
            b.set(x0 + 1, spire + 1, -11, s(Blocks.LIGHTNING_ROD.waxed().unaffected()));
        }
        // das Portal: Vordach auf vier Säulen, drei Türflügel
        b.foundation(-3, -13, 3, -11, fieldstone());
        plinth(b, -3, -12, 3, -11, Ornaments.WEATHERED);
        for (int x : new int[] {-3, 3}) {
            for (int z : new int[] {-12, -11}) {
                b.fill(x, 1, z, x, 3, z, pillar);
            }
        }
        b.fill(-3, 4, -12, 3, 4, -12, stone());
        b.fill(-3, 4, -11, -3, 4, -11, stone());
        b.fill(3, 4, -11, 3, 4, -11, stone());
        b.set(-2, 4, -12, PlanBuilder.stairs(stoneStairs, Direction.WEST, Half.TOP));
        b.set(2, 4, -12, PlanBuilder.stairs(stoneStairs, Direction.EAST, Half.TOP));
        b.roof(RoofShape.GABLE_Z, -3, -12, 3, -12, 5, roof, lime, new Trim(limeStairs, lime, null, 1));
        b.roofs();
        b.set(0, 6, -12, glass(WindowPattern.CROWN, Direction.Axis.X));
        for (int x = -1; x <= 1; x++) {
            b.door(x, 1, -10, ModBlocks.CASTLE_DOOR.get(), Direction.SOUTH);
        }
        for (int x = -3; x <= 3; x++) {
            b.set(x, 0, -13, PlanBuilder.stairs(limeStairs, Direction.SOUTH, Half.BOTTOM));
        }
        for (int x : new int[] {-2, 2}) {
            b.set(x, 3, -11, wallBanner(Blocks.WALL_BANNER.red(), Direction.NORTH));
        }
        b.set(0, 4, -11, stone());
        b.hangingLantern(0, 3, -11, ModBlocks.STEEL_LANTERN.get());
        // Laternentürmchen auf dem First
        for (int x : new int[] {-1, 1}) {
            for (int z : new int[] {-1, 1}) {
                b.fill(x, b.roofTop(x, z) + 1, z, x, ridge + 2, z, logY(Blocks.STRIPPED_DARK_OAK_LOG));
            }
        }
        b.fill(-1, ridge + 3, -1, 1, ridge + 3, 1, s(Blocks.DARK_OAK_PLANKS));
        b.hangingLantern(0, ridge + 2, 0, ModBlocks.STEEL_LANTERN.get());
        b.roof(RoofShape.HIP, -1, -1, 1, 1, ridge + 3, 2, 2, roof, s(Blocks.DARK_OAK_PLANKS));
        int bell = b.roofs();
        b.fill(0, ridge + 4, 0, 0, bell - 1, 0, s(Blocks.DARK_OAK_PLANKS));
        b.set(0, bell + 1, 0, s(Blocks.LIGHTNING_ROD.waxed().unaffected()));
        // Säulen, Bögen zu den Wänden und der Dachstuhl: Zugbalken mit Kopfbändern
        for (int z = -8; z <= 8; z += 4) {
            for (int sx = -1; sx <= 1; sx += 2) {
                Direction in = sx < 0 ? Direction.EAST : Direction.WEST;
                b.fill(5 * sx, 1, z, 5 * sx, 7, z, pillar);
                b.set(5 * sx, 8, z, chiseled);
                b.set(5 * sx, 9, z, logY(Blocks.DARK_OAK_LOG));
                b.set(4 * sx, 9, z, PlanBuilder.stairs(Blocks.DARK_OAK_STAIRS, in.getOpposite(), Half.TOP));
            }
            b.fill(-5, 10, z, 5, 10, z, logX(Blocks.DARK_OAK_LOG));
            for (int sx = -1; sx <= 1; sx += 2) {
                b.set(2 * sx, 11, z, logY(Blocks.DARK_OAK_LOG));
                b.fill(2 * sx, 12, z, 2 * sx, Math.max(12, b.roofTop(2 * sx, z) - 1), z, logY(Blocks.DARK_OAK_LOG));
            }
        }
        for (int z = -4; z <= 4; z += 4) {
            b.set(0, 9, z, s(ModBlocks.CHANDELIER.get()));
        }
        b.set(0, 9, -8, s(ModBlocks.CHANDELIER.get()));
        for (int z = -6; z <= 6; z += 4) {
            for (int sx = -1; sx <= 1; sx += 2) {
                b.set(5 * sx, 1, z, seat(ModBlocks.OAK_BENCH.get(), sx < 0 ? Direction.EAST : Direction.WEST));
            }
        }
        for (int z = -8; z <= 4; z += 4) {
            b.set(-4, 6, z, wallBanner(Blocks.WALL_BANNER.blue(), Direction.EAST));
            b.set(4, 6, z, wallBanner(Blocks.WALL_BANNER.blue(), Direction.WEST));
        }
        // roter Teppich, Podest und Thron
        for (int z = -9; z <= 5; z++) {
            for (int x = -1; x <= 1; x++) {
                b.set(x, 1, z, Blocks.CARPET.red());
            }
        }
        for (int x = -4; x <= 4; x++) {
            b.set(x, 1, 6, PlanBuilder.stairs(Blocks.POLISHED_DIORITE_STAIRS, Direction.SOUTH, Half.BOTTOM));
            b.fill(x, 1, 7, x, 1, 9, s(Blocks.POLISHED_DIORITE));
        }
        for (int x = -3; x <= 3; x++) {
            b.set(x, 2, 7, PlanBuilder.stairs(Blocks.POLISHED_DIORITE_STAIRS, Direction.SOUTH, Half.BOTTOM));
            b.fill(x, 2, 8, x, 2, 9, s(Blocks.POLISHED_DIORITE));
        }
        b.fill(-1, 3, 8, 1, 3, 9, s(ModBlocks.GOLD_LEAF_BLOCK.get())); // nur Blattgold: sechs Goldblöcke wären ein Geschenk
        b.set(0, 4, 8, seat(ModBlocks.THRONE.get(), Direction.NORTH));
        for (int x = -1; x <= 1; x++) {
            b.set(x, 3, 7, Blocks.CARPET.red());
        }
        for (int x : new int[] {-3, 3}) {
            b.set(x, 3, 8, s(ModBlocks.LIMESTONE_BRICKS.wall().get()));
            b.standingLantern(x, 4, 8, ModBlocks.STEEL_LANTERN.get());
        }
        // der Baldachin: ein Himmel aus roter Wolle, der an der Wand hängt
        for (int x = -2; x <= 2; x++) {
            b.set(x, 8, 9, s(Blocks.WOOL.red()));
            b.set(x, 8, 8, PlanBuilder.stairs(Math.floorMod(x, 2) == 0 ? Blocks.WOOL_STAIRS.red() : Blocks.WOOL_STAIRS.yellow(), Direction.SOUTH, Half.TOP));
        }
        for (int x : new int[] {-2, 2}) {
            b.set(x, 7, 9, wallBanner(Blocks.WALL_BANNER.red(), Direction.NORTH));
        }
        b.set(0, 7, 9, wallBanner(Blocks.WALL_BANNER.yellow(), Direction.NORTH));
        for (int x : new int[] {-4, 4}) {
            b.set(x, 2, 9, Ornaments.candles(4));
        }
        b.workAt(0, 4, 7);
        b.mark(0, 4, 8);
        b.entranceAt(0, 0, -14);
        b.anchor("camera", 0, 1, -8).anchor("look", 0, 5, 8);
        b.anchor("camera2", -3, 1, 5).anchor("look2", 2, 7, -9);
    }

    // =====================================================================================
    // Kerkerhof
    // =====================================================================================

    /**
     * Kerkerhof: hinter einer Mauer mit Zinnen ein gepflasterter Hof mit Pranger und Käfigwagen; links die Wachstube mit dem Pult des
     * Kerkermeisters, an der Rückwand unter einem Schleppdach drei Zellen hinter Gittern.
     */
    static void jailYard(PlanBuilder b) {
        BuildingSet roof = ModBlocks.DARK_SLATE_SHINGLES;
        Trim trim = new Trim(Blocks.DARK_OAK_STAIRS, s(Blocks.DARK_OAK_PLANKS), roof.slab().get(), 1);
        BlockState bars = s(Blocks.IRON_BARS);
        BlockState wall = s(ModBlocks.DARK_STONE_BRICKS.base().get());
        Block steel = ModBlocks.STEEL_LANTERN.get();
        Block battlement = ModBlocks.DARK_STONE_BRICK_BATTLEMENT.get();
        Facade f = new Facade(b).key('r', bars);
        b.footing(-6, -5, 6, 5, fieldstone());
        plinth(b, -6, -5, 6, 5, Ornaments.PAVING);
        for (int x = -6; x <= 6; x++) {
            for (int z = -5; z <= 5; z++) {
                if (Math.abs(x) == 6 || Math.abs(z) == 5) {
                    b.set(x, 0, z, stone());
                }
            }
        }
        // die Hofmauer mit dem Tor
        f.front(-5, -6, 4, "SDDDDSSSSSDDS", "SDrDDS___SDDS", "SDrDDS___SDDS", "SDDDDS___SDDS");
        f.back(5, -6, 4, "SDDDDDDDDDDDS", "SDrDDDrDDDrDS", "SDDDDDDDDDDDS", "SDDDDDDDDDDDS");
        f.left(-6, -5, 4, "SDDDDDDDDDS", "SDDrDDDDDDS", "SDDrDDDDDDS", "SDDDDDDDDDS").right(6, -5, 4, "SDDDDDDDDDS", "SDDDDDDDDDS", "SDDDDDDDDDS", "SDDDDDDDDDS");
        b.air(-5, 1, -4, 5, 4, 4);
        for (int x = 1; x <= 5; x++) {
            b.set(x, 5, -5, facing(battlement, Direction.NORTH));
        }
        for (int z = -4; z <= 1; z++) {
            b.set(6, 5, z, facing(battlement, Direction.EAST));
        }
        b.set(6, 5, -5, wall);
        b.set(6, 6, -5, s(Blocks.LANTERN));
        for (int[] gate : new int[][] {{0, -1}, {2, 1}}) {
            b.set(gate[0], 3, -5, PlanBuilder.stairs(ModBlocks.DARK_STONE_BRICKS.stairs().get(), gate[1] < 0 ? Direction.WEST : Direction.EAST, Half.TOP));
        }
        b.set(1, 3, -5, s(Blocks.AIR));
        // Fallgitter: oben hängen die Spitzen heraus, die Flügel stehen offen
        b.set(1, 4, -5, s(Blocks.CHISELED_STONE_BRICKS));
        b.set(1, 6, -5, s(Blocks.DARK_OAK_FENCE));
        b.set(1, 7, -5, Blocks.BANNER.black().defaultBlockState());
        // die Wachstube links
        f.right(-2, -4, 4, "=====", "|XfX|", "|f_f|", "|D_D|");
        f.back(1, -5, 4, "====", "fXf|", "fff|", "DDD|");
        b.fill(-5, 0, -4, -3, 0, 0, planks());
        b.air(-5, 1, -4, -3, 4, 0);
        b.set(-2, 1, -2, s(Blocks.AIR));
        b.roof(RoofShape.GABLE_Z, -6, -5, -2, 1, 5, roof, s(ModBlocks.DARK_TIMBER_FRAME.get()), trim);
        b.roofs();
        b.set(-4, 6, -5, pane());
        b.door(-2, 1, -2, Blocks.DARK_OAK_DOOR, Direction.WEST);
        b.set(-4, 1, -1, facing(Jails.JAIL_LEDGER.get(), Direction.NORTH));
        b.set(-4, 1, 0, seat(ModBlocks.OAK_CHAIR.get(), Direction.NORTH));
        b.set(-5, 1, 0, barrel(Direction.UP));
        b.set(-5, 2, 0, Ornaments.candles(2));
        b.set(-5, 1, -4, barrel(Direction.UP));
        b.set(-4, 1, -4, barrel(Direction.UP));
        b.set(-5, 2, -4, s(Blocks.LIGHTNING_ROD.weathering().unaffected()));
        b.set(-5, 1, -1, s(Blocks.BOOKSHELF));
        b.fill(-5, 5, -2, -3, 5, -2, logX(Blocks.DARK_OAK_LOG));
        b.hangingLantern(-4, 4, -2, steel);
        // die drei Zellen unter dem Schleppdach
        b.fill(-5, 1, 2, 5, 4, 2, s(Blocks.AIR));
        for (int x : new int[] {-2, 2}) {
            b.fill(x, 1, 2, x, 4, 4, wall);
        }
        for (int x = -5; x <= 5; x++) {
            if (x != -2 && x != 2) {
                b.fill(x, 1, 2, x, 3, 2, bars);
                b.set(x, 4, 2, stone());
            }
            b.fill(x, 5, 3, x, 5, 4, s(Blocks.DARK_OAK_PLANKS));
        }
        for (int cx : new int[] {-4, 0, 4}) {
            // die linke Zelle liegt hinter der Wachstube: ihre Tür geht dorthin auf
            b.door(cx < 0 ? -3 : cx, 1, 2, Blocks.IRON_DOOR, Direction.SOUTH);
            b.set(cx - 1, 1, 4, seat(Jails.PRISON_BUNK.get(), Direction.NORTH));
            b.set(cx + 1, 1, 4, s(Blocks.CAULDRON));
            b.fill(cx + 1, 3, 3, cx + 1, 4, 3, Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
        }
        for (int x = -7; x <= 7; x++) {
            Block st = roof.stairs().get();
            boolean edge = Math.abs(x) == 7;
            b.set(x, 4, 1, PlanBuilder.slab(edge ? Blocks.DARK_OAK_SLAB : roof.slab().get(), SlabType.TOP));
            b.set(x, 5, 2, PlanBuilder.stairs(edge ? Blocks.DARK_OAK_STAIRS : st, Direction.SOUTH, Half.BOTTOM));
            b.set(x, 6, 3, PlanBuilder.stairs(edge ? Blocks.DARK_OAK_STAIRS : st, Direction.SOUTH, Half.BOTTOM));
            b.set(x, 7, 4, PlanBuilder.stairs(edge ? Blocks.DARK_OAK_STAIRS : st, Direction.SOUTH, Half.BOTTOM));
            b.set(x, 7, 5, s(edge ? Blocks.DARK_OAK_PLANKS : roof.base().get()));
            b.set(x, 6, 6, PlanBuilder.stairs(edge ? Blocks.DARK_OAK_STAIRS : st, Direction.NORTH, Half.BOTTOM));
            if (!edge) {
                b.set(x, 5, 5, wall);
                b.set(x, 6, 5, wall);
            }
        }
        for (int x : new int[] {-6, 6}) {
            b.fill(x, 5, 3, x, 5, 4, wall);
            b.set(x, 6, 4, wall);
        }
        // in die linke Zelle fällt kein Licht aus dem Hof (die Wachstube steht davor): eine eigene Laterne
        b.hangingLantern(-4, 4, 3, steel);
        // die Mauer hinter der Wachstube reicht bis unter das Schleppdach
        b.fill(-6, 4, 1, -2, 4, 1, beam(Direction.Axis.X));
        b.air(-3, 1, 1, -3, 2, 1);
        b.set(-3, 3, 1, beam(Direction.Axis.X));
        b.hangingLantern(-1, 3, 1, steel);
        b.hangingLantern(3, 3, 1, steel);
        b.set(-1, 4, 1, logX(Blocks.DARK_OAK_LOG));
        b.set(3, 4, 1, logX(Blocks.DARK_OAK_LOG));
        // im Hof: Pranger auf einem Podest, der Käfigwagen, ein Brunnentrog
        b.fill(0, 1, -1, 0, 1, -1, PlanBuilder.slab(ModBlocks.MEDIEVAL_STONE.slab().get(), SlabType.BOTTOM));
        b.set(1, 1, -1, PlanBuilder.slab(ModBlocks.MEDIEVAL_STONE.slab().get(), SlabType.BOTTOM));
        b.set(2, 1, -1, PlanBuilder.slab(ModBlocks.MEDIEVAL_STONE.slab().get(), SlabType.BOTTOM));
        b.fill(1, 1, 0, 1, 2, 0, logY(Blocks.DARK_OAK_LOG));
        b.set(0, 2, 0, s(Blocks.DARK_OAK_FENCE));
        b.set(2, 2, 0, s(Blocks.DARK_OAK_FENCE));
        b.set(1, 3, 0, PlanBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
        for (int z = -4; z <= -2; z++) {
            b.set(4, 1, z, PlanBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
            b.set(5, 1, z, PlanBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
            b.set(4, 2, z, bars);
            b.set(5, 2, z, bars);
            b.set(4, 3, z, PlanBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
            b.set(5, 3, z, PlanBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
        }
        b.set(5, 1, 0, waterCauldron());
        b.set(5, 1, 1, s(Blocks.HAY_BLOCK));
        bracketLantern(b, -1, 3, -5, Direction.NORTH, steel);
        bracketLantern(b, 3, 3, -5, Direction.NORTH, steel);
        for (int x = 0; x <= 2; x++) {
            step(b, x, -6, Direction.SOUTH, ModBlocks.DARK_STONE_BRICKS.stairs().get());
        }
        b.entranceAt(1, 0, -7);
        b.anchor("camera", 0, 1, -3).anchor("look", 0, 1, 4);
        b.anchor("camera2", -3, 1, -4).anchor("look2", -4, 1, 0);
    }

    // =====================================================================================
    // Herberge mit Laubengang
    // =====================================================================================

    /**
     * Herberge mit Laubengang: ein langes Haus an einem Hof. Unten Schankstube und Stall, oben öffnen sich vier Gästezimmer auf einen
     * hölzernen Gang, der auf Pfosten vor der ganzen Front läuft und unter dem weit herabgezogenen Dach trocken bleibt; eine Außentreppe führt
     * hinauf. Im Hof Tränke, Karren und Laternen.
     */
    static void galleryInn(PlanBuilder b) {
        BuildingSet roof = ModBlocks.BROWN_ROOF_TILES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), roof.slab().get(), 1);
        Block shutter = ModBlocks.GREEN_SHUTTERS.get();
        BlockState post = logY(Blocks.STRIPPED_SPRUCE_LOG);
        Facade f = new Facade(b).shutters(shutter);
        b.footing(-8, -2, 8, 6, fieldstone());
        plinth(b, -8, -2, 8, 6, Ornaments.FIELD);
        b.fill(-7, 0, 1, 2, 0, 5, planks());
        for (int x = -8; x <= 8; x++) {
            b.set(x, 0, -2, Ornaments.PAVING.at(x, 0, -2));
            b.set(x, 0, -1, Ornaments.PAVING.at(x, 0, -1));
        }
        b.fill(4, 0, 0, 7, 0, 5, s(Blocks.COARSE_DIRT));
        // Erdgeschoss: links Mauerwerk mit Fenstern, rechts der offene Stall
        f.front(0, -8, 3, "SWWWWWWWWWWS===|S", "SWoWoWoWSWoS    S", "SWWWWWWWS_WS    S");
        f.front(0, -8, 2, "SWoWoWoWS_oS    S");
        f.back(6, -8, 3, "SWWWWWWWWWWSWWWWS", "SWoWWoWWoWWSWWoWS", "SWWWWWWWWWWSWWWWS");
        f.left(-8, 0, 3, "SWWWWWS", "SWWWWWS", "SWWWWWS").right(8, 0, 3, "SWWWWWS", "SWWoWWS", "SWWWWWS");
        f.right(3, 0, 3, "SWWWWWS", "SWWWWWS", "SWWWWWS");
        b.air(-7, 1, 1, 2, 3, 5);
        b.air(4, 1, 0, 7, 3, 5);
        b.fill(4, 3, 0, 7, 3, 0, beam(Direction.Axis.X));
        // Obergeschoss und Gang: Fachwerk, das Dach reicht bis über den Gang
        b.fill(-8, 4, -2, 8, 4, 6, planks());
        b.fill(-8, 4, -2, 8, 4, -2, logX(Blocks.STRIPPED_SPRUCE_LOG));
        f.front(0, -8, 7, "|===|===|===|===|", "|o_f|o_f|o_f|o_f|", "|f_x|f_x|f_x|f_x|");
        f.back(6, -8, 7, "|===|===|===|===|", "|/o/|/o/|/o/|/o/|", "|fof|fof|fof|fof|");
        f.left(-8, 0, 7, "|=====|", "|/ofo/|", "|fofof|").right(8, 0, 7, "|=====|", "|/ofo/|", "|fofof|");
        b.air(-7, 5, 1, 7, 7, 5);
        for (int x : new int[] {-4, 0, 4}) {
            b.fill(x, 5, 1, x, 7, 5, frame());
            b.fill(x, 7, 1, x, 7, 5, beam(Direction.Axis.Z));
        }
        b.roof(RoofShape.GABLE_X, -8, -2, 8, 6, 8, roof, frame(), trim);
        b.dormer(Direction.NORTH, -4, 1, -2, 4, 10, roof, frame(), pane(), Ornaments.small(trim));
        b.dormer(Direction.NORTH, 4, 1, -2, 4, 10, roof, frame(), pane(), Ornaments.small(trim));
        int top = b.roofs();
        b.fill(-8, 8, -2, 8, 8, -2, beam(Direction.Axis.X));
        b.upToRoof(-7, 0, 7, 0, 8, frame());
        for (int x = -8; x <= 8; x += 4) {
            b.fill(x, 1, -2, x, 3, -2, post);
            b.fill(x, 5, -2, x, 7, -2, post);
            if (x > -8) {
                b.set(x - 1, 3, -2, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.EAST, Half.TOP));
            }
            if (x < 8) {
                b.set(x + 1, 3, -2, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.WEST, Half.TOP));
            }
        }
        for (int x = -8; x <= 8; x++) {
            if (Math.floorMod(x, 4) != 0 && x != -7) {
                b.set(x, 5, -2, s(Blocks.SPRUCE_FENCE));
            }
        }
        b.set(-8, 5, -1, s(Blocks.SPRUCE_FENCE));
        b.set(8, 5, -1, s(Blocks.SPRUCE_FENCE));
        for (int x : new int[] {-6, -2, 2, 6}) {
            b.door(x, 5, 0, Blocks.SPRUCE_DOOR, Direction.SOUTH);
            b.set(x, 7, 0, beam(Direction.Axis.X));
        }
        for (int x : new int[] {-4, 0, 4}) {
            b.hangingLantern(x, 7, -1, Blocks.LANTERN);
            b.set(x, 8, -1, beam(Direction.Axis.Z));
        }
        // Blumenkästen am Gang – nicht über der Außentreppe (dort stieße man sich den Kopf)
        for (int x : new int[] {1, 5}) {
            flowerBox(b, x, 4, -2, 1, Direction.EAST, Direction.NORTH, x < 4 ? ModBlocks.GARDEN_ROSE.get() : Blocks.POPPY);
        }
        // die Außentreppe: vom Hof an der Front entlang nach links hinauf auf den Gang
        b.flight(-2, 0, -3, Direction.WEST, 5, Blocks.SPRUCE_STAIRS);
        b.fill(-8, 4, -3, -7, 4, -3, planks());
        b.set(-8, 5, -3, s(Blocks.SPRUCE_FENCE));
        b.set(-7, 5, -4, s(Blocks.AIR));
        b.fill(-8, 0, -3, -8, 3, -3, post);
        b.fill(-6, 0, -3, -6, 3, -3, planks());
        b.fill(-5, 0, -3, -5, 2, -3, planks());
        b.fill(-4, 0, -3, -4, 1, -3, planks());
        b.set(-3, 0, -3, planks());
        b.set(-7, 0, -3, s(Blocks.HAY_BLOCK));
        b.set(-7, 5, -2, s(Blocks.AIR));
        // die Schankstube: Kamin links, zwei Tafeln, Theke hinten, das Gästebuch neben der Tür
        b.door(1, 1, 0, ModBlocks.CASTLE_DOOR.get(), Direction.SOUTH);
        Ornaments.breast(b, Direction.WEST, 3, -8, 0, 3, top + 1, Ornaments.WEATHERED, ModBlocks.WEATHERED_STONE_BRICKS.stairs().get());
        Ornaments.hearth(b, -8, 1, 3, Direction.EAST, Ornaments.WEATHERED);
        Ornaments.tableX(b, -5, 1, 2, 2, ModBlocks.OAK_BENCH.get(), Ornaments.candles(3), ModBlocks.FEAST.get().defaultBlockState());
        b.fill(-3, 1, 5, 0, 1, 5, barrel(Direction.NORTH));
        b.set(-2, 2, 5, barrel(Direction.NORTH));
        b.set(-1, 2, 5, barrel(Direction.NORTH));
        b.set(-4, 1, 5, facing(Blocks.SMOKER, Direction.NORTH));
        b.set(-2, 1, 3, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
        b.set(-1, 1, 3, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
        b.set(-2, 2, 3, Ornaments.candles(1));
        b.set(-1, 2, 3, s(Blocks.POTTED_RED_TULIP));
        b.set(2, 1, 3, facing(Inns.INN_REGISTER.get(), Direction.WEST));
        b.set(2, 1, 5, barrel(Direction.UP));
        b.set(2, 2, 5, Ornaments.candles(3));
        b.set(2, 1, 4, seat(ModBlocks.OAK_CHAIR.get(), Direction.NORTH));
        b.hangingLantern(-4, 3, 3, Blocks.LANTERN);
        b.hangingLantern(0, 3, 2, Blocks.LANTERN);
        // die vier Gästezimmer: Bett an der Rückwand, Truhe, Fass mit Kerzen, Teppich
        Block[] beds = {Blocks.BED.green(), Blocks.BED.red(), Blocks.BED.blue(), Blocks.BED.yellow()};
        Block[] rugs = {Blocks.CARPET.green(), Blocks.CARPET.red(), Blocks.CARPET.blue(), Blocks.CARPET.yellow()};
        for (int i = 0; i < 4; i++) {
            int x = -7 + i * 4;
            b.bed(x, 5, 4, beds[i], Direction.SOUTH);
            b.set(x + 1, 5, 5, barrel(Direction.UP));
            b.set(x + 1, 6, 5, Ornaments.candles(3));
            b.set(x + 2, 5, 5, facing(Blocks.CHEST, Direction.NORTH));
            Ornaments.rug(b, x, 5, 2, x + 1, 3, rugs[i]);
            b.set(x + 2, 5, 2, ModBlocks.OAK_TABLE.get());
            b.set(x + 2, 6, 2, s(i % 2 == 0 ? Blocks.POTTED_FERN : Blocks.POTTED_DANDELION));
        }
        // der Stall: Boxen, Heu, Tränke
        b.fill(4, 1, 5, 5, 1, 5, s(Blocks.HAY_BLOCK));
        b.set(4, 2, 5, s(Blocks.HAY_BLOCK));
        b.set(7, 1, 5, waterCauldron());
        b.fill(6, 1, 3, 6, 1, 5, s(Blocks.SPRUCE_FENCE));
        b.hangingLantern(5, 3, 2, Blocks.LANTERN);
        // der Hof
        b.yard(-8, -8, 8, -3);
        for (int x = -7; x <= 7; x++) {
            for (int z = -8; z <= -3; z++) {
                if (Math.abs(x) + Math.abs(z + 3) < 11) {
                    b.set(x, -1, z, Ornaments.PAVING.at(x, -1, z));
                }
            }
        }
        for (int x : new int[] {1, 2}) {
            step(b, x, -3, Direction.SOUTH, ModBlocks.MEDIEVAL_STONE.stairs().get());
        }
        for (int x = 5; x <= 7; x++) {
            step(b, x, -3, Direction.SOUTH, Blocks.COBBLESTONE_STAIRS);
        }
        CraftHouses.cart(b, 5, 0, -7);
        b.set(-4, 0, -7, waterCauldron());
        b.set(-5, 0, -7, waterCauldron());
        lanternPost(b, -7, 0, -7, 2, Blocks.LANTERN);
        lanternPost(b, 3, 0, -8, 2, Blocks.LANTERN);
        b.set(3, 1, -8, s(Blocks.SPRUCE_FENCE));
        Ornaments.shrubs(b, Blocks.OAK_LEAVES, 8, -4, -8, -5, 8, -8);
        b.workAt(0, 1, 4);
        b.entranceAt(1, 0, -9);
        b.anchor("camera", 1, 1, 1).anchor("look", -6, 1, 4);
        b.anchor("camera2", -5, 5, 1).anchor("look2", -7, 5, 5);
    }

    // =====================================================================================
    // Glashütte mit Kegelofen
    // =====================================================================================

    /**
     * Glashütte mit Kegelofen (Glasbläser, 1 Bett): ein hoher Kegel aus Ziegeln, der oben in einen rauchenden Schlot ausläuft, daneben die
     * Werkstatt mit großen Buntglasfenstern zur Straße. Das Ofenloch öffnet sich in die Werkstatt; davor steht der Tisch des Glasbläsers.
     */
    static void kilnHouse(PlanBuilder b) {
        BuildingSet roof = ModBlocks.RED_ROOF_TILES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), roof.slab().get(), 1);
        Facade f = new Facade(b).key('g', glassKey(WindowPattern.LOZENGE)).key('R', glassKey(WindowPattern.ROSE)).key('u', glassKey(WindowPattern.SUN))
                .key('l', glassKey(WindowPattern.LILY)).key('m', glassKey(WindowPattern.MOON)).key('e', glassKey(WindowPattern.STAR))
                .key('d', glassKey(WindowPattern.DRAGON)).key('z', glassKey(WindowPattern.SHIELD));
        b.footing(0, -3, 7, 3, fieldstone());
        plinth(b, 0, -3, 7, 3, Ornaments.FIELD);
        b.fill(1, 0, -2, 6, 0, 2, s(Blocks.STONE_BRICKS));
        // die Werkstatt: Ziegel zwischen Balken, vorn zwei breite Fenster
        f.front(-3, 0, 4, "S======|", "BReB|Rl|", "BggB_gg|", "SBBB_BB|");
        f.back(3, 0, 4, "S======|", "BBuBBmB|", "BBgBBgB|", "SBBBBBB|");
        f.right(7, -3, 4, "|=====|", "|BdBzB|", "|BgBgB|", "|BBBBB|").left(0, -3, 4, "S=====S", "BBBBBBB", "BBBBBBB", "SBBBBBS");
        b.air(1, 1, -2, 6, 4, 2);
        b.roof(RoofShape.GABLE_X, 0, -3, 7, 3, 5, roof, frame(), trim);
        b.dormer(Direction.NORTH, 5, 1, -3, 3, 7, roof, frame(), glass(WindowPattern.SUN, Direction.Axis.X), Ornaments.small(trim));
        b.roofs();
        b.set(7, 6, 0, glass(WindowPattern.CROWN, Direction.Axis.Z));
        // der Kegel: unten fünf, oben einen Block breit
        int cx = -3;
        double[] radius = {12.3, 12.3, 10.2, 10.2, 8.2, 8.2, 5.2, 5.2, 4.2, 4.2, 2.2, 2.2, 1.2, 1.2, 1.2};
        for (int y = 0; y < radius.length; y++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    int d = dx * dx + dz * dz;
                    if (d > radius[y]) {
                        continue;
                    }
                    if (y == 0) {
                        b.foundation(cx + dx, dz, cx + dx, dz, fieldstone());
                    }
                    boolean top = y + 1 < radius.length && d > radius[y + 1];
                    boolean stair = top && d > 0 && y > 0;
                    Direction up = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? Direction.WEST : Direction.EAST : dz > 0 ? Direction.NORTH : Direction.SOUTH;
                    b.set(cx + dx, y, dz, stair ? PlanBuilder.stairs(Blocks.BRICK_STAIRS, up, Half.BOTTOM)
                            : y == 0 ? Ornaments.FIELD.at(cx + dx, y, dz) : Ornaments.BRICK.at(cx + dx, y, dz));
                }
            }
        }
        Ornaments.smoke(b, cx, radius.length, 0);
        // das Ofenloch: innen Glut und Feuer, davor die Werkstatt
        b.air(-1, 1, 0, 0, 2, 0);
        b.set(-1, 0, 0, s(Blocks.STONE_BRICKS));
        b.set(0, 0, 0, s(Blocks.STONE_BRICKS));
        b.set(-2, 1, 0, litCampfire());
        b.set(-2, 2, 0, s(Blocks.AIR));
        b.set(-3, 1, 0, s(Blocks.MAGMA_BLOCK));
        b.set(0, 3, 0, s(Blocks.CHISELED_STONE_BRICKS));
        // ein kleines Schürloch vorn im Kegel
        b.set(cx, 1, -3, facing(Blocks.BLAST_FURNACE, Direction.NORTH));
        b.set(cx, 2, -3, PlanBuilder.stairs(Blocks.BRICK_STAIRS, Direction.SOUTH, Half.TOP));
        // Werkbank des Glasbläsers, Sand, Fässer mit farbigem Glas
        b.set(2, 1, 0, Glassworks.GLASS_BENCH.get().defaultBlockState().setValue(GlassBenchBlock.FACING, Direction.EAST));
        b.set(1, 1, 2, waterCauldron());
        b.set(1, 1, -2, s(Blocks.SAND));
        b.set(1, 1, 1, s(Blocks.SAND));
        b.set(3, 1, 2, barrel(Direction.UP));
        b.set(3, 2, 2, s(Blocks.STAINED_GLASS.red()));
        b.set(4, 1, 2, barrel(Direction.UP));
        b.set(4, 2, 2, s(Blocks.STAINED_GLASS.blue()));
        b.set(2, 1, 2, s(Blocks.STAINED_GLASS.yellow()));
        b.bed(6, 1, 1, Blocks.BED.orange(), Direction.SOUTH);
        b.chestAt(5, 1, 2, Direction.NORTH);
        b.set(6, 1, -1, ModBlocks.OAK_TABLE.get());
        b.set(6, 2, -1, Ornaments.candles(3));
        b.set(6, 1, -2, seat(ModBlocks.OAK_CHAIR.get(), Direction.SOUTH));
        b.fill(1, 5, 0, 6, 5, 0, beam(Direction.Axis.X));
        b.hangingLantern(4, 4, 0, Blocks.LANTERN);
        // vor der Tür: Stufe, Vordach, Sandhaufen und Kisten am Ofen
        b.door(4, 1, -3, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        step(b, 4, -4, Direction.SOUTH, ModBlocks.MEDIEVAL_STONE.stairs().get());
        bracketLantern(b, 3, 3, -3, Direction.NORTH, Blocks.LANTERN);
        b.yard(-6, -6, 7, -4);
        for (int x = -5; x <= 5; x++) {
            b.set(x, -1, -4, Ornaments.PAVING.at(x, -1, -4));
            b.set(x, -1, -5, Ornaments.PAVING.at(x, -1, -5));
        }
        b.set(-5, 0, -4, s(Blocks.SAND));
        b.set(-6, 0, -4, s(Blocks.SAND));
        b.set(-6, 0, -5, s(Blocks.RED_SAND));
        b.set(-1, 0, -4, barrel(Direction.UP));
        b.set(-1, 1, -4, s(Blocks.STAINED_GLASS.lightBlue()));
        b.set(0, 0, -4, barrel(Direction.UP));
        b.set(7, 0, -4, bush(Blocks.OAK_LEAVES));
        b.workAt(3, 1, 0);
        b.entranceAt(4, 0, -7);
        b.anchor("bench", 2, 1, 0).anchor("furnace", -2, 1, 0);
        b.anchor("camera", 5, 1, -1).anchor("look", 0, 1, 1);
    }

    // =====================================================================================
    // Stollen im Fels
    // =====================================================================================

    /**
     * Stollen im Fels (2 Bergleute): Ein bewachsener Felsbuckel, in den ein Tor aus dicken Balken führt. Drinnen steigt die Leiter im Schacht
     * hinab; unten liegt eine Kammer mit Pfeilern, Laternen und einer Wand voller Erz. Vor dem Tor laufen Schienen über eine Rampe zur Halde,
     * daneben stehen Karren und Werkzeug.
     */
    static void rockAdit(PlanBuilder b) {
        Ornaments.Mix rock = new Ornaments.Mix(s(Blocks.STONE), s(Blocks.STONE), s(Blocks.STONE), s(Blocks.ANDESITE), s(Blocks.COBBLESTONE),
                s(Blocks.MOSSY_COBBLESTONE), s(Blocks.ANDESITE));
        BlockState timber = logY(Blocks.SPRUCE_LOG);
        // der Felsbuckel: außen Stein und Moos, innen Erde (die kostet nichts)
        int[][] height = new int[16][13];
        for (int x = -7; x <= 8; x++) {
            for (int z = -3; z <= 9; z++) {
                double ex = (x - 0.5) / 7.6;
                double ez = (z - 3.0) / 6.2;
                double rough = Math.floorMod(x * 7 + z * 13 + x * z, 5) * 0.22;
                double h = 9.6 * (1.0 - ex * ex - ez * ez) + rough;
                height[x + 7][z + 3] = z < -2 ? 0 : (int) Math.floor(Math.min(6.4, h));
            }
        }
        for (int x = -7; x <= 8; x++) {
            for (int z = -3; z <= 9; z++) {
                int h = height[x + 7][z + 3];
                if (h <= 0) {
                    continue;
                }
                b.foundation(x, z, x, z, s(Blocks.DIRT));
                for (int y = 0; y < h; y++) {
                    boolean top = y == h - 1;
                    boolean outside = top || low(height, x - 1, z) <= y || low(height, x + 1, z) <= y || low(height, x, z - 1) <= y || low(height, x, z + 1) <= y;
                    boolean steep = low(height, x - 1, z) < y || low(height, x + 1, z) < y || low(height, x, z - 1) < y || low(height, x, z + 1) < y;
                    b.set(x, y, z, top && !steep ? s(Blocks.GRASS_BLOCK) : outside ? rock.at(x, y, z) : s(Blocks.DIRT));
                }
                if (Math.floorMod(x * 11 + z * 17, 9) == 0 && h < 6) {
                    b.set(x, h, z, bush(Math.floorMod(x + z, 2) == 0 ? Blocks.SPRUCE_LEAVES : Blocks.OAK_LEAVES));
                }
            }
        }
        // die Kammer im Fels: Stein ringsum, Boden aus Feldstein, Balkendecke
        b.fill(-4, 0, -2, 5, 5, 5, s(Blocks.DIRT));
        for (int x = -4; x <= 5; x++) {
            for (int y = 1; y <= 4; y++) {
                b.set(x, y, 5, rock.at(x, y, 5));
            }
        }
        b.fill(-3, 0, -2, 4, 0, 4, fieldstone());
        b.air(-3, 1, -1, 4, 3, 4);
        b.fill(-3, 4, -1, 4, 4, 4, planks());
        for (int x = -4; x <= 5; x++) {
            for (int z = -2; z <= 5; z++) {
                b.set(x, 5, z, z < 0 ? rock.at(x, 5, z) : s(Blocks.GRASS_BLOCK));
                if (x == -4 || x == 5) {
                    for (int y = 0; y <= 4; y++) {
                        b.set(x, y, z, rock.at(x, y, z));
                    }
                }
            }
        }
        for (int x = -4; x <= 5; x++) {
            for (int y = 1; y <= 4; y++) {
                b.set(x, y, -2, rock.at(x, y, -2));
            }
        }
        // darüber wölbt sich die Kuppe weiter: Erde und Gras, hier und da schaut der Fels heraus
        for (int x = -4; x <= 5; x++) {
            for (int z = -1; z <= 6; z++) {
                double ex = (x - 0.5) / 5.2;
                double ez = (z - 2.8) / 4.2;
                int up = (int) Math.floor(3.3 * (1.0 - ex * ex - ez * ez) + Math.floorMod(x * 5 + z * 11, 4) * 0.25);
                for (int y = 6; y < 6 + up; y++) {
                    boolean top = y == 5 + up;
                    b.set(x, y, z, Math.floorMod(x * 7 + z * 3, 5) == 0 ? rock.at(x, y, z) : s(top ? Blocks.GRASS_BLOCK : Blocks.DIRT));
                }
                if (up > 0) {
                    b.set(x, 5, z, z < 1 || z > 4 ? rock.at(x, 5, z) : s(Blocks.DIRT));
                    if (Math.floorMod(x * 13 + z * 7, 8) == 0) {
                        b.set(x, 6 + up, z, bush(Math.floorMod(x, 2) == 0 ? Blocks.SPRUCE_LEAVES : Blocks.OAK_LEAVES));
                    }
                }
            }
        }
        // das Tor: ein doppelter Türstock aus Stämmen
        b.air(-1, 1, -2, 2, 3, -2);
        for (int z : new int[] {-3, -2}) {
            for (int x : new int[] {-2, 3}) {
                b.foundation(x, z, x, z, s(Blocks.DIRT));
                b.set(x, 0, z, fieldstone());
                b.fill(x, 1, z, x, 3, z, timber);
            }
            b.fill(-3, 4, z, 4, 4, z, logX(Blocks.STRIPPED_SPRUCE_LOG));
            b.set(-1, 3, z, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.WEST, Half.TOP));
            b.set(2, 3, z, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.EAST, Half.TOP));
        }
        for (int x = -3; x <= 4; x++) {
            b.set(x, 5, -3, PlanBuilder.stairs(ModBlocks.WOODEN_SHINGLES.stairs().get(), Direction.SOUTH, Half.BOTTOM));
            b.set(x, 5, -2, s(ModBlocks.WOODEN_SHINGLES.base().get()));
            b.set(x, 4, -4, PlanBuilder.slab(ModBlocks.WOODEN_SHINGLES.slab().get(), SlabType.TOP));
        }
        b.hangingLantern(0, 3, -3, Blocks.LANTERN);
        b.set(-2, 3, -4, wallBanner(Blocks.WALL_BANNER.brown(), Direction.NORTH));
        b.set(3, 3, -4, wallBanner(Blocks.WALL_BANNER.brown(), Direction.NORTH));
        b.foundation(-1, -3, 2, -3, s(Blocks.DIRT));
        b.fill(-1, 0, -3, 2, 0, -2, fieldstone());
        // der Schacht mit der Leiter
        int bottom = -11;
        shaft(b, bottom);
        // die Kammer unten: Pfeiler, Kappen, Laternen, Erz ringsum
        for (int[] f : new int[][] {{-1, 0}, {-1, 1}, {2, 0}, {2, 1}, {0, -1}, {1, -1}}) {
            b.set(f[0], 1, f[1], s(Blocks.SPRUCE_FENCE));
        }
        // oben: Haspel über dem Schacht, Truhe, Werkbank, Fässer, Schienen zum Tor hinaus
        for (int x : new int[] {-1, 2}) {
            b.fill(x, 2, 0, x, 3, 0, s(Blocks.SPRUCE_FENCE));
        }
        b.fill(0, 3, 0, 1, 3, 0, logX(Blocks.STRIPPED_SPRUCE_LOG));
        b.fill(1, bottom + 4, 0, 1, 2, 0, s(Blocks.IRON_CHAIN));
        b.chestAt(-3, 1, 4, Direction.EAST);
        b.set(-3, 1, 3, barrel(Direction.UP));
        b.set(-3, 2, 3, Ornaments.candles(2));
        b.set(4, 1, 4, s(Blocks.CRAFTING_TABLE));
        b.set(4, 1, 3, barrel(Direction.UP));
        b.set(4, 1, 2, s(Blocks.GRINDSTONE));
        b.set(3, 1, 4, s(Ornaments.IRON_LUMPS));
        b.set(2, 1, 4, s(Ornaments.COAL));
        for (int x : new int[] {-3, 4}) {
            b.fill(x, 1, -1, x, 3, -1, timber);
        }
        b.hangingLantern(-2, 3, 1, Blocks.LANTERN);
        b.hangingLantern(3, 3, 1, Blocks.LANTERN);
        // vor dem Tor: eine Rampe, Schienen, die Halde und ein Karren
        b.yard(-6, -8, 7, -4);
        for (int x = -4; x <= 5; x++) {
            for (int z = -8; z <= -4; z++) {
                if (Math.abs(x) + Math.abs(z + 4) < 8) {
                    b.set(x, -1, z, s(Math.floorMod(x * 3 + z * 5, 3) == 0 ? Blocks.COARSE_DIRT : Blocks.GRAVEL));
                }
            }
        }
        for (int x = -1; x <= 2; x++) {
            step(b, x, -4, Direction.SOUTH, Blocks.COBBLESTONE_STAIRS);
        }
        for (int z = -7; z <= -5; z++) {
            b.set(3, 0, z, Blocks.RAIL.defaultBlockState());
        }
        b.set(3, 0, -8, s(Blocks.SPRUCE_FENCE));
        CraftHouses.cart(b, -5, 0, -6);
        for (int[] heap : new int[][] {{5, 0, -5}, {6, 0, -5}, {5, 0, -6}, {6, 0, -6}, {5, 1, -5}, {7, 0, -5}, {5, 0, -7}}) {
            // taubes Gestein: Erz auf der Halde könnte man abbauen und das Haus für ein paar Steine neu bauen lassen
            b.set(heap[0], heap[1], heap[2], s(Math.floorMod(heap[0] + heap[2], 3) == 0 ? Blocks.TUFF : Math.floorMod(heap[0], 2) == 0 ? Blocks.COBBLESTONE
                    : Blocks.GRANITE));
        }
        b.set(-6, 0, -4, bush(Blocks.SPRUCE_LEAVES));
        lanternPost(b, -3, 0, -8, 2, Blocks.LANTERN);
        b.anchor("shaft_top", 0, 1, 1).anchor("shaft_bottom", 0, bottom, 1).anchor("shaft_entry", 0, 1, 2);
        b.entranceAt(0, 0, -6);
        b.anchor("camera", 3, 1, -1).anchor("look", -1, 1, 3);
        b.anchor("camera2", 2, bottom, 1).anchor("look2", -1, bottom + 1, -6);
    }

    private static int low(int[][] height, int x, int z) {
        return x < -7 || x > 8 || z < -3 || z > 9 ? 0 : height[x + 7][z + 3];
    }

    /**
     * Schacht (2 × 2, Leiter an der Rückwand) hinab in eine Kammer mit Pfeilern und Erz bei {@code bottom} – ringsum Stein, damit sie in jedem
     * Gelände dicht ist. Hier arbeiten zwei Bergleute.
     */
    private static void shaft(PlanBuilder b, int bottom) {
        b.fill(-4, bottom - 1, -8, 5, bottom + 3, 2, s(Blocks.STONE));
        b.air(-3, bottom, -7, 4, bottom + 2, 1);
        for (int x = -3; x <= 4; x++) {
            for (int z = -7; z <= 1; z++) {
                b.set(x, bottom - 1, z, s(Math.floorMod(x * 5 + z * 3, 4) == 0 ? Blocks.GRAVEL : Blocks.COBBLESTONE));
            }
        }
        for (int z : new int[] {-1, -4}) {
            for (int x : new int[] {-3, 4}) {
                b.fill(x, bottom, z, x, bottom + 2, z, logY(Blocks.SPRUCE_LOG));
            }
            b.fill(-3, bottom + 3, z, 4, bottom + 3, z, logX(Blocks.STRIPPED_SPRUCE_LOG));
            b.hangingLantern(-1, bottom + 2, z, Blocks.LANTERN);
            b.hangingLantern(3, bottom + 2, z, Blocks.LANTERN);
        }
        // die Erzwand und ein paar Adern an den Seiten
        int[][] ore = {{-2, 0, -8, 0}, {-1, 1, -8, 1}, {0, 2, -8, 0}, {1, 0, -8, 1}, {2, 1, -8, 2}, {3, 2, -8, 0}, {3, 0, -8, 1}, {-4, 1, -5, 0}, {-4, 1, -6, 0},
                {5, 0, -5, 1}, {5, 1, -6, 2}, {-4, 2, -2, 2}, {0, 0, -8, 3}, {5, 2, -3, 0}};
        // (dieselben Erze wie in der alten Mine, kein Gold)
        Block[] kinds = {Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.COPPER_ORE};
        for (int[] o : ore) {
            b.set(o[0], bottom + o[1], o[2], s(kinds[o[3]]));
        }
        for (int z = -6; z <= 0; z++) {
            b.set(3, bottom, z, Blocks.RAIL.defaultBlockState());
        }
        b.set(-3, bottom, 1, barrel(Direction.UP));
        b.set(-2, bottom, 1, barrel(Direction.UP));
        b.set(-3, bottom + 1, 1, Ornaments.candles(1));
        b.set(4, bottom, 1, s(Blocks.COBBLESTONE));
        b.mark(-1, bottom, -7);
        b.workAt(1, bottom, -7);
        BlockState ladder = ladder(Direction.NORTH);
        for (int y = bottom + 3; y <= 0; y++) {
            for (int[] rim : new int[][] {{0, 2}, {1, 2}, {-1, 0}, {-1, 1}, {2, 0}, {2, 1}, {0, -1}, {1, -1}}) {
                b.set(rim[0], y, rim[1], stone());
            }
            b.set(0, y, 0, s(Blocks.AIR));
            b.set(1, y, 0, s(Blocks.AIR));
            b.set(1, y, 1, s(Blocks.AIR));
        }
        b.fill(0, bottom, 2, 0, bottom + 2, 2, stone());
        for (int y = bottom; y <= 0; y++) {
            b.set(0, y, 1, ladder);
        }
    }

    // =====================================================================================
    // Weingarten
    // =====================================================================================

    /**
     * Weingarten (für einen Bauern): vier Reihen Reben an Spalieren zwischen niedrigen Mauern aus Feldstein, dazwischen Wege; an den Enden
     * der Reihen blühen Rosen, wie es bei Winzern Brauch ist. Hinten steht die kleine Kelter mit Fässern unter einem Ziegeldach.
     */
    static void vineyard(PlanBuilder b) {
        b.foundation(-6, -6, 6, 8, s(Blocks.DIRT));
        BlockState soil = Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7);
        BlockState low = s(ModBlocks.ROUGH_FIELDSTONE.wall().get());
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 4; z++) {
                boolean rim = Math.abs(x) == 6 || z == -6 || z == 4;
                if (rim) {
                    b.set(x, -1, z, s(x == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK));
                    if (x != 0) {
                        b.set(x, 0, z, low);
                    }
                    continue;
                }
                boolean row = z == -4 || z == -2 || z == 0 || z == 2;
                if (!row || x == 0) {
                    b.set(x, -1, z, s(Math.floorMod(x * 3 + z * 5, 4) == 0 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH));
                    continue;
                }
                if (Math.abs(x) == 5) {
                    // am Ende jeder Reihe ein Rosenstock
                    b.set(x, -1, z, s(Blocks.GRASS_BLOCK));
                    b.set(x, 0, z, s(Math.floorMod(z, 4) == 0 ? ModBlocks.GARDEN_ROSE.get() : Blocks.POPPY));
                    continue;
                }
                if (Math.abs(x) == 3) {
                    // Wasserloch unter dem Spalierpfosten: hält die Reihe feucht
                    b.set(x, -1, z, s(Blocks.WATER));
                    b.set(x, 0, z, s(Blocks.LILY_PAD));
                    continue;
                }
                b.set(x, -1, z, soil);
                b.set(x, 0, z, s(ModBlocks.GRAPES.get()));
            }
        }
        // das Tor vorn: zwei Pfeiler mit Laternen, dazwischen ein Holzbogen mit Ranken
        for (int x : new int[] {-1, 1}) {
            b.fill(x, 0, -6, x, 2, -6, logY(Blocks.STRIPPED_SPRUCE_LOG));
        }
        b.fill(-2, 3, -6, 2, 3, -6, logX(Blocks.STRIPPED_SPRUCE_LOG));
        b.set(-2, 4, -6, bush(Blocks.OAK_LEAVES));
        b.set(-1, 4, -6, bush(Blocks.AZALEA_LEAVES));
        b.set(1, 4, -6, bush(Blocks.OAK_LEAVES));
        b.set(0, 0, -6, Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.NORTH).setValue(FenceGateBlock.OPEN, true));
        for (int x : new int[] {-6, 6}) {
            b.set(x, 1, -6, s(Blocks.LANTERN));
            b.set(x, 1, 4, s(Blocks.LANTERN));
        }
        // die Kelter hinter dem Garten
        for (int x = -6; x <= 6; x++) {
            for (int z = 5; z <= 8; z++) {
                b.set(x, -1, z, Math.abs(x) <= 3 ? Ornaments.PAVING.at(x, -1, z) : s(Blocks.GRASS_BLOCK));
            }
        }
        for (int x : new int[] {-3, 3}) {
            b.fill(x, 0, 5, x, 2, 5, logY(Blocks.STRIPPED_SPRUCE_LOG));
            b.fill(x, 0, 8, x, 2, 8, stone());
        }
        for (int x = -2; x <= 2; x++) {
            b.set(x, 0, 8, Ornaments.FIELD.at(x, 0, 8));
            b.set(x, 1, 8, x % 2 == 0 && x != 0 ? pane() : planks());
            b.set(x, 2, 8, planks());
        }
        b.roof(RoofShape.GABLE_X, -3, 5, 3, 8, 3, ModBlocks.RED_ROOF_TILES, planks(), Ornaments.spruceTrim());
        b.roofs();
        b.fill(-2, 3, 5, 2, 3, 5, logX(Blocks.STRIPPED_SPRUCE_LOG));
        b.chestAt(-2, 0, 7, Direction.NORTH);
        b.set(-1, 0, 7, barrel(Direction.NORTH));
        b.set(1, 0, 7, barrel(Direction.NORTH));
        b.set(2, 0, 7, barrel(Direction.NORTH));
        b.set(2, 1, 7, barrel(Direction.NORTH));
        b.set(0, 0, 7, waterCauldron());
        b.set(0, 3, 7, logX(Blocks.STRIPPED_SPRUCE_LOG));
        b.hangingLantern(0, 2, 7, Blocks.LANTERN);
        b.set(4, 0, 6, s(Blocks.COMPOSTER));
        b.set(5, 0, 6, s(Blocks.HAY_BLOCK));
        b.set(-5, 0, 7, bush(Blocks.OAK_LEAVES));
        b.workAt(0, 0, -1);
        b.entranceAt(0, 0, -7);
    }

    // =====================================================================================
    // Kornfeld
    // =====================================================================================

    /**
     * Kornfeld (für einen Bauern): Weizen und Gerste hinter einer Hecke, durch die ein Bach mit einem Steg läuft; am Rand Klatschmohn und
     * Kornblumen, Strohhocken, eine Vogelscheuche und ein Karren.
     */
    static void grainField(PlanBuilder b) {
        b.foundation(-6, -7, 6, 6, s(Blocks.DIRT));
        BlockState soil = Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7);
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                int edge = Math.max(Math.abs(x), Math.abs(z));
                boolean corner = Math.abs(x) + Math.abs(z) > 10;
                if (edge == 6 || corner) {
                    b.set(x, -1, z, s(Blocks.GRASS_BLOCK));
                    if (z != -6 || Math.abs(x) > 1) {
                        b.set(x, 0, z, corner && edge < 6 ? s(Blocks.POPPY) : bush(Math.floorMod(x * 3 + z, 7) == 0 ? Blocks.FLOWERING_AZALEA_LEAVES
                                : Blocks.OAK_LEAVES));
                    }
                    continue;
                }
                if (z == 0 && x != 2) {
                    b.set(x, -1, z, s(Blocks.WATER));      // der Bach
                    continue;
                }
                if (x == 2 && Math.abs(z) <= 1) {
                    b.set(x, -1, z, z == 0 ? PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP) : s(Blocks.DIRT_PATH));
                    continue;
                }
                if (edge == 5 && Math.floorMod(x * 5 + z * 7, 3) == 0) {
                    b.set(x, -1, z, s(Blocks.GRASS_BLOCK));
                    b.set(x, 0, z, s(Math.floorMod(x + z, 2) == 0 ? Blocks.POPPY : Blocks.CORNFLOWER));
                    continue;
                }
                b.set(x, -1, z, soil);
                b.set(x, 0, z, s(z < 0 ? Blocks.WHEAT : ModBlocks.BARLEY.get()));
            }
        }
        // Vogelscheuche und Strohhocken stehen auf festem Boden
        for (int[] g : new int[][] {{-3, 3}, {3, -3}, {4, 3}, {-3, -3}}) {
            b.set(g[0], -1, g[1], s(Blocks.COARSE_DIRT));
        }
        Ornaments.dummy(b, -3, 0, 3, Direction.NORTH);
        b.set(3, 0, -3, s(Blocks.HAY_BLOCK));
        b.set(3, 1, -3, s(Blocks.HAY_BLOCK));
        b.set(4, 0, 3, s(Blocks.HAY_BLOCK));
        b.set(-3, 0, -3, s(Blocks.HAY_BLOCK));
        // der Eingang: zwei Pfosten mit Laternen, davor Truhe, Fass, Komposter und Karren
        for (int x : new int[] {-2, 2}) {
            b.set(x, 0, -6, s(Blocks.SPRUCE_FENCE));
            b.set(x, 1, -6, s(Blocks.SPRUCE_FENCE));
            b.standingLantern(x, 2, -6, Blocks.LANTERN);
        }
        for (int x = -6; x <= 6; x++) {
            b.set(x, -1, -7, s(Math.abs(x) <= 1 ? Blocks.DIRT_PATH : Blocks.GRASS_BLOCK));
        }
        for (int x = -1; x <= 1; x++) {
            b.set(x, -1, -6, s(Blocks.DIRT_PATH));
        }
        b.chestAt(-3, 0, -7, Direction.NORTH);
        b.set(-4, 0, -7, barrel(Direction.UP));
        b.set(4, 0, -7, s(Blocks.COMPOSTER));
        b.set(5, 0, -7, s(Blocks.HAY_BLOCK));
        b.workAt(0, 0, -5);
        b.entranceAt(0, 0, -8);
    }
}
