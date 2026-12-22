package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Bausteine der alten Königreiche in der Wüste (seit 1.0 Beta 18): bemalter Sandstein, dessen Farbe der Wind abgetragen hat, Säulen mit
 * Kelchkapitell, Balken mit Schmuckband und Hohlkehle, Sphingen mit gestreiftem Kopftuch, verputzter Lehm – für die Dünenruinen, die
 * Karawanserei und alles, was sonst noch im Sand steht.
 */
final class Altreich {
    static final BlockState TUERKIS = Blocks.CONCRETE.pick(DyeColor.CYAN).defaultBlockState();
    static final BlockState ROT = Blocks.DYED_TERRACOTTA.pick(DyeColor.RED).defaultBlockState();
    static final BlockState OCKER = Blocks.DYED_TERRACOTTA.pick(DyeColor.ORANGE).defaultBlockState();
    static final BlockState GELB = Blocks.DYED_TERRACOTTA.pick(DyeColor.YELLOW).defaultBlockState();
    static final BlockState SCHRIFT = Blocks.CHISELED_SANDSTONE.defaultBlockState();
    static final BlockState GESCHNITTEN = Blocks.CUT_SANDSTONE.defaultBlockState();
    static final BlockState GLATT = Blocks.SMOOTH_SANDSTONE.defaultBlockState();

    private Altreich() {}

    /** Mauerwerk aus Quadern: geschnittener, roher, glatter und behauener Sandstein in Flecken. */
    static Zier.Stoff mauer(int salz) {
        return Zier.mischung(salz, Blocks.CUT_SANDSTONE, Zier.teil(Blocks.SANDSTONE, 0.26f), Zier.teil(Blocks.SMOOTH_SANDSTONE, 0.14f),
                Zier.teil(ModBlocks.HEWN_SANDSTONE.base().get(), 0.18f));
    }

    /** Bodenplatten, ausgetreten. */
    static Zier.Stoff boden(int salz) {
        return Zier.mischung(salz, Blocks.SMOOTH_SANDSTONE, Zier.teil(Blocks.SANDSTONE, 0.22f), Zier.teil(Blocks.CUT_SANDSTONE, 0.16f));
    }

    /** Verputzter Lehm: wo der Putz abfiel, schauen Lehmziegel und Stampflehm heraus. */
    static Zier.Stoff lehm(int salz) {
        return Zier.mischung(salz, ModBlocks.CLAY_PLASTER.base().get(), Zier.teil(Blocks.MUD_BRICKS, 0.24f), Zier.teil(Blocks.PACKED_MUD, 0.16f));
    }

    /** Ein bemaltes Schmuckband (Stelle {@code t} entlang der Wand): Schriftzeichen, rote und türkise Felder; Anteil {@code ab} ist abgewetzt. */
    static BlockState band(VillageBuilder b, int t, int x, int y, int z, float ab) {
        if (Zier.fleck(b, x, y, z, 3.0, 19) < ab) {
            return GESCHNITTEN;
        }
        return switch (Math.floorMod(t, 4)) {
            case 0 -> SCHRIFT;
            case 1 -> ROT;
            case 2 -> TUERKIS;
            default -> OCKER;
        };
    }

    /**
     * Die geflügelte Sonne als Mosaik: Versatz (dx, dy) zur Mitte der Scheibe, neun breit und drei hoch; {@code null} außerhalb. Die Scheibe
     * ist ein volles Quadrat mit goldener Mitte – mit abgesetzten Ecken würde daraus ein Kreuz.
     */
    static @org.jspecify.annotations.Nullable BlockState sonne(int dx, int dy, BlockState mitte) {
        int ax = Math.abs(dx);
        if (ax > 4 || Math.abs(dy) > 1 || dy == -1 && ax > 2) {
            return null;
        }
        if (ax <= 1) {
            return dx == 0 && dy == 0 ? mitte : OCKER;
        }
        return dy == 1 ? ax == 2 ? ROT : TUERKIS : dy == 0 ? ax == 4 ? ROT : TUERKIS : TUERKIS;
    }

