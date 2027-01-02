package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 2.0): wer in der Audienz vor dem Thron steht und was er will – oder worüber gestritten wird.
 *
 * @param id welche Bitte oder welcher Streit ({@code trial})
 * @param first der Bittsteller oder Kläger (Nummer der Figur), {@code second} der Angeklagte
 * @param args Namen, die in der Bitte vorkommen
 * @param purse so viel Geld hat der Spieler dabei
 * @param waiting so viele warten heute noch
 * @param epithet sein Beiname (leer: noch keiner), {@code queen} ob sie Königin heißt
 * @param asked welche Zeugen schon gesprochen haben (Bits)
 * @param answer seine Antwort oder sein Urteil (−1: noch keine); dann stehen auch {@code right}, {@code coins}, {@code mood} und {@code fame} fest
 * @param house das Adelshaus, aus dem er kommt (leer: keins), {@code price} was sein Eid kostet, {@code loyalty} um wie viel sich seine Treue geändert hat
 */
public record CourtViewPayload(String id, boolean trial, int first, int second, String name, String other, String trade, boolean female, List<Component> args, int purse, int waiting, String epithet,
        boolean queen, int asked, int answer, boolean right, int coins, int mood, int fame, String house, int price, int loyalty) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CourtViewPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("court_view"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Component>> ARGS = ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(8));
    public static final StreamCodec<RegistryFriendlyByteBuf, CourtViewPayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        buffer.writeUtf(p.id);
        buffer.writeUtf(p.name);
        buffer.writeUtf(p.other);
        buffer.writeUtf(p.trade);
        buffer.writeUtf(p.epithet);
        buffer.writeByte((p.trial ? 1 : 0) | (p.female ? 2 : 0) | (p.queen ? 4 : 0) | (p.right ? 8 : 0));
        for (int number : new int[] {p.first, p.second, p.purse, p.waiting, p.asked}) {
            buffer.writeVarInt(Math.max(0, number));
        }
        for (int number : new int[] {p.answer, p.coins, p.mood, p.fame, p.price, p.loyalty}) {
            buffer.writeInt(number);
        }
        buffer.writeUtf(p.house);
        ARGS.encode(buffer, p.args);
    }, buffer -> {
        String id = buffer.readUtf();
        String name = buffer.readUtf();
        String other = buffer.readUtf();
        String trade = buffer.readUtf();
        String epithet = buffer.readUtf();
        int flags = buffer.readByte();
        int[] a = new int[5];
        for (int i = 0; i < a.length; i++) {
            a[i] = buffer.readVarInt();
        }
        int[] b = new int[6];
        for (int i = 0; i < b.length; i++) {
            b[i] = buffer.readInt();
        }
        String house = buffer.readUtf();
        return new CourtViewPayload(id, (flags & 1) != 0, a[0], a[1], name, other, trade, (flags & 2) != 0, ARGS.decode(buffer), a[2], a[3], epithet, (flags & 4) != 0, a[4], b[0], (flags & 8) != 0,
                b[1], b[2], b[3], house, b[4], b[5]);
    });

    @Override
    public CustomPacketPayload.Type<CourtViewPayload> type() {
        return TYPE;
    }
}
