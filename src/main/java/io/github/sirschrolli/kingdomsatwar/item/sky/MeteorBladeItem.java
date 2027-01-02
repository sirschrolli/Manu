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
        return blast(level, player, target, target.position(), SHOCK_DAMAGE, SHOCK_RADIUS, 0.7);
    }

    /**
     * Eine Druckwelle wie beim Einschlag eines Meteoriten (seit 1.0 Beta 11 auch für den Meteorring und die Bolzen der
     * Meteorarmbrust): {@code damage} Schaden für alles im Umkreis {@code radius} um {@code center}, das zurückgeworfen wird –
     * nur nicht für {@code player}, {@code spare} (das Ziel, das schon getroffen ist), was ihm gehört und was mit ihm verbündet ist.
     * Blöcke bleiben heil. {@code push}: wie weit es wirft (die Klinge 0,7). Gibt zurück, wie viele getroffen wurden.
     */
    public static int blast(ServerLevel level, Player player, @org.jspecify.annotations.Nullable LivingEntity spare, Vec3 center, float damage,
            double radius, double push) {
        int hit = 0;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(center, center).inflate(radius + 1.0),
                e -> e != player && e != spare && e.isAlive() && !e.isSpectator() && !(e instanceof OwnableEntity owned && player.equals(owned.getOwner()))
                        && !e.isAlliedTo(player) && e.distanceToSqr(center) <= (radius + 1.0) * (radius + 1.0))) {
            if (victim.hurtServer(level, level.damageSources().playerAttack(player), damage)) {
                Vec3 away = victim.position().subtract(center).multiply(1.0, 0.0, 1.0);
                away = away.lengthSqr() < 1.0e-4 ? new Vec3(0.0, 0.0, 0.0) : away.normalize();
                victim.push(away.x * push, push * 0.5, away.z * push);
                victim.needsSync = true;
                hit++;
            }
        }
        boolean small = radius < SHOCK_RADIUS;
        level.sendParticles(small ? ParticleTypes.SMALL_FLAME : ParticleTypes.EXPLOSION, center.x, center.y + 0.3, center.z, small ? 12 : 1,
                small ? 0.25 : 0.0, small ? 0.15 : 0.0, small ? 0.25 : 0.0, small ? 0.04 : 0.0);
        // die Druckwelle wirft ringsum Staub vom Boden auf (wie ein Schlag mit dem Streitkolben) …
        level.levelEvent(LevelEvent.PARTICLES_SMASH_ATTACK, net.minecraft.core.BlockPos.containing(center.x, center.y - 0.2, center.z),
                small ? 120 : 360);
        // … und lässt einen Ring aus Feuer zurück
        int ring = small ? 16 : 28;
        for (int i = 0; i < ring; i++) {
            double a = i * Math.PI * 2.0 / ring;
            double x = center.x + Math.cos(a) * radius;
            double z = center.z + Math.sin(a) * radius;
            level.sendParticles(ParticleTypes.FLAME, x, center.y + 0.15, z, small ? 1 : 2, 0.08, 0.05, 0.08, 0.02);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, x, center.y + 0.2, z, 1, 0.05, 0.05, 0.05, 0.01);
        }
        level.sendParticles(ParticleTypes.LAVA, center.x, center.y + 0.3, center.z, small ? 2 : 6, 0.4, 0.1, 0.4, 0.0);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, small ? 0.35f : 0.6f,
                small ? 1.7f : 1.4f);
        return hit;
    }
}
