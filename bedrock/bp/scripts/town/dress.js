// Derselbe Entwurf in den Baustoffen einer anderen Gegend: die Herberge eines Dorfs (villageinn.js) sieht aus wie die Häuser ringsum. `b.plan` heißt dann
// „stil:village_clay“; Form, Betten und Gästebuch bleiben, nur die Wände, der Sockel, das Dach und die Fenster wechseln.
import { BlockPermutation } from "@minecraft/server";
import { plan, styles } from "./plans.js";

const M = "minecraft:", K = "kingdomsatwar:";
/** Ein ganzes Dach (Ziegel, Treppe, Stufe) gegen ein anderes. */
const roof = (from, to) => ["s", "_stairs", "_slab"].map(end => [`${K}${from}${end}`, `${K}${to}${end}`]);
const each = (names, to) => names.map(name => [name, to]);
/** Bauweise -> { designs: welche Entwürfe passen, swap: Block -> Ersatz; [Ersatz]: ohne die Zustände des alten } */
const DRESS = {
  // Blockhaus aus Fichtenstämmen auf Feldstein, Schieferdach
  village_nordic: { designs: [1], swap: new Map([
    ...each([`${K}timber_frame`, `${K}timber_frame_cross`, `${K}timber_frame_diagonal`], [`${M}spruce_log`]),
    ...each([`${K}medieval_stone`, `${M}stone_bricks`, `${M}andesite`], `${K}rough_fieldstone`), ...each([`${K}weathered_stone_bricks`, `${M}cracked_stone_bricks`], `${K}mossy_wall_stones`),
    ...each([`${K}medieval_stone_stairs`, `${K}weathered_stone_brick_stairs`], `${K}rough_fieldstone_stairs`),
    ...roof("brown_roof_tile", "dark_slate_shingle"), [`${K}leaded_glass_pane`, [`${M}glass_pane`]], [`${M}dark_oak_trapdoor`, `${M}spruce_trapdoor`]]) },
  // Lehmputz auf behauenem Sandstein, helle Ziegel
  village_clay: { designs: [2], swap: new Map([
    ...each([`${K}limestone_bricks`, `${K}rough_fieldstone`, `${K}medieval_stone`, `${K}mossy_wall_stones`], `${K}hewn_sandstone`), ...each([`${K}limestone_brick_stairs`, `${K}medieval_stone_stairs`], `${K}hewn_sandstone_stairs`),
    [`${M}cobblestone`, `${M}cut_sandstone`], [`${M}stone`, `${M}sandstone`], [`${M}stone_stairs`, `${M}sandstone_stairs`], [`${M}moss_block`, `${M}sandstone`], [`${M}oak_leaves`, `${M}acacia_leaves`],
    ...roof("red_roof_tile", "light_roof_tile"), [`${K}leaded_glass_pane`, [`${M}glass_pane`]]]) },
  // Holzhaus mit Schindeln auf bemoostem Feldstein
  village_stilt: { designs: [1], swap: new Map([
    ...each([`${K}timber_frame`, `${K}timber_frame_cross`, `${K}timber_frame_diagonal`], [`${M}mangrove_planks`]),
    ...each([`${K}medieval_stone`, `${M}stone_bricks`, `${M}andesite`], `${K}rough_fieldstone`), ...each([`${K}weathered_stone_bricks`, `${M}cracked_stone_bricks`, `${M}cobblestone`], `${K}mossy_wall_stones`),
    ...each([`${K}medieval_stone_stairs`, `${K}weathered_stone_brick_stairs`], `${K}rough_fieldstone_stairs`),
    ...roof("brown_roof_tile", "wooden_shingle"), [`${K}leaded_glass_pane`, [`${M}glass_pane`]], [`${M}dark_oak_trapdoor`, `${M}mangrove_trapdoor`]]) },
};
/** Die Entwürfe, die zu dieser Bauweise passen (sonst alle), und der Name des Plans. */
export const dressOf = (kind, designs) => (DRESS[kind] ? { designs: DRESS[kind].designs, plan: `stil:${kind}` } : { designs, plan: undefined });

const done = new Map();
styles.find = (type, d, kind) => {
  const key = `${type}/${d}/${kind}`, { swap } = DRESS[kind] ?? {};
  if (!swap) return plan(type, d);
  let found = done.get(key);
  if (!found) {
    const own = plan(type, d), pieces = new Map(), other = swap.get(own.base.type.id);
    const dress = piece => {
      const to = swap.get(piece.id);
      if (!to) return piece;
      const bare = Array.isArray(to);
      return Object.assign(Object.create(Object.getPrototypeOf(piece)), piece, { id: bare ? to[0] : to, states: bare ? [""] : piece.states, turned: [], special: undefined });
    };
    done.set(key, (found = { ...own, base: other ? BlockPermutation.resolve([other].flat()[0]) : own.base, piece(i) {
      const piece = own.piece(i);
      if (!pieces.has(piece)) pieces.set(piece, dress(piece));
      return pieces.get(piece);
    } }));
  }
  return found;
};
