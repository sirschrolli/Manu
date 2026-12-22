package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.group.Lobby;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Spiel an Server (seit 1.0 Beta 18): die Antwort auf die Frage beim Start und die Knöpfe im Warteraum. {@code on}: bei der Antwort, ob die
 * Welt sie sich merken soll; sonst, ob das Kästchen oder der Knopf an ist. Der Server prüft alles selbst.
 */
public record LobbyActionPayload(Action action, boolean on) implements CustomPacketPayload {
    public enum Action {
        /** Allein spielen (auch „Doch allein spielen“ im Warteraum) … */
        ALONE,
        /** … oder gemeinsam: der Warteraum öffnet sich. */
        TOGETHER,
        /** Bereit oder doch noch nicht. */
        READY,
        /** Das Kästchen „Intro zusammen ansehen“ des Gastgebers. */
        INTRO,
        /** Der Gastgeber drückt auf „Gemeinsam starten“. */
        START,
        /** Das gemeinsame Intro ist zu Ende oder übersprungen: Man spielt. */
        WATCHED,
        /** Im Gruppenfenster: beim Start wieder fragen, immer allein, immer gemeinsam. */
        REMEMBER_NOTHING, REMEMBER_ALONE, REMEMBER_TOGETHER;

        private static final Action[] ALL = values();
    }

    public static final CustomPacketPayload.Type<LobbyActionPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("lobby_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LobbyActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.map(i -> Action.ALL[Math.floorMod(i, Action.ALL.length)], Action::ordinal), LobbyActionPayload::action,
            ByteBufCodecs.BOOL, LobbyActionPayload::on, LobbyActionPayload::new);

    public LobbyActionPayload(Action action) {
        this(action, false);
    }

    @Override
    public CustomPacketPayload.Type<LobbyActionPayload> type() {
        return TYPE;
    }

    static void handle(LobbyActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Lobby.act(player, payload);
        }
    }
}
