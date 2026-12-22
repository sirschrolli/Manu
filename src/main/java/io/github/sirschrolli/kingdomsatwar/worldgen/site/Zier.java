package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
        return verlauf(mischung(salz, Blocks.STONE_BRICKS, teil(Blocks.MOSSY_STONE_BRICKS, 0.38f), teil(Blocks.MOSSY_COBBLESTONE, 0.14f),
                teil(Blocks.CRACKED_STONE_BRICKS, 0.12f)), mischung(salz + 1, Blocks.STONE_BRICKS, teil(Blocks.CRACKED_STONE_BRICKS, 0.16f),
                teil(Blocks.MOSSY_STONE_BRICKS, 0.1f), teil(Blocks.ANDESITE, 0.08f)), 0, 6);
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
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.NYLIUM) || state.is(Blocks.GRAVEL) || state.is(Blocks.NETHERRACK)
                || state.is(Blocks.END_STONE) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.SNOW_BLOCK);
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
                if (y == Integer.MIN_VALUE || !b.get(x, y, z).isAir() || !b.get(x, y - 1, z).is(BlockTags.DIRT) && !b.get(x, y - 1, z).is(BlockTags.SAND)) {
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
        for (int y = 0; y < hoch; y++) {
            b.set(x, base + y, z, log.defaultBlockState());
        }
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
