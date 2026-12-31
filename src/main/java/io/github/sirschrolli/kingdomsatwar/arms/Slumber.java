package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.HeroArms;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jspecify.annotations.Nullable;

/**
 * Schlummer (seit 2.0): Der Schlafpfeil lässt ein Wesen einschlafen – es rührt sich nicht, sieht und hört nichts, bis es getroffen wird oder ausgeschlafen hat. Je
 * größer es ist, desto kürzer schläft es ({@link #LONG} bis {@link #SHORT} Ticks); Bosse gähnen nur. Spieler werden schläfrig: schwere Beine, kurzer Blick.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Slumber {
    public static final int LONG = 260;
    public static final int SHORT = 90;
    /** Ab so viel Leben zählt es als groß. */
    public static final float BIG = 160.0f;

    private Slumber() {}

    /** Schläft es? */
    public static boolean asleep(LivingEntity entity) {
        return entity.hasEffect(HeroArms.SLUMBER);
    }

    /** Lässt ein Wesen einschlafen. Gibt zurück, ob es schläft. */
    public static boolean put(ServerLevel level, LivingEntity victim, @Nullable LivingEntity by) {
        if (victim instanceof Player) {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 3), by);
            victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0), by);
            return false;
        }
        if (!(victim instanceof Mob mob)) {
            return false;
        }
        if (Hardness.isBoss(mob) || victim.getMaxHealth() > 400.0f) {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1));
            level.sendParticles(ParticleTypes.WITCH, victim.getX(), victim.getEyeY(), victim.getZ(), 8, 0.3, 0.2, 0.3, 0.02);
            return false;
        }
        int ticks = Math.round(LONG - (LONG - SHORT) * Math.min(1.0f, victim.getMaxHealth() / BIG));
        if (!victim.addEffect(new MobEffectInstance(HeroArms.SLUMBER, ticks, 0, false, false, false))) {
            return false;
        }
        mob.setTarget(null);
        mob.getNavigation().stop();
        mob.stopUsingItem();
        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.FOX_SLEEP, victim.getSoundSource(), 0.9f, 0.7f);
        level.sendParticles(ParticleTypes.WITCH, victim.getX(), victim.getEyeY(), victim.getZ(), 14, 0.3, 0.2, 0.3, 0.03);
        return true;
    }

    /** Wer getroffen wird, wacht auf. */
    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (event.getInflictedDamage() > 0.0f && asleep(event.getEntity())) {
            event.getEntity().removeEffect(HeroArms.SLUMBER);
        }
    }

    /** Der Zustand: kleine „Z“ steigen auf, der Schläfer vergisst sein Ziel. */
    public static final class Effect extends MobEffect {
        public Effect(int color) {
            super(MobEffectCategory.HARMFUL, color);
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
            if (entity instanceof Mob mob && mob.getTarget() != null) {
                mob.setTarget(null);
            }
            level.sendParticles(ParticleTypes.CLOUD, entity.getX(), entity.getEyeY() + 0.4, entity.getZ(), 1, 0.12, 0.05, 0.12, 0.01);
            level.sendParticles(ParticleTypes.NOTE, entity.getX() + 0.25, entity.getEyeY() + 0.6, entity.getZ(), 1, 0.1, 0.05, 0.1, 0.6);
            return true;
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 16 == 0;
        }
    }
}
