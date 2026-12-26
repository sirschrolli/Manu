// Gegenprobe der Geschichte: Niemand bleibt hängen – weder wer mitten im Intro geht oder stirbt, noch wessen Questreihe ins Meer oder zu einem
// verschwundenen Hauptmann führt.
import { BlockPermutation, HudElement, InputPermissionCategory as Input, system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { hurt } from "../core/combat.js";
import { watchWindows } from "../core/menu.js";
import { tapped } from "../core/tap.js";
import { ground, wet } from "../story/ambush.js";
import * as chains from "../story/chains.js";
import { introAt, introOf, leftovers, play, watching } from "../story/intro/index.js";
import { own, resetPlayer } from "../story/state.js";
import { answers, probe } from "./lib/probe.js";

const life = entity => entity.getComponent("minecraft:health").currentValue;
const free = player => [Input.LateralMovement, Input.Jump, Input.Mount].every(what => player.inputPermissions.isPermissionCategoryEnabled(what));
const seconds = (player, effect) => Math.round((player.getEffect(effect)?.duration ?? 0) / 20);

probe("Gegenprobe Geschichte: Intro", async ({ ok, equal, player, at, wait }) => {
  const time = world.getAbsoluteTime();
  const { me: anna, act } = await player({ name: "Annika" });
  const { me: bert } = await player({ name: "Bertram", at: { x: at.x + 4.5, y: at.y, z: at.z + 0.5 } });
  try {
    for (const person of [anna, bert]) {
      resetPlayer(person);
      own.of(person).flags = [];
    }
    let over = 0;
    const { me: carl } = await player({ name: "Karl", at: { x: at.x - 4.5, y: at.y, z: at.z + 0.5 } });
    // (Dora ist gerade in einer anderen Welt: Sie sieht ohnehin nichts davon, und gestört wird niemand)
    const nether = world.getDimension("nether"), { me: dora } = await player({ name: "Dora", at: { x: at.x - 8.5, y: at.y, z: at.z + 0.5 } });
    dora.teleport({ x: 0.5, y: 200, z: 0.5 }, { dimension: nether });
    dora.addEffect("slow_falling", 2000, { showParticles: false });
    await wait(20);
    play([anna, bert], { staged: true, done: () => over++ });
    for (let i = 0; i < 100 && !introOf(anna)?.t; i++) await wait(5);
    introAt(anna, 20);
    await wait(10);
    ok(watching(anna) && watching(bert) && !free(anna) && seconds(bert, "invisibility") > 900, "beide sehen zu");
    const { hidden } = introOf(anna);
    ok(hidden.length > 0 && hidden.every(ids => ids.length === 2 && ids.includes(carl.id) && ids.includes(dora.id)), `Karl und Dora sehen die ${hidden.length} Darsteller nicht: ${JSON.stringify(hidden)}`);
    let across = "geht";
    try {
      dora.setPropertyOverrideForEntity(dora.dimension.id === nether.id ? anna.dimension.getEntities({ families: ["kaw_vision"] })[0] : undefined, "kingdomsatwar:unseen", true);
    } catch (error) {
      across = String(error);
    }
    console.warn(`[KAW] Darsteller vor jemandem in ${dora.dimension.id} verbergen: ${across}`);
    dora.teleport({ x: at.x - 8.5, y: at.y, z: at.z + 0.5 }, { dimension: anna.dimension });
    await wait(20);
    equal([introOf(anna)?.faults, dora.dimension.id], [0, "minecraft:overworld"], "Dora kommt herüber, die Vorstellung läuft weiter");

    // --- mittendrin gegangen: Er gehört nicht mehr dazu, auch wenn er gleich wiederkommt
    const { id } = bert;
    system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: "Bertram", action: "leave" }));
    for (let i = 0; i < 40 && bert.isValid; i++) await wait(2);
    ok(!bert.isValid && !watching({ id }) && watching(anna) && !over, "Bertram ist gegangen, Annika sieht weiter zu");
    const { me: back } = await player({ name: "Bertram", at: { x: at.x + 4.5, y: at.y, z: at.z + 0.5 } });
    await wait(5);
    const before = life(back);
    hurt(back, 4);
    await wait(3);
    ok(introOf(anna).hidden.every(ids => ids.includes(back.id)), "die Darsteller sieht er nicht mehr");
    ok(!ask("waiting", { player: back }) && life(back) < before, `wieder da, spielt er mit: Leben ${before} -> ${life(back)}`);

    // --- mittendrin gestorben (durch einen Befehl): gleich wieder frei
    anna.kill();
    for (let i = 0; i < 40 && watching(anna); i++) await wait(1);
    ok(!watching(anna) && free(anna), "Annika starb und ist frei");
    for (let i = 0; i < 40 && !over; i++) await wait(2);
    await act("respawn");
    await wait(20);
    equal([over, anna.isValid && life(anna) > 0, seconds(anna, "invisibility"), anna.fogSettings.getTags().includes("kaw_intro")], [1, true, 0, false], "die Vorstellung ist aus, sie steht wieder auf");

    // --- was auf dem Spielstand liegen blieb, weil die Welt mittendrin zuging, ist beim nächsten Betreten fort; ein Trank bleibt
    anna.addEffect("invisibility", 18000, { showParticles: false });
    anna.addEffect("night_vision", 3600);
    anna.fogSettings.push("kingdomsatwar:intro_dusk", "kaw_intro");
    anna.onScreenDisplay.hideAllExcept([HudElement.TouchControls]);
    const bars = anna.onScreenDisplay.getHiddenHudElements().length;
    leftovers(anna);
    ok(bars > 5 && !anna.onScreenDisplay.getHiddenHudElements().length, `ausgeblendet waren ${bars} Leisten, jetzt ${anna.onScreenDisplay.getHiddenHudElements()}`);
    equal([seconds(anna, "invisibility"), seconds(anna, "night_vision") > 170, anna.fogSettings.getTags().includes("kaw_intro")], [0, true, false], "Reste fort, der Trank wirkt");
    anna.removeEffect("night_vision");
  } finally {
    world.setAbsoluteTime(time);
  }
}, { seconds: 60 });

