package io.github.sirschrolli.kingdomsatwar.riddle;

import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenRiddlePayload;
import io.github.sirschrolli.kingdomsatwar.registry.Riddles;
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
 * Die Rätselkarte (seit 2.6.0): ein vergilbtes Blatt voller Verse. Mit Rechtsklick liest man sie – beim ersten Mal erwacht sie und
 * führt von dieser Stelle aus zu zwei Wahrzeichen und schließlich zu einem vergrabenen Schatz (siehe {@link RiddleHunts}); am Ziel
 * eines Verses gelesen, wird der nächste lesbar.
 */
public class RiddleMapItem extends Item {
    public RiddleMapItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            int[] found = {-1};
            RiddleHunt hunt = RiddleHunts.read(server, stack, found);
            if (hunt != null) {
                ModNetwork.send(server, new OpenRiddlePayload(hunt, found[0]));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        RiddleHunt hunt = stack.get(Riddles.HUNT.get());
        if (hunt == null) {
            builder.accept(Component.translatable("item.kingdomsatwar.riddle_map.blank").withStyle(ChatFormatting.GRAY));
        } else if (hunt.solved()) {
            builder.accept(Component.translatable("item.kingdomsatwar.riddle_map.solved").withStyle(ChatFormatting.GREEN));
        } else {
            builder.accept(Component.translatable("item.kingdomsatwar.riddle_map.progress", hunt.found() + 1, hunt.clues().size())
                    .withStyle(ChatFormatting.GOLD));
        }
        builder.accept(Component.translatable("item.kingdomsatwar.riddle_map.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
