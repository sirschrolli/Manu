package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** Eine Rüstung, die sich mit den Gelenken ihres Trägers biegt (seit 2.0). */
public class JointedArmorModel<S extends HumanoidRenderState> extends HumanoidModel<S> {
    private final ZombieJoints joints;

    public JointedArmorModel(ModelPart root, ZombieJoints.Build build) {
        super(ZombieJoints.split(root, build));
        this.joints = new ZombieJoints(this.root(), build);
    }

    public static <S extends HumanoidRenderState> JointedArmorModel<S> grown(ModelPart root) {
        return new JointedArmorModel<>(root, ZombieJoints.Build.GROWN);
    }

    @Override
    public void setupAnim(S state) {
        super.setupAnim(state);
        ZombiePose pose = ZombiePoses.of(state);
        if (pose != null) {
            this.joints.apply(pose);
        }
    }
}
