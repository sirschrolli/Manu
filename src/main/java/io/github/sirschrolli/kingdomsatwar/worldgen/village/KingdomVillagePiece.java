package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.jspecify.annotations.Nullable;

/**
 * Ein Bauteil eines Dorfs: der Dorfplatz, ein Weg oder ein Gebäude. Gespeichert werden nur Art, Bauweise, Ursprung,
 * Drehung und Startwert (beim Weg die Höhen) – alles andere ergibt sich daraus, in jedem Chunk gleich.
 */
public class KingdomVillagePiece extends StructurePiece {
    /** WALL: die Mauer eines Marktfleckens, PIER: ein Steg ins Wasser (beide seit 1.0 Beta 17). */
    public enum Kind { SQUARE, ROAD, BUILDING, WALL, PIER }

    /** Weg: Brücke bzw. Steg an dieser Stelle. */
    public static final int BRIDGE = 1;
    /** Weg: Laternenpfahl links bzw. rechts (in Wegrichtung gesehen). */
    public static final int LAMP_LEFT = 2;
    public static final int LAMP_RIGHT = 4;
    /** Weg: hier steht das Tor am Dorfeingang (seit 1.0 Beta 17). Mauer: hier führt ein Weg durch das Stadttor. */
    public static final int GATE = 8;
    /** Weg: der Feldweg hinter dem Dorfeingang – schmal, ohne Laternen, er verliert sich im Gras. */
    public static final int TRACK = 16;
    /** Mauer: hier steht ein Turm. */
    public static final int TOWER = 32;

    private final Kind kind;
    private final VillageStyle style;
    private final int variant;
    private final BlockPos origin;
    private final Rotation rotation;
    private final long seed;
    /** Mitte des Dorfplatzes (an sie sind die Bewohner gebunden). */
    private final BlockPos center;
    private final String villageName;
    /** Gebäude: welches; um wie viel der Fußboden über dem Weg vor der Tür liegt (0 oder 1). */
    private final @Nullable VillageBuilding building;
    private final int step;
    /** Weg: Richtung, Höhen (oberster Block) je Schritt ab dem Ursprung, Merkmale je Schritt, ab welchem Schritt gebaut wird. */
    private final Direction direction;
    private final int[] heights;
    private final int[] flags;
    private final int skip;
    /** Platz: Halbmesser; Mittelstück (Brunnen, Dorflinde …). Gebäude: Besonderheiten ({@link #BEHIND}). */
    private final int radius;
    private final int feature;
    /** Gebäude hinter einem anderen (ohne eigenen Weg vor der Tür): dort wohnt niemand, der heimfinden müsste. */
    static final int BEHIND = 1;
    /**
     * Das Aussehen seit 1.0 Beta 17: der Farbklang des Dorfs, der gezeichnete Entwurf (sonst {@code ""}: von Hand gebaut) und ob er
     * gespiegelt ist. Dörfer, die ältere Fassungen geplant haben, tragen keinen Farbklang – ihre fehlenden Chunks entstehen so, wie ihre
     * übrigen schon dastehen.
     */
    private Look look = Look.OLD;
    /** Weg: wie weit die Mitte je Schritt zur Seite rückt (nach rechts), und wie weit der Weg nach links und rechts reicht (siehe {@link #wide}). */
    private int[] shift = new int[0];
    private int[] wide = new int[0];

    record Look(@Nullable VillageTone tone, String plan, boolean mirrored) {
        static final Look OLD = new Look(null, "", false);

        static Look of(VillageTone tone) {
            return new Look(tone, "", false);
        }
    }

    private KingdomVillagePiece(Kind kind, VillageStyle style, int variant, BlockPos origin, Rotation rotation, long seed, BlockPos center,
            String villageName, @Nullable VillageBuilding building, int step, Direction direction, int[] heights, int[] flags, int skip,
            int radius, int feature, BoundingBox box) {
        super(ModStructures.VILLAGE_PIECE.get(), 0, box);
        this.kind = kind;
        this.style = style;
        this.variant = variant;
        this.origin = origin;
        this.rotation = rotation;
        this.seed = seed;
        this.center = center;
        this.villageName = villageName;
        this.building = building;
        this.step = step;
        this.direction = direction;
        this.heights = heights;
        this.flags = flags;
        this.skip = skip;
        this.radius = radius;
        this.feature = feature;
    }

