package io.github.sirschrolli.kingdomsatwar.economy.town;

import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.barrel;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.bracketLantern;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.fieldstone;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.litCampfire;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.pane;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.s;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.seat;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.step;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.stone;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.wallBanner;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.waterCauldron;

import io.github.sirschrolli.kingdomsatwar.economy.town.PlanBuilder.RoofShape;
import io.github.sirschrolli.kingdomsatwar.economy.town.PlanBuilder.Trim;
import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Der Drachenhorst (seit 2.0): ein achteckiger Turm aus Feldstein, der oben ein breites Deck aus Balken trägt. Vorn ist es offen, dort landen sie; hinten steht ein hohes Dach auf
 * Pfosten über dem Nest. Unten wohnt der Drachenpfleger zwischen Fässern, Heu und Geschirr. Wie bei {@link Blueprints}: vorn ist −z, y = 0 ist der Fußboden.
 */
final class RoostDesigns {
    /** Halbmesser des Turms und des Decks, und wie weit die Ecken abgeschrägt sind. */
    private static final int TOWER = 5;
    private static final int TOWER_CUT = 7;
    private static final int DECK = 9;
    private static final int DECK_CUT = 13;
    private static final int LOFT = 5;
    private static final int TOP = 9;

    private RoostDesigns() {}

    /** 0 draußen, 1 am Rand, 2 innen. */
    private static int octagon(int dx, int dz, int r, int cut) {
        if (!inside(dx, dz, r, cut)) {
            return 0;
        }
        return inside(dx + 1, dz, r, cut) && inside(dx - 1, dz, r, cut) && inside(dx, dz + 1, r, cut) && inside(dx, dz - 1, r, cut) ? 2 : 1;
    }

    private static boolean inside(int dx, int dz, int r, int cut) {
        return Math.abs(dx) <= r && Math.abs(dz) <= r && Math.abs(dx) + Math.abs(dz) <= cut;
    }

    private static BlockState log(Block block, Direction.Axis axis) {
        return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    private static BlockState ladder(Direction facing) {
        return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing);
    }

