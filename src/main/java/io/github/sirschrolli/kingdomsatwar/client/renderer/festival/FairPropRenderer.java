package io.github.sirschrolli.kingdomsatwar.client.renderer.festival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ColorGlow;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RevellerRenderer;
import io.github.sirschrolli.kingdomsatwar.festival.Festival;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairProp;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairPropEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.PieContest;
import io.github.sirschrolli.kingdomsatwar.festival.fair.PuppetPlay;
import io.github.sirschrolli.kingdomsatwar.festival.fair.SackRace;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Striker;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Die Spiele auf dem Dorffest (seit 2.0): der Lukas mit Klotz, Glühwürmchen und Glocke, die Festtafel mit ihren Kuchen, Start und Ziel vom Sackhüpfen, Pflock und Gestell vom Hufeisenwerfen.
 * Gezeichnet im eigenen Rahmen: vorn ist −z, 1 ist ein Block.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class FairPropRenderer extends EntityRenderer<FairPropEntity, FairPropRenderer.State> {
    /** Wo der Klotz unten und oben ist (Punkte über dem Boden) und wie weit hinter der Mitte. */
    private static final float PUCK_LOW = 10.5f;
    private static final float PUCK_HIGH = 76.0f;
    private static final float GROOVE = 3.9f / 16.0f;
    /** So hoch liegt ein Teller, und so dick ist ein Kuchen (Blöcke). */
    private static final float TABLE = 14.45f / 16.0f;
    private static final float PIE = 2.5f / 16.0f;
    /** Abstand vom Startplatz der Säcke zur Startlinie, und von dort zum Ziel. */
    private static final float START = 1.5f;
    private static final float HALF = 3.35f;

    public static class State extends EntityRenderState {
        public FairProp kind = FairProp.STRIKER;
        public int turn;
        public int value;
        /** Zeit der Welt, und wie lange (Ticks) die letzte Meldung her ist. */
        public double clock;
        public float ago;
        public final Map<String, ItemStackRenderState> parts = new HashMap<>();
        public final FestivalRenderer.State garland = new FestivalRenderer.State();
        /** Auf dem Jahrmarkt: Ist es so dunkel, dass die Laternen brennen? */
        public boolean dusk;
        /** Wo die beiden Puppen gerade sind ({@code null}: unten, hinter den Brettern). */
        public PuppetPlay.@Nullable Pose knight;
        public PuppetPlay.@Nullable Pose dragon;
    }

    /** Die Modelle der Buden sind etwas kleiner gebaut, als sie im Spiel stehen (sonst passten sie nicht in den Rahmen eines Modells). */
    private static final float STALL = 1.12f;
    private static final float TENT = 1.32f;
    private static final float THEATRE = 1.25f;
    /** Der Boden der Puppenbühne und die halbe Höhe einer Puppe (Punkte). */
    private static final float BOARDS = 17.2f;
    private static final float PUPPET = 7.0f;
    /** Der Kerzenleuchter im Ballsaal: wo seine Flammen brennen (Punkte: wie weit außen, wie hoch außen und in der Mitte – siehe tools/kueche/festsaal.py), und wie viel größer er im Spiel steht. */
    private static final float ARM = 6.3f;
    private static final float OUTER = 24.6f;
    private static final float INNER = 28.6f;
    private static final float CANDLES = 1.05f;
    private static final int FLAMES = 6;
    /** Die Rosengirlande: So viele Punkte ist ihr Modell von Ende zu Ende lang, so hoch liegen die Enden; weiter weg als so wird sie nicht gezeichnet. */
    private static final float SWAG = 80.0f;
    private static final float ENDS = 15.0f;

    private final ItemModelResolver items;

    public FairPropRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.0f;
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Fairground.PROP.get(), FairPropRenderer::new);
        event.registerEntityRenderer(Fairground.REVELLER.get(), RevellerRenderer::new);
        event.registerEntityRenderer(Fairground.KEEPER.get(), RevellerRenderer::new);
        event.registerEntityRenderer(Fairground.MARKET.get(), FestivalRenderer::new);
        event.registerEntityRenderer(Fairground.THROWN_HORSESHOE.get(), HorseshoeRenderer::new);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** Bei den Spielen steht das meiste weit neben der Mitte; eine Bude, die man nicht sieht, wird nicht gezeichnet. */
    @Override
    protected boolean affectedByCulling(FairPropEntity entity) {
        return entity.kind().market() || entity.kind().ball();
    }

    @Override
    protected AABB getBoundingBoxForCulling(FairPropEntity entity, float partialTicks) {
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(0.8, 1.2, 0.8);
    }

    @Override
    protected boolean shouldShowName(FairPropEntity entity, double distance) {
        return distance < 36.0 && entity == this.entityRenderDispatcher.crosshairPickEntity;
    }

    private static String[] needs(FairProp kind, int value) {
        return switch (kind) {
            case STRIKER -> new String[] {"striker_low", "striker_mid", "striker_top", "striker_puck"};
            case SACKS -> new String[] {"sacks", "post", "chalk"};
            case HORSESHOES -> new String[] {"rack", "stake", "chalk"};
            case PODIUM -> new String[] {"podium"};
            case FORTUNE -> new String[] {"tent_fortune", "roof_fortune", "lamp"};
            case STAGE -> new String[] {"stage", "roof_stage", "puppet_knight", "puppet_dragon", "lamp"};
            case CANDLES -> new String[] {"candles", "flame"};
            case ROSES -> new String[] {"roses", "roses_left"};
            case SWEETS, SPICES, ARMS, ANIMALS, CLOTH, MAPS -> new String[] {"stall_" + kind.id(), "roof_" + kind.id(), "lamp"};
            case PIES -> {
                java.util.Set<String> names = new java.util.LinkedHashSet<>(java.util.List.of("table", "plate", "pie_0"));
                for (int i = 0; i < PieContest.PLATES; i++) {
                    names.add("pie_" + (value >> 6 * i & 63) % 8);
                }
                yield names.toArray(String[]::new);
            }
        };
    }

    @Override
    public void extractRenderState(FairPropEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.kind = entity.kind();
        state.turn = entity.turn();
        state.value = entity.value();
        long time = entity.level().getGameTime();
        state.clock = time + (double) partialTicks;
        state.ago = entity.since() < 0 ? 1000.0f : time - entity.since() + partialTicks;
        state.parts.clear();
        for (String name : needs(state.kind, state.value)) {
            state.parts.put(name, FairParts.part(this.items, name, entity.level()));
        }
        state.garland.festival = Festival.of(Seasons.of(Seasons.day(entity.level())));
        state.garland.time = entity.tickCount + partialTicks;
        state.dusk = false;
        state.knight = null;
        state.dragon = null;
        if (state.kind.market()) {
            long hour = Math.floorMod(entity.level().getOverworldClockTime(), 24000L);
            state.dusk = hour > 11600L && hour < 23000L;
            if (state.dusk) {
                // (die Laterne scheint auf die eigene Bude)
                state.lightCoords = LightCoordsUtil.pack(Math.max(12, LightCoordsUtil.block(state.lightCoords)), LightCoordsUtil.sky(state.lightCoords));
            }
            if (state.kind == FairProp.STAGE && state.ago < PuppetPlay.LENGTH) {
                state.knight = PuppetPlay.knight(state.ago);
                state.dragon = PuppetPlay.dragon(state.ago);
            }
        }
    }

    private static void put(State state, String name, PoseStack stack, SubmitNodeCollector collector, float x, float y, float z, float yaw, float scale) {
        put(state, name, stack, collector, x, y, z, yaw, scale, state.lightCoords);
    }

    private static void put(State state, String name, PoseStack stack, SubmitNodeCollector collector, float x, float y, float z, float yaw, float scale, int light) {
        ItemStackRenderState part = state.parts.get(name);
        if (part == null || part.isEmpty()) {
            return;
        }
        stack.pushPose();
        stack.translate(x, y, z);
        if (yaw != 0.0f) {
            stack.rotate(Axis.YP.rotationDegrees(yaw));
        }
        if (scale != 1.0f) {
            stack.scale(scale, scale, scale);
        }
        stack.translate(0.0f, 0.5f, 0.0f);
        part.submit(stack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        stack.popPose();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        float turn = 180.0f - 90.0f * state.turn;
        poseStack.rotate(Axis.YP.rotationDegrees(turn));
        switch (state.kind) {
            case STRIKER -> striker(state, poseStack, collector, camera, turn);
            case PIES -> pies(state, poseStack, collector);
            case SACKS -> sacks(state, poseStack, collector);
            case HORSESHOES -> horseshoes(state, poseStack, collector);
            case PODIUM -> halves(state, "podium", poseStack, collector);
            case FORTUNE -> {
                put(state, "tent_fortune", poseStack, collector, 0.0f, 0.0f, 0.0f, 0.0f, TENT);
                put(state, "roof_fortune", poseStack, collector, 0.0f, 2.0f * TENT, 0.0f, 0.0f, TENT);
                lamp(state, poseStack, collector, 0.55f, 1.75f, -1.35f);
            }
            case STAGE -> stage(state, poseStack, collector);
            case CANDLES -> candles(state, poseStack, collector, camera, turn);
            case ROSES -> roses(state, poseStack, collector);
            case SWEETS, SPICES, ARMS, ANIMALS, CLOTH, MAPS -> {
                put(state, "stall_" + state.kind.id(), poseStack, collector, 0.0f, 0.0f, 0.0f, 0.0f, STALL);
                put(state, "roof_" + state.kind.id(), poseStack, collector, 0.0f, 2.0f * STALL, 0.0f, 0.0f, STALL);
                lamp(state, poseStack, collector, 0.95f, 1.52f, -1.02f);
                lamp(state, poseStack, collector, -0.95f, 1.52f, -1.02f);
            }
        }
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static void striker(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera, float turn) {
        float height = state.value / 1000.0f;
        float hit = state.ago < 3.0f ? Mth.sin(state.ago / 3.0f * Mth.PI) * 0.02f : 0.0f;
        put(state, "striker_low", stack, collector, 0.0f, -hit, 0.0f, 0.0f, 1.0f);
        put(state, "striker_mid", stack, collector, 0.0f, 2.0f, 0.0f, 0.0f, 1.0f);
        // die Glocke schwingt nach, wenn er sie getroffen hat
        float rang = height >= Striker.BELL ? state.ago - Striker.rise(height) : -1.0f;
        float shake = rang >= 0.0f && rang < 30.0f ? Mth.sin(rang * 1.9f) * 1.6f * (1.0f - rang / 30.0f) : 0.0f;
        stack.pushPose();
        stack.rotate(Axis.ZP.rotationDegrees(shake * 0.35f));
        put(state, "striker_top", stack, collector, 0.0f, 4.0f, 0.0f, 0.0f, 1.0f);
        stack.popPose();
        float at = Mth.lerp(Striker.puck(height, state.ago), PUCK_LOW, PUCK_HIGH) / 16.0f;
        put(state, "striker_puck", stack, collector, 0.0f, at - 0.5f, GROOVE - 0.05f, 0.0f, 1.0f);
        // das Glühwürmchen: hinauf und hinunter, oben leuchtet es am hellsten
        float light = Striker.light(state.clock);
        float y = Mth.lerp(light, PUCK_LOW, PUCK_HIGH) / 16.0f;
        float wobble = Mth.sin((float) (state.clock % 1000.0) * 0.9f) * 0.03f;
        Vector3f right = new Vector3f(1.0f, 0.0f, 0.0f).rotate(camera.orientation).rotateY(-turn * Mth.DEG_TO_RAD);
        Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f).rotate(camera.orientation).rotateY(-turn * Mth.DEG_TO_RAD);
        int color = light >= Striker.BELL ? 0xFFE060 : ARGB.srgbLerp(light, 0x9CFF70, 0xFFC040) & 0xFFFFFF;
        float bright = 0.55f + 0.45f * light;
        collector.submitCustomGeometry(stack, ColorGlow.GLOW, (pose, buffer) -> {
            Vector3f center = new Vector3f(wobble, y, GROOVE - 0.16f);
            ColorGlow.halo(pose.pose(), buffer, center, right, up, 0.34f, ARGB.color(Math.round(120 * bright), color), 12);
            ColorGlow.halo(pose.pose(), buffer, center, right, up, 0.16f, ARGB.color(Math.round(230 * bright), color), 10);
            ColorGlow.halo(pose.pose(), buffer, center, right, up, 0.07f, ARGB.color(255, 0xFFFFF0), 8);
        });
    }

    /** Eine Laterne; am Abend leuchtet sie. */
    private static void lamp(State state, PoseStack stack, SubmitNodeCollector collector, float x, float y, float z) {
        put(state, "lamp", stack, collector, x, y, z, 0.0f, 0.72f, state.dusk ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords);
    }

    /** Das Puppentheater: Die Puppen kommen hinter den Brettern hervor, hüpfen, hauen sich und verbeugen sich ({@link PuppetPlay}). */
    private static void stage(State state, PoseStack stack, SubmitNodeCollector collector) {
        put(state, "stage", stack, collector, 0.0f, 0.0f, 0.0f, 0.0f, THEATRE);
        put(state, "roof_stage", stack, collector, 0.0f, 2.0f * THEATRE, 0.0f, 0.0f, THEATRE);
        puppet(state, "puppet_knight", state.knight, stack, collector, -6.0f);
        puppet(state, "puppet_dragon", state.dragon, stack, collector, -2.8f);
        if (state.dusk) {
            lamp(state, stack, collector, 1.2f, 1.9f, -0.75f);
            lamp(state, stack, collector, -1.2f, 1.9f, -0.75f);
        }
    }

    private static void puppet(State state, String name, PuppetPlay.@Nullable Pose pose, PoseStack stack, SubmitNodeCollector collector, float z) {
        ItemStackRenderState part = state.parts.get(name);
        if (pose == null || part == null || part.isEmpty() || pose.y() < -12.0f) {
            return;
        }
        float p = THEATRE / 16.0f;
        stack.pushPose();
        stack.translate(pose.x() * p, (BOARDS + pose.y()) * p, z * p);
        stack.rotate(Axis.ZP.rotationDegrees(-pose.tilt()));
        stack.rotate(Axis.YP.rotationDegrees(-68.0f * pose.turn()));
        stack.translate(0.0f, PUPPET * p, 0.0f);
        stack.scale(THEATRE, THEATRE, THEATRE);
        part.submit(stack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        stack.popPose();
    }

    /** Der Kerzenleuchter: Jede Flamme flackert für sich, und um sie ist ein warmer Schein. */
    private static void candles(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera, float turn) {
        put(state, "candles", stack, collector, 0.0f, 0.0f, 0.0f, 0.0f, CANDLES);
        Vector3f[] tips = new Vector3f[FLAMES];
        float[] big = new float[FLAMES];
        float clock = (float) (state.clock % 24000.0);
        for (int i = 0; i < FLAMES; i++) {
            float own = (float) (i * 2.1 + state.x * 3.7 + state.z * 1.9);
            float a = Mth.TWO_PI * i / (FLAMES - 1) - Mth.HALF_PI;
            float arm = i == FLAMES - 1 ? 0.0f : ARM;
            tips[i] = new Vector3f(Mth.cos(a) * arm, i == FLAMES - 1 ? INNER : OUTER, Mth.sin(a) * arm).mul(CANDLES / 16.0f);
            big[i] = 1.0f + 0.10f * Mth.sin(clock * 0.71f + own) + 0.07f * Mth.sin(clock * 1.63f + own * 2.3f);
            put(state, "flame", stack, collector, tips[i].x, tips[i].y, tips[i].z, 0.0f, CANDLES * 0.82f * big[i], LightCoordsUtil.FULL_BRIGHT);
        }
        Vector3f right = new Vector3f(1.0f, 0.0f, 0.0f).rotate(camera.orientation).rotateY(-turn * Mth.DEG_TO_RAD);
        Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f).rotate(camera.orientation).rotateY(-turn * Mth.DEG_TO_RAD);
        collector.submitCustomGeometry(stack, ColorGlow.GLOW, (pose, buffer) -> {
            for (int i = 0; i < FLAMES; i++) {
                Vector3f center = tips[i].add(0.0f, 0.12f, 0.0f, new Vector3f());
                ColorGlow.halo(pose.pose(), buffer, center, right, up, 0.42f * big[i], ARGB.color(34, 0xFFA040), 12);
                ColorGlow.halo(pose.pose(), buffer, center, right, up, 0.17f * big[i], ARGB.color(74, 0xFFC060), 10);
            }
        });
    }

    /** Die Rosengirlande von Säule zu Säule: zwei Hälften, in der Mitte hängt sie am tiefsten (die Naht liegt im Modell bei x = −12, bei der linken bei x = 28). */
    private static void roses(State state, PoseStack stack, SubmitNodeCollector collector) {
        float size = state.value / SWAG;
        float sway = Mth.sin((float) (state.clock % 24000.0) * 0.05f + (float) state.x) * 1.2f;
        stack.pushPose();
        stack.rotate(Axis.XP.rotationDegrees(sway));
        put(state, "roses", stack, collector, 20.0f / 16.0f * size, -ENDS / 16.0f * size, 0.0f, 0.0f, size);
        put(state, "roses_left", stack, collector, -20.0f / 16.0f * size, -ENDS / 16.0f * size, 0.0f, 0.0f, size);
        stack.popPose();
    }

    /** Was breiter ist als drei Blöcke, besteht aus zwei gleichen Hälften (die Naht liegt im Modell bei x = −5). */
    private static void halves(State state, String name, PoseStack stack, SubmitNodeCollector collector) {
        put(state, name, stack, collector, 13.0f / 16.0f, 0.0f, 0.0f, 0.0f, 1.0f);
        stack.pushPose();
        stack.rotate(Axis.YP.rotationDegrees(180.0f));
        put(state, name, stack, collector, 13.0f / 16.0f, 0.0f, 0.0f, 0.0f, 1.0f);
        stack.popPose();
    }

    private static void pies(State state, PoseStack stack, SubmitNodeCollector collector) {
        halves(state, "table", stack, collector);
        for (int i = 0; i < PieContest.PLATES; i++) {
            Vec3 plate = PieContest.plate(i);
            float x = (float) plate.x;
            float z = (float) -plate.z;
            put(state, "plate", stack, collector, x, TABLE, z, 0.0f, 1.0f);
            int bites = Math.min(PieContest.BITES, state.value >> 6 * i & 63);
            int whole = (PieContest.BITES - bites) / 8;
            float y = TABLE + 0.6f / 16.0f;
            for (int k = 0; k < whole; k++) {
                put(state, "pie_0", stack, collector, x, y, z, 40.0f * k + 70.0f * i, 0.94f);
                y += PIE * 0.94f;
            }
            if (bites % 8 != 0) {
                put(state, "pie_" + bites % 8, stack, collector, x, y, z, 40.0f * whole + 70.0f * i, 0.94f);
            }
        }
    }

    private static void sacks(State state, PoseStack stack, SubmitNodeCollector collector) {
        put(state, "sacks", stack, collector, -0.1f, 0.0f, 0.0f, 0.0f, 1.0f);
        float goal = START + (float) SackRace.LENGTH;
        for (int side = -1; side <= 1; side += 2) {
            put(state, "post", stack, collector, side * HALF, 14.0f / 16.0f, -START, 0.0f, 1.0f);
            put(state, "post", stack, collector, side * HALF, 14.0f / 16.0f, -goal, 0.0f, 1.0f);
        }
        float high = 0.012f;
        for (int i = 0; i < 7; i++) {
            float x = (i - 3) * 0.93f;
            put(state, "chalk", stack, collector, x, high, -START + 0.35f, i % 2 * 180.0f, 1.0f);
            put(state, "chalk", stack, collector, x, high, -goal, i % 2 * 180.0f, 1.0f);
        }
        for (int lane = 0; lane <= 4; lane++) {
            float x = (lane - 2) * 1.55f;
            for (int i = 0; i < 6; i++) {
                put(state, "chalk", stack, collector, x, high, -START - 1.1f - i * 2.08f, 90.0f, 0.8f);
            }
        }
        // über dem Ziel hängen Wimpel
        Vec3 a = new Vec3(-HALF, 2.36, -goal);
        Vec3 b = new Vec3(HALF, 2.36, -goal);
        int light = state.lightCoords;
        collector.submitCustomGeometry(stack, RenderTypes.entityCutout(FestivalRenderer.GARLAND), (pose, buffer) -> FestivalRenderer.string(pose, buffer, state.garland, a, b, 1, light));
    }

    private static void horseshoes(State state, PoseStack stack, SubmitNodeCollector collector) {
        put(state, "rack", stack, collector, 0.35f, 0.0f, 0.0f, 0.0f, 1.0f);
        // der Pflock sieben Blöcke hinter der Linie, der Platz liegt links neben dem Gestell
        put(state, "stake", stack, collector, -1.0f, 0.0f, 7.3f, 0.0f, 0.82f);
        for (int i = -1; i <= 1; i++) {
            put(state, "chalk", stack, collector, -1.0f + i * 0.8f, 0.012f, 0.3f, i * 180.0f, 0.9f);
        }
    }
}
