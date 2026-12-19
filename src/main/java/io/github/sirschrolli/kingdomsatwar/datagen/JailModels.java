package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Jails;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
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
 * Modelle des Kerkers (seit 3.2.4), mit der Vorderseite nach Norden gebaut und über den Blockzustand gedreht.
 *
 * <ul>
 *   <li>Das Pult des Kerkermeisters: ein Schreibtisch aus dunkler Eiche (Platte, Zarge, vier Beine), darauf das aufgeschlagene
 *   Kerkerbuch in braunem Leder, hinten rechts ein Tintenfass mit Feder, vorn an der Zarge der Schlüsselbund.</li>
 *   <li>Die Pritsche: ein niedriges Gestell aus Fichtenbrettern auf vier Füßen, darauf Stroh und hinten ein Strohwulst.</li>
 *   <li>Die Fesseln: flach wie jeder Gegenstand.</li>
 * </ul>
 */
final class JailModels {
    static final TextureSlot WOOD = TextureSlot.create("wood");
    static final TextureSlot LEG = TextureSlot.create("leg");
    static final TextureSlot PAGE = TextureSlot.create("page");
    static final TextureSlot COVER = TextureSlot.create("cover");
    static final TextureSlot INK = TextureSlot.create("ink");
    static final TextureSlot QUILL = TextureSlot.create("quill");
    static final TextureSlot IRON = TextureSlot.create("iron");
    static final TextureSlot STRAW = TextureSlot.create("straw");
    static final TextureSlot STRAW_SIDE = TextureSlot.create("straw_side");

    private JailModels() {}

    static void register(BlockModelGenerators blocks) {
        ledger(blocks);
        bunk(blocks);
    }

    static void items(ItemModelGenerators items) {
        items.generateFlatItem(Jails.SHACKLES.get(), ModelTemplates.FLAT_ITEM);
    }

    // =====================================================================================
    // Das Pult des Kerkermeisters
    // =====================================================================================

    static ModelTemplate ledgerModel() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(WOOD, LEG, PAGE, COVER, INK, QUILL, IRON);
        // Platte und Zarge
        b.element(e -> box(e, 0, 12, 0, 16, 14, 16, all(WOOD)));
        b.element(e -> box(e, 1.5f, 9, 1.5f, 14.5f, 12, 14.5f, all(WOOD)));
        // vier Beine
        for (float[] leg : new float[][] {{1, 1}, {13, 1}, {1, 13}, {13, 13}}) {
            b.element(e -> box(e, leg[0], 0, leg[1], leg[0] + 2, 12, leg[1] + 2, all(LEG)));
        }
        // das Buch: Einband, darauf zwei Seiten (in der Mitte der Falz)
        b.element(e -> box(e, 2, 14, 3, 14, 14.5f, 13, all(COVER)));
        b.element(e -> box(e, 2.5f, 14.5f, 3.5f, 7.9f, 15.25f, 12.5f, all(PAGE)));
        b.element(e -> box(e, 8.1f, 14.5f, 3.5f, 13.5f, 15.25f, 12.5f, all(PAGE)));
        // Tintenfass und Feder, hinten rechts
        b.element(e -> box(e, 12.5f, 14, 13.2f, 14.5f, 15.5f, 15.2f, all(INK)));
        b.element(e -> box(e, 13.3f, 15.5f, 14.0f, 13.7f, 18.5f, 14.4f, all(QUILL)));
        // der Schlüsselbund vorn an der Zarge: ein Haken, ein Ring, zwei Bärte
        b.element(e -> box(e, 7.5f, 10.5f, 1.0f, 8.5f, 11.5f, 1.5f, all(IRON)));
        b.element(e -> box(e, 6.5f, 8.5f, 1.0f, 9.5f, 10.5f, 1.25f, all(IRON)));
        b.element(e -> box(e, 6.0f, 6.5f, 1.0f, 7.0f, 8.5f, 1.25f, all(IRON)));
        b.element(e -> box(e, 9.0f, 7.0f, 1.0f, 10.0f, 8.5f, 1.25f, all(IRON)));
        return b.build();
    }

    private static void ledger(BlockModelGenerators blocks) {
        Block block = Jails.JAIL_LEDGER.get();
        TextureMapping textures = new TextureMapping().put(WOOD, vanilla("dark_oak_planks")).put(LEG, vanilla("stripped_dark_oak_log"))
                .put(PAGE, own("jail_ledger_page")).put(COVER, own("jail_ledger_cover")).put(INK, vanilla("obsidian"))
                .put(QUILL, vanilla("white_wool")).put(IRON, own("secret_iron")).put(TextureSlot.PARTICLE, vanilla("dark_oak_planks"));
        Identifier model = ledgerModel().create(block, textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleItemModel(block, model);
    }

    // =====================================================================================
    // Die Pritsche
    // =====================================================================================

    static ModelTemplate bunkModel() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(WOOD, STRAW, STRAW_SIDE);
        for (float[] leg : new float[][] {{0, 0}, {14, 0}, {0, 14}, {14, 14}}) {
            b.element(e -> box(e, leg[0], 0, leg[1], leg[0] + 2, 4, leg[1] + 2, all(WOOD)));
        }
        b.element(e -> box(e, 0, 4, 0, 16, 6, 16, all(WOOD)));
        b.element(e -> box(e, 1, 6, 1, 15, 8.5f, 15, d -> d == Direction.UP ? STRAW : STRAW_SIDE));
        // hinten ein Wulst aus Stroh als Kissen
        b.element(e -> box(e, 2, 8.5f, 11, 14, 10, 14.5f, d -> d == Direction.UP || d == Direction.DOWN ? STRAW : STRAW_SIDE));
        return b.build();
    }

    private static void bunk(BlockModelGenerators blocks) {
        Block block = Jails.PRISON_BUNK.get();
        TextureMapping textures = new TextureMapping().put(WOOD, vanilla("spruce_planks")).put(STRAW, vanilla("hay_block_top"))
                .put(STRAW_SIDE, vanilla("hay_block_side")).put(TextureSlot.PARTICLE, vanilla("hay_block_side"));
        Identifier model = bunkModel().create(block, textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleItemModel(block, model);
    }

    private static Material own(String name) {
        return new Material(KingdomsAtWar.id("block/" + name));
    }

    private static Material vanilla(String name) {
        return new Material(Identifier.withDefaultNamespace("block/" + name));
    }
}
