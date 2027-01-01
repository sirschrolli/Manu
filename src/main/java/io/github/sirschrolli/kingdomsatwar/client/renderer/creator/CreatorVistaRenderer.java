package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastView;
import io.github.sirschrolli.kingdomsatwar.client.creator.CreatorClient;
import io.github.sirschrolli.kingdomsatwar.client.renderer.sky.GlowRenderTypes;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorVistaEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Zeichnet, was um Schrollis Hof treibt (seit 2.0, {@link CreatorVistaEntity}): die Weltenschlange, Augen am Himmel, ferne Welten, die Räder des Himmels. */
public class CreatorVistaRenderer extends EntityRenderer<CreatorVistaEntity, CreatorVistaRenderer.State> {
    private static final int BRIGHT = 0xF000F0;
    /** Ein Glied ist zehn Einheiten lang. */
    private static final float SERPENT_UNIT = 0.8f;
    private static final Identifier EYE = tex("auge");
    private static final Identifier IRIS = tex("auge_iris");
    private static final Identifier WHITE = tex("white");


    /** Eine ferne Welt: Richtung, Höhe, Abstand, Halbmesser, Farben, wie schnell sie sich dreht. */
    private record World(float yaw, float up, float far, float radius, int look, float spin) {}

    /** Ein Rad des Himmels: Halbmesser, Höhe seiner Mitte, Neigung, Richtung der Neigung, Drehung (Grad je Tick). */
    private record Wheel(float radius, float up, float tilt, float yaw, float spin) {}


    private static final World[][] WORLDS = {
            {new World(30, 34, 200, 20, 1, 0.10f), new World(118, 46, 210, 15, 4, -0.14f), new World(232, 30, 205, 26, 2, 0.06f)},
            {new World(70, 50, 200, 24, 2, 0.08f), new World(188, 32, 210, 18, 4, -0.10f), new World(330, 30, 205, 14, 1, 0.16f)},
            {new World(105, 36, 205, 24, 3, 0.09f), new World(250, 48, 210, 17, 3, -0.12f)},
            {new World(38, 30, 195, 22, 4, 0.08f), new World(128, 44, 210, 30, 2, -0.05f), new World(182, 22, 200, 13, 1, 0.20f), new World(262, 46, 215, 20, 3, 0.11f)}};
    private static final Wheel[][] WHEELS = {
            {new Wheel(138, 92, 11, 25, 0.035f)},
            {new Wheel(176, 10, 63, 20, 0.045f), new Wheel(168, 10, -58, 110, -0.055f)},
            {new Wheel(176, 20, 74, 60, 0.07f)},
            {new Wheel(178, 10, 66, 0, 0.05f), new Wheel(170, 10, 66, 60, -0.06f), new Wheel(162, 10, 66, 120, 0.07f)}};
    /** Die Farbe der Augen je Bühne: außen, Iris. */
    private static final int[] LIDS = {0xFFD9A0, 0xB48CFF, 0xFF9A40, 0x70C8FF};
    private static final int[] IRISES = {0xFFF0C0, 0xE8C8FF, 0xFFD060, 0xD0FFFF};

    public static class State extends EntityRenderState {
        int form = 1;
        float mouth;
        float dark;
        Vec3 gaze = Vec3.ZERO;
        /** Ticks seit Beginn ihres Stoßes (negativ: Sie kreist), und wie weit alle Augen starren (0 – 1). */
        float since = -1.0f;
        float staring;
        @Nullable CreatorVistaEntity vista;
    }

    private final Map<String, CreatorStance> parts = new HashMap<>();
    private final CreatorMesh mesh = new CreatorMesh();

