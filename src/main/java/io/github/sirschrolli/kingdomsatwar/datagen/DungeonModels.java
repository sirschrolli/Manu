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
        shrine(blocks);
        altar(blocks);
        well(blocks);
    }

    // =====================================================================================
    // Die besonderen Räume (seit 3.3.1)
    // =====================================================================================

    private static final TextureSlot BLOOD = TextureSlot.create("blood");
    private static final TextureSlot WATER = TextureSlot.create("water");

    /** Der Opferaltar: ein Sockel, darauf eine schwere Platte, in ihrer Mulde Blut (frisch leuchtet es schwach). */
    private static ModelTemplate altarModel(boolean lit) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(TextureSlot.SIDE, TextureSlot.TOP, BLOOD);
        if (!lit) {
            b.suffix("_spent");
        }
        b.element(e -> BreweryModels.box(e, 1, 0, 1, 15, 10, 15, d -> d.getAxis().isVertical() ? TextureSlot.TOP : TextureSlot.SIDE));
        b.element(e -> BreweryModels.box(e, 0, 10, 0, 16, 13, 16, d -> d == Direction.UP ? TextureSlot.TOP : TextureSlot.SIDE));
        b.element(e -> {
            BreweryModels.box(e, 4, 12.25f, 4, 12, 13.1f, 12, BreweryModels.all(BLOOD));
            if (lit) {
                e.lightEmission(9);
            }
        });
        return b.build();
    }

    private static void altar(BlockModelGenerators blocks) {
        Block block = Dungeons.SACRIFICE_ALTAR.get();
        Identifier[] models = new Identifier[2];
        for (boolean lit : new boolean[] {true, false}) {
            Material side = TextureMapping.getBlockTexture(block, "_side");
            TextureMapping mapping = new TextureMapping().put(TextureSlot.SIDE, side).put(TextureSlot.TOP, TextureMapping.getBlockTexture(block, "_top"))
                    .put(BLOOD, TextureMapping.getBlockTexture(block, lit ? "_blood" : "_blood_dry")).put(TextureSlot.PARTICLE, side);
            models[lit ? 0 : 1] = altarModel(lit).create(block, mapping, blocks.modelOutput);
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(
                        io.github.sirschrolli.kingdomsatwar.block.dungeon.SacrificeAltarBlock.LIT)
                .select(true, BlockModelGenerators.plainVariant(models[0]))
                .select(false, BlockModelGenerators.plainVariant(models[1]))));
        blocks.registerSimpleItemModel(block, models[0]);
    }

    /** Das Becken des Wunschbrunnens: oben Wasser mit Münzen auf dem Grund (versiegt: Schlamm), die Seiten aus Steinziegeln. */
    private static ModelTemplate wellModel(boolean dry) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(TextureSlot.SIDE, WATER);
        if (dry) {
            b.suffix("_dry");
        }
        b.element(e -> BreweryModels.box(e, 0, 0, 0, 16, 11, 16, d -> d == Direction.UP ? WATER : TextureSlot.SIDE));
        return b.build();
    }

    private static void well(BlockModelGenerators blocks) {
        Block block = Dungeons.WISHING_WELL.get();
        Material side = TextureMapping.getBlockTexture(net.minecraft.world.level.block.Blocks.STONE_BRICKS);
        Identifier wet = wellModel(false).create(block, new TextureMapping().put(TextureSlot.SIDE, side)
                .put(WATER, TextureMapping.getBlockTexture(block, "_water")).put(TextureSlot.PARTICLE, side), blocks.modelOutput);
        Identifier dry = wellModel(true).create(block, new TextureMapping().put(TextureSlot.SIDE, side)
                .put(WATER, TextureMapping.getBlockTexture(block, "_dry")).put(TextureSlot.PARTICLE, side), blocks.modelOutput);
        PropertyDispatch.C1<MultiVariant, Integer> dispatch = PropertyDispatch.initial(
                io.github.sirschrolli.kingdomsatwar.block.dungeon.WishingWellBlock.WISHES);
        for (int wishes = 0; wishes <= 3; wishes++) {
            dispatch.select(wishes, BlockModelGenerators.plainVariant(wishes == 0 ? dry : wet));
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        blocks.registerSimpleItemModel(block, wet);
    }

    // =====================================================================================
    // Der Wiederbelebungsschrein (seit 3.3.0)
    // =====================================================================================

    private static final TextureSlot BASE = TextureSlot.create("base");
    private static final TextureSlot GOLD = TextureSlot.create("gold");
    private static final TextureSlot CRYSTAL = TextureSlot.create("crystal");

    /**
     * Der Schrein: ein Sockel aus dunklem Stein, ein Schaft mit goldenem Herzen vorn (nach Norden), ein Kapitell, vier goldene Krallen und
     * darin der Herzkristall – über Eck gestellt, mit Spitze; brennt er ({@code lit}), leuchtet er aus sich selbst.
     */
    private static ModelTemplate shrineModel(boolean lit) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(BASE, TextureSlot.SIDE, TextureSlot.FRONT, TextureSlot.TOP, GOLD, CRYSTAL);
        if (!lit) {
            b.suffix("_spent");
        }
        b.element(e -> BreweryModels.box(e, 1, 0, 1, 15, 3, 15, BreweryModels.all(BASE)));
        b.element(e -> BreweryModels.box(e, 3, 3, 3, 13, 11, 13, d -> d == Direction.NORTH ? TextureSlot.FRONT : d.getAxis().isVertical() ? BASE
                : TextureSlot.SIDE));
        b.element(e -> BreweryModels.box(e, 2, 11, 2, 14, 13, 14, d -> d == Direction.UP ? TextureSlot.TOP : BASE));
        for (float[] c : new float[][] {{5, 5}, {10, 5}, {5, 10}, {10, 10}}) {
            b.element(e -> BreweryModels.box(e, c[0], 13, c[1], c[0] + 1, 15, c[1] + 1, BreweryModels.all(GOLD)));
        }
        b.element(e -> {
            BreweryModels.box(e, 6, 13, 6, 10, 17, 10, BreweryModels.all(CRYSTAL)).rotation(r -> r.origin(8, 15, 8).singleAxis(Direction.Axis.Y, 45f));
            if (lit) {
                e.lightEmission(15).ambientOcclusion(false);
            }
        });
        b.element(e -> {
            BreweryModels.box(e, 6.75f, 17, 6.75f, 9.25f, 18.75f, 9.25f, BreweryModels.all(CRYSTAL))
                    .rotation(r -> r.origin(8, 17, 8).singleAxis(Direction.Axis.Y, 45f));
            if (lit) {
                e.lightEmission(15).ambientOcclusion(false);
            }
        });
        return b.build();
    }

    private static void shrine(BlockModelGenerators blocks) {
        Block block = Dungeons.REVIVE_SHRINE.get();
        Material base = TextureMapping.getBlockTexture(block, "_base");
        Identifier[] models = new Identifier[2];
        for (boolean lit : new boolean[] {true, false}) {
            String spent = lit ? "" : "_spent";
            TextureMapping mapping = new TextureMapping().put(BASE, base).put(TextureSlot.SIDE, TextureMapping.getBlockTexture(block, "_side"))
                    .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(block, "_front" + spent))
                    .put(TextureSlot.TOP, TextureMapping.getBlockTexture(block, "_top"))
                    .put(GOLD, TextureMapping.getBlockTexture(net.minecraft.world.level.block.Blocks.GOLD_BLOCK))
                    .put(CRYSTAL, TextureMapping.getBlockTexture(block, "_crystal" + spent)).put(TextureSlot.PARTICLE, base);
            models[lit ? 0 : 1] = shrineModel(lit).create(block, mapping, blocks.modelOutput);
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(
                        io.github.sirschrolli.kingdomsatwar.block.dungeon.ReviveShrineBlock.LIT)
                .select(true, BlockModelGenerators.plainVariant(models[0]))
                .select(false, BlockModelGenerators.plainVariant(models[1]))).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleItemModel(block, models[0]);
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
