package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.brewing.SmokehouseBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Pantry;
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
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Räucherei (2.2.1): die Räucherkammer – ein verrußtes Holzhäuschen mit Eckpfosten, Lamellentür (durch die
 * breiten Spalten sieht man, was an den drei Stangen hängt), Satteldach aus Schindeln und einem Schornstein auf dem First. Auf
 * einem Lagerfeuer steht es auf vier kurzen Stelzen über den Flammen. Dazu die flachen Bilder der Speisen und Gläser.
 */
final class PantryModels {
    static final TextureSlot FRAME = TextureSlot.create("frame");
    static final TextureSlot SLATS = TextureSlot.create("slats");
    static final TextureSlot ROOF = TextureSlot.create("roof");
    static final TextureSlot CHIMNEY = TextureSlot.create("chimney");
    static final TextureSlot ROD = TextureSlot.create("rod");
    static final TextureSlot IRON = TextureSlot.create("iron");

    /** Die Höhe der drei Stangen (Pixel; hinten am höchsten) – wie im Bild der hängenden Stücke. */
    static final float[] ROD_HEIGHT = {12.75f, 12.0f, 11.25f};
    /** Wo die drei Stangen liegen (Pixel von vorn). */
    static final float[] ROD_DEPTH = {11.2f, 8.0f, 4.8f};
    /** Neigung des Dachs und Höhe des Firsts (Oberkante, Pixel). */
    private static final float PITCH = 30.0f;
    private static final float RIDGE = 19.75f;

    private PantryModels() {}

    /** Die Räucherkammer mit Blick nach Norden; {@code low}: auf einem Lagerfeuer (auf kurzen Stelzen über den Flammen). */
    static ModelTemplate smokehouse(boolean low) {
        ExtendedModelTemplateBuilder b = builder(FRAME, SLATS, ROOF, CHIMNEY, ROD, IRON);
        float base = low ? -2 : 0;
        if (low) {
            for (float[] f : new float[][] {{1.5f, 1.5f}, {12.5f, 1.5f}, {1.5f, 12.5f}, {12.5f, 12.5f}}) {
                b.element(e -> box(e, f[0], -9, f[1], f[0] + 2, base, f[1] + 2, all(FRAME)));
            }
        }
        // der Boden: ein Rost, durch den der Rauch steigt
        b.element(e -> box(e, 1, base, 1, 15, base + 1, 15, d -> d.getAxis() == Direction.Axis.Y ? SLATS : FRAME));
        // Eckpfosten und Wände
        for (float x : new float[] {0.5f, 13.5f}) {
            for (float z : new float[] {0.5f, 13.5f}) {
                b.element(e -> box(e, x, base, z, x + 2, 14, z + 2, all(FRAME)));
            }
        }
        b.element(e -> box(e, 1, base + 1, 2.5f, 2, 14, 13.5f, all(FRAME)));
        b.element(e -> box(e, 14, base + 1, 2.5f, 15, 14, 13.5f, all(FRAME)));
        b.element(e -> box(e, 2.5f, base + 1, 14, 13.5f, 14, 15, all(FRAME)));
        // die Tür: Sturz, Schwelle, Lamellen, zwei Scharniere und der Griff
        b.element(e -> box(e, 2.5f, 12.5f, 1, 13.5f, 14, 2, all(FRAME)));
        b.element(e -> box(e, 2.5f, base + 1, 1, 13.5f, base + 2.5f, 2, all(FRAME)));
        b.element(e -> box(e, 2.5f, base + 2.5f, 1.25f, 13.5f, 12.5f, 1.75f, d -> d.getAxis() == Direction.Axis.Z ? SLATS : FRAME));
        for (float y : new float[] {base + 3.5f, 10}) {
            b.element(e -> box(e, 2.5f, y, 0.75f, 4.5f, y + 1, 1.25f, all(IRON)));
        }
        b.element(e -> box(e, 11.5f, 6.5f, 0.5f, 12.5f, 8, 1.25f, all(IRON)));
        // die drei Stangen von Wand zu Wand
        for (int row = 0; row < 3; row++) {
            float y = ROD_HEIGHT[row];
            float z = ROD_DEPTH[row];
            b.element(e -> box(e, 2, y, z - 0.375f, 14, y + 0.75f, z + 0.375f, all(ROD)));
        }
        // das Satteldach: zwei Schrägen aus Schindeln, der Firstbalken, die Giebel vorn und hinten
        float length = 9.0f / (float) Math.cos(Math.toRadians(PITCH));
        b.element(e -> box(e, 8 - length, RIDGE - 1, -0.5f, 8, RIDGE, 15.5f, d -> d == Direction.UP ? ROOF : FRAME)
                .rotation(r -> r.origin(8, RIDGE, 8).singleAxis(Direction.Axis.Z, PITCH)));
        b.element(e -> box(e, 8, RIDGE - 1, -0.5f, 8 + length, RIDGE, 15.5f, d -> d == Direction.UP ? ROOF : FRAME)
                .rotation(r -> r.origin(8, RIDGE, 8).singleAxis(Direction.Axis.Z, -PITCH)));
        b.element(e -> box(e, 7.25f, RIDGE - 0.75f, -0.5f, 8.75f, RIDGE + 0.75f, 15.5f, all(FRAME)));
        float[][] gable = {{14, 2.5f, 13.5f}, {15, 3.5f, 12.5f}, {16, 5.5f, 10.5f}, {17, 7, 9}};
        for (float[] step : gable) {
            for (float z : new float[] {1, 14}) {
                b.element(e -> box(e, step[1], step[0], z, step[2], step[0] + 1, z + 1, all(FRAME)));
            }
        }
        // der Schornstein auf dem First (oben das Rauchloch)
        b.element(e -> box(e, 6.5f, 17, 6.5f, 9.5f, 23, 9.5f, all(CHIMNEY)));
        b.element(e -> box(e, 6, 22, 6, 10, 23, 10, all(CHIMNEY)));
        // im Inventar etwas kleiner (das Dach ragt über den Block)
        b.transform(ItemDisplayContext.GUI, t -> t.rotation(30, 225, 0).translation(0, -1.5f, 0).scale(0.54f));
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        Material frame = tex("smokehouse_frame");
        TextureMapping textures = new TextureMapping().put(FRAME, frame).put(SLATS, tex("smokehouse_slats")).put(ROOF, tex("smokehouse_roof"))
                .put(CHIMNEY, tex("smokehouse_top")).put(ROD, tex("smokehouse_rod")).put(IRON, tex("brew_iron")).put(TextureSlot.PARTICLE, frame);
        Block block = Pantry.SMOKEHOUSE.get();
        Identifier normal = smokehouse(false).create(block, textures, blocks.modelOutput);
        Identifier low = smokehouse(true).createWithSuffix(block, "_low", textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(SmokehouseBlock.LOW).select(false, BlockModelGenerators.plainVariant(normal))
                        .select(true, BlockModelGenerators.plainVariant(low)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(normal));
    }

    static void registerItems(ItemModelGenerators items) {
        for (var food : Pantry.foods()) {
            items.generateFlatItem(food.get(), ModelTemplates.FLAT_ITEM);
        }
        items.generateFlatItem(Pantry.GLASS_JAR.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(Pantry.VINEGAR.get(), ModelTemplates.FLAT_ITEM);
    }
}
