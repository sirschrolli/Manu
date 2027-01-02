package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.WarChariotModel;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.WarChariotEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;

/** Zeichnet den Streitwagen (seit 2.0): vier Gespanne, darüber Decken, Tafeln und Fahne in den Farben des Reichs. */
public class WarChariotRenderer extends MobRenderer<RealmWarriorEntity, WarChariotRenderState, WarChariotModel> {
    private static final String[] TEAMS = {"rappen", "braune", "schimmel", "fuechse"};
    private static final Identifier[] TEXTURES = new Identifier[TEAMS.length];
    private static final Identifier CLOTH = KingdomsAtWar.id("textures/entity/war_chariot/decke.png");
    private static final Identifier TRIM = KingdomsAtWar.id("textures/entity/war_chariot/borte.png");

    static {
        for (int i = 0; i < TEAMS.length; i++) {
            TEXTURES[i] = KingdomsAtWar.id("textures/entity/war_chariot/" + TEAMS[i] + ".png");
        }
    }

    public WarChariotRenderer(EntityRendererProvider.Context context) {
        super(context, new WarChariotModel(context.bakeLayer(ModModelLayers.WAR_CHARIOT)), 1.5f);
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, WarChariotRenderState state, float yRot, float xRot) {
                if (!state.isInvisible) {
                    coloredCutoutModelCopyLayerRender(this.getParentModel(), CLOTH, poseStack, collector, light, state, state.cloth, 1);
                    coloredCutoutModelCopyLayerRender(this.getParentModel(), TRIM, poseStack, collector, light, state, state.trim, 1);
                }
            }
        });
    }

    @Override
    public Identifier getTextureLocation(WarChariotRenderState state) {
        return TEXTURES[Mth.clamp(state.team, 0, TEXTURES.length - 1)];
    }

    @Override
    public WarChariotRenderState createRenderState() {
        return new WarChariotRenderState();
    }

    /** Er bricht zusammen, statt zur Seite zu kippen. */
    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    @Override
    protected AABB getBoundingBoxForCulling(RealmWarriorEntity entity, float partialTicks) {
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(1.6, 1.2, 1.6);
    }

    @Override
    public void extractRenderState(RealmWarriorEntity entity, WarChariotRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        if (entity.deathTime > 0) {
            state.hasRedOverlay = false;                                                    // er zerbricht in seinen eigenen Farben
        }
        state.team = entity.variant();
        Realm realm = entity.realm();
        state.cloth = 0xFF000000 | realm.field().getTextureDiffuseColor();
        DyeColor trim = realm.charge() == realm.field() ? realm.accent() : realm.charge();
        state.trim = 0xFF000000 | trim.getTextureDiffuseColor();
        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        state.bodyRot = yaw;
        state.yRot = 0.0f;
        state.xRot = 0.0f;
        float t = state.ageInTicks;
        if (entity instanceof WarChariotEntity chariot) {
            state.rolled = (float) (chariot.rolled(partialTicks) % 1000.0);
            state.pace = Anim.follow(entity, 0, chariot.rollSpeed(), t, 7.0f);
            state.turn = Anim.follow(entity, 1, Mth.clamp(Mth.wrapDegrees(entity.getYRot() - entity.yRotO) / 5.0f, -1.0f, 1.0f), t, 6.0f);
            state.rear = Anim.follow(entity, 2, entity.actNumber() == WarChariotEntity.REAR ? 1.0f : 0.0f, t, 9.0f);
        }
    }
}
