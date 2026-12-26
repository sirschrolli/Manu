package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.glass.WindowDyeTint;
import io.github.sirschrolli.kingdomsatwar.glass.StainedWindowBlock;
import io.github.sirschrolli.kingdomsatwar.glass.WindowPattern;
import io.github.sirschrolli.kingdomsatwar.registry.Glassworks;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Glasbläserei (3.2.14):
 * <ul>
 *   <li>das Buntglasfenster – drei Scheiben in einer Ebene mitten im Block (Grundglas getönt in Farbe 0, Motiv in Farbe 1, darüber
 *       Blei, Gold und Klarglas ungetönt) und ringsum eine schmale Bleikante; je Muster ein Modell, für die Achse Z um 90° gedreht.
 *       Als Gegenstand die drei Schichten als flaches Bild, getönt nach dem {@code block_state} des Stapels;</li>
 *   <li>der Glasbläsertisch – unten ein Ofen aus Ziegeln mit glühendem Maul, darauf eine Platte aus Fichte, vorn die
 *       Glasmacherpfeife mit dem glühenden Posten, zwei Glastafeln, hinten ein Gestell mit einem fertigen Fensterchen und der
 *       Schornstein;</li>
 *   <li>die Glasmacherpfeife – gehalten wie ein Werkzeug.</li>
 * </ul>
 */
final class GlassworksModels {
    static final TextureSlot GROUND = TextureSlot.create("ground");
    static final TextureSlot FIGURE = TextureSlot.create("figure");
    static final TextureSlot LEAD = TextureSlot.create("lead");
    static final TextureSlot EDGE = TextureSlot.create("edge");
    static final TextureSlot BRICKS = TextureSlot.create("bricks");
    static final TextureSlot PLANKS = TextureSlot.create("planks");
    static final TextureSlot WOOD = TextureSlot.create("wood");
    static final TextureSlot IRON = TextureSlot.create("iron");
    static final TextureSlot GLOW = TextureSlot.create("glow");
    static final TextureSlot PANEL = TextureSlot.create("panel");
    static final TextureSlot SOOT = TextureSlot.create("soot");

    private GlassworksModels() {}

    // =====================================================================================
    // Buntglasfenster
    // =====================================================================================

    static ModelTemplate window() {
        ExtendedModelTemplateBuilder b = ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(TextureSlot.PARTICLE).requiredTextureSlot(GROUND).requiredTextureSlot(FIGURE).requiredTextureSlot(LEAD)
                .requiredTextureSlot(EDGE).ambientOcclusion(false);
        // drei Schichten in derselben Ebene: ihre Pixel decken sich nie, so ist egal, welche zuerst gezeichnet wird
        plane(b, GROUND, 0);
        plane(b, FIGURE, 1);
        plane(b, LEAD, -1);
        // die Bleikante ringsum (zwischen zwei Fenstern derselben Flucht unsichtbar, siehe StainedWindowBlock#skipRendering)
        b.element(e -> e.from(0, 0, 7.5f).to(16, 16, 8.5f)
                .face(Direction.UP, f -> f.uvs(0, 7.5f, 16, 8.5f).texture(EDGE).cullface(Direction.UP))
                .face(Direction.DOWN, f -> f.uvs(0, 7.5f, 16, 8.5f).texture(EDGE).cullface(Direction.DOWN))
                .face(Direction.EAST, f -> f.uvs(7.5f, 0, 8.5f, 16).texture(EDGE).cullface(Direction.EAST))
                .face(Direction.WEST, f -> f.uvs(7.5f, 0, 8.5f, 16).texture(EDGE).cullface(Direction.WEST)));
        return b.build();
    }

    /** Eine Schicht: beide Seiten zeigen das Bild ungespiegelt. */
    private static void plane(ExtendedModelTemplateBuilder b, TextureSlot slot, int tint) {
        b.element(e -> e.from(0, 0, 8).to(16, 16, 8)
                .face(Direction.NORTH, f -> {
                    f.uvs(0, 0, 16, 16).texture(slot);
                    if (tint >= 0) {
                        f.tintindex(tint);
                    }
                })
                .face(Direction.SOUTH, f -> {
                    f.uvs(0, 0, 16, 16).texture(slot);
                    if (tint >= 0) {
                        f.tintindex(tint);
                    }
                }));
    }

