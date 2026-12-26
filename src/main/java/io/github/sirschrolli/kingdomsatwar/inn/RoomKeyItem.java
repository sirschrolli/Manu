package io.github.sirschrolli.kingdomsatwar.inn;

import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

/**
 * Der Zimmerschlüssel der Herberge (seit 3.2.6): ein Messingschlüssel an einem Holzanhänger mit der Nummer des Zimmers. Er gilt bis zum
 * Morgen nach der Nacht, für die das Zimmer gemietet ist; dann gibt man ihn ab (er verschwindet aus dem Gepäck). Was zählt, steht
 * beim Spieler ({@link Inn.Room}) – der Schlüssel zeigt es nur.
 */
public class RoomKeyItem extends Item {
    private static final String ROOM = "Room";
    private static final String UNTIL = "Until";

    public RoomKeyItem(Properties properties) {
        super(properties);
    }

    /** Ein Schlüssel für Zimmer {@code number}, gültig bis {@code until} (Tageszeit). */
    public static ItemStack of(int number, long until) {
        ItemStack stack = new ItemStack(Inns.ROOM_KEY.get());
        CompoundTag tag = new CompoundTag();
        tag.putInt(ROOM, number);
        tag.putLong(UNTIL, until);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    public static int number(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : data.copyTag().getIntOr(ROOM, 0);
    }

    public static long until(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0L : data.copyTag().getLongOr(UNTIL, 0L);
    }

    /** Nimmt dem Spieler alle Zimmerschlüssel ab (beim Aufwachen oder wenn er ein neues Zimmer mietet). */
    public static void remove(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            if (inventory.getItem(k).is(Inns.ROOM_KEY.get())) {
                inventory.setItem(k, ItemStack.EMPTY);
            }
        }
    }

    /** Ist die Nacht vorbei (oder gilt das Zimmer nicht mehr), gibt man den Schlüssel ab. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (owner.tickCount % 40 != 23 || !(owner instanceof ServerPlayer player)) {
            return;
        }
        Inn.Room room = player.getData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.INN_ROOM);
        if (!room.valid(level) && level.dimension().equals(room.level()) || level.getOverworldClockTime() > until(stack) + 600L) {
            stack.setCount(0);
            player.sendOverlayMessage(Component.translatable("inn.kingdomsatwar.key_returned").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        int number = number(stack);
        if (number > 0) {
            builder.accept(Component.translatable("item.kingdomsatwar.room_key.number", number).withStyle(ChatFormatting.GOLD));
        }
        builder.accept(Component.translatable("item.kingdomsatwar.room_key.until").withStyle(ChatFormatting.GRAY));
    }
}
