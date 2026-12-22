// Warnzeichen, Einschläge und Laute der Monster. Je Aufruf ein einziges Teilchen-Bündel: Wie viele Körner darin stecken, sagt ihm eine Zahl –
// so geht für einen Warnkreis nur eine Nachricht an die Spieler statt zwanzig. Die Teilchen stehen in rp/particles/combat.
import { particle, sound } from "../core/fx.js";
import { short } from "../core/body.js";
import { JAVA } from "../data/combat.js";

const colors = new Map();
/** Farbe wie in Java: 0xFF8A3A -> { red, green, blue }. */
export function rgb(hex) {
  let found = colors.get(hex);
  if (!found) colors.set(hex, (found = { red: ((hex >> 16) & 255) / 255, green: ((hex >> 8) & 255) / 255, blue: (hex & 255) / 255 }));
  return found;
}

const vars = (color, values) => {
  const out = { "variable.color": rgb(color) };
  for (const [name, value] of Object.entries(values)) if (value !== undefined) out[`variable.${name}`] = value;
  return out;
};
const add = (at, y) => ({ x: at.x, y: at.y + y, z: at.z });

/** Staub: `count` Körner in einem Kasten (halbe Breite `wide`, halbe Höhe `high`), mit `speed` nach außen, `rise` steigend oder fallend. */
export const dust = (dimension, at, color, { count = 1, wide = 0, high = 0, speed = 0, rise = 0, size = 1, life = 1 } = {}) =>
  particle(dimension, "kingdomsatwar:combat_dust", at, vars(color, { count, wide, high, speed, rise, size, life }));
/** Dasselbe leuchtend: Funken, Glut, Eis, Magie. */
export const sparks = (dimension, at, color, { count = 1, wide = 0, high = 0, speed = 0, rise = 0, size = 1, life = 1 } = {}) =>
  particle(dimension, "kingdomsatwar:combat_spark", at, vars(color, { count, wide, high, speed, rise, size, life }));

/** Warnkreis am Boden; er füllt sich, bis es einschlägt. */
export function warnRing(dimension, at, radius, ticks, color, fill = true) {
  particle(dimension, "kingdomsatwar:combat_warn_ring", at, vars(color, { radius, life: ticks / 20 }));
  if (fill) particle(dimension, "kingdomsatwar:combat_warn_fill", at, vars(color, { radius, life: ticks / 20 }));
}

/** Druckwelle: vom Halbmesser `radius` aus wächst sie `growth` Blöcke je Tick. */
export const shock = (dimension, at, color, { radius = 0.5, growth = 0.3, ticks = 9 } = {}) =>
  particle(dimension, "kingdomsatwar:combat_shock_ring", at, vars(color, { radius, growth: growth * 20, life: ticks / 20 }));
export const slash = (dimension, at, color = 0xf4f4f4, radius = 0.8) => particle(dimension, "kingdomsatwar:combat_slash", at, vars(color, { radius }));
export const spinSlash = (dimension, at, color = 0xf4f4f4, radius = 2) => particle(dimension, "kingdomsatwar:combat_spin_slash", at, vars(color, { radius }));
export const crack = (dimension, at, color, radius = 0.8, ticks = 24) => particle(dimension, "kingdomsatwar:combat_crack", at, vars(color, { radius, life: ticks / 20 }));
export const bolt = (dimension, at, height, color = 0xfff6a0) => particle(dimension, "kingdomsatwar:combat_bolt", at, vars(color, { height }));
export const spike = (dimension, at, size, color, crystal = false) => particle(dimension, `kingdomsatwar:combat_${crystal ? "crystal_" : ""}spike`, at, vars(color, { size }));

/** Eine Wolke, die eine Weile liegen bleibt. */
export const cloud = (dimension, at, radius, ticks, color, density = 1) => particle(dimension, "minecraft:mobspell_lingering", at,
  { "variable.cloud_radius": radius, "variable.cloud_lifetime": ticks / 20, "variable.particle_multiplier": density, "variable.color": rgb(color), "variable.color.a": 0.7 });

export const crit = (dimension, at, count = 8, color = 0xfff2c8) => sparks(dimension, at, color, { count, wide: 0.25, high: 0.25, speed: 2.4, rise: -4, life: 0.5, size: 0.7 });

