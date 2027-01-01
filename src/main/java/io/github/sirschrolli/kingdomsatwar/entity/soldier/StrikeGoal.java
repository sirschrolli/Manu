package io.github.sirschrolli.kingdomsatwar.entity.soldier;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Creeper;

/**
 * Nahkampf eines Fechters (seit 2.0): Er holt sichtbar aus, und getroffen wird erst, wenn die Klinge ankommt. Wie oft er zuschlägt, bleibt gleich. Gegen Creeper holt er schon im Anlauf aus und
 * nimmt den schnellsten Hieb, den er kennt: Stünde er dafür erst still, zischte die Lunte, und er müsste zurückspringen, bevor er getroffen hat ({@link DodgeFuseGoal}).
 */
public class StrikeGoal<T extends PathfinderMob & Fencer> extends MeleeAttackGoal {
    /** Aus so weiter Ferne (Blöcke) holt er gegen einen Creeper schon aus. */
    private static final double RUN_UP = 4.4;

    private final T fencer;
    /** So viele Ticks noch bis zum Treffer (0: Er holt gerade nicht aus). */
    private int windup;

    public StrikeGoal(T fencer, double speed, boolean followsUnseen) {
        super(fencer, speed, followsUnseen);
        this.fencer = fencer;
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        T self = this.fencer;
        if (this.windup > 0) {
            if (--this.windup == 0) {
                this.resetAttackCooldown();
                if (self.level() instanceof ServerLevel level && (self.isWithinMeleeAttackRange(target) || self.distanceToSqr(target) < 2.4 * 2.4 + target.getBbWidth())) {
                    self.doHurtTarget(level, target);
                }
            }
            return;
        }
        boolean hisses = target instanceof Creeper;
        boolean near = self.isWithinMeleeAttackRange(target);
        if (!near && !(hisses && self.distanceTo(target) < RUN_UP && !self.getNavigation().isDone()) || !self.getSensing().hasLineOfSight(target)) {
            return;
        }
        String name = self.nextStrike(self.distanceTo(target));
        if (name == null) {
            super.checkAndPerformAttack(target);
            return;
        }
        int hit = this.windup(name);
        for (int i = 0; hisses && i < 6; i++) {
            String other = self.nextStrike(self.distanceTo(target));
            if (other != null && this.windup(other) < hit) {
                name = other;
                hit = this.windup(other);
            }
        }
        if (this.getTicksUntilNextAttack() <= hit) {
            self.act(name);
            this.windup = hit;
        }
    }

    /** Was er angefangen hat, führt er zu Ende: Wer schon neben seinem Gegner steht, hat keinen Weg mehr, und ohne Weg hörte das Ziel sonst mitten im Ausholen auf. */
    @Override
    public boolean canContinueToUse() {
        LivingEntity target = this.fencer.getTarget();
        return this.windup > 0 && target != null && target.isAlive() || super.canContinueToUse();
    }

    /** So viele Ticks holt er zu diesem Hieb aus. */
    private int windup(String name) {
        return Math.max(1, Math.round(this.fencer.fencingTimes().get(name).at("hit")[0]));
    }

    @Override
    public void stop() {
        super.stop();
        this.windup = 0;
    }
}
