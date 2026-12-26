package io.github.sirschrolli.kingdomsatwar.knight;

import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Die Stechpuppe als Gegenstand: aufgestellt wie ein Rüstungsständer, den Schild zum Spieler (in Schritten von 45°). */
public class QuintainItem extends Item {
    public QuintainItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getClickedFace() == Direction.DOWN) {
            return InteractionResult.FAIL;
        }
        Level level = context.getLevel();
        BlockPos pos = new BlockPlaceContext(context).getClickedPos();
        Vec3 at = Vec3.atBottomCenterOf(pos);
        AABB box = Knights.QUINTAIN_ENTITY.get().getDimensions().makeBoundingBox(at.x, at.y, at.z);
        if (!level.noCollision(null, box) || !level.getEntities(null, box).isEmpty()) {
            return InteractionResult.FAIL;
        }
        ItemStack stack = context.getItemInHand();
        if (level instanceof ServerLevel server) {
            QuintainEntity quintain = Knights.QUINTAIN_ENTITY.get().create(server, EntitySpawnReason.SPAWN_ITEM_USE);
            if (quintain == null) {
                return InteractionResult.FAIL;
            }
            float yaw = Mth.floor((Mth.wrapDegrees(context.getRotation() - 180.0f) + 22.5f) / 45.0f) * 45.0f;
            quintain.snapTo(at.x, at.y, at.z, yaw, 0.0f);
            server.addFreshEntity(quintain);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ARMOR_STAND_PLACE, SoundSource.BLOCKS, 0.75f, 0.8f);
            quintain.gameEvent(GameEvent.ENTITY_PLACE, context.getPlayer());
        }
        stack.shrink(1);
        return InteractionResult.SUCCESS;
    }
}
