package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.nest.CocoonBlock;
import io.github.sirschrolli.kingdomsatwar.nest.SpiderEggsBlock;
import io.github.sirschrolli.kingdomsatwar.registry.NestGear;
import java.util.Map;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle des Spinnennests (3.3.4): der Seidenblock (ein Würfel), das Gelege – sieben runde Eier verschiedener Größe auf einem
 * Gespinst, geschlüpft nur noch die unteren Schalenhälften mit offenem Inneren, ein paar Splitter und das zerrissene Netz – und der
 * Kokon, hängend (oben breit wie Schultern, unten schmal, an einem Faden) oder liegend (für die Achse Z gedreht).
 *
 * <p>Die Eier greifen genau die Kacheln des Eierbilds, die {@code tools/nest_textures.py} zeichnet ({@link #TILES}): jede Seite eines
 * Eis zeigt ein ganzes, rund schattiertes Ei – so wirken die Würfel rund.
 */
final class NestModels {
    private NestModels() {}

    static final TextureSlot EGG = TextureSlot.create("egg");
    static final TextureSlot WEB = TextureSlot.create("web");
    static final TextureSlot SILK = TextureSlot.create("silk");

    /** Kachel im Eierbild: links oben (x, y) und Kantenlänge – wie {@code EGG_TILES} in tools/nest_textures.py. */
    private record Tile(int x, int y, int size) {}

    private static final Map<String, Tile> TILES = Map.ofEntries(
            Map.entry("egg3", new Tile(0, 0, 3)), Map.entry("egg3b", new Tile(3, 0, 3)), Map.entry("egg4", new Tile(6, 0, 4)),
            Map.entry("egg4b", new Tile(10, 0, 4)), Map.entry("egg5", new Tile(0, 4, 5)), Map.entry("egg5b", new Tile(5, 4, 5)),
            Map.entry("wall5", new Tile(10, 4, 5)), Map.entry("open5", new Tile(0, 9, 5)), Map.entry("open4", new Tile(5, 9, 4)),
            Map.entry("wall4", new Tile(9, 9, 4)), Map.entry("open3", new Tile(13, 9, 3)), Map.entry("wall3", new Tile(13, 12, 3)));

    /** Ein ganzes Ei: ein Würfel der Kantenlänge der Kachel, jede Seite die ganze Kachel. */
    private static void egg(ExtendedModelTemplateBuilder b, float x, float y, float z, String tile) {
        Tile t = TILES.get(tile);
        int s = t.size();
        b.element(e -> e.from(x, y, z).to(x + s, y + s, z + s).allFaces((direction, face) -> face.uvs(t.x(), t.y(), t.x() + s, t.y() + s)
                .texture(EGG)));
    }

    /** Eine leere Schale: die untere Hälfte des Eis ({@code height} hoch), oben offen, der Rand gezackt. */
    private static void shell(ExtendedModelTemplateBuilder b, float x, float z, int size, int height) {
        Tile wall = TILES.get("wall" + size);
        Tile open = TILES.get("open" + size);
        b.element(e -> e.from(x, 0, z).to(x + size, height, z + size).allFaces((direction, face) -> {
            switch (direction) {
                case UP -> face.uvs(open.x(), open.y(), open.x() + size, open.y() + size);
                case DOWN -> face.uvs(wall.x(), wall.y(), wall.x() + size, wall.y() + size);
                default -> face.uvs(wall.x(), wall.y(), wall.x() + size, wall.y() + height);
            }
            face.texture(EGG);
        }));
    }

    /** Das Gespinst flach auf dem Boden unter dem Gelege. */
    private static void web(ExtendedModelTemplateBuilder b) {
        b.element(e -> e.from(0.5f, 0.05f, 0.5f).to(15.5f, 0.05f, 15.5f).face(Direction.UP, f -> f.uvs(0.5f, 0.5f, 15.5f, 15.5f).texture(WEB)));
    }

    static ModelTemplate eggs() {
        ExtendedModelTemplateBuilder b = builder(EGG, WEB);
        web(b);
        egg(b, 3, 0, 3, "egg4");
        egg(b, 8, 0, 3, "egg4b");
        egg(b, 4, 0, 8, "egg5");
        egg(b, 10, 0, 9, "egg3");
        egg(b, 2, 0, 9, "egg3b");
        egg(b, 9, 3, 6, "egg3b");
        egg(b, 6, 4, 5, "egg4");
        return b.build();
    }

    static ModelTemplate hatched() {
        ExtendedModelTemplateBuilder b = builder(EGG, WEB);
        web(b);
        shell(b, 3, 3, 4, 2);
        shell(b, 8, 3, 4, 2);
        shell(b, 4, 8, 5, 3);
        shell(b, 10, 9, 3, 2);
        shell(b, 2, 9, 3, 2);
        // ein paar Splitter
        Tile egg = TILES.get("egg4");
        for (float[] bit : new float[][] {{12.5f, 6.5f}, {6.5f, 13.5f}, {1.5f, 6.5f}}) {
            b.element(e -> e.from(bit[0], 0, bit[1]).to(bit[0] + 1, 0.5f, bit[1] + 1).allFaces((direction, face) -> face
                    .uvs(egg.x() + 1, egg.y() + 1, egg.x() + 2, egg.y() + 2).texture(EGG)));
        }
        return b.build();
    }

    /** Der hängende Kokon: oben breit wie Schultern, unten schmal, oben am Faden. */
    static ModelTemplate hanging() {
        ExtendedModelTemplateBuilder b = builder(SILK);
        b.element(e -> box(e, 4.5f, 7, 4.5f, 11.5f, 13, 11.5f, d -> SILK));
        b.element(e -> box(e, 5, 2, 5, 11, 7, 11, d -> SILK));
        b.element(e -> box(e, 6, 1, 6, 10, 2, 10, d -> SILK));
        b.element(e -> box(e, 5.5f, 13, 5.5f, 10.5f, 15, 10.5f, d -> SILK));
        b.element(e -> box(e, 7.5f, 15, 7.5f, 8.5f, 16, 8.5f, d -> SILK));
        return b.build();
    }

    /** Der liegende Kokon längs der Achse X (die Wicklungen laufen quer: das Bild ist um 90 Grad gedreht). */
    static ModelTemplate lying() {
        ExtendedModelTemplateBuilder b = builder(SILK);
        b.element(e -> box(e, 3, 0, 4.5f, 9, 7, 11.5f, d -> SILK));
        b.element(e -> box(e, 9, 0, 5, 14, 6, 11, d -> SILK));
        b.element(e -> box(e, 14, 0, 6, 15, 4, 10, d -> SILK));
        b.element(e -> box(e, 1, 0, 5.5f, 3, 5, 10.5f, d -> SILK));
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        blocks.createTrivialCube(NestGear.SILK_BLOCK.get());

        Block eggs = NestGear.SPIDER_EGGS.get();
        Identifier whole = eggs().create(eggs, new TextureMapping().put(EGG, tex("nest/spider_egg")).put(WEB, tex("nest/egg_silk"))
                .put(TextureSlot.PARTICLE, tex("nest/spider_egg")), blocks.modelOutput);
        Identifier broken = hatched().createWithSuffix(eggs, "_hatched", new TextureMapping().put(EGG, tex("nest/spider_egg"))
                .put(WEB, tex("nest/egg_silk_torn")).put(TextureSlot.PARTICLE, tex("nest/spider_egg")), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(eggs).with(PropertyDispatch.initial(SpiderEggsBlock.HATCHED)
                .select(false, BlockModelGenerators.plainVariant(whole)).select(true, BlockModelGenerators.plainVariant(broken))));
        blocks.itemModelOutput.accept(eggs.asItem(), ItemModelUtils.plainModel(whole));

        Block cocoon = NestGear.SILK_COCOON.get();
        Identifier hangingModel = hanging().create(cocoon, new TextureMapping().put(SILK, tex("nest/cocoon"))
                .put(TextureSlot.PARTICLE, tex("nest/cocoon")), blocks.modelOutput);
        Identifier lyingModel = lying().createWithSuffix(cocoon, "_lying", new TextureMapping().put(SILK, tex("nest/cocoon_lying"))
                .put(TextureSlot.PARTICLE, tex("nest/cocoon")), blocks.modelOutput);
        MultiVariant hangingPlain = BlockModelGenerators.plainVariant(hangingModel);
        MultiVariant lyingPlain = BlockModelGenerators.plainVariant(lyingModel);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(cocoon).with(PropertyDispatch.initial(CocoonBlock.HANGING, CocoonBlock.AXIS)
                .select(true, Direction.Axis.X, hangingPlain)
                .select(true, Direction.Axis.Z, hangingPlain)
                .select(false, Direction.Axis.X, lyingPlain)
                .select(false, Direction.Axis.Z, lyingPlain.with(BlockModelGenerators.Y_ROT_90))));
        blocks.itemModelOutput.accept(cocoon.asItem(), ItemModelUtils.plainModel(hangingModel));
    }
}
