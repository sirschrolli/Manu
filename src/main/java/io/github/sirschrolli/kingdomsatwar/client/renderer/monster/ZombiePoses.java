package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import com.google.common.reflect.TypeToken;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Gibt jedem Zombie im Bild seine Haltung mit (seit 2.0): Bevor er gezeichnet wird, rechnet sein {@link ZombieAnimator} sie aus. Modell, Rüstung und
 * Stümpfe lesen sie dann aus dem Bildzustand.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class ZombiePoses {
    private static final ContextKey<ZombiePose> POSE = new ContextKey<>(KingdomsAtWar.id("zombie_pose"));
    private static final Map<Zombie, ZombieAnimator> ANIMATORS = new WeakHashMap<>();

    private ZombiePoses() {}

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<? extends LivingEntity, LivingEntityRenderState, ?>>() {}, ZombiePoses::mark);
    }

    private static void mark(LivingEntity entity, LivingEntityRenderState state) {
        if (!(entity instanceof Zombie zombie) || !(entity instanceof Shambler)) {
            return;
        }
        ZombiePose pose = ANIMATORS.computeIfAbsent(zombie, ZombieAnimator::new).update(zombie, state, state.partialTick);
        pose.ownRight = state instanceof HumanoidRenderState humanoid && humanoid.rightArmPose == HumanoidModel.ArmPose.SPEAR ? 1.0f : 0.0f;
        state.setRenderData(POSE, pose);
        if (entity.deathTime > 0) {
            // er fällt anderthalb Sekunden lang: rot nur vom letzten Treffer
            state.hasRedOverlay = entity.hurtTime > 0;
        }
    }

    /** Die Haltung dieses Zombies (null: keiner von ihnen). */
    public static @Nullable ZombiePose of(LivingEntityRenderState state) {
        return state.getRenderData(POSE);
    }
}
