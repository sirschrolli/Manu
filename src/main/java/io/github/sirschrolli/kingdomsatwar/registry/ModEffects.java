package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Die eigenen Zustände (seit 0.80).
 * <ul>
 *     <li><b>Zweites Leben:</b> Der Apfel der Unsterblichkeit hält einmal den Tod auf (siehe {@code relic.PowerApples}).</li>
 *     <li><b>Flugbann</b> (seit 0.82): Wen der Bannpfeil eines Bosses trifft, der kann nicht mehr gleiten – dafür tut der
 *     Sturz weniger weh (siehe {@code entity.boss.sky.FlightBan}).</li>
 * </ul>
 */
public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, KingdomsAtWar.MODID);

    public static final DeferredHolder<MobEffect, MobEffect> SECOND_LIFE = EFFECTS.register("second_life",
            () -> new Simple(MobEffectCategory.BENEFICIAL, 0xFFD24A));

    /**
     * Flugbann: Das Merkmal „Gleitflug“ ist abgeschaltet (Elytren und alle Schwingen tragen nicht), Milch hilft nicht; der
     * Sturz tut um 60 % weniger weh.
     */
    public static final DeferredHolder<MobEffect, MobEffect> FLIGHT_BAN = EFFECTS.register("flight_ban",
            () -> new Simple(MobEffectCategory.HARMFUL, 0x8FA0C8).addAttributeModifier(net.neoforged.neoforge.common.NeoForgeMod.GLIDING_FLIGHT,
                    KingdomsAtWar.id("effect.flight_ban"), -1.0, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /**
     * Knoblauchatem (seit 2.2): Vampire meiden, wer eingelegten Knoblauch gegessen hat – sie greifen ihn nicht an (siehe
     * {@code brewing.Pantry}).
     */
    public static final DeferredHolder<MobEffect, MobEffect> GARLIC_BREATH = EFFECTS.register("garlic_breath",
            () -> new Simple(MobEffectCategory.BENEFICIAL, 0xE8E0C0));

    // =====================================================================================
    // Die Tränke von 2.0 (siehe ModPotions; was nicht über Merkmale geht, steht in potion.PotionEffects)
    // =====================================================================================

    /** Tiefenatem: länger Luft, unter Wasser so schnell abbauen wie an Land, flinker schwimmen. */
    public static final DeferredHolder<MobEffect, MobEffect> DEEP_BREATH = EFFECTS.register("deep_breath",
            () -> new Simple(MobEffectCategory.BENEFICIAL, 0x3FB8D6)
                    .addAttributeModifier(Attributes.OXYGEN_BONUS, KingdomsAtWar.id("effect.deep_breath.oxygen"), 2.0, AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.SUBMERGED_MINING_SPEED, KingdomsAtWar.id("effect.deep_breath.mining"),
                            AttributeModifier.Operation.ADD_VALUE, amplifier -> 0.8)
                    .addAttributeModifier(Attributes.WATER_MOVEMENT_EFFICIENCY, KingdomsAtWar.id("effect.deep_breath.water"), 0.33,
                            AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(net.neoforged.neoforge.common.NeoForgeMod.SWIM_SPEED, KingdomsAtWar.id("effect.deep_breath.swim"), 0.25,
                            AttributeModifier.Operation.ADD_MULTIPLIED_BASE));

    /** Steinhaut: Rüstung und Härte wie aus Fels, man wird kaum zurückgestoßen – dafür ist man etwas langsamer. */
    public static final DeferredHolder<MobEffect, MobEffect> STONE_SKIN = EFFECTS.register("stone_skin",
            () -> new Simple(MobEffectCategory.BENEFICIAL, 0x8E8A80)
                    .addAttributeModifier(Attributes.ARMOR, KingdomsAtWar.id("effect.stone_skin.armor"), 4.0, AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.ARMOR_TOUGHNESS, KingdomsAtWar.id("effect.stone_skin.toughness"), 2.0, AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, KingdomsAtWar.id("effect.stone_skin.knockback"), 0.25,
                            AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED, KingdomsAtWar.id("effect.stone_skin.speed"), -0.08,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Chaosrausch: schneller und härter zuschlagen – doch der Rausch zehrt am Hunger. */
    public static final DeferredHolder<MobEffect, MobEffect> CHAOS_FRENZY = EFFECTS.register("chaos_frenzy",
            () -> new io.github.sirschrolli.kingdomsatwar.potion.PotionEffects.ChaosFrenzy(0xC2368E)
                    .addAttributeModifier(Attributes.ATTACK_SPEED, KingdomsAtWar.id("effect.chaos_frenzy.speed"), 0.25,
                            AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
                    .addAttributeModifier(Attributes.ATTACK_DAMAGE, KingdomsAtWar.id("effect.chaos_frenzy.damage"), 1.5, AttributeModifier.Operation.ADD_VALUE));

    /** Sternenschritt: leichtfüßig – ganze Blöcke hinauf ohne zu springen, schneller, und Stürze tun weniger weh. */
    public static final DeferredHolder<MobEffect, MobEffect> STAR_STRIDE = EFFECTS.register("star_stride",
            () -> new Simple(MobEffectCategory.BENEFICIAL, 0xD6CCFF)
                    .addAttributeModifier(Attributes.STEP_HEIGHT, KingdomsAtWar.id("effect.star_stride.step"), 0.5, AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED, KingdomsAtWar.id("effect.star_stride.speed"), 0.12,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.SAFE_FALL_DISTANCE, KingdomsAtWar.id("effect.star_stride.fall"), 3.0, AttributeModifier.Operation.ADD_VALUE));

    /** Feenglück: Glück – bessere Beute in Truhen und beim Angeln. */
    public static final DeferredHolder<MobEffect, MobEffect> FAE_FORTUNE = EFFECTS.register("fae_fortune",
            () -> new Simple(MobEffectCategory.BENEFICIAL, 0xF3A0E8)
                    .addAttributeModifier(Attributes.LUCK, KingdomsAtWar.id("effect.fae_fortune.luck"), 1.5, AttributeModifier.Operation.ADD_VALUE));

    /** Gluthaut: Feuer und Lava tun nichts; wer einen im Nahkampf trifft, fängt Feuer. */
    public static final DeferredHolder<MobEffect, MobEffect> EMBER_SKIN = EFFECTS.register("ember_skin",
            () -> new io.github.sirschrolli.kingdomsatwar.potion.PotionEffects.EmberSkin(0xE2581E));

    /** Läuterung: vertreibt nach und nach alles Schädliche (Gift, Schwäche, Verdorrung, Langsamkeit …). */
    public static final DeferredHolder<MobEffect, MobEffect> PURIFICATION = EFFECTS.register("purification",
            () -> new io.github.sirschrolli.kingdomsatwar.potion.PotionEffects.Purification(0xFFB4CE));

    /**
     * Ausgeruht (seit 3.2.6): nach einer Nacht im gemieteten Zimmer einer Herberge – einen Tag lang heilt man wieder so schnell, als gäbe
     * es die Härte nicht ({@code rules.Hardness}), und bekommt ein Viertel mehr Erfahrung ({@code inn.Inn}, {@code hero.HeroLevel}).
     */
    public static final DeferredHolder<MobEffect, MobEffect> WELL_RESTED = EFFECTS.register("well_rested",
            () -> new Simple(MobEffectCategory.BENEFICIAL, 0xF2C46B));

    /**
     * Versteinerung (seit 3.4.0): der Blick des Basilisken kriecht in die Glieder – je Stufe (I bis III) langsamer und schwerfälliger.
     * Woher die Stufe kommt und wie der Stein wieder bröckelt, steht in {@code entity.creature.basilisk.StoneGaze}; Milch hilft nicht.
     */
    public static final DeferredHolder<MobEffect, MobEffect> PETRIFYING = EFFECTS.register("petrifying",
            () -> new Simple(MobEffectCategory.HARMFUL, 0xA4A496)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED, KingdomsAtWar.id("effect.petrifying.speed"), -0.15,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.ATTACK_SPEED, KingdomsAtWar.id("effect.petrifying.attack"), -0.12,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /**
     * Versteinert (seit 3.4.0): ganz zu Stein – kein Schritt, kein Sprung, kein Schlag, nichts in die Hand nehmen; die Steinschicht hält
     * ein Viertel jedes Treffers ab. Danach springt der Stein auf (siehe {@code entity.creature.basilisk.StoneGaze}).
     */
    public static final DeferredHolder<MobEffect, MobEffect> PETRIFIED = EFFECTS.register("petrified",
            () -> new io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.StoneGaze.Petrified(0x8C8C80)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED, KingdomsAtWar.id("effect.petrified.speed"), -1.0,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.FLYING_SPEED, KingdomsAtWar.id("effect.petrified.flying"), -1.0,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.JUMP_STRENGTH, KingdomsAtWar.id("effect.petrified.jump"), -1.0,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, KingdomsAtWar.id("effect.petrified.knockback"), 1.0,
                            AttributeModifier.Operation.ADD_VALUE));

    /**
     * Blutung (seit 3.7.5): nach dem Treffer eines Widerhakenpfeils jede Sekunde ein halbes Herz, durch jede Rüstung – Untote und Wesen
     * ohne Blut bluten nicht (siehe {@code fletching.Bleeding}).
     */
    public static final DeferredHolder<MobEffect, MobEffect> BLEEDING = EFFECTS.register("bleeding",
            () -> new io.github.sirschrolli.kingdomsatwar.fletching.Bleeding(0x9A1414));

    /**
     * Gelähmt (seit 2.0): Der Strom des Blitzaals fährt einem in die Glieder – anderthalb Sekunden lang kommt man kaum vom Fleck (siehe
     * {@code entity.sea.deep.Paralysis}; was man davon sieht, zeigt {@code client.sea.DeepSeaClient}).
     */
    public static final DeferredHolder<MobEffect, MobEffect> PARALYZED = EFFECTS.register("paralyzed",
            () -> new io.github.sirschrolli.kingdomsatwar.entity.sea.deep.Paralysis(0x6FD8FF)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED, KingdomsAtWar.id("effect.paralyzed.speed"), -0.85,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.JUMP_STRENGTH, KingdomsAtWar.id("effect.paralyzed.jump"), -0.7,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.ATTACK_SPEED, KingdomsAtWar.id("effect.paralyzed.attack"), -0.5,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /**
     * Zerbeulte Rüstung (seit 1.0 Beta 8): Der Rüstungsbrecher eines Monsters hat eine Delle in den Panzer geschlagen – eine
     * Weile hält die Rüstung weniger ab (je Stufe vier Punkte Rüstung und einen Punkt Härte). Milch hilft, wie bei allem.
     */
    public static final DeferredHolder<MobEffect, MobEffect> DENTED_ARMOR = EFFECTS.register("dented_armor",
            () -> new Simple(MobEffectCategory.HARMFUL, 0x8C7A62)
                    .addAttributeModifier(Attributes.ARMOR, KingdomsAtWar.id("effect.dented_armor.armor"), -4.0, AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.ARMOR_TOUGHNESS, KingdomsAtWar.id("effect.dented_armor.toughness"), -1.0,
                            AttributeModifier.Operation.ADD_VALUE));

    private ModEffects() {}

    /** Ein Zustand ohne eigenes Verhalten (was er bewirkt, tun seine Merkmale oder die Ereignisse der Mod). */
    private static final class Simple extends MobEffect {
        Simple(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}
