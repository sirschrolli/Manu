package io.github.sirschrolli.kingdomsatwar.client;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.boss.BossDragonRenderer;
import io.github.sirschrolli.kingdomsatwar.client.boss.BossProjectileRenderer;
import io.github.sirschrolli.kingdomsatwar.client.boss.DragonMotion;
import io.github.sirschrolli.kingdomsatwar.client.boss.GlaciaraMotion;
import io.github.sirschrolli.kingdomsatwar.client.boss.NyxarMotion;
import io.github.sirschrolli.kingdomsatwar.client.boss.TerragonMotion;
import io.github.sirschrolli.kingdomsatwar.client.boss.ThalassaMotion;
import io.github.sirschrolli.kingdomsatwar.client.boss.VerdantisMotion;
import io.github.sirschrolli.kingdomsatwar.client.boss.VoltarionMotion;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.PyrrhonGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.CaveTrollGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.DeerGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.DragonArmorGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.DragonGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.GooseGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.LindwormGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.WildBoarGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.WillOWispGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.CrystalCrawlerGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.GlimmerMothGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.NightWingGeometry;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.ShadeStalkerGeometry;
import io.github.sirschrolli.kingdomsatwar.client.renderer.shadow.CrystalCrawlerRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.shadow.GlimmerMothRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.shadow.MoonStagRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.shadow.NightWingRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.shadow.ShadeStalkerRenderer;
import io.github.sirschrolli.kingdomsatwar.client.model.SoldierModel;

import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.CaveTrollRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.DeerRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.GooseRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.LindwormRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.WildBoarRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.WillOWispRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.DragonRenderer;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import io.github.sirschrolli.kingdomsatwar.client.boss.BossParticle;
import io.github.sirschrolli.kingdomsatwar.client.sea.SeaParticle;
import io.github.sirschrolli.kingdomsatwar.client.siege.BlastParticle;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;

