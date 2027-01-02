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
    private static final RenderType RING = RenderTypes.entityTranslucentEmissive(KingdomsAtWar.id("textures/entity/iridia/wind.png"));
    /** Der Leib des Falters ist 64 Bildpunkte über dem Boden gebaut; im Spiel schwebt er so hoch über seinen Füßen wie {@link IridiaEntity#FLOATS}. */
    private static final float SINKS = 64.0f / 16.0f * IridiaForm.BUTTERFLY.size - (float) IridiaEntity.FLOATS;
    private static final int FREED = 240;
    /** Die Farben ihrer Flügel, von der Wurzel zum Saum. */
    private static final int[] RAINBOW = {0x4326C4, 0x2160F2, 0x14A8EC, 0x18DCC4, 0x9AF07A, 0xFFD84A, 0xFF8A2E, 0xF0304E, 0xF436C0};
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
        /** So lange (Ticks) ist sie schon zersprungen; kleiner 0: noch nicht. */
        float broken = -1.0f;
        /** So lange läuft der Lichtschlag der Puppe schon nach außen; kleiner 0: keiner. */
        float pulse = -1.0f;
        int seed;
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
        state.broken = -1.0f;
        state.pulse = -1.0f;
        state.seed = iridia.getId();
        switch (state.form) {
            case CATERPILLAR -> {
                if (act == IridiaAct.SPIN && since > 26.0f) {
                    state.spun = Mth.clamp((since - 26.0f) / 70.0f, 0.0f, 1.0f);
                    state.cocoon = new BeastPose(shape(IridiaForm.CHRYSALIS)).play("ruhe", state.ageInTicks);
                    wrap(state.cocoon, state.spun);
                }
            }
            case CHRYSALIS -> {
                if (act == IridiaAct.PULSE && since >= 31.0f && since < 31.0f + WAVE) {
                    state.pulse = since - 31.0f;
                }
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
                if (iridia.onMeadow()) {
                    Vec3 at = iridia.getPosition(partialTicks);
                    Vec3 m = iridia.middle();
                    state.floor = (float) Math.max(-2.0, at.y - m.y - io.github.sirschrolli.kingdomsatwar.arena.GiantMeadow.ground(at.x - m.x, at.z - m.z) - 0.06);
                }
                if (iridia.deathTime > 0) {
                    float dead = iridia.deathTime + partialTicks - 1.0f;
                    // erst flackert das Licht in ihr, dann zerspringt sie
                    float k = Mth.clamp(dead / IridiaEntity.SHATTERS, 0.0f, 1.0f);
                    state.shine *= 1.0f + 1.6f * k + (0.9f * k) * Mth.sin(dead * (0.5f + 0.9f * k));
                    if (dead >= IridiaEntity.SHATTERS) {
                        state.broken = dead - IridiaEntity.SHATTERS;
                        for (int o = 0; o < state.pose.bones.length; o += BeastShape.STEP) {
                            state.pose.bones[o + 7] = state.pose.bones[o + 8] = state.pose.bones[o + 9] = 0.0f;
                        }
                    }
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
        if (state.pulse >= 0.0f) {
            collector.order(1).submitCustomGeometry(poses, RING, (pose, buffer) -> ring(state, pose, buffer));
        }
        if (state.broken >= 0.0f) {
            collector.submitCustomGeometry(poses, Flock.SHAPE, (pose, buffer) -> freed(state, pose, buffer));
        }
    }

    /** Der Lichtschlag: ein Ring in allen Farben läuft über die Wiese. */
    private static final float WAVE = 15.0f;

    private static void ring(State state, PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer) {
        float k = state.pulse / WAVE;
        float out = 1.5f + 11.5f * (1.0f - (1.0f - k) * (1.0f - k));
        float high = 3.4f * (1.0f - 0.55f * k);
        int alpha = Math.round(235.0f * (1.0f - k));
        int parts = 54;
        for (int layer = 0; layer < 3; layer++) {
            float r = out * (1.0f - 0.13f * layer);
            float lean = r + 0.7f - 0.5f * layer;
            for (int i = 0; i < parts; i++) {
                float a0 = i * Mth.TWO_PI / parts + layer * 0.4f;
                float a1 = (i + 1) * Mth.TWO_PI / parts + layer * 0.4f;
                int c = ARGB.color(alpha / (1 + layer), RAINBOW[(i / 2 + layer * 3) % RAINBOW.length]);
                int clear = ARGB.color(0, c & 0xFFFFFF);
                float u0 = i % 6 / 6.0f;
                float u1 = (i % 6 + 1) / 6.0f;
                corner(pose, buffer, Mth.cos(a0) * r, -0.5f, Mth.sin(a0) * r, u0, 1.0f, c);
                corner(pose, buffer, Mth.cos(a1) * r, -0.5f, Mth.sin(a1) * r, u1, 1.0f, c);
                corner(pose, buffer, Mth.cos(a1) * lean, high, Mth.sin(a1) * lean, u1, 0.0f, clear);
                corner(pose, buffer, Mth.cos(a0) * lean, high, Mth.sin(a0) * lean, u0, 0.0f, clear);
            }
        }
    }

    private static void corner(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, float x, float y, float z, float u, float v, int color) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BeastModels.BRIGHT).setNormal(pose, 0.0f, 1.0f, 0.0f);
    }

    /** Aus den Scherben fliegen hunderte Falter davon. */
    private static void freed(State state, PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer) {
        float t = state.broken;
        float fade = Mth.clamp((IridiaEntity.DEATH_TICKS - IridiaEntity.SHATTERS - t) / 10.0f, 0.0f, 1.0f) * Mth.clamp(t / 4.0f, 0.0f, 1.0f);
        for (int i = 0; i < FREED; i++) {
            float a = Flock.dice(i, 1) * Mth.TWO_PI;
            float up = Flock.dice(i, 2);
            float fast = 0.16f + 0.26f * Flock.dice(i, 3);
            float wob = t * 0.45f + i * 1.9f;
            float far = 0.6f + fast * t;
            float turn = a + t * 0.02f * (Flock.dice(i, 4) - 0.5f);
            float x = Mth.cos(turn) * far + Mth.sin(wob) * 0.3f;
            float z = Mth.sin(turn) * far + Mth.cos(wob * 0.8f) * 0.3f;
            float y = (float) IridiaEntity.FLOATS + (up - 0.35f) * 3.0f + (0.02f + 0.24f * up) * t + Mth.sin(wob * 1.3f) * 0.25f;
            float yaw = (float) -Mth.atan2(Mth.cos(turn), Mth.sin(turn));
            float wings = 0.3f + 1.0f * Mth.sin(t * (1.3f + 0.6f * Flock.dice(i, 5)) + i * 2.3f);
            Flock.butterfly(pose, buffer, x, y, z, yaw, 0.35f * up, wings, (0.30f + 0.22f * Flock.dice(i, 6)) * fade, (int) (Flock.dice(i, 7) * io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.GlassFlitterEntity.TINTS),
                    state.lightCoords, -1);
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
            if (state.broken >= 0.0f) {
                // zersprungen: jede Scheibe eine Scherbe
                float t = state.broken;
                float whole = Mth.clamp((IridiaEntity.DEATH_TICKS - IridiaEntity.SHATTERS - t) / 14.0f, 0.0f, 1.0f);
                float floor = 24.0f / 16.0f + (Math.max(state.floor, -2.0f) - SINKS) / IridiaForm.BUTTERFLY.size;
                float middle = 24.0f / 16.0f - 64.0f / 16.0f;
                collector.order(1).submitCustomGeometry(poses, GLASS, (pose, buffer) -> wings.shatter(pose, buffer, t, 0.0f, middle, 0.0f, floor, whole, BeastModels.BRIGHT, -1));
                int shine = Mth.clamp(Math.round(190.0f - t * 3.0f), 0, 255);
                collector.order(2).submitCustomGeometry(poses, SHINE, (pose, buffer) -> wings.shatter(pose, buffer, t, 0.0f, middle, 0.0f, floor, whole, BeastModels.BRIGHT, ARGB.color(shine, shine, shine, shine)));
                return;
            }
            int overlay = state.hasRedOverlay && state.deathTime <= 0.0f ? OverlayTexture.pack(0.0f, true) : OverlayTexture.NO_OVERLAY;
            if (state.floor > -1.9f && state.floor < 26.0f) {
                // ihr buntes Licht auf dem Boden: je höher sie schwebt, desto blasser
                float floor = 24.0f / 16.0f + (state.floor - SINKS) / IridiaForm.BUTTERFLY.size;
                int alpha = Math.round(118.0f * (1.0f - Math.max(0.0f, state.floor) / 26.0f));
                collector.submitCustomGeometry(poses, GLASS, (pose, buffer) -> wings.cast(pose, buffer, floor, 0.05f, 0.22f, BeastModels.BRIGHT, ARGB.color(alpha, 0xFFFFFF)));
            }
            collector.order(1).submitCustomGeometry(poses, GLASS, (pose, buffer) -> wings.drawEven(pose, buffer, BeastModels.BRIGHT, overlay, -1));
            int shine = Mth.clamp(Math.round(state.shine * 150.0f), 0, 255);
            if (shine > 3) {
                collector.order(2).submitCustomGeometry(poses, SHINE, (pose, buffer) -> wings.drawEven(pose, buffer, BeastModels.BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.color(shine, shine, shine, shine)));
            }
            int stare = Mth.clamp(Math.round(state.stare * 255.0f), 0, 255);
            if (stare > 3) {
                collector.order(3).submitCustomGeometry(poses, EYES, (pose, buffer) -> wings.drawEven(pose, buffer, BeastModels.BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.color(stare, stare, stare, stare)));
            }
        }
    }
}
