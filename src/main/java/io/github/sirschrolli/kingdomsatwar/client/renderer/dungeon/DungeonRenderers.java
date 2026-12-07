package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.DungeonMasterGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.MasterDieGeometry;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Modell-Ebenen und Renderer der Dungeons (seit 3.2.8): Manuel der Dungeon Master und sein Zwanzigseiter. */
public final class DungeonRenderers {
    public static final ModelLayerLocation DUNGEON_MASTER = layer("dungeon_master");
    public static final ModelLayerLocation MASTER_DIE = layer("master_die");

    private DungeonRenderers() {}

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(KingdomsAtWar.id(name), "main");
    }

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(DUNGEON_MASTER, DungeonMasterGeometry::createLayer);
        event.registerLayerDefinition(MASTER_DIE, MasterDieGeometry::createLayer);
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.DUNGEON_MASTER.get(), DungeonMasterRenderer::new);
        event.registerEntityRenderer(ModEntities.MASTER_DIE.get(), MasterDieRenderer::new);
        // seit 3.2.9: der Dungeonhändler (Menschen-Modell der Bürger)
        event.registerEntityRenderer(ModEntities.DUNGEON_TRADER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.DungeonTraderRenderer::new);
    }
}
