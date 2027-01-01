package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.sea.DeepPlantBlock;
import io.github.sirschrolli.kingdomsatwar.block.sea.GiantTubeWormsBlock;
import io.github.sirschrolli.kingdomsatwar.block.sea.LanternKelpBlock;
import io.github.sirschrolli.kingdomsatwar.block.sea.LanternKelpPlantBlock;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.util.ColorRGBA;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Was ganz unten im Urmeer liegt und wächst (seit 2.0): der Druckstein, den sechshundert Blöcke Wasser zusammengepresst haben, der bleiche Sand der
 * Knochengründe, der leuchtende Schlick der Laternengärten, die Kristalle der Klüfte – und was dort von selbst leuchtet.
 */
public final class DeepBlocks {
    private DeepBlocks() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    // ------------------------------------------------------------------ Gestein

    /** Druckstein: fast schwarzer, blauvioletter Fels in dünnen, gestauchten Lagen. */
    public static final BuildingSet PRESSURE_STONE = ModBlocks.stoneSet("pressure_stone", "pressure_stone", MapColor.TERRACOTTA_BLUE, SoundType.DEEPSLATE,
            3.0f, SeaBlocks.TAB);
    public static final BuildingSet PRESSURE_STONE_BRICKS = ModBlocks.stoneSet("pressure_stone_bricks", "pressure_stone_brick", MapColor.TERRACOTTA_BLUE,
            SoundType.DEEPSLATE_BRICKS, 3.2f, SeaBlocks.TAB);
    /** Gemeißelter Druckstein: Aus der Platte schaut ein Auge, dessen Rand leuchtet. */
    public static final DeferredBlock<Block> CHISELED_PRESSURE_STONE = rock("chiseled_pressure_stone", Block::new,
            p -> p.mapColor(MapColor.TERRACOTTA_BLUE).strength(3.2f, 6.0f).sound(SoundType.DEEPSLATE_BRICKS).lightLevel(s -> 7));
    /** Aquamarin und Seesilber, wie sie im Druckstein stecken. */
    public static final DeferredBlock<DropExperienceBlock> DEEP_AQUAMARINE_ORE = rock("deep_aquamarine_ore", p -> new DropExperienceBlock(UniformInt.of(3, 7), p),
            p -> p.mapColor(MapColor.TERRACOTTA_BLUE).strength(4.5f, 3.0f).sound(SoundType.DEEPSLATE).lightLevel(s -> 3));
    public static final DeferredBlock<DropExperienceBlock> DEEP_SEA_SILVER_ORE = rock("deep_sea_silver_ore", p -> new DropExperienceBlock(UniformInt.of(1, 4), p),
            p -> p.mapColor(MapColor.TERRACOTTA_BLUE).strength(4.5f, 4.0f).sound(SoundType.DEEPSLATE));
    /** Knochensand: Was von den Riesen übrig bleibt, wenn das Meer lange genug daran reibt. */
    public static final DeferredBlock<ColoredFallingBlock> BONE_SAND = ModBlocks.blockWithItem("bone_sand",
            p -> new ColoredFallingBlock(new ColorRGBA(0xFFCFC6AE), p),
            p -> p.mapColor(MapColor.SAND).instrument(NoteBlockInstrument.SNARE).strength(0.5f).sound(SoundType.SAND), UnaryOperator.identity(), SeaBlocks.TAB);
    /** Leuchtschlick: schwarzgrüner Schlamm, in dem winzige Lichter wohnen. */
    public static final DeferredBlock<Block> LANTERN_SILT = ModBlocks.blockWithItem("lantern_silt", Block::new,
            p -> p.mapColor(MapColor.WARPED_STEM).strength(0.6f).sound(SoundType.MUD).lightLevel(s -> 4), UnaryOperator.identity(), SeaBlocks.TAB);
    /** Tiefenkristall: leuchtet von innen. */
    public static final DeferredBlock<Block> DEEP_CRYSTAL = rock("deep_crystal", Block::new,
            p -> p.mapColor(MapColor.LAPIS).strength(1.5f, 3.0f).sound(SoundType.AMETHYST).lightLevel(s -> 9));

    // ------------------------------------------------------------------ Bewuchs (lebt nur unter Wasser)

