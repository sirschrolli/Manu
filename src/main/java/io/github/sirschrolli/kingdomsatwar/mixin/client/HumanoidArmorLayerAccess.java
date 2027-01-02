package io.github.sirschrolli.kingdomsatwar.mixin.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Die Modelle der Rüstungen: Auch sie bekommen Gelenke (HeroMoves). */
@Mixin(HumanoidArmorLayer.class)
public interface HumanoidArmorLayerAccess {
    @Accessor("modelSet")
    ArmorModelSet<? extends HumanoidModel<?>> kingdomsatwar$modelSet();
}
