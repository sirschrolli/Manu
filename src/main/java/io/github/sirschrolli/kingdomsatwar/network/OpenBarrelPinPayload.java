package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (seit 1.1): das PIN-Fenster an diesem Fass – {@code fresh}: um eine PIN zu wählen, sonst um sie einzugeben. */
public record OpenBarrelPinPayload(BlockPos barrel, boolean fresh) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenBarrelPinPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_barrel_pin"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenBarrelPinPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OpenBarrelPinPayload::barrel,
            ByteBufCodecs.BOOL, OpenBarrelPinPayload::fresh,
            OpenBarrelPinPayload::new);

    @Override
    public CustomPacketPayload.Type<OpenBarrelPinPayload> type() {
        return TYPE;
    }
}
