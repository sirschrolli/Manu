package io.github.sirschrolli.kingdomsatwar.mirror;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Ein Spiegelbild (seit 3.2.2): Es trägt die Gestalt des Spielers, den es spiegelt – seine Haut, eine Abschrift seiner Rüstung,
 * seine Lebenskraft –, und es führt einen Gegenstand aus seinem Inventar (auch der nur eine Abschrift, er fällt nicht). Wie ein
 * Spiegelbild hält es ihn in der anderen Hand, und sein Name steht in Spiegelschrift. Mit einem Schwert, einer Axt, einem Werkzeug
 * oder irgendetwas anderem schlägt es zu, mit Bogen und Armbrust schießt es, den Dreizack wirft es.
 *
 * <p><b>Verwunden lässt es sich nur mit demselben Gegenstand, den es führt</b> (mit leeren Händen nur mit leeren Händen); alles
 * andere prallt klirrend am Glas ab, auch Feuer, Stürze und Tränke. Nur der Sturz ins Nichts nimmt es mit.
 */
public class MirrorImageEntity extends Monster implements RangedAttackMob, CrossbowAttackMob {
    private static final EntityDataAccessor<ResolvableProfile> DATA_PROFILE = SynchedEntityData.defineId(MirrorImageEntity.class,
            EntityDataSerializers.RESOLVABLE_PROFILE);
    private static final EntityDataAccessor<Boolean> DATA_CHARGING = SynchedEntityData.defineId(MirrorImageEntity.class,
            EntityDataSerializers.BOOLEAN);

    /** Der Saal, in dem es steht (−1: keiner – etwa aus dem Spawn-Ei). */
    private int hall = -1;
    /** Wessen Spiegelbild es ist. */
    private @Nullable UUID original;
    /** Wann zuletzt der Hinweis „nur mit …“ kam (damit er nicht bei jedem Schlag erscheint). */
    private int lastHint = -100;
    /**
     * Ein Schatten (seit 3.2.5, der Dungeonfluch „Gefallene Schatten“): aus einem gefallenen Spieler erhoben – mit seiner Gestalt und
     * seiner Waffe, aber verwundbar wie jedes Wesen, und sein Name steht nicht in Spiegelschrift.
     */
    private boolean shade;
    /**
     * Ein Verbündeter (seit 3.2.5, der Ring der Spiegelbilder aus den Dungeons): Er kämpft für den Spieler, den er spiegelt, statt gegen
     * ihn – gegen den, der ihn eben traf, und danach gegen die Monster ringsum –, bis er nach {@link #allyTicks} verblasst.
     */
    private boolean ally;
    private int allyTicks;

    private final MeleeAttackGoal melee = new MeleeAttackGoal(this, 1.15, true);
    private final RangedBowAttackGoal<MirrorImageEntity> bowGoal = new RangedBowAttackGoal<>(this, 1.0, 25, 16.0f);
    private final RangedCrossbowAttackGoal<MirrorImageEntity> crossbowGoal = new RangedCrossbowAttackGoal<>(this, 1.0, 16.0f);
    private final RangedAttackGoal tridentGoal = new RangedAttackGoal(this, 1.0, 40, 12.0f);

