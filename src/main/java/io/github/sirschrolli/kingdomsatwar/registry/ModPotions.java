package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Die eigenen Tränke (seit 2.0), je in drei Fassungen wie bei Minecraft: normal, lang (Redstone) und stark (Glowstone). Gebraut
 * werden sie aus einem seltsamen Trank und einer Zutat aus den Welten (siehe {@code potion.PotionEffects}):
 * <ul>
 *     <li><b>Tiefenatem</b> – Leuchtgelee aus dem Urmeer</li>
 *     <li><b>Steinhaut</b> – Salz aus dem Steinsalz</li>
 *     <li><b>Chaosrausch</b> – Chaosbohnen aus dem Abgrund</li>
 *     <li><b>Sternenschritt</b> – Sternfrucht aus der Leere</li>
 *     <li><b>Feenglück</b> – Feenstaub aus dem Feenreich</li>
 *     <li><b>Gluthaut</b> – Glutschote aus der Unterwelt</li>
 *     <li><b>Läuterung</b> – Rosenquarz aus dem Feenreich</li>
 * </ul>
 */
public final class ModPotions {
    public static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, KingdomsAtWar.MODID);

    public static final DeferredHolder<Potion, Potion> DEEP_BREATH = potion("deep_breath", "deep_breath", ModEffects.DEEP_BREATH, 3600, 0);
    public static final DeferredHolder<Potion, Potion> LONG_DEEP_BREATH = potion("long_deep_breath", "deep_breath", ModEffects.DEEP_BREATH, 9600, 0);
    public static final DeferredHolder<Potion, Potion> STRONG_DEEP_BREATH = potion("strong_deep_breath", "deep_breath", ModEffects.DEEP_BREATH, 1800, 1);

    public static final DeferredHolder<Potion, Potion> STONE_SKIN = potion("stone_skin", "stone_skin", ModEffects.STONE_SKIN, 3600, 0);
    public static final DeferredHolder<Potion, Potion> LONG_STONE_SKIN = potion("long_stone_skin", "stone_skin", ModEffects.STONE_SKIN, 9600, 0);
    public static final DeferredHolder<Potion, Potion> STRONG_STONE_SKIN = potion("strong_stone_skin", "stone_skin", ModEffects.STONE_SKIN, 1800, 1);

    public static final DeferredHolder<Potion, Potion> CHAOS_FRENZY = potion("chaos_frenzy", "chaos_frenzy", ModEffects.CHAOS_FRENZY, 1800, 0);
    public static final DeferredHolder<Potion, Potion> LONG_CHAOS_FRENZY = potion("long_chaos_frenzy", "chaos_frenzy", ModEffects.CHAOS_FRENZY, 4800, 0);
    public static final DeferredHolder<Potion, Potion> STRONG_CHAOS_FRENZY = potion("strong_chaos_frenzy", "chaos_frenzy", ModEffects.CHAOS_FRENZY, 900, 1);

    public static final DeferredHolder<Potion, Potion> STAR_STRIDE = potion("star_stride", "star_stride", ModEffects.STAR_STRIDE, 3600, 0);
    public static final DeferredHolder<Potion, Potion> LONG_STAR_STRIDE = potion("long_star_stride", "star_stride", ModEffects.STAR_STRIDE, 9600, 0);
    public static final DeferredHolder<Potion, Potion> STRONG_STAR_STRIDE = potion("strong_star_stride", "star_stride", ModEffects.STAR_STRIDE, 1800, 1);

    public static final DeferredHolder<Potion, Potion> FAE_FORTUNE = potion("fae_fortune", "fae_fortune", ModEffects.FAE_FORTUNE, 6000, 0);
    public static final DeferredHolder<Potion, Potion> LONG_FAE_FORTUNE = potion("long_fae_fortune", "fae_fortune", ModEffects.FAE_FORTUNE, 12000, 0);
    public static final DeferredHolder<Potion, Potion> STRONG_FAE_FORTUNE = potion("strong_fae_fortune", "fae_fortune", ModEffects.FAE_FORTUNE, 3000, 1);

    public static final DeferredHolder<Potion, Potion> EMBER_SKIN = potion("ember_skin", "ember_skin", ModEffects.EMBER_SKIN, 3600, 0);
    public static final DeferredHolder<Potion, Potion> LONG_EMBER_SKIN = potion("long_ember_skin", "ember_skin", ModEffects.EMBER_SKIN, 9600, 0);
    public static final DeferredHolder<Potion, Potion> STRONG_EMBER_SKIN = potion("strong_ember_skin", "ember_skin", ModEffects.EMBER_SKIN, 1800, 1);

    public static final DeferredHolder<Potion, Potion> PURIFICATION = potion("purification", "purification", ModEffects.PURIFICATION, 1800, 0);
    public static final DeferredHolder<Potion, Potion> LONG_PURIFICATION = potion("long_purification", "purification", ModEffects.PURIFICATION, 4800, 0);
    public static final DeferredHolder<Potion, Potion> STRONG_PURIFICATION = potion("strong_purification", "purification", ModEffects.PURIFICATION, 900, 1);

    private ModPotions() {}

    /** Die Grundnamen (für Texte): je drei Tränke teilen sich einen. */
    public static final List<String> NAMES = List.of("deep_breath", "stone_skin", "chaos_frenzy", "star_stride", "fae_fortune", "ember_skin",
            "purification");

    /** Alle Tränke (für Tests und die Vorführung). */
    public static List<DeferredHolder<Potion, Potion>> all() {
        return List.of(DEEP_BREATH, LONG_DEEP_BREATH, STRONG_DEEP_BREATH, STONE_SKIN, LONG_STONE_SKIN, STRONG_STONE_SKIN, CHAOS_FRENZY,
                LONG_CHAOS_FRENZY, STRONG_CHAOS_FRENZY, STAR_STRIDE, LONG_STAR_STRIDE, STRONG_STAR_STRIDE, FAE_FORTUNE, LONG_FAE_FORTUNE,
                STRONG_FAE_FORTUNE, EMBER_SKIN, LONG_EMBER_SKIN, STRONG_EMBER_SKIN, PURIFICATION, LONG_PURIFICATION, STRONG_PURIFICATION);
    }

    /** Ein Trank; {@code name} ergibt den Text ("item.minecraft.potion.effect.kingdomsatwar." + name). */
    private static DeferredHolder<Potion, Potion> potion(String id, String name, Holder<MobEffect> effect, int duration, int amplifier) {
        return POTIONS.register(id, () -> new Potion(KingdomsAtWar.MODID + "." + name, new MobEffectInstance(effect, duration, amplifier)));
    }
}
