package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.client.renderer.festival.FairParts;
import io.github.sirschrolli.kingdomsatwar.client.renderer.festival.RoyalCrownLayer;
import io.github.sirschrolli.kingdomsatwar.festival.crown.CanopyEntity;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Crownings;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Choreography;
import io.github.sirschrolli.kingdomsatwar.festival.fair.KeeperEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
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
        /** Um wie viel Grad der Akrobat gerade über die Hände gerollt ist (0: Er steht). */
        public float wheel;
        /** Was der Page vor sich her trägt: das Samtkissen und darauf die Krone ({@code null}: nichts). */
        public @Nullable ItemStackRenderState cushion;
        public @Nullable ItemStackRenderState crown;
        /** Die Laterne in seiner Faust ({@code null}: keine), und wie weit sie gerade schwingt (−1 bis 1). */
        public @Nullable ItemStackRenderState lamp;
        public float swing;
        public float flicker;
    }

    /** So groß ist die Laterne (ihr Modell füllt einen Block), und so hoch über ihrer Mitte sitzt der Ring, an dem sie hängt. */
    private static final float LAMP = 0.52f;
    private static final float RING = 6.9f / 16.0f;
    /** Wohin die Kamera gerade schaut (für den Schein um die Flamme). */
    private final org.joml.Quaternionf eye = new org.joml.Quaternionf();

    /** So viel schneller als beim Tanz schreiten die Paare herein ({@code BallNight.PACE} durch das Tempo der Bewegung). */
    private static final double ENTERS = 0.0572 / (18.0 / 16.0 / (4.0 * io.github.sirschrolli.kingdomsatwar.festival.ball.BallDance.EIGHTH));
    private static final String SERVES = "serviert";

    /** Das Schwert der Leibwache, das Banner, und womit man beides trägt: {@code <Haltung>} im Stehen, {@code <Haltung>_geht} im Gehen. */
    private static final String SWORD = "wp_longsword";
    private static final String BANNER = "wp_banner";
    /** So groß liegt das Kissen auf den Händen des Pagen. */
    private static final float CUSHION = 0.62f;
    /** So hoch ist es (Blöcke, vor dem Verkleinern): Darauf liegt die Krone. */
    private static final float PLUMP = 0.41f;
    /** Der Page ist klein, die Krone nicht: So viel größer wird sie gezeichnet als er. */
    private static final float GROWN = 1.47f;

    /** Um so viel schneller spielen die Spielleute auf dem Jahrmarkt (118 statt 104 Schläge in der Minute). */
    private static final double LIVELY = 118.0 / 104.0;
    /** So viele Punkte höher steht, wer auf Stelzen geht (dieselbe Zahl in tools/entitygen/rulers/truppen_volk.py). */
    private static final float STILTS = 19.0f;
    /** Die Mitte eines Menschen, der Arme und Beine von sich streckt (Blöcke über dem Boden): Um sie rollt er. */
    private static final float NAVEL = 1.03f;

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
                if (state instanceof State reveller && reveller.cushion != null && !state.isInvisible && state.animator != null) {
                    carry(reveller, poseStack, collector, light);
                }
                if (state instanceof State reveller && reveller.lamp != null && !state.isInvisible && state.animator != null) {
                    lamp(reveller, poseStack, collector, RevellerRenderer.this.eye);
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
        if (who.trade().equals("stilt_walker")) {
            state.y += STILTS / 16.0 * state.scale;
        } else if (who instanceof KeeperEntity) {
            // (an seiner Bude brennt am Abend eine Laterne)
            long hour = Math.floorMod(who.level().getOverworldClockTime(), 24000L);
            if (hour > 11600L && hour < 23000L) {
                state.lightCoords = LightCoordsUtil.pack(Math.max(12, LightCoordsUtil.block(state.lightCoords)), LightCoordsUtil.sky(state.lightCoords));
            }
        }
        String loop = who.loop();
        if (loop.isEmpty()) {
            return;
        }
        if (loop.equals(RevellerEntity.POLE_RIGHT) || loop.equals(RevellerEntity.POLE_LEFT)) {
            CanopyEntity canopy = who.canopy();
            if (canopy != null) {
                // (die Stange läuft durch seine Hand: Er steht im Bild genau dort, wo der Himmel gerade ist)
                float turn = canopy.heading(partialTicks);
                net.minecraft.world.phys.Vec3 at = CanopyEntity.beside(canopy.place(partialTicks), turn, who.slot());
                state.x = at.x;
                state.z = at.z;
                state.bodyRot = turn;
                state.yRot = 0.0f;
                state.xRot = 0.0f;
            }
            state.input.stanceTime = Float.NaN;
            return;
        }
        state.input.stanceTime = Float.NaN;
        if (loop.equals(SERVES)) {
            return;                                                                            // (mit dem Tablett geht er auch)
        }
        double ticks = ticks(who, partialTicks);
        state.input.still = true;
        state.input.fade = 4.0f;
        if (loop.equals(RevellerEntity.BALL)) {
            io.github.sirschrolli.kingdomsatwar.festival.ball.BallFloor floor = who.floor();
            if (floor != null) {
                // (auf dem Ball steht jeder im Bild genau dort, wo ihn die Musik haben will)
                io.github.sirschrolli.kingdomsatwar.festival.ball.BallDance.Step step = who.step(floor, ticks);
                RulerMotion.Clip clip = RulerMotion.of("troop_alltag").clip(step.clip());
                state.input.stanceTime = clip == null || step.phase() < 0.0 ? Float.NaN : (float) (step.phase() * clip.ticks);
                state.input.fade = 5.0f;
                if (Math.hypot(step.at().x - state.x, step.at().z - state.z) < 0.7) {
                    state.x = step.at().x;
                    state.z = step.at().z;
                }
                state.bodyRot = step.yaw();
                state.yRot = 0.0f;
                state.xRot = 0.0f;
            }
            return;
        }
        if (loop.equals(RevellerEntity.ESCORT) || loop.equals(RevellerEntity.ESCORTED)) {
            RulerMotion.Clip clip = RulerMotion.of("troop_alltag").clip(loop.equals(RevellerEntity.ESCORT) ? "schreitet_m" : "schreitet_f");
            state.input.stanceTime = clip == null ? Float.NaN : (float) Mth.positiveModulo(ticks * ENTERS, clip.ticks);
            return;
        }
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
                state.input.stanceTime = (float) Mth.positiveModulo(who.slot() == RevellerEntity.LIVELY ? ticks * LIVELY : ticks, clip.ticks);
            }
        }
        if (state instanceof State reveller) {
            if (loop.equals(RevellerEntity.WHEEL)) {
                float u = Mth.clamp((float) ticks / RevellerEntity.WHEEL_TICKS, 0.0f, 1.0f);
                reveller.wheel = (who.slot() == 2 ? 360.0f : -360.0f) * u;
                state.input.stanceTime = 0.0f;
                state.input.fade = 2.5f;
            }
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
        return tool.isEmpty() ? super.weapon(who) : carries(who) || lit(who) ? EMPTY : tool;
    }

    /** Trägt er eine Laterne? */
    private static boolean lit(RevellerEntity who) {
        return who.tool().equals(io.github.sirschrolli.kingdomsatwar.embassy.Smugglers.LAMP);
    }

    /** Auf dem Hofball: in den Farben seines Reichs. */
    @Override
    TroopLook dress(RevellerEntity who, TroopRenderState state, String kind, @Nullable String weapon) {
        TroopLook look = super.dress(who, state, kind, weapon);
        if (who.garb().isEmpty()) {
            return look;
        }
        Gala gala = Gala.of(who.garb(), who.trade(), who.isFeminine(), who.getUUID().hashCode(), weapon == null || weapon.isEmpty() || weapon.equals(EMPTY) ? null : weapon, kind);
        gala.dress(state);
        return gala.look();
    }

    /** Trägt er das Kissen? */
    private static boolean carries(RevellerEntity who) {
        return who.tool().equals(Crownings.CUSHION) || who.tool().equals(Crownings.EMPTY_CUSHION);
    }

    @Override
    @Nullable String stance(RevellerEntity who) {
        if (who.posture() == null) {
            if (carries(who)) {
                return "bringt";
            }
            if (lit(who)) {
                return "leuchtet";
            }
            if (who.tool().equals(SWORD)) {
                return "wacht";
            }
            if (who.tool().equals(BANNER)) {
                return "steht_stab";
            }
        }
        return super.stance(who);
    }

    /** Wer Schwert, Banner oder Kissen trägt, winkt und streckt sich nicht. */
    @Override
    boolean idles(RevellerEntity who) {
        return !carries(who) && !lit(who) && !who.tool().equals(SWORD) && !who.tool().equals(BANNER);
    }

    @Override
    @Nullable String gait(RevellerEntity who) {
        String loop = who.loop();
        if (loop.equals(RevellerEntity.POLE_RIGHT) || loop.equals(RevellerEntity.POLE_LEFT)) {
            return loop + "_geht";
        }
        if (loop.equals(SERVES)) {
            return "serviert_geht";
        }
        return carries(who) ? "bringt_geht" : lit(who) ? "leuchtet_geht" : who.tool().equals(SWORD) ? "wacht_geht" : who.tool().equals(BANNER) ? "geht_stab" : super.gait(who);
    }

    @Override
    public void extractRenderState(RevellerEntity who, TroopRenderState state, float partialTicks) {
        state.input.still = false;
        if (state instanceof State reveller) {
            reveller.juggles = -1.0f;
            reveller.wheel = 0.0f;
            reveller.cushion = carries(who) ? FairParts.part(this.items, "crown_cushion", who.level()) : null;
            reveller.crown = who.tool().equals(Crownings.CUSHION) ? FairParts.part(this.items, "crown", who.level()) : null;
            reveller.lamp = lit(who) ? FairParts.part(this.items, "shade_lantern", who.level()) : null;
        }
        super.extractRenderState(who, state, partialTicks);
        if (state instanceof State reveller && reveller.lamp != null) {
            float age = who.tickCount + partialTicks;
            reveller.swing = Mth.sin(age * 0.29f) * (0.25f + 0.75f * Math.min(1.0f, state.walkAnimationSpeed * 2.0f));
            reveller.flicker = 0.88f + 0.08f * Mth.sin(age * 0.71f) + 0.04f * Mth.sin(age * 1.93f + 1.0f);
            // (sie leuchtet ihm ins Gesicht)
            state.lightCoords = LightCoordsUtil.pack(Math.max(11, LightCoordsUtil.block(state.lightCoords)), LightCoordsUtil.sky(state.lightCoords));
        }
    }

    @Override
    public void submit(TroopRenderState state, PoseStack stack, SubmitNodeCollector collector, net.minecraft.client.renderer.state.level.CameraRenderState camera) {
        this.eye.set(camera.orientation);
        super.submit(state, stack, collector, camera);
    }

    /** Die Blendlaterne hängt an ihrem Ring in der Faust und schwingt beim Gehen; um die Flamme liegt ein warmer Schein. */
    private static void lamp(State state, PoseStack stack, SubmitNodeCollector collector, org.joml.Quaternionf eye) {
        Vector3f at = fist(state.animator, "weapon_r");
        stack.pushPose();
        stack.translate(at.x, at.y, at.z);
        stack.rotate(Axis.ZP.rotationDegrees(180.0f + state.swing * 7.0f));                     // (im Modell zeigt y nach unten)
        stack.rotate(Axis.XP.rotationDegrees(state.swing * 9.0f));
        stack.translate(0.0f, -RING * LAMP - 0.055f, 0.0f);                                     // (sonst verschwände der Ring ganz in der Faust)
        stack.pushPose();
        stack.scale(LAMP, LAMP, LAMP);
        state.lamp.submit(stack, collector, LightCoordsUtil.pack(14, 0), OverlayTexture.NO_OVERLAY, state.outlineColor);
        stack.popPose();
        // (die Scheibe schaut immer zur Kamera, wie auch immer er sich gerade dreht)
        org.joml.Matrix3f back = new org.joml.Matrix3f(stack.last().pose()).invert();
        Vector3f right = back.transform(new Vector3f(1.0f, 0.0f, 0.0f).rotate(eye));
        Vector3f up = back.transform(new Vector3f(0.0f, 1.0f, 0.0f).rotate(eye));
        Vector3f flame = new Vector3f(0.0f, -2.2f / 16.0f * LAMP, -0.05f);
        float bright = state.flicker;
        collector.submitCustomGeometry(stack, io.github.sirschrolli.kingdomsatwar.client.renderer.ColorGlow.GLOW, (pose, buffer) -> {
            io.github.sirschrolli.kingdomsatwar.client.renderer.ColorGlow.halo(pose.pose(), buffer, flame, right, up, 1.05f * bright, net.minecraft.util.ARGB.color(Math.round(34 * bright), 0xFF9A3C), 18);
            io.github.sirschrolli.kingdomsatwar.client.renderer.ColorGlow.halo(pose.pose(), buffer, flame, right, up, 0.42f * bright, net.minecraft.util.ARGB.color(Math.round(88 * bright), 0xFFC060), 14);
        });
        stack.popPose();
    }

    /** Das Rad: Der ganze Mensch rollt um seine Mitte zur Seite. */
    @Override
    protected void setupRotations(TroopRenderState state, PoseStack stack, float bodyRot, float entityScale) {
        super.setupRotations(state, stack, bodyRot, entityScale);
        if (state instanceof State reveller && reveller.wheel != 0.0f) {
            stack.translate(0.0f, NAVEL, 0.0f);
            stack.rotate(Axis.ZP.rotationDegrees(reveller.wheel));
            stack.translate(0.0f, -NAVEL, 0.0f);
        }
    }

    /** Wo diese Faust gerade ist (Blöcke, im Raum des Modells). */
    private static Vector3f fist(RulerAnimator animator, String bone) {
        PoseStack stack = new PoseStack();
        animator.enter(bone, stack);
        return stack.last().pose().getTranslation(new Vector3f());
    }

    /** Das Kissen liegt waagerecht auf beiden Händen, darauf die Krone. */
    private static void carry(State state, PoseStack stack, SubmitNodeCollector collector, int light) {
        Vector3f at = fist(state.animator, "weapon_r").add(fist(state.animator, "weapon_l")).mul(0.5f);
        stack.pushPose();
        stack.translate(at.x, at.y - 0.09f, at.z - 0.02f);
        stack.rotate(Axis.ZP.rotationDegrees(180.0f));                                          // (im Modell zeigt y nach unten)
        stack.pushPose();
        stack.scale(CUSHION, CUSHION, CUSHION);
        stack.translate(0.0f, 0.5f, 0.0f);
        state.cushion.submit(stack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        stack.popPose();
        if (state.crown != null) {
            stack.translate(0.0f, PLUMP * CUSHION, 0.0f);
            stack.scale(RoyalCrownLayer.WIDE * GROWN, RoyalCrownLayer.HIGH * GROWN, RoyalCrownLayer.WIDE * GROWN);
            stack.translate(0.0f, 0.5f, 0.0f);
            state.crown.submit(stack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
        stack.popPose();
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
