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
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.CaterpillarBody;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.IridiaAct;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.IridiaEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.IridiaForm;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Iridia in ihren drei Gestalten (tools/wesen/iridia*.py). Die Raupe legt ihren langen Leib um die Kurve und steigt Glied für Glied über Blütenblätter; spinnt sie sich ein,
 * wächst die gläserne Puppe um sie herum; der Falter trägt Flügel aus buntem Glas: Man sieht hindurch, sie leuchten von selbst, und was durch sie auf den Boden fällt, ist bunt.
 */
public class IridiaRenderer extends BeastRenderer<IridiaEntity, IridiaRenderer.State> {
    private static final BeastShape[] SHAPES = new BeastShape[IridiaForm.values().length];
    private static final RenderType GLASS = RenderTypes.entityTranslucent(KingdomsAtWar.id("textures/entity/beast/iridia_falter_haut.png"));
    private static final RenderType SHINE = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/beast/iridia_falter_haut_glow.png"));
    private static final RenderType EYES = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/beast/iridia_falter_augen.png"));
    /** Der Leib des Falters ist 64 Bildpunkte über dem Boden gebaut; im Spiel liegt er in der Mitte seiner Trefferzone. */
    private static final float SINKS = 64.0f / 16.0f * IridiaForm.BUTTERFLY.size - IridiaForm.BUTTERFLY.height * 0.5f;
    private static final String[] SEGMENTS = {"k0", "k1", "k2", "k3", "k4", "k5", "k6", "k7", "k8", "k9", "k10"};

    public static class State extends BeastState {
        IridiaForm form = IridiaForm.CATERPILLAR;
        @Nullable DragonSkin wings;
        /** Wie stark die Augen auf den Flügeln glühen (0 bis 1). */
        float stare;
        /** Wie hell ihre Flügel leuchten. */
        float shine;
        /** Die Puppe, die um die Raupe wächst ({@code null}: keine), und wie weit sie ist. */
        @Nullable BeastPose cocoon;
        float spun;
        /** So tief unter ihr liegt der Boden (Blöcke), auf den ihr buntes Licht fällt; kleiner 0: keins. */
        float floor = -1.0f;
        float age;
    }

    private final BeastModels<State> cocoons = new BeastModels<>(state -> state.cocoon);
    private final float[] bends = new float[256];

    public IridiaRenderer(EntityRendererProvider.Context context) {
        super(context, example(), 2.4f);
        this.addLayer(new Glass());
    }

    private static BeastShape shape(IridiaForm form) {
        BeastShape shape = SHAPES[form.ordinal()];
        if (shape == null) {
            shape = SHAPES[form.ordinal()] = BeastShape.of("iridia_" + form.id);
        }
        return shape;
    }

