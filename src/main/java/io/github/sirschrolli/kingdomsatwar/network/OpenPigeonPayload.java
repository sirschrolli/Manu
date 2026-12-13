package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/**
 * Server an Spiel (seit 3.4.9): das Fenster der Brieftaube {@code entity} öffnen – was sie tragen soll ({@code cargo}, aus der Haupt-
 * oder Nebenhand), und wem sie es bringen kann: die anderen Spieler mit ihrer Entfernung in Blöcken (−1: in einer anderen Welt).
 */
public record OpenPigeonPayload(int entity, boolean mainHand, ItemStack cargo, List<Recipient> recipients) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenPigeonPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_pigeon"));

    /** Ein Mitspieler: wer, wie er heißt, und wie weit fort er ist (−1: in einer anderen Welt). */
    public record Recipient(UUID id, String name, int distance) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Recipient> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Recipient::id,
                ByteBufCodecs.STRING_UTF8, Recipient::name,
                ByteBufCodecs.INT, Recipient::distance,
                Recipient::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenPigeonPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenPigeonPayload::entity,
            ByteBufCodecs.BOOL, OpenPigeonPayload::mainHand,
            ItemStack.OPTIONAL_STREAM_CODEC, OpenPigeonPayload::cargo,
            Recipient.STREAM_CODEC.apply(ByteBufCodecs.list()), OpenPigeonPayload::recipients,
            OpenPigeonPayload::new);

    @Override
    public CustomPacketPayload.Type<OpenPigeonPayload> type() {
        return TYPE;
    }
}
