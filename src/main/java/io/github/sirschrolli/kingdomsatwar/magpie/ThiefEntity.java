package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Einer der „Elstern“ (seit 2.0): Nachts schleicht er geduckt in die Siedlung, räumt eine Truhe aus und macht, dass er fortkommt ({@link Heists}); im Nest sitzt er am Würfeltisch, bis ihn
 * jemand stört ({@link Nest}). Er greift niemanden von sich aus an. Wer ihn überrascht, bevor er einen bemerkt, hat ihn: Dann hebt er die Hände.
 */
public class ThiefEntity extends BanditEntity implements TalkPayload.Partner {
    /** Geduckt, mit leeren Händen. */
    public static final int SNEAKS = 0;
    /** Die Dolche gezogen. */
    public static final int FIGHTS = 1;
    /** Daheim: ganz gewöhnliche Leute. */
    public static final int HOME = 2;
    /** Er rennt um sein Leben. */
    public static final int RUNS = 3;
    /** So steht er mit gezogenen Dolchen, ohne zu kämpfen (der Messerwerfer im Nest). */
    public static final String ARMED = "!steht";

    private static final EntityDataAccessor<Byte> DATA_MOOD = SynchedEntityData.defineId(ThiefEntity.class, EntityDataSerializers.BYTE);
    /** Eine Bewegung, in der er verharrt (leer: keine). Beginnt sie mit „!“, gehört sie zu seinem Handwerk, auch wenn er gerade niemanden bestiehlt: Dann ist er vermummt. */
    private static final EntityDataAccessor<String> DATA_STANCE = SynchedEntityData.defineId(ThiefEntity.class, EntityDataSerializers.STRING);

    private @Nullable Vec3 way;
    private double haste = 1.0;
    private int idle;
    private double best;
    /** Ein Ort, den er ansieht, solange er steht. */
    private @Nullable Vec3 eyes;

