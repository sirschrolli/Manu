package io.github.sirschrolli.kingdomsatwar.client.renderer.festival;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Die Teile der Spiele auf dem Dorffest (seit 2.0): Modelle aus tools/kueche/rummel.py, gezeigt wie Gegenstände – im Spiel gibt es sie nicht. Die Mitte eines Modells liegt im Ursprung. */
public final class FairParts {
    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    private FairParts() {}

    private static ItemStack stack(String name) {
        return STACKS.computeIfAbsent(name, key -> {
            ItemStack stack = new ItemStack(Items.STICK);
            stack.set(DataComponents.ITEM_MODEL, KingdomsAtWar.id("fair/" + key));
            return stack;
        });
    }

    public static ItemStackRenderState part(ItemModelResolver items, String name, Level level) {
        ItemStackRenderState state = new ItemStackRenderState();
        items.updateForTopItem(state, stack(name), ItemDisplayContext.NONE, level, null, 0);
        return state;
    }
}
