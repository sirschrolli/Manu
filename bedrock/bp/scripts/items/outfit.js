// Was jemand sichtbar trägt, ohne dass es einen Rüstungsplatz belegt: Kapuze, Wappenrock, Umhang, Rucksack.
//
//   wear(player, "cloak", stapel)      anziehen, Farbe und Wappen kommen vom Gegenstand; ohne Stapel: ausziehen (hood, tabard, cloak, pack)
//   wearing(player)                    { hood, tabard, cloak, pack } – 0: nichts, bei Kleidern 1: ungefärbt, 2 bis 17: Farben, Rucksack 1 oder 2: groß; tabard_crest, cloak_crest: ihr Wappen
//
// Spieler haben einen Platz, den kein Fenster zeigt (slot.armor.body). Dort liegt ein Kleider-Teil, und sein Schadenswert sagt, was zu sehen ist
// (tools/kaw/armor.py, CODE). Wer einen Brustpanzer oder Schwingen trägt, bei dem zeichnet dessen Anbauteil die Kleider mit; sonst tut es das
// Kleider-Teil selbst, falls das Gerät diesen Platz zeichnet. Jeder Treffer nutzt das Teil um eins ab, darum wird es danach neu hingelegt.
import { afterDamage } from "../core/damage.js";
import { onJoin } from "../core/stats.js";
import { read, write } from "../core/store.js";
import { report } from "../core/time.js";

const KEY = "kaw:outfit";
/** Die 16 Farben von Minecraft, in der Reihenfolge der Bilder. */
const DYES = [0xf9fffe, 0xf9801d, 0xc74ebd, 0x3ab3da, 0xfed83d, 0x80c71f, 0xf38baa, 0x474f52, 0x9d9d97, 0x169c9c, 0x8932b8, 0x3c44aa, 0x835432, 0x5e7c16, 0xb02e26, 0x1d1d21];
const PACKS = ["kingdomsatwar:backpack", "kingdomsatwar:large_backpack"];
/** Wer ein Wappen tragen kann, und wo es am Gegenstand steht: 1 + Bord + 2 · Nummer (craft/tailor.js) */
const MARKED = ["tabard", "cloak"];
export const CREST = "kaw:crest";
const LOCKED = '{"minecraft:keep_on_death":{},"minecraft:item_lock":{"mode":"lock_in_slot"}}';

/** Spieler-Kennung -> { parts, wings (Nummer der Schwingen im Gleitflug), shown (was gerade daliegt) } */
const wearers = new Map();
const wearer = player => {
  let found = wearers.get(player.id);
  if (!found) wearers.set(player.id, (found = { parts: read(player, KEY, {}), wings: 0, shown: undefined }));
  return found;
};

export const wearing = player => ({ hood: 0, tabard: 0, cloak: 0, pack: 0, ...wearer(player).parts });

/** Nummer der nächsten Farbe: 1 ungefärbt, 2 bis 17. */
export function shade(stack) {
  const color = stack?.getComponent("minecraft:dyeable")?.color;
  if (!color) return 1;
  let best = 0, least = Infinity;
  DYES.forEach((dye, i) => {
    const d = (color.red * 255 - (dye >> 16)) ** 2 + (color.green * 255 - ((dye >> 8) & 255)) ** 2 + (color.blue * 255 - (dye & 255)) ** 2;
    if (d < least) [best, least] = [i, d];
  });
  return best + 2;
}

/** So viele Zahlen brauchen die Kleider; darüber stehen Wappenrock und Umhang zugleich, wenn nur eines ein Wappen trägt (tools/kaw/armor.py, CODES und BOTH). */
const CODES = 18 * 18 * 23 * 3, BOTH = 18 * 17 * 17;
/**
 * Was daliegt: Kennung und Zahl – oder nichts. Das Wappen steckt in der Kennung („outfit_80“). Es sitzt auf beiden Tüchern; trägt nur eines davon es, sagt das die Zahl. Zwei
 * verschiedene zugleich kennt sie nicht: Dann gilt das des Umhangs, solange man ihn sieht.
 */
function look({ parts, wings }) {
  const { hood = 0, tabard = 0, cloak = 0, pack = 0, tabard_crest: front = 0, cloak_crest: rear = 0 } = parts, hangs = cloak && !pack && !wings, behind = hangs ? rear : 0;
  const crest = behind || (tabard ? front : 0);
  const value = crest && tabard && hangs && front !== behind ? CODES + (behind ? BOTH : 0) + hood + 18 * (tabard - 1 + 17 * (cloak - 1))
    : hood + 18 * (tabard + 18 * ((wings ? 17 + wings : cloak) + 23 * pack));
  return value ? `kingdomsatwar:outfit${crest ? `_${crest}` : ""} 1 ${value}` : undefined;
}

function show(player, again = false) {
  const own = wearer(player);
  const value = look(own);
  if (value === own.shown && !(again && value)) return;
  own.shown = value;
  try {
    player.runCommand(value ? `replaceitem entity @s slot.armor.body 0 ${value} ${LOCKED}` : "replaceitem entity @s slot.armor.body 0 air");
  } catch (error) {
    report("Kleider", error);
  }
}

export function wear(player, part, stack) {
  const own = wearer(player);
  const value = !stack ? 0 : part === "pack" ? PACKS.indexOf(stack.typeId) + 1 : shade(stack);
  const mark = stack && MARKED.includes(part) ? stack.getDynamicProperty(CREST) ?? 0 : 0, key = `${part}_crest`;
  if ((own.parts[part] ?? 0) === value && (own.parts[key] ?? 0) === mark) return;
  for (const [name, number] of [[part, value], [key, mark]]) {
    if (number) own.parts[name] = number;
    else delete own.parts[name];
  }
  write(player, KEY, Object.keys(own.parts).length ? own.parts : undefined);
  show(player);
}

/** Im Gleitflug: welche unserer Schwingen die Elytren darstellen (1 bis 5, 0: keine) – siehe wings.js. */
export function wingsShown(player, number) {
  wearer(player).wings = number;
  show(player);
}

onJoin(player => {
  wearer(player).shown = undefined;
  show(player);
});
afterDamage("Kleider", ({ target }) => {
  if (target.typeId === "minecraft:player" && wearers.get(target.id)?.shown) show(target, true);
});
