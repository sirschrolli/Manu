package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.registry.DragonWilds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle des Münzhaufens (seit 2.0): je Lage ein Haufen, und auf jedem liegt obenauf etwas Loses – Münzen, flach oder schräg in den anderen steckend, ein Edelstein,
 * ein Kelch. Vier Muster in vier Drehungen, damit ein großer Hort nirgends gleich aussieht. Die Bilder zeichnet tools/crag_textures.py.
 */
final class HoardModels {
    private HoardModels() {}

    private static final TextureSlot PILE = TextureSlot.create("pile");
    private static final TextureSlot LOOSE = TextureSlot.create("loose");

    /** Eine Münze (vier Punkte breit, fast rund: zwei gekreuzte Plättchen), {@code tilt} Grad um die Achse {@code axis} gekippt. */
    private static void coin(ExtendedModelTemplateBuilder b, float x, float y, float z, boolean silver, float tilt, Direction.Axis axis) {
        float u = silver ? 4 : 0;
        float rim = silver ? 12 : 8;
        for (int part = 0; part < 2; part++) {
            float x0 = part == 0 ? 0 : 1;
            float x1 = part == 0 ? 4 : 3;
            float z0 = part == 0 ? 1 : 0;
            float z1 = part == 0 ? 3 : 4;
            b.element(e -> {
                e.from(x + x0, y, z + z0).to(x + x1, y + 0.7f, z + z1).allFaces((direction, face) -> {
                    if (direction.getAxis() == Direction.Axis.Y) {
                        face.uvs(u + x0, z0, u + x1, z1);
                    } else {
                        face.uvs(rim, 0, rim + (direction.getAxis() == Direction.Axis.Z ? x1 - x0 : z1 - z0), 1);
                    }
                    face.texture(LOOSE);
                });
                if (tilt != 0.0f) {
                    e.rotation(r -> r.origin(x + 2, y, z + 2).singleAxis(axis, tilt));
                }
            });
        }
    }

    private static void gem(ExtendedModelTemplateBuilder b, float x, float y, float z) {
        b.element(e -> e.from(x, y, z).to(x + 2.4f, y + 2.0f, z + 2.4f).allFaces((direction, face) -> face.uvs(0, 4, 4, 8).texture(LOOSE))
                .rotation(r -> r.origin(x + 1.2f, y, z + 1.2f).singleAxis(Direction.Axis.Y, 45.0f)));
    }

    /** Ein Kelch, zur Seite geneigt, sein Fuß steckt im Gold. */
    private static void cup(ExtendedModelTemplateBuilder b, float x, float y, float z) {
        float[][] boxes = {{0.5f, -0.6f, 0.5f, 3.5f, 0, 3.5f}, {1.5f, 0, 1.5f, 2.5f, 1.6f, 2.5f}, {0, 1.6f, 0, 4, 4.8f, 4}};
        for (int i = 0; i < boxes.length; i++) {
            float[] q = boxes[i];
            boolean bowl = i == 2;
            b.element(e -> e.from(x + q[0], y + q[1], z + q[2]).to(x + q[3], y + q[4], z + q[5]).allFaces((direction, face) -> {
                if (direction == Direction.UP && bowl) {
                    face.uvs(4, 8, 8, 12);
                } else if (bowl && direction != Direction.DOWN) {
                    face.uvs(4, 4, 9, 8);
                } else {
                    face.uvs(0, 8, 4, 12);
                }
                face.texture(LOOSE);
            }).rotation(r -> r.origin(x + 2, y, z + 2).singleAxis(Direction.Axis.Z, 22.5f)));
        }
    }

    /** Der Haufen, {@code h} Punkte hoch, mit Muster {@code pattern} obenauf. */
    private static ExtendedModelTemplateBuilder pile(int h, int pattern) {
        ExtendedModelTemplateBuilder b = builder(PILE, LOOSE);
        b.element(e -> e.from(0, 0, 0).to(16, h, 16).allFaces((direction, face) -> {
            switch (direction) {
                case UP -> face.uvs(0, 0, 16, 16);
                case DOWN -> face.uvs(0, 0, 16, 16).cullface(Direction.DOWN);
                default -> face.uvs(0, 16 - h, 16, 16).cullface(direction);
            }
            face.texture(PILE);
        }));
        switch (pattern) {
            case 0 -> {
                coin(b, 1.5f, h, 2, false, 0.0f, Direction.Axis.X);
                coin(b, 9.5f, h - 0.4f, 1, false, 22.5f, Direction.Axis.X);
                coin(b, 5, h - 0.2f, 9.5f, true, -22.5f, Direction.Axis.Z);
                coin(b, 11, h, 10.5f, false, 0.0f, Direction.Axis.X);
            }
            case 1 -> {
                coin(b, 2.5f, h - 0.3f, 10, false, 22.5f, Direction.Axis.Z);
                coin(b, 10, h, 6.5f, false, 0.0f, Direction.Axis.X);
                gem(b, 5, h - 0.3f, 3.5f);
            }
            case 2 -> {
                coin(b, 6, h - 0.5f, 2.5f, false, -22.5f, Direction.Axis.X);
                coin(b, 7.5f, h, 6, false, 0.0f, Direction.Axis.X);
                coin(b, 1, h, 7.5f, false, 0.0f, Direction.Axis.X);
                coin(b, 11, h - 0.4f, 11, true, 22.5f, Direction.Axis.X);
            }
            default -> {
                cup(b, 9.5f, h, 4);
                coin(b, 2, h, 3.5f, false, 0.0f, Direction.Axis.X);
                coin(b, 4.5f, h - 0.4f, 10.5f, false, 22.5f, Direction.Axis.X);
            }
        }
        return b;
    }

    static void register(BlockModelGenerators blocks) {
        Block block = DragonWilds.COIN_PILE.get();
        TextureMapping textures = new TextureMapping().put(PILE, tex("coin_pile")).put(LOOSE, tex("coin_pile_loose")).put(TextureSlot.PARTICLE, tex("coin_pile"));
        String[] names = {"a", "b", "c", "d"};
        int[] often = {4, 2, 4, 1};
        MultiVariant[] layers = new MultiVariant[9];
        Identifier shown = null;
        for (int n = 1; n <= 8; n++) {
            List<Variant> list = new ArrayList<>();
            for (int p = 0; p < names.length; p++) {
                Identifier model = pile(n * 2, p).suffix("_" + n * 2 + names[p]).build().create(block, textures, blocks.modelOutput);
                if (n == 3 && p == 3) {
                    shown = model;
                }
                Variant plain = BlockModelGenerators.plainModel(model);
                for (int k = 0; k < often[p]; k++) {
                    list.add(plain);
                    list.add(plain.with(BlockModelGenerators.Y_ROT_90));
                    list.add(plain.with(BlockModelGenerators.Y_ROT_180));
                    list.add(plain.with(BlockModelGenerators.Y_ROT_270));
                }
            }
            layers[n] = BlockModelGenerators.variants(list.toArray(new Variant[0]));
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(BlockStateProperties.LAYERS).generate(n -> layers[n])));
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(shown));
        blocks.createTrivialCube(DragonWilds.WILD_LAIR_CORE.get());
    }
}
