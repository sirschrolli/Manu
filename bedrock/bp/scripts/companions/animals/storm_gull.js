// Die Sturmmöwe (StormGullEntity): kreist über der Küste, rastet auf Fels, Pfahl und Wasser – und klaut Fische aus der Hand. Nur gewöhnliche; damit
// fliegt sie davon und frisst sie nach einer halben Minute. Wer sie trifft, dem lässt sie den Fang fallen.
import { play, pose } from "../../core/body.js";
import { alive } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { particle, sound } from "../../core/fx.js";
import { now } from "../../core/time.js";
import { chance, dist, len, norm, randInt, sub } from "../../core/vec.js";
import { isFish, speciesOf } from "../../fishing/kinds.js";
import { bird, cry, perch, takeOff, wake } from "../birds.js";
import { creature } from "../creatures.js";
import { isYoung } from "../pets.js";
import { steer } from "../wings.js";

const GULL = "kingdomsatwar:storm_gull";
/** So weit sieht sie einen Fisch; so nah muss sie heran (je länger sie um die Hand kreist, desto beherzter); so lange versucht sie es. */
const SIGHT = 24, REACH = 1.4, BOLDER = 0.8, MOST = 240;
/** Pausen nach einem Raub, nach einem Fehlschlag; so lange trägt sie die Beute. */
const AFTER = [2400, 4800], AGAIN = 400, CARRY = 600;

const PLAIN = new Set(["cod", "salmon", "tropical_fish", "cooked_cod", "cooked_salmon"].map(id => `minecraft:${id}`));
/** Gewöhnliche Fische – seltene, mystische und legendäre nie. */
export const isStealable = stack => !!stack && stack.typeId !== "minecraft:pufferfish" && (isFish(stack.typeId) ? (speciesOf(stack)?.rarity ?? 9) <= 1 : PLAIN.has(stack.typeId));
const slotOf = player => player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand");
const inHand = player => slotOf(player)?.getItem();

/** Ihr Kropf: ein Platz, den das Spiel mitspeichert. Zu sehen ist der Fang im Schnabel. */
const crop = gull => gull.getComponent("minecraft:inventory")?.container;
export const carriedBy = gull => crop(gull)?.getItem(0);
function carry(state, stack) {
  const { pet: gull } = state;
  state.eat = stack ? 0 : undefined;
  crop(gull)?.setItem(0, stack);
  gull.runCommand(`replaceitem entity @s slot.weapon.mainhand 0 ${stack?.typeId ?? "air"}`);
}
function drop(state) {
  const { pet: gull } = state;
  if (state.eat === undefined) return;
  const stack = carriedBy(gull);
  if (stack) gull.dimension.spawnItem(stack, gull.location);
  carry(state, undefined);
}

/** Freie Sicht auf ihn? */
function sees(gull, player) {
  const from = gull.getHeadLocation(), way = sub(player.getHeadLocation(), from), far = len(way);
  return far < 1 || !gull.dimension.getBlockFromRay(from, norm(way), { maxDistance: far, includeLiquidBlocks: false, includePassableBlocks: false });
}
/** Hält jemand in der Nähe einen Fisch in der Hand? Dann stößt sie herab. */
export function spy(state) {
  const { pet: gull } = state;
  const victim = everyone().find(p => p.dimension.id === gull.dimension.id && dist(p.location, gull.location) < SIGHT && ["Survival", "Adventure"].includes(p.getGameMode()) && alive(p) && isStealable(inHand(p)) && sees(gull, p));
  if (!victim) return false;
  if (!state.air) takeOff(state);
  Object.assign(state, { victim, hunt: 0, spot: undefined });
  cry(state);
  return true;
}
function giveUp(state) {
  state.victim = undefined;
  if (now() >= (state.steals ?? 0)) state.steals = now() + AGAIN;
}
/** Jeden Tick im Anflug auf die Hand. */
function swoop(state) {
  const { pet: gull, victim } = state;
  if (!victim) return false;
  if (!victim.isValid || !alive(victim) || victim.dimension.id !== gull.dimension.id || ++state.hunt > MOST || state.hunt % 4 === 0 && !isStealable(inHand(victim))) {
    giveUp(state);
    return false;
  }
  const look = victim.getViewDirection(), hand = { x: victim.location.x + look.x * 0.6, y: victim.location.y + 1.1, z: victim.location.z + look.z * 0.6 };
  steer(gull, state, hand, 0.42 * 1.35, { turn: 16, ease: 0.2, slow: 1.5, lowest: 0.5, direct: 5 });
  const at = gull.location;
  if (dist({ ...at, y: at.y + 0.3 }, hand) > REACH + Math.min(1, state.hunt / 120) * BOLDER) return true;
  const slot = slotOf(victim), fish = slot?.getItem();
  if (isStealable(fish)) {
    if (slot.amount > 1) slot.amount -= 1;
    else slot.setItem(undefined);
    fish.amount = 1;
    carry(state, fish);
    play(gull, "snatch");
    // davon: hoch und weg von ihm
    const away = norm({ x: at.x - victim.location.x, y: 0, z: at.z - victim.location.z });
    state.anchor = { x: at.x + away.x * 24, y: at.y + 6, z: at.z + away.z * 24 };
    state.circle = undefined;
    state.airBudget = state.airTicks + 400;
    state.steals = now() + randInt(...AFTER);
  }
  giveUp(state);
  return true;
}

const SHORE = /sand$|gravel$|^minecraft:(stone|granite|diorite|andesite|tuff|deepslate|calcite)$|_log$|storm_stone|basalt/;
bird(GULL, {
  cruise: 0.42, radius: 10, height: 9, air: [300, 600], ground: [300, 900], flee: 4, water: true, high: 0.15,
  flap: ["entity.storm_gull.flap", 0.6], cry: "call", peck: "peck", spot: (id, block) => (block.isLiquid || SHORE.test(id) ? 0 : undefined), task: swoop,
});
creature(GULL, {
  every: 10,
  spawn: state => void (state.steals = now() + randInt(200, 1400)),
  load(state) {
    wake(state);
    state.steals = now() + randInt(200, 1400);
    if (carriedBy(state.pet)) state.eat = 0;
  },
  hurt: drop,
  die: drop,
  tick(state) {
    const { pet: gull } = state;
    perch(state);
    pose(gull, "floating", !state.air && gull.isInWater);
    if (state.eat !== undefined) {
      if ((state.eat += 10) <= CARRY) return;
      particle(gull.dimension, "item", { ...gull.location, y: gull.location.y + 0.4 }, { block: "minecraft:pink_terracotta", count: 8, spread: 0.15, speed: 0.05 });
      cry(state);
      carry(state, undefined);
    } else if (!state.victim && now() > (state.steals ?? 0) && !isYoung(gull) && chance(0.4)) spy(state);
  },
});
