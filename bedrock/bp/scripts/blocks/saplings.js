// Die Setzlinge von Minecraft: Auch aus ihnen wachsen die Bäume in neuer Gestalt (Vorlagen: tools/kaw/trees.py, gesetzt von trees.js).
// Das Wachsen selbst lässt sich nicht abfangen, aber es geschieht in zwei Schritten: Erst wird ein Setzling alt (age_bit), viel später ein Baum. Wer
// gepflanzt ist, steht darum im Buch; wird er alt, macht ihn das Script wieder jung und zählt mit – beim zweiten Mal wächst unser Baum. So dauert es
// genauso lange wie sonst. Knochenmehl geht denselben Weg.
//
//   tends(block)          ist das ein solcher Setzling?
//   tend(block, sure)     düngt ihn (mit `sure` wächst er sofort)
import { world } from "@minecraft/server";
import { particle, sound } from "../core/fx.js";
import { book } from "../core/store.js";
import { every, guard } from "../core/time.js";
import { chance } from "../core/vec.js";
import { look } from "./careful.js";
import { sprout } from "./trees.js";

/** trees: aus einem Setzling (einer davon), four: aus vieren im Quadrat – wie die TreeGrower von Java */
const KINDS = {
  "minecraft:oak_sapling": { trees: [...Array(9).fill("oak_tree"), "great_oak_tree"] },
  "minecraft:birch_sapling": { trees: ["birch_tree"] },
  "minecraft:spruce_sapling": { trees: ["spruce_tree"], four: ["spruce_giant", "pine_giant"] },
  "minecraft:jungle_sapling": { trees: ["jungle_tree"], four: ["jungle_giant"] },
  "minecraft:acacia_sapling": { trees: ["acacia_tree"] },
  "minecraft:dark_oak_sapling": { trees: [], four: ["dark_oak_giant"] },
  "minecraft:cherry_sapling": { trees: ["cherry_tree"] },
};
/** So viele merkt sich die Welt höchstens (die ältesten wachsen dann wie gewohnt), und so viele sieht das Script je Sekunde an. */
const LIMIT = 1500, SLICE = 40;

/** Dimension -> { "x,y,z": 0 jung oder 1 schon einmal ausgetrieben } */
const planted = book("kaw:saplings", () => ({}));
const nameOf = ({ x, y, z }) => `${x},${y},${z}`;
const spotsOf = b => (planted.data[b.dimension.id] ??= {});

function note(b, step = 0) {
  const spots = spotsOf(b), key = nameOf(b.location);
  if (!(key in spots)) {
    const all = Object.keys(spots);
    if (all.length >= LIMIT) delete spots[all[0]];
  }
  spots[key] = step;
  planted.touch();
}

/** Einen Schritt weiter: erst treibt er aus, beim nächsten Mal wird er ein Baum (wenn er Platz hat). */
function ripen(b) {
  if (spotsOf(b)[nameOf(b.location)]) sprout(b, KINDS[b.typeId]);
  else note(b, 1);
}

export const tends = b => b.typeId in KINDS;
export function tend(b, sure) {
  if (!tends(b)) return;
  if (sure) sprout(b, KINDS[b.typeId]);
  else if (chance(0.45)) ripen(b);
  const at = b.center();
  particle(b.dimension, "happy_villager", { ...at, y: at.y + 0.1 }, { count: 10, spread: 0.35 });
  sound(b.dimension, "BONE_MEAL_USE", at);
}

world.afterEvents.playerPlaceBlock.subscribe(guard("Setzling", ({ block }) => {
  if (tends(block)) note(block);
}));

const queue = [];
every(20, () => {
  if (!queue.length) for (const [dimension, spots] of Object.entries(planted.data)) for (const key in spots) queue.push([dimension, key]);
  for (let i = 0; i < SLICE && queue.length; i++) {
    const [dimension, key] = queue.pop(), spots = planted.data[dimension];
    if (!spots || !(key in spots)) continue;
    const [x, y, z] = key.split(",").map(Number), b = look(world.getDimension(dimension), { x, y, z });
    if (!b) continue; // gerade nicht geladen
    if (!tends(b)) {
      delete spots[key];
      planted.touch();
    } else if (b.permutation.getState("age_bit")) {
      b.setPermutation(b.permutation.withState("age_bit", false));
      ripen(b);
    }
  }
}, "Setzlinge");
