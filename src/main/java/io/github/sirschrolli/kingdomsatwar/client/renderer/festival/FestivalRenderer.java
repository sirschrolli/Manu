package io.github.sirschrolli.kingdomsatwar.client.renderer.festival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ColorGlow;
import io.github.sirschrolli.kingdomsatwar.festival.Festival;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/**
 * Der Schmuck des Festplatzes (seit 2.4.3): rings um den Dorfplatz Masten aus Holz, oben mit einem Blütenkranz, einer Laterne
 * oder einer Kürbislaterne, dazwischen Wimpelketten in den Farben des Fests, die leise im Wind flattern; zum Lichterfest leuchten
 * an den Schnüren bunte Lichter.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class FestivalRenderer extends EntityRenderer<FestivalEntity, FestivalRenderer.State> {
    static final Identifier GARLAND = KingdomsAtWar.id("textures/entity/festival/garland.png");
    /** Abstand der Wimpel an der Schnur, ihre Breite und Länge (in Blöcken). */
    private static final float SPACING = 0.6f;
    private static final float WIDTH = 0.44f;
    private static final float LENGTH = 0.56f;
    /** Die Farben der Lichterketten. */
    private static final int[] LIGHTS = {0xFFE9A8, 0xFF5A4A, 0x7CFF8A, 0xFFC640, 0x7AB8FF};

    public static class State extends EntityRenderState {
        public Festival festival = Festival.MAY;
        public int count;
        public final Vec3[] bases = new Vec3[FestivalEntity.POLES];
        public final boolean[] poles = new boolean[FestivalEntity.POLES];
        public final int[] next = new int[FestivalEntity.POLES];
        public final BlockModelRenderState pole = new BlockModelRenderState();
        public final BlockModelRenderState topper = new BlockModelRenderState();
        public boolean glowingTopper;
        public float time;
        /** Wie dunkel es ist (0 am Tag, 1 in der Nacht): so hell leuchten die Lichter. */
        public float night;
    }

    private final BlockModelResolver blockModelResolver;

    public FestivalRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockModelResolver = context.getBlockModelResolver();
        this.shadowRadius = 0.0f;
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Sky.FESTIVAL.get(), FestivalRenderer::new);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** Was oben auf den Masten sitzt. */
    private static BlockState topper(Festival festival) {
        return switch (festival) {
            case MAY -> Blocks.FLOWERING_AZALEA.defaultBlockState();
            case HARVEST -> Blocks.JACK_O_LANTERN.defaultBlockState();
            case MIDSUMMER, LIGHTS -> Blocks.LANTERN.defaultBlockState();
        };
    }

    @Override
    public void extractRenderState(FestivalEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.festival = entity.festival();
        state.count = entity.count();
        int mask = 0;
        for (int i = 0; i < FestivalEntity.POLES; i++) {
            state.poles[i] = i < state.count && entity.pole(i);
            state.bases[i] = state.poles[i] ? entity.poleBase(i) : Vec3.ZERO;
            if (state.poles[i]) {
                mask |= 1 << i;
            }
        }
        for (int i = 0; i < FestivalEntity.POLES; i++) {
            state.next[i] = state.poles[i] && entity.garland(i) ? FestivalEntity.next(mask, state.count, i) : -1;
        }
        this.blockModelResolver.update(state.pole, Blocks.SPRUCE_FENCE.defaultBlockState(), EndermanRenderer.BLOCK_DISPLAY_CONTEXT);
        BlockState topper = topper(state.festival);
        this.blockModelResolver.update(state.topper, topper, EndermanRenderer.BLOCK_DISPLAY_CONTEXT);
        state.glowingTopper = topper.getLightEmission() > 0;
        state.time = entity.tickCount + partialTicks;
        float sky = Minecraft.getInstance().gameRenderer.mainCamera().attributeProbe().getValue(EnvironmentAttributes.SKY_LIGHT_LEVEL, partialTicks);
        state.night = Mth.clamp((13.0f - sky) / 8.0f, 0.0f, 1.0f);
    }

    /** Der Schmuck reicht weit über den Festplatz hinaus. */
    @Override
    protected boolean affectedByCulling(FestivalEntity entity) {
        return false;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords;
        for (int i = 0; i < state.count; i++) {
            if (!state.poles[i]) {
                continue;
            }
            Vec3 base = state.bases[i];
            poseStack.pushPose();
            poseStack.translate(base.x, base.y, base.z);
            // der Mast: fünf Zaunpfähle übereinander
            if (!state.pole.isEmpty()) {
                for (int h = 0; h < (int) FestivalEntity.POLE_HEIGHT; h++) {
                    poseStack.pushPose();
                    poseStack.translate(-0.5f, h, -0.5f);
                    state.pole.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
                    poseStack.popPose();
                }
            }
            // oben der Schmuck, nach außen gewandt
            if (!state.topper.isEmpty()) {
                poseStack.pushPose();
                poseStack.translate(0.0f, FestivalEntity.POLE_HEIGHT + 0.3f, 0.0f);
                float out = (float) Math.atan2(-base.x, -base.z);
                poseStack.rotate(Axis.YP.rotation(out));
                float scale = state.festival == Festival.MAY ? 0.75f : state.festival == Festival.HARVEST ? 0.62f : 0.85f;
                poseStack.scale(scale, scale, scale);
                poseStack.translate(-0.5f, -0.5f, -0.5f);
                state.topper.submit(poseStack, collector, state.glowingTopper ? 0xF000F0 : light, OverlayTexture.NO_OVERLAY, state.outlineColor);
                poseStack.popPose();
            }
            poseStack.popPose();
        }
        // die Wimpelketten
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(GARLAND), (pose, buffer) -> {
            for (int i = 0; i < state.count; i++) {
                int j = state.next[i];
                if (j >= 0) {
                    garland(pose, buffer, state, state.bases[i], state.bases[j], i, light);
                }
            }
        });
        // die Lichterketten zum Lichterfest
        if (state.festival.lights()) {
            Vector3f right = new Vector3f(1.0f, 0.0f, 0.0f).rotate(camera.orientation);
            Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f).rotate(camera.orientation);
            float glow = 0.3f + 0.7f * state.night;
            collector.submitCustomGeometry(poseStack, ColorGlow.GLOW, (pose, buffer) -> {
                for (int i = 0; i < state.count; i++) {
                    int j = state.next[i];
                    if (j >= 0) {
                        lights(pose.pose(), buffer, state, state.bases[i], state.bases[j], i, right, up, glow);
                    }
                }
            });
        }
        super.submit(state, poseStack, collector, camera);
    }

    /** Ein Punkt der Kette zwischen {@code a} und {@code b} (bei {@code s} von 0 bis 1): sie hängt in der Mitte durch. */
    private static Vec3 along(Vec3 a, Vec3 b, double sag, double s) {
        return a.lerp(b, s).subtract(0.0, sag * 4.0 * s * (1.0 - s), 0.0);
    }

    /** Eine Kette von Mast zu Mast: die Schnur und daran die Wimpel. */
    private static void garland(PoseStack.Pose pose, VertexConsumer buffer, State state, Vec3 from, Vec3 to, int index, int light) {
        string(pose, buffer, state, from.add(0.0, FestivalEntity.HANG, 0.0), to.add(0.0, FestivalEntity.HANG, 0.0), index, light);
    }

    /** Dieselbe zwischen zwei Punkten (auch über dem Ziel beim Sackhüpfen). */
    static void string(PoseStack.Pose pose, VertexConsumer buffer, State state, Vec3 a, Vec3 b, int index, int light) {
        double span = a.distanceTo(b);
        double sag = FestivalEntity.sag(span);
        Vec3 flat = new Vec3(b.x - a.x, 0.0, b.z - a.z);
        if (flat.lengthSqr() < 1.0e-4) {
            return;
        }
        Vec3 side = new Vec3(-flat.z, 0.0, flat.x).normalize();
        Matrix4fc m = pose.pose();
        int string = ARGB.opaque(state.festival.string());
        // die Schnur: zwei schmale, gekreuzte Bänder (von der Seite und von unten sichtbar)
        int steps = Math.max(6, (int) Math.ceil(span * 1.5));
        for (int k = 0; k < steps; k++) {
            Vec3 p = along(a, b, sag, k / (double) steps);
            Vec3 q = along(a, b, sag, (k + 1) / (double) steps);
            quad(pose, m, buffer, p.add(0.0, 0.025, 0.0), q.add(0.0, 0.025, 0.0), q.add(0.0, -0.025, 0.0), p.add(0.0, -0.025, 0.0), 0.62f, 0.02f,
                    string, light, side);
            quad(pose, m, buffer, p.add(side.scale(0.025)), q.add(side.scale(0.025)), q.add(side.scale(-0.025)), p.add(side.scale(-0.025)), 0.62f,
                    0.02f, string, light, new Vec3(0.0, 1.0, 0.0));
        }
        // die Wimpel: gleichmäßig verteilt, jeder in der nächsten Farbe; sie flattern ein wenig
        int count = Math.max(1, (int) Math.floor((span - 0.3) / SPACING));
        double gap = span / (count + 1);
        for (int k = 1; k <= count; k++) {
            double s = k * gap / span;
            double ds = WIDTH * 0.5 / span;
            Vec3 left = along(a, b, sag, s - ds);
            Vec3 right = along(a, b, sag, s + ds);
            float flutter = Mth.sin(state.time * 0.11f + index * 1.7f + k * 0.9f) * 0.07f;
            Vec3 swing = side.scale(flutter);
            Vec3 down = new Vec3(0.0, -LENGTH, 0.0);
            int color = ARGB.opaque(state.festival.pennant(index * 3 + k));
            quadUv(pose, m, buffer, left, right, right.add(down).add(swing), left.add(down).add(swing), color, light, side);
        }
    }

    /** Die Lichter einer Kette: kleine, leuchtende Punkte zwischen den Wimpeln. */
    private static void lights(Matrix4fc m, VertexConsumer buffer, State state, Vec3 from, Vec3 to, int index, Vector3f right, Vector3f up,
            float glow) {
        Vec3 a = from.add(0.0, FestivalEntity.HANG, 0.0);
        Vec3 b = to.add(0.0, FestivalEntity.HANG, 0.0);
        double span = a.distanceTo(b);
        double sag = FestivalEntity.sag(span);
        int count = Math.max(1, (int) Math.floor((span - 0.3) / SPACING));
        double gap = span / (count + 1);
        for (int k = 0; k <= count; k++) {
            Vec3 p = along(a, b, sag, (k + 0.5) * gap / span).subtract(0.0, 0.06, 0.0);
            // jedes Licht flackert ein wenig für sich
            float flicker = 0.8f + 0.2f * Mth.sin(state.time * 0.3f + index * 2.3f + k * 1.3f);
            int color = LIGHTS[Math.floorMod(index * 2 + k, LIGHTS.length)];
            Vector3f at = new Vector3f((float) p.x, (float) p.y, (float) p.z);
            ColorGlow.halo(m, buffer, at, right, up, 0.75f, ARGB.color(Math.round(150 * glow * flicker), color), 10);
            ColorGlow.halo(m, buffer, at, right, up, 0.3f, ARGB.color(Math.round(255 * glow * flicker), color), 8);
            ColorGlow.halo(m, buffer, at, right, up, 0.12f, ARGB.color(Math.round(255 * glow), 0xFFFFF4), 6);
        }
    }

    /** Ein Viereck der Schnur (ein einfarbiges Stück des Bilds). */
    private static void quad(PoseStack.Pose pose, Matrix4fc m, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u, float v, int color,
            int light, Vec3 normal) {
        vertex(pose, m, buffer, a, u, v, color, light, normal);
        vertex(pose, m, buffer, b, u, v, color, light, normal);
        vertex(pose, m, buffer, c, u, v, color, light, normal);
        vertex(pose, m, buffer, d, u, v, color, light, normal);
    }

    /** Ein Wimpel: oben an der Schnur, unten spitz (die Spitze malt das Bild). */
    private static void quadUv(PoseStack.Pose pose, Matrix4fc m, VertexConsumer buffer, Vec3 topLeft, Vec3 topRight, Vec3 bottomRight, Vec3 bottomLeft,
            int color, int light, Vec3 normal) {
        vertex(pose, m, buffer, topLeft, 0.0f, 0.0f, color, light, normal);
        vertex(pose, m, buffer, topRight, 0.5f, 0.0f, color, light, normal);
        vertex(pose, m, buffer, bottomRight, 0.5f, 0.5f, color, light, normal);
        vertex(pose, m, buffer, bottomLeft, 0.0f, 0.5f, color, light, normal);
    }

    private static void vertex(PoseStack.Pose pose, Matrix4fc m, VertexConsumer buffer, Vec3 p, float u, float v, int color, int light, Vec3 normal) {
        buffer.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }
}
