package io.github.sirschrolli.kingdomsatwar.client.renderer.gardens;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.gardens.Bloom;
import io.github.sirschrolli.kingdomsatwar.gardens.ButterfliesEntity;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenPlan;
import io.github.sirschrolli.kingdomsatwar.registry.HangingGardens;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Zeichnet, was in den Hängenden Gärten fliegt (seit 2.0): Über jedem blühenden Beet gaukeln drei Falter, setzen sich auf eine Blüte, klappen die Flügel auf und zu und fliegen weiter zum
 * nächsten Beet; ein paar sind immer an der Hecke. In der Nacht schweben dort Glühwürmchen. Wo einer gerade ist, folgt allein aus der Zeit und seiner Nummer.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class ButterfliesRenderer extends EntityRenderer<ButterfliesEntity, ButterfliesRenderer.State> {
    /** Die Tafel aus {@code tools/falterschwarm.py}. */
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/gardens/butterflies.png");
    private static final int PER_BED = 3;
    private static final int STRAYS = 7;
    private static final int GLOWS = 8;
    /** Welche Arten wie oft vorkommen (ihre Nummern in der Tafel): die bunten häufiger als die dunklen. */
    private static final int[] KINDS = {0, 1, 1, 2, 2, 3, 3, 3, 4, 5, 5};

    public static class State extends EntityRenderState {
        int mask;
        float time;
        float night;
        float dry;
        int turn;
        Quaternionf camera = new Quaternionf();
        final int[] lights = new int[21];
    }

    /** Wo ein Falter gerade ist: die Stelle (in der Zeichnung), wohin er schaut, wie weit die Flügel oben sind und wie schräg er liegt. */
    private record Flight(Vec3 at, float yaw, float wings, float tilt, int light) {}

    public ButterfliesRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @net.neoforged.bus.api.SubscribeEvent
    static void register(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(HangingGardens.BUTTERFLIES.get(), ButterfliesRenderer::new);
        event.registerEntityRenderer(HangingGardens.GARDENER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.GardenerRenderer::new);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(ButterfliesEntity entity, float partialTicks) {
        return entity.stands();
    }

    @Override
    public void extractRenderState(ButterfliesEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.mask = entity.blooms();
        state.time = entity.level().getGameTime() % 1_000_000L + partialTicks;
        state.night = entity.night();
        state.dry = 1.0f - entity.level().getRainLevel(partialTicks);
        state.turn = io.github.sirschrolli.kingdomsatwar.architect.WonderSite.quarters(entity.rotation());
        for (int i = 0; i < state.lights.length; i++) {
            state.lights[i] = entity.light(i);
        }
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        state.camera = new Quaternionf(camera.orientation);
        stack.pushPose();
        // (die Zeichnung ist im Uhrzeigersinn gedreht, von oben gesehen)
        stack.rotate(com.mojang.math.Axis.YP.rotationDegrees(-90.0f * state.turn));
        float day = (1.0f - state.night) * state.dry;
        float glow = state.night * state.dry;
        if (day > 0.02f) {
            collector.submitCustomGeometry(stack, RenderTypes.entityCutout(TEXTURE), (pose, buffer) -> butterflies(state, day, pose, buffer));
        }
        if (glow > 0.02f) {
            collector.submitCustomGeometry(stack, RenderTypes.entityTranslucentEmissive(TEXTURE), (pose, buffer) -> fireflies(state, glow, pose, buffer));
        }
        stack.popPose();
        super.submit(state, stack, collector, camera);
    }

    // =====================================================================================
    // Wo sie sind
    // =====================================================================================

    private static double dice(int a, int b) {
        long h = a * 0x9E3779B97F4A7C15L ^ (b + 0x5851F42DL) * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** Die blühenden Beete auf derselben Terrasse und derselben Seite: Zwischen ihnen fliegt er hin und her. */
    private static List<Integer> near(int mask, int bed) {
        List<Integer> out = new ArrayList<>();
        GardenPlan.Bed mine = GardenPlan.beds().get(bed);
        for (int i = 0; i < 20; i++) {
            GardenPlan.Bed other = GardenPlan.beds().get(i);
            if ((mask & 1 << i) != 0 && other.level() == mine.level() && other.side() == mine.side()) {
                out.add(i);
            }
        }
        return out;
    }

    /** Die Stelle, an der Falter Nummer {@code who} auf seinem {@code k}-ten Halt sitzt. */
    private static Vec3 perch(List<Integer> beds, int who, int k, int[] bed) {
        if (beds.isEmpty()) {
            bed[0] = 20;
            return GardenPlan.hedge(dice(who * 31 + 7, k)).add((dice(who, k * 3) - 0.5) * 0.5, 0.06, (dice(who, k * 3 + 1) - 0.5) * 0.5);
        }
        int number = beds.get((int) (dice(who * 31 + 7, k) * beds.size()));
        bed[0] = number;
        GardenPlan.Bed b = GardenPlan.beds().get(number);
        double x = b.x() + Math.floor(dice(who, k * 3) * b.wide()) + (dice(who, k * 5 + 2) - 0.5) * 0.3;
        double z = b.z() + Math.floor(dice(who, k * 3 + 1) * b.deep()) + (dice(who, k * 5 + 3) - 0.5) * 0.3;
        return new Vec3(x, b.y() + (Bloom.ALL.get(number).tall() ? 1.72 : 0.66) + dice(who, k * 7) * 0.12, z);
    }

    private static Flight flight(State state, List<Integer> beds, int who) {
        double round = 150.0 + dice(who, 1) * 130.0;
        double t = state.time / round + dice(who, 2) * 50.0;
        int k = Mth.floor(t);
        double f = t - k;
        double rest = 0.34 + dice(who, k * 11 + 5) * 0.22;
        int[] bed = new int[1];
        Vec3 from = perch(beds, who, k, bed);
        int light = state.lights[bed[0]];
        float beat = state.time * 1.35f + who * 2.1f;
        if (f < rest) {
            // er sitzt: Die Flügel gehen langsam auf und zu
            float yaw = (float) (dice(who, k) * 360.0);
            float slow = 0.5f + 0.5f * Mth.sin(state.time * 0.11f + who * 1.7f);
            return new Flight(from, yaw, 0.15f + 1.15f * slow * slow, -0.12f, light);
        }
        Vec3 to = perch(beds, who, k + 1, bed);
        double u = (f - rest) / (1.0 - rest);
        Vec3 now = way(from, to, who, k, u, state.time);
        Vec3 next = way(from, to, who, k, Math.min(1.0, u + 0.012), state.time + 1.6f);
        Vec3 ahead = next.subtract(now);
        float yaw = (float) (Mth.atan2(-ahead.x, ahead.z) * Mth.RAD_TO_DEG);
        return new Flight(now, yaw, 0.55f + 0.95f * Mth.sin(beat), 0.22f + 0.1f * Mth.sin(beat - 0.9f), light);
    }

    /** Sein Weg: ein Bogen über die Blüten, im Zickzack, wie Falter eben fliegen. */
    private static Vec3 way(Vec3 from, Vec3 to, int who, int k, double u, float time) {
        double s = u * u * (3.0 - 2.0 * u);
        double mid = Math.sin(u * Math.PI);
        double far = from.distanceTo(to);
        double high = (0.55 + Math.min(1.9, far * 0.16) + dice(who, k * 13) * 0.6) * mid;
        double sway = (0.35 + Math.min(1.2, far * 0.09)) * mid;
        return new Vec3(Mth.lerp(s, from.x, to.x) + Math.sin(u * 15.0 + who) * sway, Mth.lerp(s, from.y, to.y) + high + Math.sin(time * 0.42 + who * 3.0) * 0.16 * Math.min(1.0, mid * 2.0),
                Mth.lerp(s, from.z, to.z) + Math.cos(u * 13.0 + who * 1.3) * sway);
    }

    // =====================================================================================
    // Falter
    // =====================================================================================

    private static void butterflies(State state, float day, PoseStack.Pose pose, VertexConsumer buffer) {
        int who = 0;
        for (int i = 0; i < STRAYS; i++) {
            butterfly(state, List.of(), 900 + i, day, pose, buffer);
        }
        for (int bed = 0; bed < 20; bed++) {
            if ((state.mask & 1 << bed) != 0) {
                List<Integer> beds = near(state.mask, bed);
                for (int i = 0; i < PER_BED; i++) {
                    butterfly(state, beds, ++who + bed * 17, day, pose, buffer);
                }
            }
        }
    }

    private static void butterfly(State state, List<Integer> beds, int who, float day, PoseStack.Pose pose, VertexConsumer buffer) {
        if (dice(who, 77) > day) {
            return;                                                                            // (gegen Abend verschwindet einer nach dem anderen)
        }
        Flight f = flight(state, beds, who);
        float size = (0.19f + (float) dice(who, 3) * 0.06f);
        int kind = KINDS[(int) (dice(who, 4) * KINDS.length)];
        float yaw = f.yaw * Mth.DEG_TO_RAD;
        float sy = Mth.sin(yaw);
        float cy = Mth.cos(yaw);
        // vorwärts (wohin er fliegt), quer und hoch; der Leib liegt ein wenig schräg
        Vector3f ahead = new Vector3f(-sy * Mth.cos(f.tilt), Mth.sin(f.tilt), cy * Mth.cos(f.tilt));
        Vector3f right = new Vector3f(-cy, 0.0f, -sy);
        Vector3f up = new Vector3f(right).cross(ahead);
        Vector3f at = new Vector3f((float) f.at.x, (float) f.at.y, (float) f.at.z);
        for (int side = -1; side <= 1; side += 2) {
            // die Flügelhälfte: in der Tafel unten vorn, links am Leib
            Vector3f out = new Vector3f(right).mul(side * Mth.cos(f.wings)).add(new Vector3f(up).mul(Mth.sin(f.wings)));
            Vector3f normal = new Vector3f(up).mul(Mth.cos(f.wings)).sub(new Vector3f(right).mul(side * Mth.sin(f.wings)));
            Vector3f tip = new Vector3f(out).mul(size);
            Vector3f front = new Vector3f(ahead).mul(size * 0.52f);
            Vector3f back = new Vector3f(ahead).mul(-size * 0.70f);
            for (int face = 0; face < 2; face++) {
                float u0 = (1 + kind * 34) / 256.0f;
                float u1 = u0 + 32.0f / 256.0f;
                float v0 = (1 + face * 42) / 128.0f;
                float v1 = v0 + 39.0f / 128.0f;
                Vector3f n = face == 0 ? normal : new Vector3f(normal).negate();
                float lift = face == 0 ? 0.002f : -0.002f;
                Vector3f base = new Vector3f(normal).mul(lift).add(at);
                // (gezeichnet werden beide Seiten; die Reihenfolge der Ecken bestimmt, welche man sieht)
                boolean flip = side > 0 == (face == 0);
                Vector3f a = new Vector3f(base).add(back);
                Vector3f b = new Vector3f(base).add(front);
                Vector3f c = new Vector3f(base).add(front).add(tip);
                Vector3f d = new Vector3f(base).add(back).add(tip);
                if (flip) {
                    vertex(pose, buffer, a, u0, v0, n, f.light, -1);
                    vertex(pose, buffer, b, u0, v1, n, f.light, -1);
                    vertex(pose, buffer, c, u1, v1, n, f.light, -1);
                    vertex(pose, buffer, d, u1, v0, n, f.light, -1);
                } else {
                    vertex(pose, buffer, d, u1, v0, n, f.light, -1);
                    vertex(pose, buffer, c, u1, v1, n, f.light, -1);
                    vertex(pose, buffer, b, u0, v1, n, f.light, -1);
                    vertex(pose, buffer, a, u0, v0, n, f.light, -1);
                }
            }
        }
        // der Leib, von oben und von unten
        Vector3f thick = new Vector3f(right).mul(size * 0.085f);
        Vector3f nose = new Vector3f(ahead).mul(size * 0.62f).add(at);
        Vector3f tail = new Vector3f(ahead).mul(-size * 0.52f).add(at);
        for (int face = -1; face <= 1; face += 2) {
            Vector3f shift = new Vector3f(up).mul(face * 0.006f);
            Vector3f n = new Vector3f(up).mul(face);
            Vector3f a = new Vector3f(tail).sub(thick).add(shift);
            Vector3f b = new Vector3f(nose).sub(thick).add(shift);
            Vector3f c = new Vector3f(nose).add(thick).add(shift);
            Vector3f d = new Vector3f(tail).add(thick).add(shift);
            float u0 = 210.0f / 256.0f;
            float u1 = 214.0f / 256.0f;
            float v0 = 42.0f / 128.0f;
            float v1 = 62.0f / 128.0f;
            if (face > 0) {
                vertex(pose, buffer, a, u0, v0, n, f.light, -1);
                vertex(pose, buffer, b, u0, v1, n, f.light, -1);
                vertex(pose, buffer, c, u1, v1, n, f.light, -1);
                vertex(pose, buffer, d, u1, v0, n, f.light, -1);
            } else {
                vertex(pose, buffer, d, u1, v0, n, f.light, -1);
                vertex(pose, buffer, c, u1, v1, n, f.light, -1);
                vertex(pose, buffer, b, u0, v1, n, f.light, -1);
                vertex(pose, buffer, a, u0, v0, n, f.light, -1);
            }
        }
    }

    // =====================================================================================
    // Glühwürmchen
    // =====================================================================================

    private static void fireflies(State state, float glow, PoseStack.Pose pose, VertexConsumer buffer) {
        // (die Fläche sieht immer zum Betrachter: die Drehung der Gärten muss wieder heraus)
        Quaternionf turned = new Quaternionf().rotationY(90.0f * state.turn * Mth.DEG_TO_RAD).mul(state.camera);
        Vector3f across = new Vector3f(1.0f, 0.0f, 0.0f).rotate(turned);
        Vector3f upward = new Vector3f(0.0f, 1.0f, 0.0f).rotate(turned);
        for (int i = 0; i < 20; i++) {
            firefly(state, GardenPlan.hedge((i + 0.5) / 20.0).add(0.0, 0.3, -0.8), 500 + i, 3.0, glow, across, upward, pose, buffer);
        }
        for (int i = 0; i < 12; i++) {
            firefly(state, new Vec3(-11.0 + i * 2.0, 0.8, -27.5), 600 + i, 2.6, glow, across, upward, pose, buffer);
        }
        for (int bed = 0; bed < 20; bed++) {
            if ((state.mask & 1 << bed) != 0) {
                Vec3 middle = GardenPlan.beds().get(bed).middle().add(0.0, Bloom.ALL.get(bed).tall() ? 1.5 : 0.8, 0.0);
                for (int i = 0; i < GLOWS; i++) {
                    firefly(state, middle, bed * 23 + i, 1.9, glow, across, upward, pose, buffer);
                }
            }
        }
    }

    private static void firefly(State state, Vec3 around, int who, double wide, float glow, Vector3f across, Vector3f upward, PoseStack.Pose pose, VertexConsumer buffer) {
        double a = state.time * (0.006 + dice(who, 1) * 0.008);
        double b = state.time * (0.005 + dice(who, 2) * 0.007);
        float x = (float) (around.x + Math.sin(a + dice(who, 3) * 9.0) * wide + Math.sin(a * 2.7 + who) * 0.3);
        float y = (float) (around.y + (0.5 + 0.5 * Math.sin(b * 1.6 + dice(who, 4) * 9.0)) * 1.3);
        float z = (float) (around.z + Math.cos(b + dice(who, 5) * 9.0) * wide * 0.8 + Math.cos(b * 3.1 + who) * 0.3);
        float pulse = Mth.sin((float) (state.time * (0.045 + dice(who, 6) * 0.03) + dice(who, 7) * 7.0));
        float bright = Mth.clamp(pulse * 1.5f, 0.0f, 1.0f) * glow;
        if (bright < 0.02f) {
            return;
        }
        float size = 0.15f + 0.08f * bright;
        int color = ARGB.color((int) (bright * 255.0f), 255, 255, 255);
        Vector3f n = new Vector3f(0.0f, 1.0f, 0.0f);
        float u0 = 208.0f / 256.0f;
        float u1 = 240.0f / 256.0f;
        for (int i = 0; i < 4; i++) {
            float sx = i == 0 || i == 3 ? -size : size;
            float sy = i < 2 ? -size : size;
            Vector3f at = new Vector3f(x, y, z).add(new Vector3f(across).mul(sx)).add(new Vector3f(upward).mul(sy));
            vertex(pose, buffer, at, sx < 0.0f ? u0 : u1, sy < 0.0f ? 32.0f / 128.0f : 0.0f, n, LightCoordsUtil.FULL_BRIGHT, color);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, Vector3f normal, int light, int color) {
        buffer.addVertex(pose, at.x, at.y, at.z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, normal.x, normal.y, normal.z);
    }
}
