package io.github.sirschrolli.kingdomsatwar.mixin.client;

import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Wie weit ein Fortschritt im Fenster ist – für die Zeilen über den Gruppen. */
@Mixin(AdvancementWidget.class)
public interface AdvancementWidgetAccess {
    @Accessor("progress")
    @Nullable AdvancementProgress kingdomsatwar$progress();
}