    private static State example() {
        State state = new State();
        state.pose = new BeastPose(shape(IridiaForm.CATERPILLAR));
        return state;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected BeastShape shape(IridiaEntity iridia) {
        return shape(iridia.form());
    }

    @Override
    protected void animate(IridiaEntity iridia, State state, BeastAnimator.Input in, float partialTicks) {
        IridiaForm form = iridia.form();
        IridiaAct act = iridia.act();
        float since = iridia.actTime(partialTicks);
        state.form = form;
        state.size = form.size;
        in.act = act.form == form ? act.clip : null;
        in.since = since;
        in.stares = true;
        switch (form) {
            case CATERPILLAR -> {
                in.byWay = act == IridiaAct.ROLL;
                in.runAt = 9.0f;
                if (act != IridiaAct.ROLL && act != IridiaAct.SPIN) {
                    in.bends = this.bends(iridia, partialTicks, act == IridiaAct.CURL || act == IridiaAct.UNCURL ? 0.35f : 1.0f);
                }
                in.lookYaw = act == IridiaAct.DAZED ? 0.0f : in.lookYaw;
            }
            case CHRYSALIS -> {
                float beat = act == IridiaAct.PULSE ? Mth.clamp(since / 30.0f, 0.0f, 1.0f) * (since < 34.0f ? 1.0f : Math.max(0.0f, 1.0f - (since - 34.0f) / 10.0f)) : 0.0f;
                in.shine = 1.0f + 1.1f * beat;
            }
            case BUTTERFLY -> {
                if (act == IridiaAct.NONE && in.flat > 0.34f) {
                    in.act = "gleiten";
                    in.since = in.time;
                }
            }
        }
    }

    /** Wie sich jedes Glied gegen das davor dreht und hebt. */
    private float[] bends(IridiaEntity iridia, float partialTicks, float share) {
        java.util.Arrays.fill(this.bends, 0.0f);
        CaterpillarBody body = iridia.body;
        BeastShape shape = shape(IridiaForm.CATERPILLAR);
        float unit = 16.0f / IridiaForm.CATERPILLAR.size;
        for (int i = 0; i < CaterpillarBody.SEGMENTS; i++) {
            if (i == CaterpillarBody.ROOT) {
                continue;
            }
            int before = i < CaterpillarBody.ROOT ? i + 1 : i - 1;
            int bone = shape.bone(SEGMENTS[i]);
            this.bends[bone * 2] = Mth.wrapDegrees(body.yaw(i, partialTicks) - body.yaw(before, partialTicks)) * share;
            // (vorn ist sie aufgerichtet: Dort trägt sie der Boden nicht)
            float ground = i == 3 ? 0.5f : i < 3 ? 0.0f : 1.0f;
            this.bends[bone * 2 + 1] = (body.lift(i, partialTicks) - body.lift(before, partialTicks)) * unit * ground * share;
        }
        return this.bends;
    }

    @Override
    public void extractRenderState(IridiaEntity iridia, State state, float partialTicks) {
        super.extractRenderState(iridia, state, partialTicks);
        IridiaAct act = iridia.act();
        float since = iridia.actTime(partialTicks);
        state.age = state.ageInTicks;
        state.wings = null;
        state.cocoon = null;
        state.floor = -1.0f;
        state.stare = 0.0f;
        switch (state.form) {
            case CATERPILLAR -> {
                if (act == IridiaAct.SPIN && since > 26.0f) {
                    state.spun = Mth.clamp((since - 26.0f) / 70.0f, 0.0f, 1.0f);
                    state.cocoon = new BeastPose(shape(IridiaForm.CHRYSALIS)).play("ruhe", state.ageInTicks);
                    wrap(state.cocoon, state.spun);
                }
            }
            case CHRYSALIS -> {
            }
            case BUTTERFLY -> {
                float wind = 0.9f * Mth.sin(state.ageInTicks * 0.31f) + 0.5f * Mth.sin(state.ageInTicks * 0.77f + 1.3f);
                state.wings = this.animator(iridia).skin(wind);
                state.shine = state.pose.glow;
                if (act == IridiaAct.EYES) {
                    int open = IridiaAct.EYES.at("offen");
                    int shut = IridiaAct.EYES.at("zu");
                    float on = Mth.clamp((since - open + 6.0f) / 8.0f, 0.0f, 1.0f) * Mth.clamp((shut + 6.0f - since) / 8.0f, 0.0f, 1.0f);
                    state.stare = on * (0.80f + 0.20f * Mth.sin(since * 0.55f));
                }
                if (iridia.lairPos() != null && iridia.deathTime == 0) {
                    Vec3 at = iridia.getPosition(partialTicks);
                    Vec3 m = iridia.middle();
                    state.floor = (float) Math.max(0.0, at.y - m.y - io.github.sirschrolli.kingdomsatwar.arena.GiantMeadow.ground(at.x - m.x, at.z - m.z) - 0.06);
                }
            }
        }
    }

    /** Die halb gesponnene Puppe: erst die Fäden, dann wächst das Glas darunter. */
    private static void wrap(BeastPose pose, float spun) {
        float body = Mth.clamp((spun - 0.55f) / 0.45f, 0.0f, 1.0f);
        scale(pose, "puppe", Mth.lerp(body, 0.45f, 1.0f), Mth.lerp(Mth.clamp(spun * 1.4f, 0.0f, 1.0f), 0.12f, 1.0f));
        scale(pose, "gespinst", Mth.lerp(body, 1.9f, 1.0f), 1.0f);
        scale(pose, "auge", body < 0.98f ? 0.0f : 1.0f, body < 0.98f ? 0.0f : 1.0f);
    }

    private static void scale(BeastPose pose, String bone, float wide, float high) {
        int o = pose.shape.bone(bone) * BeastShape.STEP;
        if (o >= 0) {
            pose.bones[o + 7] *= wide;
            pose.bones[o + 8] *= high;
            pose.bones[o + 9] *= wide;
        }
    }

    @Override
    protected void setupRotations(State state, PoseStack poses, float bodyRot, float entityScale) {
        super.setupRotations(state, poses, bodyRot, entityScale);
        if (state.form == IridiaForm.BUTTERFLY) {
            poses.translate(0.0f, -SINKS, 0.0f);
        }
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poses, collector, camera);
        if (state.cocoon != null) {
            // die Puppe steht dort, wo sie gleich hängen wird: aufrecht unter dem Haken, und dreht sich mit
            state.cocoon.detail(state.distanceToCameraSq, IridiaForm.CHRYSALIS.size);
            state.cocoon.cull = false;
            poses.pushPose();
            float size = IridiaForm.CHRYSALIS.size;
            poses.translate(0.0f, -4.5f * ease(Mth.clamp((state.spun * 70.0f - 8.0f) / 60.0f, 0.0f, 1.0f)) + 0.7f, 0.0f);
            poses.rotateDegrees(com.mojang.math.Axis.YP, 180.0f - state.bodyRot);
            poses.scale(-size, -size, size);
            poses.translate(0.0f, -1.501f, 0.0f);
            this.cocoons.submit(state, poses, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, -1);
            poses.popPose();
        }
    }

