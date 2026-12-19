package io.github.sirschrolli.kingdomsatwar.client.fortune;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.fortune.FortuneTellerEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/** Die Wahrsagerin: eigenes Menschen-Modell mit Kopftuch, Münzband, Fransentuch und langem Rock, in drei Gestalten. */
public class FortuneTellerRenderer extends HumanoidMobRenderer<FortuneTellerEntity, FortuneTellerRenderState, FortuneTellerModel> {
    private static final Identifier[] TEXTURES = textures();

    public FortuneTellerRenderer(EntityRendererProvider.Context context) {
        super(context, new FortuneTellerModel(context.bakeLayer(FortuneClient.LAYER)), 0.5f);
    }

    private static Identifier[] textures() {
        Identifier[] out = new Identifier[FortuneTellerEntity.LOOKS.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = KingdomsAtWar.id("textures/entity/fortune_teller/" + FortuneTellerEntity.LOOKS[i] + ".png");
        }
        return out;
    }

    @Override
    public FortuneTellerRenderState createRenderState() {
        return new FortuneTellerRenderState();
    }

    @Override
    public void extractRenderState(FortuneTellerEntity teller, FortuneTellerRenderState state, float partialTicks) {
        super.extractRenderState(teller, state, partialTicks);
        state.look = teller.look();
        state.reading = Anim.follow(teller, 0, teller.isReading() ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
    }

    @Override
    protected HumanoidModel.ArmPose getArmPose(FortuneTellerEntity teller, HumanoidArm arm) {
        return arm == teller.getMainArm() && !teller.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.ITEM : HumanoidModel.ArmPose.EMPTY;
    }

    @Override
    public Identifier getTextureLocation(FortuneTellerRenderState state) {
        return TEXTURES[Math.clamp(state.look, 0, TEXTURES.length - 1)];
    }
}
