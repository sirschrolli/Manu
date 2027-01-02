package io.github.sirschrolli.kingdomsatwar.client.renderer.iridia;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModels;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastState;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonSkin;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Die Schuppenklinge in der Hand: Griff, Mähne und Fassung als geformtes Netz, darin die Scheibe aus buntem Glas, durch die man hindurchsieht. Die Mitte ist die Faust, die Spitze zeigt nach oben. */
public final class ScaleBladeRenderer implements NoDataSpecialModelRenderer {
    private final BeastShape shape = BeastShape.of("iridia_klinge");
    private final BeastState state = new BeastState();
    private final BeastModels<BeastState> models = new BeastModels<>(s -> s.pose);
    private final DragonSkin glass;
    private final RenderType body;
    private final RenderType shine;

    ScaleBladeRenderer() {
        this.state.pose = new BeastPose(this.shape);
        Matrix3f[] frames = new Matrix3f[this.shape.bones.length];
        for (int i = 0; i < frames.length; i++) {
            frames[i] = new Matrix3f();
        }
        float[] places = new float[frames.length * 3];
        this.shape.forward(this.shape.rest(), frames, places);
        this.glass = new DragonSkin(this.shape, frames, places, 0.0f);
        this.body = RenderTypes.entityTranslucent(this.shape.skinTexture(false));
        this.shine = RenderTypes.eyes(this.shape.skinTexture(true));
    }

    @Override
    public void submit(PoseStack poses, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        Minecraft minecraft = Minecraft.getInstance();
        float t = (minecraft.level == null ? 0L : minecraft.level.getGameTime() % 24000L) + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        this.state.pose.glow = 0.85f + 0.15f * Mth.sin(t * 0.11f);
        poses.pushPose();
        poses.translate(0.5f, 0.5f, 0.5f);
        poses.rotate(new Quaternionf().rotationX(Mth.PI));                                // (im Netz zeigt y nach unten)
        this.models.submit(this.state, poses, collector, light, overlay, -1);
        collector.order(1).submitCustomGeometry(poses, this.body, (pose, buffer) -> this.glass.drawEven(pose, buffer, light, overlay, -1));
        int a = Math.round(150.0f + 40.0f * Mth.sin(t * 0.11f));
        collector.order(2).submitCustomGeometry(poses, this.shine, (pose, buffer) -> this.glass.drawEven(pose, buffer, BeastModels.BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.color(a, a, a, a)));
        poses.popPose();
    }

    /** Die Ecken der Klinge und des Griffs: Daran misst man, wo Griff, Spitze und Schneide liegen (siehe HeldGrip). */
    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        for (float[][] bone : this.shape.details[this.shape.details.length - 1].quads()) {
            for (int side = 0; side < bone.length; side++) {
                float[] q = bone[side];
                int axis = side >> 1;
                for (int i = 0; i < q.length; i += 9) {
                    for (int corner = 0; corner < 2; corner++) {
                        float a = q[i + 1] + (corner == 0 ? 0.0f : q[i + 3]);
                        float b = q[i + 2] + (corner == 0 ? 0.0f : q[i + 4]);
                        float x = axis == 0 ? q[i] : a;
                        float y = axis == 0 ? a : axis == 1 ? q[i] : b;
                        float z = axis == 2 ? q[i] : b;
                        output.accept(new Vector3f(0.5f + x, 0.5f - y, 0.5f - z));
                    }
                }
            }
        }
        this.glass.each((x, y, z) -> output.accept(new Vector3f(0.5f + x, 0.5f - y, 0.5f - z)));
    }

    public record Unbaked() implements NoDataSpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public ScaleBladeRenderer bake(SpecialModelRenderer.BakingContext context) {
            return new ScaleBladeRenderer();
        }
    }
}
