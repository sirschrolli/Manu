package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Die Steine eines Dungeons (seit 3.2.5): Mauern aus mehreren Sorten desselben Steins (heil, rissig, bemoost …), damit keine Wand
 * wie die andere aussieht, ein Boden, der sich vom Mauerwerk abhebt, Säulen, Zierbänder, Treppen, Stufen, Brüstungen und das Licht.
 * Jede Art hat drei Bauweisen, und der Samen wählt, in welcher ein Dungeon gebaut ist:
 *
 * <ul>
 *   <li>Gruft: Steingruft (Steinziegel), Schieferkatakomben (Tiefenschiefer, Säulen aus Knochen), Tuffgrab (Tuffziegel)</li>
 *   <li>Schmiede: Schwarzschmiede (Schwarzstein), Netherfeste (Netherziegel), Vulkanhalle (Vulkangestein, Goldader)</li>
 *   <li>Eis: Raureifgewölbe (Raureifstein), Frostpalast (Diorit, Kalzit, Quarz), Gletscherhöhle (Packeis, Blaueis, Schnee)</li>
 *   <li>Versunkenes: Prismarintempel, Tiefseegrab (Abyssstein), Versunkene Feste (bemooste Steinziegel, Schlammziegel)</li>
 * </ul>
 *
 * Welche Sorte an einer Stelle liegt, entscheidet ein fester Zufall aus der Position (derselbe Dungeon sieht immer gleich aus).
 */
public final class DungeonStyle {
    private final DungeonTheme theme;
    private final int build;
    private final BlockState[] walls;
    private final int[] wallWeights;
    private final BlockState[] floors;
    private final int[] floorWeights;
    private final BlockState ceiling;
    private final BlockState pillar;
    private final BlockState trim;
    private final Block stairs;
    private final Block slab;
    private final Block railing;
    private final BlockState light;
    private final BlockState deepLight;
    private final BlockState rubble;

    private DungeonStyle(DungeonTheme theme, int build, BlockState[] walls, int[] wallWeights, BlockState[] floors, int[] floorWeights,
            BlockState ceiling, BlockState pillar, BlockState trim, Block stairs, Block slab, Block railing, BlockState light, BlockState deepLight,
            BlockState rubble) {
        this.theme = theme;
        this.build = build;
        this.walls = walls;
        this.wallWeights = wallWeights;
        this.floors = floors;
        this.floorWeights = floorWeights;
        this.ceiling = ceiling;
        this.pillar = pillar;
        this.trim = trim;
        this.stairs = stairs;
        this.slab = slab;
        this.railing = railing;
        this.light = light;
        this.deepLight = deepLight;
        this.rubble = rubble;
    }

    private static BlockState s(Block block) {
        return block.defaultBlockState();
    }

    private static BlockState upright(Block block) {
        return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
    }

