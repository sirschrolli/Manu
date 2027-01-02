package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.NestLocator;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePlacement;
import io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLocator;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.jspecify.annotations.Nullable;

/**
 * Das Land der Reiche (seit 3.0). Die Oberwelt ist in Felder von {@value #CELL} × {@value #CELL} Blöcken geteilt; in vielen
 * Feldern liegt der Sitz eines kleineren Reichs – an einer leicht verschobenen Stelle auf ebenem Land im Landesinneren, nie bei
 * einem Drachennest, dem Siegelkreis, einer Stammburg, einem Bauwerk in den Ringen um den Ursprung oder einem Dorf. Alles
 * folgt allein aus dem Startwert der Welt (wie bei {@link RealmLocator}).
 *
 * <p>Wem ein Ort gehört, entscheidet der nächste Sitz, gewichtet nach seiner Größe (die Stammburgen der großen Reiche reichen
 * am weitesten) – so gehört jeder Ort und jedes Dorf zu einem Reich. Ein Sitz zählt nur, wenn seine Burg steht oder ihr Chunk
 * noch nicht erzeugt ist (in alten Welten entstehen in schon erkundeten Gegenden keine neuen Burgen).
 */
public final class RealmMap {
    /** Kantenlänge eines Feldes (Blöcke). */
    public static final int CELL = 1024;
    /** So weit darf der Sitz von der Mitte seines Feldes abweichen. */
    private static final int JITTER = CELL / 2 - 150;
    private static final int GREAT_CLEARANCE = 640;
    private static final int NEST_CLEARANCE = 400;
    private static final int SEAL_CLEARANCE = 420;
    private static final int RING_CLEARANCE = 160;
    /** So weit (plus der Bauplatz) bleibt ein Sitz von jedem möglichen Dorf. */
    private static final int VILLAGE_CLEARANCE = 96;
    private static final int TRIES = 32;
    /** Nicht an der Küste: Kontinentalität mindestens „nahes Inland“. */
    private static final float NEAR_INLAND = -0.11f;

    private RealmMap() {}

    /** Der Sitz eines kleineren Reichs: Mitte des Bauplatzes (die Höhe kennt erst die Burg). */
    public record Site(Realm realm, int x, int z) {
        /** Derselbe Sitz mit dem Reich, das heute dort herrscht (seit 2.0 können Reiche untergehen, {@link io.github.sirschrolli.kingdomsatwar.war.fall.Successions}). */
        Site today() {
            Realm now = io.github.sirschrolli.kingdomsatwar.war.fall.Successions.now(this.realm);
            return now == this.realm ? this : new Site(now, this.x, this.z);
        }

        public ChunkPos chunk() {
            return new ChunkPos(this.x >> 4, this.z >> 4);
        }
    }

    /** Was je Welt gebraucht wird: Sperrzonen, die Platzierung der Dörfer und die schon berechneten Sitze. */
    private static final class Context {
        final WeakReference<ChunkGeneratorStructureState> state;
        final long seed;
        final @Nullable HolderSet<Biome> biomes;
        final List<int[]> avoid;
        final List<RandomSpreadStructurePlacement> villages;
        final Map<Long, Optional<Site>> sites = new ConcurrentHashMap<>();

        Context(ChunkGeneratorStructureState state, @Nullable HolderSet<Biome> biomes, List<int[]> avoid, List<RandomSpreadStructurePlacement> villages) {
            this.state = new WeakReference<>(state);
            this.seed = state.getLevelSeed();
            this.biomes = biomes;
            this.avoid = avoid;
            this.villages = villages;
        }
    }

    private static final Map<ChunkGeneratorStructureState, Context> CONTEXTS = Collections.synchronizedMap(new WeakHashMap<>());
    /** Dieselben Zusammenhänge nach dem Rauschzustand der Welt (das Bauwerk kennt nur ihn). */
    private static final Map<RandomState, Context> BY_NOISE = Collections.synchronizedMap(new WeakHashMap<>());
    /** Ob die Burg eines Sitzes steht oder noch entstehen kann (je Welt und Sitz-Chunk). */
    private static final Map<ServerLevel, Map<Long, Boolean>> STANDING = Collections.synchronizedMap(new WeakHashMap<>());

