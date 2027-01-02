package io.github.sirschrolli.kingdomsatwar.entity.creature.nether;

import io.github.sirschrolli.kingdomsatwar.entity.ReplacesVanilla;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmAnimals;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Monsters;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieMotor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Moderborstling (statt Zombie-Piglin): ein untoter Borstling mit fauligem, fleckigem Fleisch, offenem Schädel,
 * Rippen unter dem zerrissenen Waffenrock, angelaufenem Gold und einem glimmenden Auge. Er tut, was der Zombie-Piglin
 * tut: streift friedlich durch den Nether, bis man einen von ihnen angreift – dann kommt die ganze Rotte. Aus
 * Borstlingen in der Oberwelt und aus vom Blitz getroffenen Schweinen wird einer.
 *
 * <p>Zwei Gestalten nach dem Land: karmesinrot verfault oder aschgrau verwittert.
 */
public class RottenBristling extends ZombifiedPiglin implements Monsters.Varied, ReplacesVanilla, Shambler {
    private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(RottenBristling.class, EntityDataSerializers.INT);

    public enum Look implements FarmAnimals.Breed {
        MODER_KARMESIN, MODER_ASCHEN
    }

    private final ZombieMotor motor = new ZombieMotor(this);

    public RottenBristling(EntityType<? extends ZombifiedPiglin> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOK, 0);
    }

    public Look getLook() {
        return FarmAnimals.byId(Look.values(), this.entityData.get(DATA_LOOK));
    }

    public void setLook(Look look) {
        this.entityData.set(DATA_LOOK, look.ordinal());
    }

    @Override
    public void chooseLook(ServerLevelAccessor level, BlockPos pos) {
        this.setLook(NetherFolk.crimson(level.getBiome(pos)) ? Look.MODER_KARMESIN : Look.MODER_ASCHEN);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        if (reason != EntitySpawnReason.CONVERSION) {
            this.chooseLook(level, this.blockPosition());                  // verweste Borstlinge behalten ihre Gestalt
        }
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Look", this.getLook().id());
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setLook(FarmAnimals.byName(Look.values(), input.getStringOr("Look", "moder_aschen"), Look.MODER_ASCHEN));
    }

    @Override
    protected Component getTypeName() {
        return Monsters.typeName(this.getType(), this.getLook());
    }

    // =====================================================================================
    // Die Zombies von 2.0: ausholen, taumeln, Glieder verlieren, kriechen, fallen (siehe ZombieMotor)
    // =====================================================================================

    @Override
    public ZombieMotor motor() {
        return this.motor;
    }

    @Override
    public LimbLook limbs() {
        return new LimbLook(Kind.BRISTLING, this.getLook().ordinal());
    }

    @Override
    public void tick() {
        super.tick();
        this.motor.tick();
    }

    @Override
    public void swingForAttack(InteractionHand hand) {
        if (!this.motor.swings()) {
            super.swingForAttack(hand);
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        return this.motor.holds(target) || super.doHurtTarget(level, target);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        float before = this.getHealth();
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt) {
            this.motor.struck(level, source, before - this.getHealth());
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        boolean before = this.dead;
        super.die(source);
        if (!before && this.dead) {
            this.motor.dies(source, this.lastHurt);
        }
    }

    @Override
    protected void tickDeath() {
        this.motor.decay();
    }

    /** Durch einen Toten schlägt man hindurch. */
    @Override
    public boolean isPickable() {
        return super.isPickable() && !this.isDeadOrDying();
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions standing = super.getDefaultDimensions(pose);
        return this.motor == null ? standing : this.motor.dimensions(standing);      // (während der Entstehung gibt es ihn noch nicht)
    }
}
