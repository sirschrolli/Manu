package io.github.sirschrolli.kingdomsatwar.client.renderer.iridia;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastAnimator;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModel;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModels;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastRenderer;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastState;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonSkin;
import io.github.sirschrolli.kingdomsatwar.iridia.LittleIridia;
import io.github.sirschrolli.kingdomsatwar.iridia.LittleIridiaEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** Die kleine Raupe, ihre Puppe und ihr Falter: dieselben Gestalten wie Iridia, handgroß; die Flügel in den Farben dessen, was sie gefressen hat. */
public class LittleIridiaRenderer extends BeastRenderer<LittleIridiaEntity, LittleIridiaRenderer.State> {
    private static final RenderType[] GLASS = new RenderType[LittleIridia.TINTS.size()];
    private static final RenderType[] SHINE = new RenderType[LittleIridia.TINTS.size()];
    private static final float FLIES = 0.088f;
    /** So hoch über dem Boden ist der Leib des Falters gebaut (Blöcke in seiner Größe) – und so hoch über seinen Füßen soll er im Spiel sein. */
    private static final float SINKS = 64.0f / 16.0f * FLIES;

    static {
        for (int i = 0; i < GLASS.length; i++) {
            GLASS[i] = RenderTypes.entityTranslucent(KingdomsAtWar.id("textures/entity/beast/iridia_kleiner_" + i + ".png"));
            SHINE[i] = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/beast/iridia_kleiner_" + i + "_glow.png"));
        }
    }

    public static class State extends BeastState {
        int stage;
        int tint;
        float lift;
        @Nullable DragonSkin wings;
    }

    public LittleIridiaRenderer(EntityRendererProvider.Context context) {
        super(context, example(), 0.25f);
        this.addLayer(new Glass());
    }

    private static BeastShape shape(int stage) {
        return BeastShape.of(stage == LittleIridia.CATERPILLAR ? "iridia_raupe" : stage == LittleIridia.CHRYSALIS ? "iridia_puppe" : "iridia_falter");
    }

    private static State example() {
        State state = new State();
        state.pose = new BeastPose(shape(LittleIridia.CATERPILLAR));
        return state;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected BeastShape shape(LittleIridiaEntity little) {
        return shape(little.stage());
    }

    @Override
    protected void animate(LittleIridiaEntity little, State state, BeastAnimator.Input in, float partialTicks) {
        state.stage = little.stage();
        state.tint = little.tint();
        state.lift = 0.0f;
        boolean sits = little.isInSittingPose() || little.isOrderedToSit();
        switch (little.stage()) {
            case LittleIridia.CATERPILLAR -> {
                state.size = 0.062f + 0.062f * little.grown();
                in.runAt = 9.0f;
                if (little.does() == LittleIridiaEntity.EATS) {
                    in.act = "biss";
                    in.since = (in.time * 1.6f) % 24.0f;
                }
            }
            case LittleIridia.CHRYSALIS -> state.size = 0.15f;
            default -> {
                state.size = FLIES;
                boolean perched = little.does() == LittleIridiaEntity.PERCHES || sits && little.onGround();
                state.lift = perched ? 0.14f : 0.26f;
                in.act = perched ? "sitzen" : "ruhe";
                in.since = little.does() == LittleIridiaEntity.CARRIES ? in.time * 1.7f : in.time;
            }
        }
    }

    @Override
    public void extractRenderState(LittleIridiaEntity little, State state, float partialTicks) {
        super.extractRenderState(little, state, partialTicks);
        state.wings = state.stage == LittleIridia.BUTTERFLY ? this.animator(little).skin(0.4f * Mth.sin(state.ageInTicks * 0.31f)) : null;
        if (state.stage == LittleIridia.CHRYSALIS) {                                              // (ihr Faden reicht nicht bis in den Himmel)
            int o = state.pose.shape.bone("faden") * BeastShape.STEP;
            int k = state.pose.shape.bone("puppe") * BeastShape.STEP;
            if (o >= 0 && k >= 0) {
                state.pose.bones[o + 7] = state.pose.bones[o + 8] = state.pose.bones[o + 9] = 1.0f;
            }
        }
    }

    @Override
    protected void setupRotations(State state, PoseStack poses, float bodyRot, float entityScale) {
        super.setupRotations(state, poses, bodyRot, entityScale);
        if (state.stage == LittleIridia.BUTTERFLY) {
            poses.translate(0.0f, state.lift - SINKS, 0.0f);
        }
    }

    /** Die Flügel aus Glas. */
    private final class Glass extends RenderLayer<State, BeastModel<State>> {
        Glass() {
            super(LittleIridiaRenderer.this);
        }

        @Override
        public void submit(PoseStack poses, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
            DragonSkin wings = state.wings;
            if (wings == null || state.isInvisible) {
                return;
            }
            int overlay = state.hasRedOverlay ? OverlayTexture.pack(0.0f, true) : OverlayTexture.NO_OVERLAY;
            collector.order(1).submitCustomGeometry(poses, GLASS[state.tint], (pose, buffer) -> wings.drawEven(pose, buffer, light, overlay, -1));
            int shine = Mth.clamp(Math.round(state.pose.glow * 150.0f), 0, 255);
            collector.order(2).submitCustomGeometry(poses, SHINE[state.tint], (pose, buffer) -> wings.drawEven(pose, buffer, BeastModels.BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.color(shine, shine, shine, shine)));
        }
    }
}