    private static Context context(ChunkGeneratorStructureState state) {
        Context context = CONTEXTS.get(state);
        if (context != null) {
            return context;
        }
        synchronized (CONTEXTS) {
            context = CONTEXTS.get(state);
            if (context == null) {
                context = create(state);
                CONTEXTS.put(state, context);
                BY_NOISE.put(state.randomState(), context);
            }
            return context;
        }
    }

    private static Context create(ChunkGeneratorStructureState state) {
        HolderSet<Biome> biomes = null;
        List<RandomSpreadStructurePlacement> villages = new ArrayList<>();
        List<int[]> avoid = new ArrayList<>();
        for (Holder<StructureSet> set : state.possibleStructureSets()) {
            StructurePlacement placement = set.value().placement();
            if (placement instanceof RealmCastlePlacement castles) {
                biomes = castles.biomes();
            } else if (placement instanceof RandomSpreadStructurePlacement spread && set.is(ModStructures.VILLAGES)) {
                villages.add(spread);
            } else if (placement instanceof ConcentricRingsStructurePlacement rings) {
                List<ChunkPos> positions = state.getRingPositionsFor(rings);
                if (positions != null) {
                    for (ChunkPos pos : positions) {
                        avoid.add(new int[] {pos.getMiddleBlockX(), pos.getMiddleBlockZ(), RING_CLEARANCE});
                    }
                }
            }
        }
        for (ChunkPos castle : RealmLocator.find(state).values()) {
            avoid.add(new int[] {castle.getMiddleBlockX(), castle.getMiddleBlockZ(), GREAT_CLEARANCE});
        }
        for (DragonType type : DragonType.values()) {
            ChunkPos nest = NestLocator.find(state, type);
            if (nest != null) {
                avoid.add(new int[] {nest.getMiddleBlockX(), nest.getMiddleBlockZ(), NEST_CLEARANCE});
            }
        }
        ChunkPos seal = SealCircleLocator.find(state);
        if (seal != null) {
            avoid.add(new int[] {seal.getMiddleBlockX(), seal.getMiddleBlockZ(), SEAL_CLEARANCE});
        }
        return new Context(state, biomes, List.copyOf(avoid), List.copyOf(villages));
    }

    // =====================================================================================
    // Die Sitze
    // =====================================================================================

    /** Der Startwert eines Feldes (aus dem Startwert der Welt). */
    static long cellSeed(long worldSeed, int cellX, int cellZ) {
        long h = worldSeed ^ 0x5EA7_0F_4EA1_3L;
        h ^= (long) cellX * 0x9E3779B97F4A7C15L;
        h = Long.rotateLeft(h, 29) * 0xBF58476D1CE4E5B9L;
        h ^= (long) cellZ * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return h * 0x2545F4914F6CDD1DL;
    }

    /** Der Sitz im Feld ({@code cellX}, {@code cellZ}) – oder {@code null}, wenn dort kein Reich sitzt. */
    public static @Nullable Site site(ChunkGeneratorStructureState state, int cellX, int cellZ) {
        Context context = context(state);
        return context.sites.computeIfAbsent(key(cellX, cellZ), k -> Optional.ofNullable(compute(state, context, cellX, cellZ))).orElse(null);
    }

    public static @Nullable Site site(ServerLevel level, int cellX, int cellZ) {
        Site site = site(level.getServer().overworld().getChunkSource().getGeneratorState(), cellX, cellZ);
        return site == null ? null : site.today();
    }

    /** Der Sitz eines kleineren Reichs (oder {@code null}, wenn es dort nicht sitzt – etwa bei einer fremden Kennung). */
    public static @Nullable Site site(ServerLevel level, Realm realm) {
        if (realm.great()) {
            return null;
        }
        Site site = site(level, realm.cellX(), realm.cellZ());
        return site != null && site.realm() == realm ? site : null;
    }