    public MirrorImageEntity(EntityType<? extends MirrorImageEntity> type, Level level) {
        super(type, level);
        this.xpReward = 12;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0f);
        }
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PROFILE, ResolvableProfile.Static.EMPTY);
        builder.define(DATA_CHARGING, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // =====================================================================================
    // Die Gestalt
    // =====================================================================================

    /** Die Gestalt (Haut) des Spielers, den es spiegelt. */
    public ResolvableProfile profile() {
        return this.entityData.get(DATA_PROFILE);
    }

    public int hall() {
        return this.hall;
    }

    public @Nullable UUID original() {
        return this.original;
    }

    /**
     * Macht dieses Wesen zum Spiegelbild eines Spielers: seine Gestalt, eine Abschrift seiner Rüstung und dieses einen Gegenstands,
     * seine Lebenskraft, die andere Hand, sein Name in Spiegelschrift.
     */
    public void mirror(Player player, ItemStack item, int hall) {
        this.entityData.set(DATA_PROFILE, ResolvableProfile.createResolved(player.getGameProfile()));
        this.original = player.getUUID();
        this.hall = hall;
        this.setItemSlot(EquipmentSlot.MAINHAND, item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1));
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            this.setItemSlot(slot, player.getItemBySlot(slot).copy());
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0f);
        }
        this.setLeftHanded(player.getMainArm() == HumanoidArm.RIGHT);
        double health = Math.max(20.0, player.getMaxHealth());
        var maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(health);
        }
        this.setHealth((float) health);
        this.setCustomName(Component.literal(mirrorWriting(player.getName().getString())));
        this.reassessWeaponGoal();
    }

    /** Macht das Spiegelbild zum Schatten eines gefallenen Spielers (verwundbar, „Schatten von …“). */
    public void makeShade(Player player) {
        this.shade = true;
        this.setCustomName(Component.translatable("entity.kingdomsatwar.mirror_image.shade", player.getName()));
    }

    public boolean isShade() {
        return this.shade;
    }

    /**
     * Macht das Spiegelbild zum Verbündeten seines Spielers: Es greift keine Spieler an, nur Monster (zuerst {@code foe}), und
     * verblasst nach {@code ticks}. Erfahrung bringt es keine.
     */
    public void makeAlly(int ticks, @Nullable LivingEntity foe) {
        this.ally = true;
        this.allyTicks = ticks;
        this.xpReward = 0;
        this.targetSelector.removeAllGoals(goal -> true);
        this.setTarget(foe);
    }

    public boolean isAlly() {
        return this.ally;
    }

    /** Ist es der Verbündete dieses Wesens (des Spielers, den es spiegelt)? */
    public boolean isAllyOf(Entity entity) {
        return this.ally && this.original != null && this.original.equals(entity.getUUID());
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (!this.ally) {
            return;
        }
        if (--this.allyTicks <= 0) {
            // es verblasst: ein Klirren, ein paar Splitter, fort
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), this.getX(), this.getY(0.5),
                    this.getZ(), 30, 0.3, 0.7, 0.3, 0.08);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.MIRROR_IMAGE_DEATH.get(), SoundSource.PLAYERS, 0.7f, 1.4f);
            this.discard();
            return;
        }
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || target instanceof Player || this.tickCount % 20 == 0 && target.distanceToSqr(this) > 24.0 * 24.0) {
            this.setTarget(this.foe(level));
        }
    }

    /** Wen der Verbündete als Nächstes angreift: wer seinen Spieler zuletzt traf, sonst das nächste Monster in seiner Nähe. */
    private @Nullable LivingEntity foe(ServerLevel level) {
        Player owner = this.original != null ? level.getPlayerByUUID(this.original) : null;
        if (owner != null) {
            LivingEntity attacker = owner.getLastHurtByMob();
            if (attacker != null && attacker.isAlive() && !(attacker instanceof Player) && attacker.distanceToSqr(this) < 20.0 * 20.0) {
                return attacker;
            }
        }
        Entity center = owner != null ? owner : this;
        LivingEntity best = null;
        double nearest = Double.MAX_VALUE;
        for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, center.getBoundingBox().inflate(16.0),
                m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive() && m != this
                        && !(m instanceof MirrorImageEntity image && image.ally))) {
            double d = mob.distanceToSqr(this);
            if (d < nearest) {
                nearest = d;
                best = mob;
            }
        }
        return best;
    }

    /** Ein Name in Spiegelschrift. */
    public static String mirrorWriting(String name) {
        return new StringBuilder(name).reverse().toString();
    }

    /** Je nach Gegenstand: schießen (Bogen, Armbrust), werfen (Dreizack) oder zuschlagen (alles andere). */
    public void reassessWeaponGoal() {
        // (während des Baus der Oberklasse gibt es die Ziele noch nicht)
        if (this.level() == null || this.level().isClientSide() || this.melee == null) {
            return;
        }
        this.goalSelector.removeGoal(this.melee);
        this.goalSelector.removeGoal(this.bowGoal);
        this.goalSelector.removeGoal(this.crossbowGoal);
        this.goalSelector.removeGoal(this.tridentGoal);
        ItemStack held = this.getMainHandItem();
        if (held.getItem() instanceof BowItem) {
            this.bowGoal.setMinAttackInterval(this.level().getDifficulty() == net.minecraft.world.Difficulty.HARD ? 20 : 30);
            this.goalSelector.addGoal(2, this.bowGoal);
        } else if (held.getItem() instanceof CrossbowItem) {
            this.goalSelector.addGoal(2, this.crossbowGoal);
        } else if (held.getItem() instanceof TridentItem) {
            this.goalSelector.addGoal(2, this.tridentGoal);
        } else {
            this.goalSelector.addGoal(2, this.melee);
        }
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        // aus dem Spawn-Ei (oder per Befehl): es spiegelt den Spieler, der ihm am nächsten steht, mit dessen bestem Gegenstand
        if (this.original == null && (reason == EntitySpawnReason.SPAWN_ITEM_USE || reason == EntitySpawnReason.COMMAND)) {
            Player nearest = level.getNearestPlayer(this, 24.0);
            if (nearest != null) {
                List<ItemStack> items = MirrorImages.pick(nearest, 1, java.util.Set.of(), false);
                this.mirror(nearest, items.isEmpty() ? ItemStack.EMPTY : items.getFirst(), -1);
            }
        }
        return data;
    }

    // =====================================================================================
    // Treffen und getroffen werden
    // =====================================================================================

    /** Trifft dieser Gegenstand das Spiegelbild? Nur derselbe, den es selbst führt – mit leeren Händen nur leere Hände. */
    public boolean matches(@Nullable ItemStack used) {
        ItemStack own = this.getMainHandItem();
        ItemStack with = used == null ? ItemStack.EMPTY : used;
        return own.isEmpty() ? with.isEmpty() : !with.isEmpty() && with.is(own.getItem());
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.ally) {
            // ein Verbündeter: Spieler gehen ihm nichts an, Monster und alles andere verwunden ihn wie jedes Wesen
            return !(source.getEntity() instanceof Player) && super.hurtServer(level, source, amount);
        }
        if (this.shade || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (!(source.getEntity() instanceof Player) || !this.matches(source.getWeaponItem())) {
            this.deflect(level, source);
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    /** Was nicht trifft, prallt klirrend ab – und wer es versucht, erfährt, womit es geht. */
    private void deflect(ServerLevel level, DamageSource source) {
        if (!(source.getEntity() instanceof Player)) {
            return;
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.MIRROR_IMAGE_HURT.get(), SoundSource.HOSTILE, 0.8f, 1.5f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), this.getX(), this.getY(0.6),
                this.getZ(), 8, 0.25, 0.4, 0.25, 0.05);
        if (source.getEntity() instanceof ServerPlayer player && this.tickCount - this.lastHint >= 30) {
            this.lastHint = this.tickCount;
            ItemStack own = this.getMainHandItem();
            Component with = own.isEmpty() ? Component.translatable("message.kingdomsatwar.mirror_image.bare_hands") : own.getHoverName();
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.mirror_image.immune", with).withColor(0xC9C2F2));
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            // es zerspringt
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), this.getX(), this.getY(0.5),
                    this.getZ(), 60, 0.35, 0.8, 0.35, 0.1);
            level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(0.5), this.getZ(), 16, 0.3, 0.7, 0.3, 0.05);
            // das Zerspringen selbst ist der Todeslaut (seit 4.0.4 ein eigener)
            MirrorWorlds.imageGone(level, this);
        }
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.MIRROR_IMAGE_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.MIRROR_IMAGE_DEATH.get();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    // =====================================================================================
    // Schießen und Werfen
    // =====================================================================================

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack held = this.getMainHandItem();
        if (held.getItem() instanceof CrossbowItem) {
            this.performCrossbowAttack(this, 1.6f);
            return;
        }
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        float spread = 14 - level.getDifficulty().getId() * 4;
        if (held.getItem() instanceof TridentItem) {
            ItemStack trident = held.copyWithCount(1);
            ThrownTrident thrown = new ThrownTrident(level, this, trident);
            thrown.pickup = AbstractArrow.Pickup.DISALLOWED;
            double dy = target.getY(0.3333) - thrown.getY();
            Projectile.spawnProjectileUsingShoot(thrown, level, trident, dx, dy + distance * 0.2, dz, 1.6f, spread);
            this.playSound(SoundEvents.DROWNED_SHOOT, 1.0f, 1.0f / (this.getRandom().nextFloat() * 0.4f + 0.8f));
            return;
        }
        ItemStack bow = held.getItem() instanceof BowItem ? held : new ItemStack(Items.BOW);
        ItemStack arrowStack = new ItemStack(Items.ARROW);
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, arrowStack, power, bow);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        double dy = target.getY(0.3333) - arrow.getY();
        Projectile.spawnProjectileUsingShoot(arrow, level, arrowStack, dx, dy + distance * 0.2, dz, 1.6f, spread);
        this.playSound(SoundEvents.ARROW_SHOOT, 1.0f, 1.0f / (this.getRandom().nextFloat() * 0.4f + 0.8f));
    }

    @Override
    public void setChargingCrossbow(boolean charging) {
        this.entityData.set(DATA_CHARGING, charging);
    }

    public boolean isChargingCrossbow() {
        return this.entityData.get(DATA_CHARGING);
    }

    @Override
    public void onCrossbowAttackPerformed() {
        this.noActionTime = 0;
    }

    @Override
    public boolean canUseNonMeleeWeapon(ItemStack stack) {
        return stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem || stack.getItem() instanceof TridentItem;
    }

    // =====================================================================================
    // Speichern
    // =====================================================================================

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Hall", this.hall);
        if (this.original != null) {
            output.store("Original", UUIDUtil.CODEC, this.original);
        }
        output.store("Profile", ResolvableProfile.CODEC, this.profile());
        if (this.shade) {
            output.putBoolean("Shade", true);
        }
        if (this.ally) {
            output.putInt("AllyTicks", this.allyTicks);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.hall = input.getIntOr("Hall", -1);
        this.original = input.read("Original", UUIDUtil.CODEC).orElse(null);
        this.shade = input.getBooleanOr("Shade", false);
        input.read("Profile", ResolvableProfile.CODEC).ifPresent(profile -> this.entityData.set(DATA_PROFILE, profile));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0f);
        }
        this.reassessWeaponGoal();
        int allyTicks = input.getIntOr("AllyTicks", -1);
        if (allyTicks >= 0) {
            this.makeAlly(allyTicks, null);
        }
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        super.setItemSlot(slot, stack);
        if (slot == EquipmentSlot.MAINHAND && !this.level().isClientSide()) {
            this.reassessWeaponGoal();
        }
    }
}
