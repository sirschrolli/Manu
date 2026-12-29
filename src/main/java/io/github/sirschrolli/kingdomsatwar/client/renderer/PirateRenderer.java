package io.github.sirschrolli.kingdomsatwar.client.renderer;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.PirateModel;
import io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateCaptainEntity;
import io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Zeichnet die Piraten (seit 3.1.3): das Modell der Soldaten in drei Gesichtern – gestreifte Hemden, Kopftücher, Schärpen – und den
 * Kapitän im langen roten Rock, dessen Schöße beim Gehen nach hinten wehen, mit dem Dreispitz.
 */
public class PirateRenderer extends HumanoidMobRenderer<PirateEntity, KingdomHumanoidRenderState, PirateModel> {
    public static final Identifier CAPTAIN = KingdomsAtWar.id("textures/entity/pirate/pirate_captain.png");

    public PirateRenderer(EntityRendererProvider.Context context) {
        super(context, new PirateModel(context.bakeLayer(ModModelLayers.PIRATE)), 0.5f);
        this.addLayer(new SkinReliefLayer<>(this));
    }

    public static Identifier texture(int variant) {
        return KingdomsAtWar.id("textures/entity/pirate/pirate_" + (Mth.clamp(variant, 0, BanditEntity.VARIANTS - 1) + 1) + ".png");
    }

    @Override
    public KingdomHumanoidRenderState createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PirateEntity pirate, KingdomHumanoidRenderState state, float partialTicks) {
        super.extractRenderState(pirate, state, partialTicks);
        boolean captain = pirate instanceof PirateCaptainEntity;
        state.texture = captain ? CAPTAIN : texture(pirate.getVariant());
        state.quiver = false;
        state.plume = false;
        state.cape = captain;
        if (captain) {
            float speed = pirate.walkAnimation.speed(partialTicks);
            float pos = pirate.walkAnimation.position(partialTicks);
            state.capeLean = Mth.clamp(speed * 55.0f, 0.0f, 60.0f);
            state.capeFlap = Mth.sin(pos * 0.45f) * speed * 6.0f + Mth.sin(state.ageInTicks * 0.09f) * 1.5f;
        }
        if (state instanceof State pirateState) {
            pirateState.tricorne = captain;
        }
        state.relief = SkinReliefLayer.wanted(state);
    }

    @Override
    protected HumanoidModel.ArmPose getArmPose(PirateEntity pirate, HumanoidArm arm) {
        return SoldierRenderer.armPose(pirate, arm, super.getArmPose(pirate, arm));
    }

    @Override
    public Identifier getTextureLocation(KingdomHumanoidRenderState state) {
        return state.texture != null ? state.texture : texture(0);
    }

    /** Der Zustand eines Piraten: dazu, ob er den Dreispitz trägt. */
    public static final class State extends KingdomHumanoidRenderState implements PirateModel.Pirates {
        boolean tricorne;

        @Override
        public boolean tricorne() {
            return this.tricorne;
        }
    }
}
