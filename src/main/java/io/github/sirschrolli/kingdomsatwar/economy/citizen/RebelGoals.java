package io.github.sirschrolli.kingdomsatwar.economy.citizen;

import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was ein Bürger im Aufstand tut (seit 3.0.4): Hat er ein Ziel – den Herrn, einen Mitregenten oder einen ihrer Soldaten –, schlägt er
 * zu; sonst rottet er sich mit den anderen auf dem Platz vor dem Stadtbanner zusammen und reckt Werkzeug und Fäuste. Wer besiegt
 * ist, sitzt mit erhobenen Händen still, bis der Aufstand vorbei ist. Alle drei laufen vor allem anderen (Arbeit, Schlaf, Handel).
 */
final class RebelGoals {
    private RebelGoals() {}

    /** Hat aufgegeben: sitzt still und schaut den an, der ihm am nächsten ist. */
    static final class Yielded extends Goal {
        private final CitizenEntity citizen;

        Yielded(CitizenEntity citizen) {
            this.citizen = citizen;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.citizen.hasSurrendered();
        }

        @Override
        public void start() {
            this.citizen.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.citizen.getNavigation().stop();
            Player near = this.citizen.level().getNearestPlayer(this.citizen, 8.0);
            if (near != null) {
                this.citizen.getLookControl().setLookAt(near, 10.0f, 10.0f);
            }
        }
    }

    /** Im Aufstand mit einem Ziel: zuschlagen. */
    static final class Strike extends MeleeAttackGoal {
        private final CitizenEntity citizen;

        Strike(CitizenEntity citizen) {
            super(citizen, 1.15, true);
            this.citizen = citizen;
        }

        @Override
        public boolean canUse() {
            return this.citizen.isRebel() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return this.citizen.isRebel() && super.canContinueToUse();
        }
    }

    /** Im Aufstand ohne Ziel: auf den Platz vor dem Stadtbanner, dort zusammenrotten, murren, die Waffe recken. */
    static final class Riot extends Goal {
        private final CitizenEntity citizen;
        private @Nullable BlockPos spot;
        private int shout;
        private int repath;

        Riot(CitizenEntity citizen) {
            this.citizen = citizen;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.citizen.isRebel() && this.citizen.getTarget() == null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse();
        }

        @Override
        public void start() {
            this.spot = this.pick();
            this.shout = 20 + this.citizen.getRandom().nextInt(60);
            this.repath = 0;
        }

        @Override
        public void stop() {
            this.citizen.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Town town = this.citizen.town();
            if (this.spot == null) {
                this.spot = this.pick();
            }
            if (this.spot != null && this.citizen.distanceToSqr(Vec3.atBottomCenterOf(this.spot)) > 2.0 * 2.0) {
                if (--this.repath <= 0) {
                    this.repath = 20;
                    if (!this.citizen.getNavigation().moveTo(this.spot.getX() + 0.5, this.spot.getY(), this.spot.getZ() + 0.5, 0.95)) {
                        this.spot = this.pick(); // da kommt er nicht hin: ein anderer Platz
                    }
                }
            } else {
                this.citizen.getNavigation().stop();
                // wer zuschaut, wird angefunkelt – sonst geht der Blick zum Banner, dem Sitz des Herrn
                Player near = this.citizen.level().getNearestPlayer(this.citizen, 16.0);
                if (near != null && !near.isSpectator()) {
                    this.citizen.getLookControl().setLookAt(near, 10.0f, 30.0f);
                } else if (town != null) {
                    BlockPos banner = town.banner();
                    this.citizen.getLookControl().setLookAt(banner.getX() + 0.5, banner.getY() + 1.5, banner.getZ() + 0.5, 10.0f, 30.0f);
                }
            }
            if (--this.shout <= 0) {
                this.shout = 50 + this.citizen.getRandom().nextInt(90);
                this.citizen.playSound(io.github.sirschrolli.kingdomsatwar.registry.ModSounds.humanNo(this.citizen.isFeminine()), 0.9f, this.citizen.getVoicePitch() * (0.9f + this.citizen.getRandom().nextFloat() * 0.2f));
            }
        }

        /** Ein Platz drei bis sechs Blöcke vor dem Stadtbanner – auf der Seite, von der er kommt. */
        private @Nullable BlockPos pick() {
            Town town = this.citizen.town();
            if (town == null || this.citizen.level().dimension() != town.dimension()) {
                return null;
            }
            BlockPos banner = town.banner();
            double dx = this.citizen.getX() - (banner.getX() + 0.5);
            double dz = this.citizen.getZ() - (banner.getZ() + 0.5);
            boolean near = dx * dx + dz * dz < 1.0;
            double from = Math.atan2(dz, dx);
            for (int attempt = 0; attempt < 8; attempt++) {
                double angle = near ? this.citizen.getRandom().nextDouble() * Math.PI * 2.0
                        : from + (this.citizen.getRandom().nextDouble() - 0.5) * 0.8;
                double r = 3.0 + this.citizen.getRandom().nextDouble() * 3.0;
                BlockPos column = banner.offset((int) Math.round(Math.cos(angle) * r), 0, (int) Math.round(Math.sin(angle) * r));
                BlockPos top = this.citizen.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                if (Math.abs(top.getY() - banner.getY()) <= 3) {
                    return top;
                }
            }
            return banner;
        }
    }
}
