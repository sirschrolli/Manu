package io.github.sirschrolli.kingdomsatwar.entity.pirate;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Der Schatz der Schatzinsel (seit 3.1.3): Wer die vergrabene Truhe öffnet – solange ihre Beute noch nicht ausgewürfelt ist, also als
 * Erster –, bekommt den Fortschritt „Tote reden nicht“.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class PirateEvents {
    private PirateEvents() {}

    @SubscribeEvent
    static void onOpen(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator()
                && event.getLevel().getBlockEntity(event.getPos()) instanceof RandomizableContainerBlockEntity chest
                && ModLootTables.SITE_TREASURE_ISLE.equals(chest.getLootTable())) {
            Achievements.grant(player, "adventure/pirate_treasure");
        }
    }
}
