package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKettleBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.StillBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import java.util.function.Function;
import net.minecraft.client.color.item.CustomModelDataSource;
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
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ElementBuilder;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Brauerei (2.2): der Braukessel aus Kupfer (auf vier Eisenfüßen, mit Henkeln und gerolltem Rand; der Sud darin
 * in drei Höhen, eingefärbt nach dem Blockzustand), das liegende Gärfass auf seinem Gestell mit Messinghahn, und die
 * Brennblase mit Helm, Hals und Schwanenhals bis zum Auslauf. Blick nach Norden, gedreht über den Blockzustand.
 */
final class BreweryModels {
    static final TextureSlot SIDE = TextureSlot.create("side");
    static final TextureSlot RIM = TextureSlot.create("rim");
    static final TextureSlot INSIDE = TextureSlot.create("inside");
    static final TextureSlot BOTTOM = TextureSlot.create("bottom");
    static final TextureSlot IRON = TextureSlot.create("iron");
    static final TextureSlot LIQUID = TextureSlot.create("liquid");
    static final TextureSlot STAVES = TextureSlot.create("staves");
    static final TextureSlot TOP = TextureSlot.create("top");
    static final TextureSlot END = TextureSlot.create("end");
    static final TextureSlot STAND = TextureSlot.create("stand");
    static final TextureSlot TAP = TextureSlot.create("tap");
    static final TextureSlot DOME = TextureSlot.create("dome");
    static final TextureSlot PIPE = TextureSlot.create("pipe");

    /** Die Höhe des Suds je Füllstand (Pixel). */
    static final float[] LIQUID_HEIGHT = {0, 6.5f, 9, 11.5f};

    private BreweryModels() {}

    static ExtendedModelTemplateBuilder builder(TextureSlot... slots) {
        ExtendedModelTemplateBuilder b = ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(TextureSlot.PARTICLE);
        for (TextureSlot slot : slots) {
            b.requiredTextureSlot(slot);
        }
        return b;
    }

    /**
     * Ein Quader; jede Seite zeigt die Textur dort, wo der Quader im Block liegt. Ragt er über den Block hinaus (unter das
     * Lagerfeuer, über das Dach), wird der Ausschnitt in die Textur geschoben – sonst griffe die Seite in die Nachbarn im
     * Texturatlas.
     */
    static ElementBuilder box(ElementBuilder e, float x1, float y1, float z1, float x2, float y2, float z2, Function<Direction, TextureSlot> texture) {
        return e.from(x1, y1, z1).to(x2, y2, z2).allFaces((direction, face) -> {
            float[] uv = switch (direction) {
                case DOWN -> new float[] {x1, 16 - z2, x2, 16 - z1};
                case UP -> new float[] {x1, z1, x2, z2};
                case NORTH -> new float[] {16 - x2, 16 - y2, 16 - x1, 16 - y1};
                case SOUTH -> new float[] {x1, 16 - y2, x2, 16 - y1};
                case WEST -> new float[] {z1, 16 - y2, z2, 16 - y1};
                case EAST -> new float[] {16 - z2, 16 - y2, 16 - z1, 16 - y1};
            };
            float[] u = fit(uv[0], uv[2]);
            float[] v = fit(uv[1], uv[3]);
            face.uvs(u[0], v[0], u[1], v[1]);
            face.texture(texture.apply(direction));
        });
    }

    /** Schiebt einen Ausschnitt (höchstens 16 Pixel) in die Textur: erst um ganze Blöcke, dann so wenig wie nötig. */
    static float[] fit(float lo, float hi) {
        if (hi - lo > 16.0f) {
            throw new IllegalArgumentException("Seite größer als die Textur: " + lo + ".." + hi);
        }
        float shift = (float) -Math.floor(lo / 16.0f) * 16.0f;
        lo += shift;
        hi += shift;
        if (hi > 16.0f) {
            lo -= hi - 16.0f;
            hi = 16.0f;
        }
        return new float[] {lo, hi};
    }

    static Function<Direction, TextureSlot> all(TextureSlot slot) {
        return d -> slot;
    }

    // =====================================================================================
    // Braukessel
    // =====================================================================================