/** Fester Boden unter einem Ort: der genaue Punkt darauf oder undefined. */
export function ground(dimension, at, depth = 6) {
  try {
    const hit = dimension.getBlockFromRay(add(at, 1), { x: 0, y: -1, z: 0 }, { maxDistance: depth + 1, includePassableBlocks: false, includeLiquidBlocks: false });
    return hit ? { x: at.x, y: hit.block.y + hit.faceLocation.y, z: at.z } : undefined;
  } catch {
    return undefined;
  }
}
export const groundOr = (dimension, at) => ground(dimension, at) ?? { ...at };

/** Farbe des Blocks unter einem Ort (Kartenfarbe) – für den Staub, den Füße und Fäuste aufwirbeln. */
function soil(dimension, at) {
  try {
    const block = dimension.getBlock({ x: at.x, y: at.y - 0.2, z: at.z });
    const color = block?.isAir ? undefined : block?.getComponent("minecraft:map_color")?.color;
    return color ? (Math.round(color.red * 255) << 16) | (Math.round(color.green * 255) << 8) | Math.round(color.blue * 255) : undefined;
  } catch {
    return undefined;
  }
}
export function groundDust(dimension, at, count, wide = 0.4, speed = 1.5) {
  dust(dimension, add(at, 0.1), soil(dimension, at) ?? 0x9a9488, { count: Math.min(40, Math.ceil(count * 0.6)), wide, high: 0.05, speed, rise: -1.5, size: 1.3, life: 0.8 });
}

// ------------------------------------------------------------------------------------------- Laute
export const snd = (mob, id, volume = 1, pitch = 1) => sound(mob.dimension, id, mob.location, { volume, pitch });
/** Laut eines eigenen Wesens, etwa own(wolf, "howl") -> kaw.entity.werewolf.howl. */
export const own = (mob, what, volume = 1, pitch = 1, name = short(mob)) => sound(mob.dimension, `kaw.entity.${name}.${what}`, mob.location, { volume, pitch });

/** Ruf der Wesen von Minecraft (sie behalten ihre Stimme); alle anderen rufen mit ihrem eigenen Laut. */
const VOICES = {
  zombie: "mob.zombie.say", husk: "mob.husk.ambient", drowned: "mob.drowned.say", zombie_villager: "mob.zombie_villager.say", zombified_piglin: "mob.zombiepig.zpig", skeleton: "mob.skeleton.say",
  stray: "mob.stray.ambient", bogged: "mob.bogged.ambient", parched: "mob.parched.ambient", wither_skeleton: "entity.wither_skeleton.ambient", spider: "mob.spider.say", cave_spider: "mob.spider.say",
  creeper: "mob.creeper.say", witch: "mob.witch.ambient", pillager: "mob.pillager.idle", vindicator: "mob.vindicator.idle", evoker: "mob.evocation_illager.ambient", illusioner: "mob.vindicator.idle",
  ravager: "mob.ravager.ambient", enderman: "mob.endermen.idle", piglin: "mob.piglin.ambient", piglin_brute: "mob.piglin_brute.ambient", hoglin: "mob.hoglin.ambient", zoglin: "mob.zoglin.idle",
  blaze: "mob.blaze.breathe", ghast: "mob.ghast.moan", phantom: "mob.phantom.idle", slime: "mob.slime.big", magma_cube: "mob.magmacube.big",
};
const CALLS = { werewolf: "growl", soul_heron: "call", ghost_hound: "bay", ghost_rider: ["ghost_hound", "bay"], pirate: ["bandit", "ambient"], bandit_archer: ["bandit", "ambient"],
  pirate_captain: ["bandit", "ambient"], bandit_captain: ["bandit", "ambient"], giant_crab: "clack" };
export const javaName = mob => JAVA[mob.typeId] ?? short(mob);
export function voice(mob, volume = 1, pitch = 0.95 + Math.random() * 0.1) {
  const name = javaName(mob);
  if (VOICES[name]) return snd(mob, VOICES[name], volume, pitch);
  const call = CALLS[name] ?? "ambient";
  own(mob, Array.isArray(call) ? call[1] : call, volume, pitch, Array.isArray(call) ? call[0] : name);
}
