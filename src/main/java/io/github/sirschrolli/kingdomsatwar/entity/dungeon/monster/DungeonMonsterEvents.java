package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;

/** Was um die Gegner der Dungeons (3.2.11) herum geschieht: Gerufene Gebeine lassen nichts fallen und geben keine Erfahrung. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonMonsterEvents {
    private DungeonMonsterEvents() {}

    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (event.getEntity().entityTags().contains(BoneCaller.SUMMON_TAG)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onExperience(LivingExperienceDropEvent event) {
        if (event.getEntity().entityTags().contains(BoneCaller.SUMMON_TAG)) {
            event.setDroppedExperience(0);
        }
    }
}
