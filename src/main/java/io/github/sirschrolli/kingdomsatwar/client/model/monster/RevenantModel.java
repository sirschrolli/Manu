package io.github.sirschrolli.kingdomsatwar.client.model.monster;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.combat.CombatPoses;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.RevenantRenderState;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombieJoints;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombiePose;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombiePoses;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.zombie.ZombieModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Wiedergänger, Mumie und Wasserleiche auf dem Menschen-Skelett, seit 2.0 mit Gelenken an Hüfte, Ellbogen, Knie und Knöchel ({@link ZombieJoints}) und
 * eigenen Bewegungen ({@link ZombiePoses}). Auch ihre Rüstung ist so ein Modell und biegt sich mit. Der Geisterkapitän trägt dasselbe Modell, bewegt
 * sich aber wie früher: Arme vorgestreckt wie beim Zombie von Minecraft, im Wasser mit gereckten Armen wie der Ertrunkene.
 */
public class RevenantModel extends ZombieModel<RevenantRenderState> {
    private final ZombieJoints joints;

    public RevenantModel(ModelPart root) {
        super(ZombieJoints.split(root, ZombieJoints.Build.GROWN));
        this.joints = new ZombieJoints(this.root(), ZombieJoints.Build.GROWN);
    }

    @Override
    public void setupAnim(RevenantRenderState state) {
        super.setupAnim(state);
        ZombiePose pose = ZombiePoses.of(state);
        if (pose != null) {
            this.joints.apply(pose);
        } else {
            CombatPoses.humanoid(this, state);
        }
    }

    @Override
    protected void setupSwimAnimation(RevenantRenderState state, float animationPos, float swimAmount) {
        if (!state.drowned) {
            super.setupSwimAnimation(state, animationPos, swimAmount);
            return;
        }
        this.rightArm.xRot = Mth.rotLerpRad(swimAmount, this.rightArm.xRot, -2.5132742f) + swimAmount * 0.35f * Mth.sin(0.1f * state.ageInTicks);
        this.leftArm.xRot = Mth.rotLerpRad(swimAmount, this.leftArm.xRot, -2.5132742f) - swimAmount * 0.35f * Mth.sin(0.1f * state.ageInTicks);
        this.rightArm.zRot = Mth.rotLerpRad(swimAmount, this.rightArm.zRot, -0.15f);
        this.leftArm.zRot = Mth.rotLerpRad(swimAmount, this.leftArm.zRot, 0.15f);
        this.leftLeg.xRot = this.leftLeg.xRot - swimAmount * 0.55f * Mth.sin(0.1f * state.ageInTicks);
        this.rightLeg.xRot = this.rightLeg.xRot + swimAmount * 0.55f * Mth.sin(0.1f * state.ageInTicks);
        this.head.xRot = 0.0f;
    }

    @Override
    public void translateToHand(RevenantRenderState state, HumanoidArm arm, PoseStack stack) {
        this.root.translateAndRotate(stack);
        this.joints.toHand(arm, stack);
    }
}
