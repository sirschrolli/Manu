package io.github.sirschrolli.kingdomsatwar.client.renderer.games;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.games.ArenaPlan;
import io.github.sirschrolli.kingdomsatwar.games.CrowdEntity;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Die Zuschauer der Großen Arena (seit 2.0): gut dreihundert Figuren aus je knapp zwanzig Quadern, in einem einzigen Rutsch gezeichnet. Bild und Quader kommen aus {@code
 * tools/zuschauer.py}; dieselbe Rechnung wie dort bewegt hier die Gelenke. Was hinten liegt, was zu weit weg ist und was die Kamera nicht sieht, wird gar nicht erst gerechnet.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = KingdomsAtWar.MODID, value = net.neoforged.api.distmarker.Dist.CLIENT)
public class CrowdRenderer extends EntityRenderer<CrowdEntity, CrowdRenderer.State> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/crowd/zuschauer.png");
    /** Ein Maß (ein Bildpunkt der Figur) in Blöcken: etwas kleiner als ein Spieler. */
    private static final float PIXEL = 0.0625f * 0.94f;
    /** Ab hier (Blöcke) ohne Hände, Schuhe und Bärte. */
    private static final double NEAR = 24.0;

    private static final String[] JOINTS = {"rumpf", "kopf", "schoss", "arm_r", "arm_l", "unterarm_r", "unterarm_l", "schenkel_r", "schenkel_l", "wade_r", "wade_l"};

    /** Ein Quader an seinem Gelenk; {@code open}: derselbe Kopf mit offenem Mund (wie viele Bildpunkte daneben). */
    private record Box(int joint, float x, float y, float z, float w, float h, float d, int u, int v, int openU, int openV, int color, boolean fine) {}

    /** Ein Zuschauer: seine Quader, seine Größe und sein Gemüt (0 bleibt sitzen, 1 springt bei allem auf). */
    private record Figure(Box[] boxes, float size, float temper, float beat, int late, boolean waves) {}

    public static class State extends EntityRenderState {
        int count;
        int turn;
        CrowdEntity.Mood mood = CrowdEntity.Mood.CALM;
        float since;
        float time;
        Vec3 gaze = Vec3.ZERO;
        Vec3 eye = Vec3.ZERO;
        Vec3 look = new Vec3(0.0, 0.0, 1.0);
        int[] lights = new int[0];
    }

    private static Figure @Nullable [] figures;
    private static float sheet = 512.0f;

    public CrowdRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @net.neoforged.bus.api.SubscribeEvent
    static void register(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.ArenaGames.CROWD.get(), CrowdRenderer::new);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(CrowdEntity entity, float partialTicks) {
        return entity.stands();
    }

    @Override
    public void extractRenderState(CrowdEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        List<ArenaPlan.Seat> seats = ArenaPlan.seats();
        state.count = Math.min(seats.size(), Math.round(entity.shown(partialTicks)));
        state.turn = ArenaPlan.quarters(entity.rotation());
        state.mood = entity.mood();
        state.since = entity.since(partialTicks);
        state.time = entity.tickCount + partialTicks;
        state.gaze = entity.gaze(partialTicks);
        if (state.lights.length != seats.size()) {
            state.lights = new int[seats.size()];
        }
        for (int i = 0; i < state.count; i++) {
            state.lights[i] = entity.light(i);
        }
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.count > 0) {
            state.eye = camera.pos.subtract(state.x, state.y, state.z);
            Vector3f ahead = new Vector3f(0.0f, 0.0f, -1.0f).rotate(camera.orientation);
            state.look = new Vec3(ahead.x(), ahead.y(), ahead.z());
            collector.submitCustomGeometry(stack, RenderTypes.entityCutout(TEXTURE), (pose, buffer) -> draw(state, pose, buffer));
        }
        super.submit(state, stack, collector, camera);
    }

    // =====================================================================================
    // Wer da sitzt
    // =====================================================================================

    private static Figure[] figures() {
        if (figures == null) {
            figures = load();
        }
        return figures;
    }

    private static int[] spot(JsonElement at) {
        JsonArray a = at.getAsJsonArray();
        return new int[] {a.get(0).getAsInt(), a.get(1).getAsInt()};
    }

    private static <T> T pick(RandomSource random, List<T> from) {
        return from.get(random.nextInt(from.size()));
    }

    private static Figure[] load() {
        JsonObject all;
        try (InputStream raw = CrowdRenderer.class.getResourceAsStream("/assets/kingdomsatwar/crowd/figuren.json")) {
            if (raw == null) {
                throw new IOException("fehlt: crowd/figuren.json");
            }
            all = JsonParser.parseReader(new InputStreamReader(raw, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        sheet = all.get("bild").getAsFloat();
        JsonObject spots = all.getAsJsonObject("platz");
        JsonObject parts = all.getAsJsonObject("teile");
        List<Integer> coats = List.of(0x9C3B34, 0x3F5D8C, 0x5D7A45, 0xB08A3E, 0x7A5234, 0xD8CFB8, 0x6B4A78, 0x47808A, 0xC06A3C, 0x8D8D92, 0x9C3B34, 0x3F5D8C);
        List<Integer> hairs = List.of(0x5D3D27, 0x27262E, 0xB8944C, 0x7A381D, 0x80858C, 0xB54A1A, 0x5D3D27, 0x27262E);
        List<Integer> hoses = List.of(0x5B4632, 0x3D3A3C, 0x6E6A5A, 0x4A5568, 0x7C5B3B);
        List<Integer> shoes = List.of(0x4A3222, 0x2E2420, 0x6B4A2E);
        List<String> skins = List.copyOf(spots.getAsJsonObject("kopf").keySet());
        List<String> cuts = List.copyOf(spots.getAsJsonObject("rumpf").keySet());
        RandomSource random = RandomSource.create(77L);
        Figure[] out = new Figure[ArenaPlan.seats().size()];
        for (int i = 0; i < out.length; i++) {
            String kind = pick(random, List.of("mann", "mann", "frau", "frau", "alt", "kind"));
            String skin = random.nextInt(3) > 0 ? pick(random, List.of("fair", "ruddy")) : pick(random, skins);
            int hair = kind.equals("alt") ? pick(random, List.of(0xA6ABB1, 0xCDD0D4)) : pick(random, hairs);
            int coat = pick(random, coats);
            int scarf = pick(random, coats);
            int hose = pick(random, hoses);
            int shoe = pick(random, shoes);
            int sleeve = random.nextInt(5) < 3 ? coat : 0xDDD6C4;
            List<Box> boxes = new ArrayList<>();
            JsonArray heads = spots.getAsJsonObject("kopf").getAsJsonObject(skin).getAsJsonArray(kind);
            add(boxes, parts, "kopf", spot(heads.get(0)), spot(heads.get(1)), 0xFFFFFF, false);
            String hat = pick(random, kind.equals("frau") ? List.of("", "", "haube", "stroh", "") : List.of("", "", "haube", "stroh", "kappe", "kappe"));
            String style = switch (kind) {
                case "frau" -> pick(random, List.of("lang", "zopf", "locken"));
                case "alt" -> pick(random, List.of("glatze", "kurz"));
                case "kind" -> pick(random, List.of("kurz", "scheitel"));
                default -> pick(random, List.of("kurz", "scheitel", "locken"));
            };
            if (!hat.equals("haube")) {
                add(boxes, parts, "haar", spot(spots.getAsJsonObject("haar").get(style)), null, hair, false);
            }
            if ((kind.equals("mann") || kind.equals("alt")) && random.nextInt(5) < 3) {
                add(boxes, parts, "bart", spot(spots.getAsJsonObject("bart").get(pick(random, List.of("voll", "schnauz", "spitz")))), null, hair, true);
            }
            switch (hat) {
                case "haube" -> add(boxes, parts, "haube", spot(spots.get("haube")), null, scarf, false);
                case "kappe" -> add(boxes, parts, "kappe", spot(spots.get("kappe")), null, scarf, false);
                case "stroh" -> {
                    add(boxes, parts, "krempe", spot(spots.get("krempe")), null, 0xE0C070, false);
                    add(boxes, parts, "hut", spot(spots.get("hut")), null, 0xE0C070, false);
                }
                default -> {}
            }
            add(boxes, parts, "rumpf", spot(spots.getAsJsonObject("rumpf").get(pick(random, cuts))), null, coat, false);
            boolean dress = kind.equals("frau") && random.nextInt(5) < 4;
            if (dress) {
                add(boxes, parts, "kleid_o", spot(spots.get("kleid_o")), null, coat, false);
                add(boxes, parts, "kleid_u", spot(spots.get("kleid_u")), null, coat, false);
                add(boxes, parts, "puff", spot(spots.get("puff")), null, coat, true);
            } else {
                add(boxes, parts, "schoss", spot(spots.get("schoss")), null, coat, false);
                add(boxes, parts, "schenkel", spot(spots.get("schenkel")), null, hose, false);
                add(boxes, parts, "wade", spot(spots.get("wade")), null, hose, false);
            }
            add(boxes, parts, "arm", spot(spots.get("arm")), null, coat, false);
            add(boxes, parts, "unterarm", spot(spots.get("unterarm")), null, sleeve, false);
            add(boxes, parts, "hand", spot(spots.getAsJsonObject("hand").get(skin)), null, 0xFFFFFF, true);
            add(boxes, parts, "schuh", spot(spots.get("schuh")), null, shoe, true);
            boolean waves = random.nextInt(9) == 0;
            if (waves) {
                add(boxes, parts, "stab", spot(spots.get("stab")), null, 0x8A6A44, false);
                add(boxes, parts, "wimpel", spot(spots.get("wimpel")), null, pick(random, List.of(0xB02A24, 0x35399D, 0xE8E4D8)), false);
            }
            out[i] = new Figure(boxes.toArray(Box[]::new), (kind.equals("kind") ? 0.74f : 0.95f + random.nextFloat() * 0.1f), random.nextFloat(), random.nextFloat() * Mth.TWO_PI,
                    random.nextInt(11), waves);
        }
        return out;
    }

    private static void add(List<Box> boxes, JsonObject parts, String name, int[] at, int @Nullable [] open, int color, boolean fine) {
        JsonArray p = parts.getAsJsonArray(name);
        String joint = p.get(0).getAsString();
        boolean both = joint.equals("arm") || joint.equals("unterarm") || joint.equals("schenkel") || joint.equals("wade");
        for (int side = 0; side < (both && !name.equals("stab") && !name.equals("wimpel") ? 2 : 1); side++) {
            String full = both ? joint + (side == 0 ? "_r" : "_l") : joint;
            int index = List.of(JOINTS).indexOf(full);
            boxes.add(new Box(index, p.get(1).getAsFloat(), p.get(2).getAsFloat(), p.get(3).getAsFloat(), p.get(4).getAsFloat(), p.get(5).getAsFloat(), p.get(6).getAsFloat(), at[0], at[1],
                    open == null ? at[0] : open[0], open == null ? at[1] : open[1], 0xFF000000 | color, fine));
        }
    }

    // =====================================================================================
    // Was sie tun
    // =====================================================================================

    /** Die Haltung eines Zuschauers. */
    private static final class Pose {
        float sits = 1.0f;
        float leans = 0.05f;
        float turns;
        float nods = -0.05f;
        float up;
        final float[] right = new float[3];
        final float[] left = new float[3];
        boolean open;

        void arms(float[] arm, float raise, float spread, float bend, float much) {
            arm[0] = Mth.lerp(much, arm[0], raise);
            arm[1] = Mth.lerp(much, arm[1], spread);
            arm[2] = Mth.lerp(much, arm[2], bend);
        }
    }

    private static float swell(float t, float in, float stay, float out) {
        if (t <= 0.0f || t >= in + stay + out) {
            return 0.0f;
        }
        float k = t < in ? t / in : t > in + stay ? (in + stay + out - t) / out : 1.0f;
        return k * k * (3.0f - 2.0f * k);
    }

    private static void pose(Pose p, State state, Figure who, ArenaPlan.Seat seat, float yawToGaze, float pitchToGaze) {
        float time = state.time + who.beat * 90.0f;
        float slow = time * 0.05f;
        p.sits = 1.0f;
        p.up = 0.0f;
        p.open = false;
        p.leans = 0.05f + 0.05f * Mth.sin(slow * 0.7f) + 0.10f * Math.max(0.0f, Mth.sin(time * 0.013f + who.beat * 3.0f));
        // meist schaut er dorthin, wo gekämpft wird, ab und zu redet er mit dem Nachbarn
        float chat = swell(Mth.positiveModulo(time, 520.0f) - 420.0f + who.temper * 60.0f, 8.0f, 50.0f, 10.0f) * (state.mood == CrowdEntity.Mood.CALM ? 1.0f : 0.0f);
        float aside = (who.beat > Mth.PI ? 1.15f : -1.15f) + 0.15f * Mth.sin(time * 0.23f);
        p.turns = Mth.lerp(chat, yawToGaze, aside) + 0.05f * Mth.sin(slow * 1.3f);
        p.nods = Mth.lerp(chat, pitchToGaze, 0.02f + 0.05f * Mth.sin(time * 0.31f));
        p.right[0] = 0.55f + 0.05f * Mth.sin(slow);
        p.right[1] = 0.04f;
        p.right[2] = 0.95f;
        p.left[0] = 0.55f + 0.05f * Mth.sin(slow + 1.0f);
        p.left[1] = 0.04f;
        p.left[2] = 0.95f;
        if (chat > 0.01f) {
            p.arms(p.right, 1.0f + 0.3f * Mth.sin(time * 0.35f), 0.25f, 1.2f, chat * (who.temper > 0.5f ? 1.0f : 0.0f));
            p.open = chat > 0.5f && Mth.sin(time * 0.9f) > 0.0f;
        }
        if (who.waves && state.mood == CrowdEntity.Mood.CALM) {
            float much = swell(Mth.positiveModulo(time, 300.0f), 12.0f, 90.0f, 16.0f);
            p.arms(p.right, 2.5f, 0.15f + 0.35f * Mth.sin(time * 0.3f), 0.35f, much);
        }
        CrowdEntity.Mood mood = state.mood;
        float t = state.since - who.late * 0.8f;
        float lasts = mood.lasts * (0.66f + 0.3f * who.temper);
        float much = switch (mood) {
            case CALM -> 0.0f;
            case WAVE -> swell(Mth.positiveModulo(state.since - seat.around() * 46.0f, 46.0f) * (state.since > seat.around() * 46.0f ? 1.0f : 0.0f), 5.0f, 5.0f, 7.0f)
                    * (state.since < mood.lasts ? 1.0f : 0.0f);
            case GASP -> swell(t, 4.0f, 16.0f, 12.0f);
            case STOMP -> swell(state.since - who.late, 10.0f, mood.lasts - 30.0f, 14.0f);
            default -> swell(t, 7.0f, lasts - 20.0f, 13.0f);
        };
        if (much <= 0.0f) {
            return;
        }
        float wild = time * (0.42f + 0.12f * who.temper);
        switch (mood) {
            case CLAP -> {
                float beat = 0.5f + 0.5f * Mth.sin(time * (0.95f + 0.2f * who.temper));
                p.sits = 1.0f - much * (who.temper > 0.72f ? 1.0f : 0.0f);
                p.arms(p.right, 1.2f, -0.30f + 0.26f * beat, 0.85f, much);
                p.arms(p.left, 1.2f, -0.30f + 0.26f * beat, 0.85f, much);
                p.open = who.temper > 0.8f;
            }
            case CHEER -> {
                boolean up = who.temper > 0.22f;
                p.sits = 1.0f - much * (up ? 1.0f : 0.15f);
                p.up = up && who.temper > 0.55f ? much * 2.6f * Math.abs(Mth.sin(wild)) : 0.0f;
                p.leans = Mth.lerp(much, p.leans, -0.06f);
                float fist = who.beat > 4.0f ? 0.5f * (1.0f + Mth.sin(wild * 1.3f)) : 0.0f;
                p.arms(p.right, 2.75f + 0.22f * Mth.sin(wild + 0.4f), 0.22f + 0.18f * Mth.sin(wild * 0.9f), 0.25f + fist, much);
                p.arms(p.left, who.waves ? 1.0f : 2.75f + 0.22f * Mth.sin(wild + 1.4f), 0.22f + 0.18f * Mth.sin(wild * 0.9f + 0.8f), 0.25f + fist, much * (who.temper > 0.4f ? 1.0f : 0.3f));
                p.open = Mth.sin(time * 0.3f + who.beat) > -0.6f;
            }
            case WAVE -> {
                p.sits = 1.0f - much;
                p.up = much * 1.2f;
                p.arms(p.right, 2.95f, 0.14f, 0.05f, much);
                p.arms(p.left, 2.95f, 0.14f, 0.05f, much);
                p.open = much > 0.4f;
            }
            case BOO -> {
                p.sits = 1.0f - much * (who.temper > 0.5f ? 1.0f : 0.0f);
                p.leans = Mth.lerp(much, p.leans, 0.24f);
                p.arms(p.right, 2.0f + 0.35f * Mth.sin(wild * 1.5f), 0.12f, 1.25f + 0.3f * Mth.sin(wild * 1.5f + 1.0f), much);
                p.open = true;
            }
            case GASP -> {
                p.leans = Mth.lerp(much, p.leans, -0.12f);
                p.arms(p.right, 2.35f, 0.30f, 2.1f, much * (who.temper > 0.3f ? 1.0f : 0.2f));
                p.arms(p.left, 2.35f, 0.30f, 2.1f, much * (who.temper > 0.3f ? 1.0f : 0.2f));
                p.open = true;
            }
            case STOMP -> {
                float beat = Math.max(0.0f, Mth.sin(state.since * Mth.PI / 7.0f));
                p.up = -0.7f * beat * much;
                p.leans = Mth.lerp(much, p.leans, 0.12f + 0.07f * beat);
                p.arms(p.right, 0.9f - 0.35f * beat, 0.08f, 0.8f, much);
                p.arms(p.left, 0.9f - 0.35f * beat, 0.08f, 0.8f, much);
                p.open = beat > 0.5f && who.temper > 0.4f;
            }
            default -> {}
        }
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    private static void draw(State state, PoseStack.Pose stack, VertexConsumer buffer) {
        List<ArenaPlan.Seat> seats = ArenaPlan.seats();
        Figure[] all = figures();
        Rotation rotation = Rotation.values()[state.turn];
        Pose pose = new Pose();
        Matrix3f[] turns = new Matrix3f[JOINTS.length];
        Vector3f[] places = new Vector3f[JOINTS.length];
        for (int i = 0; i < turns.length; i++) {
            turns[i] = new Matrix3f();
            places[i] = new Vector3f();
        }
        Matrix3f world = new Matrix3f();
        Brush brush = new Brush(stack, buffer, state.eye);
        for (int i = 0; i < state.count; i++) {
            ArenaPlan.Seat seat = seats.get(i);
            Vec3 at = ArenaPlan.turn(rotation, seat.x(), seat.z()).add(0.0, seat.y(), 0.0);
            double ex = at.x - state.eye.x;
            double ey = at.y + 0.9 - state.eye.y;
            double ez = at.z - state.eye.z;
            double far = Math.sqrt(ex * ex + ey * ey + ez * ez);
            if (far > 4.0 && (ex * state.look.x + ey * state.look.y + ez * state.look.z) / far < 0.18) {
                continue;                                                                      // (hinter der Kamera oder weit außerhalb des Bildes)
            }
            Figure who = all[i];
            float yaw = (seat.yaw() + 90.0f * state.turn) * Mth.DEG_TO_RAD;
            double gx = state.gaze.x - at.x;
            double gz = state.gaze.z - at.z;
            float turn = Mth.clamp(wrap((float) Mth.atan2(-gx, gz) - yaw), -1.1f, 1.1f);
            float down = (float) Mth.atan2(at.y + 1.2 - state.gaze.y, Math.sqrt(gx * gx + gz * gz));
            // (im Raum der Figur zeigt x nach links: Wer nach rechts schaut, dreht sich andersherum)
            pose(pose, state, who, seat, -turn, Mth.clamp(down, -0.3f, 0.7f));
            float s = PIXEL * who.size;
            float cos = Mth.cos(yaw);
            float sin = Mth.sin(yaw);
            world.set(cos * s, 0.0f, sin * s, 0.0f, s, 0.0f, -sin * s, 0.0f, cos * s);
            joints(pose, turns, places);
            brush.light = state.lights[i];
            boolean near = far < NEAR;
            for (Box box : who.boxes) {
                if (near || !box.fine) {
                    brush.box(box, world, turns[box.joint], places[box.joint], (float) at.x, (float) at.y + pose.up * s, (float) at.z, pose.open);
                }
            }
        }
    }

    private static float wrap(float angle) {
        float a = angle % Mth.TWO_PI;
        return a > Mth.PI ? a - Mth.TWO_PI : a < -Mth.PI ? a + Mth.TWO_PI : a;
    }

    /** Die Gelenke (Reihenfolge wie {@link #JOINTS}); dieselbe Rechnung wie {@code gelenke} in tools/zuschauer.py. */
    private static void joints(Pose p, Matrix3f[] m, Vector3f[] o) {
        float t = 1.52f * p.sits;
        float hipY = 12.0f - 9.6f * p.sits;
        float hipZ = -0.5f + 1.5f * p.sits;
        m[0].rotationX(p.leans);
        o[0].set(0.0f, hipY, hipZ);
        m[1].set(m[0]).rotateY(p.turns).rotateX(p.nods - p.leans);
        m[0].transform(o[1].set(0.0f, 12.0f, 0.0f)).add(o[0]);
        m[2].rotationX(-t * 0.96f);
        o[2].set(o[0]);
        for (int side = 0; side < 2; side++) {
            float s = side == 0 ? -1.0f : 1.0f;
            float[] arm = side == 0 ? p.right : p.left;
            Matrix3f upper = m[3 + side];
            upper.set(m[0]).rotateZ(s * arm[1]).rotateX(-arm[0]);
            m[0].transform(o[3 + side].set(s * 5.7f, 10.6f, 0.0f)).add(o[0]);
            m[5 + side].set(upper).rotateX(-arm[2]);
            upper.transform(o[5 + side].set(0.0f, -5.3f, 0.0f)).add(o[3 + side]);
            Matrix3f thigh = m[7 + side];
            thigh.rotationZ(s * 0.05f * p.sits).rotateX(-t);
            o[7 + side].set(s * 2.05f, 0.4f, 0.0f).add(o[0]);
            m[9 + side].set(thigh).rotateX(t * 0.97f);
            thigh.transform(o[9 + side].set(0.0f, -6.0f, 0.0f)).add(o[7 + side]);
        }
    }

    /** Setzt die Ecken eines Quaders; Seiten, die von der Kamera weg zeigen, lässt er aus. */
    private static final class Brush {
        private final PoseStack.Pose stack;
        private final Matrix4f matrix;
        private final VertexConsumer buffer;
        private final float ex;
        private final float ey;
        private final float ez;
        private final Matrix3f full = new Matrix3f();
        private final Vector3f corner = new Vector3f();
        private final Vector3f wide = new Vector3f();
        private final Vector3f high = new Vector3f();
        private final Vector3f deep = new Vector3f();
        int light;

        Brush(PoseStack.Pose stack, VertexConsumer buffer, Vec3 eye) {
            this.stack = stack;
            this.matrix = stack.pose();
            this.buffer = buffer;
            this.ex = (float) eye.x;
            this.ey = (float) eye.y;
            this.ez = (float) eye.z;
        }

        void box(Box b, Matrix3f world, Matrix3f joint, Vector3f place, float x, float y, float z, boolean open) {
            this.full.set(world).mul(joint);
            joint.transform(this.corner.set(b.x, b.y, b.z)).add(place);
            world.transform(this.corner).add(x, y, z);
            this.full.transform(this.wide.set(b.w, 0.0f, 0.0f));
            this.full.transform(this.high.set(0.0f, b.h, 0.0f));
            this.full.transform(this.deep.set(0.0f, 0.0f, b.d));
            int bw = Math.round(b.w * 2.0f);
            int bh = Math.round(b.h * 2.0f);
            int bd = Math.round(b.d * 2.0f);
            int u = open ? b.openU : b.u;
            int v = open ? b.openV : b.v;
            Vector3f c = this.corner;
            Vector3f w = this.wide;
            Vector3f h = this.high;
            Vector3f d = this.deep;
            if (bw > 0 && bh > 0) {
                this.face(c.x + h.x + d.x, c.y + h.y + d.y, c.z + h.z + d.z, w, 1.0f, h, d, 1.0f, u + bd, v + bd, bw, bh, b.color);                              // vorn
                this.face(c.x + w.x + h.x, c.y + w.y + h.y, c.z + w.z + h.z, w, -1.0f, h, d, -1.0f, u + 2 * bd + bw, v + bd, bw, bh, b.color);                     // hinten
            }
            if (bd > 0 && bh > 0) {
                this.face(c.x + w.x + h.x + d.x, c.y + w.y + h.y + d.y, c.z + w.z + h.z + d.z, d, -1.0f, h, w, 1.0f, u + bd + bw, v + bd, bd, bh, b.color);         // links
                this.face(c.x + h.x, c.y + h.y, c.z + h.z, d, 1.0f, h, w, -1.0f, u, v + bd, bd, bh, b.color);                                                      // rechts
            }
            if (bd > 0 && bw > 0) {
                this.flat(c.x + h.x, c.y + h.y, c.z + h.z, w, d, 1.0f, h, 1.0f, u + bd, v, bw, bd, b.color);                                                       // oben
                this.flat(c.x + d.x, c.y + d.y, c.z + d.z, w, d, -1.0f, h, -1.0f, u + bd + bw, v, bw, bd, b.color);                                                // unten
            }
        }

        /** Eine stehende Seite: ab der oberen linken Ecke nach rechts ({@code along}) und nach unten (gegen {@code h}). */
        private void face(float x, float y, float z, Vector3f along, float a, Vector3f h, Vector3f normal, float n, int u, int v, int w, int k, int color) {
            this.quad(x, y, z, along.x * a, along.y * a, along.z * a, -h.x, -h.y, -h.z, normal.x * n, normal.y * n, normal.z * n, u, v, w, k, color);
        }

        private void flat(float x, float y, float z, Vector3f w, Vector3f d, float a, Vector3f normal, float n, int u, int v, int wide, int k, int color) {
            this.quad(x, y, z, w.x, w.y, w.z, d.x * a, d.y * a, d.z * a, normal.x * n, normal.y * n, normal.z * n, u, v, wide, k, color);
        }

        private void quad(float x, float y, float z, float rx, float ry, float rz, float dx, float dy, float dz, float nx, float ny, float nz, int u, int v, int w, int h, int color) {
            if (nx * (this.ex - x) + ny * (this.ey - y) + nz * (this.ez - z) <= 0.0f) {
                return;
            }
            float l = Mth.invSqrt(nx * nx + ny * ny + nz * nz);
            nx *= l;
            ny *= l;
            nz *= l;
            float u0 = u / sheet;
            float u1 = (u + w) / sheet;
            float v0 = v / sheet;
            float v1 = (v + h) / sheet;
            this.vertex(x, y, z, u0, v0, nx, ny, nz, color);
            this.vertex(x + dx, y + dy, z + dz, u0, v1, nx, ny, nz, color);
            this.vertex(x + dx + rx, y + dy + ry, z + dz + rz, u1, v1, nx, ny, nz, color);
            this.vertex(x + rx, y + ry, z + rz, u1, v0, nx, ny, nz, color);
        }

        private void vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz, int color) {
            this.buffer.addVertex(this.matrix, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(this.light).setNormal(this.stack, nx, ny, nz);
        }
    }
}
