// Die ersten Schritte: Zwischen dem Erwachen und der eigenen Siedlung (Kapitel I) liegen gut zwei Stunden. Damit dort niemand ratlos steht, führen kleine Ziele
// hin: die erste Nacht, das nächste Dorf, ein Auftrag, der erste Lohn – und nebenbei ein Talent, ein Gefährte, ein Räuberhauptmann. Verlangt wird keines, und jedes
// gilt, sobald es getan ist, gleich wann. Das nächste steht im Hauptmenü, alle zusammen in der Chronik; der Wegweiser zeigt zum Dorf und dort zum Gildenherold.
import { system, world } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { list, STATE, windowOpen } from "../core/menu.js";
import { ownerId } from "../core/owner.js";
import { entityName, free, join, t, tell } from "../core/text.js";
import { every } from "../core/time.js";
import * as chains from "./chains.js";
import * as icons from "./icons.js";
import { thingName } from "./names.js";
import { showing, waiting as queued } from "./narrator.js";
import { locate } from "./places.js";
import * as quests from "./quests.js";
import { current, has, own, reach, tellOnce } from "./state.js";

const OVERWORLD = "minecraft:overworld", HERALD = "kingdomsatwar:guild_herald", CAPTAIN = /^kingdomsatwar:(bandit|pirate)_captain$/;
const VILLAGE = /^village_(?!vampire)/;
const day = () => Math.floor(world.getAbsoluteTime() / 24000);

// ------------------------------------------------------------------------------------------------------------------ Was zu tun ist
/** Der Weg zur Siedlung, der Reihe nach: Name -> ist es getan? Wer weiter vorn schon etwas geschafft hat, wird nach dem Früheren nicht mehr gefragt. */
const WAY = {
  // (`since`: der Tag, an dem er ankam; fehlt er, spielt er schon länger als es die Schritte gibt)
  night: player => day() > (own.of(player).since ?? -1),
  village: player => own.of(player).places.some(([kind]) => VILLAGE.test(kind)),
  quest: player => quests.log(player).active.length > 0 || !!chains.log(player).active || paid(player),
  reward: player => paid(player),
  town: player => has(player, "town_founded"),
  recruit: player => has(player, "recruited"),
};
/** Was nebenbei geschieht: Ein freier Talentpunkt geht vor, sobald es ihn gibt; an den Gefährten erinnert ein Tier in der Nähe; und der Hauptmann ist etwas für den, der
 *  gut gerüstet ist oder schon eigene Leute hat (gemessen: chains.js, `crew`) – ihn nennt das Spiel erst im zweiten Kapitel von selbst. */
const ASIDE = {
  talent: player => ask("talents", { player })?.spent > 0,
  friend: player => ask("companions", { player }, 0) > 0,
  captain: player => chains.log(player).done.includes("caravan") || chains.log(player).active === "caravan" && chains.log(player).chapter > 1,
};
const paid = player => quests.log(player).done > 0 || chains.log(player).done.length > 0;
const ORDER = Object.keys(WAY), ALL = { ...WAY, ...ASIDE };
/** Solange einer von diesen aussteht, führt der Stern ins Dorf. */
const AT_VILLAGE = new Set(["night", "village", "quest", "reward"]);
/** Ein Vampir fürchtet den Tag statt der Nacht, kein Dorf gibt ihm Arbeit, und er kennt keine Heldenstufen: Danach fragt ihn niemand. */
const NOT_FOR_VAMPIRES = new Set([...AT_VILLAGE, "talent", "captain"]);
const fitting = (player, ids) => (ask("vampire", { player }) ? ids.filter(id => !NOT_FOR_VAMPIRES.has(id)) : ids);

