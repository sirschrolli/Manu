package io.github.sirschrolli.kingdomsatwar.client.model.monster;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderState;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombieJoints;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombiePose;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombiePoses;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Untote Dorfbewohner: das Modell der lebenden Dorfbewohner mit ihrer Berufstracht, seit 2.0 mit denselben Gelenken und Bewegungen wie die anderen
 * Zombies.
 */
public class UndeadCitizenModel extends CitizenModel {
    private final ZombieJoints joints;

    public UndeadCitizenModel(ModelPart root) {
        super(ZombieJoints.split(root, ZombieJoints.Build.GROWN));
        this.joints = new ZombieJoints(this.root(), ZombieJoints.Build.GROWN);
    }

    @Override
    public void setupAnim(CitizenRenderState state) {
        super.setupAnim(state);
        ZombiePose pose = ZombiePoses.of(state);
        if (pose != null) {
            this.joints.apply(pose);
        }
    }

    @Override
    public void translateToHand(CitizenRenderState state, HumanoidArm arm, PoseStack stack) {
        this.root.translateAndRotate(stack);
        this.joints.toHand(arm, stack);
    }
}
