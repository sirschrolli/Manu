package io.github.sirschrolli.kingdomsatwar.season;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.gametest.framework.GameTestServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Jahreszeiten (seit 2.4.1): Ein Jahr hat vier Jahreszeiten, es beginnt mit dem Frühling am ersten Tag einer Welt. Wie viele Tage
 * eine Jahreszeit hat, steht in den Einstellungen der Welt (seit 1.1; üblich sind 32, vorher waren es immer acht) – ändert sich das, geht
 * die laufende an derselben Stelle weiter ({@link SeasonCalendar}).
 *
 * <ul>
 *   <li><b>Farben:</b> Gras und Laub der gemäßigten Landschaften färben sich mit (im Herbst rot, orange und golden, die Birken
 *       golden; im Winter welk und fahl) – in den ersten Tagen einer Jahreszeit nach und nach.</li>
 *   <li><b>Kälte:</b> Im Herbst wird es kühler (in der Taiga schneit es dann schon), im Winter kalt: In den gemäßigten
 *       Landschaften schneit es statt zu regnen, und Seen und Flüsse frieren zu (Meere, Dschungel, Savannen, Wüsten und
 *       Tafelberge bleiben, wie sie sind). Zu Winterbeginn fällt der erste Schnee; wird es wieder warm, taut es ({@link Thaw}).</li>
 *   <li><b>Felder:</b> Im Winter wächst draußen (unter freiem Himmel) nur halb so viel – unter Dach und Glas wie immer; im Frühling
 *       wächst es etwas schneller.</li>
 * </ul>
 *
 * Die Temperatur, nach der sich Schnee und Eis richten, ändert der {@code BiomeMixin} (über {@link #temperature}); Server und
 * Client rechnen die Jahreszeit beide aus der Uhr der Oberwelt aus.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Seasons {
    /** So viele Tage hat ein Mond, von Vollmond zu Vollmond. In diesem Takt kommen Feste und Angelwettbewerbe, gleich wie lang die Jahreszeiten sind. */
    public static final int MOON = 8;
    /** Im Winter wächst draußen nur so viel. */
    static final float WINTER_GROWTH = 0.5f;
    /** Im Frühling wächst ein Feld bei so vielen Gelegenheiten, bei denen es sonst nicht gewachsen wäre. */
    static final float SPRING_GROWTH = 0.04f;
    /** So lange schneit es zu Winterbeginn. */
    static final int FIRST_SNOW = 24000;

    /** Für Tests: der Tag, der gelten soll (−1: der der Welt). */
    private static long testDay = -1L;
    /** Der Kalender dieser Welt (setzt der Server, in fremden Welten der Client mit dem, was der Server schickt). */
    private static volatile SeasonCalendar calendar = usual();
    /** Die Jahreszeit, nach der sich das Klima richtet, und der wievielte Tag davon (setzen Server und Client). */
    private static volatile Season climate = Season.SPRING;
    private static volatile int climateDay = turnDays();
    /** Welche Landschaften die Jahreszeiten spüren (und wie ihr Herbstlaub aussieht) – je Biom-Objekt von Server und Client. */
    private static volatile Map<Biome, Feel> feels = Map.of();
    private static @Nullable Season announced;

    /** Wie stark eine Landschaft die Jahreszeit spürt (0: gar nicht) und welches Herbstlaub sie trägt (0 rot, 1 orange, 2 golden). */
    record Feel(float share, int hue) {}

    private Seasons() {}

    // =====================================================================================
    // Der Kalender
    // =====================================================================================

    /** Die Jahreszeit am Tag {@code day} (der erste Tag einer Welt ist Frühling). */
    public static Season of(long day) {
        return calendar.season(day);
    }

    /** Der wievielte Tag der Jahreszeit (ab 0). */
    public static int dayOf(long day) {
        return calendar.dayOf(day);
    }

    /** So viele Tage dauert in dieser Welt eine Jahreszeit. */
    public static int days() {
        return calendar.days();
    }

    /** In so vielen Tagen färben sich Gras und Laub um. */
    public static int turnDays() {
        return Math.clamp(calendar.days() * 3 / 8, 1, 6);
    }

    /**
     * Ist {@code day} ein Tag, der einmal in jedem Mond wiederkehrt, der {@code at}-te nach Vollmond? Sind die Jahreszeiten kürzer als ein
     * Mond, zählt stattdessen der Tag der Jahreszeit – sonst fiele manches Fest nie.
     */
    public static boolean monthly(long day, int at) {
        int days = calendar.days();
        return days < MOON ? dayOf(day) == at * days / MOON : Math.floorMod(day, (long) MOON) == at;
    }

    /** Der Kalender einer Welt, in der niemand etwas eingestellt hat. */
    public static SeasonCalendar usual() {
        return new SeasonCalendar(ModServerConfig.SEASON_DAYS.getDefault(), 0);
    }

    /** Dieser Kalender gilt (Client in Welten anderer Server, Tests). */
    public static void calendar(SeasonCalendar known) {
        calendar = known;
    }

    /**
     * Holt den Kalender der Welt hervor – beim Start und wenn jemand die Länge der Jahreszeiten ändert: Die laufende geht dann an derselben
     * Stelle weiter. Welten aus der Zeit vor 1.1 haben noch keinen; dort waren es immer acht Tage.
     */
    private static void arrange(ServerLevel overworld) {
        SeasonCalendar saved = overworld.getData(ModAttachments.SEASON_CALENDAR);
        SeasonCalendar before = saved.known() ? saved : SeasonCalendar.OLD;
        long today = Math.floorDiv(overworld.getOverworldClockTime(), 24000L);
        SeasonCalendar now = before.withLength(ModServerConfig.SEASON_DAYS.get(), today);
        if (!now.equals(saved)) {
            overworld.setData(ModAttachments.SEASON_CALENDAR, now);     // (geht damit auch an die Spieler)
            KingdomsAtWar.LOGGER.info("[Jahreszeiten] Neuer Kalender am Tag {} der Welt: aus {}, Tag {} von {} wird {}, Tag {} von {}", today + 1,
                    before.season(today).id(), before.dayOf(today) + 1, before.days(), now.season(today).id(), now.dayOf(today) + 1, now.days());
        }
        calendar = now;
    }

    /** Der Tag der Oberwelt (für Tests überschreibbar). */
    public static long day(Level level) {
        return testDay >= 0 ? testDay : Math.floorDiv(level.getOverworldClockTime(), 24000L);
    }

    /** Die Jahreszeit jetzt. */
    public static Season current(Level level) {
        return of(day(level));
    }

    /** Die Jahreszeit, nach der sich gerade Schnee, Eis und Farben richten. */
    public static Season climate() {
        return climate;
    }

    /** Auf dem Testserver gibt es keine Jahreszeiten (es bleibt Frühling) – außer ein Test verlangt sie. */
    public static boolean enabled(@Nullable MinecraftServer server) {
        return testDay >= 0 || server != null && !(server instanceof GameTestServer);
    }

    /** Stellt das Klima nach dem Tag {@code day} (Server jede Sekunde, Client in Welten anderer Server). */
    public static void climate(long day) {
        climate = of(day);
        climateDay = dayOf(day);
    }

    /** Für Tests: dieser Tag gilt (und das Klima gleich mit). */
    public static void test(long day) {
        testDay = day;
        climate(day);
    }

    /** Für Tests: alles zurück (Frühling, wie auf dem Testserver üblich). */
    public static void reset() {
        testDay = -1L;
        climate = Season.SPRING;
        climateDay = turnDays();
    }

    // =====================================================================================
    // Welche Landschaften
    // =====================================================================================

    /**
     * Wie stark eine Landschaft die Jahreszeiten spürt: alle Landschaften der Oberwelt – nur die Meere, die heißen (Dschungel,
     * Savannen, Tafelberge, Wüsten, die Korallenküste …) und die Höhlen nicht.
     */
    static Feel feel(Holder<Biome> biome) {
        int hue = Math.floorMod(biome.getRegisteredName().hashCode(), 3);
        if (!biome.is(BiomeTags.IS_OVERWORLD) || biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(Tags.Biomes.IS_OCEAN)
                || biome.is(BiomeTags.IS_JUNGLE) || biome.is(BiomeTags.IS_SAVANNA) || biome.is(BiomeTags.IS_BADLANDS) || biome.is(Tags.Biomes.IS_HOT)
                || biome.is(Tags.Biomes.IS_UNDERGROUND) || biome.is(Tags.Biomes.IS_CAVE) || biome.is(Biomes.LUSH_CAVES)
                || biome.is(Biomes.DRIPSTONE_CAVES) || biome.is(Biomes.DEEP_DARK) || biome.value().getBaseTemperature() >= 0.95f) {
            return new Feel(0.0f, hue);
        }
        return new Feel(1.0f, hue);
    }

    /** Nimmt die Landschaften dieser Registries auf (Server und Client haben eigene Biom-Objekte). */
    public static synchronized void register(RegistryAccess access) {
        Map<Biome, Feel> next = new IdentityHashMap<>(feels);
        access.lookup(Registries.BIOME).ifPresent(biomes -> biomes.listElements().forEach(biome -> next.put(biome.value(), feel(biome))));
        feels = next;
    }

    /** Spürt diese Landschaft die Jahreszeiten? */
    public static boolean seasonal(Biome biome) {
        Feel feel = feels.get(biome);
        return feel != null && feel.share() > 0.0f;
    }

    @SubscribeEvent
    static void onServerAboutToStart(ServerAboutToStartEvent event) {
        register(event.getServer().registryAccess());
        announced = null;
    }

    /** Vom ersten Tick an das richtige Klima (sonst wäre erst einmal Frühling, und mitten im Winter taute es). */
    @SubscribeEvent
    static void onServerStarting(ServerStartingEvent event) {
        arrange(event.getServer().overworld());
        if (enabled(event.getServer())) {
            climate(day(event.getServer().overworld()));
        } else {
            calendar = usual();     // auf dem Testserver immer derselbe, auch wenn seine Welt schon älter ist
        }
    }

    @SubscribeEvent
    static void onTagsUpdated(TagsUpdatedEvent event) {
        register(event.getRegistries());
    }

    // =====================================================================================
    // Klima und Farben (vom BiomeMixin gefragt)
    // =====================================================================================

    /** Die Temperatur einer Landschaft an einer Stelle – mit der Jahreszeit. */
    public static float temperature(Biome biome, float temperature) {
        Feel feel = feels.get(biome);
        return feel == null ? temperature : temperature + climate.temperature * feel.share();
    }

    /** Wie weit die Farben schon umgeschlagen sind (in den ersten Tagen einer Jahreszeit nach und nach). */
    static float turn() {
        return Math.min(1.0f, (climateDay + 1) / (float) turnDays());
    }

    /** Ein Schlüssel für den Stand der Farben (ändert er sich, zeichnet der Client die Welt neu). */
    public static int colorKey() {
        return climate.ordinal() * 16 + Math.min(climateDay, turnDays() - 1);
    }

    public static int grass(Biome biome, int color) {
        Feel feel = feels.get(biome);
        if (feel == null || feel.share() <= 0.0f) {
            return color;
        }
        return Season.mix(climate.previous().grass(color), climate.grass(color), turn());
    }

    public static int foliage(Biome biome, int color) {
        Feel feel = feels.get(biome);
        if (feel == null || feel.share() <= 0.0f) {
            return color;
        }
        return Season.mix(climate.previous().foliage(color, feel.hue()), climate.foliage(color, feel.hue()), turn());
    }

    public static int dryFoliage(Biome biome, int color) {
        Feel feel = feels.get(biome);
        if (feel == null || feel.share() <= 0.0f) {
            return color;
        }
        return Season.mix(climate.previous().dryFoliage(color), climate.dryFoliage(color), turn());
    }

    /** Die Birken der Jahreszeit (ihr Laub hat sonst eine feste Farbe). */
    public static int birch(int color) {
        return Season.mix(climate.previous().birch(color), climate.birch(color), turn());
    }

    /** Die Fichten der Jahreszeit. */
    public static int spruce(int color) {
        return Season.mix(climate.previous().spruce(color), climate.spruce(color), turn());
    }

    // =====================================================================================
    // Der Lauf des Jahres
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        // auf dem Testserver nicht (die Tests stellen die Jahreszeit selbst)
        if (server instanceof GameTestServer || server.getTickCount() % 10 != 0) {
            return;
        }
        ServerLevel overworld = server.overworld();
        arrange(overworld);
        long day = day(overworld);
        climate(day);
        if (server.getTickCount() % 20 == 0) {
            Season season = of(day);
            if (announced != null && announced != season) {
                begin(server, season);
            }
            announced = season;
            for (ServerPlayer player : overworld.players()) {
                witness(player, season);
            }
        }
    }

    /** Eine neue Jahreszeit beginnt: Wer in der Oberwelt ist, erfährt es; zu Winterbeginn fällt der erste Schnee. */
    static void begin(MinecraftServer server, Season season) {
        ServerLevel overworld = server.overworld();
        for (ServerPlayer player : io.github.sirschrolli.kingdomsatwar.world.Tidings.told() ? overworld.players() : java.util.List.<ServerPlayer>of()) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(20, 60, 30));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("season.kingdomsatwar." + season.id()).withStyle(color(season))));
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.kingdomsatwar.season." + season.id())
                    .withStyle(ChatFormatting.GRAY)));
        }
        // (steht das Wetter per Spielregel still, bleibt es dabei – der Schnee hörte sonst nie wieder auf)
        if (season == Season.WINTER && !overworld.isRaining() && overworld.getGameRules().get(GameRules.ADVANCE_WEATHER)) {
            server.setWeatherParameters(0, FIRST_SNOW, true, false);
        }
        KingdomsAtWar.LOGGER.info("[Jahreszeiten] {} beginnt (Tag {})", season.id(), day(overworld));
    }

    static ChatFormatting color(Season season) {
        return switch (season) {
            case SPRING -> ChatFormatting.GREEN;
            case SUMMER -> ChatFormatting.YELLOW;
            case AUTUMN -> ChatFormatting.GOLD;
            case WINTER -> ChatFormatting.AQUA;
        };
    }

    /** Wer jede Jahreszeit einmal erlebt hat, dem gehört „Ein ganzes Jahr“ (gemerkt über den Tod hinaus). */
    static void witness(ServerPlayer player, Season season) {
        CompoundTag persisted = player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        int seen = persisted.getIntOr("kingdomsatwar.seasons", 0);
        int now = seen | 1 << season.ordinal();
        if (now != seen) {
            persisted.putInt("kingdomsatwar.seasons", now);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
            if (now == 15) {
                Achievements.grant(player, "adventure/four_seasons");
            }
        }
    }

    /** Wer sich anmeldet, erfährt, welche Jahreszeit ist. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            io.github.sirschrolli.kingdomsatwar.group.Lobby.greet(player, Seasons::greet);
        }
    }

    private static void greet(ServerPlayer player) {
        if (enabled(player.level().getServer())) {
            long day = day(player.level());
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.season.day", Component.translatable("season.kingdomsatwar." + of(day).id()),
                    dayOf(day) + 1, days()).withStyle(color(of(day))));
        }
    }

    // =====================================================================================
    // Die Felder
    // =====================================================================================

    /** Im Winter wächst draußen nur die Hälfte, im Frühling etwas mehr. */
    @SubscribeEvent
    static void onCropGrow(CropGrowEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || !enabled(level.getServer())
                || !seasonal(level.getBiome(event.getPos()).value())) {
            return;
        }
        CropGrowEvent.Pre.Result result = growth(current(level), level.canSeeSky(event.getPos()), level.getRandom());
        if (result != CropGrowEvent.Pre.Result.DEFAULT) {
            event.setResult(result);
        }
    }

    /** Ob ein Feld wächst: im Winter draußen nur jedes zweite Mal, im Frühling manchmal auch ohne Glück, sonst wie immer. */
    public static CropGrowEvent.Pre.Result growth(Season season, boolean outdoors, RandomSource random) {
        if (season == Season.WINTER && outdoors) {
            return random.nextFloat() < WINTER_GROWTH ? CropGrowEvent.Pre.Result.DO_NOT_GROW : CropGrowEvent.Pre.Result.DEFAULT;
        }
        if (season == Season.SPRING && random.nextFloat() < SPRING_GROWTH) {
            return CropGrowEvent.Pre.Result.GROW;
        }
        return CropGrowEvent.Pre.Result.DEFAULT;
    }

    // =====================================================================================
    // Befehl
    // =====================================================================================

    /**
     * Springt zum ersten Tag der nächsten Jahreszeit {@code season} (oder um ein Jahr, wenn sie gerade ist); die Tageszeit bleibt.
     * Gibt den neuen Tag zurück.
     */
    public static long jump(ServerLevel level, Season season) {
        long day = day(level);
        long target = day - dayOf(day);
        do {
            target += days();
        } while (of(target) != season);
        long time = Math.floorMod(level.getOverworldClockTime(), 24000L);
        long ticks = target * 24000L + time;
        level.registryAccess().get(net.minecraft.world.clock.WorldClocks.OVERWORLD)
                .ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
        return target;
    }
}
