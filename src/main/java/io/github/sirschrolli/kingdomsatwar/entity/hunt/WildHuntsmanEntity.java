package io.github.sirschrolli.kingdomsatwar.entity.hunt;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBossCore;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniSpecial;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Foes;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.sky.WildHunt;
import io.github.sirschrolli.kingdomsatwar.story.Moments;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Wilde Jäger (3.5.2): der Herr der Wilden Jagd, ein Geisterreiter mit einem Hirschgeweih über der Kapuze, einem Jagdspieß mit
 * leuchtendem Blatt und dem Horn. In Sturmnächten reitet er mit seinen Reitern und seiner Meute über den Himmel ({@link WildHunt}).
 * <ul>
 *     <li><b>Der Vorbeiritt:</b> Die Jagd zieht hoch über das Land. Wer unter freiem Himmel steht und sich nicht duckt, den wittert
 *     sie – das Horn ruft, und die Jagd beginnt. Wer sich duckt oder unter einem Dach ist, über den zieht sie hinweg.</li>
 *     <li><b>Die Jagd:</b> Er umkreist sein Wild hoch zu Ross, seine Reiter stürzen herab, die Hunde beißen. Seine Künste:
 *     <b>Sturmritt</b> (ein Lichtstrahl zeigt die Bahn, dann stürzt er hindurch), <b>Blitzspieß</b> (Warnkreise, dann schlagen Blitze
 *     ein), <b>Jagdhorn</b> (zwei Hunde mehr, die Jagd wird schneller) und in Rage das <b>Mitreißen</b> (er packt sein Wild, reißt es
 *     in die Höhe und lässt es fallen – wer ihn dabei trifft, kommt los).</li>
 *     <li><b>Das Ende:</b> Zehn Sekunden unter einem Dach, und die Jagd verliert die Spur; mit dem Morgen oder dem Ende des Sturms
 *     zieht sie davon. Fällt der Jäger, zerstiebt die ganze Jagd.</li>
 * </ul>
 * Ein Mini-Boss (eigene Bossleiste, Rage), aber nicht in {@code c:bosses}. Aus dem Ei gerufen, schwebt er an seinem Platz, bis man
 * ihm nahe kommt.
 */
public class WildHuntsmanEntity extends SpectralRider implements MiniBoss {
    public static final float MAX_HEALTH = 220.0f;
    public static final float CHARGE_DAMAGE = 11.0f;
    public static final int CHARGE_WINDUP = 16;
    public static final int CHARGE_DIVE = 18;
    public static final float BOLT_DAMAGE = 9.0f;
    public static final int BOLT_WINDUP = 26;
    public static final double BOLT_RADIUS = 2.4;
    public static final float SNATCH_DAMAGE = 4.0f;
    public static final int SNATCH_CATCH = 18;
    public static final int SNATCH_DROP = 46;
    /** So lange (Ticks) darf sein Wild unter einem Dach sein, dann verliert die Jagd die Spur. */
    public static final int COVER_LIMIT = 200;
    /** So nah (waagerecht) muss man der vorbeiziehenden Jagd sein, damit sie einen wittert. */
    public static final double NOTICE_RANGE = 26.0;
    public static final double RIDE_SPEED = 0.8;
    /** Sturmlicht – die Farbe seiner Warnkreise und Blitze. */
    public static final int COLOR = 0xA8E8FF;
    public static final int PHASE_IDLE = 0, PHASE_RIDE = 1, PHASE_HUNT = 2, PHASE_LEAVE = 3;
    private static final EntityDataAccessor<Boolean> DATA_AWAKE = SynchedEntityData.defineId(WildHuntsmanEntity.class,
            EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(WildHuntsmanEntity.class,
            EntityDataSerializers.BOOLEAN);

    private final MiniBossCore core;
    private int phase = PHASE_IDLE;
    private boolean storm;
    private Vec3 pathFrom = Vec3.ZERO;
    private Vec3 pathTo = Vec3.ZERO;
    private @Nullable UUID quarry;
    private int cover;
    private int melee;
    private final List<UUID> followers = new ArrayList<>();
    private final Set<UUID> passedOver = new HashSet<>();
    private final Set<UUID> witnessed = new HashSet<>();
    private @Nullable UUID held;

    public WildHuntsmanEntity(EntityType<? extends WildHuntsmanEntity> type, Level level) {
        super(type, level);
        this.xpReward = 120;
        this.core = new MiniBossCore(this, BossEvent.BossBarColor.BLUE)
                .special(new Charge())
                .special(new Bolt())
                .special(new Horn())
                .special(new Snatch());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.ARMOR_TOUGHNESS, 1.0)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }

