package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (Teil 10): Ein Herold unter der weißen Fahne legt seine Bedingungen vor. {@link #CASTLE}: Eine ausgehungerte Burg ergibt sich ({@code gold}: Lösegeld, {@code daily}: Tribut
 * am Tag, {@code men}: wer noch in der Burg ist). {@link #TOWN}: Das Heer vor der eigenen Siedlung zieht ab, wenn man zahlt ({@code gold}; {@code daily}: für wie viele Tage die eigenen
 * Vorräte reichen, {@code men}: wie groß das Heer ist).
 */
public record OpenTermsPayload(int entity, int kind, String realm, Component name, int gold, int daily, int men) implements CustomPacketPayload {
    public static final int CASTLE = 0;
    public static final int TOWN = 1;

    public static final CustomPacketPayload.Type<OpenTermsPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_terms"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenTermsPayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        buffer.writeVarInt(p.entity);
        buffer.writeVarInt(p.kind);
        buffer.writeUtf(p.realm);
        ComponentSerialization.STREAM_CODEC.encode(buffer, p.name);
        buffer.writeVarInt(p.gold);
        buffer.writeVarInt(p.daily);
        buffer.writeVarInt(p.men);
    }, buffer -> new OpenTermsPayload(buffer.readVarInt(), buffer.readVarInt(), buffer.readUtf(), ComponentSerialization.STREAM_CODEC.decode(buffer), buffer.readVarInt(),
            buffer.readVarInt(), buffer.readVarInt()));

    @Override
    public CustomPacketPayload.Type<OpenTermsPayload> type() {
        return TYPE;
    }
}
