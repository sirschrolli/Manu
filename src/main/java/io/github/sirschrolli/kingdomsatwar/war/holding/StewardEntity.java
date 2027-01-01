package io.github.sirschrolli.kingdomsatwar.war.holding;

import io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Der Statthalter einer eroberten Burg (seit 2.0, Teil 10): Er steht neben dem Thron und wartet auf Befehle; ein Klick öffnet das Burgfenster. Im Aufstand sitzt er gefangen am Boden, bis
 * sein Herr ihn befreit. Niemand kann ihm etwas tun.
 */
public class StewardEntity extends PathfinderMob implements Townsfolk {
    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(StewardEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(StewardEntity.class, EntityDataSerializers.BYTE);
    private static final int FEMALE = 1;
    private static final int CAPTIVE = 2;
    private static final int ROAMS = 3;

    private String personName = "";
    private String realm = "";
    private @Nullable BlockPos seat;

    public StewardEntity(EntityType<? extends StewardEntity> type, Level level) {
        super(type, level);
        if (this.getNavigation() instanceof GroundPathNavigation navigation) {
            navigation.setCanOpenDoors(true);
        }
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_KIND, (byte) 0);
        builder.define(DATA_STATE, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 9.0f, 0.7f) {
            @Override
            public boolean canUse() {
                return !StewardEntity.this.isCaptive() && super.canUse();
            }
        });
        this.goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.5) {
            @Override
            public boolean canUse() {
                return !StewardEntity.this.isCaptive() && super.canUse();
            }
        });
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.4, 0.002f) {
            @Override
            public boolean canUse() {
                return !StewardEntity.this.isCaptive() && super.canUse();
            }
        });
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    // =====================================================================================
    // Wer er ist
    // =====================================================================================

    /** Er tritt seinen Dienst an. */
    void serve(Realm realm, Holding.Steward steward, BlockPos seat) {
        this.realm = realm.id();
        this.personName = steward.name();
        this.entityData.set(DATA_KIND, (byte) steward.kind().ordinal());
        this.entityData.set(DATA_STATE, (byte) (steward.female() ? FEMALE : 0));
        this.seat = seat.immutable();
        this.setHomeTo(this.seat, ROAMS);
        this.named();
    }

    private void named() {
        this.setCustomName(Component.translatable("steward.kingdomsatwar." + this.kind().id() + (this.isFeminine() ? ".female" : ".male"), this.personName).withStyle(ChatFormatting.GOLD));
        this.setCustomNameVisible(true);
    }

    public StewardKind kind() {
        return StewardKind.byNumber(this.entityData.get(DATA_KIND));
    }

    public @Nullable Realm realm() {
        return this.realm.isEmpty() ? null : Realm.byId(this.realm);
    }

    boolean isSteward(Holding.Steward steward) {
        return steward.kind() == this.kind() && steward.name().equals(this.personName) && steward.female() == this.isFeminine();
    }

    /** Die Aufständischen halten ihn fest. */
    public boolean isCaptive() {
        return (this.entityData.get(DATA_STATE) & CAPTIVE) != 0;
    }

    void captive(boolean captive) {
        int state = this.entityData.get(DATA_STATE) & ~CAPTIVE;
        this.entityData.set(DATA_STATE, (byte) (captive ? state | CAPTIVE : state));
        this.getNavigation().stop();
    }

    @Override
    public String trade() {
        return "steward_" + this.kind().id();
    }

    @Override
    public boolean isFeminine() {
        return (this.entityData.get(DATA_STATE) & FEMALE) != 0;
    }

    @Override
    public @Nullable String posture() {
        return this.isCaptive() ? "sitzt_boden" : null;
    }

    // =====================================================================================
    // Im Dienst
    // =====================================================================================

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.isAlive() || player.isSecondaryUseActive() && !player.getItemInHand(hand).isEmpty()) {
            return super.mobInteract(player, hand);
        }
        if (player instanceof ServerPlayer server && hand == InteractionHand.MAIN_HAND) {
            this.getLookControl().setLookAt(player, 30.0f, 30.0f);
            Realm realm = this.realm();
            boolean opened = realm != null && Holdings.open(server, realm);
            if (!opened) {
                server.sendOverlayMessage(Component.translatable("holding.kingdomsatwar.steward.stranger", this.getName()).withStyle(ChatFormatting.GRAY));
            }
            this.playSound(opened ? ModSounds.humanYes(this.isFeminine()) : ModSounds.humanNo(this.isFeminine()), 0.8f, this.getVoicePitch());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.tickCount % 200 == 60 && !(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer)) {
            // abgesetzt, oder die Burg gehört seinem Herrn nicht mehr
            Realm realm = this.realm();
            Holding holding = realm == null ? null : Holdings.of(level, realm);
            if (holding == null || holding.steward == null || !this.isSteward(holding.steward)) {
                Holdings.puff(level, this);
                this.discard();
            }
        }
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.human(this.isFeminine()).hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.human(this.isFeminine()).death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.94f + ((this.getUUID().hashCode() & 0xff) / 255.0f) * 0.12f;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Realm", this.realm);
        output.putString("PersonName", this.personName);
        output.putInt("Kind", this.kind().ordinal());
        output.putInt("State", this.entityData.get(DATA_STATE));
        if (this.seat != null) {
            output.store("Seat", BlockPos.CODEC, this.seat);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.realm = input.getStringOr("Realm", "");
        this.personName = input.getStringOr("PersonName", "");
        this.entityData.set(DATA_KIND, (byte) input.getIntOr("Kind", 0));
        this.entityData.set(DATA_STATE, (byte) input.getIntOr("State", 0));
        this.seat = input.read("Seat", BlockPos.CODEC).orElse(null);
        if (this.seat != null) {
            this.setHomeTo(this.seat, ROAMS);
        }
        this.named();
    }
}
