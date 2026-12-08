package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import java.util.List;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Gegner der Dungeons (seit 3.2.11): Grundlage der neuen Monster – je Dungeonart vier. Jedes hat seinen gewöhnlichen Angriff
 * und eigene Künste ({@link Skill}): eine Abklingzeit, eine Reichweite, ein Ausholen (dabei steht es und sieht sein Ziel an), dann die
 * Wirkung, danach ein kurzes Nachspiel. Was das Modell zeigen soll, erfährt der Client über Ereignisse: der gewöhnliche Hieb und je
 * Kunst ein eigenes.
 */
public abstract class DungeonMonster extends Monster {
    public static final byte EVENT_ATTACK = 100;
    /** Kunst 0, 1, 2: {@code EVENT_SKILL + i}. */
    public static final byte EVENT_SKILL = 101;
    public static final int MAX_SKILLS = 3;

    /** Bit 0: klettert an einer Wand; Bit 1: ein eigener Zustand der Art (eingeigelt, getaucht …). */
    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(DungeonMonster.class, EntityDataSerializers.BYTE);

    public final AnimationState attackAnimation = new AnimationState();
    public final AnimationState[] skillAnimations = {new AnimationState(), new AnimationState(), new AnimationState()};

    private int @Nullable [] cooldowns;
    private int active = -1;
    private int activeTicks;
    private @Nullable LivingEntity activeTarget;

