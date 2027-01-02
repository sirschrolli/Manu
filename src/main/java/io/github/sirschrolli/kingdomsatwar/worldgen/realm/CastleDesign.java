package io.github.sirschrolli.kingdomsatwar.worldgen.realm;

import io.github.sirschrolli.kingdomsatwar.war.CastleStyle;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Der Entwurf der Burg eines kleineren Reichs (seit 3.0): Aus der Kennung des Reichs folgen Größe und Grundriss der Ringmauer (nie
 * zweimal gleich, oft rechteckig), Höhe der Mauern, Art und Dach der Ecktürme (rund mit Kegel- oder Helmdach, eckig mit Zelt- oder
 * Spitzdach, oder flach mit Zinnen), Schalentürme an den Flanken, das Tor (Torbogen, Torturm oder Torhaus aus zwei Türmen), Lage,
 * Größe, Höhe und Dach des Bergfrieds und welche Gebäude wo im Hof stehen. Gebaut wird er von {@link DesignedCastle} – ins Gelände
 * gesetzt: Mauern und Türme stehen auf eigenem Fundament bis zum Boden, nur der Hof wird eingeebnet, und der Weg zum Tor folgt dem
 * Gelände. Eigene Koordinaten wie bei allen Burgen: Hofmitte bei (0, 0, 0), das Tor im Süden.
 */
public final class CastleDesign implements CastlePlan {
    /** Die Form der Ecktürme. */
    public enum Tower { ROUND, SQUARE }

    /** Das Dach der Ecktürme. */
    public enum TowerRoof {
        /** Kegeldach auf Pfosten über dem Zinnenkranz (runde Türme). */
        CONE,
        /** Helmdach direkt auf dem Zinnenkranz (rund: Kegel, eckig: steiles Spitzdach). */
        HELM,
        /** Zeltdach über dem Zinnenkranz (eckige Türme). */
        PYRAMID,
        /** Kein Dach: oben Zinnen und die Fahne. */
        FLAT
    }

    /** Das Tor. */
    public enum Gate {
        /** Ein Torbogen in der Mauer, darüber eine erhöhte Brüstung (nur beim Bergfried). */
        ARCH,
        /** Ein Torturm über der Durchfahrt. */
        TOWER,
        /** Ein Torhaus aus zwei Türmen mit der Torstube dazwischen. */
        TWIN
    }

    /** Ein Gebäude im Hof. */
    public enum Room { BARRACKS, STABLE, SMITHY, SHELTER, WELL }

    /** Ein Rechteck in Burgkoordinaten (Ränder eingeschlossen). */
    public record Rect(int x0, int z0, int x1, int z1) {
        boolean overlaps(Rect o, int gap) {
            return this.x0 - gap <= o.x1 && o.x0 <= this.x1 + gap && this.z0 - gap <= o.z1 && o.z0 <= this.z1 + gap;
        }

        boolean contains(int x, int z) {
            return x >= this.x0 && x <= this.x1 && z >= this.z0 && z <= this.z1;
        }
    }

    /** Ein Gebäude im Hof: was, wo, und ob es an der Westmauer steht (dann zeigt seine Tür nach Osten). */
    public record Placed(Room room, Rect rect, boolean west) {}

    /** So weit um die Burg wird zu hohes Gelände abgetragen. */
    static final int MARGIN = 3;
    /** So lang ist der Weg vor dem Tor, der ins Gelände überleitet. */
    static final int APPROACH = 10;

    private static final Map<String, CastleDesign> CACHE = new ConcurrentHashMap<>();

