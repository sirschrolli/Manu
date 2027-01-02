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
 * Die Spinnenkönigin (seit 3.3.4): die Mutter des Nests und sein Endgegner – eine Spinne, so groß wie ein Wagen, schwarz mit einem
 * violetten Schimmer, auf dem Kopf eine Krone aus bleichen Dornen, acht Augen, die bernsteinfarben glühen, und ein gewaltiger Hinterleib,
 * auf dem eine rote Sanduhr prangt. Ihre Künste:
 * <ul>
 *     <li><b>Giftfontänen</b> – grüne Warnkreise um ihr Ziel, dann schießt dort Gift aus dem Boden;</li>
 *     <li><b>Netzgefängnis</b> – Seide wickelt ihr Ziel ein: wer nicht hinaustritt, hängt fest;</li>
 *     <li><b>Brut</b> – Eiersäcke platzen, Spinnlinge krabbeln heraus;</li>
 *     <li><b>Seidensog</b> – Fäden ziehen alle zu ihr, dann beißt sie zu;</li>
 *     <li><b>Giftwolke</b> (nur in Rage) – ein grüner Ring um sie, dann bricht eine Wolke aus Gift los;</li>
 *     <li><b>Von der Decke</b> (seit 2.0) – sie schießt an einem Faden hinauf ins Dunkel und lässt sich auf ihr Ziel fallen.</li>
 * </ul>
 */
public class SpiderQueenEntity extends NestBossEntity {
    public static final float MAX_HEALTH = 200.0f;
    public static final float SCALE = 1.8f;
    public static final int SILK = 0xEDEBE0;
    public static final int VENOM = 0x7AC943;
    public static final int AMBER = 0xFFB030;
    public SpiderQueenEntity(EntityType<? extends SpiderQueenEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE);
    }

    @Override
    protected void arts(MiniBossCore core) {
        // seit 4.0.2 mit ihrer eigenen Stimme (die Looks erst hier, wenn die Klänge sicher angemeldet sind)
        SoundEvent hiss = ModSounds.SPIDER_QUEEN.ambient().get();
        RealmArts.Look silk = new RealmArts.Look(SILK, ParticleTypes.ITEM_COBWEB, hiss, SoundEvents.WOOL_BREAK, 0.8f);
        RealmArts.Look venom = new RealmArts.Look(VENOM, new DustParticleOptions(VENOM, 1.4f), hiss, SoundEvents.SLIME_SQUISH, 0.8f);
        RealmArts.Look brood = new RealmArts.Look(0xD8D2C0, ParticleTypes.ITEM_COBWEB, SoundEvents.FROGSPAWN_HATCH, hiss, 1.0f);
        core.special(new RealmArts.Barrage("venom_fountains", this, venom, SpellFxEntity.Kind.PILLAR, 5, 4.5, 1.6, 22, 8.0f, 5, 100, 40, false,
                        RealmArts.OnHit.effect(MobEffects.POISON, 80, 1)))
                .special(new RealmArts.Bind("web_prison", this, silk, SpellFxEntity.Kind.WEB, 18, 50, 5.0f, 4, 150, 50, false,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 60, 1)))
                .special(new RealmArts.Summon("brood", this, brood, ModEntities.SPIDERLING::get, 4, 8, 26, 3, 300, 80, false, minion -> {}))
                .special(new RealmArts.Vortex("silk_pull", this, silk, 10.0, 22, 0.2, 9.0f, 4, 150, 50, false,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 60, 0)))
                .special(new RealmArts.Nova("poison_cloud", this, venom, 6.5, 22, 10.0f, 1.0, 5, 160, 40, true,
                        RealmArts.OnHit.effect(MobEffects.POISON, 120, 1)))
                .special(new SilkDrop("silk_drop", this, SILK, hiss, 4));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            // ihr Biss: Gift, in Rage auch Schwäche
            living.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1), this);
            if (this.isEnraged()) {
                living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), this);
            }
        }
        return hit;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.SPIDER_QUEEN.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SPIDER_QUEEN.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SPIDER_QUEEN.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.92f + this.random.nextFloat() * 0.08f;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.SPIDER_QUEEN.step().get(), 0.8f, 1.0f);
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.SPIDER_QUEEN.hurt().get(), 2.4f, 0.8f);
        this.core.sound(ModSounds.SPIDER_QUEEN.ambient().get(), 2.6f, 0.85f);
        level.sendParticles(ParticleTypes.ITEM_COBWEB, this.getX(), this.getY(0.5), this.getZ(), 120, 1.8, 1.2, 1.8, 0.15);
        level.sendParticles(new DustParticleOptions(AMBER, 1.2f), this.getX(), this.getY(0.8), this.getZ(), 30, 1.0, 0.6, 1.0, 0.05);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.SPIDER_QUEEN.hurt().get(), 2.6f, 0.7f);
        this.core.sound(ModSounds.SPIDER_QUEEN.ambient().get(), 2.6f, 0.75f);
        level.sendParticles(new DustParticleOptions(VENOM, 1.6f), this.getX(), this.getY(0.5), this.getZ(), 160, 2.2, 1.2, 2.2, 0.1);
        this.speed(0.31);
    }

    @Override
    public void onSleep(ServerLevel level) {
        this.speed(0.27);
    }
}
