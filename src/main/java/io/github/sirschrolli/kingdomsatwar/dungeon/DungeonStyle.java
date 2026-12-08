package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.registry.ClockTower;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.NestGear;
import io.github.sirschrolli.kingdomsatwar.registry.Secrets;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Die Steine eines Dungeons (seit 3.2.5): Mauern aus mehreren Sorten desselben Steins (heil, rissig, bemoost …) in ähnlichen Tönen,
 * damit keine Wand wie die andere aussieht und doch nichts unruhig wirkt; ein Boden, der sich vom Mauerwerk abhebt, mit einer
 * Einfassung entlang der Wände (manche Bauweisen haben ein Schachbrett aus Fliesen); Säulen, Zierbänder, Treppen, Stufen, Brüstungen
 * und das Licht. Jede Art hat drei Bauweisen, und der Samen wählt, in welcher ein Dungeon gebaut ist:
 *
 * <ul>
 *   <li>Gruft: Steingruft (Steinziegel), Schieferkatakomben (Tiefenschiefer), Tuffgrab (Tuffziegel)</li>
 *   <li>Schmiede: Schwarzschmiede (Schwarzstein), Netherfeste (Netherziegel), Vulkanhalle (Vulkangestein, Goldader)</li>
 *   <li>Eis: Raureifgewölbe (Raureifstein), Frostpalast (Diorit, Kalzit, Quarz; Fliesen aus Packeis), Gletscherhöhle (Packeis, Schnee)</li>
 *   <li>Versunkenes: Prismarintempel, Tiefseegrab (Abyssstein), Versunkene Feste (bemooste Steinziegel, Schlammziegel)</li>
 *   <li>Sandgrab (seit 3.3.3): Sandsteingrab (geschnittener Sandstein), Rotsandgruft (roter Sandstein, Terrakotta), Pharaonenhalle
 *   (glatter Sandstein, Fliesen im Schachbrett, blau eingefasst)</li>
 *   <li>Spinnennest (seit 3.3.4): Wurzelnest (Schlamm, Wurzelerde, Balken aus dunkler Eiche), Seidengrotte (Tuff und Kalzit unter
 *   Seide, die Decke ganz aus Seide), Verlassener Stollen (Tiefenschiefer, Bretterdecke, Balken)</li>
 *   <li>Pilzhöhle (seit 3.3.5): Myzelgrotte (Stein und bemooster Bruchstein über Myzel, Pfeiler aus Pilzstielen), Moosgrotte (Tuff und
 *   Moos über Ton, Bänder aus Pilzlicht), Pilzruine (bemooste Steinziegel, Säume aus rotem Pilzhut)</li>
 *   <li>Uhrwerk (seit 3.3.6): Bronzewerk (Uhrbronze und Tiefenschiefer, Säulen aus Uhrwerk), Kupferstollen (verwittertes Kupfer und
 *   Steinziegel, Kupferlaternen), Uhrensaal (Kalzit, Diorit und Quarz mit Zifferblättern, Säulen aus Uhrbronze)</li>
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
    /** Die Einfassung des Bodens entlang der Wände. */
    private BlockState border;
    /** Ein Schachbrett aus Fliesen (je zwei mal zwei) aus den ersten beiden Bodensorten statt des Zufalls. */
    private boolean checker;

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
        this.border = ceiling;
    }

    private DungeonStyle border(BlockState border) {
        this.border = border;
        return this;
    }

    private DungeonStyle checker() {
        this.checker = true;
        return this;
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
                        new int[] {55, 25, 12, 8},
                        new BlockState[] {s(Blocks.DEEPSLATE_TILES), s(Blocks.CRACKED_DEEPSLATE_TILES), s(Blocks.COBBLED_DEEPSLATE)},
                        new int[] {65, 25, 10},
                        s(Blocks.DEEPSLATE_BRICKS), s(Blocks.POLISHED_DEEPSLATE), s(Blocks.CHISELED_DEEPSLATE),
                        Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_SLAB, Blocks.DEEPSLATE_BRICK_WALL,
                        hanging(Blocks.SOUL_LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.COBBLED_DEEPSLATE))
                        .border(s(Blocks.POLISHED_DEEPSLATE));
                case 2 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.TUFF_BRICKS), s(Blocks.POLISHED_TUFF), s(Blocks.TUFF)},
                        new int[] {65, 22, 13},
                        new BlockState[] {s(Blocks.POLISHED_TUFF), s(Blocks.TUFF)},
                        new int[] {75, 25},
                        s(Blocks.TUFF_BRICKS), s(Blocks.CHISELED_TUFF), s(Blocks.CHISELED_TUFF_BRICKS),
                        Blocks.TUFF_BRICK_STAIRS, Blocks.TUFF_BRICK_SLAB, Blocks.TUFF_BRICK_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.TUFF))
                        .border(s(Blocks.TUFF_BRICKS));
                default -> new DungeonStyle(theme, 0,
                        new BlockState[] {s(Blocks.STONE_BRICKS), s(Blocks.CRACKED_STONE_BRICKS), s(Blocks.MOSSY_STONE_BRICKS),
                                s(ModBlocks.WEATHERED_STONE_BRICKS.base().get())},
                        new int[] {55, 20, 15, 10},
                        new BlockState[] {s(Blocks.DEEPSLATE_TILES), s(Blocks.CRACKED_DEEPSLATE_TILES), s(Blocks.POLISHED_DEEPSLATE)},
                        new int[] {65, 25, 10},
                        s(Blocks.STONE_BRICKS), s(Blocks.POLISHED_DEEPSLATE), s(Blocks.CHISELED_STONE_BRICKS),
                        Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.COBBLESTONE))
                        .border(s(Blocks.STONE_BRICKS));
            };
            case FORGE -> switch (build) {
                case 1 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.NETHER_BRICKS), s(Blocks.CRACKED_NETHER_BRICKS), s(Blocks.RED_NETHER_BRICKS),
                                s(Blocks.CHISELED_NETHER_BRICKS)},
                        new int[] {62, 26, 8, 4},
                        new BlockState[] {s(Blocks.NETHER_BRICKS), s(Blocks.CRACKED_NETHER_BRICKS)},
                        new int[] {70, 30},
                        s(Blocks.NETHER_BRICKS), s(Blocks.POLISHED_BLACKSTONE_BRICKS), s(Blocks.CHISELED_NETHER_BRICKS),
                        Blocks.NETHER_BRICK_STAIRS, Blocks.NETHER_BRICK_SLAB, Blocks.NETHER_BRICK_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.LANTERN), s(Blocks.NETHERRACK))
                        .border(s(Blocks.RED_NETHER_BRICKS));
                case 2 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(ModBlocks.VOLCANIC_ROCK.base().get()), s(ModBlocks.COBBLED_VOLCANIC_ROCK.base().get()),
                                s(Blocks.BLACKSTONE)},
                        new int[] {60, 28, 12},
                        new BlockState[] {s(Blocks.SMOOTH_BASALT), s(ModBlocks.COBBLED_VOLCANIC_ROCK.base().get())},
                        new int[] {70, 30},
                        s(ModBlocks.VOLCANIC_ROCK.base().get()), upright(Blocks.POLISHED_BASALT), s(Blocks.GILDED_BLACKSTONE),
                        ModBlocks.VOLCANIC_ROCK.stairs().get(), ModBlocks.VOLCANIC_ROCK.slab().get(), ModBlocks.VOLCANIC_ROCK.wall().get(),
                        hanging(Blocks.LANTERN), hanging(Blocks.LANTERN), s(Blocks.BLACKSTONE))
                        .border(s(Blocks.POLISHED_BLACKSTONE));
                default -> new DungeonStyle(theme, 0,
                        new BlockState[] {s(Blocks.POLISHED_BLACKSTONE_BRICKS), s(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS), s(Blocks.BLACKSTONE),
                                s(Blocks.GILDED_BLACKSTONE)},
                        new int[] {62, 25, 10, 3},
                        new BlockState[] {s(Blocks.SMOOTH_BASALT), s(Blocks.POLISHED_BLACKSTONE)},
                        new int[] {65, 35},
                        s(Blocks.POLISHED_BLACKSTONE_BRICKS), upright(Blocks.POLISHED_BASALT), s(Blocks.CHISELED_POLISHED_BLACKSTONE),
                        Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.POLISHED_BLACKSTONE_BRICK_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.LANTERN), s(Blocks.BLACKSTONE))
                        .border(s(Blocks.POLISHED_BLACKSTONE_BRICKS));
            };
            case ICE -> switch (build) {
                case 1 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.POLISHED_DIORITE), s(Blocks.CALCITE), s(Blocks.DIORITE)},
                        new int[] {68, 22, 10},
                        new BlockState[] {s(Blocks.PACKED_ICE), s(Blocks.POLISHED_DIORITE)},
                        new int[] {50, 50},
                        s(Blocks.CALCITE), upright(Blocks.QUARTZ_PILLAR), s(Blocks.CHISELED_QUARTZ_BLOCK),
                        Blocks.POLISHED_DIORITE_STAIRS, Blocks.POLISHED_DIORITE_SLAB, Blocks.DIORITE_WALL,
                        hanging(Blocks.SOUL_LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.DIORITE))
                        .border(s(Blocks.CALCITE)).checker();
                case 2 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.PACKED_ICE), s(Blocks.BLUE_ICE), s(Blocks.SNOW_BLOCK)},
                        new int[] {75, 15, 10},
                        new BlockState[] {s(Blocks.SNOW_BLOCK), s(Blocks.PACKED_ICE)},
                        new int[] {65, 35},
                        s(Blocks.PACKED_ICE), s(Blocks.BLUE_ICE), s(Blocks.POLISHED_DIORITE),
                        ModBlocks.RIME_STONE.stairs().get(), ModBlocks.RIME_STONE.slab().get(), ModBlocks.RIME_STONE.wall().get(),
                        hanging(Blocks.SOUL_LANTERN), hanging(Blocks.SOUL_LANTERN), s(ModBlocks.COBBLED_RIME_STONE.base().get()))
                        .border(s(Blocks.POLISHED_DIORITE));
                default -> new DungeonStyle(theme, 0,
                        new BlockState[] {s(ModBlocks.RIME_STONE.base().get()), s(ModBlocks.COBBLED_RIME_STONE.base().get()), s(Blocks.PACKED_ICE)},
                        new int[] {65, 20, 15},
                        new BlockState[] {s(Blocks.SNOW_BLOCK), s(ModBlocks.RIME_STONE.base().get())},
                        new int[] {60, 40},
                        s(ModBlocks.RIME_STONE.base().get()), s(Blocks.BLUE_ICE), s(Blocks.POLISHED_DIORITE),
                        ModBlocks.RIME_STONE.stairs().get(), ModBlocks.RIME_STONE.slab().get(), ModBlocks.RIME_STONE.wall().get(),
                        hanging(Blocks.SOUL_LANTERN), hanging(Blocks.SOUL_LANTERN), s(ModBlocks.COBBLED_RIME_STONE.base().get()))
                        .border(s(Blocks.PACKED_ICE));
            };
            case SUNKEN -> switch (build) {
                case 1 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(ModBlocks.ABYSSAL_STONE.base().get()), s(ModBlocks.COBBLED_ABYSSAL_STONE.base().get()),
                                s(Blocks.DARK_PRISMARINE)},
                        new int[] {60, 25, 15},
                        new BlockState[] {s(ModBlocks.ABYSSAL_STONE.base().get()), s(ModBlocks.COBBLED_ABYSSAL_STONE.base().get())},
                        new int[] {60, 40},
                        s(ModBlocks.ABYSSAL_STONE.base().get()), s(Blocks.PRISMARINE_BRICKS), s(Blocks.SEA_LANTERN),
                        ModBlocks.ABYSSAL_STONE.stairs().get(), ModBlocks.ABYSSAL_STONE.slab().get(), ModBlocks.ABYSSAL_STONE.wall().get(),
                        hanging(Blocks.SOUL_LANTERN), hanging(Blocks.SOUL_LANTERN), s(ModBlocks.COBBLED_ABYSSAL_STONE.base().get()))
                        .border(s(Blocks.DARK_PRISMARINE));
                case 2 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.MOSSY_STONE_BRICKS), s(Blocks.STONE_BRICKS), s(Blocks.CRACKED_STONE_BRICKS), s(Blocks.MOSSY_COBBLESTONE)},
                        new int[] {50, 25, 15, 10},
                        new BlockState[] {s(Blocks.MUD_BRICKS), s(Blocks.PACKED_MUD)},
                        new int[] {70, 30},
                        s(Blocks.STONE_BRICKS), s(Blocks.DARK_PRISMARINE), s(Blocks.PRISMARINE_BRICKS),
                        Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_SLAB, Blocks.MOSSY_STONE_BRICK_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.MOSSY_COBBLESTONE))
                        .border(s(Blocks.MOSSY_STONE_BRICKS));
                default -> new DungeonStyle(theme, 0,
                        new BlockState[] {s(Blocks.PRISMARINE_BRICKS), s(Blocks.PRISMARINE), s(Blocks.DARK_PRISMARINE)},
                        new int[] {60, 28, 12},
                        new BlockState[] {s(Blocks.DARK_PRISMARINE), s(ModBlocks.ABYSSAL_STONE.base().get())},
                        new int[] {70, 30},
                        s(Blocks.PRISMARINE_BRICKS), s(Blocks.DARK_PRISMARINE), s(Blocks.SEA_LANTERN),
                        Blocks.PRISMARINE_BRICK_STAIRS, Blocks.PRISMARINE_BRICK_SLAB, Blocks.PRISMARINE_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.SOUL_LANTERN), s(ModBlocks.COBBLED_ABYSSAL_STONE.base().get()))
                        .border(s(Blocks.PRISMARINE_BRICKS));
            };
            // seit 3.3.3: das Sandgrab – Sandstein in drei Tönen, Hieroglyphenbänder aus gemeißeltem Sandstein, blaue Einfassungen
            case TOMB -> switch (build) {
                case 1 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.CUT_RED_SANDSTONE), s(Blocks.RED_SANDSTONE), s(Blocks.SMOOTH_RED_SANDSTONE),
                                s(Blocks.CHISELED_RED_SANDSTONE)},
                        new int[] {50, 30, 13, 7},
                        new BlockState[] {s(Blocks.SMOOTH_RED_SANDSTONE), s(Blocks.CUT_RED_SANDSTONE), s(Blocks.TERRACOTTA)},
                        new int[] {55, 33, 12},
                        s(Blocks.CUT_RED_SANDSTONE), s(Blocks.SMOOTH_RED_SANDSTONE), s(Blocks.CHISELED_RED_SANDSTONE),
                        Blocks.SMOOTH_RED_SANDSTONE_STAIRS, Blocks.CUT_RED_SANDSTONE_SLAB, Blocks.RED_SANDSTONE_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.RED_SAND))
                        .border(s(Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.ORANGE)));
                case 2 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.SMOOTH_SANDSTONE), s(Blocks.CUT_SANDSTONE), s(Blocks.CHISELED_SANDSTONE), s(Blocks.SANDSTONE)},
                        new int[] {52, 30, 10, 8},
                        new BlockState[] {s(Blocks.SMOOTH_SANDSTONE), s(Blocks.CUT_SANDSTONE)},
                        new int[] {50, 50},
                        s(Blocks.SMOOTH_SANDSTONE), s(Blocks.CUT_SANDSTONE), s(Blocks.CHISELED_SANDSTONE),
                        Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.SANDSTONE_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.LANTERN), s(Blocks.SAND))
                        .border(s(Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.BLUE))).checker();
                default -> new DungeonStyle(theme, 0,
                        new BlockState[] {s(Blocks.CUT_SANDSTONE), s(Blocks.SANDSTONE), s(Blocks.SMOOTH_SANDSTONE), s(Blocks.CHISELED_SANDSTONE)},
                        new int[] {50, 30, 12, 8},
                        new BlockState[] {s(Blocks.SMOOTH_SANDSTONE), s(Blocks.CUT_SANDSTONE), s(Blocks.SANDSTONE)},
                        new int[] {60, 30, 10},
                        s(Blocks.CUT_SANDSTONE), s(Blocks.SMOOTH_SANDSTONE), s(Blocks.CHISELED_SANDSTONE),
                        Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.CUT_SANDSTONE_SLAB, Blocks.SANDSTONE_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.SAND))
                        .border(s(Blocks.SMOOTH_SANDSTONE));
            };
            // seit 3.3.4: das Spinnennest – Erde und Wurzeln, Seide über Tuff, verlassene Stollen aus Tiefenschiefer mit Balken
            case NEST -> switch (build) {
                case 1 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.TUFF), s(NestGear.SILK_BLOCK.get()), s(Blocks.CALCITE), s(Blocks.POLISHED_TUFF)},
                        new int[] {44, 28, 16, 12},
                        new BlockState[] {s(Blocks.TUFF), s(Blocks.POLISHED_TUFF), s(Blocks.CALCITE)},
                        new int[] {50, 32, 18},
                        s(NestGear.SILK_BLOCK.get()), s(Blocks.CALCITE), s(Blocks.POLISHED_TUFF),
                        Blocks.TUFF_STAIRS, Blocks.TUFF_SLAB, Blocks.TUFF_WALL,
                        hanging(Blocks.SOUL_LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.TUFF))
                        .border(s(Blocks.CALCITE));
                case 2 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.COBBLED_DEEPSLATE), s(Blocks.DEEPSLATE_BRICKS), s(Blocks.CRACKED_DEEPSLATE_BRICKS),
                                upright(Blocks.DEEPSLATE)},
                        new int[] {42, 26, 18, 14},
                        new BlockState[] {s(Blocks.DEEPSLATE_TILES), s(Blocks.COBBLED_DEEPSLATE), s(Blocks.CRACKED_DEEPSLATE_TILES)},
                        new int[] {48, 36, 16},
                        s(Blocks.DARK_OAK_PLANKS), upright(Blocks.DARK_OAK_LOG), s(Blocks.STRIPPED_DARK_OAK_LOG),
                        Blocks.COBBLED_DEEPSLATE_STAIRS, Blocks.COBBLED_DEEPSLATE_SLAB, Blocks.COBBLED_DEEPSLATE_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.LANTERN), s(Blocks.COBBLED_DEEPSLATE))
                        .border(s(Blocks.POLISHED_DEEPSLATE));
                default -> new DungeonStyle(theme, 0,
                        new BlockState[] {s(Blocks.PACKED_MUD), s(Blocks.MUD_BRICKS), s(Blocks.ROOTED_DIRT), s(Blocks.COARSE_DIRT)},
                        new int[] {40, 30, 18, 12},
                        new BlockState[] {s(Blocks.COARSE_DIRT), s(Blocks.ROOTED_DIRT), s(Blocks.PACKED_MUD)},
                        new int[] {50, 30, 20},
                        s(Blocks.PACKED_MUD), upright(Blocks.DARK_OAK_LOG), s(Blocks.MUD_BRICKS),
                        Blocks.MUD_BRICK_STAIRS, Blocks.MUD_BRICK_SLAB, Blocks.MUD_BRICK_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.COARSE_DIRT))
                        .border(s(Blocks.MUD_BRICKS));
            };
            // seit 3.3.5: die Pilzhöhle – Stein und Myzel, eine Moosgrotte mit leuchtenden Bändern, eine überwucherte Halle
            case FUNGAL -> switch (build) {
                case 1 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.TUFF), s(Blocks.MOSS_BLOCK), s(Blocks.STONE), s(Blocks.SMOOTH_BASALT)},
                        new int[] {32, 28, 24, 16},
                        new BlockState[] {s(Blocks.MOSS_BLOCK), s(Blocks.CLAY), s(Blocks.ROOTED_DIRT)},
                        new int[] {50, 25, 25},
                        s(Blocks.TUFF), s(Blocks.MUSHROOM_STEM), s(Blocks.SHROOMLIGHT),
                        Blocks.TUFF_STAIRS, Blocks.TUFF_SLAB, Blocks.TUFF_WALL,
                        hanging(Blocks.SOUL_LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.MOSS_BLOCK))
                        .border(s(Blocks.POLISHED_TUFF));
                case 2 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.MOSSY_STONE_BRICKS), s(Blocks.STONE_BRICKS), s(Blocks.CRACKED_STONE_BRICKS),
                                s(Blocks.MOSSY_COBBLESTONE)},
                        new int[] {34, 30, 20, 16},
                        new BlockState[] {s(Blocks.STONE_BRICKS), s(Blocks.MOSSY_STONE_BRICKS), s(Blocks.MYCELIUM)},
                        new int[] {40, 35, 25},
                        s(Blocks.STONE_BRICKS), s(Blocks.MUSHROOM_STEM), s(Blocks.RED_MUSHROOM_BLOCK),
                        Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_SLAB, Blocks.MOSSY_STONE_BRICK_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.LANTERN), s(Blocks.MOSSY_COBBLESTONE))
                        .border(s(Blocks.STONE_BRICKS));
                default -> new DungeonStyle(theme, 0,
                        new BlockState[] {s(Blocks.STONE), s(Blocks.MOSSY_COBBLESTONE), s(Blocks.COBBLESTONE), s(Blocks.ANDESITE)},
                        new int[] {34, 26, 22, 18},
                        new BlockState[] {s(Blocks.MYCELIUM), s(Blocks.PODZOL), s(Blocks.COARSE_DIRT)},
                        new int[] {44, 30, 26},
                        s(Blocks.STONE), s(Blocks.MUSHROOM_STEM), s(Blocks.BROWN_MUSHROOM_BLOCK),
                        Blocks.MOSSY_COBBLESTONE_STAIRS, Blocks.MOSSY_COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_WALL,
                        hanging(Blocks.LANTERN), hanging(Blocks.SOUL_LANTERN), s(Blocks.MOSSY_COBBLESTONE))
                        .border(s(Blocks.MOSSY_COBBLESTONE));
            };
            // seit 3.3.6: das Uhrwerk – 0 Bronzewerk (Tiefenschiefer mit Uhrbronze und hier und da Uhrwerk, Säulen aus Uhrbronze mit
            // Kapitellen aus Uhrwerk), 1 Kupferstollen (verwittertes Kupfer und Steinziegel), 2 Uhrensaal (Kalzit, Diorit und Quarz mit
            // Zifferblättern, Säulen aus dunkler Eiche wie die Gehäuse der Standuhren, Gesimse aus Uhrbronze)
            case CLOCKWORK -> switch (build) {
                case 1 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.CUT_COPPER.waxed().weathered()), s(Blocks.CUT_COPPER.waxed().oxidized()),
                                s(Blocks.COPPER_BLOCK.waxed().exposed()), s(Blocks.STONE_BRICKS)},
                        new int[] {30, 26, 22, 22},
                        new BlockState[] {s(Blocks.CUT_COPPER.waxed().weathered()), s(Blocks.POLISHED_ANDESITE), s(Blocks.STONE_BRICKS)},
                        new int[] {40, 30, 30},
                        s(Blocks.STONE_BRICKS), s(Blocks.COPPER_BLOCK.waxed().oxidized()), s(Blocks.CHISELED_COPPER.waxed().weathered()),
                        Blocks.CUT_COPPER_STAIRS.waxed().weathered(), Blocks.CUT_COPPER_SLAB.waxed().weathered(), Blocks.STONE_BRICK_WALL,
                        hanging(Blocks.COPPER_LANTERN.waxed().weathered()), hanging(Blocks.COPPER_LANTERN.waxed().oxidized()),
                        s(Blocks.COPPER_GRATE.waxed().oxidized()))
                        .border(s(Blocks.POLISHED_ANDESITE));
                case 2 -> new DungeonStyle(theme, build,
                        new BlockState[] {s(Blocks.CALCITE), s(ClockTower.CLOCK_FACE.get()), s(Blocks.POLISHED_DIORITE), s(Blocks.SMOOTH_QUARTZ)},
                        new int[] {32, 16, 28, 24},
                        new BlockState[] {s(Blocks.POLISHED_DIORITE), s(Blocks.CUT_COPPER.waxed().unaffected()), s(Blocks.CALCITE)},
                        new int[] {44, 32, 24},
                        s(Blocks.SMOOTH_QUARTZ), upright(Blocks.STRIPPED_DARK_OAK_LOG), s(ClockTower.CLOCK_BRONZE.base().get()),
                        Blocks.POLISHED_DIORITE_STAIRS, Blocks.POLISHED_DIORITE_SLAB, ClockTower.CLOCK_BRONZE.wall().get(),
                        hanging(Blocks.LANTERN), hanging(Blocks.COPPER_LANTERN.waxed().unaffected()), s(Blocks.CALCITE))
                        .border(s(ClockTower.CLOCK_BRONZE.base().get()));
                default -> new DungeonStyle(theme, 0,
                        new BlockState[] {s(Blocks.POLISHED_DEEPSLATE), s(Blocks.DEEPSLATE_TILES), s(Blocks.DEEPSLATE_BRICKS),
                                s(ClockTower.CLOCK_BRONZE.base().get()), s(ClockTower.CLOCKWORK.get())},
                        new int[] {34, 28, 16, 14, 8},
                        new BlockState[] {s(Blocks.POLISHED_DEEPSLATE), s(Blocks.CUT_COPPER.waxed().unaffected()), s(Blocks.DEEPSLATE_TILES)},
                        new int[] {40, 30, 30},
                        s(Blocks.DEEPSLATE_TILES), s(ClockTower.CLOCK_BRONZE.base().get()), s(ClockTower.CLOCKWORK.get()),
                        ClockTower.CLOCK_BRONZE.stairs().get(), ClockTower.CLOCK_BRONZE.slab().get(), ClockTower.CLOCK_BRONZE.wall().get(),
                        hanging(Blocks.COPPER_LANTERN.waxed().unaffected()), hanging(Blocks.COPPER_LANTERN.waxed().exposed()),
                        s(Blocks.POLISHED_DEEPSLATE))
                        .border(s(Blocks.POLISHED_DEEPSLATE));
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
        if (this.checker) {
            return this.floors[Math.floorMod((x >> 1) + (z >> 1), 2)];
        }
        return pick(this.floors, this.floorWeights, roll(x, 7, z));
    }

    /** Die Einfassung des Bodens entlang der Wände eines Raums. */
    public BlockState border() {
        return this.border;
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
    public @Nullable Block secretStone() {
        return switch (this.theme) {
            case CRYPT -> this.build == 0 ? Secrets.SECRET_STONE_BRICKS.get() : this.build == 1 ? Secrets.SECRET_DEEPSLATE_BRICKS.get() : null;
            case SUNKEN -> this.build == 2 ? Secrets.SECRET_MOSSY_STONE_BRICKS.get() : null;
            default -> null;
        };
    }

    /** Eine hängende Laterne (auf den tieferen Ebenen fahleres Licht). */
    public BlockState light(int floor) {
        return floor >= 2 ? this.deepLight : this.light;
    }

    /** Fackeln an den Wandpfeilern: Seelenfeuer im Eis, in der Tiefe und in der Gruft unten, sonst Feuer. */
    public Block wallTorch(int floor) {
        return this.theme == DungeonTheme.ICE || this.theme == DungeonTheme.SUNKEN || this.theme == DungeonTheme.CRYPT && floor >= 1
                ? Blocks.SOUL_WALL_TORCH : Blocks.WALL_TORCH;
    }

    public BlockState rubble() {
        return this.rubble;
    }
}
