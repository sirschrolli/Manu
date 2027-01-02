package io.github.sirschrolli.kingdomsatwar.world.ambience;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Wo eine Stimme sitzt (seit 2.0): im echten Baum, am echten Ufer, an einer Blume … {@link #find} sucht in der Umgebung einen solchen Platz.
 * Gibt es keinen, bleibt es still – in einer Gegend ohne Bäume singt keine Amsel aus der Luft.
 */
public enum Habitat {
    /** In der Krone eines Baumes. */
    TREE(36),
    /** Am Stamm eines Baumes (Specht, Eichhörnchen, knarrendes Holz). */
    TRUNK(40),
    /** In einer verschneiten Krone. */
    SNOWY_TREE(36),
    /** Im hohen Gras, Schilf oder Gebüsch. */
    BUSH(40),
    /** Auf einer Wiese. */
    GRASS(24),
    /** An einer Blume. */
    FLOWER(90),
    /** An Land, gleich neben dem Wasser. */
    SHORE(80),
    /** Auf dem Wasser. */
    WATER(24),
    /** Auf Eis. */
    ICE(30),
    /** Auf nacktem Fels. */
    ROCK(30),
    /** Auf Sand oder Kies. */
    SAND(24),
    /** Irgendwo auf dem Boden, nicht im Wasser. */
    GROUND(8),
    /** Der höchste Punkt in der Nähe: Baumspitze, Dach, Fels (Krähen, Möwen, Tauben). */
    PERCH(1),
    /** Hoch in der Luft. */
    SKY(1),
    /** Weit weg: Nur die Richtung zählt. */
    HORIZON(1),
    /** Irgendwo ringsum. */
    ANY(1),
    /** Tief unter den Füßen. */
    BELOW(1),
    /** Von unter Wasser aus: oben, wo das Wasser aufhört. */
    SURFACE(12);

    private final int tries;

    Habitat(int tries) {
        this.tries = tries;
    }

    /** Sucht {@code near} bis {@code far} Blöcke um das Ohr einen passenden Platz; {@code null}: Hier gibt es keinen. */
    public @Nullable Vec3 find(Level level, Vec3 ear, int near, int far, RandomSource random) {
        if (this == PERCH) {
            return perch(level, ear, near, far, random);
        }
        for (int i = 0; i < this.tries; i++) {
            Vec3 spot = this.at(level, ear, column(ear, near, far, random), random);
            // sehr viel höher oder tiefer (die Schlucht nebenan, die Insel darunter) hört man ihn nicht
            if (spot != null && (this == BELOW || this == SURFACE || Math.abs(spot.y - ear.y) < 30.0)) {
                return spot;
            }
        }
        return null;
    }

    /**
     * Ein Platz auf dem Boden in einer Welt mit Decke (Nether), wo die Höhenkarte nur die Decke kennt: von Ohrhöhe aus nach unten gesucht.
     * {@code null}: Dort ist keiner.
     */
    public static @Nullable Vec3 floor(Level level, Vec3 ear, int near, int far, RandomSource random) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 6; i++) {
            BlockPos column = column(ear, near, far, random);
            if (!level.hasChunk(column.getX() >> 4, column.getZ() >> 4)) {
                continue;
            }
            boolean air = false;
            for (int y = Mth.floor(ear.y) + 8; y > ear.y - 24.0; y--) {
                pos.set(column.getX(), y, column.getZ());
                BlockState state = level.getBlockState(pos);
                boolean open = state.isAir();
                if (!open && air) {
                    return new Vec3(pos.getX() + 0.5, y + 1.2, pos.getZ() + 0.5);
                }
                air = open;
            }
        }
        return null;
    }

    /** Sitzt hier ein Tier, das wegfliegt oder verstummt, wenn man ihm zu nahe kommt? */
    public boolean shy() {
        return switch (this) {
            case TREE, TRUNK, BUSH, GRASS, SHORE, WATER, PERCH -> true;
            default -> false;
        };
    }

    /** Gibt es diesen Platz auch in Räumen und Höhlen? */
    public boolean anywhere() {
        return this == ANY || this == GROUND || this == HORIZON || this == BELOW || this == SURFACE;
    }

    /** Eine zufällige Säule im Ring (gleichmäßig über die Fläche). */
    private static BlockPos column(Vec3 ear, int near, int far, RandomSource random) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double way = Math.sqrt(Mth.lerp(random.nextDouble(), (double) near * near, (double) far * far));
        return BlockPos.containing(ear.x + Math.cos(angle) * way, ear.y, ear.z + Math.sin(angle) * way);
    }

    private static @Nullable Vec3 perch(Level level, Vec3 ear, int near, int far, RandomSource random) {
        Vec3 best = null;
        for (int i = 0; i < 14; i++) {
            BlockPos at = column(ear, near, far, random);
            if (level.hasChunk(at.getX() >> 4, at.getZ() >> 4)) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
                boolean wet = level.getFluidState(new BlockPos(at.getX(), top - 1, at.getZ())).is(FluidTags.WATER);
                if (!wet && top < ear.y + 44.0 && (best == null || top > best.y)) {
                    best = new Vec3(at.getX() + 0.5, top + 0.4, at.getZ() + 0.5);
                }
            }
        }
        return best;
    }

    private @Nullable Vec3 at(Level level, Vec3 ear, BlockPos column, RandomSource random) {
        int x = column.getX();
        int z = column.getZ();
        boolean known = level.hasChunk(x >> 4, z >> 4);
        if (this == ANY) {
            return new Vec3(x + 0.5, ear.y - 1.0 + random.nextDouble() * 4.0, z + 0.5);
        }
        if (this == BELOW) {
            return new Vec3(ear.x + (x - ear.x) * 0.4, ear.y - 10.0 - random.nextDouble() * 14.0, ear.z + (z - ear.z) * 0.4);
        }
        if (this == SURFACE) {
            return known ? surface(level, x, Mth.floor(ear.y), z) : null;
        }
        int top = known ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1 : Mth.floor(ear.y) - 2;
        if (this == SKY) {
            return new Vec3(x + 0.5, Math.max(ear.y, Math.min(top, ear.y + 20.0)) + 12.0 + random.nextDouble() * 18.0, z + 0.5);
        }
        if (this == HORIZON) {
            return new Vec3(x + 0.5, Mth.clamp(top + 2.0, ear.y - 20.0, ear.y + 20.0), z + 0.5);
        }
        if (!known) {
            return null;
        }
        BlockPos pos = new BlockPos(x, top, z);
        BlockState state = level.getBlockState(pos);
        boolean water = state.getFluidState().is(FluidTags.WATER);
        Vec3 above = new Vec3(x + 0.5, top + 1.2, z + 0.5);
        return switch (this) {
            case TREE -> state.is(BlockTags.LEAVES) ? new Vec3(x + 0.5, top + 0.5 - random.nextInt(3), z + 0.5) : null;
            case SNOWY_TREE -> state.is(BlockTags.LEAVES) && Matter.of(level.getBlockState(pos.above())) == Matter.SNOW ? above : null;
            case TRUNK -> state.is(BlockTags.LEAVES) ? trunk(level, pos) : null;
            case BUSH -> water ? null : plant(level, x, z);
            case GRASS -> !water && (state.is(Blocks.GRASS_BLOCK) || Matter.of(state) == Matter.EARTH || plant(level, x, z) != null) ? above : null;
            case FLOWER -> flower(level, x, z);
            case SHORE -> !water && besideWater(level, pos) ? above : null;
            case WATER -> water ? new Vec3(x + 0.5, top + 0.9, z + 0.5) : null;
            case ICE -> Matter.of(state) == Matter.ICE ? above : null;
            case ROCK -> !water && Matter.of(state) == Matter.ROCK ? above : null;
            case SAND -> !water && Matter.of(state) == Matter.SAND ? above : null;
            case GROUND -> water ? null : above;
            default -> null;
        };
    }

    /** Die Wasseroberfläche (oder das Eis darauf) über dieser Stelle; {@code null}: Dort ist gar kein Wasser. */
    private static @Nullable Vec3 surface(Level level, int x, int y, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
        for (int up = 0; up < 48; up++) {
            pos.setY(y + up);
            if (!level.getFluidState(pos).is(FluidTags.WATER)) {
                return up == 0 ? null : new Vec3(x + 0.5, y + up + 0.1, z + 0.5);
            }
        }
        return null;
    }

    /** Der Stamm unter dieser Krone. */
    private static @Nullable Vec3 trunk(Level level, BlockPos crown) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int down = 2; down <= 8; down += 2) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    pos.set(crown.getX() + dx, crown.getY() - down, crown.getZ() + dz);
                    if (level.getBlockState(pos).is(BlockTags.LOGS)) {
                        return new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                    }
                }
            }
        }
        return null;
    }

    private static @Nullable Vec3 plant(Level level, int x, int z) {
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        BlockPos pos = new BlockPos(x, surface, z);
        return Matter.of(level.getBlockState(pos)) == Matter.PLANT ? new Vec3(x + 0.5, surface + 0.6, z + 0.5) : null;
    }

    private static @Nullable Vec3 flower(Level level, int x, int z) {
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        return level.getBlockState(new BlockPos(x, surface, z)).is(BlockTags.FLOWERS) ? new Vec3(x + 0.5, surface + 0.8, z + 0.5) : null;
    }

    private static boolean besideWater(Level level, BlockPos ground) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int x = ground.getX() + side.getStepX() * 2;
            int z = ground.getZ() + side.getStepZ() * 2;
            if (level.hasChunk(x >> 4, z >> 4)) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
                if (Math.abs(top - ground.getY()) <= 2 && level.getFluidState(new BlockPos(x, top, z)).is(FluidTags.WATER)) {
                    return true;
                }
            }
        }
        return false;
    }
}
