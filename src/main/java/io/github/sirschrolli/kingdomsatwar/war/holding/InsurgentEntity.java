package io.github.sirschrolli.kingdomsatwar.war.holding;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerGoals;
import io.github.sirschrolli.kingdomsatwar.group.Groups;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Bauer im Aufstand gegen den neuen Herrn einer Burg (seit 2.0, Teil 10): mit Werkzeug oder Fackel. Er fällt nicht – wer besiegt ist, kniet mit erhobenen Händen und läuft nach einer
 * Weile heim. Ist der Aufstand vorbei, gehen alle.
 */
public class InsurgentEntity extends PathfinderMob implements Townsfolk, Enemy {
    private static final EntityDataAccessor<Byte> DATA_TRADE = SynchedEntityData.defineId(InsurgentEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(InsurgentEntity.class, EntityDataSerializers.BYTE);
    private static final String[] TRADES = {"farmer", "lumberjack", "miner", "smith", "peasant", "shepherd", "butcher", "peasant"};
    private static final int FIGHTS = 0;
    private static final int YIELDED = 1;
    private static final int LEAVES = 2;
    private static final int FEMALE = 4;
    /** Ab diesem Teil seiner Lebenskraft gibt er auf. */
    private static final float ENOUGH = 0.2f;
    private static final float DAMAGE = 4.5f;

    private String realm = "";
    private @Nullable UUID lord;
    private BlockPos spot = BlockPos.ZERO;
    private int since;

    public InsurgentEntity(EntityType<? extends InsurgentEntity> type, Level level) {
        super(type, level);
        if (this.getNavigation() instanceof GroundPathNavigation navigation) {
            navigation.setCanOpenDoors(true);
        }
        this.setPersistenceRequired();
        this.xpReward = 4;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 26.0).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.FOLLOW_RANGE, 26.0)
                .add(Attributes.ATTACK_DAMAGE, DAMAGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TRADE, (byte) 0);
        builder.define(DATA_STATE, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new Beaten());
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true) {
            @Override
            public boolean canUse() {
                return InsurgentEntity.this.isRebel() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return InsurgentEntity.this.isRebel() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(3, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(4, new Rally());
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return InsurgentEntity.this.isRebel() && super.canUse();
            }
        });
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, (target, level) -> this.isRebel() && this.hates(target)));
    }

    // =====================================================================================
    // Wer er ist
    // =====================================================================================

    /** Er erhebt sich gegen {@code lord}; bei {@code spot} rotten sie sich zusammen. */
    void rise(Realm realm, UUID lord, BlockPos spot) {
        this.realm = realm.id();
        this.lord = lord;
        this.spot = spot.immutable();
        int trade = this.random.nextInt(TRADES.length);
        this.entityData.set(DATA_TRADE, (byte) trade);
        this.entityData.set(DATA_STATE, (byte) (this.random.nextInt(3) == 0 ? FEMALE : 0));
        this.setItemSlot(EquipmentSlot.MAINHAND, this.weapon());
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
    }

    private ItemStack weapon() {
        return switch (this.trade()) {
            case "farmer" -> new ItemStack(Items.IRON_HOE);
            case "lumberjack" -> new ItemStack(Items.IRON_AXE);
            case "miner" -> new ItemStack(Items.IRON_PICKAXE);
            case "smith", "butcher", "shepherd" -> new ItemStack(Items.IRON_SHOVEL);          // (zu sehen ist das Gerät seines Berufs: Hammer, Beil, Hirtenstab)
            default -> new ItemStack(Items.TORCH);
        };
    }

    private int state() {
        return this.entityData.get(DATA_STATE) & 3;
    }

    private void state(int state) {
        this.entityData.set(DATA_STATE, (byte) (this.entityData.get(DATA_STATE) & FEMALE | state));
        this.since = 0;
    }

    /** Der Herr, seine Gruppe und alle, die ihnen dienen. */
    private boolean hates(Entity target) {
        if (this.lord == null || target instanceof Player player && (player.isCreative() || player.isSpectator()) || !(target instanceof Player || target instanceof SoldierEntity)) {
            return false;
        }
        UUID other = target instanceof Player player ? player.getUUID() : PlayerRealms.lordOf(target);
        return other != null && (other.equals(this.lord) || Groups.together(this.lord, other));
    }

    @Override
    public String trade() {
        return TRADES[Mth.clamp(this.entityData.get(DATA_TRADE), 0, TRADES.length - 1)];
    }

    @Override
    public boolean isFeminine() {
        return (this.entityData.get(DATA_STATE) & FEMALE) != 0;
    }

    @Override
    public ItemStack tradeItem() {
        ItemStack held = this.getMainHandItem();
        return held.is(Items.TORCH) ? ItemStack.EMPTY : held;
    }

    @Override
    public boolean isRebel() {
        return this.state() == FIGHTS;
    }

    @Override
    public boolean hasSurrendered() {
        return this.state() == YIELDED;
    }

    // =====================================================================================
    // Kämpfen, aufgeben, heimgehen
    // =====================================================================================

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, damage);
        }
        if (this.state() != FIGHTS) {
            return false;                                                                    // wer aufgegeben hat, dem tut niemand mehr etwas
        }
        float floor = this.getMaxHealth() * ENOUGH;
        if (this.getHealth() - damage <= floor) {
            super.hurtServer(level, source, Math.max(0.01f, this.getHealth() - floor));
            if (this.isAlive()) {
                this.surrender(level, source.getEntity());
            }
            return true;
        }
        return super.hurtServer(level, source, damage);
    }

    /** Er wirft sein Werkzeug weg und bittet um Gnade. */
    void surrender(ServerLevel level, @Nullable Entity by) {
        if (this.state() != FIGHTS) {
            return;
        }
        this.state(YIELDED);
        this.setTarget(null);
        this.getNavigation().stop();
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(32.0), m -> m.getTarget() == this)) {
            mob.setTarget(null);
        }
        this.playSound(ModSounds.humanNo(this.isFeminine()), 1.0f, this.getVoicePitch());
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.6, this.getZ(), 6, 0.3, 0.2, 0.3, 0.01);
        if (by instanceof Player player) {
            player.giveExperiencePoints(this.xpReward);
        }
    }

    /** Es ist vorbei: Er geht heim. */
    void goHome() {
        if (this.state() != LEAVES) {
            this.state(LEAVES);
            this.setTarget(null);
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.since++;
        switch (this.state()) {
            case YIELDED -> {
                if (this.since > 260 + (this.getId() & 127)) {
                    this.goHome();
                }
            }
            case LEAVES -> {
                if (this.since > 160 && (level.getNearestPlayer(this, 20.0) == null || this.since > 420)) {
                    Holdings.puff(level, this);
                    this.discard();
                }
            }
            default -> {
                if (this.tickCount % 60 == 17 && !this.realm.isEmpty() && !Uprisings.goesOn(level, Realm.byId(this.realm), this.getUUID())) {
                    this.goHome();
                }
            }
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hurt = super.doHurtTarget(level, target);
        if (hurt && this.getMainHandItem().is(Items.TORCH) && this.random.nextInt(4) == 0) {
            target.igniteForSeconds(2.0f);
        }
        return hurt;
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return this.state() == FIGHTS && super.canBeSeenAsEnemy();
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof InsurgentEntity one && one.realm.equals(this.realm)
                || other instanceof io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity man && man.realm().id().equals(this.realm) || super.considersEntityAsAlly(other);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /** Besiegt: still sitzen; danach auf und davon. */
    private final class Beaten extends Goal {
        Beaten() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return InsurgentEntity.this.state() != FIGHTS;
        }

        @Override
        public void tick() {
            InsurgentEntity self = InsurgentEntity.this;
            if (self.hasSurrendered()) {
                self.getNavigation().stop();
                Player near = self.level().getNearestPlayer(self, 8.0);
                if (near != null) {
                    self.getLookControl().setLookAt(near, 10.0f, 10.0f);
                }
            } else if (self.getNavigation().isDone()) {
                Vec3 away = self.position().subtract(Vec3.atCenterOf(self.spot)).multiply(1.0, 0.0, 1.0);
                double angle = (away.lengthSqr() < 1.0 ? self.getRandom().nextDouble() * Math.PI * 2.0 : Math.atan2(away.z, away.x)) + (self.getRandom().nextDouble() - 0.5) * 1.2;
                self.getNavigation().moveTo(self.getX() + Math.cos(angle) * 14.0, self.getY(), self.getZ() + Math.sin(angle) * 14.0, 1.2);
            }
        }
    }

    /** Ohne Gegner: Sie stehen beisammen, schütteln ihr Werkzeug und murren. */
    private final class Rally extends Goal {
        private int shout = 30;
        private int repath;

        Rally() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return InsurgentEntity.this.isRebel() && InsurgentEntity.this.getTarget() == null;
        }

        @Override
        public void tick() {
            InsurgentEntity self = InsurgentEntity.this;
            if (self.distanceToSqr(Vec3.atBottomCenterOf(self.spot)) > 9.0) {
                if (--this.repath <= 0) {
                    this.repath = 20;
                    if (!self.getNavigation().moveTo(self.spot.getX() + 0.5, self.spot.getY(), self.spot.getZ() + 0.5, 0.9) && VillagerGoals.standable(self.level(), self.blockPosition())) {
                        self.spot = self.blockPosition();
                    }
                }
            } else {
                Player near = self.level().getNearestPlayer(self, 18.0);
                if (near != null && !near.isSpectator()) {
                    self.getLookControl().setLookAt(near, 10.0f, 30.0f);
                }
            }
            if (--this.shout <= 0) {
                this.shout = 40 + self.getRandom().nextInt(70);
                self.playSound(ModSounds.humanNo(self.isFeminine()), 0.9f, self.getVoicePitch() * 0.96f);
            }
        }
    }

    // =====================================================================================
    // Stimme und Speichern
    // =====================================================================================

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
        return 0.9f + ((this.getUUID().hashCode() & 0xff) / 255.0f) * 0.2f;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Realm", this.realm);
        if (this.lord != null) {
            output.store("Lord", UUIDUtil.CODEC, this.lord);
        }
        output.store("Spot", BlockPos.CODEC, this.spot);
        output.putInt("Trade", this.entityData.get(DATA_TRADE));
        output.putInt("State", this.entityData.get(DATA_STATE));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.realm = input.getStringOr("Realm", "");
        this.lord = input.read("Lord", UUIDUtil.CODEC).orElse(null);
        this.spot = input.read("Spot", BlockPos.CODEC).orElse(this.blockPosition());
        this.entityData.set(DATA_TRADE, (byte) input.getIntOr("Trade", 0));
        this.entityData.set(DATA_STATE, (byte) input.getIntOr("State", 0));
    }
}
