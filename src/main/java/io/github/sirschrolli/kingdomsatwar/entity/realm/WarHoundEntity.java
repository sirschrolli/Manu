package io.github.sirschrolli.kingdomsatwar.entity.realm;

import io.github.sirschrolli.kingdomsatwar.war.Disguise;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariant;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Kriegshund (seit 2.0): Er läuft mit den Heeren der Reiche und bewacht ihre Burgen. Im Kampf umkreist er seinen Gegner, duckt sich
 * knurrend und springt; trifft er, verbeißt er sich – wer ihn am Bein hat, kommt kaum vom Fleck, bis er ihn abschüttelt (ein kräftiger
 * Schlag genügt). Prallt er gegen einen Schild, ist er kurz benommen. Als Wachhund liegt er auf seinem Posten und riecht jeden, der sich in
 * den Farben des Reichs einschleicht – außer der hat ihm ein Stück Fleisch zugeworfen.
 */
public class WarHoundEntity extends RealmWarriorEntity {
    /** Was er gerade tut (für das Bild, siehe {@link #showAct}). */
    public static final int CROUCH = 0;
    public static final int LEAP = 1;
    public static final int HOLD = 2;
    public static final int DAZED = 3;
    public static final int BARK = 4;
    public static final int LIE = 5;

    private static final int CROUCH_TIME = 10;
    private static final int LEAP_TIME = 16;
    private static final int HOLD_TIME = 44;
    /** Ein Schlag ab dieser Wucht schüttelt ihn ab. */
    private static final float SHAKE_OFF = 4.0f;
    /** So lange (Ticks) schweigt er bei jemandem, der ihn gefüttert hat. */
    private static final long FRIEND_TIME = 24000L;

    private int sequence;
    private int act = -1;
    private int actUntil;
    private @Nullable UUID friend;
    private long friendUntil;
    private int barkRest;
    private final @Nullable Hunt hunt;

    public WarHoundEntity(EntityType<? extends RealmWarriorEntity> type, Level level) {
        super(type, level, WarriorRole.HOUND);
        if (this.navigation instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(false);
        }
        this.hunt = level.isClientSide() ? null : new Hunt();
        if (this.hunt != null) {
            this.goalSelector.addGoal(3, this.hunt);
        }
    }

    // =====================================================================================
    // Was er tut
    // =====================================================================================

    /** Zeigt eine Bewegung für so viele Ticks (die Zuschauer sehen sie). */
    private void show(int what, int ticks) {
        this.act = what;
        this.actUntil = this.tickCount + ticks;
        this.sequence = this.sequence + 1 & 0xFFFF;
        this.showAct(what + 1 | this.sequence << 8);
    }

    private void calm() {
        if (this.act >= 0) {
            this.act = -1;
            this.showAct(0);
        }
    }

    /** Hängt er gerade an jemandem? */
    public boolean isHolding() {
        return this.actNumber() == HOLD;
    }

    /** Liegt er auf seinem Posten? */
    public boolean isLying() {
        return this.actNumber() == LIE;
    }

