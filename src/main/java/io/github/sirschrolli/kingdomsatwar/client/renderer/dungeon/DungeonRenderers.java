package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.DungeonMasterGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.MasterDieGeometry;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.BoneCallerModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.CoralGolemModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.CryptCrawlerModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.DeepEelModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.DungeonMonsterRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.FrostSpiritModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.FrostTortoiseModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.GraveWardenModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.HammerThrallModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.DungeonSpiderModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.RimeWolfModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.ShellWarriorModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.SiltKrakenModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.SlagGolemModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.SootWingModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.SparkImpModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.WailingSpiritModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.MooslingRenderer;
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
    public static final ModelLayerLocation FROST_SPIRIT = layer("frost_spirit");
    public static final ModelLayerLocation ICE_SPIDER = layer("ice_spider");
    public static final ModelLayerLocation RIME_WOLF = layer("rime_wolf");
    public static final ModelLayerLocation FROST_TORTOISE = layer("frost_tortoise");
    public static final ModelLayerLocation SHELL_WARRIOR = layer("shell_warrior");
    public static final ModelLayerLocation DEEP_EEL = layer("deep_eel");
    // das Sandgrab (3.3.3)
    public static final ModelLayerLocation SCARAB = layer("scarab");
    public static final ModelLayerLocation SAND_WRAITH = layer("sand_wraith");
    public static final ModelLayerLocation JACKAL_WARDEN = layer("jackal_warden");
    public static final ModelLayerLocation SAND_PHARAOH = layer("sand_pharaoh");
    // das Spinnennest (3.3.4)
    public static final ModelLayerLocation SPIDERLING = layer("spiderling");
    public static final ModelLayerLocation WEB_WEAVER = layer("web_weaver");
    public static final ModelLayerLocation SPIDER_KNIGHT = layer("spider_knight");
    public static final ModelLayerLocation SPIDER_QUEEN = layer("spider_queen");
    // die Pilzhöhle (3.3.5)
    public static final ModelLayerLocation SPORE_PUFFER = layer("spore_puffer");
    public static final ModelLayerLocation SHROOM_WALKER = layer("shroom_walker");
    public static final ModelLayerLocation FUNGAL_COLOSSUS = layer("fungal_colossus");
    public static final ModelLayerLocation MYCELIUM_MOTHER = layer("mycelium_mother");
    public static final ModelLayerLocation CLOCKWORK_SOLDIER = layer("clockwork_soldier");
    public static final ModelLayerLocation GEAR_ROLLER = layer("gear_roller");
    public static final ModelLayerLocation BRASS_SENTINEL = layer("brass_sentinel");
    public static final ModelLayerLocation CLOCKMAKER = layer("clockmaker");
    public static final ModelLayerLocation CORAL_GOLEM = layer("coral_golem");
    public static final ModelLayerLocation SILT_KRAKEN = layer("silt_kraken");
    /** Der Goblin-Händler (3.3.2). */
    public static final ModelLayerLocation GOBLIN_TRADER = layer("goblin_trader");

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
        event.registerLayerDefinition(FROST_SPIRIT, io.github.sirschrolli.kingdomsatwar.client.model.geom.FrostSpiritGeometry::createLayer);
        event.registerLayerDefinition(ICE_SPIDER, io.github.sirschrolli.kingdomsatwar.client.model.geom.IceSpiderGeometry::createLayer);
        event.registerLayerDefinition(RIME_WOLF, io.github.sirschrolli.kingdomsatwar.client.model.geom.RimeWolfGeometry::createLayer);
        event.registerLayerDefinition(FROST_TORTOISE, io.github.sirschrolli.kingdomsatwar.client.model.geom.FrostTortoiseGeometry::createLayer);
        event.registerLayerDefinition(SHELL_WARRIOR, io.github.sirschrolli.kingdomsatwar.client.model.geom.ShellWarriorGeometry::createLayer);
        event.registerLayerDefinition(DEEP_EEL, io.github.sirschrolli.kingdomsatwar.client.model.geom.DeepEelGeometry::createLayer);
        event.registerLayerDefinition(CORAL_GOLEM, io.github.sirschrolli.kingdomsatwar.client.model.geom.CoralGolemGeometry::createLayer);
        event.registerLayerDefinition(SILT_KRAKEN, io.github.sirschrolli.kingdomsatwar.client.model.geom.SiltKrakenGeometry::createLayer);
        event.registerLayerDefinition(GOBLIN_TRADER, io.github.sirschrolli.kingdomsatwar.client.model.geom.GoblinTraderGeometry::createLayer);
        event.registerLayerDefinition(SCARAB, io.github.sirschrolli.kingdomsatwar.client.model.geom.ScarabGeometry::createLayer);
        event.registerLayerDefinition(SAND_WRAITH, io.github.sirschrolli.kingdomsatwar.client.model.geom.SandWraithGeometry::createLayer);
        event.registerLayerDefinition(JACKAL_WARDEN, io.github.sirschrolli.kingdomsatwar.client.model.geom.JackalWardenGeometry::createLayer);
        event.registerLayerDefinition(SAND_PHARAOH, io.github.sirschrolli.kingdomsatwar.client.model.geom.SandPharaohGeometry::createLayer);
        // (Spinnling und Königin sind auf dem Spinnen-Skelett gezeichnet und werden hier auf ihre Größe gebracht)
        event.registerLayerDefinition(SPIDERLING, () -> io.github.sirschrolli.kingdomsatwar.client.model.geom.SpiderlingGeometry.createLayer()
                .apply(net.minecraft.client.model.geom.builders.MeshTransformer.scaling(0.42f)));
        event.registerLayerDefinition(WEB_WEAVER, io.github.sirschrolli.kingdomsatwar.client.model.geom.WebWeaverGeometry::createLayer);
        event.registerLayerDefinition(SPIDER_KNIGHT, io.github.sirschrolli.kingdomsatwar.client.model.geom.SpiderKnightGeometry::createLayer);
        event.registerLayerDefinition(SPIDER_QUEEN, () -> io.github.sirschrolli.kingdomsatwar.client.model.geom.SpiderQueenGeometry.createLayer()
                .apply(net.minecraft.client.model.geom.builders.MeshTransformer.scaling(1.3f)));
        event.registerLayerDefinition(SPORE_PUFFER, io.github.sirschrolli.kingdomsatwar.client.model.geom.SporePufferGeometry::createLayer);
        event.registerLayerDefinition(SHROOM_WALKER, io.github.sirschrolli.kingdomsatwar.client.model.geom.ShroomWalkerGeometry::createLayer);
        event.registerLayerDefinition(FUNGAL_COLOSSUS, io.github.sirschrolli.kingdomsatwar.client.model.geom.FungalColossusGeometry::createLayer);
        event.registerLayerDefinition(MYCELIUM_MOTHER, io.github.sirschrolli.kingdomsatwar.client.model.geom.MyceliumMotherGeometry::createLayer);
        event.registerLayerDefinition(CLOCKWORK_SOLDIER, io.github.sirschrolli.kingdomsatwar.client.model.geom.ClockworkSoldierGeometry::createLayer);
        event.registerLayerDefinition(GEAR_ROLLER, io.github.sirschrolli.kingdomsatwar.client.model.geom.GearRollerGeometry::createLayer);
        event.registerLayerDefinition(BRASS_SENTINEL, io.github.sirschrolli.kingdomsatwar.client.model.geom.BrassSentinelGeometry::createLayer);
        event.registerLayerDefinition(CLOCKMAKER, io.github.sirschrolli.kingdomsatwar.client.model.geom.ClockmakerGeometry::createLayer);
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
        event.registerEntityRenderer(ModEntities.FROST_SPIRIT.get(), context -> new DungeonMonsterRenderer<>(context,
                new FrostSpiritModel(context.bakeLayer(FROST_SPIRIT)), 0.3f, "frost_spirit"));
        event.registerEntityRenderer(ModEntities.ICE_SPIDER.get(), context -> new DungeonMonsterRenderer<>(context,
                new DungeonSpiderModel(context.bakeLayer(ICE_SPIDER), DungeonSpiderModel.Kind.ICE), 0.8f, "ice_spider", 1.3f,
                MooslingRenderer.Kind.FROST));
        event.registerEntityRenderer(ModEntities.RIME_WOLF.get(), context -> new DungeonMonsterRenderer<>(context,
                new RimeWolfModel(context.bakeLayer(RIME_WOLF)), 0.5f, "rime_wolf"));
        event.registerEntityRenderer(ModEntities.FROST_TORTOISE.get(), context -> new DungeonMonsterRenderer<>(context,
                new FrostTortoiseModel(context.bakeLayer(FROST_TORTOISE)), 0.8f, "frost_tortoise", 1.3f));
        event.registerEntityRenderer(ModEntities.SHELL_WARRIOR.get(), context -> new DungeonMonsterRenderer<>(context,
                new ShellWarriorModel(context.bakeLayer(SHELL_WARRIOR)), 0.5f, "shell_warrior"));
        event.registerEntityRenderer(ModEntities.DEEP_EEL.get(), context -> new DungeonMonsterRenderer<>(context,
                new DeepEelModel(context.bakeLayer(DEEP_EEL)), 0.5f, "deep_eel", 1.2f));
        event.registerEntityRenderer(ModEntities.CORAL_GOLEM.get(), context -> new DungeonMonsterRenderer<>(context,
                new CoralGolemModel(context.bakeLayer(CORAL_GOLEM)), 0.9f, "coral_golem"));
        event.registerEntityRenderer(ModEntities.SILT_KRAKEN.get(), context -> new DungeonMonsterRenderer<>(context,
                new SiltKrakenModel(context.bakeLayer(SILT_KRAKEN)), 0.6f, "silt_kraken"));
        event.registerEntityRenderer(ModEntities.GOBLIN_TRADER.get(), GoblinTraderRenderer::new);
        event.registerEntityRenderer(ModEntities.SCARAB.get(), context -> new DungeonMonsterRenderer<>(context,
                new io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.ScarabModel(context.bakeLayer(SCARAB)), 0.45f, "scarab"));
        event.registerEntityRenderer(ModEntities.SAND_WRAITH.get(), context -> new DungeonMonsterRenderer<>(context,
                new io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.SandWraithModel(context.bakeLayer(SAND_WRAITH)), 0.45f,
                "sand_wraith"));
        event.registerEntityRenderer(ModEntities.JACKAL_WARDEN.get(), context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderer<>(
                context, new io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.JackalWardenModel(context.bakeLayer(JACKAL_WARDEN)), 0.7f,
                "jackal_warden"));
        event.registerEntityRenderer(ModEntities.SAND_PHARAOH.get(), context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderer<>(
                context, new io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.SandPharaohModel(context.bakeLayer(SAND_PHARAOH)), 0.8f,
                "sand_pharaoh"));
        event.registerEntityRenderer(ModEntities.SPIDERLING.get(), context -> new DungeonMonsterRenderer<>(context,
                new DungeonSpiderModel(context.bakeLayer(SPIDERLING), DungeonSpiderModel.Kind.SPIDERLING), 0.35f,
                "spiderling", 1.0f, MooslingRenderer.Kind.KLEIN));
        event.registerEntityRenderer(ModEntities.WEB_WEAVER.get(), context -> new DungeonMonsterRenderer<>(context,
                new DungeonSpiderModel(context.bakeLayer(WEB_WEAVER), DungeonSpiderModel.Kind.WEAVER), 0.7f,
                "web_weaver", 1.0f, MooslingRenderer.Kind.WEBERIN));
        event.registerEntityRenderer(ModEntities.SPIDER_KNIGHT.get(), context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderer<>(
                context, new io.github.sirschrolli.kingdomsatwar.client.renderer.nest.SpiderKnightModel(context.bakeLayer(SPIDER_KNIGHT)), 0.9f,
                "spider_knight", MooslingRenderer.Kind.RITTER));
        event.registerEntityRenderer(ModEntities.SPIDER_QUEEN.get(), context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderer<>(
                context, new io.github.sirschrolli.kingdomsatwar.client.renderer.nest.SpiderQueenModel(context.bakeLayer(SPIDER_QUEEN)), 1.2f,
                "spider_queen", MooslingRenderer.Kind.KOENIGIN));
        // die Pilzhöhle (3.3.5)
        event.registerEntityRenderer(ModEntities.SPORE_PUFFER.get(), context -> new DungeonMonsterRenderer<>(context,
                new io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.SporePufferModel(context.bakeLayer(SPORE_PUFFER)), 0.45f,
                "spore_puffer"));
        event.registerEntityRenderer(ModEntities.SHROOM_WALKER.get(), context -> new DungeonMonsterRenderer<>(context,
                new io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.ShroomWalkerModel(context.bakeLayer(SHROOM_WALKER)), 0.5f,
                "shroom_walker"));
        event.registerEntityRenderer(ModEntities.FUNGAL_COLOSSUS.get(), context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderer<>(
                context, new io.github.sirschrolli.kingdomsatwar.client.renderer.fungal.FungalColossusModel(context.bakeLayer(FUNGAL_COLOSSUS)), 0.9f,
                "fungal_colossus"));
        event.registerEntityRenderer(ModEntities.MYCELIUM_MOTHER.get(), context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderer<>(
                context, new io.github.sirschrolli.kingdomsatwar.client.renderer.fungal.MyceliumMotherModel(context.bakeLayer(MYCELIUM_MOTHER)), 0.9f,
                "mycelium_mother"));
        // das Uhrwerk (3.3.6)
        event.registerEntityRenderer(ModEntities.CLOCKWORK_SOLDIER.get(), context -> new DungeonMonsterRenderer<>(context,
                new io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.ClockworkSoldierModel(context.bakeLayer(CLOCKWORK_SOLDIER)),
                0.45f, "clockwork_soldier"));
        event.registerEntityRenderer(ModEntities.GEAR_ROLLER.get(), context -> new DungeonMonsterRenderer<>(context,
                new io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster.GearRollerModel(context.bakeLayer(GEAR_ROLLER)), 0.55f,
                "gear_roller"));
        event.registerEntityRenderer(ModEntities.BRASS_SENTINEL.get(), context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderer<>(
                context, new io.github.sirschrolli.kingdomsatwar.client.renderer.clockwork.BrassSentinelModel(context.bakeLayer(BRASS_SENTINEL)), 1.0f,
                "brass_sentinel"));
        event.registerEntityRenderer(ModEntities.CLOCKMAKER.get(), context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderer<>(
                context, new io.github.sirschrolli.kingdomsatwar.client.renderer.clockwork.ClockmakerModel(context.bakeLayer(CLOCKMAKER)), 0.8f,
                "clockmaker"));
    }
}
