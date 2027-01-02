package io.github.sirschrolli.kingdomsatwar.gardens;

import io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.registry.HangingGardens;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Rosalinde, die Gärtnerin der Hängenden Gärten (seit 2.0): Sie geht von Beet zu Beet, gießt, pflanzt und riecht an den Blüten; wer ihr eine seltene Blume bringt, darf zusehen, wie sie
 * sie einsetzt. Was sie tut, bestimmt {@link Garden}; hier steht nur, wie sie geht, was sie in der Hand hält und wie sie sich hält.
 */
public class GardenerEntity extends PathfinderMob implements Townsfolk, TalkPayload.Partner {
    /** Was sie in der Hand hat. */
    public enum Tool { NONE, CAN, BASKET }

    public static final String WATERS = "giesst";
    public static final String PLANTS = "pflanzt";
    public static final String SITS = "sitzt_boden";

    private static final EntityDataAccessor<String> DATA_STANCE = SynchedEntityData.defineId(GardenerEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Byte> DATA_TOOL = SynchedEntityData.defineId(GardenerEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(GardenerEntity.class, EntityDataSerializers.INT);
    private static final double PACE = 0.62;

    private @Nullable UUID garden;
    private @Nullable Vec3 way;
    private @Nullable Vec3 eyes;
    private int lost;

    public GardenerEntity(EntityType<? extends GardenerEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 72.0).add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    static GardenerEntity call(ServerLevel level, UUID garden, Vec3 at, float yaw) {
        GardenerEntity gardener = HangingGardens.GARDENER.get().create(level, EntitySpawnReason.EVENT);
        gardener.garden = garden;
        gardener.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        gardener.setYBodyRot(yaw);
        gardener.setYHeadRot(yaw);
        level.addFreshEntity(gardener);
        return gardener;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STANCE, "");
        builder.define(DATA_TOOL, (byte) Tool.CAN.ordinal());
        builder.define(DATA_ACT, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0f) {
            @Override
            public boolean canUse() {
                return GardenerEntity.this.way == null && GardenerEntity.this.eyes == null && GardenerEntity.this.posture() == null && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return GardenerEntity.this.way == null && GardenerEntity.this.eyes == null && super.canContinueToUse();
            }
        });
    }

    public @Nullable UUID garden() {
        return this.garden;
    }

    // =====================================================================================
    // Was sie anhat und tut
    // =====================================================================================

    @Override
    public String trade() {
        return "gardener";
    }

    @Override
    public boolean isFeminine() {
        return true;
    }

    public Tool tool() {
        return Tool.values()[Mth.clamp(this.entityData.get(DATA_TOOL), 0, Tool.values().length - 1)];
    }

    void hold(Tool tool) {
        this.entityData.set(DATA_TOOL, (byte) tool.ordinal());
    }

    /** Diese Haltung nimmt sie ein ({@code null}: Sie steht oder geht). */
    void pose(@Nullable String stance) {
        this.entityData.set(DATA_STANCE, stance == null ? "" : stance);
    }

    @Override
    public @Nullable String posture() {
        String stance = this.entityData.get(DATA_STANCE);
        return stance.isEmpty() ? null : stance;
    }

    /** Eine Geste aus {@link Townsfolk#ACTS}. */
    void act(String name) {
        int number = ACTS.indexOf(name);
        if (number > 0) {
            this.entityData.set(DATA_ACT, ((this.entityData.get(DATA_ACT) >> ACT_BITS) + 1 & 0xFFFF) << ACT_BITS | number);

        }
    }

    @Override
    public int act() {
        return this.entityData.get(DATA_ACT);
    }

    // =====================================================================================
    // Gehen
    // =====================================================================================

    void go(Vec3 to) {
        this.pose(null);
        this.eyes = null;
        this.way = to;
        this.lost = 0;
        this.getNavigation().moveTo(to.x, to.y, to.z, PACE);
    }

    boolean arrived() {
        return this.way == null;
    }

    void halt() {
        this.way = null;
        this.getNavigation().stop();
    }

    /** Dorthin sieht sie, solange sie steht ({@code null}: wohin sie will). */
    void face(@Nullable Vec3 eyes) {
        this.eyes = eyes;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.way != null) {
            double dx = this.way.x - this.getX();
            double dz = this.way.z - this.getZ();
            double far = dx * dx + dz * dz;
            boolean level_ = Math.abs(this.way.y - this.getY()) < 1.2;
            if (far < 0.09 && level_) {
                this.halt();
            } else if (far < 4.0 && level_) {
                // (die Wegsuche hört schon einen guten Schritt vor dem Ziel auf: Den Rest geht sie geradeaus)
                this.getNavigation().stop();
                this.getMoveControl().setWantedPosition(this.way.x, this.way.y, this.way.z, PACE);
            } else if (this.tickCount % 20 == 0 || this.getNavigation().isDone()) {
                this.getNavigation().moveTo(this.way.x, this.way.y, this.way.z, PACE);
            }
            if (++this.lost > 900) {
                this.snapTo(this.way.x, this.way.y, this.way.z, this.getYRot(), 0.0f);          // (sie hat sich verlaufen: Beim nächsten Hinsehen ist sie da)
                this.halt();
            }
        } else if (this.eyes != null) {
            float yaw = Mth.approachDegrees(this.getYRot(), (float) (Mth.atan2(this.eyes.z - this.getZ(), this.eyes.x - this.getX()) * Mth.RAD_TO_DEG) - 90.0f, 12.0f);
            this.setYRot(yaw);
            this.setYBodyRot(yaw);
            this.setYHeadRot(yaw);
        }
    }

    // =====================================================================================
    // Das Wasser aus der Kanne
    // =====================================================================================

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && WATERS.equals(this.posture()) && this.tickCount % 2 == 0) {
            Vec3 ahead = Vec3.directionFromRotation(0.0f, this.yBodyRot);
            Vec3 side = new Vec3(-ahead.z, 0.0, ahead.x);
            for (int i = 0; i < 3; i++) {
                double wide = (this.random.nextDouble() - 0.5) * 0.9;
                double far = 1.02 + this.random.nextDouble() * 0.3;
                Vec3 at = this.position().add(ahead.scale(far)).add(side.scale(wide - 0.16)).add(0.0, 0.62 + this.random.nextDouble() * 0.12, 0.0);
                this.level().addParticle(i == 0 ? ParticleTypes.SPLASH : ParticleTypes.FALLING_WATER, at.x, at.y, at.z, ahead.x * 0.05, 0.0, ahead.z * 0.05);
            }
        }
    }

    // =====================================================================================
    // Ansprechen
    // =====================================================================================

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            GardenTalk.open(server, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void answered(ServerPlayer player, int option) {
        GardenTalk.answered(player, option);
    }

    // =====================================================================================
    // Dies und das
    // =====================================================================================

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.human(true).hurt().get();
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("entity.kingdomsatwar.gardener");
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
