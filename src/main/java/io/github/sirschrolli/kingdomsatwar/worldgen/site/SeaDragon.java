package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Gebeine eines Seedrachen: Am Meeresgrund – oder an einen Strand gespült – liegt das Gerippe eines riesigen
 * Seedrachen, der einst Schiffe verschlang. Der Schädel mit offenem Maul und leuchtenden Augenhöhlen, ein geschwungener
 * Hals, darüber die Rippenbögen des Brustkorbs mit einem Kamm aus Wirbeldornen, dahinter der Schwanz, der im Sand
 * versinkt. Im Brustkorb liegt, was er verschluckt hat: Truhen eines Schiffs (mit der Seekarte des Kapitäns), Fässer,
 * ein gebrochener Mast, Planken und die Schiffsglocke. Seit 1.0 Beta 17 mit dem Knochenbaukasten {@link Gerippe}: ein geformter Schädel mit
 * Hörnern, freistehende Rippenbögen, zwei Flossen mit langen Fingern und eine Schwanzflosse.
 *
 * <p>Eigene Koordinaten: z entlang des Körpers (der Schädel vorn bei z &lt; 0), x quer dazu, y = 0 ist die Höhe direkt über
 * dem Grund.
 */
final class SeaDragon {
    /** Länge des Körpers (Hals bis Schwanzspitze). */
    static final int LENGTH = 40;
    private static final int RIBS_FROM = 9;
    private static final int RIBS_TO = 23;

    private SeaDragon() {}

