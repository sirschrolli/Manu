package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.creator.CreatorArmour;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (seit 2.0): Der Spieler ist mit den Stiefeln des Schöpfers mitten in der Luft ein zweites Mal gesprungen (der Server prüft es nach). */
public record CreatorLeapPayload() implements CustomPacketPayload {
    public static final CreatorLeapPayload INSTANCE = new CreatorLeapPayload();
    public static final CustomPacketPayload.Type<CreatorLeapPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("creator_leap"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CreatorLeapPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public CustomPacketPayload.Type<CreatorLeapPayload> type() {
        return TYPE;
    }

    static void handle(CreatorLeapPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            CreatorArmour.leapt(player);
        }
    }
}
