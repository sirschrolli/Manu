package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity;
import io.github.sirschrolli.kingdomsatwar.knight.QuintainItem;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowingWeaponItem;
import io.github.sirschrolli.kingdomsatwar.knight.ThrownWeaponEntity;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Ritter und Reiter (seit 2.5): die Wurfwaffen – Wurfmesser, Wurfbeil, Wurfspeer und Bola (seit 2.5.0) –, die Rossharnische –
 * Kettenharnisch, Stahlharnisch und Mithrilharnisch, gefärbt mit Schabracke (seit 2.5.1) – und der berittene Kampf: Ritterlanze und
 * Stechpuppe (seit 2.5.2).
 */
public final class Knights {
    private Knights() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    // =====================================================================================
    // Wurfwaffen (2.5.0)
    // =====================================================================================

    public static final DeferredItem<ThrowingWeaponItem> THROWING_KNIFE = weapon("throwing_knife", ThrowingWeaponItem.Kind.KNIFE, 1);
    public static final DeferredItem<ThrowingWeaponItem> THROWING_AXE = weapon("throwing_axe", ThrowingWeaponItem.Kind.AXE, 2);
    public static final DeferredItem<ThrowingWeaponItem> JAVELIN = weapon("javelin", ThrowingWeaponItem.Kind.JAVELIN, 2);
    public static final DeferredItem<ThrowingWeaponItem> BOLA = weapon("bola", ThrowingWeaponItem.Kind.BOLA, 2);