    protected DungeonMonster(EntityType<? extends DungeonMonster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, (byte) 0);
    }

    private void setState(int bit, boolean on) {
        byte b = this.entityData.get(DATA_STATE);
        byte next = (byte) (on ? b | 1 << bit : b & ~(1 << bit));
        if (next != b) {
            this.entityData.set(DATA_STATE, next);
        }
    }

    /** Klettert es gerade an einer Wand (Kriecher und Spinnen)? */
    public boolean climbingWall() {
        return (this.entityData.get(DATA_STATE) & 1) != 0;
    }

    protected void setClimbingWall(boolean climbing) {
        this.setState(0, climbing);
    }

    /** Der eigene Zustand der Art (eingeigelt, hinter dem Schild …), auch im Client bekannt. */
    public boolean flag() {
        return (this.entityData.get(DATA_STATE) & 2) != 0;
    }

    protected void setFlag(boolean on) {
        this.setState(1, on);
    }

    // =====================================================================================
    // Künste
    // =====================================================================================

    /**
     * Eine Kunst: {@code cooldown} Ticks Pause danach, nur zwischen {@code minRange} und {@code maxRange} Blöcken zum Ziel (und mit
     * freier Sicht, wenn {@code sight}); {@code windup} Ticks Ausholen bis zur Wirkung, danach noch {@code recover} Ticks, in denen es
     * nichts anderes tut. {@code rooted}: es bleibt dabei stehen.
     */
    public record Skill(String name, int cooldown, double minRange, double maxRange, int windup, int recover, boolean sight, boolean rooted,
                        Action action) {
    }

    /** Was die Kunst bewirkt (im Augenblick nach dem Ausholen); {@link #channel} läuft danach jeden Tick weiter. */
    @FunctionalInterface
    public interface Action {
        void perform(DungeonMonster self, ServerLevel level, LivingEntity target);
    }

    /** Die Künste dieser Art (eine feste Liste, höchstens {@link #MAX_SKILLS}). */
    protected abstract List<Skill> skills();

    /** Darf es diese Kunst jetzt beginnen (zusätzlich zu Abklingzeit und Reichweite)? */
    protected boolean ready(int index, LivingEntity target) {
        return true;
    }

    /** Beginnt eine Kunst (Server), z. B. für einen Laut. */
    protected void onSkillStart(int index, LivingEntity target) {
    }

    /** Jeder Tick nach der Wirkung, solange die Kunst noch läuft (für Künste, die eine Weile dauern). */
    protected void channel(int index, ServerLevel level, LivingEntity target, int tick) {
    }

    /** Ist es gerade mit einer Kunst beschäftigt? */
    public boolean busy() {
        return this.active >= 0;
    }

    /** Welche Kunst läuft (-1: keine). */
    public int activeSkill() {
        return this.active;
    }

    /** Hält es gerade still (eine Kunst, bei der es stehen bleibt)? */
    public boolean rooted() {
        return this.active >= 0 && this.skills().get(this.active).rooted();
    }

    /** Für Tests und die Vorführung: die Kunst sofort beginnen. */
    public void force(int index, LivingEntity target) {
        this.setTarget(target);
        this.start(index, target);
    }

    /** Wie viele Künste es hat (für Tests). */
    public int skillCount() {
        return this.skills().size();
    }

    /** Für Tests: alle Abklingzeiten vergessen. */
    public void resetCooldowns() {
        if (this.cooldowns != null) {
            java.util.Arrays.fill(this.cooldowns, 0);
        }
    }

    private void start(int index, LivingEntity target) {
        List<Skill> skills = this.skills();
        if (this.cooldowns == null) {
            this.cooldowns = new int[skills.size()];
        }
        Skill skill = skills.get(index);
        this.active = index;
        this.activeTicks = 0;
        this.activeTarget = target;
        this.cooldowns[index] = skill.cooldown() + this.random.nextInt(Math.max(1, skill.cooldown() / 4));
        this.level().broadcastEntityEvent(this, (byte) (EVENT_SKILL + index));
        if (skill.rooted()) {
            this.getNavigation().stop();
        }
        this.onSkillStart(index, target);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        List<Skill> skills = this.skills();
        if (this.cooldowns == null) {
            // (zu Beginn nicht alles auf einmal: jede Kunst erst nach einer zufälligen Weile)
            this.cooldowns = new int[skills.size()];
            for (int i = 0; i < skills.size(); i++) {
                this.cooldowns[i] = 20 + this.random.nextInt(Math.max(1, skills.get(i).cooldown() / 2));
            }
        }
        for (int i = 0; i < this.cooldowns.length; i++) {
            if (this.cooldowns[i] > 0) {
                this.cooldowns[i]--;
            }
        }
        if (this.active >= 0) {
            Skill skill = skills.get(this.active);
            LivingEntity target = this.activeTarget;
            this.activeTicks++;
            if (target != null && target.isAlive()) {
                this.getLookControl().setLookAt(target, 30.0f, 30.0f);
                if (skill.rooted()) {
                    this.getNavigation().stop();
                    this.lookAt(target, 30.0f, 30.0f);
                }
                if (this.activeTicks == skill.windup()) {
                    skill.action().perform(this, level, target);
                } else if (this.activeTicks > skill.windup()) {
                    this.channel(this.active, level, target, this.activeTicks - skill.windup());
                }
            }
            if (this.activeTicks >= skill.windup() + skill.recover() || this.isDeadOrDying()) {
                this.active = -1;
                this.activeTarget = null;
            }
            return;
        }
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || this.isNoAi()) {
            return;
        }
        double d = this.distanceTo(target);
        for (int i = 0; i < skills.size(); i++) {
            Skill skill = skills.get(i);
            if (this.cooldowns[i] == 0 && d >= skill.minRange() && d <= skill.maxRange() && (!skill.sight() || this.hasLineOfSight(target))
                    && this.ready(i, target)) {
                this.start(i, target);
                return;
            }
        }
    }

    // =====================================================================================
    // Kampf, Ziele, Animationen
    // =====================================================================================

    /** Hat es einen gewöhnlichen Nahkampf (sonst nur Künste: Schützen und Zauberer)? */
    protected boolean melee() {
        return true;
    }

    /** Wie schnell es zum Nahkampf läuft (Anteil der Laufgeschwindigkeit). */
    protected double chaseSpeed() {
        return 1.0;
    }

    /** Treibt es im Wasser nach oben (sonst taucht es, wie Aal und Krake)? */
    protected boolean floats() {
        return true;
    }

    @Override
    protected void registerGoals() {
        if (this.floats()) {
            this.goalSelector.addGoal(0, new FloatGoal(this));
        }
        this.registerOwnGoals();
        if (this.melee()) {
            this.goalSelector.addGoal(4, new MeleeAttackGoal(this, this.chaseSpeed(), true) {
                @Override
                public boolean canUse() {
                    return !DungeonMonster.this.rooted() && super.canUse();
                }

                @Override
                public boolean canContinueToUse() {
                    return !DungeonMonster.this.rooted() && super.canContinueToUse();
                }
            });
        }
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, SoldierEntity.class, true));
    }

    /** Eigene Ziele der Art (Abstand halten, fliegen …), zwischen Schwimmen (0) und Nahkampf (4). */
    protected void registerOwnGoals() {
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        level.broadcastEntityEvent(this, EVENT_ATTACK);
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            this.onMeleeHit(level, living);
        }
        return hit;
    }

    /** Nach einem gewöhnlichen Treffer (Gift, Hunger, Frost …). */
    protected void onMeleeHit(ServerLevel level, LivingEntity target) {
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_ATTACK) {
            this.attackAnimation.start(this.tickCount);
        } else if (id >= EVENT_SKILL && id < EVENT_SKILL + MAX_SKILLS) {
            this.skillAnimations[id - EVENT_SKILL].start(this.tickCount);
        } else {
            super.handleEntityEvent(id);
        }
    }

    // =====================================================================================
    // Hilfen für die Künste
    // =====================================================================================

    /** Die waagrechte Richtung zum Ziel (Länge 1; ohne Abstand: die Blickrichtung). */
    protected Vec3 toward(Entity target) {
        Vec3 d = target.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
        if (d.lengthSqr() < 1.0e-4) {
            float yaw = this.getYRot() * Mth.DEG_TO_RAD;
            return new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        }
        return d.normalize();
    }

    /** Liegt {@code target} vor ihm (im Winkel {@code degrees} zur Blickrichtung)? */
    public boolean inFront(Vec3 point, double degrees) {
        Vec3 d = point.subtract(this.position()).multiply(1.0, 0.0, 1.0);
        if (d.lengthSqr() < 1.0e-4) {
            return true;
        }
        float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 look = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        return look.dot(d.normalize()) >= Math.cos(Math.toRadians(degrees));
    }

    /** Wen eine Wirkung im Umkreis trifft: lebende Gegner der Dungeons nicht, Spieler (nicht Kreativ oder Zuschauer) und Soldaten schon. */
    protected boolean foe(LivingEntity entity) {
        if (entity == this || !entity.isAlive()) {
            return false;
        }
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        return entity instanceof SoldierEntity || entity == this.getTarget();
    }
}
