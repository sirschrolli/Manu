// Der Flamingo (FlamingoEntity): steht in Scharen im flachen Wasser, gründelt mit dem Kopf nach unten, ruht auf einem Bein – nachts lange. Kommt
// jemand näher, läuft er davon; ist man ihm dicht auf den Fersen, fliegt er auf und landet bald wieder im Wasser.
import { play, pose } from "../../core/body.js";
import { stopWalk, walkTo } from "../../core/walk.js";
import { chance, dist, randInt } from "../../core/vec.js";
import { bird, isDay, perch, wake } from "../birds.js";
import { creature, intruder } from "../creatures.js";
import { isYoung } from "../pets.js";
import { likeTheOthers } from "./herd.js";

const FLAMINGO = "kingdomsatwar:flamingo";
/** So nah lässt er niemanden heran; so weit sucht er seine Schar, so nah will er bei ihr sein. */
const SHY = 7, FLOCK = 20, CLOSE = 5;
const LAND = /sand$|dirt$|^minecraft:(mud|gravel|grass_block)$/;

bird(FLAMINGO, {
  cruise: 0.42, radius: 7, height: 6, air: [80, 140], ground: [4000, 8000], flee: 3.5, water: true, rest: "rest",
  flap: ["entity.flamingo.flap", 0.8], cry: "call",
  // am liebsten flaches Wasser: darunter ist gleich fester Grund
  spot: (id, block) => (block.isLiquid ? (block.below()?.isLiquid ?? true ? undefined : 3) : LAND.test(id) ? 0 : undefined),
});
/** Fängt etwas an, wobei er stehen bleibt (`feed` gründeln, `rest` ruhen), oder hört damit auf. */
function settleDown(state, what, ticks = 0) {
  const { pet } = state;
  if (state.does && state.does !== what) pose(pet, state.does, false);
  if (what) pose(pet, what, true);
  if (!!state.does !== !!what && !state.air) pet.triggerEvent(what ? "kaw:halt" : "kaw:go");
  state.does = what;
  state.left = ticks;
}
creature(FLAMINGO, {
  every: 10,
  spawn: likeTheOthers,
  load: wake,
  hurt: state => settleDown(state, undefined),
  tick(state) {
    const { pet: bird } = state;
    if (state.does && intruder(bird, SHY)) settleDown(state, undefined);
    perch(state);
    if (state.air) {
      if (state.does) settleDown(state, undefined);
      return void pose(bird, "wading", false);
    }
    const wet = bird.isInWater, day = isDay();
    pose(bird, "wading", wet);
    if (state.does) {
      if ((state.left -= 10) <= 0 || state.does === "feed" && !wet) settleDown(state, undefined);
      return;
    }
    if (chance(10 / 400)) play(bird, "call");
    if (wet && day && chance(10 / 120)) return settleDown(state, "feed", randInt(80, 240));
    if (!isYoung(bird) && (!day || chance(10 / 400))) return settleDown(state, "rest", day ? randInt(200, 600) : 1200);
    if (state.follows) {                                                    // auf dem Weg zu seiner Schar
      const { mate } = state.follows;
      if ((state.follows.left -= 10) <= 0 || !mate.isValid || dist(mate.location, bird.location) < 3) {
        state.follows = undefined;
        stopWalk(bird);
      }
      return;
    }
    if (!chance(10 / 80)) return;
    const others = bird.dimension.getEntities({ type: FLAMINGO, location: bird.location, maxDistance: FLOCK }).filter(e => e.id !== bird.id).sort((a, b) => dist(a.location, bird.location) - dist(b.location, bird.location));
    if (!others.length || dist(others[0].location, bird.location) < CLOSE) return;
    state.follows = { mate: others[0], left: 200 };
    walkTo(bird, others[0].location, { speed: 0.13, reach: 2.5 });
  },
});
