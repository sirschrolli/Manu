package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.riddle.RiddleHunt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (seit 2.6.0): eine Rätselkarte lesen – was darauf steht, und welcher Hinweis eben gelöst wurde (−1: keiner). */
public record OpenRiddlePayload(RiddleHunt hunt, int found) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenRiddlePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_riddle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenRiddlePayload> STREAM_CODEC = StreamCodec.composite(
            RiddleHunt.STREAM_CODEC, OpenRiddlePayload::hunt,
            ByteBufCodecs.VAR_INT, OpenRiddlePayload::found,
            OpenRiddlePayload::new);

    @Override
    public CustomPacketPayload.Type<OpenRiddlePayload> type() {
        return TYPE;
    }
}