    private static float ease(float k) {
        return k * k * (3.0f - 2.0f * k);
    }

    @Override
    protected AABB getBoundingBoxForCulling(IridiaEntity iridia, float partialTicks) {
        return super.getBoundingBoxForCulling(iridia, partialTicks).inflate(18.0, 30.0, 18.0);
    }

    /** Die Flügel aus Glas. */
    private final class Glass extends RenderLayer<State, BeastModel<State>> {
        Glass() {
            super(IridiaRenderer.this);
        }

        @Override
        public void submit(PoseStack poses, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
            DragonSkin wings = state.wings;
            if (wings == null || state.isInvisible) {
                return;
            }
            int overlay = state.hasRedOverlay ? OverlayTexture.pack(0.0f, true) : OverlayTexture.NO_OVERLAY;
            if (state.floor >= 0.0f && state.floor < 26.0f) {
                // ihr buntes Licht auf dem Boden: je höher sie schwebt, desto blasser
                float floor = 24.0f / 16.0f + (state.floor - SINKS) / IridiaForm.BUTTERFLY.size;
                int alpha = Math.round(118.0f * (1.0f - state.floor / 26.0f));
                collector.submitCustomGeometry(poses, GLASS, (pose, buffer) -> wings.cast(pose, buffer, floor, 0.05f, 0.22f, BeastModels.BRIGHT, ARGB.color(alpha, 0xFFFFFF)));
            }
            collector.order(1).submitCustomGeometry(poses, GLASS, (pose, buffer) -> wings.draw(pose, buffer, light, overlay, -1));
            int shine = Mth.clamp(Math.round(state.shine * 150.0f), 0, 255);
            if (shine > 3) {
                collector.order(2).submitCustomGeometry(poses, SHINE, (pose, buffer) -> wings.draw(pose, buffer, BeastModels.BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.color(shine, shine, shine, shine)));
            }
            int stare = Mth.clamp(Math.round(state.stare * 255.0f), 0, 255);
            if (stare > 3) {
                collector.order(3).submitCustomGeometry(poses, EYES, (pose, buffer) -> wings.draw(pose, buffer, BeastModels.BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.color(stare, stare, stare, stare)));
            }
        }
    }
}
