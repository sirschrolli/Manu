// Was wächst: Felder, Beerensträucher, Setzlinge, Ranken und Tang, Gras und Moos – von selbst, mit Knochenmehl und beim Pflücken.
// Was ein Block ist, steht in data/block_rules.js (GROWS); alle tragen den Baustein "kingdomsatwar:grows".
//
//   feed(block, face, dry)   düngt den Block; mit `dry` nur die Frage, ob es etwas brächte
import { BlockPermutation, ItemStack } from "@minecraft/server";
import { GROWS } from "../data/block_rules.js";
import { ask } from "../core/bus.js";
import { particle, sound } from "../core/fx.js";
import { chance, randInt } from "../core/vec.js";
import { brick, near } from "./careful.js";
import { drop, firm, isLeaves, next, set, short } from "./ground.js";
import { sprout } from "./trees.js";

/** Bedrock lost Blöcke etwas seltener aus als Java (gemessen: 5,1 statt 7,3 je 10.000 Ticks). */
export const PACE = 1.44;
const often = p => chance(Math.min(1, p * PACE));
/** Wie `often` für alles, was reift und rankt: Härte und Winter lassen es öfter ruhen (events/fields.js) – wie CropGrowEvent in Java. */
const grows = (b, p) => often(p) && !ask("plant_rests", b);
const OWN = "kingdomsatwar:";
const kindOf = b => GROWS[short(b.typeId)];
const age = b => b.permutation.getState("kaw:age") ?? 0;
const put = (at, id, states) => at.setPermutation(BlockPermutation.resolve(OWN + id, states));

const light = b => Math.max(b.getLightLevel(), b.getSkyLightLevel());
const wetField = b => (b?.typeId === "minecraft:farmland" ? b.permutation.getState("moisturized_amount") > 0 : b?.typeId === OWN + "shadow_farmland" ? b.permutation.getState("kaw:moisture") > 0 : undefined);

/** Wie gut es einer Feldfrucht hier geht (wie CropBlock.getGrowthSpeed): feuchter Acker, Platz, wechselnde Reihen. */
function vigour(b) {
  let sum = 1;
  for (let x = -1; x <= 1; x++) {
    for (let z = -1; z <= 1; z++) {
      const wet = wetField(near(b, x, -1, z));
      if (wet !== undefined) sum += (wet ? 3 : 1) / (x || z ? 4 : 1);
    }
  }
  const same = (x, z) => near(b, x, 0, z)?.typeId === b.typeId;
  const row = same(1, 0) || same(-1, 0), column = same(0, 1) || same(0, -1);
  if (row && column || same(1, 1) || same(1, -1) || same(-1, 1) || same(-1, -1)) sum /= 2;
  return sum;
}

// ------------------------------------------------------------------------------------------- Ranken und Tang
const plain = id => short(id).replace(/_plant$/, "");
const vine = b => GROWS[plain(b.typeId)];
/** Die Spitze der Ranke, zu der dieser Block gehört. */
function tip(b, info) {
  for (let i = 0, at = b; at && i < 64; i++, at = next(at, info.side)) if (short(at.typeId) === plain(b.typeId)) return at;
  return undefined;
}
const roomy = (at, info) => !!at && (info.water ? at.typeId === "minecraft:water" : at.isAir);
/** Die Spitze wächst um einen Block weiter und wird selbst zum Stängel. */
function lengthen(head, info, older = 1) {
  const at = next(head, info.side), id = short(head.typeId), years = age(head);
  if (!roomy(at, info)) return undefined;
  put(at, id, { "kaw:age": Math.min(7, years + older) });
  put(head, `${id}_plant`);
  if (info.water) for (const part of [at, head]) if (!part.isWaterlogged) part.setWaterlogged(true);
  return at;
}

