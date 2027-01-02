package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.jspecify.annotations.Nullable;

/**
 * Findet Dörfer in der Nähe – für die Karten des Kartografen und für das, was sich die Dörfler über ihre Nachbarn
 * erzählen. Gesucht wird Ring um Ring im Raster der Dorf-Platzierung; ein Dorf (z. B. das eigene) lässt sich
 * ausschließen. Von einem gefundenen Dorf kennt man Mitte, Name und Bauweise.
 */
public final class VillageLocator {
    private VillageLocator() {}

    /** Ein Dorf: Mitte des Dorfplatzes, Name und Bauweise; {@code night}: ein Vampirdorf. */
    public record Found(BlockPos center, String name, VillageStyle style, boolean night) {
        public Found(BlockPos center, String name, VillageStyle style) {
            this(center, name, style, false);
        }
    }

    /**
     * Das nächste Dorf von {@code from} aus, höchstens {@code rings} Rasterfelder entfernt (ein Feld sind 34 Chunks);
     * {@code skip}: Startchunk eines Dorfs, das nicht zählt.
     */
    public static @Nullable Found nearest(ServerLevel level, BlockPos from, @Nullable ChunkPos skip, int rings) {
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        List<Holder<Structure>> villages = new ArrayList<>();
        for (VillageStyle style : VillageStyle.values()) {
            registry.get(ModStructures.village(style)).ifPresent(villages::add);
        }
        if (villages.isEmpty()) {
            return null;
        }
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        RandomSpreadStructurePlacement spread = null;
        for (StructurePlacement placement : state.getPlacementsForStructure(villages.get(0))) {
            if (placement instanceof RandomSpreadStructurePlacement random) {
                spread = random;
            }
        }
        if (spread == null) {
            return null;
        }
        StructureManager structures = level.structureManager();
        int ox = from.getX() >> 4;
        int oz = from.getZ() >> 4;
        Found best = null;
        double bestDist = Double.MAX_VALUE;
        for (int r = 0; r <= rings; r++) {
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.abs(x) != r && Math.abs(z) != r) {
                        continue;
                    }
                    ChunkPos target = spread.getPotentialStructureChunk(state.getLevelSeed(), ox + spread.spacing() * x, oz + spread.spacing() * z);
                    if (target.equals(skip) || !spread.isStructureChunk(state, target.x(), target.z())) {
                        continue;
                    }
                    Found found = at(level, structures, villages, spread, target);
                    if (found != null) {
                        double d = found.center().distSqr(from);
                        if (d < bestDist) {
                            best = found;
                            bestDist = d;
                        }
                    }
                }
            }
            // im ersten Ring mit einem Treffer liegt (fast immer) auch der nächste
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /**
     * Alle Dörfer in {@code radius} Blöcken (waagrecht) um {@code from} – für den Kartentisch (seit 2.3.1). Gesucht wird in allen
     * Rasterfeldern, die der Umkreis berührt; jedes Dorf nur einmal. Auf einen Schlag (für Tests) – im Spiel sucht der Kartentisch
     * mit einer {@link Search} in kleinen Häppchen.
     */
    public static List<Found> within(ServerLevel level, BlockPos from, int radius) {
        Search search = new Search(level, from, radius);
        while (!search.step(64)) {
            // weiter
        }
        return search.found();
    }

    /** Was in einem Rasterfeld gefunden wurde (je Welt gemerkt: Dörfer ändern sich nicht). */
    private static final java.util.Map<ServerLevel, java.util.Map<ChunkPos, java.util.Optional<Found>>> CACHE = new java.util.WeakHashMap<>();

    /**
     * Eine Suche nach Dörfern im Umkreis, die sich in Häppchen erledigen lässt (seit 2.3.1): Jedes Rasterfeld, in dem ein Dorf stehen
     * könnte, kostet einen Blick auf den Bauplatz – liegt dort eins, muss sein Anfang erzeugt werden. Ein paar Felder je Tick, damit
     * der Server nicht stockt.
     */
    /**
     * Wo in {@code radius} Blöcken um {@code from} ein Dorf stehen könnte: die Mitte des Startchunks jedes Rasterfelds, das ein Dorf
     * tragen darf – ohne Biom und Gelände zu prüfen, also schnell (seit 2.3.2, damit die Lager gesuchter Banden Dörfern fernbleiben).
     */
    public static List<BlockPos> candidates(ServerLevel level, BlockPos from, int radius) {
        List<BlockPos> list = new ArrayList<>();
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Holder<Structure> village = null;
        for (VillageStyle style : VillageStyle.values()) {
            var holder = registry.get(ModStructures.village(style));
            if (holder.isPresent()) {
                village = holder.get();
                break;
            }
        }
        if (village == null) {
            return list;
        }
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        RandomSpreadStructurePlacement spread = null;
        for (StructurePlacement placement : state.getPlacementsForStructure(village)) {
            if (placement instanceof RandomSpreadStructurePlacement random) {
                spread = random;
            }
        }
        if (spread == null) {
            return list;
        }
        int rings = radius / (spread.spacing() * 16) + 1;
        int ox = from.getX() >> 4;
        int oz = from.getZ() >> 4;
        java.util.Set<ChunkPos> seen = new java.util.HashSet<>();
        for (int x = -rings; x <= rings; x++) {
            for (int z = -rings; z <= rings; z++) {
                ChunkPos target = spread.getPotentialStructureChunk(state.getLevelSeed(), ox + spread.spacing() * x, oz + spread.spacing() * z);
                if (!seen.add(target)) {
                    continue;
                }
                long dx = target.getMiddleBlockX() - (long) from.getX();
                long dz = target.getMiddleBlockZ() - (long) from.getZ();
                if (dx * dx + dz * dz <= (long) radius * radius && spread.isStructureChunk(state, target.x(), target.z())) {
                    list.add(new BlockPos(target.getMiddleBlockX(), 64, target.getMiddleBlockZ()));
                }
            }
        }
        return list;
    }

    public static final class Search {
        private final ServerLevel level;
        private final BlockPos from;
        private final int radius;
        private final List<Holder<Structure>> villages = new ArrayList<>();
        private final List<ChunkPos> cells = new ArrayList<>();
        private final List<Found> found = new ArrayList<>();
        private @Nullable RandomSpreadStructurePlacement spread;
        private int next;

        public Search(ServerLevel level, BlockPos from, int radius) {
            this.level = level;
            this.from = from.immutable();
            this.radius = radius;
            var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
            for (VillageStyle style : VillageStyle.values()) {
                registry.get(ModStructures.village(style)).ifPresent(this.villages::add);
            }
            if (this.villages.isEmpty()) {
                return;
            }
            ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
            for (StructurePlacement placement : state.getPlacementsForStructure(this.villages.get(0))) {
                if (placement instanceof RandomSpreadStructurePlacement random) {
                    this.spread = random;
                }
            }
            if (this.spread == null) {
                return;
            }
            int rings = radius / (this.spread.spacing() * 16) + 1;
            int ox = from.getX() >> 4;
            int oz = from.getZ() >> 4;
            java.util.Set<ChunkPos> seen = new java.util.HashSet<>();
            for (int x = -rings; x <= rings; x++) {
                for (int z = -rings; z <= rings; z++) {
                    ChunkPos target = this.spread.getPotentialStructureChunk(state.getLevelSeed(), ox + this.spread.spacing() * x,
                            oz + this.spread.spacing() * z);
                    if (!seen.add(target)) {
                        continue;
                    }
                    int dx = target.getMiddleBlockX() - from.getX();
                    int dz = target.getMiddleBlockZ() - from.getZ();
                    if (dx * (long) dx + dz * (long) dz <= (long) (radius + 64) * (radius + 64)
                            && this.spread.isStructureChunk(state, target.x(), target.z())) {
                        this.cells.add(target);
                    }
                }
            }
            // die nahen Felder zuerst
            this.cells.sort(java.util.Comparator.comparingLong(c -> {
                long dx = c.getMiddleBlockX() - (long) from.getX();
                long dz = c.getMiddleBlockZ() - (long) from.getZ();
                return dx * dx + dz * dz;
            }));
        }

        /** Prüft höchstens {@code budget} Felder, die noch nicht gemerkt sind. {@code true}: fertig. */
        public boolean step(int budget) {
            var cache = CACHE.computeIfAbsent(this.level, l -> new java.util.HashMap<>());
            int work = 0;
            while (this.next < this.cells.size() && this.spread != null) {
                ChunkPos cell = this.cells.get(this.next);
                java.util.Optional<Found> known = cache.get(cell);
                if (known == null) {
                    if (work >= budget) {
                        return false;
                    }
                    work++;
                    known = java.util.Optional.ofNullable(at(this.level, this.level.structureManager(), this.villages, this.spread, cell));
                    cache.put(cell, known);
                }
                this.next++;
                known.filter(village -> village.center().distSqr(this.from) <= (long) this.radius * this.radius).ifPresent(this.found::add);
            }
            return true;
        }

        public boolean done() {
            return this.spread == null || this.next >= this.cells.size();
        }

        public List<Found> found() {
            return List.copyOf(this.found);
        }
    }

    private static @Nullable Found at(ServerLevel level, StructureManager structures, List<Holder<Structure>> villages,
            RandomSpreadStructurePlacement spread, ChunkPos target) {
        for (Holder<Structure> village : villages) {
            StructureCheckResult check = structures.checkStructurePresence(target, village.value(), spread, false);
            if (check == StructureCheckResult.START_NOT_PRESENT) {
                continue;
            }
            ChunkAccess chunk = level.getChunk(target.x(), target.z(), ChunkStatus.STRUCTURE_STARTS);
            StructureStart start = structures.getStartForStructure(village.value(), chunk);
            if (start != null && start.isValid() && !start.getPieces().isEmpty()
                    && start.getPieces().getFirst() instanceof KingdomVillagePiece square) {
                return new Found(square.center(), square.villageName(), square.style(), square.night());
            }
        }
        return null;
    }

    /** Alle Stücke des Dorfs mit dieser Mitte (leer: Dort steht keins, oder sein Anfang ist gerade nicht geladen). */
    public static List<KingdomVillagePiece> pieces(ServerLevel level, BlockPos center) {
        ChunkPos at = startChunk(center);
        if (!level.hasChunk(at.x(), at.z())) {
            return List.of();
        }
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        ChunkAccess chunk = level.getChunk(at.x(), at.z());
        for (VillageStyle style : VillageStyle.values()) {
            var holder = registry.get(ModStructures.village(style));
            StructureStart start = holder.isEmpty() ? null : chunk.getStartForStructure(holder.get().value());
            if (start == null || !start.isValid()) {
                continue;
            }
            List<KingdomVillagePiece> out = new ArrayList<>();
            for (var piece : start.getPieces()) {
                if (piece instanceof KingdomVillagePiece one) {
                    out.add(one);
                }
            }
            return out;
        }
        return List.of();
    }

    /** Der Startchunk eines Dorfs mit dieser Mitte (der Dorfplatz liegt in der Mitte seines Startchunks). */
    public static ChunkPos startChunk(BlockPos center) {
        return ChunkPos.containing(center);
    }
}
