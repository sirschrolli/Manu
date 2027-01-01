package io.github.sirschrolli.kingdomsatwar.court;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk;
import java.util.EnumSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** Ruft der Herold etwas aus ({@link Heralds}), läuft ein Bürger oder Dorfbewohner hin, hört zu und jubelt am Ende mit. */
public class ListenGoal<T extends PathfinderMob & ListenGoal.Listener> extends Goal {
    /** Wer zuhören und jubeln kann. */
    public interface Listener {
        /** 0: nichts; 1 bis 3: hüpfen, klatschen, winken. */
        void festive(int kind);

        int festive();

        /** Hat er Zeit (er schläft nicht, kämpft nicht, ist kein Vampir bei Tag …)? */
        boolean listens();
    }

    private final T who;
    private final double pace;
    private int repath;
    private int tries;
    private int late;

    public ListenGoal(T who, double pace) {
        this.who = who;
        this.pace = pace;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return Heralds.spot(this.who) != null && this.who.listens();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.who.stopRiding();
        this.repath = 0;
        this.tries = 0;
        // (nicht alle jubeln im selben Augenblick)
        this.late = this.who.getRandom().nextInt(16);
    }

    @Override
    public void tick() {
        Vec3 spot = Heralds.spot(this.who);
        if (spot == null) {
            return;
        }
        double far = this.who.position().distanceToSqr(spot);
        // (steht schon jemand auf seinem Platz, tut es auch der daneben)
        if (far > 1.3 * 1.3 && (far > 2.8 * 2.8 || this.tries < 4)) {
            this.cheer(0);
            if (--this.repath <= 0 || this.who.getNavigation().isDone()) {
                this.repath = 14;
                this.tries = far < 2.8 * 2.8 ? this.tries + 1 : 0;
                var path = this.who.getNavigation().createPath(net.minecraft.core.BlockPos.containing(spot), 0);
                if (path != null) {
                    this.who.getNavigation().moveTo(path, this.pace);
                }
            }
            return;
        }
        this.who.getNavigation().stop();
        CourtierEntity crier = Heralds.crier(this.who);
        if (crier != null) {
            this.who.getLookControl().setLookAt(crier, 30.0f, 30.0f);
            float yaw = (float) Math.toDegrees(Math.atan2(crier.getZ() - this.who.getZ(), crier.getX() - this.who.getX())) - 90.0f;
            this.who.setYBodyRot(Mth.approachDegrees(this.who.yBodyRot, yaw, 12.0f));
        }
        if (Heralds.cheers(this.who)) {
            if (--this.late < 0) {
                this.cheer(1 + Math.floorMod(this.who.getUUID().hashCode(), 3));
                if (this.who.getRandom().nextInt(90) == 0 && this.who instanceof Townsfolk folk) {
                    this.who.playSound(ModSounds.humanYes(folk.isFeminine()), 0.7f, this.who.getVoicePitch());
                }
            }
        } else {
            this.cheer(0);
        }
    }

    private void cheer(int kind) {
        if (this.who.festive() != kind) {
            this.who.festive(kind);
        }
    }

    @Override
    public void stop() {
        this.who.festive(0);
        this.who.getNavigation().stop();
    }
}
