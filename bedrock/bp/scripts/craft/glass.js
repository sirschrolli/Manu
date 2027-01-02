// Glasbläsertisch: aus bis zu vier Glasscheiben und zwei Farbstoffen (Grund und Motiv) werden bunte Fenster. In der Beschreibung steht, in welchen
// Farben ein Fenster gemacht ist; beim Setzen bekommt der Block sie, beim Abbauen kommt dasselbe Fenster wieder heraus. Regeln: Java glass/*.
import { ItemStack, system, world } from "@minecraft/server";
import { BATCH, PATTERNS } from "../data/recipes_glass.js";
import { pictured } from "../core/board.js";
import { emit } from "../core/bus.js";
import { particle, sound } from "../core/fx.js";
import { iconOf } from "../core/icons.js";
import { list } from "../core/menu.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { rand } from "../core/vec.js";
import { consume, countOf, creative, give, plan } from "./bag.js";
import { colorName, dyeItem, DYES } from "./dyes.js";
import { showGlass } from "./glass_board.js";
import { mark } from "./marks.js";
import { spotOn, station, watched } from "./station.js";

export const GLASS = ["minecraft:glass_pane", "kingdomsatwar:leaded_glass_pane"];
const WINDOW = "kingdomsatwar:stained_window";
const itemOf = pattern => (pattern === "rose" ? WINDOW : `kingdomsatwar:window_${pattern}`);
export const patternOf = id => (id === WINDOW ? "rose" : /^kingdomsatwar:window_(\w+)$/.exec(id)?.[1]);
export const windowName = pattern => t(`block.kingdomsatwar.stained_window.${pattern}`);

export function windowStack(pattern, ground, figure, count = 1) {
  const stack = new ItemStack(itemOf(pattern), count);
  stack.setLore([join("§7", t("kaw.window.colors", colorName(ground), colorName(figure)))]);
  return stack;
}
/** { pattern, ground, figure } eines Fensters in der Hand (ohne Angabe die üblichen Farben des Musters). */
export function windowOf(stack) {
  const pattern = patternOf(stack?.typeId ?? ""), usual = PATTERNS.find(p => p.id === pattern);
  if (!usual) return undefined;
  const colors = mark(stack, /^kaw\.window\.colors$/)?.args.map(key => key.replace("kaw.color.", ""));
  return { pattern, ground: DYES[colors?.[0]] === undefined ? usual.ground : colors[0], figure: DYES[colors?.[1]] === undefined ? usual.figure : colors[1] };
}

const panes = (player, types = GLASS) => (creative(player) ? BATCH : Math.min(BATCH, countOf(player, stack => types.includes(stack.typeId))));
const dyesOf = player => Object.keys(DYES).filter(color => creative(player) || countOf(player, stack => stack.typeId === dyeItem(color)));

/** Mit Maus oder Controller das Fenster aus Java, sonst Listen. */
function open(player, block) {
  if (pictured(player)) return showGlass(player, block);
  const glass = panes(player), colors = dyesOf(player);
  return list(player, {
    title: t("container.kingdomsatwar.glass_bench"), body: lines(t("kaw.glass.how"), "", join(glass ? "§a" : "§c", t("kaw.glass.panes", glass)), join(colors.length ? "§a" : "§c", t("kaw.glass.dyes", colors.length))),
    entries: PATTERNS.map(p => ({ text: windowName(p.id), icon: `textures/kaw/item/window_${p.id}`, run: () => (glass && colors.length ? chooseGround(player, block, p.id) : actionbar(player, "§c", t(glass ? "kaw.glass.no_dye" : "kaw.glass.no_glass"))) })),
  });
}
const chooseGround = (player, block, pattern) => list(player, {
  title: windowName(pattern), picture: `textures/kaw/item/window_${pattern}`, body: t("gui.kingdomsatwar.glass_bench.ground"),
  entries: [...dyesOf(player).map(ground => ({ text: colorName(ground), icon: iconOf(dyeItem(ground)), run: () => chooseFigure(player, block, pattern, ground) })), { text: t("kaw.menu.back"), run: () => open(player, block) }],
});
const chooseFigure = (player, block, pattern, ground) => list(player, {
  title: windowName(pattern), picture: `textures/kaw/item/window_${pattern}`, body: lines(join(t("gui.kingdomsatwar.glass_bench.ground"), ": ", colorName(ground)), t("gui.kingdomsatwar.glass_bench.figure")),
  entries: [...dyesOf(player).map(figure => ({ text: colorName(figure), icon: iconOf(dyeItem(figure)), run: () => {
    const { ok, text } = blow(player, block, pattern, ground, figure);
    actionbar(player, ok ? "§a" : "§c", text);
  } })), { text: t("kaw.menu.back"), run: () => chooseGround(player, block, pattern) }],
});