    /**
     * Eine Säule: Fuß aus Schriftstein, Schaft, unter dem Kapitell ein farbiger Ring, oben kragt der Kelch vor. {@code hoch} Blöcke in allem; steht sie
     * nicht mehr {@code ganz}, endet der Stumpf mit einer schrägen Bruchkante.
     */
    static void saeule(VillageBuilder b, int x, int y0, int z, int hoch, boolean ganz, BlockState ring) {
        int top = y0 + hoch - 1;
        if (ganz) {
            // das Kapitell ist quadratisch (nur vier Treppen sähen von oben aus wie ein Kreuz)
            Zier.ring(b, x - 1, z - 1, x + 1, z + 1, top, Blocks.SMOOTH_SANDSTONE_STAIRS, Half.TOP, null);
        }
        for (int y = y0; y <= top; y++) {
            b.set(x, y, z, y == y0 ? SCHRIFT : ganz && y == top ? GLATT : ganz && y == top - 1 ? ring : GESCHNITTEN);
        }
        if (!ganz) {
            b.set(x, top + 1, z, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.from2DDataValue((int) (b.noise(x, 57, z) * 4)), Half.BOTTOM));
        }
    }

    /**
     * Ein Balken über zwei Säulen (von (x, y, z) an {@code lang} Blöcke in Richtung {@code entlang}): bemaltes Band, darüber glatte Platten, die nach
     * {@code aus} als Hohlkehle vorkragen.
     */
    static void balken(VillageBuilder b, int x, int y, int z, Direction entlang, int lang, Direction aus) {
        for (int k = 0; k < lang; k++) {
            int px = x + entlang.getStepX() * k;
            int pz = z + entlang.getStepZ() * k;
            b.set(px, y, pz, band(b, k, px, y, pz, 0.2f));
            b.set(px, y + 1, pz, GLATT);
            b.set(px + aus.getStepX(), y + 1, pz + aus.getStepZ(), VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, aus.getOpposite(), Half.TOP));
        }
    }

    /**
     * Eine Sphinx auf ihrem Sockel (drei breit ab {@code x0}, fünf lang ab {@code z0}), Blick nach Norden: vorn die Pranken, das Gesicht unter dem
     * gestreiften Kopftuch, der Leib läuft nach hinten aus.
     */
    static void sphinx(VillageBuilder b, int x0, int z0, Zier.Stoff stein) {
        for (int k = 0; k <= 4; k++) {
            for (int i = 0; i <= 2; i++) {
                Zier.fuss(b, x0 + i, -1, z0 + k, 5, stein);
                b.set(x0 + i, 0, z0 + k, k == 0 && i == 1 ? SCHRIFT : GLATT);
            }
        }
        for (int i = 0; i <= 2; i += 2) {
            b.set(x0 + i, 1, z0, VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
            Direction in = i == 0 ? Direction.EAST : Direction.WEST;
            b.set(x0 + i, 1, z0 + 1, GLATT);
            b.set(x0 + i, 2, z0 + 1, VillageBuilder.stairs(Blocks.CONCRETE_STAIRS.pick(DyeColor.CYAN), in, Half.TOP));
            b.set(x0 + i, 3, z0 + 1, GELB);
            b.set(x0 + i, 3, z0 + 2, VillageBuilder.stairs(Blocks.CONCRETE_STAIRS.pick(DyeColor.CYAN), in, Half.BOTTOM));
            for (int k = 2; k <= 4; k++) {
                Zier.set(b, x0 + i, 1, z0 + k, stein);
                b.set(x0 + i, 2, z0 + k, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, in, Half.BOTTOM));
            }
        }
        for (int k = 1; k <= 4; k++) {
            Zier.set(b, x0 + 1, 1, z0 + k, stein);
        }
        b.set(x0 + 1, 2, z0 + 1, GLATT);
        b.set(x0 + 1, 3, z0 + 1, SCHRIFT);
        b.set(x0 + 1, 4, z0 + 1, VillageBuilder.slab(Blocks.CONCRETE_SLAB.pick(DyeColor.CYAN), SlabType.BOTTOM));
        b.set(x0 + 1, 2, z0 + 2, GLATT);
        b.set(x0 + 1, 3, z0 + 2, GELB);
        b.set(x0 + 1, 2, z0 + 3, GLATT);
        b.set(x0 + 1, 2, z0 + 4, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.NORTH, Half.BOTTOM));
    }

    /** Ein Balkenkopf, der aus der Lehmwand ragt. */
    static void balkenkopf(VillageBuilder b, int x, int y, int z, Direction.Axis achse) {
        b.set(x, y, z, Blocks.STRIPPED_OAK_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, achse));
    }

    /** Trümmer eines Gesimses im Sand: einzelne Quader, Treppen und Platten um (x, z). */
    static void truemmer(VillageBuilder b, int x, int z, int weit, float dicht, int salz) {
        Block[] teile = {Blocks.CUT_SANDSTONE, Blocks.SANDSTONE_STAIRS, Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.CHISELED_SANDSTONE,
                Blocks.SANDSTONE_SLAB};
        for (int dx = -weit; dx <= weit; dx++) {
            for (int dz = -weit; dz <= weit; dz++) {
                if (dx * dx + dz * dz > weit * weit || b.noise(x + dx, 58 + salz, z + dz) >= dicht || !b.get(x + dx, 0, z + dz).isAir()
                        || !b.get(x + dx, -1, z + dz).is(Blocks.SAND)) {
                    continue;
                }
                Block teil = teile[(int) (b.noise(x + dx, 59 + salz, z + dz) * teile.length)];
                BlockState state = teil.defaultBlockState();
                if (state.hasProperty(net.minecraft.world.level.block.StairBlock.FACING)) {
                    state = VillageBuilder.stairs(teil, Direction.from2DDataValue((int) (b.noise(x + dx, 60 + salz, z + dz) * 4)), Half.BOTTOM);
                }
                b.set(x + dx, 0, z + dz, state);
            }
        }
    }
}