    static Material layer(WindowPattern pattern, String layer) {
        return tex("window/" + pattern.id() + "_" + layer);
    }

    // =====================================================================================
    // Glasbläsertisch (Vorderseite nach Norden)
    // =====================================================================================

    static ModelTemplate bench() {
        ExtendedModelTemplateBuilder b = builder(BRICKS, PLANKS, WOOD, IRON, GLOW, PANEL, SOOT);
        Function<Direction, TextureSlot> bricks = d -> BRICKS;
        Function<Direction, TextureSlot> wood = d -> WOOD;
        // der Ofen: vorn eine Wand aus Ziegeln mit dem Maul, dahinter der Ofenkörper, dessen Vorderseite glüht
        b.element(e -> box(e, 1, 0, 1, 5, 8, 4, bricks));
        b.element(e -> box(e, 11, 0, 1, 15, 8, 4, bricks));
        b.element(e -> box(e, 5, 0, 1, 11, 2, 4, bricks));
        b.element(e -> box(e, 5, 6, 1, 11, 8, 4, bricks));
        b.element(e -> box(e, 1, 0, 4, 15, 8, 15, d -> d == Direction.NORTH ? GLOW : BRICKS)
                .face(Direction.NORTH, f -> f.lightEmission(15)));
        // die Platte
        b.element(e -> box(e, 0, 8, 0, 16, 10, 16, d -> PLANKS));
        // die Glasmacherpfeife: Mundstück, Rohr, glühender Glasposten
        b.element(e -> box(e, 0.5f, 10, 3.5f, 3, 11.5f, 5.5f, wood));
        b.element(e -> box(e, 3, 10, 4, 12, 11, 5, d -> IRON));
        b.element(e -> box(e, 11.5f, 10, 3, 14.5f, 13, 6, d -> GLOW).allFaces((d, f) -> f.lightEmission(15)));
        // zwei Glastafeln (blau und rot)
        b.element(e -> e.from(3, 10, 6.5f).to(6.5f, 10.5f, 10)
                .face(Direction.UP, f -> f.uvs(8, 0, 11.5f, 3.5f).texture(PANEL))
                .face(Direction.NORTH, f -> f.uvs(8, 0, 11.5f, 0.5f).texture(PANEL))
                .face(Direction.SOUTH, f -> f.uvs(8, 0, 11.5f, 0.5f).texture(PANEL))
                .face(Direction.EAST, f -> f.uvs(8, 0, 11.5f, 0.5f).texture(PANEL))
                .face(Direction.WEST, f -> f.uvs(8, 0, 11.5f, 0.5f).texture(PANEL)));
        b.element(e -> e.from(7, 10, 7).to(10, 10.5f, 10.5f)
                .face(Direction.UP, f -> f.uvs(12, 0, 15, 3.5f).texture(PANEL))
                .face(Direction.NORTH, f -> f.uvs(12, 0, 15, 0.5f).texture(PANEL))
                .face(Direction.SOUTH, f -> f.uvs(12, 0, 15, 0.5f).texture(PANEL))
                .face(Direction.EAST, f -> f.uvs(12, 0, 15.5f, 0.5f).texture(PANEL))
                .face(Direction.WEST, f -> f.uvs(12, 0, 15.5f, 0.5f).texture(PANEL)));
        // das Gestell mit dem fertigen Fensterchen
        b.element(e -> box(e, 1, 10, 12, 2, 20, 13, wood));
        b.element(e -> box(e, 10, 10, 12, 11, 20, 13, wood));
        b.element(e -> box(e, 2, 10, 12, 10, 11, 13, wood));
        b.element(e -> box(e, 2, 19, 12, 10, 20, 13, wood));
        b.element(e -> box(e, 0.5f, 10, 11, 2.5f, 11, 14, wood));
        b.element(e -> box(e, 9.5f, 10, 11, 11.5f, 11, 14, wood));
        b.element(e -> e.from(2, 11, 12.25f).to(10, 19, 12.75f)
                .face(Direction.NORTH, f -> f.uvs(0, 0, 8, 8).texture(PANEL))
                .face(Direction.SOUTH, f -> f.uvs(0, 0, 8, 8).texture(PANEL)));
        // der Schornstein, oben verrußt
        b.element(e -> box(e, 11, 10, 11, 15, 19, 15, d -> d == Direction.UP ? SOOT : BRICKS));
        b.transform(ItemDisplayContext.GUI, t -> t.rotation(30, 225, 0).translation(0, -1.25f, 0).scale(0.56f));
        return b.build();
    }

