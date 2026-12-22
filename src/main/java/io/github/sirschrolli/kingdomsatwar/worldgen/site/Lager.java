package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Was zu einem Lager gehört (seit 1.0 Beta 18): Zelte mit niedriger Seitenwand, Firststange und Heringen statt aufgetürmter Wollblöcke,
 * Planwagen mit gewölbter Plane und Kutschbock, Sonnensegel, Holzstapel, Baumstümpfe, Kistenstapel – für Räuber, Köhler, Ausgräber, die
 * verschollene Expedition, die Nachtkarawane und die Gestrandeten.
 */
final class Lager {
    private Lager() {}

    // =====================================================================================
    // Zelte und Segel
    // =====================================================================================

    /**
     * Ein Hauszelt mit First entlang z, hinten ({@code z0}) zu, vorn ({@code z1} &gt; z0) offen: Seitenwände bei cx ± {@code w} (eine Lage), darüber
     * das Dach aus Wollstufen bis zur Firststange, die vorn und hinten herausragt. Der Saum an beiden Enden und jede dritte Bahn haben die
     * Farbe {@code saum}. Drinnen ist in der Mitte zwei hoch Platz. {@code riss}: Anteil der Leinwand, der fehlt.
     */
    static void zelt(VillageBuilder b, int cx, int y, int z0, int z1, int w, DyeColor tuch, DyeColor saum, Kit.Wood holz, float riss) {
        for (int z = z0; z <= z1; z++) {
            boolean ende = z == z0 || z == z1;
            DyeColor farbe = ende || Math.floorMod(z - z0, 3) == 0 ? saum : tuch;
            for (int s = -1; s <= 1; s += 2) {
                Direction innen = s < 0 ? Direction.EAST : Direction.WEST;
                bahn(b, cx + s * w, y, z, Kit.s(Blocks.WOOL.pick(farbe)), riss * 0.4f);
                bahn(b, cx + s * w, y + 1, z, VillageBuilder.stairs(Blocks.WOOL_STAIRS.pick(farbe), innen, Half.BOTTOM), riss);
                for (int k = 1; k < w; k++) {
                    bahn(b, cx + s * (w - k), y + 1 + k, z, VillageBuilder.stairs(Blocks.WOOL_STAIRS.pick(farbe), innen, Half.BOTTOM), riss);
                }
            }
            bahn(b, cx, y + 1 + w, z, VillageBuilder.slab(Blocks.WOOL_SLAB.pick(farbe), SlabType.BOTTOM), riss * 0.6f);
            // hinten schließt eine Wand aus Tuch
            if (z == z0) {
                for (int u = 1 - w; u < w; u++) {
                    for (int h = 0; h <= w - Math.abs(u); h++) {
                        bahn(b, cx + u, y + h, z, Kit.s(Blocks.WOOL.pick(u == 0 ? saum : tuch)), riss);
                    }
                }
            }
        }
        for (int z = z0 - 1; z <= z1 + 1; z++) {
            b.set(cx, y + w, z, stange(holz, Direction.Axis.Z));
        }
        // große Zelte: die Vorderwand bis auf den Eingang zu
        for (int u = 2; u < w; u++) {
            for (int s = -1; s <= 1; s += 2) {
                for (int h = 0; h <= w - u; h++) {
                    bahn(b, cx + s * u, y + h, z1, Kit.s(Blocks.WOOL.pick(tuch)), riss);
                }
            }
        }
        // Heringe für die Leinen
        for (int s = -1; s <= 1; s += 2) {
            for (int z : new int[] {z0, z1}) {
                hering(b, cx + s * (w + 1), y, z, s < 0 ? Direction.EAST : Direction.WEST);
            }
        }
    }

    private static void bahn(VillageBuilder b, int x, int y, int z, BlockState state, float riss) {
        if (riss <= 0.0f || b.noise(x, y + 90, z) >= riss) {
            b.set(x, y, z, state);
        }
    }

