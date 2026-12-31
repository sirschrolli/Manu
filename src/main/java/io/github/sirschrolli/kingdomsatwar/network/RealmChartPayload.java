package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (Teil 10): die Karte der Reiche – Landschaft, wem welches Feld gehört (Nummer in {@code seats}), Burgen, Schlachten, Siedlungen. */
public record RealmChartPayload(BlockPos center, byte[] terrain, byte[] owners, List<Seat> seats, List<Fight> fights, List<Home> homes) implements CustomPacketPayload {
    /** Ein Reich: sein Sitz, sein Herr ({@code ""}: Es ist frei), wie es zum Spieler steht und ob er es kennt. */
    public record Seat(String realm, int x, int z, String lord, int standing, boolean known) {
        static final StreamCodec<RegistryFriendlyByteBuf, Seat> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Seat::realm, ByteBufCodecs.INT, Seat::x, ByteBufCodecs.INT, Seat::z, ByteBufCodecs.STRING_UTF8, Seat::lord,
                ByteBufCodecs.VAR_INT, Seat::standing, ByteBufCodecs.BOOL, Seat::known, Seat::new);
    }

    /** Ein Krieg: das Schlachtfeld, die beiden Reiche, ihre Siege, die Stufe und wie viele Ticks es noch dauert. */
    public record Fight(int x, int z, String a, String b, int winsA, int winsB, int stage, int ticks) {
        static final StreamCodec<RegistryFriendlyByteBuf, Fight> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Fight::x, ByteBufCodecs.INT, Fight::z, ByteBufCodecs.STRING_UTF8, Fight::a, ByteBufCodecs.STRING_UTF8, Fight::b,
                ByteBufCodecs.VAR_INT, Fight::winsA, ByteBufCodecs.VAR_INT, Fight::winsB, ByteBufCodecs.VAR_INT, Fight::stage, ByteBufCodecs.VAR_INT, Fight::ticks, Fight::new);
    }

    public record Home(int x, int z, String name, boolean own) {
        static final StreamCodec<RegistryFriendlyByteBuf, Home> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Home::x, ByteBufCodecs.INT, Home::z, ByteBufCodecs.STRING_UTF8, Home::name, ByteBufCodecs.BOOL, Home::own, Home::new);
    }

    public static final CustomPacketPayload.Type<RealmChartPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("realm_chart"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RealmChartPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RealmChartPayload::center,
            ByteBufCodecs.byteArray(40_000), RealmChartPayload::terrain,
            ByteBufCodecs.byteArray(10_000), RealmChartPayload::owners,
            Seat.STREAM_CODEC.apply(ByteBufCodecs.list(256)), RealmChartPayload::seats,
            Fight.STREAM_CODEC.apply(ByteBufCodecs.list(64)), RealmChartPayload::fights,
            Home.STREAM_CODEC.apply(ByteBufCodecs.list(256)), RealmChartPayload::homes,
            RealmChartPayload::new);

    @Override
    public CustomPacketPayload.Type<RealmChartPayload> type() {
        return TYPE;
    }
}