    public KingdomVillagePiece(CompoundTag tag) {
        super(ModStructures.VILLAGE_PIECE.get(), tag);
        this.kind = Kind.valueOf(tag.getStringOr("Kind", "BUILDING"));
        this.style = VillageStyle.valueOf(tag.getStringOr("Style", "TIMBER"));
        this.variant = tag.getIntOr("Variant", 0);
        this.origin = new BlockPos(tag.getIntOr("OX", 0), tag.getIntOr("OY", 64), tag.getIntOr("OZ", 0));
        this.rotation = Rotation.values()[Mth.clamp(tag.getIntOr("Rot", 0), 0, 3)];
        this.seed = tag.getLongOr("Seed", 0L);
        this.center = new BlockPos(tag.getIntOr("CX", this.origin.getX()), tag.getIntOr("CY", this.origin.getY()),
                tag.getIntOr("CZ", this.origin.getZ()));
        this.villageName = tag.getStringOr("Name", "");
        String b = tag.getStringOr("Building", "");
        VillageBuilding found = null;
        for (VillageBuilding v : VillageBuilding.values()) {
            if (v.name().equals(b)) {
                found = v;
            }
        }
        this.building = found;
        this.step = tag.getIntOr("Step", 0);
        this.direction = Direction.from3DDataValue(tag.getIntOr("Dir", 2));
        this.heights = tag.getIntArray("Road").orElse(new int[0]);
        this.flags = tag.getIntArray("Flags").orElse(new int[this.heights.length]);
        this.skip = tag.getIntOr("Skip", 0);
        this.radius = tag.getIntOr("Radius", 7);
        this.feature = tag.getIntOr("Feature", 0);
        int tone = tag.getIntOr("Tone", -1);
        if (tone >= 0) {
            this.look = new Look(VillageTone.unpack(this.style, this.night(), tone), tag.getStringOr("Plan", ""), tag.getBooleanOr("Mirror", false));
        }
        this.shift = tag.getIntArray("Shift").orElse(new int[0]);
        this.wide = tag.getIntArray("Wide").orElse(new int[0]);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Kind", this.kind.name());
        tag.putString("Style", this.style.name());
        tag.putInt("Variant", this.variant);
        tag.putInt("OX", this.origin.getX());
        tag.putInt("OY", this.origin.getY());
        tag.putInt("OZ", this.origin.getZ());
        tag.putInt("Rot", this.rotation.ordinal());
        tag.putLong("Seed", this.seed);
        tag.putInt("CX", this.center.getX());
        tag.putInt("CY", this.center.getY());
        tag.putInt("CZ", this.center.getZ());
        tag.putString("Name", this.villageName);
        if (this.building != null) {
            tag.putString("Building", this.building.name());
        }
        tag.putInt("Step", this.step);
        tag.putInt("Dir", this.direction.get3DDataValue());
        tag.putIntArray("Road", this.heights);
        tag.putIntArray("Flags", this.flags);
        tag.putInt("Skip", this.skip);
        tag.putInt("Radius", this.radius);
        tag.putInt("Feature", this.feature);
        if (this.look.tone() != null) {
            tag.putInt("Tone", this.look.tone().pack());
        }
        if (!this.look.plan().isEmpty()) {
            tag.putString("Plan", this.look.plan());
            tag.putBoolean("Mirror", this.look.mirrored());
        }
        if (this.shift.length > 0) {
            tag.putIntArray("Shift", this.shift);
        }
        if (this.wide.length > 0) {
            tag.putIntArray("Wide", this.wide);
        }
    }

    // =====================================================================================
    // Aussehen
    // =====================================================================================

    /** Gibt dem Bauteil das Aussehen seit 1.0 Beta 17 (nur beim Planen). */
    KingdomVillagePiece look(Look look) {
        this.look = look;
        return this;
    }

    Look look() {
        return this.look;
    }

