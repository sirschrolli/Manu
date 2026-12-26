package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.economy.town.VillagePlans;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Plant ein Dorf, bevor ein einziger Block gesetzt wird: den Dorfplatz an der flachsten Stelle, die Wege nach dem Grundriss
 * ({@link VillageLayout}), wobei sie sich ihren Lauf durch das Gelände suchen ({@link VillageRoad}), und an den Wegen die Gebäude – vorn das
 * Gasthaus, die Schmiede, die Bäckerei und die Kapelle, weiter außen, wovon das Dorf lebt ({@link VillageTrade}), an den Dorfeingängen Tore
 * und Wachtürme. Alle Höhen stammen aus dem Geländegenerator; so passen die Teile zusammen, egal in welcher Reihenfolge die Chunks entstehen.
 *
 * <p>Seit 1.0 Beta 17 sieht sich der Planer erst um: Liegt Wasser in der Nähe, wird es gern ein Uferdorf, an einem Hang ein Hangdorf; passt
 * ein Grundriss nicht ins Land, versucht er den nächsten.
 */
final class VillagePlanner {
    static final int ROAD_HALF = 1;
    /** Abstand der Hausfront von der Wegmitte (dazwischen liegt der Zugang zur Tür). */
    static final int FRONT = ROAD_HALF + 2;
    /** So lang ist der Feldweg, in dem ein Weg hinter dem Dorfeingang ausläuft. */
    private static final int TRACK = 7;

    /** Nur für die Entwicklung: erfährt, warum ein Ort abgelehnt wurde – und auf Wunsch den Plan von oben. */
    static java.util.function.@Nullable Consumer<String> debug;
    static boolean debugMaps = true;

    private final VillageStyle style;
    private final VillageGround terrain;
    /** Vorgegebener Grundriss (Tests, Vorführungen) oder {@code null}: nach Zufall, Bauweise und Gelände. */
    private final @Nullable VillageLayout forced;
    private final long seed;
    private final int variant;
    private final String name;
    private final boolean stilt;
    /** Ein Vampirdorf (seit 2.1): dunkle Spielart, Bewohner der Nacht, Friedhöfe statt Felder. */
    private final boolean night;
    private final VillageTone tone;
    private BlockPos center = BlockPos.ZERO;
    private Survey survey = new Survey(null, 0, null, false, false);

    // was jeder Versuch neu anlegt
    private RandomSource random;
    private VillageLayout layout = VillageLayout.HAUFENDORF;
    private VillageTrade trade = VillageTrade.FARMERS;
    /** Platz bzw. Dorfwiese samt Rand (für Abstände, Laternen und die Karte). */
    private BoundingBox plaza = new BoundingBox(0, 0, 0, 0, 0, 0);
    private int radius;
    /** Angerdorf: Richtung, in der sich der Anger erstreckt, und seine halbe Länge. */
    private Direction axis = Direction.NORTH;
    private int halfLength;
    /** Marktflecken: halbe Seitenlänge der Stadtmauer (0: keine). */
    private int wall;
    private final List<KingdomVillagePiece> pieces = new ArrayList<>();
    /** Mauern und Stege: Sie entstehen nach den Wegen und vor den Häusern. */
    private final List<KingdomVillagePiece> works = new ArrayList<>();
    private final List<BoundingBox> taken = new ArrayList<>();
    private final List<BoundingBox> roadAreas = new ArrayList<>();
    /** Grundflächen der Gebäude (für die Laternen). */
    private final List<BoundingBox> lots = new ArrayList<>();
    /** Die gesetzten Gebäude: Mitte der Vorderseite, Blickrichtung, Tiefe, Art und Fußboden (für Felder dahinter). */
    private final List<Lot> placedLots = new ArrayList<>();
    private final List<VillageRoad> roads = new ArrayList<>();
    /** Wie oft jeder Entwurf schon steht: Der nächste Nachbar soll ein anderes Haus haben. */
    private final Map<String, Integer> uses = new HashMap<>();
    private int placed;
    /** Solange gesetzt, bleibt das äußere Stück der Hauptwege dem Dorfrand vorbehalten. */
    private boolean reserveOutskirts;
    /** Wie weit ein Haus in den Hang schneiden bzw. auf dem Sockel stehen darf; erst streng, dann großzügig. */
    private int cut = 2;
    private int fill = 2;

    private record Lot(BlockPos front, Direction facing, int depth, VillageBuilding kind, int floor) {}

    /** Was der Planer vom Land weiß: das nächste Ufer, wohin es bergauf geht, ob es hügelig ist und ob hier Wald steht. */
    private record Survey(@Nullable Direction shore, int shoreDistance, @Nullable Direction uphill, boolean hills, boolean wood) {}

    /** Ein Haus, für das ein Bauplatz gesucht wird: von Hand gebaut ({@code plan} leer) oder ein gezeichneter Entwurf. */
    private record House(VillageBuilding kind, KingdomVillagePiece.Look look, int width, int depth, int door) {}

    private VillagePlanner(VillageStyle style, VillageGround terrain, long seed, @Nullable VillageLayout forced, boolean night) {
        this.style = style;
        this.terrain = terrain;
        this.forced = forced;
        this.seed = seed;
        this.random = RandomSource.create(seed);
        int variant = this.random.nextInt(3);
        this.night = night;
        this.variant = night ? VillageStyle.NIGHT + variant : variant;
        this.name = night ? io.github.sirschrolli.kingdomsatwar.vampire.VampireNames.village(this.random) : TownNames.town(this.random);
        this.stilt = style == VillageStyle.STILT;
        this.tone = VillageTone.pick(style, night, RandomSource.create(seed ^ 0x544F4E45L));
    }

    static List<KingdomVillagePiece> plan(VillageStyle style, int cx, int cz, long seed, VillageGround terrain) {
        return plan(style, cx, cz, seed, terrain, null);
    }

    /** Plant ein Dorf; {@code layout}: vorgegebener Grundriss (sonst nach Zufall, Bauweise und Gelände). Leer, wenn der Ort nicht taugt. */
    static List<KingdomVillagePiece> plan(VillageStyle style, int cx, int cz, long seed, VillageGround terrain, @Nullable VillageLayout layout) {
        return plan(style, cx, cz, seed, terrain, layout, false);
    }

    /** Wie {@link #plan(VillageStyle, int, int, long, VillageGround, VillageLayout)}; {@code night}: ein Vampirdorf (seit 2.1). */
    static List<KingdomVillagePiece> plan(VillageStyle style, int cx, int cz, long seed, VillageGround terrain, @Nullable VillageLayout layout,
            boolean night) {
        return new VillagePlanner(style, terrain, seed, layout, night).run(cx, cz);
    }

    private static List<KingdomVillagePiece> reject(String reason) {
        if (debug != null) {
            debug.accept(reason);
        }
        return List.of();
    }

    // =====================================================================================
    // Ablauf
    // =====================================================================================

    private List<KingdomVillagePiece> run(int cx, int cz) {
        if (!this.terrain.buildable(cx, cz)) {
            return reject("biome");
        }
        if (!this.stilt && this.terrain.water(cx, cz)) {
            return reject("water");
        }
        // Platz: Median der Höhen ringsum; zu steile Orte meiden
        List<Integer> heights = new ArrayList<>();
        int wet = 0;
        for (int dx = -8; dx <= 8; dx += 4) {
            for (int dz = -8; dz <= 8; dz += 4) {
                heights.add(this.level(cx + dx, cz + dz));
                if (this.terrain.water(cx + dx, cz + dz)) {
                    wet++;
                }
            }
        }
        Collections.sort(heights);
        int floor = heights.get(heights.size() / 2);
        int spread = heights.get(heights.size() - 1) - heights.get(0);
        if (spread > (this.stilt ? 5 : 7)) {
            return reject("steep");
        }
        int sea = this.terrain.seaLevel();
        if (!this.stilt && (floor < sea || wet > 2)) {
            return reject("low");
        }
        if (this.stilt) {
            if (wet > 18 || this.terrain.waterDepth(cx, cz) > 3) {
                return reject("deep");
            }
            // Pfahlbauten stehen zwei Blöcke über Wasser und Schlamm: man sieht die Pfähle
            floor = Math.max(floor, sea) + 2;
        }
        this.center = new BlockPos(cx, floor, cz);
        this.survey = this.survey(cx, cz);
        // der Grundriss: erst der gewünschte bzw. gewürfelte, und wenn er nicht ins Gelände passt, der nächste
        RandomSource shape = RandomSource.create(this.seed ^ 0x4C41594F55544CL);
        List<VillageLayout> order = new ArrayList<>(VillageLayout.order(this.style, this.night, this.survey.shore() != null,
                this.survey.uphill() != null, shape));
        if (this.forced != null && this.forced.suits(this.style, this.night)) {
            order.remove(this.forced);
            order.addFirst(this.forced);
            order.addFirst(this.forced);
        }
        // im Moor gibt es nur drei Grundrisse: Passt keiner, bekommt jeder eine zweite Gelegenheit (mit anderen Wegen)
        while (!order.isEmpty() && order.size() < 5) {
            order.addAll(List.copyOf(order));
        }
        String reason = "roads";
        for (int attempt = 0; attempt < Math.min(5, order.size()); attempt++) {
            this.reset(attempt);
            if (!this.planLayout(order.get(attempt), floor, shape)) {
                continue;
            }
            this.trade = VillageTrade.pick(this.style, this.layout, this.night, this.survey.wood(), this.survey.hills(), shape);
            this.planBuildings();
            if (this.placed < fewest(this.layout)) {
                reason = "few";
                continue;
            }
            if (this.essentials().stream().anyMatch(kind -> this.placedLots.stream().noneMatch(lot -> lot.kind() == kind))) {
                reason = "core";
                continue;
            }
            return this.finish();
        }
        return reject(reason + ":" + this.placed);
    }

