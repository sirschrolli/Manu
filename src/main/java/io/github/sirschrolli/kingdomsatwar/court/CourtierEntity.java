package io.github.sirschrolli.kingdomsatwar.court;

import io.github.sirschrolli.kingdomsatwar.entity.villager.JourneyGoal;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Leute bei Hof (seit 2.0): wer in der Audienz eine Bitte hat, wer vor Gericht klagt oder angeklagt ist ({@link Court}), und der Herold, der die Taten seines Herrn ausruft ({@link Heralds}).
 * Sie kommen zu Fuß, tun, was ihnen gesagt wird, und gehen wieder; niemand kann ihnen etwas tun.
 */
public class CourtierEntity extends PathfinderMob implements Townsfolk, JourneyGoal.Traveller {
    private static final EntityDataAccessor<String> DATA_TRADE = SynchedEntityData.defineId(CourtierEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(CourtierEntity.class, EntityDataSerializers.BYTE);
    /** Welche Geste er zuletzt gemacht hat (Nummer in {@link Townsfolk#ACTS}), und darüber ein Zähler, damit man zweimal dieselbe sieht. */
    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(CourtierEntity.class, EntityDataSerializers.INT);
    private static final int FEMALE = 1;
    private static final int ASKS = 2;
    private static final int ACCUSED = 4;
    private static final int KNEELS = 8;
    private static final int CHEERS = 16;
    /** So groß ist ein Kind, gemessen an einem Erwachsenen. */
    private static final double SMALL = 0.64;

    private String personName = "";
    /** Wessen Hof das ist. */
    private @Nullable UUID lord;
    private @Nullable Vec3 way;
    private double pace = 0.42;
    /** So lange (Ticks) weiß schon niemand mehr etwas von ihm: Dann geht er. */
    private int lost;

    public CourtierEntity(EntityType<? extends CourtierEntity> type, Level level) {
        super(type, level);
        if (this.getNavigation() instanceof GroundPathNavigation navigation) {
            navigation.setCanOpenDoors(true);
        }
        // (wer neben einem Thronsaal ankommt, muss erst an der Wand entlang zur Tür: So weit denkt ein Wesen sonst nicht voraus)
        this.getNavigation().setMaxVisitedNodesMultiplier(4.0f);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 48.0).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TRADE, "peasant");
        builder.define(DATA_STATE, (byte) 0);
        builder.define(DATA_ACT, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(2, new JourneyGoal<>(this));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 9.0f, 1.0f));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    // =====================================================================================
    // Wer er ist
    // =====================================================================================

    public void become(String trade, String name, boolean female, @Nullable UUID lord) {
        this.entityData.set(DATA_TRADE, trade);
        this.entityData.set(DATA_STATE, (byte) (female ? FEMALE : 0));
        this.personName = name;
        this.lord = lord;
        this.grow();
        this.named();
    }

    private boolean child() {
        return this.trade().equals("child") || this.trade().equals("page");
    }

    private void grow() {
        if (this.getAttribute(Attributes.SCALE) != null) {
            this.getAttribute(Attributes.SCALE).setBaseValue(this.child() ? SMALL : 1.0);
        }
        this.refreshDimensions();
    }

    private void named() {
        boolean herald = this.trade().equals(Heralds.TRADE);
        this.setCustomName((herald ? Component.translatable("court.kingdomsatwar.herald", this.personName) : Component.literal(this.personName))
                .withStyle(this.asks() || herald ? ChatFormatting.GOLD : ChatFormatting.WHITE));
        this.setCustomNameVisible(this.asks() || herald);
    }

    public String personName() {
        return this.personName;
    }

    public @Nullable UUID lord() {
        return this.lord;
    }

    private boolean is(int flag) {
        return (this.entityData.get(DATA_STATE) & flag) != 0;
    }

    private void set(int flag, boolean on) {
        int state = this.entityData.get(DATA_STATE);
        int next = on ? state | flag : state & ~flag;
        if (next != state) {
            this.entityData.set(DATA_STATE, (byte) next);
        }
    }

    /** Er steht vor dem Thron und wartet auf eine Antwort. */
    public boolean asks() {
        return this.is(ASKS);
    }

    public void asks(boolean asks) {
        if (asks != this.asks()) {
            this.set(ASKS, asks);
            this.named();
        }
    }

    void accuse(boolean accused) {
        this.set(ACCUSED, accused);
    }

    void kneel(boolean kneels) {
        this.set(KNEELS, kneels);
    }

    void cheer(boolean cheers) {
        this.set(CHEERS, cheers);
    }

    @Override
    public String trade() {
        return this.entityData.get(DATA_TRADE);
    }

    @Override
    public boolean isFeminine() {
        return this.is(FEMALE);
    }

    @Override
    public @Nullable String posture() {
        boolean walks = this.getDeltaMovement().horizontalDistanceSqr() > 1.0e-3;
        return walks ? null : this.is(KNEELS) ? "kniet_da" : this.is(CHEERS) ? "jubelt" : this.is(ACCUSED) ? "angeklagt" : null;
    }

    @Override
    public int act() {
        return this.entityData.get(DATA_ACT);
    }

    /** Eine einzelne Geste ({@link Townsfolk#ACTS}). */
    public void act(String gesture) {
        int number = ACTS.indexOf(gesture);
        if (number >= 0) {
            this.entityData.set(DATA_ACT, ((this.act() >> ACT_BITS) + 1 & 0xffffff) << ACT_BITS | number);
        }
    }

    // =====================================================================================
    // Unterwegs
    // =====================================================================================

    /** Geh dorthin ({@code null}: bleib, wo du bist). */
    public void send(@Nullable Vec3 to, double pace) {
        this.way = to;
        this.pace = pace;
        if (to != null) {
            this.cheer(false);
            this.kneel(false);
        }
    }

    @Override
    public @Nullable Vec3 way() {
        return this.way;
    }

    @Override
    public double pace() {
        return this.pace;
    }

    public boolean there(double near) {
        return JourneyGoal.there(this, near);
    }

    /** Er wendet sich dorthin, mit dem ganzen Leib. */
    public void face(Vec3 at) {
        double dx = at.x - this.getX();
        double dz = at.z - this.getZ();
        if (dx * dx + dz * dz > 0.01) {
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
            this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 14.0f));
            this.yBodyRot = this.getYRot();
        }
        this.getLookControl().setLookAt(at.x, at.y, at.z, 30.0f, 30.0f);
    }

    /** Wird er hier noch gebraucht? */
    protected boolean wanted() {
        return Court.knows(this) || Heralds.knows(this) || Plots.knows(this);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.tickCount % 20 == 7) {
            // wer keinen Hof mehr hat (der Server ging aus, der Graf ist fort), geht seiner Wege
            this.lost = this.wanted() ? 0 : this.lost + 20;
            if (this.lost > 60) {
                vanish(level, this);
            }
        }
    }

    /** Er ist um die Ecke. */
    static void vanish(ServerLevel level, CourtierEntity who) {
        level.sendParticles(ParticleTypes.POOF, who.getX(), who.getY() + 0.8, who.getZ(), 8, 0.25, 0.5, 0.25, 0.01);
        who.discard();
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.isAlive() || player.isSecondaryUseActive() && !player.getItemInHand(hand).isEmpty()) {
            return super.mobInteract(player, hand);
        }
        if (player instanceof ServerPlayer server && hand == InteractionHand.MAIN_HAND) {
            boolean opened = this.talk(server);
            this.playSound(opened ? ModSounds.humanYes(this.isFeminine()) : ModSounds.humanNo(this.isFeminine()), 0.8f, this.getVoicePitch());
        }
        return InteractionResult.SUCCESS;
    }

    /** Ein Spieler spricht ihn an; {@code false}: Er hat ihm nichts zu sagen. */
    protected boolean talk(ServerPlayer player) {
        return Court.talk(player, this);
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
        return (this.child() ? 1.45f : 0.94f) + ((this.getUUID().hashCode() & 0xff) / 255.0f) * 0.12f;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("PersonName", this.personName);
        output.putString("Trade", this.trade());
        output.putInt("State", this.entityData.get(DATA_STATE));
        output.storeNullable("Lord", UUIDUtil.CODEC, this.lord);
        output.storeNullable("Way", Vec3.CODEC, this.way);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.personName = input.getStringOr("PersonName", "");
        this.entityData.set(DATA_TRADE, input.getStringOr("Trade", "peasant"));
        this.entityData.set(DATA_STATE, (byte) input.getIntOr("State", 0));
        this.lord = input.read("Lord", UUIDUtil.CODEC).orElse(null);
        this.way = input.read("Way", Vec3.CODEC).orElse(null);
        this.grow();
        this.named();
    }
}
