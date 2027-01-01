package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.holding.Holdings;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (Teil 10): was der Herr einer eroberten Burg befiehlt ({@link Holdings#VIEW} …) und mit welchem Wert (Art des Statthalters, Steuer, Zahl der Burgmannen). */
public record HoldingOrderPayload(String realm, int order, int value) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<HoldingOrderPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("holding_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HoldingOrderPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, HoldingOrderPayload::realm,
            ByteBufCodecs.VAR_INT, HoldingOrderPayload::order,
            ByteBufCodecs.VAR_INT, HoldingOrderPayload::value,
            HoldingOrderPayload::new);

    @Override
    public CustomPacketPayload.Type<HoldingOrderPayload> type() {
        return TYPE;
    }

    static void handle(HoldingOrderPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && Realm.byId(payload.realm()) instanceof Realm realm) {
            Holdings.order(player, realm, payload.order(), payload.value());
        }
    }
}
