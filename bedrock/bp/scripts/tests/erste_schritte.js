// Die ersten zwei Stunden eines Neulings: die kleinen Ziele bis zur eigenen Siedlung (story/steps.js), der Wegweiser zum nächsten Dorf und zum Gildenherold, der
// Hinweis am ersten Abend, Tiere, die man zähmen kann, der Weg zurück zu den eigenen Sachen – und dass ein alter Bekannter davon nicht überschüttet wird.
import { ItemStack, world } from "@minecraft/server";
import { ask, emit } from "../core/bus.js";
import { pretendDevice } from "../core/device.js";
import { answers, watchWindows } from "../core/menu.js";
import { openHub } from "../core/hub.js";
import { watchTexts } from "../core/text.js";
import { hero, levelFor, total } from "../hero/state.js";
import { suggest } from "../hero/tree.js";
import { setXp } from "../hero/level.js";
import { learn, clearTree } from "../hero/learn.js";
import { announceRealm } from "../war/realm/land.js";
import { realmAt } from "../war/realm/realms.js";
import { openChronicle, welcome } from "../story/chronicle.js";
import * as chains from "../story/chains.js";
import { nearestVillage } from "../story/locate.js";
import { aim, pointer, target } from "../story/guide.js";
import { silence } from "../story/narrator.js";
import { accept, log, refresh, resetQuests, template, turnIn } from "../story/quests.js";
import { current, own, resetPlayer, resetWorld, seal } from "../story/state.js";
import { hurry, nextLine, nextStep, openSteps, restart } from "../story/steps.js";
import { probe } from "./lib/probe.js";

const read = [];
const listen = name => watchTexts((who, kind, text, more) => who.name === name && read.push(`${kind} ${JSON.stringify(text)}${more ? JSON.stringify(more) : ""}`));
const heard = what => read.filter(line => line.includes(what)).length;
/** Eine Welt, in der noch nichts geschah – auch der Siegelkreis einer früheren Probe ist vergessen (er gälte hier auf der Platte sonst gleich als gefunden). */
const untouched = () => {
  resetWorld();
  seal.data.center = null;
};

