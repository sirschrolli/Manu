package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Begehbarkeit eines Bauwerks: Kommt ein Spieler zu Fuß überall hin, wo es etwas zu holen oder zu tun gibt – Truhen, Fässer,
 * Betten, Werkbänke –, und taugen die Treppen?
 *
 * <p>Der Spieler ist 0,6 breit und 1,8 hoch, steigt von selbst 0,6 hinauf, springt 1,25 hoch (wenn über seinem Kopf Platz
 * ist), klettert an Leitern und Ranken, schwimmt, öffnet Holztüren, Zauntore und Falltüren (eiserne nur, wenn ein Knopf,
 * Hebel oder eine Druckplatte daneben sitzt) und meidet Lava, Feuer und Kakteen. Geheimgänge findet er (seit 1.0 Beta 11): was
 * ein verborgener Schalter im Bauwerk bewegt, steht für ihn offen – Geheimsteine, drehende Regale, ausgefahrene Stufen. Er steht auf Blockmitten und Blockgrenzen:
 * In der Mitte passt er durch eine Tür, auf der Grenze zur nächsten Stufe steht er schon auf deren niedriger Hälfte. Er
 * beginnt draußen rings um das Bauwerk (bei schwebenden Bauwerken auf ihren freien Flächen).
 *
 * <p>Gemeldet wird: was man gar nicht erreicht, was man drinnen nur mit Springen erreicht (eine Stufe ohne Treppe, eine
 * Treppe, deren erste Stufe zugestellt ist) und jede Treppe, die man nicht von unten nach oben gehen kann – weil man sich
 * den Kopf stößt, weil unten etwas im Weg steht oder weil sie oben an einer Wand endet.
 */
public final class WalkAudit {
    private static final double W = 0.3;            // halbe Breite des Spielers
    private static final double H = 1.8;            // seine Höhe
    private static final double STEP = 0.6;         // so hoch steigt er von selbst
    private static final double JUMP = 1.25;        // so hoch springt er
    private static final double EYE = 1.62;
    private static final double REACH = 4.5;        // so weit greift er
    private static final double EPS = 1.0E-4;
    private static final double SCAN = 32.0;        // so tief sucht er beim Fallen nach Boden
    private static final int MARGIN = 4;            // so weit rings um das Bauwerk beginnt er
    private static final int LIMIT = 3_000_000;     // höchstens so viele Stellen
    private static final AABB[] NONE = new AABB[0];
    private static final int NEVER = 0;             // springen: nie (Treppen)
    private static final int OUTDOORS = 1;          // nur draußen (über Stufen im Gelände)
    private static final int ALWAYS = 2;

    /** Ein Fund: die Stelle (zum Ansehen) und die Meldung. */
    public record Finding(BlockPos pos, String text) {}

    private final ServerLevel level;
    private final BoundingBox box;
    private final int minX;
    private final int minZ;
    private final int minY;
    private final int maxY;
    private final int cellsX;
    private final int cellsZ;
    private final Long2ObjectOpenHashMap<AABB[]> shapes = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet hazards = new LongOpenHashSet();
    /** Die geheimen Mechanismen, die ein Schalter im Bauwerk bewegt: für ihn stehen sie offen. */
    private final LongOpenHashSet secrets = new LongOpenHashSet();

