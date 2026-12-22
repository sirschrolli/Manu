package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Das Muschelfeld: Auf dem Meeresgrund liegen riesige, weit geöffnete Muscheln – unten eine Mulde mit gewelltem Rand und buntem Mantelsaum, in
 * ihrer Mitte eine leuchtende Perle, dahinter steht die zweite Schale wie ein gerippter Fächer, innen perlmuttfarben (seit 1.0 Beta 17; vorher
 * waren es rote Klötze). In manchen liegt eine Truhe mit dem, was das Meer hineingespült hat (darunter Schatzkarten); ringsum im Sand (in kalten
 * Meeren im Kies) stecken alte Scherben, die man freipinseln kann. In warmen Meeren wächst ein Korallengarten zwischen den Muscheln, in kalten
 * Seetang.
 *
 * <p>Eigene Koordinaten: Mitte des Felds bei (0, 0, 0), y = 0 ist die Höhe des Meeresgrunds dort.
 */
final class ClamField {
    private ClamField() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        int[] span = terrain.span(x, z, 14, 7);
        // die Schalen ragen zehn Blöcke hoch: sie sollen nicht aus dem Wasser schauen
        if (terrain.waterDepth(x, z) < 13 || span[1] - span[0] > 3) {
            return Optional.empty();
        }
        int ground = terrain.ground(x, z);
        var biome = terrain.biome(x, ground, z);
        boolean warm = biome.is(net.minecraft.world.level.biome.Biomes.WARM_OCEAN) || biome.is(net.minecraft.world.level.biome.Biomes.LUKEWARM_OCEAN)
                || biome.is(net.minecraft.world.level.biome.Biomes.DEEP_LUKEWARM_OCEAN) || !biome.is(BiomeTags.IS_OCEAN);
        BlockPos origin = new BlockPos(x, ground, z);
        BoundingBox box = new BoundingBox(x - 17, ground - 4, z - 17, x + 17, ground + 10, z + 17);
        return Optional.of(new Structure.GenerationStub(origin,
                builder -> builder.addPiece(new SitePiece(SiteKind.CLAM_FIELD, 0, origin, Rotation.NONE, seed, new int[] {warm ? 1 : 0}, box))));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        boolean warm = piece.data(0) == 1;
        int count = 3 + (int) (b.noise(0, 0, 1) * 3);
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count + b.noise(i, 1, 0) * 1.2;
            double d = i == 0 ? 0 : 10.0 + b.noise(i, 2, 0) * 2.5;
            int cx = (int) Math.round(Math.cos(a) * d);
            int cz = (int) Math.round(Math.sin(a) * d);
            double r = i == 0 ? 4.7 : 2.7 + b.noise(i, 3, 0) * 0.9;
            // nach einer der vier Himmelsrichtungen offen: schräg gedreht würden die Wellen der Schalen zerfransen
            int facing = (int) (b.noise(i, 4, 0) * 4) & 3;
            new Clam(b, cx, cz, r, facing, warm, i, i == 0 || b.chance(i, 5, 0, 0.35f)).build();
        }
        // verdächtiger Sand (oder Kies) mit alten Scherben, verstreut im Feld
        for (int i = 0; i < 7; i++) {
            int x = (int) ((b.noise(i, 6, 0) - 0.5) * 26);
            int z = (int) ((b.noise(i, 7, 0) - 0.5) * 26);
            int y = surface(b, x, z);
            if (y == Integer.MIN_VALUE) {
                continue;
            }
            brushable(b, x, y, z, warm);
        }
        // der Garten dazwischen
        if (warm) {
            Zier.korallenbeet(b, 7.0, 15.0, 15, 131);
        } else {
            Zier.tangbeet(b, 6.5, 16.0, 0.2f, 131);
        }
    }

    /** Oberster fester Block (eigene Höhe) in einer Säule des aktuellen Chunks, sonst MIN_VALUE. */
    static int surface(VillageBuilder b, int x, int z) {
        BlockPos pos = b.world(x, 0, z);
        if (!b.chunkBox.isInside(pos.getX(), b.chunkBox.minY() + 1, pos.getZ())) {
            return Integer.MIN_VALUE;
        }
        return b.level.getHeight(Heightmap.Types.OCEAN_FLOOR, pos.getX(), pos.getZ()) - 1 - b.origin.getY();
    }

    /** Nur im natürlichen Grund (nicht in einer Muschel) und nur mit festem Boden darunter – sonst fiele der Sand. */
    static void brushable(VillageBuilder b, int x, int y, int z, boolean warm) {
        BlockPos pos = b.world(x, y, z);
        if (!b.inside(pos)) {
            return;
        }
        BlockState here = b.get(x, y, z);
        boolean natural = here.is(Blocks.SAND) || here.is(Blocks.GRAVEL) || here.is(Blocks.RED_SAND) || here.is(Blocks.CLAY) || Zier.humus(here);
        if (!natural || !b.get(x, y - 1, z).isSolidRender() || !b.get(x, y + 1, z).is(Blocks.WATER)) {
            return;
        }
        b.set(x, y, z, warm ? Blocks.SUSPICIOUS_SAND.defaultBlockState() : Blocks.SUSPICIOUS_GRAVEL.defaultBlockState());
        ResourceKey<LootTable> loot = warm ? BuiltInLootTables.OCEAN_RUIN_WARM_ARCHAEOLOGY : BuiltInLootTables.OCEAN_RUIN_COLD_ARCHAEOLOGY;
        if (b.level.getBlockEntity(pos) instanceof BrushableBlockEntity brushable) {
            brushable.setLootTable(loot, pos.asLong());
        }
    }

    /**
     * Eine Riesenmuschel: unten die Schale als Mulde, dahinter – im Scharnier bei v = −r – die zweite Schale als aufrechter Fächer, dessen
     * Spitze sich ein wenig über die Mulde neigt. Mulde und Fächer werden Säule für Säule aus denselben Wellen gerechnet.
     */
    private static final class Clam {
        /** Der Mantelsaum: jede Muschel im Feld hat ihre eigene Farbe (außen dunkel und hell im Wechsel, innen). */
        private static final DyeColor[][] MANTEL = {{DyeColor.PURPLE, DyeColor.MAGENTA, DyeColor.CYAN}, {DyeColor.BLUE, DyeColor.CYAN, DyeColor.LIGHT_BLUE},
                {DyeColor.GREEN, DyeColor.CYAN, DyeColor.LIME}, {DyeColor.BLUE, DyeColor.PURPLE, DyeColor.MAGENTA}, {DyeColor.CYAN, DyeColor.LIGHT_BLUE, DyeColor.BLUE}};
        private final VillageBuilder b;
        private final int cx;
        private final int cz;
        private final double r;
        private final int facing;
        private final boolean warm;
        private final DyeColor[] mantel;
        private final boolean chest;
        /** Halbmesser und Rippen des Fächers. */
        private final double fan;
        private final int ribs;

        Clam(VillageBuilder b, int cx, int cz, double r, int facing, boolean warm, int index, boolean chest) {
            this.b = b;
            this.cx = cx;
            this.cz = cz;
            this.r = r;
            this.facing = facing;
            this.warm = warm;
            this.mantel = MANTEL[(index + (warm ? 0 : 1)) % MANTEL.length];
            this.chest = chest;
            this.fan = r * 1.5 + 0.5;
            this.ribs = r > 4 ? 17 : 11;
        }

        /** Die Wellen der Mulde (−1 bis 1), wie sie vom Scharnier hinten ausstrahlen; der Rand folgt ihnen. */
        double wave(double u, double v) {
            return Math.cos((this.r > 4 ? 10.0 : 7.0) * Math.atan2(u, v + this.r * 1.02));
        }

        /** Wie weit draußen die Stelle liegt: 0 in der Mitte, 1 am gewellten Rand. */
        double reach(double u, double v) {
            return Math.sqrt(u * u * 0.86 + v * v) / (this.r * (1.0 + 0.07 * this.wave(u, v)));
        }

        /** Die Furchen zwischen den hellen Rippen: zartrosa in warmen, graublau in kalten Meeren. */
        BlockState furche() {
            return (this.warm ? Blocks.CHERRY_PLANKS : Blocks.DYED_TERRACOTTA.pick(DyeColor.LIGHT_BLUE)).defaultBlockState();
        }

        /** Innen in der Mulde: heller Rand, der bunte Mantelsaum, in der Mitte das Fleisch der Muschel. */
        BlockState inner(double u, double v) {
            double d = this.reach(u, v);
            if (d > 0.84) {
                return Blocks.SMOOTH_QUARTZ.defaultBlockState();
            }
            if (d > 0.58) {
                return Blocks.CONCRETE.pick(this.mantel[this.wave(u, v) > 0.0 ? 0 : 1]).defaultBlockState();
            }
            return d > 0.4 ? Blocks.CONCRETE.pick(this.mantel[2]).defaultBlockState() : Blocks.CONCRETE.pick(DyeColor.PINK).defaultBlockState();
        }

        /** Von der Muschel (u quer, v nach vorn) zur Welt. */
        int x(int u, int v) {
            return this.cx + switch (this.facing) {
                case 0 -> u;
                case 1 -> v;
                case 2 -> -u;
                default -> -v;
            };
        }

        int z(int u, int v) {
            return this.cz + switch (this.facing) {
                case 0 -> v;
                case 1 -> -u;
                case 2 -> -v;
                default -> u;
            };
        }

        void build() {
            this.bowl();
            this.fan();
            // die Perle und vielleicht eine Truhe
            this.b.set(this.x(0, 0), 2, this.z(0, 0), Blocks.SEA_LANTERN.defaultBlockState());
            if (this.chest) {
                this.b.chest(this.x(2, 0), 2, this.z(2, 0), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH)
                        .setValue(BlockStateProperties.WATERLOGGED, true), this.r > 4 ? ModLootTables.SITE_CLAM_BIG : ModLootTables.SITE_CLAM_SMALL);
            }
        }

        /** Die untere Schale: eine Mulde, deren Rand sich wellt; darunter Sand bis zum Grund (sie liegt nie in der Luft). */
        void bowl() {
            int R = (int) Math.ceil(this.r * 1.12);
            for (int u = -R; u <= R; u++) {
                for (int v = -R; v <= R; v++) {
                    int x = this.x(u, v);
                    int z = this.z(u, v);
                    double d = this.reach(u, v);
                    if (d > 1.0 || !this.b.here(x, 0, z)) {
                        continue;
                    }
                    double top = 1.0 + 0.42 * this.r * Math.pow(d, 2.6) + 0.55 * Math.pow(d, 5) * this.wave(u, v);
                    int t = (int) Math.round(top);
                    this.b.set(x, t, z, this.inner(u, v));
                    int unten = Math.min((int) Math.floor(top - 2.0 * d), t - 1);
                    for (int y = t - 1; y >= unten; y--) {
                        this.b.set(x, y, z, this.wave(u, v) > -0.2 ? Blocks.CALCITE.defaultBlockState() : this.furche());
                    }
                    for (int y = unten - 1; y >= -4 && !this.b.get(x, y, z).isSolidRender(); y--) {
                        this.b.set(x, y, z, this.warm ? Blocks.SAND.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
                    }
                }
            }
        }

        /**
         * Die zweite Schale: ein Fächer aus Rippen, die vom Scharnier ausstrahlen; in der Mitte nach hinten gewölbt, oben nach vorn geneigt, der Rand
         * gewellt. Zwei Blöcke stark: innen Perlmutt (am Scharnier leuchtet es), außen Kalkrippen mit Furchen.
         */
        void fan() {
            int H = (int) Math.ceil(this.fan) + 1;
            for (int u = -H; u <= H; u++) {
                for (int y = 1; y <= H + 1; y++) {
                    double dy = y - 0.5;
                    double theta = Math.atan2(u, dy);
                    if (Math.abs(theta) > 1.42) {
                        continue;
                    }
                    double welle = Math.cos(this.ribs * theta);
                    double rand = this.fan * (1.0 - 0.05 * theta * theta) + 0.45 * welle;
                    double e = Math.sqrt(u * u + dy * dy) / rand;
                    if (e > 1.0) {
                        continue;
                    }
                    int v = (int) Math.round(-this.r - 0.24 * this.fan * Math.sin(Math.PI * e) + 0.2 * dy);
                    boolean rippe = welle > -0.15;
                    BlockState innen = e < 0.3 ? Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState() : e > 0.88 || rippe ? Blocks.SMOOTH_QUARTZ.defaultBlockState()
                            : this.furche();
                    this.b.set(this.x(u, v), y, this.z(u, v), innen);
                    this.b.set(this.x(u, v - 1), y, this.z(u, v - 1), rippe ? Blocks.CALCITE.defaultBlockState() : this.furche());
                    // auf dem alten Rand sitzen Fächer und Seegurken
                    if (e > 0.86 && Math.abs(theta) < 1.0 && this.b.chance(this.x(u, v), 31, this.z(u, v), 0.22f)) {
                        this.grow(this.x(u, v - 1), y + 1, this.z(u, v - 1));
                    }
                }
            }
        }

        private void grow(int x, int y, int z) {
            if (!this.b.get(x, y, z).is(Blocks.WATER)) {
                return;
            }
            Block[] klein = this.warm ? new Block[] {Blocks.FIRE_CORAL_FAN, Blocks.TUBE_CORAL_FAN, Blocks.HORN_CORAL_FAN, Blocks.BRAIN_CORAL_FAN}
                    : new Block[] {Blocks.SEA_PICKLE, Blocks.SEAGRASS};
            this.b.set(x, y, z, Kit.wet(klein[(int) (this.b.noise(x, 32, z) * klein.length)].defaultBlockState()));
        }
    }
}
