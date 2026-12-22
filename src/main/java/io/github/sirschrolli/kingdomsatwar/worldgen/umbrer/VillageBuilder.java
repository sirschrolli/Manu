package io.github.sirschrolli.kingdomsatwar.worldgen.umbrer;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;

/**
 * Baut ein Gebäude in eigenen Koordinaten: x nach rechts (Osten), y nach oben (0 = Fußboden), z nach hinten (Süden);
 * die Vorderseite mit der Tür liegt bei z = 0 und zeigt (ungedreht) nach Norden. Richtungen werden in diesem Rahmen
 * angegeben und beim Setzen mitgedreht. Gesetzt wird nur, was im aktuellen Chunk liegt – so kann jedes Bauteil Chunk
 * für Chunk gebaut werden und alle Teile passen zusammen. Zufall, der über mehrere Blöcke entscheidet, wird vorab aus
 * {@link #random} gezogen; Zufall je Block kommt aus {@link #chance}, damit jeder Chunk dasselbe Ergebnis erhält.
 */
public final class VillageBuilder {
    public final WorldGenLevel level;
    public final BoundingBox chunkBox;
    /** Ursprung (links vorne, Höhe des Fußbodens) in Weltkoordinaten. */
    public final BlockPos origin;
    public final Rotation rotation;
    public final RandomSource random;
    private final long seed;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    /** Zäune, Scheiben, Mauern …: ihre Verbindungen werden am Ende aus den Nachbarn berechnet. */
    private final List<BlockPos> shaped = new ArrayList<>();
    /** Treppen, deren Ecken sich wie im Spiel aus den Nachbarn ergeben ({@link #join}). */
    private final List<BlockPos> joined = new ArrayList<>();
    /** Zierrat, der Halt braucht (Ranken, Flechten, Schnee, Seegurken, Korallenfächer, Pflanzen) – wird am Ende geprüft. */
    private final List<BlockPos> fragile = new ArrayList<>();
    /** Leitern: Fehlt am Ende die Wand dahinter (ein Fenster, eine Strebe), wird sie aus dem Stoff darunter ergänzt. */
    private final List<BlockPos> ladders = new ArrayList<>();
    /** Laternen: Hat eine am Ende keinen Halt, hängt sie an einer Kette, steht auf dem Boden – oder fällt weg. */
    private final List<BlockPos> lanterns = new ArrayList<>();
    /** Tiefster und höchster Block, den dieses Gebäude in diesem Chunk gesetzt hat (dazwischen wird am Ende aufgeräumt). */
    private int lowest = Integer.MAX_VALUE;
    private int highest = Integer.MIN_VALUE;
    /** Chorus, den das Gebäude selbst gepflanzt hat: bleibt beim Aufräumen (sein Fuß steht vielleicht im Nachbarchunk). */
    private final java.util.Set<BlockPos> chorus = new java.util.HashSet<>();
    /**
     * Die Wesen des Gebäudes: Sie kommen erst am Ende in die Welt, wenn alle Blöcke dieses Chunks stehen – an einem freien
     * Platz (nicht in einer Wand, die erst nach ihnen gebaut wurde) und mit allem, was ihnen danach noch gegeben wurde
     * (in der Weltgenerierung wird ein Wesen beim Hinzufügen sofort gespeichert; späteres Ausrüsten ginge verloren).
     */
    private final List<net.minecraft.world.entity.Mob> mobs = new ArrayList<>();
    /**
     * Wo man vor dem Gebäude steht, um hineinzugehen (Gebäude-Koordinaten): vor der ersten Haustür bzw. am ersten Zugang
     * von der Straße. Die Bewohner nehmen diesen Platz als Zwischenziel, wenn sie von weit her heimkommen.
     */
    public @Nullable BlockPos entrance;

    public VillageBuilder(WorldGenLevel level, BoundingBox chunkBox, BlockPos origin, Rotation rotation, long seed) {
        this.level = level;
        this.chunkBox = chunkBox;
        this.origin = origin;
        this.rotation = rotation;
        this.seed = seed;
        this.random = RandomSource.create(seed);
        net.minecraft.world.level.dimension.DimensionType type = level.dimensionType();
        int top = type.hasCeiling() ? level.getMinY() + type.logicalHeight() - 5 : Integer.MAX_VALUE;
        this.ceiling = origin.getY() < top ? top : Integer.MAX_VALUE;
    }

    /** Unter einer Decke aus Grundgestein (Nether): Ab hier wird nichts mehr gesetzt – ein hoher Turm risse sonst ein Loch in die Decke (seit 1.0 Beta 17). */
    private final int ceiling;

    /** Bauplätze mit versetztem Ursprung (siehe {@link #shifted}); sie werden mit diesem zusammen abgeschlossen. */
    private final List<VillageBuilder> parts = new ArrayList<>();

    /**
     * Derselbe Bauplatz mit versetztem Ursprung (in eigenen Koordinaten) – für Teile eines Bauwerks, die auf einer anderen Höhe oder um eine
     * andere Mitte stehen (das Mausoleum über einer Gruft). {@link #finish} schließt ihn mit ab.
     */
    public VillageBuilder shifted(int x, int y, int z) {
        VillageBuilder part = new VillageBuilder(this.level, this.chunkBox, this.world(x, y, z), this.rotation, this.seed);
        this.parts.add(part);
        return part;
    }