    final Realm.Seat seat;
    /** Die Mauerlinie außen: x −hx..hx, z −hz..hz. */
    final int hx;
    final int hz;
    /** Die oberste Schicht der Mauer (darauf der Wehrgang bzw. die Zinnen). */
    final int walk;
    /** Mauerstärke: 1 (Bergfried, ohne Wehrgang) oder 2 (mit Wehrgang). */
    final int thickness;
    final boolean buttresses;
    final Tower tower;
    final double radius;
    final int square;
    final int towerTop;
    final TowerRoof towerRoof;
    /** Halbrunde Schalentürme vor den Flanken. */
    final boolean flank;
    final double flankR;
    final Gate gate;
    /** Der Torbau: x −gateHalf..gateHalf, z gateZ0..gateZ1; die Durchfahrt x −passage..passage; oben auf gateTop. */
    final int gateHalf;
    final int gateZ0;
    final int gateZ1;
    final int gateTop;
    final int passage;
    final CastleKit.Keep keep;
    final List<Placed> rooms = new ArrayList<>();
    final List<int[]> lamps = new ArrayList<>();
    /** Treppen zum Wehrgang: {x0, z0, dx, dz} – Anfang und Richtung des Aufstiegs. */
    final List<int[]> stairs = new ArrayList<>();
    private final List<RealmCastle.Post> posts = new ArrayList<>();
    /** Was im Hof schon belegt ist (Bergfried, Torbau, Treppen, Gebäude …). */
    private final List<Rect> taken = new ArrayList<>();
    private final int reach;
    private final int height;

    /** Der Entwurf zur Burg dieses Reichs (immer derselbe – auch wenn inzwischen ein anderes dort herrscht). */
    public static CastleDesign of(Realm realm) {
        Realm built = realm.origin();
        return CACHE.computeIfAbsent(built.id(), id -> new CastleDesign(built));
    }

    private CastleDesign(Realm realm) {
        Random r = new Random(realm.seed() * 0x5DEECE66DL + realm.cellX() * 341873128712L + realm.cellZ() * 132897987541L + 0xCA57L);
        this.seat = realm.seat() == Realm.Seat.STRONGHOLD ? Realm.Seat.FORTRESS : realm.seat();
        boolean small = this.seat == Realm.Seat.KEEP;
        boolean big = this.seat == Realm.Seat.FORTRESS;
        // die Ringmauer
        this.hx = small ? 11 + r.nextInt(4) : big ? 23 + r.nextInt(6) : 15 + r.nextInt(7);
        this.hz = small ? 10 + r.nextInt(5) : big ? 22 + r.nextInt(6) : 15 + r.nextInt(6);
        this.walk = small ? 4 + r.nextInt(3) : big ? 8 + r.nextInt(2) : 6 + r.nextInt(3);
        this.thickness = small ? 1 : 2;
        this.buttresses = r.nextInt(small ? 2 : 3) == 0;
        // die Ecktürme
        this.tower = r.nextInt(5) < (small ? 2 : 3) ? Tower.ROUND : Tower.SQUARE;
        this.radius = small ? 2.3 : big ? 4.4 + r.nextInt(7) * 0.2 : 3.6 + r.nextInt(8) * 0.2;
        this.square = small ? 1 : big ? 3 : 2 + r.nextInt(2);
        this.towerTop = this.walk + (small ? 3 + r.nextInt(2) : big ? 5 + r.nextInt(3) : 4 + r.nextInt(3));
        int roll = r.nextInt(10);
        if (this.tower == Tower.ROUND) {
            this.towerRoof = roll < 4 ? TowerRoof.CONE : roll < 8 || small ? TowerRoof.HELM : TowerRoof.FLAT;
        } else {
            this.towerRoof = roll < 5 ? TowerRoof.PYRAMID : roll < 8 || small ? TowerRoof.HELM : TowerRoof.FLAT;
        }
        this.flank = !small && (big || Math.max(this.hx, this.hz) >= 17 && r.nextBoolean());
        this.flankR = big ? 3.3 : 2.7;
        // das Tor
        this.gate = small ? (r.nextInt(3) == 0 ? Gate.ARCH : Gate.TOWER) : big ? Gate.TWIN : (r.nextInt(5) < 3 ? Gate.TWIN : Gate.TOWER);
        switch (this.gate) {
            case ARCH -> {
                this.gateHalf = 3;
                this.passage = 1;
                this.gateZ0 = this.hz;
                this.gateZ1 = this.hz;
                this.gateTop = this.walk + 3;
            }
            case TOWER -> {
                this.gateHalf = small ? 2 : 3;
                this.passage = small ? 1 : 2;
                this.gateZ0 = this.hz - (small ? 1 : 3);
                this.gateZ1 = this.hz + (small ? 1 : 3);
                this.gateTop = this.walk + (small ? 4 : 6);
            }
            default -> {
                this.gateHalf = 7;
                this.passage = 2;
                this.gateZ0 = this.hz - 3;
                this.gateZ1 = this.hz + 3;
                this.gateTop = this.walk + 6;
            }
        }
        // der Bergfried: hinten in der Mitte oder in einer hinteren Ecke, nie in den Ecktürmen
        int inward = this.inward();
        // neben dem Bergfried bleibt an wenigstens einer Seite Platz für ein Gebäude (Unterstand 4, Kaserne 6 breit)
        int ix0 = this.hx - this.thickness;
        int kh = small ? 4 + r.nextInt(2) : big ? 7 + r.nextInt(2) : 5 + r.nextInt(3);
        kh = Math.min(kh, Math.min(ix0 - (small ? 6 : 8), this.hx - inward - 2));
        kh = Math.max(4, kh);
        int minDepth = small ? 8 : 9;
        int depth = small ? 8 + r.nextInt(3) : big ? 11 + r.nextInt(4) : 9 + r.nextInt(4);
        int space = small ? 6 : 9;
        int zn = -this.hz + this.thickness + 1;
        int kx = 0;
        if (!big && r.nextInt(3) == 0) {
            int sideX = this.hx - this.thickness - kh - 2;
            int sideZn = -this.hz + inward + 2;
            if (sideX >= 3 && this.gateZ0 - space - sideZn >= minDepth) {
                kx = r.nextBoolean() ? sideX : -sideX;
                zn = sideZn;
            }
        }
        depth = Math.max(minDepth, Math.min(depth, this.gateZ0 - space - zn));
        int upper = small ? 11 + r.nextInt(2) : big ? 12 + r.nextInt(2) : 12;
        int roofY = upper + (small ? 5 : 6) + r.nextInt(3);
        int top = r.nextInt(20);
        CastleKit.KeepRoof keepRoof = top < 9 ? CastleKit.KeepRoof.HIP : top < 15 ? CastleKit.KeepRoof.SPIRE : CastleKit.KeepRoof.FLAT;
        this.keep = new CastleKit.Keep(kx, kh, zn, zn + depth, 6, upper, roofY, keepRoof);
        this.plan(r);
        this.reach = Math.max(Math.max(this.hx, this.hz) + inward + MARGIN, this.gateZ1 + APPROACH) + 2;
        // seit 1.0 Beta 12 sind die Dächer der Türme und des Torbaus doppelt so steil (zwei Schichten je Ring) und sitzen bei den
        // Kegeldächern auf einer Brüstung: großzügig gerechnet, Fahne eingeschlossen
        int ring = (int) Math.ceil(Math.max(this.radius + 0.9, this.square + 2));
        int towerPeak = this.towerRoof == TowerRoof.FLAT ? this.towerTop + 5 : this.towerTop + 4 + 2 * ring + 6;
        int gatePeak = this.gateTop + 2 + 2 * 6 + 6;
        this.height = Math.max(Math.max(this.keep.peak(), towerPeak), gatePeak) + 2;
    }

