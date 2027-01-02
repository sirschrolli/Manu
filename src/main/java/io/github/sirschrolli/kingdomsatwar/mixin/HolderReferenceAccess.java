package io.github.sirschrolli.kingdomsatwar.mixin;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Der Besitzer (die Registry) eines Registry-Eintrags – damit die End-Biome ihre Einträge aus derselben Registry holen. */
@Mixin(Holder.Reference.class)
public interface HolderReferenceAccess {
    @Accessor("owner")
    HolderOwner<?> kingdomsatwar$owner();
}
