package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.iridia.IridiaWings;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server: Der Spieler hat mit Iridias Flügeln geschlagen (der Server prüft alles nach). */
public record IridiaWingPayload() implements CustomPacketPayload {
    public static final IridiaWingPayload INSTANCE = new IridiaWingPayload();
    public static final CustomPacketPayload.Type<IridiaWingPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("iridia_wing"));
    public static final StreamCodec<RegistryFriendlyByteBuf, IridiaWingPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public CustomPacketPayload.Type<IridiaWingPayload> type() {
        return TYPE;
    }

    static void handle(IridiaWingPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            IridiaWings.beat(player);
        }
    }
}
