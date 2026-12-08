package io.github.sirschrolli.kingdomsatwar.world.expedition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Maps;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.ExpeditionCamp;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Spuren der verschollenen Expedition (seit 3.3.10). Jedes Basislager ({@link ExpeditionCamp}, Stufe 1, entsteht mit der Welt)
 * ist der Anfang einer Spur aus vier Lagern: Von dort zog die Expedition weiter, jedes Mal 170 bis 230 Blöcke, ungefähr in dieselbe
 * Richtung (bis 30 Grad Abweichung je Etappe, nie ins Wasser). Wo die Lager liegen, folgt aus dem Basislager und seinem Samen – gebaut
 * werden die Lager 2 bis 4 erst, wenn jemand das Kartenblatt des vorigen Lagers entziffert hat ({@link #decipher}) und ihr Gelände
 * geladen ist (dann sofort, ehe jemand nah genug ist, um es zu sehen). Gespeichert als Anhang an der Oberwelt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class ExpeditionTrails {
    /** So viele Lager hat eine Spur (das Basislager mitgezählt). */
    public static final int CAMPS = 4;
    /** Wie weit die Expedition je Etappe zog (Blöcke). */
    public static final int MIN_LEG = 170;
    public static final int MAX_LEG = 230;
    /** Um wie viele Blöcke ein Lager von der geplanten Stelle abrücken darf, um ebenen Grund zu finden. */
    private static final int SHIFT = 8;
    /** So weit um ein Lager muss alles geladen sein, ehe es gebaut wird. */
    private static final int LOADED = 24;

    /** Ein Lager einer Spur: wo es liegt (x, z) und ob es schon gebaut ist. */
    public record Camp(int x, int z, boolean built) {
        static final Codec<Camp> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("x").forGetter(Camp::x),
                Codec.INT.fieldOf("z").forGetter(Camp::z),
                Codec.BOOL.fieldOf("built").forGetter(Camp::built)
        ).apply(instance, Camp::new));
    }

    /** Eine Spur: das Basislager, sein Samen und die vier Lager (das erste ist das Basislager). */
    public record Trail(BlockPos origin, long seed, List<Camp> camps) {
        static final Codec<Trail> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("origin").forGetter(Trail::origin),
                Codec.LONG.fieldOf("seed").forGetter(Trail::seed),
                Camp.CODEC.listOf().fieldOf("camps").forGetter(Trail::camps)
        ).apply(instance, Trail::new));

        Trail withBuilt(int index) {
            List<Camp> list = new ArrayList<>(this.camps);
            Camp camp = list.get(index);
            list.set(index, new Camp(camp.x(), camp.z(), true));
            return new Trail(this.origin, this.seed, List.copyOf(list));
        }

        /** Wo das Lager {@code index} liegt (y: die Höhe des Meeresspiegels, nur für Karten). */
        public BlockPos camp(int index, int y) {
            Camp camp = this.camps.get(index);
            return new BlockPos(camp.x(), y, camp.z());
        }
    }

    public static final Codec<ExpeditionTrails> CODEC = Trail.CODEC.listOf().xmap(ExpeditionTrails::new, trails -> trails.trails);

    private final List<Trail> trails;

    public ExpeditionTrails() {
        this(List.of());
    }

    private ExpeditionTrails(List<Trail> trails) {
        this.trails = new ArrayList<>(trails);
    }

    public static ExpeditionTrails of(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.EXPEDITIONS);
    }

    private static void save(ServerLevel level, ExpeditionTrails trails) {
        level.getServer().overworld().setData(ModAttachments.EXPEDITIONS, trails);
    }

    public List<Trail> trails() {
        return List.copyOf(this.trails);
    }

    /** Die Spur, die an diesem Basislager beginnt – oder {@code null}. */
    public @Nullable Trail find(BlockPos origin) {
        for (Trail trail : this.trails) {
            if (trail.origin().equals(origin)) {
                return trail;
            }
        }
        return null;
    }

    // =====================================================================================
    // Planen
    // =====================================================================================

    /**
     * Wo die vier Lager einer Spur liegen (das erste ist das Basislager): jede Etappe 170 bis 230 Blöcke weit, die Richtung schwankt bis
     * 30 Grad; liegt das Ziel im Wasser (Meer, Fluss, Strand, See), dreht die Expedition in Schritten von 25 Grad ab, notfalls auf
     * kürzerer Etappe; am Ziel sucht sie den ebensten trockenen Grund (bis {@value #SHIFT} Blöcke daneben). Hängt nur von Basislager und
     * Samen ab (und von der Welt) – immer dasselbe Ergebnis.
     */
    public static List<BlockPos> plan(ServerLevel level, BlockPos origin, long seed) {
        RandomSource random = RandomSource.create(seed ^ 0x3310_5EEDL);
        List<BlockPos> camps = new ArrayList<>();
        camps.add(origin);
        double heading = random.nextDouble() * Math.PI * 2.0;
        BlockPos at = origin;
        for (int i = 1; i < CAMPS; i++) {
            heading += (random.nextDouble() - 0.5) * Math.PI / 3.0;
            double distance = MIN_LEG + random.nextInt(MAX_LEG - MIN_LEG + 1);
            BlockPos target = null;
            for (int k = 0; k < 11 && target == null; k++) {
                // geradeaus, dann abwechselnd links und rechts weiter abdrehen; zuletzt auch kürzer
                double turn = (k + 1) / 2 * Math.toRadians(25.0) * (k % 2 == 1 ? 1 : -1);
                double d = k < 9 ? distance : distance * 0.7;
                double angle = heading + turn;
                int x = at.getX() + (int) Math.round(Math.cos(angle) * d);
                int z = at.getZ() + (int) Math.round(Math.sin(angle) * d);
                BlockPos spot = flattest(level, x, z);
                if (spot != null) {
                    target = spot;
                    heading = angle;
                }
            }
            if (target == null) {
                target = new BlockPos(at.getX() + (int) Math.round(Math.cos(heading) * distance), 0,
                        at.getZ() + (int) Math.round(Math.sin(heading) * distance));
            }
            camps.add(target);
            at = target;
        }
        return camps;
    }

    /** Der ebenste trockene Grund um (x, z) (Höhen aus dem Weltgenerator, ohne etwas zu laden) – oder {@code null}: alles Wasser. */
    private static @Nullable BlockPos flattest(ServerLevel level, int x, int z) {
        BlockPos best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int dx = -SHIFT; dx <= SHIFT; dx += SHIFT) {
            for (int dz = -SHIFT; dz <= SHIFT; dz += SHIFT) {
                int cx = x + dx;
                int cz = z + dz;
                if (!dry(level, cx, cz)) {
                    continue;
                }
                int lo = Integer.MAX_VALUE;
                int hi = Integer.MIN_VALUE;
                for (int k = 0; k < 9; k++) {
                    int px = cx + (k == 0 ? 0 : (int) Math.round(Math.cos(k * Math.PI / 4.0) * 6.0));
                    int pz = cz + (k == 0 ? 0 : (int) Math.round(Math.sin(k * Math.PI / 4.0) * 6.0));
                    int h = height(level, px, pz, Heightmap.Types.WORLD_SURFACE_WG);
                    lo = Math.min(lo, h);
                    hi = Math.max(hi, h);
                }
                int score = (hi - lo) * 4 + Math.abs(dx) / SHIFT + Math.abs(dz) / SHIFT;
                if (score < bestScore) {
                    bestScore = score;
                    best = new BlockPos(cx, 0, cz);
                }
            }
        }
        return best;
    }

    private static int height(ServerLevel level, int x, int z, Heightmap.Types type) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        return generator.getBaseHeight(x, z, type, level, level.getChunkSource().randomState());
    }

    /** Kein Wasser an dieser Stelle: kein Meer, kein Fluss, kein Strand, kein Sumpf, und der Boden liegt nicht unter Wasser. */
    private static boolean dry(ServerLevel level, int x, int z) {
        Holder<Biome> biome = level.getBiome(new BlockPos(x, level.getSeaLevel(), z));
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)
                || biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP)) {
            return false;
        }
        return height(level, x, z, Heightmap.Types.OCEAN_FLOOR_WG) >= height(level, x, z, Heightmap.Types.WORLD_SURFACE_WG);
    }

    // =====================================================================================
    // Die Spur aufnehmen, Kartenblätter entziffern
    // =====================================================================================

    /** Nimmt die Spur auf, die an diesem Basislager beginnt (falls noch nicht geschehen); das Basislager steht schon. */
    public static Trail register(ServerLevel level, BlockPos origin, long seed) {
        ExpeditionTrails trails = of(level);
        Trail known = trails.find(origin);
        if (known != null) {
            return known;
        }
        List<Camp> camps = new ArrayList<>();
        List<BlockPos> planned = plan(level, origin, seed);
        for (int i = 0; i < planned.size(); i++) {
            camps.add(new Camp(planned.get(i).getX(), planned.get(i).getZ(), i == 0));
        }
        Trail trail = new Trail(origin.immutable(), seed, List.copyOf(camps));
        trails.trails.add(trail);
        save(level, trails);
        return trail;
    }

    /** Vergisst die Spur, die an diesem Basislager beginnt (nur für Tests und Vorführungen: Ihre Lager entstehen dann nicht mehr). */
    public static void forget(ServerLevel level, BlockPos origin) {
        ExpeditionTrails trails = of(level);
        if (trails.trails.removeIf(trail -> trail.origin().equals(origin))) {
            save(level, trails);
        }
    }

    /**
     * Entziffert ein Kartenblatt: nimmt die Spur auf und gibt eine Karte zum nächsten Lager (ein rotes X, benannt nach dem Lager). Das
     * Lager entsteht, sobald sein Gelände geladen ist.
     */
    public static ItemStack decipher(ServerLevel level, ExpeditionLeg leg) {
        Trail trail = register(level, leg.origin(), leg.seed());
        int next = Mth.clamp(leg.leg(), 1, CAMPS - 1);
        return Maps.explorerMap(level, trail.camp(next, level.getSeaLevel()), "item.kingdomsatwar.map.expedition." + (next + 1),
                net.minecraft.world.level.saveddata.maps.MapDecorationTypes.RED_X);
    }

    // =====================================================================================
    // Die Lager bauen
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 20L != 7L) {
            return;
        }
        ExpeditionTrails trails = of(level);
        if (trails.trails.isEmpty()) {
            return;
        }
        boolean changed = false;
        for (int t = 0; t < trails.trails.size(); t++) {
            Trail trail = trails.trails.get(t);
            // wer am letzten Lager steht, hat Aldrics letztes Tagebuch gefunden
            Camp last = trail.camps().get(trail.camps().size() - 1);
            if (last.built()) {
                for (net.minecraft.server.level.ServerPlayer player : level.players()) {
                    double dx = player.getX() - (last.x() + 0.5);
                    double dz = player.getZ() - (last.z() + 0.5);
                    if (dx * dx + dz * dz < 64.0) {
                        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "adventure/last_diary");
                    }
                }
            }
            for (int i = 1; i < trail.camps().size(); i++) {
                Camp camp = trail.camps().get(i);
                if (camp.built() || !loaded(level, camp.x(), camp.z())) {
                    continue;
                }
                try {
                    build(level, trail, i);
                } catch (RuntimeException e) {
                    KingdomsAtWar.LOGGER.error("Lager {} der Expedition bei {} ließ sich nicht bauen", i + 1, trail.origin(), e);
                }
                trail = trail.withBuilt(i);
                trails.trails.set(t, trail);
                changed = true;
            }
        }
        if (changed) {
            save(level, trails);
        }
    }

    /** Ist alles um das Lager geladen? */
    static boolean loaded(ServerLevel level, int x, int z) {
        for (int cx = (x - LOADED) >> 4; cx <= (x + LOADED) >> 4; cx++) {
            for (int cz = (z - LOADED) >> 4; cz <= (z + LOADED) >> 4; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Der erste freie Block über dem gewachsenen Boden (nicht auf einem Baum, nicht auf Gras oder Schnee). */
    static int ground(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        while (y > level.getMinY() + 1) {
            BlockState below = level.getBlockState(new BlockPos(x, y - 1, z));
            if (below.is(BlockTags.LOGS) || below.is(BlockTags.LEAVES) || below.canBeReplaced() && below.getFluidState().isEmpty()) {
                y--;
            } else {
                break;
            }
        }
        return y;
    }

    /** Baut das Lager {@code index} (1 bis 3) dieser Spur an seiner Stelle, auf dem Boden dort. */
    public static SitePiece build(ServerLevel level, Trail trail, int index) {
        Camp camp = trail.camps().get(index);
        BlockPos origin = new BlockPos(camp.x(), ground(level, camp.x(), camp.z()), camp.z());
        long seed = trail.seed() * 31L + index;
        SitePiece piece = ExpeditionCamp.piece(origin, seed, index + 1, trail.origin(), trail.seed());
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(seed), all,
                ChunkPos.containing(origin), origin);
        return piece;
    }
}
