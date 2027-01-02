package io.github.sirschrolli.kingdomsatwar;

import com.mojang.logging.LogUtils;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.gametest.ModGameTests;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModCreativeTabs;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.worldgen.ModFeatureTypes;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;

/**
 * Hauptklasse der Mod "Kingdoms at War".
 *
 * <p>Die Mod vereint die Systeme aus dem Konzept:
 * <ul>
 *     <li><b>Kingdoms at War</b> – Baublöcke, Landwirtschaft und (später) Armeen und Belagerung</li>
 *     <li><b>Dragon Warfare</b> – Drachenerze, Dracheneier und (später) die Drachen selbst</li>
 *     <li><b>Dragon Architect</b> – (später) Bauvorlagen scannen und von NPCs bauen lassen</li>
 * </ul>
 */
@Mod(KingdomsAtWar.MODID)
public final class KingdomsAtWar {
    public static final String MODID = "kingdomsatwar";
    public static final Logger LOGGER = LogUtils.getLogger();

    public KingdomsAtWar(IEventBus modBus, ModContainer container) {
        // Kingdoms at War wird allein gespielt: fremde Mods brechen den Start ab
        io.github.sirschrolli.kingdomsatwar.rules.ModGuard.check(container);
        ModSounds.SOUNDS.register(modBus);
        io.github.sirschrolli.kingdomsatwar.registry.AmbientSounds.SOUNDS.register(modBus);
        ModAttachments.ATTACHMENTS.register(modBus);
        io.github.sirschrolli.kingdomsatwar.rules.WorldModes.GAME_RULES.register(modBus);   // seit 2.0: der Vampir-Modus
        io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.init();
        io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.init();
        io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.init();
        io.github.sirschrolli.kingdomsatwar.registry.SoulShepherd.init();
        io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.init();
        io.github.sirschrolli.kingdomsatwar.registry.VoidGear.init();
        io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.init();
        io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.init();
        io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.init();
        io.github.sirschrolli.kingdomsatwar.registry.Minerals.init();   // seit 2.0: Mithril, Steinsalz, Rosenquarz, Seesilber, Chaoseisen
        io.github.sirschrolli.kingdomsatwar.registry.Backpacks.init();  // seit 2.0: der Rucksack
        io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.init();  // seit 2.0: Enderholz, Moos und Pflanzen der End-Biome
        io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems.init();  // seit 2.0: Ringe, Amulette, Armreife, Gürtel
        io.github.sirschrolli.kingdomsatwar.registry.ClockTower.init();   // seit 1.1: der Uhrturm und der Stundenwächter
        io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.init();
        io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks.init();       // seit 2.0: der Grund des tiefen Urmeers
        io.github.sirschrolli.kingdomsatwar.registry.SeaWoods.init();
        io.github.sirschrolli.kingdomsatwar.registry.SeaGear.init();
        io.github.sirschrolli.kingdomsatwar.registry.SeaWitch.init();
        io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.init();
        io.github.sirschrolli.kingdomsatwar.registry.FaeGear.init();
        io.github.sirschrolli.kingdomsatwar.registry.ForgeBlocks.init();
        io.github.sirschrolli.kingdomsatwar.registry.FlameGear.init();   // seit 1.1.6: Feueropal und die Rüstung der Glutwandler
        io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.init();   // seit 1.4: Phasit und die Rüstung der Leerwandler
        io.github.sirschrolli.kingdomsatwar.registry.EchoGear.init();    // seit 1.6: Hallkristall und die Rüstung der Lauscher
        io.github.sirschrolli.kingdomsatwar.registry.CathedralGear.init();   // seit 1.7: Orgelpult, Stimmgabel, Sordin
        io.github.sirschrolli.kingdomsatwar.registry.CastleGear.init();      // seit 1.8: Rabenbanner, Morgenstern, Raubritter
        io.github.sirschrolli.kingdomsatwar.registry.DeepLairs.init();       // seit 1.15: die Mini-Bosse der Hallen der Tiefe
        io.github.sirschrolli.kingdomsatwar.registry.RealmLairs.init();      // seit 2.0: die Mini-Bosse der Dimensionen
        io.github.sirschrolli.kingdomsatwar.registry.RealmEggs.init();       // seit 2.0: Eier für die Truppen der Reiche
        io.github.sirschrolli.kingdomsatwar.registry.Cuisine.init();         // seit 1.16: die Küche der Welten
        io.github.sirschrolli.kingdomsatwar.registry.Brewery.init();         // seit 2.2: Brauerei und Brennerei
        io.github.sirschrolli.kingdomsatwar.registry.Pantry.init();          // seit 2.2: Räucherei und Vorrat
        io.github.sirschrolli.kingdomsatwar.registry.Smithing.init();        // seit 2.2: Schmieden im Takt
        io.github.sirschrolli.kingdomsatwar.registry.Tailoring.init();       // seit 2.2: Schneiderei
        io.github.sirschrolli.kingdomsatwar.registry.Glassworks.init();      // seit 3.2.14: Glasbläserei
        io.github.sirschrolli.kingdomsatwar.registry.TempleGear.init();      // seit 3.3.0: Fallentempel
        io.github.sirschrolli.kingdomsatwar.registry.NestGear.init();        // seit 3.3.4: Spinnennest
        io.github.sirschrolli.kingdomsatwar.registry.FungalGear.init();      // seit 3.3.5: Pilzhöhlen
        io.github.sirschrolli.kingdomsatwar.registry.ClockworkGear.init();   // seit 3.3.6: Uhrwerk
        io.github.sirschrolli.kingdomsatwar.registry.Archaeology.init();     // seit 3.3.9: Archäologie
        io.github.sirschrolli.kingdomsatwar.registry.Expeditions.init();     // seit 3.3.10: die verschollene Expedition
        io.github.sirschrolli.kingdomsatwar.registry.Ghosts.init();          // seit 3.3.11: das Geisterdorf
        io.github.sirschrolli.kingdomsatwar.registry.Legends.init();         // seit 3.4: die neuen Wesen
        io.github.sirschrolli.kingdomsatwar.registry.Foes.init();            // seit 3.5: die neuen Gegner
        io.github.sirschrolli.kingdomsatwar.registry.Trade.init();           // seit 2.3: Handel
        io.github.sirschrolli.kingdomsatwar.registry.Bounty.init();          // seit 2.3.2: Gesuchte Banditen
        io.github.sirschrolli.kingdomsatwar.registry.Riddles.init();         // seit 2.6.0: Rätsel-Schatzsuche
        io.github.sirschrolli.kingdomsatwar.registry.Borders.init();         // seit 3.0.1: Land und Grenzen
        io.github.sirschrolli.kingdomsatwar.registry.Envoys.init();          // seit 3.0.2: Verhandeln
        io.github.sirschrolli.kingdomsatwar.registry.RulerEntities.init();   // seit 2.0: Morwens Raben und ihre geworfene Sense
        io.github.sirschrolli.kingdomsatwar.registry.TroopEntities.init();   // seit 2.0: Feuertöpfe und Setzschilde
        io.github.sirschrolli.kingdomsatwar.registry.ZombieEntities.init();   // seit 2.0: abgefallene Glieder, Galle und Hände aus dem Boden
        io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities.init();  // seit 2.0: was die Kriecher werfen und zurücklassen
        io.github.sirschrolli.kingdomsatwar.registry.SpiderEntities.init();   // seit 2.0: Netze, Fangbälle, die Brut der Wolfsspinne
        io.github.sirschrolli.kingdomsatwar.registry.HeroArms.init();         // seit 2.0: Rapier, Kampfstab, Blasrohr, Donnerbüchse, Drachenknochen
        io.github.sirschrolli.kingdomsatwar.registry.Whales.init();           // seit 2.0: die Wale
        io.github.sirschrolli.kingdomsatwar.registry.DeepFish.init();         // seit 2.0: Tiefenschlinger und Blitzaal
        io.github.sirschrolli.kingdomsatwar.registry.Iridia.init();           // seit 2.0: der Schmetterlings-Boss
        io.github.sirschrolli.kingdomsatwar.registry.Tourneys.init();        // seit 3.0.5: Ritterturniere
        io.github.sirschrolli.kingdomsatwar.registry.Camps.init();           // seit 3.0.6: Heerlager
        io.github.sirschrolli.kingdomsatwar.registry.Warfields.init();       // seit 2.0, Teil 10: was von Feldschlachten bleibt
        io.github.sirschrolli.kingdomsatwar.registry.Honour.init();          // seit 2.0, Teil 10: Orden und Ehrenmal
        io.github.sirschrolli.kingdomsatwar.registry.Uprooted.init();        // seit 2.0, Teil 10: Flüchtlinge
        io.github.sirschrolli.kingdomsatwar.registry.Courtiers.init();       // seit 2.0: Audienz, Gericht und Herold
        io.github.sirschrolli.kingdomsatwar.registry.Fairground.init();      // seit 2.0: Dorffest mit Tanz und Spielen
        io.github.sirschrolli.kingdomsatwar.registry.Crowning.init();        // seit 2.0: die Große Krönung
        io.github.sirschrolli.kingdomsatwar.registry.Embassy.init();         // seit 2.0: Geschenke, Gesandtschaften und Mündel
        io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild.init();     // seit 2.0: die Diebesgilde „Die Elstern“
        io.github.sirschrolli.kingdomsatwar.registry.ArenaGames.init();      // seit 2.0: die Spiele in der Großen Arena
        io.github.sirschrolli.kingdomsatwar.registry.HangingGardens.init();  // seit 2.0: die Hängenden Gärten
        io.github.sirschrolli.kingdomsatwar.registry.Gardens.init();         // seit 3.2.1: Gärten und Statuen
        io.github.sirschrolli.kingdomsatwar.registry.Mirrors.init();         // seit 3.2.2: die Spiegelwelt
        io.github.sirschrolli.kingdomsatwar.registry.Secrets.init();         // seit 3.2.3: Geheimgänge
        io.github.sirschrolli.kingdomsatwar.registry.Jails.init();           // seit 3.2.4: Kerker und Lösegeld
        io.github.sirschrolli.kingdomsatwar.registry.Locks.init();           // seit 1.1: Leeres verzaubertes Buch, Fassschloss
        io.github.sirschrolli.kingdomsatwar.registry.Dungeons.init();        // seit 3.2.5: Dungeons
        io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.init();   // seit 3.2.5: die Beute der Dungeons
        io.github.sirschrolli.kingdomsatwar.registry.DungeonMonsters.init(); // seit 3.2.11: die Gegner der Dungeons (Spawn-Eier)
        io.github.sirschrolli.kingdomsatwar.registry.Inns.init();            // seit 3.2.6: die Herberge
        io.github.sirschrolli.kingdomsatwar.registry.Adventures.init();      // seit 3.1.0: Questreihen
        io.github.sirschrolli.kingdomsatwar.registry.Sky.init();             // seit 2.4.0: Himmel und Jahreszeiten
        io.github.sirschrolli.kingdomsatwar.registry.Knights.init();         // seit 2.5.0: Ritter und Reiter
        io.github.sirschrolli.kingdomsatwar.registry.ArenaGear.init();       // seit 1.9: Arenasiegel, Sturmdreizack, Wurfnetz, Ventor
        io.github.sirschrolli.kingdomsatwar.registry.SerpentGear.init();     // seit 1.10: Schlangenaltar, Schlangenzahn, Quetzalfedern
        io.github.sirschrolli.kingdomsatwar.registry.PhaseSanctuary.init();   // seit 1.5: Leerenthron, Phasenklinge, Phasmor
        io.github.sirschrolli.kingdomsatwar.registry.FlameSanctuary.init();   // seit 1.2: das Flammenheiligtum und Ignara
        io.github.sirschrolli.kingdomsatwar.registry.MonsterGear.init();
        io.github.sirschrolli.kingdomsatwar.registry.Armory.init();
        io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts.init();
        io.github.sirschrolli.kingdomsatwar.registry.StarBlocks.init();
        io.github.sirschrolli.kingdomsatwar.registry.MystikBlocks.init();
        io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.init();
        io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks.init();
        io.github.sirschrolli.kingdomsatwar.registry.FishingItems.init();
        io.github.sirschrolli.kingdomsatwar.registry.RelicItems.init();
        io.github.sirschrolli.kingdomsatwar.registry.Runes.init();           // seit 3.6.0: die Runenschmiede
        io.github.sirschrolli.kingdomsatwar.registry.Fortune.init();         // seit 3.6.1: die Wahrsagerin
        io.github.sirschrolli.kingdomsatwar.registry.Cursed.init();          // seit 3.6.3: verfluchte Gegenstände und der Priester
        io.github.sirschrolli.kingdomsatwar.registry.Starlore.init();        // seit 3.6.4: Sternbilder und die Sternkarte
        io.github.sirschrolli.kingdomsatwar.registry.Volcanic.init();        // seit 3.7.1: Vulkanausbruch, Asche und Lavabombe
        io.github.sirschrolli.kingdomsatwar.registry.DragonWilds.init();     // 2.0: wilde Drachen, Münzhaufen
        io.github.sirschrolli.kingdomsatwar.registry.Wildfire.init();        // seit 3.7.4: Waldbrand, Waldfeuer und Brandboden
        io.github.sirschrolli.kingdomsatwar.registry.Fletching.init();       // seit 3.7.5: der Pfeilmacher und seine Pfeile
        io.github.sirschrolli.kingdomsatwar.registry.Trapping.init();        // seit 3.7.6: Schlingen, Kastenfallen und Fuchsfelle
        io.github.sirschrolli.kingdomsatwar.registry.Angling.init();         // seit 3.7.8: die Angelpokale des Angelwettbewerbs
        io.github.sirschrolli.kingdomsatwar.registry.Kitchen.init();         // seit 1.0 Beta 9: die große Küche
        ModBlocks.BLOCKS.register(modBus);
        io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents.COMPONENTS.register(modBus);
        ModItems.ITEMS.register(modBus);
        io.github.sirschrolli.kingdomsatwar.registry.ModEffects.EFFECTS.register(modBus);
        io.github.sirschrolli.kingdomsatwar.registry.ModPotions.POTIONS.register(modBus);   // seit 2.0: eigene Tränke
        io.github.sirschrolli.kingdomsatwar.registry.RelicItems.CONSUME_EFFECTS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        io.github.sirschrolli.kingdomsatwar.registry.Dungeons.MAP_DECORATIONS.register(modBus);   // seit 3.2.9: das Zeichen der Dungeonkarten
        io.github.sirschrolli.kingdomsatwar.enchant.ModEnchantments.EFFECTS.register(modBus);
        io.github.sirschrolli.kingdomsatwar.registry.Locks.RECIPES.register(modBus);   // seit 1.1: Bücher abschreiben
        ModParticles.PARTICLE_TYPES.register(modBus);
        io.github.sirschrolli.kingdomsatwar.registry.ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        io.github.sirschrolli.kingdomsatwar.registry.Camps.POI_TYPES.register(modBus);   // seit 3.0.6: Zelte und Feldküchen
        io.github.sirschrolli.kingdomsatwar.registry.ModMenus.MENUS.register(modBus);
        io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures.PLACEMENTS.register(modBus);
        io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures.TYPES.register(modBus);
        io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures.PIECES.register(modBus);
        ModFeatureTypes.FEATURE_TYPES.register(modBus);
        ModFeatureTypes.PLACEMENT_TYPES.register(modBus);
        ModFeatureTypes.BIOME_SOURCES.register(modBus);
        ModFeatureTypes.BIOME_MODIFIERS.register(modBus);
        io.github.sirschrolli.kingdomsatwar.worldgen.tree.ModTrees.TRUNK_PLACERS.register(modBus);
        io.github.sirschrolli.kingdomsatwar.loot.ModLootModifiers.SERIALIZERS.register(modBus);
        io.github.sirschrolli.kingdomsatwar.loot.ModLootConditions.CONDITIONS.register(modBus);
        io.github.sirschrolli.kingdomsatwar.registry.Cursed.FUNCTIONS.register(modBus);   // seit 3.6.3: die Beutefunktion des Fluchs
        io.github.sirschrolli.kingdomsatwar.worldgen.tree.ModTrees.FOLIAGE_PLACERS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModGameTests.TEST_FUNCTIONS.register(modBus);

        io.github.sirschrolli.kingdomsatwar.gametest.BuilderSoak.init();   // nur mit -Dkingdomsatwar.soak: Dauerlauf für den Baumeister
        modBus.addListener(ModGameTests::registerTests);
        modBus.addListener(ModEntities::registerAttributes);
        modBus.addListener(ModEntities::registerSpawnPlacements);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts::registerAttributes);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.RulerEntities::registerAttributes);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts::registerSpawnPlacements);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.Legends::registerAttributes);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.Legends::registerSpawnPlacements);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.Foes::registerAttributes);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities::registerAttributes);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.SpiderEntities::registerAttributes);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.Whales::registerAttributes);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.DeepFish::registerAttributes);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.Iridia::registerAttributes);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.DeepFish::registerSpawnPlacements);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.Fortune::registerAttributes);
        modBus.addListener(io.github.sirschrolli.kingdomsatwar.registry.Cursed::registerAttributes);
        modBus.addListener(this::commonSetup);
        container.registerConfig(ModConfig.Type.CLIENT, ModClientConfig.SPEC);
        container.registerConfig(ModConfig.Type.SYNCED, ModServerConfig.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("Kingdoms at War geladen: {} Blöcke, {} Gegenstände",
                ModBlocks.BLOCKS.getEntries().size(), ModItems.ITEMS.getEntries().size());
        // seit 3.7.5: Spender schießen die Pfeile des Pfeilmachers
        event.enqueueWork(io.github.sirschrolli.kingdomsatwar.registry.Fletching::registerDispensers);
    }

    /** Erzeugt eine {@link Identifier} im Namensraum dieser Mod. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
