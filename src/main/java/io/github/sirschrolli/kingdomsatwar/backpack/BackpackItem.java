package io.github.sirschrolli.kingdomsatwar.backpack;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Der Rucksack (seit 2.0): Rechtsklick öffnet sein Fach – drei Reihen beim Rucksack, sechs beim großen Rucksack. Der Inhalt ist
 * eine Datenkomponente des Gegenstands (wie bei der Shulkerkiste), er reist also mit, wohin der Rucksack auch geht, und zeigt
 * sich im Tooltip. Rucksäcke und Shulkerkisten passen nicht hinein, und ein Rucksack passt in keine Shulkerkiste und kein Bündel.
 * Verbrennt ein Rucksack, fällt sein Inhalt heraus.
 *
 * <p>Seit 2.0 lässt er sich auch tragen: Schleichen + Rechtsklick (oder im Zubehörfenster) hängt ihn auf den Rücken, wo ihn
 * alle sehen; die Taste B öffnet ihn dort.
 */
public class BackpackItem extends Item {
    private final int rows;

    public BackpackItem(int rows, Properties properties) {
        super(properties);
        this.rows = rows;
    }

    /** Wie viele Reihen zu je neun Plätzen das Fach hat. */
    public int rows() {
        return this.rows;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive()) {
            // seit 2.0: Schleichen + Rechtsklick hängt den Rucksack auf den Rücken (Taste B öffnet ihn dort)
            if (!level.isClientSide()) {
                io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories.equipFromHand(player, hand);
            }
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer server) {
            int selected = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : -1;
            server.openMenu(new SimpleMenuProvider((id, inventory, p) -> new BackpackMenu(id, inventory, stack, hand, selected, this.rows),
                    stack.getHoverName()));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS,
                    0.8f, 0.9f + level.getRandom().nextFloat() * 0.2f);
        }
        return InteractionResult.SUCCESS;
    }

    /** Öffnet den Rucksack auf dem Rücken (Taste B); hängt keiner dort, sagt es das. */
    public static void openWorn(ServerPlayer player) {
        ItemStack back = io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories.back(player);
        if (!(back.getItem() instanceof BackpackItem item)) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.backpack.none").withStyle(ChatFormatting.GRAY));
            return;
        }
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new BackpackMenu(id, inventory, back, null, -1, item.rows()),
                back.getHoverName()));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS,
                0.8f, 0.9f + player.getRandom().nextFloat() * 0.2f);
    }

    /** Kein Rucksack im Rucksack, in der Shulkerkiste oder im Bündel. */
    @Override
    public boolean canFitInsideContainerItems(ItemStack stack) {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean canFitInsideContainerItems() {
        return false;
    }

    /** Verbrennt der Rucksack (Lava, Feuer, Kaktus …), fällt alles heraus, was darin war. */
    @Override
    public void onDestroyed(ItemEntity entity) {
        ItemContainerContents contents = entity.getItem().set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        if (contents != null) {
            ItemUtils.onContainerDestroyed(entity, contents.nonEmptyItemCopyStream());
        }
    }

    /** Ändert sich der Inhalt, soll der Rucksack in der Hand nicht jedes Mal neu „gezogen“ werden. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        int used = (int) stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().count();
        int size = this.rows * 9;
        builder.accept(Component.translatable("item.kingdomsatwar.backpack.slots", used, size)
                .withStyle(used >= size ? ChatFormatting.RED : ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.kingdomsatwar.backpack.hint").withStyle(ChatFormatting.DARK_GREEN));
    }
}
