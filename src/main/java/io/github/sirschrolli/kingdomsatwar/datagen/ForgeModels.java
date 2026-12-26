package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.nether.GlutAnvilBlock;
import io.github.sirschrolli.kingdomsatwar.registry.ForgeBlocks;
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
 * Modelle zu Malleus, dem Glutschmied (0.64):
 * <ul>
 *   <li>Der Glutspeer steht bei {@link BossSpears}.</li>
 *   <li><b>Glutamboss:</b> Fuß, Hals, Bahn mit spitzem Horn und Absatz – wie ein Amboss, nur wuchtiger; heiß mit einer
 *   leuchtenden Ebene über den glühenden Nähten, erkaltet ohne. Ruht der Schmied, liegt der Glutspeer quer auf der Bahn
 *   (der Schaft zeigt zum Schmied).</li>
 *   <li>Glutklumpen und Spawn-Ei als flache Bilder.</li>
 * </ul>
 */
final class ForgeModels {
    private ForgeModels() {}

    static final TextureSlot BODY = TextureSlot.create("body");
    static final TextureSlot TOP = TextureSlot.create("top");
    static final TextureSlot BODY_GLOW = TextureSlot.create("body_glow");
    static final TextureSlot TOP_GLOW = TextureSlot.create("top_glow");

    static void register(BlockModelGenerators blocks, ItemModelGenerators items) {
        anvil(blocks);
        for (var item : ForgeBlocks.flatItems()) {
            ModModelProvider.flat(items, item.get());
        }
        for (var egg : ForgeBlocks.spawnEggs()) {
            ModModelProvider.flat(items, egg.get());
        }
    }

    private static Material tex(String path) {
        return new Material(KingdomsAtWar.id(path));
    }

    // =====================================================================================
    // Der Glutamboss
    // =====================================================================================

    /** Die Teile des Ambosses (Bahn längs X, wie bei Blick nach Norden): {von x, y, z, bis x, y, z, oben?}. */
    private static final float[][] ANVIL_PARTS = {
            {1, 0, 2, 15, 4, 14, 0},          // Fuß
            {3, 4, 4, 13, 5, 12, 0},          // Absatz des Fußes
            {4, 5, 5.5f, 12, 10, 10.5f, 0},   // Hals
            {0, 10, 3, 16, 16, 13, 1},        // Bahn
            {-3, 12, 5, 0, 15.5f, 11, 1},     // Horn, in zwei Stufen spitz zulaufend
            {-5.5f, 13.2f, 6.5f, -3, 15, 9.5f, 1},
            {16, 13, 4, 17.5f, 16, 12, 1},    // Absatz am anderen Ende
    };

    /** Auf [0, 16] gebrachter Ausschnitt (Teile, die über den Block hinausragen, nehmen den Rand der Textur). */
    private static float[] span(float a, float b) {
        float lo = Math.max(0.0f, Math.min(a, 16.0f));
        float hi = Math.max(0.0f, Math.min(b, 16.0f));
        if (hi - lo < 1.0f) {
            float w = Math.min(16.0f, b - a);
            lo = a < 0.0f ? 0.0f : 16.0f - w;
            hi = lo + w;
        }
        return new float[] {lo, hi};
    }

    private static ExtendedModelTemplateBuilder anvilElements(ExtendedModelTemplateBuilder b, boolean glow) {
        for (float[] p : ANVIL_PARTS) {
            boolean top = p[6] > 0;
            b.element(e -> {
                float g = glow ? 0.01f : 0.0f;
                e.from(p[0] - g, p[1] - g, p[2] - g).to(p[3] + g, p[4] + g, p[5] + g);
                float[] x = span(p[0], p[3]);
                float[] z = span(p[2], p[5]);
                float[] v = span(16.0f - p[4], 16.0f - p[1]);
                for (Direction side : Direction.values()) {
                    TextureSlot slot = side == Direction.UP && top ? (glow ? TOP_GLOW : TOP) : (glow ? BODY_GLOW : BODY);
                    e.face(side, f -> {
                        switch (side.getAxis()) {
                            case Y -> f.uvs(x[0], z[0], x[1], z[1]);
                            case Z -> f.uvs(x[0], v[0], x[1], v[1]);
                            default -> f.uvs(z[0], v[0], z[1], v[1]);
                        }
                        f.texture(slot);
                    });
                }
                if (glow) {
                    e.lightEmission(15);
                }
            });
        }
        return b;
    }

    private static void anvil(BlockModelGenerators blocks) {
        Block anvil = ForgeBlocks.GLUT_ANVIL.get();
        // erkaltet: nur das Eisen
        ExtendedModelTemplateBuilder cold = ExtendedModelTemplateBuilder.builder().parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(BODY).requiredTextureSlot(TOP).requiredTextureSlot(TextureSlot.PARTICLE);
        anvilElements(cold, false);
        Identifier coldModel = cold.build().createWithSuffix(anvil, "_cold", new TextureMapping()
                .put(BODY, tex("block/glut_anvil_cold")).put(TOP, tex("block/glut_anvil_top_cold"))
                .put(TextureSlot.PARTICLE, tex("block/glut_anvil_cold")), blocks.modelOutput);
        // heiß: dazu die leuchtende Ebene über den Nähten
        TextureMapping hotTextures = new TextureMapping()
                .put(BODY, tex("block/glut_anvil")).put(TOP, tex("block/glut_anvil_top"))
                .put(BODY_GLOW, tex("block/glut_anvil_glow")).put(TOP_GLOW, tex("block/glut_anvil_top_glow"))
                .put(TextureSlot.PARTICLE, tex("block/glut_anvil"));
        ExtendedModelTemplateBuilder hot = ExtendedModelTemplateBuilder.builder().parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(BODY).requiredTextureSlot(TOP).requiredTextureSlot(BODY_GLOW).requiredTextureSlot(TOP_GLOW)
                .requiredTextureSlot(TextureSlot.PARTICLE);
        anvilElements(anvilElements(hot, false), true);
        Identifier hotModel = hot.build().createWithSuffix(anvil, "_hot", hotTextures, blocks.modelOutput);
        // ruhend: der Glutspeer liegt quer auf der Bahn, die Klinge über der Mitte, der Schaft zeigt zum Schmied (Norden)
        ExtendedModelTemplateBuilder rest = ExtendedModelTemplateBuilder.builder().parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(BODY).requiredTextureSlot(TOP).requiredTextureSlot(BODY_GLOW).requiredTextureSlot(TOP_GLOW)
                .requiredTextureSlot(MonsterGearModels.MODEL).requiredTextureSlot(MonsterGearModels.MODEL_GLOW).requiredTextureSlot(TextureSlot.PARTICLE);
        anvilElements(anvilElements(rest, false), true);
        BossSpears.addParts(rest, SpearShapes.GLUT_SPEAR, -1.6f, new float[] {8, 17, 8}, new float[] {90, 0, 0});
        Identifier restModel = rest.build().create(anvil, hotTextures.copy().put(MonsterGearModels.MODEL, tex("block/glut_anvil_spear"))
                .put(MonsterGearModels.MODEL_GLOW, tex("block/glut_anvil_spear_glow")), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(anvil)
                .with(PropertyDispatch.initial(GlutAnvilBlock.PHASE).generate(phase -> BlockModelGenerators.plainVariant(switch (phase) {
                    case DORMANT -> restModel;
                    case AWAKE -> hotModel;
                    case COLD -> coldModel;
                })))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleItemModel(anvil, restModel);
    }
}
