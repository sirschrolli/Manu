// Angeln: Artenliste, Gewichte, Drill – und einmal ganz: auswerfen, warten, Biss, drillen, Fang im Beutel, Buch, essen, Wettbewerb. Dazu Lava und Leere.
import { BiomeTypes, ItemStack, world } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { answers, probe } from "./lib/probe.js";
import { bot } from "./lib/bot.js";
import { playing } from "../craft/play.js";
import { countOf, give } from "../craft/bag.js";
import { bagOf, BAG, contents, takeFish, upgrade } from "../fishing/bag.js";
import { describe, note, picture, starsOf, waters } from "../fishing/book.js";
import { castOf, next, reelIn, useRod } from "../fishing/cast.js";
import { stash } from "../core/coins.js";
import { clearAnswers } from "../core/menu.js";
import { openOptionGroup } from "../core/options.js";
import { set as choose, setting } from "../hero/settings.js";
import { loot } from "../fishing/catch.js";
import { contests, enter, finish, force, holdNow, ranking, trophy, whenNext } from "../fishing/contest.js";
import { eatFish } from "../fishing/eat.js";
import { manners } from "../fishing/fight.js";
import { CHAPTERS, COUNT, find, fits, species, speciesOf, waterOf } from "../fishing/kinds.js";
import { logOf } from "../fishing/log.js";
import { candidates, haste, pickFish, rodPower, rollSize, weight, zoneBonus } from "../fishing/pick.js";
import { habitatsOf, spotOf, waterAt } from "../fishing/places.js";
import { LAIRS } from "../ambience/land.js";
import { CELL, enter as register, PEOPLED, strike } from "../world/places.js";
import { fishStack, refresh } from "../fishing/stack.js";
import { offersFor } from "../town/shop.js";
import { JAVA_BIOMES } from "../data/craft_biomes.js";
import { REALMS } from "../worlds/realms.js";

