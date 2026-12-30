// Nachrichten zwischen den Themen: Wer etwas geschehen lässt, sagt es hier an; wer darauf reagieren will, hört zu. So muss kein Thema das
// andere kennen: `emit("boss_defeated", { boss, name, players })`, `on("boss_defeated", ({ players }) => …)`.
//
//   Name               Felder                                         sagt an
//   level_up, level_down   player, level, before                      Held
//   talent_learned     player, id, points                             Held
//   biome_found        player, id, count                              Held (jedes Biom einmal je Spieler)
//   worn_changed       player, id, worn                               Held (Schmuck, Kleidung oder Rucksack an- oder abgelegt)
//   pack_lost          stack                                          wer einen Rucksack für immer verschwinden lässt (sein Inhalt wird vergessen)
//   enemy_killed       player, entity, id, weapon, cause              core (unten; cause: EntityDamageCause des tödlichen Treffers)
//                      … bei Bossen dazu: boss, solo (Mini-Boss: zählt wie ein Monster), first, drops (Beute dieses Spielers), life (sein gedachtes Leben), share (Anteil an der Heldenerfahrung)
//   enemy_fought       players, entity, id, life, killer, late        core/credit.js (alle, die mitkämpften, ohne den, dem enemy_killed gilt: einmal je Tod)
//   boss_started       boss, id, players, home, lair, music           Bosse (er erwacht; `lair`: woran er gebunden ist – Hort, Schrein, Dungeonraum)
//   boss_phase         boss, id, lair, phase                          Bosse (die nächste Phase beginnt)
//   boss_defeated      boss, id, life, players, killer, home, lair, at      Bosse (`players`: alle, die mitkämpften, leben und in der Nähe sind)
//   boss_left          boss, id, lair                                 Bosse (niemand mehr da: er kehrt heim)
//   boss_asleep        id, lair, home                                 Bosse (er schläft wieder – oder ist aus der Welt verschwunden)
//   boss_transformed   from, to, id                                   Bosse (zweite Gestalt)
//   sky_mood           dimension, flare, reveal, sunrise, eclipse    Bosse (gemalter Himmel von Abgrund und Schöpfung, je 0 bis 1: ambience/vault.js)
//   fight_music        player, theme, stage, boss, won                Bosse (welche Kampfmusik er jetzt hören soll; ohne `theme`: vorbei)
//   arena_started      id, world, lair, players, fight                Bosse (die Kämpfer stehen in der Kampfwelt)
//   arena_over         id, world, lair, won, players, boss, fight     Bosse (gleich kehren alle zurück; bei `won: false` hat der Boss gewonnen)
//   person_placed      entity, place, occasion, details             Bauwerke (ein Bewohner steht zum ersten Mal da; occasion: „beruf:baker“, „wache“ …)
//   place_entered      player, id, first, place                       Bauwerke (Kennung wie in Java, „wizard_tower“; place: siehe world/places.js)
//   dimension_entered  player, id, from                               core (unten)
//   dungeon_entered    player, theme, tier   dungeon_cleared  players, theme, tier, floors    Dungeons
//   crafted            player, id, count                              Handwerk (auch Werkbank)
//   cooked             player, id, quality, world                     Küche (Güte 0 gewöhnlich, 1 gut, 2 köstlich, 3 meisterhaft; `world`: Welt des Rezepts)
//   recipe_learned     player, id                                     Küche (aus einer Rezeptkarte; ab jetzt kann es die ganze Welt)
//   eaten              player, id, quality                            Küche (Gericht, Getränk oder Kost der Mod; `quality` nur bei Gerichten)
//   brew_started       player, id    brewed  player, id, stars    distilled  player, id    hangover  player      Brauerei
//   forged             player, id, grade                              Schmiede (Güte 1 solide … 4 legendär; 0: misslungen)
//   rune_set           player, rune, id     enchanted  player, id, magic, level     curse_lifted  player, id     Runen, Verzauberungen, Flüche
//   outfit_changed     player, cursed, runes                          Handwerk (führt oder trägt jetzt Verfluchtes; Runen an allen Teilen und der Waffe)
//   tailored           player, id, color, banner    glass_blown  player, pattern, count      Schneider, Glasbläser
//   trapped            player, prey                                   Fallensteller (Beute genommen oder freigelassen)
//   saga_heard         player, site, count     saga_true  player, site      Lagerfeuer (eine Sage gehört, ihren Ort gefunden)
//   potion_drunk       player, effect                                 Tränke der Mod
//   fish_caught        player, id, rarity, length, first, perfect, chest, at, dimension      Angeln (Seltenheit 0 gewöhnlich … 4 legendär)
//   fish_junk          player     contest_placed  player, place, id, length      Angeln (nur Kram am Haken; Platz im Wettbewerb)
//   tamed              player, entity, id                             core (unten)
//   coins              player, amount, reason                         Münzen (amount kann negativ sein)
//   traded             player, trader, kind, offer, times             core/trade.js (ein Handel mit wem auch immer)
//   saved              player, by                                     Totems (vor dem Tod gerettet: „ember“ … oder „second_life“)
//   map_read           player, kind, place                            Funde (eine Karte mit Ziel aufgeschlagen)
//   town_founded       player, town          town_building  town, player, id, level          Siedlung
//   town_moved, town_disbanded   town                                   Siedlung (Banner versetzt; aufgelöst)
//   town_alarm         town                                           wer einen Angriff auf eine Siedlung meldet: Die Bürger laufen heim
//   castle_taken       player, realm, castle realm_treaty   player, realm, treaty            Reiche
//   recruited          player, entity, id                             Siedlung, Heer (der erste Getreue, jeder angeheuerte Soldat oder Bürger)
//   crowned            player, town                                   Siedlung (auf dem eigenen Thron gekrönt)
//   quest_done         player, id                                     Aufträge
//   story              player, chapter                                Geschichte
//   seal_broken        center                                         Geschichte (das Schattentor steht offen)
//   feat               player, id, amount, step                       wer immer es geschehen lässt: Strichliste und Fortschritte – die Kennungen
//                      aus Java (`Achievements.grant(player, "kingdoms/forge")`), `step` für einen einzelnen Teil (ein Sternbild von allen)
//   achievement        player, id, frame, xp                          Fortschritte (erreicht; frame: „task“, „goal“, „challenge“; xp: false, wenn er keine Heldenerfahrung bringt)
//   hero_xp            player, amount, reason                         wer Heldenerfahrung vergibt; der Held schreibt sie gut
//   xp_given           player, amount                                 wer einem Spieler eben Erfahrung gab, die in Java nicht aus Kugeln kommt (sie vermehrt sich nicht, hero/table.js)
//   plant_fed          dimension, location                            wer eine Pflanze mit Absicht wachsen lässt (Dünger, Zauber, Bauer): Das zählt ganz (events/fields.js)
//   hud_line           player, source, content, order, ticks          wer eine Zeile über der Schnellleiste braucht (ohne content: weg; mit `ticks` geht sie danach von selbst)
//   plain_bar          player, source, content, color, share, notches, order      wer eine schlichte Leiste oben braucht, wie Minecrafts eigene (ohne content: weg; hero/plain_bars.js)
//   world_ready        mode, hardcore, vampire                        Held (die Art der Welt steht fest: bei jedem Laden und nach der Wahl)
//   world_mode         mode                                           wer die Art der Welt umstellt (Spielleiter, Proben): standard, hardcore, vampire
//   player_died        player, count                                  Held (gestorben – count: zum wievielten Mal in dieser Welt)
//   reputation         player, amount, reason                         wer Ansehen vergibt; die Siedlung schreibt es gut
//   bred, rode         player, entity, id                             Begleiter (gezüchtet, aufgesessen)
//   dragon_hatched     player, entity, element   dragon_grew  player, entity, element, stage    Begleiter (player fehlt, wenn der Herr nicht im Spiel ist)
//   dragon_armored     player, entity, id                             Begleiter (einem Drachen einen Panzer angelegt)
//   quest_accepted     player, quest                                  Aufträge (die Gefährten können mitmachen)
//   group_changed      players                                        Gruppe
//   blocked, parried   player, attacker, amount, shield               Ausrüstung (mit einem Schild der Mod abgewehrt, im richtigen Augenblick pariert)
//   spell_cast         player, spell, level, charge                   Magie (mit dem Aetherit-Stab gezaubert)
//   survey             player, dimension, min, max                    Ausrüstung (Vermessungsstab: daraus zeichnet die Siedlung einen Bauplan)
//   reveal_traps       player, ticks, radius                          Ausrüstung (Seelenklang: im Dungeon leuchten die Fallen auf)
//   raid                           phase, players                     Reiche (der Erzähler sagt etwas dazu; ohne players: alle in der Oberwelt)
//   blood_moon, eclipse, meteor, festival      phase („start“, „end“), day, resumed, players      Ereignisse (für alle in der Oberwelt; `resumed`: ging schon vor dem
//                                  Neuladen los; `players`: nur diese gehen Erzähler und Fortschritte etwas an – leer, wo das Ereignis beides selbst tut;
//                                  festival dazu id und – phase „square“ – x, y, z, name, poles eines geschmückten Platzes)
//   season                         phase, season                      Ereignisse (eine neue Jahreszeit beginnt)
//   eruption                       phase („rumble“, „start“, „end“), crater, players      Ereignisse
//   wildfire, heat                 phase, at                          Ereignisse (der erste Baum brennt, der letzte ist aus; ein Hitzetag bricht an)
//   wild_hunt                      phase („start“, „noticed“, „end“), player, players     Ereignisse (sie zieht heran, sie hat ihn bemerkt)
//   sandstorm, snowstorm           phase, player                      Ereignisse (jeder Spieler hat seinen eigenen Sturm)
//   vampire_turned, garlic         player                             Ereignisse (er ist jetzt ein Vampir; er riecht nach Knoblauch)
//   surrendered                    entity, player                     Monster (ein Bandit gibt auf und kniet: mobs/beasts/outlaws.js, `kneels`)
//   village_alarm                  player, villager, at, vampires     Ereignisse (ein Bewohner hat einen Vampir entdeckt, im Vampirdorf einen Menschen: fliehen, angreifen)
//   moment             player, id, again                              wer den Erzähler etwas sagen lassen will (Sätze: story/moments.js)
//
// Fragen statt Nachrichten: Wer etwas weiß, bietet eine Antwort an (`answer("hero_level", ({ player }) => 12)`), wer es wissen will, fragt
// (`ask("hero_level", { player }, 0)`) und bekommt den Ersatzwert, solange niemand antwortet. So läuft jedes Thema auch ohne die anderen.
//
//   Frage              Felder                       Antwort                                                     beantwortet
//   hero_level         player                       Zahl                                                        Held
//   kill_xp            entity, life?                Heldenerfahrung für dieses Wesen                            Held
//   owner              entity                       Kennung des Spielers, dem es gehört (wo „gezähmt“ nicht reicht)  Heer, Siedlung, Begleiter
//   rebel_against      entity, lord                 ja: Dieser Bürger erhebt sich gerade gegen ihn (oder seinen Mitregenten)  Siedlung
//   weapon_damage      player, stack                Schaden eines Hiebs mit dieser Waffe, ohne Zuschläge            Magie, sonst der Held
//   tool_speed         player, stack                Anteil, um den er mit diesem Werkzeug schneller abbaut (oft gefragt: `stack` erst ansehen, wenn
//                                                   es darauf ankommt)                                          Held
//   may_break          player, block                darf er hier abbauen (für Blöcke, die eine Kraft mitnimmt)?  Dungeons, Siedlung
//   hero_xp_factor     player, reason               Faktor auf jede Heldenerfahrung (im Dungeon je Stufe mehr)  Dungeons
//   no_hero_xp         player, reason               ja, wenn er gerade gar keine bekommt (Vampir)               Vampir
//   staff_level        player                       Stufe des besten Stabs in den Händen (mehr Mana)            Magie
//   wants_mana         player                       ja, solange er die Manaleiste sehen soll (Stab in der Hand)  Magie
//   spell_cost         player                       was der gewählte Zauber des Stabs in seiner Hand kostet     Magie
//   golden             player                       wie viele Punkte goldene Herzen er noch hat (0: keine)              Held
//   window_size        player                    die Fenstergröße, die er gewählt hat: „normal“, „big“, „huge“, „plain“ – oder nichts (core/screen.js `large`)      Held
//   chapter_card       player                       ja, solange die Titelkarte eines Kapitels steht oder als Nächstes dran ist     Geschichte
//   toast_card         player                       ja, solange oben rechts ein Kärtchen steht (beide zugleich lägen übereinander)  Fortschritt
//   no_mana_regen      player                       ja, solange sein Mana nicht wiederkehrt (ein Fluch)         Magie
//   wings              player                       seine Schwingen, auch im Gleitflug („fae_elytra“, „minecraft:elytra“)      Ausrüstung
//   ban_factor         player                       Anteil, den ein Flugbann bei ihm hält (gute Schwingen: kürzer)      Ausrüstung
//   trap_factor        player                       Anteil des Schadens von Fallen, der bei ihm ankommt (0: keiner)     Ausrüstung
//   use_gate           player, key, block, face     ja, wenn sich dort ein Tor öffnete (Feenstaub, Herz der Schatten, Rissschlüssel)   Bauwerke
//   defeated_here      id, at, dimension            liegt der Boss dieses Horts besiegt am Boden?                       Bosse
//   recall_boss        player, id, at, dimension    ja, wenn er für eine Gabe wiederkommt                               Bosse
//   locate             id, from, dimension          { x, y, z, dimension, standing, kind } des nächsten Bauwerks – anfangs   Geschichte (story/locate.js)
//                                                   nichts, denn gesucht wird nebenher: ein paar Ticks später noch einmal fragen („village“: ein Dorf, gleich welches)
//   first_village      from                         der Ort des Dorfs, zu dem neue Spieler zuerst sollen, „search“, solange es noch gesucht wird – oder nichts   Geschichte (story/first.js)
//   talents            player                       { free, spent }: freie und vergebene Talentpunkte           Held
//   menu_key           player                       die Zahl, die das Menü öffnet (nur, wer mit der Tastatur spielt)      Held
//   ability_key        player, slot                 ja, wenn dieser Platz für ihn gerade die Taste der Fähigkeit ist (geduckt auf die Chronik)      Held
//   companions         player                       wie viele Tiere ihm gehören                                 Begleiter
//   tames              id                           womit man ein solches Tier zähmt (Kennung des Futters)      Begleiter
//   quest_target       player                       { name, x, y, z }, wohin ihn seine Questreihe gerade führt (Oberwelt)      Geschichte (story/chains.js)
//   town               player                       { tier 1–5, residents, beds, buildings, crowned, center … }  Siedlung
//   crown              player                       [Nyxar, Stadt, Ansehen, Thronsaal, Krone] – was zur Krönung schon da ist  Siedlung
//   enchant_power      player                       wie stark Verzauberungen gerade bei ihm wirken (1 ganz, 0.5 halb, 0 gar nicht)  Dungeons
//   recipe_card, tome, curse_item, forge_item, dish, drink, fish       fertige Gegenstände für Händler und Beute; fish_bag, upgrade_fish_bag, take_fish: der
//                      Beutel des Anglers für den Fischer (alles mit Beispielen: craft/offers.js)              Handwerk
//   village_name       dimension, at                Name des Dorfs an dieser Stelle (Text)                      Siedlung
//   claimed            dimension, x0, z0, x1, z1    ja, wenn dort jemand siedelt: Der Bauhof der Welt stellt dort nichts hin      Siedlung
//   meter              player, id                   eine Zahl für die Fortschritte („building/house“, „fish_species“, „hearts“, „branch/miner“, „spell/fire“ …
//                                                   alle Kennungen: progress/meters.js)                         wer sie führt
//   enchantments       item                         eigene Verzauberungen auf einem Gegenstand, ["lifesteal", …]  Handwerk
//   worn               player                       Kennungen („kingdomsatwar:mirror_ring“) des angelegten Schmucks, der gerade wirkt     Held
//   no_hearts          player                       ja, solange er sein Leben nicht sehen darf (ein Fluch): Die Leiste bleibt dann leer      Dungeons
//   jewels_silent      player                       ja, solange ein Fluch allen Schmuck verstummen lässt        Dungeons
//   no_ability         player                       ja, wenn er gerade keine Fähigkeit einsetzen kann (sagt ihm selbst, warum)       Vampir
//   no_use             player, stack                ja, wenn er diesen Gegenstand gerade nicht benutzen kann (sagt ihm selbst, warum; core/press.js fragt, wo das Spiel `itemUse` nicht meldet)      Dungeons
//   shot_item          player                       welchen Pfeil der Mod sein letzter Schuss gerade verbrauchte               Ausrüstung (gear/bows.js)
//   potion_time        player, bonus                Faktor auf die Dauer jedes Tranks (getrunken, geworfen, als Wolke; auch für Wesen); `bonus`: Zuschlag des Trinkenden     Held (Härte der Welt)
//   plant_rests        (der Block selbst)           ja, wenn diese Pflanze diesmal ruht, statt zu wachsen: Härte der Welt und Winter     Ereignisse (fields.js)
//   world_mode                                      { mode, hardcore, vampire } wie bei world_ready – nichts, solange niemand gewählt hat     Held
//   reputation         player                       Punkte                                                      Siedlung
//   standing           player                       wie man ihn dafür nennt („Geachtet“), ein Text              Siedlung
//   trade_discount     player, trader               Prozent Rabatt über Ansehen und Feilschen hinaus            Reiche, Siedlung
//   trade_free         player, trader               ja, wenn dieser Händler ihm alles schenkt (gekrönt)         Siedlung
//   trade_goods        id, amount, more             der Stapel zu einer besonderen Ware (Rezeptkarte, Fenster)  wer sie kennt
//   trade_label        id, more                     ihr Name, wenn der gewöhnliche nicht genügt („Buch (Schärfe III)“)      wer sie kennt
//   conquered          realm                        ist die Burg dieses Reichs erobert?                         Reiche
//   army               player                       Zahl der Soldaten                                           Heer
//   may_fight          player, id                   darf er diesen Boss schon wecken? (sagt ihm sonst, warum)   Geschichte
//   trail              player, poster               Lager der gesuchten Bande { x, z, name, gang } – dorthin führt der Bluthund   Krieg (Steckbriefe)
//   trail_open         gang, entity                 lebt die Bande noch?                                        Krieg
//   wanted             from, radius                 der nächste gesuchte Hauptmann, der noch lagert: { name, reward (Bronze), x, z }     Siedlung (town/robbers.js)
//   camps              from, radius                 alle Lager gesuchter Banden: [{ name, x, z, reward, state („waiting“ … „captured“) }]     Siedlung (ebenda)
//   sees_truth         player                       ja, wenn er Mimiks von echten Truhen unterscheidet (Talisman)       Held
//   may_enter          player, id                   darf er diese Welt schon betreten?                          Geschichte
//   friends            player, other                gehören sie zusammen (Gruppe)?                              Gruppe
//   downed             player, seconds              liegt er am Boden? (`seconds: true`: wie lange noch) – dann ist er kein Ziel mehr   Gruppe
//   helping_hand       player                       ja, wenn ihm im Dungeon der Segen der Kameradenhilfe gilt   Dungeons
//   dies_soon          player                       ja, wenn er im nächsten Augenblick ohnehin stirbt (im Dungeon wird erst abgerechnet) – dann hilft ihm niemand mehr auf   Dungeons
//   feud               player, other                liegen die beiden in Fehde? (dann hilft keiner dem anderen auf)   Reiche
//   festival                                        { id, day, treat: { item, amount, price } } des Fests von heute     Ereignisse
//   festival_places    dimension, at, radius        [{ x, y, z, name }], wo außer den Dörfern noch gefeiert wird (Masten, Wimpel, Feuerwerk)     Siedlung
//   snowfall                                        { left, thunder }, wenn im Winter Schnee statt Regen fällt  Ereignisse
//   sleepless                                       ja, solange niemand Schlaf findet (Blutmond, Finsternis): Bewohner und Soldaten bleiben auf     Ereignisse
//   storm              dimension, at                „sand“ oder „snow“, wenn hier gerade ein Sturm tobt        Ereignisse
//   vampire, shunned   player                       ja, wenn er ein Vampir ist; ja, wenn ihn die Menschen davonjagen (nicht im Kreativmodus)     Ereignisse
//   vampire_mode                                    ja, wenn es in dieser Welt Vampire gibt                     Ereignisse
//   blood, bat         player                       seine Blutpunkte (0–20); ja, wenn er gerade eine Fledermaus ist     Ereignisse
//   vampire_offers     profession                   was dieser Handwerker im Vampirdorf dazu verkauft: [{ item, amount, price, sell }]     Ereignisse
//   tarot              player                       die Karte, die er heute bei der Wahrsagerin zog („star“)    Ereignisse
//   downed             player                       liegt er am Boden?                                          Gruppe
//   immortal           player                       behält er sein Hab und Gut, wenn er in einer Kampfwelt fällt?   Held
//   waiting            player                       steht er noch im Warteraum oder sieht das Intro?            Gruppe
//   land               dimension, x, y, z           Gegend einer eigenen Welt (Java-Biom ohne Namensraum, „shadow_forest“); undefined,      Bauwerke
//                                                   wo keine ist oder ihr Boden noch fehlt
//   biome              player                       in welchem Biom der Java-Mod er steht („kingdomsatwar:shadow_forest“,    Klänge
//                                                   „minecraft:plains“): nicht getBiome() fragen, das kennt in einer eigenen Welt nur eines
//   boss_dies          boss                         der letzte Treffer fällt diesen Boss: Steht er noch einmal auf?    Dungeons (Fluch der untoten Wächter)
//   firm               entity                       wie fest dieses Wesen steht (0 bis 1; Java: KNOCKBACK_RESISTANCE)   Monster (mobs/armor.js)
//   regeneration       entity, quiet                Leben je Sekunde für ein verwundetes Monster oder einen     Bosse (sonst mobs/hardness.js:
//                                                   Boss; quiet: Ticks seit seiner letzten Wunde                0,5 nach fünf Sekunden Ruhe)
import { world } from "@minecraft/server";
import { culprit, felled, meant } from "./combat.js";
import { guard, report } from "./time.js";

