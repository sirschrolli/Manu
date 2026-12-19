package io.github.sirschrolli.kingdomsatwar.worldgen.realm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.war.RealmTowers;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

/**
 * Platzierung der Wachtürme an den Grenzen (seit 3.0.1): ein Turm, wo {@link RealmTowers} an einer Kreuzung von Grenze und Raster
 * einen vorsieht. Der Turm selbst steht ein Stück im Land des Reichs; das Bauwerk liest dort nach, wo genau.
 */
public record RealmTowerPlacement(int salt) implements StructurePlacement {
    public static final MapCodec<RealmTowerPlacement> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.INT.fieldOf("salt").forGetter(RealmTowerPlacement::salt)
    ).apply(instance, RealmTowerPlacement::new));

    @Override
    public boolean isStructureChunk(ChunkGeneratorStructureState state, int chunkX, int chunkZ) {
        return RealmTowers.at(state, chunkX, chunkZ) != null;
    }

    @Override
    public MapCodec<RealmTowerPlacement> codec() {
        return CODEC;
    }
}
