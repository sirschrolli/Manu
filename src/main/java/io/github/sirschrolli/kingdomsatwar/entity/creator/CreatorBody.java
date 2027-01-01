package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerMotion;
import io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity.Attack;
import java.util.Locale;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Wo Schrollis Hände, sein Speer und seine Klinge gerade sind (seit 2.0) – auch der Server weiß es: Er liest dieselben Bewegungen wie das Bild
 * ({@code assets/kingdomsatwar/creator/schrolli.moves}), und darum schlägt ein Blitz genau dort ein, wo man die Spitze des Speers sieht, und ein Hieb trifft so weit,
 * wie die Klinge reicht.
 *
 * <p>({@link RulerMotion} liegt bei den Zeichnern, braucht aber nichts, was es nur beim Spieler gibt.)
 */
public final class CreatorBody {
    /** So viele Modelleinheiten hat ein Block bei ihm (er wird doppelt so groß gezeichnet, wie er gebaut ist). */
    public static final float UNITS = 8.0f;
    /** Auf dieser Höhe steht er (Modelleinheiten, y zeigt nach unten). */
    private static final float GROUND = 24.0f;
    /** Die Spitze des Speers, die Spitze der Klinge (in der rechten Faust), die Stelle über der offenen Linken. */
    public static final Vector3f SPEAR_TIP = new Vector3f(0.0f, -45.0f, 0.0f);
    public static final Vector3f BLADE_TIP = new Vector3f(0.0f, -41.0f, 0.0f);
    public static final Vector3f PALM = new Vector3f(0.0f, -3.0f, 0.0f);

    private CreatorBody() {}

    public static RulerMotion motion() {
        return RulerMotion.at("creator/schrolli");
    }

    /** Welche Bewegung zu einer Kunst gehört ({@code null}: keine, er schwebt oder steht). */
    public static @Nullable String clip(Attack attack, boolean truly) {
        return switch (attack) {
            case NONE -> null;
            case STRIKE, SLASHES, DASH -> attack.name().toLowerCase(Locale.ROOT) + (truly ? "2" : "");
            default -> attack.name().toLowerCase(Locale.ROOT);
        };
    }

    /**
     * Eine Stelle an einem Knochen zu einem Augenblick einer Bewegung: nach rechts, nach oben, nach vorn (Blöcke bei Größe 1, von seinen Füßen aus).
     */
    public static Vec3 at(@Nullable String clip, boolean grounded, float time, String bone, Vector3f point) {
        RulerMotion motion = motion();
        RulerMotion.Clip move = clip == null ? null : motion.clip(clip);
        if (move == null) {
            move = motion.clip(grounded ? "steht2" : "steht", "steht");
            time = 0.0f;
        }
        float[] pose = new float[motion.size()];
        move.sample(time, pose);
        Vector3f p = new Vector3f(point);
        Quaternionf turn = new Quaternionf();
        int offsets = motion.bones.length * 4;
        for (int i = motion.bone(bone); i >= 0; i = motion.bones[i].parent()) {
            RulerMotion.Bone b = motion.bones[i];
            turn.set(pose[i * 4], pose[i * 4 + 1], pose[i * 4 + 2], pose[i * 4 + 3]).transform(p).add(b.x(), b.y(), b.z());
            if (b.moved() >= 0) {
                int o = offsets + b.moved() * 3;
                p.add(pose[o], pose[o + 1], pose[o + 2]);
            }
        }
        return new Vec3(-p.x / UNITS, (GROUND - p.y) / UNITS, -p.z / UNITS);
    }
}
