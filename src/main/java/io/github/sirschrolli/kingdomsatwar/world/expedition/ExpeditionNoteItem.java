package io.github.sirschrolli.kingdomsatwar.world.expedition;

import io.github.sirschrolli.kingdomsatwar.registry.Expeditions;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Aldrics Kartenblatt (seit 3.3.10): eine Skizze des Weges zum nächsten Lager der verschollenen Expedition. Mit Rechtsklick entziffert,
 * wird es eine richtige Karte mit einem roten X am nächsten Lager ({@link ExpeditionTrails#decipher}). Ohne Angaben (etwa aus dem
 * Kreativ-Inventar) führt es nirgendwohin.
 */
public class ExpeditionNoteItem extends Item {
    public ExpeditionNoteItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ExpeditionLeg leg = stack.get(Expeditions.LEG.get());
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        if (leg == null || server.dimension() != Level.OVERWORLD) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.expedition.faded").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        ItemStack map = ExpeditionTrails.decipher(server, leg);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.0f);
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.expedition.deciphered").withStyle(ChatFormatting.GOLD));
        return InteractionResult.SUCCESS.heldItemTransformedTo(map);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        ExpeditionLeg leg = stack.get(Expeditions.LEG.get());
        if (leg != null) {
            builder.accept(Component.translatable("item.kingdomsatwar.expedition_note.leg." + leg.leg()).withStyle(ChatFormatting.GOLD));
            builder.accept(Component.translatable("item.kingdomsatwar.expedition_note.use").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
