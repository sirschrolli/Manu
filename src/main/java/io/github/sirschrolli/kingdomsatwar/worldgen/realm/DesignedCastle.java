package io.github.sirschrolli.kingdomsatwar.worldgen.realm;

import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Baut die Burg eines kleineren Reichs nach ihrem {@link CastleDesign} (seit 3.0) – ins Gelände gesetzt: Mauern, Türme und Torbau
 * stehen auf einem Fundament aus dem Sockelstein des Reichs bis hinab zum Boden (am Hang sieht man es als hohen Sockel), nur der Hof
 * wird eingeebnet und bekommt den Boden der Gegend (Gras, Sand, Podsol …; Schnee legt die Welt danach selbst darauf), zu hohes
 * Gelände dicht an der Mauer wird abgetragen, und der Weg vor dem Tor führt als Rampe oder Hohlweg ins Gelände.
 */
final class DesignedCastle extends CastleKit {
    private final CastleDesign d;
    private final CastleStyle.Climate climate;

    DesignedCastle(VillageBuilder b, Realm realm, CastleStyle style, CastleStyle.Climate climate, ResourceKey<LootTable> treasury,
            ResourceKey<LootTable> armory, ResourceKey<LootTable> stores, CastleDesign design) {
        super(b, realm, style, treasury, armory, stores);
        this.d = design;
        this.climate = climate;
    }

    @Override
    void build() {
        this.ground();
        this.curtain();
        if (this.d.flank) {
            this.flankTowers();
        }
        this.cornerTowers();
        switch (this.d.gate) {
            case ARCH -> this.archGate();
            case TOWER -> this.towerGate();
            case TWIN -> this.twinGate();
        }
        this.walkStairs();
        this.keep(this.d.keep);
        this.yardPaths();
        for (CastleDesign.Placed room : this.d.rooms) {
            CastleDesign.Rect r = room.rect();
            switch (room.room()) {
                case BARRACKS -> this.barracks(r, room.west());
                case STABLE -> this.stable(r, room.west());
                case SMITHY -> this.smithy(r, room.west());
                case SHELTER -> this.shelter(r, room.west());
                case WELL -> this.well((r.x0() + r.x1()) / 2, (r.z0() + r.z1()) / 2);
            }
        }
        for (int[] lamp : this.d.lamps) {
            this.lampPost(lamp[0], lamp[1]);
        }
    }

    // =================================================================================
    // Gelände
    // =================================================================================

    /** Fundamente, der eingeebnete Hof, der Rand und der Weg zum Tor – Säule für Säule, jede nach ihrem eigenen Boden. */
    private void ground() {
        int out = this.d.inward() + CastleDesign.MARGIN;
        int zMax = Math.max(this.d.hz + out, this.d.gateZ1 + CastleDesign.APPROACH);
        BlockState base = this.s.base().defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        int clear = this.d.height();
        for (int x = -this.d.hx - out; x <= this.d.hx + out; x++) {
            for (int z = -this.d.hz - out; z <= zMax; z++) {
                if (!this.b.here(x, 0, z)) {
                    continue;
                }
                if (this.d.structure(x, z)) {
                    this.b.column(x, z, base, clear);
                } else if (this.d.yard(x, z)) {
                    BlockState top = this.groundFor(this.natural(x, z));
                    this.b.column(x, z, dirt, clear);
                    this.b.set(x, 0, z, top);
                } else if (this.d.approach(x, z)) {
                    this.approach(x, z);
                } else if (this.d.margin(x, z)) {
                    this.margin(x, z);
                }
            }
        }
    }

    /** Der oberste feste Boden dieser Säule (ohne Bäume und Pflanzen), in Burghöhe. */
    private int groundY(int x, int z) {
        for (int y = this.d.height(); y >= -24; y--) {
            if (VillageBuilder.isSolidGround(this.b.get(x, y, z))) {
                return y;
            }
        }
        return -24;
    }

    private BlockState natural(int x, int z) {
        return this.b.get(x, this.groundY(x, z), z);
    }

