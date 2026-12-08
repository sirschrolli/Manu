package io.github.sirschrolli.kingdomsatwar.client.renderer.biome;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.GriffinEntity;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Greif: zwei Arten; im Flug in der Kurve geneigt, beim Steigen und Stürzen mit dem ganzen Leib geneigt. Gezähmt sitzt er auf Befehl
 * aufrecht wie ein Wappentier; mit Sattel trägt er Decke, Sitz, Gurt und Taschen (2.5.3).
 */
public class GriffinRenderer extends MobRenderer<GriffinEntity, GriffinRenderState, GriffinModel> {
    private static final Identifier[] TEXTURES = {
            KingdomsAtWar.id("textures/entity/griffin/griffin.png"),
            KingdomsAtWar.id("textures/entity/griffin/griffin_rust.png")};
    private static final Identifier SADDLE = KingdomsAtWar.id("textures/entity/griffin/griffin_saddle.png");
    /**
     * Nur für die Vorführung: feste Haltung je Greif (UUID) – {Zeit in Ticks (hält alle Bewegung an), Flügelschlag 0..1 (NaN: wie
     * er gerade fliegt), Sekunden seit dem Zugriff (negativ: keiner)}.
     */
    public static final java.util.Map<java.util.UUID, float[]> DEV_POSE = new java.util.concurrent.ConcurrentHashMap<>();

    public GriffinRenderer(EntityRendererProvider.Context context) {
        super(context, new GriffinModel(context.bakeLayer(ModModelLayers.GRIFFIN)), 1.0f);
        this.addLayer(new SaddleLayer(this, context.getModelSet()));
    }

    @Override
    public Identifier getTextureLocation(GriffinRenderState state) {
        return TEXTURES[Math.floorMod(state.variant, TEXTURES.length)];
    }

    /** Jungtiere halb so groß (den großen Kopf macht das Modell). */
    @Override
    protected void scale(GriffinRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(state.ageScale, state.ageScale, state.ageScale);
        }
    }

    @Override
    public GriffinRenderState createRenderState() {
        return new GriffinRenderState();
    }

    @Override
    public void extractRenderState(GriffinEntity entity, GriffinRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.variant = entity.getVariant();
        state.saddled = entity.isSaddled();
        state.ridden = entity.isVehicle();
        float[] dev = DEV_POSE.get(entity.getUUID());
        if (dev != null) {
            state.ageInTicks = dev[0];
        }
        float age = state.ageInTicks;
        boolean flying = entity.isFlying() && !entity.isInWater();
        double vy = entity.getY() - entity.yo;
        // mit Reiter steil hinab: ein Sturzflug (der Server weiß es erst einen Takt später)
        double speed = Math.sqrt(entity.distanceToSqr(entity.xo, entity.yo, entity.zo));
        boolean diving = entity.isDiving() || state.ridden && flying && vy < -GriffinEntity.DIVE_SINK * 0.9 && speed > GriffinEntity.DIVE_SPEED * 0.9;
        state.fly = Anim.follow(entity, 0, flying ? 1.0f : 0.0f, age, 5.0f);
        // schlagen beim Steigen, segeln beim Sinken und im Sturz; sonst nur ab und zu ein paar Schläge
        float wantFlap = diving ? 0.0f : vy > 0.03 ? 1.0f : vy < -0.05 ? 0.0f : (Mth.sin(age * 0.05f + entity.getId()) > 0.55f ? 0.9f : 0.05f);
        state.flap = Anim.follow(entity, 1, wantFlap, age, 4.0f);
        state.dive = Anim.follow(entity, 2, diving ? 1.0f : 0.0f, age, 6.0f);
        boolean sitting = (entity.isResting() || entity.isInSittingPose()) && !state.ridden;
        state.rest = Anim.follow(entity, 3, sitting && !flying ? 1.0f : 0.0f, age, 3.0f);
        float turn = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        float lean = state.ridden ? 0.5f : 1.0f;
        state.bank = Anim.follow(entity, 4, flying ? Mth.clamp(-turn * 0.07f, -0.6f, 0.6f) * lean : 0.0f, age, 3.0f);
        double flat = Math.hypot(entity.getX() - entity.xo, entity.getZ() - entity.zo);
        float wantPitch = flying ? (float) Mth.clamp(-Math.atan2(vy, Math.max(flat, 0.05)), -0.7, 1.1) : 0.0f;
        if (flying && entity.isNoAi()) {
            wantPitch = entity.getXRot() * Mth.DEG_TO_RAD;                  // ohne KI (Vorführung): Neigung wie gesetzt
        }
        state.pitch = Anim.follow(entity, 5, wantPitch * lean, age, 4.0f);
        state.screech.copyFrom(entity.screechAnimation);
        state.strike.copyFrom(entity.strikeAnimation);
        state.swipe.copyFrom(entity.swipeAnimation);
        state.eat.copyFrom(entity.eatAnimation);
        if (dev != null) {
            if (!Float.isNaN(dev[1])) {
                state.flap = dev[1];
            }
            if (dev[2] >= 0.0f) {
                state.strike.start((int) (age - dev[2] * 20.0f));
            }
        }
    }

    @Override
    protected void setupRotations(GriffinRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
        super.setupRotations(state, poseStack, bodyRot, entityScale);
        if (state.bank != 0.0f || state.pitch != 0.0f) {
            // um die Leibesmitte neigen (Schräglage in der Kurve, Nase hinab beim Sinken und im Sturz)
            poseStack.translate(0.0f, 0.95f, 0.0f);
            poseStack.rotate(Axis.ZP, state.bank);
            poseStack.rotate(Axis.XP, -state.pitch * state.fly);
            poseStack.translate(0.0f, -0.95f, 0.0f);
        }
    }

    /** Der Sattel (dieselben Knochen wie der Greif – er bewegt sich mit). */
    static final class SaddleLayer extends RenderLayer<GriffinRenderState, GriffinModel> {
        private final GriffinModel model;

        SaddleLayer(RenderLayerParent<GriffinRenderState, GriffinModel> parent, EntityModelSet models) {
            super(parent);
            this.model = new GriffinModel(models.bakeLayer(ModModelLayers.GRIFFIN_SADDLE));
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, GriffinRenderState state, float yRot, float xRot) {
            if (!state.saddled || state.isInvisible) {
                return;
            }
            renderColoredCutoutModel(this.model, SADDLE, poseStack, collector, light, state, -1, 1);
        }
    }
}
