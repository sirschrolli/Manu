// Der Schmetterling (ButterflyEntity): gaukelt über seiner Wiese, setzt sich auf Blumen und Gräser und klappt dort die Flügel auf und zu. Wer nicht
// schleicht, scheucht ihn auf. Nachts und bei Regen sitzt er still.
// Gelenkt wird er nur jeden vierten Tick und nur, wenn ihn jemand sieht: Ein kleiner Stoß in die neue Richtung, dazwischen trägt ihn der Schwung.
import { BlockTypes, BlockVolume } from "@minecraft/server";
import { hasPose, pose } from "../../core/body.js";
import { everyone } from "../../core/everyone.js";
import { raining } from "../../core/sky.js";
import { every, guard } from "../../core/time.js";
import { chance, dist, flat, rand, randInt, yawTo } from "../../core/vec.js";
import { isDay } from "../birds.js";
import { creature, creatures, intruder } from "../creatures.js";
import { groundAt } from "../wings.js";

const BUTTERFLY = "kingdomsatwar:butterfly";
/** Weite der Suche nach einem Sitz, Störung, nach so vielen Ticks sucht er einen, so lange sitzt er; Schwung je Stoß. */
const SEARCH = 6, DISTURB = 2.5, FLY = 140, SIT = [100, 400], STEP = 4, SPEED = 0.15;

const FLOWER = /dandelion|poppy|orchid|allium|bluet|tulip|daisy|cornflower|lily_of_the_valley|torchflower$|sunflower|lilac|rose_bush|peony|pitcher_plant|eyeblossom|wildflowers|pink_petals|cactus_flower|fire_lily|frost_flower|garden_rose|lavender|moonflower/;
const NOT = /pot|seed|crop|block|planks|leaves|wreath|bouquet/, GRASS = ["minecraft:short_grass", "minecraft:tall_grass"], HIGH = /sunflower|lilac|rose_bush|peony|pitcher_plant|tall_grass/;
let flowers;
const FLOWERS = () => (flowers ??= BlockTypes.getAll().map(type => type.id).filter(id => FLOWER.test(id) && !NOT.test(id)));
const isPerch = id => GRASS.includes(id) || FLOWERS().includes(id);

/** Eine Blume oder ein Grasbüschel in der Nähe: die nächste, Blumen zuerst. */
export function findPerch(butterfly) {
  const { dimension, location: at } = butterfly, box = new BlockVolume({ x: at.x - SEARCH, y: at.y - 4, z: at.z - SEARCH }, { x: at.x + SEARCH, y: at.y + 2, z: at.z + SEARCH });
  for (const kinds of [FLOWERS(), GRASS]) {
    let best;
    for (const spot of dimension.getBlocks(box, { includeTypes: kinds }, true).getBlockLocationIterator()) {
      const score = dist(spot, at) + rand(0, 2.5);                          // ein wenig Zufall, damit nicht alle dieselbe Blüte wählen
      if (!best || score < best.score) best = { spot, score };
    }
    if (best) return best.spot;
  }
  return undefined;
}

export function sitDown(state, seat, calm = true) {
  const { pet: butterfly } = state;
  butterfly.clearVelocity();
  butterfly.teleport(seat, { rotation: { x: 0, y: rand(-180, 180) } });
  pose(butterfly, "perch", true);
  Object.assign(state, { home: seat, sits: calm ? randInt(...SIT) : 400, goal: undefined });
}
export function fly(state) {
  pose(state.pet, "perch", false);
  Object.assign(state, { sits: undefined, flower: undefined, flown: 0, goal: undefined });
  state.pet.applyImpulse({ x: 0, y: 0.12, z: 0 });
}

/** Ein Flügelschlag weiter. */
function flutter(state) {
  const { pet: butterfly } = state, at = butterfly.location, { dimension } = butterfly;
  state.flown = (state.flown ?? 0) + STEP;
  if (state.flower) {
    const block = dimension.getBlock(state.flower);
    if (!block || !isPerch(block.typeId)) state.flower = undefined;
    else {
      const seat = { x: state.flower.x + 0.5, y: state.flower.y + (HIGH.test(block.typeId) ? 0.95 : 0.62), z: state.flower.z + 0.5 };
      if (dist(at, seat) < 0.35) return sitDown(state, seat, state.calm);
      state.goal = seat;
    }
  } else if (!state.goal || dist(at, state.goal) < 1 || chance(STEP / 40)) {
    // um sein Zuhause herum (bei den Blumen) – ist er weit davon fort, dort, wo er gerade ist
    if (!state.home || flat(state.home, at) > 24) state.home = { ...at };
    const x = state.home.x + rand(-5, 5), z = state.home.z + rand(-5, 5);
    state.goal = { x, y: groundAt(dimension, { x, y: at.y, z }) + rand(0.6, 2.8), z };
  }
  const { goal } = state, far = Math.max(0.05, dist(goal, at)), pace = state.flower ? Math.min(SPEED, 0.04 + far * 0.08) : SPEED;
  const wanted = { x: (goal.x - at.x) / far * pace + rand(-0.05, 0.05), y: (goal.y - at.y) / far * pace + rand(-0.06, 0.07), z: (goal.z - at.z) / far * pace + rand(-0.05, 0.05) }, v = butterfly.getVelocity();
  butterfly.applyImpulse({ x: (wanted.x - v.x) * 0.7, y: (wanted.y - v.y) * 0.8, z: (wanted.z - v.z) * 0.7 });
  if (Math.hypot(wanted.x, wanted.z) > 0.02) butterfly.setRotation({ x: 0, y: yawTo(at, { x: at.x + wanted.x, z: at.z + wanted.z }) });
  return undefined;
}

const flying = new Set();
every(STEP, () => {
  for (const state of flying) guard("Schmetterling", () => {
    if (!state.pet.isValid || state.sits !== undefined) flying.delete(state);
    else flutter(state);
  })();
}, "Schmetterlinge");
creature(BUTTERFLY, {
  every: 20,
  load(state) {
    if (hasPose(state.pet, "perch")) state.sits = randInt(...SIT);
  },
  hurt: state => state.sits !== undefined && fly(state),
  tick(state) {
    const { pet: butterfly } = state;
    const seen = everyone().some(p => p.dimension.id === butterfly.dimension.id && dist(p.location, butterfly.location) < 40);
    if (!seen) return void flying.delete(state);
    const calm = (state.calm = isDay() && !raining(butterfly));
    if (state.sits !== undefined) {
      state.sits -= 20;
      if (intruder(butterfly, DISTURB) || calm && state.sits <= 0) fly(state);
      else return;
    }
    flying.add(state);
    if (!state.flower && (!calm || state.flown > FLY && chance(20 / 30))) state.flower = findPerch(butterfly);
  },
});
export const flutterers = () => [...creatures()].filter(state => state.pet.isValid && state.pet.typeId === BUTTERFLY);
