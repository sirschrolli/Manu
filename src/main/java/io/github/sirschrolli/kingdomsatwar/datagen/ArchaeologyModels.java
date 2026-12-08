package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Archaeology;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ElementBuilder;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;
import org.jspecify.annotations.Nullable;

/**
 * Modelle der Archäologie (3.3.9):
 * <ul>
 *   <li><b>Krone der alten Könige</b> (Blick nach Norden): ein Reif aus altem Gold mit Wulst oben und unten, an jeder Seite eine Lilie,
 *   an den Ecken Zacken mit Perlen, auf dem Reif Rubine und Saphire, innen eine Kappe aus rotem Samt mit einem goldenen Reichsapfel.
 *   Aufgestellt dieses Modell; auf dem Kopf dasselbe, um den Scheitel gelegt (flacher, damit sie nicht wie ein Turm aufragt); im
 *   Inventar das Bild, sonst das plastische Bild (tools/relief_models.py).</li>
 *   <li><b>Statuette</b> (Blick nach Norden): ein Sockel, eine Königin im weißen Kleid mit buntem Gürtel und Halskragen, die Arme vor
 *   der Brust gekreuzt, ein gestreiftes Kopftuch in Lapis und Gold mit der Schlange über der Stirn – auch in der Hand und im Inventar
 *   als Figur (wie das goldene Idol).</li>
 *   <li>Die alte Münze, die Tontafeln, die vier Bruchstücke und das Spawn-Ei als Bilder (plastisch, wo sie in tools/relief_models.py
 *   stehen).</li>
 * </ul>
 */
final class ArchaeologyModels {
    private ArchaeologyModels() {}

    static final TextureSlot GOLD = TextureSlot.create("gold");
    static final TextureSlot VELVET = TextureSlot.create("velvet");
    static final TextureSlot RUBY = TextureSlot.create("ruby");
    static final TextureSlot SAPPHIRE = TextureSlot.create("sapphire");
    static final TextureSlot PEARL = TextureSlot.create("pearl");
    static final TextureSlot STONE = TextureSlot.create("stone");
    static final TextureSlot PAINT = TextureSlot.create("paint");
    static final TextureSlot SKIN = TextureSlot.create("skin");
    static final TextureSlot FACE = TextureSlot.create("face");

    /** Auf dem Kopf: so breit (je Pixel der Krone, in Einheiten des Kopfmodells) – der Reif liegt knapp außen um den Kopf. */
    static final float WORN_WIDTH = 1.408f;
    /** … so hoch (flacher als aufgestellt) … */
    static final float WORN_HEIGHT = 0.96f;
    /** … und hier beginnt der Reif (gut einen Pixel unter dem Scheitel). */
    static final float WORN_BASE = 12.16f;

    private static Material tex(String name) {
        return new Material(KingdomsAtWar.id("block/archaeology/" + name));
    }

    static void register(BlockModelGenerators blocks, ItemModelGenerators items) {
        crown(blocks, items);
        statuette(blocks);
        for (Item item : List.of(Archaeology.ANCIENT_COIN.get(), Archaeology.CLAY_TABLET.get(), Archaeology.CROWN_CIRCLET.get(),
                Archaeology.CROWN_SPIKE.get(), Archaeology.CROWN_GEM.get(), Archaeology.CROWN_LILY.get(), Archaeology.ARCHAEOLOGIST_SPAWN_EGG.get())) {
            ModModelProvider.flat(items, item);
        }
    }

    // =====================================================================================
    // Die Krone der alten Könige
    // =====================================================================================

    /** Ein Teil der Krone: {von x, y, z, bis x, y, z} in Pixeln des Blocks und das Material. */
    private record Part(float[] box, TextureSlot slot) {}

