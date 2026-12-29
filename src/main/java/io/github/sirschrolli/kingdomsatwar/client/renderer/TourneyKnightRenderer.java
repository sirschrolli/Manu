package io.github.sirschrolli.kingdomsatwar.client.renderer;

import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.SoldierModel;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyKnightEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

/**
 * Der Turnierritter (seit 3.0.5): das Soldatenmodell im Wappenrock seines Reichs (wie die Ritter der Reiche), mit Umhang – der weht
 * im Galopp mit dem Ross –, die Lanze aufrecht oder eingelegt, nach einem Sturz auf einem Knie.
 */
public class TourneyKnightRenderer extends HumanoidMobRenderer<TourneyKnightEntity, KingdomHumanoidRenderState, SoldierModel> {
    public TourneyKnightRenderer(EntityRendererProvider.Context context) {
        super(context, new SoldierModel(context.bakeLayer(ModModelLayers.SOLDIER)), 0.5f);
        this.addLayer(new SkinReliefLayer<>(this));
    }

    @Override
    public KingdomHumanoidRenderState createRenderState() {
        return new KingdomHumanoidRenderState();
    }

    @Override
    public void extractRenderState(TourneyKnightEntity knight, KingdomHumanoidRenderState state, float partialTicks) {
        super.extractRenderState(knight, state, partialTicks);
        state.texture = RealmWarriorRenderer.texture(knight.realm(), WarriorRole.KNIGHT, knight.variant());
        state.cape = true;
        state.plume = knight.variant() == 1 || knight.realm().great();
        state.quiver = false;
        state.rank = 0;
        state.salute = knight.saluteProgress(partialTicks);
        state.cheer = knight.cheerProgress(partialTicks);
        state.kneel = knight.kneel(partialTicks);
        if (state.kneel > 0.0f) {
            state.isCrouching = false;
        }
        // im Sattel weht der Umhang mit dem Ross
        LivingEntity mover = knight.getVehicle() instanceof LivingEntity horse ? horse : knight;
        SoldierRenderer.extractCape(mover, state, partialTicks);
        if (mover != knight) {
            state.capeLean = Mth.clamp(state.capeLean * 1.3f, 0.0f, 70.0f);
        }
        state.relief = SkinReliefLayer.wanted(state);
    }

    @Override
    protected HumanoidModel.ArmPose getArmPose(TourneyKnightEntity knight, HumanoidArm arm) {
        return SoldierRenderer.armPose(knight, arm, super.getArmPose(knight, arm));
    }

    @Override
    public Identifier getTextureLocation(KingdomHumanoidRenderState state) {
        return state.texture != null ? state.texture : RealmWarriorRenderer.texture(Realm.EISENMARK, WarriorRole.KNIGHT, 0);
    }
}
