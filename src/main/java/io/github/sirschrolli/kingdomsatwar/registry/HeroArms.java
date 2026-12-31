package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arms.ArmorDebris;
import io.github.sirschrolli.kingdomsatwar.arms.BattleStaffItem;
import io.github.sirschrolli.kingdomsatwar.arms.BlowgunItem;
import io.github.sirschrolli.kingdomsatwar.arms.BlunderbussItem;
import io.github.sirschrolli.kingdomsatwar.arms.DartEntity;
import io.github.sirschrolli.kingdomsatwar.arms.DartItem;
import io.github.sirschrolli.kingdomsatwar.arms.DragonArrowEntity;
import io.github.sirschrolli.kingdomsatwar.arms.DragonboneBowItem;
import io.github.sirschrolli.kingdomsatwar.arms.DragonboneItem;
import io.github.sirschrolli.kingdomsatwar.arms.RapierItem;
import io.github.sirschrolli.kingdomsatwar.arms.Slumber;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.component.UseEffects;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Waffen des Helden (seit 2.0, Teil 9; gewählt in der Fragerunde „Kampf“):
 * <ul>
 *   <li><b>Stahlrapier:</b> schnell und lang; rechte Taste im richtigen Augenblick pariert einen Hieb, der nächste Stich trifft dann doppelt.</li>
 *   <li><b>Kampfstab:</b> fegt durch alle vor dir; rechte Taste halten: Der Stab wirbelt, Geschosse prallen ab, wer nahe kommt, wird weggestoßen.</li>
 *   <li><b>Blasrohr:</b> lautlos; Pfeile zum Verletzen, Vergiften und Einschläfern.</li>
 *   <li><b>Donnerbüchse:</b> lange laden, ein gewaltiger Schuss Schrot – und jeder hört es.</li>
 *   <li><b>Waffen aus Drachenknochen:</b> Schwert, Axt, Speer und Bogen, je Drachenart mit einer eigenen Kraft.</li>
 * </ul>
 */
public final class HeroArms {
    private HeroArms() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    private static final List<DeferredItem<? extends Item>> ALL = new ArrayList<>();

