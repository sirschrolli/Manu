// Was eine Siedlung ist und wo sie gespeichert wird. Alles steht in einem Buch der Welt (core/store.js) mit einer Versionsnummer: Ändert sich in
// einer späteren Fassung der Aufbau, bringt `upgrade` alte Welten auf den neuen Stand – nichts geht verloren.
//
//   town = { id, owner, ownerName, name, dim, banner: [x, y, z], up, founded, queen, crowned, active,
//            rulers:    [{ id, name }]                          Mitregenten (höchstens sieben)
//            people:    [{ id, e, job, name, look, bed, work }] e: Kennung des Wesens; bed: [x, y, z]; work: Ursprung der Werkstatt „x,y,z“
//            buildings: [{ type, at, r, d, plan, print }]       siehe plans.js
//            sites:     [{ type, at, r, d, plan, kind, n, part, from, cleared, fast, wait, paid }]   Baustellen; kind: build, repair, demolish, clear; n: Fortschritt;
//                       part: Abschnitt einer Großbaustelle, in dem n zählt; from: bis zu welchem sie stand, als sie aufgegeben wurde; cleared: geräumt
//            life:      { settlers, settlerDay, toolsDay, griefDay, larder, gone, owed }     owed: [[Kennung, Zahl]], was noch ins Lager gehört (citizens.js, unload)
//            rule:      { tax, mood, treasury, day, decree, decreeDay, levyDay, rebels, risen } }
import { world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { book } from "../core/store.js";
import { clock as now } from "../events/clock.js";
import { bounds, inside, isGreat, planOf, spot } from "./plans.js";
import { BUILDINGS, CAMP, DAY, JOBS, TIERS, VILLAGE } from "./types.js";

const VERSION = 1;
const store = book("kaw:towns", () => ({ v: VERSION, next: 1, towns: {} }));

/** Schritte von Version zu Version: UPGRADES[1] macht aus 1 eine 2 … */
const UPGRADES = {};
let checked = false;
function data() {
  const all = store.data;
  if (!checked) {
    checked = true;
    while (all.v < VERSION) {
      UPGRADES[all.v]?.(all);
      all.v++;
      store.touch();
    }
    for (const town of Object.values(all.towns)) complete(town);
  }
  return all;
}

/** Was in einem Eintrag fehlt (aus einer älteren Fassung), bekommt seinen Anfangswert. */
function complete(town) {
  town.rulers ??= [];
  town.people ??= [];
  town.buildings ??= [];
  town.sites ??= [];
  town.life = { settlers: true, ...town.life };
  town.rule = { tax: "none", mood: 60, treasury: 0, decree: "none", rebels: [], risen: 0, ...town.rule };
  // Worauf eine Baustelle wartet und wann das zuletzt gesagt wurde, gilt nur für den Lauf, in dem es geschah (die Ticks zählen jedes Mal von vorn)
  for (const site of town.sites) delete site.wait, delete site.told;
  return town;
}

/** Nach jeder Änderung rufen; gespeichert wird alle zehn Sekunden und beim Beenden. */
export const save = () => store.touch();

export const towns = () => Object.values(data().towns);
export const town = id => data().towns[id];

export function addTown(fields) {
  const all = data(), id = `t${all.next++}`;
  const made = complete({ id, up: true, founded: now(), active: 0, queen: false, crowned: false, ...fields });
  all.towns[id] = made;
  save();
  return made;
}
export function removeTown(id) {
  delete data().towns[id];
  save();
}
/** Eine Nummer, die es in dieser Welt noch nicht gab (für Bürger). */
export function nextNumber() {
  const all = data();
  save();
  return all.next++;
}

// ------------------------------------------------------------------------------------------------ Zeit
// (Die wahre: Während einer Sonnenfinsternis steht die Uhr der Welt eine Minute lang auf Mitternacht – davon geht niemand zu Bett.)
export { clock as now, time as clock } from "../events/clock.js";
export const today = () => Math.floor(now() / DAY.length);

// ------------------------------------------------------------------------------------------------ Orte
export const P = a => ({ x: a[0], y: a[1], z: a[2] });
export const A = p => [Math.floor(p.x), Math.floor(p.y), Math.floor(p.z)];
export const same = (a, b) => a[0] === b[0] && a[1] === b[1] && a[2] === b[2];
export const key = a => a.join(",");
const DIMENSIONS = { overworld: "minecraft:overworld", nether: "minecraft:nether", the_end: "minecraft:the_end" };
const full = id => DIMENSIONS[id] ?? id;
export const dimensionOf = town => world.getDimension(town.dim);
const flat2 = (a, x, z) => (a[0] - x) ** 2 + (a[2] - z) ** 2;

export const tier = town => {
  let i = TIERS.length - 1;
  while (i && town.people.length < TIERS[i].people) i--;
  return i;
};
export const radius = town => TIERS[tier(town)].radius;
export const contains = (town, dim, p) => full(dim) === full(town.dim) && flat2(town.banner, Math.floor(p.x), Math.floor(p.z)) <= radius(town) ** 2;

export const townAt = (dim, p) => towns().find(one => contains(one, dim, p));
export const ownTown = playerId => towns().find(one => one.owner === playerId);
export const rules = (town, playerId) => town.owner === playerId || town.rulers.some(r => r.id === playerId);
/** Alle Siedlungen, in denen dieser Spieler etwas zu sagen hat – die eigene zuerst. */
export const ruled = playerId => towns().filter(one => rules(one, playerId)).sort((a, b) => (b.owner === playerId) - (a.owner === playerId));
/** Die Siedlung, in der ein Plan hier gebaut würde: die, in deren Umkreis die Stelle liegt; sonst die nächste. */
export function managedAt(playerId, dim, p) {
  const mine = ruled(playerId).filter(one => full(one.dim) === full(dim));
  return mine.find(one => contains(one, dim, p)) ?? mine.sort((a, b) => flat2(a.banner, p.x, p.z) - flat2(b.banner, p.x, p.z))[0] ?? ruled(playerId)[0];
}
export const byBanner = (dim, p) => towns().find(one => one.up && full(one.dim) === full(dim) && same(one.banner, A(p)));
export const rulersOnline = town => everyone().filter(p => p.isValid && rules(town, p.id));

/** Ist das Banner geladen? Nur dann läuft die Siedlung. */
export function awake(town) {
  try {
    return !!dimensionOf(town).getBlock(P(town.banner));
  } catch {
    return false;
  }
}

// ------------------------------------------------------------------------------------------------ Leute und Häuser
export const count = (town, job) => town.people.filter(p => p.job === job).length;
export const having = (town, type) => town.buildings.filter(b => b.type === type);
export const person = (town, id) => town.people.find(p => p.id === id);
export const workers = (town, b) => town.people.filter(p => p.work === key(b.at)).length;
export const workplaceOf = (town, p) => (p.work ? town.buildings.find(b => key(b.at) === p.work) : undefined);

/** Eine Großbaustelle (ein eigener Plan ab vierzig Blöcken Breite) lockt vier Baumeister mehr an. */
export const greatSite = site => !!site.plan && !!planOf(site) && isGreat(planOf(site));

/** Wie viele dieses Berufs Arbeit fänden. */
export function jobs(town, job) {
  if (job === "builder") return Math.max(1, tier(town)) + (town.sites.some(greatSite) ? 4 : 0);
  const place = JOBS[job].place;
  return having(town, place).length * BUILDINGS[place].jobs;
}
export const freeWorkplace = (town, job) => town.buildings.find(b => b.type === JOBS[job].place && workers(town, b) < BUILDINGS[b.type].jobs);
export const hasWork = (town, job) => (JOBS[job].place ? !!freeWorkplace(town, job) : count(town, job) < jobs(town, job));

export const CAMP_BEDS = 2;
/** Alle Betten in den Häusern: nach Plan – oder so, wie sie wirklich stehen, sobald jemand nachgesehen hat (beds.js). */
export const standing = new Map();
export const plannedBeds = b => (b.type === "inn" ? [] : (planOf(b)?.beds ?? []).map(bed => A(spot(b, bed))));
export const bedsOf = b => standing.get(key(b.at)) ?? plannedBeds(b);
export const beds = town => town.buildings.flatMap(bedsOf);
export const capacity = town => CAMP_BEDS + beds(town).length;
export const freeBeds = town => Math.max(0, capacity(town) - town.people.length);
export const homeless = town => town.people.filter(p => !p.bed).length;
/** Im Lager stört es niemanden, unter freiem Himmel zu schlafen. */
export const homelessCount = town => (tier(town) === CAMP ? 0 : homeless(town));

/** Steht hier (oder im Umkreis von `more`) schon ein Haus oder eine Baustelle? */
export const houseAt = (town, p, more = 0) => [...town.buildings, ...town.sites].find(b => inside(bounds(b), p, more));
export const buildersAllowed = town => (tier(town) >= VILLAGE ? Math.max(2, tier(town)) : 1);