    static Material vanilla(String name) {
        return new Material(Identifier.withDefaultNamespace("block/" + name));
    }

    // =====================================================================================
    // Anmelden
    // =====================================================================================

    static void register(BlockModelGenerators blocks) {
        // Fenster: je Muster ein Modell, die Achse Z um 90° gedreht
        Block window = Glassworks.STAINED_WINDOW.get();
        ModelTemplate template = window();
        Map<WindowPattern, Identifier> models = new EnumMap<>(WindowPattern.class);
        for (WindowPattern pattern : WindowPattern.values()) {
            TextureMapping textures = new TextureMapping().put(GROUND, layer(pattern, "ground")).put(FIGURE, layer(pattern, "figure"))
                    .put(LEAD, layer(pattern, "lead")).put(EDGE, tex("window/edge")).put(TextureSlot.PARTICLE, layer(pattern, "lead"));
            models.put(pattern, template.createWithSuffix(window, "_" + pattern.id(), textures, blocks.modelOutput));
        }
        PropertyDispatch.C2<MultiVariant, WindowPattern, Direction.Axis> states = PropertyDispatch.initial(StainedWindowBlock.PATTERN,
                StainedWindowBlock.AXIS);
        for (WindowPattern pattern : WindowPattern.values()) {
            MultiVariant plain = BlockModelGenerators.plainVariant(models.get(pattern));
            states.select(pattern, Direction.Axis.X, plain);
            states.select(pattern, Direction.Axis.Z, plain.with(BlockModelGenerators.Y_ROT_90));
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(window).with(states));

        // der Tisch
        Block bench = Glassworks.GLASS_BENCH.get();
        TextureMapping benchTextures = new TextureMapping().put(BRICKS, vanilla("bricks")).put(PLANKS, vanilla("spruce_planks"))
                .put(WOOD, vanilla("stripped_spruce_log")).put(IRON, vanilla("iron_block")).put(GLOW, tex("glass_bench_glow"))
                .put(PANEL, tex("glass_bench_panel")).put(SOOT, tex("glass_bench_soot")).put(TextureSlot.PARTICLE, vanilla("bricks"));
        Identifier benchModel = bench().create(bench, benchTextures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(bench, BlockModelGenerators.plainVariant(benchModel))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(bench.asItem(), ItemModelUtils.plainModel(benchModel));
    }

    static void registerItems(ItemModelGenerators items) {
        // das Fenster als flaches Bild aus drei Schichten; welches Muster, sagt der block_state
        Map<WindowPattern, ItemModel.Unbaked> cases = new EnumMap<>(WindowPattern.class);
        for (WindowPattern pattern : WindowPattern.values()) {
            Identifier model = KingdomsAtWar.id("item/stained_window_" + pattern.id());
            ModelTemplates.THREE_LAYERED_ITEM.create(model, TextureMapping.layered(layer(pattern, "ground"), layer(pattern, "figure"),
                    layer(pattern, "lead")), items.modelOutput);
            cases.put(pattern, ItemModelUtils.tintedModel(model, new WindowDyeTint(false), new WindowDyeTint(true)));
        }
        items.itemModelOutput.accept(Glassworks.STAINED_WINDOW_ITEM.get(),
                ItemModelUtils.selectBlockItemProperty(StainedWindowBlock.PATTERN, cases.get(WindowPattern.ROSE), cases));
        // die Glasmacherpfeife: in der Hand wie ein Werkzeug
        items.generateFlatItem(Glassworks.GLASS_PIPE.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
    }
}
