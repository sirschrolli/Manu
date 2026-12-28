// Beute: Was in den Truhen liegt, hängt an der Art und an der Ebene (je tiefer, desto besser). Es trägt eine Zeile „Dungeonbeute“, bis man lebend
// hinauskommt – wer im Dungeon stirbt, verliert sie ganz und vom Mitgebrachten die Hälfte.
//
// Truhen sind karg (Java: loot/LeanLootModifier): Von dem, was die Tabelle hergibt, fällt ein Teil weg, der Rest schrumpft. Milder wird das mit jeder Ebene,
// mit jeder Stufe Manuels und mit dem Glück dessen, der die Truhe als Erster öffnet.
import { world } from "@minecraft/server";
import { announce, luckyFind, secondRoll, share } from "../craft/treasure.js";
import { LEAN, NEEDED, PRECIOUS } from "../data/loot.js";
import { report } from "../core/time.js";
import { t } from "../core/text.js";
import { DungeonPlan_Kind as Kind } from "./generated/plan.js";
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

/** Legt Stücke an zufällige freie Plätze eines Behälters. */
export function scatter(container, stacks) {
  const free = [];
  for (let i = 0; i < container.size; i++) if (!container.getItem(i)) free.push(i);
  for (const stack of stacks) {
    if (!free.length) return;
    container.setItem(free.splice(Math.floor(Math.random() * free.length), 1)[0], stack);
  }
}

/** Zieht einmal aus einer Truhentabelle, noch ohne Kargheit: `kind` dungeon_room, dungeon_treasure, dungeon_secret, dungeon_vault oder dungeon_locked. */
export function draw(kind, theme, floor) {
  const manager = world.getLootTableManager(), depth = Math.max(0, Math.min(6, floor));
  const table = manager.getLootTable(`chests/site/${kind}/${theme}_${depth}`) ?? manager.getLootTable(`chests/site/${kind}/${depth}`);
  if (!table) return void report("Beute", `chests/site/${kind}/${theme}_${depth} fehlt`) ?? [];
  return manager.generateLootFromTable(table) ?? [];
}

/** So wahrscheinlich ist je Stufe Manuels ein weiterer Griff in jede Truhe; so viel milder ist die Kargheit je Stufe und je Ebene unter der obersten. */
const EXTRA = 0.4, MILD = 0.08, DEEPER = 0.1;
/** Der Endschatz und die verschlossenen Truhen: Sie sind nie karg, und auch Glück macht sie nicht voller. */
const EARNED = new Set(["dungeon_vault", "dungeon_locked"]);
const LUCKY_FIND = "gameplay/lucky_find";
const needed = stack => NEEDED.has(stack.typeId);
/** Ein Griff mehr bringt nichts, was man für den Fortgang braucht, und keinen Schatz der Dungeons. */
const again = (...table) => draw(...table).filter(stack => !needed(stack));
/** Was die Tabelle hergibt, dazu Manuels Zugaben. */
function pulls(kind, theme, floor, stage) {
  const out = draw(kind, theme, floor);
  for (let i = 0; i < stage; i++) if (Math.random() < EXTRA) out.push(...again(kind, theme, floor));
  return out;
}
const mildness = (stage, floor, power = 0) => Math.min(1, share(power) + DEEPER * Math.max(0, floor) + MILD * stage);
/** Wie wahrscheinlich dieser Stapel wegfällt, und welcher Teil der übrigen bleibt. */
const lost = (stack, mild) => (needed(stack) ? 0 : (PRECIOUS.has(stack.typeId) ? LEAN.precious : LEAN.drop) * (1 - mild));
const kept = mild => LEAN.keep + (1 - LEAN.keep) * mild;
function shrink(stack, mild) {
  if (stack.amount > 1 && !needed(stack)) stack.amount = Math.max(1, Math.round(stack.amount * kept(mild)));
  return stack;
}
const finds = () => world.getLootTableManager().generateLootFromTable(world.getLootTableManager().getLootTable(LUCKY_FIND)) ?? [];

/** Was eine Truhe dieses Dungeons ({ theme, mastery }) hergibt. `power`: das Glück dessen, der sie öffnet; `tell(zweiter Griff?, Glücksfund?)`: hatte er welches. */
export function contents({ theme, mastery }, kind, floor, power = 0, tell = undefined) {
  const all = pulls(kind, theme, floor, mastery);
  if (EARNED.has(kind) || !all.length) return all.map(mark);
  const before = all.length;
  if (Math.random() < secondRoll(power)) all.push(...again(kind, theme, floor));
  const second = all.length > before, mild = mildness(mastery, floor, power);
  const out = all.filter(stack => Math.random() >= lost(stack, mild)).map(stack => shrink(stack, mild));
  // Ganz leer bleibt keine: Das Bescheidenste bleibt, und zwar nur eines
  if (!out.length) {
    const least = all.find(stack => !PRECIOUS.has(stack.typeId)) ?? all[0];
    least.amount = 1;
    out.push(least);
  }
  const extra = Math.random() < luckyFind(power) ? finds() : [];
  if (second || extra.length) tell?.(second, extra.length > 0);
  return [...out, ...extra].map(mark);
}

/**
 * Was das Glück beim ersten Öffnen dazugibt: Gefüllt wurde die Truhe schon, als ihr Raum entstand, und da wusste noch niemand, wer sie öffnet. Weniger wäre
 * weggefallen und weniger geschrumpft, mitunter gibt es einen zweiten Griff und einen Glücksfund.
 */
