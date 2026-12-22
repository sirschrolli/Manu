package io.github.sirschrolli.kingdomsatwar.mixin.client;

import io.github.sirschrolli.kingdomsatwar.client.advancement.AdvancementWindow;
import io.github.sirschrolli.kingdomsatwar.client.advancement.CountedTab;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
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

/**
 * Ein Reiter der Fortschritte stellt seine Einträge erst auf, wenn man ihn ansieht. Die großen Reiter beginnen oben (Minecraft zeigt zuerst
 * die Mitte) und nennen über jeder Gruppe deren Namen ({@link AdvancementWindow}).
 */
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

    /** Einträge, die noch nicht aufgestellt sind. */
    @Unique
    private final List<AdvancementNode> kingdomsatwar$waiting = new ArrayList<>();
    @Unique
    private List<AdvancementWidget> kingdomsatwar$heads = List.of();

    @Shadow
    public abstract void addAdvancement(AdvancementNode node);

    @Override
    public void kingdomsatwar$later(AdvancementNode node) {
        this.kingdomsatwar$waiting.add(node);
    }

    @Override
    public Component kingdomsatwar$countedTitle(Component name) {
        return AdvancementWindow.title(name, this.widgets.values(), this.kingdomsatwar$waiting);
    }

    @Inject(method = "extractContents", at = @At("HEAD"))
    private void kingdomsatwar$fill(GuiGraphicsExtractor graphics, int windowLeft, int windowTop, CallbackInfo info) {
        if (this.kingdomsatwar$waiting.isEmpty()) {
            return;
        }
        Map<AdvancementHolder, AdvancementProgress> progress = AdvancementWindow.progress();
        for (AdvancementNode node : this.kingdomsatwar$waiting) {
            this.addAdvancement(node);
            AdvancementWidget widget = this.widgets.get(node.holder());
            AdvancementProgress reached = progress.get(node.holder());
            if (widget != null && reached != null) {
                widget.setProgress(reached);
            }
        }
        this.kingdomsatwar$waiting.clear();
        this.kingdomsatwar$heads = AdvancementWindow.heads(this.widgets.values());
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
        if (!this.kingdomsatwar$heads.isEmpty()) {
            AdvancementWindow.captions(graphics, this.kingdomsatwar$heads, Mth.floor(this.scrollX), Mth.floor(this.scrollY));
        }
    }
}
