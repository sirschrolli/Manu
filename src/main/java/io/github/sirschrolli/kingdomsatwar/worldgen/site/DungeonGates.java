package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.registry.ClockTower;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Die Wahrzeichen über den Schlünden ({@link DungeonSite}, seit 1.0 Beta 17): Vorher war jeder Eingang dasselbe kleine Tor in anderen Steinen.
 * Jetzt erkennt man schon von weitem, was dahinter wartet:
 *
 * <ul>
 *   <li>Gruft: ein riesiger steinerner Schädel, dessen Maul der Schlund ist, in den Augenhöhlen Seelenfeuer;</li>
 *   <li>Sandgrab: eine Felsfront mit Hohlkehle und Sonnenscheibe, davor zwei sitzende Kolosse;</li>
 *   <li>Eis: eine Krone aus Eiszacken über einem gefrorenen Wasserfall;</li>
 *   <li>Schmiede: zwei Feuertürme, auf der Mauer dazwischen ein gewaltiger Amboss mit glühendem Eisen;</li>
 *   <li>Fluten: eine aufgeklappte Riesenmuschel aus Prismarin, davor zwei Dreizacke;</li>
 *   <li>Nest: eine Spinne, groß wie ein Haus, die über dem Eingang hockt und ihre Beine auf den Weg stellt;</li>
 *   <li>Pilzhöhle: ein Riesenpilz, der aus dem Hügel wächst und das Tor mit seinem Hut beschirmt;</li>
 *   <li>Uhrwerk: ein Uhrturm mit Zifferblatt und Kupferdach zwischen den beiden Zahnrädern.</li>
 * </ul>
 *
 * <p>Koordinaten wie {@link DungeonSite}: der Schlund bei x −1..1, y 0..4, z = 0, Blick nach Süden (+z). Der Weg davor (|x| ≤ 1, z 1..3) und
 * der Platz des Dungeon-Meisters (3, 0, 3) bleiben frei.
 */
final class DungeonGates {
    private DungeonGates() {}