    /** Ohne diese Häuser ist es kein Dorf: Gasthaus, Schmiede und – außer unter Vampiren und in einem Weiler – das Söldnerhaus. */
    private List<VillageBuilding> essentials() {
        return this.night || this.layout == VillageLayout.WEILER ? List.of(VillageBuilding.TAVERN, VillageBuilding.SMITHY)
                : List.of(VillageBuilding.TAVERN, VillageBuilding.SMITHY, VillageBuilding.MERCENARY_HALL);
    }

    /** Weniger Gebäude machen kein Dorf (ein Weiler darf klein sein, ein Marktflecken nicht). */
    private static int fewest(VillageLayout layout) {
        return switch (layout) {
            case WEILER -> 5;
            case MARKTFLECKEN -> 13;
            default -> 9;
        };
    }

    private void reset(int attempt) {
        this.random = RandomSource.create(this.seed ^ 0x504C414EL * (attempt + 1));
        this.pieces.clear();
        this.works.clear();
        this.taken.clear();
        this.roadAreas.clear();
        this.lots.clear();
        this.placedLots.clear();
        this.roads.clear();
        this.uses.clear();
        this.placed = 0;
        this.wall = 0;
        this.halfLength = 0;
        this.reserveOutskirts = false;
    }

    /** Laternen, dann alles in der Reihenfolge, in der es entsteht: Platz (er ist der Bezugspunkt), Wege, Mauern und Stege, Gebäude. */
    private List<KingdomVillagePiece> finish() {
        this.planLamps();
        int arms = 0;
        for (VillageRoad road : this.roads) {
            if (road.arm) {
                arms |= 1 << road.dir.get2DDataValue();
            }
        }
        int centerpiece = this.random.nextInt(4);
        int feature = arms | centerpiece << 4 | this.layout.ordinal() << 6 | this.trade.ordinal() << 10;
        KingdomVillagePiece.Look look = KingdomVillagePiece.Look.of(this.tone);
        List<KingdomVillagePiece> all = new ArrayList<>();
        if (this.layout == VillageLayout.ANGERDORF) {
            all.add(KingdomVillagePiece.green(this.style, this.variant, this.center, this.name, this.radius, this.halfLength, this.axis, feature,
                    this.random.nextLong()).look(look));
        } else {
            all.add(KingdomVillagePiece.square(this.style, this.variant, this.center, this.name, this.radius, feature, this.random.nextLong()).look(look));
        }
        for (VillageRoad road : this.roads) {
            all.add(KingdomVillagePiece.road(this.style, this.variant, road.start, this.center, this.name, road.dir, road.heights, road.flags,
                    road.skip, this.random.nextLong(), road.shift, road.wide).look(look));
        }
        all.addAll(this.works);
        all.addAll(this.pieces);
        if (debug != null) {
            this.describe(all);
        }
        return all;
    }

    /** Höhe, auf der hier gebaut würde: der Boden, bei Pfahlbauten über Wasser die Wasseroberfläche. */
    private int level(int x, int z) {
        return this.stilt ? Math.max(this.terrain.ground(x, z), this.terrain.surface(x, z) - 1) : this.terrain.ground(x, z);
    }

    // =====================================================================================
    // Sich umsehen
    // =====================================================================================

