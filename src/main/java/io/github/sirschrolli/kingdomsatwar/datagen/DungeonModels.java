package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Dungeons (seit 3.2.5): der Schlund – eine leuchtende, durchscheinende Ebene wie das Netherportal, je Art des Dungeons in
 * eigener Farbe (Gruft violett-grau, Schmiede glutrot, Eis frostblau, Versunkenes meergrün) – und der helle Rückweg. Beide wirbeln
 * (animierte Texturen); als Gegenstand flach.
 */
final class DungeonModels {
    private DungeonModels() {}

    private static final TextureSlot PORTAL = TextureSlot.create("portal");
    private static final ModelTemplate GATE_NS = template(true);
    private static final ModelTemplate GATE_EW = template(false);

    private static ModelTemplate template(boolean northSouth) {
        return ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(PORTAL)
                .requiredTextureSlot(TextureSlot.PARTICLE)
                .suffix(northSouth ? "_ns" : "_ew")
                .element(element -> {
                    if (northSouth) {
                        element.from(0, 0, 6).to(16, 16, 10).lightEmission(15).ambientOcclusion(false)
                                .face(Direction.NORTH, face -> face.uvs(0, 0, 16, 16).texture(PORTAL))
                                .face(Direction.SOUTH, face -> face.uvs(0, 0, 16, 16).texture(PORTAL));
                    } else {
                        element.from(6, 0, 0).to(10, 16, 16).lightEmission(15).ambientOcclusion(false)
                                .face(Direction.EAST, face -> face.uvs(0, 0, 16, 16).texture(PORTAL))
                                .face(Direction.WEST, face -> face.uvs(0, 0, 16, 16).texture(PORTAL));
                    }
                })
                .build();
    }

    static void register(BlockModelGenerators blocks) {
        Block gate = Dungeons.DUNGEON_GATE.get();
        PropertyDispatch.C2<MultiVariant, Direction.Axis, DungeonTheme> dispatch = PropertyDispatch.initial(DungeonGateBlock.AXIS,
                DungeonGateBlock.THEME);
        for (DungeonTheme theme : DungeonTheme.values()) {
            Material texture = TextureMapping.getBlockTexture(gate, "_" + theme.id()).withForceTranslucent(true);
            TextureMapping mapping = new TextureMapping().put(PORTAL, texture).put(TextureSlot.PARTICLE, texture);
            Identifier ns = GATE_NS.createWithSuffix(gate, "_" + theme.id(), mapping, blocks.modelOutput);
            Identifier ew = GATE_EW.createWithSuffix(gate, "_" + theme.id(), mapping, blocks.modelOutput);
            dispatch.select(Direction.Axis.X, theme, BlockModelGenerators.plainVariant(ns));
            dispatch.select(Direction.Axis.Z, theme, BlockModelGenerators.plainVariant(ew));
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(gate).with(dispatch));

        Block exit = Dungeons.DUNGEON_EXIT.get();
        Material texture = TextureMapping.getBlockTexture(exit).withForceTranslucent(true);
        TextureMapping mapping = new TextureMapping().put(PORTAL, texture).put(TextureSlot.PARTICLE, texture);
        Identifier ns = GATE_NS.create(exit, mapping, blocks.modelOutput);
        Identifier ew = GATE_EW.create(exit, mapping, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(exit).with(PropertyDispatch.initial(DungeonGateBlock.AXIS)
                .select(Direction.Axis.X, BlockModelGenerators.plainVariant(ns))
                .select(Direction.Axis.Z, BlockModelGenerators.plainVariant(ew))));
    }

    static void items(ItemModelGenerators items) {
        ModModelProvider.flat(items, Dungeons.DUNGEON_GATE.get().asItem());
        ModModelProvider.flat(items, Dungeons.DUNGEON_EXIT.get().asItem());
    }
}
