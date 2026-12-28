// Türen, Falltüren, Läden und Tore: von Hand und mit Redstone, die Angel auf der richtigen Seite wie in Minecraft.
//
//   "kingdomsatwar:opens": { "kind": "door" | "trapdoor" | "gate" }   (dazu „minecraft:redstone_consumer“, sonst merkt der Block keinen Strom)
import { sound } from "../core/fx.js";
import { lookedAt } from "../core/ray.js";
import { changed } from "../core/walk.js";
import { after, brick } from "./careful.js";
import { firm, heading, left, lower, next, OPPOSITE, right, set, short, STEP, upper } from "./ground.js";

const SOUNDS = { door: "WOODEN_DOOR", trapdoor: "WOODEN_TRAPDOOR", gate: "FENCE_GATE" };
const isOpen = b => b.permutation.getState("kaw:open") === true;

/** Alle Teile, die zu diesem Block gehören (bei Türen zwei). */
export function whole(b) {
  try {
    return b.getParts() ?? [b];
  } catch {
    return [b];
  }
}

/** Öffnet oder schließt; `front`: neue Blickrichtung (Tore weichen vor dem zurück, der sie öffnet). */
export function swing(b, open, kind, front) {
  for (const part of whole(b)) {
    set(part, { "kaw:open": open, ...(front ? { "minecraft:cardinal_direction": front } : {}) });
    changed(part.dimension, part.location);
  }
  if (SOUNDS[kind]) sound(b.dimension, `${SOUNDS[kind]}_${open ? "OPEN" : "CLOSE"}`, b.center(), { volume: 1, pitch: 0.9 + Math.random() * 0.1 });
}

const facing = p => upper(p.getState("minecraft:cardinal_direction"));
const isDoor = b => !!b && /_door$|^secret_shelf$/.test(short(b.typeId)) && (b.permutation.getState("minecraft:multi_block_part") ?? 0) === 0 && b.permutation.getState("upper_block_bit") !== true;

/** Auf welcher Seite die Angel sitzt: an der Wand, neben einer zweiten Tür gegenüber, sonst dort, wo man hingetippt hat. */
function hinge({ block: at, permutationToPlace: p, player }) {
  const front = facing(p), l = next(at, left(front)), r = next(at, right(front));
  const full = b => (b && firm(b, "North") && firm(b, "West") ? 1 : 0), above = b => (b ? next(b, "Up") : undefined);
  const lean = full(r) + full(above(r)) - full(l) - full(above(l)), doorLeft = isDoor(l), doorRight = isDoor(r);
  if (doorLeft && !doorRight || lean > 0) return "right";
  if (doorRight && !doorLeft || lean < 0) return "left";
  const hit = player && lookedAt(player, 8, { passable: true })?.faceLocation;
  if (!hit) return "left";
  const { x, z } = STEP[front], u = hit.x - Math.floor(hit.x), w = hit.z - Math.floor(hit.z);
  return (x >= 0 || w >= 0.5) && (x <= 0 || w <= 0.5) && (z >= 0 || u <= 0.5) && (z <= 0 || u >= 0.5) ? "left" : "right";
}

/** Ein Tor zwischen zwei Mauern sitzt ein Stück tiefer. */
function lowered(b, p = b.permutation) {
  const front = facing(p);
  return [left(front), right(front)].some(side => /_wall$/.test(next(b, side)?.typeId ?? ""));
}

// ------------------------------------------------------------------------------------------------ Strom
// Das Spiel meldet einer Tür ihren Strom nicht immer (gemessen auf 1.26.71, tests/bloecke.js): Ändert sie ihren Zustand, baut es ihren Anschluss neu auf. War der Strom nur kurz da, erfährt
// sie danach nicht mehr, dass er fort ist, und bliebe für immer offen. Und hat man sie eben von Hand bewegt, erfährt sie von einem Hebel daneben manchmal gar nichts, weder dass er umgelegt
// ist noch dass er wieder aus ist (dann weiß sie sogar selbst noch vom alten Strom). Darum sieht sie nach jeder Meldung und nach jeder Änderung ringsum gleich noch einmal selbst nach.
const SIDES = Object.keys(STEP), power = b => b.getRedstonePower() ?? 0;
/** Die nehmen nur Strom und geben keinen weiter – auch die andere Hälfte der Tür. */
const TAKES = /door$|gate$|lamp$|piston$|dispenser$|dropper$|hopper$|tnt$|noteblock$|_bulb$|(golden|activator)_rail$/;
const around = (b, test) => whole(b).some(part => SIDES.some(side => {
  const n = next(part, side);
  return !!n && !TAKES.test(n.typeId) && test(n);
}));
/** Gibt dieser Block allem ringsum Strom? Ein Redstoneblock, eine brennende Fackel, ein umgelegter Hebel, ein gedrückter Knopf, eine belastete Platte. */
const source = ({ typeId, permutation: p }) => typeId === "minecraft:redstone_block" || typeId === "minecraft:redstone_torch" || (typeId === "minecraft:lever" && p.getState("open_bit") === true)
  || (typeId.endsWith("_button") && p.getState("button_pressed_bit") === true) || (typeId.endsWith("_pressure_plate") && p.getState("redstone_signal") > 0);
