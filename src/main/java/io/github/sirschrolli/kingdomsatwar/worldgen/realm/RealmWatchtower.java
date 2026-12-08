package io.github.sirschrolli.kingdomsatwar.worldgen.realm;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Ein Wachturm an der Grenze (seit 3.0.1), in der Bauweise seines Reichs. Zwei Entwürfe:
 * <ul>
 *   <li><b>eckig:</b> ein Schaft von 5 × 5 auf rauem Sockel, mit Eckquadern und schmalen Fenstern; oben ruht auf Kragsteinen eine
 *       überstehende Plattform von 7 × 7 mit Brüstung, auf vier Eckpfosten ein Zeltdach mit der Glocke darunter und der Fahne obenauf;</li>
 *   <li><b>rund:</b> ein runder Turm mit Zinnenkranz, darüber auf Pfosten ein spitzes Kegeldach mit der Glocke und der Fahne.</li>
 * </ul>
 * Innen eine Leiter bis zur Luke in der Plattform, ein Zwischenboden und unten die Truhe der Wachstube; außen das Banner des Reichs,
 * zur Grenze hin und über der Tür. In eigenen Koordinaten zeigt die Tür nach Süden (ins Land), die Grenze liegt im Norden.
 */
final class RealmWatchtower extends CastleKit {
    private final RealmTowerPiece.Design design;
    private final int height;

    RealmWatchtower(VillageBuilder b, Realm realm, CastleStyle style, RealmTowerPiece.Design design, long seed) {
        super(b, realm, style, ModLootTables.REALM_WATCHTOWER, ModLootTables.REALM_WATCHTOWER, ModLootTables.REALM_WATCHTOWER);
        this.design = design;
        this.height = height(design, seed);
    }

    /** Die Höhe der Plattform (ihr Boden): eckig 10 bis 12, rund 11 bis 13. */
    static int height(RealmTowerPiece.Design design, long seed) {
        return (design == RealmTowerPiece.Design.SQUARE ? 10 : 11) + (int) Math.floorMod(seed >>> 17, 3L);
    }

    /** Wo die Glocke hängt (eigene Koordinaten). */
    static BlockPos bell(RealmTowerPiece.Design design, long seed) {
        int h = height(design, seed);
        return new BlockPos(0, h + 3, 0);
    }

    /** Wo die Turmwache steht (eigene Koordinaten): oben auf der Plattform, mit Blick über die Grenze. */
    static BlockPos post(RealmTowerPiece.Design design, long seed) {
        int h = height(design, seed);
        return design == RealmTowerPiece.Design.SQUARE ? new BlockPos(0, h + 1, -2) : new BlockPos(1, h + 1, 0);
    }

    @Override
    void build() {
        this.clearTrees();
        if (this.design == RealmTowerPiece.Design.SQUARE) {
            this.square();
        } else {
            this.round();
        }
    }

