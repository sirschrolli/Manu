package io.github.sirschrolli.kingdomsatwar.knight;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Stechpuppe (seit 2.5.2): ein Pfosten auf gekreuzten Füßen, oben ein drehbarer Querbalken – an einem Ende ein Schild, am
 * anderen ein Sandsack. Wer den Schild im Galopp mit eingelegter Lanze trifft, bringt den Balken zum Kreisen: je mehr Wucht, desto
 * schneller, und desto besser die Wertung (Treffer ab {@value #HIT}, guter Stoß ab {@value #GOOD}, Meisterstoß ab {@value #MASTER}).
 * Wer zu langsam ist oder nur zuschlägt, dem kommt der Balken langsam herum – und nach einer knappen Sekunde holt ihn der Sandsack
 * ein (aus dem Sattel, wer reitet). Danach dreht sich der Balken in seine Ruhelage zurück, den Schild wieder vorn.
 *
 * <p>Schleichend geschlagen fällt die Puppe um und lässt sich wieder aufheben.
 */
public class QuintainEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_IMPULSE = SynchedEntityData.defineId(QuintainEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_STRIKES = SynchedEntityData.defineId(QuintainEntity.class, EntityDataSerializers.INT);

    /** Ab dieser Wucht (dem Schaden des Stoßes) ein Treffer, ab {@value #GOOD} ein guter Stoß, ab {@value #MASTER} ein Meisterstoß. */
    public static final float HIT = 8.0f;
    public static final float GOOD = 13.0f;
    public static final float MASTER = 18.0f;
    /** So schnell kreist der Balken nach einem Stoß ohne Wucht (Grad je Tick) – nach {@value #SANDBAG_TICKS} Ticks ist der Sandsack da. */
    static final float SLOW_SPIN = 22.0f;
    public static final int SANDBAG_TICKS = 14;
    /** So nah (Blöcke vom Pfosten) muss man dann noch sein, damit der Sandsack trifft. */
    public static final double SANDBAG_REACH = 3.0;
    /** So weit sitzen Schild und Sandsack vom Pfosten (Blöcke). */
    public static final double ARM = 0.55;
    /** Wie der Balken ausläuft (je Tick) – bis er langsamer ist als {@value #HOME_SPEED} Grad je Tick ... */
    private static final float DAMPING = 0.93f;
    private static final float HOME_SPEED = 3.0f;
    /** ... dann dreht ihn das Gegengewicht ohne Überschwingen in die Ruhelage zurück (Feder und Dämpfung je Tick). */
    private static final float HOME_SPRING = 0.02f;
    private static final float HOME_DAMPING = 0.28f;

    /** Die Wertung eines Stoßes. */
    public enum Rating {
        WEAK(ChatFormatting.RED), HIT(ChatFormatting.WHITE), GOOD(ChatFormatting.GOLD), MASTER(ChatFormatting.GOLD);

        private final ChatFormatting color;

        Rating(ChatFormatting color) {
            this.color = color;
        }

        public String key() {
            return "quintain.kingdomsatwar." + this.name().toLowerCase(Locale.ROOT);
        }
    }

    /** Winkel des Balkens (Grad; 0 = Ruhelage, Schild vorn) und wie schnell er sich dreht (Grad je Tick). */
    private float spin;
    private float spinO;
    private float spinSpeed;
    private boolean homing = true;
    private int strikesSeen;
    private boolean synced;
    private int sinceStrike = 100;
    /** Wer zu langsam war: den holt der Sandsack ein (in {@link #sandbagIn} Ticks). */
    private @Nullable UUID sandbagFor;
    private int sandbagIn;

    public QuintainEntity(EntityType<? extends QuintainEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_IMPULSE, 0.0f);
        builder.define(DATA_STRIKES, 0);
    }

    /** Die Wertung zu dieser Wucht. */
    public static Rating rate(float force) {
        if (force >= MASTER) {
            return Rating.MASTER;
        }
        if (force >= GOOD) {
            return Rating.GOOD;
        }
        return force >= HIT ? Rating.HIT : Rating.WEAK;
    }

    // =====================================================================================
    // Ablauf
    // =====================================================================================

    @Override
    public void tick() {
        super.tick();
        // fallen, wenn der Boden weg ist (nur der Server bewegt sie; der Client bekommt die Stelle geschickt)
        if (!this.level().isClientSide() && (!this.onGround() || this.getDeltaMovement().lengthSqr() > 1.0E-6)) {
            this.applyGravity();
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.5, 0.98, 0.5));
        }
        // ein neuer Stoß (auf dem Client: so, wie ihn der Server geschickt hat) – frisch auf dem Client geladen zählt der alte nicht
        int strikes = this.entityData.get(DATA_STRIKES);
        if (!this.synced && this.level().isClientSide()) {
            this.synced = true;
            this.strikesSeen = strikes;
        }
        if (strikes != this.strikesSeen) {
            this.strikesSeen = strikes;
            this.spinSpeed += this.entityData.get(DATA_IMPULSE);
            this.homing = false;
            this.sinceStrike = 0;
        }
        this.sinceStrike++;
        this.turn();
        if (this.level() instanceof ServerLevel level) {
            this.sandbag(level);
        }
    }

    /**
     * Der Balken kreist und läuft aus; ist er langsam genug, dreht ihn das Gegengewicht auf dem kürzesten Weg in die Ruhelage zurück
     * (auf Server und Client gleich; nach einem kräftigen Stoß gut fünf Sekunden).
     */
    private void turn() {
        this.spinO = this.spin;
        if (!this.homing && Math.abs(this.spinSpeed) < HOME_SPEED) {
            this.homing = true;
        }
        if (this.homing) {
            this.spinSpeed += -Mth.wrapDegrees(this.spin) * HOME_SPRING - this.spinSpeed * HOME_DAMPING;
        } else {
            this.spinSpeed *= DAMPING;
        }
        this.spin += this.spinSpeed;
        if (this.homing && Math.abs(this.spinSpeed) < 0.03f && Math.abs(Mth.wrapDegrees(this.spin)) < 0.3f) {
            this.spinSpeed = 0.0f;
            this.spin = 0.0f;
            this.spinO = 0.0f;
            return;
        }
        float off = this.spin - Mth.wrapDegrees(this.spin);
        if (Math.abs(off) >= 3600.0f) {
            this.spin -= off;
            this.spinO -= off;
        }
    }

    /** Wer zu langsam war und noch in der Nähe steht, den trifft jetzt der Sandsack. */
    private void sandbag(ServerLevel level) {
        if (this.sandbagFor == null || --this.sandbagIn > 0) {
            return;
        }
        Entity target = level.getEntity(this.sandbagFor);
        this.sandbagFor = null;
        if (target instanceof LivingEntity victim && victim.isAlive() && !victim.isSpectator()
                && victim.distanceToSqr(this.getX(), victim.getY(), this.getZ()) < SANDBAG_REACH * SANDBAG_REACH
                && Math.abs(victim.getY() - this.getY()) < 3.0) {
            this.smack(level, victim);
        }
    }

    /** Der Sandsack trifft: aus dem Sattel und ein Stück weg vom Pfosten (ein halbes Herz). */
    void smack(ServerLevel level, LivingEntity victim) {
        Vec3 away = new Vec3(victim.getX() - this.getX(), 0.0, victim.getZ() - this.getZ());
        away = away.lengthSqr() < 1.0E-4 ? this.shieldOffset(this.spin).normalize() : away.normalize();
        if (victim.isPassenger()) {
            victim.stopRiding();
        }
        DamageSource bag = this.damageSources().thorns(this);
        victim.hurtServer(level, bag, 1.0f);
        victim.knockback(0.8, -away.x, -away.z, bag, 1.0f);
        victim.needsSync = true;
        level.playSound(null, victim.getX(), victim.getY() + 1.0, victim.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.NEUTRAL, 1.0f, 0.6f);
        level.playSound(null, victim.getX(), victim.getY() + 1.0, victim.getZ(), SoundEvents.WOOL_FALL, SoundSource.NEUTRAL, 1.0f, 0.7f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()),
                victim.getX(), victim.getY() + 1.3, victim.getZ(), 14, 0.25, 0.25, 0.25, 0.05);
        if (victim instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("quintain.kingdomsatwar.sandbag").withStyle(ChatFormatting.RED));
        }
    }

    // =====================================================================================
    // Treffer
    // =====================================================================================

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved()) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            this.discard();
            return true;
        }
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            this.knockDown(level, true);
            return true;
        }
        Entity attacker = source.getEntity();
        if (attacker == null) {
            return false;
        }
        if (attacker instanceof Player player && source.getDirectEntity() == player && player.isShiftKeyDown() && !player.isPassenger()) {
            this.knockDown(level, !player.getAbilities().instabuild);
            return true;
        }
        boolean charge = source.getDirectEntity() == attacker && attacker instanceof LivingEntity living && living.isUsingItem()
                && living.getUseItem().has(DataComponents.KINETIC_WEAPON);
        this.strike(level, attacker, charge ? rate(amount) : Rating.WEAK, amount);
        return true;
    }

    /** Ein Stoß gegen den Schild: der Balken kreist (in Blickrichtung des Angreifers), die Wertung erscheint über der Schnellleiste. */
    void strike(ServerLevel level, Entity attacker, Rating rating, float force) {
        Vec3 look = attacker.getLookAngle();
        Vec3 shield = this.shieldOffset(this.spin);
        float side = (float) (shield.x * look.z - shield.z * look.x);
        float speed = rating == Rating.WEAK ? SLOW_SPIN : Mth.clamp(force * 2.0f, 18.0f, 48.0f);
        this.entityData.set(DATA_IMPULSE, side >= 0.0f ? speed : -speed);
        this.entityData.set(DATA_STRIKES, this.entityData.get(DATA_STRIKES) + 1);
        Vec3 at = this.position().add(shield).add(0.0, 2.1, 0.0);
        float pitch = rating == Rating.WEAK ? 0.8f : 0.9f + 0.05f * rating.ordinal();
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK, SoundSource.NEUTRAL, 1.0f, pitch);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.NEUTRAL, rating == Rating.WEAK ? 0.3f : 0.55f, 1.2f);
        if (rating == Rating.MASTER) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0f, 1.0f);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 16, 0.3, 0.3, 0.3, 0.25);
        }
        if (rating.ordinal() >= Rating.GOOD.ordinal()) {
            MountedCombat.splinter(level, at);
        }
        if (rating == Rating.WEAK) {
            this.sandbagFor = attacker.getUUID();
            this.sandbagIn = SANDBAG_TICKS;
        }
        if (attacker instanceof ServerPlayer player) {
            MutableComponent text = rating == Rating.WEAK ? Component.translatable(rating.key())
                    : Component.translatable(rating.key(), Math.round(force));
            text.withStyle(rating.color);
            if (rating == Rating.MASTER) {
                text.withStyle(ChatFormatting.BOLD);
            }
            player.sendOverlayMessage(text);
            if (rating == Rating.MASTER) {
                Achievements.grant(player, "kingdoms/master_thrust");
            }
        }
    }

    /** Umgeworfen: als Gegenstand (außer im Kreativmodus) und ein paar Späne. */
    private void knockDown(ServerLevel level, boolean drop) {
        if (drop) {
            this.spawnAtLocation(level, new ItemStack(Knights.QUINTAIN.get()));
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ARMOR_STAND_BREAK, SoundSource.NEUTRAL, 1.0f, 0.8f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()),
                this.getX(), this.getY(0.5), this.getZ(), 24, 0.3, 0.8, 0.3, 0.05);
        this.discard();
    }

    /** Wo der Schild sitzt (waagrecht vom Pfosten aus) bei diesem Winkel des Balkens: in Ruhe rechts der Puppe (vom Reiter aus links). */
    public Vec3 shieldOffset(float spin) {
        float a = (this.getYRot() + 90.0f + spin) * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(a) * ARM, 0.0, Mth.cos(a) * ARM);
    }

    // =====================================================================================
    // Für die Anzeige
    // =====================================================================================

    public float spin(float partialTicks) {
        return Mth.lerp(partialTicks, this.spinO, this.spin);
    }

    /** Wie schnell der Balken gerade kreist (Grad je Tick): danach fliegt der Sandsack nach außen. */
    public float spinSpeed() {
        return this.spinSpeed;
    }

    /** Ticks seit dem letzten Stoß (der Pfosten zittert nach). */
    public float sinceStrike(float partialTicks) {
        return this.sinceStrike + partialTicks;
    }

    // =====================================================================================
    // Eigenschaften
    // =====================================================================================

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public void push(double x, double y, double z) {
        // fest verankert: Stöße und Rückstoß bewegen sie nicht
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return new ItemStack(Knights.QUINTAIN.get());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
