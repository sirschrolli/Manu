package io.github.sirschrolli.kingdomsatwar.client.group;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.ComboPayload;
import io.github.sirschrolli.kingdomsatwar.network.DownedPayload;
import io.github.sirschrolli.kingdomsatwar.network.GroupPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.Nullable;

/** Was das eigene Spiel über die Gruppe, über Gefallene und über die laufende Kombo weiß (seit 1.0 Beta 18). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class GroupClient {
    private static final GroupPayload NONE = new GroupPayload(new UUID(0L, 0L), List.of(), List.of(), false);
    private static GroupPayload group = NONE;
    /** Wer am Boden liegt, und wann das Spiel es zuletzt gehört hat (Millisekunden). */
    private static final Map<UUID, Down> DOWN = new HashMap<>();

    /** Ein Gefallener: der letzte Stand vom Server; die Uhr läuft dazwischen von selbst weiter. */
    public record Down(DownedPayload state, long heard) {
        /** Sekunden, die ihm noch bleiben. */
        public float seconds() {
            float passed = this.state.help() > 0.0f ? 0.0f : (Util.getMillis() - this.heard) / 1000.0f;
            return Math.max(0.0f, this.state.left() / 20.0f - passed);
        }
    }

    private GroupClient() {}

    static Identifier sprite(String name) {
        return KingdomsAtWar.id("group/" + name);
    }

    // =====================================================================================
    // Zustand
    // =====================================================================================

    public static GroupPayload group() {
        return group;
    }

    /** Die anderen Mitglieder der Gruppe. */
    public static List<GroupPayload.Entry> mates() {
        Player player = Minecraft.getInstance().player;
        if (player == null || group.members().isEmpty()) {
            return List.of();
        }
        List<GroupPayload.Entry> mates = new ArrayList<>(group.members());
        mates.removeIf(entry -> entry.id().equals(player.getUUID()));
        return mates;
    }

    public static boolean isMember(UUID id) {
        return group.members().stream().anyMatch(entry -> entry.id().equals(id));
    }

    public static boolean leads() {
        Player player = Minecraft.getInstance().player;
        return player != null && !group.members().isEmpty() && group.leader().equals(player.getUUID());
    }

    public static @Nullable Down down(UUID id) {
        Down down = DOWN.get(id);
        // zwei Sekunden nichts gehört: Er ist fort oder in einer anderen Welt
        return down == null || Util.getMillis() - down.heard() > 2000L ? null : down;
    }

    public static PlayerSkin skin(UUID id) {
        var connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(id);
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(id);
    }

    // =====================================================================================
    // Anmeldung
    // =====================================================================================

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.CHAT, GroupHud.LAYER, GroupHud::render);
        event.registerBelow(VanillaGuiLayers.CROSSHAIR, DownedOverlay.EDGE_LAYER, DownedOverlay::renderEdge);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, DownedOverlay.LAYER, DownedOverlay::render);
        event.registerAbove(DownedOverlay.LAYER, ComboHud.LAYER, ComboHud::render);
    }

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(GroupPayload.TYPE, GroupClient::onGroup);
        event.register(DownedPayload.TYPE, GroupClient::onDowned);
        event.register(ComboPayload.TYPE, (payload, context) -> ComboHud.hit(payload));
    }

    private static void onGroup(GroupPayload payload, IPayloadContext context) {
        group = payload;
        if (Minecraft.getInstance().gui.screen() instanceof GroupScreen screen) {
            screen.changed();
        }
    }

    private static void onDowned(DownedPayload payload, IPayloadContext context) {
        Player self = Minecraft.getInstance().player;
        boolean fallen = payload.left() > 0;
        if (self != null && self.getUUID().equals(payload.player())) {
            // die eigene Haltung rechnet das eigene Spiel – die der anderen kommt vom Server
            Pose wanted = fallen ? Pose.SWIMMING : null;
            if (self.getForcedPose() != wanted) {
                self.setForcedPose(wanted);
            }
        }
        if (fallen) {
            DOWN.put(payload.player(), new Down(payload, Util.getMillis()));
        } else {
            DOWN.remove(payload.player());
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        group = NONE;
        DOWN.clear();
        ComboHud.forget();
    }

    /** Für die Vorführung: ein Stand ohne Server. */
    public static void show(GroupPayload payload) {
        group = payload;
    }

    public static void show(DownedPayload payload) {
        DOWN.put(payload.player(), new Down(payload, Util.getMillis()));
    }
}
