package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Eingang eines Dungeons (seit 3.2.5): ein steinernes Tor, halb in einen Hügel gebaut, und darin der Schlund – wer hineintritt,
 * wird in den Dungeon dahinter gezogen ({@link io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds}). Welcher Art der Dungeon ist,
 * entscheidet die Gegend:
 *
 * <ul>
 *   <li>im Schnee das <b>Frosttor</b> – Packeis und Blaueis, Eiszapfen, Eisstacheln ringsum;</li>
 *   <li>in Wüste, Steppe und Tafelland das <b>Glutportal</b> – Schwarzstein und Basalt, Magma in Rinnen, Ketten, Feuerschalen;</li>
 *   <li>am Strand und im Sumpf das <b>Flutentor</b> – Prismarin im Sand, Meeresleuchten, Pfützen mit Seegras;</li>
 *   <li>sonst das <b>Gruftportal</b> – verwitterte Steinziegel, Grabsteine mit Kerzen, Wächterstatuen.</li>
 * </ul>
 *
 * <p>Eigene Koordinaten: der Fuß des Schlunds bei (0, 0, 0), y = 0 ist der erste freie Block über dem Boden; der Schlund blickt nach
 * Süden (+z), dahinter (−z) der Hügel.
 */
final class DungeonSite {
    private DungeonSite() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 6, 3);
        if (origin == null) {
            return Optional.empty();
        }
        DungeonTheme theme = theme(terrain.biome(origin.getX(), origin.getY(), origin.getZ()));
        return Kit.stub(piece(origin, Kit.rotation(seed), seed, theme));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed, DungeonTheme theme) {
        return new SitePiece(SiteKind.DUNGEON, 0, origin, rotation, seed, new int[] {theme.ordinal()}, box(origin, rotation));
    }

    static BoundingBox box(BlockPos origin, Rotation rotation) {
        return SitePiece.box(origin, rotation, -13, -8, -13, 13, 12, 13);
    }

    /** Welche Art von Dungeon in dieser Gegend: Kälte, Strand und Sumpf, Hitze – sonst eine Gruft. */
    static DungeonTheme theme(Holder<Biome> biome) {
        float t = biome.value().getBaseTemperature();
        if (t < 0.2f) {
            return DungeonTheme.ICE;
        }
        if (biome.is(BiomeTags.IS_BEACH) || biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP)) {
            return DungeonTheme.SUNKEN;
        }
        if (t >= 1.5f) {
            return DungeonTheme.FORGE;
        }
        return DungeonTheme.CRYPT;
    }

    static void build(VillageBuilder b, SitePiece piece) {
        DungeonTheme theme = DungeonTheme.values()[Math.floorMod(piece.data(0), DungeonTheme.values().length)];
        switch (theme) {
            case ICE -> {
                Kit.pad(b, 8.0, Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.PACKED_ICE.defaultBlockState(), 10);
                mound(b, Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.PACKED_ICE.defaultBlockState(), Blocks.BLUE_ICE.defaultBlockState());
                path(b, Blocks.PACKED_ICE.defaultBlockState(), ModBlocks.RIME_STONE.base().get().defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState());
                gate(b, theme, Blocks.PACKED_ICE.defaultBlockState(), Blocks.PACKED_ICE.defaultBlockState(), Blocks.BLUE_ICE.defaultBlockState(),
                        ModBlocks.RIME_STONE.stairs().get(), Blocks.POLISHED_DIORITE.defaultBlockState());
                ice(b);
            }
            case FORGE -> {
                Kit.pad(b, 8.0, Blocks.BLACKSTONE.defaultBlockState(), Blocks.BASALT.defaultBlockState(), 10);
                mound(b, Blocks.BLACKSTONE.defaultBlockState(), Blocks.BASALT.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState());
                path(b, Blocks.POLISHED_BLACKSTONE.defaultBlockState(), Blocks.SMOOTH_BASALT.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState());
                gate(b, theme, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), Blocks.POLISHED_BLACKSTONE.defaultBlockState(),
                        Blocks.GILDED_BLACKSTONE.defaultBlockState(), Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
                forge(b);
            }
            case SUNKEN -> {
                Kit.pad(b, 8.0, Blocks.SAND.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState(), 10);
                mound(b, Blocks.SAND.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState(), Blocks.PRISMARINE.defaultBlockState());
                path(b, Blocks.PRISMARINE_BRICKS.defaultBlockState(), Blocks.DARK_PRISMARINE.defaultBlockState(), Blocks.SAND.defaultBlockState());
                gate(b, theme, Blocks.PRISMARINE_BRICKS.defaultBlockState(), Blocks.DARK_PRISMARINE.defaultBlockState(), Blocks.SEA_LANTERN.defaultBlockState(),
                        Blocks.PRISMARINE_BRICK_STAIRS, Blocks.DARK_PRISMARINE.defaultBlockState());
                sunken(b);
            }
            default -> {
                Kit.pad(b, 8.0, Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState(), 10);
                mound(b, Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState(), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                path(b, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
                gate(b, theme, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(),
                        Blocks.STONE_BRICK_STAIRS, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                crypt(b);
            }
        }
    }

    /** Der Hügel hinter dem Tor: Erde (oder Schnee, Schwarzstein, Sand) über einem Kern, hier und da tritt der Stein der Art hervor. */
    private static void mound(VillageBuilder b, BlockState top, BlockState fill, BlockState vein) {
        for (int x = -7; x <= 7; x++) {
            for (int z = -9; z <= -1; z++) {
                double d = Math.abs(x) * 0.75 + Math.max(0, -z - 2) * 0.7 + (b.noise(x, 33, z) - 0.5) * 1.6;
                int height = (int) Math.round(7.5 - d);
                for (int y = 0; y < height; y++) {
                    boolean surface = y == height - 1;
                    BlockState state = surface ? top : b.chance(x, y, z, 0.12f) ? vein : fill;
                    b.set(x, y, z, state);
                }
            }
        }
    }

    /** Der Weg zum Tor: drei breit, an den Rändern ausgefranst, aus zwei Sorten Stein. */
    private static void path(VillageBuilder b, BlockState main, BlockState second, BlockState edge) {
        for (int z = 1; z <= 9; z++) {
            for (int x = -2; x <= 2; x++) {
                boolean rim = Math.abs(x) == 2;
                if (rim && b.chance(x, -1, z, 0.45f) || z > 6 && b.chance(x, -2, z, 0.35f)) {
                    continue;
                }
                b.set(x, -1, z, rim ? edge : b.chance(x, -3, z, 0.3f) ? second : main);
                for (int y = 0; y <= 4; y++) {
                    b.set(x, y, z, Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /**
     * Das Tor: zwei Pfeiler (fünf hoch), darüber der Sturz mit überkragenden Stufen und einem Schlussstein, unten eine Schwelle, hinten
     * eine Wand; dazwischen der Schlund der Art (drei breit, fünf hoch).
     */
    private static void gate(VillageBuilder b, DungeonTheme theme, BlockState pillar, BlockState lintel, BlockState key, Block stairs,
            BlockState sill) {
        BlockState portal = Dungeons.DUNGEON_GATE.get().defaultBlockState().setValue(DungeonGateBlock.AXIS, Direction.Axis.X)
                .setValue(DungeonGateBlock.THEME, theme);
        for (int y = -1; y <= 6; y++) {
            for (int x = -3; x <= 3; x++) {
                b.set(x, y, -1, lintel);
            }
        }
        for (int x = -2; x <= 2; x++) {
            b.set(x, -1, 0, sill);
        }
        for (int y = 0; y <= 4; y++) {
            b.set(-2, y, 0, pillar);
            b.set(2, y, 0, pillar);
            for (int x = -1; x <= 1; x++) {
                b.set(x, y, 0, portal);
            }
        }
        for (int x = -2; x <= 2; x++) {
            b.set(x, 5, 0, lintel);
        }
        b.set(-3, 5, 0, VillageBuilder.stairs(stairs, Direction.EAST, Half.TOP));
        b.set(3, 5, 0, VillageBuilder.stairs(stairs, Direction.WEST, Half.TOP));
        b.set(0, 6, 0, key);
        b.set(-1, 6, 0, VillageBuilder.stairs(stairs, Direction.EAST, Half.BOTTOM));
        b.set(1, 6, 0, VillageBuilder.stairs(stairs, Direction.WEST, Half.BOTTOM));
        // Sockel vor den Pfeilern
        for (int x : new int[] {-2, 2}) {
            b.set(x, 0, 1, VillageBuilder.stairs(stairs, Direction.NORTH, Half.BOTTOM));
        }
    }

    /** Die Gruft: Wächterstatuen mit Schädeln, Grabsteine mit Kerzen, Seelenlaternen unter dem Sturz, Spinnweben. */
    private static void crypt(VillageBuilder b) {
        for (int x : new int[] {-4, 4}) {
            b.set(x, -1, 1, Blocks.STONE_BRICKS.defaultBlockState());
            b.set(x, 0, 1, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            b.set(x, 1, 1, Blocks.STONE_BRICKS.defaultBlockState());
            b.set(x, 2, 1, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 0));
            b.set(x - Integer.signum(x), 4, 0, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        int[][] graves = {{-5, 4}, {-4, 7}, {5, 5}, {4, 8}, {-6, 9}};
        for (int[] g : graves) {
            b.set(g[0], 0, g[1], Blocks.STONE_BRICK_WALL.defaultBlockState());
            if (b.chance(g[0], 1, g[1], 0.6f)) {
                b.set(g[0], 1, g[1], Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 1 + Math.floorMod(g[0] + g[1], 3))
                        .setValue(CandleBlock.LIT, true));
            }
        }
        b.set(-1, 4, 1, Blocks.COBWEB.defaultBlockState());
        b.set(3, 4, 1, Blocks.COBWEB.defaultBlockState());
    }

    /** Die Schmiede: Magma in Rinnen links und rechts des Wegs, Feuerschalen, Ketten vom Sturz, ein Amboss. */
    private static void forge(VillageBuilder b) {
        for (int x : new int[] {-4, 4}) {
            for (int z = 1; z <= 6; z++) {
                b.set(x, -1, z, Blocks.MAGMA_BLOCK.defaultBlockState());
                b.set(x - Integer.signum(x), -1, z, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                b.set(x + Integer.signum(x), -1, z, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
            }
            b.set(x, 0, 1, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            b.set(x, 1, 1, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false));
            for (int y = 3; y <= 4; y++) {
                b.set(x - Integer.signum(x), y, 0, Blocks.IRON_CHAIN.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
            }
        }
        b.set(5, 0, 5, Blocks.ANVIL.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        b.set(-5, 0, 6, Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
    }

    /** Das Eis: Eisstacheln ringsum, Eiszapfen unter dem Sturz, Schneewehen. */
    private static void ice(VillageBuilder b) {
        int[][] spikes = {{-6, 0, 5}, {-5, 3, 3}, {6, 1, 4}, {5, 4, 2}, {-7, 6, 2}, {7, 7, 3}, {-4, 8, 2}};
        for (int[] s : spikes) {
            int h = s[2];
            for (int y = 0; y < h; y++) {
                b.set(s[0], y, s[1], y < h - 1 ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.BLUE_ICE.defaultBlockState());
            }
            if (h >= 4) {
                b.set(s[0] + 1, 0, s[1], Blocks.PACKED_ICE.defaultBlockState());
                b.set(s[0], 0, s[1] + 1, Blocks.PACKED_ICE.defaultBlockState());
            }
        }
        for (int x : new int[] {-3, 3}) {
            b.set(x, 4, 0, ModBlocks.ICICLE.get().defaultBlockState());
        }
        for (int x = -6; x <= 6; x++) {
            for (int z = 1; z <= 9; z++) {
                if (Math.abs(x) > 2 && b.chance(x, 0, z, 0.5f) && b.get(x, 0, z).isAir() && !b.get(x, -1, z).isAir()) {
                    b.set(x, 0, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + Math.floorMod(x * 7 + z, 3)));
                }
            }
        }
    }

    /** Das Versunkene: zerbrochene Säulen aus Prismarin, Meeresleuchten am Tor, Pfützen mit Seegras und Seegurken. */
    private static void sunken(VillageBuilder b) {
        int[][] pillars = {{-5, 3, 3}, {5, 2, 2}, {6, 6, 1}, {-6, 7, 2}};
        for (int[] p : pillars) {
            for (int y = 0; y < p[2]; y++) {
                b.set(p[0], y, p[1], Blocks.PRISMARINE_BRICKS.defaultBlockState());
            }
        }
        for (int x : new int[] {-3, 3}) {
            b.set(x, 0, 0, Blocks.SEA_LANTERN.defaultBlockState());
        }
        int[][] pools = {{3, 5}, {-5, 5}};
        for (int[] p : pools) {
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    int x = p[0] + dx;
                    int z = p[1] + dz;
                    b.set(x, -2, z, Blocks.SANDSTONE.defaultBlockState());
                    b.set(x, -1, z, (dx + dz) % 2 == 0 ? Blocks.SEAGRASS.defaultBlockState()
                            : Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 2).setValue(SeaPickleBlock.WATERLOGGED, true));
                }
            }
        }
    }
}
