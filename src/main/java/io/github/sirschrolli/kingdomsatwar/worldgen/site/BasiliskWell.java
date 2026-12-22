package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.StoneStatue;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.SpeleothemThickness;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Basiliskenbrunnen (seit 3.4.0): ein alter Brunnen in einem verfallenen Hof – Pflaster, Mauerreste, ein Brunnendach mit
 * Kette –, ringsum ist das Land verdorrt (der Atem des Basilisken, sagt man), ein toter Baum, ein Schild warnt. Am Rand des Brunnens
 * steht einer, der hinabsah, zu Stein; ein anderer ist auf der Flucht erstarrt. Wer in den Schacht springt (unten ist Wasser) oder die
 * Leiter hinabsteigt, kommt in die Zisterne: eine gewölbte Halle aus Ziegeln mit Pfeilern und Bögen, Wasser in einer Rinne, Moos und
 * Tropfsteine, Steinbilder derer, die vor ihm kamen, und hinten im Süden das Nest des Basilisken aus Schutt und Knochen mit dem Hort
 * seiner Opfer. Dort wacht er ({@link io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.Basilisk}).
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste freie Block über dem Hof, (0, 0) die Mitte des Brunnens. Die Zisterne liegt darunter
 * (Boden y = {@link #FLOOR}, Decke y = {@link #CEILING}) und reicht nach Süden (+z); die Leiter hängt an der Nordwand.
 */
public final class BasiliskWell {
    /** Der Boden der Zisterne (man steht eins darüber) und ihre Decke. */
    public static final int FLOOR = -16;
    public static final int CEILING = -10;
    /** Das Innere der Zisterne. */
    static final int X0 = -8;
    static final int X1 = 8;
    static final int Z0 = -1;
    static final int Z1 = 16;
    /** Das Nest, wo der Basilisk wacht, und der Hort. */
    public static final BlockPos NEST = new BlockPos(0, FLOOR + 1, 14);
    public static final BlockPos LAIR = new BlockPos(0, FLOOR + 1, 10);
    public static final BlockPos HOARD = new BlockPos(3, FLOOR + 1, 15);
    /** Die Pfeiler (x = ±4). */
    private static final int[] PILLAR_Z = {3, 8, 13};

    private BasiliskWell() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 12, 4);
        if (origin == null || origin.getY() + FLOOR - 4 < terrain.minY() + 4) {
            return Optional.empty();
        }
        return Kit.stub(piece(origin, seed));
    }

    public static SitePiece piece(BlockPos origin, long seed) {
        Rotation rotation = Kit.rotation(seed);
        return new SitePiece(SiteKind.BASILISK_WELL, 0, origin, rotation, seed, new int[0],
                SitePiece.box(origin, rotation, -16, FLOOR - 5, -16, 16, 10, 20));
    }

    /** Was der Brunnen einnimmt (Weltkoordinaten). */
    public static BoundingBox area(SitePiece piece) {
        return SitePiece.box(piece.origin(), piece.rotation(), -13, FLOOR - 3, -13, 13, 8, Z1 + 2);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Well(b).build();
    }

    private static final class Well {
        private final VillageBuilder b;
        private final BlockState top;
        private final boolean sandy;

        Well(VillageBuilder b) {
            this.b = b;
            BlockState ground = Zier.boden(b, 24);
            this.sandy = ground.is(Blocks.SAND) || ground.is(Blocks.RED_SAND) || ground.is(Blocks.TERRACOTTA) || ground.is(Blocks.RED_SANDSTONE)
                    || ground.is(Blocks.SANDSTONE);
            boolean natural = ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.DIRT) || ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.PODZOL)
                    || ground.is(Blocks.SAND) || ground.is(Blocks.RED_SAND);
            this.top = natural ? ground.getBlock().defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
        }

        void build() {
            Kit.pad(this.b, 11.5, this.top, this.sandy ? Blocks.SANDSTONE.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 10);
            this.withered();
            this.courtyard();
            this.cistern();
            this.shaft();
            this.well();
            this.deadTree();
            this.ruins();
            this.signpost();
            this.nest();
            this.decorate();
            this.statues();
            Kit.mob(this.b, Legends.BASILISK.get(), LAIR.getX(), LAIR.getY(), LAIR.getZ(), Direction.NORTH);
        }

        private BlockState bricks(int x, int y, int z) {
            return Kit.weathered(this.b, x, y, z, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 0.28f,
                    Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 0.18f);
        }

        // ---------------------------------------------------------------- oben

        /** Das verdorrte Land: grobe Erde, Erde und Kies statt Gras, tote Büsche und dürres Gras. */
        private void withered() {
            for (int x = -13; x <= 13; x++) {
                for (int z = -13; z <= 13; z++) {
                    double r = Math.sqrt(x * x + z * z) + (this.b.noise(x, 31, z) - 0.5) * 2.0;
                    if (r > 12.5) {
                        continue;
                    }
                    double n = Kit.smooth(this.b, x, z, 3.0, 41);
                    BlockState state;
                    if (this.sandy) {
                        state = n < 0.22 ? Blocks.COARSE_DIRT.defaultBlockState() : n < 0.36 ? Blocks.GRAVEL.defaultBlockState() : null;
                    } else if (r > 10.5 && n > 0.55) {
                        state = null;                                   // am Rand bleibt ein wenig Gras
                    } else {
                        state = n < 0.4 ? Blocks.COARSE_DIRT.defaultBlockState() : n < 0.62 ? Blocks.DIRT.defaultBlockState()
                                : n < 0.74 ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
                    }
                    if (state != null) {
                        this.b.set(x, -1, z, state);
                    }
                    BlockState above = this.b.get(x, 0, z);
                    if (above.is(Blocks.SHORT_GRASS) || above.is(Blocks.TALL_GRASS) || above.is(Blocks.FERN) || above.is(Blocks.DANDELION)
                            || above.is(Blocks.POPPY)) {
                        this.b.set(x, 0, z, Blocks.AIR.defaultBlockState());
                    }
                    BlockState under = this.b.get(x, -1, z);
                    boolean soil = under.is(Blocks.COARSE_DIRT) || under.is(Blocks.DIRT) || under.is(Blocks.SAND) || under.is(Blocks.RED_SAND);
                    if (r > 4.5 && soil && this.b.get(x, 0, z).isAir()) {
                        float speck = this.b.noise(x, 43, z);
                        if (speck < 0.05f) {
                            this.b.set(x, 0, z, Blocks.DEAD_BUSH.defaultBlockState());
                        } else if (speck < 0.13f) {
                            this.b.set(x, 0, z, Blocks.SHORT_DRY_GRASS.defaultBlockState());
                        } else if (speck < 0.16f) {
                            this.b.set(x, 0, z, Blocks.TALL_DRY_GRASS.defaultBlockState());
                        }
                    }
                }
            }
        }

        /** Das alte Pflaster um den Brunnen: Ziegel (bemoost, rissig), Lücken mit Kies und Bruchstein. */
        private void courtyard() {
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    double r = Math.sqrt(x * x + z * z) + (this.b.noise(x, 51, z) - 0.5) * 1.6;
                    if (r > 5.2 || Math.abs(x) <= 2 && Math.abs(z) <= 2) {
                        continue;
                    }
                    float n = this.b.noise(x, 53, z);
                    BlockState state = n < 0.16f ? Blocks.GRAVEL.defaultBlockState() : n < 0.26f ? Blocks.COBBLESTONE.defaultBlockState()
                            : n < 0.32f ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : this.bricks(x, -1, z);
                    this.b.set(x, -1, z, state);
                    this.b.set(x, 0, z, Blocks.AIR.defaultBlockState());
                }
            }
        }

        /** Der Brunnen: Brüstung aus Ziegeln, zwei Pfosten, ein kleines Dach mit Balken und die Kette in den Schacht. */
        private void well() {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.abs(x) == 2 || Math.abs(z) == 2) {
                        this.b.set(x, -1, z, this.bricks(x, -1, z));
                        boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                        this.b.set(x, 0, z, corner ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : this.bricks(x, 0, z));
                    }
                }
            }
            BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
            for (int y = 1; y <= 3; y++) {
                this.b.set(-2, y, 0, log);
                this.b.set(2, y, 0, log);
            }
            BlockState beam = log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            for (int x = -3; x <= 3; x++) {
                this.b.set(x, 4, 0, beam);
                boolean gap = this.b.noise(x, 61, 0) < 0.18f && Math.abs(x) == 3;
                if (!gap) {
                    this.b.set(x, 4, -1, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, Half.BOTTOM));
                    this.b.set(x, 4, 1, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH, Half.BOTTOM));
                }
                this.b.set(x, 5, 0, VillageBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
            }
            for (int y = 1; y <= 3; y++) {
                this.b.set(0, y, 0, Blocks.IRON_CHAIN.defaultBlockState());
            }
        }

        /** Der Schacht: drei mal drei Blöcke hinab bis in die Zisterne, mit der Leiter an der Nordwand bis ins Wasser. */
        private void shaft() {
            for (int y = CEILING; y <= -1; y++) {
                for (int x = -3; x <= 3; x++) {
                    for (int z = -3; z <= 3; z++) {
                        if (Math.abs(x) <= 1 && Math.abs(z) <= 1) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        } else if (y > CEILING && Math.abs(x) <= 2 && Math.abs(z) <= 2) {
                            this.b.set(x, y, z, this.bricks(x, y, z));
                        } else if (y > CEILING) {
                            BlockState old = this.b.get(x, y, z);
                            if (old.isAir() || !old.getFluidState().isEmpty()) {
                                this.b.set(x, y, z, Blocks.STONE.defaultBlockState());
                            }
                        }
                    }
                }
                if (y < -2 && this.b.chance(-1, y, -1, 0.25f)) {
                    this.b.set(1, y, 1, Blocks.COBWEB.defaultBlockState());
                }
            }
            BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
            for (int y = FLOOR - 1; y <= 0; y++) {
                boolean wet = y <= FLOOR;
                this.b.set(0, y, -1, ladder.setValue(BlockStateProperties.WATERLOGGED, wet));
            }
        }

        /** Ein toter Baum: ein schiefer, kahler Stamm, oben abgebrochen, dürre Äste schräg hinauf (Zäune als Zweige). */
        private void deadTree() {
            int tx = 8;
            int tz = -6;
            if (this.b.get(tx, -1, tz).isAir()) {
                return;
            }
            BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
            BlockState wood = Blocks.DARK_OAK_WOOD.defaultBlockState();
            BlockState twig = Blocks.DARK_OAK_FENCE.defaultBlockState();
            for (int y = 0; y <= 4; y++) {
                this.b.set(tx, y, tz, log);
            }
            this.b.set(tx, 5, tz, twig);                                 // oben abgebrochen
            // drei Äste gabeln sich schräg hinauf: nach Westen, nach Norden, nach Südosten
            this.b.set(tx - 1, 3, tz, wood);
            this.b.set(tx - 2, 4, tz, wood);
            this.b.set(tx - 2, 5, tz, twig);
            this.b.set(tx - 3, 5, tz, twig);
            this.b.set(tx, 4, tz - 1, wood);
            this.b.set(tx, 5, tz - 2, wood);
            this.b.set(tx, 6, tz - 2, twig);
            this.b.set(tx + 1, 2, tz + 1, wood);
            this.b.set(tx + 2, 3, tz + 1, twig);
            this.b.set(tx + 1, 0, tz, wood);                             // eine Wurzel
            this.b.set(tx - 1, 0, tz + 1, Blocks.DEAD_BUSH.defaultBlockState());
        }

        /** Reste der alten Hofmauer: drei Stücke auf einem Kreis, eins bis drei Blöcke hoch. */
        private void ruins() {
            double[][] arcs = {{0.3, 0.9}, {2.3, 2.9}, {3.9, 4.7}};
            for (double[] arc : arcs) {
                for (double a = arc[0]; a <= arc[1]; a += 0.07) {
                    int x = (int) Math.round(Math.cos(a) * 9.5);
                    int z = (int) Math.round(Math.sin(a) * 9.5);
                    int h = 1 + (int) (this.b.noise(x, 71, z) * 3.0f);
                    for (int y = -1; y < h; y++) {
                        BlockState s = y >= 0 && this.b.noise(x, y + 72, z) < 0.3f ? Blocks.COBBLESTONE.defaultBlockState() : this.bricks(x, y, z);
                        this.b.set(x, y, z, s);
                    }
                    if (this.b.get(x, h, z).isAir() && this.b.noise(x, 73, z) < 0.3f) {
                        this.b.set(x, h, z, VillageBuilder.slab(Blocks.STONE_BRICK_SLAB, SlabType.BOTTOM));
                    }
                }
            }
        }

        /** Ein Schild am Weg: „Hütet euch! Im Brunnen haust der Basilisk.“ */
        private void signpost() {
            this.b.set(5, 0, -5, Blocks.DARK_OAK_FENCE.defaultBlockState());
            BlockPos pos = this.b.world(5, 1, -5);
            if (!this.b.inside(pos)) {
                return;
            }
            this.b.set(5, 1, -5, Blocks.DARK_OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 6));
            if (this.b.level.getBlockEntity(pos) instanceof SignBlockEntity sign && sign.getLevel() != null) {
                var front = net.minecraft.world.level.block.entity.SignTextSlot.FRONT;
                sign.setText(sign.getText(front).asMutable().setLine(0, Component.translatable("sign.kingdomsatwar.basilisk_well.1"))
                        .setLine(1, Component.translatable("sign.kingdomsatwar.basilisk_well.2"))
                        .setLine(2, Component.translatable("sign.kingdomsatwar.basilisk_well.3")).asImmutable(), front);
            }
        }

        // ---------------------------------------------------------------- unten

        /**
         * Die Zisterne: Wände, Boden und Decke aus Ziegeln, darin Luft; ringsum alles fest (keine Höhle, kein Wasser läuft hinein).
         * Unter dem Schacht das Becken (zwei tief), von dort eine Rinne nach Süden; Pfeiler mit Bögen.
         */
        private void cistern() {
            for (int x = X0 - 2; x <= X1 + 2; x++) {
                for (int z = Z0 - 2; z <= Z1 + 2; z++) {
                    if (!SiteCave.column(this.b, x, z)) {
                        continue;
                    }
                    for (int y = FLOOR - 3; y <= CEILING + 1; y++) {
                        boolean room = x >= X0 && x <= X1 && z >= Z0 && z <= Z1 && y > FLOOR && y < CEILING;
                        boolean shell = x >= X0 - 1 && x <= X1 + 1 && z >= Z0 - 1 && z <= Z1 + 1 && y >= FLOOR - 2 && y <= CEILING;
                        if (room) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        } else if (shell) {
                            this.b.set(x, y, z, y == FLOOR && x >= X0 && x <= X1 && z >= Z0 && z <= Z1 ? this.floor(x, z) : this.bricks(x, y, z));
                        } else {
                            BlockState old = this.b.get(x, y, z);
                            if (old.isAir() || !old.getFluidState().isEmpty()) {
                                this.b.set(x, y, z, Blocks.STONE.defaultBlockState());
                            }
                        }
                    }
                }
            }
            // das Becken unter dem Schacht und die Rinne nach Süden
            for (int x = -2; x <= 2; x++) {
                for (int z = Z0; z <= 2; z++) {
                    this.b.set(x, FLOOR, z, Blocks.WATER.defaultBlockState());
                    this.b.set(x, FLOOR - 1, z, Blocks.WATER.defaultBlockState());
                }
            }
            for (int z = 3; z <= 9; z++) {
                this.b.set(0, FLOOR, z, Blocks.WATER.defaultBlockState());
            }
            // Pfeiler mit Bögen (längs und quer)
            for (int px : new int[] {-4, 4}) {
                for (int pz : PILLAR_Z) {
                    for (int y = FLOOR + 1; y < CEILING; y++) {
                        this.b.set(px, y, pz, y == FLOOR + 3 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : this.bricks(px, y, pz));
                    }
                    this.b.set(px - Integer.signum(px), CEILING - 1, pz, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS,
                            px < 0 ? Direction.WEST : Direction.EAST, Half.TOP));
                    this.b.set(px + Integer.signum(px), CEILING - 1, pz, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS,
                            px < 0 ? Direction.EAST : Direction.WEST, Half.TOP));
                }
                for (int i = 0; i + 1 < PILLAR_Z.length; i++) {
                    this.b.set(px, CEILING - 1, PILLAR_Z[i] + 1, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, Half.TOP));
                    this.b.set(px, CEILING - 1, PILLAR_Z[i + 1] - 1, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, Half.TOP));
                }
            }
        }

        /** Der Boden: Ziegel, dazwischen Kies, Bruchstein und Moos. */
        private BlockState floor(int x, int z) {
            double n = Kit.smooth(this.b, x, z, 2.5, 81);
            float speck = this.b.noise(x, 83, z);
            if (n > 0.8) {
                return speck < 0.5f ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            }
            if (n > 0.72) {
                return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
            }
            if (speck < 0.12f) {
                return Blocks.GRAVEL.defaultBlockState();
            }
            if (speck < 0.22f) {
                return Blocks.COBBLESTONE.defaultBlockState();
            }
            return this.bricks(x, FLOOR, z);
        }

        /** Das Nest im Süden: ein Hügel aus Schutt, Kies und Knochen, Schädel ringsum, der Hort halb verschüttet. */
        private void nest() {
            for (int x = -4; x <= 4; x++) {
                for (int z = -3; z <= 3; z++) {
                    int wx = NEST.getX() + x;
                    int wz = NEST.getZ() + z;
                    if (wz > Z1) {
                        continue;
                    }
                    double r = Math.sqrt(x * x + z * z * 1.4) + (this.b.noise(wx, 91, wz) - 0.5) * 0.9;
                    if (r > 3.6) {
                        continue;
                    }
                    float n = this.b.noise(wx, 93, wz);
                    BlockState s = n < 0.3f ? Blocks.GRAVEL.defaultBlockState() : n < 0.55f ? Blocks.COBBLESTONE.defaultBlockState()
                            : n < 0.75f ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                            : Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, (x + z) % 2 == 0 ? Direction.Axis.X : Direction.Axis.Z);
                    this.b.set(wx, FLOOR + 1, wz, s);
                    if (r < 1.6) {
                        this.b.set(wx, FLOOR + 2, wz, n < 0.5f ? Blocks.GRAVEL.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
                    }
                }
            }
            int[][] skulls = {{-3, 12, 3}, {2, 12, 11}, {-1, 16, 6}, {5, 12, 14}, {1, 15, 9}};
            for (int[] s : skulls) {
                int y = this.b.get(s[0], FLOOR + 1, s[1]).isAir() ? FLOOR + 1 : FLOOR + 2;
                if (this.b.get(s[0], y, s[1]).isAir()) {
                    this.b.set(s[0], y, s[1], Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, s[2]));
                }
            }
            Kit.chest(this.b, HOARD.getX(), HOARD.getY(), HOARD.getZ(), Direction.NORTH, ModLootTables.SITE_BASILISK_HOARD);
            this.b.set(HOARD.getX() + 1, FLOOR + 1, HOARD.getZ(), Blocks.GRAVEL.defaultBlockState());
            this.b.set(HOARD.getX() - 1, FLOOR + 1, HOARD.getZ() + 1, Blocks.COBBLESTONE.defaultBlockState());
        }

        /** Glimmflechten an Wänden und Boden, zwei Seelenlaternen am Nest, Tropfsteine, Spinnweben, Moosteppiche. */
        private void decorate() {
            for (int x = X0; x <= X1; x++) {
                for (int z = Z0; z <= Z1; z++) {
                    if (Math.abs(x) <= 2 && z <= 2) {
                        continue;                                   // über dem Becken nichts
                    }
                    float n = this.b.noise(x, 101, z);
                    BlockState floorBlock = this.b.get(x, FLOOR, z);
                    if (this.b.get(x, FLOOR + 1, z).isAir() && floorBlock.isSolid()) {
                        if (n < 0.06f) {
                            this.b.set(x, FLOOR + 1, z, Blocks.MOSS_CARPET.defaultBlockState());
                        } else if (n > 0.96f) {
                            this.b.set(x, FLOOR + 1, z, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true));
                        }
                    }
                    // Tropfsteine an der Decke
                    float d = this.b.noise(x, 103, z);
                    if (d < 0.045f && this.b.get(x, CEILING - 1, z).isAir() && this.b.get(x, CEILING - 2, z).isAir()) {
                        BlockState drip = Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN);
                        if (d < 0.02f) {
                            this.b.set(x, CEILING - 1, z, drip.setValue(PointedDripstoneBlock.THICKNESS, SpeleothemThickness.FRUSTUM));
                            this.b.set(x, CEILING - 2, z, drip.setValue(PointedDripstoneBlock.THICKNESS, SpeleothemThickness.TIP));
                        } else {
                            this.b.set(x, CEILING - 1, z, drip.setValue(PointedDripstoneBlock.THICKNESS, SpeleothemThickness.TIP));
                        }
                    }
                }
            }
            // Glimmflechten an den Wänden
            for (int y = FLOOR + 1; y < CEILING; y++) {
                for (int z = Z0; z <= Z1; z++) {
                    this.lichen(X0, y, z, Direction.WEST);
                    this.lichen(X1, y, z, Direction.EAST);
                }
                for (int x = X0; x <= X1; x++) {
                    this.lichen(x, y, Z1, Direction.SOUTH);
                }
            }
            Kit.cobwebs(this.b, X0, CEILING - 1, Z0 + 3, X0, CEILING - 1, Z1, 0.3f);
            Kit.cobwebs(this.b, X1, CEILING - 1, Z0 + 3, X1, CEILING - 1, Z1, 0.3f);
            Kit.cobwebs(this.b, X0, CEILING - 1, Z1, X1, CEILING - 1, Z1, 0.3f);
            this.b.hangingLantern(-3, CEILING - 2, 11, Blocks.SOUL_LANTERN);
            this.b.hangingLantern(3, CEILING - 2, 11, Blocks.SOUL_LANTERN);
            this.b.hangingLantern(0, CEILING - 2, 5, Blocks.SOUL_LANTERN);
        }

        private void lichen(int x, int y, int z, Direction wall) {
            if (this.b.get(x, y, z).isAir() && this.b.chance(x, y + 400, z, 0.06f)) {
                this.b.set(x, y, z, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(wall), true));
            }
        }

        /** Die Steinbilder: zwei oben am Brunnen, fünf in der Zisterne, jedes in seiner Haltung. */
        private void statues() {
            // oben: einer, der in den Brunnen sah und die Hand hob; einer, der floh und sich umdrehte
            this.statue(3, 0, 1, Direction.WEST, 10.0f, StoneStatue.FENDING, 0);
            this.statue(-6, 0, 4, Direction.WEST, 20.0f, StoneStatue.FLEEING, 1);
            // unten
            this.statue(2, FLOOR + 1, 5, Direction.SOUTH, -10.0f, StoneStatue.AGHAST, 2);
            this.statue(-6, FLOOR + 1, 6, Direction.SOUTH, 25.0f, StoneStatue.HIDING, 4);
            this.statue(-2, FLOOR + 1, 8, Direction.NORTH, 15.0f, StoneStatue.FLEEING, 3);
            this.statue(6, FLOOR + 1, 10, Direction.SOUTH, -30.0f, StoneStatue.FENDING, 1);
            this.statue(-4, FLOOR + 1, 15, Direction.NORTH, 35.0f, StoneStatue.FALLEN, 0);
        }

        private void statue(int x, int y, int z, Direction facing, float turn, int pose, int look) {
            if (!(Kit.mob(this.b, Legends.STONE_STATUE.get(), x, y, z, facing) instanceof StoneStatue statue)) {
                return;
            }
            statue.setup(pose, look, statue.getYRot() + turn);
        }
    }
}
