package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der großen Küche (1.0 Beta 9), Blick nach Norden (vorn), gedreht über den Blockzustand:
 * <ul>
 *     <li><b>Küchenherd</b>: ein Ziegelherd mit gusseiserner Feuertür (brennt er, glühen ihre Schlitze), darauf die Herdplatte; hinten
 *     ein Topf mit brodelnder Suppe und Henkeln, vorn eine Pfanne mit Spiegelei und Stiel;</li>
 *     <li><b>Backofen</b>: ein Steinsockel, darauf die Lehmkuppel in drei Stufen mit Kamin; vorn die Stirnwand mit dem gewölbten
 *     Feuermaul, dahinter die Glut – kalt Asche, brennend lodert es (und leuchtet);</li>
 *     <li><b>Schneidebrett</b>: ein Ahornbrett mit Messer, einem Häufchen Kräuter, Karottenstückchen und einem Salzfässchen.</li>
 * </ul>
 * Die Gerichte haben feine Bilder und 3D-Modelle (seit 2.0, siehe {@code ModModelProvider.served} und {@code tools/kueche}).
 */
final class KitchenModels {
    static final TextureSlot SIDE = TextureSlot.create("side");
    static final TextureSlot FRONT = TextureSlot.create("front");
    static final TextureSlot TOP = TextureSlot.create("top");
    static final TextureSlot IRON = TextureSlot.create("iron");
    static final TextureSlot POT = TextureSlot.create("pot");
    static final TextureSlot POT_INNER = TextureSlot.create("pot_inner");
    static final TextureSlot STEW = TextureSlot.create("stew");
    static final TextureSlot EGG = TextureSlot.create("egg");
    static final TextureSlot YOLK = TextureSlot.create("yolk");
    static final TextureSlot CLAY = TextureSlot.create("clay");
    static final TextureSlot STONE = TextureSlot.create("stone");
    static final TextureSlot EMBERS = TextureSlot.create("embers");
    static final TextureSlot CHIMNEY = TextureSlot.create("chimney");
    static final TextureSlot SOOT = TextureSlot.create("soot");
    static final TextureSlot BOARD = TextureSlot.create("board");
    static final TextureSlot BLADE = TextureSlot.create("blade");
    static final TextureSlot HANDLE = TextureSlot.create("handle");
    static final TextureSlot HERB = TextureSlot.create("herb");
    static final TextureSlot CARROT = TextureSlot.create("carrot");
    static final TextureSlot SALT = TextureSlot.create("salt");

    private KitchenModels() {}

    // =====================================================================================
    // Küchenherd
    // =====================================================================================

