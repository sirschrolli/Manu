package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.entity.miniboss.NecromancerEntity;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Foes;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Totenacker (seit 3.5.0): ein vergessener Friedhof im Wald, in der Taiga oder auf freiem Feld – eine niedrige, verfallene Mauer
 * aus Bruchstein mit Pfeilern, ein Tor mit zwei Seelenlaternen, ein Kiesweg zwischen Reihen von Gräbern (Grabsteine aller Art, manche
 * mit Kerzen oder einem Schädel, die Grabhügel aus Erde), tote Bäume, Laternen auf Pfählen. Im Norden die Gruft: ein Mausoleum aus
 * Tiefenschiefer mit Giebeldach, darin ein Sarkophag und die Grabbeigaben. Davor ein Ritualkreis aus Seelenerde mit grünen Kerzen –
 * dort steht Malachor, der Nekromant ({@link NecromancerEntity}), über seinen Stab gebeugt, und schläft. Wer ihn weckt, gegen den
 * erhebt sich der ganze Friedhof: die Toten steigen aus den Gräbern ({@link #graves}).
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste freie Block über dem Boden, (0, 0) die Mitte; das Tor liegt im Süden (+z), die Gruft im
 * Norden (-z).
 */
public final class Graveyard {
    /** Die Mauer (außen). */
    static final int X0 = -13;
    static final int X1 = 13;
    static final int Z0 = -15;
    static final int Z1 = 12;
    /** Wo der Nekromant steht (die Mitte des Ritualkreises). */
    public static final BlockPos CIRCLE = new BlockPos(0, 0, -5);
    /** Die Truhe mit den Grabbeigaben (hinten in der Gruft). */
    public static final BlockPos CRYPT_CHEST = new BlockPos(0, 0, -14);
    /** Die Grabsteine (x, z); der Grabhügel liegt südlich davon (z + 1, z + 2), ein Toter steigt bei z + 1 heraus. */
    private static final int[][] GRAVES = graves();

    private Graveyard() {}

    private static int[][] graves() {
        List<int[]> list = new ArrayList<>();
        // zwei Felder beiderseits des Wegs: drei Reihen zu je drei Gräbern
        for (int z : new int[] {6, 2, -2}) {
            for (int x : new int[] {-11, -8, -5, 5, 8, 11}) {
                list.add(new int[] {x, z});
            }
        }
        // neben der Gruft: zwei Reihen zu je vier
        for (int z : new int[] {-7, -11}) {
            for (int x : new int[] {-11, -8, 8, 11}) {
                list.add(new int[] {x, z});
            }
        }
        return list.toArray(int[][]::new);
    }

    /** Wie viele Gräber der Totenacker hat. */
    public static int graveCount() {
        return GRAVES.length;
    }

    /** Wo in einem so gebauten Totenacker die Toten aus den Gräbern steigen (Weltkoordinaten). */
    public static List<BlockPos> graves(SitePiece piece) {
        List<BlockPos> out = new ArrayList<>();
        for (int[] g : GRAVES) {
            out.add(local(piece, g[0], 0, g[1] + 1));
        }
        return out;
    }

    /** Ein Punkt in eigenen Koordinaten, in der Welt (gedreht wie beim Bauen). */
    public static BlockPos local(SitePiece piece, int x, int y, int z) {
        return piece.origin().offset(new BlockPos(x, y, z).rotate(piece.rotation()));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 16, 5);
        if (origin == null) {
            return Optional.empty();
        }
        return Kit.stub(piece(origin, seed));
    }

    public static SitePiece piece(BlockPos origin, long seed) {
        Rotation rotation = Kit.rotation(seed);
        return new SitePiece(SiteKind.GRAVEYARD, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -27, -10, -27, 27, 14, 27));
    }

    /** Was der Totenacker einnimmt (Weltkoordinaten). */
    public static BoundingBox area(SitePiece piece) {
        return SitePiece.box(piece.origin(), piece.rotation(), X0 - 1, -2, Z0 - 1, X1 + 1, 11, Z1 + 3);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Yard(b, piece).build();
    }

    private static final class Yard {
        private final VillageBuilder b;
        private final SitePiece piece;
        private final BlockState top;

        Yard(VillageBuilder b, SitePiece piece) {
            this.b = b;
            this.piece = piece;
            BlockState ground = b.get(0, -1, 0);
            boolean natural = ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.PODZOL) || ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.DIRT)
                    || ground.is(Blocks.MOSS_BLOCK) || ground.is(Blocks.PALE_MOSS_BLOCK);
            this.top = natural ? ground.getBlock().defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
        }

        void build() {
            Kit.pad(this.b, 20.5, this.top, Blocks.DIRT.defaultBlockState(), 16);
            this.ground();
            this.wall();
            this.gate();
            this.path();
            for (int i = 0; i < GRAVES.length; i++) {
                this.grave(GRAVES[i][0], GRAVES[i][1], i);
            }
            this.lamps();
            this.deadTree(-11, 10, 0);
            this.deadTree(10, -14, 1);
            this.deadTree(12, 9, 2);
            this.circle();
            this.mausoleum();
            this.signpost();
            this.boss();
        }

        // ---------------------------------------------------------------- Boden, Mauer, Tor, Weg

        /** Der Boden des Friedhofs: Gras mit Flecken aus Podsol und grober Erde, dazwischen Gras, Farn und hier und da ein toter Busch. */
        private void ground() {
            for (int x = X0 + 1; x <= X1 - 1; x++) {
                for (int z = Z0 + 1; z <= Z1 - 1; z++) {
                    double n = Kit.smooth(this.b, x, z, 3.0, 211);
                    if (n < 0.2) {
                        this.b.set(x, -1, z, Blocks.COARSE_DIRT.defaultBlockState());
                    } else if (n < 0.34) {
                        this.b.set(x, -1, z, Blocks.PODZOL.defaultBlockState());
                    } else if (!this.top.is(Blocks.PALE_MOSS_BLOCK)) {
                        this.b.set(x, -1, z, Blocks.GRASS_BLOCK.defaultBlockState());
                    }
                    float speck = this.b.noise(x, 213, z);
                    BlockState plant = speck < 0.1f ? Blocks.SHORT_GRASS.defaultBlockState() : speck < 0.13f ? Blocks.FERN.defaultBlockState()
                            : speck < 0.145f ? Blocks.DEAD_BUSH.defaultBlockState() : null;
                    if (plant != null && this.b.get(x, -1, z).is(Blocks.GRASS_BLOCK)) {
                        Kit.plant(this.b, x, 0, z, plant);
                    }
                }
            }
        }

        private BlockState stone(int x, int y, int z) {
            return Kit.weathered(this.b, x, y, z, Blocks.COBBLESTONE_WALL.defaultBlockState(), Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState(), 0.45f,
                    Blocks.COBBLESTONE_WALL.defaultBlockState(), 0.0f);
        }

        /** Die Mauer: niedrig, aus Bruchstein, mit Pfeilern alle vier Blöcke; hier und da ist sie eingefallen. */
        private void wall() {
            for (int x = X0; x <= X1; x++) {
                for (int z = Z0; z <= Z1; z++) {
                    boolean edge = x == X0 || x == X1 || z == Z0 || z == Z1;
                    if (!edge || z == Z1 && Math.abs(x) <= 2) {
                        continue;
                    }
                    boolean pillar = (x - X0) % 4 == 0 && (z == Z0 || z == Z1) || (z - Z0) % 4 == 0 && (x == X0 || x == X1);
                    this.b.set(x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
                    if (pillar) {
                        BlockState brick = Kit.weathered(this.b, x, 0, z, Blocks.STONE_BRICKS.defaultBlockState(),
                                Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 0.4f, Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 0.2f);
                        int h = this.b.noise(x, 221, z) < 0.2f ? 1 : 2;
                        for (int y = 0; y < h; y++) {
                            this.b.set(x, y, z, brick);
                        }
                        this.b.set(x, h, z, VillageBuilder.slab(Blocks.STONE_BRICK_SLAB, SlabType.BOTTOM));
                    } else if (this.b.noise(x, 223, z) > 0.14f) {
                        this.b.set(x, 0, z, this.stone(x, 0, z));
                    }
                }
            }
        }

        /** Das Tor im Süden: zwei hohe Pfeiler mit Seelenlaternen, darüber ein Bogen aus Eisengittern. */
        private void gate() {
            for (int x : new int[] {-2, 2}) {
                for (int y = 0; y <= 2; y++) {
                    this.b.set(x, y, Z1, y == 2 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
                }
                this.b.set(x, 3, Z1, Blocks.SOUL_LANTERN.defaultBlockState());
            }
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, -1, Z1, Blocks.GRAVEL.defaultBlockState());
                this.b.set(x, 2, Z1, Blocks.IRON_BARS.defaultBlockState());
                for (int y = 0; y <= 1; y++) {
                    this.b.set(x, y, Z1, Blocks.AIR.defaultBlockState());
                }
            }
        }

        /** Der Weg vom Tor bis zum Ritualkreis: Kies, grobe Erde, ein paar alte Pflastersteine. */
        private void path() {
            for (int z = -2; z <= Z1 + 2; z++) {
                for (int x = -1; x <= 1; x++) {
                    float n = this.b.noise(x, 231, z);
                    if (Math.abs(x) == 1 && n < 0.25f) {
                        continue;                                           // der Rand franst aus
                    }
                    BlockState state = n < 0.55f ? Blocks.GRAVEL.defaultBlockState() : n < 0.75f ? Blocks.COARSE_DIRT.defaultBlockState()
                            : n < 0.88f ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                    this.b.set(x, -1, z, state);
                    if (!this.b.get(x, 0, z).is(Blocks.IRON_BARS)) {
                        BlockState above = this.b.get(x, 0, z);
                        if (above.is(Blocks.SHORT_GRASS) || above.is(Blocks.FERN) || above.is(Blocks.DEAD_BUSH)) {
                            this.b.set(x, 0, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
        }

        // ---------------------------------------------------------------- die Gräber

        /**
         * Ein Grab: der Grabstein bei (x, z) – eine Steinsäule, ein schräger Stein, ein hoher Stein mit Deckplatte oder ein Holzkreuz –,
         * davor (südlich) der Grabhügel aus Erde; manche mit Kerzen, einem Schädel, Blumen oder einem toten Busch.
         */
        private void grave(int x, int z, int i) {
            float n = this.b.noise(x, 241, z);
            float m = this.b.noise(x, 243, z);
            // der Grabhügel
            this.b.set(x, -1, z + 1, m < 0.5f ? Blocks.ROOTED_DIRT.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
            this.b.set(x, -1, z + 2, m < 0.3f ? Blocks.PODZOL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
            this.b.set(x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
            for (int y = 0; y <= 2; y++) {
                for (int dz = 1; dz <= 2; dz++) {
                    BlockState old = this.b.get(x, y, z + dz);
                    if (!old.isAir() && (old.canBeReplaced() || old.is(Blocks.DEAD_BUSH))) {
                        this.b.set(x, y, z + dz, Blocks.AIR.defaultBlockState());
                    }
                }
            }
            // der Grabstein
            if (n < 0.28f) {
                this.b.set(x, 0, z, (m < 0.5f ? Blocks.MOSSY_STONE_BRICK_WALL : Blocks.STONE_BRICK_WALL).defaultBlockState());
            } else if (n < 0.5f) {
                this.b.set(x, 0, z, VillageBuilder.stairs(m < 0.5f ? Blocks.MOSSY_STONE_BRICK_STAIRS : Blocks.STONE_BRICK_STAIRS, Direction.NORTH,
                        Half.BOTTOM));
            } else if (n < 0.66f) {
                this.b.set(x, 0, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                this.b.set(x, 1, z, VillageBuilder.slab(Blocks.STONE_BRICK_SLAB, SlabType.BOTTOM));
            } else if (n < 0.84f) {
                this.b.set(x, 0, z, (m < 0.5f ? Blocks.COBBLESTONE_WALL : Blocks.ANDESITE_WALL).defaultBlockState());
            } else {
                // ein Holzkreuz: ein Pfosten, quer darüber ein Balken
                this.b.set(x, 0, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
                this.b.set(x, 1, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
                this.b.set(x, 2, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
                this.b.set(x - 1, 1, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
                this.b.set(x + 1, 1, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
            }
            // was darauf liegt
            BlockState stone = this.b.get(x, 0, z);
            float d = this.b.noise(x, 247, z);
            boolean post = stone.is(Blocks.STONE_BRICK_WALL) || stone.is(Blocks.MOSSY_STONE_BRICK_WALL) || stone.is(Blocks.COBBLESTONE_WALL)
                    || stone.is(Blocks.ANDESITE_WALL);
            if (post && d < 0.35f) {
                Kit.candles(this.b, x, 1, z, i % 3 == 0 ? Blocks.CANDLE : Blocks.DYED_CANDLE.white(), 1 + (i % 3), d < 0.2f);
            }
            if (d > 0.82f) {
                this.b.set(x, 0, z + 2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, (i * 5) % 16));
            } else if (d > 0.68f) {
                Block flower = i % 3 == 0 ? Blocks.POPPY : i % 3 == 1 ? Blocks.AZURE_BLUET : Blocks.LILY_OF_THE_VALLEY;
                this.b.set(x, 0, z + 2, flower.defaultBlockState());
            } else if (d > 0.6f) {
                this.b.set(x, 0, z + 2, Blocks.DEAD_BUSH.defaultBlockState());
            }
        }

        // ---------------------------------------------------------------- Laternen, Bäume

        /** Seelenlaternen auf Pfählen am Weg. */
        private void lamps() {
            for (int[] p : new int[][] {{-2, 8}, {2, 8}, {-2, 1}, {2, 1}}) {
                this.b.set(p[0], 0, p[1], Blocks.DARK_OAK_FENCE.defaultBlockState());
                this.b.set(p[0], 1, p[1], Blocks.DARK_OAK_FENCE.defaultBlockState());
                this.b.set(p[0], 2, p[1], Blocks.SOUL_LANTERN.defaultBlockState());
            }
        }

        /** Ein toter Baum: ein kahler Stamm, oben abgebrochen, zwei dürre Äste (liegende Stämme, darauf Zweige aus Zäunen). */
        private void deadTree(int tx, int tz, int kind) {
            BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
            BlockState twig = Blocks.DARK_OAK_FENCE.defaultBlockState();
            int h = 4 + kind % 2;
            for (int y = 0; y <= h; y++) {
                this.b.set(tx, y, tz, log);
            }
            this.b.set(tx, h + 1, tz, twig);
            int sx = kind == 1 ? 1 : -1;
            // ein Ast zur Seite, an seinem Ende ein Zweig hinauf
            this.b.set(tx + sx, h - 1, tz, log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.set(tx + 2 * sx, h - 1, tz, twig);
            this.b.set(tx + 2 * sx, h, tz, twig);
            // ein Ast nach vorn oder hinten, tiefer
            int sz = kind == 2 ? -1 : 1;
            this.b.set(tx, h - 2, tz + sz, log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            this.b.set(tx, h - 2, tz + 2 * sz, twig);
            this.b.set(tx, h - 1, tz + 2 * sz, twig);
            // ein kurzer Zweig zur anderen Seite
            this.b.set(tx - sx, h, tz, twig);
        }

        // ---------------------------------------------------------------- der Ritualkreis und die Gruft

        /** Der Ritualkreis vor der Gruft: Seelenerde, ein Ring aus schwarzen Ziegeln, sechs grüne Kerzen. */
        private void circle() {
            int cx = CIRCLE.getX();
            int cz = CIRCLE.getZ();
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    double r = Math.sqrt(x * x + z * z);
                    if (r > 2.9) {
                        continue;
                    }
                    BlockState state = r > 2.1 ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState()
                            : (x == 0 || z == 0) && r > 0.5 ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState() : Blocks.SOUL_SOIL.defaultBlockState();
                    this.b.set(cx + x, -1, cz + z, state);
                    this.b.set(cx + x, 0, cz + z, Blocks.AIR.defaultBlockState());
                }
            }
            int[][] candles = {{0, -3}, {3, -1}, {3, 1}, {0, 3}, {-3, 1}, {-3, -1}};
            for (int i = 0; i < candles.length; i++) {
                int x = cx + candles[i][0];
                int z = cz + candles[i][1];
                this.b.set(x, -1, z, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                Kit.candles(this.b, x, 0, z, Blocks.DYED_CANDLE.green(), 1 + i % 3, true);
            }
        }

        private BlockState deep(int x, int y, int z) {
            return Kit.weathered(this.b, x, y, z, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 0.0f,
                    Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState(), 0.22f);
        }

        /**
         * Die Gruft: ein Mausoleum aus Tiefenschiefer mit Eckpfeilern und Giebeldach, über dem Eingang ein Schädel; innen ein Sarkophag
         * mit Kerzen, zwei Urnen, eine Seelenlaterne, Spinnweben – und hinten die Truhe mit den Grabbeigaben.
         */
        private void mausoleum() {
            int x0 = -5;
            int x1 = 5;
            int z0 = -15;
            int z1 = -9;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    this.b.set(x, -1, z, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                    boolean wallX = x == x0 || x == x1;
                    boolean wallZ = z == z0 || z == z1;
                    for (int y = 0; y <= 4; y++) {
                        BlockState state;
                        if (wallX && wallZ) {
                            state = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                        } else if (wallX || wallZ) {
                            state = y == 4 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : this.deep(x, y, z);
                        } else {
                            state = Blocks.AIR.defaultBlockState();
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            // der Eingang: drei breit, in der Mitte drei hoch (ein gestufter Bogen)
            for (int x = -1; x <= 1; x++) {
                for (int y = 0; y <= (x == 0 ? 2 : 1); y++) {
                    this.b.set(x, y, z1, Blocks.AIR.defaultBlockState());
                }
            }
            this.b.set(0, 3, z1, Blocks.CHISELED_DEEPSLATE.defaultBlockState());
            this.b.set(-1, 2, z1, VillageBuilder.stairs(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.EAST, Half.TOP));
            this.b.set(1, 2, z1, VillageBuilder.stairs(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.WEST, Half.TOP));
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, -1, z1 + 1, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            }
            // das Giebeldach (First von vorn nach hinten), vorn ein Schädel im Giebel
            this.b.gableAlongZ(x0, x1, z0, z1, 5, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES.defaultBlockState(),
                    VillageBuilder.slab(Blocks.DEEPSLATE_TILE_SLAB, SlabType.BOTTOM), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
            this.b.set(0, 6, z1 + 1, Blocks.SKELETON_WALL_SKULL.defaultBlockState().setValue(WallSkullBlock.FACING, Direction.SOUTH));
            // innen: der Sarkophag (ein Steinsarg mit Deckel, darauf ein Schädel und Kerzen), Urnen, Kerzen in den Ecken, Knochen,
            // zwei Seelenlaternen, Spinnweben, die Truhe
            for (int x = -1; x <= 1; x++) {
                for (int z = -13; z <= -12; z++) {
                    this.b.set(x, 0, z, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                    this.b.set(x, 1, z, x == 0 ? Blocks.CHISELED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState());
                }
            }
            this.b.set(0, 2, -12, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 0));
            Kit.candles(this.b, -1, 2, -12, Blocks.DYED_CANDLE.white(), 2, true);
            Kit.candles(this.b, 1, 2, -13, Blocks.DYED_CANDLE.white(), 1, true);
            Kit.candles(this.b, -4, 0, -14, Blocks.DYED_CANDLE.white(), 3, true);
            Kit.candles(this.b, 4, 0, -14, Blocks.DYED_CANDLE.white(), 2, true);
            Kit.candles(this.b, -4, 0, -10, Blocks.CANDLE, 1, false);
            this.b.set(-3, 0, -14, Blocks.DECORATED_POT.defaultBlockState());
            this.b.set(3, 0, -14, Blocks.DECORATED_POT.defaultBlockState());
            this.b.set(4, 0, -11, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            this.b.set(4, 1, -11, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 12));
            this.b.hangingLantern(0, 4, -10, Blocks.SOUL_LANTERN);
            this.b.hangingLantern(0, 5, -14, Blocks.SOUL_LANTERN);
            Kit.cobwebs(this.b, x0 + 1, 3, z0 + 1, x1 - 1, 4, z0 + 1, 0.4f);
            Kit.cobwebs(this.b, x0 + 1, 3, z0 + 1, x0 + 1, 4, z1 - 1, 0.3f);
            Kit.cobwebs(this.b, x1 - 1, 3, z0 + 1, x1 - 1, 4, z1 - 1, 0.3f);
            Kit.chest(this.b, CRYPT_CHEST.getX(), CRYPT_CHEST.getY(), CRYPT_CHEST.getZ(), Direction.SOUTH, ModLootTables.SITE_GRAVEYARD_CRYPT);
            // Knochen vor der Gruft
            this.b.set(-3, 0, -8, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.set(3, 0, -8, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 10));
        }

        /** Ein Schild am Weg vor dem Tor: „Hier ruhen die Vergessenen. Lasst sie schlafen.“ */
        private void signpost() {
            this.b.set(3, 0, Z1 + 2, Blocks.DARK_OAK_FENCE.defaultBlockState());
            BlockPos pos = this.b.world(3, 1, Z1 + 2);
            if (!this.b.inside(pos)) {
                return;
            }
            this.b.set(3, 1, Z1 + 2, Blocks.DARK_OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
            if (this.b.level.getBlockEntity(pos) instanceof SignBlockEntity sign && sign.getLevel() != null) {
                var front = net.minecraft.world.level.block.entity.SignTextSlot.FRONT;
                sign.setText(sign.getText(front).asMutable().setLine(0, Component.translatable("sign.kingdomsatwar.graveyard.1"))
                        .setLine(1, Component.translatable("sign.kingdomsatwar.graveyard.2"))
                        .setLine(2, Component.translatable("sign.kingdomsatwar.graveyard.3")).asImmutable(), front);
            }
        }

        /** Malachor im Ritualkreis, den Blick zum Tor; er kennt jedes Grab seines Friedhofs. */
        private void boss() {
            BlockPos pos = this.b.world(CIRCLE.getX(), CIRCLE.getY(), CIRCLE.getZ());
            if (!this.b.inside(pos)) {
                return;
            }
            NecromancerEntity necro = Foes.NECROMANCER.get().create(this.b.level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (necro == null) {
                return;
            }
            float yaw = this.b.worldDirection(Direction.SOUTH).toYRot();
            necro.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
            necro.setYHeadRot(yaw);
            necro.setYBodyRot(yaw);
            necro.finalizeSpawn(this.b.level, this.b.level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
            necro.setPersistenceRequired();
            necro.miniBoss().setHome(pos);
            necro.setGraves(graves(this.piece));
            this.b.spawn(necro);
        }
    }
}
