package io.github.sirschrolli.kingdomsatwar.worldgen.realm;

import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Werkzeug für die Burgen der kleineren Reiche (seit 3.0, {@link DesignedCastle}): Mauerwerk mit Moos und
 * Bruchstellen nach der Bauweise des Reichs, Zinnen, runde und eckige Türme mit Kegel- und Zeltdach, Fahnen, Banner im Wappen des
 * Reichs, Fenster, Laternen und Truhen.
 */
abstract class CastleKit {
    protected final VillageBuilder b;
    protected final Realm realm;
    protected final CastleStyle s;
    protected final ResourceKey<LootTable> treasury;
    protected final ResourceKey<LootTable> armory;
    protected final ResourceKey<LootTable> stores;

    CastleKit(VillageBuilder b, Realm realm, CastleStyle style, ResourceKey<LootTable> treasury, ResourceKey<LootTable> armory,
            ResourceKey<LootTable> stores) {
        this.b = b;
        this.realm = realm;
        this.s = style;
        this.treasury = treasury;
        this.armory = armory;
        this.stores = stores;
    }

    abstract void build();

    // =================================================================================
    // Mauerwerk
    // =================================================================================

    /**
     * Ein Mauerstein: meist der Stein des Reichs, unten öfter bemoost, sonst verwittert – seit 1.0 Beta 12 in Flecken (eine Zelle
     * von 3 × 3 × 3 Blöcken entscheidet gemeinsam, einzelne Steine streuen darüber hinaus), wie bei den Stammburgen.
     */
    protected BlockState stone(int x, int y, int z) {
        float n = this.b.noise(x, y, z);
        float patch = this.b.noise(Math.floorDiv(x, 3) + 977, Math.floorDiv(y, 3) - 431, Math.floorDiv(z, 3) + 613);
        if (y < 4 && (n < 0.14f || patch < 0.25f && n < 0.45f)) {
            return this.s.wallMossy().defaultBlockState();
        }
        if (n > 0.9f || patch > 0.72f && n > 0.3f) {
            return this.s.wallWorn().defaultBlockState();
        }
        return this.s.wall().defaultBlockState();
    }

    protected void wall(int x, int y, int z) {
        this.b.set(x, y, z, this.stone(x, y, z));
    }

    /** Eine Säule aus Mauerwerk von {@code y0} bis {@code y1}. */
    protected void wallColumn(int x, int z, int y0, int y1) {
        for (int y = y0; y <= y1; y++) {
            this.wall(x, y, z);
        }
    }

    /** Brüstung: immer ein Stein, auf jeder zweiten Stelle ein zweiter (Zinne). */
    protected void merlon(int x, int y, int z) {
        this.wall(x, y, z);
        if (Math.floorMod(x + z, 2) == 0) {
            this.wall(x, y + 1, z);
        }
    }

    protected BlockState trimStairs(Direction facing, Half half) {
        return VillageBuilder.stairs(this.s.trimStairs(), facing, half);
    }

    protected BlockState roofStairs(Direction facing, Half half) {
        return VillageBuilder.stairs(this.s.roofStairs(), facing, half);
    }

