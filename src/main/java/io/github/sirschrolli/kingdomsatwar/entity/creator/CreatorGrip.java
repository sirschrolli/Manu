package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Wer in Schrollis Hand steckt (Griff und Sturz, seit 2.0), kommt nicht mit einem Tastendruck frei: Er muss sich losreißen. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class CreatorGrip {
    private CreatorGrip() {}

    @SubscribeEvent
    static void onDismount(EntityMountEvent event) {
        if (event.isDismounting() && !event.getLevel().isClientSide() && event.getEntityBeingMounted() instanceof SchrolliEntity boss && event.getEntityMounting() != null
                && event.getEntityMounting().isShiftKeyDown() && boss.holdsOn(event.getEntityMounting())) {
            event.setCanceled(true);
        }
    }

    /** Geht jemand aus dem Spiel, während er gepackt ist, lässt Schrolli los (Minecraft nähme ihn sonst mit dem Spieler aus der Welt). */
    @SubscribeEvent
    static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity().getVehicle() instanceof SchrolliEntity boss) {
            boss.loose((LivingEntity) event.getEntity());
        }
    }
}
