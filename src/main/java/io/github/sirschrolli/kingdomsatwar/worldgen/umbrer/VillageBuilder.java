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
    /** Zierrat, der Halt braucht (Ranken, Flechten, Schnee, Seegurken, Korallenfächer, Pflanzen) – wird am Ende geprüft. */
    private final List<BlockPos> fragile = new ArrayList<>();
    /** Leitern: Fehlt am Ende die Wand dahinter (ein Fenster, eine Strebe), wird sie aus dem Stoff darunter ergänzt. */
    private final List<BlockPos> ladders = new ArrayList<>();
    /** Laternen: Hat eine am Ende keinen Halt, hängt sie an einer Kette, steht auf dem Boden – oder fällt weg. */
    private final List<BlockPos> lanterns = new ArrayList<>();
    /** Tiefster und höchster Block, den dieses Gebäude in diesem Chunk gesetzt hat (dazwischen wird am Ende aufgeräumt). */
    private int lowest = Integer.MAX_VALUE;
    private int highest = Integer.MIN_VALUE;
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
        return this.chunkBox.isInside(pos) && pos.getY() > this.level.getMinY() && pos.getY() < this.level.getMaxY();
    }

    /** Liegt der Punkt (in Gebäude-Koordinaten) im aktuellen Chunk? */
    public boolean here(int x, int y, int z) {
        return this.inside(this.world(x, y, z));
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

    /**
     * Satteldach mit First entlang z (Giebel vorne bei z0 und hinten bei z1), Wände bei x0 und x1, Traufe auf Höhe y.
     * Das Dach steht vorne und hinten einen Block über; die Giebeldreiecke werden mit {@code gable} gefüllt, der First
     * aus {@code ridge} mit einer Stufe {@code cap} darauf.
     */
    public void gableAlongZ(int x0, int x1, int z0, int z1, int y, Block stairs, BlockState ridge, BlockState cap, BlockState gable) {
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

    /** Eine Säule des Fundaments: darunter auffüllen, darüber freiräumen. */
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
            this.level.setBlock(this.cursor, fill, Block.UPDATE_CLIENTS);
        }
        for (int y = 0; y < clear; y++) {
            this.cursor.set(top.getX(), top.getY() + y, top.getZ());
            if (!this.level.getBlockState(this.cursor).isAir()) {
                this.level.setBlock(this.cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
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

    /** Was ohne Halt nicht bleiben kann und darum verschwindet, wenn das Gebäude ihm den Halt genommen hat. */
    private static boolean loose(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof net.minecraft.world.level.block.MushroomBlock || block instanceof net.minecraft.world.level.block.CropBlock
                || block instanceof net.minecraft.world.level.block.StemBlock) {
            return false;       // hängen (auch) am Licht – das gibt es beim Bauen noch nicht
        }
        return block instanceof net.minecraft.world.level.block.VegetationBlock || block instanceof net.minecraft.world.level.block.GrowingPlantBlock
                || block instanceof net.minecraft.world.level.block.VineBlock || block instanceof net.minecraft.world.level.block.MultifaceBlock
                || block instanceof net.minecraft.world.level.block.SnowLayerBlock || block instanceof net.minecraft.world.level.block.CarpetBlock
                || block instanceof net.minecraft.world.level.block.SeaPickleBlock || block instanceof net.minecraft.world.level.block.BaseCoralPlantTypeBlock
                || block instanceof net.minecraft.world.level.block.CactusBlock || block instanceof net.minecraft.world.level.block.SugarCaneBlock;
    }

    /** Hängt seitlich (sein Halt kann jenseits der Chunkgrenze liegen)? */
    private static boolean sideways(BlockState state) {
        Block block = state.getBlock();
        return block instanceof net.minecraft.world.level.block.VineBlock || block instanceof net.minecraft.world.level.block.MultifaceBlock
                || block instanceof net.minecraft.world.level.block.BaseCoralWallFanBlock;
    }

    /**
     * Räumt auf, was das Gebäude haltlos gemacht hat: Gras und Blumen auf Steinboden oder über Luft, Seetang, dessen Fuß
     * weggeräumt wurde (samt dem ganzen Strang darüber), Ranken ohne Decke, Teppiche und Schnee über Luft. Bauwerke, die nach
     * dem Bewuchs gebaut werden, räumen so auch den Bewuchs des Geländes auf, dem sie den Boden genommen haben. Seitlich
     * Hängendes bleibt am Chunkrand stehen – sein Halt kommt vielleicht erst mit dem Nachbarn.
     */
    private void settle() {
        if (this.lowest > this.highest) {
            return;
        }
        int y0 = Math.max(this.level.getMinY(), this.lowest - 1);
        int y1 = Math.min(this.level.getMaxY() - 1, this.highest + 1);
        java.util.ArrayDeque<BlockPos> work = new java.util.ArrayDeque<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = this.chunkBox.minX(); x <= this.chunkBox.maxX(); x++) {
            for (int z = this.chunkBox.minZ(); z <= this.chunkBox.maxZ(); z++) {
                for (int y = y0; y <= y1; y++) {
                    if (loose(this.level.getBlockState(p.set(x, y, z)))) {
                        work.add(p.immutable());
                    }
                }
            }
        }
        int removed = 0;
        while (!work.isEmpty() && removed < 16384) {
            BlockPos pos = work.poll();
            if (!this.inside(pos)) {
                continue;
            }
            BlockState state = this.level.getBlockState(pos);
            if (!loose(state) || state.canSurvive(this.level, pos)) {
                continue;
            }
            if (sideways(state) && (pos.getX() == this.chunkBox.minX() || pos.getX() == this.chunkBox.maxX()
                    || pos.getZ() == this.chunkBox.minZ() || pos.getZ() == this.chunkBox.maxZ())) {
                continue;
            }
            this.level.setBlock(pos, state.getFluidState().createLegacyBlock(), Block.UPDATE_CLIENTS);
            removed++;
            for (Direction dir : Direction.values()) {
                work.add(pos.relative(dir));      // der Strang darüber, die obere Hälfte, die Ranke darunter …
            }
        }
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