    /** Der gezeichnete Entwurf dieses Gebäudes ({@code null}: von Hand gebaut oder unbekannt). */
    @Nullable VillageStamp stamp() {
        return this.look.tone() == null || this.look.plan().isEmpty() ? null
                : VillageStamps.get(this.look.plan(), this.look.tone(), this.look.mirrored());
    }

    /** Baustoffe und Farben dieses Bauteils. */
    VillagePalette palette() {
        return this.look.tone() == null ? this.style.palette(this.variant) : this.style.palette(this.variant, this.look.tone());
    }

    /** Breite, Tiefe und Höhe des Grundstücks. */
    public int width() {
        VillageStamp stamp = this.stamp();
        return stamp != null ? stamp.width : this.building == null ? 0 : this.building.width;
    }

    public int depth() {
        VillageStamp stamp = this.stamp();
        return stamp != null ? stamp.depth : this.building == null ? 0 : this.building.depth;
    }

    public int height() {
        VillageStamp stamp = this.stamp();
        return stamp != null ? stamp.height : this.building == null ? 0 : this.building.height;
    }

    /** Die Spalte (x) des Grundstücks, in der man von der Straße hereinkommt. */
    public int door() {
        VillageStamp stamp = this.stamp();
        return stamp != null ? stamp.door : this.building == null ? 0 : this.building.width / 2;
    }

    /** Kennung des Entwurfs, für Protokolle und Prüfungen (leer: von Hand gebaut). */
    public String plan() {
        return this.look.plan();
    }

    /** Für den Spieltest: was am Entwurf dieses Gebäudes nicht stimmt (Betten und Truhen, die man von der Straße nicht erreicht …). */
    public java.util.List<String> problems() {
        VillageStamp stamp = this.stamp();
        return stamp == null ? java.util.List.of("Entwurf fehlt") : stamp.problems(VillageStamps.residents(this.building));
    }

    // =====================================================================================
    // Erzeugen
    // =====================================================================================

    static KingdomVillagePiece square(VillageStyle style, int variant, BlockPos center, String name, int radius, int feature, long seed) {
        BoundingBox box = new BoundingBox(center.getX() - radius - 2, center.getY() - 16, center.getZ() - radius - 2,
                center.getX() + radius + 2, center.getY() + 14, center.getZ() + radius + 2);
        return new KingdomVillagePiece(Kind.SQUARE, style, variant, center, Rotation.NONE, seed, center, name, null, 0, Direction.NORTH,
                new int[0], new int[0], 0, radius, feature, box);
    }

    /**
     * Der Anger eines Angerdorfs: eine lange Wiese, quer {@code halfWidth}, längs {@code halfLength} Blöcke um die Mitte,
     * entlang {@code axis} (gespeichert wie der Platz: Halbmesser = halbe Breite, die halbe Länge im Höhenfeld).
     */
    static KingdomVillagePiece green(VillageStyle style, int variant, BlockPos center, String name, int halfWidth, int halfLength, Direction axis,
            int feature, long seed) {
        int ax = axis.getAxis() == Direction.Axis.X ? halfLength + 2 : halfWidth + 2;
        int az = axis.getAxis() == Direction.Axis.Z ? halfLength + 2 : halfWidth + 2;
        BoundingBox box = new BoundingBox(center.getX() - ax, center.getY() - 16, center.getZ() - az, center.getX() + ax, center.getY() + 14,
                center.getZ() + az);
        return new KingdomVillagePiece(Kind.SQUARE, style, variant, center, Rotation.NONE, seed, center, name, null, 0, axis,
                new int[] {halfLength}, new int[0], 0, halfWidth, feature, box);
    }

    /** Grundriss des Dorfs, zu dem dieser Platz gehört (bis 1.0 Beta 16 zwei Bit, seither vier: ältere Dörfer lesen sich unverändert). */
    public VillageLayout layout() {
        return VillageLayout.values()[Math.min((this.feature >> 6) & 15, VillageLayout.values().length - 1)];
    }

    /** Wovon das Dorf lebt (seit 1.0 Beta 17; ältere Dörfer sind Bauerndörfer). */
    public VillageTrade trade() {
        return VillageTrade.values()[Math.min((this.feature >> 10) & 15, VillageTrade.values().length - 1)];
    }