// ------------------------------------------------------------------------------------------- Gras und Moos
/** Bekommt der Boden noch Licht? (Unter einem vollen Block oder unter Wasser geht das Gras ein.) */
const CLEAR = /(glass|ice|crystal|slime|honey_block|star_weave)$/;
const breathes = b => {
  const above = next(b, "Up");
  return !above || !(above.isLiquid || !isLeaves(above.typeId) && !CLEAR.test(above.typeId) && firm(above, "Down") && firm(above, "Up"));
};
const tall = id => /(moon_fern|starlace)$/.test(id);
function plant(ground, id) {
  const at = next(ground, "Up");
  if (!at?.isAir) return false;
  // (Sprossen haben die Farbe des Grases, auf dem sie stehen: worlds/tint.js)
  const land = id.endsWith("_sprouts") ? ground.permutation.getState("kaw:land") : undefined;
  if (!tall(id)) return !!put(at, id, land ? { "kaw:land": land } : undefined) || true;
  const top = next(at, "Up");
  if (!top?.isAir) return false;
  put(at, id, { "minecraft:multi_block_part": 0 });
  put(top, id, { "minecraft:multi_block_part": 1 });
  return true;
}
/** Boden -> was mit Knochenmehl darauf sprießt und wie viele Versuche. */
const MEADOW = {
  shadow_grass: [48, 2 / 3, [["moon_fern", 1], ["star_blossom", 2], ["ghostcap", 3], ["shadow_sprouts", 18]]],
  fae_grass: [48, 2 / 3, [["starlace", 1], ["moonbell", 2], ["fae_rose", 2], ["lantern_mushroom", 2], ["fae_sprouts", 21]]],
  ender_moss: [24, 1, [["ender_bell", 1], ["ender_fern", 3]]], chorus_moss: [24, 1, [["ender_bell", 1], ["ender_fern", 3]]],
  ender_mycelium: [24, 1, [["ender_shroom", 1]]], void_moss: [24, 1, [["void_crystal_cluster", 1], ["void_bloom", 7]]],
};
const weighted = list => {
  let roll = Math.random() * list.reduce((sum, [, w]) => sum + w, 0);
  return (list.find(([, w]) => (roll -= w) < 0) ?? list[0])[0];
};
function bloom(b) {
  const [tries, odds] = MEADOW[short(b.typeId)];
  for (let i = 0; i < tries; i++) {
    const ground = near(b, randInt(-3, 3), randInt(-1, 1), randInt(-3, 3)), found = ground && MEADOW[short(ground.typeId)];
    if (found && chance(odds)) plant(ground, weighted(found[2]));
  }
  return true;
}

// ------------------------------------------------------------------------------------------- Von selbst
const GROWN = {
  field(b, info) {
    if (age(b) >= 7 || !info.dark && light(b) < 9) return;
    if (grows(b, 1 / (Math.floor(25 / vigour(b)) + 1))) set(b, { "kaw:age": age(b) + 1 });
  },
  water(b) {
    if (age(b) < 7 && light(next(b, "Up") ?? b) >= 9 && grows(b, 0.2)) set(b, { "kaw:age": age(b) + 1 });
  },
  wart(b) {
    if (age(b) < 3 && grows(b, 0.1)) set(b, { "kaw:age": age(b) + 1 });
  },
  bush(b) {
    if (age(b) < 3 && grows(b, 0.2)) set(b, { "kaw:age": age(b) + 1 });
  },
  sapling(b, info) {
    if ((info.dark || light(next(b, "Up") ?? b) >= 9) && often(1 / 7)) ripen(b, info);
  },
  vine(b, info) {
    // Java zählt 26 Alter, hier sind es acht: Jede Ranke wird im Schnitt genauso lang
    if (age(b) < 7 && grows(b, info.rate)) lengthen(b, info, chance(8 / 26) ? 1 : 0);
  },
  grass(b, info) {
    if (!breathes(b)) return void b.setType(OWN + info.soil);
    for (let i = 0; i < 4; i++) {
      const at = near(b, randInt(-1, 1), randInt(-3, 1), randInt(-1, 1));
      if (at?.typeId === OWN + info.soil && breathes(at)) at.setPermutation(b.permutation);      // (samt der Farbe seiner Gegend)
    }
  },
  moss(b, info) {
    if (info.soil && !breathes(b)) b.setType(info.soil);
  },
  /** Acker im Schattenreich: Wasser in der Nähe hält ihn feucht, sonst trocknet er aus und wird wieder Erde. */
  soil(b, info) {
    const wet = b.permutation.getState("kaw:moisture"), above = next(b, "Up");
    if (above && firm(above, "Down")) return void b.setType(OWN + info.soil);
    for (let x = -4; x <= 4; x++) {
      for (let z = -4; z <= 4; z++) {
        for (let y = 0; y <= 1; y++) {
          const at = near(b, x, y, z);
          if (at?.typeId === "minecraft:water" || at?.isWaterlogged) return void set(b, { "kaw:moisture": 7 });
        }
      }
    }
    if (wet > 0) set(b, { "kaw:moisture": wet - 1 });
    else if (GROWS[short(above?.typeId ?? "minecraft:air")]?.kind !== "field") b.setType(OWN + info.soil);
  },
};

