package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.festival.Festivals;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import org.jspecify.annotations.Nullable;

/**
 * Wann Jahrmarkt ist (seit 2.0): einmal in jedem Mond, am Tag nach Vollmond – zwei Tage vor dem Dorffest und fünf vor dem Angelwettbewerb. Am Abend davor spricht es sich herum. Von sieben Uhr
 * früh bis zum Einbruch der Nacht stehen dann in den Dörfern und in der eigenen Siedlung Buden ({@link Market}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Markets {
    /** So viele Tage nach Vollmond ({@link Seasons#monthly}). */
    public static final int DAY = 1;
    /** Von wann bis wann (Tageszeit, 0 = Sonnenaufgang): sieben Uhr früh bis acht Uhr abends. */
    public static final long FROM = 1000L;
    public static final long UNTIL = 14000L;
    /** Ab wann es sich am Abend davor herumspricht. */
    private static final long EVE = 11500L;

    /** Heute ist Markt, auch außer der Reihe (Befehl, Prüfungen); −1: nur nach dem Kalender. */
    private static long forcedDay = -1L;
    private static long announcedDay = Long.MIN_VALUE;
    private static long heraldedDay = Long.MIN_VALUE;
    private static final Map<UUID, Long> GREETED = new HashMap<>();

    private Markets() {}

    // =====================================================================================
    // Der Kalender
    // =====================================================================================

    public static long day(Level level) {
        return Festivals.day(level);
    }

    public static long time(Level level) {
        return Festivals.time(level);
    }

    /** Ist an diesem Tag Jahrmarkt (nach dem Kalender)? In ganz kurzen Jahreszeiten geht das Dorffest vor. */
    public static boolean marketDay(long day) {
        return Seasons.monthly(day, DAY) && !Festivals.festivalDay(day);
    }

    /** Ist heute Jahrmarkt (den ganzen Tag über)? */
    public static boolean today(Level level) {
        long day = day(level);
        return forcedDay >= 0 && forcedDay == day || (Festivals.testDay >= 0 || Seasons.enabled(level.getServer())) && marketDay(day) && Festivals.today(level) == null;
    }

    /** Stehen die Buden gerade? */
    public static boolean active(Level level) {
        long time = time(level);
        return time >= FROM && time < UNTIL && today(level);
    }

    /** In wie vielen Tagen der nächste Jahrmarkt ist (0: heute) – nach dem Kalender. */
    public static long daysUntil(long day) {
        for (long next = day; next < day + 400L; next++) {
            if (marketDay(next)) {
                return next - day;
            }
        }
        return 0L;
    }

    /** Für Prüfungen und Vorführungen: Heute ist Jahrmarkt, auch außer der Reihe (oder nicht mehr). */
    public static void force(Level level, boolean on) {
        forcedDay = on ? day(level) : -1L;
        announcedDay = Long.MIN_VALUE;
    }

    /** Für den Befehl: Jetzt ist Jahrmarkt. Ist es schon Abend oder Nacht, wird es dafür Morgen. */
    public static void call(ServerLevel level) {
        long time = time(level);
        Festivals.force(level, false);
        // (feiern die Dörfer heute, ist der Platz schon voll: dann morgen)
        boolean late = time >= UNTIL - 2000L || Festivals.festivalDay(day(level));
        long day = day(level) + (late ? 1 : 0);
        if (late || time < FROM) {
            long ticks = day * 24000L + FROM + 600L;
            level.registryAccess().get(net.minecraft.world.clock.WorldClocks.OVERWORLD).ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
        }
        forcedDay = day;
        announcedDay = Long.MIN_VALUE;
    }

    public static void reset() {
        forcedDay = -1L;
        announcedDay = Long.MIN_VALUE;
        heraldedDay = Long.MIN_VALUE;
        GREETED.clear();
    }

    // =====================================================================================
    // Der Markt
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 20L != 7L) {
            return;
        }
        long day = day(level);
        if (heraldedDay != day && time(level) >= EVE && time(level) < EVE + 2400L && marketDay(day + 1) && Seasons.enabled(level.getServer())) {
            heraldedDay = day;
            level.players().forEach(player -> io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("message.kingdomsatwar.market.tomorrow").withStyle(ChatFormatting.GRAY)));
        }
        if (!active(level)) {
            return;
        }
        if (announcedDay != day) {
            announcedDay = day;
            level.players().forEach(Markets::announce);
            KingdomsAtWar.LOGGER.info("[Jahrmarkt] Heute ist Jahrmarkt (Tag {})", day);
        }
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            if (level.getGameTime() % 100L == 7L) {
                decorate(level, player);
            }
            List<MarketEntity> near = level.getEntitiesOfClass(MarketEntity.class, player.getBoundingBox().inflate(28.0, 12.0, 28.0));
            if (!near.isEmpty()) {
                visit(player, near.getFirst(), day);
            }
        }
    }

    /** In den Dörfern und Siedlungen um den Spieler werden Buden aufgebaut (wo noch keine stehen). */
    static void decorate(ServerLevel level, ServerPlayer player) {
        Map<BlockPos, String> squares = new LinkedHashMap<>();
        for (VillagerEntity villager : level.getEntitiesOfClass(VillagerEntity.class, player.getBoundingBox().inflate(80.0, 32.0, 80.0), v -> !v.isVampire() && v.getVillageCenter() != null)) {
            squares.putIfAbsent(villager.getVillageCenter(), villager.getVillageName());
        }
        for (Town town : Towns.of(level.getServer()).all()) {
            if (town.hasBanner() && town.dimension() == level.dimension() && town.banner().closerToCenterThan(player.position(), 80.0)) {
                squares.putIfAbsent(town.banner().below(), town.name());
            }
        }
        for (Map.Entry<BlockPos, String> square : squares.entrySet()) {
            if (level.isLoaded(square.getKey()) && level.getEntitiesOfClass(FestivalEntity.class, new AABB(square.getKey()).inflate(8.0)).isEmpty()) {
                MarketEntity.place(level, square.getKey(), square.getValue());
            }
        }
    }

    private static void visit(ServerPlayer player, MarketEntity square, long day) {
        Long greeted = GREETED.get(player.getUUID());
        if (greeted != null && greeted == day) {
            return;
        }
        GREETED.put(player.getUUID(), day);
        Achievements.grant(player, "adventure/market_day");
        if (!io.github.sirschrolli.kingdomsatwar.world.Tidings.told()) {
            return;
        }
        player.connection.send(new ClientboundSetTitlesAnimationPacket(15, 60, 25));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("market.kingdomsatwar.title").withStyle(ChatFormatting.GOLD)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(square.villageName().isEmpty() ? Component.translatable("market.kingdomsatwar.subtitle").withStyle(ChatFormatting.GRAY)
                : Component.translatable("title.kingdomsatwar.festival.in", square.villageName()).withStyle(ChatFormatting.GRAY)));
    }

    private static void announce(ServerPlayer player) {
        io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("message.kingdomsatwar.market.today", Component.translatable("market.kingdomsatwar.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            io.github.sirschrolli.kingdomsatwar.group.Lobby.greet(player, Markets::remind);
        }
    }

    private static void remind(ServerPlayer player) {
        if (active(player.level().getServer().overworld())) {
            announce(player);
        }
    }

    // =====================================================================================
    // Für die Leute aus Dorf und Siedlung
    // =====================================================================================

    /** Ist gleich nebenan Jahrmarkt? Dann hat auch der eigene Marktstand viel zu tun. */
    public static boolean busy(ServerLevel level, BlockPos pos) {
        return near(level, pos, 44.0) != null;
    }

    /** Der Markt, zu dem es von hier aus nicht weit ist ({@code null}: keiner). */
    static @Nullable Market near(ServerLevel level, BlockPos pos, double reach) {
        return Fairs.market(level, Vec3.atCenterOf(pos), reach);
    }

    // =====================================================================================
    // Für Prüfungen und Vorführungen
    // =====================================================================================

    public static @Nullable Market at(ServerLevel level, Vec3 near) {
        return Fairs.market(level, near, 200.0);
    }

    /** Was Platz gefunden hat. */
    public static List<FairProp> stalls(Market market) {
        return market.booths.stream().map(booth -> booth.prop().kind()).toList();
    }

    public static @Nullable FairPropEntity prop(Market market, FairProp kind) {
        return market.booths.stream().filter(booth -> booth.prop().kind() == kind).map(Market.Booth::prop).findFirst().orElse(null);
    }

    public static @Nullable KeeperEntity keeper(Market market, FairProp kind) {
        return market.booths.stream().filter(booth -> booth.prop().kind() == kind && booth.keeper() != null).map(Market.Booth::keeper).findFirst().orElse(null);
    }

    public static List<RevellerEntity> artists(Market market) {
        return List.copyOf(market.artists);
    }

    public static List<RevellerEntity> children(Market market) {
        return List.copyOf(market.children);
    }

    public static List<RevellerEntity> visitors(Market market) {
        return market.strollers();
    }

    /** Vorhang auf, gleich jetzt – oder mitten im Stück ({@code from} Ticks nach dem Anfang). */
    public static void play(ServerLevel level, Market market, int from) {
        for (Market.Booth booth : market.booths) {
            if (booth.prop().kind() == FairProp.STAGE) {
                market.open(level, booth);
                booth.prop().show(1, level.getGameTime() - from);
            }
        }
    }

    /** Ein Spieler klickt eine Bude an. */
    public static void click(ServerPlayer player, FairPropEntity prop) {
        Fairs.click(player, prop);
    }

    /** Ein Spieler spricht jemanden an. */
    public static boolean talk(ServerPlayer player, RevellerEntity who) {
        return Fairs.talk(player, who);
    }
}
