package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallBlock;
import java.util.function.Consumer;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.client.model.generators.template.ElementBuilder;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle des Handels (2.3): der Marktstand – unten die Theke aus Fichte mit gestreiftem Tuch und Eichenplatte, dahinter Kiste,
 * Sack und Fass; vier Pfosten tragen oben die schräge, gestreifte Markise mit gebogtem Saum. Markise und Tuch gibt es in den
 * sechzehn Farben; Blick nach Norden, gedreht über den Blockzustand. Das Bild im Inventar zeigt den ganzen Stand.
 */
final class TradeModels {
    static final TextureSlot POST = TextureSlot.create("post");
    static final TextureSlot PLANKS = TextureSlot.create("planks");
    static final TextureSlot TOP = TextureSlot.create("top");
    static final TextureSlot CRATE = TextureSlot.create("crate");
    static final TextureSlot SACK = TextureSlot.create("sack");
    static final TextureSlot BARREL = TextureSlot.create("barrel");
    static final TextureSlot BARREL_TOP = TextureSlot.create("barrel_top");
    static final TextureSlot AWNING = TextureSlot.create("awning");
    static final TextureSlot VALANCE = TextureSlot.create("valance");

    /** Die Neigung der Markise (Grad) und ihr Drehpunkt. */
    static final float SLOPE = -22.5f;

    private TradeModels() {}

    private static ExtendedModelTemplateBuilder builder() {
        return BreweryModels.builder(POST, PLANKS, TOP, CRATE, SACK, BARREL, BARREL_TOP, AWNING, VALANCE);
    }

    /** Die untere Hälfte: Pfosten, Theke mit Tuch, dahinter Kiste mit Sack und ein Fass ({@code dy}: um so viel nach oben). */
    static void lower(Consumer<Consumer<ElementBuilder>> b, float dy) {
        // vier Pfosten
        for (float[] p : new float[][] {{0.5f, 0.5f}, {14, 0.5f}, {0.5f, 14}, {14, 14}}) {
            b.accept(e -> box(e, p[0], dy, p[1], p[0] + 1.5f, dy + 16, p[1] + 1.5f, all(POST)));
        }
        // die Theke: Kasten aus Fichte, darauf die Eichenplatte
        b.accept(e -> box(e, 2, dy, 1.5f, 14, dy + 11, 9, d -> PLANKS));
        b.accept(e -> box(e, 1, dy + 11, 0.75f, 15, dy + 12.5f, 9.5f, all(TOP)));
        // das gestreifte Tuch vor der Theke (unten gebogt)
        b.accept(e -> e.from(2, dy + 3, 1.2f).to(14, dy + 11, 1.4f)
                .face(Direction.NORTH, f -> f.uvs(2, 8, 14, 16).texture(VALANCE))
                .face(Direction.SOUTH, f -> f.uvs(14, 8, 2, 16).texture(VALANCE)));
        // dahinter: eine Kiste mit einem Sack darauf und ein Fass
        b.accept(e -> box(e, 2.5f, dy, 10, 7.5f, dy + 5, 14.5f, all(CRATE)));
        b.accept(e -> box(e, 3, dy + 5, 10.5f, 7, dy + 8.5f, 14, all(SACK)));
        b.accept(e -> box(e, 8.5f, dy, 9.5f, 14, dy + 7.5f, 15, d -> d.getAxis() == Direction.Axis.Y ? BARREL_TOP : BARREL));
    }

    /** Die obere Hälfte: die Pfosten bis unter die Markise, die Markise schräg nach vorn, der gebogte Saum vorn. */
    static void upper(Consumer<Consumer<ElementBuilder>> b, float dy) {
        for (float[] p : new float[][] {{0.5f, 0.5f}, {14, 0.5f}}) {
            b.accept(e -> box(e, p[0], dy, p[1], p[0] + 1.5f, dy + 9, p[1] + 1.5f, all(POST)));
        }
        for (float[] p : new float[][] {{0.5f, 14}, {14, 14}}) {
            b.accept(e -> box(e, p[0], dy, p[1], p[0] + 1.5f, dy + 14, p[1] + 1.5f, all(POST)));
        }
        // eine Querstange vorn unter dem Saum
        b.accept(e -> box(e, 0.5f, dy + 7.5f, 0.75f, 15.5f, dy + 8.5f, 1.75f, all(POST)));
        // die Markise: 20 Pixel lang, um 22,5° geneigt – vorn bei etwa 8, hinten bei etwa 15,5 Pixeln
        b.accept(e -> e.from(-0.5f, dy + 11.25f, -2.5f).to(16.5f, dy + 12.25f, 17.5f)
                .rotation(r -> r.origin(8, dy + 11.75f, 7.5f).singleAxis(Direction.Axis.X, SLOPE))
                .face(Direction.UP, f -> f.uvs(0, 0, 16, 16).texture(AWNING))
                .face(Direction.DOWN, f -> f.uvs(0, 16, 16, 0).texture(AWNING))
                .face(Direction.NORTH, f -> f.uvs(0, 0, 16, 1).texture(AWNING))
                .face(Direction.SOUTH, f -> f.uvs(0, 15, 16, 16).texture(AWNING))
                .face(Direction.EAST, f -> f.uvs(0, 0, 16, 1).texture(AWNING))
                .face(Direction.WEST, f -> f.uvs(0, 0, 16, 1).texture(AWNING)));
        // der gebogte Saum an der Vorderkante
        b.accept(e -> e.from(-0.5f, dy + 4.3f, -1.95f).to(16.5f, dy + 8.3f, -1.7f)
                .face(Direction.NORTH, f -> f.uvs(0, 12, 16, 16).texture(VALANCE))
                .face(Direction.SOUTH, f -> f.uvs(16, 12, 0, 16).texture(VALANCE)));
    }

