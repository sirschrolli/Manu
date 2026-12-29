package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerLook;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.ThrownScytheEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;

/** Morwens Rabensense im Flug (seit 2.0): dieselbe Sense wie in ihrer Hand, flach liegend und rasend um ihre Mitte kreisend. */
public class ThrownScytheRenderer extends EntityRenderer<ThrownScytheEntity, EntityRenderState> {
    private static final RenderType SOLID = RenderTypes.entityCutout(KingdomsAtWar.id("textures/entity/ruler/morwen_broken.png"));
    /** Die Mitte der Sense (Modelleinheiten auf ihrem Schaft): Um sie kreist sie. */
    private static final float CENTER = 8.0f;
    private static final float TURN = 58.0f;
    private final ModelPart scythe;

    public ThrownScytheRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(ModModelLayers.ruler("morwen"));
        ModelPart part = root.createPartLookup().apply("weapon_r");
        this.scythe = part == null ? root : part;
        this.shadowRadius = 0.7f;
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }

    @Override
    public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float scale = RulerLook.MORWEN.scale();
        poseStack.pushPose();
        poseStack.translate(0.0f, 0.3f, 0.0f);
        poseStack.rotate(Axis.YP.rotationDegrees(state.ageInTicks * TURN));
        poseStack.rotate(Axis.ZP.rotationDegrees(82.0f));
        poseStack.scale(-scale, -scale, scale);
        this.scythe.resetPose();
        this.scythe.x = 0.0f;
        this.scythe.y = CENTER;
        this.scythe.z = 4.0f;
        this.scythe.xRot = 0.0f;
        this.scythe.yRot = 0.0f;
        this.scythe.zRot = 0.0f;
        collector.submitModelPart(this.scythe, poseStack, SOLID, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    protected AABB getBoundingBoxForCulling(ThrownScytheEntity entity, float partialTicks) {
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(1.5);
    }
}
