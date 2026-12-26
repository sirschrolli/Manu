package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.block.abyss.AbyssRiftBlock;
import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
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

/** Modelle des Abgrunds: Chaosgestein, Weltennaht, die Kristalle der verdrehten Schwerkraft und der Abgrundriss. */
final class AbyssModels {
    private AbyssModels() {}

    private static final TextureSlot PORTAL = TextureSlot.create("portal");
    private static final ModelTemplate RIFT_NS = riftTemplate(true);
    private static final ModelTemplate RIFT_EW = riftTemplate(false);

    private static ModelTemplate riftTemplate(boolean northSouth) {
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

    /** Das Uhrwerkherz: oben ein Zifferblatt, an den Seiten Uhrwerk, darüber (nur oben) eine Leuchtebene je Phase. */
    private static final TextureSlot HEART_GLOW = TextureSlot.create("glow");
    private static final ModelTemplate CLOCK_HEART = ExtendedModelTemplateBuilder.builder()
            .parent(Identifier.withDefaultNamespace("block/block"))
            .requiredTextureSlot(TextureSlot.TOP)
            .requiredTextureSlot(TextureSlot.SIDE)
            .requiredTextureSlot(TextureSlot.BOTTOM)
            .requiredTextureSlot(HEART_GLOW)
            .requiredTextureSlot(TextureSlot.PARTICLE)
            .element(element -> element.from(0, 0, 0).to(16, 16, 16)
                    .allFaces((direction, face) -> face.uvs(0, 0, 16, 16).texture(direction == Direction.UP ? TextureSlot.TOP
                            : direction == Direction.DOWN ? TextureSlot.BOTTOM : TextureSlot.SIDE).cullface(direction)))
            .element(element -> element.from(0, 0, 0).to(16, 16, 16).lightEmission(15).ambientOcclusion(false)
                    .face(Direction.UP, face -> face.uvs(0, 0, 16, 16).texture(HEART_GLOW).cullface(Direction.UP)))
            .build();

    /** Der Uhrturm (1.1): Uhrwerk, Zifferblatt, das Uhrwerkherz (je Phase), der Minutenzeiger, das Spawn-Ei. */
    private static void clockTower(BlockModelGenerators blocks, ItemModelGenerators items) {
        blocks.createTrivialCube(io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCKWORK.get());
        // das Email liegt gedreht (zufällig je Block) – auf dem großen Zifferblatt wiederholt sich kein Muster
        blocks.createRotatedVariantBlock(io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCK_FACE.get());
        Block heart = io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCK_HEART.get();
        Material side = TextureMapping.getBlockTexture(heart, "_side");
        TextureMapping base = new TextureMapping().put(TextureSlot.TOP, TextureMapping.getBlockTexture(heart, "_top")).put(TextureSlot.SIDE, side)
                .put(TextureSlot.BOTTOM, TextureMapping.getBlockTexture(io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCK_BRONZE.base().get()))
                .put(TextureSlot.PARTICLE, side);
        Identifier sleeping = CLOCK_HEART.create(heart, base.copyAndUpdate(HEART_GLOW, TextureMapping.getBlockTexture(heart, "_glow_sleeping")),
                blocks.modelOutput);
        Identifier awake = CLOCK_HEART.createWithSuffix(heart, "_awake", base.copyAndUpdate(HEART_GLOW, TextureMapping.getBlockTexture(heart, "_glow_awake")),
                blocks.modelOutput);
        Identifier defeated = CLOCK_HEART.createWithSuffix(heart, "_defeated", base.copyAndUpdate(TextureSlot.TOP, TextureMapping.getBlockTexture(heart,
                "_top_defeated")).copyAndUpdate(HEART_GLOW, TextureMapping.getBlockTexture(heart, "_glow_defeated")), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(heart).with(PropertyDispatch.initial(
                io.github.sirschrolli.kingdomsatwar.block.abyss.ClockHeartBlock.PHASE)
                .select(io.github.sirschrolli.kingdomsatwar.block.abyss.ClockHeartBlock.Phase.SLEEPING, BlockModelGenerators.plainVariant(sleeping))
                .select(io.github.sirschrolli.kingdomsatwar.block.abyss.ClockHeartBlock.Phase.AWAKE, BlockModelGenerators.plainVariant(awake))
                .select(io.github.sirschrolli.kingdomsatwar.block.abyss.ClockHeartBlock.Phase.DEFEATED, BlockModelGenerators.plainVariant(defeated))));
        ModModelProvider.flat(items, io.github.sirschrolli.kingdomsatwar.registry.ClockTower.HOUR_WARDEN_SPAWN_EGG.get());
        MonsterGearModels.weapon(items, io.github.sirschrolli.kingdomsatwar.registry.ClockTower.MINUTE_HAND.get(), "minute_hand",
                ArmoryShapes.MINUTE_HAND, 0.5f, 3.2f);
    }

    static void register(BlockModelGenerators blocks, ItemModelGenerators items) {
        clockTower(blocks, items);
        blocks.createTrivialCube(AbyssBlocks.CRACKED_CHAOS_STONE_BRICKS.get());
        ModModelProvider.glowingCube(blocks, AbyssBlocks.CHISELED_CHAOS_STONE.get());
        ModModelProvider.glowingCube(blocks, AbyssBlocks.WORLD_SEAM.get());
        crystal(blocks, AbyssBlocks.FLOAT_CRYSTAL.get());
        crystal(blocks, AbyssBlocks.LIFT_CRYSTAL.get());
        // der Schlund der Welten: Kronensplitter und Siegel (beide ohne Gegenstand)
        crystalBlock(blocks, AbyssBlocks.SEAL_SHARD.get());
        ModModelProvider.glowingCube(blocks, AbyssBlocks.HOARD_SEAL.get());

        Block rift = AbyssBlocks.ABYSS_RIFT.get();
        Material riftTexture = TextureMapping.getBlockTexture(rift).withForceTranslucent(true);
        TextureMapping riftMapping = new TextureMapping().put(PORTAL, riftTexture).put(TextureSlot.PARTICLE, riftTexture);
        Identifier ns = RIFT_NS.create(rift, riftMapping, blocks.modelOutput);
        Identifier ew = RIFT_EW.create(rift, riftMapping, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(rift).with(PropertyDispatch.initial(AbyssRiftBlock.AXIS)
                .select(Direction.Axis.X, BlockModelGenerators.plainVariant(ns))
                .select(Direction.Axis.Z, BlockModelGenerators.plainVariant(ew))));

        ModModelProvider.flat(items, AbyssBlocks.RIFT_KEY.get());
        // Chronit (seit 1.1): Erz im Chaosgestein, Kristall, Block, die Rüstung der Zeitwächter
        ModModelProvider.ore(blocks, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_ORE, AbyssBlocks.CHAOS_STONE.base().get(), "chronit");
        ModModelProvider.glowingCube(blocks, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_BLOCK.get());
        ModModelProvider.flat(items, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT.get());
        ModModelProvider.armor(items, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.TIMEWARDEN_HELMET.get(), io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.TIMEWARDEN_CHESTPLATE.get(), io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.TIMEWARDEN_LEGGINGS.get(),
                io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.TIMEWARDEN_BOOTS.get());
        ModModelProvider.flat(items, AbyssBlocks.WORLD_EATER_SPAWN_EGG.get());

        // der Schlund der Welten: die Trophäe (der Weltenspeer steht bei BossSpears)
        trophy(blocks);
    }

    // =====================================================================================
    // Kopf des Weltenfressers (Trophäe)
    // =====================================================================================

    private static final TextureSlot BASE = TextureSlot.create("base");
    private static final TextureSlot GOLD = TextureSlot.create("gold");
    private static final TextureSlot EYES = TextureSlot.create("eyes");
    private static final TextureSlot EYES_GLOW = TextureSlot.create("eyes_glow");

    /** Sockel: {von x, y, z, bis x, y, z, Werkstoff (0 Chaosgestein, 1 Gold, 2 gemeißelte Flanken, 3 deren Leuchten)}. */
    private static final float[][] TROPHY_PARTS = {
            {1, 0, 1, 15, 2, 15, 0},
            {1.5f, 2, 1.5f, 14.5f, 3, 14.5f, 1},
            {2.5f, 3, 2.5f, 13.5f, 5.5f, 13.5f, 2},
            {2.49f, 3, 2.49f, 13.51f, 5.5f, 13.51f, 3},
            {2, 5.5f, 2, 14, 6, 14, 1},
    };

    private static void trophy(BlockModelGenerators blocks) {
        Block trophy = AbyssBlocks.WORLD_EATER_TROPHY.get();
        String mod = io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.MODID;
        TextureMapping textures = new TextureMapping()
                .put(BASE, new Material(Identifier.fromNamespaceAndPath(mod, "block/polished_chaos_stone")))
                .put(GOLD, new Material(Identifier.withDefaultNamespace("block/gold_block")))
                .put(EYES, new Material(Identifier.fromNamespaceAndPath(mod, "block/chiseled_chaos_stone")))
                .put(EYES_GLOW, new Material(Identifier.fromNamespaceAndPath(mod, "block/chiseled_chaos_stone_glow")))
                .put(TextureSlot.PARTICLE, new Material(Identifier.fromNamespaceAndPath(mod, "block/polished_chaos_stone")));
        ExtendedModelTemplateBuilder b = ExtendedModelTemplateBuilder.builder().parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(BASE).requiredTextureSlot(GOLD).requiredTextureSlot(EYES).requiredTextureSlot(EYES_GLOW)
                .requiredTextureSlot(TextureSlot.PARTICLE);
        for (float[] p : TROPHY_PARTS) {
            int kind = (int) p[6];
            b.element(e -> {
                e.from(p[0], p[1], p[2]).to(p[3], p[4], p[5]);
                for (Direction side : Direction.values()) {
                    if (kind == 3 && side.getAxis() == Direction.Axis.Y) {
                        continue;
                    }
                    e.face(side, f -> {
                        switch (side.getAxis()) {
                            case Y -> f.uvs(p[0], p[2], p[3], p[5]);
                            case Z -> f.uvs(p[0], 16 - p[4], p[3], 16 - p[1]);
                            default -> f.uvs(p[2], 16 - p[4], p[5], 16 - p[1]);
                        }
                        TextureSlot slot = switch (kind) {
                            case 1 -> GOLD;
                            case 2 -> side.getAxis() == Direction.Axis.Y ? BASE : EYES;
                            case 3 -> EYES_GLOW;
                            default -> BASE;
                        };
                        f.texture(slot);
                        if (side == Direction.DOWN && p[1] == 0) {
                            f.cullface(Direction.DOWN);
                        }
                    });
                }
                if (kind == 3) {
                    e.lightEmission(15).ambientOcclusion(false);
                }
            });
        }
        Identifier model = b.build().create(trophy, textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(trophy, BlockModelGenerators.plainVariant(model)));
        blocks.itemModelOutput.accept(trophy.asItem(), net.minecraft.client.data.models.model.ItemModelUtils.composite(
                net.minecraft.client.data.models.model.ItemModelUtils.plainModel(model),
                net.minecraft.client.data.models.model.ItemModelUtils.specialModel(model,
                        new io.github.sirschrolli.kingdomsatwar.client.renderer.abyss.WorldEaterTrophyRenderer.ItemRenderer.Unbaked())));
    }

    /** Eine Kristalldruse mit Leuchtebene, nach ihrer Wuchsrichtung gedreht (wie eine Amethystdruse). */
    private static void crystal(BlockModelGenerators blocks, Block block) {
        crystalBlock(blocks, block);
        blocks.registerSimpleFlatItemModel(block);
    }

    /** Nur Blockmodell und -zustand einer Druse (für Blöcke ohne Gegenstand). */
    private static void crystalBlock(BlockModelGenerators blocks, Block block) {
        BlockModelGenerators.PlantType type = BlockModelGenerators.PlantType.EMISSIVE_NOT_TINTED;
        Identifier model = type.getCross().create(block, type.getTextureMapping(block), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATIONS_COLUMN_WITH_FACING));
    }
}
