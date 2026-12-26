package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.MasterDieEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * Manuels Zwanzigseiter (seit 3.2.8): Im Flug wirbelt er um alle Achsen; ist seine Zahl gefallen, liegt er still (die Zahl steht über ihm)
 * und glüht, bis er platzt – kurz davor zittert er und schwillt an. Gedreht wird über den Pose-Stapel, nicht über die Modellteile: So
 * dreht sich jeder Würfel für sich (die Teile teilen sich alle Würfel).
 */
public class MasterDieRenderer extends EntityRenderer<MasterDieEntity, MasterDieRenderer.State> {
    private static final RenderType BODY = RenderTypes.entityCutout(KingdomsAtWar.id("textures/entity/dungeon_master/master_die.png"));
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/dungeon_master/master_die_glow.png"));
    /** Die Mitte des Würfels über dem Boden (in Blöcken; im Modell fünf Einheiten). */
    private static final float CENTER = 5.0f / 16.0f;

    public static class State extends EntityRenderState {
        public float age;
        /** Ticks, seit die Zahl fiel (-1: er rollt noch). */
        public float sinceRoll = -1.0f;
    }

    private final ModelPart root;

    public MasterDieRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.root = context.bakeLayer(DungeonRenderers.MASTER_DIE);
        this.shadowRadius = 0.25f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MasterDieEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.age = entity.tickCount + partialTicks;
        state.sinceRoll = entity.roll() > 0 ? Math.max(0.0f, entity.tickCount - Math.max(0, entity.clientRolledAt) + partialTicks) : -1.0f;
    }

    @Override
    protected int getBlockLightLevel(MasterDieEntity entity, BlockPos pos) {
        return Math.max(11, super.getBlockLightLevel(entity, pos));
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.0f, CENTER, 0.0f);
        float shine = 0.9f;
        if (state.sinceRoll < 0.0f) {
            pose.rotate(Axis.XP.rotation(state.age * 0.55f));
            pose.rotate(Axis.YP.rotation(state.age * 0.37f));
            pose.rotate(Axis.ZP.rotation(state.age * 0.21f));
        } else {
            // er liegt still; kurz vor dem Platzen zittert er und schwillt an
            float k = Mth.clamp(state.sinceRoll / MasterDieEntity.SHOW, 0.0f, 1.0f);
            float shake = k > 0.5f ? (k - 0.5f) / 0.5f : 0.0f;
            pose.translate(0.0f, -0.1f, 0.0f);
            pose.rotate(Axis.XP.rotation(Mth.sin(state.age * 3.1f) * 0.12f * shake));
            pose.rotate(Axis.ZP.rotation(Mth.cos(state.age * 2.7f) * 0.12f * shake));
            float grow = 1.0f + shake * 0.18f;
            pose.scale(grow, grow, grow);
            shine = 0.9f + 0.1f * Mth.sin(state.age * 1.3f) + shake * 0.1f;
        }
        pose.translate(0.0f, -CENTER, 0.0f);
        pose.scale(-1.0f, -1.0f, 1.0f);
        pose.translate(0.0f, -1.501f, 0.0f);
        collector.submitModelPart(this.root, pose, BODY, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        collector.order(1).submitModelPart(this.root, pose, GLOW, state.lightCoords, OverlayTexture.NO_OVERLAY, null,
                ARGB.color(Math.round(Mth.clamp(shine, 0.0f, 1.0f) * 255.0f), 0xFFFFFF));
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}
