package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryMenu;
import io.github.sirschrolli.kingdomsatwar.backpack.BackpackItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Der Spieler will an sein Zubehör (seit 2.0): Taste I oder der Knopf im Inventar öffnen das Zubehörfenster ({@link #OPEN}),
 * Taste B den Rucksack auf dem Rücken ({@link #BACKPACK}).
 */
public record AccessoryPayload(int action) implements CustomPacketPayload {
    public static final int OPEN = 0;
    public static final int BACKPACK = 1;

    public static final CustomPacketPayload.Type<AccessoryPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("accessory"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AccessoryPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast().map(AccessoryPayload::new, AccessoryPayload::action);

    @Override
    public CustomPacketPayload.Type<AccessoryPayload> type() {
        return TYPE;
    }

    static void handle(AccessoryPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) {
            return;
        }
        if (payload.action() == OPEN) {
            AccessoryMenu.open(player);
        } else if (payload.action() == BACKPACK) {
            BackpackItem.openWorn(player);
        }
    }
}
