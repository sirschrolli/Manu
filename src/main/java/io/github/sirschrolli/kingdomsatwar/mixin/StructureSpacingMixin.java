package io.github.sirschrolli.kingdomsatwar.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.sirschrolli.kingdomsatwar.worldgen.StructureSpacing;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Bauwerke halten Abstand voneinander (seit 1.0 Beta 17): Hat ein Bauwerk nach seinem eigenen Raster einen Platz, fragt es hier noch den
 * {@link StructureSpacing Abstandswächter}, ob nicht ein wichtigeres zu nah steht.
 */
@Mixin(AbstractSpreadingStructurePlacement.class)
public abstract class StructureSpacingMixin {
    @ModifyReturnValue(method = "isStructureChunk", at = @At("RETURN"))
    private boolean kingdomsatwar$keepDistance(boolean original, ChunkGeneratorStructureState state, int sourceX, int sourceZ) {
        return original && StructureSpacing.allowed(state, (AbstractSpreadingStructurePlacement) (Object) this, sourceX, sourceZ);
    }
}