    /** Drachenknochen: zwischen Nachtstahl und Abyssit. */
    public static final ToolMaterial DRAGONBONE = new ToolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2400, 9.0f, 4.5f, 18, ModTags.Items.DRAGON_BONES);
    /** Esche mit Stahlkappen. */
    public static final ToolMaterial STAFF = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 900, 2.0f, 2.0f, 15, ModTags.Items.STEEL_TOOL_MATERIALS);

    // =====================================================================================
    // Vier neue Waffen
    // =====================================================================================

    public static final DeferredItem<RapierItem> STEEL_RAPIER = gear("steel_rapier", 3, RapierItem::new,
            p -> p.sword(ModEquipment.STEEL_TOOLS, 1.5f, -1.7f).component(DataComponents.ATTACK_RANGE, RapierItem.RANGE)
                    .component(DataComponents.ATTACK_ANIMATION, new SwingAnimation(SwingAnimationType.STAB, 9)).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BattleStaffItem> BATTLE_STAFF = gear("battle_staff", 3, BattleStaffItem::new,
            p -> p.sword(STAFF, 1.0f, -2.0f).component(DataComponents.USE_EFFECTS, new UseEffects(false, true, 0.7f)).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BlowgunItem> BLOWGUN = gear("blowgun", 2, BlowgunItem::new,
            p -> p.durability(320).enchantable(8).component(DataComponents.USE_EFFECTS, new UseEffects(false, false, 0.6f)).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BlunderbussItem> BLUNDERBUSS = gear("blunderbuss", 3, BlunderbussItem::new,
            p -> p.durability(380).enchantable(8).repairable(ModTags.Items.STEEL_TOOL_MATERIALS).component(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY)
                    .component(DataComponents.USE_EFFECTS, new UseEffects(false, true, 0.45f)).rarity(Rarity.RARE));

    /** Blaspfeile: gewöhnlich, giftig, einschläfernd. */
    public static final DeferredItem<DartItem> BLOW_DART = gear("blow_dart", 1, p -> new DartItem(p, DartItem.Kind.PLAIN), UnaryOperator.identity());
    public static final DeferredItem<DartItem> POISON_DART = gear("poison_dart", 1, p -> new DartItem(p, DartItem.Kind.POISON), UnaryOperator.identity());
    public static final DeferredItem<DartItem> SLEEP_DART = gear("sleep_dart", 2, p -> new DartItem(p, DartItem.Kind.SLEEP), UnaryOperator.identity());
    /** Eine Schrotladung für die Donnerbüchse. */
    public static final DeferredItem<Item> POWDER_CHARGE = gear("powder_charge", 1, Item::new, UnaryOperator.identity());

    // =====================================================================================
    // Drachenknochen
    // =====================================================================================

    private static final Map<DragonType, DeferredItem<Item>> BONES = new EnumMap<>(DragonType.class);
    private static final Map<DragonType, DeferredItem<DragonboneItem>> SWORDS = new EnumMap<>(DragonType.class);
    private static final Map<DragonType, DeferredItem<DragonboneItem>> AXES = new EnumMap<>(DragonType.class);
    private static final Map<DragonType, DeferredItem<DragonboneItem>> SPEARS = new EnumMap<>(DragonType.class);
    private static final Map<DragonType, DeferredItem<DragonboneBowItem>> BOWS = new EnumMap<>(DragonType.class);
    /** Knochen eines Drachen, je Art (Beute der wilden Drachen und der Drachenbosse). */
    public static final Map<DragonType, DeferredItem<Item>> DRAGON_BONES = Collections.unmodifiableMap(BONES);
    public static final Map<DragonType, DeferredItem<DragonboneItem>> DRAGONBONE_SWORDS = Collections.unmodifiableMap(SWORDS);
    public static final Map<DragonType, DeferredItem<DragonboneItem>> DRAGONBONE_AXES = Collections.unmodifiableMap(AXES);
    public static final Map<DragonType, DeferredItem<DragonboneItem>> DRAGONBONE_SPEARS = Collections.unmodifiableMap(SPEARS);
    public static final Map<DragonType, DeferredItem<DragonboneBowItem>> DRAGONBONE_BOWS = Collections.unmodifiableMap(BOWS);

    static {
        for (DragonType type : DragonType.values()) {
            BONES.put(type, item(type.id() + "_dragon_bone", Item::new,
                    p -> p.rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("dragon_bone", 1))));
        }
        for (DragonType type : DragonType.values()) {
            SWORDS.put(type, bone(type, "sword", p -> p.sword(DRAGONBONE, 3.0f, -2.4f)));
            AXES.put(type, bone(type, "axe", p -> p.axe(DRAGONBONE, 5.0f, -3.0f)));
            SPEARS.put(type, bone(type, "spear", p -> p.spear(DRAGONBONE, 1.1f, 1.3f, 0.4f, 2.75f, 8.5f, 6.0f, 5.1f, 9.0f, 4.5f)));
            BOWS.put(type, item(type.id() + "_dragonbone_bow", p -> new DragonboneBowItem(p, type),
                    p -> fire(type, p.durability(1300).enchantable(16).repairable(ModTags.Items.DRAGON_BONES).rarity(Rarity.RARE)
                            .component(DataComponents.LORE, ModItems.lore("dragonbone_bow_" + type.id(), 2)))));
        }
    }

    private static DeferredItem<DragonboneItem> bone(DragonType type, String kind, UnaryOperator<Item.Properties> properties) {
        return item(type.id() + "_dragonbone_" + kind, p -> new DragonboneItem(p, type),
                p -> fire(type, properties.apply(p).rarity(Rarity.RARE).component(DataComponents.LORE, ModItems.lore("dragonbone_" + type.id(), 2))));
    }

    /** Was aus einem Feuerdrachen gemacht ist, verbrennt nicht. */
    private static Item.Properties fire(DragonType type, Item.Properties properties) {
        return type == DragonType.FIRE ? properties.fireResistant() : properties;
    }

    // =====================================================================================
    // Geschosse und Zustände
    // =====================================================================================

    public static final DeferredHolder<EntityType<?>, EntityType<DartEntity>> DART = ModEntities.ENTITIES.registerEntityType("blow_dart", DartEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.25f, 0.25f).eyeHeight(0.13f).noLootTable().clientTrackingRange(4).updateInterval(20));
    public static final DeferredHolder<EntityType<?>, EntityType<DragonArrowEntity>> DRAGON_ARROW = ModEntities.ENTITIES.registerEntityType("dragon_arrow", DragonArrowEntity::new,
            MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).eyeHeight(0.13f).noLootTable().clientTrackingRange(4).updateInterval(20));

    /** Ein abgeplatztes Stück Rüstung, nur auf dem Bildschirm (siehe {@link ArmorDebris}). */
    public static final DeferredHolder<EntityType<?>, EntityType<ArmorDebris>> ARMOR_DEBRIS = ModEntities.ENTITIES.registerEntityType("armor_debris", ArmorDebris::new,
            MobCategory.MISC, builder -> builder.sized(0.35f, 0.25f).noLootTable().noSave().noSummon().clientTrackingRange(4));

    /** Schlummer: Wer schläft, rührt sich nicht, bis er getroffen wird (siehe {@link Slumber}). */
    public static final DeferredHolder<MobEffect, MobEffect> SLUMBER = ModEffects.EFFECTS.register("slumber",
            () -> new Slumber.Effect(0x8E7CC8)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED, KingdomsAtWar.id("effect.slumber.speed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.FLYING_SPEED, KingdomsAtWar.id("effect.slumber.flying"), -0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.JUMP_STRENGTH, KingdomsAtWar.id("effect.slumber.jump"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Alles aus dieser Klasse, in der Reihenfolge der Anmeldung (für Modelle, Kreativ-Reiter und Prüfungen). */
    public static List<DeferredItem<? extends Item>> all() {
        return Collections.unmodifiableList(ALL);
    }

    private static <T extends Item> DeferredItem<T> gear(String name, int lines, Function<Item.Properties, T> factory, UnaryOperator<Item.Properties> properties) {
        return item(name, factory, p -> properties.apply(p).component(DataComponents.LORE, ModItems.lore(name, lines)));
    }

    private static <T extends Item> DeferredItem<T> item(String name, Function<Item.Properties, T> factory, UnaryOperator<Item.Properties> properties) {
        DeferredItem<T> item = ModItems.ITEMS.registerItem(name, factory, () -> properties.apply(new Item.Properties()));
        ModItems.EQUIPMENT_TAB.add(item);
        ALL.add(item);
        return item;
    }
}
