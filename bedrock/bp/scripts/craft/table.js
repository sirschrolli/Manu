// Wie oft Verzauberungen der Mod dabei sind, wo in Java das Spiel sie von selbst auslost: am Zaubertisch, in Truhen, an der Angel. Bedrock lost nur seine eigenen aus;
// was Java dazugelegt hätte, legt craft/enchant.js dazu, und hier steht, wie oft. Die Zahlen sind mit Javas Regeln und den Angaben der Mod (datagen, enchantment/*.json)
// nachgewürfelt, je Kraft 2.500-mal.

/** Am Tisch: Gewicht, und welche Kraft jede Stufe braucht: [Gewicht, wenigstens, je Stufe mehr, höchstens, je Stufe mehr] */
export const TABLE = {
  thunderstrike: [2, 12, 18, 62, 18], venom: [3, 10, 15, 55, 15], steadfast: [4, 8, 10, 38, 10], vitality: [2, 14, 12, 50, 12], owl_eye: [2, 18, 0, 50, 0], leaping: [3, 10, 12, 40, 12], angler: [3, 12, 9, 50, 9],
};
/** Von hundert Stücken dieser Art tragen so viele eine der Mod, für jede Kraft von 1 bis 60. (Eine Axt nimmt am Tisch keine an, in Truhen schon.) */
const SHARE = {
  sword: [0, 0, 0, 0, 0, 0, 0, 0, 0, 12, 14, 19, 21, 20, 20, 22, 21, 22, 22, 23, 23, 24, 24, 26, 25, 26, 28, 28, 28, 30, 32, 31, 31, 32, 34, 35, 34, 37, 38, 39, 40, 41, 46, 45, 45, 47, 48, 48, 51, 52, 53, 52, 52, 51, 52, 54, 53, 56, 58, 59],
  spear: [0, 0, 0, 0, 0, 0, 0, 0, 0, 10, 11, 18, 20, 19, 19, 17, 19, 19, 18, 21, 21, 22, 22, 22, 22, 23, 24, 24, 25, 27, 28, 28, 29, 29, 30, 31, 30, 33, 32, 33, 34, 42, 44, 46, 48, 47, 49, 50, 52, 49, 51, 54, 53, 53, 53, 52, 54, 57, 59, 60],
  chest: [0, 0, 0, 0, 0, 0, 0, 23, 24, 21, 21, 21, 23, 31, 31, 34, 34, 35, 36, 37, 38, 39, 41, 43, 42, 41, 45, 47, 48, 49, 50, 53, 52, 52, 56, 56, 58, 60, 60, 62, 64, 65, 68, 70, 71, 92, 93, 94, 95, 95, 96, 95, 96, 96, 96, 96, 96, 97, 86, 88],
  head: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 13, 13, 14, 16, 15, 17, 16, 18, 18, 18, 19, 19, 21, 20, 22, 23, 22, 23, 24, 25, 26, 27, 27, 28, 38, 39, 42, 45, 73, 75, 77, 79, 80],
  feet: [0, 0, 0, 0, 0, 0, 0, 0, 0, 11, 12, 12, 13, 14, 13, 15, 16, 17, 16, 17, 17, 16, 19, 17, 19, 20, 20, 21, 22, 34, 32, 36, 35, 38, 36, 40, 40, 42, 43, 43, 45, 46, 51, 51, 53, 96, 98, 99, 100, 100, 100, 100],
  fishing_rod: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 54, 55, 58, 36, 36, 37, 38, 41, 41, 40, 41, 42, 43, 44, 43, 45, 47, 48, 48, 49, 49, 51, 52, 52, 56, 54, 57, 59, 58, 60, 60, 61, 66, 63, 67, 67, 69, 70, 69, 69, 69, 71, 70, 70, 72, 72, 72, 73, 74],
  book: [0, 0, 0, 0, 0, 0, 0, 3, 4, 9, 9, 12, 11, 12, 13, 12, 12, 12, 15, 14, 15, 14, 13, 14, 14, 14, 15, 15, 15, 17, 16, 16, 17, 17, 16, 18, 16, 19, 19, 19, 18, 20, 21, 22, 23, 25, 26, 25, 26, 26, 32, 33, 27, 31, 29, 31, 34, 38, 33, 32],
};
const below = (n, random) => Math.floor(random() * n);

