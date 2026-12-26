package io.github.sirschrolli.kingdomsatwar.economy.town;

import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.barrel;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.beam;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.bracketLantern;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.chimney;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.facing;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.fieldstone;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.flowerBox;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.frame;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.pane;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.roofBlock;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.s;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.seat;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.stone;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.timberWallX;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.timberWallZ;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.wallBanner;
import static io.github.sirschrolli.kingdomsatwar.economy.town.Blueprints.window;

import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Die Herberge der Siedlung (seit 3.2.6): ein breites Fachwerkhaus 15 × 11 auf einem Sockel aus Feldstein, daneben ein offener Stall.
 * Unten die Schankstube mit Kamin, Tischen, Fässern und dem Gästebuch neben der Tür; eine Treppe an der Ostwand führt hinauf zu vier
 * Gästezimmern an einem Flur – jedes mit Bett, Truhe, Kerze und Fenster, offen bis unter das Dach. Wie bei {@link Blueprints}: vorn
 * ist −z, y = 0 ist der Fußboden.
 */
final class InnDesigns {
    private InnDesigns() {}

    /** Die Betten der Gästezimmer (Fußende, Blickrichtung des Kopfendes): Nordwest, Nordost, Südwest, Südost. */
    static final int[][] ROOMS = {{-5, -3}, {4, -3}, {-5, 3}, {4, 3}};

    static void inn(PlanBuilder b) {
        BuildingSet roof = ModBlocks.RED_ROOF_TILES;
        Block shutter = ModBlocks.GREEN_SHUTTERS.get();
        Block bed = Blocks.BED.green();
        b.foundation(-7, -5, 11, 5, fieldstone());
        b.fill(-7, 0, -5, 7, 0, 5, stone());
        b.fill(-6, 0, -4, 6, 0, 4, s(Blocks.SPRUCE_PLANKS));

        // ---- das Haus: unten Stein, oben Fachwerk, Eckpfosten
        b.ring(-7, -5, 7, 5, 1, 3, stone());
        timberWallX(b, -7, 7, -5, 4, 7);
        timberWallX(b, -7, 7, 5, 4, 7);
        timberWallZ(b, -5, 5, -7, 4, 7);
        timberWallZ(b, -5, 5, 7, 4, 7);
        for (int x : new int[] {-7, 7}) {
            for (int z : new int[] {-5, 5}) {
                b.fill(x, 1, z, x, 7, z, beam(Direction.Axis.Y));
            }
        }
        b.air(-6, 1, -4, 6, 7, 4);
        // Zwischendecke mit dem Treppenloch an der Ostwand; oben sind die Zimmer offen bis unters Dach, ein Zugbalken über dem Flur
        b.fill(-6, 4, -4, 6, 4, 4, s(Blocks.SPRUCE_PLANKS));
        b.air(6, 4, 1, 6, 4, 3);
        b.fill(-6, 8, 0, 6, 8, 0, beam(Direction.Axis.X));
        // die Treppe: an der Ostwand von hinten (z = 3) nach vorn hinauf, oben auf den Flur
        for (int i = 0; i < 4; i++) {
            b.set(6, 1 + i, 3 - i, PlanBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH, Half.BOTTOM));
            for (int below = 1; below < 1 + i; below++) {
                b.set(6, below, 3 - i, s(Blocks.SPRUCE_PLANKS));
            }
        }

        // ---- Tür, Schild und Fenster
        b.door(0, 1, -5, ModBlocks.CASTLE_DOOR.get(), Direction.SOUTH);
        b.set(-2, 2, -5, pane());
        b.set(2, 2, -5, pane());
        b.set(-5, 2, -5, pane());
        b.set(5, 2, -5, pane());
        b.set(-7, 2, -2, pane());
        b.set(-7, 2, 2, pane());
        b.set(-3, 2, 5, pane());
        b.set(2, 2, 5, pane());
        b.set(-1, 3, -6, wallBanner(Blocks.WALL_BANNER.green(), Direction.NORTH));
        b.set(1, 3, -6, wallBanner(Blocks.WALL_BANNER.green(), Direction.NORTH));
        bracketLantern(b, -3, 3, -5, Direction.NORTH, Blocks.LANTERN);
        bracketLantern(b, 3, 3, -5, Direction.NORTH, Blocks.LANTERN);
        // oben je Zimmer ein Fenster mit Läden, vorn mit Blumenkästen
        for (int x : new int[] {-4, 3}) {
            window(b, x, 5, -5, 2, Direction.NORTH, Direction.EAST, shutter);
            window(b, x, 5, 5, 2, Direction.SOUTH, Direction.EAST, shutter);
        }
        flowerBox(b, -4, 4, -5, 1, Direction.EAST, Direction.NORTH, ModBlocks.GARDEN_ROSE.get());
        flowerBox(b, 3, 4, -5, 1, Direction.EAST, Direction.NORTH, Blocks.POPPY);

        // ---- das Dach: Satteldach mit dem First entlang x, darin zwei Gauben vorn
        int ridge = b.gableAlongX(-7, 7, -5, 5, 8, roof.stairs().get(), roofBlock(roof), frame());

