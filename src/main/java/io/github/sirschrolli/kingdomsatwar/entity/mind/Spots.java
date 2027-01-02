package io.github.sirschrolli.kingdomsatwar.entity.mind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Stellen, an denen ein Monster sucht, lauert oder in Deckung geht (seit 2.0). Es wird nie ein Block verändert und nie Welt nachgeladen. */
final class Spots {
    private Spots() {}

    /** Der Boden, auf dem es an dieser Stelle stehen könnte, bis {@code reach} Blöcke darüber oder darunter ({@code null}: kein Platz, Wasser, Lava, Abgrund). */
    static @Nullable Vec3 stand(ServerLevel level, Mob mob, double x, double y, double z, int reach) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(x, y + 0.5, z).mutable();
        int base = pos.getY();
        if (!level.hasChunkAt(pos)) {
            return null;
        }
        for (int i = 0; i <= reach * 2; i++) {
            pos.setY(base + ((i & 1) == 0 ? i / 2 : -(i + 1) / 2));
            BlockPos below = pos.below();
            BlockState ground = level.getBlockState(below);
            VoxelShape shape = ground.getCollisionShape(level, below);
            if (shape.isEmpty() || !level.getFluidState(pos).isEmpty() || level.getFluidState(below).is(FluidTags.LAVA)
                    || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                continue;
            }
            Vec3 at = new Vec3(pos.getX() + 0.5, below.getY() + shape.max(Direction.Axis.Y), pos.getZ() + 0.5);
            if (level.noCollision(mob, mob.getDimensions(mob.getPose()).makeBoundingBox(at).deflate(0.02))) {
                return at;
            }
        }
        return null;
    }

    /** Freie Sicht zwischen zwei Punkten (Blöcke mit Kollision versperren sie)? */
    static boolean clear(ServerLevel level, Vec3 from, Vec3 to, Mob mob) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS;
    }

    /** Steht es dort ganz verdeckt vor diesen Augen? */
    static boolean hidden(ServerLevel level, Vec3 eyes, Vec3 spot, Mob mob) {
        return !clear(level, eyes, spot.add(0.0, mob.getBbHeight() * 0.92, 0.0), mob) && !clear(level, eyes, spot.add(0.0, mob.getBbHeight() * 0.35, 0.0), mob);
    }

    /**
     * Wo es rings um die letzte Stelle nachsieht: am liebsten hinter Ecken (was von dort aus nicht zu sehen ist) und in der Richtung, in die er lief.
     */
    static List<Vec3> search(ServerLevel level, Mob mob, Vec3 center, Vec3 heading, int count) {
        RandomSource random = mob.getRandom();
        Vec3 eyes = center.add(0.0, 1.4, 0.0);
        Vec3 way = heading.multiply(1.0, 0.0, 1.0);
        way = way.lengthSqr() < 1.0e-4 ? Vec3.ZERO : way.normalize();
        List<Vec3> spots = new ArrayList<>();
        List<Double> marks = new ArrayList<>();
        double turn = random.nextDouble() * Mth.TWO_PI;
        for (int i = 0; i < 14; i++) {
            double a = turn + Mth.TWO_PI * i / 14.0;
            double r = 4.0 + random.nextDouble() * 6.0;
            Vec3 at = stand(level, mob, center.x + Math.cos(a) * r, center.y, center.z + Math.sin(a) * r, 3);
            if (at == null || mob.hasHome() && !mob.isWithinHome(at)) {
                continue;
            }
            Vec3 to = at.subtract(center).multiply(1.0, 0.0, 1.0);
            double mark = (hidden(level, eyes, at, mob) ? 2.0 : 0.0) + (to.lengthSqr() < 1.0e-4 ? 0.0 : way.dot(to.normalize()) * 1.4) + random.nextDouble();
            int place = 0;
            while (place < marks.size() && marks.get(place) >= mark) {
                place++;
            }
            spots.add(place, at);
            marks.add(place, mark);
        }
        List<Vec3> chosen = new ArrayList<>();
        for (Vec3 spot : spots) {
            if (chosen.size() >= count) {
                break;
            }
            if (chosen.stream().allMatch(c -> c.distanceToSqr(spot) > 12.0)) {
                chosen.add(spot);
            }
        }
        // der Reihe nach, von einem zum nächsten
        List<Vec3> ordered = new ArrayList<>();
        Vec3 from = mob.position();
        while (!chosen.isEmpty()) {
            Vec3 nearest = chosen.getFirst();
            for (Vec3 c : chosen) {
                if (c.distanceToSqr(from) < nearest.distanceToSqr(from)) {
                    nearest = c;
                }
            }
            ordered.add(nearest);
            chosen.remove(nearest);
            from = nearest;
        }
        return ordered;
    }

    /** Ein Versteck vor diesen Augen, zwischen {@code min} und {@code max} Blöcken davon entfernt und nicht zu weit von ihm ({@code null}: keines gefunden). */
    static @Nullable Vec3 hide(ServerLevel level, Mob mob, Vec3 eyes, double min, double max) {
        RandomSource random = mob.getRandom();
        List<Vec3> found = new ArrayList<>();
        for (int i = 0; i < 60 && found.size() < 4; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = 2.0 + random.nextDouble() * 13.0;
            Vec3 at = stand(level, mob, mob.getX() + Math.cos(a) * r, mob.getY(), mob.getZ() + Math.sin(a) * r, 4);
            if (at == null || mob.hasHome() && !mob.isWithinHome(at)) {
                continue;
            }
            double far = at.distanceTo(eyes);
            if (far < min || far > max || !hidden(level, eyes, at, mob)) {
                continue;
            }
            // nicht genau auf der Kante: Auch ein Stück weiter links und rechts muss es verdeckt sein
            Vec3 across = new Vec3(eyes.z - at.z, 0.0, at.x - eyes.x).normalize().scale(0.7);
            if (!hidden(level, eyes, at.add(across), mob) || !hidden(level, eyes, at.subtract(across), mob)) {
                continue;
            }
            found.add(at);
        }
        // das nächste, zu dem es auch wirklich einen Weg gibt
        found.sort(Comparator.comparingDouble(at -> at.distanceTo(mob.position()) + Math.abs(at.y - mob.getY()) * 2.0));
        for (Vec3 at : found) {
            if (reaches(mob, at)) {
                return at;
            }
        }
        return null;
    }

    /** Kommt es zu Fuß genau dorthin? */
    static boolean reaches(Mob mob, Vec3 at) {
        Path path = mob.getNavigation().createPath(BlockPos.containing(at), 0);
        return path != null && path.canReach();
    }

    /** Neben der Tür, durch die er verschwunden ist, auf der Seite, auf die es kommt ({@code null}: keine Tür in der Nähe, kein Platz daneben). */
    static @Nullable Vec3 besideDoor(ServerLevel level, Mob mob, Vec3 lost) {
        BlockPos center = BlockPos.containing(lost);
        if (!level.hasChunksAt(center.offset(-6, -2, -6), center.offset(6, 2, 6))) {
            return null;
        }
        BlockPos door = null;
        double least = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6, -2, -6), center.offset(6, 2, 6))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                double far = pos.distToCenterSqr(lost);
                if (far < least) {
                    least = far;
                    door = pos.immutable();
                }
            }
        }
        if (door == null) {
            return null;
        }
        Direction out = level.getBlockState(door).getValue(DoorBlock.FACING);
        Vec3 middle = Vec3.atBottomCenterOf(door);
        Vec3 normal = Vec3.atLowerCornerOf(out.getUnitVec3i());
        if (normal.dot(mob.position().subtract(middle)) < 0.0) {
            normal = normal.scale(-1.0);
        }
        // erst die Seite, auf der es steht; hat es ihn rings ums Haus gesucht, ist das womöglich die falsche
        for (Vec3 front : new Vec3[] {normal, normal.scale(-1.0)}) {
            Vec3 spot = beside(level, mob, middle.add(front), front);
            if (spot != null && reaches(mob, spot)) {
                return spot;
            }
        }
        return null;
    }

    private static @Nullable Vec3 beside(ServerLevel level, Mob mob, Vec3 step, Vec3 front) {
        Vec3 along = new Vec3(-front.z, 0.0, front.x).scale(mob.getRandom().nextBoolean() ? 1.0 : -1.0);
        for (double side : new double[] {1.7, -1.7, 2.6, -2.6}) {
            Vec3 at = step.add(along.scale(side));
            Vec3 spot = stand(level, mob, at.x, at.y, at.z, 1);
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }
}
