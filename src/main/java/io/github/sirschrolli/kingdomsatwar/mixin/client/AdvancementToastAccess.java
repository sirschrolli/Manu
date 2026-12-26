package io.github.sirschrolli.kingdomsatwar.mixin.client;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Welchen Fortschritt eine Meldung oben rechts ankündigt. */
@Mixin(AdvancementToast.class)
public interface AdvancementToastAccess {
    @Accessor("advancement")
    AdvancementHolder kingdomsatwar$advancement();
}
