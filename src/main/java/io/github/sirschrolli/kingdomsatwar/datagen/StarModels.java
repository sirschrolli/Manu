package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.end.StarstoneBlock;
import io.github.sirschrolli.kingdomsatwar.registry.StarBlocks;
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
 * Modelle zu Asteria, der Sternenreiterin (0.65):
 * <ul>
 *   <li>Die Sternenlanze steht bei {@link BossSpears}.</li>
 *   <li><b>Sternstein:</b> ein Sockel aus Quarz mit Goldsaum, darauf ein hoher, über Eck gestellter Sternkristall in drei
 *   Stufen und vier kleine Kristalle an den Ecken – leuchtend (Lichtstärke 15) oder erloschen.</li>
 *   <li>Sternenschwingen wie Elytren (heil und zerrissen), Sternsplitter und Spawn-Ei als flache Bilder.</li>
 * </ul>
 */
final class StarModels {
    private StarModels() {}

    static final TextureSlot BASE = TextureSlot.create("base");
    static final TextureSlot BASE_TOP = TextureSlot.create("base_top");
    static final TextureSlot CRYSTAL = TextureSlot.create("crystal");

    static void register(BlockModelGenerators blocks, ItemModelGenerators items) {
        starstone(blocks);
        items.generateElytra(StarBlocks.STAR_WINGS.get());
        for (var item : StarBlocks.flatItems()) {
            ModModelProvider.flat(items, item.get());
        }
        for (var egg : StarBlocks.spawnEggs()) {
            ModModelProvider.flat(items, egg.get());
        }
    }

    private static Material tex(String path) {
        return new Material(KingdomsAtWar.id(path));
    }

    // =====================================================================================
    // Der Sternstein
    // =====================================================================================

    /** Sockel: {von x, y, z, bis x, y, z}. */
    private static final float[][] BASE_PARTS = {
            {2, 0, 2, 14, 3, 14},
    };

    /** Kristalle: {von x, y, z, bis x, y, z, Drehung um die Hochachse (Grad)}. */
    private static final float[][] CRYSTAL_PARTS = {
            {5.5f, 3, 5.5f, 10.5f, 11.5f, 10.5f, 45},       // der hohe Sternkristall, über Eck
            {6.3f, 11.5f, 6.3f, 9.7f, 14.2f, 9.7f, 45},
            {7.15f, 14.2f, 7.15f, 8.85f, 16, 8.85f, 45},
            {3.2f, 3, 3.2f, 5.2f, 7.5f, 5.2f, 0},            // vier kleine Kristalle an den Ecken
            {10.8f, 3, 3.2f, 12.8f, 6.5f, 5.2f, 0},
            {3.2f, 3, 10.8f, 5.2f, 6.5f, 12.8f, 0},
            {10.8f, 3, 10.8f, 12.8f, 8.0f, 12.8f, 0},
            {3.7f, 7.5f, 3.7f, 4.7f, 8.7f, 4.7f, 0},         // ihre Spitzen
            {11.3f, 6.5f, 3.7f, 12.3f, 7.5f, 4.7f, 0},
            {3.7f, 6.5f, 11.3f, 4.7f, 7.5f, 12.3f, 0},
            {11.3f, 8.0f, 11.3f, 12.3f, 9.4f, 12.3f, 0},
    };

    private static ExtendedModelTemplateBuilder starstoneElements(ExtendedModelTemplateBuilder b, boolean lit) {
        for (float[] p : BASE_PARTS) {
            b.element(e -> {
                e.from(p[0], p[1], p[2]).to(p[3], p[4], p[5]);
                for (Direction side : Direction.values()) {
                    e.face(side, f -> {
                        switch (side.getAxis()) {
                            case Y -> f.uvs(p[0], p[2], p[3], p[5]);
                            case Z -> f.uvs(p[0], 16 - p[4], p[3], 16 - p[1]);
                            default -> f.uvs(p[2], 16 - p[4], p[5], 16 - p[1]);
                        }
                        f.texture(side == Direction.UP ? BASE_TOP : BASE);
                    });
                }
            });
        }
        for (float[] p : CRYSTAL_PARTS) {
            b.element(e -> {
                e.from(p[0], p[1], p[2]).to(p[3], p[4], p[5]);
                for (Direction side : Direction.values()) {
                    e.face(side, f -> {
                        switch (side.getAxis()) {
                            case Y -> f.uvs(p[0], p[2], p[3], p[5]);
                            case Z -> f.uvs(p[0], 16 - p[4], p[3], 16 - p[1]);
                            default -> f.uvs(p[2], 16 - p[4], p[5], 16 - p[1]);
                        }
                        f.texture(CRYSTAL);
                    });
                }
                if (p[6] != 0) {
                    e.rotation(r -> r.origin(8, 8, 8).eulerXYZ(0, p[6], 0));
                }
                if (lit) {
                    e.lightEmission(15);
                }
            });
        }
        return b;
    }

    private static void starstone(BlockModelGenerators blocks) {
        Block stone = StarBlocks.STARSTONE.get();
        TextureMapping litTextures = new TextureMapping().put(BASE, tex("block/starstone_base")).put(BASE_TOP, tex("block/starstone_base_top"))
                .put(CRYSTAL, tex("block/starstone_crystal")).put(TextureSlot.PARTICLE, tex("block/starstone_crystal"));
        ExtendedModelTemplateBuilder lit = ExtendedModelTemplateBuilder.builder().parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(BASE).requiredTextureSlot(BASE_TOP).requiredTextureSlot(CRYSTAL).requiredTextureSlot(TextureSlot.PARTICLE);
        starstoneElements(lit, true);
        Identifier litModel = lit.build().create(stone, litTextures, blocks.modelOutput);
        ExtendedModelTemplateBuilder dim = ExtendedModelTemplateBuilder.builder().parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(BASE).requiredTextureSlot(BASE_TOP).requiredTextureSlot(CRYSTAL).requiredTextureSlot(TextureSlot.PARTICLE);
        starstoneElements(dim, false);
        Identifier dimModel = dim.build().createWithSuffix(stone, "_dim", litTextures.copy()
                .put(CRYSTAL, tex("block/starstone_crystal_dim")).put(TextureSlot.PARTICLE, tex("block/starstone_crystal_dim")),
                blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(stone)
                .with(PropertyDispatch.initial(StarstoneBlock.PHASE).generate(phase -> BlockModelGenerators.plainVariant(
                        phase == StarstoneBlock.Phase.DIM ? dimModel : litModel))));
        blocks.registerSimpleItemModel(stone, litModel);
    }
}