    public CreatorVistaRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    private static Identifier tex(String name) {
        return KingdomsAtWar.id("textures/entity/creator/" + name + ".png");
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(CreatorVistaEntity entity, float partialTicks) {
        return entity.getBoundingBox().inflate(400.0);
    }

    @Override
    public void extractRenderState(CreatorVistaEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.form = entity.form();
        state.since = entity.diving(partialTicks);
        state.mouth = entity.mouth(state.ageInTicks, state.since);
        state.vista = entity;
        state.staring = entity.stare(partialTicks);
        state.dark = CreatorClient.dark(partialTicks);
        var player = net.minecraft.client.Minecraft.getInstance().player;
        state.gaze = player == null ? Vec3.ZERO : player.getPosition(partialTicks).subtract(entity.position());
    }

    /** Ein einzelnes Teil eines Netzes, in Ruhe. */
    private CreatorStance part(String shape, String bone, int form) {
        CreatorStance stance = this.parts.computeIfAbsent(shape + "/" + bone, key -> {
            CreatorStance made = new CreatorStance(CreatorShape.of(shape));
            made.pose((nr, name, turn, place) -> bone.isEmpty() || name.equals(bone) ? 1.0f : 0.0f);
            return made;
        });
        stance.cull = BeastView.culls();
        return stance;
    }

    private void draw(CreatorStance stance, PoseStack poses, SubmitNodeCollector collector, RenderType body, RenderType glow, int light, int color, float shine) {
        collector.submitCustomGeometry(poses, body, (pose, buffer) -> this.mesh.draw(stance, false, pose, buffer, light, OverlayTexture.NO_OVERLAY, color));
        collector.order(1).submitCustomGeometry(poses, glow, (pose, buffer) -> this.mesh.draw(stance, true, pose, buffer, BRIGHT, OverlayTexture.NO_OVERLAY,
                ARGB.color(Math.round(255.0f * shine), 0xFFFFFF)));
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poses, collector, camera);
        float time = state.ageInTicks;
        int form = state.form - 1;
        int shade = Math.round(255.0f * (1.0f - state.dark));
        int color = ARGB.color(255, shade, shade, shade);
        this.serpent(state, poses, collector, time, color);
        for (Wheel wheel : WHEELS[form]) {
            this.wheel(state, wheel, poses, collector, time, color);
        }
        for (World world : WORLDS[form]) {
            this.world(state, world, poses, collector, time, color);
        }
        for (CreatorVistaEntity.Eye eye : CreatorVistaEntity.eyes(state.form)) {
            this.eye(state, eye, poses, collector, time, LIDS[form], IRISES[form]);
        }
    }

    // ------------------------------------------------------------------ die Weltenschlange

    private void serpent(State state, PoseStack poses, SubmitNodeCollector collector, float time, int color) {
        RenderType body = RenderTypes.entityCutoutCull(tex("schlange_" + state.form));
        RenderType glow = RenderTypes.eyes(tex("schlange_" + state.form + "_glow"));
        CreatorStance link = this.part("schlange", "glied", 1);
        float shine = (0.66f + 0.20f * Mth.sin(time * 0.05f)) * (1.0f - 0.7f * state.dark);
        for (int i = 0; i < CreatorVistaEntity.LINKS; i++) {
            double back = 9.0 + (i + 0.5) * CreatorVistaEntity.LINK;
            // zum Schwanz hin wird sie schlanker
            float thick = i > CreatorVistaEntity.LINKS - 22 ? Mth.lerp((i - CreatorVistaEntity.LINKS + 22) / 22.0f, 1.0f, 0.52f) : 1.0f;
            if (state.vista.body(back, time, state.since).y < -150.0) {
                continue;                                                                           // (tief unter dem Hof sieht sie niemand)
            }
            poses.pushPose();
            along(state, poses, back, time, thick, 0.0f);
            this.draw(link, poses, collector, body, glow, state.lightCoords, color, shine);
            poses.popPose();
        }
        poses.pushPose();
        along(state, poses, 9.0 + (CreatorVistaEntity.LINKS + 0.5) * CreatorVistaEntity.LINK, time, 0.52f, 0.0f);
        this.draw(this.part("schlange", "schwanz", 1), poses, collector, body, glow, state.lightCoords, color, shine);
        poses.popPose();
        // der Kopf wendet sich dem Hof zu, wenn er über den Mauern steht
        Vec3 head = state.vista.body(5.0, time, state.since);
        poses.pushPose();
        along(state, poses, 5.0, time, 1.12f, state.since >= 0.0f ? 0.0f : Mth.clamp(((float) head.y - 14.0f) / 34.0f, 0.0f, 1.0f));
        this.draw(this.part("schlange", "kopf", 1), poses, collector, body, glow, state.lightCoords, color, Math.max(shine, 0.9f));
        poses.translate(0.0f, 2.0f / 16.0f, -1.0f / 16.0f);
        poses.rotate(Axis.XP.rotationDegrees(34.0f * state.mouth));
        this.draw(this.part("schlange", "kiefer", 1), poses, collector, body, glow, state.lightCoords, color, shine);
        poses.popPose();
    }

