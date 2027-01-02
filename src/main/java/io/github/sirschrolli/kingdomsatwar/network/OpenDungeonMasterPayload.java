package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 3.2.8): das Fenster bei Manuel dem Dungeon Master {@code entity} öffnen – welche Stufe vor seinem Schlund gerade
 * gewählt ist ({@code stage}, 0: keine) und welcher Art der Dungeon dahinter ist ({@code theme}).
 */
public record OpenDungeonMasterPayload(int entity, int stage, String theme) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenDungeonMasterPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_dungeon_master"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenDungeonMasterPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenDungeonMasterPayload::entity,
            ByteBufCodecs.VAR_INT, OpenDungeonMasterPayload::stage,
            ByteBufCodecs.STRING_UTF8, OpenDungeonMasterPayload::theme,
            OpenDungeonMasterPayload::new);

    @Override
    public CustomPacketPayload.Type<OpenDungeonMasterPayload> type() {
        return TYPE;
    }
}
