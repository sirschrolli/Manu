// Der Baustein „kingdomsatwar:station“: Jede Werkbank des Handwerks trägt ihn mit ihrem Namen – {"name": "brew_kettle"} (bp/blocks/handwerk.patch.json) –
// und meldet hier an, was bei ihr geschieht:
//
//   station("brew_kettle", {
//     use({ block, player, at, dimension, item, face }) { … }        angetippt (item: was der Spieler in der Hand hat)
//     place({ block, … }), gone({ block, permutation, at, … })       gesetzt; fort (abgebaut, gesprengt, durch Befehl)
//     broken({ player, permutation, at, … })                         von einem Spieler abgebaut (kommt vor `gone`)
//     tick({ block, … })                                             dafür „kingdomsatwar:station_tick“ und „minecraft:tick“ am Block
//   })
import { world } from "@minecraft/server";
import { block as component } from "../core/components.js";
import { everyoneIn } from "../core/everyone.js";
import { report } from "../core/time.js";

const stations = new Map();
export function station(names, handler) {
  for (const name of [names].flat()) stations.set(name, handler);
}

export const mainhand = player => player.getComponent("minecraft:equippable").getEquipment("Mainhand");

function call(step, name, data) {
  const handler = stations.get(name);
  if (!handler?.[step]) return;
  try {
    const result = handler[step]({ name, at: data.block.location, dimension: data.block.dimension, ...data });
    if (result instanceof Promise) result.catch(error => report(`${name}.${step}`, error));
  } catch (error) {
    report(`${name}.${step}`, error);
  }
}

component("kingdomsatwar:station", {
  onPlayerInteract({ block, player, face, faceLocation }, { params }) {
    if (player?.isValid) call("use", params.name, { block, player, face, faceLocation, item: mainhand(player) });
  },
  onPlace({ block, previousBlock }, { params }) {
    if (previousBlock.type.id !== block.typeId) call("place", params.name, { block });
  },
  onPlayerBreak({ block, player, brokenBlockPermutation }, { params }) {
    if (player?.isValid) call("broken", params.name, { block, player, permutation: brokenBlockPermutation });
  },
  onBreak({ block, brokenBlockPermutation }, { params }) {
    if (block.typeId !== brokenBlockPermutation.type.id) call("gone", params.name, { block, permutation: brokenBlockPermutation });
  },
});
/** Eigener Baustein, weil das Spiel jeden Block mit onTick beanstandet, der kein „minecraft:tick“ hat. */
component("kingdomsatwar:station_tick", {
  onTick({ block }, { params }) {
    call("tick", params.name, { block });
  },
});

/** Setzt einen Blockzustand, wenn er sich ändert. */
export function setState(block, name, value) {
  if (block.permutation.getState(name) !== value) block.setPermutation(block.permutation.withState(name, value));
}

const SIDES = { north: { x: 0, z: -1 }, south: { x: 0, z: 1 }, west: { x: -1, z: 0 }, east: { x: 1, z: 0 } };
/** Wohin ein Block schaut (x, z). */
export const front = block => SIDES[block.permutation.getState("minecraft:cardinal_direction")] ?? SIDES.north;

/** Eine Stelle eines Blocks in der Welt: `x`, `y`, `z` in Pixeln, wenn er nach Norden schaut (x nach Osten, z nach Süden) – gedreht, wie er steht. */
export function spotOn(block, x, y, z) {
  const { x: fx, z: fz } = front(block), at = block.location;
  const [px, pz] = fz > 0 ? [16 - x, 16 - z] : fx > 0 ? [16 - z, x] : fx < 0 ? [z, 16 - x] : [x, z];
  return { x: at.x + px / 16, y: at.y + y / 16, z: at.z + pz / 16 };
}
/** Steht jemand nah genug, um kleine Zeichen wie Rauch und Funken zu sehen? */
export const watched = (block, reach = 20) => everyoneIn(block.dimension.id).some(({ location: p }) => Math.abs(p.x - block.x) < reach && Math.abs(p.z - block.z) < reach && Math.abs(p.y - block.y) < reach);

/** Eigenschaften im Block selbst (minecraft:block_entity mit dynamic_properties, höchstens 1 KB): bleiben bei Zustandswechseln erhalten. */
export function memory(block) {
  const store = block.getComponent("minecraft:dynamic_properties");
  return {
    get(key, fallback) {
      const text = store?.get(key);
      try {
        return text === undefined ? fallback : JSON.parse(text);
      } catch {
        return fallback;
      }
    },
    set(key, value) {
      if (value !== undefined) store?.set(key, JSON.stringify(value));
      else if (store?.get(key) !== undefined) store.set(key, undefined);
    },
  };
}

export const loaded = (dimensionId, at) => {
  try {
    return world.getDimension(dimensionId).getBlock(at);
  } catch {
    return undefined;
  }
};
