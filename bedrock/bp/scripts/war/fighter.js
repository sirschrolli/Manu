// Das Grundgerüst aller Kämpfer dieses Themas – eigene Soldaten, Krieger der Reiche, Banden. Ein Kämpfer ist ein Objekt mit seinem Wesen, seinen Werten,
// seinem Ziel und seinem Zustand; im Kampf denkt er alle zehn Ticks, in Ruhe alle zwanzig (versetzt), dazwischen läuft er (march.js).
//
//   fighters(["kingdomsatwar:knight", …], {
//     adopt: entity => ({ type, side, … }),        // sein Kopf; undefined: um dieses Wesen kümmert sich niemand
//     think(f, now),                               // gibt, wenn es darauf ankommt, die Ticks bis zum nächsten Mal zurück (Anritt: 3)
//     stats: f => ({ health, armor, tough, attack, stand }),   // seine Werte (gemerkt, bis `f.fresh = false`)
//     hurt(f, hit), die(f, event), gone(f),        // wurde getroffen, ist gefallen, ist nicht mehr geladen
//   });
//
// Leben: Das Spiel kennt je Wesensart nur eine feste Zahl. Wer mehr aushält (Rang, Stufe, wehrhaftes Reich), nimmt entsprechend weniger Schaden;
// `life(f)`, `fullLife(f)` und `mend(f, n)` rechnen in seinen wirklichen Lebenspunkten.
import { system, world } from "@minecraft/server";
import { ARMORED, clad, dented } from "../core/armor.js";
import { health } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { stillThere } from "../core/moved.js";
import { guard, report } from "../core/time.js";
import { halt } from "./march.js";
import { keyOf, known } from "./sides.js";

/** So oft denkt ein Kämpfer im Kampf und in Ruhe. */
export const FIGHT = 10, REST = 20;
/** So viele Kämpfer sollen höchstens zugleich in einer Gegend stehen – mehr schafft ein Handy nicht (`roomFor`). */
export const CROWD = 40;
/** Was jedem Kämpfer vorgeht: `fn(kämpfer, jetzt)` gibt die Ticks bis zum nächsten Denken zurück, solange er damit beschäftigt ist, sonst nichts (fuse.js). */
export const reflexes = [];
const handlers = new Map();
/** Kennung des Wesens -> Kämpfer */
const all = new Map();
known.side = entity => all.get(entity.id)?.side;
let turnOf = 0;

export function fighters(ids, handler) {
  for (const id of [ids].flat()) handlers.set(id, handler);
}
export const fighterOf = entity => (entity ? all.get(entity.id) : undefined);
export const everyFighter = () => all.values();

function meet(entity) {
  const handler = handlers.get(entity.typeId);
  if (!handler || all.has(entity.id)) return all.get(entity.id);
  try {
    const fields = handler.adopt(entity);
    if (!fields) return undefined;
    const f = { entity, id: entity.id, handler, next: system.currentTick + 1 + turnOf++ % FIGHT, born: system.currentTick, lastHurt: -1000, cool: 0, target: undefined, ...fields };
    all.set(entity.id, f);
    handler.start?.(f);
    return f;
  } catch (error) {
    report(`Kämpfer ${entity.typeId}`, error);
    return undefined;
  }
}
/** Neu ansehen, um wen es sich handelt (gleich nach dem Erscheinen, wenn er gerade erst seine Angaben bekommen hat). */
export function rethink(entity) {
  forget(entity.id);
  return meet(entity);
}
function forget(id) {
  const f = all.get(id);
  if (!f) return;
  all.delete(id);
  halt(f);
  try {
    f.handler.gone?.(f);
  } catch (error) {
    report("Kämpfer fort", error);
  }
}

world.afterEvents.entitySpawn.subscribe(guard("Kämpfer erscheint", ({ entity }) => {
  if (entity.isValid && handlers.has(entity.typeId)) system.runTimeout(() => entity.isValid && meet(entity), 2);
}));
world.afterEvents.entityLoad.subscribe(guard("Kämpfer geladen", ({ entity }) => void (entity.isValid && handlers.has(entity.typeId) && meet(entity))));
world.afterEvents.entityRemove.subscribe(({ removedEntityId: id, typeId }) => {
  forget(id);
  if (handlers.has(typeId)) stillThere(id, meet);
});
world.afterEvents.worldLoad.subscribe(guard("Kämpfer beim Laden", () => {
  for (const name of ["overworld", "nether", "the_end"]) {
    for (const entity of world.getDimension(name).getEntities()) if (handlers.has(entity.typeId)) meet(entity);
  }
}));
world.afterEvents.entityDie.subscribe(guard("Kämpfer fällt", event => {
  const f = all.get(event.deadEntity?.id);
  if (!f) return;
  f.dead = true;
  f.handler.die?.(f, event);
  forget(f.id);
}));

