package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HangingMossBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import org.jspecify.annotations.Nullable;

/**
 * Zierrat für die Bauwerke (seit 1.0 Beta 18): gemischtes, verwittertes Mauerwerk statt glatter Flächen, Gesimse und Sockel, Strebepfeiler,
 * Satteldächer mit Überstand und Ortgang, Gauben, Schornsteine, Bogenfenster, Efeu, Geröllhaufen, Findlinge, Wege, die dem Gelände
 * folgen, und Bewuchs ringsum. Alles hängt nur von der Stelle und dem Samen ab – so passt es über Chunkgrenzen zusammen.
 */
final class Zier {
    private Zier() {}

    // =====================================================================================
    // Stoffe
    // =====================================================================================

    /** Ein Baustoff: welcher Block an welche Stelle kommt. */
    @FunctionalInterface
    interface Stoff {
        BlockState at(VillageBuilder b, int x, int y, int z);
    }

    /** Ein Anteil in einer Mischung. */
    record Teil(BlockState state, float anteil) {}

    static Teil teil(Block block, float anteil) {
        return new Teil(block.defaultBlockState(), anteil);
    }

    static Stoff rein(Block block) {
        BlockState state = block.defaultBlockState();
        return (b, x, y, z) -> state;
    }

    static Stoff rein(BlockState state) {
        return (b, x, y, z) -> state;
    }

    /**
     * Gleichmäßig verteilter Wert (0 bis 1), der sich nur langsam ändert: Flecken von etwa {@code zelle} Blöcken mit etwas Körnung – für
     * Mischungen, die wie verwittert aussehen und nicht wie ein Schachbrett.
     */
    static float fleck(VillageBuilder b, int x, int y, int z, double zelle, int salz) {
        double fx = x / zelle + 0.37 * salz;
        double fy = y / zelle;
        double fz = z / zelle - 0.21 * salz;
        int ix = (int) Math.floor(fx);
        int iy = (int) Math.floor(fy);
        int iz = (int) Math.floor(fz);
        double tx = weich(fx - ix);
        double ty = weich(fy - iy);
        double tz = weich(fz - iz);
        double v = 0.0;
        for (int k = 0; k < 8; k++) {
            int dx = k & 1;
            int dy = k >> 1 & 1;
            int dz = k >> 2;
            double w = (dx == 1 ? tx : 1 - tx) * (dy == 1 ? ty : 1 - ty) * (dz == 1 ? tz : 1 - tz);
            v += w * b.noise(ix + dx + salz * 977, iy + dy - salz * 311, iz + dz + salz * 53);
        }
        double u = 0.62 * v + 0.38 * b.noise(x * 3 + salz, y * 5 - salz, z * 7 + salz * 13);
        return (float) (1.0 / (1.0 + Math.exp(-(u - 0.5) * 10.5)));
    }

    private static double weich(double t) {
        return t * t * (3 - 2 * t);
    }

    /** Gemischtes Mauerwerk: {@code grund}, darin Flecken der übrigen Teile (jeder mit seinem Anteil). */
    static Stoff mischung(int salz, Block grund, Teil... teile) {
        BlockState base = grund.defaultBlockState();
        return (b, x, y, z) -> {
            for (int i = 0; i < teile.length; i++) {
                if (fleck(b, x, y, z, 3.2, salz + i * 7) < teile[i].anteil) {
                    return teile[i].state;
                }
            }
            return base;
        };
    }

    /** Von {@code unten} (bis Höhe y0) nach {@code oben} (ab y1) – dazwischen gemischt. */
    static Stoff verlauf(Stoff unten, Stoff oben, int y0, int y1) {
        return (b, x, y, z) -> {
            float p = y1 <= y0 ? (y >= y1 ? 1.0f : 0.0f) : (y - y0) / (float) (y1 - y0);
            return (b.noise(x * 5 + 1, y * 3 + 2, z * 9 + 4) < p ? oben : unten).at(b, x, y, z);
        };
    }

    /** Alter Steinziegel: bemoost (unten mehr), rissig, hier und da Bruchstein. */
    static Stoff altstein(int salz) {
        return altstein(salz, 6);
    }

    /** Wie {@link #altstein(int)}; ab der Höhe {@code trocken} kaum noch Moos. */
    static Stoff altstein(int salz, int trocken) {
        return verlauf(mischung(salz, Blocks.STONE_BRICKS, teil(Blocks.MOSSY_STONE_BRICKS, 0.38f), teil(Blocks.MOSSY_COBBLESTONE, 0.14f),
                teil(Blocks.CRACKED_STONE_BRICKS, 0.12f)), mischung(salz + 1, Blocks.STONE_BRICKS, teil(Blocks.CRACKED_STONE_BRICKS, 0.16f),
                teil(Blocks.MOSSY_STONE_BRICKS, 0.1f), teil(Blocks.ANDESITE, 0.08f)), 0, trocken);
    }

    /** Tiefenschiefer: Ziegel mit Fliesen und Rissen – für dunkle Sockel, Ecken und Gesimse. */
    static Stoff dunkelstein(int salz) {
        return mischung(salz, Blocks.DEEPSLATE_BRICKS, teil(Blocks.CRACKED_DEEPSLATE_BRICKS, 0.16f), teil(Blocks.DEEPSLATE_TILES, 0.16f),
                teil(Blocks.COBBLED_DEEPSLATE, 0.1f));
    }

    /** Bruchstein, unten bemoost, oben mit Andesit und Stein gemischt. */
    static Stoff bruchstein(int salz) {
        return verlauf(mischung(salz, Blocks.COBBLESTONE, teil(Blocks.MOSSY_COBBLESTONE, 0.4f), teil(Blocks.STONE, 0.12f)),
                mischung(salz + 1, Blocks.COBBLESTONE, teil(Blocks.ANDESITE, 0.2f), teil(Blocks.STONE, 0.16f), teil(Blocks.MOSSY_COBBLESTONE, 0.08f)),
                0, 5);
    }

    /** Aus zwei Sorten eine: in Flecken mit {@code anteil} die zweite (Treppen, Stufen, Mauern – alles, was eine Form hat). */
    static Block wahl(VillageBuilder b, int x, int y, int z, int salz, float anteil, Block eins, Block zwei) {
        return zwei != null && anteil > 0.0f && fleck(b, x, y, z, 2.6, salz) < anteil ? zwei : eins;
    }

    static void set(VillageBuilder b, int x, int y, int z, Stoff stoff) {
        if (b.here(x, y, z)) {
            b.set(x, y, z, stoff.at(b, x, y, z));
        }
    }

