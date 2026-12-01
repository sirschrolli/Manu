package io.github.sirschrolli.kingdomsatwar.bounty;

import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenWantedPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Der Steckbrief (seit 2.3.2): „Gesucht“ – Name und Gesicht eines Bandenhauptmanns, wo sein Lager liegt, was auf ihn ausgesetzt ist (und
 * welche Beute einer Karawane er hat). Mit Rechtsklick sieht man ihn sich genau an: das Bild, die Richtung, wie es um die Jagd steht.
 */
public class WantedPosterItem extends Item {
    public WantedPosterItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Wanted wanted = stack.get(Bounty.WANTED.get());
        if (wanted == null) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            ModNetwork.send(server, new OpenWantedPayload(wanted, Bounties.state(server.level().getServer(), wanted)));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        Wanted wanted = stack.get(Bounty.WANTED.get());
        if (wanted == null) {
            builder.accept(Component.translatable("item.kingdomsatwar.wanted_poster.blank").withStyle(ChatFormatting.GRAY));
            return;
        }
        builder.accept(Component.translatable("item.kingdomsatwar.wanted_poster.name", wanted.name()).withStyle(ChatFormatting.GOLD));
        builder.accept(Component.translatable("item.kingdomsatwar.wanted_poster.camp", wanted.camp().getX(), wanted.camp().getZ())
                .withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.kingdomsatwar.wanted_poster.reward").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(" ")).append(Coins.format(wanted.reward())));
        if (wanted.loot() > 0) {
            builder.accept(Component.translatable("item.kingdomsatwar.wanted_poster.loot").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(" ")).append(Coins.format(wanted.loot())));
        }
        builder.accept(Component.translatable(wanted.done() ? "item.kingdomsatwar.wanted_poster.done" : "item.kingdomsatwar.wanted_poster.hint")
                .withStyle(wanted.done() ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
    }
}
