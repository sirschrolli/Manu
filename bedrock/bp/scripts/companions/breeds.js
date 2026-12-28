// Die Rasse beim Namen: Wer einen Wolf zähmt, liest wie in Java „Timberwolf“ und nicht bloß „Wolf“ (dort: getTypeName der eigenen Tiere). Welche Rasse es ist,
// zeigt seine Gestalt; die Auswahl hier ist dieselbe wie am Gerät (tools/kaw/entity_table.py) – ändert sich dort eine Zuordnung, dann auch hier.
const number = (entity, component) => entity.getComponent(component)?.value ?? 0;
const variant = entity => number(entity, "minecraft:variant"), mark = entity => number(entity, "minecraft:mark_variant");
const look = entity => entity.getProperty("kingdomsatwar:look") ?? 0;

const WOLVES = ["grau", "polar", "schwarz", "timber", "steppe", "rot"], WOLF = [0, 1, 2, 3, 5, 1, 4, 4, 0];
const CATS = ["getigert", "rot", "siam", "kartaeuser", "glueck", "perser", "smoking", "hexe"], CAT = [5, 6, 1, 2, 3, 4, 5, 5, 0, 7, 0];
const HORSES = ["fuchs", "brauner", "friese", "schimmel", "schecke", "haflinger", "kaltblut", "falbe", "pony"], HORSE = [3, , 0, 1, 2, 3, 6];
/** Welche der neun Rassen ein Pferd ist (Nummer in HORSES): Fell und Abzeichen entscheiden. */
export const horseBreed = horse => (mark(horse) === 2 || mark(horse) === 3 ? 4 : mark(horse) === 4 ? 8 : HORSE[variant(horse)] ?? (mark(horse) === 1 ? 5 : 7));

const NAMES = {
  "minecraft:wolf": e => `entity.kingdomsatwar.wolf.${WOLVES[WOLF[variant(e)] ?? 0]}`,
  "minecraft:cat": e => `entity.kingdomsatwar.cat.${CATS[CAT[variant(e)] ?? 0]}`,
  "minecraft:horse": e => `entity.kingdomsatwar.horse.${HORSES[horseBreed(e)]}`,
  "minecraft:parrot": e => `entity.kingdomsatwar.parrot.${["ara", "hyazinth", "amazone", "gelbbrust", "grau"][variant(e)] ?? "ara"}`,
  "minecraft:llama": e => `entity.kingdomsatwar.llama.${["creme", "weiss", "braun", "grau"][variant(e)] ?? "creme"}`,
  "minecraft:fox": e => `entity.kingdomsatwar.fox.${["rot", "polar", "wueste", "silber"][look(e)] ?? "rot"}`,
  "minecraft:donkey": e => `entity.kingdomsatwar.donkey.${look(e) ? "braun" : "grau"}`,
  "minecraft:mule": e => `entity.kingdomsatwar.mule.${look(e) ? "rappe" : "braun"}`,
};

/** Textschlüssel der Rasse; undefined, wenn diese Art keine hat. */
export const breedKey = entity => NAMES[entity.typeId]?.(entity);
