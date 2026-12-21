package io.github.sirschrolli.kingdomsatwar.item;

import io.github.sirschrolli.kingdomsatwar.registry.Armory;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import java.util.List;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Lange Wurf- und Stichwaffen, die keine Speere von Minecraft sind (nicht im Tag {@code minecraft:spears} – sonst gälten für sie
 * deren Verzauberungen und Regeln), aber genauso in der Hand liegen: Ihr Modell für die Hand hat die Speerhaltung. Damit der Speer
 * nicht hinten im Boden steckt, hebt die Figur für sie den Arm wie für einen Speer (seit 1.0 Beta 12, im Client: SpearHoldClient).
 * Der Spieltest {@code held_like_model} prüft, dass jedes Modell mit Speerhaltung hier oder im Tag steht – und umgekehrt.
 */
public final class HeldLikeSpear {
    private HeldLikeSpear() {}

    /** Wurfspeer, Frostspeer und die Stahl-Hellebarde (eine Stangenwaffe, gehalten wie ein Speer). */
    public static List<Item> items() {
        return List.of(Knights.JAVELIN.get(), DungeonSpoils.FROST_SPEAR.get(), Armory.STEEL_HALBERD.get());
    }

    /** Ob die Figur diesen Gegenstand mit erhobenem Arm hält wie einen Speer (eigener Speer oder einer von Minecraft). */
    public static boolean posedLikeSpear(ItemStack stack) {
        return stack.is(ItemTags.SPEARS) || items().contains(stack.getItem());
    }
}
