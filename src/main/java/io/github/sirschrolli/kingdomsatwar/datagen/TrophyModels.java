package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.fishing.AnglerTrophyBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Angling;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der Angelpokale (3.7.8), mit Blick nach Norden und über den Blockzustand gedreht: ein Sockel aus dunklem Holz mit einem
 * Schild vorn und einem Rand aus Metall, darauf Fuß, Schaft mit Knauf und der Kelch mit zwei Henkeln, innen dunkel; aus dem Kelch springt
 * ein Fisch (von vorn im Profil, den Kopf schräg nach oben). Alles Metall ist Gold, Silber oder Bronze.
 */
final class TrophyModels {
    static final TextureSlot METAL = TextureSlot.create("metal");
    static final TextureSlot INSIDE = TextureSlot.create("inside");
    static final TextureSlot PLINTH = TextureSlot.create("plinth");

    /** So schräg springt der Fisch (Grad um die z-Achse; der Kopf geht nach oben). */
    static final float LEAP = 32.0f;

    private TrophyModels() {}

    private static void el(ExtendedModelTemplateBuilder b, float x1, float y1, float z1, float x2, float y2, float z2, TextureSlot slot) {
        b.element(e -> box(e, x1, y1, z1, x2, y2, z2, all(slot)));
    }

    /** Ein Teil des Fischs: um den Mittelpunkt des Fischs gedreht, so dass er schräg aus dem Kelch springt. */
    private static void fish(ExtendedModelTemplateBuilder b, float x1, float y1, float z1, float x2, float y2, float z2, TextureSlot slot) {
        b.element(e -> box(e, x1, y1, z1, x2, y2, z2, all(slot)).rotation(r -> r.origin(8.0f, 15.0f, 8.0f).singleAxis(Direction.Axis.Z, LEAP)));
    }

    private static ExtendedModelTemplateBuilder trophyBuilder() {
        ExtendedModelTemplateBuilder b = builder(METAL, INSIDE, PLINTH);
        // der Sockel, oben ein Rand aus Metall, vorn ein Schild
        el(b, 3, 0, 3, 13, 3, 13, PLINTH);
        el(b, 3.5f, 3, 3.5f, 12.5f, 3.5f, 12.5f, METAL);
        el(b, 5.5f, 0.75f, 2.75f, 10.5f, 2.25f, 3, METAL);
        // Fuß, Schaft und Knauf
        el(b, 5.5f, 3.5f, 5.5f, 10.5f, 4.5f, 10.5f, METAL);
        el(b, 6.5f, 4.5f, 6.5f, 9.5f, 5, 9.5f, METAL);
        el(b, 7.25f, 5, 7.25f, 8.75f, 8, 8.75f, METAL);
        el(b, 6.75f, 6, 6.75f, 9.25f, 7, 9.25f, METAL);
        // der Kelch: unten schmal, oben weit, mit einem Rand; innen dunkel
        el(b, 6.5f, 8, 6.5f, 9.5f, 8.75f, 9.5f, METAL);
        el(b, 5.5f, 8.75f, 5.5f, 10.5f, 10.25f, 10.5f, METAL);
        el(b, 4.75f, 10.25f, 4.75f, 11.25f, 12.5f, 11.25f, METAL);
        el(b, 4.25f, 12.5f, 4.25f, 11.75f, 13.25f, 11.75f, METAL);
        el(b, 5, 12.75f, 5, 11, 13.3f, 11, INSIDE);
        // die beiden Henkel (links und rechts)
        el(b, 11.25f, 11.75f, 7.5f, 12.75f, 12.5f, 8.5f, METAL);
        el(b, 12.75f, 9.75f, 7.5f, 13.5f, 12.5f, 8.5f, METAL);
        el(b, 10.5f, 9.75f, 7.5f, 12.75f, 10.5f, 8.5f, METAL);
        el(b, 3.25f, 11.75f, 7.5f, 4.75f, 12.5f, 8.5f, METAL);
        el(b, 2.5f, 9.75f, 7.5f, 3.25f, 12.5f, 8.5f, METAL);
        el(b, 3.25f, 9.75f, 7.5f, 5.5f, 10.5f, 8.5f, METAL);
        // der Fisch springt aus dem Kelch: Rumpf, Kopf, Schwanzstiel und Schwanzflosse, Rückenflosse, Auge
        fish(b, 5.5f, 13.75f, 7.25f, 10.5f, 16.25f, 8.75f, METAL);
        fish(b, 10.5f, 14.1f, 7.45f, 11.9f, 15.9f, 8.55f, METAL);
        fish(b, 4.4f, 14.35f, 7.6f, 5.5f, 15.65f, 8.4f, METAL);
        fish(b, 2.9f, 13.4f, 7.75f, 4.4f, 16.6f, 8.25f, METAL);
        fish(b, 6.75f, 16.25f, 7.8f, 9.0f, 17.1f, 8.2f, METAL);
        fish(b, 10.3f, 15.2f, 7.35f, 10.9f, 15.8f, 8.65f, INSIDE);
        return b;
    }

    static ModelTemplate trophy() {
        return trophyBuilder().build();
    }

    /** Der Pokal im Inventar und in der Hand (er ist mit dem Fisch höher als ein Block). */
    static ModelTemplate trophyItem() {
        return trophyBuilder()
                .transform(ItemDisplayContext.GUI, t -> t.rotation(25, 210, 0).translation(0, -1.1f, 0).scale(0.72f))
                .transform(ItemDisplayContext.GROUND, t -> t.translation(0, 3, 0).scale(0.3f))
                .transform(ItemDisplayContext.FIXED, t -> t.rotation(0, 180, 0).translation(0, -1, 0).scale(0.55f))
                .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(75, 45, 0).translation(0, 2.5f, 0).scale(0.375f))
                .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(75, 45, 0).translation(0, 2.5f, 0).scale(0.375f))
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(0, 45, 0).translation(0, 3.25f, 0).scale(0.3f))
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(0, 225, 0).translation(0, 3.25f, 0).scale(0.3f))
                .build();
    }

    static void register(BlockModelGenerators blocks) {
        String[] metals = {"gold", "silver", "bronze"};
        var trophies = Angling.trophies();
        for (int i = 0; i < trophies.size(); i++) {
            AnglerTrophyBlock trophy = trophies.get(i).get();
            TextureMapping mapping = new TextureMapping().put(METAL, tex("angler_trophy_" + metals[i]))
                    .put(INSIDE, tex("angler_trophy_" + metals[i] + "_dark")).put(PLINTH, tex("angler_trophy_plinth"))
                    .put(TextureSlot.PARTICLE, tex("angler_trophy_" + metals[i]));
            Identifier model = trophy().create(trophy, mapping, blocks.modelOutput);
            blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(trophy, BlockModelGenerators.plainVariant(model))
                    .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
            Identifier item = trophyItem().createWithSuffix(trophy, "_item", mapping, blocks.modelOutput);
            blocks.itemModelOutput.accept(trophy.asItem(), ItemModelUtils.plainModel(item));
        }
    }
}
