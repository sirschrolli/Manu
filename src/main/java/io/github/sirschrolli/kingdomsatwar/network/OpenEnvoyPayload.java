package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Server an Spiel: das Fenster des Gesandten {@code entity} öffnen oder auffrischen (seit 3.0.2) – das Reich, wie man zu ihm steht
 * ({@link Diplomacy.Standing}), ob es tributpflichtig ist, wie viel seiner Besatzung es verloren hat (in Prozent), wie viele eigene
 * Soldaten es gefangen hält, und die Angebote; dazu die Antwort auf das letzte Angebot ({@code feedback}, leer: keine). {@code goodwill}:
 * wie gern es den Spieler hat (seit 2.0, {@link io.github.sirschrolli.kingdomsatwar.war.Goodwill}); {@code hold}: wie fest es steht
 * ({@link io.github.sirschrolli.kingdomsatwar.war.fall.Hold.Mood}).
 */
public record OpenEnvoyPayload(int entity, String realm, String standing, boolean tributary, int losses, int captives, List<Line> offers,
        Component feedback, boolean good, int goodwill, int hold) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenEnvoyPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_envoy"));

    /** Ein Angebot: was, Preis in Bronze (negativ: man bekommt), ob es geht, und eine Zeile dazu (oder warum es nicht geht). */
    public record Line(String offer, int price, boolean enabled, Component note) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Line> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Line::offer,
                ByteBufCodecs.VAR_INT, Line::price,
                ByteBufCodecs.BOOL, Line::enabled,
                ComponentSerialization.STREAM_CODEC, Line::note,
                Line::new);
    }

    private static final StreamCodec<RegistryFriendlyByteBuf, List<Line>> LINES = Line.STREAM_CODEC.apply(ByteBufCodecs.list());
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenEnvoyPayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        buffer.writeVarInt(p.entity);
        buffer.writeUtf(p.realm);
        buffer.writeUtf(p.standing);
        buffer.writeBoolean(p.tributary);
        buffer.writeVarInt(p.losses);
        buffer.writeVarInt(p.captives);
        LINES.encode(buffer, p.offers);
        ComponentSerialization.STREAM_CODEC.encode(buffer, p.feedback);
        buffer.writeBoolean(p.good);
        buffer.writeByte(p.goodwill);
        buffer.writeByte(p.hold);
    }, buffer -> new OpenEnvoyPayload(buffer.readVarInt(), buffer.readUtf(), buffer.readUtf(), buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt(), LINES.decode(buffer),
            ComponentSerialization.STREAM_CODEC.decode(buffer), buffer.readBoolean(), buffer.readByte(), buffer.readByte()));

    /** Das Fenster für diesen Spieler beim Gesandten {@code envoy}, mit der Antwort {@code feedback} (oder ohne). */
    public static OpenEnvoyPayload of(ServerLevel level, ServerPlayer player, RealmEnvoyEntity envoy, @Nullable Component feedback, boolean good) {
        Realm realm = envoy.realm();
        RealmState state = RealmState.of(level);
        RealmState.Pact pact = state.pactIfPresent(realm, player.getUUID());
        List<Line> lines = new ArrayList<>();
        for (Diplomacy.Option option : Diplomacy.options(level, player, realm)) {
            lines.add(new Line(option.offer().id(), option.price(), option.enabled(), option.note()));
        }
        return new OpenEnvoyPayload(envoy.getId(), state.head(realm).key(), Diplomacy.standing(level, realm, player.getUUID()).id(),
                pact != null && pact.tributary(), (int) Math.round(Diplomacy.losses(level, realm) * 100.0),
                state.prisoners(realm, player.getUUID()).size(), lines, feedback == null ? Component.empty() : feedback, good,
                io.github.sirschrolli.kingdomsatwar.war.Goodwill.of(level, realm, player.getUUID()), io.github.sirschrolli.kingdomsatwar.war.fall.Hold.mood(level, realm).ordinal());
    }

    @Override
    public CustomPacketPayload.Type<OpenEnvoyPayload> type() {
        return TYPE;
    }
}
