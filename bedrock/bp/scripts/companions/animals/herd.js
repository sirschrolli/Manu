// Kleinigkeiten, die Herden gemeinsam haben: Wer zusammen erscheint, ist von einer Art; Gras fressen.
import { particle, sound } from "../../core/fx.js";
import { play } from "../../core/body.js";
import { later } from "../../core/time.js";
import { chance } from "../../core/vec.js";
import { isYoung } from "../pets.js";

const LOOK = "kingdomsatwar:look";
/** Eine Schar ist eine Art (für `spawn`): Alle richten sich nach dem Ältesten in ihrer Nähe. */
export function likeTheOthers(state, cause, range = 12) {
  if (cause === "Born") return;
  later(1, () => {
    const { pet } = state;
    if (!pet.isValid) return;
    const [first] = pet.dimension.getEntities({ type: pet.typeId, location: pet.location, maxDistance: range }).sort((a, b) => Number(BigInt(a.id) - BigInt(b.id)));
    if (first && first.id !== pet.id) pet.setProperty(LOOK, first.getProperty(LOOK));
  }, "Herde");
}

const GRASS = "minecraft:grass_block", BLADES = new Set(["minecraft:short_grass", "minecraft:tall_grass", "minecraft:fern"]);
/** Senkt den Kopf und grast (EatBlockGoal): Dann ist der Halm fort oder das Gras nur noch Erde. `ticks`: so lange dauert es, `often`: im Mittel alle so viele Ticks. */
export function graze(state, clip, step, often = 500) {
  const { pet } = state;
  if (state.grazing || !chance(step / (isYoung(pet) ? 60 : often)) || !pet.isOnGround) return false;
  const v = pet.getVelocity(), at = pet.location;
  if (Math.hypot(v.x, v.z) > 0.02) return false;
  const halm = pet.dimension.getBlock({ x: at.x, y: at.y + 0.1, z: at.z }), ground = pet.dimension.getBlock({ x: at.x, y: at.y - 0.4, z: at.z });
  if (!BLADES.has(halm?.typeId) && ground?.typeId !== GRASS) return false;
  state.grazing = true;
  const ticks = play(pet, clip, { quiet: true });
  pet.addEffect("slowness", ticks, { amplifier: 6, showParticles: false });
  later(ticks - 8, () => {
    state.grazing = false;
    if (!pet.isValid || !halm.isValid) return;
    const blade = BLADES.has(halm.typeId), eaten = blade ? halm : ground;
    if (!blade && eaten.typeId !== GRASS) return;
    particle(pet.dimension, "block", { x: at.x, y: at.y + 0.2, z: at.z }, { block: eaten, count: 6, spread: 0.25, speed: 0.06 });
    sound(pet.dimension, "dig.grass", at, { volume: 0.5 });
    if (chance(0.4)) eaten.setType(blade ? "minecraft:air" : "minecraft:dirt");
  }, "Grasen");
  return true;
}
/** Aufgeschreckt: Der Kopf ist wieder oben. */
export function startled(state) {
  if (!state.grazing) return;
  state.grazing = false;
  state.pet.removeEffect("slowness");
}
