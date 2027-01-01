package io.github.sirschrolli.kingdomsatwar.client.moves;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombieJoints;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

/** Zeichnet die Waffe eines Spielers so in seine Faust, wie es seine Bewegung sagt (seit 2.0; aufgerufen von ItemInHandLayerMixin). */
public final class HeldItems {
    private HeldItems() {}

    /** Legt eine Waffe in eine Faust, in deren Rahmen (−y zur Spitze, −z zur Schneide) {@code pose} schon steht (die eigenen Soldaten). */
    public static void hold(ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack pose, SubmitNodeCollector collector, int light, int outline) {
        pose.pushPose();
        HeldGrip.of(stack, item, arm, HeroStyle.of(stack)).apply(pose);
        item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, outline);
        pose.popPose();
    }

    public static boolean submit(Object model, ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack pose,
            SubmitNodeCollector collector, int light) {
        if (item.isEmpty() || arm != state.mainArm || !(model instanceof HumanoidModel<?> human)) {
            return false;
        }
        ZombieJoints joints = ((JointedModel) human).kingdomsatwar$joints();
        HeroPose hero = joints == null ? null : HeroMoves.of(state);
        boolean right = arm == HumanoidArm.RIGHT;
        if (hero == null || !hero.aligned || (right ? hero.ownRight : hero.ownLeft) > 0.0f) {
            return false;
        }
        pose.pushPose();
        human.root().translateAndRotate(pose);
        joints.toPalm(arm, pose);
        pose.rotate(hero.local(right ? HeroPose.WEAPON_R : HeroPose.WEAPON_L, new Quaternionf()));
        HeldGrip.of(stack, item, arm, hero.style).apply(pose);
        item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        return true;
    }
}