    /** Setzt den Ursprung an eine Stelle ihres Leibs, ausgerichtet nach dessen Verlauf. */
    private static void along(State state, PoseStack poses, double back, float time, float thick, float toward) {
        Vec3 at = state.vista.body(back, time, state.since);
        Vec3 way = state.vista.body(back - 3.0, time, state.since).subtract(state.vista.body(back + 3.0, time, state.since)).normalize();
        Vec3 in = new Vec3(-at.x, 0.0, -at.z).normalize();
        if (toward > 0.0f) {
            way = way.add(in.scale(0.85 * toward)).add(0.0, -0.28 * toward, 0.0).normalize();
        }
        Vec3 up = new Vec3(0.0, 1.0, 0.0).add(in.scale(0.28));
        up = up.subtract(way.scale(up.dot(way))).normalize();
        Vec3 left = up.cross(way);
        poses.translate(at.x, at.y, at.z);
        poses.mulPose(new Matrix4f((float) left.x, (float) left.y, (float) left.z, 0.0f, (float) -up.x, (float) -up.y, (float) -up.z, 0.0f, (float) -way.x, (float) -way.y, (float) -way.z, 0.0f,
                0.0f, 0.0f, 0.0f, 1.0f));
        float unit = SERPENT_UNIT * 16.0f;
        poses.scale(unit * thick, unit * thick, unit);
    }

    // ------------------------------------------------------------------ Räder, Welten

    private void wheel(State state, Wheel wheel, PoseStack poses, SubmitNodeCollector collector, float time, int color) {
        CreatorStance arc = this.part("himmelsrad", "", 1);
        RenderType body = RenderTypes.entityCutoutCull(tex("himmelsrad_" + state.form));
        RenderType glow = RenderTypes.eyes(tex("himmelsrad_" + state.form + "_glow"));
        float shine = (0.80f + 0.16f * Mth.sin(time * 0.035f + wheel.yaw)) * (1.0f - 0.7f * state.dark);
        float unit = wheel.radius / 100.0f * 16.0f;
        for (int i = 0; i < 24; i++) {
            poses.pushPose();
            poses.translate(0.0f, wheel.up, 0.0f);
            poses.rotate(Axis.YP.rotationDegrees(wheel.yaw));
            poses.rotate(Axis.XP.rotationDegrees(90.0f + wheel.tilt + 2.0f * Mth.sin(time * 0.006f + wheel.yaw)));
            poses.rotate(Axis.ZP.rotationDegrees(i * 15.0f + time * wheel.spin));
            poses.scale(unit, unit, unit);
            this.draw(arc, poses, collector, body, glow, BRIGHT, color, shine);
            poses.popPose();
        }
    }

