// Questreihen (wie `QuestChains` in Java): lange Aufträge in Kapiteln – die verschwundene Karawane, die Unruhe der Toten, der Ruf der Meister.
// Jeder verfolgt eine Reihe zugleich. Ein Kapitel erfüllt sich draußen (eine Spur, eine Bande, eine Jagd, ein Gegner) oder am Herold.
import { Difficulty, ItemStack, system, world } from "@minecraft/server";
import { answer, emit, on } from "../core/bus.js";
import { price } from "../core/coins.js";
import { everyone } from "../core/everyone.js";
import { playerBook } from "../core/store.js";
import { actionbar, t, tell } from "../core/text.js";
import { every, guard, report } from "../core/time.js";
import { dist, flat, pick, randInt } from "../core/vec.js";
import { STORY } from "../data/story.js";
import { eagerly } from "../world/climate.js";
import { PEOPLED, placeAt, placeById } from "../world/places.js";
import { nearest } from "../world/plan.js";
import { CHIEF, SPOTS, build, nameTagOf } from "../war/bounty/hideout.js";
import { buildWagon, wet } from "./ambush.js";
import { bearing, roundish } from "./chapters.js";
import { creatureName, thingName } from "./names.js";
import { have, hand_over, heroLevel, hunters, LEVELS, matches, reward } from "./quests.js";
import { own } from "./state.js";

export const CHAINS = STORY.quests?.chains ?? [];
const OVERWORLD = "minecraft:overworld";
const TRAIL = [300, 500], GANG = [150, 300];
const FOUND = 10, APPROACH = 80, SLAY_REACH = 48;
const FIRST = ["Ulf", "Jorg", "Hagen", "Bertram", "Konrad", "Lutz", "Wido", "Arno", "Gero", "Kunz", "Heinz", "Ebbo", "Rutger", "Volker", "Gunther", "Ortwin", "Diether", "Wolfram", "Siegbert", "Hartmut"];
const EPITHETS = 14;

// target: { x, z, y?, built } im Kapitel „Spur“ und „Bande“, bei „Gegner“ sein Bauwerk { x, z, id } (null, solange noch gesucht wird); gang: { first, epithet, captain (Wesen) }
const book = playerBook("kaw:chains", () => ({ v: 1, active: "", chapter: 0, progress: 0, target: null, gang: null, done: [] }));
export const log = player => book.of(player);
const save = player => book.touch(player);
/** Sofort, wo es Lohn gibt oder etwas abgegeben wird (core/store.js): Nach einem Absturz ist beides geschehen oder keins. */
const saveNow = player => book.now(player);

export const chainOf = player => CHAINS.find(chain => chain.id === log(player).active);
export const stepOf = player => chainOf(player)?.steps[log(player).chapter];
export const atHerald = step => step.kind === "bring" || step.kind === "report";

/** locked, open, active, busy (er verfolgt eine andere) oder done. */
export function stateOf(player, chain) {
  const mine = log(player);
  if (mine.done.includes(chain.id)) return "done";
  if (mine.active === chain.id) return "active";
  if (heroLevel(player) < LEVELS[chain.tier]) return "locked";
  return mine.active ? "busy" : "open";
}

const key = (chain, step, part) => `quest.kingdomsatwar.chain.${chain.id}${step ? `.${step.id}` : ""}.${part}`;
export const chainName = chain => t(key(chain, undefined, "title"));
export const stepName = (chain, step) => t(key(chain, step, "title"));
export const stepText = (player, chain, step) => t(key(chain, step, "text"), foe(player, step));

