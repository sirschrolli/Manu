package io.github.sirschrolli.kingdomsatwar.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.sirschrolli.kingdomsatwar.client.advancement.AdvancementWindow;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zeichnet nur, was man im Fenster auch sieht: In den großen Reitern stehen Hunderte Symbole untereinander ({@link AdvancementWindow}). */
@Mixin(AdvancementWidget.class)
public abstract class AdvancementWidgetMixin {
    @Shadow
    @Final
    private int y;
    @Shadow
    @Final
    private List<AdvancementWidget> children;
    @Shadow
    private @Nullable AdvancementWidget parent;

    @WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
    private boolean kingdomsatwar$frameInView(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height) {
        return AdvancementWindow.inView(x, y);
    }

    @WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fakeItem(Lnet/minecraft/world/item/ItemStack;II)V"))
    private boolean kingdomsatwar$iconInView(GuiGraphicsExtractor graphics, ItemStack icon, int x, int y) {
        return AdvancementWindow.inView(x, y);
    }

    /** Die Linie vom Kopf zu einem Eintrag, wenn beide auf derselben Seite außerhalb des Fensters liegen. */
    @Inject(method = "extractConnectivity", at = @At("HEAD"), cancellable = true)
    private void kingdomsatwar$lineInView(GuiGraphicsExtractor graphics, int xo, int yo, boolean background, CallbackInfo info) {
        if (this.parent != null && this.children.isEmpty()) {
            int here = yo + this.y + 13;
            int there = yo + this.parent.getY() + 13;
            if (Math.max(here, there) < -1 || Math.min(here, there) > AdvancementsScreen.WINDOW_INSIDE_HEIGHT + 1) {
                info.cancel();
            }
        }
    }
}
