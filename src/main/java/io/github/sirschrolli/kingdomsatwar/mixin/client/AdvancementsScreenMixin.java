package io.github.sirschrolli.kingdomsatwar.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.sirschrolli.kingdomsatwar.client.advancement.AdvancementWindow;
import io.github.sirschrolli.kingdomsatwar.client.advancement.CountedTab;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Die Reiter der Fortschritte stehen in fester Reihenfolge und nennen ihren Stand ({@link AdvancementWindow}). */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenMixin {
    @ModifyExpressionValue(method = "onAdvancementsUpdated", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/advancements/AdvancementTree;roots()Ljava/lang/Iterable;"))
    private Iterable<AdvancementNode> kingdomsatwar$order(Iterable<AdvancementNode> roots) {
        return AdvancementWindow.order(roots);
    }

    @WrapOperation(method = {"extractWindow", "extractTooltips"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/advancements/AdvancementTab;getTitle()Lnet/minecraft/network/chat/Component;"))
    private Component kingdomsatwar$count(AdvancementTab tab, Operation<Component> original) {
        return ((CountedTab) tab).kingdomsatwar$countedTitle(original.call(tab));
    }
}