    static void fill(VillageBuilder b, int x0, int y0, int z0, int x1, int y1, int z1, Stoff stoff) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                if (!b.here(x, y0, z)) {
                    continue;
                }
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                    b.set(x, y, z, stoff.at(b, x, y, z));
                }
            }
        }
    }

    /** Vier Wände (nur der Rand), an den Ecken ein eigener Stoff. */
    static void waende(VillageBuilder b, int x0, int z0, int x1, int z1, int y0, int y1, Stoff wand, Stoff ecke) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                set(b, x, y, z0, x == x0 || x == x1 ? ecke : wand);
                set(b, x, y, z1, x == x0 || x == x1 ? ecke : wand);
            }
            for (int z = z0 + 1; z < z1; z++) {
                set(b, x0, y, z, wand);
                set(b, x1, y, z, wand);
            }
        }
    }

    /** Eine Säule nach unten bis zum festen Boden (höchstens {@code tief}): Fundament für alles, was über den ebenen Platz hinausragt. */
    static void fuss(VillageBuilder b, int x, int y, int z, int tief, Stoff stoff) {
        if (!b.here(x, y, z)) {
            return;
        }
        for (int k = 0; k < tief; k++) {
            BlockState old = b.get(x, y - k, z);
            if (VillageBuilder.isSolidGround(old)) {
                return;
            }
            b.set(x, y - k, z, stoff.at(b, x, y - k, z));
        }
    }

    // =====================================================================================
    // Treppenringe: Gesims, Sockel, Kragsteine
    // =====================================================================================

    /** Ein Ring aus Treppen auf dem Rand des Rechtecks, die hohe Seite nach innen; {@code frei}: diese Stellen bleiben leer. */
    static void ring(VillageBuilder b, int x0, int z0, int x1, int z1, int y, Block stairs, Half half, @Nullable BiPredicate<Integer, Integer> frei) {
        for (int x = x0 + 1; x < x1; x++) {
            stufe(b, x, y, z0, stairs, Direction.SOUTH, half, StairsShape.STRAIGHT, frei);
            stufe(b, x, y, z1, stairs, Direction.NORTH, half, StairsShape.STRAIGHT, frei);
        }
        for (int z = z0 + 1; z < z1; z++) {
            stufe(b, x0, y, z, stairs, Direction.EAST, half, StairsShape.STRAIGHT, frei);
            stufe(b, x1, y, z, stairs, Direction.WEST, half, StairsShape.STRAIGHT, frei);
        }
        stufe(b, x0, y, z0, stairs, Direction.SOUTH, half, StairsShape.OUTER_LEFT, frei);
        stufe(b, x1, y, z0, stairs, Direction.SOUTH, half, StairsShape.OUTER_RIGHT, frei);
        stufe(b, x0, y, z1, stairs, Direction.NORTH, half, StairsShape.OUTER_RIGHT, frei);
        stufe(b, x1, y, z1, stairs, Direction.NORTH, half, StairsShape.OUTER_LEFT, frei);
    }

    private static void stufe(VillageBuilder b, int x, int y, int z, Block stairs, Direction facing, Half half, StairsShape shape,
            @Nullable BiPredicate<Integer, Integer> frei) {
        if (frei == null || !frei.test(x, z)) {
            b.set(x, y, z, VillageBuilder.stairs(stairs, facing, half, shape));
        }
    }

    /** Ein Gesims rings um die Mauern (x0..x1, z0..z1): umgedrehte Treppen, einen Block vorgekragt. */
    static void gesims(VillageBuilder b, int x0, int z0, int x1, int z1, int y, Block stairs) {
        ring(b, x0 - 1, z0 - 1, x1 + 1, z1 + 1, y, stairs, Half.TOP, null);
    }

    /** Ein Sockel rings um die Mauern: Treppen am Boden; vor der Tür ({@code frei}) bleibt Platz. */
    static void sockel(VillageBuilder b, int x0, int z0, int x1, int z1, int y, Block stairs, Stoff grund, @Nullable BiPredicate<Integer, Integer> frei) {
        ring(b, x0 - 1, z0 - 1, x1 + 1, z1 + 1, y, stairs, Half.BOTTOM, frei);
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z : new int[] {z0 - 1, z1 + 1}) {
                fuss(b, x, y - 1, z, 8, grund);
            }
        }
        for (int z = z0; z <= z1; z++) {
            for (int x : new int[] {x0 - 1, x1 + 1}) {
                fuss(b, x, y - 1, z, 8, grund);
            }
        }
    }

    /** Ein Strebepfeiler vor der Wand (die Wand liegt bei (x, z), er steht einen Block in Richtung {@code aus}): oben abgeschrägt. */
    static void strebe(VillageBuilder b, int x, int z, Direction aus, int y0, int y1, Stoff stoff, Block stairs) {
        int px = x + aus.getStepX();
        int pz = z + aus.getStepZ();
        fuss(b, px, y0 - 1, pz, 8, stoff);
        for (int y = y0; y < y1; y++) {
            set(b, px, y, pz, stoff);
        }
        b.set(px, y1, pz, VillageBuilder.stairs(stairs, aus.getOpposite(), Half.BOTTOM));
    }

    /** Wie {@link #strebe}, unten doppelt so tief (zweistufig) – für hohe Mauern. */
    static void strebeGross(VillageBuilder b, int x, int z, Direction aus, int y0, int mitte, int y1, Stoff stoff, Block stairs) {
        strebe(b, x, z, aus, y0, y1, stoff, stairs);
        strebe(b, x + aus.getStepX(), z + aus.getStepZ(), aus, y0, mitte, stoff, stairs);
    }

    // =====================================================================================
    // Dächer
    // =====================================================================================

    /** Womit ein Dach gedeckt ist: die Deckung, in Flecken eine zweite Sorte, der Ortgang (die sichtbare Dachkante) aus einem dritten Stoff. */
    record Dach(Block stairs, Block slab, Block full, Block stairs2, Block slab2, Block full2, float anteil, Block randStairs, Block randSlab,
            Block randFull) {
        static Dach holz(Kit.Wood main, Kit.Wood zwei, float anteil, Kit.Wood rand) {
            return new Dach(main.stairs(), main.slab(), main.planks(), zwei.stairs(), zwei.slab(), zwei.planks(), anteil, rand.stairs(), rand.slab(),
                    rand.planks());
        }

        static Dach ziegel(String name, Kit.Wood ersatz, Kit.Wood rand) {
            Block stairs = Kit.mod(name + "_stairs", ersatz.stairs());
            Block slab = Kit.mod(name + "_slab", ersatz.slab());
            Block full = Kit.mod(name + "s", Kit.mod(name, ersatz.planks()));
            return new Dach(stairs, slab, full, stairs, slab, full, 0.0f, rand.stairs(), rand.slab(), rand.planks());
        }

        Dach dazu(Block s2, Block sl2, Block f2, float a) {
            return new Dach(this.stairs, this.slab, this.full, s2, sl2, f2, a, this.randStairs, this.randSlab, this.randFull);
        }

        Block treppe(VillageBuilder b, int x, int y, int z) {
            return wahl(b, x, y, z, 71, this.anteil, this.stairs, this.stairs2);
        }

        Block stufe(VillageBuilder b, int x, int y, int z) {
            return wahl(b, x, y, z, 71, this.anteil, this.slab, this.slab2);
        }

        Block voll(VillageBuilder b, int x, int y, int z) {
            return wahl(b, x, y, z, 71, this.anteil, this.full, this.full2);
        }
    }

    /**
     * Ein Satteldach mit Überstand: First entlang z ({@code laengsZ}) oder x. {@code u0..u1} sind die Traufwände, {@code v0..v1} die Giebel,
     * {@code y} die Traufhöhe (die Mauern reichen bis y - 1 oder y). Der Ortgang steht {@code vor} Blöcke vor den Giebeln, zwei Blöcke stark
     * aus eigenem Holz; darunter bleibt der Giebel im Schatten. Gibt die Höhe des Firsts zurück.
     */
    static int sattel(VillageBuilder b, boolean laengsZ, int u0, int u1, int v0, int v1, int y, Dach d, int vor, Stoff giebel) {
        Direction plus = laengsZ ? Direction.EAST : Direction.SOUTH;
        Direction minus = plus.getOpposite();
        // Mauerkrone schließen und das Grunddach setzen (der Baukasten kennt die Lücken unter der Traufe)
        if (laengsZ) {
            b.gableAlongZ(u0, u1, v0, v1, y, d.stairs, d.full.defaultBlockState(), d.slab.defaultBlockState(), d.full.defaultBlockState());
        } else {
            b.gableAlongX(v0, v1, u0, u1, y, d.stairs, d.full.defaultBlockState(), d.slab.defaultBlockState(), d.full.defaultBlockState());
        }
        for (int i = 0;; i++) {
            int left = u0 - 1 + i;
            int right = u1 + 1 - i;
            int h = y + i;
            if (left > right) {
                return h - 1;
            }
            for (int v = v0 - vor; v <= v1 + vor; v++) {
                boolean rand = v == v0 - vor || v == v1 + vor;
                if (left == right) {
                    int x = laengsZ ? left : v;
                    int z = laengsZ ? v : left;
                    b.set(x, h - 1, z, (rand ? d.randFull : d.voll(b, x, h - 1, z)).defaultBlockState());
                    b.set(x, h, z, VillageBuilder.slab(rand ? d.randSlab : d.stufe(b, x, h, z), SlabType.BOTTOM));
                    continue;
                }
                int xl = laengsZ ? left : v;
                int zl = laengsZ ? v : left;
                int xr = laengsZ ? right : v;
                int zr = laengsZ ? v : right;
                b.set(xl, h, zl, VillageBuilder.stairs(rand ? d.randStairs : d.treppe(b, xl, h, zl), plus, Half.BOTTOM));
                b.set(xr, h, zr, VillageBuilder.stairs(rand ? d.randStairs : d.treppe(b, xr, h, zr), minus, Half.BOTTOM));
                if (rand && left + 1 < right) {
                    // die Unterseite der Dachkante: umgedrehte Treppen machen sie zwei Blöcke stark
                    if (left + 1 == right - 1) {
                        b.set(laengsZ ? left + 1 : v, h, laengsZ ? v : left + 1, d.randFull.defaultBlockState());
                    } else {
                        b.set(laengsZ ? left + 1 : v, h, laengsZ ? v : left + 1, VillageBuilder.stairs(d.randStairs, minus, Half.TOP));
                        b.set(laengsZ ? right - 1 : v, h, laengsZ ? v : right - 1, VillageBuilder.stairs(d.randStairs, plus, Half.TOP));
                    }
                }
            }
            if (left == right) {
                return h;
            }
            if (i >= 1) {
                for (int u = left + 1; u < right; u++) {
                    for (int v : new int[] {v0, v1}) {
                        set(b, laengsZ ? u : v, h, laengsZ ? v : u, giebel);
                    }
                }
            }
        }
    }

    /**
     * Ein steiles Dach (doppelt so hoch wie {@link #sattel}) – für Kapellen, Türme und alles, was spitz und gotisch wirken soll. Gleiche
     * Angaben; {@code y} ist die erste Höhe über den Mauern. Gibt die Höhe des Firsts zurück.
     */
    static int steildach(VillageBuilder b, boolean laengsZ, int u0, int u1, int v0, int v1, int y, Dach d, int vor, Stoff giebel) {
        Direction plus = laengsZ ? Direction.EAST : Direction.SOUTH;
        Direction minus = plus.getOpposite();
        for (int i = 0;; i++) {
            int left = u0 - 1 + i;
            int right = u1 + 1 - i;
            if (left > right) {
                return y + 2 * i - 2;
            }
            for (int v = v0 - vor; v <= v1 + vor; v++) {
                boolean rand = v == v0 - vor || v == v1 + vor;
                for (int side = 0; side < 2; side++) {
                    int u = side == 0 ? left : right;
                    int x = laengsZ ? u : v;
                    int z = laengsZ ? v : u;
                    if (i > 0) {
                        b.set(x, y + 2 * i - 1, z, (rand ? d.randFull : d.voll(b, x, y + 2 * i - 1, z)).defaultBlockState());
                        if (rand && i > 1 || i == 1) {
                            // die Dachkante bleibt auch von unten geschlossen; über der Mauerkrone keine Lücke
                            b.set(x, y + 2 * i - 2, z, (rand ? d.randFull : d.voll(b, x, y + 2 * i - 2, z)).defaultBlockState());
                        }
                    }
                    if (left == right) {
                        b.set(x, y + 2 * i, z, VillageBuilder.slab(rand ? d.randSlab : d.stufe(b, x, y + 2 * i, z), SlabType.BOTTOM));
                    } else {
                        b.set(x, y + 2 * i, z, VillageBuilder.stairs(rand ? d.randStairs : d.treppe(b, x, y + 2 * i, z), side == 0 ? plus : minus, Half.BOTTOM));
                    }
                }
            }
            if (i >= 1) {
                for (int u = left; u <= right; u++) {
                    for (int v : new int[] {v0, v1}) {
                        for (int k = 2 * i - 2; k <= (u == left || u == right ? 2 * i - 2 : 2 * i - 1); k++) {
                            set(b, laengsZ ? u : v, y + k, laengsZ ? v : u, giebel);
                        }
                    }
                }
            }
            if (left == right) {
                return y + 2 * i;
            }
        }
    }

    /**
     * Eine Kuppel um (cx, cz): Halbmesser {@code r} in Höhe {@code y}, {@code hoch} Lagen; außen Treppen, die die Rundung glätten, innen hohl.
     * {@code fehlt} (Versatz zur Mitte): Dort ist sie eingestürzt. Gibt die Höhe des Scheitels zurück.
     */
    static int kuppel(VillageBuilder b, int cx, int y, int cz, double r, int hoch, Stoff voll, Block stairs, @Nullable BiPredicate<Integer, Integer> fehlt) {
        for (int k = 0; k < hoch; k++) {
            double aussen = r * Math.sqrt(1.0 - (double) (k * k) / (hoch * hoch));
            double darauf = k + 1 == hoch ? -9.0 : r * Math.sqrt(1.0 - (double) ((k + 1) * (k + 1)) / (hoch * hoch));
            int R = (int) Math.ceil(aussen);
            for (int dx = -R; dx <= R; dx++) {
                for (int dz = -R; dz <= R; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > aussen + 0.3 || d <= darauf - 0.9 || fehlt != null && fehlt.test(dx, dz) || !b.here(cx + dx, y + k, cz + dz)) {
                        continue;
                    }
                    // was die nächste Lage nicht mehr deckt und am Rand liegt, ist abgeschrägt
                    boolean rand = d > darauf + 0.3 && d > aussen - 0.7;
                    b.set(cx + dx, y + k, cz + dz, rand && k + 1 < hoch ? VillageBuilder.ringStair(stairs, Half.BOTTOM, dx, dz, aussen + 0.3)
                            : voll.at(b, cx + dx, y + k, cz + dz));
                }
            }
        }
        return y + hoch - 1;
    }

    /**
     * Eine Gaube im Dach: ein Fenster ({@code glas}, zwei hoch) mit Wangen und eigenem kleinen Satteldach; (x, y, z) ist das untere
     * Fensterfeld, {@code aus} zeigt vom Dach weg, {@code tief} Blöcke reicht sie zurück (bis ins Dach hinein).
     */
    static void gaube(VillageBuilder b, int x, int y, int z, Direction aus, int tief, Stoff wange, BlockState glas, Dach d) {
        Direction s = aus.getClockWise();
        for (int k = 0; k < tief; k++) {
            int px = x - aus.getStepX() * k;
            int pz = z - aus.getStepZ() * k;
            // die Wangen nur, wo sie über dem Dach (45 Grad steil) stehen; darunter bleibt der Dachboden offen
            for (int j = k; j <= 1; j++) {
                for (int side = -1; side <= 1; side += 2) {
                    set(b, px + s.getStepX() * side, y + j, pz + s.getStepZ() * side, wange);
                }
            }
            for (int j = k; k > 0 && j <= 2; j++) {
                b.set(px, y + j, pz, Kit.s(Blocks.AIR));
            }
            if (k == 0) {
                b.set(px, y, pz, glas);
                b.set(px, y + 1, pz, glas);
                set(b, px, y + 2, pz, wange);
            }
        }
        for (int k = -1; k < tief; k++) {
            int px = x - aus.getStepX() * k;
            int pz = z - aus.getStepZ() * k;
            for (int side = -1; side <= 1; side += 2) {
                int qx = px + s.getStepX() * side;
                int qz = pz + s.getStepZ() * side;
                b.set(qx, y + 2, qz, VillageBuilder.stairs(k < 0 ? d.randStairs : d.treppe(b, qx, y + 2, qz), side < 0 ? s : s.getOpposite(), Half.BOTTOM));
            }
            b.set(px, y + 3, pz, VillageBuilder.slab(k < 0 ? d.randSlab : d.stufe(b, px, y + 3, pz), SlabType.BOTTOM));
            if (k < 0) {
                b.set(px, y + 2, pz, VillageBuilder.slab(d.randSlab, SlabType.TOP));
            }
        }
    }

    /** Ein Schornstein (1 × 1) von y0 bis y1, darüber Klappen und Rauch. */
    static void schlot(VillageBuilder b, int x, int z, int y0, int y1, Stoff stoff, Block klappe, boolean rauch) {
        for (int y = y0; y <= y1; y++) {
            set(b, x, y, z, stoff);
        }
        if (rauch) {
            b.set(x, y1 + 1, z, Kit.s(Blocks.CAMPFIRE));
            for (Direction d : Direction.Plane.HORIZONTAL) {
                Kit.shutter(b, x + d.getStepX(), y1 + 1, z + d.getStepZ(), klappe, d);
            }
        }
    }

    // =====================================================================================
    // Fenster und Kleinteile an der Wand
    // =====================================================================================

    /** Eine Klappe als Fensterbank vor der Wand, darauf ein Blumentopf ({@code topf}) oder nichts. */
    static void fensterbank(VillageBuilder b, int x, int y, int z, Direction aus, Block klappe, @Nullable Block topf) {
        int px = x + aus.getStepX();
        int pz = z + aus.getStepZ();
        b.set(px, y - 1, pz, klappe.defaultBlockState().setValue(TrapDoorBlock.FACING, aus).setValue(TrapDoorBlock.HALF, Half.TOP));
        if (topf != null) {
            b.set(px, y, pz, topf.defaultBlockState());
        }
    }

    /** Läden links und rechts eines Fensters der Breite {@code breite} (gemessen von (x, z) in Richtung {@code entlang}). */
    static void laeden(VillageBuilder b, int x, int y, int z, int hoch, Direction aus, Direction entlang, int breite, Block klappe) {
        for (int k = 0; k < hoch; k++) {
            Kit.shutter(b, x - entlang.getStepX() + aus.getStepX(), y + k, z - entlang.getStepZ() + aus.getStepZ(), klappe, aus);
            Kit.shutter(b, x + entlang.getStepX() * breite + aus.getStepX(), y + k, z + entlang.getStepZ() * breite + aus.getStepZ(), klappe, aus);
        }
    }

    /** Ein Rundbogen über einer Öffnung von {@code breite} Blöcken: an den oberen Ecken umgedrehte Treppen. */
    static void bogen(VillageBuilder b, int x, int y, int z, Direction entlang, int breite, Block stairs) {
        b.set(x, y, z, VillageBuilder.stairs(stairs, entlang.getOpposite(), Half.TOP));
        int ex = x + entlang.getStepX() * (breite - 1);
        int ez = z + entlang.getStepZ() * (breite - 1);
        b.set(ex, y, ez, VillageBuilder.stairs(stairs, entlang, Half.TOP));
    }

    /** Ein Pfosten mit Ausleger und hängender Laterne (der Ausleger zeigt nach {@code arm}); steht auf dem gewachsenen Boden. */
    static void laternenpfahl(VillageBuilder b, int x, int z, Kit.Wood wood, Direction arm, Block lantern) {
        int y = Kit.groundAt(b, x, z, 6);
        if (y == Integer.MIN_VALUE) {
            return;
        }
        b.set(x, y, z, wood.logY());
        for (int k = 1; k <= 2; k++) {
            b.set(x, y + k, z, wood.fence());
        }
        b.set(x, y + 3, z, wood.logY());
        if (!b.here(x + arm.getStepX(), y, z + arm.getStepZ())) {
            // der Ausleger läge im Nachbarchunk, der den Boden unter dem Pfosten nicht kennt: Die Laterne steht dann obenauf
            b.set(x, y + 4, z, lantern.defaultBlockState());
            return;
        }
        b.set(x + arm.getStepX(), y + 3, z + arm.getStepZ(), wood.fence());
        b.set(x + arm.getStepX(), y + 2, z + arm.getStepZ(), lantern.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    // =====================================================================================
    // Bewuchs und Verfall
    // =====================================================================================

    /** Efeu (Ranken) an allen freien Wandflächen im Kasten, in Flecken mit {@code dicht}. */
    static void efeu(VillageBuilder b, int x0, int y0, int z0, int x1, int y1, int z1, float dicht, int salz) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!b.here(x, y0, z)) {
                    continue;
                }
                for (int y = y0; y <= y1; y++) {
                    if (!b.get(x, y, z).isAir() || fleck(b, x, y / 2, z, 2.4, salz) >= dicht) {
                        continue;
                    }
                    BlockState vine = Blocks.VINE.defaultBlockState();
                    boolean any = false;
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        BlockState wall = b.get(x + d.getStepX(), y, z + d.getStepZ());
                        if (wall.isSolidRender() && !wall.is(BlockTags.LEAVES)) {
                            vine = vine.setValue(VineBlock.getPropertyForFace(d), true);
                            any = true;
                        }
                    }
                    if (any) {
                        b.set(x, y, z, vine);
                    }
                }
            }
        }
    }

    static BlockState laub(Block leaves) {
        BlockState state = leaves.defaultBlockState();
        return state.hasProperty(LeavesBlock.PERSISTENT) ? state.setValue(LeavesBlock.PERSISTENT, true) : state;
    }

    /** Ein Strauch auf dem gewachsenen Boden: ein kleiner Laubballen, unten breiter. */
    static void strauch(VillageBuilder b, int x, int z, Block leaves, double r) {
        int R = (int) Math.ceil(r);
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                int y = Kit.groundAt(b, x + dx, z + dz, 6);
                if (y == Integer.MIN_VALUE) {
                    continue;
                }
                double d = Math.sqrt(dx * dx + dz * dz) + (b.noise(x + dx, 19, z + dz) - 0.5) * 0.9;
                int h = (int) Math.round((r - d) * 1.1 + 0.4);
                for (int k = 0; k < Math.min(h, 3); k++) {
                    Kit.plant(b, x + dx, y + k, z + dz, laub(leaves));
                }
            }
        }
    }

    /** Ein Findling: ein halb im Boden steckender Fels. */
    static void findling(VillageBuilder b, int x, int z, double r, double h, Stoff stoff) {
        int R = (int) Math.ceil(r);
        int base = Kit.groundAt(b, x, z, 6);
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                int g = Kit.groundAt(b, x + dx, z + dz, 6);
                if (g == Integer.MIN_VALUE) {
                    continue;
                }
                double d = Math.sqrt(dx * dx + dz * dz) / r + (b.noise(x + dx, 23, z + dz) - 0.5) * 0.35;
                if (d >= 1.0) {
                    continue;
                }
                int top = (int) Math.round(h * Math.sqrt(1.0 - d * d) + (b.noise(x + dx, 29, z + dz) - 0.5) * 0.7);
                int from = base == Integer.MIN_VALUE ? g : Math.min(g, base);
                for (int y = from - 1; y < g + top; y++) {
                    set(b, x + dx, y, z + dz, stoff);
                }
            }
        }
    }

    /** Ein Geröllhaufen, zur Mitte höher; außen einzelne Treppen und Stufen. */
    static void geroell(VillageBuilder b, int x, int z, double r, double h, Stoff stoff, Block stairs, Block slab) {
        int R = (int) Math.ceil(r);
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) / r;
                if (d > 1.0) {
                    continue;
                }
                int g = Kit.groundAt(b, x + dx, z + dz, 6);
                if (g == Integer.MIN_VALUE) {
                    continue;
                }
                double top = h * (1.0 - d) + (b.noise(x + dx, 37, z + dz) - 0.55) * 1.3;
                int full = (int) Math.floor(top);
                for (int k = 0; k < full; k++) {
                    set(b, x + dx, g + k, z + dz, stoff);
                }
                double rest = top - full;
                if (top > 0 && rest > 0.35) {
                    Direction f = Direction.from2DDataValue((int) (b.noise(x + dx, 41, z + dz) * 4));
                    b.set(x + dx, g + Math.max(0, full), z + dz, rest > 0.7 ? VillageBuilder.stairs(stairs, f, Half.BOTTOM)
                            : slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
                }
            }
        }
    }

    /**
     * Ein Weg, der dem Gelände folgt: entlang der Punkte {@code xz} (x0, z0, x1, z1 …) wird die oberste Erde (Gras, Sand, Nylium …) durch
     * {@code belag} ersetzt, am Rand ausgefranst; Kraut darauf verschwindet.
     */
    static void weg(VillageBuilder b, double breite, Stoff belag, int... xz) {
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (int i = 0; i + 1 < xz.length; i += 2) {
            minX = Math.min(minX, xz[i]);
            maxX = Math.max(maxX, xz[i]);
            minZ = Math.min(minZ, xz[i + 1]);
            maxZ = Math.max(maxZ, xz[i + 1]);
        }
        int R = (int) Math.ceil(breite) + 1;
        for (int x = minX - R; x <= maxX + R; x++) {
            for (int z = minZ - R; z <= maxZ + R; z++) {
                if (!b.here(x, 0, z)) {
                    continue;
                }
                double best = Double.MAX_VALUE;
                for (int i = 0; i + 3 < xz.length; i += 2) {
                    best = Math.min(best, abstand(x, z, xz[i], xz[i + 1], xz[i + 2], xz[i + 3]));
                }
                if (best > breite * 0.5 + (b.noise(x, 43, z) - 0.5) * 1.1) {
                    continue;
                }
                int y = Kit.groundAt(b, x, z, 9);
                if (y == Integer.MIN_VALUE || !erde(b.get(x, y - 1, z))) {
                    continue;
                }
                BlockState above = b.get(x, y, z);
                if (above.isAir() || above.is(BlockTags.REPLACEABLE) || above.is(BlockTags.FLOWERS)) {
                    b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    if (b.get(x, y + 1, z).is(BlockTags.REPLACEABLE) || b.get(x, y + 1, z).is(BlockTags.FLOWERS)) {
                        b.set(x, y + 1, z, Blocks.AIR.defaultBlockState());
                    }
                    b.set(x, y - 1, z, belag.at(b, x, y - 1, z));
                }
            }
        }
    }

    /** Gewachsener Boden, den ein Weg oder ein Beet ersetzen darf (kein Mauerwerk, keine Bretter). */
    static boolean erde(BlockState state) {
        return humus(state) || state.is(BlockTags.SAND) || state.is(BlockTags.NYLIUM) || state.is(Blocks.GRAVEL) || state.is(Blocks.NETHERRACK)
                || state.is(Blocks.SOUL_SAND) || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.END_STONE) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.SNOW_BLOCK);
    }

    /** Erde, auf der etwas wächst: Gras, Podsol, Moos, Schlamm und die Erden der Mod (in dieser Version zählt {@code DIRT} kein Gras mehr). */
    static boolean humus(BlockState state) {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.DIRT);
    }

    private static double abstand(int x, int z, int ax, int az, int bx, int bz) {
        double dx = bx - ax;
        double dz = bz - az;
        double len = dx * dx + dz * dz;
        double t = len == 0 ? 0 : Math.clamp(((x - ax) * dx + (z - az) * dz) / len, 0.0, 1.0);
        double ex = x - (ax + dx * t);
        double ez = z - (az + dz * t);
        return Math.sqrt(ex * ex + ez * ez);
    }

    /** Trampelpfad mit Erde und Kies. */
    static Stoff trampelpfad() {
        return mischung(5, Blocks.DIRT_PATH, teil(Blocks.COARSE_DIRT, 0.22f), teil(Blocks.GRAVEL, 0.16f), teil(Blocks.PACKED_MUD, 0.08f));
    }

    /** Alter Steinweg: Bruchstein, Kies und Erde. */
    static Stoff steinweg() {
        return mischung(6, Blocks.COBBLESTONE, teil(Blocks.MOSSY_COBBLESTONE, 0.24f), teil(Blocks.GRAVEL, 0.22f), teil(Blocks.STONE_BRICKS, 0.14f),
                teil(Blocks.COARSE_DIRT, 0.14f));
    }

    /**
     * Bewuchs auf dem gewachsenen Boden im Ring zwischen {@code innen} und {@code aussen} um die Mitte: je Stelle mit {@code dicht} eine der
     * Pflanzen, in Gruppen gleicher Art; {@code frei} bleibt leer (Wege, Türen).
     */
    static void kraut(VillageBuilder b, double innen, double aussen, float dicht, int salz, @Nullable BiPredicate<Integer, Integer> frei, Block... pflanzen) {
        int R = (int) Math.ceil(aussen);
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d < innen || d > aussen || !b.here(x, 0, z) || b.noise(x, 47 + salz, z) >= dicht || frei != null && frei.test(x, z)) {
                    continue;
                }
                int y = Kit.groundAt(b, x, z, 9);
                if (y == Integer.MIN_VALUE || !b.get(x, y, z).isAir() || !erde(b.get(x, y - 1, z)) || b.get(x, y - 1, z).is(Blocks.DIRT_PATH)) {
                    continue;
                }
                Block plant = pflanzen[Math.min(pflanzen.length - 1, (int) (fleck(b, x, 0, z, 4.0, salz + 3) * pflanzen.length))];
                BlockPos pos = b.world(x, y, z);
                BlockState state = plant.defaultBlockState();
                if (state.canSurvive(b.level, pos)) {
                    b.set(x, y, z, state);
                }
            }
        }
    }

    /**
     * Woraus der gewachsene Boden unter dem Bauwerk besteht: der oberste Block der Säule, die der Mitte am nächsten liegt – aber im eigenen
     * Chunk (Luft, wenn es keine gibt). Vorher sahen manche Bauwerke nur unter der Mitte nach: Die bekam in allen übrigen Chunks Luft zurück,
     * und der eingeebnete Platz wechselte an der Chunkgrenze von Stein zu Gras.
     */
    static BlockState boden(VillageBuilder b, int r) {
        for (int d = 0; d <= r; d++) {
            for (int x = -d; x <= d; x++) {
                for (int z = -d; z <= d; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != d || !b.here(x, 0, z)) {
                        continue;
                    }
                    int y = Kit.groundAt(b, x, z, 9);
                    BlockState state = y == Integer.MIN_VALUE ? Blocks.AIR.defaultBlockState() : b.get(x, y - 1, z);
                    if (VillageBuilder.isSolidGround(state) && !state.is(BlockTags.LOGS)) {
                        return state;
                    }
                }
            }
        }
        return Blocks.AIR.defaultBlockState();
    }

    /**
     * Flecken im gewachsenen Boden: Im Ring zwischen {@code innen} und {@code aussen} wird die oberste Erde auf {@code anteil} der Fläche durch
     * {@code belag} ersetzt (Moos, Podsol, Nylium, Kies …); was darauf nicht bestehen kann, verschwindet.
     */
    static void flecken(VillageBuilder b, double innen, double aussen, float anteil, int salz, @Nullable BiPredicate<Integer, Integer> frei, Stoff belag) {
        int R = (int) Math.ceil(aussen);
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d < innen || d > aussen || !b.here(x, 0, z) || frei != null && frei.test(x, z)) {
                    continue;
                }
                // zum Rand hin werden die Flecken kleiner, damit kein Kreis zu sehen ist
                double rest = Math.min(1.0, (aussen - d) / 3.0);
                if (fleck(b, x, 0, z, 3.8, salz) >= anteil * rest) {
                    continue;
                }
                int y = Kit.groundAt(b, x, z, 9);
                if (y == Integer.MIN_VALUE || !erde(b.get(x, y - 1, z)) || b.get(x, y - 1, z).is(Blocks.DIRT_PATH)) {
                    continue;
                }
                b.set(x, y - 1, z, belag.at(b, x, y - 1, z));
                BlockState above = b.get(x, y, z);
                if (!above.isAir() && !above.canSurvive(b.level, b.world(x, y, z))) {
                    b.set(x, y, z, Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /**
     * Ein kleiner Nadelbaum (Stamm {@code hoch}, Fuß bei {@code base}), die Zweige in Stockwerken nach oben schmaler. Er steht auf dem
     * ebenen Platz des Bauwerks: Wie hoch der gewachsene Boden am Stamm liegt, wüsste nur der Chunk, in dem der Stamm steht.
     */
    static void tanne(VillageBuilder b, int x, int base, int z, int hoch, Block log, Block leaves) {
        BlockState l = laub(leaves);
        for (int y = 2; y <= hoch + 1; y++) {
            int rest = hoch + 1 - y;
            double r = rest == 0 ? 0.0 : (y % 2 == hoch % 2 ? 0.55 : 1.0) * (0.7 + rest * 0.42);
            int R = (int) Math.ceil(r);
            for (int dx = -R; dx <= R; dx++) {
                for (int dz = -R; dz <= R; dz++) {
                    if (dx * dx + dz * dz <= r * r + 0.3) {
                        Kit.plant(b, x + dx, base + y, z + dz, l);
                    }
                }
            }
        }
        fuss(b, x, base - 1, z, 8, rein(log));
        for (int y = 0; y < hoch; y++) {
            b.set(x, base + y, z, log.defaultBlockState());
        }
    }

    // =====================================================================================
    // Fels
    // =====================================================================================

    /**
     * Eine Felsnase (für {@link #fels}): Mitte (x, z), Halbmesser am Fuß, Höhe. Ihr Halbmesser nimmt nach oben ab, aber in Stufen: harte Bänke
     * stehen vor, weiche treten zurück – so entstehen Simse und kleine Überhänge statt einer glatten Kuppel.
     */
    record Nase(double x, double z, double rx, double rz, double hoch) {
        /** Wie weit (x, y, z) von der Oberfläche weg ist: ≤ 1 innen. */
        double weite(VillageBuilder b, int px, int y, int pz, int salz) {
            if (y > this.hoch) {
                return 9.0;
            }
            double t = Math.max(0.0, y) / this.hoch;
            int bank = Math.floorDiv(y + salz, 3);
            double stufe = 0.86 + 0.24 * b.noise(bank, 101 + salz, 0);
            double r = Math.pow(1.0 - t * t, 0.55) * stufe + 0.02;
            double dx = (px - this.x) / (this.rx * r);
            double dz = (pz - this.z) / (this.rz * r);
            double kante = (fleck(b, px, bank * 2, pz, 2.8, 103 + salz) - 0.5) * 0.42;
            return Math.sqrt(dx * dx + dz * dz) + kante;
        }
    }

    /** Ob (x, y, z) in einer der Felsnasen liegt – reine Rechnung, für jeden Chunk gleich. */
    static boolean imFels(VillageBuilder b, int x, int y, int z, int salz, Nase... nasen) {
        for (int i = 0; i < nasen.length; i++) {
            Nase n = nasen[i];
            if (Math.abs(x - n.x) <= n.rx + 2 && Math.abs(z - n.z) <= n.rz + 2 && n.weite(b, x, y, z, salz + i) <= 1.0) {
                return true;
            }
        }
        return false;
    }

    /** Ein Felsen aus Nasen auf dem Boden bei y = {@code base}, bis zum gewachsenen Grund hinab: {@code stein} an den Flanken, {@code oben} auf den Simsen. */
    static void fels(VillageBuilder b, int base, Stoff stein, Stoff oben, int salz, Nase... nasen) {
        int x0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE;
        int z0 = Integer.MAX_VALUE;
        int z1 = Integer.MIN_VALUE;
        int hoch = 0;
        for (Nase n : nasen) {
            x0 = Math.min(x0, (int) Math.floor(n.x - n.rx - 1));
            x1 = Math.max(x1, (int) Math.ceil(n.x + n.rx + 1));
            z0 = Math.min(z0, (int) Math.floor(n.z - n.rz - 1));
            z1 = Math.max(z1, (int) Math.ceil(n.z + n.rz + 1));
            hoch = Math.max(hoch, (int) Math.ceil(n.hoch));
        }
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!b.here(x, base, z)) {
                    continue;
                }
                boolean darueber = false;
                for (int y = hoch; y >= 0; y--) {
                    boolean hier = imFels(b, x, y, z, salz, nasen);
                    if (hier) {
                        set(b, x, base + y, z, darueber ? stein : oben);
                    }
                    darueber = hier;
                }
                if (darueber) {
                    fuss(b, x, base - 1, z, 9, stein);
                }
            }
        }
    }

    // =====================================================================================
    // Gewachsenes: Äste, Laub, Moos, Pilze
    // =====================================================================================

    /** Ein Ast, eine Wurzel, ein Tau: von Punkt zu Punkt, Halbmesser von {@code r0} nach {@code r1}; alle Blöcke hängen mit Flächen zusammen. */
    static void ast(VillageBuilder b, double x0, double y0, double z0, double x1, double y1, double z1, double r0, double r1, Stoff stoff) {
        double len = Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
        int steps = Math.max(1, (int) Math.ceil(len * 2.5));
        int px = 0;
        int py = 0;
        int pz = 0;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double cx = x0 + (x1 - x0) * t;
            double cy = y0 + (y1 - y0) * t;
            double cz = z0 + (z1 - z0) * t;
            double r = r0 + (r1 - r0) * t;
            int bx = (int) Math.round(cx);
            int by = (int) Math.round(cy);
            int bz = (int) Math.round(cz);
            if (r >= 0.8) {
                int R = (int) Math.ceil(r);
                for (int dx = -R; dx <= R; dx++) {
                    for (int dz = -R; dz <= R; dz++) {
                        for (int dy = -R; dy <= R; dy++) {
                            double ex = bx + dx - cx;
                            double ey = by + dy - cy;
                            double ez = bz + dz - cz;
                            if (ex * ex + ey * ey + ez * ez <= r * r) {
                                set(b, bx + dx, by + dy, bz + dz, stoff);
                            }
                        }
                    }
                }
            }
            set(b, bx, by, bz, stoff);
            if (i > 0) {
                // schräge Schritte auffüllen, damit nichts nur über eine Kante hängt
                if (bx != px && (by != py || bz != pz)) {
                    set(b, bx, py, pz, stoff);
                }
                if (by != py && bz != pz) {
                    set(b, bx, by, pz, stoff);
                }
            }
            px = bx;
            py = by;
            pz = bz;
        }
    }

    /**
     * Eine Laubwolke (Halbmesser {@code r}, Höhe {@code h}, unten flacher), der Rand zerfranst; nur in der Luft. Mit Anteil {@code moos} hängen
     * darunter Bärte aus {@code bart} (Moosfäden) herab.
     */
    static void laubwolke(VillageBuilder b, double cx, double cy, double cz, double r, double h, Stoff laub, @Nullable Block bart, float moos) {
        for (int x = (int) Math.floor(cx - r); x <= Math.ceil(cx + r); x++) {
            for (int z = (int) Math.floor(cz - r); z <= Math.ceil(cz + r); z++) {
                if (!b.here(x, 0, z)) {
                    continue;
                }
                int unten = Integer.MAX_VALUE;
                for (int y = (int) Math.floor(cy - h); y <= Math.ceil(cy + h); y++) {
                    double ey = (y - cy) / (y < cy ? h * 0.6 : h);
                    double d = (x - cx) * (x - cx) / (r * r) + (z - cz) * (z - cz) / (r * r) + ey * ey;
                    if (d + (b.noise(x, y + 61, z) - 0.5) * 0.55 >= 1.0) {
                        continue;
                    }
                    if (b.get(x, y, z).isAir()) {
                        set(b, x, y, z, laub);
                        unten = Math.min(unten, y);
                    }
                }
                if (bart != null && unten != Integer.MAX_VALUE && b.noise(x * 3, 67, z * 5) < moos) {
                    bart(b, x, unten - 1, z, 1 + (int) (b.noise(x, 71, z) * 4), bart);
                }
            }
        }
    }

    /** Ein Moosbart: {@code lang} Glieder von (x, y, z) nach unten, solange Luft ist. */
    static void bart(VillageBuilder b, int x, int y, int z, int lang, Block bart) {
        BlockState state = bart.defaultBlockState();
        boolean spitze = state.hasProperty(HangingMossBlock.TIP);
        int n = 0;
        while (n < lang && b.here(x, y - n, z) && b.get(x, y - n, z).isAir()) {
            n++;
        }
        for (int k = 0; k < n; k++) {
            b.set(x, y - k, z, spitze ? state.setValue(HangingMossBlock.TIP, k == n - 1) : state);
        }
    }

    /** Ein Baumpilz an der Rinde: eine halbe Scheibe aus {@code hut}; (x, y, z) ist die Stelle vor der Rinde, {@code aus} zeigt weg. */
    static void baumpilz(VillageBuilder b, int x, int y, int z, Direction aus, int r, Block hut) {
        Direction s = aus.getClockWise();
        for (int k = 0; k <= r; k++) {
            int w = (int) Math.round(Math.sqrt(r * r + 0.6 - k * k));
            for (int i = -w; i <= w; i++) {
                Kit.plant(b, x + aus.getStepX() * k + s.getStepX() * i, y, z + aus.getStepZ() * k + s.getStepZ() * i, hut.defaultBlockState());
            }
        }
    }

    /**
     * Ein Riesenpilz mit gewölbtem Hut auf dem gewachsenen Boden bei y = {@code base}: Stiel {@code hoch}, Hut mit Halbmesser {@code r}, außen eine
     * Lage tiefer; in der Mitte des Stiels ein Knick nach {@code neigung}. Unter dem Hut leuchtet {@code licht} (oder nichts).
     */
    static void riesenpilz(VillageBuilder b, int x, int base, int z, int hoch, double r, Direction neigung, Block hut, @Nullable Block licht) {
        int cx = x;
        int cz = z;
        for (int y = 0; y < hoch; y++) {
            if (y == hoch / 2 && hoch >= 4) {
                b.set(cx, base + y, cz, Blocks.MUSHROOM_STEM);
                cx += neigung.getStepX();
                cz += neigung.getStepZ();
            }
            b.set(cx, base + y, cz, Blocks.MUSHROOM_STEM);
        }
        int R = (int) Math.ceil(r);
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r) {
                    continue;
                }
                int top = d > r - 1.0 ? -1 : d > r * 0.45 ? 0 : 1;
                b.set(cx + dx, base + hoch + top, cz + dz, hut);
                if (d > r - 1.0) {
                    if (b.chance(cx + dx, 73, cz + dz, 0.45f)) {
                        Kit.plant(b, cx + dx, base + hoch - 2, cz + dz, hut.defaultBlockState());
                    }
                } else if (top == 1) {
                    b.set(cx + dx, base + hoch, cz + dz, dx == 0 && dz == 0 || licht == null ? Blocks.MUSHROOM_STEM : licht);
                }
            }
        }
    }

    /** Der oberste feste Block einer Säule unter Wasser (eigene Höhe), MIN_VALUE außerhalb des Chunks oder wenn darüber kein Wasser steht. */
    private static int meeresgrund(VillageBuilder b, int x, int z) {
        int y = Kit.groundAt(b, x, z, 9);
        return y == Integer.MIN_VALUE || !b.get(x, y, z).is(Blocks.WATER) ? Integer.MIN_VALUE : y - 1;
    }

    /** Gewachsener Meeresboden (Sand, Kies, Ton, Erde) – kein Mauerwerk und nichts zum Freipinseln. */
    private static boolean seeboden(BlockState state) {
        return state.is(Blocks.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.RED_SAND) || humus(state) || state.is(Blocks.STONE);
    }

    /** Je Koralle: Block, Fächer, Zweig. */
    private static final Block[][] KORALLEN = {{Blocks.TUBE_CORAL_BLOCK, Blocks.TUBE_CORAL_FAN, Blocks.TUBE_CORAL}, {Blocks.BRAIN_CORAL_BLOCK,
            Blocks.BRAIN_CORAL_FAN, Blocks.BRAIN_CORAL}, {Blocks.BUBBLE_CORAL_BLOCK, Blocks.BUBBLE_CORAL_FAN, Blocks.BUBBLE_CORAL}, {Blocks.FIRE_CORAL_BLOCK,
            Blocks.FIRE_CORAL_FAN, Blocks.FIRE_CORAL}, {Blocks.HORN_CORAL_BLOCK, Blocks.HORN_CORAL_FAN, Blocks.HORN_CORAL}};

    /**
     * Ein Korallengarten im Ring zwischen {@code innen} und {@code aussen}: einzelne Stöcke – Kuppeln, Geweihe und Tische, jeder aus einer
     * Art –, dazwischen heller Sand mit Wiesen aus Seegras, Seegurken, Seeanemonen und Muschelschalen. Jede Säule steht auf ihrem eigenen Grund.
     */
    static void korallenbeet(VillageBuilder b, double innen, double aussen, int stoecke, int salz) {
        for (int i = 0; i < stoecke; i++) {
            double a = i * 2.39996 + b.noise(i, 78, salz) * 0.7;
            double d = Math.sqrt(innen * innen + (aussen * aussen - innen * innen) * (i + 0.5) / stoecke);
            koralle(b, (int) Math.round(Math.cos(a) * d), (int) Math.round(Math.sin(a) * d), (int) (b.noise(i, 79, salz) * 5), (int) (b.noise(i, 80, salz) * 3),
                    1.2 + b.noise(i, 81, salz) * 1.2, salz + i);
        }
        Block[] klein = {Blocks.SEAGRASS, Blocks.SEA_PICKLE, Kit.mod("purple_sea_anemone", Blocks.SEAGRASS), Kit.mod("orange_sea_anemone", Blocks.SEAGRASS),
                Kit.mod("scallop_shells", Blocks.SEAGRASS), Blocks.TUBE_CORAL_FAN, Blocks.FIRE_CORAL, Blocks.HORN_CORAL_FAN};
        int R = (int) Math.ceil(aussen);
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d < innen - 1.5 || d > aussen || !b.here(x, 0, z)) {
                    continue;
                }
                int y = meeresgrund(b, x, z);
                if (y == Integer.MIN_VALUE || !seeboden(b.get(x, y, z))) {
                    continue;
                }
                float n = b.noise(x, 82 + salz, z);
                if (fleck(b, x, 0, z, 3.4, salz) < 0.22f) {
                    if (n < 0.6f) {
                        b.set(x, y + 1, z, Kit.wet(Kit.s(Blocks.SEAGRASS)));
                    }
                } else if (n < 0.09f) {
                    b.set(x, y + 1, z, Kit.wet(klein[(int) (b.noise(x, 83 + salz, z) * klein.length)].defaultBlockState()));
                }
            }
        }
    }

    /** Ein Korallenstock bei (cx, cz): {@code form} 0 Kuppel, 1 Geweih, 2 Tisch; {@code s} seine Größe (1,2 bis 2,4). */
    static void koralle(VillageBuilder b, int cx, int cz, int art, int form, double s, int salz) {
        Block[] k = KORALLEN[Math.floorMod(art, KORALLEN.length)];
        int hoch = 2 + (int) Math.round(s);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > 3.2 || !b.here(x, 0, z)) {
                    continue;
                }
                int y = meeresgrund(b, x, z);
                if (y == Integer.MIN_VALUE || !seeboden(b.get(x, y, z))) {
                    continue;
                }
                float n = b.noise(x, 84 + salz, z);
                int von = 1;
                int bis = 0;
                if (form == 0) {
                    double q = d / (s + 0.35);
                    bis = q <= 1.0 ? (int) Math.max(1, Math.round((0.7 + s) * Math.sqrt(1.0 - q * q) + (n - 0.5) * 0.5)) : 0;
                } else if (dx == 0 && dz == 0) {
                    bis = hoch;
                } else if (form == 1) {
                    // die Zinken des Geweihs: an jeder Seite einer, jeder setzt anders hoch an; außen ein zweiter
                    boolean seite = dx == 0 || dz == 0;
                    if (seite && d < 1.5) {
                        von = 1 + (int) (n * 2.4);
                        bis = von + 1 + (int) (b.noise(x, 85 + salz, z) * 1.8);
                    } else if (seite && d < 2.5 && s > 1.6 && n < 0.55f) {
                        von = 3;
                        bis = 4 + (int) (n * 3);
                    }
                } else if (d <= s + 0.45 + (n - 0.5) * 0.5) {
                    von = hoch;
                    bis = hoch;
                }
                int top = 0;
                for (int h = von; h <= bis && b.get(x, y + h + 1, z).is(Blocks.WATER); h++) {
                    b.set(x, y + h, z, k[0]);
                    top = h;
                }
                if (top > 0 && b.noise(x, 86 + salz, z) < (form == 0 ? 0.35f : 0.65f)) {
                    b.set(x, y + top + 1, z, Kit.wet(k[n < 0.5f ? 1 : 2].defaultBlockState()));
                }
            }
        }
    }

    /** In kalten Meeren statt der Korallen: Seetang in Büscheln, Seegras, Seegurken, bemooste Steine. */
    static void tangbeet(VillageBuilder b, double innen, double aussen, float dicht, int salz) {
        int R = (int) Math.ceil(aussen);
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d < innen || d > aussen || !b.here(x, 0, z)) {
                    continue;
                }
                int y = meeresgrund(b, x, z);
                if (y == Integer.MIN_VALUE || !seeboden(b.get(x, y, z))) {
                    continue;
                }
                float f = fleck(b, x, 0, z, 3.0, salz);
                float n = b.noise(x, 79 + salz, z);
                if (f < dicht && n < 0.55f) {
                    int hoch = 2 + (int) (b.noise(x, 80 + salz, z) * 6);
                    for (int h = 1; h <= hoch && b.get(x, y + h, z).is(Blocks.WATER); h++) {
                        boolean spitze = h == hoch || !b.get(x, y + h + 1, z).is(Blocks.WATER);
                        b.set(x, y + h, z, spitze ? Blocks.KELP.defaultBlockState() : Blocks.KELP_PLANT.defaultBlockState());
                        if (spitze) {
                            break;
                        }
                    }
                } else if (f > 0.945f) {
                    b.set(x, y + 1, z, n < 0.5f ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
                } else if (n < 0.2f) {
                    b.set(x, y + 1, z, Kit.wet((n < 0.15f ? Blocks.SEAGRASS : n < 0.18f ? Blocks.SEA_PICKLE : Kit.mod("cockle_shells", Blocks.SEAGRASS))
                            .defaultBlockState()));
                }
            }
        }
    }

    /**
     * Der Zugang vor einer Tür: von (x, z) an {@code lang} Schritte in Richtung {@code aus}, {@code halb} Blöcke zu beiden Seiten. Höchstens ein Block
     * Höhenunterschied je Schritt: Hänge werden angeschnitten (mit Stufen {@code treppe}), über Wasser und Senken führt ein Steg aus Brettern auf
     * Pfosten. Jede Säule kennt nur ihr eigenes Gelände und die Entfernung zur Tür – so passt es über Chunkgrenzen zusammen.
     */
    static void zugang(VillageBuilder b, int x, int z, Direction aus, int halb, int lang, Stoff belag, Kit.Wood steg, Block treppe) {
        Direction s = aus.getClockWise();
        for (int k = 0; k < lang; k++) {
            for (int i = -halb; i <= halb; i++) {
                int px = x + aus.getStepX() * k + s.getStepX() * i;
                int pz = z + aus.getStepZ() * k + s.getStepZ() * i;
                int grund = Kit.groundAt(b, px, pz, 12);
                if (grund == Integer.MIN_VALUE) {
                    continue;
                }
                int offen = grund;
                while (offen < grund + 12 && !b.get(px, offen, pz).getFluidState().isEmpty()) {
                    offen++;
                }
                int ziel = Math.clamp(offen, -k, k);
                for (int y = ziel; y <= ziel + 3; y++) {
                    if (!b.get(px, y, pz).isAir()) {
                        b.set(px, y, pz, Blocks.AIR.defaultBlockState());
                    }
                }
                boolean hinab = k > 0 && offen <= -k;
                boolean hinauf = k > 0 && offen >= k;
                Block stufen = grund >= ziel ? treppe : steg.stairs();
                if (grund >= ziel && !hinauf) {
                    set(b, px, ziel - 1, pz, belag);
                } else if (!hinauf) {
                    b.set(px, ziel - 1, pz, steg.planks().defaultBlockState());
                    if (Math.abs(i) == halb && k % 3 == 0) {
                        fuss(b, px, ziel - 2, pz, 12, (bb, a, c, d) -> steg.logY());
                    }
                }
                if (hinab) {
                    b.set(px, ziel, pz, VillageBuilder.stairs(stufen, aus.getOpposite(), Half.BOTTOM));
                } else if (hinauf) {
                    b.set(px, ziel - 1, pz, VillageBuilder.stairs(treppe, aus, Half.BOTTOM));
                }
            }
        }
    }

    /**
     * Ein toter, kahler Baum auf dem Platz bei y = {@code base}: ein krummer Stamm ({@code hoch} Blöcke), vier Äste, die sich gabeln; darunter
     * Wurzeln bis in den Grund.
     */
    static void totbaum(VillageBuilder b, int x, int base, int z, int hoch, Stoff holz, int salz) {
        double kx = (b.noise(salz, 1, 85) - 0.5) * 2.2;
        double kz = (b.noise(salz, 2, 85) - 0.5) * 2.2;
        fuss(b, x, base - 1, z, 8, holz);
        ast(b, x, base - 1, z, x + kx * 0.5, base + hoch * 0.5, z + kz * 0.5, 0.95, 0.6, holz);
        ast(b, x + kx * 0.5, base + hoch * 0.5, z + kz * 0.5, x + kx, base + hoch, z + kz, 0.6, 0.5, holz);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (b.noise(salz, d.ordinal(), 86) < 0.75f) {
                set(b, x + d.getStepX(), base, z + d.getStepZ(), holz);
                fuss(b, x + d.getStepX(), base - 1, z + d.getStepZ(), 8, holz);
            }
        }
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + b.noise(salz, i, 87) * 1.3;
            double t = 0.45 + i * 0.16;
            double sx = x + kx * t;
            double sy = base + hoch * t;
            double sz = z + kz * t;
            double lang = hoch * (0.5 - i * 0.07);
            double ex = sx + Math.cos(a) * lang;
            double ez = sz + Math.sin(a) * lang;
            double ey = sy + 1.0 + b.noise(salz, i, 88) * 1.5;
            ast(b, sx, sy, sz, ex, ey, ez, 0.5, 0.5, holz);
            ast(b, ex, ey, ez, ex + Math.cos(a - 0.7) * 1.6, ey + 1.6, ez + Math.sin(a - 0.7) * 1.6, 0.5, 0.5, holz);
            ast(b, (sx + ex) / 2, (sy + ey) / 2, (sz + ez) / 2, (sx + ex) / 2 + Math.cos(a + 1.0) * 1.8, (sy + ey) / 2 + 1.4,
                    (sz + ez) / 2 + Math.sin(a + 1.0) * 1.8, 0.5, 0.5, holz);
        }
    }

    /**
     * Eine gewaltige Kette, senkrecht von {@code y0} bis {@code y1}: Glieder aus Blöcken, jedes drei breit und fünf hoch, abwechselnd um eine
     * Vierteldrehung versetzt und ineinandergehakt.
     */
    static void riesenkette(VillageBuilder b, int x, int y0, int y1, int z, Stoff stoff) {
        for (int i = 0; y0 + 3 * i + 4 <= y1; i++) {
            int unten = y0 + 3 * i;
            for (int s = -1; s <= 1; s++) {
                for (int k = 0; k <= 4; k++) {
                    if (s != 0 || k == 0 || k == 4) {
                        set(b, x + (i % 2 == 0 ? s : 0), unten + k, z + (i % 2 == 0 ? 0 : s), stoff);
                    }
                }
            }
        }
    }

    /**
     * Was unter einem schwebenden Felsen hängt: Jede Säule sucht ihren eigenen untersten Block zwischen {@code tief} und −2; an einem kleinen Teil
     * hängen Ketten (am Ende {@code laterne} oder nichts), an anderen Wurzeln.
     */
    static void unterseite(VillageBuilder b, double r, int tief, float ketten, float wurzeln, @Nullable BlockState laterne, int salz) {
        int R = (int) Math.ceil(r);
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                float n = b.noise(x, 353 + salz, z);
                if (n > ketten + wurzeln || x * x + z * z > r * r || !b.here(x, 0, z)) {
                    continue;
                }
                for (int y = tief; y <= -2; y++) {
                    if (b.get(x, y, z).isAir()) {
                        continue;
                    }
                    if (n < ketten) {
                        int lang = 3 + (int) (b.noise(x, 355 + salz, z) * 5);
                        for (int k = 1; k <= lang; k++) {
                            b.set(x, y - k, z, k == lang && laterne != null ? laterne : Blocks.IRON_CHAIN.defaultBlockState());
                        }
                    } else {
                        b.set(x, y - 1, z, Blocks.HANGING_ROOTS);
                    }
                    break;
                }
            }
        }
    }

    /** Ein Käfig aus Eisengittern (3 × 3, zwei hoch) an einer Kette; (x, y, z) ist die Mitte seines Bodens, die Kette reicht bis {@code oben}. */
    static void kaefig(VillageBuilder b, int x, int y, int z, int oben, @Nullable BlockState insasse) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean rand = dx != 0 || dz != 0;
                b.set(x + dx, y, z + dz, VillageBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.TOP));
                if (rand) {
                    b.set(x + dx, y + 1, z + dz, Blocks.IRON_BARS.defaultBlockState());
                    b.set(x + dx, y + 2, z + dz, Blocks.IRON_BARS.defaultBlockState());
                }
                b.set(x + dx, y + 3, z + dz, rand ? VillageBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM) : Blocks.DARK_OAK_PLANKS.defaultBlockState());
            }
        }
        for (int k = y + 4; k <= oben; k++) {
            b.set(x, k, z, Blocks.IRON_CHAIN);
        }
        if (insasse != null) {
            b.set(x, y + 1, z, insasse);
        }
    }

    /**
     * Ein Zaun rings um ein Rechteck auf dem gewachsenen Boden: niedrige Mauer, darauf Eisengitter, alle vier Blöcke ein Pfeiler; in Flecken
     * zerfallen. {@code frei} lässt das Tor offen. Jede Säule steht auf ihrem eigenen Grund.
     */
    static void friedhofszaun(VillageBuilder b, int x0, int z0, int x1, int z1, Stoff mauer, Block pfosten, float zerfall, int salz, BiPredicate<Integer, Integer> frei) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rand = x == x0 || x == x1 || z == z0 || z == z1;
                if (!rand || frei.test(x, z) || !b.here(x, 0, z)) {
                    continue;
                }
                int y = Kit.groundAt(b, x, z, 8);
                if (y == Integer.MIN_VALUE || !b.get(x, y, z).getFluidState().isEmpty()) {
                    continue;
                }
                float f = fleck(b, x, 0, z, 3.0, salz);
                boolean ecke = (x == x0 || x == x1) && (z == z0 || z == z1);
                boolean pfeiler = ecke || (x == x0 || x == x1 ? Math.floorMod(z - z0, 4) == 0 : Math.floorMod(x - x0, 4) == 0);
                fuss(b, x, y - 1, z, 3, mauer);
                if (f < zerfall * 0.5f) {
                    continue;
                }
                set(b, x, y, z, mauer);
                if (pfeiler) {
                    set(b, x, y + 1, z, mauer);
                    if (f > zerfall) {
                        b.set(x, y + 2, z, pfosten);
                    }
                } else if (f > zerfall) {
                    b.set(x, y + 1, z, Blocks.IRON_BARS.defaultBlockState());
                }
            }
        }
    }

    /**
     * Reste einer Mauer rings um ein Rechteck: Jede Säule steht auf ihrem eigenen Grund und ist noch 0 bis {@code hoch} Blöcke hoch (in langen
     * Wellen), oben oft eine Treppe oder Platte. {@code frei} lässt Tore offen.
     */
    static void mauerrest(VillageBuilder b, int x0, int z0, int x1, int z1, int hoch, Stoff stoff, Block stairs, Block slab, int salz, BiPredicate<Integer, Integer> frei) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rand = x == x0 || x == x1 || z == z0 || z == z1;
                if (!rand || frei.test(x, z) || !b.here(x, 0, z)) {
                    continue;
                }
                int y = Kit.groundAt(b, x, z, 8);
                if (y == Integer.MIN_VALUE || !b.get(x, y, z).getFluidState().isEmpty()) {
                    continue;
                }
                boolean ecke = (x == x0 || x == x1) && (z == z0 || z == z1);
                double h = (fleck(b, x, 0, z, 3.6, salz) - 0.32) * 1.5 * hoch + (ecke ? 1.2 : 0.0);
                int voll = (int) Math.floor(Math.min(hoch + 1, h));
                if (voll < 0) {
                    continue;
                }
                fuss(b, x, y - 1, z, 3, stoff);
                for (int k = 0; k < voll; k++) {
                    set(b, x, y + k, z, stoff);
                }
                if (h - voll > 0.45) {
                    boolean entlangX = z == z0 || z == z1;
                    Direction f = b.noise(x, 99 + salz, z) < 0.5f ? entlangX ? Direction.EAST : Direction.SOUTH : entlangX ? Direction.WEST : Direction.NORTH;
                    b.set(x, y + voll, z, h - voll > 0.75 ? VillageBuilder.stairs(stairs, f, Half.BOTTOM) : VillageBuilder.slab(slab, SlabType.BOTTOM));
                }
            }
        }
    }

    /**
     * Eine Chorusranke auf dem gewachsenen Endstein, wie sie im End wächst. Sie bleibt ganz in ihrem Chunk (sonst schnitte der Nachbar, der
     * später baut, sie ab): Liegt die Stelle zu nah an der Grenze, wächst dort nichts.
     */
    static void chorus(VillageBuilder b, int x, int z, int salz) {
        int y = Kit.groundAt(b, x, z, 9);
        if (y == Integer.MIN_VALUE || !b.here(x - 3, y, z - 3) || !b.here(x + 3, y, z + 3) || !b.get(x, y, z).isAir()
                || !b.get(x, y - 1, z).is(Blocks.END_STONE)) {
            return;
        }
        net.minecraft.world.level.block.ChorusFlowerBlock.generatePlant(b.level, b.world(x, y, z),
                net.minecraft.util.RandomSource.create((long) (b.noise(x, 137 + salz, z) * 1.0e9)), 3);
    }

    /**
     * Ein alter, knorriger Laubbaum auf dem Platz bei y = {@code base}: ein krummer Stamm mit Wurzelanlauf, fünf Äste, an ihren Enden
     * Laubwolken; darunter hängen Bärte aus {@code bart} (oder nichts).
     */
    static void altbaum(VillageBuilder b, int x, int base, int z, int hoch, double krone, Stoff holz, Stoff laub, @Nullable Block bart, int salz) {
        riesenbaum(b, x, base, z, hoch, 1.35, krone, holz, laub, bart, salz);
    }

    /** Wie {@link #altbaum}, mit einem Stamm vom Halbmesser {@code r}; Wurzeln und Äste wachsen mit. */
    static void riesenbaum(VillageBuilder b, int x, int base, int z, int hoch, double r, double krone, Stoff holz, Stoff laub, @Nullable Block bart, int salz) {
        double kx = (b.noise(salz, 1, 91) - 0.5) * 2.6;
        double kz = (b.noise(salz, 2, 91) - 0.5) * 2.6;
        double dick = Math.max(0.6, r * 0.45);
        fuss(b, x, base - 1, z, 8, holz);
        ast(b, x, base - 1, z, x + kx * 0.4, base + hoch * 0.5, z + kz * 0.4, r, r * 0.7, holz);
        ast(b, x + kx * 0.4, base + hoch * 0.5, z + kz * 0.4, x + kx, base + hoch, z + kz, r * 0.7, dick, holz);
        for (int i = 0; i < 5; i++) {
            double a = i * Math.PI * 2 / 5 + b.noise(salz, i, 92) * 0.8;
            ast(b, x, base + r * 0.45, z, x + Math.cos(a) * (r + 0.95), base - 1.0, z + Math.sin(a) * (r + 0.95), dick, 0.5, holz);
            double t = 0.5 + i * 0.11;
            double lang = krone * (0.95 - 0.08 * i);
            double ex = x + kx * t + Math.cos(a + 0.6) * lang;
            double ez = z + kz * t + Math.sin(a + 0.6) * lang;
            double ey = base + hoch * t + 1.6 + b.noise(salz, i, 93);
            ast(b, x + kx * t, base + hoch * t, z + kz * t, ex, ey, ez, dick, 0.5, holz);
            laubwolke(b, ex, ey + 0.8, ez, krone * 0.68, krone * 0.46, laub, bart, 0.1f);
        }
        laubwolke(b, x + kx, base + hoch + 1.0, z + kz, krone * 0.85, krone * 0.55, laub, bart, 0.06f);
    }

    /** Ein liegender, bemooster Stamm auf dem Boden. */
    static void stamm(VillageBuilder b, int x, int z, Direction entlang, int lang, BlockState log) {
        BlockState liegend = log.hasProperty(RotatedPillarBlock.AXIS) ? log.setValue(RotatedPillarBlock.AXIS, entlang.getAxis()) : log;
        for (int k = 0; k < lang; k++) {
            int px = x + entlang.getStepX() * k;
            int pz = z + entlang.getStepZ() * k;
            int y = Kit.groundAt(b, px, pz, 6);
            if (y == Integer.MIN_VALUE) {
                continue;
            }
            b.set(px, y, pz, liegend);
            if (b.chance(px, 53, pz, 0.45f)) {
                Kit.plant(b, px, y + 1, pz, Kit.s(Blocks.MOSS_CARPET));
            }
        }
    }
}
