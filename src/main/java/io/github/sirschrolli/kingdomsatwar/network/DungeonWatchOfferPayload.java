package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 3.2.13): Der Spieler ist im Dungeon gefallen, und andere sind noch darin – auf dem Todesbildschirm kann er wählen,
 * ob er ihnen zusieht oder einfach wiederbelebt wird ({@code available}).
 */
public record DungeonWatchOfferPayload(boolean available) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DungeonWatchOfferPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("dungeon_watch_offer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DungeonWatchOfferPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DungeonWatchOfferPayload::available, DungeonWatchOfferPayload::new);

    @Override
    public CustomPacketPayload.Type<DungeonWatchOfferPayload> type() {
        return TYPE;
    }
}