    private static long key(int cellX, int cellZ) {
        return ChunkPos.pack(cellX, cellZ);
    }

    private static @Nullable Site compute(ChunkGeneratorStructureState state, Context context, int cellX, int cellZ) {
        if (context.biomes == null) {
            return null;
        }
        BiomeSource source = NestLocator.biomeSource(state);
        if (source == null) {
            return null;
        }
        long seed = cellSeed(context.seed, cellX, cellZ);
        Realm realm = Realm.lesser(cellX, cellZ, seed);
        // so groß wie die Burg des Reichs (ihr Entwurf folgt aus der Kennung)
        int area = io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastlePlan.of(realm).platform() + 4;
        Climate.Sampler sampler = state.randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        BiomeResolver resolver = source.createResolver(sampler);
        java.util.Random random = new java.util.Random(seed ^ 0x51735L);
        int x0 = cellX * CELL + CELL / 2;
        int z0 = cellZ * CELL + CELL / 2;
        for (int i = 0; i < TRIES; i++) {
            int x = x0 + random.nextInt(2 * JITTER + 1) - JITTER;
            int z = z0 + random.nextInt(2 * JITTER + 1) - JITTER;
            if (blocked(context.avoid, x, z) || nearVillage(state, context, x, z, VILLAGE_CLEARANCE + area)) {
                continue;
            }
            if (!NestLocator.fitsArea(resolver, sampler, biome -> biome.is(ModTags.Biomes.HAS_REALM_SEAT), NEAR_INLAND, x, z, area)) {
                continue;
            }
            // die Burgen passen sich dem Gelände an: ein Hang ist kein Hindernis, nur kein Gebirge
            if (SealCircleLocator.relief(state.randomState(), x, z) <= (i < TRIES / 2 ? 14 : 20)) {
                return new Site(realm, x, z);
            }
        }
        return null;
    }

    private static boolean blocked(List<int[]> avoid, int x, int z) {
        for (int[] a : avoid) {
            double dx = a[0] - x;
            double dz = a[1] - z;
            if (dx * dx + dz * dz < (double) a[2] * a[2]) {
                return true;
            }
        }
        return false;
    }

