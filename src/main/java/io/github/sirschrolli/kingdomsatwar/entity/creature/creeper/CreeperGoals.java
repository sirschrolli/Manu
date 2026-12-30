package io.github.sirschrolli.kingdomsatwar.entity.creature.creeper;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was Kriecher wollen (seit 2.0): sich verbergen und auf Beute warten, die Lunte zünden, wenn sie nahe genug sind, und sonst jeder auf seine Art heran – der
 * Dschungelkriecher hält Abstand und wirft, die anderen laufen, hüpfen, schwimmen oder schweben auf ihr Ziel zu. Vor Katzen fliehen sie wie eh und je.
 */
public final class CreeperGoals {
    private CreeperGoals() {}

    public static void register(PlantCreeper mob, GoalSelector goals, GoalSelector targets) {
        goals.addGoal(1, new FloatGoal(mob));
        goals.addGoal(1, new Hide(mob));
        goals.addGoal(2, new Fuse(mob));
        goals.addGoal(3, new AvoidEntityGoal<>(mob, Ocelot.class, 6.0f, 1.0, 1.2));
        goals.addGoal(3, new AvoidEntityGoal<>(mob, Cat.class, 6.0f, 1.0, 1.2));
        goals.addGoal(3, new Keep(mob));
        goals.addGoal(4, new Chase(mob));
        goals.addGoal(5, new WaterAvoidingRandomStrollGoal(mob, 0.8));
        goals.addGoal(6, new LookAtPlayerGoal(mob, Player.class, 8.0f));
        goals.addGoal(6, new RandomLookAroundGoal(mob));
        targets.addGoal(1, new NearestAttackableTargetGoal<>(mob, Player.class, 10, true, false, (target, level) -> notices(mob, target)));
        targets.addGoal(2, new HurtByTargetGoal(mob));
    }

    /** Bemerkt er dieses Wesen? In der Tarnung wartet er ab, und der Blinde muss es hören. */
    static boolean notices(PlantCreeper mob, LivingEntity target) {
        return !mob.lurking() && (mob.getLook() != PlantCreeper.Look.HOEHLE || CreeperMotor.loud(mob, target));
    }

    // =====================================================================================

    /** Er legt sich in die Tarnung und wartet, bis jemand zu nahe kommt. */
    public static final class Hide extends Goal {
        private final PlantCreeper mob;

        Hide(PlantCreeper mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            CreeperMotor motor = this.mob.motor();
            if (motor.hidden()) {
                return true;                                                           // (schon getarnt in die Welt gekommen)
            }
            if (this.mob.getRandom().nextInt(reducedTickDelay(50)) != 0 || !motor.mayRest() || !motor.canHide()) {
                return false;
            }
            // nicht vor aller Augen
            Player near = this.mob.level().getNearestPlayer(this.mob, 14.0);
            return near == null || near.isSpectator() || !near.hasLineOfSight(this.mob);
        }

        @Override
        public void start() {
            this.mob.getNavigation().stop();
            if (!this.mob.motor().hidden()) {
                this.mob.motor().hide(false);
            }
        }

        @Override
        public boolean canContinueToUse() {
            CreeperMotor motor = this.mob.motor();
            return motor.hidden() && this.mob.getTarget() == null;
        }

        @Override
        public void tick() {
            CreeperMotor motor = this.mob.motor();
            this.mob.getNavigation().stop();
            this.mob.setYRot(this.mob.yBodyRot);
            this.mob.setYHeadRot(this.mob.yBodyRot);
            if (motor.act() != CreeperAct.HIDDEN) {
                return;
            }
            Player prey = motor.prey();
            if (prey != null) {
                motor.rise(prey);
            } else if (motor.time() > CreeperMotor.LURKS) {
                motor.rise(null);
            }
        }