    static KingdomVillagePiece road(VillageStyle style, int variant, BlockPos start, BlockPos center, String name, Direction direction,
            int[] heights, int[] flags, int skip, long seed) {
        return road(style, variant, start, center, name, direction, heights, flags, skip, seed, new int[0], new int[0]);
    }

    /** Wie oben; {@code shift}: wie weit die Mitte des Wegs je Schritt nach rechts rückt, {@code wide}: wie breit er ist (siehe {@link #wide}). */
    static KingdomVillagePiece road(VillageStyle style, int variant, BlockPos start, BlockPos center, String name, Direction direction,
            int[] heights, int[] flags, int skip, long seed, int[] shift, int[] wide) {
        int length = heights.length - 1;
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        int left = 3;
        int right = 3;
        for (int t = skip; t <= length; t++) {
            minY = Math.min(minY, heights[t]);
            maxY = Math.max(maxY, heights[t]);
            int s = t < shift.length ? shift[t] : 0;
            int w = t < wide.length ? wide[t] : 0;
            left = Math.max(left, 2 + (w & 15) - s);
            right = Math.max(right, 2 + (w >> 4 & 15) + s);
        }
        if (minY > maxY) {
            minY = maxY = start.getY();
        }
        Direction side = direction.getClockWise();
        BlockPos a = start.relative(direction, skip).relative(side, -left);
        BlockPos b = start.relative(direction, length).relative(side, right);
        int along = direction.getAxis() == Direction.Axis.X ? 3 : 0;
        int across = direction.getAxis() == Direction.Axis.Z ? 3 : 0;
        BoundingBox box = new BoundingBox(Math.min(a.getX(), b.getX()) - along, minY - 16, Math.min(a.getZ(), b.getZ()) - across,
                Math.max(a.getX(), b.getX()) + along, maxY + 9, Math.max(a.getZ(), b.getZ()) + across);
        KingdomVillagePiece piece = new KingdomVillagePiece(Kind.ROAD, style, variant, start, Rotation.NONE, seed, center, name, null, 0, direction,
                heights, flags, skip, 0, 0, box);
        piece.shift = shift;
        piece.wide = wide;
        return piece;
    }