/** Was das Denken aller Kämpfer kostet (für Proben): { ticks, ms, most, thinks }. */
export const load = { ticks: 0, ms: 0, most: 0, thinks: 0 };
const due = [];
system.runInterval(() => {
  if (!all.size) return;
  const now = system.currentTick, clock = Date.now();
  due.length = 0;
  for (const f of all.values()) if (f.next <= now) due.push(f);
  // nie alle auf einmal: Wer keinen Platz mehr hat, ist im nächsten Tick dran (die am längsten warten, zuerst)
  const most = Math.max(3, Math.ceil(all.size / FIGHT) + 1);
  if (due.length > most) due.sort((a, b) => a.next - b.next).length = most;
  for (const f of due) {
    if (!f.entity.isValid) {
      forget(f.id);
      continue;
    }
    f.next = now + REST;
    try {
      let again;
      for (const fn of reflexes) if ((again = fn(f, now)) !== undefined) break;
      again ??= f.handler.think(f, now);
      f.next = Math.min(f.next, now + (again ?? (f.target ? FIGHT : REST)));
    } catch (error) {
      if (f.entity.isValid) report(`Kämpfer ${f.entity.typeId}`, error);
    }
  }
  const spent = Date.now() - clock;
  load.ticks++;
  load.thinks += due.length;
  load.ms += spent;
  load.most = Math.max(load.most, spent);
}, 1);
/** Er soll gleich wieder denken (ein Befehl, ein Treffer). */
export const wake = f => void (f.next = Math.min(f.next, system.currentTick + 1));

/** Für wie viele Kämpfer ist in dieser Gegend noch Platz? Große Heere kommen darum in Wellen. */
export function roomFor(dimension, at, radius = 72) {
  let n = 0;
  for (const f of all.values()) {
    if (!f.entity.isValid || f.entity.dimension.id !== dimension.id) continue;
    const p = f.entity.location;
    if (Math.hypot(p.x - at.x, p.z - at.z) <= radius) n++;
  }
  return Math.max(0, CROWD - n);
}

/** Wie viele Kämpfer gerade auf wen losgehen (Kennung -> Zahl), alle zehn Ticks neu gezählt: So stürzen sich nicht alle auf denselben. */
let hunts = new Map(), counted = -100;
export function hunters(id, now = system.currentTick) {
  if (now - counted >= 10) {
    counted = now;
    hunts = new Map();
    for (const { target } of all.values()) if (target?.isValid) hunts.set(target.id, (hunts.get(target.id) ?? 0) + 1);
  }
  return hunts.get(id) ?? 0;
}

// ------------------------------------------------------------------------------------------------ Kein Weg dorthin
/** Seite|Gegend des Suchenden|Wesen (oder der Teil der Burg, in dem es steht) -> { until, at }: Wer keinen Weg fand, sagt es den Seinen. Eine Suche ohne Ergebnis ist
 *  die teuerste, und vor einer Burg mit geschlossenem Tor suchte sonst jeder für sich den Weg zu jedem Verteidiger. */
