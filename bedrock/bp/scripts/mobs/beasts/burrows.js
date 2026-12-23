// Woher Kobolde kommen (3.4.2): Wer lange genug in der Tiefe zu tun hat, hinter dem gräbt sich ab und zu einer aus dem Boden – nie, wo man hinsieht,
// nie auf Gebautem und nur, wo er auch bis zu ihm käme.
import { world } from "@minecraft/server";
import { everyone } from "../../core/everyone.js";
import { all } from "../../core/kinds.js";
import { clear } from "../../core/ray.js";
import { every, job } from "../../core/time.js";
import { dist, facing } from "../../core/vec.js";
import { search, standNear } from "../../core/walk.js";
import { valid } from "../foes.js";
import { digUp } from "./kobold.js";

const SETTLE = 1200, CHECK = 600, ODDS = 8, PAUSE = 3600, CROWD = 40, LOW = 56;
const NATURAL = /^minecraft:(stone|granite|diorite|andesite|tuff|calcite|deepslate|dirt|coarse_dirt|dirt_with_roots|podzol|mud|gravel|sand|red_sand|cobblestone|mossy_cobblestone|cobbled_deepslate|moss_block|dripstone_block)$|_ore$/;
/** Spieler -> { below: so lange ist er schon unten, rest: so lange kommt keiner mehr } */
const states = new Map();

const dark = (dimension, at) => {
  try {
    return dimension.getSkyLightLevel(at) === 0;
  } catch {
    return false;
  }
};
export const underground = player => player.location.y <= LOW && player.dimension.id === "minecraft:overworld" && valid(player) && dark(player.dimension, player.getHeadLocation());

/** Sucht einen Platz hinter dem Rücken des Spielers (sonst neben ihm) und lässt dort einen Kobold heraus. */
export function* emerge(player, then) {
  const { dimension } = player, at = player.location, back = player.getRotation().y + 180, eye = player.getHeadLocation(), view = player.getViewDirection();
  for (let i = 0; i < 24; i++) {
    const way = facing(back + (Math.random() - 0.5) * (i < 14 ? 150 : 300)), far = 6 + Math.random() * 7;
    const spot = standNear(dimension, { x: at.x + way.x * far, y: at.y, z: at.z + way.z * far }, { to: 1, up: 3, down: 3 });
    yield;
    if (!spot || !player.isValid || dist(spot, at) < 5 || !dark(dimension, { ...spot, y: spot.y + 0.5 })) continue;
    if (!NATURAL.test(dimension.getBlock({ x: spot.x, y: spot.y - 0.5, z: spot.z })?.typeId ?? "")) continue;
    const to = { x: spot.x - eye.x, y: spot.y + 0.5 - eye.y, z: spot.z - eye.z }, len = Math.hypot(to.x, to.y, to.z);
    if ((to.x * view.x + to.y * view.y + to.z * view.z) / len > 0.35 && clear(dimension, eye, { ...spot, y: spot.y + 0.5 })) continue;
    const path = yield* search(dimension, spot, at, { reach: 2, limit: 500 });
    if (!path.reached || !player.isValid) continue;
    then?.(digUp(dimension, spot, back));
    return;
  }
}

every(20, () => {
  for (const player of everyone()) {
    if (!player.isValid) continue;
    let state = states.get(player.id);
    if (!state) states.set(player.id, (state = { below: 0, rest: 0 }));
    if (state.rest > 0) state.rest -= 20;
    if (!underground(player)) {
      state.below = 0;
      continue;
    }
    state.below += 20;
    if (state.below < SETTLE || state.rest > 0 || state.below % CHECK || Math.random() * ODDS >= 1 || !world.gameRules.doMobSpawning || world.getDifficulty() === "Peaceful") continue;
    if (all("kingdomsatwar:kobold").some(e => dist(e.location, player.location) < CROWD)) continue;
    job(emerge(player, () => void (state.rest = PAUSE)), "Kobold gräbt sich heraus");
  }
}, "Kobolde");
world.afterEvents.playerLeave.subscribe(({ playerId }) => states.delete(playerId));
