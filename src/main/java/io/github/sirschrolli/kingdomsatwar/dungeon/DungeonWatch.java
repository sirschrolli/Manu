package io.github.sirschrolli.kingdomsatwar.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Zusehen (seit 3.2.13): Wer in einem Dungeon stirbt, während noch andere darin sind, wählt auf dem Todesbildschirm: einfach wiederbeleben
 * oder den anderen zusehen. Wer zusieht, sieht nur aus ihrer Sicht zu: als Zuschauer, der an einem von ihnen hängt, ohne umherzufliegen
 * (wer sich losmacht, hängt gleich wieder an ihm).
 * Schleichen wechselt zum Nächsten, Springen bringt einen heim. Ist niemand mehr im Dungeon (alle gefallen oder draußen) oder stürzt er
 * ein, steht man wieder vor seinem Schlund – in der Spielart von vorher (im Hardcore-Modus bleibt man Zuschauer). Wer zusieht, steht
 * am Spieler ({@link ModAttachments#DUNGEON_WATCH}) und übersteht so auch das Abmelden.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonWatch {
    /** Wer zusieht: in welchem Dungeon und in welcher Spielart er vorher war (leer: niemandem). */
    public record Watch(int dungeon, String mode) {
        public static final Watch NONE = new Watch(-1, "");
        public static final Codec<Watch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("dungeon").forGetter(Watch::dungeon),
                Codec.STRING.optionalFieldOf("mode", "survival").forGetter(Watch::mode)
        ).apply(instance, Watch::new));

        public boolean active() {
            return this.dungeon >= 0;
        }
    }

    /** Wer in welchem Dungeon gefallen ist (bis er wiederbelebt ist). */
    private static final Map<UUID, Integer> FALLEN = new HashMap<>();
    /** Wer auf dem Todesbildschirm „Den Gefährten zusehen“ gewählt hat (die anderen werden einfach wiederbelebt). */
    private static final Set<UUID> WANTS = new HashSet<>();
    /** Wer nach dem Wiederbeleben zusehen soll (im nächsten Tick). */
    private static final Map<UUID, Integer> PENDING = new HashMap<>();
    /** Wem jeder gerade zusieht. */
    private static final Map<UUID, UUID> TARGET = new HashMap<>();
    /** Wer geschlichen hat: Er sieht gleich dem Nächsten zu. */
    private static final Set<UUID> SWITCH = new HashSet<>();
    /** Wer gerade die Sprungtaste hält (erst ein neuer Druck bringt ihn heim). */
    private static final Set<UUID> JUMPING = new HashSet<>();

    private DungeonWatch() {}

    // =====================================================================================
    // Gefallen und wiederbelebt
    // =====================================================================================

    /** Wer im Dungeon fällt, während noch andere darin sind, kann ihnen nach dem Wiederbeleben zusehen. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()
                || !(player.level() instanceof ServerLevel realm) || !DungeonWorlds.isRealm(realm)) {
            return;
        }
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(realm.getServer()).at(player);
        if (dungeon == null || dungeon.collapsed()) {
            return;
        }
        WANTS.remove(player.getUUID());
        if (!targets(realm, dungeon.index(), player).isEmpty()) {
            // (auf dem Todesbildschirm: zusehen oder einfach wiederbeleben – vor dem Bildschirm selbst, damit er die Wahl schon kennt)
            FALLEN.put(player.getUUID(), dungeon.index());
            io.github.sirschrolli.kingdomsatwar.network.ModNetwork.send(player,
                    new io.github.sirschrolli.kingdomsatwar.network.DungeonWatchOfferPayload(true));
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.watch_offer").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Auf dem Todesbildschirm gewählt: nach dem Wiederbeleben den anderen zusehen (nur wer eben im Dungeon gefallen ist). */
    public static void chooseWatching(ServerPlayer player) {
        if (FALLEN.containsKey(player.getUUID())) {
            WANTS.add(player.getUUID());
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Integer index = FALLEN.remove(player.getUUID());
        if (index != null && WANTS.remove(player.getUUID())) {
            PENDING.put(player.getUUID(), index);
        }
        WANTS.remove(player.getUUID());
    }

    /**
     * Schleichen: Wer zusieht, wechselt zum Nächsten. Das geschieht zu Beginn des Server-Ticks (die Eingaben kommen zwischen den Ticks an)
     * – bevor das Spiel selbst ihn beim Schleichen loslässt und er umherfliegen könnte.
     */
    @SubscribeEvent
    static void onServerTickPre(ServerTickEvent.Pre event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (player.isShiftKeyDown() && watching(player)) {
                player.setShiftKeyDown(false);
                SWITCH.add(player.getUUID());
            }
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!PENDING.isEmpty()) {
            DungeonWorlds worlds = DungeonWorlds.of(server);
            for (Map.Entry<UUID, Integer> entry : List.copyOf(PENDING.entrySet())) {
                PENDING.remove(entry.getKey());
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                DungeonWorlds.Dungeon dungeon = worlds.byIndex(entry.getValue());
                if (player != null && player.isAlive() && dungeon != null && !begin(player, dungeon)) {
                    // (in der Zwischenzeit sind alle gefallen oder hinausgegangen)
                    player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.watch_none").withStyle(ChatFormatting.GOLD));
                }
            }
        }
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            Watch watch = player.getData(ModAttachments.DUNGEON_WATCH);
            if (watch.active()) {
                tick(player, watch);
            }
        }
    }

    // =====================================================================================
    // Zusehen
    // =====================================================================================

    /** Sieht dieser Spieler gerade im Dungeon zu? */
    public static boolean watching(ServerPlayer player) {
        return player.getData(ModAttachments.DUNGEON_WATCH).active();
    }

    /** Wem dieser Spieler gerade zusieht – oder {@code null}. */
    public static @Nullable ServerPlayer target(ServerPlayer player) {
        return player.getCamera() instanceof ServerPlayer target && target != player ? target : null;
    }

    /** Wem man in diesem Dungeon zusehen kann: allen, die darin leben (außer Zuschauern und dem Zuschauer selbst). */
    static List<ServerPlayer> targets(ServerLevel realm, int index, ServerPlayer watcher) {
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer player : realm.players()) {
            if (player != watcher && player.isAlive() && !player.isSpectator() && DungeonRealm.index(player.getX()) == index) {
                list.add(player);
            }
        }
        return list;
    }

    /**
     * Beginnt das Zusehen: Zuschauer (die Spielart von vorher gemerkt), an einem der anderen im Dungeon. Gibt zurück, ob es geklappt hat
     * (nicht, wenn niemand mehr darin ist oder der Dungeon eingestürzt ist).
     */
    public static boolean begin(ServerPlayer player, DungeonWorlds.Dungeon dungeon) {
        ServerLevel realm = DungeonWorlds.realm(player.level().getServer(), dungeon.theme());
        if (realm == null || dungeon.collapsed() || watching(player)) {
            return false;
        }
        List<ServerPlayer> targets = targets(realm, dungeon.index(), player);
        if (targets.isEmpty()) {
            return false;
        }
        player.setData(ModAttachments.DUNGEON_WATCH, new Watch(dungeon.index(), player.gameMode().getName()));
        player.setGameMode(GameType.SPECTATOR);
        look(player, targets.getFirst());
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.watch_begin").withStyle(ChatFormatting.GRAY));
        return true;
    }

    /** Jeden Tick für jeden, der zusieht: am Ziel bleiben, wechseln, heimgehen – oder enden, wenn niemand mehr da ist. */
    static void tick(ServerPlayer player, Watch watch) {
        MinecraftServer server = player.level().getServer();
        if (!player.isSpectator()) {
            // (jemand hat seine Spielart geändert – dann ist das Zusehen einfach vorbei)
            forget(player);
            return;
        }
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(server).byIndex(watch.dungeon());
        ServerLevel realm = dungeon == null ? null : DungeonWorlds.realm(server, dungeon.theme());
        List<ServerPlayer> targets = realm == null || dungeon.collapsed() ? List.of() : targets(realm, dungeon.index(), player);
        if (targets.isEmpty()) {
            stop(player, dungeon, "watch_end");
            return;
        }
        boolean jump = player.getLastClientInput().jump();
        if (jump && JUMPING.add(player.getUUID())) {
            stop(player, dungeon, "watch_left");
            return;
        }
        if (!jump) {
            JUMPING.remove(player.getUUID());
        }
        Entity camera = player.getCamera();
        boolean next = SWITCH.remove(player.getUUID());
        // (er bleibt, wo er ist, solange er an einem von ihnen hängt und auch dort ist – nicht etwa in eine andere Welt versetzt)
        if (!next && camera instanceof ServerPlayer current && targets.contains(current) && player.level() == current.level()
                && player.distanceToSqr(current) < 8.0 * 8.0) {
            // (alle halbe Sekunde noch einmal sagen, an wem er hängt: Kannte sein Client den anderen noch nicht – gerade erst
            // wiederbelebt, in eine andere Welt versetzt –, hätte er es überhört und flöge frei umher)
            if (server.getTickCount() % 10 == 0) {
                player.connection.send(new ClientboundSetCameraPacket(current));
            }
            return;
        }
        look(player, choose(targets, TARGET.get(player.getUUID()), next));
    }

    /** Wem man als Nächstes zusieht: dem nach dem bisherigen ({@code next}) – oder wieder dem bisherigen, wenn er noch da ist. */
    static ServerPlayer choose(List<ServerPlayer> targets, @Nullable UUID last, boolean next) {
        int at = -1;
        for (int i = 0; i < targets.size(); i++) {
            if (targets.get(i).getUUID().equals(last)) {
                at = i;
            }
        }
        if (at < 0) {
            return targets.getFirst();
        }
        return next ? targets.get((at + 1) % targets.size()) : targets.get(at);
    }

    /** Für Tests: zum Nächsten wechseln (wie beim Schleichen). */
    public static void switchNext(ServerPlayer player) {
        SWITCH.add(player.getUUID());
    }

    /** Für Tests: ein Tick des Zusehens für diesen Spieler (sonst geschieht das am Ende jedes Server-Ticks). */
    public static void update(ServerPlayer player) {
        Watch watch = player.getData(ModAttachments.DUNGEON_WATCH);
        if (watch.active()) {
            tick(player, watch);
        }
    }

    private static void look(ServerPlayer player, ServerPlayer target) {
        TARGET.put(player.getUUID(), target.getUUID());
        if (player.getCamera() == target) {
            // (er hängt schon an ihm, ist aber nicht bei ihm: neu anhängen – das versetzt ihn wieder dorthin)
            player.setCamera(player);
        }
        player.setCamera(target);
    }

    /** Das Zusehen ist vorbei: die Spielart von vorher, vor den Schlund des Dungeons (oder ans eigene Bett). */
    public static void stop(ServerPlayer player, DungeonWorlds.@Nullable Dungeon dungeon, String why) {
        Watch watch = player.getData(ModAttachments.DUNGEON_WATCH);
        forget(player);
        player.setCamera(player);
        player.setGameMode(GameType.byName(watch.mode(), GameType.SURVIVAL));
        DungeonWorlds.sendHome(player, dungeon);
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon." + why).withStyle(ChatFormatting.GOLD));
    }

    private static void forget(ServerPlayer player) {
        player.setData(ModAttachments.DUNGEON_WATCH, Watch.NONE);
        TARGET.remove(player.getUUID());
        SWITCH.remove(player.getUUID());
        JUMPING.remove(player.getUUID());
    }
}