    /** Weltposition eines Punktes in Gebäude-Koordinaten. */
    public BlockPos world(int x, int y, int z) {
        BlockPos local = new BlockPos(x, y, z).rotate(this.rotation);
        return this.origin.offset(local);
    }

    /** Eine Richtung im Gebäude-Rahmen als Weltrichtung. */
    public Direction worldDirection(Direction local) {
        return this.rotation.rotate(local);
    }

    public boolean inside(BlockPos pos) {
        return this.chunkBox.isInside(pos) && pos.getY() > this.level.getMinY() && pos.getY() < this.level.getMaxY() && pos.getY() < this.ceiling;
    }

    /** Liegt der Punkt (in Gebäude-Koordinaten) im aktuellen Chunk? */
    public boolean here(int x, int y, int z) {
        return this.inside(this.world(x, y, z));
    }

    /**
     * Die Treppe an dieser Stelle formt am Ende ihre Ecken nach den Nachbarn, wie beim Bauen von Hand (seit 1.0 Beta 17, für die gezeichneten
     * Häuser der Dörfer; Dächer, die der Bauhelfer selbst zieht, setzen ihre Ecken gleich richtig).
     */
    public void join(int x, int y, int z) {
        BlockPos pos = this.world(x, y, z);
        if (this.inside(pos)) {
            this.joined.add(pos);
        }
    }

    // =====================================================================================
    // Setzen
    // =====================================================================================

    /** Setzt einen Block (die Blickrichtung wird mitgedreht). */
    public void set(int x, int y, int z, BlockState state) {
        this.setWorld(this.world(x, y, z), state.rotate(this.rotation));
    }

    public void set(int x, int y, int z, Block block) {
        this.set(x, y, z, block.defaultBlockState());
    }

    /** Setzt einen Block in Weltkoordinaten (ohne Drehung), wenn er im aktuellen Chunk liegt. */
    public void setWorld(BlockPos pos, BlockState state) {
        if (this.inside(pos)) {
            // ein Trampelpfad unter einem festen Block würde beim nächsten Anstoß zu Erde: dann gleich Erde (unter Wänden,
            // Zelten, Fässern …) – in beiden Reihenfolgen, Pfad zuerst oder Block darüber zuerst
            BlockState place = state;
            if (state.getBlock() instanceof net.minecraft.world.level.block.PathBlock && coversPath(this.level.getBlockState(pos.above()))) {
                place = pathBase(state);
            } else if (coversPath(state)) {
                BlockPos below = pos.below();
                BlockState under = this.inside(below) ? this.level.getBlockState(below) : Blocks.AIR.defaultBlockState();
                if (under.getBlock() instanceof net.minecraft.world.level.block.PathBlock) {
                    this.level.setBlock(below, pathBase(under), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
            // wie bei der Weltgenerierung: keine Formänderungen der Nachbarn (sonst fielen in Tests und Vorführungen,
            // die direkt in die Welt bauen, Wandbanner und Fackeln ab, deren Halt erst ein später gebauter Chunk setzt)
            this.level.setBlock(pos, place, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            this.lowest = Math.min(this.lowest, pos.getY());
            this.highest = Math.max(this.highest, pos.getY());
            if (needsShape(place)) {
                this.shaped.add(pos.immutable());
            } else if (fragile(place)) {
                this.fragile.add(pos.immutable());
            } else if (place.getBlock() instanceof LadderBlock) {
                this.ladders.add(pos.immutable());
            } else if (place.getBlock() instanceof LanternBlock) {
                this.lanterns.add(pos.immutable());
            } else if (place.getBlock() instanceof net.minecraft.world.level.block.ChorusPlantBlock
                    || place.getBlock() instanceof net.minecraft.world.level.block.ChorusFlowerBlock) {
                this.chorus.add(pos.immutable());
            }
        }
    }

    /** Woraus ein Pfad getreten wurde (Trampelpfad: Erde, Schattenpfad: Schattenerde). */
    private static BlockState pathBase(BlockState path) {
        if (path.is(io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.SHADOW_PATH.get())) {
            return io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.SHADOW_SOIL.get().defaultBlockState();
        }
        return Blocks.DIRT.defaultBlockState();
    }

    /** Ließe {@code above} einen Trampelpfad darunter zu Erde werden (wie im Spiel: alles Feste außer Zauntoren)? */
    private static boolean coversPath(BlockState above) {
        return above.isSolid() && !(above.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock);
    }

    public BlockState get(int x, int y, int z) {
        BlockPos pos = this.world(x, y, z);
        return this.inside(pos) ? this.level.getBlockState(pos) : Blocks.AIR.defaultBlockState();
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                    this.set(x, y, z, state);
                }
            }
        }
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        this.fill(x0, y0, z0, x1, y1, z1, block.defaultBlockState());
    }

    public void air(int x0, int y0, int z0, int x1, int y1, int z1) {
        this.fill(x0, y0, z0, x1, y1, z1, Blocks.AIR.defaultBlockState());
    }

    /** Rahmen eines Rechtecks (nur der Rand) in einer Höhe. */
    public void ring(int x0, int z0, int x1, int z1, int y, BlockState state) {
        for (int x = x0; x <= x1; x++) {
            this.set(x, y, z0, state);
            this.set(x, y, z1, state);
        }
        for (int z = z0 + 1; z < z1; z++) {
            this.set(x0, y, z, state);
            this.set(x1, y, z, state);
        }
    }

    /** Fester Zufall je Block (unabhängig davon, in welchem Chunk gerade gebaut wird). */
    public boolean chance(int x, int y, int z, float probability) {
        return this.noise(x, y, z) < probability;
    }

    /** Ein fester Zufallswert 0..1 je Block. */
    public float noise(int x, int y, int z) {
        long h = this.seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 40) / (float) (1L << 24);
    }

