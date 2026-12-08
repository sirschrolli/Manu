package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import java.util.function.Function;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Dungeonbeute (seit 3.2.5): die verschlossene Schatztruhe (Holz mit Eisenbändern, vorn ein goldenes Vorhängeschloss), der
 * Sockel der Trophäen (polierter Schwarzstein mit Goldband – den kleinen Endgegner darauf zeichnet der DungeonTrophyRenderer), die drei
 * Schätze (Goldkelch mit Wein, Juwelenkrone mit Samtfutter, Schatulle mit halb offenem Deckel). Die Waffen und Kleinode sind im
 * Inventar Bilder und in der Hand plastisch (tools/relief_models.py), der Frostspeer wie der Wurfspeer.
 */
final class DungeonSpoilsModels {
    private DungeonSpoilsModels() {}

    private static final TextureSlot SIDE = TextureSlot.create("side");
    private static final TextureSlot TOP = TextureSlot.create("top");
    private static final TextureSlot FRONT = TextureSlot.create("front");
    private static final TextureSlot LOCK = TextureSlot.create("lock");
    private static final TextureSlot STONE = TextureSlot.create("stone");
    private static final TextureSlot GOLD = TextureSlot.create("gold");
    private static final TextureSlot WINE = TextureSlot.create("wine");
    private static final TextureSlot GEM = TextureSlot.create("gem");
    private static final TextureSlot VELVET = TextureSlot.create("velvet");
    private static final TextureSlot WOOD = TextureSlot.create("wood");
    private static final TextureSlot GEMS = TextureSlot.create("gems");

    static void register(BlockModelGenerators blocks) {
        lockedChest(blocks);
        trophies(blocks);
        chalice(blocks);
        crown(blocks);
        casket(blocks);
    }

    static void items(ItemModelGenerators items) {
        ModModelProvider.flat(items, DungeonSpoils.CRYPT_BLADE.get());
        ModModelProvider.flat(items, DungeonSpoils.TIDE_ANCHOR.get());
        ModModelProvider.spear(items, DungeonSpoils.FROST_SPEAR.get(), "frost_spear");
        ModModelProvider.armor(items, DungeonSpoils.WARDEN_HELMET.get(), DungeonSpoils.WARDEN_CHESTPLATE.get(), DungeonSpoils.WARDEN_LEGGINGS.get(),
                DungeonSpoils.WARDEN_BOOTS.get());
        ModModelProvider.flat(items, DungeonSpoils.RETURN_SCROLL.get());
        ModModelProvider.flat(items, DungeonSpoils.VAULT_KEY.get());
        ModModelProvider.flat(items, DungeonSpoils.SOUL_CHIME.get());
        for (var trophy : DungeonSpoils.trophies()) {
            ModModelProvider.flat(items, trophy.get().asItem());
        }
        for (var treasure : DungeonSpoils.treasures()) {
            ModModelProvider.flat(items, treasure.get().asItem());
        }
        // seit 3.2.7: die Waffen der Dungeonarten (Sichel, Hammer und Dolch gehalten wie Schwerter, der Bogen wie der von Minecraft)
        ModModelProvider.flat(items, DungeonSpoils.GRAVE_SICKLE.get());
        ModModelProvider.flat(items, DungeonSpoils.EMBER_HAMMER.get());
        ModModelProvider.flat(items, DungeonSpoils.TIDE_DAGGER.get());
        // seit 3.3.3: der Chepesch des Sandgrabs (gehalten wie ein Schwert)
        ModModelProvider.flat(items, DungeonSpoils.KHOPESH.get());
        // seit 3.3.4: der Giftzahn des Spinnennests (ein Dolch, gehalten wie ein Schwert)
        ModModelProvider.flat(items, DungeonSpoils.VENOM_FANG.get());
        // seit 3.3.5: die Sporenkeule der Pilzhöhle (gehalten wie ein Schwert)
        ModModelProvider.flat(items, DungeonSpoils.SPORE_CLUB.get());
        // seit 3.3.6: der Aufziehschlüssel des Uhrwerks (gehalten wie ein Schwert)
        ModModelProvider.flat(items, DungeonSpoils.WIND_KEY.get());
        rimeBow(items, DungeonSpoils.RIME_BOW.get());
        depthCompass(items, DungeonSpoils.DEPTH_COMPASS.get());
        // seit 3.2.8: Manuels Würfel
        ModModelProvider.flat(items, DungeonSpoils.MASTER_DIE.get());
    }

