package io.github.sirschrolli.kingdomsatwar.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import org.jspecify.annotations.Nullable;

/**
 * Was eine Flasche aus der Brauerei weiß (seit 2.2): beim Sud, was er ist ({@code kind}; fehlt er, ist der Sud gepanscht), bei
 * allem die Güte (1–5 Sterne), wie lange er schon im Gärfass liegt ({@code age}, Ticks) und wie oft ein Getränk dort schon
 * gereift ist ({@code aged}, höchstens {@value #MAX_AGED}-mal).
 */
public record Brew(Optional<BrewKind> kind, int quality, int age, int aged) {
    public static final int MAX_QUALITY = 5;
    /** So oft (je {@link #AGE_TICKS}) wird ein Getränk im Fass besser. */
    public static final int MAX_AGED = 2;
    /** So lange (Ticks: ein Spieltag) gärt ein Sud im Fass. */
    public static final int FERMENT_TICKS = 24000;
    /** So lange (Ticks: zwei Spieltage) reift ein Getränk im Fass um einen Stern. */
    public static final int AGE_TICKS = 48000;
    /** Wie lange die Wirkungen je Güte halten (Anteil der gewöhnlichen; bei fünf Sternen auch eine Stufe stärker). */
    private static final float[] DURATION = {0.0f, 0.5f, 0.75f, 1.0f, 1.5f, 2.0f};
    /** Die Farbe eines gepanschten Suds. */
    public static final int SPOILED_COLOR = 0x5E5A2C;

    private static final Codec<BrewKind> KIND_CODEC = StringRepresentable.fromEnum(BrewKind::values);
    public static final Codec<Brew> CODEC = RecordCodecBuilder.create(i -> i.group(
            KIND_CODEC.optionalFieldOf("kind").forGetter(Brew::kind),
            Codec.intRange(0, MAX_QUALITY).fieldOf("quality").forGetter(Brew::quality),
            Codec.INT.optionalFieldOf("age", 0).forGetter(Brew::age),
            Codec.intRange(0, MAX_AGED).optionalFieldOf("aged", 0).forGetter(Brew::aged)).apply(i, Brew::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Brew> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(ByteBufCodecs.idMapper(i -> BrewKind.values()[i], Enum::ordinal)), Brew::kind,
            ByteBufCodecs.VAR_INT, Brew::quality,
            ByteBufCodecs.VAR_INT, Brew::age,
            ByteBufCodecs.VAR_INT, Brew::aged,
            Brew::new);

    public Brew {
        quality = Mth.clamp(quality, 0, MAX_QUALITY);
    }

    public boolean spoiled() {
        return this.kind.isEmpty() && this.quality == 0;
    }

    public Brew withAge(int age) {
        return new Brew(this.kind, this.quality, age, this.aged);
    }

    /** Die Güte einer Flasche (ohne Angabe: drei Sterne, wie gefunden oder gekauft). */
    public static int quality(ItemStack stack) {
        Brew brew = stack.get(ModDataComponents.BREW.get());
        return brew == null ? 3 : brew.quality();
    }

    // =====================================================================================
    // Flaschen
    // =====================================================================================

    /** Eine Flasche Sud dieser Art und Güte (mit seinem Namen und seiner Farbe). */
    public static ItemStack must(BrewKind kind, int quality) {
        ItemStack stack = new ItemStack(Brewery.BREW_MUST.get());
        stack.set(ModDataComponents.BREW.get(), new Brew(Optional.of(kind), quality, 0, 0));
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.kingdomsatwar.brew_must." + kind.getSerializedName()));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(kind.color())));
        rarity(stack, quality);
        return stack;
    }

    /** Eine Flasche gepanschter Sud: Er gärt zu nichts. */
    public static ItemStack spoiledMust() {
        ItemStack stack = new ItemStack(Brewery.BREW_MUST.get());
        stack.set(ModDataComponents.BREW.get(), new Brew(Optional.empty(), 0, 0, 0));
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.kingdomsatwar.brew_must.spoiled"));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(SPOILED_COLOR)));
        return stack;
    }

    /** Ein Getränk oder ein Brand dieser Güte – seine Wirkungen halten je nach Güte kürzer oder länger. */
    public static ItemStack drink(Item item, int quality, int aged) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.BREW.get(), new Brew(Optional.empty(), quality, 0, aged));
        Drinks.Drink drink = Drinks.of(item);
        if (drink != null) {
            stack.set(DataComponents.CONSUMABLE, consumable(drink, quality));
        }
        rarity(stack, quality);
        return stack;
    }

    /** Dieselbe Flasche mit neuer Güte (nach dem Reifen im Fass). */
    public static ItemStack withQuality(ItemStack stack, int quality, int aged) {
        ItemStack out = drink(stack.getItem(), quality, aged);
        out.setCount(stack.getCount());
        return out;
    }

    private static void rarity(ItemStack stack, int quality) {
        if (quality >= 5) {
            stack.set(DataComponents.RARITY, Rarity.RARE);
        } else if (quality == 4) {
            stack.set(DataComponents.RARITY, Rarity.UNCOMMON);
        }
    }

    /** Was ein Schluck bewirkt: die Wirkungen des Getränks, je nach Güte länger und bei fünf Sternen eine Stufe stärker. */
    public static Consumable consumable(Drinks.Drink drink, int quality) {
        int q = Mth.clamp(quality, 1, MAX_QUALITY);
        Consumable.Builder builder = Consumables.defaultDrink();
        for (MobEffectInstance effect : drink.effects()) {
            builder.onConsume(new ApplyStatusEffectsConsumeEffect(scaled(effect, q)));
        }
        return builder.build();
    }

    static MobEffectInstance scaled(MobEffectInstance effect, int quality) {
        int duration = Math.max(20, Math.round(effect.getDuration() * DURATION[quality]));
        int amplifier = effect.getAmplifier() + (quality >= MAX_QUALITY ? 1 : 0);
        return new MobEffectInstance(effect.getEffect(), duration, amplifier);
    }

    /** Die Sterne als Text („★★★☆☆“). */
    public static String stars(int quality) {
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= MAX_QUALITY; i++) {
            out.append(i <= quality ? '★' : '☆');
        }
        return out.toString();
    }

    /** Der Sud einer Flasche, oder keiner (keine Flasche Sud oder gepanscht). */
    public static @Nullable BrewKind mustKind(ItemStack stack) {
        if (!stack.is(Brewery.BREW_MUST.get())) {
            return null;
        }
        Brew brew = stack.get(ModDataComponents.BREW.get());
        return brew == null ? null : brew.kind().orElse(null);
    }
}