    // =====================================================================================
    // Der Hof: was wo steht
    // =====================================================================================

    /** Der freie Hof innerhalb der Mauern: x −ix..ix, z −iz..iz. */
    int ix() {
        return this.hx - this.thickness;
    }

    int iz() {
        return this.hz - this.thickness;
    }

    /** Wie weit die Ecktürme über die Mauerlinie hinaus (und in den Hof hinein) reichen. */
    int inward() {
        return this.tower == Tower.ROUND ? (int) Math.ceil(this.radius) : this.square;
    }

    private void plan(Random r) {
        int ix = this.ix();
        int iz = this.iz();
        CastleKit.Keep k = this.keep;
        int road = this.passage;
        // belegt: der Bergfried (mit Platz vor der Tür), der Torbau, der Weg, die Ecktürme
        this.taken.add(new Rect(k.cx() - k.half() - 1, k.zn() - 1, k.cx() + k.half() + 1, k.zs() + 3));
        this.taken.add(new Rect(-this.gateHalf - 1, this.gateZ0 - 3, this.gateHalf + 1, this.hz));
        this.taken.add(new Rect(-road, k.zs() + 1, road, this.gateZ0));
        this.taken.add(new Rect(Math.min(0, k.cx()) - road, k.zs() + 1, Math.max(0, k.cx()) + road, k.zs() + 1 + 2 * road));
        int in = this.inward();
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                this.taken.add(new Rect(sx * this.hx - in - 1, sz * this.hz - in - 1, sx * this.hx + in + 1, sz * this.hz + in + 1));
            }
        }
        // Treppen zum Wehrgang: neben dem Torbau die Südmauer entlang, sonst an den Seitenmauern
        if (this.thickness > 1) {
            for (int side = -1; side <= 1; side += 2) {
                int gx = this.gateHalf + 2;
                if (gx + this.walk - 1 <= this.hx - in - 2) {
                    this.stairs.add(new int[] {side * gx, iz, side, 0});
                    this.taken.add(new Rect(Math.min(side * gx, side * (gx + this.walk - 1)), iz - 1,
                            Math.max(side * gx, side * (gx + this.walk - 1)), iz));
                } else {
                    int z0 = iz - in - 2;
                    this.stairs.add(new int[] {side * ix, z0, 0, -1});
                    this.taken.add(new Rect(Math.min(side * ix, side * (ix - 1)), z0 - this.walk + 1, Math.max(side * ix, side * (ix - 1)), z0));
                }
            }
        }
        // die Gebäude
        boolean westFirst = r.nextBoolean();
        List<Room> wanted = switch (this.seat) {
            case KEEP -> List.of(Room.SHELTER, Room.WELL);
            case CASTLE -> List.of(Room.BARRACKS, Room.STABLE, Room.SMITHY, Room.WELL);
            default -> List.of(Room.BARRACKS, Room.STABLE, Room.BARRACKS, Room.SMITHY, Room.WELL);
        };
        int middle = (k.zs() + this.gateZ0) / 2;
        for (Room room : wanted) {
            Placed placed = switch (room) {
                case BARRACKS, STABLE -> this.alongWall(room, 6, new int[] {11, 9, 7}, westFirst ^ (room == Room.STABLE), middle);
                case SHELTER -> this.alongWall(room, 4, new int[] {7, 5}, westFirst, middle);
                case SMITHY -> this.alongWall(room, 6, new int[] {5}, !westFirst, this.gateZ0 - 6);
                case WELL -> this.free(room, 3, 3, (westFirst ? 1 : -1) * (road + 5), middle);
            };
            if (placed != null) {
                this.rooms.add(placed);
                this.taken.add(placed.rect());
            }
        }
        // Laternen am Weg
        for (int z = k.zs() + 4; z <= this.gateZ0 - 3; z += 6) {
            for (int side = -1; side <= 1; side += 2) {
                Rect lamp = new Rect(side * (road + 1), z, side * (road + 1), z);
                if (this.taken.stream().noneMatch(t -> t.overlaps(lamp, 0))) {
                    this.lamps.add(new int[] {side * (road + 1), z});
                }
            }
        }
        this.posts(ix, iz);
    }

    /** Ein Gebäude an einer Seitenmauer: so lang wie möglich, so nah an {@code preferZ} wie möglich. */
    private Placed alongWall(Room room, int width, int[] lengths, boolean westFirst, int preferZ) {
        int ix = this.ix();
        int iz = this.iz();
        for (int length : lengths) {
            for (int pass = 0; pass < 2; pass++) {
                boolean west = westFirst ^ pass == 1;
                int x0 = west ? -ix : ix - width + 1;
                List<Integer> zs = new ArrayList<>();
                for (int z0 = -iz; z0 + length - 1 <= iz; z0++) {
                    zs.add(z0);
                }
                zs.sort(Comparator.comparingInt(z0 -> Math.abs(z0 + length / 2 - preferZ)));
                for (int z0 : zs) {
                    Rect rect = new Rect(x0, z0, x0 + width - 1, z0 + length - 1);
                    if (this.fits(rect)) {
                        return new Placed(room, rect, west);
                    }
                }
            }
        }
        return null;
    }

    /** Ein kleines Gebäude irgendwo im Hof, so nah an (px, pz) wie möglich. */
    private Placed free(Room room, int width, int length, int px, int pz) {
        int ix = this.ix();
        int iz = this.iz();
        Placed best = null;
        int bestDist = Integer.MAX_VALUE;
        for (int x0 = -ix; x0 + width - 1 <= ix; x0++) {
            for (int z0 = -iz; z0 + length - 1 <= iz; z0++) {
                Rect rect = new Rect(x0, z0, x0 + width - 1, z0 + length - 1);
                int dist = Math.abs(x0 + width / 2 - px) + Math.abs(z0 + length / 2 - pz);
                if (dist < bestDist && this.fits(rect)) {
                    bestDist = dist;
                    best = new Placed(room, rect, x0 < 0);
                }
            }
        }
        return best;
    }

    private boolean fits(Rect rect) {
        if (rect.x0() < -this.ix() || rect.x1() > this.ix() || rect.z0() < -this.iz() || rect.z1() > this.iz()) {
            return false;
        }
        for (Rect t : this.taken) {
            if (t.overlaps(rect, 1)) {
                return false;
            }
        }
        return true;
    }

    // =====================================================================================
    // Die Besatzung
    // =====================================================================================

    private void posts(int ix, int iz) {
        CastleKit.Keep k = this.keep;
        int hall = k.hall() + 1;
        int roof = k.roof() + 1;
        boolean small = this.seat == Realm.Seat.KEEP;
        boolean big = this.seat == Realm.Seat.FORTRESS;
        // der Herrscher vor dem Thron, die Ritter im Saal
        this.posts.add(new RealmCastle.Post("lord", k.cx(), hall, k.zn() + 4));
        if (small) {
            this.posts.add(new RealmCastle.Post("knight", k.cx() - 2, hall, k.zn() + 5));
        } else {
            this.posts.add(new RealmCastle.Post("knight", k.cx() - 3, hall, k.zn() + 6));
            this.posts.add(new RealmCastle.Post("knight", k.cx() + 3, hall, k.zn() + 6));
            if (big) {
                this.posts.add(new RealmCastle.Post("knight", k.cx() - 3, hall, k.zn() + 8));
                this.posts.add(new RealmCastle.Post("knight", k.cx() + 3, hall, k.zn() + 8));
            }
        }
        // Schützen: beim Bergfried oben auf dessen Wehrgang, sonst auf dem Wehrgang der Mauern
        if (small) {
            this.posts.add(new RealmCastle.Post("archer", k.cx() - k.half(), roof, k.mid()));
            this.posts.add(new RealmCastle.Post("archer", k.cx() + k.half(), roof, k.mid()));
            if (this.gate == Gate.ARCH) {
                this.posts.add(new RealmCastle.Post("crossbowman", k.cx(), roof, k.zs()));
            }
        } else {
            int wz = -(this.hz - 1);
            this.posts.add(new RealmCastle.Post("archer", -this.hx / 2, this.walk + 1, wz));
            this.posts.add(new RealmCastle.Post("archer", this.hx / 2, this.walk + 1, wz));
            int sideZ = Math.max(-this.iz() + this.inward() + 2, Math.min(0, this.iz() - this.inward() - this.walk - 4));
            this.posts.add(new RealmCastle.Post("archer", -(this.hx - 1), this.walk + 1, sideZ));
            this.posts.add(new RealmCastle.Post("archer", this.hx - 1, this.walk + 1, sideZ));
            if (big) {
                this.posts.add(new RealmCastle.Post("archer", -(this.hx - 1), this.walk + 1, sideZ + 8));
                this.posts.add(new RealmCastle.Post("archer", this.hx - 1, this.walk + 1, sideZ + 8));
                this.posts.add(new RealmCastle.Post("crossbowman", -this.hx, this.towerTop + 1, -this.hz));
                this.posts.add(new RealmCastle.Post("crossbowman", this.hx, this.towerTop + 1, -this.hz));
            }
        }
        // auf dem Torbau
        switch (this.gate) {
            case TOWER -> {
                if (small) {
                    this.posts.add(new RealmCastle.Post("crossbowman", 0, this.gateTop + 1, this.hz));
                } else {
                    this.posts.add(new RealmCastle.Post("crossbowman", -1, this.gateTop + 1, this.hz));
                    this.posts.add(new RealmCastle.Post("crossbowman", 1, this.gateTop + 1, this.hz));
                }
            }
            case TWIN -> {
                this.posts.add(new RealmCastle.Post("crossbowman", -5, this.gateTop + 1, this.hz));
                this.posts.add(new RealmCastle.Post("crossbowman", 5, this.gateTop + 1, this.hz));
            }
            default -> {
            }
        }
        // Wachen im Hof: am Tor, vor dem Bergfried, in der Mitte der Hauptmann
        int inside = this.gateZ0 - 2;
        this.posts.add(this.yardPost("footman", -(this.passage + 2), inside));
        this.posts.add(this.yardPost("footman", this.passage + 2, inside));
        if (!small) {
            this.posts.add(this.yardPost("footman", k.cx() - k.half() - 3, k.zs() + 2));
            this.posts.add(this.yardPost("footman", k.cx() + k.half() + 3, k.zs() + 2));
            this.posts.add(new RealmCastle.Post("captain", 0, 1, (k.zs() + this.gateZ0) / 2));
            if (big) {
                this.posts.add(this.yardPost("footman", -(this.passage + 3), (k.zs() + this.gateZ0) / 2));
                this.posts.add(this.yardPost("footman", this.passage + 3, (k.zs() + this.gateZ0) / 2));
            }
        }
    }

    /** Ein Posten im Hof, möglichst nahe (px, pz) – nie in einem Gebäude, auf einer Treppe oder an einer Laterne. */
    private RealmCastle.Post yardPost(String role, int px, int pz) {
        int ix = this.ix();
        int iz = this.iz();
        for (int d = 0; d < 12; d++) {
            for (int dx = -d; dx <= d; dx++) {
                for (int dz = -d; dz <= d; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != d) {
                        continue;
                    }
                    int x = px + dx;
                    int z = pz + dz;
                    if (Math.abs(x) > ix - 1 || Math.abs(z) > iz - 1 || this.blocked(x, z)) {
                        continue;
                    }
                    return new RealmCastle.Post(role, x, 1, z);
                }
            }
        }
        return new RealmCastle.Post(role, 0, 1, (this.keep.zs() + this.gateZ0) / 2);
    }

    private boolean blocked(int x, int z) {
        CastleKit.Keep k = this.keep;
        if (new Rect(k.cx() - k.half() - 1, k.zn() - 1, k.cx() + k.half() + 1, k.zs() + 1).contains(x, z)) {
            return true;
        }
        if (Math.abs(x) <= this.gateHalf && z >= this.gateZ0) {
            return true;
        }
        for (Placed placed : this.rooms) {
            if (new Rect(placed.rect().x0() - 1, placed.rect().z0() - 1, placed.rect().x1() + 1, placed.rect().z1() + 1).contains(x, z)) {
                return true;
            }
        }
        for (int[] lamp : this.lamps) {
            if (Math.abs(lamp[0] - x) <= 1 && Math.abs(lamp[1] - z) <= 1) {
                return true;
            }
        }
        for (int[] s : this.stairs) {
            for (int i = -1; i <= this.walk; i++) {
                int sx = s[0] + s[2] * i;
                int sz = s[1] + s[3] * i;
                if (Math.abs(sx - x) <= 1 && Math.abs(sz - z) <= 1) {
                    return true;
                }
            }
        }
        // die Ecktürme ragen in den Hof
        int in = this.inward();
        return Math.abs(x) >= this.hx - in - 1 && Math.abs(z) >= this.hz - in - 1;
    }

    // =====================================================================================
    // Grundriss (für das Gelände)
    // =====================================================================================

    /** Steht hier Mauerwerk (Mauer, Turm, Torbau, Strebepfeiler)? Dort wird bis zum Boden gegründet. */
    boolean structure(int x, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        if (ax <= this.hx && az <= this.hz && (ax > this.hx - this.thickness || az > this.hz - this.thickness)) {
            return true;
        }
        double dx = ax - this.hx;
        double dz = az - this.hz;
        if (this.tower == Tower.ROUND ? dx * dx + dz * dz <= this.radius * this.radius : Math.abs(dx) <= this.square && Math.abs(dz) <= this.square) {
            return true;
        }
        if (this.flank && this.flankAt(x, z)) {
            return true;
        }
        if (this.gate != Gate.ARCH && ax <= this.gateHalf && z >= this.gateZ0 && z <= this.gateZ1) {
            return true;
        }
        return this.buttresses && this.buttress(x, z);
    }

    /** Liegt hier ein Schalenturm (halbrund vor der West-, Ost- oder Nordmauer)? */
    boolean flankAt(int x, int z) {
        int ax = Math.abs(x);
        if (ax >= this.hx && (ax - this.hx) * (ax - this.hx) + z * z <= this.flankR * this.flankR) {
            return true;
        }
        return this.hx >= 17 && z <= -this.hz && x * x + (z + this.hz) * (z + this.hz) <= this.flankR * this.flankR;
    }

    /** Ein Strebepfeiler außen an der Mauer (jeder sechste Stein, nicht an den Ecken und nicht am Tor). */
    boolean buttress(int x, int z) {
        int in = this.inward();
        if (Math.abs(x) == this.hx + 1 && Math.abs(z) < this.hz - in - 1 && Math.floorMod(z, 6) == 3) {
            return !(this.flank && Math.abs(z) <= this.flankR + 1);
        }
        if (Math.abs(z) == this.hz + 1 && Math.abs(x) < this.hx - in - 1 && Math.floorMod(x, 6) == 3) {
            return z < 0 ? !(this.flank && this.hx >= 17 && Math.abs(x) <= this.flankR + 1) : Math.abs(x) > this.gateHalf + 1;
        }
        return false;
    }

    /** Der Hof (innerhalb der Mauern, ohne Mauerwerk): wird eingeebnet. */
    boolean yard(int x, int z) {
        return Math.abs(x) <= this.ix() && Math.abs(z) <= this.iz() && !this.structure(x, z);
    }

    /** Der Weg vor dem Tor. */
    boolean approach(int x, int z) {
        return Math.abs(x) <= this.passage + 1 && z > this.gateZ1 && z <= this.gateZ1 + APPROACH;
    }

    /** Der Rand um die Burg: zu hohes Gelände wird abgetragen. */
    boolean margin(int x, int z) {
        int out = this.inward() + MARGIN;
        return Math.abs(x) <= this.hx + out && Math.abs(z) <= this.hz + out;
    }

    // =====================================================================================
    // CastlePlan
    // =====================================================================================

    @Override
    public int platform() {
        return Math.max(this.hx, this.hz) + this.inward();
    }

    @Override
    public int blend() {
        return this.reach - this.platform() - 1;
    }

    @Override
    public int reach() {
        return this.reach;
    }

    @Override
    public int height() {
        return this.height;
    }

    @Override
    public boolean adaptsTerrain() {
        return true;
    }

    @Override
    public BlockPos standard() {
        return this.keep.standard();
    }

    @Override
    public BlockPos throne() {
        return this.keep.throne();
    }

    @Override
    public BlockPos treasury() {
        return this.keep.treasury();
    }

    @Override
    public List<RealmCastle.Post> posts() {
        return this.posts;
    }

    @Override
    public void build(VillageBuilder b, Realm realm, CastleStyle style, CastleStyle.Climate climate, ResourceKey<LootTable> treasury,
            ResourceKey<LootTable> armory, ResourceKey<LootTable> stores) {
        new DesignedCastle(b, realm, style, climate, treasury, armory, stores, this).build();
    }

    /** Für die Vorführung: Lage des Bergfrieds (Mitte x, Nord- und Südwand), Boden des Thronsaals, Höhe des Wehrgangs. */
    public int keepX() {
        return this.keep.cx();
    }

    public int keepNorth() {
        return this.keep.zn();
    }

    public int keepSouth() {
        return this.keep.zs();
    }

    public int hallFloor() {
        return this.keep.hall();
    }

    public int keepRoof() {
        return this.keep.roof();
    }

    @Override
    public String toString() {
        return this.seat + " " + (2 * this.hx + 1) + "×" + (2 * this.hz + 1) + ", Mauer " + this.walk + ", " + this.tower + "/" + this.towerRoof
                + (this.flank ? " mit Schalentürmen" : "") + ", Tor " + this.gate + ", Bergfried " + (2 * this.keep.half() + 1) + "×"
                + (this.keep.zs() - this.keep.zn() + 1) + " bis " + this.keep.roof() + " " + this.keep.top() + (this.keep.cx() != 0 ? " seitlich" : "")
                + ", " + this.rooms.size() + " Gebäude, " + this.posts.size() + " Posten";
    }
}