/** Der Gegner des Kapitels: der Hauptmann der Bande oder die Art des Gegners. */
export function foe(player, step) {
  const { gang } = log(player);
  if (step.kind === "gang" && gang) return t("kaw.quest.captain", gang.first, t(`bounty.kingdomsatwar.epithet.${gang.epithet}`));
  return step.foe ? creatureName(step.foe) : "";
}
/** Was ein Kapitel verlangt, in einer Zeile. */
export function goalOf(player, chain, step) {
  switch (step.kind) {
    case "gang": return t("quest.kingdomsatwar.chain.goal.gang", foe(player, step));
    case "bring": return t("quest.kingdomsatwar.chain.goal.bring", step.amount, thingName(step.item));
    case "hunt": return t("quest.kingdomsatwar.chain.goal.hunt", step.amount, t(`quest.kingdomsatwar.target.${step.target}`));
    case "report": return t("quest.kingdomsatwar.chain.goal.report");
    default: return t(key(chain, step, "goal"));
  }
}
/** „etwa 340 Blöcke im Norden“ – oder nichts, wenn niemand weiß, wo. */
export function whereOf(player) {
  const { target } = log(player);
  if (!target || player.dimension.id !== OVERWORLD) return undefined;
  const found = bearing(player.location, target, 16);
  return found.here ? t("chronicle.kingdomsatwar.where.here") : t("chronicle.kingdomsatwar.where.exact", roundish(found.distance), t(`direction.kingdomsatwar.${found.direction}`));
}
export const progressOf = (player, step) => (step.kind === "bring" ? Math.min(step.amount, have(player, step)) : log(player).progress);

// ------------------------------------------------------------------------------------------------------------------ Am Herold
export function start(player, chain) {
  if (stateOf(player, chain) !== "open") return false;
  Object.assign(log(player), { active: chain.id, chapter: 0, progress: 0, target: null, gang: null });
  player.playSound("item.book.page_turn", { pitch: 0.9 });
  begin(player, chain, player.location);
  return true;
}

export function turnIn(player) {
  const chain = chainOf(player), step = stepOf(player);
  if (!step || !atHerald(step)) return false;
  if (step.kind === "bring") {
    if (have(player, step) < step.amount) return false;
    hand_over(player, step, step.amount);
  }
  complete(player, chain, step);
  return true;
}

/** Die Reihe aufgeben: ohne Strafe, man kann sie neu beginnen. */
export function abandon(player) {
  if (!chainOf(player)) return false;
  Object.assign(log(player), { active: "", chapter: 0, progress: 0, target: null, gang: null });
  save(player);
  return true;
}

// ------------------------------------------------------------------------------------------------------------------ Die Kapitel
/** Ein Platz an Land, `min` bis `max` Blöcke von hier (auf einer Insel mitten im Meer irgendwo: Dann findet sich das Trockene erst dort, siehe `check`). */
function around(from, [min, max]) {
  const dimension = world.getDimension(OVERWORLD);
  let place;
  for (let i = 0; i < 12; i++) {
    const angle = Math.random() * Math.PI * 2, far = randInt(min, max);
    place = { x: Math.floor(from.x + Math.cos(angle) * far), z: Math.floor(from.z + Math.sin(angle) * far), built: false };
    if (!wet(dimension, place)) break;
  }
  return place;
}

/** Ein Kapitel beginnt: das Ziel bestimmen – von `from` aus, dem Herold oder dem Ziel des vorigen Kapitels – und erzählen. */
function begin(player, chain, from) {
  const mine = log(player), step = chain.steps[mine.chapter];
  if (step.kind === "site") mine.target = around(from, TRAIL);
  else if (step.kind === "gang") {
    mine.target = around(from, GANG);
    mine.gang = { first: pick(FIRST), epithet: randInt(0, EPITHETS - 1) };
  }
  saveNow(player);
  // Das Bauwerk des Gegners zu suchen dauert einen Augenblick; erzählt wird, wenn der Herold weiß, wohin
  if (step.kind === "slay") return void seek(player, chain, step, from).finally(() => player.isValid && stepOf(player) === step && narrate(player, chain, step));
  narrate(player, chain, step);
}

