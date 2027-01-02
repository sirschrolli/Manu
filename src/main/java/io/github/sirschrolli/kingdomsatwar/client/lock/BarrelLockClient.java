package io.github.sirschrolli.kingdomsatwar.client.lock;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.BarrelPinResultPayload;
import io.github.sirschrolli.kingdomsatwar.network.OpenBarrelPinPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Das Fassschloss auf dem eigenen Bildschirm (seit 1.1): das PIN-Fenster und das Schloss am Fass. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class BarrelLockClient {
    private BarrelLockClient() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(OpenBarrelPinPayload.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(
                new BarrelPinScreen(payload.barrel(), payload.fresh())));
        event.register(BarrelPinResultPayload.TYPE, (payload, context) -> {
            if (Minecraft.getInstance().gui.screen() instanceof BarrelPinScreen screen) {
                screen.answer(payload);
            }
        });
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlockEntityTypes.BARREL, BarrelLockRenderer::new);
    }
}