    static ModelTemplate stove(boolean lit) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(SIDE, FRONT, TOP, IRON, POT, POT_INNER, STEW, EGG, YOLK);
        // der Ziegelkörper, vorn die Feuertür
        b.element(e -> box(e, 0, 0, 1, 16, 13, 16, d -> d == Direction.NORTH ? FRONT : d == Direction.UP ? TOP : SIDE));
        // die Herdplatte mit einer kleinen Kante nach vorn
        b.element(e -> box(e, 0, 13, 0.5f, 16, 14, 16, d -> d == Direction.UP ? TOP : IRON));
        if (lit) {
            // die glühenden Schlitze der Feuertür leuchten
            for (float y : new float[] {4, 6}) {
                b.element(e -> e.from(6, y, -0.02f).to(10, y + 1, -0.02f)
                        .face(Direction.NORTH, f -> f.uvs(6, 15 - y, 10, 16 - y).texture(FRONT)).lightEmission(15));
            }
        }
        // der Topf hinten (von vorn gesehen links): vier Wände, Boden, Suppe, Rand und zwei Henkel
        b.element(e -> box(e, 9.5f, 14, 9.5f, 13.5f, 14.5f, 13.5f, all(POT_INNER)));
        b.element(e -> box(e, 8.5f, 14, 8.5f, 14.5f, 19, 9.5f, d -> d == Direction.SOUTH ? POT_INNER : POT));
        b.element(e -> box(e, 8.5f, 14, 13.5f, 14.5f, 19, 14.5f, d -> d == Direction.NORTH ? POT_INNER : POT));
        b.element(e -> box(e, 8.5f, 14, 9.5f, 9.5f, 19, 13.5f, d -> d == Direction.EAST ? POT_INNER : POT));
        b.element(e -> box(e, 13.5f, 14, 9.5f, 14.5f, 19, 13.5f, d -> d == Direction.WEST ? POT_INNER : POT));
        b.element(e -> e.from(9.5f, 14.5f, 9.5f).to(13.5f, 18, 13.5f).face(Direction.UP, f -> f.uvs(9.5f, 9.5f, 13.5f, 13.5f).texture(STEW)));
        b.element(e -> box(e, 8, 19, 8, 15, 19.75f, 9, d -> d == Direction.SOUTH ? POT_INNER : POT));
        b.element(e -> box(e, 8, 19, 14, 15, 19.75f, 15, d -> d == Direction.NORTH ? POT_INNER : POT));
        b.element(e -> box(e, 8, 19, 9, 9, 19.75f, 14, d -> d == Direction.EAST ? POT_INNER : POT));
        b.element(e -> box(e, 14, 19, 9, 15, 19.75f, 14, d -> d == Direction.WEST ? POT_INNER : POT));
        b.element(e -> box(e, 7.5f, 17, 11, 8.5f, 18, 12, all(IRON)));
        b.element(e -> box(e, 14.5f, 17, 11, 15.5f, 18, 12, all(IRON)));
        // die Pfanne vorn (von vorn gesehen rechts) mit Spiegelei, der Stiel zeigt zur Seite
        b.element(e -> box(e, 1.5f, 14, 2, 7.5f, 15.5f, 8, all(IRON)));
        b.element(e -> box(e, 2, 15.5f, 2.5f, 7, 15.6f, 7.5f, all(IRON)));
        b.element(e -> e.from(3, 15.6f, 3.5f).to(6, 15.7f, 6.5f).face(Direction.UP, f -> f.uvs(3, 3.5f, 6, 6.5f).texture(EGG)));
        b.element(e -> box(e, 4, 15.7f, 4.5f, 5, 16.1f, 5.5f, all(YOLK)));
        b.element(e -> box(e, 7.5f, 14.75f, 4.5f, 11, 15.25f, 5.5f, all(IRON)));
        return b.build();
    }

    // =====================================================================================
    // Backofen
    // =====================================================================================

    static ModelTemplate oven(boolean lit) {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(CLAY, STONE, FRONT, EMBERS, CHIMNEY, SOOT);
        // der Sockel aus Steinziegeln
        b.element(e -> box(e, 0, 0, 0, 16, 4, 16, all(STONE)));
        // die Lehmkuppel in vier Stufen – so wirkt sie rund
        b.element(e -> box(e, 0.5f, 4, 2, 15.5f, 9, 15.5f, all(CLAY)));
        b.element(e -> box(e, 1.5f, 9, 3, 14.5f, 12, 14.5f, all(CLAY)));
        b.element(e -> box(e, 3, 12, 4.5f, 13, 14, 13, all(CLAY)));
        b.element(e -> box(e, 5, 14, 6.5f, 11, 15, 11, all(CLAY)));
        // vorn die Stirn mit dem gemauerten Feuermaul (in der Textur durchsichtig)
        b.element(e -> box(e, 3, 4, 0.5f, 13, 13, 2, d -> d == Direction.NORTH ? FRONT : CLAY));
        // dahinter die Glut: kalt Asche, brennend lodert es und leuchtet
        b.element(e -> {
            e.from(4.5f, 4, 1.9f).to(11.5f, 11, 1.9f).face(Direction.NORTH, f -> f.uvs(4.5f, 5, 11.5f, 12).texture(EMBERS));
            if (lit) {
                e.lightEmission(15);
            }
        });
        // der Kamin aus Ziegeln hinten rechts, oben verrußt
        b.element(e -> box(e, 10, 12, 10, 12.5f, 19, 12.5f, d -> d == Direction.UP ? SOOT : CHIMNEY));
        return b.build();
    }

    // =====================================================================================
    // Schneidebrett
    // =====================================================================================

    static ModelTemplate board() {
        ExtendedModelTemplateBuilder b = BreweryModels.builder(BOARD, BLADE, HANDLE, HERB, CARROT, SALT);
        b.element(e -> box(e, 1, 0, 3, 15, 1.5f, 13, all(BOARD)));
        // das Messer: Klinge, Zwinge, Griff
        b.element(e -> box(e, 7.5f, 1.5f, 4.5f, 14, 1.8f, 6, all(BLADE)));
        b.element(e -> box(e, 7, 1.5f, 4.6f, 7.5f, 2.1f, 5.9f, all(BLADE)));
        b.element(e -> box(e, 3.5f, 1.5f, 4.75f, 7, 2.25f, 5.75f, all(HANDLE)));
        // ein Häufchen Kräuter, Karottenstückchen, das Salzfässchen
        b.element(e -> box(e, 2.5f, 1.5f, 8, 5.5f, 2.5f, 11, all(HERB)));
        b.element(e -> box(e, 3.5f, 2.5f, 8.5f, 4.5f, 3, 10, all(HERB)));
        b.element(e -> box(e, 7, 1.5f, 8.5f, 8, 2.25f, 9.5f, all(CARROT)));
        b.element(e -> box(e, 8.5f, 1.5f, 10, 9.5f, 2.25f, 11, all(CARROT)));
        b.element(e -> box(e, 7.5f, 1.5f, 10.5f, 8.25f, 2.1f, 11.25f, all(CARROT)));
        b.element(e -> box(e, 11.5f, 1.5f, 9, 13, 3.25f, 10.5f, all(SALT)));
        b.element(e -> box(e, 11.25f, 3.25f, 8.75f, 13.25f, 3.75f, 10.75f, all(HANDLE)));
        boardTransforms(b);
        return b.build();
    }

    /** Das Brett ist flach: im Inventar steiler von oben und größer, damit man Messer und Kräuter sieht. */
    private static void boardTransforms(ExtendedModelTemplateBuilder b) {
        b.transform(ItemDisplayContext.GUI, t -> t.rotation(50, 225, 0).translation(0, 3, 0).scale(0.8f));
        b.transform(ItemDisplayContext.GROUND, t -> t.rotation(0, 0, 0).translation(0, 3, 0).scale(0.5f));
        b.transform(ItemDisplayContext.FIXED, t -> t.rotation(90, 0, 0).translation(0, 0, -6).scale(0.75f));
        b.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(75, 45, 0).translation(0, 3.5f, 2.5f).scale(0.4f));
        b.transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(75, 45, 0).translation(0, 3.5f, 2.5f).scale(0.4f));
        b.transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(10, 45, 0).translation(0, 5, 0).scale(0.45f));
        b.transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(10, 225, 0).translation(0, 5, 0).scale(0.45f));
    }

    // =====================================================================================

    static void register(BlockModelGenerators blocks) {
        Block stove = Kitchen.KITCHEN_STOVE.get();
        Material side = tex("kitchen_stove_side");
        TextureMapping stoveTextures = new TextureMapping().put(SIDE, side).put(FRONT, tex("kitchen_stove_front")).put(TOP, tex("kitchen_stove_top"))
                .put(IRON, tex("kitchen_iron")).put(POT, tex("field_kitchen_pot")).put(POT_INNER, tex("field_kitchen_pot_inner"))
                .put(STEW, tex("field_kitchen_stew")).put(EGG, vanilla("white_concrete")).put(YOLK, vanilla("yellow_concrete"))
                .put(TextureSlot.PARTICLE, side);
        TextureMapping stoveLitTextures = stoveTextures.copyAndUpdate(FRONT, tex("kitchen_stove_front_lit"));
        Identifier stoveModel = stove(false).create(stove, stoveTextures, blocks.modelOutput);
        Identifier stoveLit = stove(true).createWithSuffix(stove, "_lit", stoveLitTextures, blocks.modelOutput);
        litStates(blocks, stove, stoveModel, stoveLit);

        Block oven = Kitchen.BAKE_OVEN.get();
        Material clay = tex("bake_oven_clay");
        TextureMapping ovenTextures = new TextureMapping().put(CLAY, clay).put(STONE, vanilla("stone_bricks")).put(FRONT, tex("bake_oven_front"))
                .put(EMBERS, tex("bake_oven_embers")).put(CHIMNEY, vanilla("bricks")).put(SOOT, tex("bake_oven_embers"))
                .put(TextureSlot.PARTICLE, clay);
        TextureMapping ovenLitTextures = ovenTextures.copyAndUpdate(FRONT, tex("bake_oven_front_lit")).copyAndUpdate(EMBERS, tex("bake_oven_embers_lit"));
        Identifier ovenModel = oven(false).create(oven, ovenTextures, blocks.modelOutput);
        Identifier ovenLit = oven(true).createWithSuffix(oven, "_lit", ovenLitTextures, blocks.modelOutput);
        litStates(blocks, oven, ovenModel, ovenLit);

        Block board = Kitchen.CUTTING_BOARD.get();
        Material wood = tex("cutting_board");
        TextureMapping boardTextures = new TextureMapping().put(BOARD, wood).put(BLADE, vanilla("iron_block"))
                .put(HANDLE, vanilla("stripped_dark_oak_log")).put(HERB, vanilla("moss_block")).put(CARROT, vanilla("orange_concrete"))
                .put(SALT, vanilla("calcite")).put(TextureSlot.PARTICLE, wood);
        Identifier boardModel = board().create(board, boardTextures, blocks.modelOutput);
        litStates(blocks, board, boardModel, boardModel);
        // der gedeckte Tisch (2.0) zeigt nur seine Speisen (client/kitchen/ServingRenderer)
        blocks.createParticleOnlyBlock(Kitchen.SERVED_DISH.get(), net.minecraft.world.level.block.Blocks.OAK_PLANKS);
    }

    /** Ausgehend und brennend, in alle vier Richtungen gedreht; der Gegenstand zeigt die kalte Kochstelle. */
    private static void litStates(BlockModelGenerators blocks, Block block, Identifier model, Identifier lit) {
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(KitchenStationBlock.LIT)
                        .select(false, BlockModelGenerators.plainVariant(model))
                        .select(true, BlockModelGenerators.plainVariant(lit)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(model));
    }

    /** Die Gerichte: flache Bilder (in der Hand plastisch). */
    static void registerItems(ItemModelGenerators items) {
        for (Dish dish : Dishes.all()) {
            ModModelProvider.flat(items, dish.item());
        }
    }

    private static Material vanilla(String name) {
        return new Material(Identifier.withDefaultNamespace("block/" + name));
    }
}
