package io.github.sirschrolli.kingdomsatwar.kitchen;

import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Wie gut ein Gericht gelungen ist (1.0 Beta 9): einfach, gut, köstlich oder meisterhaft. Je besser, desto mehr sättigt es, und
 * desto länger wirkt, was es bewirkt; ein meisterhaftes Gericht wirkt dazu eine Stufe stärker (seine erste Wirkung, und nur von I
 * auf II). Die Güte
 * ergibt sich aus den Punkten der Minispiele (0–100, gemittelt) und einem Zuschlag für einen seltenen Fisch.
 */
public enum DishQuality {
    SIMPLE(0, 1.0f, 1.0f, 0, ChatFormatting.GRAY, 0xC8C8C8),
    GOOD(1, 1.15f, 1.25f, 0, ChatFormatting.GREEN, 0x7CDC6C),
    DELICIOUS(2, 1.3f, 1.5f, 0, ChatFormatting.GOLD, 0xFFB640),
    MASTERFUL(3, 1.5f, 2.0f, 1, ChatFormatting.LIGHT_PURPLE, 0xF07CFF);

    /** Ab so vielen Punkten ist ein Gericht gut, köstlich, meisterhaft. */
    public static final int GOOD_FROM = 45;
    public static final int DELICIOUS_FROM = 70;
    public static final int MASTERFUL_FROM = 90;

    /** So viel mehr Nährwert. */
    public final int nutrition;
    /** Um diesen Faktor mehr Sättigung. */
    public final float saturation;
    /** Um diesen Faktor länger wirken die Wirkungen. */
    public final float duration;
    /** Um so viele Stufen stärker wirkt die erste Wirkung. */
    public final int amplifier;
    public final ChatFormatting color;
    public final int rgb;

    DishQuality(int nutrition, float saturation, float duration, int amplifier, ChatFormatting color, int rgb) {
        this.nutrition = nutrition;
        this.saturation = saturation;
        this.duration = duration;
        this.amplifier = amplifier;
        this.color = color;
        this.rgb = rgb;
    }

    public String key() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "kitchen.kingdomsatwar.quality." + this.key();
    }

    public int stars() {
        return this.ordinal();
    }

    public static DishQuality byIndex(int index) {
        DishQuality[] all = values();
        return all[Math.clamp(index, 0, all.length - 1)];
    }

    /** Die Güte aus den Punkten (0–100, mit Fischzuschlag auch mehr). */
    public static DishQuality of(int score) {
        return score >= MASTERFUL_FROM ? MASTERFUL : score >= DELICIOUS_FROM ? DELICIOUS : score >= GOOD_FROM ? GOOD : SIMPLE;
    }

    /** Die Güte eines Gerichts (ohne Angabe: einfach). */
    public static DishQuality of(ItemStack stack) {
        Integer level = stack.get(Kitchen.DISH_QUALITY.get());
        return level == null ? SIMPLE : byIndex(level);
    }

    /** Der Zuschlag für den seltensten Fisch im Gericht (ungewöhnlich +4, selten +8, mystisch +12, legendär +20). */
    public static int fishBonus(FishSpecies.@Nullable Rarity rarity) {
        if (rarity == null) {
            return 0;
        }
        return switch (rarity) {
            case COMMON -> 0;
            case UNCOMMON -> 4;
            case RARE -> 8;
            case EPIC -> 12;
            case LEGENDARY -> 20;
        };
    }

    /** Die Punkte eines Kochgangs: der Durchschnitt der Spiele (je 0–100) und der Fischzuschlag. */
    public static int score(int[] games, FishSpecies.@Nullable Rarity fish) {
        if (games.length == 0) {
            return 0;
        }
        int sum = 0;
        for (int points : games) {
            sum += Math.clamp(points, 0, 100);
        }
        return Math.round(sum / (float) games.length) + fishBonus(fish);
    }
}
