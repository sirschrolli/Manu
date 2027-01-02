// Feenreich und Moore: Dornenwicht (Hieb mit Gift, Dornensalve), Fee (tanzt für eine Blume und schenkt Feenstaub), Irrlichter (das im Moor verblasst am
// Morgen, das im Feenreich führt zu alten Mauern).
import { BlockVolume, ItemStack, system, world } from "@minecraft/server";
import { consume, touch } from "../../companions/touch.js";
import { play, pose } from "../../core/body.js";
import { particle } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { groundY } from "../../core/ray.js";
import { isDay, underSky } from "../../core/sky.js";
import { book } from "../../core/store.js";
import { guard, later } from "../../core/time.js";
import { clamp, dist, norm, rand, randInt } from "../../core/vec.js";
import { placesNear } from "../../world/places.js";
import { beast } from "../fight.js";
import { nearestDistance, players } from "../foes.js";
import { dust, own, sparks } from "../fx.js";
import { fan } from "../shots.js";
import { middle } from "../strike.js";
import { drift, effect, slow } from "./lib.js";

beast("kingdomsatwar:thorn_wight", {
  color: 0x5a7a2a,
  arts: {
    volley: {
      clip: "volley", windup: 14, recover: 7, cooldown: [140, 100], first: 80, reach: [6, 20], sight: true,
      act(f) {
        const { mob, target } = f;
        if (!target?.isValid) return false;
        own(mob, "volley", 1, rand(0.9, 1.1));
        const from = f.beside(0, 0.4, 0.8), at = target.location, dx = at.x - from.x, dz = at.z - from.z, flat = Math.hypot(dx, dz) || 1;
        const dy = at.y + 1.2 - from.y + flat * 0.12, len = Math.hypot(dx, dy, dz), side = Math.atan(0.014 * 10) * 180 / Math.PI;
        fan(mob, "THORN", from, { x: dx / len * 1.5, y: dy / len * 1.5, z: dz / len * 1.5 }, [-side, 0, side], 4, { hit: victim => effect(victim, "poison", 50) }, 0.35);
        particle(f.dimension, "kingdomsatwar:fae_spark", middle(mob, 0.75), { count: 8, spread: 0.4, speed: 0.04 });
        return false;
      },
    },
  },
  struck(f, victim) {
    if (f.phase !== "idle") return;
    play(f.mob, "slash");
    effect(victim, "poison", 60);
    slow(victim, 40);
  },
});

// ------------------------------------------------------------------------------------------- Feen
const FAIRY = "kingdomsatwar:fairy", DANCE = 50;
const FLOWER = /^minecraft:(dandelion|golden_dandelion|open_eyeblossom|closed_eyeblossom|poppy|blue_orchid|allium|azure_bluet|red_tulip|orange_tulip|white_tulip|pink_tulip|oxeye_daisy|cornflower|lily_of_the_valley|wither_rose|torchflower)$|^kingdomsatwar:(lavender|garden_rose|fire_lily|frost_flower|moonflower|grove_bell|life_blossom)$/;
const SATED = "kaw:sated";
touch(FAIRY, [{
  name: "gift",
  when: ({ item }) => FLOWER.test(item?.typeId ?? ""),
  run({ entity, player }) {
    const at = entity.location;
    // Sie mag nicht zweimal hintereinander beschenkt werden (zwei bis drei Minuten; das weiß sie auch noch, wenn man zwischendurch fort war)
    if (Date.now() < (entity.getDynamicProperty(SATED) ?? 0)) return dust(entity.dimension, middle(entity), 0x8a8a8a, { count: 4, wide: 0.15, high: 0.15 });
    consume(player);
    entity.setDynamicProperty(SATED, Date.now() + randInt(120, 180) * 1000);
    pose(entity, "dancing", true);
    later(DANCE, () => entity.isValid && pose(entity, "dancing", false), "Feentanz");
    own(entity, "gift", 0.9, 1);
    for (let i = 0; i < 3; i++) particle(entity.dimension, "minecraft:heart_particle", { x: at.x + rand(-0.25, 0.25), y: at.y + rand(0.6, 1), z: at.z + rand(-0.25, 0.25) });
    particle(entity.dimension, "kingdomsatwar:fae_spark", middle(entity), { count: 24, spread: 0.4, speed: 0.02 });
    const gift = entity.dimension.spawnItem(new ItemStack("kingdomsatwar:fae_dust"), middle(entity, 0.4)), to = player.location;
    gift.clearVelocity();
    gift.applyImpulse({ x: (to.x - at.x) * 0.08, y: 0.15, z: (to.z - at.z) * 0.08 });
    return undefined;
  },
}]);

// (endete die Welt mitten in ihrem Tanz, tanzte sie sonst bis zur nächsten Blume)
kind(FAIRY, { load: fairy => pose(fairy, "dancing", false) });

// ------------------------------------------------------------------------------------------- Irrlichter
const fading = new Map();
kind("kingdomsatwar:will_o_wisp", {
  every: 20,
  tick(mob) {
    // Bei Tageslicht verblasst es und verschwindet
    if (!isDay(mob) || mob.nameTag || !underSky(mob)) return void fading.delete(mob.id);
    const seconds = (fading.get(mob.id) ?? 0) + 1;
    fading.set(mob.id, seconds);
    if (seconds < 3 || Math.random() > 0.4) return;
    fading.delete(mob.id);
    sparks(mob.dimension, middle(mob), 0x9af0d8, { count: 20, wide: 0.3, high: 0.3, speed: 0.8 });
    own(mob, "vanish", 0.8, 1.2);
    mob.remove();
  },
  die: mob => void fading.delete(mob.id),
});

