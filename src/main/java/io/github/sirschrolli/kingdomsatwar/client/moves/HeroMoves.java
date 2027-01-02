package io.github.sirschrolli.kingdomsatwar.client.moves;

import com.google.common.reflect.TypeToken;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombieJoints;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombiePose;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity;
import io.github.sirschrolli.kingdomsatwar.mixin.client.HumanoidArmorLayerAccess;
import io.github.sirschrolli.kingdomsatwar.mixin.client.LivingEntityRendererInvoker;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;

import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Neue Bewegungen für alle Spieler (seit 2.0): Ihre Modelle (und ihre Rüstungen) bekommen beim Laden Knie, Ellbogen, Taille und Knöchel, und bevor einer
 * gezeichnet wird, rechnet sein {@link HeroAnimator} die Haltung aus. Der Bildzustand trägt sie zu allem, was am Körper hängt: Rüstung, Umhang, Rucksack,
 * Waffen. Abschaltbar in den Einstellungen der Mod.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class HeroMoves {
    private static final ContextKey<HeroPose> POSE = new ContextKey<>(KingdomsAtWar.id("hero_pose"));
    private static final Map<LivingEntity, HeroAnimator> ANIMATORS = new WeakHashMap<>();
    /** Minecraft rückt Schleichende zwei Pixel in den Boden; hier gehen sie stattdessen in die Knie. */
    private static final float SNEAK = 2.0f / 0.9375f;

    /** Nur für Vorführungen: Die Uhr der Bewegungen läuft nach dieser Zahl (Ticks) statt nach der Welt (NaN: normal). */
    public static float devClock = Float.NaN;
    /** Nur für Vorführungen: So weit geht er gerade je Tick (null: was die Welt sagt). */
    public static net.minecraft.world.phys.@Nullable Vec3 devWay;

    private HeroMoves() {}

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<? extends LivingEntity, LivingEntityRenderState, ?>>() {}, HeroMoves::mark);
    }

    private static void mark(LivingEntity entity, LivingEntityRenderState state) {
        // (auch die Spiegelbilder: Sie sollen sich bewegen wie der, den sie spiegeln)
        if (!(entity instanceof Avatar || entity instanceof MirrorImageEntity) || !(state instanceof HumanoidRenderState human)) {
            return;
        }
        if (!ModClientConfig.HERO_MOVES.get() || entity.isSleeping() || state.isAutoSpinAttack || entity.isSpectator()) {
            state.setRenderData(POSE, null);
            return;
        }
        io.github.sirschrolli.kingdomsatwar.client.festival.RevelClient.stand(entity, human);
        Minecraft minecraft = Minecraft.getInstance();
        boolean viewed = entity == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson() && ModClientConfig.HERO_HANDS.get();
        state.setRenderData(POSE, ANIMATORS.computeIfAbsent(entity, HeroAnimator::new).update(entity, human, state.partialTick, viewed));
    }

    /** Die Haltung dieses Spielers, schon zu seinem Blick gedreht (null: keine – dann gilt die von Minecraft). */
    public static @Nullable HeroPose of(LivingEntityRenderState state) {
        HeroPose pose = state.getRenderData(POSE);
        if (pose != null) {
            pose.aim(state.yRot, state.xRot);
            // (erst hier: In der Halle der Freunde hebt die Figur das Schwert, nachdem ihr Bildzustand schon fertig ist)
            boolean human = state instanceof HumanoidRenderState && !pose.busy;
            pose.ownRight = human && HeroAnimator.kept((HumanoidRenderState) state, HumanoidArm.RIGHT) ? 1.0f : 0.0f;
            pose.ownLeft = human && HeroAnimator.kept((HumanoidRenderState) state, HumanoidArm.LEFT) ? 1.0f : 0.0f;
        }
        return pose;
    }

    // =====================================================================================
    // Gelenke
    // =====================================================================================

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void prepare(EntityRenderersEvent.AddLayers event) {
        HeldGrip.forget();
        FirstPersonMoves.bake(event.getEntityModels());
        for (PlayerModelType skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null) {
                joint(renderer, skin == PlayerModelType.SLIM ? ZombieJoints.Build.SLIM : ZombieJoints.Build.GROWN);
                renderer.addLayer(new HeroTrailLayer(renderer));
            }
        }
    }

    /** Teilt das Modell eines Zeichners und die seiner Rüstungen an den Gelenken. */
    public static void joint(LivingEntityRenderer<?, ?, ?> renderer, ZombieJoints.Build build) {
        if (!(renderer.getModel() instanceof HumanoidModel<?> model) || !joint(model, build)) {
            return;
        }
        for (RenderLayer<?, ?> layer : ((LivingEntityRendererInvoker) renderer).kingdomsatwar$layers()) {
            if (layer instanceof HumanoidArmorLayer<?, ?, ?> armor) {
                ArmorModelSet<? extends HumanoidModel<?>> set = ((HumanoidArmorLayerAccess) armor).kingdomsatwar$modelSet();
                for (HumanoidModel<?> piece : List.of(set.head(), set.chest(), set.legs(), set.feet())) {
                    joint(piece, build);
                }
            }
        }
    }

    public static boolean joint(HumanoidModel<?> model, ZombieJoints.Build build) {
        JointedModel jointed = (JointedModel) model;
        if (jointed.kingdomsatwar$joints() != null) {
            return true;
        }
        try {
            if (!ZombieJoints.jointed(model.root())) {
                ZombieJoints.splitInPlace(model.root(), build);
            }
            jointed.kingdomsatwar$setJoints(new ZombieJoints(model.root(), build));
            return true;
        } catch (RuntimeException error) {
            // (eine andere Mod hat das Modell umgebaut: dann bleibt es, wie es ist)
            KingdomsAtWar.LOGGER.warn("Das Spielermodell lässt sich nicht teilen, es bewegt sich ohne Knie und Ellbogen", error);
            return false;
        }
    }

    /** Nachdem Minecraft seine Haltung ausgerechnet hat: die eigene darüber. Gibt zurück, ob es eine gab. */
    public static boolean bend(HumanoidModel<?> model, @Nullable ZombieJoints joints, HumanoidRenderState state) {
        HeroPose pose = of(state);
        if (pose == null) {
            if (joints != null) {
                joints.straighten();
            }
            return false;
        }
        if (joints != null) {
            joints.bend(pose);
            joints.twins();
        } else {
            whole(model, pose);
        }
        if (state.isCrouching) {
            for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg}) {
                part.y -= SNEAK;
            }
        }
        return true;
    }

    private static final Quaternionf TURN = new Quaternionf();
    private static final Vector3f AT = new Vector3f();
    private static final Vector3f ANGLES = new Vector3f();

    /** Ein Modell ohne Gelenke (der Umhang, Rüstungen anderer Mods): ganze Glieder. */
    private static void whole(HumanoidModel<?> model, HeroPose pose) {
        Vector3f waist = pose.place[ZombiePose.CHEST];
        pose.turn[ZombiePose.CHEST].transform(AT.set(0.0f, ZombiePose.WAIST, 0.0f));
        PartPose rest = model.body.getInitialPose();
        put(model.body, pose.turn[ZombiePose.CHEST], rest.x() + waist.x - AT.x, rest.y() + waist.y - AT.y, rest.z() + waist.z - AT.z);
        Vector3f head = pose.place[ZombiePose.HEAD];
        rest = model.head.getInitialPose();
        put(model.head, pose.turn[ZombiePose.HEAD], rest.x() + head.x, rest.y() + head.y, rest.z() + head.z);
        limb(model.rightArm, pose, ZombiePose.ARM_R, -ZombiePose.SHOULDER_X, ZombiePose.SHOULDER_Y);
        limb(model.leftArm, pose, ZombiePose.ARM_L, ZombiePose.SHOULDER_X, ZombiePose.SHOULDER_Y);
        limb(model.rightLeg, pose, ZombiePose.THIGH_R, -ZombiePose.HIP_X, 12.0f);
        limb(model.leftLeg, pose, ZombiePose.THIGH_L, ZombiePose.HIP_X, 12.0f);
    }

    private static void limb(ModelPart part, HeroPose pose, int bone, float x, float y) {
        PartPose rest = part.getInitialPose();
        Vector3f p = pose.place[bone];
        put(part, TURN.set(pose.turn[bone]).slerp(pose.turn[bone + 1], 0.5f), rest.x() + p.x - x, rest.y() + p.y - y, rest.z() + p.z);
    }

    private static void put(ModelPart part, Quaternionf turn, float x, float y, float z) {
        part.x = x;
        part.y = y;
        part.z = z;
        turn.getEulerAnglesZYX(ANGLES);
        part.xRot = ANGLES.x;
        part.yRot = ANGLES.y;
        part.zRot = ANGLES.z;
    }

    // =====================================================================================
    // Was an Händen und Rücken hängt
    // =====================================================================================

    /**
     * Statt der Hand von Minecraft: Lage des Unterarms, oder – wenn die Bewegung es sagt (Bogen, Armbrust, Angel) – dessen, was er hält. Danach liegt der Ursprung
     * wie bei einem ganzen Arm in der Schulter.
     */
    public static boolean toHand(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm, PoseStack stack) {
        ZombieJoints joints = ((JointedModel) model).kingdomsatwar$joints();
        HeroPose pose = joints == null ? null : of(state);
        if (pose == null) {
            return false;
        }
        boolean right = arm == HumanoidArm.RIGHT;
        model.root().translateAndRotate(stack);
        joints.toPalm(arm, stack);
        if ((right ? pose.ownRight : pose.ownLeft) <= 0.0f && !pose.aligned) {
            stack.rotate(pose.local(right ? HeroPose.WEAPON_R : HeroPose.WEAPON_L, new Quaternionf()));
            stack.rotate(new Quaternionf().rotationX(-(float) Math.PI / 2.0f));
        }
        // Minecraft rechnet vom Drehpunkt der Schulter aus, der Arm liegt daneben (bei schmalen Armen weniger, dafür rückt es dort um einen halben Punkt)
        stack.translate((right ? 1.0f : -1.0f) / 16.0f, -joints.reach() / 16.0f, 0.0f);
        return true;
    }

    /** Alles, was Minecraft auf den Rücken legt, ohne den Leib zu fragen (Elytren, Papageien): Lage der Brust. */
    public static boolean toChest(HumanoidModel<?> model, HumanoidRenderState state, PoseStack stack) {
        if (of(state) == null) {
            return false;
        }
        model.root().translateAndRotate(stack);
        model.body.translateAndRotate(stack);
        return true;
    }

    /** Nur für Vorführungen: andere Bewegungen (eine Datei mit demselben Gerüst). */
    public static void devMoves(String file) {
        HeroAnimator.MOTION = io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerMotion.at(file);
        ANIMATORS.clear();
    }

    /** Ein Spieler von jetzt auf gleich (für Vorführungen): seine Bewegung beginnt neu. */
    public static void restart(LivingEntity entity) {
        ANIMATORS.remove(entity);
    }

    /** Eine kurze Bewegung, die kein Hieb ist (Parade, Schuss): siehe {@code arms.Gestures}. */
    public static void gesture(LivingEntity entity, String clip) {
        HeroAnimator animator = ANIMATORS.get(entity);
        if (animator != null) {
            animator.gesture(clip);
        }
    }

    /** Was ein Spieler gerade tut (für Vorführungen). */
    public static String debug(LivingEntity entity) {
        HeroAnimator animator = ANIMATORS.get(entity);
        return animator == null ? "-" : animator.debug();
    }

    static @Nullable HeroAnimator animator(LivingEntity entity) {
        return ANIMATORS.get(entity);
    }
}