const flag = id => `step_${id}`;
const did = (player, id) => has(player, flag(id));
const chapter = player => current(player).id, first = player => chapter(player) === "kingdom";
/** So lange begleiten ihn die Schritte: bis er den Siegelkreis gefunden hat. */
const young = player => ["kingdom", "chronicle"].includes(chapter(player));
/** Der nächste Schritt auf dem Weg – oder nichts, wenn die Siedlung steht. */
function ahead(player) {
  const way = fitting(player, ORDER), last = way.reduce((found, id, i) => (did(player, id) ? i : found), -1);
  return way.find((id, i) => i > last && !did(player, id));
}
/** Was als Nächstes dran ist (Name). Im zweiten Kapitel gibt die Geschichte das Ziel vor; der Hauptmann steht dann daneben. */
export function nextStep(player) {
  if (!first(player)) return young(player) ? fitting(player, ["captain"]).find(id => !did(player, id)) : undefined;
  return !did(player, "talent") && ask("talents", { player })?.free > 0 ? "talent" : ahead(player);
}

/** Ist jemand da, der schon eine Siedlung hat? Wer bei ihm mitregiert, ist so weit wie einer mit einer eigenen (track.js) – sein Freund erfährt es sonst nirgends. */
function host(player) {
  for (const lord of everyone()) {
    const town = lord.isValid && lord.id !== player.id ? ask("town", { player: lord }) : undefined;
    if (town?.lord) return { town, lord };
  }
  return undefined;
}
/** Nennt der nächste Schritt schon einen Freund, bei dem er mitregieren kann? */
export const invited = player => nextStep(player) === "town" && !!host(player);
const name = id => t(`kaw.step.${id}`);
function how(player, id) {
  const text = t(`kaw.step.${id}.how`), found = id === "town" ? host(player) : undefined;
  return found ? join(text, " ", t("kaw.step.town.friend", found.town.name, found.lord.name)) : text;
}
const call = (player, id) => t(first(player) ? "kaw.step.next" : "kaw.step.aside", name(id));
/** „Als Nächstes: Finde ein Dorf“ – oder nichts. */
export function nextLine(player) {
  const next = nextStep(player);
  return next && call(player, next);
}
export const nextHow = player => {
  const next = nextStep(player);
  return next && how(player, next);
};

/** Sucht er noch sein erstes Dorf? Dann sagt ihm das Hauptmenü auch, wo mehr dazu steht. */
export const newcomer = player => first(player) && !did(player, "village");

/** Alle Schritte auf einen Blick, geschafft oder nicht; wer einen antippt, liest, wie es geht. */
const listed = player => fitting(player, Object.keys(ALL));
export function openSteps(player, from) {
  const next = nextStep(player);
  return list(player, {
    title: t("kaw.step.title"), body: t("kaw.step.body"),
    entries: [
      ...listed(player).map(id => ({ text: name(id), info: did(player, id) ? t("kaw.step.over") : id === next ? t("kaw.step.now") : undefined, icon: did(player, id) ? STATE.done : PICTURES[id], run: p => openStep(p, id, from) })),
      { text: t("kaw.story.back"), run: from },
    ],
  });
}
const PICTURES = {
  night: "textures/items/bed_red", village: "textures/kaw/item/map_village", quest: "textures/kaw/item/wanted_poster", reward: "textures/kaw/item/silver_coin", town: "textures/kaw/item/town_banner",
  recruit: "textures/kaw/item/gold_coin", talent: "textures/kaw/gui/hero/emblem", friend: "textures/items/bone", captain: "textures/kaw/item/captain_ring",
};
const openStep = (player, id, from) => list(player, { title: name(id), picture: PICTURES[id], body: how(player, id), entries: [{ text: t("kaw.story.back"), run: p => openSteps(p, from) }] });
/** Der Knopf dorthin (Chronik), solange noch etwas offen ist: „3 von 9“. */
export function stepsEntry(player, from) {
  const ids = listed(player), over = ids.filter(id => did(player, id)).length;
  return young(player) && over < ids.length ? { text: t("kaw.step.title"), info: t("kaw.progress.of", over, ids.length), icon: "textures/items/leather_boots", run: p => openSteps(p, from) } : undefined;
}