/** Spieler -> ab welchem Tick wieder gesucht wird */
const searches = new Map();
const SEARCH_AGAIN = 1200;
/** Sucht das nächste Bauwerk, in dem der Gegner noch haust: Wo er schon einmal fiel, ist niemand mehr. Wahr, wenn es gefunden ist. */
async function seek(player, chain, step, from) {
  if (searches.get(player.id) > system.currentTick) return false;
  searches.set(player.id, system.currentTick + SEARCH_AGAIN);
  const place = await eagerly(nearest(step.lair, world.getDimension(OVERWORLD), { x: from.x, y: 64, z: from.z }, { skip: other => other.data.slain })).catch(error => report("Questreihen", error));
  if (!place || !player.isValid || chainOf(player) !== chain || stepOf(player) !== step) return false;
  searches.delete(player.id);
  log(player).target = { x: Math.floor(place.x), z: Math.floor(place.z), id: place.id };
  save(player);
  return true;
}
/** Im Kapitel „Gegner“: Ist sein Bauwerk noch nicht gefunden oder haust dort keiner mehr, geht die Suche weiter – auch nach einem Neustart mittendrin. */
async function hound(player, chain, step) {
  const { target } = log(player), place = target?.id && placeById(target.id);
  if (place && !place.data.slain) {
    const { x, y, z } = place;
    // Beim Bauen rückt ein Bauwerk manchmal noch ein Stück: Der Wegweiser geht mit
    if (Math.floor(x) !== target.x || Math.floor(z) !== target.z) {
      Object.assign(target, { x: Math.floor(x), z: Math.floor(z) });
      save(player);
    }
    // Er steht davor, und niemand ist da (der Gegner fiel schon, bevor es jemand aufschrieb): Dann eben woanders
    const alone = place.entry.s === PEOPLED && flat(player.location, place) < 24 && player.dimension.isChunkLoaded({ x, y, z }) && world.getDifficulty() !== Difficulty.Peaceful
      && !player.dimension.getEntities({ type: step.foe, location: { x, y, z }, maxDistance: 72 }).length;
    if (!alone) return void patience.delete(player.id);
    if (waited(player) < 10) return;
    patience.delete(player.id);
    empty(place);
  }
  const { location } = player;
  if (!(await seek(player, chain, step, target ?? location))) return;
  const where = whereOf(player);
  if (place) tell(player, "§7", t("kaw.quest.lair.empty"));
  tell(player, "§e", t("quest.kingdomsatwar.chain.goal_line", goalOf(player, chain, step)), ...(where ? [" ", t("quest.kingdomsatwar.chain.where", where)] : []));
}
function empty(place) {
  place.data.slain = true;
  place.save();
}

/** Erzählt ein Kapitel im Chat: Reihe und Kapitel, die Geschichte, das Ziel (und wohin). */
export function narrate(player, chain, step) {
  tell(player, "§6§l", t("quest.kingdomsatwar.chain.chapter_header", chainName(chain), log(player).chapter + 1, stepName(chain, step)));
  tell(player, "§7", stepText(player, chain, step));
  const where = whereOf(player);
  tell(player, "§e", t("quest.kingdomsatwar.chain.goal_line", goalOf(player, chain, step)), ...(where ? [" ", t("quest.kingdomsatwar.chain.where", where)] : []));
  if (where && !own.of(player).guide) tell(player, "§7", t("kaw.quest.star"));
}
/** Dorthin zeigt der Wegweiser von selbst, solange ein Kapitel draußen spielt (guide.js). */
answer("quest_target", ({ player }) => {
  const step = stepOf(player), { target } = log(player);
  return step && target ? { name: stepName(chainOf(player), step), x: target.x, y: target.y, z: target.z } : undefined;
});

/** Das Kapitel ist erfüllt: sein Lohn, dann das nächste – oder, war es das letzte, der Lohn der Reihe. */
function complete(player, chain, step) {
  const mine = log(player);
  reward(player, step);
  tell(player, "§a", t("quest.kingdomsatwar.chain.chapter_done", stepName(chain, step)));
  tell(player, "§7§o", t(key(chain, step, "done")));
  if (mine.chapter >= chain.steps.length - 1) return finish(player, chain);
  player.playSound("note.bell", { volume: 0.8, pitch: 1.2 });
  const from = mine.target ?? player.location;
  Object.assign(mine, { chapter: mine.chapter + 1, progress: 0, target: null, gang: null });
  return begin(player, chain, from);
}

function finish(player, chain) {
  const mine = log(player);
  const bonus = chain.bonus && STORY.jewels?.length ? pick(STORY.jewels) : undefined;
  reward(player, { ...chain, bonus });
  Object.assign(mine, { active: "", chapter: 0, progress: 0, target: null, gang: null, done: [...mine.done, chain.id] });
  saveNow(player);
  player.playSound("random.levelup", { volume: 0.8, pitch: 0.8 });
  tell(player, "§6§l", t("quest.kingdomsatwar.chain.finished", chainName(chain), price(chain.coins), chain.xp, chain.reputation));
  if (bonus) tell(player, "§d", t("quest.kingdomsatwar.chain.bonus", t(`item.${bonus}`)));
  emit("feat", { player, id: "kingdoms/quest_chain" });
  if (CHAINS.every(other => mine.done.includes(other.id))) emit("feat", { player, id: "kingdoms/quest_chains" });
}

