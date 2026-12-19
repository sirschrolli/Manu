package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.camp.TentBlock;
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
 * Wer im Zelt schläft, liegt unter der Decke (seit 3.0.6): sein Körper wird nicht gezeichnet – das belegte Zelt zeigt statt
 * seiner die Decke über dem Schläfer. Ein liegender Mensch ist breiter als der Giebel niedrig über der Bettrolle; sonst ragten
 * Arme und Kopf durch die Leinwand. (Wie im Sarg, {@link io.github.sirschrolli.kingdomsatwar.client.vampire.CoffinSleeper}.)
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class TentSleeper {
    private TentSleeper() {}

    @SubscribeEvent
    static void onRender(RenderLivingEvent.Pre<?, ?, ?> event) {
        LivingEntityRenderState state = event.getRenderState();
        if (!state.hasPose(Pose.SLEEPING)) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getBlockState(BlockPos.containing(state.x, state.y + 0.05, state.z)).getBlock() instanceof TentBlock) {
            event.setCanceled(true);
        }
    }
}
