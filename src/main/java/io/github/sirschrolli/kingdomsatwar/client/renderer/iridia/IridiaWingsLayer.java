package io.github.sirschrolli.kingdomsatwar.client.renderer.iridia;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModels;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonSkin;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/**
 * Iridias Flügel am Rücken ihres Trägers (2.0): ihre eigenen vier Flügel aus buntem Glas, kleiner. Im Stehen sind sie halb gefaltet und atmen, beim Gehen wippen sie, beim Schleichen legen sie sich
 * zusammen; im Gleitflug gehen sie weit auf, und steigt er, schlagen sie – je steiler, desto schneller.
 */
public class IridiaWingsLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
    /** Wie schnell er gerade steigt (Blöcke je Tick). */
    public static final ContextKey<Float> CLIMB = new ContextKey<>(KingdomsAtWar.id("iridia_wings_climb"));
    private static final RenderType GLASS = RenderTypes.entityTranslucent(KingdomsAtWar.id("textures/entity/beast/iridia_falter_haut.png"));
    private static final RenderType SHINE = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/beast/iridia_falter_haut_glow.png"));
    private static final float D = Mth.DEG_TO_RAD;

    public IridiaWingsLayer(RenderLayerParent<S, M> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poses, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        if (!state.chestEquipment.is(Iridia.WINGS.get()) || state.isInvisible) {
            return;
        }
        // aus dem Stand der Elytren (den Minecraft weich nachführt): 0 im Stehen, 1 im Gleitflug
        float open = Mth.clamp((-state.elytraRotZ - 0.2618f) / (Mth.HALF_PI - 0.2618f), 0.0f, 1.0f);
        open = state.isFallFlying ? Math.max(open, 0.2f) : 0.0f;
        open = open * open * (3.0f - 2.0f * open);
        Float climbs = state.getRenderData(CLIMB);
        float climb = climbs == null ? 0.0f : Mth.clamp(climbs * 1.6f, 0.0f, 1.0f) * open;
        DragonSkin skin = wings(state, open, climb);
        poses.pushPose();
        this.getParentModel().body.translateAndRotate(poses);
        poses.translate(0.0f, 2.4f / 16.0f, 2.3f / 16.0f);
        poses.rotate(Axis.XP.rotationDegrees(-90.0f));
        float size = Mth.lerp(open, 0.150f, 0.200f);
        poses.scale(size, size, size);
        poses.translate(0.0f, 40.0f / 16.0f, 0.0f);
        collector.order(1).submitCustomGeometry(poses, GLASS, (pose, buffer) -> skin.drawEven(pose, buffer, light, OverlayTexture.NO_OVERLAY, -1));
        int shine = Math.round(120.0f + 70.0f * climb);
        collector.order(2).submitCustomGeometry(poses, SHINE, (pose, buffer) -> skin.drawEven(pose, buffer, BeastModels.BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.color(shine, shine, shine, shine)));
        poses.popPose();
    }

    private static DragonSkin wings(HumanoidRenderState state, float open, float climb) {
        BeastShape shape = BeastShape.of("iridia_falter");
        float t = state.ageInTicks;
        float walk = Mth.sin(state.walkAnimationPos * 1.3324f) * state.walkAnimationSpeed;
        float rest = state.isCrouching ? 80.0f : 62.0f + 4.0f * Mth.sin(t * 0.09f) + 7.0f * walk;
        float glide = 10.0f + 5.0f * Mth.sin(t * 0.16f);
        float beat = 12.0f + 52.0f * Mth.cos(t * 0.95f);
        float late = 12.0f + 46.0f * Mth.cos(t * 0.95f - 0.5f);
        float front = Mth.lerp(open, rest, Mth.lerp(climb, glide, beat));
        float hind = Mth.lerp(open, rest - 5.0f, Mth.lerp(climb, glide - 5.0f, late));
        float tip = Mth.lerp(open, 4.0f, Mth.lerp(climb, 7.0f + 3.0f * Mth.sin(t * 0.16f - 0.8f), 22.0f * Mth.cos(t * 0.95f - 1.0f)));
        float sweep = Mth.lerp(open, -8.0f, 8.0f);
        float[] pose = shape.rest();
        for (int s = -1; s <= 1; s += 2) {
            String n = s > 0 ? "l" : "r";
            turn(shape, pose, "vf_" + n, s, front, sweep);
            turn(shape, pose, "hf_" + n, s, hind, sweep * 0.4f);
            turn(shape, pose, "vf2_" + n, s, tip, 0.0f);
            turn(shape, pose, "hf2_" + n, s, tip * 0.8f, 0.0f);
        }
        Matrix3f[] frames = new Matrix3f[shape.bones.length];
        for (int i = 0; i < frames.length; i++) {
            frames[i] = new Matrix3f();
        }
        float[] places = new float[frames.length * 3];
        shape.forward(pose, frames, places);
        return new DragonSkin(shape, frames, places, 0.5f * Mth.sin(t * 0.23f) * open);
    }

    /** Hebt einen Flügel ({@code s}: 1 links, −1 rechts) um {@code raise} Grad und schwenkt ihn um {@code sweep} Grad nach vorn. */
    private static void turn(BeastShape shape, float[] pose, String bone, int s, float raise, float sweep) {
        int o = shape.bone(bone) * BeastShape.STEP;
        if (o < 0) {
            return;
        }
        // (im Modellraum zeigen y und z andersherum als in der Werkstatt, darum die Vorzeichen)
        Quaternionf q = new Quaternionf().rotateY(s * sweep * D).rotateZ(-s * raise * D);
        pose[o] = q.x;
        pose[o + 1] = q.y;
        pose[o + 2] = q.z;
        pose[o + 3] = q.w;
    }
}
