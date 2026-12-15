package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Muschelkrieger (Versunken): ein Fischmensch mit Muschelpanzer, Korallendreizack und Muschelschild – atmet unter Wasser. Er stößt mit
 * dem Dreizack zu, aus ein paar Schritten auch im Sturmstoß; aus der Ferne wirft er Korallenspeere. Zielt man mit Bogen oder Armbrust
 * auf ihn (oder ist er schwer verwundet), duckt er sich hinter seinen Schild: Geschosse von vorn prallen ab, Schläge treffen nur halb.
 */
public class ShellWarrior extends DungeonMonster {
    public static final double GUARD_ANGLE = 70.0;
    private static final List<Skill> SKILLS = List.of(
            new Skill("lunge_thrust", 90, 2.5, 5.0, 8, 10, true, false, (self, level, target) -> ((ShellWarrior) self).lunge(target)),
            new Skill("shell_guard", 160, 0.0, 16.0, 2, 50, true, true, (self, level, target) -> ((ShellWarrior) self).guard()),
            new Skill("coral_spear", 100, 6.0, 16.0, 14, 8, true, true, (self, level, target) -> ((ShellWarrior) self).spear(level, target)));
    private int lungeTicks;

    public ShellWarrior(EntityType<? extends ShellWarrior> type, Level level) {
        super(type, level);
        this.xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 32.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    @Override
    protected boolean ready(int index, LivingEntity target) {
        if (index == 1) {
            // hinter den Schild: gegen Schützen, oder wenn es ihm schlecht geht
            ItemStack held = target.getMainHandItem();
            boolean archer = held.getItem() instanceof BowItem || held.getItem() instanceof CrossbowItem;
            return archer && this.distanceTo(target) > 5.0 || this.getHealth() < this.getMaxHealth() * 0.5f;
        }
        return true;
    }

    /** Sturmstoß: ein Ausfallschritt mit dem Dreizack voran. */
    void lunge(LivingEntity target) {
        Vec3 dir = this.toward(target);
        this.setDeltaMovement(dir.scale(0.85).add(0.0, 0.1, 0.0));
        this.needsSync = true;
        this.lungeTicks = 10;
        this.playSound(SoundEvents.TRIDENT_THROW.value(), 1.0f, 0.8f);
    }

    void guard() {
        this.setFlag(true);
        this.playSound(SoundEvents.SHIELD_BLOCK.value(), 0.8f, 0.7f);
    }

    /** Korallenspeer: gerade und schnell. */
    void spear(ServerLevel level, LivingEntity target) {
        Vec3 from = this.position().add(0.0, this.getBbHeight() * 0.85, 0.0).add(this.toward(target).scale(0.5));
        Vec3 aim = target.getEyePosition().subtract(0.0, 0.3, 0.0).subtract(from);
        int ticks = (int) Math.max(6, aim.length() / 1.3);
        Vec3 v = MonsterShot.lob(from, target.getEyePosition().subtract(0.0, 0.3, 0.0), ticks, 0.03);
        MonsterShot.shoot(level, this, MonsterShot.Kind.CORAL, from, v, 6.0f);
        this.playSound(SoundEvents.TRIDENT_THROW.value(), 1.2f, 0.9f);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.flag() && this.activeSkill() != 1) {
            this.setFlag(false);
        }
        if (this.lungeTicks > 0) {
            this.lungeTicks--;
            LivingEntity target = this.getTarget();
            if (target != null && target.isAlive() && this.distanceTo(target) < 2.4) {
                this.lungeTicks = 0;
                if (target.hurtServer(level, this.damageSources().mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) + 1.0f)) {
                    Vec3 dir = this.toward(target);
                    target.push(dir.x * 0.7, 0.2, dir.z * 0.7);
                    target.needsSync = true;
                    level.sendParticles(ParticleTypes.BUBBLE_POP, target.getX(), target.getY(0.6), target.getZ(), 10, 0.3, 0.3, 0.3, 0.05);
                }
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.flag() && !source.is(DamageTypeTags.BYPASSES_SHIELD)) {
            if (source.getDirectEntity() instanceof Projectile projectile
                    && this.inFront(projectile.position().subtract(projectile.getDeltaMovement().scale(3.0)), GUARD_ANGLE)) {
                this.playSound(SoundEvents.SHIELD_BLOCK.value(), 1.0f, 0.9f);
                return false;
            }
            if (source.getEntity() != null && this.inFront(source.getEntity().position(), GUARD_ANGLE)) {
                this.playSound(SoundEvents.SHIELD_BLOCK.value(), 1.0f, 0.7f);
                return super.hurtServer(level, source, amount * 0.5f);
            }
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    /** Seine eigene Stimme (seit 4.0.3): ein gurgelndes Krächzen, klappernde Muschelschalen, nasse Schritte. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SHELL_WARRIOR.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SHELL_WARRIOR.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SHELL_WARRIOR.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.SHELL_WARRIOR.step().get(), 0.4f, 1.0f);
    }
}
