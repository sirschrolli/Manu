// Nachschlagen in der Artenliste (species.js, erzeugt aus der Java-Mod): 8.369 Fischarten in rund 400 Gegenständen. Welche Art ein Fisch ist, steht
// als Übersetzungsschlüssel in seiner Beschreibung („fish.kingdomsatwar.<art>“) – so stapeln sich Fische derselben Art.
import { world } from "@minecraft/server";
import { BEHAVIORS, BIOMES, CHAPTERS, EFFECTS, HABITATS, ITEMS, RARITIES, ROWS, SPECIALS, TIMES, WEATHERS } from "./species.js";
import { job } from "../core/time.js";
import { mark } from "../craft/marks.js";

export { BEHAVIORS, BIOMES, CHAPTERS, HABITATS, RARITIES };
const rows = typeof ROWS === "string" ? ROWS.split("\n") : [];
/** Zahl aller Arten. */
export const COUNT = rows.length;

/** Vier Landschaften entstehen nirgends mehr, weil eine eigene ganz an ihre Stelle tritt (tools/kaw/worldbiomes.py) – ihre Fische leben jetzt dort. */
const MOVED = { "minecraft:frozen_peaks": "kingdomsatwar:frost_peaks", "minecraft:stony_shore": "kingdomsatwar:storm_coast", "minecraft:savanna_plateau": "kingdomsatwar:rock_gorges",
  "minecraft:windswept_savanna": "kingdomsatwar:rock_gorges" };
/** In welchem Gewässer die Fische dieser Landschaft stehen (in Land aus früheren Fassungen gibt es die vier noch). */
export const waterIn = biome => MOVED[biome] ?? biome;
const place = number => (MOVED[BIOMES[number]] ? BIOMES.indexOf(MOVED[BIOMES[number]]) : Number(number));

/** Art -> Zeile; Biom (Nummer) -> Zeilen; Zeilen der Arten, die nach Lebensraum gehen; Gegenstand -> erste Zeile; je Kapitel: Biom („h“: überall) -> Zeilen */
const byId = new Map(), byBiome = new Map(), byHabitat = [], byItem = new Map(), perChapter = CHAPTERS.map(() => new Map());
let next = 0;

function* build() {
  while (next < rows.length) {
    for (const stop = Math.min(rows.length, next + 150); next < stop; next++) {
      const row = rows[next], cells = row.split(",");
      byId.set(cells[0], next);
      if (cells[6][0] === "h") byHabitat.push(next);
      else {
        const biome = place(cells[6]);
        if (!byBiome.has(biome)) byBiome.set(biome, []);
        byBiome.get(biome).push(next);
      }
      const item = Number(cells[13]);
      if (!byItem.has(item)) byItem.set(item, next);
      const waters = perChapter[Number(cells[8])], water = cells[6][0] === "h" ? "h" : place(cells[6]);
      if (!waters.has(water)) waters.set(water, []);
      waters.get(water).push(next);
    }
    yield;
  }
}
/** Das Verzeichnis entsteht nach dem Laden nebenbei – wer es schon vorher braucht, wartet nicht: Dann ist es sofort fertig. */
const ready = () => {
  if (next < rows.length) for (const _ of build());
};
world.afterEvents.worldLoad.subscribe(() => job(build(), "Fischarten"));

/** Eine Art mit allen Werten. */
export function species(number) {
  const c = rows[number].split(",");
  const wide = c[6][0] === "h";
  return {
    number, id: c[0], rarity: Number(c[1]), low: Number(c[2]), high: Number(c[3]), difficulty: Number(c[4]) / 100, behavior: BEHAVIORS[c[5]],
    biome: wide ? undefined : BIOMES[place(c[6])], habitats: wide ? c[6].slice(1).split("+").map(i => HABITATS[i]) : [], media: c[7],
    chapter: CHAPTERS[c[8]], time: TIMES[c[9]], weather: WEATHERS[c[10]], special: SPECIALS[c[11]],
    effects: c[12] ? c[12].split(" ").map(e => e.split(":").map(Number)).map(([kind, seconds, level = 0]) => [EFFECTS[kind], seconds * 20, level]) : [],
    item: ITEMS[c[13]],
  };
}

