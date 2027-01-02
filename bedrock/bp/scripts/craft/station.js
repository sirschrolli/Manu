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
import { sound } from "../core/fx.js";
import { guard } from "../core/time.js";
import { justPlayed } from "./play.js";

const stations = new Map();
export function station(names, handler) {
  for (const name of [names].flat()) stations.set(name, handler);
}

export const mainhand = player => player.getComponent("minecraft:equippable").getEquipment("Mainhand");

/** Fehler fängt und nennt core/components.js; am Rand des Geladenen geschieht dort einfach nichts. */
function call(step, name, data) {
  const handler = stations.get(name), { block } = data;
  if (!handler?.[step]) return undefined;
  // Im selben Augenblick kann hier schon etwas anderes stehen (ein Bauwerk, ein Befehl): Dem gilt es nicht mehr
  if (step !== "broken" && step !== "gone" && block.typeId !== `kingdomsatwar:${name}`) return undefined;
  // (wer eben noch gespielt hat, klickt weiter, bis er sieht, dass es vorbei ist: Das ginge sonst als Küchenfenster über dem Ergebnis auf)
  if (step === "use" && justPlayed(data.player)) return undefined;
  return handler[step]({ name, at: block.location, dimension: block.dimension, ...data });
}

component("kingdomsatwar:station", {
  onPlayerInteract({ block, player, face, faceLocation }, { params }) {
    return player?.isValid ? call("use", params.name, { block, player, face, faceLocation, item: mainhand(player) }) : undefined;
  },
  onPlace({ block, previousBlock }, { params }) {
    return previousBlock.type.id !== block.typeId ? call("place", params.name, { block }) : undefined;
  },
  onPlayerBreak({ block, player, brokenBlockPermutation }, { params }) {
    return player?.isValid ? call("broken", params.name, { block, player, permutation: brokenBlockPermutation }) : undefined;
  },
  onBreak({ block, brokenBlockPermutation }, { params }) {
    return block.typeId !== brokenBlockPermutation.type.id ? call("gone", params.name, { block, permutation: brokenBlockPermutation }) : undefined;
  },
}, { hears: ({ name }) => !!stations.get(name)?.use });
/** Eigener Baustein, weil das Spiel jeden Block mit onTick beanstandet, der kein „minecraft:tick“ hat. */
component("kingdomsatwar:station_tick", { onTick: ({ block }, { params }) => call("tick", params.name, { block }) });

/** Eigene Behälter gehen in Bedrock lautlos auf und zu. Wie sie in Java klingen: `lid("smokehouse", { open: [Klang, Lautstärke, Tonhöhe], close: [ … ] })` */
const lids = new Map();
export const lid = (name, sounds) => void lids.set(`kingdomsatwar:${name}`, sounds);
const creaks = step => guard("Deckel", ({ block, openSource, closeSource }) => {
  const [name, volume, pitch] = lids.get(block?.typeId)?.[step] ?? [];
  if (name && (openSource ?? closeSource)?.entity?.typeId === "minecraft:player") sound(block.dimension, name, block.center(), { volume, pitch });
});
world.afterEvents.blockContainerOpened.subscribe(creaks("open"));
world.afterEvents.blockContainerClosed.subscribe(creaks("close"));

/** Setzt einen Blockzustand, wenn er sich ändert. Steht dort inzwischen ein anderer Block, der ihn nicht kennt, geschieht nichts. */
export function setState(block, name, value) {
  const now = block.permutation.getState(name);
  if (now !== undefined && now !== value) block.setPermutation(block.permutation.withState(name, value));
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
