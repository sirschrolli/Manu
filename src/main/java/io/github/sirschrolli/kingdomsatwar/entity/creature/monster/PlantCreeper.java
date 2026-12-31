package io.github.sirschrolli.kingdomsatwar.entity.creature.monster;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.ReplacesVanilla;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.Aftermath;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperAct;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperEffects;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperGoals;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperMotor;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.Detonation;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmAnimals;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Kriecher (statt Creeper). Seit 2.0 hat jede Gegend ihre eigene Art – der vertraute Creeper, aber mit Farben und Einzelheiten seiner Heimat, mit eigenen
 * Bewegungen, eigener Attacke und eigenem Verhalten: Der im Wald packt mit Wurzeln, der in der Wüste schießt Stacheln, der im Schnee stürmt, der in der Höhle
 * horcht … Alle können sich tarnen, alle halten viel mehr aus – und keiner sprengt mehr Löcher in die Welt: Wo einer zerplatzt, bleibt dafür etwas zurück
 * ({@link Aftermath}).
 */
public class PlantCreeper extends Creeper implements Monsters.Varied, ReplacesVanilla {
    private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(PlantCreeper.class, EntityDataSerializers.INT);
    /** Was er gerade tut: unten die Nummer ({@link CreeperAct}), darüber die Spielzeit, zu der es begann. */
    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(PlantCreeper.class, EntityDataSerializers.INT);
    private static final Identifier KIND_ARMOR = KingdomsAtWar.id("creeper_kind");
    private static final int TIME = 0xFFFFFF;
    /** So lange (Ticks) fliegen seine Teile, wenn er zerplatzt ist. */
    public static final int SCATTERS = 29;
    private static final EntityDimensions UPRIGHT = EntityDimensions.scalable(0.6f, 1.7f).withEyeHeight(1.45f);
    private static final EntityDimensions LOW = EntityDimensions.scalable(0.8f, 0.95f).withEyeHeight(0.8f);

    /**
     * Die Arten. Leben vor der Härte (die verdoppelt es), Tempo, Rüstung, Standfestigkeit; Schaden und Reichweite der Explosion (Schaden vor der Härte und der
     * Schwierigkeit, zusammen gut das Doppelte).
     */
    public enum Look implements FarmAnimals.Breed {
        WALD(44.0, 0.225, 4.0, 0.5, 15.0f, 4.6),
        WUESTE(38.0, 0.25, 2.0, 0.2, 14.0f, 4.8),
        SCHNEE(50.0, 0.25, 2.0, 0.7, 14.5f, 4.8),
        HOEHLE(36.0, 0.25, 0.0, 0.0, 13.5f, 4.6),
        DSCHUNGEL(36.0, 0.26, 0.0, 0.2, 13.5f, 4.6),
        SUMPF(46.0, 0.24, 0.0, 0.3, 14.5f, 5.2),
        KUESTE(42.0, 0.25, 8.0, 0.3, 14.0f, 4.6),
        BERG(60.0, 0.2, 12.0, 0.9, 16.5f, 4.6),
        TIEFE(46.0, 0.24, 8.0, 0.4, 15.0f, 4.8),
        GLUT(40.0, 0.28, 2.0, 0.2, 14.5f, 4.8),
        LEERE(36.0, 0.27, 4.0, 0.2, 14.0f, 5.0);

        public final double health;
        public final double speed;
        public final double armor;
        public final double steady;
        public final float damage;
        public final double reach;

        Look(double health, double speed, double armor, double steady, float damage, double reach) {
            this.health = health;
            this.speed = speed;
            this.armor = armor;
            this.steady = steady;
            this.damage = damage;
            this.reach = reach;
        }

        /** Woraus er gemacht ist – danach klingt er. */
        public SoundEvent call() {
            return ModSounds.CREEPER_CALLS.get(this.ordinal()).get();
        }

        public SoundEvent pain() {
            return ModSounds.CREEPER_HURTS.get(this.ordinal()).get();
        }
    }

    /** Nur auf dem Server. */
    private final @Nullable CreeperMotor motor;
    /** Beim ersten Tick schon getarnt? */
    private boolean lurks;
    private boolean gone;

    public PlantCreeper(EntityType<? extends PlantCreeper> type, Level level) {
        super(type, level);
        this.motor = level instanceof ServerLevel ? new CreeperMotor(this) : null;
        this.xpReward = 12;
        this.suit();
    }

