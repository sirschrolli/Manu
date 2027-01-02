package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der gesuchten Banditen (2.3.2): die Steckbrieftafel – zwei Pfosten aus entrindeter Fichte, die Tafel aus Fichtenbrettern,
 * oben ein kleines Dach aus dunkler Eiche, vorn drei angenagelte Steckbriefe (Blick nach Norden, gedreht über den Blockzustand); der
 * Steckbrief und der Siegelring als flache Gegenstände.
 */
final class BountyModels {
    static final TextureSlot POST = TextureSlot.create("post");
    static final TextureSlot BOARD = TextureSlot.create("board");
    static final TextureSlot ROOF = TextureSlot.create("roof");
    static final TextureSlot FRONT = TextureSlot.create("front");

    private BountyModels() {}

    static ModelTemplate board() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(POST, BOARD, ROOF, FRONT);
        b.element(e -> box(e, 1, 0, 6.5f, 3, 15, 9.5f, all(POST)));
        b.element(e -> box(e, 13, 0, 6.5f, 15, 15, 9.5f, all(POST)));
        b.element(e -> box(e, 2, 4, 7, 14, 14.5f, 9, all(BOARD)));
        // das Dach: ein Brett mit Überstand
        b.element(e -> box(e, 0, 15, 5.5f, 16, 16, 10.5f, all(ROOF)));
        // die Steckbriefe vorn (ein Hauch vor der Tafel)
        b.element(e -> e.from(2, 4.5f, 6.95f).to(14, 14.5f, 6.95f)
                .face(Direction.NORTH, f -> f.uvs(2, 0, 14, 10).texture(FRONT)));
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        // der Rätselstein (2.6.0): ringsum die Spirale, oben ein eingemeißeltes Kreuz
        blocks.createTrivialBlock(io.github.sirschrolli.kingdomsatwar.registry.Riddles.RIDDLE_STONE.get(),
                net.minecraft.client.data.models.model.TexturedModel.COLUMN);
        Block block = Bounty.WANTED_BOARD.get();
        TextureMapping textures = new TextureMapping()
                .put(POST, new Material(Identifier.withDefaultNamespace("block/stripped_spruce_log")))
                .put(BOARD, new Material(Identifier.withDefaultNamespace("block/spruce_planks")))
                .put(ROOF, new Material(Identifier.withDefaultNamespace("block/dark_oak_planks")))
                .put(FRONT, tex("wanted_board_front"))
                .put(TextureSlot.PARTICLE, new Material(Identifier.withDefaultNamespace("block/spruce_planks")));
        Identifier model = board().create(block, textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        // in der Hand und im Inventar ein Bild wie bei Schildern (das Modell zeigte von dort nur das Dach)
    }

    static void registerItems(ItemModelGenerators items) {
        // die Rätselkarte (2.6.0) – flach wie der Steckbrief
        items.generateFlatItem(io.github.sirschrolli.kingdomsatwar.registry.Riddles.RIDDLE_MAP.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(Bounty.WANTED_POSTER.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(Bounty.CAPTAIN_RING.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(Bounty.WANTED_BOARD.get().asItem(), ModelTemplates.FLAT_ITEM);
    }
}
