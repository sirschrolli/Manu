package io.github.sirschrolli.kingdomsatwar.knight;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.Fencer;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;

/**
 * Ein Nahkämpfer, der Wurfmesser bei sich trägt (seit 2.5.0, die Banditen mit der Axt): Ist sein Ziel noch ein paar Schritte
 * entfernt und frei zu sehen, wirft er ab und zu ein Messer, bevor er zuschlägt. Seine Messer lassen sich nicht aufheben.
 */
public class ThrowKnifeGoal extends Goal {
    /** Zwischen so vielen Blöcken Entfernung wirft er. */
    static final double NEAR = 5.0;
    static final double FAR = 14.0;

    private final Mob mob;
    private int cooldown;
    /** Seit 2.0: So viele Ticks noch, bis ihm das Messer aus der Hand fliegt (0: Er wirft gerade nicht). */
    private int windup;

    public ThrowKnifeGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.LOOK));
        this.cooldown = 40 + mob.getRandom().nextInt(80);
    }

    @Override
    public boolean canUse() {
        if (this.cooldown > 0) {
            this.cooldown--;
            return false;
        }
        LivingEntity target = this.mob.getTarget();
        if (target == null || !target.isAlive() || !this.mob.getSensing().hasLineOfSight(target)) {
            return false;
        }
        double distance = this.mob.distanceTo(target);
        return distance >= NEAR && distance <= FAR && this.mob.getRandom().nextInt(12) == 0;
    }

    @Override
    public boolean canContinueToUse() {
        return this.windup > 0 && this.mob.getTarget() != null && this.mob.getTarget().isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        this.windup = 0;
    }

    @Override
    public void tick() {
        LivingEntity target = this.mob.getTarget();
        if (target != null && this.windup > 0) {
            this.mob.getLookControl().setLookAt(target, 30.0f, 30.0f);
            if (--this.windup == 0 && this.mob.level() instanceof ServerLevel level) {
                throwAt(level, this.mob, target);
            }
        }
    }

    @Override
    public void start() {
        LivingEntity target = this.mob.getTarget();
        if (target == null || !(this.mob.level() instanceof ServerLevel level)) {
            return;
        }
        this.mob.getLookControl().setLookAt(target, 30.0f, 30.0f);
        this.cooldown = 90 + this.mob.getRandom().nextInt(80);
        // wer es kann, holt sichtbar aus
        for (String name : new String[] {"wurf", "messerwurf"}) {
            if (this.mob instanceof Fencer fencer && fencer.fencingTimes().has(name)) {
                fencer.act(name);
                this.windup = Math.max(1, Math.round(fencer.fencingTimes().get(name).at("throw")[0]));
                return;
            }
        }
        throwAt(level, this.mob, target);
    }

    /** Wirft ein Messer nach {@code target} (etwas über die Mitte, mit ein wenig Vorhalt gegen das Fallen). */
    public static ThrownWeaponEntity throwAt(ServerLevel level, Mob mob, LivingEntity target) {
        ThrownWeaponEntity knife = new ThrownWeaponEntity(level, mob, new ItemStack(Knights.THROWING_KNIFE.get()), ThrowingWeaponItem.Kind.KNIFE, 1.0f);
        knife.pickup = AbstractArrow.Pickup.DISALLOWED;
        double dx = target.getX() - mob.getX();
        double dy = target.getY(0.5) - knife.getY();
        double dz = target.getZ() - mob.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        float inaccuracy = 10.0f - level.getDifficulty().getId() * 3.0f;
        knife.shoot(dx, dy + flat * 0.06, dz, 1.9f, Math.max(1.5f, inaccuracy));
        level.addFreshEntity(knife);
        if (!(mob instanceof Fencer)) {
            mob.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT);
        }
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.WITCH_THROW, SoundSource.HOSTILE, 0.8f,
                0.9f + mob.getRandom().nextFloat() * 0.2f);
        return knife;
    }
}
