package io.github.sirschrolli.kingdomsatwar.entity;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;

/**
 * Seit 1.0 Beta 13 (beim Testen gemeldet): Bürger und Dorfbewohner öffnen Zauntore – wie Holztüren. Ihre Wegsuche nimmt ein
 * geschlossenes Zauntor wie eine geschlossene Holztür (man kann hindurch, wenn man sie öffnet), und {@link OpenGoal} öffnet es,
 * sobald der Bewohner davorsteht, und schließt es hinter ihm wieder.
 */
public final class FenceGates {
    private FenceGates() {}

    /** Wegsuche zu Fuß, die Zauntore öffnen kann (wenn sie Türen öffnen darf). */
    public static final class Navigation extends GroundPathNavigation {
        public Navigation(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            this.nodeEvaluator = new Evaluator();
            return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
        }
    }

    /** Ein geschlossenes Zauntor zählt als geschlossene Holztür (und wird damit für den, der Türen öffnet, begehbar). */
    static final class Evaluator extends WalkNodeEvaluator {
        @Override
        public PathType getPathType(PathfindingContext context, int x, int y, int z) {
            // nur wo die Wegsuche einen Zaun meldet, nachsehen, ob es ein geschlossenes Tor ist (seit 1.0 Beta 16 – sonst
            // fragte jede Stelle der Wegsuche den Block zweimal ab)
            PathType type = super.getPathType(context, x, y, z);
            if (type == PathType.FENCE && this.canOpenDoors()) {
                BlockState state = context.getBlockState(new BlockPos(x, y, z));
                if (state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN)) {
                    return PathType.DOOR_WOOD_CLOSED;
                }
            }
            return type;
        }
    }

    /** Ist hier ein Zauntor? */
    public static boolean isGate(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof FenceGateBlock;
    }

    /** Öffnet oder schließt das Zauntor (mit Klang, wie von Hand). */
    public static void setOpen(LivingEntity who, BlockPos pos, boolean open) {
        Level level = who.level();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof FenceGateBlock) || state.getValue(FenceGateBlock.OPEN) == open) {
            return;
        }
        level.setBlock(pos, state.setValue(FenceGateBlock.OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        level.playSound(null, pos, open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE, SoundSource.BLOCKS, 1.0f,
                level.getRandom().nextFloat() * 0.1f + 0.9f);
        level.gameEvent(who, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
    }

    /**
     * Steht der Bewohner vor einem Zauntor auf seinem Weg, öffnet er es; ist er hindurch (oder nach drei Sekunden), schließt er
     * es wieder – aber nur ein Tor, das er selbst geöffnet hat, und nie, solange jemand darin steht.
     */
    public static final class OpenGoal extends Goal {
        private final Mob mob;
        private BlockPos gate = BlockPos.ZERO;
        private boolean opened;
        private boolean passed;
        private float dirX;
        private float dirZ;
        private int forget;

        public OpenGoal(Mob mob) {
            this.mob = mob;
            this.setFlags(EnumSet.noneOf(Flag.class));
        }

        @Override
        public boolean canUse() {
            if (!this.mob.horizontalCollision) {
                return false;
            }
            Path path = this.mob.getNavigation().getPath();
            if (path == null || path.isDone()) {
                return false;
            }
            Level level = this.mob.level();
            for (int i = 0; i < Math.min(path.getNextNodeIndex() + 2, path.getNodeCount()); i++) {
                Node node = path.getNode(i);
                BlockPos pos = new BlockPos(node.x, node.y, node.z);
                if (this.mob.distanceToSqr(pos.getX() + 0.5, this.mob.getY(), pos.getZ() + 0.5) <= 2.25 && isGate(level, pos)) {
                    this.gate = pos;
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return this.forget > 0 && !this.passed && isGate(this.mob.level(), this.gate);
        }

        @Override
        public void start() {
            this.passed = false;
            this.forget = 60;
            this.dirX = (float) (this.gate.getX() + 0.5 - this.mob.getX());
            this.dirZ = (float) (this.gate.getZ() + 0.5 - this.mob.getZ());
            BlockState state = this.mob.level().getBlockState(this.gate);
            this.opened = state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN);
            setOpen(this.mob, this.gate, true);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.forget--;
            float x = (float) (this.gate.getX() + 0.5 - this.mob.getX());
            float z = (float) (this.gate.getZ() + 0.5 - this.mob.getZ());
            // auf der anderen Seite: die Richtung zum Tor hat sich umgedreht – und er steht nicht mehr darin
            if (this.dirX * x + this.dirZ * z < 0.0f && !this.mob.getBoundingBox().intersects(new AABB(this.gate))) {
                this.passed = true;
            }
        }

        @Override
        public void stop() {
            if (this.opened && this.mob.level().getEntitiesOfClass(LivingEntity.class, new AABB(this.gate)).isEmpty()) {
                setOpen(this.mob, this.gate, false);
            }
            this.opened = false;
        }
    }
}
