package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.Fencer;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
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
 * Ein Kämpfer der Großen Arena oder ihr Meister (seit 2.0, {@link Fighter}). Er gehört der Arena: Sie ruft ihn, sagt ihm, gegen wen, und räumt ihn wieder weg; gespeichert wird er nie. Er
 * fällt nicht – wer fast am Ende ist, kniet nieder. Wie er ficht, steht in {@link Swordplay}.
 */
public class GladiatorEntity extends PathfinderMob implements Fencer, TalkPayload.Partner {
    private static final EntityDataAccessor<Byte> DATA_WHO = SynchedEntityData.defineId(GladiatorEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(GladiatorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> DATA_STANCE = SynchedEntityData.defineId(GladiatorEntity.class, EntityDataSerializers.STRING);

    private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
    private final Swordplay swordplay = new Swordplay(this);
    private int actStart;
    private boolean fighting;
    private @Nullable Vec3 way;
    private double haste = 1.0;
    private @Nullable Vec3 eyes;
    /** Die Arena, zu der er gehört (die Nummer der Siedlung). */
    private @Nullable UUID arena;

    public GladiatorEntity(EntityType<? extends GladiatorEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.bar.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    /** Ruft einen Kämpfer an diese Stelle. */
    public static GladiatorEntity call(ServerLevel level, Fighter who, Vec3 at, float yaw, @Nullable UUID arena) {
        GladiatorEntity fighter = ArenaGames.GLADIATOR.get().create(level, EntitySpawnReason.EVENT);
        fighter.entityData.set(DATA_WHO, (byte) who.ordinal());
        fighter.arena = arena;
        fighter.getAttribute(Attributes.MAX_HEALTH).setBaseValue(who.health);
        fighter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(who.speed);
        fighter.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(who.damage);
        fighter.setHealth(who.health);
        fighter.bar.setName(Component.translatable(who.nameKey()));
        fighter.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        fighter.setYBodyRot(yaw);
        fighter.setYHeadRot(yaw);
        level.addFreshEntity(fighter);
        return fighter;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 9.0f) {
            @Override
            public boolean canUse() {
                return !GladiatorEntity.this.fighting && GladiatorEntity.this.way == null && GladiatorEntity.this.stance().isEmpty() && super.canUse();
            }
        });
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_WHO, (byte) 0);
        builder.define(DATA_ACT, 0);
        builder.define(DATA_STANCE, "");
    }

    public Fighter who() {
        return Fighter.of(this.entityData.get(DATA_WHO));
    }

    public @Nullable UUID arena() {
        return this.arena;
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable(this.who().nameKey());
    }

    // =====================================================================================
    // Bewegungen
    // =====================================================================================

    @Override
    public String fencing() {
        return this.who().moves;
    }

    @Override
    public @Nullable String nextStrike(double distance) {
        return null;                                                                           // (wann er schlägt, entscheidet Swordplay)
    }

    @Override
    public int actState() {
        return this.entityData.get(DATA_ACT);
    }

    @Override
    public void actState(int state) {
        this.entityData.set(DATA_ACT, state);
    }