// ------------------------------------------------------------------------------------------------------------------ Draußen
/** Der Hauptmann der Bande an ihrem Feuer. */
function chief(dimension, center, gang) {
  const captain = dimension.spawnEntity("kingdomsatwar:bandit_captain", { x: center.x + CHIEF[0], y: center.y, z: center.z + CHIEF[1] });
  captain.nameTag = nameTagOf(gang ?? { first: FIRST[0], epithet: 0 });
  captain.addTag("kaw_quest_gang");
  return captain;
}
/** Das Lager: dasselbe Versteck wie das jeder gesuchten Bande (war/bounty/hideout.js) – Feuer, zwei Zelte, die Kiste mit ihrer Beute –, darin der Hauptmann und `men` seiner
 *  Leute. Gibt { center, captain } zurück; nichts, wenn dort kein Platz ist. */
const CREW = ["bandit_archer", "bandit", "bandit", "bandit_archer"];
export function buildCamp(dimension, x, z, gang, men = CREW.length) {
  const center = build(dimension, { x, z }, randInt(0, 1e6));
  if (!center) return undefined;
  const captain = chief(dimension, center, gang);
  CREW.slice(0, men).forEach((kind, i) => dimension.spawnEntity(`kingdomsatwar:${kind}`, { x: center.x + SPOTS[i][0] + 0.5, y: center.y, z: center.z + SPOTS[i][1] + 0.5 }).addTag("kaw_quest_gang"));
  return { center, captain };
}
function lead(player, captain) {
  log(player).gang.captain = captain.id;
  captain.setDynamicProperty("kaw:gang_of", player.id);
}
/** Spieler -> so oft (Sekunden) ließ sich der Ort nicht bauen, oder so lange fehlt dem Lager schon der Hauptmann */
const patience = new Map();
const waited = player => {
  const n = (patience.get(player.id) ?? 0) + 1;
  patience.set(player.id, n);
  return n;
};
/**
 * Wie viele Leute der Hauptmann um sich hat. Diese Reihe steht jedem vom ersten Tag an offen, und alle vier auf einmal sind für einen allein zu viel: Ein simulierter
 * Spieler mit Eisenrüstung und Schild, der nur draufschlägt, fällt gegen sie in wenigen Sekunden; gegen den Hauptmann und seinen Schützen hält er elf bis achtzehn
 * durch (und hat ihn dann fast), gegen den Hauptmann allein gewinnt er drei von vier Kämpfen. Wer einzeln und unerfahren kommt, trifft darum nur auf den Schützen;
 * mit der Heldenstufe und mit jedem Gefährten neben ihm werden es mehr.
 */
const SEASONED = 8;
export const crew = player => Math.min(CREW.length, Math.floor(heroLevel(player) / SEASONED) + hunters(player, player).length);
/** Baut den Ort des Kapitels am Ziel. Geht das nicht, lädt das Land noch – oder dort ist nur Wasser: Dann liegt er eben auf dem Trockenen zwischen dort und dem Spieler. */
function raise(player, step, { x, z }) {
  const { dimension, location: here } = player, n = waited(player);
  for (const share of n % 5 ? [0] : [0, 0.3, 0.6, 0.9]) {
    const to = [x + (here.x - x) * share, z + (here.z - z) * share];
    const made = step.kind === "site" ? buildWagon(dimension, ...to) : buildCamp(dimension, ...to, log(player).gang, crew(player));
    if (made) return made;
  }
  return undefined;
}