    /** Der Raureifbogen: im Inventar das Bild, sonst plastisch; ruhend und drei Stufen gespannt (wie der Sternenbogen). */
    private static void rimeBow(ItemModelGenerators items, net.minecraft.world.item.Item bow) {
        var standby = bowState(items, bow, "");
        var pulling0 = bowState(items, bow, "_pulling_0");
        var pulling1 = bowState(items, bow, "_pulling_1");
        var pulling2 = bowState(items, bow, "_pulling_2");
        items.itemModelOutput.accept(bow, net.minecraft.client.data.models.model.ItemModelUtils.conditional(
                net.minecraft.client.data.models.model.ItemModelUtils.isUsingItem(),
                net.minecraft.client.data.models.model.ItemModelUtils.rangeSelect(
                        new net.minecraft.client.renderer.item.properties.numeric.UseDuration(false), 0.05f, pulling0,
                        net.minecraft.client.data.models.model.ItemModelUtils.override(pulling1, 0.65f),
                        net.minecraft.client.data.models.model.ItemModelUtils.override(pulling2, 0.9f)),
                standby));
    }

    private static net.minecraft.client.renderer.item.ItemModel.Unbaked bowState(ItemModelGenerators items, net.minecraft.world.item.Item bow,
            String suffix) {
        var flat = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(items.createFlatItemModel(bow, suffix,
                net.minecraft.client.data.models.model.ModelTemplates.BOW));
        var relief = net.minecraft.client.data.models.model.ItemModelUtils.plainModel(KingdomsAtWar.id("item/relief/rime_bow" + suffix));
        return net.minecraft.client.data.models.model.ItemModelUtils.select(new net.minecraft.client.renderer.item.properties.select.DisplayContext(),
                relief, net.minecraft.client.data.models.model.ItemModelUtils.when(java.util.List.of(net.minecraft.world.item.ItemDisplayContext.GUI), flat));
    }

    /**
     * Der Kompass der Tiefe: 32 Nadelstellungen wie beim Kompass von Minecraft. Die Nadel zeigt zum Ziel am Gegenstand
     * ({@code lodestone_tracker}, im Dungeon gesetzt); ohne Ziel dreht sie sich ziellos.
     */
    private static void depthCompass(ItemModelGenerators items, net.minecraft.world.item.Item compass) {
        java.util.List<net.minecraft.client.renderer.item.RangeSelectItemModel.Entry> entries = new java.util.ArrayList<>();
        java.util.function.IntFunction<net.minecraft.client.renderer.item.ItemModel.Unbaked> frame = index -> {
            String suffix = String.format(java.util.Locale.ROOT, "_%02d", index);
            Identifier model = net.minecraft.client.data.models.model.ModelTemplates.FLAT_ITEM.create(
                    net.minecraft.client.data.models.model.ModelLocationUtils.getModelLocation(compass, suffix),
                    TextureMapping.layer0(tex("item/depth_compass" + suffix)), items.modelOutput);
            return net.minecraft.client.data.models.model.ItemModelUtils.plainModel(model);
        };
        var up = frame.apply(16);
        entries.add(net.minecraft.client.data.models.model.ItemModelUtils.override(up, 0.0f));
        for (int i = 1; i < 32; i++) {
            entries.add(net.minecraft.client.data.models.model.ItemModelUtils.override(frame.apply(net.minecraft.util.Mth.positiveModulo(i - 16, 32)),
                    i - 0.5f));
        }
        entries.add(net.minecraft.client.data.models.model.ItemModelUtils.override(up, 31.5f));
        items.itemModelOutput.accept(compass, net.minecraft.client.data.models.model.ItemModelUtils.rangeSelect(
                new net.minecraft.client.renderer.item.properties.numeric.CompassAngle(true,
                        net.minecraft.client.renderer.item.properties.numeric.CompassAngleState.CompassTarget.LODESTONE),
                32.0f, entries));
    }

