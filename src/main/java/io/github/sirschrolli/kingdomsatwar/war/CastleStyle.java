package io.github.sirschrolli.kingdomsatwar.war;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WeatheringCopper;

/**
 * Die Bauweise einer Stammburg: Mauerwerk mit Abwandlungen, Sockel, Zierstein, Dach und Holz. Jedes Reich baut anders –
 * grauer Stein mit Schiefer (Eisenmark), dunkler Stein mit roten Dächern (Rabenstein), Sandstein mit Ziegeldächern
 * (Dornfels), heller Stein mit grünen Kupferdächern (Silberau). Die kleineren Reiche (seit 3.0) bauen nach dem Klima an ihrem
 * Sitz in Feldstein, Tuff, Backstein, Weiß oder Grau, im Norden auch in Schiefer, in Steppe und Wüste in Lehm, Rotsand oder
 * Sandstein.
 */
public record CastleStyle(
        Block wall, Block wallWorn, Block wallMossy, Block wallStairs, Block wallSlab, Block wallWall,
        Block base, Block baseStairs,
        Block trim, Block trimStairs, Block trimSlab,
        Block roof, Block roofStairs, Block roofSlab,
        Block planks, Block log, Block strippedLog, Block woodStairs, Block woodSlab, Block fence, Block door, Block trapdoor,
        Block floor, Block path, Block window) {

    public static final CastleStyle EISENMARK = new CastleStyle(
            Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICK_STAIRS,
            Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_WALL,
            Blocks.COBBLESTONE, Blocks.COBBLESTONE_STAIRS,
            Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE_STAIRS, Blocks.POLISHED_ANDESITE_SLAB,
            Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB,
            Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB,
            Blocks.SPRUCE_FENCE, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR,
            Blocks.STONE_BRICKS, Blocks.GRAVEL, Blocks.GLASS_PANE);

    public static final CastleStyle RABENSTEIN = new CastleStyle(
            Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICK_STAIRS,
            Blocks.DEEPSLATE_BRICK_SLAB, Blocks.DEEPSLATE_BRICK_WALL,
            Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE_STAIRS,
            Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB,
            Blocks.RED_NETHER_BRICKS, Blocks.RED_NETHER_BRICK_STAIRS, Blocks.RED_NETHER_BRICK_SLAB,
            Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB,
            Blocks.DARK_OAK_FENCE, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR,
            Blocks.POLISHED_DEEPSLATE, Blocks.COARSE_DIRT, Blocks.STAINED_GLASS_PANE.pick(DyeColor.RED));

    public static final CastleStyle DORNFELS = new CastleStyle(
            Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE_STAIRS,
            Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.SANDSTONE_WALL,
            Blocks.SANDSTONE, Blocks.SANDSTONE_STAIRS,
            Blocks.CUT_SANDSTONE, Blocks.SANDSTONE_STAIRS, Blocks.CUT_SANDSTONE_SLAB,
            Blocks.BRICKS, Blocks.BRICK_STAIRS, Blocks.BRICK_SLAB,
            Blocks.JUNGLE_PLANKS, Blocks.JUNGLE_LOG, Blocks.STRIPPED_JUNGLE_LOG, Blocks.JUNGLE_STAIRS, Blocks.JUNGLE_SLAB,
            Blocks.JUNGLE_FENCE, Blocks.JUNGLE_DOOR, Blocks.JUNGLE_TRAPDOOR,
            Blocks.CUT_SANDSTONE, Blocks.PACKED_MUD, Blocks.STAINED_GLASS_PANE.pick(DyeColor.ORANGE));

    public static final CastleStyle SILBERAU = new CastleStyle(
            Blocks.POLISHED_DIORITE, Blocks.DIORITE, Blocks.CALCITE, Blocks.POLISHED_DIORITE_STAIRS,
            Blocks.POLISHED_DIORITE_SLAB, Blocks.DIORITE_WALL,
            Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE_STAIRS,
            Blocks.SMOOTH_QUARTZ, Blocks.SMOOTH_QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ_SLAB,
            Blocks.CUT_COPPER.waxed().pick(WeatheringCopper.WeatherState.OXIDIZED), Blocks.CUT_COPPER_STAIRS.waxed().pick(WeatheringCopper.WeatherState.OXIDIZED), Blocks.CUT_COPPER_SLAB.waxed().pick(WeatheringCopper.WeatherState.OXIDIZED),
            Blocks.BIRCH_PLANKS, Blocks.BIRCH_LOG, Blocks.STRIPPED_BIRCH_LOG, Blocks.BIRCH_STAIRS, Blocks.BIRCH_SLAB,
            Blocks.BIRCH_FENCE, Blocks.BIRCH_DOOR, Blocks.BIRCH_TRAPDOOR,
            Blocks.SMOOTH_STONE, Blocks.GRAVEL, Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIME));

    // ---------------------------------------------------------------------------------
    // Seit 3.0: die Bauweisen der kleineren Reiche
    // ---------------------------------------------------------------------------------

    /** Feldstein: Bruchsteinmauern mit Eckquadern, dunkle Holzschindeln. */
    public static final CastleStyle FELDSTEIN = new CastleStyle(
            Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE_STAIRS,
            Blocks.COBBLESTONE_SLAB, Blocks.COBBLESTONE_WALL,
            Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE_STAIRS,
            Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB,
            Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB,
            Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_STAIRS, Blocks.OAK_SLAB,
            Blocks.OAK_FENCE, Blocks.OAK_DOOR, Blocks.OAK_TRAPDOOR,
            Blocks.STONE_BRICKS, Blocks.COARSE_DIRT, Blocks.GLASS_PANE);

    /** Tuffstein: graugrüne Quader, rotbraune Mangrovenschindeln, Fichtenholz. */
    public static final CastleStyle TUFF = new CastleStyle(
            Blocks.TUFF_BRICKS, Blocks.TUFF, Blocks.MOSSY_STONE_BRICKS, Blocks.TUFF_BRICK_STAIRS,
            Blocks.TUFF_BRICK_SLAB, Blocks.TUFF_BRICK_WALL,
            Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE_STAIRS,
            Blocks.POLISHED_TUFF, Blocks.POLISHED_TUFF_STAIRS, Blocks.POLISHED_TUFF_SLAB,
            Blocks.MANGROVE_PLANKS, Blocks.MANGROVE_STAIRS, Blocks.MANGROVE_SLAB,
            Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB,
            Blocks.SPRUCE_FENCE, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR,
            Blocks.TUFF_BRICKS, Blocks.GRAVEL, Blocks.GLASS_PANE);

    /** Backstein: rote Ziegel mit hellem Zierstein auf steinernem Sockel, Kupferdächer mit Patina. */
    public static final CastleStyle BACKSTEIN = new CastleStyle(
            Blocks.BRICKS, Blocks.TERRACOTTA, Blocks.BRICKS, Blocks.BRICK_STAIRS,
            Blocks.BRICK_SLAB, Blocks.BRICK_WALL,
            Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS,
            Blocks.POLISHED_DIORITE, Blocks.POLISHED_DIORITE_STAIRS, Blocks.POLISHED_DIORITE_SLAB,
            Blocks.CUT_COPPER.waxed().pick(WeatheringCopper.WeatherState.WEATHERED),
            Blocks.CUT_COPPER_STAIRS.waxed().pick(WeatheringCopper.WeatherState.WEATHERED),
            Blocks.CUT_COPPER_SLAB.waxed().pick(WeatheringCopper.WeatherState.WEATHERED),
            Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB,
            Blocks.DARK_OAK_FENCE, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR,
            Blocks.SMOOTH_STONE, Blocks.GRAVEL, Blocks.GLASS_PANE);

    /** Weiß: helle Mauern, graue Zierkanten, tiefblaue Dächer, dunkles Holz – ein Märchenschloss im Kleinen. */
    public static final CastleStyle WEISS = new CastleStyle(
            Blocks.QUARTZ_BRICKS, Blocks.CALCITE, Blocks.DIORITE, Blocks.QUARTZ_STAIRS,
            Blocks.QUARTZ_SLAB, Blocks.DIORITE_WALL,
            Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS,
            Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE_STAIRS, Blocks.POLISHED_ANDESITE_SLAB,
            Blocks.DARK_PRISMARINE, Blocks.DARK_PRISMARINE_STAIRS, Blocks.DARK_PRISMARINE_SLAB,
            Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB,
            Blocks.DARK_OAK_FENCE, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR,
            Blocks.SMOOTH_STONE, Blocks.GRAVEL, Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE));

    /** Schiefer: dunkle Tiefenschiefer-Quader im Norden, Fichtenschindeln und Fichtenholz. */
    public static final CastleStyle SCHIEFER = new CastleStyle(
            Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE_BRICK_STAIRS,
            Blocks.DEEPSLATE_BRICK_SLAB, Blocks.DEEPSLATE_BRICK_WALL,
            Blocks.COBBLESTONE, Blocks.COBBLESTONE_STAIRS,
            Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE_STAIRS, Blocks.POLISHED_DEEPSLATE_SLAB,
            Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB,
            Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB,
            Blocks.SPRUCE_FENCE, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR,
            Blocks.POLISHED_DEEPSLATE, Blocks.GRAVEL, Blocks.GLASS_PANE);

    /** Lehm: Lehmziegel auf rotem Granit, Zierstein aus Sandstein, Akaziendächer. */
    public static final CastleStyle LEHM = new CastleStyle(
            Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.MUD_BRICKS, Blocks.MUD_BRICK_STAIRS,
            Blocks.MUD_BRICK_SLAB, Blocks.MUD_BRICK_WALL,
            Blocks.POLISHED_GRANITE, Blocks.POLISHED_GRANITE_STAIRS,
            Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.SMOOTH_SANDSTONE_SLAB,
            Blocks.ACACIA_PLANKS, Blocks.ACACIA_STAIRS, Blocks.ACACIA_SLAB,
            Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB,
            Blocks.DARK_OAK_FENCE, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR,
            Blocks.PACKED_MUD, Blocks.COARSE_DIRT, Blocks.GLASS_PANE);

    /** Rotsand: roter Sandstein auf schwarzem Sockel, schwarze Dächer. */
    public static final CastleStyle ROTSAND = new CastleStyle(
            Blocks.SMOOTH_RED_SANDSTONE, Blocks.RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE_STAIRS,
            Blocks.SMOOTH_RED_SANDSTONE_SLAB, Blocks.RED_SANDSTONE_WALL,
            Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_STAIRS,
            Blocks.RED_SANDSTONE, Blocks.RED_SANDSTONE_STAIRS, Blocks.RED_SANDSTONE_SLAB,
            Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB,
            Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB,
            Blocks.DARK_OAK_FENCE, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR,
            Blocks.CUT_RED_SANDSTONE, Blocks.COARSE_DIRT, Blocks.GLASS_PANE);

    /** Das Klima am Sitz eines Reichs: danach baut ein kleineres Reich (Lehm in der Steppe, Schiefer im Norden). */
    public enum Climate {
        TEMPERATE, COLD, ARID;

        /** Nach der Grundtemperatur der Landschaft (Wüste und Savanne 2,0; Taiga 0,25; verschneite Ebene 0). */
        public static Climate of(Biome biome) {
            float t = biome.getBaseTemperature();
            return t >= 1.5f ? ARID : t < 0.3f ? COLD : TEMPERATE;
        }

        public static Climate byOrdinal(int ordinal) {
            return values()[Math.floorMod(ordinal, values().length)];
        }
    }

    private static final CastleStyle[] TEMPERATE_STYLES = {FELDSTEIN, TUFF, BACKSTEIN, WEISS, EISENMARK};
    private static final CastleStyle[] COLD_STYLES = {FELDSTEIN, TUFF, SCHIEFER, EISENMARK};
    private static final CastleStyle[] ARID_STYLES = {LEHM, ROTSAND, DORNFELS};

    /** Die Bauweise eines Reichs (die großen Reiche haben je ihre eigene). */
    public static CastleStyle of(Realm realm) {
        return switch (realm.ordinal()) {
            case 1 -> RABENSTEIN;
            case 2 -> DORNFELS;
            case 3 -> SILBERAU;
            default -> EISENMARK;
        };
    }

    /**
     * Die Bauweise am Sitz eines Reichs: die großen Reiche bauen immer gleich, ein kleineres Reich wählt nach seiner Kennung eine
     * der Bauweisen, die zum Klima passen.
     */
    public static CastleStyle of(Realm realm, Climate climate) {
        if (realm.great()) {
            return of(realm);
        }
        CastleStyle[] pool = switch (climate) {
            case COLD -> COLD_STYLES;
            case ARID -> ARID_STYLES;
            default -> TEMPERATE_STYLES;
        };
        long mix = (realm.seed() + 0x632BE59BD9B4E019L) * 0x9E3779B97F4A7C15L;
        return pool[(int) Math.floorMod(mix >>> 33, (long) pool.length)];
    }
}
