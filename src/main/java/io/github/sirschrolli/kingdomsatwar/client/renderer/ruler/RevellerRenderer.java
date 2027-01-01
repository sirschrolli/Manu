package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.client.renderer.festival.FairParts;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Choreography;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Die Festgäste (seit 2.0): Leute aus dem Alltag, die im Takt der Musik tanzen, spielen, hüpfen und jonglieren. Wer tanzt, steht im Bild genau dort, wo ihn die Choreografie haben will – sonst
 * hinkte er der Musik (und den Händen seiner Nachbarn) um ein paar Ticks hinterher.
 */
public class RevellerRenderer extends CivilRenderer<RevellerEntity> {
    private static final String[] BALLS = {"ball_red", "ball_blue", "ball_green"};
    /** Eine Schleife der Bewegung „jongliert“ (Ticks), wann die Rechte und die Linke darin werfen, und so lange fliegt ein Ball. */
    private static final float LOOP = 16.0f;
    private static final float THROW = 3.0f;
    private static final float FLIGHT = 14.0f;
    /** So hoch fliegt er (Punkte). */
    private static final float HIGH = 23.0f;
    private static final int STEPS = 32;

    public static class State extends CivilRenderState {
        public final ItemStackRenderState[] balls = new ItemStackRenderState[BALLS.length];
        /** Zeit in der Bewegung des Jongleurs (negativ: er jongliert nicht). */
        public float juggles = -1.0f;
    }

    private final ItemModelResolver items;
    private static Vector3f @Nullable [] rightHand;
    private static Vector3f @Nullable [] leftHand;
    private static @Nullable RulerMotion of;

    public RevellerRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, TroopRenderState state, float yRot, float xRot) {
                if (state instanceof State reveller && reveller.juggles >= 0.0f && !state.isInvisible && state.motion != null) {
                    juggle(reveller, state.motion, poseStack, collector, light);
                }
            }
        });
    }

    @Override
    public TroopRenderState createRenderState() {
        return new State();
    }

    /** Im Bild ist es (wie bei allem, was sich bewegt) immer einen Tick früher als in der Welt. */
    private static double ticks(RevellerEntity who, float partialTicks) {
        return who.level().getGameTime() - 1 + partialTicks - who.since();
    }

    @Override
    void adjust(RevellerEntity who, TroopRenderState state, float partialTicks) {
        super.adjust(who, state, partialTicks);
        String loop = who.loop();
        if (loop.isEmpty()) {
            return;
        }
        state.input.stanceTime = Float.NaN;
        double ticks = ticks(who, partialTicks);
        state.input.still = true;
        state.input.fade = 4.0f;
        if (loop.equals(RevellerEntity.DANCE)) {
            double beat = Choreography.beat(ticks);
            RulerMotion.Clip clip = RulerMotion.of("troop_alltag").clip(Choreography.figure(beat).clip);
            if (clip != null) {
                state.input.stanceTime = (float) (Choreography.phase(beat) * clip.ticks);
            }
            if (who.ring() != null) {
                // (sein Platz im Kreis, wie ihn auch der Server rechnet)
                net.minecraft.world.phys.Vec3 at = Choreography.spot(who.ring(), Choreography.radius(who.count()), who.slot(), who.count(), beat);
                state.x = at.x;
                state.z = at.z;
                state.bodyRot = Choreography.yaw(who.ring(), Choreography.radius(who.count()), who.slot(), who.count(), beat);
                state.yRot = 0.0f;
                state.xRot = 0.0f;
            }
        } else if (loop.equals("huepft_im_sack")) {
            state.input.stanceTime = who.since() < 0 ? 0.0f : Mth.clamp((float) ticks, 0.0f, 15.9f);
        } else if (loop.startsWith("spielt_") || loop.equals("jongliert")) {
            RulerMotion.Clip clip = RulerMotion.of("troop_alltag").clip(loop);
            if (clip != null) {
                state.input.stanceTime = (float) Mth.positiveModulo(ticks, clip.ticks);
            }
        }
        if (state instanceof State reveller) {
            reveller.juggles = loop.equals("jongliert") ? (float) Mth.positiveModulo(ticks, LOOP * 3.0) : -1.0f;
            if (reveller.juggles >= 0.0f) {
                for (int i = 0; i < BALLS.length; i++) {
                    reveller.balls[i] = FairParts.part(this.items, BALLS[i], who.level());
                }
            }
        }
    }

    @Override
    @Nullable String weapon(RevellerEntity who) {
        String tool = who.tool();
        return tool.isEmpty() ? super.weapon(who) : tool;
    }

    @Override
    public void extractRenderState(RevellerEntity who, TroopRenderState state, float partialTicks) {
        state.input.still = false;
        if (state instanceof State reveller) {
            reveller.juggles = -1.0f;
        }
        super.extractRenderState(who, state, partialTicks);
    }

    /** Wo eine Hand nach so vielen Ticks der Schleife ist. */
    private static Vector3f hand(Vector3f[] path, float t) {
        float u = Mth.positiveModulo(t, LOOP) / LOOP * STEPS;
        int i = (int) u;
        return new Vector3f(path[i % STEPS]).lerp(path[(i + 1) % STEPS], u - i);
    }

    /**
     * Drei Bälle im Kreuz: Abwechselnd wirft eine Hand, alle acht Ticks. Jeder Ball fliegt {@link #FLIGHT} Ticks zur anderen Hand, ruht dort und wird wieder geworfen (jeder dritte Wurf ist seiner).
     */
    private static void juggle(State state, RulerMotion motion, PoseStack stack, SubmitNodeCollector collector, int light) {
        if (of != motion) {
            of = motion;
            rightHand = RulerAnimator.path(motion, "jongliert", "weapon_r", STEPS);
            leftHand = RulerAnimator.path(motion, "jongliert", "weapon_l", STEPS);
        }
        float half = LOOP / 2.0f;
        float s = (state.juggles - THROW) / half;
        for (int k = 0; k < BALLS.length; k++) {
            int event = Mth.floor((s - k) / 3.0f) * 3 + k;
            float u = (s - event) * half;
            Vector3f[] from = (event & 1) == 0 ? rightHand : leftHand;
            Vector3f[] to = (event & 1) == 0 ? leftHand : rightHand;
            float thrown = THROW + event * half;
            Vector3f at;
            if (u < FLIGHT) {
                float q = u / FLIGHT;
                at = hand(from, thrown).lerp(hand(to, thrown + FLIGHT), q);
                at.y -= 4.0f * HIGH * q * (1.0f - q);
                at.z -= 4.0f * q * (1.0f - q);                                                 // (vor dem Gesicht vorbei)
            } else {
                at = hand(to, state.juggles);
            }
            stack.pushPose();
            stack.translate(at.x / 16.0f, (at.y - 2.1f) / 16.0f, at.z / 16.0f);
            stack.rotate(Axis.XP.rotationDegrees(u * 26.0f));
            stack.scale(0.95f, 0.95f, 0.95f);
            state.balls[k].submit(stack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            stack.popPose();
        }
    }
}