// ------------------------------------------------------------------------------------------------------------------ Wohin der Wegweiser zeigt
/** Spieler -> { at: Tick der letzten Umschau, place }: wo der Herold gerade steht */
const heralds = new Map();
const SIGHT = 72, LOOK = 60;
function herald(player) {
  const now = system.currentTick, known = heralds.get(player.id);
  if (known && now - known.at < LOOK) return known.place;
  const [there] = player.dimension.getEntities({ type: HERALD, location: player.location, maxDistance: SIGHT, closest: 1 });
  let place = there?.location;
  // (er geht auf und ab: Der Stern folgt ihm erst, wenn er ein Stück weiter ist)
  if (place && known?.place && Math.hypot(place.x - known.place.x, place.z - known.place.z) < 3) place = known.place;
  heralds.set(player.id, { at: now, place: place && { ...place } });
  return place;
}
/** Spieler -> Tick, in dem er die Welt zum ersten Mal betrat; so lange danach (Ticks) hat das Spiel sein erstes Dorf noch nicht ausgesucht */
const arrivals = new Map(), SETTLING = 200;
/** In Kapitel I: zum nächsten Dorf, darin zum Gildenherold – und wer schon eine Siedlung hat, zu ihr. */
export function stepTarget(player) {
  if (player.dimension.id !== OVERWORLD) return undefined;
  const next = ahead(player);
  if (next === "recruit") {
    const town = ask("town", { player });
    return town?.center && { name: t("kaw.story.guide.town"), place: { ...town.center, dimension: town.dimension ?? OVERWORLD } };
  }
  if (!AT_VILLAGE.has(next)) return undefined;
  const him = herald(player);
  if (him) return { name: t(`entity.${HERALD}.name`), place: { ...him, dimension: OVERWORLD } };
  // Am Anfang der Welt ist es genau das Dorf, von dem das Spiel ihm erzählt (first.js); bis feststeht, welches, zeigt der Stern lieber nirgendwohin
  const one = did(player, "village") ? undefined : ask("first_village", { from: player.location });
  if (one === "search" || !one && system.currentTick - (arrivals.get(player.id) ?? -SETTLING) < SETTLING) return undefined;
  const place = one ? { x: one.x, y: one.y, z: one.z, dimension: OVERWORLD } : locate("village", player.location, OVERWORLD);
  return place && { name: t("kaw.step.place"), place };
}

// ------------------------------------------------------------------------------------------------------------------ Was der Spieler hört
/** Wer eben ankommt, liest zuerst die Karte des Kapitels; nach jedem Schritt vergeht ein Augenblick (Ticks), ehe der nächste genannt wird. */
const ARRIVED = 700, AFTER = 80, BACK = 300;
/** Spieler -> { ids: was er eben geschafft hat, at } – wartet, bis er Ruhe zum Lesen hat */
const news = new Map();
const tidings = (player, id, at) => void news.set(player.id, { ids: [...news.get(player.id)?.ids ?? [], ...(id ? [id] : [])], at });
const calm = player => alive(player) && !windowOpen(player) && free(player, "title") && !showing(player) && !queued(player) && !ask("downed", { player }, false) && !ask("toast_card", { player }, false);

/** Beim ersten Betreten: Ab hier zählt die erste Nacht. */
export function begin(player) {
  arrivals.set(player.id, system.currentTick);
  own.of(player).since = day();
  own.touch(player);
}

function speak(player, ids) {
  const mine = own.of(player), next = nextStep(player);
  for (const id of ids) if (id !== "town" && id !== "recruit") tell(player, `${icons.CHECK} §a`, t(`kaw.step.${id}.done`));      // (die beiden feiert schon die Siedlung)
  if (!next || next === mine.step) return;
  mine.step = next;
  own.touch(player);
  tell(player, "§e", call(player, next), "§r §7", how(player, next));
}

function check(player) {
  const now = system.currentTick, known = has(player, "steps");
  // Beim ersten Mal nur nachgetragen: Was er längst getan hat, feiert niemand mehr
  for (const [id, done] of Object.entries(ALL)) if (!did(player, id) && done(player) && reach(player, flag(id)) && known) tidings(player, id, now + AFTER);
  if (!known) {
    reach(player, "steps");
    tidings(player, undefined, now + ARRIVED);
  } else if (!news.has(player.id) && nextStep(player) !== own.of(player).step) tidings(player, undefined, now);
  const waits = news.get(player.id);
  if (!waits || waits.at > now || !calm(player)) return;
  news.delete(player.id);
  speak(player, waits.ids);
}

