package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.sea.GiantTubeWormsBlock;
import io.github.sirschrolli.kingdomsatwar.block.sea.LanternKelpPlantBlock;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.DeepFish;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;

/**
 * Modelle vom Grund des tiefen Urmeers (seit 2.0). Die Pflanzen und Kristalle sind aus kleinen Würfeln gebaut ({@code tools/wesen/tiefsee_pflanzen.py} schreibt sie
 * nach {@code models/block/deep}); hier steht nur, welche Fassung wo steht und wie sie gedreht ist. In der Hand zeigt jede ein eigenes, kleineres Bild
 * ({@code models/item/deep}).
 */
final class DeepModels {
    private DeepModels() {}

    static void register(BlockModelGenerators blocks, ItemModelGenerators items) {
        Block stone = DeepBlocks.PRESSURE_STONE.base().get();
        ModModelProvider.glowingCube(blocks, DeepBlocks.CHISELED_PRESSURE_STONE.get());
        // (die Böden liegen in alle vier Richtungen gedreht: sonst sähe man auf weiten Flächen, wie sich das Bild wiederholt)
        Block silt = DeepBlocks.LANTERN_SILT.get();
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(silt,
                BlockModelGenerators.createRotatedVariants(BlockModelGenerators.plainModel(ModModelProvider.glowingCubeModel(blocks, silt)))));
        ModModelProvider.glowingCube(blocks, DeepBlocks.DEEP_CRYSTAL.get());
        blocks.createRotatedVariantBlock(DeepBlocks.BONE_SAND.get());
        ModModelProvider.ore(blocks, DeepBlocks.DEEP_AQUAMARINE_ORE, stone, "aquamarine");
        ModModelProvider.ore(blocks, DeepBlocks.DEEP_SEA_SILVER_ORE, stone, "sea_silver");

        plant(blocks, DeepBlocks.BONE_CORAL.get(), "bone_coral_1", "bone_coral_2", "bone_coral_3");
        plant(blocks, DeepBlocks.GLOW_BELL.get(), "glow_bell");
        plant(blocks, DeepBlocks.SPIRAL_FERN.get(), "spiral_fern");

        Block worms = DeepBlocks.GIANT_TUBE_WORMS.get();
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(worms).with(PropertyDispatch.initial(GiantTubeWormsBlock.HIDDEN).generate(hidden ->
                turned(hidden ? new String[] {"giant_tube_worms_1_hidden", "giant_tube_worms_2_hidden"} : new String[] {"giant_tube_worms_1", "giant_tube_worms_2"}))));
        item(blocks, worms);

        Block cluster = DeepBlocks.DEEP_CRYSTAL_CLUSTER.get();
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(cluster).with(PropertyDispatch.initial(AmethystClusterBlock.FACING).generate(facing -> switch (facing) {
            case UP -> turned("deep_crystal_cluster_1", "deep_crystal_cluster_2");
            case DOWN -> laid(BlockModelGenerators.X_ROT_180);
            case NORTH -> laid(BlockModelGenerators.X_ROT_90);
            case SOUTH -> laid(BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_180));
            case WEST -> laid(BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_270));
            case EAST -> laid(BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_90));
        })));
        item(blocks, cluster);

        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(DeepBlocks.LANTERN_KELP.get(), turned("lantern_kelp")));
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(DeepBlocks.LANTERN_KELP_PLANT.get()).with(PropertyDispatch.initial(LanternKelpPlantBlock.LAMP)
                .generate(lamp -> turned(lamp ? "lantern_kelp_plant_lamp" : "lantern_kelp_plant"))));
        item(blocks, DeepBlocks.LANTERN_KELP.get());

        for (var egg : DeepFish.eggs()) {
            ModModelProvider.flat(items, egg.get());
        }
    }

    private static Identifier model(String name) {
        return KingdomsAtWar.id("block/deep/" + name);
    }

    private static void plant(BlockModelGenerators blocks, Block block, String... models) {
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, turned(models)));
        item(blocks, block);
    }

    private static void item(BlockModelGenerators blocks, Block block) {
        String name = block.builtInRegistryHolder().key().identifier().getPath();
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(KingdomsAtWar.id("item/deep/" + name)));
    }

    /** Jede Fassung in allen vier Richtungen, zufällig je nach Ort. */
    private static MultiVariant turned(String... models) {
        List<Variant> list = new ArrayList<>();
        for (String name : models) {
            Variant plain = BlockModelGenerators.plainModel(model(name));
            list.add(plain);
            list.add(plain.with(BlockModelGenerators.Y_ROT_90));
            list.add(plain.with(BlockModelGenerators.Y_ROT_180));
            list.add(plain.with(BlockModelGenerators.Y_ROT_270));
        }
        return BlockModelGenerators.variants(list.toArray(new Variant[0]));
    }

    /** Die Druse an einer Wand oder Decke. */
    private static MultiVariant laid(VariantMutator turn) {
        return BlockModelGenerators.variants(BlockModelGenerators.plainModel(model("deep_crystal_cluster_1")).with(turn),
                BlockModelGenerators.plainModel(model("deep_crystal_cluster_2")).with(turn));
    }
}
