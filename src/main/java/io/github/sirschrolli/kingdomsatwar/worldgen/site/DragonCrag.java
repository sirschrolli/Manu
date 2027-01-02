package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.CoinPileBlock;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildLairBlockEntity;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.DragonWilds;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.overworld.OverworldBiomes;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Drachenfels (seit 2.0): der Hort eines wilden Drachen. Sieben Felskrallen, hinten über zwanzig Blöcke hoch, krümmen sich um ein Nest aus Stämmen und Knochen,
 * oben offen, damit er hinaus- und heimfliegen kann. In der Mitte liegt sein Gold, darauf schläft er; dahinter, im Fels, eine Nische mit seinen Schätzen, und
 * manchmal ein Ei. Vorn führt ein Weg hinauf, zwischen Stoßzähnen hindurch, die einmal einem anderen gehörten.
 *
 * <p>Der Fels sieht aus wie sein Herr: schwarzer Stein mit Glut, Gletschereis, Sturmstein mit Blitzableitern, Wurzeln, Schichtgestein, Prismarin, Amethyst, blankes Bein –
 * und beim zweiköpfigen links Feuer, rechts Eis. Wer hier haust, entscheidet die Landschaft ({@link #breedFor}).
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste freie Block über dem Boden in der Mitte, das Nest liegt auf {@link #FLOOR}; der Weg kommt von vorn (+z).
 */
public final class DragonCrag {
    /** Auf dieser Höhe steht man im Nest. */
    static final int FLOOR = 4;
    /** Bis hierhin reichen Schutt und verbrannte Erde. */
    static final int REACH = 29;
    private static final int TOP = 31;
    private static final int CLAWS = 7;
    /** Halber Winkel der Lücke vorn, durch die der Weg führt. */
    private static final double GAP = 0.80;
    /** Der Kern liegt zwei Blöcke unter dem Nestboden; der Drache schläft vier Blöcke darüber auf dem Gold. */
    static final BlockPos CORE = new BlockPos(0, FLOOR - 2, -1);
    static final int ABOVE = 4;
    static final BlockPos EGG = new BlockPos(5, FLOOR + 1, -6);
    static final BlockPos NICHE = new BlockPos(0, FLOOR, -14);

    private DragonCrag() {}

    // =====================================================================================
    // Planen
    // =====================================================================================

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 17, 15);
        if (origin == null) {
            return Optional.empty();
        }
        // der Weg führt dort hinauf, wo das Land am tiefsten liegt
        Rotation best = Kit.rotation(seed);
        int lowest = Integer.MAX_VALUE;
        for (Rotation r : Rotation.values()) {
            BlockPos front = origin.offset(new BlockPos(0, 0, 24).rotate(r));
            int g = terrain.ground(front.getX(), front.getZ()) + (terrain.water(front.getX(), front.getZ()) ? 40 : 0) + (r == best ? -1 : 0);
            if (g < lowest) {
                lowest = g;
                best = r;
            }
        }
        int mixed = Math.floorMod((int) (seed >>> 21), 100);
        DragonBreed breed = mixed < 6 ? DragonBreed.CRYSTAL : mixed < 12 ? DragonBreed.BONE : mixed < 17 ? DragonBreed.TWIN
                : breedFor(terrain.biome(origin.getX(), origin.getY(), origin.getZ()), Math.floorMod((int) (seed >>> 33), 100));
        int[] data = {breed.ordinal(), Math.floorMod((int) (seed >>> 13), 100) < 30 ? 1 : 0, Math.floorMod((int) (seed >>> 5), 100) < 25 ? 1 : 0, 0, 0, 0, 0, 0, 0};
        for (int i = 0; i < SPOTS.length; i++) {
            BlockPos at = origin.offset(new BlockPos(SPOTS[i][0], 0, SPOTS[i][1]).rotate(best));
            data[3 + i] = Mth.clamp(terrain.ground(at.getX(), at.getZ()) + 1 - origin.getY(), -14, 14);
        }
        return Kit.stub(piece(origin, best, seed, data));
    }

    /** Wo der Schädel und die toten Bäume stehen (ihre Höhe wird beim Planen gemerkt, damit sie über Chunkgrenzen hinweg passen). */
    private static final int[][] SPOTS = {{10, 19}, {-24, 6}, {23, 4}, {-19, -17}, {20, -16}, {-16, 21}};

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed, int[] data) {
        return new SitePiece(SiteKind.DRAGON_CRAG, 0, origin, rotation, seed, data, SitePiece.box(origin, rotation, -REACH - 2, -20, -REACH - 2, REACH + 2, TOP, REACH + 2));
    }

    /** Zum Ansehen und für Tests: der Hort dieses Drachen auf ebenem Boden. */
    public static SitePiece sample(BlockPos origin, DragonBreed breed, boolean elder, boolean egg) {
        return piece(origin, Rotation.NONE, 0xD7A6L + breed.ordinal() * 7919L, new int[] {breed.ordinal(), elder ? 1 : 0, egg ? 1 : 0, 0, 0, 0, 0, 0, 0});
    }

    /** Wer in dieser Landschaft haust ({@code roll}: 0 bis 99). */
    static DragonBreed breedFor(Holder<Biome> biome, int roll) {
        if (biome.is(OverworldBiomes.ASH_FIELDS)) {
            return DragonBreed.FIRE;
        }
        if (biome.value().getBaseTemperature() < 0.16f || biome.is(Biomes.ICE_SPIKES) || biome.is(Biomes.SNOWY_PLAINS)) {
            return roll < 78 ? DragonBreed.ICE : DragonBreed.LIGHTNING;
        }
        if (biome.is(BiomeTags.IS_BADLANDS) || biome.is(BiomeTags.IS_SAVANNA) || biome.is(Biomes.DESERT)) {
            return roll < 62 ? DragonBreed.FIRE : DragonBreed.EARTH;
        }
        if (biome.is(BiomeTags.IS_JUNGLE) || biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA)) {
            return roll < 80 ? DragonBreed.NATURE : DragonBreed.EARTH;
        }
        if (biome.is(BiomeTags.IS_BEACH) || biome.is(Biomes.STONY_SHORE) || biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP)) {
            return DragonBreed.WATER;
        }
        if (biome.is(BiomeTags.IS_HILL) || biome.is(BiomeTags.IS_MOUNTAIN)) {
            return roll < 55 ? DragonBreed.LIGHTNING : roll < 85 ? DragonBreed.EARTH : DragonBreed.ICE;
        }
        return DragonBreed.EARTH;
    }

    static DragonBreed breed(SitePiece piece) {
        return DragonBreed.values()[Mth.clamp(piece.data(0), 0, DragonBreed.values().length - 1)];
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Builder(b, piece).build();
    }

    // =====================================================================================
    // Woraus der Fels ist
    // =====================================================================================

    /** Baustoffe eines Horts: der Fels, seine Spitzen, was oben auf ihm liegt, der Boden ringsum, der Weg, die Streu im Nest, die Äste, und ein Licht. */
    private record Look(Zier.Stoff rock, Zier.Stoff tip, Zier.Stoff cap, float capped, Zier.Stoff soil, Zier.Stoff path, Zier.Stoff litter, Zier.Stoff twigs, BlockState light) {}

    private static Zier.Teil part(Block block, float share) {
        return Zier.teil(block, share);
    }

    /** Stämme, mal so, mal so gedreht. */
    private static Zier.Stoff logs(Block log, float bones) {
        return (b, x, y, z) -> {
            float n = b.noise(x * 3, y * 7 + 5, z * 5);
            Direction.Axis axis = n < 0.45f ? Direction.Axis.X : n < 0.9f ? Direction.Axis.Z : Direction.Axis.Y;
            Block block = b.noise(x * 7 + 1, y * 3, z * 3) < bones ? Blocks.BONE_BLOCK : log;
            return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
        };
    }

    private static Look look(DragonBreed breed) {
        return switch (breed) {
            case ICE -> {
                Block glacier = Kit.mod("glacier_ice", Blocks.PACKED_ICE);
                yield new Look(Zier.mischung(21, Blocks.PACKED_ICE, part(glacier, 0.34f), part(Blocks.SNOW_BLOCK, 0.18f), part(Blocks.CALCITE, 0.14f)),
                        Zier.mischung(22, Blocks.BLUE_ICE, part(glacier, 0.34f), part(Kit.mod("frost_crystal", Blocks.BLUE_ICE), 0.22f)), Zier.rein(Blocks.SNOW_BLOCK), 0.85f,
                        Zier.mischung(24, Blocks.SNOW_BLOCK, part(Blocks.PACKED_ICE, 0.18f), part(Blocks.GRAVEL, 0.16f)),
                        Zier.mischung(25, Blocks.GRAVEL, part(Blocks.SNOW_BLOCK, 0.3f), part(Blocks.PACKED_ICE, 0.16f)),
                        Zier.mischung(26, Blocks.SNOW_BLOCK, part(Blocks.CALCITE, 0.3f)), logs(Blocks.STRIPPED_SPRUCE_LOG, 0.28f), Kit.s(Kit.mod("frost_crystal", Blocks.SEA_LANTERN)));
            }
            case LIGHTNING -> {
                Block stone = Kit.mod("stormstone", Blocks.TUFF);
                Block charged = Kit.mod("charged_stormstone", Blocks.TUFF);
                yield new Look(Zier.mischung(31, stone, part(Kit.mod("cobbled_stormstone", Blocks.TUFF), 0.32f), part(Blocks.DEEPSLATE, 0.2f), part(charged, 0.05f)),
                        Zier.mischung(32, stone, part(charged, 0.26f), part(Kit.mod("storm_crystal", Blocks.TUFF), 0.14f)), Zier.rein(Kit.mod("cobbled_stormstone", Blocks.TUFF)), 0.3f,
                        Zier.mischung(34, Blocks.GRAVEL, part(Blocks.TUFF, 0.3f), part(Blocks.COARSE_DIRT, 0.25f)),
                        Zier.mischung(35, Blocks.TUFF, part(Blocks.GRAVEL, 0.36f)), Zier.mischung(36, Blocks.COARSE_DIRT, part(Blocks.GRAVEL, 0.3f)),
                        logs(Blocks.DARK_OAK_LOG, 0.22f), Kit.s(charged));
            }
            case NATURE -> new Look(Zier.mischung(41, Blocks.JUNGLE_WOOD, part(Blocks.MOSS_BLOCK, 0.32f), part(Blocks.MANGROVE_WOOD, 0.26f)),
                    Zier.mischung(42, Blocks.JUNGLE_WOOD, part(Blocks.MOSS_BLOCK, 0.4f)), Zier.rein(Blocks.MOSS_BLOCK), 0.8f,
                    Zier.mischung(44, Blocks.PODZOL, part(Blocks.MOSS_BLOCK, 0.4f), part(Blocks.ROOTED_DIRT, 0.2f)),
                    Zier.mischung(45, Blocks.ROOTED_DIRT, part(Blocks.COARSE_DIRT, 0.3f), part(Blocks.MOSS_BLOCK, 0.2f)),
                    Zier.mischung(46, Blocks.MOSS_BLOCK, part(Blocks.HAY_BLOCK, 0.18f), part(Blocks.PODZOL, 0.2f)), logs(Blocks.JUNGLE_LOG, 0.14f), Kit.s(Blocks.SHROOMLIGHT));
            case EARTH -> new Look((b, x, y, z) -> {
                // Schichtgestein, die Lagen leicht gewellt
                int band = Math.floorMod(y + (int) Math.round(Kit.smooth(b, x, z, 6.0, 51) * 3.0), 7);
                return switch (band) {
                    case 0, 1 -> Kit.s(Blocks.GRANITE);
                    case 2 -> Kit.s(b.noise(x, y, z) < 0.12f ? Blocks.RAW_COPPER_BLOCK : Blocks.DYED_TERRACOTTA.pick(DyeColor.BROWN));
                    case 3, 4 -> Kit.s(Blocks.DRIPSTONE_BLOCK);
                    case 5 -> Kit.s(Blocks.PACKED_MUD);
                    default -> Kit.s(b.noise(x, y, z) < 0.1f ? Blocks.GOLD_ORE : Blocks.STONE);
                };
            }, Zier.mischung(52, Blocks.DRIPSTONE_BLOCK, part(Blocks.GRANITE, 0.3f)), Zier.rein(Blocks.COARSE_DIRT), 0.35f,
                    Zier.mischung(54, Blocks.COARSE_DIRT, part(Blocks.PACKED_MUD, 0.3f), part(Blocks.GRAVEL, 0.22f)),
                    Zier.mischung(55, Blocks.PACKED_MUD, part(Blocks.COARSE_DIRT, 0.36f)), Zier.mischung(56, Blocks.COARSE_DIRT, part(Blocks.PACKED_MUD, 0.3f)),
                    logs(Blocks.ACACIA_LOG, 0.24f), Kit.s(Kit.mod("amber_crystal", Blocks.OCHRE_FROGLIGHT)));
            case WATER -> new Look(Zier.mischung(61, Blocks.PRISMARINE, part(Blocks.DARK_PRISMARINE, 0.32f), part(Blocks.STONE, 0.2f)),
                    Zier.mischung(62, Blocks.DARK_PRISMARINE, part(Blocks.PRISMARINE_BRICKS, 0.24f), part(Blocks.SEA_LANTERN, 0.05f)), Zier.rein(Blocks.PRISMARINE), 0.3f,
                    Zier.mischung(64, Blocks.GRAVEL, part(Blocks.CLAY, 0.2f), part(Blocks.SAND, 0.36f)),
                    Zier.mischung(65, Blocks.GRAVEL, part(Blocks.PRISMARINE, 0.2f)), Zier.mischung(66, Blocks.WET_SPONGE, part(Blocks.CLAY, 0.4f), part(Blocks.SAND, 0.3f)),
                    logs(Blocks.STRIPPED_OAK_LOG, 0.3f), Kit.s(Blocks.SEA_LANTERN));
            case CRYSTAL -> new Look(Zier.mischung(71, Blocks.CALCITE, part(Blocks.AMETHYST_BLOCK, 0.4f), part(Blocks.SMOOTH_BASALT, 0.2f)),
                    Zier.mischung(72, Blocks.AMETHYST_BLOCK, part(Blocks.CALCITE, 0.12f)), Zier.rein(Blocks.AMETHYST_BLOCK), 0.4f,
                    Zier.mischung(74, Blocks.CALCITE, part(Blocks.GRAVEL, 0.3f), part(Blocks.SMOOTH_BASALT, 0.24f)),
                    Zier.mischung(75, Blocks.CALCITE, part(Blocks.GRAVEL, 0.3f)), Zier.mischung(76, Blocks.CALCITE, part(Blocks.AMETHYST_BLOCK, 0.26f)),
                    logs(Blocks.STRIPPED_CHERRY_LOG, 0.24f), Kit.s(Blocks.PEARLESCENT_FROGLIGHT));
            case BONE -> new Look((b, x, y, z) -> Zier.fleck(b, x, y, z, 2.6, 81) < 0.12f ? Kit.s(Blocks.CALCITE)
                    : Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y),
                    Zier.mischung(82, Blocks.CALCITE, part(Blocks.SMOOTH_QUARTZ, 0.4f)), Zier.rein(Blocks.CALCITE), 0.12f,
                    Zier.mischung(84, Blocks.SOUL_SOIL, part(Blocks.SOUL_SAND, 0.34f), part(Blocks.GRAVEL, 0.2f)),
                    Zier.mischung(85, Blocks.SOUL_SOIL, part(Blocks.GRAVEL, 0.3f)), Zier.mischung(86, Blocks.SOUL_SOIL, part(Blocks.BONE_BLOCK, 0.2f)),
                    logs(Blocks.BONE_BLOCK, 0.0f), Kit.s(Blocks.VERDANT_FROGLIGHT));
            default -> {
                Block rock = Kit.mod("volcanic_rock", Blocks.SMOOTH_BASALT);
                Block glow = Kit.mod("glowing_volcanic_rock", Blocks.MAGMA_BLOCK);
                Block ash = Kit.mod("ash_block", Blocks.GRAVEL);
                yield new Look(Zier.mischung(11, rock, part(Blocks.BLACKSTONE, 0.34f), part(Kit.mod("cobbled_volcanic_rock", Blocks.BLACKSTONE), 0.24f), part(glow, 0.05f)),
                        Zier.mischung(12, Blocks.BLACKSTONE, part(glow, 0.26f), part(Blocks.MAGMA_BLOCK, 0.12f)), Zier.rein(ash), 0.35f,
                        Zier.mischung(14, Blocks.COARSE_DIRT, part(ash, 0.34f), part(Blocks.GRAVEL, 0.2f), part(Blocks.BLACKSTONE, 0.12f)),
                        Zier.mischung(15, Blocks.GRAVEL, part(Blocks.COARSE_DIRT, 0.3f), part(ash, 0.24f)), Zier.mischung(16, ash, part(Blocks.COARSE_DIRT, 0.34f)),
                        logs(Kit.mod("charred_log", Blocks.DARK_OAK_LOG), 0.2f), Kit.s(glow));
            }
        };
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static final class Builder {
        private final VillageBuilder b;
        private final SitePiece piece;
        private final DragonBreed breed;
        private final Look left;
        private final Look right;
        /** Was von den Krallen in diesem Abschnitt steht: Stelle und Nummer der Kralle. */
        private final Map<Long, Integer> stone = new HashMap<>();

        Builder(VillageBuilder b, SitePiece piece) {
            this.b = b;
            this.piece = piece;
            this.breed = breed(piece);
            this.left = look(this.breed == DragonBreed.TWIN ? DragonBreed.FIRE : this.breed);
            this.right = this.breed == DragonBreed.TWIN ? look(DragonBreed.ICE) : this.left;
        }

        void build() {
            this.ground();
            for (int i = 0; i < CLAWS; i++) {
                this.claw(i);
            }
            this.caps();
            this.niche();
            this.nest();
            this.hoard();
            this.gate();
            this.trees();
            this.trimmings();
            this.core();
        }

        /** Welche Hälfte: beim zweiköpfigen links Feuer, rechts Eis. */
        private Look at(int x) {
            return x < 0 ? this.left : this.right;
        }

        private float roll(int a, int salt) {
            return this.b.noise(a * 31 + 7, salt, a * 17 - 3);
        }

        private static double smoothstep(double lo, double hi, double v) {
            double t = Mth.clamp((v - lo) / (hi - lo), 0.0, 1.0);
            return t * t * (3.0 - 2.0 * t);
        }

        /** Wie weit hinten eine Richtung liegt: 0 vorn am Weg, 1 hinten am höchsten Fels. */
        private static double rear(double angle) {
            return (1.0 - Math.cos(angle)) / 2.0;
        }

        /** Die Oberfläche des Felssockels (erste freie Höhe): das Nest, ringsum ein Wall, außen steil hinab, vorn der Weg. */
        private double height(int x, int z, double d, double angle) {
            double rough = (Kit.smooth(this.b, x, z, 4.0, 91) - 0.5) * 2.4;
            if (d < 10.4) {
                return FLOOR;
            }
            double back = smoothstep(0.75, 2.0, Math.abs(angle));
            double wall = FLOOR + 1.0 + back * 4.2 * (0.55 + Kit.smooth(this.b, x, z, 3.0, 92) * 0.9);
            double dd = d + rough * 0.5;
            double steep = dd < 14.4 ? FLOOR + (wall - FLOOR) * smoothstep(10.4, 11.8, dd) : wall - (dd - 14.4) * 1.25 + rough * 0.6;
            double ramp = FLOOR - (d - 9.6) * 0.36;
            double front = 1.0 - smoothstep(0.30, 0.52, Math.abs(angle));
            return steep + (ramp - steep) * front;
        }

        private boolean onPath(int x, int z) {
            return z > 8 && z < 27 && Math.abs(x + 1.4 * Math.sin(z * 0.32)) < 2.3 + this.b.noise(x, 93, z) * 0.9;
        }

        private void ground() {
            for (int x = -REACH; x <= REACH; x++) {
                for (int z = -REACH; z <= REACH; z++) {
                    if (!this.b.here(x, 0, z)) {
                        continue;
                    }
                    double d = Math.sqrt(x * x + z * z);
                    if (d > REACH) {
                        continue;
                    }
                    int g = Kit.groundAt(this.b, x, z, 26);
                    if (g == Integer.MIN_VALUE) {
                        g = -20;
                    }
                    double angle = Math.atan2(x, z);
                    Look look = this.at(x);
                    int h = (int) Math.round(this.height(x, z, d, angle));
                    boolean path = this.onPath(x, z);
                    boolean open = d < 11.0 || path && d < 22.0;
                    int top = Math.max(g, -20);
                    if (h > g || open) {
                        top = h;
                        for (int y = Math.min(g, h) - 3; y < h; y++) {
                            this.b.set(x, y, z, (y >= h - 1 ? d < 10.4 ? look.litter : path ? look.path : look.rock : look.rock).at(this.b, x, y, z));
                        }
                    } else if (path) {
                        this.b.set(x, g - 1, z, look.path.at(this.b, x, g - 1, z));
                    } else if (Zier.fleck(this.b, x, 0, z, 3.8, 94) < 0.86 * Math.min(1.0, (REACH - d) / 9.0)) {
                        BlockState old = this.b.get(x, g - 1, z);
                        if (Zier.erde(old) || old.is(BlockTags.BASE_STONE_OVERWORLD)) {
                            this.b.set(x, g - 1, z, look.soil.at(this.b, x, g - 1, z));
                        }
                    }
                    // darüber frei: im Nest alles, ringsum was wächst
                    for (int y = top; y <= TOP - 1; y++) {
                        BlockState old = this.b.get(x, y, z);
                        if (!old.isAir() && (open || d < 21.0 && (old.is(BlockTags.LOGS) || old.is(BlockTags.LEAVES) || old.is(BlockTags.REPLACEABLE) || old.is(BlockTags.FLOWERS)))) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
        }

        /** Richtung der Kralle Nummer {@code i} (0 und 6 stehen vorn am Weg, 3 ganz hinten). */
        private double angle(int i) {
            return GAP + (Math.PI * 2.0 - 2.0 * GAP) * i / (CLAWS - 1) + (this.roll(i, 101) - 0.5) * 0.14;
        }

        private static double[] around(double angle, double out, double along, double y) {
            return new double[] {Math.sin(angle) * out + Math.cos(angle) * along, y, Math.cos(angle) * out - Math.sin(angle) * along};
        }

        /** Wie hoch die Kralle ragt. */
        private double tall(int i) {
            return 13.0 + 11.5 * Math.pow(rear(this.angle(i)), 0.8) + (this.roll(i, 102) - 0.5) * 3.0;
        }

        private double[][] spine(int i) {
            double a = this.angle(i);
            double back = rear(a);
            double tall = this.tall(i);
            double out = 13.3 + back * 1.0;
            double lean = 3.4 + back * 2.5;
            double swirl = 1.6 + this.roll(i, 103) * 1.6;
            return Gerippe.kurve(9, around(a, out - 0.6, 0.0, -5.0), around(a, out + 1.5, 0.2, FLOOR + tall * 0.22), around(a, out + 0.6, 0.9, FLOOR + tall * 0.62),
                    around(a, out - lean, swirl + 0.9, FLOOR + tall));
        }

        /** Eine Felskralle: unten dick, nach oben schmal, zur Mitte gekrümmt; Simse und Kerben, die Spitze aus anderem Stein. */
        private void claw(int i) {
            double[][] spine = this.spine(i);
            double thick = 2.7 + 1.6 * rear(this.angle(i));
            double tall = FLOOR + this.tall(i);
            for (int k = 0; k < spine.length; k++) {
                double t = k / (double) (spine.length - 1);
                double r = thick * (1.0 - 0.88 * Math.pow(t, 1.25)) + 0.35;
                double cx = spine[k][0];
                double cy = spine[k][1];
                double cz = spine[k][2];
                int R = (int) Math.ceil(r * 1.3);
                for (int x = (int) Math.floor(cx - R); x <= Math.ceil(cx + R); x++) {
                    for (int z = (int) Math.floor(cz - R); z <= Math.ceil(cz + R); z++) {
                        if (!this.b.here(x, 0, z)) {
                            continue;
                        }
                        for (int y = (int) Math.floor(cy - R); y <= Math.ceil(cy + R); y++) {
                            double q = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy) * 0.55 + (z - cz) * (z - cz));
                            double rough = 1.0 + (Zier.fleck(this.b, x, y, z, 2.7, 110 + i) - 0.5) * 0.36 + (Math.floorMod(y + i * 3, 5) == 0 ? 0.12 : 0.0);
                            if (q <= r * rough) {
                                long key = BlockPos.asLong(x, y, z);
                                if (this.stone.putIfAbsent(key, i) == null) {
                                    boolean tip = y > tall * 0.70 + this.b.noise(x, 120, z) * 3.0;
                                    this.b.set(x, y, z, (tip ? this.at(x).tip : this.at(x).rock).at(this.b, x, y, z));
                                }
                            }
                        }
                    }
                }
            }
        }

        private boolean ours(int x, int y, int z) {
            return this.stone.containsKey(BlockPos.asLong(x, y, z));
        }

        /** Oben auf den Simsen liegt Schnee, Asche oder Moos. */
        private void caps() {
            for (long key : this.stone.keySet()) {
                int x = BlockPos.getX(key);
                int y = BlockPos.getY(key);
                int z = BlockPos.getZ(key);
                if (y > FLOOR && !this.ours(x, y + 1, z) && this.b.get(x, y + 1, z).isAir() && this.b.noise(x, 130, z) < this.at(x).capped) {
                    this.b.set(x, y, z, this.at(x).cap.at(this.b, x, y, z));
                }
            }
        }

        /** Hinten im höchsten Fels: eine Nische mit der Truhe, davor ein Schädel. */
        private void niche() {
            for (int z = NICHE.getZ(); z <= -9; z++) {
                int half = z <= NICHE.getZ() ? 0 : 1;
                for (int x = -half; x <= half; x++) {
                    for (int y = FLOOR; y <= FLOOR + (Math.abs(x) == 1 ? 1 : 2); y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                    this.b.set(x, FLOOR - 1, z, this.at(x).path.at(this.b, x, FLOOR - 1, z));
                }
            }
            for (int x = -2; x <= 2; x += 4) {
                for (int y = FLOOR - 1; y <= FLOOR + 3; y++) {
                    for (int z = NICHE.getZ() - 1; z <= -11; z++) {
                        this.b.set(x, y, z, this.at(x).rock.at(this.b, x, y, z));
                    }
                }
            }
            for (int x = -2; x <= 2; x++) {
                for (int z = NICHE.getZ() - 1; z <= -11; z++) {
                    this.b.set(x, FLOOR + 3, z, this.at(x).rock.at(this.b, x, FLOOR + 3, z));
                }
                for (int y = FLOOR; y <= FLOOR + 3; y++) {
                    this.b.set(x, y, NICHE.getZ() - 1, this.at(x).rock.at(this.b, x, y, NICHE.getZ() - 1));
                }
            }
            this.b.set(0, FLOOR + 1, NICHE.getZ() - 1, this.at(0).light);
            Kit.chest(this.b, 0, FLOOR, NICHE.getZ(), Direction.SOUTH, ModLootTables.SITE_DRAGON_CRAG);
            this.b.set(1, FLOOR, NICHE.getZ() + 2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 2));
        }

        /** Das Nest: ein geflochtener Wall aus Stämmen und Knochen, vorn eine Lücke. */
        private void nest() {
            int n = 30;
            for (int layer = 0; layer < 3; layer++) {
                for (int i = 0; i < n; i++) {
                    double a = (i + layer * 0.33) * Math.PI * 2.0 / n;
                    double front = Math.abs(Mth.wrapDegrees(a * Mth.RAD_TO_DEG)) * Mth.DEG_TO_RAD;
                    if (front < 0.42 || front > Math.PI - 0.24) {
                        continue;                                                              // (Weg und Nische bleiben frei)
                    }
                    double turn = 0.34 + this.roll(i + layer * 40, 141) * 0.3;
                    double r0 = 8.6 + (this.roll(i + layer * 40, 142) - 0.5) * 1.5;
                    double r1 = 8.4 + (this.roll(i + layer * 40, 143) - 0.5) * 1.7;
                    double y0 = FLOOR + layer * 0.75 + this.roll(i + layer * 40, 144) * 0.5;
                    double y1 = y0 + this.roll(i + layer * 40, 145) * 1.1 - 0.2;
                    double[] p = around(a, r0, 0.0, y0);
                    double[] q = around(a + turn, r1, 0.0, y1);
                    Zier.ast(this.b, p[0], p[1], p[2], q[0], q[1], q[2], 0.5, 0.5, this.at((int) p[0]).twigs);
                }
            }
        }

        /** Wie hoch das Gold hier liegt (in Achtelblöcken). */
        private int gold(int x, int z) {
            double r = Math.hypot(x, z + 1.0) + (Kit.smooth(this.b, x, z, 3.0, 151) - 0.5) * 1.8;
            double h = 2.75 * (1.0 - r * r / (6.7 * 6.7)) + (this.b.noise(x, 152, z) - 0.5) * 0.22;
            return (int) Math.round(Math.min(h, 1.9 + (this.b.noise(x, 153, z) - 0.5) * 0.16) * 8.0);
        }

        /** Der Hort: Münzen, hüfthoch, darin Barren und Kelche, halb versunken zwei Truhen. */
        private void hoard() {
            for (int x = -8; x <= 8; x++) {
                for (int z = -9; z <= 8; z++) {
                    int left = this.gold(x, z);
                    int y = FLOOR;
                    while (left > 0) {
                        int layers = Math.min(8, left);
                        BlockState old = this.b.get(x, y, z);
                        if (old.isAir()) {
                            float n = this.b.noise(x, 160 + y, z);
                            this.b.set(x, y, z, layers == 8 && n < 0.035f ? Kit.s(Blocks.GOLD_BLOCK) : layers == 8 && n < 0.09f ? Kit.s(Blocks.RAW_GOLD_BLOCK)
                                    : DragonWilds.COIN_PILE.get().defaultBlockState().setValue(CoinPileBlock.LAYERS, layers));
                        }
                        left -= 8;
                        y++;
                    }
                }
            }
            this.sunk(-5, 2, Direction.WEST);
            this.sunk(4, 3, Direction.SOUTH);
            // was obenauf liegt
            int[][] cups = {{-3, 4}, {5, -1}, {-5, -2}, {1, 5}};
            Block[] what = {Kit.mod("golden_chalice", Blocks.GOLD_BLOCK), Kit.mod("jeweled_crown", Blocks.GOLD_BLOCK), Kit.mod("golden_chalice", Blocks.GOLD_BLOCK), Kit.mod("gem_casket", Blocks.GOLD_BLOCK)};
            for (int i = 0; i < cups.length; i++) {
                this.atop(cups[i][0], cups[i][1], Kit.s(what[i]));
            }
            this.atop(3, 5, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 9));
            this.atop(-6, 0, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 4));
        }

        /** Eine Truhe, bis zum Deckel im Gold. */
        private void sunk(int x, int z, Direction facing) {
            this.b.set(x, FLOOR + 1, z, Blocks.AIR.defaultBlockState());
            this.b.set(x, FLOOR + 2, z, Blocks.AIR.defaultBlockState());
            Kit.chest(this.b, x, FLOOR, z, facing, ModLootTables.SITE_DRAGON_CRAG_HOARD);
            Direction side = facing;
            this.b.set(x + side.getStepX(), FLOOR, z + side.getStepZ(), DragonWilds.COIN_PILE.get().defaultBlockState().setValue(CoinPileBlock.LAYERS, 2));
            this.b.set(x + side.getStepX(), FLOOR + 1, z + side.getStepZ(), Blocks.AIR.defaultBlockState());
        }

        /** Stellt etwas auf das Gold (dort, wo es liegt, ist der Haufen eben). */
        private void atop(int x, int z, BlockState state) {
            int layers = Math.max(1, this.gold(x, z));
            int y = FLOOR + (layers - 1) / 8;
            this.b.set(x, y, z, DragonWilds.COIN_PILE.get().defaultBlockState().setValue(CoinPileBlock.LAYERS, 8));
            this.b.set(x, y + 1, z, state);
            this.b.set(x, y + 2, z, Blocks.AIR.defaultBlockState());
        }

        /** Am Weg: drei Paar Stoßzähne, die sich über ihm fast berühren, und der Schädel dessen, dem sie gehörten. */
        private void gate() {
            Gerippe g = new Gerippe(this.b, 170);
            for (int i = 0; i < 3; i++) {
                double z = 14.0 + i * 3.4;
                double y = FLOOR - (z - 9.6) * 0.36;
                double s = 1.0 - i * 0.12;
                double mid = -1.4 * Math.sin(z * 0.32);
                for (int side = -1; side <= 1; side += 2) {
                    double[][] curve = Gerippe.kurve(5, new double[] {mid + side * 4.0, y - 2.5, z}, new double[] {mid + side * 5.4 * s, y + 2.6 * s, z + 0.4},
                            new double[] {mid + side * 4.4 * s, y + 6.2 * s, z + 0.1}, new double[] {mid + side * 1.4 * s, y + 8.0 * s, z - 0.6});
                    g.kette(1.05 * s, 0.5, 0.0, curve);
                }
            }
            g.schaedel(SPOTS[0][0], this.piece.data(3), SPOTS[0][1] - 3, Direction.SOUTH, 0.62, 1.3, this.right.light, null, null, 1);
        }

        /** Tote Bäume am Rand (im Reich des Naturdrachen lebende). */
        private void trees() {
            for (int i = 1; i < SPOTS.length; i++) {
                int x = SPOTS[i][0];
                int z = SPOTS[i][1];
                int base = this.piece.data(3 + i);
                int tall = 6 + (int) (this.roll(i, 181) * 4);
                switch (this.breed) {
                    case NATURE -> Zier.altbaum(this.b, x, base, z, tall + 1, 3.4, Zier.rein(Blocks.JUNGLE_WOOD), Zier.rein(Zier.laub(Blocks.JUNGLE_LEAVES)), null, 190 + i);
                    case CRYSTAL -> this.shard(x, base, z, tall, Blocks.AMETHYST_BLOCK, i);
                    case WATER -> this.shard(x, base, z, tall - 2, Blocks.PRISMARINE, i);
                    default -> Zier.totbaum(this.b, x, base, z, tall, Zier.rein(x < 0 && this.breed == DragonBreed.TWIN || this.breed == DragonBreed.FIRE
                            ? Kit.mod("charred_log", Blocks.DARK_OAK_LOG) : this.breed == DragonBreed.BONE ? Blocks.BONE_BLOCK : this.breed == DragonBreed.ICE || this.breed == DragonBreed.TWIN
                                    ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.DARK_OAK_LOG), 190 + i);
                }
            }
        }

        /** Ein schräger Splitter im Boden. */
        private void shard(int x, int base, int z, int tall, Block block, int salt) {
            double lean = (this.roll(salt, 182) - 0.5) * 3.0;
            double lean2 = (this.roll(salt, 183) - 0.5) * 3.0;
            Zier.ast(this.b, x, base - 3, z, x + lean, base + tall * 0.8, z + lean2, 1.7, 0.6, Zier.rein(block));
        }

        /** Was sonst noch zu diesem Drachen passt. */
        private void trimmings() {
            for (int i = 0; i < CLAWS; i++) {
                double[][] spine = this.spine(i);
                double[] tip = spine[spine.length - 1];
                int tx = (int) Math.round(tip[0]);
                int ty = (int) Math.round(tip[1]);
                int tz = (int) Math.round(tip[2]);
                DragonBreed own = this.breed == DragonBreed.TWIN ? tx < 0 ? DragonBreed.FIRE : DragonBreed.ICE : this.breed;
                if (own == DragonBreed.LIGHTNING) {
                    this.top(tx, ty, tz, Kit.s(Blocks.LIGHTNING_ROD.weathering().unaffected()));
                } else if (own == DragonBreed.NATURE) {
                    Zier.laubwolke(this.b, tip[0], tip[1] + 0.5, tip[2], 3.4, 2.4, Zier.rein(Zier.laub(Blocks.JUNGLE_LEAVES)), Blocks.CAVE_VINES, 0.0f);
                }
                // ein Licht am Fuß jeder zweiten Kralle, zum Nest hin
                if (i % 2 == 1) {
                    double[] foot = around(this.angle(i), 10.9, 0.0, 0.0);
                    int fx = (int) Math.round(foot[0]);
                    int fz = (int) Math.round(foot[2]);
                    this.b.set(fx, FLOOR, fz, own == DragonBreed.FIRE ? Kit.s(Kit.mod("ember_vent", Blocks.MAGMA_BLOCK)) : this.at(fx).light);
                }
            }
            for (long key : this.stone.keySet()) {
                int x = BlockPos.getX(key);
                int y = BlockPos.getY(key);
                int z = BlockPos.getZ(key);
                DragonBreed own = this.breed == DragonBreed.TWIN ? x < 0 ? DragonBreed.FIRE : DragonBreed.ICE : this.breed;
                float n = this.b.noise(x, 200 + y, z);
                if (y <= FLOOR || n > 0.12f) {
                    continue;
                }
                switch (own) {
                    case CRYSTAL -> {
                        Direction out = Direction.values()[(int) (this.b.noise(x, 260 + y, z) * 6)];
                        BlockPos p = new BlockPos(x, y, z).relative(out);
                        if (this.b.get(p.getX(), p.getY(), p.getZ()).isAir()) {
                            this.b.set(p.getX(), p.getY(), p.getZ(), (n < 0.06f ? Blocks.AMETHYST_CLUSTER : Blocks.LARGE_AMETHYST_BUD).defaultBlockState()
                                    .setValue(AmethystClusterBlock.FACING, this.b.worldDirection(out)));
                        }
                    }
                    case ICE -> {
                        if (this.b.get(x, y - 1, z).isAir() && this.b.get(x, y - 2, z).isAir()) {
                            this.b.set(x, y - 1, z, Kit.s(Kit.mod("icicle", Blocks.AIR)));
                        }
                    }
                    case NATURE -> {
                        if (n < 0.07f && this.b.get(x, y - 1, z).isAir()) {
                            this.b.set(x, y - 1, z, Blocks.CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.BERRIES, n < 0.05f));
                        }
                    }
                    default -> {}
                }
            }
        }

        private void top(int x, int y, int z, BlockState state) {
            for (int k = y + 3; k > y - 3; k--) {
                if (this.b.get(x, k, z).isAir() && !this.b.get(x, k - 1, z).isAir()) {
                    this.b.set(x, k, z, state);
                    return;
                }
            }
        }

        /** Der Kern unter dem Gold, das Ei in seiner Mulde. */
        private void core() {
            boolean egg = this.piece.data(2) == 1;
            int ex = EGG.getX();
            int ez = EGG.getZ();
            if (egg) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        this.b.set(ex + dx, FLOOR, ez + dz, dx == 0 && dz == 0 ? Kit.s(Blocks.HAY_BLOCK) : this.at(ex).twigs.at(this.b, ex + dx, FLOOR, ez + dz));
                        this.b.set(ex + dx, FLOOR + 1, ez + dz, Blocks.AIR.defaultBlockState());
                    }
                }
                this.b.set(ex, FLOOR + 1, ez, ModBlocks.dragonEgg(this.breed).defaultBlockState());
                this.b.set(ex, FLOOR + 2, ez, Blocks.AIR.defaultBlockState());
            }
            if (this.b.here(CORE.getX(), CORE.getY(), CORE.getZ())) {
                this.b.set(CORE.getX(), CORE.getY(), CORE.getZ(), DragonWilds.WILD_LAIR_CORE.get().defaultBlockState());
                if (this.b.level.getBlockEntity(this.b.world(CORE.getX(), CORE.getY(), CORE.getZ())) instanceof WildLairBlockEntity core) {
                    core.furnish(this.breed, this.piece.data(1) == 1, ABOVE, this.b.worldDirection(Direction.SOUTH).toYRot(), egg ? this.b.world(ex, FLOOR + 1, ez) : null);
                }
            }
        }
    }
}