/** Ein erschlagener Hauptmann zählt für alle, die mitgekämpft haben – gleich, ob er zu einer Questreihe, einem Steckbrief oder zu niemandem gehörte. */
on("enemy_killed", ({ player, entity }) => {
  if (!CAPTAIN.test(entity.typeId)) return;
  for (const hunter of quests.hunters(player, entity)) if (young(hunter) && reach(hunter, flag("captain"))) tidings(hunter, "captain", system.currentTick + AFTER);
});

// ------------------------------------------------------------------------------------------------------------------ Zur rechten Zeit
/** Der erste Abend (Tageszeit): Monster halten hier doppelt so viel aus. */
const DUSK = [11000, 13500];
function dusk(player) {
  const time = world.getTimeOfDay();
  if (time >= DUSK[0] && time < DUSK[1] && ahead(player) === "night" && tellOnce(player, "dusk")) tell(player, "§6", t("kaw.step.dusk"));
}
/** Ein Tier, das sein Gefährte werden könnte: Zwei Arten lernt er so kennen. */
const NEAR = 14, KINDS = 2;
function animals(player) {
  const { told } = own.of(player);
  if (did(player, "friend") || told.filter(what => what.startsWith("tame:")).length >= KINDS) return;
  for (const animal of player.dimension.getEntities({ location: player.location, maxDistance: NEAR, excludeFamilies: ["monster", "kaw_people", "inanimate"], excludeTypes: ["minecraft:player", "minecraft:item"] })) {
    const { typeId: id } = animal, food = !told.includes(`tame:${id}`) && ask("tames", { id });
    // (nur ein wildes: Der Wolf eines Freundes hat schon einen Herrn)
    if (!food || animal.hasComponent("minecraft:is_tamed") || ownerId(animal) !== undefined) continue;
    tellOnce(player, `tame:${id}`);
    return void tell(player, "§d", t("kaw.step.animal", entityName(id), thingName(food)));
  }
}

/** Ein Mitspieler steht neben ihm, und noch zieht jeder für sich: Was eine Gruppe ausmacht, sagt das Spiel einmal. */
const MEET = 20;
function company(player) {
  if (own.of(player).told.includes("group") || ask("meter", { player, id: "group" }, 0)) return false;
  const other = player.dimension.getPlayers({ location: player.location, maxDistance: MEET }).find(one => one.id !== player.id && alive(one) && one.getGameMode() !== "Spectator");
  if (!other) return false;
  tellOnce(player, "group");
  tell(player, "§b", t("kaw.step.group", other.name));
  return true;
}

let beat = 0;
every(40, () => {
  beat++;
  for (const player of everyone()) {
    if (ask("waiting", { player }) || !has(player, "chronicle_given") || !young(player) || !["Survival", "Adventure"].includes(player.getGameMode())) continue;
    check(player);
    if (player.dimension.id !== OVERWORLD || !calm(player)) continue;
    dusk(player);
    if (beat % 3 === 0 && !company(player)) animals(player);
  }
}, "Erste Schritte");
// Wer wiederkommt, hört einmal, wo er stehen geblieben ist
world.afterEvents.playerSpawn.subscribe(({ player, initialSpawn }) => {
  if (!initialSpawn || !own.of(player).step) return;
  own.of(player).step = undefined;
  tidings(player, undefined, system.currentTick + BACK);
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => void (news.delete(playerId), heralds.delete(playerId), arrivals.delete(playerId)));

/** Nur für Proben: als wäre er eben erst angekommen – und ohne auf die nächste ruhige Minute zu warten. */
export function restart(player) {
  const mine = own.of(player);
  mine.flags = mine.flags.filter(name => !name.startsWith("step"));
  mine.told = mine.told.filter(name => !["dusk", "group"].includes(name) && !name.startsWith("tame:"));
  Object.assign(mine, { since: day(), step: undefined });
  news.delete(player.id);
}
export const hurry = player => news.has(player.id) && void (news.get(player.id).at = 0);
