package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.WarHoundModel;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.WarHoundEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;

/** Zeichnet den Kriegshund (seit 2.0): vier Fellfarben, darüber die Decke und ihre Borte in den Farben des Reichs. */
public class WarHoundRenderer extends MobRenderer<RealmWarriorEntity, WarHoundRenderState, WarHoundModel> {
    private static final String[] COATS = {"gestromt", "schwarz", "falb", "grau"};
    private static final Identifier[] TEXTURES = new Identifier[COATS.length];
    private static final Identifier CLOTH = KingdomsAtWar.id("textures/entity/war_hound/decke.png");
    private static final Identifier TRIM = KingdomsAtWar.id("textures/entity/war_hound/borte.png");

    static {
        for (int i = 0; i < COATS.length; i++) {
            TEXTURES[i] = KingdomsAtWar.id("textures/entity/war_hound/" + COATS[i] + ".png");
        }
    }

    public WarHoundRenderer(EntityRendererProvider.Context context) {
        super(context, new WarHoundModel(context.bakeLayer(ModModelLayers.WAR_HOUND)), 0.6f);
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, WarHoundRenderState state, float yRot, float xRot) {
                if (!state.isInvisible) {
                    coloredCutoutModelCopyLayerRender(this.getParentModel(), CLOTH, poseStack, collector, light, state, state.cloth, 1);
                    coloredCutoutModelCopyLayerRender(this.getParentModel(), TRIM, poseStack, collector, light, state, state.trim, 1);
                }
            }
        });
    }

    @Override
    public Identifier getTextureLocation(WarHoundRenderState state) {
        return TEXTURES[Mth.clamp(state.variant, 0, TEXTURES.length - 1)];
    }

    @Override
    public WarHoundRenderState createRenderState() {
        return new WarHoundRenderState();
    }

    @Override
    public void extractRenderState(RealmWarriorEntity entity, WarHoundRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.variant = entity.variant();
        Realm realm = entity.realm();
        state.cloth = 0xFF000000 | realm.field().getTextureDiffuseColor();
        DyeColor trim = realm.charge() == realm.field() ? realm.accent() : realm.charge();
        state.trim = 0xFF000000 | trim.getTextureDiffuseColor();
        state.act = entity.actNumber();
        state.actTime = entity.actTime(partialTicks);
        float t = state.ageInTicks;
        state.lie = Anim.follow(entity, 0, state.act == WarHoundEntity.LIE ? 1.0f : 0.0f, t, 4.0f);
        state.angry = Anim.follow(entity, 1, entity.isAggressive() ? 1.0f : 0.0f, t, 7.0f);
        state.dazed = Anim.follow(entity, 2, state.act == WarHoundEntity.DAZED ? 1.0f : 0.0f, t, 12.0f);
        state.hold = Anim.follow(entity, 3, state.act == WarHoundEntity.HOLD ? 1.0f : 0.0f, t, 16.0f);
        state.crouch = Anim.follow(entity, 4, state.act == WarHoundEntity.CROUCH ? 1.0f : 0.0f, t, 14.0f);
        state.leap = Anim.follow(entity, 5, state.act == WarHoundEntity.LEAP ? 1.0f : 0.0f, t, 22.0f);
    }
}
