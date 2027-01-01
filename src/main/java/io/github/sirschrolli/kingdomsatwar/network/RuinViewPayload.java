package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (Teil 10): wie es um ein geplündertes Dorf steht ({@link io.github.sirschrolli.kingdomsatwar.war.ruin.Ruins}). {@code mine}: was der Spieler an Holz, Stein und Brot bei sich
 * hat; {@code price}: was der Rest für das nächste Haus kostet (0: nichts fehlt mehr); {@code hands}: wie viele Heimkehrer helfen; {@code days}: wie lange es her ist.
 */
public record RuinViewPayload(BlockPos center, String name, String realm, String foe, List<House> houses, int[] mine, int price, int hands, int days) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RuinViewPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("ruin_view"));

    /** Ein Haus: welche Art, was es braucht und hat (Holz, Stein, Brot), wie weit der Bau ist (Prozent), wie viele dort wohnten. */
    public record House(String kind, int[] need, int[] have, int built, int family) {}

    private static void numbers(RegistryFriendlyByteBuf buffer, int[] numbers) {
        for (int i = 0; i < 3; i++) {
            buffer.writeVarInt(Math.max(0, numbers[i]));
        }
    }

    private static int[] numbers(RegistryFriendlyByteBuf buffer) {
        return new int[] {buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()};
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, RuinViewPayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        buffer.writeBlockPos(p.center);
        buffer.writeUtf(p.name);
        buffer.writeUtf(p.realm);
        buffer.writeUtf(p.foe);
        buffer.writeVarInt(p.houses.size());
        for (House house : p.houses) {
            buffer.writeUtf(house.kind);
            numbers(buffer, house.need);
            numbers(buffer, house.have);
            buffer.writeVarInt(house.built);
            buffer.writeVarInt(house.family);
        }
        numbers(buffer, p.mine);
        buffer.writeVarInt(p.price);
        buffer.writeVarInt(p.hands);
        buffer.writeVarInt(p.days);
    }, buffer -> {
        BlockPos center = buffer.readBlockPos();
        String name = buffer.readUtf();
        String realm = buffer.readUtf();
        String foe = buffer.readUtf();
        List<House> houses = new ArrayList<>();
        int count = buffer.readVarInt();
        for (int i = 0; i < count; i++) {
            houses.add(new House(buffer.readUtf(), numbers(buffer), numbers(buffer), buffer.readVarInt(), buffer.readVarInt()));
        }
        return new RuinViewPayload(center, name, realm, foe, houses, numbers(buffer), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
    });

    @Override
    public CustomPacketPayload.Type<RuinViewPayload> type() {
        return TYPE;
    }
}
