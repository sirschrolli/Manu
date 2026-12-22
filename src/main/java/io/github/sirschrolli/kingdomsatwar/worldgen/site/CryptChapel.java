package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Was von der Gruft über der Erde zu sehen ist (seit 1.0 Beta 18 neu): eine kleine gotische Totenkapelle über der Wendeltreppe – Strebepfeiler
 * aus Tiefenschiefer, schmale Fenster, ein steiles Schieferdach mit steinerner Kante, im Giebel drei violett leuchtende Fenster, davor ein
 * Vordach auf Säulen mit einem Schädel über der Tür. Ringsum ein verwilderter Friedhof mit eingefallenem Gitterzaun, Tor, Weg, Grabsteinen,
 * einem offenen Grab und kahlen Bäumen.
 *
 * <p>Eigene Koordinaten wie die Gruft, aber y = 0 ist der erste freie Block über dem Boden der Kapelle ({@link Crypt#SHAFT_Z}: Mitte der Treppe).
 */
final class CryptChapel {
    /** Der Hof: von x −9 bis 9 und z 13 bis 29, das Tor im Süden. */
    private static final int YARD_X = 9;
    private static final int YARD_Z0 = 13;
    private static final int YARD_Z1 = 29;
    /** Die Gräber (x, z): der Grabstein, davor nach Süden der Hügel. */
    private static final int[][] GRAVES = {{-7, 15}, {-6, 19}, {-7, 23}, {-4, 26}, {6, 15}, {7, 19}, {5, 26}, {7, 23}};
    /** Das offene Grab: hier ist jemand herausgeklettert. */
    private static final int OPEN = 7;

    private CryptChapel() {}

    static void build(VillageBuilder b, int surface) {
        new Chapel(b, surface).build();
    }

    private static final class Chapel {
        private final VillageBuilder crypt;
        private final VillageBuilder b;
        private final int surface;
        private final Zier.Stoff wand = Zier.altstein(61, 5);
        private final Zier.Stoff dunkel = Zier.dunkelstein(63);

        Chapel(VillageBuilder crypt, int surface) {
            this.crypt = crypt;
            this.surface = surface;
            this.b = crypt.shifted(0, surface + 1, 0);
        }

        void build() {
            this.clear();
            this.yard();
            this.walls();
            this.roof();
            this.porch();
            this.inside();
        }

        /** Bäume und Gestrüpp auf dem Friedhof weg (der Wald ist vorher gewachsen). */
        void clear() {
            for (int x = -YARD_X; x <= YARD_X; x++) {
                for (int z = YARD_Z0; z <= YARD_Z1; z++) {
                    if (!this.b.here(x, 0, z)) {
                        continue;
                    }
                    for (int y = -4; y <= 20; y++) {
                        BlockState old = this.b.get(x, y, z);
                        if (old.is(BlockTags.LOGS) || old.is(BlockTags.LEAVES) || !old.isAir() && old.canBeReplaced() && old.getFluidState().isEmpty()) {
                            this.b.set(x, y, z, Blocks.AIR);
                        }
                    }
                }
            }
        }

        /** Fundament, Boden (mit dem Treppenloch), Mauern mit Sockel, Strebepfeilern, Fenstern und Gesims. */
        void walls() {
            int c = Crypt.SHAFT_Z;
            int z0 = c - 3;
            int z1 = c + 3;
            for (int x = -3; x <= 3; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean shaft = Math.abs(x) <= 2 && Math.abs(z - c) <= 2;
                    if (!shaft) {
                        Zier.fuss(this.b, x, -2, z, Math.min(11, this.surface - 6), this.dunkel);
                    }
                    if (!(Math.abs(x) <= 1 && Math.abs(z - c) <= 1)) {
                        Zier.set(this.b, x, -1, z, shaft ? Zier.rein(Blocks.POLISHED_DEEPSLATE) : this.dunkel);
                    }
                    boolean edge = Math.abs(x) == 3 || z == z0 || z == z1;
                    for (int y = 0; y <= 4; y++) {
                        if (edge) {
                            Zier.set(this.b, x, y, z, this.wand);
                        } else {
                            this.b.set(x, y, z, Blocks.AIR);
                        }
                    }
                    Zier.set(this.b, x, 5, z, edge ? this.wand : Zier.rein(Blocks.DEEPSLATE_TILES));
                }
            }
            Zier.sockel(this.b, -3, z0, 3, z1, 0, Blocks.DEEPSLATE_BRICK_STAIRS, this.dunkel, (x, z) -> Math.abs(x) <= 2 && z > z1);
            Zier.gesims(this.b, -3, z0, 3, z1, 5, Blocks.DEEPSLATE_BRICK_STAIRS);
            // Strebepfeiler: an den Ecken nach beiden Seiten, an den Längswänden einer in der Mitte
            for (int s = -1; s <= 1; s += 2) {
                Direction side = s < 0 ? Direction.WEST : Direction.EAST;
                for (int z : new int[] {z0, c, z1}) {
                    Zier.strebe(this.b, s * 3, z, side, 0, 4, this.dunkel, Blocks.DEEPSLATE_BRICK_STAIRS);
                }
                Zier.strebe(this.b, s * 3, z0, Direction.NORTH, 0, 4, this.dunkel, Blocks.DEEPSLATE_BRICK_STAIRS);
                Zier.strebe(this.b, s * 3, z1, Direction.SOUTH, 0, 4, this.dunkel, Blocks.DEEPSLATE_BRICK_STAIRS);
                // hohe schmale Fenster zwischen den Pfeilern
                for (int z : new int[] {c - 1, c + 1}) {
                    for (int y = 1; y <= 3; y++) {
                        this.b.set(s * 3, y, z, Blocks.STAINED_GLASS_PANE.pick(DyeColor.PURPLE).defaultBlockState());
                    }
                    this.b.set(s * 4, 4, z, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, side.getOpposite(), Half.TOP));
                }
            }
            // hinten zwei blinde Bögen
            for (int x : new int[] {-1, 1}) {
                for (int y = 1; y <= 3; y++) {
                    this.b.set(x, y, z0, Blocks.STAINED_GLASS_PANE.pick(DyeColor.PURPLE).defaultBlockState());
                }
            }
        }

        /** Das steile Schieferdach mit steinerner Kante; im Giebel drei schmale Fenster, dahinter leuchtet es. */
        void roof() {
            int c = Crypt.SHAFT_Z;
            Block tiles = Kit.mod("dark_slate_shingles", Blocks.DEEPSLATE_TILES);
            Block stairs = Kit.mod("dark_slate_shingle_stairs", Blocks.DEEPSLATE_TILE_STAIRS);
            Block slab = Kit.mod("dark_slate_shingle_slab", Blocks.DEEPSLATE_TILE_SLAB);
            Zier.Dach dach = new Zier.Dach(stairs, slab, tiles, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB, Blocks.DEEPSLATE_TILES, 0.2f,
                    Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICKS);
            int first = Zier.steildach(this.b, true, -3, 3, c - 3, c + 3, 6, dach, 1, this.wand);
            // innen gefüllt: nichts kann sich dort oben verstecken
            for (int i = 1; i <= 3; i++) {
                for (int x = -3 + i; x <= 3 - i; x++) {
                    for (int z = c - 2; z <= c + 2; z++) {
                        for (int y = 6 + 2 * i - 2; y <= 6 + 2 * i - 1; y++) {
                            this.b.set(x, y, z, Blocks.STONE_BRICKS);
                        }
                    }
                }
            }
            // ein First aus Eisengittern, an den Enden Spitzen
            for (int z = c - 3; z <= c + 3; z++) {
                this.b.set(0, first, z, Blocks.DEEPSLATE_TILES);
                this.b.set(0, first + 1, z, Blocks.IRON_BARS.defaultBlockState());
            }
            for (int z : new int[] {c - 4, c + 4}) {
                this.b.set(0, first, z, Blocks.CHISELED_DEEPSLATE);
                this.b.set(0, first + 1, z, Blocks.DEEPSLATE_BRICK_WALL);
                this.b.set(0, first + 2, z, Blocks.DEEPSLATE_BRICK_WALL);
            }
            // die Fenster im vorderen Giebel
            for (int x = -1; x <= 1; x++) {
                for (int y = 8; y <= (x == 0 ? 11 : 9); y++) {
                    this.b.set(x, y, c + 3, Blocks.STAINED_GLASS_PANE.pick(x == 0 ? DyeColor.MAGENTA : DyeColor.PURPLE).defaultBlockState());
                    this.b.set(x, y, c + 2, Blocks.PEARLESCENT_FROGLIGHT);
                }
            }
        }

        /** Das Vordach: zwei Säulen, darauf ein kleiner Giebel; die Tür mit Laibung, darüber der Schädel. */
        void porch() {
            int z1 = Crypt.SHAFT_Z + 3;
            for (int s = -1; s <= 1; s += 2) {
                Zier.fuss(this.b, s * 2, -1, z1 + 2, 8, this.dunkel);
                this.b.set(s * 2, 0, z1 + 2, Blocks.CHISELED_DEEPSLATE);
                this.b.set(s * 2, 1, z1 + 2, Blocks.DEEPSLATE_BRICK_WALL);
                this.b.set(s * 2, 2, z1 + 2, Blocks.DEEPSLATE_BRICK_WALL);
                this.b.set(s * 2, 3, z1 + 2, Blocks.CHISELED_DEEPSLATE);
                this.b.set(s * 2, 3, z1 + 1, VillageBuilder.stairs(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.NORTH, Half.TOP));
                this.b.set(s, 3, z1 + 2, VillageBuilder.stairs(Blocks.DEEPSLATE_BRICK_STAIRS, s < 0 ? Direction.WEST : Direction.EAST, Half.TOP));
                // Laibung der Tür
                for (int y = 0; y <= 1; y++) {
                    this.b.set(s, y, z1, Blocks.POLISHED_DEEPSLATE);
                }
                this.b.set(s, 2, z1, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, s < 0 ? Direction.WEST : Direction.EAST, Half.TOP));
            }
            // Boden und Dach des Vorbaus
            for (int x = -2; x <= 2; x++) {
                for (int z = z1 + 1; z <= z1 + 2; z++) {
                    Zier.fuss(this.b, x, -2, z, 8, this.dunkel);
                    Zier.set(this.b, x, -1, z, this.dunkel);
                    if (Math.abs(x) <= 1) {
                        this.b.air(x, 0, z, x, 2, z);
                    }
                }
            }
            for (int z = z1 + 1; z <= z1 + 3; z++) {
                boolean rand = z == z1 + 3;
                Block st = rand ? Blocks.STONE_BRICK_STAIRS : Kit.mod("dark_slate_shingle_stairs", Blocks.DEEPSLATE_TILE_STAIRS);
                for (int i = 0; i <= 2; i++) {
                    this.b.set(-3 + i, 4 + i, z, VillageBuilder.stairs(st, Direction.EAST, Half.BOTTOM));
                    this.b.set(3 - i, 4 + i, z, VillageBuilder.stairs(st, Direction.WEST, Half.BOTTOM));
                    for (int x = -2 + i; x <= 2 - i && !rand; x++) {
                        Zier.set(this.b, x, 4 + i, z, this.wand);
                    }
                    if (rand && i < 2) {
                        this.b.set(-2 + i, 4 + i, z, VillageBuilder.stairs(st, Direction.WEST, Half.TOP));
                        this.b.set(2 - i, 4 + i, z, VillageBuilder.stairs(st, Direction.EAST, Half.TOP));
                    }
                }
                this.b.set(0, 6, z, rand ? Blocks.STONE_BRICKS : Blocks.DEEPSLATE_TILES);
                this.b.set(0, 7, z, VillageBuilder.slab(rand ? Blocks.STONE_BRICK_SLAB : Blocks.DEEPSLATE_TILE_SLAB, SlabType.BOTTOM));
            }
            this.b.air(0, 0, z1, 0, 1, z1);
            this.b.set(0, 2, z1, Blocks.CHISELED_STONE_BRICKS);
            this.b.set(0, 2, z1 + 1, Blocks.SKELETON_WALL_SKULL.defaultBlockState().setValue(WallSkullBlock.FACING, Direction.SOUTH));
            this.b.set(0, 5, z1 + 3, Blocks.SKELETON_WALL_SKULL.defaultBlockState().setValue(WallSkullBlock.FACING, Direction.SOUTH));
            this.b.hangingLantern(-1, 3, z1 + 1, Blocks.SOUL_LANTERN);
            this.b.hangingLantern(1, 3, z1 + 1, Blocks.SOUL_LANTERN);
        }

        /** Drinnen: Geländer um das Treppenloch (nicht an der Ankunft), eine Seelenlaterne auf dem Mittelpfeiler, Kerzen und Schädel. */
        void inside() {
            int c = Crypt.SHAFT_Z;
            int last = this.surface - 1;
            int[][] spiral = Crypt.SPIRAL;
            for (int k = 0; k < spiral.length; k++) {
                boolean approach = false;
                for (int back = 0; back <= 2; back++) {
                    approach |= Math.floorMod(last - back, spiral.length) == k;
                }
                if (!approach) {
                    this.b.set(spiral[k][0], 0, c + spiral[k][1], Blocks.STONE_BRICK_WALL);
                }
            }
            this.b.set(0, 0, c, Blocks.SOUL_LANTERN);
            this.b.set(-2, 0, c - 2, Blocks.COBWEB);
            this.b.set(-2, 4, c + 2, Blocks.COBWEB);
            this.b.set(2, 4, c - 2, Blocks.COBWEB);
            Kit.candles(this.b, 2, 0, c - 2, Blocks.DYED_CANDLE.pick(DyeColor.BLACK), 3, true);
        }

        // =================================================================================
        // Der Friedhof
        // =================================================================================

        void yard() {
            VillageBuilder hof = this.crypt.shifted(0, this.surface + 1, 21);
            Zier.weg(this.b, 3.2, Zier.mischung(65, Blocks.COBBLED_DEEPSLATE, Zier.teil(Blocks.GRAVEL, 0.3f), Zier.teil(Blocks.MOSSY_COBBLESTONE, 0.2f),
                    Zier.teil(Blocks.COARSE_DIRT, 0.2f)), 0, 23, 0, 30);
            // der Zaun, vorn das Tor zwischen zwei Pfeilern
            Zier.friedhofszaun(this.b, -YARD_X, YARD_Z0, YARD_X, YARD_Z1, Zier.bruchstein(67), Blocks.STONE_BRICK_WALL, 0.24f, 69,
                    (x, z) -> z == YARD_Z1 && Math.abs(x) <= 2);
            for (int s = -1; s <= 1; s += 2) {
                int y = Kit.groundAt(this.b, s * 2, YARD_Z1, 8);
                if (y != Integer.MIN_VALUE) {
                    for (int k = 0; k <= 2; k++) {
                        Zier.set(this.b, s * 2, y + k, YARD_Z1, this.dunkel);
                    }
                    this.b.set(s * 2, y + 3, YARD_Z1, Blocks.DEEPSLATE_BRICK_WALL);
                    this.b.set(s * 2, y + 4, YARD_Z1, Blocks.SOUL_LANTERN);
                }
            }
            for (int i = 0; i < GRAVES.length; i++) {
                this.grave(GRAVES[i][0], GRAVES[i][1], i);
            }
            Zier.totbaum(this.b, -7, 0, 27, 7, Zier.mischung(73, Blocks.DARK_OAK_WOOD, Zier.teil(Blocks.STRIPPED_DARK_OAK_WOOD, 0.2f)), 5);
            Zier.totbaum(this.b, 7, 0, 14, 6, Zier.mischung(73, Blocks.DARK_OAK_WOOD, Zier.teil(Blocks.STRIPPED_DARK_OAK_WOOD, 0.2f)), 9);
            Zier.efeu(this.b, -5, 0, Crypt.SHAFT_Z - 5, 5, 4, Crypt.SHAFT_Z + 3, 0.24f, 75);
            Zier.kraut(hof, 4.5, 12.0, 0.3f, 77, (x, z) -> Math.abs(x) <= 2 && z > 0 || Math.abs(x) >= YARD_X || z >= 8 || z <= -8,
                    Blocks.SHORT_GRASS, Blocks.FERN, Blocks.CLOSED_EYEBLOSSOM, Blocks.DEAD_BUSH, Blocks.SHORT_GRASS);
        }

        /** Der oberste gewachsene Boden in der Säule – oder MIN_VALUE. */
        int ground(int x, int z) {
            int y = Kit.groundAt(this.b, x, z, 7);
            return y == Integer.MIN_VALUE || !Zier.erde(this.b.get(x, y - 1, z)) ? Integer.MIN_VALUE : y;
        }

        /** Ein Grab: der Stein (jeder ein wenig anders), davor zwei Blöcke Erde mit einer Blume, Kerze oder einem Schädel. */
        void grave(int x, int z, int i) {
            int y = this.ground(x, z);
            if (y != Integer.MIN_VALUE) {
                boolean moos = this.b.noise(x, 3, z) < 0.5f;
                switch (i % 4) {
                    case 0 -> {
                        this.b.set(x, y, z, moos ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
                        this.b.set(x, y + 1, z, VillageBuilder.stairs(moos ? Blocks.MOSSY_STONE_BRICK_STAIRS : Blocks.STONE_BRICK_STAIRS, Direction.EAST, Half.BOTTOM));
                    }
                    case 1 -> {
                        this.b.set(x, y, z, Blocks.CHISELED_STONE_BRICKS);
                        this.b.set(x, y + 1, z, VillageBuilder.slab(moos ? Blocks.MOSSY_STONE_BRICK_SLAB : Blocks.STONE_BRICK_SLAB, SlabType.BOTTOM));
                    }
                    case 2 -> {
                        this.b.set(x, y, z, moos ? Blocks.MOSSY_STONE_BRICK_WALL : Blocks.STONE_BRICK_WALL);
                        this.b.set(x, y + 1, z, Blocks.CHISELED_STONE_BRICKS);
                    }
                    default -> this.b.set(x, y, z, VillageBuilder.stairs(Blocks.ANDESITE_STAIRS, Direction.NORTH, Half.BOTTOM));
                }
            }
            for (int k = 1; k <= 2; k++) {
                int g = this.ground(x, z + k);
                if (g == Integer.MIN_VALUE) {
                    continue;
                }
                if (i == OPEN) {
                    // das offene Grab: ein Loch, drinnen ein Schädel
                    this.b.set(x, g - 1, z + k, Blocks.AIR);
                    this.b.set(x, g - 2, z + k, Blocks.COARSE_DIRT);
                    if (k == 2) {
                        this.b.set(x, g - 1, z + k, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 6));
                    }
                    continue;
                }
                this.b.set(x, g - 1, z + k, this.b.noise(x, 5, z + k) < 0.6f ? Blocks.COARSE_DIRT : Blocks.ROOTED_DIRT);
                if (k == 2) {
                    this.b.set(x, g, z + k, switch (i % 5) {
                        case 0 -> Kit.s(Blocks.CLOSED_EYEBLOSSOM);
                        case 1 -> Blocks.DYED_CANDLE.pick(DyeColor.PURPLE).defaultBlockState();
                        case 2 -> VillageBuilder.slab(Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM);
                        case 3 -> Kit.s(Blocks.WHITE_TULIP);
                        default -> Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 11);
                    });
                }
            }
        }
    }
}