    /** Kristallspitzen, die aus Boden, Wand und Decke wachsen. */
    public static final DeferredBlock<AmethystClusterBlock> DEEP_CRYSTAL_CLUSTER = plant("deep_crystal_cluster", p -> new AmethystClusterBlock(14.0f, 12.0f, p),
            MapColor.LAPIS, SoundType.AMETHYST_CLUSTER, 8);
    public static final DeferredBlock<DeepPlantBlock> BONE_CORAL = plant("bone_coral", p -> new DeepPlantBlock(p, DeepPlantBlock.Kind.CORAL),
            MapColor.SAND, SoundType.CORAL_BLOCK, 3);
    public static final DeferredBlock<DeepPlantBlock> GLOW_BELL = plant("glow_bell", p -> new DeepPlantBlock(p, DeepPlantBlock.Kind.BELL),
            MapColor.COLOR_PINK, SoundType.WET_GRASS, 11);
    public static final DeferredBlock<DeepPlantBlock> SPIRAL_FERN = plant("spiral_fern", p -> new DeepPlantBlock(p, DeepPlantBlock.Kind.FERN),
            MapColor.COLOR_CYAN, SoundType.WET_GRASS, 6);
    /** Riesige Röhrenwürmer an den schwarzen Rauchern: Streift man sie, fahren sie in ihre Röhren. */
    public static final DeferredBlock<GiantTubeWormsBlock> GIANT_TUBE_WORMS = plant("giant_tube_worms", GiantTubeWormsBlock::new,
            MapColor.COLOR_RED, SoundType.WET_GRASS, 0);
    /** Laternentang: Ranken bis zwanzig Blöcke hoch, an denen Laternen hängen (Spitze mit Gegenstand, Stängel ohne). */
    public static final DeferredBlock<LanternKelpBlock> LANTERN_KELP = ModBlocks.blockWithItem("lantern_kelp", LanternKelpBlock::new,
            p -> p.mapColor(MapColor.WATER).noCollision().randomTicks().instabreak().sound(SoundType.WET_GRASS).lightLevel(s -> 8)
                    .pushReaction(PushReaction.POPPED),
            UnaryOperator.identity(), SeaBlocks.TAB);
    public static final DeferredBlock<LanternKelpPlantBlock> LANTERN_KELP_PLANT = ModBlocks.BLOCKS.registerBlock("lantern_kelp_plant", LanternKelpPlantBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WATER).noCollision().instabreak().sound(SoundType.WET_GRASS)
                    .lightLevel(s -> s.getValue(LanternKelpPlantBlock.LAMP) ? 13 : 2).pushReaction(PushReaction.POPPED));

    /** Alles, was mit dem Meißel aus dem Druckstein kommt (für die Spitzhacke). */
    public static List<DeferredBlock<? extends Block>> rocks() {
        return List.of(CHISELED_PRESSURE_STONE, DEEP_AQUAMARINE_ORE, DEEP_SEA_SILVER_ORE, DEEP_CRYSTAL, DEEP_CRYSTAL_CLUSTER);
    }

    /** Die Pflanzen und Tiere, die am Grund sitzen. */
    public static List<DeferredBlock<? extends Block>> plants() {
        return List.of(DEEP_CRYSTAL_CLUSTER, BONE_CORAL, GLOW_BELL, SPIRAL_FERN, GIANT_TUBE_WORMS);
    }

    private static <B extends Block> DeferredBlock<B> rock(String name, Function<BlockBehaviour.Properties, B> factory, UnaryOperator<BlockBehaviour.Properties> properties) {
        return ModBlocks.blockWithItem(name, factory, p -> properties.apply(p.instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()),
                UnaryOperator.identity(), SeaBlocks.TAB);
    }

    private static <B extends Block> DeferredBlock<B> plant(String name, Function<BlockBehaviour.Properties, B> factory, MapColor color, SoundType sound, int light) {
        return ModBlocks.blockWithItem(name, factory, p -> p.mapColor(color).noCollision().strength(0.2f).sound(sound).lightLevel(s -> light)
                .pushReaction(PushReaction.POPPED).noOcclusion(), UnaryOperator.identity(), SeaBlocks.TAB);
    }
}
