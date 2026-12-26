package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel: Am Schmiedeamboss beginnt ein Schmiedegang mit dem Stück in der Haupt- oder Nebenhand; {@code seed} legt die Zonen fest. */
public record ForgeStartPayload(int session, boolean mainHand, long seed) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ForgeStartPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("forge_start"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ForgeStartPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ForgeStartPayload::session, ByteBufCodecs.BOOL, ForgeStartPayload::mainHand, ByteBufCodecs.VAR_LONG,
            ForgeStartPayload::seed, ForgeStartPayload::new);

    @Override
    public CustomPacketPayload.Type<ForgeStartPayload> type() {
        return TYPE;
    }
}