    /** Springt er im nächsten Augenblick (oder schon)? */
    public boolean isLeaping() {
        return this.actNumber() == CROUCH || this.actNumber() == LEAP;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.isRemoved()) {
            return;
        }
        if (this.act >= 0 && this.act != LIE && this.tickCount >= this.actUntil && (this.hunt == null || !this.hunt.busy())) {
            this.calm();
        }
        if (this.barkRest > 0) {
            this.barkRest--;
        }
        LivingEntity target = this.getTarget();
        // auf dem Posten: Er legt sich hin, bis etwas ist
        boolean home = this.post() != null && this.distanceToSqr(Vec3.atBottomCenterOf(this.post())) < 6.0;
        if (target == null && home && this.navigation.isDone() && this.onGround()) {
            if (this.act < 0 && this.tickCount % 40 == 0 && this.random.nextInt(4) == 0) {
                this.show(LIE, 0);
            }
        } else if (this.act == LIE) {
            this.calm();
        }
        if (this.tickCount % 20 == 5 && this.post() != null) {
            this.sniff(level);
        }
    }

    /** Er riecht, wer sich in den Farben des Reichs einschleicht: Er springt auf und bellt, bis die Wachen genauer hinsehen. */
    private void sniff(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this) > 9.0 * 9.0 || player.isCreative() || !this.suspects(level, player)) {
                continue;
            }
            this.getLookControl().setLookAt(player);
            if (this.barkRest <= 0) {
                this.bark(level);
            }
            return;
        }
    }

    /** Traut er dem Spieler nicht, obwohl der die Farben des Reichs trägt? */
    public boolean suspects(ServerLevel level, ServerPlayer player) {
        return Disguise.fools(level, this.realm(), player) && !this.befriended(player);
    }

    /** Hat ihn der Spieler heute gefüttert? */
    public boolean befriended(Player player) {
        return player.getUUID().equals(this.friend) && this.level().getGameTime() < this.friendUntil;
    }

    private void bark(ServerLevel level) {
        this.show(BARK, 24);
        this.barkRest = 50;
        this.playSound(this.voice(WolfSoundVariants.SoundSet.ANGRY).ambientSound().value(), 1.6f, 0.75f);
    }

    /** Ein Stück Fleisch: Der Wachhund frisst es und hält den Rest des Tages still. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(ItemTags.MEAT) && this.getTarget() == null && !this.befriended(player)) {
            if (this.level() instanceof ServerLevel level) {
                stack.consume(1, player);
                this.friend = player.getUUID();
                this.friendUntil = level.getGameTime() + FRIEND_TIME;
                this.heal(6.0f);
                this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0f, 0.8f);
                level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.1, this.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean isIntruder(LivingEntity target) {
        return !(target instanceof Player player && this.post() != null && this.befriended(player)) && super.isIntruder(target);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        boolean fresh = this.getTarget() == null;
        super.setTarget(target);
        if (fresh && this.getTarget() != null && this.level() instanceof ServerLevel level && this.barkRest <= 0) {
            this.bark(level);
        }
    }

    // =====================================================================================
    // Treffer
    // =====================================================================================

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, this.act == DAZED ? amount * 1.4f : amount);
        if (hurt && this.isAlive() && this.hunt != null && amount >= SHAKE_OFF) {
            this.hunt.shaken(source.getEntity());
        }
        return hurt;
    }

    /** Der Biss: Fängt ihn ein Schild ab, liefert er {@code false}. */
    private boolean bite(ServerLevel level, LivingEntity target, float strength) {
        int before = target.damageCooldownTime;
        target.damageCooldownTime = Math.min(before, 9);
        boolean hurt = this.doHurtTarget(level, target);
        this.playSound(SoundEvents.FOX_BITE, 1.2f, 0.6f);
        if (hurt && strength > 1.0f) {
            level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.4), target.getZ(), 6, 0.25, 0.2, 0.25, 0.1);
        }
        return hurt;
    }

    /**
     * Seine Jagd: umkreisen, ducken, springen, festbeißen, zurückweichen. Zwei Hunde zugleich springen denselben Gegner an, die anderen
     * warten im Kreis.
     */
    private final class Hunt extends Goal {
        private enum Way {
            CIRCLE, CROUCH, LEAP, HOLD, BACK, DAZED
        }

        private Way way = Way.CIRCLE;
        private int timer;
        private int side = 1;
        private int tear;
        /** Wohin er springt (beim Absprung festgelegt: Wer im letzten Augenblick ausweicht, dem fliegt er vorbei). */
        private Vec3 aim = Vec3.ZERO;

        Hunt() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        boolean busy() {
            return this.way == Way.CROUCH || this.way == Way.LEAP || this.way == Way.HOLD || this.way == Way.DAZED;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.go(Way.CIRCLE, 6 + getRandom().nextInt(16));
            this.side = getRandom().nextBoolean() ? 1 : -1;
            setAggressive(true);
        }

        @Override
        public void stop() {
            this.way = Way.CIRCLE;
            setAggressive(false);
            getNavigation().stop();
            calm();
        }

        private void go(Way next, int ticks) {
            this.way = next;
            this.timer = ticks;
        }

        /** Ein kräftiger Schlag: Er lässt los und weicht zurück. */
        void shaken(net.minecraft.world.entity.@Nullable Entity by) {
            if (this.way == Way.HOLD || this.way == Way.CROUCH) {
                this.go(Way.BACK, 24);
                calm();
                if (by != null) {
                    Vec3 away = position().subtract(by.position()).multiply(1.0, 0.0, 1.0).normalize().scale(0.55);
                    setDeltaMovement(away.x, 0.32, away.z);
                }
                playSound(voice(WolfSoundVariants.SoundSet.BIG).whineSound().value(), 1.0f, 0.85f);
            }
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !(level() instanceof ServerLevel level)) {
                return;
            }
            double distance = Math.sqrt(distanceToSqr(target.getX(), getY(), target.getZ()));
            this.timer--;
            switch (this.way) {
                case CIRCLE -> this.circle(level, target, distance);
                case CROUCH -> {
                    getNavigation().stop();
                    this.face(target);
                    if (this.timer <= 0) {
                        this.leap(target, distance);
                    }
                }
                case LEAP -> {
                    if (getBoundingBox().inflate(0.4, 0.3, 0.4).intersects(target.getBoundingBox())) {
                        this.land(level, target);
                    } else if (this.timer <= 0 || this.timer < 9 && onGround()) {
                        this.go(Way.BACK, 12 + getRandom().nextInt(10));
                        calm();
                    } else if (this.timer > LEAP_TIME - 9) {
                        // im Flug hält er seine Bahn (am Boden bremste ihn sonst der erste Schritt)
                        Vec3 left = this.aim.subtract(position()).multiply(1.0, 0.0, 1.0).scale(1.0 / (this.timer - (LEAP_TIME - 10)));
                        double speed = left.length();
                        left = speed > 1.0 ? left.scale(1.0 / speed) : left;
                        setDeltaMovement(left.x, getDeltaMovement().y, left.z);
                    }
                }
                case HOLD -> this.hold(level, target, distance);
                case BACK -> {
                    if (this.timer % 8 == 0) {
                        Vec3 away = position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
                        away = (away.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : away.normalize()).yRot(this.side * 0.6f).scale(6.0).add(position());
                        getNavigation().moveTo(away.x, away.y, away.z, 1.25);
                    }
                    if (this.timer <= 0) {
                        this.side = -this.side;
                        this.go(Way.CIRCLE, 8 + getRandom().nextInt(22));
                    }
                }
                case DAZED -> {
                    getNavigation().stop();
                    if (this.timer <= 0) {
                        calm();
                        this.go(Way.BACK, 10);
                    }
                }
            }
        }

        private void circle(ServerLevel level, LivingEntity target, double distance) {
            getLookControl().setLookAt(target, 40.0f, 40.0f);
            if (distance > 8.0) {
                if (this.timer % 6 == 0) {
                    getNavigation().moveTo(target, 1.35);
                }
                this.timer = Math.max(this.timer, 1);
                return;
            }
            if (this.timer % 7 == 0) {
                Vec3 off = position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
                off = (off.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : off.normalize()).yRot(this.side * 0.75f).scale(4.4);
                if (!getNavigation().moveTo(target.getX() + off.x, target.getY(), target.getZ() + off.z, 1.1)) {
                    this.side = -this.side;
                }
            }
            if (this.timer <= 0 && distance > 1.6 && distance < 6.0 && onGround() && getSensing().hasLineOfSight(target) && mayReach(target) && this.mayLeap(level, target)) {
                getNavigation().stop();
                this.go(Way.CROUCH, CROUCH_TIME);
                show(CROUCH, CROUCH_TIME + 2);
                playSound(voice(WolfSoundVariants.SoundSet.ANGRY).growlSound().value(), 1.2f, 0.7f);
            } else if (this.timer < -60 && distance < 2.4) {
                // zu eng zum Springen: Er schnappt zu
                if (mayReach(target)) {
                    this.land(level, target);
                }
                this.timer = 20;
            }
        }

        /** Springen schon zwei andere? Dann wartet er. */
        private boolean mayLeap(ServerLevel level, LivingEntity target) {
            int others = 0;
            for (WarHoundEntity other : level.getEntitiesOfClass(WarHoundEntity.class, target.getBoundingBox().inflate(8.0), h -> h != WarHoundEntity.this && h.getTarget() == target)) {
                others += other.hunt != null && other.hunt.busy() ? 1 : 0;
            }
            return others < 2;
        }

        private void face(LivingEntity target) {
            float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0f;
            setYRot(Mth.rotLerp(0.5f, getYRot(), yaw));
            setYBodyRot(getYRot());
            getLookControl().setLookAt(target, 60.0f, 60.0f);
        }

        private void leap(LivingEntity target, double distance) {
            Vec3 way = target.position().add(target.getDeltaMovement().multiply(5.0, 0.0, 5.0)).subtract(position()).multiply(1.0, 0.0, 1.0);
            way = way.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : way.normalize().scale(Mth.clamp(way.length(), 1.0, 7.0));
            this.aim = position().add(way);
            setDeltaMovement(way.x / 9.0, 0.36 + Mth.clamp((target.getY() - getY()) * 0.12, 0.0, 0.25), way.z / 9.0);
            this.go(Way.LEAP, LEAP_TIME);
            show(LEAP, LEAP_TIME + 2);
            playSound(voice(WolfSoundVariants.SoundSet.ANGRY).ambientSound().value(), 1.2f, 0.8f);
        }

        /** Er ist dran: Er beißt zu und hält fest – oder prallt vom Schild ab. */
        private void land(ServerLevel level, LivingEntity target) {
            if (bite(level, target, 2.0f)) {
                setDeltaMovement(getDeltaMovement().scale(0.2));
                boolean grip = target.getBbWidth() < 1.2f && target.getBbHeight() < 2.6f;
                this.tear = 0;
                this.go(grip ? Way.HOLD : Way.BACK, grip ? HOLD_TIME : 16);
                if (grip) {
                    show(HOLD, HOLD_TIME + 4);
                    this.drag(target);
                } else {
                    calm();
                }
            } else if (target.isBlocking()) {
                Vec3 away = position().subtract(target.position()).multiply(1.0, 0.0, 1.0).normalize().scale(0.6);
                setDeltaMovement(away.x, 0.3, away.z);
                this.go(Way.DAZED, 32);
                show(DAZED, 34);
                playSound(voice(WolfSoundVariants.SoundSet.BIG).whineSound().value(), 1.2f, 0.8f);
            } else {
                this.go(Way.BACK, 14);
                calm();
            }
        }

        private void drag(LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 12, 2, false, false, true), WarHoundEntity.this);
        }

        /** Verbissen: Er hängt am Bein, zerrt und lässt ihn kaum laufen. */
        private void hold(ServerLevel level, LivingEntity target, double distance) {
            if (this.timer <= 0 || distance > 3.0 || Math.abs(target.getY() - getY()) > 1.6 || !target.isAlive()) {
                this.go(Way.BACK, 20);
                calm();
                return;
            }
            this.face(target);
            getNavigation().stop();
            Vec3 off = position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
            Vec3 at = target.position().add((off.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : off.normalize()).scale(target.getBbWidth() * 0.5 + 0.75));
            Vec3 pull = at.subtract(position()).multiply(1.0, 0.0, 1.0).scale(0.45);
            setDeltaMovement(pull.x, getDeltaMovement().y, pull.z);
            if (this.timer % 6 == 0) {
                this.drag(target);
            }
            if (++this.tear % 16 == 0) {
                bite(level, target, 1.0f);
                playSound(voice(WolfSoundVariants.SoundSet.ANGRY).growlSound().value(), 1.0f, 0.75f);
            }
        }
    }

    // =====================================================================================
    // Stimme, Speichern
    // =====================================================================================

    private WolfSoundVariant.WolfSoundSet voice(WolfSoundVariants.SoundSet which) {
        return SoundEvents.WOLF_SOUNDS.get(which).adultSounds();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        if (this.getTarget() != null) {
            return this.voice(WolfSoundVariants.SoundSet.ANGRY).growlSound().value();
        }
        return this.isLying() || this.random.nextInt(3) > 0 ? this.voice(WolfSoundVariants.SoundSet.BIG).pantSound().value() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.voice(WolfSoundVariants.SoundSet.BIG).hurtSound().value();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return this.voice(WolfSoundVariants.SoundSet.BIG).deathSound().value();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(this.voice(WolfSoundVariants.SoundSet.BIG).stepSound().value(), 0.2f, 0.85f);
    }

    @Override
    public float getVoicePitch() {
        return 0.8f + (this.random.nextFloat() - this.random.nextFloat()) * 0.08f;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Friend", UUIDUtil.CODEC, this.friend);
        output.putLong("FriendUntil", this.friendUntil);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.friend = input.read("Friend", UUIDUtil.CODEC).orElse(null);
        this.friendUntil = input.getLongOr("FriendUntil", 0L);
    }
}
