package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastView;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorColossusEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Zeichnet und bewegt die Kolosse (seit 2.0, {@link CreatorColossusEntity}; geformt in tools/entitygen/rulers/koloss.py). Bewegt wird nur das Schwert, der Rumpf und der Kopf; die Arme
 * folgen: Je zwei Gelenke legen beide Fäuste an den Griff.
 */
public class CreatorColossusRenderer extends EntityRenderer<CreatorColossusEntity, CreatorColossusRenderer.State> {
    private static final int BRIGHT = 0xF000F0;
    private static final Vector3f HIP = new Vector3f(0.0f, -36.0f, 0.0f);
    private static final Vector3f SHOULDER = new Vector3f(14.0f, -17.0f, 1.0f);
    private static final float UPPER = 14.0f;
    private static final float LOWER = 13.0f;
    private static final float[] TIMES = {0.0f, CreatorColossusEntity.WAKE, CreatorColossusEntity.RAISED, CreatorColossusEntity.FALL, CreatorColossusEntity.IMPACT,
            CreatorColossusEntity.IMPACT + 5.0f, CreatorColossusEntity.LIFT, CreatorColossusEntity.LIFT + 20.0f, CreatorColossusEntity.STILL};
    /** Je Zeitpunkt: Griff (x, y, z), Klinge (x, y, z), Rumpf (vor, drehen), Kopf (vor), wie weit die Schwingen offen sind, wie sehr er sich gewendet hat. */
    private static final float[][] KEYS = {
            {0.0f, -46.0f, -15.0f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f},
            {0.0f, -48.0f, -15.5f, 0.0f, 1.0f, -0.10f, -3.0f, 0.0f, -8.0f, 0.35f, 0.25f},
            {2.0f, -76.0f, -3.0f, 0.12f, -0.94f, 0.34f, -12.0f, 8.0f, 10.0f, 1.0f, 1.0f},
            {2.0f, -78.0f, 2.0f, 0.10f, -0.70f, 0.72f, -19.0f, 10.0f, 16.0f, 1.0f, 1.0f},
            {0.0f, -33.0f, -33.0f, 0.0f, 0.60f, -0.80f, 46.0f, 0.0f, -22.0f, 0.55f, 1.0f},
            {0.0f, -34.5f, -33.0f, 0.0f, 0.575f, -0.82f, 44.0f, 0.0f, -22.0f, 0.60f, 1.0f},
            {0.0f, -34.0f, -33.0f, 0.0f, 0.59f, -0.81f, 45.0f, 0.0f, -18.0f, 0.50f, 1.0f},
            {0.0f, -52.0f, -24.0f, 0.0f, 0.72f, -0.70f, 12.0f, 0.0f, -4.0f, 0.30f, 0.45f},
            {0.0f, -46.0f, -15.0f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f}};

    public static class State extends EntityRenderState {
        int form = 1;
        float yaw;
        float awake;
        @Nullable CreatorStance stance;
    }

    private static final class Body {
        final CreatorStance stance = new CreatorStance(CreatorShape.of("koloss"));
        final Quaternionf[] turns = new Quaternionf[this.stance.shape.bones.length];
        final Vector3f sword = new Vector3f();

        Body() {
            for (int i = 0; i < this.turns.length; i++) {
                this.turns[i] = new Quaternionf();
            }
        }
    }

    private final Map<CreatorColossusEntity, Body> bodies = new WeakHashMap<>();
    private final CreatorMesh mesh = new CreatorMesh();

