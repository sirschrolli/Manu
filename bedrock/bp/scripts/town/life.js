// Das Leben der Siedlung: Stimmung und was sie hebt oder drückt, Mahlzeiten, Arbeitstempo, Alarm und Zuzug. Zahlen wie in der Java-Mod.
import { system } from "@minecraft/server";
import { on } from "../core/bus.js";
import { sound } from "../core/fx.js";
import { ownerId } from "../core/owner.js";
import { t, tell } from "../core/text.js";
import { everyBody } from "../core/mind.js";
import { jobName } from "./types.js";
import { P, count, dimensionOf, bedsOf, having, hasWork, homelessCount, rules, rulersOnline, same, save, today, clock } from "./state.js";
import { countItem, pantry } from "./storage.js";
import { spawnCitizen } from "./citizens.js";
import { damaged } from "./upkeep.js";
import { DAY, GARDENS } from "./types.js";

export const MEAL = 6, COOKED_MEAL = 4;
export const START_MOOD = 60, MERRY = 80, GLUM = 40, UNREST = 25, WELCOMING = 55;
const TOOLS = 1.2, ALARM = 400, WARN_EVERY = 6000;
const TOOL_USERS = ["builder", "farmer", "lumberjack", "miner"];

export const employed = (town, job) => town.people.filter(p => p.job === job && p.work).length;

/** Was die Stimmung jeden Tag verändert: [[Grund, Wert] …] (Texte: reign.kingdomsatwar.reason.*) */
export function comforts(town) {
  const reasons = [];
  if (having(town, "well").length) reasons.push(["well", 1]);
  if (GARDENS.some(type => having(town, type).length)) reasons.push(["garden", 1]);
  if (employed(town, "innkeeper")) reasons.push(["tavern", 1]);
  const homeless = homelessCount(town);
  if (homeless) reasons.push(["homeless", homeless * 3 >= town.people.length ? -2 : -1]);
  if (town.buildings.some(b => damaged(town, b))) reasons.push(["damage", -1]);
  const since = town.life.griefDay === undefined ? Infinity : today() - town.life.griefDay;
  if (since >= 0 && since <= 1) reasons.push(["grief", -3]);
  return reasons;
}
export const comfort = town => comforts(town).reduce((sum, [, n]) => sum + n, 0);

export const usesTools = job => TOOL_USERS.includes(job);
export const tooled = town => town.life.toolsDay === today();
/** Eisen für das Werkzeug des Tages. */
export const toolIron = town => Math.floor((town.people.filter(p => usesTools(p.job)).length + 3) / 4);

/** Wie schnell jemand heute arbeitet (1 = wie immer). */
export const pace = (town, me) => (usesTools(me.job) && tooled(town) ? TOOLS : 1) * spirit(town) * (me.hungry && me.job === "builder" ? 0.5 : 1);
/** … und wie viel davon die Stimmung macht. */
export const spirit = ({ rule: { mood } }) => (mood >= MERRY ? 1.1 : mood < UNREST ? 0.8 : mood < GLUM ? 0.9 : 1);

export const cooks = town => employed(town, "innkeeper") > 0;
/** So viel isst einer am Tag; kocht der Wirt für alle, reicht das Essen länger. */
export const meal = town => (cooks(town) ? COOKED_MEAL : MEAL);
/** Fremde Mitesser (Soldaten in der Siedlung) meldet das Thema war/ hier an: garrison.count = town => … */
export const garrison = { count: () => 0, defend: () => {} };
export const eaters = town => town.people.length + garrison.count(town);
/** Für wie viele Tage das Essen reicht. */
export const food = (town, more = 0) => {
  const n = eaters(town) + more;
  return n <= 0 ? 0 : Math.floor(pantry(town) / (meal(town) * n));
};

// ------------------------------------------------------------------------------------------------ Alarm
const alarms = new Map(), warned = new Map();
export const alarm = town => (alarms.get(town.id) ?? 0) > system.currentTick;
export const callAlarm = town => void alarms.set(town.id, system.currentTick + ALARM);

export const direction = (from, to) => t(`gui.kingdomsatwar.town.direction.${((Math.round(Math.atan2(to.z - from.z, to.x - from.x) * 4 / Math.PI) % 8) + 8) % 8}`);
export const paces = (from, to) => Math.round(Math.hypot(to.x - from.x, to.z - from.z));

