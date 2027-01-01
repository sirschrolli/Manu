package io.github.sirschrolli.kingdomsatwar.war.honour;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import java.util.EnumSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jspecify.annotations.Nullable;

/** Im Triumphzug geht jeder Soldat auf seinem Platz hinter seinem Herrn (siehe {@link Triumph}); steht der Zug, steht auch er und blickt nach vorn. */
public class MarchGoal extends Goal {
    private final SoldierEntity man;
    private Triumph.@Nullable Place place;
    private int repath;

    public MarchGoal(SoldierEntity man) {
        this.man = man;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (this.man.parade() == 0 || this.man.getTarget() != null || this.man.flees()) {
            return false;
        }
        this.place = Triumph.place(this.man);
        return this.place != null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (this.place == null) {
            return;
        }
        double dx = this.place.at().x - this.man.getX();
        double dz = this.place.at().z - this.man.getZ();
        double far = Math.hypot(dx, dz);
        if (far > 0.75) {
            if (--this.repath <= 0) {
                this.repath = far > 6.0 ? 10 : 4;
                this.man.getNavigation().moveTo(this.place.at().x, this.place.at().y, this.place.at().z, Mth.clamp(0.72 + far * 0.2, 0.75, 1.55));
            }
            this.man.getLookControl().setLookAt(this.place.at().x + dx, this.man.getEyeY(), this.place.at().z + dz);
        } else {
            this.repath = 0;
            this.man.getNavigation().stop();
            this.man.setYRot(Mth.approachDegrees(this.man.getYRot(), this.place.yaw(), 14.0f));
            this.man.setYBodyRot(Mth.approachDegrees(this.man.yBodyRot, this.place.yaw(), 14.0f));
            this.man.setYHeadRot(Mth.approachDegrees(this.man.getYHeadRot(), this.place.yaw(), 14.0f));
        }
    }

    @Override
    public void stop() {
        this.man.getNavigation().stop();
        this.place = null;
    }
}
