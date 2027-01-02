// Für Proben: eine lange Halle, wie ein Spieler sie bauen könnte – 44 × 9 Blöcke, also eine Großbaustelle aus drei Abschnitten. Genau an ihren Grenzen hängt
// eine Fackel an der Wand des Nachbarn, steht ein Bett quer darüber und reicht ein Becken voll Wasser hinüber.
import { BlockPermutation } from "@minecraft/server";
import { answers } from "./probe.js";
import { planOf, spot, stands } from "../../town/plans.js";
import { plansOf, survey } from "../../town/architect.js";

export const LONG = 44, DEEP = 9;

/** Stellt die Halle hin (Mitte der Grundfläche bei `at`, Tür nach Norden) und vermisst sie; gibt die Kennung des Plans. */
export async function hall(me, dimension, at, wait) {
  const x0 = at.x - 21, z0 = at.z - 4, set = (x, y, z, id, states) => dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z }).setPermutation(BlockPermutation.resolve(`minecraft:${id}`, states));
  dimension.runCommand(`fill ${x0} ${at.y} ${z0} ${x0 + LONG - 1} ${at.y + 3} ${z0 + DEEP - 1} stone_bricks hollow`);
  dimension.runCommand(`fill ${x0} ${at.y + 4} ${z0} ${x0 + LONG - 1} ${at.y + 4} ${z0 + DEEP - 1} spruce_planks`);
  dimension.runCommand(`fill ${x0 + 1} ${at.y} ${z0 + 1} ${x0 + LONG - 2} ${at.y} ${z0 + DEEP - 2} oak_planks`);
  dimension.runCommand(`fill ${x0 + 1} ${at.y + 3} ${z0 + 1} ${x0 + LONG - 2} ${at.y + 3} ${z0 + DEEP - 2} air`);
  for (const upper of [false, true]) set(0, 1 + upper, -4, "wooden_door", { "minecraft:cardinal_direction": "north", upper_block_bit: upper });
  // (Abschnitte beginnen im Plan bei x = −21, −5 und 11)
  for (const x of [-5, 11]) for (let y = 1; y < 4; y++) set(x, y, 2, "stone_bricks");
  set(-6, 2, 2, "torch", { torch_facing_direction: "east" });
  set(10, 2, 2, "torch", { torch_facing_direction: "east" });
  dimension.runCommand(`setblock ${at.x + 10} ${at.y + 1} ${at.z - 2} bed ["direction"=3,"head_piece_bit"=false]`);
  dimension.runCommand(`setblock ${at.x + 11} ${at.y + 1} ${at.z - 2} bed ["direction"=3,"head_piece_bit"=true]`);
  dimension.runCommand(`fill ${at.x - 9} ${at.y + 1} ${at.z - 1} ${at.x - 2} ${at.y + 1} ${at.z + 1} stone_bricks`);
  dimension.runCommand(`fill ${at.x - 8} ${at.y + 1} ${at.z} ${at.x - 3} ${at.y + 1} ${at.z} water`);
  set(-6, 3, -2, "lantern", { hanging: true });
  await wait(10);
  answers(me, ["architect.save", ["Halle"]]);                              // (Vorderseite Norden, Bodenlinie null: So findet es das Fenster von selbst)
  await survey(me, dimension, { x: x0, y: at.y, z: z0 }, { x: x0 + LONG - 1, y: at.y + 4, z: z0 + DEEP - 1 });
  return plansOf(me.id)[0]?.[0];
}

/** Was an einem Bau nicht nach Plan steht, Abschnitt für Abschnitt. */
export function wrongIn(dimension, b, most = Infinity) {
  const { parts } = planOf(b), out = [];
  for (const part of parts) {
    const p = part.sheet();
    for (let i = 0; i < p.n && out.length < most; i++) {
      const at = spot(b, [p.x[i], p.y[i], p.z[i]]), block = dimension.getBlock(at), piece = p.piece(i);
      if (block && !stands(block, piece, b.r)) out.push(`${piece.id} ist ${block.typeId} bei ${p.x[i]} ${p.y[i]} ${p.z[i]}`);
    }
  }
  return out;
}
/** Räumt den Platz ringsum. */
export function sweep(dimension, at, r = 26, high = 8) {
  for (let y = at.y; y < at.y + high; y += 4) for (const [x0, x1] of [[-r, 0], [1, r]]) dimension.runCommand(`fill ${at.x + x0} ${y} ${at.z - r} ${at.x + x1} ${y + 3} ${at.z + r} air`);
}
