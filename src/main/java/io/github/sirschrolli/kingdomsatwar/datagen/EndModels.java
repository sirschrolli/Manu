package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.registry.EndBlocks;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der End-Biome (2.0): das Enderholz (Stämme, Bretter, Tür, Falltür, Zaun, Tor, Laub, Setzling), Endermoos und
 * Chorusmoos (wie Gras: oben das Moos, an den Seiten der Endstein von Minecraft mit überhängendem Saum) und die Pflanzen.
 */
final class EndModels {
    private EndModels() {}

    private static final TextureSlot OVERLAY = TextureSlot.create("overlay");
    private static final ModelTemplate MOSS_BLOCK = ExtendedModelTemplateBuilder.builder()
            .parent(Identifier.withDefaultNamespace("block/grass_block"))
            .requiredTextureSlot(TextureSlot.BOTTOM)
            .requiredTextureSlot(TextureSlot.TOP)
            .requiredTextureSlot(TextureSlot.SIDE)
            .requiredTextureSlot(OVERLAY)
            .requiredTextureSlot(TextureSlot.PARTICLE)
            .build();

    static void register(BlockModelGenerators blocks, ItemModelGenerators items) {
        blocks.woodProvider(EndBlocks.ENDERWOOD_LOG.get()).logWithHorizontal(EndBlocks.ENDERWOOD_LOG.get()).wood(EndBlocks.ENDERWOOD_WOOD.get());
        blocks.woodProvider(EndBlocks.STRIPPED_ENDERWOOD_LOG.get()).logWithHorizontal(EndBlocks.STRIPPED_ENDERWOOD_LOG.get())
                .wood(EndBlocks.STRIPPED_ENDERWOOD_WOOD.get());
        blocks.createTrivialBlock(EndBlocks.ENDERWOOD_LEAVES.get(), TexturedModel.LEAVES);
        blocks.createPlantWithDefaultItem(EndBlocks.ENDERWOOD_SAPLING.get(), EndBlocks.POTTED_ENDERWOOD_SAPLING.get(),
                BlockModelGenerators.PlantType.NOT_TINTED);
        blocks.createDoor(EndBlocks.ENDERWOOD_DOOR.get());
        blocks.createOrientableTrapdoor(EndBlocks.ENDERWOOD_TRAPDOOR.get());
        blocks.familyWithExistingFullBlock(EndBlocks.ENDERWOOD_PLANKS.base().get())
                .fence(EndBlocks.ENDERWOOD_FENCE.get())
                .fenceGate(EndBlocks.ENDERWOOD_FENCE_GATE.get());

        moss(blocks, EndBlocks.ENDER_MOSS.get());
        moss(blocks, EndBlocks.CHORUS_MOSS.get());

        blocks.createPlantWithDefaultItem(EndBlocks.ENDER_FERN.get(), EndBlocks.POTTED_ENDER_FERN.get(), BlockModelGenerators.PlantType.NOT_TINTED);
        blocks.createPlantWithDefaultItem(EndBlocks.ENDER_BELL.get(), EndBlocks.POTTED_ENDER_BELL.get(),
                BlockModelGenerators.PlantType.NOT_TINTED);

        // Sternquarzklüfte und Enderpilzwald (seit 2.0)
        blocks.createTrivialCube(EndBlocks.STAR_QUARTZ.get());
        blocks.createAmethystCluster(EndBlocks.STAR_QUARTZ_CLUSTER.get());
        blocks.registerSimpleFlatItemModel(EndBlocks.STAR_QUARTZ_CLUSTER.get());
        moss(blocks, EndBlocks.ENDER_MYCELIUM.get());
        blocks.createMushroomBlock(EndBlocks.ENDER_MUSHROOM_CAP.get());
        blocks.createMushroomBlock(EndBlocks.ENDER_MUSHROOM_STEM.get());
        blocks.createPlantWithDefaultItem(EndBlocks.ENDER_SHROOM.get(), EndBlocks.POTTED_ENDER_SHROOM.get(),
                BlockModelGenerators.PlantType.NOT_TINTED);
    }

    /** Moos auf Endstein: oben das Moos, unten und an den Seiten der Endstein von Minecraft, darüber der Saum. */
    private static void moss(BlockModelGenerators blocks, Block moss) {
        Material endStone = new Material(Identifier.withDefaultNamespace("block/end_stone"));
        TextureMapping mapping = new TextureMapping()
                .put(TextureSlot.BOTTOM, endStone)
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(moss, "_top"))
                .put(TextureSlot.SIDE, endStone)
                .put(OVERLAY, TextureMapping.getBlockTexture(moss, "_side_overlay"))
                .put(TextureSlot.PARTICLE, endStone);
        Identifier model = MOSS_BLOCK.create(moss, mapping, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(moss,
                BlockModelGenerators.createRotatedVariants(BlockModelGenerators.plainModel(model))));
    }
}
