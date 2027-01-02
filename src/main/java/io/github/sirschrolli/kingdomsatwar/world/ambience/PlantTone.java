package io.github.sirschrolli.kingdomsatwar.world.ambience;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Im Feenreich klingen die Pflanzen, wenn man an ihnen vorbeigeht (seit 2.0): Blumen läuten, Pilze brummen. Jede hat ihren eigenen Ton, der bleibt, und
 * weil alle aus derselben Leiter stammen, klingt ein Gang über die Wiese nie falsch.
 */
public enum PlantTone {
    FLOWER("plant_chime"),
    MUSHROOM("mushroom_hum");

    /** Halbtöne über dem Grundton: Pentatonik, da passt jeder zu jedem. */
    private static final int[] SCALE = {-5, -3, 0, 2, 4, 7, 9, 12};

    private final String sound;

    PlantTone(String sound) {
        this.sound = sound;
    }

    /** Der Einzelklang ({@code ambient.spot.*}). */
    public String sound() {
        return this.sound;
    }

    /** Was hier wächst ({@code null}: nichts, das klingt). */
    public static @Nullable PlantTone of(BlockState state) {
        if (state.isAir()) {
            return null;
        }
        if (state.is(BlockTags.FLOWERS)) {
            return FLOWER;
        }
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return name.contains("mushroom") || name.contains("fungus") || name.contains("shroom") && !name.contains("light") ? MUSHROOM : null;
    }

    /** Der Ton dieser Pflanze (als Tonhöhe, 1 = Grundton): hängt nur davon ab, wo sie steht. */
    public static float pitch(BlockPos pos) {
        long hash = pos.asLong() * 0x9E3779B97F4A7C15L;
        return (float) Math.pow(2.0, SCALE[(int) (hash >>> 61)] / 12.0);
    }
}
