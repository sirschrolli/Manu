package io.github.sirschrolli.kingdomsatwar.worldgen.realm;

import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Der Bergfried eines kleinen Reichs (seit 3.0): ein hoher Wohnturm mit Gussgang und Zeltdach hinter einer kleinen Ringmauer mit
 * Ecktürmchen und Torturm (das Fallgitter ist herabgelassen). Im Turm unten Vorräte und Waffen, darüber der <b>Thronsaal</b> mit dem
 * Reichsbanner hinter dem Thron, darüber die Kammer des Herrschers mit der Schatztruhe, oben der Wehrgang. Im Hof ein Brunnen und ein
 * Unterstand. Eigene Koordinaten wie bei allen Burgen: Hofmitte bei (0, 0, 0), das Tor im Süden.
 */
public final class RealmKeep extends CastleKit {
    static final int PLATFORM = 15;
    static final int BLEND = 9;
    static final int HEIGHT = 30;
    /** Ringmauer: Linie bei ±12, Mauerkrone auf y = 6. */
    private static final int RING = 12;
    private static final int RING_TOP = 6;
    /** Der Turm: x −5..5, z −10..0; Böden auf 6 (Thronsaal), 12 (Kammer) und 18 (Wehrgang). */
    private static final int TX = 5;
    private static final int TN = -10;
    private static final int TS = 0;
    private static final int HALL = 6;
    private static final int UPPER = 12;
    private static final int ROOF = 18;

    private static final Keep KEEP = new Keep(TX, TN, TS, HALL, UPPER, ROOF);
    static final BlockPos STANDARD = KEEP.standard();
    static final BlockPos THRONE = KEEP.throne();
    static final BlockPos TREASURY = KEEP.treasury();

    public static final CastlePlan PLAN = new CastlePlan() {
        @Override
        public int platform() {
            return PLATFORM;
        }

        @Override
        public int blend() {
            return BLEND;
        }

        @Override
        public int height() {
            return HEIGHT;
        }

        @Override
        public BlockPos standard() {
            return STANDARD;
        }

        @Override
        public BlockPos throne() {
            return THRONE;
        }

        @Override
        public BlockPos treasury() {
            return TREASURY;
        }

        @Override
        public List<RealmCastle.Post> posts() {
            return List.of(
                    new RealmCastle.Post("crossbowman", 0, 11, RING),
                    new RealmCastle.Post("footman", -2, 1, RING - 3),
                    new RealmCastle.Post("footman", 2, 1, RING - 3),
                    new RealmCastle.Post("archer", -TX, ROOF + 1, -5),
                    new RealmCastle.Post("archer", TX, ROOF + 1, -5),
                    new RealmCastle.Post("knight", 2, HALL + 1, -3),
                    new RealmCastle.Post("lord", 0, HALL + 1, TN + 4));
        }

        @Override
        public void build(VillageBuilder b, Realm realm, CastleStyle style, ResourceKey<LootTable> treasury,
                ResourceKey<LootTable> armory, ResourceKey<LootTable> stores) {
            new RealmKeep(b, realm, style, treasury, armory, stores).build();
        }
    };

    private RealmKeep(VillageBuilder b, Realm realm, CastleStyle style, ResourceKey<LootTable> treasury, ResourceKey<LootTable> armory,
            ResourceKey<LootTable> stores) {
        super(b, realm, style, treasury, armory, stores);
    }

