// Feenreich und Moore: Dornenwicht (Hieb mit Gift, Dornensalve), Fee (tanzt für eine Blume und schenkt Feenstaub), Irrlichter (das im Moor verblasst am
// Morgen, das im Feenreich führt zu alten Mauern) und Sternenrochen (flieht, wenn man ihn trifft).
import { ItemStack, system } from "@minecraft/server";
import { consume, touch } from "../../companions/touch.js";
import { play, pose } from "../../core/body.js";
import { particle } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { groundY } from "../../core/ray.js";
import { isDay, underSky } from "../../core/sky.js";
import { later } from "../../core/time.js";
import { clamp, dist, norm, rand, randInt, sub } from "../../core/vec.js";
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
      clip: "volley", windup: 14, recover: 7, cooldown: [56, 50], first: 40, reach: [6, 20], sight: true,
      act(f) {
        const { mob, target } = f;
        if (!target?.isValid) return false;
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
const sated = new Map();
touch(FAIRY, [{
  name: "gift",
  when: ({ item }) => FLOWER.test(item?.typeId ?? ""),
  run({ entity, player }) {
    const at = entity.location;
    // Sie mag nicht zweimal hintereinander beschenkt werden
    if (system.currentTick < (sated.get(entity.id) ?? 0)) return dust(entity.dimension, middle(entity), 0x8a8a8a, { count: 4, wide: 0.15, high: 0.15 });
    consume(player);
    sated.set(entity.id, system.currentTick + randInt(2400, 3600));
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
kind(FAIRY, { die: mob => void sated.delete(mob.id) });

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

/** Kennung -> { goal, player, searchAt }: wohin das Feen-Irrlicht gerade jemanden führt. */
const guides = new Map();
/** Was in der Nähe steht (sieben Schollen weit), zu dem führt es – jeden nur einmal. */
function treasure(mob, state) {
  const now = system.currentTick;
  if (state.goal || now < state.searchAt) return state.goal;
  state.searchAt = now + randInt(100, 160);
  const [place] = placesNear(mob.dimension, mob.location, 112);
  return (state.goal = place && { x: place.x, y: place.y, z: place.z });
}
kind("kingdomsatwar:fae_wisp", {
  every: 6,
  tick(mob) {
    if (nearestDistance(mob) > 40) return void guides.delete(mob.id);
    let state = guides.get(mob.id);
    if (!state) guides.set(mob.id, (state = { searchAt: system.currentTick + randInt(20, 80) }));
    const at = mob.location, goal = treasure(mob, state);
    if (!goal) return;
    const here = players().filter(p => p.dimension === mob.dimension.id && p.player.isValid && p.fair).sort((a, b) => dist(a.at, at) - dist(b.at, at))[0];
    const gap = here ? dist(here.at, at) : Infinity, left = Math.hypot(goal.x - at.x, goal.z - at.z);
    if (gap > (state.leads ? 40 : 18)) return void (state.leads = false);
    state.leads = true;
    if (left < 5 && gap < 9) {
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
    guides.set(mob.id, { searchAt: system.currentTick + 1200 });
  },
  die: mob => void guides.delete(mob.id),
});

// ------------------------------------------------------------------------------------------- Sternenrochen
kind("kingdomsatwar:star_ray", {
  hurt(mob, event) {
    const from = event.damageSource.damagingEntity?.location;
    if (!from || mob.getComponent("minecraft:rideable")?.getRiders().length) return;
    const way = norm({ ...sub(mob.location, from), y: 0 });
    drift(mob, { x: way.x * 0.36, y: 0.08, z: way.z * 0.36 }, 120);
  },
});
