package io.github.sirschrolli.kingdomsatwar.wildfire;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.github.sirschrolli.kingdomsatwar.registry.Wildfire;
import io.github.sirschrolli.kingdomsatwar.season.Season;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Der Waldbrand (seit 3.7.4). Im Sommer ist hin und wieder ein <b>Hitzetag</b> ({@link #heatDay}, etwa jeder vierte Sommertag): Morgens
 * ist die Luft heiß und trocken, und am Nachmittag zieht ein <b>Hitzegewitter</b> auf – Donner aus wolkenlosem Himmel, Blitze schlagen
 * rings um die Spieler ein, am liebsten in die höchsten Wipfel. Trifft einer einen Baum, entzündet er einen <b>Brand</b>: Das
 * {@link WildfireBlock Waldfeuer} frisst sich von dort durch Laub, Stämme und Unterholz ({@link #fuel}), doch nur
 * {@link #RADIUS bis zu einer Weite} um den Einschlag und {@link #DURATION eine Weile lang} – danach brennt es nur noch aus. Wo Gebautes
 * in der Nähe ist ({@link #sheltered}), greift es nicht hin. Laub verbrennt, Stämme verkohlen, der Boden wird zu Brandboden, über dem
 * Brand steht eine Rauchsäule, und die Tiere fliehen. Regen und Wasser löschen das Feuer.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class ForestFires {
    /** So weit (Blöcke, waagerecht) frisst sich ein Brand vom Einschlag aus. */
    public static final int RADIUS = 28;
    /** So lange (Takte) breitet sich ein Brand aus – sechs Minuten; danach brennt er nur noch aus. */
    public static final int DURATION = 7200;
    /** Um sieben Uhr morgens: die Warnung an einem Hitzetag. */
    public static final int WARN = 1000;
    /** Das Hitzegewitter: von zwei Uhr nachmittags gut zwanzig Minuten (Spielzeit) lang – knapp eine Minute. */
    public static final int STORM_START = 8000;
    public static final int STORM_END = 9200;
    /** Jede Sekunde schlägt bei jedem Spieler mit dieser Wahrscheinlichkeit (1 zu …) ein Blitz in der Nähe ein. */
    public static final int STRIKE_ODDS = 8;
    /** Trifft ein Blitz des Hitzegewitters einen Baum, entzündet er ihn so oft (nicht jeder Blitz zündet) … */
    public static final float IGNITE_CHANCE = 0.35f;
    /** … und nur, wenn in dieser Weite noch kein Brand lodert (ein Gewitter entfacht nicht zehn Feuer auf einmal). */
    public static final int BLAZE_SPACING = 96;
    /** So viele Flammen muss man löschen (ausschlagen oder mit Wasser) für den Erfolg „Brandwache“. */
    public static final int FIREFIGHTER = 20;
    /** So weit um Gebautes (Blöcke) bleibt alles verschont. */
    public static final int SHELTER = 4;

    /** Ein Brand: wo der Blitz einschlug, wann, und wo zuletzt Flammen aufloderten (für die Rauchsäule). */
    public static final class Blaze {
        private final BlockPos origin;
        private final long start;
        private final ArrayDeque<BlockPos> front = new ArrayDeque<>();

        Blaze(BlockPos origin, long start) {
            this.origin = origin.immutable();
            this.start = start;
        }

        public BlockPos origin() {
            return this.origin;
        }

        public long start() {
            return this.start;
        }

        /** Breitet er sich noch aus? */
        public boolean spreading(long gameTime) {
            return gameTime - this.start < DURATION;
        }

        boolean covers(BlockPos pos) {
            int dx = pos.getX() - this.origin.getX();
            int dz = pos.getZ() - this.origin.getZ();
            return dx * dx + dz * dz <= RADIUS * RADIUS && Math.abs(pos.getY() - this.origin.getY()) <= 40;
        }
    }

    private static final List<Blaze> BLAZES = new ArrayList<>();
    /** Alle Flammen in der Oberwelt (für den Rauch und die Tests). */
    private static final LongOpenHashSet ACTIVE = new LongOpenHashSet();
    /** Wo Gebautes in der Nähe ist: je Würfel von vier Blöcken 1 (ja) oder 2 (nein); wird jede halbe Minute vergessen. */
    private static final Long2ByteOpenHashMap SHELTERED = new Long2ByteOpenHashMap();
    private static final Map<UUID, Integer> DOUSED = new HashMap<>();
    private static long warnedDay = -1L;
    private static long stormDay = -1L;
    /** Bis zu diesem Spieltakt tobt ein herbeigerufenes Hitzegewitter ({@code /kaw waldbrand}). */
    private static long forcedStormUntil = -1L;

    private ForestFires() {}

    // =====================================================================================
    // Was brennt
    // =====================================================================================

    /** Gewachsenes Laub (nicht gesetzt – gesetztes Laub hält eine Hecke, kein Wald). */
    public static boolean leaves(BlockState state) {
        return state.is(BlockTags.LEAVES) && state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT);
    }

    /** Brennt dieser Zustand, ohne auf den Ort zu sehen (Laub, Stämme, Unterholz) – fürs Aussehen der Flammen. */
    public static boolean burnable(BlockState state) {
        return leaves(state) || state.is(BlockTags.OVERWORLD_NATURAL_LOGS) || state.is(ModTags.Blocks.WILDFIRE_BRUSH);
    }

    /** Frisst das Waldfeuer das hier: gewachsenes Laub, Unterholz, den Stamm eines Baums – nie in der Nähe von Gebautem. */
    public static boolean fuel(LevelReader level, BlockPos pos, BlockState state) {
        boolean natural = leaves(state) || state.is(ModTags.Blocks.WILDFIRE_BRUSH)
                || state.is(BlockTags.OVERWORLD_NATURAL_LOGS) && trunk(level, pos);
        return natural && !sheltered(level, pos);
    }

    /**
     * Ist dieser Stamm Teil eines gewachsenen Baums: Unter ihm (durch Stämme und verkohlte Stämme hindurch) liegt gewachsener Boden, oder
     * gleich daneben hängt gewachsenes Laub (ein Ast).
     */
    static boolean trunk(LevelReader level, BlockPos pos) {
        BlockPos.MutableBlockPos p = pos.mutable();
        for (int dy = 1; dy <= 16; dy++) {
            BlockState below = level.getBlockState(p.setWithOffset(pos, 0, -dy, 0));
            if (below.is(BlockTags.OVERWORLD_NATURAL_LOGS) || below.is(ModBlocks.CHARRED_LOG.get())) {
                continue;
            }
            if (below.is(BlockTags.SUBSTRATE_OVERWORLD) || below.is(Wildfire.BURNT_SOIL.get())) {
                return true;
            }
            break;
        }
        for (Direction direction : Direction.values()) {
            if (leaves(level.getBlockState(p.setWithOffset(pos, direction)))) {
                return true;
            }
        }
        return false;
    }

    /** Ist Gebautes in der Nähe ({@value #SHELTER} Blöcke)? Dann bleibt hier alles verschont (Häuser, Gärten, Siedlungen). */
    public static boolean sheltered(LevelReader level, BlockPos pos) {
        long cell = BlockPos.asLong(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2);
        byte known = SHELTERED.get(cell);
        if (known != 0) {
            return known == 1;
        }
        // der ganze Würfel samt Rand: so gilt die Antwort für jeden Block darin
        int x0 = (pos.getX() >> 2 << 2) - SHELTER;
        int y0 = (pos.getY() >> 2 << 2) - SHELTER;
        int z0 = (pos.getZ() >> 2 << 2) - SHELTER;
        boolean found = false;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        search:
        for (int x = x0; x < x0 + 4 + 2 * SHELTER; x++) {
            for (int z = z0; z < z0 + 4 + 2 * SHELTER; z++) {
                for (int y = y0; y < y0 + 4 + 2 * SHELTER; y++) {
                    if (level.getBlockState(p.set(x, y, z)).is(ModTags.Blocks.WILDFIRE_SHELTER)) {
                        found = true;
                        break search;
                    }
                }
            }
        }
        SHELTERED.put(cell, found ? (byte) 1 : (byte) 2);
        return found;
    }

    /** Gewachsener Boden, der unter den Flammen verbrennt (Gras, Erde, Podsol, Moos). */
    static boolean ground(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT)
                || state.is(Blocks.PODZOL) || state.is(Blocks.MOSS_BLOCK);
    }

    // =====================================================================================
    // Ein Brand
    // =====================================================================================

    /** Liegt diese Stelle in einem Brand, der sich noch ausbreitet? */
    public static boolean covered(Level level, BlockPos pos) {
        long now = level.getGameTime();
        for (Blaze blaze : BLAZES) {
            if (blaze.spreading(now) && blaze.covers(pos)) {
                return true;
            }
        }
        return false;
    }

    /** Die Brände, die gerade brennen (für Tests und die Vorführung). */
    public static List<Blaze> blazes() {
        return List.copyOf(BLAZES);
    }

    /** Vergisst den Brand, der an dieser Stelle begann (für Tests und die Vorführung) – seine Flammen greifen nicht mehr weiter. */
    public static void forget(BlockPos origin) {
        BLAZES.removeIf(blaze -> blaze.origin.equals(origin));
    }

    /** Vergisst, wo Gebautes ist (für Tests: nach dem Bauen neu nachsehen). */
    public static void forgetShelter() {
        SHELTERED.clear();
    }

    /**
     * Ein Blitz (oder ein Befehl) entzündet hier einen Brand: Die Flamme setzt sich in die Luft neben den getroffenen Block (am liebsten
     * obendrauf). Gibt zurück, ob es brennt.
     */
    public static boolean ignite(ServerLevel level, BlockPos struck) {
        WildfireBlock fire = Wildfire.WILDFIRE.get();
        for (Direction direction : new Direction[] {Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN}) {
            BlockPos at = struck.relative(direction);
            BlockState there = level.getBlockState(at);
            if (!there.isAir() && !there.is(ModTags.Blocks.WILDFIRE_BRUSH)) {
                continue;
            }
            BlockState flame = fire.stateFor(level, at);
            if (!flame.canSurvive(level, at)) {
                continue;
            }
            if (!covered(level, at)) {
                BLAZES.add(new Blaze(struck, level.getGameTime()));
            }
            level.setBlock(at, flame, Block.UPDATE_ALL);
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(Vec3.atCenterOf(at)) < 96.0 * 96.0) {
                    io.github.sirschrolli.kingdomsatwar.world.Tidings.overlay(player, Component.translatable("message.kingdomsatwar.wildfire.fire").withStyle(ChatFormatting.GOLD));
                }
            }
            return true;
        }
        return false;
    }

    /**
     * Die Nachbarn einer Flamme brennen: Laub wird zu Flammen oder vergeht, Unterholz brennt weg, Stämme verkohlen langsam; der Boden
     * darunter verbrennt. Gibt zurück, ob ringsum noch etwas brennt.
     */
    static boolean burn(ServerLevel level, BlockPos pos, int age, RandomSource random) {
        boolean any = false;
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (Direction direction : Direction.values()) {
            n.setWithOffset(pos, direction);
            BlockState state = level.getBlockState(n);
            if (!fuel(level, n, state)) {
                continue;
            }
            any = true;
            if (leaves(state)) {
                if (random.nextInt(3) == 0) {
                    level.setBlock(n, random.nextBoolean() ? flame(level, n, age, random) : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            } else if (state.is(ModTags.Blocks.WILDFIRE_BRUSH)) {
                if (random.nextInt(2) == 0) {
                    level.setBlock(n, flame(level, n, age, random), Block.UPDATE_ALL);
                }
            } else if (random.nextInt(9) == 0) {
                // ein Stamm verkohlt (die Flamme daneben brennt weiter, bis nichts mehr da ist)
                BlockState charred = ModBlocks.CHARRED_LOG.get().defaultBlockState();
                if (state.hasProperty(RotatedPillarBlock.AXIS)) {
                    charred = charred.setValue(RotatedPillarBlock.AXIS, state.getValue(RotatedPillarBlock.AXIS));
                }
                level.setBlock(n, charred, Block.UPDATE_ALL);
            }
        }
        if (random.nextInt(3) == 0) {
            scorch(level, pos.below());
        }
        return any;
    }

    /**
     * Eine Flamme an dieser Stelle (in einem Brand, der sich noch ausbreitet) – sonst nichts. Hält sie dort nicht (nichts Festes darunter,
     * nichts Brennbares daneben), erlischt sie gleich wieder ({@link WildfireBlock#onPlace}).
     */
    private static BlockState flame(ServerLevel level, BlockPos pos, int age, RandomSource random) {
        if (!covered(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return Wildfire.WILDFIRE.get().stateFor(level, pos).setValue(WildfireBlock.AGE, Math.min(15, age + random.nextInt(5) / 4));
    }

    /**
     * Das Feuer greift weiter: in die Luft neben etwas, das brennt (wie Feuer, nach oben schwerer) – aber nur in einem Brand, der sich noch
     * ausbreitet, nur wo es nicht regnet und nie in die Nähe von Gebautem.
     */
    static void spread(ServerLevel level, BlockPos pos, int age, RandomSource random) {
        if (!covered(level, pos)) {
            return;
        }
        BlockPos.MutableBlockPos target = new BlockPos.MutableBlockPos();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 3; dy++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    target.setWithOffset(pos, dx, dy, dz);
                    if (!level.getBlockState(target).isAir()) {
                        continue;
                    }
                    int weight = fuelAround(level, target);
                    if (weight == 0) {
                        continue;
                    }
                    // je mehr ringsum brennt, desto eher; nach oben weiter weg schwerer; ältere Flammen greifen weniger um sich
                    float chance = Math.min(0.5f, 0.07f * weight) * (dy > 1 ? 0.45f : 1.0f) * (1.0f - age / 30.0f);
                    if (random.nextFloat() >= chance || !covered(level, target) || sheltered(level, target)
                            || level.isRaining() && level.isRainingAt(target)) {
                        continue;
                    }
                    BlockState flame = Wildfire.WILDFIRE.get().stateFor(level, target)
                            .setValue(WildfireBlock.AGE, Math.min(15, age + random.nextInt(5) / 4));
                    if (flame.canSurvive(level, target)) {
                        level.setBlock(target, flame, Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    /** Wie viel ringsum brennt: Laub zählt drei, Unterholz zwei, ein Stamm eins. */
    private static int fuelAround(ServerLevel level, BlockPos pos) {
        int weight = 0;
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (Direction direction : Direction.values()) {
            BlockState state = level.getBlockState(n.setWithOffset(pos, direction));
            if (!burnable(state) || !fuel(level, n, state)) {
                continue;
            }
            weight += leaves(state) ? 3 : state.is(ModTags.Blocks.WILDFIRE_BRUSH) ? 2 : 1;
        }
        return weight;
    }

    /** Der Boden verbrennt: Gras, Erde, Podsol und Moos unter offenem Himmel werden zu Brandboden (nicht bei Gebautem). */
    public static void scorch(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!ground(state) || sheltered(level, pos)) {
            return;
        }
        BlockState above = level.getBlockState(pos.above());
        if (above.isAir() || above.is(Wildfire.WILDFIRE.get()) || above.is(ModTags.Blocks.WILDFIRE_BRUSH)) {
            level.setBlock(pos, Wildfire.BURNT_SOIL.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    // =====================================================================================
    // Flammen zählen, löschen
    // =====================================================================================

    /** Eine Flamme lodert auf (für den Rauch über dem Brand und die Tests). */
    static void lit(ServerLevel level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        ACTIVE.add(pos.asLong());
        for (Blaze blaze : BLAZES) {
            if (blaze.covers(pos)) {
                blaze.front.addLast(pos.immutable());
                if (blaze.front.size() > 48) {
                    blaze.front.removeFirst();
                }
                return;
            }
        }
    }

    /** Eine Flamme ist fort – erloschen, ausgeschlagen oder vom Wasser gelöscht. */
    static void out(ServerLevel level, BlockPos pos) {
        if (level.dimension() == Level.OVERWORLD) {
            ACTIVE.remove(pos.asLong());
        }
    }

    /** Wie viele Flammen gerade in der Oberwelt brennen. */
    public static int flames() {
        return ACTIVE.size();
    }

    /** Die Flammen in der Oberwelt (eine Abschrift). */
    public static long[] active() {
        return ACTIVE.toLongArray();
    }

    /** Ein Spieler hat eine Flamme gelöscht (ausgeschlagen oder mit Wasser): Nach {@value #FIREFIGHTER} hält er Brandwache. */
    static void doused(ServerPlayer player) {
        int count = DOUSED.merge(player.getUUID(), 1, Integer::sum);
        if (count >= FIREFIGHTER) {
            Achievements.grant(player, "adventure/firefighter");
        }
    }

    /** Die Flamme an dieser Stelle hat Wasser gelöscht: Das rechnet sich dem nächsten Spieler zu (wer sonst gießt hier Wasser aus?). */
    static void drowned(ServerLevel level, BlockPos pos) {
        ServerPlayer nearest = null;
        double best = 12.0 * 12.0;
        for (ServerPlayer player : level.players()) {
            double distance = player.distanceToSqr(Vec3.atCenterOf(pos));
            if (distance < best && !player.isSpectator()) {
                best = distance;
                nearest = player;
            }
        }
        if (nearest != null) {
            doused(nearest);
        }
    }

    // =====================================================================================
    // Hitzetage und Hitzegewitter
    // =====================================================================================

    /** Ist dieser Tag ein Hitzetag? Nur im Sommer, etwa jeder vierte Sommertag – fest nach dem Samen der Welt. */
    public static boolean heatDay(long seed, long day) {
        return Seasons.of(day) == Season.SUMMER && Math.floorMod(mix(seed ^ mix(day * 0x9E3779B97F4A7C15L + 0x7A11DF1EL)), 4L) == 0L;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** Die Warnung am Morgen eines Hitzetags (für die Vorführung auch zu jeder anderen Zeit). */
    public static void warn(ServerLevel level) {
        tell(level, "message.kingdomsatwar.wildfire.heat", ChatFormatting.GOLD);
    }

    /** Ruft gleich ein Hitzegewitter herbei (eine Minute lang, zu jeder Jahreszeit). */
    public static void storm(ServerLevel level) {
        forcedStormUntil = level.getGameTime() + (STORM_END - STORM_START);
        tell(level, "message.kingdomsatwar.wildfire.storm", ChatFormatting.GRAY);
    }

    /** Tobt gerade ein Hitzegewitter? */
    public static boolean storming(ServerLevel level) {
        if (level.getGameTime() < forcedStormUntil) {
            return true;
        }
        if (!Seasons.enabled(level.getServer()) || level.isRaining()) {
            return false;
        }
        long clock = level.getOverworldClockTime();
        long t = Math.floorMod(clock, 24000L);
        return t >= STORM_START && t < STORM_END && heatDay(level.getSeed(), Math.floorDiv(clock, 24000L));
    }

    /**
     * Ein Blitz schlägt in der Nähe ein (20 bis 72 Blöcke weit): Von ein paar Stellen sucht er sich die höchste – Wipfel ziehen ihn an. Trifft
     * er einen Baum, brennt es. Ein Blitz nur zum Sehen und Hören: Er setzt kein gewöhnliches Feuer und trifft niemanden. Gibt die Stelle
     * zurück, an der er einschlug (oder null).
     */
    public static @Nullable BlockPos strike(ServerLevel level, BlockPos near, RandomSource random) {
        BlockPos best = null;
        int bestScore = Integer.MIN_VALUE;
        for (int k = 0; k < 10; k++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double reach = 20.0 + random.nextDouble() * 52.0;
            int x = near.getX() + (int) Math.round(Math.cos(angle) * reach);
            int z = near.getZ() + (int) Math.round(Math.sin(angle) * reach);
            if (!level.isLoaded(new BlockPos(x, near.getY(), z))) {
                continue;
            }
            BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
            BlockState state = level.getBlockState(top);
            int score = top.getY() + (leaves(state) || state.is(BlockTags.OVERWORLD_NATURAL_LOGS) ? 16 : 0);
            if (score > bestScore) {
                bestScore = score;
                best = top;
            }
        }
        if (best == null) {
            return null;
        }
        // nicht jeder Blitz zündet, und ein Gewitter entfacht in einer Gegend nur einen Brand
        boolean spark = random.nextFloat() < IGNITE_CHANCE && !blazeNear(best, BLAZE_SPACING);
        return strikeAt(level, best, spark);
    }

    /** Der Blitz fährt genau hier hinein (zum Sehen und Hören); ist es ein Baum, brennt es – sicher (Befehl, Tests, Vorführung). */
    public static BlockPos strikeAt(ServerLevel level, BlockPos top) {
        return strikeAt(level, top, true);
    }

    private static BlockPos strikeAt(ServerLevel level, BlockPos top, boolean spark) {
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        if (bolt != null) {
            bolt.setVisualOnly(true);
            bolt.snapTo(Vec3.atBottomCenterOf(top.above()));
            level.addFreshEntity(bolt);
        }
        if (spark && fuel(level, top, level.getBlockState(top))) {
            ignite(level, top);
        }
        return top;
    }

    /** Brennt schon ein Brand in dieser Weite (waagerecht)? */
    private static boolean blazeNear(BlockPos pos, int distance) {
        for (Blaze blaze : BLAZES) {
            int dx = pos.getX() - blaze.origin.getX();
            int dz = pos.getZ() - blaze.origin.getZ();
            if (dx * dx + dz * dz < distance * distance) {
                return true;
            }
        }
        return false;
    }

    /** Der nächste Wipfel (gewachsenes Laub oben auf einem Baum) bis 48 Blöcke um diese Stelle – für {@code /kaw waldbrand blitz}. */
    public static @Nullable BlockPos nearestCrown(ServerLevel level, BlockPos near) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -48; dx <= 48; dx += 2) {
            for (int dz = -48; dz <= 48; dz += 2) {
                int x = near.getX() + dx;
                int z = near.getZ() + dz;
                if (!level.isLoaded(new BlockPos(x, near.getY(), z))) {
                    continue;
                }
                BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
                if (leaves(level.getBlockState(top)) && !sheltered(level, top)) {
                    double distance = dx * dx + dz * dz;
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = top;
                    }
                }
            }
        }
        return best;
    }

    // =====================================================================================
    // Der Lauf der Dinge
    // =====================================================================================

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        reset();
    }

    /** Alles vergessen (beim Start eines Servers und nach Tests). */
    public static void reset() {
        BLAZES.clear();
        ACTIVE.clear();
        SHELTERED.clear();
        DOUSED.clear();
        warnedDay = -1L;
        stormDay = -1L;
        forcedStormUntil = -1L;
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        long now = level.getGameTime();
        if (now % 600L == 0L) {
            SHELTERED.clear();
        }
        if (!BLAZES.isEmpty() && now % 2L == 0L) {
            smoke(level, level.getRandom());
        }
        if (now % 20L != 3L) {
            return;
        }
        // abgebrannte Brände vergessen (die letzten Flammen brennen von selbst aus)
        BLAZES.removeIf(blaze -> now - blaze.start > DURATION + 2400L);
        for (Blaze blaze : BLAZES) {
            flee(level, blaze);
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(Vec3.atCenterOf(blaze.origin)) < 64.0 * 64.0 && !blaze.front.isEmpty()) {
                    Achievements.grant(player, "adventure/wildfire");
                }
            }
        }
        // der Hitzetag: morgens die Warnung, nachmittags das Gewitter
        if (Seasons.enabled(level.getServer()) && !level.isRaining()) {
            long clock = level.getOverworldClockTime();
            long day = Math.floorDiv(clock, 24000L);
            long t = Math.floorMod(clock, 24000L);
            if (heatDay(level.getSeed(), day)) {
                if (t >= WARN && t < STORM_START && warnedDay != day) {
                    warnedDay = day;
                    tell(level, "message.kingdomsatwar.wildfire.heat", ChatFormatting.GOLD);
                }
                if (t >= STORM_START && t < STORM_END && stormDay != day) {
                    stormDay = day;
                    tell(level, "message.kingdomsatwar.wildfire.storm", ChatFormatting.GRAY);
                }
            }
        }
        if (storming(level)) {
            RandomSource random = level.getRandom();
            for (ServerPlayer player : List.copyOf(level.players())) {
                if (!player.isSpectator() && random.nextInt(STRIKE_ODDS) == 0) {
                    strike(level, player.blockPosition(), random);
                }
            }
        }
    }

    /**
     * Über jedem Brand eine Rauchsäule: Über der Mitte der Brandfront steigt dichter Rauch auf, dazu über einzelnen Flammen – immer über
     * den Kronen (unter dem Laub bliebe er hängen) und vom Wind ein wenig zur Seite geneigt, weithin zu sehen.
     */
    private static void smoke(ServerLevel level, RandomSource random) {
        for (Blaze blaze : BLAZES) {
            List<BlockPos> burning = new ArrayList<>();
            double cx = 0.0;
            double cz = 0.0;
            for (BlockPos at : blaze.front) {
                if (level.getBlockState(at).is(Wildfire.WILDFIRE.get())) {
                    burning.add(at);
                    cx += at.getX() + 0.5;
                    cz += at.getZ() + 0.5;
                }
            }
            if (burning.isEmpty()) {
                continue;
            }
            cx /= burning.size();
            cz /= burning.size();
            // der Wind: für jeden Brand aus einer Richtung, die bleibt
            double wind = (blaze.origin.asLong() * 0x9E3779B97F4A7C15L >>> 40) / (double) (1L << 24) * Math.PI * 2.0;
            double windX = Math.cos(wind) * 0.012;
            double windZ = Math.sin(wind) * 0.012;
            int puffs = Math.min(5, 1 + burning.size() / 5);
            for (int k = 0; k < puffs; k++) {
                double x;
                double z;
                double y;
                if (k % 2 == 0) {
                    // die Säule über der Mitte
                    x = cx + random.nextGaussian() * 1.8;
                    z = cz + random.nextGaussian() * 1.8;
                    y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z)) + 0.2;
                } else {
                    BlockPos at = burning.get(random.nextInt(burning.size()));
                    x = at.getX() + random.nextDouble();
                    z = at.getZ() + random.nextDouble();
                    y = Math.max(at.getY() + 0.6, level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) + 0.2);
                }
                level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, x, y, z, 0, windX + (random.nextDouble() - 0.5) * 0.02,
                        0.09 + random.nextDouble() * 0.06, windZ + (random.nextDouble() - 0.5) * 0.02, 1.0);
            }
        }
    }

    /** Die Tiere rings um einen Brand fliehen vor dem Feuer. */
    private static void flee(ServerLevel level, Blaze blaze) {
        if (blaze.front.isEmpty()) {
            return;
        }
        Vec3 danger = Vec3.atCenterOf(blaze.front.peekLast());
        for (Animal animal : level.getEntitiesOfClass(Animal.class, new AABB(blaze.origin).inflate(RADIUS + 12, 24, RADIUS + 12),
                animal -> animal.isAlive() && !animal.isLeashed())) {
            if (animal.distanceToSqr(danger) > 20.0 * 20.0) {
                continue;
            }
            Vec3 away = DefaultRandomPos.getPosAway(animal, 16, 7, danger);
            if (away != null) {
                animal.getNavigation().moveTo(away.x, away.y, away.z, 1.6);
            }
        }
    }

    private static void tell(ServerLevel level, String key, ChatFormatting color) {
        for (ServerPlayer player : level.players()) {
            io.github.sirschrolli.kingdomsatwar.world.Tidings.chat(player, Component.translatable(key).withStyle(color));
        }
    }
}
