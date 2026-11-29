package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 2.3.1): die Landkarte eines Kartentischs – je Punkt die Landschaft und ihre Schummerung (siehe
 * {@link io.github.sirschrolli.kingdomsatwar.trade.TerrainMap}, leer, solange sie noch gezeichnet wird) – und die Dörfer darauf:
 * wo sie vom Tisch aus liegen (Blöcke), wie sie heißen, ihre Bauweise und was sie gerade suchen (Bitmaske der Warengruppen).
 */
public record MapTablePayload(BlockPos table, byte[] map, List<Village> villages) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<MapTablePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("map_table"));

    /** Ein Dorf auf der Karte. */
    public record Village(int dx, int dz, String name, int style, int demand) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Village> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Village::dx,
                ByteBufCodecs.VAR_INT, Village::dz,
                ByteBufCodecs.STRING_UTF8, Village::name,
                ByteBufCodecs.VAR_INT, Village::style,
                ByteBufCodecs.VAR_INT, Village::demand,
                Village::new);

        /** Wie weit das Dorf vom Tisch ist (Blöcke, waagrecht). */
        public double distance() {
            return Math.sqrt((double) this.dx * this.dx + (double) this.dz * this.dz);
        }
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, MapTablePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MapTablePayload::table,
            ByteBufCodecs.BYTE_ARRAY, MapTablePayload::map,
            Village.STREAM_CODEC.apply(ByteBufCodecs.list()), MapTablePayload::villages,
            MapTablePayload::new);

    @Override
    public CustomPacketPayload.Type<MapTablePayload> type() {
        return TYPE;
    }
}
