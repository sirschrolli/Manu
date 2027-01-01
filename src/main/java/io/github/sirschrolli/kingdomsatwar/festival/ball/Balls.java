package io.github.sirschrolli.kingdomsatwar.festival.ball;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Crownings;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Hall;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairProp;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairPropEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Der Hofball (seit 2.0): Wer auf dem Thron seiner Siedlung sitzt, kann alle paar Tage die Herrscher der Reiche zum Ball laden. Bei Sonnenuntergang kommen sie, sobald er im Saal ist; was
 * dann geschieht, steht in {@link BallNight}.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Balls {
    /** Nach so vielen Tagen darf er wieder einladen. */
    public static final int EVERY = 5;
    /** Ab und bis wann die Gäste kommen (Tageszeit), und ab wann es für heute zu spät ist, sie einzuladen. */
    public static final long DUSK = 12_200L;
    private static final long LATE = 17_000L;
    /** Kurz vor Sonnenaufgang gehen alle nach Hause. */
    private static final long DAWN = 22_700L;
    /** Was Küche und Keller je Paar kosten (Bronze). */
    public static final int PRICE = 18;
    private static final double NEAR = 40.0;

    private Balls() {}

    // =====================================================================================
    // Was bleibt
    // =====================================================================================

    /** Der Tag seines letzten Balls, für welchen Tag gerade eingeladen ist (−1: für keinen), zu welchem Thron, und was es gekostet hat. */
    private record Entry(long day, long invited, BlockPos throne, int paid) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.optionalFieldOf("day", -1000L).forGetter(Entry::day),
                Codec.LONG.optionalFieldOf("invited", -1L).forGetter(Entry::invited),
                BlockPos.CODEC.optionalFieldOf("throne", BlockPos.ZERO).forGetter(Entry::throne),
                Codec.INT.optionalFieldOf("paid", 0).forGetter(Entry::paid)
        ).apply(i, Entry::new));
        private static final Entry NONE = new Entry(-1000L, -1L, BlockPos.ZERO, 0);
    }

    /** An der Oberwelt: wer wann zum Ball geladen hat, und wo gerade das Licht eines Festes in der Luft steht. */
    public static final class Book {
        public static final Codec<Book> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Entry.CODEC).optionalFieldOf("hosts", Map.of()).forGetter(b -> Map.copyOf(b.entries)),
                GlobalPos.CODEC.listOf().optionalFieldOf("lights", List.of()).forGetter(b -> List.copyOf(b.lights))
        ).apply(i, Book::new));
        private final Map<UUID, Entry> entries = new HashMap<>();
        private final Set<GlobalPos> lights = new LinkedHashSet<>();

        public Book() {}

        private Book(Map<UUID, Entry> entries, List<GlobalPos> lights) {
            this.entries.putAll(entries);
            this.lights.addAll(lights);
        }
    }

    /** Merkt sich die Lichter eines Festes (oder vergisst sie, weil sie aus sind). */
    static void lights(MinecraftServer server, List<GlobalPos> lights, boolean on) {
        Book book = server.overworld().getData(Fairground.BALLS);
        if (on ? book.lights.addAll(lights) : lights.stream().filter(book.lights::remove).count() > 0) {
            server.overworld().setData(Fairground.BALLS, book);
        }
    }

    /** Lichter, zu denen kein Ball mehr gehört (das Spiel ging mittendrin aus): Sobald dort jemand ist, gehen sie aus. */
    private static void sweep(MinecraftServer server) {
        Book book = server.overworld().getData(Fairground.BALLS);
        if (!book.lights.isEmpty()) {
            lights(server, book.lights.stream().filter(light -> RUNNING.values().stream().noneMatch(night -> night.decor.lights().contains(light)) && BallDecor.dark(server, light)).toList(), false);
        }
    }

    private static Entry entry(MinecraftServer server, UUID host) {
        return server.overworld().getData(Fairground.BALLS).entries.getOrDefault(host, Entry.NONE);
    }

    private static void note(MinecraftServer server, UUID host, Entry entry) {
        Book book = server.overworld().getData(Fairground.BALLS);
        book.entries.put(host, entry);
        server.overworld().setData(Fairground.BALLS, book);
    }

    /** In wie vielen Tagen er wieder einladen darf (0: heute). */
    public static long wait(MinecraftServer server, UUID host) {
        return Math.max(0L, entry(server, host).day + EVERY - PlayerRealms.day(server));
    }

    /** Kommen heute Abend Gäste? */
    public static boolean expected(MinecraftServer server, UUID host) {
        return entry(server, host).invited == PlayerRealms.day(server);
    }

    // =====================================================================================
    // Einladen
    // =====================================================================================

    private static final Map<UUID, BallNight> RUNNING = new HashMap<>();
    /** Wem an welchem Tag schon gesagt wurde, dass er einladen könnte. */
    private static final Map<UUID, Long> OFFERED = new HashMap<>();

    private static long hour(ServerLevel level) {
        return Math.floorMod(level.getOverworldClockTime(), 24000L);
    }

    private static boolean evening(ServerLevel level) {
        long hour = hour(level);
        return hour >= DUSK && hour < LATE;
    }

    /** Er setzt sich auf seinen Thron: Ist ein Ball möglich, steht einmal am Tag eine Zeile zum Anklicken im Chat. */
    public static void offer(ServerPlayer host) {
        MinecraftServer server = host.level().getServer();
        long day = PlayerRealms.day(server);
        if (RUNNING.containsKey(host.getUUID()) || hour(host.level()) >= LATE || wait(server, host.getUUID()) > 0L || expected(server, host.getUUID()) || !Court.enthroned(host)
                || Crownings.running(host.getUUID()) || OFFERED.getOrDefault(host.getUUID(), -1L) == day || room(host) == null) {
            return;
        }
        OFFERED.put(host.getUUID(), day);
        host.sendSystemMessage(Component.translatable("ball.kingdomsatwar.offer").withStyle(ChatFormatting.GOLD).append(" ").append(
                Component.translatable("ball.kingdomsatwar.offer.click").withStyle(style -> style.withColor(ChatFormatting.GREEN).withUnderlined(true)
                        .withClickEvent(new ClickEvent.RunCommand("/kaw hofball")).withHoverEvent(new HoverEvent.ShowText(Component.translatable("ball.kingdomsatwar.offer.tooltip"))))));
    }

    private static @Nullable Ballroom room(ServerPlayer host) {
        return host.getVehicle() instanceof SeatEntity seat ? room(host.level(), seat.blockPosition()) : null;
    }

    private static @Nullable Ballroom room(ServerLevel level, BlockPos throne) {
        BlockState state = level.getBlockState(throne);
        return !state.is(ModBlocks.THRONE.get()) || !state.hasProperty(SeatBlock.FACING) ? null : Ballroom.measure(level, Hall.measure(level, throne, state.getValue(SeatBlock.FACING)), BallNight.MOST);
    }

    /** Er lädt ein. Die Antwort sagt, was fehlt ({@code null}: Die Boten reiten los, oder die Gäste kommen gleich). {@code force}: sofort, ohne Preis und Wartezeit. */
    public static @Nullable Component invite(ServerPlayer host, boolean force) {
        ServerLevel level = host.level();
        MinecraftServer server = level.getServer();
        UUID id = host.getUUID();
        Town town = Towns.of(server).byOwner(id);
        if (town == null) {
            return Component.translatable("ball.kingdomsatwar.no.town");
        }
        if (RUNNING.containsKey(id) || Crownings.running(id)) {
            return Component.translatable("ball.kingdomsatwar.no.running");
        }
        if (!Court.enthroned(host)) {
            return Component.translatable("ball.kingdomsatwar.no.throne");
        }
        if (expected(server, id) && !force) {
            return Component.translatable("ball.kingdomsatwar.no.expected");
        }
        long wait = wait(server, id);
        if (wait > 0L && !force) {
            return Component.translatable("ball.kingdomsatwar.no.wait", wait);
        }
        Ballroom room = room(host);
        if (room == null) {
            return Component.translatable("ball.kingdomsatwar.no.room");
        }
        if (force) {
            begin(host, town, room);
            return null;
        }
        if (hour(level) >= LATE) {
            return Component.translatable("ball.kingdomsatwar.no.late");
        }
        int price = PRICE * BallNight.invited(level, id, room.floor().pairs()).size();
        if (!Coins.pay(host, price)) {
            return Component.translatable("ball.kingdomsatwar.no.coins", Coins.format(price));
        }
        level.playSound(null, host.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.9f, 1.05f);
        if (evening(level)) {
            note(server, id, new Entry(entry(server, id).day, -1L, host.getVehicle().blockPosition(), price));
            host.sendSystemMessage(Component.translatable("ball.kingdomsatwar.soon", Coins.format(price)).withStyle(ChatFormatting.GOLD));
            begin(host, town, room);
        } else {
            note(server, id, new Entry(entry(server, id).day, PlayerRealms.day(server), host.getVehicle().blockPosition(), price));
            host.sendSystemMessage(Component.translatable("ball.kingdomsatwar.tonight", Coins.format(price)).withStyle(ChatFormatting.GOLD));
        }
        return null;
    }

    private static void begin(ServerPlayer host, Town town, Ballroom wide) {
        Court.rest(host);
        // (kommen weniger Paare, als Platz hätten, tanzen sie auf einer kleineren Bahn)
        int pairs = BallNight.invited(host.level(), host.getUUID(), wide.floor().pairs()).size();
        Ballroom fitted = pairs < wide.floor().pairs() ? Ballroom.measure(host.level(), wide.hall(), pairs) : wide;
        Ballroom room = fitted == null ? wide : fitted;
        RUNNING.put(host.getUUID(), new BallNight(host.level(), host, town, room));
        host.sendSystemMessage(Component.translatable("ball.kingdomsatwar.begins").withStyle(ChatFormatting.GOLD));
        Achievements.grant(host, "kingdoms/ball");
        KingdomsAtWar.LOGGER.info("[Hofball] {} in {}: {} Paare, Saal {} lang, Bahn {} gerade, Bogen {}, {} Plätze daneben", host.getName().getString(), town.name(), room.floor().pairs(),
                room.hall().length(), room.floor().straight(), room.floor().radius(), room.places().size());
    }

    /** Ein Abend ist ordentlich zu Ende gegangen: Ab jetzt zählt die Zeit bis zum nächsten Ball. */
    static void over(ServerPlayer host) {
        MinecraftServer server = host.level().getServer();
        note(server, host.getUUID(), new Entry(PlayerRealms.day(server), -1L, BlockPos.ZERO, 0));
    }

    // =====================================================================================
    // Jeden Tick
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        if (server.getTickCount() % 40 == 29) {
            dusk(server);
            sweep(server);
        }
        for (Map.Entry<UUID, BallNight> entry : List.copyOf(RUNNING.entrySet())) {
            BallNight night = entry.getValue();
            ServerLevel level = server.getLevel(night.dimension);
            if (level == null || Towns.of(server).byId(night.town) == null) {
                night.vanish();
                night.decor.away(server);
                RUNNING.remove(entry.getKey());
                continue;
            }
            if (night.stage == BallNight.Stage.MINGLE && (hour(level) >= DAWN || hour(level) < 1000L) && night.dances > 0) {
                night.bye();
            }
            if (!night.tick(level, server.getPlayerList().getPlayer(entry.getKey()))) {
                night.decor.away(server);
                night.room.hall().doors(level, false);
                RUNNING.remove(entry.getKey());
            }
        }
    }

    /** Die Sonne geht unter: Wer eingeladen hat und in seinem Saal ist, bekommt jetzt Besuch. */
    private static void dusk(MinecraftServer server) {
        long day = PlayerRealms.day(server);
        for (ServerPlayer host : server.getPlayerList().getPlayers()) {
            Entry entry = entry(server, host.getUUID());
            if (entry.invited < 0L || entry.invited > day) {
                continue;
            }
            Town town = Towns.of(server).byOwner(host.getUUID());
            ServerLevel level = town == null ? null : server.getLevel(town.dimension());
            long hour = hour(server.overworld());
            if (level == null || entry.invited < day || hour >= LATE) {
                note(server, host.getUUID(), new Entry(entry.day, -1L, BlockPos.ZERO, 0));
                host.sendSystemMessage(Component.translatable("ball.kingdomsatwar.missed").withStyle(ChatFormatting.GRAY));
            } else if (hour >= DUSK && host.level() == level && host.isAlive() && !host.isSpectator() && host.blockPosition().closerThan(entry.throne, NEAR) && !RUNNING.containsKey(host.getUUID())
                    && !Crownings.running(host.getUUID())) {
                Ballroom room = room(level, entry.throne);
                note(server, host.getUUID(), new Entry(entry.day, -1L, BlockPos.ZERO, 0));
                if (room == null) {
                    // (jemand hat den Saal zugebaut: Er bekommt sein Geld zurück)
                    Coins.give(host, entry.paid);
                    host.sendSystemMessage(Component.translatable("ball.kingdomsatwar.no.room").withStyle(ChatFormatting.RED));
                } else {
                    begin(host, town, room);
                }
            } else if (hour >= DUSK && hour < DUSK + 40L && !RUNNING.containsKey(host.getUUID())) {
                host.sendSystemMessage(Component.translatable("ball.kingdomsatwar.waiting").withStyle(ChatFormatting.GOLD));
            }
        }
    }

    // =====================================================================================
    // Die Gäste
    // =====================================================================================

    private static @Nullable BallNight of(Entity who) {
        for (BallNight night : RUNNING.values()) {
            if (who instanceof RevellerEntity && night.cast.contains(who)) {
                return night;
            }
        }
        return null;
    }

    public static boolean knows(Entity who) {
        return who instanceof FairPropEntity thing ? RUNNING.values().stream().anyMatch(night -> night.decor.has(thing)) : of(who) != null;
    }

    public static boolean running(UUID host) {
        return RUNNING.containsKey(host);
    }

    /** Ein Gast wird angesprochen. */
    public static boolean talk(ServerPlayer player, RevellerEntity who) {
        BallNight night = of(who);
        return night != null && BallTalks.open(player, night, who);
    }

    /** Im Gesprächsfenster wurde eine Antwort gewählt. */
    public static void answered(ServerPlayer player, RevellerEntity who, int option) {
        BallNight night = of(who);
        if (night != null) {
            BallTalks.answer(player, night, who, option);
        }
    }

    // =====================================================================================
    // Abbrechen, prüfen, vorführen
    // =====================================================================================

    /** Jeder Ball ist sofort vorbei. */
    public static void stop(MinecraftServer server) {
        for (BallNight night : List.copyOf(RUNNING.values())) {
            ServerLevel level = server.getLevel(night.dimension);
            if (level != null) {
                night.leave(level);
            }
            night.vanish();
            night.decor.away(server);
        }
        RUNNING.clear();
    }

    /** Bricht alles ab und vergisst, wer wann geladen hat. */
    public static void reset(MinecraftServer server) {
        stop(server);
        OFFERED.clear();
        Book book = server.overworld().getData(Fairground.BALLS);
        book.entries.clear();
        server.overworld().setData(Fairground.BALLS, book);
    }

    static @Nullable BallNight night(UUID host) {
        return RUNNING.get(host);
    }

    /** Für Vorführungen: Alle sind da ({@code beat} ab 0: und tanzen, ab diesem Achtel). */
    public static void hurry(ServerPlayer host, double beat) {
        BallNight night = RUNNING.get(host.getUUID());
        if (night != null) {
            if (beat < 0.0) {
                night.arrived(host.level());
            } else {
                night.force(host.level(), beat);
            }
        }
    }

    /** Für Vorführungen: dieser Zwischenfall, jetzt. */
    public static boolean trouble(ServerPlayer host, String kind) {
        BallNight night = RUNNING.get(host.getUUID());
        if (night == null || night.stage != BallNight.Stage.MINGLE) {
            return false;
        }
        night.trouble = BallTrouble.start(host.level(), night, host, kind);
        return night.trouble != null;
    }

    public static List<RevellerEntity> cast(UUID host) {
        BallNight night = RUNNING.get(host);
        return night == null ? List.of() : List.copyOf(night.cast);
    }

    public static @Nullable BallFloor floor(UUID host) {
        BallNight night = RUNNING.get(host);
        return night == null ? null : night.room.floor();
    }

    /** Wie viele Leuchter (oder Girlanden) gerade im Saal sind, und wie viele Lichter in der Luft. */
    public static int decor(UUID host, FairProp kind) {
        BallNight night = RUNNING.get(host);
        return night == null ? 0 : night.decor.count(kind);
    }

    public static List<GlobalPos> lit(MinecraftServer server) {
        return List.copyOf(server.overworld().getData(Fairground.BALLS).lights);
    }

    /** Wie weit der Abend ist (leer: keiner). */
    public static String stage(UUID host) {
        BallNight night = RUNNING.get(host);
        return night == null ? "" : night.stage.name();
    }
}