    /** Die Teile der Krone (Blick nach Norden, aufgestellt). */
    static List<Part> crownParts() {
        List<Part> parts = new ArrayList<>();
        // der Reif und die beiden Wülste
        parts.add(new Part(new float[] {3, 0, 3, 13, 3, 4}, GOLD));
        parts.add(new Part(new float[] {3, 0, 12, 13, 3, 13}, GOLD));
        parts.add(new Part(new float[] {3, 0, 4, 4, 3, 12}, GOLD));
        parts.add(new Part(new float[] {12, 0, 4, 13, 3, 12}, GOLD));
        for (float[] y : new float[][] {{0, 0.75f}, {2.25f, 3}}) {
            parts.add(new Part(new float[] {2.75f, y[0], 2.75f, 13.25f, y[1], 3.25f}, GOLD));
            parts.add(new Part(new float[] {2.75f, y[0], 12.75f, 13.25f, y[1], 13.25f}, GOLD));
            parts.add(new Part(new float[] {2.75f, y[0], 3.25f, 3.25f, y[1], 12.75f}, GOLD));
            parts.add(new Part(new float[] {12.75f, y[0], 3.25f, 13.25f, y[1], 12.75f}, GOLD));
        }
        // die Samtkappe mit dem Reichsapfel und einer Perle obenauf
        parts.add(new Part(new float[] {4, 0.5f, 4, 12, 4.5f, 12}, VELVET));
        parts.add(new Part(new float[] {5, 4.5f, 5, 11, 5.5f, 11}, VELVET));
        parts.add(new Part(new float[] {7, 5.5f, 7, 9, 7.5f, 9}, GOLD));
        parts.add(new Part(new float[] {7.5f, 7.5f, 7.5f, 8.5f, 8.5f, 8.5f}, PEARL));
        // an jeder Seite: die Lilie (Mittelblatt mit Spitze, zwei Seitenblätter) und die Steine auf dem Reif (vorn und hinten ein
        // großer Rubin, an den Seiten ein Saphir, daneben je zwei kleine Saphire bzw. Rubine)
        for (int side = 0; side < 4; side++) {
            TextureSlot big = side % 2 == 0 ? RUBY : SAPPHIRE;
            TextureSlot small = side % 2 == 0 ? SAPPHIRE : RUBY;
            parts.add(turned(new Part(new float[] {7, 3, 3, 9, 6.5f, 4}, GOLD), side));
            parts.add(turned(new Part(new float[] {7.5f, 6.5f, 3, 8.5f, 7.5f, 4}, GOLD), side));
            parts.add(turned(new Part(new float[] {5.5f, 3, 3, 6.75f, 5.25f, 4}, GOLD), side));
            parts.add(turned(new Part(new float[] {9.25f, 3, 3, 10.5f, 5.25f, 4}, GOLD), side));
            parts.add(turned(new Part(new float[] {7, 1, 2.5f, 9, 2, 3}, big), side));
            parts.add(turned(new Part(new float[] {4.5f, 1.125f, 2.625f, 5.5f, 1.875f, 3}, small), side));
            parts.add(turned(new Part(new float[] {10.5f, 1.125f, 2.625f, 11.5f, 1.875f, 3}, small), side));
            // die Zacke an der linken vorderen Ecke dieser Seite, mit einer Perle
            parts.add(turned(new Part(new float[] {3, 3, 3, 4, 5, 4}, GOLD), side));
            parts.add(turned(new Part(new float[] {3, 5, 3, 4, 6, 4}, PEARL), side));
        }
        return parts;
    }

    /** Dreht einen Teil um die Mitte des Blocks: 0 = Norden, 1 = Osten, 2 = Süden, 3 = Westen. */
    private static Part turned(Part part, int quarter) {
        float[] b = part.box();
        float x1 = b[0];
        float z1 = b[2];
        float x2 = b[3];
        float z2 = b[5];
        for (int q = 0; q < quarter; q++) {
            // eine Vierteldrehung im Uhrzeigersinn (von oben gesehen): Norden wird Osten – (x, z) → (16 − z, x)
            float nx1 = 16 - z2;
            float nx2 = 16 - z1;
            float nz1 = x1;
            float nz2 = x2;
            x1 = nx1;
            x2 = nx2;
            z1 = nz1;
            z2 = nz2;
        }
        return new Part(new float[] {x1, b[1], z1, x2, b[4], z2}, part.slot());
    }

    private static TextureMapping crownTextures() {
        return new TextureMapping().put(GOLD, tex("crown_gold")).put(VELVET, tex("crown_velvet")).put(RUBY, tex("crown_ruby"))
                .put(SAPPHIRE, tex("crown_sapphire")).put(PEARL, tex("crown_pearl")).put(TextureSlot.PARTICLE, tex("crown_gold"));
    }

