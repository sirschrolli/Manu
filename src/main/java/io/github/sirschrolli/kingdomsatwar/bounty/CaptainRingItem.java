package io.github.sirschrolli.kingdomsatwar.bounty;

import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Der Siegelring eines Bandenhauptmanns (seit 2.3.2): der Beweis, dass er tot ist. An einer Steckbrieftafel (mit dem Ring in der Hand
 * anklicken) gibt es dafür das Kopfgeld – und hatte die Bande eine Karawane überfallen, auch die Beute.
 */
public class CaptainRingItem extends Item {
    public CaptainRingItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        Wanted wanted = stack.get(Bounty.WANTED.get());
        if (wanted == null) {
            return;
        }
        builder.accept(Component.translatable("item.kingdomsatwar.captain_ring.of", wanted.name()).withStyle(ChatFormatting.GOLD));
        builder.accept(Component.translatable("item.kingdomsatwar.wanted_poster.reward").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(" ")).append(Coins.format(wanted.reward())));
        if (wanted.loot() > 0) {
            builder.accept(Component.translatable("item.kingdomsatwar.wanted_poster.loot").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(" ")).append(Coins.format(wanted.loot())));
        }
        builder.accept(Component.translatable("item.kingdomsatwar.captain_ring.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