    public CreatorColossusRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    private static Identifier tex(String name) {
        return KingdomsAtWar.id("textures/entity/creator/" + name + ".png");
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(CreatorColossusEntity entity, float partialTicks) {
        return entity.getBoundingBox().inflate(48.0, 4.0, 48.0).expandTowards(0.0, 80.0, 0.0);
    }

    @Override
    public void extractRenderState(CreatorColossusEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        float t = entity.resting() ? 0.0f : Math.min(CreatorColossusEntity.STILL, entity.act() + partialTicks);
        float[] key = key(t);
        state.form = entity.form();
        // halb wendet sich der ganze Leib, halb der Rumpf
        float turned = entity.aim() * key[10];
        state.yaw = entity.getYRot() + turned * 0.62f;
        state.awake = Mth.clamp(t / 12.0f, 0.0f, 1.0f) * Mth.clamp((CreatorColossusEntity.STILL - t) / 24.0f, 0.0f, 1.0f);
        Body body = this.bodies.computeIfAbsent(entity, e -> new Body());
        pose(body, key, turned * 0.38f * Mth.DEG_TO_RAD, state.ageInTicks);
        CreatorStance stance = body.stance;
        stance.form = state.form;
        stance.cull = BeastView.culls();
        state.stance = stance;
    }

    /** Die Haltung zu einem Augenblick, zwischen den Stützen weich; der Fall selbst beschleunigt. */
    private static float[] key(float t) {
        int i = 0;
        while (i < TIMES.length - 2 && t >= TIMES[i + 1]) {
            i++;
        }
        float u = Mth.clamp((t - TIMES[i]) / (TIMES[i + 1] - TIMES[i]), 0.0f, 1.0f);
        u = TIMES[i] == CreatorColossusEntity.FALL ? u * u * u : u * u * (3.0f - 2.0f * u);
        float[] out = new float[KEYS[0].length];
        for (int k = 0; k < out.length; k++) {
            out[k] = Mth.lerp(u, KEYS[i][k], KEYS[i + 1][k]);
        }
        return out;
    }

    private static void pose(Body body, float[] key, float aside, float age) {
        CreatorShape shape = body.stance.shape;
        // alles, was sich dreht, dreht sich um die Hüfte zur Seite
        Quaternionf side = new Quaternionf().rotationY(aside);
        Vector3f grip = side.transform(new Vector3f(key[0], key[1], key[2]));
        Vector3f along = side.transform(new Vector3f(key[3], key[4], key[5])).normalize();
        Vector3f flat = side.transform(new Vector3f(1.0f, 0.0f, 0.0f));
        Vector3f x = new Vector3f(flat).sub(new Vector3f(along).mul(flat.dot(along))).normalize();
        Matrix3f blade = new Matrix3f(x, along, new Vector3f(x).cross(along));
        body.sword.set(grip).sub(0.0f, -46.0f, -15.0f);
        body.turns[shape.bone("schwert")].setFromNormalized(blade);

        Quaternionf chest = new Quaternionf().rotationY(aside + key[7] * Mth.DEG_TO_RAD).rotateX(key[6] * Mth.DEG_TO_RAD);
        body.turns[shape.bone("brust")].set(chest);
        body.turns[shape.bone("kopf")].rotationX(key[8] * Mth.DEG_TO_RAD);
        Quaternionf back = new Quaternionf(chest).conjugate();
        for (int s = -1; s <= 1; s += 2) {
            String e = s > 0 ? "l" : "r";
            Vector3f shoulder = new Vector3f(SHOULDER).mul(s, 1.0f, 1.0f);
            Vector3f want = new Vector3f(along).mul(s > 0 ? -2.4f : 2.4f).add(grip).sub(HIP);
            back.transform(want);
            arm(shoulder, want, new Vector3f(s * 0.8f, 0.5f, 0.6f), body.turns[shape.bone("ober_" + e)], body.turns[shape.bone("unter_" + e)]);
            float open = key[9];
            body.turns[shape.bone("schwinge_" + e)].rotationZ(s * -24.0f * open * Mth.DEG_TO_RAD).rotateY(s * (18.0f + 30.0f * open + 1.2f * Mth.sin(age * 0.05f) * open) * Mth.DEG_TO_RAD);
        }
        body.stance.pose((bone, name, turn, place) -> {
            if (name.equals("becken")) {
                return 1.0f;
            }
            turn.set(body.turns[bone]);
            if (name.equals("schwert")) {
                place.add(body.sword);
            }
            return 1.0f;
        });
    }

    /** Ober- und Unterarm so gedreht, dass die Faust am Ziel liegt; der Ellbogen weicht nach {@code out} aus. */
    private static void arm(Vector3f shoulder, Vector3f want, Vector3f out, Quaternionf upper, Quaternionf lower) {
        Vector3f d = new Vector3f(want).sub(shoulder);
        float far = Math.min(d.length(), (UPPER + LOWER) * 0.998f);
        Vector3f n = new Vector3f(d).normalize();
        float c = Mth.clamp((UPPER * UPPER + far * far - LOWER * LOWER) / (2.0f * UPPER * far), -1.0f, 1.0f);
        Vector3f h = new Vector3f(out).sub(new Vector3f(n).mul(out.dot(n))).normalize();
        Vector3f first = new Vector3f(n).mul(UPPER * c).add(new Vector3f(h).mul(UPPER * (float) Math.sqrt(1.0f - c * c)));
        Vector3f second = new Vector3f(d).sub(first);
        Matrix3f a = along(first, h);
        Matrix3f b = along(second, h);
        upper.setFromNormalized(a);
        lower.setFromNormalized(a.transpose(new Matrix3f()).mul(b));
    }

    private static Matrix3f along(Vector3f way, Vector3f hint) {
        Vector3f y = new Vector3f(way).normalize();
        Vector3f z = new Vector3f(hint).sub(new Vector3f(y).mul(hint.dot(y))).normalize();
        return new Matrix3f(new Vector3f(y).cross(z), y, z);
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poses, collector, camera);
        CreatorStance stance = state.stance;
        if (stance == null) {
            return;
        }
        poses.pushPose();
        poses.rotate(Axis.YP.rotationDegrees(-state.yaw));
        poses.rotate(Axis.XP.rotationDegrees(180.0f));
        float scale = CreatorColossusEntity.UNIT * 16.0f;
        poses.scale(scale, scale, scale);
        int light = state.lightCoords;
        collector.submitCustomGeometry(poses, RenderTypes.entityCutoutCull(tex("koloss_" + state.form)),
                (pose, buffer) -> this.mesh.draw(stance, false, pose, buffer, light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF));
        // die Augen glimmen immer ein wenig; erwacht er, glühen auch alle Risse
        float glow = Math.max(0.10f + 0.04f * Mth.sin(state.ageInTicks * 0.03f), state.awake * (0.88f + 0.12f * Mth.sin(state.ageInTicks * 0.45f)));
        collector.order(1).submitCustomGeometry(poses, RenderTypes.eyes(tex("koloss_" + state.form + "_glow")),
                (pose, buffer) -> this.mesh.draw(stance, true, pose, buffer, BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.color(Math.round(255.0f * glow), 0xFFFFFF)));
        poses.popPose();
    }
}
