package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.ElementalDragonEggBlock;
import io.github.sirschrolli.kingdomsatwar.block.TableBlock;
import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.Optional;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Erzeugt Blockstates, Block- und Gegenstandsmodelle.
 */
public class ModModelProvider extends ModelProvider {
    private static final TextureSlot BASE = TextureSlot.create("base");
    private static final TextureSlot OVERLAY = TextureSlot.create("overlay");
    private static final TextureSlot GLOW = TextureSlot.create("glow");
    /** Erze mit selbstleuchtendem Kern (eigene Glow-Textur, im Dunkeln voll hell). */
    private static final java.util.Set<String> GLOWING_ORES = java.util.Set.of("aetherit", "draconium", "soul_crystal", "abyssite", "moonstone", "aquamarine", "dusk_quartz", "sky_iron", "chronit",
            "fire_opal", "phasit", "echo_crystal", "chaos_iron");

    /**
     * Erz-Modell aus zwei Schichten: unten die echte Vanilla-Textur (Stein oder Tiefenschiefer),
     * darüber die Erz-Flecken der Mod. So passen die Erze immer zum umgebenden Gestein.
     */
    private static final ModelTemplate ORE_OVERLAY = ExtendedModelTemplateBuilder.builder()
            .parent(Identifier.withDefaultNamespace("block/block"))
            .requiredTextureSlot(BASE)
            .requiredTextureSlot(OVERLAY)
            .requiredTextureSlot(TextureSlot.PARTICLE)
            .element(element -> element.from(0, 0, 0).to(16, 16, 16)
                    .allFaces((direction, face) -> face.uvs(0, 0, 16, 16).texture(BASE).cullface(direction)))
            .element(element -> element.from(0, 0, 0).to(16, 16, 16)
                    .allFaces((direction, face) -> face.uvs(0, 0, 16, 16).texture(OVERLAY).cullface(direction)))
            .build();

    /** Wie {@link #ORE_OVERLAY}, mit dritter, selbstleuchtender Schicht für den Kristallkern. */
    private static final ModelTemplate ORE_OVERLAY_GLOW = ExtendedModelTemplateBuilder.builder()
            .parent(Identifier.withDefaultNamespace("block/block"))
            .requiredTextureSlot(BASE)
            .requiredTextureSlot(OVERLAY)
            .requiredTextureSlot(GLOW)
            .requiredTextureSlot(TextureSlot.PARTICLE)
            .element(element -> element.from(0, 0, 0).to(16, 16, 16)
                    .allFaces((direction, face) -> face.uvs(0, 0, 16, 16).texture(BASE).cullface(direction)))
            .element(element -> element.from(0, 0, 0).to(16, 16, 16)
                    .allFaces((direction, face) -> face.uvs(0, 0, 16, 16).texture(OVERLAY).cullface(direction)))
            .element(element -> element.from(0, 0, 0).to(16, 16, 16).lightEmission(15).ambientOcclusion(false)
                    .allFaces((direction, face) -> face.uvs(0, 0, 16, 16).texture(GLOW).cullface(direction)))
            .build();

    /** Vollblock mit zweiter, selbstleuchtender Schicht (glühende Adern bzw. Kristallkern). */
    private static final ModelTemplate CUBE_GLOW = ExtendedModelTemplateBuilder.builder()
            .parent(Identifier.withDefaultNamespace("block/block"))
            .requiredTextureSlot(TextureSlot.ALL)
            .requiredTextureSlot(GLOW)
            .requiredTextureSlot(TextureSlot.PARTICLE)
            .element(element -> element.from(0, 0, 0).to(16, 16, 16)
                    .allFaces((direction, face) -> face.uvs(0, 0, 16, 16).texture(TextureSlot.ALL).cullface(direction)))
            .element(element -> element.from(0, 0, 0).to(16, 16, 16).lightEmission(15).ambientOcclusion(false)
                    .allFaces((direction, face) -> face.uvs(0, 0, 16, 16).texture(GLOW).cullface(direction)))
            .build();

    /** Risse eines brütenden Eis (dunkler Rand) und das leuchtende Innere. */
    private static final TextureSlot CRACKS = TextureSlot.create("cracks");
    /**
     * Eiform wie beim echten Drachenei: ineinander geschobene Quader (x/z von, y von, x/z bis, y bis) –
     * am breitesten im unteren Drittel, nach oben spitz zulaufend.
     */
    private static final float[][] EGG_LAYERS = {
            {3, 0, 13, 13}, {2, 1, 14, 11}, {1, 3, 15, 8}, {4, 13, 12, 14}, {5, 14, 11, 15}, {6, 15, 10, 16}};

    /** Ei-Form aus ineinander geschobenen Quadern. */
    private static final ModelTemplate DRAGON_EGG = eggTemplate(false);
    /** Wie {@link #DRAGON_EGG}, mit Rissen und selbstleuchtendem Inneren darüber (brütendes Ei). */
    private static final ModelTemplate DRAGON_EGG_CRACKED = eggTemplate(true);

    private static ModelTemplate eggTemplate(boolean cracked) {
        ExtendedModelTemplateBuilder builder = ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(TextureSlot.ALL)
                .requiredTextureSlot(TextureSlot.PARTICLE)
                .ambientOcclusion(false);
        java.util.List<TextureSlot> slots = cracked ? java.util.List.of(TextureSlot.ALL, CRACKS, GLOW) : java.util.List.of(TextureSlot.ALL);
        if (cracked) {
            builder.requiredTextureSlot(CRACKS).requiredTextureSlot(GLOW);
        }
        for (TextureSlot slot : slots) {
            for (float[] layer : EGG_LAYERS) {
                builder.element(element -> eggLayer(element, slot, layer[0], layer[1], layer[2], layer[3]));
            }
        }
        return builder.build();
    }

    public ModModelProvider(PackOutput output) {
        super(output, KingdomsAtWar.MODID);
    }

    private static void eggLayer(net.neoforged.neoforge.client.model.generators.template.ElementBuilder element,
            TextureSlot slot, float min, float y1, float max, float y2) {
        element.from(min, y1, min).to(max, y2, max)
                .allFaces((direction, face) -> {
                    switch (direction) {
                        case UP, DOWN -> face.uvs(min, min, max, max);
                        default -> face.uvs(min, 16 - y2, max, 16 - y1);
                    }
                    face.texture(slot);
                });
        if (slot == GLOW) {
            element.lightEmission(15);
        }
    }