        @Override
        public void stop() {
            this.mob.motor().rise(this.mob.getTarget());
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    // =====================================================================================

    /** Nahe genug: Die Lunte brennt. Läuft man weit genug weg oder außer Sicht, erlischt sie wieder. */
    public static final class Fuse extends Goal {
        /** Von hier an zündet er, von hier an lässt er es wieder. */
        private static final double NEAR = 3.0;
        private static final double FAR = 6.5;
        private final PlantCreeper mob;
        private @Nullable LivingEntity target;

        Fuse(PlantCreeper mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.mob.getTarget();
            if (this.mob.getSwellDir() > 0) {
                return true;
            }
            return target != null && !target.isDeadOrDying() && !this.mob.motor().busy() && Combat.current(this.mob) == null && this.mob.distanceToSqr(target) < NEAR * NEAR
                    && this.mob.getSensing().hasLineOfSight(target);
        }

        @Override
        public void start() {
            this.mob.getNavigation().stop();
            this.target = this.mob.getTarget();
        }

        @Override
        public void stop() {
            this.target = null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            boolean quits = this.target == null || this.target.isDeadOrDying() || this.mob.distanceToSqr(this.target) > FAR * FAR || !this.mob.getSensing().hasLineOfSight(this.target);
            this.mob.setSwellDir(quits ? -1 : 1);
            if (!quits) {
                this.mob.getLookControl().setLookAt(this.target, 30.0f, 30.0f);
                // der Glühende und das Eisvieh laufen dabei weiter, die anderen stemmen sich fest
                PlantCreeper.Look look = this.mob.getLook();
                if ((look == PlantCreeper.Look.GLUT || look == PlantCreeper.Look.SCHNEE) && this.mob.tickCount % 6 == 0) {
                    this.mob.getNavigation().moveTo(this.target, 0.75);
                }
            }
        }
    }

    // =====================================================================================

    /** Der Dschungelkriecher wirft lieber: Kommt man ihm zu nahe, weicht er zurück. */
    static final class Keep extends Goal {
        private final PlantCreeper mob;
        private @Nullable Vec3 to;

        Keep(PlantCreeper mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.mob.getTarget();
            if (this.mob.getLook() != PlantCreeper.Look.DSCHUNGEL || target == null || this.mob.motor().busy() || this.mob.getSwelling(1.0f) > 0.0f) {
                return false;
            }
            double far = this.mob.distanceToSqr(target);
            if (far > 6.5 * 6.5 || far < 2.6 * 2.6) {
                return false;                                                          // (ist man schon bei ihm, geht er eben hoch)
            }
            this.to = DefaultRandomPos.getPosAway(this.mob, 9, 5, target.position());
            return this.to != null && target.distanceToSqr(this.to) > far;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.mob.getNavigation().isDone() && this.mob.getTarget() != null && this.mob.distanceToSqr(this.mob.getTarget()) > 2.4 * 2.4;
        }

        @Override
        public void start() {
            if (this.to != null) {
                this.mob.getNavigation().moveTo(this.to.x, this.to.y, this.to.z, 1.25);
            }
        }

        @Override
        public void stop() {
            this.mob.getNavigation().stop();
        }
    }

    // =====================================================================================

    /** Hin zum Ziel (es schlägt nicht zu – dafür hat jede Art ihre Attacke). Der Dschungelkriecher bleibt auf Wurfweite stehen. */
    static final class Chase extends MeleeAttackGoal {
        private final PlantCreeper creeper;

        Chase(PlantCreeper mob) {
            super(mob, 1.0, false);
            this.creeper = mob;
        }

        private boolean stays() {
            LivingEntity target = this.creeper.getTarget();
            return this.creeper.getLook() == PlantCreeper.Look.DSCHUNGEL && target != null && this.creeper.distanceToSqr(target) < 11.0 * 11.0
                    && this.creeper.distanceToSqr(target) > 3.0 * 3.0 && this.creeper.getSensing().hasLineOfSight(target);
        }

        private boolean free() {
            CreeperAct act = this.creeper.motor().act();
            return act == CreeperAct.NONE || act == CreeperAct.FINISH;
        }

        @Override
        public boolean canUse() {
            return this.free() && !this.stays() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return this.free() && !this.stays() && super.canContinueToUse();
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
        }
    }
}
