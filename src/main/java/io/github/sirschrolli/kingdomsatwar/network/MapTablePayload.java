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
public record MapTablePayload(BlockPos table, byte[] map, List<Village> villages, List<Camp> camps) implements CustomPacketPayload {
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

    /**
     * Das Lager einer gesuchten Bande (seit 2.3.2): wo vom Tisch aus, ihr Hauptmann, Kopfgeld und Beute einer Karawane, und wie es um sie
     * steht (siehe {@link io.github.sirschrolli.kingdomsatwar.bounty.Gang}).
     */
    public record Camp(int dx, int dz, String first, int epithet, int reward, int loot, int state) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Camp> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Camp::dx,
                ByteBufCodecs.VAR_INT, Camp::dz,
                ByteBufCodecs.STRING_UTF8, Camp::first,
                ByteBufCodecs.VAR_INT, Camp::epithet,
                ByteBufCodecs.VAR_INT, Camp::reward,
                ByteBufCodecs.VAR_INT, Camp::loot,
                ByteBufCodecs.VAR_INT, Camp::state,
                Camp::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, MapTablePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MapTablePayload::table,
            ByteBufCodecs.BYTE_ARRAY, MapTablePayload::map,
            Village.STREAM_CODEC.apply(ByteBufCodecs.list()), MapTablePayload::villages,
            Camp.STREAM_CODEC.apply(ByteBufCodecs.list()), MapTablePayload::camps,
            MapTablePayload::new);

    @Override
    public CustomPacketPayload.Type<MapTablePayload> type() {
        return TYPE;
    }
}
