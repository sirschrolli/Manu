// Der Eisenwächter eines Dorfs (wie VillageSentinels, GolemGoals und IronSentinel der Java-Mod): Einer wacht am Platz, bleibt in seinem Dorf, beschützt die
// Bewohner – wer einen schlägt, bekommt es mit ihm zu tun – und reicht ihnen tagsüber eine Mohnblume. Vampire: events/vampire/villages.js.
import { world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { afterDamage } from "../core/damage.js";
import { all, kind } from "../core/kinds.js";
import { later } from "../core/time.js";
import { chance, dist, yawTo } from "../core/vec.js";
import { seen, standNear } from "../core/walk.js";
import { nudge } from "../core/nudge.js";
import { OWN_GOLEM } from "../events/vampire/villages.js";

export const GOLEM = "minecraft:iron_golem", HOME = "kaw:home";
/** So weit darf kein anderer Eisenwächter stehen, wenn ein Dorf seinen ruft; so weit entfernt er sich höchstens vom Posten. */
const REACH = 40;
/** So nah muss ein Bewohner sein, damit der Wächter ihm hilft (Breite, Höhe). */
const HELP = 16, TALL = 8;
const FOLK = new Set(["kingdomsatwar:villager", "minecraft:villager_v2"]);
/** Mit wem er sich nie anlegt: Bewohner, seinesgleichen und die Soldaten (die ahnden es selbst). */
const PEACE = ["villager", "kaw_people", "kaw_soldier", "irongolem"];
const AIR = /(:|_)(air|short_grass|tall_grass|fern|large_fern|poppy|dandelion|\w+_tulip|cornflower|allium|azure_bluet|oxeye_daisy|\w+_carpet|pink_petals|wildflowers|leaf_litter|snow_layer|bush)$/;

/** Drei mal drei mal drei Blöcke frei und trocken: So viel Platz braucht er. */
function roomy(dimension, x, y, z) {
  for (let dy = 0; dy < 3; dy++) {
    for (let dx = -1; dx <= 1; dx++) {
      for (let dz = -1; dz <= 1; dz++) {
        const block = dimension.getBlock({ x: x + dx, y: y + dy, z: z + dz });
        if (!block || block.isWaterlogged || !AIR.test(block.typeId)) return false;
      }
    }
  }
  return true;
}

/** Holt den Eisenwächter eines Dorfs auf den Platz, wenn dort noch keiner steht. Gibt ihn zurück. */
export function summonSentinel(dimension, post, reach = REACH) {
  if (dimension.getEntities({ type: GOLEM, location: post, maxDistance: reach }).length) return undefined;
  const spot = standNear(dimension, post, { from: 2, to: 8, up: 1, down: 1, ok: (x, y, z) => roomy(dimension, x, y, z) });
  if (!spot) return undefined;
  const golem = dimension.spawnEntity(GOLEM, spot, { initialPersistence: true, initialRotation: Math.random() * 360 - 180 });
  golem.setDynamicProperty(HOME, { x: post.x, y: post.y, z: post.z });
  return golem;
}
// Die Wache, die ihn ruft, steht schon in den Bauwerken; er kommt, wenn auch der Rest des Platzes fertig ist
on("person_placed", ({ entity, details = {} }) => {
  if (!details.sentinel) return;
  const { dimension, location } = entity;
  later(40, () => summonSentinel(dimension, details.home ? { x: details.home.x + 0.5, y: details.home.y, z: details.home.z + 0.5 } : location), "Eisenwächter");
});

// ------------------------------------------------------------------------------------------- Er beschützt die Bewohner
afterDamage("Eisenwächter hilft", ({ target, attacker }) => {
  if (!FOLK.has(target.typeId) || !attacker?.isValid || attacker.id === target.id) return;
  const player = attacker.typeId === "minecraft:player";
  if (player && !["Survival", "Adventure"].includes(attacker.getGameMode())) return;
  if (!player && PEACE.some(name => attacker.matches({ families: [name] }))) return;
  for (const golem of all(GOLEM)) {
    const a = golem.location, b = target.location;
    if (golem.dimension.id !== target.dimension.id || Math.max(Math.abs(a.x - b.x), Math.abs(a.z - b.z)) > HELP || Math.abs(a.y - b.y) > TALL) continue;
    if (!(player && golem.hasTag(OWN_GOLEM))) nudge(golem, attacker);
  }
});

// ------------------------------------------------------------------------------------------- Er bleibt im Dorf und schenkt Mohn
const giving = new Set();
function give(golem, villager) {
  giving.add(golem.id);
  golem.setRotation({ x: 0, y: yawTo(golem.location, villager.location) });
  golem.addEffect("slowness", 110, { amplifier: 9, showParticles: false });
  golem.runCommand("replaceitem entity @s slot.weapon.mainhand 0 poppy");
  later(100, () => {
    giving.delete(golem.id);
    if (golem.isValid) golem.runCommand("replaceitem entity @s slot.weapon.mainhand 0 air");
  }, "Mohnblume");
}
/** Reicht dem nächsten Bewohner eine Blume, wenn einer nah genug steht. */
export function offerFlower(golem) {
  if (giving.has(golem.id)) return false;
  const villager = golem.dimension.getEntities({ location: golem.location, maxDistance: 6, families: ["kaw_villager"], closest: 1 })[0];
  if (villager) give(golem, villager);
  return !!villager;
}
kind(GOLEM, {
  every: 100,
  tick(golem) {
    const home = golem.getDynamicProperty(HOME);
    if (!home || !alive(golem)) return;
    const { dimension, location } = golem;
    if (dist(location, home) > REACH) {
      // Ungesehen steht er wieder auf seinem Posten; sieht ihn jemand, hat es Zeit
      if (seen(dimension, location) || seen(dimension, home)) return;
      const spot = standNear(dimension, home, { from: 0, to: 8, up: 1, down: 1, ok: (x, y, z) => roomy(dimension, x, y, z) });
      if (spot) golem.teleport(spot);
    } else if (world.getTimeOfDay() < 12500 && chance(1 / 80)) offerFlower(golem);
  },
  // Lädt die Welt neu, während er eine Blume hält, bliebe sie in seiner Hand
  load: golem => giving.has(golem.id) || golem.getDynamicProperty(HOME) && later(20, () => golem.isValid && golem.runCommand("replaceitem entity @s slot.weapon.mainhand 0 air"), "Mohnblume"),
});
