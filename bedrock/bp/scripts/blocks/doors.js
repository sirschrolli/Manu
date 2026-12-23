// Türen, Falltüren, Läden und Tore: von Hand und mit Redstone, die Angel auf der richtigen Seite wie in Minecraft.
//
//   "kingdomsatwar:opens": { "kind": "door" | "trapdoor" | "gate" }   (dazu „minecraft:redstone_consumer“, sonst merkt der Block keinen Strom)
import { block } from "../core/components.js";
import { sound } from "../core/fx.js";
import { changed } from "../core/walk.js";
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
  let hit;
  try {
    hit = player?.getBlockFromViewDirection({ maxDistance: 8 })?.faceLocation;
  } catch {
    // außerhalb des Geladenen
  }
  if (!hit) return "left";
  const { x, z } = STEP[front], u = hit.x - Math.floor(hit.x), w = hit.z - Math.floor(hit.z);
  return (x >= 0 || w >= 0.5) && (x <= 0 || w <= 0.5) && (z >= 0 || u <= 0.5) && (z <= 0 || u >= 0.5) ? "left" : "right";
}

/** Ein Tor zwischen zwei Mauern sitzt ein Stück tiefer. */
function lowered(b, p = b.permutation) {
  const front = facing(p);
  return [left(front), right(front)].some(side => /_wall$/.test(next(b, side)?.typeId ?? ""));
}

/** Bekommt einer der Teile Strom? */
const powered = b => whole(b).some(part => (part.getRedstonePower() ?? 0) > 0);

block("kingdomsatwar:opens", {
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
    if (powerLevel > 0 === previousPowerLevel > 0) return;
    const open = powered(b);
    if (open !== isOpen(b)) swing(b, open, params.kind);
  },
  onNeighborChanged({ block: b }, { params }) {
    if (params.kind === "gate") set(b, { "kaw:in_wall": lowered(b) });
  },
});
