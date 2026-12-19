package io.github.sirschrolli.kingdomsatwar.client.renderer.miniboss;

import static io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim.DEG;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.CreatureRenderState;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.CyclopsEntity;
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
 * Polyphem, der Zyklop (3.5.1): das Modell aus {@code tools/entitygen/models/cyclops.py}, das eine Auge glüht bernsteingelb. Er stapft
 * schwer und wiegt sich dabei, die Keule hält er in der Rechten, das schwere Ende am Boden; hin und wieder blinzelt er. Im Schlaf sitzt er
 * am Boden, die Beine von sich gestreckt, die Linke auf dem Knie, die Keule neben sich, den Kopf auf der Brust, das Auge zu – beim
 * Erwachen stemmt er sich hoch. Eigene
 * Haltungen: den Brocken mit der Linken hoch über den Kopf stemmen und schleudern, die Keule weit über den Kopf heben und in den Boden
 * schmettern, nach einem greifen und ihn vor sein Auge halten, und in Rage mit erhobenen Armen stampfen. Geblendet presst er die Hand
 * aufs Auge, wirft den Kopf zurück, heult und schwingt die Keule blind um sich. Dazu der Hieb mit der Keule.
 */
public class CyclopsRenderer extends MobRenderer<CyclopsEntity, CreatureRenderState, CyclopsRenderer.Model> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/cyclops/cyclops.png");
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/cyclops/cyclops_glow.png"));

    public static class State extends CreatureRenderState {
        public byte pose;
        public float amount;
        public boolean awake;
        public float blind;
        public float lid;
        public float sit;
    }

    public static final class Model extends EntityModel<CreatureRenderState> {
        private final ModelPart hips;
        private final ModelPart body;
        private final ModelPart head;
        private final ModelPart jaw;
        private final ModelPart eyelid;
        private final ModelPart rightArm;
        private final ModelPart leftArm;
        private final ModelPart rightForearm;
        private final ModelPart leftForearm;
        private final ModelPart club;
        private final ModelPart rightLeg;
        private final ModelPart leftLeg;
        private final ModelPart rightShin;
        private final ModelPart leftShin;

        public Model(ModelPart root) {
            super(root);
            this.hips = root.getChild("hips");
            this.body = this.hips.getChild("body");
            this.head = this.body.getChild("head");
            this.jaw = this.head.getChild("jaw");
            this.eyelid = this.head.getChild("eyelid");
            this.rightArm = this.body.getChild("right_arm");
            this.leftArm = this.body.getChild("left_arm");
            this.rightForearm = this.rightArm.getChild("right_forearm");
            this.leftForearm = this.leftArm.getChild("left_forearm");
            this.club = this.rightForearm.getChild("club");
            this.rightLeg = root.getChild("right_leg");
            this.leftLeg = root.getChild("left_leg");
            this.rightShin = this.rightLeg.getChild("right_shin");
            this.leftShin = this.leftLeg.getChild("left_shin");
        }

        /** Den rechten Arm samt Keule in eine Haltung (Winkel in Bogenmaß) überblenden. */
        private void right(float a, float arm, float armZ, float fore, float club) {
            this.rightArm.xRot = Mth.lerp(a, this.rightArm.xRot, arm);
            this.rightArm.zRot = Mth.lerp(a, this.rightArm.zRot, armZ);
            this.rightForearm.xRot = Mth.lerp(a, this.rightForearm.xRot, fore);
            this.club.xRot = Mth.lerp(a, this.club.xRot, club);
            this.club.zRot = Mth.lerp(a, this.club.zRot, 0.0f);
        }

        /** Den linken Arm in eine Haltung überblenden. */
        private void left(float a, float arm, float armY, float armZ, float fore) {
            this.leftArm.xRot = Mth.lerp(a, this.leftArm.xRot, arm);
            this.leftArm.yRot = Mth.lerp(a, this.leftArm.yRot, armY);
            this.leftArm.zRot = Mth.lerp(a, this.leftArm.zRot, armZ);
            this.leftForearm.xRot = Mth.lerp(a, this.leftForearm.xRot, fore);
        }

        @Override
        public void setupAnim(CreatureRenderState state) {
            super.setupAnim(state);
            float t = state.ageInTicks;
            float pos = state.walkAnimationPos;
            float speed = Math.min(state.walkAnimationSpeed, 1.0f);
            float stride = pos * 0.45f;
            State st = state instanceof State s ? s : null;
            boolean awake = st == null || st.awake;
            float blind = st == null ? 0.0f : st.blind;

            // ein schwerer, wiegender Gang: die Beine weit, das Knie beugt sich beim Zurückschwingen, der Leib sackt bei jedem Schritt
            float swing = Mth.cos(stride) * 0.42f * speed;
            this.rightLeg.xRot += swing;
            this.leftLeg.xRot -= swing;
            this.rightShin.xRot += Math.max(0.0f, -Mth.sin(stride)) * 0.5f * speed;
            this.leftShin.xRot += Math.max(0.0f, Mth.sin(stride)) * 0.5f * speed;
            this.hips.y += Math.abs(Mth.cos(stride)) * 1.2f * speed;
            this.hips.zRot += Mth.cos(stride) * 0.05f * speed;
            this.body.zRot -= Mth.cos(stride) * 0.04f * speed;
            this.leftArm.xRot -= swing * 0.7f;
            this.rightArm.xRot += swing * 0.15f;
            this.club.xRot += Mth.sin(stride * 2.0f) * 0.03f * speed;

            // Atmen
            float breathe = Mth.sin(t * 0.05f);
            this.body.xRot += breathe * 0.02f;
            this.leftArm.zRot -= breathe * 0.02f;

            // er schaut sich um – nicht im Schlaf und nicht geblendet
            if (awake && blind < 0.5f) {
                this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * DEG * 0.8f;
                this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * DEG * 0.6f;
            }

            // das Lid (zu im Schlaf, geblendet, beim Blinzeln)
            float lid = st == null ? 0.0f : st.lid;
            this.eyelid.visible = lid > 0.02f;
            this.eyelid.yScale = Math.max(0.02f, lid);

            if (st != null && st.amount > 0.001f && blind < 0.99f) {
                float a = st.amount * (1.0f - blind);
                switch (st.pose) {
                    case CyclopsEntity.POSE_LIFT -> {
                        // der Brocken in der hoch erhobenen Linken, der Leib ein wenig zurückgelehnt
                        this.left(a, -3.0f, 0.0f, 0.1f, -0.08f);
                        this.body.xRot -= 0.16f * a;
                        this.head.xRot -= 0.1f * a;
                    }
                    case CyclopsEntity.POSE_THROW -> {
                        // der Wurf: die Linke saust nach vorn, der Leib dreht und beugt sich mit
                        this.left(a, -1.15f, 0.2f, 0.1f, -0.2f);
                        this.body.xRot += 0.25f * a;
                        this.body.yRot -= 0.22f * a;
                    }
                    case CyclopsEntity.POSE_SMASH -> {
                        // die Keule weit über den Kopf und hinter den Nacken, der Leib zurückgebogen, die Linke vorgestreckt
                        this.right(a, -2.95f, 0.35f, -1.05f, -0.2f);
                        this.left(a, -0.9f, 0.0f, -0.25f, -0.4f);
                        this.body.xRot -= 0.28f * a;
                        this.head.xRot -= 0.12f * a;
                        this.jaw.xRot += 0.25f * a;
                    }
                    case CyclopsEntity.POSE_GRAB -> {
                        // er greift mit der Linken nach vorn
                        this.left(a, -1.5f, 0.25f, 0.05f, -0.15f);
                        this.body.xRot += 0.18f * a;
                    }
                    case CyclopsEntity.POSE_HOLD -> {
                        // er hält seine Beute vor sein Auge und betrachtet sie
                        this.left(a, -1.66f, 0.38f, 0.0f, -0.12f);
                        this.head.xRot += 0.05f * a;
                        this.head.yRot += 0.08f * a;
                        this.jaw.xRot += (0.12f + Mth.sin(t * 0.3f) * 0.06f) * a;
                    }
                    case CyclopsEntity.POSE_STOMP -> {
                        // beide Arme hoch, brüllend – dann hämmert er auf den Boden
                        this.right(a, -2.6f, 0.3f, -0.4f, 0.0f);
                        this.left(a, -2.8f, 0.0f, -0.3f, -0.3f);
                        this.head.xRot -= 0.3f * a;
                        this.jaw.xRot += 0.4f * a;
                    }
                    default -> { }
                }
            }

            // der Schlag in den Boden (Keulenschlag, Stampfen): in 0,3 s herab, dann hält er gebückt inne
            float m = Anim.seconds(state.special, t);
            if (m >= 0.0f && m < 1.0f && st != null) {
                float down = m < 0.3f ? Mth.sin(m / 0.3f * Mth.HALF_PI) : m < 0.6f ? 1.0f : Math.max(0.0f, 1.0f - (m - 0.6f) / 0.4f);
                this.right(down, -0.55f, 0.12f, -0.1f, 0.15f);
                this.body.xRot += 0.5f * down;
                this.head.xRot -= 0.2f * down;
                if (st.pose == CyclopsEntity.POSE_STOMP) {
                    this.left(down, -0.7f, 0.0f, 0.1f, -0.2f);
                }
            }

            // der Hieb mit der Keule: ausholen (bis 0,25 s), zuschlagen (bis 0,38 s), erholen
            float s = Anim.seconds(state.attack, t);
            if (s >= 0.0f && s < 0.8f) {
                float raise = s < 0.25f ? Mth.sin(s / 0.25f * Mth.HALF_PI) : s < 0.38f ? 1.0f - (s - 0.25f) / 0.13f : 0.0f;
                float hit = s < 0.25f ? 0.0f : s < 0.38f ? (s - 0.25f) / 0.13f : Math.max(0.0f, 1.0f - (s - 0.38f) / 0.42f);
                this.right(raise, -2.7f, 0.25f, -0.5f, 0.0f);
                this.right(hit, -0.8f, 0.15f, -0.3f, -0.2f);
                this.body.yRot += 0.25f * raise - 0.35f * hit;
                this.body.xRot += 0.2f * hit;
            }

            // geblendet: die Linke auf dem Auge, der Kopf zurückgeworfen, heulend; er taumelt und schwingt die Keule blind
            if (blind > 0.001f) {
                this.left(blind, -1.92f, 0.52f, -0.31f, -1.01f);
                this.head.xRot -= 0.2f * blind;
                this.head.zRot += 0.14f * blind;
                this.jaw.xRot += 0.3f * blind;
                this.body.zRot += Mth.sin(t * 0.3f) * 0.08f * blind;
                this.body.xRot -= 0.06f * blind;
                if (Anim.seconds(state.attack, t) < 0.0f) {
                    this.right(blind, -1.0f + Mth.sin(t * 0.25f) * 0.6f, 0.5f + Mth.sin(t * 0.17f) * 0.3f, -0.6f, -0.3f);
                }
            }

            // im Schlaf: am Boden sitzend, die Beine von sich gestreckt, die Linke auf dem Knie, der Kopf auf der Brust
            float sit = st == null ? 0.0f : st.sit;
            if (sit > 0.001f) {
                this.hips.y += 17.0f * sit;
                this.rightLeg.y += 17.0f * sit;
                this.leftLeg.y += 17.0f * sit;
                this.rightLeg.xRot = Mth.lerp(sit, this.rightLeg.xRot, -1.47f);
                this.leftLeg.xRot = Mth.lerp(sit, this.leftLeg.xRot, -1.47f);
                this.rightLeg.yRot = Mth.lerp(sit, this.rightLeg.yRot, 0.14f);
                this.leftLeg.yRot = Mth.lerp(sit, this.leftLeg.yRot, -0.14f);
                this.rightShin.xRot = Mth.lerp(sit, this.rightShin.xRot, 0.17f);
                this.leftShin.xRot = Mth.lerp(sit, this.leftShin.xRot, 0.17f);
                this.hips.xRot -= 0.14f * sit;
                this.body.xRot -= 0.07f * sit;
                this.head.xRot += (0.52f + breathe * 0.04f) * sit;
                this.left(sit, -0.44f, 0.0f, -0.1f, -0.61f);
                this.right(sit, -0.2f, 0.3f, -0.2f, -1.35f);
            }
        }
    }

    public CyclopsRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModModelLayers.CYCLOPS)), 1.1f);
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
    public void extractRenderState(CyclopsEntity entity, CreatureRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attack.copyFrom(entity.swingAnimation);
        state.special.copyFrom(entity.smashAnimation);
        if (state instanceof State s) {
            s.pose = entity.shownPose();
            s.amount = entity.poseAmount(partialTicks);
            s.awake = entity.isAwake();
            s.blind = entity.blindAmount(partialTicks);
            s.lid = entity.lidAmount(partialTicks);
            s.sit = entity.sitAmount(partialTicks);
        }
    }
}