    /**
     * Der Kessel mit {@code level} Portionen; {@code low}: er sitzt auf einem Lagerfeuer (neun Pixel tiefer, mitten in den
     * Flammen – sonst schwebte er über den Scheiten).
     */
    static ModelTemplate kettle(int level, boolean low) {
        ExtendedModelTemplateBuilder b = builder(SIDE, RIM, INSIDE, BOTTOM, IRON, LIQUID);
        float dy = low ? -9 : 0;
        // runder Boden: unten schmal, dann breiter
        b.element(e -> box(e, 4, dy, 4, 12, dy + 1.5f, 12, d -> d == Direction.DOWN ? BOTTOM : d == Direction.UP ? INSIDE : SIDE));
        b.element(e -> box(e, 3, dy + 1.5f, 3, 13, dy + 3.5f, 13, d -> d == Direction.DOWN ? BOTTOM : d == Direction.UP ? INSIDE : SIDE));
        // die vier Wände (innen das dunklere Kupfer, oben der Rand)
        b.element(e -> box(e, 2, dy + 3.5f, 2, 14, dy + 12.5f, 3, d -> d == Direction.SOUTH ? INSIDE : d == Direction.UP ? RIM : SIDE));
        b.element(e -> box(e, 2, dy + 3.5f, 13, 14, dy + 12.5f, 14, d -> d == Direction.NORTH ? INSIDE : d == Direction.UP ? RIM : SIDE));
        b.element(e -> box(e, 2, dy + 3.5f, 3, 3, dy + 12.5f, 13, d -> d == Direction.EAST ? INSIDE : d == Direction.UP ? RIM : SIDE));
        b.element(e -> box(e, 13, dy + 3.5f, 3, 14, dy + 12.5f, 13, d -> d == Direction.WEST ? INSIDE : d == Direction.UP ? RIM : SIDE));
        // gerollter Rand
        b.element(e -> box(e, 1, dy + 12.5f, 1, 15, dy + 14, 2, d -> d == Direction.SOUTH ? INSIDE : RIM));
        b.element(e -> box(e, 1, dy + 12.5f, 14, 15, dy + 14, 15, d -> d == Direction.NORTH ? INSIDE : RIM));
        b.element(e -> box(e, 1, dy + 12.5f, 2, 2, dy + 14, 14, d -> d == Direction.EAST ? INSIDE : RIM));
        b.element(e -> box(e, 14, dy + 12.5f, 2, 15, dy + 14, 14, d -> d == Direction.WEST ? INSIDE : RIM));
        // Henkel an den Seiten: ein Bügel mit zwei Ösen
        for (float x : new float[] {0, 15}) {
            b.element(e -> box(e, x, dy + 9.5f, 5.5f, x + 1, dy + 10.5f, 10.5f, all(IRON)));
            float inner = x == 0 ? 1 : 14;
            b.element(e -> box(e, inner, dy + 9.5f, 5.5f, inner + 1, dy + 11.5f, 6.5f, all(IRON)));
            b.element(e -> box(e, inner, dy + 9.5f, 9.5f, inner + 1, dy + 11.5f, 10.5f, all(IRON)));
        }
        // ohne Lagerfeuer stehen vier Füße darunter
        if (!low) {
            for (float[] f : new float[][] {{3.5f, 3.5f}, {10.5f, 3.5f}, {3.5f, 10.5f}, {10.5f, 10.5f}}) {
                b.element(e -> box(e, f[0], 0, f[1], f[0] + 2, 1.5f, f[1] + 2, all(IRON)));
            }
        }
        // der Sud (nur die Oberfläche, eingefärbt)
        if (level > 0) {
            float h = dy + LIQUID_HEIGHT[level];
            b.element(e -> e.from(3, dy + 3.5f, 3).to(13, h, 13).face(Direction.UP, f -> f.uvs(3, 3, 13, 13).texture(LIQUID).tintindex(0)));
        }
        return b.build();
    }

    // =====================================================================================
    // Gärfass
    // =====================================================================================

