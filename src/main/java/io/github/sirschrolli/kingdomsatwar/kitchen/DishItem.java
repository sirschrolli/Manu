package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;

/**
 * Ein Gericht der großen Küche (1.0 Beta 9). Der Name leuchtet in der Farbe seiner Güte; darunter stehen die Güte mit ihren
 * Sternen, was es bewirkt (in seiner Güte gerechnet) und wie sehr es sättigt.
 */
public class DishItem extends Item {
    private final Dish dish;

    public DishItem(Dish dish, Item.Properties properties) {
        super(properties);
        this.dish = dish;
    }

    public Dish dish() {
        return this.dish;
    }

    @Override
    public Component getName(ItemStack stack) {
        Component name = super.getName(stack);
        DishQuality quality = DishQuality.of(stack);
        return quality == DishQuality.SIMPLE ? name : name.copy().withStyle(quality.color);
    }

    /** Ein meisterhaftes Gericht schimmert. */
    @Override
    public boolean isFoil(ItemStack stack) {
        return DishQuality.of(stack) == DishQuality.MASTERFUL || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        DishQuality quality = DishQuality.of(stack);
        MutableComponent line = Component.translatable(quality.translationKey()).withStyle(quality.color);
        if (quality.stars() > 0) {
            line.append(Component.literal(" " + "★".repeat(quality.stars())).withStyle(ChatFormatting.GOLD));
        }
        builder.accept(line);
        for (MobEffectInstance effect : effects(stack)) {
            builder.accept(Component.literal(" ").append(effectLine(effect)).withStyle(effect.getEffect().value().isBeneficial()
                    ? ChatFormatting.BLUE : ChatFormatting.RED));
        }
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null) {
            // mehr als 20 Sättigung kann man nicht haben – so viel zeigen wir auch höchstens an
            builder.accept(Component.translatable("kitchen.kingdomsatwar.tooltip.food", food.nutrition(),
                    String.format(java.util.Locale.ROOT, "%.1f", Math.min(20.0f, food.saturation()))).withStyle(ChatFormatting.DARK_GREEN));
        }
        builder.accept(Component.translatable("lore.kingdomsatwar." + this.dish.id() + ".1").withStyle(ChatFormatting.GRAY));
    }

    /** Die Wirkungen, die das Gericht beim Essen gibt (aus seiner Art zu essen – so stimmt auch die Güte). */
    public static List<MobEffectInstance> effects(ItemStack stack) {
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (consumable == null) {
            return List.of();
        }
        List<MobEffectInstance> list = new java.util.ArrayList<>();
        for (ConsumeEffect effect : consumable.onConsumeEffects()) {
            if (effect instanceof ApplyStatusEffectsConsumeEffect apply) {
                list.addAll(apply.effects());
            }
        }
        return list;
    }

    /** „Stärke II (1:30)“. */
    public static MutableComponent effectLine(MobEffectInstance effect) {
        MutableComponent text = Component.translatable(effect.getDescriptionId());
        if (effect.getAmplifier() > 0) {
            text.append(" ").append(Component.translatable("potion.potency." + effect.getAmplifier()));
        }
        if (effect.getDuration() > 20) {
            text.append(" (").append(MobEffectUtil.formatDuration(effect, 1.0f, 20.0f)).append(")");
        }
        return text;
    }
}
