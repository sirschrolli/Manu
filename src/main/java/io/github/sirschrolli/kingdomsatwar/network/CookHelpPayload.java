package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (2.0): Am großen Kessel des Kochgangs {@code session} hat gerade ein Freund mitgerührt ({@code name}) – beim Koch glättet sich die größte Blase. */
public record CookHelpPayload(int session, Component name) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CookHelpPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("cook_help"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CookHelpPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CookHelpPayload::session, ComponentSerialization.STREAM_CODEC, CookHelpPayload::name, CookHelpPayload::new);

    @Override
    public CustomPacketPayload.Type<CookHelpPayload> type() {
        return TYPE;
    }
}
