package io.github.sirschrolli.kingdomsatwar.client.renderer.creeper;

import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.Aftermath;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Was ein Kriecher zurücklässt: Jedes Stück wächst für sich aus dem Boden – und steht auf ihm, auch wo er uneben ist. */
public class AftermathRenderer extends ThingRenderer<Aftermath> {
    /** So weit (Blöcke) hinauf und hinunter sucht jedes Stück nach seinem Boden. */
    private static final int SEARCH = 2;
    /** Steht nirgends in der Nähe Boden, bleibt das Stück fort. */
    private static final float NOWHERE = Float.NaN;

    private record Ground(int until, float[] heights) {}

    private final Map<Aftermath, Ground> grounds = new WeakHashMap<>();

    public AftermathRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void show(Aftermath field, ThingState state, float age, float partialTicks) {
        BeastPose pose = pose("feld_" + field.look().id());
        float left = field.life() - age;
        if (age < Aftermath.GROWS) {
            pose.play("wachsen", age);
        } else if (left < Aftermath.FADES) {
            pose.play("vergehen", Aftermath.FADES - left);
        } else {
            pose.play("ruhe", age);
        }
        state.pose = pose;
        state.size = field.size();
        this.settle(field, pose, state.size);
    }

    /** Setzt jedes Stück auf den Boden unter ihm. */
    private void settle(Aftermath field, BeastPose pose, float size) {
        Ground ground = this.grounds.get(field);
        if (ground == null || field.tickCount >= ground.until()) {
            ground = new Ground(field.tickCount + 40, heights(field, pose.shape, size));
            this.grounds.put(field, ground);
        }
        for (int i = 0; i < ground.heights().length; i++) {
            int o = i * BeastShape.STEP;
            float height = ground.heights()[i];
            if (Float.isNaN(height)) {
                pose.bones[o + 7] = pose.bones[o + 8] = pose.bones[o + 9] = 0.0f;
            } else {
                pose.bones[o + 5] -= height * 16.0f / size;
            }
        }
    }

    private static float[] heights(Aftermath field, BeastShape shape, float size) {
        float[] out = new float[shape.bones.length];
        float turn = (180.0f - field.getYRot()) * Mth.DEG_TO_RAD;
        float cos = Mth.cos(turn);
        float sin = Mth.sin(turn);
        for (int i = 0; i < out.length; i++) {
            BeastShape.Bone bone = shape.bones[i];
            if (bone.parent() >= 0 || shape.name.equals("feld_leere")) {
                continue;                                                              // (Splitter und Riss schweben)
            }
            float mx = -bone.x() / 16.0f * size;
            float mz = bone.z() / 16.0f * size;
            out[i] = floor(field.level(), field.getX() + mx * cos + mz * sin, field.getY(), field.getZ() - mx * sin + mz * cos);
        }
        return out;
    }

    /** Wie viel höher oder tiefer der Boden dort liegt. */
    private static float floor(Level level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(x, y + 0.01, z).mutable();
        pos.move(Direction.UP, SEARCH - 1);
        for (int i = 0; i < SEARCH * 2; i++) {
            BlockState state = level.getBlockState(pos);
            if (!state.getCollisionShape(level, pos).isEmpty()) {
                double top = pos.getY() + state.getCollisionShape(level, pos).max(Direction.Axis.Y);
                boolean open = level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
                return open && top - y < 1.3 ? (float) (top - y) : NOWHERE;
            }
            pos.move(Direction.DOWN);
        }
        return NOWHERE;
    }

    @Override
    protected AABB getBoundingBoxForCulling(Aftermath field, float partialTicks) {
        return super.getBoundingBoxForCulling(field, partialTicks).inflate(Aftermath.RADIUS * field.size(), 1.5, Aftermath.RADIUS * field.size());
    }
}
