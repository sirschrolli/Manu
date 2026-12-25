// Was jemand sichtbar trägt, ohne dass es einen Rüstungsplatz belegt: Kapuze, Wappenrock, Umhang, Rucksack.
//
//   wear(player, "cloak", stapel)      anziehen, die Farbe kommt vom Gegenstand; ohne Stapel: ausziehen (hood, tabard, cloak, pack)
//   wearing(player)                    { hood, tabard, cloak, pack } – 0: nichts, bei Kleidern 1: ungefärbt, 2 bis 17: Farben, Rucksack 1 oder 2: groß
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

function code(own) {
  const { hood = 0, tabard = 0, cloak = 0, pack = 0 } = own.parts;
  return hood + 18 * (tabard + 18 * ((own.wings ? 17 + own.wings : cloak) + 23 * pack));
}

function show(player, again = false) {
  const own = wearer(player);
  const value = code(own);
  if (value === own.shown && !(again && value)) return;
  own.shown = value;
  try {
    player.runCommand(value ? `replaceitem entity @s slot.armor.body 0 kingdomsatwar:outfit 1 ${value} ${LOCKED}` : "replaceitem entity @s slot.armor.body 0 air");
  } catch (error) {
    report("Kleider", error);
  }
}

export function wear(player, part, stack) {
  const own = wearer(player);
  const value = !stack ? 0 : part === "pack" ? PACKS.indexOf(stack.typeId) + 1 : shade(stack);
  if ((own.parts[part] ?? 0) === value) return;
  if (value) own.parts[part] = value;
  else delete own.parts[part];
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
