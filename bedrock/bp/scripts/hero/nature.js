// Was dem Helden die Natur gibt, still und nebenbei: Wachstum (Druide), Selbstheilung, Wurzelkraft, Nachtauge, Kind des Meeres, Rudelführer.
import { alive, heal, health } from "../core/combat.js";
import { dim } from "../core/dark.js";
import { everyone } from "../core/everyone.js";
import { isNight, underSky } from "../core/sky.js";
import { setStats } from "../core/stats.js";
import { every, guard } from "../core/time.js";
import { CROWN, PER } from "../data/hero.js";
import { belongs } from "./foes.js";
import { cloud } from "./light.js";
import { growOne, natural } from "./plants.js";
import { has, rank } from "./state.js";

const SEA_LEVEL = 63;
const hurtNow = player => health(player).currentValue < health(player).effectiveMax - 0.01;
const wet = block => !!block && (block.typeId === "minecraft:water" || block.isWaterlogged);
/** Ist sein Kopf unter Wasser? (Über der Welt gibt es keinen Block, danach zu fragen wäre ein Fehler.) */
const dives = player => {
  try {
    return player.isInWater && wet(player.dimension.getBlock(player.getHeadLocation()));
  } catch {
    return false;
  }
};

/** Pflanzen ringsum wachsen: `times` · 4 Stellen, wie ein Zufallstick – etwa jede sechste rückt eine Stufe vor (die Härte der Welt halbiert auch das). */
export function grow(player, times) {
  const { dimension, location: at } = player;
  let grown = 0;
  const { min, max } = dimension.heightRange;
  for (let i = 0; i < times * 4; i++) {
    const y = at.y + Math.floor(Math.random() * 3) - 1;
    if (y < min || y >= max) continue;                                // hoch auf dem Drachen: Über der Welt wächst nichts
    const block = dimension.getBlock({ x: at.x + Math.floor(Math.random() * 9) - 4, y, z: at.z + Math.floor(Math.random() * 9) - 4 });
    if (block && !block.isAir && Math.random() < 0.175 && growOne(block)) grown++;
  }
  return grown;
}

/** Nachtsicht, immer nur ein Stück weit; danach verklingt sie von selbst (und eine, die von woanders kommt, bleibt unberührt). */
function sight(player) {
  const now = player.getEffect("night_vision");
  if (!now || now.duration < 240) player.addEffect("night_vision", 320, { showParticles: false });
}

function second(player) {
  const sea = has(player, "sea_child"), under = sea && dives(player);
  // (unter freiem Himmel erst, wenn es wirklich dunkel ist: Sonst zöge die Nachtsicht den Abendhimmel auf volle Helligkeit, siehe core/dark.js)
  if (has(player, "starsight") && (isNight(player) || player.location.y < SEA_LEVEL && !underSky(player)) && dim(player) || sea && under) sight(player);
  if (sea && player.isInWater && (player.getEffect("water_breathing")?.duration ?? 0) < 200) player.addEffect("water_breathing", 300, { showParticles: false });
  setStats(player, "meer", sea && player.isInWater ? { swim: 0.8 } : undefined);
}

/** Wer davon nichts hat, wird gar nicht erst angesehen. */
const GIFTS = ["sea_child", "starsight", "mending_flesh", "root_power", "growth", "pack_leader"];
const wasNatural = new Set();
let turn = 0;
every(20, () => {
  turn++;
  for (const player of everyone()) {
    if (!GIFTS.some(name => has(player, name))) {
      if (wasNatural.delete(player.id)) setStats(player, "meer");
      continue;
    }
    if (!alive(player)) continue;
    wasNatural.add(player.id);
    guard("Natur", second)(player);
    const mending = turn % 5 === 0 ? rank(player, "mending_flesh") : 0;
    if (mending && hurtNow(player)) heal(player, PER.MENDING_HEAL * mending);
    if (turn % 2) continue;
    const roots = has(player, "root_power"), growth = PER.GROWTH_TICKS * rank(player, "growth") + (roots ? 3 : 0);
    if (growth) grow(player, growth);
    if (roots && turn % 4 === 0 && hurtNow(player) && natural(player.getBlockStandingOn())) {
      heal(player, CROWN.ROOT_HEAL);
      cloud(player.dimension, "happy_villager", player.location, 4, { x: 0.4, y: 0.1, z: 0.4 });
    }
    if (has(player, "pack_leader")) {
      for (const pet of player.dimension.getEntities({ location: player.location, maxDistance: 24, excludeTypes: ["minecraft:item", "minecraft:xp_orb", "minecraft:player"] })) {
        const h = health(pet);
        if (h && h.currentValue < h.effectiveMax && belongs(pet, player)) heal(pet, CROWN.PACK_HEAL);
      }
    }
  }
}, "Natur");