    static ModelTemplate barrel() {
        ExtendedModelTemplateBuilder b = builder(STAVES, TOP, END, STAND, TAP, IRON);
        // das Gestell: zwei Querbalken mit Mulden
        for (float z : new float[] {2.5f, 11.5f}) {
            b.element(e -> box(e, 0.5f, 0, z, 15.5f, 2, z + 2, all(STAND)));
            b.element(e -> box(e, 0.5f, 2, z, 2.5f, 5, z + 2, all(STAND)));
            b.element(e -> box(e, 13.5f, 2, z, 15.5f, 5, z + 2, all(STAND)));
        }
        // der Fasskörper: ein Sechzehneck aus vier Quadern um die Achse (x 8, y 9), Radius 7; die Stirnseiten leicht
        // gestaffelt, damit nichts flimmert; oben und unten die gedrehten Dauben (die Reifen laufen ringsum)
        float[][] body = {{4, 2, 12, 16, 1}, {2, 4, 14, 14, 1.04f}, {1, 6, 15, 12, 1.08f}, {3, 3, 13, 15, 1.12f}};
        for (float[] q : body) {
            b.element(e -> box(e, q[0], q[1], q[4], q[2], q[3], 16 - q[4],
                    d -> d.getAxis() == Direction.Axis.Z ? END : d.getAxis() == Direction.Axis.Y ? TOP : STAVES));
        }
        // der Messinghahn vorn
        b.element(e -> box(e, 7, 5.5f, 0, 9, 7, 1, all(TAP)));
        b.element(e -> box(e, 7.5f, 4, 0.2f, 8.5f, 5.5f, 0.8f, all(TAP)));
        b.element(e -> box(e, 7.25f, 7, 0.25f, 8.75f, 7.75f, 0.75f, all(TAP)));
        return b.build();
    }

    // =====================================================================================
    // Brennblase
    // =====================================================================================