    static void build(VillageBuilder b, DungeonTheme theme, int[][] hill) {
        switch (theme) {
            case CRYPT -> skull(b, hill);
            case TOMB -> tomb(b, hill);
            case ICE -> crown(b, hill);
            case FORGE -> forge(b, hill);
            case SUNKEN -> shell(b, hill);
            case NEST -> spider(b);
            case FUNGAL -> mushroom(b, hill);
            case CLOCKWORK -> clock(b, hill);
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Relief aus Zeichen: die erste Zeile liegt bei y = {@code oben}, das erste Zeichen bei x = {@code x0}; „.“ lässt aus, Leerzeichen ist Luft. */
    private static void relief(VillageBuilder b, int x0, int oben, int z, String[] zeilen, Map<Character, Zier.Stoff> stoffe) {
        for (int r = 0; r < zeilen.length; r++) {
            for (int i = 0; i < zeilen[r].length(); i++) {
                char c = zeilen[r].charAt(i);
                if (c == '.') {
                    continue;
                }
                if (c == ' ') {
                    b.set(x0 + i, oben - r, z, Blocks.AIR);
                } else {
                    Zier.set(b, x0 + i, oben - r, z, stoffe.get(c));
                }
            }
        }
    }

    /** Hinterfüttern: die Säule (x, z) vom Hügel bis zur Höhe {@code oben} voll machen (nichts schwebt über dem Hang). */
    private static void backing(VillageBuilder b, int[][] hill, int x, int z, int oben, Zier.Stoff stoff) {
        for (int y = Math.max(0, DungeonSite.height(hill, x, z)); y <= oben; y++) {
            Zier.set(b, x, y, z, stoff);
        }
    }

    // =====================================================================================
    // Gruft: der Schädel
    // =====================================================================================

    private static void skull(VillageBuilder b, int[][] hill) {
        Zier.Stoff bone = (bb, x, y, z) -> {
            if (y >= 11 && Zier.fleck(bb, x, y, z, 2.6, 52) < 0.34f) {
                return Kit.s(Blocks.MOSSY_COBBLESTONE);
            }
            float f = Zier.fleck(bb, x, y, z, 2.4, 51);
            return Kit.s(f < 0.2f ? Blocks.DIORITE : f < 0.34f ? Blocks.ANDESITE : f < 0.42f ? Blocks.POLISHED_DIORITE : Blocks.CALCITE);
        };
        Zier.Stoff black = Zier.rein(Blocks.CONCRETE.pick(DyeColor.BLACK));
        // hinter dem Gesicht wölbt sich der Schädel in den Hügel
        int[] top = {13, 13, 13, 13, 12, 12, 11, 9};
        for (int x = -7; x <= 7; x++) {
            int t = top[Math.abs(x)];
            for (int z = -1; z >= -6; z--) {
                int oben = z >= -2 ? t : t - (z + 2) * (z + 2) / 2 - (Math.abs(x) >= 5 ? 1 : 0);
                backing(b, hill, x, z, oben, bone);
            }
        }
        relief(b, -7, 13, 0, new String[] {
                "....#######....",
                "..###########..",
                ".#############.",
                ".#############.",
                "###   ###   ###",
                "##    ###    ##",
                "##    # #    ##",
                ".##  #   #  ##.",
                "..###TTTTT###..",
                "..####...####..",
                "..####...####..",
                "...###...###...",
                "...###...###...",
                "..####...####.."}, Map.of('#', bone, 'T', Zier.rein(Blocks.BONE_BLOCK)));
        // die Höhlen: hinten schwarz, darin glüht es; unten im Augenwinkel Seelenfeuer
        for (int s = -1; s <= 1; s += 2) {
            for (int ax = 2; ax <= 5; ax++) {
                for (int y = 6; y <= 9; y++) {
                    Zier.set(b, s * ax, y, -1, black);
                }
            }
            b.set(s * 3, 8, -1, Blocks.SEA_LANTERN);
            b.set(s * 4, 8, -1, Blocks.SEA_LANTERN);
            b.set(s * 3, 6, 0, Blocks.SOUL_CAMPFIRE);
            // Brauenwulst und Jochbein
            for (int ax = 1; ax <= 6; ax++) {
                b.set(s * ax, ax <= 1 || ax == 6 ? 9 : 10, 1, VillageBuilder.stairs(Blocks.DIORITE_STAIRS, Direction.NORTH, Half.TOP));
            }
            b.set(s * 5, 5, 1, VillageBuilder.stairs(Blocks.DIORITE_STAIRS, Direction.NORTH, Half.BOTTOM));
            b.set(s * 4, 5, 1, VillageBuilder.stairs(Blocks.DIORITE_STAIRS, Direction.NORTH, Half.TOP));
            b.set(s * 6, 6, 1, VillageBuilder.stairs(Blocks.DIORITE_STAIRS, Direction.NORTH, Half.TOP));
        }
        for (int y = 6; y <= 7; y++) {
            for (int x = -1; x <= 1; x++) {
                Zier.set(b, x, y, -1, black);
            }
        }
        // die obere Zahnreihe steht vor, zu beiden Seiten des Schlunds hängen Reißzähne
        for (int x = -2; x <= 2; x++) {
            b.set(x, 5, 1, VillageBuilder.stairs(Blocks.SMOOTH_QUARTZ_STAIRS, Direction.NORTH, Half.TOP));
        }
        for (int x : new int[] {-2, 2}) {
            b.set(x, 4, 1, VillageBuilder.stairs(Blocks.SMOOTH_QUARTZ_STAIRS, Direction.NORTH, Half.TOP));
        }
        Zier.efeu(b, -8, 1, 0, 8, 12, 2, 0.16f, 53);
    }

    // =====================================================================================
    // Sandgrab: Felsfront mit Kolossen
    // =====================================================================================

    private static void tomb(VillageBuilder b, int[][] hill) {
        Zier.Stoff stein = Altreich.mauer(55);
        for (int y = 0; y <= 10; y++) {
            int half = y < 4 ? 8 : y < 8 ? 7 : 6;
            for (int x = -half; x <= half; x++) {
                boolean portal = Math.abs(x) <= 2 && y <= 5;
                BlockState s = y == 9 ? Altreich.band(b, x + 12, x, y, 0, 0.1f) : y == 10 ? Altreich.GLATT
                        : y == 0 ? Math.floorMod(x, 2) == 0 ? Altreich.SCHRIFT : Altreich.GESCHNITTEN : stein.at(b, x, y, 0);
                if (!portal) {
                    b.set(x, y, 0, s);
                }
            }
        }
        for (int x = -8; x <= 8; x++) {
            backing(b, hill, x, -1, Math.abs(x) <= 6 ? 10 : Math.abs(x) == 7 ? 7 : 3, stein);
        }
        for (int x = -7; x <= 7; x++) {
            int ax = Math.abs(x);
            if (ax <= 6) {
                b.set(x, 10, 1, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.NORTH, Half.TOP));
                b.set(x, 11, 0, VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            Direction in = s < 0 ? Direction.EAST : Direction.WEST;
            b.set(s * 8, 4, 0, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, in, Half.BOTTOM));
            b.set(s * 7, 8, 0, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, in, Half.BOTTOM));
        }
        // die geflügelte Sonne über dem Schlund
        for (int x = -4; x <= 4; x++) {
            for (int dy = -1; dy <= 1; dy++) {
                BlockState bild = Altreich.sonne(x, dy, Kit.s(Blocks.GOLD_BLOCK));
                if (bild != null) {
                    b.set(x, 7 + dy, 0, bild);
                }
            }
        }
        // der Türrahmen: Schriftsteine, darüber der blaue Sturz
        for (int s = -1; s <= 1; s += 2) {
            for (int y = 0; y <= 4; y++) {
                b.set(s * 2, y, 0, y % 2 == 0 ? Altreich.SCHRIFT : Altreich.TUERKIS);
            }
            b.set(s * 3, 5, 1, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.NORTH, Half.TOP));
            colossus(b, s * 6, stein);
        }
        for (int x = -2; x <= 2; x++) {
            b.set(x, 5, 0, Altreich.TUERKIS);
            b.set(x, 5, 1, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.NORTH, Half.TOP));
        }
    }

    /** Ein sitzender Koloss vor der Wand (drei breit, von z = 1 bis 3): Sockel, Beine, Schoß, Brust mit Halskragen, Kopf mit Kopftuch und Krone. */
    private static void colossus(VillageBuilder b, int cx, Zier.Stoff stein) {
        for (int x = cx - 1; x <= cx + 1; x++) {
            boolean mitte = x == cx;
            for (int z = 1; z <= 3; z++) {
                Zier.fuss(b, x, -1, z, 8, stein);
                b.set(x, 0, z, z == 3 && mitte ? Altreich.SCHRIFT : Altreich.GESCHNITTEN);
            }
            // der Thron und die Beine (zwischen ihnen eine Fuge)
            for (int y = 1; y <= 3; y++) {
                Zier.set(b, x, y, 1, stein);
                if (!mitte) {
                    b.set(x, y, 2, y == 3 ? Altreich.GLATT : Altreich.GESCHNITTEN);
                }
            }
            if (mitte) {
                b.set(x, 1, 2, Altreich.ROT);
                b.set(x, 2, 2, Altreich.TUERKIS);
                b.set(x, 3, 2, Altreich.GLATT);
            } else {
                b.set(x, 1, 3, VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
            }
            b.set(x, 4, 2, VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
            b.set(x, 4, 1, mitte ? Altreich.OCKER : Altreich.GLATT);
            b.set(x, 5, 1, Altreich.GLATT);
            // Halskragen, Gesicht zwischen den Streifen des Kopftuchs, Krone
            b.set(x, 6, 1, mitte ? Altreich.GELB : Altreich.TUERKIS);
            b.set(x, 7, 1, mitte ? Altreich.GLATT : Altreich.GELB);
            b.set(x, 8, 1, mitte ? Altreich.SCHRIFT : Kit.s(Blocks.LAPIS_BLOCK));
        }
        b.set(cx, 7, 2, VillageBuilder.stairs(Blocks.CONCRETE_STAIRS.pick(DyeColor.CYAN), Direction.NORTH, Half.TOP));
        b.set(cx - 1, 9, 1, VillageBuilder.stairs(Blocks.CONCRETE_STAIRS.pick(DyeColor.CYAN), Direction.EAST, Half.BOTTOM));
        b.set(cx + 1, 9, 1, VillageBuilder.stairs(Blocks.CONCRETE_STAIRS.pick(DyeColor.CYAN), Direction.WEST, Half.BOTTOM));
        b.set(cx, 9, 1, Altreich.GELB);
        b.set(cx, 10, 1, Altreich.GLATT);
        b.set(cx, 11, 1, VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
    }

    // =====================================================================================
    // Eis: die Krone
    // =====================================================================================

    private static void crown(VillageBuilder b, int[][] hill) {
        Zier.Stoff eis = Zier.mischung(57, Blocks.PACKED_ICE, Zier.teil(Blocks.BLUE_ICE, 0.4f), Zier.teil(ModBlocks.RIME_STONE.base().get(), 0.1f));
        // der gefrorene Wasserfall hinter dem Tor
        for (int z = -2; z >= -10; z--) {
            for (int x = -4; x <= 4; x++) {
                int h = DungeonSite.height(hill, x, z);
                if (h > 0 && Math.abs(x) + (b.noise(x, 57, z) - 0.5) * 2.0 < 3.2) {
                    b.set(x, h - 1, z, Math.abs(x) % 2 == 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE);
                }
            }
        }
        // die Zacken: in der Mitte am höchsten, nach außen kürzer und schräger
        spike(b, hill, 0, -4, 18, 2.1, 0.0, eis);
        for (int s = -1; s <= 1; s += 2) {
            spike(b, hill, s * 4, -2, 14, 1.8, s * 0.12, eis);
            spike(b, hill, s * 7, -1, 10, 1.6, s * 0.24, eis);
            spike(b, hill, s * 10, 0, 6, 1.3, s * 0.34, eis);
            spike(b, hill, s * 5, 1, 6, 1.2, s * 0.1, eis);
            spike(b, hill, s * 5, -6, 11, 1.5, s * 0.2, eis);
        }
        for (int x = -3; x <= 3; x++) {
            int top = 9 - Math.abs(x);
            for (int y = 6; y <= top; y++) {
                Zier.set(b, x, y, 0, eis);
            }
            backing(b, hill, x, -1, top, eis);
            // Zapfen am Sturz (vor dem Schlund bleibt der Weg frei)
            if (Math.abs(x) <= 2) {
                b.set(x, 5, 1, x % 2 == 0 ? Kit.s(Blocks.BLUE_ICE) : Kit.s(Blocks.PACKED_ICE));
                b.set(x, 4, 1, ModBlocks.ICICLE.get());
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            for (int y = 0; y <= 4; y++) {
                b.set(s * 2, y, 0, Blocks.BLUE_ICE);
            }
        }
        b.set(0, 7, 0, Blocks.SEA_LANTERN);
        b.set(0, 7, 1, Blocks.ICE);
    }

    /**
     * Ein Eiskristall: {@code r} stark, erst im oberen Drittel spitz zulaufend, um {@code neigung} je Block nach außen geneigt. Wo die Mitte
     * um eine Säule weiterrückt, bleibt die alte Säule noch einen Block stehen – so hängt jeder Kristall in sich zusammen.
     */
    private static void spike(VillageBuilder b, int[][] hill, int cx, int cz, int hoch, double r, double neigung, Zier.Stoff stoff) {
        for (int y = -1; y <= hoch; y++) {
            double rad = r * Math.min(1.0, (hoch + 1.0 - y) / (hoch * 0.45));
            double mx = cx + neigung * Math.max(0, y);
            double vorher = cx + neigung * Math.max(0, y - 1);
            for (int x = (int) Math.floor(mx - 3); x <= Math.ceil(mx + 3); x++) {
                for (int z = cz - 3; z <= cz + 3; z++) {
                    double d = Math.sqrt((x - mx) * (x - mx) + (z - cz) * (z - cz));
                    boolean mitte = z == cz && (x == Math.round(mx) || x == Math.round(vorher));
                    if (d > rad && !mitte || Math.abs(x) <= 1 && z >= 0 && y <= 5) {
                        continue;
                    }
                    if (y == -1) {
                        Zier.fuss(b, x, -1, z, 6, stoff);
                    } else if (y >= DungeonSite.height(hill, x, z)) {
                        Zier.set(b, x, y, z, stoff);
                    }
                }
            }
        }
    }

    // =====================================================================================
    // Schmiede: Feuertürme und Amboss
    // =====================================================================================

    private static void forge(VillageBuilder b, int[][] hill) {
        Zier.Stoff stein = Zier.mischung(59, Blocks.POLISHED_BLACKSTONE_BRICKS, Zier.teil(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, 0.22f),
                Zier.teil(Blocks.BLACKSTONE, 0.14f), Zier.teil(Blocks.DEEPSLATE_BRICKS, 0.14f));
        Block treppe = Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS;
        for (int s = -1; s <= 1; s += 2) {
            int cx = s * 7;
            for (int x = cx - 1; x <= cx + 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    boolean ecke = x != cx && z != 0;
                    if (z >= 0) {
                        Zier.fuss(b, x, -1, z, 8, stein);
                    }
                    for (int y = z == -1 ? Math.max(0, DungeonSite.height(hill, x, z)) : 0; y <= 11; y++) {
                        b.set(x, y, z, ecke ? Blocks.POLISHED_BASALT.defaultBlockState() : y == 6 ? Kit.s(Blocks.GILDED_BLACKSTONE) : stein.at(b, x, y, z));
                    }
                    // die Glut hinter Gittern
                    b.set(x, 12, z, x == cx && z == 0 ? Kit.s(Blocks.NETHERRACK) : ecke ? Kit.s(Blocks.POLISHED_BLACKSTONE_BRICK_WALL)
                            : VillageBuilder.stairs(treppe, x < cx ? Direction.EAST : x > cx ? Direction.WEST : z < 0 ? Direction.SOUTH : Direction.NORTH, Half.BOTTOM));
                }
            }
            b.set(cx, 13, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true));
            for (int y = 2; y <= 4; y++) {
                b.set(cx, y, 0, Blocks.SHROOMLIGHT);
                b.set(cx, y, 1, Blocks.IRON_BARS);
            }
            for (int y = 8; y <= 9; y++) {
                b.set(cx, y, 0, Blocks.SHROOMLIGHT);
                b.set(cx, y, 1, Blocks.IRON_BARS);
            }
            // Kragsteine unter dem Turmkranz (nach vorn und außen; hinten liegt der Hang)
            for (int k = -1; k <= 1; k++) {
                b.set(cx + k, 11, 2, VillageBuilder.stairs(treppe, Direction.NORTH, Half.TOP));
            }
            b.set(cx + s * 2, 11, 0, VillageBuilder.stairs(treppe, s < 0 ? Direction.EAST : Direction.WEST, Half.TOP));
            b.set(cx + s * 2, 11, 1, VillageBuilder.stairs(treppe, s < 0 ? Direction.EAST : Direction.WEST, Half.TOP));
            // Ketten vom Turm zum Amboss
            for (int x = 5; x >= 4; x--) {
                b.set(s * x, 11, 0, Blocks.IRON_CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
        }
        // die Mauer zwischen den Türmen mit einem glühenden Spalt
        for (int x = -5; x <= 5; x++) {
            for (int y = 0; y <= 8; y++) {
                if (Math.abs(x) > 2 || y > 5) {
                    b.set(x, y, 0, y == 7 && Math.abs(x) <= 4 ? Kit.s(Blocks.MAGMA_BLOCK) : y == 6 ? Kit.s(Blocks.CHISELED_POLISHED_BLACKSTONE)
                            : stein.at(b, x, y, 0));
                }
            }
            backing(b, hill, x, -1, 8, stein);
            b.set(x, 8, 1, VillageBuilder.stairs(treppe, Direction.NORTH, Half.TOP));
        }
        // der Amboss: Fuß, Hals, Bahn mit Horn; darauf ein Stück glühendes Eisen
        Zier.Stoff eisen = Zier.mischung(60, Blocks.SMOOTH_STONE, Zier.teil(Blocks.POLISHED_ANDESITE, 0.4f));
        relief(b, -4, 12, 0, new String[] {".#######.", "..#####..", "...###...", "..#####.."}, Map.of('#', eisen));
        relief(b, -4, 12, 1, new String[] {".#######.", "...###...", "...###...", "..#####.."}, Map.of('#', eisen));
        for (int z = 0; z <= 1; z++) {
            b.set(-4, 12, z, VillageBuilder.stairs(Blocks.POLISHED_ANDESITE_STAIRS, Direction.EAST, Half.TOP));
            b.set(-3, 11, z, VillageBuilder.stairs(Blocks.POLISHED_ANDESITE_STAIRS, Direction.EAST, Half.TOP));
            b.set(3, 11, z, VillageBuilder.stairs(Blocks.POLISHED_ANDESITE_STAIRS, Direction.WEST, Half.TOP));
        }
        for (int x = -1; x <= 1; x++) {
            b.set(x, 13, 0, x == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.SHROOMLIGHT);
        }
        // Lava rinnt in die Rinnen neben dem Weg: Kessel am Fuß der Mauer
        for (int x : new int[] {-4, 4}) {
            b.set(x, 0, 1, Blocks.LAVA_CAULDRON);
        }
    }

    // =====================================================================================
    // Fluten: die Muschel
    // =====================================================================================

    private static void shell(VillageBuilder b, int[][] hill) {
        double radius = 8.6;
        for (int x = -9; x <= 9; x++) {
            int oben = -1;
            for (int y = 5; y <= 14; y++) {
                double dy = y - 4.4;
                double theta = Math.atan2(x, dy);
                double welle = Math.cos(15.0 * theta);
                double rand = radius * (1.0 - 0.07 * theta * theta) + 0.5 * welle;
                double e = Math.sqrt(x * x + dy * dy) / rand;
                if (Math.abs(theta) > 1.42 || e > 1.0) {
                    continue;
                }
                oben = Math.max(oben, y);
                boolean rippe = welle > -0.2;
                BlockState s = e > 0.9 ? Kit.s(Blocks.SMOOTH_QUARTZ) : e < 0.24 ? Kit.s(Blocks.PEARLESCENT_FROGLIGHT)
                        : Kit.s(rippe ? Blocks.PRISMARINE_BRICKS : Blocks.DARK_PRISMARINE);
                b.set(x, y, 0, s);
                if (rippe && e > 0.24) {
                    // die Rippen treten hervor; an ihren Enden leuchtet es
                    b.set(x, y, 1, e > 0.9 && Math.abs(theta) < 1.3 ? Kit.s(Blocks.SMOOTH_QUARTZ) : Kit.s(Blocks.PRISMARINE_BRICKS));
                }
            }
            if (oben > 0) {
                backing(b, hill, x, -1, oben - 1, Zier.mischung(61, Blocks.PRISMARINE_BRICKS, Zier.teil(Blocks.PRISMARINE, 0.4f)));
            }
        }
        for (int x = -2; x <= 2; x++) {
            b.set(x, 5, 0, x == 0 ? Blocks.SEA_LANTERN : Blocks.DARK_PRISMARINE);
        }
        // zwei Dreizacke auf Sockeln, grün angelaufen
        for (int s = -1; s <= 1; s += 2) {
            int x = s * 6;
            Zier.fuss(b, x, -1, 3, 8, Zier.rein(Blocks.PRISMARINE_BRICKS));
            for (int k = -1; k <= 1; k++) {
                b.set(x + k, 0, 3, k == 0 ? Kit.s(Blocks.DARK_PRISMARINE) : VillageBuilder.stairs(Blocks.DARK_PRISMARINE_STAIRS, k < 0 ? Direction.EAST : Direction.WEST,
                        Half.BOTTOM));
                b.set(x + k, 6, 3, Kit.s(Blocks.CUT_COPPER.waxed().oxidized()));
                for (int y = 7; y <= (k == 0 ? 9 : 8); y++) {
                    b.set(x + k, y, 3, Blocks.LIGHTNING_ROD.waxed().oxidized());
                }
            }
            b.set(x, 0, 4, VillageBuilder.stairs(Blocks.DARK_PRISMARINE_STAIRS, Direction.NORTH, Half.BOTTOM));
            b.set(x, 1, 3, Blocks.SEA_LANTERN);
            for (int y = 2; y <= 5; y++) {
                b.set(x, y, 3, Blocks.CUT_COPPER.waxed().oxidized());
            }
        }
    }

    // =====================================================================================
    // Nest: die Spinne
    // =====================================================================================

    private static void spider(VillageBuilder b) {
        Zier.Stoff pelz = (bb, x, y, z) -> {
            // auf dem Rücken das rote Stundenglas, sonst schwarz mit grauen Haaren
            boolean glas = y >= 12 && Math.abs(z + 5) <= 3 && Math.abs(x) <= Math.max(0, Math.abs(z + 5) - 1);
            if (glas) {
                return Kit.s(Blocks.WOOL.pick(DyeColor.RED));
            }
            return Kit.s(Zier.fleck(bb, x, y, z, 1.8, 63) < 0.22f ? Blocks.WOOL.pick(DyeColor.GRAY) : Blocks.WOOL.pick(DyeColor.BLACK));
        };
        ellipsoid(b, 0, 10.6, -5.0, 4.4, 3.4, 4.6, pelz);
        ellipsoid(b, 0, 9.2, 0.8, 2.8, 2.1, 2.6, Zier.mischung(64, Blocks.CONCRETE.pick(DyeColor.BLACK), Zier.teil(Blocks.WOOL.pick(DyeColor.GRAY), 0.2f)));
        // acht Augen, zwei Giftzähne
        for (int s = -1; s <= 1; s += 2) {
            b.set(s, 10, 3, Blocks.REDSTONE_BLOCK);
            b.set(s, 9, 3, Blocks.REDSTONE_BLOCK);
            b.set(s * 2, 10, 2, Blocks.REDSTONE_BLOCK);
            b.set(s * 2, 9, 3, Blocks.REDSTONE_BLOCK);
            b.set(s, 8, 3, Blocks.CONCRETE.pick(DyeColor.BLACK));
            b.set(s, 7, 3, Blocks.SMOOTH_QUARTZ);
            b.set(s, 6, 3, VillageBuilder.stairs(Blocks.SMOOTH_QUARTZ_STAIRS, Direction.NORTH, Half.TOP));
        }
        // die Beine: vom Leib hinauf zum Knie, dann steil hinab
        Zier.Stoff bein = (bb, x, y, z) -> Kit.s(Math.floorMod(y, 5) == 0 ? Blocks.WOOL.pick(DyeColor.RED) : Blocks.CONCRETE.pick(DyeColor.BLACK));
        double[][] beine = {{2.0, 7.0, 5.0, 9.0, 9.0}, {1.0, 9.0, 2.5, 12.0, 4.0}, {-1.0, 9.5, -2.0, 13.0, -2.0}, {-3.0, 8.0, -8.0, 11.0, -13.0}};
        for (double[] p : beine) {
            for (int s = -1; s <= 1; s += 2) {
                Zier.ast(b, s * 2.0, 9.0, p[0], s * p[1], 14.0, p[2], 0.95, 0.8, bein);
                Zier.ast(b, s * p[1], 14.0, p[2], s * p[3], -1.0, p[4], 0.8, 0.5, bein);
            }
        }
    }

    private static void ellipsoid(VillageBuilder b, double cx, double cy, double cz, double rx, double ry, double rz, Zier.Stoff stoff) {
        for (int x = (int) Math.floor(cx - rx); x <= Math.ceil(cx + rx); x++) {
            for (int y = (int) Math.floor(cy - ry); y <= Math.ceil(cy + ry); y++) {
                for (int z = (int) Math.floor(cz - rz); z <= Math.ceil(cz + rz); z++) {
                    double dx = (x - cx) / rx;
                    double dy = (y - cy) / ry;
                    double dz = (z - cz) / rz;
                    if (dx * dx + dy * dy + dz * dz <= 1.0) {
                        Zier.set(b, x, y, z, stoff);
                    }
                }
            }
        }
    }

    // =====================================================================================
    // Pilzhöhle: der Riesenpilz
    // =====================================================================================

    private static void mushroom(VillageBuilder b, int[][] hill) {
        // der Stiel wächst hinter dem Tor aus dem Hügel, unten dicker
        for (int y = 5; y <= 14; y++) {
            double r = y < 9 ? 2.5 - (y - 5) * 0.12 : 1.9;
            for (int x = -3; x <= 3; x++) {
                for (int z = -7; z <= -1; z++) {
                    if (x * x + (z + 4) * (z + 4) <= r * r + 0.4 && y >= DungeonSite.height(hill, x, z)) {
                        b.set(x, y, z, Blocks.MUSHROOM_STEM);
                    }
                }
            }
        }
        // der Hut: gewölbt, der Rand hängt herab, helle Tupfen; darunter Lamellen und Pilzlicht
        double hut = 9.2;
        int cz = -3;
        for (int x = -10; x <= 10; x++) {
            for (int z = cz - 10; z <= cz + 10; z++) {
                double dx = x;
                double dz = z - cz;
                double d = Math.sqrt(dx * dx + dz * dz) + (b.noise(x, 65, z) - 0.5) * 0.5;
                if (d > hut) {
                    continue;
                }
                int top = 11 + (int) Math.round(5.2 * Math.sqrt(1.0 - d * d / (hut * hut)));
                boolean rand = d > hut - 1.6;
                boolean tupfen = tupfen(x, z - cz);
                BlockState haut = Kit.s(tupfen ? Blocks.WOOL.pick(DyeColor.WHITE) : Blocks.RED_MUSHROOM_BLOCK);
                b.set(x, top, z, haut);
                b.set(x, top - 1, z, haut);
                if (rand) {
                    b.set(x, top - 2, z, Blocks.RED_MUSHROOM_BLOCK);
                } else if (d > 2.4 && d < hut - 2.0) {
                    float n = b.noise(x, 68, z);
                    b.set(x, top - 2, z, n < 0.06f ? Blocks.SHROOMLIGHT : Blocks.MUSHROOM_STEM);
                }
            }
        }
        // rechts und links des Tors kleinere Geschwister als Torwächter
        Zier.riesenpilz(b, -4, 0, 1, 6, 2.3, Direction.WEST, Blocks.RED_MUSHROOM_BLOCK, Blocks.SHROOMLIGHT);
        Zier.riesenpilz(b, 5, 0, 1, 5, 2.3, Direction.EAST, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.SHROOMLIGHT);
    }

    /** Die hellen Tupfen auf dem Hut: feste, rundliche Flecken (2 × 2 bis 4 × 4 Blöcke ohne Ecken) – zufällige sahen von oben wie ein Kreuz aus. */
    private static boolean tupfen(int x, int z) {
        int[][] flecken = {{-1, 0, 4}, {5, 1, 3}, {-5, -3, 3}, {-4, 4, 2}, {2, -6, 3}, {2, 5, 2}, {-7, 1, 2}, {6, -3, 2}, {-2, -5, 2}};
        for (int[] f : flecken) {
            int dx = x - f[0];
            int dz = z - f[1];
            int n = f[2];
            if (dx < 0 || dz < 0 || dx >= n || dz >= n || n == 4 && (dx == 0 || dx == 3) && (dz == 0 || dz == 3)) {
                continue;
            }
            return true;
        }
        return false;
    }

    // =====================================================================================
    // Uhrwerk: der Uhrturm
    // =====================================================================================

    private static void clock(VillageBuilder b, int[][] hill) {
        BlockState bronze = Kit.s(ClockTower.CLOCK_BRONZE.base().get());
        Zier.Stoff stein = Zier.mischung(69, Blocks.STONE_BRICKS, Zier.teil(Blocks.POLISHED_ANDESITE, 0.3f), Zier.teil(Blocks.CRACKED_STONE_BRICKS, 0.12f));
        for (int x = -5; x <= 5; x++) {
            boolean ecke = Math.abs(x) == 5;
            for (int y = 0; y <= 14; y++) {
                if (Math.abs(x) <= 2 && y <= 5) {
                    continue;
                }
                b.set(x, y, 0, ecke || y == 14 || y == 6 ? bronze : stein.at(b, x, y, 0));
            }
            for (int z = -1; z >= -4; z--) {
                backing(b, hill, x, z, 14, ecke && (z == -4 || z == -1) ? Zier.rein(bronze) : stein);
            }
            b.set(x, 14, 1, VillageBuilder.stairs(ClockTower.CLOCK_BRONZE.stairs().get(), Direction.NORTH, Half.TOP));
        }
        // das Zifferblatt: weiß, mit Bronzering, zwölf Strichen und Zeigern auf fünf vor zwölf
        for (int x = -4; x <= 4; x++) {
            for (int y = -4; y <= 4; y++) {
                double d = Math.sqrt(x * x + y * y);
                if (d > 4.2) {
                    continue;
                }
                double a = Math.atan2(y, x) / (Math.PI / 6.0);
                boolean strich = d > 2.4 && Math.abs(a - Math.round(a)) < 0.2;
                b.set(x, 10 + y, 1, d > 3.4 ? bronze : strich ? Kit.s(Blocks.CONCRETE.pick(DyeColor.BLACK)) : Kit.s(Blocks.SMOOTH_QUARTZ));
            }
        }
        b.set(0, 10, 1, ClockTower.CLOCKWORK.get());
        for (int[] z : new int[][] {{0, 11}, {0, 12}, {-1, 12}, {-1, 11}, {1, 11}}) {
            b.set(z[0], z[1], 1, z[0] == 1 ? Blocks.SMOOTH_QUARTZ : Blocks.CONCRETE.pick(DyeColor.BLACK));
        }
        // das Dach aus Kupfer, steil, mit Wetterfahne
        int top = b.spire(-6, -5, 6, 1, 15, Kit.s(ModBlocks.COPPER_ROOF.base().get()), ModBlocks.COPPER_ROOF.stairs().get());
        b.set(0, top + 1, -2, Blocks.LIGHTNING_ROD.waxed().exposed());
        b.set(0, top + 2, -2, Blocks.LIGHTNING_ROD.waxed().exposed());
    }
}
