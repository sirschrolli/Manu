package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastView;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorWorkEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorWorkEntity.Kind;
import java.util.Map;
import java.util.WeakHashMap;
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
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** Zeichnet Schrollis Hände aus Licht, die rollende Weltkugel und die Abbilder alter Bosse (seit 2.0, {@link CreatorWorkEntity}). */
public class CreatorWorkRenderer extends EntityRenderer<CreatorWorkEntity, CreatorWorkRenderer.State> {
    /** So lang (Modelleinheiten) ist eine Hand vom Gelenk bis zu den Fingerspitzen; so weit vom Gelenk liegt ihre Mitte. */
    public static final float HAND_LENGTH = 40.0f;
    public static final float HAND_MIDDLE = 13.0f;
    private static final float WORLD_RADIUS = 24.0f;
    private static final float PLANET_RADIUS = 11.0f;
    private static final int BRIGHT = 0xF000F0;
    private static final Identifier WORLD = tex("welt");
    private static final Identifier WORLD_GLOW = tex("welt_glow");
    private static final int[] SHINE = {0xFFD890, 0xA890FF, 0xFFA040, 0xC8E0FF};
    /** Farbe der Abbilder je Gestalt. */
    private static final int[] IMAGE = {0xFFC860, 0xB490FF, 0xFF8A38, 0xBFD8FF};

    public static class State extends EntityRenderState {
        Kind kind = Kind.WORLD;
        int form = 1;
        float size = 1.0f;
        float fade = 1.0f;
        final Quaternionf turn = new Quaternionf();
        /** Welche der fernen Welten (1 bis 4; 0: die Weltkugel selbst). */
        int planet;
        @Nullable CreatorStance stance;
        @Nullable EchoImage image;
    }

    private final Map<CreatorWorkEntity, CreatorStance> stances = new WeakHashMap<>();
    private final Map<CreatorWorkEntity, EchoImage> images = new WeakHashMap<>();
    private final CreatorMesh mesh = new CreatorMesh();

