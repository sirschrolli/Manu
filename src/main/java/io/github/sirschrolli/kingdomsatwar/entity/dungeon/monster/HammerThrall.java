package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Hammerknecht (Schmiede): ein gebeugter Riese aus der alten Esse, der einen glühenden Schmiedehammer schleppt; feuerfest. Seine Hiebe
 * setzen in Brand. Rüstungsbrecher: er reißt den Hammer hoch über den Kopf und lässt ihn niederkrachen – der Schlag ist hart, und jedes
 * Stück Rüstung des Getroffenen bekommt eine tiefe Delle.
 */
public class HammerThrall extends DungeonMonster {
    /** So viel Haltbarkeit verliert jedes Stück Rüstung beim Rüstungsbrecher. */
    public static final int ARMOR_DAMAGE = 25;
    private static final List<Skill> SKILLS = List.of(
            new Skill("armor_breaker", 100, 0.0, 3.6, 22, 12, false, true, (self, level, target) -> ((HammerThrall) self).breaker(level, target)));
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public HammerThrall(EntityType<? extends HammerThrall> type, Level level) {
        super(type, level);
        this.xpReward = 16;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 50.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.ATTACK_KNOCKBACK, 0.6)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    @Override
    protected double chaseSpeed() {
        return 1.1;
    }

    @Override
    protected void onMeleeHit(ServerLevel level, LivingEntity target) {
        target.igniteForSeconds(2.0f);
    }

    /** Rüstungsbrecher: ein harter Schlag, jede Rüstung bekommt eine Delle. */
    void breaker(ServerLevel level, LivingEntity target) {
        Vec3 dir = this.toward(target);
        Vec3 at = this.position().add(dir.scale(2.0));
        BlockParticleOption iron = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState());
        level.sendParticles(iron, at.x, this.getY() + 0.2, at.z, 24, 0.4, 0.1, 0.4, 0.15);
        level.sendParticles(ParticleTypes.LAVA, at.x, this.getY() + 0.2, at.z, 6, 0.3, 0.1, 0.3, 0.0);
        if (this.distanceTo(target) <= 3.8 && this.inFront(target.position(), 70.0)
                && target.hurtServer(level, this.damageSources().mobAttack(this), 11.0f)) {
            for (EquipmentSlot slot : ARMOR) {
                ItemStack armor = target.getItemBySlot(slot);
                if (!armor.isEmpty() && armor.isDamageableItem()) {
                    armor.hurtAndBreak(ARMOR_DAMAGE, target, slot);
                }
            }
            target.push(dir.x * 0.8, 0.3, dir.z * 0.8);
            target.needsSync = true;
            target.igniteForSeconds(2.0f);
            level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 16, 0.3, 0.4, 0.3, 0.2);
        }
        this.playSound(SoundEvents.ANVIL_LAND, 1.4f, 0.6f);
        this.playSound(SoundEvents.ANVIL_USE, 1.0f, 0.5f);
    }

    @Override
    protected void onSkillStart(int index, LivingEntity target) {
        this.playSound(ModSounds.HAMMER_THRALL.hurt().get(), 1.2f, 0.9f);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.HAMMER_THRALL.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.HAMMER_THRALL.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.HAMMER_THRALL.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.HAMMER_THRALL.step().get(), 0.6f, 1.0f);
    }
}
