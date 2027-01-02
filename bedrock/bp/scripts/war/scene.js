// Wer ist hier? Ein gemeinsames Bild der Umgebung, damit nicht jeder Kämpfer für sich die Welt absucht: je Feld von 32 Blöcken einmal in zehn Ticks
// gefragt, für alle, die darin stehen. Ein Eintrag: { e (Wesen), id, p (Ort beim letzten Blick), kind, side } – `kind` und `side` siehe sides.js.
import { system } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { keyOf, kindOf, sideOf } from "./sides.js";

const CELL = 32, REACH = 58, FRESH = 10;
const SKIP = ["minecraft:item", "minecraft:xp_orb", "minecraft:arrow", "minecraft:armor_stand", "minecraft:painting", "minecraft:falling_block", "minecraft:thrown_trident", "minecraft:snowball"];
const pictures = new Map();
/** Wem ein Wesen gehört, ändert sich selten: gilt fünf Sekunden. */
const sides = new Map();

function side(entity, now) {
  let known = sides.get(entity.id);
  if (!known || known.until < now) sides.set(entity.id, (known = { side: sideOf(entity), until: now + 100 }));
  return known.side;
}
/** Nach einem Wechsel des Herrn (angeworben, verliehen, entlassen) sofort neu ansehen. */
export const reside = id => void sides.delete(id);

function pictureOf(dimension, at) {
  const now = system.currentTick, cx = Math.floor(at.x / CELL), cz = Math.floor(at.z / CELL), key = `${dimension.id}|${cx}|${cz}`;
  let picture = pictures.get(key);
  if (picture && now - picture.t < FRESH) return picture;
  const list = [];
  for (const e of dimension.getEntities({ location: { x: (cx + 0.5) * CELL, y: at.y, z: (cz + 0.5) * CELL }, maxDistance: REACH, excludeTypes: SKIP })) {
    try {
      const kind = kindOf(e);
      // (ob eine Art ein Leben hat, ändert sich nie: einmal je Art gefragt)
      if (kind.inanimate || !kind.player && !(kind.lives ??= e.hasComponent("minecraft:health"))) continue;
      list.push({ e, id: e.id, p: e.location, kind, side: side(e, now) });
    } catch (error) {
      if (e.isValid) throw error;                           // (sonst: im selben Augenblick verschwunden)
    }
  }
  picture = { t: now, list, foes: new Map() };
  pictures.set(key, picture);
  if (pictures.size > 64) for (const [k, p] of pictures) if (now - p.t > 100) pictures.delete(k);
  if (sides.size > 2000) sides.clear();
  return picture;
}
/** Alle Lebewesen rings um diese Stelle (mindestens 32 Blöcke weit). */
export const scene = (dimension, at) => pictureOf(dimension, at).list;
/** Wen eine Seite hier als Feind ansieht – einmal für den ganzen Trupp gefragt: `hostile(seite, eintrag)`. */
export function foesOf(side, dimension, at, hostile) {
  const picture = pictureOf(dimension, at), key = keyOf(side);
  let foes = picture.foes.get(key);
  if (!foes) picture.foes.set(key, (foes = picture.list.filter(seen => seen.e.isValid && hostile(side, seen))));
  return foes;
}

const near2 = (a, b) => (a.x - b.x) ** 2 + (a.y - b.y) ** 2 + (a.z - b.z) ** 2;
/** Der Nächste, auf den `fits(eintrag)` zutrifft, höchstens `radius` weit. */
export function nearest(dimension, at, radius, fits) {
  let best, low = radius * radius;
  for (const seen of scene(dimension, at)) {
    const d = near2(seen.p, at);
    if (d < low && seen.e.isValid && fits(seen) && alive(seen.e)) {
      best = seen;
      low = d;
    }
  }
  return best;
}
/** Alle im Umkreis, auf die `fits` zutrifft. */
export const allNear = (dimension, at, radius, fits) => scene(dimension, at).filter(seen => near2(seen.p, at) <= radius * radius && seen.e.isValid && fits(seen) && alive(seen.e));
