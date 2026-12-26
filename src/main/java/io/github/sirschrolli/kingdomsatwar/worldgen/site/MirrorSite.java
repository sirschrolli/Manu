package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.block.mirror.MirrorBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Mirrors;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der alte Spiegel (seit 3.2.2): auf einer kleinen Lichtung die Reste eines Pavillons – ein Boden aus bemoosten Steinziegeln, sechs
 * zerbrochene Säulen im Halbrund, Efeu, Kerzen auf den Stümpfen, ein umgestürztes Stück Gebälk –, und mitten darin, mit dem Rücken
 * zum Halbrund, der Spiegel in seinem goldenen Rahmen. Davor Maiglöckchen und Alliums, zu seinen Füßen zwei Amethyste. Wer
 * hineinblickt, tritt in sein Spiegelreich ({@link io.github.sirschrolli.kingdomsatwar.mirror.MirrorWorlds}).
 *
 * <p>Eigene Koordinaten: Mitte des Pavillons bei (0, 0, 0), y = 0 ist der erste freie Block über dem Boden; der Spiegel steht bei
 * (0, 0, −1) und blickt nach Süden (+z).
 */
final class MirrorSite {
    /** Der Spiegel (untere Hälfte). */
    static final BlockPos MIRROR = new BlockPos(0, 0, -1);
    /** Die Säulen: Winkel (Grad, 0 = Süden, im Uhrzeigersinn über Westen) und Höhe. */
    private static final int[][] PILLARS = {{60, 2}, {100, 4}, {140, 1}, {220, 3}, {260, 4}, {300, 1}};
    private static final double RING = 4.0;

    private MirrorSite() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 6, 3);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.MIRROR, 0, origin, rotation, seed, new int[0], box(origin, rotation));
    }

    static BoundingBox box(BlockPos origin, Rotation rotation) {
        return SitePiece.box(origin, rotation, -14, -12, -14, 14, 10, 14);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        Kit.pad(b, 7.5, Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState(), 9);
        floor(b);
        pillars(b);
        mirror(b);
        flowers(b);
    }

    /** Der Boden des Pavillons: bemooste und rissige Steinziegel, dazwischen Gras – ausgefranst am Rand. */
    private static void floor(VillageBuilder b) {
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                double d = Math.sqrt(x * x + z * z) + (b.noise(x, -7, z) - 0.5) * 1.4;
                if (d > 5.0 || d > 3.6 && b.chance(x, -1, z, 0.35f)) {
                    continue;
                }
                b.set(x, -1, z, Kit.weathered(b, x, -1, z, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(),
                        0.4f, Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 0.2f));
            }
        }
    }

    /** Sechs zerbrochene Säulen im Halbrund hinter dem Spiegel, Efeu daran, Kerzen auf den Stümpfen, ein Stück Gebälk im Gras. */
    private static void pillars(VillageBuilder b) {
        for (int[] p : PILLARS) {
            double a = Math.toRadians(p[0]);
            int x = (int) Math.round(Math.sin(a) * RING);
            int z = (int) Math.round(Math.cos(a) * RING);
            b.set(x, -1, z, Blocks.STONE_BRICKS.defaultBlockState());
            for (int y = 0; y < p[1]; y++) {
                BlockState stone = y == p[1] - 1 && p[1] >= 4 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState()
                        : Kit.weathered(b, x, y, z, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 0.45f,
                        Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 0.25f);
                b.set(x, y, z, stone);
            }
            // Efeu an der Außenseite
            Direction out = Math.abs(x) >= Math.abs(z) ? (x > 0 ? Direction.EAST : Direction.WEST) : (z > 0 ? Direction.SOUTH : Direction.NORTH);
            for (int y = 0; y < p[1] - 1; y++) {
                if (b.chance(x, y, z, 0.7f)) {
                    b.set(x + out.getStepX(), y, z + out.getStepZ(), Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(out.getOpposite()), true));
                }
            }
            // auf den Stümpfen Kerzen (sie brennen noch)
            if (p[1] <= 2) {
                int count = 1 + Math.floorMod(x * 3 + z, 3);
                b.set(x, p[1], z, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, count).setValue(CandleBlock.LIT, true));
            }
        }
        // ein Stück Gebälk liegt im Gras (neben der Säule, von der es fiel)
        b.set(5, 0, 2, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.WEST, Half.BOTTOM));
        b.set(6, 0, 2, VillageBuilder.slab(Blocks.MOSSY_STONE_BRICK_SLAB, SlabType.BOTTOM));
    }

    /** Der Spiegel: mit dem Rücken zum Halbrund, der Blick nach Süden; zu seinen Füßen zwei Amethyste. */
    private static void mirror(VillageBuilder b) {
        BlockState lower = Mirrors.ANCIENT_MIRROR.get().defaultBlockState().setValue(MirrorBlock.FACING, Direction.SOUTH)
                .setValue(MirrorBlock.HALF, DoubleBlockHalf.LOWER).setValue(MirrorBlock.CRACKED, false);
        b.set(MIRROR.getX(), MIRROR.getY() - 1, MIRROR.getZ(), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        b.set(MIRROR.getX(), MIRROR.getY(), MIRROR.getZ(), lower);
        b.set(MIRROR.getX(), MIRROR.getY() + 1, MIRROR.getZ(), lower.setValue(MirrorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int x : new int[] {-1, 1}) {
            b.set(x, -1, MIRROR.getZ(), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            b.set(x, 0, MIRROR.getZ(), Blocks.SMALL_AMETHYST_BUD.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
        }
    }

    /** Vor dem Spiegel Maiglöckchen, Alliums und Farn auf dem Rasen. */
    private static void flowers(VillageBuilder b) {
        BlockState[] flowers = {Blocks.LILY_OF_THE_VALLEY.defaultBlockState(), Blocks.ALLIUM.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState(),
                Blocks.FERN.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState()};
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d < 2.0 || d > 7.0 || !b.chance(x, 0, z, 0.28f) || !b.get(x, 0, z).isAir()
                        || !b.get(x, -1, z).is(Blocks.GRASS_BLOCK)) {
                    continue;
                }
                b.set(x, 0, z, flowers[Math.floorMod(x * 5 + z * 3, flowers.length)]);
            }
        }
    }
}
