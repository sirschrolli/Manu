package io.github.sirschrolli.kingdomsatwar.knight;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

/**
 * Berittener Kampf (seit 2.5.2):
 * <ul>
 *     <li><b>Reiterhieb:</b> Ein Hieb aus dem Sattel (Schwert, Axt, Keule – keine Lanze, die sticht) trifft mit dem Schwung des
 *     Rosses: ab einem flotten Trab ({@value #RIDE_SPEED} Blöcke je Sekunde) härter, im vollen Galopp bis anderthalbfach – mit
 *     den Funken eines kritischen Treffers. Vom Pferd aus gibt es sonst keine kritischen Treffer.</li>
 *     <li><b>Aus dem Sattel:</b> Wen eine eingelegte Lanze (oder ein Speer) aus dem Sattel hebt, der taumelt kurz.</li>
 *     <li><b>Splitter:</b> Trifft die Ritterlanze mit voller Wucht (ab {@value #SPLINTER}), splittert Holz.</li>
 * </ul>
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class MountedCombat {
    /** Ab dieser Geschwindigkeit des Rosses (Blöcke je Sekunde) ist ein Hieb ein Reiterhieb. */
    public static final double RIDE_SPEED = 4.0;
    /** So viel härter trifft der Reiterhieb höchstens (im vollen Galopp). */
    public static final float MAX_BONUS = 0.5f;
    /** Ab dieser Wucht splittert die Ritterlanze. */
    public static final float SPLINTER = 14.0f;
    /** So lange taumelt, wer aus dem Sattel gehoben wurde (Ticks). */
    public static final int STAGGER_TICKS = 40;

    private MountedCombat() {}

    /** Der Reiterhieb: so viel härter (Faktor) trifft ein Hieb aus dem Sattel bei dieser Geschwindigkeit des Rosses. */
    public static float rideMultiplier(double speed) {
        if (speed < RIDE_SPEED) {
            return 1.0f;
        }
        return 1.0f + (float) Math.min(MAX_BONUS, (speed - 2.0) / 22.0);
    }

    /**
     * Wie viel härter (Faktor) dieser Hieb aus dem Sattel trifft: nur mit vollem Schwung ({@code strength} über 0,9), nur vom Pferd
     * (auch Esel, Maultier, Kamel) aus und nicht mit einer Lanze oder einem Speer – die stechen eingelegt.
     */
    public static float rideBonus(Player player, Entity target, float strength) {
        if (!(player.getVehicle() instanceof AbstractHorse) || !(target instanceof LivingEntity) || strength <= 0.9f
                || player.getWeaponItem().has(DataComponents.KINETIC_WEAPON)) {
            return 1.0f;
        }
        return rideMultiplier(KineticWeapon.getMotion(player).horizontalDistance());
    }

    @SubscribeEvent
    static void onCriticalHit(CriticalHitEvent event) {
        Player player = event.getEntity();
        if (!(player instanceof ServerPlayer)) {
            return;
        }
        float factor = rideBonus(player, event.getTarget(), player.getAttackStrengthScale(0.5f));
        if (factor > 1.0f) {
            event.setCriticalHit(true);
            event.setDamageMultiplier(Math.max(event.getDamageMultiplier(), factor));
        }
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        DamageSource source = event.getSource();
        if (event.getInflictedDamage() >= SPLINTER && source.is(DamageTypes.SPEAR) && source.getEntity() instanceof LivingEntity attacker
                && attacker.isUsingItem() && KnightLance.is(attacker.getUseItem()) && event.getEntity().level() instanceof ServerLevel level) {
            LivingEntity target = event.getEntity();
            splinter(level, new Vec3(target.getX(), target.getY(0.6), target.getZ()));
        }
    }

    /** Holzsplitter fliegen (ein harter Stoß der Lanze). */
    public static void splinter(ServerLevel level, Vec3 at) {
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.STICK), at.x, at.y, at.z, 14, 0.2, 0.2, 0.2, 0.18);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.PLAYERS, 0.35f, 1.6f);
    }

    /** Wer von einer eingelegten Lanze (oder einem Speer) aus dem Sattel gehoben wird, taumelt kurz. */
    @SubscribeEvent
    static void onDismount(EntityMountEvent event) {
        if (!event.isDismounting() || !(event.getEntityMounting() instanceof LivingEntity rider) || !(rider.level() instanceof ServerLevel)) {
            return;
        }
        LivingEntity attacker = rider.getLastHurtByMob();
        DamageSource last = rider.getLastDamageSource();
        if (attacker == null || last == null || rider.getLastHurtByMobTimestamp() != rider.tickCount || !last.is(DamageTypes.SPEAR)
                || last.getEntity() != attacker || !attacker.isUsingItem() || !attacker.getUseItem().has(DataComponents.KINETIC_WEAPON)) {
            return;
        }
        rider.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STAGGER_TICKS, 2));
        rider.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STAGGER_TICKS, 0));
        if (attacker instanceof ServerPlayer player) {
            Achievements.grant(player, "kingdoms/unhorse");
        }
    }
}
