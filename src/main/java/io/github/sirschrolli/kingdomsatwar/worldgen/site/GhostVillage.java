package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.entity.ghost.VillageGhost;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Ghosts;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Geisterdorf (seit 3.3.11): Nebelgrund, ein Dorf, das in einer Herbstnacht im Nebel starb. Um den Brunnen auf dem alten Pflaster
 * stehen die Ruinen des Hauses des Schultheißen, der Backstube, der Schmiede und eines Wohnhauses – Fachwerk mit Löchern, eingesunkene
 * Dächer, Spinnweben –; im Norden die Kapelle mit eingestürztem Dach, Bänken und dem Altar, daneben der Glockenstuhl und der Friedhof
 * mit einem toten Baum; am Weg ins Dorf ein Schild. Nachts gehen hier die fünf Geister um ({@link VillageGhost}): jeder an seinem Platz
 * ({@link #HOMES}). Die Glocke ({@link #BELL}) bringt sie zur Ruhe, wenn jemand sie alle gehört hat.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste freie Block über dem Boden des Platzes, (0, 0) der Brunnen.
 */
public final class GhostVillage {
    /** Die Plätze der fünf Geister (in der Reihe ihrer Rollen). */
    public static final BlockPos[] HOMES = {
            new BlockPos(0, 0, 3),      // der Schultheiß am Brunnen
            new BlockPos(-10, 0, 0),    // die Bäckerin in der Backstube
            new BlockPos(8, 0, 7),      // der Schmied an seinem Amboss
            new BlockPos(-9, 0, 8),     // das Kind im Wohnhaus
            new BlockPos(0, 0, -15)};   // der Pfarrer vor dem Altar
    /** Die Glocke im Glockenstuhl neben der Kapelle. */
    public static final BlockPos BELL = new BlockPos(7, 3, -8);

    private GhostVillage() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 18, 5);
        if (origin == null) {
            return Optional.empty();
        }
        return Kit.stub(piece(origin, seed));
    }

    public static SitePiece piece(BlockPos origin, long seed) {
        Rotation rotation = Kit.rotation(seed);
        return new SitePiece(SiteKind.GHOST_VILLAGE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -30, -10, -30, 30, 16, 30));
    }

    /** Was das Dorf einnimmt (Weltkoordinaten). */
    public static BoundingBox area(SitePiece piece) {
        return SitePiece.box(piece.origin(), piece.rotation(), -24, -6, -24, 24, 12, 24);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Village(b).build();
    }

    private static final class Village {
        private final VillageBuilder b;
        private final BlockState top;
        private final BlockState fill;
        private final boolean soft;
        private final Kit.Wood dark = Kit.darkOak();
        private final Kit.Wood spruce = Kit.spruce();

        Village(VillageBuilder b) {
            this.b = b;
            BlockState ground = Zier.boden(b, 32);
            boolean natural = ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.PODZOL) || ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.DIRT)
                    || ground.is(Blocks.MOSS_BLOCK) || ground.is(Blocks.MUD) || ground.is(Blocks.SNOW_BLOCK) || ground.is(Blocks.PALE_MOSS_BLOCK);
            this.top = natural ? ground.getBlock().defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
            this.fill = Blocks.DIRT.defaultBlockState();
            this.soft = this.top.is(Blocks.GRASS_BLOCK) || this.top.is(Blocks.PODZOL) || this.top.is(Blocks.DIRT) || this.top.is(Blocks.MOSS_BLOCK)
                    || this.top.is(Blocks.PALE_MOSS_BLOCK);
        }

        void build() {
            Kit.pad(this.b, 23.5, this.top, this.fill, 12);
            this.ground();
            this.well();
            this.chapel();
            this.bellFrame();
            this.graveyard();
            this.mayorHouse();
            this.bakery();
            this.smithy();
            this.familyHouse();
            this.signpost();
            this.decay();
            this.ghosts();
        }

        // ---------------------------------------------------------------- der Boden

        /** Das alte Pflaster um den Brunnen, ausgetretene Wege zu den Türen, grobe Erde und Moos. */
        private void ground() {
            int[][] paths = {{0, 0, 0, -8}, {0, 0, 7, 0}, {0, 0, -7, 0}, {0, 0, -9, 5}, {0, 0, 8, 5}, {0, -7, 6, -7}, {0, 0, 0, 16}};
            for (int x = -22; x <= 22; x++) {
                for (int z = -22; z <= 22; z++) {
                    double r = Math.sqrt(x * x + z * z);
                    if (r > 22.0) {
                        continue;
                    }
                    double n = Kit.smooth(this.b, x, z, 2.5, 23);
                    float speck = this.b.noise(x, 77, z);
                    BlockState state = null;
                    if (r < 5.5) {
                        state = n < 0.5 ? (speck < 0.55 ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE).defaultBlockState()
                                : n < 0.72 ? Blocks.GRAVEL.defaultBlockState() : this.soft ? Blocks.COARSE_DIRT.defaultBlockState() : null;
                    } else if (onPath(paths, x, z)) {
                        state = n < 0.35 ? Blocks.GRAVEL.defaultBlockState() : n < 0.7 || !this.soft ? Blocks.COARSE_DIRT.defaultBlockState()
                                : Blocks.DIRT_PATH.defaultBlockState();
                    } else if (this.soft && n < 0.16) {
                        state = Blocks.COARSE_DIRT.defaultBlockState();
                    } else if (this.soft && n > 0.86) {
                        state = Blocks.MOSS_BLOCK.defaultBlockState();
                    }
                    if (state != null) {
                        this.b.set(x, -1, z, state);
                    }
                }
            }
        }

        private static boolean onPath(int[][] paths, int x, int z) {
            for (int[] p : paths) {
                double dx = p[2] - p[0];
                double dz = p[3] - p[1];
                double t = Math.max(0.0, Math.min(1.0, ((x - p[0]) * dx + (z - p[1]) * dz) / (dx * dx + dz * dz)));
                double ex = p[0] + dx * t - x;
                double ez = p[1] + dz * t - z;
                if (ex * ex + ez * ez <= 1.1) {
                    return true;
                }
            }
            return false;
        }

        // ---------------------------------------------------------------- der Brunnen

        /** Der Brunnen: ein Ring aus Bruchstein, tief unten bitteres Wasser; darüber zwei Pfosten und ein halbes Dach. */
        private void well() {
            for (int y = -6; y <= 0; y++) {
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        if (x == 0 && z == 0) {
                            this.b.set(0, y, 0, y == -6 ? Blocks.MUD.defaultBlockState() : y == -5 ? Blocks.WATER.defaultBlockState()
                                    : Blocks.AIR.defaultBlockState());
                        } else {
                            this.b.set(x, y, z, this.stone(x, y, z, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, 0.45f));
                        }
                    }
                }
            }
            for (int y = 1; y <= 2; y++) {
                this.b.set(-1, y, 0, this.spruce.fence().defaultBlockState());
                this.b.set(1, y, 0, this.spruce.fence().defaultBlockState());
            }
            this.b.set(-1, 3, 0, this.spruce.stair(Direction.EAST, Half.BOTTOM));
            this.b.set(0, 3, 0, this.spruce.slab(SlabType.BOTTOM));
            this.b.set(0, 2, 0, Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
        }

        // ---------------------------------------------------------------- die Kapelle

        /**
         * Die Kapelle: Steinziegel, bemoost und rissig, das Dach aus Schieferplatten in der Mitte eingestürzt; innen Bänke, der Altar
         * mit kalten Kerzen und der Opferstock.
         */
        private void chapel() {
            int x0 = -4;
            int x1 = 4;
            int z0 = -19;
            int z1 = -8;
            for (int x = x0 + 1; x <= x1 - 1; x++) {
                for (int z = z0 + 1; z <= z1 - 1; z++) {
                    this.b.set(x, -1, z, this.stone(x, -1, z, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, 0.25f));
                    for (int y = 0; y <= 9; y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
            for (int y = 0; y <= 5; y++) {
                for (int x = x0; x <= x1; x++) {
                    for (int z = z0; z <= z1; z++) {
                        if (x == x0 || x == x1 || z == z0 || z == z1) {
                            this.b.set(x, y, z, this.stone(x, y, z, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, 0.3f));
                        }
                    }
                }
            }
            // die Tür (oben gerundet) und die hohen Fenster
            for (int y = 0; y <= 2; y++) {
                for (int x = -1; x <= 1; x++) {
                    this.b.set(x, y, z1, Blocks.AIR.defaultBlockState());
                }
            }
            this.b.set(0, 3, z1, Blocks.AIR.defaultBlockState());
            for (int z : new int[] {-11, -14, -17}) {
                for (int y = 2; y <= 3; y++) {
                    this.b.set(x0, y, z, Blocks.AIR.defaultBlockState());
                    this.b.set(x1, y, z, Blocks.AIR.defaultBlockState());
                }
            }
            for (int y = 2; y <= 4; y++) {
                this.b.set(0, y, z0, Blocks.AIR.defaultBlockState());
            }
            this.b.set(-1, 3, z0, Blocks.AIR.defaultBlockState());
            this.b.set(1, 3, z0, Blocks.AIR.defaultBlockState());
            // das Dach, in der Mitte eingestürzt
            this.b.gableAlongZ(x0, x1, z0, z1, 5, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES.defaultBlockState(),
                    VillageBuilder.slab(Blocks.DEEPSLATE_TILE_SLAB, SlabType.BOTTOM), Blocks.STONE_BRICKS.defaultBlockState());
            for (int x = x0 - 1; x <= x1 + 1; x++) {
                for (int z = -16; z <= -10; z++) {
                    double hole = Kit.smooth(this.b, x, z, 2.0, 31) + Math.abs(z + 13) * 0.08;
                    if (hole < 0.42) {
                        for (int y = 5; y <= 11; y++) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
            // was vom Dach herabfiel
            this.b.set(-2, 0, -12, VillageBuilder.stairs(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, Half.BOTTOM));
            this.b.set(2, 0, -13, VillageBuilder.slab(Blocks.DEEPSLATE_TILE_SLAB, SlabType.BOTTOM));
            this.b.set(-1, 0, -14, VillageBuilder.slab(Blocks.DEEPSLATE_TILE_SLAB, SlabType.BOTTOM));
            this.b.set(1, 0, -11, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
            // die Bänke (Blick zum Altar), einige zerbrochen
            for (int z : new int[] {-10, -12, -14}) {
                for (int x : new int[] {-3, -2, 2, 3}) {
                    if (!this.b.get(x, 0, z).isAir() || this.b.noise(x, 53, z) < 0.2f) {
                        continue;
                    }
                    Kit.chair(this.b, x, 0, z, this.spruce, Direction.NORTH);
                }
            }
            // der Altar mit kalten Kerzen, dahinter der Opferstock
            this.b.set(-1, 0, -17, Blocks.STONE_BRICKS.defaultBlockState());
            this.b.set(0, 0, -17, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            this.b.set(1, 0, -17, Blocks.STONE_BRICKS.defaultBlockState());
            Kit.candles(this.b, -1, 1, -17, Blocks.CANDLE, 3, false);
            Kit.candles(this.b, 1, 1, -17, Blocks.CANDLE, 2, false);
            this.b.set(0, 1, -17, Blocks.POTTED_WITHER_ROSE.defaultBlockState());
            Kit.chest(this.b, 3, 0, -18, Direction.SOUTH, ModLootTables.SITE_GHOST_CHAPEL);
            Kit.cobwebs(this.b, x0 + 1, 3, z0 + 1, x1 - 1, 5, z1 - 1, 0.07f);
        }

        // ---------------------------------------------------------------- Glockenstuhl und Friedhof

        /** Der Glockenstuhl neben der Kapelle: zwei Pfosten, ein Balken, ein Brett darüber, darunter die Glocke (vom Boden zu läuten). */
        private void bellFrame() {
            for (int y = 0; y <= 3; y++) {
                this.b.set(6, y, -8, this.dark.logY());
                this.b.set(8, y, -8, this.dark.logY());
            }
            for (int x = 6; x <= 8; x++) {
                this.b.set(x, 4, -8, this.dark.log(Direction.Axis.X));
            }
            for (int x = 5; x <= 9; x++) {
                this.b.set(x, 5, -8, this.dark.slab(SlabType.BOTTOM));
            }
            this.b.set(BELL.getX(), BELL.getY(), BELL.getZ(), Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
                    .setValue(BellBlock.FACING, Direction.SOUTH));
        }

        /** Der Friedhof: ein Zaun mit Lücken, vier Grabsteine (zwei mit kalten Kerzen), die Gräber, ein toter Baum. */
        private void graveyard() {
            int x0 = 6;
            int x1 = 13;
            int z0 = -18;
            int z1 = -10;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                    boolean gate = z == z1 && (x == 9 || x == 10);
                    if (edge && !gate && this.b.noise(x, 41, z) > 0.15f && this.b.get(x, 0, z).isAir()) {
                        this.b.set(x, 0, z, this.spruce.fence().defaultBlockState());
                    }
                }
            }
            int[][] graves = {{8, -16}, {11, -16}, {8, -13}, {11, -13}};
            for (int i = 0; i < graves.length; i++) {
                int x = graves[i][0];
                int z = graves[i][1];
                this.b.set(x, 0, z, (i % 2 == 0 ? Blocks.MOSSY_STONE_BRICK_WALL : Blocks.STONE_BRICK_WALL).defaultBlockState());
                this.b.set(x, -1, z + 1, Blocks.COARSE_DIRT.defaultBlockState());
                this.b.set(x, -1, z + 2, Blocks.ROOTED_DIRT.defaultBlockState());
                if (i == 0 || i == 3) {
                    Kit.candles(this.b, x, 1, z, Blocks.CANDLE, i == 0 ? 1 : 2, false);
                }
            }
            this.b.set(11, 0, -15, Blocks.DEAD_BUSH.defaultBlockState());
            // der tote Baum
            for (int y = 0; y <= 4; y++) {
                this.b.set(12, y, -11, this.dark.logY());
            }
            this.b.set(11, 3, -11, this.dark.log(Direction.Axis.X));
            this.b.set(10, 4, -11, this.dark.log(Direction.Axis.X));
            this.b.set(12, 5, -12, this.dark.log(Direction.Axis.Z));
            this.b.set(12, 6, -13, this.dark.log(Direction.Axis.Z));
            this.b.set(13, 4, -11, this.dark.log(Direction.Axis.X));
        }

        // ---------------------------------------------------------------- die Häuser

        /**
         * Ein verfallenes Fachwerkhaus von (x0, z0) bis (x1, z1): Grund aus bemoostem Bruchstein, Wände aus Fichtenbrettern zwischen
         * Balken aus Schwarzeiche (Fensterlöcher, Löcher, oben abgebröckelt), der Boden aus Brettern und Erde, ein Satteldach aus
         * Schwarzeiche mit eingesunkenen Stellen. Die Tür ist ein Loch ({@code door} 0..3: Süd, West, Nord, Ost, an der Stelle
         * {@code at}).
         */
        private void house(int x0, int z0, int x1, int z1, boolean ridgeAlongZ, Direction door, int at, float collapse) {
            for (int x = x0 + 1; x <= x1 - 1; x++) {
                for (int z = z0 + 1; z <= z1 - 1; z++) {
                    this.b.set(x, -1, z, this.b.noise(x, 17, z) < 0.25f ? Blocks.COARSE_DIRT.defaultBlockState()
                            : this.spruce.planks().defaultBlockState());
                    for (int y = 0; y <= 8; y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    if (x == x0 || x == x1 || z == z0 || z == z1) {
                        this.b.set(x, 0, z, this.stone(x, 0, z, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, 0.4f));
                    }
                }
            }
            Kit.timber(this.b, x0, z0, x1, z1, 1, 3, this.spruce.planks().defaultBlockState(), this.dark, 3);
            // Fenster und Löcher
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edgeX = x == x0 || x == x1;
                    boolean edgeZ = z == z0 || z == z1;
                    if (edgeX == edgeZ) {
                        continue;
                    }
                    int along = edgeX ? z - z0 : x - x0;
                    if (along % 3 == 2 && this.b.get(x, 2, z).is(this.spruce.planks())) {
                        this.b.set(x, 2, z, Blocks.AIR.defaultBlockState());
                    }
                    for (int y = 1; y <= 3; y++) {
                        if (this.b.noise(x, y + 61, z) < 0.1f && this.b.get(x, y, z).is(this.spruce.planks())) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
            // die Tür
            int dx = door == Direction.EAST ? x1 : door == Direction.WEST ? x0 : at;
            int dz = door == Direction.SOUTH ? z1 : door == Direction.NORTH ? z0 : at;
            for (int y = 0; y <= 2; y++) {
                this.b.set(dx, y, dz, Blocks.AIR.defaultBlockState());
            }
            // das Dach, eingesunken
            // (Traufe auf Höhe 3: über den Wänden schließt das Dach an)
            if (ridgeAlongZ) {
                this.b.gableAlongZ(x0, x1, z0, z1, 3, this.dark.stairs(), this.dark.planks().defaultBlockState(),
                        this.dark.slab(SlabType.BOTTOM), this.spruce.planks().defaultBlockState());
            } else {
                this.b.gableAlongX(x0, x1, z0, z1, 3, this.dark.stairs(), this.dark.planks().defaultBlockState(),
                        this.dark.slab(SlabType.BOTTOM), this.spruce.planks().defaultBlockState());
            }
            int cx = (x0 + x1) / 2;
            int cz = (z0 + z1) / 2;
            for (int x = x0 - 1; x <= x1 + 1; x++) {
                for (int z = z0 - 1; z <= z1 + 1; z++) {
                    double side = ridgeAlongZ ? (x - cx) / (double) (x1 - x0) : (z - cz) / (double) (z1 - z0);
                    if (side > 0.05 && Kit.smooth(this.b, x, z, 2.0, 37 + x0) < collapse) {
                        for (int y = 4; y <= 9; y++) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
            Kit.crumble(this.b, x0, z0, x1, z1, 3, 3, 0.25f);
            Kit.cobwebs(this.b, x0 + 1, 2, z0 + 1, x1 - 1, 3, z1 - 1, 0.1f);
        }

        /** Das Haus des Schultheißen: Tisch, Stuhl, Bett, die Truhe. */
        private void mayorHouse() {
            this.house(7, -3, 13, 3, true, Direction.WEST, 0, 0.45f);
            Kit.table(this.b, 10, 0, -1, this.spruce);
            Kit.chair(this.b, 10, 0, 0, this.spruce, Direction.NORTH);
            this.b.bed(12, 0, -1, Blocks.BED.pick(DyeColor.RED), Direction.NORTH);
            Kit.chest(this.b, 12, 0, 2, Direction.WEST, ModLootTables.SITE_GHOST_VILLAGE);
            this.b.set(8, 0, 2, Blocks.BARREL.defaultBlockState());
        }

        /** Die Backstube: der Ofen aus Ziegeln mit dem Schornstein, Heu, ein Fass, ein Tisch. */
        private void bakery() {
            this.house(-13, -3, -7, 3, true, Direction.EAST, 0, 0.3f);
            this.b.set(-12, 0, 0, Blocks.SMOKER.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.EAST));
            this.b.set(-12, 0, -1, Blocks.BRICKS.defaultBlockState());
            this.b.set(-12, 0, 1, Blocks.BRICKS.defaultBlockState());
            for (int y = 1; y <= 8; y++) {
                this.b.set(-12, y, 0, Blocks.BRICKS.defaultBlockState());
            }
            this.b.set(-12, 1, -1, VillageBuilder.slab(Blocks.BRICK_SLAB, SlabType.BOTTOM));
            this.b.set(-12, 1, 1, VillageBuilder.slab(Blocks.BRICK_SLAB, SlabType.BOTTOM));
            this.b.set(-11, 0, -2, Blocks.HAY_BLOCK.defaultBlockState());
            Kit.lootBarrel(this.b, -8, 0, -2, ModLootTables.SITE_GHOST_VILLAGE);
            Kit.table(this.b, -9, 0, 2, this.spruce);
        }

        /** Die Schmiede: offen nach vorn, hinten Bruchstein; der Amboss, die Esse, der Schleifstein, der Löschtrog, eine Kette. */
        private void smithy() {
            int x0 = 6;
            int x1 = 11;
            int z0 = 5;
            int z1 = 11;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    this.b.set(x, -1, z, this.b.noise(x, 19, z) < 0.5f ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
                    for (int y = 0; y <= 6; y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
            for (int y = 0; y <= 4; y++) {
                for (int[] p : new int[][] {{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}}) {
                    if (y <= 2 || p[1] == z1) {
                        this.b.set(p[0], y, p[1], this.dark.logY());
                    }
                }
            }
            for (int x = x0 + 1; x < x1; x++) {
                for (int y = 0; y <= 2; y++) {
                    if (y < 2 || this.b.noise(x, 7, z1) > 0.3f) {
                        this.b.set(x, y, z1, this.stone(x, y, z1, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, 0.35f));
                    }
                }
            }
            for (int z = z0 + 2; z < z1; z++) {
                this.b.set(x0, 0, z, this.stone(x0, 0, z, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, 0.35f));
                this.b.set(x1, 0, z, this.stone(x1, 0, z, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, 0.35f));
            }
            // das Pultdach (nach hinten ansteigend), zum Teil herabgefallen
            for (int x = x0 - 1; x <= x1 + 1; x++) {
                for (int z = z0 - 1; z <= z1 + 1; z++) {
                    if (Kit.smooth(this.b, x, z, 2.0, 43) < 0.3) {
                        continue;
                    }
                    this.b.set(x, 3 + (z - z0 + 1) / 3, z, this.dark.stair(Direction.SOUTH, Half.BOTTOM));
                }
            }
            this.b.set(x0 + 1, 0, z0 + 1, this.dark.stair(Direction.SOUTH, Half.BOTTOM));
            this.b.set(x1 - 1, 0, z0, this.dark.slab(SlabType.BOTTOM));
            this.b.set(8, 0, 8, Blocks.DAMAGED_ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.EAST));
            this.b.set(10, 0, 10, Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.NORTH));
            this.b.set(7, 0, 10, Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR)
                    .setValue(GrindstoneBlock.FACING, Direction.EAST));
            this.b.set(10, 0, 7, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
            this.b.set(9, 3, 9, Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
            this.b.set(9, 2, 9, Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
        }

        /** Das Wohnhaus der Familie: zwei Betten (unter dem einen versteckte sich das Kind), die Truhe, ein Blumentopf. */
        private void familyHouse() {
            this.house(-12, 6, -6, 11, false, Direction.NORTH, -9, 0.4f);
            this.b.bed(-11, 0, 8, Blocks.BED.pick(DyeColor.BLUE), Direction.NORTH);
            this.b.bed(-7, 0, 9, Blocks.BED.pick(DyeColor.LIGHT_BLUE), Direction.NORTH);
            Kit.chest(this.b, -7, 0, 7, Direction.WEST, ModLootTables.SITE_GHOST_VILLAGE);
            this.b.set(-11, 0, 10, Blocks.POTTED_DEAD_BUSH.defaultBlockState());
        }

        // ---------------------------------------------------------------- Schild, Verfall, Geister

        /** Am Weg ins Dorf ein Pfosten mit dem Schild „Nebelgrund“. */
        private void signpost() {
            this.b.set(2, 0, 16, this.spruce.fence().defaultBlockState());
            BlockPos pos = this.b.world(2, 1, 16);
            if (!this.b.inside(pos)) {
                return;
            }
            this.b.set(2, 1, 16, Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
            if (this.b.level.getBlockEntity(pos) instanceof SignBlockEntity sign && sign.getLevel() != null) {
                var front = net.minecraft.world.level.block.entity.SignTextSlot.FRONT;
                sign.setText(sign.getText(front).asMutable().setLine(1, Component.translatable("sign.kingdomsatwar.ghost_village.1"))
                        .setLine(2, Component.translatable("sign.kingdomsatwar.ghost_village.2")).asImmutable(), front);
            }
        }

        /** Verdorrte Büsche, hohes Gras und ausgehöhlte Kürbisse zwischen den Ruinen. */
        private void decay() {
            int[][] pumpkins = {{4, 4, 0}, {-5, -5, 1}, {5, -6, 2}, {-4, 13, 3}};
            Direction[] faces = {Direction.SOUTH, Direction.EAST, Direction.SOUTH, Direction.NORTH};
            for (int[] p : pumpkins) {
                if (this.b.get(p[0], 0, p[1]).isAir()) {
                    this.b.set(p[0], 0, p[1], Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, faces[p[2]]));
                }
            }
            if (!this.soft) {
                return;
            }
            for (int x = -21; x <= 21; x++) {
                for (int z = -21; z <= 21; z++) {
                    if (x * x + z * z > 21 * 21 || !this.b.get(x, 0, z).isAir() || !this.b.get(x, -1, z).is(this.top.getBlock())) {
                        continue;
                    }
                    float n = this.b.noise(x, 89, z);
                    if (n < 0.04f) {
                        Kit.plant(this.b, x, 0, z, Blocks.DEAD_BUSH.defaultBlockState());
                    } else if (n < 0.2f) {
                        Kit.plant(this.b, x, 0, z, Blocks.SHORT_GRASS.defaultBlockState());
                    } else if (n < 0.24f) {
                        Kit.plant(this.b, x, 0, z, Blocks.FERN.defaultBlockState());
                    }
                }
            }
        }

        /** Die fünf Geister an ihren Plätzen. */
        private void ghosts() {
            for (int role = 0; role < VillageGhost.ROLES; role++) {
                BlockPos h = HOMES[role];
                Mob mob = Kit.mob(this.b, Ghosts.VILLAGE_GHOST.get(), h.getX(), h.getY(), h.getZ(), Direction.SOUTH);
                if (mob instanceof VillageGhost ghost) {
                    ghost.setup(role, this.b.world(h.getX(), h.getY(), h.getZ()));
                }
            }
        }

        // ---------------------------------------------------------------- Bauteile

        /** Stein, an manchen Stellen bemoost. */
        private BlockState stone(int x, int y, int z, Block normal, Block mossy, float moss) {
            return (this.b.noise(x * 7 + 3, y * 5 + 1, z * 11 + 7) < moss ? mossy : normal).defaultBlockState();
        }
    }

}