    // =====================================================================================
    // Bauteile
    // =====================================================================================

    public static BlockState stairs(Block block, Direction facing, Half half) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half);
    }

    public static BlockState stairs(Block block, Direction facing, Half half, StairsShape shape) {
        return stairs(block, facing, half).setValue(StairBlock.SHAPE, shape);
    }

    public static BlockState slab(Block block, SlabType type) {
        return block.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    /** Tür (unten bei y, oben bei y + 1); {@code facing} ist die Richtung, in die man beim Hineingehen blickt. */
    public void door(int x, int y, int z, Block door, Direction facing) {
        BlockState state = door.defaultBlockState().setValue(DoorBlock.FACING, facing);
        this.set(x, y, z, state.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        this.set(x, y + 1, z, state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** Bett: Fußende bei (x, y, z), Kopfende ein Block weiter in Richtung {@code facing}. */
    public void bed(int x, int y, int z, Block bed, Direction facing) {
        BlockState state = bed.defaultBlockState().setValue(BedBlock.FACING, facing);
        this.set(x, y, z, state.setValue(BedBlock.PART, BedPart.FOOT));
        this.set(x + facing.getStepX(), y, z + facing.getStepZ(), state.setValue(BedBlock.PART, BedPart.HEAD));
    }

    /** Leiter von y0 bis y1; {@code facing} zeigt von der Wand weg in den Raum. */
    public void ladder(int x, int y0, int y1, int z, Direction facing) {
        BlockState state = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing);
        for (int y = y0; y <= y1; y++) {
            this.set(x, y, z, state);
        }
    }

    public void hangingLantern(int x, int y, int z, Block lantern) {
        this.hang(x, y, z, lantern.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /**
     * Hängt {@code state} (Laterne, Kronleuchter) bei (x, y, z) auf. Fehlt direkt darüber der Halt (offener Dachstuhl,
     * hohe Halle), hängt es an einer Kette vom nächsten Balken, Boden oder Dach herab – höchstens neun Glieder.
     */
    public void hang(int x, int y, int z, BlockState state) {
        int top = -1;               // der erste Block darüber (oder -1: nur Luft – das Dach kommt vielleicht erst noch)
        for (int yy = y + 1; yy <= y + 10; yy++) {
            BlockPos pos = this.world(x, yy, z);
            if (!this.inside(pos)) {
                break;
            }
            if (!this.level.getBlockState(pos).isAir()) {
                top = yy;
                break;
            }
        }
        // eine Kette bis zum Balken – auch bis ins Laub einer Krone (die Kette selbst braucht keinen Halt); was am Ende
        // trotzdem keinen Halt hat, richtet {@link #finish} (siehe {@link #fixLantern})
        for (int yy = y + 1; yy < top; yy++) {
            this.set(x, yy, z, Blocks.IRON_CHAIN.defaultBlockState());
        }
        this.set(x, y, z, state);
    }

    /** Nur für den Spieltest {@code castle_roofs}: Schließen die Dächer die Lücke unter der Traufe (sonst wie bis 1.0 Beta 10)? */
    public static volatile boolean sealRoofs = true;

    /**
     * Schließt die Lücke zwischen Mauer und Dach (seit 1.0 Beta 11, beim Testen gefunden: in den Burgen der Reiche saß das Dach
     * mancher Gebäude einen Block zu hoch, und unter Traufe und Giebel blieb ringsum ein Schlitz). Ist an der Stelle (Gebäude-
     * Koordinaten) Luft, während darunter die Mauer mit einem vollen Block endet, wächst die Mauer um diesen Block – aus demselben
     * Block wie ihre oberste Reihe. Offene Seiten (darunter keine Mauer), Fenster und Türen bleiben, wie sie sind.
     */
    private void seal(int x, int y, int z) {
        BlockPos pos = this.world(x, y, z);
        if (!sealRoofs || !this.inside(pos) || !this.inside(pos.below()) || !this.level.getBlockState(pos).isAir()) {
            return;
        }
        BlockState wall = this.level.getBlockState(pos.below());
        if (wall.isCollisionShapeFullBlock(this.level, pos.below()) && !wall.hasBlockEntity()
                && !(wall.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock)) {
            this.level.setBlock(pos, wall, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Die Mauerkrone unter der untersten Reihe eines Satteldachs (Wände bei x0/x1, Giebel bei z0/z1 – oder entlang x vertauscht):
     * Sie muss auf Traufhöhe {@code y} reichen, sonst bleibt dort ein Schlitz ({@link #seal}).
     */
    private void sealEaves(int x0, int x1, int z0, int z1, int y) {
        for (int z = z0; z <= z1; z++) {
            this.seal(x0, y, z);
            this.seal(x1, y, z);
        }
        for (int x = x0 + 1; x < x1; x++) {
            this.seal(x, y, z0);
            this.seal(x, y, z1);
        }
    }

    /**
     * Wie {@link #sealEaves} für ein Walmdach mit Überstand ({@link #hipRoof}: der äußerste Ring liegt auf Höhe y vor der Mauer,
     * der zweite auf y + 1 auf ihr): Die Mauer unter dem zweiten Ring muss auf Höhe y reichen. Nur wo unter dem äußersten Ring
     * nichts ist (er also wirklich übersteht) – sitzt das Dach ohne Überstand auf der Mauer, liegt unter dem zweiten Ring schon
     * der Dachraum.
     */
    private void sealHip(int x0, int z0, int x1, int z1, int y) {
        int xa = x0 + 1;
        int xb = x1 - 1;
        int za = z0 + 1;
        int zb = z1 - 1;
        if (xa >= xb || za >= zb || !sealRoofs) {
            return;
        }
        // Steht der äußerste Ring über (unter ihm keine Mauer)? Entschieden für das ganze Dach nach den Stellen in diesem Chunk – liegt
        // keine davon hier (das Dach streift den Chunk nur), nach dem, was gleich nebenan schon steht (nur einen Block weit: so weit
        // darf man beim Erzeugen der Welt hinüberschauen). Als Mauer zählt nur ein voller Block: Liegt unter dem Überstand eine
        // Dachstufe oder die Firstplatte eines anderen Dachs (der Glockenturm der Kapelle sitzt auf deren First), steht er trotzdem
        // über; bei Gleichstand wird abgedichtet (das schadet nie: es füllt nur Luft über einem vollen Block unter dem zweiten Ring)
        int open = 0;
        int closed = 0;
        int openNear = 0;
        int closedNear = 0;
        for (int x = xa; x <= xb; x++) {
            for (int z = za; z <= zb; z++) {
                if (x != xa && x != xb && z != za && z != zb || !this.here(x, y, z)) {
                    continue;
                }
                int ox = x == xa ? x0 : x == xb ? x1 : x;
                int oz = z == za ? z0 : z == zb ? z1 : z;
                BlockPos out = this.world(ox, y - 1, oz);
                boolean air = !this.level.getBlockState(out).isCollisionShapeFullBlock(this.level, out);
                if (this.inside(out)) {
                    if (air) {
                        open++;
                    } else {
                        closed++;
                    }
                } else if (air) {
                    openNear++;
                } else {
                    closedNear++;
                }
            }
        }
        boolean overhang = open + closed > 0 ? open >= closed : openNear >= closedNear;
        if (!overhang) {
            return;
        }
        for (int x = xa; x <= xb; x++) {
            for (int z = za; z <= zb; z++) {
                if (x == xa || x == xb || z == za || z == zb) {
                    this.seal(x, y, z);
                }
            }
        }
    }

    /**
     * Satteldach mit First entlang z (Giebel vorne bei z0 und hinten bei z1), Wände bei x0 und x1, Traufe auf Höhe y.
     * Das Dach steht vorne und hinten einen Block über; die Giebeldreiecke werden mit {@code gable} gefüllt, der First
     * aus {@code ridge} mit einer Stufe {@code cap} darauf. Die Mauern reichen bis auf Höhe y (endet eine einen Block tiefer,
     * wächst sie mit, siehe {@link #seal}).
     */
    public void gableAlongZ(int x0, int x1, int z0, int z1, int y, Block stairs, BlockState ridge, BlockState cap, BlockState gable) {
        this.sealEaves(x0, x1, z0, z1, y);
        for (int i = 0; ; i++) {
            int left = x0 - 1 + i;
            int right = x1 + 1 - i;
            int h = y + i;
            if (left > right) {
                break;
            }
            if (left == right) {
                for (int z = z0 - 1; z <= z1 + 1; z++) {
                    this.set(left, h - 1, z, ridge);
                    this.set(left, h, z, cap);
                }
                break;
            }
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                this.set(left, h, z, stairs(stairs, Direction.EAST, Half.BOTTOM));
                this.set(right, h, z, stairs(stairs, Direction.WEST, Half.BOTTOM));
            }
            if (i >= 1) {
                for (int x = left + 1; x < right; x++) {
                    this.set(x, h, z0, gable);
                    this.set(x, h, z1, gable);
                }
            }
        }
    }

    /** Satteldach mit First entlang x (Traufen vorne und hinten, Giebel links bei x0 und rechts bei x1). */
    public void gableAlongX(int x0, int x1, int z0, int z1, int y, Block stairs, BlockState ridge, BlockState cap, BlockState gable) {
        this.sealEaves(x0, x1, z0, z1, y);
        for (int i = 0; ; i++) {
            int front = z0 - 1 + i;
            int back = z1 + 1 - i;
            int h = y + i;
            if (front > back) {
                break;
            }
            if (front == back) {
                for (int x = x0 - 1; x <= x1 + 1; x++) {
                    this.set(x, h - 1, front, ridge);
                    this.set(x, h, front, cap);
                }
                break;
            }
            for (int x = x0 - 1; x <= x1 + 1; x++) {
                this.set(x, h, front, stairs(stairs, Direction.SOUTH, Half.BOTTOM));
                this.set(x, h, back, stairs(stairs, Direction.NORTH, Half.BOTTOM));
            }
            if (i >= 1) {
                for (int z = front + 1; z < back; z++) {
                    this.set(x0, h, z, gable);
                    this.set(x1, h, z, gable);
                }
            }
        }
    }

    /**
     * Walm- bzw. Zeltdach über dem Rechteck (x0..x1, z0..z1) ab Höhe y: Ring für Ring nach innen, die Ecken als
     * Außenecken. Bleibt eine Linie oder ein Punkt übrig, kommt dort {@code top} hin. Gibt die Höhe der Spitze zurück.
     */
    public int hipRoof(int x0, int z0, int x1, int z1, int y, Block stairs, BlockState top) {
        this.sealHip(x0, z0, x1, z1, y);
        for (int k = 0; ; k++) {
            int xa = x0 + k;
            int xb = x1 - k;
            int za = z0 + k;
            int zb = z1 - k;
            int h = y + k;
            if (xa > xb || za > zb) {
                return h - 1;
            }
            if (xa == xb || za == zb) {
                this.fill(xa, h, za, xb, h, zb, top);
                return h;
            }
            for (int x = xa + 1; x < xb; x++) {
                this.set(x, h, za, stairs(stairs, Direction.SOUTH, Half.BOTTOM));
                this.set(x, h, zb, stairs(stairs, Direction.NORTH, Half.BOTTOM));
            }
            for (int z = za + 1; z < zb; z++) {
                this.set(xa, h, z, stairs(stairs, Direction.EAST, Half.BOTTOM));
                this.set(xb, h, z, stairs(stairs, Direction.WEST, Half.BOTTOM));
            }
            this.set(xa, h, za, stairs(stairs, Direction.SOUTH, Half.BOTTOM, StairsShape.OUTER_LEFT));
            this.set(xb, h, za, stairs(stairs, Direction.SOUTH, Half.BOTTOM, StairsShape.OUTER_RIGHT));
            this.set(xa, h, zb, stairs(stairs, Direction.NORTH, Half.BOTTOM, StairsShape.OUTER_RIGHT));
            this.set(xb, h, zb, stairs(stairs, Direction.NORTH, Half.BOTTOM, StairsShape.OUTER_LEFT));
        }
    }

    /**
     * Steiles Kegeldach (seit 1.0 Beta 12, wie an den Burgen; doppelt so steil wie ein gewöhnliches und ohne Löcher): Ring um
     * Ring einen Block nach innen, je Ring eine Schicht volle Blöcke und darauf Dachtreppen (an den Außenecken des Rings
     * Ecktreppen). Der unterste Ring ist breiter und deckt die Mauer darunter; der letzte ist voll, darauf sitzt die Spitze (ein
     * Ring unter einem Block Halbmesser wäre nur noch die Mitte mit einer schiefen Treppe). Gibt die Höhe der Spitze zurück.
     */
    public int cone(int cx, int cz, int y0, double r0, BlockState full, Block stairs) {
        int y = y0;
        for (double r = r0; r >= 1.0; r -= 1.0) {
            double inner = y == y0 ? r - 2.2 : r < 2.0 ? -1.0 : r - 1.5;
            int reach = (int) Math.ceil(r);
            for (int x = cx - reach; x <= cx + reach; x++) {
                for (int z = cz - reach; z <= cz + reach; z++) {
                    double d = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
                    if (d > r || d <= inner) {
                        continue;
                    }
                    this.set(x, y, z, full);
                    this.set(x, y + 1, z, d > r - 1.0 ? ringStair(stairs, Half.BOTTOM, x - cx, z - cz, r) : full);
                }
            }
            y += 2;
        }
        this.set(cx, y, cz, full);
        return y;
    }

    /**
     * Steiles Zeltdach über dem Rechteck (x0..x1, z0..z1) ab Höhe y (seit 1.0 Beta 12): jeder Ring steigt um zwei Blöcke, unten
     * voll, oben die Treppe; bleibt eine Linie oder ein Punkt übrig, zwei Blöcke hoch voll. Gibt die Höhe der Spitze zurück.
     */
    public int spire(int x0, int z0, int x1, int z1, int y, BlockState full, Block stairs) {
        for (int k = 0; ; k++) {
            int xa = x0 + k;
            int xb = x1 - k;
            int za = z0 + k;
            int zb = z1 - k;
            int h = y + 2 * k;
            if (xa > xb || za > zb) {
                return h - 1;
            }
            if (xa == xb || za == zb) {
                this.fill(xa, h, za, xb, h + 1, zb, full);
                return h + 1;
            }
            for (int x = xa; x <= xb; x++) {
                for (int z = za; z <= zb; z++) {
                    if (x == xa || x == xb || z == za || z == zb) {
                        this.set(x, h, z, full);
                    }
                }
            }
            for (int x = xa + 1; x < xb; x++) {
                this.set(x, h + 1, za, stairs(stairs, Direction.SOUTH, Half.BOTTOM));
                this.set(x, h + 1, zb, stairs(stairs, Direction.NORTH, Half.BOTTOM));
            }
            for (int z = za + 1; z < zb; z++) {
                this.set(xa, h + 1, z, stairs(stairs, Direction.EAST, Half.BOTTOM));
                this.set(xb, h + 1, z, stairs(stairs, Direction.WEST, Half.BOTTOM));
            }
            this.set(xa, h + 1, za, stairs(stairs, Direction.SOUTH, Half.BOTTOM, StairsShape.OUTER_LEFT));
            this.set(xb, h + 1, za, stairs(stairs, Direction.SOUTH, Half.BOTTOM, StairsShape.OUTER_RIGHT));
            this.set(xa, h + 1, zb, stairs(stairs, Direction.NORTH, Half.BOTTOM, StairsShape.OUTER_RIGHT));
            this.set(xb, h + 1, zb, stairs(stairs, Direction.NORTH, Half.BOTTOM, StairsShape.OUTER_LEFT));
        }
    }

    /**
     * Eine Treppe im Ring (Radius {@code r}) um eine Mitte, an der Stelle {@code dx}/{@code dz}: die hohe Seite zur Mitte; wo der
     * Ring nach beiden Seiten endet (eine Außenecke), eine Ecktreppe. Halb {@code TOP}: als Kragstein (umgedreht).
     */
    public static BlockState ringStair(Block stairs, Half half, int dx, int dz, double r) {
        Direction inX = dx > 0 ? Direction.WEST : Direction.EAST;
        Direction inZ = dz > 0 ? Direction.NORTH : Direction.SOUTH;
        boolean outX = dx != 0 && Math.sqrt((dx + Integer.signum(dx)) * (double) (dx + Integer.signum(dx)) + dz * (double) dz) > r;
        boolean outZ = dz != 0 && Math.sqrt(dx * (double) dx + (dz + Integer.signum(dz)) * (double) (dz + Integer.signum(dz))) > r;
        if (outX && outZ) {
            Direction facing = Math.abs(dx) >= Math.abs(dz) ? inX : inZ;
            Direction other = facing == inX ? inZ : inX;
            return stairs(stairs, facing, half, other == facing.getCounterClockWise() ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT);
        }
        Direction facing = outX ? inX : outZ ? inZ : Math.abs(dx) >= Math.abs(dz) ? inX : inZ;
        return stairs(stairs, facing, half);
    }

    // =====================================================================================
    // Gelände
    // =====================================================================================

    /**
     * Fundament: unter der Grundfläche bis zum Gelände auffüllen (Rand aus {@code edge}, innen {@code inner}); darüber bis
     * {@code clear} Blöcke hoch alles freiräumen (auch Bäume und Pflanzen).
     */
    public void foundation(int x0, int z0, int x1, int z1, BlockState edge, BlockState inner, int clear) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                this.column(x, z, rim ? edge : inner, clear);
            }
        }
    }

    /**
     * Eine Säule des Fundaments: darunter auffüllen, darüber freiräumen. Wie {@link #setWorld} ohne Formänderungen der Nachbarn:
     * Sonst risse das Freiräumen einer Mauersäule, die erst dieser Chunk baut, ein Wandbanner im schon gebauten Nachbarchunk mit
     * ab (in Tests und Vorführungen, die direkt in die Welt bauen; so fehlte manchmal das Reichsbanner hinter dem Thron).
     */
    public void column(int x, int z, BlockState fill, int clear) {
        BlockPos top = this.world(x, 0, z);
        if (!this.chunkBox.isInside(top.getX(), this.chunkBox.minY(), top.getZ())) {
            return;
        }
        for (int y = -1; y > -24; y--) {
            this.cursor.set(top.getX(), top.getY() + y, top.getZ());
            BlockState old = this.level.getBlockState(this.cursor);
            if (y < -1 && isSolidGround(old)) {
                break;
            }
            this.level.setBlock(this.cursor, fill, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (int y = 0; y < clear; y++) {
            this.cursor.set(top.getX(), top.getY() + y, top.getZ());
            if (!this.level.getBlockState(this.cursor).isAir()) {
                this.level.setBlock(this.cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    public static boolean isSolidGround(BlockState state) {
        return state.isSolidRender() && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES);
    }

    /** Truhe (oder Fass) mit Beute aus der Tabelle (eigener Zufall je Truhe, damit alle Chunks gleich bauen). */
    public void chest(int x, int y, int z, BlockState state, ResourceKey<LootTable> loot) {
        BlockPos pos = this.world(x, y, z);
        if (this.inside(pos)) {
            this.level.setBlock(pos, state.rotate(this.rotation), Block.UPDATE_CLIENTS);
            RandomizableContainer.setBlockEntityLootTable(this.level, RandomSource.create(pos.asLong() ^ this.seed), pos, loot);
            BlockPos below = pos.below();
            if (coversPath(state) && this.inside(below) && this.level.getBlockState(below).is(Blocks.DIRT_PATH)) {
                this.level.setBlock(below, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    // =====================================================================================
    // Abschluss
    // =====================================================================================

    private static boolean fragile(BlockState state) {
        Block block = state.getBlock();
        return block instanceof net.minecraft.world.level.block.VineBlock || block instanceof net.minecraft.world.level.block.MultifaceBlock
                || block instanceof net.minecraft.world.level.block.SnowLayerBlock || block instanceof net.minecraft.world.level.block.SeaPickleBlock
                || block instanceof net.minecraft.world.level.block.BaseCoralWallFanBlock || block instanceof net.minecraft.world.level.block.VegetationBlock;
    }

    private static boolean needsShape(BlockState state) {
        Block block = state.getBlock();
        return block instanceof CrossCollisionBlock || block instanceof WallBlock || block instanceof FenceGateBlock;
    }

    /**
     * Verbindet Zäune, Scheiben und Mauern mit ihren Nachbarn – auch mit denen jenseits der Chunkgrenze, die schon
     * stehen (die Nachbarn dort werden mit angepasst; später gebaute Chunks passen sich selbst an).
     */
    public void finish() {
        this.parts.forEach(VillageBuilder::finish);
        this.parts.clear();
        BlockPos.MutableBlockPos neighbour = new BlockPos.MutableBlockPos();
        for (BlockPos pos : this.shaped) {
            this.reshape(pos);
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                neighbour.setWithOffset(pos, dir);
                if (!this.chunkBox.isInside(neighbour) && needsShape(this.level.getBlockState(neighbour))) {
                    this.reshape(neighbour.immutable());
                }
            }
        }
        this.shaped.clear();
        for (BlockPos pos : this.joined) {
            this.reshape(pos);
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                neighbour.setWithOffset(pos, dir);
                if (!this.chunkBox.isInside(neighbour) && this.level.getBlockState(neighbour).getBlock() instanceof StairBlock) {
                    this.reshape(neighbour.immutable());
                }
            }
        }
        this.joined.clear();
        this.joinBorders();
        // Zierrat ohne Halt fiele im Spiel beim nächsten Anstoß ab (und läge als Gegenstand herum): gleich weg damit. Geprüft wird
        // nur, was ganz innerhalb dieses Chunks liegt – jenseits der Grenze steht der Halt vielleicht erst, wenn der Nachbar baut.
        for (BlockPos pos : this.fragile) {
            if (pos.getX() <= this.chunkBox.minX() || pos.getX() >= this.chunkBox.maxX() || pos.getZ() <= this.chunkBox.minZ()
                    || pos.getZ() >= this.chunkBox.maxZ() || pos.getY() <= this.chunkBox.minY() || pos.getY() >= this.chunkBox.maxY()) {
                continue;
            }
            BlockState state = this.level.getBlockState(pos);
            if (fragile(state) && !state.canSurvive(this.level, pos)) {
                this.level.setBlock(pos, state.getFluidState().createLegacyBlock(), Block.UPDATE_CLIENTS);
            }
        }
        this.fragile.clear();
        for (BlockPos pos : this.ladders) {
            this.backLadder(pos);
        }
        this.ladders.clear();
        for (BlockPos pos : this.lanterns) {
            this.fixLantern(pos);
        }
        this.lanterns.clear();
        this.settle();
        for (net.minecraft.world.entity.Mob mob : this.mobs) {
            this.makeRoom(mob);
            this.level.addFreshEntityWithPassengers(mob);
        }
        this.mobs.clear();
    }

    /**
     * Zäune, Scheiben und Mauern gleich jenseits der Chunkgrenze, die schon stehen, verbinden sich mit allem, was dieser Chunk gerade gebaut
     * hat – auch mit festen Wänden und Pfosten (seit 1.0 Beta 17: vorher hing an jeder Chunkgrenze die Fensterscheibe lose neben der Wand,
     * weil nur Zäune und Scheiben selbst ihre Nachbarn anstießen).
     */
    private void joinBorders() {
        BoundingBox box = this.chunkBox;
        for (int y = this.lowest; y <= this.highest; y++) {
            for (int x = box.minX(); x <= box.maxX(); x++) {
                this.joinBorder(x, y, box.minZ() - 1);
                this.joinBorder(x, y, box.maxZ() + 1);
            }
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                this.joinBorder(box.minX() - 1, y, z);
                this.joinBorder(box.maxX() + 1, y, z);
            }
        }
    }

    /** (Weltkoordinaten, anders als {@link #join}) */
    private void joinBorder(int x, int y, int z) {
        if (needsShape(this.level.getBlockState(this.cursor.set(x, y, z)))) {
            this.reshape(this.cursor.immutable());
        }
    }

    /** Gibt einer Leiter ohne Halt eine Wand: den nächsten vollen Block derselben Säule (darunter oder darüber), kopiert. */
    private void backLadder(BlockPos pos) {
        BlockState state = this.level.getBlockState(pos);
        if (!(state.getBlock() instanceof LadderBlock) || state.canSurvive(this.level, pos)) {
            return;
        }
        BlockPos support = pos.relative(state.getValue(LadderBlock.FACING).getOpposite());
        BlockState current = this.inside(support) ? this.level.getBlockState(support) : Blocks.BEDROCK.defaultBlockState();
        if (current.isSolidRender() || current.hasBlockEntity() || current.getBlock() instanceof DoorBlock || current.getBlock() instanceof BedBlock) {
            return;     // außerhalb des Chunks, schon fest – oder etwas, das nicht weichen darf (Tür, Bett, Truhe)
        }
        for (int d = 1; d <= 4; d++) {
            for (BlockPos q : new BlockPos[] {support.below(d), support.above(d)}) {
                BlockState material = this.level.getBlockState(q);
                if (material.isSolidRender() && !material.hasBlockEntity() && !(material.getBlock() instanceof net.minecraft.world.level.block.FallingBlock)) {
                    this.level.setBlock(support, material, Block.UPDATE_CLIENTS);
                    return;
                }
            }
        }
    }

    /**
     * Eine Laterne ohne Halt: Hängend bekommt sie eine Kette bis zum nächsten Block darüber (auch Laub), stehend hängt sie
     * sich an die Decke, wenn eine da ist; sonst steht bzw. hängt sie andersherum – und wenn gar nichts hält, fällt sie weg
     * (in der Luft stünde sie nur, bis sie der nächste Anstoß herunterwirft).
     */
    private void fixLantern(BlockPos pos) {
        BlockState state = this.level.getBlockState(pos);
        if (!(state.getBlock() instanceof LanternBlock) || state.canSurvive(this.level, pos)) {
            return;
        }
        BlockState flipped = state.setValue(LanternBlock.HANGING, !state.getValue(LanternBlock.HANGING));
        if (state.getValue(LanternBlock.HANGING)) {
            int top = -1;
            for (int d = 1; d <= 10; d++) {
                BlockPos up = pos.above(d);
                if (!this.inside(up)) {
                    break;
                }
                if (!this.level.getBlockState(up).isAir()) {
                    top = d;
                    break;
                }
            }
            if (top > 1) {
                for (int d = 1; d < top; d++) {
                    this.level.setBlock(pos.above(d), Blocks.IRON_CHAIN.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                return;
            }
        }
        if (flipped.canSurvive(this.level, pos)) {
            this.level.setBlock(pos, flipped, Block.UPDATE_CLIENTS);
        } else {
            this.level.setBlock(pos, state.getFluidState().createLegacyBlock(), Block.UPDATE_CLIENTS);
        }
    }

    /** Ein Wesen des Gebäudes: Es erscheint am Ende des Chunks (siehe {@link #mobs}). */
    public void spawn(net.minecraft.world.entity.Mob mob) {
        this.mobs.add(mob);
    }

    /**
     * Räumt auf, was das Gebäude haltlos gemacht hat – im Chunk und am Rand der Nachbarn (siehe {@link
     * io.github.sirschrolli.kingdomsatwar.worldgen.Settle}): Gras und Blumen auf Steinboden oder über Luft, Seetang ohne
     * Fuß, Flechten ohne Wand, Pilze in der Sonne, schwebenden Chorus … Bauwerke, die nach dem Bewuchs gebaut werden, räumen
     * so auch den Bewuchs des Geländes auf, dem sie den Boden genommen haben.
     */
    private void settle() {
        if (this.lowest <= this.highest) {
            io.github.sirschrolli.kingdomsatwar.worldgen.Settle.run(this.level, this.chunkBox, this.lowest, this.highest, this.chorus);
        }
        this.chorus.clear();
    }

    /**
     * Steckt ein Wesen in Blöcken (eine Wand, ein Zaun, ein Heuballen, die Decke über einem großen Wesen), sucht es sich den
     * nächsten freien Platz mit Boden unter den Füßen – erst gleich darüber, dann ringsum, höchstens fünf Blöcke weit, und nur
     * in diesem Chunk. Shulker sitzen absichtlich an ihrem Block.
     */
    private void makeRoom(net.minecraft.world.entity.Mob mob) {
        if (mob instanceof net.minecraft.world.entity.monster.Shulker) {
            return;
        }
        net.minecraft.world.phys.AABB box = mob.getBoundingBox();
        if (!this.blocked(mob, box)) {
            return;
        }
        BlockPos start = mob.blockPosition();
        int[][] first = {{0, 1, 0}, {0, 2, 0}};
        for (int[] d : first) {
            if (this.tryMove(mob, box, start, d[0], d[1], d[2])) {
                return;
            }
        }
        for (int r = 1; r <= 5; r++) {
            for (int dy : new int[] {0, 1, -1}) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) == r && this.tryMove(mob, box, start, dx, dy, dz)) {
                            return;
                        }
                    }
                }
            }
        }
    }

    private boolean tryMove(net.minecraft.world.entity.Mob mob, net.minecraft.world.phys.AABB box, BlockPos start, int dx, int dy, int dz) {
        BlockPos at = start.offset(dx, dy, dz);
        if (!this.inside(at)) {
            return false;
        }
        net.minecraft.world.phys.AABB moved = box.move(dx, dy, dz);
        if (this.blocked(mob, moved)) {
            return false;
        }
        BlockPos below = at.below();
        boolean footing = !this.level.getBlockState(below).getCollisionShape(this.level, below).isEmpty() || !this.level.getFluidState(at).isEmpty()
                || mob.isNoGravity();
        if (!footing) {
            return false;
        }
        mob.snapTo(mob.getX() + dx, mob.getY() + dy, mob.getZ() + dz, mob.getYRot(), mob.getXRot());
        return true;
    }

    /** Ragt {@code box} in feste Blöcke (oder, für Wesen, die brennen, in Lava)? */
    private boolean blocked(net.minecraft.world.entity.Mob mob, net.minecraft.world.phys.AABB box) {
        net.minecraft.world.phys.AABB inner = box.deflate(1.0E-3);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = net.minecraft.util.Mth.floor(inner.minX); x <= net.minecraft.util.Mth.floor(inner.maxX); x++) {
            for (int y = net.minecraft.util.Mth.floor(inner.minY); y <= net.minecraft.util.Mth.floor(inner.maxY); y++) {
                for (int z = net.minecraft.util.Mth.floor(inner.minZ); z <= net.minecraft.util.Mth.floor(inner.maxZ); z++) {
                    BlockState state = this.level.getBlockState(p.set(x, y, z));
                    if (state.isAir()) {
                        continue;
                    }
                    if (!mob.fireImmune() && state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) {
                        return true;
                    }
                    for (net.minecraft.world.phys.AABB part : state.getCollisionShape(this.level, p).toAabbs()) {
                        if (part.move(x, y, z).intersects(inner)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private void reshape(BlockPos pos) {
        BlockState state = this.level.getBlockState(pos);
        BlockState shaped = Block.updateFromNeighbourShapes(state, this.level, pos);
        if (shaped != state) {
            this.level.setBlock(pos, shaped, Block.UPDATE_CLIENTS);
        }
    }
}
