package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.creator.CreatorAltarBlock;
import io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle zu Schrolli dem Schöpfer (0.75):
 * <ul>
 *   <li><b>Altar des Schöpfers:</b> ein Sockel aus weißem Quarz mit Goldband, vier goldene Eckpfeiler, eine Säule, darauf die
 *   Sonnenscheibe; mit Funken schwebt darüber ein gleißender Kristall (gerufen größer).</li>
 *   <li>Der Speer des Schöpfers steht bei {@link BossSpears}.</li>
 *   <li>Schöpferfunke, Schwingen, Heiligenschein, Räder und Spawn-Eier: flach.</li>
 * </ul>
 */
final class CreatorModels {
    private CreatorModels() {}

    static final TextureSlot SIDE = TextureSlot.create("side");
    static final TextureSlot TOP = TextureSlot.create("top");
    static final TextureSlot COLUMN = TextureSlot.create("column");
    static final TextureSlot BOTTOM = TextureSlot.create("bottom");
    static final TextureSlot SPARK = TextureSlot.create("spark");

    static void register(BlockModelGenerators blocks, ItemModelGenerators items) {
        altar(blocks);
        for (var item : CreatorBlocks.flatItems()) {
            ModModelProvider.flat(items, item.get());
        }
        for (var egg : CreatorBlocks.spawnEggs()) {
            ModModelProvider.flat(items, egg.get());
        }
    }

    private static Material tex(String path) {
        return new Material(KingdomsAtWar.id(path));
    }

    // =====================================================================================
    // Der Altar
    // =====================================================================================

    private static ExtendedModelTemplateBuilder altarBuilder() {
        return ExtendedModelTemplateBuilder.builder().parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(SIDE).requiredTextureSlot(TOP).requiredTextureSlot(COLUMN).requiredTextureSlot(BOTTOM)
                .requiredTextureSlot(SPARK).requiredTextureSlot(TextureSlot.PARTICLE);
    }

    private static void box(ExtendedModelTemplateBuilder b, float x0, float y0, float z0, float x1, float y1, float z1, TextureSlot side,
            TextureSlot top, TextureSlot bottom, int light) {
        b.element(e -> {
            e.from(x0, y0, z0).to(x1, y1, z1);
            for (Direction d : Direction.values()) {
                TextureSlot slot = d == Direction.UP ? top : d == Direction.DOWN ? bottom : side;
                float[] uv = uv(d, new float[] {x0, y0, z0, x1, y1, z1});
                e.face(d, f -> f.texture(slot).uvs(uv[0], uv[1], uv[2], uv[3]));
            }
            if (light > 0) {
                e.lightEmission(light);
            }
        });
    }

    /** Texturausschnitt einer Seite nach ihrer Lage im Block (wie bei ganzen Blöcken). */
    private static float[] uv(Direction side, float[] p) {
        float[] q = new float[6];
        for (int i = 0; i < 6; i++) {
            q[i] = Math.max(0.0f, Math.min(16.0f, p[i]));
        }
        return switch (side.getAxis()) {
            case Y -> new float[] {q[0], q[2], q[3], q[5]};
            case Z -> new float[] {q[0], 16 - q[4], q[3], 16 - q[1]};
            default -> new float[] {q[2], 16 - q[4], q[5], 16 - q[1]};
        };
    }

    private static void altarElements(ExtendedModelTemplateBuilder b, int spark) {
        box(b, 0, 0, 0, 16, 4, 16, SIDE, COLUMN, BOTTOM, 0);
        box(b, 3, 4, 3, 13, 12, 13, COLUMN, COLUMN, BOTTOM, 0);
        for (float[] c : new float[][] {{0.5f, 0.5f}, {13.0f, 0.5f}, {0.5f, 13.0f}, {13.0f, 13.0f}}) {
            box(b, c[0], 4, c[1], c[0] + 2.5f, 12, c[1] + 2.5f, TOP, TOP, TOP, 0);
        }
        box(b, 1, 12, 1, 15, 15, 15, SIDE, TOP, BOTTOM, 0);
        if (spark > 0) {
            float h = spark == 2 ? 7.5f : 5.5f;
            float w = spark == 2 ? 2.2f : 1.7f;
            b.element(e -> {
                e.from(8 - w, 16.5f, 8 - w).to(8 + w, 16.5f + h, 8 + w);
                for (Direction d : Direction.values()) {
                    e.face(d, f -> f.texture(SPARK).uvs(4, 4, 12, 12));
                }
                e.lightEmission(15);
                e.rotation(r -> r.origin(8, 16, 8).eulerXYZ(0, 45, 0));
            });
        }
    }

    private static void altar(BlockModelGenerators blocks) {
        Block altar = CreatorBlocks.CREATOR_ALTAR.get();
        TextureMapping textures = new TextureMapping().put(SIDE, tex("block/creator_altar_side")).put(TOP, tex("block/creator_altar_top"))
                .put(COLUMN, tex("block/creator_altar_column")).put(BOTTOM, tex("block/creator_altar_bottom"))
                .put(SPARK, tex("block/creator_altar_spark")).put(TextureSlot.PARTICLE, tex("block/creator_altar_side"));
        ExtendedModelTemplateBuilder empty = altarBuilder();
        altarElements(empty, 0);
        Identifier emptyModel = empty.build().create(altar, textures, blocks.modelOutput);
        ExtendedModelTemplateBuilder armed = altarBuilder();
        altarElements(armed, 1);
        Identifier armedModel = armed.build().createWithSuffix(altar, "_armed", textures, blocks.modelOutput);
        ExtendedModelTemplateBuilder awake = altarBuilder();
        altarElements(awake, 2);
        Identifier awakeModel = awake.build().createWithSuffix(altar, "_awake", textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(altar)
                .with(PropertyDispatch.initial(CreatorAltarBlock.PHASE).generate(phase -> BlockModelGenerators.plainVariant(switch (phase) {
                    case EMPTY -> emptyModel;
                    case ARMED -> armedModel;
                    case AWAKE -> awakeModel;
                })))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleItemModel(altar, armedModel);
    }
}
