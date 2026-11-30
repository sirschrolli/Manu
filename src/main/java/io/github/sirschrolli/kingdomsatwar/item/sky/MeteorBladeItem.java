package io.github.sirschrolli.kingdomsatwar.item.sky;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.phys.Vec3;

/**
 * Die Meteorklinge (seit 2.4.2): aus Meteoreisen geschmiedet, schwer und dunkel. Wer mit ihr aus dem Sprung zuschlägt (ein
 * kritischer Treffer), schlägt ein wie ein Meteorit: Eine Druckwelle trifft alles um das Ziel herum ({@value #SHOCK_DAMAGE}
 * Schaden, im Umkreis von {@value #SHOCK_RADIUS} Blöcken) und wirft es zurück – nur nicht den, der schlägt, und nicht, was ihm
 * gehört.
 */
public class MeteorBladeItem extends Item {
    public static final float SHOCK_DAMAGE = 4.0f;
    public static final double SHOCK_RADIUS = 2.5;

    public MeteorBladeItem(Properties properties) {
        super(properties);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (attacker instanceof Player player && falling(player) && target.level() instanceof ServerLevel level) {
            shock(level, player, target);
        }
    }

    /** Ein Sprungschlag: fallend, nicht am Boden, nicht im Wasser, nicht an der Leiter, nicht fliegend. */
    static boolean falling(Player player) {
        return player.fallDistance > 0.0 && !player.onGround() && !player.onClimbable() && !player.isInWater() && !player.isPassenger()
                && !player.getAbilities().flying;
    }

    /** Die Druckwelle um das Ziel. */
    public static int shock(ServerLevel level, Player player, LivingEntity target) {
        Vec3 center = target.position();
        int hit = 0;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(SHOCK_RADIUS), e -> e != player
                && e != target && e.isAlive() && !e.isSpectator() && !(e instanceof OwnableEntity owned && player.equals(owned.getOwner()))
                && !e.isAlliedTo(player) && e.distanceToSqr(center) <= (SHOCK_RADIUS + 1.0) * (SHOCK_RADIUS + 1.0))) {
            if (victim.hurtServer(level, level.damageSources().playerAttack(player), SHOCK_DAMAGE)) {
                Vec3 away = victim.position().subtract(center).multiply(1.0, 0.0, 1.0);
                away = away.lengthSqr() < 1.0e-4 ? new Vec3(0.0, 0.0, 0.0) : away.normalize();
                victim.push(away.x * 0.7, 0.35, away.z * 0.7);
                victim.needsSync = true;
                hit++;
            }
        }
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y + 0.3, center.z, 1, 0.0, 0.0, 0.0, 0.0);
        // die Druckwelle wirft ringsum Staub vom Boden auf (wie ein Schlag mit dem Streitkolben) …
        level.levelEvent(LevelEvent.PARTICLES_SMASH_ATTACK, target.getOnPos(), 360);
        // … und lässt einen Ring aus Feuer zurück
        for (int i = 0; i < 28; i++) {
            double a = i * Math.PI * 2.0 / 28;
            double x = center.x + Math.cos(a) * SHOCK_RADIUS;
            double z = center.z + Math.sin(a) * SHOCK_RADIUS;
            level.sendParticles(ParticleTypes.FLAME, x, center.y + 0.15, z, 2, 0.08, 0.05, 0.08, 0.02);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, x, center.y + 0.2, z, 1, 0.05, 0.05, 0.05, 0.01);
        }
        level.sendParticles(ParticleTypes.LAVA, center.x, center.y + 0.3, center.z, 6, 0.4, 0.1, 0.4, 0.0);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6f, 1.4f);
        return hit;
    }
}
