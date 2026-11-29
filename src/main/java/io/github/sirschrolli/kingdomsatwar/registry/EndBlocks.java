package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.end.EndMossBlock;
import io.github.sirschrolli.kingdomsatwar.block.end.EndPlantBlock;
import io.github.sirschrolli.kingdomsatwar.block.end.EndSaplingBlock;
import io.github.sirschrolli.kingdomsatwar.end.EndRealms;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Die Blöcke der End-Biome (seit 2.0):
 * <ul>
 *     <li><b>Enderholz</b> – Bäume mit violettschwarzer Rinde, in der tealfarbene Adern leuchten, und einer Schirmkrone aus
 *     Laub in der Farbe der Enderperlen (im Enderwald und im Perlenhain); ein ganzer Holzsatz mit Brettern, Treppe, Stufe,
 *     Zaun, Tor, Tür und Falltür. Der Setzling wächst auch ohne Licht.</li>
 *     <li><b>Endermoos</b> und <b>Chorusmoos</b> – Moos auf dem Endstein (teal im Enderwald, flieder im Chorusdickicht). Abgebaut
 *     bleibt nur der Endstein (mit Behutsamkeit das Moos); zugedeckt stirbt es ab.</li>
 *     <li><b>Enderfarn</b> und <b>Enderglocke</b> – die Pflanzen auf dem Moos; die Glocken leuchten.</li>
 * </ul>
 */
public final class EndBlocks {
    private EndBlocks() {}

    /** Lädt die Klasse (Registrierung der Blöcke und Gegenstände). */
    public static void init() {}

    // =====================================================================================
    // Enderholz
    // =====================================================================================

