package io.github.sirschrolli.kingdomsatwar.sky;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.network.EclipsePayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.story.Moments;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.Difficulty;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.attribute.modifier.ColorModifier;
import net.minecraft.world.attribute.modifier.FloatModifier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.timeline.Timelines;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Die Sonnenfinsternis (seit 3.7.0): Selten – an einem Neumondtag, im Schnitt jedem vierten, frühestens in der zweiten Woche einer Welt –
 * schiebt sich am Vormittag der Mond vor die Sonne. Am Morgen raunen es die Sterndeuter; von neun Uhr an wird die Sonne schmaler
 * (siehe {@code EclipseSky}), und von halb elf bis halb zwölf ist sie ganz verdeckt: Eine Minute lang wird es mitten am Tag Nacht.
 *
 * <ul>
 *   <li>Der Himmel wird dunkelblau, die Sterne kommen heraus, das Licht der Welt wird das der Nacht (die Werte der Umgebung – Himmel,
 *       Dunst, Wolken, Himmelslicht, Sternenhelligkeit – rücken mit der Finsternis zu denen der Nacht, eine eigene Schicht wie das Wetter,
 *       siehe {@link #addLayers}).</li>
 *   <li>Die Monster erwachen: Im Dunkeln erscheinen sie wie nachts, um jeden Spieler kommen ein paar dazu, und Untote brennen nicht –
 *       bis die Sonne wiederkehrt. Augenblüten öffnen sich, Knarze erwachen, die Bienen bleiben im Stock.</li>
 *   <li>Niemand legt sich schlafen. Wer die Finsternis erlebt, dem gehört der Fortschritt „Am helllichten Tag“; wer in ihr zehn Monster
 *       besiegt, „Mittagsgespenster“.</li>
 * </ul>
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Eclipse {
    /** Von dieser Tageszeit an schiebt sich der Mond vor die Sonne (9:12 Uhr) … */
    public static final long PARTIAL_START = 3200L;
    /** … von hier (10:24 Uhr) … */
    public static final long TOTAL_START = 4400L;
    /** … bis hier ist sie ganz verdeckt (11:36 Uhr) … */
    public static final long TOTAL_END = 5600L;
    /** … und hier ist sie wieder frei (12:48 Uhr). */
    public static final long PARTIAL_END = 6800L;
    /** Die Sterndeuter raunen es am Morgen. */
    static final long WARN = 600L;
    /** Frühestens an diesem Tag. */
    public static final long FIRST_DAY = 10L;
    /** So viele Monster dürfen um einen Spieler sein, bis keine neuen mehr kommen. */
    static final int CROWD = 8;
    /** So viele Monster muss man in einer Finsternis besiegen. */
    static final int HUNT = 10;

    /**
     * Die Welt in der Finsternis, wie nachts – nur der Himmel ein tiefes Blau statt Schwarz und die Sterne etwas blasser. Wie das Wetter
     * (Minecrafts {@code WeatherAttributes}) als Abwandlung, die mit der Dunkelheit der Finsternis einblendet.
     */
    public static final EnvironmentAttributeMap DARKNESS = EnvironmentAttributeMap.builder()
            .modify(EnvironmentAttributes.SKY_COLOR, ColorModifier.MULTIPLY_RGB, ARGB.vector3fFromRGB24(ARGB.colorFromFloat(1.0f, 0.07f, 0.09f, 0.16f)))
            .modify(EnvironmentAttributes.FOG_COLOR, ColorModifier.MULTIPLY_RGB, ARGB.vector3fFromRGB24(ARGB.colorFromFloat(1.0f, 0.09f, 0.09f, 0.14f)))
            .modify(EnvironmentAttributes.CLOUD_COLOR, ColorModifier.MULTIPLY_ARGB, ARGB.vector4fFromARGB32(Timelines.NIGHT_CLOUD_COLOR_MULTIPLIER))
            .modify(EnvironmentAttributes.SKY_LIGHT_LEVEL, FloatModifier.MULTIPLY, Timelines.NIGHT_SKY_LIGHT_LEVEL / Timelines.DAY_SKY_LIGHT_LEVEL)
            .modify(EnvironmentAttributes.SKY_LIGHT_COLOR, ColorModifier.MULTIPLY_RGB, ARGB.vector3fFromRGB24(Timelines.NIGHT_SKY_LIGHT_COLOR))
            .modify(EnvironmentAttributes.SKY_LIGHT_FACTOR, FloatModifier.MULTIPLY, 0.28f)
            .modify(EnvironmentAttributes.STAR_BRIGHTNESS, FloatModifier.MAXIMUM, 0.42f)
            .set(EnvironmentAttributes.MONSTERS_BURN, false)
            .set(EnvironmentAttributes.EYEBLOSSOM_OPEN, TriState.TRUE)
            .set(EnvironmentAttributes.CREAKING_ACTIVE, true)
            .set(EnvironmentAttributes.BEES_STAY_IN_HIVE, true)
            .set(EnvironmentAttributes.FIREFLY_BUSH_SOUNDS, true)
            .build();

    /** Eine Finsternis, die jemand herbeigerufen hat ({@code /kaw finsternis}): an diesem Tag (−1: keine). */
    private static long forcedDay = -1L;
    /** Für Tests: der Tag und die Tageszeit, die gelten sollen (−1: die der Welt). */
    public static long testClock = -1L;
    /** Im Spiel: der Tag einer Finsternis, die der Server angekündigt hat (−1: keine) – nur der Client liest ihn. */
    public static volatile long clientDay = -1L;
    /** Was der Server über den Lauf der Finsternis schon gesagt hat (je Tag). */
    private static long warned = -1L;
    private static long begun = -1L;
    private static long total = -1L;
    private static long ended = -1L;
    /** Der Tag, den die Spieler zuletzt erfahren haben (−2: noch keiner). */
    private static long announced = -2L;
    private static final Set<UUID> WITNESSES = new HashSet<>();
    private static final Map<UUID, Integer> KILLS = new HashMap<>();

    private Eclipse() {}

    // =====================================================================================
    // Wann
    // =====================================================================================

    /** Ist an diesem Tag eine Finsternis (ein Neumondtag, im Schnitt jeder vierte, nicht in den ersten zehn Tagen)? */
    public static boolean scheduled(long seed, long day) {
        if (day < FIRST_DAY || Math.floorMod(day, 8L) != 4L) {
            return false;
        }
        long h = seed ^ (day / 8L) * 0xC2B2AE3D27D4EB4FL ^ 0x5EC1A5EL;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return Math.floorMod(h, 4L) == 0L;
    }

    /** Die Uhr der Oberwelt (Ticks seit Beginn), für Tests überschreibbar. */
    static long clock(Level level) {
        return testClock >= 0 ? testClock : level.getOverworldClockTime();
    }

    /** Wie viel der Sonne der Mond zu dieser Tageszeit verdeckt (0 bis 1). */
    public static float coverage(long timeOfDay) {
        long t = Math.floorMod(timeOfDay, 24000L);
        if (t < PARTIAL_START || t >= PARTIAL_END) {
            return 0.0f;
        }
        if (t < TOTAL_START) {
            return (t - PARTIAL_START) / (float) (TOTAL_START - PARTIAL_START);
        }
        if (t < TOTAL_END) {
            return 1.0f;
        }
        return (PARTIAL_END - t) / (float) (PARTIAL_END - TOTAL_END);
    }

    /** Wie dunkel es zu dieser Tageszeit ist (0 bis 1): Erst wenn fast alles verdeckt ist, sinkt das Licht spürbar. */
    public static float darkness(long timeOfDay) {
        float c = coverage(timeOfDay);
        return c * c * c * c;
    }

    /** Ist an diesem Tag in dieser Welt eine Finsternis? (Der Client weiß es vom Server.) */
    static boolean eclipseDay(Level level, long day) {
        if (level.isClientSide()) {
            return day == clientDay;
        }
        return level instanceof ServerLevel server && (day == forcedDay || scheduled(server.getSeed(), day));
    }

    /** Wie viel der Sonne über dieser Welt gerade verdeckt ist (0: keine Finsternis; nur in der Oberwelt). */
    public static float coverage(Level level) {
        if (level.dimension() != Level.OVERWORLD) {
            return 0.0f;
        }
        long clock = clock(level);
        return eclipseDay(level, Math.floorDiv(clock, 24000L)) ? coverage(clock) : 0.0f;
    }

    /** Wie dunkel es über dieser Welt gerade durch die Finsternis ist (0 bis 1). */
    public static float darkness(Level level) {
        float c = coverage(level);
        return c * c * c * c;
    }

    /** Ist die Sonne gerade ganz verdeckt? */
    public static boolean total(Level level) {
        return coverage(level) >= 1.0f;
    }

    /** Ruft für heute (oder, ist der Vormittag vorbei, für morgen) eine Finsternis herbei – oder schickt sie fort. */
    public static void force(ServerLevel level, boolean on) {
        long clock = clock(level);
        long day = Math.floorDiv(clock, 24000L);
        forcedDay = on ? (Math.floorMod(clock, 24000L) < TOTAL_END ? day : day + 1L) : -1L;
        announced = -2L;
    }

    // =====================================================================================
    // Die Welt in der Finsternis: eine eigene Schicht der Umgebungswerte
    // =====================================================================================

    /**
     * Hängt an die Umgebungswerte der Oberwelt eine Schicht wie die des Wetters: Mit der Dunkelheit der Finsternis rücken Himmel, Dunst,
     * Wolken, Himmelslicht und Sterne zu denen der Nacht, und (ab halber Dunkelheit) brennen Untote nicht mehr, öffnen sich Augenblüten
     * usw. (Aufgerufen beim Bau der Umgebung jeder Welt, siehe {@code EnvironmentAttributeSystemMixin}.)
     */
    public static void addLayers(EnvironmentAttributeSystem.Builder builder, Level level) {
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        for (EnvironmentAttribute<?> attribute : DARKNESS.keySet()) {
            addLayer(builder, level, attribute);
        }
    }

    private static <Value> void addLayer(EnvironmentAttributeSystem.Builder builder, Level level, EnvironmentAttribute<Value> attribute) {
        EnvironmentAttributeMap.Entry<Value, ?> entry = DARKNESS.get(attribute);
        if (entry == null) {
            return;
        }
        boolean stepped = attribute.type().toFloat() == null;
        builder.addTimeBasedLayer(attribute, (result, cacheTickId) -> {
            float dark = darkness(level);
            if (dark <= 0.0f) {
                return result;
            }
            if (stepped) {
                // Ja/Nein-Werte kippen erst bei halber Dunkelheit
                return dark >= 0.5f ? entry.applyModifier(result) : result;
            }
            return attribute.type().stateChangeLerp().apply(dark, result, entry.applyModifier(result));
        });
    }

    // =====================================================================================
    // Der Lauf des Tages
    // =====================================================================================

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        reset();
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 20L != 11L) {
            return;
        }
        long clock = clock(level);
        long day = Math.floorDiv(clock, 24000L);
        long t = Math.floorMod(clock, 24000L);
        boolean today = eclipseDay(level, day);
        // was die Spieler wissen müssen: ob heute eine ist (für den Himmel)
        long news = today ? day : -1L;
        if (news != announced) {
            announced = news;
            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
                ModNetwork.send(player, new EclipsePayload(news));
            }
        }
        if (!today) {
            return;
        }
        if (t >= WARN && t < PARTIAL_START && warned != day) {
            warned = day;
            tell(level, "message.kingdomsatwar.eclipse.warning", ChatFormatting.GOLD);
        }
        if (t >= PARTIAL_START && t < TOTAL_START && begun != day) {
            begun = day;
            tell(level, "message.kingdomsatwar.eclipse.begin", ChatFormatting.GRAY);
        }
        if (t >= TOTAL_START && t < TOTAL_END) {
            if (total != day) {
                total = day;
                darken(level);
            }
            if (level.getGameTime() % 100L == 11L) {
                for (ServerPlayer player : level.players()) {
                    if (!player.isSpectator() && !player.isCreative()) {
                        awaken(level, player, 1);
                    }
                }
            }
        }
        if (t >= TOTAL_END && total == day && ended != day) {
            ended = day;
            brighten(level);
        }
    }

    private static void tell(ServerLevel level, String key, ChatFormatting color) {
        for (ServerPlayer player : level.players()) {
            io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable(key).withStyle(color));
        }
    }

    /** Die Sonne ist verdeckt (seit 2.0 ohne Ansage): Wer jetzt in der Oberwelt ist, erlebt sie mit, und um jeden erwachen Monster. */
    static void darken(ServerLevel level) {
        WITNESSES.clear();
        KILLS.clear();
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator()) {
                WITNESSES.add(player.getUUID());
            }
            if (io.github.sirschrolli.kingdomsatwar.world.Tidings.told()) {
                player.connection.send(new ClientboundSetTitlesAnimationPacket(20, 70, 30));
                player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.kingdomsatwar.eclipse")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
                player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.kingdomsatwar.eclipse.subtitle")
                        .withStyle(ChatFormatting.GRAY)));
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.AMBIENT, 1.4f, 0.5f);
            Moments.always(player, "eclipse");
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 1.0f, 0.7f);
            if (!player.isSpectator() && !player.isCreative()) {
                awaken(level, player, 3);
            }
        }
        KingdomsAtWar.LOGGER.info("[Finsternis] Die Sonne ist verdeckt (Tag {})", Math.floorDiv(clock(level), 24000L));
    }

    /** Die Sonne kehrt zurück: Wer die Finsternis erlebt und überstanden hat, dem gehört der Fortschritt. */
    static void brighten(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable("message.kingdomsatwar.eclipse.over").withStyle(ChatFormatting.GOLD));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.AMBIENT, 1.0f, 0.8f);
            if (WITNESSES.contains(player.getUUID()) && player.isAlive()) {
                Achievements.grant(player, "adventure/eclipse");
            }
        }
        WITNESSES.clear();
        KILLS.clear();
        if (forcedDay >= 0 && Math.floorDiv(clock(level), 24000L) >= forcedDay) {
            forcedDay = -1L;
        }
    }

    /**
     * Die Monster erwachen: Sind weniger als {@value #CROWD} um den Spieler, erscheinen 16 bis 32 Blöcke entfernt unter freiem Himmel bis
     * zu {@code count} – von der Art, die dort auch nachts umgeht (nicht auf friedlich und nicht, wenn keine Monster erscheinen sollen).
     *
     * @return wie viele erschienen sind
     */
    public static int awaken(ServerLevel level, ServerPlayer player, int count) {
        if (!level.isSpawningMonsters() || level.getDifficulty() == Difficulty.PEACEFUL) {
            return 0;
        }
        int near = level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(36.0, 20.0, 36.0)).size();
        if (near >= CROWD) {
            return 0;
        }
        RandomSource random = level.getRandom();
        int spawned = 0;
        for (int attempt = 0; attempt < count * 5 && spawned < Math.min(count, CROWD - near); attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = 16.0 + random.nextDouble() * 16.0;
            int x = (int) Math.floor(player.getX() + Math.cos(angle) * distance);
            int z = (int) Math.floor(player.getZ() + Math.sin(angle) * distance);
            if (!level.isLoaded(new BlockPos(x, 0, z))) {
                continue;
            }
            BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (Math.abs(pos.getY() - player.getY()) > 20 || level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 12.0, false) != null) {
                continue;
            }
            Optional<MobSpawnSettings.SpawnerData> data = net.neoforged.neoforge.event.EventHooks.getPotentialSpawns(level, MobCategory.MONSTER, pos,
                    level.getChunkSource().getGenerator().getMobsAt(level, level.structureManager(), MobCategory.MONSTER, pos))
                    .getRandom(random);
            if (data.isEmpty()) {
                continue;
            }
            EntityType<?> type = data.get().type();
            if (!SpawnPlacements.isSpawnPositionOk(type, level, pos) || !SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, pos, random)) {
                continue;
            }
            if (!(type.create(level, EntitySpawnReason.NATURAL) instanceof Mob mob)) {
                continue;
            }
            mob.snapTo(x + 0.5, pos.getY(), z + 0.5, random.nextFloat() * 360.0f, 0.0f);
            if (!level.noCollision(mob)) {
                mob.discard();
                continue;
            }
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.NATURAL, null);
            level.addFreshEntityWithPassengers(mob);
            spawned++;
        }
        return spawned;
    }

    // =====================================================================================
    // Schlaflos, die Jagd, wer was weiß
    // =====================================================================================

    /** In der Finsternis legt sich niemand schlafen – es ist ja mitten am Tag. */
    @SubscribeEvent
    static void onSleep(CanPlayerSleepEvent event) {
        if (event.getProblem() == null && coverage(event.getLevel()) > 0.0f) {
            event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
            event.getEntity().sendOverlayMessage(Component.translatable("message.kingdomsatwar.eclipse.no_sleep").withStyle(ChatFormatting.GOLD));
        }
    }

    /** Wer in der Finsternis stirbt, hat sie nicht überstanden; wer Monster besiegt, zählt mit. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || darkness(level) < 0.5f) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            WITNESSES.remove(player.getUUID());
            return;
        }
        if (event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer hunter) {
            int kills = KILLS.merge(hunter.getUUID(), 1, Integer::sum);
            if (kills >= HUNT) {
                Achievements.grant(hunter, "adventure/eclipse_hunter");
            }
        }
    }

    /** Wer sich anmeldet oder die Welt wechselt, erfährt, ob heute eine Finsternis ist. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ModNetwork.send(player, new EclipsePayload(today(player.level().getServer().overworld())));
        }
    }

    @SubscribeEvent
    static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ModNetwork.send(player, new EclipsePayload(today(player.level().getServer().overworld())));
        }
    }

    /** Der Tag der Finsternis, wenn heute eine ist, sonst −1. */
    static long today(ServerLevel level) {
        long day = Math.floorDiv(clock(level), 24000L);
        return eclipseDay(level, day) ? day : -1L;
    }

    /** Für Tests: wie viele Monster jemand in dieser Finsternis besiegt hat. */
    public static int kills(Player player) {
        return KILLS.getOrDefault(player.getUUID(), 0);
    }

    /** Für Tests und beim Start: alles zurück. */
    public static void reset() {
        forcedDay = -1L;
        testClock = -1L;
        warned = -1L;
        begun = -1L;
        total = -1L;
        ended = -1L;
        announced = -2L;
        WITNESSES.clear();
        KILLS.clear();
    }
}
