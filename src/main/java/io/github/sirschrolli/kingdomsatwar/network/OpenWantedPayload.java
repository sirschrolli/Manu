package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.bounty.Wanted;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (seit 2.3.2): einen Steckbrief ansehen – was darauf steht und wie es um die Jagd steht (Stand der Bande, −1: unbekannt). */
public record OpenWantedPayload(Wanted wanted, int state) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenWantedPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_wanted"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenWantedPayload> STREAM_CODEC = StreamCodec.composite(
            Wanted.STREAM_CODEC, OpenWantedPayload::wanted,
            ByteBufCodecs.VAR_INT, OpenWantedPayload::state,
            OpenWantedPayload::new);

    @Override
    public CustomPacketPayload.Type<OpenWantedPayload> type() {
        return TYPE;
    }
}
