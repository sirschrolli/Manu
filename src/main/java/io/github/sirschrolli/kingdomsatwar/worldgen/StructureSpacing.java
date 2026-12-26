package io.github.sirschrolli.kingdomsatwar.worldgen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.fae.Mondhain;
import io.github.sirschrolli.kingdomsatwar.fae.Mondsteinbruch;
import io.github.sirschrolli.kingdomsatwar.fae.MystikStage;
import io.github.sirschrolli.kingdomsatwar.mixin.SpreadingPlacementAccess;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jspecify.annotations.Nullable;

/**
 * Der Abstandswächter (seit 1.0 Beta 17): Bauwerke stehen einander nicht mehr im Weg. Jede Art von Bauwerk liegt in Minecraft auf ihrem
 * eigenen Raster und weiß nichts von den anderen – so stand ein Friedhof mitten im Dorf oder ein Bienenhaus am Dungeontor. Jetzt gibt es
 * eine Rangfolge: Will ein Bauwerk entstehen, sieht der Wächter nach, ob ein ranghöheres so nah liegt, dass zwischen den Rändern beider
 * weniger als {@link ModServerConfig#STRUCTURE_GAP} Chunks frei blieben; dann bleibt der Platz leer.
 *
 * <ul>
 *   <li><b>Rang:</b> zuerst alles, was es nur einmal gibt (Drachennester, Siegelkreis, Burgen …), dann die Dörfer, dann die Orte der Bosse
 *   und die Dungeons, danach das Seltene vor dem Häufigen – verschwände ein seltenes Bauwerk, fiele es mehr auf.</li>
 *   <li><b>Nur was wirklich entsteht</b>, hält andere fern: Für jeden Nachbarn fragt der Wächter das Bauwerk selbst, ob es dort einen Platz
 *   findet (Biom, Gelände), und ob es nicht seinerseits einem noch wichtigeren weicht.</li>
 *   <li><b>Immer dasselbe Ergebnis:</b> Alles hängt nur am Startwert der Welt, nie daran, wer welche Gegend zuerst betritt. Karten,
 *   {@code /locate} und die Suchen der Mod fragen dieselbe Stelle und finden deshalb nichts, was es nicht gibt.</li>
 *   <li><b>Unterirdisches</b> (Prüfungskammern, antike Städte) stört Bauwerke an der Oberfläche nicht und umgekehrt; Minen und vergrabene
 *   Schätze zählen gar nicht.</li>
 * </ul>
 * Schon erzeugte Gegenden ändern sich nicht. Eingehängt ist der Wächter in {@code StructureSpacingMixin}.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class StructureSpacing {
    private enum Layer {
        SURFACE, DEEP, BOTH;

        boolean meets(Layer other) {
            return this == BOTH || other == BOTH || this == other;
        }
    }

    /** Weder im Weg noch verdrängt: Minen, vergrabene Schätze, die Sammelplatzierung der Nester und die Grenztürme (die achten selbst auf alles). */
    private static final Set<String> IGNORED = Set.of("minecraft:mineshafts", "minecraft:buried_treasures", "kingdomsatwar:dragon_lairs",
            "kingdomsatwar:realm_towers");

    /** Weichen nie: Nach den Dörfern richten sich schon Burgen, Grenzen und Magiertürme – sie selbst halten Abstand zu Nestern und Siegelkreis. */
    private static final Set<String> FIRM = Set.of("kingdomsatwar:villages");

    private static final Set<String> SETTLEMENTS = Set.of("kingdomsatwar:villages", "kingdomsatwar:sea_villages", "kingdomsatwar:umbrer_villages",
            "minecraft:villages");

    /** Orte, an denen ein Boss oder etwas Einmaliges wartet: Ihnen weicht alles Übrige, auch wenn es seltener ist. */
    private static final Set<String> LANDMARKS = Set.of("kingdomsatwar:mage_towers", "kingdomsatwar:robber_castle", "kingdomsatwar:volcano",
            "kingdomsatwar:labyrinth", "kingdomsatwar:serpent_temple", "kingdomsatwar:trap_temple", "kingdomsatwar:trial_arena",
            "kingdomsatwar:flame_sanctuary", "kingdomsatwar:phase_sanctuary", "kingdomsatwar:silent_cathedral", "kingdomsatwar:error_zone",
            "kingdomsatwar:mirror", "kingdomsatwar:coral_palace", "kingdomsatwar:clock_towers", "kingdomsatwar:basilisk_well",
            "kingdomsatwar:buried_abbey", "kingdomsatwar:cyclops_isle", "kingdomsatwar:ember_gate", "kingdomsatwar:sunken_temple",
            "kingdomsatwar:witch_grottos", "kingdomsatwar:soul_pens", "kingdomsatwar:star_webs", "kingdomsatwar:deep_dungeon",
            "kingdomsatwar:dungeon", "kingdomsatwar:pirate_bay", "minecraft:end_cities", "minecraft:nether_complexes", "minecraft:ocean_monuments",
            "minecraft:woodland_mansions", "minecraft:trial_chambers", "minecraft:ancient_cities");

    /** Nur in der Tiefe zu finden. */
    private static final Set<String> DEEP = Set.of("minecraft:ancient_cities", "minecraft:trial_chambers", "minecraft:strongholds");

    /** Oben ein Eingang, darunter ein weites Bauwerk. */
    private static final Set<String> BOTH = Set.of("kingdomsatwar:dungeon", "kingdomsatwar:deep_dungeon", "kingdomsatwar:dwarf_hall",
            "kingdomsatwar:crypt", "kingdomsatwar:labyrinth", "kingdomsatwar:brood_grotto", "kingdomsatwar:buried_abbey", "kingdomsatwar:basilisk_well",
            "kingdomsatwar:frost_grotto", "kingdomsatwar:volcano");

    /** Halbe Ausdehnung in Chunks, vom Startchunk aus gemessen; was hier fehlt, gilt als {@value #DEFAULT_RADIUS} Chunks groß. */
    private static final Map<String, Integer> RADIUS = Map.ofEntries(
            Map.entry("kingdomsatwar:villages", 6), Map.entry("kingdomsatwar:sea_villages", 3), Map.entry("kingdomsatwar:umbrer_villages", 4),
            Map.entry("kingdomsatwar:realm_castles", 4), Map.entry("kingdomsatwar:seal_circle", 3), Map.entry("kingdomsatwar:labyrinth", 4),
            Map.entry("kingdomsatwar:trap_temple", 3), Map.entry("kingdomsatwar:sea_dragon", 3), Map.entry("kingdomsatwar:fire_dragon_lair", 8), Map.entry("kingdomsatwar:ice_dragon_lair", 7),
            Map.entry("kingdomsatwar:lightning_dragon_lair", 7), Map.entry("kingdomsatwar:nature_dragon_lair", 7),
            Map.entry("kingdomsatwar:earth_dragon_lair", 7), Map.entry("kingdomsatwar:water_dragon_lair", 7),
            Map.entry("kingdomsatwar:volcano", 5), Map.entry("kingdomsatwar:shadow_citadel", 6), Map.entry("kingdomsatwar:sunken_atoll", 3),
            Map.entry("kingdomsatwar:mage_towers", 3), Map.entry("kingdomsatwar:silent_cathedral", 3), Map.entry("kingdomsatwar:phase_sanctuary", 3),
            Map.entry("kingdomsatwar:flame_sanctuary", 4), Map.entry("minecraft:nether_complexes", 5),
            Map.entry("minecraft:woodland_mansions", 4), Map.entry("minecraft:ocean_monuments", 3), Map.entry("minecraft:ancient_cities", 5),
            Map.entry("kingdomsatwar:aqueduct", 6), Map.entry("kingdomsatwar:tide_shrine", 1), Map.entry("minecraft:ruined_portals", 1),
            Map.entry("minecraft:ocean_ruins", 1), Map.entry("minecraft:nether_fossils", 2), Map.entry("minecraft:swamp_huts", 1),
            Map.entry("minecraft:igloos", 1), Map.entry("kingdomsatwar:soul_pens", 1), Map.entry("kingdomsatwar:star_webs", 1));

    private static final int DEFAULT_RADIUS = 2;

    /** Was es braucht, um ein Bauwerk zu fragen, ob es an einer Stelle Platz findet. */
    public record Ground(RegistryAccess registries, ChunkGenerator generator, StructureTemplateManager templates, LevelHeightAccessor heights) {
        public static Ground of(ServerLevel level) {
            return new Ground(level.registryAccess(), level.getChunkSource().getGenerator(), level.getServer().getStructureTemplateManager(), level);
        }
    }

    /** Eine Art von Bauwerk in dieser Welt, mit dem, was schon über ihre Plätze bekannt ist. */
    private static final class Kind {
        final String id;
        /** Woraus es besteht ({@code null}: eine Lichtung, die kein Bauwerk im Sinne von Minecraft ist). */
        final @Nullable StructureSet set;
        final StructurePlacement placement;
        /** Das Raster, wenn je Feld nur ein Chunk in Frage kommt – dann muss niemand die ganze Umgebung absuchen. */
        final @Nullable RandomSpreadStructurePlacement grid;
        final int radius;
        final Layer layer;
        /** Weicht nie: Es gibt nur eins davon, oder andere richten sich schon danach. */
        final boolean fixed;
        final int rank;
        final double rarity;
        final Map<Long, Boolean> stands = new ConcurrentHashMap<>();
        final Map<Long, Boolean> verdicts = new ConcurrentHashMap<>();
        /** Rechenzeit der Platzsuche (für die Messung im Test). */
        final LongAdder nanos = new LongAdder();

        Kind(String id, StructureSet set) {
            this.id = id;
            this.set = set;
            this.placement = set.placement();
            this.radius = RADIUS.getOrDefault(id, DEFAULT_RADIUS);
            this.layer = DEEP.contains(id) ? Layer.DEEP : BOTH.contains(id) ? Layer.BOTH : Layer.SURFACE;
            // die eigenen Platzierungen der Mod beantworten isStructureChunk ganz allein – sie laufen nicht durch den Wächter
            boolean unique = !(this.placement instanceof AbstractSpreadingStructurePlacement) || ownRule(this.placement);
            this.grid = !unique && this.placement instanceof RandomSpreadStructurePlacement spread && spread.spacing() > 1 ? spread : null;
            this.fixed = unique || FIRM.contains(id);
            this.rank = FIRM.contains(id) ? 0 : unique ? 1 : SETTLEMENTS.contains(id) ? 2 : LANDMARKS.contains(id) ? 3 : 4;
            this.rarity = rarity(this.placement);
        }

        /** Eine große Lichtung auf dem Raster von {@link SpacedPlacement} (dieselbe Rechnung wie bei Minecraft). */
        Kind(String id, int spacing, int separation, int salt, int radius) {
            this.id = id;
            this.set = null;
            this.grid = new RandomSpreadStructurePlacement(spacing, separation, RandomSpreadType.LINEAR, salt);
            this.placement = this.grid;
            this.radius = radius;
            this.layer = Layer.SURFACE;
            this.fixed = true;
            this.rank = 1;
            this.rarity = rarity(this.placement);
        }

        private static boolean ownRule(StructurePlacement placement) {
            try {
                return placement.getClass().getMethod("isStructureChunk", ChunkGeneratorStructureState.class, int.class, int.class).getDeclaringClass()
                        != AbstractSpreadingStructurePlacement.class;
            } catch (NoSuchMethodException e) {
                return false;
            }
        }

        /** Chunks je Bauwerk: groß = selten. */
        private static double rarity(StructurePlacement placement) {
            if (placement instanceof RandomSpreadStructurePlacement spread) {
                double share = ((SpreadingPlacementAccess) placement).kingdomsatwar$frequency();
                return (double) spread.spacing() * spread.spacing() / Math.max(1.0e-6, share);
            }
            return 1.0e9;
        }
    }

    private static final Map<ChunkGeneratorStructureState, StructureSpacing> WORLDS = Collections.synchronizedMap(new WeakHashMap<>());

    private final List<Kind> kinds = new ArrayList<>();
    private final Map<StructurePlacement, Integer> index = new IdentityHashMap<>();
    private volatile @Nullable Ground ground;

    private StructureSpacing(ChunkGeneratorStructureState state) {
        for (Holder<StructureSet> holder : state.possibleStructureSets()) {
            String id = holder.unwrapKey().map(key -> key.identifier().toString()).orElse("");
            if (!IGNORED.contains(id)) {
                this.kinds.add(new Kind(id, holder.value()));
            }
            if (id.equals("kingdomsatwar:wonders_fae")) {
                // die großen Lichtungen des Feenreichs sind Merkmale der Landschaft, keine Bauwerke – Platz brauchen sie trotzdem
                this.kinds.add(new Kind("mondhain", Mondhain.SPACING, Mondhain.SEPARATION, Mondhain.SALT, 3));
                this.kinds.add(new Kind("mystik_stage", MystikStage.SPACING, MystikStage.SEPARATION, MystikStage.SALT, 3));
                this.kinds.add(new Kind("moonstone_quarry", Mondsteinbruch.SPACING, Mondsteinbruch.SEPARATION, Mondsteinbruch.SALT, 3));
            }
        }
        this.kinds.sort(Comparator.<Kind>comparingInt(k -> k.rank).thenComparing(Comparator.<Kind>comparingDouble(k -> k.rarity).reversed())
                .thenComparing(k -> k.id));
        for (int i = 0; i < this.kinds.size(); i++) {
            this.index.put(this.kinds.get(i).placement, i);
        }
    }

    private static StructureSpacing of(ChunkGeneratorStructureState state) {
        StructureSpacing known = WORLDS.get(state);
        if (known == null) {
            known = new StructureSpacing(state);
            StructureSpacing other = WORLDS.putIfAbsent(state, known);
            if (other != null) {
                known = other;
            }
        }
        return known;
    }

    /** Für Tests: eine Welt, die der Server nicht führt. */
    public static void bind(ChunkGeneratorStructureState state, Ground ground) {
        of(state).ground = ground;
    }

    /** Vergisst eine Welt (nach einem Test). */
    public static void forget(ChunkGeneratorStructureState state) {
        WORLDS.remove(state);
    }

    /** Der Server endet: Alle Welten vergessen – sonst hielte das Gedächtnis die alte Welt im Speicher fest. */
    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        WORLDS.clear();
    }

    /** Nur für Tests: ein anderer Abstand für das, was dieser Faden gerade rechnet (0: ohne den Wächter). */
    private static final ThreadLocal<@Nullable Integer> TRIAL = new ThreadLocal<>();

    public static int gap() {
        Integer trial = TRIAL.get();
        if (trial != null) {
            return trial;
        }
        return ModServerConfig.SPEC.isLoaded() ? ModServerConfig.STRUCTURE_GAP.get() : ModServerConfig.STRUCTURE_GAP.getDefault();
    }

    public static <T> T withGap(int gap, java.util.function.Supplier<T> work) {
        Integer before = TRIAL.get();
        TRIAL.set(gap);
        try {
            return work.get();
        } finally {
            TRIAL.set(before);
        }
    }

    /** Darf das Bauwerk mit dieser Platzierung hier entstehen – oder steht ein wichtigeres zu nah? */
    public static boolean allowed(ChunkGeneratorStructureState state, StructurePlacement placement, int x, int z) {
        int gap = gap();
        if (gap <= 0) {
            return true;
        }
        StructureSpacing world = of(state);
        Integer i = world.index.get(placement);
        return i == null || world.verdict(state, i, x, z, gap);
    }

    private boolean verdict(ChunkGeneratorStructureState state, int i, int x, int z, int gap) {
        Kind kind = this.kinds.get(i);
        if (kind.fixed) {
            return true;
        }
        long key = ChunkPos.pack(x, z);
        Boolean known = kind.verdicts.get(key);
        if (known != null) {
            return known;
        }
        // Arten ohne Raster würfeln in jedem Chunk: Findet das Bauwerk hier ohnehin keinen Platz, muss niemand die Nachbarn fragen
        if (kind.grid == null && !this.stands(state, kind, x, z)) {
            kind.verdicts.put(key, false);
            return false;
        }
        boolean free = true;
        for (int j = 0; j < i && free; j++) {
            Kind other = this.kinds.get(j);
            if (kind.layer.meets(other.layer)) {
                free = !this.near(state, other, x, z, kind.radius + other.radius + gap);
            }
        }
        if (free && kind.grid == null && kind.placement instanceof RandomSpreadStructurePlacement) {
            free = !this.twin(state, kind, x, z, 2 * kind.radius + gap);
        }
        if (this.ground(state) != null) {
            kind.verdicts.put(key, free);
        }
        return free;
    }

    /**
     * Bauwerke ohne Raster (jeder Chunk kommt mit kleiner Wahrscheinlichkeit in Frage, etwa Aquädukte) halten auch untereinander Abstand:
     * Von zweien, die zu nah lägen, bleibt das mit der kleineren Losnummer.
     */
    private boolean twin(ChunkGeneratorStructureState state, Kind kind, int x, int z, int reach) {
        long own = lot(state.getLevelSeed(), x, z);
        for (int cx = x - reach + 1; cx < x + reach; cx++) {
            for (int cz = z - reach + 1; cz < z + reach; cz++) {
                if ((cx != x || cz != z) && lot(state.getLevelSeed(), cx, cz) < own && this.at(state, kind, cx, cz, x, z, reach)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static long lot(long seed, int x, int z) {
        long h = seed ^ ChunkPos.pack(x, z) * 0x9E3779B97F4A7C15L;
        h = (h ^ h >>> 32) * 0xD6E8FEB86659FD93L;
        return h ^ h >>> 32;
    }

    /** Beginnt weniger als {@code reach} Chunks entfernt ein solches Bauwerk? */
    private boolean near(ChunkGeneratorStructureState state, Kind other, int x, int z, int reach) {
        if (other.grid != null) {
            int spacing = other.grid.spacing();
            for (int gx = Math.floorDiv(x - reach, spacing); gx <= Math.floorDiv(x + reach, spacing); gx++) {
                for (int gz = Math.floorDiv(z - reach, spacing); gz <= Math.floorDiv(z + reach, spacing); gz++) {
                    ChunkPos spot = other.grid.getPotentialStructureChunk(state.getLevelSeed(), gx * spacing, gz * spacing);
                    if (this.at(state, other, spot.x(), spot.z(), x, z, reach)) {
                        return true;
                    }
                }
            }
            return false;
        }
        for (int cx = x - reach + 1; cx < x + reach; cx++) {
            for (int cz = z - reach + 1; cz < z + reach; cz++) {
                if (this.at(state, other, cx, cz, x, z, reach)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean at(ChunkGeneratorStructureState state, Kind other, int cx, int cz, int x, int z, int reach) {
        long dx = cx - x;
        long dz = cz - z;
        return dx * dx + dz * dz < (long) reach * reach && other.placement.isStructureChunk(state, cx, cz) && this.stands(state, other, cx, cz);
    }

    /** Findet das Bauwerk an diesem Chunk wirklich einen Platz? */
    private boolean stands(ChunkGeneratorStructureState state, Kind kind, int x, int z) {
        if (kind.set == null) {
            return true;
        }
        long key = ChunkPos.pack(x, z);
        Boolean known = kind.stands.get(key);
        if (known != null) {
            return known;
        }
        Ground ground = this.ground(state);
        if (ground == null) {
            return true;
        }
        boolean stands = false;
        long start = System.nanoTime();
        for (StructureSet.StructureSelectionEntry entry : kind.set.structures()) {
            Structure structure = entry.structure().value();
            var sampler = state.randomState().createClimateSampler(SamplerContext.builder().enableCaches().build());
            if (structure.findValidGenerationPoint(new Structure.GenerationContext(ground.registries(), ground.generator(), ground.generator().getBiomeSource(),
                    sampler, state.randomState(), ground.templates(), state.getLevelSeed(), new ChunkPos(x, z), ground.heights(),
                    structure.biomes()::contains)).isPresent()) {
                stands = true;
                break;
            }
        }
        kind.stands.put(key, stands);
        kind.nanos.add(System.nanoTime() - start);
        return stands;
    }

    private @Nullable Ground ground(ChunkGeneratorStructureState state) {
        Ground known = this.ground;
        if (known == null) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                for (ServerLevel level : server.getAllLevels()) {
                    if (level.getChunkSource().getGeneratorState() == state) {
                        known = Ground.of(level);
                        this.ground = known;
                        break;
                    }
                }
            }
        }
        return known;
    }

    /**
     * Steht ein Bauwerk so nah, dass etwas von {@code radius} Chunks halber Größe ihm den Platz nähme? Für alles, was kein Bauwerk im Sinne
     * von Minecraft ist, aber so aussieht (Burgruinen und andere Merkmale mit {@link SpacedPlacement}).
     */
    public static boolean nearAny(ChunkGeneratorStructureState state, int x, int z, int radius) {
        int gap = gap();
        if (gap <= 0) {
            return false;
        }
        StructureSpacing world = of(state);
        for (Kind other : world.kinds) {
            if (other.layer != Layer.DEEP && world.near(state, other, x, z, radius + other.radius + gap)) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Für den Test
    // =====================================================================================

    /** Ein Bauwerk, das wirklich entsteht: Art, Startchunk, halbe Ausdehnung. */
    public record Site(String id, int x, int z, int radius, boolean fixed, boolean grid) {}

    /** Alle Bauwerke, die in diesem Gebiet entstehen (Chunks, beide Grenzen eingeschlossen). */
    public static List<Site> survey(ChunkGeneratorStructureState state, int fromX, int fromZ, int toX, int toZ) {
        StructureSpacing world = of(state);
        List<Site> sites = new ArrayList<>();
        for (Kind kind : world.kinds) {
            if (kind.grid != null) {
                int spacing = kind.grid.spacing();
                for (int gx = Math.floorDiv(fromX, spacing); gx <= Math.floorDiv(toX, spacing); gx++) {
                    for (int gz = Math.floorDiv(fromZ, spacing); gz <= Math.floorDiv(toZ, spacing); gz++) {
                        ChunkPos spot = kind.grid.getPotentialStructureChunk(state.getLevelSeed(), gx * spacing, gz * spacing);
                        if (spot.x() >= fromX && spot.x() <= toX && spot.z() >= fromZ && spot.z() <= toZ
                                && kind.placement.isStructureChunk(state, spot.x(), spot.z()) && world.stands(state, kind, spot.x(), spot.z())) {
                            sites.add(new Site(kind.id, spot.x(), spot.z(), kind.radius, kind.fixed, true));
                        }
                    }
                }
                continue;
            }
            for (int x = fromX; x <= toX; x++) {
                for (int z = fromZ; z <= toZ; z++) {
                    if (kind.placement.isStructureChunk(state, x, z) && world.stands(state, kind, x, z)) {
                        sites.add(new Site(kind.id, x, z, kind.radius, kind.fixed, !(kind.placement instanceof RandomSpreadStructurePlacement)));
                    }
                }
            }
        }
        return sites;
    }

    /**
     * Wie oft eine Art mit Raster wirklich vorkommt: ihr Raster (Chunks), Felder gezählt, davon mit passendem Grund, davon auch ohne Nachbarn;
     * {@code print} ist der Abdruck aller Plätze – ändert er sich nicht, erzeugt eine neue Fassung dieselbe Welt.
     */
    public record Census(String id, int spacing, int fields, int ground, int free, long print) {
        /** So weit (Blöcke) ist es im Mittel bis zum nächsten – oder −1, wenn es keins gab. */
        public int distance() {
            return this.free == 0 ? -1 : (int) (0.5 * this.spacing * 16 / Math.sqrt((double) this.free / this.fields));
        }
    }

    /** Zählt jede Art mit Raster auf {@code (2 · fields + 1)²} Feldern um den Ursprung. */
    public static List<Census> census(ChunkGeneratorStructureState state, int fields) {
        StructureSpacing world = of(state);
        List<Census> list = new ArrayList<>();
        for (Kind kind : world.kinds) {
            if (kind.grid == null || kind.set == null) {
                continue;
            }
            int spacing = kind.grid.spacing();
            int ground = 0;
            int free = 0;
            long print = 0L;
            for (int gx = -fields; gx <= fields; gx++) {
                for (int gz = -fields; gz <= fields; gz++) {
                    ChunkPos spot = kind.grid.getPotentialStructureChunk(state.getLevelSeed(), gx * spacing, gz * spacing);
                    if (world.stands(state, kind, spot.x(), spot.z())) {
                        boolean stays = kind.placement.isStructureChunk(state, spot.x(), spot.z());
                        ground++;
                        free += stays ? 1 : 0;
                        print = print * 31L + lot(state.getLevelSeed(), spot.x(), spot.z()) + (stays ? 1L : 0L);
                    }
                }
            }
            list.add(new Census(kind.id, spacing, (2 * fields + 1) * (2 * fields + 1), ground, free, print));
        }
        return list;
    }

    /** Die Startchunks einer Art mit Raster, die auf {@code (2 · fields + 1)²} Feldern um den Ursprung wirklich entsteht. */
    public static List<ChunkPos> spots(ChunkGeneratorStructureState state, String id, int fields) {
        StructureSpacing world = of(state);
        List<ChunkPos> spots = new ArrayList<>();
        for (Kind kind : world.kinds) {
            if (!kind.id.equals(id) || kind.grid == null) {
                continue;
            }
            for (int gx = -fields; gx <= fields; gx++) {
                for (int gz = -fields; gz <= fields; gz++) {
                    ChunkPos spot = kind.grid.getPotentialStructureChunk(state.getLevelSeed(), gx * kind.grid.spacing(), gz * kind.grid.spacing());
                    if (world.stands(state, kind, spot.x(), spot.z()) && kind.placement.isStructureChunk(state, spot.x(), spot.z())) {
                        spots.add(spot);
                    }
                }
            }
        }
        return spots;
    }

    /** Auf welchem Anteil der Chunks ringsum hätte diese Art Platz (jeder {@code step}-te Chunk gefragt)? */
    public static double share(ChunkGeneratorStructureState state, String id, ChunkPos from, int rings, int step) {
        StructureSpacing world = of(state);
        int asked = 0;
        int stands = 0;
        for (Kind kind : world.kinds) {
            if (kind.id.equals(id)) {
                for (int x = -rings; x <= rings; x += step) {
                    for (int z = -rings; z <= rings; z += step) {
                        asked++;
                        stands += world.stands(state, kind, from.x() + x, from.z() + z) ? 1 : 0;
                    }
                }
            }
        }
        return asked == 0 ? 0.0 : (double) stands / asked;
    }

    /** Was die Platzsuche gekostet hat, die teuersten Arten zuerst: „Art: Plätze, Millisekunden je Platz“. */
    public static List<String> costs(ChunkGeneratorStructureState state) {
        return of(state).kinds.stream().filter(kind -> !kind.stands.isEmpty())
                .sorted(Comparator.<Kind>comparingLong(kind -> kind.nanos.sum()).reversed())
                .map(kind -> kind.id.replace("kingdomsatwar:", "") + ": " + kind.stands.size() + " à "
                        + String.format(java.util.Locale.ROOT, "%.1f", kind.nanos.sum() / 1.0e6 / kind.stands.size()) + " ms")
                .toList();
    }

    /** Dürfen sich diese beiden Arten überhaupt in die Quere kommen (nicht: eine oben, eine tief unten)? */
    public static boolean compete(ChunkGeneratorStructureState state, String a, String b) {
        Layer first = null;
        Layer second = null;
        for (Kind kind : of(state).kinds) {
            if (kind.id.equals(a)) {
                first = kind.layer;
            }
            if (kind.id.equals(b)) {
                second = kind.layer;
            }
        }
        return first != null && second != null && first.meets(second);
    }
}
