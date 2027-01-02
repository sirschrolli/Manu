// Mit etwas in der Hand auf einen Block der Mod tippen: Stufen verdoppeln, Schichten stapeln, entrinden, pflügen, Wege treten, düngen.
// (Als Baustein am Block ginge das nicht: Ein Block, der auf Antippen hört, lässt sich nicht mehr bebauen.)
import { BlockPermutation, BlockTypes, system, world } from "@minecraft/server";
import { sound } from "../core/fx.js";
import { guard, soon } from "../core/time.js";
import { consume, creative, inHand, wear } from "../gear/lib.js";
import { feed } from "./growth.js";
import { next, set, short } from "./ground.js";
import { tend, tends } from "./saplings.js";
import { placeSound, stackable, stacking } from "./stacks.js";

const OWN = "kingdomsatwar:";
const known = new Map();
/** Gibt es diesen Block? Dann seine Kennung. */
function kind(name) {
  if (!known.has(name)) known.set(name, BlockTypes.get(OWN + name) ? OWN + name : undefined);
  return known.get(name);
}

/** Dieselbe Lage, anderer Block (Stamm -> entrindeter Stamm). */
function turned(permutation, id) {
  const states = permutation.getAllStates();
  try {
    return BlockPermutation.resolve(id, states);
  } catch {
    return BlockPermutation.resolve(id);
  }
}

const TILLED = { shadow_grass: "shadow_farmland", shadow_soil: "shadow_farmland" };
const TROD = { shadow_grass: "shadow_path" };

/** Was dieses Werkzeug hier tut: eine Aufgabe oder nichts. */
function work(player, item, b, face) {
  const id = item.typeId, name = short(b.typeId), own = b.typeId.startsWith(OWN);
  if (stackable(id)) {
    const more = stacking(id, b, face);
    return more && (() => {
      if (!set(more.at, more.states)) return;
      sound(b.dimension, placeSound(id), more.at.center(), { pitch: 0.8 });
      if (!creative(player)) consume(player);
    });
  }
  if (id === "minecraft:bone_meal" && tends(b)) {
    return () => {
      tend(b, creative(player));
      if (!creative(player)) consume(player);
    };
  }
  if (!own) return undefined;
  if (id === "minecraft:bone_meal") {
    const grown = feed(b, face, true);
    return grown && (() => {
      if (!feed(b, face)) return;
      if (!creative(player)) consume(player);
    });
  }
  if (item.hasTag("minecraft:is_axe")) {
    const bare = kind(`stripped_${name}`);
    return bare && (() => {
      b.setPermutation(turned(b.permutation, bare));
      sound(b.dimension, "AXE_STRIP", b.center());
      wear(player);
    });
  }
  const above = next(b, "Up");
  if (face === "Down" || !above?.isAir) return undefined;
  const [into, noise] = item.hasTag("minecraft:is_hoe") ? [TILLED[name], "HOE_TILL"] : item.hasTag("minecraft:is_shovel") ? [TROD[name], "SHOVEL_FLATTEN"] : [];
  return into && (() => {
    b.setType(OWN + into);
    sound(b.dimension, noise, b.center());
    wear(player);
  });
}

/** Wer die Taste gedrückt hält, baut weiter – so schnell, wie das Spiel sonst Blöcke setzt. */
const PAUSE = 4;
const last = new Map();
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Hand am Block", event => {
  const { player, itemStack, block, blockFace } = event;
  if (!itemStack || event.cancel) return;
  const task = work(player, itemStack, block, blockFace);
  if (!task) return;
  event.cancel = true;
  if (system.currentTick - (last.get(player.id) ?? -PAUSE) < PAUSE) return;
  last.set(player.id, system.currentTick);
  // (nur mit demselben Stück in der Hand: Wer im selben Augenblick auf der Schnellleiste weiterspringt, dem nähme das Verbrauchen sonst sein Schwert)
  soon(() => player.isValid && inHand(player)?.typeId === itemStack.typeId && task(), "Hand am Block");
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => last.delete(playerId));
