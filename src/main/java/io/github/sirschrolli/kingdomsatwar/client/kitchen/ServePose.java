package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.kitchen.Served;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;

import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import org.jspecify.annotations.Nullable;

/**
 * Wie die Figur Speisen trägt (2.0, eingetragen in {@code META-INF/enumextensions.json}): Teller, Schüsseln und Bretter auf der flachen Hand vor sich, Krüge und
 * Flaschen vor der Brust – immer waagrecht, auch im Gehen und beim Schleichen. Wer isst oder trinkt, führt die Hand zum Mund.
 *
 * <p>Die Winkel gehören zu den „display“-Angaben der Modelle: {@code tools/kueche/halten.py} rechnet mit denselben ({@code SERVIEREN}, {@code KRUG}).
 */
public final class ServePose {
    private ServePose() {}

    /** So weit ist der Arm nach vorn gehoben und zur Mitte gedreht (Grad). */
    static final float SERVE_LIFT = 74.0f;
    static final float SERVE_TURN = 14.0f;
    static final float CUP_LIFT = 52.0f;
    static final float CUP_TURN = 22.0f;

    public static final EnumProxy<HumanoidModel.ArmPose> SERVE = new EnumProxy<>(HumanoidModel.ArmPose.class, false, false,
            (IArmPoseTransformer) (model, state, arm) -> pose(model, state, arm, SERVE_LIFT, SERVE_TURN, 24.0f));
    public static final EnumProxy<HumanoidModel.ArmPose> CUP = new EnumProxy<>(HumanoidModel.ArmPose.class, false, false,
            (IArmPoseTransformer) (model, state, arm) -> pose(model, state, arm, CUP_LIFT, CUP_TURN, 50.0f));
    /** Etwas in der Faust, das man gerade isst (ein Apfel, ein Spieß). */
    public static final EnumProxy<HumanoidModel.ArmPose> EAT = new EnumProxy<>(HumanoidModel.ArmPose.class, false, false,
            (IArmPoseTransformer) (model, state, arm) -> pose(model, state, arm, 18.0f, 6.0f, 80.0f));

    /** Wie Dorfbewohner, Bürger und Soldaten tragen, was sie in der Hand halten ({@code null}: keine Speise, die man so trägt). */
    public static HumanoidModel.@Nullable ArmPose of(ItemStack held) {
        Served served = Served.of(held);
        return served == null ? null : served.hold().carried() ? SERVE.getValue() : served.hold().cup() ? CUP.getValue() : null;
    }

    private static void pose(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm, float lift, float turn, float toMouth) {
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        float side = arm == HumanoidArm.RIGHT ? -1.0f : 1.0f;
        float using = state.ticksUsingItem(arm);
        if (using > 0.0f) {
            // die Hand zum Mund, mit jedem Bissen ein kleiner Ruck
            float in = Mth.clamp(using / 5.0f, 0.0f, 1.0f);
            in = in * in * (3.0f - 2.0f * in);
            lift += in * (toMouth + 5.0f * Mth.sin(using * 1.3f));
            turn += in * (30.0f - turn);
        }
        part.xRot = -lift * Mth.DEG_TO_RAD;
        if (state.isCrouching) {
            part.xRot -= 0.4f;      // beim Schleichen neigt sich der Oberkörper und nimmt die Arme mit: ausgleichen
        }
        part.yRot = side * turn * Mth.DEG_TO_RAD;
        part.zRot = 0.0f;
    }
}
