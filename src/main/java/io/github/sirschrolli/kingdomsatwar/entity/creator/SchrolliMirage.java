package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Trugbild Schrollis (seit 2.0, {@link SchrolliMelee#mirages}): Es sieht aus wie er und macht jeden seiner Hiebe mit, von seiner eigenen Stelle aus – nur halb so
 * stark. Beim ersten Treffer zerspringt es in Licht. Woran man es erkennt: Ihm fehlt die Weltkugel, und es wirft keinen Schatten.
 */
public class SchrolliMirage extends SchrolliEntity {
    /** So lange (Ticks) hält es höchstens. */
    private static final int LIFE = 360;
    /** So nah muss stehen, wen sein Zerspringen trifft. */
    private static final double BURST = 3.6;
    private @Nullable UUID master;
    private boolean burst;

    public SchrolliMirage(EntityType<? extends SchrolliMirage> type, Level level) {
        super(type, level);
    }

    /** Wird zum Abbild von {@code boss}: dieselbe Gestalt, dieselbe Größe, dieselbe Haltung. */
    void mirror(SchrolliEntity boss) {
        this.master = boss.getUUID();
        this.bindTo(null, boss.center());
        if (boss.isTrueForm()) {
            this.becomeTrue();
        }
        if (boss.isAlmighty()) {
            this.becomeAlmighty();
        }
        this.setGrounded(true);
        this.setFlag(FLAG_ORB, true);
        this.setTarget(boss.getTarget());
        this.begin(boss.attack);
        this.attackTick = boss.attackTick;
    }

    @Override
    public boolean real() {
        return false;
    }

    private @Nullable SchrolliEntity master(ServerLevel level) {
        return this.master != null && level.getEntity(this.master) instanceof SchrolliEntity boss && boss.isAlive() ? boss : null;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        SchrolliEntity boss = this.master(level);
        if (boss == null || this.tickCount > LIFE || !boss.isGrounded() || boss.attack != Attack.NONE && boss.attack != Attack.MIRAGES && !SchrolliMelee.mirrored(boss.attack)) {
            this.shatter(level, null);
            return;
        }
        this.hitCooldown.replaceAll((id, t) -> t - 1);
        this.hitCooldown.values().removeIf(t -> t <= 0);
        LivingEntity target = boss.getTarget();
        this.setTarget(target);
        if (boss.attack != this.attack && (boss.attackTick <= 2 || boss.attack == Attack.NONE)) {
            this.begin(boss.attack);
        }
        if (this.attack == Attack.NONE) {
            if (target != null) {
                this.stalk(target, 5.2 * this.getScale(), this.isTrueForm() ? 0.34 : 0.28);
            }
            return;
        }
        this.attackTick++;
        if (this.attack == Attack.MIRAGES) {
            this.walk(Vec3.ZERO);
            if (target != null) {
                this.face(target.position(), 10.0f);
            }
        } else {
            SchrolliAttacks.tick(this, level, target);
        }
        if (this.attack != Attack.NONE && this.attackTick >= this.attack.duration) {
            this.begin(Attack.NONE);
        }
    }

    /** Halb so stark wie er. */
    @Override
    float power() {
        return super.power() * 0.5f;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.burst || this.tickCount < 4) {
            return false;
        }
        if (source.getEntity() instanceof Player || source.getEntity() instanceof LivingEntity other && this.canStrike(other)) {
            this.shatter(level, (LivingEntity) source.getEntity());
            return true;
        }
        return false;
    }

    /** Es zerspringt in Licht; {@code struck}: wer es traf – steht er dicht dabei, bekommt er das Licht ab. */
    void shatter(ServerLevel level, @Nullable LivingEntity struck) {
        if (this.burst) {
            return;
        }
        this.burst = true;
        Vec3 heart = this.position().add(0.0, 2.6 * this.getScale(), 0.0);
        DivineFx.flash(level, heart, this.isTrueForm() ? DivineFx.COSMIC : DivineFx.HOLY);
        DivineFx.sparks(level, heart, 90, 1.4, 0.35);
        level.sendParticles(ParticleTypes.END_ROD, heart.x, heart.y, heart.z, 50, 1.2, 1.8, 1.2, 0.2);
        level.sendParticles(io.github.sirschrolli.kingdomsatwar.registry.ModParticles.DIVINE_FEATHER.get(), heart.x, heart.y, heart.z, 24, 2.0, 1.4, 2.0, 0.2);
        this.sound(level, ModSounds.SCHROLLI_PARRY.get(), 3.0f, 1.3f);
        if (struck != null) {
            for (LivingEntity e : this.enemiesNear(level, heart, BURST * this.getScale() + 2.0)) {
                if (this.strike(level, e, 12.0f, true)) {
                    knock(e, this.position(), 1.0, 0.4);
                }
            }
        }
        this.clearArtState();
        this.discard();
    }

    // ------------------------------------------------------------------ was nur der echte hat

    /** Keine Bossleiste. */
    @Override
    public void startSeenByPlayer(ServerPlayer player) {
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
    }

    @Override
    public boolean isPartyBoss() {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel level) {
            this.shatter(level, null);
        }
    }

    /** Es gehört zum Augenblick: gespeichert wird es nicht. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.burst = true;
        this.discard();
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return !this.burst && super.canBeSeenAsEnemy();
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return false;
    }
}