probe("Erste Schritte", async ({ ok, equal, player, dimension, at, wait }) => {
  untouched();
  const { me, act } = await player({ name: "Neu" });
  listen("Neu");
  pretendDevice(me, "KeyboardAndMouse");
  const bag = me.getComponent("minecraft:inventory").container;
  resetPlayer(me);
  resetQuests(me);
  chains.resetChains(me);
  clearTree(me);
  setXp(me, 0);
  world.setAbsoluteTime(24000 * 40 + 6000);

  // --- Begrüßung: mit der Tastatur nennt sie gleich die Zahl
  own.of(me).flags = [];
  read.length = 0;
  welcome(me);
  ok(heard("kaw.story.welcome.key") === 1 && read.some(line => line.includes('"9"')), `Begrüßung nennt die Taste: ${read}`);
  restart(me);
  const quiet = async (ticks = 60) => {
    for (let i = 0; i < ticks; i += 10) {
      silence(me);
      hurry(me);
      await wait(10);
    }
  };
  /** Was zu lesen ist, kommt nacheinander: Erst muss das Kärtchen eines Fortschritts weg sein. */
  const until = async (what, ticks = 900) => {
    for (let i = 0; i < ticks && !heard(what); i += 20) await quiet(20);
    return heard(what);
  };
  equal([nextStep(me), await until("kaw.step.night.how"), heard('kaw.step.night"')], ["night", 1, 1], "der erste Schritt: die Nacht");

  // --- im Hauptmenü und in der Chronik
  const windows = [];
  watchWindows((who, window) => who.id === me.id && windows.push(JSON.stringify(window)));
  answers(me, []);
  await openHub(me);
  await openChronicle(me);
  await openSteps(me, openChronicle);
  watchWindows(undefined);
  ok(windows[0]?.includes("kaw.step.next") && windows[0].includes("kaw.step.night"), "das Hauptmenü nennt den nächsten Schritt");
  ok(windows[1]?.includes("kaw.step.night.how") && windows[1].includes("kaw.step.title"), "die Chronik sagt, wie es geht, und führt zu den ersten Schritten");
  equal(["night", "village", "quest", "reward", "town", "recruit", "talent", "friend", "captain"].filter(id => !windows[2]?.includes(`"kaw.step.${id}"`)), [], "dort stehen alle neun");

  // --- der Stern zeigt zum nächsten Dorf
  let place;
  for (let i = 0; i < 60 && !place; i++) {
    place = target(me);
    await wait(10);
  }
  if (ok(JSON.stringify(place?.name)?.includes("kaw.step.place"), `Wegweiser zum Dorf: ${JSON.stringify(place)}`)) console.warn(`[KAW] Erstes Dorf: ${Math.round(Math.hypot(place.place.x, place.place.z))} Blöcke, ${place.place.kind}; ${JSON.stringify(pointer(me))}`);

  // --- der erste Abend, einmal
  world.setAbsoluteTime(24000 * 40 + 11100);
  await until("kaw.step.dusk");
  world.setAbsoluteTime(24000 * 40 + 12000);
  await quiet(120);
  equal(heard("kaw.step.dusk"), 1, "der Hinweis am Abend kommt einmal");
  world.setAbsoluteTime(24000 * 41 + 200);
  equal([await until("kaw.step.village.how"), nextStep(me), heard("kaw.step.night.done")], [1, "village", 1], "nach der Nacht: das Dorf");

  // --- im Dorf: der Herold, ein Auftrag, der Lohn
  const herald = dimension.spawnEntity("kingdomsatwar:guild_herald", { x: at.x + 8.5, y: at.y, z: at.z + 8.5 });
  emit("place_entered", { player: me, id: "village_timber", first: true, place: { kind: "village_timber", entry: {}, data: {}, x: at.x, y: at.y, z: at.z } });
  equal([await until("kaw.step.quest.how"), nextStep(me), heard("kaw.step.village.done")], [1, "quest", 1], "Dorf gefunden");
  ok(JSON.stringify(target(me)?.name)?.includes("guild_herald"), `der Stern zeigt zum Herold: ${JSON.stringify(target(me))}`);
  refresh(me);
  accept(me, log(me).offers[0]);
  equal([await until("kaw.step.reward.how"), nextStep(me)], [1, "reward"], "Auftrag angenommen");
  const [quest] = log(me).active, { item, target: prey } = template(quest);
  if (prey) quest.progress = quest.amount;
  else if (item) for (let n = quest.amount; n > 0; n -= 16) bag.addItem(new ItemStack(item, Math.min(16, n)));
  else Object.assign(quest, { id: "iron", amount: 1 }) && bag.addItem(new ItemStack(template(quest).item, 1));
  ok(turnIn(me, quest), `abgegeben: ${JSON.stringify(quest)}`);
  equal([await until("kaw.step.reward.done"), log(me).done], [1, 1], "der erste Lohn");

  // --- ein freier Talentpunkt geht vor
  setXp(me, total(1));
  equal([levelFor(total(1)), await until("kaw.step.talent.how"), nextStep(me)], [1, 1, "talent"], "ein Talentpunkt ist frei");
  const picked = learn(me, suggest(hero(me))[0], 1);
  equal([picked?.spent, await until("kaw.step.talent.done"), nextStep(me), heard("kaw.step.town.how") > 0], [1, 1, "town", true], "gelernt, weiter mit der Siedlung");

  // --- ein Wolf in der Nähe: Wie man ihn zähmt, steht einmal da
  const wolf = dimension.spawnEntity("minecraft:wolf", { x: at.x + 4.5, y: at.y, z: at.z + 0.5 });
  equal(await until("kaw.step.animal"), 1, "ein Tier, das man zähmen kann");
  emit("tamed", { player: me, entity: wolf, id: wolf.typeId });
  equal(await until("kaw.step.friend.done"), 1, "der erste Gefährte");
  wolf.remove();

  // --- der Hauptmann, die Siedlung, der erste Getreue
  const captain = dimension.spawnEntity("kingdomsatwar:bandit_captain", { x: at.x - 6.5, y: at.y, z: at.z + 0.5 });
  await wait(5);
  emit("enemy_killed", { player: me, entity: captain, id: captain.typeId });
  captain.remove();
  herald.remove();
  equal([await until("kaw.step.captain.done"), nextStep(me)], [1, "town"], "der Hauptmann ist gefallen");
  equal(target(me), undefined, "für die Siedlung braucht es keinen Ort");
  emit("town_founded", { player: me });
  equal([await until("kaw.step.recruit.how"), nextStep(me)], [1, "recruit"], "die Siedlung steht");
  emit("recruited", { player: me, id: "kingdomsatwar:citizen" });
  await quiet(60);
  equal([current(me).id, nextStep(me)], ["chronicle", undefined], "das erste Kapitel ist geschafft");
  watchTexts(undefined);
  pretendDevice(me);
}, { seconds: 400 });