    /**
     * Die Brennblase; {@code low}: sie sitzt auf einem Lagerfeuer. Links die bauchige Blase mit Helm und Hals, von dort fällt
     * das Geistrohr schräg in das hölzerne Kühlfass rechts; vorn unten am Kühlfass der Auslauf.
     */
    static ModelTemplate still(boolean low) {
        ExtendedModelTemplateBuilder b = builder(SIDE, DOME, PIPE, IRON, BOTTOM, STAVES, TOP, TAP);
        float dy = low ? -9 : 0;
        if (!low) {
            for (float[] f : new float[][] {{2.5f, 4}, {7.5f, 4}, {2.5f, 9}, {7.5f, 9}}) {
                b.element(e -> box(e, f[0], 0, f[1], f[0] + 2, 1, f[1] + 2, all(IRON)));
            }
        }
        // die bauchige Blase
        b.element(e -> box(e, 2.5f, dy + 1, 4, 9.5f, dy + 2.5f, 11, d -> d == Direction.DOWN ? BOTTOM : SIDE));
        b.element(e -> box(e, 1.5f, dy + 2.5f, 3, 10.5f, dy + 8, 12, d -> d == Direction.UP ? DOME : d == Direction.DOWN ? BOTTOM : SIDE));
        b.element(e -> box(e, 1.25f, dy + 5, 2.75f, 10.75f, dy + 5.75f, 12.25f, all(IRON)));
        // der Helm: eine Zwiebel, darauf der Hals
        b.element(e -> box(e, 2.5f, dy + 8, 4, 9.5f, dy + 10, 11, d -> d == Direction.DOWN ? BOTTOM : DOME));
        b.element(e -> box(e, 3.5f, dy + 10, 5, 8.5f, dy + 12, 10, d -> d == Direction.DOWN ? BOTTOM : DOME));
        b.element(e -> box(e, 4.75f, dy + 12, 6.25f, 7.25f, dy + 13, 8.75f, all(DOME)));
        b.element(e -> box(e, 5.25f, dy + 13, 6.75f, 6.75f, dy + 15, 8.25f, all(PIPE)));
        // das Geistrohr, schräg hinab ins Kühlfass
        b.element(e -> box(e, 5.5f, dy + 14, 6.75f, 14, dy + 15.5f, 8.25f, all(PIPE))
                .rotation(r -> r.origin(6, dy + 14.75f, 7.5f).singleAxis(Direction.Axis.Z, -22.5f)));
        // das Kühlfass mit zwei Reifen und dem Auslauf vorn unten
        b.element(e -> box(e, 11, dy, 4.5f, 15.5f, dy + 9.5f, 11, d -> d == Direction.UP ? TOP : d == Direction.DOWN ? TOP : STAVES));
        b.element(e -> box(e, 10.75f, dy + 2, 4.25f, 15.75f, dy + 2.75f, 11.25f, all(IRON)));
        b.element(e -> box(e, 10.75f, dy + 7, 4.25f, 15.75f, dy + 7.75f, 11.25f, all(IRON)));
        b.element(e -> box(e, 12.75f, dy + 1.25f, 3.5f, 13.75f, dy + 2.25f, 4.5f, all(TAP)));
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        Material side = tex("brew_kettle_side");
        TextureMapping kettle = new TextureMapping().put(SIDE, side).put(RIM, tex("brew_kettle_rim")).put(INSIDE, tex("brew_kettle_inside"))
                .put(BOTTOM, tex("brew_kettle_bottom")).put(IRON, tex("brew_iron")).put(LIQUID, tex("brew_liquid")).put(TextureSlot.PARTICLE, side);
        Block kettleBlock = Brewery.BREW_KETTLE.get();
        PropertyDispatch.C2<MultiVariant, Integer, Boolean> kettleStates = PropertyDispatch.initial(BrewKettleBlock.LEVEL, BrewKettleBlock.LOW);
        for (int level = 0; level < 4; level++) {
            for (boolean low : new boolean[] {false, true}) {
                kettleStates.select(level, low, BlockModelGenerators.plainVariant(kettle(level, low)
                        .createWithSuffix(kettleBlock, "_level" + level + (low ? "_low" : ""), kettle, blocks.modelOutput)));
            }
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(kettleBlock).with(kettleStates));
        blocks.itemModelOutput.accept(kettleBlock.asItem(), ItemModelUtils.plainModel(KingdomsAtWar.id("block/brew_kettle_level0")));

        Material staves = tex("fermenting_barrel_side");
        TextureMapping barrel = new TextureMapping().put(STAVES, staves).put(TOP, tex("fermenting_barrel_top")).put(END, tex("fermenting_barrel_end")).put(STAND, tex("fermenting_barrel_stand"))
                .put(TAP, tex("fermenting_barrel_tap")).put(IRON, tex("brew_iron")).put(TextureSlot.PARTICLE, staves);
        Block barrelBlock = Brewery.FERMENTING_BARREL.get();
        Identifier barrelModel = barrel().create(barrelBlock, barrel, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(barrelBlock, BlockModelGenerators.plainVariant(barrelModel))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(barrelBlock.asItem(), ItemModelUtils.plainModel(barrelModel));

        Material stillSide = tex("still_side");
        TextureMapping still = new TextureMapping().put(SIDE, stillSide).put(DOME, tex("still_dome")).put(PIPE, tex("still_pipe"))
                .put(IRON, tex("brew_iron")).put(BOTTOM, tex("brew_kettle_bottom")).put(STAVES, tex("fermenting_barrel_side"))
                .put(TOP, tex("fermenting_barrel_top")).put(TAP, tex("fermenting_barrel_tap")).put(TextureSlot.PARTICLE, stillSide);
        Block stillBlock = Brewery.STILL.get();
        Identifier stillModel = still(false).create(stillBlock, still, blocks.modelOutput);
        Identifier stillLow = still(true).createWithSuffix(stillBlock, "_low", still, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(stillBlock)
                .with(PropertyDispatch.initial(StillBlock.LOW).select(false, BlockModelGenerators.plainVariant(stillModel))
                        .select(true, BlockModelGenerators.plainVariant(stillLow)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(stillBlock.asItem(), ItemModelUtils.plainModel(stillModel));
    }

    /** Die Flaschen: flach gezeichnet, der Sud mit eingefärbter Flüssigkeit. */
    static void registerItems(ItemModelGenerators items) {
        for (var drink : Brewery.drinks()) {
            items.generateFlatItem(drink.get(), ModelTemplates.FLAT_ITEM);
        }
        items.generateFlatItem(Brewery.ROASTED_BARLEY.get(), ModelTemplates.FLAT_ITEM);
        Item must = Brewery.BREW_MUST.get();
        items.generateItemWithTintedOverlay(must, "_overlay", new CustomModelDataSource(0, 0xFFD9A23A));
    }

    static Material tex(String name) {
        return new Material(KingdomsAtWar.id("block/" + name));
    }
}
