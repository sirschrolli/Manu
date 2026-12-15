package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Aufziehsoldat (Uhrwerk, seit 3.3.6): ein Soldat aus Blech und Messing, so groß wie ein Mann – ein hoher Tschako mit rotem Busch, ein
 * roter Rock mit Messingknöpfen, ein Bajonett am Arm; im Rücken steckt ein großer Aufziehschlüssel, der sich dreht, solange er läuft. Er
 * stößt mit der ganzen Kraft seiner Feder vor (<b>Federstoß</b>), wirbelt mit ausgestreckten Armen um sich (<b>Wirbel</b>), und
 * irgendwann <b>läuft er ab</b>: Dann sackt er zusammen und steht still – wer jetzt zuschlägt, trifft ihn härter –, bis der Schlüssel
 * ihn wieder aufgezogen hat.
 */
public class ClockworkSoldier extends DungeonMonster {
    /** Wie weit der Wirbel reicht (Blöcke). */
    public static final double SPIN_RADIUS = 2.6;
    /** So lange steht er abgelaufen still (Ticks). */
    public static final int RUN_DOWN_TICKS = 56;
    /** So viel härter trifft man ihn, während er abgelaufen ist. */
    public static final float RUN_DOWN_DAMAGE = 1.5f;
    private static final List<Skill> SKILLS = List.of(
            new Skill("spring_lunge", 80, 2.5, 7.0, 10, 12, true, true, (self, level, target) -> ((ClockworkSoldier) self).lunge(target)),
            new Skill("gear_spin", 150, 0.0, 3.0, 12, 16, false, true, (self, level, target) -> ((ClockworkSoldier) self).spin(level)),
            new Skill("run_down", 460, 0.0, 16.0, 2, RUN_DOWN_TICKS, false, true, (self, level, target) -> ((ClockworkSoldier) self).runDown()));
    private int lungeTicks;

    public ClockworkSoldier(EntityType<? extends ClockworkSoldier> type, Level level) {
        super(type, level);
        this.xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 28.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.FOLLOW_RANGE, 26.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    /** Ist er gerade abgelaufen (steht still, nimmt mehr Schaden)? */
    public boolean runningDown() {
        return this.flag();
    }

    /** Der Federstoß: die Feder schnellt ihn vor, das Bajonett voran. */
    void lunge(LivingEntity target) {
        Vec3 to = target.position().subtract(this.position());
        Vec3 flat = new Vec3(to.x, 0.0, to.z);
        double d = flat.length();
        Vec3 dir = d < 1.0e-3 ? Vec3.ZERO : flat.scale(1.0 / d);
        this.setDeltaMovement(dir.scale(Math.min(1.25, 0.45 + d * 0.14)).add(0.0, 0.22 + Math.max(0.0, to.y) * 0.08, 0.0));
        this.needsSync = true;
        this.lungeTicks = 14;
        this.playSound(SoundEvents.PISTON_EXTEND, 1.0f, 1.4f);
        this.playSound(SoundEvents.CROSSBOW_SHOOT, 0.8f, 0.7f);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.lungeTicks > 0 && this.level() instanceof ServerLevel level) {
            this.lungeTicks--;
            LivingEntity target = this.getTarget();
            if (target != null && target.isAlive() && this.getBoundingBox().inflate(0.35).intersects(target.getBoundingBox())) {
                this.lungeTicks = 0;
                if (target.hurtServer(level, this.damageSources().mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) + 2.0f)) {
                    Vec3 push = this.toward(target);
                    target.push(push.x * 0.7, 0.2, push.z * 0.7);
                    target.needsSync = true;
                    level.broadcastEntityEvent(this, EVENT_ATTACK);
                }
                this.playSound(SoundEvents.TRIDENT_HIT, 1.0f, 1.2f);
            }
        }
    }

    /** Der Wirbel: Arme aus, einmal ganz herum – alle ringsum werden getroffen und fortgeschleudert. */
    void spin(ServerLevel level) {
        for (int k = 0; k < 16; k++) {
            double a = k * Math.PI / 8.0;
            level.sendParticles(ParticleTypes.CRIT, this.getX() + Math.cos(a) * 1.6, this.getY(0.55), this.getZ() + Math.sin(a) * 1.6, 1, 0.0, 0.0,
                    0.0, 0.0);
        }
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX(), this.getY(0.55), this.getZ(), 3, 0.9, 0.1, 0.9, 0.0);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SPIN_RADIUS, 1.0, SPIN_RADIUS),
                e -> this.foe(e) && e.distanceTo(this) <= SPIN_RADIUS + 0.4)) {
            if (entity.hurtServer(level, this.damageSources().mobAttack(this), 5.0f)) {
                Vec3 away = entity.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
                if (away.lengthSqr() > 1.0e-4) {
                    away = away.normalize();
                    entity.push(away.x * 0.8, 0.25, away.z * 0.8);
                    entity.needsSync = true;
                }
            }
        }
        this.playSound(ModSounds.CLOCKWORK_SOLDIER.ambient().get(), 1.4f, 1.15f);
        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.8f);
    }

    /** Er läuft ab: die Feder ist leer, er sackt zusammen. */
    void runDown() {
        this.setFlag(true);
        this.lungeTicks = 0;
        this.playSound(ModSounds.HOUR_WARDEN_GEARS.get(), 0.8f, 0.6f);
    }

    @Override
    protected void channel(int index, ServerLevel level, LivingEntity target, int tick) {
        if (index != 2) {
            return;
        }
        if (tick % 10 == 0) {
            level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY(0.7), this.getZ(), 2, 0.2, 0.2, 0.2, 0.01);
        }
        if (tick == RUN_DOWN_TICKS - 16) {
            // der Schlüssel zieht ihn wieder auf
            this.playSound(ModSounds.HOUR_WARDEN_REWIND.get(), 0.9f, 1.5f);
        }
        if (tick >= RUN_DOWN_TICKS - 2) {
            this.setFlag(false);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        // (lief die Kunst ohne Ziel zu Ende, steht er trotzdem wieder auf)
        if (this.flag() && !this.busy()) {
            this.setFlag(false);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return super.hurtServer(level, source, this.runningDown() ? amount * RUN_DOWN_DAMAGE : amount);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        // (ein Uhrwerk kennt kein Gift)
        return !effect.is(MobEffects.POISON) && super.canBeAffected(effect);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.CLOCKWORK_SOLDIER.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.CLOCKWORK_SOLDIER.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.CLOCKWORK_SOLDIER.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.CLOCKWORK_SOLDIER.step().get(), 0.5f, 1.0f);
    }
}
