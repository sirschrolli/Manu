package io.github.sirschrolli.kingdomsatwar.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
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

/**
 * Die Reiter der Fortschritte stehen in fester Reihenfolge und nennen ihren Stand ({@link AdvancementWindow}). Und das Fenster geht schnell
 * auf: Die Einträge eines Reiters (über zweitausend sind es zusammen, jeder mit umbrochenem Text) werden erst aufgestellt, wenn man ihn ansieht.
 */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenMixin {
    @ModifyExpressionValue(method = "onAdvancementsUpdated", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/advancements/AdvancementTree;roots()Ljava/lang/Iterable;"))
    private Iterable<AdvancementNode> kingdomsatwar$order(Iterable<AdvancementNode> roots) {
        return AdvancementWindow.order(roots);
    }

    @WrapWithCondition(method = "onAdvancementsUpdated", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/advancements/AdvancementTab;addAdvancement(Lnet/minecraft/advancements/AdvancementNode;)V"))
    private boolean kingdomsatwar$later(AdvancementTab tab, AdvancementNode node) {
        ((CountedTab) tab).kingdomsatwar$later(node);
        return false;
    }

    @WrapOperation(method = {"extractWindow", "extractTooltips"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/advancements/AdvancementTab;getTitle()Lnet/minecraft/network/chat/Component;"))
    private Component kingdomsatwar$count(AdvancementTab tab, Operation<Component> original) {
        return ((CountedTab) tab).kingdomsatwar$countedTitle(original.call(tab));
    }
}
