package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Stützmauern (seit 1.0 Beta 17): Wo ein Haus, ein Platz oder ein Weg in den Hang schneidet, stand früher nackte Erde senkrecht da. Jetzt
 * hält eine Trockenmauer den Hang, und obenauf wächst weiter Gras – so bekommt ein Dorf am Hang seine Terrassen.
 */
final class VillageTerraces {
    /** Höher wird keine Mauer (dahinter steht dann der Fels). */
    private static final int MOST = 7;

    private VillageTerraces() {}

    /**
     * Die Spalte neben einem Einschnitt, dessen Boden auf Höhe {@code level} liegt (Weltkoordinaten): Ragt das Land dort mindestens zwei
     * Blöcke darüber hinaus, wird seine Stirnseite gemauert. Was kein gewachsener Boden ist (ein Haus, ein Weg), bleibt.
     */
    static void face(VillageBuilder b, VillagePalette p, int x, int level, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int height = 0;
        while (height <= MOST) {
            pos.set(x, level + 1 + height, z);
            if (!b.inside(pos) || !earth(b.level.getBlockState(pos))) {
                break;
            }
            height++;
        }
        if (height < 2) {
            return;
        }
        for (int k = 0; k < (height > MOST ? height : height - 1); k++) {
            b.setWorld(new BlockPos(x, level + 1 + k, z), stone(b, p, x, level + 1 + k, z));
        }
    }

    /** Mauert ringsum die Einschnitte eines Grundstücks von {@code width} × {@code depth} Blöcken (Gebäude-Koordinaten, Boden bei y = 0). */
    static void around(VillageBuilder b, VillagePalette p, int width, int depth) {
        for (int x = -1; x <= width; x++) {
            for (int z = -1; z <= depth; z++) {
                if ((x == -1 || x == width || z == depth) && z >= 0) {
                    BlockPos at = b.world(x, 0, z);
                    face(b, p, at.getX(), at.getY(), at.getZ());
                }
            }
        }
    }

    private static BlockState stone(VillageBuilder b, VillagePalette p, int x, int y, int z) {
        float n = VillageRoads.noise(b, x * 31 + y, z * 17 - y);
        return switch (p.style) {
            case CLAY -> n < 0.25f ? Blocks.SANDSTONE.defaultBlockState() : p.stone();
            default -> n < 0.4f ? p.stoneAlt() : n < 0.6f ? Blocks.COBBLESTONE.defaultBlockState()
                    : n < 0.8f ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : p.stone();
        };
    }

    private static boolean earth(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.SANDSTONE) || state.is(Blocks.CLAY) || state.is(BlockTags.TERRACOTTA);
    }
}