/** Kommt er näher, entsteht der Ort; steht er davor, ist die Spur gefunden. */
export function check(player) {
  const chain = chainOf(player), step = stepOf(player), mine = log(player);
  if (!step || player.dimension.id !== OVERWORLD) return;
  if (step.kind === "slay") return void hound(player, chain, step);
  if (!mine.target || (step.kind !== "site" && step.kind !== "gang")) return;
  const { target } = mine;
  const far = flat(player.location, target);
  if (!target.built) {
    if (far > APPROACH) return;
    const made = raise(player, step, target), center = made?.center ?? made;
    if (!center) {
      // Er ist da, und ringsum ist nichts als Wasser: Dann war es eine falsche Fährte, die richtige führt woandershin
      if (far > 24 || patience.get(player.id) < 10) return;
      patience.delete(player.id);
      mine.target = around(player.location, step.kind === "site" ? TRAIL : GANG);
      save(player);
      return void narrate(player, chain, step);
    }
    patience.delete(player.id);
    mine.target = { x: center.x, y: center.y, z: center.z, built: true };
    if (made.captain) lead(player, made.captain);
    save(player);
  } else if (step.kind === "site") {
    if (far <= FOUND) complete(player, chain, step);
  } else if (far > 40 || !player.dimension.isChunkLoaded(target) || mine.gang?.captain && world.getEntity(mine.gang.captain)?.isValid) patience.delete(player.id);
  // Der Hauptmann ist fort, und niemand hat es gezählt (ein Freund erschlug ihn, während der Spieler nicht da war; Befehl; friedlich): Ein anderer führt die Bande
  else if (waited(player) >= 4 && world.getDifficulty() !== Difficulty.Peaceful) {
    patience.delete(player.id);
    lead(player, chief(player.dimension, target, mine.gang));
    save(player);
  }
}
world.afterEvents.playerLeave.subscribe(({ playerId }) => (patience.delete(playerId), searches.delete(playerId)));

/** Der Hauptmann fällt – durch wen auch immer: Bei ihm liegt das Diebesgut, und das Kapitel ist geschafft. */
function captainFell(captain) {
  const id = captain.getDynamicProperty("kaw:gang_of");
  const player = everyone().find(other => other.id === id);
  const step = player && stepOf(player);
  if (step?.kind !== "gang" || log(player).gang?.captain !== captain.id) return;
  const chain = chainOf(player);
  const next = chain.steps[log(player).chapter + 1];
  if (next?.kind === "bring") captain.dimension.spawnItem(new ItemStack(next.item, next.amount), captain.location);
  complete(player, chain, step);
}

function huntFor(player, victim) {
  const chain = chainOf(player), step = stepOf(player), mine = log(player);
  if (step?.kind !== "hunt" || !matches(step.target, victim)) return;
  mine.progress++;
  save(player);
  if (mine.progress >= step.amount) complete(player, chain, step);
  else actionbar(player, "§e", t("quest.kingdomsatwar.progress", stepName(chain, step), mine.progress, step.amount));
}

on("enemy_killed", ({ player, entity, boss }) => (boss ? [player] : hunters(player, entity)).forEach(hunter => huntFor(hunter, entity)));
/** Gegner -> sein Bauwerk */
const LAIRS = new Map(CHAINS.flatMap(chain => chain.steps).filter(step => step.kind === "slay").map(step => [step.foe, step.lair]));
/** Der Gegner eines Kapitels ist gefallen: Wer ihn sucht und in der Nähe war, hat es geschafft – und in sein Bauwerk schickt der Herold niemanden mehr. */
function slain(id, dimension, at) {
  if (!LAIRS.has(id)) return;
  const place = placeAt(dimension, at, 24);
  if (place?.kind === LAIRS.get(id)) empty(place);
  for (const player of everyone()) {
    const step = player.isValid && stepOf(player);
    if (step?.kind === "slay" && step.foe === id && player.dimension.id === dimension.id && dist(player.location, at) <= SLAY_REACH) complete(player, chainOf(player), step);
  }
}
world.afterEvents.entityDie.subscribe(guard("Questreihen", ({ deadEntity: victim }) => {
  if (!victim.isValid || victim.typeId === "minecraft:player") return;
  if (victim.typeId === "kingdomsatwar:bandit_captain") captainFell(victim);
  slain(victim.typeId, victim.dimension, victim.location);
}));
// Bosse sterben nicht wie andere Wesen, sie spielen ihren Tod aus und verschwinden: Ihren Fall meldet das Grundgerüst der Bosse
on("boss_defeated", ({ id, dimension, at }) => dimension && at && slain(id, dimension, at));
every(20, () => everyone().forEach(guard("Questreihen", player => check(player))), "Questreihen");

/** Nur für Proben. */
export function resetChains(player) {
  Object.assign(log(player), { active: "", chapter: 0, progress: 0, target: null, gang: null, done: [] });
  save(player);
}