    /** Eine geworfene Wurfwaffe im Flug (oder steckend). */
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownWeaponEntity>> THROWN_WEAPON = ModEntities.ENTITIES.registerEntityType(
            "thrown_weapon", ThrownWeaponEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.4f, 0.4f).noLootTable().clientTrackingRange(4).updateInterval(20));

    // =====================================================================================
    // Rossharnische (2.5.1)
    // =====================================================================================

    public static final ResourceKey<EquipmentAsset> CHAIN_BARDING_ASSET = asset("chain_barding");
    public static final ResourceKey<EquipmentAsset> STEEL_BARDING_ASSET = asset("steel_barding");
    public static final ResourceKey<EquipmentAsset> MITHRIL_BARDING_ASSET = asset("mithril_barding");

    /** Kettenharnisch: Kettengeflecht über Hals und Rumpf, eine lederne Stirnplatte (Rüstung 6 – zwischen Eisen und Gold). */
    public static final ArmorMaterial CHAIN_BARDING_MATERIAL = ModEquipment.material(15, 0, 0, 0, 0, 6, 12, SoundEvents.ARMOR_EQUIP_CHAIN,
            0.0f, 0.0f, ItemTags.REPAIRS_CHAIN_ARMOR, CHAIN_BARDING_ASSET);
    /** Stahlharnisch: Platten mit Messingnieten, von der Stirn bis zur Kruppe (Rüstung 9, Härte 1 – zwischen Gold und Diamant). */
    public static final ArmorMaterial STEEL_BARDING_MATERIAL = ModEquipment.material(24, 0, 0, 0, 0, 9, 11, SoundEvents.ARMOR_EQUIP_IRON,
            1.0f, 0.05f, ModTags.Items.REPAIRS_STEEL_ARMOR, STEEL_BARDING_ASSET);
    /** Mithrilharnisch: hell und leicht, mit goldenen Ranken (Rüstung 13, Härte 2,5 – über Diamant, unter Netherit). */
    public static final ArmorMaterial MITHRIL_BARDING_MATERIAL = ModEquipment.material(30, 0, 0, 0, 0, 13, 16, SoundEvents.ARMOR_EQUIP_DIAMOND,
            2.5f, 0.1f, ModTags.Items.INGOTS_MITHRIL, MITHRIL_BARDING_ASSET);

    public static final DeferredItem<Item> CHAIN_BARDING = barding("chain_barding", CHAIN_BARDING_MATERIAL);
    public static final DeferredItem<Item> STEEL_BARDING = barding("steel_barding", STEEL_BARDING_MATERIAL);
    public static final DeferredItem<Item> MITHRIL_BARDING = barding("mithril_barding", MITHRIL_BARDING_MATERIAL);

    // =====================================================================================
    // Berittener Kampf (2.5.2)
    // =====================================================================================

    /** Die Ritterlanze: im Galopp eingelegt trifft sie mit der Wucht des Rosses und hebt Reiter aus dem Sattel. */
    public static final DeferredItem<Item> KNIGHT_LANCE = ModItems.ITEMS.registerItem("knight_lance", Item::new,
            () -> io.github.sirschrolli.kingdomsatwar.knight.KnightLance.properties().component(DataComponents.LORE, ModItems.lore("knight_lance", 3)));
    /** Die Stechpuppe: das Übungsziel für den Lanzenritt (aufgestellt wie ein Rüstungsständer). */
    public static final DeferredItem<QuintainItem> QUINTAIN = ModItems.ITEMS.registerItem("quintain", QuintainItem::new,
            () -> new Item.Properties().stacksTo(16).component(DataComponents.LORE, ModItems.lore("quintain", 2)));
    public static final DeferredHolder<EntityType<?>, EntityType<QuintainEntity>> QUINTAIN_ENTITY = ModEntities.ENTITIES.registerEntityType(
            "quintain", QuintainEntity::new, MobCategory.MISC, builder -> builder.sized(1.4f, 2.7f).noLootTable().clientTrackingRange(10));

    static {
        ModItems.EQUIPMENT_TAB.add(KNIGHT_LANCE);
        ModItems.EQUIPMENT_TAB.add(QUINTAIN);
    }

    /** Alle Rossharnische der Mod (in dieser Reihenfolge: Kette, Stahl, Mithril). */
    public static List<DeferredItem<Item>> bardings() {
        return List.of(CHAIN_BARDING, STEEL_BARDING, MITHRIL_BARDING);
    }

    private static ResourceKey<EquipmentAsset> asset(String name) {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, KingdomsAtWar.id(name));
    }

    private static DeferredItem<Item> barding(String name, ArmorMaterial material) {
        DeferredItem<Item> item = ModItems.ITEMS.registerItem(name, Item::new,
                () -> new Item.Properties().horseArmor(material).component(DataComponents.LORE, ModItems.lore(name, 2)));
        ModItems.EQUIPMENT_TAB.add(item);
        return item;
    }

    /** Die Wurfwaffe dieser Art. */
    public static DeferredItem<ThrowingWeaponItem> weapon(ThrowingWeaponItem.Kind kind) {
        return switch (kind) {
            case KNIFE -> THROWING_KNIFE;
            case AXE -> THROWING_AXE;
            case JAVELIN -> JAVELIN;
            case BOLA -> BOLA;
        };
    }

    private static DeferredItem<ThrowingWeaponItem> weapon(String name, ThrowingWeaponItem.Kind kind, int lore) {
        // der Wurfspeer sticht in der Hand zu wie die Speere von Minecraft (seit 1.0 Beta 12)
        DeferredItem<ThrowingWeaponItem> item = ModItems.ITEMS.registerItem(name, p -> new ThrowingWeaponItem(kind, p),
                () -> {
                    Item.Properties properties = ThrowingWeaponItem.properties(kind).get().component(DataComponents.LORE, ModItems.lore(name, lore));
                    return kind == ThrowingWeaponItem.Kind.JAVELIN ? properties.component(DataComponents.ATTACK_ANIMATION,
                            new net.minecraft.world.item.component.SwingAnimation(net.minecraft.world.item.SwingAnimationType.STAB, 14))
                            : properties;
                });
        ModItems.EQUIPMENT_TAB.add(item);
        return item;
    }
}
