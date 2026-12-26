package io.github.sirschrolli.kingdomsatwar.entity.realm;

import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenEnvoyPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Der Gesandte eines Reichs (seit 3.0.2): steht im Thronsaal neben dem Herrscher, im Wappenrock seines Reichs mit Federhut und einer
 * Urkunde in der Hand. Er kämpft nicht und verlässt seinen Platz nicht; wer ihn anspricht, verhandelt mit dem Reich
 * ({@link Diplomacy}). Wer ihn angreift, liegt mit dem Reich im Krieg; fällt er, kommt nach einem Tag ein neuer.
 */
public class RealmEnvoyEntity extends PathfinderMob {
    private static final EntityDataAccessor<String> DATA_REALM = SynchedEntityData.defineId(RealmEnvoyEntity.class, EntityDataSerializers.STRING);
    /** Wie weit man vom Gesandten stehen darf, solange sein Fenster offen ist. */
    public static final double TALK_RANGE = 8.0;

    private @Nullable BlockPos home;
    /** Wie lange er sich noch verneigt (Ticks; nach einem Vertrag). */
    private int bowTicks;

    public RealmEnvoyEntity(EntityType<? extends RealmEnvoyEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        if (this.navigation instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(3, new ReturnHomeGoal());
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0f, 1.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_REALM, Realm.EISENMARK.id());
    }

    public Realm realm() {
        return Realm.byId(this.entityData.get(DATA_REALM));
    }

    public void setRealm(Realm realm) {
        this.entityData.set(DATA_REALM, realm.id());
        this.setCustomName(Component.translatable("entity.kingdomsatwar.realm_envoy.named", realm.shortName()));
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.Envoys.CHARTER.get()));
    }

    /** Sein Platz im Thronsaal (dorthin kehrt er zurück). */
    public void setHome(BlockPos home) {
        this.home = home.immutable();
    }

    public @Nullable BlockPos home() {
        return this.home;
    }

    /** Nach einem Vertrag verneigt er sich kurz. */
    public void bow() {
        this.bowTicks = 30;
    }

    /** Für das Modell: wie tief er sich gerade verneigt (0 bis 1). */
    public float bowAmount() {
        return this.bowTicks <= 0 ? 0.0f : (float) Math.sin(Math.PI * this.bowTicks / 30.0);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.bowTicks > 0) {
            this.bowTicks--;
        }
    }

    // =====================================================================================
    // Verhandeln
    // =====================================================================================

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer server) || !(this.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        this.getLookControl().setLookAt(player);
        ModNetwork.send(server, OpenEnvoyPayload.of(level, server, this, null, false));
        this.playSound(ModSounds.HUMAN_MALE.ambient().get(), 0.7f, 0.92f);
        return InteractionResult.CONSUME;
    }

    // =====================================================================================
    // Schaden
    // =====================================================================================

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer player && !player.isCreative()) {
            Diplomacy.envoyAttacked(level, player, this.realm());
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            RealmState state = RealmState.of(level);
            state.setEnvoyGone(this.realm(), level.getGameTime());
            state.save(level);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.HUMAN_MALE.hurt().get();
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.HUMAN_MALE.death().get();
    }

    /** Seit 4.0.4 eine eigene, etwas tiefere Männerstimme. */
    @Override
    public float getVoicePitch() {
        return 0.92f + this.random.nextFloat() * 0.04f;
    }

    // =====================================================================================
    // Speichern
    // =====================================================================================

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Realm", this.realm().id());
        if (this.home != null) {
            output.store("Home", BlockPos.CODEC, this.home);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_REALM, input.getStringOr("Realm", Realm.EISENMARK.id()));
        this.home = input.read("Home", BlockPos.CODEC).orElse(null);
    }

    /** Zurück an seinen Platz, wenn ihn jemand weggestoßen hat. */
    private final class ReturnHomeGoal extends Goal {
        ReturnHomeGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            BlockPos home = RealmEnvoyEntity.this.home;
            return home != null && !RealmEnvoyEntity.this.blockPosition().closerThan(home, 1.5);
        }

        @Override
        public boolean canContinueToUse() {
            return !RealmEnvoyEntity.this.navigation.isDone();
        }

        @Override
        public void start() {
            BlockPos home = RealmEnvoyEntity.this.home;
            if (home != null) {
                RealmEnvoyEntity.this.navigation.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.8);
            }
        }
    }
}