    /** Die Grundwerte, bevor die Art feststeht. */
    public static AttributeSupplier.Builder attributes() {
        return Creeper.createAttributes().add(Attributes.MAX_HEALTH, Look.WALD.health).add(Attributes.MOVEMENT_SPEED, Look.WALD.speed).add(Attributes.ATTACK_DAMAGE, 4.0);
    }

    @Override
    protected void registerGoals() {
        CreeperGoals.register(this, this.goalSelector, this.targetSelector);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOK, 0);
        builder.define(DATA_ACT, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (DATA_ACT.equals(data)) {
            this.refreshDimensions();
        }
    }

    /** Der Antrieb (nur auf dem Server). */
    public CreeperMotor motor() {
        if (this.motor == null) {
            throw new IllegalStateException("nur auf dem Server");
        }
        return this.motor;
    }

    // =====================================================================================
    // Art
    // =====================================================================================

    public Look getLook() {
        return FarmAnimals.byId(Look.values(), this.entityData.get(DATA_LOOK));
    }

    public void setLook(Look look) {
        this.entityData.set(DATA_LOOK, look.ordinal());
        this.suit();
        if (this.level() instanceof ServerLevel) {
            Combat.reconsider(this);
        }
    }

    /** Leben, Tempo, Rüstung seiner Art – mit demselben Anteil an Leben wie vorher (auch für alle aus älteren Spielständen). */
    private void suit() {
        Look look = this.getLook();
        float share = this.getHealth() / Math.max(1.0f, this.getMaxHealth());
        base(this, Attributes.MAX_HEALTH, look.health);
        base(this, Attributes.MOVEMENT_SPEED, look.speed);
        AttributeInstance armor = this.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.addOrReplacePermanentModifier(new AttributeModifier(KIND_ARMOR, look.armor, AttributeModifier.Operation.ADD_VALUE));
        }
        base(this, Attributes.KNOCKBACK_RESISTANCE, look.steady);
        base(this, Attributes.WATER_MOVEMENT_EFFICIENCY, look == Look.KUESTE || look == Look.SUMPF ? 0.9 : 0.0);
        // im Wasser zu Hause, durch Feuer hindurch – je nach Art
        this.setPathfindingMalus(PathType.WATER, look == Look.KUESTE || look == Look.SUMPF ? 0.0f : 8.0f);
        this.setPathfindingMalus(PathType.FIRE, look == Look.GLUT ? 0.0f : 16.0f);
        this.setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, look == Look.GLUT ? 0.0f : 8.0f);
        this.setPathfindingMalus(PathType.POWDER_SNOW, look == Look.SCHNEE ? 0.0f : -1.0f);
        if (this.isAlive()) {
            this.setHealth(Math.max(1.0f, share * this.getMaxHealth()));
        }
    }

    private static void base(LivingEntity mob, Holder<Attribute> attribute, double value) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    /** So groß wie jeder Creeper; in der Tarnung (als Busch, Schneehaufen, Felsblock) nur noch halb so hoch. */
    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return this.act() == CreeperAct.HIDDEN ? LOW : UPRIGHT;
    }

    @Override
    public void chooseLook(ServerLevelAccessor level, BlockPos pos) {
        this.setLook(lookFor(level, pos));
    }

    /** Welche Art hier zu Hause ist. */
    public static Look lookFor(ServerLevelAccessor level, BlockPos pos) {
        Holder<Biome> biome = level.getBiome(pos);
        if (biome.is(BiomeTags.IS_NETHER)) {
            return Look.GLUT;
        }
        if (biome.is(BiomeTags.IS_END)) {
            return Look.LEERE;
        }
        boolean underground = Monsters.underground(level, pos);
        return underground && pos.getY() < 0 ? Look.TIEFE : lookFor(biome, underground);
    }

    /** Wo sie von selbst auftauchen: wie Creeper; die im Nether auch neben Lava, die im End nur auf den äußeren Inseln. */
    public static boolean mayAppear(EntityType<? extends PlantCreeper> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        Holder<Biome> biome = level.getBiome(pos);
        if (biome.is(BiomeTags.IS_NETHER)) {
            return Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random);
        }
        if (biome.is(BiomeTags.IS_END) && (double) pos.getX() * pos.getX() + (double) pos.getZ() * pos.getZ() < 800.0 * 800.0) {
            return false;
        }
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    /** Unter Tage Höhlenkriecher, sonst nach dem Biom. */
    public static Look lookFor(Holder<Biome> biome, boolean underground) {
        return biome.is(BiomeTags.IS_NETHER) ? Look.GLUT
                : biome.is(BiomeTags.IS_END) ? Look.LEERE
                : underground ? Look.HOEHLE
                : Monsters.snowy(biome) ? Look.SCHNEE
                : biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_OCEAN) ? Look.KUESTE
                : Monsters.dry(biome) ? Look.WUESTE
                : Monsters.jungle(biome) ? Look.DSCHUNGEL
                : Monsters.wet(biome) ? Look.SUMPF
                : biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_HILL) ? Look.BERG
                : Look.WALD;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        this.chooseLook(level, this.blockPosition());
        this.setHealth(this.getMaxHealth());
        if ((reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION) && this.random.nextFloat() < 0.55f) {
            this.lurks = true;
        }
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Look", this.getLook().id());
        if (this.lurks || this.motor != null && this.motor.hidden()) {
            output.putBoolean("Lurks", true);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        // (die Grundwerte aus dem Spielstand können noch die von vor 2.0 sein: setLook gibt ihm die seiner Art)
        this.setLook(FarmAnimals.byName(Look.values(), input.getStringOr("Look", "wald"), Look.WALD));
        this.lurks = input.getBooleanOr("Lurks", false);
    }

    @Override
    protected Component getTypeName() {
        return Monsters.typeName(this.getType(), this.getLook());
    }

    // =====================================================================================
    // Was er tut
    // =====================================================================================

    /** Sagt allen, die ihn sehen, welche Bewegung er jetzt macht. */
    public void announce(CreeperAct act) {
        this.entityData.set(DATA_ACT, act.ordinal() | ((int) this.level().getGameTime() & TIME) << 8 >>> 0);
    }

    public CreeperAct act() {
        return CreeperAct.byId(this.entityData.get(DATA_ACT) & 0xFF);
    }

    /** Wie lange (Ticks) die Bewegung schon läuft (für das Bild). */
    public float actTime(float partialTicks) {
        int start = this.entityData.get(DATA_ACT) >>> 8;
        int since = (int) this.level().getGameTime() - start & TIME;
        return (since > TIME - 200 ? 0 : since) + partialTicks;
    }

    /** Verbirgt er sich gerade? */
    public boolean lurking() {
        CreeperAct act = this.act();
        return act == CreeperAct.HIDDEN || act == CreeperAct.HIDE;
    }

    public boolean bursting() {
        return this.act() == CreeperAct.BURST;
    }

    @Override
    public void tick() {
        if (this.motor != null && this.isAlive() && !this.isNoAi()) {
            if (this.lurks) {
                this.lurks = false;
                if (this.getTarget() == null && !this.motor.busy()) {
                    this.motor.hide(true);
                }
            }
            this.motor.tick();
        }
        super.tick();
        if (this.level().isClientSide() && this.isAlive()) {
            CreeperEffects.tick(this);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.lurking() && this.motor != null) {
            this.setDeltaMovement(0.0, Math.min(0.0, this.getDeltaMovement().y), 0.0);
        }
    }

    /** Statt der Explosion von Minecraft (siehe CreeperMixin): kein Block nimmt Schaden, dafür trifft es härter und lässt etwas zurück. */
    public void burst() {
        if (!(this.level() instanceof ServerLevel level) || this.gone) {
            return;
        }
        this.gone = true;
        Look look = this.getLook();
        Detonation.of(level, this, this.position().add(0.0, this.getBbHeight() * 0.5, 0.0), look.reach * (this.isPowered() ? 1.4 : 1.0), look.damage * (this.isPowered() ? 1.5f : 1.0f))
                .knock(1.0).go();
        CreeperEffects.burst(level, this);
        Aftermath.leave(level, this, look, this.position(), this.isPowered() ? 1.35f : 1.0f);
        this.dead = true;
        this.setHealth(0.0f);
        this.setSwellDir(-1);
        this.motor().play(CreeperAct.BURST);
        this.triggerOnDeathMobEffects(level, RemovalReason.KILLED);
    }

    /** Zum Schwarzpulver manchmal etwas von dem, woraus er bestand. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (!recentlyHit || this.random.nextFloat() >= 0.55f) {
            return;
        }
        boolean seldom = this.random.nextInt(5) == 0;
        ItemStack gift = switch (this.getLook()) {
            case WALD -> seldom ? new ItemStack(Items.OAK_SAPLING) : new ItemStack(Items.STICK, 1 + this.random.nextInt(3));
            case WUESTE -> new ItemStack(Items.CACTUS, 1 + this.random.nextInt(2));
            case SCHNEE -> seldom ? new ItemStack(Items.PACKED_ICE) : new ItemStack(Items.SNOWBALL, 2 + this.random.nextInt(4));
            case HOEHLE -> new ItemStack(seldom ? Items.GLOW_LICHEN : Items.BROWN_MUSHROOM, 1 + this.random.nextInt(2));
            case DSCHUNGEL -> seldom ? new ItemStack(Items.COCOA_BEANS, 2) : new ItemStack(Items.VINE, 1 + this.random.nextInt(2));
            case SUMPF -> new ItemStack(Items.SLIME_BALL, 1 + this.random.nextInt(2));
            case KUESTE -> seldom ? new ItemStack(Items.PRISMARINE_SHARD, 1 + this.random.nextInt(2)) : new ItemStack(Items.KELP, 1 + this.random.nextInt(3));
            case BERG -> seldom ? new ItemStack(Items.RAW_IRON) : new ItemStack(Items.FLINT, 1 + this.random.nextInt(2));
            case TIEFE -> new ItemStack(Items.AMETHYST_SHARD, 1 + this.random.nextInt(3));
            case GLUT -> seldom ? new ItemStack(Items.BLAZE_POWDER) : new ItemStack(Items.MAGMA_CREAM);
            case LEERE -> new ItemStack(seldom ? Items.ENDER_PEARL : Items.CHORUS_FRUIT);
        };
        this.spawnAtLocation(level, gift);
    }

    /** Er kippt nicht um wie bei Minecraft: Er fällt, wie es seine Art tut, und bleibt einen Augenblick liegen – oder seine Teile fliegen. */
    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.level() instanceof ServerLevel level && !this.isRemoved() && this.deathTime >= (this.bursting() ? SCATTERS : 38)) {
            if (!this.bursting()) {
                level.broadcastEntityEvent(this, net.minecraft.world.entity.EntityEvent.POOF);
            }
            this.remove(RemovalReason.KILLED);
        }
    }

    @Override
    public boolean isPushable() {
        return super.isPushable() && !this.lurking() && !this.bursting();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        Look look = this.getLook();
        // Kristall und Fels: Pfeile prallen oft ab
        if ((look == Look.TIEFE || look == Look.BERG && this.act() == CreeperAct.RUSH) && source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypeTags.BYPASSES_ARMOR)
                && this.random.nextFloat() < (look == Look.BERG ? 1.0f : 0.5f)) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), look.pain(), this.getSoundSource(), 1.0f, 1.6f);
            CreeperEffects.glance(level, this);
            return false;
        }
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && this.motor != null && this.isAlive()) {
            if (this.motor.hidden()) {
                this.motor.rise(source.getEntity() instanceof LivingEntity living ? living : null);
            }
            // Stacheln: Wer ihn aus der Nähe schlägt, sticht sich
            if (look == Look.WUESTE && source.getDirectEntity() instanceof LivingEntity attacker && source.isDirect() && attacker.distanceTo(this) < 4.0f && this.random.nextFloat() < 0.4f) {
                attacker.hurtServer(level, this.damageSources().thorns(this), 1.0f);
            }
        }
        return hurt;
    }

    /** Creeper von Minecraft tun damit nichts; unsere rennen, rollen und rammen wirklich. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hurt = target.hurtServer(level, this.damageSources().mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE));
        if (hurt) {
            this.setLastHurtMob(target);
        }
        return hurt;
    }

    @Override
    public boolean fireImmune() {
        return super.fireImmune() || this.getLook() == Look.GLUT;
    }

    @Override
    public boolean canBreatheUnderwater() {
        Look look = this.getLook();
        return look == Look.KUESTE || look == Look.SUMPF || super.canBreatheUnderwater();
    }

    @Override
    public boolean causeFallDamage(double distance, float factor, DamageSource source) {
        // (er fällt weich genug; bei Minecraft zündet ein Sturz die Lunte an)
        return this.getLook() != Look.LEERE && super.causeFallDamage(distance, factor, source);
    }

    // =====================================================================================
    // Stimme
    // =====================================================================================

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.lurking() ? null : this.getLook().call();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 170;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.getLook().pain();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.CREEPER_DEATHS.get(this.getLook().ordinal()).get();
    }
}