    private void world(State state, World world, PoseStack poses, SubmitNodeCollector collector, float time, int color) {
        Vector3f at = direction(world.yaw, world.up).mul(world.far);
        poses.pushPose();
        poses.translate(at.x, at.y, at.z);
        poses.rotate(Axis.ZP.rotationDegrees(16.0f));
        poses.rotate(Axis.YP.rotationDegrees(time * world.spin));
        poses.rotate(Axis.XP.rotationDegrees(180.0f));
        float unit = world.radius * 16.0f / 11.0f;
        poses.scale(unit, unit, unit);
        this.draw(this.part("planet", "", 1), poses, collector, RenderTypes.entityCutoutCull(tex("planet_" + world.look)), RenderTypes.eyes(tex("planet_" + world.look + "_glow")), state.lightCoords, color,
                0.9f * (1.0f - 0.7f * state.dark));
        poses.popPose();
    }

    private static Vector3f direction(float yaw, float up) {
        float a = yaw * Mth.DEG_TO_RAD;
        float h = up * Mth.DEG_TO_RAD;
        return new Vector3f(Mth.cos(a) * Mth.cos(h), Mth.sin(h), Mth.sin(a) * Mth.cos(h));
    }

    // ------------------------------------------------------------------ Augen

    /** Wie weit ein Auge offen ist: lange zu, dann langsam auf, ab und zu ein Lidschlag. */
    private static float open(float phase, float time) {
        float t = Mth.frac(time / 1300.0f + phase);
        float wide = Mth.clamp((t - 0.22f) / 0.07f, 0.0f, 1.0f) * Mth.clamp((0.94f - t) / 0.05f, 0.0f, 1.0f);
        wide = wide * wide * (3.0f - 2.0f * wide);
        float blink = Mth.frac(time / 190.0f + phase * 7.0f);
        return wide * (blink < 0.05f ? Math.abs(blink - 0.025f) / 0.025f : 1.0f);
    }

    private static float lid(float u) {
        return (float) Math.pow(Math.max(0.0, 1.0 - Math.pow(Math.abs(u), 1.8)), 0.9);
    }

