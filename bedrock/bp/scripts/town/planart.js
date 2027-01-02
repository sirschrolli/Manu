// Ansicht und Grundriss eigener Baupläne auf Blaupausen-Papier, wie in Java (architect/PlanScan: top und front, client/architect/PlanTextures): von vorn der vorderste Block jeder Säule,
// je weiter hinten, desto dunkler; von oben ein Schnitt in Augenhöhe, Mauern hell, der Fußboden dunkel. Ein Formular kann kein Bild zeigen, das erst im Spiel entsteht: Also ist es ein
// Text aus Bildzeichen (tools/kaw/landmap.py, Seite ED), jedes zwei Felder übereinander. Java malt beide Bilder spiegelverkehrt (rechts liegt dort, was von vorn gesehen links ist);
// hier stimmt die Seite. Gemalt wird jedes Bild nur einmal, nebenher, und dann in der Welt aufgehoben.
import { world } from "@minecraft/server";
import { read, write } from "../core/store.js";
import { INKS, PLAN, TINT } from "../data/land_glyphs.js";
import { work } from "../world/pace.js";

/** So viele Felder hat ein Blatt, so viele liegen zwischen beiden. */
export const WIDE = 26, HIGH = 34, GAP = 2;
/** Helligkeit der Kartenfarben: ganz vorn, ein Stück dahinter, tief drin, ganz hinten */
const LIGHT = [1, 220 / 255, 180 / 255, 135 / 255], NONE = "";
const keyOf = id => `kaw:plan_art:${id}`;

const DYES = { white: "eee", light_gray: "999", gray: "445", black: "222", red: "a32", orange: "d73", yellow: "eb3", lime: "7b2", green: "562", cyan: "188", light_blue: "5ad", blue: "34a", purple: "73a", magenta: "b4b", pink: "e8a", brown: "753" };
/** Blöcke von Minecraft -> Farbe; das Erste, das passt, gilt. Eigene Blöcke stehen in TINT, und wer neu vermessen wird, bringt die Kartenfarbe des Spiels selbst mit. */
const LOOKS = [
  [/^(glass|glass_pane|air|.*torch|ladder|lever|.*rail|.*button|trip_?wire.*|iron_bars|flower_pot|.*chain|redstone_wire|.*repeater|.*comparator|end_rod)$/, NONE],
  [/pale_oak|birch.*(log|wood)/, "ddd"], [/dark_oak/, "432"], [/mangrove/, "733"], [/cherry/, "daa"], [/acacia/, "a53"], [/jungle/, "a75"], [/birch|bamboo/, "cb7"], [/crimson/, "624"], [/warped/, "277"],
  [/spruce/, "753"], [/oak|barrel|crafting|bookshelf|chest|lectern|loom|composter|cartography|fletching|beehive/, "a85"],
  [/red_sand/, "b62"], [/sandstone|sand|end_stone|end_brick/, "db9"], [/red_nether/, "411"], [/nether_brick/, "323"], [/netherrack|nether_wart/, "622"], [/mud_brick|dirt|mud|podzol|farmland|path/, "875"],
  [/quartz|diorite|calcite|snow|iron_block|bone_block|sea_lantern/, "eed"], [/blackstone|basalt|coal_block|obsidian|netherite/, "323"], [/deepslate|sculk/, "555"], [/prismarine/, "6a9"],
  [/oxidized/, "5a8"], [/weathered/, "698"], [/copper/, "c75"], [/gold|hay|glowstone|froglight|lantern|campfire|shroomlight/, "eb4"], [/lapis|water|blue_ice/, "35b"], [/diamond|ice$/, "8ce"], [/emerald/, "3c5"],
  [/^brick|_brick_block$|granite|terracotta|hardened_clay|flower_pot|decorated_pot/, "965"], [/redstone|magma/, "a31"], [/leaves|grass|moss|vine|fern|sapling|bush|azalea|wheat|carrots|potatoes|cactus|melon/, "583"],
  [/amethyst|purpur|chorus/, "96b"], [/pumpkin/, "d82"], [/stone|cobble|andesite|tuff|gravel|furnace|smoker|clay|anvil|cauldron|hopper|slab/, "888"],
];
/** Die Farbe eines Bausteins als [rot, grün, blau]; undefined: Man sieht hindurch (Glas, Leiter, Fackel). */
function tintOf({ id, tint }) {
  if (tint !== undefined) return tint < 0 ? undefined : [tint >> 16 & 255, tint >> 8 & 255, tint & 255];
  const [space, name] = id.split(":"), dye = space === "minecraft" && /^(light_\w+?|\w+?)_(wool|carpet|concrete|concrete_powder|terracotta|glazed_terracotta|stained_glass|stained_glass_pane|shulker_box|candle|banner|bed)$/.exec(name)?.[1];
  const found = space === "minecraft" ? DYES[dye] ?? LOOKS.find(([names]) => names.test(name))?.[1] ?? "998" : TINT[name] ?? "998";
  return found ? [...found].map(digit => Number.parseInt(digit, 16) * 17) : undefined;
}
/** Die nächste der vierzehn Farben, die ein Feld haben kann (als Ziffer 2 bis 15). */
function nearest([r, g, b], light) {
  let best = 0, least = Infinity;
  for (let i = 0; i < INKS.length; i++) {
    const dr = (INKS[i] >> 16 & 255) - r * light, dg = (INKS[i] >> 8 & 255) - g * light, db = (INKS[i] & 255) - b * light, far = 3 * dr * dr + 4 * dg * dg + 2 * db * db;
    if (far < least) [best, least] = [i + 2, far];
  }
  return best;
}

