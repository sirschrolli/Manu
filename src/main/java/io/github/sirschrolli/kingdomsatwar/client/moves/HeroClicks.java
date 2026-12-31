package io.github.sirschrolli.kingdomsatwar.client.moves;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * Wem ein Schwung gilt (seit 2.0): Minecraft schwingt den Arm bei jedem Klick gleich. Beim eigenen Spieler ist klar, welche Taste es war und was im Fadenkreuz
 * steht; bei den anderen sagt es der Blick.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
final class HeroClicks {
    enum Kind {
        HIT, DIG, USE
    }

    private static boolean used;

    private HeroClicks() {}

    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isAttack()) {
            used = false;
        } else if (event.isUseItem()) {
            used = true;
        }
    }

    static Kind kind(LivingEntity entity, float partial) {
        Minecraft minecraft = Minecraft.getInstance();
        if (entity == minecraft.player) {
            if (used) {
                return Kind.USE;
            }
            HitResult hit = minecraft.hitResult;
            return hit != null && hit.getType() == HitResult.Type.BLOCK ? Kind.DIG : Kind.HIT;
        }
        HitResult hit = entity.pick(4.5, partial, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
            return Kind.HIT;
        }
        Vec3 eye = entity.getEyePosition(partial);
        Vec3 look = entity.getViewVector(partial);
        double far = hit.getLocation().distanceTo(eye);
        for (LivingEntity other : entity.level().getEntitiesOfClass(LivingEntity.class, entity.getBoundingBox().expandTowards(look.scale(4.0)).inflate(0.6), e -> e != entity)) {
            Vec3 to = other.getBoundingBox().getCenter().subtract(eye);
            double along = to.dot(look);
            if (along > 0.0 && along < far + 0.8 && to.subtract(look.scale(along)).length() < 0.5 + other.getBbWidth()) {
                return Kind.HIT;
            }
        }
        BlockState state = entity.level().getBlockState(block.getBlockPos());
        if (state.hasBlockEntity() || state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof FenceGateBlock
                || state.getBlock() instanceof ButtonBlock || state.getBlock() instanceof LeverBlock) {
            return Kind.USE;
        }
        return Kind.DIG;
    }
}
