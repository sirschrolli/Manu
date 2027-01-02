package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creator.CreatorWareRenderer;
import io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks;
import java.util.List;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Himmelsspeer, Lichtklinge, Weltkugel und die Rüstung des Schöpfers (seit 2.0): im Inventar das Bild, sonst das Netz, das {@link CreatorWareRenderer} zeichnet. Seine Mitte ist die Faust, die
 * Spitze zeigt nach oben; hier steht nur, wie es in Hand, Rahmen und am Boden liegt.
 */
final class CreatorWareModels {
    private CreatorWareModels() {}

    static void register(ItemModelGenerators items) {
        weapon(items, CreatorBlocks.HEAVEN_SPEAR.get(), "heaven_spear", "himmelsspeer", 5.2f, 0.40f);
        weapon(items, CreatorBlocks.LIGHT_BLADE.get(), "light_blade", "lichtklinge", 12.0f, 0.62f);
        orb(items);
        armour(items, CreatorBlocks.CREATOR_DIADEM.get(), "creator_diadem", "head", 0.62f);
        armour(items, CreatorBlocks.CREATOR_CUIRASS.get(), "creator_cuirass", "chest", 0.50f);
        armour(items, CreatorBlocks.CREATOR_KILT.get(), "creator_kilt", "legs", 0.80f);
        armour(items, CreatorBlocks.CREATOR_GREAVES.get(), "creator_greaves", "feet", 0.90f);
    }

    /** Ein Teil der Rüstung: am Boden, im Rahmen und in der Hand so, wie es am Leib sitzt ({@code size}: sein Maßstab im Rahmen). */
    private static void armour(ItemModelGenerators items, Item item, String name, String piece, float size) {
        ExtendedModelTemplateBuilder b = ExtendedModelTemplateBuilder.builder().requiredTextureSlot(TextureSlot.PARTICLE).guiLight(UnbakedModel.GuiLight.FRONT)
                .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(90, 0, 0).translation(0, 5, 2).scale(size * 0.62f))
                .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(90, 0, 0).translation(0, 5, 2).scale(size * 0.62f))
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(8, 24, 0).translation(-1, 4.5f, 0).scale(size * 0.72f))
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(8, 24, 0).translation(-1, 4.5f, 0).scale(size * 0.72f))
                .transform(ItemDisplayContext.GROUND, t -> t.translation(0, 4, 0).scale(size * 0.80f))
                .transform(ItemDisplayContext.FIXED, t -> t.scale(size))
                .transform(ItemDisplayContext.ON_SHELF, t -> t.scale(size));
        finish(items, item, name, new CreatorWareRenderer.Unbaked("ruestung", piece), b, false);
    }

    /** {@code middle}: So weit über der Faust liegt seine Mitte (Modelleinheiten); {@code lying}: sein Maßstab im Rahmen und am Boden. */
    private static void weapon(ItemModelGenerators items, Item item, String name, String mesh, float middle, float lying) {
        float off = middle * lying * 0.7071f;
        ExtendedModelTemplateBuilder b = ExtendedModelTemplateBuilder.builder().requiredTextureSlot(TextureSlot.PARTICLE).guiLight(UnbakedModel.GuiLight.FRONT)
                .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(-10, 180, 0).translation(0, -2, 1))
                .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(-10, 180, 0).translation(0, -2, 1))
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(-25, 180, 0).translation(1.1f, 1.5f, 0).scale(0.55f))
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(-25, 180, 0).translation(1.1f, 1.5f, 0).scale(0.55f))
                .transform(ItemDisplayContext.GROUND, t -> t.rotation(0, 0, -45).translation(-off, 4 - off, 0).scale(lying))
                .transform(ItemDisplayContext.FIXED, t -> t.rotation(0, 180, -45).translation(off, -off, 0).scale(lying))
                .transform(ItemDisplayContext.ON_SHELF, t -> t.rotation(0, 180, -45).translation(off, -off, 0).scale(lying));
        finish(items, item, name, new CreatorWareRenderer.Unbaked(mesh, ""), b, true);
    }

    private static void orb(ItemModelGenerators items) {
        ExtendedModelTemplateBuilder b = ExtendedModelTemplateBuilder.builder().requiredTextureSlot(TextureSlot.PARTICLE).guiLight(UnbakedModel.GuiLight.FRONT)
                .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(90, 0, 0).translation(0, 5, 2).scale(0.46f))
                .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(90, 0, 0).translation(0, 5, 2).scale(0.46f))
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(12, 0, 0).translation(-1, 5, 0).scale(0.42f))
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(12, 0, 0).translation(-1, 5, 0).scale(0.42f))
                .transform(ItemDisplayContext.GROUND, t -> t.translation(0, 4, 0).scale(0.36f))
                .transform(ItemDisplayContext.FIXED, t -> t.rotation(0, 180, 0).scale(0.42f))
                .transform(ItemDisplayContext.ON_SHELF, t -> t.rotation(0, 180, 0).scale(0.46f))
                .transform(ItemDisplayContext.HEAD, t -> t.translation(0, 14, 0).scale(0.8f));
        finish(items, CreatorBlocks.WORLD_ORB.get(), "world_orb", new CreatorWareRenderer.Unbaked("weltkugel", ""), b, false);
    }

    private static void finish(ItemModelGenerators items, Item item, String name, CreatorWareRenderer.Unbaked picture, ExtendedModelTemplateBuilder builder, boolean swaps) {
        TextureMapping textures = new TextureMapping().put(TextureSlot.PARTICLE, new Material(KingdomsAtWar.id("item/" + name)));
        Identifier base = builder.build().create(ModelLocationUtils.getModelLocation(item, "_base"), textures, items.modelOutput);
        var flat = ItemModelUtils.plainModel(items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        items.itemModelOutput.accept(item, ItemModelUtils.select(new DisplayContext(), ItemModelUtils.specialModel(base, picture),
                ItemModelUtils.when(List.of(ItemDisplayContext.GUI), flat)), new ClientItem.Properties(swaps, false, 1.0f));
    }
}
