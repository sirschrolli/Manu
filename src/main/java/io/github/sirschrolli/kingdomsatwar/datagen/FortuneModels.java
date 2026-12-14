package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.fortune.TarotCard;
import io.github.sirschrolli.kingdomsatwar.registry.Fortune;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Die Modelle der Wahrsagerin (3.6.1): die Kristallkugel – ein goldener Fuß (Platte, Hals, Schale), darin eine Kugel aus Glas in fünf
 * Lagen (von der Seite ein runder Umriss), in ihrer Mitte ein leuchtender Nebelkern – und die zwölf Tarotkarten als flache Gegenstände.
 * Wo eine Lage auf einer breiteren liegt, fehlt ihre Unterseite (sonst lägen zwei Flächen übereinander und flimmerten).
 */
final class FortuneModels {
    static final TextureSlot GLASS = TextureSlot.create("glass");
    static final TextureSlot MIST = TextureSlot.create("mist");
    static final TextureSlot STAND = TextureSlot.create("stand");

    private FortuneModels() {}

    static ModelTemplate ball() {
        ExtendedModelTemplateBuilder b = builder(GLASS, MIST, STAND);
        // der Fuß: Platte, Hals, Schale
        b.element(e -> box(e, 5, 0, 5, 11, 1, 11, all(STAND)));
        b.element(e -> box(e, 6.5f, 1, 6.5f, 9.5f, 3, 9.5f, all(STAND)));
        b.element(e -> box(e, 5.5f, 3, 5.5f, 10.5f, 4.5f, 10.5f, all(STAND)));
        // der Nebel in der Mitte (leuchtet)
        b.element(e -> box(e, 6, 6.8f, 6, 10, 10.2f, 10, all(MIST)).lightEmission(15).ambientOcclusion(false));
        // die Kugel in fünf Lagen: unten und oben schmal, in der Mitte breit
        Set<Direction> sides = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);
        layer(b, 6, 4.5f, 10, 5.5f, sides);
        layer(b, 5, 5.5f, 11, 6.5f, with(sides, Direction.DOWN));
        layer(b, 4, 6.5f, 12, 10.5f, with(with(sides, Direction.DOWN), Direction.UP));
        layer(b, 5, 10.5f, 11, 11.5f, with(sides, Direction.UP));
        layer(b, 6, 11.5f, 10, 12.5f, with(sides, Direction.UP));
        return b.build();
    }

    private static Set<Direction> with(Set<Direction> set, Direction extra) {
        Set<Direction> out = EnumSet.copyOf(set);
        out.add(extra);
        return out;
    }

    /** Eine Lage der Glaskugel (quadratisch, von lo bis hi in x und z) mit nur den angegebenen Seiten. */
    private static void layer(ExtendedModelTemplateBuilder b, float lo, float y1, float hi, float y2, Set<Direction> faces) {
        b.element(e -> {
            e.from(lo, y1, lo).to(hi, y2, hi).ambientOcclusion(false);
            for (Direction d : faces) {
                float[] uv = switch (d) {
                    case DOWN -> new float[] {lo, 16 - hi, hi, 16 - lo};
                    case UP -> new float[] {lo, lo, hi, hi};
                    case NORTH -> new float[] {16 - hi, 16 - y2, 16 - lo, 16 - y1};
                    case SOUTH -> new float[] {lo, 16 - y2, hi, 16 - y1};
                    case WEST -> new float[] {lo, 16 - y2, hi, 16 - y1};
                    case EAST -> new float[] {16 - hi, 16 - y2, 16 - lo, 16 - y1};
                };
                e.face(d, f -> f.uvs(uv[0], uv[1], uv[2], uv[3]).texture(GLASS));
            }
        });
    }

    static void register(BlockModelGenerators blocks) {
        TextureMapping textures = new TextureMapping().put(GLASS, tex("crystal_ball_glass")).put(MIST, tex("crystal_ball_mist"))
                .put(STAND, tex("crystal_ball_stand")).put(TextureSlot.PARTICLE, tex("crystal_ball_glass"));
        Block block = Fortune.CRYSTAL_BALL.get();
        Identifier model = ball().create(block, textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model)));
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(model));
    }

    static void registerItems(ItemModelGenerators items) {
        for (TarotCard card : TarotCard.values()) {
            items.generateFlatItem(Fortune.card(card).get(), ModelTemplates.FLAT_ITEM);
        }
        items.generateFlatItem(Fortune.FORTUNE_TELLER_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        // seit 3.6.3: der Priester
        items.generateFlatItem(io.github.sirschrolli.kingdomsatwar.registry.Cursed.PRIEST_SPAWN_EGG.get(), ModelTemplates.FLAT_ITEM);
        // seit 3.6.4: die Sternkarte
        items.generateFlatItem(io.github.sirschrolli.kingdomsatwar.registry.Starlore.STAR_CHART.get(), ModelTemplates.FLAT_ITEM);
    }
}