    @Override
    public MiniBossCore miniBoss() {
        return this.core;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_AWAKE, false);
        builder.define(DATA_ENRAGED, false);
    }

    @Override
    public boolean isAwake() {
        return this.entityData.get(DATA_AWAKE);
    }

    @Override
    public void setAwake(boolean awake) {
        this.entityData.set(DATA_AWAKE, awake);
    }

    @Override
    public boolean isEnraged() {
        return this.entityData.get(DATA_ENRAGED);
    }

    @Override
    public void setEnraged(boolean enraged) {
        this.entityData.set(DATA_ENRAGED, enraged);
    }

    // =====================================================================================
    // Die Jagd
    // =====================================================================================

    /** Die Jagd zieht von {@code from} nach {@code to} über den Himmel ({@code storm}: mit dem Sturm gekommen, mit ihm fort). */
    public void ride(Vec3 from, Vec3 to, boolean storm) {
        this.pathFrom = from;
        this.pathTo = to;
        this.storm = storm;
        this.phase = PHASE_RIDE;
        Spectral.faceTowards(this, to, 360.0f);
    }

    public int phase() {
        return this.phase;
    }

    /** Kam er mit dem Sturm (und zieht mit ihm davon)? */
    public boolean stormBound() {
        return this.storm;
    }

    /** Sein Wild (wen die Jagd gerade hetzt), oder null. */
    public @Nullable LivingEntity quarry(ServerLevel level) {
        return this.quarry != null && level.getEntity(this.quarry) instanceof LivingEntity e && e.isAlive() ? e : null;
    }

    public void addFollower(Entity follower) {
        this.followers.add(follower.getUUID());
    }

    public List<UUID> followers() {
        return this.followers;
    }

    /** Wie viele Hunde der Meute noch laufen. */
    public int hounds(ServerLevel level) {
        int n = 0;
        for (UUID id : this.followers) {
            if (level.getEntity(id) instanceof GhostHoundEntity h && h.isAlive()) {
                n++;
            }
        }
        return n;
    }

    /** Wo ein Gefolgsmann im Zug reitet: die Reiter hinter ihm, die Hunde vorn, etwas tiefer. */
    public Vec3 formation(int slot, boolean hound) {
        Vec3 fwd = Vec3.directionFromRotation(0.0f, this.getYRot());
        Vec3 side = new Vec3(-fwd.z, 0.0, fwd.x);
        int row = slot / 2;
        double lr = slot % 2 == 0 ? 1.0 : -1.0;
        if (hound) {
            return this.position().add(fwd.scale(5.0 + row * 2.2)).add(side.scale(lr * (1.6 + row * 0.6))).add(0.0, -1.6 + row * 0.3, 0.0);
        }
        return this.position().add(fwd.scale(-(4.5 + row * 4.0))).add(side.scale(lr * (3.0 + row))).add(0.0, 0.6 + row * 0.8, 0.0);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.fromDisk) {
            this.fromDisk = false;
            if (this.storm || this.phase != PHASE_IDLE) {
                this.leave(level, null);           // die Jagd von damals ist vorbei
            }
        }
        if (this.tickLeaving(level)) {
            return;
        }
        if (this.melee > 0) {
            this.melee--;
        }
        if (this.storm && this.phase != PHASE_LEAVE && !WildHunt.stormNight(level)) {
            this.leave(level, WildHunt.isNight(level) ? "calm" : "dawn");
            return;
        }
        this.core.tick(level);
        switch (this.phase) {
            case PHASE_RIDE -> this.tickRide(level);
            case PHASE_HUNT -> this.tickHunt(level);
            default -> this.tickIdle(level);
        }
        if (this.phase != PHASE_LEAVE && this.tickCount % 5 == 0) {
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(this) < 48.0 * 48.0 && this.witnessed.add(player.getUUID())) {
                    Achievements.grant(player, "adventure/wild_hunt");
                }
            }
        }
    }

    /** Aus dem Ei: er schwebt an seinem Platz und wartet. */
    private void tickIdle(ServerLevel level) {
        BlockPos home = this.core.home();
        if (this.isAwake() && this.getTarget() != null) {
            this.quarry = this.getTarget().getUUID();
            this.phase = PHASE_HUNT;
            return;
        }
        Vec3 at = home == null ? this.position() : Vec3.atCenterOf(home).add(0.0, Mth.sin(this.tickCount * 0.05f) * 0.4, 0.0);
        Spectral.steer(this, at, 0.2, 0.1);
    }

    /** Der Vorbeiritt: hoch über das Land; wer offen dasteht und sich nicht duckt, den wittert die Jagd. */
    private void tickRide(ServerLevel level) {
        Vec3 dir = this.pathTo.subtract(this.pathFrom).multiply(1.0, 0.0, 1.0).normalize();
        Vec3 ahead = this.position().add(dir.scale(4.0));
        double alt = Math.max(this.pathFrom.y, Spectral.ground(level, ahead.x, ahead.z) + 12.0);
        Spectral.steer(this, new Vec3(ahead.x, alt, ahead.z), RIDE_SPEED, 0.25);
        Spectral.faceMotion(this);
        if (this.position().subtract(this.pathTo).dot(dir) > 0.0) {
            // vorüber – wer in der Nähe war und unbemerkt blieb, hat die Jagd überstanden
            for (UUID id : this.passedOver) {
                if (level.getEntity(id) instanceof ServerPlayer player) {
                    Achievements.grant(player, "adventure/lie_low");
                    player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.wild_hunt.passed").withStyle(ChatFormatting.GRAY));
                }
            }
            this.leave(level, null);
            return;
        }
        if (this.tickCount % 4 != 0) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (!MiniBossCore.fighter(player)) {
                continue;
            }
            double dx = player.getX() - this.getX();
            double dz = player.getZ() - this.getZ();
            if (dx * dx + dz * dz > NOTICE_RANGE * NOTICE_RANGE || Math.abs(player.getY() - this.getY()) > 40.0) {
                continue;
            }
            if (Spectral.underSky(player) && !Spectral.lyingLow(player)) {
                this.notice(level, player);
                return;
            }
            this.passedOver.add(player.getUUID());
        }
    }

    /** Die Jagd wittert jemanden: das Horn ruft, und sie wendet sich gegen ihn. */
    public void notice(ServerLevel level, LivingEntity prey) {
        this.quarry = prey.getUUID();
        this.phase = PHASE_HUNT;
        this.cover = 0;
        this.core.setHome(prey.blockPosition());
        this.passedOver.remove(prey.getUUID());
        if (prey instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.wild_hunt.noticed").withStyle(ChatFormatting.AQUA,
                    ChatFormatting.BOLD));
            Moments.once(player, "wild_hunt");
        }
        if (!this.isAwake()) {
            this.core.wake(level, prey);
        }
        this.setTarget(prey);
    }

    /** Die Jagd: er umkreist sein Wild hoch zu Ross; die Künste macht der Kern. */
    private void tickHunt(ServerLevel level) {
        LivingEntity prey = this.quarry(level);
        if (prey == null || !SpectralRider.prey(prey) || prey.distanceToSqr(this) > 80.0 * 80.0) {
            this.leave(level, null);
            return;
        }
        this.core.setHome(prey.blockPosition());
        this.setTarget(prey);
        if (Spectral.underSky(prey)) {
            this.cover = Math.max(0, this.cover - 2);
        } else if (++this.cover > COVER_LIMIT) {
            this.leave(level, "lost");
            return;
        }
        if (this.core.current() != null) {
            return;
        }
        float angle = this.tickCount * 0.04f + this.getId() * 1.3f;
        Vec3 ring = prey.position().add(Mth.cos(angle) * 9.0, 6.5, Mth.sin(angle) * 9.0);
        Spectral.steer(this, Spectral.above(level, ring, 5.0), 0.5, 0.18);
        Spectral.faceMotion(this);
        if (this.melee <= 0 && this.distanceTo(prey) < 3.4 && Spectral.underSky(prey)) {
            this.strike(level, prey, (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE));
            this.melee = 30;
        }
    }

    /**
     * Die Jagd zieht davon: aufsteigen, verblassen, die Bossleiste verschwindet ({@code why}: die Meldung dazu – „lost“, „dawn“,
     * „calm“ – oder null).
     */
    public void leave(ServerLevel level, @Nullable String why) {
        if (this.phase == PHASE_LEAVE) {
            return;
        }
        this.phase = PHASE_LEAVE;
        this.release(false);
        this.core.gone(level);
        this.setAwake(false);
        if (why != null) {
            Component message = Component.translatable("message.kingdomsatwar.wild_hunt." + why).withStyle(ChatFormatting.GRAY);
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(this) < 64.0 * 64.0) {
                    player.sendOverlayMessage(message);
                }
            }
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.WILD_HUNT_HORN.get(), SoundSource.HOSTILE, 2.0f, 0.8f);
        this.beginLeaving();
    }

    /** Zieht die Jagd davon (oder ist sie schon fort)? Dann folgen ihr die Reiter und die Meute. */
    public boolean isLeavingHunt() {
        return this.phase == PHASE_LEAVE || this.isLeaving() || !this.isAlive();
    }

    // =====================================================================================
    // Mini-Boss
    // =====================================================================================

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.WILD_HUNT_HORN.get(), SoundSource.HOSTILE, 4.0f, 1.0f);
        level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY(0.8), this.getZ(), 20, 0.8, 0.6, 0.8, 0.03);
        if (cause != null && this.phase != PHASE_HUNT) {
            this.quarry = cause.getUUID();
            this.phase = PHASE_HUNT;
            this.core.setHome(cause.blockPosition());
        }
    }

    @Override
    public void onEnrage(ServerLevel level) {
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.WILD_HUNT_HORN.get(), SoundSource.HOSTILE, 4.0f, 0.8f);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY(0.8), this.getZ(), 24, 0.8, 0.6, 0.8, 0.05);
    }

    /** Niemand mehr da: die Jagd zieht weiter (aus dem Ei gerufen: er schwebt wieder an seinem Platz). */
    @Override
    public void onSleep(ServerLevel level) {
        this.release(false);
        this.setRiderPose(POSE_NONE);
        if (this.storm || this.phase == PHASE_RIDE) {
            this.leave(level, null);
        } else {
            this.phase = PHASE_IDLE;
            this.quarry = null;
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        // wer in seinem Griff zuschlägt, kommt los
        if (hurt && this.held != null && source.getEntity() != null && this.held.equals(source.getEntity().getUUID())) {
            this.release(false);
            this.core.interrupt(level);
        }
        if (hurt && !this.isAwake() && source.getEntity() instanceof LivingEntity attacker && SpectralRider.prey(attacker)
                && this.phase == PHASE_RIDE) {
            this.notice(level, attacker);
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        this.release(false);
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            this.core.gone(level);
            this.phase = PHASE_LEAVE;
            Component message = Component.translatable("message.kingdomsatwar.wild_hunt.fallen").withStyle(ChatFormatting.AQUA);
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(this) < 64.0 * 64.0) {
                    player.sendOverlayMessage(message);
                }
            }
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 3.0f, 0.8f);
            level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY(0.5), this.getZ(), 40, 1.0, 1.0, 1.0, 0.06);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.level() instanceof ServerLevel level) {
            this.release(false);
            this.core.gone(level);
        }
        super.remove(reason);
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr) {
        return this.storm;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.core.seenBy(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.core.unseenBy(player);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        this.core.save(output);
        output.putBoolean("Storm", this.storm);
        output.putInt("Phase", this.phase);
        output.store("Followers", UUIDUtil.CODEC.listOf(), List.copyOf(this.followers));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.core.load(input);
        this.storm = input.getBooleanOr("Storm", false);
        this.phase = input.getIntOr("Phase", PHASE_IDLE);
        this.followers.clear();
        input.read("Followers", UUIDUtil.CODEC.listOf()).ifPresent(this.followers::addAll);
    }

    // =====================================================================================
    // Der Griff (Mitreißen)
    // =====================================================================================

    /** Wen er gerade gepackt hat (nur auf dem Server). */
    public @Nullable LivingEntity heldVictim() {
        return this.held != null && this.level() instanceof ServerLevel level && level.getEntity(this.held) instanceof LivingEntity e && e.isAlive()
                ? e : null;
    }

    /** Wo er hält, wen er gepackt hat: unter dem Ross, an seiner Seite. */
    Vec3 holdPoint(LivingEntity victim) {
        Vec3 fwd = Vec3.directionFromRotation(0.0f, this.getYRot());
        return this.position().add(fwd.scale(0.3)).add(new Vec3(-fwd.z, 0.0, fwd.x).scale(0.6)).add(0.0, -victim.getBbHeight() - 0.05, 0.0);
    }

    /** Lässt los, wen er hält ({@code fling}: mit Schwung fort, sonst einfach fallen lassen). */
    void release(boolean fling) {
        LivingEntity victim = this.heldVictim();
        this.held = null;
        if (victim == null) {
            return;
        }
        Vec3 fwd = Vec3.directionFromRotation(0.0f, this.getYRot());
        victim.setDeltaMovement(fling ? fwd.scale(0.6).add(0.0, 0.1, 0.0) : new Vec3(0.0, -0.1, 0.0));
        victim.fallDistance = 0.0f;
        victim.needsSync = true;
    }

    // =====================================================================================
    // Künste
    // =====================================================================================

    /** Sturmritt: ein Lichtstrahl zeigt die Bahn, dann stürzt er hindurch – wer im Weg ist, wird umgerissen. */
    final class Charge extends MiniSpecial {
        private Vec3 aim = Vec3.ZERO;
        private Vec3 dir = Vec3.ZERO;
        private final Set<UUID> hit = new HashSet<>();

        Charge() {
            super("charge", CHARGE_WINDUP + CHARGE_DIVE + 10, 5);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance > 5.0 && distance < 30.0 && Spectral.underSky(target) && WildHuntsmanEntity.this.hasLineOfSight(target);
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            WildHuntsmanEntity rider = WildHuntsmanEntity.this;
            rider.setRiderPose(POSE_CHARGE);
            this.aim = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            Vec3 from = rider.position().add(0.0, 1.2, 0.0);
            Vec3 dir = this.aim.subtract(from).normalize();
            SpellFxEntity.create(level, SpellFxEntity.Kind.BEAM, from, null, COLOR, CHARGE_WINDUP, 0.32f).end(this.aim.add(dir.scale(6.0))).spawn();
            this.hit.clear();
            level.playSound(null, rider.getX(), rider.getY(), rider.getZ(), SoundEvents.HORSE_ANGRY, SoundSource.HOSTILE, 2.0f, 0.55f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            WildHuntsmanEntity rider = WildHuntsmanEntity.this;
            if (t < CHARGE_WINDUP) {
                // er bäumt sich auf und zielt
                rider.setDeltaMovement(rider.getDeltaMovement().scale(0.7).add(0.0, 0.015, 0.0));
                Spectral.faceTowards(rider, this.aim, 30.0f);
                return;
            }
            if (t == CHARGE_WINDUP) {
                this.dir = this.aim.subtract(rider.position().add(0.0, 1.2, 0.0)).normalize();
                level.playSound(null, rider.getX(), rider.getY(), rider.getZ(), ModSounds.WILD_HUNT_CHARGE.get(), SoundSource.HOSTILE, 2.5f, 1.0f);
            }
            if (t < CHARGE_WINDUP + CHARGE_DIVE) {
                rider.setDeltaMovement(this.dir.scale(1.25));
                Spectral.faceMotion(rider);
                rider.sweep(level, this.hit, 1.4, CHARGE_DAMAGE, 1.2);
            } else {
                // wieder hinauf
                rider.setDeltaMovement(rider.getDeltaMovement().lerp(this.dir.multiply(0.5, 0.0, 0.5).add(0.0, 0.35, 0.0), 0.25));
                Spectral.faceMotion(rider);
            }
        }

        @Override
        public void stop(ServerLevel level) {
            WildHuntsmanEntity.this.setRiderPose(POSE_NONE);
        }

        @Override
        public boolean roots() {
            return false;
        }

        @Override
        public int recharge(RandomSource random) {
            return 80 + random.nextInt(40);
        }
    }

    /** Blitzspieß: er reckt den Spieß gen Himmel, Warnkreise erscheinen – dann schlagen Blitze ein. */
    final class Bolt extends MiniSpecial {
        private final List<Vec3> spots = new ArrayList<>();

        Bolt() {
            super("bolt", BOLT_WINDUP + 10, 5);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance > 3.0 && distance < 32.0 && Spectral.underSky(target);
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            WildHuntsmanEntity rider = WildHuntsmanEntity.this;
            rider.setRiderPose(POSE_THROW);
            this.spots.clear();
            this.spots.add(groundAt(level, target.position()));
            if (rider.isEnraged()) {
                RandomSource random = rider.getRandom();
                for (int i = 0; i < 2; i++) {
                    double a = random.nextDouble() * Math.PI * 2.0;
                    double r = 3.0 + random.nextDouble() * 2.5;
                    this.spots.add(groundAt(level, target.position().add(Math.cos(a) * r, 0.0, Math.sin(a) * r)));
                }
            }
            for (Vec3 at : this.spots) {
                SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, at.add(0.0, 0.03, 0.0), null, COLOR, BOLT_WINDUP, (float) BOLT_RADIUS).spawn();
            }
            level.playSound(null, rider.getX(), rider.getY(), rider.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 0.6f, 1.4f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            WildHuntsmanEntity rider = WildHuntsmanEntity.this;
            rider.setDeltaMovement(rider.getDeltaMovement().scale(0.75));
            Spectral.faceTowards(rider, target.position(), 20.0f);
            if (t != BOLT_WINDUP) {
                return;
            }
            Vec3 tip = rider.position().add(0.0, rider.getBbHeight() + 0.6, 0.0);
            for (Vec3 at : this.spots) {
                LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
                if (bolt != null) {
                    bolt.snapTo(at);
                    bolt.setVisualOnly(true);
                    level.addFreshEntity(bolt);
                }
                SpellFxEntity.create(level, SpellFxEntity.Kind.ARC, tip, null, COLOR, 8, 0.22f).end(at.add(0.0, 0.5, 0.0)).spawn();
                for (LivingEntity victim : rider.core.foesAround(at, BOLT_RADIUS, 1.0, 3.0)) {
                    if (rider.core.hurt(level, victim, BOLT_DAMAGE)) {
                        victim.igniteForSeconds(3.0f);
                    }
                }
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.3, at.z, 30, 1.0, 0.4, 1.0, 0.2);
            }
        }

        @Override
        public void stop(ServerLevel level) {
            WildHuntsmanEntity.this.setRiderPose(POSE_NONE);
        }

        @Override
        public int recharge(RandomSource random) {
            return 70 + random.nextInt(40);
        }
    }

    /** Wo ein Blitz einschlägt: auf dem Boden unter (oder knapp über) dieser Stelle. */
    static Vec3 groundAt(ServerLevel level, Vec3 at) {
        BlockPos base = BlockPos.containing(at);
        for (int dy = 2; dy >= -6; dy--) {
            BlockPos p = base.above(dy);
            if (!level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()) {
                return new Vec3(at.x, p.getY() + 1.0, at.z);
            }
        }
        return at;
    }

    /** Jagdhorn: er setzt das Horn an – zwei Hunde mehr stoßen zur Meute, und die ganze Jagd wird schneller. */
    final class Horn extends MiniSpecial {
        Horn() {
            super("horn", 34, 3);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            WildHuntsmanEntity rider = WildHuntsmanEntity.this;
            return rider.level() instanceof ServerLevel level && rider.hounds(level) < (rider.isEnraged() ? 5 : 3);
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            WildHuntsmanEntity.this.setRiderPose(POSE_HORN);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            WildHuntsmanEntity rider = WildHuntsmanEntity.this;
            rider.setDeltaMovement(rider.getDeltaMovement().scale(0.7));
            Spectral.faceTowards(rider, target.position(), 15.0f);
            if (t != 8) {
                return;
            }
            level.playSound(null, rider.getX(), rider.getY(), rider.getZ(), ModSounds.WILD_HUNT_HORN.get(), SoundSource.HOSTILE, 4.0f, 1.05f);
            int slot = rider.followers.size();
            for (int i = 0; i < 2; i++) {
                GhostHoundEntity hound = Foes.GHOST_HOUND.get().create(level, EntitySpawnReason.MOB_SUMMONED);
                if (hound == null) {
                    continue;
                }
                double a = rider.getRandom().nextDouble() * Math.PI * 2.0;
                Vec3 at = target.position().add(Math.cos(a) * 9.0, 5.0, Math.sin(a) * 9.0);
                hound.snapTo(at.x, at.y, at.z, rider.getYRot(), 0.0f);
                hound.follow(rider, slot++);
                level.addFreshEntity(hound);
                rider.addFollower(hound);
                level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.5, at.z, 10, 0.4, 0.4, 0.4, 0.03);
            }
            for (UUID id : rider.followers) {
                if (level.getEntity(id) instanceof LivingEntity f && f.isAlive()) {
                    f.addEffect(new MobEffectInstance(MobEffects.SPEED, 120, 0));
                }
            }
        }

        @Override
        public void stop(ServerLevel level) {
            WildHuntsmanEntity.this.setRiderPose(POSE_NONE);
        }

        @Override
        public int recharge(RandomSource random) {
            return 220 + random.nextInt(60);
        }
    }

    /** Mitreißen (nur in Rage): er stürzt herab, packt sein Wild, reißt es in die Höhe und lässt es fallen. */
    final class Snatch extends MiniSpecial {
        private boolean missed;

        Snatch() {
            super("snatch", SNATCH_DROP + 8, 4);
        }

        @Override
        public boolean enragedOnly() {
            return true;
        }

        @Override
        public int duration() {
            return this.missed ? SNATCH_CATCH + 10 : super.duration();
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < 24.0 && Spectral.underSky(target) && !target.isPassenger() && target.getBbHeight() < 2.6;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            this.missed = false;
            WildHuntsmanEntity rider = WildHuntsmanEntity.this;
            rider.setRiderPose(POSE_SNATCH);
            level.playSound(null, rider.getX(), rider.getY(), rider.getZ(), ModSounds.WILD_HUNT_CHARGE.get(), SoundSource.HOSTILE, 2.5f, 1.2f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            WildHuntsmanEntity rider = WildHuntsmanEntity.this;
            if (t < SNATCH_CATCH) {
                Vec3 over = target.position().add(0.0, target.getBbHeight() + 0.2, 0.0);
                Spectral.steer(rider, over, 1.1, 0.35);
                Spectral.faceTowards(rider, target.position(), 25.0f);
                return;
            }
            if (t == SNATCH_CATCH) {
                Vec3 reach = rider.position().add(0.0, -target.getBbHeight() * 0.5, 0.0);
                if (target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).distanceTo(reach) > 3.0 || !rider.core.foe(target)) {
                    this.missed = true;
                    rider.setRiderPose(POSE_NONE);
                    return;
                }
                rider.held = target.getUUID();
                rider.core.hurt(level, target, SNATCH_DAMAGE);
                level.playSound(null, rider.getX(), rider.getY(), rider.getZ(), ModSounds.WILD_HUNT_HORN.get(), SoundSource.HOSTILE, 1.5f, 1.4f);
            }
            LivingEntity victim = rider.heldVictim();
            if (victim == null) {
                if (rider.held != null) {
                    rider.held = null;
                }
                this.missed = this.missed || t <= SNATCH_CATCH + 1;
                rider.setDeltaMovement(rider.getDeltaMovement().scale(0.8));
                return;
            }
            if (t < SNATCH_DROP) {
                Vec3 fwd = Vec3.directionFromRotation(0.0f, rider.getYRot());
                rider.setDeltaMovement(fwd.scale(0.22).add(0.0, 0.28, 0.0));
                Vec3 at = rider.holdPoint(victim);
                victim.teleportTo(at.x, at.y, at.z);
                victim.setDeltaMovement(Vec3.ZERO);
                victim.fallDistance = 0.0f;
                victim.needsSync = true;
            } else if (t == SNATCH_DROP) {
                rider.release(false);
                rider.setRiderPose(POSE_NONE);
                level.playSound(null, rider.getX(), rider.getY(), rider.getZ(), ModSounds.WILD_HUNT_WAIL.get(), SoundSource.HOSTILE, 2.0f, 1.2f);
            }
        }

        @Override
        public void stop(ServerLevel level) {
            WildHuntsmanEntity rider = WildHuntsmanEntity.this;
            rider.release(false);
            rider.setRiderPose(POSE_NONE);
        }

        @Override
        public boolean roots() {
            return false;
        }

        @Override
        public int recharge(RandomSource random) {
            return 180 + random.nextInt(60);
        }
    }

    /** Für Tests und Vorführungen: wen er hält (UUID), oder null. */
    public @Nullable UUID heldId() {
        return this.held;
    }

    /** Für Tests: wie lange sein Wild schon unter einem Dach ist. */
    public int coverTicks() {
        return this.cover;
    }
}
