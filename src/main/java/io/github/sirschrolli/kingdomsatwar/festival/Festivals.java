package io.github.sirschrolli.kingdomsatwar.festival;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Dorffeste (seit 2.4.3): Alle acht Tage, drei Tage nach Vollmond, feiern die Dörfer das Fest der Jahreszeit – von sieben Uhr früh bis
 * kurz vor Mitternacht (der Takt bleibt derselbe, auch wenn die Jahreszeiten seit 1.1 länger dauern).
 * Über dem Dorfplatz hängen Wimpelketten zwischen geschmückten Masten ({@link FestivalEntity}), die Bewohner lassen die Arbeit
 * ruhen und treffen sich auf dem Platz, Bäcker und Wirt verkaufen die Leckerei des Fests, und nach Einbruch der Nacht steigt
 * Feuerwerk auf. Wer mitfeiert, wird begrüßt; wer alle vier Feste erlebt hat, hat ein Jahr voller Feste hinter sich.
 *
 * <p>Vampirdörfer feiern nicht (ihr Tag ist die Nacht, und Feste der Menschen gehen sie nichts an).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Festivals {
    /** So viele Tage nach Vollmond wird gefeiert ({@link Seasons#monthly}). */
    public static final int DAY = 3;
    /** Ab wann gefeiert wird (Tageszeit, 0 = Sonnenaufgang): sieben Uhr früh. */
    public static final long FROM = 1000L;
    /** Bis wann gefeiert wird: halb zwölf in der Nacht. */
    public static final long UNTIL = 17500L;
    /** Ab wann Feuerwerk aufsteigt: wenn es dunkel ist. */
    public static final long FIREWORKS = 13000L;
    /** So nah muss man dem Festplatz kommen, um mitzufeiern. */
    static final double NEAR = 28.0;
    /** So weit um einen Spieler herum schmücken die Dörfer ihren Platz. */
    static final double REACH = 80.0;

    /** Heute wird gefeiert, auch außer der Reihe (Befehl, Tests); -1: nur nach dem Kalender. */
    private static long forcedDay = -1L;
    /** Für Tests: dieser Tag gilt (nur für die Feste – Wetter und Felder bleiben, wie sie sind); -1: der Tag der Welt. */
    public static long testDay = -1L;
    /** Für Tests: diese Tageszeit gilt; -1: die der Welt. */
    public static long testTime = -1L;
    private static long announcedDay = Long.MIN_VALUE;
    private static final Map<UUID, Long> GREETED = new HashMap<>();

    private Festivals() {}

    // =====================================================================================
    // Der Kalender
    // =====================================================================================

    /** Der Tag der Oberwelt (für Tests überschreibbar). */
    public static long day(Level level) {
        return testDay >= 0 ? testDay : Seasons.day(level);
    }

    /** Die Tageszeit der Oberwelt (0 = Sonnenaufgang). */
    public static long time(Level level) {
        return testTime >= 0 ? testTime : Math.floorMod(level.getOverworldClockTime(), 24000L);
    }

    /** Ist der Tag {@code day} ein Festtag (nach dem Kalender)? */
    public static boolean festivalDay(long day) {
        return Seasons.monthly(day, DAY);
    }

    /** Das Fest, das heute ist (den ganzen Tag über), oder {@code null}. */
    public static @Nullable Festival today(Level level) {
        long day = day(level);
        if (forcedDay >= 0 && forcedDay == day) {
            return Festival.of(Seasons.of(day));
        }
        if (testDay < 0 && !Seasons.enabled(level.getServer())) {
            return null;
        }
        return festivalDay(day) ? Festival.of(Seasons.of(day)) : null;
    }

    /** Das Fest, das gerade gefeiert wird (heute, in den Festtagsstunden), oder {@code null}. */
    public static @Nullable Festival active(Level level) {
        Festival festival = today(level);
        if (festival == null) {
            return null;
        }
        long time = time(level);
        return time >= FROM && time < UNTIL ? festival : null;
    }

    /** In wie vielen Tagen das nächste Fest ist (0: heute) – nach dem Kalender. */
    public static long daysUntil(long day) {
        long next = day;
        while (!festivalDay(next)) {
            next++;
        }
        return next - day;
    }

    /** Der nächste Tag nach {@code day}, an dem dieses Fest gefeiert wird. */
    public static long next(long day, Festival festival) {
        long next = day + 1;
        while (!festivalDay(next) || Seasons.of(next) != festival.season()) {
            next++;
        }
        return next;
    }

    /**
     * Für Befehl und Vorführung: springt zum nächsten Festtag dieses Fests (morgens um acht); ist heute schon dieses Fest und noch
     * nicht vorbei, bleibt alles, wie es ist. Gibt den Tag zurück.
     */
    public static long jump(ServerLevel level, Festival festival) {
        long day = day(level);
        if (today(level) == festival && time(level) < UNTIL) {
            return day;
        }
        long target = next(day, festival);
        long ticks = target * 24000L + FROM + 1000L;
        level.registryAccess().get(net.minecraft.world.clock.WorldClocks.OVERWORLD)
                .ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
        return target;
    }

    /** Für Befehl und Tests: heute wird gefeiert (das Fest der Jahreszeit), auch außer der Reihe. */
    public static void force(Level level, boolean on) {
        forcedDay = on ? day(level) : -1L;
    }

    /** Für Tests: alles zurück. */
    public static void reset() {
        forcedDay = -1L;
        testDay = -1L;
        testTime = -1L;
        announcedDay = Long.MIN_VALUE;
        GREETED.clear();
    }

    // =====================================================================================
    // Das Fest
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 20L != 11L) {
            return;
        }
        Festival festival = active(level);
        if (festival == null) {
            return;
        }
        long day = day(level);
        if (announcedDay != day) {
            announcedDay = day;
            for (ServerPlayer player : level.players()) {
                announce(player, festival);
            }
            KingdomsAtWar.LOGGER.info("[Dorffeste] {} (Tag {})", festival.id(), day);
        }
        if (level.getGameTime() % 100L == 11L) {
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator()) {
                    decorate(level, player, festival);
                }
            }
        }
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            List<FestivalEntity> near = level.getEntitiesOfClass(FestivalEntity.class, player.getBoundingBox().inflate(NEAR, 12.0, NEAR),
                    square -> !(square instanceof io.github.sirschrolli.kingdomsatwar.festival.fair.MarketEntity || square instanceof io.github.sirschrolli.kingdomsatwar.festival.crown.CrownFeastEntity));
            if (!near.isEmpty()) {
                celebrate(player, near.getFirst(), day);
            }
        }
    }

    /** Die Dörfer um den Spieler schmücken ihren Platz (wo noch kein Fest ist). */
    static void decorate(ServerLevel level, ServerPlayer player, Festival festival) {
        Map<BlockPos, String> squares = new LinkedHashMap<>();
        for (VillagerEntity villager : level.getEntitiesOfClass(VillagerEntity.class, player.getBoundingBox().inflate(REACH, 32.0, REACH),
                v -> !v.isVampire() && v.getVillageCenter() != null)) {
            squares.putIfAbsent(villager.getVillageCenter(), villager.getVillageName());
        }
        // auch die eigene Siedlung feiert, rund um ihr Banner (seit 2.0)
        for (io.github.sirschrolli.kingdomsatwar.economy.town.Town town : io.github.sirschrolli.kingdomsatwar.economy.town.Towns.of(level.getServer()).all()) {
            if (town.hasBanner() && town.dimension() == level.dimension() && town.banner().closerToCenterThan(player.position(), REACH)) {
                squares.putIfAbsent(town.banner().below(), town.name());
            }
        }
        for (Map.Entry<BlockPos, String> square : squares.entrySet()) {
            BlockPos center = square.getKey();
            if (level.isLoaded(center) && level.getEntitiesOfClass(FestivalEntity.class, new AABB(center).inflate(8.0)).isEmpty()) {
                FestivalEntity.place(level, center, festival, square.getValue());
            }
        }
    }

    /** Wer auf den Festplatz kommt, wird begrüßt (einmal am Tag) und feiert mit. */
    static void celebrate(ServerPlayer player, FestivalEntity square, long day) {
        Long greeted = GREETED.get(player.getUUID());
        if (greeted == null || greeted != day) {
            GREETED.put(player.getUUID(), day);
            greet(player, square);
        }
        witness(player, square.festival());
    }

    /** Die Begrüßung: der Name des Fests in groß, darunter das Dorf. */
    public static void greet(ServerPlayer player, FestivalEntity square) {
        if (!io.github.sirschrolli.kingdomsatwar.world.Tidings.told()) {
            return;
        }
        Festival festival = square.festival();
        player.connection.send(new ClientboundSetTitlesAnimationPacket(15, 60, 25));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(festival.key()).withStyle(festival.color())));
        player.connection.send(new ClientboundSetSubtitleTextPacket(square.villageName().isEmpty()
                ? Component.translatable("title.kingdomsatwar.festival.village").withStyle(ChatFormatting.GRAY)
                : Component.translatable("title.kingdomsatwar.festival.in", square.villageName()).withStyle(ChatFormatting.GRAY)));
    }

    /** Merkt sich, welche Feste der Spieler erlebt hat; das erste und alle vier bringen eine Errungenschaft. */
    static void witness(ServerPlayer player, Festival festival) {
        Achievements.grant(player, "adventure/village_festival");
        CompoundTag persisted = player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        int seen = persisted.getIntOr("kingdomsatwar.festivals", 0);
        int now = seen | 1 << festival.ordinal();
        if (now != seen) {
            persisted.putInt("kingdomsatwar.festivals", now);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
            if (now == 15) {
                Achievements.grant(player, "adventure/festival_year");
            }
        }
    }

    /** Die Leckerei des Fests, wie sie Bäcker und Wirt am Festtag verkaufen (Preis in Bronze). */
    public static Trading.Offer treat(Festival festival) {
        return switch (festival) {
            case MAY -> Trading.Offer.buy(Sky.MAY_PUNCH.get(), 1, 6);
            case MIDSUMMER -> Trading.Offer.buy(Sky.STICK_BREAD.get(), 2, 5);
            case HARVEST -> Trading.Offer.buy(Sky.CANDY_APPLE.get(), 1, 5);
            case LIGHTS -> Trading.Offer.buy(Sky.CANDIED_ALMONDS.get(), 1, 6);
        };
    }

    /** Welche Feste ein Spieler schon erlebt hat (Bit je Fest). */
    public static int seen(Player player) {
        return player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG).getIntOr("kingdomsatwar.festivals", 0);
    }

    static void announce(ServerPlayer player, Festival festival) {
        io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("message.kingdomsatwar.festival.today", Component.translatable(festival.key())
                .withStyle(festival.color(), ChatFormatting.BOLD)).withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            io.github.sirschrolli.kingdomsatwar.group.Lobby.greet(player, Festivals::remind);
        }
    }

    private static void remind(ServerPlayer player) {
        Festival festival = active(player.level().getServer().overworld());
        if (festival != null) {
            announce(player, festival);
        }
    }
}
