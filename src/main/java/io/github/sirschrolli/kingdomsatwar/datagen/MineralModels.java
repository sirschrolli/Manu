package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Backpacks;
import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Minerals;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.world.level.block.Blocks;

/** Modelle der Erze von 2.0: Erze (Einschluss über dem Gestein), Rohstoffblöcke, Rohstücke, Barren, Salz, die Salzspeisen und der Rucksack. */
final class MineralModels {
    private MineralModels() {}

    static void register(BlockModelGenerators blocks, ItemModelGenerators items) {
        ModModelProvider.ore(blocks, Minerals.MITHRIL_ORE, Blocks.STONE, "mithril");
        ModModelProvider.ore(blocks, Minerals.DEEPSLATE_MITHRIL_ORE, Blocks.DEEPSLATE, "mithril");
        ModModelProvider.ore(blocks, Minerals.ROCK_SALT_ORE, Blocks.STONE, "rock_salt");
        ModModelProvider.ore(blocks, Minerals.DEEPSLATE_ROCK_SALT_ORE, Blocks.DEEPSLATE, "rock_salt");
        ModModelProvider.ore(blocks, Minerals.ROSE_QUARTZ_ORE, FaeBlocks.FAESTONE.base().get(), "rose_quartz");
        ModModelProvider.ore(blocks, Minerals.SEA_SILVER_ORE, SeaBlocks.TIDE_STONE.base().get(), "sea_silver");
        ModModelProvider.ore(blocks, Minerals.CHAOS_IRON_ORE, AbyssBlocks.CHAOS_STONE.base().get(), "chaos_iron");
        for (var block : java.util.List.of(Minerals.MITHRIL_BLOCK, Minerals.SALT_BLOCK, Minerals.ROSE_QUARTZ_BLOCK, Minerals.SEA_SILVER_BLOCK,
                Minerals.CHAOS_IRON_BLOCK)) {
            blocks.createTrivialCube(block.get());
        }
        for (var item : java.util.List.of(Minerals.RAW_MITHRIL, Minerals.MITHRIL_INGOT, Minerals.MITHRIL_NUGGET, Minerals.SALT, Minerals.ROSE_QUARTZ,
                Minerals.RAW_SEA_SILVER, Minerals.SEA_SILVER_INGOT, Minerals.RAW_CHAOS_IRON, Minerals.CHAOS_IRON_INGOT)) {
            ModModelProvider.flat(items, item.get());
        }
        // der Rucksack: die Rucksäcke als echte 3D-Modelle (tools/backpack_models.py), Leder und Erweiterung plastisch
        ModModelProvider.model3d(items, Backpacks.BACKPACK.get(), "backpack_3d");
        ModModelProvider.model3d(items, Backpacks.LARGE_BACKPACK.get(), "large_backpack_3d");
        for (var item : java.util.List.of(Backpacks.REINFORCED_LEATHER.get(), Backpacks.BACKPACK_UPGRADE.get())) {
            ModModelProvider.flat(items, item);
        }
        // das Zubehör (2.0): im Inventar flach, in der Hand plastisch
        for (var item : io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems.ITEMS.values()) {
            ModModelProvider.flat(items, item.get());
        }
    }
}
