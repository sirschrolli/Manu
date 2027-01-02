package io.github.sirschrolli.kingdomsatwar.siege;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** Das Pulverfass in der Hand (seit 2.0): Auf den Boden geklickt, steht es da ({@link PowderKegEntity}). */
public class PowderKegItem extends Item {
    public PowderKegItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        Vec3 at = context.getClickedFace() == Direction.UP ? context.getClickLocation() : Vec3.atBottomCenterOf(context.getClickedPos().relative(context.getClickedFace()));
        float yaw = context.getPlayer() == null ? 0.0f : context.getPlayer().getYRot();
        if (PowderKegEntity.place(level, at, yaw, context.getPlayer()) == null) {
            return InteractionResult.FAIL;
        }
        if (context.getPlayer() != null) {
            context.getItemInHand().consume(1, context.getPlayer());
        }
        return InteractionResult.SUCCESS_SERVER;
    }
}
