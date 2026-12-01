package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.registry.Tailoring;
import io.github.sirschrolli.kingdomsatwar.tailoring.Garment;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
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
 * Modelle der Schneiderei (2.2): der Schneidertisch – ein Tisch aus Fichte mit einem Brett darunter, darauf ein Stoffstapel,
 * oben ein Ballen roten Tuchs, eine Garnrolle und eine Schere. Dazu die Kleidung als getönte Bilder (wie Lederrüstung).
 */
final class TailoringModels {
    static final TextureSlot TOP = TextureSlot.create("top");
    static final TextureSlot LEG = TextureSlot.create("leg");
    static final TextureSlot CLOTH = TextureSlot.create("cloth");
    static final TextureSlot FABRIC = TextureSlot.create("fabric");
    static final TextureSlot SPOOL = TextureSlot.create("spool");
    static final TextureSlot SCISSORS = TextureSlot.create("scissors");

    private TailoringModels() {}

    static ModelTemplate table() {
        ExtendedModelTemplateBuilder b = builder(TOP, LEG, CLOTH, FABRIC, SPOOL, SCISSORS);
        // Platte und Beine
        b.element(e -> box(e, 0, 12, 0, 16, 14, 16, all(TOP)));
        for (float[] f : new float[][] {{0.5f, 0.5f}, {13.5f, 0.5f}, {0.5f, 13.5f}, {13.5f, 13.5f}}) {
            b.element(e -> box(e, f[0], 0, f[1], f[0] + 2, 12, f[1] + 2, all(LEG)));
        }
        // das Brett darunter mit dem Stoffstapel
        b.element(e -> box(e, 1, 3, 1, 15, 4, 15, all(TOP)));
        b.element(e -> box(e, 3, 4, 3.5f, 12.5f, 8, 12.5f, d -> d == Direction.UP ? CLOTH : FABRIC));
        // der Tuchballen oben
        b.element(e -> box(e, 1.5f, 14, 9, 12.5f, 17, 12, all(CLOTH)));
        // die Garnrolle
        b.element(e -> box(e, 12, 14, 3, 14.5f, 17, 5.5f, all(SPOOL)));
        // die Schere (flach)
        b.element(e -> e.from(3, 14.05f, 2).to(9, 14.1f, 9).face(Direction.UP, f -> f.uvs(2, 1, 14, 15).texture(SCISSORS)));
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        Material top = new Material(Identifier.withDefaultNamespace("block/spruce_planks"));
        TextureMapping textures = new TextureMapping().put(TOP, top).put(LEG, new Material(Identifier.withDefaultNamespace("block/stripped_spruce_log")))
                .put(CLOTH, tex("tailor_cloth")).put(FABRIC, tex("tailor_fabric")).put(SPOOL, tex("tailor_spool"))
                .put(SCISSORS, tex("tailor_scissors")).put(TextureSlot.PARTICLE, top);
        Block block = Tailoring.TAILOR_TABLE.get();
        Identifier model = table().create(block, textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(model));
    }

    static void registerItems(ItemModelGenerators items) {
        for (Garment garment : Garment.values()) {
            items.generateItemWithTintedBaseLayer(Tailoring.get(garment).get(), 0xFF000000 | garment.defaultColor());
        }
    }
}
