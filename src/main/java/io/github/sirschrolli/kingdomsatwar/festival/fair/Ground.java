package io.github.sirschrolli.kingdomsatwar.festival.fair;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.jspecify.annotations.Nullable;

/** Sucht auf einem Dorfplatz und rund herum ebene, freie Stellen für Tanzboden, Spiele und Gaukler (seit 2.0). Verändert wird dabei nichts. */
final class Ground {
    /** So viel höher oder tiefer als die Mitte des Dorfs darf ein Platz liegen (Dächer sind höher). */
    private static final int STEP = 2;

    private Ground() {}

    /** Ein Platz: die Mitte am Boden und wohin seine Vorderseite schaut (Viertelkreise). */
    record Plot(Vec3 at, int turn) {
        /** Der Kasten darüber, damit sich dort nichts anderes breitmacht. */
        AABB box(double width, double depth) {
            boolean along = this.turn % 2 != 0;
            double x = (along ? depth : width) / 2.0;
            double z = (along ? width : depth) / 2.0;
            return new AABB(this.at.x - x, this.at.y - 3.0, this.at.z - z, this.at.x + x, this.at.y + 5.0, this.at.z + z);
        }
    }

    /** Auf welcher Höhe man an dieser Stelle auf der Oberfläche steht ({@code Integer.MIN_VALUE}: gar nicht, oder es ist zu eng). */
    private static int floor(ServerLevel level, int x, int z, int around, int high) {
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return Integer.MIN_VALUE;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (Math.abs(y - around) > STEP) {
            return Integer.MIN_VALUE;
        }
        BlockPos at = new BlockPos(x, y, z);
        BlockState below = level.getBlockState(at.below());
        VoxelShape ground = below.getCollisionShape(level, at.below());
        if (ground.isEmpty() || ground.max(Direction.Axis.Y) < 0.9 || ground.max(Direction.Axis.Y) > 1.0 || below.getBlock() instanceof FarmlandBlock || !level.getFluidState(at).isEmpty()) {
            return Integer.MIN_VALUE;
        }
        for (int h = 0; h < high; h++) {
            BlockPos up = at.above(h);
            BlockState state = level.getBlockState(up);
            if (!clear(level, up, state)) {
                return Integer.MIN_VALUE;
            }
        }
        return y;
    }

    /** Ist hier nichts außer Luft, Gras, Blumen oder einem Teppich? (Auch durch ein Banner könnte man gehen – aber dort tanzt man nicht.) */
    private static boolean clear(ServerLevel level, BlockPos at, BlockState state) {
        return state.isAir() || state.getFluidState().isEmpty() && !(state.getBlock() instanceof CropBlock)
                && (state.canBeReplaced() || state.is(BlockTags.FLOWERS) || state.is(BlockTags.WOOL_CARPETS) || state.is(Blocks.MOSS_CARPET));
    }

    /** Ein Rechteck ({@code width} quer, {@code depth} nach vorn), dessen Vorderseite möglichst zur Mitte schaut ({@code null}: Es ist kein Platz). */
    static @Nullable Plot find(ServerLevel level, BlockPos center, int width, int depth, int high, double from, double to, List<AABB> taken, boolean anyway) {
        List<BlockPos> places = places(center, from, to);
        int around = center.getY() + 1;
        for (BlockPos place : places) {
            int facing = facing(center, place);
            for (int k = 0; k < (anyway ? 4 : 1); k++) {
                int turn = (facing + new int[] {0, 1, 3, 2}[k]) % 4;
                int y = flat(level, place, turn, width, depth, high, around);
                if (y == Integer.MIN_VALUE) {
                    continue;
                }
                Plot plot = new Plot(new Vec3(place.getX() + 0.5, y, place.getZ() + 0.5), turn);
                AABB box = plot.box(width, depth);
                if (taken.stream().noneMatch(box::intersects)) {
                    return plot;
                }
            }
        }
        return null;
    }

    private static List<BlockPos> places(BlockPos center, double from, double to) {
        List<BlockPos> places = new ArrayList<>();
        int reach = (int) Math.ceil(to);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double far = Math.sqrt(dx * dx + dz * dz);
                if (far >= from && far <= to) {
                    places.add(center.offset(dx, 1, dz));
                }
            }
        }
        // (nah beim Platz zuerst; gleich weite der Reihe nach rundherum, damit nicht alles auf einer Seite steht)
        places.sort(Comparator.comparingDouble(p -> Math.round(Math.sqrt(p.distSqr(center.above())) / 1.5) * 10.0 + (p.getX() * 7 + p.getZ() * 13 & 7) * 0.5));
        return places;
    }

    /** Von dort zur Mitte: der nächste Viertelkreis. */
    private static int facing(BlockPos center, BlockPos place) {
        double a = Math.atan2(-(center.getX() - place.getX()), center.getZ() - place.getZ());
        return Math.floorMod((int) Math.round(a / (Math.PI / 2.0)), 4);
    }

    private static int flat(ServerLevel level, BlockPos place, int turn, int width, int depth, int high, int around) {
        boolean along = turn % 2 != 0;
        int w = along ? depth : width;
        int d = along ? width : depth;
        int y = Integer.MIN_VALUE;
        // erst die Ecken: Meist scheitert es schon dort
        for (int[] c : new int[][] {{0, 0}, {w - 1, d - 1}, {w - 1, 0}, {0, d - 1}}) {
            int here = floor(level, place.getX() - w / 2 + c[0], place.getZ() - d / 2 + c[1], around, high);
            if (here == Integer.MIN_VALUE || y != Integer.MIN_VALUE && here != y) {
                return Integer.MIN_VALUE;
            }
            y = here;
        }
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < d; j++) {
                if (floor(level, place.getX() - w / 2 + i, place.getZ() - d / 2 + j, around, high) != y) {
                    return Integer.MIN_VALUE;
                }
            }
        }
        return y;
    }

    /** Ein runder Tanzboden ({@code null}: Es ist kein Platz). */
    static @Nullable Vec3 disc(ServerLevel level, BlockPos center, double radius, double to, List<AABB> taken) {
        int r = (int) Math.ceil(radius);
        int around = center.getY() + 1;
        for (BlockPos place : places(center, 0.0, to)) {
            int y = floor(level, place.getX(), place.getZ(), around, 3);
            if (y == Integer.MIN_VALUE || floor(level, place.getX() + r, place.getZ(), around, 3) != y || floor(level, place.getX() - r, place.getZ(), around, 3) != y
                    || floor(level, place.getX(), place.getZ() + r, around, 3) != y || floor(level, place.getX(), place.getZ() - r, around, 3) != y) {
                continue;
            }
            boolean flat = true;
            for (int dx = -r; dx <= r && flat; dx++) {
                for (int dz = -r; dz <= r && flat; dz++) {
                    flat = dx * dx + dz * dz > radius * radius || floor(level, place.getX() + dx, place.getZ() + dz, around, 3) == y;
                }
            }
            Vec3 at = new Vec3(place.getX() + 0.5, y, place.getZ() + 0.5);
            if (flat && taken.stream().noneMatch(new AABB(at, at).inflate(radius, 2.0, radius)::intersects)) {
                return at;
            }
        }
        return null;
    }
}
