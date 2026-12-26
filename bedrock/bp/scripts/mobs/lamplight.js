// Wer nachts und im Dunkeln von selbst erscheint – und wie viele: so wie in Java.
//   Licht: Dort erscheint kein Ungeheuer, wo auch nur ein Schimmer einer Lampe hinfällt (Blocklicht 0). Bedrock lässt sie bis zur Helligkeit 7 kommen.
//   Menge: Java verteilt höchstens siebzig auf alles Dunkle bis 128 Blöcke ringsum, und jeder Fleck kommt gleich selten dran, ob Wiese, Waldboden, Scheune oder Höhle.
//   Bedrock drängt sie alle in 44 Blöcke um den Spieler, hält für das Freie und für alles, was ein Dach (oder Laub!) über sich hat, je einen eigenen Vorrat bereit und
//   ersetzt jeden, der fällt, nach einer Sekunde. Darum hat hier jeder Spieler drei Guthaben – für das Freie samt dem Boden unter Bäumen, für Dächer und für die Tiefe.
//   Sie wachsen mit der Zeit und mit jedem Schritt in neues Land; wer erscheint, zehrt davon. Ist eines leer oder gehen dort schon genug um, geht er wieder, ehe ihn
//   jemand sieht.
//   (Gemessen: docs/abdeckung/be_kampf.md, „Wie viele Ungeheuer in einer Nacht“)
import { system, world } from "@minecraft/server";
import { openSky } from "../core/sky.js";
import { guard } from "../core/time.js";
import { placeAt } from "../world/places.js";
import { STYLE } from "./fight.js";
import { lamplit } from "./spots.js";

const game = names => names.map(name => `minecraft:${name}`), ours = names => names.map(name => `kingdomsatwar:${name}`);
/** Wer in Java die Dunkelheit braucht (Monster.checkMonsterSpawnRules). Schleime, Phantome, Plünderer und Lindwürmer kommen auch dort im Licht. */
const NIGHT = new Set([
  ...game(["zombie", "zombie_villager", "zombie_villager_v2", "husk", "drowned", "skeleton", "stray", "bogged", "parched", "creeper", "spider", "cave_spider", "enderman", "witch"]),
  ...ours(["bandit", "bandit_archer", "werewolf", "mire_shambler"]),
]);
/** Wer zur Menge zählt: sie alle und die übrigen, die an Land umgehen. (Ertrunkene haben ihr eigenes Maß: das Wasser.) */
const CROWD = new Set([...NIGHT, ...game(["slime", "zombie_horse", "camel_husk", "frostbite"]), ...ours(["yeti", "bone_caller", "scarab"])]);
const SWIMS = "minecraft:drowned", OVERWORLD = "minecraft:overworld";

/** So weit reicht das Licht einer Laterne; so hoch über dem Kopf ist es noch ein Dach; bis hierher zählt einer zu einem Spieler; so nah erscheint niemand von selbst. */
const RIM = 14, ROOF = 8, NEAR = 48, CLOSE = 23;
/**
 * Um jeden Spieler gehen höchstens so viele zugleich um; fällt einer, kommt erst nach so vielen Ticks der nächste – oder nach so vielen Blöcken in neues Land.
 * (Java, eine Nacht, bis 44 Blöcke: Ebene 2 bis 7 zugleich, Wald 2 bis 4, dunkler Wald 3 bis 9; unter Dächern einer je Nacht; in Höhlen 5 bis 9 am Tag, bis 6 in der Nacht.)
 */
export const POCKETS = {
  free: { most: 5, pause: 360, stretch: 18 },
  roof: { most: 1, pause: 9000, stretch: 900 },
  deep: { most: 7, pause: 360, stretch: 10 },
};
const FULL = Object.fromEntries(Object.entries(POCKETS).map(([zone, { most }]) => [zone, most]));
/** Neues Land: ein Würfel dieser Kantenlänge, in dem er seit einer Minute nicht war. (Wer im Kampf hin und her läuft, betritt keines.) */
const CELL = 24, FORGET = 1200, CELLS = 40;