    /** Der Boden für den Hof nach dem, was hier vorher lag (Gras, Sand, Podsol …), sonst nach dem Klima. */
    private BlockState groundFor(BlockState top) {
        Block block = top.getBlock();
        if (block == Blocks.SAND || block == Blocks.RED_SAND || block == Blocks.PODZOL || block == Blocks.COARSE_DIRT || block == Blocks.MYCELIUM
                || block == Blocks.MUD || block == Blocks.MOSS_BLOCK || block == Blocks.SNOW_BLOCK || block == Blocks.GRASS_BLOCK) {
            return block.defaultBlockState();
        }
        if (block == Blocks.DIRT || block == Blocks.ROOTED_DIRT || block == Blocks.DIRT_PATH) {
            return Blocks.GRASS_BLOCK.defaultBlockState();
        }
        return this.climate == CastleStyle.Climate.ARID ? Blocks.SAND.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
    }

    private static boolean plant(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.canBeReplaced() && state.getFluidState().isEmpty() && !state.isAir();
    }

    /** Der Rand: Gelände, das dicht an der Mauer höher steht, als die Mauer es verträgt, wird abgetragen (sanft ansteigend). */
    private void margin(int x, int z) {
        int g = this.groundY(x, z);
        int dist = Math.max(1, Math.max(Math.abs(x) - this.d.hx, Math.abs(z) - this.d.hz));
        int limit = this.d.walk - 3 + 2 * dist;
        if (g <= limit) {
            return;
        }
        BlockState top = this.groundFor(this.b.get(x, g, z));
        for (int y = limit + 1; y <= g; y++) {
            this.b.set(x, y, z, Blocks.AIR);
        }
        for (int y = g + 1; y <= g + 14; y++) {
            if (plant(this.b.get(x, y, z))) {
                this.b.set(x, y, z, Blocks.AIR);
            }
        }
        this.b.set(x, limit, z, top);
    }

