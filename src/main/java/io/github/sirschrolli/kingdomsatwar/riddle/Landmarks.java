package io.github.sirschrolli.kingdomsatwar.riddle;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Riddles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Baut die Orte einer Rätselkarte (seit 2.6.0), jeweils auf dem Boden, wie er dort ist:
 * <ul>
 *   <li><b>Steinmann</b> – ein Kegel aus Bruch- und Moossteinen, der nach außen in flachen Stufen ausläuft; obenauf der Rätselstein
 *   und ein schmaler Stein als Spitze, ringsum ein paar Kiesel;</li>
 *   <li><b>Steinkreis</b> – acht graue Steine im Ring, manche bemoost, in der Mitte der Rätselstein;</li>
 *   <li><b>toter Baum</b> – ein kahler, grauer Stamm (Akazienholz) mit drei verdorrten Ästen, an ihren Enden dürre Zweige und
 *   Reisig, an seinem Fuß zwischen den Wurzeln der Rätselstein, ringsum dürrer Boden;</li>
 *   <li><b>Weglaterne</b> – ein Pfahl aus Fichtenholz auf einem kleinen Sockel, an seinem Arm eine Laterne, davor der Rätselstein
 *   und ein paar Blumen;</li>
 *   <li><b>Schatz</b> – eine Truhe zwei Spaten tief unter einem X aus grober Erde.</li>
 * </ul>
 */
public final class Landmarks {
    private Landmarks() {}

    private static final Block[] CAIRN_STONES = {Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.STONE};
    private static final Block[] CAIRN_STAIRS = {Blocks.COBBLESTONE_STAIRS, Blocks.MOSSY_COBBLESTONE_STAIRS, Blocks.STONE_STAIRS};
    private static final Block[] CAIRN_SLABS = {Blocks.COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_SLAB, Blocks.STONE_SLAB};

    public static void build(ServerLevel level, RiddleSites.Site site) {
        RandomSource random = RandomSource.create(site.seed());
        BlockPos ground = ground(level, site.pos());
        if (site.mark() == RiddleHunt.TREASURE) {
            treasure(level, ground, random);
            return;
        }
        switch (Landmark.of(site.mark())) {
            case CAIRN -> cairn(level, ground, random);
            case STONE_CIRCLE -> stoneCircle(level, ground, random);
            case DEAD_TREE -> deadTree(level, ground, random);
            case WAYSIDE_CROSS -> waysideCross(level, ground, random);
        }
    }

