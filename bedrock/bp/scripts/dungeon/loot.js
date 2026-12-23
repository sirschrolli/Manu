// Beute: Was in den Truhen liegt, hängt an der Art und an der Ebene (je tiefer, desto besser). Es trägt eine Zeile „Dungeonbeute“, bis man lebend
// hinauskommt – wer im Dungeon stirbt, verliert sie ganz und vom Mitgebrachten die Hälfte.
import { world } from "@minecraft/server";
import { report } from "../core/time.js";
import { t } from "../core/text.js";
import { DungeonBane } from "./generated/bane.js";
import { floorMod } from "./java.js";

const MARK = "tooltip.kingdomsatwar.dungeon_loot";
const LINE = { ...t(MARK) };
const isMark = line => line?.translate === MARK || (line?.rawtext?.length === 1 && isMark(line.rawtext[0]));

export const marked = stack => !!stack && (stack.getRawLore() ?? []).some(isMark);
/** Zeichnet einen Gegenstand (oder einen Platz) als Beute. */
export function mark(stack) {
  if (!stack || marked(stack)) return stack;
  stack.setLore([...(stack.getRawLore() ?? []), LINE]);
  return stack;
}
export function unmark(stack) {
  if (!marked(stack)) return false;
  stack.setLore(stack.getRawLore().filter(line => !isMark(line)));
  return true;
}

/** Zieht einmal aus einer Truhentabelle: `kind` dungeon_room, dungeon_treasure, dungeon_secret, dungeon_vault oder dungeon_locked. */
export function draw(kind, theme, floor) {
  const manager = world.getLootTableManager(), depth = Math.max(0, Math.min(6, floor));
  const table = manager.getLootTable(`chests/site/${kind}/${theme}_${depth}`) ?? manager.getLootTable(`chests/site/${kind}/${depth}`);
  if (!table) return void report("Beute", `chests/site/${kind}/${theme}_${depth} fehlt`) ?? [];
  return manager.generateLootFromTable(table) ?? [];
}

/** Legt Stücke an zufällige freie Plätze eines Behälters. */
export function scatter(container, stacks) {
  const free = [];
  for (let i = 0; i < container.size; i++) if (!container.getItem(i)) free.push(i);
  for (const stack of stacks) {
    if (!free.length) return;
    container.setItem(free.splice(Math.floor(Math.random() * free.length), 1)[0], stack);
  }
}

/** So wahrscheinlich ist je Stufe Manuels ein weiterer Griff in jede Truhe. */
const EXTRA = 0.4;
/** Was eine Truhe dieses Dungeons hergibt: ihre Tabelle, dazu Manuels Zugaben und das Glück. */
export function contents(dungeon, kind, floor) {
  const out = draw(kind, dungeon.theme, floor);
  let more = 0;
  for (let i = 0; i < dungeon.mastery; i++) if (Math.random() < EXTRA) more++;
  if (dungeon.has(DungeonBane.LUCKY)) more++;
  for (let i = 0; i < more; i++) out.push(...draw(kind, dungeon.theme, floor).slice(0, 2));
  return out.map(mark);
}

/** Füllt eine frisch gesetzte Truhe. `chest`: { at, loot }. */
export function fillChest(dungeon, room, { at, loot }) {
  const container = dungeon.dimension.getBlock(at)?.getComponent("minecraft:inventory")?.container;
  if (!container) return report("Truhe", `keine Truhe bei ${at.x} ${at.y} ${at.z} (${room})`);
  scatter(container, contents(dungeon, loot, room.floor));
}

/** Ein fester Zufall aus dem Ort (für alles, was je Truhe entschieden wird und bleiben soll). */
export const fate = (at, many) => floorMod(at.x * 73428767 ^ at.y * 9122271 ^ at.z * 438289, many);