    @Override
    void build() {
        this.yard();
        this.ring();
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                this.turret(sx * RING, sz * RING);
            }
        }
        this.gateTower();
        this.keep(KEEP);
        this.shelter();
        this.well(-7, 5);
        this.lampPost(-3, 4);
        this.lampPost(3, 4);
    }

    // =================================================================================
    // Hof und Ringmauer
    // =================================================================================

    /** Hof: Wiese mit ausgetretenen Stellen, ein Weg vom Tor zum Turm. */
    private void yard() {
        for (int x = -RING + 1; x <= RING - 1; x++) {
            for (int z = -RING + 1; z <= RING - 1; z++) {
                boolean road = Math.abs(x) <= 1 && z > TS;
                this.b.set(x, 0, z, road ? (this.b.chance(x, 0, z, 0.15f) ? Blocks.COARSE_DIRT : this.s.path())
                        : this.b.noise(x, 1, z) < 0.07f ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK);
            }
        }
        for (int z = RING + 2; z <= PLATFORM; z++) {
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, 0, z, this.b.chance(x, 0, z, 0.2f) ? Blocks.COARSE_DIRT : this.s.path());
            }
        }
    }

    /** Die Ringmauer: Sockel, Mauer bis zur Krone, darauf Zinnen; außen kleine Strebepfeiler. */
    private void ring() {
        for (int i = -RING; i <= RING; i++) {
            for (int[] p : new int[][] {{i, RING}, {i, -RING}, {RING, i}, {-RING, i}}) {
                this.b.set(p[0], 0, p[1], this.s.base());
                this.wallColumn(p[0], p[1], 1, RING_TOP);
                this.merlon(p[0], RING_TOP + 1, p[1]);
            }
            // Strebepfeiler (jeder sechste Stein) mit einer Schräge obenauf
            if (Math.abs(i) < RING - 2 && Math.floorMod(i, 6) == 3) {
                for (Direction out : Direction.Plane.HORIZONTAL) {
                    int x = out.getStepX() != 0 ? out.getStepX() * (RING + 1) : i;
                    int z = out.getStepZ() != 0 ? out.getStepZ() * (RING + 1) : i;
                    if (out == Direction.SOUTH && Math.abs(i) <= 3) {
                        continue;
                    }
                    this.b.set(x, 0, z, this.s.base());
                    this.wallColumn(x, z, 1, 3);
                    this.b.set(x, 4, z, VillageBuilder.stairs(this.s.wallStairs(), out.getOpposite(), Half.BOTTOM));
                }
            }
        }
    }

    /** Ecktürmchen (3 × 3) mit spitzem Zeltdach. */
    private void turret(int cx, int cz) {
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                this.b.set(x, 0, z, this.s.base());
                for (int y = 1; y <= 9; y++) {
                    this.b.set(x, y, z, x != cx && z != cz && y % 3 == 0 ? this.s.trim().defaultBlockState() : this.stone(x, y, z));
                }
            }
        }
        // ein Schlitz zur Feldseite
        int sx = Integer.signum(cx);
        int sz = Integer.signum(cz);
        this.b.set(cx + sx, 5, cz, Blocks.AIR);
        this.b.set(cx, 5, cz + sz, Blocks.AIR);
        this.b.hipRoof(cx - 1, cz - 1, cx + 1, cz + 1, 10, this.s.roofStairs(), this.s.roof().defaultBlockState());
        this.b.set(cx, 12, cz, this.s.fence());
    }

    /** Der Torturm über dem Tor: Durchfahrt mit Spitzbogen, Fallgitter herabgelassen, oben eine Wehrplatte mit Zinnen. */
    private void gateTower() {
        this.squareTower(-2, RING - 1, 2, RING + 1, 10, 5);
        // Durchfahrt
        for (int z = RING - 1; z <= RING + 1; z++) {
            this.b.air(-1, 1, z, 1, 3, z);
            this.b.set(-1, 3, z, this.trimStairs(Direction.EAST, Half.TOP));
            this.b.set(1, 3, z, this.trimStairs(Direction.WEST, Half.TOP));
            this.b.set(-1, 0, z, this.s.path());
            this.b.set(0, 0, z, this.s.path());
            this.b.set(1, 0, z, this.s.path());
        }
        // das Fallgitter
        for (int x = -1; x <= 1; x++) {
            for (int y = 1; y <= 3; y++) {
                if (!(y == 3 && x != 0)) {
                    this.b.set(x, y, RING, Blocks.IRON_BARS);
                }
            }
        }
        // Schießscharten und Banner zur Feldseite, eine Leiter vom Hof auf die Wehrplatte
        this.b.set(0, 7, RING + 1, Blocks.AIR);
        this.wallBanner(-2, 7, RING + 2, Direction.SOUTH);
        this.wallBanner(2, 7, RING + 2, Direction.SOUTH);
        this.b.ladder(1, 1, 11, RING - 2, Direction.NORTH);
        this.b.air(1, 11, RING - 1, 1, 12, RING - 1);
        this.b.hangingLantern(0, 4, RING - 2, Blocks.LANTERN);
    }

    // =================================================================================
    // Im Hof
    // =================================================================================

    /** Ein Unterstand an der Ostmauer: Pfosten, Pultdach, Heu, Fässer und ein Holzstapel. */
    private void shelter() {
        int x0 = RING - 4;
        int x1 = RING - 1;
        for (int z = 3; z <= 9; z++) {
            for (int x = x0; x <= x1; x++) {
                this.b.set(x, 4, z, x == x0 ? this.s.woodSlab().defaultBlockState()
                        : VillageBuilder.stairs(this.s.woodStairs(), Direction.EAST, Half.BOTTOM));
            }
        }
        for (int z : new int[] {3, 9}) {
            for (int y = 1; y <= 3; y++) {
                this.b.set(x0, y, z, this.s.fence());
            }
        }
        this.b.set(x1, 1, 4, Blocks.HAY_BLOCK);
        this.b.set(x1, 1, 5, Blocks.HAY_BLOCK);
        this.b.set(x1, 2, 4, Blocks.HAY_BLOCK);
        this.b.set(x1, 1, 7, Blocks.BARREL);
        this.b.set(x1 - 1, 1, 8, Blocks.BARREL);
        this.b.set(x1, 1, 6, this.s.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        this.b.set(x1, 2, 6, this.s.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        this.b.set(x0 + 1, 1, 9, Blocks.SMITHING_TABLE);
    }
}