probe("Gegenprobe Geschichte: Questreihe", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Annika" });
  answers(me, []);
  chains.resetChains(me);
  const caravan = chains.CHAINS.find(chain => chain.id === "caravan"), mine = chains.log(me);

  // --- die Spur liegt an Land (wo es im Umkreis welches gibt)
  const places = [], from = Date.now();
  for (let i = 0; i < 10; i++) {
    chains.start(me, caravan);
    places.push(mine.target);
    chains.abandon(me);
  }
  const each = (Date.now() - from) / 10, land = places.filter(place => !wet(dimension, place));
  let around = 0;
  for (let k = 0; k < 60; k++) if (!wet(dimension, { x: Math.round(at.x + Math.cos(k) * (300 + k * 3)), z: Math.round(at.z + Math.sin(k) * (300 + k * 3)) })) around++;
  ok(land.length >= Math.min(9, around / 6), `zehn Spuren, ${land.length} an Land (ringsum sind es ${Math.round(around / 0.6)} %; ${each.toFixed(1)} ms je Wahl)`);
  console.warn(`[KAW] Spuren: ${land.length} von 10 an Land, ringsum ${Math.round(around / 0.6)} %, ${each.toFixed(1)} ms je Wahl`);

  // --- liegt sie doch im Meer, rückt sie aufs Trockene zwischen dort und dem Spieler
  const sea = Array.from({ length: 64 }, (_, k) => ({ x: Math.round(at.x + Math.cos(k * Math.PI / 8) * (79 - 6 * Math.floor(k / 16))), z: Math.round(at.z + Math.sin(k * Math.PI / 8) * (79 - 6 * Math.floor(k / 16))) })).find(place => !ground(dimension, place.x, place.z));
  if (ok(sea, "ringsum lässt sich nirgends etwas nicht bauen")) {
    chains.start(me, caravan);
    mine.target = { ...sea, built: false };
    await wait(130);
    ok(mine.chapter === 1 || mine.target?.built, `der Wagen liegt auf dem Trockenen: ${JSON.stringify(mine.target)}, Kapitel ${mine.chapter + 1}`);
    for (let i = 0; i < 10 && mine.chapter === 0; i++) {
      me.teleport({ x: mine.target.x + 0.5, y: at.y, z: mine.target.z - 4 });
      await wait(10);
    }
    equal(chains.stepOf(me)?.kind, "gang", "und er wird gefunden");
  }
  chains.resetChains(me);

  // --- der Hauptmann verschwindet, ohne dass es jemand zählt: Ein anderer führt die Bande
  dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 8} ${at.z + 16} air`);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 14.5 });
  me.addEffect("resistance", 1200, { amplifier: 4, showParticles: false });
  Object.assign(mine, { active: "caravan", chapter: 1, target: { x: at.x, z: at.z, built: false }, gang: { first: "Ulf", epithet: 0 } });
  await wait(45);
  const first = mine.gang?.captain && world.getEntity(mine.gang.captain);
  if (!ok(mine.target?.built && first?.isValid, "das Lager steht, der Hauptmann ist da")) return;
  first.remove();
  await wait(110);
  const second = mine.gang?.captain && world.getEntity(mine.gang.captain);
  ok(second?.isValid && second.id !== first.id, "nach vier Sekunden steht ein anderer da");
  // (mit Beinamen, wie in Java und im Questbuch)
  equal(second?.isValid && second.nameTag, "§cUlf der Rote", "und er heißt wie im Questbuch");
  second?.kill();
  await wait(10);
  equal(chains.stepOf(me)?.kind, "bring", "er fällt, das Kapitel ist geschafft");
  chains.resetChains(me);
}, { seconds: 100 });

// Die Werkbank von Minecraft: Den Kompass gibt es nur noch als Wegkompass, und auf einer Karte aus neun Blatt Papier sieht man, wo man ist
probe("Gegenprobe Geschichte: Kompass und Karte", async ({ ok, equal, dimension, at, wait }) => {
  /** Lässt den Werkbankautomaten herstellen, was in den neun Fächern liegt; gibt zurück, was herausfällt. */
  const craft = async slots => {
    dimension.setBlockPermutation(at, BlockPermutation.resolve("minecraft:crafter", { orientation: "north_up" }));
    [...slots].forEach((key, i) => WARE[key] && dimension.runCommand(`replaceitem block ${at.x} ${at.y} ${at.z} slot.container ${i} ${WARE[key]}`));
    await wait(4);
    dimension.setBlockType({ ...at, y: at.y + 1 }, "minecraft:redstone_block");
    await wait(16);
    const found = dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 6 }), out = found.map(item => item.getComponent("minecraft:item").itemStack);
    found.forEach(item => item.remove());
    for (let i = 0; i < 9; i++) dimension.runCommand(`replaceitem block ${at.x} ${at.y} ${at.z} slot.container ${i} air`);
    for (const y of [1, 0]) dimension.setBlockType({ ...at, y: at.y + y }, "minecraft:air");
    await wait(4);
    return out.map(stack => `${stack.typeId}${stack.typeId === "minecraft:empty_map" ? ` ${stack.localizationKey}` : ""}`);
  };
  const WARE = { N: "minecraft:gold_nugget", C: "minecraft:copper_ingot", R: "minecraft:redstone", I: "minecraft:iron_ingot", P: "minecraft:paper", E: "minecraft:echo_shard", O: "minecraft:compass", W: "kingdomsatwar:waystone_compass" };
  const way = await craft(" N CRC C ");
  if (!ok(way.length, "der Automat stellt nichts her")) return;
  equal(way, ["kingdomsatwar:waystone_compass"], "Wegkompass");
  equal(await craft(" I IRI I "), [], "der Kompass von Minecraft");
  equal(await craft("EEEEOEEEE"), [], "Bergungskompass mit dem alten Kompass");
  equal(await craft("EEEEWEEEE"), ["minecraft:recovery_compass"], "Bergungskompass mit dem Wegkompass");
  const map = await craft("PPPPPPPPP");
  ok(map.length === 1 && /ocator/.test(map[0]), `Karte: ${map}`);
}, { seconds: 30 });

// Beim Herold und beim Dungeonhändler, zu zweit: Ein Tipp öffnet genau ein Fenster. Meldet das Spiel den, der tippte (echte Spieler), geht es bei ihm auf, auch
// wenn der andere näher steht; nur wo es ihn nicht nennt (simulierte Spieler), ist es der nächste.
probe("Gegenprobe Geschichte: Ansprechen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me: anna, act } = await player({ name: "Annika", at: { x: at.x + 0.5, y: at.y, z: at.z + 3.5 } });
  const { me: bert } = await player({ name: "Bertram", at: { x: at.x + 0.5, y: at.y, z: at.z + 1.5 } });
  answers(anna, []);
  answers(bert, []);
  const opened = [];
  watchWindows(who => opened.push(who.name));
  try {
    for (const id of ["guild_herald", "dungeon_trader"]) {
      const person = dimension.spawnEntity(`kingdomsatwar:${id}`, { x: at.x + 0.5, y: at.y, z: at.z - 0.5 });
      await wait(30);
      opened.length = 0;
      await act("interactEntity", person.id);
      await wait(10);
      equal(opened, ["Bertram"], `${id}: ein Tipp, ein Fenster`);
      // … und wie es bei einem echten Spieler kommt: Das Spiel nennt Annika
      opened.length = 0;
      const tap = act("interactEntity", person.id);
      await wait(1);
      tapped(person, anna);
      await tap;
      await wait(10);
      equal(opened, ["Annika"], `${id}: Annika tippt, Bertram steht näher – das Fenster gehört ihr`);
      person.remove();
      await wait(5);
    }
  } finally {
    watchWindows(undefined);
  }
}, { seconds: 40 });
