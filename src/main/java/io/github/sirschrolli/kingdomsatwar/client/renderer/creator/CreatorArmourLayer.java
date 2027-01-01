package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Die Rüstung Schrollis am Leib eines Spielers (seit 2.0), geformt wie seine eigene (tools/entitygen/rulers/schoepfer_beute.py): Flügelreif, Muskelpanzer mit zwei
 * Umhangbahnen, Kriegsrock, Stiefel mit Schwingen an den Fersen. Jedes Stück sitzt an dem Glied, zu dem es gehört – auch an Unterarm, Schienbein und Fuß, wenn das
 * Modell Gelenke hat. Was hängt, bewegt sich selbst: Die Streifen des Rocks weichen den Beinen aus, der Umhang folgt dem Lauf, die Schwingen zittern. Wer alle vier
 * Teile trägt, hinter dessen Kopf steht der Strahlenkranz.
 */
public class CreatorArmourLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
    private static final int BRIGHT = 0xF000F0;
    private static final RenderType SOLID = RenderTypes.entityCutoutCull(KingdomsAtWar.id("textures/entity/creator/ruestung.png"));
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/creator/ruestung_glow.png"));
    private static final RenderType HALO = RenderTypes.entityCutoutCull(KingdomsAtWar.id("textures/entity/creator/schrolli_1.png"));
    private static final RenderType HALO_GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/creator/schrolli_1_glow.png"));
    private static final int STRIPS = 8;

    private final CreatorMesh mesh = new CreatorMesh();
    private final float slim;

    public CreatorArmourLayer(RenderLayerParent<S, M> parent, boolean slim) {
        super(parent);
        this.slim = slim ? 0.5f : 0.0f;
    }

    /** Die Lage der Glieder des Trägers, auf die Knochen der Rüstung übertragen. */
    private static final class Fitted extends CreatorStance {
        private final Matrix3f rest = new Matrix3f();

        private Fitted(CreatorShape shape) {
            super(shape);
        }

        /** Hängt den obersten Knochen {@code b} genau an ein Glied. */
        private void hang(int b, Matrix4f limb) {
            this.place[b].set(limb.m30(), limb.m31(), limb.m32()).mul(16.0f);
            limb.get3x3(this.rest);
            this.shapes[b].set(this.rest);
            this.turns[b].set(this.rest).normal();
        }
    }

    @Override
    public void submit(PoseStack poses, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        boolean head = state.headEquipment.is(CreatorBlocks.CREATOR_DIADEM.get());
        boolean chest = state.chestEquipment.is(CreatorBlocks.CREATOR_CUIRASS.get());
        boolean legs = state.legsEquipment.is(CreatorBlocks.CREATOR_KILT.get());
        boolean feet = state.feetEquipment.is(CreatorBlocks.CREATOR_GREAVES.get());
        if (!head && !chest && !legs && !feet || state.isBaby || state.isInvisible) {
            return;
        }
        M model = this.getParentModel();
        // wo die Glieder gerade sind (Blöcke, vom Ursprung des Modells aus)
        Matrix4f root = at(new Matrix4f(), model.root());
        Matrix4f body = at(new Matrix4f(root), model.body);
        Matrix4f pelvis = below(body, model.body, "pelvis", 0.0f, 9.0f);
        Matrix4f skull = at(new Matrix4f(root), model.head);
        Matrix4f[] arm = {at(new Matrix4f(root), model.rightArm), at(new Matrix4f(root), model.leftArm)};
        Matrix4f[] fore = {below(arm[0], model.rightArm, "forearm", -1.0f + this.slim, 4.0f), below(arm[1], model.leftArm, "forearm", 1.0f - this.slim, 4.0f)};
        Matrix4f[] leg = {at(new Matrix4f(root), model.rightLeg), at(new Matrix4f(root), model.leftLeg)};
        Matrix4f[] shin = {below(leg[0], model.rightLeg, "shin", 0.0f, 5.0f), below(leg[1], model.leftLeg, "shin", 0.0f, 5.0f)};
        Matrix4f[] foot = {ankle(shin[0], model.rightLeg), ankle(shin[1], model.leftLeg)};
        // wohin die Schenkel zeigen, vom Becken aus gesehen: nach vorn (Grad, positiv) und nach außen
        float[] ahead = new float[2];
        float[] wide = new float[2];
        Matrix3f hips = pelvis.get3x3(new Matrix3f()).transpose();
        for (int i = 0; i < 2; i++) {
            Vector3f d = hips.transform(leg[i].transformDirection(new Vector3f(0.0f, 1.0f, 0.0f))).normalize();
            ahead[i] = (float) Math.atan2(-d.z, Math.max(0.05f, d.y));
            wide[i] = (float) Math.atan2((i == 0 ? -1.0f : 1.0f) * d.x, Math.max(0.05f, Mth.sqrt(d.y * d.y + d.z * d.z)));
        }
        float t = state.ageInTicks;
        float pace = Math.min(1.0f, state.walkAnimationSpeed);
        float step = Mth.cos(state.walkAnimationPos * 0.6662f) * pace;
        float lean = 0.0f;
        float flap = 0.0f;
        float sway = 0.0f;
        if (state instanceof AvatarRenderState avatar) {
            lean = avatar.capeLean;
            flap = avatar.capeFlap;
            sway = avatar.capeLean2;
        }
        float trail = Mth.clamp(4.0f + lean * 0.42f + flap * 0.8f, 2.0f, 74.0f);
        float drift = sway * 0.35f;
        CreatorShape shape = CreatorShape.of("ruestung");
        Fitted now = new Fitted(shape);
        Quaternionf turn = new Quaternionf();
        for (int b = 0; b < shape.bones.length; b++) {
            CreatorShape.Bone bone = shape.bones[b];
            String name = bone.name();
            int p = bone.parent();
            if (p < 0) {
                int s = name.endsWith("_l") ? 1 : 0;
                switch (name.substring(0, 3)) {
                    case "kop" -> this.limb(now, b, head, skull);
                    case "bru" -> this.limb(now, b, chest, body);
                    case "arm" -> this.limb(now, b, chest, arm[s]);
                    case "unt" -> this.limb(now, b, chest, fore[s]);
                    case "bec" -> this.limb(now, b, legs, pelvis);
                    case "sch" -> this.limb(now, b, feet, shin[s]);
                    case "fus" -> this.limb(now, b, feet, foot[s]);
                    default -> now.shown[b] = false;
                }
                continue;
            }
            now.shown[b] = now.shown[p];
            if (!now.shown[b]) {
                continue;
            }
            turn.set(bone.qx(), bone.qy(), bone.qz(), bone.qw());
            move(name, turn, t, pace, step, trail, drift, ahead, wide);
            Vector3f at = now.place[b].set(bone.x(), bone.y(), bone.z());
            now.shape(p).transform(at).add(now.place[p]);
            now.local.set(turn);
            now.turn(p).mul(now.local, now.turn(b));
            now.shape(p).mul(now.local, now.shape(b));
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f);
        collector.submitCustomGeometry(poses, SOLID, (pose, buffer) -> this.mesh.draw(now, false, pose, buffer, light, overlay, -1));
        float shine = 0.90f + 0.10f * Mth.sin(t * 0.09f);
        collector.order(1).submitCustomGeometry(poses, GLOW, (pose, buffer) -> this.mesh.draw(now, true, pose, buffer, BRIGHT, OverlayTexture.NO_OVERLAY,
                ARGB.color(Math.round(255.0f * shine), 0xFFFFFF)));
        if (head && chest && legs && feet) {
            this.halo(poses, collector, skull, t, light);
        }
    }

    private static final CreatorMesh OWN = new CreatorMesh();

    /** Ärmel und Schiene am eigenen Arm, aus der eigenen Sicht ({@code poses} beginnt an der Schulter, wie beim Arm selbst). */
    public static void sleeve(PoseStack poses, SubmitNodeCollector collector, int light, boolean right, boolean slim) {
        CreatorShape shape = CreatorShape.of("ruestung");
        Fitted now = new Fitted(shape);
        String side = right ? "_r" : "_l";
        Matrix4f lower = new Matrix4f().translate((right ? -1.0f : 1.0f) * (slim ? 0.5f : 1.0f) / 16.0f, 4.0f / 16.0f, 0.0f);
        for (int b = 0; b < shape.bones.length; b++) {
            String name = shape.bones[b].name();
            now.shown[b] = name.equals("arm" + side) || name.equals("unterarm" + side);
            if (now.shown[b]) {
                now.hang(b, name.startsWith("arm") ? new Matrix4f() : lower);
            }
        }
        collector.submitCustomGeometry(poses, SOLID, (pose, buffer) -> OWN.draw(now, false, pose, buffer, light, OverlayTexture.NO_OVERLAY, -1));
        collector.order(1).submitCustomGeometry(poses, GLOW, (pose, buffer) -> OWN.draw(now, true, pose, buffer, BRIGHT, OverlayTexture.NO_OVERLAY, -1));
    }

    private void limb(Fitted now, int b, boolean shown, Matrix4f at) {
        now.shown[b] = shown;
        if (shown) {
            now.hang(b, at);
        }
    }

    private static Matrix4f at(Matrix4f base, ModelPart part) {
        PoseStack stack = new PoseStack();
        part.translateAndRotate(stack);
        return base.mul(stack.last().pose());
    }

    /** Das untere Stück eines Glieds; hat das Modell dort kein Gelenk, sitzt es einfach so viel tiefer. */
    private static Matrix4f below(Matrix4f limb, ModelPart part, String name, float x, float y) {
        Matrix4f m = new Matrix4f(limb);
        return part.hasChild(name) ? at(m, part.getChild(name)) : m.translate(x / 16.0f, y / 16.0f, 0.0f);
    }

    private static Matrix4f ankle(Matrix4f shin, ModelPart leg) {
        return leg.hasChild("shin") ? below(shin, leg.getChild("shin"), "foot", 0.0f, 5.0f) : new Matrix4f(shin).translate(0.0f, 5.0f / 16.0f, 0.0f);
    }

    /** Was sich an der Rüstung von selbst bewegt ({@code turn}: die Ruhedrehung, hier weitergedreht). */
    private static void move(String name, Quaternionf turn, float t, float pace, float step, float trail, float drift, float[] ahead, float[] wide) {
        float side = name.contains("_l") ? 1.0f : -1.0f;
        if (name.startsWith("streifen_")) {
            char row = name.charAt(9);
            int i = name.charAt(10) - '0';
            float stir = (Mth.sin(t * 0.10f + i * 0.8f + row) * (0.6f + 2.2f * pace) + step * 2.0f * (i % 2 == 0 ? 1.0f : 0.6f)) * Mth.DEG_TO_RAD;
            if (row == 'v' || row == 'h') {
                float u = (i + 0.5f) / STRIPS;
                float w = u * u * (3.0f - 2.0f * u);
                float lift = Mth.lerp(w, ahead[0], ahead[1]);
                float push = row == 'v' ? -Math.max(0.0f, lift) * 0.94f - Math.abs(stir) : Math.max(0.0f, -lift) * 0.94f + Math.abs(stir);
                // (das Blatt dreht sich zuerst um den Gürtel, dann um sich selbst)
                turn.premul(new Quaternionf().rotationX(push));
                float out = Mth.lerp(w, -Math.max(0.0f, wide[0]), Math.max(0.0f, wide[1])) * 0.8f;
                turn.premul(new Quaternionf().rotationZ(-out));
            } else {
                int s = row == 'l' ? 1 : 0;
                float sign = s == 1 ? 1.0f : -1.0f;
                turn.premul(new Quaternionf().rotationX(-ahead[s] * 0.85f));
                turn.premul(new Quaternionf().rotationZ(-sign * (Math.max(0.0f, wide[s]) * 0.9f + Math.abs(stir))));
            }
        } else if (name.startsWith("schurz")) {
            float lift = Math.max(0.0f, Math.max(Math.max(ahead[0], ahead[1]) * 0.72f, (ahead[0] + ahead[1]) * 0.5f));
            float stir = Mth.sin(t * 0.09f + (name.endsWith("2") ? 1.1f : 0.0f)) * (1.0f + 3.0f * pace) * Mth.DEG_TO_RAD;
            turn.premul(new Quaternionf().rotationX(name.endsWith("1") ? -lift * 0.96f - Math.abs(stir) : lift * 0.22f + stir));
        } else if (name.startsWith("umhang_")) {
            int i = name.charAt(8) - '1';
            float wave = Mth.sin(t * 0.13f - i * 0.95f + side * 0.5f) * (1.2f + 4.0f * pace);
            float bend = i == 0 ? trail * 0.72f : trail * 0.09f + wave;
            turn.premul(new Quaternionf().rotationX(bend * Mth.DEG_TO_RAD)).rotateZ((i == 0 ? -drift : -drift * 0.2f) * Mth.DEG_TO_RAD);
        } else if (name.startsWith("fluegel_")) {
            float beat = Mth.sin(t * 0.08f) * 2.5f + Math.abs(step) * 5.0f + pace * 5.0f;
            turn.rotateZ(side * beat * Mth.DEG_TO_RAD).rotateX(-pace * 7.0f * Mth.DEG_TO_RAD);
        } else if (name.startsWith("fersen_")) {
            float beat = Mth.sin(t * 0.21f + side) * (2.0f + 9.0f * pace);
            turn.rotateZ(side * (4.0f + beat) * Mth.DEG_TO_RAD);
        }
    }

    // ------------------------------------------------------------------ der Strahlenkranz

    private static final float HALO_SCALE = 0.56f;

    /** Derselbe Kranz, den Schrolli trägt, in klein hinter dem Kopf. */
    private void halo(PoseStack poses, SubmitNodeCollector collector, Matrix4f skull, float t, int light) {
        CreatorShape shape = CreatorShape.of("schrolli");
        CreatorStance stance = new CreatorStance(shape);
        int halo = shape.bone("halo");
        for (int b = 0; b < shape.bones.length; b++) {
            stance.shown[b] = b == halo || shape.bones[b].parent() == halo;
            if (!stance.shown[b]) {
                continue;
            }
            CreatorShape.Bone bone = shape.bones[b];
            float spin = b == halo ? 0.0f : bone.name().equals("halo_in") ? -0.012f * t : 0.008f * t;
            Quaternionf turn = new Quaternionf().rotationZ(spin);
            stance.place[b].set(0.0f, 0.0f, 0.0f);
            stance.shape(b).set(turn);
            stance.turn(b).set(turn);
        }
        poses.pushPose();
        poses.mulPose(skull);
        poses.translate(0.0f, (-5.2f + Mth.sin(t * 0.07f) * 0.3f) / 16.0f, 7.4f / 16.0f);
        poses.rotate(new Quaternionf().rotationX(-0.10f));
        poses.scale(HALO_SCALE, HALO_SCALE, HALO_SCALE);
        collector.submitCustomGeometry(poses, HALO, (pose, buffer) -> this.mesh.draw(stance, false, pose, buffer, light, OverlayTexture.NO_OVERLAY, -1));
        float shine = 0.85f + 0.15f * Mth.sin(t * 0.12f);
        collector.order(1).submitCustomGeometry(poses, HALO_GLOW, (pose, buffer) -> this.mesh.draw(stance, true, pose, buffer, BRIGHT, OverlayTexture.NO_OVERLAY,
                ARGB.color(Math.round(255.0f * shine), 0xFFFFFF)));
        poses.popPose();
    }
}
