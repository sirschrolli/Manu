// Die Banner mit den Wappen der Reiche (Turm, Rabe, Löwe …): eigene Blöcke, weil ein Banner von Minecraft hier nur Streifen, Kreise und Rauten zeigen kann
// (tools/kaw/banners.py). Man hängt sie an eine Wand oder steckt sie in den Boden, nimmt sie von den Burgen mit und färbt am Schneidertisch danach.
//
//   armsOf(id)               welches Wappen ein Banner trägt („eisenmark“, „r5“, „army“, „robber“) – oder nichts
//   isBanner(block), isWall(block)      irgendein Banner, auch eines von Minecraft; an der Wand
//   rehang(block, name)      dasselbe Banner, gleich gedreht, mit einem anderen Wappen
//   bannerStack(name)        der Gegenstand
//
// Burgen, die in einer Welt schon stehen, haben noch Banner von Minecraft mit einer Raute: Kommt jemand hin, hängt dort still das richtige.
import { BlockPermutation, ItemStack, world } from "@minecraft/server";
import { bodied, drop, heading, left, lower, next, OPPOSITE, right, SIDES, upper } from "../../blocks/ground.js";
import { brick, look } from "../../blocks/careful.js";
import { everyone } from "../../core/everyone.js";
import { every, job } from "../../core/time.js";
import { FIELDS } from "../../data/banners.js";
import { placesNear } from "../../world/places.js";
import { isConquered } from "./state.js";

const S = "kingdomsatwar:", WALL = "minecraft:wall_banner", POLE = "minecraft:standing_banner", OWN = new Map(Object.keys(FIELDS).map(name => [`${S}${name}_banner`, name]));
export const BANNERS = [WALL, POLE, ...OWN.keys()];
export const armsOf = id => OWN.get(id);
/** Die Grundfarbe eines solchen Banners (für den Schneidertisch). */
export const fieldOf = id => FIELDS[OWN.get(id)];
export const isBanner = block => BANNERS.includes(block.typeId);
export const isWall = block => block.typeId === WALL || OWN.has(block.typeId) && block.permutation.getState("kaw:wall") === true;
export const bannerStack = name => new ItemStack(`${S}${name}_banner`);

const FACES = { 2: "north", 3: "south", 4: "west", 5: "east" }, ROUND = ["south", "west", "north", "east"];
/** Sechzehntel im Uhrzeigersinn, 0 schaut nach Süden (so zählen beide Fassungen) */
const pole = n => ({ wall: false, front: ROUND[n >> 2 & 3], turn: n & 3 });
/** Am Mast, das Tuch in diese Richtung gewandt. */
export const poleTo = (dx, dz) => pole(Math.round(Math.atan2(-dx, dz) * 8 / Math.PI) & 15);
/** Wie ein Banner hängt: { wall, front, turn }, oder nichts, wenn dort keines ist. */
export function wayOf({ typeId, permutation }) {
  if (typeId === WALL) return { wall: true, front: FACES[permutation.getState("facing_direction")] ?? "north", turn: 0 };
  if (typeId === POLE) return pole(permutation.getState("ground_sign_direction") ?? 0);
  return OWN.has(typeId) ? { wall: permutation.getState("kaw:wall"), front: permutation.getState("minecraft:cardinal_direction"), turn: permutation.getState("kaw:turn") } : undefined;
}
export const bannerAt = (name, { wall = false, front = "north", turn = 0 } = {}) =>
  BlockPermutation.resolve(`${S}${name}_banner`, { "kaw:wall": wall, "kaw:turn": turn, "minecraft:cardinal_direction": front });
export function rehang(block, name) {
  const way = wayOf(block);
  if (way && armsOf(block.typeId) !== name) block.setPermutation(bannerAt(name, way));
  return !!way;
}

