package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.vampire.BatForm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (seit 2.1.1): Der Vampir drückt die Taste der Fledermausgestalt – der Server prüft alles nach. */
public record BatFormPayload() implements CustomPacketPayload {
    public static final BatFormPayload INSTANCE = new BatFormPayload();
    public static final CustomPacketPayload.Type<BatFormPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("bat_form"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BatFormPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public CustomPacketPayload.Type<BatFormPayload> type() {
        return TYPE;
    }

    static void handle(BatFormPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            BatForm.toggle(player);
        }
    }
}
