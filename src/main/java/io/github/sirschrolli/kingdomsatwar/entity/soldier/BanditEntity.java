package io.github.sirschrolli.kingdomsatwar.entity.soldier;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;

import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Banditen streifen nachts unter freiem Himmel durchs Land – mit Axt oder Bogen. Sie greifen Spieler,
 * Dorfbewohner und Soldaten an und tragen oft ein paar erbeutete Smaragde bei sich.
 *
 * <p>Seit 3.2.4 ergibt sich mancher, wenn ein Spieler ihn schwer verwundet: Er wirft die Waffe fort und kniet mit erhobenen Händen.
 * Mit {@link io.github.sirschrolli.kingdomsatwar.registry.Jails#SHACKLES Fesseln} lässt er sich binden und an der Kette führen, in den
 * Kerker einer Siedlung (siehe {@link io.github.sirschrolli.kingdomsatwar.bounty.Jail}).
 */
public class BanditEntity extends Monster implements Fencer, RangedAttackMob {
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(BanditEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_CAPTIVE = SynchedEntityData.defineId(BanditEntity.class, EntityDataSerializers.BYTE);
    /** Seit 2.0: welche Bewegung er zuletzt begann ({@link Fencer}). */
    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(BanditEntity.class, EntityDataSerializers.INT);
    /** Seit 2.0: Er schleppt Beute (dann hat er einen prallen Sack auf dem Rücken). */
    private static final EntityDataAccessor<Boolean> DATA_LOADED = SynchedEntityData.defineId(BanditEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int VARIANTS = 3;
    /** So lange (Ticks) fällt er und bleibt liegen, bevor er verschwindet. */
    public static final int FALL_TICKS = 44;

    /** Frei (kämpft). */
    public static final int FREE = 0;
    /** Hat sich ergeben: kniet mit erhobenen Händen, bis ihn jemand fesselt (oder er sich davonmacht). */
    public static final int SURRENDERED = 1;
    /** Gefesselt: die Hände auf dem Rücken, an der Kette dessen, der ihn gefangen hat. */
    public static final int BOUND = 2;
    /** Sitzt im Kerker auf seiner Pritsche. */
    public static final int JAILED = 3;

    /** Unter so viel seiner Lebenskraft (Anteil) ergibt sich ein Bandit vielleicht. */
    public static final float WOUNDED = 0.3f;
    /** So oft ergibt sich ein Bandit, wenn er zum ersten Mal schwer verwundet ist (sonst kämpft er bis zuletzt). */
    public static final float SURRENDERS = 0.5f;
    /** So lange (Ticks) kniet er; ist er dann nicht gefesselt, macht er sich davon. */
    public static final int SURRENDER_TICKS = 2400;

    private final boolean archer;
    /** Seit 3.2.4: gefangen ({@link #FREE} … {@link #JAILED}) – auf dem Server; der Client liest {@link #DATA_CAPTIVE}. */
    private int surrenderTicks;
    /** Hat er schon gewürfelt, ob er sich ergibt (und das Ergebnis)? */
    private boolean rolled;
    private boolean yieldsRoll;
    /** Wohin er kniet (zu dem, dem er sich ergab). */
    private float yieldYaw;
    /** Seit wann er im Kerker sitzt (Spielzeit) und wo das Pult des Kerkermeisters steht. */
    private long jailedAt;
    private @Nullable BlockPos ledger;
    private int actStart;

    public BanditEntity(EntityType<? extends BanditEntity> type, Level level, boolean archer) {
        super(type, level);
        this.archer = archer;
        if (archer) {
            this.goalSelector.addGoal(3, new RangedBowAttackGoal<>(this, 1.0, 25, 15.0f));
        } else {
            this.goalSelector.addGoal(3, new StrikeGoal<>(this, 1.2, false));
            // seit 2.5.0: wer mit der Axt kämpft, wirft vorher ab und zu ein Messer
            this.goalSelector.addGoal(2, new io.github.sirschrolli.kingdomsatwar.knight.ThrowKnifeGoal(this));
        }
        this.xpReward = 8;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.ARMOR, 3.0)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    public boolean isArcher() {
        return this.archer;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(0, new CaptiveGoal());
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10.0f));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, BanditEntity.class).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, SoldierEntity.class, true));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
    }

    // =====================================================================================
    // Daten
    // =====================================================================================

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, (byte) 0);
        builder.define(DATA_CAPTIVE, (byte) FREE);
        builder.define(DATA_ACT, 0);
        builder.define(DATA_LOADED, false);
    }

    // =====================================================================================
    // Bewegungen (seit 2.0): räumlich, aus dem Kleiderschrank der Truppen
    // =====================================================================================

    @Override
    public String fencing() {
        return RogueMoves.kind(this);
    }

    @Override
    public @Nullable String nextStrike(double distance) {
        return RogueMoves.strike(this, distance, this.random);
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

    /** Trägt er einen Beutesack? */
    public boolean isLoaded() {
        return this.entityData.get(DATA_LOADED);
    }

    protected void loaded(boolean loaded) {
        this.entityData.set(DATA_LOADED, loaded);
    }

    /** Er fällt, bleibt liegen und verschwindet erst dann (wie die Krieger der Reiche). */
    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= FALL_TICKS && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(RemovalReason.KILLED);
        }
    }

    /** Haben sie einen Spieler erschlagen, lachen sie. */
    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity, net.minecraft.world.damagesource.DamageSource source) {
        if (entity instanceof Player) {
            for (BanditEntity mate : level.getEntitiesOfClass(BanditEntity.class, this.getBoundingBox().inflate(14.0), b -> b.isAlive() && !b.isCaptive())) {
                mate.act("jubelt");
            }
        }
        return super.killedEntity(level, entity, source);
    }

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(variant, 0, this.variants() - 1));
    }

    /** So viele verschiedene gibt es von seiner Art. */
    protected int variants() {
        return VARIANTS;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Variant", this.getVariant());
        if (this.gang > 0) {
            output.putInt("Gang", this.gang);
        }
        if (this.plunders != null) {
            output.store("Plunders", BlockPos.CODEC, this.plunders);
            if (!this.sack.isEmpty()) {
                output.store("Sack", ItemStack.CODEC.listOf(), this.sack);
            }
        }
        if (this.captive() != FREE) {
            output.putInt("Captive", this.captive());
            output.putInt("SurrenderTicks", this.surrenderTicks);
            output.putFloat("YieldYaw", this.yieldYaw);
            output.putLong("JailedAt", this.jailedAt);
            if (this.ledger != null) {
                output.store("Ledger", BlockPos.CODEC, this.ledger);
            }
        }
        if (this.rolled) {
            output.putInt("YieldRoll", this.yieldsRoll ? 2 : 1);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setVariant(input.getIntOr("Variant", 0));
        this.gang = input.getIntOr("Gang", 0);
        input.read("Plunders", BlockPos.CODEC).ifPresent(this::plunder);
        this.sack.clear();
        input.read("Sack", ItemStack.CODEC.listOf()).ifPresent(this.sack::addAll);
        this.entityData.set(DATA_LOADED, !this.sack.isEmpty());
        if (this.gang > 0 && this.hasHome()) {
            this.goalSelector.addGoal(5, new net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal(this, 1.0));
        }
        this.setCaptive(input.getIntOr("Captive", FREE));
        this.surrenderTicks = input.getIntOr("SurrenderTicks", 0);
        this.yieldYaw = input.getFloatOr("YieldYaw", 0.0f);
        this.jailedAt = input.getLongOr("JailedAt", 0L);
        this.ledger = input.read("Ledger", BlockPos.CODEC).orElse(null);
        int roll = input.getIntOr("YieldRoll", 0);
        this.rolled = roll > 0;
        this.yieldsRoll = roll == 2;
    }

    // =====================================================================================
    // Gefangen (seit 3.2.4): sich ergeben, gefesselt, im Kerker
    // =====================================================================================

    /** Wie es um ihn steht: {@link #FREE}, {@link #SURRENDERED}, {@link #BOUND} oder {@link #JAILED}. */
    public int captive() {
        return this.entityData.get(DATA_CAPTIVE);
    }

    /** Hat er sich ergeben (und ist seither gefangen)? */
    public boolean isCaptive() {
        return this.captive() != FREE;
    }

    protected void setCaptive(int captive) {
        this.entityData.set(DATA_CAPTIVE, (byte) Mth.clamp(captive, FREE, JAILED));
    }

    /** Seit wann er im Kerker sitzt (Spielzeit). */
    public long jailedAt() {
        return this.jailedAt;
    }

    /** Für Tests und das Pult: wann er in den Kerker kam. */
    public void setJailedAt(long time) {
        this.jailedAt = time;
    }

    /** Das Pult des Kerkermeisters, in dessen Kerker er sitzt (oder {@code null}). */
    public @Nullable BlockPos ledger() {
        return this.ledger;
    }

    /**
     * Ergibt er sich, statt weiterzukämpfen? Ein Bandit würfelt einmal, wenn er zum ersten Mal schwer verwundet ist ({@link #SURRENDERS});
     * der Hauptmann entscheidet anders (siehe dort), Piraten nie.
     */
    protected boolean yields(ServerLevel level) {
        if (!this.rolled) {
            this.rolled = true;
            this.yieldsRoll = this.random.nextFloat() < SURRENDERS;
        }
        return this.yieldsRoll;
    }

    /** Für Tests: ob er sich ergibt, ohne zu würfeln. */
    public void setYields(boolean yields) {
        this.rolled = true;
        this.yieldsRoll = yields;
    }

    /** Ein Spieler verwundet ihn schwer: Ergibt er sich, fällt er nicht – er kniet nieder. */
    @Override
    public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float damage) {
        if (this.captive() == FREE && this.isAlive() && source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player
                && !player.isSpectator() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                && this.getHealth() - damage <= this.getMaxHealth() * WOUNDED && this.yields(level)) {
            this.setHealth(Math.max(2.0f, Math.min(this.getHealth(), this.getHealth() - damage)));
            this.surrender(level, player);
            return true;
        }
        return super.hurtServer(level, source, damage);
    }

    /**
     * Er ergibt sich {@code player}: Die Waffe fällt (sie ist hin), er kniet mit erhobenen Händen und dem Gesicht zum Sieger. Wer ihn
     * jetzt nicht fesselt, dem macht er sich nach {@link #SURRENDER_TICKS} davon.
     */
    public void surrender(ServerLevel level, @Nullable ServerPlayer player) {
        this.setCaptive(SURRENDERED);
        this.surrenderTicks = SURRENDER_TICKS;
        this.forgetTarget();
        this.navigation.stop();
        this.setPersistenceRequired();
        if (this.isUsingItem()) {
            this.stopUsingItem();
        }
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        if (player != null) {
            this.yieldYaw = (float) (Mth.atan2(player.getZ() - this.getZ(), player.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90.0f;
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("bounty.kingdomsatwar.surrender", this.getDisplayName())
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
        } else {
            this.yieldYaw = this.getYRot();
        }
        this.face(this.yieldYaw);
        this.act("ergibt");
        level.playSound(null, this.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), this.getSoundSource(), 1.0f, 0.8f);
        this.onSurrender(level);
    }

    /** Was er sagt, wenn er sich ergibt (der Hauptmann ruft es laut). */
    protected void onSurrender(ServerLevel level) {}

    /** Er wird gefesselt und an die Kette von {@code player} gelegt. */
    public void bind(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        this.setCaptive(BOUND);
        this.surrenderTicks = 0;
        this.act("gebunden");
        this.setLeashedTo(player, true);
        level.playSound(null, this.blockPosition(), SoundEvents.CHAIN_PLACE, this.getSoundSource(), 1.0f, 1.0f);
        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("bounty.kingdomsatwar.bound", this.getDisplayName())
                .withStyle(net.minecraft.ChatFormatting.GOLD));
        this.onBound(level);
    }

    /** Gefesselt (der Hauptmann: seine Bande hat ihn verloren). */
    protected void onBound(ServerLevel level) {}

    /** Er kommt in den Kerker: auf seine Pritsche ({@code bunk}), die Kette ab, aufgeschrieben im Pult bei {@code ledger}. */
    public void imprison(ServerLevel level, BlockPos ledger) {
        this.setCaptive(JAILED);
        this.ledger = ledger.immutable();
        this.jailedAt = level.getGameTime();
        this.removeLeash();
        this.navigation.stop();
    }

    /** Er verlässt den Kerker (Lösegeld bezahlt, dem Richter übergeben): Rauch, und er ist fort. */
    public void leave(ServerLevel level) {
        this.stopRiding();
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        this.discard();
    }

    private void forgetTarget() {
        super.setTarget(null);
    }

    private void face(float yaw) {
        this.setYRot(yaw);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);
    }

    /** Gefangene greifen niemanden an. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(this.isCaptive() ? null : target);
    }

    /** Gefangene sind für Wachen, Golems und Ungeheuer kein Gegner. */
    @Override
    public boolean canBeSeenAsEnemy() {
        return !this.isCaptive() && super.canBeSeenAsEnemy();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !this.isCaptive() && super.removeWhenFarAway(distance);
    }

    /** An die Kette nur gefesselt. */
    @Override
    public boolean canBeLeashed() {
        return this.captive() == BOUND;
    }

    /** Die Kette hängt am Halseisen (nicht wie ein Strick vor dem Gesicht). */
    @Override
    public net.minecraft.world.phys.Vec3 getLeashOffset() {
        return new net.minecraft.world.phys.Vec3(0.0, this.getEyeHeight() * 0.88, this.getBbWidth() * 0.22);
    }

    /** Die Kette gehört zu den Fesseln: Reißt sie oder lässt man ihn los, bleibt nichts liegen. */
    @Override
    public void dropLeash() {
        if (this.isCaptive()) {
            this.removeLeash();
        } else {
            super.dropLeash();
        }
    }

    /** Einen Gefesselten nimmt man mit einem Klick wieder an die Kette (ohne Leine). */
    @Override
    public net.minecraft.world.InteractionResult interact(Player player, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.Vec3 location) {
        if (this.captive() == BOUND && this.isAlive() && !this.isLeashed() && !player.isSecondaryUseActive()) {
            if (this.level() instanceof ServerLevel level) {
                this.setLeashedTo(player, true);
                level.playSound(null, this.blockPosition(), SoundEvents.CHAIN_HIT, this.getSoundSource(), 0.8f, 1.2f);
            }
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        if (this.captive() == JAILED) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        return super.interact(player, hand, location);
    }

    /** Mit Fesseln: Wer sich ergeben hat, wird gebunden. */
    @Override
    protected net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.captive() == SURRENDERED && stack.is(io.github.sirschrolli.kingdomsatwar.registry.Jails.SHACKLES.get())) {
            if (this.level() instanceof ServerLevel level && player instanceof net.minecraft.server.level.ServerPlayer server) {
                stack.consume(1, player);
                this.bind(level, server);
            }
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        int captive = this.captive();
        if (captive == FREE) {
            return;
        }
        this.forgetTarget();
        if (!this.isLeashed()) {
            this.navigation.stop();
        }
        if (captive == JAILED && !this.isPassenger() && this.tickCount % 20 == 0) {
            io.github.sirschrolli.kingdomsatwar.bounty.Jail.reseat(level, this);
        }
        if (captive == SURRENDERED) {
            this.face(this.yieldYaw);
            if (--this.surrenderTicks <= 0) {
                // niemand hat ihn gefesselt: Er macht sich davon
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 12, 0.3, 0.6, 0.3,
                        0.02);
                this.discard();
            }
        }
    }


    /** Wer einen Gefangenen erschlägt, verliert Ansehen. */
    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        if (this.isCaptive() && !this.dead && source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
            io.github.sirschrolli.kingdomsatwar.economy.Reputation.add(player, -2);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("bounty.kingdomsatwar.slain_captive", this.getDisplayName())
                    .withStyle(net.minecraft.ChatFormatting.RED));
        }
        super.die(source);
    }

    /** Wer im Kerker stirbt, hinterlässt nichts. */
    @Override
    protected void dropAllDeathLoot(ServerLevel level, net.minecraft.world.damagesource.DamageSource source) {
        if (this.captive() != JAILED) {
            super.dropAllDeathLoot(level, source);
        }
    }

    @Override
    protected int getBaseExperienceReward(ServerLevel level) {
        return this.isCaptive() ? 0 : super.getBaseExperienceReward(level);
    }

    /** Wer gefangen ist, läuft nicht umher (an der Kette folgt er dem, der ihn führt). */
    private final class CaptiveGoal extends net.minecraft.world.entity.ai.goal.Goal {
        CaptiveGoal() {
            this.setFlags(java.util.EnumSet.of(net.minecraft.world.entity.ai.goal.Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return BanditEntity.this.isCaptive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return false;
        }
    }

    // =====================================================================================
    // Gesuchte Banden (seit 2.3.2)
    // =====================================================================================

    /** Zu welcher gesuchten Bande er gehört (0: zu keiner). */
    private int gang;

    public int gang() {
        return this.gang;
    }

    /** Er gehört zur Bande {@code gang} und bleibt in der Nähe ihres Lagers ({@code radius} Blöcke um {@code camp}). */
    public void joinGang(int gang, BlockPos camp, int radius) {
        this.gang = gang;
        this.setHomeTo(camp, radius);
        this.setPersistenceRequired();
        this.goalSelector.addGoal(5, new net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal(this, 1.0));
    }

    // =====================================================================================
    // Plünderer (seit 2.0, Teil 10): In der Nacht sammeln sie auf einem Schlachtfeld ein, was liegen blieb
    // =====================================================================================

    private @Nullable BlockPos plunders;
    /** Was er schon im Sack hat: Er lässt es fallen, wenn er stirbt. */
    private final java.util.List<ItemStack> sack = new java.util.ArrayList<>();

    /** Er sucht dieses Schlachtfeld ab. */
    public void plunder(BlockPos field) {
        if (this.plunders == null) {
            this.goalSelector.addGoal(5, new PlunderGoal());
        }
        this.plunders = field.immutable();
        this.setHomeTo(field, 34);
    }

    public @Nullable BlockPos plunders() {
        return this.plunders;
    }

    public java.util.List<ItemStack> sack() {
        return this.sack;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        this.sack.forEach(stack -> this.spawnAtLocation(level, stack));
        this.sack.clear();
        this.entityData.set(DATA_LOADED, false);
    }

    /** Von Fundstück zu Fundstück: hingehen, sich bücken, einsacken. */
    private final class PlunderGoal extends net.minecraft.world.entity.ai.goal.Goal {
        /** Ab hier durchwühlt er das Fundstück (bis 380). */
        private static final int RUMMAGE = 332;
        private @Nullable BlockPos goal;
        private int work;
        private int again;

        PlunderGoal() {
            this.setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (BanditEntity.this.plunders == null || BanditEntity.this.getTarget() != null || BanditEntity.this.isCaptive() || BanditEntity.this.sack.size() >= 6 || --this.again > 0) {
                return false;
            }
            this.again = 20;
            this.goal = io.github.sirschrolli.kingdomsatwar.war.feud.Battlefields.next((ServerLevel) BanditEntity.this.level(), BanditEntity.this.plunders, BanditEntity.this.blockPosition());
            return this.goal != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.goal != null && BanditEntity.this.getTarget() == null && this.work < 400
                    && BanditEntity.this.level().getBlockState(this.goal).is(io.github.sirschrolli.kingdomsatwar.registry.Warfields.BATTLE_RELIC.get());
        }

        @Override
        public void start() {
            this.work = 0;
        }

        @Override
        public void stop() {
            BanditEntity.this.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            BanditEntity bandit = BanditEntity.this;
            this.work++;
            bandit.getLookControl().setLookAt(this.goal.getX() + 0.5, this.goal.getY() + 0.2, this.goal.getZ() + 0.5);
            if (bandit.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(this.goal)) > 1.8 * 1.8) {
                if (this.work % 12 == 1) {
                    bandit.getNavigation().moveTo(this.goal.getX() + 0.5, this.goal.getY(), this.goal.getZ() + 0.5, 0.95);
                }
                return;
            }
            bandit.getNavigation().stop();
            if (this.work < RUMMAGE) {
                this.work = RUMMAGE;
                bandit.act("wuehlt");
            }
            if (this.work >= 380 && bandit.level() instanceof ServerLevel level) {
                net.minecraft.world.level.block.state.BlockState state = level.getBlockState(this.goal);
                bandit.sack.addAll(io.github.sirschrolli.kingdomsatwar.war.feud.BattleRelicBlock.loot(state, bandit.getRandom()));
                bandit.entityData.set(DATA_LOADED, !bandit.sack.isEmpty());
                level.destroyBlock(this.goal, false, bandit);
                bandit.playSound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.8f, 0.8f);
                this.goal = null;
            }
        }
    }

    // =====================================================================================
    // Ausrüstung und Kampf
    // =====================================================================================

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        if (this.archer) {
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        } else {
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(random.nextInt(3) == 0 ? Items.STONE_SWORD : Items.IRON_AXE));
        }
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        this.populateDefaultEquipmentSlots(this.random, difficulty);
        this.populateDefaultEquipmentEnchantments(level, this.random, difficulty);
        this.setVariant(this.random.nextInt(VARIANTS));
        return data;
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack bow = this.getItemInHand(ProjectileUtil.getWeaponHoldingHand(this, item -> item instanceof BowItem));
        ItemStack arrowStack = new ItemStack(Items.ARROW);
        AbstractArrow arrow = io.github.sirschrolli.kingdomsatwar.entity.combat.Quiver.arrow(this, arrowStack, power, bow);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        double dx = target.getX() - this.getX();
        double dy = target.getY(0.3333) - arrow.getY();
        double dz = target.getZ() - this.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        Projectile.spawnProjectileUsingShoot(arrow, level, arrowStack, dx, dy + distance * 0.2, dz, 1.6f,
                (float) (14 - level.getDifficulty().getId() * 4));
        this.playSound(SoundEvents.ARROW_SHOOT, 1.0f, 1.0f / (this.random.nextFloat() * 0.4f + 0.8f));
    }

    // =====================================================================================
    // Geräusche – raue Stimmen (bis 4.0.3 die der Plünderer, seit 4.0.4 eigene: tools/audio/folk_voices.py)
    // =====================================================================================

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.BANDIT_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return ModSounds.BANDIT_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.BANDIT_DEATH.get();
    }

    @Override
    public float getVoicePitch() {
        return 0.85f + (this.getVariant() * 0.07f) + (this.random.nextFloat() - 0.5f) * 0.1f;
    }

    /** Nachts, unter freiem Himmel, auf festem Boden. */
    public static boolean checkBanditSpawnRules(EntityType<? extends Monster> type, ServerLevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (reason != EntitySpawnReason.NATURAL || level.canSeeSky(pos));
    }
}
