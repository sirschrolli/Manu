package io.github.sirschrolli.kingdomsatwar.client.renderer.miniboss;

import static io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim.DEG;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.CreatureRenderState;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.NecromancerEntity;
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
 * Malachor, der Nekromant (3.5.0): das Modell aus {@code tools/entitygen/models/necromancer.py} mit glühenden Augen, Runen, Knochenhand
 * und Totenfeuer. Er geht langsam, der Umhang weht, das Feuer auf dem Stab flackert; den Stab hält er immer aufrecht (auch beim Gehen
 * setzt er ihn auf). Im Schlaf steht er über den Stab gebeugt, beide Hände darauf, den Kopf gesenkt. Eigene Haltungen: der Totenruf
 * (beide Arme hoch, den Stab gen Himmel), der Seelenblitz (die Knochenhand nach vorn gestoßen, der Stab zum Ziel geneigt), der Griff der
 * Toten (vorgebeugt, die Klaue zum Boden), der Schattenschritt (er hüllt sich in den Umhang) und die Seelenernte (er schwebt mit
 * ausgebreiteten Armen). Dazu der Hieb mit dem Stab.
 */
public class NecromancerRenderer extends MobRenderer<NecromancerEntity, CreatureRenderState, NecromancerRenderer.Model> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/necromancer/necromancer.png");
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/necromancer/necromancer_glow.png"));

    public static class State extends CreatureRenderState {
        public byte pose;
        public float amount;
        public boolean awake;
    }

    public static final class Model extends EntityModel<CreatureRenderState> {
        private final ModelPart body;
        private final ModelPart cape;
        private final ModelPart head;
        private final ModelPart hoodTip;
        private final ModelPart rightArm;
        private final ModelPart leftArm;
        private final ModelPart rightForearm;
        private final ModelPart leftForearm;
        private final ModelPart staff;
        private final ModelPart flame;
        private final ModelPart rightLeg;
        private final ModelPart leftLeg;

        public Model(ModelPart root) {
            super(root);
            this.body = root.getChild("body");
            this.cape = this.body.getChild("cape");
            this.head = this.body.getChild("head");
            this.hoodTip = this.head.getChild("hood_tip");
            this.rightArm = this.body.getChild("right_arm");
            this.leftArm = this.body.getChild("left_arm");
            this.rightForearm = this.rightArm.getChild("right_forearm");
            this.leftForearm = this.leftArm.getChild("left_forearm");
            this.staff = this.rightForearm.getChild("staff");
            this.flame = this.staff.getChild("flame");
            this.rightLeg = root.getChild("right_leg");
            this.leftLeg = root.getChild("left_leg");
        }

        @Override
        public void setupAnim(CreatureRenderState state) {
            super.setupAnim(state);
            float t = state.ageInTicks;
            float pos = state.walkAnimationPos;
            float speed = Math.min(state.walkAnimationSpeed, 1.0f);
            float stride = pos * 0.5f;
            State st = state instanceof State s ? s : null;
            boolean awake = st == null || st.awake;

            // ein langsamer, schleppender Gang: die Beine schwingen knapp unter der Robe, der Umhang weht nach hinten
            float swing = Mth.cos(stride) * 0.32f * speed;
            this.rightLeg.xRot += swing;
            this.leftLeg.xRot -= swing;
            this.leftArm.xRot -= swing * 0.6f;
            this.rightArm.xRot += swing * 0.25f;
            this.body.y += Math.abs(Mth.cos(stride)) * 0.5f * speed;
            this.cape.xRot += speed * 0.32f + Mth.sin(t * 0.08f) * 0.035f + Math.abs(Mth.sin(stride)) * 0.08f * speed;
            this.hoodTip.xRot += Mth.sin(t * 0.07f) * 0.05f - speed * 0.12f;

            // Atmen
            float breathe = Mth.sin(t * 0.06f);
            this.body.xRot += breathe * 0.02f;
            this.leftArm.zRot -= breathe * 0.02f;

            // er schaut sich um – nicht im Schlaf
            if (awake) {
                this.head.yRot += Mth.clamp(state.yRot, -45.0f, 45.0f) * DEG * 0.85f;
                this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * DEG * 0.6f;
            }

            float staffTilt = 0.0f;
            float flameSize = awake ? 1.0f : 0.6f;

            if (st != null && !st.awake) {
                // im Schlaf: über den Stab gebeugt, beide Hände darauf (die Knochenhand über der rechten), der Kopf tief gesenkt
                this.body.xRot += 0.2f;
                this.head.xRot += 0.8f;
                this.rightArm.xRot = -0.75f;
                this.rightArm.zRot = 0.05f;
                this.rightForearm.xRot = -0.65f;
                this.leftArm.xRot = -0.95f;
                this.leftArm.yRot = -0.3f;
                this.leftArm.zRot = 0.62f;
                this.leftForearm.xRot = -0.8f;
                this.cape.xRot -= 0.1f;
            } else if (st != null && st.amount > 0.001f) {
                float a = st.amount;
                switch (st.pose) {
                    case NecromancerEntity.POSE_RAISE -> {
                        // beide Arme hoch, den Stab gen Himmel, den Kopf im Nacken
                        this.rightArm.xRot = Mth.lerp(a, this.rightArm.xRot, -2.45f);
                        this.rightArm.zRot = Mth.lerp(a, this.rightArm.zRot, 0.3f);
                        this.rightForearm.xRot = Mth.lerp(a, this.rightForearm.xRot, -0.15f);
                        this.leftArm.xRot = Mth.lerp(a, this.leftArm.xRot, -2.75f);
                        this.leftArm.zRot = Mth.lerp(a, this.leftArm.zRot, -0.45f);
                        this.leftForearm.xRot = Mth.lerp(a, this.leftForearm.xRot, -0.1f);
                        this.head.xRot -= 0.45f * a;
                        this.body.xRot -= 0.12f * a;
                        this.cape.xRot += 0.15f * a + Mth.sin(t * 0.5f) * 0.06f * a;
                        flameSize += 0.5f * a;
                    }
                    case NecromancerEntity.POSE_CAST -> {
                        // die Knochenhand nach vorn gestoßen, der Stab zum Ziel geneigt, die linke Schulter voran
                        this.leftArm.xRot = Mth.lerp(a, this.leftArm.xRot, -1.55f);
                        this.leftArm.zRot = Mth.lerp(a, this.leftArm.zRot, 0.1f);
                        this.leftForearm.xRot = Mth.lerp(a, this.leftForearm.xRot, 0.0f);
                        this.rightArm.xRot = Mth.lerp(a, this.rightArm.xRot, -0.75f);
                        this.body.yRot -= 0.22f * a;
                        staffTilt -= 0.35f * a;
                        flameSize += 0.25f * a;
                    }
                    case NecromancerEntity.POSE_GRASP -> {
                        // vorgebeugt, die Klaue zum Boden gerichtet, als zöge er etwas herauf
                        this.body.xRot += 0.28f * a;
                        this.head.xRot += 0.15f * a;
                        this.leftArm.xRot = Mth.lerp(a, this.leftArm.xRot, -0.95f + Mth.sin(t * 0.6f) * 0.08f);
                        this.leftArm.zRot = Mth.lerp(a, this.leftArm.zRot, 0.05f);
                        this.leftForearm.xRot = Mth.lerp(a, this.leftForearm.xRot, -0.2f);
                        this.rightArm.xRot = Mth.lerp(a, this.rightArm.xRot, -0.35f);
                    }
                    case NecromancerEntity.POSE_BLINK -> {
                        // er hüllt sich in den Umhang: die Arme vor der Brust, der Kopf gesenkt, der Umhang bauscht sich
                        this.leftArm.xRot = Mth.lerp(a, this.leftArm.xRot, -1.1f);
                        this.leftArm.zRot = Mth.lerp(a, this.leftArm.zRot, 0.95f);
                        this.leftForearm.xRot = Mth.lerp(a, this.leftForearm.xRot, -0.6f);
                        this.rightArm.xRot = Mth.lerp(a, this.rightArm.xRot, -0.8f);
                        this.rightArm.zRot = Mth.lerp(a, this.rightArm.zRot, -0.3f);
                        this.body.xRot += 0.15f * a;
                        this.head.xRot += 0.35f * a;
                        this.cape.xRot += 0.55f * a;
                    }
                    case NecromancerEntity.POSE_HARVEST -> {
                        // er schwebt mit ausgebreiteten Armen, den Kopf im Nacken; der Umhang flattert
                        this.rightArm.zRot = Mth.lerp(a, this.rightArm.zRot, 1.25f);
                        this.leftArm.zRot = Mth.lerp(a, this.leftArm.zRot, -1.25f);
                        this.rightArm.xRot = Mth.lerp(a, this.rightArm.xRot, -0.3f);
                        this.leftArm.xRot = Mth.lerp(a, this.leftArm.xRot, -0.3f + Mth.sin(t * 0.4f) * 0.1f);
                        this.leftForearm.xRot = Mth.lerp(a, this.leftForearm.xRot, -0.1f);
                        this.head.xRot -= 0.4f * a;
                        this.cape.xRot += (0.3f + Mth.sin(t * 0.7f) * 0.12f) * a;
                        this.rightLeg.xRot += 0.15f * a;
                        this.leftLeg.xRot -= 0.05f * a;
                        flameSize += 0.4f * a;
                    }
                    default -> { }
                }
            }

            // der Hieb mit dem Stab: ausholen über die Schulter (bis 0,22 s), zuschlagen (bis 0,36 s), erholen
            float s = Anim.seconds(state.attack, t);
            if (s >= 0.0f && s < 0.8f) {
                float raise = s < 0.22f ? Mth.sin(s / 0.22f * Mth.HALF_PI) : s < 0.36f ? 1.0f - (s - 0.22f) / 0.14f : 0.0f;
                float hit = s < 0.22f ? 0.0f : s < 0.36f ? (s - 0.22f) / 0.14f : Math.max(0.0f, 1.0f - (s - 0.36f) / 0.44f);
                this.rightArm.xRot -= 1.5f * raise - 0.2f * hit;
                this.body.yRot -= 0.2f * raise - 0.25f * hit;
                staffTilt += 0.9f * raise - 1.3f * hit;
            }

            // den Stab hält er aufrecht (nur geneigt, wo eine Haltung es will)
            this.staff.xRot = -(this.rightArm.xRot + this.rightForearm.xRot) + staffTilt;
            this.staff.zRot = -this.rightArm.zRot;
            // das Feuer flackert
            float flick = flameSize * (1.0f + Mth.sin(t * 0.9f) * 0.08f + Mth.sin(t * 2.3f) * 0.05f);
            this.flame.xScale = flick * (1.0f + Mth.sin(t * 1.3f) * 0.06f);
            this.flame.zScale = this.flame.xScale;
            this.flame.yScale = flick * (1.0f + Mth.sin(t * 1.1f + 1.0f) * 0.14f);
        }
    }

    public NecromancerRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModModelLayers.NECROMANCER)), 0.6f);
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
    public void extractRenderState(NecromancerEntity entity, CreatureRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attack.copyFrom(entity.strikeAnimation);
        if (state instanceof State s) {
            s.pose = entity.shownPose();
            s.amount = entity.poseAmount(partialTicks);
            s.awake = entity.isAwake();
        }
    }

    /** In der Seelenernte schwebt er (ein wenig auf und ab). */
    @Override
    protected void setupRotations(CreatureRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(state, poseStack, bodyRot, scale);
        if (state instanceof State s && s.pose == NecromancerEntity.POSE_HARVEST && s.amount > 0.001f) {
            poseStack.translate(0.0f, (0.45f + Mth.sin(state.ageInTicks * 0.15f) * 0.06f) * s.amount, 0.0f);
        }
    }
}
