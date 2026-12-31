package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.FirePotEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.PaviseEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Was die Truppen aus der Hand geben (seit 2.0): der Setzschild, der im Boden steht, und der Feuertopf im Flug – dieselben Stücke wie an ihnen
 * selbst, in den Farben ihres Reichs.
 */
public final class TroopPropRenderer {
    private TroopPropRenderer() {}

    static final class State extends EntityRenderState {
        @Nullable Identifier texture;
        float yaw;
        float shake;
        float spin;
    }

    private abstract static class Prop<T extends Entity> extends EntityRenderer<T, State> {
        final ModelPart part;

        Prop(EntityRendererProvider.Context context, String bone) {
            super(context);
            ModelPart root = context.bakeLayer(ModModelLayers.TROOP_GEAR);
            ModelPart found = root.createPartLookup().apply(bone);
            this.part = found == null ? root : found;
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        void draw(State state, PoseStack poseStack, SubmitNodeCollector collector) {
            this.part.resetPose();
            this.part.x = 0.0f;
            this.part.y = 0.0f;
            this.part.z = 0.0f;
            this.part.xRot = 0.0f;
            this.part.yRot = 0.0f;
            this.part.zRot = 0.0f;
            if (state.texture != null) {
                collector.submitModelPart(this.part, poseStack, RenderTypes.entityCutout(state.texture), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
            }
        }
    }

    /** Der Setzschild: Trifft ihn etwas, wackelt er. */
    public static final class Pavise extends Prop<PaviseEntity> {
        public Pavise(EntityRendererProvider.Context context) {
            super(context, "wp_pavise_root");
            this.shadowRadius = 0.4f;
        }

        @Override
        public void extractRenderState(PaviseEntity entity, State state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            state.texture = TroopTextures.gear(entity.realm(), false);
            state.yaw = entity.getYRot();
            state.shake = entity.shake(partialTicks);
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.rotate(Axis.YP.rotationDegrees(180.0f - state.yaw));
            // leicht nach hinten geneigt, wie er dasteht
            poseStack.rotate(Axis.XP.rotationDegrees(-7.0f + (float) Math.sin(state.ageInTicks * 2.1f) * state.shake * 6.0f));
            poseStack.scale(-1.0f, -1.0f, 1.0f);
            this.draw(state, poseStack, collector);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    /** Der Feuertopf überschlägt sich im Flug. */
    public static final class Pot extends Prop<FirePotEntity> {
        public Pot(EntityRendererProvider.Context context) {
            super(context, "wp_pot_weapon_r");
            this.shadowRadius = 0.2f;
        }

        @Override
        public void extractRenderState(FirePotEntity entity, State state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            state.texture = TroopTextures.gear(Realm.EISENMARK, false);
            state.spin = (entity.tickCount + partialTicks) * 24.0f;
            state.yaw = (float) Math.toDegrees(Math.atan2(entity.getDeltaMovement().x, entity.getDeltaMovement().z));
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.0f, 0.17f, 0.0f);
            poseStack.rotate(Axis.YP.rotationDegrees(state.yaw));
            poseStack.rotate(Axis.XP.rotationDegrees(state.spin));
            poseStack.scale(-1.0f, -1.0f, 1.0f);
            this.draw(state, poseStack, collector);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }
}