/** Kennung des Spielers -> { free, roof, deep, tick, cell, seen: Map(Würfel -> Tick) } */
export const accounts = new Map();
world.afterEvents.playerLeave.subscribe(({ playerId }) => accounts.delete(playerId));
function account(player, now) {
  const { x, y, z } = player.location, cell = `${Math.floor(x / CELL)},${Math.floor(y / CELL)},${Math.floor(z / CELL)}`;
  let own = accounts.get(player.id);
  if (!own) accounts.set(player.id, own = { ...FULL, tick: now, cell, seen: new Map() });
  if (own.tick !== now || own.cell !== cell) {
    const fresh = own.cell !== cell && now - (own.seen.get(cell) ?? -FORGET) >= FORGET;
    for (const zone in POCKETS) own[zone] = Math.min(POCKETS[zone].most, own[zone] + (now - own.tick) / POCKETS[zone].pause + (fresh ? CELL / POCKETS[zone].stretch : 0));
    own.tick = now;
    own.cell = cell;
  }
  own.seen.delete(cell);
  own.seen.set(cell, now);
  if (own.seen.size > CELLS) own.seen.delete(own.seen.keys().next().value);
  return own;
}

/** Laub und Riesenpilze sind kein Dach. */
const LEAVES = /leaves|mushroom_block/;
/** Wo liegt diese Stelle: im Freien (auch unter Bäumen), unter einem Dach oder tief unter der Erde? */
export function zoneOf(dimension, at) {
  if (openSky(dimension, at, LEAVES)) return "free";
  return (dimension.getTopmostBlock({ x: Math.floor(at.x), z: Math.floor(at.z) })?.y ?? at.y) + 1 - at.y > ROOF ? "deep" : "roof";
}

/** Gehen um diesen Spieler schon genug um? */
function enough(player, zone, newcomer) {
  let room = POCKETS[zone].most;
  for (const mob of player.dimension.getEntities({ location: player.location, maxDistance: NEAR, families: ["monster"] })) {
    if (mob.id !== newcomer && CROWD.has(mob.typeId) && zoneOf(mob.dimension, mob.location) === zone && --room < 1) return true;
  }
  return false;
}
/** Muss er wieder gehen? Für jeden nur einmal fragen: Wer bleiben darf, wird gezählt. (Im Vampirdorf stehen eigene Regeln für das Licht: events/vampire/mob.js) */
export function turnedAway({ id, typeId, dimension, location }) {
  if (!CROWD.has(typeId) || dimension.id !== OVERWORLD) return false;
  const now = system.currentTick, near = typeId === SWIMS ? [] : dimension.getPlayers({ location, maxDistance: NEAR }), own = near.map(player => account(player, now));
  const zone = near.length ? zoneOf(dimension, location) : undefined;
  if (own.some(left => left[zone] < 1) || near.some(player => enough(player, zone, id))) return true;
  if (NIGHT.has(typeId) && lamplit(dimension, location) && placeAt(dimension, location, RIM)?.kind !== "village_vampire") return true;
  for (const left of own) left[zone]--;
  return false;
}

/** Erscheint gerade überhaupt jemand von selbst? Und wie viele mussten schon wieder gehen? (Proben sehen auch nach, wo es abgeschaltet ist, und zählen mit.) */
export const nature = { on: () => world.gameRules.doMobSpawning, gone: 0 };
/** (Unsere eigenen Arten melden sich bei der Ankunft, arrival.js. Was ein Script setzt, erscheint nah bei einem Spieler oder trägt einen Vermerk.) */
world.afterEvents.entitySpawn.subscribe(guard("Menge der Ungeheuer", ({ entity, cause }) => {
  if (cause !== "Spawned" || !CROWD.has(entity.typeId) || !entity.isValid || !entity.typeId.startsWith("minecraft:") || !nature.on()) return;
  if (entity.nameTag || entity.getTags().length || entity.getDynamicPropertyIds().some(id => id !== STYLE)) return;
  if (entity.dimension.getPlayers({ location: entity.location, maxDistance: CLOSE }).length) return;
  if (!turnedAway(entity)) return;
  entity.remove();
  nature.gone++;
}));
