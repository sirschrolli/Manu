package io.github.sirschrolli.kingdomsatwar.client.moves;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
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
        /** Ein Schlag (auch einer ins Leere, auch eine Kraft der Waffe). */
        HIT,
        /** Er baut einen Block ab. */
        DIG,
        /** Er greift nach etwas: Tür, Truhe, Hebel, Dorfbewohner … */
        USE,
        /** Er benutzt, was er hält, an einem Block: setzen, pflügen, entrinden. */
        WORK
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
            HitResult hit = minecraft.hitResult;
            if (!used) {
                return hit != null && hit.getType() == HitResult.Type.BLOCK ? Kind.DIG : Kind.HIT;
            }
            if (hit instanceof EntityHitResult at) {
                return at.getEntity() instanceof Enemy ? Kind.HIT : Kind.USE;
            }
            if (hit instanceof BlockHitResult at && hit.getType() == HitResult.Type.BLOCK) {
                return grips(entity.level().getBlockState(at.getBlockPos())) && !entity.isShiftKeyDown() ? Kind.USE : Kind.WORK;
            }
            return Kind.HIT;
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
        return grips(entity.level().getBlockState(block.getBlockPos())) ? Kind.USE : Kind.DIG;
    }

    /** Etwas, das man anfasst? */
    private static boolean grips(BlockState state) {
        return state.hasBlockEntity() || state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof FenceGateBlock
                || state.getBlock() instanceof ButtonBlock || state.getBlock() instanceof LeverBlock;
    }
}
