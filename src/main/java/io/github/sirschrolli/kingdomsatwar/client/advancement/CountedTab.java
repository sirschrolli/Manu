package io.github.sirschrolli.kingdomsatwar.client.advancement;

import net.minecraft.network.chat.Component;

/** Ein Reiter der Fortschritte, der sagen kann, wie viel in ihm schon erreicht ist (trägt jeder Reiter von Minecraft, über ein Mixin). */
public interface CountedTab {
    Component kingdomsatwar$countedTitle(Component name);
}