    private static Material tex(String path) {
        return new Material(KingdomsAtWar.id(path));
    }

    private static Material vanilla(String path) {
        return new Material(Identifier.withDefaultNamespace(path));
    }

    /** Ein Quader mit einer Textur je Seite (je nach Seite aus {@code texture}). */
    private static void box(ExtendedModelTemplateBuilder b, float x1, float y1, float z1, float x2, float y2, float z2,
            Function<Direction, TextureSlot> texture) {
        b.element(e -> BreweryModels.box(e, x1, y1, z1, x2, y2, z2, texture));
    }

    // =====================================================================================
    // Die verschlossene Schatztruhe
    // =====================================================================================

    private static void lockedChest(BlockModelGenerators blocks) {
        Block block = DungeonSpoils.LOCKED_CHEST.get();
        ExtendedModelTemplateBuilder b = BreweryModels.builder(SIDE, TOP, FRONT, LOCK);
        Function<Direction, TextureSlot> faces = d -> d == Direction.NORTH ? FRONT : d.getAxis() == Direction.Axis.Y ? TOP : SIDE;
        box(b, 1, 0, 1, 15, 10, 15, faces);
        box(b, 1, 10, 1, 15, 14, 15, faces);
        // das Vorhängeschloss vorn, über der Fuge von Truhe und Deckel
        box(b, 6, 5, 0, 10, 10, 1, BreweryModels.all(LOCK));
        box(b, 7, 10, 0.25f, 9, 12, 0.75f, BreweryModels.all(LOCK));
        ModelTemplate template = b.build();
        TextureMapping mapping = new TextureMapping()
                .put(SIDE, tex("block/dungeon_locked_chest_side"))
                .put(TOP, tex("block/dungeon_locked_chest_top"))
                .put(FRONT, tex("block/dungeon_locked_chest_front"))
                .put(LOCK, tex("block/dungeon_locked_chest_lock"))
                .put(TextureSlot.PARTICLE, tex("block/dungeon_locked_chest_side"));
        Identifier model = template.create(block, mapping, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleItemModel(block, model);
    }

    // =====================================================================================
    // Der Sockel der Trophäen
    // =====================================================================================

    private static void trophies(BlockModelGenerators blocks) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(STONE, GOLD);
        box(b, 1, 0, 1, 15, 2, 15, BreweryModels.all(STONE));
        box(b, 2, 2, 2, 14, 3, 14, BreweryModels.all(GOLD));
        box(b, 2, 3, 2, 14, 5, 14, BreweryModels.all(STONE));
        ModelTemplate template = b.build();
        TextureMapping mapping = new TextureMapping()
                .put(STONE, vanilla("block/polished_blackstone"))
                .put(GOLD, vanilla("block/gold_block"))
                .put(TextureSlot.PARTICLE, vanilla("block/polished_blackstone"));
        Identifier model = template.create(KingdomsAtWar.id("block/dungeon_trophy"), mapping, blocks.modelOutput);
        for (var trophy : DungeonSpoils.trophies()) {
            blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(trophy.get(), BlockModelGenerators.plainVariant(model)));
        }
    }

    // =====================================================================================
    // Die Schätze
    // =====================================================================================

    /** Der Goldkelch: Fuß, Schaft mit Knauf, die Schale (offen), darin dunkler Wein. */
    private static void chalice(BlockModelGenerators blocks) {
        Block block = DungeonSpoils.GOLDEN_CHALICE.get();
        ExtendedModelTemplateBuilder b = BreweryModels.builder(GOLD, WINE);
        box(b, 5, 0, 5, 11, 1, 11, BreweryModels.all(GOLD));
        box(b, 7, 1, 7, 9, 5, 9, BreweryModels.all(GOLD));
        box(b, 6.5f, 2.5f, 6.5f, 9.5f, 3.5f, 9.5f, BreweryModels.all(GOLD));
        box(b, 6, 5, 6, 10, 6, 10, BreweryModels.all(GOLD));
        // die Schale: vier Wände, innen der Wein
        box(b, 5, 6, 5, 11, 10, 6, BreweryModels.all(GOLD));
        box(b, 5, 6, 10, 11, 10, 11, BreweryModels.all(GOLD));
        box(b, 5, 6, 6, 6, 10, 10, BreweryModels.all(GOLD));
        box(b, 10, 6, 6, 11, 10, 10, BreweryModels.all(GOLD));
        box(b, 6, 6, 6, 10, 8.5f, 10, BreweryModels.all(WINE));
        treasure(blocks, block, b, new TextureMapping().put(GOLD, tex("block/golden_chalice")).put(WINE, tex("block/golden_chalice_wine"))
                .put(TextureSlot.PARTICLE, tex("block/golden_chalice")));
    }

    /** Die Juwelenkrone: ein Reif aus Gold mit Edelsteinen, Zacken mit Steinen obenauf, innen rotes Samtfutter. */
    private static void crown(BlockModelGenerators blocks) {
        Block block = DungeonSpoils.JEWELED_CROWN.get();
        ExtendedModelTemplateBuilder b = BreweryModels.builder(GOLD, GEM, VELVET);
        box(b, 3, 0, 3, 13, 4, 4, BreweryModels.all(GOLD));
        box(b, 3, 0, 12, 13, 4, 13, BreweryModels.all(GOLD));
        box(b, 3, 0, 4, 4, 4, 12, BreweryModels.all(GOLD));
        box(b, 12, 0, 4, 13, 4, 12, BreweryModels.all(GOLD));
        box(b, 4, 0, 4, 12, 2.5f, 12, BreweryModels.all(VELVET));
        // die Zacken: an den Ecken und in der Mitte jeder Seite, auf jeder ein Stein
        float[][] prongs = {{3, 3}, {12, 3}, {3, 12}, {12, 12}, {7.5f, 3}, {7.5f, 12}, {3, 7.5f}, {12, 7.5f}};
        for (float[] p : prongs) {
            float h = p[0] == 7.5f || p[1] == 7.5f ? 7.0f : 6.0f;
            box(b, p[0], 4, p[1], p[0] + 1, h, p[1] + 1, BreweryModels.all(GOLD));
            box(b, p[0] - 0.25f, h, p[1] - 0.25f, p[0] + 1.25f, h + 1.5f, p[1] + 1.25f, BreweryModels.all(GEM));
        }
        treasure(blocks, block, b, new TextureMapping().put(GOLD, tex("block/jeweled_crown")).put(GEM, tex("block/jeweled_crown_gem"))
                .put(VELVET, tex("block/jeweled_crown_velvet")).put(TextureSlot.PARTICLE, tex("block/jeweled_crown")));
    }

    /** Die Edelsteinschatulle: dunkles Holz mit Goldbeschlägen, der Deckel einen Spalt offen, darin funkeln Edelsteine. */
    private static void casket(BlockModelGenerators blocks) {
        Block block = DungeonSpoils.GEM_CASKET.get();
        ExtendedModelTemplateBuilder b = BreweryModels.builder(WOOD, TOP, GEMS);
        Function<Direction, TextureSlot> wood = d -> d.getAxis() == Direction.Axis.Y ? TOP : WOOD;
        box(b, 3, 0, 4, 13, 5, 12, wood);
        box(b, 3.5f, 5, 4.5f, 12.5f, 5.75f, 11.5f, BreweryModels.all(GEMS));
        // der Deckel, hinten angeschlagen und vorn angehoben
        b.element(e -> BreweryModels.box(e, 3, 5, 4, 13, 7, 12, wood)
                .rotation(r -> r.origin(8, 5, 12).singleAxis(Direction.Axis.X, 22.5f)));
        treasure(blocks, block, b, new TextureMapping().put(WOOD, tex("block/gem_casket")).put(TOP, tex("block/gem_casket_top"))
                .put(GEMS, tex("block/gem_casket_gems")).put(TextureSlot.PARTICLE, tex("block/gem_casket")));
    }

    private static void treasure(BlockModelGenerators blocks, Block block, ExtendedModelTemplateBuilder b, TextureMapping mapping) {
        Identifier model = b.build().create(block, mapping, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
    }
}
