package io.github.sirschrolli.kingdomsatwar.group;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.network.LobbyActionPayload;
import io.github.sirschrolli.kingdomsatwar.network.LobbyActionPayload.Action;
import io.github.sirschrolli.kingdomsatwar.network.LobbyPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.StartIntroPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.HttpUtil;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.Util;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jspecify.annotations.Nullable;

/**
 * Allein oder gemeinsam (seit 1.0 Beta 17): Wer seine Welt betritt, wird zuerst gefragt, wie er spielen will. „Allein spielen“ legt gleich
 * los. „Gemeinsam spielen“ öffnet die Welt fürs Heimnetz, und alle, die kommen, landen im Warteraum: Dort sieht man, wer da und wer bereit
 * ist, und der Gastgeber startet für alle zugleich – drei, zwei, eins, dann gehören alle zu einer Gruppe ({@link Groups#gather}), und das
 * Intro läuft bei allen im selben Augenblick los.
 *
 * <p>Solange man vor der Frage oder im Warteraum steht, geschieht einem nichts ({@link #safe}): kein Schaden, kein Hunger, niemand greift
 * an, und solange nicht schon jemand anders spielt, steht auch die Uhr der Welt still. Alles, was einen sonst beim Betreten begrüßt, wartet
 * bis zum Start ({@link #greet}). Dass man dabei stehen bleibt, wo man ist, besorgt das eigene Spiel ({@code LobbyClient}).
 *
 * <p>Auf einem eigenen Server fragt niemand (seit 1.0 Beta 17.3): Dort spielt man nie allein, also öffnet der allererste Spieler einer
 * frischen Welt gleich den Warteraum, und alle, die kommen, treffen sich dort (Einstellung {@code askFirstPlayer}). Gastgeber ist, wer
 * zuerst da war – kommt jemand mit Verwaltungsrechten dazu, übernimmt er. Wer später dazukommt, wenn kein Warteraum offen ist, spielt
 * einfach mit.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Lobby {
    /** So lange (Ticks) zählt es herunter: drei, zwei, eins. */
    public static final int COUNTDOWN = 60;
    /** So lange (Ticks) ist man beim gemeinsamen Intro höchstens geschützt, falls sein Spiel nie meldet, dass es vorbei ist: zehn Minuten (mit Lied). */
    private static final int WATCH_LIMIT = 12000;
    /** So oft wird versucht, die Welt zu öffnen, bevor es heißt, es gehe nicht. */
    private static final int TRIES = 5;
    /** Was sich eine Welt merken kann. */
    public static final String ALONE = "alone";
    public static final String TOGETHER = "together";
    /** In den Vorführungen fragt niemand (die Bilder sollen die Welt zeigen). */
    private static final boolean SHOWCASE = System.getProperty("kingdomsatwar.showcase") != null;

    /**
     * Was die Welt über ihren Start weiß (an der Oberwelt): die gemerkte Antwort, wie weit sie ist ({@link #UNKNOWN}: neu oder aus einer
     * älteren Version, {@link #ASKED}: schon gefragt, aber noch hat niemand losgelegt, {@link #BEGUN}: es ist jemand losgezogen) und ob wir
     * ihre Uhr angehalten haben (endet das Spiel mittendrin, läuft sie beim nächsten Mal weiter).
     */
    public record Memory(String choice, int stage, boolean held) {
        public static final int UNKNOWN = 0;
        public static final int ASKED = 1;
        public static final int BEGUN = 2;
        public static final Memory NONE = new Memory("", UNKNOWN, false);
        public static final Codec<Memory> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("choice", "").forGetter(Memory::choice),
                Codec.INT.optionalFieldOf("stage", UNKNOWN).forGetter(Memory::stage),
                Codec.BOOL.optionalFieldOf("held", false).forGetter(Memory::held)).apply(i, Memory::new));

        Memory choose(String next) {
            return new Memory(next, this.stage, this.held);
        }

        Memory reach(int next) {
            return new Memory(this.choice, Math.max(this.stage, next), this.held);
        }

        Memory hold(boolean next) {
            return new Memory(this.choice, this.stage, next);
        }
    }

    /** Wer beim Betreten gefragt wird: niemand, der Besitzer der Welt oder der erste Spieler eines Servers. */
    public enum Ask {
        NOBODY, WORLD, SERVER
    }

    /** Die offene Frage: an wen und welche. */
    private record Question(UUID player, Ask kind) {}

    private static final class Room {
        /** Wer da ist – in der Reihenfolge des Kommens – und ob er bereit ist. */
        final Map<UUID, Boolean> players = new LinkedHashMap<>();
        UUID host;
        /** „Intro zusammen ansehen“, wie der Gastgeber es gewählt hat ({@code null}: noch gar nicht). */
        @Nullable Boolean intro;
        /** Ticks bis zum Start (−1: noch nicht gedrückt). */
        int countdown = -1;
        /** Die Welt muss noch fürs Heimnetz geöffnet werden; erst ab {@code retryAt} (Tick des Servers) der nächste Versuch. */
        boolean toOpen;
        int tries;
        int retryAt;
        /** Wir haben sie geöffnet (und schließen sie wieder, wenn es doch allein losgeht). */
        boolean opened;
        boolean failed;
        String address = "";
        int port;

        Room(UUID host) {
            this.host = host;
        }
    }

    /** Wer gerade wartet – vor der Frage oder im Warteraum –, und wie satt er dabei war. */
    private static final Map<UUID, CompoundTag> WAITING = new ConcurrentHashMap<>();
    /** Wer nach dem gemeinsamen Start das Intro ansieht, und bis zu welchem Tick des Servers er dabei höchstens geschützt ist. */
    private static final Map<UUID, Integer> WATCHING = new ConcurrentHashMap<>();
    /** Begrüßungen, die bis zum Start warten. */
    private static final Map<UUID, List<Consumer<ServerPlayer>>> GREETINGS = new ConcurrentHashMap<>();
    private static @Nullable Room room;
    private static @Nullable Question question;
    /** Die Uhrzeit, bei der wir die Uhr der Oberwelt angehalten haben (−1: sie läuft). */
    private static long heldAt = -1L;
    /** Nur für die Spieltests: Wer eben kommt, wird so gefragt. */
    private static @Nullable Ask trial;

    private Lobby() {}

    // =====================================================================================
    // Wer wartet
    // =====================================================================================

    /** Steht er vor der Frage oder im Warteraum? */
    public static boolean waits(Entity player) {
        return !WAITING.isEmpty() && WAITING.containsKey(player.getUUID());
    }

    /** Kann ihm gerade nichts geschehen (er wartet oder sieht nach dem gemeinsamen Start noch das Intro)? */
    public static boolean safe(Entity entity) {
        return waits(entity) || !WATCHING.isEmpty() && WATCHING.containsKey(entity.getUUID());
    }

    /** Ist gerade ein Warteraum offen? */
    public static boolean isOpen() {
        return room != null;
    }

    /** Warten alle, die da sind – spielt also noch niemand? */
    private static boolean everyoneWaits(MinecraftServer server) {
        if (WAITING.isEmpty()) {
            return false;
        }
        if (trial != null) {
            return true;   // auf dem Testserver stehen immer noch andere herum
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!WAITING.containsKey(player.getUUID())) {
                return false;
            }
        }
        return true;
    }

    /** Begrüßt den Spieler: gleich – oder, solange er noch wartet, sobald er losspielt. */
    public static void greet(ServerPlayer player, Consumer<ServerPlayer> greeting) {
        if (waits(player)) {
            GREETINGS.computeIfAbsent(player.getUUID(), id -> new ArrayList<>()).add(greeting);
        } else {
            greeting.accept(player);
        }
    }

    // =====================================================================================
    // Was sich die Welt merkt
    // =====================================================================================

    public static Memory memory(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.START_MEMORY);
    }

    private static void remember(MinecraftServer server, Memory memory) {
        server.overworld().setData(ModAttachments.START_MEMORY, memory);
    }

    /** Gehört ihm diese Welt (Einzelspieler oder von ihm geöffnet)? */
    private static boolean owns(MinecraftServer server, ServerPlayer player) {
        return trial == Ask.WORLD || !server.isDedicatedServer() && server.isSingleplayerOwner(player.nameAndId());
    }

    private static boolean ownServer(MinecraftServer server) {
        return trial == Ask.SERVER || server.isDedicatedServer();
    }

    // =====================================================================================
    // Betreten
    // =====================================================================================

    /** Vor allen anderen: Die Begrüßungen müssen schon wissen, ob er wartet. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            arrive(player);
        }
    }

    private static void arrive(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (room == null && question != null) {
            // jemand kommt dazu, während der Erste noch überlegt: Damit ist die Frage beantwortet
            ServerPlayer first = server.getPlayerList().getPlayer(question.player());
            if (first != null && first != player) {
                open(server, first);
            }
        }
        if (room != null) {
            enter(server, player);
            return;
        }
        Ask ask = whom(server, player);
        String choice = memory(server).choice();
        if (ask == Ask.SERVER) {
            remember(server, memory(server).reach(Memory.ASKED));
            open(server, player);
        } else if (ask == Ask.WORLD && TOGETHER.equals(choice)) {
            open(server, player);
        } else if (ask == Ask.WORLD && !ALONE.equals(choice)) {
            remember(server, memory(server).reach(Memory.ASKED));
            ask(player, ask);
        } else if (owns(server, player)) {
            send(player);   // sein Gruppenfenster zeigt, was sich die Welt gemerkt hat
        }
    }

    /** Stellt ihm die Frage (auch für die Vorführung). */
    public static void ask(ServerPlayer player, Ask kind) {
        question = new Question(player.getUUID(), kind);
        hold(player);
        send(player);
    }

    private static Ask whom(MinecraftServer server, ServerPlayer player) {
        if (trial != null) {
            return trial;
        }
        if (SHOWCASE || server instanceof GameTestServer) {
            return Ask.NOBODY;
        }
        if (server.isDedicatedServer()) {
            return ModServerConfig.ASK_FIRST_PLAYER.get() && fresh(server, player) ? Ask.SERVER : Ask.NOBODY;
        }
        return owns(server, player) ? Ask.WORLD : Ask.NOBODY;
    }

    /** Eine frische Welt: Noch hat niemand losgelegt – er kennt das Intro nicht, und außer ihm war auch noch keiner da. */
    private static boolean fresh(MinecraftServer server, ServerPlayer player) {
        return switch (memory(server).stage()) {
            case Memory.BEGUN -> false;
            case Memory.ASKED -> true;
            default -> !player.getData(ModAttachments.INTRO_SEEN)
                    && !playedBefore(server.getWorldPath(LevelResource.PLAYER_DATA_DIR), player.getUUID());
        };
    }

    /** Liegt in diesem Ordner der Spielstand eines anderen? (So verraten sich Welten aus älteren Versionen, die von der Frage nichts wissen.) */
    public static boolean playedBefore(Path folder, UUID except) {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString()).anyMatch(name -> name.endsWith(".dat") && !name.startsWith(except.toString()));
        } catch (IOException e) {
            return false;   // den Ordner gibt es noch nicht
        }
    }

    // =====================================================================================
    // Der Warteraum
    // =====================================================================================

    private static void open(MinecraftServer server, ServerPlayer host) {
        question = null;
        room = new Room(host.getUUID());
        room.toOpen = !server.isDedicatedServer() && !(server instanceof GameTestServer);
        KingdomsAtWar.LOGGER.info("[Warteraum] offen, Gastgeber {}", host.getGameProfile().name());
        enter(server, host);
    }

    private static void enter(MinecraftServer server, ServerPlayer player) {
        hold(player);
        // der Gastgeber ist immer bereit: Er drückt auf Start
        room.players.put(player.getUUID(), player.getUUID().equals(room.host));
        operatorLeads(server, room);
        tell(server);
    }

    /** Eigener Server: Wer ihn verwaltet ({@code op}), führt auch den Warteraum – selbst wenn andere vor ihm da waren. */
    private static boolean operatorLeads(MinecraftServer server, Room room) {
        if (!ownServer(server) || room.countdown >= 0) {
            return false;
        }
        ServerPlayer host = server.getPlayerList().getPlayer(room.host);
        if (host != null && room.players.containsKey(room.host) && runsServer(server, host)) {
            return false;
        }
        Optional<ServerPlayer> operator = here(server, room).stream().filter(player -> runsServer(server, player)).findFirst();
        operator.ifPresent(player -> {
            room.players.replace(room.host, false);
            lead(server, room, player);
        });
        return operator.isPresent();
    }

    private static boolean runsServer(MinecraftServer server, ServerPlayer player) {
        return server.getPlayerList().isOp(player.nameAndId());
    }

    /** Von jetzt an führt er den Warteraum, und alle dort erfahren es. */
    private static void lead(MinecraftServer server, Room room, ServerPlayer next) {
        room.host = next.getUUID();
        room.players.put(room.host, true);
        Component message = Component.translatable("lobby.kingdomsatwar.new_host", next.getName()).withStyle(ChatFormatting.GOLD);
        here(server, room).forEach(other -> other.sendSystemMessage(message));
    }

    /** Die im Raum, die wirklich da sind. */
    private static List<ServerPlayer> here(MinecraftServer server, Room room) {
        List<ServerPlayer> players = new ArrayList<>();
        for (UUID id : room.players.keySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                players.add(player);
            }
        }
        return players;
    }

    /** Ob alle zusammen das Intro sehen: wie der Gastgeber es will, sonst, wenn es jemand noch nicht kennt. */
    private static boolean intro(MinecraftServer server, Room room) {
        return room.intro != null ? room.intro : here(server, room).stream().anyMatch(player -> !player.getData(ModAttachments.INTRO_SEEN));
    }

    /** Die Antwort auf die Frage und die Knöpfe. Der Spieler bekommt immer den neuen Stand – sein Fenster wartet darauf. */
    public static void act(ServerPlayer player, LobbyActionPayload payload) {
        MinecraftServer server = player.level().getServer();
        UUID id = player.getUUID();
        boolean asks = question != null && question.player().equals(id);
        boolean hosts = room != null && room.host.equals(id);
        switch (payload.action()) {
            case ALONE -> {
                if (asks) {
                    if (payload.on() && question.kind() == Ask.WORLD) {
                        remember(server, memory(server).choose(ALONE));
                    }
                    begin(server, player);
                } else if (hosts && room.players.size() == 1 && room.countdown < 0) {
                    boolean opened = room.opened;
                    begin(server, player);
                    if (opened) {
                        server.unpublishServer();
                    }
                } else if (room != null && !hosts && ownServer(server) && room.countdown < 0 && room.players.remove(id) != null) {
                    // auf einem eigenen Server gehört die Welt allen: Wer nicht länger warten mag, zieht schon los
                    remember(server, memory(server).reach(Memory.BEGUN));
                    release(player);
                    tell(server);
                }
            }
            case TOGETHER -> {
                if (asks) {
                    if (payload.on() && question.kind() == Ask.WORLD) {
                        remember(server, memory(server).choose(TOGETHER));
                    }
                    open(server, player);
                }
            }
            case READY -> {
                if (room != null && !hosts && room.players.replace(id, payload.on()) != null) {
                    tell(server);
                }
            }
            case INTRO -> {
                if (hosts) {
                    room.intro = payload.on();
                    tell(server);
                }
            }
            case START -> {
                if (hosts && room.countdown < 0) {
                    room.countdown = COUNTDOWN;   // angesagt wird es im nächsten Tick
                }
            }
            case WATCHED -> WATCHING.remove(id);
            case REMEMBER_NOTHING, REMEMBER_ALONE, REMEMBER_TOGETHER -> {
                if (owns(server, player)) {
                    remember(server, memory(server).choose(payload.action() == Action.REMEMBER_ALONE ? ALONE
                            : payload.action() == Action.REMEMBER_TOGETHER ? TOGETHER : ""));
                }
            }
        }
        if (payload.action() != Action.WATCHED) {
            send(player);
        }
    }

    /** Einer legt allein los – nach der Frage oder doch noch aus dem Warteraum. */
    private static void begin(MinecraftServer server, ServerPlayer player) {
        question = null;
        room = null;
        remember(server, memory(server).reach(Memory.BEGUN));
        runClock(server, true);
        release(player);
    }

    /** Drei, zwei, eins – los: alle in eine Gruppe, die Uhr läuft wieder, und das Intro beginnt bei allen im selben Tick. */
    private static void start(MinecraftServer server, Room done) {
        List<ServerPlayer> players = here(server, done);
        boolean intro = intro(server, done);
        room = null;
        remember(server, memory(server).reach(Memory.BEGUN));
        runClock(server, true);
        ServerPlayer host = server.getPlayerList().getPlayer(done.host);
        if (host != null) {
            Groups.gather(host, players);
        }
        for (ServerPlayer player : players) {
            player.setData(ModAttachments.INTRO_SEEN, true);
        }
        if (intro) {
            for (ServerPlayer player : players) {
                WATCHING.put(player.getUUID(), server.getTickCount() + WATCH_LIMIT);
                ModNetwork.send(player, new StartIntroPayload(false, true));
            }
        }
        for (ServerPlayer player : players) {
            release(player);
            send(player);
        }
        KingdomsAtWar.LOGGER.info("[Warteraum] {} Spieler starten gemeinsam ({} Intro)", players.size(), intro ? "mit" : "ohne");
    }

    /** Jemand meldet sich ab. Ging der Gastgeber, übernimmt, wer als Nächster gekommen war. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            leave(player);
        }
    }

    private static void leave(ServerPlayer player) {
        UUID id = player.getUUID();
        MinecraftServer server = player.level().getServer();
        CompoundTag meal = WAITING.remove(id);
        if (meal != null) {
            feed(player, meal);
        }
        GREETINGS.remove(id);
        WATCHING.remove(id);
        if (question != null && question.player().equals(id)) {
            question = null;
        }
        if (room != null && room.players.remove(id) != null) {
            if (room.players.isEmpty()) {
                room = null;
            } else {
                if (room.host.equals(id) && !operatorLeads(server, room)) {
                    room.host = room.players.keySet().iterator().next();
                    room.players.put(room.host, true);
                    here(server, room).stream().findFirst().ifPresent(next -> lead(server, room, next));
                }
                tell(server);
            }
        }
        if (meal != null && WAITING.isEmpty()) {
            runClock(server, true);
        }
    }

    // =====================================================================================
    // Was dabei geschieht
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        tick(event.getServer());
    }

    /** Ein Tick des Wartens (die Spieltests rufen ihn selbst). */
    public static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        if (!WATCHING.isEmpty()) {
            WATCHING.values().removeIf(until -> until <= now);
        }
        if (WAITING.isEmpty()) {
            return;
        }
        if (everyoneWaits(server)) {
            stopClock(server);
        } else {
            runClock(server, false);
        }
        for (Map.Entry<UUID, CompoundTag> entry : WAITING.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            player.setAirSupply(player.getMaxAirSupply());
            if (now % 10 == 0) {
                feed(player, entry.getValue());
                calm(player);
            }
        }
        Room current = room;
        if (current == null) {
            return;
        }
        if (now % 20 == 0 && operatorLeads(server, current)) {
            tell(server);   // er hat die Rechte eben erst bekommen
        }
        if (current.toOpen) {
            openWorld(server, current);
        } else if (now % 20 == 0 && !server.isDedicatedServer()) {
            // vielleicht hat er sie inzwischen selbst geöffnet oder geschlossen (über das Pausenmenü)
            int port = port(server);
            if (port != current.port) {
                current.port = port;
                current.failed = port == 0;
                tell(server);
            }
        }
        if (current.countdown == 0) {
            start(server, current);
        } else if (current.countdown > 0) {
            if (current.countdown % 20 == 0) {
                tell(server);
            }
            current.countdown--;
        }
    }

    private static int port(MinecraftServer server) {
        return server.isPublished() ? Math.max(0, server.getPort()) : 0;
    }

    /**
     * Öffnet die Welt fürs Heimnetz: ein freier Port, keine Befehle für Gäste. Erst, wenn das Spiel des Gastgebers wirklich in der Welt ist
     * (beim Öffnen braucht Minecraft seine Verbindung). Ist sie schon offen, bleibt alles, wie es ist.
     */
    private static void openWorld(MinecraftServer server, Room current) {
        ServerPlayer host = server.getPlayerList().getPlayer(current.host);
        if (host == null || !host.connection.hasClientLoaded() || server.getTickCount() < current.retryAt) {
            return;
        }
        if (!server.isPublished()) {
            boolean open = false;
            try {
                open = server.publishServer(MinecraftServer.MultiplayerScope.LAN, false, HttpUtil.getAvailablePort());
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.warn("[Warteraum] Die Welt ließ sich nicht öffnen", e);
            }
            if (!open && ++current.tries < TRIES) {
                current.retryAt = server.getTickCount() + 20;
                return;
            }
            current.opened = open;
            current.failed = !open;
        }
        current.toOpen = false;
        current.port = port(server);
        KingdomsAtWar.LOGGER.info("[Warteraum] Welt offen: {} (Port {})", server.isPublished(), current.port);
        tell(server);
        // die eigene Adresse im Heimnetz (alle Netzwerkkarten durchzusehen, kann dauern)
        CompletableFuture.supplyAsync(Lobby::homeAddress, Util.backgroundExecutor()).thenAcceptAsync(address -> {
            if (room == current && !address.isEmpty()) {
                current.address = address;
                tell(server);
            }
        }, server);
    }

    /** Unter welcher Adresse einen das Heimnetz sieht (leer: unbekannt); die üblichen Heimnetze zuerst. */
    private static String homeAddress() {
        String best = "";
        int rank = 0;
        try {
            for (NetworkInterface card : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!card.isUp() || card.isLoopback() || card.isVirtual() || card.isPointToPoint()) {
                    continue;
                }
                for (InetAddress address : Collections.list(card.getInetAddresses())) {
                    if (address instanceof Inet4Address && address.isSiteLocalAddress()) {
                        String text = address.getHostAddress();
                        int points = text.startsWith("192.168.") ? 3 : text.startsWith("10.") ? 2 : 1;
                        if (points > rank) {
                            rank = points;
                            best = text;
                        }
                    }
                }
            }
        } catch (SocketException | RuntimeException e) {
            KingdomsAtWar.LOGGER.warn("[Warteraum] Adresse im Heimnetz unbekannt: {}", e.toString());
        }
        return best;
    }

    // =====================================================================================
    // Schutz
    // =====================================================================================

    private static void hold(ServerPlayer player) {
        WAITING.putIfAbsent(player.getUUID(), meal(player));
        calm(player);
    }

    /** Wie satt er gerade ist. */
    private static CompoundTag meal(ServerPlayer player) {
        TagValueOutput meal = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
        player.getFoodData().addAdditionalSaveData(meal);
        return meal.buildResult();
    }

    /** Wer tot hereinkam und erst hier wieder aufsteht, soll nicht so hungrig bleiben, wie er gestorben ist. */
    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WAITING.computeIfPresent(player.getUUID(), (id, before) -> meal(player));
        }
    }

    /** Wieder so satt wie am Anfang. */
    private static void feed(ServerPlayer player, CompoundTag meal) {
        player.getFoodData().readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, player.registryAccess(), meal));
    }

    /** Er spielt los: Was ihn begrüßen wollte, kommt jetzt. */
    private static void release(ServerPlayer player) {
        CompoundTag meal = WAITING.remove(player.getUUID());
        if (meal != null) {
            feed(player, meal);
        }
        List<Consumer<ServerPlayer>> greetings = GREETINGS.remove(player.getUUID());
        if (greetings != null) {
            greetings.forEach(greeting -> greeting.accept(player));
        }
    }

    /** Wer ihn im Blick hatte, lässt von ihm ab. */
    private static void calm(ServerPlayer player) {
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48.0), mob -> mob.getTarget() == player)) {
            mob.setTarget(null);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && safe(player) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player && safe(player)) {
            event.setCanceled(true);
        }
    }

    /** Solange alle warten, sammeln sich auch keine Monster um sie. */
    @SubscribeEvent
    static void onSpawns(LevelEvent.PotentialSpawns event) {
        if (!WAITING.isEmpty() && event.getMobCategory() == MobCategory.MONSTER && event.getLevel() instanceof ServerLevel level
                && everyoneWaits(level.getServer())) {
            event.setCanceled(true);
        }
    }

    // =====================================================================================
    // Die Uhr der Welt
    // =====================================================================================

    private static Optional<Holder.Reference<WorldClock>> clock(MinecraftServer server) {
        return server.registryAccess().get(WorldClocks.OVERWORLD);
    }

    /** Hält die Uhr der Oberwelt an (hat sie schon jemand angehalten, bleibt das seine Sache). */
    private static void stopClock(MinecraftServer server) {
        if (heldAt >= 0) {
            return;
        }
        clock(server).ifPresent(clock -> {
            ServerClockManager clocks = server.clockManager();
            if (!clocks.getInstance(clock).isPaused()) {
                heldAt = Math.max(0L, clocks.getInstance(clock).totalTicks());
                clocks.setPaused(clock, true);
                remember(server, memory(server).hold(true));
            }
        });
    }

    /** Lässt die Uhr weiterlaufen; {@code back}: von dem Stand an, bei dem das Warten begann. */
    private static void runClock(MinecraftServer server, boolean back) {
        if (heldAt < 0) {
            return;
        }
        long at = heldAt;
        heldAt = -1L;
        clock(server).ifPresent(clock -> {
            if (back) {
                server.clockManager().setTotalTicks(clock, at);
            }
            server.clockManager().setPaused(clock, false);
        });
        remember(server, memory(server).hold(false));
    }

    /** Endete das Spiel mitten im Warten (Absturz), läuft die Uhr jetzt weiter. */
    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        if (memory(server).held()) {
            clock(server).ifPresent(clock -> server.clockManager().setPaused(clock, false));
            remember(server, memory(server).hold(false));
        }
    }

    /** Verlässt der Gastgeber seine Welt aus dem Warteraum, wird sie mit laufender Uhr gespeichert. */
    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        runClock(event.getServer(), true);
    }

    // =====================================================================================
    // Was das Spiel des Einzelnen weiß
    // =====================================================================================

    private static void tell(MinecraftServer server) {
        if (room != null) {
            here(server, room).forEach(Lobby::send);
        }
    }

    private static void send(ServerPlayer player) {
        ModNetwork.send(player, view(player));
    }

    /** Der Stand, wie ihn dieser Spieler sieht. */
    public static LobbyPayload view(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        boolean owner = owns(server, player);
        // ein eigener Server heißt meist nur „world“ – dort nimmt das Spiel den Namen aus der Serverliste
        String world = server.isDedicatedServer() ? "" : server.getWorldData().getLevelName();
        world = world.length() > 100 ? world.substring(0, 100) : world;
        if (question != null && question.player().equals(player.getUUID())) {
            return LobbyPayload.ask(question.kind() == Ask.SERVER ? LobbyPayload.Phase.ASK_SERVER : LobbyPayload.Phase.ASK_WORLD, world, owner);
        }
        String remembered = owner ? memory(server).choice() : "";
        if (room == null || !room.players.containsKey(player.getUUID())) {
            return LobbyPayload.none(owner, remembered);
        }
        List<LobbyPayload.Entry> entries = new ArrayList<>();
        for (ServerPlayer other : here(server, room)) {
            entries.add(new LobbyPayload.Entry(other.getUUID(), other.getGameProfile().name(), room.players.get(other.getUUID())));
        }
        return new LobbyPayload(LobbyPayload.Phase.ROOM, world, room.host, entries, intro(server, room), room.countdown, room.address, room.port,
                room.failed, owner, remembered);
    }

    // =====================================================================================
    // Für Spieltests und Vorführung
    // =====================================================================================

    /** Während {@code work} läuft, wird auf dem Testserver so gefragt; danach ist alles wieder zu. */
    public static void trial(Ask ask, Runnable work) {
        trial = ask;
        try {
            work.run();
        } finally {
            reset();
            trial = null;
        }
    }

    /** Vergisst alles, was gerade ansteht: Alle spielen einfach weiter. */
    public static void reset() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        room = null;
        question = null;
        WATCHING.clear();
        if (server != null) {
            runClock(server, true);
            for (UUID id : List.copyOf(WAITING.keySet())) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null) {
                    release(player);
                    send(player);
                }
            }
        }
        WAITING.clear();
        GREETINGS.clear();
    }
}
