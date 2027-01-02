package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;

import io.github.sirschrolli.kingdomsatwar.registry.Smithing;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Das Modell des Schmiedeambosses (2.2): ein Eichenklotz, darauf der Amboss mit Fuß, Taille, Bahn, Horn und Absatz, auf der Bahn
 * ein Hammer. Blick nach Norden; der Amboss liegt quer (das Horn nach Westen).
 */
final class SmithingModels {
    static final TextureSlot LOG = TextureSlot.create("log");
    static final TextureSlot LOG_TOP = TextureSlot.create("log_top");
    static final TextureSlot IRON = TextureSlot.create("iron");
    static final TextureSlot IRON_TOP = TextureSlot.create("iron_top");
    static final TextureSlot HANDLE = TextureSlot.create("handle");

    private SmithingModels() {}

    static ModelTemplate anvil() {
        ExtendedModelTemplateBuilder b = builder(LOG, LOG_TOP, IRON, IRON_TOP, HANDLE);
        // der Klotz
        b.element(e -> box(e, 2.5f, 0, 2.5f, 13.5f, 7, 13.5f, d -> d.getAxis() == Direction.Axis.Y ? LOG_TOP : LOG));
        // Fuß, Taille, Bahn
        b.element(e -> box(e, 3, 7, 4, 13, 8.75f, 12, all(IRON)));
        b.element(e -> box(e, 5, 8.75f, 6, 11, 11.25f, 10, all(IRON)));
        // die Bahn: oben die Ambossfläche von Minecraft – sie ist nur in der Mitte (u 3–13) gezeichnet, links und rechts
        // durchsichtig, und läuft der Länge nach; also gedreht und nur ihr fester Teil (sonst klafft an beiden Enden ein Spalt)
        b.element(e -> box(e, 2, 11.25f, 4.75f, 14, 14.75f, 11.25f, all(IRON))
                .face(Direction.UP, f -> f.uvs(4.75f, 2, 11.25f, 14).rotation(com.mojang.math.Quadrant.R90).texture(IRON_TOP)));
        // das Horn nach Westen, der Absatz nach Osten
        b.element(e -> box(e, 0.5f, 12, 6, 2, 14.25f, 10, all(IRON)));
        b.element(e -> box(e, 0, 12.5f, 7, 0.5f, 13.75f, 9, all(IRON)));
        b.element(e -> box(e, 14, 11.75f, 5.75f, 15.5f, 13.75f, 10.25f, all(IRON)));
        // der Hammer auf der Bahn
        b.element(e -> box(e, 3.5f, 14.75f, 9.25f, 9.5f, 15.5f, 10, all(HANDLE)));
        b.element(e -> box(e, 9.5f, 14.75f, 8.25f, 11.5f, 16, 10.75f, all(IRON)));
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        Material iron = new Material(Identifier.withDefaultNamespace("block/anvil"));
        TextureMapping textures = new TextureMapping().put(LOG, new Material(Identifier.withDefaultNamespace("block/oak_log")))
                .put(LOG_TOP, new Material(Identifier.withDefaultNamespace("block/oak_log_top"))).put(IRON, iron)
                .put(IRON_TOP, new Material(Identifier.withDefaultNamespace("block/anvil_top")))
                .put(HANDLE, new Material(Identifier.withDefaultNamespace("block/stripped_spruce_log"))).put(TextureSlot.PARTICLE, iron);
        Block block = Smithing.SMITHING_ANVIL.get();
        Identifier model = anvil().create(block, textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(model));
    }
}
