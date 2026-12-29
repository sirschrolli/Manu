package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.war.Dynasty;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (seit 2.0): das Urteil über den knienden Herrscher {@code lord} – 0 begnadigen, 1 absetzen, 2 gefangen nehmen. */
public record VerdictPayload(int lord, int verdict) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<VerdictPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("verdict"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VerdictPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, VerdictPayload::lord,
            ByteBufCodecs.VAR_INT, VerdictPayload::verdict,
            VerdictPayload::new);

    @Override
    public CustomPacketPayload.Type<VerdictPayload> type() {
        return TYPE;
    }

    /** Auf dem Server wird geprüft, ob er noch kniet und wer über ihn richten darf. */
    static void handle(VerdictPayload payload, IPayloadContext context) {
        Dynasty.Verdict verdict = Dynasty.Verdict.byNumber(payload.verdict());
        if (verdict != null && context.player() instanceof ServerPlayer player && player.level().getEntity(payload.lord()) instanceof RealmLordEntity lord) {
            Dynasty.judge(player.level(), player, lord, verdict);
        }
    }
}