    @Override
    protected void registerModels(BlockModelGenerators blocks, ItemModelGenerators items) {
        // --- Baublöcke: Vollblock, Treppe, Stufe, Mauer ---
        for (BuildingSet set : ModBlocks.BUILDING_SETS) {
            BlockModelGenerators.BlockFamilyProvider family = blocks.family(set.base().get())
                    .stairs(set.stairs().get())
                    .slab(set.slab().get());
            if (set.wall() != null) {
                family.wall(set.wall().get());
            }
        }
        blocks.createAxisAlignedPillarBlock(ModBlocks.STONE_PILLAR.get(), TexturedModel.COLUMN);
        blocks.createAxisAlignedPillarBlock(ModBlocks.TIMBER_BEAM.get(), TexturedModel.COLUMN);
        blocks.createTrivialCube(ModBlocks.TIMBER_FRAME.get());
        blocks.createTrivialCube(ModBlocks.TIMBER_FRAME_DIAGONAL.get());
        blocks.createTrivialCube(ModBlocks.TIMBER_FRAME_CROSS.get());
        blocks.createTrivialCube(ModBlocks.DARK_TIMBER_FRAME.get());
        blocks.createTrivialCube(ModBlocks.DARK_TIMBER_FRAME_DIAGONAL.get());
        blocks.createTrivialCube(ModBlocks.DARK_TIMBER_FRAME_CROSS.get());

        // --- Fenster, Türen, Fensterläden und Licht ---
        blocks.createGlassBlocks(ModBlocks.LEADED_GLASS.get(), ModBlocks.LEADED_GLASS_PANE.get());
        blocks.createDoor(ModBlocks.CASTLE_DOOR.get());
        // nicht "orientable": so steht das ausgesägte Herz im geöffneten Laden immer aufrecht
        blocks.createTrapdoor(ModBlocks.GREEN_SHUTTERS.get());
        blocks.createTrapdoor(ModBlocks.RED_SHUTTERS.get());
        blocks.createLantern(ModBlocks.STEEL_LANTERN.get());
        blocks.createLantern(ModBlocks.AETHERIT_LANTERN.get());
        Block chandelier = ModBlocks.CHANDELIER.get();
        Identifier chandelierModel = DecorModels.chandelier().create(chandelier,
                TextureMapping.cube(chandelier).copySlot(TextureSlot.ALL, TextureSlot.PARTICLE), blocks.modelOutput);
        blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(chandelier, BlockModelGenerators.plainVariant(chandelierModel)));
        blocks.registerSimpleFlatItemModel(chandelier.asItem());
        // Bannsiegel der Erzmagier: eine Wand je Element (durchscheinend, schimmernd)
        Block barrier = ModBlocks.ARCANE_BARRIER.get();
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(barrier).with(
                PropertyDispatch.initial(io.github.sirschrolli.kingdomsatwar.block.ArcaneBarrierBlock.ELEMENT).generate(element -> {
                    Material tex = new Material(KingdomsAtWar.id("block/arcane_barrier_" + element.id()));
                    return BlockModelGenerators.plainVariant(ModelTemplates.CUBE_ALL.createWithSuffix(barrier, "_" + element.id(),
                            new TextureMapping().put(TextureSlot.ALL, tex).put(TextureSlot.PARTICLE, tex), blocks.modelOutput));
                })));
        // Baugerüst des Baumeisters (ohne Gegenstand)
        Block scaffold = ModBlocks.BUILDER_SCAFFOLD.get();
        Material scaffoldDeck = new Material(KingdomsAtWar.id("block/builder_scaffold_deck"));
        Identifier scaffoldModel = DecorModels.scaffold().create(scaffold, new TextureMapping()
                .put(DecorModels.POLE, new Material(KingdomsAtWar.id("block/builder_scaffold_pole")))
                .put(DecorModels.DECK, scaffoldDeck)
                .put(DecorModels.SLAT, new Material(KingdomsAtWar.id("block/builder_scaffold_slat")))
                .put(TextureSlot.PARTICLE, scaffoldDeck), blocks.modelOutput);
        blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(scaffold, BlockModelGenerators.plainVariant(scaffoldModel)));

        // --- Zinnen (Textur des Baustoffs) ---
        ModelTemplate battlementTemplate = DecorModels.battlement();
        ModBlocks.BATTLEMENTS.forEach((battlement, material) -> {
            TextureMapping stone = TextureMapping.cube(material.base().get()).copySlot(TextureSlot.ALL, TextureSlot.PARTICLE);
            facing(blocks, battlement.get(), battlementTemplate.create(battlement.get(), stone, blocks.modelOutput));
        });

        // --- Möbel (Vanilla-Holztexturen) ---
        furniture(blocks);
        crystals(blocks);

        // --- Erze (zweischichtig) ---
        ore(blocks, ModBlocks.CARBON_ORE, Blocks.STONE, "carbon");
        ore(blocks, ModBlocks.DEEPSLATE_CARBON_ORE, Blocks.DEEPSLATE, "carbon");
        ore(blocks, ModBlocks.GEMSTONE_ORE, Blocks.STONE, "gemstone");
        ore(blocks, ModBlocks.DEEPSLATE_GEMSTONE_ORE, Blocks.DEEPSLATE, "gemstone");
        ore(blocks, ModBlocks.KONTERIT_ORE, Blocks.STONE, "konterit");
        ore(blocks, ModBlocks.DEEPSLATE_KONTERIT_ORE, Blocks.DEEPSLATE, "konterit");
        ore(blocks, ModBlocks.AETHERIT_ORE, Blocks.STONE, "aetherit");
        ore(blocks, ModBlocks.DEEPSLATE_AETHERIT_ORE, Blocks.DEEPSLATE, "aetherit");
        ore(blocks, ModBlocks.DRACONIUM_ORE, Blocks.STONE, "draconium");
        ore(blocks, ModBlocks.DEEPSLATE_DRACONIUM_ORE, Blocks.DEEPSLATE, "draconium");
        ore(blocks, ModBlocks.WYVERNIT_ORE, Blocks.STONE, "wyvernit");

        // --- Speicherblöcke ---
        blocks.createTrivialCube(ModBlocks.CARBON_BLOCK.get());
        blocks.createTrivialCube(ModBlocks.GEMSTONE_BLOCK.get());
        blocks.createTrivialCube(ModBlocks.KONTERIT_BLOCK.get());
        glowingCube(blocks, ModBlocks.AETHERIT_BLOCK.get());
        glowingCube(blocks, ModBlocks.DRACONIUM_BLOCK.get());
        blocks.createTrivialCube(ModBlocks.WYVERNIT_BLOCK.get());
        blocks.createTrivialCube(io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORITE.get());
        blocks.createTrivialCube(io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORIC_IRON_BLOCK.get());
        blocks.createTrivialCube(ModBlocks.STEEL_BLOCK.get());

        // --- Dracheneier: heil (hatch=0) und drei Riss-Stufen beim Brüten ---
        for (DeferredBlock<ElementalDragonEggBlock> egg : ModBlocks.allDragonEggs()) {
            ElementalDragonEggBlock block = egg.get();
            TextureMapping mapping = TextureMapping.cube(block).copySlot(TextureSlot.ALL, TextureSlot.PARTICLE);
            Identifier whole = DRAGON_EGG.create(block, mapping, blocks.modelOutput);
            String kind = block.getBreed().id();
            PropertyDispatch.C1<MultiVariant, Integer> stages = PropertyDispatch.initial(ElementalDragonEggBlock.HATCH)
                    .select(0, BlockModelGenerators.plainVariant(whole));
            for (int stage = 1; stage <= 3; stage++) {
                TextureMapping cracked = mapping.copyAndUpdate(CRACKS, new Material(KingdomsAtWar.id("block/dragon_egg_cracks_" + stage)))
                        .copyAndUpdate(GLOW, new Material(KingdomsAtWar.id("block/" + kind + "_dragon_egg_glow_" + stage)));
                Identifier model = DRAGON_EGG_CRACKED.createWithSuffix(block, "_hatch_" + stage, cracked, blocks.modelOutput);
                stages.select(stage, BlockModelGenerators.plainVariant(model));
            }
            blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(stages));
        }

        // --- Feldherrentisch (dreht sich zum Spieler) ---
        Block table = ModBlocks.RECRUITMENT_TABLE.get();
        Material spruce = new Material(Identifier.withDefaultNamespace("block/spruce_planks"));
        TextureMapping tableTextures = new TextureMapping()
                .put(RecruitmentTableModel.WOOD, spruce)
                .put(RecruitmentTableModel.LEG, new Material(Identifier.withDefaultNamespace("block/stripped_spruce_log")))
                .put(RecruitmentTableModel.CLOTH, new Material(KingdomsAtWar.id("block/recruitment_table_cloth")))
                .put(RecruitmentTableModel.BANNER, new Material(KingdomsAtWar.id("block/recruitment_table_banner")))
                .put(RecruitmentTableModel.ITEMS, new Material(KingdomsAtWar.id("block/recruitment_table_items")))
                .put(TextureSlot.PARTICLE, spruce);
        Identifier tableModel = RecruitmentTableModel.template().create(table, tableTextures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(table, BlockModelGenerators.plainVariant(tableModel))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));

        // --- Söldnertafel: Pfosten, Brett mit Anschlägen, Abdeckbrett; dreht sich wie der Tisch ---
        Block mercenaryBoard = ModBlocks.MERCENARY_BOARD.get();
        Material boardBack = new Material(Identifier.withDefaultNamespace("block/spruce_planks"));
        TextureMapping boardTextures = new TextureMapping()
                .put(MercenaryBoardModel.POST, new Material(Identifier.withDefaultNamespace("block/dark_oak_log")))
                .put(MercenaryBoardModel.POST_END, new Material(Identifier.withDefaultNamespace("block/dark_oak_log_top")))
                .put(MercenaryBoardModel.BOARD, new Material(KingdomsAtWar.id("block/mercenary_board")))
                .put(MercenaryBoardModel.BACK, boardBack)
                .put(MercenaryBoardModel.ROOF, new Material(Identifier.withDefaultNamespace("block/dark_oak_planks")))
                .put(TextureSlot.PARTICLE, boardBack);
        Identifier boardModel = MercenaryBoardModel.template().create(mercenaryBoard, boardTextures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(mercenaryBoard, BlockModelGenerators.plainVariant(boardModel))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));

        // --- Magietisch: Sockel, Säule, Platte mit Siegelkreis; Runen und Kristalle leuchten ---
        Block magicTable = ModBlocks.MAGIC_TABLE.get();
        TextureMapping magicTextures = new TextureMapping()
                .put(MagicTableModel.BASE, new Material(KingdomsAtWar.id("block/magic_table_base")))
                .put(MagicTableModel.BASE_TOP, new Material(KingdomsAtWar.id("block/magic_table_base_top")))
                .put(MagicTableModel.BOTTOM, new Material(KingdomsAtWar.id("block/magic_table_bottom")))
                .put(MagicTableModel.GOLD, new Material(KingdomsAtWar.id("block/magic_table_gold")))
                .put(MagicTableModel.COLUMN, new Material(KingdomsAtWar.id("block/magic_table_column")))
                .put(MagicTableModel.COLUMN_GLOW, new Material(KingdomsAtWar.id("block/magic_table_column_glow")))
                .put(MagicTableModel.TOP, new Material(KingdomsAtWar.id("block/magic_table_top")))
                .put(MagicTableModel.TOP_GLOW, new Material(KingdomsAtWar.id("block/magic_table_top_glow")))
                .put(MagicTableModel.TOP_SIDE, new Material(KingdomsAtWar.id("block/magic_table_top_side")))
                .put(MagicTableModel.TOP_SIDE_GLOW, new Material(KingdomsAtWar.id("block/magic_table_top_side_glow")))
                .put(MagicTableModel.CRYSTAL, new Material(KingdomsAtWar.id("block/magic_table_crystal")))
                .put(TextureSlot.PARTICLE, new Material(KingdomsAtWar.id("block/magic_table_base")));
        Identifier magicModel = MagicTableModel.template().create(magicTable, magicTextures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(magicTable, BlockModelGenerators.plainVariant(magicModel)));

        // --- Wegstein (seit 1.12): Sockel, Schaft mit Rune, Bronzeband, Spitze mit Kristallfassung ---
        Block waystone = ModBlocks.WAYSTONE.get();
        TextureMapping waystoneTextures = new TextureMapping()
                .put(WaystoneModel.BASE_SIDE, new Material(KingdomsAtWar.id("block/waystone_base_side")))
                .put(WaystoneModel.BASE_TOP, new Material(KingdomsAtWar.id("block/waystone_base_top")))
                .put(WaystoneModel.SHAFT, new Material(KingdomsAtWar.id("block/waystone_shaft")))
                .put(WaystoneModel.SHAFT_GLOW, new Material(KingdomsAtWar.id("block/waystone_shaft_glow")))
                .put(WaystoneModel.BRONZE, new Material(KingdomsAtWar.id("block/waystone_bronze")))
                .put(WaystoneModel.CAP_SIDE, new Material(KingdomsAtWar.id("block/waystone_cap_side")))
                .put(WaystoneModel.CAP_TOP, new Material(KingdomsAtWar.id("block/waystone_cap_top")))
                .put(WaystoneModel.CAP_GLOW, new Material(KingdomsAtWar.id("block/waystone_cap_glow")))
                .put(TextureSlot.PARTICLE, new Material(KingdomsAtWar.id("block/waystone_shaft")));
        Identifier waystoneModel = WaystoneModel.template().create(waystone, waystoneTextures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(waystone, BlockModelGenerators.plainVariant(waystoneModel)));

        // --- Stadtbanner: zwei Hälften, dreht sich zum Spieler ---
        Block banner = ModBlocks.TOWN_BANNER.get();
        TextureMapping bannerLower = new TextureMapping()
                .put(TownBannerModel.STONE, vanilla("stone_bricks"))
                .put(TownBannerModel.SLAB, vanilla("smooth_stone"))
                .put(TownBannerModel.POLE, vanilla("stripped_dark_oak_log"))
                .put(TownBannerModel.GOLD, vanilla("gold_block"))
                .put(TownBannerModel.CLOTH, new Material(KingdomsAtWar.id("block/town_banner_cloth_lower")))
                .put(TextureSlot.PARTICLE, new Material(KingdomsAtWar.id("block/town_banner_cloth_upper")));
        TextureMapping bannerUpper = new TextureMapping()
                .put(TownBannerModel.POLE, vanilla("stripped_dark_oak_log"))
                .put(TownBannerModel.GOLD, vanilla("gold_block"))
                .put(TownBannerModel.CLOTH, new Material(KingdomsAtWar.id("block/town_banner_cloth_upper")))
                .put(TextureSlot.PARTICLE, new Material(KingdomsAtWar.id("block/town_banner_cloth_upper")));
        Identifier bannerLowerModel = TownBannerModel.lower().createWithSuffix(banner, "_lower", bannerLower, blocks.modelOutput);
        Identifier bannerUpperModel = TownBannerModel.upper().createWithSuffix(banner, "_upper", bannerUpper, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(banner)
                .with(PropertyDispatch.initial(io.github.sirschrolli.kingdomsatwar.block.TownBannerBlock.HALF)
                        .select(net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER, BlockModelGenerators.plainVariant(bannerLowerModel))
                        .select(net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER, BlockModelGenerators.plainVariant(bannerUpperModel)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleFlatItemModel(banner.asItem());

        // --- Feldfrüchte: 8 Altersstufen, 4 Texturen ---
        for (DeferredBlock<? extends CropBlock> crop : ModBlocks.CROPS) {
            Item planted = crop.get().asItem();
            if (io.github.sirschrolli.kingdomsatwar.kitchen.Served.of(planted) != null) {
                // Zwiebel, Knoblauch, Hopfen, Trauben pflanzt man selbst: Der Gegenstand ist die Frucht und hat ihr 3D-Modell (seit 2.0)
                stages(blocks, crop.get(), CropBlock.AGE, false, 0, 0, 1, 1, 2, 2, 2, 3);
                flat(items, planted);
            } else {
                blocks.createCropBlock(crop.get(), CropBlock.AGE, 0, 0, 1, 1, 2, 2, 2, 3);
            }
        }

        // --- Zierblumen mit Blumentopf ---
        ModBlocks.FLOWERS.forEach((flower, pot) ->
                blocks.createPlantWithDefaultItem(flower.get(), pot.get(), BlockModelGenerators.PlantType.NOT_TINTED));

        // --- Festmahl: vier Stufen, dreht sich zum Spieler ---
        Block feast = ModBlocks.FEAST.get();

        PropertyDispatch.C1<MultiVariant, Integer> servings = PropertyDispatch.initial(io.github.sirschrolli.kingdomsatwar.block.FeastBlock.EATEN);
        for (int eaten = 0; eaten < io.github.sirschrolli.kingdomsatwar.block.FeastBlock.SERVINGS; eaten++) {
            // (die Modelle zeichnet tools/kueche/bloecke.py, seit 2.0)
            servings.select(eaten, BlockModelGenerators.plainVariant(KingdomsAtWar.id("block/kitchen/feast" + (eaten == 0 ? "" : "_eaten_" + eaten))));
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(feast).with(servings).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleFlatItemModel(feast.asItem());

        // --- die Küche der Welten (1.16): der Käselaib (vier Stufen, dreht sich zum Spieler), die Glutschote, die Speisen ---
        Block wheel = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.CHEESE_WHEEL.get();

        PropertyDispatch.C1<MultiVariant, Integer> slices = PropertyDispatch.initial(io.github.sirschrolli.kingdomsatwar.block.CheeseWheelBlock.EATEN);
        for (int eaten = 0; eaten < io.github.sirschrolli.kingdomsatwar.block.CheeseWheelBlock.SERVINGS; eaten++) {
            slices.select(eaten, BlockModelGenerators.plainVariant(KingdomsAtWar.id("block/kitchen/cheese_wheel" + (eaten == 0 ? "" : "_eaten_" + eaten))));
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(wheel).with(slices).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        flat(items, wheel.asItem());
        // die Pflanzen (Stufen ohne eigenes Gegenstandsmodell – das kommt mit den Speisen über flat(), plastisch in der Hand):
        // Glutschote und Schattenknollen als Feldfrucht, Meertrauben und die Sträucher im Kreuz, der Reis hoch aus dem Wasser
        stages(blocks, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.EMBER_PEPPERS.get(), net.minecraft.world.level.block.NetherWartBlock.AGE,
                false, 0, 1, 2, 3);
        stages(blocks, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SHADOW_TUBERS.get(), CropBlock.AGE, false, 0, 0, 1, 1, 2, 2, 2, 3);
        stages(blocks, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SEA_GRAPE_PLANT.get(), io.github.sirschrolli.kingdomsatwar.block.crop.SeaGrapeBlock.AGE,
                true, 0, 1, 2, 3);
        for (var bush : io.github.sirschrolli.kingdomsatwar.registry.Cuisine.bushes()) {
            stages(blocks, bush.get(), io.github.sirschrolli.kingdomsatwar.block.crop.BerryBushBlock.AGE, true, 0, 1, 2, 3);
        }
        // der Meersalat (1.0 Beta 10) wächst wie die Meertrauben unter Wasser
        stages(blocks, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SEA_LETTUCE_PLANT.get(), io.github.sirschrolli.kingdomsatwar.block.crop.SeaGrapeBlock.AGE,
                true, 0, 1, 2, 3);
        this.rice(blocks);
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.FLOUR.get());
        // die Vorräte der Burgküche (2.0) und ihre drei Feldfrüchte (die Frucht ist zugleich der Samen)
        for (var crop : io.github.sirschrolli.kingdomsatwar.registry.Provisions.crops()) {
            stages(blocks, crop.get(), CropBlock.AGE, false, 0, 0, 1, 1, 2, 2, 2, 3);
        }
        for (var provision : io.github.sirschrolli.kingdomsatwar.registry.Provisions.all()) {
            flat(items, provision.get());
        }
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RICE.get());
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.STAR_ANISE.get());   // ein Gewürz, kein Essen – darum nicht unter foods()
        for (DeferredItem<? extends Item> food : io.github.sirschrolli.kingdomsatwar.registry.Cuisine.foods()) {
            flat(items, food.get());
        }
        // die Brauerei (2.2)
        BreweryModels.register(blocks);
        BreweryModels.registerItems(items);
        PantryModels.register(blocks);
        PantryModels.registerItems(items);
        SmithingModels.register(blocks);
        TailoringModels.register(blocks);
        TailoringModels.registerItems(items);
        RuneModels.register(blocks);        // seit 3.6.0: die Runenschmiede
        RuneModels.registerItems(items);
        FortuneModels.register(blocks);     // seit 3.6.1: die Kristallkugel und die Tarotkarten
        FortuneModels.registerItems(items);
        freshAsh(blocks);                   // seit 3.7.1: der Vulkanausbruch – die frische Asche und die Vulkanasche
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Volcanic.VOLCANIC_ASH.get());
        wildfire(blocks);                   // seit 3.7.4: der Waldbrand – das Waldfeuer und der Brandboden
        for (var arrow : io.github.sirschrolli.kingdomsatwar.registry.Fletching.arrows()) {
            flat(items, arrow.get());       // seit 3.7.5: die Pfeile des Pfeilmachers (flach wie die Pfeile von Minecraft)
        }
        TrappingModels.register(blocks);    // seit 3.7.6: Schlinge, Kastenfalle und Fellteppiche
        TrophyModels.register(blocks);      // seit 3.7.8: die Angelpokale
        for (var pelt : io.github.sirschrolli.kingdomsatwar.registry.Trapping.pelts()) {
            flat(items, pelt.get());        // die Fuchsfelle
        }
        GlassworksModels.register(blocks);       // seit 3.2.14: Buntglasfenster und Glasbläsertisch
        GlassworksModels.registerItems(items);
        TempleModels.register(blocks);           // seit 3.3.0: Fallentempel
        TempleModels.registerItems(items);
        ArchaeologyModels.register(blocks, items);   // seit 3.3.9: Archäologie
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Expeditions.EXPEDITION_NOTE.get());   // seit 3.3.10: Aldrics Kartenblatt
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Ghosts.VILLAGE_GHOST_SPAWN_EGG.get());   // seit 3.3.11: das Geister-Spawn-Ei
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.BASILISK_SPAWN_EGG.get());       // seit 3.4.0: der Basilisk
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.BASILISK_EYE.get());             // und sein Auge
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.MIMIC_SPAWN_EGG.get());          // seit 3.4.1: die Mimik
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.KOBOLD_SPAWN_EGG.get());         // seit 3.4.2: der Kobold
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.YETI_SPAWN_EGG.get());           // seit 3.4.3: der Yeti
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.ICE_CHUNK_ITEM.get());           // und sein Eisbrocken
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.MAMMOTH_SPAWN_EGG.get());        // seit 3.4.4: das Mammut
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.GIANT_TURTLE_SPAWN_EGG.get());   // seit 3.4.5: die Riesenschildkröte
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.CENTAUR_SPAWN_EGG.get());        // seit 3.4.6: die Zentauren
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE_PIG_SPAWN_EGG.get());    // seit 3.4.7: das Trüffelschwein
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE.get());                  // seine Trüffel
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE_RAGOUT.get());           // und das Ragout daraus
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.BLOODHOUND_SPAWN_EGG.get());     // seit 3.4.8: der Bluthund
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Legends.CARRIER_PIGEON_SPAWN_EGG.get()); // seit 3.4.9: die Brieftaube
        NestModels.register(blocks);             // seit 3.3.4: das Spinnennest
        MagpieModels.register(blocks);           // seit 2.0: die Diebesgilde
        HoardModels.register(blocks);            // 2.0: der Münzhaufen der wilden Drachen
        FungalModels.register(blocks);           // seit 3.3.5: die Pilzhöhle
        ClockworkModels.register(blocks);        // seit 3.3.6: das Uhrwerk
        TradeModels.register(blocks);
        BountyModels.register(blocks);
        BountyModels.registerItems(items);
        BorderModels.register(blocks);
        TourneyModels.register(blocks);
        CampModels.register(blocks);
        CampModels.registerItems(items);
        KitchenModels.register(blocks);       // seit 1.0 Beta 9: die große Küche
        KitchenModels.registerItems(items);
        GardenModels.register(blocks);   // seit 3.2.1: Statuen, Rosenbogen, Formschnitt
        MirrorModels.register(blocks);   // seit 3.2.2: die Spiegel und das Spiegelglas
        MirrorModels.registerItems(items);
        SecretModels.register(blocks);   // seit 3.2.3: Geheimgänge
        JailModels.register(blocks);     // seit 3.2.4: Kerker und Lösegeld
        JailModels.items(items);
        InnModels.register(blocks);      // seit 3.2.6: die Herberge
        InnModels.items(items);
        DungeonModels.register(blocks);  // seit 3.2.5: Dungeons
        DungeonModels.items(items);
        DungeonSpoilsModels.register(blocks);  // seit 3.2.5: die Beute der Dungeons
        DungeonSpoilsModels.items(items);
        AdventureModels.register(blocks);
        AdventureModels.registerItems(items);
        // Verhandeln (3.0.2): das Ehrenwort und die Urkunde des Gesandten
        items.generateFlatItem(io.github.sirschrolli.kingdomsatwar.registry.Envoys.PAROLE.get(), net.minecraft.client.data.models.model.ModelTemplates.FLAT_ITEM);
        items.generateFlatItem(io.github.sirschrolli.kingdomsatwar.registry.Envoys.CHARTER.get(),
                net.minecraft.client.data.models.model.ModelTemplates.FLAT_HANDHELD_ITEM);
        // Wünsche zu 1.1: das Leere verzauberte Buch, das Fassschloss
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Locks.BLANK_ENCHANTED_BOOK.get());
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Locks.BARREL_LOCK.get());
        // der Blutmondsplitter (2.4.0): plastisch außerhalb des Inventars
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Sky.BLOOD_MOON_SHARD.get());
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Sky.RAW_METEORIC_IRON.get());
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORIC_IRON_INGOT.get());
        // die Meteorarmbrust (1.0 Beta 11): gehalten wie die Armbrust von Minecraft
        crossbow(items, io.github.sirschrolli.kingdomsatwar.registry.Sky.METEOR_CROSSBOW.get());
        // die Rezeptkarte (1.0 Beta 11)
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.RECIPE_CARD.get());
        // die Wurfwaffen (2.5.0): in der Hand plastisch, gehalten wie Werkzeug (die Bola wie ein Gegenstand); der Wurfspeer lang
        // wie ein Speer, beim Ausholen über der Schulter
        for (var weapon : java.util.List.of(io.github.sirschrolli.kingdomsatwar.registry.Knights.THROWING_KNIFE,
                io.github.sirschrolli.kingdomsatwar.registry.Knights.THROWING_AXE, io.github.sirschrolli.kingdomsatwar.registry.Knights.BOLA)) {
            flat(items, weapon.get());
        }
        // die Rossharnische (2.5.1): gefärbt mit der Schabracke in der Farbe darüber
        for (var barding : io.github.sirschrolli.kingdomsatwar.registry.Knights.bardings()) {
            barding(items, barding.get());
        }
        // der berittene Kampf (2.5.2): die Ritterlanze in 3D, gefärbt mit Wimpel und Spirale; die Stechpuppe als Bild
        LanceModels.register(items);
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Knights.QUINTAIN.get());
        // die Leckereien der Dorffeste (2.4.3)
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Sky.MAY_PUNCH.get());
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Sky.STICK_BREAD.get());
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Sky.CANDY_APPLE.get());
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Sky.CANDIED_ALMONDS.get());

        // --- Gegenstände (flache 2D-Modelle) ---
        // Samen und Zwiebel bekommen ihr Modell schon über createCropBlock (Gegenstand der Feldfrucht).
        for (DeferredItem<?> item : java.util.List.of(
                ModItems.CARBON, ModItems.GEMSTONE, ModItems.KONTERIT, ModItems.AETHERIT, ModItems.DRACONIUM,
                ModItems.WYVERNIT, ModItems.STEEL_BLEND, ModItems.REINFORCED_HANDLE, ModItems.STEEL_INGOT,
                ModItems.DRAGON_FOOD, ModItems.TOMATO, ModItems.CABBAGE, ModItems.BARLEY, ModItems.BREAD_ROLL,
                ModItems.VEGETABLE_STEW, ModItems.MEAT_PIE, ModItems.APPLE_PIE)) {
            flat(items, item.get());
        }
        for (DeferredItem<Item> scale : ModItems.DRAGON_SCALES.values()) {
            flat(items, scale.get());
        }
        ModItems.RARE_DRAGON_SPAWN_EGGS.values().forEach(spawnEgg -> flat(items, spawnEgg.get()));
        for (DeferredItem<?> spawnEgg : ModItems.DRAGON_SPAWN_EGGS.values()) {
            flat(items, spawnEgg.get());
        }
        for (DeferredItem<?> spawnEgg : ModItems.MAGE_SPAWN_EGGS.values()) {
            flat(items, spawnEgg.get());
        }
        for (DeferredItem<?> spawnEgg : ModItems.SOLDIER_SPAWN_EGGS.values()) {
            flat(items, spawnEgg.get());
        }
        flat(items, ModItems.BANDIT_SPAWN_EGG.get());
        flat(items, ModItems.VILLAGER_SPAWN_EGG.get());
        flat(items, ModItems.GUILD_HERALD_SPAWN_EGG.get());
        flat(items, ModItems.DUNGEON_TRADER_SPAWN_EGG.get());
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Inns.TRAVELER_SPAWN_EGG.get());   // seit 3.2.12
        flat(items, ModItems.BANDIT_ARCHER_SPAWN_EGG.get());
        flat(items, ModItems.DRAGON_HORN.get());
        // Belagerungswaffen: Munition und Bausätze
        flat(items, ModItems.HEART_CRYSTAL.get());
        flat(items, ModItems.MANA_CRYSTAL.get());
        flat(items, ModItems.SIEGE_STONE.get());
        flat(items, ModItems.BALLISTA_BOLT.get());
        flat(items, ModItems.CATAPULT_KIT.get());
        flat(items, ModItems.TREBUCHET_KIT.get());
        flat(items, ModItems.BALLISTA_KIT.get());
        flat(items, ModItems.BATTERING_RAM_KIT.get());
        flat(items, ModItems.SIEGE_TOWER_KIT.get());
        flat(items, ModItems.WAGON_KIT.get());
        flat(items, ModItems.CANNON_KIT.get());
        // Kanonenkugel und Pulverfass: im Inventar ein Bild, sonst das Ding selbst (tools/wesen/kanone_bilder.py)
        solid(items, ModItems.CANNONBALL.get());
        solid(items, io.github.sirschrolli.kingdomsatwar.registry.Honour.MEDAL.get());
        // die Preise vom Dorffest (seit 2.0): in der Hand plastisch, der Kranz nur auf dem Kopf
        fair(items, io.github.sirschrolli.kingdomsatwar.registry.Fairground.HORSESHOE.get(), false);
        fair(items, io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.FEATHER.get(), false);
        fair(items, io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.SMOKE_BALL.get(), false);
        fair(items, io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.TRINKET.get().asItem(), false);
        fair(items, io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.BELL_STRING.get().asItem(), false);
        fair(items, io.github.sirschrolli.kingdomsatwar.registry.Fairground.GINGERBREAD_HEART.get(), false);
        fair(items, io.github.sirschrolli.kingdomsatwar.registry.Fairground.FLOWER_WREATH.get(), true);
        laurel(items, io.github.sirschrolli.kingdomsatwar.registry.ArenaGames.LAUREL.get());
        grown(items, io.github.sirschrolli.kingdomsatwar.registry.HangingGardens.CROWN.get(), true);
        grown(items, io.github.sirschrolli.kingdomsatwar.registry.HangingGardens.BOUQUET.get(), false);
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.Crowning.ROYAL_MANTLE.get());
        solid(items, ModItems.POWDER_KEG.get());
        // Bauplan: die eigenen Pläne (Dragon Architect) als Blaupause, die der Siedlung auf Pergament
        Identifier plainBlueprint = ModelTemplates.FLAT_ITEM.create(ModItems.BLUEPRINT.get(), TextureMapping.layer0(ModItems.BLUEPRINT.get()),
                items.modelOutput);
        Identifier customBlueprint = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(ModItems.BLUEPRINT.get(), "_custom"),
                TextureMapping.layer0(new Material(KingdomsAtWar.id("item/blueprint_custom"))), items.modelOutput);
        items.itemModelOutput.accept(ModItems.BLUEPRINT.get(), net.minecraft.client.data.models.model.ItemModelUtils.conditional(
                net.minecraft.client.data.models.model.ItemModelUtils.hasComponent(
                        io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents.CUSTOM_PLAN.get()),
                net.minecraft.client.data.models.model.ItemModelUtils.plainModel(customBlueprint),
                net.minecraft.client.data.models.model.ItemModelUtils.plainModel(plainBlueprint)));
        for (io.github.sirschrolli.kingdomsatwar.economy.Coin coin : io.github.sirschrolli.kingdomsatwar.economy.Coin.values()) {
            coinModel(items, coin.item(), coin.id() + "_coin");
        }

        // --- Werkzeuge, Waffen und Rüstungen (die Werkzeuge und Waffen seit 0.88 in 3D, siehe ToolsetModels) ---
        ToolsetModels.register(items);
        armor(items, ModItems.STEEL_HELMET.get(), ModItems.STEEL_CHESTPLATE.get(), ModItems.STEEL_LEGGINGS.get(),
                ModItems.STEEL_BOOTS.get());
        armor(items, ModItems.KONTERIT_HELMET.get(), ModItems.KONTERIT_CHESTPLATE.get(), ModItems.KONTERIT_LEGGINGS.get(),
                ModItems.KONTERIT_BOOTS.get());
        ModItems.DRAGON_SCALE_ARMOR.values().forEach(set ->
                armor(items, set.get(0).get(), set.get(1).get(), set.get(2).get(), set.get(3).get()));
        items.generateElytra(ModItems.WYVERNIT_GLIDER.get());
        flat(items, ModItems.GEMSTONE_CROWN.get());
        flat(items, ModItems.STEEL_DRAGON_ARMOR.get());
        for (DeferredItem<?> item : java.util.List.of(ModItems.CATTLE_SPAWN_EGG, ModItems.PIG_SPAWN_EGG, ModItems.SHEEP_SPAWN_EGG,
                ModItems.CHICKEN_SPAWN_EGG, ModItems.HORSE_SPAWN_EGG, ModItems.DONKEY_SPAWN_EGG, ModItems.MULE_SPAWN_EGG,
                ModItems.GOAT_SPAWN_EGG, ModItems.HARE_SPAWN_EGG, ModItems.WOLF_SPAWN_EGG, ModItems.FOX_SPAWN_EGG, ModItems.BEAR_SPAWN_EGG,
                ModItems.PANDA_SPAWN_EGG, ModItems.CAT_SPAWN_EGG, ModItems.WILDCAT_SPAWN_EGG, ModItems.PARROT_SPAWN_EGG,
                ModItems.BEE_SPAWN_EGG, ModItems.BAT_SPAWN_EGG, ModItems.ARMADILLO_SPAWN_EGG, ModItems.CAMEL_SPAWN_EGG,
                ModItems.LLAMA_SPAWN_EGG, ModItems.TRADER_LLAMA_SPAWN_EGG)) {
            flat(items, item.get());
        }
        io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities.eggs().values().forEach(egg -> flat(items, egg.get()));   // seit 2.0
        flat(items, io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities.URKRIECHER_SPAWN_EGG.get());
        io.github.sirschrolli.kingdomsatwar.registry.SpiderEntities.eggs().values().forEach(egg -> flat(items, egg.get()));    // seit 2.0
        for (DeferredItem<?> item : java.util.List.of(ModItems.ZOMBIE_SPAWN_EGG, ModItems.HUSK_SPAWN_EGG, ModItems.DROWNED_SPAWN_EGG,
                ModItems.ZOMBIE_VILLAGER_SPAWN_EGG, ModItems.SKELETON_SPAWN_EGG, ModItems.STRAY_SPAWN_EGG, ModItems.BOGGED_SPAWN_EGG,
                ModItems.PARCHED_SPAWN_EGG, ModItems.CREEPER_SPAWN_EGG, ModItems.SPIDER_SPAWN_EGG, ModItems.CAVE_SPIDER_SPAWN_EGG,
                ModItems.SLIME_SPAWN_EGG, ModItems.SULFUR_CUBE_SPAWN_EGG, ModItems.WITCH_SPAWN_EGG, ModItems.PHANTOM_SPAWN_EGG,
                ModItems.SILVERFISH_SPAWN_EGG, ModItems.ZOMBIE_HORSE_SPAWN_EGG, ModItems.SKELETON_HORSE_SPAWN_EGG,
                ModItems.CAMEL_HUSK_SPAWN_EGG, ModItems.PILLAGER_SPAWN_EGG, ModItems.VINDICATOR_SPAWN_EGG, ModItems.EVOKER_SPAWN_EGG,
                ModItems.ILLUSIONER_SPAWN_EGG, ModItems.VEX_SPAWN_EGG, ModItems.RAVAGER_SPAWN_EGG, ModItems.GUARDIAN_SPAWN_EGG,
                ModItems.ELDER_GUARDIAN_SPAWN_EGG, ModItems.BREEZE_SPAWN_EGG, ModItems.CREAKING_SPAWN_EGG, ModItems.WARDEN_SPAWN_EGG,
                ModItems.COD_SPAWN_EGG, ModItems.SALMON_SPAWN_EGG, ModItems.PUFFERFISH_SPAWN_EGG, ModItems.TROPICAL_FISH_SPAWN_EGG, ModItems.SQUID_SPAWN_EGG, ModItems.GLOW_SQUID_SPAWN_EGG, ModItems.DOLPHIN_SPAWN_EGG, ModItems.TURTLE_SPAWN_EGG, ModItems.AXOLOTL_SPAWN_EGG, ModItems.FROG_SPAWN_EGG, ModItems.TADPOLE_SPAWN_EGG, ModItems.NAUTILUS_SPAWN_EGG, ModItems.ZOMBIE_NAUTILUS_SPAWN_EGG,
                ModItems.IRON_GOLEM_SPAWN_EGG, ModItems.SNOW_GOLEM_SPAWN_EGG, ModItems.COPPER_GOLEM_SPAWN_EGG, ModItems.ALLAY_SPAWN_EGG,
                ModItems.SNIFFER_SPAWN_EGG, ModItems.HAPPY_GHAST_SPAWN_EGG, ModItems.WANDERING_TRADER_SPAWN_EGG, ModItems.PIGLIN_SPAWN_EGG,
                ModItems.PIGLIN_BRUTE_SPAWN_EGG, ModItems.ZOMBIFIED_PIGLIN_SPAWN_EGG, ModItems.HOGLIN_SPAWN_EGG, ModItems.ZOGLIN_SPAWN_EGG,
                ModItems.STRIDER_SPAWN_EGG, ModItems.GHAST_SPAWN_EGG, ModItems.BLAZE_SPAWN_EGG, ModItems.MAGMA_CUBE_SPAWN_EGG,
                ModItems.WITHER_SKELETON_SPAWN_EGG, ModItems.WITHER_SPAWN_EGG, ModItems.ENDERMAN_SPAWN_EGG, ModItems.ENDERMITE_SPAWN_EGG,
                ModItems.SHULKER_SPAWN_EGG)) {
            flat(items, item.get());
        }
        for (DeferredItem<?> item : java.util.List.of(ModItems.WILD_BOAR_SPAWN_EGG, ModItems.DEER_SPAWN_EGG, ModItems.GOOSE_SPAWN_EGG,
                ModItems.WILL_O_WISP_SPAWN_EGG, ModItems.CAVE_TROLL_SPAWN_EGG, ModItems.LINDWORM_SPAWN_EGG, ModItems.WEREWOLF_SPAWN_EGG, ModItems.VAMPIRE_SPAWN_EGG, ModItems.BLOOD_VIAL,
                ModItems.MIRE_SHAMBLER_SPAWN_EGG, ModItems.EMBER_WYRM_SPAWN_EGG, ModItems.ASH_WRAITH_SPAWN_EGG,
                ModItems.SOUL_HERON_SPAWN_EGG, ModItems.NIGHT_RAM_SPAWN_EGG, ModItems.RIFT_HOUND_SPAWN_EGG, ModItems.CHORUS_MAW_SPAWN_EGG, ModItems.VENISON,
                ModItems.COOKED_VENISON, ModItems.WISP_DUST, ModItems.GARLIC_BREAD, ModItems.ALE, ModItems.WINE, ModItems.MEAD)) {
            flat(items, item.get());
        }
        flat(items, ModItems.DRACONIUM_DRAGON_ARMOR.get());
        flat(items, ModItems.DRAGON_SADDLE.get());
        flat(items, ModItems.DRAGON_SADDLEBAGS.get());
        // Tiere der eigenen Biome (0.85)
        io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.spawnEggs().forEach(egg -> flat(items, egg.get()));
        // die Mini-Bosse der Hallen der Tiefe (1.15)
        io.github.sirschrolli.kingdomsatwar.registry.DeepLairs.spawnEggs().forEach(egg -> flat(items, egg.get()));
        io.github.sirschrolli.kingdomsatwar.registry.DungeonMonsters.spawnEggs().forEach(egg -> flat(items, egg.get()));
        io.github.sirschrolli.kingdomsatwar.registry.RealmLairs.spawnEggs().forEach(egg -> flat(items, egg.get()));
        io.github.sirschrolli.kingdomsatwar.registry.RealmEggs.all().values().forEach(egg -> flat(items, egg.get()));

        // --- Magie ---
        staffModel(items, ModItems.AETHERIT_STAFF.get());
        flat(items, ModItems.AETHER_CORE.get());
        ModItems.RUNES.values().forEach(rune -> flat(items, rune.get()));
        ModItems.SPELL_TABLETS.values().forEach(tablet -> flat(items, tablet.get()));

        // --- Aschelande ---
        blocks.createTrivialCube(ModBlocks.ASH_BLOCK.get());
        ashLayer(blocks, ModBlocks.ASH_LAYER.get(), ModBlocks.ASH_BLOCK.get());
        blocks.createTrivialBlock(ModBlocks.CINDER_SOIL.get(), TexturedModel.CUBE_BOTTOM_TOP);
        glowingCube(blocks, ModBlocks.GLOWING_VOLCANIC_ROCK.get());
        blocks.createAxisAlignedPillarBlock(ModBlocks.CHARRED_LOG.get(), TexturedModel.COLUMN);
        emberVent(blocks, ModBlocks.EMBER_VENT.get());

        // --- Drachennester: Nestkern (verborgen, mit glimmendem Siegel) und Drachenkompass ---
        glowingCube(blocks, ModBlocks.DRAGON_LAIR_CORE.get());
        glowingCube(blocks, ModBlocks.SHADOW_THRONE_CORE.get());
        dragonCompass(items, ModItems.DRAGON_COMPASS.get());
        waystoneCompass(items, ModItems.WAYSTONE_COMPASS.get());

        // --- Siegelkreis, Siegelsplitter und Chronik ---
        SealModels.register(blocks, items);

        // --- Schattenwelt ---
        ShadowModels.register(blocks, items);
        VoidModels.register(blocks, items);
        WeaverModels.register(blocks, items);
        AbyssModels.register(blocks, items);
        MineralModels.register(blocks, items);
        EndModels.register(blocks, items);
        SeaModels.register(blocks, items);
        FaeModels.register(blocks, items);
        ForgeModels.register(blocks, items);
        FlameModels.register(blocks, items);
        PhaseModels.register(blocks, items);
        EchoModels.register(blocks, items);
        CathedralModels.register(blocks, items);
        CastleModels.register(blocks, items);   // seit 1.8: Rabenbanner, Morgenstern, Spawn-Ei des Raubritters
        ArenaModels.register(blocks, items);    // seit 1.9: Arenasiegel, Netz, Sturmdreizack, Wurfnetz, Spawn-Ei Ventors
        SerpentModels.register(blocks, items);  // seit 1.10: Schlangenaltar, Schlangenzahn, Quetzalfeder, Spawn-Ei Quetzaras
        StarModels.register(blocks, items);
        MystikModels.register(blocks, items);
        AnniModels.register(blocks, items);
        CreatorModels.register(blocks, items);
        IridiaModels.register(items);          // die Beute des Schmetterlings-Bosses (seit 2.0)
        CreatorWareModels.register(items);     // die Beute Schrollis, gezeichnet von CreatorWareRenderer
        BossSpears.register(blocks, items);     // die Speere der großen Gegner (seit 1.0 Beta 17 neu gebaut)
        // --- Angeln: die Fische (ihre Bilder liegen unter item/fish), Filet und Köder ---
        for (var fish : io.github.sirschrolli.kingdomsatwar.registry.FishingItems.fishes()) {
            Identifier model = ModelTemplates.FLAT_ITEM.create(fish.get(), TextureMapping.layer0(
                    new Material(KingdomsAtWar.id("item/fish/" + fish.get().species().id()))), items.modelOutput);
            items.itemModelOutput.accept(fish.get(), net.minecraft.client.data.models.model.ItemModelUtils.plainModel(model));
        }
        for (var item : io.github.sirschrolli.kingdomsatwar.registry.FishingItems.flatItems()) {
            flat(items, item.get());
        }
        // die Angeln (0.87): im Inventar ruhend mit Schnur und Haken, ausgeworfen gebogen – seit 0.90 in der Hand in 3D
        RodModels.register(items);
        // der Fischbeutel (0.81): im Inventar das Bild, in der Hand prall und plastisch
        relief(items, io.github.sirschrolli.kingdomsatwar.registry.FishingItems.FISH_BAG.get());
        MonsterGearModels.register(items);
        ArmoryModels.register(items);
        HeroWeaponModels.register(items);
        // --- Totems und Äpfel der Macht (0.80): im Inventar das Bild, sonst das plastische Modell ---
        for (var totem : io.github.sirschrolli.kingdomsatwar.registry.RelicItems.totems()) {
            relief(items, totem.get());
        }
        for (var apple : io.github.sirschrolli.kingdomsatwar.registry.RelicItems.apples()) {
            relief(items, apple.get());
        }

        // --- Frostkessel ---
        Block frostCrystal = ModBlocks.FROST_CRYSTAL.get();
        Identifier crystalModel = ModelTemplates.CUBE_ALL.create(frostCrystal,
                TextureMapping.cube(TextureMapping.getBlockTexture(frostCrystal).withForceTranslucent(true)), blocks.modelOutput);
        blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(frostCrystal, BlockModelGenerators.plainVariant(crystalModel)));
        blocks.createTrivialCube(ModBlocks.GLACIER_ICE.get());
        blocks.createTrivialBlock(ModBlocks.FROZEN_SOIL.get(), TexturedModel.CUBE_BOTTOM_TOP);
        blocks.createCrossBlockWithDefaultItem(ModBlocks.ICICLE.get(), BlockModelGenerators.PlantType.NOT_TINTED);

        // --- Uralter Hain ---
        blocks.woodProvider(ModBlocks.ANCIENT_LOG.get()).logWithHorizontal(ModBlocks.ANCIENT_LOG.get());
        blocks.createTrivialBlock(ModBlocks.ANCIENT_LEAVES.get(), TexturedModel.LEAVES);
        blocks.createTrivialCube(ModBlocks.GLOWING_MOSS.get());
        blocks.createCrossBlockWithDefaultItem(ModBlocks.GLOWCAP.get(), BlockModelGenerators.PlantType.NOT_TINTED);
        blocks.createCrossBlockWithDefaultItem(ModBlocks.BRAMBLE.get(), BlockModelGenerators.PlantType.NOT_TINTED);
        blocks.createTrivialBlock(ModBlocks.GNARLED_ROOTS.get(), TexturedModel.COLUMN);

        // --- Zerklüftete Weiten ---
        Block amber = ModBlocks.AMBER_CRYSTAL.get();
        Identifier amberModel = ModelTemplates.CUBE_ALL.create(amber,
                TextureMapping.cube(TextureMapping.getBlockTexture(amber).withForceTranslucent(true)), blocks.modelOutput);
        blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(amber, BlockModelGenerators.plainVariant(amberModel)));
        blocks.createCrossBlockWithDefaultItem(ModBlocks.AMBER_CLUSTER.get(), BlockModelGenerators.PlantType.NOT_TINTED);
        blocks.createTrivialCube(ModBlocks.RUBBLE.get());
        blocks.createTrivialCube(ModBlocks.RIFT_STONE.get());

        // --- Sturmklippen ---
        blocks.createTrivialCube(ModBlocks.CHARGED_STORMSTONE.get());
        blocks.woodProvider(ModBlocks.FULGURITE.get()).logWithHorizontal(ModBlocks.FULGURITE.get());
        blocks.createCrossBlockWithDefaultItem(ModBlocks.STORM_CRYSTAL.get(), BlockModelGenerators.PlantType.NOT_TINTED);

        // --- Abgrundgrotte ---
        blocks.createTrivialCube(ModBlocks.ABYSSAL_SAND.get());
        blocks.createCrossBlockWithDefaultItem(ModBlocks.GLOW_CORAL.get(), BlockModelGenerators.PlantType.NOT_TINTED);
        blocks.createTrivialCube(ModBlocks.NACRE_BLOCK.get());
        blocks.createTrivialCube(ModBlocks.GOLD_LEAF_BLOCK.get());

        // --- Eigene Oberwelt-Biome ---
        blocks.createTrivialCube(ModBlocks.PEAT.get());
        blocks.createDoublePlantWithDefaultItem(ModBlocks.REEDS.get(), BlockModelGenerators.PlantType.NOT_TINTED);
    }

    /**
     * Eine Pflanze mit Stufen (je Stufe ein Feldfrucht- oder Kreuzmodell aus {@code <name>_stage<n>}) – wie createCropBlock und
     * createCrossBlock von Minecraft, aber ohne das Gegenstandsmodell (Frucht und Samen bekommen ihres über flat()).
     */
    static void stages(BlockModelGenerators blocks, Block block, net.minecraft.world.level.block.state.properties.Property<Integer> property, boolean cross,
            int... stages) {
        if (property.getPossibleValues().size() != stages.length) {
            throw new IllegalArgumentException("Stufen fehlen für " + block);
        }
        java.util.Map<Integer, Identifier> models = new java.util.HashMap<>();
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(property).generate(value ->
                BlockModelGenerators.plainVariant(models.computeIfAbsent(stages[value], stage -> cross
                        ? blocks.createSuffixedVariant(block, "_stage" + stage, ModelTemplates.CROSS, TextureMapping::cross)
                        : blocks.createSuffixedVariant(block, "_stage" + stage, ModelTemplates.CROP, TextureMapping::crop))))));
    }

    /** Reis: zwei Stufen unter Wasser (Feldfrucht-Modell), zwei, die aus dem Wasser ragen (doppelt hoch, mit eigenem oberen Bild). */
    private void rice(BlockModelGenerators blocks) {
        Block rice = io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RICE_PLANT.get();
        Identifier[] models = new Identifier[4];
        for (int stage = 0; stage < 4; stage++) {
            Material bottom = TextureMapping.getBlockTexture(rice, "_stage" + stage);
            models[stage] = stage < 2 ? ModelTemplates.CROP.createWithSuffix(rice, "_stage" + stage, TextureMapping.crop(bottom), blocks.modelOutput)
                    : DecorModels.tallCrop().createWithSuffix(rice, "_stage" + stage, new TextureMapping().put(TextureSlot.CROP, bottom)
                            .put(DecorModels.CROP_TOP, TextureMapping.getBlockTexture(rice, "_stage" + stage + "_top")).put(TextureSlot.PARTICLE, bottom),
                            blocks.modelOutput);
        }
        int[] stages = {0, 0, 1, 1, 2, 2, 2, 3};
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(rice).with(PropertyDispatch.initial(CropBlock.AGE)
                .generate(age -> BlockModelGenerators.plainVariant(models[stages[age]]))));
    }

    /** Ascheschicht: sieben flache Modelle (2 bis 14 Pixel hoch), acht Lagen sind ein voller Aschenblock. */
    /**
     * Die frische Asche (3.7.1): ein Belag, ein Pixel hoch wie ein Teppich, in jedem Alter gleich – ein Hauch mit Lücken (das Gras darunter
     * scheint durch), zufällig gedreht, damit sich das Muster nicht wiederholt. Kein Gegenstand (sie gibt Vulkanasche).
     */
    static void freshAsh(BlockModelGenerators blocks) {
        Block block = io.github.sirschrolli.kingdomsatwar.registry.Volcanic.FRESH_ASH.get();
        Identifier model = ModelTemplates.CARPET.create(block, TextureMapping.wool(block), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block,
                BlockModelGenerators.createRotatedVariants(BlockModelGenerators.plainModel(model))));
    }

    /**
     * Der Waldbrand (3.7.4): Das Waldfeuer trägt die Flammen von Minecraft (dieselben Modelle wie das Feuer: am Boden, an den Seiten, wo
     * etwas brennt, und an der Decke unter brennendem Laub). Der Brandboden: oben verkohlt und voller Asche, an den Seiten Erde mit einer
     * schwarzen Kruste, unten Erde; zufällig gedreht wie Gras.
     */
    static void wildfire(BlockModelGenerators blocks) {
        Block fire = io.github.sirschrolli.kingdomsatwar.registry.Wildfire.WILDFIRE.get();
        MultiVariant floor = BlockModelGenerators.variants(fireModel("floor0"), fireModel("floor1"));
        MultiVariant side = BlockModelGenerators.variants(fireModel("side0"), fireModel("side1"), fireModel("side_alt0"), fireModel("side_alt1"));
        MultiVariant top = BlockModelGenerators.variants(fireModel("up0"), fireModel("up1"), fireModel("up_alt0"), fireModel("up_alt1"));
        var noSides = BlockModelGenerators.condition()
                .term(io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock.NORTH, false)
                .term(io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock.EAST, false)
                .term(io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock.SOUTH, false)
                .term(io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock.WEST, false)
                .term(io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock.UP, false);
        blocks.blockStateOutput.accept(MultiPartGenerator.multiPart(fire)
                .with(noSides, floor)
                .with(BlockModelGenerators.or(BlockModelGenerators.condition()
                        .term(io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock.NORTH, true), noSides), side)
                .with(BlockModelGenerators.or(BlockModelGenerators.condition()
                        .term(io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock.EAST, true), noSides), side.with(BlockModelGenerators.Y_ROT_90))
                .with(BlockModelGenerators.or(BlockModelGenerators.condition()
                        .term(io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock.SOUTH, true), noSides), side.with(BlockModelGenerators.Y_ROT_180))
                .with(BlockModelGenerators.or(BlockModelGenerators.condition()
                        .term(io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock.WEST, true), noSides), side.with(BlockModelGenerators.Y_ROT_270))
                .with(BlockModelGenerators.condition().term(io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock.UP, true), top));
        Block soil = io.github.sirschrolli.kingdomsatwar.registry.Wildfire.BURNT_SOIL.get();
        Identifier model = ModelTemplates.CUBE_BOTTOM_TOP.create(soil, new TextureMapping()
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(soil, "_top"))
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(soil, "_side"))
                .put(TextureSlot.BOTTOM, vanilla("dirt")), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(soil,
                BlockModelGenerators.createRotatedVariants(BlockModelGenerators.plainModel(model))));
    }

    /** Ein Flammenmodell von Minecraft (dasselbe, das auch gewöhnliches Feuer trägt). */
    private static net.minecraft.client.renderer.block.dispatch.Variant fireModel(String name) {
        return BlockModelGenerators.plainModel(Identifier.withDefaultNamespace("block/fire_" + name));
    }

    static void ashLayer(BlockModelGenerators blocks, Block layer, Block full) {
        Material texture = TextureMapping.getBlockTexture(full);
        TextureMapping textures = new TextureMapping().put(TextureSlot.TEXTURE, texture).put(TextureSlot.PARTICLE, texture);
        Identifier[] models = new Identifier[8];
        for (int layers = 1; layers < 8; layers++) {
            models[layers] = layerTemplate(layers * 2).createWithSuffix(layer, "_height" + layers * 2, textures, blocks.modelOutput);
        }
        Identifier fullModel = ModelLocationUtils.getModelLocation(full);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(layer).with(
                PropertyDispatch.initial(net.minecraft.world.level.block.state.properties.BlockStateProperties.LAYERS)
                        .generate(layers -> BlockModelGenerators.plainVariant(layers < 8 ? models[layers] : fullModel))));
        blocks.registerSimpleItemModel(layer, models[1]);
    }

    private static ModelTemplate layerTemplate(int height) {
        return ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.withDefaultNamespace(height == 2 ? "block/thin_block" : "block/block"))
                .requiredTextureSlot(TextureSlot.TEXTURE)
                .requiredTextureSlot(TextureSlot.PARTICLE)
                .element(element -> element.from(0, 0, 0).to(16, height, 16)
                        .allFaces((direction, face) -> {
                            switch (direction) {
                                case UP -> face.uvs(0, 0, 16, 16);
                                case DOWN -> face.uvs(0, 0, 16, 16).cullface(net.minecraft.core.Direction.DOWN);
                                default -> face.uvs(0, 16 - height, 16, 16).cullface(direction);
                            }
                            face.texture(TextureSlot.TEXTURE);
                        }))
                .build();
    }

    /** Glutspalte: Vulkangestein mit Schlot oben; der Schlot leuchtet von selbst. */
    private static void emberVent(BlockModelGenerators blocks, Block vent) {
        ModelTemplate template = ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(TextureSlot.SIDE)
                .requiredTextureSlot(TextureSlot.TOP)
                .requiredTextureSlot(TextureSlot.BOTTOM)
                .requiredTextureSlot(GLOW)
                .requiredTextureSlot(TextureSlot.PARTICLE)
                .element(element -> element.from(0, 0, 0).to(16, 16, 16)
                        .allFaces((direction, face) -> face.uvs(0, 0, 16, 16).cullface(direction)
                                .texture(switch (direction) {
                                    case UP -> TextureSlot.TOP;
                                    case DOWN -> TextureSlot.BOTTOM;
                                    default -> TextureSlot.SIDE;
                                })))
                .element(element -> element.from(0, 0, 0).to(16, 16, 16).lightEmission(15).ambientOcclusion(false)
                        .face(net.minecraft.core.Direction.UP, face -> face.uvs(0, 0, 16, 16).texture(GLOW)
                                .cullface(net.minecraft.core.Direction.UP)))
                .build();
        TextureMapping textures = new TextureMapping()
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(vent))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(vent, "_top"))
                .put(TextureSlot.BOTTOM, TextureMapping.getBlockTexture(ModBlocks.VOLCANIC_ROCK.base().get()))
                .put(GLOW, TextureMapping.getBlockTexture(vent, "_top_glow"))
                .put(TextureSlot.PARTICLE, TextureMapping.getBlockTexture(vent));
        Identifier model = template.create(vent, textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(vent, BlockModelGenerators.plainVariant(model)));
    }

    /**
     * Drachenkompass: 32 Nadelstellungen wie beim Vanilla-Kompass (die Nadel dreht das Spiel über den
     * {@code lodestone_tracker}); darüber der Edelstein, getönt in der Farbe des gesuchten Drachen.
     */
    private static void dragonCompass(ItemModelGenerators items, Item compass) {
        java.util.List<net.minecraft.client.renderer.item.RangeSelectItemModel.Entry> entries = new java.util.ArrayList<>();
        net.minecraft.client.renderer.item.ItemModel.Unbaked up = compassFrame(items, compass, 16);
        entries.add(net.minecraft.client.data.models.model.ItemModelUtils.override(up, 0.0F));
        for (int i = 1; i < 32; i++) {
            entries.add(net.minecraft.client.data.models.model.ItemModelUtils.override(
                    compassFrame(items, compass, net.minecraft.util.Mth.positiveModulo(i - 16, 32)), i - 0.5F));
        }
        entries.add(net.minecraft.client.data.models.model.ItemModelUtils.override(up, 31.5F));
        items.itemModelOutput.accept(compass, net.minecraft.client.data.models.model.ItemModelUtils.rangeSelect(
                new net.minecraft.client.renderer.item.properties.numeric.CompassAngle(true,
                        net.minecraft.client.renderer.item.properties.numeric.CompassAngleState.CompassTarget.LODESTONE),
                32.0F, entries));
    }

    /**
     * Wegkompass (seit 1.12): 32 Nadelstellungen wie beim Kompass von Minecraft. Mit einem gewählten Wegstein (dann trägt er
     * einen {@code lodestone_tracker}) zeigt die Nadel dorthin, sonst nach Norden (seit 1.1; vorher zum Spawn).
     */
    private static void waystoneCompass(ItemModelGenerators items, Item compass) {
        java.util.List<net.minecraft.client.renderer.item.ItemModel.Unbaked> frames = new java.util.ArrayList<>();
        for (int i = 0; i < 32; i++) {
            frames.add(waystoneFrame(items, compass, i));
        }
        items.itemModelOutput.accept(compass, net.minecraft.client.data.models.model.ItemModelUtils.conditional(
                new net.minecraft.client.renderer.item.properties.conditional.HasComponent(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER,
                        false),
                waystoneNeedle(frames, new net.minecraft.client.renderer.item.properties.numeric.CompassAngle(true,
                        net.minecraft.client.renderer.item.properties.numeric.CompassAngleState.CompassTarget.LODESTONE)),
                waystoneNeedle(frames, new io.github.sirschrolli.kingdomsatwar.client.waystone.NorthAngle(true))));
    }

    private static net.minecraft.client.renderer.item.ItemModel.Unbaked waystoneNeedle(
            java.util.List<net.minecraft.client.renderer.item.ItemModel.Unbaked> frames,
            net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty needle) {
        java.util.List<net.minecraft.client.renderer.item.RangeSelectItemModel.Entry> entries = new java.util.ArrayList<>();
        entries.add(net.minecraft.client.data.models.model.ItemModelUtils.override(frames.get(16), 0.0F));
        for (int i = 1; i < 32; i++) {
            entries.add(net.minecraft.client.data.models.model.ItemModelUtils.override(frames.get(net.minecraft.util.Mth.positiveModulo(i - 16, 32)),
                    i - 0.5F));
        }
        entries.add(net.minecraft.client.data.models.model.ItemModelUtils.override(frames.get(16), 31.5F));
        return net.minecraft.client.data.models.model.ItemModelUtils.rangeSelect(needle, 32.0F, entries);
    }

    private static net.minecraft.client.renderer.item.ItemModel.Unbaked waystoneFrame(ItemModelGenerators items, Item compass, int index) {
        String suffix = String.format(java.util.Locale.ROOT, "_%02d", index);
        Identifier model = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(compass, suffix),
                TextureMapping.layer0(new Material(KingdomsAtWar.id("item/waystone_compass" + suffix))), items.modelOutput);
        return net.minecraft.client.data.models.model.ItemModelUtils.plainModel(model);
    }

    private static net.minecraft.client.renderer.item.ItemModel.Unbaked compassFrame(ItemModelGenerators items, Item compass, int index) {
        String suffix = String.format(java.util.Locale.ROOT, "_%02d", index);
        Identifier model = ModelTemplates.TWO_LAYERED_ITEM.create(ModelLocationUtils.getModelLocation(compass, suffix),
                TextureMapping.layered(new Material(KingdomsAtWar.id("item/dragon_compass" + suffix)),
                        new Material(KingdomsAtWar.id("item/dragon_compass_gem"))),
                items.modelOutput);
        return net.minecraft.client.data.models.model.ItemModelUtils.tintedModel(model,
                net.minecraft.client.data.models.model.ItemModelUtils.constantTint(-1),
                new net.minecraft.client.color.item.CustomModelDataSource(0, 0xF2CC5A));
    }

    /** In der Hand gehalten (wie ein Werkzeug), zwei Ebenen. */
    private static final ModelTemplate HANDHELD_TWO_LAYERS = new ModelTemplate(Optional.of(Identifier.withDefaultNamespace("item/handheld")),
            Optional.empty(), TextureSlot.LAYER0, TextureSlot.LAYER1);

    /**
     * Aetherit-Stab: ein Modell je Rang der Meisterschaft (custom_model_data, Zahl 0), der Kristall getönt in der Farbe
     * des gewählten Zaubers (custom_model_data, Farbe 0) – siehe {@code StaffMastery#syncLook}.
     */
    private static void staffModel(ItemModelGenerators items, Item staff) {
        String[] ranks = {"apprentice", "adept", "mage", "magister", "archmage", "aetherlord"};
        // in fremder Hand (seit 1.0 Beta 12): ruhend aufrecht wie ein Wanderstab, beim Ausholen hoch über dem Kopf erhoben
        net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder rest =
                net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder.of(HANDHELD_TWO_LAYERS);
        MonsterGearModels.Held.AETHERIT_STAFF.apply(rest);
        net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder casting =
                net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder.of(HANDHELD_TWO_LAYERS);
        MonsterGearModels.Held.AETHERIT_STAFF_CASTING.apply(casting);
        ModelTemplate restTemplate = rest.build();
        ModelTemplate castingTemplate = casting.build();
        java.util.List<net.minecraft.client.renderer.item.RangeSelectItemModel.Entry> entries = new java.util.ArrayList<>();
        net.minecraft.client.renderer.item.ItemModel.Unbaked first = null;
        for (int i = 0; i < ranks.length; i++) {
            TextureMapping layers = TextureMapping.layered(new Material(KingdomsAtWar.id("item/aetherit_staff_" + ranks[i])),
                    new Material(KingdomsAtWar.id("item/aetherit_staff_" + ranks[i] + "_crystal")));
            Identifier model = restTemplate.create(ModelLocationUtils.getModelLocation(staff, "_" + ranks[i]), layers, items.modelOutput);
            Identifier raised = castingTemplate.create(ModelLocationUtils.getModelLocation(staff, "_" + ranks[i] + "_casting"), layers,
                    items.modelOutput);
            net.minecraft.client.renderer.item.ItemModel.Unbaked tinted = net.minecraft.client.data.models.model.ItemModelUtils.conditional(
                    net.minecraft.client.data.models.model.ItemModelUtils.isUsingItem(), aetherTint(raised), aetherTint(model));
            if (first == null) {
                first = tinted;
            }
            entries.add(net.minecraft.client.data.models.model.ItemModelUtils.override(tinted, i - 0.5f));
        }
        items.itemModelOutput.accept(staff, net.minecraft.client.data.models.model.ItemModelUtils.rangeSelect(
                new net.minecraft.client.renderer.item.properties.numeric.CustomModelDataProperty(0), first, entries));
    }

    /** Der Kristall des Aetherit-Stabs in der Farbe des gewählten Zaubers (custom_model_data, Farbe 0). */
    private static net.minecraft.client.renderer.item.ItemModel.Unbaked aetherTint(Identifier model) {
        return net.minecraft.client.data.models.model.ItemModelUtils.tintedModel(model,
                net.minecraft.client.data.models.model.ItemModelUtils.constantTint(-1),
                new net.minecraft.client.color.item.CustomModelDataSource(0, io.github.sirschrolli.kingdomsatwar.magic.Spell.AETHER_COLOR));
    }

    /** Münze: immer dieselbe einzelne Münze, egal wie viele im Stapel liegen (die Zahl steht ja daneben). */
    private static void coinModel(ItemModelGenerators items, Item coin, String name) {
        if (ReliefNames.NAMES.contains(name) && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(coin).getPath().equals(name)) {
            relief(items, coin);
            return;
        }
        Identifier model = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(coin),
                TextureMapping.layer0(new Material(KingdomsAtWar.id("item/" + name))), items.modelOutput);
        items.itemModelOutput.accept(coin, net.minecraft.client.data.models.model.ItemModelUtils.plainModel(model));
    }

    /** Herz- und Manakristalle in den Höhlen (auf einem Brocken Tuffstein, die Spitzen aus durchsichtigen Dreiecken). */
    private static void crystals(BlockModelGenerators blocks) {
        Material rock = vanilla("tuff");
        Block heart = ModBlocks.HEART_CRYSTAL_FORMATION.get();
        Material heartGem = new Material(KingdomsAtWar.id("block/heart_crystal"));
        facing(blocks, heart, CrystalModels.heart().create(heart, new TextureMapping().put(CrystalModels.CRYSTAL, heartGem)
                .put(CrystalModels.TIP, new Material(KingdomsAtWar.id("block/heart_crystal_tip")))
                .put(CrystalModels.ROCK, rock).put(TextureSlot.PARTICLE, heartGem), blocks.modelOutput));
        Block mana = ModBlocks.MANA_CRYSTAL_FORMATION.get();
        Material manaGem = new Material(KingdomsAtWar.id("block/mana_crystal"));
        facing(blocks, mana, CrystalModels.mana().create(mana, new TextureMapping().put(CrystalModels.CRYSTAL, manaGem)
                .put(CrystalModels.TIP, new Material(KingdomsAtWar.id("block/mana_crystal_tip")))
                .put(CrystalModels.ROCK, rock).put(TextureSlot.PARTICLE, manaGem), blocks.modelOutput));
    }

    /** Stuhl, Bank, Tisch und Thron. */
    private static void furniture(BlockModelGenerators blocks) {
        // (Stuhl, Bank und Tisch sind seit 2.0 fein geformt: models/block/kitchen, gebaut von tools/kueche/teile.py)
        for (Block seat : java.util.List.<Block>of(ModBlocks.OAK_CHAIR.get(), ModBlocks.OAK_BENCH.get())) {
            Identifier model = kitchenModel(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(seat).getPath());
            facing(blocks, seat, model);
            blocks.registerSimpleItemModel(seat, model);
        }

        // Tisch: Platte immer, Zarge nur an freien Kanten, Beine nur an Ecken ohne Nachbartisch; darüber die Decke in ihrer Farbe
        Block table = ModBlocks.OAK_TABLE.get();
        MultiPartGenerator parts = MultiPartGenerator.multiPart(table).with(BlockModelGenerators.plainVariant(kitchenModel("oak_table_top")));
        tableSides(parts, BlockModelGenerators.plainVariant(kitchenModel("oak_table_edge")), null);
        tableCorners(parts, BlockModelGenerators.plainVariant(kitchenModel("oak_table_leg")), null);
        for (io.github.sirschrolli.kingdomsatwar.block.TableCloth cloth : io.github.sirschrolli.kingdomsatwar.block.TableCloth.values()) {
            if (cloth != io.github.sirschrolli.kingdomsatwar.block.TableCloth.NONE) {
                parts = parts.with(BlockModelGenerators.condition().term(TableBlock.CLOTH, cloth),
                        BlockModelGenerators.plainVariant(kitchenModel("table_cloth_top_" + cloth.getSerializedName())));
                tableSides(parts, BlockModelGenerators.plainVariant(kitchenModel("table_cloth_side_" + cloth.getSerializedName())), cloth);
                tableCorners(parts, BlockModelGenerators.plainVariant(kitchenModel("table_cloth_corner_" + cloth.getSerializedName())), cloth);
            }
        }
        blocks.blockStateOutput.accept(parts);
        blocks.registerSimpleItemModel(table, kitchenModel("oak_table"));

        Material darkOak = vanilla("dark_oak_planks");
        TextureMapping royal = new TextureMapping().put(DecorModels.WOOD, darkOak).put(DecorModels.CLOTH, vanilla("red_wool"))
                .put(DecorModels.GOLD, vanilla("gold_block")).put(TextureSlot.PARTICLE, darkOak);
        Block throne = ModBlocks.THRONE.get();
        facing(blocks, throne, DecorModels.throne().create(throne, royal, blocks.modelOutput));
        // der Sarg (2.0, Vampir-Modus)
        VampireModels.register(blocks);
    }

    static Identifier kitchenModel(String name) {
        return KingdomsAtWar.id("block/kitchen/" + name);
    }

    /** Ein Teil des Tisches an jeder Kante ohne Nachbartisch (das Modell liegt an der Nordkante). */
    private static void tableSides(MultiPartGenerator parts, MultiVariant north, io.github.sirschrolli.kingdomsatwar.block.@org.jspecify.annotations.Nullable TableCloth cloth) {
        parts.with(tableTerm(cloth).term(TableBlock.NORTH, false), north);
        parts.with(tableTerm(cloth).term(TableBlock.EAST, false), north.with(BlockModelGenerators.Y_ROT_90));
        parts.with(tableTerm(cloth).term(TableBlock.SOUTH, false), north.with(BlockModelGenerators.Y_ROT_180));
        parts.with(tableTerm(cloth).term(TableBlock.WEST, false), north.with(BlockModelGenerators.Y_ROT_270));
    }

    /** Ein Teil des Tisches an jeder Ecke, an der zwei freie Kanten zusammenstoßen (das Modell liegt an der Nordwestecke). */
    private static void tableCorners(MultiPartGenerator parts, MultiVariant northWest, io.github.sirschrolli.kingdomsatwar.block.@org.jspecify.annotations.Nullable TableCloth cloth) {
        parts.with(tableTerm(cloth).term(TableBlock.NORTH, false).term(TableBlock.WEST, false), northWest);
        parts.with(tableTerm(cloth).term(TableBlock.NORTH, false).term(TableBlock.EAST, false), northWest.with(BlockModelGenerators.Y_ROT_90));
        parts.with(tableTerm(cloth).term(TableBlock.SOUTH, false).term(TableBlock.EAST, false), northWest.with(BlockModelGenerators.Y_ROT_180));
        parts.with(tableTerm(cloth).term(TableBlock.SOUTH, false).term(TableBlock.WEST, false), northWest.with(BlockModelGenerators.Y_ROT_270));
    }

    private static net.minecraft.client.data.models.blockstates.ConditionBuilder tableTerm(io.github.sirschrolli.kingdomsatwar.block.@org.jspecify.annotations.Nullable TableCloth cloth) {
        return cloth == null ? BlockModelGenerators.condition() : BlockModelGenerators.condition().term(TableBlock.CLOTH, cloth);
    }

    /** Block, der sich nach der Blickrichtung beim Setzen dreht (Modell mit Blick nach Norden). */
    private static void facing(BlockModelGenerators blocks, Block block, Identifier model) {
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
    }

    private static Material vanilla(String texture) {
        return new Material(Identifier.withDefaultNamespace("block/" + texture));
    }

    /** Rüstungsteile mit Rüstungsbesatz (Trims) aus dem Schmiedetisch. */
    static void armor(ItemModelGenerators items, Item helmet, Item chestplate, Item leggings, Item boots) {
        for (Item piece : java.util.List.of(helmet, chestplate, leggings, boots)) {
            ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(piece), TextureMapping.layer0(piece), items.modelOutput);
        }
        items.generateDynamicTrimmableArmorSet(helmet, chestplate, leggings, boots, null);
    }

    static void glowingCube(BlockModelGenerators blocks, Block block) {
        Identifier model = glowingCubeModel(blocks, block);
        blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, BlockModelGenerators.plainVariant(model)));
    }

    /** Modell eines Würfels mit Leuchtebene für eine Stufe des Blocks: Texturen {@code <name><suffix>} und {@code <name><suffix>_glow}. */
    static Identifier glowingCubeModel(BlockModelGenerators blocks, Block block, String suffix) {
        Material all = TextureMapping.getBlockTexture(block, suffix);
        TextureMapping mapping = new TextureMapping().put(TextureSlot.ALL, all).put(TextureSlot.PARTICLE, all)
                .put(GLOW, TextureMapping.getBlockTexture(block, suffix + "_glow"));
        return CUBE_GLOW.createWithSuffix(block, suffix, mapping, blocks.modelOutput);
    }

    /** Nur das Modell eines Würfels mit Leuchtebene ({@code <name>_glow}), ohne Blockzustand. */
    static Identifier glowingCubeModel(BlockModelGenerators blocks, Block block) {
        TextureMapping mapping = TextureMapping.cube(block).copySlot(TextureSlot.ALL, TextureSlot.PARTICLE)
                .put(GLOW, TextureMapping.getBlockTexture(block, "_glow"));
        return CUBE_GLOW.create(block, mapping, blocks.modelOutput);
    }

    /**
     * Eine Speise (2.0): im Inventar ihr feines Bild (32 × 32), sonst ihr 3D-Modell {@code item/kitchen/<name>} (von {@code tools/kueche}); von großen Platten
     * zeigt es, wie viele Stücke schon fehlen ({@code <name>_eaten_<n>}). Rohe Zutaten zeigen am Boden nur ihr Bild – nach der Ernte liegt davon viel herum.
     */
    static void served(ItemModelGenerators items, Item item, io.github.sirschrolli.kingdomsatwar.kitchen.Served served) {
        net.minecraft.client.renderer.item.ItemModel.Unbaked flat = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(
                items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        String path = "item/kitchen/" + served.id().getPath();
        net.minecraft.client.renderer.item.ItemModel.Unbaked dish = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(KingdomsAtWar.id(path));
        if (served.shared()) {
            java.util.List<net.minecraft.client.renderer.item.RangeSelectItemModel.Entry> eaten = new java.util.ArrayList<>();
            for (int i = 1; i < served.pieces(); i++) {
                eaten.add(net.minecraft.client.data.models.model.ItemModelUtils.override(
                        net.minecraft.client.data.models.model.ItemModelUtils.plainModel(KingdomsAtWar.id(path + "_eaten_" + i)), i));
            }
            dish = net.minecraft.client.data.models.model.ItemModelUtils.rangeSelect(new io.github.sirschrolli.kingdomsatwar.client.kitchen.EatenShare(), 1.0f, dish,
                    eaten.toArray(new net.minecraft.client.renderer.item.RangeSelectItemModel.Entry[0]));
        }
        java.util.List<net.minecraft.world.item.ItemDisplayContext> pictures = served.hold() == io.github.sirschrolli.kingdomsatwar.kitchen.Served.Hold.FRUIT
                ? java.util.List.of(net.minecraft.world.item.ItemDisplayContext.GUI, net.minecraft.world.item.ItemDisplayContext.GROUND)
                : java.util.List.of(net.minecraft.world.item.ItemDisplayContext.GUI);
        items.itemModelOutput.accept(item, net.minecraft.client.data.models.model.ItemModelUtils.select(
                new net.minecraft.client.renderer.item.properties.select.DisplayContext(), dish,
                net.minecraft.client.data.models.model.ItemModelUtils.when(pictures, flat)));
    }

    /** Ein Preis vom Dorffest: das fertige 3D-Modell {@code item/fair/<name>} überall außer im Inventar – oder ({@code worn}) nur auf dem Kopf. */
    private static void fair(ItemModelGenerators items, Item item, boolean worn) {
        var flat = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        var model = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(
                KingdomsAtWar.id("item/fair/" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath()));
        var when = java.util.List.of(worn ? net.minecraft.world.item.ItemDisplayContext.HEAD : net.minecraft.world.item.ItemDisplayContext.GUI);
        items.itemModelOutput.accept(item, net.minecraft.client.data.models.model.ItemModelUtils.select(new net.minecraft.client.renderer.item.properties.select.DisplayContext(),
                worn ? flat : model, net.minecraft.client.data.models.model.ItemModelUtils.when(when, worn ? model : flat)));
    }

    /** Der Siegerkranz der Arena: im Inventar das gezeichnete Bild, auf dem Kopf liegend, sonst stehend. */
    private static void laurel(ItemModelGenerators items, Item item) {
        var flat = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        var head = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(KingdomsAtWar.id("item/fair/arena_laurel_kopf"));
        var hand = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(KingdomsAtWar.id("item/fair/arena_laurel"));
        items.itemModelOutput.accept(item, net.minecraft.client.data.models.model.ItemModelUtils.select(new net.minecraft.client.renderer.item.properties.select.DisplayContext(), hand,
                net.minecraft.client.data.models.model.ItemModelUtils.when(java.util.List.of(net.minecraft.world.item.ItemDisplayContext.GUI), flat),
                net.minecraft.client.data.models.model.ItemModelUtils.when(java.util.List.of(net.minecraft.world.item.ItemDisplayContext.HEAD), head)));
    }

    /** Strauß und Krone aus den Hängenden Gärten: im Inventar das gezeichnete Bild, sonst räumlich; die Krone liegt auf dem Kopf ({@code worn}) noch einmal anders. */
    private static void grown(ItemModelGenerators items, Item item, boolean worn) {
        var flat = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        String name = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
        var hand = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(KingdomsAtWar.id("item/gardens/" + name));
        var head = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(KingdomsAtWar.id("item/gardens/" + name + (worn ? "_kopf" : "")));
        items.itemModelOutput.accept(item, net.minecraft.client.data.models.model.ItemModelUtils.select(new net.minecraft.client.renderer.item.properties.select.DisplayContext(), hand,
                net.minecraft.client.data.models.model.ItemModelUtils.when(java.util.List.of(net.minecraft.world.item.ItemDisplayContext.GUI), flat),
                net.minecraft.client.data.models.model.ItemModelUtils.when(java.util.List.of(net.minecraft.world.item.ItemDisplayContext.HEAD), head)));
    }

    /** Im Inventar das gezeichnete Bild, überall sonst das fertige 3D-Modell {@code item/siege/<name>}. */
    private static void solid(ItemModelGenerators items, Item item) {
        var flat = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        var model = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(
                KingdomsAtWar.id("item/siege/" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath()));
        items.itemModelOutput.accept(item, net.minecraft.client.data.models.model.ItemModelUtils.select(new net.minecraft.client.renderer.item.properties.select.DisplayContext(), model,
                net.minecraft.client.data.models.model.ItemModelUtils.when(java.util.List.of(net.minecraft.world.item.ItemDisplayContext.GUI), flat)));
    }

    static void flat(ItemModelGenerators items, Item item) {
        io.github.sirschrolli.kingdomsatwar.kitchen.Served served = io.github.sirschrolli.kingdomsatwar.kitchen.Served.of(item);
        if (served != null) {
            served(items, item, served);
            return;
        }
        // seit 0.88: was man in die Hand nimmt (Barren, Steine, Schuppen, Essen …), ist außerhalb des Inventars plastisch
        if (ReliefNames.NAMES.contains(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath())) {
            relief(items, item);
            return;
        }
        items.generateFlatItem(item, ModelTemplates.FLAT_ITEM);
    }

    /**
     * Eine Armbrust (seit 1.0 Beta 11 die Meteorarmbrust): wie die Armbrust von Minecraft ruhend, drei Stufen gespannt, mit Bolzen
     * oder mit Rakete geladen – jede Stufe im Inventar als Bild ({@code item/<name><stufe>}), sonst plastisch
     * ({@code item/relief/<name><stufe>}, mit der Haltung der Armbrust von Minecraft).
     */
    static void crossbow(ItemModelGenerators items, Item item) {
        java.util.function.Function<String, net.minecraft.client.renderer.item.ItemModel.Unbaked> state = suffix -> {
            var flat = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(items.createFlatItemModel(item, suffix, ModelTemplates.CROSSBOW));
            Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            var relief = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(
                    Identifier.fromNamespaceAndPath(id.getNamespace(), "item/relief/" + id.getPath() + suffix));
            return net.minecraft.client.data.models.model.ItemModelUtils.select(new net.minecraft.client.renderer.item.properties.select.DisplayContext(),
                    relief, net.minecraft.client.data.models.model.ItemModelUtils.when(java.util.List.of(net.minecraft.world.item.ItemDisplayContext.GUI), flat));
        };
        var standby = state.apply("");
        var pulling0 = state.apply("_pulling_0");
        var pulling1 = state.apply("_pulling_1");
        var pulling2 = state.apply("_pulling_2");
        var arrow = state.apply("_arrow");
        var rocket = state.apply("_firework");
        // die Stufen beim Spannen: wie bei der Armbrust von Minecraft, nur im Takt dieser Armbrust (die länger spannt – „Pull“ misst
        // an der gewöhnlichen Zeit und läuft hier über 1 hinaus)
        float slower = item instanceof io.github.sirschrolli.kingdomsatwar.item.sky.MeteorCrossbowItem
                ? io.github.sirschrolli.kingdomsatwar.item.sky.MeteorCrossbowItem.SLOWER : 1.0f;
        items.itemModelOutput.accept(item, net.minecraft.client.data.models.model.ItemModelUtils.select(
                new net.minecraft.client.renderer.item.properties.select.Charge(),
                net.minecraft.client.data.models.model.ItemModelUtils.conditional(net.minecraft.client.data.models.model.ItemModelUtils.isUsingItem(),
                        net.minecraft.client.data.models.model.ItemModelUtils.rangeSelect(new net.minecraft.client.renderer.item.properties.numeric.CrossbowPull(),
                                pulling0, net.minecraft.client.data.models.model.ItemModelUtils.override(pulling1, 0.58f * slower),
                                net.minecraft.client.data.models.model.ItemModelUtils.override(pulling2, 1.0f * slower)),
                        standby),
                net.minecraft.client.data.models.model.ItemModelUtils.when(net.minecraft.world.item.CrossbowItem.ChargeType.ARROW, arrow),
                net.minecraft.client.data.models.model.ItemModelUtils.when(net.minecraft.world.item.CrossbowItem.ChargeType.ROCKET, rocket)));
    }

    /**
     * Im Inventar das flache Bild, überall sonst (Hand, Boden, Rahmen, Regal) das plastische Modell
     * {@code item/relief/<name>}, das {@code tools/relief_models.py} aus demselben Bild baut.
     */
    static void relief(ItemModelGenerators items, Item item) {
        net.minecraft.client.renderer.item.ItemModel.Unbaked flat = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(
                items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
        net.minecraft.client.renderer.item.ItemModel.Unbaked relief = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(
                Identifier.fromNamespaceAndPath(id.getNamespace(), "item/relief/" + id.getPath()));
        items.itemModelOutput.accept(item, net.minecraft.client.data.models.model.ItemModelUtils.select(
                new net.minecraft.client.renderer.item.properties.select.DisplayContext(), relief,
                net.minecraft.client.data.models.model.ItemModelUtils.when(java.util.List.of(net.minecraft.world.item.ItemDisplayContext.GUI), flat)));
    }

    /**
     * Ein Rossharnisch (2.5.1): das Bild des Harnischs; ist er gefärbt, liegt darüber eine zweite Ebene – die Schabracke – in der
     * Farbe des Färbens.
     */
    static void barding(ItemModelGenerators items, Item item) {
        Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
        net.minecraft.client.renderer.item.ItemModel.Unbaked plain = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(
                items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        Identifier dyedModel = ModelTemplates.TWO_LAYERED_ITEM.create(ModelLocationUtils.getModelLocation(item, "_caparison"),
                TextureMapping.layered(new Material(KingdomsAtWar.id("item/" + id.getPath())), new Material(KingdomsAtWar.id("item/barding_caparison"))),
                items.modelOutput);
        net.minecraft.client.renderer.item.ItemModel.Unbaked dyed = net.minecraft.client.data.models.model.ItemModelUtils.tintedModel(dyedModel,
                net.minecraft.client.data.models.model.ItemModelUtils.constantTint(-1), new net.minecraft.client.color.item.Dye(0xFFFFFF));
        items.itemModelOutput.accept(item, net.minecraft.client.data.models.model.ItemModelUtils.conditional(
                net.minecraft.client.data.models.model.ItemModelUtils.hasComponent(net.minecraft.core.component.DataComponents.DYED_COLOR), dyed, plain));
    }

    /** Im Inventar das flache Bild, überall sonst (Hand, Boden, Rahmen, Regal) das 3D-Modell {@code item/<model>}. */
    static void model3d(ItemModelGenerators items, Item item, String model) {
        net.minecraft.client.renderer.item.ItemModel.Unbaked flat = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(
                items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        net.minecraft.client.renderer.item.ItemModel.Unbaked solid = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(
                KingdomsAtWar.id("item/" + model));
        items.itemModelOutput.accept(item, net.minecraft.client.data.models.model.ItemModelUtils.select(
                new net.minecraft.client.renderer.item.properties.select.DisplayContext(), solid,
                net.minecraft.client.data.models.model.ItemModelUtils.when(java.util.List.of(net.minecraft.world.item.ItemDisplayContext.GUI), flat)));
    }

    static void ore(BlockModelGenerators blocks, DeferredBlock<? extends Block> ore, Block baseRock, String material) {
        ore(blocks, ore, TextureMapping.getBlockTexture(baseRock), material);
    }

    /** Erz aus Gestein mit eigener Textur ({@code base}) und durchsichtigem Einschluss {@code <material>_ore_overlay}. */
    static void ore(BlockModelGenerators blocks, DeferredBlock<? extends Block> ore, Material base, String material) {
        TextureMapping mapping = new TextureMapping()
                .put(BASE, base)
                .put(OVERLAY, new Material(KingdomsAtWar.id("block/" + material + "_ore_overlay")))
                .put(TextureSlot.PARTICLE, base);
        ModelTemplate template = ORE_OVERLAY;
        if (GLOWING_ORES.contains(material)) {
            mapping.put(GLOW, new Material(KingdomsAtWar.id("block/" + material + "_ore_glow")));
            template = ORE_OVERLAY_GLOW;
        }
        Identifier model = template.create(ore.get(), mapping, blocks.modelOutput);
        blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(ore.get(), BlockModelGenerators.plainVariant(model)));
    }
}