    // =====================================================================================
    // Planung
    // =====================================================================================

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        ChunkPos chunk = context.chunkPos();
        int cx = chunk.getMiddleBlockX();
        int cz = chunk.getMiddleBlockZ();
        Rotation rotation = Rotation.values()[Math.floorMod((int) (seed >>> 11), 4)];
        BlockPos mid = new BlockPos(0, 0, 14).rotate(rotation);
        int x = cx + mid.getX();
        int z = cz + mid.getZ();
        int[] span = terrain.span(x, z, 12, 6);
        int sea = terrain.seaLevel();
        int ground = terrain.ground(x, z);
        boolean sunken;
        if (terrain.waterDepth(x, z) >= 7) {
            if (span[1] - span[0] > 4) {
                return Optional.empty();
            }
            sunken = true;
        } else if (!terrain.water(x, z) && ground >= sea - 1 && ground <= sea + 4 && span[1] - span[0] <= 3 && nearWater(terrain, x, z)) {
            sunken = false;
        } else {
            return Optional.empty();
        }
        BlockPos origin = new BlockPos(cx, ground + 1, cz);
        BoundingBox box = SitePiece.box(origin, rotation, -16, -5, -13, 16, 13, LENGTH + 2);
        int[] data = {sunken ? 1 : 0, sea};
        return Optional.of(new Structure.GenerationStub(origin,
                builder -> builder.addPiece(new SitePiece(SiteKind.SEA_DRAGON, 0, origin, rotation, seed, data, box))));
    }

    private static boolean nearWater(SiteTerrain terrain, int x, int z) {
        for (int d = 8; d <= 24; d += 8) {
            if (terrain.water(x + d, z) || terrain.water(x - d, z) || terrain.water(x, z + d) || terrain.water(x, z - d)) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    static void build(VillageBuilder b, SitePiece piece) {
        new Bones(b, piece).build();
    }

    private static final class Bones {
        private final VillageBuilder b;
        private final boolean sunken;
        private final int sea;
        private final int baseY;
        private final double phase;
        private final Gerippe g;

        Bones(VillageBuilder b, SitePiece piece) {
            this.b = b;
            this.sunken = piece.data(0) == 1;
            this.sea = piece.data(1);
            this.baseY = piece.origin().getY();
            this.phase = (piece.seed() & 0xFF) / 255.0 * Math.PI;
            this.g = new Gerippe(b, 205, (bb, x, y, z) -> (this.wet(x, y, z) ? Blocks.WATER : Blocks.AIR).defaultBlockState());
        }

        // ---- Form --------------------------------------------------------------------------------

        /** Die Mittellinie des Körpers: eine sanfte S-Kurve. */
        double spineX(double z) {
            return 3.2 * Math.sin(z / LENGTH * Math.PI * 1.5 + this.phase) - 3.2 * Math.sin(this.phase);
        }

        /** Höhe der Wirbelsäule: der Hals steigt vom Schädel an, der Rücken wölbt sich über dem Brustkorb, der Schwanz sinkt. */
        double spineY(double z) {
            if (z < RIBS_FROM) {
                return 2.5 + z / RIBS_FROM * 4.5;
            }
            if (z <= RIBS_TO) {
                double t = (z - RIBS_FROM) / (double) (RIBS_TO - RIBS_FROM);
                return 7.0 + Math.sin(t * Math.PI) * 1.5;
            }
            double t = (z - RIBS_TO) / (double) (LENGTH - RIBS_TO);
            return 7.0 * (1 - t) - 1.2 * t;
        }

        /** Halbe Spannweite der Rippen bei z (in der Mitte am weitesten). */
        double ribSpan(double z) {
            double t = (z - RIBS_FROM) / (double) (RIBS_TO - RIBS_FROM);
            return 4.4 + Math.sin(t * Math.PI) * 2.4;
        }

        // ---- Setzen ------------------------------------------------------------------------------

        boolean wet(int x, int y, int z) {
            if (this.baseY + y >= this.sea) {
                return false;
            }
            return this.sunken || !this.b.get(x, y, z).getFluidState().isEmpty();
        }

        void put(int x, int y, int z, BlockState state) {
            if (state.hasProperty(BlockStateProperties.WATERLOGGED) && this.wet(x, y, z)) {
                state = state.setValue(BlockStateProperties.WATERLOGGED, true);
            }
            this.b.set(x, y, z, state);
        }

        private double[] rueckgrat(double z) {
            return new double[] {this.spineX(z), this.spineY(z), z};
        }

        void build() {
            this.skull();
            this.spine();
            this.ribs();
            this.fins();
            this.cargo();
            this.sand();
            this.growth();
        }

        // ---- Gerippe ------------------------------------------------------------------------------

        /**
         * Der Schädel liegt vorn (z von −9 bis 3), das Maul weit offen, in den Augenhöhlen leuchtet es (bei (±2, 4, −2)), vier nach hinten
         * geschwungene Hörner.
         */
        void skull() {
            this.g.schaedel(0, 0, 2.4, Direction.NORTH, 0.85, 1.6, Blocks.SEA_LANTERN.defaultBlockState(), null, null, 2);
        }

        /** Die Wirbelsäule mit einem Kamm aus Dornen; wo der Schwanz im Grund versinkt, häuft sich Sand darunter. */
        void spine() {
            double[][] stuetzen = new double[14][];
            for (int i = 0; i < stuetzen.length; i++) {
                stuetzen[i] = this.rueckgrat(2.0 + i * (LENGTH - 2.0) / (stuetzen.length - 1));
            }
            this.g.wirbel(Gerippe.kurve(4, stuetzen), 2.7, new double[] {1.0, 1.2, 1.3, 1.1, 0.8, 0.45}, new int[] {1, 4, 0});
            for (int z = RIBS_TO; z <= LENGTH; z++) {
                int x = (int) Math.round(this.spineX(z));
                int y = (int) Math.round(this.spineY(z));
                for (int d = y - 1; y <= 1 && d >= -3; d--) {
                    if (this.b.get(x, d, z).isSolidRender()) {
                        break;
                    }
                    this.put(x, d, z, Blocks.SAND.defaultBlockState());
                }
            }
        }

        /** Rippenbögen, alle drei Blöcke ein Paar, unten wieder nach innen gekrümmt; einige gebrochen, die übrigen stecken im Grund. */
        void ribs() {
            for (int z = RIBS_FROM + 1; z <= RIBS_TO; z += 3) {
                double[] stand = new double[2];
                for (int i = 0; i < 2; i++) {
                    int side = i == 0 ? -1 : 1;
                    stand[i] = this.b.chance(side, 0, z, 0.2f) ? 0.35 + this.b.noise(side, 1, z) * 0.3 : 1.0;
                }
                double x = this.spineX(z);
                double y = this.spineY(z);
                double weit = this.ribSpan(z);
                this.g.rippen(x, y, z, weit, y + 0.7, 0.8, 0.8, stand[0], stand[1]);
                for (int i = 0; i < 2; i++) {
                    if (stand[i] == 1.0) {
                        int fx = (int) Math.round(x + (i == 0 ? -1 : 1) * (0.6 + weit * Math.sin(2.45)));
                        Zier.fuss(this.b, fx, -1, (int) Math.round(z + 0.8 * 2.45), 5, Zier.rein(Blocks.BONE_BLOCK));
                    }
                }
            }
        }

        /** Zwei Flossen hinter dem Hals, die langen Finger auf dem Grund gefächert, und die Schwanzflosse. */
        void fins() {
            double x = this.spineX(9);
            for (int s = -1; s <= 1; s += 2) {
                this.g.schwinge(new double[] {x + s * 2.5, 6, 9}, new double[] {x + s * 7.4, 2.4, 7.4}, new double[] {x + s * 9.4, 0.8, 5.6},
                        new double[][] {{s * 13.5, 0, -1.5}, {s * 15, 0, 2.5}, {s * 15, 0, 6.5}, {s * 13, 0, 10}}, 0.9, 0.5, 0.0f, DyeColor.BLACK);
            }
            double[] ende = this.rueckgrat(LENGTH - 3);
            for (int s = -1; s <= 1; s += 2) {
                this.g.kette(0.6, 0.45, 0, Gerippe.kurve(3, ende, new double[] {ende[0] + s * 3, 0.6, LENGTH - 1}, new double[] {ende[0] + s * 6.5, 0, LENGTH + 0.5}));
                this.g.kette(0.6, 0.45, 0, Gerippe.kurve(3, ende, new double[] {ende[0] + s * 2, 0.6, LENGTH}, new double[] {ende[0] + s * 3.4, 0, LENGTH + 2}));
            }
        }

        // ---- Fracht --------------------------------------------------------------------------------

        /**
         * Was der Drache verschlang, liegt im Brustkorb auf einem Sandhügel: die Truhe des Kapitäns mit seiner Seekarte,
         * Vorräte in Fässern und einer Kiste, der Schatz halb im Sand, ein gebrochener Mast, Planken und die Glocke.
         */
        void cargo() {
            int x11 = (int) Math.round(this.spineX(11));
            int x15 = (int) Math.round(this.spineX(15));
            int x19 = (int) Math.round(this.spineX(19));
            // Sandhügel
            for (int z = 10; z <= 21; z++) {
                int xc = (int) Math.round(this.spineX(z));
                for (int x = xc - 3; x <= xc + 3; x++) {
                    float n = this.b.noise(x, 0, z);
                    if (n < 0.55f - Math.abs(x - xc) * 0.12f) {
                        this.put(x, 0, z, Blocks.SAND.defaultBlockState());
                    }
                }
            }
            this.b.chest(x11 - 1, 1, 11, this.waterlog(Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), x11 - 1, 1, 11),
                    ModLootTables.SITE_SEA_DRAGON_MAP);
            this.put(x11 - 1, 0, 11, Blocks.SAND.defaultBlockState());
            this.b.chest(x15 + 1, 1, 15, this.waterlog(Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), x15 + 1, 1, 15),
                    ModLootTables.SITE_SEA_DRAGON_CARGO);
            this.put(x15 + 1, 0, 15, Blocks.SAND.defaultBlockState());
            this.put(x15 + 2, 1, 14, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            this.put(x15 + 2, 1, 16, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.EAST));
            this.put(x15 + 2, 0, 14, Blocks.SAND.defaultBlockState());
            this.put(x15 + 2, 0, 16, Blocks.SAND.defaultBlockState());
            // der Schatz, halb im Sand
            this.b.chest(x19, 0, 19, this.waterlog(Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH), x19, 0, 19),
                    ModLootTables.SITE_SEA_DRAGON_HOARD);
            this.put(x19 - 1, 0, 19, Blocks.SAND.defaultBlockState());
            this.put(x19 + 1, 0, 19, Blocks.SAND.defaultBlockState());
            this.put(x19, 0, 20, Blocks.SAND.defaultBlockState());
            if (this.b.chance(x19, 1, 20, 0.5f)) {
                this.put(x19, 1, 20, Blocks.SAND.defaultBlockState());
            }
            this.put(x19 - 1, -1, 19, Blocks.SANDSTONE.defaultBlockState());
            this.put(x19, -1, 19, Blocks.SANDSTONE.defaultBlockState());
            // der gebrochene Mast quer durch den Brustkorb
            for (int i = -4; i <= 3; i++) {
                int x = (int) Math.round(this.spineX(13) + i);
                int z = 12 + (i + 4) / 4;
                this.put(x, 1, z, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
            // Planken, ein Laternchen, die Glocke
            for (int z = 10; z <= 21; z++) {
                int xc = (int) Math.round(this.spineX(z));
                for (int x = xc - 4; x <= xc + 4; x++) {
                    if (this.b.chance(x, 7, z, 0.06f) && this.isFree(x, 1, z)) {
                        this.put(x, 1, z, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
                    }
                }
            }
            if (this.isFree(x19 + 2, 1, 21)) {
                this.put(x19 + 2, 1, 21, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR)
                        .setValue(BellBlock.FACING, Direction.EAST));
                this.put(x19 + 2, 0, 21, Blocks.SAND.defaultBlockState());
            }
            this.put(x11 + 2, 1, 10, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            this.put(x11 + 2, 0, 10, Blocks.SAND.defaultBlockState());
        }

        boolean isFree(int x, int y, int z) {
            BlockState s = this.b.get(x, y, z);
            return s.isAir() || s.is(Blocks.WATER);
        }

        BlockState waterlog(BlockState state, int x, int y, int z) {
            return state.hasProperty(BlockStateProperties.WATERLOGGED) && this.wet(x, y, z) ? state.setValue(BlockStateProperties.WATERLOGGED, true)
                    : state;
        }

        /** Am Strand verweht Sand Teile des Gerippes, am Grund sammelt er sich an den Knochen. */
        void sand() {
            for (int z = -12; z <= LENGTH + 1; z++) {
                int xc = (int) Math.round(this.spineX(Math.max(0, z)));
                for (int x = xc - 9; x <= xc + 9; x++) {
                    if (!this.isFree(x, 0, z) || !this.b.get(x, -1, z).isSolidRender()) {
                        continue;
                    }
                    int near = 0;
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        if (this.b.get(x + d.getStepX(), 0, z + d.getStepZ()).is(Blocks.BONE_BLOCK)) {
                            near++;
                        }
                    }
                    if (near > 0 && this.b.chance(x, 0, z, this.sunken ? 0.35f : 0.6f)) {
                        this.put(x, 0, z, Blocks.SAND.defaultBlockState());
                    }
                }
            }
        }

        /** Am Meeresgrund wächst Tang zwischen den Knochen, am Strand trockenes Gras (seit 1.0 Beta 17). */
        void growth() {
            VillageBuilder mitte = this.b.shifted(0, 0, 15);
            if (this.sunken) {
                Zier.tangbeet(mitte, 7.0, 16.0, 0.2f, 207);
            } else {
                Zier.kraut(mitte, 6.0, 16.0, 0.1f, 209, null, Blocks.SHORT_DRY_GRASS, Blocks.DEAD_BUSH, Blocks.SHORT_DRY_GRASS);
            }
        }
    }
}