    private void eye(State state, CreatorVistaEntity.Eye eye, PoseStack poses, SubmitNodeCollector collector, float time, int lidColor, int irisColor) {
        float open = Math.max(open(eye.phase(), time), state.staring);
        if (open <= 0.01f) {
            return;
        }
        float far = (float) CreatorVistaEntity.EYES_FAR;
        Vector3f dir = direction(eye.yaw(), eye.up());
        // die Ebene des Auges: rechts und oben, vom Hof aus gesehen
        Vector3f right = new Vector3f(dir).cross(0.0f, 1.0f, 0.0f).normalize();
        Vector3f up = new Vector3f(right).cross(dir).normalize();
        float w = eye.wide();
        float h = eye.wide() * 0.5f;
        float fade = Mth.clamp(open * 1.6f, 0.0f, 1.0f) * (0.90f + 0.10f * Mth.sin(time * 0.06f + eye.phase() * 9.0f));
        // in der Finsternis sind sie das Einzige, was noch am Himmel steht
        int lidTint = ARGB.color(Math.round(200.0f * fade), lidColor);
        int irisTint = ARGB.color(Math.round(250.0f * fade), irisColor);
        poses.pushPose();
        poses.translate(dir.x * far, dir.y * far, dir.z * far);
        collector.order(2).submitCustomGeometry(poses, GlowRenderTypes.glow(EYE), (pose, buffer) -> {
            for (int i = 0; i < 24; i++) {
                float u0 = i / 12.0f - 1.0f;
                float u1 = (i + 1) / 12.0f - 1.0f;
                float l0 = lid(u0) * open;
                float l1 = lid(u1) * open;
                strip(pose, buffer, right, up, u0 * w, u1 * w, -l0 * h, l0 * h, -l1 * h, l1 * h, (u0 + 1.0f) / 2.0f, (u1 + 1.0f) / 2.0f, 0.5f + 0.5f * l0, 0.5f - 0.5f * l0, 0.5f + 0.5f * l1, 0.5f - 0.5f * l1,
                        lidTint);
            }
        });
        // der Lidstrich folgt den Lidern
        collector.order(2).submitCustomGeometry(poses, GlowRenderTypes.glow(WHITE), (pose, buffer) -> {
            for (int i = 0; i < 24; i++) {
                float u0 = i / 12.0f - 1.0f;
                float u1 = (i + 1) / 12.0f - 1.0f;
                float l0 = lid(u0) * open * h;
                float l1 = lid(u1) * open * h;
                float t0 = h * 0.07f * (1.0f - 0.7f * Math.abs(u0));
                float t1 = h * 0.07f * (1.0f - 0.7f * Math.abs(u1));
                strip(pose, buffer, right, up, u0 * w, u1 * w, l0, l0 + t0, l1, l1 + t1, 0.2f, 0.8f, 0.8f, 0.2f, 0.8f, 0.2f, lidTint);
                strip(pose, buffer, right, up, u0 * w, u1 * w, -l0 - t0, -l0, -l1 - t1, -l1, 0.2f, 0.8f, 0.8f, 0.2f, 0.8f, 0.2f, lidTint);
            }
        });
        // die Iris blickt dem Spieler nach
        float gx = Mth.clamp(((float) state.gaze.x * right.x + (float) state.gaze.z * right.z) / 60.0f, -1.0f, 1.0f) * w * 0.26f + Mth.sin(time * 0.013f + eye.phase() * 20.0f) * w * 0.05f;
        float gy = -h * 0.08f + Mth.clamp((float) state.gaze.y / 60.0f, -0.5f, 0.5f) * h * 0.3f;
        float r = h * 0.66f;
        collector.order(3).submitCustomGeometry(poses, GlowRenderTypes.glow(IRIS), (pose, buffer) -> {
            for (int i = 0; i < 14; i++) {
                float x0 = gx - r + 2.0f * r * i / 14.0f;
                float x1 = gx - r + 2.0f * r * (i + 1) / 14.0f;
                float l0 = lid(Mth.clamp(x0 / w, -1.0f, 1.0f)) * open * h;
                float l1 = lid(Mth.clamp(x1 / w, -1.0f, 1.0f)) * open * h;
                float a0 = Math.max(gy - r, -l0);
                float b0 = Math.min(gy + r, l0);
                float a1 = Math.max(gy - r, -l1);
                float b1 = Math.min(gy + r, l1);
                if (b0 <= a0 && b1 <= a1) {
                    continue;
                }
                strip(pose, buffer, right, up, x0, x1, a0, Math.max(a0, b0), a1, Math.max(a1, b1), i / 14.0f, (i + 1) / 14.0f, 0.5f - (a0 - gy) / (2.0f * r), 0.5f - (Math.max(a0, b0) - gy) / (2.0f * r),
                        0.5f - (a1 - gy) / (2.0f * r), 0.5f - (Math.max(a1, b1) - gy) / (2.0f * r), irisTint);
            }
        });
        poses.popPose();
    }

    /** Ein senkrechter Streifen zwischen zwei Breiten, links und rechts verschieden hoch; von beiden Seiten zu sehen. */
    private static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vector3f right, Vector3f up, float x0, float x1, float low0, float high0, float low1, float high1, float u0, float u1, float vLow0,
            float vHigh0, float vLow1, float vHigh1, int color) {
        for (int side = 0; side < 2; side++) {
            for (int k = 0; k < 4; k++) {
                int i = side == 0 ? k : 3 - k;
                boolean end = i == 1 || i == 2;
                boolean top = i >= 2;
                float x = end ? x1 : x0;
                float y = end ? top ? high1 : low1 : top ? high0 : low0;
                float u = end ? u1 : u0;
                float v = end ? top ? vHigh1 : vLow1 : top ? vHigh0 : vLow0;
                buffer.addVertex(pose, right.x * x + up.x * y, right.y * x + up.y * y, right.z * x + up.z * y).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT)
                        .setNormal(pose, 0.0f, 1.0f, 0.0f);
            }
        }
    }
}
