package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;

import io.github.sirschrolli.kingdomsatwar.registry.Adventures;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Abenteuer (seit 3.1.0): das Wagenrad – liegend gebaut (der Blockzustand stellt es an die Wand oder unter die Decke):
 * ein Kranz aus acht Felgen mit eisernem Reif, acht Speichen, die Nabe mit eiserner Kappe; dazu die Schatulle der Karawane (flach).
 */
final class AdventureModels {
    static final TextureSlot RIM = TextureSlot.create("rim");
    static final TextureSlot TIRE = TextureSlot.create("tire");
    static final TextureSlot SPOKE = TextureSlot.create("spoke");
    static final TextureSlot HUB = TextureSlot.create("hub");

    private AdventureModels() {}

    /** Das Rad, flach am Boden (Mitte bei 8, 8; zwei Pixel stark, die Nabe höher). */
    static ModelTemplate wheel() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(RIM, TIRE, SPOKE, HUB);
        // der Kranz: acht Felgen im Achteck, außen der eiserne Reif
        for (int k = 0; k < 8; k++) {
            float angle = k * 45.0f;
            b.element(e -> e.from(4.9f, 0, 0.5f).to(11.1f, 2, 2)
                    .rotation(r -> r.origin(8, 1, 8).singleAxis(Direction.Axis.Y, angle))
                    .face(Direction.NORTH, f -> f.uvs(4.9f, 7, 11.1f, 9).texture(TIRE))
                    .face(Direction.SOUTH, f -> f.uvs(4.9f, 7, 11.1f, 9).texture(RIM))
                    .face(Direction.UP, f -> f.uvs(4.9f, 0.5f, 11.1f, 2).texture(RIM))
                    .face(Direction.DOWN, f -> f.uvs(4.9f, 0.5f, 11.1f, 2).texture(RIM))
                    .face(Direction.WEST, f -> f.uvs(0.5f, 7, 2, 9).texture(RIM))
                    .face(Direction.EAST, f -> f.uvs(0.5f, 7, 2, 9).texture(RIM)));
        }
        // acht Speichen (vier Stäbe durch die Mitte)
        for (int k = 0; k < 4; k++) {
            float angle = k * 45.0f;
            b.element(e -> box(e, 7.3f, 0.3f, 1.9f, 8.7f, 1.7f, 14.1f, all(SPOKE))
                    .rotation(r -> r.origin(8, 1, 8).singleAxis(Direction.Axis.Y, angle)));
        }
        // die Nabe mit eiserner Kappe
        b.element(e -> box(e, 6, 0, 6, 10, 3, 10, d -> d.getAxis() == Direction.Axis.Y ? HUB : RIM));
        b.element(e -> box(e, 7, 3, 7, 9, 3.5f, 9, all(TIRE)));
        wheelTransforms(b);
        return b.build();
    }

    /**
     * Wie das Rad gehalten und gezeigt wird: im Inventar aufrecht und ein wenig gedreht (man sieht den Reif), in der Hand aufrecht
     * seitlich am Arm, wie man ein Rad trägt; aus eigener Sicht rechts unten.
     */
    private static void wheelTransforms(ExtendedModelTemplateBuilder b) {
        // (die Scheibe liegt unten im Block – gedreht wandert sie zur Seite, darum die Verschiebung)
        b.transform(ItemDisplayContext.GUI, t -> t.rotation(90, 0, 20).translation(-2.2f, 0, 0).scale(0.8f));
        b.transform(ItemDisplayContext.GROUND, t -> t.rotation(90, 0, 0).translation(0, 3, 0).scale(0.4f));
        b.transform(ItemDisplayContext.FIXED, t -> t.rotation(90, 0, 0).translation(0, 0, -7).scale(0.9f));
        b.transform(ItemDisplayContext.ON_SHELF, t -> t.rotation(90, 0, 0).translation(0, 0, -7).scale(0.9f));
        b.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(0, 0, 90).translation(1, 0, 0).scale(0.5f));
        b.transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(0, 0, 90).translation(1, 0, 0).scale(0.5f));
        b.transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(90, 20, 0).translation(1, 3, 0).scale(0.45f));
        b.transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(90, 20, 0).translation(1, 3, 0).scale(0.45f));
    }

    static void register(BlockModelGenerators blocks) {
        Block block = Adventures.WAGON_WHEEL.get();
        TextureMapping textures = new TextureMapping().put(RIM, vanilla("stripped_spruce_log")).put(TIRE, vanilla("anvil"))
                .put(SPOKE, vanilla("stripped_spruce_log")).put(HUB, vanilla("spruce_log_top"))
                .put(TextureSlot.PARTICLE, vanilla("stripped_spruce_log"));
        Identifier model = wheel().create(block, textures, blocks.modelOutput);
        // liegend, an der Wand (aufgestellt, die Scheibe an der Wand), unter der Decke – wie ein Knopf, ohne die Textur festzuhalten
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(PropertyDispatch.modify(BlockStateProperties.ATTACH_FACE, BlockStateProperties.HORIZONTAL_FACING)
                        .select(AttachFace.FLOOR, Direction.EAST, BlockModelGenerators.Y_ROT_90)
                        .select(AttachFace.FLOOR, Direction.WEST, BlockModelGenerators.Y_ROT_270)
                        .select(AttachFace.FLOOR, Direction.SOUTH, BlockModelGenerators.Y_ROT_180)
                        .select(AttachFace.FLOOR, Direction.NORTH, BlockModelGenerators.NOP)
                        .select(AttachFace.WALL, Direction.EAST, BlockModelGenerators.Y_ROT_90.then(BlockModelGenerators.X_ROT_90))
                        .select(AttachFace.WALL, Direction.WEST, BlockModelGenerators.Y_ROT_270.then(BlockModelGenerators.X_ROT_90))
                        .select(AttachFace.WALL, Direction.SOUTH, BlockModelGenerators.Y_ROT_180.then(BlockModelGenerators.X_ROT_90))
                        .select(AttachFace.WALL, Direction.NORTH, BlockModelGenerators.X_ROT_90)
                        .select(AttachFace.CEILING, Direction.EAST, BlockModelGenerators.Y_ROT_270.then(BlockModelGenerators.X_ROT_180))
                        .select(AttachFace.CEILING, Direction.WEST, BlockModelGenerators.Y_ROT_90.then(BlockModelGenerators.X_ROT_180))
                        .select(AttachFace.CEILING, Direction.SOUTH, BlockModelGenerators.X_ROT_180)
                        .select(AttachFace.CEILING, Direction.NORTH, BlockModelGenerators.Y_ROT_180.then(BlockModelGenerators.X_ROT_180))));
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(model));
    }

    static void registerItems(ItemModelGenerators items) {
        items.generateFlatItem(Adventures.CARAVAN_CASKET.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(Adventures.MINOTAUR_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        // der Nekromant (3.5.0)
        items.generateFlatItem(io.github.sirschrolli.kingdomsatwar.registry.Foes.NECROMANCER_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(io.github.sirschrolli.kingdomsatwar.registry.Foes.CYCLOPS_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(io.github.sirschrolli.kingdomsatwar.registry.Foes.WILD_HUNTSMAN_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(io.github.sirschrolli.kingdomsatwar.registry.Foes.GHOST_RIDER_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(io.github.sirschrolli.kingdomsatwar.registry.Foes.GHOST_HOUND_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(Adventures.PIRATE_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(Adventures.PIRATE_CAPTAIN_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
    }

    private static Material vanilla(String name) {
        return new Material(Identifier.withDefaultNamespace("block/" + name));
    }
}
