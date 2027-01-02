package io.github.sirschrolli.kingdomsatwar.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.sirschrolli.kingdomsatwar.client.arms.CrackedArmor;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.ClientHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Jede Rüstung, die gezeichnet wird, fragt hier nach ihrem Bild: Ist sie mitgenommen, bekommt sie eines mit Rissen (seit 2.0, siehe {@link CrackedArmor}). */
@Mixin(ClientHooks.class)
public abstract class ArmorTextureMixin {
    @ModifyReturnValue(method = "getArmorTexture", at = @At("RETURN"))
    private static Identifier kingdomsatwar$cracks(Identifier texture, ItemStack armor, EquipmentClientInfo.LayerType type, EquipmentClientInfo.Layer layer, Identifier usual) {
        return CrackedArmor.texture(armor, texture);
    }
}
