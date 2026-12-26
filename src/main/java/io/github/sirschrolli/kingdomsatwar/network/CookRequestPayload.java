package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.kitchen.Cooking;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Spiel an Server: An der Kochstelle bei {@code pos} soll das Gericht {@code dish} entstehen; {@code fish} nennt für jede
 * Fischzutat den gewählten Fisch (seine Kennung; leer: der Herd wählt den gewöhnlichsten).
 */
public record CookRequestPayload(BlockPos pos, String dish, List<String> fish) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CookRequestPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("cook_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CookRequestPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CookRequestPayload::pos, ByteBufCodecs.stringUtf8(64), CookRequestPayload::dish,
            ByteBufCodecs.stringUtf8(128).apply(ByteBufCodecs.list(8)), CookRequestPayload::fish, CookRequestPayload::new);

    @Override
    public CustomPacketPayload.Type<CookRequestPayload> type() {
        return TYPE;
    }

    static void handle(CookRequestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Cooking.request(player, payload.pos(), payload.dish(), payload.fish());
        }
    }
}
