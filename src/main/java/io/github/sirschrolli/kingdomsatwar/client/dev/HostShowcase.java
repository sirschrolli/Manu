package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Der Gastgeber der Netzprobe ({@code tools/werkstatt/umzug/netz.sh}): öffnet seine flache Welt im Heimnetz und wartet, bis der Gast ({@link MultiplayerCheck}) gekommen und wieder gegangen
 * ist. Anders als im Einzelspieler geht dabei jedes Paket wirklich über die Leitung.
 */
final class HostShowcase {
    static final int PORT = 25599;

    private HostShowcase() {}

    static void scene(Deque<Step> steps) {
        steps.add(Step.server(level -> {
            MinecraftServer server = level.getServer();
            server.setUsesAuthentication(false);                       // (der Gast hat hier kein Konto)
            boolean open = server.publishServer(MinecraftServer.MultiplayerScope.LAN, true, PORT);
            KingdomsAtWar.LOGGER.info("[Showcase] Netz: offen {} auf {}, Boden {}", open, PORT, level.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0));
        }));
        steps.add(Step.until(() -> players() > 1, 20 * 60 * 15));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] Netz: {} Spieler", players())));
        int[] alone = new int[1];
        steps.add((minecraft, ticks) -> {
            alone[0] = players() > 1 ? 0 : alone[0] + 1;
            return alone[0] > 200 || ticks > 20 * 60 * 45;
        });
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] Netz: der Gast ist fort")));
    }

    private static int players() {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null ? 0 : server.getPlayerList().getPlayerCount();
    }
}
