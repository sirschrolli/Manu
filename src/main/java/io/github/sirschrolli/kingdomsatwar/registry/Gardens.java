package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.garden.BlossomVineBlock;
import io.github.sirschrolli.kingdomsatwar.block.garden.GardenDecorBlock;
import io.github.sirschrolli.kingdomsatwar.block.garden.RoseArchBlock;
import io.github.sirschrolli.kingdomsatwar.block.garden.TallDecorBlock;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Gärten und Statuen (seit 3.2.1): der Statuensockel, vier Statuen aus weißem Kalzit (Ritter, König, Drache, Löwe), der
 * Rosenbogen und drei Formschnitte im Tontopf (Kugel, Kegel, Etagen). Die Gärten selbst sind Baupläne der Siedlung
 * ({@link io.github.sirschrolli.kingdomsatwar.economy.town.GardenDesigns}).
 */
public final class Gardens {
    private Gardens() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    // ---------------------------------------------------------------- Sockel und Statuen

    /** Ein Sockel aus Steinziegeln mit Gesims: Darauf gehört eine Statue. Ein voller Block, damit alles darauf steht. */
    public static final DeferredBlock<Block> STATUE_PEDESTAL = ModBlocks.blockWithItem("statue_pedestal", Block::new,
            p -> p.mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(1.5f, 6.0f)
                    .sound(SoundType.STONE).noOcclusion(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("statue_pedestal", 1)), ModBlocks.BUILDING_TAB);

    public static final DeferredBlock<TallDecorBlock> KNIGHT_STATUE = statue("knight_statue",
            Block.box(2, 0, 2, 14, 16, 14), Block.box(3, 0, 4, 13, 13, 12));
    public static final DeferredBlock<TallDecorBlock> KING_STATUE = statue("king_statue",
            Block.box(2, 0, 2, 14, 16, 14), Block.box(2, 0, 3, 14, 13.5, 12.5));
    public static final DeferredBlock<TallDecorBlock> DRAGON_STATUE = statue("dragon_statue",
            Block.box(1.5, 0, 0.5, 14.5, 16, 15), Block.box(1.5, 0, 0.5, 14.5, 13, 14));
    public static final DeferredBlock<TallDecorBlock> LION_STATUE = statue("lion_statue",
            Block.box(2, 0, 1.5, 14, 16, 14.5), Block.box(3.5, 0, 2.5, 12.5, 4.5, 10.5));

    /** Die Statuen in fester Reihenfolge (für Gärten, Vorführung und Prüfungen). */
    public static final List<DeferredBlock<TallDecorBlock>> STATUES = List.of(KNIGHT_STATUE, KING_STATUE, DRAGON_STATUE, LION_STATUE);

    // ---------------------------------------------------------------- Rosenbogen und Formschnitt

    public static final DeferredBlock<RoseArchBlock> ROSE_ARCH = ModBlocks.blockWithItem("rose_arch", RoseArchBlock::new,
            p -> p.mapColor(MapColor.PLANT).strength(1.0f).sound(SoundType.AZALEA_LEAVES).noOcclusion().ignitedByLava()
                    .pushReaction(PushReaction.POPPED),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("rose_arch", 2)), ModBlocks.BUILDING_TAB);

    public static final DeferredBlock<GardenDecorBlock> TOPIARY_BALL = ModBlocks.blockWithItem("topiary_ball",
            p -> new GardenDecorBlock(Block.box(3.5, 0, 3.5, 12.5, 16, 12.5), p), Gardens::topiary,
            ip -> ip.component(DataComponents.LORE, ModItems.lore("topiary", 1)), ModBlocks.BUILDING_TAB);
    public static final DeferredBlock<TallDecorBlock> TOPIARY_CONE = ModBlocks.blockWithItem("topiary_cone",
            p -> new TallDecorBlock(Block.box(2.5, 0, 2.5, 13.5, 16, 13.5), Block.box(4.5, 0, 4.5, 11.5, 13.5, 11.5), p), Gardens::topiary,
            ip -> ip.component(DataComponents.LORE, ModItems.lore("topiary", 1)), ModBlocks.BUILDING_TAB);
    public static final DeferredBlock<TallDecorBlock> TOPIARY_TIERS = ModBlocks.blockWithItem("topiary_tiers",
            p -> new TallDecorBlock(Block.box(4, 0, 4, 12, 16, 12), Block.box(5, 0, 5, 11, 11.5, 11), p), Gardens::topiary,
            ip -> ip.component(DataComponents.LORE, ModItems.lore("topiary", 1)), ModBlocks.BUILDING_TAB);

    /** Die Formschnitte in fester Reihenfolge. */
    public static final List<DeferredBlock<? extends Block>> TOPIARIES = List.of(TOPIARY_BALL, TOPIARY_CONE, TOPIARY_TIERS);

    // ---------------------------------------------------------------- Blütenranken (seit 2.0, die Hängenden Gärten)

    public static final DeferredBlock<BlossomVineBlock> PURPLE_BLOSSOM_VINE = vine("purple", MapColor.COLOR_PURPLE);
    public static final DeferredBlock<BlossomVineBlock> PINK_BLOSSOM_VINE = vine("pink", MapColor.COLOR_PINK);
    public static final DeferredBlock<BlossomVineBlock> WHITE_BLOSSOM_VINE = vine("white", MapColor.WOOL);
    public static final DeferredBlock<BlossomVineBlock> YELLOW_BLOSSOM_VINE = vine("yellow", MapColor.COLOR_YELLOW);
    /** Die Ranken in fester Reihenfolge; der Farbname steht vorn in der Kennung. */
    public static final List<DeferredBlock<BlossomVineBlock>> BLOSSOM_VINES = List.of(PURPLE_BLOSSOM_VINE, PINK_BLOSSOM_VINE, WHITE_BLOSSOM_VINE, YELLOW_BLOSSOM_VINE);

    private static DeferredBlock<BlossomVineBlock> vine(String color, MapColor map) {
        return ModBlocks.blockWithItem(color + "_blossom_vine", BlossomVineBlock::new,
                p -> p.mapColor(map).strength(0.2f).sound(SoundType.VINE).noCollision().noOcclusion().ignitedByLava().pushReaction(PushReaction.POPPED),
                ip -> ip.component(DataComponents.LORE, ModItems.lore("blossom_vine", 1)), ModBlocks.BUILDING_TAB);
    }

    private static DeferredBlock<TallDecorBlock> statue(String name, VoxelShape lower, VoxelShape upper) {
        return ModBlocks.blockWithItem(name, p -> new TallDecorBlock(lower, upper, p),
                p -> p.mapColor(MapColor.QUARTZ).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(1.5f, 6.0f)
                        .sound(SoundType.CALCITE).noOcclusion().pushReaction(PushReaction.IMMOVEABLE),
                ip -> ip.component(DataComponents.LORE, ModItems.lore("statue", 1)), ModBlocks.BUILDING_TAB);
    }

    private static BlockBehaviour.Properties topiary(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.PLANT).strength(0.8f).sound(SoundType.AZALEA_LEAVES).noOcclusion().ignitedByLava()
                .pushReaction(PushReaction.POPPED);
    }
}
