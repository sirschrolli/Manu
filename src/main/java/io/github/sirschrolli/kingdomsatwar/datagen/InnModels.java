package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Herberge (seit 3.2.6), mit der Vorderseite nach Norden gebaut und über den Blockzustand gedreht.
 *
 * <ul>
 *   <li>Das Gästebuch: ein Pult aus Eiche (Platte, Zarge, vier Beine), darauf das aufgeschlagene Buch der Gäste in grünem Leder,
 *   hinten rechts Tintenfass und Feder, hinten links eine kleine Messingglocke zum Läuten.</li>
 *   <li>Der Zimmerschlüssel: flach wie jeder Gegenstand.</li>
 * </ul>
 */
final class InnModels {
    static final TextureSlot WOOD = TextureSlot.create("wood");
    static final TextureSlot LEG = TextureSlot.create("leg");
    static final TextureSlot PAGE = TextureSlot.create("page");
    static final TextureSlot COVER = TextureSlot.create("cover");
    static final TextureSlot INK = TextureSlot.create("ink");
    static final TextureSlot QUILL = TextureSlot.create("quill");
    static final TextureSlot BRASS = TextureSlot.create("brass");

    private InnModels() {}

    static void register(BlockModelGenerators blocks) {
        register(blocks, Inns.INN_REGISTER.get());
    }

    static void items(ItemModelGenerators items) {
        items.generateFlatItem(Inns.ROOM_KEY.get(), ModelTemplates.FLAT_ITEM);
    }

    static ModelTemplate registerModel() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(WOOD, LEG, PAGE, COVER, INK, QUILL, BRASS);
        // Platte und Zarge
        b.element(e -> box(e, 0, 12, 0, 16, 14, 16, all(WOOD)));
        b.element(e -> box(e, 1.5f, 9, 1.5f, 14.5f, 12, 14.5f, all(WOOD)));
        // vier Beine
        for (float[] leg : new float[][] {{1, 1}, {13, 1}, {1, 13}, {13, 13}}) {
            b.element(e -> box(e, leg[0], 0, leg[1], leg[0] + 2, 12, leg[1] + 2, all(LEG)));
        }
        // das Buch: Einband, darauf zwei Seiten (in der Mitte der Falz), ein Lesebändchen hängt vorn heraus
        b.element(e -> box(e, 3, 14, 2.5f, 13, 14.5f, 11.5f, all(COVER)));
        b.element(e -> box(e, 3.5f, 14.5f, 3, 7.9f, 15.25f, 11, all(PAGE)));
        b.element(e -> box(e, 8.1f, 14.5f, 3, 12.5f, 15.25f, 11, all(PAGE)));
        b.element(e -> box(e, 7.6f, 13.2f, 2.2f, 8.4f, 14.6f, 2.5f, all(COVER)));
        // Tintenfass und Feder, hinten rechts
        b.element(e -> box(e, 12.5f, 14, 13.0f, 14.5f, 15.5f, 15.0f, all(INK)));
        b.element(e -> box(e, 13.3f, 15.5f, 13.8f, 13.7f, 18.5f, 14.2f, all(QUILL)));
        // die Messingglocke, hinten links: Fuß, Glocke, Knopf
        b.element(e -> box(e, 1.5f, 14, 12.5f, 4.5f, 14.5f, 15.5f, all(BRASS)));
        b.element(e -> box(e, 2.0f, 14.5f, 13.0f, 4.0f, 16.0f, 15.0f, all(BRASS)));
        b.element(e -> box(e, 2.6f, 16.0f, 13.6f, 3.4f, 16.8f, 14.4f, all(BRASS)));
        return b.build();
    }

    private static void register(BlockModelGenerators blocks, Block block) {
        TextureMapping textures = new TextureMapping().put(WOOD, vanilla("oak_planks")).put(LEG, vanilla("stripped_oak_log"))
                .put(PAGE, own("inn_register_page")).put(COVER, own("inn_register_cover")).put(INK, vanilla("obsidian"))
                .put(QUILL, vanilla("white_wool")).put(BRASS, own("inn_brass")).put(TextureSlot.PARTICLE, vanilla("oak_planks"));
        Identifier model = registerModel().create(block, textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleItemModel(block, model);
    }

    private static Material own(String name) {
        return new Material(KingdomsAtWar.id("block/" + name));
    }

    private static Material vanilla(String name) {
        return new Material(Identifier.withDefaultNamespace("block/" + name));
    }
}
