package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Schatzinsel (seit 3.1.3): eine kleine Sandinsel im warmen Meer, ringsum flaches, helles Wasser. Drei Palmen, Zuckerrohr am
 * Ufer, dürres Gras, ein paar Felsen; am Strand liegt ein kieloben gestrandetes Beiboot, daneben die Gebeine eines, der nicht
 * wieder abfuhr. Mitten auf der Insel ist ein großes rotes X in den Sand gelegt – darunter, vier Blöcke tief, liegt der Schatz
 * vergraben. Die Schatzkarten der Piraten führen hierher. Zwei Ertrunkene treiben im seichten Wasser.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste Block über dem Wasser (der Wasserspiegel liegt bei y = −1); die Insel liegt um
 * (0, 0); das X bei {@link #MARK}, die Truhe vier Blöcke darunter.
 */
final class TreasureIsle {
    /** Halbachsen der Insel (der Strand), dahinter ein Saum aus seichtem Wasser. */
    static final double RX = 10.0;
    static final double RZ = 8.0;
    static final double SHALLOWS = 1.9;
    /** Das X (Mitte) und wie tief der Schatz darunter liegt. */
    static final BlockPos MARK = new BlockPos(1, 0, 1);
    static final int DEPTH = 4;

    private TreasureIsle() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos water = Kit.openWater(context, terrain, 16, 4);
        return water == null ? Optional.empty() : Kit.stub(piece(water, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.TREASURE_ISLE, 0, origin, rotation, seed, new int[0], box(origin, rotation));
    }

    static BoundingBox box(BlockPos origin, Rotation rotation) {
        return SitePiece.box(origin, rotation, -22, -40, -19, 22, 14, 19);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Builder(b).build();
    }

    /** Wie weit (0 Mitte, 1 Strand) eine Stelle von der Mitte der Insel entfernt ist – der Rand ein wenig unregelmäßig. */
    static double reach(VillageBuilder b, int x, int z) {
        double d = Math.sqrt((x / RX) * (x / RX) + (z / RZ) * (z / RZ));
        return d * (0.92 + 0.16 * b.noise(x * 3 + 7, 911, z * 3 - 5));
    }

    /**
     * Die Oberfläche des Sands bei (x, z): am Strand auf Höhe des Wasserspiegels, zur Mitte zwei Blöcke darüber; rund um das X eben
     * (so liegt es ganz und flach im Sand).
     */
    static int surface(VillageBuilder b, int x, int z) {
        return nearMark(x, z, 10) ? dune(b, MARK.getX(), MARK.getZ()) : dune(b, x, z);
    }

    /** Liegt (x, z) höchstens √r2 Blöcke von der Mitte des X entfernt? */
    static boolean nearMark(int x, int z, int r2) {
        int dx = x - MARK.getX();
        int dz = z - MARK.getZ();
        return dx * dx + dz * dz <= r2;
    }

    private static int dune(VillageBuilder b, int x, int z) {
        double d = reach(b, x, z);
        if (d >= 1.0) {
            return -2 - (int) Math.round((d - 1.0) * 5.0);
        }
        return -1 + (int) Math.floor(3.4 * (1.0 - d * d));
    }

    /** Wo die Truhe liegt: {@link #DEPTH} Blöcke unter der Mitte des X. */
    static BlockPos chest(VillageBuilder b) {
        return new BlockPos(MARK.getX(), surface(b, MARK.getX(), MARK.getZ()) - DEPTH, MARK.getZ());
    }

    private static final class Builder {
        private final VillageBuilder b;

        Builder(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.land();
            this.treasure();
            this.palm(-5, -2, Direction.WEST, 7);
            this.palm(4, 4, Direction.SOUTH, 6);
            this.palm(6, -3, Direction.EAST, 5);
            this.rocks();
            this.wreck();
            this.plants();
            Kit.mob(this.b, ModEntities.DROWNED.get(), -12, -3, 4, Direction.EAST);
            Kit.mob(this.b, ModEntities.DROWNED.get(), 11, -3, -6, Direction.WEST);
        }

        /** Die Insel: Sand vom Meeresgrund bis zur Oberfläche, darunter Sandstein; im Saum ringsum eine seichte Sandbank. */
        private void land() {
            int rx = (int) Math.ceil(RX * SHALLOWS) + 1;
            int rz = (int) Math.ceil(RZ * SHALLOWS) + 1;
            for (int x = -rx; x <= rx; x++) {
                for (int z = -rz; z <= rz; z++) {
                    if (reach(this.b, x, z) > SHALLOWS || !this.b.here(x, 0, z)) {
                        continue;
                    }
                    int top = surface(this.b, x, z);
                    // nach unten auffüllen, bis fester Grund kommt
                    for (int y = top; y > top - 40; y--) {
                        BlockState old = this.b.get(x, y, z);
                        if (y < top - 1 && VillageBuilder.isSolidGround(old) && !old.is(Blocks.WATER)) {
                            break;
                        }
                        this.b.set(x, y, z, y < top - 3 ? Kit.s(Blocks.SANDSTONE) : Kit.s(Blocks.SAND));
                    }
                    // darüber: Wasser bis zum Spiegel, dann Luft (Tang und Seegras weg)
                    for (int y = top + 1; y <= 12; y++) {
                        this.b.set(x, y, z, y <= -1 ? Kit.s(Blocks.WATER) : Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }

        /** Das rote X im Sand, darunter der vergrabene Schatz – die Truhe zwischen Gebeinen. */
        private void treasure() {
            int cx = MARK.getX();
            int cz = MARK.getZ();
            for (int i = -2; i <= 2; i++) {
                for (int s : new int[] {1, -1}) {
                    int x = cx + i;
                    int z = cz + i * s;
                    this.b.set(x, surface(this.b, x, z), z, Kit.s(Blocks.RED_SAND));
                }
            }
            BlockPos chest = chest(this.b);
            Kit.chest(this.b, chest.getX(), chest.getY(), chest.getZ(), Direction.SOUTH, ModLootTables.SITE_TREASURE_ISLE);
            this.b.set(chest.getX() - 1, chest.getY(), chest.getZ(), Kit.s(Blocks.BONE_BLOCK));
            this.b.set(chest.getX() + 1, chest.getY(), chest.getZ(), Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 6));
            this.b.set(chest.getX(), chest.getY() - 1, chest.getZ(), Kit.s(Blocks.GRAVEL));
        }

        /**
         * Eine Palme: ein schlanker, zur Seite {@code lean} gebogener Stamm, oben ein Stern aus Wedeln, die an den Spitzen hängen, und
         * zwei Kokosnüsse (Kakaofrüchte).
         */
        private void palm(int cx, int cz, Direction lean, int height) {
            Kit.palm(this.b, cx, surface(this.b, cx, cz) + 1, cz, lean, height);
        }

        /** Ein paar Felsen am Rand, bemoost. */
        private void rocks() {
            for (int[] r : new int[][] {{-8, -3}, {-7, -4}, {8, 2}, {-2, 6}}) {
                int y = surface(this.b, r[0], r[1]) + 1;
                this.b.set(r[0], y, r[1], this.b.chance(r[0], 3, r[1], 0.5f) ? Kit.s(Blocks.MOSSY_COBBLESTONE) : Kit.s(Blocks.COBBLESTONE));
            }
            int y = surface(this.b, -8, -3) + 2;
            this.b.set(-8, y, -3, VillageBuilder.slab(Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM));
        }

        /** Das gestrandete Beiboot (kieloben) am Südwestufer, daneben die Gebeine. */
        private void wreck() {
            int bx = -6;
            int bz = 5;
            int y = Math.max(surface(this.b, bx, bz), surface(this.b, bx + 1, bz)) + 1;
            for (int dz = 0; dz <= 3; dz++) {
                Direction away = dz < 2 ? Direction.SOUTH : Direction.NORTH;
                this.b.set(bx, y, bz + dz, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.EAST, Half.TOP));
                this.b.set(bx + 1, y, bz + dz, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.WEST, Half.TOP));
                if (dz == 0 || dz == 3) {
                    this.b.set(bx, y, bz + dz, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, away.getOpposite(), Half.TOP));
                    this.b.set(bx + 1, y, bz + dz, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, away.getOpposite(), Half.TOP));
                }
            }
            // ein Ruder daneben im Sand
            this.b.set(bx + 3, surface(this.b, bx + 3, bz + 1) + 1, bz + 1, Kit.s(Blocks.SPRUCE_FENCE));
            // die Gebeine
            int gx = -3;
            int gz = 4;
            int gy = surface(this.b, gx, gz) + 1;
            this.b.set(gx, gy, gz, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 3));
            this.b.set(gx + 1, gy - 1, gz, Kit.s(Blocks.BONE_BLOCK).setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        }

        /** Zuckerrohr am Ufer, dürres Gras und tote Büsche auf dem Sand. */
        private void plants() {
            int rx = (int) Math.ceil(RX) + 1;
            int rz = (int) Math.ceil(RZ) + 1;
            for (int x = -rx; x <= rx; x++) {
                for (int z = -rz; z <= rz; z++) {
                    double d = reach(this.b, x, z);
                    if (d >= 1.0 || nearMark(x, z, 12)) {
                        continue;                       // nur auf der Insel, und das X bleibt frei
                    }
                    int y = surface(this.b, x, z);
                    if (!this.b.get(x, y + 1, z).isAir() || !this.b.get(x, y, z).is(Blocks.SAND)) {
                        continue;
                    }
                    float n = this.b.noise(x * 5, 917, z * 7);
                    if (y == -1 && n < 0.25f && this.wet(x, y, z)) {
                        int h = 1 + (int) (this.b.noise(x, 918, z) * 3.0f);
                        for (int i = 1; i <= h; i++) {
                            this.b.set(x, y + i, z, Kit.s(Blocks.SUGAR_CANE));
                        }
                    } else if (n < 0.07f) {
                        this.b.set(x, y + 1, z, Kit.s(Blocks.DEAD_BUSH));
                    } else if (n < 0.2f && d < 0.8) {
                        this.b.set(x, y + 1, z, Kit.s(Blocks.SHORT_DRY_GRASS));
                    }
                }
            }
        }

        /** Grenzt (x, y, z) an Wasser (für Zuckerrohr)? */
        private boolean wet(int x, int y, int z) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (this.b.get(x + d.getStepX(), y, z + d.getStepZ()).is(Blocks.WATER)) {
                    return true;
                }
            }
            return false;
        }
    }
}