/** Anmeldung aller Client-Dinge: Modelle und Renderer der Lebewesen. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ModModelLayers.DRAGON, DragonGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.DRAGON_ARMOR, DragonArmorGeometry::createLayer);
        // die Schabracke über einem gefärbten Rossharnisch (2.5.1)
        event.registerLayerDefinition(io.github.sirschrolli.kingdomsatwar.client.renderer.knight.CaparisonModel.LAYER,
                io.github.sirschrolli.kingdomsatwar.client.renderer.knight.CaparisonModel::createLayer);
        io.github.sirschrolli.kingdomsatwar.client.renderer.farm.FarmRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.wild.WildRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.monster.MonsterRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.water.WaterRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.golem.GolemRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.rare.RareRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.nether.NetherRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.end.EndRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.deep.DeepRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.castle.CastleRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.arena.ArenaRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.serpent.SerpentRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.DungeonRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.creator.CreatorRenderers.registerLayers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.siege.SiegeRenderers.registerLayers(event);
        event.registerLayerDefinition(io.github.sirschrolli.kingdomsatwar.client.armor.MonsterArmorLayer.LAYER,
                io.github.sirschrolli.kingdomsatwar.client.armor.MonsterArmorLayer::createLayer);
        event.registerLayerDefinition(io.github.sirschrolli.kingdomsatwar.client.armor.ArmorPartsLayer.LAYER,
                io.github.sirschrolli.kingdomsatwar.client.armor.ArmorPartsLayer::createLayer);
        // die Köpfe von Vanilla bekommen die Texturen der eigenen Wesen (die Modelle setzt SkullBlockRendererMixin ein)
        io.github.sirschrolli.kingdomsatwar.client.renderer.OwnHeads.install();
        event.registerLayerDefinition(ModModelLayers.WILD_BOAR, WildBoarGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.DEER, DeerGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.GOOSE, GooseGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.WILL_O_WISP, WillOWispGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.FAIRY, io.github.sirschrolli.kingdomsatwar.client.model.geom.FairyGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.MUSHROOMLING,
                io.github.sirschrolli.kingdomsatwar.client.model.geom.MushroomlingGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.THORN_WIGHT,
                io.github.sirschrolli.kingdomsatwar.client.model.geom.ThornWightGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.MOTH_QUEEN,
                io.github.sirschrolli.kingdomsatwar.client.model.geom.MothQueenGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.GLUTSCHMIED,
                io.github.sirschrolli.kingdomsatwar.client.model.geom.GlutschmiedGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.IGNARA,
                io.github.sirschrolli.kingdomsatwar.client.model.geom.IgnaraGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.MISS_MYSTIK,
                io.github.sirschrolli.kingdomsatwar.client.model.geom.MissMystikGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.LIGHT_DOVE,
                io.github.sirschrolli.kingdomsatwar.client.model.geom.LightDoveGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.MAGIC_SWORD,
                io.github.sirschrolli.kingdomsatwar.client.model.geom.MagicSwordGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ANNI_TROLL,
                io.github.sirschrolli.kingdomsatwar.client.model.geom.AnniTrollGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ASTERIA,
                io.github.sirschrolli.kingdomsatwar.client.model.geom.AsteriaGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.CAVE_TROLL, CaveTrollGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.MINOTAUR, io.github.sirschrolli.kingdomsatwar.client.model.geom.MinotaurGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.NECROMANCER, io.github.sirschrolli.kingdomsatwar.client.model.geom.NecromancerGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.CYCLOPS, io.github.sirschrolli.kingdomsatwar.client.model.geom.CyclopsGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.WILD_HUNT, io.github.sirschrolli.kingdomsatwar.client.model.geom.WildHuntGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.GHOST_HOUND, io.github.sirschrolli.kingdomsatwar.client.model.geom.GhostHoundGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.LINDWORM, LindwormGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.WEREWOLF, io.github.sirschrolli.kingdomsatwar.client.model.geom.WerewolfGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.VAMPIRE, io.github.sirschrolli.kingdomsatwar.client.model.geom.VampireGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.MIRE_SHAMBLER, io.github.sirschrolli.kingdomsatwar.client.model.geom.MireShamblerGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.MUD_BALL, io.github.sirschrolli.kingdomsatwar.client.model.geom.MudBallGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.EMBER_WYRM, io.github.sirschrolli.kingdomsatwar.client.model.geom.EmberWyrmGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ASH_WRAITH, io.github.sirschrolli.kingdomsatwar.client.model.geom.AshWraithGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.SOUL_HERON, io.github.sirschrolli.kingdomsatwar.client.model.geom.SoulHeronGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.NIGHT_RAM, io.github.sirschrolli.kingdomsatwar.client.model.geom.NightRamGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.RIFT_HOUND, io.github.sirschrolli.kingdomsatwar.client.model.geom.RiftHoundGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.CHORUS_MAW, io.github.sirschrolli.kingdomsatwar.client.model.geom.ChorusMawGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.SNOW_LEOPARD, io.github.sirschrolli.kingdomsatwar.client.model.geom.SnowLeopardGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.PRIMEVAL_ELK, io.github.sirschrolli.kingdomsatwar.client.model.geom.PrimevalElkGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.STORM_GULL, io.github.sirschrolli.kingdomsatwar.client.model.geom.StormGullGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.GRIFFIN, io.github.sirschrolli.kingdomsatwar.client.model.geom.GriffinGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.GRIFFIN_SADDLE, io.github.sirschrolli.kingdomsatwar.client.model.geom.GriffinSaddleGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.EMBER_SALAMANDER, io.github.sirschrolli.kingdomsatwar.client.model.geom.EmberSalamanderGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.MIRE_SNAPPER, io.github.sirschrolli.kingdomsatwar.client.model.geom.MireSnapperGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.FLAMINGO, io.github.sirschrolli.kingdomsatwar.client.model.geom.FlamingoGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.BUTTERFLY, io.github.sirschrolli.kingdomsatwar.client.model.geom.ButterflyGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.RAVEN, io.github.sirschrolli.kingdomsatwar.client.model.geom.RavenGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.OWL, io.github.sirschrolli.kingdomsatwar.client.model.geom.OwlGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.WAR_HOUND, io.github.sirschrolli.kingdomsatwar.client.model.geom.WarHoundGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.WAR_CHARIOT, io.github.sirschrolli.kingdomsatwar.client.model.geom.WarChariotGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.SOLDIER, SoldierModel::createLayer);
        event.registerLayerDefinition(ModModelLayers.SOLDIER_RANK,
                () -> SoldierModel.createLayer(new net.minecraft.client.model.geom.builders.CubeDeformation(0.3f)));
        event.registerLayerDefinition(ModModelLayers.CITIZEN, io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel::createLayer);
        event.registerLayerDefinition(ModModelLayers.PYRRHON, PyrrhonGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.NYXAR, io.github.sirschrolli.kingdomsatwar.client.model.geom.NyxarGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.GLACIARA, io.github.sirschrolli.kingdomsatwar.client.model.geom.GlaciaraGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.VERDANTIS, io.github.sirschrolli.kingdomsatwar.client.model.geom.VerdantisGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.TERRAGON, io.github.sirschrolli.kingdomsatwar.client.model.geom.TerragonGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.VOLTARION, io.github.sirschrolli.kingdomsatwar.client.model.geom.VoltarionGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.THALASSA, io.github.sirschrolli.kingdomsatwar.client.model.geom.ThalassaGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.VINELING, io.github.sirschrolli.kingdomsatwar.client.model.geom.VinelingGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.SHADE_STALKER, ShadeStalkerGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.CRYSTAL_CRAWLER, CrystalCrawlerGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.NIGHT_WING, NightWingGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.GLIMMER_MOTH, GlimmerMothGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.VOID_MAW, io.github.sirschrolli.kingdomsatwar.client.model.geom.VoidMawGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.SHARD_WARDEN, io.github.sirschrolli.kingdomsatwar.client.model.geom.ShardWardenGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.DISTORTLING, io.github.sirschrolli.kingdomsatwar.client.model.geom.DistortlingGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.STAR_RAY, io.github.sirschrolli.kingdomsatwar.client.model.geom.StarRayGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.WARDEN_SHARD, io.github.sirschrolli.kingdomsatwar.client.model.geom.WardenShardGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.SHATTERED_KING, io.github.sirschrolli.kingdomsatwar.client.model.geom.ShatteredKingGeometry::createLayer);
        // der Weltenfresser
        event.registerLayerDefinition(ModModelLayers.WORLD_EATER, io.github.sirschrolli.kingdomsatwar.client.model.geom.WorldEaterGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.WORLD_EATER_SEGMENT, io.github.sirschrolli.kingdomsatwar.client.model.geom.WorldEaterSegmentGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.WORLD_EATER_TAIL, io.github.sirschrolli.kingdomsatwar.client.model.geom.WorldEaterTailGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.WORLD_CHUNK, io.github.sirschrolli.kingdomsatwar.client.model.geom.WorldChunkGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.MANTA_RAY, io.github.sirschrolli.kingdomsatwar.client.model.geom.MantaRayGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.GLOW_JELLYFISH, io.github.sirschrolli.kingdomsatwar.client.model.geom.GlowJellyfishGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.SHARK, io.github.sirschrolli.kingdomsatwar.client.model.geom.SharkGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ANGLERFISH, io.github.sirschrolli.kingdomsatwar.client.model.geom.AnglerfishGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.GIANT_CRAB, io.github.sirschrolli.kingdomsatwar.client.model.geom.GiantCrabGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.REEF_COLOSSUS, io.github.sirschrolli.kingdomsatwar.client.model.geom.ReefColossusGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.KRAKEN, io.github.sirschrolli.kingdomsatwar.client.model.geom.KrakenGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.KRAKEN_TENTACLE, io.github.sirschrolli.kingdomsatwar.client.model.sea.KrakenTentacleModel::createLayer);
        event.registerLayerDefinition(ModModelLayers.SHATTERED_CROWN, io.github.sirschrolli.kingdomsatwar.client.model.geom.ShatteredCrownGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.UMBRER, io.github.sirschrolli.kingdomsatwar.client.model.geom.UmbrerGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.MERMAID, io.github.sirschrolli.kingdomsatwar.client.model.geom.MermaidGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.MAGE, io.github.sirschrolli.kingdomsatwar.client.model.geom.MageGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.PHOENIX, io.github.sirschrolli.kingdomsatwar.client.model.geom.PhoenixGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ICE_LANCE, io.github.sirschrolli.kingdomsatwar.client.model.geom.IceLanceGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ICICLE, io.github.sirschrolli.kingdomsatwar.client.model.geom.IcicleGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ICE_PRISON, io.github.sirschrolli.kingdomsatwar.client.model.geom.IcePrisonGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.WEB_COCOON, io.github.sirschrolli.kingdomsatwar.client.model.geom.WebCocoonGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.STONE_SPIKE, io.github.sirschrolli.kingdomsatwar.client.model.geom.StoneSpikeGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.MOON_CRYSTAL, io.github.sirschrolli.kingdomsatwar.client.model.geom.MoonCrystalGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.STONE_KEEPER, io.github.sirschrolli.kingdomsatwar.client.model.geom.StoneKeeperGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.SEA_WITCH, io.github.sirschrolli.kingdomsatwar.client.model.geom.SeaWitchGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.SOUL_SHEPHERD, io.github.sirschrolli.kingdomsatwar.client.model.geom.SoulShepherdGeometry::createLayer);

        event.registerLayerDefinition(ModModelLayers.HOUR_WARDEN, io.github.sirschrolli.kingdomsatwar.client.model.geom.HourWardenGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.CLOCK_GEAR, io.github.sirschrolli.kingdomsatwar.client.model.geom.ClockGearGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.CLOCK_PENDULUM, io.github.sirschrolli.kingdomsatwar.client.model.geom.ClockPendulumGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.KEEPER_BOULDER, io.github.sirschrolli.kingdomsatwar.client.model.geom.KeeperBoulderGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.STONE_FIST, io.github.sirschrolli.kingdomsatwar.client.model.geom.StoneFistGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.THORN_VINE, io.github.sirschrolli.kingdomsatwar.client.model.geom.ThornVineGeometry::createLayer);
        // die vier großen Herrscher der Reiche (seit 2.0)
        event.registerLayerDefinition(ModModelLayers.TROOP_GEAR, io.github.sirschrolli.kingdomsatwar.client.model.TroopGeometry::gear);
        event.registerLayerDefinition(ModModelLayers.TROOP_FOLK, io.github.sirschrolli.kingdomsatwar.client.model.TroopGeometry::folk);
        event.registerLayerDefinition(ModModelLayers.TROOP_OWN, io.github.sirschrolli.kingdomsatwar.client.model.TroopGeometry::own);
        event.registerLayerDefinition(ModModelLayers.TROOP_ROGUE, io.github.sirschrolli.kingdomsatwar.client.model.TroopGeometry::rogue);
        event.registerLayerDefinition(ModModelLayers.TROOP_ARENA, io.github.sirschrolli.kingdomsatwar.client.model.TroopGeometry::arena);
        event.registerLayerDefinition(ModModelLayers.TROOP_CIVIL, io.github.sirschrolli.kingdomsatwar.client.model.TroopGeometry::civil);
        event.registerLayerDefinition(ModModelLayers.ruler("harald"), io.github.sirschrolli.kingdomsatwar.client.model.geom.HaraldGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ruler("morwen"), io.github.sirschrolli.kingdomsatwar.client.model.geom.MorwenGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ruler("kasimir"), io.github.sirschrolli.kingdomsatwar.client.model.geom.KasimirGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ruler("ansgar"), io.github.sirschrolli.kingdomsatwar.client.model.geom.AnsgarGeometry::createLayer);
        // die vier Kampfarten der kleineren Reiche (in jedem Modell stecken alle Gesichter, Kronen und Rüstungen)
        event.registerLayerDefinition(ModModelLayers.ruler("knight"), io.github.sirschrolli.kingdomsatwar.client.model.geom.KnightGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ruler("brute"), io.github.sirschrolli.kingdomsatwar.client.model.geom.BruteGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ruler("fencer"), io.github.sirschrolli.kingdomsatwar.client.model.geom.FencerGeometry::createLayer);
        event.registerLayerDefinition(ModModelLayers.ruler("fox"), io.github.sirschrolli.kingdomsatwar.client.model.geom.FoxGeometry::createLayer);
        event.registerLayerDefinition(io.github.sirschrolli.kingdomsatwar.client.creator.CreatorGearLayer.LAYER,
                io.github.sirschrolli.kingdomsatwar.client.creator.CreatorGearLayer::createLayer);
        event.registerLayerDefinition(io.github.sirschrolli.kingdomsatwar.client.accessory.BackpackLayer.STRAPS,
                io.github.sirschrolli.kingdomsatwar.client.accessory.BackpackLayer::createStraps);
        event.registerLayerDefinition(ModModelLayers.POISON_FLOWER,
                io.github.sirschrolli.kingdomsatwar.client.model.geom.PoisonFlowerGeometry::createLayer);
    }

    /** Der eigene Papagei auf der Schulter des Spielers. */
    @SubscribeEvent
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        io.github.sirschrolli.kingdomsatwar.client.renderer.wild.WildRenderers.replaceShoulderParrots(event);
        // die 3D-Teile der Monsterrüstungen (Spieler und Rüstungsständer)
        var parts = event.getEntityModels().bakeLayer(io.github.sirschrolli.kingdomsatwar.client.armor.MonsterArmorLayer.LAYER);
        // die 3D-Teile aller übrigen Rüstungen (seit 0.95)
        var armorParts = event.getEntityModels().bakeLayer(io.github.sirschrolli.kingdomsatwar.client.armor.ArmorPartsLayer.LAYER);
        // die Ausrüstung des Schöpfers: Schwingen aus Federn, Heiligenschein, Räder (seit 0.78)
        var gear = event.getEntityModels().bakeLayer(io.github.sirschrolli.kingdomsatwar.client.creator.CreatorGearLayer.LAYER);
        var straps = event.getEntityModels().bakeLayer(io.github.sirschrolli.kingdomsatwar.client.accessory.BackpackLayer.STRAPS);
        for (var skin : event.getSkins()) {
            var player = event.getPlayerRenderer(skin);
            if (player != null) {
                player.addLayer(new io.github.sirschrolli.kingdomsatwar.client.armor.MonsterArmorLayer<>(player, parts));
                player.addLayer(new io.github.sirschrolli.kingdomsatwar.client.armor.ArmorPartsLayer<>(player, armorParts));
                player.addLayer(new io.github.sirschrolli.kingdomsatwar.client.creator.CreatorGearLayer<>(player, gear));
                // die Rüstung Schrollis (seit 2.0)
                player.addLayer(new io.github.sirschrolli.kingdomsatwar.client.renderer.creator.CreatorArmourLayer<>(player,
                        skin == net.minecraft.world.entity.player.PlayerModelType.SLIM));
                // der Rucksack auf dem Rücken (seit 2.0)
                player.addLayer(new io.github.sirschrolli.kingdomsatwar.client.accessory.BackpackLayer(player, straps));
            }
        }
        if (event.getRenderer(net.minecraft.world.entity.EntityTypes.ARMOR_STAND)
                instanceof net.minecraft.client.renderer.entity.ArmorStandRenderer stand) {
            stand.addLayer(new io.github.sirschrolli.kingdomsatwar.client.armor.MonsterArmorLayer<>(stand, parts));
            stand.addLayer(new io.github.sirschrolli.kingdomsatwar.client.armor.ArmorPartsLayer<>(stand, armorParts));
            stand.addLayer(new io.github.sirschrolli.kingdomsatwar.client.creator.CreatorGearLayer<>(stand, gear));
            stand.addLayer(new io.github.sirschrolli.kingdomsatwar.client.renderer.creator.CreatorArmourLayer<>(stand, false));
        }
    }

    @SubscribeEvent
    static void registerSpecialRenderers(net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent event) {
        io.github.sirschrolli.kingdomsatwar.client.renderer.golem.GolemRenderers.registerSpecialRenderers(event);
        event.register(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("world_eater_trophy"),
                io.github.sirschrolli.kingdomsatwar.client.renderer.abyss.WorldEaterTrophyRenderer.ItemRenderer.Unbaked.MAP_CODEC);
        event.register(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("iridia_blade"),
                io.github.sirschrolli.kingdomsatwar.client.renderer.iridia.ScaleBladeRenderer.Unbaked.MAP_CODEC);
        event.register(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("creator_ware"),
                io.github.sirschrolli.kingdomsatwar.client.renderer.creator.CreatorWareRenderer.Unbaked.MAP_CODEC);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        ModEntities.allDragons().forEach(type -> event.registerEntityRenderer(type.get(), DragonRenderer::new));
        ModEntities.SOLDIERS.values().forEach(type -> event.registerEntityRenderer(type.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.OwnTroopRenderer::new));
        event.registerEntityRenderer(ModEntities.BANDIT.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RogueRenderer::new);
        event.registerEntityRenderer(ModEntities.PIRATE.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RogueRenderer::new);
        event.registerEntityRenderer(ModEntities.PIRATE_CAPTAIN.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RogueRenderer::new);
        ModEntities.REALM_WARRIORS.forEach((role, type) -> {
            if (role == io.github.sirschrolli.kingdomsatwar.war.WarriorRole.LORD) {
                // seit 2.0: die Herrscher mit eigener Gestalt und eigenen Bewegungen
                event.registerEntityRenderer(type.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerRenderer::new);
            } else if (role == io.github.sirschrolli.kingdomsatwar.war.WarriorRole.CHARIOT) {
                event.registerEntityRenderer(type.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.creature.WarChariotRenderer::new);
            } else if (role.beast()) {
                event.registerEntityRenderer(type.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.creature.WarHoundRenderer::new);
            } else {
                event.registerEntityRenderer(type.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.TroopRenderer::new);
            }
        });
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.TroopEntities.FIRE_POT.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.TroopPropRenderer.Pot::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.TroopEntities.PAVISE.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.TroopPropRenderer.Pavise::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.TroopEntities.FIRE_POOL.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.RulerEntities.THROWN_SCYTHE.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.ThrownScytheRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.RulerEntities.WAR_RAVEN.get(),
                context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.biome.CompanionBirdRenderer<>(context,
                        new io.github.sirschrolli.kingdomsatwar.client.renderer.biome.RavenModel(context.bakeLayer(ModModelLayers.RAVEN)), 0.3f,
                        KingdomsAtWar.id("textures/entity/raven/raven.png"), KingdomsAtWar.id("textures/entity/raven/raven.png")));
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Envoys.REALM_ENVOY.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.EnvoyRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Envoys.MESSENGER.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.EnvoyRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Envoys.STEWARD.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.CivilRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Envoys.INSURGENT.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.CivilRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Uprooted.DISPLACED.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.CivilRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Courtiers.COURTIER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.CivilRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Tourneys.TOURNEY_KNIGHT.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.TourneyKnightRenderer::new);
        // seit 3.2.12: die Reisenden der Herbergen (Menschen-Modell der Bürger)
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Inns.TRAVELER.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.CivilRenderer::new);
        // seit 3.7.9: der Wanderer am Lagerfeuer (Menschen-Modell der Bürger)
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.ModEntities.WANDERER.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.CivilRenderer::new);
        // seit 3.3.9: der Archäologe an seiner Grabung (Menschen-Modell der Bürger)
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Archaeology.ARCHAEOLOGIST.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.CivilRenderer::new);
        // seit 3.3.11: die Geister des Geisterdorfs (bleich und halb durchsichtig, Menschen-Modell der Bürger)
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Ghosts.VILLAGE_GHOST.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.GhostRenderer::new);
        ModEntities.MAGES.values().forEach(type -> event.registerEntityRenderer(type.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.mage.MageRenderer::new));
        event.registerEntityRenderer(ModEntities.MAGE_IMAGE.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.mage.MageRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGIC_MISSILE.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.mage.MagicMissileRenderer::new);
        event.registerEntityRenderer(ModEntities.SPELL_FX.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.spell.SpellFxRenderer::new);
        event.registerEntityRenderer(ModEntities.SPELL_PROJECTILE.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.spell.SpellProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.CITIZEN.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderer::new);
        event.registerEntityRenderer(ModEntities.VILLAGER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.CivilRenderer::new);
        event.registerEntityRenderer(ModEntities.BANDIT_ARCHER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RogueRenderer::new);
        // das Leuchten des Erzspürers (0.84): ein gewöhnliches Blockbild
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Armory.ORE_GLOW.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.OreGlowRenderer::new);
        io.github.sirschrolli.kingdomsatwar.client.renderer.farm.FarmRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.wild.WildRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.monster.MonsterRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.water.WaterRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.golem.GolemRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.rare.RareRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.nether.NetherRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.end.EndRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.deep.DeepRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.castle.CastleRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.arena.ArenaRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.serpent.SerpentRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.DungeonRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.creator.CreatorRenderers.registerRenderers(event);
        io.github.sirschrolli.kingdomsatwar.client.renderer.siege.SiegeRenderers.registerRenderers(event);
        event.registerEntityRenderer(ModEntities.WILD_BOAR.get(), WildBoarRenderer::new);
        event.registerEntityRenderer(ModEntities.DEER.get(), DeerRenderer::new);
        event.registerEntityRenderer(ModEntities.GOOSE.get(), GooseRenderer::new);
        event.registerEntityRenderer(ModEntities.SEAT.get(), NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.WILL_O_WISP.get(), WillOWispRenderer::new);
        event.registerEntityRenderer(ModEntities.FAE_WISP.get(), context -> new WillOWispRenderer(context, WillOWispRenderer.FAE_TEXTURE));
        event.registerEntityRenderer(ModEntities.FAIRY.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.fae.FairyRenderer::new);
        event.registerEntityRenderer(ModEntities.MUSHROOMLING.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.MushroomlingRenderer::new);
        event.registerEntityRenderer(ModEntities.THORN_WIGHT.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.ThornWightRenderer::new);
        event.registerEntityRenderer(ModEntities.THORN.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.ThornProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.MOTH_QUEEN.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.MothQueenRenderer::new);
        event.registerEntityRenderer(ModEntities.MOON_MOTH.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.MoonMothRenderer::new);
        event.registerEntityRenderer(ModEntities.SEA_WITCH.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.sea.SeaWitchRenderer::new);
        event.registerEntityRenderer(ModEntities.SOUL_SHEPHERD.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.shadow.SoulShepherdRenderer::new);
        event.registerEntityRenderer(ModEntities.SOUL_WISP.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.shadow.SoulWispRenderer::new);
        event.registerEntityRenderer(ModEntities.STAR_WEAVER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.voidrealm.StarWeaverRenderer::new);
        event.registerEntityRenderer(ModEntities.HOUR_WARDEN.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.abyss.HourWardenRenderer::new);
        event.registerEntityRenderer(ModEntities.CLOCK_GEAR.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.abyss.ClockGearRenderer::new);
        event.registerEntityRenderer(ModEntities.CLOCK_PENDULUM.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.abyss.ClockPendulumRenderer::new);
        event.registerEntityRenderer(ModEntities.STAR_SPIDERLING.get(), context ->
                new io.github.sirschrolli.kingdomsatwar.client.renderer.spider.BeastSpiderRenderer<io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarSpiderlingEntity>(
                        context, "sternling", 0.6f, 0.62f, mob -> "sternling", null));
        event.registerEntityRenderer(ModEntities.STAR_WEB_SHOT.get(), context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context, 1.4f, true));
        event.registerEntityRenderer(ModEntities.STAR_ARROW.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.voidrealm.StarArrowRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.HeroArms.DRAGON_ARROW.get(), io.github.sirschrolli.kingdomsatwar.client.arms.HeroArrowRenderer::dragon);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.HeroArms.DART.get(), io.github.sirschrolli.kingdomsatwar.client.arms.HeroArrowRenderer::dart);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.HeroArms.ARMOR_DEBRIS.get(), io.github.sirschrolli.kingdomsatwar.client.arms.DebrisRenderer::new);
        event.registerEntityRenderer(ModEntities.INK_BOLT.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.sea.InkBoltRenderer::new);
        event.registerEntityRenderer(ModEntities.STONE_KEEPER.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.StoneKeeperRenderer::new);
        event.registerEntityRenderer(ModEntities.KEEPER_BOULDER.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.KeeperBoulderRenderer::new);
        event.registerEntityRenderer(ModEntities.GLUTSCHMIED.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.nether.GlutschmiedRenderer::new);
        event.registerEntityRenderer(ModEntities.GLUTKLUMPEN.get(),
                context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context, 1.6f, true));
        event.registerEntityRenderer(ModEntities.IGNARA.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.nether.IgnaraRenderer::new);
        event.registerEntityRenderer(ModEntities.OPAL_SHARD.get(),
                context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context, 1.3f, true));
        event.registerEntityRenderer(ModEntities.MISS_MYSTIK.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.MissMystikRenderer::new);
        event.registerEntityRenderer(ModEntities.MYSTIK_IMAGE.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.MystikImageRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGIC_CARD.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.MagicCardRenderer::new);
        event.registerEntityRenderer(ModEntities.LIGHT_DOVE.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.LightDoveRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGIC_HAT.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.MagicHatRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGIC_SWORD.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.fae.MagicSwordRenderer::new);
        event.registerEntityRenderer(ModEntities.ANNI_TROLL.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.glitch.AnniTrollRenderer::new);
        event.registerEntityRenderer(ModEntities.GLITCH_CLONE.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.glitch.GlitchCloneRenderer::new);
        event.registerEntityRenderer(ModEntities.PIXEL_CUBE.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.glitch.PixelCubeRenderer::new);
        event.registerEntityRenderer(ModEntities.MISSING_ZONE.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.glitch.MissingZoneRenderer::new);
        event.registerEntityRenderer(ModEntities.SCANLINE.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.glitch.ScanlineRenderer::new);
        event.registerEntityRenderer(ModEntities.AFTERIMAGE.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.glitch.AfterimageRenderer::new);
        event.registerEntityRenderer(ModEntities.ASTERIA.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.end.AsteriaRenderer::new);
        event.registerEntityRenderer(ModEntities.STARFALL.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.end.StarfallRenderer::new);
        event.registerEntityRenderer(ModEntities.COMET_LANCE.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.end.CometLanceRenderer::new);
        event.registerEntityRenderer(ModEntities.CAVE_TROLL.get(), CaveTrollRenderer::new);
        // die Mini-Bosse der Hallen der Tiefe (1.15)
        event.registerEntityRenderer(ModEntities.BROOD_MOTHER.get(), context ->
                new io.github.sirschrolli.kingdomsatwar.client.renderer.spider.SpiderBossRenderer<io.github.sirschrolli.kingdomsatwar.entity.miniboss.BroodMotherEntity>(
                        context, "brutmutter", 0.8f, 0.92f));
        event.registerEntityRenderer(ModEntities.CRYPT_KING.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.miniboss.CryptKingRenderer::new);
        event.registerEntityRenderer(ModEntities.RUNE_WARDEN.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.miniboss.RuneWardenRenderer::new);
        event.registerEntityRenderer(ModEntities.TROLL_FATHER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.miniboss.TrollFatherRenderer::new);
        event.registerEntityRenderer(ModEntities.MINOTAUR.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.miniboss.MinotaurRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Foes.NECROMANCER.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.miniboss.NecromancerRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Foes.CYCLOPS.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.miniboss.CyclopsRenderer::new);
        // die Wilde Jagd (3.5.2): der Jäger etwas größer als seine Reiter
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Foes.WILD_HUNTSMAN.get(),
                context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.hunt.WildHuntRenderer<>(context, "huntsman", 1.15f));
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Foes.GHOST_RIDER.get(),
                context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.hunt.WildHuntRenderer<>(context, "rider", 1.0f));
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Foes.GHOST_HOUND.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.hunt.GhostHoundRenderer::new);
        // das Spiegelbild (3.2.2)
        event.registerEntityRenderer(ModEntities.MIRROR_IMAGE.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.mirror.MirrorImageRenderer::new);
        event.registerEntityRenderer(ModEntities.TROLL_BOULDER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.miniboss.TrollBoulderRenderer::new);
        // die Mini-Bosse der Dimensionen (2.0): vorhandene Gestalten in eigenen Bildern
        event.registerEntityRenderer(ModEntities.GORRAK.get(), context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.nether.BorstlingRenderer(context,
                io.github.sirschrolli.kingdomsatwar.client.renderer.nether.NetherRenderers.BORSTLING, net.minecraft.client.model.geom.ModelLayers.PIGLIN_BRUTE_ARMOR,
                net.minecraft.client.model.geom.ModelLayers.PIGLIN_BRUTE_ARMOR));
        event.registerEntityRenderer(ModEntities.CHORUS_WARDEN.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.miniboss.ChorusWardenRenderer::new);
        event.registerEntityRenderer(ModEntities.SHADOW_ARCHIVIST.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.umbrer.UmbrerRenderer<io.github.sirschrolli.kingdomsatwar.entity.miniboss.ShadowArchivistEntity>::new);
        event.registerEntityRenderer(ModEntities.VOID_KEEPER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.voidrealm.DistortlingRenderer::new);
        event.registerEntityRenderer(ModEntities.CHAIN_LORD.get(), context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.monster.BonesRenderer<io.github.sirschrolli.kingdomsatwar.entity.miniboss.ChainLordEntity>(
                context, new String[] {"kettenfuerst"}, lord -> 0));
        event.registerEntityRenderer(ModEntities.GHOST_CAPTAIN.get(), context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.monster.RevenantRenderer<io.github.sirschrolli.kingdomsatwar.entity.miniboss.GhostCaptainEntity>(
                context, new String[] {"drowned_kapitaen"}, captain -> 0, 1.0f, true, null));
        event.registerEntityRenderer(ModEntities.THORN_QUEEN.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.fae.ThornWightRenderer::new);
        event.registerEntityRenderer(ModEntities.LINDWORM.get(), LindwormRenderer::new);
        event.registerEntityRenderer(ModEntities.WEREWOLF.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.monster.WerewolfRenderer::new);
        event.registerEntityRenderer(ModEntities.VAMPIRE.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.monster.VampireRenderer::new);
        event.registerEntityRenderer(ModEntities.MIRE_SHAMBLER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.monster.MireShamblerRenderer::new);
        event.registerEntityRenderer(ModEntities.EMBER_WYRM.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.monster.EmberWyrmRenderer::new);
        event.registerEntityRenderer(ModEntities.ASH_WRAITH.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.monster.AshWraithRenderer::new);
        event.registerEntityRenderer(ModEntities.SOUL_HERON.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.monster.SoulHeronRenderer::new);
        event.registerEntityRenderer(ModEntities.NIGHT_RAM.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.monster.NightRamRenderer::new);
        event.registerEntityRenderer(ModEntities.RIFT_HOUND.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.monster.RiftHoundRenderer::new);
        event.registerEntityRenderer(ModEntities.CHORUS_MAW.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ChorusMawRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.SNOW_LEOPARD.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.biome.SnowLeopardRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.PRIMEVAL_ELK.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.biome.PrimevalElkRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.STORM_GULL.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.biome.StormGullRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.GRIFFIN.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.biome.GriffinRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.EMBER_SALAMANDER.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.biome.EmberSalamanderRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.MIRE_SNAPPER.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.biome.MireSnapperRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.FLAMINGO.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.biome.FlamingoRenderer::new);
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.BUTTERFLY.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.biome.ButterflyRenderer::new);
        // die neuen Begleiter (2.5.4): Kolkrabe und Nebelkrähe, Uhu und Schneeeule
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.RAVEN.get(),
                context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.biome.CompanionBirdRenderer<>(context,
                        new io.github.sirschrolli.kingdomsatwar.client.renderer.biome.RavenModel(context.bakeLayer(ModModelLayers.RAVEN)), 0.3f,
                        KingdomsAtWar.id("textures/entity/raven/raven.png"), KingdomsAtWar.id("textures/entity/raven/hooded_crow.png")));
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.OWL.get(),
                context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.biome.CompanionBirdRenderer<>(context,
                        new io.github.sirschrolli.kingdomsatwar.client.renderer.biome.OwlModel(context.bakeLayer(ModModelLayers.OWL)), 0.35f,
                        KingdomsAtWar.id("textures/entity/owl/eagle_owl.png"), KingdomsAtWar.id("textures/entity/owl/snowy_owl.png")));
        event.registerEntityRenderer(ModEntities.MONSTER_SHOT.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.monster.MonsterShotRenderer::new);
        // Drachen-Bosse (Modell in Grundgröße, im Spiel ×2,1)
        event.registerEntityRenderer(ModEntities.PYRRHON.get(), context -> new BossDragonRenderer<>(context, "pyrrhon", () -> new DragonMotion(5, 8, true, 32.0f), 2.1f, 4.5f));
        event.registerEntityRenderer(ModEntities.GLACIARA.get(), context -> new BossDragonRenderer<>(context, "glaciara", () -> new GlaciaraMotion(5, 8, true, 30.0f), 2.1f, 4.0f));
        event.registerEntityRenderer(ModEntities.VERDANTIS.get(), context -> new BossDragonRenderer<>(context, "verdantis", () -> new VerdantisMotion(5, 8, true, 33.0f), 2.0f, 4.8f));
        event.registerEntityRenderer(ModEntities.TERRAGON.get(), context -> new BossDragonRenderer<>(context, "terragon", () -> new TerragonMotion(5, 8, true, 31.0f), 2.2f, 5.0f));
        event.registerEntityRenderer(ModEntities.VOLTARION.get(), context -> new BossDragonRenderer<>(context, "voltarion", () -> new VoltarionMotion(5, 8, false, 34.0f), 2.1f, 4.2f));
        event.registerEntityRenderer(ModEntities.THALASSA.get(), context -> new BossDragonRenderer<>(context, "thalassa", () -> new ThalassaMotion(5, 16, true, 10.0f), 2.6f, 4.5f));
        event.registerEntityRenderer(ModEntities.NYXAR.get(), context -> new BossDragonRenderer<>(context, "nyxar", () -> new NyxarMotion(5, 8, true, 32.0f), 2.3f, 5.0f));
        event.registerEntityRenderer(ModEntities.VINELING.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.creature.VinelingRenderer::new);
        event.registerEntityRenderer(ModEntities.BOSS_PROJECTILE.get(), BossProjectileRenderer::new);
        // der geworfene Dreizack fliegt schnurgerade mit den Zinken voran (statt der nachhinkenden Drehung von Minecraft)
        event.registerEntityRenderer(net.minecraft.world.entity.EntityTypes.TRIDENT,
                io.github.sirschrolli.kingdomsatwar.client.renderer.StraightTridentRenderer::new);
        event.registerEntityRenderer(ModEntities.SKY_BOLT.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.sky.SkyBoltRenderer::new);
        event.registerEntityRenderer(ModEntities.SEAL_BREAK.get(), io.github.sirschrolli.kingdomsatwar.client.story.SealBreakRenderer::new);
        event.registerEntityRenderer(ModEntities.INTRO_VISION.get(), io.github.sirschrolli.kingdomsatwar.client.intro.IntroVisionRenderer::new);
        // Kreaturen der Schattenwelt
        event.registerEntityRenderer(ModEntities.SHADE_STALKER.get(), ShadeStalkerRenderer::new);
        event.registerEntityRenderer(ModEntities.CRYSTAL_CRAWLER.get(), CrystalCrawlerRenderer::new);
        event.registerEntityRenderer(ModEntities.NIGHT_WING.get(), NightWingRenderer::new);
        event.registerEntityRenderer(ModEntities.MOON_STAG.get(), MoonStagRenderer::new);
        event.registerEntityRenderer(ModEntities.GLIMMER_MOTH.get(), GlimmerMothRenderer::new);
        // Wesen der Leere
        event.registerEntityRenderer(ModEntities.VOID_MAW.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.voidrealm.VoidMawRenderer::new);
        event.registerEntityRenderer(ModEntities.SHARD_WARDEN.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.voidrealm.ShardWardenRenderer::new);
        event.registerEntityRenderer(ModEntities.DISTORTLING.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.voidrealm.DistortlingRenderer::new);
        event.registerEntityRenderer(ModEntities.STAR_RAY.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.voidrealm.StarRayRenderer::new);
        event.registerEntityRenderer(ModEntities.WARDEN_SHARD.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.voidrealm.WardenShardRenderer::new);
        event.registerEntityRenderer(ModEntities.SHATTERED_KING.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.voidrealm.ShatteredKingRenderer::new);
        event.registerEntityRenderer(ModEntities.WORLD_EATER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.abyss.WorldEaterRenderer::new);
        event.registerEntityRenderer(ModEntities.WORLD_CHUNK.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.abyss.WorldChunkRenderer::new);
        event.registerBlockEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.WORLD_EATER_TROPHY_ENTITY.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.abyss.WorldEaterTrophyRenderer::new);
        // seit 3.2.5: die Trophäen der Endgegner der Dungeons
        event.registerBlockEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.TROPHY_ENTITY.get(),
                io.github.sirschrolli.kingdomsatwar.client.dungeon.DungeonTrophyRenderer::new);
        event.registerBlockEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.SEAL_SHARD_ENTITY.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.abyss.SealShardRenderer::new);
        // seit 3.0.1: die Wappen auf den Grenzsteinen
        event.registerBlockEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Borders.BORDER_STONE_ENTITY.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.BorderStoneRenderer::new);
        event.registerBlockEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Honour.MEMORIAL_TABLET_ENTITY.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.MemorialTabletRenderer::new);
        event.registerEntityRenderer(ModEntities.MANTA_RAY.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.sea.MantaRayRenderer::new);
        io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleEntity.show = new io.github.sirschrolli.kingdomsatwar.client.sea.WhaleSpray();
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.DeepFish.GULPER.get(),
                context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.sea.DeepFishRenderer<>(context, "schlinger", 1.6f));
        event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.DeepFish.STORM_EEL.get(),
                context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.sea.DeepFishRenderer<>(context, "blitzaal", 0.6f));
        for (var kind : io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleKind.values()) {
            event.registerEntityRenderer(io.github.sirschrolli.kingdomsatwar.registry.Whales.type(kind),
                    context -> new io.github.sirschrolli.kingdomsatwar.client.renderer.sea.WhaleRenderer(context, kind));
        }
        event.registerEntityRenderer(ModEntities.GLOW_JELLYFISH.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.sea.GlowJellyfishRenderer::new);
        event.registerEntityRenderer(ModEntities.SHARK.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.sea.SharkRenderer::new);
        event.registerEntityRenderer(ModEntities.ANGLERFISH.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.sea.AnglerfishRenderer::new);
        event.registerEntityRenderer(ModEntities.GIANT_CRAB.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.sea.GiantCrabRenderer::new);
        event.registerEntityRenderer(ModEntities.REEF_COLOSSUS.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.sea.ReefColossusRenderer::new);
        event.registerEntityRenderer(ModEntities.KRAKEN.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.sea.KrakenRenderer::new);
        event.registerEntityRenderer(ModEntities.KRAKEN_TENTACLE.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.sea.KrakenTentacleRenderer::new);
        // die Umbrer
        event.registerEntityRenderer(ModEntities.UMBRER.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.umbrer.UmbrerRenderer<io.github.sirschrolli.kingdomsatwar.entity.umbrer.UmbrerEntity>::new);
        event.registerEntityRenderer(ModEntities.UMBRER_GUARD.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.umbrer.UmbrerRenderer<io.github.sirschrolli.kingdomsatwar.entity.umbrer.UmbrerGuardEntity>::new);
        // das Meervolk (seit 0.93)
        event.registerEntityRenderer(ModEntities.MERMAID.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.merfolk.MermaidRenderer<io.github.sirschrolli.kingdomsatwar.entity.merfolk.MermaidEntity>::new);
        event.registerEntityRenderer(ModEntities.TRITON.get(),
                io.github.sirschrolli.kingdomsatwar.client.renderer.merfolk.MermaidRenderer<io.github.sirschrolli.kingdomsatwar.entity.merfolk.TritonEntity>::new);
    }

    @SubscribeEvent
    static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.BOSS_FLAME.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.FLAME, 3));
        event.registerSpriteSet(ModParticles.BOLT_FLAME.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.BOLT, 3));
        event.registerSpriteSet(ModParticles.BOSS_FROST.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.FROST, 3));
        event.registerSpriteSet(ModParticles.BOSS_SPARK.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.SPARK));
        event.registerSpriteSet(ModParticles.BOSS_SPORE.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.SPORE, 3));
        event.registerSpriteSet(ModParticles.BOSS_DUST.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.DUST, 3));
        event.registerSpriteSet(ModParticles.BOSS_WATER.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.WATER, 3));
        event.registerSpriteSet(ModParticles.BOSS_SHADOW.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.SHADOW, 3));
        event.registerSpriteSet(ModParticles.PAT_HAND.get(), io.github.sirschrolli.kingdomsatwar.client.hero.PatHandParticle.Provider::new);
        event.registerSpriteSet(ModParticles.VENT_SMOKE.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.VENT_SMOKE));
        event.registerSpriteSet(ModParticles.SEA_GLOW.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.SEA_GLOW));
        event.registerSpriteSet(ModParticles.FAE_SPARK.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.FAE_SPARK));
        event.registerSpriteSet(ModParticles.CONFETTI.get(), io.github.sirschrolli.kingdomsatwar.client.fae.ConfettiParticle.Provider::new);
        event.registerSpriteSet(ModParticles.GLITCH_PIXEL.get(), io.github.sirschrolli.kingdomsatwar.client.glitch.GlitchPixelParticle.Provider::new);
        event.registerSpriteSet(ModParticles.DIVINE_SPARK.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.DIVINE_SPARK));
        event.registerSpriteSet(ModParticles.DIVINE_FEATHER.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.DIVINE_FEATHER));
        // seit 3.3.8: der Sandsturm – treibende Körner und blasse Schwaden
        event.registerSpriteSet(ModParticles.SAND_GRAIN.get(), sprites -> new io.github.sirschrolli.kingdomsatwar.client.sandstorm.SandParticle.Provider(sprites, false));
        event.registerSpriteSet(ModParticles.SAND_CLOUD.get(), sprites -> new io.github.sirschrolli.kingdomsatwar.client.sandstorm.SandParticle.Provider(sprites, true));
        // seit 3.4.3: der Schneesturm – vorbeischießende Flocken und Wolken aus Schneestaub
        event.registerSpriteSet(ModParticles.SNOW_FLURRY.get(), sprites -> new io.github.sirschrolli.kingdomsatwar.client.snowstorm.SnowParticle.Provider(sprites, false));
        event.registerSpriteSet(ModParticles.SNOW_DRIFT.get(), sprites -> new io.github.sirschrolli.kingdomsatwar.client.snowstorm.SnowParticle.Provider(sprites, true));
        // seit 3.5.0: das grüne Totenfeuer des Nekromanten
        event.registerSpriteSet(ModParticles.NECRO_FLAME.get(), sprites -> new BossParticle.Provider(sprites, BossParticle.NECRO_FLAME));
        // seit 2.0: die Zeichen über den Köpfen der klügeren Monster
        event.registerSpriteSet(ModParticles.SLEEP_Z.get(), io.github.sirschrolli.kingdomsatwar.client.arms.SleepParticle.Provider::new);
        // seit 2.0, Teil 10: Feuer, Rauch und Staub der Kanonen und Pulverfässer
        event.registerSpriteSet(ModParticles.BLAST_FIRE.get(), sprites -> new BlastParticle.Provider(sprites, BlastParticle.Kind.FIRE));
        event.registerSpriteSet(ModParticles.POWDER_SMOKE.get(), sprites -> new BlastParticle.Provider(sprites, BlastParticle.Kind.POWDER));
        event.registerSpriteSet(ModParticles.SOOT_SMOKE.get(), sprites -> new BlastParticle.Provider(sprites, BlastParticle.Kind.SOOT));
        event.registerSpriteSet(ModParticles.STONE_DUST.get(), sprites -> new BlastParticle.Provider(sprites, BlastParticle.Kind.DUST));
        event.registerSpriteSet(ModParticles.BLAST_FLASH.get(), sprites -> new BlastParticle.Provider(sprites, BlastParticle.Kind.FLASH));
        event.registerSpriteSet(ModParticles.BLAST_EMBER.get(), sprites -> new BlastParticle.Provider(sprites, BlastParticle.Kind.EMBER));
        event.registerSpriteSet(ModParticles.SEA_SPRAY.get(), sprites -> new SeaParticle.Provider(sprites, SeaParticle.Kind.SPRAY));
        event.registerSpriteSet(ModParticles.SEA_MIST.get(), sprites -> new SeaParticle.Provider(sprites, SeaParticle.Kind.MIST));
        event.registerSpriteSet(ModParticles.SEA_FOAM.get(), sprites -> new SeaParticle.Provider(sprites, SeaParticle.Kind.FOAM));
        event.registerSpriteSet(ModParticles.SEA_DROP.get(), sprites -> new SeaParticle.Provider(sprites, SeaParticle.Kind.DROP));
        event.registerSpriteSet(ModParticles.MARINE_SNOW.get(), io.github.sirschrolli.kingdomsatwar.client.sea.MarineSnow.Provider::new);
        event.registerSpriteSet(ModParticles.SIGN_WONDER.get(), io.github.sirschrolli.kingdomsatwar.client.mind.SignParticle.Provider::new);
        event.registerSpriteSet(ModParticles.SIGN_ALERT.get(), io.github.sirschrolli.kingdomsatwar.client.mind.SignParticle.Provider::new);
        event.registerSpriteSet(ModParticles.SIGN_LEARNED.get(), io.github.sirschrolli.kingdomsatwar.client.mind.SignParticle.Provider::new);
    }
}