/** Kein Grund für Alarm: Bürger untereinander, der Herr und seine Mitregenten, ihre Soldaten und Tiere – und die Ziege, die nur ihren Rammbock übt. */
const harmless = (town, attacker) => ["kingdomsatwar:citizen", "minecraft:goat"].includes(attacker.typeId) || rules(town, attacker.typeId === "minecraft:player" ? attacker.id : ownerId(attacker));
/** Greift jemand einen Bürger an, läutet die Glocke, alle bringen sich in Sicherheit, und die Wachen greifen ein. */
export function raiseAlarm(town, citizen, attacker) {
  if (!town || !citizen.isValid || !attacker?.isValid || harmless(town, attacker)) return;
  callAlarm(town);
  garrison.defend(town, attacker);
  if ((warned.get(town.id) ?? -WARN_EVERY) + WARN_EVERY > system.currentTick) return;
  warned.set(town.id, system.currentTick);
  const banner = P(town.banner), at = citizen.location, me = town.people.find(p => p.e === citizen.id);
  sound(dimensionOf(town), "block.bell.hit", banner, { volume: 2, pitch: 0.8 });
  const who = attacker.typeId === "minecraft:player" ? attacker.name : attacker.nameTag || { translate: attacker.localizationKey };
  for (const player of rulersOnline(town)) tell(player, "§c", t("message.kingdomsatwar.town.alarm", town.name, who, me?.name ?? "?", paces(banner, at), direction(banner, at)));
}
on("town_alarm", ({ town }) => callAlarm(town));

// ------------------------------------------------------------------------------------------------ Zuzug
export const freeHomes = town => town.buildings.flatMap(bedsOf).filter(bed => !town.people.some(p => p.bed && same(p.bed, bed))).length;

/** Der Beruf, der am dringendsten gebraucht wird und Arbeit fände. */
export function vacancy(town, days = food(town, 1)) {
  const order = ["lumberjack", "miner", "farmer", "smith", "innkeeper", "merchant", "glassblower", "cartographer"];
  if (days < 4) order.splice(order.indexOf("farmer"), 1), order.unshift("farmer");
  if (!count(town, "builder")) order.unshift("builder");
  return order.find(job => hasWork(town, job));
}

/** Wie es um den Zuzug steht: { state, chance } (Texte: gui.kingdomsatwar.town.settlers.*) */
export function outlook(town) {
  const days = food(town, 1), { rule, life } = town;
  const state = !life.settlers ? "closed" : rule.rebels.length || alarm(town) ? "trouble" : freeHomes(town) <= 0 ? "no_bed" : !vacancy(town, days) ? "no_work" : days < 2 ? "no_food"
    : rule.mood < WELCOMING ? "bad_mood" : "open";
  if (state !== "open") return { state, chance: 0 };
  const chance = 20 + Math.trunc((rule.mood - WELCOMING) * 3 / 5) + (having(town, "inn").length ? 10 : 0) + (employed(town, "cartographer") ? 10 : 0);
  return { state, chance: Math.max(5, Math.min(60, chance)) };
}

/** Einmal am Vormittag: Vielleicht zieht jemand zu, ganz umsonst. */
export function settlers(town) {
  const day = today(), { life } = town, time = clock();
  if (life.settlerDay === undefined || life.settlerDay > day) {
    life.settlerDay = day;
    save();
    return;
  }
  if (life.settlerDay === day || time < DAY.work || time > DAY.end) return;
  life.settlerDay = day;
  save();
  const { state, chance } = outlook(town);
  if (state === "open" && Math.random() * 100 < chance) settleIn(town);
}
export function settleIn(town) {
  const job = vacancy(town), me = job && spawnCitizen(town, job);
  if (!me) return undefined;
  sound(dimensionOf(town), "block.bell.hit", P(town.banner), { pitch: 1.2 });
  for (const player of rulersOnline(town)) tell(player, "§a", t("message.kingdomsatwar.town.settled", me.name, town.name, jobName(job)));
  return me;
}

export const ironFor = town => countItem(town, "minecraft:iron_ingot");
export const crowd = town => everyBody("kingdomsatwar:citizen").filter(b => b.town?.id === town.id);