/** Ein Setzling reift: erst treibt er aus, beim nächsten Mal wird er ein Baum. */
function ripen(b, info) {
  if (b.permutation.getState("kaw:stage") === 0) set(b, { "kaw:stage": 1 });
  else sprout(b, info);
}

// ------------------------------------------------------------------------------------------- Knochenmehl
export function feed(b, face, dry) {
  const info = vine(b);
  if (!info) return false;
  let act;
  switch (info.kind) {
    case "field": case "water": act = age(b) < 7 && (() => set(b, { "kaw:age": Math.min(7, age(b) + randInt(2, 5)) })); break;
    case "bush": act = age(b) < 3 && (() => set(b, { "kaw:age": age(b) + 1 })); break;
    case "sapling": act = () => (chance(0.45) ? ripen(b, info) : undefined, true); break;
    case "vine": {
      const head = tip(b, info);
      act = head && roomy(next(head, info.side), info) && (() => {
        let at = head;
        for (let i = info.water ? 1 : randInt(1, 3); i > 0 && at; i--) at = lengthen(at, info, 0);
        return true;
      });
      break;
    }
    case "grass": case "moss": act = MEADOW[short(b.typeId)] && next(b, "Up")?.isAir && (() => bloom(b)); break;
    default: act = undefined;
  }
  if (!act) return false;
  if (dry) return true;
  act();
  const at = b.center();
  particle(b.dimension, "happy_villager", { ...at, y: at.y + (firm(b, "Up") ? 0.7 : 0.1) }, { count: 10, spread: 0.35 });
  sound(b.dimension, "BONE_MEAL_USE", at);
  return true;
}

// ------------------------------------------------------------------------------------------- Pflücken
/** So klingt es, je [Lautstärke, tiefste und höchste Tonhöhe]: im Wasser hell und leise, der Seelenbeerenstrauch dunkel. */
const RUSTLE = { sea_grape_plant: [0.8, 1.2, 1.5], sea_lettuce_plant: [0.8, 1.2, 1.5], soul_berry_bush: [1, 0.7, 1] };
/** Früchte abnehmen: Der Strauch bleibt stehen und trägt später wieder. */
function harvest(b, info) {
  const ripe = age(b);
  if (ripe < 2) return false;
  const at = b.center();
  b.dimension.spawnItem(new ItemStack(OWN + info.fruit, (ripe === 3 ? 2 : 1) + randInt(0, 1)), at);
  const [volume, low, high] = RUSTLE[short(b.typeId)] ?? [1, 0.8, 1.2];
  sound(b.dimension, "SWEET_BERRY_BUSH_PICK_BERRIES", at, { volume, pitch: low + Math.random() * (high - low) });
  set(b, { "kaw:age": 1 });
  return true;
}

brick("kingdomsatwar:grows", {
  onRandomTick({ block: b }) {
    const info = kindOf(b);
    if (info) GROWN[info.kind](b, info);
  },
});
brick("kingdomsatwar:fruit", {
  onPlayerInteract({ block: b }) {
    harvest(b, kindOf(b));
  },
});
/** Ranken: Bricht die Spitze ab, treibt der Stängel darüber neu aus. */
brick("kingdomsatwar:vine", {
  onNeighborChanged({ block: b }) {
    const info = vine(b), id = short(b.typeId);
    if (!info || !id.endsWith("_plant")) return;
    const after = next(b, info.side);
    if (!after || plain(after.typeId) === plain(b.typeId)) return;
    const wet = b.isWaterlogged;
    put(b, plain(b.typeId), { "kaw:age": randInt(0, 6) });
    if (wet && !b.isWaterlogged) b.setWaterlogged(true);
  },
});
/** Wer auf den Acker springt, zertrampelt ihn. */
brick("kingdomsatwar:trampled", {
  onEntityFallOn({ block: b, entity, fallDistance }) {
    if (!entity?.isValid || !chance(fallDistance - 0.5)) return;
    const above = next(b, "Up");
    b.setType(OWN + GROWS[short(b.typeId)].soil);
    if (above && GROWS[short(above.typeId)]?.kind === "field") drop(above);
  },
});

