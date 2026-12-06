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
import net.minecraft.client.data.models.model.ModelTemplates;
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
        spikes(blocks);
        darts(blocks);
        vents(blocks);
    }

    // =====================================================================================
    // Die Fallen
    // =====================================================================================

    private static final TextureSlot PLATE = TextureSlot.create("plate");
    private static final TextureSlot SPIKE = TextureSlot.create("spike");

    /** Die Stachelfalle: eine Lochplatte, aus deren neun Löchern Stacheln ragen (eingefahren nur die Spitzen). */
    private static ModelTemplate spikesModel(boolean out) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(PLATE, SPIKE);
        if (!out) {
            b.suffix("_down");
        }
        b.element(e -> BreweryModels.box(e, 0, 0, 0, 16, 1, 16, BreweryModels.all(PLATE)));
        for (float sx : new float[] {3, 8, 13}) {
            for (float sz : new float[] {3, 8, 13}) {
                if (out) {
                    b.element(e -> BreweryModels.box(e, sx - 1, 1, sz - 1, sx + 1, 8, sz + 1, BreweryModels.all(SPIKE)));
                    b.element(e -> BreweryModels.box(e, sx - 0.5f, 8, sz - 0.5f, sx + 0.5f, 12, sz + 0.5f, BreweryModels.all(SPIKE)));
                } else {
                    b.element(e -> BreweryModels.box(e, sx - 0.5f, 1, sz - 0.5f, sx + 0.5f, 1.6f, sz + 0.5f, BreweryModels.all(SPIKE)));
                }
            }
        }
        return b.build();
    }

    private static void spikes(BlockModelGenerators blocks) {
        Block block = Dungeons.DUNGEON_SPIKES.get();
        Material plate = TextureMapping.getBlockTexture(block, "_plate");
        TextureMapping mapping = new TextureMapping().put(PLATE, plate).put(SPIKE, TextureMapping.getBlockTexture(block))
                .put(TextureSlot.PARTICLE, plate);
        Identifier out = spikesModel(true).create(block, mapping, blocks.modelOutput);
        Identifier down = spikesModel(false).create(block, mapping, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(
                        io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonSpikesBlock.EXTENDED)
                .select(true, BlockModelGenerators.plainVariant(out))
                .select(false, BlockModelGenerators.plainVariant(down))));
        blocks.registerSimpleItemModel(block, out);
    }

    /** Der Pfeilschlitz: eine Fratze vorn, die Seiten im Stein der Art; nach der Blickrichtung gedreht. */
    private static void darts(BlockModelGenerators blocks) {
        Block block = Dungeons.DUNGEON_DART_TRAP.get();
        PropertyDispatch.C1<MultiVariant, DungeonTheme> dispatch = PropertyDispatch.initial(
                io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonDartTrapBlock.THEME);
        Identifier first = null;
        for (DungeonTheme theme : DungeonTheme.values()) {
            Material side = TextureMapping.getBlockTexture(block, "_" + theme.id() + "_side");
            TextureMapping mapping = new TextureMapping().put(TextureSlot.FRONT, TextureMapping.getBlockTexture(block, "_" + theme.id() + "_front"))
                    .put(TextureSlot.SIDE, side).put(TextureSlot.TOP, side).put(TextureSlot.PARTICLE, side);
            Identifier model = ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(block, "_" + theme.id(), mapping, blocks.modelOutput);
            dispatch.select(theme, BlockModelGenerators.plainVariant(model));
            first = first == null ? model : first;
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleItemModel(block, first);
    }

    /** Die Düse: oben ein Gitter in einer Metallscheibe, ringsum der Stein der Art. */
    private static void vents(BlockModelGenerators blocks) {
        Block block = Dungeons.DUNGEON_VENT.get();
        Block darts = Dungeons.DUNGEON_DART_TRAP.get();
        PropertyDispatch.C1<MultiVariant, DungeonTheme> dispatch = PropertyDispatch.initial(
                io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonVentBlock.THEME);
        Identifier forge = null;
        for (DungeonTheme theme : DungeonTheme.values()) {
            Material side = TextureMapping.getBlockTexture(darts, "_" + theme.id() + "_side");
            TextureMapping mapping = new TextureMapping().put(TextureSlot.TOP, TextureMapping.getBlockTexture(block, "_" + theme.id()))
                    .put(TextureSlot.SIDE, side).put(TextureSlot.BOTTOM, side).put(TextureSlot.PARTICLE, side);
            Identifier model = ModelTemplates.CUBE_BOTTOM_TOP.createWithSuffix(block, "_" + theme.id(), mapping, blocks.modelOutput);
            dispatch.select(theme, BlockModelGenerators.plainVariant(model));
            if (theme == DungeonTheme.FORGE) {
                forge = model;
            }
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        blocks.registerSimpleItemModel(block, forge);
    }

    static void items(ItemModelGenerators items) {
        ModModelProvider.flat(items, Dungeons.DUNGEON_GATE.get().asItem());
        ModModelProvider.flat(items, Dungeons.DUNGEON_EXIT.get().asItem());
    }
}
