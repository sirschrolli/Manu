package io.github.sirschrolli.kingdomsatwar.world.ambience;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/**
 * Was ringsum liegt (seit 2.0): Bäume, Wasser, Fels – und wo genau etwas rauscht, plätschert oder brodelt. Tastet die Landschaft Säule für
 * Säule ab, auf viele Ticks verteilt; das Ergebnis ({@link #view}) ist immer das Bild der letzten vollen Runde.
 */
public final class Surroundings {
    /** So weit (Blöcke) wird abgetastet, jede zweite Säule. */
    public static final int RADIUS = 34;
    public static final int SECTORS = 8;
    private static final int[] OFFSETS;

    static {
        List<Integer> all = new ArrayList<>();
        int n = RADIUS / 2;
        for (int dx = -n; dx <= n; dx++) {
            for (int dz = -n; dz <= n; dz++) {
                if (dx * dx + dz * dz <= n * n) {
                    all.add((dx * 2 + 64) << 8 | dz * 2 + 64);
                }
            }
        }
        // durcheinander, aber immer gleich: so sind schon nach wenigen Ticks alle Richtungen dabei
        java.util.Collections.shuffle(all, new java.util.Random(7L));
        OFFSETS = all.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Was dort zu hören ist. */
    public enum Kind {
        /** fallendes Wasser */
        WATERFALL,
        /** ein Bach oder Fluss */
        STREAM,
        /** Brandung am Ufer des Meeres */
        SURF,
        /** ein See, ein Teich: nur leises Plätschern am Ufer */
        POND,
        LAVA, FIRE,
        /** der Rand einer Insel, unter dem nichts mehr kommt (End, Leere, Abgrund) */
        VOID
    }

    /**
     * Ein Ort, der klingt.
     *
     * @param kind was
     * @param at   wo
     * @param size wie viel davon (Säulen)
     */
    public record Place(Kind kind, Vec3 at, int size) {}

    /**
     * Das Bild der Umgebung.
     *
     * @param trees  Anteil der Säulen mit Laub (0 bis 1)
     * @param water  Anteil Wasser
     * @param rock   Anteil nackter Fels
     * @param places Orte, die klingen (die nächsten zuerst)
     * @param rain   worauf es in jeder der acht Richtungen regnet (Osten zuerst, dann im Uhrzeigersinn)
     * @param hollow Anteil der Säulen, in denen gar nichts ist (über dem Nichts)
     */
    public record View(float trees, float water, float rock, List<Place> places, Matter[] rain, float hollow) {
        public static final View EMPTY = new View(0.0f, 0.0f, 0.0f, List.of(), new Matter[SECTORS], 0.0f);
    }

    private int next;
    private Vec3 ear = Vec3.ZERO;
    private int seen;
    private int leaves;
    private int wet;
    private int stony;
    private int hollow;
    private final List<Place> found = new ArrayList<>();
    private final int[][] rain = new int[SECTORS][Matter.values().length];
    private View view = View.EMPTY;

    public View view() {
        return this.view;
    }

    /** Alles vergessen (andere Welt, weit gesprungen). */
    public void reset() {
        this.next = 0;
        this.view = View.EMPTY;
    }

    /** Tastet die nächsten {@code columns} Säulen ab; {@code true}: eine Runde ist fertig. */
    public boolean advance(Level level, Vec3 at, int columns) {
        if (this.next == 0) {
            this.ear = at;
            this.seen = 0;
            this.leaves = 0;
            this.wet = 0;
            this.stony = 0;
            this.hollow = 0;
            this.found.clear();
            for (int[] sector : this.rain) {
                java.util.Arrays.fill(sector, 0);
            }
        }
        for (int i = 0; i < columns && this.next < OFFSETS.length; i++) {
            int offset = OFFSETS[this.next++];
            this.column(level, Mth.floor(this.ear.x) + (offset >> 8) - 64, Mth.floor(this.ear.z) + (offset & 255) - 64);
        }
        if (this.next < OFFSETS.length) {
            return false;
        }
        this.next = 0;
        this.publish();
        return true;
    }

    private void column(Level level, int x, int z) {
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return;
        }
        if (level.dimensionType().hasCeiling()) {
            this.under(level, x, z);
            return;
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        if (top < level.getMinY()) {
            // hier ist die Insel zu Ende: Der Sog kommt von unten herauf
            this.seen++;
            this.hollow++;
            this.add(Kind.VOID, new Vec3(x + 0.5, this.ear.y - 5.0, z + 0.5));
            return;
        }
        BlockPos pos = new BlockPos(x, top, z);
        BlockState state = level.getBlockState(pos);
        Matter matter = Matter.of(state);
        this.seen++;
        double dx = x + 0.5 - this.ear.x;
        double dz = z + 0.5 - this.ear.z;
        double way = Math.sqrt(dx * dx + dz * dz);
        FluidState fluid = state.getFluidState();
        if (matter == Matter.LEAVES) {
            this.leaves++;
        } else if (matter == Matter.ROCK) {
            this.stony++;
        }
        if (way < 15.0) {
            int sector = Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI * 2.0) * SECTORS), SECTORS);
            this.rain[sector][(fluid.is(FluidTags.WATER) ? Matter.LIQUID : matter).ordinal()]++;
        }
        if (Math.abs(top - this.ear.y) > 30.0) {
            return;
        }
        if (fluid.is(FluidTags.WATER)) {
            this.wet++;
            this.water(level, pos, state, fluid);
        } else if (fluid.is(FluidTags.LAVA)) {
            this.add(Kind.LAVA, new Vec3(x + 0.5, top + 0.8, z + 0.5));
        } else {
            // Feuer hat keine Höhe, die etwas aufhält: es steht über dem obersten Block
            BlockState above = level.getBlockState(pos.above());
            if (above.is(BlockTags.FIRE)) {
                this.add(Kind.FIRE, new Vec3(x + 0.5, top + 1.5, z + 0.5));
            }
        }
    }

    /** In Welten mit Decke (Nether) kennt die Höhenkarte nur die Decke: von Ohrhöhe nach unten bis zum Boden – oder bis zur Lava. */
    private void under(Level level, int x, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean air = false;
        for (int y = Mth.floor(this.ear.y) + 8; y > this.ear.y - 26.0; y--) {
            pos.set(x, y, z);
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && air) {
                if (state.getFluidState().is(FluidTags.LAVA)) {
                    this.add(Kind.LAVA, new Vec3(x + 0.5, y + 0.8, z + 0.5));
                } else if (state.is(BlockTags.FIRE)) {
                    this.add(Kind.FIRE, new Vec3(x + 0.5, y + 0.5, z + 0.5));
                }
                this.seen++;
                return;
            }
            air = state.isAir();
        }
    }

    private void water(Level level, BlockPos pos, BlockState state, FluidState fluid) {
        int x = pos.getX();
        int z = pos.getZ();
        if (!fluid.isSource()) {
            // fallendes Wasser: bis wohin?
            int bottom = pos.getY();
            BlockPos.MutableBlockPos down = pos.mutable();
            while (pos.getY() - bottom < 40) {
                down.setY(bottom - 1);
                FluidState below = level.getFluidState(down);
                if (!below.is(FluidTags.WATER) || below.isSource() || !(below.hasProperty(FlowingFluid.FALLING) && below.getValue(FlowingFluid.FALLING))) {
                    break;
                }
                bottom--;
            }
            int height = pos.getY() - bottom;
            this.add(height >= 3 ? Kind.WATERFALL : Kind.STREAM, new Vec3(x + 0.5, bottom + Math.min(2.5, height * 0.4) + 0.5, z + 0.5));
            return;
        }
        if (!(state.getBlock() instanceof LiquidBlock)) {
            return;     // Wasser in einem anderen Block (Kelp, nasse Stufe)
        }
        var biome = level.getBiome(pos);
        Vec3 at = new Vec3(x + 0.5, pos.getY() + 1.0, z + 0.5);
        boolean river = biome.is(BiomeTags.IS_RIVER);
        boolean sea = !river && (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_BEACH) || pos.getY() + 1 == level.getSeaLevel()
                && besideSea(level, pos));
        if (river) {
            this.add(Kind.STREAM, at);
        } else if (shore(level, x, pos.getY(), z)) {
            this.add(sea ? Kind.SURF : Kind.POND, at);
        }
    }

    /** Liegt gleich nebenan das Meer (der Strand gehört oft schon zum Land dahinter)? */
    private static boolean besideSea(Level level, BlockPos pos) {
        for (int i = 0; i < 4; i++) {
            BlockPos there = pos.offset(i == 0 ? 12 : i == 1 ? -12 : 0, 0, i == 2 ? 12 : i == 3 ? -12 : 0);
            var biome = level.getBiome(there);
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN)) {
                return true;
            }
        }
        return false;
    }

    /** Ist in vier Blöcken Umkreis Land? */
    private static boolean shore(Level level, int x, int y, int z) {
        for (int i = 0; i < 4; i++) {
            int ax = x + (i == 0 ? 3 : i == 1 ? -3 : 0);
            int az = z + (i == 2 ? 3 : i == 3 ? -3 : 0);
            if (level.hasChunk(ax >> 4, az >> 4)) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, ax, az) - 1;
                if (top >= y && !level.getFluidState(new BlockPos(ax, top, az)).is(FluidTags.WATER)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void add(Kind kind, Vec3 at) {
        this.found.add(new Place(kind, at, 1));
    }

    private void publish() {
        float all = Math.max(1, this.seen);
        Matter[] rain = new Matter[SECTORS];
        for (int s = 0; s < SECTORS; s++) {
            int best = 0;
            for (Matter matter : Matter.values()) {
                // Laub zählt doppelt: Unter Bäumen hört man vor allem die Blätter
                int count = this.rain[s][matter.ordinal()] * (matter == Matter.LEAVES ? 2 : 1);
                if (count > best) {
                    best = count;
                    rain[s] = matter;
                }
            }
        }
        // je Art die nächsten Orte; was beieinanderliegt, ist einer
        List<Place> places = new ArrayList<>();
        Vec3 here = this.ear;
        this.found.sort(Comparator.comparingDouble(place -> place.at().distanceToSqr(here)));
        int edges = 0;
        for (Place place : this.found) {
            if (place.kind() == Kind.VOID && ++edges > 160) {
                continue;       // weiter draußen ist nur noch mehr Nichts
            }
            double apart = place.kind() == Kind.SURF || place.kind() == Kind.STREAM || place.kind() == Kind.LAVA ? 14.0 : place.kind() == Kind.VOID ? 22.0 : 9.0;
            boolean known = false;
            for (int i = 0; i < places.size(); i++) {
                Place other = places.get(i);
                if (other.kind() == place.kind() && other.at().closerThan(place.at(), apart)) {
                    places.set(i, new Place(other.kind(), other.at(), other.size() + 1));
                    known = true;
                    break;
                }
            }
            if (!known && places.size() < 24) {
                places.add(place);
            }
        }
        this.view = new View(this.leaves / all, this.wet / all, this.stony / all, List.copyOf(places), rain, this.hollow / all);
    }
}
