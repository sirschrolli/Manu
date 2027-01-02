package io.github.sirschrolli.kingdomsatwar.client.vampire;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.vampire.CoffinBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Pose;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * Wer im Sarg schläft, liegt unter dem geschlossenen Deckel (2.0): sein Körper wird nicht gezeichnet – von außen sieht man
 * nur den geschlossenen Sarg, und nichts ragt durch den Deckel.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class CoffinSleeper {
    private CoffinSleeper() {}

    @SubscribeEvent
    static void onRender(RenderLivingEvent.Pre<?, ?, ?> event) {
        LivingEntityRenderState state = event.getRenderState();
        if (!state.hasPose(Pose.SLEEPING)) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getBlockState(BlockPos.containing(state.x, state.y + 0.05, state.z)).getBlock() instanceof CoffinBlock) {
            event.setCanceled(true);
        }
    }
}