probe("angeln", async ({ ok, equal, player, dimension, at, wait }) => {
  // Rechnen
  equal(COUNT, 8369, "Arten");
  equal([waterOf(find("brook_trout")), fits(find("octopus"), "shellfish"), fits(find("pufferfish"), "any"), find("cod").item], ["freshwater", true, false, "minecraft:cod"], "Gruppen der Küche");
  equal(habitatsOf({ realm: "overworld", biome: "minecraft:snowy_taiga", medium: "W" }), ["fresh", "fresh_cold"], "Lebensräume");
  equal(habitatsOf({ realm: "nether", biome: "minecraft:warped_forest", medium: "L" }), ["lava", "lava_warped"], "Lava");
  const river = { realm: "overworld", biome: "minecraft:river", medium: "W", habitats: ["fresh"] }, sky = { day: true, fixed: false, rain: false, thunder: false };
  equal([Math.round(weight(find("brook_trout"), river, sky, 0)), Math.round(weight(find("catfish"), river, sky, 0) * 100) / 100], [100, 5.04], "Gewicht am Tag");
  const counts = [0, 0, 0, 0, 0];
  for (let i = 0; i < 400; i++) counts[pickFish(river, sky, 0)?.rarity ?? 0]++;
  ok(counts[0] > counts[1] && counts[1] > counts[2] && counts[4] < 40, `Seltenheiten im Fluss ${counts}, ${candidates(river).length} Arten`);
  ok([...Array(50)].every(() => rollSize(find("pike"), false) >= 45 && rollSize(find("pike"), true) <= 120), "Größe");
  equal([rodPower("kingdomsatwar:kraken_fishing_rod", { medium: "W", sea: true }), rodPower("minecraft:fishing_rod", {}).luck, Math.round(haste(0.25, 0.5) * 1000), zoneBonus(9, 3, 0.3, 1)], [{ haste: 0.5, zone: 0.3, luck: 3 }, 0, 625, 0.6], "Ruten");
  equal(speciesOf(fishStack("pike")).id, "pike", "Art steht am Fisch");
  const words = JSON.stringify(fishStack("pike").getRawLore());
  ok(["fish.kingdomsatwar.pike", "fishing.kingdomsatwar.size", "fishing.kingdomsatwar.eaten"].every(key => words.includes(key)), `Größe und Wirkung stehen am Fisch: ${words}`);
  ok(note(species(0).number).length && waters("rivers").length > 10, "Fischbuch");
  // Jedes Gewässer im Buch gibt es auch: in der Oberwelt eine Landschaft des Erzeugers oder das Land um ein Drachennest, in den eigenen Welten eine ihrer Gegenden
  const elsewhere = /^(nether_wastes|crimson_forest|warped_forest|soul_sand_valley|basalt_deltas|the_end|end_\w+|small_end_islands)$/, regions = new Set([...REALMS.flatMap(realm => realm.lands), ...Object.values(LAIRS)]);
  const names = name => [name, ...Object.keys(JAVA_BIOMES).filter(id => JAVA_BIOMES[id] === name)];
  equal(CHAPTERS.flatMap(waters).map(water => water.key).filter(key => {
    const [space, name] = key.split(":");
    if (key === "wide" || space === "minecraft" && elsewhere.test(name)) return false;
    return space === "minecraft" ? !names(name).some(id => BiomeTypes.get(`kingdomsatwar:mc_${id}`)) : !regions.has(name) && !BiomeTypes.get(key);
  }), [], "Gewässer, die es nirgends gibt");
  const bites = (fish, biome) => candidates({ realm: "overworld", biome, medium: "W", habitats: ["fresh"] }).some(({ id }) => id === fish);
  equal([bites("highice_stickleback", "kingdomsatwar:frost_peaks"), bites("rockshore_manta", "kingdomsatwar:storm_coast"), bites("farsight_climbing_perch", "kingdomsatwar:rock_gorges"),
    bites("fallbrook_goldfish", "minecraft:windswept_savanna"), bites("fallbrook_goldfish", "minecraft:river")], [true, true, true, true, false], "Fische der ersetzten Landschaften leben in der neuen");
  // Um ein Drachennest liegt sein eigenes Land – auch für die Fische
  const nest = register("overworld", Math.floor(at.x / CELL), Math.floor(at.z / CELL), { k: "fire_dragon_lair", p: [at.x, at.y, at.z], s: PEOPLED, v: 0 }), spot = spotOf(dimension, { x: at.x + 20, y: at.y, z: at.z }, "L");
  strike("overworld", Math.floor(at.x / CELL), Math.floor(at.z / CELL));
  equal([nest.kind, spot.biome, candidates(spot).filter(fish => fish.biome === "kingdomsatwar:ashlands").length, waterAt(dimension, at) === "kingdomsatwar:ashlands"], ["fire_dragon_lair", "kingdomsatwar:ashlands", 21, false], "in der Lava am Feuernest beißen seine Fische");
  const riddle = JSON.stringify(describe({ fish: {}, eaten: {} }, find("river_perch")));
  equal([["fishing.kingdomsatwar.time", "fishing.kingdomsatwar.size", "eaten.unknown", "count.none"].filter(key => !riddle.includes(key)), starsOf(find("river_perch")) <= 2, starsOf(find("dragon_koi")) >= 4, picture(find("pike"), false), picture(find("cod"), false)],
    [[], true, true, "textures/kaw/gui/fish_shadow/pike", "textures/kaw/gui/fish_shadow/winterwood_haddock"], "auch ein Schatten im Buch verrät, wann und wo er beißt");
  equal([whenNext(3, 0), whenNext(5, 0), whenNext(6, 500), whenNext(6, 5000), whenNext(6, 13000)].map(line => JSON.stringify(line).match(/contest\.(\w+)/)?.[1]), ["next", "tomorrow", "morning", "today", "ended"], "wann der nächste Wettbewerb ist");
  ok(loot("gameplay/fishing/treasure").length + loot("gameplay/fishing/treasure_lava").length + loot("gameplay/fishing/junk").length >= 3, "Beutetabellen");

  // Teich
  dimension.runCommand("fill 3 117 -5 13 119 5 stone");
  dimension.runCommand("fill 4 118 -4 12 119 4 water");
  dimension.runCommand("fill 3 116 -5 13 116 5 stone");
  const { me, act } = await player(), feats = [];
  on("feat", ({ id }) => feats.push(id));
  const bag = me.getComponent("minecraft:inventory").container;
  bag.setItem(0, new ItemStack("kingdomsatwar:iron_fishing_rod"));
  bag.setItem(1, new ItemStack(BAG));
  bag.setItem(2, new ItemStack("kingdomsatwar:bait_worm", 4));
  me.selectedSlotIndex = 0;
  await act("lookAt", { x: 7, y: 120.4, z: 0.5 });
  await act("use", 0);
  for (let i = 0; i < 40 && castOf(me)?.state === "fly"; i++) await wait(2);
  let cast = castOf(me);
  ok(cast && cast.state !== "fly" && cast.medium === "W", `Schwimmer treibt: ${cast?.state} ${cast?.medium} ${JSON.stringify(cast?.at)}`);
  ok(Math.abs(cast.at.y - 119.88) < 0.1 && cast.hook.getProperty("kingdomsatwar:line_len") > 2, `an der Oberfläche, Schnur ${cast.hook.getProperty("kingdomsatwar:line_len")}`);
  // die Schnur: Das Gerät erfährt, wo Auge und Rutenspitze sind (auf 128 Blöcke genau, das genügt ihm)
  const eye = { x: me.location.x, y: me.location.y + 1.62, z: me.location.z }, told = name => cast.hook.getProperty(`kingdomsatwar:${name}`), rest = v => ((v % 128) + 128) % 128;
  ok(["x", "y", "z"].every(k => Math.abs(told(`eye_${k}`) - rest(eye[k])) < 0.01), `Auge ${["x", "y", "z"].map(k => told(`eye_${k}`))} ist ${JSON.stringify(eye)}`);
  const far = Math.hypot(told("tip_x"), told("tip_z"));
  ok(far > 0.7 && far < 1.2 && told("tip_y") < -0.3 && told("tip_y") > -0.6, `Rutenspitze von außen: ${far} weit, ${told("tip_y")} unter dem Auge`);
  equal([told("mine"), told("fov"), me.getItemCooldown("kaw_cast") > 0], [0, 60, true], "nur der Angler selbst gilt als Angler; Sichtfeld; Rute weiß, dass sie ausgeworfen ist");
  console.warn(`[KAW] WARTEN ${cast.left} Ticks, ${JSON.stringify(cast.spot)}`);
  cast.left = 3;
  for (let i = 0; i < 60 && castOf(me)?.state !== "bite"; i++) await wait(2);
  equal(castOf(me)?.state, "bite", "Biss");
  next.species = find("river_perch");
  await act("use", 0);
  await wait(3);
  ok(playing(me), "Drill läuft");
  const pace = await bot(me, wait);
  console.warn(`[KAW] SPIEL Drill: ${pace.toFixed(2)} Nachrichten je Sekunde`);
  equal([manners("picture", 1), manners("picture", 9).pace, manners("picture", 9).patient > 1.3, manners("line", 1).pace], [{ pace: 1, patient: 1, edge: 0.012 }, 1, true, 0.6], "nah am Server gelten Javas Werte, weit weg reißt er sich langsamer los – schneller oder langsamer schwimmt er nie");
  ok(pace < 9, `Drill: ${pace.toFixed(1)} Nachrichten je Sekunde`);
  await wait(16);                                                      // (so lange gilt nach dem Drill kein Klick: tests/eingaben.js)
  equal([logOf(me).fish.river_perch?.[0], bagOf(me)?.total, castOf(me) ?? null], [1, 1, null], "Barsch im Buch und im Beutel, Haken eingeholt");
  equal(countOf(me, s => s.typeId === "kingdomsatwar:bait_worm"), 3, "ein Köder weniger");
  const rod = bag.getItem(0);                                          // festhalten: Mit dem Stapel verschwinden auch seine Bausteine
  equal(rod.getComponent("minecraft:durability").damage, 1, "Rute abgenutzt");
  ok(describe(logOf(me), find("river_perch")) && JSON.stringify(bag.getItem(1).getRawLore()).includes("fish.kingdomsatwar.river_perch"), "Beutel zeigt den Inhalt");

  // die Angel von Minecraft und ein Fisch ohne Beutel
  bag.setItem(1, undefined);
  bag.setItem(0, new ItemStack("minecraft:fishing_rod"));
  await act("lookAt", { x: 7, y: 120.4, z: 0.5 });
  await act("use", 0);
  for (let i = 0; i < 40 && castOf(me)?.state === "fly"; i++) await wait(2);
  equal([castOf(me)?.medium, dimension.getEntities({ type: "minecraft:fishing_hook" }).length], ["W", 0], "Vanilla-Angel wirft unseren Schwimmer");
  castOf(me).left = 2;
  for (let i = 0; i < 60 && castOf(me)?.state !== "bite"; i++) await wait(2);
  next.species = find("carp");
  await act("use", 0);
  await bot(me, wait);
  await wait(70);
  equal(countOf(me, s => speciesOf(s)?.id === "carp"), 1, "Karpfen im Inventar");

  // Lava und Leere
  dimension.runCommand("fill 4 118 -4 12 119 4 air");                  // erst leeren: Lava neben Wasser wird zu Obsidian
  await wait(5);
  dimension.runCommand("fill 4 118 -4 12 119 4 lava");
  await act("stopUse");
  bag.setItem(0, new ItemStack("kingdomsatwar:glut_fishing_rod"));
  await wait(5);
  await act("lookAt", { x: 7, y: 120.4, z: 0.5 });
  await act("use", 0);
  for (let i = 0; i < 40 && castOf(me)?.state === "fly"; i++) await wait(2);
  if (!castOf(me)) {                                                   // der simulierte Spieler hält die Angel von eben manchmal noch fest
    useRod(me);
    for (let i = 0; i < 40 && castOf(me)?.state === "fly"; i++) await wait(2);
  }
  equal(castOf(me)?.medium, "L", `treibt auf Lava (${castOf(me)?.state}, dort ${dimension.getBlock({ x: 7, y: 119, z: 0 })?.typeId})`);
  await wait(20);
  ok(castOf(me)?.hook.isValid, "verbrennt nicht");
  useRod(me);
  equal(castOf(me) ?? null, null, "eingeholt");
  const hooks = () => dimension.getEntities({ type: "kingdomsatwar:bobber" });
  await wait(3);
  ok(hooks().length === 1 && hooks()[0].getProperty("kingdomsatwar:state") === 4, `der Schwimmer kommt an der Schnur zurück (${hooks().length})`);
  await wait(10);
  equal([hooks().length, me.getItemCooldown("kaw_cast")], [0, 0], "… und ist wieder an der Rute");
  dimension.runCommand("fill 4 118 -4 12 119 4 air");

  // Einstellungen: einfache Anzeige und eigenes Sichtfeld stehen im Hauptmenü unter „Angeln und Minispiele“
  answers(me, ["handwerk.wahl.einfach", "handwerk.wahl.blick", 9]);
  await openOptionGroup(me, "games");
  clearAnswers();
  equal([setting(me, "games"), setting(me, "rod_view")], ["line", 70], "Einstellungen übernommen");
  useRod(me);
  await wait(4);
  equal(castOf(me)?.hook.getProperty("kingdomsatwar:fov"), 70, "die Schnur rechnet mit dem eigenen Sichtfeld");
  reelIn(castOf(me), true);
  choose(me, "games", "picture");
  choose(me, "rod_view", "auto");

  // Beutel, essen
  bag.setItem(1, new ItemStack(BAG));
  give(me, fishStack("pike", 3));
  ok(upgrade(me) && bagOf(me).capacity === 96 && bagOf(me).price === 14, "Beutel erweitert");
  ok(takeFish(me, 1, 2) && !takeFish(me, 1, 2), "zwei ungewöhnliche verkauft, ein dritter reicht nicht");
  equal(contents(bag.getItem(1)).level, 1, "Stufe bleibt");
  // ein Hecht aus einer früheren Fassung, mit kürzerer Beschreibung: Er bekommt die heutige, damit der nächste dazupasst
  const old = fishStack("pike", 2);
  old.setLore(old.getRawLore().slice(0, 1));
  const without = id => [...Array(bag.size).keys()].forEach(i => speciesOf(bag.getItem(i))?.id === id && bag.setItem(i, undefined));
  without("pike");      // (der dritte von vorhin)
  bag.setItem(5, old);
  refresh(bag);
  equal([stash(bag, fishStack("pike")), bag.getItem(5).amount, speciesOf(bag.getItem(5)).id], [undefined, 3, "pike"], "alte und neue Fische einer Art stapeln, auch hinter einem freien Platz");
  const many = fishStack("pike", 63);
  equal([stash(bag, many), many.amount, bag.getItem(5).amount], [undefined, 63, 64], "der Stapel läuft voll, der übergebene bleibt, wie er war");
  equal([...Array(bag.size).keys()].reduce((n, i) => n + (speciesOf(bag.getItem(i))?.id === "pike" ? bag.getItem(i).amount : 0), 0), 66, "und der Rest liegt daneben");
  without("pike");
  // Der Fischer verkauft die nächste Stufe, auch wer noch keinen Beutel hat, sieht das Angebot
  const stand = dimension.spawnEntity("minecraft:armor_stand", { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  const upgrades = offersFor(me, stand, { kind: "villager/fisher" }).filter(({ special }) => special === "fish_bag_upgrade").map(({ pay, name }) => [pay, name.with?.rawtext?.map(part => part.text) ?? name.with]);
  equal(upgrades, [[14, ["3", "128"]]], "Beutel-Erweiterung: Aus Stufe 2 wird Stufe 3");
  stand.remove();
  eatFish(me, find("pike"));
  ok(me.getEffect("strength") && logOf(me).eaten.pike, "Hecht macht stark");
  const before = { ...me.location };
  eatFish(me, find("ender_salmon"));
  ok(Math.hypot(me.location.x - before.x, me.location.z - before.z) > 0.5, "Enderlachs versetzt");

  // Wettbewerb
  world.setTimeOfDay(2000);
  ok(holdNow(me), "eröffnet");
  const [contest] = contests();
  equal(contest.rivals.length, 3, "drei Rivalen");
  enter(contest, me, "arapaima", 9999, 2000);
  equal([ranking(contest, 12000)[0][0], ranking(contest, 12000)[0][4], contest.leader], [me.name, true, `@${me.name}`], "vorn");
  // ein Nachbar fängt einen noch größeren: Er führt, und es wird verkündet
  contest.rivals[0].catches.push(["sturgeon", 12000, 2100]);
  world.setTimeOfDay(2200);
  for (let i = 0; i < 24 && contest.leader.startsWith("@"); i++) await wait(5);
  equal(contest.leader, `${contest.rivals[0].name}|sturgeon|12000`, "der Nachbar übernimmt die Führung");
  contest.rivals[0].catches.pop();
  ok(JSON.stringify(trophy(0, contest, [me.name, "arapaima", 9999]).getRawLore()).includes("fish.kingdomsatwar.arapaima"), "der Pokal nennt den Fang");
  finish(contest);
  equal([countOf(me, s => s.typeId === "kingdomsatwar:gold_angler_trophy"), countOf(me, s => s.typeId === "kingdomsatwar:silver_coin")], [1, 3], "Goldpokal und drei Silber");
  contests().length = 0;
  force(false);
  world.setTimeOfDay(1000);
  answers(me, []);
  const meter = id => ask("meter", { player: me, id });
  equal([meter("fish_species"), meter("fish_total"), meter("fish_chapter/rivers"), meter("fish_habitat/fresh"), meter("fish_rarity/legendary")], [2, 2, 2, 2, 0], "Zahlen für die Fortschritte");
  ok(meter("fish_best") >= 10 && feats.includes("adventure/fishing_contest"), `größter Fang ${meter("fish_best")}, Erfolge ${feats}`);
}, { seconds: 110 });
