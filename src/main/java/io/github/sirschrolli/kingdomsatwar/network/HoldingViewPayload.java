package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (Teil 10): wie es um eine eroberte Burg steht ({@link io.github.sirschrolli.kingdomsatwar.war.holding.Holdings}). {@code steward}: die Art des Statthalters (−1: keiner, dann
 * stehen in {@code candidates} die Bewerber); {@code near}: Der Spieler ist in der Burg; {@code revolt}: Es ist Aufstand, {@code left} Ticks bleiben ihm.
 */
public record HoldingViewPayload(String realm, int steward, boolean female, Component name, int reign, int mood, int trend, int danger, int tax, int coffers, int income, int costs, int guards,
        int men, int maxGuards, boolean near, int broken, int mendPrice, int feastIn, boolean breadGiven, boolean revolt, int standing, int strength, int left, int price, boolean out,
        boolean led, List<Candidate> candidates, List<Component> notes) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<HoldingViewPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("holding_view"));

    /** Ein Bewerber: seine Art, Mann oder Frau, sein Name. */
    public record Candidate(int kind, boolean female, Component name) {}

    public static final StreamCodec<RegistryFriendlyByteBuf, HoldingViewPayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        buffer.writeUtf(p.realm);
        buffer.writeVarInt(p.steward + 1);
        buffer.writeBoolean(p.female);
        ComponentSerialization.STREAM_CODEC.encode(buffer, p.name);
        for (int number : new int[] {p.reign, p.mood, p.trend + 100, p.danger, p.tax, p.coffers, p.income, p.costs, p.guards, p.men, p.maxGuards, p.broken, p.mendPrice, p.feastIn, p.standing,
                p.strength, p.left, p.price}) {
            buffer.writeVarInt(Math.max(0, number));
        }
        buffer.writeBoolean(p.near);
        buffer.writeBoolean(p.breadGiven);
        buffer.writeBoolean(p.revolt);
        buffer.writeBoolean(p.out);
        buffer.writeBoolean(p.led);
        buffer.writeVarInt(p.candidates.size());
        for (Candidate one : p.candidates) {
            buffer.writeVarInt(one.kind);
            buffer.writeBoolean(one.female);
            ComponentSerialization.STREAM_CODEC.encode(buffer, one.name);
        }
        buffer.writeVarInt(p.notes.size());
        for (Component note : p.notes) {
            ComponentSerialization.STREAM_CODEC.encode(buffer, note);
        }
    }, buffer -> {
        String realm = buffer.readUtf();
        int steward = buffer.readVarInt() - 1;
        boolean female = buffer.readBoolean();
        Component name = ComponentSerialization.STREAM_CODEC.decode(buffer);
        int[] n = new int[18];
        for (int i = 0; i < n.length; i++) {
            n[i] = buffer.readVarInt();
        }
        boolean near = buffer.readBoolean();
        boolean bread = buffer.readBoolean();
        boolean revolt = buffer.readBoolean();
        boolean out = buffer.readBoolean();
        boolean led = buffer.readBoolean();
        List<Candidate> candidates = new ArrayList<>();
        for (int i = buffer.readVarInt(); i > 0; i--) {
            candidates.add(new Candidate(buffer.readVarInt(), buffer.readBoolean(), ComponentSerialization.STREAM_CODEC.decode(buffer)));
        }
        List<Component> notes = new ArrayList<>();
        for (int i = buffer.readVarInt(); i > 0; i--) {
            notes.add(ComponentSerialization.STREAM_CODEC.decode(buffer));
        }
        return new HoldingViewPayload(realm, steward, female, name, n[0], n[1], n[2] - 100, n[3], n[4], n[5], n[6], n[7], n[8], n[9], n[10], near, n[11], n[12], n[13], bread, revolt, n[14], n[15],
                n[16], n[17], out, led, candidates, notes);
    });

    @Override
    public CustomPacketPayload.Type<HoldingViewPayload> type() {
        return TYPE;
    }
}