/** Wie viele Stufen der Platz verlangt (0 oben, 2 unten), bei so vielen Bücherregalen: die Regel des Spiels. */
export function costOf(seat, shelves, random = Math.random) {
  const some = below(8, random) + 1 + (shelves >> 1) + below(shelves + 1, random);
  return seat === 0 ? Math.max(Math.floor(some / 3), 1) : seat === 1 ? Math.floor(some * 2 / 3) + 1 : Math.max(some, shelves * 2);
}
/** Die Kraft, mit der der Tisch dann auslost: Je williger ein Stück (`worth`), desto mehr. */
export function forceOf(cost, worth, random = Math.random) {
  const more = Math.floor(worth / 4) + 1, whole = cost + 1 + below(more, random) + below(more, random);
  return Math.max(1, Math.round(whole + whole * (random() + random() - 1) * 0.15));
}
/** Die höchste Stufe, die bei dieser Kraft in Frage kommt (0: keine). */
export function levelAt(id, force, max) {
  const [, low, more, high, further] = TABLE[id];
  for (let level = max; level > 0; level--) if (force >= low + more * (level - 1) && force <= high + further * (level - 1)) return level;
  return 0;
}
/** Lost aus, ob bei dieser Kraft eine der Mod dabei ist, und welche: [Kennung, Stufe]. `rules`: { Kennung: höchste Stufe } aller, die auf das Stück passen. */
export function drawn(kind, force, rules, random = Math.random) {
  if (random() * 100 >= (SHARE[kind]?.[Math.min(60, force) - 1] ?? 0)) return undefined;
  const open = Object.entries(rules).map(([id, max]) => [id, levelAt(id, force, max)]).filter(([, level]) => level);
  let left = random() * open.reduce((sum, [id]) => sum + TABLE[id][0], 0);
  return open.find(([id]) => (left -= TABLE[id][0]) < 0);
}

/** Bücherregale rings um den Tisch, zwei Blöcke entfernt und mit Luft dazwischen; mehr als fünfzehn zählen nicht. */
export function shelvesAround(table) {
  let found = 0;
  for (let x = -2; x <= 2; x++) {
    for (let z = -2; z <= 2; z++) {
      if (Math.abs(x) < 2 && Math.abs(z) < 2) continue;
      for (const y of [0, 1]) {
        if (table.offset({ x, y, z })?.typeId === "minecraft:bookshelf" && table.offset({ x: Math.trunc(x / 2), y, z: Math.trunc(z / 2) })?.isAir) found++;
      }
    }
  }
  return Math.min(15, found);
}
const WORTH = { wooden: 15, stone: 5, copper: 13, iron: 14, golden: 22, diamond: 10, netherite: 15 }, WORN = { leather: 15, copper: 8, chainmail: 12, iron: 9, golden: 25, diamond: 10, netherite: 15, turtle: 9 };
/** Wie willig sich ein Stück verzaubern lässt. (Was der Mod gehört, liegt meist zwischen zwölf und sechzehn.) */
export function worthOf(id) {
  const [, metal, part] = /^minecraft:(\w+?)_(sword|axe|spear|helmet|chestplate|leggings|boots)$/.exec(id) ?? [];
  if (metal) return (/sword|axe|spear/.test(part) ? WORTH : WORN)[metal] ?? 10;
  return id.startsWith("kingdomsatwar:") ? 14 : 1;                    // Buch und Angel: kaum
}

/** In Truhen lost Java unter allen, die passen, gleich oft aus: So viele von so vielen sind von der Mod, die Flüche nicht mitgezählt (Merkmal „on_random_loot“). */
export const FOUND = { sword: 2 / 12, spear: 2 / 12, axe: 2 / 11, chest: 2 / 12, head: 1 / 13, feet: 1 / 14, fishing_rod: 1 / 6, book: 8 / 48 };
/** An der Angel hängt manchmal Verzaubertes (Stufe 30): so oft trägt eine Rute den Drillmeister, so oft ist unter den Verzauberungen eines Buchs eine der Mod. */
export const FISHED = { rod: 0.38, book: 0.23 };
