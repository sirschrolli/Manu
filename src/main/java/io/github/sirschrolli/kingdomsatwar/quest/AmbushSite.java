package io.github.sirschrolli.kingdomsatwar.quest;

import io.github.sirschrolli.kingdomsatwar.block.WagonWheelBlock;
import io.github.sirschrolli.kingdomsatwar.bounty.Hideout;
import io.github.sirschrolli.kingdomsatwar.registry.Adventures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Die Spur der verschwundenen Karawane (Questreihe, seit 3.1.0): am Weg ein umgestürzter Wagen – auf die Seite gekippt, der Boden
 * nach Süden, die Ladefläche offen nach Norden –, ein Rad noch am Wagen, eins abgebrochen im Gras, die Plane zerrissen am Boden,
 * ringsum was die Bande liegen ließ (Fässer, Stoffballen, Heu, eine umgefallene Laterne, eine aufgebrochene Kiste mit ein paar
 * Kleinigkeiten). Von Westen kommen die Wagenspuren.
 */
public final class AmbushSite {
    private AmbushSite() {}

    /** Baut die Spur nahe {@code pos} und gibt die Mitte auf dem Boden zurück (dort liegt der Wagen). */
    public static BlockPos build(ServerLevel level, BlockPos pos, long seed) {
        BlockPos center = Hideout.find(level, pos);
        if (center == null) {
            center = Hideout.ground(level, pos);
        } else {
            if (!Hideout.free(level, center)) {
                Hideout.fell(level, center);
            }
            Hideout.clear(level, center, seed);
        }
        // die Wagenspuren von Westen (zwei Rinnen, wo Gras oder Erde ist)
        for (int dx = -4; dx <= -2; dx++) {
            for (int dz : new int[] {-1, 1}) {
                BlockPos below = center.offset(dx, -1, dz);
                BlockState ground = level.getBlockState(below);
                if ((ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.DIRT) || ground.is(Blocks.COARSE_DIRT)) && level.getBlockState(below.above()).isAir()) {
                    level.setBlock(below, Blocks.DIRT_PATH.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        // der Wagen auf der Seite: der Boden (Bretter) steht senkrecht, oben und unten die Seitenbretter, nach Norden offen
        BlockState board = Blocks.SPRUCE_TRAPDOOR.defaultBlockState();
        for (int dx = -1; dx <= 2; dx++) {
            set(level, center.offset(dx, 0, 0), Blocks.SPRUCE_PLANKS.defaultBlockState());
            set(level, center.offset(dx, 1, 0), Blocks.SPRUCE_PLANKS.defaultBlockState());
            set(level, center.offset(dx, 0, -1), board.setValue(TrapDoorBlock.HALF, Half.BOTTOM));
            set(level, center.offset(dx, 1, -1), board.setValue(TrapDoorBlock.HALF, Half.TOP));
        }
        // die Stirnbretter, vorn die Deichsel (nach Westen, wohin der Wagen wollte)
        set(level, center.offset(-2, 0, -1), board.setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.WEST));
        set(level, center.offset(3, 1, -1), board.setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.EAST)
                .setValue(TrapDoorBlock.HALF, Half.TOP));
        set(level, center.offset(-2, 0, 0), Blocks.SPRUCE_FENCE.defaultBlockState());
        set(level, center.offset(-3, 0, 0), Blocks.SPRUCE_FENCE.defaultBlockState());
        // die Räder: zwei noch am Wagen, eins abgebrochen im Gras
        BlockState wheel = Adventures.WAGON_WHEEL.get().defaultBlockState();
        BlockState mounted = wheel.setValue(WagonWheelBlock.FACE, AttachFace.WALL).setValue(WagonWheelBlock.FACING, Direction.SOUTH);
        set(level, center.offset(-1, 0, 1), mounted);
        set(level, center.offset(2, 0, 1), mounted);
        set(level, center.offset(3, 0, 3), wheel.setValue(WagonWheelBlock.FACE, AttachFace.FLOOR).setValue(WagonWheelBlock.FACING, Direction.EAST));
        // die Plane: zerrissen am Boden, eine Falte
        BlockState canvas = Blocks.CARPET.pick(DyeColor.WHITE).defaultBlockState();
        for (int[] at : new int[][] {{-1, -2}, {0, -2}, {1, -3}, {2, -2}, {0, -3}}) {
            set(level, center.offset(at[0], 0, at[1]), canvas);
        }
        set(level, center.offset(1, 0, -2), Blocks.WOOL_SLAB.pick(DyeColor.WHITE).defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        // was die Bande liegen ließ: Stoffballen (ausgerollt), Fässer, Heu, die Laterne
        set(level, center.offset(-3, 0, -3), Blocks.CARPET.pick(DyeColor.RED).defaultBlockState());
        set(level, center.offset(-2, 0, -3), Blocks.CARPET.pick(DyeColor.RED).defaultBlockState());
        set(level, center.offset(3, 0, -3), Blocks.CARPET.pick(DyeColor.YELLOW).defaultBlockState());
        set(level, center.offset(-3, 0, -1), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.EAST));
        set(level, center.offset(4, 0, 0), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        set(level, center.offset(-3, 0, 2), Blocks.HAY_BLOCK.defaultBlockState());
        set(level, center.offset(1, 0, 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        // die aufgebrochene Kiste: was die Bande nicht wollte
        BlockPos chest = center.offset(3, 0, -1);
        set(level, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        if (level.getBlockEntity(chest) instanceof ChestBlockEntity box) {
            box.setItem(3, new ItemStack(Items.BREAD, 2));
            box.setItem(11, new ItemStack(Items.STRING, 3));
            box.setItem(14, new ItemStack(Items.PAPER, 1));
            box.setItem(22, new ItemStack(Items.WHEAT, 4));
        }
        return center;
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
    }
}
