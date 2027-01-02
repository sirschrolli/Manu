package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.iridia.ScaleBladeRenderer;
import io.github.sirschrolli.kingdomsatwar.iridia.LittleIridia;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.SelectItemModel;
import net.minecraft.client.renderer.item.properties.select.CustomModelDataProperty;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/** Iridias Beute (seit 2.0): die Klinge in der Hand als Netz (siehe {@link ScaleBladeRenderer}), die kleine Raupe im Bild dessen, was sie gerade ist. */
final class IridiaModels {
    private IridiaModels() {}

    static void register(ItemModelGenerators items) {
        ModModelProvider.flat(items, Iridia.SCALE.get());
        ModModelProvider.flat(items, Iridia.WINGS.get());
        blade(items);
        little(items);
    }

    private static void blade(ItemModelGenerators items) {
        float lying = 0.52f;
        float off = 13.0f * lying * 0.7071f;
        ExtendedModelTemplateBuilder b = ExtendedModelTemplateBuilder.builder().requiredTextureSlot(TextureSlot.PARTICLE).guiLight(UnbakedModel.GuiLight.FRONT)
                .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(-10, 180, 0).translation(0, -2, 1))
                .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(-10, 180, 0).translation(0, -2, 1))
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(-25, 180, 0).translation(1.1f, 1.5f, 0).scale(0.55f))
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(-25, 180, 0).translation(1.1f, 1.5f, 0).scale(0.55f))
                .transform(ItemDisplayContext.GROUND, t -> t.rotation(0, 90, -45).translation(-off, 4 - off, 0).scale(lying))
                .transform(ItemDisplayContext.FIXED, t -> t.rotation(0, 90, -45).translation(off, -off, 0).scale(lying))
                .transform(ItemDisplayContext.ON_SHELF, t -> t.rotation(0, 90, -45).translation(off, -off, 0).scale(lying));
        Item item = Iridia.BLADE.get();
        TextureMapping textures = new TextureMapping().put(TextureSlot.PARTICLE, new Material(KingdomsAtWar.id("item/iridia_blade")));
        Identifier base = b.build().create(ModelLocationUtils.getModelLocation(item, "_base"), textures, items.modelOutput);
        var flat = ItemModelUtils.plainModel(items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        items.itemModelOutput.accept(item, ItemModelUtils.select(new DisplayContext(), ItemModelUtils.specialModel(base, new ScaleBladeRenderer.Unbaked()),
                ItemModelUtils.when(List.of(ItemDisplayContext.GUI), flat)), new ClientItem.Properties(true, false, 1.0f));
    }

    /** Ei, Raupe, Puppe und der Falter in jeder Farbe: Das Bild folgt dem ersten Wort in {@code custom_model_data}. */
    private static void little(ItemModelGenerators items) {
        Item item = Iridia.LITTLE.get();
        List<SelectItemModel.SwitchCase<String>> cases = new ArrayList<>();
        List<String> looks = new ArrayList<>(List.of("caterpillar", "chrysalis"));
        looks.addAll(LittleIridia.TINTS);
        for (String look : looks) {
            cases.add(ItemModelUtils.when(look, picture(items, item, look)));
        }
        items.itemModelOutput.accept(item, ItemModelUtils.select(new CustomModelDataProperty(0), picture(items, item, "egg"), cases));
    }

    private static ItemModel.Unbaked picture(ItemModelGenerators items, Item item, String look) {
        return ItemModelUtils.plainModel(items.createFlatItemModel(item, "_" + look, ModelTemplates.FLAT_ITEM));
    }
}
