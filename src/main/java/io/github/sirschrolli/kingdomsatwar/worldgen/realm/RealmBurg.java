package io.github.sirschrolli.kingdomsatwar.worldgen.realm;

import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Die Burg eines mittleren Reichs (seit 3.0): eine Ringmauer mit Wehrgang und Zinnen, vier runde Ecktürme mit Kegeldach, ein
 * Torhaus aus zwei Türmen (das Fallgitter herabgelassen), im Norden der Bergfried mit <b>Thronsaal</b>, Kammer des Herrschers und
 * Zeltdach, im Hof Kaserne, Stall, Schmiede, Brunnen und Treppen hinauf zum Wehrgang. Eigene Koordinaten wie bei allen Burgen:
 * Hofmitte bei (0, 0, 0), das Tor im Süden.
 */
public final class RealmBurg extends CastleKit {
    static final int PLATFORM = 26;
    static final int BLEND = 10;
    static final int HEIGHT = 36;
    /** Ringmauer: außen ±21, innen ±20; der Wehrgang oben auf y = 7. */
    private static final int RING = 21;
    private static final int WALK = 7;
    private static final double TOWER_R = 4.6;
    private static final int TOWER_TOP = 12;
    /** Torhaus: zwei Türme x 3..7 (beidseits), z 18..24, Wehrplatten auf y = 13. */
    private static final int GZ0 = RING - 3;
    private static final int GZ1 = RING + 3;
    private static final int GATE_TOP = 13;
    private static final Keep KEEP = new Keep(7, -19, -7, 6, 12, 18);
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
                    new RealmCastle.Post("archer", -10, WALK + 1, -(RING - 1)),
                    new RealmCastle.Post("archer", 10, WALK + 1, -(RING - 1)),
                    new RealmCastle.Post("archer", -(RING - 1), WALK + 1, -6),
                    new RealmCastle.Post("archer", RING - 1, WALK + 1, -6),
                    new RealmCastle.Post("crossbowman", -5, GATE_TOP + 1, RING),
                    new RealmCastle.Post("crossbowman", 5, GATE_TOP + 1, RING),
                    new RealmCastle.Post("footman", -4, 1, GZ0 - 3),
                    new RealmCastle.Post("footman", 4, 1, GZ0 - 3),
                    new RealmCastle.Post("footman", -8, 1, 6),
                    new RealmCastle.Post("footman", 8, 1, 6),
                    new RealmCastle.Post("captain", 0, 1, 12),
                    new RealmCastle.Post("knight", -3, KEEP.hall() + 1, -10),
                    new RealmCastle.Post("knight", 3, KEEP.hall() + 1, -10),
                    new RealmCastle.Post("lord", 0, KEEP.hall() + 1, KEEP.zn() + 4));
        }

        @Override
        public void build(VillageBuilder b, Realm realm, CastleStyle style, ResourceKey<LootTable> treasury,
                ResourceKey<LootTable> armory, ResourceKey<LootTable> stores) {
            new RealmBurg(b, realm, style, treasury, armory, stores).build();
        }
    };

    private RealmBurg(VillageBuilder b, Realm realm, CastleStyle style, ResourceKey<LootTable> treasury, ResourceKey<LootTable> armory,
            ResourceKey<LootTable> stores) {
        super(b, realm, style, treasury, armory, stores);
    }

    @Override
    void build() {
        this.yard();
        this.curtain();
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                this.cornerTower(sx * RING, sz * RING);
            }
        }
        this.gatehouse();
        this.walkStairs();
        this.keep(KEEP);
        this.barracks();
        this.stable();
        this.smithy();
        this.well(-7, 2);
        for (int[] p : new int[][] {{-3, 10}, {3, 10}, {-3, 16}, {3, 16}, {-10, 2}, {10, 2}, {-9, -9}, {9, -9}}) {
            this.lampPost(p[0], p[1]);
        }
    }

    // =================================================================================
    // Hof und Ringmauer
    // =================================================================================

    /** Hof: Wiese mit ausgetretenen Stellen, ein Weg vom Tor zum Bergfried und einer quer zu Kaserne und Stall. */
    private void yard() {
        for (int x = -RING + 2; x <= RING - 2; x++) {
            for (int z = -RING + 2; z <= RING - 2; z++) {
                boolean road = Math.abs(x) <= 1 && z > KEEP.zs() || Math.abs(z - 3) <= 1 && Math.abs(x) <= 11;
                this.b.set(x, 0, z, road ? (this.b.chance(x, 0, z, 0.14f) ? Blocks.COARSE_DIRT : this.s.path())
                        : this.b.noise(x, 1, z) < 0.07f ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK);
            }
        }
        for (int z = GZ1 + 1; z <= PLATFORM; z++) {
            for (int x = -2; x <= 2; x++) {
                this.b.set(x, 0, z, this.b.chance(x, 0, z, 0.2f) ? Blocks.COARSE_DIRT : this.s.path());
            }
        }
    }

    /** Die Ringmauer: zwei Steine dick, oben der Wehrgang, außen die Zinnen. */
    private void curtain() {
        for (int i = -RING; i <= RING; i++) {
            for (int d = 0; d <= 1; d++) {
                int line = RING - d;
                for (int[] p : new int[][] {{i, line}, {i, -line}, {line, i}, {-line, i}}) {
                    if (Math.abs(p[0]) > RING - d || Math.abs(p[1]) > RING - d) {
                        continue;
                    }
                    this.b.set(p[0], 0, p[1], this.s.base());
                    this.wallColumn(p[0], p[1], 1, WALK);
                    if (d == 0) {
                        this.merlon(p[0], WALK + 1, p[1]);
                    }
                }
            }
        }
        // Schießscharten in halber Höhe
        for (int i = -RING + 6; i <= RING - 6; i += 4) {
            for (int[] p : new int[][] {{i, RING}, {i, -RING}, {RING, i}, {-RING, i}}) {
                if (p[1] == RING && Math.abs(p[0]) <= 8) {
                    continue;
                }
                this.b.set(p[0], 4, p[1], Blocks.AIR);
            }
        }
    }

    /** Ein runder Eckturm mit Zinnen, darüber auf Pfosten ein spitzes Kegeldach mit der Fahne des Reichs. */
    private void cornerTower(int cx, int cz) {
        this.roundTower(cx, cz, TOWER_R, TOWER_TOP, 6);
        int sx = Integer.signum(cx);
        int sz = Integer.signum(cz);
        // Schlitze zur Feldseite, eine Tür vom Wehrgang her
        this.b.air(cx + sx * 4, 4, cz, cx + sx * 4, 5, cz);
        this.b.air(cx, 4, cz + sz * 4, cx, 5, cz + sz * 4);
        this.b.air(cx - sx * 4, WALK + 1, cz - sz, cx - sx * 4, WALK + 2, cz - sz);
        this.b.air(cx - sx, WALK + 1, cz - sz * 4, cx - sx, WALK + 2, cz - sz * 4);
        this.b.hangingLantern(cx, 5, cz, Blocks.LANTERN);
        this.b.hangingLantern(cx, TOWER_TOP - 1, cz, Blocks.LANTERN);
        for (int[] p : new int[][] {{3, 0}, {-3, 0}, {0, 3}, {0, -3}, {2, 2}, {2, -2}, {-2, 2}, {-2, -2}}) {
            for (int y = TOWER_TOP + 2; y <= TOWER_TOP + 3; y++) {
                this.b.set(cx + p[0], y, cz + p[1], this.s.fence());
            }
        }
        int peak = this.cone(cx, cz, TOWER_TOP + 4, 5.6);
        this.flag(cx, peak + 1, cz, 0);
    }

    /** Das Torhaus: zwei Türme, dazwischen über der Durchfahrt die Torstube; das Fallgitter ist herabgelassen. */
    private void gatehouse() {
        for (int side = -1; side <= 1; side += 2) {
            int x0 = side < 0 ? -7 : 3;
            this.squareTower(x0, GZ0, x0 + 4, GZ1, GATE_TOP, 6);
            this.b.hangingLantern(x0 + 2, 5, GZ0 + 3, Blocks.LANTERN);
            // Tür vom Hof und Leiter auf die Wehrplatte
            this.b.door(x0 + 2, 1, GZ0, this.s.door(), Direction.SOUTH);
            this.b.ladder(side < 0 ? x0 + 1 : x0 + 3, 1, GATE_TOP, GZ1 - 1, Direction.NORTH);
            this.wallBanner(x0 + 2, 9, GZ1 + 1, Direction.SOUTH);
        }
        // die Torstube über der Durchfahrt
        for (int x = -2; x <= 2; x++) {
            for (int z = GZ0; z <= GZ1; z++) {
                this.b.set(x, 0, z, this.s.path());
                this.b.air(x, 1, z, x, 4, z);
                for (int y = 5; y <= GATE_TOP; y++) {
                    boolean face = z == GZ0 || z == GZ1;
                    this.b.set(x, y, z, face || y == 5 || y == GATE_TOP ? this.stone(x, y, z) : Blocks.AIR.defaultBlockState());
                }
                if (z == GZ0 || z == GZ1) {
                    this.merlon(x, GATE_TOP + 1, z);
                }
            }
            this.b.set(x, 5, GZ0 + 1, this.s.planks());
        }
        // Spitzbogen vorn und hinten
        for (int z : new int[] {GZ0, GZ1}) {
            this.b.set(-2, 4, z, this.trimStairs(Direction.EAST, Half.TOP));
            this.b.set(2, 4, z, this.trimStairs(Direction.WEST, Half.TOP));
            this.b.set(-1, 4, z, this.trimStairs(Direction.EAST, Half.TOP));
            this.b.set(1, 4, z, this.trimStairs(Direction.WEST, Half.TOP));
        }
        // das Fallgitter
        for (int x = -2; x <= 2; x++) {
            for (int y = 1; y <= 4; y++) {
                if (y < 4 || x == 0) {
                    this.b.set(x, y, RING, Blocks.IRON_BARS);
                }
            }
        }
        // Fenster der Torstube, das Banner über dem Tor
        this.window(-1, 8, GZ1);
        this.window(1, 8, GZ1);
        this.wallBanner(0, 11, GZ1 + 1, Direction.SOUTH);
        this.b.hangingLantern(0, 3, GZ0 - 1, Blocks.LANTERN);
    }

    /** Treppen vom Hof hinauf zum Wehrgang, beiderseits des Torhauses. */
    private void walkStairs() {
        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k < WALK; k++) {
                int x = side * (9 + k);
                int z = RING - 2;
                for (int y = 1; y <= k; y++) {
                    this.wall(x, y, z);
                }
                this.b.set(x, k + 1, z, VillageBuilder.stairs(this.s.wallStairs(), side < 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM));
            }
        }
    }

    // =================================================================================
    // Im Hof
    // =================================================================================

    /** Die Kaserne an der Westmauer: Betten, Truhen, ein Tisch; Satteldach. */
    private void barracks() {
        int x0 = -RING + 2;
        int x1 = -12;
        int z0 = -3;
        int z1 = 9;
        this.hall(x0, x1, z0, z1, 4);
        this.b.door(x1, 1, 3, this.s.door(), Direction.WEST);
        for (int z = z0 + 1; z <= z1 - 1; z += 2) {
            if (z == 3) {
                continue;
            }
            this.b.bed(x0 + 2, 1, z, Blocks.BED.pick(this.realm.field()), Direction.WEST);
        }
        this.chest(x1 - 1, 1, z0 + 1, Direction.WEST, this.armory);
        this.b.set(x1 - 1, 1, z1 - 1, Blocks.BARREL);
        this.b.set(x0 + 4, 1, 3, this.s.fence());
        this.b.set(x0 + 4, 2, 3, VillageBuilder.slab(this.s.woodSlab(), SlabType.BOTTOM));
        this.b.hangingLantern((x0 + x1) / 2, 4, 3, Blocks.LANTERN);
        for (int z : new int[] {z0 + 2, z1 - 2}) {
            this.window(x1, 2, z);
        }
    }

    /** Der Stall an der Ostmauer: offen zum Hof, Raufen mit Heu, Tränken, Sattel auf dem Fass; Satteldach. */
    private void stable() {
        int x0 = 12;
        int x1 = RING - 2;
        int z0 = -3;
        int z1 = 9;
        this.hall(x0, x1, z0, z1, 4);
        // zum Hof offen: Pfosten statt Wand
        for (int z = z0 + 1; z <= z1 - 1; z++) {
            for (int y = 1; y <= 3; y++) {
                this.b.set(x0, y, z, (z - z0) % 3 == 0 ? this.s.log().defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
        }
        // Boxen mit Heu und Tränken
        for (int z = z0 + 1; z <= z1 - 1; z++) {
            this.b.set(x1 - 1, 1, z, (z - z0) % 3 == 0 ? this.s.fence().defaultBlockState()
                    : z % 2 == 0 ? Blocks.HAY_BLOCK.defaultBlockState() : Blocks.WATER_CAULDRON.defaultBlockState()
                            .setValue(LayeredCauldronBlock.LEVEL, 3));
            if ((z - z0) % 3 == 0) {
                for (int x = x0 + 2; x < x1 - 1; x++) {
                    this.b.set(x, 1, z, this.s.fence());
                }
            }
        }
        for (int z = z0 + 1; z <= z1 - 1; z += 3) {
            this.b.set(x0 + 2, 0, z + 1, Blocks.COARSE_DIRT);
        }
        this.b.hangingLantern((x0 + x1) / 2, 4, 3, Blocks.LANTERN);
    }

    /** Die Schmiede neben dem Torhaus: Amboss, Esse mit Rauchfang, Schleifstein, Wassertrog. */
    private void smithy() {
        int x0 = 10;
        int x1 = 16;
        int z0 = 11;
        int z1 = 16;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                this.b.set(x, 0, z, this.s.floor());
            }
        }
        for (int[] p : new int[][] {{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}}) {
            for (int y = 1; y <= 3; y++) {
                this.b.set(p[0], y, p[1], this.s.log());
            }
        }
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                this.b.set(x, 4, z, VillageBuilder.slab(this.s.roofSlab(), SlabType.BOTTOM));
            }
        }
        // die Esse aus Stein mit Rauchfang
        for (int x = x1 - 1; x <= x1; x++) {
            for (int z = z1 - 1; z <= z1; z++) {
                this.b.set(x, 1, z, this.s.base());
            }
        }
        this.b.set(x1 - 1, 2, z1 - 1, Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.NORTH));
        for (int y = 2; y <= 7; y++) {
            this.b.set(x1, y, z1, this.s.base());
        }
        this.b.set(x1, 8, z1, Blocks.CAMPFIRE);
        this.b.set(x0 + 2, 1, z0 + 2, Blocks.ANVIL);
        this.b.set(x0 + 1, 1, z1 - 1, Blocks.GRINDSTONE);
        this.b.set(x0 + 4, 1, z0 + 1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        this.b.set(x0 + 1, 1, z0 + 1, Blocks.SMITHING_TABLE);
        this.b.hangingLantern(x0 + 3, 3, z0 + 3, Blocks.LANTERN);
    }

    /** Ein einfaches Haus mit Mauern aus dem Holz und Stein des Reichs und einem Satteldach (First entlang z). */
    private void hall(int x0, int x1, int z0, int z1, int top) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean shell = x == x0 || x == x1 || z == z0 || z == z1;
                boolean post = (x == x0 || x == x1) && (z == z0 || z == z1);
                this.b.set(x, 0, z, shell ? this.s.base() : this.s.planks());
                for (int y = 1; y <= top; y++) {
                    if (post) {
                        this.b.set(x, y, z, this.s.log());
                    } else if (shell) {
                        this.b.set(x, y, z, y == 1 ? this.stone(x, y, z) : this.s.planks().defaultBlockState());
                    } else {
                        this.b.set(x, y, z, Blocks.AIR);
                    }
                }
            }
        }
        this.b.gableAlongZ(x0, x1, z0, z1, top + 1, this.s.roofStairs(), this.s.roof().defaultBlockState(),
                VillageBuilder.slab(this.s.roofSlab(), SlabType.BOTTOM), this.s.planks().defaultBlockState());
    }
}
