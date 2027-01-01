package io.github.sirschrolli.kingdomsatwar.client.renderer.festival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.sky.LateGlow;
import io.github.sirschrolli.kingdomsatwar.festival.crown.SkyPlan;
import io.github.sirschrolli.kingdomsatwar.festival.crown.SkyShowEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

/**
 * Malt den Himmel eines Feuerwerks (seit 2.0). Kein Funke wird gespeichert: Wo jeder gerade ist, folgt allein aus der Zeit – so sehen alle dasselbe, und es kostet fast nichts.
 * Jeder Funke ist ein Lichthof mit hellem Kern und einem Schweif, der dem eigenen Weg folgt; dazu der Drache und die Krone aus Funken.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class SkyShowRenderer extends EntityRenderer<SkyShowEntity, SkyShowRenderer.State> {
    private static final Identifier SPARKS = KingdomsAtWar.id("textures/entity/crown/sparks.png");

    public static class State extends EntityRenderState {
        public int plan;
        public int seed;
        public float age;
        public float turn;
        public List<SkyPlan.Shell> shells = List.of();
    }

    public SkyShowRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Crowning.SKY_SHOW.get(), SkyShowRenderer::new);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SkyShowEntity show, State state, float partialTicks) {
        super.extractRenderState(show, state, partialTicks);
        state.plan = show.plan();
        state.seed = show.seed();
        state.age = (float) show.age(partialTicks) - 1.0f;
        state.turn = show.turn();
        state.shells = show.shells();
    }

    @Override
    protected boolean affectedByCulling(SkyShowEntity show) {
        return false;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.age < -SkyPlan.RISE || state.age > SkyPlan.length(state.plan)) {
            return;
        }
        Vector3f right = new Vector3f(1.0f, 0.0f, 0.0f).rotate(camera.orientation);
        Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f).rotate(camera.orientation);
        Vector3f eye = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z));
        ParticleStatus status = Minecraft.getInstance().options.particles().get();
        float share = status == ParticleStatus.ALL ? 1.0f : status == ParticleStatus.DECREASED ? 0.6f : 0.35f;
        int plan = state.plan;
        int seed = state.seed;
        float age = state.age;
        List<SkyPlan.Shell> shells = state.shells;
        float turn = state.turn * Mth.DEG_TO_RAD;
        // (erst nach den Wolken, sonst legen sie sich über die Funken)
        LateGlow.submit(SPARKS, poseStack, (pose, buffer) -> new Sky(pose, buffer, eye, right, up, turn, share, seed).paint(plan, age, shells));
        super.submit(state, poseStack, collector, camera);
    }

    /** Eine Zahl zwischen 0 und 1, für jeden Funken eine andere und immer dieselbe. */
    private static float any(int seed, int i, int k) {
        int h = seed * 374761393 + i * 668265263 + k * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / 16777216.0f;
    }

    private static float smooth(float from, float to, float x) {
        float t = Mth.clamp((x - from) / (to - from), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    /** Ein Pinsel für ein Bild des Himmels. */
    private static final class Sky {
        // (die Bilder auf der Textur, 128 × 64: Lichthof, Kern, Blitz; darunter der Schweif)
        private static final float[] HALO = {0.5f / 128, 31.5f / 128, 0.5f / 64, 31.5f / 64};
        private static final float[] CORE = {32.5f / 128, 63.5f / 128, 0.5f / 64, 31.5f / 64};
        private static final float[] FLASH = {64.5f / 128, 95.5f / 128, 0.5f / 64, 31.5f / 64};
        private static final float[] TAIL = {0.5f / 128, 127.5f / 128, 32.5f / 64, 63.5f / 64};
        private static final float GOLDEN = 2.3999632f;

        private final PoseStack.Pose pose;
        private final VertexConsumer buffer;
        private final Vector3f eye;
        private final Vector3f right;
        private final Vector3f up;
        private final float sin;
        private final float cos;
        private final float share;
        private final int seed;

        private Sky(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, Vector3f right, Vector3f up, float turn, float share, int seed) {
            this.pose = pose;
            this.buffer = buffer;
            this.eye = eye;
            this.right = right;
            this.up = up;
            this.sin = Mth.sin(turn);
            this.cos = Mth.cos(turn);
            this.share = share;
            this.seed = seed;
        }

        private void paint(int plan, float age, List<SkyPlan.Shell> shells) {
            if (plan == SkyPlan.FOUNTAIN) {
                this.fountain(age);
                return;
            }
            for (SkyPlan.Shell shell : shells) {
                if (age < shell.launch()) {
                    break;                                                                     // (nach dem Start geordnet)
                }
                if (age < shell.burst()) {
                    this.rocket(shell, age);
                } else if (age < shell.end()) {
                    this.burst(shell, age - shell.burst());
                }
            }
            if (plan == SkyPlan.CORONATION && age > SkyPlan.DRAGON_FROM - 30 && age < SkyPlan.DRAGON_TO + 34) {
                this.dragon(age);
            }
        }

        // ---------------------------------------------------------------- Farbe auf den Himmel

        private float worldX(float x, float z) {
            return -this.sin * z - this.cos * x;
        }

        private float worldZ(float x, float z) {
            return this.cos * z - this.sin * x;
        }

        private void vertex(float x, float y, float z, float u, float v, int color) {
            this.buffer.addVertex(this.pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(this.pose, 0.0f, 1.0f, 0.0f);
        }

        /** Ein Bild, das der Kamera zugewandt ist (Ort in der Welt, vom Platz aus). */
        private void card(float x, float y, float z, float r, int rgb, float light, float[] uv) {
            if (light <= 0.012f || r <= 0.0f) {
                return;
            }
            int color = ARGB.color(Mth.clamp(Math.round(255.0f * light), 0, 255), rgb);
            float rx = this.right.x * r;
            float ry = this.right.y * r;
            float rz = this.right.z * r;
            float ux = this.up.x * r;
            float uy = this.up.y * r;
            float uz = this.up.z * r;
            this.vertex(x - rx - ux, y - ry - uy, z - rz - uz, uv[0], uv[3], color);
            this.vertex(x + rx - ux, y + ry - uy, z + rz - uz, uv[1], uv[3], color);
            this.vertex(x + rx + ux, y + ry + uy, z + rz + uz, uv[1], uv[2], color);
            this.vertex(x - rx + ux, y - ry + uy, z - rz + uz, uv[0], uv[2], color);
        }

        /** Ein Funke: Lichthof in seiner Farbe, darin ein fast weißer Kern. */
        private void spark(float x, float y, float z, float size, int rgb, float light) {
            this.card(x, y, z, size * 2.3f, rgb, light * 0.55f, HALO);
            this.card(x, y, z, size * 0.9f, ARGB.srgbLerp(0.62f, rgb, 0xFFFFFF), light, CORE);
        }

        /** Ein Schweif vom Kopf zum Ende, hinten dunkel. */
        private void tail(float ax, float ay, float az, float bx, float by, float bz, float width, int rgb, float light, float from, float to) {
            if (light <= 0.012f) {
                return;
            }
            float dx = bx - ax;
            float dy = by - ay;
            float dz = bz - az;
            float vx = ax - this.eye.x;
            float vy = ay - this.eye.y;
            float vz = az - this.eye.z;
            float sx = dy * vz - dz * vy;
            float sy = dz * vx - dx * vz;
            float sz = dx * vy - dy * vx;
            float length = Mth.sqrt(sx * sx + sy * sy + sz * sz);
            if (length < 1.0e-4f) {
                return;
            }
            float k = width / length;
            sx *= k;
            sy *= k;
            sz *= k;
            int color = ARGB.color(Mth.clamp(Math.round(255.0f * light), 0, 255), rgb);
            float u0 = Mth.lerp(from, TAIL[0], TAIL[1]);
            float u1 = Mth.lerp(to, TAIL[0], TAIL[1]);
            this.vertex(ax + sx, ay + sy, az + sz, u0, TAIL[2], color);
            this.vertex(ax - sx, ay - sy, az - sz, u0, TAIL[3], color);
            this.vertex(bx - sx, by - sy, bz - sz, u1, TAIL[3], color);
            this.vertex(bx + sx, by + sy, bz + sz, u1, TAIL[2], color);
        }

        // ---------------------------------------------------------------- Raketen

        /** Wo die Rakete nach diesem Anteil ihres Wegs ist: erst schnell, oben fast still. */
        private static float risen(float u) {
            return 1.0f - (1.0f - u) * (1.0f - u);
        }

        private void rocket(SkyPlan.Shell shell, float age) {
            float span = shell.burst() - shell.launch();
            float u = (age - shell.launch()) / span;
            float lx = 0.0f;
            float ly = 0.0f;
            float lz = 0.0f;
            for (int i = 0; i < 9; i++) {
                float at = u - i * 0.055f;
                if (at < 0.0f) {
                    break;
                }
                float k = risen(at);
                float sway = Mth.sin(at * 19.0f + shell.seed()) * 0.16f * at;
                float x = Mth.lerp(k, shell.fromX(), shell.x()) + sway;
                float y = 1.0f + k * (shell.y() - 1.0f);
                float z = Mth.lerp(k, shell.fromZ(), shell.z()) + sway;
                float wx = this.worldX(x, z);
                float wz = this.worldZ(x, z);
                if (i > 0) {
                    this.tail(lx, ly, lz, wx, y, wz, 0.24f, SkyPlan.GOLD, 0.95f, (i - 1) / 9.0f, i / 9.0f);
                } else {
                    this.spark(wx, y, wz, 0.42f, SkyPlan.GOLD, 1.0f);
                }
                lx = wx;
                ly = y;
                lz = wz;
            }
            // was von ihr herabrieselt
            for (int i = 0; i < 26 * this.share; i++) {
                float born = any(shell.seed(), i, 7) * 0.95f;
                float old = (u - born) * span;
                if (old < 0.0f || old > 15.0f) {
                    continue;
                }
                float k = risen(born);
                float x = Mth.lerp(k, shell.fromX(), shell.x()) + (any(shell.seed(), i, 8) - 0.5f) * old * 0.09f;
                float z = Mth.lerp(k, shell.fromZ(), shell.z()) + (any(shell.seed(), i, 9) - 0.5f) * old * 0.09f;
                float y = 1.0f + k * (shell.y() - 1.0f) - old * old * 0.012f;
                this.card(this.worldX(x, z), y, this.worldZ(x, z), 0.20f, SkyPlan.ORANGE, 0.9f * (1.0f - old / 15.0f), CORE);
            }
        }

        // ---------------------------------------------------------------- Blüten

        private void burst(SkyPlan.Shell shell, float a) {
            float cx = this.worldX(shell.x(), shell.z());
            float cy = shell.y();
            float cz = this.worldZ(shell.x(), shell.z());
            // der Blitz, mit dem sie platzt, und sein Schein auf dem Dunst dahinter
            if (a < 9.0f) {
                float f = 1.0f - a / 9.0f;
                this.card(cx, cy, cz, 7.5f * shell.size() * (0.55f + 0.45f * (1.0f - f)), ARGB.srgbLerp(0.55f, shell.color(), 0xFFFFFF), 0.85f * f * f, HALO);
                this.card(cx, cy, cz, 3.2f * shell.size(), 0xFFFFFF, f * f, FLASH);
            }
            if (a < 30.0f) {
                float f = smooth(0.0f, 3.0f, a) * (1.0f - a / 30.0f);
                this.card(cx, cy, cz, 30.0f * shell.size(), shell.color(), 0.14f * f, HALO);
            }
            switch (shell.kind()) {
                case PEONY -> {
                    this.ball(shell, a, Math.round(165 * shell.size()), 13.5f * shell.size(), 0.90f, 0.050f, 5.0f, 0.42f, shell.color(), shell.second(), 0);
                    this.ball(shell, a, 46, 5.6f * shell.size(), 0.89f, 0.045f, 3.0f, 0.38f, shell.second(), shell.second(), 50);
                }
                case RING -> {
                    this.ring(shell, a);
                    this.ball(shell, a, 62, 6.4f * shell.size(), 0.89f, 0.045f, 4.0f, 0.40f, shell.second(), shell.second(), 50);
                }
                case WILLOW -> this.willow(shell, a, Math.round(104 * shell.size()), 12.5f * shell.size(), 0.935f, 0.115f, 25.0f);
                case BROCADE -> this.willow(shell, a, Math.round(150 * shell.size()), 18.5f * shell.size(), 0.935f, 0.085f, 30.0f);
                case PALM -> this.palm(shell, a);
                case CRACKLE -> this.crackle(shell, a);
                case RAIN -> this.rain(shell, a);
                case CROWN -> this.crown(shell, a, cx, cy, cz);
            }
        }

        /** Nach allen Seiten, erst schnell, dann schwebend. */
        private void ball(SkyPlan.Shell shell, float a, int wish, float reach, float drag, float sink, float length, float size, int first, int second, int salt) {
            int count = Math.round(wish * this.share);
            float life = shell.kind().life;
            float t = a / life;
            float k = 1.0f - (float) Math.pow(drag, a);
            float fall = sink * (a - k / (1.0f - drag));
            float b = Math.max(0.0f, a - length);
            float kb = 1.0f - (float) Math.pow(drag, b);
            float fallB = sink * (b - kb / (1.0f - drag));
            int rgb = ARGB.srgbLerp(smooth(0.30f, 0.52f, t), first, second);
            rgb = ARGB.srgbLerp(1.0f - smooth(0.0f, 5.0f, a), rgb, 0xFFFFFF);
            float light = 1.0f - smooth(0.62f, 1.0f, t);
            float spin = any(shell.seed(), 1, salt) * 6.28f;
            for (int i = 0; i < count; i++) {
                float h = 1.0f - 2.0f * (i + 0.5f) / count;
                float r = Mth.sqrt(Math.max(0.0f, 1.0f - h * h));
                float phi = i * GOLDEN + spin;
                float far = reach * (0.90f + 0.16f * any(shell.seed(), i, salt + 2));
                float dx = Mth.cos(phi) * r * far;
                float dy = h * far;
                float dz = Mth.sin(phi) * r * far;
                float x = shell.x() + dx * k;
                float y = shell.y() + dy * k - fall;
                float z = shell.z() + dz * k;
                float glitter = t < 0.5f ? 1.0f : 0.55f + 0.45f * Mth.sin(a * 1.9f + i * 2.4f);
                float l = light * glitter;
                float wx = this.worldX(x, z);
                float wz = this.worldZ(x, z);
                float s = size * (1.0f - 0.35f * t);
                this.spark(wx, y, wz, s, rgb, l);
                float bx = shell.x() + dx * kb;
                float bz = shell.z() + dz * kb;
                this.tail(wx, y, wz, this.worldX(bx, bz), shell.y() + dy * kb - fallB, this.worldZ(bx, bz), s * 0.55f, rgb, 0.62f * light, 0.0f, 1.0f);
            }
        }

        private void ring(SkyPlan.Shell shell, float a) {
            int count = Math.round(78 * this.share);
            float t = a / shell.kind().life;
            float k = 1.0f - (float) Math.pow(0.90f, a);
            float kb = 1.0f - (float) Math.pow(0.90f, Math.max(0.0f, a - 4.0f));
            float fall = 0.05f * (a - k / 0.10f);
            float reach = 15.5f * shell.size();
            float tilt = (any(shell.seed(), 2, 0) - 0.5f) * 1.9f;
            float lean = 0.35f + any(shell.seed(), 3, 0) * 0.5f;
            int rgb = ARGB.srgbLerp(1.0f - smooth(0.0f, 5.0f, a), shell.color(), 0xFFFFFF);
            float light = 1.0f - smooth(0.62f, 1.0f, t);
            for (int i = 0; i < count; i++) {
                float phi = i * Mth.TWO_PI / count;
                // ein Kreis, um die Sehachse geneigt und etwas nach vorn gekippt
                float px = Mth.cos(phi);
                float pz = Mth.sin(phi);
                float y0 = pz * Mth.sin(lean);
                float z0 = pz * Mth.cos(lean);
                float dx = (px * Mth.cos(tilt) - y0 * Mth.sin(tilt)) * reach;
                float dy = (px * Mth.sin(tilt) + y0 * Mth.cos(tilt)) * reach;
                float dz = z0 * reach;
                float x = shell.x() + dx * k;
                float y = shell.y() + dy * k - fall;
                float z = shell.z() + dz * k;
                float wx = this.worldX(x, z);
                float wz = this.worldZ(x, z);
                this.spark(wx, y, wz, 0.46f, rgb, light);
                float bx = shell.x() + dx * kb;
                float bz = shell.z() + dz * kb;
                this.tail(wx, y, wz, this.worldX(bx, bz), shell.y() + dy * kb - fall, this.worldZ(bx, bz), 0.28f, rgb, 0.6f * light, 0.0f, 1.0f);
            }
        }

        /** Goldene Zweige: Jeder Schweif folgt dem Bogen, den sein Funke geflogen ist. */
        private void willow(SkyPlan.Shell shell, float a, int wish, float reach, float drag, float sink, float length) {
            int count = Math.round(wish * this.share);
            float life = shell.kind().life;
            float t = a / life;
            float light = 1.0f - smooth(0.50f, 1.0f, t);
            int steps = 5;
            float[] ks = new float[steps + 1];
            float[] falls = new float[steps + 1];
            for (int j = 0; j <= steps; j++) {
                float b = Math.max(0.0f, a - length * j / steps);
                ks[j] = 1.0f - (float) Math.pow(drag, b);
                falls[j] = sink * (b - ks[j] / (1.0f - drag));
            }
            for (int i = 0; i < count; i++) {
                float h = 1.0f - 2.0f * (i + 0.5f) / count;
                float r = Mth.sqrt(Math.max(0.0f, 1.0f - h * h));
                float phi = i * GOLDEN + shell.seed();
                float far = reach * (0.72f + 0.34f * any(shell.seed(), i, 2));
                float dx = Mth.cos(phi) * r * far;
                float dy = h * far * 0.9f + reach * 0.16f;
                float dz = Mth.sin(phi) * r * far;
                float glitter = 0.72f + 0.28f * Mth.sin(a * 1.3f + i * 2.4f);
                float lx = 0.0f;
                float ly = 0.0f;
                float lz = 0.0f;
                for (int j = 0; j <= steps; j++) {
                    float x = shell.x() + dx * ks[j];
                    float y = shell.y() + dy * ks[j] - falls[j];
                    float z = shell.z() + dz * ks[j];
                    float wx = this.worldX(x, z);
                    float wz = this.worldZ(x, z);
                    if (j == 0) {
                        this.spark(wx, y, wz, 0.40f, shell.color(), light * glitter);
                    } else {
                        this.tail(lx, ly, lz, wx, y, wz, 0.25f, shell.color(), 0.85f * light, (j - 1.0f) / steps, (float) j / steps);
                    }
                    lx = wx;
                    ly = y;
                    lz = wz;
                }
                // was sich unterwegs löst und funkelt
                float born = (a + i * 1.7f) % 17.0f;
                float b = a - born;
                if (b > 4.0f && i % 2 == 0) {
                    float kb = 1.0f - (float) Math.pow(drag, b);
                    float x = shell.x() + dx * kb;
                    float z = shell.z() + dz * kb;
                    float y = shell.y() + dy * kb - sink * (b - kb / (1.0f - drag)) - born * born * 0.006f;
                    this.card(this.worldX(x, z), y, this.worldZ(x, z), 0.26f, shell.second(), light * (1.0f - born / 17.0f) * (any(shell.seed(), i, (int) a) > 0.4f ? 1.0f : 0.2f), CORE);
                }
            }
        }

        private void palm(SkyPlan.Shell shell, float a) {
            int arms = 13;
            float t = a / shell.kind().life;
            float light = 1.0f - smooth(0.55f, 1.0f, t);
            float reach = 15.0f * shell.size();
            int steps = 7;
            for (int i = 0; i < arms; i++) {
                float phi = i * Mth.TWO_PI / arms + shell.seed();
                float rise = 0.20f + 0.75f * any(shell.seed(), i, 4);
                float flat = Mth.sqrt(1.0f - rise * rise * 0.8f);
                float lx = 0.0f;
                float ly = 0.0f;
                float lz = 0.0f;
                for (int j = 0; j <= steps; j++) {
                    float b = Math.max(0.0f, a - 24.0f * j / steps);
                    float k = 1.0f - (float) Math.pow(0.94f, b);
                    float x = shell.x() + Mth.cos(phi) * flat * reach * k;
                    float z = shell.z() + Mth.sin(phi) * flat * reach * k;
                    float y = shell.y() + rise * reach * k - 0.135f * (b - k / 0.06f);
                    float wx = this.worldX(x, z);
                    float wz = this.worldZ(x, z);
                    if (j == 0) {
                        this.spark(wx, y, wz, 0.72f, shell.color(), light);
                    } else {
                        this.tail(lx, ly, lz, wx, y, wz, 0.62f, shell.color(), 0.95f * light, (j - 1.0f) / steps, (float) j / steps);
                    }
                    lx = wx;
                    ly = y;
                    lz = wz;
                }
            }
            this.ball(shell, a, 40, 5.0f * shell.size(), 0.89f, 0.05f, 3.0f, 0.36f, shell.second(), shell.second(), 50);
        }

        private void crackle(SkyPlan.Shell shell, float a) {
            int count = Math.round(120 * shell.size() * this.share);
            float k = 1.0f - (float) Math.pow(0.90f, a);
            float fall = 0.05f * (a - k / 0.10f);
            float reach = 13.0f * shell.size();
            for (int i = 0; i < count; i++) {
                float h = 1.0f - 2.0f * (i + 0.5f) / count;
                float r = Mth.sqrt(Math.max(0.0f, 1.0f - h * h));
                float phi = i * GOLDEN;
                float far = reach * (0.55f + 0.5f * any(shell.seed(), i, 2));
                float pop = 15.0f + 32.0f * any(shell.seed(), i, 3);
                float x = shell.x() + Mth.cos(phi) * r * far * k;
                float y = shell.y() + h * far * k - fall;
                float z = shell.z() + Mth.sin(phi) * r * far * k;
                float wx = this.worldX(x, z);
                float wz = this.worldZ(x, z);
                if (a < pop) {
                    this.spark(wx, y, wz, 0.30f, shell.color(), 0.8f);
                } else if (a < pop + 7.0f) {
                    float f = 1.0f - (a - pop) / 7.0f;
                    this.card(wx, y, wz, 1.25f * (0.6f + 0.4f * f), shell.second(), f, FLASH);
                    for (int j = 0; j < 3; j++) {
                        float q = (1.0f - f) * 1.9f;
                        this.card(wx + (any(shell.seed(), i, 10 + j) - 0.5f) * 2.0f * q, y + (any(shell.seed(), i, 20 + j) - 0.5f) * 2.0f * q, wz + (any(shell.seed(), i, 30 + j) - 0.5f) * 2.0f * q,
                                0.22f, shell.second(), f, CORE);
                    }
                }
            }
        }

        /** Silber, das in der Luft steht und blinkend herabsinkt. */
        private void rain(SkyPlan.Shell shell, float a) {
            int count = Math.round(210 * shell.size() * this.share);
            float t = a / shell.kind().life;
            float k = 1.0f - (float) Math.pow(0.92f, a);
            float light = 1.0f - smooth(0.70f, 1.0f, t);
            for (int i = 0; i < count; i++) {
                float h = 1.0f - 2.0f * any(shell.seed(), i, 1);
                float r = Mth.sqrt(Math.max(0.0f, 1.0f - h * h));
                float phi = any(shell.seed(), i, 2) * Mth.TWO_PI;
                float far = (float) Math.cbrt(any(shell.seed(), i, 3)) * shell.size();
                float x = shell.x() + Mth.cos(phi) * r * far * 17.0f * k + Mth.sin(a * 0.05f + i) * 0.5f;
                float z = shell.z() + Mth.sin(phi) * r * far * 12.0f * k;
                float y = shell.y() + h * far * 6.5f * k - (0.085f + 0.07f * any(shell.seed(), i, 4)) * Math.max(0.0f, a - 6.0f);
                float blink = Mth.sin(a * (0.5f + 0.7f * any(shell.seed(), i, 5)) + i * 1.7f);
                float l = light * (blink > 0.35f ? 1.0f : 0.16f);
                this.spark(this.worldX(x, z), y, this.worldZ(x, z), 0.36f, (i & 3) == 0 ? shell.second() : shell.color(), l);
            }
        }

        // ---------------------------------------------------------------- Die Krone

        /** Sie geht auf, steht und dreht sich, dann rieselt sie herab. */
        private void crown(SkyPlan.Shell shell, float a, float cx, float cy, float cz) {
            float t = a / shell.kind().life;
            float open = 1.0f - (float) Math.pow(0.84f, a);
            float light = 1.0f - smooth(0.66f, 1.0f, t);
            float turn = a * 0.011f;
            float drop = Math.max(0.0f, a - 112.0f);
            float radius = 11.5f * shell.size();
            this.card(cx, cy + 3.0f, cz, 24.0f, SkyPlan.GOLD, 0.20f * light * open, HALO);
            int n = 0;
            for (int ring = 0; ring < 3; ring++) {
                float h = (ring == 0 ? -3.6f : ring == 1 ? 0.0f : -1.8f) * shell.size();
                int count = ring == 2 ? 24 : 84;
                for (int i = 0; i < count; i++) {
                    float phi = i * Mth.TWO_PI / count;
                    boolean gem = ring == 2;
                    int rgb = gem ? i % 3 == 0 ? SkyPlan.RED : i % 3 == 1 ? SkyPlan.BLUE : SkyPlan.GREEN : SkyPlan.GOLD;
                    this.jewel(shell, cx, cy, cz, phi, radius, h, turn, open, drop, light, gem ? 0.85f : 0.46f, rgb, a, n++);
                }
            }
            // acht Zacken, die vier großen mit einer Perle
            for (int p = 0; p < 8; p++) {
                boolean tall = p % 2 == 0;
                float top = (tall ? 8.6f : 5.4f) * shell.size();
                float middle = p * Mth.TWO_PI / 8.0f;
                for (int i = 1; i <= 13; i++) {
                    float u = i / 13.0f;
                    for (int s = -1; s <= 1; s += 2) {
                        // (die Flanken schwingen nach innen: So sieht eine Zacke aus)
                        float wide = (1.0f - u) * (1.0f - 0.45f * Mth.sin(u * Mth.PI)) * Mth.TWO_PI / 16.0f;
                        this.jewel(shell, cx, cy, cz, middle + s * wide, radius + 0.9f * u, top * u, turn, open, drop, light, 0.44f, SkyPlan.GOLD, a, n++);
                    }
                }
                this.jewel(shell, cx, cy, cz, middle, radius + 1.0f, top + 0.9f, turn, open, drop, light, tall ? 1.15f : 0.85f, SkyPlan.WHITE, a, n++);
                if (tall) {
                    this.jewel(shell, cx, cy, cz, middle, radius + 0.5f, 2.9f * shell.size(), turn, open, drop, light, 0.95f, p % 4 == 0 ? SkyPlan.RED : SkyPlan.BLUE, a, n++);
                }
            }
        }

        private void jewel(SkyPlan.Shell shell, float cx, float cy, float cz, float phi, float radius, float h, float turn, float open, float drop, float light, float size, int rgb, float a, int i) {
            float q = any(shell.seed(), i, 1);
            float out = open + drop * 0.0016f * (1.0f + q);
            float x = cx + Mth.cos(phi + turn) * radius * out;
            float z = cz + Mth.sin(phi + turn) * radius * out;
            float y = cy + h * open - drop * drop * (0.0012f + 0.0011f * q);
            float glitter = 0.74f + 0.26f * Mth.sin(a * (0.5f + q) + i * 2.4f);
            this.spark(x, y, z, size, rgb, light * glitter);
            if (drop > 0.0f) {
                this.tail(x, y, z, x, y + 0.5f + drop * 0.045f, z, size * 0.5f, rgb, 0.6f * light, 0.0f, 1.0f);
            } else if (a < 16.0f) {
                float b = 1.0f - (float) Math.pow(0.84f, Math.max(0.0f, a - 3.0f));
                this.tail(x, y, z, cx + Mth.cos(phi + turn) * radius * b, cy + h * b, cz + Mth.sin(phi + turn) * radius * b, size * 0.5f, rgb, 0.7f, 0.0f, 1.0f);
            }
        }

        // ---------------------------------------------------------------- Die Fontäne

        private void fountain(float age) {
            if (age < 0.0f) {
                return;
            }
            float force = smooth(0.0f, 14.0f, age) * (1.0f - smooth(SkyPlan.FOUNTAIN_TICKS - 40.0f, SkyPlan.FOUNTAIN_TICKS, age));
            int count = Math.round(92 * this.share);
            float loop = 26.0f;
            for (int i = 0; i < count; i++) {
                float phase = (age + any(this.seed, i, 1) * loop) % loop;
                int round = (int) ((age + any(this.seed, i, 1) * loop) / loop);
                float born = age - phase;
                if (born < 0.0f || born > SkyPlan.FOUNTAIN_TICKS) {
                    continue;
                }
                float phi = any(this.seed + round, i, 2) * Mth.TWO_PI;
                float wide = (0.018f + 0.050f * any(this.seed + round, i, 3)) * (0.5f + 0.5f * force);
                float rise = (0.40f + 0.13f * any(this.seed + round, i, 4)) * (0.45f + 0.55f * force);
                float x = Mth.cos(phi) * wide * phase;
                float z = Mth.sin(phi) * wide * phase;
                float y = 0.25f + rise * phase - 0.0165f * phase * phase;
                float light = (1.0f - phase / loop) * Math.min(1.0f, force * 1.4f);
                if (y < 0.0f) {
                    continue;
                }
                int rgb = ARGB.srgbLerp(phase / loop, SkyPlan.WHITE, SkyPlan.GOLD);
                float b = Math.max(0.0f, phase - 2.6f);
                this.card(x, y, z, 0.15f, rgb, light, CORE);
                this.tail(x, y, z, Mth.cos(phi) * wide * b, 0.25f + rise * b - 0.0165f * b * b, Mth.sin(phi) * wide * b, 0.055f, rgb, light, 0.0f, 1.0f);
            }
            this.card(0.0f, 0.5f, 0.0f, 1.5f, SkyPlan.GOLD, 0.55f * force * (0.85f + 0.15f * Mth.sin(age * 1.7f)), HALO);
            this.card(0.0f, 1.8f, 0.0f, 3.6f, SkyPlan.ORANGE, 0.16f * force, HALO);
        }

        // ---------------------------------------------------------------- Der Drache

        private static final int SEGMENTS = 54;
        /** So viele Ticks liegt ein Glied hinter dem vorigen. */
        private static final float LAG = 0.84f;
        /** So viel größer als in den Zahlen unten ist er. */
        private static final float BIG = 1.55f;

        private final float[] point = new float[3];
        /** Die Zeit an seiner Nase: Danach richtet sich, wie sich der Leib gerade windet. */
        private float nose;

        private static float thick(int i) {
            float u = i / (float) (SEGMENTS - 1);
            if (u < 0.08f) {
                return 0.95f;
            }
            if (u < 0.26f) {
                return Mth.lerp((u - 0.08f) / 0.18f, 0.72f, 0.95f);
            }
            if (u < 0.42f) {
                return Mth.lerp((u - 0.26f) / 0.16f, 0.95f, 1.65f);
            }
            return Mth.lerp((u - 0.42f) / 0.58f, 1.65f, 0.10f);
        }

        /** Ein Glied: wo es ist und wohin vorn, rechts und oben zeigen (in den Maßen des Plans). */
        private void link(float time, float[] out) {
            SkyPlan.dragon(time + 0.6f, this.point);
            float fx = this.point[0];
            float fy = this.point[1];
            float fz = this.point[2];
            SkyPlan.dragon(time - 0.6f, this.point);
            fx -= this.point[0];
            fy -= this.point[1];
            fz -= this.point[2];
            SkyPlan.dragon(time, this.point);
            float length = Math.max(1.0e-4f, Mth.sqrt(fx * fx + fy * fy + fz * fz));
            fx /= length;
            fy /= length;
            fz /= length;
            // in der Kurve legt er sich hinein
            float[] ahead = new float[3];
            SkyPlan.dragon(time + 7.0f, ahead);
            float bend = (ahead[0] - this.point[0]) * fz - (ahead[2] - this.point[2]) * fx;
            float roll = Mth.clamp(bend * 0.16f, -0.9f, 0.9f);
            float sx = fz;
            float sz = -fx;
            float flat = Math.max(1.0e-4f, Mth.sqrt(sx * sx + sz * sz));
            sx /= flat;
            sz /= flat;
            // oben = vorn × rechts
            float ux = fy * sz;
            float uy = fz * sx - fx * sz;
            float uz = -fy * sx;
            float cr = Mth.cos(roll);
            float sr = Mth.sin(roll);
            // der Leib windet sich, nach hinten immer mehr
            float back = Math.max(0.0f, (this.nose - time) / (SEGMENTS * LAG));
            float wind = Mth.sin(this.nose * 0.19f - back * 7.5f) * Math.min(1.0f, back * 2.2f) * 1.1f;
            float rise = Mth.cos(this.nose * 0.15f - back * 6.0f) * Math.min(1.0f, back * 2.0f) * 0.8f;
            out[0] = this.point[0];
            out[1] = this.point[1];
            out[2] = this.point[2];
            out[3] = fx;
            out[4] = fy;
            out[5] = fz;
            out[6] = sx * cr - ux * sr;
            out[7] = -uy * sr;
            out[8] = sz * cr - uz * sr;
            out[9] = ux * cr + sx * sr;
            out[10] = uy * cr;
            out[11] = uz * cr + sz * sr;
            for (int k = 0; k < 3; k++) {
                out[k] += out[6 + k] * wind + out[9 + k] * rise;
            }
        }

        /** Ein Funke am Leib: so weit vorn, rechts und oben von diesem Glied. */
        private void scale(float[] l, float f, float s, float u, float size, int rgb, float light) {
            float x = l[0] + (l[3] * f + l[6] * s + l[9] * u) * BIG;
            float y = l[1] + (l[4] * f + l[7] * s + l[10] * u) * BIG;
            float z = l[2] + (l[5] * f + l[8] * s + l[11] * u) * BIG;
            this.spark(this.worldX(x, z), y, this.worldZ(x, z), size * 1.2f, rgb, light);
        }

        private void dragon(float age) {
            float light = smooth(SkyPlan.DRAGON_FROM - 30.0f, SkyPlan.DRAGON_FROM + 10.0f, age) * (1.0f - smooth(SkyPlan.DRAGON_TO - 2.0f, SkyPlan.DRAGON_TO + 10.0f, age));
            if (light <= 0.0f) {
                this.embers(age, 1.0f);
                return;
            }
            this.nose = age;
            float[] l = new float[12];
            for (int i = 0; i < SEGMENTS; i++) {
                this.link(age - i * LAG, l);
                float r = thick(i);
                int around = i < 4 ? 0 : r > 1.1f ? 11 : r > 0.55f ? 8 : 5;
                int rgb = ARGB.srgbLerp(i / (float) SEGMENTS, SkyPlan.GOLD, SkyPlan.RED);
                for (int j = 0; j < around; j++) {
                    float phi = (j + (i & 1) * 0.5f) * Mth.TWO_PI / around;
                    float glitter = 0.66f + 0.34f * Mth.sin(age * 0.9f + i * 1.7f + j * 2.9f);
                    float under = Mth.sin(phi);
                    this.scale(l, 0.0f, Mth.cos(phi) * r, under * r, 0.34f, under < -0.35f ? SkyPlan.GOLD : rgb, light * glitter);
                }
                if (i > 4 && i % 2 == 0) {
                    this.scale(l, -0.25f, 0.0f, r + 0.62f, 0.42f, SkyPlan.WHITE, light);              // der Kamm
                }
                if (i == SEGMENTS - 1) {
                    for (int s = -1; s <= 1; s++) {
                        this.scale(l, -0.9f - (s == 0 ? 0.7f : 0.0f), s * 0.75f, 0.0f, 0.5f, SkyPlan.ORANGE, light);
                    }
                }
            }
            // der Kopf
            this.link(age, l);
            boolean roars = age > 926.0f && age < 986.0f;
            float jaw = roars ? 0.55f : 0.16f;
            for (int i = 0; i <= 7; i++) {
                float u = i / 7.0f;
                float wide = Mth.lerp(u, 0.86f, 0.34f);
                float f = -0.5f + 3.9f * u;
                for (int s = -1; s <= 1; s += 2) {
                    this.scale(l, f, s * wide, 0.42f - 0.15f * u, 0.36f, SkyPlan.GOLD, light);
                    this.scale(l, f * 0.92f, s * wide * 0.85f, -0.20f - jaw * u * 2.0f, 0.34f, SkyPlan.ORANGE, light);
                }
                this.scale(l, f, 0.0f, 0.95f - 0.42f * u, 0.34f, SkyPlan.GOLD, light);
            }
            for (int s = -1; s <= 1; s += 2) {
                this.scale(l, 0.9f, s * 0.72f, 0.80f, 0.62f, SkyPlan.CYAN, light);
                this.scale(l, 3.5f, s * 0.26f, 0.48f, 0.34f, SkyPlan.WHITE, light);
                for (int i = 0; i <= 7; i++) {
                    float u = i / 7.0f;
                    this.scale(l, -0.5f - 3.2f * u, s * (0.55f + 0.65f * u), 0.85f + 1.35f * u - 0.5f * u * u, 0.40f - 0.14f * u, SkyPlan.WHITE, light);     // Hörner
                }
            }
            if (roars) {
                this.breath(age, l, light);
            }
            this.link(age - 16 * LAG, l);
            this.wing(l, age, light, -1);
            this.wing(l, age, light, 1);
            this.embers(age, 1.0f);
        }

        /** Feuer aus dem Maul: ein Kegel, der vergeht, während der Drache weiterfliegt. */
        private void breath(float age, float[] l, float light) {
            int count = Math.round(130 * this.share);
            float[] b = new float[12];
            for (int i = 0; i < count; i++) {
                float old = (age * 1.0f + i * 0.37f) % 17.0f;
                float born = age - old;
                if (born < 926.0f || born > 980.0f) {
                    continue;
                }
                this.link(born, b);
                int k = (int) (born * 3.0f) + i;
                float way = 3.6f + old * 0.95f;
                float wide = 0.15f + old * 0.13f;
                float s = (any(this.seed, k, 1) - 0.5f) * 2.0f * wide;
                float u = (any(this.seed, k, 2) - 0.5f) * 2.0f * wide + 0.1f;
                float q = old / 17.0f;
                this.scale(b, way, s, u, 0.38f + 0.75f * q, ARGB.srgbLerp(q, 0xFFF3C0, SkyPlan.RED), light * (1.0f - q));
            }
        }

        /** Ein Flügel: Arm, vier Finger, die Haut dazwischen; außen schlägt er später als innen. */
        private void wing(float[] l, float age, float light, int side) {
            float beat = Mth.TWO_PI / 24.0f;
            float inner = 0.18f + 0.62f * Mth.sin(age * beat);
            float outer = 0.05f + 0.85f * Mth.sin(age * beat - 0.85f);
            // (rechts, oben, vorn)
            float[] root = {0.95f, 0.75f, 0.0f};
            float[] elbow = {root[0] + 4.1f * Mth.cos(inner), root[1] + 4.1f * Mth.sin(inner), 1.1f};
            float[] wrist = {elbow[0] + 3.7f * Mth.cos(outer), elbow[1] + 3.7f * Mth.sin(outer), 2.1f};
            float[][] tips = new float[4][];
            float[][] reach = {{7.2f, 0.6f}, {6.6f, -3.0f}, {4.7f, -5.7f}, {1.7f, -7.0f}};
            for (int i = 0; i < 4; i++) {
                float droop = outer - 0.10f * i;
                tips[i] = new float[] {wrist[0] + reach[i][0] * Mth.cos(droop), wrist[1] + reach[i][0] * Mth.sin(droop) - 0.2f * i, wrist[2] + reach[i][1]};
            }
            float[] heel = {root[0] - 0.1f, root[1] - 0.5f, -7.4f};
            this.bone(l, side, root, elbow, 11, 0.46f, SkyPlan.GOLD, light);
            this.bone(l, side, elbow, wrist, 10, 0.44f, SkyPlan.GOLD, light);
            for (int i = 0; i < 4; i++) {
                this.bone(l, side, wrist, tips[i], i == 0 ? 17 : 14, 0.38f, ARGB.srgbLerp(0.35f, SkyPlan.GOLD, SkyPlan.ORANGE), light);
            }
            for (int i = 0; i < 4; i++) {
                float[] a = tips[i];
                float[] b = i == 3 ? heel : tips[i + 1];
                float[] in = i == 3 ? elbow : wrist;
                int n = i == 3 ? 12 : 9;
                for (int j = 1; j < n; j++) {
                    float u = j / (float) n;
                    float sag = (i == 3 ? 0.16f : 0.30f) * 4.0f * u * (1.0f - u);
                    float x = Mth.lerp(u, a[0], b[0]);
                    float y = Mth.lerp(u, a[1], b[1]);
                    float z = Mth.lerp(u, a[2], b[2]);
                    x = Mth.lerp(sag, x, in[0]);
                    y = Mth.lerp(sag, y, in[1]);
                    z = Mth.lerp(sag, z, in[2]);
                    this.scale(l, z, side * x, y, 0.34f, SkyPlan.RED, light);
                    // die Haut
                    for (int m = 1; m <= 6; m++) {
                        float d = m / 7.0f;
                        float glitter = 0.55f + 0.45f * Mth.sin(age * 0.7f + j * 2.1f + m * 3.7f + i);
                        this.scale(l, Mth.lerp(d, z, in[2]), side * Mth.lerp(d, x, in[0]), Mth.lerp(d, y, in[1]), 0.30f, ARGB.srgbLerp(d, SkyPlan.RED, SkyPlan.ORANGE), light * 0.7f * glitter);
                    }
                }
            }
        }

        private void bone(float[] l, int side, float[] a, float[] b, int n, float size, int rgb, float light) {
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n;
                this.scale(l, Mth.lerp(u, a[2], b[2]), side * Mth.lerp(u, a[0], b[0]), Mth.lerp(u, a[1], b[1]), size, rgb, light);
            }
        }

        /** Was er verliert: Funken, die hinter ihm herabsinken. */
        private void embers(float age, float light) {
            int count = Math.round(210 * this.share);
            float loop = 34.0f;
            for (int i = 0; i < count; i++) {
                float old = (age + i * loop / count * 7.0f) % loop;
                float born = age - old;
                if (born < SkyPlan.DRAGON_FROM - 10 || born > SkyPlan.DRAGON_TO) {
                    continue;
                }
                int k = (int) (born * 5.0f) + i * 31;
                float back = any(this.seed, k, 3) * SEGMENTS * LAG;
                SkyPlan.dragon(born - back, this.point);
                float x = this.point[0] + (any(this.seed, k, 4) - 0.5f) * (2.6f + old * 0.05f);
                float y = this.point[1] + (any(this.seed, k, 5) - 0.5f) * 2.0f - old * old * 0.0062f;
                float z = this.point[2] + (any(this.seed, k, 6) - 0.5f) * (2.6f + old * 0.05f);
                float q = old / loop;
                float wx = this.worldX(x, z);
                float wz = this.worldZ(x, z);
                this.card(wx, y, wz, 0.27f, ARGB.srgbLerp(q, SkyPlan.GOLD, SkyPlan.RED), light * (1.0f - q) * (any(this.seed, i, (int) (age * 0.7f)) > 0.25f ? 1.0f : 0.3f), CORE);
            }
        }
    }
}