/** Ein leeres Bild für so viele Blöcke: je Säule, wie weit vorn der vorderste liegt, und die Nummer seiner Farbe (0: nichts). Ist der Bau zu groß, steht ein Feld für `step` mal `step` Säulen. */
function blank(across, up) {
  const step = Math.max(1, Math.ceil(across / WIDE), Math.ceil(up / HIGH));
  return { across, up, step, w: Math.ceil(across / step), h: Math.ceil(up / step), far: new Int16Array(across * up).fill(32767), who: new Uint16Array(across * up) };
}
/** Ist dieser Block näher als der, der hier schon steht, gehört die Säule ihm. */
function dot(picture, x, y, far, tint) {
  const i = y * picture.across + x;
  if (far < picture.far[i]) picture.far[i] = far, picture.who[i] = tint;
}
/** Aus Säulen werden Felder: Von wenigen zählt der vorderste Block (wie in Java, so verschwindet keine schmale Mauer), von vielen der häufigste – sonst wird aus einer Burg ein Flickenteppich. */
const FEW = 3, BITE = 400;
function* fields({ across, up, step, w, h, far, who }, light, tints) {
  const out = [], votes = new Map(), pause = Math.max(1, Math.floor(BITE / (step * step)));
  for (let row = h - 1; row >= 0; row--) {
    for (let col = 0; col < w; col++) {
      if ((out.length + 1) % pause === 0) yield;
      let best = 0, least = 32767, full = 0;
      votes.clear();
      for (let y = row * step; y < Math.min(up, (row + 1) * step); y++) {
        for (let x = col * step; x < Math.min(across, (col + 1) * step); x++) {
          const i = y * across + x;
          if (!who[i]) continue;
          const look = who[i] * 4 + light(far[i]);
          full++;
          if (step > FEW) votes.set(look, (votes.get(look) ?? 0) + 1);
          else if (far[i] < least) [least, best] = [far[i], look];
        }
      }
      if (full * 3 > step * step) for (const [look, n] of votes) if (n > (votes.get(best) ?? 0)) best = look;
      out.push(best ? nearest(tints[best >> 2], LIGHT[best & 3]).toString(16) : "0");
    }
  }
  return { w, h, cells: out.join("") };
}

/** Malt beide Bilder eines Plans (plans.js): { front, top, line, door } – die Bilder je { w, h, cells: je Feld eine Ziffer, 0 leer }; `line`: die Zeile der Ansicht, in der neben dem Haus der
 *  Boden liegt, `door`: die Spalte des Eingangs im Grundriss (fehlt, wenn es keinen gibt). */