        // ---- die Schankstube
        // Kamin an der Westwand
        b.fill(-6, 1, -1, -6, 3, 1, s(Blocks.BRICKS));
        b.set(-6, 1, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        b.set(-6, 2, 0, s(Blocks.BRICKS));
        chimney(b, -6, 0, 4, ridge + 1);
        // zwei Tafeln mit Bänken, Kerzen, ein Kronleuchter
        for (int[] t : new int[][] {{-3, -2}, {-3, 2}}) {
            for (int x = t[0]; x <= t[0] + 1; x++) {
                b.set(x, 1, t[1], ModBlocks.OAK_TABLE.get());
                b.set(x, 1, t[1] - 1, seat(ModBlocks.OAK_BENCH.get(), Direction.SOUTH));
                b.set(x, 1, t[1] + 1, seat(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
            }
            b.set(t[0], 2, t[1], s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 2));
            b.set(t[0] + 1, 2, t[1], ModBlocks.FEAST.get().defaultBlockState());
        }
        b.set(-2, 3, 0, s(ModBlocks.CHANDELIER.get()));
        // hinten die Fässer und eine Theke, dahinter ein Räucherofen
        for (int x = 0; x <= 3; x++) {
            b.set(x, 1, 4, barrel(Direction.NORTH));
            if (x % 2 == 0) {
                b.set(x, 2, 4, barrel(Direction.UP));
            }
        }
        b.set(1, 1, 2, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
        b.set(2, 1, 2, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
        b.set(1, 2, 2, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true));
        b.set(4, 1, 4, s(Blocks.SMOKER).setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.NORTH));
        // das Gästebuch rechts neben der Tür: man steht davor (Westen), der Wirt sitzt dahinter
        b.set(3, 1, -3, facing(Inns.INN_REGISTER.get(), Direction.WEST));
        b.set(4, 1, -3, seat(ModBlocks.OAK_CHAIR.get(), Direction.WEST));
        b.set(4, 1, -4, barrel(Direction.UP));
        b.set(4, 2, -4, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true));
        b.hangingLantern(3, 3, -2, Blocks.LANTERN);
        b.hangingLantern(-4, 3, 0, Blocks.LANTERN);

        // ---- oben: der Flur und vier Gästezimmer
        // Trennwände: nördlich und südlich des Flurs (z = 0), zwischen den Zimmern bei x = 0, das Treppenloch abgeschirmt
        for (int x = -6; x <= 5; x++) {
            b.fill(x, 5, -1, x, 7, -1, frame());
            b.fill(x, 5, 1, x, 7, 1, frame());
        }
        b.fill(0, 5, -4, 0, 7, -2, frame());
        b.fill(0, 5, 2, 0, 7, 4, frame());
        b.fill(5, 5, 2, 5, 7, 4, frame());
        b.fill(6, 5, -4, 6, 7, -1, frame());
        b.fill(6, 5, 4, 6, 7, 4, frame());
        for (int x : new int[] {-3, 2}) {
            b.door(x, 5, -1, Blocks.SPRUCE_DOOR, Direction.NORTH);
            b.door(x, 5, 1, Blocks.SPRUCE_DOOR, Direction.SOUTH);
        }
        b.hangingLantern(-2, 7, 0, Blocks.LANTERN);
        b.hangingLantern(3, 7, 0, Blocks.LANTERN);
        for (int x = -5; x <= 4; x++) {
            b.set(x, 5, 0, s(Blocks.CARPET.green()));
        }
        // die Zimmer: Bett mit dem Kopf an der Außenwand, Truhe, Kerze auf einem Fass, ein Teppich
        for (int[] room : ROOMS) {
            int x = room[0];
            int z = room[1];
            Direction head = z < 0 ? Direction.NORTH : Direction.SOUTH;
            b.bed(x, 5, z, bed, head);
            int side = x < 0 ? 1 : -1;
            int wallZ = z < 0 ? -4 : 4;
            b.set(x + 2 * side, 5, wallZ, Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING,
                    head.getOpposite()));
            b.set(x + side, 5, wallZ, barrel(Direction.UP));
            b.set(x + side, 6, wallZ, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true));
            b.set(x + side, 5, z + (z < 0 ? 1 : -1), s(Blocks.CARPET.white()));
        }

        // ---- der Stall an der Ostseite: offen, ein Pultdach, Heu, eine Tränke, zwei Boxen
        for (int z : new int[] {-3, 1, 5}) {
            b.fill(11, 1, z, 11, 3, z, PlanBuilder.log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
        }
        for (int x = 8; x <= 11; x++) {
            for (int z = -4; z <= 5; z++) {
                b.set(x, 0, z, s(x == 8 || z == -4 ? Blocks.COBBLESTONE : Blocks.COARSE_DIRT));
                b.set(x, 4, z, x <= 9 ? PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP) : PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
            }
        }
        for (int z = -4; z <= 5; z++) {
            b.set(11, 3, z, PlanBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
        }
        b.fill(8, 1, -3, 9, 1, -3, s(Blocks.HAY_BLOCK));
        b.set(8, 2, -3, s(Blocks.HAY_BLOCK));
        b.set(8, 1, 5, s(Blocks.HAY_BLOCK));
        b.set(8, 1, 1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        b.set(9, 1, 1, s(Blocks.SPRUCE_FENCE));
        // die Laternen hängen an zwei Querbalken unter dem Dach
        for (int z : new int[] {-1, 3}) {
            b.set(8, 4, z, PlanBuilder.log(Blocks.SPRUCE_LOG, Direction.Axis.X));
            b.set(9, 4, z, PlanBuilder.log(Blocks.SPRUCE_LOG, Direction.Axis.X));
            b.hangingLantern(9, 3, z, Blocks.LANTERN);
        }

        // ---- vor der Tür eine breite Stufe, vor dem Stall eine Rampe aus Stufen
        for (int x = -1; x <= 1; x++) {
            Blueprints.step(b, x, -6, Direction.SOUTH, ModBlocks.MEDIEVAL_STONE.stairs().get());
        }
        for (int x = 8; x <= 11; x++) {
            Blueprints.step(b, x, -5, Direction.SOUTH, Blocks.COBBLESTONE_STAIRS);
        }
        b.entranceAt(0, 0, -7);
    }
}
