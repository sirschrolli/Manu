package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.registry.HeroArms;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.properties.numeric.UseDuration;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle der neuen Waffen von 2.0: Rapier, Kampfstab, Blasrohr, Donnerbüchse und alles aus Drachenknochen – im Inventar ein Bild (aus dem Modell selbst
 * gezeichnet), in der Hand plastisch, was glüht, leuchtet. Die Teile kommen aus {@link HeroWeaponShapes} (tools/kampf_waffen.py).
 */
final class HeroWeaponModels {
    private HeroWeaponModels() {}

    static void register(ItemModelGenerators items) {
        MonsterGearModels.weapon(items, HeroArms.STEEL_RAPIER.get(), "steel_rapier", HeroWeaponShapes.STEEL_RAPIER, 0.62f, 1.0f);
        MonsterGearModels.weapon(items, HeroArms.BATTLE_STAFF.get(), "battle_staff", HeroWeaponShapes.BATTLE_STAFF, 0.5f, 3.0f, 0.0f, MonsterGearModels.Held.SWORD);
        MonsterGearModels.weapon(items, HeroArms.BLOWGUN.get(), "blowgun", HeroWeaponShapes.BLOWGUN, 0.6f, 1.5f);
        MonsterGearModels.weapon(items, HeroArms.BLUNDERBUSS.get(), "blunderbuss", HeroWeaponShapes.BLUNDERBUSS, 0.6f, 1.5f);
        for (Item item : new Item[] {HeroArms.BLOW_DART.get(), HeroArms.POISON_DART.get(), HeroArms.SLEEP_DART.get(), HeroArms.POWDER_CHARGE.get()}) {
            ModModelProvider.flat(items, item);
        }
        for (DragonType type : DragonType.values()) {
            String name = type.id() + "_dragonbone_";
            ModModelProvider.flat(items, HeroArms.DRAGON_BONES.get(type).get());
            MonsterGearModels.weapon(items, HeroArms.DRAGONBONE_SWORDS.get(type).get(), name + "sword", HeroWeaponShapes.DRAGONBONE_SWORD, 0.62f, 1.0f);
            MonsterGearModels.weapon(items, HeroArms.DRAGONBONE_AXES.get(type).get(), name + "axe", HeroWeaponShapes.DRAGONBONE_AXE, 0.62f, 2.0f);
            MonsterGearModels.weapon(items, HeroArms.DRAGONBONE_SPEARS.get(type).get(), name + "spear", HeroWeaponShapes.DRAGONBONE_SPEAR, 0.55f, 2.0f, 0.0f,
                    MonsterGearModels.Held.STEEL_HALBERD);
            bow(items, HeroArms.DRAGONBONE_BOWS.get(type).get(), name + "bow");
        }
    }

    /** Der Bogen: ruhig und in drei Stufen gespannt, gehalten wie der von Minecraft. */
    private static void bow(ItemModelGenerators items, Item item, String name) {
        ItemModel.Unbaked still = drawn(items, item, name, "", HeroWeaponShapes.DRAGONBONE_BOW);
        ItemModel.Unbaked first = drawn(items, item, name, "_pulling_0", HeroWeaponShapes.DRAGONBONE_BOW_PULLING_0);
        ItemModel.Unbaked second = drawn(items, item, name, "_pulling_1", HeroWeaponShapes.DRAGONBONE_BOW_PULLING_1);
        ItemModel.Unbaked full = drawn(items, item, name, "_pulling_2", HeroWeaponShapes.DRAGONBONE_BOW_PULLING_2);
        ItemModel.Unbaked held = ItemModelUtils.conditional(ItemModelUtils.isUsingItem(),
                ItemModelUtils.rangeSelect(new UseDuration(false), 0.05f, first, ItemModelUtils.override(second, 0.65f), ItemModelUtils.override(full, 0.9f)), still);
        ItemModel.Unbaked flat = ItemModelUtils.plainModel(items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        items.itemModelOutput.accept(item, ItemModelGenerators.createFlatModelDispatch(flat, held), new ClientItem.Properties(true, false, 1.0f));
    }

    private static ItemModel.Unbaked drawn(ItemModelGenerators items, Item item, String name, String stage, float[][] parts) {
        TextureMapping textures = new TextureMapping()
                .put(MonsterGearModels.MODEL, tex("item/" + name + "_model"))
                .put(MonsterGearModels.MODEL_GLOW, tex("item/" + name + "_model_glow"))
                .put(TextureSlot.PARTICLE, tex("item/" + name));
        ExtendedModelTemplateBuilder hand = ExtendedModelTemplateBuilder.builder()
                .requiredTextureSlot(MonsterGearModels.MODEL).requiredTextureSlot(MonsterGearModels.MODEL_GLOW).requiredTextureSlot(TextureSlot.PARTICLE)
                .guiLight(UnbakedModel.GuiLight.FRONT)
                .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(-80, 260, -40).translation(-1, -2, 2.5f).scale(0.9f, 0.9f, 0.9f))
                .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(-80, -280, 40).translation(-1, -2, 2.5f).scale(0.9f, 0.9f, 0.9f))
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(0, -90, 25).translation(1.13f, 3.2f, 1.13f).scale(0.68f, 0.68f, 0.68f))
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(0, 90, -25).translation(1.13f, 3.2f, 1.13f).scale(0.68f, 0.68f, 0.68f));
        MonsterGearModels.addParts(hand, parts);
        return ItemModelUtils.plainModel(hand.build().create(ModelLocationUtils.getModelLocation(item, stage + "_in_hand"), textures, items.modelOutput));
    }

    private static Material tex(String path) {
        return new Material(KingdomsAtWar.id(path));
    }
}