    private WalkAudit(ServerLevel level, BoundingBox box) {
        this.level = level;
        this.box = box;
        this.minX = box.minX() - MARGIN;
        this.minZ = box.minZ() - MARGIN;
        this.cellsX = (box.getXSpan() + 2 * MARGIN) * 2;
        this.cellsZ = (box.getZSpan() + 2 * MARGIN) * 2;
        this.minY = Math.max(level.getMinY(), box.minY() - 2);
        // liegt das Bauwerk unter der Erde, beginnt man oben auf dem Gelände: bis dorthin reicht die Suche
        int top = box.maxY() + 3;
        for (int x = this.minX; x < this.minX + this.cellsX / 2; x += 4) {
            for (int z = this.minZ; z < this.minZ + this.cellsZ / 2; z += 4) {
                top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 2);
            }
        }
        this.maxY = Math.min(level.getMaxY(), top);
        // die verborgenen Schalter und was sie bewegen
        for (BlockPos pos : BlockPos.betweenClosed(box.minX() - MARGIN, this.minY, box.minZ() - MARGIN, box.maxX() + MARGIN,
                Math.min(this.maxY, box.maxY() + 2), box.maxZ() + MARGIN)) {
            if (level.getBlockState(pos).getBlock() instanceof io.github.sirschrolli.kingdomsatwar.block.secret.SecretSwitchBlock) {
                for (BlockPos mechanism : io.github.sirschrolli.kingdomsatwar.block.secret.SecretMechanisms.find(level, pos)) {
                    this.secrets.add(mechanism.asLong());
                }
            }
        }
    }

    /** Prüft das Bauwerk in {@code box}; {@code where} beschreibt eine Stelle für die Meldung. */
    public static List<Finding> check(ServerLevel level, BoundingBox box, Function<BlockPos, String> where) {
        return new WalkAudit(level, box).run(where, List.of(), List.of());
    }

    /**
     * Wie {@link #check(ServerLevel, BoundingBox, Function)}, aber der Spieler beginnt an den Stellen {@code from} (dort, wo
     * die Füße stehen) – für Bauwerke, zu denen man nicht über das Gelände kommt (etwa im Abgrund schwebend).
     */
    public static List<Finding> check(ServerLevel level, BoundingBox box, Function<BlockPos, String> where, List<BlockPos> from) {
        return new WalkAudit(level, box).run(where, from, List.of());
    }

    /**
     * Wie {@link #check(ServerLevel, BoundingBox, Function)}; kommt man von außen aber an keines der Ziele heran (ein Bauwerk,
     * das schwebt oder verborgen im Fels liegt), meldet das eine Zeile, und geprüft wird ab den Stellen {@code inside} (etwa
     * der Mitte des Bauwerks): ob man drinnen überall hinkommt.
     */
    public static List<Finding> checkWithin(ServerLevel level, BoundingBox box, Function<BlockPos, String> where, List<BlockPos> inside) {
        return new WalkAudit(level, box).run(where, List.of(), inside);
    }

    /**
     * Zur Fehlersuche: eine Karte von oben, Zeile für Zeile (z), je Spalte (x) die höchste Stelle, an der er ohne Springen unter
     * Dach mit den Füßen war (Höhe über {@code box.minY()} als Ziffer 0–9, a–z), {@code ^} nur mit Springen, {@code .} nie;
     * ein Ziel ist {@code T} (erreichbar) oder {@code X} (nicht).
     */
    public static List<String> map(ServerLevel level, BoundingBox box) {
        WalkAudit audit = new WalkAudit(level, box);
        LongArrayList starts = audit.starts(true);
        if (starts.isEmpty()) {
            starts = audit.starts(false);
        }
        LongOpenHashSet any = audit.explore(starts, ALWAYS, null);
        LongOpenHashSet easy = audit.explore(starts, OUTDOORS, null);
        Long2ObjectOpenHashMap<double[]> anyColumns = columns(any);
        LongOpenHashSet anyBlocks = audit.blocks(any);
        LongOpenHashSet easyBlocks = audit.blocks(easy);
        List<String> out = new ArrayList<>();
        for (int z = box.minZ(); z <= box.maxZ(); z++) {
            StringBuilder row = new StringBuilder();
            for (int x = box.minX(); x <= box.maxX(); x++) {
                char c = '.';
                for (int y = box.maxY(); y >= box.minY(); y--) {
                    long k = BlockPos.asLong(x, y, z);
                    if (easyBlocks.contains(k)) {
                        c = Character.forDigit(Math.min(35, Math.max(0, y - box.minY())), 36);
                        break;
                    }
                    if (anyBlocks.contains(k) && c == '.') {
                        c = '^';
                    }
                }
                for (int y = box.minY(); y <= box.maxY(); y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (audit.target(level.getBlockState(pos), pos)) {
                        c = audit.reachable(anyColumns, List.of(pos)) ? 'T' : 'X';
                    }
                }
                row.append(c);
            }
            out.add(row.toString());
        }
        return out;
    }

    /** Zur Fehlersuche: die Blöcke, in denen er von {@code from} aus mit den Füßen war (ohne unter Dach zu springen). */
    public static java.util.Set<BlockPos> reached(ServerLevel level, BoundingBox box, List<BlockPos> from) {
        WalkAudit audit = new WalkAudit(level, box);
        java.util.Set<BlockPos> out = new java.util.HashSet<>();
        for (long k : audit.blocks(audit.explore(audit.at(from), OUTDOORS, null))) {
            out.add(BlockPos.of(k));
        }
        return out;
    }

    private List<Finding> run(Function<BlockPos, String> where, List<BlockPos> from, List<BlockPos> inside) {
        LongArrayList starts = this.at(from);
        if (starts.isEmpty()) {
            starts = this.starts(true);
        }
        if (starts.isEmpty()) {
            starts = this.starts(false);
        }
        int[] count = new int[2];       // Ziele, davon erreicht
        List<Finding> out = this.walk(starts, where, count);
        if (count[0] > 0 && count[1] == 0 && !inside.isEmpty()) {
            LongArrayList within = this.at(inside);
            if (within.isEmpty()) {
                within = this.near(inside, 12);
            }
            if (!within.isEmpty()) {
                long k = within.getLong(0);
                BlockPos at = BlockPos.containing(this.cx(kx(k)), kh(k) / 16.0 + 0.01, this.cz(kz(k)));
                List<Finding> again = new ArrayList<>();
                again.add(new Finding(at, "kein Weg von außen hinein (" + count[0] + " Ziele: schwebend oder verborgen) – innen geprüft ab "
                        + where.apply(at)));
                again.addAll(this.walk(within, where, new int[2]));
                return again;
            }
        }
        return out;
    }

    /** Geht von {@code starts} aus los und prüft Ziele und Treppen; {@code count}: Zahl der Ziele und der erreichten. */
    private List<Finding> walk(LongArrayList starts, Function<BlockPos, String> where, int[] count) {
        List<Finding> out = new ArrayList<>();
        LongOpenHashSet used = null;        // Blöcke, in denen er mit den Füßen war (null: unbekannt, alles zählt)
        LongOpenHashSet walked = null;      // … ohne unter Dach zu springen
        if (!starts.isEmpty()) {
            List<BlockPos> jumpy = new ArrayList<>();      // Ziele, die man nur mit Springen erreicht
            LongOpenHashSet any = this.explore(starts, ALWAYS, null);
            LongOpenHashSet easy = this.explore(starts, OUTDOORS, null);
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.debug("[Begehbarkeit] {} Anfänge, {} Stellen erreicht ({} ohne Springen unter Dach)",
                    starts.size(), any.size(), easy.size());
            Long2ObjectOpenHashMap<double[]> anyColumns = columns(any);
            Long2ObjectOpenHashMap<double[]> easyColumns = columns(easy);
            for (BlockPos pos : BlockPos.betweenClosed(this.box.minX(), this.box.minY(), this.box.minZ(), this.box.maxX(), this.box.maxY(), this.box.maxZ())) {
                BlockState state = this.level.getBlockState(pos);
                if (!this.target(state, pos)) {
                    continue;
                }
                count[0]++;
                BlockPos at = pos.immutable();
                List<BlockPos> parts = new ArrayList<>(2);
                parts.add(at);
                if (state.getBlock() instanceof AbstractBedBlock) {
                    parts.add(at.relative(state.getValue(AbstractBedBlock.FACING).getOpposite()));
                }
                if (!this.reachable(anyColumns, parts)) {
                    BlockPos near = this.nearest(any, at);
                    out.add(new Finding(at, BuildAudit.name(state) + " nicht erreichbar bei " + where.apply(at)
                            + (near == null ? "" : " (am nächsten kommt man bei " + where.apply(near) + ")")));
                    continue;
                }
                count[1]++;
                if (!this.reachable(easyColumns, parts)) {
                    out.add(new Finding(at, BuildAudit.name(state) + " nur mit Springen erreichbar bei " + where.apply(at)));
                    jumpy.add(at);
                }
            }
            if (!jumpy.isEmpty()) {
                this.jumpSpots(easy, any, out, where, jumpy);
            }
            // für die Treppen: wohin er ganz ohne Springen kommt (auf Dächer, die man nur mit einem Sprung erreicht, nicht)
            used = this.blocks(this.explore(starts, NEVER, null));
            walked = this.blocks(easy);
        }
        this.stairs(out, where, used, walked);
        return out;
    }

    /** Die Blöcke, in denen er mit den Füßen war. */
    private LongOpenHashSet blocks(LongOpenHashSet seen) {
        LongOpenHashSet out = new LongOpenHashSet();
        for (long k : seen) {
            out.add(BlockPos.asLong(Mth.floor(this.cx(kx(k))), Mth.floor(kh(k) / 16.0 + 0.01), Mth.floor(this.cz(kz(k)))));
        }
        return out;
    }

    /** Die erreichte Stelle, die dem Block am nächsten liegt (der Block, in dem die Füße stehen), oder {@code null}. */
    private BlockPos nearest(LongOpenHashSet any, BlockPos target) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (long k : any) {
            double x = this.cx(kx(k));
            double f = kh(k) / 16.0;
            double z = this.cz(kz(k));
            double d = target.distToCenterSqr(x, f + 0.5, z);
            if (d < bestDistance) {
                bestDistance = d;
                best = BlockPos.containing(x, f + 0.01, z);
            }
        }
        return best;
    }

    /**
     * Wo man unter Dach springen muss, um weiter zu kommen: Sprünge von Stellen, die man ohne Springen erreicht, zu solchen,
     * die man nur mit Springen erreicht – die drei, die den Zielen am nächsten liegen, die man nur mit Springen erreicht
     * (dort fehlt wohl eine Stufe).
     */
    private void jumpSpots(LongOpenHashSet easy, LongOpenHashSet any, List<Finding> out, Function<BlockPos, String> where, List<BlockPos> goals) {
        java.util.Map<BlockPos, BlockPos> jumps = new java.util.HashMap<>();     // Ziel des Sprungs -> woher
        for (long k : easy) {
            int ix = kx(k);
            int iz = kz(k);
            double f = kh(k) / 16.0;
            double cx = this.cx(ix);
            double cz = this.cz(iz);
            if (!this.supported(cx, cz, f)) {
                continue;
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int jx = ix + dir.getStepX();
                int jz = iz + dir.getStepZ();
                if (jx < 0 || jz < 0 || jx >= this.cellsX || jz >= this.cellsZ) {
                    continue;
                }
                double j = this.jump(cx, cz, f, this.cx(jx), this.cz(jz));
                if (Double.isNaN(j)) {
                    continue;
                }
                long target = key(jx, jz, (int) Math.round(j * 16));
                if (!any.contains(target) || easy.contains(target)) {
                    continue;
                }
                jumps.putIfAbsent(BlockPos.containing(this.cx(jx), j - 0.5, this.cz(jz)), BlockPos.containing(cx, f - 0.5, cz));
            }
        }
        jumps.entrySet().stream()
                .sorted(java.util.Comparator.comparingDouble(e -> goals.stream().mapToDouble(g -> g.distSqr(e.getKey())).min().orElse(0.0)))
                .limit(3)
                .forEach(e -> out.add(new Finding(e.getKey(), "Sprung nötig auf " + BuildAudit.name(this.level.getBlockState(e.getKey())) + " bei "
                        + where.apply(e.getKey()) + " (von " + where.apply(e.getValue()) + ")")));
    }

    // =====================================================================================
    // Was der Spieler erreichen muss
    // =====================================================================================

    /** Truhen, Fässer, Öfen, Werkbänke, Lesepulte … (alles mit eigenem Fenster, außer Trichtern und Werfern) und Betten. */
    private boolean target(BlockState state, BlockPos pos) {
        if (state.isAir()) {
            return false;
        }
        if (state.getBlock() instanceof AbstractBedBlock) {
            return state.getValue(AbstractBedBlock.PART) == BedPart.HEAD;
        }
        if (state.getBlock() instanceof HopperBlock || state.getBlock() instanceof DispenserBlock || state.getBlock() instanceof CrafterBlock) {
            return false;
        }
        if (state.getMenuProvider(this.level, pos) == null) {
            return false;
        }
        // Truhen und Fässer nur, wenn etwas darin ist (oder Beute darin liegen wird): leere sind Zierrat (etwa ein Stapel
        // Fässer unter der Treppe)
        if (this.level.getBlockEntity(pos) instanceof net.minecraft.world.RandomizableContainer container
                && this.level.getBlockEntity(pos) instanceof net.minecraft.world.Container items
                && !(state.getBlock() instanceof net.minecraft.world.level.block.AbstractFurnaceBlock)
                && container.getLootTable() == null && items.isEmpty()) {
            return false;
        }
        // vergrabene Schätze will man ausgraben
        BlockState above = this.level.getBlockState(pos.above());
        return !(above.is(BlockTags.DIRT) || above.is(BlockTags.SAND) || above.is(Blocks.GRAVEL));
    }

    /** Sieht und greift der Spieler von einer erreichten Stelle aus einen der Blöcke? */
    private boolean reachable(Long2ObjectOpenHashMap<double[]> columns, List<BlockPos> parts) {
        for (BlockPos target : parts) {
            int cx0 = (int) Math.floor((target.getX() - 5 - this.minX) * 2.0);
            int cz0 = (int) Math.floor((target.getZ() - 5 - this.minZ) * 2.0);
            for (int ix = Math.max(0, cx0); ix <= Math.min(this.cellsX - 1, cx0 + 22); ix++) {
                for (int iz = Math.max(0, cz0); iz <= Math.min(this.cellsZ - 1, cz0 + 22); iz++) {
                    double[] heights = columns.get(column(ix, iz));
                    if (heights == null) {
                        continue;
                    }
                    for (double f : heights) {
                        Vec3 eye = new Vec3(this.cx(ix), f + EYE, this.cz(iz));
                        if (this.sees(eye, target)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /** Trifft ein Blick aus {@code eye} den Block innerhalb der Reichweite (Mitte, Oberseite oder eine der Seiten)? */
    private boolean sees(Vec3 eye, BlockPos target) {
        if (new AABB(target).distanceToSqr(eye) > REACH * REACH) {
            return false;
        }
        double x = target.getX() + 0.5;
        double y = target.getY() + 0.5;
        double z = target.getZ() + 0.5;
        Vec3[] points = {new Vec3(x, y, z), new Vec3(x, target.getY() + 0.9, z), new Vec3(x - 0.45, y, z), new Vec3(x + 0.45, y, z),
                new Vec3(x, y, z - 0.45), new Vec3(x, y, z + 0.45)};
        for (Vec3 point : points) {
            if (eye.distanceToSqr(point) > (REACH + 0.5) * (REACH + 0.5)) {
                continue;
            }
            // wie der Blick des Spielers (Umrisse der Blöcke), nur durch Türen, Tore und Falltüren hindurch, die er öffnet
            Boolean seen = net.minecraft.world.level.BlockGetter.traverseBlocks(eye, point, target, (t, pos) -> {
                if (pos.equals(t)) {
                    return Boolean.TRUE;
                }
                BlockState state = this.level.getBlockState(pos);
                if (state.isAir() || this.opens(state, pos)) {
                    return null;
                }
                return state.getShape(this.level, pos).clip(eye, point, pos) != null ? Boolean.FALSE : null;
            }, t -> Boolean.TRUE);
            if (seen) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Treppen
    // =====================================================================================

    /**
     * Jede gerade Treppe aus mindestens zwei Stufen (untere Hälfte, gleiche Richtung, jede einen Block höher und weiter):
     * Kann man vor der untersten Stufe stehen und oben hinter der letzten ankommen, muss man ohne Springen hinauf kommen.
     * Dächer (breiter als drei Stufen) und Treppen, die an keinem Ende einen Stand haben, sind Zierde.
     */
    private void stairs(List<Finding> out, Function<BlockPos, String> where, LongOpenHashSet used, LongOpenHashSet walked) {
        for (BlockPos p : BlockPos.betweenClosed(this.box.minX(), this.box.minY(), this.box.minZ(), this.box.maxX(), this.box.maxY(), this.box.maxZ())) {
            BlockState state = this.level.getBlockState(p);
            if (!step(state)) {
                continue;
            }
            Direction up = state.getValue(StairBlock.FACING);
            BlockPos first = p.immutable();
            if (this.sameStep(first.relative(up.getOpposite()).below(), up)) {
                continue;       // nicht die unterste Stufe
            }
            List<BlockPos> run = new ArrayList<>();
            for (BlockPos s = first; this.sameStep(s, up) && run.size() < 64; s = s.relative(up).above()) {
                run.add(s);
            }
            if (run.size() < 2 || this.width(first, up) > 3) {
                continue;
            }
            // wohin keiner ohne Springen kommt – weder vor die Treppe (oder gleich daneben: dort steht vielleicht etwas davor) noch
            // auf eine ihrer Stufen –, das ist ein Dach oder Zierrat
            if (used != null && !this.beside(used, first, up)
                    && run.stream().noneMatch(st -> used.contains(st.asLong()) || used.contains(st.above().asLong()))) {
                continue;
            }
            BlockPos last = run.get(run.size() - 1);
            BlockPos approach = first.relative(up.getOpposite());
            double low = first.getY();
            double high = last.getY() + 1;
            // oben hinaus: geradeaus oder zur Seite (eine Treppe an der Wand verlässt man oft seitlich; bei einer breiten
            // Treppe über die Stufen daneben)
            List<BlockPos> exits = new ArrayList<>(3);
            for (Direction d : new Direction[] {up, up.getClockWise(), up.getCounterClockWise()}) {
                BlockPos side = last.relative(d);
                for (int n = 0; d != up && n < 3 && this.sameStep(side, up); n++) {
                    // eine Stufe daneben auf gleicher Höhe: geht die Treppe dort weiter hinauf (eine Wendeltreppe aus zwei Bahnen)?
                    if (this.turn(side.relative(up).above())) {
                        exits.add(side.relative(up).above());
                    }
                    side = side.relative(d);
                }
                BlockPos e = side.above();
                if (!this.sameStep(e.below(), up) && (this.stand(e, high) == null || this.turn(e))) {
                    exits.add(e);
                }
            }
            String bottom = this.stand(approach, low);
            if (bottom == null) {
                if (exits.isEmpty()) {
                    String top = this.stand(last.relative(up).above(), high);
                    if (top != null && !top.isEmpty() && !this.ridge(last, up)) {
                        out.add(new Finding(last, "Treppe endet oben an " + top + " bei " + where.apply(last) + " (" + run.size() + " Stufen)"));
                    }
                } else if (!this.walks(approach, low, exits, high, run)) {
                    out.add(new Finding(first, "Treppe nicht begehbar bei " + where.apply(first) + " (" + run.size() + " Stufen, "
                            + this.why(run, up) + ")"));
                } else if (walked != null && !walked.contains(approach.asLong())) {
                    // vor der untersten Stufe ist zwar Platz, aber man kommt nicht hin (ringsum verstellt): nur mit einem Sprung
                    // auf die Stufe
                    out.add(new Finding(first, "Treppe nur mit Springen zu betreten bei " + where.apply(first) + " (" + run.size()
                            + " Stufen, vor der untersten Stufe " + where.apply(approach) + ")"));
                }
            } else if (!bottom.isEmpty() && !exits.isEmpty() && !this.turn(approach) && !this.turnInto(first, up)) {
                // (eine Stufe auf gleicher Höhe davor: eine Dachfläche oder ein Kegeldach, keine Treppe; eine Stufe tiefer
                // daneben: eine Wendeltreppe, man kommt von der Seite)
                out.add(new Finding(first, "Treppe unten zugestellt von " + bottom + " bei " + where.apply(first) + " (" + run.size() + " Stufen)"));
            }
        }
    }

    /**
     * War er mit den Füßen vor der untersten Stufe {@code first} oder gleich daneben – neben dem Platz davor (steht dort etwas,
     * ein Fass etwa, kommt er von der Seite) oder neben der Stufe selbst? (Nicht aber hinter dem Platz davor: Ist dort eine
     * Mauer, steht er auf der anderen Seite, in einem anderen Raum – und die „Treppe“ ist die Traufe eines Dachs.)
     */
    private boolean beside(LongOpenHashSet used, BlockPos first, Direction up) {
        BlockPos approach = first.relative(up.getOpposite());
        for (BlockPos p : new BlockPos[] {approach, approach.relative(up.getClockWise()), approach.relative(up.getCounterClockWise()),
                first.relative(up.getClockWise()), first.relative(up.getCounterClockWise())}) {
            if (used.contains(p.asLong())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Steht die Stufe frei wie ein Grat (zu beiden Seiten nichts, auch darunter nicht)? So sehen Stufen als Zier aus – auf
     * einem Bogen, einem Giebel –, nicht Treppen, die man gehen soll.
     */
    private boolean ridge(BlockPos step, Direction up) {
        for (Direction d : new Direction[] {up.getClockWise(), up.getCounterClockWise()}) {
            BlockPos side = step.relative(d);
            if (this.boxes(side.getX(), side.getY(), side.getZ()).length > 0 || this.boxes(side.getX(), side.getY() - 1, side.getZ()).length > 0) {
                return false;
            }
        }
        return true;
    }

    /** Kommt man von der Seite auf die unterste Stufe – von einer Stufe gleich daneben, eine tiefer (eine Wendeltreppe)? */
    private boolean turnInto(BlockPos first, Direction up) {
        for (Direction d : new Direction[] {up.getClockWise(), up.getCounterClockWise()}) {
            if (this.turn(first.relative(d).below())) {
                return true;
            }
        }
        return false;
    }

    /** Geht die Treppe hier gewendelt weiter (eine Stufe in eine andere Richtung, etwa in einer Wendeltreppe)? */
    private boolean turn(BlockPos pos) {
        BlockState state = this.level.getBlockState(pos);
        return state.getBlock() instanceof StairBlock && state.getValue(StairBlock.HALF) == Half.BOTTOM;
    }

    private static boolean step(BlockState state) {
        return state.getBlock() instanceof StairBlock && state.getValue(StairBlock.HALF) == Half.BOTTOM
                && state.getValue(StairBlock.SHAPE) == StairsShape.STRAIGHT;
    }

    private boolean sameStep(BlockPos pos, Direction up) {
        BlockState state = this.level.getBlockState(pos);
        return step(state) && state.getValue(StairBlock.FACING) == up;
    }

    /** Wie viele gleiche Stufen nebeneinander liegen (ein Dach ist breit). */
    private int width(BlockPos first, Direction up) {
        int n = 1;
        for (Direction side : new Direction[] {up.getClockWise(), up.getCounterClockWise()}) {
            for (BlockPos s = first.relative(side); this.sameStep(s, up) && n < 8; s = s.relative(side)) {
                n++;
            }
        }
        return n;
    }

    /**
     * Kann man im Block {@code pos} mit den Füßen auf Höhe {@code feet} stehen? {@code null}: ja; sonst der Block, der im Weg
     * steht ("" – es fehlt nur der Boden: dort ist keine Treppe gemeint).
     */
    private String stand(BlockPos pos, double feet) {
        // in der Mitte des Blocks (näher zur Stufe stieße er schon an ihre untere Hälfte); ein Boden bis eine halbe Stufe
        // höher zählt (eine Stufe auf eine Stufe: darauf steigt er von selbst)
        double cx = pos.getX() + 0.5;
        double cz = pos.getZ() + 0.5;
        double floor = this.floor(cx, cz, feet + STEP - EPS, 1.5 + STEP);
        if (Double.isNaN(floor) || floor < feet - 0.2) {
            BlockState s = this.blocker(cx - W, feet, cz - W, cx + W, feet + H, cz + W);
            return s == null ? "" : BuildAudit.name(s);
        }
        BlockState s = this.blocker(cx - W, floor, cz - W, cx + W, floor + H, cz + W);
        return s == null ? null : BuildAudit.name(s);
    }

    /** Ohne Springen von vor der untersten Stufe zu einem der Ausgänge oben? (Suche nur in der Nähe der Treppe.) */
    private boolean walks(BlockPos approach, double low, List<BlockPos> exits, double high, List<BlockPos> run) {
        LongArrayList starts = new LongArrayList();
        for (int dx = 0; dx <= 2; dx++) {
            for (int dz = 0; dz <= 2; dz++) {
                int ix = (approach.getX() - this.minX) * 2 + dx;
                int iz = (approach.getZ() - this.minZ) * 2 + dz;
                double f = this.floor(this.cx(ix), this.cz(iz), low + 0.1, 1.5);
                if (!Double.isNaN(f) && this.free(this.cx(ix) - W, f, this.cz(iz) - W, this.cx(ix) + W, f + H, this.cz(iz) + W)) {
                    starts.add(key(ix, iz, (int) Math.round(f * 16)));
                }
            }
        }
        BoundingBox near = BoundingBox.encapsulatingPositions(run).orElseThrow().inflatedBy(3);
        LongOpenHashSet seen = this.explore(starts, NEVER, near);
        for (long k : seen) {
            int ix = kx(k);
            int iz = kz(k);
            double f = kh(k) / 16.0;
            if (f >= high - 0.2) {
                int bx = Math.floorDiv(ix, 2) + this.minX;
                int bz = Math.floorDiv(iz, 2) + this.minZ;
                for (BlockPos e : exits) {
                    if (e.getX() == bx && e.getZ() == bz) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Warum man die Treppe nicht hinauf kommt: der erste Block über einer Stufe, an den man mit dem Kopf stößt. */
    private String why(List<BlockPos> run, Direction up) {
        for (int i = 0; i < run.size(); i++) {
            BlockPos s = run.get(i);
            // mitten auf der Stufe (auf ihrer hohen Hälfte) und auf der Grenze zur nächsten (auf deren niedriger)
            double[][] spots = {{0.0, 1.0}, {0.5, i + 1 < run.size() ? 1.5 : 1.0}};
            for (double[] spot : spots) {
                double cx = s.getX() + 0.5 + up.getStepX() * spot[0];
                double cz = s.getZ() + 0.5 + up.getStepZ() * spot[0];
                double feet = s.getY() + spot[1];
                BlockState b = this.blocker(cx - W, feet, cz - W, cx + W, feet + H, cz + W);
                if (b != null) {
                    return "Kopf stößt über Stufe " + (i + 1) + " an " + BuildAudit.name(b);
                }
            }
        }
        return "kein Durchgang";
    }

    // =====================================================================================
    // Der Weg des Spielers
    // =====================================================================================

    /**
     * Die nächste Stelle zum Stehen rings um die Blöcke {@code from} (auf gleicher Höhe, höchstens {@code radius} Blöcke
     * entfernt) – etwa wenn mitten im Bauwerk eine Esse oder ein Brunnen steht.
     */
    private LongArrayList near(List<BlockPos> from, int radius) {
        for (int r = 1; r <= radius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    List<BlockPos> ring = new ArrayList<>(from.size());
                    for (BlockPos p : from) {
                        ring.add(p.offset(dx, 0, dz));
                    }
                    LongArrayList found = this.at(ring);
                    if (!found.isEmpty()) {
                        return found;
                    }
                }
            }
        }
        return new LongArrayList();
    }

    /** Die Stellen in den Blöcken {@code from} (Mitte, Höhe des Bodens darin), an denen er stehen kann. */
    private LongArrayList at(List<BlockPos> from) {
        LongArrayList out = new LongArrayList();
        for (BlockPos p : from) {
            int ix = (p.getX() - this.minX) * 2 + 1;
            int iz = (p.getZ() - this.minZ) * 2 + 1;
            if (ix < 0 || iz < 0 || ix >= this.cellsX || iz >= this.cellsZ) {
                continue;
            }
            double f = this.floor(this.cx(ix), this.cz(iz), p.getY() + 0.99, 1.5);
            if (!Double.isNaN(f) && this.free(this.cx(ix) - W, f, this.cz(iz) - W, this.cx(ix) + W, f + H, this.cz(iz) + W)) {
                out.add(key(ix, iz, (int) Math.round(f * 16)));
            }
        }
        return out;
    }

    /**
     * Wo er beginnt: auf jeder Standfläche im Rand rings um das Bauwerk ({@code ring}), sonst (schwebende Bauwerke) auf den
     * obersten Flächen darin.
     */
    private LongArrayList starts(boolean ring) {
        LongArrayList out = new LongArrayList();
        for (int ix = 0; ix < this.cellsX; ix++) {
            for (int iz = 0; iz < this.cellsZ; iz++) {
                double cx = this.cx(ix);
                double cz = this.cz(iz);
                boolean inside = cx > this.box.minX() - 0.5 && cx < this.box.maxX() + 1.5 && cz > this.box.minZ() - 0.5 && cz < this.box.maxZ() + 1.5;
                if (inside == ring) {
                    continue;
                }
                double top = this.maxY;
                while (top > this.minY) {
                    double f = this.floor(cx, cz, top, top - this.minY);
                    if (Double.isNaN(f)) {
                        break;
                    }
                    if (this.free(cx - W, f, cz - W, cx + W, f + H, cz + W)) {
                        out.add(key(ix, iz, (int) Math.round(f * 16)));
                        if (!ring) {
                            break;      // nur die oberste Fläche
                        }
                    }
                    top = f - 0.5;
                }
            }
        }
        return out;
    }

    /**
     * Alle Stellen, die er von {@code starts} aus erreicht ({@code limit}: nur in diesem Raum). {@code jumps}: ob er springt –
     * immer, nur draußen (über Stufen im Gelände, nicht unter einem gebauten Dach: dort erwartet man Treppen) oder nie.
     */
    private LongOpenHashSet explore(LongArrayList starts, int jumps, BoundingBox limit) {
        LongOpenHashSet seen = new LongOpenHashSet(starts);
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        for (long s : starts) {
            queue.enqueue(s);
        }
        while (!queue.isEmpty() && seen.size() < LIMIT) {
            long k = queue.dequeueLong();
            int ix = kx(k);
            int iz = kz(k);
            double f = kh(k) / 16.0;
            double cx = this.cx(ix);
            double cz = this.cz(iz);
            boolean supported = this.supported(cx, cz, f);
            boolean held = this.held(cx, cz, f);
            // klettern und schwimmen: hinauf, hinab
            if ((held || supported && this.held(cx, cz, f + 0.5)) && this.free(cx - W, f, cz - W, cx + W, f + 0.5 + H, cz + W)) {
                this.visit(seen, queue, ix, iz, f + 0.5, limit);
            }
            if (held) {
                double down = f - 0.5;
                if (this.held(cx, cz, down) || this.supported(cx, cz, down)) {
                    if (this.free(cx - W, down, cz - W, cx + W, f + H, cz + W)) {
                        this.visit(seen, queue, ix, iz, down, limit);
                    }
                } else {
                    double g = this.floor(cx, cz, down, SCAN);
                    if (!Double.isNaN(g) && this.free(cx - W, g, cz - W, cx + W, f + H, cz + W)) {
                        this.visit(seen, queue, ix, iz, g, limit);
                    }
                }
            }
            // an eine Leiter springen, die einen Block über dem Boden beginnt
            if (supported && !held && this.held(cx, cz, f + 1.0) && this.free(cx - W, f, cz - W, cx + W, f + 1.0 + H, cz + W)
                    && this.jumps(jumps, cx, cz, f, cx, cz, f + 1.0)) {
                this.visit(seen, queue, ix, iz, f + 1.0, limit);
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int jx = ix + dir.getStepX();
                int jz = iz + dir.getStepZ();
                if (jx < 0 || jz < 0 || jx >= this.cellsX || jz >= this.cellsZ) {
                    continue;
                }
                double nx = this.cx(jx);
                double nz = this.cz(jz);
                double ux0 = Math.min(cx, nx) - W;
                double ux1 = Math.max(cx, nx) + W;
                double uz0 = Math.min(cz, nz) - W;
                double uz1 = Math.max(cz, nz) + W;
                boolean moved = false;
                // gehen, hinaufsteigen, hinabfallen
                double g = this.floor(nx, nz, f + STEP, SCAN);
                if (!Double.isNaN(g)) {
                    if (g > f + EPS) {
                        if (this.free(ux0, g, uz0, ux1, g + H, uz1)) {
                            this.visit(seen, queue, jx, jz, g, limit);
                            moved = true;
                        }
                    } else if (this.free(ux0, f, uz0, ux1, f + H, uz1) && this.free(nx - W, g, nz - W, nx + W, f + H, nz + W)) {
                        this.visit(seen, queue, jx, jz, g, limit);
                        moved = true;
                    }
                }
                // schwimmen, an die Leiter
                if (this.held(nx, nz, f) && this.free(ux0, f, uz0, ux1, f + H, uz1)) {
                    this.visit(seen, queue, jx, jz, f, limit);
                    moved = true;
                }
                // springen
                if (!moved && supported) {
                    double j = this.jump(cx, cz, f, nx, nz);
                    if (!Double.isNaN(j) && this.jumps(jumps, cx, cz, f, nx, nz, j)) {
                        this.visit(seen, queue, jx, jz, j, limit);
                    }
                }
            }
        }
        return seen;
    }

    private void visit(LongOpenHashSet seen, LongArrayFIFOQueue queue, int ix, int iz, double f, BoundingBox limit) {
        if (f < this.minY - 1 || f > this.maxY + 1) {
            return;
        }
        if (limit != null && !limit.isInside(Math.floorDiv(ix, 2) + this.minX, Mth.floor(f), Math.floorDiv(iz, 2) + this.minZ)) {
            return;
        }
        long k = key(ix, iz, (int) Math.round(f * 16));
        if (seen.add(k)) {
            queue.enqueue(k);
        }
    }

    /** Wohin er von (cx, f, cz) zur Nachbarstelle (nx, nz) hinaufspringt (mehr als eine Stufe hoch), sonst {@code NaN}. */
    private double jump(double cx, double cz, double f, double nx, double nz) {
        double j = this.floor(nx, nz, f + JUMP, JUMP - STEP);
        if (Double.isNaN(j) || j <= f + STEP - EPS || !this.free(cx - W, f, cz - W, cx + W, j + H, cz + W)
                || !this.free(Math.min(cx, nx) - W, j, Math.min(cz, nz) - W, Math.max(cx, nx) + W, j + H, Math.max(cz, nz) + W)) {
            return Double.NaN;
        }
        return j;
    }

    private boolean jumps(int mode, double cx, double cz, double f, double nx, double nz, double g) {
        return mode == ALWAYS || mode == OUTDOORS && !this.indoors(cx, cz, f) && !this.indoors(nx, nz, g);
    }

    /** Unter einem gebauten Dach (nicht unter Laub oder Fels) im Bauwerk: hier sollte man nicht springen müssen. */
    private boolean indoors(double cx, double cz, double f) {
        int x = Mth.floor(cx);
        int z = Mth.floor(cz);
        if (!this.box.isInside(x, Mth.floor(f), z)) {
            return false;
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = Mth.floor(f + H); y <= Mth.floor(f + H) + 6; y++) {
            BlockState s = this.level.getBlockState(p.set(x, y, z));
            if (s.isAir() || s.getCollisionShape(this.level, p).isEmpty()) {
                continue;
            }
            return !(s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(ModTags.Blocks.ARCHITECT_TERRAIN));
        }
        return false;
    }

    // =====================================================================================
    // Hilfen: Körper, Boden, Halt
    // =====================================================================================

    /**
     * Die Stellen liegen auf Blockmitten und Blockgrenzen: in der Mitte passt er (0,6 breit) durch eine Tür, auf der Grenze
     * zur nächsten Stufe steht er schon auf deren unterer Hälfte.
     */
    private double cx(int ix) {
        return this.minX + ix * 0.5;
    }

    private double cz(int iz) {
        return this.minZ + iz * 0.5;
    }

    private static long key(int ix, int iz, int h16) {
        return ((long) ix << 42) | ((long) iz << 21) | (h16 + 0x100000L);
    }

    private static int kx(long k) {
        return (int) (k >>> 42);
    }

    private static int kz(long k) {
        return (int) ((k >>> 21) & 0x1FFFFF);
    }

    private static int kh(long k) {
        return (int) (k & 0x1FFFFF) - 0x100000;
    }

    private static long column(int ix, int iz) {
        return ((long) ix << 32) | (iz & 0xFFFFFFFFL);
    }

    /** Die erreichten Höhen je Säule (für die Frage, wovon aus man einen Block greift). */
    private static Long2ObjectOpenHashMap<double[]> columns(LongOpenHashSet seen) {
        Long2ObjectOpenHashMap<it.unimi.dsi.fastutil.doubles.DoubleArrayList> lists = new Long2ObjectOpenHashMap<>();
        for (long k : seen) {
            lists.computeIfAbsent(column(kx(k), kz(k)), c -> new it.unimi.dsi.fastutil.doubles.DoubleArrayList()).add(kh(k) / 16.0);
        }
        Long2ObjectOpenHashMap<double[]> out = new Long2ObjectOpenHashMap<>(lists.size());
        lists.long2ObjectEntrySet().fastForEach(e -> out.put(e.getLongKey(), e.getValue().toDoubleArray()));
        return out;
    }

    /** Die Kollision eines Blocks (Türen, Tore und Falltüren öffnet er; Lava, Feuer und Kakteen sind für ihn Wände). */
    private AABB[] boxes(int x, int y, int z) {
        long k = BlockPos.asLong(x, y, z);
        AABB[] cached = this.shapes.get(k);
        if (cached != null) {
            return cached;
        }
        BlockPos pos = new BlockPos(x, y, z);
        BlockState state = this.level.getBlockState(pos);
        AABB[] result;
        if (this.level.getFluidState(pos).is(FluidTags.LAVA) || state.getBlock() instanceof BaseFireBlock || state.getBlock() instanceof CactusBlock
                || state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT)) {
            result = new AABB[] {new AABB(x, y, z, x + 1, y + 1, z + 1)};
            this.hazards.add(k);
        } else if (this.opens(state, pos) || state.is(BlockTags.WOOL_CARPETS) && this.opens(this.level.getBlockState(pos.below()), pos.below())) {
            // (ein Fell über einer Falltür: wer es hebt, findet sie)
            result = NONE;
        } else {
            VoxelShape shape = this.secretShape(state, pos);
            if (shape == null) {
                shape = state.getCollisionShape(this.level, pos, CollisionContext.empty());
            }
            if (shape.isEmpty()) {
                result = NONE;
            } else {
                List<AABB> list = shape.toAabbs();
                result = new AABB[list.size()];
                for (int i = 0; i < result.length; i++) {
                    result[i] = list.get(i).move(x, y, z);
                }
            }
        }
        this.shapes.put(k, result);
        return result;
    }

    /**
     * Die Gestalt eines geheimen Mechanismus, wie sie nach dem Schalterzug ist (oder {@code null}, wenn hier keiner wirkt): ein
     * Geheimstein oder ein drehendes Regal steht offen; vor einem Stufenstein ist eine Stufe herausgefahren.
     */
    private @org.jspecify.annotations.Nullable VoxelShape secretShape(BlockState state, BlockPos pos) {
        if (this.secrets.isEmpty()) {
            return null;
        }
        if (this.secrets.contains(pos.asLong()) && state.getBlock() instanceof io.github.sirschrolli.kingdomsatwar.block.secret.SecretMechanism
                && state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)) {
            return state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN, true)
                    .getCollisionShape(this.level, pos, CollisionContext.empty());
        }
        if (!state.canBeReplaced()) {
            return null;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos stone = pos.relative(side);
            BlockState there = this.level.getBlockState(stone);
            if (this.secrets.contains(stone.asLong()) && there.getBlock() instanceof io.github.sirschrolli.kingdomsatwar.block.secret.StepStoneBlock
                    && there.getValue(io.github.sirschrolli.kingdomsatwar.block.secret.StepStoneBlock.FACING) == side.getOpposite()) {
                Direction facing = side.getOpposite();
                return io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_STEP.get().defaultBlockState()
                        .setValue(StairBlock.FACING, io.github.sirschrolli.kingdomsatwar.block.secret.StepStoneBlock.climb(this.level, stone, facing))
                        .setValue(StairBlock.HALF, Half.BOTTOM).getCollisionShape(this.level, pos, CollisionContext.empty());
            }
        }
        return null;
    }

    private boolean opens(BlockState state, BlockPos pos) {
        if (state.getBlock() instanceof FenceGateBlock) {
            return true;
        }
        boolean door = state.getBlock() instanceof DoorBlock;
        if (!door && !(state.getBlock() instanceof TrapDoorBlock)) {
            return false;
        }
        boolean iron = door ? !DoorBlock.isWoodenDoor(state) : state.is(Blocks.IRON_TRAPDOOR);
        if (!iron) {
            return true;
        }
        // eiserne nur mit Knopf, Hebel oder Druckplatte daneben
        for (BlockPos n : BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 2, 2))) {
            BlockState s = this.level.getBlockState(n);
            if (s.getBlock() instanceof ButtonBlock || s.getBlock() instanceof LeverBlock || s.getBlock() instanceof BasePressurePlateBlock) {
                return true;
            }
        }
        return false;
    }

    /** Ist der Raum frei (keine Kollision, keine Lava)? */
    private boolean free(double x0, double y0, double z0, double x1, double y1, double z1) {
        return this.blocker(x0, y0, z0, x1, y1, z1) == null;
    }

    /** Der erste Block, der den Raum versperrt (oder {@code null}). */
    private BlockState blocker(double x0, double y0, double z0, double x1, double y1, double z1) {
        x0 += EPS;
        y0 += EPS;
        z0 += EPS;
        x1 -= EPS;
        y1 -= EPS;
        z1 -= EPS;
        int bx1 = Mth.floor(x1);
        int by1 = Mth.floor(y1);
        int bz1 = Mth.floor(z1);
        for (int x = Mth.floor(x0); x <= bx1; x++) {
            for (int y = Mth.floor(y0) - 1; y <= by1; y++) {       // auch darunter: Zäune und Mauern ragen höher als ein Block
                for (int z = Mth.floor(z0); z <= bz1; z++) {
                    for (AABB b : this.boxes(x, y, z)) {
                        if (b.maxX > x0 && b.minX < x1 && b.maxY > y0 && b.minY < y1 && b.maxZ > z0 && b.minZ < z1) {
                            return this.level.getBlockState(new BlockPos(x, y, z));
                        }
                    }
                }
            }
        }
        return null;
    }

    /**
     * Die höchste Fläche unter den Füßen (Mitte {@code cx, cz}), höchstens auf {@code top} und nicht tiefer als
     * {@code top - depth}; {@code NaN}, wenn es keine gibt oder sie Lava, Feuer oder ein Kaktus ist.
     */
    private double floor(double cx, double cz, double top, double depth) {
        double x0 = cx - W + EPS;
        double x1 = cx + W - EPS;
        double z0 = cz - W + EPS;
        double z1 = cz + W - EPS;
        int bx0 = Mth.floor(x0);
        int bx1 = Mth.floor(x1);
        int bz0 = Mth.floor(z0);
        int bz1 = Mth.floor(z1);
        double bottom = top - depth;
        double best = Double.NaN;
        boolean bad = false;
        for (int y = Mth.floor(top + EPS); y >= Mth.floor(bottom) - 1 && y >= this.level.getMinY(); y--) {
            if (!Double.isNaN(best) && best >= y + 1.5) {
                break;      // was weiter unten liegt, reicht nicht höher
            }
            for (int x = bx0; x <= bx1; x++) {
                for (int z = bz0; z <= bz1; z++) {
                    for (AABB b : this.boxes(x, y, z)) {
                        if (b.maxX > x0 && b.minX < x1 && b.maxZ > z0 && b.minZ < z1 && b.maxY <= top + EPS && b.maxY >= bottom - EPS
                                && (Double.isNaN(best) || b.maxY > best + EPS)) {
                            best = b.maxY;
                            bad = this.hazards.contains(BlockPos.asLong(x, y, z));
                        }
                    }
                }
            }
        }
        return bad ? Double.NaN : best;
    }

    private boolean supported(double cx, double cz, double f) {
        double g = this.floor(cx, cz, f + 0.01, 0.08);
        return !Double.isNaN(g);
    }

    /** Hält ihn hier etwas ohne Boden – eine Leiter, Ranke, Gerüst oder Wasser? */
    private boolean held(double cx, double cz, double f) {
        BlockPos feet = BlockPos.containing(cx, f + 0.01, cz);
        BlockState s = this.level.getBlockState(feet);
        return s.is(BlockTags.CLIMBABLE) || this.level.getFluidState(feet).is(FluidTags.WATER)
                || this.level.getFluidState(feet.above()).is(FluidTags.WATER);
    }
}
