package io.github.sirschrolli.kingdomsatwar.urmeer;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.jspecify.annotations.Nullable;

/**
 * Das Urmeer aus der Zeit vor 2.0 war hundertdreißig Blöcke tief; das neue reicht sechshundert hinab, die alten Chunks passen nicht hinein. Deshalb entsteht das
 * ganze Urmeer einmal neu (seine Wahl vom 1.1.2027): Beim ersten Start mit der neuen Fassung wird der alte Ordner der Dimension beiseitegelegt – nicht gelöscht,
 * er liegt danach unter {@code kingdomsatwar_alt} im Weltordner –, und die Dimension beginnt von vorn. Alles andere in der Welt bleibt, wie es ist.
 *
 * <p>In der Dimension liegt ein Zettel ({@link #NOTE}), auf dem steht, wie tief sie ist. Fehlt er, obwohl es dort schon Chunks gibt, ist sie alt. Wer gerade im
 * alten Urmeer war, den trägt die Flut beim nächsten Betreten der Welt nach Hause; die Tore dorthin vergisst die Welt, sie öffnen sich neu.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class OldUrmeer {
    public static final String NOTE = "kingdomsatwar_tiefe.txt";
    public static final String ASIDE = "kingdomsatwar_alt";
    /** Was auf dem Zettel steht: die Tiefe und ob die alten Tore schon vergessen sind. */
    private static final String DEPTH = "unten=" + UrmeerTerrain.MIN_Y;
    private static final String CLEAR = "tore=vergessen";
    /** An jedem Spieler: in welchem Urmeer er zuletzt war (so tief ging es hinab). */
    private static final String SEEN = "kingdomsatwar_urmeer";

    private OldUrmeer() {}

    @SubscribeEvent
    static void onServerAboutToStart(ServerAboutToStartEvent event) {
        Path root = event.getServer().getWorldPath(LevelResource.ROOT);
        try {
            renew(root, DimensionType.getStorageFolder(UrmeerDimension.LEVEL, root));
        } catch (IOException e) {
            KingdomsAtWar.LOGGER.error("Das alte Urmeer ließ sich nicht beiseitelegen. Bitte den Server anhalten und den Ordner der Dimension kingdomsatwar:urmeer von Hand verschieben.", e);
        }
    }

    /**
     * Legt ein altes Urmeer beiseite und hinterlässt den Zettel.
     *
     * @param root   der Weltordner
     * @param folder der Ordner der Dimension
     * @return wohin das alte Urmeer kam ({@code null}: Es gab keins)
     */
    public static @Nullable Path renew(Path root, Path folder) throws IOException {
        Path note = folder.resolve(NOTE);
        if (Files.exists(note) && Files.readString(note, StandardCharsets.UTF_8).contains(DEPTH)) {
            return null;
        }
        Path aside = null;
        boolean old = false;
        if (Files.isDirectory(folder.resolve("region"))) {
            try (Stream<Path> regions = Files.list(folder.resolve("region"))) {
                old = regions.findAny().isPresent();
            }
        }
        if (old) {
            Path shelf = root.resolve(ASIDE);
            Files.createDirectories(shelf);
            aside = shelf.resolve("urmeer");
            for (int i = 2; Files.exists(aside); i++) {
                aside = shelf.resolve("urmeer_" + i);
            }
            Files.move(folder, aside);
            KingdomsAtWar.LOGGER.info("Das alte Urmeer liegt jetzt unter {}; die Dimension entsteht neu.", aside);
        }
        Files.createDirectories(folder);
        Files.writeString(note, DEPTH + "\n" + (old ? "" : CLEAR + "\n"), StandardCharsets.UTF_8);
        return aside;
    }

    /** Die Welten sind geladen: Jetzt vergisst die Oberwelt, wo im alten Urmeer Tore standen. */
    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        Path root = server.getWorldPath(LevelResource.ROOT);
        Path note = DimensionType.getStorageFolder(UrmeerDimension.LEVEL, root).resolve(NOTE);
        try {
            if (Files.exists(note) && !Files.readString(note, StandardCharsets.UTF_8).contains(CLEAR)) {
                forgetGates(server.overworld());
                Files.writeString(note, DEPTH + "\n" + CLEAR + "\n", StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            KingdomsAtWar.LOGGER.error("Der Zettel im Urmeer ließ sich nicht schreiben", e);
        }
    }

    public static int forgetGates(ServerLevel overworld) {
        TideGateState state = TideGateState.of(overworld);
        int n = 0;
        for (TideGateState.Gate gate : state.gates()) {
            if (gate.dimension().equals(UrmeerDimension.LEVEL)) {
                state.remove(gate);
                n++;
            }
        }
        if (n > 0) {
            state.save(overworld);
        }
        return n;
    }

    // ------------------------------------------------------------------ Wer noch im alten Urmeer war

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level().dimension().equals(UrmeerDimension.LEVEL) && !knows(player)) {
            bringHome(player);
        }
    }

    @SubscribeEvent
    static void onChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getTo().equals(UrmeerDimension.LEVEL)) {
            remember(event.getEntity());
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity().level().dimension().equals(UrmeerDimension.LEVEL)) {
            remember(event.getEntity());
        }
    }

    static boolean knows(Player player) {
        return player.getPersistentData().getIntOr(SEEN, 0) == UrmeerTerrain.MIN_Y;
    }

    static void remember(Player player) {
        player.getPersistentData().putInt(SEEN, UrmeerTerrain.MIN_Y);
    }

    /** Dorthin, wo er auch nach dem Tod aufwachte: an sein Bett oder an den Anfang der Welt. */
    static void bringHome(ServerPlayer player) {
        TeleportTransition home = player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
        if (home.newLevel().dimension().equals(UrmeerDimension.LEVEL)) {
            // (sein Bett stand im alten Urmeer)
            remember(player);
        }
        player.teleport(home);
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.urmeer_reborn"));
    }
}
