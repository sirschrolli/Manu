package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterTable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (seit 3.2.8): Bei Manuel {@code entity} ist die Stufe {@code stage} gewählt (0–3). */
public record DungeonMasterChoicePayload(int entity, int stage) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DungeonMasterChoicePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("dungeon_master_choice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DungeonMasterChoicePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DungeonMasterChoicePayload::entity,
            ByteBufCodecs.VAR_INT, DungeonMasterChoicePayload::stage,
            DungeonMasterChoicePayload::new);

    @Override
    public CustomPacketPayload.Type<DungeonMasterChoicePayload> type() {
        return TYPE;
    }

    /** Auf dem Server: Manuel, Entfernung und Stufe werden dort geprüft. */
    static void handle(DungeonMasterChoicePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            DungeonMasterTable.choose(player, payload.entity(), payload.stage());
        }
    }
}