    /** Der oberste feste Block an ({@code x}, {@code z}) – ohne Laub, Gras, Blumen und Schnee darauf. */
    public static BlockPos ground(ServerLevel level, BlockPos pos) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - 1;
        BlockPos at = new BlockPos(pos.getX(), y, pos.getZ());
        while (at.getY() > level.getMinY() && (level.getBlockState(at).canBeReplaced() || level.getBlockState(at).is(BlockTags.LOGS))) {
            at = at.below();
        }
        // auf dem Wasser: ein kleines Eiland aus Bruchstein
        if (!level.getFluidState(at).isEmpty() || !level.getFluidState(at.above()).isEmpty()) {
            while (!level.getFluidState(at.above()).isEmpty() && at.getY() < level.getMaxY() - 8) {
                at = at.above();
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    set(level, at.offset(dx, 0, dz), Blocks.COBBLESTONE.defaultBlockState());
                }
            }
        }
        return at;
    }

    /** Macht Platz: Gras, Blumen und Schnee über dem Boden fort. */
    private static void clear(ServerLevel level, BlockPos ground, int radius, int height) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = 1; dy <= height; dy++) {
                    BlockPos p = ground.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(p);
                    if (!state.isAir() && state.canBeReplaced() && level.getFluidState(p).isEmpty()) {
                        set(level, p, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
    }

    /** Der Boden unter einem Bauteil reicht bis hinab (keine schwebenden Steine an Hängen). */
    private static void footing(ServerLevel level, BlockPos top, BlockState fill) {
        BlockPos p = top.below();
        for (int i = 0; i < 4 && (level.getBlockState(p).canBeReplaced() || !level.getFluidState(p).isEmpty()); i++) {
            set(level, p, fill);
            p = p.below();
        }
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
    }

    /** Setzt einen Block so, wie er sich an seine Nachbarn fügt (Treppen, Zäune und Mauern schließen an). */
    private static void fit(ServerLevel level, BlockPos pos, BlockState state) {
        set(level, pos, Block.updateFromNeighbourShapes(state, level, pos));
    }

    private static Block pick(RandomSource random, Block[] blocks) {
        return blocks[random.nextInt(blocks.length)];
    }

    /** Eine Treppe, deren hohe Seite nach {@code toward} zeigt (so fällt sie zur anderen Seite ab). */
    private static BlockState stair(Block block, Direction toward) {
        return block.defaultBlockState().setValue(StairBlock.FACING, toward);
    }

    private static BlockState lowSlab(Block block) {
        return block.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    }

    private static BlockState riddleStone() {
        return Riddles.RIDDLE_STONE.get().defaultBlockState();
    }

    /** Fester Boden unter {@code pos} (für Kiesel und Blumen). */
    private static boolean onGround(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    // ------------------------------------------------------------------ Steinmann

    static void cairn(ServerLevel level, BlockPos ground, RandomSource random) {
        clear(level, ground, 3, 5);
        BlockPos base = ground.above();
        // der Fuß: in der Mitte und an den vier Seiten ganze Steine, an den Ecken flache (manchmal keiner)
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean corner = dx != 0 && dz != 0;
                if (corner && random.nextInt(4) == 0) {
                    continue;
                }
                BlockPos p = base.offset(dx, 0, dz);
                footing(level, p, Blocks.COBBLESTONE.defaultBlockState());
                set(level, p, corner ? lowSlab(pick(random, CAIRN_SLABS)) : pick(random, CAIRN_STONES).defaultBlockState());
            }
        }
        // davor ein Saum: Stufen, die zum Boden hin abfallen
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (random.nextInt(4) > 0) {
                BlockPos p = base.relative(side, 2);
                footing(level, p, Blocks.COBBLESTONE.defaultBlockState());
                fit(level, p, stair(pick(random, CAIRN_STAIRS), side.getOpposite()));
            }
        }
        // darauf ein Stein, an seinen Seiten Stufen nach außen
        BlockPos mid = base.above();
        set(level, mid, pick(random, CAIRN_STONES).defaultBlockState());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (random.nextInt(4) > 0) {
                fit(level, mid.relative(side), stair(pick(random, CAIRN_STAIRS), side.getOpposite()));
            }
        }
        // obenauf der Rätselstein, darauf ein schmaler Stein als Spitze
        set(level, mid.above(), riddleStone());
        fit(level, mid.above(2), (random.nextBoolean() ? Blocks.COBBLESTONE_WALL : Blocks.MOSSY_COBBLESTONE_WALL).defaultBlockState());
        // ein paar Kiesel ringsum
        for (int i = 0; i < 3; i++) {
            BlockPos p = base.offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);
            if ((Math.abs(p.getX() - base.getX()) > 2 || Math.abs(p.getZ() - base.getZ()) > 2) && onGround(level, p)) {
                set(level, p, Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.FLOOR)
                        .setValue(ButtonBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random)));
            }
        }
    }

    // ------------------------------------------------------------------ Steinkreis

    static void stoneCircle(ServerLevel level, BlockPos ground, RandomSource random) {
        clear(level, ground, 5, 4);
        BlockPos base = ground.above();
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(k * 45.0 + 22.5);
            BlockPos p = base.offset((int) Math.round(Math.cos(a) * 4.0), 0, (int) Math.round(Math.sin(a) * 4.0));
            footing(level, p, Blocks.STONE.defaultBlockState());
            int height = 2 + random.nextInt(2);
            for (int dy = 0; dy < height; dy++) {
                int r = random.nextInt(6);
                BlockState block = r == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : r < 3 ? Blocks.ANDESITE.defaultBlockState()
                        : Blocks.STONE.defaultBlockState();
                set(level, p.above(dy), block);
            }
        }
        // in der Mitte ein flacher Altar: der Rätselstein, davor zwei Stufen
        footing(level, base, Blocks.STONE.defaultBlockState());
        set(level, base, riddleStone());
        set(level, base.north(), lowSlab(Blocks.STONE_SLAB));
        set(level, base.south(), lowSlab(Blocks.STONE_SLAB));
    }

    // ------------------------------------------------------------------ Toter Baum

    static void deadTree(ServerLevel level, BlockPos ground, RandomSource random) {
        clear(level, ground, 4, 12);
        BlockPos base = ground.above();
        int height = 6 + random.nextInt(2);
        footing(level, base, Blocks.DIRT.defaultBlockState());
        set(level, ground, Blocks.COARSE_DIRT.defaultBlockState());
        for (int dy = 0; dy < height; dy++) {
            set(level, base.above(dy), Blocks.ACACIA_LOG.defaultBlockState());
        }
        // vorn liegt der Rätselstein zwischen den Wurzeln; die drei Äste gehen zu den anderen Seiten
        Direction face = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        Direction left = random.nextBoolean() ? face.getCounterClockWise() : face.getClockWise();
        Direction right = left.getOpposite();
        Direction back = face.getOpposite();
        root(level, base, right);
        root(level, base, back);
        if (random.nextBoolean()) {
            root(level, base, left);
        } else {
            // verknotetes Wurzelwerk
            footing(level, base.relative(left), Blocks.DIRT.defaultBlockState());
            set(level, base.relative(left), Blocks.MANGROVE_ROOTS.defaultBlockState());
        }
        set(level, base.relative(face), riddleStone());
        footing(level, base.relative(face), Blocks.DIRT.defaultBlockState());
        // die Äste: unten einer, der erst hinaus- und dann hinaufwächst, in der Mitte ein langer, oben ein schräger und ganz oben einer
        // nach vorn – alle Zweige stehen frei (ein Zaun neben dem Holz bekäme Latten und sähe aus wie ein Zaun)
        int top = height - 1;
        BlockPos p = base.above(top - 3);
        wood(level, p.relative(right), right);
        wood(level, p.relative(right, 2), right);
        wood(level, p.relative(right, 2).above(), Direction.UP);
        twigs(level, p.relative(right, 2).above(2), 2);
        p = base.above(top - 2);
        int reach = 2 + random.nextInt(2);
        for (int i = 1; i <= reach; i++) {
            wood(level, p.relative(left, i), left);
        }
        if (random.nextBoolean()) {
            twigs(level, p.relative(left, reach).above(), 1);
        } else {
            // dürres Reisig am Ende des langen Astes
            set(level, p.relative(left, reach).above(), Blocks.MANGROVE_ROOTS.defaultBlockState());
        }
        p = base.above(top - 1);
        wood(level, p.relative(back), back);
        wood(level, p.relative(back, 2).above(), back);
        twigs(level, p.relative(back, 2).above(2), 1 + random.nextInt(2));
        // ganz oben einer nach vorn, über dem Rätselstein
        p = base.above(top);
        wood(level, p.relative(face), face);
        wood(level, p.relative(face, 2), face);
        twigs(level, p.relative(face, 2).above(), 1 + random.nextInt(2));
        // der Wipfel abgebrochen: nur ein dürrer Zweig
        twigs(level, base.above(height), 2);
        // dürrer Boden ringsum, hier und da ein vertrockneter Busch
        for (int i = 0; i < 7; i++) {
            BlockPos q = ground.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
            if (level.getBlockState(q).is(Blocks.GRASS_BLOCK) || level.getBlockState(q).is(Blocks.DIRT)) {
                set(level, q, (random.nextInt(3) == 0 ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT).defaultBlockState());
            }
        }
        for (int i = 0; i < 2; i++) {
            BlockPos q = base.offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);
            BlockState bush = Blocks.DEAD_BUSH.defaultBlockState();
            if (level.getBlockState(q).isAir() && bush.canSurvive(level, q)) {
                set(level, q, bush);
            }
        }
    }

    /** Eine Wurzel: ein Stück Stamm, das quer am Boden liegt. */
    private static void root(ServerLevel level, BlockPos base, Direction side) {
        BlockPos p = base.relative(side);
        footing(level, p, Blocks.DIRT.defaultBlockState());
        set(level, p, Blocks.ACACIA_WOOD.defaultBlockState());
    }

    /** Ein Stück Ast (Holz mit Rinde ringsum), längs zu {@code along}. */
    private static void wood(ServerLevel level, BlockPos pos, Direction along) {
        set(level, pos, Blocks.ACACIA_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along.getAxis()));
    }

    /** Dürre Zweige: {@code count} Zaunpfähle übereinander, frei stehend. */
    private static void twigs(ServerLevel level, BlockPos pos, int count) {
        for (int i = 0; i < count; i++) {
            fit(level, pos.above(i), Blocks.DARK_OAK_FENCE.defaultBlockState());
        }
    }

    // ------------------------------------------------------------------ Weglaterne

    /** Die Weglaterne: ein Pfahl mit einem Arm, daran eine Laterne. (Die Kennung heißt noch wie früher, sie steht in alten Karten.) */
    static void waysideCross(ServerLevel level, BlockPos ground, RandomSource random) {
        clear(level, ground, 2, 6);
        BlockPos base = ground.above();
        BlockState post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        Direction along = random.nextBoolean() ? Direction.EAST : Direction.NORTH;
        Direction front = along.getClockWise();
        // ein kleiner Sockel aus Bruchstein, bündig mit dem Boden
        footing(level, base, Blocks.COBBLESTONE.defaultBlockState());
        set(level, ground, Blocks.COBBLESTONE.defaultBlockState());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (random.nextInt(3) > 0) {
                set(level, ground.relative(side), (random.nextBoolean() ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState());
            }
        }
        // der Pfahl und oben ein Arm, nur auf einer Seite (bis 1.0 waren es zwei: ein Kreuz)
        for (int dy = 0; dy < 4; dy++) {
            set(level, base.above(dy), post);
        }
        Direction lamp = random.nextBoolean() ? along : along.getOpposite();
        set(level, base.above(3).relative(lamp), post.setValue(RotatedPillarBlock.AXIS, along.getAxis()));
        // obenauf ein Brett als Kappe gegen den Regen
        set(level, base.above(4), lowSlab(Blocks.DARK_OAK_SLAB));
        // die Laterne hängt unter dem Arm
        set(level, base.above(2).relative(lamp), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        // davor der Rätselstein und ein paar Blumen
        set(level, base.relative(front), riddleStone());
        footing(level, base.relative(front), Blocks.DIRT.defaultBlockState());
        BlockState[] flowers = {Blocks.POPPY.defaultBlockState(), Blocks.DANDELION.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(),
                Blocks.OXEYE_DAISY.defaultBlockState()};
        for (BlockPos p : new BlockPos[] {base.relative(front).relative(along), base.relative(front).relative(along.getOpposite()),
                base.relative(front.getOpposite()).relative(lamp.getOpposite()), base.relative(front, 2)}) {
            if (level.getBlockState(p).isAir() && level.getBlockState(p.below()).is(BlockTags.SUBSTRATE_OVERWORLD)) {
                set(level, p, flowers[random.nextInt(flowers.length)]);
            }
        }
    }

    // ------------------------------------------------------------------ Schatz

    static void treasure(ServerLevel level, BlockPos ground, RandomSource random) {
        clear(level, ground, 1, 2);
        BlockPos chest = ground.below(2);
        set(level, chest.above(), Blocks.DIRT.defaultBlockState());
        set(level, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random)));
        if (level.getBlockEntity(chest) instanceof ChestBlockEntity box) {
            box.setLootTable(ModLootTables.RIDDLE_TREASURE, random.nextLong());
        }
        for (BlockPos p : new BlockPos[] {chest.below(), chest.north(), chest.south(), chest.east(), chest.west()}) {
            if (level.getBlockState(p).canBeReplaced() || !level.getFluidState(p).isEmpty()) {
                set(level, p, Blocks.DIRT.defaultBlockState());
            }
        }
        // das Kreuz aus grober Erde
        for (BlockPos p : new BlockPos[] {ground, ground.offset(1, 0, 1), ground.offset(-1, 0, 1), ground.offset(1, 0, -1),
                ground.offset(-1, 0, -1)}) {
            set(level, p, Blocks.COARSE_DIRT.defaultBlockState());
        }
    }
}
