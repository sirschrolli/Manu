package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.registry.Runes;
import io.github.sirschrolli.kingdomsatwar.rune.Rune;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ItemModelUtils;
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
 * Das Modell der Runenschmiede (3.6.0): ein Zwergenamboss aus Tiefenschiefer – Sockel, Hals und eine schwere Platte mit Goldkanten.
 * Auf der Platte glimmt der Runenkreis, am Hals je Seite eine Raute (beides als leuchtende Schicht darüber); auf der Platte liegen
 * Hammer und Meißel. Blick nach Norden; die Platte liegt quer (Ost–West). Die Seiten teilen sich ein Bild in Bändern: Zeilen 2–6
 * die Platte, 7–12 der Hals, 13–15 der Sockel.
 */
final class RuneModels {
    static final TextureSlot TOP = TextureSlot.create("top");
    static final TextureSlot TOP_GLOW = TextureSlot.create("top_glow");
    static final TextureSlot SIDE = TextureSlot.create("side");
    static final TextureSlot SIDE_GLOW = TextureSlot.create("side_glow");
    static final TextureSlot BASE = TextureSlot.create("base");
    static final TextureSlot HANDLE = TextureSlot.create("handle");
    static final TextureSlot IRON = TextureSlot.create("iron");

    private RuneModels() {}

    static ModelTemplate forge() {
        ExtendedModelTemplateBuilder b = builder(TOP, TOP_GLOW, SIDE, SIDE_GLOW, BASE, HANDLE, IRON);
        // Sockel, Hals, Platte
        b.element(e -> box(e, 1, 0, 2, 15, 3, 14, d -> d.getAxis() == Direction.Axis.Y ? BASE : SIDE));
        b.element(e -> box(e, 3, 3, 4, 13, 9, 12, d -> d.getAxis() == Direction.Axis.Y ? BASE : SIDE));
        b.element(e -> box(e, 0, 9, 2, 16, 14, 14, d -> d == Direction.UP ? TOP : d == Direction.DOWN ? BASE : SIDE));
        // der glimmende Runenkreis auf der Platte und die Rauten am Hals
        b.element(e -> e.from(0, 14.02f, 2).to(16, 14.02f, 14).lightEmission(15).ambientOcclusion(false)
                .face(Direction.UP, f -> f.uvs(0, 2, 16, 14).texture(TOP_GLOW)));
        b.element(e -> e.from(2.98f, 3, 3.98f).to(13.02f, 9, 12.02f).lightEmission(15).ambientOcclusion(false)
                .face(Direction.NORTH, f -> f.uvs(2.98f, 7, 13.02f, 13).texture(SIDE_GLOW))
                .face(Direction.SOUTH, f -> f.uvs(2.98f, 7, 13.02f, 13).texture(SIDE_GLOW))
                .face(Direction.WEST, f -> f.uvs(3.98f, 7, 12.02f, 13).texture(SIDE_GLOW))
                .face(Direction.EAST, f -> f.uvs(3.98f, 7, 12.02f, 13).texture(SIDE_GLOW)));
        // der Hammer am südlichen Rand, der Meißel am nördlichen
        b.element(e -> box(e, 1.5f, 14, 12.4f, 8, 14.8f, 13.2f, all(HANDLE)));
        b.element(e -> box(e, 8, 14, 11.6f, 10.4f, 15.8f, 14, all(IRON)));
        b.element(e -> box(e, 9.5f, 14, 2.6f, 14, 14.5f, 3.2f, all(IRON)));
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        Material base = new Material(Identifier.withDefaultNamespace("block/polished_deepslate"));
        TextureMapping textures = new TextureMapping().put(TOP, tex("rune_forge_top")).put(TOP_GLOW, tex("rune_forge_top_glow"))
                .put(SIDE, tex("rune_forge_side")).put(SIDE_GLOW, tex("rune_forge_side_glow")).put(BASE, base)
                .put(HANDLE, new Material(Identifier.withDefaultNamespace("block/stripped_dark_oak_log")))
                .put(IRON, new Material(Identifier.withDefaultNamespace("block/iron_block"))).put(TextureSlot.PARTICLE, base);
        Block block = Runes.RUNE_FORGE.get();
        Identifier model = forge().create(block, textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(model));
    }

    static void registerItems(ItemModelGenerators items) {
        items.generateFlatItem(Runes.BLANK.get(), ModelTemplates.FLAT_ITEM);
        for (Rune rune : Rune.values()) {
            items.generateFlatItem(Runes.stone(rune).get(), ModelTemplates.FLAT_ITEM);
        }
    }
}
