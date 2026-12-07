package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.DungeonMasterGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.MasterDieGeometry;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.BoneCallerModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.CryptCrawlerModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.DungeonMonsterRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.GraveWardenModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.HammerThrallModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.SlagGolemModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.SootWingModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.SparkImpModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.WailingSpiritModel;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Modell-Ebenen und Renderer der Dungeons (seit 3.2.8): Manuel der Dungeon Master und sein Zwanzigseiter. */
public final class DungeonRenderers {
    public static final ModelLayerLocation DUNGEON_MASTER = layer("dungeon_master");
    public static final ModelLayerLocation MASTER_DIE = layer("master_die");
    // die Gegner der Dungeons (3.2.11)
    public static final ModelLayerLocation GRAVE_WARDEN = layer("grave_warden");
    public static final ModelLayerLocation CRYPT_CRAWLER = layer("crypt_crawler");
    public static final ModelLayerLocation BONE_CALLER = layer("bone_caller");
    public static final ModelLayerLocation WAILING_SPIRIT = layer("wailing_spirit");
    public static final ModelLayerLocation SLAG_GOLEM = layer("slag_golem");
    public static final ModelLayerLocation SPARK_IMP = layer("spark_imp");
    public static final ModelLayerLocation HAMMER_THRALL = layer("hammer_thrall");
    public static final ModelLayerLocation SOOT_WING = layer("soot_wing");

    private DungeonRenderers() {}

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(KingdomsAtWar.id(name), "main");
    }

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(DUNGEON_MASTER, DungeonMasterGeometry::createLayer);
        event.registerLayerDefinition(MASTER_DIE, MasterDieGeometry::createLayer);
        event.registerLayerDefinition(GRAVE_WARDEN, io.github.sirschrolli.kingdomsatwar.client.model.geom.GraveWardenGeometry::createLayer);
        event.registerLayerDefinition(CRYPT_CRAWLER, io.github.sirschrolli.kingdomsatwar.client.model.geom.CryptCrawlerGeometry::createLayer);
        event.registerLayerDefinition(BONE_CALLER, io.github.sirschrolli.kingdomsatwar.client.model.geom.BoneCallerGeometry::createLayer);
        event.registerLayerDefinition(WAILING_SPIRIT, io.github.sirschrolli.kingdomsatwar.client.model.geom.WailingSpiritGeometry::createLayer);
        event.registerLayerDefinition(SLAG_GOLEM, io.github.sirschrolli.kingdomsatwar.client.model.geom.SlagGolemGeometry::createLayer);
        event.registerLayerDefinition(SPARK_IMP, io.github.sirschrolli.kingdomsatwar.client.model.geom.SparkImpGeometry::createLayer);
        event.registerLayerDefinition(HAMMER_THRALL, io.github.sirschrolli.kingdomsatwar.client.model.geom.HammerThrallGeometry::createLayer);
        event.registerLayerDefinition(SOOT_WING, io.github.sirschrolli.kingdomsatwar.client.model.geom.SootWingGeometry::createLayer);
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.DUNGEON_MASTER.get(), DungeonMasterRenderer::new);
        event.registerEntityRenderer(ModEntities.MASTER_DIE.get(), MasterDieRenderer::new);
        // seit 3.2.9: der Dungeonhändler (Menschen-Modell der Bürger)
        event.registerEntityRenderer(ModEntities.DUNGEON_TRADER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.DungeonTraderRenderer::new);
        // seit 3.2.11: die Gegner der Dungeons
        event.registerEntityRenderer(ModEntities.GRAVE_WARDEN.get(), context -> new DungeonMonsterRenderer<>(context,
                new GraveWardenModel(context.bakeLayer(GRAVE_WARDEN)), 0.6f, "grave_warden"));
        event.registerEntityRenderer(ModEntities.CRYPT_CRAWLER.get(), context -> new DungeonMonsterRenderer<>(context,
                new CryptCrawlerModel(context.bakeLayer(CRYPT_CRAWLER)), 0.6f, "crypt_crawler"));
        event.registerEntityRenderer(ModEntities.BONE_CALLER.get(), context -> new DungeonMonsterRenderer<>(context,
                new BoneCallerModel(context.bakeLayer(BONE_CALLER)), 0.45f, "bone_caller"));
        event.registerEntityRenderer(ModEntities.WAILING_SPIRIT.get(), context -> new DungeonMonsterRenderer<>(context,
                new WailingSpiritModel(context.bakeLayer(WAILING_SPIRIT)), 0.3f, "wailing_spirit"));
        event.registerEntityRenderer(ModEntities.SLAG_GOLEM.get(), context -> new DungeonMonsterRenderer<>(context,
                new SlagGolemModel(context.bakeLayer(SLAG_GOLEM)), 0.9f, "slag_golem"));
        event.registerEntityRenderer(ModEntities.SPARK_IMP.get(), context -> new DungeonMonsterRenderer<>(context,
                new SparkImpModel(context.bakeLayer(SPARK_IMP)), 0.35f, "spark_imp"));
        event.registerEntityRenderer(ModEntities.HAMMER_THRALL.get(), context -> new DungeonMonsterRenderer<>(context,
                new HammerThrallModel(context.bakeLayer(HAMMER_THRALL)), 0.7f, "hammer_thrall"));
        event.registerEntityRenderer(ModEntities.SOOT_WING.get(), context -> new DungeonMonsterRenderer<>(context,
                new SootWingModel(context.bakeLayer(SOOT_WING)), 0.35f, "soot_wing"));
    }
}
