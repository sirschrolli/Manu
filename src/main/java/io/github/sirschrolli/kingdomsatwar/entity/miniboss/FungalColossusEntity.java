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
 * Der Pilzkoloss (seit 3.3.5): der Wächter der Pilzhöhle – ein Riese aus Pilzstiel, breit wie ein Fass, mit Armen aus verflochtenem
 * Stielgewebe, Fäusten aus Hutfleisch und einem gewaltigen braunen Hut mit hellen Flecken, unter dessen Rand zwei gelbe Augen glimmen;
 * auf seinen Schultern wachsen kleine Pilze. Er bewacht eine Ebene der Höhle. Seine Künste:
 * <ul>
 *     <li><b>Sporenstampf</b> – er stampft auf, Sporen stieben ringsum: Schaden, Rückstoß und Übelkeit;</li>
 *     <li><b>Sporenblüte</b> – um sein Ziel wachsen giftige Blüten aus dem Boden, öffnen sich und stoßen Sporen aus;</li>
 *     <li><b>Wurzelriss</b> – Wurzeln peitschen in einer Linie aus dem Boden;</li>
 *     <li><b>Sporenbläser</b> – aus seinen Schultern purzeln Boviste, die zu Sporenbläsern werden;</li>
 *     <li><b>Sporensturm</b> (nur in Rage) – ein Sog aus Sporen zieht alle zu ihm, dann ein Stoß, der übel macht.</li>
 * </ul>
 */
public class FungalColossusEntity extends FungalBossEntity {
    public static final float MAX_HEALTH = 210.0f;
    public static final float SCALE = 1.5f;
    public static final int SPORES = 0x9A7A4A;
    public static final int BLOOM = 0xC8A050;
    private static final RealmArts.Look SPORE_LOOK = new RealmArts.Look(SPORES, new DustParticleOptions(SPORES, 1.6f),
            SoundEvents.PUFFER_FISH_BLOW_UP, SoundEvents.PUFFER_FISH_BLOW_OUT, 0.5f);
    private static final RealmArts.Look BLOOM_LOOK = new RealmArts.Look(BLOOM, new DustParticleOptions(BLOOM, 1.3f), SoundEvents.SPORE_BLOSSOM_PLACE,
            SoundEvents.PUFFER_FISH_BLOW_OUT, 0.7f);
    private static final RealmArts.Look ROOT_LOOK = new RealmArts.Look(0x7A5A3A, new BlockParticleOption(ParticleTypes.BLOCK,
            Blocks.ROOTED_DIRT.defaultBlockState()), SoundEvents.ROOTED_DIRT_BREAK, SoundEvents.ROOTS_BREAK, 0.6f);

    public FungalColossusEntity(EntityType<? extends FungalColossusEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW);
    }

    @Override
    protected int sporeColor() {
        return SPORES;
    }

    @Override
    protected void arts(MiniBossCore core) {
        core.special(new RealmArts.Nova("spore_stomp", this, SPORE_LOOK, 5.0, 20, 8.0f, 0.9, 4, 130, 40, false,
                        RealmArts.OnHit.effect(MobEffects.NAUSEA, 100, 0)))
                .special(new RealmArts.Barrage("spore_bloom", this, BLOOM_LOOK, SpellFxEntity.Kind.FLOWER, 3, 4.0, 1.8, 22, 7.0f, 4, 120, 40, false,
                        RealmArts.OnHit.effect(MobEffects.POISON, 60, 0)))
                .special(new RealmArts.Rift("root_rift", this, ROOT_LOOK, SpellFxEntity.Kind.VINE, 0x6A8A3A, 1.0f, 7, 7.0f, 4, 140, 40, false,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 60, 1)))
                .special(new RealmArts.Summon("puffers", this, SPORE_LOOK, ModEntities.SPORE_PUFFER::get, 2, 4, 24, 3, 300, 80, false, minion -> {}))
                .special(new RealmArts.Vortex("spore_storm", this, SPORE_LOOK, 8.5, 20, 0.17, 8.0f, 4, 170, 40, true,
                        RealmArts.OnHit.effect(MobEffects.NAUSEA, 140, 0)));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            // die Faust stäubt: ein wenig Übelkeit, in Rage auch schwere Beine
            living.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0), this);
            if (this.isEnraged()) {
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), this);
            }
        }
        return hit;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.FUNGAL_COLOSSUS.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.FUNGAL_COLOSSUS.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.FUNGAL_COLOSSUS.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.94f + this.random.nextFloat() * 0.08f;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.FUNGAL_COLOSSUS.step().get(), 0.9f, 1.0f);
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.FUNGAL_COLOSSUS.ambient().get(), 2.2f, 0.85f);
        this.core.sound(SoundEvents.PUFFER_FISH_BLOW_OUT, 2.4f, 0.4f);
        level.sendParticles(new DustParticleOptions(SPORES, 2.2f), this.getX(), this.getY(0.7), this.getZ(), 80, 1.4, 1.2, 1.4, 0.05);
        level.sendParticles(ParticleTypes.WHITE_ASH, this.getX(), this.getY(0.8), this.getZ(), 60, 1.6, 1.2, 1.6, 0.02);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.FUNGAL_COLOSSUS.hurt().get(), 2.4f, 0.75f);
        level.sendParticles(new DustParticleOptions(SPORES, 2.6f), this.getX(), this.getY(0.6), this.getZ(), 140, 2.0, 1.4, 2.0, 0.08);
        this.speed(0.29);
    }

    @Override
    public void onSleep(ServerLevel level) {
        this.speed(0.25);
    }
}
