package io.github.sirschrolli.kingdomsatwar.entity.crawl;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Wie ein krabbelndes Wesen auf seiner Fläche ausgerichtet ist (seit 2.0): {@code face} zeigt vom Wesen zu der Fläche, an der es sich hält (unten: Boden, oben:
 * Decke, sonst eine Wand). Sein Blickwinkel (yaw) dreht es auf dieser Fläche: am Boden und an der Decke wie gewohnt, an der Wand heißt 0 nach oben.
 */
public final class Surface {
    private Surface() {}

    /** Wohin sein Rücken zeigt. */
    public static Vec3 up(Direction face) {
        return new Vec3(-face.getStepX(), -face.getStepY(), -face.getStepZ());
    }

    /** Die Richtung, in die es auf dieser Fläche mit diesem Winkel schaut. */
    public static Vec3 forward(Direction face, float yaw) {
        float r = yaw * Mth.DEG_TO_RAD;
        if (face.getAxis() == Direction.Axis.Y) {
            return new Vec3(-Mth.sin(r), 0.0, Mth.cos(r));
        }
        Vec3 side = up(face).cross(new Vec3(0.0, 1.0, 0.0));
        return new Vec3(side.x * Mth.sin(r), Mth.cos(r), side.z * Mth.sin(r));
    }

    /** Der Winkel zu einer Richtung auf dieser Fläche. */
    public static float yaw(Direction face, Vec3 way) {
        if (face.getAxis() == Direction.Axis.Y) {
            return (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG);
        }
        Vec3 side = up(face).cross(new Vec3(0.0, 1.0, 0.0));
        return (float) (Mth.atan2(way.dot(side), way.y) * Mth.RAD_TO_DEG);
    }

    /** So weit ist es von der Mitte eines Körpers mit dieser Breite und Höhe bis zu der Fläche. */
    public static double reach(Direction face, double width, double height) {
        return face.getAxis() == Direction.Axis.Y ? height / 2.0 : width / 2.0;
    }

    /** Der Punkt der Fläche unter dem Leib, vom Ort des Wesens (Mitte seiner Unterseite) aus gesehen. */
    public static Vec3 ground(Direction face, double width, double height) {
        double r = reach(face, width, height);
        return new Vec3(face.getStepX() * r, height / 2.0 + face.getStepY() * r, face.getStepZ() * r);
    }
}
