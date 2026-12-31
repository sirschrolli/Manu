package io.github.sirschrolli.kingdomsatwar.client.renderer.spider;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creeper.ThingRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creeper.ThingState;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Broodling;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.OrbWeb;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SeveredLeg;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.WebPatch;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.WebShot;
import io.github.sirschrolli.kingdomsatwar.registry.SpiderEntities;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

/** Die Zeichner für alles, was Spinnen werfen, weben und zurücklassen (seit 2.0). */
public final class SpiderRenderers {
    private SpiderRenderers() {}

    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SpiderEntities.WEB_SHOT.get(), Shot::new);
        event.registerEntityRenderer(SpiderEntities.WEB_PATCH.get(), Patch::new);
        event.registerEntityRenderer(SpiderEntities.ORB_WEB.get(), Web::new);
        event.registerEntityRenderer(SpiderEntities.SEVERED_LEG.get(), Leg::new);
        event.registerEntityRenderer(SpiderEntities.BROODLING.get(), context -> new BeastSpiderRenderer<Broodling>(context, "brutling", 0.55f, 0.21f, s -> "brutling",
                new net.minecraft.client.renderer.entity.CaveSpiderRenderer(context), 0.4f));
    }

    /** Ein Viereck in der Ebene x–y um den Ursprung (Breite, Höhe, von beiden Seiten zu sehen). */
    private static void sheet(PoseStack.Pose pose, VertexConsumer buffer, float w, float h, int light, int color) {
        boolean behind = Silk.behind(pose, new Vector3f(), new Vector3f(0.0f, 0.0f, 1.0f));
        for (int i = 0; i < 4; i++) {
            int c = behind ? 3 - i : i;
            float u = c == 1 || c == 2 ? 1.0f : 0.0f;
            float v = c < 2 ? 1.0f : 0.0f;
            Silk.vertex(pose, buffer, (u * 2.0f - 1.0f) * w, (1.0f - v * 2.0f) * h, 0.0f, u, v, light, color);
        }
    }

    // =====================================================================================

    private static final class ShotState extends EntityRenderState {
        WebShot.Kind kind = WebShot.Kind.FROST;
        float yaw;
        float pitch;
        /** Von hier aus zu dem, der es warf ({@code null}: man sieht ihn nicht). */
        Vec3 owner;
    }

    /** Fangball, Fangnetz und die Seide der Witwe. */
    private static final class Shot extends EntityRenderer<WebShot, ShotState> {
        Shot(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public ShotState createRenderState() {
            return new ShotState();
        }

        @Override
        public void extractRenderState(WebShot shot, ShotState state, float partialTicks) {
            super.extractRenderState(shot, state, partialTicks);
            state.kind = shot.kind();
            state.yaw = Mth.rotLerp(partialTicks, shot.yRotO, shot.getYRot());
            state.pitch = Mth.lerp(partialTicks, shot.xRotO, shot.getXRot());
            Entity owner = shot.thrower();
            state.owner = owner == null || state.kind == WebShot.Kind.NET ? null
                    : owner.getPosition(partialTicks).add(0.0, owner.getBbHeight() * 0.55, 0.0).subtract(shot.getPosition(partialTicks));
        }

        @Override
        public void submit(ShotState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, poses, collector, camera);
            if (state.owner != null) {
                Silk.thread(poses, collector, new Vec3(0.0, 0.2, 0.0), state.owner, 0.03f, 0.25f, state.lightCoords);
            }
            poses.pushPose();
            poses.translate(0.0f, 0.2f, 0.0f);
            if (state.kind == WebShot.Kind.NET) {
                // es breitet sich im Flug aus und dreht sich
                float open = Mth.clamp(0.45f + state.ageInTicks * 0.13f, 0.0f, 1.15f);
                poses.rotate(Axis.YP.rotationDegrees(state.yaw));
                poses.rotate(Axis.XP.rotationDegrees(-state.pitch));
                poses.rotate(Axis.ZP.rotationDegrees(state.ageInTicks * 14.0f));
                collector.submitCustomGeometry(poses, Silk.WEB, (pose, buffer) -> net(pose, buffer, open, state.lightCoords));
            } else {
                float size = state.kind == WebShot.Kind.FROST ? 0.30f : 0.20f;
                int color = state.kind == WebShot.Kind.FROST ? 0xFFC8ECFF : -1;
                poses.rotate(Axis.YP.rotationDegrees(state.ageInTicks * 23.0f));
                poses.rotate(Axis.XP.rotationDegrees(state.ageInTicks * 31.0f));
                collector.submitCustomGeometry(poses, Silk.BALL, (pose, buffer) -> sheet(pose, buffer, size, size, state.lightCoords, color));
                poses.rotate(Axis.YP.rotationDegrees(90.0f));
                collector.submitCustomGeometry(poses, Silk.BALL, (pose, buffer) -> sheet(pose, buffer, size, size, state.lightCoords, color));
                poses.rotate(Axis.XP.rotationDegrees(90.0f));
                collector.submitCustomGeometry(poses, Silk.BALL, (pose, buffer) -> sheet(pose, buffer, size, size, state.lightCoords, color));
            }
            poses.popPose();
        }

        /** Das Netz bläht sich im Fahrtwind: die Mitte bleibt zurück. */
        private static void net(PoseStack.Pose pose, VertexConsumer buffer, float r, int light) {
            int n = 4;
            boolean behind = Silk.behind(pose, new Vector3f(), new Vector3f(0.0f, 0.0f, -1.0f));
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    for (int k = 0; k < 4; k++) {
                        int c = behind ? 3 - k : k;
                        float u = (i + (c == 1 || c == 2 ? 1 : 0)) / (float) n;
                        float v = (j + (c >= 2 ? 1 : 0)) / (float) n;
                        float x = u * 2.0f - 1.0f;
                        float y = 1.0f - v * 2.0f;
                        float back = -0.5f * r * (1.0f - x * x * 0.5f - y * y * 0.5f);
                        Silk.vertex(pose, buffer, x * r, y * r, back, u, v, light, -1);
                    }
                }
            }
        }

        @Override
        protected AABB getBoundingBoxForCulling(WebShot shot, float partialTicks) {
            return super.getBoundingBoxForCulling(shot, partialTicks).inflate(6.0);
        }
    }

    // =====================================================================================

    private static final class PatchState extends EntityRenderState {
        float yaw;
        float size;
        float alpha;
        boolean cold;
    }

    /** Ein klebriger Fleck am Boden. */
    private static final class Patch extends EntityRenderer<WebPatch, PatchState> {
        Patch(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public PatchState createRenderState() {
            return new PatchState();
        }

        @Override
        public void extractRenderState(WebPatch patch, PatchState state, float partialTicks) {
            super.extractRenderState(patch, state, partialTicks);
            float age = patch.tickCount + partialTicks;
            state.yaw = patch.getYRot();
            state.cold = patch.cold();
            state.size = patch.size() * 1.25f * Mth.clamp(0.35f + age * 0.16f, 0.0f, 1.0f);
            state.alpha = Mth.clamp((patch.life() - age) / 25.0f, 0.0f, 1.0f);
        }

        @Override
        public void submit(PatchState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, poses, collector, camera);
            poses.pushPose();
            poses.translate(0.0f, 0.03f, 0.0f);
            poses.rotate(Axis.YP.rotationDegrees(state.yaw));
            poses.rotate(Axis.XP.rotationDegrees(-90.0f));
            int color = ARGB.color(Math.round(255.0f * state.alpha), state.cold ? 0xB8E8FF : 0xFFFFFF);
            collector.submitCustomGeometry(poses, Silk.RAGS, (pose, buffer) -> sheet(pose, buffer, state.size, state.size, state.lightCoords, color));
            poses.popPose();
        }

        @Override
        protected AABB getBoundingBoxForCulling(WebPatch patch, float partialTicks) {
            return super.getBoundingBoxForCulling(patch, partialTicks).inflate(1.5);
        }
    }

    // =====================================================================================

    private static final class WebState extends EntityRenderState {
        boolean across;
        float wide;
        float high;
        float grown;
        float shakes;
    }

    /** Ein Radnetz quer durch einen Gang; von Weitem sieht man es kaum. */
    private static final class Web extends EntityRenderer<OrbWeb, WebState> {
        Web(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public WebState createRenderState() {
            return new WebState();
        }

        @Override
        public void extractRenderState(OrbWeb web, WebState state, float partialTicks) {
            super.extractRenderState(web, state, partialTicks);
            float age = web.tickCount + partialTicks;
            state.across = web.across();
            state.wide = web.wide();
            state.high = web.high();
            state.grown = Mth.clamp(age / OrbWeb.GROWS, 0.0f, 1.0f);
            // (das Alter zählt hier und auf dem Server verschieden: gezittert wird, sobald sich die Zahl ändert)
            float since = age - SHAKES.computeIfAbsent(web, w -> new float[] {web.shakes(), -1000.0f})[1];
            float[] known = SHAKES.get(web);
            if (known[0] != web.shakes()) {
                known[0] = web.shakes();
                known[1] = age;
                since = 0.0f;
            }
            state.shakes = since < 40.0f ? Mth.sin(since * 1.5f) * 0.16f * (1.0f - since / 40.0f) : 0.0f;
        }

        private static final java.util.Map<OrbWeb, float[]> SHAKES = new java.util.WeakHashMap<>();

        @Override
        public void submit(WebState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, poses, collector, camera);
            poses.pushPose();
            if (!state.across) {
                poses.rotate(Axis.YP.rotationDegrees(90.0f));
            }
            // aus der Nähe deutlich, von Weitem nur ein Hauch
            float far = (float) Math.sqrt(state.distanceToCameraSq);
            float alpha = Mth.clamp(1.05f - far * 0.075f, 0.34f, 0.9f);
            float sway = 0.02f * Mth.sin(state.ageInTicks * 0.05f) + state.shakes;
            collector.submitCustomGeometry(poses, Silk.WEB, (pose, buffer) -> weave(pose, buffer, state, sway, alpha));
            poses.popPose();
        }

        private static void weave(PoseStack.Pose pose, VertexConsumer buffer, WebState state, float sway, float alpha) {
            int n = 6;
            int color = ARGB.white(alpha);
            float k = state.grown * state.grown * (3.0f - 2.0f * state.grown);
            boolean behind = Silk.behind(pose, new Vector3f(), new Vector3f(0.0f, 0.0f, -1.0f));
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    for (int m = 0; m < 4; m++) {
                        int c = behind ? 3 - m : m;
                        float u = (i + (c == 1 || c == 2 ? 1 : 0)) / (float) n;
                        float v = (j + (c >= 2 ? 1 : 0)) / (float) n;
                        float x = u * 2.0f - 1.0f;
                        float y = 1.0f - v * 2.0f;
                        float out = sway * (1.0f - x * x) * (1.0f - y * y);
                        Silk.vertex(pose, buffer, x * k * state.wide * 0.53f, state.high * 0.5f + y * k * state.high * 0.53f, out, u, v, state.lightCoords, color);
                    }
                }
            }
        }
    }

    // =====================================================================================

    /** Das zuckende Bein des Weberknechts (oder der Schwanz, den das Chamäleon abgeworfen hat). */
    private static final class Leg extends ThingRenderer<SeveredLeg> {
        Leg(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected void show(SeveredLeg leg, ThingState state, float age, float partialTicks) {
            // es zuckt immer langsamer
            float t = Math.min(age, SeveredLeg.LIFE);
            state.pose = pose(ModClientConfig.lizards() ? "echsenschwanz" : "weberbein").play("ruhe", t - t * t / (2.6f * SeveredLeg.LIFE));
            state.size = Mth.clamp((SeveredLeg.LIFE - age) / 14.0f, 0.05f, 1.0f);
        }
    }
}
