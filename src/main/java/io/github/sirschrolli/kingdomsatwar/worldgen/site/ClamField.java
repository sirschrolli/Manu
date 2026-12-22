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
 * Das Muschelfeld: Auf dem Meeresgrund liegen riesige Muscheln, halb geöffnet – außen gerippte Schalen mit gewelltem Rand, innen
 * perlmuttfarben mit einem bunten Mantelsaum, in der Mitte eine leuchtende Perle. In manchen liegt eine Truhe mit dem, was das Meer
 * hineingespült hat (darunter Schatzkarten); ringsum im Sand (in kalten Meeren im Kies) stecken alte Scherben, die man freipinseln kann. In
 * warmen Meeren wächst ein Korallengarten zwischen den Muscheln, in kalten Seetang.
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
        // die aufgeklappten Deckel ragen zehn Blöcke hoch: sie sollen nicht aus dem Wasser schauen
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
            double d = i == 0 ? 0 : 9.5 + b.noise(i, 2, 0) * 3;
            int cx = (int) Math.round(Math.cos(a) * d);
            int cz = (int) Math.round(Math.sin(a) * d);
            double r = i == 0 ? 4.7 : 2.8 + b.noise(i, 3, 0) * 1.1;
            // nach einer der vier Himmelsrichtungen offen: schräg gedreht würden die Wellen der Schalen zerfransen
            int facing = (int) (b.noise(i, 4, 0) * 4) & 3;
            new Clam(b, cx, cz, r, facing, warm, i == 0 || b.chance(i, 5, 0, 0.35f)).build();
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
            Zier.korallenbeet(b, 5.2, 16.0, 0.34f, 131);
        } else {
            Zier.tangbeet(b, 5.2, 16.0, 0.2f, 131);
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
        boolean natural = here.is(Blocks.SAND) || here.is(Blocks.GRAVEL) || here.is(Blocks.RED_SAND) || here.is(Blocks.CLAY)
                || here.is(net.minecraft.tags.BlockTags.DIRT);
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
     * Eine Riesenmuschel: unten die Schale als Mulde, oben der gewölbte Deckel, um ein Scharnier hinten (v = −r) aufgeklappt. Jeder Block
     * wird einzeln geprüft (liegt er in der Schale oder im gedrehten Deckel?) – so bleiben die Flächen glatt und die Falten sauber.
     */
    private static final class Clam {
        private final VillageBuilder b;
        private final int cx;
        private final int cz;
        private final double r;
        private final int facing;
        private final boolean warm;
        private final boolean chest;

        Clam(VillageBuilder b, int cx, int cz, double r, int facing, boolean warm, boolean chest) {
            this.b = b;
            this.cx = cx;
            this.cz = cz;
            this.r = r;
            this.facing = facing;
            this.warm = warm;
            this.chest = chest;
        }

        /** Die Wellen der Schale (−1 bis 1), wie sie vom Scharnier hinten ausstrahlen: fünf Falten, der Rand folgt ihnen. */
        double wave(double u, double v) {
            return Math.cos((this.r > 4 ? 10.0 : 7.0) * Math.atan2(u, v + this.r * 1.02));
        }

        /** Wie weit draußen die Stelle liegt: 0 in der Mitte, 1 am gewellten Rand. */
        double reach(double u, double v) {
            return Math.sqrt(u * u * 0.86 + v * v) / (this.r * (1.0 + 0.07 * this.wave(u, v)));
        }

        /** Außen: helle Rippen, dazwischen Furchen; zum Scharnier hin alt und dunkler. */
        BlockState shell(double u, double v) {
            boolean rippe = this.wave(u, v) > -0.25;
            double alt = v + this.r;
            if (alt < this.r * 0.35) {
                return (rippe ? Blocks.CALCITE : Blocks.DYED_TERRACOTTA.pick(DyeColor.LIGHT_GRAY)).defaultBlockState();
            }
            return (rippe ? Blocks.CALCITE : Blocks.DYED_TERRACOTTA.pick(DyeColor.WHITE)).defaultBlockState();
        }

        /** Innen: Perlmutt, zum Rand hin das Fleisch der Muschel und der bunt leuchtende Mantelsaum. */
        BlockState inner(double u, double v, boolean lid) {
            double d = this.reach(u, v);
            if (d > 0.86) {
                return Blocks.SMOOTH_QUARTZ.defaultBlockState();
            }
            if (lid) {
                return Blocks.CONCRETE.pick(d > 0.5 ? DyeColor.WHITE : this.warm ? DyeColor.PINK : DyeColor.LIGHT_BLUE).defaultBlockState();
            }
            boolean crest = this.wave(u, v) > 0.0;
            if (d > 0.6) {
                return Blocks.CONCRETE.pick(this.warm ? crest ? DyeColor.PURPLE : DyeColor.MAGENTA : crest ? DyeColor.BLUE : DyeColor.CYAN).defaultBlockState();
            }
            return Blocks.CONCRETE.pick(d > 0.42 ? this.warm ? DyeColor.CYAN : DyeColor.LIGHT_BLUE : DyeColor.PINK).defaultBlockState();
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
            int R = (int) Math.ceil(this.r * 1.12);
            double open = Math.toRadians(this.r > 4 ? 46 : 52);
            double sin = Math.sin(open);
            double cos = Math.cos(open);
            double hinge = 1.0 + 0.42 * this.r;
            for (int u = -R; u <= R; u++) {
                for (int v = -R - 3; v <= R; v++) {
                    int x = this.x(u, v);
                    int z = this.z(u, v);
                    if (!this.b.here(x, 0, z)) {
                        continue;
                    }
                    double d = this.reach(u, v);
                    int unten = Integer.MAX_VALUE;
                    // die untere Schale
                    if (d <= 1.0) {
                        double top = 1.0 + 0.42 * this.r * Math.pow(d, 2.6) + 0.55 * Math.pow(d, 5) * this.wave(u, v);
                        int t = (int) Math.round(top);
                        this.b.set(x, t, z, this.inner(u, v, false));
                        int fuss = (int) Math.floor(top - 2.0 * d);
                        for (int y = t - 1; y >= Math.min(fuss, t - 1); y--) {
                            this.b.set(x, y, z, this.shell(u, v));
                            unten = y;
                        }
                    }
                    if (unten != Integer.MAX_VALUE) {
                        // darunter Sand bis zum Grund (die Muschel liegt nicht in der Luft, wenn der Grund abfällt)
                        for (int y = unten - 1; y >= -4 && !this.b.get(x, y, z).isSolidRender(); y--) {
                            this.b.set(x, y, z, this.warm ? Blocks.SAND.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
                        }
                    }
                    // der Deckel: eine gewölbte Kuppel mit denselben Wellen, aufgeklappt
                    for (int y = 1; y <= 10; y++) {
                        double pv = v + this.r;
                        double py = y - hinge;
                        double along = pv * cos + py * sin;
                        double h = py * cos - pv * sin;
                        double lv = along - this.r;
                        double e = this.reach(u, lv);
                        if (along < -0.4 || e > 1.0) {
                            continue;
                        }
                        double bogen = 0.36 * this.r * (1.0 - Math.pow(e, 2.4)) + 0.55 * Math.pow(e, 5) * this.wave(u, lv);
                        if (h >= bogen - 0.75 && h <= bogen + 1.35) {
                            this.b.set(x, y, z, h < bogen + 0.3 ? this.inner(u, lv, true) : this.shell(u, lv));
                        }
                    }
                }
            }
            this.growth(R);
            // die Perle und vielleicht eine Truhe
            this.b.set(this.x(0, 0), 2, this.z(0, 0), Blocks.SEA_LANTERN.defaultBlockState());
            if (this.chest) {
                this.b.chest(this.x(2, 0), 2, this.z(2, 0), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH)
                        .setValue(BlockStateProperties.WATERLOGGED, true), this.r > 4 ? ModLootTables.SITE_CLAM_BIG : ModLootTables.SITE_CLAM_SMALL);
            }
        }

        /** Auf dem alten Deckel sitzen Fächer, Seegurken und Seepocken – immer auf dem obersten Block der Säule. */
        void growth(int R) {
            Block[] fans = this.warm ? new Block[] {Blocks.FIRE_CORAL_FAN, Blocks.TUBE_CORAL_FAN, Blocks.HORN_CORAL_FAN, Blocks.BRAIN_CORAL_FAN}
                    : new Block[] {Blocks.SEA_PICKLE, Blocks.SEAGRASS};
            for (int u = -R; u <= R; u++) {
                for (int v = -R - 3; v <= -1; v++) {
                    int x = this.x(u, v);
                    int z = this.z(u, v);
                    if (this.b.noise(x, 31, z) > 0.2f || !this.b.here(x, 0, z)) {
                        continue;
                    }
                    for (int y = 10; y >= 4; y--) {
                        if (this.b.get(x, y, z).isSolidRender()) {
                            if (this.b.get(x, y + 1, z).is(Blocks.WATER)) {
                                this.b.set(x, y + 1, z, Kit.wet(fans[(int) (this.b.noise(x, 32, z) * fans.length)].defaultBlockState()));
                            }
                            break;
                        }
                    }
                }
            }
        }
    }
}
