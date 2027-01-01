package io.github.sirschrolli.kingdomsatwar.client.renderer.sea;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastAnimator;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastRenderer;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastState;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creator.DivineShotRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.sky.GlowRenderTypes;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.DeepAct;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.DeepFishEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.GulperEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.StormEelEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Tiefenschlinger und Blitzaal (seit 2.0): Der Leib neigt sich um seine Mitte, der Schwanz schlägt zur Seite und legt sich in der Kurve herum. */
public class DeepFishRenderer<T extends DeepFishEntity> extends BeastRenderer<T, DeepFishRenderer.State> {
    /** Ein Fisch für das Bild: seine Lage im Raum. */
    public static class State extends BeastState {
        public float pitch;
        public float roll;
        /** So hoch liegt die Mitte über den Füßen (Blöcke). */
        public float middle;
        /** Der Köder des Schlingers: wo er gerade schwingt (Blöcke vom Ort des Fischs aus) und wie hell er leuchtet. */
        public final Vector3f lure = new Vector3f();
        public float lureGlow;
        /** Der Blitzaal: Punkte entlang seines Leibs, wie weit er geladen ist, wie lange der Schlag her ist (−1: keiner) und wen er trifft. */
        public Vector3f[] spine = NONE;
        public float charge;
        public float zap = -1.0f;
        public int seed;
        public final List<Vector3f> struck = new ArrayList<>();
    }

    /** Ein Lichthof, der das Dunkel aufhellt. */
    private static final RenderType HALO = GlowRenderTypes.glow(KingdomsAtWar.id("textures/entity/schrolli/glow_disc.png"));
    private static final Vector3f[] NONE = {};
    private static final String[] SPINE = {"leib", "glied1", "glied2", "glied3", "glied4", "glied5"};

    private final BeastShape shape;

    public DeepFishRenderer(EntityRendererProvider.Context context, String shape, float shadow) {
        super(context, example(shape), shadow);
        this.shape = BeastShape.of(shape);
    }

