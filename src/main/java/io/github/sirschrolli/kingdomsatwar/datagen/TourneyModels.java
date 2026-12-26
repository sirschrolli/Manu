package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.registry.Tourneys;
import java.util.function.Function;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Ritterturniere (seit 3.0.5):
 * <ul>
 *     <li><b>Turnierschranke</b> (längs der x-Achse): ein Holm aus Fichte oben auf einem Tuch, das bis zum Boden hängt – das Tuch
 *     selbst gezeichnet, rot und weiß schräg gestreift mit goldenem Saum;</li>
 *     <li><b>Turniertafel</b> (Vorderseite nach Norden): zwei Pfosten, dazwischen die bemalte Tafel, darüber ein schmales Dach.</li>
 * </ul>
 */
final class TourneyModels {
    static final TextureSlot CLOTH = TextureSlot.create("cloth");
    static final TextureSlot RAIL = TextureSlot.create("rail");
    static final TextureSlot FRONT = TextureSlot.create("front");
    static final TextureSlot WOOD = TextureSlot.create("wood");
    static final TextureSlot POST = TextureSlot.create("post");

    private TourneyModels() {}

    static ModelTemplate tilt() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(CLOTH, RAIL);
        b.element(e -> box(e, 0, 0, 7.5f, 16, 14, 8.5f, d -> CLOTH));
        b.element(e -> box(e, 0, 14, 6.5f, 16, 16, 9.5f, d -> RAIL));
        b.transform(ItemDisplayContext.GUI, t -> t.rotation(30, 225, 0).translation(0, 0, 0).scale(0.625f));
        // in der Hand aufrecht (ein Block wird sonst stark gekippt gehalten – das dünne Tuch zeigte dann nur seine Kante)
        b.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(10, 45, 0).translation(0, 2.5f, 0).scale(0.375f));
        b.transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(10, 45, 0).translation(0, 2.5f, 0).scale(0.375f));
        // aus eigener Sicht: das gestreifte Tuch fast von vorn, ganz im Bild (ein Block steckt sonst zur Hälfte unter dem Bildrand –
        // von der Schranke bliebe nur der Holm); für die linke Hand spiegelt Minecraft die Drehung selbst
        b.transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(8, -12, 0).translation(0.5f, 3.5f, 0).scale(0.32f));
        b.transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(8, -12, 0).translation(0.5f, 3.5f, 0).scale(0.32f));
        return b.build();
    }

    static ModelTemplate board() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(FRONT, WOOD, POST);
        Function<Direction, TextureSlot> panel = d -> d == Direction.NORTH ? FRONT : WOOD;
        b.element(e -> box(e, 1, 0, 7, 3, 15, 9, d -> POST));
        b.element(e -> box(e, 13, 0, 7, 15, 15, 9, d -> POST));
        b.element(e -> box(e, 0, 4, 6, 16, 15, 7.5f, panel));
        b.element(e -> box(e, 0, 15, 5, 16, 16, 10, d -> WOOD));
        b.transform(ItemDisplayContext.GUI, t -> t.rotation(20, 160, 0).translation(0, 0, 0).scale(0.66f));
        b.transform(ItemDisplayContext.FIXED, t -> t.rotation(0, 180, 0).scale(0.6f));
        // aus eigener Sicht: die bemalte Tafel zum Spieler gewandt, ganz im Bild
        b.transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(8, 168, 0).translation(0.5f, 3.5f, 0).scale(0.32f));
        b.transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(8, 168, 0).translation(0.5f, 3.5f, 0).scale(0.32f));
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        Block tilt = Tourneys.TILT.get();
        TextureMapping tiltTextures = new TextureMapping()
                .put(CLOTH, tex("tilt_cloth"))
                .put(RAIL, new Material(Identifier.withDefaultNamespace("block/stripped_spruce_log")))
                .put(TextureSlot.PARTICLE, tex("tilt_cloth"));
        Identifier tiltModel = tilt().create(tilt, tiltTextures, blocks.modelOutput);
        MultiVariant plain = BlockModelGenerators.plainVariant(tiltModel);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(tilt, plain).with(PropertyDispatch.modify(BlockStateProperties.HORIZONTAL_AXIS)
                .select(Direction.Axis.X, BlockModelGenerators.NOP)
                .select(Direction.Axis.Z, BlockModelGenerators.Y_ROT_90)));
        blocks.registerSimpleItemModel(tilt, tiltModel);

        Block board = Tourneys.TOURNEY_BOARD.get();
        TextureMapping boardTextures = new TextureMapping()
                .put(FRONT, tex("tourney_board"))
                .put(WOOD, new Material(Identifier.withDefaultNamespace("block/spruce_planks")))
                .put(POST, new Material(Identifier.withDefaultNamespace("block/stripped_dark_oak_log")))
                .put(TextureSlot.PARTICLE, tex("tourney_board"));
        Identifier boardModel = board().create(board, boardTextures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(board, BlockModelGenerators.plainVariant(boardModel))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleItemModel(board, boardModel);
    }
}
