// Die ersten Schritte: Wer eine Welt zum ersten Mal betritt, soll nicht lange allein in der Wildnis stehen. Ein gutes Stück vor ihm liegt eines unserer
// Dörfer: Es wird gleich zu Beginn vorgemerkt und gebaut, noch bevor er es sehen könnte. Der Wegweiser zeigt darauf, und ein Satz sagt, was es dort gibt.
//
//   scout(player)         sucht und baut es, sobald der erste Neue da ist (index.js: noch vor der Frage, wie er spielen will)
//   firstSteps(player)    sagt es ihm, sobald er spielt
import { system, world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { book } from "../core/store.js";
import { t, tell } from "../core/text.js";
import { later, report } from "../core/time.js";
import { RULES } from "../world/generated/rules.js";
import { work } from "../world/pace.js";
import { eagerly } from "../world/climate.js";
import { hasOldLand } from "../world/era.js";
import { foresee, survey } from "../world/foresee.js";
import { CELL, entryAt, isSettled, placeById, placesNear } from "../world/places.js";
import { trace } from "../world/load.js";
import { keepFree, realize, reserve, shifted } from "../world/plan.js";
import { seatIn } from "../world/realms.js";
import { bearing, roundish } from "./chapters.js";
import { aim } from "./guide.js";
import { nearestVillage, VILLAGES } from "./locate.js";

const OVERWORLD = "minecraft:overworld";
/** Das erste Dorf der Welt: { village: Kennung des Orts } */
const first = book("kaw:anfang", () => ({}));
/** So weit weg darf es liegen: weit genug, dass man es nicht wachsen sieht, nah genug für die ersten Minuten. Weiter als KNOWN lohnt der Hinweis nicht. */
const RINGS = [260, 320, 380, 440], WAYS = 14, APART = 70, NEAR = 170, KNOWN = 1500, REACH = 640, HALF = 44, STEP = 48;
/** Am liebsten so weit weg: anderthalb Minuten zu Fuß. (Gebaut wird bis zu zwanzig Blöcke neben der vorhergesagten Stelle, versprochen sind 250 bis 350.) */
const LEAST = 265, MOST = 330, astray = d => Math.max(0, LEAST - d, d - MOST) * 5;
/** Welcher Teil des geraden Wegs von hier nach dort im Wasser liegt (0 bis 1); nachgesehen wird alle `step` Blöcke */
function* wetness(dimension, from, to, step = STEP) {
  const steps = Math.floor(Math.hypot(to.x - from.x, to.z - from.z) / step);
  let wet = 0;
  for (let i = 1; i < steps; i++) {
    if ((yield* foresee(dimension, from.x + ((to.x - from.x) * i) / steps, from.z + ((to.z - from.z) * i) / steps))?.low) wet++;
    yield;
  }
  return wet / Math.max(1, steps - 1);
}

/**
 * Sucht ringsum ebene, trockene Plätze in Land, in das eines unserer Dörfer gehört, und nimmt den, zu dem man am trockensten kommt. Das Land muss es dafür noch
 * gar nicht geben: Wie hoch es wird, verrät der Weltsamen (world/foresee.js). Gibt alle Plätze zurück, den besten zuerst.
 */
export function* choices(dimension, { x, z }) {
  const near = (biome, px, pz, wide) => {
    try {
      return dimension.calculateClosestBiomeFromSeed({ x: px, y: 64, z: pz }, biome, { boundingSize: { x: wide, y: 128, z: wide } });
    } catch {
      return undefined;                                                    // (diese Landschaft gibt es hier nicht)
    }
  };
  // Welche passenden Landschaften gibt es überhaupt in der Gegend?
  const lands = new Map(), good = [];
  for (const kind of VILLAGES) {
    for (const biome of RULES.homes[kind] ?? []) {
      if (lands.has(biome)) lands.get(biome).push(kind);
      else if (near(biome, x, z, (RINGS.at(-1) + 100) * 2)) lands.set(biome, [kind]);
      yield;
    }
  }
  /** Rückt eine Stelle vom Rand ihres Feldes weg (dort bliebe kein Platz); undefined: Hier darf nichts hin */
  const settle = (px, pz) => {
    const cx = Math.floor(px / CELL), cz = Math.floor(pz / CELL), spot = { cx, cz, x: Math.round(Math.max(cx * CELL + 72, Math.min((cx + 1) * CELL - 73, px))), z: Math.round(Math.max(cz * CELL + 72, Math.min((cz + 1) * CELL - 73, pz))) };
    spot.d = Math.hypot(spot.x - x, spot.z - z);
    // (und wo die Burg eines Reichs hingehört, bleibt Platz für sie)
    return spot.d < NEAR || isSettled("overworld", cx, cz) || entryAt("overworld", cx, cz) || seatIn(cx, cz) ? undefined : spot;
  };
  for (const far of RINGS) {
    for (let k = 0; k < WAYS; k++) {
      const a = (k * Math.PI * 2) / WAYS, px = x + Math.cos(a) * far, pz = z + Math.sin(a) * far;
      for (const [biome, kinds] of lands) {
        const at = near(biome, px, pz, 128), spot = at && settle(at.x + Math.sign(at.x - px) * 16, at.z + Math.sign(at.z - pz) * 16);
        yield;
        if (!spot || good.some(other => Math.hypot(other.x - spot.x, other.z - spot.z) < APART)) continue;
        good.push({ ...spot, kind: kinds[Math.floor(Math.random() * kinds.length)] });
      }
    }
  }
  /** Wie gut taugt eine Stelle: eben, trocken, nah, und der Weg dorthin führt nicht durchs Meer? */
  function* rate(one) {
    const ground = yield* survey(dimension, one.x - HALF, one.z - HALF, one.x + HALF, one.z + HALF, 3);
    Object.assign(one, { spread: ground?.spread ?? 99, low: ground?.low ?? 1, wet: yield* wetness(dimension, { x, z }, one) });
    one.score = astray(one.d) + one.spread * 8 + one.low * 600 + one.wet * 900;
    return one;
  }
  good.sort((a, b) => a.d - b.d).splice(12);
  for (const one of good) yield* rate(one);
  // Bei den besten noch ein Stück daneben nachsehen: Oft ist es dort ebener
  for (const one of good.sort((a, b) => a.score - b.score).slice(0, 2)) {
    for (const [dx, dz] of [[52, 0], [-52, 0], [0, 52], [0, -52]]) {
      const spot = settle(one.x + dx, one.z + dz);
      if (spot && spot.cx === one.cx && spot.cz === one.cz) good.push(yield* rate({ ...spot, kind: one.kind }));
    }
  }
  return good.sort((a, b) => a.score - b.score);
}

/**
 * Wo stünde es wirklich? Der Bauhof rückt es in seinem Feld noch auf den ebensten Platz, manchmal sechzig Blöcke weiter. Darum zählt, wie weit und wie trocken man zu
 * dieser Stelle kommt: Die erste, an der alles stimmt, gewinnt, sonst die beste von sechsen. Gibt sie zuerst zurück, dahinter alle übrigen Plätze.
 */
export function* foreseen(dimension, from, spots) {
  const tried = new Map(), cells = new Map();
  for (const one of spots) {
    const key = [one.kind, one.x, one.z].join(), cell = `${one.cx},${one.cz}`, same = cells.get(cell) ?? 0;
    // (aus einem Feld nur zwei: Dort rückt der Bauhof doch fast immer an dieselbe Stelle)
    if (tried.has(key) || same > 1) continue;
    if (tried.size >= 6) break;
    cells.set(cell, same + 1);
    const at = yield* shifted(dimension, one.cx, one.cz, one.kind, 0, one), d = at && Math.hypot(at.x - from.x, at.z - from.z), wet = at ? yield* wetness(dimension, from, at, STEP / 2) : 1;
    const last = { ...one, at, score: at ? astray(d) + at.cost * 8 + at.wet * 600 + wet * 900 : Infinity };
    tried.set(key, last);
    trace("Erstes Dorf", key, at ? `stünde ${Math.round(d)} Blöcke weit bei ${at.x} ${at.z}, Kosten ${at.cost.toFixed(1)}, nass ${at.wet.toFixed(2)}, Weg nass ${wet.toFixed(2)}` : "fände keinen Platz");
    if (at && !astray(d) && wet < 0.1 && at.wet <= 0.2 && at.cost <= 26) return [last, ...spots];
  }
  return [...[...tried.values()].sort((a, b) => a.score - b.score), ...spots];
}

/** Ein Dorf, das schon jemand kennt und das nah genug liegt */
const beside = (dimension, from) => placesNear(dimension, from, REACH, undefined, true).find(place => VILLAGES.includes(place.kind) && place.distance(from) > 90);
/** Das Dorf, zu dem ein neuer Spieler zuerst geschickt wird. Beim allerersten entsteht es dabei: Gibt es zurück, sobald es steht. */
let searching;
export async function firstVillage(dimension, from) {
  const known = first.data.village && placeById(first.data.village);
  if (known && known.distance(from) < KNOWN) return known;
  const near = beside(dimension, from);
  if (near) return near;
  searching ??= (async () => {
    const good = await work(choices(dimension, from), "Erstes Dorf") ?? [], spots = await eagerly(work(foreseen(dimension, from, good), "Erstes Dorf")) ?? good;
    let place, tries = 0;
    for (const { kind, x, z, cx, cz } of spots) {
      // (während der Suche hat dort vielleicht schon etwas anderes angefangen)
      if (isSettled("overworld", cx, cz) || entryAt("overworld", cx, cz) || ++tries > 4) continue;
      const built = await realize(reserve("overworld", kind, x, z)).catch(error => report("Erstes Dorf", error));
      // (fand der Bauhof dort doch keinen Platz, ist es ein paar Felder weitergezogen – vielleicht zu weit)
      if (!built || !VILLAGES.includes(built.kind) || built.distance(from) > REACH) continue;
      place = built;
      break;
    }
    place ??= await nearestVillage(dimension, from);
    if (!place) return undefined;
    // (dort steht auf jeden Fall eine Herberge: town/villageinn.js)
    place.data.first = 1;
    place.save();
    first.data.village = place.id;
    first.touch();
    return place;
  })().finally(() => (searching = undefined));
  return searching;
}

/** Wo der erste Spieler einer neuen Welt steht, solange das Dorf für ihn noch gesucht wird. So lange lässt der Bauhof die Felder ringsum in Ruhe (yard.js). */
let start, scouted = false;
keepFree((name, cx, cz) => {
  if (!start || name !== "overworld") return 0;
  const d = Math.hypot((cx + 0.5) * CELL - start.x, (cz + 0.5) * CELL - start.z);
  return d < NEAR + CELL / 2 ? 2 : d < REACH ? 1 : 0;
}, () => start !== undefined);
/**
 * Sucht das erste Dorf einer neuen Welt, sobald jemand da ist: noch während er gefragt wird, wie er spielen will, und das Intro sieht. Wer damit wartet, bis er laufen
 * darf, kommt zu spät: Bis dahin hat der Bauhof über alle Felder ringsum entschieden, und die Suche fände erst dahinter wieder freie.
 */
export async function scout({ dimension, location: { x, y, z } }) {
  if (scouted || first.data.village || dimension.id !== OVERWORLD || hasOldLand()) return undefined;
  scouted = true;
  start = { x, z };
  try {
    return await firstVillage(dimension, { x, y, z });
  } finally {
    start = undefined;
  }
}

/** Nur für Proben: Als käme eben der Erste in eine neue Welt */
export function anew() {
  scouted = false;
  delete first.data.village;
}

/** Für den Stern der ersten Schritte (steps.js), damit beide dasselbe Dorf meinen: der Ort, „search“, solange es noch gesucht wird – oder nichts. */
answer("first_village", ({ from }) => {
  if (searching) return "search";
  const known = first.data.village && placeById(first.data.village);
  // (stand schon eines in der Nähe, etwa auf einer Welt von Freunden, wurde keins gesucht: Dann ist es das, zu dem auch `firstVillage` ihn schickt)
  return known && known.distance(from) < KNOWN ? known : beside(world.getDimension(OVERWORLD), from);
});

/** Zeigt einem neuen Spieler den Weg ins erste Dorf. */
export function firstSteps(player) {
  later(160, async () => {
    if (!player.isValid || player.dimension.id !== OVERWORLD) return;
    const place = await firstVillage(player.dimension, player.location);
    // (eines, das schon vorgemerkt war, entsteht vielleicht gerade erst)
    for (let i = 0; i < 40 && place && !placeById(place.id)?.standing; i++) await system.waitTicks(20);
    const now = place && (placeById(place.id) ?? place);
    if (!now || !player.isValid || player.dimension.id !== OVERWORLD) return;
    const { distance, direction, here } = bearing(player.location, now, 60);
    if (here || distance > KNOWN) return;
    aim(player, { place: now.kind, x: Math.round(now.x), z: Math.round(now.z), dimension: "overworld", once: true });
    player.playSound("lodestone_compass.link_compass_to_lodestone");
    tell(player, "§e", t("kaw.story.first.village", t(`direction.kingdomsatwar.${direction}`), roundish(distance)));
  }, "Erste Schritte");
}
