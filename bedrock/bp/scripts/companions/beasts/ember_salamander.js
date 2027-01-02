// Der Glutsalamander (EmberSalamanderEntity): feuerfest, läuft über Lava, sonnt sich an Glut und Magma. Wer ihn schlägt, verbrennt sich; Wasser
// löscht ihn. Zahm (Magmacreme) kämpft er mit brennendem Biss.
import { hasPose, pose } from "../../core/body.js";
import { afterDamage } from "../../core/damage.js";
import { particle, sound } from "../../core/fx.js";
import { chance, dist, rand, randInt } from "../../core/vec.js";
import { isTame } from "../bond.js";
import { SIT, isYoung, modeOf, pet } from "../pets.js";
import { onTarget, targetOf } from "../targets.js";

const SALAMANDER = "kingdomsatwar:ember_salamander";
const HOT = /^minecraft:(lava|flowing_lava|magma|fire|soul_fire|campfire|soul_campfire)$/;

/** Ist Glut in der Nähe? Zwölf Stichproben, damit die Suche nichts kostet. */
function nearHeat(entity) {
  const at = entity.location;
  if (HOT.test(entity.dimension.getBlock(at)?.typeId ?? "")) return true;
  for (let i = 0; i < 12; i++) {
    const block = entity.dimension.getBlock({ x: at.x + randInt(-3, 3), y: at.y + randInt(-2, 1), z: at.z + randInt(-3, 3) });
    if (block && HOT.test(block.typeId)) return true;
  }
  return false;
}
function bask(state, ticks) {
  const on = ticks > 0;
  state.basks = Math.max(0, ticks);
  if (on === hasPose(state.pet, "bask")) return;
  pose(state.pet, "bask", on);
  if (!isTame(state.pet) || modeOf(state.pet) !== SIT) state.pet.triggerEvent(on ? "kaw:halt" : isTame(state.pet) ? "kaw:be_follow" : "kaw:go");
}

const FIREPROOF = entity => entity.hasComponent("minecraft:fire_immune") || !!entity.getEffect("fire_resistance");
const ignite = entity => entity.isValid && !FIREPROOF(entity) && entity.setOnFire(4, true);
afterDamage("Glutsalamander", ({ target, attacker, melee }) => {
  if (!attacker?.isValid || !melee) return;
  if (target.typeId === SALAMANDER && dist(attacker.location, target.location) < 4 && !FIREPROOF(attacker)) {
    ignite(attacker);
    sound(target.dimension, "entity.ember_salamander.ignite", target.location, { volume: 0.9, pitch: rand(1, 1.2) });
    particle(target.dimension, "flame", { ...target.location, y: target.location.y + 0.25 }, { count: 10, spread: 0.3, speed: 0.03 });
  } else if (attacker.typeId === SALAMANDER && target.isValid) {
    ignite(target);
    particle(target.dimension, "flame", { ...target.location, y: target.location.y + target.getAABB().extent.y }, { count: 8, spread: 0.3, speed: 0.02 });
  }
});

onTarget(SALAMANDER);
pet(SALAMANDER, {
  food: ["minecraft:magma_cream"], chance: 3, heal: 4, rest: "bask", hint: "kaw.begleiter.ember_salamander.hint",
  eats: state => sound(state.pet.dimension, "entity.ember_salamander.ambient", state.pet.location, { volume: 0.8, pitch: 1.3 }),
  hurt: state => (!isTame(state.pet) || modeOf(state.pet) !== SIT) && bask(state, 0),
  load: state => (!isTame(state.pet) || modeOf(state.pet) !== SIT) && bask(state, 0),      // (sonnte er sich, als sein Land fortging, wüsste sonst niemand, wann er aufstehen soll)
  tick(state) {
    const { pet: me } = state, glow = hasPose(me, "bask");
    if (chance(glow ? 0.6 : 0.25)) particle(me.dimension, chance(1 / 3) ? "smoke" : "small_flame", { x: me.location.x + rand(-0.25, 0.25), y: me.location.y + 0.3, z: me.location.z + rand(-0.25, 0.25) }, { motion: { x: 0, y: 0.02, z: 0 } });
    if (me.isInWater) {
      if (state.age % 20 < 10) {
        particle(me.dimension, "cloud", { ...me.location, y: me.location.y + 0.3 }, { count: 4, spread: 0.2, speed: 0.01 });
        sound(me.dimension, "FIRE_EXTINGUISH", me.location, { volume: 0.5, pitch: 1.4 });
      }
      return;
    }
    if (isTame(me) && modeOf(me) === SIT) return;
    if (state.basks) bask(state, targetOf(me) ? 0 : state.basks - 10);
    else if (!isYoung(me) && !targetOf(me) && me.isOnGround && chance(10 / 200) && nearHeat(me)) bask(state, randInt(200, 700));
  },
});
