package io.github.sirschrolli.kingdomsatwar.client.beast;

import io.github.sirschrolli.kingdomsatwar.entity.crawl.Surface;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Wie eine Spinne oder Echse gerade auf ihrer Fläche liegt (nur auf dem Bildschirm): Wechselt sie vom Boden an die Wand oder von der Wand an die Decke, dreht sich
 * ihr Leib in wenigen Ticks herum, und ihre Beine greifen nach ({@link SpiderGait}).
 */
public final class SpiderStance {
    private final Quaternionf was = new Quaternionf();
    private final Quaternionf now = new Quaternionf();
    private final Quaternionf goal = new Quaternionf();
    private Vec3 groundWas = Vec3.ZERO;
    private Vec3 groundNow = Vec3.ZERO;
    private Direction face = Direction.DOWN;
    private int turning;
    private boolean known;

    private final Matrix3f frame = new Matrix3f();

    /** Die Achsen zu einer Fläche und einem Winkel: links (x), oben (y), vorn (z). */
    public Quaternionf basis(Direction face, float yaw, Quaternionf dest) {
        Vec3 up = Surface.up(face);
        Vec3 ahead = Surface.forward(face, yaw);
        Vec3 left = up.cross(ahead);
        this.frame.setColumn(0, new Vector3f((float) left.x, (float) left.y, (float) left.z));
        this.frame.setColumn(1, new Vector3f((float) up.x, (float) up.y, (float) up.z));
        this.frame.setColumn(2, new Vector3f((float) ahead.x, (float) ahead.y, (float) ahead.z));
        return dest.setFromNormalized(this.frame);
    }

    public void tick(LivingEntity mob, Direction face) {
        this.was.set(this.now);
        this.groundWas = this.groundNow;
        boolean floor = face == Direction.DOWN;
        this.basis(face, floor ? mob.yBodyRot : mob.getYRot(), this.goal);
        Vec3 ground = floor ? Vec3.ZERO : Surface.ground(face, mob.getBbWidth(), mob.getBbHeight());
        if (!this.known) {
            this.known = true;
            this.now.set(this.goal);
            this.was.set(this.goal);
            this.groundNow = this.groundWas = ground;
        } else {
            if (face != this.face) {
                this.turning = 9;
            }
            if (this.turning > 0 || !floor) {
                float k = this.turning > 0 ? 0.34f : 0.5f;
                this.now.slerp(this.goal, k).normalize();
                this.groundNow = this.groundNow.lerp(ground, k);
                this.turning = Math.max(0, this.turning - 1);
            } else {
                this.now.set(this.goal);
                this.groundNow = ground;
            }
        }
        this.face = face;
    }

    public void reset() {
        this.known = false;
    }

    /** Liegt sie ganz gewöhnlich am Boden? */
    public boolean plain() {
        return this.face == Direction.DOWN && this.turning == 0;
    }

    public Quaternionf basis(float partialTicks, Quaternionf dest) {
        return dest.set(this.was).slerp(this.now, partialTicks).normalize();
    }

    /** Der Punkt der Fläche unter ihrem Leib, vom Ort des Wesens aus. */
    public Vec3 ground(float partialTicks) {
        return this.groundWas.lerp(this.groundNow, partialTicks);
    }

    /** Dasselbe am Ende dieses Ticks. */
    Quaternionf basisNow() {
        return this.now;
    }

    Vec3 groundNow() {
        return this.groundNow;
    }

    static float wrap(float angle) {
        return Mth.wrapDegrees(angle);
    }
}
