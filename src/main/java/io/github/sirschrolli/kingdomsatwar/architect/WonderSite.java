package io.github.sirschrolli.kingdomsatwar.architect;

import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/** Ein Wunder, das irgendwo in der Welt steht (seit 2.0): rechnet zwischen seiner Zeichnung ({@code tools/schoepfung/wunder_*.py}) und der Welt hin und her. */
public record WonderSite(Town.Building building) {
    private String plan() {
        String id = WonderPlans.id(this.building.type());
        if (id == null) {
            throw new IllegalStateException("Kein Wunder: " + this.building.type());
        }
        return id;
    }

    /** Eine Stelle der Zeichnung in der Welt. */
    public BlockPos block(int x, int y, int z) {
        return Blueprint.world(this.building.origin(), this.building.rotation(), WonderPlans.local(this.plan(), x, y, z));
    }

    /** Dasselbe auf den Punkt genau ({@code 0/0/0} ist die Mitte des Blocks 0/0, unten). */
    public Vec3 at(double x, double y, double z) {
        Vec3 off = turn(this.building.rotation(), x, z);
        BlockPos middle = this.block(0, 0, 0);
        return new Vec3(middle.getX() + 0.5 + off.x, middle.getY() + y, middle.getZ() + 0.5 + off.z);
    }

    public Vec3 at(Vec3 local) {
        return this.at(local.x, local.y, local.z);
    }

    /** Von der Welt zurück in die Zeichnung. */
    public Vec3 from(Vec3 world) {
        BlockPos middle = this.block(0, 0, 0);
        Vec3 off = turn(back(this.building.rotation()), world.x - middle.getX() - 0.5, world.z - middle.getZ() - 0.5);
        return new Vec3(off.x, world.y - middle.getY(), off.z);
    }

    /** Wohin eine Blickrichtung der Zeichnung in der Welt zeigt. */
    public float yaw(float yaw) {
        return Mth.wrapDegrees(yaw + 90.0f * quarters(this.building.rotation()));
    }

    private static Rotation back(Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> rotation;
        };
    }

    public static int quarters(Rotation rotation) {
        return switch (rotation) {
            case NONE -> 0;
            case CLOCKWISE_90 -> 1;
            case CLOCKWISE_180 -> 2;
            case COUNTERCLOCKWISE_90 -> 3;
        };
    }

    public static Vec3 turn(Rotation rotation, double x, double z) {
        return switch (rotation) {
            case NONE -> new Vec3(x, 0.0, z);
            case CLOCKWISE_90 -> new Vec3(-z, 0.0, x);
            case CLOCKWISE_180 -> new Vec3(-x, 0.0, -z);
            case COUNTERCLOCKWISE_90 -> new Vec3(z, 0.0, -x);
        };
    }
}