    /** Der Weg vor dem Tor: von der Höhe des Hofs gleichmäßig hinüber zum Gelände – als Rampe oder als Hohlweg. */
    private void approach(int x, int z) {
        int g = this.groundY(x, z);
        int step = z - this.d.gateZ1;
        int target = (int) Math.round(g * step / (double) (CastleDesign.APPROACH + 1));
        BlockState top = this.groundFor(this.b.get(x, g, z));
        for (int y = g + 1; y < target; y++) {
            this.b.set(x, y, z, Blocks.DIRT);
        }
        for (int y = target + 1; y <= Math.max(g, target) + 4; y++) {
            if (!this.b.get(x, y, z).isAir()) {
                this.b.set(x, y, z, Blocks.AIR);
            }
        }
        for (int y = Math.max(g, target) + 5; y <= target + 12; y++) {
            BlockState state = this.b.get(x, y, z);
            if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) {
                this.b.set(x, y, z, Blocks.AIR);
            }
        }
        boolean edge = Math.abs(x) == this.d.passage + 1;
        this.b.set(x, target, z, edge ? top : this.b.chance(x, 0, z, 0.18f) ? Blocks.COARSE_DIRT.defaultBlockState()
                : this.s.path().defaultBlockState());
    }

    // =================================================================================
    // Mauern und Türme
    // =================================================================================

    /** Die Ringmauer: außen mit Zinnen; zwei Steine dick mit Wehrgang (bei der Burg) oder einer (beim Bergfried). */
    private void curtain() {
        int t = this.d.thickness;
        int hx = this.d.hx;
        int hz = this.d.hz;
        for (int x = -hx; x <= hx; x++) {
            for (int z = -hz; z <= hz; z++) {
                int ax = Math.abs(x);
                int az = Math.abs(z);
                if (ax <= hx - t && az <= hz - t) {
                    continue;
                }
                this.b.set(x, 0, z, this.s.base());
                this.wallColumn(x, z, 1, this.d.walk);
                if (ax == hx || az == hz) {
                    this.merlon(x, this.d.walk + 1, z);
                }
            }
        }
        // Schießscharten außen in halber Höhe
        int slit = Math.max(2, this.d.walk / 2 + 1);
        for (int i = -hx + 5; i <= hx - 5; i += 5) {
            this.b.set(i, slit, -hz, Blocks.AIR);
            if (Math.abs(i) > this.d.gateHalf + 2) {
                this.b.set(i, slit, hz, Blocks.AIR);
            }
        }
        for (int i = -hz + 5; i <= hz - 5; i += 5) {
            if (!(this.d.flank && Math.abs(i) <= this.d.flankR + 1)) {
                this.b.set(-hx, slit, i, Blocks.AIR);
                this.b.set(hx, slit, i, Blocks.AIR);
            }
        }
        // Strebepfeiler mit einer Schräge obenauf
        if (this.d.buttresses) {
            int top = Math.max(2, Math.min(4, this.d.walk - 2));
            for (int x = -hx - 1; x <= hx + 1; x++) {
                for (int z = -hz - 1; z <= hz + 1; z++) {
                    if (!this.d.buttress(x, z)) {
                        continue;
                    }
                    Direction out = Math.abs(x) == hx + 1 ? (x > 0 ? Direction.EAST : Direction.WEST) : (z > 0 ? Direction.SOUTH : Direction.NORTH);
                    this.b.set(x, 0, z, this.s.base());
                    this.wallColumn(x, z, 1, top);
                    this.b.set(x, top + 1, z, VillageBuilder.stairs(this.s.wallStairs(), out.getOpposite(), Half.BOTTOM));
                }
            }
        }
    }

    /** Halbrunde Schalentürme vor den Flanken: zwei Steine über den Wehrgang, oben Zinnen, Scharten zur Feldseite. */
    private void flankTowers() {
        double r = this.d.flankR;
        int top = this.d.walk + 2;
        int reach = (int) Math.ceil(r);
        for (int x = -this.d.hx - reach; x <= this.d.hx + reach; x++) {
            for (int z = -this.d.hz - reach; z <= this.d.hz; z++) {
                if (!this.d.flankAt(x, z)) {
                    continue;
                }
                double cx = Math.abs(x) >= this.d.hx ? Integer.signum(x) * this.d.hx : 0;
                double cz = Math.abs(x) >= this.d.hx ? 0 : -this.d.hz;
                double dist = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
                boolean rim = dist > r - 1.2;
                this.b.set(x, 0, z, this.s.base());
                for (int y = 1; y <= top; y++) {
                    boolean course = rim && y == this.d.walk - 1;
                    this.b.set(x, y, z, course ? this.s.trim().defaultBlockState() : this.stone(x, y, z));
                }
                if (rim) {
                    this.merlon(x, top + 1, z);
                }
                // eine Scharte geradeaus zur Feldseite
                if (rim && (Math.abs(x - cx) < 0.5 || Math.abs(z - cz) < 0.5) && dist > r - 0.6) {
                    this.b.set(x, 3, z, Blocks.AIR);
                }
            }
        }
    }

    private void cornerTowers() {
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int cx = sx * this.d.hx;
                int cz = sz * this.d.hz;
                if (this.d.seat == Realm.Seat.KEEP) {
                    this.turret(cx, cz, sx, sz);
                } else if (this.d.tower == CastleDesign.Tower.ROUND) {
                    this.roundCorner(cx, cz, sx, sz);
                } else {
                    this.squareCorner(cx, cz, sx, sz);
                }
            }
        }
    }

    /** Ein Ecktürmchen der kleinen Ringmauer: voll gemauert, rund oder eckig, mit spitzem Dach. */
    private void turret(int cx, int cz, int sx, int sz) {
        int top = this.d.towerTop;
        if (this.d.tower == CastleDesign.Tower.ROUND) {
            double r = this.d.radius;
            int reach = (int) Math.ceil(r);
            for (int x = cx - reach; x <= cx + reach; x++) {
                for (int z = cz - reach; z <= cz + reach; z++) {
                    double dist = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
                    if (dist > r) {
                        continue;
                    }
                    this.b.set(x, 0, z, this.s.base());
                    for (int y = 1; y <= top; y++) {
                        this.b.set(x, y, z, dist > r - 1.0 && y % 3 == 0 ? this.s.trim().defaultBlockState() : this.stone(x, y, z));
                    }
                }
            }
            this.b.set(cx + sx * 2, 4, cz, Blocks.AIR);
            this.b.set(cx, 4, cz + sz * 2, Blocks.AIR);
            int peak = this.cone(cx, cz, top + 1, this.d.towerRoof == CastleDesign.TowerRoof.CONE ? r + 0.9 : r + 0.4);
            this.b.set(cx, peak + 1, cz, this.s.fence());
        } else {
            for (int x = cx - 1; x <= cx + 1; x++) {
                for (int z = cz - 1; z <= cz + 1; z++) {
                    this.b.set(x, 0, z, this.s.base());
                    for (int y = 1; y <= top; y++) {
                        this.b.set(x, y, z, x != cx && z != cz && y % 3 == 0 ? this.s.trim().defaultBlockState() : this.stone(x, y, z));
                    }
                }
            }
            this.b.set(cx + sx, 4, cz, Blocks.AIR);
            this.b.set(cx, 4, cz + sz, Blocks.AIR);
            // das Helmdach steht über (5 × 5), das Zeltdach sitzt knapp (3 × 3) – seit 1.0 Beta 12 beide steil
            int over = this.d.towerRoof == CastleDesign.TowerRoof.HELM ? 2 : 1;
            int peak = this.spire(cx - over, cz - over, cx + over, cz + over, top + 1);
            this.b.set(cx, peak + 1, cz, this.s.fence());
        }
    }

    /** Ein runder Eckturm der Burg: hohl, mit Boden auf Höhe des Wehrgangs und Türen dorthin; Kegel-, Helm- oder Zinnendach. */
    private void roundCorner(int cx, int cz, int sx, int sz) {
        double r = this.d.radius;
        int top = this.d.towerTop;
        this.roundTower(cx, cz, r, top, this.d.walk);
        int reach = (int) Math.floor(r);
        // Schlitze zur Feldseite
        this.b.air(cx + sx * reach, 4, cz, cx + sx * reach, 5, cz);
        this.b.air(cx, 4, cz + sz * reach, cx, 5, cz + sz * reach);
        // Türen vom Wehrgang (der läuft auf der inneren Mauerlinie)
        this.openAlong(cx, cz, -sx, 0, sz * (this.d.hz - 1) - cz, r);
        this.openAlong(cx, cz, 0, -sz, sx * (this.d.hx - 1) - cx, r);
        this.b.hangingLantern(cx, this.d.walk - 1, cz, Blocks.LANTERN);
        this.b.hangingLantern(cx, top - 1, cz, Blocks.LANTERN);
        switch (this.d.towerRoof) {
            case CONE -> {
                // seit 1.0 Beta 12: eine geschlossene Brüstung mit Scharten, darauf gleich das Kegeldach (vorher schwebte es auf Pfosten)
                int around = (int) Math.ceil(r);
                for (int x = cx - around; x <= cx + around; x++) {
                    for (int z = cz - around; z <= cz + around; z++) {
                        double dist = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
                        if (dist > r) {
                            continue;
                        }
                        for (int y = top + 1; y <= top + 3; y++) {
                            if (dist > r - 1.0) {
                                this.wall(x, y, z);
                            } else {
                                this.b.set(x, y, z, Blocks.AIR);
                            }
                        }
                    }
                }
                for (int[] p : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    this.b.set(cx + p[0] * reach, top + 2, cz + p[1] * reach, Blocks.AIR);
                }
                int peak = this.cone(cx, cz, top + 4, r + 0.6);
                this.flag(cx, peak + 1, cz, 0);
            }
            case FLAT -> {
                // die Fahne zur Feldseite hin (die Mitte bleibt frei für die Wache)
                int off = Math.max(1, reach - 2);
                this.flag(cx + sx * off, top + 1, cz + sz * off, 0);
            }
            default -> {
                int peak = this.cone(cx, cz, top + 2, r + 0.4);
                this.flag(cx, peak + 1, cz, 0);
            }
        }
    }

    /**
     * Die Tür vom Wehrgang in einen runden Turm: auf der Linie (offset quer zur Richtung) von außen auf den Turm zu bis zum ersten
     * Block des Turms – dort zwei Blöcke hoch frei.
     */
    private void openAlong(int cx, int cz, int dx, int dz, int offset, double r) {
        for (int k = (int) Math.ceil(r) + 1; k >= 0; k--) {
            int x = cx + (dx != 0 ? -dx * -k : offset);
            int z = cz + (dz != 0 ? -dz * -k : offset);
            double dist = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
            if (dist <= r) {
                this.b.air(x, this.d.walk + 1, z, x, this.d.walk + 2, z);
                if (dist <= r - 1.5) {
                    return;
                }
            }
        }
    }

    /** Ein eckiger Eckturm der Burg: hohl, mit Boden auf Höhe des Wehrgangs; Zelt-, Spitz- oder Zinnendach. */
    private void squareCorner(int cx, int cz, int sx, int sz) {
        int s = this.d.square;
        int top = this.d.towerTop;
        int x0 = cx - s;
        int x1 = cx + s;
        int z0 = cz - s;
        int z1 = cz + s;
        this.squareTower(x0, z0, x1, z1, top, this.d.walk);
        this.b.air(cx + sx * s, 4, cz, cx + sx * s, 5, cz);
        this.b.air(cx, 4, cz + sz * s, cx, 5, cz + sz * s);
        // Türen vom Wehrgang
        this.b.air(cx - sx * s, this.d.walk + 1, sz * (this.d.hz - 1), cx - sx * s, this.d.walk + 2, sz * (this.d.hz - 1));
        this.b.air(sx * (this.d.hx - 1), this.d.walk + 1, cz - sz * s, sx * (this.d.hx - 1), this.d.walk + 2, cz - sz * s);
        this.b.hangingLantern(cx, this.d.walk - 1, cz, Blocks.LANTERN);
        switch (this.d.towerRoof) {
            case PYRAMID, CONE -> {
                // seit 1.0 Beta 12 steil (doppelt so steil wie ein Walmdach) mit einem Block Überstand
                int peak = this.spire(x0 - 1, z0 - 1, x1 + 1, z1 + 1, top + 2);
                this.flag(cx, peak + 1, cz, 0);
            }
            case HELM -> {
                int peak = this.spire(x0, z0, x1, z1, top + 2);
                this.flag(cx, peak + 1, cz, 0);
            }
            case FLAT -> this.flag(cx + sx * (s - 1), top + 1, cz + sz * (s - 1), 0);
        }
    }

    // =================================================================================
    // Das Tor
    // =================================================================================

    /** Ein Torbogen in der Mauer, darüber eine erhöhte Brüstung mit Zinnen und dem Banner; das Fallgitter ist herabgelassen. */
    private void archGate() {
        int hz = this.d.hz;
        int walk = this.d.walk;
        int top = this.d.gateTop;
        for (int x = -3; x <= 3; x++) {
            for (int y = walk + 1; y <= top; y++) {
                this.b.set(x, y, hz, Math.abs(x) == 3 && y == top ? this.s.trim().defaultBlockState() : this.stone(x, y, hz));
            }
            this.merlon(x, top + 1, hz);
        }
        for (int x = -1; x <= 1; x++) {
            this.b.set(x, 0, hz, this.s.path());
            for (int y = 1; y <= 3; y++) {
                this.b.set(x, y, hz, y < 3 || x == 0 ? Blocks.IRON_BARS.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
        }
        this.b.set(-1, 3, hz, this.trimStairs(Direction.EAST, Half.TOP));
        this.b.set(1, 3, hz, this.trimStairs(Direction.WEST, Half.TOP));
        this.wallBanner(0, top - 1, hz + 1, Direction.SOUTH);
        this.b.set(-2, top - 1, hz, Blocks.AIR);
        this.b.set(2, top - 1, hz, Blocks.AIR);
    }

    /** Ein Torturm über der Durchfahrt; oben eine Wehrplatte (mit Zeltdach, wenn die Türme Dächer tragen). */
    private void towerGate() {
        int gh = this.d.gateHalf;
        int z0 = this.d.gateZ0;
        int z1 = this.d.gateZ1;
        int top = this.d.gateTop;
        int p = this.d.passage;
        int room = p == 1 ? 5 : 6;
        int pass = p == 1 ? 3 : 4;
        this.squareTower(-gh, z0, gh, z1, top, room);
        for (int z = z0; z <= z1; z++) {
            for (int x = -p; x <= p; x++) {
                this.b.air(x, 1, z, x, pass, z);
                this.b.set(x, 0, z, this.s.path());
            }
        }
        for (int z : new int[] {z0, z1}) {
            this.b.set(-p, pass, z, this.trimStairs(Direction.EAST, Half.TOP));
            this.b.set(p, pass, z, this.trimStairs(Direction.WEST, Half.TOP));
        }
        // das Fallgitter in der Mauerlinie
        for (int x = -p; x <= p; x++) {
            for (int y = 1; y < pass || y == pass && x == 0; y++) {
                this.b.set(x, y, this.d.hz, Blocks.IRON_BARS);
            }
        }
        // eine Leiter vom Hof hinauf auf die Wehrplatte
        this.b.ladder(gh - 1, 1, top, z0 - 1, Direction.NORTH);
        this.b.air(gh - 1, top + 1, z0, gh - 1, top + 2, z0);
        this.b.hangingLantern(0, pass, (z0 + z1) / 2, Blocks.LANTERN);
        this.wallBanner(0, room + 2, z1 + 1, Direction.SOUTH);
        if (gh >= 3) {
            this.window(-2, room + 2, z1);
            this.window(2, room + 2, z1);
        }
        if (this.d.towerRoof != CastleDesign.TowerRoof.FLAT && gh >= 3) {
            // seit 1.0 Beta 12 ein steiles Dach statt eines flachen Walmdachs
            int peak = this.spire(-gh - 1, z0 - 1, gh + 1, z1 + 1, top + 2);
            this.flag(0, peak + 1, (z0 + z1) / 2, 0);
        }
    }

    /** Das Torhaus: zwei Türme, dazwischen über der Durchfahrt die Torstube; das Fallgitter ist herabgelassen. */
    private void twinGate() {
        int z0 = this.d.gateZ0;
        int z1 = this.d.gateZ1;
        int top = this.d.gateTop;
        boolean roofs = this.d.towerRoof != CastleDesign.TowerRoof.FLAT;
        for (int side = -1; side <= 1; side += 2) {
            int x0 = side < 0 ? -7 : 3;
            this.squareTower(x0, z0, x0 + 4, z1, top, 6);
            this.b.hangingLantern(x0 + 2, 5, z0 + 3, Blocks.LANTERN);
            this.b.door(x0 + 2, 1, z0, this.s.door(), Direction.SOUTH);
            this.b.ladder(side < 0 ? x0 + 1 : x0 + 3, 1, top, z1 - 1, Direction.NORTH);
            this.wallBanner(x0 + 2, top - 4, z1 + 1, Direction.SOUTH);
            this.b.air(x0 + 2, top - 2, z1, x0 + 2, top - 2, z1);
            if (roofs) {
                int peak = this.spire(x0 - 1, z0 - 1, x0 + 5, z1 + 1, top + 2);
                this.flag(x0 + 2, peak + 1, (z0 + z1) / 2, 0);
            }
        }
        // die Torstube über der Durchfahrt
        for (int x = -2; x <= 2; x++) {
            for (int z = z0; z <= z1; z++) {
                this.b.set(x, 0, z, this.s.path());
                this.b.air(x, 1, z, x, 4, z);
                for (int y = 5; y <= top - 1; y++) {
                    boolean face = z == z0 || z == z1;
                    this.b.set(x, y, z, face || y == 5 || y == top - 1 ? this.stone(x, y, z) : Blocks.AIR.defaultBlockState());
                }
                if (z == z0 || z == z1) {
                    this.merlon(x, top, z);
                }
            }
            this.b.set(x, 5, z0 + 1, this.s.planks());
        }
        for (int z : new int[] {z0, z1}) {
            this.b.set(-2, 4, z, this.trimStairs(Direction.EAST, Half.TOP));
            this.b.set(2, 4, z, this.trimStairs(Direction.WEST, Half.TOP));
            this.b.set(-1, 4, z, this.trimStairs(Direction.EAST, Half.TOP));
            this.b.set(1, 4, z, this.trimStairs(Direction.WEST, Half.TOP));
        }
        for (int x = -2; x <= 2; x++) {
            for (int y = 1; y <= 4; y++) {
                if (y < 4 || x == 0) {
                    this.b.set(x, y, this.d.hz, Blocks.IRON_BARS);
                }
            }
        }
        this.window(-1, 8, z1);
        this.window(1, 8, z1);
        this.wallBanner(0, top - 2, z1 + 1, Direction.SOUTH);
        this.b.hangingLantern(0, 3, z0 - 1, Blocks.LANTERN);
    }

    /** Treppen vom Hof hinauf zum Wehrgang. */
    private void walkStairs() {
        for (int[] st : this.d.stairs) {
            Direction up = st[2] > 0 ? Direction.EAST : st[2] < 0 ? Direction.WEST : st[3] < 0 ? Direction.NORTH : Direction.SOUTH;
            for (int k = 0; k < this.d.walk; k++) {
                int x = st[0] + st[2] * k;
                int z = st[1] + st[3] * k;
                for (int y = 1; y <= k; y++) {
                    this.wall(x, y, z);
                }
                this.b.set(x, k + 1, z, VillageBuilder.stairs(this.s.wallStairs(), up, Half.BOTTOM));
            }
        }
    }

    // =================================================================================
    // Im Hof
    // =================================================================================

    /** Wege: vom Tor zum Bergfried (steht er seitlich, biegt der Weg vor ihm ab). */
    private void yardPaths() {
        CastleKit.Keep k = this.d.keep;
        int p = this.d.passage;
        for (int z = k.zs() + 1; z < this.d.gateZ0; z++) {
            for (int x = -p; x <= p; x++) {
                this.path(x, z);
            }
        }
        for (int x = Math.min(0, k.cx()) - p; x <= Math.max(0, k.cx()) + p; x++) {
            for (int z = k.zs() + 1; z <= k.zs() + 1 + 2 * p; z++) {
                this.path(x, z);
            }
        }
    }

    private void path(int x, int z) {
        if (this.d.yard(x, z)) {
            this.b.set(x, 0, z, this.b.chance(x, 0, z, 0.15f) ? Blocks.COARSE_DIRT : this.s.path());
        }
    }

    /** Die Kaserne an einer Seitenmauer: Betten an der Mauerseite, eine Truhe, ein Tisch; Satteldach. */
    private void barracks(CastleDesign.Rect r, boolean west) {
        this.hall(r.x0(), r.x1(), r.z0(), r.z1(), 4);
        int door = west ? r.x1() : r.x0();
        int bed = west ? r.x0() + 2 : r.x1() - 2;
        int mid = (r.z0() + r.z1()) / 2;
        this.b.door(door, 1, mid, this.s.door(), west ? Direction.WEST : Direction.EAST);
        for (int z = r.z0() + 1; z <= r.z1() - 1; z += 2) {
            if (z != mid) {
                this.b.bed(bed, 1, z, Blocks.BED.pick(this.realm.field()), west ? Direction.WEST : Direction.EAST);
            }
        }
        int inner = west ? r.x1() - 1 : r.x0() + 1;
        this.chest(inner, 1, r.z0() + 1, west ? Direction.WEST : Direction.EAST, this.armory);
        this.b.set(inner, 1, r.z1() - 1, Blocks.BARREL);
        int table = west ? r.x0() + 4 : r.x1() - 4;
        if (table != door) {
            // in einer schmalen Kaserne stünde er gleich hinter der Tür, und niemand käme hinein: dann an die Seite
            int at = Math.abs(table - door) <= 1 ? r.z1() - 2 : mid;
            if (at != mid || Math.abs(table - door) > 1) {
                this.b.set(table, 1, at, this.s.fence());
                this.b.set(table, 2, at, VillageBuilder.slab(this.s.woodSlab(), SlabType.BOTTOM));
            }
        }
        this.b.hangingLantern((r.x0() + r.x1()) / 2, 4, mid, Blocks.LANTERN);
        for (int z : new int[] {r.z0() + 2, r.z1() - 2}) {
            if (z != mid) {
                this.window(door, 2, z);
            }
        }
    }

    /** Der Stall: zum Hof offen, Boxen mit Heu und Tränken an der Mauerseite; Satteldach. */
    private void stable(CastleDesign.Rect r, boolean west) {
        this.hall(r.x0(), r.x1(), r.z0(), r.z1(), 4);
        int open = west ? r.x1() : r.x0();
        int back = west ? r.x0() + 1 : r.x1() - 1;
        for (int z = r.z0() + 1; z <= r.z1() - 1; z++) {
            for (int y = 1; y <= 3; y++) {
                this.b.set(open, y, z, (z - r.z0()) % 3 == 0 ? this.s.log().defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
            this.b.set(back, 1, z, (z - r.z0()) % 3 == 0 ? this.s.fence().defaultBlockState()
                    : z % 2 == 0 ? Blocks.HAY_BLOCK.defaultBlockState() : Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            if ((z - r.z0()) % 3 == 0) {
                for (int x = Math.min(back, open) + 1; x < Math.max(back, open) - 1; x++) {
                    this.b.set(x, 1, z, this.s.fence());
                }
            }
        }
        this.b.hangingLantern((r.x0() + r.x1()) / 2, 4, (r.z0() + r.z1()) / 2, Blocks.LANTERN);
    }

    /** Die Schmiede: ein offenes Dach auf Pfosten, Esse mit Rauchfang an der Mauerseite, Amboss, Schleifstein, Wassertrog. */
    private void smithy(CastleDesign.Rect r, boolean west) {
        int x0 = r.x0();
        int x1 = r.x1();
        int z0 = r.z0();
        int z1 = r.z1();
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
        int fx = west ? x0 : x1 - 1;
        for (int x = fx; x <= fx + 1; x++) {
            for (int z = z1 - 1; z <= z1; z++) {
                this.b.set(x, 1, z, this.s.base());
            }
        }
        int chimney = west ? x0 : x1;
        this.b.set(west ? x0 + 1 : x1 - 1, 2, z1 - 1, Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.NORTH));
        for (int y = 2; y <= 7; y++) {
            this.b.set(chimney, y, z1, this.s.base());
        }
        this.b.set(chimney, 8, z1, Blocks.CAMPFIRE);
        int inner = west ? x1 - 2 : x0 + 2;
        this.b.set(inner, 1, z0 + 2, Blocks.ANVIL);
        this.b.set(west ? x1 - 1 : x0 + 1, 1, z1 - 1, Blocks.GRINDSTONE);
        this.b.set(inner, 1, z0 + 1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        this.b.set(west ? x1 - 1 : x0 + 1, 1, z0 + 1, Blocks.SMITHING_TABLE);
        this.b.hangingLantern((x0 + x1) / 2, 3, (z0 + z1) / 2, Blocks.LANTERN);
    }

    /** Ein Unterstand an der Mauer: Pfosten, Pultdach, Heu, Fässer und ein Holzstapel. */
    private void shelter(CastleDesign.Rect r, boolean west) {
        int front = west ? r.x1() : r.x0();
        int back = west ? r.x0() : r.x1();
        for (int z = r.z0(); z <= r.z1(); z++) {
            for (int x = r.x0(); x <= r.x1(); x++) {
                this.b.set(x, 4, z, x == front ? this.s.woodSlab().defaultBlockState()
                        : VillageBuilder.stairs(this.s.woodStairs(), west ? Direction.WEST : Direction.EAST, Half.BOTTOM));
            }
            // (seit 1.0 Beta 11) bleibt zwischen Pultdach und Mauer ein Spalt, reicht das Dach bis an die Mauer
            int gap = west ? back - 1 : back + 1;
            if (this.b.get(gap, 4, z).isAir() && !this.b.get(gap, 3, z).isAir() && !this.b.get(gap, 5, z).isAir()) {
                this.b.set(gap, 4, z, VillageBuilder.stairs(this.s.woodStairs(), west ? Direction.WEST : Direction.EAST, Half.BOTTOM));
            }
        }
        for (int z : new int[] {r.z0(), r.z1()}) {
            for (int y = 1; y <= 3; y++) {
                this.b.set(front, y, z, this.s.fence());
            }
        }
        int z = r.z0() + 1;
        this.b.set(back, 1, z, Blocks.HAY_BLOCK);
        this.b.set(back, 1, z + 1, Blocks.HAY_BLOCK);
        this.b.set(back, 2, z, Blocks.HAY_BLOCK);
        this.b.set(back, 1, z + 3, this.s.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        this.b.set(back, 2, z + 3, this.s.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        if (r.z1() - r.z0() >= 6) {
            this.b.set(back, 1, r.z1() - 1, Blocks.BARREL);
            this.b.set(west ? back + 1 : back - 1, 1, r.z1() - 1, Blocks.BARREL);
        }
    }

    /** Ein einfaches Haus mit Mauern aus Holz und Stein des Reichs und einem Satteldach (First entlang z). */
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
