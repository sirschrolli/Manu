package io.github.sirschrolli.kingdomsatwar.smithing;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Smithing;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Repairable;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Schmiedegüte einer Waffe, eines Werkzeugs oder einer Rüstung (seit 2.2): am {@link SmithingAnvilBlock Schmiedeamboss} im
 * Takt geschmiedet – solide, fein, meisterhaft oder legendär. Jede Stufe gibt mehr Schaden (Waffen und Werkzeuge), schnelleres
 * Abbauen (Werkzeuge), mehr Rüstung und Härte (Rüstungen) und mehr Haltbarkeit; ab fein leuchtet der Name in der Farbe der
 * Seltenheit. Neu geschmiedet ersetzt die neue Güte die alte – auch eine schlechtere.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public enum ForgeQuality {
    NONE(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, ChatFormatting.GRAY, 0xAAAAAA, Rarity.COMMON),
    SOLID(0.5f, 0.5f, 0.0f, 1.0f, 0.10f, ChatFormatting.WHITE, 0xFFFFFF, Rarity.COMMON),
    FINE(1.0f, 1.0f, 0.5f, 2.0f, 0.20f, ChatFormatting.YELLOW, 0xFFFF55, Rarity.UNCOMMON),
    MASTER(1.5f, 1.5f, 1.0f, 4.0f, 0.35f, ChatFormatting.AQUA, 0x55FFFF, Rarity.RARE),
    LEGENDARY(2.5f, 2.0f, 1.5f, 6.0f, 0.60f, ChatFormatting.LIGHT_PURPLE, 0xFF55FF, Rarity.EPIC);

    private static final Identifier DAMAGE = KingdomsAtWar.id("forge_quality_damage");
    private static final Identifier MINING = KingdomsAtWar.id("forge_quality_mining");
    private static final Identifier ARMOR = KingdomsAtWar.id("forge_quality_armor");
    private static final Identifier TOUGHNESS = KingdomsAtWar.id("forge_quality_toughness");

    private final float damage;
    private final float armor;
    private final float toughness;
    private final float mining;
    private final float durability;
    private final ChatFormatting color;
    private final int rgb;
    private final Rarity rarity;

    ForgeQuality(float damage, float armor, float toughness, float mining, float durability, ChatFormatting color, int rgb, Rarity rarity) {
        this.damage = damage;
        this.armor = armor;
        this.toughness = toughness;
        this.mining = mining;
        this.durability = durability;
        this.color = color;
        this.rgb = rgb;
        this.rarity = rarity;
    }

    public String key() {
        return this.name().toLowerCase(java.util.Locale.ROOT);
    }

    public float damage() {
        return this.damage;
    }

    public float armor() {
        return this.armor;
    }

    public float toughness() {
        return this.toughness;
    }

    public float mining() {
        return this.mining;
    }

    /** Um so viel (Anteil) hält das Stück länger. */
    public float durability() {
        return this.durability;
    }

    public ChatFormatting color() {
        return this.color;
    }

    /** Die Farbe als Zahl (für das Fenster am Amboss). */
    public int rgb() {
        return this.rgb;
    }

    public int stars() {
        return this.ordinal();
    }

    public static ForgeQuality byLevel(int level) {
        ForgeQuality[] all = values();
        return all[Math.clamp(level, 0, all.length - 1)];
    }

    /** Die Güte eines Stücks (ohne: {@link #NONE}). */
    public static ForgeQuality of(ItemStack stack) {
        Integer level = stack.get(Smithing.FORGE_QUALITY.get());
        return level == null ? NONE : byLevel(level);
    }

    // =====================================================================================
    // Was sich schmieden lässt
    // =====================================================================================

    /** Ein Rüstungsteil (Kopf, Brust, Beine, Füße)? Dann sein Platz. */
    public static @Nullable EquipmentSlot armorSlot(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot().isArmor() && equippable.slot() != EquipmentSlot.BODY ? equippable.slot() : null;
    }

    /** Eine Waffe oder ein Werkzeug (macht in der Hand Schaden)? */
    public static boolean weapon(ItemStack stack) {
        return hasAttack(stack.getItem().components().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY));
    }

    private static boolean hasAttack(ItemAttributeModifiers modifiers) {
        for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
            if (entry.attribute().is(Attributes.ATTACK_DAMAGE) && entry.slot() == EquipmentSlotGroup.MAINHAND && entry.modifier().amount() > 0.0) {
                return true;
            }
        }
        return false;
    }

    /** Lässt sich das am Schmiedeamboss schmieden? Waffen, Werkzeuge und Rüstungen, die sich ausbessern lassen. */
    public static boolean forgeable(ItemStack stack) {
        return !stack.isEmpty() && stack.isDamageableItem() && stack.has(DataComponents.REPAIRABLE) && stack.getCount() == 1
                && (weapon(stack) || armorSlot(stack) != null);
    }

    /** Woraus es geschmiedet ist: ein Beispiel für das Material, das ein Schmiedegang kostet. */
    public static ItemStack material(ItemStack stack) {
        Repairable repairable = stack.get(DataComponents.REPAIRABLE);
        if (repairable == null) {
            return ItemStack.EMPTY;
        }
        return repairable.items().stream().findFirst().map(holder -> new ItemStack(holder.value())).orElse(ItemStack.EMPTY);
    }

    /** Der Platz im Inventar, in dem das Material liegt (oder -1). */
    public static int materialSlot(Player player, ItemStack stack) {
        Repairable repairable = stack.get(DataComponents.REPAIRABLE);
        if (repairable == null) {
            return -1;
        }
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack candidate = inventory.getItem(slot);
            if (!candidate.isEmpty() && candidate != stack && repairable.isValidRepairItem(candidate)) {
                return slot;
            }
        }
        return -1;
    }

    // =====================================================================================
    // Anwenden
    // =====================================================================================

    /** Gibt dem Stück diese Güte (ersetzt die alte): Haltbarkeit und Seltenheit; die Werte rechnet {@link #onAttributes}. */
    public static void apply(ItemStack stack, ForgeQuality quality) {
        Item item = stack.getItem();
        int base = item.components().getOrDefault(DataComponents.MAX_DAMAGE, stack.getMaxDamage());
        Rarity baseRarity = item.components().getOrDefault(DataComponents.RARITY, Rarity.COMMON);
        if (quality == NONE) {
            stack.remove(Smithing.FORGE_QUALITY.get());
        } else {
            stack.set(Smithing.FORGE_QUALITY.get(), quality.ordinal());
        }
        int max = Math.max(1, Math.round(base * (1.0f + quality.durability)));
        stack.set(DataComponents.MAX_DAMAGE, max);
        if (stack.getDamageValue() >= max) {
            stack.setDamageValue(max - 1);
        }
        stack.set(DataComponents.RARITY, quality.rarity.ordinal() > baseRarity.ordinal() ? quality.rarity : baseRarity);
    }

    /** Die Werte der Güte: Schaden und Abbauen in der Hand, Rüstung und Härte am Körper. */
    @SubscribeEvent
    static void onAttributes(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        ForgeQuality quality = of(stack);
        if (quality == NONE) {
            return;
        }
        if (hasAttack(event.getDefaultModifiers())) {
            event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(DAMAGE, quality.damage, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
            // Werkzeuge bauen schneller ab (Schwerter haben zwar ein Werkzeug – für Spinnweben –, aber das zählt nicht)
            if (stack.has(DataComponents.TOOL) && !stack.is(net.minecraft.tags.ItemTags.SWORDS)) {
                event.addModifier(Attributes.MINING_EFFICIENCY, new AttributeModifier(MINING, quality.mining, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND);
            }
        }
        EquipmentSlot slot = armorSlot(stack);
        if (slot != null) {
            EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(slot);
            // je Platz eine eigene Kennung (seit 3.6.0): mit einer gemeinsamen ersetzte jedes Teil das vorige, und von einer ganzen
            // geschmiedeten Rüstung zählte nur ein Stück
            String suffix = "/" + slot.getSerializedName();
            event.addModifier(Attributes.ARMOR, new AttributeModifier(ARMOR.withSuffix(suffix), quality.armor, AttributeModifier.Operation.ADD_VALUE),
                    group);
            if (quality.toughness > 0.0f) {
                Holder<net.minecraft.world.entity.ai.attributes.Attribute> toughness = Attributes.ARMOR_TOUGHNESS;
                event.addModifier(toughness, new AttributeModifier(TOUGHNESS.withSuffix(suffix), quality.toughness,
                        AttributeModifier.Operation.ADD_VALUE), group);
            }
        }
    }
}