const listeners = new Map();

export function on(name, fn) {
  if (!listeners.has(name)) listeners.set(name, []);
  listeners.get(name).push(fn);
}

export function emit(name, data = {}) {
  for (const fn of listeners.get(name) ?? []) {
    try {
      const result = fn(data);
      if (result instanceof Promise) result.catch(error => report(`on ${name}`, error));
    } catch (error) {
      report(`on ${name}`, error);
    }
  }
}

const answers = new Map();

/** Bietet eine Antwort auf eine Frage an; mehrere sind erlaubt, die erste, die nicht `undefined` ist, gilt. */
export function answer(name, fn) {
  if (!answers.has(name)) answers.set(name, []);
  answers.get(name).push(fn);
}

/** Gibt es jemanden, der auf diese Frage antwortet? */
export const known = name => answers.has(name);

export function ask(name, data = {}, fallback) {
  for (const fn of answers.get(name) ?? []) {
    try {
      const value = fn(data);
      if (value !== undefined) return value;
    } catch (error) {
      report(`ask ${name}`, error);
    }
  }
  return fallback;
}

// Was das Spiel selbst meldet, einmal für alle übersetzt
world.afterEvents.entityDie.subscribe(guard("enemy_killed", event => {
  const killer = culprit(event.damageSource);
  if (killer?.isValid && killer.typeId === "minecraft:player" && event.deadEntity.isValid) {
    // (wer erst noch fiel, starb an dem, was sein Bezwinger da in der Hand hatte – nicht an dem, was er inzwischen hält)
    const fell = felled.get(event.deadEntity.id), weapon = fell ? fell.weapon : killer.getComponent("minecraft:equippable")?.getEquipment("Mainhand");
    emit("enemy_killed", { player: killer, entity: event.deadEntity, id: event.deadEntity.typeId, weapon, cause: meant(event.deadEntity, event.damageSource.cause) });
  }
}));
world.afterEvents.playerDimensionChange.subscribe(guard("dimension_entered", event => {
  emit("dimension_entered", { player: event.player, id: event.toDimension.id, from: event.fromDimension.id });
}));
world.afterEvents.entityTamed.subscribe(guard("tamed", event => {
  const { entity, tamingEntity: player } = event;
  if (player?.isValid && player.typeId === "minecraft:player" && entity?.isValid) emit("tamed", { player, entity, id: entity.typeId });
}));
