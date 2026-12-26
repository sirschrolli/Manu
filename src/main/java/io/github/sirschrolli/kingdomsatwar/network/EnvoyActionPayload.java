package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server: Der Spieler nimmt beim Gesandten {@code entity} das Angebot {@code offer} an (seit 3.0.2). */
public record EnvoyActionPayload(int entity, String offer) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<EnvoyActionPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("envoy_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EnvoyActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EnvoyActionPayload::entity,
            ByteBufCodecs.STRING_UTF8, EnvoyActionPayload::offer,
            EnvoyActionPayload::new);

    @Override
    public CustomPacketPayload.Type<EnvoyActionPayload> type() {
        return TYPE;
    }

    /** Auf dem Server: Gesandter, Entfernung, Angebot und Preis werden dort geprüft; danach kommt das Fenster aufgefrischt zurück. */
    static void handle(EnvoyActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!(level.getEntity(payload.entity()) instanceof RealmEnvoyEntity envoy) || !envoy.isAlive()
                || player.distanceToSqr(envoy) > (RealmEnvoyEntity.TALK_RANGE + 2.0) * (RealmEnvoyEntity.TALK_RANGE + 2.0)) {
            return;
        }
        Diplomacy.Offer offer = Diplomacy.Offer.byId(payload.offer());
        if (offer == null) {
            return;
        }
        Diplomacy.Result result = Diplomacy.act(level, player, envoy, offer);
        ModNetwork.send(player, OpenEnvoyPayload.of(level, player, envoy, result.message(), result.success()));
    }
}