    /**
     * Ein Stück Mauer (WALL) oder ein Steg (PIER): eine gerade Linie ab {@code start} in {@code direction}, je Schritt eine Höhe und Merkmale;
     * {@code half} Blöcke reicht das Bauwerk zu jeder Seite.
     */
    static KingdomVillagePiece line(Kind kind, VillageStyle style, int variant, BlockPos start, BlockPos center, String name, Direction direction,
            int[] heights, int[] flags, int half, int feature, long seed) {
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (int y : heights) {
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
        BlockPos end = start.relative(direction, heights.length - 1);
        BoundingBox box = new BoundingBox(Math.min(start.getX(), end.getX()) - half, minY - 14, Math.min(start.getZ(), end.getZ()) - half,
                Math.max(start.getX(), end.getX()) + half, maxY + 18, Math.max(start.getZ(), end.getZ()) + half);
        return new KingdomVillagePiece(kind, style, variant, start, Rotation.NONE, seed, center, name, null, 0, direction, heights, flags, 0, 0, feature,
                box);
    }

    static KingdomVillagePiece building(VillageStyle style, int variant, VillageBuilding kind, BlockPos origin, Rotation rotation, long seed,
            BlockPos center, String name, int step) {
        return building(style, variant, kind, origin, rotation, seed, center, name, step, 0, Look.OLD);
    }

    static KingdomVillagePiece building(VillageStyle style, int variant, VillageBuilding kind, BlockPos origin, Rotation rotation, long seed,
            BlockPos center, String name, int step, int extras, Look look) {
        VillageStamp stamp = look.tone() == null || look.plan().isEmpty() ? null : VillageStamps.get(look.plan(), look.tone(), look.mirrored());
        BoundingBox box = footprint(origin, rotation, stamp != null ? stamp.width : kind.width, stamp != null ? stamp.depth : kind.depth,
                origin.getY() - 20, origin.getY() + (stamp != null ? stamp.height : kind.height)).inflatedBy(3, 0, 3);
        return new KingdomVillagePiece(Kind.BUILDING, style, variant, origin, rotation, seed, center, name, kind, step, Direction.NORTH,
                new int[0], new int[0], 0, 0, extras, box).look(look);
    }

    /** Liegt das Gebäude hinter einem anderen (Feld hinter einem Haus)? */
    boolean behind() {
        return this.kind == Kind.BUILDING && (this.feature & BEHIND) != 0;
    }

    /** Für Tests und Bilder: ein einzelnes Gebäude ohne Dorf (Fußboden auf Höhe des Ursprungs, Weg davor gleich hoch). */
    public static KingdomVillagePiece single(VillageStyle style, int variant, VillageBuilding kind, BlockPos origin, Rotation rotation, long seed) {
        return building(style, variant, kind, origin, rotation, seed, origin, "Testdorf", 0);
    }

    /**
     * Für Tests und Bilder: ein einzelnes Gebäude im Aussehen seit 1.0 Beta 17 – {@code plan}: Kennung des Entwurfs (leer: von Hand gebaut),
     * {@code tone}: Dachfarben, Wandmischung und Wandart in einer Zahl (siehe {@link VillageTone#pack}).
     */
    public static KingdomVillagePiece single(VillageStyle style, int variant, VillageBuilding kind, BlockPos origin, Rotation rotation, long seed,
            String plan, int tone, boolean mirrored) {
        return building(style, variant, kind, origin, rotation, seed, origin, "Testdorf", 0, 0,
                new Look(VillageTone.unpack(style, variant >= VillageStyle.NIGHT, tone), plan, mirrored));
    }

    /** Grundfläche eines gedrehten Rechtecks (Ursprung = vorne links). */
    static BoundingBox footprint(BlockPos origin, Rotation rotation, int width, int depth, int minY, int maxY) {
        BlockPos a = origin;
        BlockPos b = origin.offset(new BlockPos(width - 1, 0, depth - 1).rotate(rotation));
        return new BoundingBox(Math.min(a.getX(), b.getX()), minY, Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), maxY,
                Math.max(a.getZ(), b.getZ()));
    }

    // =====================================================================================
    // Abfragen
    // =====================================================================================

    public Kind kind() {
        return this.kind;
    }

    public VillageStyle style() {
        return this.style;
    }

    public int variant() {
        return this.variant;
    }

    /** Gehört der Bauteil zu einem Vampirdorf (seit 2.1; Spielart ab {@link VillageStyle#NIGHT})? */
    public boolean night() {
        return this.variant >= VillageStyle.NIGHT;
    }

    public BlockPos origin() {
        return this.origin;
    }

    public Rotation rotation() {
        return this.rotation;
    }

    public BlockPos center() {
        return this.center;
    }

    public String villageName() {
        return this.villageName;
    }

    public @Nullable VillageBuilding building() {
        return this.building;
    }

    /** Um wie viel der Fußboden über dem Weg vor der Tür liegt (0 oder 1; −1 nur in Dörfern, die vor 2.0 geplant wurden). */
    public int step() {
        return this.step;
    }

    public Direction direction() {
        return this.direction;
    }

    public int[] heights() {
        return this.heights;
    }

    int[] flags() {
        return this.flags;
    }

    public int skip() {
        return this.skip;
    }

    /** Weg: wie weit seine Mitte beim Schritt {@code t} nach rechts gerückt ist (Dörfer vor 1.0 Beta 17: gerade Wege, immer 0). */
    public int shift(int t) {
        return t < this.shift.length ? this.shift[t] : 0;
    }

    /** Weg: wie viele Blöcke er beim Schritt {@code t} links bzw. rechts neben der Mitte breit ist (gewöhnlich einen, vor Türen mehr). */
    public int wide(int t, boolean right) {
        return 1 + (t < this.wide.length ? this.wide[t] >> (right ? 4 : 0) & 15 : 0);
    }

    /** Weg: Mitte beim Schritt {@code t} (ohne Höhe). */
    public BlockPos roadAt(int t) {
        return this.origin.relative(this.direction, t).relative(this.direction.getClockWise(), this.shift(t));
    }

