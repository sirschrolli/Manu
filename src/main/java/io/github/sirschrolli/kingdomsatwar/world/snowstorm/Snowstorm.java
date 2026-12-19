package io.github.sirschrolli.kingdomsatwar.world.snowstorm;

import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.github.sirschrolli.kingdomsatwar.world.sandstorm.Sandstorm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Schneestürme (seit 3.4.3): Auf den Gletschern der Frostgipfel, den Eis- und Zackengipfeln, an den verschneiten Hängen und bei den
 * Eiszapfen schneit es nicht einfach – wenn es dort schneit, stürmt es. Die Sicht reicht nur ein paar Blöcke weit (den weißen Dunst,
 * die Flocken, die mit dem Wind vorbeischießen, und das Heulen zeichnet der Client, siehe {@code SnowstormClient}); der Wind weht aus
 * derselben Richtung wie über die Wüste ({@link Sandstorm#wind}). Im Sturm sind die Yetis unterwegs – auch am Tag – und schneller als
 * sonst.
 */
public final class Snowstorm {
    private Snowstorm() {}

    /** Tobt an dieser Stelle ein Schneesturm? Es schneit, die Stelle liegt im Freien (nicht tief unter Dach oder Fels), auf den Gipfeln. */
    public static boolean at(Level level, BlockPos pos) {
        if (!Sandstorm.raging(level) || pos.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) - 3) {
            return false;
        }
        Holder<Biome> biome = level.getBiome(pos);
        return biome.is(ModTags.Biomes.HAS_SNOWSTORMS) && biome.value().coldEnoughToSnow(pos, level.getSeaLevel());
    }
}
