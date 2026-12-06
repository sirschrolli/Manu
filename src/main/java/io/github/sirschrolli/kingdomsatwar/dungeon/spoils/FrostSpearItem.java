package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import io.github.sirschrolli.kingdomsatwar.knight.ThrowingWeaponItem;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * Der Frostspeer (Dungeonbeute, seit 3.2.5): ein Speer mit einer Spitze aus Eis, das nicht schmilzt. Man holt ihn aus wie einen
 * Dreizack und wirft ihn (oder sticht mit ihm zu); jeder Treffer verlangsamt, und jeder dritte Treffer am selben Gegner friert ihn für
 * einige Augenblicke ein. Anders als die Wurfspeere der Ritter zerbricht er nie.
 */
public class FrostSpearItem extends ThrowingWeaponItem {
    /** So lange verlangsamt ein Treffer (Ticks). */
    public static final int SLOW_TICKS = 60;
    /** So lange hält das Einfrieren (Ticks). */
    public static final int FREEZE_TICKS = 70;
    /** Der wievielte Treffer einfriert. */
    public static final int FREEZE_EVERY = 3;

    /** Wie oft jeder Gegner seit dem letzten Einfrieren getroffen wurde. */
    private static final Map<UUID, Integer> HITS = new HashMap<>();

    public FrostSpearItem(Properties properties) {
        super(Kind.JAVELIN, properties);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (target.level() instanceof ServerLevel level) {
            chill(level, target);
        }
    }

    /** Ein Treffer des Frostspeers (geworfen oder gestochen): verlangsamt; jeder dritte friert ein. */
    public static void chill(ServerLevel level, LivingEntity victim) {
        victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, 1, false, true, true));
        level.sendParticles(ParticleTypes.SNOWFLAKE, victim.getX(), victim.getY(0.6), victim.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
        int hits = HITS.merge(victim.getUUID(), 1, Integer::sum);
        if (hits >= FREEZE_EVERY) {
            HITS.remove(victim.getUUID());
            freeze(level, victim);
        }
        if (HITS.size() > 512) {
            HITS.clear();
        }
    }

    /** Eingefroren: kaum ein Schritt, kaum ein Schlag, und die Kälte beißt. */
    public static void freeze(ServerLevel level, LivingEntity victim) {
        victim.setTicksFrozen(victim.getTicksRequiredToFreeze() + FREEZE_TICKS * 2);
        victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, FREEZE_TICKS, 5, false, true, true));
        victim.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, FREEZE_TICKS, 2, false, false, true));
        victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, FREEZE_TICKS, 1, false, false, true));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), victim.getX(), victim.getY(0.5),
                victim.getZ(), 30, 0.35, 0.6, 0.35, 0.1);
        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.POWDER_SNOW_BREAK, SoundSource.PLAYERS, 1.2f, 0.6f);
        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.6f, 1.6f);
    }
}
