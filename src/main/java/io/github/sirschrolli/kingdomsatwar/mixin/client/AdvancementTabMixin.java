package io.github.sirschrolli.kingdomsatwar.mixin.client;

import io.github.sirschrolli.kingdomsatwar.client.advancement.AdvancementWindow;
import io.github.sirschrolli.kingdomsatwar.client.advancement.CountedTab;
import java.util.List;
import java.util.Map;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Die großen Reiter beginnen oben (Minecraft zeigt zuerst die Mitte) und nennen über jeder Gruppe deren Namen ({@link AdvancementWindow}). */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabMixin implements CountedTab {
    @Shadow
    @Final
    private AdvancementWidget root;
    @Shadow
    @Final
    private Map<AdvancementHolder, AdvancementWidget> widgets;
    @Shadow
    private double scrollX;
    @Shadow
    private double scrollY;

    /** Die Köpfe der Gruppen und bei wie vielen Symbolen sie zuletzt gesucht wurden. */
    @Unique
    private List<AdvancementWidget> kingdomsatwar$heads = List.of();
    @Unique
    private int kingdomsatwar$searched = -1;

    @Override
    public Component kingdomsatwar$countedTitle(Component name) {
        return AdvancementWindow.title(name, this.widgets.values());
    }

    @Inject(method = "extractContents", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lnet/minecraft/client/gui/screens/advancements/AdvancementTab;centered:Z"))
    private void kingdomsatwar$startAtTop(GuiGraphicsExtractor graphics, int windowLeft, int windowTop, CallbackInfo info) {
        if (AdvancementWindow.isOurs(this.root)) {
            this.scrollY = 0.0;
        }
    }

    @Inject(method = "extractContents", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix3x2fStack;popMatrix()Lorg/joml/Matrix3x2fStack;"))
    private void kingdomsatwar$captions(GuiGraphicsExtractor graphics, int windowLeft, int windowTop, CallbackInfo info) {
        if (this.kingdomsatwar$searched != this.widgets.size()) {
            this.kingdomsatwar$searched = this.widgets.size();
            this.kingdomsatwar$heads = AdvancementWindow.heads(this.widgets.values());
        }
        if (!this.kingdomsatwar$heads.isEmpty()) {
            AdvancementWindow.captions(graphics, this.kingdomsatwar$heads, Mth.floor(this.scrollX), Mth.floor(this.scrollY));
        }
    }
}