    @Override
    public float actTime(float partialTick) {
        return this.tickCount - this.actStart + partialTick;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ACT.equals(key)) {
            this.actStart = this.tickCount;
        }
    }

    /** Er verharrt in dieser Bewegung (leer: Er steht, wie er eben steht). */
    public void stay(String stance) {
        this.entityData.set(DATA_STANCE, stance);
    }

    public String stance() {
        return this.entityData.get(DATA_STANCE);
    }

    // =====================================================================================
    // Wohin, gegen wen
    // =====================================================================================

    public Swordplay swordplay() {
        return this.swordplay;
    }

    public boolean fighting() {
        return this.fighting;
    }

    /** Jetzt gilt es: gegen diesen hier. {@code barred}: mit seiner Leiste. */
    public void fight(LivingEntity against, boolean barred) {
        this.fighting = true;
        this.way = null;
        this.eyes = null;
        this.stay("");
        this.getNavigation().stop();
        this.setTarget(against);
        this.swordplay.begin();
        this.bar.setVisible(barred);
    }

    /** Der Kampf ist für ihn vorbei. */
    public void rest() {
        this.fighting = false;
        super.setTarget(null);
        this.swordplay.end();
        this.bar.setVisible(false);
    }

    /** Er geht dorthin. */
    public void go(Vec3 to, double haste) {
        this.way = to;
        this.haste = haste;
        this.stay("");
        this.getNavigation().moveTo(to.x, to.y, to.z, haste);
    }

    public boolean arrived() {
        return this.way == null;
    }

    /** Dorthin sieht er, solange er steht. */
    public void eyes(@Nullable Vec3 eyes) {
        this.eyes = eyes;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.fighting) {
            this.bar.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0f, 1.0f));
            LivingEntity target = this.getTarget();
            if (target == null || !target.isAlive() || target.level() != level) {
                this.swordplay.idle();
            } else {
                this.swordplay.tick(level, target);
            }
            return;
        }
        if (this.way != null) {
            double dx = this.way.x - this.getX();
            double dz = this.way.z - this.getZ();
            double far = dx * dx + dz * dz;
            if (far < 0.16) {
                this.way = null;
                this.getNavigation().stop();
            } else if (far < 9.0) {
                // (die Wegsuche hört schon einen guten Schritt vor dem Ziel auf: Den Rest geht er geradeaus)
                this.getNavigation().stop();
                this.getMoveControl().setWantedPosition(this.way.x, this.way.y, this.way.z, this.haste);
            } else if (this.tickCount % 12 == 0 || this.getNavigation().isDone()) {
                this.getNavigation().moveTo(this.way.x, this.way.y, this.way.z, this.haste);
            }
        } else if (this.eyes != null) {
            float yaw = Mth.approachDegrees(this.getYRot(), (float) (Mth.atan2(this.eyes.z - this.getZ(), this.eyes.x - this.getX()) * Mth.RAD_TO_DEG) - 90.0f, 14.0f);
            this.setYRot(yaw);
            this.setYBodyRot(yaw);
            this.setYHeadRot(yaw);
        }
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target != null || !this.fighting) {
            super.setTarget(target);                                                           // (im Kampf lässt er sich nicht ablenken)
        }
    }

    // =====================================================================================
    // Treffer
    // =====================================================================================

    /** Nur sein Gegner kann ihn treffen, und nur im Kampf; am Ende kniet er nieder. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, damage);
        }
        Entity by = source.getEntity();
        if (!this.fighting || !(by instanceof LivingEntity attacker) || !Arenas.opposes(this, attacker)) {
            return false;
        }
        damage = this.swordplay.meets(level, attacker, damage);
        if (damage <= 0.0f) {
            return false;
        }
        if (this.getHealth() - damage <= 1.0f) {
            this.setHealth(1.0f);
            this.bar.setProgress(0.0f);
            Arenas.beaten(level, this, attacker);
            return true;
        }
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) {
            this.swordplay.struck();
            Arenas.landed(level, attacker, this, damage);
        }
        return hurt;
    }

    @Override
    public boolean isPushable() {
        return this.fighting;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    // =====================================================================================
    // Ansprechen
    // =====================================================================================

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.who() == Fighter.MASTER && hand == InteractionHand.MAIN_HAND) {
            if (player instanceof ServerPlayer server) {
                ArenaTalk.open(server, this);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void answered(ServerPlayer player, int option) {
        ArenaTalk.answered(player, option);
    }

    /** Der Arenameister nimmt Wetten auch von den Rängen an. */
    @Override
    public double reach() {
        return this.who() == Fighter.MASTER ? 72.0 : TalkPayload.Partner.super.reach();
    }

    // =====================================================================================
    // Dies und das
    // =====================================================================================

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bar.removePlayer(player);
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