probe("Erste Schritte: alte Bekannte und Rückwege", async ({ ok, equal, player, dimension, at, wait }) => {
  untouched();
  const { me, act } = await player({ name: "Alt" });
  listen("Alt");
  const quiet = async (ticks = 60) => {
    for (let i = 0; i < ticks; i += 10) {
      silence(me);
      hurry(me);
      await wait(10);
    }
  };
  // --- wer schon länger spielt als es die Schritte gibt: nachgetragen wird still, genannt nur der nächste
  resetPlayer(me);
  resetQuests(me);
  chains.resetChains(me);
  restart(me);
  own.of(me).since = undefined;
  own.of(me).places = [["village_clay", 10, 10, "overworld"]];
  log(me).done = 3;
  read.length = 0;
  for (let i = 0; i < 900 && !heard("kaw.step.next"); i += 20) await quiet(20);
  equal([nextStep(me), heard(".done"), heard("kaw.step.next")], ["town", 0, 1], `still nachgetragen: ${read}`);
  // … und im zweiten Kapitel steht der Hauptmann neben dem Ziel der Geschichte
  const { flags } = own.of(me);
  own.of(me).flags = [...flags, "town_founded", "recruited"];
  equal([current(me).id, nextStep(me), nextLine(me)?.translate], ["chronicle", "captain", "kaw.step.aside"], "Kapitel II: der Hauptmann nebenbei");
  own.of(me).flags = flags;

  // --- er stirbt weit weg von zu Hause: Der Stern führt zu seinen Sachen und danach zum alten Ziel
  aim(me, { name: "Ziel", x: 500, y: 100, z: 500, dimension: "overworld" });
  me.setSpawnPoint({ dimension, x: at.x + 14, y: at.y, z: at.z + 14 });
  me.teleport({ x: at.x - 13.5, y: at.y, z: at.z - 13.5 });
  await wait(10);
  read.length = 0;
  me.kill();
  await wait(20);
  await act("respawn");
  for (let i = 0; i < 30 && !heard("fallen"); i++) await wait(10);
  equal(heard("kaw.story.guide.fallen.near") + heard("kaw.story.guide.fallen.far"), 1, `Wo die Sachen liegen: ${read}`);
  ok(JSON.stringify(target(me)?.name)?.includes("guide.fallen"), `der Stern: ${JSON.stringify(target(me))}`);
  me.teleport({ x: at.x - 13.5, y: at.y, z: at.z - 13.5 });
  await wait(60);
  equal(own.of(me).guide?.name, "Ziel", "danach gilt wieder das alte Ziel");
  aim(me, null);

  // --- ein Freund kommt vorbei: einmal der Hinweis auf die Gruppe
  read.length = 0;
  const { me: friend } = await player({ name: "Freund", at: { x: at.x + 2.5, y: at.y, z: at.z + 2.5 } });
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  for (let i = 0; i < 900 && !heard("kaw.step.group"); i += 20) await quiet(20);
  await quiet(260);
  equal([heard("kaw.step.group"), read.some(line => line.includes("Freund"))], [1, true], `Hinweis auf die Gruppe: ${read}`);
  friend.teleport({ x: at.x + 15, y: at.y, z: at.z + 15 });

  // --- ein neues Reich: der große Titel, und im Chat drei Zeilen wie in Java (wer es ist, was es kann, wohin mit Gesandten)
  read.length = 0;
  announceRealm(me, realmAt(3000, 3000));
  equal([read.filter(line => line.startsWith("title")).length, ["discover.hint", "discover.traits", "discover.envoy"].map(key => read.filter(line => line.startsWith("chat") && line.includes(key)).length), read.length], [1, [1, 1, 1], 4],
    `neues Reich: ${read}`);

  // --- wie weit ist es zum ersten Dorf? (acht Orte, an denen man erwachen könnte)
  const far = [];
  for (const [x, z] of [[0, 0], [300, -200], [-400, 350], [900, 700], [-1100, 200], [600, -1300], [-800, -900], [1500, -100]]) {
    const place = await nearestVillage(dimension, { x, y: 64, z });
    far.push(place ? Math.round(place.distance({ x, z })) : -1);
  }
  far.sort((a, b) => a - b);
  console.warn(`[KAW] Wege zum ersten Dorf: ${far.join(", ")}`);
  ok(far.every(d => d >= 0 && d < 2500), `Dörfer sind erreichbar: ${far}`);
  watchTexts(undefined);
  equal(ask("companions", { player: me }, 0) >= 0, true, "Gefährten gezählt");
}, { seconds: 300 });