    /** Weg: Grenzt er (samt den Zugängen zu den Türen) an diese Stelle – kommt man von ihm aus dorthin? Auch gleich hinter seinem Ende. */
    public boolean reaches(BlockPos pos) {
        int length = this.heights.length - 1;
        Direction side = this.direction.getClockWise();
        for (int t = this.skip; t <= length + 1; t++) {
            BlockPos mid = this.roadAt(Math.min(t, length)).relative(this.direction, Math.max(0, t - length));
            int along = (pos.getX() - mid.getX()) * this.direction.getStepX() + (pos.getZ() - mid.getZ()) * this.direction.getStepZ();
            int across = (pos.getX() - mid.getX()) * side.getStepX() + (pos.getZ() - mid.getZ()) * side.getStepZ();
            if (along == 0 && across >= -this.wide(Math.min(t, length), false) - 1 && across <= this.wide(Math.min(t, length), true) + 1) {
                return true;
            }
        }
        return false;
    }

    /** Mauer: wie viele Tore sie hat. Weg: ob am Dorfeingang eins steht. */
    public int gates() {
        int gates = 0;
        for (int flag : this.flags) {
            gates += (flag & GATE) != 0 ? 1 : 0;
        }
        return gates;
    }

    /** Weg: die Flächen, die er bedeckt (drei Blöcke breit, ohne die Zugänge zu den Türen) – für jedes gerade Stück eine. */
    public java.util.List<BoundingBox> roadAreas() {
        java.util.List<BoundingBox> areas = new java.util.ArrayList<>();
        Direction side = this.direction.getClockWise();
        int length = this.heights.length - 1;
        for (int from = this.skip; from <= length; ) {
            int to = from;
            while (to < length && this.shift(to + 1) == this.shift(from)) {
                to++;
            }
            BlockPos a = this.roadAt(from).relative(side, -1);
            BlockPos b = this.roadAt(to).relative(side, 1);
            areas.add(new BoundingBox(Math.min(a.getX(), b.getX()), 0, Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), 0,
                    Math.max(a.getZ(), b.getZ())));
            from = to + 1;
        }
        return areas;
    }

    public int radius() {
        return this.radius;
    }

    int feature() {
        return this.feature;
    }

    long seed() {
        return this.seed;
    }

    /** Die Fläche, die Bäume und Felsen meiden (Gebäude, Weg samt Rand, Platz). */
    public BoundingBox clearing() {
        return this.getBoundingBox();
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource ignored,
            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos referencePos) {
        VillagePalette palette = this.palette();
        VillageBuilder b = new VillageBuilder(level, chunkBox, this.origin, this.rotation, this.seed);
        switch (this.kind) {
            case SQUARE -> VillageSquare.build(b, palette, this);
            case ROAD -> VillageRoads.build(b, palette, this);
            case BUILDING -> {
                VillageStamp stamp = this.stamp();
                if (stamp != null) {
                    VillageStamps.build(new Arch(b, palette), this, stamp);
                } else {
                    VillageBuildings.build(new Arch(b, palette), this);
                }
            }
            case WALL -> VillageWalls.build(b, palette, this);
            case PIER -> VillagePiers.build(b, palette, this);
        }
        b.finish();
    }

    /** Die Grundfläche dieses Hauses, zwei Blöcke unter seinem Fußboden bis zum First ({@code null}: Platz, Weg, Mauer). */
    public @Nullable BoundingBox house() {
        return this.building == null ? null : footprint(this.origin, this.rotation, this.width(), this.depth(), this.origin.getY() - 2, this.origin.getY() + this.height());
    }

    /**
     * Ein Bewohner, der in diesem Gebäude lebt (und arbeitet): erscheint bei (x, y, z), schläft im Bett bei {@code bed},
     * arbeitet bei {@code work} (beides in Gebäude-Koordinaten, {@code null}: keins). Gesetzt wird er nur in dem Chunk,
     * in dem er steht.
     */
    public void resident(VillageBuilder b, int x, int y, int z, VillageProfession profession, @Nullable BlockPos bed, @Nullable BlockPos work) {
        BlockPos pos = b.world(x, y, z);
        if (!b.inside(pos)) {
            return;
        }
        // vor der Haustür: von dort aus findet jeder hinein (auch wenn der Weg ums Haus herum weit ist)
        BlockPos door = b.entrance != null ? b.world(b.entrance.getX(), b.entrance.getY(), b.entrance.getZ())
                : this.building == null ? null : b.world(this.door(), 1, -1);
        VillageResidents.villager(b.level, pos, profession, bed == null ? null : b.world(bed.getX(), bed.getY(), bed.getZ()),
                work == null ? null : b.world(work.getX(), work.getY(), work.getZ()), door, this.house(), this.center, this.villageName, this.night(),
                b.random);
    }

    /**
     * Ein Vampir der Gruftkapelle (seit 2.3.3): erscheint bei (x, y, z) und hat seinen Sarg bei {@code coffin} (beides in
     * Gebäude-Koordinaten) – darin schläft er am Tag. Gesetzt wird er nur in dem Chunk, in dem er steht.
     */
    public void vampire(VillageBuilder b, int x, int y, int z, BlockPos coffin) {
        BlockPos pos = b.world(x, y, z);
        if (!b.inside(pos)) {
            return;
        }
        VillageResidents.vampire(b.level, pos, b.world(coffin.getX(), coffin.getY(), coffin.getZ()), b.random);
    }

    /**
     * Die Söldnertafel bei (x, y, z) mit Blick nach {@code facing} (Gebäude-Koordinaten); die Söldner warten an
     * {@code spots}. Die Tafel selbst ruft sie herbei, sobald jemand in die Nähe kommt.
     */
    public void mercenaryBoard(VillageBuilder b, int x, int y, int z, net.minecraft.core.Direction facing, java.util.List<BlockPos> spots) {
        BlockPos pos = b.world(x, y, z);
        if (!b.inside(pos)) {
            return;
        }
        b.set(x, y, z, io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.MERCENARY_BOARD.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, facing));
        if (b.level.getBlockEntity(pos) instanceof io.github.sirschrolli.kingdomsatwar.block.entity.MercenaryBoardBlockEntity board) {
            board.setup(spots.stream().map(s -> b.world(s.getX(), s.getY(), s.getZ())).toList(), this.villageName);
        }
    }

    /**
     * Der Priester der Kapelle bei (x, y, z) mit Blick zu {@code facing} (beides in Gebäude-Koordinaten, seit 3.6.3); gesetzt nur in dem
     * Chunk, in dem er steht. Im Vampirdorf gibt es keinen.
     */
    public void priest(VillageBuilder b, int x, int y, int z, BlockPos facing) {
        BlockPos pos = b.world(x, y, z);
        if (!b.inside(pos) || this.night()) {
            return;
        }
        VillageResidents.priest(b.level, pos, b.world(facing.getX(), facing.getY(), facing.getZ()), b.random);
    }

    /**
     * Der Gildenherold des Dorfs bei (x, y, z) in Gebäude-Koordinaten (seit 2.0); gesetzt nur in dem Chunk, in dem er steht.
     * Im Vampirdorf gibt es keinen (die Gilde schickt niemanden zu Vampiren).
     */
    public void herald(VillageBuilder b, int x, int y, int z) {
        BlockPos pos = b.world(x, y, z);
        if (!b.inside(pos) || this.night()) {
            return;
        }
        VillageResidents.herald(b.level, pos, b.random);
    }

    /** Ein Wächter, der um {@code post} (Gebäude-Koordinaten) seine Runde geht; {@code archer}: Bogenschütze. */
    public void guard(VillageBuilder b, int x, int y, int z, boolean archer) {
        this.guard(b, x, y, z, archer, false);
    }

    /** Wie {@link #guard(VillageBuilder, int, int, int, boolean)}; mit {@code sentinel} ruft er den Eisenwächter des Dorfs. */
    public void guard(VillageBuilder b, int x, int y, int z, boolean archer, boolean sentinel) {
        BlockPos pos = b.world(x, y, z);
        // das Vampirdorf hat keine Wachen: Nachts gehen dort die Vampire um (siehe VampireEntity)
        if (!b.inside(pos) || this.night()) {
            return;
        }
        VillageResidents.guard(b.level, pos, archer, sentinel, this.center, this.villageName, b.random);
    }
}
