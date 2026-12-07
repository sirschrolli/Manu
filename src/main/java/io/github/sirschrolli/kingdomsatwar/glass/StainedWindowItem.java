package io.github.sirschrolli.kingdomsatwar.glass;

import io.github.sirschrolli.kingdomsatwar.registry.Glassworks;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/**
 * Das Buntglasfenster als Gegenstand (seit 3.2.14): Muster und Farben liegen im {@code block_state} – beim Setzen gehen sie in den
 * Block über, beim Abbauen kommen sie zurück (Beutetabelle mit {@code copy_state}). Der Name nennt das Muster, die Zeile darunter
 * die beiden Farben.
 */
public class StainedWindowItem extends BlockItem {
    public StainedWindowItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    /** Ein Stapel Fenster in Muster und Farben. */
    public static ItemStack of(WindowPattern pattern, DyeColor ground, DyeColor figure, int count) {
        ItemStack stack = new ItemStack(Glassworks.STAINED_WINDOW_ITEM.get(), count);
        stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(StainedWindowBlock.PATTERN, pattern)
                .with(StainedWindowBlock.GROUND, ground).with(StainedWindowBlock.FIGURE, figure));
        return stack;
    }

    /** Ein Fenster in den Farben, in denen es im Kreativ-Tab liegt. */
    public static ItemStack of(WindowPattern pattern) {
        return of(pattern, pattern.ground(), pattern.figure(), 1);
    }

    public static WindowPattern pattern(ItemStack stack) {
        BlockItemStateProperties props = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        WindowPattern pattern = props.get(StainedWindowBlock.PATTERN);
        return pattern != null ? pattern : WindowPattern.ROSE;
    }

    public static DyeColor ground(ItemStack stack) {
        BlockItemStateProperties props = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        DyeColor color = props.get(StainedWindowBlock.GROUND);
        return color != null ? color : pattern(stack).ground();
    }

    public static DyeColor figure(ItemStack stack) {
        BlockItemStateProperties props = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        DyeColor color = props.get(StainedWindowBlock.FIGURE);
        return color != null ? color : pattern(stack).figure();
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("block.kingdomsatwar.stained_window." + pattern(stack).id());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, builder, flag);
        builder.accept(Component.translatable("item.kingdomsatwar.stained_window.colors",
                Component.translatable("color.minecraft." + ground(stack).getName()),
                Component.translatable("color.minecraft." + figure(stack).getName())).withStyle(ChatFormatting.GRAY));
    }
}
