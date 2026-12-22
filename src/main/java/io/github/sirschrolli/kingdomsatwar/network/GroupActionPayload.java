package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.group.GroupEvents;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Spiel an Server (seit 1.0 Beta 17): ein Knopf im Gruppenfenster. {@code target}: um wen es geht; {@code counts}: beim Verleihen von
 * Truppen, wie viele je Gattung. Der Server prüft alles selbst.
 */
public record GroupActionPayload(Action action, UUID target, List<Integer> counts) implements CustomPacketPayload {
    public enum Action {
        INVITE, ACCEPT, DECLINE, LEAVE, KICK, LEAD, LEND, RECALL, CHAT;

        private static final Action[] ALL = values();
    }

    public static final CustomPacketPayload.Type<GroupActionPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("group_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GroupActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.map(i -> Action.ALL[Math.floorMod(i, Action.ALL.length)], Action::ordinal), GroupActionPayload::action,
            UUIDUtil.STREAM_CODEC, GroupActionPayload::target,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(32)), GroupActionPayload::counts, GroupActionPayload::new);

    public GroupActionPayload(Action action, UUID target) {
        this(action, target, List.of());
    }

    @Override
    public CustomPacketPayload.Type<GroupActionPayload> type() {
        return TYPE;
    }

    static void handle(GroupActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            GroupEvents.act(player, payload);
        }
    }
}