/** Bläst bis zu vier Fenster aus Scheiben dieser Arten und sagt, was daraus wurde: { ok, text }. */
export function blow(player, block, pattern, ground, figure, types = GLASS) {
  const count = panes(player, types);
  if (!count) return { ok: false, text: t("kaw.glass.no_glass") };
  if (!creative(player)) {
    const takes = plan(player, [{ items: types, count }, { items: [dyeItem(ground)], count: 1 }, { items: [dyeItem(figure)], count: 1 }]);
    if (!takes) return { ok: false, text: t("kaw.glass.no_dye") };
    consume(player, takes);
  }
  give(player, windowStack(pattern, ground, figure, count));
  sound(block.dimension, "block.glass.place", block.center(), { volume: 0.8, pitch: 1.4 });
  emit("glass_blown", { player, pattern, count });
  return { ok: true, text: t("kaw.glass.done", count, windowName(pattern)) };
}
station("glass_bench", {
  use: ({ player, block }) => soon(() => open(player, block), "Glasbläser"),
  /** Im Ofenloch züngelt das Feuer, aus dem Schornstein steigt Rauch. */
  tick({ block }) {
    if (!watched(block)) return;
    particle(block.dimension, "small_flame", spotOn(block, rand(6, 10), rand(2.5, 4), 0.6), { motion: { x: 0, y: 0.004, z: 0 } });
    for (let i = 0; i < 2; i++) particle(block.dimension, "smoke", spotOn(block, rand(12, 14), 19.5 + i * 2, rand(12, 14)), { motion: { x: 0, y: 0.03, z: 0 } });
    if (Math.random() < 0.12) sound(block.dimension, "block.furnace.fire_crackle", block.center(), { volume: 0.6, pitch: rand(0.9, 1.1) });
  },
});

// ------------------------------------------------------------------------------------------- Setzen und Abbauen
/** Spieler -> welches Fenster er gerade in der Hand hatte, als er baute */
const holding = new Map();
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Fenster", ({ player, itemStack }) => {
  if (itemStack && patternOf(itemStack.typeId)) holding.set(player.id, { ...windowOf(itemStack), at: system.currentTick });
}));
world.afterEvents.playerPlaceBlock.subscribe(guard("Fenster setzen", ({ player, block }) => {
  const made = holding.get(player.id);
  if (block.typeId !== WINDOW || !made || system.currentTick - made.at > 5) return;
  const view = player.getViewDirection();
  let next = block.permutation;
  for (const [name, value] of [["pattern", made.pattern], ["ground", made.ground], ["figure", made.figure], ["axis", Math.abs(view.z) > Math.abs(view.x) ? "x" : "z"]]) next = next.withState(`kaw:${name}`, value);
  block.setPermutation(next);
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => holding.delete(playerId));
station("stained_window", {
  broken({ player, permutation, at, dimension }) {
    if (creative(player)) return;
    const state = name => permutation.getState(`kaw:${name}`);
    dimension.spawnItem(windowStack(state("pattern"), state("ground"), state("figure")), { x: at.x + 0.5, y: at.y + 0.4, z: at.z + 0.5 });
  },
});
