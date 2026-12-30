package io.github.sirschrolli.kingdomsatwar.world.ambience;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Die Luft rings um ein Ohr (seit 2.0): Vom Ohr aus breitet sich eine Flut durch alles aus, wo Schall hindurchkommt – Gänge, Türen, Fenster,
 * Ritzen. Danach ist bekannt, auf welchem Weg und aus welcher Richtung etwas zu hören ist: Der Regen kommt durch die offene Tür, der Wind
 * vom Höhlenausgang, das Grollen aus dem dunklen Gang – statt geradewegs durch die Wand.
 *
 * <p>Die Flut lässt sich auf mehrere Ticks verteilen ({@link #start}, {@link #advance}). Sie braucht nur die Blöcke, nichts vom Spielfenster,
 * und lässt sich darum im Spieltest prüfen.
 */
public final class AirField {
    /** So weit (Blöcke) reicht sie waagrecht und senkrecht. */
    public static final int REACH = 26;
    public static final int TALL = 15;
    /** So viele Stellen höchstens. */
    public static final int LIMIT = 9000;
    private static final int W = REACH * 2 + 1;
    private static final int T = TALL * 2 + 1;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};
    /** Aus Schritten von Block zu Block wird Weg in Blöcken (schräg ist kürzer als um die Ecke gezählt). */
    private static final float STRIDE = 0.76f;

    /** Wie viel Schall eine Stelle durchlässt. */
    private enum Way {
        /** Luft und alles, was kaum im Weg steht. */
        FREE,
        /** Glas, geschlossene Türen: Es kommt etwas durch, dumpfer. */
        THIN,
        SHUT
    }

    /**
     * Eine Stelle, an der es ins Freie geht.
     *
     * @param at    der erste Platz draußen
     * @param seen  aus dieser Richtung kommt es an: der letzte Punkt des Weges, den man vom Ohr aus sieht
     * @param path  Weg vom Ohr bis dorthin (Blöcke)
     * @param width wie viele Plätze der Weg an seiner engsten Stelle breit ist (eine Tür: zwei, auch wenn sich davor ein Vordach öffnet)
     * @param dull  wie dumpf es wird (0 bis 1): Glas oder eine Tür dazwischen
     */
    public record Opening(Vec3 at, Vec3 seen, float path, int width, float dull) {
        /** Wie viel von draußen hier ankommt (0 bis 1): durch eine offene Tür gut die Hälfte, durch eine geschlossene nur noch ein Rest. */
        public float gain() {
            return Mth.clamp(0.85f * (float) Math.pow(Math.min(this.width, 12) / 8.0, 0.4) / (1.0f + this.path / 9.0f) * (1.0f - this.dull) * (1.0f - 0.3f * this.dull), 0.0f, 1.0f);
        }
    }

    /**
     * Auf welchem Weg etwas ankommt.
     *
     * @param seen aus dieser Richtung
     * @param path so weit (Blöcke)
     * @param dull wie dumpf (0 bis 1)
     */
    public record Route(Vec3 seen, float path, float dull) {}

    private final short[] steps = new short[W * T * W];
    private final int[] from = new int[W * T * W];
    private final byte[] thin = new byte[W * T * W];
    private final int[] queue = new int[LIMIT];
    private final IntArrayList exits = new IntArrayList();
    private final List<BlockPos> lava = new ArrayList<>();
    private final List<BlockPos> falls = new ArrayList<>();
    private final List<BlockPos> fires = new ArrayList<>();
    private int head;
    private int tail;
    private int baseX;
    private int baseY;
    private int baseZ;
    private Vec3 ear = Vec3.ZERO;
    private boolean finished;
    private boolean outdoors;
    private int natural;
    private int built;
    private int wet;
    private int icy;
    private int beyond;
    private List<Opening> openings = List.of();
    private List<Route> reaches = List.of();

    // =====================================================================================
    // Die Flut
    // =====================================================================================

    /** Beginnt von vorn, an diesem Ohr. */
    public void start(Level level, Vec3 at) {
        Arrays.fill(this.steps, (short) 0);
        this.exits.clear();
        this.lava.clear();
        this.falls.clear();
        this.fires.clear();
        this.openings = List.of();
        this.reaches = List.of();
        this.head = 0;
        this.tail = 0;
        this.natural = 0;
        this.built = 0;
        this.wet = 0;
        this.icy = 0;
        this.beyond = 0;
        this.finished = false;
        this.ear = at;
        BlockPos home = BlockPos.containing(at);
        this.baseX = home.getX() - REACH;
        this.baseY = home.getY() - TALL;
        this.baseZ = home.getZ() - REACH;
        this.outdoors = outside(level, home.getX(), home.getY(), home.getZ());
        int first = index(REACH, TALL, REACH);
        this.steps[first] = 1;
        this.from[first] = -1;
        this.thin[first] = 0;
        this.queue[this.tail++] = first;
    }

    /** Läuft {@code count} Stellen weiter; {@code true}: fertig. */
    public boolean advance(Level level, int count) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        while (count-- > 0 && this.head < this.tail) {
            int cell = this.queue[this.head++];
            int x = cell % W;
            int z = cell / W % W;
            int y = cell / (W * W);
            for (int[] side : SIDES) {
                int nx = x + side[0];
                int ny = y + side[1];
                int nz = z + side[2];
                if (nx < 0 || ny < 0 || nz < 0 || nx >= W || ny >= T || nz >= W) {
                    this.beyond++;
                    continue;
                }
                int next = index(nx, ny, nz);
                if (this.steps[next] != 0) {
                    continue;
                }
                pos.set(this.baseX + nx, this.baseY + ny, this.baseZ + nz);
                BlockState state = level.getBlockState(pos);
                Way way = this.look(level, pos, state);
                if (way == Way.SHUT || way == Way.THIN && this.thin[cell] >= 2) {
                    this.steps[next] = -1;
                    continue;
                }
                this.steps[next] = (short) (this.steps[cell] + 1);
                this.from[next] = cell;
                this.thin[next] = (byte) (this.thin[cell] + (way == Way.THIN ? 1 : 0));
                if (!this.outdoors && way == Way.FREE && outside(level, pos.getX(), pos.getY(), pos.getZ())) {
                    if (this.exits.size() < 160) {
                        this.exits.add(next);     // draußen läuft die Flut nicht weiter
                    }
                    continue;
                }
                if (this.tail < LIMIT) {
                    this.queue[this.tail++] = next;
                } else {
                    this.beyond++;
                }
            }
        }
        if (this.head >= this.tail) {
            this.finish(level);
        }
        return this.finished;
    }

    /** Hier ist Schluss: auswerten, was bis jetzt bekannt ist. */
    public void finish(Level level) {
        if (!this.finished) {
            this.finished = true;
            this.openings = this.findOpenings(level);
            this.reaches = this.findReaches(level);
        }
    }

    /** Kommt hier Schall durch? Merkt sich nebenbei, woraus die Wände sind und wo es fließt und brennt. */
    private Way look(Level level, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return Way.FREE;
        }
        if (!state.getFluidState().isEmpty()) {
            if (state.getFluidState().is(FluidTags.LAVA)) {
                note(this.lava, pos, 6);
                return Way.SHUT;
            }
            if (state.getFluidState().is(FluidTags.WATER)) {
                this.wet++;
                if (!state.getFluidState().isSource()) {
                    note(this.falls, pos, 4);
                }
                return Way.SHUT;
            }
        }
        Way way = passes(level, pos, state);
        if (way == Way.FREE) {
            if (state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES)) {
                note(this.fires, pos, 5);
            }
            return way;
        }
        Matter matter = Matter.of(state);
        if (matter.natural()) {
            this.natural++;
            if (matter == Matter.ICE || matter == Matter.SNOW) {
                this.icy++;
            }
        } else {
            this.built++;
        }
        return way;
    }

    private static void note(List<BlockPos> list, BlockPos pos, int apart) {
        if (list.size() >= 6) {
            return;
        }
        for (BlockPos known : list) {
            if (known.closerThan(pos, apart)) {
                return;
            }
        }
        list.add(pos.immutable());
    }

    private static Way passes(Level level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof DoorBlock) {
            return state.getValue(DoorBlock.OPEN) ? Way.FREE : Way.THIN;
        }
        if (state.getBlock() instanceof TrapDoorBlock) {
            return state.getValue(TrapDoorBlock.OPEN) ? Way.FREE : Way.THIN;
        }
        Matter matter = Matter.of(state);
        if (matter == Matter.LEAVES || state.getBlock() instanceof FenceBlock || state.getBlock() instanceof FenceGateBlock) {
            return Way.FREE;
        }
        VoxelShape shape = state.getCollisionShape(level, pos);
        if (shape.isEmpty()) {
            return Way.FREE;
        }
        if (matter == Matter.GLASS) {
            return Way.THIN;
        }
        var box = shape.bounds();
        // Teppich, Schneedecke; Laterne, Kerze, Gitter: Da geht der Schall einfach vorbei
        if (box.getYsize() <= 0.3 && box.minY < 0.1 || box.getXsize() < 0.7 && box.getZsize() < 0.7 || matter == Matter.METAL && Math.min(box.getXsize(), box.getZsize()) < 0.3) {
            return Way.FREE;
        }
        return Way.SHUT;
    }

    /** Ist hier freier Himmel (Laub zählt nicht als Dach)? */
    public static boolean outside(Level level, int x, int y, int z) {
        if (y >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z)) {
            return true;
        }
        return level.getBrightness(LightLayer.SKY, new BlockPos(x, y, z)) >= 9 && !roofed(level, x, y, z);
    }

    /** Steht über dieser Stelle ein Dach – ein fester Block, der kein Laub ist? */
    public static boolean roofed(Level level, int x, int y, int z) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y + 1, z);
        for (int at = y + 1; at < top; at++) {
            pos.setY(at);
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !state.is(BlockTags.LEAVES) && !state.getCollisionShape(level, pos).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static int index(int x, int y, int z) {
        return (y * W + z) * W + x;
    }

    // =====================================================================================
    // Was dabei herauskam
    // =====================================================================================

    public boolean finished() {
        return this.finished;
    }

    public Vec3 ear() {
        return this.ear;
    }

    /** Stand das Ohr selbst im Freien? */
    public boolean outdoors() {
        return this.outdoors;
    }

    /** Wie viele Stellen erreichbar sind (ein Kämmerchen: wenige, eine Halle: Tausende). */
    public int size() {
        return this.tail;
    }

    /** Geht es am Rand noch weiter (ein großes Höhlennetz)? */
    public boolean vast() {
        return this.beyond > 24;
    }

    /** Welcher Teil der Wände gewachsen ist (1: Höhle, 0: Keller). */
    public float natural() {
        int all = this.natural + this.built;
        return all == 0 ? 0.0f : this.natural / (float) all;
    }

    /** Wie nass es ist (0 bis 1). */
    public float wet() {
        return Mth.clamp(this.wet / 60.0f, 0.0f, 1.0f);
    }

    /** Wie viel Eis und Schnee in den Wänden ist (0 bis 1). */
    public float icy() {
        int all = this.natural + this.built;
        return all == 0 ? 0.0f : Mth.clamp(this.icy * 3.0f / all, 0.0f, 1.0f);
    }

    public List<BlockPos> lava() {
        return this.lava;
    }

    /** Fließendes Wasser. */
    public List<BlockPos> falls() {
        return this.falls;
    }

    public List<BlockPos> fires() {
        return this.fires;
    }

    /** Wo es ins Freie geht, das Lauteste zuerst (höchstens vier). */
    public List<Opening> openings() {
        return this.openings;
    }

    /** Wie viel von draußen insgesamt ankommt: 1 im Freien, 0 tief im Berg. */
    public float exposure() {
        if (this.outdoors) {
            return 1.0f;
        }
        float sum = 0.0f;
        for (Opening opening : this.openings) {
            sum += opening.gain() * opening.gain();
        }
        return Math.min(0.85f, (float) Math.sqrt(sum));
    }

    private List<Opening> findOpenings(Level level) {
        if (this.exits.isEmpty()) {
            return List.of();
        }
        // die Flut findet die nächsten zuerst; was beieinander liegt, ist eine Öffnung
        List<int[]> groups = new ArrayList<>();
        for (int i = 0; i < this.exits.size(); i++) {
            int cell = this.exits.getInt(i);
            Vec3 at = this.center(cell);
            int[] home = null;
            for (int[] group : groups) {
                if (this.center(group[0]).closerThan(at, 3.5)) {
                    home = group;
                    break;
                }
            }
            if (home != null) {
                home[1]++;
            } else if (groups.size() < 10) {
                groups.add(new int[] {cell, 1});
            }
        }
        List<Opening> all = new ArrayList<>();
        for (int[] group : groups) {
            Route route = this.route(level, group[0]);
            all.add(new Opening(this.center(group[0]), route.seen(), route.path(), Math.min(group[1], this.narrowest(group[0])), route.dull()));
        }
        all.sort((a, b) -> Float.compare(b.gain(), a.gain()));
        // zwei aus fast derselben Richtung hört man als eine
        List<Opening> kept = new ArrayList<>();
        for (Opening opening : all) {
            Vec3 way = opening.seen().subtract(this.ear).normalize();
            boolean same = false;
            for (Opening other : kept) {
                same |= other.seen().subtract(this.ear).normalize().dot(way) > 0.93;
            }
            if (!same && opening.gain() > 0.02f) {
                kept.add(opening);
                if (kept.size() == 4) {
                    break;
                }
            }
        }
        return List.copyOf(kept);
    }

    /** Wie eng der Weg vom Ohr bis kurz vor diese Stelle wird: Plätze quer zur Richtung, höchstens zwölf. */
    private int narrowest(int cell) {
        int least = 12;
        int left = this.steps[cell];
        for (int at = this.from[cell]; at >= 0 && left-- > 0 && this.from[at] >= 0; at = this.from[at]) {
            int along = Math.abs(at - this.from[at]);
            least = Math.min(least, this.across(at, along == 1 ? W : 1) * this.across(at, along == W * W ? W : W * W));
        }
        return least;
    }

    /** Wie viele Plätze die Flut in dieser Richtung nebeneinander erreicht (höchstens drei zu jeder Seite). */
    private int across(int cell, int step) {
        int count = 1;
        for (int way = -1; way <= 1; way += 2) {
            for (int i = 1; i <= 3; i++) {
                int next = cell + way * i * step;
                if (next < 0 || next >= this.steps.length || this.steps[next] <= 0) {
                    break;
                }
                count++;
            }
        }
        return count;
    }

    private Vec3 center(int cell) {
        return new Vec3(this.baseX + cell % W + 0.5, this.baseY + cell / (W * W) + 0.5, this.baseZ + cell / W % W + 0.5);
    }

    private int cell(Vec3 at) {
        int x = Mth.floor(at.x) - this.baseX;
        int y = Mth.floor(at.y) - this.baseY;
        int z = Mth.floor(at.z) - this.baseZ;
        return x < 0 || y < 0 || z < 0 || x >= W || y >= T || z >= W ? -1 : index(x, y, z);
    }

    /** Der Weg vom Ohr zu dieser Stelle; {@code null}: Dorthin führt keiner (oder er liegt außerhalb der Flut). */
    public @Nullable Route route(Level level, Vec3 to) {
        int cell = this.cell(to);
        if (cell < 0) {
            return null;
        }
        if (this.steps[cell] <= 0) {
            // die Quelle steckt in einem Block (Truhe, Ofen, Wand): von der Seite, die am nächsten liegt
            int best = -1;
            for (int[] side : SIDES) {
                int near = this.cell(to.add(side[0], side[1], side[2]));
                if (near >= 0 && this.steps[near] > 0 && (best < 0 || this.steps[near] < this.steps[best])) {
                    best = near;
                }
            }
            if (best < 0) {
                return null;
            }
            cell = best;
        }
        return this.route(level, cell);
    }

    private Route route(Level level, int cell) {
        // den Weg zurück bis zum Ohr; die entfernteste Stelle, die man noch sieht, gibt die Richtung
        int[] chain = new int[Math.max(1, this.steps[cell])];
        int length = 0;
        for (int at = cell; at >= 0 && length < chain.length; at = this.from[at]) {
            chain[length++] = at;
        }
        int seen = length - 1;     // das Ohr selbst
        int low = 0;
        int high = length - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            if (visible(level, this.ear, this.center(chain[middle]))) {
                seen = middle;
                high = middle - 1;
            } else {
                low = middle + 1;
            }
        }
        Vec3 point = this.center(chain[seen]);
        float path = (float) this.ear.distanceTo(point) + (this.steps[cell] - this.steps[chain[seen]]) * STRIDE;
        // jede Ecke nimmt etwas Höhen, Glas und Türen viel mehr
        float bend = seen == 0 ? 0.0f : Math.min(0.4f, 0.08f + 0.012f * (this.steps[cell] - this.steps[chain[seen]]));
        float dull = 1.0f - (1.0f - bend) * (float) Math.pow(0.45, this.thin[cell]);
        if (point.distanceToSqr(this.ear) < 0.6) {
            // das Ohr sieht nichts davon (steckt in der Ecke): dann eben ungefähr dorthin
            point = this.center(chain[Math.max(0, length - 3)]);
        }
        return new Route(point, path, dull);
    }

    static boolean visible(Level level, Vec3 from, Vec3 to) {
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(BlockPos.containing(to));
    }

    /**
     * Eine zufällige Stelle in der Luft, {@code near} bis {@code far} Blöcke Weg vom Ohr. {@code hidden}: nur eine, die man von hier aus nicht
     * sieht (um die Ecke, im Nebengang).
     */
    public @Nullable Vec3 somewhere(Level level, int near, int far, boolean hidden, RandomSource random) {
        if (!this.finished || this.tail < 4) {
            return null;
        }
        // die Warteschlange ist nach Entfernung geordnet
        int first = this.firstAt((int) (near / STRIDE) + 1);
        int last = this.firstAt((int) (far / STRIDE) + 2) - 1;
        if (last <= first) {
            return null;
        }
        for (int i = 0; i < 10; i++) {
            Vec3 at = this.center(this.queue[first + random.nextInt(last - first + 1)]);
            if (!hidden || !visible(level, this.ear, at)) {
                return at;
            }
        }
        return null;
    }

    private int firstAt(int steps) {
        int low = 0;
        int high = this.tail;
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (this.steps[this.queue[middle]] < steps) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }

    /** Der weiteste Gang: aus dieser Richtung zieht die Luft (der letzte sichtbare Punkt dorthin). */
    public @Nullable Route farthest(Level level) {
        return !this.finished || this.tail < 60 ? null : this.route(level, this.queue[this.tail - 1]);
    }

    /** Wohin es in den vier Himmelsrichtungen am weitesten geht: Von dort kommt, was in Gängen und Hallen in der Luft liegt (höchstens vier). */
    public List<Route> reaches() {
        return this.reaches;
    }

    private List<Route> findReaches(Level level) {
        // hinten in der Warteschlange liegt das Weiteste
        int[] best = {-1, -1, -1, -1};
        int count = 0;
        for (int i = this.tail - 1; i > 0 && count < 4; i--) {
            int cell = this.queue[i];
            int dx = cell % W - REACH;
            int dz = cell / W % W - REACH;
            if (dx * dx + dz * dz < 4) {
                continue;
            }
            int sector = Math.abs(dx) >= Math.abs(dz) ? dx > 0 ? 0 : 2 : dz > 0 ? 1 : 3;
            if (best[sector] < 0) {
                best[sector] = cell;
                count++;
            }
        }
        List<Route> all = new ArrayList<>();
        for (int cell : best) {
            if (cell >= 0) {
                all.add(this.route(level, cell));
            }
        }
        return List.copyOf(all);
    }

    /** Irgendwo hinter einer geschlossenen Tür, höchstens {@code far} Blöcke Weg vom Ohr ({@code null}: Hier ist keine). */
    public @Nullable Vec3 behindDoor(int far, RandomSource random) {
        if (!this.finished) {
            return null;
        }
        int last = this.firstAt((int) (far / STRIDE) + 2);
        if (last < 8) {
            return null;
        }
        int start = random.nextInt(last);
        for (int i = 0; i < last; i++) {
            int cell = this.queue[(start + i) % last];
            if (this.thin[cell] > 0) {
                return this.center(cell);
            }
        }
        return null;
    }

    /** Unter der Decke: von hier fällt ein Tropfen auf den Boden darunter ({@code null}: keine passende Stelle gefunden). */
    public @Nullable Vec3 underCeiling(Level level, int near, int far, RandomSource random) {
        Vec3 at = this.somewhere(level, near, far, false, random);
        if (at == null) {
            return null;
        }
        BlockPos.MutableBlockPos pos = BlockPos.containing(at).mutable();
        int down = 0;
        while (down < 12 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty() && level.getFluidState(pos.below()).isEmpty()) {
            pos.move(0, -1, 0);
            down++;
        }
        return new Vec3(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5);
    }
}