    /** Könnte in der Nähe ein Dorf entstehen? (Dorf-Raster ringsum, wie beim Suchen der Dörfer) */
    private static boolean nearVillage(ChunkGeneratorStructureState state, Context context, int x, int z, int distance) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        for (RandomSpreadStructurePlacement spread : context.villages) {
            int spacing = spread.spacing();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    ChunkPos target = spread.getPotentialStructureChunk(context.seed, chunkX + dx * spacing, chunkZ + dz * spacing);
                    double ddx = target.getMiddleBlockX() - x;
                    double ddz = target.getMiddleBlockZ() - z;
                    if (ddx * ddx + ddz * ddz < (double) distance * distance && spread.isStructureChunk(state, target.x(), target.z())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Ist das der Chunk, in dem der Sitz seines Feldes liegt? (für die Platzierung der Burgen) */
    public static boolean isSeatChunk(ChunkGeneratorStructureState state, int chunkX, int chunkZ) {
        int cellX = Math.floorDiv((chunkX << 4) + 8, CELL);
        int cellZ = Math.floorDiv((chunkZ << 4) + 8, CELL);
        Site site = site(state, cellX, cellZ);
        return site != null && site.x() >> 4 == chunkX && site.z() >> 4 == chunkZ;
    }

    /** Das Reich, dessen Sitz in diesem Chunk liegt – nach dem Rauschzustand (für das Bauwerk; die Platzierung rechnete schon). */
    public static @Nullable Realm realmAt(RandomState randomState, int chunkX, int chunkZ) {
        Context context = BY_NOISE.get(randomState);
        if (context == null) {
            return null;
        }
        int cellX = Math.floorDiv((chunkX << 4) + 8, CELL);
        int cellZ = Math.floorDiv((chunkZ << 4) + 8, CELL);
        Optional<Site> site = context.sites.get(key(cellX, cellZ));
        if (site == null || site.isEmpty()) {
            ChunkGeneratorStructureState state = context.state.get();
            Site computed = state != null ? site(state, cellX, cellZ) : null;
            site = Optional.ofNullable(computed);
        }
        return site.filter(s -> s.x() >> 4 == chunkX && s.z() >> 4 == chunkZ).map(Site::realm).orElse(null);
    }

    /** Liegt ein Sitz näher als {@code distance} Blöcke an (x, z)? (andere Bauwerke halten Abstand) */
    public static boolean nearSeat(ChunkGeneratorStructureState state, int x, int z, int distance) {
        int minX = Math.floorDiv(x - distance, CELL);
        int maxX = Math.floorDiv(x + distance, CELL);
        int minZ = Math.floorDiv(z - distance, CELL);
        int maxZ = Math.floorDiv(z + distance, CELL);
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                Site site = site(state, cx, cz);
                if (site != null) {
                    double dx = site.x() - x;
                    double dz = site.z() - z;
                    if (dx * dx + dz * dz < (double) distance * distance) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // =====================================================================================
    // Das Land
    // =====================================================================================

    /** Steht die Burg dieses Sitzes – oder kann sie noch entstehen (ihr Chunk ist noch nicht erzeugt)? */
    public static boolean standing(ServerLevel level, Site site) {
        ServerLevel overworld = level.getServer().overworld();
        Map<Long, Boolean> known = STANDING.computeIfAbsent(overworld, l -> new ConcurrentHashMap<>());
        long key = site.chunk().pack();
        Boolean cached = known.get(key);
        if (cached != null) {
            return cached;
        }
        boolean standing = check(overworld, site);
        known.put(key, standing);
        return standing;
    }

    private static boolean check(ServerLevel overworld, Site site) {
        var registry = overworld.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Structure structure = registry.getValue(ModStructures.REALM_CASTLE_STRUCTURE);
        var sets = overworld.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        StructureSet set = sets.getValue(ModStructures.REALM_CASTLES);
        if (structure == null || set == null) {
            return false;
        }
        StructureManager structures = overworld.structureManager();
        return structures.checkStructurePresence(site.chunk(), structure, set.placement(), false) != StructureCheckResult.START_NOT_PRESENT;
    }

    /** Ein Herr eines Ortes: das Reich und wie weit es (gewichtet) entfernt ist. */
    private record Claim(Realm realm, double score) {}

    /** Das Reich, dem der Ort gehört: der nächste Sitz, gewichtet nach seiner Größe (die Stammburgen reichen am weitesten). */
    public static Realm owner(ServerLevel level, int x, int z) {
        Claim best = null;
        for (Map.Entry<Realm, ChunkPos> great : RealmLocator.all(level).entrySet()) {
            best = better(best, great.getKey(), great.getValue().getMiddleBlockX(), great.getValue().getMiddleBlockZ(), x, z);
        }
        int cellX = Math.floorDiv(x, CELL);
        int cellZ = Math.floorDiv(z, CELL);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                Site site = site(level, cellX + dx, cellZ + dz);
                if (site != null && standing(level, site)) {
                    best = better(best, site.realm(), site.x(), site.z(), x, z);
                }
            }
        }
        return best != null ? best.realm() : Realm.EISENMARK;
    }

    public static Realm owner(ServerLevel level, BlockPos pos) {
        return owner(level, pos.getX(), pos.getZ());
    }

    /**
     * Wem ein Ort gehört, wie es bei der Weltentstehung aussieht (seit 3.0.1, für die Wachtürme an den Grenzen): nach allen Sitzen –
     * ob ihre Burg steht, weiß man dort noch nicht. In neuen Welten ist das dasselbe wie {@link #owner(ServerLevel, int, int)}.
     */
    public static Realm ownerAtGeneration(ChunkGeneratorStructureState state, int x, int z) {
        Claim best = null;
        for (Map.Entry<Realm, ChunkPos> great : RealmLocator.find(state).entrySet()) {
            best = better(best, great.getKey(), great.getValue().getMiddleBlockX(), great.getValue().getMiddleBlockZ(), x, z);
        }
        int cellX = Math.floorDiv(x, CELL);
        int cellZ = Math.floorDiv(z, CELL);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                Site site = site(state, cellX + dx, cellZ + dz);
                if (site != null) {
                    best = better(best, site.realm(), site.x(), site.z(), x, z);
                }
            }
        }
        return best != null ? best.realm() : Realm.EISENMARK;
    }

