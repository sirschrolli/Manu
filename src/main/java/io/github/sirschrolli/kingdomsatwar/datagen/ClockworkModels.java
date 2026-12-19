package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.clockwork.SpringPlateBlock;
import io.github.sirschrolli.kingdomsatwar.registry.ClockworkGear;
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
 * Modelle des Uhrwerks (3.3.6): die Sprungfeder – gespannt ein eiserner Sockel, darauf (kaum zu sehen) die Feder und die Messingplatte
 * mit Rautenmuster; ausgelöst steht die Platte auf der langen Feder hoch über dem Sockel.
 */
final class ClockworkModels {
    private ClockworkModels() {}

    static final TextureSlot PLATE = TextureSlot.create("plate");
    static final TextureSlot EDGE = TextureSlot.create("edge");
    static final TextureSlot BASE = TextureSlot.create("base");
    static final TextureSlot COIL = TextureSlot.create("coil");

    private static final Function<Direction, TextureSlot> SOCKET = d -> BASE;
    private static final Function<Direction, TextureSlot> SPRING = d -> d.getAxis() == Direction.Axis.Y ? BASE : COIL;
    private static final Function<Direction, TextureSlot> TOP = d -> d == Direction.UP ? PLATE : d == Direction.DOWN ? BASE : EDGE;

    /** Gespannt: die Platte liegt dicht über dem Sockel. */
    static ModelTemplate set() {
        ExtendedModelTemplateBuilder b = builder(PLATE, EDGE, BASE, COIL);
        b.element(e -> box(e, 0, 0, 0, 16, 1, 16, SOCKET));
        b.element(e -> box(e, 4, 1, 4, 12, 3, 12, SPRING));
        b.element(e -> box(e, 1, 3, 1, 15, 4, 15, TOP));
        return b.build();
    }

    /** Ausgelöst: die Platte steht auf der langen Feder hoch. */
    static ModelTemplate sprung() {
        ExtendedModelTemplateBuilder b = builder(PLATE, EDGE, BASE, COIL);
        b.element(e -> box(e, 0, 0, 0, 16, 1, 16, SOCKET));
        b.element(e -> box(e, 5, 1, 5, 11, 9, 11, SPRING));
        b.element(e -> box(e, 1, 9, 1, 15, 10, 15, TOP));
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        Block plate = ClockworkGear.SPRING_PLATE.get();
        TextureMapping textures = new TextureMapping().put(PLATE, tex("clockwork/spring_plate_top")).put(EDGE, tex("clockwork/spring_plate_edge"))
                .put(BASE, tex("clockwork/spring_plate_base")).put(COIL, tex("clockwork/spring_plate_coil"))
                .put(TextureSlot.PARTICLE, tex("clockwork/spring_plate_top"));
        Identifier set = set().create(plate, textures, blocks.modelOutput);
        Identifier sprung = sprung().createWithSuffix(plate, "_sprung", textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(plate).with(PropertyDispatch.initial(SpringPlateBlock.SPRUNG)
                .select(false, BlockModelGenerators.plainVariant(set)).select(true, BlockModelGenerators.plainVariant(sprung))));
        blocks.itemModelOutput.accept(plate.asItem(), ItemModelUtils.plainModel(set));
    }
}
