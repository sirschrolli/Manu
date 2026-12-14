package io.github.sirschrolli.kingdomsatwar.rune;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Ein Runenstein (seit 3.6.0): eine flache Steinscheibe mit einer eingeritzten, glimmenden Rune. An der Runenschmiede setzt man ihn
 * in eine Waffe oder ein Rüstungsteil.
 */
public class RuneStoneItem extends Item {
    private final Rune rune;

    public RuneStoneItem(Rune rune, Item.Properties properties) {
        super(properties);
        this.rune = rune;
    }

    public Rune rune() {
        return this.rune;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(this.rune.title());
        lines.accept(Component.translatable(this.rune.forWeapons() ? "rune.kingdomsatwar.for_weapons" : "rune.kingdomsatwar.for_armor")
                .withStyle(ChatFormatting.GRAY));
        lines.accept(this.rune.effect().withStyle(ChatFormatting.BLUE));
        lines.accept(Component.translatable("rune.kingdomsatwar.set_at_forge").withStyle(ChatFormatting.DARK_GRAY));
    }
}
