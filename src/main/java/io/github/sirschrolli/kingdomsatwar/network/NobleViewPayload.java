package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.court.Plots;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import org.jspecify.annotations.Nullable;

/** Server an Spiel (seit 2.0): die Adelshäuser am Hof eines Spielers, für wie viele Platz ist, und – falls jemand Ränke schmiedet – die drei Verdächtigen und was man schon weiß. */
public record NobleViewPayload(List<Row> rows, int room, @Nullable Case plot) implements CustomPacketPayload {
    /** Ein Haus: Oberhaupt, Treue, Soldaten, Tage bis zur nächsten Forderung und bis zum versprochenen Krieg (−1: keiner versprochen). */
    public record Row(String house, String head, boolean female, int loyalty, int men, int next, int war) {
        static final StreamCodec<RegistryFriendlyByteBuf, Row> STREAM_CODEC = StreamCodec.of((buffer, r) -> {
            buffer.writeUtf(r.house);
            buffer.writeUtf(r.head);
            buffer.writeBoolean(r.female);
            buffer.writeVarInt(r.loyalty);
            buffer.writeVarInt(r.men);
            buffer.writeVarInt(r.next);
            buffer.writeVarInt(r.war + 1);
        }, buffer -> new Row(buffer.readUtf(), buffer.readUtf(), buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt() - 1));
    }

    /** Eine Verschwörung: die Verdächtigen, die drei Hinweise (leer: noch nicht gefunden) und wer schon zu Unrecht beschuldigt wurde (Bits). */
    public record Case(List<Plots.Suspect> suspects, List<Component> hints, int wrong) {}

    public static final CustomPacketPayload.Type<NobleViewPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("noble_view"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Row>> ROWS = Row.STREAM_CODEC.apply(ByteBufCodecs.list(8));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Component>> HINTS = ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(8));
    public static final StreamCodec<RegistryFriendlyByteBuf, NobleViewPayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        ROWS.encode(buffer, p.rows);
        buffer.writeVarInt(p.room);
        buffer.writeBoolean(p.plot != null);
        if (p.plot != null) {
            buffer.writeVarInt(p.plot.suspects.size());
            for (Plots.Suspect who : p.plot.suspects) {
                buffer.writeUtf(who.name());
                buffer.writeBoolean(who.female());
                buffer.writeUtf(who.office());
                buffer.writeUtf(who.house());
                buffer.writeVarInt(who.hand());
                buffer.writeVarInt(who.scent());
                buffer.writeVarInt(who.wax());
            }
            HINTS.encode(buffer, p.plot.hints);
            buffer.writeVarInt(p.plot.wrong);
        }
    }, buffer -> {
        List<Row> rows = ROWS.decode(buffer);
        int room = buffer.readVarInt();
        Case plot = null;
        if (buffer.readBoolean()) {
            List<Plots.Suspect> suspects = new ArrayList<>();
            int count = Math.min(8, buffer.readVarInt());
            for (int i = 0; i < count; i++) {
                suspects.add(new Plots.Suspect(buffer.readUtf(), buffer.readBoolean(), buffer.readUtf(), buffer.readUtf(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()));
            }
            plot = new Case(suspects, HINTS.decode(buffer), buffer.readVarInt());
        }
        return new NobleViewPayload(rows, room, plot);
    });

    @Override
    public CustomPacketPayload.Type<NobleViewPayload> type() {
        return TYPE;
    }
}
