package io.github.sirschrolli.kingdomsatwar.entity;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Seit 1.0 Beta 13 (beim Testen gemeldet: „Farmer machen ihr Farmland kaputt“): Bürger und Dorfbewohner zertrampeln keinen
 * Ackerboden – weder auf ihrem eigenen Feld noch auf einem fremden, auch nicht, wenn sie einmal von einer Kante hüpfen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Residents {
    private Residents() {}

    @SubscribeEvent
    static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (event.getEntity() instanceof CitizenEntity || event.getEntity() instanceof VillagerEntity) {
            event.setCanceled(true);
        }
    }
}
