package io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Basilisk (seit 3.4.0): der König der Schlangen – eine schwere Echse mit Knochenkrone, die in alten Brunnen und tiefen
 * Tropfsteinhöhlen haust. Er beißt hart, doch gefährlicher ist sein Blick: Alle sieben bis elf Sekunden richtet er sich auf, spreizt
 * zischend die Hautkragen ({@link #REARING}, eine Sekunde Warnung) und starrt drei Sekunden lang ({@link #STARING}). Wen er dabei vor
 * sich sieht – Spieler und wen er gerade jagt –, in den kriecht der Stein ({@link StoneGaze}); wer ihm dabei in die Augen sieht,
 * versteinert doppelt so schnell.
 *
 * <p>Wer ihm aber den erhobenen Schild entgegenhält, wirft den Blick zurück: Hat er sich eine Sekunde lang selbst angesehen, wird er
 * zu Stein ({@link #STONE}, gut fünf Sekunden) – reglos, und seine steinerne Haut ist spröde (ein Drittel mehr Schaden). Danach
 * springt der Stein auf, und er ist wieder er selbst. Jeder zurückgeworfene Blick nagt am Schild – nur der Spiegelschild der
 * Rüstkammer hält ihm stand und wirft ihn doppelt so schnell zurück.
 */
public class Basilisk extends Monster {
    public static final byte EVENT_BITE = 123;
    /** Die Phasen seines Blicks. */
    public static final int CALM = 0;
    public static final int REARING = 1;
    public static final int STARING = 2;
    public static final int STONE = 3;
    public static final int REAR_TICKS = 20;
    public static final int STARE_TICKS = 60;
    public static final int STONE_TICKS = 110;
    /** So lange muss ein Schild den Blick zurückwerfen, bis er sich selbst versteinert. */
    public static final int MIRROR_TICKS = 20;
    /** So weit reicht sein Blick. */
    public static final double RANGE = 18.0;
    /** Steinern ist er spröde. */
    public static final float BRITTLE = 1.33f;
    /** Die Farben des Blicks und des Spiegelbilds (für die Spuren in der Luft). */
    public static final int GAZE_COLOR = 0xD6F55A;
    public static final int MIRROR_COLOR = 0xEAF6FF;
    private static final BlockParticleOption DUST = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());
    private static final DustParticleOptions GAZE = new DustParticleOptions(GAZE_COLOR, 0.9f);
    private static final DustParticleOptions MIRROR = new DustParticleOptions(MIRROR_COLOR, 0.9f);
    private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(Basilisk.class, EntityDataSerializers.BYTE);

    public final AnimationState biteAnimation = new AnimationState();
    private int phaseTicks;
    private int cooldown = 60;
    private int mirrored;
    private @Nullable UUID mirrorHolder;
    /** Nur im Client: wie weit er aufgerichtet ist und die Kragen gespreizt hat (0..1), und der Augenblick, als er zu Stein wurde. */
    private float spread;
    private float spreadO;
    private int stoneAge = -1;

    public Basilisk(EntityType<? extends Basilisk> type, Level level) {
        super(type, level);
        this.xpReward = 30;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 70.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) CALM);
    }

    public int phase() {
        return this.entityData.get(DATA_PHASE);
    }

    private void setPhase(int phase, int ticks) {
        this.entityData.set(DATA_PHASE, (byte) phase);
        this.phaseTicks = ticks;
    }

    /** Ist er gerade zu Stein? */
    public boolean isStone() {
        return this.phase() == STONE;
    }

    /** Im Client: wie weit er aufgerichtet ist (0..1). */
    public float spread(float partialTicks) {
        return Mth.lerp(partialTicks, this.spreadO, this.spread);
    }

    /** Im Client: der Augenblick, in dem er zu Stein wurde (seine Haltung bleibt dann stehen), sonst −1. */
    public int stoneAge() {
        return this.stoneAge;
    }

    /** Während er sich aufrichtet, starrt oder Stein ist, steht er still (seine Gedanken ruhen). */
    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.phase() != CALM;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            int phase = this.phase();
            if (phase == STONE) {
                if (this.stoneAge < 0) {
                    this.stoneAge = this.tickCount;
                }
                this.spreadO = this.spread;
                return;
            }
            this.stoneAge = -1;
            this.spreadO = this.spread;
            boolean up = phase == REARING || phase == STARING;
            this.spread = Mth.approach(this.spread, up ? 1.0f : 0.0f, up ? 1.25f / REAR_TICKS : 0.08f);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) {
            return;
        }
        int phase = this.phase();
        if (phase == STONE) {
            if (--this.phaseTicks <= 0) {
                this.crumble(level);
            } else if (this.tickCount % 8 == 0) {
                level.sendParticles(ParticleTypes.WHITE_ASH, this.getX(), this.getY(0.6), this.getZ(), 3, 0.6, 0.3, 0.6, 0.0);
            }
            return;
        }
        LivingEntity target = this.getTarget();
        if (phase == REARING || phase == STARING) {
            this.getNavigation().stop();
            if (target != null && target.isAlive()) {
                this.face(target);
            }
            if (phase == STARING) {
                this.stare(level);
                if (this.isStone()) {
                    return;
                }
            }
            if (--this.phaseTicks <= 0) {
                if (phase == REARING) {
                    this.setPhase(STARING, STARE_TICKS);
                    this.playSound(ModSounds.BASILISK_GAZE.get(), 1.6f, 1.0f);
                } else {
                    this.setPhase(CALM, 0);
                    this.cooldown = 140 + this.random.nextInt(80);
                }
            }
            return;
        }
        if (this.cooldown > 0) {
            this.cooldown--;
        } else if (target != null && target.isAlive() && this.distanceToSqr(target) < RANGE * RANGE && this.hasLineOfSight(target)
                && this.random.nextInt(6) == 0) {
            this.rear();
        }
    }

    /** Er richtet sich auf: eine Sekunde Warnung (Zischen, gespreizte Kragen), dann der Blick. */
    public void rear() {
        this.setPhase(REARING, REAR_TICKS);
        this.mirrored = 0;
        this.mirrorHolder = null;
        this.getNavigation().stop();
        this.playSound(ModSounds.BASILISK_REAR.get(), 1.6f, 0.95f + this.random.nextFloat() * 0.1f);
    }

    /** Dreht Leib und Kopf langsam zu {@code target} hin (die Gedanken ruhen ja, solange er starrt). */
    private void face(LivingEntity target) {
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        double dy = target.getEyeY() - this.getEyeY();
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
        float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
        float body = Mth.approachDegrees(this.getYRot(), yaw, 7.0f);
        this.setYRot(body);
        this.yBodyRot = body;
        this.setYHeadRot(Mth.approachDegrees(this.getYHeadRot(), yaw, 14.0f));
        this.setXRot(Mth.approach(this.getXRot(), Mth.clamp(pitch, -35.0f, 35.0f), 5.0f));
    }

    /** Wo seine Augen sind (vorn am Kopf; aufgerichtet höher). */
    public Vec3 eyes() {
        Vec3 forward = Vec3.directionFromRotation(0.0f, this.yBodyRot);
        return this.position().add(forward.x * 1.2, this.phase() == CALM ? 1.0 : 1.3, forward.z * 1.2);
    }

    /** Ein Tick seines Blicks: auf jeden vor ihm, den er sieht. */
    private void stare(ServerLevel level) {
        Vec3 eyes = this.eyes();
        Vec3 look = this.getViewVector(1.0f);
        LivingEntity target = this.getTarget();
        AABB area = this.getBoundingBox().inflate(RANGE);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, area,
                e -> e != this && e.isAlive() && (e instanceof Player || e == target) && !StoneGaze.immune(e))) {
            Vec3 to = victim.getEyePosition().subtract(eyes);
            if (to.lengthSqr() > RANGE * RANGE || to.normalize().dot(look) < 0.45 || !this.hasLineOfSight(victim)) {
                continue;
            }
            if (victim instanceof Player player && this.mirrors(player)) {
                this.reflect(level, player, eyes);
                if (this.isStone()) {
                    return;
                }
                continue;
            }
            StoneGaze.gaze(level, victim, victim instanceof Player player && this.looksInto(player) ? 2 : 1);
            // Spur und Schimmer sehen nur die anderen (dem Opfer stünden sie groß vor den Augen – es spürt den Blick ohnehin);
            // sie enden gut einen Block vor ihm
            Entity blind = victim instanceof Player ? victim : null;
            Vec3 chest = victim.position().add(0.0, victim.getBbHeight() * 0.6, 0.0);
            Vec3 end = this.shortOf(eyes, chest, 1.3);
            show(level, blind, new TrailParticleOption(end, GAZE_COLOR, 12), eyes, 2, 0.1, 0.06, 0.1);
            this.beam(level, blind, eyes, chest, GAZE, 0.3, 1.6);
        }
    }

    /** Teilchen für alle Spieler in der Nähe außer {@code blind}. */
    private static void show(ServerLevel level, @Nullable Entity blind, net.minecraft.core.particles.ParticleOptions particle, Vec3 at,
            int count, double dx, double dy, double dz) {
        for (ServerPlayer player : level.players()) {
            if (player != blind) {
                level.sendParticles(player, particle, false, false, at.x, at.y, at.z, count, dx, dy, dz, 0.0);
            }
        }
    }

    /** Der Punkt {@code gap} Blöcke vor {@code to} auf dem Weg von {@code from} (oder {@code to}, wenn der Weg kürzer ist). */
    private Vec3 shortOf(Vec3 from, Vec3 to, double gap) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        return len > gap + 0.5 ? from.add(d.scale((len - gap) / len)) : to;
    }

    /**
     * Ein Schimmer längs des Blicks: zwei Stäubchen an zufälligen Stellen zwischen {@code from} und {@code to}, nicht näher als
     * {@code startGap} am Anfang und {@code endGap} am Ende.
     */
    private void beam(ServerLevel level, @Nullable Entity blind, Vec3 from, Vec3 to, DustParticleOptions dust, double startGap,
            double endGap) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        double lo = startGap / Math.max(len, 1.0E-3);
        double hi = 1.0 - endGap / Math.max(len, 1.0E-3);
        if (hi <= lo) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            show(level, blind, dust, from.add(d.scale(lo + this.random.nextDouble() * (hi - lo))), 1, 0.03, 0.03, 0.03);
        }
    }

    /** Hält {@code player} ihm den erhobenen Schild entgegen? */
    public boolean mirrors(Player player) {
        if (!player.isBlocking()) {
            return false;
        }
        Vec3 toMe = this.eyes().subtract(player.getEyePosition()).normalize();
        return player.getViewVector(1.0f).dot(toMe) > 0.7;
    }

    /** Sieht {@code player} ihm in die Augen? */
    public boolean looksInto(Player player) {
        Vec3 toEyes = this.eyes().subtract(player.getEyePosition()).normalize();
        return player.getViewVector(1.0f).dot(toEyes) > 0.93;
    }

    /**
     * Der Schild wirft den Blick zurück: hat er sich lange genug selbst angesehen, wird er zu Stein. Der Spiegelschild der Rüstkammer
     * wirft ihn doppelt so klar zurück (und nutzt sich dabei nicht ab).
     */
    private void reflect(ServerLevel level, Player player, Vec3 eyes) {
        boolean mirror = player.getUseItem().is(io.github.sirschrolli.kingdomsatwar.registry.Armory.MIRROR_SHIELD.get());
        int before = this.mirrored;
        this.mirrored += mirror ? 2 : 1;
        this.mirrorHolder = player.getUUID();
        Vec3 shield = player.getEyePosition().add(player.getViewVector(1.0f).scale(0.7)).add(0.0, -0.35, 0.0);
        // die anderen sehen den Blick zum Schild und zurück; der Schildträger selbst nur, wie es ihm auf dem Kopf glitzert
        Vec3 near = this.shortOf(eyes, shield, 1.4);
        show(level, player, new TrailParticleOption(near, GAZE_COLOR, 9), eyes, 2, 0.08, 0.05, 0.08);
        show(level, player, new TrailParticleOption(eyes, MIRROR_COLOR, 9), near, 2, 0.1, 0.1, 0.1);
        this.beam(level, player, eyes, shield, GAZE, 0.3, 1.5);
        this.beam(level, player, shield, eyes, MIRROR, 1.5, 0.3);
        if (player instanceof ServerPlayer holder && this.tickCount % 2 == 0) {
            // ein Stück vor seinem Gesicht, zum Schild hin (sonst verschwänden sie in seinem Kopf)
            Vec3 glint = eyes.add(player.getEyePosition().subtract(eyes).normalize().scale(0.3)).add(0.0, 0.3, 0.0);
            level.sendParticles(holder, ParticleTypes.WAX_OFF, false, false, glint.x, glint.y, glint.z, 1, 0.3, 0.25, 0.3, 0.0);
        }
        if (before == 0 || before / 10 != this.mirrored / 10) {
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.SHIELD_BLOCK, player.getSoundSource(), 0.7f, 1.4f);
            if (!mirror && !player.getUseItem().isEmpty()) {
                player.getUseItem().hurtAndBreak(1, player, player.getUsedItemHand());
            }
        }
        if (this.mirrored >= MIRROR_TICKS) {
            this.petrify(level);
        }
    }

    /** Sein eigener Blick trifft ihn: er wird zu Stein. */
    public void petrify(ServerLevel level) {
        this.setPhase(STONE, STONE_TICKS);
        this.getNavigation().stop();
        this.setDeltaMovement(0.0, Math.min(0.0, this.getDeltaMovement().y), 0.0);
        this.playSound(ModSounds.STONE_PETRIFY.get(), 1.6f, 0.8f);
        level.sendParticles(DUST, this.getX(), this.getY(0.5), this.getZ(), 50, 0.9, 0.5, 0.9, 0.1);
        if (this.mirrorHolder != null && level.getPlayerByUUID(this.mirrorHolder) instanceof ServerPlayer player) {
            Achievements.grant(player, "adventure/basilisk_mirror");
        }
    }

    /** Der Stein springt auf. */
    private void crumble(ServerLevel level) {
        this.setPhase(CALM, 0);
        this.cooldown = 100 + this.random.nextInt(60);
        this.playSound(ModSounds.STONE_CRUMBLE.get(), 1.5f, 0.9f);
        level.sendParticles(DUST, this.getX(), this.getY(0.5), this.getZ(), 60, 1.0, 0.5, 1.0, 0.15);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isStone()) {
            amount *= BRITTLE;
            level.sendParticles(DUST, this.getX(), this.getY(0.6), this.getZ(), 12, 0.5, 0.3, 0.5, 0.05);
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        level.broadcastEntityEvent(this, EVENT_BITE);
        this.playSound(ModSounds.BASILISK_BITE.get(), 1.0f, this.getVoicePitch());
        return super.doHurtTarget(level, target);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_BITE) {
            this.biteAnimation.start(this.tickCount);
        } else {
            super.handleEntityEvent(id);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Stone", this.isStone());
        output.putInt("StoneTicks", this.isStone() ? this.phaseTicks : 0);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        if (input.getBooleanOr("Stone", false)) {
            this.setPhase(STONE, Math.max(1, input.getIntOr("StoneTicks", STONE_TICKS)));
        }
    }

    /** In Tropfsteinhöhlen tief unter der Erde, im Dunkeln, selten und nie zwei nahe beieinander. */
    public static boolean checkBasiliskSpawnRules(EntityType<? extends Monster> type, ServerLevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) {
            return false;
        }
        if (EntitySpawnReason.isSpawner(reason)) {
            return true;
        }
        return pos.getY() < 40 && random.nextInt(4) == 0 && !level.canSeeSky(pos)
                && level.getEntitiesOfClass(Basilisk.class, new AABB(pos).inflate(64.0)).isEmpty();
    }

    // ------------------------------------------------------------------ Geräusche

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.phase() == CALM ? ModSounds.BASILISK_AMBIENT.get() : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 220;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.isStone() ? SoundEvents.STONE_HIT : ModSounds.BASILISK_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.BASILISK_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.BASILISK_STEP.get(), 0.4f, 1.0f);
    }

    @Override
    public float getVoicePitch() {
        return 0.85f + (this.random.nextFloat() - 0.5f) * 0.1f;
    }
}
