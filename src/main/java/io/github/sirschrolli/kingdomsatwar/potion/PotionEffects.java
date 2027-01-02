package io.github.sirschrolli.kingdomsatwar.potion;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Die Tränke von 2.0: was ihre Wirkungen über die Merkmale hinaus tun – Chaosrausch zehrt am Hunger, Gluthaut schützt vor Feuer
 * und entzündet Angreifer, Läuterung vertreibt Schädliches. Gebraut werden sie nach den Rezepten aus {@code datagen.ModBrewing}.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class PotionEffects {
    private PotionEffects() {}

    /** Chaosrausch: jede Sekunde ein wenig Hunger (mit der Stärke mehr). */
    public static final class ChaosFrenzy extends MobEffect {
        public ChaosFrenzy(int color) {
            super(MobEffectCategory.BENEFICIAL, color);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
            return tickCount % 20 == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            if (mob instanceof Player player) {
                player.causeFoodExhaustion(0.6f * (amplification + 1));
            }
            return true;
        }
    }

    /** Gluthaut: wer einen im Nahkampf trifft, fängt Feuer (Feuerschaden selbst fängt das Ereignis unten ab). */
    public static final class EmberSkin extends MobEffect {
        public EmberSkin(int color) {
            super(MobEffectCategory.BENEFICIAL, color);
        }

        @Override
        public void onMobHurt(ServerLevel level, LivingEntity mob, int amplifier, DamageSource source, float damage) {
            Entity attacker = source.getEntity();
            if (attacker instanceof LivingEntity living && attacker != mob && source.getDirectEntity() == attacker) {
                living.igniteForSeconds(3.0f + 2.0f * amplifier);
            }
        }
    }

    /** Läuterung: alle zwei Sekunden (stärker: jede) verschwindet ein schädlicher Zustand. */
    public static final class Purification extends MobEffect {
        public Purification(int color) {
            super(MobEffectCategory.BENEFICIAL, color);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
            return tickCount % (amplification > 0 ? 20 : 40) == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            for (MobEffectInstance effect : mob.getActiveEffects()) {
                if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                    mob.removeEffect(effect.getEffect());
                    break;
                }
            }
            return true;
        }
    }

    /** Gluthaut: Feuer, Lava und brennender Boden tun nichts. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypeTags.IS_FIRE) && event.getEntity().hasEffect(ModEffects.EMBER_SKIN)) {
            event.setCanceled(true);
        }
    }
}