    private static BlockState stange(Kit.Wood holz, Direction.Axis achse) {
        BlockState state = holz.stripped().defaultBlockState();
        return state.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)
                ? state.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, achse) : state;
    }

    /** Ein Hering: ein schräger Pflock im Boden (nur, wo dort Platz ist und der Boden fest). */
    static void hering(VillageBuilder b, int x, int y, int z, Direction zum) {
        if (b.get(x, y, z).isAir() && VillageBuilder.isSolidGround(b.get(x, y - 1, z))) {
            b.set(x, y, z, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, zum)
                    .setValue(LeverBlock.POWERED, true));
        }
    }

    /** Ein Sonnensegel von (x0, z0) bis (x1, z1) in Höhe {@code y} auf vier Pfosten; die Bahnen laufen entlang z, der Rand hängt etwas durch. */
    static void segel(VillageBuilder b, int x0, int z0, int x1, int z1, int boden, int y, DyeColor eins, DyeColor zwei, Kit.Wood holz) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rand = z == z0 || z == z1;
                b.set(x, y, z, VillageBuilder.slab(Blocks.WOOL_SLAB.pick(Math.floorMod(x - x0, 2) == 0 ? eins : zwei), rand ? SlabType.BOTTOM : SlabType.TOP));
            }
        }
        for (int x : new int[] {x0, x1}) {
            for (int z : new int[] {z0, z1}) {
                for (int h = boden; h < y; h++) {
                    b.set(x, h, z, holz.fence().defaultBlockState());
                }
            }
        }
    }

    // =====================================================================================
    // Wagen
    // =====================================================================================

    /**
     * Ein Planwagen bei (cx, cz), längs {@code vorn} (dorthin zeigt die Deichsel): Räder, ein Boden mit abgeschrägten Enden, Bordwände, darüber
     * die gewölbte Plane in zwei Farben (Bögen im Wechsel), die vorn und hinten übersteht; vorn der Kutschbock mit Laterne. Die Ladefläche ist
     * bei y = 2 in der Mitte frei (längs −1 bis 1). Fünf lang, drei breit, sechs hoch.
     */
    static void planwagen(VillageBuilder b, int cx, int cz, Direction vorn, DyeColor plane, DyeColor bogen, Kit.Wood holz, Block laterne) {
        Direction seite = vorn.getClockWise();
        for (int u = -2; u <= 2; u++) {
            for (int v = -1; v <= 1; v++) {
                BlockState boden = Math.abs(u) == 2 ? VillageBuilder.stairs(holz.stairs(), u > 0 ? vorn.getOpposite() : vorn, Half.TOP) : holz.planks().defaultBlockState();
                wagen(b, cx, cz, vorn, u, 1, v, boden);
                wagen(b, cx, cz, vorn, u, 0, v, Math.abs(u) == 1 && v == 0 ? holz.fence().defaultBlockState() : Kit.s(Blocks.AIR));
                wagen(b, cx, cz, vorn, u, 2, v, v == 0 ? u == -2 ? holz.slab(SlabType.BOTTOM) : Kit.s(Blocks.AIR)
                        : Math.abs(u) == 2 ? holz.stripped().defaultBlockState() : holz.planks().defaultBlockState());
                // die Plane: Seiten, darüber runde Schultern, oben der First
                DyeColor farbe = Math.floorMod(u, 2) == 0 ? bogen : plane;
                wagen(b, cx, cz, vorn, u, 3, v, v == 0 ? Kit.s(Blocks.AIR) : Kit.s(Blocks.WOOL.pick(farbe)));
                wagen(b, cx, cz, vorn, u, 4, v, v == 0 ? Kit.s(Blocks.AIR) : VillageBuilder.stairs(Blocks.WOOL_STAIRS.pick(farbe), v < 0 ? seite : seite.getOpposite(),
                        Half.BOTTOM));
                if (v == 0) {
                    wagen(b, cx, cz, vorn, u, 5, v, VillageBuilder.slab(Blocks.WOOL_SLAB.pick(farbe), SlabType.BOTTOM));
                }
            }
            if (Math.abs(u) == 1) {
                for (int v = -2; v <= 2; v += 4) {
                    Direction aus = v > 0 ? seite : seite.getOpposite();
                    wagen(b, cx, cz, vorn, u, 0, v, holz.trapdoor().defaultBlockState().setValue(TrapDoorBlock.FACING, aus).setValue(TrapDoorBlock.OPEN, true));
                    // Kotflügel über den Rädern
                    wagen(b, cx, cz, vorn, u, 1, v, holz.trapdoor().defaultBlockState().setValue(TrapDoorBlock.FACING, aus).setValue(TrapDoorBlock.HALF, Half.TOP));
                }
            }
        }
        // hinten ein Tuch mit einem Schlitz
        wagen(b, cx, cz, vorn, -2, 4, 0, Kit.s(Blocks.WOOL.pick(bogen)));
        // der Kutschbock und die Deichsel, daran die Laterne
        for (int v = -1; v <= 1; v++) {
            wagen(b, cx, cz, vorn, 3, 1, v, v == 0 ? VillageBuilder.stairs(holz.stairs(), vorn.getOpposite(), Half.BOTTOM) : holz.slab(SlabType.BOTTOM));
        }
        wagen(b, cx, cz, vorn, 4, 0, 0, holz.fence().defaultBlockState());
        wagen(b, cx, cz, vorn, 5, 0, 0, holz.fence().defaultBlockState());
        wagen(b, cx, cz, vorn, 2, 4, 0, laterne.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** Ein Block des Wagens: längs {@code u}, quer {@code v}. */
    private static void wagen(VillageBuilder b, int cx, int cz, Direction vorn, int u, int y, int v, BlockState state) {
        Direction seite = vorn.getClockWise();
        b.set(cx + vorn.getStepX() * u + seite.getStepX() * v, y, cz + vorn.getStepZ() * u + seite.getStepZ() * v, state);
    }

    /**
     * Ein offener Karren mit zwei Rädern (längs {@code vorn}, drei lang, zwei breit ab (x, z) nach rechts), Bordwänden aus Klappen und Deichsel;
     * geladen wird auf y = {@code y} + 2.
     */
    static void karren(VillageBuilder b, int x, int y, int z, Direction vorn, Kit.Wood holz) {
        Direction seite = vorn.getClockWise();
        for (int u = -1; u <= 1; u++) {
            for (int v = 0; v <= 1; v++) {
                b.set(x + vorn.getStepX() * u + seite.getStepX() * v, y + 1, z + vorn.getStepZ() * u + seite.getStepZ() * v,
                        u == 0 ? holz.planks().defaultBlockState() : VillageBuilder.stairs(holz.stairs(), u > 0 ? vorn.getOpposite() : vorn, Half.TOP));
            }
            for (int v = -1; v <= 2; v += 3) {
                Direction aus = v > 0 ? seite : seite.getOpposite();
                int px = x + vorn.getStepX() * u + seite.getStepX() * v;
                int pz = z + vorn.getStepZ() * u + seite.getStepZ() * v;
                b.set(px, y + (u == 0 ? 0 : 1), pz, holz.trapdoor().defaultBlockState().setValue(TrapDoorBlock.FACING, aus).setValue(TrapDoorBlock.OPEN, true));
            }
        }
        for (int u = 2; u <= 3; u++) {
            b.set(x + vorn.getStepX() * u, y + (u == 2 ? 1 : 0), z + vorn.getStepZ() * u, holz.fence().defaultBlockState());
        }
    }

    // =====================================================================================
    // Kleines
    // =====================================================================================

    /** Ein Stapel Scheite (Stämme quer zu {@code entlang}), unten breiter, unter einem schmalen Schutzdach. */
    static void holzstoss(VillageBuilder b, int x, int y, int z, Direction entlang, int lang, Kit.Wood holz, boolean dach) {
        Direction quer = entlang.getClockWise();
        BlockState scheit = holz.log(quer.getAxis());
        for (int u = 0; u < lang; u++) {
            for (int h = 0; h <= 1; h++) {
                for (int v = 0; v <= 1; v++) {
                    if (h == 1 && (u == lang - 1 && v == 1)) {
                        continue;
                    }
                    b.set(x + entlang.getStepX() * u + quer.getStepX() * v, y + h, z + entlang.getStepZ() * u + quer.getStepZ() * v, scheit);
                }
            }
            if (dach) {
                b.set(x + entlang.getStepX() * u - quer.getStepX(), y + 3, z + entlang.getStepZ() * u - quer.getStepZ(),
                        VillageBuilder.stairs(holz.stairs(), quer, Half.BOTTOM));
                b.set(x + entlang.getStepX() * u, y + 3, z + entlang.getStepZ() * u, holz.planks().defaultBlockState());
                b.set(x + entlang.getStepX() * u + quer.getStepX(), y + 3, z + entlang.getStepZ() * u + quer.getStepZ(),
                        VillageBuilder.stairs(holz.stairs(), quer.getOpposite(), Half.BOTTOM));
            }
        }
        if (dach) {
            for (int u = -1; u <= lang; u += lang + 1) {
                for (int h = 0; h <= 2; h++) {
                    b.set(x + entlang.getStepX() * u, y + h, z + entlang.getStepZ() * u, holz.fence().defaultBlockState());
                }
                b.set(x + entlang.getStepX() * u, y + 3, z + entlang.getStepZ() * u, holz.slab(SlabType.BOTTOM));
            }
        }
    }

    /** Ein Baumstumpf auf dem gewachsenen Boden; in jedem dritten steckt noch die Axt. */
    static void stumpf(VillageBuilder b, int x, int z, Kit.Wood holz) {
        int y = Kit.groundAt(b, x, z, 6);
        if (y == Integer.MIN_VALUE || !b.get(x, y, z).canBeReplaced()) {
            return;
        }
        b.set(x, y, z, holz.logY());
        if (b.noise(x, 97, z) < 0.35f) {
            b.set(x, y + 1, z, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
                    .setValue(LeverBlock.FACING, Direction.from2DDataValue((int) (b.noise(x, 98, z) * 4))));
        }
    }

    /** Bänke aus Stämmen rings um eine Feuerstelle: {@code r} Blöcke entfernt, je drei lang; {@code offen} bleibt frei. */
    static void baenke(VillageBuilder b, int cx, int y, int cz, int r, Kit.Wood holz, Direction offen) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (d == offen) {
                continue;
            }
            Direction quer = d.getClockWise();
            for (int k = -1; k <= 1; k++) {
                b.set(cx + d.getStepX() * r + quer.getStepX() * k, y, cz + d.getStepZ() * r + quer.getStepZ() * k, holz.log(quer.getAxis()));
            }
        }
    }

    /** Ein Steinkreis um ein Feuer: im Boden Bruchstein, darauf an den Ecken einzelne Steine. */
    static void steinkreis(VillageBuilder b, int cx, int y, int cz, Zier.Stoff stein, Block platte) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Zier.set(b, cx + dx, y - 1, cz + dz, stein);
                if (dx * dz != 0) {
                    b.set(cx + dx, y, cz + dz, VillageBuilder.slab(platte, SlabType.BOTTOM));
                }
            }
        }
    }

    /** Ein Dreibein über dem Feuer: ein Balken auf zwei Pfosten, daran an der Kette der Kessel ({@code kessel}) – oder nichts. */
    static void kochstelle(VillageBuilder b, int cx, int y, int cz, Direction quer, Kit.Wood holz, BlockState kessel) {
        for (int s = -2; s <= 2; s += 4) {
            for (int h = 0; h <= 2; h++) {
                b.set(cx + quer.getStepX() * s, y + h, cz + quer.getStepZ() * s, holz.fence().defaultBlockState());
            }
        }
        for (int k = -2; k <= 2; k++) {
            b.set(cx + quer.getStepX() * k, y + 3, cz + quer.getStepZ() * k, stange(holz, quer.getAxis()));
        }
        b.set(cx, y + 2, cz, kessel);
    }
}
