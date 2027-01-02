package io.github.sirschrolli.kingdomsatwar.rune;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.Runes;
import io.github.sirschrolli.kingdomsatwar.smithing.ForgeQuality;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jspecify.annotations.Nullable;

/**
 * Was die Runen bewirken (seit 3.6.0). In der Waffe: Thurisaz +1,5 Schaden; Kenaz setzt Getroffene 3 Sekunden in Brand, Untote
 * nehmen 2 mehr; Isa macht Getroffene 2 Sekunden lang langsam (Langsamkeit II); Ansuz: erschlagene Gegner geben anderthalbmal so
 * viel Erfahrung. Im Rüstungsteil (je Stück): Berkano +1 Rüstung; Uruz +1 Leben und 10 % Rückstoßfestigkeit; Ehwaz 4 % schneller;
 * Laguz +1 Atem und schneller im Wasser. Die Werte stehen als Eigenschaften am Stück; was keine Eigenschaft ist, im Tooltip.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class RuneEffects {
    public static final double THURISAZ_DAMAGE = 1.5;
    public static final float KENAZ_UNDEAD = 2.0f;
    public static final float KENAZ_FIRE_SECONDS = 3.0f;
    public static final int ISA_TICKS = 40;
    public static final float ANSUZ_FACTOR = 1.5f;
    public static final double BERKANO_ARMOR = 1.0;
    public static final double URUZ_HEALTH = 1.0;
    public static final double URUZ_KNOCKBACK = 0.1;
    public static final double EHWAZ_SPEED = 0.04;
    public static final double LAGUZ_OXYGEN = 1.0;
    public static final double LAGUZ_SWIM = 0.15;

    private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private RuneEffects() {}

    // =====================================================================================
    // Welche Rune ein Stück trägt, und was eine Rune aufnimmt
    // =====================================================================================

    /** Die Rune eines Stücks, oder null. */
    public static @Nullable Rune of(ItemStack stack) {
        return stack.isEmpty() ? null : stack.get(Runes.RUNE.get());
    }

    /** Eine Nahkampfwaffe (Schwert, Axt, Streitkolben, Dreizack, Speer …) – Hacken, Schaufeln und Spitzhacken nicht. */
    public static boolean isWeapon(ItemStack stack) {
        return !stack.isEmpty() && stack.getCount() == 1 && stack.isDamageableItem() && ForgeQuality.weapon(stack)
                && !stack.is(ItemTags.PICKAXES) && !stack.is(ItemTags.SHOVELS) && !stack.is(ItemTags.HOES);
    }

    /** Ein Rüstungsteil mit Rüstungswert (Helm, Brustpanzer, Beinschutz, Stiefel) – kein Elytra, kein Kürbis. */
    public static boolean isArmor(ItemStack stack) {
        if (stack.isEmpty() || stack.getCount() != 1 || ForgeQuality.armorSlot(stack) == null) {
            return false;
        }
        for (ItemAttributeModifiers.Entry entry : stack.getItem().components()
                .getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers()) {
            if (entry.attribute().is(Attributes.ARMOR) && entry.modifier().amount() > 0.0) {
                return true;
            }
        }
        return false;
    }

    /** Nimmt dieses Stück diese Rune auf? */
    public static boolean fits(ItemStack stack, Rune rune) {
        return rune.forWeapons() ? isWeapon(stack) : isArmor(stack);
    }

    /** Das Stück mit dieser Rune (eine alte wird ersetzt). */
    public static ItemStack inscribe(ItemStack stack, Rune rune) {
        ItemStack out = stack.copyWithCount(1);
        out.set(Runes.RUNE.get(), rune);
        out.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return out;
    }

    // =====================================================================================
    // Eigenschaften
    // =====================================================================================

    @SubscribeEvent
    static void onAttributes(ItemAttributeModifierEvent event) {
        Rune rune = of(event.getItemStack());
        if (rune == null) {
            return;
        }
        if (rune == Rune.THURISAZ) {
            if (isWeapon(event.getItemStack())) {
                event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(KingdomsAtWar.id("rune_thurisaz"), THURISAZ_DAMAGE,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
            }
            return;
        }
        EquipmentSlot slot = ForgeQuality.armorSlot(event.getItemStack());
        if (slot == null || rune.forWeapons()) {
            return;
        }
        // je Platz eine eigene Kennung – sonst zählte von vier gleichen Runen nur eine
        Identifier id = KingdomsAtWar.id("rune_" + rune.id()).withSuffix("/" + slot.getSerializedName());
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(slot);
        switch (rune) {
            case BERKANO -> add(event, Attributes.ARMOR, id, BERKANO_ARMOR, AttributeModifier.Operation.ADD_VALUE, group);
            case URUZ -> {
                add(event, Attributes.MAX_HEALTH, id, URUZ_HEALTH, AttributeModifier.Operation.ADD_VALUE, group);
                add(event, Attributes.KNOCKBACK_RESISTANCE, id, URUZ_KNOCKBACK, AttributeModifier.Operation.ADD_VALUE, group);
            }
            case EHWAZ -> add(event, Attributes.MOVEMENT_SPEED, id, EHWAZ_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, group);
            case LAGUZ -> {
                add(event, Attributes.OXYGEN_BONUS, id, LAGUZ_OXYGEN, AttributeModifier.Operation.ADD_VALUE, group);
                add(event, Attributes.WATER_MOVEMENT_EFFICIENCY, id, LAGUZ_SWIM, AttributeModifier.Operation.ADD_VALUE, group);
            }
            default -> {
            }
        }
    }

    private static void add(ItemAttributeModifierEvent event, Holder<Attribute> attribute, Identifier id, double amount,
            AttributeModifier.Operation operation, EquipmentSlotGroup group) {
        event.addModifier(attribute, new AttributeModifier(id, amount, operation), group);
    }

    // =====================================================================================
    // Treffer und Erfahrung
    // =====================================================================================

    /** Die Waffenrune hinter einem Nahkampftreffer (Geschosse und Dornen zählen nicht), oder null. */
    static @Nullable Rune weaponRune(DamageSource source) {
        if (!(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() != attacker || source.is(DamageTypes.THORNS)) {
            return null;
        }
        Rune rune = of(attacker.getMainHandItem());
        return rune != null && rune.forWeapons() ? rune : null;
    }

    /** Kenaz: Untote nehmen mehr Schaden (vor der Rüstung). */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (weaponRune(event.getSource()) == Rune.KENAZ && event.getEntity().is(EntityTypeTags.UNDEAD)) {
            event.setAmount(event.getAmount() + KENAZ_UNDEAD);
        }
    }

    /** Kenaz setzt in Brand, Isa macht langsam – nur wenn der Treffer saß. */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        Rune rune = weaponRune(event.getSource());
        if (rune == null || event.getInflictedDamage() <= 0.0f || !event.getEntity().isAlive()) {
            return;
        }
        LivingEntity target = event.getEntity();
        if (rune == Rune.KENAZ && !target.fireImmune()) {
            target.igniteForSeconds(KENAZ_FIRE_SECONDS);
        } else if (rune == Rune.ISA) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ISA_TICKS, 1), event.getSource().getEntity());
        }
    }

    /** Ansuz: erschlagene Gegner geben mehr Erfahrung. */
    @SubscribeEvent
    static void onExperience(LivingExperienceDropEvent event) {
        Player player = event.getAttackingPlayer();
        if (player != null && of(player.getMainHandItem()) == Rune.ANSUZ && event.getDroppedExperience() > 0) {
            event.setDroppedExperience(Math.round(event.getDroppedExperience() * ANSUZ_FACTOR));
        }
    }

    // =====================================================================================
    // Anzeige und Erfolg
    // =====================================================================================

    /** Unter dem Namen die Rune in ihrer Farbe; was keine Eigenschaft ist, darunter in Worten. */
    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        Rune rune = of(event.getItemStack());
        if (rune == null) {
            return;
        }
        List<Component> lines = event.getToolTip();
        int at = Math.min(1, lines.size());
        lines.add(at, rune.title());
        if (rune == Rune.KENAZ || rune == Rune.ISA || rune == Rune.ANSUZ) {
            lines.add(at + 1, Component.literal("  ").append(rune.effect()).withStyle(ChatFormatting.BLUE));
        }
    }

    /** Runen an allen vier Rüstungsteilen und an der Waffe in der Hand: der Erfolg „Runenkrieger“. */
    @SubscribeEvent
    static void onEquipment(LivingEquipmentChangeEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || of(event.getTo()) == null) {
            return;
        }
        Rune weapon = of(player.getMainHandItem());
        if (weapon == null || !weapon.forWeapons()) {
            return;
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            Rune rune = of(player.getItemBySlot(slot));
            if (rune == null || rune.forWeapons()) {
                return;
            }
        }
        Achievements.grant(player, "kingdoms/rune_warrior");
    }
}
