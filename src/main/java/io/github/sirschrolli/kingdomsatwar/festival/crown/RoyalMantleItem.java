package io.github.sirschrolli.kingdomsatwar.festival.crown;

import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Der Krönungsmantel (seit 2.0): roter Samt mit Hermelin und einer Schleppe; getragen wie ein Umhang, angelegt mit Rechtsklick. Seine Falten rechnet {@code client.festival.MantleLayer}. */
public class RoyalMantleItem extends Item {
    public RoyalMantleItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int slot = AccessorySlot.CLOAK.first();
        Worn worn = WornAccessories.of(player);
        if (!worn.get(slot).isEmpty()) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("item.kingdomsatwar.garment.occupied").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer server) {
            WornAccessories.set(server, worn.with(slot, stack.copyWithCount(1)));
            stack.consume(1, player);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 0.8f, 0.85f);
        }
        return InteractionResult.SUCCESS;
    }
}