    public CreatorWorkRenderer(EntityRendererProvider.Context context) {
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
    protected AABB getBoundingBoxForCulling(CreatorWorkEntity entity, float partialTicks) {
        return entity.getBoundingBox().inflate(entity.kind() == Kind.ECHO ? 16.0 : Math.max(entity.size, entity.wantedSize()) * 1.6 + 1.0);
    }

    @Override
    public void extractRenderState(CreatorWorkEntity work, State state, float partialTicks) {
        super.extractRenderState(work, state, partialTicks);
        state.kind = work.kind();
        state.form = work.form();
        state.size = Mth.lerp(partialTicks, work.sizeO, work.size);
        state.fade = Mth.lerp(partialTicks, work.fadeO, work.fade);
        work.turnO.slerp(work.turn, partialTicks, state.turn);
        if (state.kind == Kind.ECHO) {
            state.image = this.images.computeIfAbsent(work, EchoImage::new);
            state.image.follow(work, partialTicks);
            return;
        }
        state.planet = state.kind == Kind.PLANET ? Mth.clamp(work.what().isEmpty() ? 1 : work.what().charAt(0) - '0', 1, 4) : 0;
        boolean world = state.kind == Kind.WORLD || state.planet > 0;
        CreatorStance stance = this.stances.computeIfAbsent(work, w -> new CreatorStance(CreatorShape.of(w.kind() == Kind.PLANET ? "planet" : world ? "welt" : w.kind() == Kind.HAND_LEFT ? "hand_l" : "hand_r")));
        state.stance = stance;
        float t = state.ageInTicks;
        stance.form = world ? 1 : Math.min(3, state.form);
        stance.cull = BeastView.culls() && state.fade > 0.99f;
        if (world) {
            boolean ringed = state.planet == 0;
            stance.pose((bone, name, turn, place) -> {
                if (name.equals("wolken")) {
                    turn.rotateY(t * 0.011f);
                } else if (name.equals("ring")) {
                    turn.rotateXYZ(0.30f + Mth.sin(t * 0.03f) * 0.06f, t * 0.045f, 0.22f);
                    return ringed ? 1.0f : 0.0f;
                }
                return 1.0f;
            });
            return;
        }
        float curl = Mth.lerp(partialTicks, work.curlO, work.curl);
        float spread = Mth.lerp(partialTicks, work.spreadO, work.spread);
        float side = state.kind == Kind.HAND_LEFT ? -1.0f : 1.0f;
        float fade = state.fade;
        stance.pose((bone, name, turn, place) -> {
            char first = name.charAt(0);
            if (first == 'f') {
                int finger = name.charAt(1) - '0';
                char joint = name.charAt(2);
                // jeder Finger ein wenig später als der vorige, und nie ganz still
                float c = Mth.clamp(curl + Mth.sin(t * 0.07f + finger * 0.9f) * 0.03f * (1.0f - curl), 0.0f, 1.05f);
                float bend = joint == 'a' ? 76.0f * c - 14.0f * spread : joint == 'b' ? 92.0f * c : 62.0f * c;
                turn.rotateX(-bend * Mth.DEG_TO_RAD);
                if (joint == 'a') {
                    turn.rotateZ(side * (1.5f - finger) * 7.0f * spread * Mth.DEG_TO_RAD);
                }
            } else if (first == 't') {
                float c = Mth.clamp(curl, 0.0f, 1.0f);
                if (name.charAt(1) == 'a') {
                    turn.rotateZ(side * (-34.0f * c + 12.0f * spread) * Mth.DEG_TO_RAD).rotateX(-38.0f * c * Mth.DEG_TO_RAD);
                } else {
                    turn.rotateX(-30.0f * c * Mth.DEG_TO_RAD).rotateZ(side * -26.0f * c * Mth.DEG_TO_RAD);
                }
            } else if (name.startsWith("ring")) {
                int k = name.charAt(4) - '0';
                turn.rotateY(t * (0.05f + 0.03f * k) * ((k & 1) == 0 ? 1.0f : -1.0f)).rotateX(Mth.sin(t * 0.06f + k) * 0.10f);
                place.y += Mth.sin(t * 0.08f + k * 1.3f) * 0.5f;
                return fade;
            }
            return 1.0f;
        });
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poses, collector, camera);
        float fade = state.fade;
        if (fade <= 0.01f) {
            return;
        }
        float t = state.ageInTicks;
        int form = Mth.clamp(state.form, 1, 4) - 1;
        if (state.kind == Kind.ECHO) {
            if (state.image != null) {
                float flicker = 0.86f + 0.09f * Mth.sin(t * 0.5f) + 0.05f * Mth.sin(t * 1.7f);
                state.image.draw(poses, collector, camera, ARGB.color(Math.round(235.0f * fade * flicker), IMAGE[form]));
            }
            return;
        }
        CreatorStance stance = state.stance;
        if (stance == null) {
            return;
        }
        boolean world = state.kind == Kind.WORLD || state.planet > 0;
        float unit = state.planet > 0 ? state.size * 16.0f / PLANET_RADIUS : world ? state.size * 16.0f / WORLD_RADIUS : state.size * 16.0f / HAND_LENGTH;
        // der Schein um das Ganze
        float halo = world ? state.size * 3.6f : state.size * 1.9f;
        poses.pushPose();
        DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.GLOW_DISC, halo * (0.9f + 0.1f * fade), ARGB.color(Math.round((world ? 105 : 88) * fade),
                world ? 0x78B8FF : SHINE[form]), 0.0f);
        poses.popPose();

        poses.pushPose();
        poses.rotate(state.turn);
        poses.rotate(Axis.XP.rotationDegrees(180.0f));
        float grow = world ? unit : unit * (0.55f + 0.45f * fade);
        poses.scale(grow, grow, grow);
        if (!world) {
            poses.translate(0.0f, -HAND_MIDDLE / 16.0f, 0.0f);
        }
        String name = state.kind == Kind.HAND_LEFT ? "hand_l_" : "hand_r_";
        Identifier body = state.planet > 0 ? tex("planet_" + state.planet) : world ? WORLD : tex(name + (form + 1));
        Identifier glow = state.planet > 0 ? tex("planet_" + state.planet + "_glow") : world ? WORLD_GLOW : tex(name + (form + 1) + "_glow");
        int light = world ? state.lightCoords : BRIGHT;
        int white = ARGB.color(Math.round(255.0f * fade), 0xFFFFFF);
        RenderType type = fade > 0.99f ? RenderTypes.entityCutoutCull(body) : RenderTypes.entityTranslucent(body);
        collector.submitCustomGeometry(poses, type, (pose, buffer) -> this.mesh.draw(stance, false, pose, buffer, light, OverlayTexture.NO_OVERLAY, white));
        float shine = world ? 0.9f : 0.62f + 0.16f * Mth.sin(t * 0.21f);
        collector.order(1).submitCustomGeometry(poses, RenderTypes.eyes(glow), (pose, buffer) -> this.mesh.draw(stance, true, pose, buffer, BRIGHT, OverlayTexture.NO_OVERLAY,
                ARGB.color(Math.round(255.0f * shine * fade), 0xFFFFFF)));
        poses.popPose();
    }
}
