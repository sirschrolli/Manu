package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.StrikeGoal;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowKnifeGoal;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Die Elster (seit 2.0): Anführerin der Diebesgilde. Sie sitzt in ihrem Nest auf einer Truhe und spielt mit einer Münze. Man kann mit ihr reden, sie anheuern, sich mit ihr duellieren – oder
 * gegen sie und alle ihre Leute kämpfen ({@link Nest}). Wie sie kämpft, steht in {@link MagpieDuel}. Sie stirbt nie: Wer sie besiegt, vor dem kniet sie.
 */
public class MagpieEntity extends ThiefEntity {
    public static final float HEALTH = 640.0f;
    /** So lange (Ticks) ist ihr Münzspiel, und wann sie die Münze schnippt (Bewegung „thront“). */
    private static final float GAME = 74.4f;
    private static final float FLICK = 21.4f;

    private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("boss.kingdomsatwar.magpie"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
    private final MagpieDuel duel = new MagpieDuel(this);
    /** Mit ihm duelliert sie sich ({@code null}: Sie kämpft gegen alle, die ihr ans Leder wollen). */
    private @Nullable UUID opponent;
    private int calm;

    public MagpieEntity(EntityType<? extends MagpieEntity> type, Level level) {
        super(type, level);
        this.goalSelector.removeAllGoals(goal -> goal instanceof StrikeGoal || goal instanceof ThrowKnifeGoal);
        this.xpReward = 0;
        this.bar.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 14.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    public boolean leads() {
        return true;
    }

    /** Auch daheim gehören ihre Bewegungen ihr. */
    @Override
    public String fencing() {
        return "dieb";
    }

    @Override
    protected int variants() {
        return 1;
    }

    public MagpieDuel duel() {
        return this.duel;
    }

    /** Sie kämpft mit ihm: allein mit ihm ({@code alone}, ein Zweikampf) oder gegen alle. */
    void fights(ServerPlayer player, boolean alone) {
        this.opponent = alone ? player.getUUID() : null;
        this.stay("");
        this.eyes(null);
        this.mood(FIGHTS);
        this.setTarget(player);
        this.setHealth(this.getMaxHealth());
        this.duel.begin();
    }

    /** Ein Zweikampf: Da kämpft sie nur mit ihm. */
    public @Nullable UUID opponent() {
        return this.opponent;
    }

    /** Der Kampf ist vorbei. */
    void rests() {
        this.opponent = null;
        this.duel.end();
        this.mood(HOME);
        this.bar.setVisible(false);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.mood() == FIGHTS) {
            this.bar.setVisible(true);
            this.bar.setProgress(this.getHealth() / this.getMaxHealth());
            LivingEntity target = this.getTarget();
            if (target == null || !target.isAlive() || target.level() != level || target.distanceTo(this) > 44.0f || target instanceof ServerPlayer player && (player.isSpectator() || player.isCreative())) {
                if (++this.calm > 60) {
                    this.calm = 0;
                    Nest.won(level, this);
                }
                this.duel.idle();
                return;
            }
            this.calm = 0;
            this.duel.tick(level, target);
        }
    }

    /** Das Klingen der Münze kommt vom Spiel selbst: Nur so passt es genau zu dem, was man sieht. */
    @Override
    public void tick() {
        super.tick();
        float at = this.tickCount % GAME;
        if (this.level().isClientSide() && at >= FLICK && at < FLICK + 1.0f && this.stayed().equals("thront")) {
            this.level().playLocalSound(this.getX(), this.getY() + 1.4, this.getZ(), MagpieGuild.COIN.get(), SoundSource.NEUTRAL, 0.5f, 1.0f, false);
        }
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target == null && this.mood() == FIGHTS && this.opponent != null) {
            return;                                                                            // (im Zweikampf lässt sie sich nicht ablenken)
        }
        super.setTarget(target);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, damage);
        }
        if (this.duel.hidden() || this.stayed().equals("kniet")) {
            return false;
        }
        Entity by = source.getEntity();
        if (this.mood() == FIGHTS && this.opponent != null && (by == null || !by.getUUID().equals(this.opponent))) {
            return false;                                                                      // im Zweikampf mischt sich niemand ein
        }
        if (this.mood() != FIGHTS) {
            if (by instanceof ServerPlayer player) {
                Nest.struck(level, this, player);                                              // (jetzt ist es ein Kampf)
            }
            return false;
        }
        if (this.getHealth() - damage <= 1.0f) {
            this.setHealth(1.0f);
            this.duel.end();
            Nest.beaten(level, this, by instanceof ServerPlayer player ? player : this.getTarget() instanceof ServerPlayer player ? player : null);
            return true;
        }
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) {
            this.duel.struck(level);
        }
        return hurt;
    }

    /** Sie ergibt sich nicht wie ein gewöhnlicher Räuber. */
    @Override
    protected boolean yields(ServerLevel level) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return this.mood() == FIGHTS && !this.duel.hidden();
    }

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
    public boolean shouldBeSaved() {
        return false;
    }
}
