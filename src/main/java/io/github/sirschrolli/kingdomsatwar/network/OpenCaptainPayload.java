package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (Teil 10): Der Hauptmann {@code entity} kniet vor dir – das Fenster mit den drei Möglichkeiten. Dazu sein Reich, was man von ihm
 * sieht ({@code CaptainBadge}), seine Schwäche, was er kostet (Bronze), wie viele Tage sein Reich aus Dank Ruhe gibt und wie oft er dir schon begegnet und entkommen ist.
 */
public record OpenCaptainPayload(int entity, String realm, String badge, String flaw, int price, int days, int met, int escaped) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenCaptainPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_captain"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenCaptainPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenCaptainPayload::entity,
            ByteBufCodecs.STRING_UTF8, OpenCaptainPayload::realm,
            ByteBufCodecs.STRING_UTF8, OpenCaptainPayload::badge,
            ByteBufCodecs.STRING_UTF8, OpenCaptainPayload::flaw,
            ByteBufCodecs.VAR_INT, OpenCaptainPayload::price,
            ByteBufCodecs.VAR_INT, OpenCaptainPayload::days,
            ByteBufCodecs.VAR_INT, OpenCaptainPayload::met,
            ByteBufCodecs.VAR_INT, OpenCaptainPayload::escaped,
            OpenCaptainPayload::new);

    @Override
    public CustomPacketPayload.Type<OpenCaptainPayload> type() {
        return TYPE;
    }
}
