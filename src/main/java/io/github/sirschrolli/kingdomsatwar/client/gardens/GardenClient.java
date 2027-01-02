package io.github.sirschrolli.kingdomsatwar.client.gardens;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.sea.WhaleSpray;
import io.github.sirschrolli.kingdomsatwar.gardens.ButterfliesEntity;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenPlan;
import io.github.sirschrolli.kingdomsatwar.network.HerbariumPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Die Hängenden Gärten auf dem Bildschirm (seit 2.0): das Herbarium und der Schaum unter den Wasserfällen. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class GardenClient {
    private GardenClient() {}

    @SubscribeEvent
    static void handlers(RegisterClientPayloadHandlersEvent event) {
        event.register(HerbariumPayload.TYPE, (payload, context) -> HerbariumScreen.open(payload));
    }

    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ButterfliesEntity flock) || !flock.level().isClientSide()) {
            return;
        }
        Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
        Vec3 along = flock.off(new Vec3(0.0, 0.0, -1.0));
        for (Vec3 fall : GardenPlan.falls()) {
            Vec3 at = flock.position().add(flock.off(fall));
            double far = eye.distanceToSqr(at);
            if (far < 44.0 * 44.0 && (far < 20.0 * 20.0 || flock.getRandom().nextInt(3) == 0)) {
                WhaleSpray.fall(flock.getRandom(), at.x, at.y, at.z, along.x, along.z, 1.0);
            }
        }
    }
}