export function find(id) {
  ready();
  const number = byId.get(id);
  return number === undefined ? undefined : species(number);
}
export const numberOf = id => (ready(), byId.get(id));
export const idOf = number => rows[number].slice(0, rows[number].indexOf(","));
export const rarityOf = number => Number(rows[number].split(",", 2)[1]);
/** Die Gewässer eines Kapitels im Fischbuch: [[Biom (Kennung) oder undefined für „überall“, Nummern der Arten], …] */
export const watersOf = name => (ready(), [...perChapter[CHAPTERS.indexOf(name)]].map(([water, numbers]) => [water === "h" ? undefined : BIOMES[water], numbers]));
/** Alle Arten dieses Bioms (Kennung mit Namensraum), dazu die, die nach Lebensraum gehen. */
export const ofBiome = biome => (ready(), byBiome.get(BIOMES.indexOf(waterIn(biome))) ?? []);
export const wide = () => (ready(), byHabitat);

const VANILLA = { "minecraft:cod": "cod", "minecraft:salmon": "salmon", "minecraft:tropical_fish": "tropical_fish", "minecraft:pufferfish": "pufferfish" };
const KEY = /^fish\.kingdomsatwar\.([a-z0-9_]+)$/;
const FISH = new Set(ITEMS);
/** Ist das ein roher Fisch? */
export const isFish = id => FISH.has(id);

/** Die Art eines Fischs – ohne Angabe (Kreativmodus, Beute) die erste, für die der Gegenstand steht. */
export function speciesOf(stack) {
  if (!stack || !FISH.has(stack.typeId)) return undefined;
  const vanilla = VANILLA[stack.typeId];
  if (vanilla) return find(vanilla);
  const known = find(mark(stack, KEY)?.found[1]);
  if (known) return known;
  ready();
  return species(byItem.get(ITEMS.indexOf(stack.typeId)));
}

// ------------------------------------------------------------------------------------------- Gruppen der Küche
const SHELLFISH = ["shrimp", "prawn", "crab", "clam", "oyster", "mussel", "scallop", "lobster", "crayfish", "krill", "stomatopod", "limpet", "squid", "octopus", "cuttlefish",
  "urchin", "sea_cucumber", "whelk", "abalone", "nautilus", "ammonite"];
const GROUPS = { rivers: "freshwater", caves: "cave", sea: "sea", deep: "deep", nether: "lava", end: "end", shadow: "shadow", fae: "fae", abyss: "abyss" };

/** Zu welchem Wasser eine Art in der Küche zählt (der giftige Kugelfisch zu keinem). */
export function waterOf(fish) {
  if (fish.id === "pufferfish") return undefined;
  if (fish.chapter === "sea" && fish.biome?.startsWith("kingdomsatwar:urmeer")) return "primal";
  if (fish.chapter !== "legends") return GROUPS[fish.chapter];
  const lives = (...names) => names.some(name => fish.habitats.includes(name));
  if (lives("fae")) return "fae";
  if (lives("shadow")) return "shadow";
  if (lives("abyss")) return "abyss";
  if (fish.media.includes("L")) return "lava";
  if (lives("end", "void")) return "end";
  if (lives("deep")) return "deep";
  if (lives("cave", "sculk")) return "cave";
  return lives("salt", "salt_warm", "salt_cold") ? "sea" : "freshwater";
}
export const shellfish = fish => SHELLFISH.some(name => fish.id === name || fish.id.endsWith(`_${name}`));

/** Passt die Art in die Gruppe eines Rezepts? */
export const fits = (fish, group) => fish.id !== "pufferfish" && (group === "any" || (group === "shellfish" ? shellfish(fish)
  : group === "legendary" ? fish.rarity === 4 : waterOf(fish) === group));
