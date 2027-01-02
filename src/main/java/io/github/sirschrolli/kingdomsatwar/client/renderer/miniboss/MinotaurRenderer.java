package io.github.sirschrolli.kingdomsatwar.client.renderer.miniboss;

import static io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim.DEG;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.CreatureRenderState;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MinotaurEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Asterion, der Minotaurus (3.1.1): das Modell aus {@code tools/entitygen/models/minotaur.py} mit glühenden Augen. Schwerer Gang
 * auf den Hufen, Atmen, der Schwanz pendelt, der Hieb mit der Labrys von oben. Schlafend kniet er nicht, er döst im Stehen
 * (Kopf auf der Brust, die Axt gesenkt). Eigene Haltungen: scharren (Kopf tief, die Hörner nach vorn, ein Huf scharrt), stürmen
 * (weit vorgebeugt, die Arme zurück), betäubt (er schwankt, der Kopf wackelt), die Axt hoch, Wirbel (er dreht sich mit
 * ausgestreckten Armen), sich aufbäumen und stampfen, brüllen.
 */
public class MinotaurRenderer extends MobRenderer<MinotaurEntity, CreatureRenderState, MinotaurRenderer.Model> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/minotaur/minotaur.png");
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/minotaur/minotaur_glow.png"));

    public static class State extends CreatureRenderState {
        public byte pose;
        public float amount;
        public float spin;
        public boolean awake;
    }

    public static final class Model extends EntityModel<CreatureRenderState> {
        private final ModelPart hips;
        private final ModelPart body;
        private final ModelPart head;
        private final ModelPart leftEar;
        private final ModelPart rightEar;
        private final ModelPart leftArm;
        private final ModelPart rightArm;
        private final ModelPart leftForearm;
        private final ModelPart rightForearm;
        private final ModelPart labrys;
        private final ModelPart leftLeg;
        private final ModelPart rightLeg;
        private final ModelPart leftShin;
        private final ModelPart rightShin;
        private final ModelPart leftFoot;
        private final ModelPart rightFoot;
        private final ModelPart tail;
        private final ModelPart tailTip;

        public Model(ModelPart root) {
            super(root);
            this.hips = root.getChild("hips");
            this.body = this.hips.getChild("body");
            this.head = this.body.getChild("head");
            this.leftEar = this.head.getChild("left_ear");
            this.rightEar = this.head.getChild("right_ear");
            this.leftArm = this.body.getChild("left_arm");
            this.rightArm = this.body.getChild("right_arm");
            this.leftForearm = this.leftArm.getChild("left_forearm");
            this.rightForearm = this.rightArm.getChild("right_forearm");
            this.labrys = this.rightForearm.getChild("labrys");
            this.leftLeg = this.hips.getChild("left_leg");
            this.rightLeg = this.hips.getChild("right_leg");
            this.leftShin = this.leftLeg.getChild("left_shin");
            this.rightShin = this.rightLeg.getChild("right_shin");
            this.leftFoot = this.leftShin.getChild("left_foot");
            this.rightFoot = this.rightShin.getChild("right_foot");
            this.tail = this.hips.getChild("tail");
            this.tailTip = this.tail.getChild("tail_tip");
        }

        @Override
        public void setupAnim(CreatureRenderState state) {
            super.setupAnim(state);
            float t = state.ageInTicks;
            float pos = state.walkAnimationPos;
            float speed = Math.min(state.walkAnimationSpeed, 1.0f);
            float stride = pos * 0.45f;

            // schwerer Gang: Schenkel vor und zurück, das Sprunggelenk federt nach, der Körper wiegt und wippt
            float swing = Mth.cos(stride) * 0.75f * speed;
            this.leftLeg.xRot += swing;
            this.rightLeg.xRot -= swing;
            this.leftShin.xRot += Math.max(0.0f, -Mth.sin(stride)) * 0.6f * speed;
            this.rightShin.xRot += Math.max(0.0f, Mth.sin(stride)) * 0.6f * speed;
            this.leftArm.xRot -= swing * 0.55f;
            this.rightArm.xRot += swing * 0.35f;
            this.body.zRot += Mth.sin(stride) * 0.05f * speed;
            this.hips.y += Math.abs(Mth.cos(stride)) * 0.9f * speed;

            // Atmen, pendelnder Schwanz, zuckende Ohren
            float breathe = Mth.sin(t * 0.07f);
            this.body.xRot += breathe * 0.025f;
            this.head.xRot -= breathe * 0.02f;
            this.leftArm.zRot -= 0.04f + breathe * 0.02f;
            this.rightArm.zRot += 0.04f + breathe * 0.02f;
            this.tail.zRot += Mth.sin(t * 0.09f) * 0.18f + Mth.sin(stride) * 0.2f * speed;
            this.tail.xRot += Mth.sin(t * 0.05f) * 0.06f;
            this.tailTip.zRot += Mth.sin(t * 0.09f - 0.8f) * 0.22f;
            this.leftEar.zRot += Mth.sin(t * 0.13f) * 0.08f;
            this.rightEar.zRot -= Mth.sin(t * 0.11f) * 0.08f;

            // er schaut sich um – nicht im Schlaf (dann ruht der Kopf gerade auf der Brust)
            if (!(state instanceof State bull) || bull.awake) {
                this.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * DEG * 0.8f;
                this.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * DEG * 0.5f;
            }

            // der Hieb mit der Labrys: ausholen über die Schulter (bis 0,28 s), niederschmettern (bis 0,42 s), erholen
            float s = Anim.seconds(state.attack, t);
            if (s >= 0.0f && s < 0.95f) {
                float raise = s < 0.28f ? Mth.sin(s / 0.28f * Mth.HALF_PI) : s < 0.42f ? 1.0f - (s - 0.28f) / 0.14f : 0.0f;
                float chop = s < 0.28f ? 0.0f : s < 0.42f ? (s - 0.28f) / 0.14f : Math.max(0.0f, 1.0f - (s - 0.42f) / 0.5f);
                this.rightArm.xRot -= 2.6f * raise - 0.5f * chop;
                this.rightArm.zRot -= 0.2f * raise;
                this.rightForearm.xRot += 0.4f * raise;
                this.body.xRot -= 0.12f * raise - 0.25f * chop;
                this.body.yRot -= 0.25f * raise - 0.2f * chop;
                this.head.xRot += 0.15f * chop;
            }

            if (!(state instanceof State st)) {
                return;
            }
            if (!st.awake) {
                // er döst im Stehen: in sich zusammengesunken, der Kopf auf der Brust, die Labrys gesenkt – ihr Kopf ruht vor
                // seinen Hufen im Stroh
                this.body.xRot += 0.3f;
                this.head.xRot += 0.55f;
                this.leftArm.xRot -= 0.15f;
                this.rightArm.xRot -= 0.35f;
                this.labrys.xRot += 2.27f;
                this.tail.xRot -= 0.2f;
                return;
            }
            float a = st.amount;
            if (a <= 0.001f) {
                return;
            }
            switch (st.pose) {
                case MinotaurEntity.POSE_PAW -> {
                    // Kopf tief, die Hörner nach vorn, der rechte Huf scharrt
                    this.body.xRot += 0.42f * a;
                    this.head.xRot += 0.45f * a;
                    this.leftArm.xRot += 0.35f * a;
                    this.rightArm.xRot += 0.3f * a;
                    this.rightLeg.xRot += (Mth.sin(t * 0.9f) * 0.5f - 0.15f) * a;
                    this.rightShin.xRot += Math.max(0.0f, Mth.sin(t * 0.9f)) * 0.5f * a;
                    this.tail.xRot -= 0.5f * a;
                }
                case MinotaurEntity.POSE_CHARGE -> {
                    // weit vorgebeugt, die Hörner voran, die Arme zurückgerissen
                    this.body.xRot += 0.75f * a;
                    this.head.xRot += 0.2f * a;
                    this.leftArm.xRot += 0.9f * a;
                    this.rightArm.xRot += 0.7f * a;
                    this.leftArm.zRot -= 0.25f * a;
                    this.rightArm.zRot += 0.25f * a;
                    this.tail.xRot -= 0.9f * a;
                }
                case MinotaurEntity.POSE_STUN -> {
                    // er schwankt, der Kopf wackelt, die Arme hängen
                    this.body.zRot += Mth.sin(t * 0.35f) * 0.12f * a;
                    this.body.xRot += 0.18f * a;
                    this.head.yRot += Mth.sin(t * 0.8f) * 0.35f * a;
                    this.head.xRot += 0.35f * a;
                    this.leftArm.xRot -= 0.15f * a;
                    this.rightArm.xRot -= 0.1f * a;
                    this.labrys.xRot -= 0.7f * a;
                }
                case MinotaurEntity.POSE_RAISE -> {
                    // die Labrys über den Kopf
                    this.rightArm.xRot = Mth.lerp(a, this.rightArm.xRot, -2.75f);
                    this.leftArm.xRot = Mth.lerp(a, this.leftArm.xRot, -2.5f);
                    this.rightArm.zRot = Mth.lerp(a, this.rightArm.zRot, 0.25f);
                    this.leftArm.zRot = Mth.lerp(a, this.leftArm.zRot, -0.25f);
                    this.labrys.zRot += 1.2f * a;
                    this.body.xRot -= 0.12f * a;
                    this.head.xRot -= 0.25f * a;
                }
                case MinotaurEntity.POSE_WHIRL -> {
                    // die Arme weit ausgestreckt, die Axt waagerecht
                    this.rightArm.zRot = Mth.lerp(a, this.rightArm.zRot, 1.35f);
                    this.leftArm.zRot = Mth.lerp(a, this.leftArm.zRot, -1.35f);
                    this.rightArm.xRot = Mth.lerp(a, this.rightArm.xRot, -0.2f);
                    this.leftArm.xRot = Mth.lerp(a, this.leftArm.xRot, -0.2f);
                    this.labrys.xRot += 0.9f * a;
                }
                case MinotaurEntity.POSE_REAR -> {
                    // er bäumt sich auf: der rechte Huf hoch, die Arme hoch, der Oberkörper zurück
                    this.rightLeg.xRot -= 1.35f * a;
                    this.rightShin.xRot += 0.55f * a;
                    this.body.xRot -= 0.2f * a;
                    this.leftArm.xRot -= 1.4f * a;
                    this.rightArm.xRot -= 1.2f * a;
                    this.leftArm.zRot -= 0.3f * a;
                    this.rightArm.zRot += 0.3f * a;
                    this.head.xRot -= 0.3f * a;
                }
                case MinotaurEntity.POSE_SLAM -> {
                    // der Huf schlägt auf, der Oberkörper fällt nach vorn
                    this.body.xRot += 0.32f * a;
                    this.head.xRot += 0.2f * a;
                    this.leftArm.xRot -= 0.3f * a;
                    this.rightArm.xRot -= 0.2f * a;
                    this.rightLeg.xRot -= 0.15f * a;
                }
                case MinotaurEntity.POSE_ROAR -> {
                    // Kopf in den Nacken, die Arme weit
                    this.head.xRot -= 0.75f * a;
                    this.rightArm.zRot += 0.9f * a;
                    this.leftArm.zRot -= 0.9f * a;
                    this.rightArm.xRot -= 0.35f * a;
                    this.leftArm.xRot -= 0.35f * a;
                    this.body.xRot -= 0.18f * a;
                }
                default -> { }
            }
        }
    }

    public MinotaurRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModModelLayers.MINOTAUR)), 1.0f);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public Identifier getTextureLocation(CreatureRenderState state) {
        return TEXTURE;
    }

    @Override
    public CreatureRenderState createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MinotaurEntity entity, CreatureRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attack.copyFrom(entity.chopAnimation);
        if (state instanceof State s) {
            s.pose = entity.shownPose();
            s.amount = entity.poseAmount(partialTicks);
            s.spin = entity.spin(partialTicks);
            s.awake = entity.isAwake();
        }
    }

    @Override
    protected void setupRotations(CreatureRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(state, poseStack, bodyRot, scale);
        if (state instanceof State s && s.spin != 0.0f) {
            poseStack.rotate(Axis.YP.rotationDegrees(-s.spin));
        }
    }
}
