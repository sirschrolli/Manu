package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlock;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/**
 * Die Blockzustände der Kochtische (seit 2.0 fünfzehn): Ihre Modelle sind fein geformt und bemalt und liegen fertig unter {@code models/block/kitchen}
 * (gebaut von {@code tools/kueche/teile.py}, vorn ist Norden); was sich darauf bewegt, zeigt {@code client/kitchen/StationRenderer}. Auch die Gerichte haben feine Bilder
 * und 3D-Modelle (siehe {@code ModModelProvider.served} und {@code tools/kueche}).
 */
final class KitchenModels {
    private KitchenModels() {}

    static void register(BlockModelGenerators blocks) {
        for (KitchenStationBlock block : Kitchen.stations()) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            Identifier model = id.withPath(path -> "block/kitchen/" + path);
            // Herd und Backofen haben ein eigenes Modell, wenn das Feuer brennt; an den anderen glimmt es immer
            boolean fire = block.station() == Station.STOVE || block.station() == Station.OVEN;
            litStates(blocks, block, model, fire ? model.withSuffix("_lit") : model);
        }
        // der gedeckte Tisch (2.0) zeigt nur seine Speisen (client/kitchen/ServingRenderer)
        blocks.createParticleOnlyBlock(Kitchen.SERVED_DISH.get(), net.minecraft.world.level.block.Blocks.OAK_PLANKS);
    }

    /** Ausgehend und brennend, in alle vier Richtungen gedreht; der Gegenstand zeigt die kalte Kochstelle. */
    private static void litStates(BlockModelGenerators blocks, Block block, Identifier model, Identifier lit) {
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(KitchenStationBlock.LIT)
                        .select(false, BlockModelGenerators.plainVariant(model))
                        .select(true, BlockModelGenerators.plainVariant(lit)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(model));
    }

    /** Die Gerichte: flache Bilder (in der Hand plastisch). */
    static void registerItems(ItemModelGenerators items) {
        for (Dish dish : Dishes.all()) {
            ModModelProvider.flat(items, dish.item());
        }
    }
}