    private static BlockState hanging(Block lantern) {
        return lantern.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    /** Welche der drei Bauweisen ein Dungeon mit diesem Samen hat. */
    public static int buildOf(long seed) {
        return (int) Math.floorMod(seed ^ (seed >>> 29) ^ 0x51A7EL, 3L);
    }

    public static DungeonStyle of(DungeonTheme theme, long seed) {
        return of(theme, buildOf(seed));
    }

    public static DungeonStyle of(DungeonTheme theme, int build) {
        return switch (theme) {
            case CRYPT -> switch (build) {
                case 1 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.DEEPSLATE_BRICKS), s(Blocks.CRACKED_DEEPSLATE_BRICKS), s(Blocks.DEEPSLATE_TILES),
                                s(Blocks.CRACKED_DEEPSLATE_TILES)},
                        new int[] {50, 25, 15, 10},
                        new BlockState[] {s(Blocks.POLISHED_DEEPSLATE), s(Blocks.DEEPSLATE_TILES), s(Blocks.COBBLED_DEEPSLATE)},
                        new int[] {50, 30, 20},
                        s(Blocks.DEEPSLATE_BRICKS), upright(Blocks.BONE_BLOCK), s(Blocks.CHISELED_DEEPSLATE),
                        Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_SLAB, Blocks.DEEPSLATE_BRICK_WALL,
                        hanging(Blocks.SOUL_LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.COBBLED_DEEPSLATE));
                case 2 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.TUFF_BRICKS), s(Blocks.POLISHED_TUFF), s(Blocks.TUFF)},
                        new int[] {60, 25, 15},
                        new BlockState[] {s(Blocks.POLISHED_TUFF), s(Blocks.TUFF), s(Blocks.COBBLED_DEEPSLATE)},
                        new int[] {60, 25, 15},
                        s(Blocks.TUFF_BRICKS), s(Blocks.CHISELED_TUFF), s(Blocks.CHISELED_TUFF_BRICKS),
                        Blocks.TUFF_BRICK_STAIRS, Blocks.TUFF_BRICK_SLAB, Blocks.TUFF_BRICK_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.TUFF));
                default -> new DungeonStyle(theme, 0,
                        new BlockState[] {s(Blocks.STONE_BRICKS), s(Blocks.CRACKED_STONE_BRICKS), s(Blocks.MOSSY_STONE_BRICKS),
                                s(ModBlocks.WEATHERED_STONE_BRICKS.base().get())},
                        new int[] {50, 20, 20, 10},
                        new BlockState[] {s(Blocks.DEEPSLATE_TILES), s(Blocks.CRACKED_DEEPSLATE_TILES), s(Blocks.POLISHED_DEEPSLATE)},
                        new int[] {60, 25, 15},
                        s(Blocks.STONE_BRICKS), s(Blocks.POLISHED_DEEPSLATE), s(Blocks.CHISELED_STONE_BRICKS),
                        Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.COBBLESTONE));
            };
            case FORGE -> switch (build) {
                case 1 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.NETHER_BRICKS), s(Blocks.CRACKED_NETHER_BRICKS), s(Blocks.RED_NETHER_BRICKS),
                                s(Blocks.CHISELED_NETHER_BRICKS)},
                        new int[] {55, 25, 12, 8},
                        new BlockState[] {s(Blocks.POLISHED_BLACKSTONE), s(Blocks.SMOOTH_BASALT), s(Blocks.NETHER_BRICKS)},
                        new int[] {40, 35, 25},
                        s(Blocks.NETHER_BRICKS), upright(Blocks.POLISHED_BASALT), s(Blocks.CHISELED_NETHER_BRICKS),
                        Blocks.NETHER_BRICK_STAIRS, Blocks.NETHER_BRICK_SLAB, Blocks.NETHER_BRICK_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.LANTERN), s(Blocks.NETHERRACK));
                case 2 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(ModBlocks.VOLCANIC_ROCK.base().get()), s(ModBlocks.COBBLED_VOLCANIC_ROCK.base().get()),
                                s(Blocks.BLACKSTONE)},
                        new int[] {50, 30, 20},
                        new BlockState[] {s(Blocks.SMOOTH_BASALT), s(ModBlocks.COBBLED_VOLCANIC_ROCK.base().get()), s(Blocks.POLISHED_BLACKSTONE)},
                        new int[] {55, 30, 15},
                        s(ModBlocks.VOLCANIC_ROCK.base().get()), upright(Blocks.POLISHED_BASALT), s(Blocks.GILDED_BLACKSTONE),
                        ModBlocks.VOLCANIC_ROCK.stairs().get(), ModBlocks.VOLCANIC_ROCK.slab().get(), ModBlocks.VOLCANIC_ROCK.wall().get(),
                        hanging(Blocks.LANTERN), hanging(Blocks.LANTERN), s(Blocks.BLACKSTONE));
                default -> new DungeonStyle(theme, 0,
                        new BlockState[] {s(Blocks.POLISHED_BLACKSTONE_BRICKS), s(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS), s(Blocks.BLACKSTONE),
                                s(Blocks.GILDED_BLACKSTONE)},
                        new int[] {60, 25, 11, 4},
                        new BlockState[] {s(Blocks.SMOOTH_BASALT), s(Blocks.POLISHED_BLACKSTONE), s(ModBlocks.VOLCANIC_ROCK.base().get())},
                        new int[] {50, 35, 15},
                        s(Blocks.POLISHED_BLACKSTONE_BRICKS), upright(Blocks.POLISHED_BASALT), s(Blocks.CHISELED_POLISHED_BLACKSTONE),
                        Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.POLISHED_BLACKSTONE_BRICK_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.LANTERN), s(Blocks.BLACKSTONE));
            };
            case ICE -> switch (build) {
                case 1 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.POLISHED_DIORITE), s(Blocks.CALCITE), s(Blocks.PACKED_ICE)},
                        new int[] {45, 30, 25},
                        new BlockState[] {s(Blocks.PACKED_ICE), s(Blocks.POLISHED_DIORITE), s(Blocks.SNOW_BLOCK)},
                        new int[] {40, 40, 20},
                        s(Blocks.CALCITE), upright(Blocks.QUARTZ_PILLAR), s(Blocks.CHISELED_QUARTZ_BLOCK),
                        Blocks.POLISHED_DIORITE_STAIRS, Blocks.POLISHED_DIORITE_SLAB, Blocks.DIORITE_WALL,
                        hanging(Blocks.SOUL_LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.DIORITE));
                case 2 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.PACKED_ICE), s(Blocks.SNOW_BLOCK), s(ModBlocks.RIME_STONE.base().get()), s(Blocks.BLUE_ICE)},
                        new int[] {45, 20, 20, 15},
                        new BlockState[] {s(Blocks.SNOW_BLOCK), s(Blocks.PACKED_ICE), s(ModBlocks.COBBLED_RIME_STONE.base().get())},
                        new int[] {55, 30, 15},
                        s(Blocks.PACKED_ICE), s(Blocks.BLUE_ICE), s(Blocks.POLISHED_DIORITE),
                        ModBlocks.RIME_STONE.stairs().get(), ModBlocks.RIME_STONE.slab().get(), ModBlocks.RIME_STONE.wall().get(),
                        hanging(Blocks.SOUL_LANTERN), hanging(Blocks.SOUL_LANTERN), s(ModBlocks.COBBLED_RIME_STONE.base().get()));
                default -> new DungeonStyle(theme, 0,
                        new BlockState[] {s(ModBlocks.RIME_STONE.base().get()), s(Blocks.PACKED_ICE), s(ModBlocks.COBBLED_RIME_STONE.base().get())},
                        new int[] {55, 30, 15},
                        new BlockState[] {s(Blocks.SNOW_BLOCK), s(ModBlocks.RIME_STONE.base().get()), s(Blocks.PACKED_ICE)},
                        new int[] {55, 30, 15},
                        s(Blocks.PACKED_ICE), s(Blocks.BLUE_ICE), s(Blocks.POLISHED_DIORITE),
                        ModBlocks.RIME_STONE.stairs().get(), ModBlocks.RIME_STONE.slab().get(), ModBlocks.RIME_STONE.wall().get(),
                        hanging(Blocks.SOUL_LANTERN), hanging(Blocks.SOUL_LANTERN), s(ModBlocks.COBBLED_RIME_STONE.base().get()));
            };
            case SUNKEN -> switch (build) {
                case 1 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(ModBlocks.ABYSSAL_STONE.base().get()), s(ModBlocks.COBBLED_ABYSSAL_STONE.base().get()),
                                s(Blocks.DARK_PRISMARINE)},
                        new int[] {50, 25, 25},
                        new BlockState[] {s(Blocks.DARK_PRISMARINE), s(ModBlocks.ABYSSAL_STONE.base().get()), s(ModBlocks.COBBLED_ABYSSAL_STONE.base().get())},
                        new int[] {50, 30, 20},
                        s(ModBlocks.ABYSSAL_STONE.base().get()), s(Blocks.PRISMARINE_BRICKS), s(Blocks.SEA_LANTERN),
                        ModBlocks.ABYSSAL_STONE.stairs().get(), ModBlocks.ABYSSAL_STONE.slab().get(), ModBlocks.ABYSSAL_STONE.wall().get(),
                        hanging(Blocks.SOUL_LANTERN), hanging(Blocks.SOUL_LANTERN), s(ModBlocks.COBBLED_ABYSSAL_STONE.base().get()));
                case 2 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.MOSSY_STONE_BRICKS), s(Blocks.STONE_BRICKS), s(Blocks.MOSSY_COBBLESTONE), s(Blocks.CRACKED_STONE_BRICKS)},
                        new int[] {45, 25, 15, 15},
                        new BlockState[] {s(Blocks.MUD_BRICKS), s(Blocks.PACKED_MUD), s(Blocks.MOSSY_STONE_BRICKS)},
                        new int[] {40, 30, 30},
                        s(Blocks.STONE_BRICKS), s(Blocks.DARK_PRISMARINE), s(Blocks.PRISMARINE_BRICKS),
                        Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_SLAB, Blocks.MOSSY_STONE_BRICK_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.MOSSY_COBBLESTONE));
                default -> new DungeonStyle(theme, 0,
                        new BlockState[] {s(Blocks.PRISMARINE_BRICKS), s(Blocks.PRISMARINE), s(Blocks.DARK_PRISMARINE)},
                        new int[] {55, 30, 15},
                        new BlockState[] {s(Blocks.DARK_PRISMARINE), s(Blocks.PRISMARINE_BRICKS), s(ModBlocks.ABYSSAL_STONE.base().get())},
                        new int[] {45, 35, 20},
                        s(Blocks.PRISMARINE_BRICKS), s(Blocks.DARK_PRISMARINE), s(Blocks.SEA_LANTERN),
                        Blocks.PRISMARINE_BRICK_STAIRS, Blocks.PRISMARINE_BRICK_SLAB, Blocks.PRISMARINE_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.SOUL_LANTERN), s(ModBlocks.COBBLED_ABYSSAL_STONE.base().get()));
            };
        };
    }

    public DungeonTheme theme() {
        return this.theme;
    }

    /** Welche der drei Bauweisen der Art (0–2). */
    public int build() {
        return this.build;
    }

    /** Ein fester Zufall aus der Position (0–99). */
    static int roll(int x, int y, int z) {
        long h = x * 3129871L ^ z * 116129781L ^ y * 7919L;
        h = h * h * 42317861L + h * 11L;
        return (int) Math.floorMod(h >> 16, 100L);
    }

    private static BlockState pick(BlockState[] states, int[] weights, int roll) {
        int acc = 0;
        for (int k = 0; k < states.length; k++) {
            acc += weights[k];
            if (roll < acc) {
                return states[k];
            }
        }
        return states[0];
    }

    public BlockState wall(int x, int y, int z) {
        return pick(this.walls, this.wallWeights, roll(x, y, z));
    }

    public BlockState floor(int x, int z) {
        return pick(this.floors, this.floorWeights, roll(x, 7, z));
    }

    public BlockState ceiling() {
        return this.ceiling;
    }

    public BlockState pillar() {
        return this.pillar;
    }

    public BlockState trim() {
        return this.trim;
    }

    public Block stairs() {
        return this.stairs;
    }

    public Block slab() {
        return this.slab;
    }

    public Block railing() {
        return this.railing;
    }

    /**
     * Der Geheimstein, der in diesem Mauerwerk nicht auffällt – oder {@code null}, wenn es keinen gibt (dann verbirgt ein Drehregal
     * den Weg).
     */
    public @org.jspecify.annotations.Nullable Block secretStone() {
        return switch (this.theme) {
            case CRYPT -> this.build == 0 ? io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_STONE_BRICKS.get()
                    : this.build == 1 ? io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_DEEPSLATE_BRICKS.get() : null;
            case SUNKEN -> this.build == 2 ? io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_MOSSY_STONE_BRICKS.get() : null;
            default -> null;
        };
    }

    /** Eine hängende Laterne (auf den tieferen Ebenen fahleres Licht). */
    public BlockState light(int floor) {
        return floor >= 2 ? this.deepLight : this.light;
    }

    public BlockState rubble() {
        return this.rubble;
    }
}
