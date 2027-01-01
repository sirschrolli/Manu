package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.fortune.Tarot;
import io.github.sirschrolli.kingdomsatwar.fortune.Teller;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (seit 3.6.1): der Spieler zieht bei der Wahrsagerin {@code entity} die Karte an Platz {@code slot} (0–2). */
public record DrawTarotPayload(int entity, int slot) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DrawTarotPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("draw_tarot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DrawTarotPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DrawTarotPayload::entity,
            ByteBufCodecs.VAR_INT, DrawTarotPayload::slot,
            DrawTarotPayload::new);

    @Override
    public CustomPacketPayload.Type<DrawTarotPayload> type() {
        return TYPE;
    }

    static void handle(DrawTarotPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.level().getEntity(payload.entity()) instanceof LivingEntity who && who instanceof Teller) {
            Tarot.draw(player, (LivingEntity & Teller) who, payload.slot());
        }
    }
}
