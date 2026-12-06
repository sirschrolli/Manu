package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import static io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuildings.barrel;
import static io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuildings.chest;
import static io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuildings.facing;

import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Die Herberge eines Dorfs (seit 3.2.6, 17 × 11): ein zweistöckiges Haus 13 × 11 in der Bauweise des Dorfs, daneben ein Stall unter
 * einem Pultdach. Unten die Schankstube mit Kamin, zwei Tafeln, Fässern und dem Gästebuch neben der Tür, eine Tür in den Stall; die
 * Treppe an der Ostwand führt hinauf zu vier Gästezimmern an einem Flur, jedes mit Bett, Truhe, Kerze und Fenster. Die Betten sind
 * Gästebetten (siehe {@link io.github.sirschrolli.kingdomsatwar.inn.Inn}) – hier wohnt niemand, abends kehren Reisende ein.
 */
final class VillageInn {
    private VillageInn() {}

    static void build(Arch a, KingdomVillagePiece piece) {
        VillageBuilder b = a.b;
        VillageBuildings.shell(a, 17, 11, 19);
        a.walls(0, 0, 12, 10, 1, 4);
        a.walls(0, 0, 12, 10, 5, 8, true);
        a.door(6, 0, Direction.SOUTH, ModBlocks.CASTLE_DOOR.get());
        VillageBuildings.entrance(a, piece, 5, 7);
        // Fenster: unten vorn und an der Westseite, oben je Zimmer eines
        a.window(3, 2, 0, Direction.NORTH, 2);
        a.window(9, 2, 0, Direction.NORTH, 2);
        a.window(0, 2, 7, Direction.WEST, 2);
        a.window(3, 2, 10, Direction.SOUTH, 2);
        for (int x : new int[] {2, 8}) {
            a.window(x, 6, 0, Direction.NORTH, 2);
            a.window(x, 6, 10, Direction.SOUTH, 2);
        }
        int top = VillageBuildings.roof(a, 0, 0, 12, 10, 8, false);
        b.air(1, 1, 1, 11, 4, 9);
        b.air(1, 6, 1, 11, 7, 9);
        VillageBuildings.upperFloor(a, 1, 1, 11, 9, 5);
        VillageBuildings.staircase(a, 11, 9, 5);

        // ---- die Schankstube
        // Kamin an der Westwand
        b.set(1, 1, 3, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        b.set(1, 1, 2, a.p.stone());
        b.set(1, 1, 4, a.p.stone());
        b.fill(1, 2, 2, 1, 2, 4, a.p.stone());
        a.chimney(1, 3, 3, top);
        // zwei Tafeln mit Bänken, eine Kerze und ein Festmahl, der Kronleuchter
        for (int z : new int[] {3, 7}) {
            for (int x = 3; x <= 5; x++) {
                b.set(x, 1, z, a.table());
                b.set(x, 1, z - 1, a.bench(Direction.SOUTH));
                b.set(x, 1, z + 1, a.bench(Direction.NORTH));
            }
            b.set(3, 2, z, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3));
            b.set(5, 2, z, ModBlocks.FEAST.get().defaultBlockState());
        }
        b.set(4, 4, 5, ModBlocks.CHANDELIER.get().defaultBlockState());
        // Fässer an der Rückwand (Platz bleibt vor der Treppe)
        for (int x = 6; x <= 9; x++) {
            b.set(x, 1, 9, barrel(Direction.NORTH));
            if (x % 2 == 0) {
                b.set(x, 2, 9, barrel(Direction.UP));
            }
        }
        b.set(7, 1, 7, Arch.slab(a.p.trim.slab(), SlabType.TOP));
        b.set(8, 1, 7, Arch.slab(a.p.trim.slab(), SlabType.TOP));
        b.set(7, 2, 7, a.flower(7, 2, 7));
        // das Gästebuch rechts neben der Tür: man steht davor (Westen), dahinter der Stuhl des Wirts
        b.set(8, 1, 2, facing(Inns.INN_REGISTER.get(), Direction.WEST));
        b.set(9, 1, 2, a.chair(Direction.WEST));
        b.set(9, 1, 1, barrel(Direction.UP));
        b.set(9, 2, 1, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
        a.hangingLantern(8, 4, 3);
        // die Tür in den Stall
        b.door(12, 1, 3, a.p.door(), Direction.EAST);

        // ---- oben: der Flur und vier Gästezimmer
        BlockState wall = a.p.planks();
        b.fill(1, 6, 4, 11, 7, 4, wall);
        b.fill(1, 6, 6, 10, 7, 6, wall);
        b.fill(5, 6, 1, 5, 7, 3, wall);
        b.fill(5, 6, 7, 5, 7, 9, wall);
        b.fill(10, 6, 7, 10, 7, 9, wall);
        for (int x : new int[] {3, 8}) {
            b.door(x, 6, 4, a.p.door(), Direction.NORTH);
            b.door(x, 6, 6, a.p.door(), Direction.SOUTH);
        }
        for (int x = 1; x <= 10; x++) {
            b.set(x, 6, 5, a.carpet().defaultBlockState());
        }
        // das Licht am Ende des Flurs auf einem Fass (eine hängende Laterne stieße hier jedem an den Kopf)
        b.set(1, 6, 5, barrel(Direction.UP));
        b.set(1, 7, 5, a.p.lantern.defaultBlockState());
        // die Zimmer: Bett mit dem Kopf an der Außenwand, daneben eine Truhe, eine Kerze auf einem Fass
        int[][] rooms = {{2, 2, 4, 1}, {9, 2, 7, 1}, {2, 8, 4, 9}, {7, 8, 9, 9}};
        for (int[] room : rooms) {
            boolean north = room[1] < 5;
            Direction head = north ? Direction.NORTH : Direction.SOUTH;
            b.bed(room[0], 6, room[1], a.bed(false), head);
            chest(a, room[2], 6, room[3], head.getOpposite());
            int candleX = room[0] + (room[2] > room[0] ? 1 : -1);
            b.set(candleX, 6, room[3], barrel(Direction.UP));
            b.set(candleX, 7, room[3], Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
        }

        // ---- der Stall an der Ostseite: Pultdach, Heu, Tränke, eine Box, ringsum ein Zaun
        BlockState post = a.p.post(net.minecraft.core.Direction.Axis.Y);
        for (int z : new int[] {0, 5, 10}) {
            b.fill(16, 1, z, 16, 3, z, post);
        }
        for (int x = 13; x <= 16; x++) {
            for (int z = 0; z <= 10; z++) {
                b.set(x, 0, z, (x + z) % 3 == 0 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.PACKED_MUD.defaultBlockState());
                b.set(x, 4, z, Arch.slab(a.p.trim.slab(), x <= 14 ? SlabType.TOP : SlabType.BOTTOM));
            }
        }
        for (int z = 0; z <= 10; z++) {
            if (z != 0 && z != 5 && z != 10) {
                b.set(16, 1, z, a.p.trim.fence().defaultBlockState());
            }
        }
        for (int x = 13; x <= 15; x++) {
            b.set(x, 1, 0, a.p.trim.fence().defaultBlockState());
            b.set(x, 1, 10, a.p.trim.fence().defaultBlockState());
        }
        b.fill(13, 1, 1, 14, 1, 1, Blocks.HAY_BLOCK.defaultBlockState());
        b.set(13, 2, 1, Blocks.HAY_BLOCK.defaultBlockState());
        b.set(13, 1, 9, Blocks.HAY_BLOCK.defaultBlockState());
        b.set(13, 1, 6, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        b.set(14, 1, 6, a.p.trim.fence().defaultBlockState());
        for (int z : new int[] {3, 8}) {
            b.set(13, 4, z, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            b.set(14, 4, z, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            b.set(14, 3, z, a.p.lantern.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }
}