    static ModelTemplate half(boolean upper) {
        ExtendedModelTemplateBuilder b = builder();
        if (upper) {
            upper(b::element, 0);
        } else {
            lower(b::element, 0);
        }
        return b.build();
    }

    /** Im Inventar: der ganze Stand, verkleinert. */
    static ModelTemplate whole() {
        ExtendedModelTemplateBuilder b = builder();
        lower(b::element, -8);
        upper(b::element, 8);
        b.transform(ItemDisplayContext.GUI, t -> t.rotation(30, 225, 0).translation(0, -0.5f, 0).scale(0.43f, 0.43f, 0.43f));
        b.transform(ItemDisplayContext.GROUND, t -> t.translation(0, 2, 0).scale(0.22f, 0.22f, 0.22f));
        b.transform(ItemDisplayContext.FIXED, t -> t.scale(0.42f, 0.42f, 0.42f));
        b.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(75, 45, 0).translation(0, 2.5f, 0).scale(0.3f, 0.3f, 0.3f));
        b.transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(75, 45, 0).translation(0, 2.5f, 0).scale(0.3f, 0.3f, 0.3f));
        b.transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(0, 45, 0).translation(0, 4, 0).scale(0.18f, 0.18f, 0.18f));
        b.transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(0, 225, 0).translation(0, 4, 0).scale(0.18f, 0.18f, 0.18f));
        return b.build();
    }

    static TextureMapping textures(DyeColor color) {
        Material post = new Material(Identifier.withDefaultNamespace("block/stripped_spruce_log"));
        return new TextureMapping().put(POST, post).put(PLANKS, new Material(Identifier.withDefaultNamespace("block/spruce_planks")))
                .put(TOP, new Material(Identifier.withDefaultNamespace("block/oak_planks"))).put(CRATE, tex("market_stall_crate"))
                .put(SACK, tex("market_stall_sack")).put(BARREL, new Material(Identifier.withDefaultNamespace("block/barrel_side")))
                .put(BARREL_TOP, new Material(Identifier.withDefaultNamespace("block/barrel_top")))
                .put(AWNING, tex("market_stall_awning_" + color.getSerializedName()))
                .put(VALANCE, tex("market_stall_valance_" + color.getSerializedName())).put(TextureSlot.PARTICLE, post);
    }

    // =====================================================================================
    // Kartentisch (2.3.1)
    // =====================================================================================

    static final TextureSlot LEG = TextureSlot.create("leg");
    static final TextureSlot MAP = TextureSlot.create("map");
    static final TextureSlot PAPER = TextureSlot.create("paper");
    static final TextureSlot THINGS = TextureSlot.create("things");

    /**
     * Der Kartentisch (Blick nach Norden: vorn liegen Tintenfass mit Feder und Kompass): vier Beine aus entrindeter dunkler Eiche
     * mit Zargen und einem Quersteg, die Platte aus dunkler Eiche, darauf die große Karte und hinten zwei gerollte Karten.
     */
    static ModelTemplate mapTable() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(LEG, PLANKS, MAP, PAPER, THINGS);
        // Beine, Zargen, Quersteg
        for (float[] p : new float[][] {{1, 1}, {12.5f, 1}, {1, 12.5f}, {12.5f, 12.5f}}) {
            b.element(e -> box(e, p[0], 0, p[1], p[0] + 2.5f, 12, p[1] + 2.5f, all(LEG)));
        }
        b.element(e -> box(e, 3.5f, 9.5f, 1.75f, 12.5f, 12, 2.75f, all(PLANKS)));
        b.element(e -> box(e, 3.5f, 9.5f, 13.25f, 12.5f, 12, 14.25f, all(PLANKS)));
        b.element(e -> box(e, 1.75f, 9.5f, 3.5f, 2.75f, 12, 12.5f, all(PLANKS)));
        b.element(e -> box(e, 13.25f, 9.5f, 3.5f, 14.25f, 12, 12.5f, all(PLANKS)));
        b.element(e -> box(e, 2, 3, 7.25f, 14, 4.5f, 8.75f, all(PLANKS)));
        // die Platte
        b.element(e -> box(e, 0, 12, 0, 16, 14.5f, 16, all(PLANKS)));
        // die Karte: um 180° gedreht, damit sie von vorn richtig herum liegt
        b.element(e -> e.from(1, 14.5f, 1.5f).to(15, 14.6f, 14.5f)
                .face(Direction.UP, f -> f.uvs(15, 14.5f, 1, 1.5f).texture(MAP))
                .face(Direction.NORTH, f -> f.uvs(1, 0, 15, 0.1f).texture(PAPER))
                .face(Direction.SOUTH, f -> f.uvs(1, 0, 15, 0.1f).texture(PAPER))
                .face(Direction.EAST, f -> f.uvs(1, 0, 14, 0.1f).texture(PAPER))
                .face(Direction.WEST, f -> f.uvs(1, 0, 14, 0.1f).texture(PAPER)));
        // Tintenfass mit Feder (vorn links aus Sicht des Spielers)
        b.element(e -> e.from(11.5f, 14.6f, 2.5f).to(13.5f, 16.4f, 4.5f)
                .face(Direction.UP, f -> f.uvs(0, 0, 2, 2).texture(THINGS))
                .face(Direction.NORTH, f -> f.uvs(0, 3, 2, 12).texture(THINGS))
                .face(Direction.SOUTH, f -> f.uvs(2, 3, 4, 12).texture(THINGS))
                .face(Direction.EAST, f -> f.uvs(0, 3, 2, 12).texture(THINGS))
                .face(Direction.WEST, f -> f.uvs(2, 3, 4, 12).texture(THINGS)));
        b.element(e -> e.from(11.75f, 15.6f, 3.5f).to(13.25f, 19.6f, 3.5f)
                .rotation(r -> r.origin(12.5f, 15.6f, 3.5f).singleAxis(Direction.Axis.Z, -22.5f))
                .face(Direction.NORTH, f -> f.uvs(10, 0, 16, 16).texture(THINGS))
                .face(Direction.SOUTH, f -> f.uvs(16, 0, 10, 16).texture(THINGS)));
        // der Kompass (vorn rechts)
        b.element(e -> e.from(2.5f, 14.6f, 2.5f).to(5.5f, 15.2f, 5.5f)
                .face(Direction.UP, f -> f.uvs(4, 0, 10, 6).texture(THINGS))
                .face(Direction.NORTH, f -> f.uvs(4, 7, 10, 8).texture(THINGS))
                .face(Direction.SOUTH, f -> f.uvs(4, 7, 10, 8).texture(THINGS))
                .face(Direction.EAST, f -> f.uvs(4, 7, 10, 8).texture(THINGS))
                .face(Direction.WEST, f -> f.uvs(4, 7, 10, 8).texture(THINGS)));
        // zwei gerollte Karten hinten
        b.element(e -> box(e, 2, 14.6f, 12.4f, 10.5f, 16.1f, 13.9f, all(PAPER)));
        b.element(e -> box(e, 11.2f, 14.6f, 7, 12.6f, 15.9f, 14.2f, all(PAPER)));
        return b.build();
    }

    static TextureMapping mapTableTextures() {
        Material leg = new Material(Identifier.withDefaultNamespace("block/stripped_dark_oak_log"));
        return new TextureMapping().put(LEG, leg).put(PLANKS, new Material(Identifier.withDefaultNamespace("block/dark_oak_planks")))
                .put(MAP, tex("map_table_map")).put(PAPER, tex("map_table_paper")).put(THINGS, tex("map_table_things"))
                .put(TextureSlot.PARTICLE, new Material(Identifier.withDefaultNamespace("block/dark_oak_planks")));
    }

    static void registerMapTable(BlockModelGenerators blocks) {
        Block block = Trade.MAP_TABLE.get();
        Identifier model = mapTable().create(block, mapTableTextures(), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(model));
    }

    static void register(BlockModelGenerators blocks) {
        registerMapTable(blocks);
        Block block = Trade.MARKET_STALL.get();
        ModelTemplate lower = half(false);
        ModelTemplate upper = half(true);
        PropertyDispatch.C2<MultiVariant, DoubleBlockHalf, DyeColor> states = PropertyDispatch.initial(MarketStallBlock.HALF, MarketStallBlock.COLOR);
        for (DyeColor color : DyeColor.values()) {
            TextureMapping textures = textures(color);
            String name = "_" + color.getSerializedName();
            states.select(DoubleBlockHalf.LOWER, color, BlockModelGenerators.plainVariant(
                    lower.createWithSuffix(block, "_lower" + name, textures, blocks.modelOutput)));
            states.select(DoubleBlockHalf.UPPER, color, BlockModelGenerators.plainVariant(
                    upper.createWithSuffix(block, "_upper" + name, textures, blocks.modelOutput)));
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(states).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        Identifier item = whole().createWithSuffix(block, "_inventory", textures(DyeColor.RED), blocks.modelOutput);
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(item));
    }
}