    public ThiefEntity(EntityType<? extends ThiefEntity> type, Level level) {
        super(type, level, false);
        this.xpReward = 10;
        if (this.getNavigation() instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // (niemanden von sich aus angreifen, nicht umherspazieren)
        this.targetSelector.removeAllGoals(goal -> true);
        this.goalSelector.removeAllGoals(goal -> goal.getClass().getPackageName().startsWith("net.minecraft") && !(goal instanceof net.minecraft.world.entity.ai.goal.FloatGoal));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, ThiefEntity.class) {
            @Override
            public boolean canUse() {
                return ThiefEntity.this.mood() == FIGHTS && super.canUse();
            }
        });
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(4, new WayGoal());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_MOOD, (byte) SNEAKS);
        builder.define(DATA_STANCE, "");
    }

    // =====================================================================================
    // Wie er sich gibt
    // =====================================================================================

    public int mood() {
        return this.entityData.get(DATA_MOOD);
    }

    public void mood(int mood) {
        this.entityData.set(DATA_MOOD, (byte) mood);
        if (mood != FIGHTS) {
            super.setTarget(null);
        }
    }

    /** Er verharrt in dieser Bewegung (leer: Er steht, wie er eben steht; „!…“: vermummt, in einer Haltung der Diebe). */
    public void stay(String stance) {
        this.entityData.set(DATA_STANCE, stance);
    }

    public String stayed() {
        return this.entityData.get(DATA_STANCE);
    }

    /** Was davon zu sehen ist ({@code null}: Er steht, wie er eben steht). */
    public @Nullable String stance() {
        String stance = this.stayed().startsWith("!") ? this.stayed().substring(1) : this.stayed();
        return stance.isEmpty() || !this.fencingTimes().has(stance) ? null : stance;
    }

    /** Wie er geht ({@code null}: wie jeder). */
    public @Nullable String gait() {
        return switch (this.mood()) {
            case SNEAKS -> this.isLoaded() ? "huscht_sack" : "huscht";
            case RUNS -> this.isLoaded() ? "rennt_sack" : "rennt";
            case HOME -> this.stayed().startsWith("!") ? "huscht" : null;
            default -> null;
        };
    }

    /** Ist er die Anführerin? */
    public boolean leads() {
        return false;
    }

    @Override
    public String fencing() {
        return this.mood() == HOME && !this.isCaptive() && !this.stayed().startsWith("!") && !this.stayed().equals("matte") ? "alltag" : "dieb";
    }

    /** Schnell und hinterhältig. */
    @Override
    public @Nullable String nextStrike(double distance) {
        return this.random.nextInt(4) == 0 ? "genickstich" : "doppelzahn";
    }

    @Override
    protected int variants() {
        return 3;
    }

    /** Die Hände sind leer; seine Dolche gehören zu seinem Gewand und sind nur zu sehen, wenn er kämpft. */
    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {}

    /** Geduckt sieht man ihn schlecht (das gilt auch für Wachen und Soldaten). */
    @Override
    public double getVisibilityPercent(ServerLevel level, @Nullable Entity looking) {
        return super.getVisibilityPercent(level, looking) * (this.mood() == SNEAKS ? 0.32 : 1.0);
    }

    /** Daheim und beim Schleichen ist er für niemanden ein Gegner, solange keiner Alarm schlägt: Die Wachen bemerken ihn über {@link Heists}. */
    @Override
    public boolean canBeSeenAsEnemy() {
        return this.mood() != HOME && super.canBeSeenAsEnemy();
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target == null || this.mood() == FIGHTS ? target : null);
    }

    // =====================================================================================
    // Gehen und schauen
    // =====================================================================================

    /** Er macht sich auf den Weg ({@code null}: Er bleibt, wo er ist). */
    public void go(@Nullable Vec3 to, double haste) {
        this.way = to;
        this.haste = haste;
        this.idle = 0;
        this.best = Double.MAX_VALUE;
        if (to == null) {
            this.navigation.stop();
        }
    }

    public @Nullable Vec3 way() {
        return this.way;
    }

    public boolean there(double near) {
        return this.way == null || this.position().subtract(this.way).horizontalDistance() < near && Math.abs(this.getY() - this.way.y) < 3.0;
    }

    public void eyes(@Nullable Vec3 at) {
        this.eyes = at;
    }

    /** Auf seinen Weg: in Etappen, weil ein Weg durch eine ganze Siedlung zu lang ist; wer nicht weiterkommt, findet einen anderen. */
    private final class WayGoal extends Goal {
        WayGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return ThiefEntity.this.way != null && !ThiefEntity.this.isCaptive() && ThiefEntity.this.getTarget() == null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            ThiefEntity self = ThiefEntity.this;
            Vec3 to = self.way;
            if (to == null || self.there(0.7)) {
                self.getNavigation().stop();
                return;
            }
            Vec3 left = to.subtract(self.position()).multiply(1.0, 0.0, 1.0);
            double far = left.length();
            if (far < self.best - 0.6) {
                self.best = far;
                self.idle = 0;
            } else {
                self.idle++;
            }
            if (self.tickCount % 12 == 0 || self.getNavigation().isDone()) {
                Vec3 step = to;
                if (far > 15.0) {
                    Vec3 on = Court.ground((ServerLevel) self.level(), self.position().add(left.normalize().scale(13.0)), 6);
                    step = on == null ? to : on;
                }
                self.getNavigation().moveTo(step.x, step.y, step.z, self.haste);
            }
            if (self.idle > 110 && far > 2.0) {
                self.slip(left.normalize(), far);
            }
        }

        @Override
        public void stop() {
            ThiefEntity.this.getNavigation().stop();
        }
    }

    /** Eine Mauer, ein Graben: Da kommt ein Dieb hinüber. Er ist ein Stück weiter vorn, wenn ihn gerade niemand ansieht. */
    private void slip(Vec3 way, double far) {
        ServerLevel level = (ServerLevel) this.level();
        if (level.getNearestPlayer(this, 9.0) != null && this.idle < 260) {
            return;
        }
        for (double d = 2.0; d < Math.min(13.0, far); d += 1.0) {
            Vec3 at = Court.ground(level, this.position().add(way.scale(d)), 6);
            if (at != null) {
                this.getNavigation().stop();
                this.snapTo(at.x, at.y, at.z, this.getYRot(), 0.0f);
                this.idle = 0;
                this.best = far - d;
                return;
            }
        }
        this.idle = 0;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.eyes != null && !this.isCaptive() && this.getTarget() == null && this.getNavigation().isDone()) {
            Vec3 d = this.eyes.subtract(this.getEyePosition());
            float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0f;
            this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 12.0f));
            this.setYBodyRot(this.getYRot());
            this.setYHeadRot(this.getYRot());
            this.setXRot((float) -(Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG));
        }
    }

    /** Bemerkt er ihn? Wer sich duckt, kommt näher heran; wer hinter ihm ist, erst recht. Wer rennt, den hört er. */
    public boolean notices(LivingEntity who) {
        if (this.isCaptive() || !this.isAlive() || who.isSpectator() || !who.isAlive()) {
            return false;
        }
        double far = this.distanceTo(who);
        if (far > 14.0) {
            return false;
        }
        boolean low = who.isCrouching();
        Vec3 to = who.getEyePosition().subtract(this.getEyePosition()).normalize();
        boolean before = to.dot(Vec3.directionFromRotation(0.0f, this.getYHeadRot())) > 0.3;
        double reach = before ? low ? 5.5 : 12.5 : low ? 0.8 : who.isSprinting() ? 7.0 : 3.0;
        if (who.isInvisible()) {
            reach *= 0.3;
        }
        return far < reach && this.hasLineOfSight(who);
    }

    // =====================================================================================
    // Erwischt
    // =====================================================================================

    /** Er hat diese Sachen im Sack (leer: nichts mehr). */
    public void pack(List<ItemStack> loot) {
        this.sack().clear();
        loot.forEach(stack -> this.sack().add(stack.copy()));
        this.loaded(!loot.isEmpty());
    }

    @Override
    protected void onSurrender(ServerLevel level) {
        super.onSurrender(level);
        this.way = null;
        this.eyes = null;
        this.stay("");
        this.mood(SNEAKS);
        this.spill(level);
        Heists.caught(level, this);
    }

    /** Der Sack fällt zu Boden, und alles rollt heraus. */
    private void spill(ServerLevel level) {
        if (this.sack().isEmpty()) {
            return;
        }
        this.sack().forEach(stack -> this.spawnAtLocation(level, stack));
        Heists.back(level, this, this.sack());
        this.sack().clear();
        this.loaded(false);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        Heists.back(level, this, this.sack());
        super.dropCustomDeathLoot(level, source, recentlyHit);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (Nest.looksOn(this) && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;                                                                      // (im Zweikampf geht es nur um die beiden)
        }
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.isAlive() && !this.isCaptive() && !(this instanceof MagpieEntity)) {
            Heists.struck(level, this, source.getEntity());
            Nest.struck(level, this, source.getEntity());
        }
        return hurt;
    }

    /** Von hinten auf die Schulter getippt: Wer ihn so überrascht, hat ihn. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (this.isAlive() && !this.isCaptive() && hand == InteractionHand.MAIN_HAND && this.mood() != FIGHTS) {
            if (this.level() instanceof ServerLevel level && player instanceof ServerPlayer server) {
                if (this.mood() == HOME) {
                    Nest.talk(server, this);
                } else if (this.mood() == SNEAKS && Heists.surprises(level, this, server)) {
                    this.surrender(level, server);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.interact(player, hand, location);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        InteractionResult result = super.mobInteract(player, hand);
        if (!result.consumesAction() && this.captive() == SURRENDERED && hand == InteractionHand.MAIN_HAND) {
            if (player instanceof ServerPlayer server) {
                Heists.talk(server, this);
            }
            return InteractionResult.SUCCESS;
        }
        return result;
    }

    @Override
    public void answered(ServerPlayer player, int option) {
        if (this.captive() == SURRENDERED) {
            Heists.answered(player, this, option);
        } else if (this.mood() == HOME) {
            Nest.answered(player, this, option);
        } else {
            Contacts.answered(player, this, option);
        }
    }

    /** Gefangene bleiben, alle anderen räumt weg, wer sie gerufen hat. */
    @Override
    public boolean shouldBeSaved() {
        return this.isCaptive() && super.shouldBeSaved();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected float getSoundVolume() {
        return this.mood() == SNEAKS ? 0.15f : super.getSoundVolume();
    }

    /** Auf weichen Sohlen. */
    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (this.mood() != SNEAKS) {
            super.playStepSound(pos, state);
        }
    }

    @Override
    public int getAmbientSoundInterval() {
        return 400;
    }

    @Override
    protected net.minecraft.sounds.@Nullable SoundEvent getAmbientSound() {
        return this.mood() == HOME ? super.getAmbientSound() : null;
    }
}
