package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.kitchen.Cooking;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server: Die Minispiele des Kochgangs {@code session} sind gespielt – je 0 bis 100 Punkte (leer: abgebrochen, es kostet nichts). */
public record CookResultPayload(int session, List<Integer> scores) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CookResultPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("cook_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CookResultPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CookResultPayload::session, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(4)), CookResultPayload::scores,
            CookResultPayload::new);

    @Override
    public CustomPacketPayload.Type<CookResultPayload> type() {
        return TYPE;
    }

    static void handle(CookResultPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Cooking.result(player, payload.session(), payload.scores());
        }
    }
}
