package io.github.sirschrolli.kingdomsatwar.mixin;

import io.github.sirschrolli.kingdomsatwar.advancement.AdvancementLayout;
import net.minecraft.advancements.AdvancementTree;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ordnet die großen Reiter der Fortschritte (seit 1.0 Beta 17) in Gruppen und Reihen ({@link AdvancementLayout}) – nachdem Minecraft alle
 * Fortschritte aufgestellt hat. Die Plätze schickt der Server den Spielern mit.
 */
@Mixin(AdvancementTree.class)
public abstract class AdvancementTreeMixin {
    @Inject(method = "repositionNodes", at = @At("TAIL"))
    private void kingdomsatwar$arrange(CallbackInfo ci) {
        AdvancementLayout.arrange((AdvancementTree) (Object) this);
    }
}
