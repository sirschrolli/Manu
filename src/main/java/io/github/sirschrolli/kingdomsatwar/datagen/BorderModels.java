package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.registry.Borders;
import java.util.function.Function;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modell des Grenzsteins (seit 3.0.1, Vorderseite nach Norden): ein behauener Stein, 10 breit, 7 tief, mit einem in drei Stufen
 * gerundeten Kopf; oben die Weisung, eine Rille längs der Grenze (von West nach Ost). Die Wappen malt das Spiel darauf.
 */
final class BorderModels {
    static final TextureSlot SIDE = TextureSlot.create("side");
    static final TextureSlot TOP = TextureSlot.create("top");

    private BorderModels() {}

    static ModelTemplate stone() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(SIDE, TOP);
        Function<Direction, TextureSlot> faces = d -> d.getAxis() == Direction.Axis.Y ? TOP : SIDE;
        b.element(e -> box(e, 3, 0, 4.5f, 13, 11, 11.5f, faces));
        b.element(e -> box(e, 3.5f, 11, 4.5f, 12.5f, 12, 11.5f, faces));
        b.element(e -> box(e, 4.5f, 12, 4.5f, 11.5f, 13, 11.5f, faces));
        b.element(e -> box(e, 6, 13, 4.5f, 10, 13.5f, 11.5f, faces));
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        Block block = Borders.BORDER_STONE.get();
        TextureMapping textures = new TextureMapping()
                .put(SIDE, tex("border_stone"))
                .put(TOP, tex("border_stone_top"))
                .put(TextureSlot.PARTICLE, tex("border_stone"));
        Identifier model = stone().create(block, textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleItemModel(block, model);
    }
}
