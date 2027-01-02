package io.github.sirschrolli.kingdomsatwar.event;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.ServerVersionPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Läuft auf dem Server dieselbe Fassung der Mod wie beim Spieler (seit 1.1.7)? Alle Fassungen von 1.1 an vertragen sich, darum merkt niemand, wenn die neue
 * Datei nur beim Spieler liegt: Was der Server entscheidet (Wesen, Beute, Siedlungen), bleibt dann beim Alten. Jetzt sagt es eine Zeile im Chat.
 *
 * <p>Der Server nennt beim Betreten seine Fassung ({@link ServerVersionPayload}); das Spiel vergleicht ({@code client/VersionClient}). Versteht das Spiel die
 * Nachricht nicht, ist es älter als 1.1.7, und der Server sagt es ihm selbst.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Versions {
    private Versions() {}

    /** Die Fassung, die hier läuft („1.1.7“). */
    public static String own() {
        return ModList.get().getModContainerById(KingdomsAtWar.MODID).map(mod -> mod.getModInfo().getVersion().toString()).orElse("?");
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.connection == null) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        ServerVersionPayload version = new ServerVersionPayload(own());
        if (player.connection.hasChannel(version)) {
            ModNetwork.send(player, version);
        } else if (server.isDedicatedServer() || server.isPublished()) {
            player.sendSystemMessage(old(player, version.version()));
        }
    }

    /** Für ein Spiel, das diesen Text noch nicht kennt: gleich in seiner Sprache. */
    static Component old(ServerPlayer player, String version) {
        boolean german = player.clientInformation().language().startsWith("de");
        return Component.literal(german
                ? "Kingdoms at War: Auf diesem Server läuft " + version + ", bei dir noch eine ältere Fassung. Hol dir am besten dieselbe Datei."
                : "Kingdoms at War: This server runs " + version + ", but you have an older version. It is best to use the same file.").withStyle(ChatFormatting.GOLD);
    }
}
