package io.github.sirschrolli.kingdomsatwar.mixin;

import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Wie häufig ein Bauwerk auf seinem Raster wirklich steht (das Feld ist verborgen) – danach richtet sich seine Rangfolge. */
@Mixin(AbstractSpreadingStructurePlacement.class)
public interface SpreadingPlacementAccess {
    @Accessor("frequency")
    float kingdomsatwar$frequency();
}
