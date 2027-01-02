package io.github.sirschrolli.kingdomsatwar.entity.realm;

import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenEnvoyPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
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
public class RealmEnvoyEntity extends PathfinderMob implements io.github.sirschrolli.kingdomsatwar.war.Diplomacy.Partner {
    private static final EntityDataAccessor<String> DATA_REALM = SynchedEntityData.defineId(RealmEnvoyEntity.class, EntityDataSerializers.STRING);
    /** Seine Geste (seit 2.0): unten die Nummer, darüber ein Zähler, damit dieselbe Geste zweimal hintereinander ankommt. */
    private static final EntityDataAccessor<Integer> DATA_GESTURE = SynchedEntityData.defineId(RealmEnvoyEntity.class, EntityDataSerializers.INT);
    /** Was er tut: sich verneigen, mit den Händen reden (drei Arten), aus der Urkunde vorlesen, erschrecken. */
    public static final int NONE = 0;
    public static final int BOWS = 1;
    public static final int TALKS = 2;
    public static final int READS = 5;
    public static final int STARTLED = 6;
    /** Die Bewegungen dazu (assets/…/ruler/troop_court.moves) und wie lange sie dauern (Ticks). */
    public static final List<String> CLIPS = List.of("", "verneigt", "spricht_a", "spricht_b", "spricht_c", "liest", "erschrickt");
    private static final int[] LONG = {0, 46, 56, 52, 42, 110, 36};
    /** So lange liegt er da, bevor er verschwindet. */
    public static final int FALL_TICKS = 40;
    /** Wen er schon begrüßt hat, den lässt er so lange (Ticks) in Ruhe. */
    private static final int GREETS_AGAIN = 2400;
    /** So lange (Ticks) redet er mit dem, der ihn angesprochen hat. */
    private static final int CHAT = 500;
    /** Wie weit man vom Gesandten stehen darf, solange sein Fenster offen ist. */
    public static final double TALK_RANGE = 8.0;

    private @Nullable BlockPos home;
    /** Ab wann (Ticks) er die nächste Geste machen darf, und bis wann er noch redet. */
    private int free;
    private int chatUntil;
    private @Nullable UUID guest;
    private int greeted = -GREETS_AGAIN;
    private int nextReading = 200;
    /** Beim Zuschauer: seit wann er die Geste macht. */
    private int gestureSince = -1000;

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
        builder.define(DATA_GESTURE, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_GESTURE.equals(accessor)) {
            this.gestureSince = this.tickCount;
        }
    }

    /** Die Nummer der Geste ({@link #CLIPS}); 0: keine. */
    public int gesture() {
        return this.entityData.get(DATA_GESTURE) & 15;
    }

    public int gestureCount() {
        return this.entityData.get(DATA_GESTURE) >> 4;
    }

    /** Wie lange er die Geste schon macht (Ticks). */
    public float gestureTime(float partialTicks) {
        return this.tickCount - this.gestureSince + partialTicks;
    }

    /** Macht eine Geste ({@link #CLIPS}). */
    public void gesture(int number) {
        this.entityData.set(DATA_GESTURE, this.gestureCount() + 1 << 4 | number);
        this.free = this.tickCount + LONG[number];
    }

    @Override
    public net.minecraft.world.entity.Entity body() {
        return this;
    }

    @Override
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

    /** Nach einem Vertrag verneigt er sich. */
    @Override
    public void bow() {
        this.gesture(BOWS);
    }

    /** Wer hereinkommt, wird mit einer Verneigung begrüßt; wer mit ihm redet, sieht ihn mit den Händen reden; sonst liest er manchmal in der Urkunde. */
    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.tickCount % 40 == 5) {
            io.github.sirschrolli.kingdomsatwar.war.fall.Successions.convert(level, this);     // (vielleicht dient er inzwischen einem anderen Reich)
        }
        if (this.gesture() != NONE && this.tickCount >= this.free) {
            this.entityData.set(DATA_GESTURE, this.gestureCount() << 4);
        }
        if (this.tickCount < this.free || this.tickCount % 5 != 0 || !this.navigation.isDone()) {
            return;
        }
        if (this.tickCount < this.chatUntil) {
            Player partner = this.guest == null ? null : level.getPlayerByUUID(this.guest);
            if (partner == null || !partner.isAlive() || partner.distanceToSqr(this) > TALK_RANGE * TALK_RANGE) {
                this.chatUntil = 0;
            } else if (this.random.nextInt(5) == 0) {
                this.gesture(TALKS + this.random.nextInt(3));
            }
            return;
        }
        Player near = level.getNearestPlayer(this, 6.0);
        if (near != null && !near.isSpectator() && this.hasLineOfSight(near)) {
            if (this.tickCount - this.greeted > GREETS_AGAIN || !near.getUUID().equals(this.guest)) {
                this.guest = near.getUUID();
                this.greeted = this.tickCount;
                this.nextReading = this.tickCount + 400 + this.random.nextInt(400);
                this.getLookControl().setLookAt(near);
                this.gesture(BOWS);
            }
        }
        if (this.tickCount > this.nextReading) {
            this.nextReading = this.tickCount + 500 + this.random.nextInt(900);
            this.gesture(READS);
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
        this.guest = player.getUUID();
        this.greeted = this.tickCount;
        this.chatUntil = this.tickCount + CHAT;
        if (this.tickCount >= this.free) {
            this.gesture(TALKS + this.random.nextInt(3));
        }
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
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && this.isAlive() && (this.gesture() != STARTLED || this.tickCount >= this.free)) {
            this.gesture(STARTLED);
        }
        return hurt;
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= FALL_TICKS && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(RemovalReason.KILLED);
        }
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
