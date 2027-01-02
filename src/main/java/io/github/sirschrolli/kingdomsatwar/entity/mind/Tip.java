package io.github.sirschrolli.kingdomsatwar.entity.mind;

import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Drei Hinweise, die jeder Spieler genau einmal bekommt: wenn ihn zum ersten Mal eines hört, wenn eines seiner Spur folgt und wenn sein Blut sie anlockt. */
enum Tip {
    HEARD, TRACKED, BLEEDING;

    private static final String KEY = "kingdomsatwar.mind_tips";

    void tell(ServerPlayer player) {
        Prey prey = Prey.of(player);
        int bit = 1 << this.ordinal();
        if ((prey.told & bit) != 0) {
            return;
        }
        CompoundTag persisted = player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        prey.told |= persisted.getIntOr(KEY, 0);
        if ((prey.told & bit) != 0) {
            return;
        }
        prey.told |= bit;
        persisted.putInt(KEY, prey.told);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.mind.tip." + this.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
