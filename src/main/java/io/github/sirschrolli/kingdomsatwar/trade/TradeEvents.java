package io.github.sirschrolli.kingdomsatwar.trade;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Die Karawane ist ein Bild der Fahrt (seit 2.3.1): Ihr Führer und seine Packlamas lassen sich nicht anfassen – kein Aufsitzen,
 * keine Kisten öffnen, keine Stricke abnehmen. Lamas, die beim Entladen eines Chunks liegen geblieben sind, kommen beim Laden
 * nicht wieder (ihr Führer wird nie gespeichert).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class TradeEvents {
    private TradeEvents() {}

    /** Gehört das zu einer Karawane? */
    public static boolean caravan(Entity entity) {
        return entity instanceof CaravanLeader || entity.entityTags().contains(CaravanLeader.PACK_TAG);
    }

    @SubscribeEvent
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (caravan(event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().entityTags().contains(CaravanLeader.PACK_TAG)) {
            event.setCanceled(true);
        }
    }
}
