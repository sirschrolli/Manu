package io.github.sirschrolli.kingdomsatwar.client.model.nether;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombieJoints;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombiePose;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombiePoses;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.piglin.AdultZombifiedPiglinModel;
import net.minecraft.client.model.monster.piglin.BabyZombifiedPiglinModel;
import net.minecraft.client.renderer.entity.state.ZombifiedPiglinRenderState;
import net.minecraft.world.entity.HumanoidArm;

/** Moderborstlinge mit den Gelenken und Bewegungen der Zombies (seit 2.0); die Ohren wackeln weiter wie bei Minecraft. */
public final class RottenBristlingModel {
    private RottenBristlingModel() {}

    private static void pose(ZombieJoints joints, ZombifiedPiglinRenderState state) {
        ZombiePose pose = ZombiePoses.of(state);
        if (pose != null) {
            joints.apply(pose);
        }
    }

    public static class Grown extends AdultZombifiedPiglinModel {
        private final ZombieJoints joints;

        public Grown(ModelPart root) {
            super(ZombieJoints.split(root, ZombieJoints.Build.GROWN));
            this.joints = new ZombieJoints(this.root(), ZombieJoints.Build.GROWN);
        }

        @Override
        public void setupAnim(ZombifiedPiglinRenderState state) {
            super.setupAnim(state);
            pose(this.joints, state);
        }

        @Override
        public void translateToHand(ZombifiedPiglinRenderState state, HumanoidArm arm, PoseStack stack) {
            this.root.translateAndRotate(stack);
            this.joints.toHand(arm, stack);
        }
    }

    public static class Child extends BabyZombifiedPiglinModel {
        private final ZombieJoints joints;

        public Child(ModelPart root) {
            super(ZombieJoints.split(root, ZombieJoints.Build.BRISTLING_CHILD));
            this.joints = new ZombieJoints(this.root(), ZombieJoints.Build.BRISTLING_CHILD);
        }

        @Override
        public void setupAnim(ZombifiedPiglinRenderState state) {
            super.setupAnim(state);
            pose(this.joints, state);
        }

        @Override
        public void translateToHand(ZombifiedPiglinRenderState state, HumanoidArm arm, PoseStack stack) {
            this.root.translateAndRotate(stack);
            this.joints.toHand(arm, stack);
        }
    }
}
