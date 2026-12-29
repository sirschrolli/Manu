package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 2.0): Der Herrscher {@code lord} kniet vor dir – das Fenster mit den drei Urteilen. Dazu sein Reich, der wievielte
 * Herrscher er ist, ob dessen Burg schon erobert ist, und was Gnade (Tribut je Tag) und Gefangenschaft (Lösegeld) bringen, in Bronze.
 */
public record OpenVerdictPayload(int lord, String realm, int reign, boolean conquered, int tribute, int ransom) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenVerdictPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_verdict"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenVerdictPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenVerdictPayload::lord,
            ByteBufCodecs.STRING_UTF8, OpenVerdictPayload::realm,
            ByteBufCodecs.VAR_INT, OpenVerdictPayload::reign,
            ByteBufCodecs.BOOL, OpenVerdictPayload::conquered,
            ByteBufCodecs.VAR_INT, OpenVerdictPayload::tribute,
            ByteBufCodecs.VAR_INT, OpenVerdictPayload::ransom,
            OpenVerdictPayload::new);

    @Override
    public CustomPacketPayload.Type<OpenVerdictPayload> type() {
        return TYPE;
    }
}