/** Diese geben auch Strom, aber nur nach einer Seite oder nur für einen Augenblick: Ob sie es gerade tun, weiß nur das Spiel. */
const MAYBE = /repeater|comparator|observer|target$|sculk|lightning_rod|daylight|trapped_chest|lectern|tripwire_hook|detector_rail/;
/** Was das Spiel selbst über den Strom der Tür weiß; ob gleich daneben etwas Strom hat (ein Draht vielleicht: ob er auf sie zeigt, weiß nur das Spiel) */
const told = b => whole(b).some(part => power(part) > 0), beside = b => around(b, n => power(n) > 0 || source(n));
/** Bekommt sie Strom? Was das Spiel weiß, gilt nur, wenn ringsum auch etwas ist, das welchen geben könnte. */
const powered = b => around(b, source) || (told(b) && (beside(b) || around(b, n => MAYBE.test(n.typeId))));
/** Türen, die Strom bekommen; Türen, nach denen gleich noch einmal gesehen wird (Welt und Ort des ersten Teils -> änderte sich daneben etwas?) */
const lit = new Set(), awaited = new Map();
const keyOf = b => {
  const { x, y, z } = whole(b)[0].location;
  return `${b.dimension.id} ${x} ${y} ${z}`;
};
/** Wie in Minecraft: Nur wenn sich am Strom etwas ändert, geht sie auf oder zu. (Was man dazwischen von Hand schließt, bleibt zu.) */
function obey(b, kind, fed) {
  const key = keyOf(b);
  if (fed === lit.has(key)) return;
  if (fed) lit.add(key);
  else lit.delete(key);
  if (isOpen(b) !== fed) swing(b, fed, kind);
}
/** So lange (Ticks) braucht das Spiel höchstens, bis der neue Anschluss steht. */
const SETTLES = 6;
/** `nearby`: Daneben änderte sich etwas (und nicht nur an ihr selbst). `dark`: So oft fand sich schon kein Strom mehr. */
function recheck(b, kind, nearby = false, dark = 0) {
  const key = keyOf(b), { typeId } = b, known = awaited.has(key);
  awaited.set(key, nearby || awaited.get(key) === true);
  if (known) return;
  after(SETTLES, () => {
    const asked = awaited.get(key);
    awaited.delete(key);
    if (!b.isValid || b.typeId !== typeId) return void lit.delete(key);
    const fed = powered(b);
    // (kein Strom mehr? Erst beim zweiten Mal gilt es: Der Anschluss wird vielleicht gerade neu gebaut)
    if (!fed && lit.has(key) && !dark) return recheck(b, kind, asked, 1);
    obey(b, kind, fed);
    if (!asked || fed || !beside(b)) return;
    // Daneben ist Strom, und sie weiß von nichts. Einmal gerüttelt – auf und zu im selben Augenblick, das sieht niemand –, und das Spiel schließt sie neu an. Gilt er ihr, meldet es sich.
    for (const part of whole(b)) {
      const open = isOpen(part);
      set(part, { "kaw:open": !open });
      set(part, { "kaw:open": open });
    }
    recheck(b, kind);
  }, "Strom an der Tür");
}

brick("kingdomsatwar:opens", {
  beforeOnPlayerPlace(event, { params }) {
    if (params.kind === "door") event.permutationToPlace = event.permutationToPlace.withState("kaw:hinge", hinge(event));
    else if (params.kind === "gate") event.permutationToPlace = event.permutationToPlace.withState("kaw:in_wall", lowered(event.block, event.permutationToPlace));
    else if (event.face !== "Up" && event.face !== "Down") event.permutationToPlace = event.permutationToPlace.withState("minecraft:cardinal_direction", lower(event.face));
  },
  onPlayerInteract({ block: b, player }, { params }) {
    const open = !isOpen(b), look = player && heading(player);
    swing(b, open, params.kind, params.kind === "gate" && open && look && facing(b.permutation) === OPPOSITE[look] ? lower(look) : undefined);
  },
  onRedstoneUpdate({ block: b, powerLevel, previousPowerLevel }, { params }) {
    if (previousPowerLevel > 0) lit.add(keyOf(b));
    if (powerLevel > 0 !== previousPowerLevel > 0) obey(b, params.kind, powerLevel > 0 || powered(b));
    recheck(b, params.kind);
  },
  onNeighborChanged({ block: b }, { params }) {
    if (params.kind === "gate") set(b, { "kaw:in_wall": lowered(b) });
    recheck(b, params.kind, true);
  },
});