    protected static BlockState chain() {
        return Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y);
    }

    /** Ein Fenster aus dem Glas des Reichs. */
    protected void window(int x, int y, int z) {
        this.b.set(x, y, z, this.s.window());
    }

    // =================================================================================
    // Türme
    // =================================================================================

    /**
     * Ein runder Turm (Halbmesser {@code r}) von y = 0 bis {@code top}: Mauerschale, innen hohl mit Böden auf {@code floors},
     * oben Zinnen. Gibt nichts zurück; das Dach setzt {@link #cone}.
     */
    protected void roundTower(int cx, int cz, double r, int top, int... floors) {
        int reach = (int) Math.ceil(r);
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                double d = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
                if (d > r) {
                    continue;
                }
                boolean shell = d > r - 1.5;
                this.b.set(x, 0, z, shell ? this.s.base() : this.s.floor());
                for (int y = 1; y <= top; y++) {
                    if (shell) {
                        // seit 1.0 Beta 12: ein Sockel aus dem Grundstein und ein Gesims unter der Brüstung
                        if (y <= 1) {
                            this.b.set(x, y, z, this.s.base());
                        } else if (y == top - 1 && d > r - 1.0) {
                            this.b.set(x, y, z, this.s.trim());
                        } else {
                            this.wall(x, y, z);
                        }
                    } else {
                        boolean floor = false;
                        for (int f : floors) {
                            floor |= y == f;
                        }
                        this.b.set(x, y, z, floor ? this.s.planks() : Blocks.AIR);
                    }
                }
                if (shell) {
                    this.merlon(x, top + 1, z);
                } else {
                    this.b.set(x, top, z, this.s.planks());
                }
            }
        }
    }

    /**
     * Steiles Kegeldach (seit 1.0 Beta 12 wie bei den Stammburgen, doppelt so steil wie vorher und ohne Löcher): Ring um Ring
     * einen Block nach innen, je Ring eine Schicht volle Blöcke und darauf Dachtreppen (an den Ecken des Rings Ecktreppen). Der
     * unterste Ring ist breiter und deckt die Mauer darunter. Gibt die Höhe der Spitze zurück.
     */
    protected int cone(int cx, int cz, int y0, double r0) {
        int y = y0;
        // (ein Ring unter einem Block Halbmesser wäre nur noch die Mitte mit einer schiefen Treppe – dort sitzt gleich die Spitze;
        // der letzte Ring ist voll, damit die Spitze auf etwas steht)
        for (double r = r0; r >= 1.0; r -= 1.0) {
            double inner = y == y0 ? r - 2.2 : r < 2.0 ? -1.0 : r - 1.5;
            int reach = (int) Math.ceil(r);
            for (int x = cx - reach; x <= cx + reach; x++) {
                for (int z = cz - reach; z <= cz + reach; z++) {
                    double d = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
                    if (d > r || d <= inner) {
                        continue;
                    }
                    this.b.set(x, y, z, this.s.roof());
                    this.b.set(x, y + 1, z, d > r - 1.0 ? this.ringStair(this.s.roofStairs(), Half.BOTTOM, x - cx, z - cz, r)
                            : this.s.roof().defaultBlockState());
                }
            }
            y += 2;
        }
        this.b.set(cx, y, cz, this.s.roof());
        return y;
    }

    /**
     * Eine Treppe im Ring (Radius {@code r}) um eine Mitte, an der Stelle {@code dx}/{@code dz}: die hohe Seite zur Mitte; wo der
     * Ring nach beiden Seiten endet (eine Außenecke), eine Ecktreppe. Halb {@code TOP}: als Kragstein (umgedreht).
     */
    protected BlockState ringStair(Block stairs, Half half, int dx, int dz, double r) {
        Direction inX = dx > 0 ? Direction.WEST : Direction.EAST;
        Direction inZ = dz > 0 ? Direction.NORTH : Direction.SOUTH;
        boolean outX = dx != 0 && Math.sqrt((dx + Integer.signum(dx)) * (double) (dx + Integer.signum(dx)) + dz * (double) dz) > r;
        boolean outZ = dz != 0 && Math.sqrt(dx * (double) dx + (dz + Integer.signum(dz)) * (double) (dz + Integer.signum(dz))) > r;
        if (outX && outZ) {
            Direction facing = Math.abs(dx) >= Math.abs(dz) ? inX : inZ;
            Direction other = facing == inX ? inZ : inX;
            return VillageBuilder.stairs(stairs, facing, half, other == facing.getCounterClockWise()
                    ? net.minecraft.world.level.block.state.properties.StairsShape.OUTER_LEFT
                    : net.minecraft.world.level.block.state.properties.StairsShape.OUTER_RIGHT);
        }
        Direction facing = outX ? inX : outZ ? inZ : Math.abs(dx) >= Math.abs(dz) ? inX : inZ;
        return VillageBuilder.stairs(stairs, facing, half);
    }

    /** In welche Richtung eine Stelle (relativ zur Mitte) nach außen zeigt. */
    protected static Direction facingAway(int dx, int dz) {
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    /** Ein eckiger Turm ({@code x0..x1}, {@code z0..z1}) bis {@code top}, hohl, mit Böden und Zinnen. */
    protected void squareTower(int x0, int z0, int x1, int z1, int top, int... floors) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean shell = x == x0 || x == x1 || z == z0 || z == z1;
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                this.b.set(x, 0, z, shell ? this.s.base() : this.s.floor());
                for (int y = 1; y <= top; y++) {
                    if (shell) {
                        // seit 1.0 Beta 12 mit einem Sockel aus dem Grundstein
                        this.b.set(x, y, z, y <= 1 ? this.s.base().defaultBlockState()
                                : corner && y % 4 == 0 ? this.s.trim().defaultBlockState() : this.stone(x, y, z));
                    } else {
                        boolean floor = false;
                        for (int f : floors) {
                            floor |= y == f;
                        }
                        this.b.set(x, y, z, floor || y == top ? this.s.planks() : Blocks.AIR);
                    }
                }
                if (shell) {
                    this.merlon(x, top + 1, z);
                }
            }
        }
    }

    /** Fahnenstange mit dem Banner des Reichs obendrauf. */
    protected void flag(int x, int y, int z, int rotation) {
        for (int k = 0; k < 3; k++) {
            this.b.set(x, y + k, z, this.s.fence());
        }
        this.standingBanner(x, y + 3, z, rotation);
    }

    /** Laterne auf einem Zaunpfahl. */
    protected void lampPost(int x, int z) {
        this.b.set(x, 1, z, this.s.fence());
        this.b.set(x, 2, z, this.s.fence());
        this.b.set(x, 3, z, Blocks.LANTERN);
    }

    // =================================================================================
    // Truhen und Banner
    // =================================================================================

    protected void chest(int x, int y, int z, Direction facing, ResourceKey<LootTable> loot) {
        this.b.chest(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), loot);
    }

    /** Banner an einer Wand ({@code facing}: wohin es zeigt). */
    protected void wallBanner(int x, int y, int z, Direction facing) {
        BlockPos pos = this.b.world(x, y, z);
        if (!this.b.inside(pos)) {
            return;
        }
        this.b.set(x, y, z, this.realm.wallBanner().defaultBlockState().setValue(WallBannerBlock.FACING, facing));
        this.paint(pos);
    }

    /** Stehendes Banner (Drehung 0..15 in Sechzehnteln). */
    protected void standingBanner(int x, int y, int z, int rotation) {
        BlockPos pos = this.b.world(x, y, z);
        if (!this.b.inside(pos)) {
            return;
        }
        this.b.set(x, y, z, this.realm.standingBanner().defaultBlockState()
                .setValue(BannerBlock.ROTATION, RotationSegment.convertToSegment(rotation * 22.5f)));
        this.paint(pos);
    }

    private void paint(BlockPos pos) {
        if (this.b.level.getBlockEntity(pos) instanceof BannerBlockEntity banner) {
            banner.applyComponentsFromItemStack(this.realm.banner(this.b.level.registryAccess()));
            banner.setChanged();
        }
    }

    /** Das dreibahnige Reichsbanner an der Wand hinter dem Thron (hier wird die Burg erobert). */
    protected void standard(BlockPos standard) {
        for (int x = -1; x <= 1; x++) {
            this.wallBanner(standard.getX() + x, standard.getY() + 1, standard.getZ(), Direction.SOUTH);
        }
    }

    /** Der Thron auf einem Podest, mit Armlehnen und Laternen (der Thron selbst bei {@code throne}, mit Blick nach Süden). */
    protected void throne(BlockPos throne, int halfWidth) {
        int y = throne.getY() - 1;
        int z = throne.getZ();
        for (int x = -halfWidth; x <= halfWidth; x++) {
            this.b.set(x, y, z + 1, this.trimStairs(Direction.NORTH, Half.BOTTOM));
            this.b.set(x, y, z, this.s.trim());
        }
        this.b.set(throne.getX(), throne.getY(), z, VillageBuilder.stairs(this.s.woodStairs(), Direction.NORTH, Half.BOTTOM));
        for (int side = -1; side <= 1; side += 2) {
            this.b.set(throne.getX() + side, throne.getY(), z, this.trimStairs(side < 0 ? Direction.EAST : Direction.WEST, Half.TOP));
            this.b.set(throne.getX() + side * 2, throne.getY(), z, Blocks.LANTERN);
        }
    }

    // =================================================================================
    // Der Bergfried
    // =================================================================================

    /** Das Dach des Bergfrieds. */
    public enum KeepRoof {
        /** Ein Zeltdach über dem Wehrgang. */
        HIP,
        /** Ein steiles, hohes Zeltdach. */
        SPIRE,
        /** Flach mit Zinnen; an einer Ecke ein Wachtürmchen mit Spitzdach. */
        FLAT
    }

    /**
     * Ein Bergfried: x {@code cx}−{@code half}..{@code cx}+{@code half}, z {@code zn}..{@code zs} (Eingang im Süden bei x = cx);
     * Böden auf {@code hall} (Thronsaal), {@code upper} (Kammer des Herrschers) und {@code roof} (Wehrgang).
     */
    protected record Keep(int cx, int half, int zn, int zs, int hall, int upper, int roof, KeepRoof top) {
        /** Mitte des dreibahnigen Reichsbanners an der Nordwand des Thronsaals. */
        BlockPos standard() {
            return new BlockPos(this.cx, this.hall + 3, this.zn + 1);
        }

        BlockPos throne() {
            return new BlockPos(this.cx, this.hall + 2, this.zn + 2);
        }

        BlockPos treasury() {
            return new BlockPos(this.cx - 3, this.upper + 1, this.zn + 1);
        }

        int mid() {
            return (this.zn + this.zs) / 2;
        }

        /** Wie hoch der Bergfried samt Dach und Fahne reicht. */
        int peak() {
            int inner = Math.max(1, Math.min(this.half * 2 - 3, this.zs - this.zn - 3));
            // (die Scharwachtürmchen an den vorderen Ecken reichen seit 1.0 Beta 12 bis zwölf Blöcke über den Wehrgang)
            return Math.max(this.roof + 12, switch (this.top) {
                case HIP -> this.roof + 1 + (inner + 1) / 2 + 4;
                case SPIRE -> this.roof + 1 + inner + 4;
                case FLAT -> this.roof + 12;
            });
        }
    }

    protected void keep(Keep k) {
        this.keepShell(k);
        this.keepGround(k);
        this.keepHall(k);
        this.keepChamber(k);
        this.keepBattlements(k);
    }

    /** Mauern und Böden, der Eingang mit Bogen, die Leiter durch alle Geschosse, die Fenster. */
    private void keepShell(Keep k) {
        int h = k.half();
        int c = k.cx();
        for (int x = -h; x <= h; x++) {
            for (int z = k.zn(); z <= k.zs(); z++) {
                boolean shell = x == -h || x == h || z == k.zn() || z == k.zs();
                boolean corner = (x == -h || x == h) && (z == k.zn() || z == k.zs());
                this.b.set(c + x, 0, z, shell ? this.s.base() : this.s.floor());
                for (int y = 1; y < k.roof(); y++) {
                    if (shell) {
                        boolean course = y == k.hall() || y == k.upper();
                        this.b.set(c + x, y, z, corner || course ? this.s.trim().defaultBlockState() : this.stone(c + x, y, z));
                    } else {
                        this.b.set(c + x, y, z, y == k.hall() || y == k.upper() ? this.s.planks() : Blocks.AIR);
                    }
                }
            }
        }
        // der Eingang mit Bogen und Banner darüber
        this.b.door(c, 1, k.zs(), this.s.door(), Direction.NORTH);
        this.b.set(c - 1, 3, k.zs(), this.trimStairs(Direction.EAST, Half.TOP));
        this.b.set(c + 1, 3, k.zs(), this.trimStairs(Direction.WEST, Half.TOP));
        this.b.set(c, 3, k.zs() + 1, this.trimStairs(Direction.NORTH, Half.TOP));
        this.wallBanner(c, 5, k.zs() + 1, Direction.SOUTH);
        // Leiter durch alle Böden bis auf den Wehrgang (Südostecke)
        this.b.ladder(c + h - 1, 1, k.roof(), k.zs() - 1, Direction.NORTH);
        // Fenster: unten Schlitze, im Saal und in der Kammer Glas
        int mid = k.mid();
        for (int side = -1; side <= 1; side += 2) {
            this.b.set(c + side * h, 3, mid, Blocks.AIR);
            for (int z : new int[] {mid - 2, mid + 2}) {
                for (int y : new int[] {k.hall() + 2, k.hall() + 3, k.upper() + 2, k.upper() + 3}) {
                    this.window(c + side * h, y, z);
                }
            }
        }
        for (int x = 3; x <= h - 2; x += 2) {
            for (int side = -1; side <= 1; side += 2) {
                for (int y : new int[] {k.hall() + 2, k.hall() + 3, k.upper() + 2, k.upper() + 3}) {
                    this.window(c + side * x, y, k.zs());
                }
            }
        }
        // höhere Bergfriede: noch ein Fensterpaar über der Kammer
        if (k.roof() - k.upper() >= 7) {
            for (int side = -1; side <= 1; side += 2) {
                this.window(c + side * h, k.roof() - 2, mid);
            }
        }
    }

    /** Unten: Vorräte und Waffen. */
    private void keepGround(Keep k) {
        int h = k.half();
        int c = k.cx();
        this.chest(c - h + 1, 1, k.zn() + 1, Direction.SOUTH, this.stores);
        this.chest(c + h - 1, 1, k.zn() + 1, Direction.SOUTH, this.armory);
        this.b.set(c - h + 1, 1, k.zn() + 2, Blocks.BARREL);
        this.b.set(c - h + 2, 1, k.zn() + 1, Blocks.BARREL);
        this.b.set(c - h + 1, 2, k.zn() + 1, Blocks.BARREL);
        this.b.set(c + h - 2, 1, k.zn() + 1, Blocks.GRINDSTONE);
        this.b.set(c - h + 1, 1, k.mid() + 2, Blocks.HAY_BLOCK);
        this.b.set(c - h + 1, 1, k.mid() + 3, Blocks.HAY_BLOCK);
        this.b.hangingLantern(c, k.hall() - 1, k.mid(), Blocks.LANTERN);
    }

    /** Der Thronsaal: Teppich zum Podest, der Thron unter dem dreibahnigen Reichsbanner, Fahnen an den Wänden. */
    private void keepHall(Keep k) {
        int h = k.half();
        int c = k.cx();
        int floor = k.hall();
        for (int z = k.zn() + 3; z <= k.zs() - 1; z++) {
            for (int x = -2; x <= 2; x++) {
                this.b.set(c + x, floor + 1, z, Math.abs(x) == 2 ? this.trimCarpet() : this.carpet());
            }
        }
        this.throne(k.throne(), 3);
        this.standard(k.standard());
        this.wallBanner(c - h + 1, floor + 4, k.mid(), Direction.EAST);
        this.wallBanner(c + h - 1, floor + 4, k.mid(), Direction.WEST);
        this.b.set(c, k.upper() - 1, k.mid(), chain());
        this.b.hangingLantern(c, k.upper() - 2, k.mid(), Blocks.LANTERN);
        this.b.set(c - h + 1, floor + 1, k.zs() - 1, Blocks.BARREL);
        for (int side = -1; side <= 1; side += 2) {
            this.b.set(c + side * (h - 1), floor + 1, k.zn() + 1, this.s.planks());
            this.b.set(c + side * (h - 1), floor + 2, k.zn() + 1, Blocks.LANTERN);
        }
    }

    /** Die Kammer des Herrschers: Bett in den Farben des Reichs, Schatztruhe, Bücher, Kartentisch. */
    private void keepChamber(Keep k) {
        int c = k.cx();
        int floor = k.upper();
        int mid = k.mid();
        this.b.bed(c - 3, floor + 1, mid - 1, Blocks.BED.pick(this.realm.field()), Direction.NORTH);
        BlockPos chest = k.treasury();
        this.chest(chest.getX(), chest.getY(), chest.getZ(), Direction.SOUTH, this.treasury);
        for (int x : new int[] {-1, 1}) {
            this.b.set(c + x, floor + 1, k.zn() + 1, Blocks.BOOKSHELF);
            this.b.set(c + x, floor + 2, k.zn() + 1, Blocks.BOOKSHELF);
        }
        this.b.set(c + 3, floor + 1, mid - 1, Blocks.CARTOGRAPHY_TABLE);
        this.b.set(c + 3, floor + 1, mid - 2, Blocks.LECTERN);
        for (int x = -2; x <= 2; x++) {
            for (int z = mid; z <= mid + 2; z++) {
                this.b.set(c + x, floor + 1, z, this.carpet());
            }
        }
        this.wallBanner(c - 3, floor + 4, k.zn() + 1, Direction.SOUTH);
        this.b.hangingLantern(c, k.roof() - 1, mid, Blocks.LANTERN);
    }

    /** Der Wehrgang: auf Kragsteinen vorgekragt, mit Zinnen; darüber ein Zeltdach (flach, steil oder ein Wachtürmchen). */
    private void keepBattlements(Keep k) {
        int h = k.half();
        int c = k.cx();
        int roof = k.roof();
        for (int x = -h - 1; x <= h + 1; x++) {
            for (int z = k.zn() - 1; z <= k.zs() + 1; z++) {
                boolean edgeX = x == -h - 1 || x == h + 1;
                boolean edgeZ = z == k.zn() - 1 || z == k.zs() + 1;
                if (!edgeX && !edgeZ) {
                    continue;
                }
                if (!(edgeX && edgeZ)) {
                    Direction in = edgeX ? (x < 0 ? Direction.EAST : Direction.WEST) : (z < k.mid() ? Direction.SOUTH : Direction.NORTH);
                    this.b.set(c + x, roof - 1, z, this.trimStairs(in, Half.TOP));
                }
                this.b.set(c + x, roof, z, this.s.trim());
                this.merlon(c + x, roof + 1, z);
            }
        }
        for (int x = -h; x <= h; x++) {
            for (int z = k.zn(); z <= k.zs(); z++) {
                if (x == h - 1 && z == k.zs() - 1) {
                    continue;
                }
                this.b.set(c + x, roof, z, VillageBuilder.slab(this.s.wallSlab(), net.minecraft.world.level.block.state.properties.SlabType.TOP));
            }
        }
        switch (k.top()) {
            case HIP -> {
                int peak = this.b.hipRoof(c - h + 2, k.zn() + 2, c + h - 2, k.zs() - 2, roof + 1, this.s.roofStairs(),
                        this.s.roof().defaultBlockState());
                this.flag(c, peak + 1, k.mid(), 0);
            }
            case SPIRE -> {
                int peak = this.spire(c - h + 2, k.zn() + 2, c + h - 2, k.zs() - 2, roof + 1);
                this.flag(c, peak + 1, k.mid(), 0);
            }
            case FLAT -> {
                // ein Wachtürmchen an der Nordwestecke, darüber die Fahne
                int x0 = c - h;
                int z0 = k.zn();
                for (int x = x0; x <= x0 + 2; x++) {
                    for (int z = z0; z <= z0 + 2; z++) {
                        boolean rim = x != x0 + 1 || z != z0 + 1;
                        for (int y = roof + 1; y <= roof + 4; y++) {
                            this.b.set(x, y, z, rim ? (y == roof + 3 ? this.s.trim().defaultBlockState() : this.stone(x, y, z))
                                    : Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                this.b.set(x0 + 1, roof + 2, z0 + 2, Blocks.AIR);
                this.b.set(x0 + 2, roof + 2, z0 + 1, Blocks.AIR);
                int peak = this.b.hipRoof(x0 - 1, z0 - 1, x0 + 3, z0 + 3, roof + 5, this.s.roofStairs(), this.s.roof().defaultBlockState());
                this.flag(x0 + 1, peak + 1, z0 + 1, 0);
            }
        }
        // seit 1.0 Beta 12: an den beiden vorderen Ecken des Wehrgangs je ein Scharwachtürmchen – rund an breiten Bergfrieden,
        // klein und eckig an schmalen (sonst drängen sich die Dächer)
        for (int side = -1; side <= 1; side += 2) {
            java.util.function.BiPredicate<Integer, Integer> inside = (x, z) -> Math.abs(x - c) <= h + 1 && z >= k.zn() - 1
                    && z <= k.zs() + 1;
            if (h >= 6) {
                this.bartizan(c + side * (h + 1), k.zs() + 1, roof, inside);
            } else {
                this.smallBartizan(c + side * (h + 1), k.zs() + 1, side, roof, inside);
            }
        }
    }

    /**
     * Kleines, eckiges Scharwachtürmchen (3 × 3, seit 1.0 Beta 12) für schmale Bergfriede: auf einem Kranz aus Kragsteinen,
     * mit Sehschlitzen nach außen und einem steilen Helm mit Knauf. {@code side}: zu welcher Seite (x) die Ecke zeigt.
     */
    protected void smallBartizan(int cx, int cz, int side, int floor, java.util.function.BiPredicate<Integer, Integer> inside) {
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                boolean centre = x == cx && z == cz;
                if (!inside.test(x, z)) {
                    this.b.set(x, floor - 1, z, this.ringStair(this.s.trimStairs(), Half.TOP, x - cx, z - cz, 1.5));
                    this.b.set(x, floor, z, this.stone(x, floor, z));
                }
                for (int y = floor + 1; y <= floor + 3; y++) {
                    this.b.set(x, y, z, centre ? Blocks.AIR.defaultBlockState() : this.stone(x, y, z));
                }
            }
        }
        // Sehschlitze zur Feldseite und nach vorn, innen ein Licht (kein Dunkel, in dem etwas erscheint)
        this.b.set(cx + side, floor + 2, cz, Blocks.AIR);
        this.b.set(cx, floor + 2, cz + 1, Blocks.AIR);
        this.b.set(cx, floor + 1, cz, Blocks.LANTERN);
        int peak = this.spire(cx - 2, cz - 2, cx + 2, cz + 2, floor + 4);
        this.b.set(cx, peak + 1, cz, this.s.fence());
    }

    /**
     * Rundes Scharwachtürmchen (seit 1.0 Beta 12, wie an den Stammburgen) an einer Ecke: auf einem Kragkegel aus der Mauer gebaut,
     * darauf drei Schichten Mauer mit Sehschlitzen und ein spitzer Helm. {@code floor}: Boden des Türmchens. Wo {@code inside}
     * gilt (das Gebäude, an dem es hängt), bleibt unter dem Boden alles, wie es ist.
     */
    protected void bartizan(int cx, int cz, int floor, java.util.function.BiPredicate<Integer, Integer> inside) {
        double r = 2.2;
        for (int x = cx - 2; x <= cx + 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                double d = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
                if (d > r) {
                    continue;
                }
                if (!inside.test(x, z)) {
                    this.b.set(x, floor - 1, z, d > 1.2 ? this.ringStair(this.s.trimStairs(), Half.TOP, x - cx, z - cz, r)
                            : this.s.trim().defaultBlockState());
                    if (d <= 1.2) {
                        this.b.set(x, floor - 2, z, d > 0.5 ? this.ringStair(this.s.trimStairs(), Half.TOP, x - cx, z - cz, 1.2)
                                : this.s.trim().defaultBlockState());
                    }
                    if (d < 0.5) {
                        this.b.set(x, floor - 3, z, this.s.wallWall());
                    }
                }
                this.b.set(x, floor, z, d > 1.2 ? this.stone(x, floor, z) : this.s.planks().defaultBlockState());
                for (int y = floor + 1; y <= floor + 3; y++) {
                    this.b.set(x, y, z, d > 1.2 ? this.stone(x, y, z) : Blocks.AIR.defaultBlockState());
                }
            }
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            this.b.set(cx + dir.getStepX() * 2, floor + 2, cz + dir.getStepZ() * 2, Blocks.AIR);
        }
        // innen ein Licht: kein Dunkel, in dem etwas erscheint
        this.b.set(cx, floor + 1, cz, Blocks.LANTERN);
        this.cone(cx, cz, floor + 4, r + 0.9);
    }

    /** Ein steiles Zeltdach: jeder Ring steigt um zwei Blöcke (unten voll, oben die Treppe). Gibt die Höhe der Spitze zurück. */
    protected int spire(int x0, int z0, int x1, int z1, int y) {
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
                this.b.fill(xa, h, za, xb, h + 1, zb, this.s.roof().defaultBlockState());
                return h + 1;
            }
            for (int x = xa; x <= xb; x++) {
                for (int z = za; z <= zb; z++) {
                    boolean ring = x == xa || x == xb || z == za || z == zb;
                    if (ring) {
                        this.b.set(x, h, z, this.s.roof());
                    }
                }
            }
            for (int x = xa + 1; x < xb; x++) {
                this.b.set(x, h + 1, za, this.roofStairs(Direction.SOUTH, Half.BOTTOM));
                this.b.set(x, h + 1, zb, this.roofStairs(Direction.NORTH, Half.BOTTOM));
            }
            for (int z = za + 1; z < zb; z++) {
                this.b.set(xa, h + 1, z, this.roofStairs(Direction.EAST, Half.BOTTOM));
                this.b.set(xb, h + 1, z, this.roofStairs(Direction.WEST, Half.BOTTOM));
            }
            this.b.set(xa, h + 1, za, VillageBuilder.stairs(this.s.roofStairs(), Direction.SOUTH, Half.BOTTOM,
                    net.minecraft.world.level.block.state.properties.StairsShape.OUTER_LEFT));
            this.b.set(xb, h + 1, za, VillageBuilder.stairs(this.s.roofStairs(), Direction.SOUTH, Half.BOTTOM,
                    net.minecraft.world.level.block.state.properties.StairsShape.OUTER_RIGHT));
            this.b.set(xa, h + 1, zb, VillageBuilder.stairs(this.s.roofStairs(), Direction.NORTH, Half.BOTTOM,
                    net.minecraft.world.level.block.state.properties.StairsShape.OUTER_RIGHT));
            this.b.set(xb, h + 1, zb, VillageBuilder.stairs(this.s.roofStairs(), Direction.NORTH, Half.BOTTOM,
                    net.minecraft.world.level.block.state.properties.StairsShape.OUTER_LEFT));
        }
    }

    /** Ein kleiner Brunnen mit Wasser, Winde und Dach. */
    protected void well(int cx, int cz) {
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                boolean rim = x != cx || z != cz;
                this.b.set(x, 0, z, rim ? this.s.base().defaultBlockState() : Blocks.WATER.defaultBlockState());
                if (rim) {
                    this.b.set(x, 1, z, VillageBuilder.slab(this.s.wallSlab(), net.minecraft.world.level.block.state.properties.SlabType.BOTTOM));
                }
            }
        }
        this.b.set(cx, -1, cz, Blocks.WATER);
        for (int side = -1; side <= 1; side += 2) {
            this.b.set(cx + side, 2, cz, this.s.fence());
            this.b.set(cx + side, 3, cz, this.s.fence());
        }
        this.b.set(cx, 3, cz, this.s.fence());
        this.b.set(cx, 2, cz, Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
        for (int x = cx - 1; x <= cx + 1; x++) {
            this.b.set(x, 4, cz - 1, VillageBuilder.stairs(this.s.woodStairs(), Direction.SOUTH, Half.BOTTOM));
            this.b.set(x, 4, cz + 1, VillageBuilder.stairs(this.s.woodStairs(), Direction.NORTH, Half.BOTTOM));
            this.b.set(x, 4, cz, VillageBuilder.slab(this.s.woodSlab(), net.minecraft.world.level.block.state.properties.SlabType.TOP));
        }
    }

    protected Block carpet() {
        return Blocks.CARPET.pick(this.realm.field());
    }

    protected Block trimCarpet() {
        return Blocks.CARPET.pick(this.realm.charge());
    }
}
