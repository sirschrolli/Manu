package io.github.sirschrolli.kingdomsatwar.client.dragon;

import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Fühlt jeden Tick einmal nach, wie hoch der Boden unter den vier Füßen eines Drachen ist: So steht er auch am Hang und auf Stufen mit allen Füßen fest. */
public final class DragonFooting {
    /** Wo seine Füße stehen (Blöcke vom Ort aus, ausgewachsen: zur Seite, nach vorn). */
    private static final float[][] FEET = {{0.64f, 0.92f}, {-0.64f, 0.92f}, {0.60f, -0.88f}, {-0.60f, -0.88f}};
    private static final Map<LivingEntity, DragonFooting> KNOWN = new WeakHashMap<>();

    private int tick = -1;
    private final float[] heights = new float[4];

    private DragonFooting() {}

    /** Trägt die Höhe des Bodens unter jedem Fuß ein (Blöcke über dem Ort des Drachen). */
    public static void fill(float[] out, DragonEntity dragon, float yaw, float scale) {
        fill(out, dragon, dragon.isFlying(), yaw, scale);
    }

    /** Dasselbe für jedes Wesen, das auf solchen Beinen steht (die Boss-Drachen). */
    public static void fill(float[] out, LivingEntity dragon, boolean flying, float yaw, float scale) {
        if (flying || dragon.isPassenger() || !dragon.onGround() || dragon.tickCount < 2) {
            java.util.Arrays.fill(out, 0.0f);
            return;
        }
        DragonFooting footing = KNOWN.computeIfAbsent(dragon, d -> new DragonFooting());
        if (footing.tick != dragon.tickCount) {
            footing.tick = dragon.tickCount;
            float sin = Mth.sin(yaw * Mth.DEG_TO_RAD);
            float cos = Mth.cos(yaw * Mth.DEG_TO_RAD);
            for (int k = 0; k < 4; k++) {
                float side = FEET[k][0] * scale;
                float ahead = FEET[k][1] * scale;
                footing.heights[k] = floor(dragon.level(), dragon.getX() + side * cos - ahead * sin, dragon.getY(), dragon.getZ() + side * sin + ahead * cos, scale);
            }
        }
        System.arraycopy(footing.heights, 0, out, 0, 4);
    }

    private static float floor(Level level, double x, double y, double z, float scale) {
        double above = 1.06 * Math.max(0.5f, Math.min(1.0f, scale));
        double below = 1.4 * scale;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int by = Mth.floor(y + above); by >= Mth.floor(y - below); by--) {
            at.set(Mth.floor(x), by, Mth.floor(z));
            BlockState state = level.getBlockState(at);
            if (state.isAir()) {
                continue;
            }
            VoxelShape shape = state.getCollisionShape(level, at);
            if (shape.isEmpty()) {
                continue;
            }
            double top = by + shape.max(Direction.Axis.Y) - y;
            if (top <= above) {
                return (float) Math.max(top, -below);
            }
        }
        return -0.45f * scale;
    }
}