    private static void crown(BlockModelGenerators blocks, ItemModelGenerators items) {
        Block crown = Archaeology.ANCIENT_CROWN.get();
        // aufgestellt
        ExtendedModelTemplateBuilder placed = BreweryModels.builder(GOLD, VELVET, RUBY, SAPPHIRE, PEARL);
        for (Part p : crownParts()) {
            placed.element(e -> part(e, p.box(), p.box(), d -> p.slot(), null, null));
        }
        Identifier model = placed.build().create(crown, crownTextures(), blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(crown, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));

        // auf dem Kopf: dieselben Teile, um den Scheitel gelegt (Kopfmitte bei 8, 8, 8 – das Gesicht schaut nach Norden)
        ExtendedModelTemplateBuilder worn = ExtendedModelTemplateBuilder.builder().requiredTextureSlot(TextureSlot.PARTICLE);
        for (TextureSlot slot : List.of(GOLD, VELVET, RUBY, SAPPHIRE, PEARL)) {
            worn.requiredTextureSlot(slot);
        }
        for (Part p : crownParts()) {
            float[] b = p.box();
            float[] at = {8 + (b[0] - 8) * WORN_WIDTH, WORN_BASE + b[1] * WORN_HEIGHT, 8 + (b[2] - 8) * WORN_WIDTH,
                    8 + (b[3] - 8) * WORN_WIDTH, WORN_BASE + b[4] * WORN_HEIGHT, 8 + (b[5] - 8) * WORN_WIDTH};
            worn.element(e -> part(e, at, b, d -> p.slot(), null, null));
        }
        Item item = crown.asItem();
        Identifier wornModel = worn.build().create(ModelLocationUtils.getModelLocation(item, "_worn"), crownTextures(), items.modelOutput);

        // im Inventar das Bild, auf dem Kopf die Krone, sonst (in der Hand, am Boden, im Rahmen) das plastische Bild
        var flat = ItemModelUtils.plainModel(items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        var relief = ItemModelUtils.plainModel(KingdomsAtWar.id("item/relief/ancient_crown"));
        items.itemModelOutput.accept(item, ItemModelUtils.select(new DisplayContext(), relief,
                        ItemModelUtils.when(ItemDisplayContext.GUI, flat), ItemModelUtils.when(ItemDisplayContext.HEAD, ItemModelUtils.plainModel(wornModel))),
                new ClientItem.Properties(true, false, 1.0f));
    }

    // =====================================================================================
    // Die Statuette
    // =====================================================================================

    private static void statuette(BlockModelGenerators blocks) {
        Block statuette = Archaeology.STATUETTE.get();
        ExtendedModelTemplateBuilder b = BreweryModels.builder(STONE, PAINT, SKIN, FACE, GOLD);
        Function<Direction, TextureSlot> stone = d -> STONE;
        Function<Direction, TextureSlot> paint = d -> PAINT;
        Function<Direction, TextureSlot> skin = d -> SKIN;
        // der Sockel, der Saum, das Kleid
        add(b, new float[] {4, 0, 4, 12, 2, 12}, stone);
        add(b, new float[] {5.5f, 2, 6, 10.5f, 3, 10}, stone);
        add(b, new float[] {6, 3, 6.5f, 10, 8, 9.5f}, stone);
        // der Gürtel, der Oberkörper, die Schultern, die gekreuzten Arme, der Halskragen
        add(b, new float[] {5.75f, 7.5f, 6.25f, 10.25f, 8.25f, 9.75f}, paint);
        add(b, new float[] {6, 8.25f, 6.5f, 10, 10.5f, 9.5f}, stone);
        add(b, new float[] {5.25f, 8.25f, 7, 6, 10.5f, 9}, skin);
        add(b, new float[] {10, 8.25f, 7, 10.75f, 10.5f, 9}, skin);
        add(b, new float[] {6, 8.75f, 5.75f, 10, 9.75f, 6.5f}, skin);
        add(b, new float[] {5.75f, 10.25f, 6.25f, 10.25f, 10.75f, 9.75f}, paint);
        // Hals und Kopf (vorn das Gesicht)
        add(b, new float[] {7.25f, 10.75f, 7.25f, 8.75f, 11, 8.75f}, skin);
        float[] head = {6.5f, 11, 6.5f, 9.5f, 14, 9.5f};
        b.element(e -> part(e, head, head, d -> d == Direction.NORTH ? FACE : SKIN, Direction.NORTH, new float[] {0, 0, 3, 3}));
        // das Kopftuch: oben, die Seiten über die Schultern, hinten; die Schlange über der Stirn
        add(b, new float[] {6.25f, 13.75f, 6.25f, 9.75f, 14.5f, 9.75f}, paint);
        add(b, new float[] {6, 10.25f, 6.75f, 6.5f, 14, 8.75f}, paint);
        add(b, new float[] {9.5f, 10.25f, 6.75f, 10, 14, 8.75f}, paint);
        add(b, new float[] {6.25f, 10.5f, 9.5f, 9.75f, 14, 9.9f}, paint);
        add(b, new float[] {7.75f, 13.25f, 6.25f, 8.25f, 14.25f, 6.5f}, d -> GOLD);
        // wie das goldene Idol: im Inventar leicht gedreht (das Gesicht nach vorn), in der Hand aufrecht
        b.transform(ItemDisplayContext.GUI, t -> t.rotation(25, 200, 0).translation(0, 0.5f, 0).scale(0.95f));
        b.transform(ItemDisplayContext.GROUND, t -> t.rotation(0, 0, 0).translation(0, 3, 0).scale(0.5f));
        b.transform(ItemDisplayContext.FIXED, t -> t.rotation(0, 180, 0).translation(0, 0, 0).scale(0.9f));
        b.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(75, 0, 0).translation(0, 2.0f, 3.5f).scale(0.6f));
        b.transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(75, 0, 0).translation(0, 2.0f, 3.5f).scale(0.6f));
        // (aus den eigenen Augen etwas kleiner als das Idol: sonst füllte ihr Kopf die halbe Seite)
        b.transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(0, 200, 0).translation(0, 4.0f, 0).scale(0.5f));
        b.transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(0, 160, 0).translation(0, 4.0f, 0).scale(0.5f));
        TextureMapping textures = new TextureMapping().put(STONE, tex("statuette_stone")).put(PAINT, tex("statuette_paint"))
                .put(SKIN, tex("statuette_skin")).put(FACE, tex("statuette_face")).put(GOLD, tex("crown_gold"))
                .put(TextureSlot.PARTICLE, tex("statuette_stone"));
        Identifier model = b.build().create(statuette, textures, blocks.modelOutput);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(statuette, BlockModelGenerators.plainVariant(model))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.itemModelOutput.accept(statuette.asItem(), ItemModelUtils.plainModel(model));
    }

    private static void add(ExtendedModelTemplateBuilder b, float[] box, Function<Direction, TextureSlot> slot) {
        b.element(e -> part(e, box, box, slot, null, null));
    }

    // =====================================================================================
    // Quader
    // =====================================================================================

    /**
     * Ein Quader bei {@code at} ({von x, y, z, bis x, y, z}); jede Seite zeigt die Textur, wie {@link BreweryModels#box} sie für
     * einen Quader bei {@code uv} zeigen würde (so sieht die Krone auf dem Kopf genauso aus wie aufgestellt). Die Seite
     * {@code special} (falls angegeben) zeigt stattdessen den Ausschnitt {@code specialUv}.
     */
    private static ElementBuilder part(ElementBuilder e, float[] at, float[] uv, Function<Direction, TextureSlot> slot,
            @Nullable Direction special, float @Nullable [] specialUv) {
        float x1 = uv[0];
        float y1 = uv[1];
        float z1 = uv[2];
        float x2 = uv[3];
        float y2 = uv[4];
        float z2 = uv[5];
        return e.from(at[0], at[1], at[2]).to(at[3], at[4], at[5]).allFaces((direction, face) -> {
            face.texture(slot.apply(direction));
            if (direction == special && specialUv != null) {
                face.uvs(specialUv[0], specialUv[1], specialUv[2], specialUv[3]);
                return;
            }
            float[] r = switch (direction) {
                case DOWN -> new float[] {x1, 16 - z2, x2, 16 - z1};
                case UP -> new float[] {x1, z1, x2, z2};
                case NORTH -> new float[] {16 - x2, 16 - y2, 16 - x1, 16 - y1};
                case SOUTH -> new float[] {x1, 16 - y2, x2, 16 - y1};
                case WEST -> new float[] {z1, 16 - y2, z2, 16 - y1};
                case EAST -> new float[] {16 - z2, 16 - y2, 16 - z1, 16 - y1};
            };
            float[] u = BreweryModels.fit(r[0], r[2]);
            float[] v = BreweryModels.fit(r[1], r[3]);
            face.uvs(u[0], v[0], u[1], v[1]);
        });
    }
}
