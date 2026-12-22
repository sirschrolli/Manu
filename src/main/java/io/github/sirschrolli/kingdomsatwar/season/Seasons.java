package io.github.sirschrolli.kingdomsatwar.season;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.gametest.framework.GameTestServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Jahreszeiten (seit 2.4.1): Ein Jahr hat vier Jahreszeiten zu je {@value #DAYS} Tagen – von Vollmond zu Vollmond –, es
 * beginnt mit dem Frühling am ersten Tag einer Welt.
 *
 * <ul>
 *   <li><b>Farben:</b> Gras und Laub der gemäßigten Landschaften färben sich mit (im Herbst rot, orange und golden, die Birken
 *       golden; im Winter welk und fahl) – in den ersten drei Tagen einer Jahreszeit nach und nach.</li>
 *   <li><b>Kälte:</b> Im Herbst wird es kühler (in der Taiga schneit es dann schon), im Winter kalt: In den gemäßigten
 *       Landschaften schneit es statt zu regnen, und Seen und Flüsse frieren zu (Meere, Dschungel, Savannen, Wüsten und
 *       Tafelberge bleiben, wie sie sind). Zu Winterbeginn fällt der erste Schnee; wird es wieder warm, taut es.</li>
 *   <li><b>Felder:</b> Im Winter wächst draußen (unter freiem Himmel) nur halb so viel – unter Dach und Glas wie immer; im Frühling
 *       wächst es etwas schneller.</li>
 * </ul>
 *
 * Die Temperatur, nach der sich Schnee und Eis richten, ändert der {@code BiomeMixin} (über {@link #temperature}); Server und
 * Client rechnen die Jahreszeit beide aus der Uhr der Oberwelt aus.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Seasons {
    /** So viele Tage dauert eine Jahreszeit. */
    public static final int DAYS = 8;
    /** In so vielen Tagen färben sich Gras und Laub um. */
    static final int TURN_DAYS = 3;
    /** Im Winter wächst draußen nur so viel. */
    static final float WINTER_GROWTH = 0.5f;
    /** Im Frühling wächst ein Feld bei so vielen Gelegenheiten, bei denen es sonst nicht gewachsen wäre. */
    static final float SPRING_GROWTH = 0.04f;
    /** So lange schneit es zu Winterbeginn. */
    static final int FIRST_SNOW = 24000;

    /** Für Tests: der Tag, der gelten soll (−1: der der Welt). */
    private static long testDay = -1L;
    /** Die Jahreszeit, nach der sich das Klima richtet, und der wievielte Tag davon (setzen Server und Client). */
    private static volatile Season climate = Season.SPRING;
    private static volatile int climateDay = TURN_DAYS;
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
        return Season.values()[(int) Math.floorMod(Math.floorDiv(day, DAYS), 4L)];
    }

    /** Der wievielte Tag der Jahreszeit (ab 0). */
    public static int dayOf(long day) {
        return (int) Math.floorMod(day, (long) DAYS);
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
        climateDay = TURN_DAYS;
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
        return Math.min(1.0f, (climateDay + 1) / (float) TURN_DAYS);
    }

    /** Ein Schlüssel für den Stand der Farben (ändert er sich, zeichnet der Client die Welt neu). */
    public static int colorKey() {
        return climate.ordinal() * 16 + Math.min(climateDay, TURN_DAYS);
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
        if (climate != Season.WINTER) {
            for (ServerPlayer player : overworld.players()) {
                if (!player.isSpectator()) {
                    thaw(overworld, player);
                }
            }
        }
    }

    /** Eine neue Jahreszeit beginnt: Wer in der Oberwelt ist, erfährt es; zu Winterbeginn fällt der erste Schnee. */
    static void begin(MinecraftServer server, Season season) {
        ServerLevel overworld = server.overworld();
        for (ServerPlayer player : overworld.players()) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(20, 60, 30));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("season.kingdomsatwar." + season.id()).withStyle(color(season))));
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.kingdomsatwar.season." + season.id())
                    .withStyle(ChatFormatting.GRAY)));
        }
        if (season == Season.WINTER && !overworld.isRaining()) {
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

    /** Tauwetter: Um jeden Spieler schmelzen nach und nach Schnee und Eis, wo es dafür wieder warm genug ist. */
    static void thaw(ServerLevel level, ServerPlayer player) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < 8; i++) {
            int x = player.getBlockX() + random.nextInt(161) - 80;
            int z = player.getBlockZ() + random.nextInt(161) - 80;
            if (level.hasChunk(x >> 4, z >> 4)) {
                melt(level, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z)));
            }
        }
    }

    /**
     * Lässt an dieser Stelle (der Oberfläche) Schnee und das Eis darunter schmelzen, wenn die Landschaft die Jahreszeiten spürt
     * und es dort warm genug zum Regnen ist. Schnee schmilzt Schicht um Schicht. Gibt zurück, ob etwas geschmolzen ist.
     */
    public static boolean melt(ServerLevel level, BlockPos top) {
        return melt(level, top, level.getBiome(top).value());
    }

    /** Wie {@link #melt(ServerLevel, BlockPos)}, mit dieser Landschaft (für Tests: Die Testwelt ist Wüste). */
    public static boolean melt(ServerLevel level, BlockPos top, Biome biome) {
        if (!seasonal(biome) || !biome.warmEnoughToRain(top, level.getSeaLevel())) {
            return false;
        }
        boolean melted = false;
        BlockState state = level.getBlockState(top);
        if (state.is(Blocks.SNOW)) {
            int layers = state.getValue(SnowLayerBlock.LAYERS);
            level.setBlockAndUpdate(top, layers > 1 ? state.setValue(SnowLayerBlock.LAYERS, layers - 1) : Blocks.AIR.defaultBlockState());
            melted = true;
        }
        BlockPos below = top.below();
        BlockState ice = level.getBlockState(below);
        if (ice.is(Blocks.ICE)) {
            level.setBlockAndUpdate(below, IceBlock.meltsInto());
            level.neighborChanged(below, IceBlock.meltsInto().getBlock(), null);
            level.gameEvent(GameEvent.BLOCK_DESTROY, below, GameEvent.Context.of(ice));
            melted = true;
        }
        return melted;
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
                    dayOf(day) + 1, DAYS).withStyle(color(of(day))));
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
        long target = Math.floorDiv(day, DAYS) * DAYS;
        do {
            target += DAYS;
        } while (of(target) != season);
        long time = Math.floorMod(level.getOverworldClockTime(), 24000L);
        long ticks = target * 24000L + time;
        level.registryAccess().get(net.minecraft.world.clock.WorldClocks.OVERWORLD)
                .ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
        return target;
    }
}