// ------------------------------------------------------------------------------------------------ Aufhängen und Halt
const holds = (block, { wall, front }) => bodied(next(block, wall ? OPPOSITE[upper(front)] : "Down"));
/** Wie er es hinhängt: an die Wand, die er anklickt, oder in den Boden, das Tuch zu ihm gewandt. */
function placed(block, face, player) {
  const front = player ? heading(player) : "South", yaw = (player?.getRotation().y ?? 0) + 180, stand = pole(Math.round(((yaw % 360) + 360) % 360 / 22.5) & 15);
  const walls = [face, OPPOSITE[front], left(front), right(front), front].filter(side => SIDES.includes(side)).map(side => ({ wall: true, front: lower(side), turn: 0 }));
  return (face === "Up" ? [stand, ...walls] : [...walls, stand]).find(way => holds(block, way));
}
brick(`${S}realm_banner`, {
  beforeOnPlayerPlace(event) {
    const way = placed(event.block, event.face, event.player);
    if (way) event.permutationToPlace = bannerAt(armsOf(event.permutationToPlace.type.id), way);
    else event.cancel = true;
  },
  onNeighborChanged({ block }) {
    if (!holds(block, wayOf(block))) drop(block);
  },
});

// ------------------------------------------------------------------------------------------------ Bauwerke, die schon standen
/** Wappen -> sein Banner, wie es bis Fassung 1.0.14 aussah (eine Raute in seinen Farben), als Gegenstand */
const olds = new Map();
/**
 * Hängt hier noch das Banner, das wir in einer früheren Fassung mit diesem Wappen aufgehängt haben? Welche Muster ein Banner trägt, sagt das Spiel nicht, aber zwei gleiche ließen sich
 * stapeln. Das Vergleichsstück (tools/kaw/banners.py: ein Stein, darauf das alte Banner) steht dafür einmal, noch im selben Tick wieder fort, in der Luft über `above`.
 */
export function isOld(block, name, above = block.location) {
  if (block.typeId !== WALL && block.typeId !== POLE) return false;
  if (!olds.has(name)) {
    const { dimension } = block, free = p => look(dimension, p)?.isAir, x = Math.floor(above.x), z = Math.floor(above.z);
    let y = Math.min(dimension.heightRange.max - 3, Math.floor(above.y) + 40);
    while (y > above.y + 2 && !(free({ x, y, z }) && free({ x, y: y + 1, z }))) y--;
    if (y <= above.y + 2) return false;
    world.structureManager.place(`kaw:war/old_${name}`, dimension, { x, y, z }, { includeEntities: false });
    olds.set(name, look(dimension, { x, y: y + 1, z }).getItemStack(1, true));
    for (const up of [1, 0]) look(dimension, { x, y: y + up, z }).setType("minecraft:air");
  }
  const old = olds.get(name);
  return !!old && !!block.getItemStack(1, true)?.isStackableWith(old);
}
const HUNG = ["realm_castle", "realm_tower", "robber_castle"], NEAR = 112;
/**
 * Tauscht an einem Bauwerk die Banner von Minecraft gegen die mit dem richtigen Wappen (eine eroberte Burg trägt das des Spielers): nur an den Stellen des Bauplans, und nur wo noch genau
 * das alte hängt – was ein Spieler dort aufgehängt hat, bleibt. Fehlt ein Stück der Gegend, wird es beim nächsten Mal.
 */
export function* refresh(place) {
  const { dimension, kind } = place, taken = kind === "realm_castle" && isConquered(place.entry.r);
  let whole = true;
  for (const { block: mark, x, y, z } of place.marks()) {
    const name = armsOf(S + mark);
    if (!name) continue;
    const block = look(dimension, { x, y, z });
    if (!block) whole = false;
    else if (isOld(block, name) || taken && isOld(block, "army")) rehang(block, taken ? "army" : name);
    yield;
  }
  if (whole) {
    place.data.arms = 1;
    place.save();
  }
}
const busy = new Set();
every(60, () => {
  for (const player of everyone()) {
    if (player.dimension.id !== "minecraft:overworld") continue;
    for (const place of placesNear(player.dimension, player.location, NEAR)) {
      if (!HUNG.includes(place.kind) || place.data.arms || busy.has(place.id)) continue;
      busy.add(place.id);
      job((function* () {
        try {
          yield* refresh(place);
        } finally {
          busy.delete(place.id);
        }
      })(), "Banner der Reiche");
    }
  }
}, "Banner der Reiche");