    /** Der Horst aus dunklem Feldstein unter Schiefer. */
    static void tower(PlanBuilder b) {
        BuildingSet roof = ModBlocks.DARK_SLATE_SHINGLES;
        Trim trim = new Trim(Blocks.SPRUCE_STAIRS, s(Blocks.SPRUCE_PLANKS), roof.slab().get(), 1);
        Block log = Blocks.DARK_OAK_LOG;
        BlockState dark = s(Blocks.DARK_OAK_PLANKS);
        Block brick = ModBlocks.DARK_STONE_BRICKS.stairs().get();
        // der Turm
        for (int x = -TOWER; x <= TOWER; x++) {
            for (int z = -TOWER; z <= TOWER; z++) {
                int kind = octagon(x, z, TOWER, TOWER_CUT);
                if (kind == 0) {
                    continue;
                }
                b.foundation(x, z, x, z, fieldstone());
                b.set(x, 0, z, kind == 1 ? Ornaments.DARK.at(x, 0, z) : s(Blocks.STONE_BRICKS));
                boolean rib = Math.abs(x) + Math.abs(z) == TOWER_CUT;
                for (int y = 1; y < TOP; y++) {
                    boolean band = y == LOFT;
                    BlockState wall = band || rib && y > 1 ? stone() : y == 1 ? Ornaments.DARK.at(x, y, z) : Ornaments.FIELD.at(x, y, z);
                    b.set(x, y, z, kind == 1 ? wall : band ? dark : s(Blocks.AIR));
                }
            }
        }
        // Strebepfeiler an den vier Seiten, unten breit, nach oben hin abgeschrägt
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Direction along = side.getClockWise();
            for (int i : new int[] {-2, 2}) {
                int x = side.getStepX() * (TOWER + 1) + along.getStepX() * i;
                int z = side.getStepZ() * (TOWER + 1) + along.getStepZ() * i;
                b.foundation(x, z, x, z, fieldstone());
                for (int y = 0; y <= 3; y++) {
                    b.set(x, y, z, Ornaments.DARK.at(x, y, z));
                }
                b.set(x, 4, z, PlanBuilder.stairs(brick, side.getOpposite(), Half.BOTTOM));
            }
        }
        // das Deck: Dielen auf Balken, der Rand aus ganzen Stämmen
        for (int x = -DECK; x <= DECK; x++) {
            for (int z = -DECK; z <= DECK; z++) {
                int kind = octagon(x, z, DECK, DECK_CUT);
                if (kind == 0) {
                    continue;
                }
                boolean slant = kind == 1 && Math.abs(x) < DECK && Math.abs(z) < DECK;
                b.set(x, TOP, z, kind == 2 ? s(Math.floorMod(x, 4) == 0 ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS)
                        : slant ? s(Blocks.DARK_OAK_WOOD) : log(log, Math.abs(z) == DECK ? Direction.Axis.X : Direction.Axis.Z));
            }
        }
        // Balken darunter, vom Turm hinaus zum Rand, jeder auf einer Konsole
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Direction along = side.getClockWise();
            for (int i = -4; i <= 4; i += 2) {
                for (int out = TOWER + 1; out <= DECK - (Math.abs(i) == 4 ? 1 : 0); out++) {
                    int x = side.getStepX() * out + along.getStepX() * i;
                    int z = side.getStepZ() * out + along.getStepZ() * i;
                    b.set(x, TOP - 1, z, log(log, side.getAxis()));
                    // (in der Mitte sitzt darunter ein Fenster)
                    if (out == TOWER + 1 && Math.abs(i) == 2) {
                        b.set(x, TOP - 2, z, log(log, side.getAxis()));
                        b.set(x, TOP - 3, z, PlanBuilder.stairs(Blocks.DARK_OAK_STAIRS, side.getOpposite(), Half.TOP));
                    } else if (out == TOWER + 2 && Math.abs(i) == 2) {
                        b.set(x, TOP - 2, z, PlanBuilder.stairs(Blocks.DARK_OAK_STAIRS, side.getOpposite(), Half.TOP));
                    }
                }
            }
        }
        // das Geländer: vorn bleibt es offen, dort landen sie
        for (int x = -DECK; x <= DECK; x++) {
            for (int z = -DECK; z <= DECK; z++) {
                if (octagon(x, z, DECK, DECK_CUT) == 1 && !(z <= -DECK + 2 && Math.abs(x) <= 6) && !(Math.abs(x) == DECK && z < 0)) {
                    b.set(x, TOP + 1, z, s(Blocks.DARK_OAK_FENCE));
                }
            }
        }
        for (int side : new int[] {-1, 1}) {
            // zwei Feuerkörbe weisen ihnen nachts den Weg
            b.set(6 * side, TOP + 1, -7, Ornaments.DARK.at(6 * side, TOP + 1, -7));
            b.set(6 * side, TOP + 2, -7, litCampfire());
            // ausladende Stangen für die Kleinen
            for (int out = 1; out <= 3; out++) {
                b.set((DECK + out) * side, TOP, -3, log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.X));
            }
            b.set((DECK + 1) * side, TOP - 1, -3, PlanBuilder.stairs(Blocks.DARK_OAK_STAIRS, side < 0 ? Direction.EAST : Direction.WEST, Half.TOP));
        }
        // das Dach über dem Nest: sechs Pfosten, vorn und hinten offen bis zum First
        int eave = TOP + 7;
        for (int side : new int[] {-1, 1}) {
            Direction in = side < 0 ? Direction.EAST : Direction.WEST;
            for (int z : new int[] {0, 3, 6}) {
                b.fill(6 * side, TOP + 1, z, 6 * side, eave - 1, z, log(log, Direction.Axis.Y));
                b.set(5 * side, eave - 1, z, PlanBuilder.stairs(Blocks.DARK_OAK_STAIRS, in.getOpposite(), Half.TOP));
            }
            // Kopfbänder zwischen den Pfosten
            for (int z : new int[] {1, 4}) {
                b.set(6 * side, eave - 1, z, PlanBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH, Half.TOP));
                b.set(6 * side, eave - 1, z + 1, PlanBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, Half.TOP));
            }
            b.fill(6 * side, eave, 0, 6 * side, eave, 6, log(log, Direction.Axis.Z));
            // Windschutz bis auf halbe Höhe
            b.fill(6 * side, TOP + 1, 1, 6 * side, TOP + 2, 2, s(Blocks.SPRUCE_PLANKS));
            b.fill(6 * side, TOP + 1, 4, 6 * side, TOP + 2, 5, s(Blocks.SPRUCE_PLANKS));
        }
        // hinten: eine Bretterwand zwischen zwei weiteren Pfosten
        for (int x : new int[] {-3, 3}) {
            b.fill(x, TOP + 1, 7, x, eave, 7, log(log, Direction.Axis.Y));
        }
        b.fill(-5, TOP + 1, 7, -4, TOP + 3, 7, s(Blocks.SPRUCE_PLANKS));
        b.fill(4, TOP + 1, 7, 5, TOP + 3, 7, s(Blocks.SPRUCE_PLANKS));
        b.fill(-2, TOP + 1, 7, 2, TOP + 3, 7, s(Blocks.SPRUCE_PLANKS));
        for (int z : new int[] {0, 6}) {
            b.fill(-5, eave, z, 5, eave, z, log(log, Direction.Axis.X));
        }
        b.fill(-1, eave + 1, 0, 1, eave + 1, 0, log(log, Direction.Axis.X));
        b.fill(0, eave + 1, 0, 0, eave + 6, 0, log(log, Direction.Axis.Y));
        b.fill(0, eave + 1, 6, 0, eave + 6, 6, log(log, Direction.Axis.Y));
        b.roof(RoofShape.GABLE_Z, -6, 0, 6, 6, eave + 1, roof, null, trim);
        int ridge = b.roofs();
        NordicHouses.dragonHead(b, 0, ridge, -1, Direction.NORTH);
        NordicHouses.dragonHead(b, 0, ridge, 7, Direction.SOUTH);
        Ornaments.chainLantern(b, -3, eave - 1, 3, 1, ModBlocks.STEEL_LANTERN.get());
        Ornaments.chainLantern(b, 3, eave - 1, 3, 1, ModBlocks.STEEL_LANTERN.get());
        // das Nest: ein Wall aus Ästen und Heu, darin Moos, ein paar Knochen am Rand
        nest(b, 0, TOP + 1, 3);
        b.set(-5, TOP + 1, 1, waterCauldron());
        b.set(5, TOP + 1, 1, barrel(Direction.UP));
        b.set(5, TOP + 1, 2, barrel(Direction.UP));
        b.set(5, TOP + 2, 2, barrel(Direction.WEST));
        // Leiter vom Erdgeschoss über den Heuboden bis aufs Deck
        b.fill(-4, 1, 0, -4, TOP - 1, 0, ladder(Direction.EAST));
        b.set(-4, TOP, 0, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.EAST).setValue(TrapDoorBlock.HALF, Half.TOP));
        // Tür, Fenster, Banner
        b.door(0, 1, -TOWER, Blocks.DARK_OAK_DOOR, Direction.SOUTH);
        b.set(0, 3, -TOWER, s(Blocks.CHISELED_STONE_BRICKS));
        step(b, 0, -TOWER - 1, Direction.SOUTH, brick);
        b.foundation(0, -TOWER - 1, 0, -TOWER - 1, fieldstone());
        bracketLantern(b, -1, 2, -TOWER, Direction.NORTH, Blocks.LANTERN);
        bracketLantern(b, 1, 2, -TOWER, Direction.NORTH, Blocks.LANTERN);
        // (links lehnt die Leiter an der Mauer, darum sitzen die Fenster dort daneben)
        b.fill(TOWER, 2, 0, TOWER, 3, 0, pane());
        b.fill(TOWER, 6, 0, TOWER, 7, 0, s(Blocks.IRON_BARS));
        b.fill(-TOWER, 2, 1, -TOWER, 3, 1, pane());
        b.fill(-TOWER, 6, 1, -TOWER, 7, 1, s(Blocks.IRON_BARS));
        b.fill(0, 2, TOWER, 0, 3, TOWER, pane());
        b.fill(0, 6, TOWER, 0, 7, TOWER, s(Blocks.IRON_BARS));
        b.fill(0, 6, -TOWER, 0, 7, -TOWER, s(Blocks.IRON_BARS));
        b.set(-1, 6, -TOWER - 1, wallBanner(Blocks.WALL_BANNER.red(), Direction.NORTH));
        b.set(1, 6, -TOWER - 1, wallBanner(Blocks.WALL_BANNER.red(), Direction.NORTH));
        // unten: Bett und Truhe, der Räucherofen fürs Fleisch, Fässer, ein Tisch
        b.bed(3, 1, 1, Blocks.BED.red(), Direction.SOUTH);
        b.chestAt(4, 1, -1, Direction.WEST);
        b.set(-3, 1, 3, s(Blocks.SMOKER));
        b.set(-2, 1, 4, barrel(Direction.UP));
        b.set(-1, 1, 4, barrel(Direction.UP));
        b.set(-1, 2, 4, barrel(Direction.NORTH));
        b.set(1, 1, 4, s(Blocks.HAY_BLOCK));
        b.set(3, 1, -3, ModBlocks.OAK_TABLE.get());
        b.set(3, 2, -3, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
        b.set(2, 1, -3, seat(ModBlocks.OAK_CHAIR.get(), Direction.EAST));
        b.set(-3, 1, -3, s(Blocks.CRAFTING_TABLE));
        b.hangingLantern(0, 4, 0, Blocks.LANTERN);
        Ornaments.rug(b, -1, 1, -2, 1, 1, Blocks.CARPET.red());
        // der Heuboden
        for (int[] hay : new int[][] {{3, 6, 2}, {3, 7, 2}, {2, 6, 3}, {3, 6, 1}, {-1, 6, 4}, {0, 6, 4}, {1, 6, 4}, {1, 7, 4}}) {
            b.set(hay[0], hay[1], hay[2], s(Blocks.HAY_BLOCK));
        }
        b.set(3, 6, -3, barrel(Direction.UP));
        b.set(2, 6, -4, barrel(Direction.UP));
        b.hangingLantern(0, TOP - 1, 0, Blocks.LANTERN);
        b.workAt(-2, 1, 2);
        b.entranceAt(0, 0, -TOWER - 2);
        b.anchor("trough", -3, 1, 3).anchor("nest", 0, TOP + 1, 3).anchor("deck", 0, TOP + 1, -4);
        b.anchor("camera", 2, 1, -2).anchor("look", -3, 1, 3);
    }

    /** Ein Nest: außen Stämme und Wurzeln, innen Heu und Moos. */
    private static void nest(PlanBuilder b, int cx, int y, int cz) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int far = dx * dx + dz * dz;
                if (far > 11) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                if (far >= 8) {
                    // vorn (nach −z) ist der Wall niedrig, dort steigen sie ein
                    b.set(x, y, z, dz <= -2 ? PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM)
                            : Math.floorMod(x * 7 + z * 3, 3) == 0 ? s(Blocks.HAY_BLOCK) : log(Blocks.STRIPPED_SPRUCE_LOG, Math.abs(dx) > Math.abs(dz) ? Direction.Axis.Z : Direction.Axis.X));
                } else {
                    b.set(x, y, z, s(Math.floorMod(x * 5 + z * 11, 4) == 0 ? Blocks.CARPET.brown() : Blocks.MOSS_CARPET));
                }
            }
        }
    }

    /** Derselbe Horst, hell: Kalkstein unter roten Ziegeln. */
    static void towerLime(PlanBuilder b) {
        Paint.variant(RoostDesigns::tower, true, new Paint().set(ModBlocks.DARK_SLATE_SHINGLES, ModBlocks.RED_ROOF_TILES).set(ModBlocks.ROUGH_FIELDSTONE, ModBlocks.LIMESTONE_BRICKS)
                .set(ModBlocks.DARK_STONE_BRICKS, ModBlocks.WEATHERED_STONE_BRICKS).swap(Blocks.BED.red(), Blocks.BED.blue()).swap(Blocks.CARPET.red(), Blocks.CARPET.blue())
                .swap(Blocks.WALL_BANNER.red(), Blocks.WALL_BANNER.blue())).accept(b);
    }
}
