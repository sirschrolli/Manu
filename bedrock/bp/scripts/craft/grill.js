// „Lagerfeuer gart Essen“ – die Einstellung campfireCooksFood der Java-Mod, auch hier von Haus aus aus. Java lässt dann Minecrafts Rezepte fürs Lagerfeuer stehen; Bedrock kann ein abgeschaltetes
// Rezept (tools/kaw/homecooking.py) im laufenden Spiel nicht zurückholen. Ist sie an, gart darum dieses Script, so wie Minecraft: vier Stücke je Feuer, jedes dreißig Sekunden. Was daliegt, merkt
// sich die Welt über einen Neustart hinweg. Ist das Feuer aus, wartet es; gibt es das Lagerfeuer nicht mehr, liegt das Rohe am Boden.
import { ItemStack, MolangVariableMap } from "@minecraft/server";
import { leads } from "../core/admin.js";
import { everyone } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { option, optionNote } from "../core/options.js";
import { book } from "../core/store.js";
import { join, t } from "../core/text.js";
import { every } from "../core/time.js";
import { isFish, speciesOf } from "../fishing/kinds.js";
import { fishStack } from "../fishing/stack.js";
import { spend } from "./bag.js";
import { loaded, mainhand, watched } from "./station.js";

export const GRILL = 600;
const PLACES = 4, EVERY = 20, FIRE = /^minecraft:(soul_)?campfire$/;
/** on: gart es? food: „Welt|x,y,z“ -> bis zu vier Stücke [roh, gegart, Bild, Ticks noch, bei Fischen die Art], leere Plätze `null` */
const fires = book("kaw:lagerfeuer", () => ({ on: false, food: {} }));
export const grills = () => fires.data.on;
export function setGrills(value) {
  fires.data.on = value;
  fires.touch();
}
const keyOf = block => `${block.dimension.id}|${block.x},${block.y},${block.z}`;
/** Was auf diesem Feuer liegt. */
export const onFire = block => (fires.data.food[keyOf(block)] ?? []).filter(Boolean);

/** Die vier Ecken, wie sie Minecraft belegt */
const CORNERS = [[-1, -1], [1, -1], [1, 1], [-1, 1]].map(([x, z]) => [0.5 + x * 0.3125, 0.5 + z * 0.3125]);
function show(block, i, picture) {
  const [x, z] = CORNERS[i], look = new MolangVariableMap();
  look.setFloat("variable.turn", i * 90);
  block.dimension.spawnParticle(`kingdomsatwar:grill_${picture}`, { x: block.x + x, y: block.y + 0.46, z: block.z + z }, look);
}

/** Legt ein Stück aus seiner Hand aufs Feuer. `d`: das Gericht, das daraus wird (data/recipes_home.js). Gibt zurück, ob dort noch Platz war. */
export function lay(player, block, d) {
  const held = mainhand(player), raw = held?.typeId, key = keyOf(block), food = fires.data.food[key] ?? [], free = Array.from({ length: PLACES }, (_, i) => i).find(i => !food[i]);
  if (!raw || free === undefined || !FIRE.test(block.typeId)) return false;
  const picture = d.needs[0].fish ? "fish" : raw.slice(raw.indexOf(":") + 1), kind = isFish(raw) && speciesOf(held)?.id;
  spend(player);
  food[free] = [raw, d.item, picture, GRILL, ...(kind ? [kind] : [])];
  fires.data.food[key] = food;
  fires.touch();
  sound(block.dimension, "block.campfire.crackle", block.center(), { volume: 0.7, pitch: 1.2 });
  show(block, free, picture);
  return true;
}

export function turnAll() {
  for (const [key, food] of Object.entries(fires.data.food)) {
    const [where, place] = key.split("|"), [x, y, z] = place.split(",").map(Number), block = loaded(where, { x, y, z });
    if (!block) continue;                                                                       // niemand in der Nähe: Es wartet
    const there = FIRE.test(block.typeId), lit = there && !block.permutation.getState("extinguished"), seen = there && watched(block, 24);
    food.forEach((piece, i) => {
      if (!piece) return;
      const [raw, cooked, picture, , kind] = piece;
      if (there && !(lit && (piece[3] -= EVERY) <= 0)) {
        if (!seen) return;
        show(block, i, picture);
        if (lit) particle(block.dimension, "smoke", { x: x + CORNERS[i][0], y: y + 0.55, z: z + CORNERS[i][1] }, { motion: { x: 0, y: 0.03, z: 0 } });
        return;
      }
      food[i] = null;
      block.dimension.spawnItem(there ? new ItemStack(cooked) : kind ? fishStack(kind) : new ItemStack(raw), { x: x + 0.5, y: y + 0.6, z: z + 0.5 });
      if (there) sound(block.dimension, "random.pop", block.center(), { volume: 0.4, pitch: 0.9 });
    });
    if (!food.some(Boolean)) delete fires.data.food[key];
    if (lit || !there) fires.touch();
  }
}
every(EVERY, turnAll, "Lagerfeuer gart");

// ------------------------------------------------------------------------------------------- Die Einstellung
/** Sie gilt für die ganze Welt: Wer sie leitet oder allein darin spielt, stellt sie um. */
const may = player => leads(player) || everyone().length < 2, NAME = "kingdomsatwar.configuration.campfireCooksFood";
option({
  group: "games", order: 80, field: player => (may(player) ? { type: "toggle", label: t(NAME), value: grills() } : undefined),
  set: (player, value) => void (may(player) && setGrills(value)),
});
optionNote("games", player => (may(player) ? join("§6", t(NAME), ":§r ", t(`${NAME}.tooltip`)) : undefined));
