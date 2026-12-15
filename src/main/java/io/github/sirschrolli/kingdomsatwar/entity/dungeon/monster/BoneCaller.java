package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Knochenrufer (Gruft): ein Gerippe in Kutte, ein Totenbeschwörer. Er hält Abstand und schleudert Knochensplitter – drei auf einmal,
 * im Fächer. Ab und zu ruft er zwei Gebeine aus dem Boden, die für ihn kämpfen (nie mehr als zwei zugleich; sie lassen nichts fallen).
 * Kommt man ihm zu nahe, verschwindet er in einer Wolke aus Knochenstaub und steht ein Stück weiter wieder da.
 */
public class BoneCaller extends DungeonMonster {
    /** Woran man die gerufenen Gebeine erkennt (sie lassen nichts fallen, siehe DungeonMonsterEvents). */
    public static final String SUMMON_TAG = "kaw_bone_summon";
    public static final int MAX_SUMMONS = 2;
    private static final List<Skill> SKILLS = List.of(
            new Skill("bone_volley", 50, 3.0, 16.0, 14, 6, true, true, (self, level, target) -> ((BoneCaller) self).volley(level, target)),
            new Skill("raise_bones", 420, 0.0, 16.0, 26, 10, false, true, (self, level, target) -> ((BoneCaller) self).raise(level, target)),
            new Skill("blink", 140, 0.0, 3.5, 4, 4, false, true, (self, level, target) -> ((BoneCaller) self).blink(level, target)));

    public BoneCaller(net.minecraft.world.entity.EntityType<? extends BoneCaller> type, Level level) {
        super(type, level);
        this.xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 26.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    @Override
    protected boolean melee() {
        return false;
    }

    @Override
    protected void registerOwnGoals() {
        this.goalSelector.addGoal(3, new KeepDistanceGoal(this, 6.0, 12.0, 1.0));
    }

    @Override
    protected boolean ready(int index, LivingEntity target) {
        // (gerufen wird nur, solange weniger als zwei seiner Gebeine stehen)
        return index != 1 || this.summons() < MAX_SUMMONS;
    }

    /** Wie viele seiner Gebeine noch stehen. */
    public int summons() {
        String owner = this.getStringUUID();
        return this.level().getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(32.0),
                m -> m.isAlive() && m.entityTags().contains(SUMMON_TAG) && m.entityTags().contains(owner)).size();
    }

    /** Drei Knochensplitter im Fächer. */
    void volley(ServerLevel level, LivingEntity target) {
        Vec3 hand = this.position().add(0.0, this.getBbHeight() * 0.75, 0.0).add(this.toward(target).scale(0.6));
        Vec3 aim = target.getEyePosition().subtract(0.0, 0.4, 0.0).subtract(hand);
        double d = aim.length();
        Vec3 dir = aim.normalize();
        for (int k = -1; k <= 1; k++) {
            Vec3 v = dir.yRot((float) Math.toRadians(k * 9.0)).scale(1.15).add(0.0, d * 0.006, 0.0);
            MonsterShot.shoot(level, this, MonsterShot.Kind.BONE, hand, v, 4.0f);
        }
        this.playSound(SoundEvents.SKELETON_SHOOT, 1.2f, 0.6f);
        this.playSound(ModSounds.BONE_CALLER_CAST.get(), 1.0f, 1.0f);       // seit 4.0.9 seine Stimme statt des Illager-Magiers
    }

    /** Zwei Gebeine steigen links und rechts aus dem Boden. */
    void raise(ServerLevel level, LivingEntity target) {
        BlockParticleOption bone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());
        int room = MAX_SUMMONS - this.summons();
        for (int k = 0; k < room; k++) {
            Vec3 side = this.toward(target).yRot((float) Math.toRadians(k == 0 ? 70.0 : -70.0)).scale(2.0);
            BlockPos at = BlockPos.containing(this.position().add(side));
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) {
                at = this.blockPosition();
            }
            Mob bones = ModEntities.SKELETON.get().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (bones == null) {
                continue;
            }
            bones.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, this.getYRot(), 0.0f);
            bones.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
            bones.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
            bones.addTag(SUMMON_TAG);
            bones.addTag(this.getStringUUID());
            bones.setTarget(target);
            level.addFreshEntity(bones);
            level.sendParticles(bone, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, 30, 0.3, 0.3, 0.3, 0.12);
            level.sendParticles(ParticleTypes.SOUL, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 8, 0.3, 0.5, 0.3, 0.03);
        }
        this.playSound(ModSounds.BONE_CALLER_CHANT.get(), 1.2f, 1.0f);
        this.playSound(SoundEvents.BONE_BLOCK_BREAK, 1.2f, 0.5f);
    }

    /** Verschwindet in Knochenstaub und erscheint ein Stück weiter weg (auf festem Boden, vom Ziel abgewandt). */
    void blink(ServerLevel level, LivingEntity target) {
        Vec3 away = this.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
        Vec3 dir = away.lengthSqr() < 1.0e-4 ? this.toward(target).scale(-1.0) : away.normalize();
        BlockParticleOption bone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = (this.random.nextDouble() - 0.5) * Math.PI * 0.9;
            double dist = 6.0 + this.random.nextDouble() * 3.0;
            Vec3 to = this.position().add(dir.yRot((float) angle).scale(dist));
            BlockPos pos = BlockPos.containing(to.x, this.getY() + 0.5, to.z);
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos p = pos.above(dy);
                if (level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                        && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty() && level.getFluidState(p).isEmpty()) {
                    level.sendParticles(bone, this.getX(), this.getY(1.0), this.getZ(), 30, 0.3, 0.6, 0.3, 0.1);
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY(0.5), this.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
                    this.teleportTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                    this.lookAt(target, 360.0f, 30.0f);
                    level.sendParticles(bone, this.getX(), this.getY(1.0), this.getZ(), 20, 0.3, 0.6, 0.3, 0.1);
                    this.playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0f, 0.7f);
                    return;
                }
            }
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // das Seelenfeuer im Schädel seines Stabs
        if (this.level().isClientSide() && this.random.nextInt(4) == 0) {
            float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
            double sx = -Mth.cos(yaw) * 0.75 - Mth.sin(yaw) * 0.35;
            double sz = -Mth.sin(yaw) * 0.75 + Mth.cos(yaw) * 0.35;
            this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, this.getX() + sx, this.getY() + 2.35, this.getZ() + sz, 0.0, 0.01, 0.0);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.BONE_CALLER.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.BONE_CALLER.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.BONE_CALLER.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.BONE_CALLER.step().get(), 0.4f, 1.0f);
    }
}
