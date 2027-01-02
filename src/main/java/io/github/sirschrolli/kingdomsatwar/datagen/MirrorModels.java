package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.mirror.MirrorBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Mirrors;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Spiegelwelt (seit 3.2.2): der Spiegel in zwei Hälften – unten zwei Füße, ein Sockelbalken und die Pfosten des
 * goldenen Rahmens, oben die Pfosten, der obere Balken und ein kleiner Aufsatz; dazwischen das Glas, hinten Schwarzeiche. Das Glas
 * hat für jede Hälfte eine eigene Textur (heil, mit Sprung oder – beim Rückspiegel – mit dem Blick in die Heimat). Die Vorderseite
 * zeigt im Modell nach Norden (−z) und dreht sich über den Blockzustand. Dazu das Spiegelglas als voller Block.
 */
final class MirrorModels {
    static final TextureSlot FRAME = TextureSlot.create("frame");
    static final TextureSlot GLASS = TextureSlot.create("glass");
    static final TextureSlot BACK = TextureSlot.create("back");

    private MirrorModels() {}

    /** Ein Quader des Rahmens: auf allen Seiten der Rahmen, Ausschnitt nach Lage. */
    private static void frame(ExtendedModelTemplateBuilder b, float x1, float y1, float z1, float x2, float y2, float z2) {
        b.element(e -> e.from(x1, y1, z1).to(x2, y2, z2).allFaces((direction, face) -> {
            float[] r = switch (direction) {
                case DOWN -> new float[] {x1, 16 - z2, x2, 16 - z1};
                case UP -> new float[] {x1, z1, x2, z2};
                case NORTH -> new float[] {16 - x2, 16 - y2, 16 - x1, 16 - y1};
                case SOUTH -> new float[] {x1, 16 - y2, x2, 16 - y1};
                case WEST -> new float[] {z1, 16 - y2, z2, 16 - y1};
                case EAST -> new float[] {16 - z2, 16 - y2, 16 - z1, 16 - y1};
            };
            face.uvs(r[0], r[1], r[2], r[3]).texture(FRAME);
        }));
    }

    /** Das Glas: vorn die Spiegelfläche (Ausschnitt {@code v1 … v2} der Textur), hinten die Rückwand, die Kanten schmal. */
    private static void glass(ExtendedModelTemplateBuilder b, float y1, float y2, float v1, float v2) {
        b.element(e -> e.from(4, y1, 7.5f).to(12, y2, 8.5f)
                .face(Direction.NORTH, f -> f.uvs(4, v1, 12, v2).texture(GLASS))
                .face(Direction.SOUTH, f -> f.uvs(4, 16 - y2, 12, 16 - y1).texture(BACK))
                .face(Direction.UP, f -> f.uvs(4, 7.5f, 12, 8.5f).texture(FRAME))
                .face(Direction.DOWN, f -> f.uvs(4, 7.5f, 12, 8.5f).texture(FRAME)));
    }

    /** Die untere Hälfte: zwei Füße, der Sockelbalken, die Pfosten, das Glas. */
    static ModelTemplate lower() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(FRAME, GLASS, BACK);
        frame(b, 1.5f, 0, 5, 4.5f, 1.5f, 11);
        frame(b, 11.5f, 0, 5, 14.5f, 1.5f, 11);
        frame(b, 2, 1.5f, 6.5f, 14, 3, 9.5f);
        frame(b, 2, 3, 6.5f, 4, 16, 9.5f);
        frame(b, 12, 3, 6.5f, 14, 16, 9.5f);
        glass(b, 3, 16, 0, 13);
        return b.build();
    }

    /** Die obere Hälfte: die Pfosten, der obere Balken, ein Aufsatz in zwei Stufen, das Glas. */
    static ModelTemplate upper() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(FRAME, GLASS, BACK);
        frame(b, 2, 0, 6.5f, 4, 13, 9.5f);
        frame(b, 12, 0, 6.5f, 14, 13, 9.5f);
        frame(b, 2, 13, 6.5f, 14, 14.5f, 9.5f);
        frame(b, 5, 14.5f, 7, 11, 15.5f, 9);
        frame(b, 7, 15.5f, 7.25f, 9, 16, 8.75f);
        glass(b, 0, 13, 3, 16);
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        Material frame = own("ancient_mirror_frame");
        Material back = vanilla("dark_oak_planks");
        mirror(blocks, Mirrors.ANCIENT_MIRROR.get(), frame, back, "ancient_mirror_glass", true);
        mirror(blocks, Mirrors.RETURN_MIRROR.get(), frame, back, "return_mirror_glass", false);
        blocks.createTrivialCube(Mirrors.MIRROR_GLASS.get());
    }

    static void registerItems(ItemModelGenerators items) {
        items.generateFlatItem(Mirrors.MIRROR_SHARD.get(), ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(Mirrors.MIRROR_IMAGE_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
    }

    /** Ein Spiegel: je Hälfte ein Modell, heil und (beim alten Spiegel) mit Sprung; im Inventar ein flaches Bild. */
    private static void mirror(BlockModelGenerators blocks, Block block, Material frame, Material back, String glass, boolean crackable) {
        Identifier lowerModel = lower().createWithSuffix(block, "_lower", textures(frame, back, own(glass + "_bottom")), blocks.modelOutput);
        Identifier upperModel = upper().createWithSuffix(block, "_upper", textures(frame, back, own(glass + "_top")), blocks.modelOutput);
        Identifier lowerCracked = crackable ? lower().createWithSuffix(block, "_lower_cracked",
                textures(frame, back, own(glass + "_bottom_cracked")), blocks.modelOutput) : lowerModel;
        Identifier upperCracked = crackable ? upper().createWithSuffix(block, "_upper_cracked",
                textures(frame, back, own(glass + "_top_cracked")), blocks.modelOutput) : upperModel;
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(MirrorBlock.HALF, MirrorBlock.CRACKED)
                        .select(DoubleBlockHalf.LOWER, false, BlockModelGenerators.plainVariant(lowerModel))
                        .select(DoubleBlockHalf.UPPER, false, BlockModelGenerators.plainVariant(upperModel))
                        .select(DoubleBlockHalf.LOWER, true, BlockModelGenerators.plainVariant(lowerCracked))
                        .select(DoubleBlockHalf.UPPER, true, BlockModelGenerators.plainVariant(upperCracked)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleFlatItemModel(block.asItem());
    }

    private static TextureMapping textures(Material frame, Material back, Material glass) {
        return new TextureMapping().put(FRAME, frame).put(BACK, back).put(GLASS, glass).put(TextureSlot.PARTICLE, frame);
    }

    private static Material own(String name) {
        return new Material(KingdomsAtWar.id("block/" + name));
    }

    private static Material vanilla(String name) {
        return new Material(Identifier.withDefaultNamespace("block/" + name));
    }
}
