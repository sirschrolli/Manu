package io.github.sirschrolli.kingdomsatwar.client.advancement;

import net.minecraft.advancements.AdvancementNode;
import net.minecraft.network.chat.Component;

/** Was jeder Reiter der Fortschritte zusätzlich kann (über ein Mixin): seine Einträge erst aufstellen, wenn man ihn ansieht, und seinen Stand nennen. */
public interface CountedTab {
    /** Merkt sich einen Eintrag; aufgestellt wird er erst, wenn der Reiter zu sehen ist. */
    void kingdomsatwar$later(AdvancementNode node);

    /** Der Name des Reiters mit seinem Stand („Bestiarium 42/364“). */
    Component kingdomsatwar$countedTitle(Component name);
}
