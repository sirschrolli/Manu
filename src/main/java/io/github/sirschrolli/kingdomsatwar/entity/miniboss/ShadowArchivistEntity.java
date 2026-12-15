package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.entity.umbrer.UmbrerLike;
import io.github.sirschrolli.kingdomsatwar.entity.umbrer.UmbrerProfession;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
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
 * Der Archivar (seit 2.0): der letzte Umbrer der Schattenbibliothek, über den Büchern selbst zum Schatten geworden – im
 * Seherhut und einer Robe aus Nacht, ein Amulett aus Dämmerquarz um den Hals. Er wacht unter der Kuppel am Zaubertisch.
 * Seine Künste:
 * <ul>
 *     <li><b>Fluchblätter</b> – verfluchte Seiten fallen rings um sein Ziel und blenden;</li>
 *     <li><b>Schattenfessel</b> – ein Kreis unter dem Ziel: wer nicht hinaustritt, sitzt im Schattenkerker;</li>
 *     <li><b>Bücherwirbel</b> – ein Warnkreis um ihn, dann wirbeln die Bücher alle fort;</li>
 *     <li><b>Leserschatten</b> (nur in Rage) – Schattenpirscher lösen sich aus den Regalen.</li>
 * </ul>
 */
public class ShadowArchivistEntity extends RealmBossEntity implements UmbrerLike {
    public static final float MAX_HEALTH = 170.0f;
    public static final float SCALE = 1.3f;
    public static final int INK = 0x8A5CFF;

    public ShadowArchivistEntity(EntityType<? extends ShadowArchivistEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE);
    }

    @Override
    protected void arts(MiniBossCore core) {
        // seit 4.0.9 flüstert er seine Zauber selbst (bis dahin Illager-Magier und Illusionist); erst hier, wenn die Klänge sicher
        // angemeldet sind – die Seiten schlagen bei jeder Säule auf, sein Zauberruf schließt den Wirbel
        RealmArts.Look pages = new RealmArts.Look(INK, ParticleTypes.ENCHANT, ModSounds.SHADOW_ARCHIVIST_CHANT.get(),
                SoundEvents.BOOK_PAGE_TURN, 1.0f);
        RealmArts.Look curse = new RealmArts.Look(INK, ParticleTypes.ENCHANT, ModSounds.SHADOW_ARCHIVIST_CHANT.get(),
                ModSounds.SHADOW_ARCHIVIST_CAST.get(), 1.0f);
        RealmArts.Look shadow = new RealmArts.Look(0x3A1E6A, ParticleTypes.SQUID_INK, ModSounds.SHADOW_ARCHIVIST_CHANT.get(),
                SoundEvents.SCULK_SHRIEKER_SHRIEK, 1.0f);
        core.special(new RealmArts.Barrage("pages", this, pages, SpellFxEntity.Kind.PILLAR, 5, 4.5, 1.6, 22, 6.0f, 5, 100, 40, false,
                        RealmArts.OnHit.effect(MobEffects.BLINDNESS, 40, 0)))
                .special(new RealmArts.Bind("shackle", this, shadow, SpellFxEntity.Kind.PRISON, 18, 50, 4.0f, 4, 150, 50, false,
                        RealmArts.OnHit.effect(MobEffects.DARKNESS, 80, 0)))
                .special(new RealmArts.Nova("whirl", this, curse, 5.0, 18, 8.0f, 1.1, 4, 120, 40, false, RealmArts.OnHit.NONE))
                .special(new RealmArts.Summon("readers", this, shadow, ModEntities.SHADE_STALKER::get, 2, 3, 26, 3, 320, 80, true, minion -> {}));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 1.0)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.SCALE, SCALE);
    }

    /** Er trägt, was die Seher der Umbrer tragen (Kapuze, Seherhut, Amulett) – in seinen eigenen Farben. */
    @Override
    public UmbrerProfession profession() {
        return UmbrerProfession.SEER;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.random.nextInt(this.isAwake() ? 2 : 5) == 0) {
            // Zeichen aus den Büchern umschwirren ihn
            this.level().addParticle(ParticleTypes.ENCHANT, this.getRandomX(1.2), this.getY(0.3 + this.random.nextDouble() * 0.9),
                    this.getRandomZ(1.2), (this.random.nextDouble() - 0.5) * 0.4, 0.1, (this.random.nextDouble() - 0.5) * 0.4);
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            living.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.WEAKNESS, this.isEnraged() ? 100 : 50, 0), this);
        }
        return hit;
    }

    /** Seit 4.0.4 eine eigene Stimme: Flüstern zwischen raschelnden Seiten statt der Stimme des Magiers der Illager. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.SHADOW_ARCHIVIST.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SHADOW_ARCHIVIST.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SHADOW_ARCHIVIST.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.96f + this.random.nextFloat() * 0.08f;
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(SoundEvents.BOOK_PAGE_TURN, 2.6f, 0.5f);
        this.core.sound(ModSounds.SHADOW_ARCHIVIST_CHANT.get(), 2.2f, 1.0f);
        level.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getY(0.6), this.getZ(), 120, 1.2, 1.2, 1.2, 0.6);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.SHADOW_ARCHIVIST.hurt().get(), 2.2f, 0.85f);
        this.core.sound(SoundEvents.SCULK_SHRIEKER_SHRIEK, 1.6f, 0.7f);
        level.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY(0.5), this.getZ(), 60, 1.0, 1.0, 1.0, 0.05);
        this.speed(0.32);
    }

    @Override
    public void onSleep(ServerLevel level) {
        this.speed(0.28);
    }
}
