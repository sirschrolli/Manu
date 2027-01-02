package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel: Iridia ruft jemanden – die Falter sammeln sich um ihn, er schrumpft; zuletzt schließen sich gläserne Flügel vor seinen Augen und gehen drüben wieder auf. */
public record IridiaCallPayload(int entity, int stage) implements CustomPacketPayload {
    /** Die Falter kommen. */
    public static final int BEGIN = 0;
    /** Er ist drüben: Die Flügel gehen auf. */
    public static final int ARRIVED = 1;
    /** Es ist vorbei, ohne dass er drüben ist. */
    public static final int END = 2;

    public static final CustomPacketPayload.Type<IridiaCallPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("iridia_call"));
    public static final StreamCodec<RegistryFriendlyByteBuf, IridiaCallPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, IridiaCallPayload::entity, ByteBufCodecs.VAR_INT, IridiaCallPayload::stage, IridiaCallPayload::new);

    @Override
    public CustomPacketPayload.Type<IridiaCallPayload> type() {
        return TYPE;
    }
}