    private Survey survey(int cx, int cz) {
        boolean wood = this.terrain.wood(cx, cz);
        if (this.stilt) {
            return new Survey(null, 0, null, false, wood);
        }
        // das nächste Ufer: von der Mitte aus in jede Himmelsrichtung, bis das Wasser anfängt und nicht gleich wieder aufhört
        Direction shore = null;
        int distance = 0;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            // näher als zwanzig Blöcke stünde schon der Platz im Wasser, weiter als vierzig ist es kein Dorf am Ufer mehr
            for (int t = 9; t <= 40 && (shore == null || t < distance); t++) {
                if (!this.water(dir, t, 0)) {
                    continue;
                }
                int open = 0;
                for (int k = 1; k <= 9; k += 2) {
                    for (int w = -8; w <= 8; w += 4) {
                        open += this.water(dir, t + k, w) ? 1 : 0;
                    }
                }
                if (open >= 17 && t >= 20) {
                    shore = dir;
                    distance = t;
                }
                break;
            }
        }
        // der Hang: eine Ebene durch die Höhen im Umkreis von 32 Blöcken
        double gx = 0;
        double gz = 0;
        double squares = 0;
        double mean = 0;
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int dx = -32; dx <= 32; dx += 8) {
            for (int dz = -32; dz <= 32; dz += 8) {
                int h = this.level(cx + dx, cz + dz);
                gx += dx * (double) h;
                gz += dz * (double) h;
                squares += dx * (double) dx;
                mean += h / 81.0;
                lowest = Math.min(lowest, h);
                highest = Math.max(highest, h);
            }
        }
        gx /= squares;
        gz /= squares;
        double error = 0;
        for (int dx = -32; dx <= 32; dx += 8) {
            for (int dz = -32; dz <= 32; dz += 8) {
                double off = this.level(cx + dx, cz + dz) - (mean + gx * dx + gz * dz);
                error += off * off / 81.0;
            }
        }
        double steep = Math.max(Math.abs(gx), Math.abs(gz));
        Direction uphill = steep >= 0.1 && steep <= 0.5 && Math.sqrt(error) <= 3.6
                ? Math.abs(gx) > Math.abs(gz) ? gx > 0 ? Direction.EAST : Direction.WEST : gz > 0 ? Direction.SOUTH : Direction.NORTH : null;
        return new Survey(shore, distance, uphill, highest - lowest >= 13, wood);
    }

    private boolean water(Direction dir, int t, int w) {
        Direction side = dir.getClockWise();
        return this.terrain.water(this.center.getX() + dir.getStepX() * t + side.getStepX() * w, this.center.getZ() + dir.getStepZ() * t + side.getStepZ() * w);
    }

    // =====================================================================================
    // Wege
    // =====================================================================================

    /** Der Grundriss: Platz bzw. Dorfwiese und die Wege; {@code false}, wenn er hier nicht ins Gelände passt. */
    private boolean planLayout(VillageLayout layout, int floor, RandomSource shape) {
        this.layout = layout;
        int cx = this.center.getX();
        int cz = this.center.getZ();
        switch (layout) {
            case HAUFENDORF -> this.radius = this.stilt ? 6 : 6 + shape.nextInt(3);
            case STRASSENDORF, UFERDORF -> this.radius = 6;
            case ANGERDORF -> {
                this.radius = 5 + shape.nextInt(2);
                this.halfLength = 11 + shape.nextInt(7);
                this.axis = shape.nextBoolean() ? Direction.NORTH : Direction.EAST;
            }
            case RUNDLING -> this.radius = 8 + shape.nextInt(3);
            case MARKTFLECKEN -> this.radius = 9;
            case WEILER -> this.radius = this.stilt ? 6 : 5;
            case HANGDORF -> this.radius = 5;
            case KLOSTERDORF -> this.radius = 7;
        }
        if (layout == VillageLayout.ANGERDORF) {
            int ax = this.axis.getAxis() == Direction.Axis.X ? this.halfLength + 1 : this.radius + 1;
            int az = this.axis.getAxis() == Direction.Axis.Z ? this.halfLength + 1 : this.radius + 1;
            this.plaza = new BoundingBox(cx - ax, 0, cz - az, cx + ax, 0, cz + az);
        } else {
            this.plaza = new BoundingBox(cx - this.radius - 1, 0, cz - this.radius - 1, cx + this.radius + 1, 0, cz + this.radius + 1);
        }
        this.taken.add(this.plaza);
        return switch (layout) {
            case HAUFENDORF -> this.planCluster(floor, shape);
            case STRASSENDORF -> this.planStreet(floor, shape);
            case ANGERDORF -> this.planGreen(floor, shape);
            case RUNDLING -> this.planRing(floor, shape);
            case MARKTFLECKEN -> this.planTown(floor, shape);
            case WEILER -> this.planHamlet(floor, shape);
            case UFERDORF -> this.planShore(floor, shape);
            case HANGDORF -> this.planSlope(floor, shape);
            case KLOSTERDORF -> this.planCloister(floor, shape);
        };
    }

    private VillageRoad.Land land() {
        return new VillageRoad.Land(this.terrain, this.stilt, this.seed);
    }

    /** Die vier Himmelsrichtungen in zufälliger Reihenfolge. */
    private static List<Direction> shuffled(RandomSource shape) {
        List<Direction> dirs = new ArrayList<>(List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST));
        Collections.shuffle(dirs, new java.util.Random(shape.nextLong()));
        return dirs;
    }

    /** Ein Hauptweg vom Platz hinaus; hinter dem Dorfeingang läuft er als Feldweg aus. */
    private @Nullable VillageRoad arm(Direction dir, int length, int skip, int floor, VillageRoad.Course course) {
        VillageRoad road = VillageRoad.trace(this.land(), this.center, dir, length + (this.stilt ? 0 : TRACK), skip, floor, true, course);
        if (road != null) {
            this.entrance(road);
            this.addRoad(road);
        }
        return road;
    }

    /** Der Dorfeingang: ein Tor über dem Weg, dahinter der Feldweg. Kurze Wege haben keins. */
    private void entrance(VillageRoad road) {
        int at = road.length() - (this.stilt ? 1 : TRACK);
        if (at < road.skip + 12) {
            return;
        }
        for (int k = 0; k <= 4; k++) {
            int t = at - k;
            if (road.heights[t - 1] == road.heights[t] && road.heights[t + 1] == road.heights[t] && road.shift[t - 1] == road.shift[t]
                    && road.shift[Math.min(t + 1, road.length())] == road.shift[t] && (this.stilt || !road.bridge(t))) {
                road.flags[t] |= KingdomVillagePiece.GATE;
                road.end = t - 2;
                for (int after = t + 2; after <= road.length() && !this.stilt; after++) {
                    road.flags[after] |= KingdomVillagePiece.TRACK;
                }
                return;
            }
        }
    }

    /** Eine Gasse, die beim Schritt {@code at} von {@code from} zur Seite abgeht. */
    private @Nullable VillageRoad branch(VillageRoad from, int at, Direction side, int length, VillageRoad.Course course) {
        if (from.bridge(at) && !this.stilt) {
            return null;
        }
        VillageRoad lane = VillageRoad.trace(this.land(), from.at(at), side, length, ROAD_HALF + 1, from.heights[at], false, course);
        if (lane == null || this.crosses(lane)) {
            return null;
        }
        this.addRoad(lane);
        return lane;
    }

    /** Haufendorf: drei bis vier Wege vom Platz in die Himmelsrichtungen, dazu Seitengassen. */
    private boolean planCluster(int floor, RandomSource shape) {
        List<Direction> dirs = shuffled(shape);
        int count = 3 + (shape.nextFloat() < 0.6f ? 1 : 0);
        List<VillageRoad> arms = new ArrayList<>();
        for (int i = 0; i < 4 && arms.size() < count; i++) {
            VillageRoad road = this.arm(dirs.get(i), (this.stilt ? 22 : 28) + shape.nextInt(this.stilt ? 12 : 16), this.radius + 1, floor,
                    VillageRoad.Course.WINDING);
            if (road != null) {
                arms.add(road);
            }
        }
        // Seitengassen: von jedem Hauptweg alle dreizehn bis sechzehn Blöcke eine, abwechselnd links und rechts – so füllt
        // sich auch das Land zwischen den Hauptwegen. Die erste beginnt erst so weit vom Platz, dass zwischen ihr und dem
        // Nachbarweg (zu dem sie parallel läuft) noch eine Reihe Häuser Platz hat.
        for (VillageRoad arm : arms) {
            this.lanes(arm, shape, 18 + shape.nextInt(4), new float[] {0.9f, 0.75f, 0.55f}, this.stilt ? 12 : 16, this.stilt ? 8 : 12);
        }
        return this.roads.size() >= 2;
    }

    /** Gassen beiderseits eines Wegs: ab {@code at} mit den Wahrscheinlichkeiten {@code chance}. */
    private void lanes(VillageRoad arm, RandomSource shape, int at, float[] chance, int length, int more) {
        boolean clockwise = shape.nextBoolean();
        for (int j = 0; j < chance.length && at < arm.end - 6; j++, at += 14 + shape.nextInt(4)) {
            if (shape.nextFloat() > chance[j]) {
                continue;
            }
            Direction side = (clockwise ^ (j % 2 == 1)) ? arm.dir.getClockWise() : arm.dir.getCounterClockWise();
            this.branch(arm, at, side, length + shape.nextInt(more), VillageRoad.Course.WINDING);
        }
    }

    /**
     * Straßendorf: eine lange Dorfstraße durch den kleinen Marktplatz, manchmal eine Gasse quer dazu, und kurze
     * Quergassen in dichter Folge.
     */
    private boolean planStreet(int floor, RandomSource shape) {
        Direction main = shape.nextBoolean() ? Direction.NORTH : Direction.EAST;
        for (int turn = 0; turn < 2; turn++, main = main.getClockWise()) {
            List<VillageRoad> arms = new ArrayList<>();
            for (Direction dir : List.of(main, main.getOpposite())) {
                VillageRoad road = this.arm(dir, (this.stilt ? 30 : 40) + shape.nextInt(this.stilt ? 12 : 17), this.radius + 1, floor,
                        VillageRoad.Course.WINDING);
                if (road != null) {
                    arms.add(road);
                }
            }
            if (arms.size() < 2) {
                // hier geht es nicht hindurch: dann quer dazu
                this.roads.clear();
                this.roadAreas.clear();
                this.taken.clear();
                this.taken.add(this.plaza);
                continue;
            }
            if (shape.nextFloat() < 0.4f) {
                this.arm(shape.nextBoolean() ? main.getClockWise() : main.getCounterClockWise(), 20 + shape.nextInt(10), this.radius + 1, floor,
                        VillageRoad.Course.WINDING);
            }
            for (VillageRoad arm : arms) {
                this.lanes(arm, shape, 16 + shape.nextInt(3), new float[] {0.6f, 0.6f, 0.5f}, this.stilt ? 10 : 12, 8);
            }
            return true;
        }
        return false;
    }

    /**
     * Angerdorf: an beiden Längsseiten des Angers eine Straße, quer an seinen Enden je eine, von den Enden geht es
     * hinaus; in der Mitte der Längsseiten manchmal eine Gasse nach außen. Der Anger und seine Straßen liegen eben.
     */
    private boolean planGreen(int floor, RandomSource shape) {
        Direction side = this.axis.getClockWise();
        int across = this.radius + 2;
        int along = this.halfLength + 2;
        for (int s : new int[] {-1, 1}) {
            VillageRoad rail = VillageRoad.flat(this.land(), this.center.relative(side, s * across).relative(this.axis, -along), this.axis, 2 * along, floor);
            if (rail == null) {
                return false;
            }
            this.addRoad(rail);
        }
        for (int e : new int[] {-1, 1}) {
            VillageRoad end = VillageRoad.flat(this.land(), this.center.relative(this.axis, e * along).relative(side, -across), side, 2 * across, floor);
            if (end == null) {
                return false;
            }
            this.addRoad(end);
        }
        int arms = 0;
        for (Direction dir : List.of(this.axis, this.axis.getOpposite())) {
            if (this.arm(dir, along + 1 + 22 + shape.nextInt(14), along + 1, floor, VillageRoad.Course.WINDING) != null) {
                arms++;
            }
        }
        for (Direction dir : List.of(side, side.getOpposite())) {
            if (shape.nextFloat() < 0.6f) {
                this.arm(dir, across + 1 + 16 + shape.nextInt(10), across + 1, floor, VillageRoad.Course.WINDING);
            }
        }
        return arms > 0;
    }

    /**
     * Rundling: um die runde Dorfwiese ein Dorfring aus vier geraden Stücken (eben wie die Wiese), hinaus führen nur ein
     * oder zwei Wege – zu den Feldern.
     */
    private boolean planRing(int floor, RandomSource shape) {
        int d = this.radius + 2;
        Direction[] along = {Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH};
        BlockPos[] corners = {this.center.offset(-d, 0, -d), this.center.offset(d, 0, -d), this.center.offset(d, 0, d), this.center.offset(-d, 0, d)};
        for (int i = 0; i < 4; i++) {
            VillageRoad ring = VillageRoad.flat(this.land(), corners[i], along[i], 2 * d, floor);
            if (ring == null) {
                return false;
            }
            this.addRoad(ring);
        }
        int wanted = 1 + (shape.nextFloat() < 0.7f ? 1 : 0);
        int arms = 0;
        for (Direction dir : shuffled(shape)) {
            if (arms < wanted && this.arm(dir, d + 1 + 24 + shape.nextInt(14), d + 1, floor, VillageRoad.Course.WINDING) != null) {
                arms++;
            }
        }
        return arms > 0;
    }

    /** Weiler: ein gewundener Weg an einem Brunnen oder einer Linde vorbei – oder zwei, die sich dort treffen. */
    private boolean planHamlet(int floor, RandomSource shape) {
        List<Direction> dirs = shuffled(shape);
        Direction first = dirs.getFirst();
        Direction second = shape.nextFloat() < 0.55f ? first.getOpposite() : first.getClockWise();
        List<VillageRoad> arms = new ArrayList<>();
        for (Direction dir : List.of(first, second, first.getCounterClockWise(), first.getOpposite())) {
            if (arms.size() < 2 && arms.stream().noneMatch(a -> a.dir == dir)) {
                VillageRoad road = this.arm(dir, 24 + shape.nextInt(12), this.radius + 1, floor, VillageRoad.Course.WINDING);
                if (road != null) {
                    arms.add(road);
                }
            }
        }
        if (arms.size() < 2) {
            return false;
        }
        this.lanes(arms.getFirst(), shape, 15 + shape.nextInt(3), new float[] {0.7f}, 14, 8);
        return true;
    }

    /**
     * Marktflecken: vom großen Markt gerade Straßen zu den Toren der Stadtmauer, auf halbem Weg Gassen zu beiden Seiten; vor den Toren laufen
     * die Straßen zwischen Feldern weiter.
     */
    private boolean planTown(int floor, RandomSource shape) {
        for (int half = 33 + shape.nextInt(3); half >= 27; half -= 3) {
            if (this.wallFits(half, floor)) {
                this.wall = half;
                break;
            }
        }
        if (this.wall == 0) {
            return false;
        }
        List<VillageRoad> arms = new ArrayList<>();
        int gates = 0;
        for (Direction dir : shuffled(shape)) {
            // nicht alle vier Seiten brauchen ein Tor: manche Straße endet an der Mauer
            boolean open = gates < 2 || shape.nextFloat() < 0.5f;
            // unter dem Torbogen und gleich davor und dahinter läuft die Straße eben
            VillageRoad road = VillageRoad.trace(this.land(), this.center, dir, open ? this.wall + 24 : this.wall - 4, this.radius + 1, floor, true,
                    VillageRoad.Course.STRAIGHT, this.wall - 3, this.wall + 3);
            if (road == null) {
                continue;
            }
            int t = this.wall;
            boolean through = open && road.length() >= t + 4 && !road.bridge(t);
            if (through) {
                gates++;
                road.end = this.wall - 5;
                for (int after = Math.max(t + 12, road.length() - TRACK); after <= road.length(); after++) {
                    road.flags[after] |= KingdomVillagePiece.TRACK;
                }
            } else {
                road = shorten(road, this.wall - 4);
            }
            if (road != null) {
                this.addRoad(road);
                arms.add(road);
            }
        }
        if (gates == 0 || arms.size() < 3) {
            return false;
        }
        for (VillageRoad arm : arms) {
            for (Direction side : List.of(arm.dir.getClockWise(), arm.dir.getCounterClockWise())) {
                int at = 17 + shape.nextInt(3);
                if (at < arm.end - 3 && !arm.bridge(at)) {
                    VillageRoad lane = VillageRoad.trace(this.land(), arm.at(at), side, this.wall - 5, ROAD_HALF + 1, arm.heights[at], false,
                            VillageRoad.Course.STRAIGHT);
                    lane = lane == null ? null : this.untilCrossing(lane);
                    if (lane != null) {
                        this.addRoad(lane);
                    }
                }
            }
        }
        this.planWall(floor);
        return true;
    }

    /** Kürzt einen Weg auf {@code length} Schritte ({@code null}, wenn dann zu wenig übrig bleibt). */
    private static @Nullable VillageRoad shorten(VillageRoad road, int length) {
        int end = Math.min(length, road.length());
        while (end > road.skip && road.heights[end] > road.heights[end - 1]) {
            end--;
        }
        if (end < road.skip + 8) {
            return null;
        }
        return new VillageRoad(road.start, road.dir, java.util.Arrays.copyOf(road.heights, end + 1), java.util.Arrays.copyOf(road.flags, end + 1),
                java.util.Arrays.copyOf(road.shift, end + 1), road.skip, road.arm);
    }

    /** Lässt eine Gasse dort enden, wo sie auf einen anderen Weg stößt. */
    private @Nullable VillageRoad untilCrossing(VillageRoad lane) {
        for (int t = lane.skip + 1; t <= lane.length(); t++) {
            BlockPos p = lane.at(t);
            for (BoundingBox area : this.roadAreas) {
                if (area.inflatedBy(1, 0, 1).isInside(p.getX(), 0, p.getZ()) && !area.isInside(lane.start.getX(), 0, lane.start.getZ())) {
                    return shorten(lane, t);
                }
            }
        }
        return lane;
    }

    /** Passt eine Stadtmauer mit der halben Seitenlänge {@code half} hierher: ringsum trockenes Land ohne große Sprünge? */
    private boolean wallFits(int half, int floor) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            Direction along = dir.getClockWise();
            int before = Integer.MIN_VALUE;
            for (int w = -half - 2; w <= half + 2; w += 2) {
                int x = this.center.getX() + dir.getStepX() * half + along.getStepX() * w;
                int z = this.center.getZ() + dir.getStepZ() * half + along.getStepZ() * w;
                if (!this.terrain.allowed(x, z) || this.terrain.water(x, z)) {
                    return false;
                }
                int h = this.terrain.ground(x, z);
                if (Math.abs(h - floor) > 10 || before != Integer.MIN_VALUE && Math.abs(h - before) > 3) {
                    return false;
                }
                before = h;
            }
        }
        return true;
    }

    /** Die vier Seiten der Stadtmauer: je Schritt die Höhe des Landes darunter, an den Ecken Türme, wo eine Straße hinausführt ein Tor. */
    private void planWall(int floor) {
        int half = this.wall;
        BlockPos[] corners = {this.center.offset(-half, 0, -half), this.center.offset(half, 0, -half), this.center.offset(half, 0, half),
                this.center.offset(-half, 0, half)};
        Direction[] along = {Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH};
        for (int i = 0; i < 4; i++) {
            int length = 2 * half;
            int[] heights = new int[length + 1];
            int[] flags = new int[length + 1];
            Direction out = along[i].getCounterClockWise();
            for (int t = 0; t <= length; t++) {
                BlockPos p = corners[i].relative(along[i], t);
                heights[t] = this.terrain.ground(p.getX(), p.getZ());
            }
            flags[0] |= KingdomVillagePiece.TOWER;
            for (VillageRoad road : this.roads) {
                if (road.arm && road.dir == out && road.length() > half) {
                    // die Straße geht unter dem Torbogen hindurch, das Tor steht auf ihrer Höhe
                    flags[half] |= KingdomVillagePiece.GATE;
                    for (int t = half - 4; t <= half + 4; t++) {
                        heights[t] = road.heights[half];
                    }
                }
            }
            this.works.add(KingdomVillagePiece.line(KingdomVillagePiece.Kind.WALL, this.style, this.variant, corners[i], this.center, this.name,
                    along[i], heights, flags, 5, 0, this.random.nextLong()).look(KingdomVillagePiece.Look.of(this.tone)));
            BlockPos a = corners[i];
            BlockPos b = corners[i].relative(along[i], length);
            this.taken.add(new BoundingBox(Math.min(a.getX(), b.getX()) - 2, 0, Math.min(a.getZ(), b.getZ()) - 2, Math.max(a.getX(), b.getX()) + 2, 0,
                    Math.max(a.getZ(), b.getZ()) + 2));
        }
    }

    /**
     * Uferdorf: vom Platz eine Gasse ans Wasser, dort in beide Richtungen der Kai, der dem Ufer folgt; an ihm Stege, auf der Landseite die
     * Häuser. Auf der anderen Seite des Platzes geht es hinaus ins Land.
     */
    private boolean planShore(int floor, RandomSource shape) {
        Direction shore = this.survey.shore();
        if (shore == null) {
            return false;
        }
        VillageRoad lane = VillageRoad.trace(this.land(), this.center, shore, this.survey.shoreDistance() - 4, Math.min(this.radius + 1,
                this.survey.shoreDistance() - 13), floor, true, VillageRoad.Course.STRAIGHT);
        if (lane == null) {
            return false;
        }
        this.addRoad(lane);
        int quays = 0;
        for (Direction side : List.of(shore.getClockWise(), shore.getCounterClockWise())) {
            VillageRoad quay = VillageRoad.trace(this.land(), lane.at(lane.length() - 1), side, 26 + shape.nextInt(12), ROAD_HALF + 1,
                    lane.heights[lane.length() - 1], false, side == shore.getClockWise() ? VillageRoad.Course.SHORE_LEFT : VillageRoad.Course.SHORE_RIGHT);
            if (quay != null) {
                this.addRoad(quay);
                quays++;
                this.planPiers(quay, shore, shape);
            }
        }
        if (quays == 0) {
            return false;
        }
        int arms = 0;
        for (Direction dir : List.of(shore.getOpposite(), shore.getClockWise(), shore.getCounterClockWise())) {
            if (arms < 2 && (dir == shore.getOpposite() || shape.nextFloat() < 0.6f)
                    && this.arm(dir, 24 + shape.nextInt(14), this.radius + 1, floor, VillageRoad.Course.WINDING) != null) {
                arms++;
            }
        }
        return true;
    }

    /** Ein bis zwei Stege je Kai, wo das Wasser dicht genug und nicht zu tief ist. */
    private void planPiers(VillageRoad quay, Direction shore, RandomSource shape) {
        boolean right = quay.side() == shore;
        int wanted = 1 + shape.nextInt(2);
        for (int t = quay.skip + 3 + shape.nextInt(4); t < quay.length() - 1 && wanted > 0; t++) {
            if (quay.bridge(t) || steps(quay, t)) {
                continue;
            }
            int edge = (right ? quay.shift[t] : -quay.shift[t]) + 2;
            int first = -1;
            for (int k = edge; k <= edge + 6 && first < 0; k++) {
                BlockPos p = quay.beside(t, right ? k : -k);
                if (this.terrain.water(p.getX(), p.getZ())) {
                    first = k;
                }
            }
            int length = 9 + shape.nextInt(5);
            boolean fits = first >= 0;
            for (int k = 0; k <= length + 1 && fits; k++) {
                BlockPos p = quay.beside(t, right ? first + k : -(first + k));
                fits = this.terrain.water(p.getX(), p.getZ()) && this.terrain.waterDepth(p.getX(), p.getZ()) <= 12;
            }
            if (!fits) {
                continue;
            }
            // der Steg beginnt gleich am Rand des Kais und liegt so hoch wie er
            BlockPos start = quay.beside(t, right ? edge : -edge);
            int[] heights = new int[first - edge + length + 1];
            java.util.Arrays.fill(heights, quay.heights[t]);
            BlockPos end = start.relative(shore, heights.length - 1);
            BoundingBox box = new BoundingBox(Math.min(start.getX(), end.getX()) - (shore.getStepX() == 0 ? 3 : 0), 0,
                    Math.min(start.getZ(), end.getZ()) - (shore.getStepZ() == 0 ? 3 : 0), Math.max(start.getX(), end.getX()) + (shore.getStepX() == 0 ? 3 : 0),
                    0, Math.max(start.getZ(), end.getZ()) + (shore.getStepZ() == 0 ? 3 : 0));
            if (this.taken.stream().anyMatch(other -> !this.roadAreas.contains(other) && other.intersects(box))) {
                continue;
            }
            this.works.add(KingdomVillagePiece.line(KingdomVillagePiece.Kind.PIER, this.style, this.variant, start, this.center, this.name, shore, heights,
                    new int[heights.length], 6, 0, this.random.nextLong()).look(KingdomVillagePiece.Look.of(this.tone)));
            this.taken.add(box);
            wanted--;
            t += 12;
        }
    }

    /**
     * Hangdorf: durch den Platz eine Gasse, die dem Hang auf gleicher Höhe folgt, darüber und darunter je eine weitere; Treppenwege verbinden
     * sie.
     */
    private boolean planSlope(int floor, RandomSource shape) {
        Direction uphill = this.survey.uphill();
        if (uphill == null) {
            return false;
        }
        int streets = 0;
        for (Direction dir : List.of(uphill.getClockWise(), uphill.getCounterClockWise())) {
            if (this.arm(dir, 32 + shape.nextInt(12), this.radius + 1, floor, VillageRoad.Course.CONTOUR) != null) {
                streets++;
            }
        }
        if (streets == 0) {
            return false;
        }
        int terraces = 0;
        for (Direction dir : List.of(uphill, uphill.getOpposite())) {
            VillageRoad stairs = VillageRoad.trace(this.land(), this.center, dir, 19 + shape.nextInt(3), this.radius + 1, floor, true,
                    VillageRoad.Course.STRAIGHT);
            if (stairs == null) {
                continue;
            }
            this.addRoad(stairs);
            for (Direction side : List.of(dir.getClockWise(), dir.getCounterClockWise())) {
                if (this.branch(stairs, stairs.length() - 1, side, 22 + shape.nextInt(12), VillageRoad.Course.CONTOUR) != null) {
                    terraces++;
                }
            }
        }
        return terraces > 0;
    }

    /**
     * Klosterdorf: an einer Seite des Platzes die Klosterkirche, zu den anderen gehen die Wege hinaus; Schreibstube, Kräuterhaus und Gärten
     * stehen gleich daneben (siehe {@link #wanted()}).
     */
    private boolean planCloister(int floor, RandomSource shape) {
        List<KingdomVillagePiece.Look> cloisters = this.variants(VillageBuilding.CLOISTER);
        // solange kein Entwurf für ein ganzes Kloster gezeichnet ist, steht dort die Kapelle des Dorfs
        House cloister = cloisters.isEmpty() ? this.house(VillageBuilding.CHAPEL, KingdomVillagePiece.Look.of(this.tone.wall(this.random)))
                : this.house(VillageBuilding.CLOISTER, cloisters.getFirst());
        for (Direction dir : shuffled(shape)) {
            this.cut = 4;
            this.fill = 5;
            VillageRoad apron = VillageRoad.flat(this.land(), this.center.relative(dir, this.radius), dir, 2, floor);
            if (apron == null || !this.tryPlace(cloister, this.center.relative(dir, this.radius + 4), dir.getOpposite(), floor, 0)) {
                continue;
            }
            this.addRoad(apron);
            apron.end = -1;
            int arms = 0;
            for (Direction other : List.of(dir.getClockWise(), dir.getCounterClockWise(), dir.getOpposite())) {
                VillageRoad arm = this.arm(other, 26 + shape.nextInt(14), this.radius + 1, floor, VillageRoad.Course.WINDING);
                if (arm != null) {
                    arms++;
                    this.lanes(arm, shape, 17 + shape.nextInt(4), new float[] {0.7f, 0.5f}, 14, 8);
                }
            }
            return arms >= 2;
        }
        return false;
    }

    private boolean crosses(VillageRoad road) {
        // erst ab dem Schritt nach dem Anschluss prüfen (dort berührt der Seitenweg seinen Hauptweg)
        for (BoundingBox box : road.areas(Math.min(road.skip + 1, road.length()), 1)) {
            for (BoundingBox other : this.taken) {
                if (box.intersects(other)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void addRoad(VillageRoad road) {
        this.roads.add(road);
        for (BoundingBox area : road.areas(road.skip, 0)) {
            this.roadAreas.add(area);
            this.taken.add(area);
        }
    }

    // =====================================================================================
    // Gebäude
    // =====================================================================================

    private void planBuildings() {
        List<VillageBuilding> wanted = this.wanted();
        List<VillageBuilding> outskirts = this.outskirts();
        // Wachtürme an bis zu zwei Dorfeingängen, neben dem Weg (die Ecktürme eines Marktfleckens genügen dort)
        int towers = 0;
        List<VillageRoad> ends = new ArrayList<>(this.roads);
        Collections.shuffle(ends, new java.util.Random(this.seed ^ 0x7031L));
        for (VillageRoad road : ends) {
            if (towers < 2 && road.arm && this.wall == 0 && road.end > road.skip + 10) {
                House tower = this.house(VillageBuilding.WATCHTOWER, KingdomVillagePiece.Look.of(this.tone.wall(this.random)));
                this.cut = 3;
                this.fill = 4;
                for (int t = road.end - 1; t > road.end - 6; t--) {
                    if (this.tryLot(tower, road, this.random.nextBoolean(), t) || this.tryLot(tower, road, true, t) || this.tryLot(tower, road, false, t)) {
                        towers++;
                        break;
                    }
                }
            }
        }
        // das äußere Stück der Hauptwege bleibt zunächst frei: dort liegen später Felder, Mühle und Scheune
        this.reserveOutskirts = !outskirts.isEmpty() && this.wall == 0;
        List<VillageBuilding> missing = new ArrayList<>();
        for (VillageBuilding kind : wanted) {
            if (!this.place(kind, Zone.INNER) && kind != VillageBuilding.HOUSE && kind != VillageBuilding.HOUSE_SMALL) {
                missing.add(kind);
            }
        }
        this.reserveOutskirts = false;
        // was vorhin keinen Platz fand (Kapelle, Handwerker), bekommt eine zweite Gelegenheit – jetzt auch weiter draußen
        for (VillageBuilding kind : missing) {
            if (!this.place(kind, Zone.INNER) && this.essentials().contains(kind)) {
                this.place(kind, Zone.OUTER);       // lieber vor den Toren als gar nicht
            }
        }
        for (VillageBuilding kind : outskirts) {
            if (kind == VillageBuilding.FISHING_HUT) {
                // am liebsten dort, wo ein Weg am Ufer endet
                if (!this.placeAtRoadEnds(kind)) {
                    this.place(kind, Zone.OUTER);
                }
                continue;
            }
            // Felder brauchen keinen Weg vor dem Tor: sie liegen am liebsten hinter den Häusern am Dorfrand (die Weide nicht –
            // der Schäfer wohnt dort und muss abends heimfinden, auch wenn das Gelände hinter den Häusern steil abfällt)
            boolean behind = kind.land() && this.wall == 0 && this.placeBehindLots(kind);
            if (!behind && !this.place(kind, Zone.OUTER) && !(kind.land() && this.placeAtRoadEnds(kind)) && !kind.land() && this.wall == 0) {
                // zur Not auch weiter drinnen (eine Weide oder Scheune zwischen den Häusern)
                this.place(kind, Zone.INNER);
            }
        }
        // was dann noch an Platz übrig ist, füllen Wohnhäuser – bis die Wege voll sind (ein Weiler bleibt klein)
        VillageBuilding[] filling = this.layout == VillageLayout.MARKTFLECKEN
                ? new VillageBuilding[] {VillageBuilding.HOUSE_LARGE, VillageBuilding.HOUSE, VillageBuilding.HOUSE_LARGE, VillageBuilding.HOUSE_SMALL}
                : new VillageBuilding[] {VillageBuilding.HOUSE_SMALL, VillageBuilding.HOUSE, VillageBuilding.HOUSE_SMALL, VillageBuilding.HOUSE_LARGE};
        int most = switch (this.layout) {
            case WEILER -> 2;
            case MARKTFLECKEN -> 18;
            default -> 13;
        };
        int failures = 0;
        for (int i = 0; i < most && failures < 4; i++) {
            failures = this.place(filling[i % filling.length], Zone.INNER) ? 0 : failures + 1;
        }
        // in den Winkeln, in die kein Haus mehr passt: ein Garten für alle
        if (!this.night && !this.stilt && this.layout != VillageLayout.WEILER && this.random.nextFloat() < 0.6f) {
            this.place(VillageBuilding.GARDEN, Zone.INNER);
        }
    }

    /** Was an den Wegen steht, das Wichtigste zuerst. */
    private List<VillageBuilding> wanted() {
        List<VillageBuilding> wanted = new ArrayList<>();
        boolean town = this.layout == VillageLayout.MARKTFLECKEN;
        boolean hamlet = this.layout == VillageLayout.WEILER;
        // was ein Dorf ausmacht – Gasthaus, Schmiede, Söldnerhaus, Bäckerei, ein erstes Wohnhaus und meist eine Kapelle
        // (im Vampirdorf: die Blutschenke, die Schmiede, ein Wohnhaus und immer die Gruftkapelle – keine Söldner, kein Brot)
        if (town) {
            wanted.add(VillageBuilding.MARKET_HALL);
        }
        wanted.add(VillageBuilding.TAVERN);
        wanted.add(VillageBuilding.SMITHY);
        // im Söldnerhaus warten Ritter und andere Kämpfer darauf, angeheuert zu werden (in einem Weiler nur manchmal)
        if (!this.night && (!hamlet || this.random.nextFloat() < 0.4f)) {
            wanted.add(VillageBuilding.MERCENARY_HALL);
        }
        if (!this.night && !hamlet) {
            wanted.add(VillageBuilding.BAKERY);
        }
        wanted.add(town ? VillageBuilding.HOUSE_LARGE : VillageBuilding.HOUSE);
        // im Angerdorf gehört die Kapelle an den Anger, im Rundling fehlt sie öfter (die Dorflinde ist der Mittelpunkt), das Kloster hat seine
        // eigene
        float chapel = switch (this.layout) {
            case ANGERDORF, MARKTFLECKEN -> 1.0f;
            case RUNDLING -> 0.6f;
            case WEILER -> 0.15f;
            case KLOSTERDORF -> 0.0f;
            default -> 0.8f;
        };
        if (this.random.nextFloat() < chapel || this.night) {
            wanted.add(VillageBuilding.CHAPEL);
        }
        if (this.layout == VillageLayout.KLOSTERDORF) {
            // die Mönche schreiben Bücher ab und ziehen Heilkräuter
            wanted.addAll(List.of(VillageBuilding.SCRIPTORIUM, VillageBuilding.HERB_HOUSE, VillageBuilding.GARDEN));
        }
        // wovon das Dorf lebt, steht mitten darin
        switch (this.trade) {
            case VINTNERS -> wanted.add(VillageBuilding.WINERY);
            case FISHERS -> wanted.add(VillageBuilding.SMOKEHOUSE);
            case TRADERS -> wanted.add(VillageBuilding.STOREHOUSE);
            default -> {
            }
        }
        // dazu einige Handwerker (vor den übrigen Wohnhäusern: sie sind es, mit denen man handelt)
        List<VillageBuilding> crafts = new ArrayList<>(List.of(VillageBuilding.SCRIPTORIUM, VillageBuilding.MAP_HOUSE, VillageBuilding.HERB_HOUSE,
                VillageBuilding.BUTCHERY, VillageBuilding.TANNERY, VillageBuilding.MASONRY, VillageBuilding.BOWYER));
        if (this.night) {
            // Bogner gibt es unter Vampiren nicht
            crafts.remove(VillageBuilding.BOWYER);
        }
        crafts.removeIf(wanted::contains);
        Collections.shuffle(crafts, new java.util.Random(this.seed ^ 0x51AFL));
        VillageBuilding first = switch (this.trade) {
            case MINERS -> VillageBuilding.MASONRY;
            case LOGGERS -> VillageBuilding.BOWYER;
            case SHEPHERDS -> VillageBuilding.TANNERY;
            case ORCHARDS, MONKS -> VillageBuilding.HERB_HOUSE;
            default -> null;
        };
        if (first != null && crafts.remove(first)) {
            crafts.addFirst(first);
        }
        // Straßendörfer und Rundlinge sind Bauerndörfer mit weniger Handwerk
        int count = switch (this.layout) {
            case STRASSENDORF, HANGDORF, UFERDORF -> 3 + this.random.nextInt(3);
            case RUNDLING -> 3 + this.random.nextInt(2);
            case WEILER -> 1 + this.random.nextInt(2);
            case MARKTFLECKEN -> crafts.size();
            default -> 4 + this.random.nextInt(3);
        };
        wanted.addAll(crafts.subList(0, Math.min(count, crafts.size())));
        // die Herberge (seit 3.2.6): in drei von fünf Dörfern, im Marktflecken immer (nicht unter Vampiren)
        if (!this.night && !hamlet && (town || this.random.nextFloat() < 0.6f)) {
            wanted.add(VillageBuilding.INN);
        }
        if (town) {
            wanted.addAll(List.of(VillageBuilding.HOUSE_LARGE, VillageBuilding.HOUSE, VillageBuilding.HOUSE_LARGE, VillageBuilding.HOUSE_LARGE));
        } else if (hamlet) {
            wanted.addAll(List.of(VillageBuilding.HOUSE_SMALL, VillageBuilding.HOUSE));
        } else {
            wanted.addAll(List.of(VillageBuilding.HOUSE_SMALL, VillageBuilding.HOUSE_LARGE, VillageBuilding.HOUSE_SMALL, VillageBuilding.HOUSE,
                    VillageBuilding.HOUSE_SMALL));
        }
        return wanted;
    }

    /** Was am Dorfrand liegt: im Vampirdorf Friedhöfe, sonst Felder, Weiden, Mühlen, Stollen … je nach Gewerbe. */
    private List<VillageBuilding> outskirts() {
        List<VillageBuilding> out = new ArrayList<>();
        if (this.night) {
            int graves = 1 + this.random.nextInt(2);
            for (int i = 0; i < graves; i++) {
                out.add(VillageBuilding.GRAVEYARD);
            }
            return out;
        }
        // eine Fischerhütte, wo ein Weg am Wasser endet oder das Ufer hinter einem Bauplatz liegt (im Moor überall)
        out.add(VillageBuilding.FISHING_HUT);
        int fields = 2 + this.random.nextInt(3);
        switch (this.trade) {
            case FARMERS -> {
                out.add(VillageBuilding.FARMSTEAD);
                out.addAll(List.of(VillageBuilding.WINDMILL, VillageBuilding.BARN));
                if (this.layout == VillageLayout.RUNDLING || this.random.nextFloat() < 0.6f) {
                    out.add(VillageBuilding.SHEEPFOLD);
                }
                out.add(VillageBuilding.HAYFIELD);
            }
            case FISHERS -> {
                out.add(VillageBuilding.FISHING_HUT);
                out.add(this.random.nextBoolean() ? VillageBuilding.BARN : VillageBuilding.SHEEPFOLD);
                fields = 1 + this.random.nextInt(2);
            }
            case MINERS -> {
                out.addFirst(VillageBuilding.MINE);
                out.add(VillageBuilding.STOREHOUSE);
                fields = 1 + this.random.nextInt(2);
            }
            case LOGGERS -> {
                out.addFirst(VillageBuilding.SAWMILL);
                out.add(this.random.nextBoolean() ? VillageBuilding.BARN : VillageBuilding.SHEEPFOLD);
                fields = 1 + this.random.nextInt(2);
            }
            case VINTNERS -> {
                out.addAll(List.of(VillageBuilding.VINEYARD, VillageBuilding.VINEYARD, VillageBuilding.VINEYARD));
                if (this.random.nextBoolean()) {
                    out.add(VillageBuilding.WINDMILL);
                }
                fields = 1;
            }
            case ORCHARDS -> {
                out.addAll(List.of(VillageBuilding.ORCHARD, VillageBuilding.ORCHARD, VillageBuilding.ORCHARD, VillageBuilding.BARN));
                fields = 1 + this.random.nextInt(2);
            }
            case TRADERS -> {
                out.addAll(List.of(VillageBuilding.BARN, VillageBuilding.WINDMILL, VillageBuilding.FARMSTEAD));
                fields = 3 + this.random.nextInt(3);
            }
            case MONKS -> {
                out.addAll(List.of(VillageBuilding.VINEYARD, VillageBuilding.ORCHARD, VillageBuilding.BARN));
                fields = 2;
            }
            case SHEPHERDS -> {
                out.addAll(List.of(VillageBuilding.SHEEPFOLD, VillageBuilding.SHEEPFOLD, VillageBuilding.HAYFIELD, VillageBuilding.HAYFIELD));
                fields = 1;
            }
        }
        if (this.layout == VillageLayout.WEILER) {
            // ein Weiler: ein Hof, ein wenig Land
            fields = Math.min(fields, 2);
            out.remove(VillageBuilding.WINDMILL);
        }
        for (int i = 0; i < fields; i++) {
            out.add(VillageBuilding.FIELD);
        }
        if (this.stilt) {
            // im Moor keine Mühle und wenig Ackerland
            out.remove(VillageBuilding.WINDMILL);
            out.remove(VillageBuilding.FIELD);
        }
        return out;
    }

    // =====================================================================================
    // Welches Haus
    // =====================================================================================

    /** Das Haus in diesem Aussehen, mit den Maßen seines Grundstücks. */
    private House house(VillageBuilding kind, KingdomVillagePiece.Look look) {
        VillageStamp stamp = look.plan().isEmpty() ? null : VillageStamps.get(look.plan(), this.tone.with(look), look.mirrored());
        return stamp == null ? new House(kind, KingdomVillagePiece.Look.of(this.tone.with(look)), kind.width, kind.depth, kind.width / 2)
                : new House(kind, look, stamp.width, stamp.depth, stamp.door);
    }

    /**
     * Wie das Gebäude hier aussehen könnte, in der Reihenfolge, in der es versucht wird: gewürfelt nach der Häufigkeit der Entwürfe, wobei
     * zurückstehen muss, was im Dorf schon steht. Leer, wenn es das Gebäude in dieser Bauweise nicht gibt. (Gezeichnet wird ein Entwurf
     * erst, wenn er wirklich an die Reihe kommt.)
     */
    private List<KingdomVillagePiece.Look> variants(VillageBuilding kind) {
        record Choice(KingdomVillagePiece.Look look, String key, double weight) {}
        List<Choice> left = new ArrayList<>();
        if (!kind.drawn()) {
            // der von Hand gebaute Bau zählt so viel wie ein häufiger Entwurf
            left.add(new Choice(KingdomVillagePiece.Look.of(this.tone.wall(this.random)), kind.id(), 2.0));
        }
        for (VillagePlans.Plan plan : VillagePlans.of(this.style, this.night, kind)) {
            left.add(new Choice(new KingdomVillagePiece.Look(this.tone.wall(this.random), plan.id(), this.random.nextBoolean()), plan.id(), plan.weight()));
        }
        List<KingdomVillagePiece.Look> out = new ArrayList<>();
        while (!left.isEmpty()) {
            double total = 0;
            for (Choice c : left) {
                total += this.weight(c.key(), c.weight());
            }
            double roll = this.random.nextDouble() * total;
            Choice picked = left.getLast();
            for (Choice c : left) {
                roll -= this.weight(c.key(), c.weight());
                if (roll < 0) {
                    picked = c;
                    break;
                }
            }
            out.add(picked.look());
            left.remove(picked);
        }
        return out;
    }

    private double weight(String key, double weight) {
        return weight / Math.pow(6.0, this.uses.getOrDefault(key, 0));
    }

    // =====================================================================================
    // Bauplätze
    // =====================================================================================

    /** Wo gesucht wird: an den Wegen des Dorfs, möglichst nah am Platz – oder möglichst weit draußen. */
    private enum Zone { INNER, OUTER }

    /** Sucht einen Bauplatz: erst einen ebenen, dann einen, an dem mehr gegraben oder aufgeschüttet werden muss. */
    private boolean place(VillageBuilding kind, Zone zone) {
        // höchstens drei Entwürfe, sonst dauert die Suche in einem vollen Dorf zu lange
        List<House> houses = new ArrayList<>();
        List<KingdomVillagePiece.Look> looks = this.variants(kind);
        for (int pass = 0; pass < 2; pass++) {
            boolean slope = this.layout == VillageLayout.HANGDORF;
            this.cut = pass == 0 ? 2 : slope ? 5 : 3;
            this.fill = pass == 0 ? 2 : slope ? 5 : 4;
            for (int i = 0; i < Math.min(3, looks.size()); i++) {
                if (houses.size() <= i) {
                    houses.add(this.house(kind, looks.get(i)));
                }
                if (this.placeAlongRoads(houses.get(i), zone)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean placeAlongRoads(House house, Zone zone) {
        List<int[]> sides = new ArrayList<>();
        for (int i = 0; i < this.roads.size(); i++) {
            sides.add(new int[] {i, 0});
            sides.add(new int[] {i, 1});
        }
        Collections.shuffle(sides, new java.util.Random(this.random.nextLong()));
        if (zone == Zone.INNER) {
            // die Häuser schauen am liebsten auf die Dorfwiese bzw. den Anger
            sides.sort(java.util.Comparator.comparingInt(lot -> this.roads.get(lot[0]).green ? 0 : 1));
        }
        for (int[] lot : sides) {
            VillageRoad road = this.roads.get(lot[0]);
            boolean right = lot[1] == 0;
            int before = Math.max(house.door(), house.width() - 1 - house.door());
            int first = road.skip + 2 + before;
            int last = Math.min(road.end, road.length()) - before - 1;
            if (zone == Zone.OUTER) {
                if (this.wall > 0) {
                    // vor den Toren der Stadt
                    if (!road.arm || road.length() <= this.wall + 8) {
                        continue;
                    }
                    first = this.wall + 5 + before;
                    last = road.length() - 1;
                }
                for (int t = last; t >= Math.max(first, road.length() / 4); t -= 2) {
                    if (this.tryLot(house, road, right, t)) {
                        return true;
                    }
                }
                continue;
            }
            if (this.reserveOutskirts && road.arm) {
                // nur bis knapp zwei Drittel des Wegs, mindestens aber ein Bauplatz
                last = Math.min(last, Math.max(first, road.end * 2 / 3 - house.width() / 2));
            }
            for (int t = first; t <= last; t++) {
                if (this.tryLot(house, road, right, t)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Ein Feld hinter einem schon gesetzten Gebäude (gleiche Blickrichtung, einen Block Abstand) – bevorzugt hinter den äußeren, so wachsen
     * die Felder um das Dorf herum.
     */
    private boolean placeBehindLots(VillageBuilding kind) {
        List<Lot> candidates = new ArrayList<>(this.placedLots);
        Collections.shuffle(candidates, new java.util.Random(this.random.nextLong()));
        candidates.sort(java.util.Comparator.comparingDouble(lot -> -lot.front().distSqr(this.center)));
        List<House> houses = new ArrayList<>();
        for (KingdomVillagePiece.Look look : this.variants(kind)) {
            if (houses.size() < 2) {
                houses.add(this.house(kind, look));
            }
        }
        this.cut = 2;
        this.fill = 3;
        int tried = 0;
        for (Lot lot : candidates) {
            if (lot.kind() == VillageBuilding.WATCHTOWER || lot.kind() == VillageBuilding.WINDMILL || tried++ > 10) {
                continue;
            }
            for (House house : houses) {
                BlockPos front = lot.front().relative(lot.facing().getOpposite(), lot.depth() + 2);
                if (this.tryPlace(house, front, lot.facing(), lot.floor(), KingdomVillagePiece.BEHIND)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Felder dürfen auch hinter dem Ende einer Gasse liegen (mit dem Tor zum Weg), die Fischerhütte an ihrem Ende am Ufer. */
    private boolean placeAtRoadEnds(VillageBuilding kind) {
        List<KingdomVillagePiece.Look> looks = this.variants(kind);
        if (looks.isEmpty()) {
            return false;
        }
        House house = this.house(kind, looks.getFirst());
        this.cut = 2;
        this.fill = 4;
        for (VillageRoad road : this.roads) {
            if (road.green || road.arm && road.end < road.length() && kind != VillageBuilding.FISHING_HUT) {
                continue;
            }
            int t = road.length();
            BlockPos front = road.at(t).relative(road.dir, 2);
            if (this.tryPlace(house, front, road.dir.getOpposite(), road.heights[t], 0)) {
                return true;
            }
        }
        return false;
    }

    /** Liegt beim Schritt {@code t} eine Stufe des Wegs? */
    private static boolean steps(VillageRoad road, int t) {
        int y = road.heights[t];
        return road.heights[Math.max(0, t - 1)] != y || road.heights[Math.min(road.length(), t + 1)] != y;
    }

    /** Ein Bauplatz am Weg: die Tür beim Schritt {@code t}, das Haus rechts oder links, seine Front so weit zurück, wie der Bogen des Wegs es verlangt. */
    private boolean tryLot(House house, VillageRoad road, boolean right, int t) {
        if (t < 0 || t > road.length() || road.bridge(t) && !this.stilt) {
            return this.why(house.kind(), "bridge");
        }
        if (steps(road, t)) {
            return this.why(house.kind(), "stairs");
        }
        int ahead = right ? house.width() - 1 - house.door() : house.door();
        int behind = house.width() - 1 - ahead;
        int out = road.extent(t - behind - 1, t + ahead + 1, right) + FRONT;
        Direction side = right ? road.side() : road.side().getOpposite();
        BlockPos front = road.beside(t, right ? out : -out);
        if (!this.tryPlace(house, front, side.getOpposite(), road.heights[t], 0)) {
            return false;
        }
        // der Zugang: vom Weg bis vor die Tür
        road.widen(t, right, out - 2);
        for (int k = Math.max(0, t - behind - 1); k <= Math.min(road.length(), t + ahead + 1); k++) {
            road.used[right ? 0 : 1][k] = true;
        }
        return true;
    }

    /**
     * Versucht, ein Gebäude so zu setzen, dass man bei {@code front} vor seiner Tür steht und es zum Weg ({@code facing}) schaut. Der Fußboden
     * liegt höchstens eine Stufe über dem Weg ({@code roadY}) davor – nie tiefer: eine Stufe hinab vor der Tür ließe unter dem Türsturz keinen
     * Platz zum Hineingehen.
     */
    private boolean tryPlace(House house, BlockPos front, Direction facing, int roadY, int extras) {
        VillageBuilding kind = house.kind();
        Rotation rotation = switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        BlockPos origin = front.subtract(new BlockPos(house.door(), 0, 0).rotate(rotation));
        BoundingBox rect = KingdomVillagePiece.footprint(origin, rotation, house.width(), house.depth(), 0, 0);
        BoundingBox padded = rect.inflatedBy(1, 0, 1);
        // zu einem anderen Haus zwei Blöcke Abstand (seit 2.1): Die Dächer stehen einen Block über – mit nur einem Block
        // dazwischen stießen die Traufen zweier Häuser aneinander, oder die eine lag vor den Fenstern des anderen
        BoundingBox apart = rect.inflatedBy(2, 0, 2);
        for (BoundingBox other : this.taken) {
            if ((this.lots.contains(other) ? apart : padded).intersects(other)) {
                return this.why(kind, this.roadAreas.contains(other) ? "road" : this.lots.contains(other) ? "lot" : "square");
            }
        }
        int floor = kind == VillageBuilding.FISHING_HUT && !this.stilt ? this.shoreFloor(house, origin, rotation, roadY) : this.floor(house, rect, roadY);
        if (floor == Integer.MIN_VALUE) {
            return false;
        }
        this.pieces.add(KingdomVillagePiece.building(this.style, this.variant, kind, origin.atY(floor), rotation, this.random.nextLong(),
                this.center, this.name, floor - roadY, extras, house.look()));
        this.placedLots.add(new Lot(front, facing, house.depth(), kind, floor));
        this.taken.add(rect);
        this.lots.add(rect);
        this.uses.merge(house.look().plan().isEmpty() ? kind.id() : house.look().plan(), 1, Integer::sum);
        this.placed++;
        return true;
    }

    /** Höhe des Fußbodens auf diesem Grundstück; {@link Integer#MIN_VALUE}, wenn es zu nass oder zu steil ist. */
    private int floor(House house, BoundingBox rect, int roadY) {
        VillageBuilding kind = house.kind();
        int sum = 0;
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        int n = 0;
        int deepest = 0;
        for (int x = rect.minX(); x <= rect.maxX(); x = x == rect.maxX() ? x + 1 : Math.min(x + 3, rect.maxX())) {
            for (int z = rect.minZ(); z <= rect.maxZ(); z = z == rect.maxZ() ? z + 1 : Math.min(z + 3, rect.maxZ())) {
                if (!this.terrain.buildable(x, z)) {
                    this.why(kind, "biome");
                    return Integer.MIN_VALUE;
                }
                if (this.terrain.water(x, z)) {
                    if (!this.stilt) {
                        this.why(kind, "water");
                        return Integer.MIN_VALUE;
                    }
                    deepest = Math.max(deepest, this.terrain.waterDepth(x, z));
                }
                int g = this.terrain.ground(x, z);
                sum += g;
                min = Math.min(min, g);
                max = Math.max(max, g);
                n++;
            }
        }
        if (this.stilt) {
            int floor = Math.max(roadY, max + 2);
            if (deepest > 4 || max - min > 5 || floor > roadY + 1) {
                this.why(kind, "stilts");
                return Integer.MIN_VALUE;
            }
            return floor;
        }
        int floor = Math.clamp(Math.round(sum / (float) n), roadY, roadY + 1);
        if (floor - min > this.fill || max - floor > this.cut) {
            this.why(kind, "slope");
            return Integer.MIN_VALUE;
        }
        return floor;
    }

    /**
     * Ein Bauplatz am Ufer (Fischerhütte): die vorderen sechs Reihen (die Hütte) auf Land, die hinteren vier (der Steg)
     * über Wasser, das nicht zu tief ist. Der Fußboden liegt auf dem Land und mindestens einen Block über dem Wasser.
     */
    private int shoreFloor(House house, BlockPos origin, Rotation rotation, int roadY) {
        VillageBuilding kind = house.kind();
        int sum = 0;
        int n = 0;
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int lz = 0; lz < house.depth(); lz++) {
            for (int lx = 0; lx < house.width(); lx += 3) {
                BlockPos p = origin.offset(new BlockPos(lx, 0, lz).rotate(rotation));
                if (!this.terrain.allowed(p.getX(), p.getZ())) {
                    this.why(kind, "biome");
                    return Integer.MIN_VALUE;
                }
                boolean water = this.terrain.water(p.getX(), p.getZ());
                if (lz <= 5) {
                    // die Hütte: vorn festes Land, hinten darf das Ufer schon flach unter Wasser stehen (das Fundament füllt auf)
                    if (water && (lz <= 3 || this.terrain.waterDepth(p.getX(), p.getZ()) > 2)) {
                        this.why(kind, "water");
                        return Integer.MIN_VALUE;
                    }
                    if (!water) {
                        int g = this.terrain.ground(p.getX(), p.getZ());
                        sum += g;
                        n++;
                        min = Math.min(min, g);
                        max = Math.max(max, g);
                    }
                } else if (lz >= 8 && (!water || this.terrain.waterDepth(p.getX(), p.getZ()) > 6)) {
                    this.why(kind, "shore");
                    return Integer.MIN_VALUE;
                }
            }
        }
        if (max - min > 3) {
            this.why(kind, "steep");
            return Integer.MIN_VALUE;
        }
        int floor = Math.max(Math.clamp(Math.round(sum / (float) n), roadY, roadY + 1), this.terrain.seaLevel() + 1);
        if (floor - min > 4 || max - floor > 3 || Math.abs(floor - roadY) > 1) {
            this.why(kind, "slope");
            return Integer.MIN_VALUE;
        }
        return floor;
    }

    // =====================================================================================
    // Laternen
    // =====================================================================================

    /** Alle acht Blöcke eine Laterne am Wegrand, abwechselnd links und rechts – nie vor einer Tür oder auf einem Bauplatz. */
    private void planLamps() {
        for (VillageRoad road : this.roads) {
            int count = 0;
            for (int t = road.skip + 3; t < road.length(); t += 8) {
                if ((road.flags[t] & KingdomVillagePiece.TRACK) != 0 || this.wall > 0 && road.arm && Math.abs(t - this.wall) < 5) {
                    continue;
                }
                int first = (count++ & 1);
                for (int attempt = 0; attempt < 2; attempt++) {
                    int si = (first + attempt) & 1;
                    BlockPos p = road.at(t).relative(si == 0 ? road.side() : road.side().getOpposite(), 2);
                    if (this.free(p.getX(), p.getZ()) && !road.used[si][t] && !bends(road, t, si == 0 ? 1 : -1)) {
                        road.flags[t] |= si == 0 ? KingdomVillagePiece.LAMP_RIGHT : KingdomVillagePiece.LAMP_LEFT;
                        break;
                    }
                }
            }
        }
    }

    /**
     * Macht der Weg gleich davor oder dahinter einen Bogen zu dieser Seite ({@code side}: 1 rechts, −1 links)? Dann stünde eine Laterne beim
     * Schritt {@code t} mitten in der Spur, und eine Treppe endete an ihrem Pfahl.
     */
    private static boolean bends(VillageRoad road, int t, int side) {
        for (int k = Math.max(0, t - 3); k <= Math.min(road.length(), t + 3); k++) {
            if ((road.shift[k] - road.shift[t]) * side > 0) {
                return true;
            }
        }
        return false;
    }

    /** Steht hier nichts im Weg (kein Gebäude samt Rand, kein anderer Weg, nicht der Platz)? */
    private boolean free(int x, int z) {
        for (BoundingBox box : this.lots) {
            if (box.inflatedBy(1, 0, 1).isInside(x, 0, z)) {
                return false;
            }
        }
        for (BoundingBox box : this.roadAreas) {
            if (box.isInside(x, 0, z)) {
                return false;
            }
        }
        return !this.plaza.isInside(x, 0, z);
    }

    // =====================================================================================
    // Nur für die Entwicklung
    // =====================================================================================

    /** Warum Bauplätze abgelehnt wurden (Gebäude → Grund → Anzahl). */
    private final Map<String, Integer> rejections = new java.util.TreeMap<>();

    private boolean why(VillageBuilding kind, String reason) {
        if (debug != null) {
            this.rejections.merge(kind.id() + ":" + reason, 1, Integer::sum);
        }
        return false;
    }

    private void describe(List<KingdomVillagePiece> all) {
        StringBuilder roads = new StringBuilder();
        for (VillageRoad road : this.roads) {
            int bridges = 0;
            for (int t = road.skip; t <= road.length(); t++) {
                bridges += road.bridge(t) ? 1 : 0;
            }
            roads.append(road.dir.getSerializedName()).append(road.arm ? "" : "*").append('=').append(road.length()).append("/b").append(bridges).append(' ');
        }
        StringBuilder kinds = new StringBuilder();
        for (KingdomVillagePiece piece : all) {
            if (piece.building() != null) {
                kinds.append(piece.building().id()).append(piece.plan().isEmpty() ? "" : "/" + piece.plan()).append(',');
            }
        }
        debug.accept("village " + this.name + " (" + this.layout.id() + ", " + this.trade.id() + ") at " + this.center + ": " + this.placed
                + " buildings, roads " + roads + "kinds " + kinds + " rejected " + this.rejections);
        if (debugMaps) {
            debug.accept("map " + this.name + "\n" + this.map(all));
        }
    }

    /** Der Plan von oben (Wege #, Brücken =, Platz O, Mauer M, Gebäude als Buchstaben, Wasser ~). */
    private String map(List<KingdomVillagePiece> all) {
        int r = 64;
        char[][] grid = new char[2 * r + 1][2 * r + 1];
        for (int z = -r; z <= r; z++) {
            for (int x = -r; x <= r; x++) {
                int wx = this.center.getX() + x;
                int wz = this.center.getZ() + z;
                grid[z + r][x + r] = !this.terrain.allowed(wx, wz) ? ' ' : this.terrain.water(wx, wz) ? '~' : '.';
            }
        }
        for (BoundingBox box : this.roadAreas) {
            this.paint(grid, r, box, '#');
        }
        for (VillageRoad road : this.roads) {
            for (int t = road.skip; t <= road.length(); t++) {
                if (road.bridge(t)) {
                    this.paint(grid, r, new BoundingBox(road.x(t), 0, road.z(t), road.x(t), 0, road.z(t)), '=');
                }
            }
        }
        this.paint(grid, r, this.plaza.inflatedBy(-1, 0, -1), 'O');
        int i = 0;
        for (KingdomVillagePiece piece : all) {
            if (piece.building() != null) {
                this.paint(grid, r, KingdomVillagePiece.footprint(piece.origin(), piece.rotation(), piece.width(), piece.depth(), 0, 0),
                        (char) ('A' + (i++ % 26)));
            }
        }
        StringBuilder out = new StringBuilder();
        for (char[] row : grid) {
            out.append(row).append('\n');
        }
        return out.toString();
    }

    private void paint(char[][] grid, int r, BoundingBox box, char c) {
        for (int z = box.minZ(); z <= box.maxZ(); z++) {
            for (int x = box.minX(); x <= box.maxX(); x++) {
                int gx = x - this.center.getX() + r;
                int gz = z - this.center.getZ() + r;
                if (gx >= 0 && gz >= 0 && gx < grid.length && gz < grid.length) {
                    grid[gz][gx] = c;
                }
            }
        }
    }
}
