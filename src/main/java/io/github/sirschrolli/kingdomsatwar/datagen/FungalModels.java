package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.fungal.PuffballBlock;
import io.github.sirschrolli.kingdomsatwar.registry.FungalGear;
import java.util.function.Function;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Pilzhöhle (3.3.5): der Riesenbovist – prall ein Kern mit zwei Wülsten über Kreuz und einer flachen Kuppe (so wirkt er
 * rund), oben der Schlot; ausgepufft flach und eingefallen, oben aufgerissen. Die Haut zeigt an jeder Stelle die Textur dort, wo sie im
 * Block liegt ({@link BreweryModels#box}): unten ocker mit Myzelfäden, oben cremeweiß.
 */
final class FungalModels {
    private FungalModels() {}

    static final TextureSlot SKIN = TextureSlot.create("skin");
    static final TextureSlot CROWN = TextureSlot.create("crown");

    private static final Function<Direction, TextureSlot> FACES = d -> d == Direction.UP ? CROWN : SKIN;

    /** Der pralle Bovist. */
    static ModelTemplate plump() {
        ExtendedModelTemplateBuilder b = builder(SKIN, CROWN);
        b.element(e -> box(e, 3, 0, 3, 13, 10, 13, FACES));
        b.element(e -> box(e, 2, 1.5f, 4, 14, 8.5f, 12, FACES));
        b.element(e -> box(e, 4, 1.5f, 2, 12, 8.5f, 14, FACES));
        b.element(e -> box(e, 4.5f, 10, 4.5f, 11.5f, 11, 11.5f, FACES));
        return b.build();
    }

    /** Der ausgepuffte Bovist: flach und eingefallen. */
    static ModelTemplate spent() {
        ExtendedModelTemplateBuilder b = builder(SKIN, CROWN);
        b.element(e -> box(e, 3.5f, 0, 3.5f, 12.5f, 5, 12.5f, FACES));
        b.element(e -> box(e, 3, 0.5f, 4.5f, 13, 4, 11.5f, FACES));
        b.element(e -> box(e, 4.5f, 0.5f, 3, 11.5f, 4, 13, FACES));
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        Block puffball = FungalGear.PUFFBALL.get();
        Identifier plump = plump().create(puffball, new TextureMapping().put(SKIN, tex("fungal/puffball_side"))
                .put(CROWN, tex("fungal/puffball_top")).put(TextureSlot.PARTICLE, tex("fungal/puffball_side")), blocks.modelOutput);
        Identifier spent = spent().createWithSuffix(puffball, "_puffed", new TextureMapping().put(SKIN, tex("fungal/puffball_puffed_side"))
                .put(CROWN, tex("fungal/puffball_puffed_top")).put(TextureSlot.PARTICLE, tex("fungal/puffball_puffed_side")), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(puffball).with(PropertyDispatch.initial(PuffballBlock.PUFFED)
                .select(false, BlockModelGenerators.plainVariant(plump)).select(true, BlockModelGenerators.plainVariant(spent))));
        blocks.itemModelOutput.accept(puffball.asItem(), ItemModelUtils.plainModel(plump));
    }
}
