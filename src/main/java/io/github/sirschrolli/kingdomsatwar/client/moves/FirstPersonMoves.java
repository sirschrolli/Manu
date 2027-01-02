package io.github.sirschrolli.kingdomsatwar.client.moves;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombieJoints;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Die eigenen Hände (seit 2.0): dieselben Hiebe wie von außen, mit der Hand (oder beiden) an der Waffe. Das Auge sitzt dafür etwas tiefer und ein Stück hinter
 * dem Leib – aus den echten Augen sähe man die eigenen Hände kaum. Essen, Bogen, Schild und alles, was keine Waffe ist, zeichnet weiter Minecraft.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class FirstPersonMoves {
    /** Von hier unten kommen die Arme ins Bild (die eigene Schulter ist nicht zu sehen); die zweite Hand an der Waffe steiler, damit die Mitte frei bleibt. */
    private static final Vector3f SHOULDER = new Vector3f(9.5f, 17.0f, 6.5f);
    private static final Vector3f SECOND = new Vector3f(1.5f, 21.0f, 5.0f);

    /** Ein Paar Arme in der Form der eigenen Haut, {@code middle}: So weit liegt ihre Mitte neben dem Drehpunkt. */
    private record Arms(ModelPart right, ModelPart left, float middle) {
        static Arms of(ModelPart root, ZombieJoints.Build build) {
            return new Arms(root.getChild("right_arm"), root.getChild("left_arm"), build.armX());
        }
    }

    private static @Nullable Arms wide;
    private static @Nullable Arms slim;
    private static final ItemStackRenderState ITEM = new ItemStackRenderState();

    private FirstPersonMoves() {}

    static void bake(EntityModelSet models) {
        wide = Arms.of(models.bakeLayer(ModelLayers.PLAYER), ZombieJoints.Build.GROWN);
        slim = Arms.of(models.bakeLayer(ModelLayers.PLAYER_SLIM), ZombieJoints.Build.SLIM);
    }

    @SubscribeEvent
    static void onHand(RenderHandEvent event) {
        AvatarRenderState avatar = event.getPlayerState().avatarRenderState;
        HeroPose pose = avatar == null || event.getHand() != InteractionHand.MAIN_HAND ? null : HeroMoves.of(avatar);
        if (pose == null || pose.own == null || pose.style.own == null || !pose.aligned && pose.style != HeroStyle.FIST) {
            return;
        }
        boolean right = avatar.mainArm == HumanoidArm.RIGHT;
        if ((right ? pose.ownRight : pose.ownLeft) > 0.0f || avatar.isUsingItem && avatar.useItemHand == InteractionHand.MAIN_HAND && !pose.holding) {
            return;
        }
        event.setCanceled(true);
        draw(event, avatar, pose.own, right);
    }

    private static void draw(RenderHandEvent event, AvatarRenderState avatar, HeroPose pose, boolean right) {
        Minecraft minecraft = Minecraft.getInstance();
        Arms arms = avatar.skin.model() == PlayerModelType.SLIM ? slim : wide;
        if (arms == null || minecraft.level == null) {
            return;
        }
        PoseStack stack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        int light = event.getPackedLight();
        float side = right ? 1.0f : -1.0f;
        pose.aim(0.0f, 0.0f);
        stack.pushPose();
        // sinkt beim Wechseln; wippt im Gehen; im Lauf kippt die Waffe zur Seite
        float step = pose.gait * Mth.TWO_PI;
        stack.translate(side * 0.012f * Mth.sin(step) * pose.going, -0.62f * event.getEquipProgress() - 0.014f * Math.abs(Mth.cos(step)) * pose.going, 0.0f);
        if (pose.sprint > 0.01f) {
            stack.translate(side * -0.04f * pose.sprint, -0.07f * pose.sprint, 0.02f * pose.sprint);
            stack.rotate(Axis.ZP.rotationDegrees(side * (10.0f + 2.5f * Mth.sin(step)) * pose.sprint));
            stack.rotate(Axis.XP.rotationDegrees(-8.0f * pose.sprint));
        }
        stack.scale(-1.0f, -1.0f, 1.0f);
        stack.translate(-side * OwnView.EYE_X / 16.0f, -OwnView.EYE_Y / 16.0f, -OwnView.EYE_Z / 16.0f);
        ItemStack held = event.getItemStack();
        HeldGrip grip = null;
        if (!held.isEmpty() && pose.aligned) {
            minecraft.getItemModelResolver().updateForTopItem(ITEM, held, right ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                    minecraft.level, minecraft.player, 0);
            grip = ITEM.isEmpty() ? null : HeldGrip.of(held, ITEM, right ? HumanoidArm.RIGHT : HumanoidArm.LEFT, pose.style);
        }
        int weapon = right ? HeroPose.WEAPON_R : HeroPose.WEAPON_L;
        int free = right ? HeroPose.WEAPON_L : HeroPose.WEAPON_R;
        Vector3f lean = OwnView.lean(pose.place[HeroPose.CHEST], pose.turn[HeroPose.CHEST]);
        Vector3f palm = new Vector3f(pose.place[weapon]).sub(lean);
        Vector3f other = new Vector3f(pose.place[free]).sub(lean);
        Quaternionf turn = new Quaternionf(pose.turn[weapon]);
        boolean fists = pose.style == HeroStyle.FIST;
        boolean two = pose.style.two || pose.holding && pose.style == HeroStyle.BLOWPIPE;
        float eye = side * OwnView.EYE_X;
        if (fists) {
            OwnView.keep(pose.limits, eye, palm);
            OwnView.keep(pose.limits, eye, other);
        } else if (pose.tame > 0.001f) {
            Vector3f hand = new Vector3f(palm);
            Vector3f second = new Vector3f(other);
            Quaternionf bound = new Quaternionf(turn);
            OwnView.tame(pose.limits, eye, grip == null ? 14.0f : grip.above(), hand, bound, two ? second : null);
            palm.lerp(hand, pose.tame);
            turn.slerp(bound, pose.tame);
            other.lerp(second, pose.tame);
        }
        if (!avatar.isInvisible) {
            boolean both = two && minecraft.getCameraEntity() instanceof LivingEntity viewer && viewer.getOffhandItem().isEmpty() || fists;
            arm(arms, right, SHOULDER, palm, fists ? null : turn, avatar, stack, collector, light);
            if (both) {
                // mitten im Ausholen läge der zweite Arm dicht vor dem Auge oder hinge von oben herein und verdeckte alles: Er taucht dann nach unten weg
                float ahead = OwnView.EYE_Z - other.z;
                float seen = fists ? 1.0f : Math.min(Mth.clamp((ahead - 8.5f) / 2.0f, 0.0f, 1.0f), Mth.clamp(((other.y - OwnView.EYE_Y) / Math.max(1.0f, ahead) + 0.02f) / 0.12f, 0.0f, 1.0f));
                if (seen > 0.0f) {
                    other.y += 9.0f * (1.0f - seen);
                    arm(arms, !right, fists ? SHOULDER : SECOND, other, fists ? null : turn, avatar, stack, collector, light);
                }
            }
        }
        if (grip != null) {
            stack.pushPose();
            stack.translate(palm.x / 16.0f, palm.y / 16.0f, palm.z / 16.0f);
            stack.rotate(turn);
            grip.apply(stack);
            ITEM.submit(stack, collector, light, OverlayTexture.NO_OVERLAY, 0);
            stack.popPose();
        }
        if (pose.ribbon != null) {
            RulerRenderer.trails(pose.blade(), pose.trail, stack, collector);
        }
        stack.popPose();
    }

    /** Ein Arm von unten her, die Faust um den Schaft: Er zeigt von der Schulter zur Hand, seine Vorderseite dorthin, wohin die Waffe zeigt ({@code hold}). */
    private static void arm(Arms arms, boolean right, Vector3f shoulder, Vector3f palm, @Nullable Quaternionf hold, AvatarRenderState avatar, PoseStack stack,
            SubmitNodeCollector collector, int light) {
        Vector3f along = new Vector3f(palm.x + (right ? shoulder.x : -shoulder.x), palm.y - shoulder.y, palm.z - shoulder.z).normalize();
        Vector3f up = new Vector3f(0.0f, -1.0f, 0.0f);
        if (hold != null) {
            hold.transform(up);
        }
        up.sub(new Vector3f(along).mul(up.dot(along)));
        // zeigt die Waffe in Richtung des Arms (ein Stich), bleibt die Hand, wie sie ist
        float clear = Mth.clamp((up.length() - 0.25f) / 0.35f, 0.0f, 1.0f);
        Vector3f plain = new Vector3f(0.0f, -1.0f, 0.0f);
        plain.sub(new Vector3f(along).mul(plain.dot(along))).normalize();
        if (clear < 1.0f) {
            up.mul(clear / Math.max(0.01f, up.length())).add(plain.mul(1.0f - clear));
        }
        Vector3f back = up.normalize().negate();
        Quaternionf turn = new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(along).cross(back), along, back));
        ModelPart arm = right ? arms.right : arms.left;
        arm.resetPose();
        arm.x = 0.0f;
        arm.y = 0.0f;
        arm.z = 0.0f;
        arm.getChild(right ? "right_sleeve" : "left_sleeve").visible = right ? avatar.showRightSleeve : avatar.showLeftSleeve;
        stack.pushPose();
        stack.translate(palm.x / 16.0f, palm.y / 16.0f, palm.z / 16.0f);
        stack.rotate(turn);
        stack.translate((right ? arms.middle : -arms.middle) / 16.0f, -9.0f / 16.0f, 0.0f);
        collector.submitModelPart(arm, stack, RenderTypes.entityTranslucent(avatar.skin.body().texturePath()), light, OverlayTexture.NO_OVERLAY, null);
        LivingEntity self = Minecraft.getInstance().player;
        if (self != null && self.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(
                io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks.CREATOR_CUIRASS.get())) {
            io.github.sirschrolli.kingdomsatwar.client.renderer.creator.CreatorArmourLayer.sleeve(stack, collector, light, right, arms == slim);
        }
        stack.popPose();
    }
}