/** Kennung -> { goal, player, searchAt, ring }: wohin das Feen-Irrlicht gerade jemanden führt. */
const guides = new Map();
/** Ruinentruhen, die schon jemand geöffnet oder zu denen schon ein Irrlicht geführt hat („x,y,z“, die letzten 400). */
const known = book("kaw:fae_chests", () => []);
const spotOf = ({ x, y, z }) => `${x},${y},${z}`;
export const isFound = at => known.data.includes(spotOf(at));
function cross(at) {
  if (isFound(at)) return;
  known.data.push(spotOf(at));
  known.data.splice(0, known.data.length - 400);
  known.touch();
}
world.afterEvents.playerInteractWithBlock.subscribe(guard("Ruinentruhe", ({ block }) => {
  if (block.isValid && block.typeId === "minecraft:chest" && block.dimension.id === "kingdomsatwar:fae_realm") cross(block.location);
}));
/** Die Chunks ringsum (sieben weit wie in Java), die nächsten zuerst: Jedes Mal sieht es sich fünf davon an – so findet es die nächste Truhe, ohne je zu bremsen, und weiß nach
 *  vierzehn Sekunden, wenn keine da ist. */
const RINGS = Array.from({ length: 225 }, (_, i) => [i % 15 - 7, Math.floor(i / 15) - 7]).sort((a, b) => Math.hypot(...a) - Math.hypot(...b));
/** Eine Ruinentruhe steht zwischen Mondsteinziegeln (die eines Spielers meist nicht). */
const MOONSTONE = { includeTypes: ["bricks", "brick_slab", "brick_stairs"].map(part => `kingdomsatwar:moonstone_${part}`) };
const box = (at, wide, low, high, more = 0) => new BlockVolume({ x: at.x - wide, y: at.y - low, z: at.z - wide }, { x: at.x + wide + more, y: at.y + high, z: at.z + wide + more });
function ruin(mob, state) {
  const { dimension, location: at } = mob, y = Math.floor(at.y);
  for (let n = 0; n < 5; n++) {
    const [dx, dz] = RINGS[state.ring++] ?? [];
    if (dx === undefined) return undefined;
    try {
      const chunk = { x: (Math.floor(at.x / 16) + dx) * 16, y, z: (Math.floor(at.z / 16) + dz) * 16 };
      for (const spot of dimension.getBlocks(box(chunk, 0, 28, 28, 15), { includeTypes: ["minecraft:chest"] }, true).getBlockLocationIterator()) {
        if (!isFound(spot) && dimension.containsBlock(box(spot, 2, 1, 1), MOONSTONE, true)) return { x: spot.x + 0.5, y: spot.y + 1.5, z: spot.z + 0.5, chest: { x: spot.x, y: spot.y, z: spot.z } };
      }
    } catch {
      // dieser Chunk ist nicht geladen
    }
  }
  return undefined;
}
/** Zur nächsten Ruinentruhe, die noch niemand geöffnet hat; steht weit und breit keine, zum nächsten Bauwerk. */
function treasure(mob, state) {
  const now = system.currentTick;
  if (state.goal?.chest && isFound(state.goal.chest)) state.goal = undefined;
  if (state.goal || now < state.searchAt) return state.goal;
  state.goal = ruin(mob, state);
  if (state.goal || state.ring < RINGS.length) return state.goal;
  Object.assign(state, { ring: 0, searchAt: now + randInt(600, 900) });
  const [place] = placesNear(mob.dimension, mob.location, 112);
  return (state.goal = place && { x: place.x, y: place.y, z: place.z });
}
kind("kingdomsatwar:fae_wisp", {
  every: 6,
  tick(mob) {
    if (nearestDistance(mob) > 40) return void guides.delete(mob.id);
    let state = guides.get(mob.id);
    if (!state) guides.set(mob.id, (state = { searchAt: system.currentTick + randInt(20, 80), ring: 0 }));
    const at = mob.location, goal = treasure(mob, state);
    if (!goal) return;
    const here = players().filter(p => p.dimension === mob.dimension.id && p.player.isValid && p.player.getGameMode() !== "Spectator").sort((a, b) => dist(a.at, at) - dist(b.at, at))[0];
    const gap = here ? dist(here.at, at) : Infinity, left = Math.hypot(goal.x - at.x, goal.z - at.z);
    if (gap > (state.leads ? 40 : 18)) return void (state.leads = false);
    state.leads = true;
    if (left < (goal.chest ? 2.5 : 5) && gap < 9) {
      if (goal.chest) cross(goal.chest);
      particle(mob.dimension, "kingdomsatwar:fae_spark", middle(mob), { count: 40, spread: 0.6, speed: 0.04 });
      own(mob, "gift", 0.8, 1.3, "fairy");
      guides.delete(mob.id);
      mob.remove();
      return;
    }
    // es wartet, bis man nachkommt
    if (gap > 12) return drift(mob, { x: 0, y: 0, z: 0 });
    const way = norm({ x: goal.x - at.x, y: 0, z: goal.z - at.z }), speed = gap < 6 ? 0.2 : 0.12;
    const floor = groundY(mob.dimension, { x: at.x + way.x * 2, y: at.y + 1, z: at.z + way.z * 2 }, 4, 12) ?? at.y - 2;
    drift(mob, { x: way.x * speed, y: clamp((floor + 2.4 - at.y) * 0.12, -0.12, 0.2), z: way.z * speed });
  },
  hurt(mob) {
    // wer es schlägt, den führt es nicht mehr
    guides.set(mob.id, { searchAt: system.currentTick + 1200, ring: 0 });
  },
  die: mob => void guides.delete(mob.id),
});
