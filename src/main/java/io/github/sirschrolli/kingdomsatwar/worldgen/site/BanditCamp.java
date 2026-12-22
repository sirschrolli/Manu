package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Räuberlager: Wegelagerer haben sich hinter einer Palisade aus angespitzten Stämmen verschanzt – ein Tor mit roten
 * Wimpeln, ein Wachgerüst mit Leiter, zwei Zelte, ein Feuer mit Sitzstämmen, Zielscheiben an Heuballen, ihre Beute in
 * Kisten und Fässern. In einem Käfig hält die Bande einen Gefangenen fest: Wer das Lager aushebt, kann ihn befreien.
 *
 * <p>Eigene Koordinaten: Mitte des Lagers bei (0, 0, 0), y = 0 ist der Boden, das Tor im Süden.
 */
final class BanditCamp {
    static final double RADIUS = 10.5;

    private BanditCamp() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        int[] span = terrain.span(x, z, 10, 5);
        if (terrain.water(x, z) || span[1] - span[0] > 4) {
            return Optional.empty();
        }
        int y = terrain.ground(x, z) + 1;
        var biome = terrain.biome(x, y, z);
        int cover = biome.is(net.minecraft.tags.BiomeTags.IS_BADLANDS) ? 3
                : biome.is(net.minecraft.world.level.biome.Biomes.DESERT) ? 1
                : biome.is(net.minecraft.world.level.biome.Biomes.SNOWY_PLAINS) || biome.is(net.minecraft.world.level.biome.Biomes.GROVE) ? 2 : 0;
        Rotation rotation = Rotation.values()[Math.floorMod((int) (seed >>> 7), 4)];
        BlockPos origin = new BlockPos(x, y, z);
        BoundingBox box = new BoundingBox(x - 13, y - 5, z - 13, x + 13, y + 13, z + 13);
        return Optional.of(new Structure.GenerationStub(origin,
                builder -> builder.addPiece(new SitePiece(SiteKind.BANDIT_CAMP, 0, origin, rotation, seed, new int[] {cover}, box))));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Camp(b, piece).build();
    }

    private static final class Camp {
        private final VillageBuilder b;
        private final SitePiece piece;

        Camp(VillageBuilder b, SitePiece piece) {
            this.b = b;
            this.piece = piece;
        }

        void build() {
            this.ground();
            this.palisade();
            this.tower();
            this.tents();
            this.fire();
            this.cage();
            this.loot();
        }

        /** Die Decke des Landes (nach dem Biom beim Planen): Gras, Sand, Schnee oder roter Sand. */
        BlockState surface() {
            return switch (this.piece.data(0)) {
                case 1 -> Blocks.SAND.defaultBlockState();
                case 2 -> Blocks.SNOW_BLOCK.defaultBlockState();
                case 3 -> Blocks.RED_SAND.defaultBlockState();
                default -> Blocks.GRASS_BLOCK.defaultBlockState();
            };
        }

        /** Festgetretener Boden im Lager, außen der Übergang ins Gelände. */
        void ground() {
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 12; z++) {
                    double r = Math.sqrt(x * x + z * z);
                    if (r > RADIUS + 1.5) {
                        continue;
                    }
                    for (int y = -1; y >= -4; y--) {
                        if (this.b.get(x, y, z).isSolidRender() && y < -1) {
                            break;
                        }
                        this.b.set(x, y, z, Blocks.DIRT.defaultBlockState());
                    }
                    float n = this.b.noise(x, 0, z);
                    // die Decke des Landes (Gras, Sand, Schnee …) bleibt, im Lager festgetreten
                    BlockState cover = this.surface();
                    boolean sandy = cover.is(net.minecraft.tags.BlockTags.SAND);
                    this.b.set(x, -1, z, r > RADIUS ? cover : n < 0.3f ? (sandy ? Blocks.SMOOTH_SANDSTONE.defaultBlockState()
                            : Blocks.COARSE_DIRT.defaultBlockState())
                            : n < 0.55f ? (sandy ? Blocks.SANDSTONE.defaultBlockState() : Blocks.DIRT_PATH.defaultBlockState())
                            : n < 0.7f ? Blocks.GRAVEL.defaultBlockState() : cover);
                    for (int y = 0; y <= 9; y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }

        /** Palisade aus senkrechten Stämmen mit angespitzten Enden (Zäune), das Tor im Süden mit Wimpeln. */
        void palisade() {
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 12; z++) {
                    double r = Math.sqrt(x * x + z * z);
                    if (r < RADIUS - 0.5 || r >= RADIUS + 0.5) {
                        continue;
                    }
                    if (z > 0 && Math.abs(x) <= 1) {
                        continue;   // Tor
                    }
                    // jeder Stamm anders lang, dazwischen dunkle und geschälte – keine glatte Wand (seit 1.0 Beta 17)
                    float n = this.b.noise(x, 5, z);
                    float sort = this.b.noise(x, 6, z);
                    int h = n < 0.2f ? 2 : n < 0.6f ? 3 : n < 0.88f ? 4 : 5;
                    net.minecraft.world.level.block.Block stem = sort < 0.55f ? Blocks.SPRUCE_LOG : sort < 0.85f ? Blocks.DARK_OAK_LOG : Blocks.STRIPPED_SPRUCE_LOG;
                    Zier.fuss(this.b, x, -2, z, 5, Zier.rein(Blocks.SPRUCE_LOG));
                    for (int y = 0; y < h; y++) {
                        this.b.set(x, y, z, y == 0 ? Blocks.SPRUCE_LOG : stem);
                    }
                    this.b.set(x, h, z, stem == Blocks.DARK_OAK_LOG ? Blocks.DARK_OAK_FENCE : Blocks.SPRUCE_FENCE);
                }
            }
            this.walkway();
            this.gate((int) Math.round(RADIUS));
        }

        /** Hinter der Palisade ein schmaler Wehrgang aus Brettern auf Streben (nicht am Tor, am Wachgerüst und am Käfig); draußen spitze Pfähle. */
        void walkway() {
            for (int x = -13; x <= 13; x++) {
                for (int z = -13; z <= 13; z++) {
                    double r = Math.sqrt(x * x + z * z);
                    if (r >= RADIUS - 1.5 && r < RADIUS - 0.5 && z > -4 && x < 0 && Math.abs(x) > 4) {
                        this.b.set(x, 2, z, VillageBuilder.slab(this.b.chance(x, 7, z, 0.3f) ? Blocks.DARK_OAK_SLAB : Blocks.SPRUCE_SLAB, SlabType.TOP));
                        if (Math.floorMod(x + z, 3) == 0) {
                            this.b.set(x, 0, z, Blocks.SPRUCE_FENCE);
                            this.b.set(x, 1, z, Blocks.SPRUCE_FENCE);
                        }
                    }
                    if (r >= RADIUS + 1.2 && r < RADIUS + 2.4 && !(z > 0 && Math.abs(x) <= 3) && this.b.chance(x, 8, z, 0.16f)) {
                        int y = Kit.groundAt(this.b, x, z, 5);
                        if (y != Integer.MIN_VALUE && this.b.get(x, y, z).canBeReplaced()) {
                            this.b.set(x, y, z, Blocks.STRIPPED_SPRUCE_LOG);
                            this.b.set(x, y + 1, z, Blocks.SPRUCE_FENCE);
                        }
                    }
                }
            }
        }

        /** Das Tor: zwei starke Pfosten mit Schädeln, darüber ein Wehrgang mit Brüstung und einem Bretterdach, daran rote Banner; unten ein halb offener Flügel. */
        void gate(int gz) {
            for (int x : new int[] {-2, 2}) {
                for (int z = gz - 1; z <= gz; z++) {
                    for (int y = 0; y <= 4; y++) {
                        this.b.set(x, y, z, Blocks.DARK_OAK_LOG);
                    }
                    this.b.set(x, 5, z, Blocks.SPRUCE_FENCE);
                    this.b.set(x, 6, z, Blocks.SPRUCE_FENCE);
                }
                this.b.set(x, 3, gz + 1, Blocks.WALL_BANNER.pick(DyeColor.RED).defaultBlockState()
                        .setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, Direction.SOUTH));
                this.b.set(x + Integer.signum(x), 4, gz, Blocks.SPRUCE_FENCE);
                this.b.set(x + Integer.signum(x), 5, gz, Blocks.SKELETON_SKULL.defaultBlockState().setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, 0));
            }
            for (int x = -2; x <= 2; x++) {
                for (int z = gz - 1; z <= gz; z++) {
                    this.b.set(x, 4, z, Math.abs(x) == 2 ? Blocks.DARK_OAK_LOG.defaultBlockState()
                            : Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                }
                if (Math.abs(x) <= 1) {
                    this.b.set(x, 5, gz, Blocks.SPRUCE_FENCE);
                }
            }
            // das Dach: Bretter, vorn und hinten übergehend, mit First quer zum Tor
            for (int x = -3; x <= 3; x++) {
                this.b.set(x, 7, gz - 2, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, Half.BOTTOM));
                this.b.set(x, 7, gz + 1, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH, Half.BOTTOM));
                this.b.set(x, 8, gz - 1, VillageBuilder.stairs(x % 2 == 0 ? Blocks.DARK_OAK_STAIRS : Blocks.SPRUCE_STAIRS, Direction.SOUTH, Half.BOTTOM));
                this.b.set(x, 8, gz, VillageBuilder.stairs(x % 3 == 0 ? Blocks.SPRUCE_STAIRS : Blocks.DARK_OAK_STAIRS, Direction.NORTH, Half.BOTTOM));
                this.b.set(x, 7, gz - 1, Blocks.SPRUCE_PLANKS);
                this.b.set(x, 7, gz, Blocks.SPRUCE_PLANKS);
            }
            this.b.set(-1, 0, gz - 1, Blocks.SPRUCE_FENCE);
            this.b.set(-1, 1, gz - 1, Blocks.SPRUCE_FENCE);
            this.b.set(-1, 2, gz - 1, Blocks.SPRUCE_FENCE);
            this.b.hangingLantern(0, 3, gz, Blocks.LANTERN);
        }

        /** Das Wachgerüst im Nordwesten: vier Pfosten, eine Plattform mit Brüstung, eine Leiter. */
        void tower() {
            int cx = -6;
            int cz = -5;
            for (int[] c : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
                for (int y = 0; y <= 5; y++) {
                    this.b.set(cx + c[0], y, cz + c[1], Blocks.SPRUCE_LOG.defaultBlockState());
                }
                this.b.set(cx + c[0], 6, cz + c[1], Blocks.SPRUCE_FENCE);
                this.b.set(cx + c[0], 7, cz + c[1], Blocks.SPRUCE_FENCE);
            }
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    this.b.set(cx + x, 5, cz + z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                    if (Math.abs(x) == 1 || Math.abs(z) == 1) {
                        if (!(Math.abs(x) == 1 && Math.abs(z) == 1)) {
                            this.b.set(cx + x, 6, cz + z, Blocks.SPRUCE_FENCE);
                        }
                    }
                    this.b.set(cx + x, 8, cz + z, Blocks.SPRUCE_PLANKS);
                }
            }
            // ein spitzes Zeltdach mit Überstand, obenauf ein Wimpel (seit 1.0 Beta 17; vorher lag dort nur ein Brett)
            int top = this.b.hipRoof(cx - 2, cz - 2, cx + 2, cz + 2, 8, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS.defaultBlockState());
            this.b.set(cx, top + 1, cz, Blocks.SPRUCE_FENCE);
            this.b.set(cx, top + 2, cz, Blocks.BANNER.pick(DyeColor.RED));
            // Kopfbänder unter der Bühne
            for (int[] c : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
                this.b.set(cx, 4, cz - 1, Blocks.SPRUCE_FENCE);
                this.b.set(cx + c[0] * 2, 4, cz + c[1], VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, c[0] < 0 ? Direction.EAST : Direction.WEST, Half.TOP));
                this.b.set(cx + c[0] * 2, 5, cz + c[1], VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
            }
            this.b.set(cx, 6, cz + 1, Blocks.AIR.defaultBlockState());
            this.b.set(cx, 5, cz + 1, Blocks.AIR.defaultBlockState());
            // bis an die Bühne (die oberste Sprosse vor der Luke hätte keinen Halt)
            for (int y = 0; y <= 4; y++) {
                this.b.set(cx, y, cz + 2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            }
            this.b.set(cx, 0, cz + 1, Blocks.SPRUCE_PLANKS.defaultBlockState());
            for (int y = 1; y <= 4; y++) {
                this.b.set(cx, y, cz + 1, Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
            this.b.set(cx, 7, cz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }

        /** Zwei Zelte aus Wolle (dunkel und braun) im Osten. */
        void tents() {
            this.tent(5, -5, DyeColor.BROWN, DyeColor.GRAY);
            this.tent(6, 2, DyeColor.GREEN, DyeColor.BROWN);
        }

        void tent(int cx, int cz, DyeColor a, DyeColor c) {
            Lager.zelt(this.b, cx, 0, cz - 2, cz + 1, 2, a, c, Kit.spruce(), 0.04f);
            this.b.set(cx, 0, cz - 1, Blocks.CARPET.pick(DyeColor.RED));
            this.b.set(cx, 0, cz, Blocks.CARPET.pick(DyeColor.RED));
            this.b.set(cx - 1, 0, cz - 1, Blocks.HAY_BLOCK);
        }

        /** Das Feuer in der Mitte mit Sitzstämmen; Zielscheiben an Heuballen. */
        void fire() {
            this.b.set(0, 0, 0, Blocks.CAMPFIRE);
            Lager.steinkreis(this.b, 0, 0, 0, Zier.bruchstein(29), Blocks.COBBLESTONE_SLAB);
            Lager.kochstelle(this.b, 0, 0, 0, Direction.EAST, Kit.spruce(), Kit.s(Blocks.CAULDRON));
            this.b.set(0, 0, 2, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.set(-1, 0, 2, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.set(1, 0, -3, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.set(0, 0, -3, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            for (int x : new int[] {-8, -7}) {
                this.b.set(x, 0, 3, Blocks.HAY_BLOCK);
                this.b.set(x, 1, 3, Blocks.TARGET);
            }
            this.b.set(-3, 0, 6, Blocks.GRINDSTONE.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.GrindstoneBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
            this.b.set(3, 0, 6, Blocks.SPRUCE_FENCE);
            this.b.set(3, 1, 6, Blocks.LANTERN);
        }

        /** Ein Käfig aus Gitterstäben mit einem gefangenen Bewohner. */
        void cage() {
            int cx = -2;
            int cz = -8;
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    boolean edge = Math.abs(x) == 1 || Math.abs(z) == 1;
                    for (int y = 0; y <= 2; y++) {
                        if (edge) {
                            this.b.set(cx + x, y, cz + z, Blocks.IRON_BARS);
                        }
                    }
                    this.b.set(cx + x, 3, cz + z, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
                }
            }
            this.b.set(cx, 0, cz, Blocks.CARPET.pick(DyeColor.YELLOW));
            BlockPos pos = this.b.world(cx, 0, cz);
            if (this.b.inside(pos)) {
                VillagerEntity captive = ModEntities.VILLAGER.get().create(this.b.level.getLevel(), EntitySpawnReason.STRUCTURE);
                if (captive != null) {
                    long seed = this.piece.seed();
                    VillageProfession[] professions = VillageProfession.values();
                    captive.setup(professions[Math.floorMod((int) (seed >>> 3), professions.length)], Math.floorMod((int) (seed >>> 9), 4),
                            io.github.sirschrolli.kingdomsatwar.economy.town.TownNames.citizen(net.minecraft.util.RandomSource.create(seed),
                                    (seed & 1) == 0), null, "", null, null, seed);
                    captive.setPersistenceRequired();
                    captive.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0f, 0.0f);
                    this.b.spawn(captive);
                }
            }
        }

        /** Die Beute der Bande: eine Kiste und Fässer neben dem Wachgerüst. */
        void loot() {
            this.b.chest(-8, 0, -2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), ModLootTables.SITE_BANDIT_CAMP);
            this.b.set(-8, 0, -1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            this.b.set(-7, 0, -1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            this.b.set(-8, 1, -1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            this.b.set(4, 0, -8, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH, Half.BOTTOM));
        }
    }
}
