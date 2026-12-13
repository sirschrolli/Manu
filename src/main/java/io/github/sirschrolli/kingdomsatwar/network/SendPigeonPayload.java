package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon.CarrierPigeon;
import io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon.PigeonPost;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Spiel an Server (seit 3.4.9): Die Brieftaube {@code entity} soll das Stück aus der Haupt- oder Nebenhand zu {@code recipient}
 * bringen – der Server prüft alles noch einmal (siehe {@link PigeonPost#send}).
 */
public record SendPigeonPayload(int entity, boolean mainHand, UUID recipient) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SendPigeonPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("send_pigeon"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SendPigeonPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SendPigeonPayload::entity,
            ByteBufCodecs.BOOL, SendPigeonPayload::mainHand,
            UUIDUtil.STREAM_CODEC, SendPigeonPayload::recipient,
            SendPigeonPayload::new);

    @Override
    public CustomPacketPayload.Type<SendPigeonPayload> type() {
        return TYPE;
    }

    static void handle(SendPigeonPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.level().getEntity(payload.entity()) instanceof CarrierPigeon pigeon)) {
            return;
        }
        PigeonPost.send(player, pigeon, payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, payload.recipient());
    }
}
