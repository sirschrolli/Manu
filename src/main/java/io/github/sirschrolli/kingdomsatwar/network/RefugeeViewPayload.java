package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (Teil 10): Flüchtlinge bitten um Aufnahme ({@link io.github.sirschrolli.kingdomsatwar.war.ruin.Refugees}). {@code beds}: freie Betten; {@code need}/{@code have}: Essen für
 * den Weg; {@code guests}: aufgenommen sind sie schon, aber es fehlen Betten; {@code plea}: welche ihrer Bitten; {@code where}: wo ihr Dorf lag.
 */
public record RefugeeViewPayload(UUID group, String speaker, boolean female, String village, String realm, String foe, int adults, int children, int beds, int need, int have, boolean guests,
        int plea, Component where) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RefugeeViewPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("refugee_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RefugeeViewPayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        UUIDUtil.STREAM_CODEC.encode(buffer, p.group);
        buffer.writeUtf(p.speaker);
        buffer.writeBoolean(p.female);
        buffer.writeUtf(p.village);
        buffer.writeUtf(p.realm);
        buffer.writeUtf(p.foe);
        for (int number : new int[] {p.adults, p.children, p.beds, p.need, p.have, p.plea}) {
            buffer.writeVarInt(Math.max(0, number));
        }
        buffer.writeBoolean(p.guests);
        ComponentSerialization.STREAM_CODEC.encode(buffer, p.where);
    }, buffer -> {
        UUID group = UUIDUtil.STREAM_CODEC.decode(buffer);
        String speaker = buffer.readUtf();
        boolean female = buffer.readBoolean();
        String village = buffer.readUtf();
        String realm = buffer.readUtf();
        String foe = buffer.readUtf();
        int[] n = new int[6];
        for (int i = 0; i < n.length; i++) {
            n[i] = buffer.readVarInt();
        }
        boolean guests = buffer.readBoolean();
        return new RefugeeViewPayload(group, speaker, female, village, realm, foe, n[0], n[1], n[2], n[3], n[4], guests, n[5], ComponentSerialization.STREAM_CODEC.decode(buffer));
    });

    @Override
    public CustomPacketPayload.Type<RefugeeViewPayload> type() {
        return TYPE;
    }
}