    private static State example(String shape) {
        State state = new State();
        state.pose = new BeastPose(BeastShape.of(shape));
        return state;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected BeastShape shape(T fish) {
        return this.shape;
    }

    @Override
    protected void animate(T fish, State state, BeastAnimator.Input in, float partialTicks) {
        state.pitch = fish.getXRot(partialTicks);
        state.roll = fish.roll(partialTicks);
        state.middle = fish.getBbHeight() * 0.5f;
        DeepAct act = fish.act();
        in.act = act.clip;
        in.since = fish.actTime(partialTicks);
        in.swims = true;
        in.beat = fish.beat(partialTicks);
        in.lookYaw = fish.bend(partialTicks);
        in.lookPitch = 0.0f;
        in.stares = true;
    }

    @Override
    public void extractRenderState(T fish, State state, float partialTicks) {
        super.extractRenderState(fish, state, partialTicks);
        state.seed = fish.getId();
        DeepAct act = fish.act();
        float since = fish.actTime(partialTicks);
        boolean well = !fish.isDeadOrDying();
        if (fish instanceof GulperEntity) {
            // im Dunkeln sieht man nur ihn: ein kleines warmes Licht, das langsam schwingt (wie die Laternen ringsum). Geht es aus, wird es ernst
            float breath = 0.78f + 0.22f * Mth.sin(state.ageInTicks * 0.055f);
            state.lureGlow = !well ? 0.0f : switch (act) {
                case LURK -> breath;
                case HUNT -> 0.35f * breath;
                case NONE, LET_GO, BITE -> 0.6f * breath;
                case WARN -> Math.max(0.0f, 0.8f - since * 0.2f);
                default -> 0.0f;
            };
            if (state.lureGlow > 0.01f) {
                this.place(state, this.animator(fish), "faden2", 0.0f, 13.4f, 0.0f, state.lure);
            }
        } else if (well && (act == DeepAct.CHARGE || act == DeepAct.DISCHARGE)) {
            state.charge = act == DeepAct.CHARGE ? Mth.clamp((since - 3.0f) / (DeepAct.CHARGE.ticks - 5.0f), 0.0f, 1.0f) : 0.0f;
            state.zap = act == DeepAct.DISCHARGE && since >= DeepAct.SHOCK && since < DeepAct.SHOCK + DeepArcs.LASTS ? since - DeepAct.SHOCK : -1.0f;
            state.spine = new Vector3f[SPINE.length];
            for (int i = 0; i < SPINE.length; i++) {
                this.place(state, this.animator(fish), SPINE[i], 0.0f, 0.0f, 0.0f, state.spine[i] = new Vector3f());
            }
            if (state.zap >= 0.0f) {
                Vec3 at = fish.getPosition(partialTicks);
                for (LivingEntity victim : fish.level().getEntitiesOfClass(LivingEntity.class, fish.getBoundingBox().inflate(StormEelEntity.SHOCK_RANGE),
                        e -> e != fish && e.isInWater() && !(e instanceof DeepFishEntity))) {
                    if (state.struck.size() < 4) {
                        state.struck.add(victim.getPosition(partialTicks).add(0.0, victim.getBbHeight() * 0.5, 0.0).subtract(at).toVector3f());
                    }
                }
            }
        }
    }

    /** Ein Punkt an einem Knochen, in Blöcken vom Ort des Fischs aus und so gedreht, wie er gerade im Wasser liegt (siehe {@link #setupRotations}). */
    private void place(State state, BeastAnimator animator, String bone, float x, float y, float z, Vector3f out) {
        animator.point(bone, x, y, z, out);
        out.set(-out.x, out.y, -out.z).mul(state.size);
        out.rotateZ(state.roll * Mth.DEG_TO_RAD).rotateX(-state.pitch * Mth.DEG_TO_RAD);
        out.y += state.middle / Math.max(0.05f, state.scale);
        out.rotateY((180.0f - state.bodyRot) * Mth.DEG_TO_RAD).mul(state.scale);
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poses, collector, camera);
        if (state.isInvisible) {
            return;
        }
        if (state.lureGlow > 0.01f) {
            poses.pushPose();
            poses.translate(state.lure.x, state.lure.y, state.lure.z);
            // (ein Stück zum Auge hin, das Bild bleibt gleich groß: sonst verdeckt die Laterne selbst die Mitte ihres Lichts)
            poses.last().pose().scaleLocal(Math.max(0.3f, 1.0f - 0.55f * state.scale / (float) Math.max(1.0, Math.sqrt(state.distanceToCameraSq))));
            float glow = state.lureGlow;
            DivineShotRenderer.billboard(poses, collector, camera, HALO, 4.4f * state.scale, ARGB.color(Math.round(70 * glow), 0xFF9A3C), 0.0f);
            DivineShotRenderer.billboard(poses, collector, camera, HALO, 1.7f * state.scale, ARGB.color(Math.round(170 * glow), 0xFFB858), 0.0f);
            DivineShotRenderer.billboard(poses, collector, camera, HALO, 0.75f * state.scale, ARGB.color(Math.round(255 * glow), 0xFFF2D0), 0.0f);
            poses.popPose();
        }
        if (state.spine.length > 0 && (state.charge > 0.0f || state.zap >= 0.0f)) {
            Vec3 eye = camera.pos.subtract(state.x, state.y, state.z);
            Vector3f middle = state.spine[2];
            float shine = state.zap >= 0.0f ? 1.0f - state.zap / DeepArcs.LASTS : 0.35f * state.charge;
            poses.pushPose();
            poses.translate(middle.x, middle.y, middle.z);
            DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.GLOW_DISC, state.zap >= 0.0f ? 8.0f + state.zap * 0.9f : 3.0f + 2.0f * state.charge,
                    ARGB.color(Math.round(170 * shine), 0x4FA8FF), 0.0f);
            poses.popPose();
            collector.order(1).submitCustomGeometry(poses, RenderTypes.lightning(), (pose, buffer) -> DeepArcs.draw(state, eye, pose, buffer));
        }
    }

    /** Erst die Richtung (wie jedes Wesen), dann Neigung und Lage um die Mitte des Leibs; die Gestalt ist um ihre eigene Mitte gebaut. */
    @Override
    protected void setupRotations(State state, PoseStack poses, float bodyRot, float entityScale) {
        super.setupRotations(state, poses, bodyRot, entityScale);
        poses.translate(0.0f, state.middle / Math.max(0.05f, entityScale), 0.0f);
        poses.rotateDegrees(Axis.XP, -state.pitch);
        poses.rotateDegrees(Axis.ZP, state.roll);
    }

    @Override
    protected AABB getBoundingBoxForCulling(T fish, float partialTicks) {
        return super.getBoundingBoxForCulling(fish, partialTicks).inflate(fish.length * 0.7 * fish.getScale());
    }
}