    /**
     * Liegt der Ort nahe einer Stammburg, einem Drachennest, dem Siegelkreis oder einem Bauwerk in den Ringen um den Ursprung (zwei
     * Fünftel der Abstände, die ein Sitz hält)? Für die Wachtürme (seit 3.0.1).
     */
    public static boolean nearLandmark(ChunkGeneratorStructureState state, int x, int z) {
        for (int[] a : context(state).avoid) {
            double dx = a[0] - x;
            double dz = a[1] - z;
            double r = a[2] * 0.4;
            if (dx * dx + dz * dz < r * r) {
                return true;
            }
        }
        return false;
    }

    /** Der Weltzustand zum Rauschzustand (für Bauwerke, die nur ihn kennen; {@code null}, solange noch nichts gerechnet wurde). */
    public static @Nullable ChunkGeneratorStructureState stateOf(net.minecraft.world.level.levelgen.RandomState randomState) {
        Context context = BY_NOISE.get(randomState);
        return context == null ? null : context.state.get();
    }

    /** Könnte näher als {@code distance} Blöcke an (x, z) ein Dorf entstehen? (seit 3.0.1 auch für die Wachtürme) */
    public static boolean nearVillage(ChunkGeneratorStructureState state, int x, int z, int distance) {
        return nearVillage(state, context(state), x, z, distance);
    }

    /** Wo der Sitz eines Reichs ist (Mitte des Bauplatzes): Stammburg oder Sitz eines kleineren Reichs ({@code null}: unbekannt). */
    public static @Nullable BlockPos seatAtGeneration(ChunkGeneratorStructureState state, Realm realm) {
        if (realm.great()) {
            ChunkPos chunk = RealmLocator.find(state).get(realm);
            return chunk == null ? null : new BlockPos(chunk.getMiddleBlockX(), 0, chunk.getMiddleBlockZ());
        }
        Site site = site(state, realm.cellX(), realm.cellZ());
        return site != null && site.realm() == realm ? new BlockPos(site.x(), 0, site.z()) : null;
    }

    private static Claim better(@Nullable Claim best, Realm realm, int sx, int sz, int x, int z) {
        double dx = sx - x;
        double dz = sz - z;
        double score = Math.sqrt(dx * dx + dz * dz) / realm.seat().reach();
        return best == null || score < best.score() ? new Claim(realm, score) : best;
    }

    /** Die Sitze der kleineren Reiche im Umkreis von {@code cells} Feldern (für Befehle und Karten), die nächsten zuerst. */
    public static List<Site> around(ServerLevel level, BlockPos pos, int cells) {
        List<Site> out = new ArrayList<>();
        int cellX = Math.floorDiv(pos.getX(), CELL);
        int cellZ = Math.floorDiv(pos.getZ(), CELL);
        for (int dx = -cells; dx <= cells; dx++) {
            for (int dz = -cells; dz <= cells; dz++) {
                Site site = site(level, cellX + dx, cellZ + dz);
                if (site != null && standing(level, site)) {
                    out.add(site);
                }
            }
        }
        out.sort(java.util.Comparator.comparingDouble(s -> {
            double dx = s.x() - pos.getX();
            double dz = s.z() - pos.getZ();
            return dx * dx + dz * dz;
        }));
        return out;
    }
}
