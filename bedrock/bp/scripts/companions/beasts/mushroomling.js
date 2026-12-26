// Der Pilzling (MushroomlingEntity): duckt sich unter seinen Hut, wenn jemand zu nah kommt. Wer ihn schlägt, bekommt eine Wolke Sporen ab. Zahm
// (ein Pilz) heilt er: Ist sein Herr schwer verwundet, hüllt er ihn in heilende Sporen – ihn und seine anderen Begleiter.
import { hasPose, pose } from "../../core/body.js";
import { alive, around, effect, heal, health } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { now } from "../../core/time.js";
import { chance, dist, rand, randInt } from "../../core/vec.js";
import { isTame, ownerId } from "../bond.js";
import { intruder } from "../creatures.js";
import { SIT, modeOf, order, pet } from "../pets.js";

const MUSHROOMLING = "kingdomsatwar:mushroomling";
/** Höchstens alle halbe Minute, wenn der Herr unter 65 % seines Lebens ist und bis zehn Blöcke nah. */
const HEAL_PAUSE = 600, BELOW = 0.65, REACH = 10, PUFF_PAUSE = 60;

function hide(state, ticks) {
  state.hides = Math.max(0, ticks);
  const on = ticks > 0;
  if (on === hasPose(state.pet, "hide")) return;
  pose(state.pet, "hide", on);
  state.pet.triggerEvent(on ? "kaw:halt" : "kaw:go");
}

/** Heilende Sporen für seinen Herrn. */
export function mend(state, owner) {
  const { pet: me } = state, h = owner && health(owner);
  if (!h || now() < (state.mends ?? 0) || dist(me.location, owner.location) > REACH || h.currentValue > h.effectiveMax * BELOW) return false;
  state.mends = now() + HEAL_PAUSE;
  effect(owner, "regeneration", 100, 1);
  for (const friend of around(owner.dimension, owner.location, 8, me, e => ownerId(e) === owner.id)) heal(friend, 4, { plain: true });
  sound(me.dimension, "entity.mushroomling.puff", me.location, { volume: 0.9, pitch: 1.4 });
  const { x, y, z } = owner.location;
  particle(me.dimension, "kingdomsatwar:fae_spark", { ...me.location, y: me.location.y + 0.9 }, { count: 14, spread: 0.4, speed: 0.03 });
  particle(me.dimension, "happy_villager", { x, y: y + 1, z }, { count: 12, spread: 0.45, speed: 0.02 });
  particle(me.dimension, "heart", { x, y: y + 2, z }, { count: 3, spread: 0.3 });
  return true;
}
/** Abwehr: Wer daneben steht, dem wird schwindlig und schwer – nur dem Herrn und seinen Leuten nicht. */
function puff(state) {
  const { pet: me } = state, owner = ownerId(me), high = { ...me.location, y: me.location.y + 0.8 };
  if (now() < (state.puffs ?? 0)) return;
  state.puffs = now() + PUFF_PAUSE;
  sound(me.dimension, "entity.mushroomling.puff", me.location, { volume: 0.9, pitch: rand(0.9, 1.1) });
  particle(me.dimension, "kingdomsatwar:boss_spore", high, { count: 12, spread: 0.5, speed: 0.02 });
  particle(me.dimension, "kingdomsatwar:fae_spark", high, { count: 10, spread: 0.6, speed: 0.03 });
  for (const other of around(me.dimension, me.location, 3, me, e => e.typeId !== MUSHROOMLING && (owner === undefined || e.id !== owner && ownerId(e) !== owner))) {
    effect(other, "nausea", 120);
    effect(other, "slowness", 60, 1);
  }
}

pet(MUSHROOMLING, {
  food: ["minecraft:red_mushroom", "minecraft:brown_mushroom"], chance: 3, heal: 4, rest: "hide", hint: "kaw.begleiter.mushroomling.hint",
  eats: state => sound(state.pet.dimension, "entity.mushroomling.ambient", state.pet.location, { volume: 0.9, pitch: 1.3 }),
  hurt(state) {
    if (!alive(state.pet)) return;
    puff(state);
    if (!isTame(state.pet)) hide(state, 0);
    state.fright = now() + 200;
  },
  tick(state, owner) {
    const { pet: me } = state;
    if (chance(10 / 36)) particle(me.dimension, "kingdomsatwar:fae_spark", { x: me.location.x + rand(-0.3, 0.3), y: me.location.y + 0.85, z: me.location.z + rand(-0.3, 0.3) }, { motion: { x: 0, y: 0.01, z: 0 } });
    if (isTame(me)) {
      // sitzt er unter dem Hut, kommt er zum Heilen kurz hervor
      if (owner && mend(state, owner) && modeOf(me) === SIT) order(state, SIT);
      return;
    }
    if (state.hides) hide(state, state.hides - 10);
    else if (now() > (state.fright ?? 0) && chance(0.6) && intruder(me, 5)) hide(state, randInt(60, 160));
  },
});
