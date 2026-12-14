package io.github.sirschrolli.kingdomsatwar.fortune;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Eine Tarotkarte (seit 3.6.1): das Andenken an eine Lesung bei der Wahrsagerin – sie gibt die gezogene Karte mit. Im Tooltip stehen
 * ihre Nummer, die Prophezeiung und was sie bewirkt hat; wer alle zwölf gezogen hat, hält das ganze Blatt in Händen.
 */
public class TarotCardItem extends Item {
    private final TarotCard card;

    public TarotCardItem(TarotCard card, Item.Properties properties) {
        super(properties);
        this.card = card;
    }

    public TarotCard card() {
        return this.card;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.literal(this.card.numeral() + " – ").append(this.card.displayName())
                .withColor(this.card.color()));
        lines.accept(this.card.prophecy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.accept(this.card.effectText().withStyle(this.card.blessing() ? ChatFormatting.GOLD : ChatFormatting.RED));
    }
}