    public static final DeferredBlock<RotatedPillarBlock> ENDERWOOD_LOG = log("enderwood_log", MapColor.COLOR_BLACK, 2);
    public static final DeferredBlock<RotatedPillarBlock> ENDERWOOD_WOOD = log("enderwood_wood", MapColor.COLOR_BLACK, 2);
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_ENDERWOOD_LOG = log("stripped_enderwood_log", MapColor.COLOR_PURPLE, 0);
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_ENDERWOOD_WOOD = log("stripped_enderwood_wood", MapColor.COLOR_PURPLE, 0);
    /** Enderholzbretter: rauchviolett mit tealfarbenen Maserstrichen (auch als Treppe und Stufe). */
    public static final BuildingSet ENDERWOOD_PLANKS = ModBlocks.buildingSet("enderwood_planks", "enderwood_plank",
            p -> p.mapColor(MapColor.COLOR_PURPLE).instrument(NoteBlockInstrument.BASS).strength(2.0f, 3.0f).sound(SoundType.NETHER_WOOD)
                    .ignitedByLava(),
            false, BuildingSet.Tool.AXE, ModBlocks.NATURE_TAB);
    public static final DeferredBlock<DoorBlock> ENDERWOOD_DOOR = door("enderwood_door");
    public static final DeferredBlock<TrapDoorBlock> ENDERWOOD_TRAPDOOR = ModBlocks.blockWithItem("enderwood_trapdoor",
            p -> new TrapDoorBlock(BlockSetType.CRIMSON, p),
            p -> p.mapColor(MapColor.COLOR_PURPLE).instrument(NoteBlockInstrument.BASS).strength(3.0f).noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false).ignitedByLava(),
            UnaryOperator.identity(), ModBlocks.NATURE_TAB);
    public static final DeferredBlock<FenceBlock> ENDERWOOD_FENCE = ModBlocks.blockWithItem("enderwood_fence", FenceBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).forceSolidOn().instrument(NoteBlockInstrument.BASS).strength(2.0f, 3.0f)
                    .sound(SoundType.NETHER_WOOD).ignitedByLava(),
            ip -> ip.cookingFuel(net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.COOKING_TIME_WOOD_BLOCKS),
            ModBlocks.NATURE_TAB);
    public static final DeferredBlock<FenceGateBlock> ENDERWOOD_FENCE_GATE = ModBlocks.blockWithItem("enderwood_fence_gate",
            p -> new FenceGateBlock(WoodType.CRIMSON, p),
            p -> p.mapColor(MapColor.COLOR_PURPLE).forceSolidOn().instrument(NoteBlockInstrument.BASS).strength(2.0f, 3.0f).ignitedByLava(),
            ip -> ip.cookingFuel(net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.COOKING_TIME_WOOD_BLOCKS),
            ModBlocks.NATURE_TAB);
    /** Enderlaub: Perlenteal, leuchtet schwach; ab und zu steigen Teilchen wie aus einem Enderportal auf. */
    public static final DeferredBlock<UntintedParticleLeavesBlock> ENDERWOOD_LEAVES = ModBlocks.blockWithItem("enderwood_leaves",
            p -> new UntintedParticleLeavesBlock(0.01f, ParticleTypes.REVERSE_PORTAL, AmbientLeavesBlockSoundPlayer.noAmbientSound(), p),
            p -> p.mapColor(MapColor.COLOR_CYAN).strength(0.2f).randomTicks().sound(SoundType.AZALEA_LEAVES).noOcclusion().lightLevel(s -> 7)
                    .isValidSpawn((state, level, pos, type) -> false).isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos, box) -> false).ignitedByLava().pushReaction(PushReaction.POPPED)
                    .isRedstoneConductor((state, level, pos) -> false),
            UnaryOperator.identity(), ModBlocks.NATURE_TAB);
    public static final DeferredBlock<EndSaplingBlock> ENDERWOOD_SAPLING = ModBlocks.blockWithItem("enderwood_sapling",
            p -> new EndSaplingBlock(new TreeGrower("kingdomsatwar_enderwood", WeightedList.<net.minecraft.resources.ResourceKey<
                    net.minecraft.world.level.levelgen.feature.Feature>>builder().add(EndRealms.ENDER_TREE, 3).add(EndRealms.SMALL_ENDER_TREE, 2)
                    .build(), WeightedList.of(), WeightedList.of(), null), p),
            p -> p.mapColor(MapColor.COLOR_CYAN).noCollision().randomTicks().instabreak().sound(SoundType.AZALEA)
                    .pushReaction(PushReaction.POPPED).lightLevel(s -> 3),
            ip -> ip.compostable(net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.COMPOSTABLE_LOW),
            ModBlocks.NATURE_TAB);
    public static final DeferredBlock<FlowerPotBlock> POTTED_ENDERWOOD_SAPLING = ModBlocks.BLOCKS.registerBlock("potted_enderwood_sapling",
            p -> new FlowerPotBlock(() -> (FlowerPotBlock) Blocks.FLOWER_POT, ENDERWOOD_SAPLING, p),
            p -> p.instabreak().noOcclusion().pushReaction(PushReaction.POPPED).lightLevel(s -> 3));

    // =====================================================================================
    // Moos und Pflanzen
    // =====================================================================================

    public static final DeferredBlock<EndMossBlock> ENDER_MOSS = moss("ender_moss", MapColor.COLOR_CYAN);
    public static final DeferredBlock<EndMossBlock> CHORUS_MOSS = moss("chorus_moss", MapColor.COLOR_PURPLE);
    public static final DeferredBlock<EndPlantBlock> ENDER_FERN = ModBlocks.blockWithItem("ender_fern", EndPlantBlock::new,
            p -> p.mapColor(MapColor.COLOR_CYAN).replaceable().noCollision().instabreak().sound(SoundType.GRASS)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XYZ).ignitedByLava()
                    .pushReaction(PushReaction.POPPED),
            ip -> ip.compostable(net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.COMPOSTABLE_LOW),
            ModBlocks.NATURE_TAB);
    /** Enderglocke: zwei blassblaue Glocken an einem gebogenen Stiel; sie leuchten. */
    public static final DeferredBlock<EndPlantBlock> ENDER_BELL = ModBlocks.blockWithItem("ender_bell", EndPlantBlock::new,
            p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).noCollision().instabreak().sound(SoundType.AZALEA).lightLevel(s -> 10)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.POPPED),
            ip -> ip.compostable(net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.COMPOSTABLE_MEDIUM),
            ModBlocks.NATURE_TAB);
    public static final DeferredBlock<FlowerPotBlock> POTTED_ENDER_FERN = ModBlocks.BLOCKS.registerBlock("potted_ender_fern",
            p -> new FlowerPotBlock(() -> (FlowerPotBlock) Blocks.FLOWER_POT, ENDER_FERN, p),
            p -> p.instabreak().noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredBlock<FlowerPotBlock> POTTED_ENDER_BELL = ModBlocks.BLOCKS.registerBlock("potted_ender_bell",
            p -> new FlowerPotBlock(() -> (FlowerPotBlock) Blocks.FLOWER_POT, ENDER_BELL, p),
            p -> p.instabreak().noOcclusion().pushReaction(PushReaction.POPPED).lightLevel(s -> 10));

    // =====================================================================================
    // Sternquarzklüfte und Enderpilzwald (seit 2.0)
    // =====================================================================================

    /** Sternquarz: ein blasser, von innen leuchtender Kristall, der in Spitzen aus den Klüften wächst. */
    public static final DeferredBlock<net.minecraft.world.level.block.Block> STAR_QUARTZ = ModBlocks.blockWithItem("star_quartz",
            net.minecraft.world.level.block.Block::new,
            p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.5f).sound(SoundType.AMETHYST).requiresCorrectToolForDrops().lightLevel(s -> 7),
            UnaryOperator.identity(), ModBlocks.NATURE_TAB);
    /** Sternquarzdruse: eine Gruppe Kristallspitzen auf dem Boden und an den Spitzen. */
    public static final DeferredBlock<net.minecraft.world.level.block.AmethystClusterBlock> STAR_QUARTZ_CLUSTER = ModBlocks.blockWithItem(
            "star_quartz_cluster", p -> new net.minecraft.world.level.block.AmethystClusterBlock(7.0f, 3.0f, p),
            p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).forceSolidOn().noOcclusion().strength(1.5f).sound(SoundType.AMETHYST_CLUSTER)
                    .lightLevel(s -> 6).pushReaction(PushReaction.POPPED),
            UnaryOperator.identity(), ModBlocks.NATURE_TAB);
    /** Endermyzel: violettes Pilzgeflecht auf dem Endstein, im Enderpilzwald. */
    public static final DeferredBlock<EndMossBlock> ENDER_MYCELIUM = moss("ender_mycelium", MapColor.COLOR_MAGENTA);
    /** Hut eines Riesen-Enderpilzes: tiefviolett mit leuchtenden, türkisen Tupfen. */
    public static final DeferredBlock<net.minecraft.world.level.block.HugeMushroomBlock> ENDER_MUSHROOM_CAP = ModBlocks.blockWithItem(
            "ender_mushroom_cap", net.minecraft.world.level.block.HugeMushroomBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).instrument(NoteBlockInstrument.BASS).strength(0.2f).sound(SoundType.WOOD).ignitedByLava()
                    .lightLevel(s -> 8),
            UnaryOperator.identity(), ModBlocks.NATURE_TAB);
    /** Stiel eines Riesen-Enderpilzes: blass fliederfarben, faserig. */
    public static final DeferredBlock<net.minecraft.world.level.block.HugeMushroomBlock> ENDER_MUSHROOM_STEM = ModBlocks.blockWithItem(
            "ender_mushroom_stem", net.minecraft.world.level.block.HugeMushroomBlock::new,
            p -> p.mapColor(MapColor.TERRACOTTA_WHITE).instrument(NoteBlockInstrument.BASS).strength(0.2f).sound(SoundType.WOOD).ignitedByLava(),
            UnaryOperator.identity(), ModBlocks.NATURE_TAB);
    /** Enderpilz: ein kleiner leuchtender Pilz auf dem Endermyzel. */
    public static final DeferredBlock<EndPlantBlock> ENDER_SHROOM = ModBlocks.blockWithItem("ender_shroom", EndPlantBlock::new,
            p -> p.mapColor(MapColor.COLOR_MAGENTA).noCollision().instabreak().sound(SoundType.FUNGUS).lightLevel(s -> 7)
                    .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.POPPED),
            ip -> ip.compostable(net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.COMPOSTABLE_MEDIUM),
            ModBlocks.NATURE_TAB);
    public static final DeferredBlock<FlowerPotBlock> POTTED_ENDER_SHROOM = ModBlocks.BLOCKS.registerBlock("potted_ender_shroom",
            p -> new FlowerPotBlock(() -> (FlowerPotBlock) Blocks.FLOWER_POT, ENDER_SHROOM, p),
            p -> p.instabreak().noOcclusion().pushReaction(PushReaction.POPPED).lightLevel(s -> 7));

    /** Die Stämme und Hölzer (für Tags, Brennbarkeit und das Entrinden). */
    public static List<DeferredBlock<RotatedPillarBlock>> logs() {
        return List.of(ENDERWOOD_LOG, ENDERWOOD_WOOD, STRIPPED_ENDERWOOD_LOG, STRIPPED_ENDERWOOD_WOOD);
    }

    private static DeferredBlock<RotatedPillarBlock> log(String name, MapColor color, int light) {
        return ModBlocks.blockWithItem(name, RotatedPillarBlock::new,
                p -> p.mapColor(color).instrument(NoteBlockInstrument.BASS).strength(2.0f).sound(SoundType.NETHER_WOOD).ignitedByLava()
                        .lightLevel(s -> light),
                ip -> ip.cookingFuel(net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.COOKING_TIME_WOOD_BLOCKS),
                ModBlocks.NATURE_TAB);
    }

    private static DeferredBlock<EndMossBlock> moss(String name, MapColor color) {
        return ModBlocks.blockWithItem(name, EndMossBlock::new,
                p -> p.mapColor(color).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(3.0f, 9.0f)
                        .sound(SoundType.NYLIUM).randomTicks(),
                UnaryOperator.identity(), ModBlocks.NATURE_TAB);
    }

    private static DeferredBlock<DoorBlock> door(String name) {
        DeferredBlock<DoorBlock> block = ModBlocks.BLOCKS.registerBlock(name, p -> new DoorBlock(BlockSetType.CRIMSON, p),
                p -> p.mapColor(MapColor.COLOR_PURPLE).instrument(NoteBlockInstrument.BASS).strength(3.0f).noOcclusion().ignitedByLava()
                        .pushReaction(PushReaction.POPPED));
        ModBlocks.NATURE_TAB.add(ModItems.ITEMS.registerItem(name, p -> new net.minecraft.world.item.DoubleHighBlockItem(block.get(), p),
                Item.Properties::useBlockDescriptionPrefix));
        return block;
    }
}
