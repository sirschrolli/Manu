package io.github.sirschrolli.kingdomsatwar.event;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.EndBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.SeaWoods;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;

/**
 * Entrinden mit der Axt (seit 2.0) für die Hölzer der Mod: Enderholz, Glimmerholz, Schattenholz und die Meereshölzer – wie
 * bei Minecraft (Rechtsklick mit einer Axt auf Stamm oder Holz).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class ModLogStripping {
    private ModLogStripping() {}

    private static @Nullable Map<Block, Block> stripped;

    /** Stamm/Holz -> entrindet. */
    public static Map<Block, Block> stripped() {
        if (stripped == null) {
            Map<Block, Block> map = new HashMap<>();
            map.put(EndBlocks.ENDERWOOD_LOG.get(), EndBlocks.STRIPPED_ENDERWOOD_LOG.get());
            map.put(EndBlocks.ENDERWOOD_WOOD.get(), EndBlocks.STRIPPED_ENDERWOOD_WOOD.get());
            map.put(FaeBlocks.GLIMMERWOOD_LOG.get(), FaeBlocks.STRIPPED_GLIMMERWOOD_LOG.get());
            map.put(FaeBlocks.GLIMMERWOOD_WOOD.get(), FaeBlocks.STRIPPED_GLIMMERWOOD_WOOD.get());
            map.put(ShadowBlocks.SHADOW_LOG.get(), ShadowBlocks.STRIPPED_SHADOW_LOG.get());
            map.put(ShadowBlocks.SHADOW_WOOD.get(), ShadowBlocks.STRIPPED_SHADOW_WOOD.get());
            for (SeaWoods.SeaWood wood : SeaWoods.ALL) {
                map.put(wood.log.get(), wood.strippedLog.get());
                map.put(wood.wood.get(), wood.strippedWood.get());
            }
            stripped = map;
        }
        return stripped;
    }

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(ItemTags.AXES)) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        Block target = stripped().get(state.getBlock());
        if (target == null) {
            return;
        }
        Player player = event.getEntity();
        level.playSound(player, pos, SoundEvents.AXE_STRIP.value(), SoundSource.BLOCKS, 1.0f, 1.0f);
        if (!level.isClientSide()) {
            level.setBlock(pos, target.defaultBlockState().setValue(RotatedPillarBlock.AXIS, state.getValue(RotatedPillarBlock.AXIS)),
                    Block.UPDATE_ALL_IMMEDIATE);
            if (!player.getAbilities().instabuild) {
                stack.hurtAndBreak(1, player, event.getHand());
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