export function* painted(plan) {
  const [x0, y0, z0, x1, y1, z1] = plan.box, front = blank(x1 - x0 + 1, y1 - y0 + 1), top = blank(x1 - x0 + 1, z1 - z0 + 1), cut = Math.min(y1, 1), numbers = new Map(), tints = [undefined];
  let seen = 0;
  for (const part of plan.parts ?? [plan]) {
    const all = part.sheet?.() ?? part;
    for (let i = 0; i < all.n; i++) {
      if (++seen % 500 === 0) yield;
      const piece = all.piece(i);
      if (piece.air) continue;
      if (!numbers.has(piece)) {
        const color = tintOf(piece);
        numbers.set(piece, color ? tints.push(color) - 1 : 0);
      }
      const tint = numbers.get(piece), x = x1 - all.x[i], y = all.y[i], z = all.z[i];     // (wer davorsteht, sieht nach Süden: rechts ist Westen)
      if (!tint) continue;
      dot(front, x, y - y0, z - z0, tint);
      if (y <= cut) dot(top, x, z - z0, cut - y, tint);
    }
    yield;
  }
  return {
    front: yield* fields(front, far => (far === 0 ? 0 : far <= 2 ? 1 : far <= 5 ? 2 : 3), tints), top: yield* fields(top, far => (far === 0 ? 0 : far === 1 ? 2 : 3), tints),
    line: y0 < 0 ? front.h - 1 - Math.floor((-y0 - 1) / front.step) : front.h, door: plan.door && Math.floor((x1 - plan.door[0]) / top.step),
  };
}

/**
 * Beide Bilder als ein Text: links die Ansicht, rechts der Grundriss, jedes in ganzen Vielfachen so groß wie möglich und in der Mitte seines Blatts, ringsum das Raster des Papiers.
 * `marked`: dazu in Grün, wie hoch neben dem Haus der Boden liegt, und ein Pfeil auf den Eingang zu (im Fenster „Bauplan zeichnen“, wie in Java).
 */
const GREEN = 13;
export function sheetOf({ front, top, line, door }, marked = false) {
  const across = 2 * WIDE + GAP, cells = Array.from({ length: HIGH }, () => new Array(across).fill(0));
  for (const [{ w, h, cells: art }, left] of [[front, 0], [top, WIDE + GAP]]) {
    const big = Math.max(1, Math.floor(Math.min(WIDE / w, HIGH / h))), x0 = left + Math.floor((WIDE - w * big) / 2), y0 = Math.floor((HIGH - h * big) / 2);
    for (let y = 0; y < h * big; y++) for (let x = 0; x < w * big; x++) cells[y0 + y][x0 + x] = Number.parseInt(art[Math.floor(y / big) * w + Math.floor(x / big)], 16);
    if (!marked) continue;
    if (!left) {
      const ground = cells[y0 + line * big];
      for (let x = 0; ground && x < WIDE; x++) if (!ground[x] && x % 3) ground[x] = GREEN;
    } else if (door !== undefined) {
      const x = x0 + door * big + (big >> 1), y = y0 + h * big + 1;
      for (let dy = 0; dy < 3 && cells[y + dy]; dy++) for (let dx = -dy; dx <= dy; dx++) if (x + dx >= left && x + dx < across) cells[y + dy][x + dx] = GREEN;
    }
  }
  const lines = [];
  for (let r = 0; r < HIGH; r += 2) lines.push(cells[r].map((upper, c) => String.fromCharCode(PLAN + (upper || (c % 2 ? 0 : 1)) * 16 + (cells[r + 1][c] || (c % 2 ? 0 : 1)))).join(""));
  return lines.join("\n");
}

/** Kennung -> Versprechen: Wird dasselbe Bild zweimal verlangt, malt es nur einer. */
const painting = new Map();
/** Das Blatt zu einem Plan – aus der Welt oder eben gemalt (`find()` holt dafür den Plan); undefined: Es ging nicht. */
export async function artOf(id, find) {
  const kept = read(world, keyOf(id), undefined);
  if (kept) return sheetOf(kept);
  if (!painting.has(id)) {
    painting.set(id, (async () => {
      try {
        const plan = find(), fresh = plan && await work(painted(plan), "Bauplan malen");
        if (fresh) write(world, keyOf(id), fresh);
        return fresh;
      } finally {
        painting.delete(id);
      }
    })());
  }
  const fresh = await painting.get(id);
  return fresh && sheetOf(fresh);
}
export const dropArt = id => write(world, keyOf(id), undefined);