const barred = new Map();
/** Andere Einteilungen der Gegend: `fn(dimension, ort)` -> Name oder nichts (rings um eine Burg zählt nur „draußen“, „drinnen“ und „oben“, siehe realm/storm.js). */
export const regions = [];
function zoneAt(dimension, at) {
  for (const fn of regions) {
    const name = fn(dimension, at);
    if (name) return name;
  }
  return undefined;
}
function regionOf(f, now = system.currentTick) {
  if (f.region?.until > now) return f.region;
  const at = f.entity.location, zone = zoneAt(f.entity.dimension, at);
  return (f.region = { zone, name: `${keyOf(f.side)}|${zone ?? `${Math.floor(at.x / 16)},${Math.floor(at.y / 8)},${Math.floor(at.z / 16)}`}`, until: now + 20 });
}
/** Wesen -> { zone, until }: in welchem Teil einer Burg es steht (gefragt wird je Denken nach allen Feinden in Sicht) */
const whereabouts = new Map();
function zoneOf(id, dimension, at, now) {
  const known = whereabouts.get(id);
  if (known?.until > now) return known.zone;
  if (whereabouts.size > 300) whereabouts.clear();
  const zone = zoneAt(dimension, at);
  whereabouts.set(id, { zone, until: now + 40 });
  return zone;
}
export function bar(f, target, ticks = 400) {
  const now = system.currentTick, region = regionOf(f, now), zone = zoneOf(target.id, target.dimension, target.location, now);
  if (barred.size > 240) for (const [key, b] of barred) if (b.until < now) barred.delete(key);
  barred.set(`${region.name}|${target.id}`, { until: now + ticks, at: target.location });
  if (zone && zone !== region.zone) barred.set(`${region.name}|${zone}`, { until: now + ticks });       // von draußen kommt keiner zu keinem dort
}
/** Weiß einer der Seinen hier, dass zu diesem Wesen gerade kein Weg führt? (Nicht mehr, sobald es sich drei Blöcke bewegt hat – außer es steht in einem Teil der
 *  Burg, in den niemand kommt.) */
export function isBarred(f, id, p) {
  if (!barred.size) return false;
  const now = system.currentTick, region = regionOf(f, now), b = barred.get(`${region.name}|${id}`);
  if (b?.until > now && Math.hypot(b.at.x - p.x, b.at.y - p.y, b.at.z - p.z) < 3) return true;
  if (!region.zone) return false;
  const zone = zoneOf(id, f.entity.dimension, p, now);
  return !!zone && zone !== region.zone && barred.get(`${region.name}|${zone}`)?.until > now;
}
/** Ein neuer Weg ist offen (eine Bresche): Alles wird wieder versucht. */
export const unbar = () => barred.clear();

// ------------------------------------------------------------------------------------------------ Werte und Leben
export const stats = f => (f.fresh ? f.values : (f.fresh = true, f.values = f.handler.stats(f)));
const native = f => health(f.entity)?.effectiveMax ?? 20;
export const fullLife = f => stats(f).health;
export const life = f => (health(f.entity)?.currentValue ?? 0) / native(f) * fullLife(f);
export const share = f => (health(f.entity)?.currentValue ?? 0) / native(f);
export function setShare(f, part) {
  health(f.entity)?.setCurrentValue(Math.max(0.5, Math.min(1, part) * native(f)));
}
/** Heilt um so viele Lebenspunkte; wahr, wenn etwas zu heilen war. */
export function mend(f, amount) {
  const now = share(f);
  if (now >= 1) return false;
  setShare(f, now + amount / fullLife(f));
  return true;
}

// ------------------------------------------------------------------------------------------------ Rüstung und Schild
/** Steht der Angreifer vor ihm (im Schutz des Schilds)? */
export function inFront(entity, from) {
  const look = entity.getViewDirection(), p = entity.location;
  return look.x * (from.x - p.x) + look.z * (from.z - p.z) > 0;
}

onDamage("Kämpfer: Rüstung", 160, hit => {
  const f = all.get(hit.target.id);
  if (!f) return;
  const from = hit.projectile?.location ?? hit.attacker?.location;
  // Der erhobene Schild fängt alles ab, was von vorn kommt
  if (f.shield > hit.now && from && (hit.melee || hit.cause === "projectile") && inFront(f.entity, from)) {
    hit.cancel = true;
    system.run(() => f.entity.isValid && f.handler.blocked?.(f, hit));
    return;
  }
  f.handler.glance?.(f, hit);                                            // (was schon vor der Rüstung abgleitet)
  const { armor, tough, health: full } = stats(f);
  if (ARMORED.has(hit.cause)) hit.amount = clad(hit, ...dented(hit, armor, tough));
  if (f.brave > hit.now) hit.amount *= 0.8;                              // der Hauptmann steht dabei
  f.handler.guard?.(f, hit);
  hit.amount *= native(f) / full;
  if (!hit.cancel && hit.amount >= hit.health) f.handler.last?.(f, hit);   // der letzte Hieb: Vielleicht ergibt er sich
});
afterDamage("Kämpfer getroffen", hit => {
  const f = all.get(hit.target.id);
  if (!f) return;
  f.lastHurt = hit.now;
  if (hit.attacker || hit.projectile) f.stun = hit.now + 7;
  f.handler.hurt?.(f, hit);
});
export const fighting = (f, now = system.currentTick) => !!f.target || now - f.lastHurt < 200;
