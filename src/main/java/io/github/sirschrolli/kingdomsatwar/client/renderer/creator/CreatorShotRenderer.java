package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorShotEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorShotEntity.Kind;
import io.github.sirschrolli.kingdomsatwar.item.creator.LightBladeItem;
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

/** Was mit der Beute Schrollis geworfen wird (seit 2.0): der Himmelsspeer, der sich um seine Achse dreht, die Lichtsichel, die kleinen Welten der Weltkugel. */
public class CreatorShotRenderer extends EntityRenderer<CreatorShotEntity, CreatorShotRenderer.State> {
    private static final int BRIGHT = 0xF000F0;
    private static final Identifier SPEAR = tex("himmelsspeer");
    private static final Identifier SPEAR_GLOW = tex("himmelsspeer_glow");
    /** Halbmesser der fernen Welten im Netz „planet“ (Modelleinheiten). */
    private static final float PLANET_RADIUS = 11.0f;
    /** Welches Bild eine kleine Welt trägt: Glut, Frost, Sturm, Erde. */
    private static final int[] LOOK = {3, 4, 2, 1};

    public static class State extends EntityRenderState {
        Kind kind = Kind.SPEAR;
        float yaw;
        float pitch;
        float roll;
        boolean back;
    }

    private final CreatorStance spear = new CreatorStance(CreatorShape.of("himmelsspeer"));
    private final CreatorStance planet = new CreatorStance(CreatorShape.of("planet"));
    private final CreatorMesh mesh = new CreatorMesh();

