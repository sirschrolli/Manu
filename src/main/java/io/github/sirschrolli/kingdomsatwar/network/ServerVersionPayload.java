package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel, beim Betreten: Diese Fassung der Mod läuft hier (seit 1.1.7, siehe {@code event/Versions}). */
public record ServerVersionPayload(String version) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ServerVersionPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("server_version"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ServerVersionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ServerVersionPayload::version,
            ServerVersionPayload::new);

    @Override
    public CustomPacketPayload.Type<ServerVersionPayload> type() {
        return TYPE;
    }
}
