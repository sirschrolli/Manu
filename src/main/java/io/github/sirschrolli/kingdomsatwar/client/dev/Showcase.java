package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.army.WarTableScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.intro.IntroController;
import io.github.sirschrolli.kingdomsatwar.client.intro.IntroScreen;
import io.github.sirschrolli.kingdomsatwar.client.intro.IntroScript;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossAnims;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossAttack;
import io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModCreativeTabs;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Rotations;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Szenen für die automatischen Screenshots (siehe {@link ShowcaseRunner}).
 * Die Welt ist flach; die Bodenhöhe wird zu Beginn gemessen ({@link #ground}).
 */
final class Showcase {
    /** Erste freie Höhe über dem Boden. */
    static volatile int ground = Integer.MIN_VALUE;

    private Showcase() {}

    static void queue(String scenes, Deque<Step> steps) {
        steps.add(Step.once(minecraft -> minecraft.options.chatVisibility()
                .set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN)));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.server(level -> ground = level.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0)));
        steps.add(Step.until(() -> ground != Integer.MIN_VALUE, 200));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("gamerule advance_weather false"));
        steps.add(Step.command("gamerule spawn_mobs false"));
        steps.add(Step.command("gamerule send_command_feedback false"));
        // die Titelkarte des ersten Kapitels käme sonst mitten in die Bilder (die Szene "seal" zeigt Karten eigens)
        steps.add(Step.server(level -> level.players().forEach(player -> {
            var progress = io.github.sirschrolli.kingdomsatwar.story.Story.progress(player);
            progress.setLastCard(Math.max(progress.lastCard(), io.github.sirschrolli.kingdomsatwar.story.Story.current(player).ordinal()));
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.STORY, progress);
        })));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.story.ChapterCardOverlay.clear()));
        steps.add(Step.waitTicks(20));
        for (String scene : scenes.split(",")) {
            switch (scene.trim()) {
                case "umzug_terrain" -> MovedWorldShowcase.check(steps);   // (eine Welt aus einer früheren Fassung: tools/werkstatt/umzug)
                case "getuemmel" -> TurmoilShowcase.scene(steps);          // (jedes Wesen einmal wach vor der Kamera: wer wirft einen Fehler?)
                case "gastgeber" -> HostShowcase.scene(steps);             // (öffnet die Welt im Heimnetz, der Gast prüft)
                case "handprobe" -> TouchShowcase.scene(steps);            // (jeder Gegenstand benutzt, jeder Block angefasst)
                case "weltprobe_terrain" -> WorldProbeShowcase.worlds(steps);   // (Chunks in jeder Dimension, jedes Bauwerk einmal)
                case "befehlsprobe" -> WorldProbeShowcase.commands(steps); // (jeder Befehl unter /kaw einmal)
                case "bedrock" -> BedrockExport.export(steps, "");
                case "bedrock_modelle" -> BedrockExport.export(steps, "modelle");
                case "bedrock_werte" -> BedrockExport.export(steps, "werte");
                case "bedrock_bilder" -> BedrockScenes.export(steps);
                case "blocks" -> blocks(steps);
                case "ambience" -> AmbienceShowcase.listen(steps, "");
                case "klang11" -> AmbienceShowcase.roofs(steps);
                case "music" -> MusicShowcase.listen(steps);
                case "battlemusic" -> MusicShowcase.battle(steps);
                case "house" -> house(steps);
                case "samples" -> samples(steps);
                case "intro" -> intro(steps);
                case "cards" -> cards(steps);
                case "chronik" -> chronicle(steps);
                case "items" -> items(steps);
                case "dragons" -> dragons(steps);
                case "soldiers" -> soldiers(steps);
                case "ranks" -> ArmyShowcase.ranks(steps);
                case "eggs" -> eggs(steps);
                case "equipment" -> equipment(steps);
                case "armor" -> armor(steps);
                case "mobclose" -> mobClose(steps);
                case "creatures" -> creatures(steps);
                case "decor" -> decor(steps);
                case "farm" -> farm(steps);
                case "harvest" -> HarvestShowcase.harvest(steps);
                case "farmanimals" -> farmAnimals(steps);
                case "wildanimals" -> WildShowcase.wildAnimals(steps);
                case "monsters" -> MonsterShowcase.monsters(steps);
                case "beasts" -> BeastShowcase.beasts(steps);
                case "gear" -> GearShowcase.gear(steps);
                case "spiderlook" -> MonsterShowcase.spiderLooks(steps);
                case "spiders" -> SpiderShowcase.spiders(steps);
                case "special_spiders" -> SpiderShowcase.specials(steps);
                case "arena" -> ArenaShowcase.arenas(steps);
                case "spells" -> SpellShowcase.spells(steps);
                case "gifts" -> GiftShowcase.gifts(steps);
                case "siege" -> SiegeShowcase.siege(steps);
                case "vehicles" -> VehicleShowcase.vehicles(steps);
                case "fixes" -> FixShowcase.fixes(steps);
                case "bilder11" -> Look11Showcase.looks(steps);
                case "wurf_flug" -> FlightShowcase.flight(steps);
                case "dragon_attacks" -> DragonAttackShowcase.attacks(steps, "");
                case "attacks113" -> AttackShowcase.attacks(steps, "");
                case "combat114" -> CombatShowcase.combat(steps, "");
                case "fury114" -> FuryShowcase.fury(steps, "");
                case "miniboss115" -> MiniBossShowcase.miniBosses(steps, "");
                case "minibars" -> MiniBossShowcase.bars(steps);
                case "fortschritte" -> AdvancementShowcase.advancements(steps);
                case "fortschritte_streifen" -> AdvancementShowcase.strips(steps);
                case "begleiter" -> CompanionShowcase.companions(steps);
                case "raid" -> RaidShowcase.raid(steps);
                case "herrscher" -> RulerShowcase.portraits(steps);
                case "herrscher_kampf" -> RulerShowcase.attacks(steps);
                case "herrscher_klein" -> RulerShowcase.lesser(steps);
                case "herrscher_klein_kampf" -> RulerShowcase.lesserAttacks(steps);
                case "herrscher_leisten" -> RulerShowcase.bars(steps);
                case "herrscher_urteil" -> RulerShowcase.verdict(steps);
                case "herrscher_thron" -> RulerShowcase.throne(steps);
                case "herrscher_film" -> RulerShowcase.film(steps);
                case "kanone_bild" -> CannonShowcase.portrait(steps);
                case "kanone_burg" -> CannonShowcase.castle(steps);
                case "kanone_tor" -> CannonShowcase.gate(steps);
                case "hauptleute" -> CaptainShowcase.line(steps);
                case "hauptleute_flucht" -> CaptainShowcase.rout(steps);
                case "hauptleute_duell" -> CaptainShowcase.duel(steps);
                case "hauptleute_fenster" -> CaptainShowcase.screens(steps);
                case "feld_schlacht" -> FeudShowcase.battle(steps);
                case "feld_danach" -> FeudShowcase.after(steps);
                case "feld_bote" -> FeudShowcase.messenger(steps);
                case "feld_karte" -> FeudShowcase.chart(steps);
                case "eigene_reihe" -> OwnTroopShowcase.line(steps);
                case "eigene_kampf" -> OwnTroopShowcase.fight(steps);
                case "burg_belagerung" -> LeaguerShowcase.siege(steps);
                case "burg_verwalten" -> HoldingShowcase.govern(steps);
                case "haltung" -> HonourShowcase.stance(steps);
                case "ehrenmal" -> HonourShowcase.honour(steps);
                case "triumph" -> HonourShowcase.triumph(steps, true);
                case "triumph_feier" -> HonourShowcase.triumph(steps, false);
                case "dorf_ruine" -> RuinShowcase.village(steps);
                case "fluechtlinge" -> RuinShowcase.refugees(steps);
                case "hof_halten" -> CourtShowcase.court(steps);
                case "ausrufer" -> CourtShowcase.herald(steps);
                case "adel" -> NobleShowcase.houses(steps);
                case "verrat" -> NobleShowcase.treason(steps);
                case "festtanz" -> FairShowcase.dance(steps);
                case "festspiele" -> FairShowcase.games(steps);
                case "festhufeisen" -> FairShowcase.horseshoes(steps);
                case "marktbuden" -> MarketShowcase.stalls(steps);
                case "marktgaukler" -> MarketShowcase.artists(steps);
                case "marktzelt" -> MarketShowcase.tent(steps);
                case "kroenung" -> CrownShowcase.rite(steps);
                case "kroenungsgaeste" -> CrownShowcase.guests(steps);
                case "kroenungszug" -> CrownShowcase.parade(steps);
                case "ball_einzug" -> BallShowcase.entry(steps);
                case "gesandte_zug" -> EmbassyShowcase.visit(steps);
                case "thron_schlacht" -> FallShowcase.battle(steps);        // seit 2.0: Reiche zerfallen
                case "thron_einzug" -> FallShowcase.takeover(steps);
                case "thron_fenster" -> FallShowcase.windows(steps);
                case "elster_zug" -> MagpieShowcase.heist(steps);           // seit 2.0: die Diebesgilde
                case "elster_nest" -> MagpieShowcase.nest(steps);
                case "arena_volk" -> GamesShowcase.crowd(steps);
                case "arena_kaempfer" -> GamesShowcase.fighters(steps);
                case "arena_kuenste" -> GamesShowcase.arts(steps, 0, 5);
                case "arena_kuenste2" -> GamesShowcase.arts(steps, 5, 9);
                case "arena_duell" -> GamesShowcase.duel(steps);
                case "arena_turnier" -> GamesShowcase.tourney(steps);
                case "arena_hatz" -> GamesShowcase.hunt(steps);
                case "arena_fenster" -> GamesShowcase.windows(steps);
                case "arena_stadt" -> GamesShowcase.city(steps);
                case "arena_sicht" -> GamesShowcase.eyes(steps);
                case "arena_film1" -> GamesShowcase.duels(steps, 0, 5);
                case "arena_film2" -> GamesShowcase.duels(steps, 5, 9);
                case "arena_gesichter" -> GamesShowcase.faces(steps);
                case "gaerten_bau" -> TerraceShowcase.building(steps);     // seit 2.0: die Hängenden Gärten
                case "gaerten_leben" -> TerraceShowcase.life(steps);
                case "gaerten_pflanzen" -> TerraceShowcase.planting(steps);
                case "gaerten_fenster" -> TerraceShowcase.windows(steps);
                case "gaerten_dinge" -> TerraceShowcase.things(steps);
                case "gaerten_stadt" -> TerraceShowcase.city(steps);
                case "gaerten_riecht" -> TerraceShowcase.smelling(steps);
                case "gaerten_geschenk" -> TerraceShowcase.presents(steps);
                case "arena_nacht" -> GamesShowcase.night(steps);
                case "elster_duell" -> MagpieShowcase.duel(steps);
                case "elster_bund" -> MagpieShowcase.pact(steps);
                case "gesandte_geschenk" -> EmbassyShowcase.gift(steps);
                case "gesandte_schmuggler" -> EmbassyShowcase.smugglers(steps);
                case "gesandte_muendel" -> EmbassyShowcase.ward(steps);
                case "ball_saal" -> BallShowcase.hall(steps);
                case "ball_tanz" -> BallShowcase.dance(steps);
                case "ball_gastgeber" -> BallShowcase.host(steps);
                case "ball_gaeste" -> BallShowcase.talk(steps);
                case "ball_kelch" -> BallShowcase.cup(steps);
                case "ball_streit" -> BallShowcase.quarrel(steps);
                case "kroenungsnacht" -> CrownShowcase.night(steps);
                case "kroenungsmantel" -> CrownShowcase.mantle(steps);
                case "stadt_belagert" -> WarPlanShowcase.ring(steps);
                case "truppen" -> RealmTroopShowcase.portraits(steps);
                case "truppen_kampf" -> RealmTroopShowcase.attacks(steps);
                case "truppen_schlacht" -> RealmTroopShowcase.battle(steps);
                case "truppen_tempo" -> RealmTroopShowcase.pace(steps);
                case "eigene_tempo" -> OwnTroopShowcase.pace(steps);
                case "wale_meer" -> WhaleShowcase.surface(steps);
                case "wale_tiefe" -> WhaleShowcase.below(steps);
                case "tiefsee" -> DeepSeaShowcase.places(steps, "");
                case "tiefsee_schlot", "tiefsee_knochen", "tiefsee_laternen", "tiefsee_kristall", "tiefsee_graben", "tiefsee_leuchttiefe" ->
                        DeepSeaShowcase.places(steps, scene.trim().substring(8));
                case "tiefsee_gerippe", "tiefsee_raucher", "tiefsee_bogen" -> DeepSeaShowcase.landmark(steps, scene.trim().substring(8));
                case "tiefsee_schlinger" -> DeepSeaShowcase.gulper(steps);
                case "tiefsee_aal" -> DeepSeaShowcase.eel(steps);
                case "tiefsee_hinab" -> DeepSeaShowcase.dive(steps);
                case "alltag_reihe" -> CivilShowcase.line(steps);
                case "alltag_platz" -> CivilShowcase.square(steps);
                case "alltag_arbeit" -> CivilShowcase.work(steps);
                case "alltag_besonders" -> CivilShowcase.special(steps);
                case "alltag_nacht" -> CivilShowcase.night(steps);
                case "alltag_tempo" -> CivilShowcase.pace(steps);
                case "alltag_taverne" -> CivilShowcase.tavern(steps);
                case "alltag_film" -> CivilShowcase.parade(steps);
                case "raeuber_reihe" -> RogueShowcase.line(steps);
                case "raeuber_kampf" -> RogueShowcase.raid(steps);
                case "raeuber_gefangen" -> RogueShowcase.captured(steps);
                case "feld_tempo" -> FeudShowcase.pace(steps);
                case "hunde" -> RealmTroopShowcase.hounds(steps);
                case "wagen" -> RealmTroopShowcase.chariots(steps);
                case "leute" -> RealmTroopShowcase.folk(steps);
                case "hof" -> RealmTroopShowcase.envoys(steps);
                case "film_lager", "film_marsch", "film_plan", "film_getuemmel", "film_reiter", "film_hunde", "film_wagen" -> WarFilmShowcase.scene(steps, scene);
                case "kriecher" -> CreeperShowcase.portraits(steps);
                case "kriecher_riese" -> CreeperShowcase.giants(steps);
                case "film_kriecher_angriff1", "film_kriecher_angriff2", "film_kriecher_angriff3", "film_kriecher_angriff4", "film_kriecher_knall1", "film_kriecher_knall2",
                        "film_kriecher_knall3", "film_kriecher_gang", "film_kriecher_tarnung", "film_kriecher_spaehen", "film_kriecher_riese" -> CreeperShowcase.film(steps, scene);
                case "spinnen" -> WildSpiderShowcase.portraits(steps, false);
                case "echsen" -> WildSpiderShowcase.portraits(steps, true);
                case "nestspinnen" -> NestSpiderShowcase.portraits(steps, false);
                case "nestechsen" -> NestSpiderShowcase.portraits(steps, true);
                case "nestleisten" -> NestSpiderShowcase.bars(steps);
                case "film_nest_koenigin", "film_nest_ritter", "film_nest_brutmutter", "film_nest_sternweberin", "film_nest_dungeon", "film_nestechse_koenigin", "film_nestechse_ritter",
                        "film_nestechse_brutmutter", "film_nestechse_sternweberin", "film_nestechse_dungeon" -> NestSpiderShowcase.film(steps, scene);
                case "film_spinnen_gang1", "film_spinnen_gang2", "film_spinnen_gang3", "film_spinnen_klettern", "film_spinnen_kante",
                        "film_spinnen_angriff1", "film_spinnen_angriff2", "film_spinnen_angriff3", "film_spinnen_angriff4", "film_spinnen_falltuer", "film_spinnen_decke", "film_spinnen_faden",
                        "film_echsen_gang1", "film_echsen_gang2", "film_echsen_gang3", "film_echsen_angriff1", "film_echsen_angriff2", "film_echsen_angriff3", "film_echsen_angriff4",
                        "film_echsen_falltuer", "film_echsen_decke", "film_echsen_faden", "film_echsen_kante", "film_spinnen_wasser", "film_echsen_wasser" -> WildSpiderShowcase.film(steps, scene);
                case "spinnen_netz" -> WildSpiderShowcase.webbed(steps);
                case "spinnen_tempo" -> WildSpiderShowcase.pace(steps);
                case "spinnen_natur" -> WildSpiderShowcase.nature(steps, false);
                case "echsen_natur" -> WildSpiderShowcase.nature(steps, true);
                case "drachen_arten" -> DragonLooksShowcase.kinds(steps);
                case "drachen_alter" -> DragonLooksShowcase.ages(steps);
                case "drachen_hang" -> DragonLooksShowcase.slopes(steps);
                case "drachen_zeug" -> DragonLooksShowcase.gear(steps);
                case "boss_gelenke" -> BossSkeletons.dump(steps);
                case "drachen_selten" -> DragonLooksShowcase.rare(steps);
                case "drachen_schulter" -> DragonLooksShowcase.shoulder(steps);
                case "drachen_fenster" -> DragonLooksShowcase.window(steps);
                case "drachen_wappen" -> DragonLooksShowcase.crest(steps);
                case "drachen_farben" -> DragonLooksShowcase.dyed(steps);
                case "drachen_kunst" -> DragonLooksShowcase.stunts(steps);
                case "drachen_horst" -> DragonLooksShowcase.roost(steps);
                case "wild_kampf" -> WildDragonShowcase.fight(steps, io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed.FIRE);
                case "wild_griff" -> WildDragonShowcase.grab(steps);
                case "wild_raubzug" -> WildDragonShowcase.raid(steps);
                case "wild_knaeuel" -> WildDragonShowcase.grapple(steps);
                case "wild_reiter" -> WildDragonShowcase.rider(steps);
                case "drachen_odem" -> DragonLooksShowcase.breaths(steps);
                case "drachen_tal" -> DragonLooksShowcase.flight(steps, DragonType.FIRE);
                case "drachen_ritt" -> DragonLooksShowcase.ride(steps, false);
                case "drachen_ritt_ohne" -> DragonLooksShowcase.ride(steps, true);
                case "drachen_hiebe" -> DragonLooksShowcase.blows(steps);
                case "helden_gang" -> HeroMovesShowcase.gaits(steps);
                case "helden_waffen1" -> HeroMovesShowcase.combos(steps, 0, "helden_waffen1");
                case "helden_waffen2" -> HeroMovesShowcase.combos(steps, 4, "helden_waffen2");
                case "helden_halten" -> HeroMovesShowcase.holding(steps);
                case "helden_sonst" -> HeroMovesShowcase.other(steps);
                case "helden_sitz" -> HeroMovesShowcase.seats(steps);
                case "helden_ritt" -> HeroMovesShowcase.ride(steps);
                case "helden_film_ritt" -> HeroFilmShowcase.ride(steps);
                case "helden_film_drache" -> HeroFilmShowcase.dragon(steps);
                case "helden_film_lauf" -> HeroFilmShowcase.run(steps);
                case "helden_film_duell" -> HeroFilmShowcase.duel(steps);
                case "helden_film_waffen1" -> HeroFilmShowcase.weapons(steps, 0, 2);
                case "helden_film_waffen2" -> HeroFilmShowcase.weapons(steps, 2, 4);
                case "helden_film_ich1" -> HeroFilmShowcase.own(steps, 0, 3);
                case "helden_film_ich2" -> HeroFilmShowcase.own(steps, 3, 6);
                case "helden_film_schar" -> HeroFilmShowcase.band(steps);
                case "film16_rapier" -> HeroArmsFilm.rapier(steps);
                case "film16_stab" -> HeroArmsFilm.staff(steps);
                case "film16_blasrohr" -> HeroArmsFilm.blowgun(steps);
                case "film16_buechse" -> HeroArmsFilm.blunderbuss(steps);
                case "film16_buechse_ich" -> HeroArmsFilm.ownGun(steps);
                case "film16_knochen" -> HeroArmsFilm.bones(steps);
                case "film16_bogen" -> HeroArmsFilm.bows(steps);
                case "film16_bruch" -> HeroArmsFilm.breaking(steps);
                case "film16_finale" -> HeroArmsFilm.finale(steps);
                case "creator_spoil_film" -> CreatorSpoilFilm.spoils(steps);
                case "trailer_licht", "trailer_burg", "trailer_zwei", "trailer_hort", "trailer_feuer", "trailer_angriff", "trailer_kanone", "trailer_luft", "trailer_reiter",
                        "trailer_ende" -> TrailerShowcase.scene(steps, scene.trim());
                case "schau_1" -> MoveChecksShowcase.combos(steps, 0);
                case "schau_2" -> MoveChecksShowcase.combos(steps, 1);
                case "schau_3" -> MoveChecksShowcase.combos(steps, 2);
                case "schau_4" -> MoveChecksShowcase.combos(steps, 3);
                case "schau_ich1" -> MoveChecksShowcase.own(steps, 0, 4);
                case "schau_ich2" -> MoveChecksShowcase.own(steps, 4, 8);
                case "schau_ich3" -> MoveChecksShowcase.own(steps, 8, 12);
                case "schau_lauf1" -> MoveChecksShowcase.fights(steps, "steel_sword", 1.6f, "film_lauf1");
                case "schau_lauf2" -> MoveChecksShowcase.fights(steps, "abyssite_greatsword", 0.9f, "film_lauf2");
                case "schau_lauf3" -> MoveChecksShowcase.fights(steps, "steel_axe", 1.0f, "film_lauf3");
                case "schau_gang" -> MoveChecksShowcase.gaits(steps, "", "film_gang");
                case "schau_gang2" -> MoveChecksShowcase.gaits(steps, "steel_sword", "film_waffengang");
                case "seite_a" -> MoveStylesShowcase.side(steps, "a");
                case "seite_b" -> MoveStylesShowcase.side(steps, "b");
                case "seite_c" -> MoveStylesShowcase.side(steps, "c");
                case "vorn_a" -> MoveStylesShowcase.front(steps, "a");
                case "vorn_b" -> MoveStylesShowcase.front(steps, "b");
                case "vorn_c" -> MoveStylesShowcase.front(steps, "c");
                case "stil_a" -> MoveStylesShowcase.scene(steps, "a");
                case "stil_b" -> MoveStylesShowcase.scene(steps, "b");
                case "stil_c" -> MoveStylesShowcase.scene(steps, "c");
                case "bruch" -> ArmorShowcase.troops(steps);
                case "bruch_film" -> ArmorShowcase.film(steps);
                case "risse" -> ArmorShowcase.players(steps);
                case "zeitlupe" -> ArmorShowcase.slow(steps);
                case "waffen_neu" -> HeroArmsShowcase.holding(steps);
                case "waffen_tun" -> HeroArmsShowcase.doing(steps);
                case "waffen_ich" -> HeroArmsShowcase.own(steps);
                case "helden_ich" -> HeroMovesShowcase.own(steps);
                case "helden_ich_film" -> HeroMovesShowcase.ownFilm(steps, 0, 6);
                case "zombies" -> ZombieShowcase.portraits(steps);
                case "mobs_nacht" -> MindShowcase.night(steps);
                case "film_mobs_spur", "film_mobs_ring", "film_mobs_schild", "film_mobs_pfeiler", "film_mobs_lauern" -> MindShowcase.film(steps, scene);
                case "film_zombies_gang", "film_zombies_attacken", "film_zombies_attacken2", "film_zombies_horde", "film_zombies_treffer", "film_zombies_tode" -> ZombieShowcase.film(steps, scene);
                case "krieg" -> WarPlanShowcase.war(steps);
                case "rat" -> WarPlanShowcase.council(steps);
                case "troops" -> TroopShowcase.troops(steps);
                case "dragonwar" -> DragonWarShowcase.dragonWar(steps);
                case "architect" -> ArchitectShowcase.architect(steps);
                case "architect_io" -> ArchitectShowcase.io(steps);
                case "architect_castle" -> ArchitectShowcase.castle(steps);
                case "architect_great" -> ArchitectShowcase.great(steps);
                case "architect_royal" -> ArchitectShowcase.royal(steps);
                case "architect_royal_site" -> ArchitectShowcase.royalSite(steps);
                case "outlaws" -> OutlawShowcase.outlaws(steps);
                case "water" -> WaterShowcase.water(steps);
                case "sea" -> SeaShowcase.sea(steps);
                case "atoll" -> AtollShowcase.atoll(steps);
                case "kraken" -> KrakenShowcase.kraken(steps);
                case "seawoods" -> SeaWoodShowcase.seaWoods(steps);
                case "merfolk" -> MerfolkShowcase.tank(steps);
                case "seavillage" -> MerfolkShowcase.village(steps);
                case "seafloor" -> AtollShowcase.seafloor(steps);
                case "golems" -> GolemShowcase.golems(steps);
                case "rare" -> RareShowcase.rare(steps);
                case "hardness" -> HardnessShowcase.deer(steps);
                case "nether" -> NetherShowcase.nether(steps);
                case "nether_spirits" -> NetherShowcase.spirits(steps);
                case "nether_wither" -> NetherShowcase.withers(steps);
                case "end_creatures" -> EndShowcase.creatures(steps);
                case "end_shulkers" -> EndShowcase.shulkers(steps);
                case "end_dragon" -> EndShowcase.dragon(steps);
                case "magic" -> magic(steps);
                case "magic_table" -> magicTable(steps);
                case "structures" -> structures(steps);
                case "boss" -> boss(steps);
                case "lair" -> lair(steps, DragonType.FIRE);
                case "bossmotion" -> bossMotion(steps, DragonType.FIRE, false);
                case "seal" -> seal(steps);
                case "bossbars" -> bossBars(steps);
                case "dim" -> {
                    // /kaw dim: durch alle Dimensionen und zurück (jeweils ein Bild vom Ankunftsort)
                    steps.add(Step.hud(true));
                    for (String[] target : new String[][] {{"nether", "dim_nether"}, {"end", "dim_end"}, {"leere", "dim_void"},
                            {"schattenwelt", "dim_shadow"}, {"oberwelt", "dim_overworld"}}) {
                        steps.add(Step.command("kaw dim " + target[0]));
                        steps.add(Step.waitTicks(80));
                        steps.add(Step.waitForChunks(600));
                        steps.add(Step.waitTicks(40));
                        steps.add(Step.screenshot(target[1]));
                    }
                }
                case "citadel" -> CitadelShowcase.citadel(steps, false);
                case "nyxar" -> CitadelShowcase.citadel(steps, true);
                case "citadelmap" -> CitadelShowcase.citadel(steps, false, true);
                case "sites" -> SitesShowcase.sites(steps);
                case "castles" -> CastleShowcase.castles(steps);
                case "reiche" -> RealmsShowcase.realms(steps);
                case "reiche_grenze" -> RealmsShowcase.extras(steps);
                case "reichswelt" -> RealmsShowcase.world(steps);
                case "grenzen" -> BordersShowcase.borders(steps);
                case "grenzland" -> BordersShowcase.landOnly(steps);
                case "grenzland_bauplan" -> TownEdgeShowcase.edge(steps);
                case "verhandeln" -> DiplomacyShowcase.diplomacy(steps);
                case "mehrspieler" -> LordsShowcase.lords(steps);
                case "herrschen" -> ReignShowcase.reign(steps);
                case "turnier" -> TourneyShowcase.tourney(steps);
                case "heerlager" -> HeerlagerShowcase.camp(steps);
                case "questreihen" -> QuestChainShowcase.chains(steps);
                case "castleworld" -> CastleShowcase.castleWorld(steps);
                case "conquest" -> CastleShowcase.conquest(steps);
                case "burgkampf" -> CastleFightShowcase.fight(steps);
                case "thronsaal" -> CastleFightShowcase.halls(steps);
                case "crystals" -> HeroShowcase.crystals(steps);
                case "character" -> HeroShowcase.character(steps);
                case "vampir" -> VampireShowcase.vampire(steps);
                case "sarg" -> VampireShowcase.coffinTest(steps);
                case "fledermaus" -> VampireShowcase.batForm(steps);
                case "vampir500" -> VampireShowcase.level500(steps);
                case "blutpfad" -> VampireShowcase.bloodPath(steps);
                case "markt" -> TradeShowcase.market(steps);
                case "karawane" -> CaravanShowcase.caravan(steps);
                case "steckbrief" -> BountyShowcase.wanted(steps);
                case "blutmond" -> BloodMoonShowcase.bloodMoon(steps);
                case "jahreszeiten" -> SeasonShowcase.seasons(steps);
                case "meteor" -> MeteorShowcase.meteors(steps);
                case "dorffest" -> FestivalShowcase.festivals(steps);
                case "wurfwaffen" -> ThrowingShowcase.throwing(steps);
                case "rossharnische" -> BardingShowcase.bardings(steps);
                case "berittener_kampf" -> LanceShowcase.tournament(steps);
                case "greif_zaehmen" -> GriffinShowcase.griffins(steps);
                case "neue_begleiter" -> WildCompanionShowcase.companions(steps);
                case "raetselkarte" -> RiddleShowcase.riddles(steps);
                case "brauerei" -> BreweryShowcase.brewery(steps);
                case "raeucherei" -> PantryShowcase.pantry(steps);
                case "schmiede" -> SmithingShowcase.smithy(steps);
                case "kueche" -> KitchenShowcase.kitchen(steps);         // seit 1.0 Beta 9: die große Küche
                case "kochbuch" -> KitchenShowcase.cookbook(steps);      // seit 2.0: das aufgeschlagene Kochbuch
                case "burgkueche" -> CastleKitchenShowcase.tables(steps);   // seit 2.0: die fünfzehn Kochtische in der Welt
                case "minispiele" -> CastleKitchenShowcase.games(steps);    // seit 2.0: jedes Spiel der Tische
                case "handspiel" -> CastleKitchenShowcase.byHand(steps);    // seit 2.0: die zwölf neuen Spiele mit Maus und Taste statt im Selbstlauf
                case "burgraum" -> CastleKitchenShowcase.room(steps);       // seit 2.0: eine ganze Burgküche mit gedeckter Tafel
                case "bergfried" -> CastleKitchenShowcase.keep(steps);      // seit 2.0: die Küche im Bergfried einer Stammburg
                case "gedeck" -> ServingShowcase.table(steps);           // seit 2.0: der gedeckte Tisch
                case "tragen" -> ServingShowcase.hands(steps);           // seit 2.0: Speisen in der Hand und beim Essen
                case "speisen" -> ServingShowcase.icons(steps);          // seit 2.0: alle Bilder der Speisen
                case "kochgeraet" -> ServingShowcase.gear(steps);        // seit 2.0: Tische, Möbel und Vorräte im Inventar und in der Hand
                case "kuecheklick" -> KitchenShowcase.clickTest(steps);  // seit 1.0 Beta 11: echte Klicks in der Küche
                case "beta11" -> Beta11Showcase.show(steps);             // seit 1.0 Beta 11: Zubehör, Meteoreisen, Rezepte, Stufe 0
                case "rezeptbuch" -> RecipeBookShowcase.book(steps);     // seit 1.1.5: „Reparatur abschreiben“ im Rezeptbuch
                case "griff" -> GripShowcase.grip(steps);                // seit 1.0 Beta 12: wie jeder Gegenstand in der Hand liegt
                case "griffprobe" -> GripShowcase.probe(steps);          // seit 1.0 Beta 12: Versuche mit Puppen
                case "griff_f5" -> GripShowcase.thirdPerson(steps);      // seit 1.0 Beta 12: lange Waffen mit F5 und von der Seite
                case "essen10" -> MoreFoodShowcase.food(steps);          // seit 1.0 Beta 10: noch mehr Essen
                case "schneiderei" -> TailoringShowcase.tailor(steps);
                case "rucksackb" -> BackpackShowcase.worn(steps);
                case "pat" -> HeroShowcase.pat(steps);
                case "reiter" -> HeroShowcase.tabs(steps);
                case "reiterx" -> HeroShowcase.tabsExternal(steps);
                case "ascension" -> HeroShowcase.ascension(steps);
                case "leveln" -> HeroShowcase.leveln(steps);
                case "uicheck" -> UiCheckShowcase.all(steps);
                case "party" -> PartyShowcase.fight(steps);
                case "gruppe" -> GroupShowcase.together(steps);
                case "gemeinsam" -> LobbyShowcase.together(steps);       // seit 1.0 Beta 17: die Frage beim Start und der Warteraum
                case "klang" -> SoundShowcase.rooms(steps);              // seit 1.0 Beta 17: Hörprüfung des Raumklangs
                case "klangreise" -> SoundscapeShowcase.travel(steps, "");     // seit 2.0: Hörproben aus echter Landschaft (TON=1)
                case "klangruhe" -> SoundscapeShowcase.quiet(steps);           // seit 2.0: nur lauschen, wie oft sich etwas meldet (TON=1)
                case "klangregler" -> SoundscapeShowcase.settings(steps);      // seit 2.0: die Schalter in „Musik & Geräusche“
                case "waystone" -> WaystoneShowcase.waystones(steps);
                case "audit" -> AuditShowcase.audit(steps);
                case "veterans" -> VeteranShowcase.veterans(steps);
                case "siteworld" -> SitesShowcase.siteWorld(steps);
                case "townplans" -> TownShowcase.plans(steps, "");
                case "town" -> TownShowcase.town(steps);
                case "town_life" -> TownLifeShowcase.scene(steps);        // seit 1.0 Beta 17: das Leben in der Siedlung
                case "builder" -> TownShowcase.builder(steps, io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType.TOWNHOUSE);
                case "builder_hall" -> TownShowcase.builder(steps, io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType.THRONE_HALL);
                case "builder_lack" -> TownShowcase.builderLack(steps);
                case "plan_front" -> TownShowcase.planFront(steps);
                case "gate_walk" -> TownShowcase.gateWalk(steps);
                case "routine" -> TownShowcase.routine(steps);
                case "nyxarfight" -> CitadelShowcase.citadel(steps, true, false, true);
                case "bossmodels" -> bossModels(steps, false, null);
                case "bossmodels_air" -> bossModels(steps, true, null);
                case "lairinfo" -> {
                    double[] nest = new double[4];
                    locateNest(steps, nest, DragonType.FIRE);
                    steps.add(Step.until(() -> nest[3] != 0, 1200));
                    steps.add(Step.waitTicks(100));
                    steps.add(Step.server(level -> debugAshlands(level, nest)));
                    steps.add(Step.waitTicks(40));
                }
                default -> {
                    if (scene.equals("vampirdorf")) {
                        int[] g = new int[1];
                        steps.add(Step.once(minecraft -> g[0] = ground));
                        VillageShowcase.vampires(steps, g);
                    } else if (scene.equals("vampirsarg")) {
                        int[] g = new int[1];
                        steps.add(Step.once(minecraft -> g[0] = ground));
                        VillageShowcase.cryptChapel(steps, g);
                    } else if (scene.equals("umbrer_layouts")) {
                        int[] g = new int[1];
                        steps.add(Step.once(minecraft -> g[0] = ground));
                        VillageShowcase.umbrerLayouts(steps, g);
                    } else if (scene.equals("village_layouts") || scene.startsWith("village_layouts_")) {
                        int[] g = new int[1];
                        steps.add(Step.once(minecraft -> g[0] = ground));
                        VillageShowcase.layouts(steps, g, scene.equals("village_layouts") ? "" : scene.substring(16));
                    } else if (scene.equals("village_gallery") || scene.startsWith("village_gallery_")) {
                        int[] g = new int[1];
                        steps.add(Step.once(minecraft -> g[0] = ground));
                        VillageShowcase.gallery(steps, g, scene.equals("village_gallery") ? "" : scene.substring(16));
                    } else if (scene.equals("villagers")) {
                        int[] g = new int[1];
                        steps.add(Step.once(minecraft -> g[0] = ground));
                        VillageShowcase.villagers(steps, g);
                    } else if (scene.equals("dragonanim") || scene.startsWith("dragonanim_")) {
                        DragonAnimShowcase.review(steps, scene.equals("dragonanim") ? "" : scene.substring(11));
                    } else if (scene.equals("anim2") || scene.startsWith("anim2_")) {
                        AnimShowcase.more(steps, scene.equals("anim2") ? "" : scene.substring(6));
                    } else if (scene.equals("anim") || scene.startsWith("anim_")) {
                        AnimShowcase.review(steps, scene.equals("anim") ? "" : scene.substring(5));
                    } else if (scene.equals("drachen_kampf") || scene.startsWith("drachen_kampf_")) {
                        DragonFightShowcase.fights(steps, scene.equals("drachen_kampf") ? "" : scene.substring(14));
                    } else if (scene.startsWith("dragon_attacks_")) {
                        DragonAttackShowcase.attacks(steps, scene.substring(15));
                    } else if (scene.startsWith("attacks113_")) {
                        AttackShowcase.attacks(steps, scene.substring(11));
                    } else if (scene.startsWith("combat114_")) {
                        CombatShowcase.combat(steps, scene.substring(10));
                    } else if (scene.equals("kampf8") || scene.startsWith("kampf8_")) {
                        CombatShowcase.beta8(steps, scene.equals("kampf8") ? "" : scene.substring(7));
                    } else if (scene.startsWith("fury114_")) {
                        FuryShowcase.fury(steps, scene.substring(8));
                    } else if (scene.startsWith("miniboss115_")) {
                        MiniBossShowcase.miniBosses(steps, scene.substring(12));
                    } else if (scene.equals("realmhome") || scene.startsWith("realmhome_")) {
                        RealmLordShowcase.homes(steps, scene.equals("realmhome") ? "" : scene.substring(10));
                    } else if (scene.equals("realmart") || scene.startsWith("realmart_")) {
                        RealmLordShowcase.arts(steps, scene.equals("realmart") ? "" : scene.substring(9));
                    } else if (scene.startsWith("beasts_")) {
                        BeastShowcase.beasts(steps, scene.substring(7));
                    } else if (scene.equals("biome_beasts2") || scene.startsWith("biome_beasts2_")) {
                        BiomeBeastShowcase2.beasts(steps, scene.equals("biome_beasts2") ? "" : scene.substring(14));
                    } else if (scene.equals("biome_beasts") || scene.startsWith("biome_beasts_")) {
                        BiomeBeastShowcase.beasts(steps, scene.equals("biome_beasts") ? "" : scene.substring(13));
                    } else if (scene.equals("realm_beasts") || scene.startsWith("realm_beasts_")) {
                        RealmBeastShowcase.beasts(steps, scene.equals("realm_beasts") ? "" : scene.substring(13));
                    } else if (scene.equals("boss_arenas") || scene.startsWith("boss_arena_")) {
                        BossArenaShowcase.arenas(steps, scene.equals("boss_arenas") ? "" : scene.substring(11));
                    } else if (scene.equals("abyss_hoard") || scene.startsWith("abyss_hoard_")) {
                        HoardShowcase.hoard(steps, scene.equals("abyss_hoard") ? "" : scene.substring(12));
                    } else if (scene.equals("abyss_tour") || scene.startsWith("abyss_tour_")) {
                        AbyssShowcase.tour(steps, scene.equals("abyss_tour") ? "" : scene.substring(11));
                    } else if (scene.equals("urmeer_map")) {
                        UrmeerShowcase.map(steps);
                    } else if (scene.equals("urmeer_gate")) {
                        UrmeerShowcase.gate(steps);
                    } else if (scene.equals("urmeer") || scene.startsWith("urmeer_")) {
                        UrmeerShowcase.views(steps, scene.equals("urmeer") ? "" : scene.substring(7));
                    } else if (scene.equals("fae_map")) {
                        FaeShowcase.map(steps);
                    } else if (scene.equals("fae_boss")) {
                        FaeShowcase.boss(steps);
                    } else if (scene.equals("forge_boss")) {
                        ForgeShowcase.boss(steps);
                    } else if (scene.equals("ignara_boss")) {
                        IgnaraShowcase.boss(steps);
                    } else if (scene.equals("star_boss")) {
                        StarShowcase.boss(steps);
                    } else if (scene.equals("mystik_boss")) {
                        MystikShowcase.boss(steps);
                    } else if (scene.equals("keeper_boss")) {
                        KeeperShowcase.boss(steps);
                    } else if (scene.equals("sea_witch")) {
                        SeaWitchShowcase.boss(steps);
                    } else if (scene.equals("soul_shepherd")) {
                        SoulShepherdShowcase.boss(steps);
                    } else if (scene.equals("star_weaver")) {
                        StarWeaverShowcase.boss(steps);
                    } else if (scene.equals("hour_warden")) {
                        HourWardenShowcase.boss(steps);
                    } else if (scene.equals("anni_boss")) {
                        AnniShowcase.boss(steps);
                    } else if (scene.equals("creator_boss")) {
                        SchrolliShowcase.boss(steps);
                    } else if (scene.equals("creator_hand")) {
                        SchrolliShowcase.hand(steps);
                    } else if (scene.equals("creator_gear")) {
                        SchrolliShowcase.gear(steps);
                    } else if (scene.equals("creator_almighty")) {
                        SchrolliShowcase.almighty(steps);
                    } else if (scene.equals("boss_bars")) {
                        BossBarShowcase.bars(steps);
                    } else if (scene.equals("bossleisten")) {
                        BossBarShowcase.gallery(steps);
                    } else if (scene.equals("ruestungen3d")) {
                        ArmorPartsShowcase.armor(steps);
                    } else if (scene.equals("flame_gear")) {
                        FlameShowcase.gear(steps);
                    } else if (scene.equals("phase_gear")) {
                        PhaseShowcase.gear(steps);
                    } else if (scene.equals("echo_gear")) {
                        EchoShowcase.gear(steps);
                    } else if (scene.equals("sordin_boss")) {
                        SordinShowcase.boss(steps);
                    } else if (scene.equals("raubritter_boss")) {
                        RobberKnightShowcase.boss(steps);
                    } else if (scene.equals("labyrinth_boss")) {
                        LabyrinthShowcase.boss(steps);
                    } else if (scene.equals("tiefer_kerker")) {
                        DeepDungeonShowcase.dungeon(steps);
                    } else if (scene.equals("piraten")) {
                        PirateShowcase.pirates(steps);
                    } else if (scene.equals("burg")) {
                        BurgShowcase.castle(steps);
                    } else if (scene.equals("iridia")) {
                        IridiaShowcase.stills(steps);
                    } else if (scene.equals("iridia_ruf")) {
                        IridiaShowcase.call(steps);
                    } else if (scene.equals("iridia_beute")) {
                        IridiaLootShowcase.stills(steps);
                    } else if (scene.equals("iridia_beute_film")) {
                        IridiaLootShowcase.films(steps);
                    } else if (scene.equals("garten")) {
                        GartenShowcase.gardens(steps);
                    } else if (scene.equals("spiegel")) {
                        MirrorShowcase.mirrors(steps);
                    } else if (scene.equals("geheim")) {
                        SecretShowcase.secrets(steps);
                    } else if (scene.equals("kerker")) {
                        JailShowcase.jail(steps);
                    } else if (scene.equals("dungeon")) {
                        DungeonShowcase.dungeons(steps, false);
                    } else if (scene.equals("dungeon_tor")) {
                        DungeonShowcase.dungeons(steps, true);
                    } else if (scene.equals("dungeon_beute")) {
                        SpoilsShowcase.spoils(steps);
                    } else if (scene.equals("dungeon_flueche")) {
                        BaneShowcase.banes(steps);
                    } else if (scene.equals("dungeon_raeume")) {
                        DungeonRoomShowcase.rooms(steps);
                    } else if (scene.equals("manuel")) {
                        ManuelShowcase.manuel(steps);
                    } else if (scene.equals("haendler")) {
                        DungeonTraderShowcase.haendler(steps);
                    } else if (scene.equals("fluche")) {
                        CurseShowcase.curses(steps);
                    } else if (scene.equals("dungeon_gegner")) {
                        DungeonMonsterShowcase.gegner(steps);
                    } else if (scene.equals("herberge")) {
                        InnShowcase.herberge(steps);
                    } else if (scene.equals("einsturz")) {
                        CollapseShowcase.einsturz(steps);
                    } else if (scene.equals("glas")) {
                        GlassShowcase.glas(steps);
                    } else if (scene.equals("falle")) {
                        TempleShowcase.falle(steps);
                    } else if (scene.equals("schrein")) {
                        ShrineShowcase.schrein(steps);
                    } else if (scene.equals("raeume")) {
                        SpecialRoomsShowcase.raeume(steps);
                    } else if (scene.equals("tiefe")) {
                        DepthsShowcase.tiefe(steps);
                    } else if (scene.equals("sandgrab")) {
                        SandTombShowcase.sandgrab(steps);
                    } else if (scene.equals("spinnennest")) {
                        SpiderNestShowcase.spinnennest(steps);
                    } else if (scene.equals("pilzhoehlen")) {
                        FungalShowcase.pilzhoehlen(steps);
                    } else if (scene.equals("uhrwerk")) {
                        ClockworkShowcase.uhrwerk(steps);
                    } else if (scene.equals("treibsand")) {
                        QuicksandShowcase.treibsand(steps);
                    } else if (scene.equals("sandsturm")) {
                        SandstormShowcase.sandsturm(steps);
                    } else if (scene.equals("ausgrabung")) {
                        ArchaeologyShowcase.ausgrabung(steps);
                    } else if (scene.equals("expedition")) {
                        ExpeditionShowcase.expedition(steps);
                    } else if (scene.equals("geisterdorf")) {
                        GhostShowcase.geisterdorf(steps);
                    } else if (scene.equals("basilisk")) {
                        BasiliskShowcase.basilisk(steps);
                    } else if (scene.equals("mimik")) {
                        MimicShowcase.mimic(steps);
                    } else if (scene.equals("kobold")) {
                        KoboldShowcase.kobold(steps);
                    } else if (scene.equals("kobold9")) {
                        KoboldShowcase.burrows(steps);
                    } else if (scene.equals("yeti")) {
                        YetiShowcase.yeti(steps);
                    } else if (scene.equals("mammoth")) {
                        MammothShowcase.mammoth(steps);
                    } else if (scene.equals("giant_turtle")) {
                        GiantTurtleShowcase.giantTurtle(steps);
                    } else if (scene.equals("centaur")) {
                        CentaurShowcase.centaur(steps);
                    } else if (scene.equals("truffle_pig")) {
                        TrufflePigShowcase.trufflePig(steps);
                    } else if (scene.equals("bloodhound")) {
                        BloodhoundShowcase.bloodhound(steps);
                    } else if (scene.equals("pigeon")) {
                        PigeonShowcase.pigeon(steps);
                    } else if (scene.equals("necromancer")) {
                        NecromancerShowcase.necromancer(steps);
                    } else if (scene.equals("cyclops")) {
                        CyclopsShowcase.cyclops(steps);
                    } else if (scene.equals("wild_hunt")) {
                        WildHuntShowcase.hunt(steps);
                    } else if (scene.equals("runes")) {
                        RuneShowcase.runes(steps);
                    } else if (scene.equals("fortune")) {
                        FortuneShowcase.fortune(steps);
                    } else if (scene.equals("talent")) {
                        TalentShowcase.talent(steps);
                    } else if (scene.equals("grosser_baum")) {
                        GreatTreeShowcase.tree(steps);
                    } else if (scene.equals("riesiger_baum")) {
                        HugeTreeShowcase.tree(steps);
                    } else if (scene.equals("kleinode")) {
                        JewelShowcase.jewels(steps);
                    } else if (scene.equals("wuensche")) {
                        WishShowcase.wishes(steps);
                    } else if (scene.equals("spaet")) {
                        LateShowcase.late(steps);
                    } else if (scene.equals("legende")) {
                        LegendShowcase.legend(steps);
                    } else if (scene.equals("taste_k")) {
                        KeyTreeShowcase.keyTree(steps);
                    } else if (scene.equals("verflucht")) {
                        CursedItemShowcase.cursed(steps);
                    } else if (scene.equals("sternbilder")) {
                        StargazingShowcase.stargazing(steps);
                    } else if (scene.equals("finsternis")) {
                        EclipseShowcase.eclipse(steps);
                    } else if (scene.equals("vulkan")) {
                        VolcanoShowcase.volcano(steps);
                    } else if (scene.equals("vulkan_suche")) {
                        VolcanoShowcase.search(steps);
                    } else if (scene.equals("waldbrand")) {
                        WildfireShowcase.wildfire(steps);
                    } else if (scene.equals("pfeilmacher")) {
                        FletchingShowcase.fletching(steps);
                    } else if (scene.equals("fallensteller")) {
                        TrappingShowcase.trapping(steps);
                    } else if (scene.equals("verkleidung")) {
                        DisguiseShowcase.disguise(steps);
                    } else if (scene.equals("angelwettbewerb")) {
                        ContestShowcase.contest(steps);
                    } else if (scene.equals("lagerfeuer")) {
                        CampfireShowcase.campfire(steps);
                    } else if (scene.equals("ventor_boss")) {
                        VentorShowcase.boss(steps);
                    } else if (scene.equals("quetzara_boss")) {
                        QuetzaraShowcase.boss(steps);
                    } else if (scene.equals("phasmor_boss")) {
                        PhasmorShowcase.boss(steps);
                    } else if (scene.equals("phasmor_pose")) {
                        PhasmorShowcase.pose(steps);
                    } else if (scene.equals("fix_wings")) {
                        WingFixShowcase.wings(steps);
                    } else if (scene.equals("weapons_hand")) {
                        WeaponShowcase.hand(steps);
                    } else if (scene.equals("fishing")) {
                        FishingShowcase.fishing(steps);
                    } else if (scene.equals("angeln_ruten")) {
                        FishingShowcase.rods(steps);
                    } else if (scene.equals("angel_schnur")) {
                        FishingShowcase.line(steps);
                    } else if (scene.equals("angel_schnur2")) {
                        FishingShowcase.line2(steps);
                    } else if (scene.equals("halten")) {
                        HoldShowcase.hold(steps);
                    } else if (scene.equals("rucksack")) {
                        BackpackShowcase.backpack(steps);
                    } else if (scene.equals("rucksack3d")) {
                        BackpackShowcase.models(steps);
                    } else if (scene.equals("zubehoer")) {
                        AccessoryShowcase.accessories(steps);
                    } else if (scene.equals("relikte")) {
                        AccessoryShowcase.relics(steps);
                    } else if (scene.equals("glueck")) {
                        LuckShowcase.luck(steps);
                    } else if (scene.equals("herold")) {
                        HeraldShowcase.herald(steps);
                    } else if (scene.equals("endbiomes")) {
                        EndBiomeShowcase.endBiomes(steps);
                    } else if (scene.equals("kaw_reise")) {
                        KawShowcase.tour(steps);
                    } else if (scene.equals("angeln_090")) {
                        FishingShowcase.angeln090(steps);
                    } else if (scene.equals("fishing_void")) {
                        FishingShowcase.voidOnly(steps);
                    } else if (scene.equals("fishbag")) {
                        FishingShowcase.bagAndBook(steps);
                    } else if (scene.equals("newfish")) {
                        FishingShowcase.newFish(steps);
                    } else if (scene.equals("armory")) {
                        ArmoryShowcase.armory(steps);
                    } else if (scene.equals("gegenstaende_relief")) {
                        ArmoryShowcase.reliefs(steps);
                    } else if (scene.equals("werkzeuge_3d")) {
                        ArmoryShowcase.toolsets(steps);
                    } else if (scene.equals("armory_shields")) {
                        ArmoryShowcase.shieldsFirstPerson(steps);
                    } else if (scene.equals("skyward")) {
                        SkyWardShowcase.skyward(steps);
                    } else if (scene.equals("relics")) {
                        RelicShowcase.relics(steps);
                    } else if (scene.equals("relics_pose")) {
                        RelicShowcase.pose(steps);
                    } else if (scene.equals("creator_pose")) {
                        SchrolliShowcase.poses(steps);
                    } else if (scene.equals("creator_melee")) {
                        SchrolliShowcase.melee(steps);
                    } else if (scene.equals("fae_creatures")) {
                        FaeShowcase.creatures(steps);
                    } else if (scene.equals("fae_portal")) {
                        FaeShowcase.portal(steps);
                    } else if (scene.equals("fae") || scene.startsWith("fae_")) {
                        FaeShowcase.views(steps, scene.equals("fae") ? "" : scene.substring(4));
                    } else if (scene.equals("void_map")) {
                        VoidShowcase.map(steps);
                    } else if (scene.equals("void_throne")) {
                        VoidShowcase.throne(steps);
                    } else if (scene.equals("void_creatures")) {
                        VoidShowcase.creatures(steps);
                    } else if (scene.equals("void_rift")) {
                        VoidShowcase.rift(steps);
                    } else if (scene.equals("void_spawns")) {
                        VoidShowcase.spawns(steps);
                    } else if (scene.equals("void") || scene.startsWith("void_")) {
                        VoidShowcase.views(steps, scene.equals("void") ? "" : scene.substring(5));
                    } else if (scene.startsWith("ambience_")) {
                        AmbienceShowcase.listen(steps, scene.substring(9));
                    } else if (scene.startsWith("klangreise_")) {
                        SoundscapeShowcase.travel(steps, scene.substring(11));
                    } else if (scene.startsWith("klangwelten")) {
                        WorldSoundShowcase.travel(steps, scene.length() > 12 ? scene.substring(12) : "");
                    } else if (scene.startsWith("klangweltruhe")) {
                        WorldSoundShowcase.quiet(steps, scene.length() > 14 ? scene.substring(14) : "");
                    } else if (scene.startsWith("worldsiteaudit")) {
                        SiteAudit.audit(steps, scene.length() > 15 ? scene.substring(15) : "");
                    } else if (scene.equals("worldsites")) {
                        WorldSitesShowcase.sites(steps, "");
                    } else if (scene.startsWith("worldsite_")) {
                        WorldSitesShowcase.sites(steps, scene.substring(10));
                    } else if (scene.startsWith("bauten_")) {
                        BuildingShowcase.lab(steps, scene.substring(7));   // seit 1.0 Beta 17: jedes Bauwerk von nahem
                    } else if (scene.startsWith("wlab_")) {
                        WonderShowcase.lab(steps, scene.substring(5));
                    } else if (scene.startsWith("wonder_")) {
                        WonderShowcase.world(steps, scene.substring(7));
                    } else if (scene.equals("villages_stats")) {
                        VillageShowcase.stats(steps, 6);
                    } else if (scene.equals("villages_life")) {
                        VillageShowcase.life(steps);
                    } else if (scene.equals("villages") || scene.startsWith("villages_")) {
                        VillageShowcase.villages(steps, scene.equals("villages") ? "" : scene.substring(9));
                    } else if (scene.equals("trees") || scene.startsWith("trees_")) {
                        int[] g = new int[1];
                        steps.add(Step.once(minecraft -> g[0] = ground));
                        OverworldShowcase.trees(steps, g, scene.equals("trees") ? "" : scene.substring(6));
                    } else if (scene.equals("features") || scene.startsWith("features_")) {
                        int[] g = new int[1];
                        steps.add(Step.once(minecraft -> g[0] = ground));
                        OverworldShowcase.gallery(steps, g, scene.equals("features") ? "" : scene.substring(9));
                    } else if (scene.equals("vbiomes")) {
                        OverworldShowcase.vanillaTour(steps, "");
                    } else if (scene.startsWith("vbiome_")) {
                        OverworldShowcase.vanillaTour(steps, scene.substring(7));
                    } else if (scene.equals("biomes")) {
                        OverworldShowcase.tour(steps, "");
                    } else if (scene.startsWith("biome_")) {
                        OverworldShowcase.tour(steps, scene.substring(6));
                    } else if (scene.equals("lair_water")) {
                        lairWater(steps);
                    } else if (scene.startsWith("lair_")) {
                        lair(steps, DragonType.byId(scene.substring(5)));
                    } else if (scene.equals("towers")) {
                        TowerShowcase.towers(steps, java.util.List.of(DragonType.values()));
                    } else if (scene.startsWith("tower_")) {
                        TowerShowcase.towers(steps, java.util.List.of(DragonType.byId(scene.substring(6))));
                    } else if (scene.equals("magefights")) {
                        TowerShowcase.mageFights(steps, java.util.List.of(DragonType.values()));
                    } else if (scene.startsWith("magefight_")) {
                        TowerShowcase.mageFights(steps, java.util.List.of(DragonType.byId(scene.substring(10))));
                    } else if (scene.equals("towerworld")) {
                        TowerShowcase.towerWorld(steps, java.util.List.of(DragonType.values()));
                    } else if (scene.startsWith("towerworld_")) {
                        TowerShowcase.towerWorld(steps, java.util.List.of(DragonType.byId(scene.substring(11))));
                    } else if (scene.startsWith("townplan_")) {
                        TownShowcase.plans(steps, scene.substring(9));
                    } else if (scene.startsWith("drachenfels")) {
                        WildDragonShowcase.crags(steps, scene.substring(11));
                    } else if (scene.equals("creator_melee_film")) {
                        SchrolliShowcase.films(steps);
                    } else if (scene.equals("creator_melee_stern")) {
                        SchrolliShowcase.stars(steps);
                    } else if (scene.equals("creator_melee_arenen")) {
                        SchrolliShowcase.arenas(steps);
                    } else if (scene.equals("schrolli_leib")) {
                        CreatorShowcase.body(steps);
                    } else if (scene.startsWith("boss_neu")) {
                        BossLooksShowcase.looks(steps, scene.substring(8));
                    } else if (scene.startsWith("boss_ende_")) {
                        BossLooksShowcase.rise(steps, scene.substring(10));
                    } else if (scene.startsWith("boss_film_")) {
                        BossLooksShowcase.film(steps, scene.substring(10));
                    } else if (scene.startsWith("bossmotion_")) {
                        bossMotion(steps, DragonType.byId(scene.substring(11)), false);
                    } else if (scene.startsWith("bossrage_")) {
                        bossMotion(steps, DragonType.byId(scene.substring(9)), true);
                    } else if (scene.startsWith("bossmodel_")) {
                        bossModels(steps, false, DragonType.byId(scene.substring(10)));
                    } else if (scene.startsWith("bossmodelsky_")) {
                        bossModels(steps, true, DragonType.byId(scene.substring(13)));
                    } else if (scene.startsWith("shadowmap")) {
                        // shadowmap oder shadowmap_<Kantenlänge>_<Schritt>
                        String[] parts = scene.split("_");
                        ShadowShowcase.map(steps, parts.length > 1 ? Integer.parseInt(parts[1]) : 3072,
                                parts.length > 2 ? Integer.parseInt(parts[2]) : 8);
                    } else if (scene.equals("shadowplants")) {
                        ShadowShowcase.plants(steps);
                    } else if (scene.equals("shadowtab")) {
                        ShadowShowcase.tab(steps);
                    } else if (scene.equals("shadowdisplay")) {
                        int[] g = new int[1];
                        steps.add(Step.once(minecraft -> g[0] = ground));
                        ShadowShowcase.display(steps, g);
                    } else if (scene.equals("shadowcreatures")) {
                        ShadowShowcase.creatures(steps, false);
                    } else if (scene.equals("shadowcreatures_live")) {
                        ShadowShowcase.creatures(steps, true);
                    } else if (scene.equals("umbrerdebug")) {
                        ShadowShowcase.villageDebug(steps);
                    } else if (scene.equals("umbrervillage")) {
                        ShadowShowcase.village(steps, false);
                    } else if (scene.equals("umbrervillage_live")) {
                        ShadowShowcase.village(steps, true);
                    } else if (scene.equals("shadow")) {
                        ShadowShowcase.tour(steps, "");
                    } else if (scene.startsWith("shadow_")) {
                        ShadowShowcase.tour(steps, scene.substring(7));
                    }
                }
            }
        }
        steps.add(Step.waitTicks(40));
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Szenen
    // =====================================================================================

    /** Alle Blöcke der Mod in Reihen auf einer Steinplatte. */
    private static void blocks(Deque<Step> steps) {
        steps.add(Step.server(level -> {
            List<Block> blocks = new ArrayList<>();
            for (DeferredHolder<Block, ? extends Block> holder : ModBlocks.BLOCKS.getEntries()) {
                Block block = holder.value();
                if (!(block instanceof FlowerPotBlock) || block == Blocks.FLOWER_POT) {
                    blocks.add(block);
                }
            }
            int perRow = 16;
            int rows = (blocks.size() + perRow - 1) / perRow;
            fill(level, new BlockPos(-2, ground - 1, -2), new BlockPos(perRow * 2, ground - 1, rows * 3 + 1), Blocks.SMOOTH_STONE.defaultBlockState());
            for (int i = 0; i < blocks.size(); i++) {
                BlockPos pos = new BlockPos((i % perRow) * 2, ground, (i / perRow) * 3);
                place(level, pos, blocks.get(i));
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(tp(15, 12, -9, 0, 42));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(30));
        steps.add(Step.hud(false));
        steps.add(Step.screenshot("blocks_overview"));
        // Nahaufnahmen der ersten und zweiten Hälfte
        steps.add(tp(7, 6, -4, 0, 35));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("blocks_close_1"));
        steps.add(tp(23, 6, -4, 0, 35));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("blocks_close_2"));
        steps.add(tp(7, 6, 8, 0, 35));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("blocks_close_3"));
        steps.add(tp(23, 6, 8, 0, 35));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("blocks_close_4"));
        steps.add(Step.hud(true));
    }

    /** Ein kleines Fachwerkhaus aus Mod-Blöcken – zeigt, wie die Blöcke zusammenwirken. */
    private static void house(Deque<Step> steps) {
        int ox = 60;
        int oz = 0;
        int w = 9;
        int d = 7;
        steps.add(Step.server(level -> {
            BlockState stone = ModBlocks.MEDIEVAL_STONE.base().get().defaultBlockState();
            BlockState beam = ModBlocks.TIMBER_BEAM.get().defaultBlockState();
            BlockState frame = ModBlocks.TIMBER_FRAME.get().defaultBlockState();
            BlockState cross = ModBlocks.TIMBER_FRAME_CROSS.get().defaultBlockState();
            BlockState diagonal = ModBlocks.TIMBER_FRAME_DIAGONAL.get().defaultBlockState();
            BlockState floor = ModBlocks.ROUGH_FIELDSTONE.base().get().defaultBlockState();
            fill(level, new BlockPos(ox - 4, ground - 1, oz - 4), new BlockPos(ox + w + 4, ground - 1, oz + d + 4), Blocks.GRASS_BLOCK.defaultBlockState());
            fill(level, new BlockPos(ox - 1, ground - 1, oz - 1), new BlockPos(ox + w, ground - 1, oz + d), floor);
            // Erdgeschoss aus Stein, Obergeschoss in Fachwerk
            for (int y = 0; y < 7; y++) {
                for (int x = 0; x < w; x++) {
                    for (int z = 0; z < d; z++) {
                        boolean edgeX = x == 0 || x == w - 1;
                        boolean edgeZ = z == 0 || z == d - 1;
                        if (!edgeX && !edgeZ) {
                            continue;
                        }
                        BlockPos pos = new BlockPos(ox + x, ground + y, oz + z);
                        BlockState state;
                        if (y < 3) {
                            state = stone;
                        } else if (edgeX && edgeZ) {
                            state = beam; // Eckpfosten (senkrecht)
                        } else if (y == 3 || y == 6) {
                            // Schwelle und Rähm: liegende Balken entlang der Wand
                            state = beam.setValue(RotatedPillarBlock.AXIS, edgeZ ? Direction.Axis.X : Direction.Axis.Z);
                        } else {
                            int k = (x + z + y) % 3;
                            state = k == 0 ? cross : (k == 1 ? diagonal : frame);
                        }
                        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                    }
                }
            }
            // Tür und Fenster
            level.setBlock(new BlockPos(ox + 4, ground, oz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(ox + 4, ground + 1, oz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(ox + 2, ground + 4, oz), Blocks.GLASS_PANE.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(ox + 6, ground + 4, oz), Blocks.GLASS_PANE.defaultBlockState(), Block.UPDATE_CLIENTS);
            // Satteldach aus roten Dachziegeln (First entlang x)
            BlockState south = ModBlocks.RED_ROOF_TILES.stairs().get().defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
            BlockState north = ModBlocks.RED_ROOF_TILES.stairs().get().defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
            int roofBase = ground + 7;
            for (int step = 0; step <= d / 2; step++) {
                for (int x = -1; x <= w; x++) {
                    BlockPos front = new BlockPos(ox + x, roofBase + step, oz - 1 + step);
                    BlockPos back = new BlockPos(ox + x, roofBase + step, oz + d - step);
                    if (front.getZ() < back.getZ()) {
                        level.setBlock(front, south, Block.UPDATE_CLIENTS);
                        level.setBlock(back, north, Block.UPDATE_CLIENTS);
                    } else {
                        level.setBlock(front, ModBlocks.RED_ROOF_TILES.slab().get().defaultBlockState()
                                .setValue(SlabBlock.TYPE, SlabType.BOTTOM), Block.UPDATE_CLIENTS);
                    }
                }
                // Giebel mit Fachwerk füllen
                for (int z = step; z < d - step; z++) {
                    level.setBlock(new BlockPos(ox, roofBase + step, oz + z), frame, Block.UPDATE_CLIENTS);
                    level.setBlock(new BlockPos(ox + w - 1, roofBase + step, oz + z), frame, Block.UPDATE_CLIENTS);
                }
            }
            // Ein paar Blumen und Feldfrüchte vor dem Haus
            int i = 0;
            for (var flower : ModBlocks.FLOWERS.keySet()) {
                level.setBlock(new BlockPos(ox + 1 + i * 2, ground, oz - 3), flower.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                i++;
            }
            for (int c = 0; c < ModBlocks.CROPS.size(); c++) {
                CropBlock crop = ModBlocks.CROPS.get(c).get();
                for (int z = 0; z < 3; z++) {
                    BlockPos soil = new BlockPos(ox + w + 2 + c, ground - 1, oz + 1 + z);
                    level.setBlock(soil, Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.setBlock(soil.above(), crop.getStateForAge(crop.getMaxAge()), Block.UPDATE_CLIENTS);
                }
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(tp(ox - 7, 6, oz - 12, -30, 18));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(30));
        steps.add(Step.hud(false));
        steps.add(Step.screenshot("house_front"));
        steps.add(tp(ox + w + 9, 8, oz + d + 9, 135, 22));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("house_back"));
        steps.add(Step.hud(true));
    }

    /**
     * Das Erzähl-Intro mit Screenshots an den wichtigen Stellen (am besten zusammen mit "terrain"): Zeitpunkte relativ zu
     * den Zeilen des Erzählers in der Sprache des Spiels (Zeile, Versatz in Sekunden).
     */
    private static void intro(Deque<Step> steps) {
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> IntroController.request()));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof IntroScreen, 200));
        double[][] marks = {
                {0, 0.5}, {0, 3.0}, {1, 1.2}, {1, 3.6}, {1, 7.0}, {2, 1.5}, {2, 4.5}, {2, 8.0}, {3, 0.4}, {3, 1.9}, {3, 3.6}, {3, 6.0},
                {4, 1.6}, {4, 4.6}, {4, 7.0}, {4, 8.4}, {4, 9.4}, {4, 10.4}, {5, 0.8}, {5, 2.8}, {5, 4.1}, {5, 4.4}, {5, 4.8}, {6, 1.6}, {6, 4.4},
                {6, 6.6}, {6, 8.4}, {7, 0.6}, {7, 3.0}, {7, 6.0}, {8, 0.6}, {8, 2.0}, {9, 0.0}, {9, 1.0}, {9, 1.7}, {9, 2.7},
                // die Schlussbilder (−1: Takte ab dem Einsatz des Orchesters) und der Titel
                {-1, 0.1}, {-1, 0.35}, {-1, 0.6}, {-1, 0.9}, {-1, 1.2}, {-1, 1.55}, {-1, 1.75}, {-1, 1.95}, {-1, 2.2}, {-1, 2.5}, {-1, 2.72},
                {-1, 2.9}, {-1, 3.1}, {-1, 3.4}, {-1, 3.8}, {-1, 4.2}, {-1, 4.6}, {-1, 5.4}, {-1, 6.4}};
        double[] at = new double[marks.length];
        for (int i = 0; i < marks.length; i++) {
            int index = i;
            steps.add(Step.until(() -> {
                if (at[0] <= 0.0) {
                    IntroScript script = IntroScript.load(Minecraft.getInstance().getResourceManager());
                    java.util.List<IntroScript.Line> lines = script == null ? java.util.List.of()
                            : script.linesFor(Minecraft.getInstance().getLanguageManager().getSelected());
                    for (int k = 0; k < marks.length; k++) {
                        int line = (int) marks[k][0];
                        if (line < 0) {
                            IntroScript.Finale last = script == null ? null : script.finale();
                            at[k] = last == null ? 0.5 : last.start() + marks[k][1] * last.bar();
                            continue;
                        }
                        double base = line < lines.size() ? lines.get(line).start() : 6.0 + line * 7.0;
                        at[k] = Math.max(0.5, base + marks[k][1]);
                    }
                }
                return Minecraft.getInstance().gui.screen() instanceof IntroScreen intro && intro.elapsed() >= at[index];
            }, 3000));
            steps.add(Step.screenshot("intro_%02d".formatted(i + 1)));
        }
        steps.add(Step.until(() -> !(Minecraft.getInstance().gui.screen() instanceof IntroScreen), 600));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("intro_after"));
    }

    /** Kapitelkarten mit dem Erzähler: Kapitel I, ein gefallener Drache (zwei Zeilen) und nur der Erzähler (Krönung). */
    private static void cards(Deque<Step> steps) {
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.story.ChapterCardOverlay.clear()));
        steps.add(Step.server(level -> level.players().forEach(player -> io.github.sirschrolli.kingdomsatwar.story.Story.sendCard(player,
                io.github.sirschrolli.kingdomsatwar.story.Chapter.KINGDOM, -1))));
        steps.add(Step.waitTicks(90));
        steps.add(Step.screenshot("card_kingdom"));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.story.ChapterCardOverlay.clear()));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> level.players().forEach(player -> io.github.sirschrolli.kingdomsatwar.story.Story.sendCard(player,
                io.github.sirschrolli.kingdomsatwar.story.Chapter.DRAGON_4, DragonType.WATER.ordinal()))));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("card_fallen_1"));
        steps.add(Step.waitTicks(150));
        steps.add(Step.screenshot("card_fallen_2"));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.story.ChapterCardOverlay.clear()));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> level.players().forEach(player -> io.github.sirschrolli.kingdomsatwar.story.Story.narrate(player,
                "crowned"))));
        steps.add(Step.waitTicks(70));
        steps.add(Step.screenshot("card_crowned"));
    }

    /** Die Chronik in jedem Kapitel (mit erdachtem Stand) und die Titelkarten der Kapitel, die seit 1.0 Beta 17 dazugehören. */
    private static void chronicle(Deque<Step> steps) {
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN)));
        steps.add(Step.waitTicks(40));
        var all = io.github.sirschrolli.kingdomsatwar.story.Chapter.values();
        for (var chapter : all) {
            if (chapter.isDragon() && chapter.dragonIndex() != 0 && chapter.dragonIndex() != 2) {
                continue;
            }
            steps.add(Step.screen(minecraft -> new io.github.sirschrolli.kingdomsatwar.client.story.ChronicleScreen(chronicleAt(chapter))));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(15));
            steps.add(Step.screenshot("chronik_%02d_%s".formatted(chapter.ordinal(), chapter.id())));
        }
        // seit 1.1: wer bei einem Freund mitregiert, liest im Kapitel der Krone, wie es für ihn weitergeht
        var crown = chronicleAt(io.github.sirschrolli.kingdomsatwar.story.Chapter.CROWN);
        steps.add(Step.screen(minecraft -> new io.github.sirschrolli.kingdomsatwar.client.story.ChronicleScreen(new io.github.sirschrolli.kingdomsatwar.story
                .ChronicleData(crown.chapter(), crown.flags(), crown.defeated(), crown.sealBroken(), crown.circle(), crown.target(), 0, crown.dragons()))));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot("chronik_mitregent"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.waitTicks(10));
        for (var chapter : List.of(io.github.sirschrolli.kingdomsatwar.story.Chapter.KINGDOM, io.github.sirschrolli.kingdomsatwar.story.Chapter.CHRONICLE,
                io.github.sirschrolli.kingdomsatwar.story.Chapter.NYXAR, io.github.sirschrolli.kingdomsatwar.story.Chapter.VOID,
                io.github.sirschrolli.kingdomsatwar.story.Chapter.CREATOR, io.github.sirschrolli.kingdomsatwar.story.Chapter.END)) {
            steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.story.ChapterCardOverlay.clear()));
            steps.add(Step.waitTicks(25));
            steps.add(Step.server(level -> level.players().forEach(player -> io.github.sirschrolli.kingdomsatwar.story.Story.sendCard(player, chapter, -1))));
            steps.add(Step.waitTicks(90));
            steps.add(Step.screenshot("karte_" + chapter.id()));
        }
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.story.ChapterCardOverlay.clear()));
    }

    /** Ein erdachter Stand der Geschichte für die Bilder der Chronik. */
    private static io.github.sirschrolli.kingdomsatwar.story.ChronicleData chronicleAt(io.github.sirschrolli.kingdomsatwar.story.Chapter chapter) {
        var flags = java.util.EnumSet.of(io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.CHRONICLE_READ,
                io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.TOWN_FOUNDED);
        int at = chapter.ordinal();
        java.util.function.BiConsumer<io.github.sirschrolli.kingdomsatwar.story.Chapter, io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag> reached =
                (from, flag) -> {
                    if (at >= from.ordinal()) {
                        flags.add(flag);
                    }
                };
        reached.accept(io.github.sirschrolli.kingdomsatwar.story.Chapter.CHRONICLE, io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.RECRUITED);
        reached.accept(io.github.sirschrolli.kingdomsatwar.story.Chapter.DRAGON_1, io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.FOUND_CIRCLE);
        reached.accept(io.github.sirschrolli.kingdomsatwar.story.Chapter.NYXAR, io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.ENTERED_SHADOW);
        reached.accept(io.github.sirschrolli.kingdomsatwar.story.Chapter.CROWN, io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.NYXAR_DEFEATED);
        reached.accept(io.github.sirschrolli.kingdomsatwar.story.Chapter.VOID, io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.CROWNED);
        reached.accept(io.github.sirschrolli.kingdomsatwar.story.Chapter.VOID, io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.ENTERED_VOID);
        reached.accept(io.github.sirschrolli.kingdomsatwar.story.Chapter.ABYSS, io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.KING_DEFEATED);
        reached.accept(io.github.sirschrolli.kingdomsatwar.story.Chapter.CREATOR, io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.EATER_DEFEATED);
        reached.accept(io.github.sirschrolli.kingdomsatwar.story.Chapter.END, io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.CREATOR_DEFEATED);
        int bits = 0;
        for (var flag : flags) {
            bits |= 1 << flag.ordinal();
        }
        int defeated = chapter.isDragon() ? chapter.dragonIndex() : at > io.github.sirschrolli.kingdomsatwar.story.Chapter.DRAGON_6.ordinal() ? 6 : 0;
        List<io.github.sirschrolli.kingdomsatwar.story.ChronicleData.Dragon> dragons = new java.util.ArrayList<>();
        for (DragonType type : io.github.sirschrolli.kingdomsatwar.item.DragonCompassItem.ORDER) {
            int i = dragons.size();
            boolean free = i < defeated;
            dragons.add(new io.github.sirschrolli.kingdomsatwar.story.ChronicleData.Dragon(type, free ? 2 : i == defeated ? 1 : 0, i <= defeated,
                    free && i < defeated - (chapter.isDragon() ? 1 : 0), new io.github.sirschrolli.kingdomsatwar.story.ChronicleData.Place((i * 3 + 1) % 8,
                            420 + i * 310)));
        }
        return new io.github.sirschrolli.kingdomsatwar.story.ChronicleData(at, bits, defeated, defeated == 6 && !chapter.isDragon(),
                new io.github.sirschrolli.kingdomsatwar.story.ChronicleData.Place(1, 260), new io.github.sirschrolli.kingdomsatwar.story.ChronicleData.Place(5, 840),
                at >= io.github.sirschrolli.kingdomsatwar.story.Chapter.CROWN.ordinal() ? 7 : 2, List.copyOf(dragons));
    }

    /** Drachen-Boss Pyrrhon: Erwachen aus dem Lavasee, Kampf gegen Soldaten (Odem, Flug, Meteorregen), Tod und Ei. */
    private static void boss(Deque<Step> steps) {
        int ox = 600;
        int oz = 0;
        DragonBossEntity[] boss = new DragonBossEntity[1];
        steps.add(tp(ox, 30, oz - 40, 0, 30));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.waitTicks(40));
        steps.add(Step.command("time set 12600"));
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(ox - 45, ground - 3, oz - 45), new BlockPos(ox + 45, ground - 1, oz + 45), Blocks.BASALT.defaultBlockState());
            fill(level, new BlockPos(ox - 45, ground, oz - 45), new BlockPos(ox + 45, ground + 30, oz + 45), Blocks.AIR.defaultBlockState());
            for (BlockPos pos : BlockPos.betweenClosed(ox - 6, ground - 3, oz - 6, ox + 6, ground - 1, oz + 6)) {
                if (pos.distSqr(new BlockPos(ox, pos.getY(), oz)) <= 30) {
                    level.setBlock(pos, Blocks.LAVA.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            for (int i = 0; i < 40; i++) {
                double a = i * Math.PI * 2 / 40;
                BlockPos p = new BlockPos(ox + (int) Math.round(Math.cos(a) * 30), ground, oz + (int) Math.round(Math.sin(a) * 30));
                fill(level, p, p.above(2 + (i % 3)), Blocks.BLACKSTONE.defaultBlockState());
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            var b = ModEntities.PYRRHON.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            BlockPos home = new BlockPos(ox, ground, oz);
            b.snapTo(ox + 0.5, ground - 11, oz + 0.5, 180, 0);
            b.yBodyRot = 180;
            b.yHeadRot = 180;
            level.addFreshEntity(b);
            b.beginAwakening(level, home);
            boss[0] = b;
        }));
        // Erwachen: von unten, nah am Lavasee
        steps.add(tp(ox + 3.5, 1.6, oz - 19, 5, -14));
        steps.add(Step.hud(false));
        for (double at : new double[] {3.2, 5.0, 6.9, 7.8}) {
            steps.add(Step.until(() -> boss[0] != null && boss[0].getStateTicks() >= at * 20, 400));
            steps.add(Step.screenshot("boss_awaken_" + (int) (at * 10)));
        }
        steps.add(Step.until(() -> boss[0].getBossState() == DragonBossEntity.State.FIGHT, 200));
        // Soldaten treten an
        steps.add(Step.server(level -> {
            SoldierType[] types = {SoldierType.KNIGHT, SoldierType.SWORDSMAN, SoldierType.ARCHER, SoldierType.SWORDSMAN, SoldierType.KNIGHT,
                    SoldierType.ARCHER, SoldierType.CAPTAIN};
            for (int i = 0; i < types.length; i++) {
                SoldierEntity s = ModEntities.SOLDIERS.get(types[i]).get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                s.snapTo(ox - 12 + i * 4 + 0.5, ground, oz - 18.5, 0, 0);
                s.finalizeSpawn(level, level.getCurrentDifficultyAt(s.blockPosition()), net.minecraft.world.entity.EntitySpawnReason.COMMAND, null);
                s.setPersistenceRequired();
                level.addFreshEntity(s);
            }
        }));
        steps.add(tp(ox + 2.5, 7, oz - 36, 0, 6));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("boss_fight_bar"));
        steps.add(Step.hud(false));
        // Seitenansicht in voller Länge
        steps.add(near(boss, 0, 30, 3, 4));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("boss_profile"));
        // Odem, von schräg vorn und tief
        steps.add(forceAttack(boss, BossAnims.BREATH));
        steps.add(near(boss, 20, 12, 1.5, 6));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("boss_breath_charge"));
        steps.add(Step.waitTicks(22));
        steps.add(Step.screenshot("boss_breath"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("boss_breath_2"));
        steps.add(Step.waitTicks(40));
        steps.add(forceAttack(boss, BossAnims.ROAR));
        steps.add(near(boss, 16, -4, 1.0, 8));
        steps.add(Step.waitTicks(18));
        steps.add(Step.screenshot("boss_roar"));
        steps.add(Step.waitTicks(30));
        steps.add(forceAttack(boss, BossAnims.BITE));
        steps.add(near(boss, 13, 9, 2.5, 6));
        steps.add(Step.waitTicks(11));
        steps.add(Step.screenshot("boss_bite"));
        steps.add(Step.waitTicks(30));
        steps.add(forceAttack(boss, BossAnims.TAKE_OFF));
        steps.add(near(boss, 26, 22, 2, 6));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("boss_takeoff"));
        steps.add(Step.waitTicks(50));
        steps.add(tp(ox + 0.5, 1.6, oz + 4.5, 180, -38));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("boss_flying_below"));
        steps.add(Step.server(level -> boss[0].setHealth(boss[0].getMaxHealth() * 0.5f)));
        steps.add(Step.waitTicks(20));
        steps.add(forceAttack(boss, BossAnims.RAIN));
        steps.add(tp(ox + 26.5, 10, oz - 26, 45, 0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("boss_meteor_rain"));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("boss_meteor_rain_2"));
        steps.add(Step.waitTicks(60));
        steps.add(forceAttack(boss, BossAnims.LAND));
        steps.add(Step.until(() -> !boss[0].isFlying(), 200));
        steps.add(Step.waitTicks(4));
        steps.add(near(boss, 22, 10, 2, 5));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("boss_landed"));
        // Der Todesstoß
        steps.add(Step.server(level -> {
            boss[0].setHealth(1.0f);
            boss[0].hurtServer(level, level.damageSources().magic(), 100.0f);
        }));
        steps.add(near(boss, 20, 14, 3, 3));
        for (double at : new double[] {0.8, 2.6, 4.5, 7.8}) {
            steps.add(Step.until(() -> boss[0].deathTime >= at * 20, 300));
            steps.add(Step.screenshot("boss_death_" + (int) (at * 10)));
        }
        steps.add(Step.until(() -> boss[0].isRemoved(), 200));
        steps.add(Step.waitTicks(30));
        steps.add(tp(ox + 0.5, 4, oz - 9, 0, 22));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("boss_egg"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.hud(true));
    }

    /** Kamera relativ zum Boss: {@code forward} Blöcke vor ihm, {@code side} nach links, {@code up} hoch, Blick auf seine Mitte. */
    private static Step near(DragonBossEntity[] boss, double forward, double side, double up, double lookHeight) {
        return Step.once(minecraft -> {
            DragonBossEntity b = boss[0];
            if (b == null) {
                return;
            }
            net.minecraft.world.phys.Vec3 f = net.minecraft.world.phys.Vec3.directionFromRotation(0, b.yBodyRot);
            net.minecraft.world.phys.Vec3 left = new net.minecraft.world.phys.Vec3(f.z, 0, -f.x);
            net.minecraft.world.phys.Vec3 cam = b.position().add(f.scale(forward)).add(left.scale(side)).add(0, up, 0);
            net.minecraft.world.phys.Vec3 look = b.position().add(0, lookHeight, 0).subtract(cam);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, look.horizontalDistance()) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f",
                    cam.x, cam.y, cam.z, yaw, pitch));
        });
    }

    private static Step forceAttack(DragonBossEntity[] boss, String name) {
        return Step.server(level -> {
            DragonBossEntity b = boss[0];
            BossAttack attack = b.findAttack(name);
            net.minecraft.world.entity.LivingEntity target = b.getTarget();
            if (target == null) {
                target = level.getEntitiesOfClass(SoldierEntity.class, b.getBoundingBox().inflate(60)).stream().findFirst().orElse(null);
            }
            if (attack != null && target != null) {
                b.startAttack(level, attack, target);
            }
        });
    }

    private static Step forceAttack(DragonBossEntity[] boss, int anim) {
        return Step.server(level -> {
            DragonBossEntity b = boss[0];
            BossAttack attack = b.findAttack(anim);
            net.minecraft.world.entity.LivingEntity target = b.getTarget();
            if (target == null) {
                target = level.getEntitiesOfClass(SoldierEntity.class, b.getBoundingBox().inflate(60)).stream().findFirst().orElse(null);
            }
            if (attack != null && target != null) {
                b.startAttack(level, attack, target);
            }
        });
    }

    /** Mauerproben (3x3 Blöcke) aus der Nähe – zum Vergleichen der Texturen. Kamera schaut nach Norden. */
    private static void samples(Deque<Step> steps) {
        int ox = 120;
        int oz = 0;
        // erst hinfliegen, damit alle Chunks geladen sind, bevor gebaut und fotografiert wird
        steps.add(tp(ox + 60.5, 30.0, oz + 9.0, 180, 30));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(ox - 4, ground - 1, oz - 6), new BlockPos(ox + 140, ground - 1, oz + 12), Blocks.GRASS_BLOCK.defaultBlockState());
            // 1) acht Stein-Sets in zwei Gruppen
            List<BuildingSet> stones = List.of(ModBlocks.MEDIEVAL_STONE, ModBlocks.ROUGH_FIELDSTONE, ModBlocks.HEWN_SANDSTONE,
                    ModBlocks.DARK_STONE_BRICKS, ModBlocks.LIMESTONE_BRICKS, ModBlocks.WEATHERED_STONE_BRICKS,
                    ModBlocks.MOSSY_WALL_STONES, ModBlocks.CRACKED_STONE_BLOCKS);
            for (int i = 0; i < stones.size(); i++) {
                int gx = ox + (i / 4) * 20 + (i % 4) * 4;
                wall(level, gx, oz, uniform(stones.get(i).base().get().defaultBlockState()));
            }
            // 2) Holz: Fachwerk, Balken, Säule
            BlockState frame = ModBlocks.TIMBER_FRAME.get().defaultBlockState();
            BlockState cross = ModBlocks.TIMBER_FRAME_CROSS.get().defaultBlockState();
            BlockState diagonal = ModBlocks.TIMBER_FRAME_DIAGONAL.get().defaultBlockState();
            int wx = ox + 40;
            wall(level, wx, oz, new BlockState[][] {{diagonal, frame, diagonal}, {cross, frame, cross}, {frame, cross, frame}});
            wall(level, wx + 4, oz, uniform(ModBlocks.TIMBER_BEAM.get().defaultBlockState()));
            for (int y = 0; y < 3; y++) {
                level.setBlock(new BlockPos(wx + 9, ground + y, oz), ModBlocks.STONE_PILLAR.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(wx + 11, ground + y, oz), ModBlocks.STONE_PILLAR.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            // 3) sechs kleine Dächer (fallen zur Kamera hin ab)
            List<BuildingSet> roofs = List.of(ModBlocks.RED_ROOF_TILES, ModBlocks.BROWN_ROOF_TILES, ModBlocks.LIGHT_ROOF_TILES,
                    ModBlocks.DARK_SLATE_SHINGLES, ModBlocks.WOODEN_SHINGLES, ModBlocks.COPPER_ROOF);
            for (int i = 0; i < roofs.size(); i++) {
                int rx = ox + 60 + (i / 3) * 20 + (i % 3) * 4;
                BlockState stairs = roofs.get(i).stairs().get().defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
                BlockState full = roofs.get(i).base().get().defaultBlockState();
                for (int step = 0; step < 3; step++) {
                    for (int x = 0; x < 3; x++) {
                        level.setBlock(new BlockPos(rx + x, ground + step, oz + 2 - step), stairs, Block.UPDATE_CLIENTS);
                        for (int below = 0; below < step; below++) {
                            level.setBlock(new BlockPos(rx + x, ground + below, oz + 2 - step), full, Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
            // 4) Erze (oben Stein, Mitte Tiefenschiefer) und Rohstoffblöcke (unten)
            int ex = ox + 100;
            List<Block> stoneOres = List.of(ModBlocks.CARBON_ORE.get(), ModBlocks.GEMSTONE_ORE.get(), ModBlocks.KONTERIT_ORE.get(),
                    ModBlocks.AETHERIT_ORE.get(), ModBlocks.DRACONIUM_ORE.get(), ModBlocks.WYVERNIT_ORE.get(), Blocks.STONE);
            List<Block> deepOres = List.of(ModBlocks.DEEPSLATE_CARBON_ORE.get(), ModBlocks.DEEPSLATE_GEMSTONE_ORE.get(),
                    ModBlocks.DEEPSLATE_KONTERIT_ORE.get(), ModBlocks.DEEPSLATE_AETHERIT_ORE.get(), ModBlocks.DEEPSLATE_DRACONIUM_ORE.get(),
                    Blocks.DEEPSLATE, Blocks.DEEPSLATE);
            List<Block> storage = List.of(ModBlocks.CARBON_BLOCK.get(), ModBlocks.GEMSTONE_BLOCK.get(), ModBlocks.KONTERIT_BLOCK.get(),
                    ModBlocks.AETHERIT_BLOCK.get(), ModBlocks.DRACONIUM_BLOCK.get(), ModBlocks.WYVERNIT_BLOCK.get(), ModBlocks.STEEL_BLOCK.get());
            for (int i = 0; i < 7; i++) {
                level.setBlock(new BlockPos(ex + i, ground + 2, oz), stoneOres.get(i).defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(ex + i, ground + 1, oz), deepOres.get(i).defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(ex + i, ground, oz), storage.get(i).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            // 5) Dracheneier: alle Arten, dahinter ein Feuerei in jeder Brutstufe
            int gx = ox + 120;
            int k = 0;
            for (var egg : ModBlocks.DRAGON_EGGS.values()) {
                level.setBlock(new BlockPos(gx + k, ground, oz + 2), egg.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                k++;
            }
            var fire = ModBlocks.DRAGON_EGGS.get(DragonType.FIRE).get();
            for (int h = 0; h <= 3; h++) {
                level.setBlock(new BlockPos(gx + 1 + h, ground, oz), fire.defaultBlockState().setValue(
                        io.github.sirschrolli.kingdomsatwar.block.ElementalDragonEggBlock.HATCH, h), Block.UPDATE_CLIENTS);
            }
        }));
        steps.add(Step.waitTicks(40));
        String[] names = {"samples_stone_1", "samples_stone_2", "samples_wood", "samples_roof_1", "samples_roof_2", "samples_ores", "samples_eggs"};
        double[][] cams = { // x, dy, z, yaw, pitch
            {ox + 7.5, 1.6, oz + 9.0, 180, 4}, {ox + 27.5, 1.6, oz + 9.0, 180, 4}, {ox + 46.5, 1.6, oz + 9.0, 180, 4},
            {ox + 65.5, 4.2, oz + 9.5, 180, 22}, {ox + 85.5, 4.2, oz + 9.5, 180, 22},
            {ox + 103.5, 1.6, oz + 6.5, 180, 4}, {ox + 123.5, 1.4, oz + 4.6, 180, 25},
        };
        for (int i = 0; i < names.length; i++) {
            steps.add(tp(cams[i][0], cams[i][1], cams[i][2], (float) cams[i][3], (float) cams[i][4]));
            steps.add(Step.waitForChunks(200));
            steps.add(Step.waitTicks(i == 0 ? 40 : 25));
            steps.add(Step.hud(false));
            steps.add(Step.screenshot(names[i]));
        }
        steps.add(Step.hud(true));
    }

    private static void wall(ServerLevel level, int x0, int z, BlockState[][] wall) {
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                level.setBlock(new BlockPos(x0 + x, ground + 2 - y, z), wall[y][x], Block.UPDATE_CLIENTS);
            }
        }
    }

    private static BlockState[][] uniform(BlockState state) {
        return new BlockState[][] {{state, state, state}, {state, state, state}, {state, state, state}};
    }

    /** Alle Drachenarten, alle Wachstumsstufen, Flug-, Sitz- und Odem-Haltung. */
    private static void dragons(Deque<Step> steps) {
        int oz = 40;
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(-6, ground - 1, oz - 6), new BlockPos(46, ground - 1, oz + 40), Blocks.GRASS_BLOCK.defaultBlockState());
            DragonType[] types = DragonType.values();
            // Reihe 1: sechs ausgewachsene Drachen, seitlich (Blick nach Osten)
            for (int i = 0; i < types.length; i++) {
                spawnDragon(level, types[i], DragonStage.ADULT, new BlockPos(i * 7, ground, oz), -90, d -> { });
            }
            // Reihe 2: alle Wachstumsstufen des Feuerdrachen
            DragonStage[] stages = DragonStage.values();
            for (int i = 0; i < stages.length; i++) {
                spawnDragon(level, DragonType.FIRE, stages[i], new BlockPos(i * 7, ground, oz + 12), -90, d -> { });
            }
            // Reihe 3: fliegend, sitzend, Odem
            spawnDragon(level, DragonType.ICE, DragonStage.ADULT, new BlockPos(0, ground + 3, oz + 24), -90, d -> d.setFlying(true));
            spawnDragon(level, DragonType.NATURE, DragonStage.ADULT, new BlockPos(9, ground, oz + 24), -90,
                    d -> { d.setOrderedToSit(true); d.setInSittingPose(true); });
            spawnDragon(level, DragonType.FIRE, DragonStage.ELDER, new BlockPos(18, ground, oz + 24), -90, d -> d.startBreath(null));
            spawnDragon(level, DragonType.LIGHTNING, DragonStage.ADULT, new BlockPos(27, ground + 3, oz + 24), 180, d -> d.setFlying(true));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(tp(17, 7, oz - 14, 0, 20));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(20));
        steps.add(Step.hud(false));
        steps.add(Step.screenshot("dragons_adults"));
        steps.add(tp(14, 5, oz + 3, 0, 18));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("dragons_stages"));
        steps.add(tp(14, 7, oz + 13, 0, 18));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> DragonEntity.nearby(level, new net.minecraft.world.phys.Vec3(18, ground, oz + 24), 4)
                .forEach(d -> d.startBreath(null))));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("dragons_poses"));
        steps.add(Step.waitTicks(7));
        steps.add(Step.screenshot("dragons_poses_2"));
        // Nahaufnahme Kopf
        steps.add(tp(3, 4, oz - 5, -20, 10));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("dragon_closeup"));
        steps.add(Step.hud(true));
    }

    /** Nahaufnahmen einzelner Wesen (schräg von vorn, bei Tag) – zum Beurteilen von Modell und Textur. */
    private static void mobClose(Deque<Step> steps) {
        int oz = 260;
        record Shot(String name, net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type,
                    double dist, double dy, java.util.function.Consumer<net.minecraft.world.entity.Mob> setup) { }
        List<Shot> shots = List.of(
                new Shot("troll", ModEntities.CAVE_TROLL.get(), 5.5, 1.2, m -> { }),
                new Shot("lindworm", ModEntities.LINDWORM.get(), 6.5, 1.0, m -> { }),
                new Shot("boar", ModEntities.WILD_BOAR.get(), 3.2, 0.2, m -> { }),
                new Shot("deer", ModEntities.DEER.get(), 4.2, 0.6, m -> ((io.github.sirschrolli.kingdomsatwar.entity.creature.DeerEntity) m).setStag(true)),
                new Shot("goose", ModEntities.GOOSE.get(), 2.4, -0.2, m -> { }),
                new Shot("wisp", ModEntities.WILL_O_WISP.get(), 2.6, 0.4, m -> m.setNoGravity(true)),
                new Shot("vineling", ModEntities.VINELING.get(), 3.2, 0.3, m -> { }),
                new Shot("stalker", ModEntities.SHADE_STALKER.get(), 3.8, 0.9, m -> { }),
                new Shot("crawler", ModEntities.CRYSTAL_CRAWLER.get(), 3.0, 0.2, m -> { }),
                new Shot("moonstag", ModEntities.MOON_STAG.get(), 4.2, 0.6, m -> { }),
                new Shot("moth", ModEntities.GLIMMER_MOTH.get(), 2.0, 0.0, m -> m.setNoGravity(true)),
                new Shot("umbrer", ModEntities.UMBRER.get(), 3.0, 0.4, m -> { }),
                new Shot("umbrer_guard", ModEntities.UMBRER_GUARD.get(), 3.0, 0.4, m -> { }),
                new Shot("bandit", ModEntities.BANDIT.get(), 3.0, 0.4, m -> { }),
                new Shot("bandit_archer", ModEntities.BANDIT_ARCHER.get(), 3.0, 0.4, m -> { }));
        steps.add(Step.command("difficulty easy"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(-6, ground - 1, oz - 10), new BlockPos(shots.size() * 12 + 6, ground - 1, oz + 10),
                    Blocks.GRASS_BLOCK.defaultBlockState());
            fill(level, new BlockPos(-6, ground, oz - 10), new BlockPos(shots.size() * 12 + 6, ground + 8, oz + 10),
                    Blocks.AIR.defaultBlockState());
            for (int i = 0; i < shots.size(); i++) {
                Shot s = shots.get(i);
                spawnCreature(level, s.type(), i * 12, oz, 0, m -> s.setup().accept(m));
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(false));
        for (int i = 0; i < shots.size(); i++) {
            Shot s = shots.get(i);
            double x = i * 12 + 0.5;
            steps.add(tp(x + s.dist() * 0.45, s.dy(), oz + 0.5 + s.dist(), 155, 8));
            steps.add(Step.waitForChunks(200));
            steps.add(Step.waitTicks(i == 0 ? 80 : 25));
            steps.add(Step.screenshot("mob_" + s.name()));
        }
        steps.add(Step.hud(true));
    }

    /**
     * Alle Rüstungs-Sätze auf Rüstungsständern (mit passender Waffe) und als Baby-Zombies (eigene Baby-Textur):
     * Gesamtansicht, drei Nahaufnahmen von vorn, Rückseite und die Babys.
     */
    private static void armor(Deque<Step> steps) {
        int oz = 180;
        steps.add(Step.command("difficulty easy"));
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(-6, ground - 1, oz - 12), new BlockPos(50, ground - 1, oz + 18), Blocks.STONE_BRICKS.defaultBlockState());
            fill(level, new BlockPos(-6, ground, oz - 12), new BlockPos(50, ground + 8, oz + 18), Blocks.AIR.defaultBlockState());
            List<List<Item>> sets = new ArrayList<>();
            // Vergleich: drei Vanilla-Rüstungen vorneweg
            sets.add(List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, Items.IRON_SWORD));
            sets.add(List.of(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS,
                    Items.DIAMOND_SWORD));
            sets.add(List.of(Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS,
                    Items.NETHERITE_BOOTS, Items.NETHERITE_SWORD));
            sets.add(List.of(ModItems.STEEL_HELMET.get(), ModItems.STEEL_CHESTPLATE.get(), ModItems.STEEL_LEGGINGS.get(),
                    ModItems.STEEL_BOOTS.get(), ModItems.STEEL_SWORD.get()));
            sets.add(List.of(ModItems.KONTERIT_HELMET.get(), ModItems.KONTERIT_CHESTPLATE.get(), ModItems.KONTERIT_LEGGINGS.get(),
                    ModItems.KONTERIT_BOOTS.get(), ModItems.STEEL_AXE.get()));
            sets.add(List.of(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHTSTEEL_HELMET.get(),
                    io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHTSTEEL_CHESTPLATE.get(),
                    io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHTSTEEL_LEGGINGS.get(),
                    io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHTSTEEL_BOOTS.get(),
                    io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHTSTEEL_SWORD.get()));
            sets.add(List.of(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.ABYSSITE_HELMET.get(),
                    io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.ABYSSITE_CHESTPLATE.get(),
                    io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.ABYSSITE_LEGGINGS.get(),
                    io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.ABYSSITE_BOOTS.get(),
                    io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.ABYSSITE_SWORD.get()));
            for (DragonType type : DragonType.values()) {
                var set = ModItems.DRAGON_SCALE_ARMOR.get(type);
                sets.add(List.of(set.get(0).get(), set.get(1).get(), set.get(2).get(), set.get(3).get(),
                        type == DragonType.FIRE ? ModItems.DRACONIUM_SWORD.get() : type == DragonType.EARTH
                                ? ModItems.DRACONIUM_AXE.get() : Items.AIR));
            }
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
            for (int i = 0; i < sets.size(); i++) {
                ArmorStand stand = EntityTypes.ARMOR_STAND.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                if (stand == null) {
                    continue;
                }
                stand.setShowArms(true);
                stand.setNoBasePlate(true);
                stand.setRightArmPose(new Rotations(-20, 0, 10));
                for (int j = 0; j < slots.length; j++) {
                    stand.setItemSlot(slots[j], new ItemStack(sets.get(i).get(j)));
                }
                stand.snapTo(i * 2 + 0.5, ground, oz + 0.5, 0, 0);
                stand.setYBodyRot(0);
                level.addFreshEntity(stand);
                // dieselbe Rüstung an einem Baby-Zombie (eigene Baby-Textur)
                final List<Item> set = sets.get(i);
                spawnCreature(level, net.minecraft.world.entity.EntityTypes.ZOMBIE, i * 2, oz + 6, 0, z -> {
                    z.setBaby(true);
                    z.setSilent(true);
                    for (int j = 0; j < 4; j++) {
                        z.setItemSlot(slots[j], new ItemStack(set.get(j)));
                    }
                });
            }
        }));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(false));
        steps.add(tp(12.5, 2.5, oz + 16.0, 180, 10));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(100));
        steps.add(Step.screenshot("armor_all"));
        double[] groups = {3.0, 9.0, 15.0, 21.0};
        for (int k = 0; k < groups.length; k++) {
            steps.add(tp(groups[k] + 0.5, 0, oz + 4.6, 180, 4));
            steps.add(Step.waitTicks(25));
            steps.add(Step.screenshot("armor_front_" + k));
        }
        steps.add(tp(4.5, 0, oz - 3.6, 0, 4));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("armor_back"));
        steps.add(tp(13.5, 0, oz - 3.6, 0, 4));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("armor_back_2"));
        steps.add(tp(5.0, 0, oz + 10.0, 180, 22));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("armor_babies"));
        steps.add(tp(17.0, 0, oz + 10.0, 180, 22));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("armor_babies_2"));
        steps.add(Step.hud(true));
    }

    /** Rüstungen auf Rüstungsständern (vorne und hinten), Drachen mit Panzer und Waffen in der Hand. */
    private static void equipment(Deque<Step> steps) {
        int oz = 140;
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(-6, ground - 1, oz - 30), new BlockPos(40, ground - 1, oz + 12), Blocks.GRASS_BLOCK.defaultBlockState());
            fill(level, new BlockPos(-6, ground, oz - 30), new BlockPos(40, ground + 8, oz + 12), Blocks.AIR.defaultBlockState());
            List<List<Item>> sets = new ArrayList<>();
            sets.add(List.of(ModItems.STEEL_HELMET.get(), ModItems.STEEL_CHESTPLATE.get(), ModItems.STEEL_LEGGINGS.get(),
                    ModItems.STEEL_BOOTS.get(), ModItems.STEEL_SWORD.get()));
            sets.add(List.of(ModItems.KONTERIT_HELMET.get(), ModItems.KONTERIT_CHESTPLATE.get(), ModItems.KONTERIT_LEGGINGS.get(),
                    ModItems.KONTERIT_BOOTS.get(), ModItems.STEEL_PICKAXE.get()));
            for (DragonType type : DragonType.values()) {
                var set = ModItems.DRAGON_SCALE_ARMOR.get(type);
                sets.add(List.of(set.get(0).get(), set.get(1).get(), set.get(2).get(), set.get(3).get(),
                        type == DragonType.FIRE ? ModItems.DRACONIUM_SWORD.get() : type == DragonType.EARTH
                                ? ModItems.DRACONIUM_AXE.get() : Items.AIR));
            }
            sets.add(List.of(ModItems.GEMSTONE_CROWN.get(), ModItems.WYVERNIT_GLIDER.get(), Items.AIR, Items.AIR, ModItems.STEEL_AXE.get()));
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
            for (int i = 0; i < sets.size(); i++) {
                ArmorStand stand = EntityTypes.ARMOR_STAND.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                if (stand == null) {
                    continue;
                }
                stand.setShowArms(true);
                stand.setNoBasePlate(true);
                stand.setRightArmPose(new Rotations(-20, 0, 10));
                for (int j = 0; j < slots.length; j++) {
                    stand.setItemSlot(slots[j], new ItemStack(sets.get(i).get(j)));
                }
                stand.snapTo(i * 2 + 0.5, ground, oz + 0.5, 0, 0);
                stand.setYBodyRot(0);
                level.addFreshEntity(stand);
            }
            // Drachen mit Panzer (Stahl und Draconium)
            spawnDragon(level, DragonType.EARTH, DragonStage.ADULT, new BlockPos(4, ground, oz - 14), -90, d -> {
                d.setTame(true, false);
                d.setItemSlot(EquipmentSlot.BODY, new ItemStack(ModItems.STEEL_DRAGON_ARMOR.get()));
            });
            spawnDragon(level, DragonType.FIRE, DragonStage.ADULT, new BlockPos(16, ground, oz - 14), -90, d -> {
                d.setTame(true, false);
                d.setItemSlot(EquipmentSlot.BODY, new ItemStack(ModItems.DRACONIUM_DRAGON_ARMOR.get()));
            });
            spawnDragon(level, DragonType.ICE, DragonStage.ELDER, new BlockPos(28, ground + 3, oz - 14), -90, d -> {
                d.setTame(true, false);
                d.setFlying(true);
                d.setItemSlot(EquipmentSlot.BODY, new ItemStack(ModItems.STEEL_DRAGON_ARMOR.get()));
            });
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(false));
        steps.add(tp(8.5, 1.4, oz + 5.5, 180, 8));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("equipment_front"));
        steps.add(tp(4.0, 1.5, oz + 3.2, 180, 10));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("equipment_front_close"));
        steps.add(tp(13.0, 1.5, oz + 3.2, 180, 10));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("equipment_front_close_2"));
        steps.add(tp(8.5, 1.6, oz - 4.5, 0, 8));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("equipment_back"));
        steps.add(tp(16.5, 6, oz - 1, 180, 18));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("equipment_dragons"));
        steps.add(tp(10.5, 3.5, oz - 6.5, 160, 15));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("equipment_dragon_close"));
        steps.add(Step.hud(true));
    }

    /** Die wilden Kreaturen: alle Arten und Varianten, von vorne, von der Seite und das Irrlicht bei Nacht. */
    private static void creatures(Deque<Step> steps) {
        int oz = 200;
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(-6, ground - 1, oz - 20), new BlockPos(40, ground - 1, oz + 14), Blocks.GRASS_BLOCK.defaultBlockState());
            fill(level, new BlockPos(-6, ground, oz - 20), new BlockPos(40, ground + 8, oz + 14), Blocks.AIR.defaultBlockState());
            int x = 0;
            spawnCreature(level, ModEntities.WILD_BOAR.get(), x, oz, 0, m -> { });
            spawnCreature(level, ModEntities.WILD_BOAR.get(), x + 2, oz, 0, m -> m.setBaby(true));
            spawnCreature(level, ModEntities.DEER.get(), x + 5, oz, 0, m -> m.setStag(true));
            spawnCreature(level, ModEntities.DEER.get(), x + 7, oz, 0, m -> m.setStag(false));
            spawnCreature(level, ModEntities.DEER.get(), x + 9, oz, 0, m -> m.setBaby(true));
            spawnCreature(level, ModEntities.GOOSE.get(), x + 11, oz, 0, m -> m.setVariant(0));
            spawnCreature(level, ModEntities.GOOSE.get(), x + 12, oz, 0, m -> m.setVariant(1));
            spawnCreature(level, ModEntities.GOOSE.get(), x + 13, oz, 0, m -> m.setBaby(true));
            spawnCreature(level, ModEntities.WILL_O_WISP.get(), x + 15, oz, 0, m -> {
                m.setNoGravity(true);
                m.setPos(m.getX(), m.getY() + 1.2, m.getZ());
            });
            spawnCreature(level, ModEntities.CAVE_TROLL.get(), x + 18, oz, 0, m -> { });
            spawnCreature(level, ModEntities.LINDWORM.get(), x + 24, oz, -90, m -> { });
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(false));
        steps.add(tp(13.0, 2.2, oz + 10.5, 180, 8));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("creatures_overview"));
        steps.add(tp(3.5, 1.3, oz + 4.2, 200, 6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("creatures_boars"));
        steps.add(tp(8.0, 1.6, oz + 4.6, 180, 6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("creatures_animals"));
        steps.add(tp(1.5, 1.6, oz - 3.0, -50, 8));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("creatures_animals_side"));
        steps.add(tp(14.5, 1.0, oz + 3.2, 180, 4));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("creatures_geese_wisp"));
        steps.add(tp(21.5, 2.2, oz + 6.5, 160, 6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("creatures_troll_lindworm"));
        steps.add(tp(11.0, 1.5, oz - 5.5, -30, 6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("creatures_side"));
        steps.add(Step.command("time set 18000"));
        steps.add(tp(15.5, 1.8, oz + 4.0, 180, 6));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("creatures_wisp_night"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.hud(true));
    }

    /**
     * Die eigenen Hof- und Weidetiere auf einer Wiese: Rinder, Schweine, Schafe, Hühner, Hasen, Pferde, Esel, Maultiere
     * und Ziegen – jede Rasse einmal, dazu Jungtiere, Sattel, Rossharnisch, Packtaschen und ein geschorenes Schaf.
     */
    private static void farmAnimals(Deque<Step> steps) {
        int oz = 330;
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(-8, ground - 1, oz - 8), new BlockPos(48, ground - 1, oz + 52), Blocks.GRASS_BLOCK.defaultBlockState());
            fill(level, new BlockPos(-8, ground, oz - 8), new BlockPos(48, ground + 10, oz + 52), Blocks.AIR.defaultBlockState());
            int x = 0;
            for (var breed : io.github.sirschrolli.kingdomsatwar.entity.creature.farm.Cattle.Breed.values()) {
                spawnCreature(level, ModEntities.CATTLE.get(), x, oz, 30, m -> m.setBreed(breed));
                x += 3;
            }
            spawnCreature(level, ModEntities.CATTLE.get(), x, oz, 30, m -> {
                m.setBreed(io.github.sirschrolli.kingdomsatwar.entity.creature.farm.Cattle.Breed.HOCHLAND);
                m.setBaby(true);
            });
            // Schweine und Schafe
            x = 0;
            for (var breed : io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmPig.Breed.values()) {
                spawnCreature(level, ModEntities.FARM_PIG.get(), x, oz + 8, 30, m -> {
                    m.setBreed(breed);
                    if (breed == io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmPig.Breed.LANDSCHWEIN) {
                        m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
                    }
                });
                x += 2;
            }
            spawnCreature(level, ModEntities.FARM_PIG.get(), x, oz + 8, 30, m -> {
                m.setBreed(io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmPig.Breed.BUNT);
                m.setBaby(true);
            });
            x += 3;
            var sheepColors = new net.minecraft.world.item.DyeColor[]{net.minecraft.world.item.DyeColor.WHITE,
                    net.minecraft.world.item.DyeColor.LIGHT_GRAY, net.minecraft.world.item.DyeColor.WHITE};
            for (var breed : io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmSheep.Breed.values()) {
                var color = sheepColors[breed.ordinal()];
                spawnCreature(level, ModEntities.FARM_SHEEP.get(), x, oz + 8, 30, m -> {
                    m.setBreed(breed);
                    m.setColor(color);
                });
                x += 2;
            }
            spawnCreature(level, ModEntities.FARM_SHEEP.get(), x, oz + 8, 30, m -> {
                m.setBreed(io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmSheep.Breed.MERINO);
                m.setColor(net.minecraft.world.item.DyeColor.LIGHT_BLUE);
            });
            spawnCreature(level, ModEntities.FARM_SHEEP.get(), x + 2, oz + 8, 30, m -> {
                m.setBreed(io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmSheep.Breed.SCHWARZKOPF);
                m.setSheared(true);
            });
            spawnCreature(level, ModEntities.FARM_SHEEP.get(), x + 4, oz + 8, 30, m -> {
                m.setBreed(io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmSheep.Breed.MERINO);
                m.setBaby(true);
            });
            // Hühner und Hasen
            x = 0;
            for (var breed : io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmChicken.Breed.values()) {
                spawnCreature(level, ModEntities.FARM_CHICKEN.get(), x, oz + 15, 30, m -> {
                    m.setBreed(breed);
                    m.setOnGround(true);
                });
                x += 1;
            }
            spawnCreature(level, ModEntities.FARM_CHICKEN.get(), x, oz + 15, 30, m -> {
                m.setBaby(true);
                m.setOnGround(true);
            });
            x += 3;
            for (var breed : io.github.sirschrolli.kingdomsatwar.entity.creature.farm.Hare.Breed.values()) {
                spawnCreature(level, ModEntities.HARE.get(), x, oz + 15, 30, m -> m.setBreed(breed));
                x += 1;
            }
            // Pferde
            x = 0;
            for (var breed : io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmHorse.Breed.values()) {
                spawnCreature(level, ModEntities.FARM_HORSE.get(), x, oz + 22, 30, m -> {
                    m.setBreed(breed);
                    if (breed == io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmHorse.Breed.BRAUNER) {
                        m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
                    }
                    if (breed == io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmHorse.Breed.SCHIMMEL) {
                        m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.BODY, new ItemStack(Items.GOLDEN_HORSE_ARMOR));
                    }
                });
                x += 3;
            }
            spawnCreature(level, ModEntities.FARM_HORSE.get(), x, oz + 22, 30, m -> {
                m.setBreed(io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmHorse.Breed.HAFLINGER);
                m.setBaby(true);
            });
            // Esel, Maultiere, Ziegen
            x = 0;
            for (var breed : io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmDonkey.Breed.values()) {
                spawnCreature(level, ModEntities.FARM_DONKEY.get(), x, oz + 30, 30, m -> {
                    m.setBreed(breed);
                    m.setChest(breed == io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmDonkey.Breed.GRAU);
                });
                x += 3;
            }
            for (var breed : io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmMule.Breed.values()) {
                spawnCreature(level, ModEntities.FARM_MULE.get(), x, oz + 30, 30, m -> {
                    m.setBreed(breed);
                    if (breed == io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmMule.Breed.BRAUN) {
                        m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
                    }
                });
                x += 3;
            }
            x += 1;
            for (var breed : io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmGoat.Breed.values()) {
                spawnCreature(level, ModEntities.FARM_GOAT.get(), x, oz + 30, 30, m -> m.setBreed(breed));
                x += 2;
            }
            spawnCreature(level, ModEntities.FARM_GOAT.get(), x, oz + 30, 30, m -> {
                m.setBreed(io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmGoat.Breed.SCHNEE);
                m.setBaby(true);
            });
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(false));
        steps.add(tp(3.5, 2.4, oz + 6.0, 180, 20));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("farm_cattle_a"));
        steps.add(tp(12.5, 2.4, oz + 6.0, 180, 20));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_cattle_b"));
        steps.add(tp(4.5, 1.8, oz + 12.5, 180, 20));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_pigs"));
        steps.add(tp(16.5, 1.9, oz + 13.0, 180, 20));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_sheep"));
        steps.add(tp(3.0, 1.1, oz + 18.0, 180, 22));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_chickens"));
        steps.add(tp(11.0, 1.1, oz + 18.0, 180, 22));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_hares"));
        steps.add(tp(3.5, 2.8, oz + 28.5, 180, 16));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_horses_a"));
        steps.add(tp(12.5, 2.8, oz + 28.5, 180, 16));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_horses_b"));
        steps.add(tp(22.5, 2.8, oz + 28.5, 180, 16));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_horses_c"));
        steps.add(tp(5.0, 2.6, oz + 36.0, 180, 18));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_donkeys"));
        steps.add(tp(17.5, 1.9, oz + 35.0, 180, 20));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_goats"));
        steps.add(tp(12.0, 5.0, oz + 41.0, 180, 13));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("farm_overview"));
        steps.add(Step.hud(true));
    }

    /**
     * Ein Thronsaal aus den Einrichtungs-Blöcken: Putzwände mit Bleiglasfenstern und Fensterläden, Burgtür,
     * Zinnen, Kronleuchter und Laternen, Tafeln mit Stühlen und Bänken, ein Ritter auf dem Thron.
     */
    private static void decor(Deque<Step> steps) {
        int oz = 260;
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(-12, ground - 1, oz - 8), new BlockPos(22, ground - 1, oz + 18), Blocks.GRASS_BLOCK.defaultBlockState());
            fill(level, new BlockPos(-12, ground, oz - 8), new BlockPos(22, ground + 9, oz + 18), Blocks.AIR.defaultBlockState());
            fill(level, new BlockPos(0, ground - 1, oz), new BlockPos(10, ground - 1, oz + 7), Blocks.DARK_OAK_PLANKS.defaultBlockState());
            BlockState plaster = ModBlocks.WHITE_PLASTER.base().get().defaultBlockState();
            BlockState clay = ModBlocks.CLAY_PLASTER.base().get().defaultBlockState();
            BlockState limestone = ModBlocks.LIMESTONE_BRICKS.base().get().defaultBlockState();
            BlockState beam = ModBlocks.TIMBER_BEAM.get().defaultBlockState();
            BlockState glass = ModBlocks.LEADED_GLASS.get().defaultBlockState();
            // Rückwand (Kalkputz, zwei Fenster), Seitenwände (Lehmputz links, Kalkstein rechts), Ecken aus Balken
            fill(level, new BlockPos(1, ground, oz), new BlockPos(9, ground + 4, oz), plaster);
            fill(level, new BlockPos(0, ground, oz + 1), new BlockPos(0, ground + 4, oz + 6), clay);
            fill(level, new BlockPos(10, ground, oz + 1), new BlockPos(10, ground + 4, oz + 6), limestone);
            for (int[] corner : new int[][] {{0, oz}, {10, oz}, {0, oz + 7}, {10, oz + 7}}) {
                fill(level, new BlockPos(corner[0], ground, corner[1]), new BlockPos(corner[0], ground + 4, corner[1]), beam);
            }
            fill(level, new BlockPos(2, ground + 1, oz), new BlockPos(3, ground + 2, oz), glass);
            fill(level, new BlockPos(7, ground + 1, oz), new BlockPos(8, ground + 2, oz), glass);
            // Fensterläden innen neben den Fenstern (geöffnet, flach an der Wand)
            for (int x : new int[] {1, 4, 6, 9}) {
                Block shutters = x < 5 ? ModBlocks.GREEN_SHUTTERS.get() : ModBlocks.RED_SHUTTERS.get();
                for (int y = 1; y <= 2; y++) {
                    level.setBlock(new BlockPos(x, ground + y, oz + 1), shutters.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.SOUTH)
                            .setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true)
                            .setValue(net.minecraft.world.level.block.TrapDoorBlock.HALF, y == 1 ? Half.BOTTOM : Half.TOP), Block.UPDATE_CLIENTS);
                }
            }
            // Fenster mit Bleiglasscheiben in der linken Wand
            for (int z = oz + 3; z <= oz + 4; z++) {
                for (int y = 1; y <= 2; y++) {
                    BlockPos pos = new BlockPos(0, ground + y, z);
                    level.setBlock(pos, ModBlocks.LEADED_GLASS_PANE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            // Burgtür in der rechten Wand
            BlockState door = ModBlocks.CASTLE_DOOR.get().defaultBlockState()
                    .setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.WEST);
            level.setBlock(new BlockPos(10, ground, oz + 3), door, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(10, ground + 1, oz + 3), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
            // Decke und Zinnen obenauf
            fill(level, new BlockPos(0, ground + 5, oz), new BlockPos(10, ground + 5, oz + 7), Blocks.DARK_OAK_PLANKS.defaultBlockState());
            for (int x = 0; x <= 10; x++) {
                level.setBlock(new BlockPos(x, ground + 6, oz), ModBlocks.MEDIEVAL_STONE_BATTLEMENT.get().defaultBlockState()
                        .setValue(io.github.sirschrolli.kingdomsatwar.block.BattlementBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
            }
            for (int z = oz + 1; z <= oz + 7; z++) {
                level.setBlock(new BlockPos(0, ground + 6, z), ModBlocks.DARK_STONE_BRICK_BATTLEMENT.get().defaultBlockState()
                        .setValue(io.github.sirschrolli.kingdomsatwar.block.BattlementBlock.FACING, Direction.EAST), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(10, ground + 6, z), ModBlocks.LIMESTONE_BRICK_BATTLEMENT.get().defaultBlockState()
                        .setValue(io.github.sirschrolli.kingdomsatwar.block.BattlementBlock.FACING, Direction.WEST), Block.UPDATE_CLIENTS);
            }
            // Licht: Kronleuchter in der Mitte, Laternen an der Decke und auf den Tischen
            level.setBlock(new BlockPos(5, ground + 4, oz + 4), ModBlocks.CHANDELIER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            for (int[] spot : new int[][] {{2, oz + 6}, {8, oz + 6}}) {
                level.setBlock(new BlockPos(spot[0], ground + 4, spot[1]), ModBlocks.AETHERIT_LANTERN.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true), Block.UPDATE_CLIENTS);
            }
            // Thron mit rotem Teppich
            level.setBlock(new BlockPos(5, ground, oz + 1), ModBlocks.THRONE.get().defaultBlockState()
                    .setValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
            fill(level, new BlockPos(5, ground, oz + 2), new BlockPos(5, ground, oz + 9), Blocks.CARPET.red().defaultBlockState());
            // Tafeln links und rechts, mit Stühlen und Bänken
            for (int x : new int[] {2, 8}) {
                for (int z = oz + 3; z <= oz + 5; z++) {
                    BlockPos pos = new BlockPos(x, ground, z);
                    level.setBlock(pos, ModBlocks.OAK_TABLE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            for (int x : new int[] {2, 8}) {
                for (int z = oz + 3; z <= oz + 5; z++) {
                    BlockPos pos = new BlockPos(x, ground, z);
                    level.setBlock(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos), Block.UPDATE_CLIENTS);
                }
                boolean left = x < 5;
                Direction outer = left ? Direction.EAST : Direction.WEST;    // Stühle an der Wand schauen zum Tisch
                for (int z = oz + 3; z <= oz + 5; z += 2) {
                    level.setBlock(new BlockPos(left ? 1 : 9, ground, z), ModBlocks.OAK_CHAIR.get().defaultBlockState()
                            .setValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING, outer), Block.UPDATE_CLIENTS);
                }
                for (int z = oz + 3; z <= oz + 5; z++) {
                    level.setBlock(new BlockPos(left ? 3 : 7, ground, z), ModBlocks.OAK_BENCH.get().defaultBlockState()
                            .setValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING, outer.getOpposite()), Block.UPDATE_CLIENTS);
                }
            }
            level.setBlock(new BlockPos(2, ground + 1, oz + 4), ModBlocks.STEEL_LANTERN.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(8, ground + 1, oz + 4), ModBlocks.STEEL_LANTERN.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            // Ein Ritter auf dem Thron, Soldaten an der Tafel
            spawnSoldier(level, SoldierType.CAPTAIN, 0, 5, oz + 1, 0, s -> seat(level, s, new BlockPos(5, ground, oz + 1)));
            spawnSoldier(level, SoldierType.SWORDSMAN, 1, 3, oz + 4, 0, s -> seat(level, s, new BlockPos(3, ground, oz + 4)));
            spawnSoldier(level, SoldierType.ARCHER, 0, 9, oz + 3, 0, s -> seat(level, s, new BlockPos(9, ground, oz + 3)));

            // Ausstellung daneben: jedes Stück einzeln (Thron leer), Zinnenreihe, Tür offen und zu
            Direction south = Direction.SOUTH;
            level.setBlock(new BlockPos(15, ground, oz + 4), ModBlocks.THRONE.get().defaultBlockState()
                    .setValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING, south), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(17, ground, oz + 4), ModBlocks.OAK_CHAIR.get().defaultBlockState()
                    .setValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING, south), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(19, ground, oz + 4), ModBlocks.OAK_BENCH.get().defaultBlockState()
                    .setValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING, south), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(20, ground, oz + 4), ModBlocks.OAK_BENCH.get().defaultBlockState()
                    .setValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING, south), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(22, ground, oz + 4), ModBlocks.OAK_TABLE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(22, ground + 1, oz + 4), ModBlocks.AETHERIT_LANTERN.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(24, ground + 2, oz + 4), Blocks.DARK_OAK_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(24, ground + 1, oz + 4), ModBlocks.CHANDELIER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            for (int x = 14; x <= 24; x++) {
                Block battlement = x < 18 ? ModBlocks.MEDIEVAL_STONE_BATTLEMENT.get()
                        : x < 22 ? ModBlocks.DARK_STONE_BRICK_BATTLEMENT.get() : ModBlocks.LIMESTONE_BRICK_BATTLEMENT.get();
                level.setBlock(new BlockPos(x, ground, oz), battlement.defaultBlockState()
                        .setValue(io.github.sirschrolli.kingdomsatwar.block.BattlementBlock.FACING, south), Block.UPDATE_CLIENTS);
            }
            for (int i = 0; i < 2; i++) {
                BlockState castleDoor = ModBlocks.CASTLE_DOOR.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.DoorBlock.FACING, south)
                        .setValue(net.minecraft.world.level.block.DoorBlock.OPEN, i == 1);
                level.setBlock(new BlockPos(14 + i * 2, ground, oz + 8), castleDoor, Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(14 + i * 2, ground + 1, oz + 8), castleDoor.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
                BlockState shutter = ModBlocks.RED_SHUTTERS.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.NORTH)
                        .setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, i == 1);
                level.setBlock(new BlockPos(19 + i * 2, ground, oz + 8), shutter, Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(19 + i * 2, ground + 1, oz + 8), ModBlocks.STEEL_LANTERN.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(new BlockPos(23, ground, oz + 8), ModBlocks.LEADED_GLASS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(24, ground, oz + 8), ModBlocks.LEADED_GLASS_PANE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(false));
        steps.add(tp(5.5, 2.6, oz + 14.5, 180, 8));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("decor_hall"));
        steps.add(tp(5.5, 1.7, oz + 6.6, 180, 6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("decor_throne"));
        steps.add(tp(7.2, 2.0, oz + 6.9, 120, 18));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("decor_furniture"));
        steps.add(tp(4.0, 1.6, oz + 3.5, -90, 4));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("decor_door"));
        steps.add(tp(5.5, 1.4, oz + 6.5, 180, -32));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("decor_lights"));
        steps.add(tp(-6.0, 5.0, oz + 13.0, 225, 18));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("decor_outside"));
        steps.add(tp(19.5, 2.4, oz + 13.5, 180, 14));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("decor_display"));
        steps.add(tp(17.5, 1.6, oz + 7.5, 160, 10));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("decor_display_close"));
        steps.add(tp(19.0, 2.4, oz + 3.0, 180, 30));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("decor_battlements"));
        steps.add(tp(19.5, 1.8, oz + 11.5, 180, 12));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("decor_doors"));
        steps.add(Step.command("time set 18000"));
        steps.add(tp(5.5, 2.6, oz + 14.5, 180, 8));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("decor_hall_night"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.hud(true));
    }

    /** Hopfen, Weinreben und Knoblauch in allen Wachstumsstufen, Mondblumen bei Nacht, Festmahl auf der Tafel. */
    private static void farm(Deque<Step> steps) {
        int oz = 320;
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(-8, ground - 1, oz - 10), new BlockPos(24, ground - 1, oz + 14), Blocks.GRASS_BLOCK.defaultBlockState());
            fill(level, new BlockPos(-8, ground, oz - 10), new BlockPos(24, ground + 6, oz + 14), Blocks.AIR.defaultBlockState());
            List<io.github.sirschrolli.kingdomsatwar.block.ModCropBlock> crops = List.of(ModBlocks.HOPS.get(), ModBlocks.GRAPES.get(),
                    ModBlocks.GARLIC_CROP.get());
            int[] ages = {0, 2, 5, 7};
            for (int row = 0; row < crops.size(); row++) {
                for (int i = 0; i < 8; i++) {
                    BlockPos soil = new BlockPos(i, ground - 1, oz - row * 2);
                    level.setBlock(soil, Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.setBlock(soil.above(), crops.get(row).getStateForAge(ages[Math.min(3, i / 2)]), Block.UPDATE_CLIENTS);
                }
                level.setBlock(new BlockPos(8, ground - 1, oz - row * 2), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            // Mondblumen
            for (int[] spot : new int[][] {{12, 0}, {13, 1}, {14, -1}, {15, 1}, {12, 2}, {16, 0}, {14, 2}}) {
                level.setBlock(new BlockPos(spot[0], ground, oz + spot[1]), ModBlocks.MOONFLOWER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(new BlockPos(17, ground, oz + 2), ModBlocks.POTTED_MOONFLOWER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            // Tafel mit vier Festmahlen (voll bis fast aufgegessen)
            for (int i = 0; i < 4; i++) {
                BlockPos table = new BlockPos(1 + i, ground, oz + 4);
                level.setBlock(table, ModBlocks.OAK_TABLE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            for (int i = 0; i < 4; i++) {
                BlockPos table = new BlockPos(1 + i, ground, oz + 4);
                level.setBlock(table, Block.updateFromNeighbourShapes(level.getBlockState(table), level, table), Block.UPDATE_CLIENTS);
                level.setBlock(table.above(), ModBlocks.FEAST.get().defaultBlockState()
                        .setValue(io.github.sirschrolli.kingdomsatwar.block.FeastBlock.FACING, Direction.SOUTH)
                        .setValue(io.github.sirschrolli.kingdomsatwar.block.FeastBlock.EATEN, i), Block.UPDATE_CLIENTS);
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(false));
        steps.add(tp(4.0, 2.6, oz + 5.5, 180, 30));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("farm_crops"));
        steps.add(tp(4.0, 1.6, oz + 2.8, 180, 22));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_crops_close"));
        steps.add(tp(3.0, 2.2, oz + 7.5, 180, 38));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_feast"));
        steps.add(tp(2.6, 2.0, oz + 5.9, 180, 48));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("farm_feast_close"));
        steps.add(Step.command("time set 18000"));
        steps.add(tp(14.5, 1.6, oz + 5.0, 180, 20));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("farm_moonflowers_night"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.hud(true));
    }

    /**
     * Der Aetherit-Stab in Aktion: der Zauberkreis (einmal mit einem Zauber unter der Maus), dann jeder Zauber einmal
     * auf seiner höchsten Stufe, kurz nach dem Wirken fotografiert.
     */
    private static void magic(Deque<Step> steps) {
        int oz = 380;
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(-8, ground - 1, oz - 16), new BlockPos(16, ground - 1, oz + 6), Blocks.GRASS_BLOCK.defaultBlockState());
            fill(level, new BlockPos(-8, ground, oz - 16), new BlockPos(16, ground + 8, oz + 6), Blocks.AIR.defaultBlockState());
            fill(level, new BlockPos(2, ground - 1, oz - 6), new BlockPos(7, ground - 1, oz - 3), Blocks.WATER.defaultBlockState());
            for (int x : new int[] {1, 4, 8}) {
                var golem = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.IRON_GOLEM.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                golem.setNoAi(true);
                golem.snapTo(x + 0.5, ground, oz - 9 + 0.5 - (x == 4 ? 3 : 0), 0, 0);
                level.addFreshEntity(golem);
            }
        }));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.command("item replace entity @s weapon.mainhand with kingdomsatwar:aetherit_staff"));
        steps.add(Step.command("item replace entity @s hotbar.1 with kingdomsatwar:fire_spell_tablet"));
        steps.add(Step.command("item replace entity @s hotbar.2 with kingdomsatwar:ice_spell_tablet"));
        steps.add(Step.server(level -> {
            var player = level.getServer().getPlayerList().getPlayers().get(0);
            // gelernt: Aether-Blitz II, Feuer III, Eis I, Blitz II, Natur I – Erde und Wasser bleiben für das Bild gesperrt
            var levels = new java.util.EnumMap<io.github.sirschrolli.kingdomsatwar.magic.Spell, Integer>(io.github.sirschrolli.kingdomsatwar.magic.Spell.class);
            levels.put(io.github.sirschrolli.kingdomsatwar.magic.Spell.AETHER_BOLT, 2);
            levels.put(io.github.sirschrolli.kingdomsatwar.magic.Spell.FIRE, 3);
            levels.put(io.github.sirschrolli.kingdomsatwar.magic.Spell.ICE, 1);
            levels.put(io.github.sirschrolli.kingdomsatwar.magic.Spell.LIGHTNING, 2);
            levels.put(io.github.sirschrolli.kingdomsatwar.magic.Spell.NATURE, 1);
            var staff = player.getMainHandItem();
            io.github.sirschrolli.kingdomsatwar.magic.AetheritStaffItem.setSpells(staff,
                    new io.github.sirschrolli.kingdomsatwar.magic.KnownSpells(levels, io.github.sirschrolli.kingdomsatwar.magic.Spell.FIRE));
        }));
        steps.add(tp(4.5, 0, oz + 1.5, 180, 14));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(120));
        // Zauberkreis: einmal ohne, einmal mit Zauber unter der Maus
        steps.add(Step.screen(mc -> new io.github.sirschrolli.kingdomsatwar.client.magic.SpellWheelScreen()));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("magic_wheel"));
        steps.add(Step.once(mc -> {
            if (mc.gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.magic.SpellWheelScreen wheel) {
                wheel.devHover(3);
            }
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("magic_wheel_hover"));
        steps.add(Step.once(mc -> mc.gui.setScreen(null)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("magic_hud"));
        for (var spell : io.github.sirschrolli.kingdomsatwar.magic.Spell.values()) {
            steps.add(Step.server(level -> {
                var player = level.getServer().getPlayerList().getPlayers().get(0);
                var staff = player.getMainHandItem();
                var known = io.github.sirschrolli.kingdomsatwar.magic.KnownSpells.of(staff).withLevel(spell, 3).select(spell);
                io.github.sirschrolli.kingdomsatwar.magic.AetheritStaffItem.setSpells(staff, known.select(spell));
                spell.cast(level, player, 3);
            }));
            steps.add(Step.waitTicks(spell == io.github.sirschrolli.kingdomsatwar.magic.Spell.LIGHTNING ? 2 : 5));
            steps.add(Step.screenshot("magic_" + spell.id()));
            steps.add(Step.waitTicks(30));
        }
        steps.add(Step.command("gamemode spectator"));
    }

    /**
     * Der Magietisch: bei Tag und bei Nacht (Runen, schwebender Stab, Tafel), das Fenster und das Ritual beim Einschreiben.
     */
    private static void magicTable(Deque<Step> steps) {
        int oz = 520;
        // Lage des Tischs erst beim Ablauf bestimmen (die Bodenhöhe steht vorher noch nicht fest)
        java.util.function.Supplier<BlockPos> tablePos = () -> new BlockPos(2, ground, oz);
        steps.add(Step.server(level -> {
            BlockPos table = tablePos.get();
            fill(level, new BlockPos(-8, ground - 1, oz - 8), new BlockPos(12, ground - 1, oz + 8), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            fill(level, new BlockPos(-8, ground, oz - 8), new BlockPos(12, ground + 8, oz + 8), Blocks.AIR.defaultBlockState());
            fill(level, new BlockPos(-2, ground, oz - 3), new BlockPos(6, ground + 3, oz - 3), Blocks.BOOKSHELF.defaultBlockState());
            for (int x : new int[] {-1, 5}) {
                level.setBlockAndUpdate(new BlockPos(x, ground, oz - 1), Blocks.CANDLE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
            }
            level.setBlockAndUpdate(table, io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.MAGIC_TABLE.get().defaultBlockState());
            if (level.getBlockEntity(table) instanceof io.github.sirschrolli.kingdomsatwar.block.entity.MagicTableBlockEntity be) {
                var staff = new net.minecraft.world.item.ItemStack(io.github.sirschrolli.kingdomsatwar.registry.ModItems.AETHERIT_STAFF.get());
                io.github.sirschrolli.kingdomsatwar.magic.AetheritStaffItem.setSpells(staff, io.github.sirschrolli.kingdomsatwar.magic.KnownSpells.DEFAULT
                        .withLevel(io.github.sirschrolli.kingdomsatwar.magic.Spell.FIRE, 1)
                        .withLevel(io.github.sirschrolli.kingdomsatwar.magic.Spell.ICE, 2)
                        .withLevel(io.github.sirschrolli.kingdomsatwar.magic.Spell.NATURE, 1));
                be.setItem(io.github.sirschrolli.kingdomsatwar.block.entity.MagicTableBlockEntity.STAFF, staff);
                be.setItem(io.github.sirschrolli.kingdomsatwar.block.entity.MagicTableBlockEntity.TABLET, new net.minecraft.world.item.ItemStack(
                        io.github.sirschrolli.kingdomsatwar.registry.ModItems.SPELL_TABLETS.get(io.github.sirschrolli.kingdomsatwar.magic.Spell.FIRE).get()));
                be.setItem(io.github.sirschrolli.kingdomsatwar.block.entity.MagicTableBlockEntity.CATALYST, new net.minecraft.world.item.ItemStack(
                        io.github.sirschrolli.kingdomsatwar.registry.ModItems.AETHERIT.get(), 6));
            }
        }));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.command("xp set @s 30 levels"));
        steps.add(Step.command("time set day"));
        steps.add(tp(2.5, 0.0, oz + 2.7, 180, 22));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(100));
        steps.add(Step.hud(false));
        steps.add(Step.screenshot("magic_table"));
        steps.add(Step.command("time set midnight"));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("magic_table_night"));
        steps.add(Step.hud(true));
        steps.add(Step.server(level -> {
            BlockPos table = tablePos.get();
            var player = level.getServer().getPlayerList().getPlayers().get(0);
            level.getBlockState(table).useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(
                    net.minecraft.world.phys.Vec3.atCenterOf(table), net.minecraft.core.Direction.UP, table, false));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("magic_table_gui"));
        steps.add(Step.once(mc -> {
            if (mc.gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.magic.MagicTableScreen screen) {
                screen.inscribe();
            }
        }));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("magic_table_gui_after"));
        steps.add(Step.once(mc -> mc.gui.setScreen(null)));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("magic_table_ritual"));
        steps.add(Step.hud(true));
        steps.add(Step.command("gamemode spectator"));
    }

    /** Eine Burgruine, wie sie die Weltgenerierung baut (die Drachennester zeigt die Szene "lair"). */
    private static void structures(Deque<Step> steps) {
        int oz = 440;
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(-10, ground - 3, oz - 14), new BlockPos(90, ground - 1, oz + 14), Blocks.GRASS_BLOCK.defaultBlockState());
            fill(level, new BlockPos(-10, ground, oz - 14), new BlockPos(90, ground + 10, oz + 14), Blocks.AIR.defaultBlockState());
            var generator = level.getChunkSource().getGenerator();
            int x = 84;
            new io.github.sirschrolli.kingdomsatwar.worldgen.CastleRuinFeature()
                    .place(level, generator, net.minecraft.util.RandomSource.create(3), new BlockPos(x + 2, ground, oz));
            level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-20, ground - 5, oz - 20, 120, ground + 20, oz + 20))
                    .forEach(mob -> {
                        mob.setNoAi(true);
                        mob.setPersistenceRequired();
                    });
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(false));
        steps.add(tp(0.5, 9.0, oz + 13.0, 180, 35));
        steps.add(Step.waitForChunks(300));
        steps.add(Step.waitTicks(100));
        steps.add(tp(14.5, 2.2, oz + 3.0, 180, 30));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("structure_nest_ice_close"));
        steps.add(tp(6 * 14 + 2.5, 9.0, oz + 13.0, 180, 32));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("structure_castle_ruin"));
        steps.add(tp(6 * 14 + 10.0, 6.0, oz + 9.0, 135, 22));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("structure_castle_ruin_side"));
        steps.add(Step.hud(true));
    }

    /** Setzt ein Lebewesen auf das Sitzmöbel bei {@code pos}. */
    private static void seat(ServerLevel level, net.minecraft.world.entity.LivingEntity sitter, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof io.github.sirschrolli.kingdomsatwar.block.SeatBlock seat) {
            io.github.sirschrolli.kingdomsatwar.entity.SeatEntity.sit(level, pos, seat.seatHeight(),
                    state.getValue(io.github.sirschrolli.kingdomsatwar.block.SeatBlock.FACING), sitter);
        }
    }

    static <T extends net.minecraft.world.entity.Mob> void spawnCreature(ServerLevel level, net.minecraft.world.entity.EntityType<T> type,
            int x, int z, float yaw, java.util.function.Consumer<T> setup) {
        T mob = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (mob == null) {
            return;
        }
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.snapTo(x + 0.5, ground, z + 0.5, yaw, 0);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        setup.accept(mob);
        level.addFreshEntity(mob);
    }

    /** Die sechs Dracheneier neben dem echten Drachenei, aus Spielersicht. */
    private static void eggs(Deque<Step> steps) {
        int oz = 100;
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(-6, ground - 1, oz - 6), new BlockPos(18, ground - 1, oz + 8), Blocks.GRASS_BLOCK.defaultBlockState());
            fill(level, new BlockPos(-6, ground, oz - 6), new BlockPos(18, ground + 4, oz + 8), Blocks.AIR.defaultBlockState());
            level.setBlock(new BlockPos(0, ground, oz), Blocks.DRAGON_EGG.defaultBlockState(), Block.UPDATE_CLIENTS);
            int x = 2;
            for (DragonType type : DragonType.values()) {
                level.setBlock(new BlockPos(x, ground, oz), ModBlocks.DRAGON_EGGS.get(type).get().defaultBlockState(), Block.UPDATE_CLIENTS);
                x += 2;
            }
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.hud(false));
        steps.add(tp(6.5, 1.62, oz + 5.5, 180, 18));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("eggs_player_view"));
        steps.add(tp(3.5, 1.2, oz + 2.6, 180, 20));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("eggs_close"));
        steps.add(Step.hud(true));
    }

    /** Soldaten aller Arten und Gesichter, Banditen, Gesten, ein Gefecht und das Anwerbe-Fenster. */
    private static void soldiers(Deque<Step> steps) {
        int oz = -60;
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(-10, ground - 1, oz - 30), new BlockPos(40, ground - 1, oz + 14), Blocks.GRASS_BLOCK.defaultBlockState());
            fill(level, new BlockPos(-10, ground, oz - 30), new BlockPos(40, ground + 6, oz + 14), Blocks.AIR.defaultBlockState());
            // Reihe 1: Schwertkämpfer und Bogenschützen (alle Gesichter), Blick nach Süden zur Kamera
            int x = 0;
            for (SoldierType type : List.of(SoldierType.SWORDSMAN, SoldierType.ARCHER)) {
                for (int v = 0; v < type.variants(); v++) {
                    spawnSoldier(level, type, v, x, oz, 0, s -> { });
                    x += 2;
                }
            }
            // Reihe 2: Ritter, Hauptleute, Banditen
            x = 0;
            for (SoldierType type : List.of(SoldierType.KNIGHT, SoldierType.CAPTAIN)) {
                for (int v = 0; v < type.variants(); v++) {
                    spawnSoldier(level, type, v, x, oz - 6, 0, s -> { });
                    x += 2;
                }
            }
            for (boolean archer : new boolean[] {false, true}) {
                for (int v = 0; v < BanditEntity.VARIANTS; v++) {
                    BanditEntity bandit = (archer ? ModEntities.BANDIT_ARCHER : ModEntities.BANDIT).get()
                            .create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    bandit.setVariant(v);
                    bandit.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                            new net.minecraft.world.item.ItemStack(archer ? net.minecraft.world.item.Items.BOW : net.minecraft.world.item.Items.IRON_AXE));
                    bandit.setNoAi(true);
                    bandit.snapTo(x + 0.5, ground, oz - 12 + 0.5, 0, 0);
                    bandit.setYBodyRot(0);
                    bandit.setYHeadRot(0);
                    bandit.setPersistenceRequired();
                    level.addFreshEntity(bandit);
                    x += 2;
                }
            }
            // Reihe 3: Gesten und Kampfhaltungen
            spawnSoldier(level, SoldierType.CAPTAIN, 0, 0, oz - 18, 0, s -> { });
            spawnSoldier(level, SoldierType.SWORDSMAN, 0, 2, oz - 18, 0, s -> { });
            spawnSoldier(level, SoldierType.KNIGHT, 1, 4, oz - 18, 0, s -> s.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND));
            spawnSoldier(level, SoldierType.ARCHER, 0, 6, oz - 18, 0, s -> {
                s.setAggressive(true);
                s.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
            });
            // Feldherrentisch
            level.setBlock(new BlockPos(30, ground, oz), ModBlocks.RECRUITMENT_TABLE.get().defaultBlockState()
                    .setValue(io.github.sirschrolli.kingdomsatwar.block.RecruitmentTableBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(false));
        steps.add(tp(7.0, 1.7, oz + 7.0, 180, 6));
        steps.add(Step.waitForChunks(200));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("soldiers_line_1"));
        steps.add(tp(7.0, 1.7, oz - 7.0 + 0.0, 0, 6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("soldiers_back_1"));
        steps.add(tp(4.0, 1.7, oz + 1.0, 180, 6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("soldiers_line_2"));
        steps.add(tp(15.0, 1.7, oz - 5.5, 180, 6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("soldiers_bandits"));
        // Gesten: Salut und Jubel, Schild, Bogen
        steps.add(tp(3.5, 1.6, oz - 13.5, 180, 4));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> level.getEntitiesOfClass(SoldierEntity.class,
                new net.minecraft.world.phys.AABB(-1, ground - 1, oz - 19, 3, ground + 3, oz - 17)).forEach(s -> {
                    if (s.getSoldierType() == SoldierType.CAPTAIN) {
                        s.salute();
                    } else {
                        s.cheer();
                    }
                })));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("soldiers_gestures_a"));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("soldiers_gestures"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("soldiers_gestures_c"));
        // Rückansicht der Zusatzteile (Umhang, Feder, Köcher)
        steps.add(tp(3.5, 1.9, oz - 22.0, 0, 6));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("soldiers_gestures_back"));
        // Gefecht: vier Soldaten gegen vier Banditen
        steps.add(Step.server(level -> {
            int bx = 14;
            int bz = oz - 24;
            SoldierType[] army = {SoldierType.KNIGHT, SoldierType.SWORDSMAN, SoldierType.CAPTAIN, SoldierType.ARCHER};
            for (int i = 0; i < army.length; i++) {
                SoldierEntity soldier = ModEntities.SOLDIERS.get(army[i]).get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                soldier.equip();
                soldier.setVariant(i % army[i].variants());
                soldier.snapTo(bx + i * 2 + 0.5, ground, bz + 0.5 + (army[i] == SoldierType.ARCHER ? -3 : 0), 0, 0);
                soldier.setPersistenceRequired();
                level.addFreshEntity(soldier);
            }
            for (int i = 0; i < 4; i++) {
                BanditEntity bandit = (i == 3 ? ModEntities.BANDIT_ARCHER : ModEntities.BANDIT).get()
                        .create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                bandit.setVariant(i % BanditEntity.VARIANTS);
                bandit.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                        new net.minecraft.world.item.ItemStack(i == 3 ? net.minecraft.world.item.Items.BOW : net.minecraft.world.item.Items.IRON_AXE));
                bandit.snapTo(bx + i * 2 + 0.5, ground, bz + 9.5, 180, 0);
                bandit.setPersistenceRequired();
                level.addFreshEntity(bandit);
            }
        }));
        steps.add(tp(25.0, 4.0, oz - 19.5, 125, 18));
        steps.add(Step.waitTicks(45));
        steps.add(Step.screenshot("soldiers_battle_1"));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("soldiers_battle_2"));
        // Feldherrentisch und sein Fenster
        steps.add(tp(30.5, 1.4, oz + 2.6, 180, 32));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("recruitment_table"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.waitTicks(10));
        steps.add(Step.hud(true));
        steps.add(Step.screen(minecraft -> new WarTableScreen(new BlockPos(30, ground, oz), 32, 4, false)));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("war_table_1"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.waitTicks(5));
    }

    private static void spawnSoldier(ServerLevel level, SoldierType type, int variant, int x, int z, float yaw,
            java.util.function.Consumer<SoldierEntity> setup) {
        SoldierEntity soldier = ModEntities.SOLDIERS.get(type).get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (soldier == null) {
            return;
        }
        soldier.equip();
        soldier.setVariant(variant);
        soldier.giveRandomName();
        soldier.setNoAi(true);
        soldier.snapTo(x + 0.5, ground, z + 0.5, yaw, 0);
        soldier.setYBodyRot(yaw);
        soldier.setYHeadRot(yaw);
        level.addFreshEntity(soldier);
        setup.accept(soldier);
    }

    private static void spawnDragon(ServerLevel level, DragonType type, DragonStage stage, BlockPos pos, float yaw,
            java.util.function.Consumer<DragonEntity> setup) {
        DragonEntity dragon = ModEntities.DRAGONS.get(type).get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (dragon == null) {
            return;
        }
        dragon.applyStage(stage, true);
        dragon.setNoAi(true);
        dragon.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        dragon.setYBodyRot(yaw);
        dragon.setYHeadRot(yaw);
        dragon.setPersistenceRequired();
        level.addFreshEntity(dragon);
        setup.accept(dragon);
    }

    /** Die vier Kreativ-Tabs der Mod. */
    private static void items(Deque<Step> steps) {
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.waitTicks(10));
        List<CreativeModeTab> tabs = List.of(ModCreativeTabs.BUILDING.get(), ModCreativeTabs.RESOURCES.get(),
                ModCreativeTabs.DRAGONS.get(), ModCreativeTabs.FARMING.get(), ModCreativeTabs.KINGDOM.get(),
                ModCreativeTabs.EQUIPMENT.get(), ModCreativeTabs.NATURE.get(), ModCreativeTabs.SHADOW_WORLD.get(),
                ModCreativeTabs.THE_VOID.get(), ModCreativeTabs.THE_ABYSS.get(), ModCreativeTabs.THE_SEA.get(),
                ModCreativeTabs.THE_FAE_REALM.get(), ModCreativeTabs.LEGENDS.get(), ModCreativeTabs.CREATION.get(),
                ModCreativeTabs.FISHING.get(), ModCreativeTabs.RELICS.get());
        String[] names = {"tab_building", "tab_resources", "tab_dragons", "tab_farming", "tab_kingdom", "tab_equipment",
                "tab_nature", "tab_shadow", "tab_void", "tab_abyss", "tab_sea", "tab_fae", "tab_legends", "tab_creation",
                "tab_fishing", "tab_relics"};
        for (int i = 0; i < tabs.size(); i++) {
            CreativeModeTab tab = tabs.get(i);
            steps.add(Step.screen(minecraft -> new CreativeModeInventoryScreen(minecraft.player,
                    minecraft.player.connection.enabledFeatures(), false)));
            steps.add(Step.waitTicks(5));
            steps.add(Step.once(minecraft -> {
                selectTab(minecraft, tab);
                parkMouse(minecraft);
            }));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screenshot(names[i]));
            if (i == 0 || i == 7) {
                // Bau- und Schattenwelt-Tab sind länger als eine Seite: ans Ende blättern
                steps.add(Step.once(minecraft -> minecraft.gui.screen().mouseScrolled(100, 100, 0, -30)));
                steps.add(Step.waitTicks(5));
                steps.add(Step.screenshot(names[i] + "_2"));
            }
            steps.add(Step.screen(minecraft -> null));
            steps.add(Step.waitTicks(5));
        }
        steps.add(Step.command("gamemode spectator"));
    }

    /**
     * Pyrrhons Vulkankrater in einer echten (nicht flachen) Welt: Lage aus dem {@code NestLocator}, Bilder aus der Luft,
     * vom Kraterrand, in der Dämmerung und beim Erwachen des Bosses – zum Schluss der Drachenkompass in der Hand.
     */
    private static void lair(Deque<Step> steps, DragonType type) {
        String id = type.id();
        double[] nest = new double[4];   // x, z, Bodenhöhe der Mitte, gefunden (1) / keins (-1)
        locateNest(steps, nest, type);
        steps.add(Step.until(() -> nest[3] != 0, 1200));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(12)));
        steps.add(lookFrom(nest, 0, 70, 105, 0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitTicks(400));
        steps.add(Step.waitForChunks(3000));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> {
            var entry = io.github.sirschrolli.kingdomsatwar.world.LairRecords.of(level).get(type);
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Nesteintrag: {}", entry);
            if (entry != null) {
                nest[2] = entry.center().getY();
            }
        }));
        steps.add(Step.screenshot("lair_" + id + "_overview"));
        // Aschelande: aus großer Höhe und vom Boden aus
        steps.add(lookFrom(nest, 40, 95, 150, 0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("lair_" + id + "_zone_aerial"));
        groundView(steps, nest, 50, 52, 6.0, 14, "lair_" + id + "_zone_ground");
        groundView(steps, nest, -78, 18, 7.0, 10, "lair_" + id + "_zone_ground_2");
        groundView(steps, nest, 25, -82, 6.0, 12, "lair_" + id + "_zone_ground_3");
        steps.add(lookFrom(nest, -70, 55, -80, 0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("lair_" + id + "_overview_2"));
        steps.add(lookFrom(nest, -8, 27, 29, 0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("lair_" + id + "_rim"));
        steps.add(lookFrom(nest, 5, 5, 13, 2));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("lair_" + id + "_inside"));
        // Dämmerung: die Lava leuchtet
        steps.add(Step.command("time set 13200"));
        steps.add(lookFrom(nest, 0, 45, 80, 0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("lair_" + id + "_dusk"));
        // Erwachen über den Nestkern
        steps.add(lookFrom(nest, 2, 8, 23, 6));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            var entry = io.github.sirschrolli.kingdomsatwar.world.LairRecords.of(level).get(type);
            BlockPos center = entry != null ? entry.center() : BlockPos.containing(nest[0], nest[2], nest[1]);
            BlockPos core = io.github.sirschrolli.kingdomsatwar.worldgen.lair.LairDesigns.of(type).corePos(center);
            if (level.getBlockEntity(core) instanceof io.github.sirschrolli.kingdomsatwar.block.entity.DragonLairCoreBlockEntity be) {
                var boss = be.awaken(level);
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Nestkern bei {} weckt {}", core, boss);
            } else {
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Kein Nestkern bei {}: {}", core, level.getBlockState(core));
            }
        }));
        steps.add(Step.waitTicks(70));
        steps.add(Step.screenshot("lair_" + id + "_awakening_1"));
        steps.add(Step.waitTicks(55));
        steps.add(Step.screenshot("lair_" + id + "_awakening_2"));
        steps.add(Step.waitTicks(55));
        steps.add(Step.screenshot("lair_" + id + "_awakening_3"));
        // Drachenkompass in der Hand, ein Stück außerhalb des Kraters (die Nadel zeigt zum Nest)
        steps.add(Step.command("kill @e[type=kingdomsatwar:" + id + "_dragon_boss]"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.command("give @s kingdomsatwar:dragon_compass"));
        steps.add(Step.server(level -> level.players().forEach(player -> {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.getInventory().setSelectedSlot(0);
        })));
        steps.add(lookFrom(nest, 40, 40, 160, 10));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> level.players().forEach(player ->
                player.getMainHandItem().use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND))));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("lair_" + id + "_compass"));
        steps.add(Step.command("gamemode spectator"));
    }

    /**
     * Thalassas Versunkene Grotte: Sie liegt unter dem Meer, darum andere Blickpunkte – zuerst in der Luftblase der
     * Grotte (ohne Nachtsicht, so wie man sie sieht), dann mit Nachtsicht unter Wasser die Kuppel von außen, der
     * Meeresgrund der Abgrundgrotte und zum Schluss das Erwachen.
     */
    private static void lairWater(Deque<Step> steps) {
        String id = "water";
        DragonType type = DragonType.WATER;
        double[] nest = new double[4];
        locateNest(steps, nest, type);
        steps.add(Step.until(() -> nest[3] != 0, 1200));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(12)));
        steps.add(lookFrom(nest, 0, 40, 60, 0));
        steps.add(Step.waitTicks(400));
        steps.add(Step.waitForChunks(3000));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> {
            var entry = io.github.sirschrolli.kingdomsatwar.world.LairRecords.of(level).get(type);
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Nesteintrag: {}", entry);
            if (entry != null) {
                nest[2] = entry.center().getY();
            }
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("weather clear"));
        // in der Grotte
        steps.add(lookFrom(nest, 0, 6, 21, -1));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("lair_" + id + "_inside"));
        steps.add(lookFrom(nest, -16, 4, -13, 1));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("lair_" + id + "_inside_2"));
        steps.add(lookFrom(nest, 14, 3, -15, 2));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("lair_" + id + "_inside_3"));
        steps.add(lookFrom(nest, 2, 12, 3, -8));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("lair_" + id + "_lake"));
        // unter Wasser mit Nachtsicht
        steps.add(Step.command("effect give @s minecraft:night_vision infinite 0 true"));
        steps.add(lookFrom(nest, 44, 10, 8, 6));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("lair_" + id + "_dome"));
        steps.add(lookFrom(nest, -30, 18, -38, 4));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("lair_" + id + "_dome_2"));
        steps.add(lookFrom(nest, 75, 8, 40, -2));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("lair_" + id + "_zone"));
        steps.add(lookFrom(nest, -60, 6, 70, -2));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("lair_" + id + "_zone_2"));
        // Erwachen (in der Grotte, ohne Nachtsicht)
        steps.add(Step.command("effect clear @s minecraft:night_vision"));
        steps.add(lookFrom(nest, 0, 6, 21, -2));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> {
            var entry = io.github.sirschrolli.kingdomsatwar.world.LairRecords.of(level).get(type);
            BlockPos center = entry != null ? entry.center() : BlockPos.containing(nest[0], nest[2], nest[1]);
            BlockPos core = io.github.sirschrolli.kingdomsatwar.worldgen.lair.LairDesigns.of(type).corePos(center);
            if (level.getBlockEntity(core) instanceof io.github.sirschrolli.kingdomsatwar.block.entity.DragonLairCoreBlockEntity be) {
                var boss = be.awaken(level);
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Nestkern bei {} weckt {}", core, boss);
            } else {
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Kein Nestkern bei {}: {}", core, level.getBlockState(core));
            }
        }));
        steps.add(Step.waitTicks(85));
        steps.add(Step.screenshot("lair_" + id + "_awakening_1"));
        steps.add(Step.waitTicks(45));
        steps.add(Step.screenshot("lair_" + id + "_awakening_2"));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("lair_" + id + "_awakening_3"));
        steps.add(Step.command("kill @e[type=kingdomsatwar:" + id + "_dragon_boss]"));
        steps.add(Step.command("gamemode spectator"));
    }

    /**
     * Der Siegelkreis in einer echten Welt: aus der Luft, vom Boden, ein Monolith aus der Nähe, die Chronik, eine
     * Kapitelkarte, drei leuchtende Monolithen in der Dämmerung und der ganze Siegelbruch als Bildfolge (Video).
     */
    private static void seal(Deque<Step> steps) {
        double[] c = new double[4];   // x, z, Bodenhöhe der Mitte, gefunden (1) / keiner (-1)
        steps.add(Step.server(level -> {
            var chunk = io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLocator.find(level);
            if (chunk == null) {
                c[3] = -1;
                return;
            }
            for (int x = chunk.x() - 4; x <= chunk.x() + 4; x++) {
                for (int z = chunk.z() - 4; z <= chunk.z() + 4; z++) {
                    level.getChunk(x, z);
                }
            }
            BlockPos center = io.github.sirschrolli.kingdomsatwar.world.SealCircle.findCenter(level);
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Siegelkreis: Chunk {} Mitte {}", chunk, center);
            if (center == null) {
                c[3] = -1;
                return;
            }
            c[0] = center.getX() + 0.5;
            c[1] = center.getZ() + 0.5;
            c[2] = center.getY() + 1;
            c[3] = 1;
        }));
        steps.add(Step.until(() -> c[3] != 0, 1200));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.renderDistance().set(12)));
        steps.add(Step.command("time set 2000"));
        steps.add(Step.command("weather clear"));
        steps.add(lookFrom(c, 0, 42, 48, 0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(2000));
        steps.add(Step.waitTicks(200));
        steps.add(Step.screenshot("seal_overview"));
        steps.add(lookFrom(c, 34, 16, 26, 3));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("seal_angle"));
        steps.add(lookFrom(c, 4, 1.6, 19, 5));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("seal_ground"));
        // ein Monolith aus der Nähe: der Feuer-Monolith steht im Norden, sein Sockel zeigt zur Mitte
        steps.add(lookAt(c, 2.5, 1.6, -7.0, 0.0, 3.0, -12.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("seal_monolith"));
        // Chronik und Kapitelkarte (mit Anzeige) – im Kreativmodus gilt der Siegelkreis als gefunden
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> level.players().forEach(player -> {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        })));
        steps.add(Step.waitTicks(50));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.story.ChapterCardOverlay.clear()));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN)));
        steps.add(Step.server(level -> level.players().forEach(player ->
                io.github.sirschrolli.kingdomsatwar.story.Story.openChronicle(player))));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen()
                instanceof io.github.sirschrolli.kingdomsatwar.client.story.ChronicleScreen, 100));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("chronicle_dragons"));
        for (int part : new int[] {0, 1, 2}) {
            steps.add(Step.once(minecraft -> {
                if (minecraft.gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.story.ChronicleScreen screen) {
                    screen.select(part);
                }
            }));
            steps.add(Step.waitTicks(5));
            steps.add(Step.screenshot("chronicle_part_" + part));
        }
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.client.story.ChapterCardOverlay.clear()));
        steps.add(lookFrom(c, 0, 9, 30, 4));
        steps.add(Step.server(level -> level.players().forEach(player -> io.github.sirschrolli.kingdomsatwar.story.Story.sendCard(player,
                io.github.sirschrolli.kingdomsatwar.story.Chapter.DRAGON_2, DragonType.FIRE.ordinal()))));
        steps.add(Step.waitTicks(90));
        steps.add(Step.screenshot("chapter_card"));
        steps.add(Step.waitTicks(200));
        steps.add(Step.hud(false));
        // drei Splitter eingesetzt – in der Dämmerung leuchten Runen und Bodenzeichen
        steps.add(Step.command("time set 13300"));
        steps.add(Step.server(level -> {
            for (DragonType type : new DragonType[] {DragonType.FIRE, DragonType.ICE, DragonType.NATURE}) {
                boolean ok = io.github.sirschrolli.kingdomsatwar.world.SealCircle.insert(level, type);
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Splitter {} eingesetzt: {}", type, ok);
            }
        }));
        steps.add(Step.waitTicks(60));
        steps.add(lookFrom(c, 22, 13, 22, 3));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("seal_three_lit"));
        steps.add(lookAt(c, 2.5, 1.6, -7.0, 0.0, 3.5, -12.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("seal_monolith_lit"));
        // die letzten drei Splitter: das Siegel bricht (Bildfolge aus langsam kreisender Kamera)
        steps.add(Step.command("time set 14500"));
        double[] orbit = new double[1];
        steps.add(lookFrom(c, 0, 16, 32, 6));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> {
            for (DragonType type : new DragonType[] {DragonType.LIGHTNING, DragonType.EARTH, DragonType.WATER}) {
                io.github.sirschrolli.kingdomsatwar.world.SealCircle.insert(level, type);
            }
        }));
        steps.add(Step.record("seal_break", io.github.sirschrolli.kingdomsatwar.world.SealCircle.BREAK_TICKS + 20, minecraft -> {
            orbit[0] += 0.0035;
            double a = Math.PI / 2 + orbit[0];
            double r = 31.0;
            double cx = c[0] + Math.cos(a) * r;
            double cz = c[1] + Math.sin(a) * r;
            double cy = c[2] + 14.0;
            double lx = c[0] - cx;
            double ly = c[2] + 6.0 - cy;
            double lz = c[1] - cz;
            float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f",
                    cx, cy, cz, yaw, pitch));
        }));
        steps.add(Step.command("tick unfreeze"));
        steps.add(Step.waitTicks(40));
        steps.add(lookAt(c, 0.0, 6.5, 9.0, 0.0, 0.0, 0.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("seal_gate"));
        steps.add(Step.hud(true));
        steps.add(Step.server(level -> level.players().forEach(player ->
                io.github.sirschrolli.kingdomsatwar.story.Story.openChronicle(player))));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen()
                instanceof io.github.sirschrolli.kingdomsatwar.client.story.ChronicleScreen, 100));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("chronicle_seal"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.command("gamemode spectator"));
    }

    /** Kamera relativ zur Mitte (dx, dy, dz) setzen und auf einen Punkt relativ zur Mitte (tx, ty, tz) blicken lassen. */
    private static Step lookAt(double[] c, double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            double cx = c[0] + dx;
            double cy = c[2] + dy;
            double cz = c[1] + dz;
            double lx = c[0] + tx - cx;
            double ly = c[2] + ty - cy;
            double lz = c[1] + tz - cz;
            float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f",
                    cx, cy, cz, yaw, pitch));
        });
    }

    /** Sucht das Nest einer Art in dieser Welt (x, z, Bodenhöhe der Mitte, gefunden = 1 / keins = -1) und erzeugt seine Chunks. */
    private static void locateNest(Deque<Step> steps, double[] nest, DragonType type) {
        steps.add(Step.server(level -> {
            var nests = io.github.sirschrolli.kingdomsatwar.worldgen.lair.NestLocator.all(level);
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Nester dieser Welt: {}", nests);
            var chunk = nests.get(type);
            if (chunk == null) {
                nest[3] = -1;
                return;
            }
            nest[0] = chunk.getMiddleBlockX() + 0.5;
            nest[1] = chunk.getMiddleBlockZ() + 0.5;
            // das ganze Nest erzeugen lassen (dauert einen Moment)
            for (int x = chunk.x() - 8; x <= chunk.x() + 8; x++) {
                for (int z = chunk.z() - 8; z <= chunk.z() + 8; z++) {
                    level.getChunk(x, z);
                }
            }
            var entry = io.github.sirschrolli.kingdomsatwar.world.LairRecords.of(level).get(type);
            nest[2] = entry != null ? entry.center().getY()
                    : level.getHeight(Heightmap.Types.MOTION_BLOCKING, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
            nest[3] = 1;
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Nest {} bei {} {} {}", type.id(), nest[0], nest[2], nest[1]);
        }));
    }

    /**
     * Bewegungen des Drachen-Bosses als Bildfolgen (werden zu Videos zusammengesetzt): Erwachen, Kampf gegen ein paar
     * Soldaten (Gehen, Drehen, Angriffe, Launen) und Flug. Die Kamera folgt dem Boss von der Seite.
     */
    /**
     * Alle sechs Drachen-Bosse in Ruhe nebeneinander (ohne KI), jeder von fünf Seiten fotografiert: schräg von vorn,
     * von der Seite, schräg von hinten, von oben und der Kopf aus der Nähe – zum Begutachten von Modell und Textur.
     */
    private static void bossModels(Deque<Step> steps, boolean air, @org.jspecify.annotations.Nullable DragonType only) {
        DragonType[] types = {DragonType.FIRE, DragonType.ICE, DragonType.LIGHTNING, DragonType.NATURE, DragonType.EARTH, DragonType.WATER};
        for (int i = 0; i < types.length; i++) {
            DragonType type = types[i];
            if (only != null ? type != only : air && (type == DragonType.EARTH || type == DragonType.WATER)) {
                continue;
            }
            int ox = 1000 + i * 80;
            int oz = 0;
            double lift = air ? 10.0 : 0.0;
            DragonBossEntity[] boss = new DragonBossEntity[1];
            steps.add(tp(ox, 20, oz - 30, 0, 20));
            steps.add(Step.waitForChunks(400));
            steps.add(Step.command("time set 6000"));
            steps.add(Step.server(level -> {
                fill(level, new BlockPos(ox - 40, ground - 3, oz - 40), new BlockPos(ox + 40, ground - 1, oz + 40), Blocks.GRASS_BLOCK.defaultBlockState());
                fill(level, new BlockPos(ox - 40, ground, oz - 40), new BlockPos(ox + 40, ground + 40, oz + 40), Blocks.AIR.defaultBlockState());
                var b = ModEntities.bossType(type).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                b.snapTo(ox + 0.5, ground + lift, oz + 0.5, 180, 0);
                b.yBodyRot = 180;
                b.yHeadRot = 180;
                b.setNoAi(true);
                level.addFreshEntity(b);
                b.devPose(air ? DragonBossEntity.MoveMode.AIR : DragonBossEntity.MoveMode.GROUND);
                boss[0] = b;
            }));
            steps.add(Step.waitTicks(60));
            steps.add(Step.hud(false));
            String id = (air ? "air_" : "") + type.id();
            // Der Boss blickt nach Norden (−Z): vorn ist −Z
            double[][] cams = {
                    {-17, 7 + lift, -17, 4 + lift},     // schräg von vorn links
                    {-26, 5 + lift, 0, 4 + lift},       // von der Seite
                    {17, 8 + lift, 19, 4 + lift},       // schräg von hinten rechts
                    {0.5, 30 + lift, 3, 0 + lift},      // von oben
                    {-5, 8 + lift, -14, 6 + lift},      // Kopf aus der Nähe
            };
            String[] names = {"front", "side", "back", "top", "head"};
            for (int c = 0; c < cams.length; c++) {
                double[] cam = cams[c];
                steps.add(Step.once(fixedCam(ox, oz, cam[0], cam[1], cam[2], cam[3])));
                steps.add(Step.waitTicks(c == 0 ? 30 : 12));
                steps.add(Step.screenshot("model_" + id + "_" + names[c]));
            }
            steps.add(Step.server(level -> {
                if (boss[0] != null) {
                    boss[0].discard();
                }
            }));
            steps.add(Step.hud(true));
        }
    }

    /** Die Bossleisten aller sechs Bosse bei verschiedenen Lebensständen (oben im Bild). */
    private static void bossBars(Deque<Step> steps) {
        DragonType[] types = {DragonType.FIRE, DragonType.ICE, DragonType.LIGHTNING, DragonType.NATURE, DragonType.EARTH, DragonType.WATER};
        for (int i = 0; i < types.length; i++) {
            DragonType type = types[i];
            int ox = 2000 + i * 120;
            int oz = 0;
            DragonBossEntity[] boss = new DragonBossEntity[1];
            steps.add(tp(ox, 20, oz - 40, 0, 20));
            steps.add(Step.waitForChunks(400));
            steps.add(Step.server(level -> {
                fill(level, new BlockPos(ox - 40, ground - 3, oz - 40), new BlockPos(ox + 40, ground - 1, oz + 40), Blocks.GRASS_BLOCK.defaultBlockState());
                fill(level, new BlockPos(ox - 40, ground, oz - 40), new BlockPos(ox + 40, ground + 40, oz + 40), Blocks.AIR.defaultBlockState());
                var b = ModEntities.bossType(type).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                b.snapTo(ox + 0.5, ground, oz + 0.5, 180, 0);
                b.yBodyRot = 180;
                b.yHeadRot = 180;
                b.setNoAi(true);
                level.addFreshEntity(b);
                b.devPose(DragonBossEntity.MoveMode.GROUND);
                boss[0] = b;
            }));
            steps.add(Step.waitTicks(30));
            steps.add(Step.once(fixedCam(ox, oz, -14, 9, -26, 6)));
            for (float hp : new float[] {1.0f, 0.72f, 0.45f, 0.18f}) {
                steps.add(Step.server(level -> {
                    if (boss[0] != null) {
                        boss[0].setHealth(boss[0].getMaxHealth() * hp);
                        boss[0].devBossBar(level);
                    }
                }));
                steps.add(Step.waitTicks(hp < 1.0f ? 9 : 30));
                steps.add(Step.screenshot("bar_" + type.id() + "_" + Math.round(hp * 100)));
            }
            steps.add(Step.server(level -> {
                if (boss[0] != null) {
                    boss[0].discard();
                }
            }));
        }
    }

    private static void bossMotion(Deque<Step> steps, DragonType type, boolean rage) {
        String id = type.id();
        BlockState floorBlock = switch (type) {
            case ICE -> Blocks.SNOW_BLOCK.defaultBlockState();
            case NATURE -> Blocks.GRASS_BLOCK.defaultBlockState();
            case EARTH -> Blocks.COARSE_DIRT.defaultBlockState();
            case LIGHTNING -> ModBlocks.STORMSTONE.base().get().defaultBlockState();
            case WATER -> ModBlocks.ABYSSAL_SAND.get().defaultBlockState();
            default -> Blocks.BASALT.defaultBlockState();
        };
        BlockState poolBlock = switch (type) {
            case ICE -> Blocks.PACKED_ICE.defaultBlockState();
            case NATURE -> Blocks.MOSS_BLOCK.defaultBlockState();
            case EARTH -> Blocks.GRAVEL.defaultBlockState();
            case LIGHTNING -> ModBlocks.STORMSTONE.base().get().defaultBlockState();
            case WATER -> ModBlocks.ABYSSAL_SAND.get().defaultBlockState();
            default -> Blocks.LAVA.defaultBlockState();
        };
        int ox = 600;
        int oz = 0;
        DragonBossEntity[] boss = new DragonBossEntity[1];
        steps.add(tp(ox, 30, oz - 40, 0, 30));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.waitTicks(40));
        steps.add(Step.command("time set 9000"));
        steps.add(Step.server(level -> {
            fill(level, new BlockPos(ox - 60, ground - 3, oz - 60), new BlockPos(ox + 60, ground - 1, oz + 60), floorBlock);
            fill(level, new BlockPos(ox - 60, ground, oz - 60), new BlockPos(ox + 60, ground + 40, oz + 60), Blocks.AIR.defaultBlockState());
            for (BlockPos pos : BlockPos.betweenClosed(ox - 6, ground - 3, oz - 6, ox + 6, ground - 1, oz + 6)) {
                if (pos.distSqr(new BlockPos(ox, pos.getY(), oz)) <= 30) {
                    level.setBlock(pos, poolBlock, Block.UPDATE_CLIENTS);
                }
            }
            if (type == DragonType.ICE) {
                // der Eiskristall, den Glaciara beim Erwachen sprengt
                fill(level, new BlockPos(ox - 3, ground, oz - 3), new BlockPos(ox + 3, ground + 10, oz + 3),
                        ModBlocks.FROST_CRYSTAL.get().defaultBlockState());
            }
            if (type == DragonType.EARTH) {
                var ctx = new io.github.sirschrolli.kingdomsatwar.worldgen.lair.LairContext(level,
                        new net.minecraft.world.level.levelgen.structure.BoundingBox(ox - 40, ground - 8, oz - 40, ox + 40, ground + 20, oz + 40),
                        new BlockPos(ox, ground, oz), 1234L);
                io.github.sirschrolli.kingdomsatwar.worldgen.lair.EarthLairDesign.mound(ctx, ox, ground, oz);
            }
            if (type == DragonType.WATER) {
                // ein tiefer See (Halbmesser 17, 14 Blöcke tief) mit Ufer aus Abgrundstein
                for (BlockPos pos : BlockPos.betweenClosed(ox - 18, ground - 17, oz - 18, ox + 18, ground - 1, oz + 18)) {
                    double d = Math.sqrt(pos.distSqr(new BlockPos(ox, pos.getY(), oz)));
                    if (d > 17.5) {
                        continue;
                    }
                    BlockState state = pos.getY() == ground - 17 || d > 16.5 ? ModBlocks.ABYSSAL_STONE.base().get().defaultBlockState()
                            : pos.getY() == ground - 16 ? ModBlocks.ABYSSAL_SAND.get().defaultBlockState()
                            : pos.getY() == ground - 1 ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState();
                    level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                }
                for (int k = 0; k < 24; k++) {
                    double a = k * Math.PI * 2 / 24;
                    BlockPos p = BlockPos.containing(ox + Math.cos(a) * 13, ground - 15, oz + Math.sin(a) * 13);
                    level.setBlock(p, ModBlocks.GLOW_CORAL.get().defaultBlockState()
                            .setValue(io.github.sirschrolli.kingdomsatwar.block.GlowCoralBlock.WATERLOGGED, true), Block.UPDATE_CLIENTS);
                }
            }
            if (type == DragonType.LIGHTNING) {
                // das Podest mit dem Blitzstern, auf das Voltarion herabfährt
                var ctx = new io.github.sirschrolli.kingdomsatwar.worldgen.lair.LairContext(level,
                        new net.minecraft.world.level.levelgen.structure.BoundingBox(ox - 40, ground - 8, oz - 40, ox + 40, ground + 20, oz + 40),
                        new BlockPos(ox, ground, oz), 1234L);
                io.github.sirschrolli.kingdomsatwar.worldgen.lair.LightningLairDesign.dais(ctx, ox, ground, oz);
            }
            if (type == DragonType.NATURE) {
                // der überwucherte Hügel und die Lebensblüten
                var ctx = new io.github.sirschrolli.kingdomsatwar.worldgen.lair.LairContext(level,
                        new net.minecraft.world.level.levelgen.structure.BoundingBox(ox - 40, ground - 8, oz - 40, ox + 40, ground + 20, oz + 40),
                        new BlockPos(ox, ground, oz), 1234L);
                io.github.sirschrolli.kingdomsatwar.worldgen.lair.NatureLairDesign.mound(ctx, ox, ground, oz);
                for (BlockPos spot : io.github.sirschrolli.kingdomsatwar.worldgen.lair.NatureLairDesign.blossomRing(new BlockPos(ox, ground, oz))) {
                    io.github.sirschrolli.kingdomsatwar.worldgen.lair.NatureLairDesign.blossomBed(ctx, spot.getX(), ground, spot.getZ());
                }
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(false));
        steps.add(Step.server(level -> {
            var b = ModEntities.bossType(type).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            b.snapTo(ox + 0.5, ground - 11, oz + 0.5, 200, 0);
            b.yBodyRot = 200;
            b.yHeadRot = 200;
            level.addFreshEntity(b);
            b.beginAwakening(level, new BlockPos(ox, ground, oz));
            boss[0] = b;
        }));
        steps.add(Step.waitTicks(2));
        if (type == DragonType.WATER) {
            // sie steigt aus der Tiefe: Die Kamera bleibt am Ufer
            steps.add(Step.record("motion_" + id + "_awakening", 190, fixedCam(ox, oz, 17.0, 8.0, -15.0, 0.0)));
        } else if (type == DragonType.LIGHTNING) {
            // er fährt aus dem Himmel herab: Die Kamera bleibt beim Podest
            steps.add(Step.record("motion_" + id + "_awakening", 195, fixedCam(ox, oz, 15.0, 6.5, -14.0, 5.0)));
        } else {
            steps.add(Step.record("motion_" + id + "_awakening", type == DragonType.NATURE ? 200 : type == DragonType.EARTH || type == DragonType.WATER ? 190 : 175,
                    follow(boss, 24.0, 8.0, 7.0)));
        }
        // Kampf: ein paar Soldaten, damit der Boss geht, sich dreht und angreift
        steps.add(Step.server(level -> {
            for (int i = 0; i < 5; i++) {
                double a = -0.6 + i * 0.3;
                SoldierType soldierType = i % 2 == 0 ? SoldierType.KNIGHT : SoldierType.ARCHER;
                var soldier = ModEntities.SOLDIERS.get(soldierType).get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                if (soldier != null) {
                    double ring = type == DragonType.WATER ? 21 : 14;
                    soldier.snapTo(ox + Math.sin(a) * ring, ground, oz - Math.cos(a) * ring, 0, 0);
                    soldier.setPermanentlyInvulnerable(true);
                    level.addFreshEntity(soldier);
                }
            }
        }));
        if (rage) {
            // Wut: volle Kraft, dann Phase 2 (Aufbäumen, Gefahren in der Arena), dann Phase 3 (Raserei)
            steps.add(Step.hud(true));
            steps.add(Step.record("motion_" + id + "_rage1", 120, type == DragonType.WATER ? followAbove(boss, 22.0, 8.0, 3.0, 5.0)
                    : follow(boss, 22.0, 6.0, 5.0)));
            steps.add(Step.server(level -> boss[0].setHealth(boss[0].getMaxHealth() * 0.55f)));
            steps.add(Step.record("motion_" + id + "_rage2", 200, type == DragonType.WATER ? followAbove(boss, 22.0, 8.0, 3.0, 5.0)
                    : follow(boss, 22.0, 6.0, 5.0)));
            steps.add(Step.server(level -> boss[0].setHealth(boss[0].getMaxHealth() * 0.25f)));
            steps.add(Step.record("motion_" + id + "_rage3", 240, type == DragonType.WATER ? followAbove(boss, 22.0, 8.0, 3.0, 5.0)
                    : follow(boss, 22.0, 6.0, 5.0)));
            steps.add(Step.server(level -> boss[0].setHealth(boss[0].getMaxHealth() * 0.1f)));
            steps.add(Step.record("motion_" + id + "_rage4", 120, type == DragonType.WATER ? followAbove(boss, 22.0, 8.0, 3.0, 5.0)
                    : follow(boss, 22.0, 6.0, 5.0)));
            // aufräumen, damit der nächste Boss die Arena für sich hat
            steps.add(Step.command("kill @e[type=!minecraft:player]"));
            steps.add(Step.waitTicks(10));
            return;
        }
        steps.add(Step.record("motion_" + id + "_fight", 300, type == DragonType.WATER ? followAbove(boss, 22.0, 8.0, 3.0, 5.0)
                : follow(boss, 22.0, 6.0, 5.0)));
        int[][] special = switch (type) {
            // Wurzelfessel, Rankensäulen, Giftsporen, Rankendiener, Heilung
            case NATURE -> new int[][] {{BossAnims.SPECIAL_1, 70}, {BossAnims.ERUPT, 60}, {BossAnims.RING, 60}, {BossAnims.STOMP, 70},
                    {BossAnims.SPECIAL_2, 125}};
            // Eingraben, Stalagmiten, Erdbeben, Felsbrocken, Kristallpanzer
            case EARTH -> new int[][] {{BossAnims.SPECIAL_1, 175}, {BossAnims.ERUPT, 60}, {BossAnims.STOMP, 65}, {BossAnims.VOLLEY, 60},
                    {BossAnims.SPECIAL_2, 90}};
            default -> new int[0][];
        };
        for (int i = 0; i < special.length; i++) {
            int anim = special[i][0];
            steps.add(Step.server(level -> boss[0].setHealth(boss[0].getMaxHealth() * 0.5f)));
            steps.add(forceAttack(boss, anim));
            steps.add(Step.record("motion_" + id + "_special_" + i, special[i][1], follow(boss, 24.0, 7.0, 5.0)));
        }
        if (type == DragonType.WATER) {
            // Flutwelle, Strudel, Blasenkäfig, Sprung aus der Tiefe, Wasserstrahl, Schwanzpeitsche
            Object[][] waterAttacks = {{"tidal_wave", 62}, {"whirlpool", 122}, {"bubble_prison", 92}, {"depth_leap", 86}, {"breath", 76},
                    {"tail_sweep", 40}};
            int i = 0;
            for (Object[] attack : waterAttacks) {
                steps.add(Step.server(level -> boss[0].setHealth(boss[0].getMaxHealth() * 0.5f)));
                steps.add(forceAttack(boss, (String) attack[0]));
                steps.add(Step.record("motion_" + id + "_special_" + i++, (Integer) attack[1], followAbove(boss, 24.0, 9.0, 3.0, 5.0)));
            }
            steps.add(Step.hud(true));
            return;
        }
        if (type == DragonType.LIGHTNING) {
            // Kettenblitz, Blitzfeld, Donnerschrei, Blitzodem – dann in der Luft: Gewitter und Sturzflug
            Object[][] groundAttacks = {{"chain_lightning", 60}, {"lightning_field", 160}, {"thunder_roar", 50}, {"breath", 80}};
            int i = 0;
            // zuerst landen (er fliegt viel): auf den Boden setzen und kurz zur Ruhe kommen lassen
            steps.add(Step.server(level -> {
                DragonBossEntity b = boss[0];
                b.setMoveMode(DragonBossEntity.MoveMode.GROUND);
                b.setPos(b.getX(), b.groundY(b.getX(), b.getZ()), b.getZ());
                b.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            }));
            steps.add(Step.record("motion_" + id + "_walk", 70, follow(boss, 24.0, 6.0, 5.0)));
            for (Object[] attack : groundAttacks) {
                steps.add(Step.server(level -> boss[0].setHealth(boss[0].getMaxHealth() * 0.5f)));
                steps.add(forceAttack(boss, (String) attack[0]));
                steps.add(Step.record("motion_" + id + "_special_" + i++, (Integer) attack[1], follow(boss, 26.0, 7.0, 5.0)));
            }
            steps.add(forceAttack(boss, BossAnims.TAKE_OFF));
            steps.add(Step.record("motion_" + id + "_flight", 140, follow(boss, 32.0, 5.0, 4.0)));
            steps.add(forceAttack(boss, "thunderstorm"));
            steps.add(Step.record("motion_" + id + "_special_" + i++, 125, follow(boss, 34.0, 4.0, 2.0)));
            steps.add(forceAttack(boss, "dive_charge"));
            steps.add(Step.record("motion_" + id + "_special_" + i, 95, follow(boss, 30.0, 6.0, 3.0)));
            steps.add(Step.hud(true));
            return;
        }
        if (type != DragonType.EARTH) {
            steps.add(forceAttack(boss, BossAnims.TAKE_OFF));
            steps.add(Step.record("motion_" + id + "_flight", 240, follow(boss, 30.0, 5.0, 4.0)));
        }
        steps.add(Step.hud(true));
    }

    /** Wie {@link #follow}, aber die Kamera bleibt mindestens {@code minAbove} Blöcke über dem Boden (für Thalassa im See). */
    private static java.util.function.Consumer<net.minecraft.client.Minecraft> followAbove(DragonBossEntity[] boss, double distance, double up,
            double lookUp, double minAbove) {
        double[] cam = new double[4];
        return minecraft -> {
            DragonBossEntity b = boss[0];
            if (b == null) {
                return;
            }
            net.minecraft.world.phys.Vec3 center = b.position().add(0, 3.0, 0);
            net.minecraft.world.phys.Vec3 side = net.minecraft.world.phys.Vec3.directionFromRotation(0, b.yBodyRot + 115.0f);
            net.minecraft.world.phys.Vec3 want = center.add(side.scale(distance)).add(0, up, 0);
            want = new net.minecraft.world.phys.Vec3(want.x, Math.max(want.y, ground + minAbove), want.z);
            if (cam[3] == 0) {
                cam[0] = want.x;
                cam[1] = want.y;
                cam[2] = want.z;
                cam[3] = 1;
            } else {
                cam[0] += (want.x - cam[0]) * 0.06;
                cam[1] += (want.y - cam[1]) * 0.06;
                cam[2] += (want.z - cam[2]) * 0.06;
            }
            double lookY = Math.max(b.getY() + lookUp, ground - 2.0);
            net.minecraft.world.phys.Vec3 look = new net.minecraft.world.phys.Vec3(b.getX(), lookY, b.getZ()).subtract(cam[0], cam[1], cam[2]);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, look.horizontalDistance()) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f",
                    cam[0], cam[1], cam[2], yaw, pitch));
        };
    }

    /** Feste Kamera (dx, dy, dz) neben dem Punkt (ox, Boden, oz), Blick auf (ox, Boden + lookUp, oz). */
    private static java.util.function.Consumer<net.minecraft.client.Minecraft> fixedCam(double ox, double oz, double dx, double dy, double dz,
            double lookUp) {
        float yaw = (float) (-Math.atan2(-dx, -dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(lookUp - dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        return minecraft -> minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f",
                ox + dx, ground + dy, oz + dz, yaw, pitch));
    }

    /** Kamera folgt dem Boss: seitlich in {@code distance} Blöcken, {@code up} über ihm, Blick auf {@code lookUp}. */
    private static java.util.function.Consumer<net.minecraft.client.Minecraft> follow(DragonBossEntity[] boss, double distance, double up,
            double lookUp) {
        double[] cam = new double[4];   // geglättete Kameraposition, gesetzt (1)
        return minecraft -> {
            DragonBossEntity b = boss[0];
            if (b == null) {
                return;
            }
            net.minecraft.world.phys.Vec3 center = b.position().add(0, 3.0, 0);
            // Blick schräg von vorn-seitlich auf den Körper
            net.minecraft.world.phys.Vec3 side = net.minecraft.world.phys.Vec3.directionFromRotation(0, b.yBodyRot + 115.0f);
            net.minecraft.world.phys.Vec3 want = center.add(side.scale(distance)).add(0, up, 0);
            if (cam[3] == 0) {
                cam[0] = want.x;
                cam[1] = want.y;
                cam[2] = want.z;
                cam[3] = 1;
            } else {
                cam[0] += (want.x - cam[0]) * 0.06;
                cam[1] += (want.y - cam[1]) * 0.06;
                cam[2] += (want.z - cam[2]) * 0.06;
            }
            net.minecraft.world.phys.Vec3 look = b.position().add(0, lookUp, 0).subtract(cam[0], cam[1], cam[2]);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, look.horizontalDistance()) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f",
                    cam[0], cam[1], cam[2], yaw, pitch));
        };
    }

    /** Bild vom Boden aus: Kamera auf Augenhöhe über dem Gelände bei (dx, dz), Blick zur Nestmitte. */
    private static void groundView(Deque<Step> steps, double[] nest, double dx, double dz, double eye, double lookUp, String name) {
        double[] y = new double[1];
        steps.add(Step.server(level -> y[0] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (int) Math.floor(nest[0] + dx), (int) Math.floor(nest[1] + dz))));
        steps.add(Step.waitTicks(3));
        steps.add(Step.once(minecraft -> {
            double cx = nest[0] + dx;
            double cy = y[0] + eye;
            double cz = nest[1] + dz;
            double lx = nest[0] - cx;
            double ly = nest[2] + lookUp - cy;
            double lz = nest[1] - cz;
            float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f",
                    cx, cy, cz, yaw, pitch));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot(name));
    }

    /** Fehlersuche: freiliegender Sand/Sandstein im inneren Biom und Bauwerke in der Nähe. */
    private static void debugAshlands(ServerLevel level, double[] nest) {
        int cx = (int) Math.floor(nest[0]);
        int cz = (int) Math.floor(nest[1]);
        int found = 0;
        java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
        for (int x = cx - 90; x <= cx + 90; x++) {
            for (int z = cz - 90; z <= cz + 90; z++) {
                double d = Math.hypot(x - cx, z - cz);
                if (d < 50 || d > 85) {
                    continue;
                }
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = top; y > top - 50; y--) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (!(state.is(net.minecraft.tags.BlockTags.SAND) || state.getBlock().getDescriptionId().contains("sandstone"))) {
                        continue;
                    }
                    boolean exposed = false;
                    for (Direction dir : Direction.values()) {
                        if (level.getBlockState(pos.relative(dir)).isAir()) {
                            exposed = true;
                        }
                    }
                    if (exposed) {
                        kinds.merge(state.getBlock().getDescriptionId(), 1, Integer::sum);
                        if (found++ < 12) {
                            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Sand frei: {} {} d={} top={}",
                                    pos.toShortString(), state, (int) d, top);
                        }
                    }
                }
            }
        }
        io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Freiliegend im inneren Biom: {} Blöcke {}", found, kinds);
        java.util.Map<String, Integer> plants = new java.util.TreeMap<>();
        for (int x = cx - 110; x <= cx + 110; x++) {
            for (int z = cz - 110; z <= cz + 110; z++) {
                double d = Math.hypot(x - cx, z - cz);
                if (d < 50 || d > 95) {
                    continue;
                }
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = top; y > top - 4; y--) {
                    BlockState state = level.getBlockState(new BlockPos(x, y, z));
                    if (state.is(Blocks.CACTUS) || state.is(net.minecraft.tags.BlockTags.REPLACEABLE_BY_TREES) || state.is(net.minecraft.tags.BlockTags.LEAVES)) {
                        plants.merge(state.getBlock().getDescriptionId(), 1, Integer::sum);
                    }
                }
            }
        }
        io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Pflanzen im inneren Biom: {}", plants);
        java.util.Set<String> structures = new java.util.TreeSet<>();
        for (int x = cx - 128; x <= cx + 128; x += 16) {
            for (int z = cz - 128; z <= cz + 128; z += 16) {
                level.structureManager().getAllStructuresAt(new BlockPos(x, 64, z)).keySet().forEach(structure ->
                        structures.add(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                                .getKey(structure).toString()));
            }
        }
        io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Bauwerke um das Nest: {}", structures);
    }

    /** Wartet, bis der Spieler alle Chunks im Umkreis {@code radius} um die Nestmitte erhalten hat. */
    private static Step chunksAround(double[] nest, int radius, int maxTicks) {
        return (minecraft, ticks) -> {
            if (ticks > maxTicks) {
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Chunks um das Nest nach {} Ticks noch nicht da", ticks);
                return true;
            }
            if (minecraft.level == null || ticks < 20) {
                return false;
            }
            int cx = net.minecraft.core.SectionPos.blockToSectionCoord((int) Math.floor(nest[0]));
            int cz = net.minecraft.core.SectionPos.blockToSectionCoord((int) Math.floor(nest[1]));
            for (int x = cx - radius; x <= cx + radius; x++) {
                for (int z = cz - radius; z <= cz + radius; z++) {
                    if (!minecraft.level.getChunkSource().hasChunk(x, z)) {
                        return false;
                    }
                }
            }
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Chunks um das Nest nach {} Ticks da", ticks);
            return true;
        };
    }

    /** Kamera relativ zur Nestmitte setzen und auf die Mitte (plus {@code lookUp}) blicken lassen. */
    private static Step lookFrom(double[] nest, double dx, double dy, double dz, double lookUp) {
        return Step.once(minecraft -> {
            double cx = nest[0] + dx;
            double cy = nest[2] + dy;
            double cz = nest[1] + dz;
            double lx = nest[0] - cx;
            double ly = nest[2] + lookUp - cy;
            double lz = nest[1] - cz;
            float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f",
                    cx, cy, cz, yaw, pitch));
        });
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Kamera (Zuschauer) an eine Stelle relativ zur Bodenhöhe setzen. */
    private static Step tp(int x, int dy, int z, float yaw, float pitch) {
        return Step.once(minecraft -> minecraft.player.connection.sendCommand(
                "tp @s %d %d %d %s %s".formatted(x, ground + dy, z, yaw, pitch)));
    }

    static Step tp(double x, double dy, double z, float yaw, float pitch) {
        return Step.once(minecraft -> minecraft.player.connection.sendCommand(
                String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %s %s", x, ground + dy, z, yaw, pitch)));
    }

    /** Mauszeiger aus dem Bild schieben, damit keine Tooltips erscheinen. */
    static void parkMouse(Minecraft minecraft) {
        try {
            for (String name : new String[] {"xpos", "ypos"}) {
                Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                field.setAccessible(true);
                field.setDouble(minecraft.mouseHandler, 1.0);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void selectTab(Minecraft minecraft, CreativeModeTab tab) {
        if (minecraft.gui.screen() instanceof CreativeModeInventoryScreen screen) {
            try {
                // Nur Entwicklungscode: selectTab ist privat
                Method select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
                select.setAccessible(true);
                select.invoke(screen, tab);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    static void fill(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    private static void place(ServerLevel level, BlockPos pos, Block block) {
        BlockState state = block.defaultBlockState();
        if (block instanceof CropBlock crop) {
            level.setBlock(pos.below(), Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_CLIENTS);
            state = crop.getStateForAge(crop.getMaxAge());
        } else if (block instanceof FlowerBlock) {
            level.setBlock(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        } else if (block instanceof StairBlock) {
            state = state.setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.BOTTOM);
        }
        level.setBlock(pos, state, Block.UPDATE_ALL);
    }
}