    public CreatorShotRenderer(EntityRendererProvider.Context context) {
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
    protected AABB getBoundingBoxForCulling(CreatorShotEntity entity, float partialTicks) {
        return entity.getBoundingBox().inflate(entity.kind() == Kind.SICKLE ? 3.5 : 2.5);
    }

    @Override
    public void extractRenderState(CreatorShotEntity shot, State state, float partialTicks) {
        super.extractRenderState(shot, state, partialTicks);
        state.kind = shot.kind();
        state.yaw = shot.getYRot(partialTicks);
        state.pitch = shot.getXRot(partialTicks);
        state.roll = shot.roll();
        state.back = shot.back();
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poses, collector, camera);
        float t = state.ageInTicks;
        poses.pushPose();
        if (state.kind.world()) {
            int i = state.kind.ordinal() - Kind.EMBER.ordinal();
            float size = 0.44f * Math.min(1.0f, 0.3f + t * 0.2f);
            DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.GLOW_DISC, size * 3.6f, ARGB.color(150, CreatorShotEntity.COLORS[i]), 0.0f);
            poses.rotate(Axis.YP.rotationDegrees(t * 17.0f));
            poses.rotate(Axis.XP.rotationDegrees(t * 11.0f));
            float unit = size * 8.0f / PLANET_RADIUS;
            poses.scale(unit, unit, unit);
            this.planet.pose(null);
            this.draw(this.planet, poses, collector, tex("planet_" + LOOK[i]), tex("planet_" + LOOK[i] + "_glow"), BRIGHT);
            poses.popPose();
            return;
        }
        poses.rotate(Axis.YP.rotationDegrees(state.yaw));
        poses.rotate(Axis.XP.rotationDegrees(-state.pitch));
        if (state.kind == Kind.SICKLE) {
            poses.rotate(Axis.ZP.rotationDegrees(-state.roll));
            sickle(poses, collector, t);
        } else {
            DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.GLOW_DISC, 1.5f, ARGB.color(120, 0xBFE4FF), 0.0f);
            poses.rotate(Axis.XP.rotationDegrees(-90.0f));                                 // (die Spitze zeigt im Netz nach −y)
            poses.rotate(Axis.YP.rotationDegrees(t * (state.back ? 24.0f : 46.0f)));
            poses.translate(0.0f, 0.6f, 0.0f);
            CreatorWareRenderer.pose("himmelsspeer", this.spear, t * 3.0f, true);
            this.draw(this.spear, poses, collector, SPEAR, SPEAR_GLOW, state.lightCoords);
        }
        poses.popPose();
    }

    private void draw(CreatorStance stance, PoseStack poses, SubmitNodeCollector collector, Identifier body, Identifier glow, int light) {
        collector.submitCustomGeometry(poses, RenderTypes.entityCutout(body), (pose, buffer) -> this.mesh.draw(stance, false, pose, buffer, light, OverlayTexture.NO_OVERLAY, -1));
        collector.order(1).submitCustomGeometry(poses, RenderTypes.eyes(glow), (pose, buffer) -> this.mesh.draw(stance, true, pose, buffer, BRIGHT, OverlayTexture.NO_OVERLAY, -1));
    }

    /** Die Lichtsichel: ein Bogen quer zum Flug (+z), die Schneide vorn weiß, nach hinten golden auslaufend; darunter ein weiter Schein. */
    private static void sickle(PoseStack poses, SubmitNodeCollector collector, float t) {
        float grow = Math.min(1.0f, 0.55f + t * 0.12f);
        float fade = Math.min(1.0f, 0.4f + t * 0.3f) * Mth.clamp((19.0f - t) / 5.0f, 0.0f, 1.0f);
        float half = LightBladeItem.SICKLE_WIDTH * 0.5f * grow;
        collector.order(3).submitCustomGeometry(poses, RenderTypes.lightning(), (pose, buffer) -> {
            band(pose, buffer, half, 0.30f, 1.55f, 0.0f, ARGB.color(Math.round(130 * fade), 0xFFC860), ARGB.color(0, 0xFFB040));
            band(pose, buffer, half, 0.16f, 0.62f, 0.02f, ARGB.color(Math.round(230 * fade), 0xFFE8A0), ARGB.color(0, 0xFFD060));
            band(pose, buffer, half, 0.05f, 0.24f, 0.04f, ARGB.color(Math.round(255 * fade), 0xFFFFFF), ARGB.color(Math.round(120 * fade), 0xFFF4C8));
            // die Schneide hat auch eine Höhe: So sieht man sie auch genau von der Seite
            fin(pose, buffer, half, 0.13f, ARGB.color(Math.round(200 * fade), 0xFFF4C8));
        });
    }

    private static final int STEPS = 18;

    /** Der Rand der Sichel: {@code a} von −1 bis 1. */
    private static float[] edge(float half, float a, float ahead) {
        float w = a * 1.32f;
        return new float[] {Mth.sin(w) * half / Mth.sin(1.32f), (Mth.cos(w) - 0.55f) * half * 0.95f + ahead};
    }

    private static void band(PoseStack.Pose pose, VertexConsumer buffer, float half, float ahead, float thick, float lift, int front, int back) {
        for (int i = 0; i < STEPS; i++) {
            float a0 = i * 2.0f / STEPS - 1.0f;
            float a1 = (i + 1) * 2.0f / STEPS - 1.0f;
            float[] p = edge(half, a0, ahead);
            float[] q = edge(half, a1, ahead);
            // zu den Spitzen hin läuft sie aus
            float k0 = thick * (1.0f - a0 * a0);
            float k1 = thick * (1.0f - a1 * a1);
            for (int side = -1; side <= 1; side += 2) {
                float y = lift * side;
                if (side > 0) {
                    vertex(pose, buffer, p[0], y, p[1], front);
                    vertex(pose, buffer, q[0], y, q[1], front);
                    vertex(pose, buffer, q[0] * 0.97f, y, q[1] - k1, back);
                    vertex(pose, buffer, p[0] * 0.97f, y, p[1] - k0, back);
                } else {
                    vertex(pose, buffer, p[0] * 0.97f, y, p[1] - k0, back);
                    vertex(pose, buffer, q[0] * 0.97f, y, q[1] - k1, back);
                    vertex(pose, buffer, q[0], y, q[1], front);
                    vertex(pose, buffer, p[0], y, p[1], front);
                }
            }
        }
    }

    private static void fin(PoseStack.Pose pose, VertexConsumer buffer, float half, float tall, int color) {
        int clear = color & 0xFFFFFF;
        for (int i = 0; i < STEPS; i++) {
            float a0 = i * 2.0f / STEPS - 1.0f;
            float a1 = (i + 1) * 2.0f / STEPS - 1.0f;
            float[] p = edge(half, a0, 0.05f);
            float[] q = edge(half, a1, 0.05f);
            float h0 = tall * (1.0f - a0 * a0);
            float h1 = tall * (1.0f - a1 * a1);
            for (int side = -1; side <= 1; side += 2) {
                vertex(pose, buffer, p[0], 0.0f, p[1], color);
                vertex(pose, buffer, q[0], 0.0f, q[1], color);
                vertex(pose, buffer, q[0], h1 * side, q[1], clear);
                vertex(pose, buffer, p[0], h0 * side, p[1], clear);
                vertex(pose, buffer, p[0], h0 * side, p[1], clear);
                vertex(pose, buffer, q[0], h1 * side, q[1], clear);
                vertex(pose, buffer, q[0], 0.0f, q[1], color);
                vertex(pose, buffer, p[0], 0.0f, p[1], color);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, int color) {
        buffer.addVertex(pose, x, y, z).setColor(color);
    }
}