export function bless({ theme, mastery }, kind, floor, container, power, tell) {
  if (power <= 0 || EARNED.has(kind)) return;
  const was = mildness(mastery, floor), mild = mildness(mastery, floor, power), more = kept(mild) / kept(was) - 1;
  // (gerechnet wird je Sorte, denn die Stapel liegen geteilt; was es nur einmal gibt, war nie mehr)
  const sorts = new Map(), extra = [];
  for (let i = 0; i < container.size; i++) {
    const stack = container.getItem(i);
    if (!stack || stack.maxAmount < 2 || needed(stack)) continue;
    const sort = sorts.get(stack.typeId) ?? { stack, sum: 0 };
    sort.sum += stack.amount;
    sorts.set(stack.typeId, sort);
  }
  for (const { stack, sum } of sorts.values()) {
    const amount = sum > 1 ? Math.floor(sum * more + Math.random()) : 0;
    if (!amount) continue;
    stack.amount = Math.min(stack.maxAmount, amount);
    extra.push(stack);
  }
  const spared = pulls(kind, theme, floor, mastery).filter(stack => Math.random() < lost(stack, was) - lost(stack, mild));
  const second = Math.random() < secondRoll(power) ? again(kind, theme, floor) : [], found = Math.random() < luckyFind(power) ? finds() : [];
  spared.push(...second.filter(stack => Math.random() >= lost(stack, mild)));
  add(container, [...extra, ...spared.map(stack => shrink(stack, mild)), ...found].map(mark));
  if (second.length || found.length) tell?.(second.length > 0, found.length > 0);
}
/** Sagt dem Finder, dass ihm das Glück hold war. `at`: die Ecke des Blocks (oder wo die Beute fiel). */
export const lucky = (player, dimension, at) => (second, found) => announce(player, dimension, { x: at.x + 0.5, y: at.y + 1.2, z: at.z + 0.5 }, second, found);

const shuffled = list => {
  for (let i = list.length - 1; i > 0; i--) {
    const k = Math.floor(Math.random() * (i + 1));
    [list[i], list[k]] = [list[k], list[i]];
  }
  return list;
};
/**
 * Verteilt Beute auf die freien Plätze einer Truhe. Wie in jeder Truhe des Spiels liegen größere Stapel dabei geteilt, solange Platz ist; passt nicht alles
 * hinein (der Endschatz auf Manuels Stufen), trifft es wie dort den Zufall, was fehlt.
 */
export function fill(container, stacks) {
  const free = container.emptySlotsCount, whole = stacks.filter(stack => stack.amount < 2), large = stacks.filter(stack => stack.amount > 1);
  while (large.length && whole.length + large.length < free) {
    const stack = large.splice(Math.floor(Math.random() * large.length), 1)[0], part = stack.clone();
    part.amount = 1 + Math.floor(Math.random() * Math.floor(stack.amount / 2));
    stack.amount -= part.amount;
    for (const piece of [stack, part]) (piece.amount > 1 && Math.random() < 0.5 ? large : whole).push(piece);
  }
  scatter(container, shuffled([...whole, ...large]));
}
/** Schiebt zwei gleiche Stapel zusammen, damit ein Platz frei wird; falsch, wenn es keine gibt. */
function close(container) {
  const kept = [];
  for (let i = 0; i < container.size; i++) {
    const stack = container.getItem(i);
    if (!stack) continue;
    const twin = kept.find(([, other]) => other.amount + stack.amount <= other.maxAmount && other.isStackableWith(stack));
    if (!twin) {
      kept.push([i, stack]);
      continue;
    }
    twin[1].amount += stack.amount;
    container.setItem(...twin);
    container.setItem(i);
    return true;
  }
  return false;
}
/** Legt noch etwas in eine schon gefüllte Truhe: zu Gleichem und auf freie Plätze; ist sie voll, rücken gleiche Stapel zusammen. */
export function add(container, stacks) {
  for (const stack of stacks) {
    let rest = container.addItem(stack);
    while (rest && close(container)) rest = container.addItem(rest);
  }
}

const key = ({ x, y, z }) => `${x} ${y} ${z}`;
const HOARD = new Map([[Kind.TREASURE, "dungeon_treasure"], [Kind.ALTAR, "dungeon_treasure"], [Kind.SECRET, "dungeon_secret"], [Kind.MIRROR, "dungeon_secret"], [Kind.VAULT, "dungeon_vault"]]);
const usual = room => HOARD.get(room?.kind) ?? "dungeon_room";
/** Aus welcher Tabelle die Truhe an diesem Ort zieht: Meist verrät es ihr Raum, sonst steht es beim Dungeon (die hinter dem Drehregal einer Bibliothek, die auf einer Empore). */
export const tableAt = (dungeon, room, at) => dungeon.data.loot?.[key(at)] ?? usual(room);
/** Merkt sich, dass in dieser Truhe etwas anderes liegt als in ihrem Raum sonst. */
export function holds(dungeon, at, kind) {
  (dungeon.data.loot ??= {})[key(at)] = kind;
  dungeon.save();
}

/** Füllt eine frisch gesetzte Truhe. `chest`: { at, loot }. */
export function fillChest(dungeon, room, { at, loot }) {
  const container = dungeon.dimension.getBlock(at)?.getComponent("minecraft:inventory")?.container;
  if (!container) return report("Truhe", `keine Truhe bei ${at.x} ${at.y} ${at.z} (${room})`);
  if (loot !== usual(room)) (dungeon.data.loot ??= {})[key(at)] = loot;
  fill(container, contents(dungeon, loot, room.floor));
}

/** Ein fester Zufall aus dem Ort (für alles, was je Truhe entschieden wird und bleiben soll). */
export const fate = (at, many) => floorMod(at.x * 73428767 ^ at.y * 9122271 ^ at.z * 438289, many);
