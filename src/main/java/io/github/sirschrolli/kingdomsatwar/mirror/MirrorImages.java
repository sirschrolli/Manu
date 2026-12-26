package io.github.sirschrolli.kingdomsatwar.mirror;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Welche Gegenstände die Spiegelbilder aus dem Inventar eines Spielers nehmen (seit 3.2.2): seine gefährlichsten zuerst – die
 * schärfsten Waffen, dann Bogen, Armbrust und Dreizack, dann Werkzeuge, zuletzt irgendetwas anderes. Jedes Spiegelbild eines Saals
 * führt einen anderen Gegenstand (dann muss man zwischen ihnen wechseln); hat der Spieler nichts mehr, bleiben ihm leere Hände.
 */
public final class MirrorImages {
    private MirrorImages() {}

    /**
     * Wählt bis zu {@code count} verschiedene Gegenstände (fehlende sind leere Hände).
     *
     * @param exclude was die übrigen Spiegelbilder des Saals schon führen
     * @param ranged wenn möglich zuerst eine Fernwaffe (Bogen, Armbrust, Dreizack)
     */
    public static List<ItemStack> pick(Player player, int count, Set<Item> exclude, boolean ranged) {
        List<ItemStack> candidates = new ArrayList<>();
        Set<Item> seen = new HashSet<>(exclude);
        add(candidates, seen, player.getMainHandItem());
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            add(candidates, seen, stack);
        }
        add(candidates, seen, player.getOffhandItem());
        candidates.sort(Comparator.comparingDouble(MirrorImages::threat).reversed());
        List<ItemStack> out = new ArrayList<>();
        if (ranged) {
            for (ItemStack stack : candidates) {
                if (isRanged(stack)) {
                    out.add(stack.copyWithCount(1));
                    candidates.remove(stack);
                    break;
                }
            }
        }
        for (ItemStack stack : candidates) {
            if (out.size() >= count) {
                break;
            }
            out.add(stack.copyWithCount(1));
        }
        while (out.size() < count) {
            out.add(ItemStack.EMPTY);
        }
        return out;
    }

    private static void add(List<ItemStack> candidates, Set<Item> seen, ItemStack stack) {
        if (!stack.isEmpty() && seen.add(stack.getItem())) {
            candidates.add(stack);
        }
    }

    public static boolean isRanged(ItemStack stack) {
        return stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem || stack.getItem() instanceof TridentItem;
    }

    /** Wie gefährlich ein Gegenstand in der Hand eines Spiegelbilds ist. */
    static double threat(ItemStack stack) {
        double damage = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.MAINHAND);
        if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) {
            damage = Math.max(damage, 6.5);
        }
        if (damage > 0.0) {
            return 10.0 + damage;
        }
        // Werkzeuge (abnutzbar) vor allem anderen
        return stack.isDamageableItem() ? 2.0 : 1.0;
    }
}
