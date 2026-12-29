package io.github.sirschrolli.kingdomsatwar.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.SoldierModel;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import java.util.List;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/** Zeichnet die Banditen (gleiches Modell wie die Soldaten, eigene Kleidung). */
public class BanditRenderer extends HumanoidMobRenderer<BanditEntity, KingdomHumanoidRenderState, SoldierModel> {
    public BanditRenderer(EntityRendererProvider.Context context) {
        super(context, new SoldierModel(context.bakeLayer(ModModelLayers.SOLDIER)), 0.5f);
        this.addLayer(new SkinReliefLayer<>(this));
    }

    public static Identifier texture(boolean archer, int variant) {
        return KingdomsAtWar.id("textures/entity/bandit/" + (archer ? "bandit_archer_" : "bandit_") + (variant + 1) + ".png");
    }

    @Override
    public KingdomHumanoidRenderState createRenderState() {
        return new KingdomHumanoidRenderState();
    }

    @Override
    public void extractRenderState(BanditEntity bandit, KingdomHumanoidRenderState state, float partialTicks) {
        super.extractRenderState(bandit, state, partialTicks);
        state.texture = texture(bandit.isArcher(), bandit.getVariant());
        state.quiver = bandit.isArcher();
        state.cape = false;
        state.plume = false;
        // seit 3.2.4: ergeben (kniend, die Hände erhoben), gefesselt (die Hände auf dem Rücken)
        int captive = bandit.captive();
        state.kneel = bandit.kneel(partialTicks);
        state.hands = captive == BanditEntity.SURRENDERED ? KingdomHumanoidRenderState.HANDS_UP
                : captive >= BanditEntity.BOUND ? KingdomHumanoidRenderState.HANDS_BOUND : KingdomHumanoidRenderState.HANDS_FREE;
        state.relief = SkinReliefLayer.wanted(state);
    }

    /** Gefesselt geht er an einer eisernen Kette statt am Strick. */
    @Override
    public void submit(KingdomHumanoidRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        List<EntityRenderState.LeashState> leashes = state.leashStates;
        if (leashes == null || state.hands != KingdomHumanoidRenderState.HANDS_BOUND) {
            super.submit(state, poseStack, collector, camera);
            return;
        }
        state.leashStates = null;
        super.submit(state, poseStack, collector, camera);
        state.leashStates = leashes;
        for (EntityRenderState.LeashState leash : leashes) {
            ChainLeash.submit(poseStack, collector, leash);
        }
    }

    @Override
    protected HumanoidModel.ArmPose getArmPose(BanditEntity bandit, HumanoidArm arm) {
        return SoldierRenderer.armPose(bandit, arm, super.getArmPose(bandit, arm));
    }

    @Override
    public Identifier getTextureLocation(KingdomHumanoidRenderState state) {
        return state.texture != null ? state.texture : texture(false, 0);
    }
}
