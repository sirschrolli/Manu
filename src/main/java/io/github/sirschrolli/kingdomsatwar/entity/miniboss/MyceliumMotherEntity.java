package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/**
 * Die Myzelmutter (seit 3.3.5): die Endgegnerin der Pilzhöhle – ein Geschöpf, das aus dem Geflecht unter der Erde gewachsen ist: ein
 * Leib aus weißen Fäden, die sich zu einer gebeugten Gestalt verflechten, lange Arme, die in Wurzelfingern enden, und statt eines Kopfs
 * eine Krone aus Pilzhüten, die türkis leuchten; aus dem Rücken wachsen weitere Hüte, und unter ihr kriechen Fäden über den Boden. Ihre
 * Künste:
 * <ul>
 *     <li><b>Myzelriss</b> – der Boden reißt in einer Linie auf, Wurzelfäden peitschen heraus;</li>
 *     <li><b>Leuchtblüte</b> – um ihr Ziel wachsen leuchtende Giftblüten, öffnen sich und stoßen Sporen aus;</li>
 *     <li><b>Fadenkokon</b> – weiße Fäden spinnen ihr Ziel ein;</li>
 *     <li><b>Brut</b> – aus dem Boden wachsen Schirmlinge;</li>
 *     <li><b>Sporennova</b> (nur in Rage) – die Hüte auf ihrem Rücken leuchten auf, dann bricht eine Welle aus Sporen los.</li>
 * </ul>
 */
public class MyceliumMotherEntity extends FungalBossEntity {
    public static final float MAX_HEALTH = 220.0f;
    public static final float SCALE = 1.6f;
    public static final int GLOW = 0x5AE8D0;
    public static final int MYCEL = 0xE8E2D2;
    private static final RealmArts.Look GLOW_LOOK = new RealmArts.Look(GLOW, new DustParticleOptions(GLOW, 1.4f), SoundEvents.SPORE_BLOSSOM_PLACE,
            SoundEvents.PUFFER_FISH_BLOW_OUT, 0.6f);
    private static final RealmArts.Look MYCEL_LOOK = new RealmArts.Look(MYCEL, new DustParticleOptions(MYCEL, 1.2f), SoundEvents.ROOTS_BREAK,
            SoundEvents.MOSS_BREAK, 0.5f);
    private static final RealmArts.Look ROOT_LOOK = new RealmArts.Look(0x7A5A3A, new BlockParticleOption(ParticleTypes.BLOCK,
            Blocks.MYCELIUM.defaultBlockState()), SoundEvents.ROOTED_DIRT_BREAK, SoundEvents.ROOTS_BREAK, 0.5f);

    public MyceliumMotherEntity(EntityType<? extends MyceliumMotherEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE);
    }

    @Override
    protected int sporeColor() {
        return GLOW;
    }

    @Override
    protected void arts(MiniBossCore core) {
        core.special(new RealmArts.Rift("mycel_rift", this, ROOT_LOOK, SpellFxEntity.Kind.VINE, 0xD8D0B8, 1.2f, 8, 8.0f, 4, 120, 40, false,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 60, 2)))
                .special(new RealmArts.Barrage("glow_bloom", this, GLOW_LOOK, SpellFxEntity.Kind.FLOWER, 5, 4.5, 1.8, 22, 8.0f, 5, 100, 40, false,
                        RealmArts.OnHit.effect(MobEffects.POISON, 80, 1)))
                .special(new RealmArts.Bind("thread_cocoon", this, MYCEL_LOOK, SpellFxEntity.Kind.WEB, 18, 50, 5.0f, 4, 150, 50, false,
                        RealmArts.OnHit.effect(MobEffects.NAUSEA, 100, 0)))
                .special(new RealmArts.Summon("brood", this, MYCEL_LOOK, ModEntities.SHROOM_WALKER::get, 2, 4, 26, 3, 300, 80, false, minion -> {}))
                .special(new RealmArts.Nova("spore_nova", this, GLOW_LOOK, 6.5, 22, 10.0f, 1.0, 5, 160, 40, true,
                        RealmArts.OnHit.effect(MobEffects.NAUSEA, 160, 0)));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            // die Wurzelfinger: Gift, in Rage dazu Schwäche
            living.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1), this);
            if (this.isEnraged()) {
                living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), this);
            }
        }
        return hit;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.MYCELIUM_MOTHER.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.MYCELIUM_MOTHER.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.MYCELIUM_MOTHER.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.94f + this.random.nextFloat() * 0.08f;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.MYCELIUM_MOTHER.step().get(), 0.8f, 1.0f);
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.MYCELIUM_MOTHER.ambient().get(), 2.2f, 0.8f);
        this.core.sound(SoundEvents.SPORE_BLOSSOM_PLACE, 2.4f, 0.5f);
        level.sendParticles(new DustParticleOptions(GLOW, 1.8f), this.getX(), this.getY(0.8), this.getZ(), 80, 1.4, 1.2, 1.4, 0.05);
        level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, this.getX(), this.getY(0.8), this.getZ(), 60, 2.0, 1.4, 2.0, 0.02);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.MYCELIUM_MOTHER.hurt().get(), 2.2f, 0.75f);
        level.sendParticles(new DustParticleOptions(GLOW, 2.4f), this.getX(), this.getY(0.6), this.getZ(), 140, 2.0, 1.4, 2.0, 0.08);
        this.speed(0.3);
    }

    @Override
    public void onSleep(ServerLevel level) {
        this.speed(0.26);
    }
}
