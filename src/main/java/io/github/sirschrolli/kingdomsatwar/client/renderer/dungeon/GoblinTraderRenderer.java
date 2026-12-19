package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.GlowLayer;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.GoblinTrader;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Der Goblin-Händler (seit 3.3.2): steht krumm hinter seinem Tresen, wiegt sich, die Ohren zucken, die Zipfelmütze wippt; wer mit ihm
 * handelt, dem reibt er die Hände. Die Laterne an seiner Hüfte und seine Augen glühen auch im Finstern.
 */
public class GoblinTraderRenderer extends MobRenderer<GoblinTrader, GoblinTraderRenderer.State, GoblinTraderRenderer.Model> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/goblin_trader/goblin_trader.png");
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/goblin_trader/goblin_trader_glow.png"));

    public GoblinTraderRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(DungeonRenderers.GOBLIN_TRADER)), 0.4f);
        this.addLayer(new GlowLayer<>(this, state -> GLOW));
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return TEXTURE;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GoblinTrader entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.trading = entity.isShowingTrade();
        state.tradeBlend = Anim.follow(entity, 0, state.trading ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
    }

    /** Was das Modell braucht: handelt er gerade (geglättet für die Hände)? */
    public static final class State extends LivingEntityRenderState {
        public boolean trading;
        public float tradeBlend;
    }

    /** Die Knochen aus {@code GoblinTraderGeometry}. */
    public static final class Model extends EntityModel<State> {
        private final ModelPart body;
        private final ModelPart head;
        private final ModelPart hoodTip;
        private final ModelPart rightEar;
        private final ModelPart leftEar;
        private final ModelPart rightArm;
        private final ModelPart rightForearm;
        private final ModelPart leftArm;
        private final ModelPart leftForearm;
        private final ModelPart lantern;

        public Model(ModelPart root) {
            super(root);
            this.body = root.getChild("body");
            this.head = this.body.getChild("head");
            this.hoodTip = this.head.getChild("hood").getChild("hood_tip");
            this.rightEar = this.head.getChild("right_ear");
            this.leftEar = this.head.getChild("left_ear");
            this.rightArm = this.body.getChild("right_arm");
            this.rightForearm = this.rightArm.getChild("right_forearm");
            this.leftArm = this.body.getChild("left_arm");
            this.leftForearm = this.leftArm.getChild("left_forearm");
            this.lantern = this.body.getChild("lantern");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            float t = state.ageInTicks;
            float trade = state.tradeBlend;
            // wiegen, atmen, umherschauen
            this.body.y += Mth.sin(t * 0.09f) * 0.25f;
            this.body.zRot += Mth.sin(t * 0.045f) * 0.04f;
            this.head.yRot += Mth.clamp(state.yRot, -70.0f, 70.0f) * Anim.DEG;
            this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.8f;
            this.head.zRot += Mth.sin(t * 0.07f) * 0.05f;
            this.hoodTip.xRot += Mth.sin(t * 0.1f) * 0.12f;
            this.hoodTip.zRot += Mth.sin(t * 0.08f + 0.6f) * 0.1f;
            this.rightEar.zRot += Mth.sin(t * 0.21f) * 0.06f + (Mth.sin(t * 0.9f) > 0.97f ? 0.25f : 0.0f);
            this.leftEar.zRot -= Mth.sin(t * 0.19f + 0.5f) * 0.06f;
            this.lantern.zRot += Mth.sin(t * 0.12f) * 0.12f;
            // beim Handeln: die Hände vor dem Bauch, sie reiben sich
            float rub = Mth.sin(t * 0.6f) * 0.25f * trade;
            this.rightArm.xRot += -0.7f * trade;
            this.rightArm.zRot += 0.35f * trade;
            this.rightForearm.xRot += -0.9f * trade;
            this.rightForearm.yRot += rub;
            this.leftArm.xRot += -0.7f * trade;
            this.leftArm.zRot -= 0.35f * trade;
            this.leftForearm.xRot += -0.9f * trade;
            this.leftForearm.yRot -= rub;
            // sonst hängen die Arme und schwingen ein wenig
            this.rightArm.xRot += Mth.sin(t * 0.08f) * 0.06f * (1.0f - trade);
            this.leftArm.xRot -= Mth.sin(t * 0.08f) * 0.06f * (1.0f - trade);
        }
    }
}