    /** Bäume, die in Turm, Plattform oder Dach ragen, weichen (nur Stämme und Laub; der Boden bleibt). */
    private void clearTrees() {
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                for (int y = 0; y <= this.height + 14; y++) {
                    BlockState state = this.b.get(x, y, z);
                    if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(Blocks.VINE)) {
                        this.b.set(x, y, z, Blocks.AIR);
                    }
                }
            }
        }
    }

    // =================================================================================
    // Eckig
    // =================================================================================

    private void square() {
        int h = this.height;
        int mid = h / 2 + 1;
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                this.b.column(x, z, this.s.base().defaultBlockState(), h + 12);
            }
        }
        for (int y = 0; y < h; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean shell = Math.abs(x) == 2 || Math.abs(z) == 2;
                    boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                    if (y == 0) {
                        this.b.set(x, 0, z, shell ? this.s.base() : this.s.floor());
                    } else if (shell && y <= 2) {
                        this.b.set(x, y, z, this.s.base());
                    } else if (corner) {
                        // Eckquader: abwechselnd Zierstein und Mauerwerk
                        this.b.set(x, y, z, y % 2 == 0 ? this.s.trim().defaultBlockState() : this.stone(x, y, z));
                    } else if (shell) {
                        this.wall(x, y, z);
                    } else {
                        this.b.set(x, y, z, y == mid ? this.s.planks() : Blocks.AIR);
                    }
                }
            }
        }
        this.entrance(0, 2);
        this.b.ladder(0, 1, h, -1, Direction.SOUTH);
        // schmale Fenster (zur Grenze hin neben der Leiter, die an der Nordwand lehnt)
        for (int y : new int[] {5, h - 2}) {
            this.window(y == 5 ? 1 : -1, y, -2);
            this.window(2, y, 0);
            this.window(-2, y, 0);
            if (y > 5) {
                this.window(0, y, 2);
            }
        }
        // die Plattform auf Kragsteinen, mit der Luke über der Leiter
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                this.b.set(x, h, z, this.s.planks());
            }
        }
        this.hatch(0, h, -1);
        for (int i = -2; i <= 2; i++) {
            this.b.set(i, h - 1, -3, VillageBuilder.stairs(this.s.woodStairs(), Direction.SOUTH, Half.TOP));
            this.b.set(i, h - 1, 3, VillageBuilder.stairs(this.s.woodStairs(), Direction.NORTH, Half.TOP));
            this.b.set(-3, h - 1, i, VillageBuilder.stairs(this.s.woodStairs(), Direction.EAST, Half.TOP));
            this.b.set(3, h - 1, i, VillageBuilder.stairs(this.s.woodStairs(), Direction.WEST, Half.TOP));
        }
        // Brüstung und Eckpfosten, darauf das Zeltdach (innen eine Balkendecke für die Glocke)
        for (int i = -3; i <= 3; i++) {
            for (int[] p : new int[][] {{i, -3}, {i, 3}, {-3, i}, {3, i}}) {
                boolean corner = Math.abs(p[0]) == 3 && Math.abs(p[1]) == 3;
                if (corner) {
                    for (int y = h + 1; y <= h + 3; y++) {
                        this.b.set(p[0], y, p[1], this.s.log());
                    }
                } else {
                    this.b.set(p[0], h + 1, p[1], this.s.fence());
                }
            }
        }
        this.b.fill(-3, h + 4, -3, 3, h + 4, 3, this.s.planks());
        int peak = this.b.hipRoof(-4, -4, 4, 4, h + 4, this.s.roofStairs(), this.s.roof().defaultBlockState());
        this.b.set(0, h + 3, 0, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
                .setValue(BellBlock.FACING, Direction.SOUTH));
        this.b.hangingLantern(2, h + 3, 2, Blocks.LANTERN);
        this.b.hangingLantern(-2, h + 3, -2, Blocks.LANTERN);
        this.wallBanner(0, h - 3, -3, Direction.NORTH);
        this.wallBanner(0, 5, 3, Direction.SOUTH);
        this.flag(0, peak + 1, 0, 0);
        this.chest(1, 1, -1, Direction.WEST, this.stores);
    }

    // =================================================================================
    // Rund
    // =================================================================================

    private void round() {
        int h = this.height;
        int mid = h / 2 + 1;
        double r = 3.2;
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                if (Math.sqrt(x * x + z * z) <= r) {
                    this.b.column(x, z, this.s.base().defaultBlockState(), h + 14);
                }
            }
        }
        this.roundTower(0, 0, r, h, mid);
        // unten rauer Sockel
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= r && d > r - 1.5) {
                    this.b.set(x, 1, z, this.s.base());
                    this.b.set(x, 2, z, this.s.base());
                }
            }
        }
        this.entrance(0, 3);
        this.b.ladder(0, 1, h, -1, Direction.SOUTH);
        this.hatch(0, h, -1);
        for (int y : new int[] {5, h - 3}) {
            this.window(0, y, -3);
            this.window(3, y, 0);
            this.window(-3, y, 0);
            if (y > 5) {
                this.window(0, y, 3);
            }
        }
        // oben ein offener Umgang: nur ein Kranz niedriger Zinnen (jeder zweite Stein), darüber frei bis zum Dach – die Turmwache
        // sieht hinaus, und man sieht sie; vier Pfosten auf dem Mauerkranz tragen das Kegeldach
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= r && d > r - 1.5) {
                    this.b.set(x, h + 2, z, Blocks.AIR);
                    if (Math.floorMod(x + z, 2) != 0) {
                        this.b.set(x, h + 1, z, Blocks.AIR);
                    }
                }
            }
        }
        for (int[] p : new int[][] {{2, 2}, {2, -2}, {-2, 2}, {-2, -2}}) {
            for (int y = h + 1; y <= h + 3; y++) {
                this.b.set(p[0], y, p[1], this.s.log());
            }
        }
        double roof = 3.9;
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                if (Math.sqrt(x * x + z * z) <= roof - 1.25) {
                    this.b.set(x, h + 4, z, this.s.planks());
                }
            }
        }
        int peak = this.cone(0, 0, h + 4, roof);
        this.b.set(0, h + 3, 0, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
                .setValue(BellBlock.FACING, Direction.SOUTH));
        this.b.hangingLantern(-1, h + 3, 1, Blocks.LANTERN);
        this.wallBanner(0, h - 3, -4, Direction.NORTH);
        this.wallBanner(0, 5, 4, Direction.SOUTH);
        this.flag(0, peak + 1, 0, 0);
        this.chest(1, 1, -1, Direction.WEST, this.stores);
    }

    // =================================================================================
    // Teile
    // =================================================================================

    /** Tür in der Südwand bei z = {@code wall}, mit Sturz und einer Schwelle davor. */
    private void entrance(int x, int wall) {
        this.b.column(x, wall + 1, this.s.base().defaultBlockState(), 3);
        this.b.set(x, 0, wall + 1, this.s.path());
        this.b.door(x, 1, wall, this.s.door(), Direction.NORTH);
        this.b.set(x, 3, wall, this.s.trim());
    }

    /** Die Luke über der Leiter (geschlossen; wer hinauf will, öffnet sie). */
    private void hatch(int x, int y, int z) {
        this.b.set(x, y, z, this.s.trapdoor().defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP)
                .setValue(TrapDoorBlock.FACING, Direction.SOUTH));
    }
}
