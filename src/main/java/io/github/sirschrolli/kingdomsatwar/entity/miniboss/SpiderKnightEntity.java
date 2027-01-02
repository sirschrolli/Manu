package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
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
import org.jspecify.annotations.Nullable;

/**
 * Der Spinnenritter (seit 3.3.4): der Wächter des Spinnennests – halb Ritter, halb Spinne. Auf dem schwarzen Leib einer großen Spinne mit
 * acht gepanzerten Beinen sitzt der Oberkörper eines Kriegers in Chitinplatten, der Helm mit sechs rot glühenden Augen, in der Rechten
 * eine Lanze mit Widerhaken, am linken Arm ein Schild mit der roten Sanduhr. Er bewacht eine Ebene des Nests. Seine Künste:
 * <ul>
 *     <li><b>Abseilen</b> – er verschwindet nach oben in die Dunkelheit und lässt sich an einem Faden in den Rücken seines Ziels herab;</li>
 *     <li><b>Netzwurf</b> – ein Netz, das sein Ziel einspinnt: wer nicht hinaustritt, hängt fest;</li>
 *     <li><b>Giftstoß</b> – grüne Tropfen sammeln sich um ihn, dann ein Stoß ringsum, der vergiftet;</li>
 *     <li><b>Brut</b> – Eiersäcke platzen, Spinnlinge krabbeln heraus;</li>
 *     <li><b>Seidensturm</b> (nur in Rage) – ein Sog aus Fäden zieht alle zu ihm, dann ein Stoß, der langsam macht.</li>
 * </ul>
 */
public class SpiderKnightEntity extends NestBossEntity {
    public static final float MAX_HEALTH = 190.0f;
    public static final float SCALE = 1.25f;
    public static final int SILK = 0xEDEBE0;
    public static final int VENOM = 0x7AC943;
    public SpiderKnightEntity(EntityType<? extends SpiderKnightEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED);
    }

    @Override
    protected void arts(MiniBossCore core) {
        // seit 4.0.2 mit seiner eigenen Stimme (die Looks erst hier, wenn die Klänge sicher angemeldet sind)
        SoundEvent hiss = ModSounds.SPIDER_KNIGHT.ambient().get();
        RealmArts.Look silk = new RealmArts.Look(SILK, ParticleTypes.ITEM_COBWEB, hiss, SoundEvents.WOOL_BREAK, 0.85f);
        RealmArts.Look venom = new RealmArts.Look(VENOM, new DustParticleOptions(VENOM, 1.2f), hiss, SoundEvents.SLIME_SQUISH, 0.9f);
        RealmArts.Look brood = new RealmArts.Look(0xD8D2C0, ParticleTypes.ITEM_COBWEB, SoundEvents.FROGSPAWN_HATCH, hiss, 1.05f);
        core.special(new RealmArts.Blink("rappel", this, silk, 9.0f, 5, 90, 40, false, RealmArts.OnHit.effect(MobEffects.POISON, 60, 0)))
                .special(new RealmArts.Bind("web_throw", this, silk, SpellFxEntity.Kind.WEB, 16, 45, 4.0f, 4, 150, 50, false,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 60, 1)))
                .special(new RealmArts.Nova("venom_thrust", this, venom, 5.0, 20, 8.0f, 0.8, 4, 130, 40, false,
                        RealmArts.OnHit.effect(MobEffects.POISON, 100, 1)))
                .special(new RealmArts.Summon("brood", this, brood, ModEntities.SPIDERLING::get, 3, 6, 24, 3, 300, 80, false, minion -> {}))
                .special(new RealmArts.Vortex("silk_storm", this, silk, 9.0, 20, 0.18, 8.0f, 4, 170, 40, true,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 80, 1)));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 9.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.29)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            // die Widerhaken der Lanze: Gift, in Rage stärker
            living.addEffect(new MobEffectInstance(MobEffects.POISON, this.isEnraged() ? 100 : 60, this.isEnraged() ? 1 : 0), this);
        }
        return hit;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.SPIDER_KNIGHT.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SPIDER_KNIGHT.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SPIDER_KNIGHT.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.94f + this.random.nextFloat() * 0.08f;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.SPIDER_KNIGHT.step().get(), 0.7f, 1.0f);
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.SPIDER_KNIGHT.hurt().get(), 2.2f, 0.85f);
        this.core.sound(ModSounds.SPIDER_KNIGHT.ambient().get(), 2.4f, 0.9f);
        level.sendParticles(ParticleTypes.ITEM_COBWEB, this.getX(), this.getY(0.6), this.getZ(), 60, 1.2, 1.0, 1.2, 0.1);
        level.sendParticles(new DustParticleOptions(VENOM, 1.4f), this.getX(), this.getY(0.8), this.getZ(), 30, 0.8, 0.8, 0.8, 0.05);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.SPIDER_KNIGHT.hurt().get(), 2.4f, 0.75f);
        this.core.sound(ModSounds.SPIDER_KNIGHT.ambient().get(), 2.4f, 0.8f);
        level.sendParticles(ParticleTypes.ITEM_COBWEB, this.getX(), this.getY(0.5), this.getZ(), 120, 1.6, 1.2, 1.6, 0.2);
        this.speed(0.33);
    }

    @Override
    public void onSleep(ServerLevel level) {
        this.speed(0.29);
    }
}
