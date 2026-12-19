package io.github.sirschrolli.kingdomsatwar.economy.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.Rotation;
import org.jspecify.annotations.Nullable;

/**
 * Das Raster der Burgbausteine (seit 3.2.0): Um das Stadtbanner liegt ein Gitter mit {@link #PITCH} Blöcken Abstand. Türme
 * stehen auf den Kreuzungen, Mauerstücke und Torhäuser auf den Kanten dazwischen (genau siebzehn Blöcke zwischen zwei Türmen).
 * Wohin man den Burgplan auch legt, er rastet auf der nächsten passenden Stelle ein; Mauern und Tore kehren ihre Innenseite
 * (vorn, mit Treppe und Torflügeln) zum Banner und die Zinnen nach außen, Türme ihre Tür zum Banner (Ecktürme, an deren
 * Innenseiten die Mauern stoßen, haben ihre Pforte nach draußen). Alle Bausteine einer Siedlung stehen auf derselben Höhe – der
 * des ersten.
 */
public final class CastleGrid {
    /** Abstand zweier Kreuzungen (Türme sind sieben breit, dazwischen bleiben siebzehn Blöcke Mauer). */
    public static final int PITCH = 24;

    private CastleGrid() {}

    /** Wo ein Baustein steht und wie er gedreht ist. */
    public record Spot(BlockPos origin, Rotation rotation) {}

    /**
     * Was ein Burgplan über das Raster seiner Siedlung weiß (für die Vorschau beim Halten): die Mitte (das Stadtbanner) und –
     * sobald der erste Baustein steht – die Höhe der Burg.
     */
    public record Stamp(BlockPos anchor, Optional<Integer> level) {
        public static final Codec<Stamp> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("anchor").forGetter(Stamp::anchor),
                Codec.INT.optionalFieldOf("level").forGetter(Stamp::level)
        ).apply(i, Stamp::new));
        public static final StreamCodec<ByteBuf, Stamp> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Stamp::anchor,
                ByteBufCodecs.optional(ByteBufCodecs.VAR_INT), Stamp::level,
                Stamp::new);
    }

    /** Steht der Baustein auf einer Kreuzung (ein Turm) oder auf einer Kante (Mauer, Torhaus)? */
    public static boolean tower(int design) {
        return design == CastleDesigns.SQUARE_TOWER || design == CastleDesigns.ROUND_TOWER;
    }

    /** Das Raster einer Siedlung: das Banner und die Höhe ihrer Burg (wenn schon ein Baustein steht oder gebaut wird). */
    public static Stamp stamp(Town town) {
        Integer level = level(town);
        return new Stamp(town.banner(), Optional.ofNullable(level));
    }

    /** Auf welcher Höhe die Burg einer Siedlung steht ({@code null}: noch kein Baustein). */
    public static @Nullable Integer level(Town town) {
        for (Town.Building b : town.buildings()) {
            if (b.type() == BuildingType.CASTLE) {
                return b.origin().getY();
            }
        }
        for (Town.Project p : town.projects()) {
            if (p.type == BuildingType.CASTLE) {
                return p.origin.getY();
            }
        }
        return null;
    }

    /**
     * Wo der Baustein {@code design} einrastet, wenn man auf {@code at} zielt (den Platz über dem angeklickten Block):
     * Türme auf der nächsten Kreuzung, Mauern und Tore auf der nächsten Kante. Höhe: {@code level} oder die des Klicks. Wer
     * zuschaut ({@code viewerX}, {@code viewerZ}), entscheidet nur, wenn das Banner selbst auf der Linie liegt.
     */
    public static Spot snap(int design, BlockPos at, BlockPos anchor, @Nullable Integer level, double viewerX, double viewerZ) {
        int y = level != null ? level : at.getY();
        int dx = at.getX() - anchor.getX();
        int dz = at.getZ() - anchor.getZ();
        if (tower(design)) {
            int i = Math.round(dx / (float) PITCH);
            int j = Math.round(dz / (float) PITCH);
            BlockPos origin = new BlockPos(anchor.getX() + i * PITCH, y, anchor.getZ() + j * PITCH);
            Direction toViewer = Direction.getApproximateNearest(viewerX - origin.getX(), 0.0, viewerZ - origin.getZ());
            return new Spot(origin, rotation(inward(i, j, toViewer)));
        }
        // die nächste Kante: entlang x (Mitte bei i·24 + 12, j·24) oder entlang z (Mitte bei i·24, j·24 + 12)
        int ix = Math.floorDiv(dx, PITCH);
        int jx = Math.round(dz / (float) PITCH);
        int iz = Math.round(dx / (float) PITCH);
        int jz = Math.floorDiv(dz, PITCH);
        long alongX = sq(dx - (ix * PITCH + PITCH / 2)) + sq(dz - jx * PITCH);
        long alongZ = sq(dx - iz * PITCH) + sq(dz - (jz * PITCH + PITCH / 2));
        if (alongX <= alongZ) {
            BlockPos origin = new BlockPos(anchor.getX() + ix * PITCH + PITCH / 2, y, anchor.getZ() + jx * PITCH);
            Direction toViewer = viewerZ < origin.getZ() + 0.5 ? Direction.NORTH : Direction.SOUTH;
            return new Spot(origin, rotation(inward(0, jx, toViewer)));
        }
        BlockPos origin = new BlockPos(anchor.getX() + iz * PITCH, y, anchor.getZ() + jz * PITCH + PITCH / 2);
        Direction toViewer = viewerX < origin.getX() + 0.5 ? Direction.WEST : Direction.EAST;
        return new Spot(origin, rotation(inward(iz, 0, toViewer)));
    }

    private static long sq(long v) {
        return v * v;
    }

    /**
     * Wohin die Vorderseite zeigt: zum Banner (über die längere Achse); liegt der Baustein auf der Mitte selbst, zum Zuschauer.
     * Ecktürme (gleich weit nach beiden Seiten) tragen an beiden Innenseiten Mauern – ihre Pforte geht nach draußen.
     */
    static Direction inward(int i, int j, Direction fallback) {
        if (i == 0 && j == 0) {
            return fallback;
        }
        if (Math.abs(i) > Math.abs(j)) {
            return i > 0 ? Direction.WEST : Direction.EAST;
        }
        if (Math.abs(j) > Math.abs(i)) {
            return j > 0 ? Direction.NORTH : Direction.SOUTH;
        }
        return j > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    /** Die Drehung, bei der die Vorderseite eines Plans (−z) nach {@code front} zeigt. */
    static Rotation rotation(Direction front) {
        return switch (front) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }
}
