package io.github.sirschrolli.kingdomsatwar.rules;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnPlacements;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/**
 * Monster-Spawner rufen auch bei Licht (seit 1.1): Eine Fackel daneben stellt keinen mehr ab, weder die von Minecraft noch unsere. Alles
 * andere gilt weiter – es braucht Platz (und Wasser, wo es Wasser braucht), und wo es friedlich ist, kommt niemand.
 *
 * <p>Minecraft fragt zweimal nach dem Licht: einmal bei der Stelle, einmal beim fertigen Wesen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class LitSpawners {
    private LitSpawners() {}

    /** Die Stelle: Es zählen dieselben Regeln wie bei den Prüfungsspawnern, die schon immer bei jedem Licht rufen. */
    @SubscribeEvent
    static void onPlacement(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getSpawnType() == EntitySpawnReason.SPAWNER && !event.getDefaultResult()
                && event.getResult() == MobSpawnEvent.SpawnPlacementCheck.Result.DEFAULT
                && SpawnPlacements.checkSpawnRules(event.getEntityType(), event.getLevel(), EntitySpawnReason.TRIAL_SPAWNER, event.getPos(), event.getRandom())) {
            event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.SUCCEED);
        }
    }

    /** Das Wesen: Ob ihm die Stelle hell oder dunkel genug ist, spielt keine Rolle – nur, ob es dort hinpasst. */
    @SubscribeEvent
    static void onPosition(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() == EntitySpawnReason.SPAWNER && event.getSpawner() != null && event.getResult() == MobSpawnEvent.PositionCheck.Result.DEFAULT
                && event.getEntity().checkSpawnObstruction(event.getLevel())) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.SUCCEED);
        }
    }
}
