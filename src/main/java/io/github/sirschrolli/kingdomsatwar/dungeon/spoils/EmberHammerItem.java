package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Der Glutkernhammer (Dungeonbeute der Schmiede, seit 3.2.7): ein schwerer Kopf aus Schwarzeisen, in dessen Mitte ein Kern aus Glut
 * nie erkaltet. Jeder Treffer setzt den Getroffenen in Brand; ein Sprungschlag (ein kritischer Treffer) lässt dazu eine Glutwelle
 * über den Boden laufen – alle Feinde im Umkreis von {@link #WAVE_RADIUS} Blöcken nehmen Schaden, fangen Feuer und werden
 * zurückgeworfen. Schwer und langsam, aber hart.
 */
public class EmberHammerItem extends Item {
    public static final int BURN_SECONDS = 4;
    public static final double WAVE_RADIUS = 3.5;
    public static final float WAVE_DAMAGE = 5.0f;

    /** Wer gerade zu einem Sprungschlag ausholt (Spieler, Spielzeit des Schlags). */
    private static final Map<UUID, Long> SLAM = new HashMap<>();

    public EmberHammerItem(Properties properties) {
        super(properties);
    }

    /** Ein kritischer Treffer mit dem Hammer: Gleich nach dem Treffer läuft die Glutwelle. */
    public static void slam(Player player) {
        SLAM.put(player.getUUID(), player.level().getGameTime());
        if (SLAM.size() > 256) {
            SLAM.clear();
        }
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        if (!target.fireImmune()) {
            target.igniteForSeconds(BURN_SECONDS);
        }
        level.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY(0.5), target.getZ(), 6, 0.25, 0.35, 0.25, 0.02);
        Long slam = SLAM.remove(attacker.getUUID());
        if (slam != null && slam == level.getGameTime()) {
            wave(level, attacker, target);
        }
    }

    /** Die Glutwelle um den Getroffenen. Gibt die Zahl der weiteren Getroffenen zurück. */
    public static int wave(ServerLevel level, LivingEntity attacker, LivingEntity center) {
        Vec3 at = center.position();
        DamageSource source = attacker instanceof Player player ? level.damageSources().playerAttack(player)
                : level.damageSources().mobAttack(attacker);
        int hit = 0;
        for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, center.getBoundingBox().inflate(WAVE_RADIUS, 1.5, WAVE_RADIUS),
                e -> e != attacker && e != center && e.isAlive() && e instanceof Enemy
                        && e.position().distanceToSqr(at) <= WAVE_RADIUS * WAVE_RADIUS)) {
            if (foe.hurtServer(level, source, WAVE_DAMAGE)) {
                hit++;
            }
            if (!foe.fireImmune()) {
                foe.igniteForSeconds(3.0f);
            }
            Vec3 away = foe.position().subtract(at).multiply(1.0, 0.0, 1.0);
            away = away.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 0.0) : away.normalize().scale(0.8);
            foe.push(away.x, 0.35, away.z);
        }
        // ein Ring aus Glut und Funken läuft über den Boden
        for (int ring = 1; ring <= 3; ring++) {
            double r = WAVE_RADIUS * ring / 3.0;
            int n = 10 * ring;
            for (int k = 0; k < n; k++) {
                double a = k * Math.PI * 2.0 / n;
                double x = at.x + Math.cos(a) * r;
                double z = at.z + Math.sin(a) * r;
                level.sendParticles(ParticleTypes.FLAME, x, at.y + 0.1, z, 1, 0.05, 0.02, 0.05, 0.01);
                if (k % 3 == 0) {
                    level.sendParticles(ParticleTypes.LAVA, x, at.y + 0.1, z, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MAGMA_BLOCK.defaultBlockState()), at.x, at.y + 0.1, at.z, 30,
                1.2, 0.1, 1.2, 0.15);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.0f, 0.8f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8f, 0.7f);
        return hit;
    }
}
