package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Die Stege eines Uferdorfs (seit 1.0 Beta 17): Bohlen auf Pfählen, die vom Kai hinaus ins Wasser führen, am Ende eine breite Plattform mit
 * Fässern, Reusen und einem Gestell, an dem die Netze trocknen; zu beiden Seiten liegen Boote. Nachts brennt am Kopf des Stegs eine Laterne.
 */
final class VillagePiers {
    private VillagePiers() {}

    static void build(VillageBuilder b, VillagePalette p, KingdomVillagePiece piece) {
        Direction dir = piece.direction();
        Direction side = dir.getClockWise();
        BlockPos start = piece.origin();
        int length = piece.heights().length - 1;
        int y = piece.heights()[0];
        int head = length - 4;
        for (int t = 0; t <= length; t++) {
            int half = t >= head ? 2 : 1;
            for (int w = -half; w <= half; w++) {
                BlockPos pos = start.relative(dir, t).relative(side, w).atY(y);
                if (!b.inside(pos)) {
                    continue;
                }
                boolean rim = Math.abs(w) == half;
                float n = VillageRoads.noise(b, pos.getX() + 7, pos.getZ() - 3);
                BlockState deck = rim && half == 2 ? p.trimPlanks() : n < 0.8f ? p.planks() : p.trimPlanks();
                // auf dem Land liegt der Steg auf dem Boden, über dem Wasser auf Pfählen
                boolean post = rim && (t % 3 == 0 || t == length);
                if (post) {
                    VillageRoads.post(b, p, pos.getX(), y - 1, pos.getZ());
                }
                b.setWorld(pos, deck);
                VillageRoads.clearAbove(b, pos.getX(), y, pos.getZ(), 4);
                if (post && t > 1 && (t + (w > 0 ? 3 : 0)) % 6 == 0) {
                    // Poller, an denen die Boote festgemacht sind
                    b.setWorld(pos.above(), p.post(Direction.Axis.Y));
                }
            }
        }
        // die Plattform am Ende: Laternen, Fässer, das Netzgestell
        set(b, start, dir, side, length, -2, y + 1, p.post(Direction.Axis.Y));
        set(b, start, dir, side, length, -2, y + 2, p.fence());
        set(b, start, dir, side, length, -2, y + 3, p.lantern.defaultBlockState().setValue(LanternBlock.HANGING, false));
        set(b, start, dir, side, length, 2, y + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        set(b, start, dir, side, length - 1, 2, y + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, dir));
        set(b, start, dir, side, length - 1, 2, y + 2, Arch.slab(p.trim.slab(), SlabType.BOTTOM));
        set(b, start, dir, side, length, 0, y + 1, bench(dir.getOpposite()));
        // das Gestell: zwei Pfosten, ein Querbalken, daran das Netz
        for (int t = head; t <= head + 2; t += 2) {
            set(b, start, dir, side, t, -2, y + 1, p.fence());
            set(b, start, dir, side, t, -2, y + 2, p.fence());
        }
        set(b, start, dir, side, head + 1, -2, y + 1, Blocks.COBWEB.defaultBlockState());
        for (int t = head; t <= head + 2; t++) {
            set(b, start, dir, side, t, -2, y + 3, Arch.slab(p.trim.slab(), SlabType.BOTTOM));
        }
        set(b, start, dir, side, head + 1, -2, y + 2, Blocks.COBWEB.defaultBlockState());
        // Boote zu beiden Seiten
        BlockPos left = start.relative(dir, head - 3).relative(side, -4).subtract(b.origin);
        BlockPos right = start.relative(dir, head - 1).relative(side, 4).subtract(b.origin);
        VillageResidents.boat(b, left.getX(), left.getZ(), p.style);
        VillageResidents.boat(b, right.getX(), right.getZ(), p.style);
    }

    private static BlockState bench(Direction facing) {
        return io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.OAK_BENCH.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, facing);
    }

    private static void set(VillageBuilder b, BlockPos start, Direction dir, Direction side, int t, int w, int y, BlockState state) {
        b.setWorld(start.relative(dir, t).relative(side, w).atY(y), state);
    }
}
