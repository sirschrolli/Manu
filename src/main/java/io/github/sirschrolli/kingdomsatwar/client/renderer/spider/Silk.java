package io.github.sirschrolli.kingdomsatwar.client.renderer.spider;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Zeichnet Spinnenseide (seit 2.0): Fäden und Netze; gemalt in tools/wesen/seide.py. */
public final class Silk {
    public static final RenderType THREAD = type("faden");
    public static final RenderType WEB = type("netz");
    public static final RenderType RAGS = type("fetzen");
    public static final RenderType BALL = type("ball");
    public static final RenderType SHROUD = type("gespinst");
    /** Dick gewickelt: das Gespinst um einen, der ganz eingesponnen ist. */
    public static final RenderType COCOON = type("kokon");
    /** Daran lassen sich die Geckos herab. */
    public static final RenderType VINE = type("ranke");

    private Silk() {}

    private static RenderType type(String name) {
        return RenderTypes.entityTranslucent(KingdomsAtWar.id("textures/entity/seide/" + name + ".png"));
    }

    /**
     * Ein Faden von {@code a} nach {@code b} (vom Ort des Wesens aus): zwei gekreuzte Bänder, damit man ihn von jeder Seite sieht.
     *
     * @param sway wie weit er in der Mitte zur Seite schwingt
     */
    public static void thread(PoseStack poses, SubmitNodeCollector collector, Vec3 a, Vec3 b, float width, float sway, int light) {
        collector.submitCustomGeometry(poses, THREAD, (pose, buffer) -> strand(pose, buffer, a, b, width, sway, light));
    }

    /** Eine Ranke statt eines Fadens (Geckos und Echsen). */
    public static void vine(PoseStack poses, SubmitNodeCollector collector, Vec3 a, Vec3 b, float width, float sway, int light) {
        collector.submitCustomGeometry(poses, VINE, (pose, buffer) -> strand(pose, buffer, a, b, width, sway, light));
    }

    /** Dasselbe in ein schon offenes Bild von {@link #THREAD}. */
    public static void strand(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, float width, float sway, int light) {
        Vector3f from = a.toVector3f();
        Vector3f way = b.toVector3f().sub(from);
        float length = way.length();
        if (length < 1.0e-3f) {
            return;
        }
        Vector3f side = Math.abs(way.y) > length * 0.9f ? new Vector3f(1.0f, 0.0f, 0.0f) : new Vector3f(0.0f, 1.0f, 0.0f);
        side.cross(way).normalize();
        Vector3f other = new Vector3f(way).cross(side).normalize();
        int steps = Mth.clamp(Mth.ceil(length / 0.6f), 1, 40);
        Vector3f last = new Vector3f(from);
        for (int i = 1; i <= steps; i++) {
            float t = i / (float) steps;
            Vector3f next = new Vector3f(way).mul(t).add(from).fma(sway * Mth.sin(t * Mth.PI), side);
            band(pose, buffer, last, next, side, width, light);
            band(pose, buffer, last, next, other, width, light);
            last = next;
        }
    }

    /**
     * Das Licht meint es nur mit der Vorderseite einer Fläche gut, ihre Rückseite liegt im Dunkeln. Seide ist aber von beiden Seiten hell:
     * {@code true}, wenn man diese Fläche von hinten sieht und sie deshalb andersherum gezeichnet werden muss.
     *
     * @param middle ein Punkt auf der Fläche
     * @param front  wohin ihre Vorderseite zeigt
     */
    static boolean behind(PoseStack.Pose pose, Vector3f middle, Vector3f front) {
        return pose.pose().transformPosition(middle).dot(pose.pose().transformDirection(front)) > 0.0f;
    }

    private static void band(PoseStack.Pose pose, VertexConsumer buffer, Vector3f a, Vector3f b, Vector3f side, float width, int light) {
        boolean behind = behind(pose, new Vector3f(a).add(b).mul(0.5f), new Vector3f(side).cross(b.x - a.x, b.y - a.y, b.z - a.z));
        float x = side.x * (behind ? -width : width);
        float y = side.y * (behind ? -width : width);
        float z = side.z * (behind ? -width : width);
        vertex(pose, buffer, a.x - x, a.y - y, a.z - z, 0.0f, 0.0f, light, -1);
        vertex(pose, buffer, a.x + x, a.y + y, a.z + z, 1.0f, 0.0f, light, -1);
        vertex(pose, buffer, b.x + x, b.y + y, b.z + z, 1.0f, 1.0f, light, -1);
        vertex(pose, buffer, b.x - x, b.y - y, b.z - z, 0.0f, 1.0f, light, -1);
    }

    static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int light, int color) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 1.0f, 0.0f);
    }
}
