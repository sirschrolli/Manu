package io.github.sirschrolli.kingdomsatwar.fletching;

import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/**
 * Die Blutung (seit 3.7.5): Wen die Widerhaken eines Pfeils treffen, der blutet – jede Sekunde ein halbes Herz, durch jede Rüstung
 * ({@link ModDamageTypes#BLEEDING}: „… ist verblutet“), und dunkle Tropfen fallen. Untote und Wesen ohne Blut (Golems, Schleime,
 * Glutgeister …, Tag {@code kingdomsatwar:bloodless}) bluten nicht.
 */
public final class Bleeding extends MobEffect {
    /** Alle so viele Takte ein halbes Herz. */
    public static final int INTERVAL = 20;

    public Bleeding(int color) {
        super(MobEffectCategory.HARMFUL, color);
    }

    /** Blutet dieses Wesen überhaupt? */
    public static boolean bleeds(LivingEntity mob) {
        return !mob.is(EntityTypeTags.UNDEAD) && !mob.is(ModTags.EntityTypes.BLOODLESS);
    }

    /** Lässt das Wesen {@code ticks} Takte lang bluten – wenn es Blut hat. Gibt zurück, ob es nun blutet. */
    public static boolean inflict(LivingEntity mob, int ticks, @Nullable Entity source) {
        return bleeds(mob) && mob.addEffect(new MobEffectInstance(ModEffects.BLEEDING, ticks, 0), source);
    }

    /** Der Schaden der Blutung. */
    public static DamageSource source(Level level) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ModDamageTypes.BLEEDING));
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int remaining, int amplifier) {
        return remaining % INTERVAL == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplifier) {
        if (!bleeds(mob)) {
            return false;
        }
        mob.hurtServer(level, source(level), 1.0f + amplifier);
        // dunkle Tropfen spritzen und fallen
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHER_WART_BLOCK.defaultBlockState()), mob.getX(),
                mob.getY(0.55), mob.getZ(), 6, mob.getBbWidth() * 0.25, mob.getBbHeight() * 0.15, mob.getBbWidth() * 0.25, 0.08);
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.REDSTONE_BLOCK.defaultBlockState()), mob.getX(),
                mob.getY(0.5), mob.getZ(), 4, mob.getBbWidth() * 0.3, mob.getBbHeight() * 0.2, mob.getBbWidth() * 0.3, 0.0);
        return true;
    }
}
