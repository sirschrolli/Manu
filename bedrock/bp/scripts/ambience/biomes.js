// Klänge der Biome: Laub rauscht, ein Kuckuck ruft, Eis knackt, in der Leere summt es. Jeder hört nur, was zu seinem Ort gehört; alle zwei Sekunden
// wird nachgesehen, wo er steht. Welche Klänge ein Biom hat, steht in data/ambience.js (aus AmbienceProfiles.java).
//
// – Teppiche (Wind, Wasser, Glut) sind leise Schleifen. Sie kommen und gehen: eine Weile da, dann wieder still.
// – Einzelklänge (Vögel, Knarren, ferne Drachen) erklingen ab und zu an einem Ort ringsum, der erste gleich nach dem Betreten eines Bioms.
// – In manchen Biomen schwebt etwas in der Luft (Feenfunken, Sporen, Glühwürmchen; data/air.js): alle zwei Sekunden eine kleine Wolke, nur für den, der dort ist.
// – Unter einem Dach oder Fels (Laub zählt nicht) wird es fast still, und nichts kommt von oben: Was draußen klingt, hört man gedämpft von der Seite.
//
//   stormWind(player, 0.8)      Sturm (0 bis 1): Der Wind heult, solange das mindestens alle vier Sekunden gerufen wird
import { system, world } from "@minecraft/server";
import { BIOMES, DRY, FALLBACKS, LIGHT, PROFILES } from "../data/ambience.js";
import { AIR } from "../data/air.js";
import { everyone } from "../core/everyone.js";
import { particle, soundTo } from "../core/fx.js";
import { soundReach } from "../core/sounds.js";
import { read } from "../core/store.js";
import { every, guard, report } from "../core/time.js";
import { stormOf } from "../events/storms.js";
import { lairOf, landOf } from "./land.js";
import { setting } from "./settings.js";

/** So oft (Ticks) kommt jeder Spieler dran. */
const STEP = 40;
/** Grundlautstärke der Teppiche; darunter ist einer nicht mehr zu hören. */
const GAIN = 0.7;
const FAINT = 0.006;
/** So lange (Ticks) klingt ein Teppich am Stück, so lange schweigt er danach (gemächlicher als in Java: Jeder Beginn ist Arbeit für das Gerät). */
const ON = [1100, 2400];
const OFF = [800, 2200];
/** Pause nach jedem Einzelklang, und so lange kommt derselbe nicht wieder. */
const GAP = [100, 240];
const SAME = 480;
/** Einzelklänge setzen wir höchstens so weit weg (weiter schickt sie das Spiel nicht), dafür entsprechend leiser. */
const EAR = 14;

const UP = { x: 0, y: 1, z: 0 };
const SOLID = { maxDistance: 64, includeLiquidBlocks: false, includePassableBlocks: false };
/** Rings um den Kopf: Ist dort offener Himmel? Ein enger und ein weiter Ring, abwechselnd. */
const RINGS = [[[2, 0], [-2, 0], [0, 2], [0, -2]], [[5, 0], [-5, 0], [0, 5], [0, -5]]];

const dry = new Set(DRY);
const HAZE = "kaw_nest";
/** Welten aus schwebenden Schollen: Was hoch über einem treibt, begräbt einen nicht (in Java schwiegen dort die Teppiche). */
const ADRIFT = new Set(["kingdomsatwar:the_abyss", "kingdomsatwar:the_void"]);
const clamp = value => Math.max(0, Math.min(1, value));
const between = ([low, high]) => low + Math.random() * (high - low);

let wet = false;
world.afterEvents.weatherChange.subscribe(guard("Biom-Klänge", event => {
  if (event.dimension.endsWith("overworld")) wet = event.newWeather !== "Clear";
}));
// beim Laden sagt das Spiel das Wetter nicht an; events/weather.js merkt es sich
world.afterEvents.worldLoad.subscribe(guard("Biom-Klänge", () => void (wet = (read(world, "kaw:weather", {}).real ?? "Clear") !== "Clear")));

const states = new Map();
const state = player => {
  let s = states.get(player.id);
  if (!s) {
    states.set(player.id, (s = {
      dimension: "", biome: "", profile: undefined, beds: new Map(), gates: new Map(), last: new Map(), next: 0, welcome: false, storm: 0, stormUntil: 0, ring: 0,
      rings: [1, 1], roofed: false, haze: undefined, outdoor: 1, buried: 0, day: 1, rain: 0, altitude: 0, under: 0,
    }));
  }
  return s;
};

// ------------------------------------------------------------------------------------------------------------------ Welches Biom?
const TAGS = [["nether"], ["the_end", "end"], ["ocean", "sea"], ["river", "river"], ["beach", "beach"], ["taiga", "conifers"], ["forest", "woodland"], ["jungle", "woodland"],
  ["mountains", "peaks"], ["extreme_hills", "peaks"], ["mountain", "peaks"], ["mesa", "dry"], ["savanna", "dry"]];
const found = new Map();
/** Nummer der Klangwelt zu einem Biom der Java-Mod; für unbekannte nach dem Namen ohne Zusatz („desert_hills“ -> „desert“), sonst nach Merkmalen. Der Nether
 *  klingt von selbst. */
function profileOf(land, biome) {
  let number = found.get(land);
  if (number !== undefined || found.has(land)) return number;
  number = BIOMES[land] ?? BIOMES[land.replace(/(_hills|_mutated|_plateau|_stone|_bryce)+$/, "")];
  if (number === undefined) {
    const tags = biome.getTags().map(tag => tag.replace(/^minecraft:/, ""));
    const match = TAGS.find(([tag]) => tags.includes(tag));
    number = match ? FALLBACKS[match[1]] : FALLBACKS.grassland;
  }
  found.set(land, number);
  return number;
}

// ------------------------------------------------------------------------------------------------------------------ Was umgibt ihn?
/** Steht über dieser Stelle etwas Festes (Laub zählt nicht)? */
export function roofedAt(dimension, x, y, z) {
  try {
    for (let i = 0; i < 5; i++) {
      const hit = dimension.getBlockFromRay({ x, y, z }, UP, SOLID);
      if (!hit) return false;
      if (!hit.block.typeId.includes("leaves")) return true;
      y = hit.block.location.y + 1.01;
    }
  } catch {
    // nicht geladen oder über der Welt
  }
  return false;
}

function top(dimension, x, z) {
  try {
    return dimension.getTopmostBlock({ x, z })?.location.y;
  } catch {
    return undefined;
  }
}

function submerged(player, head) {
  try {
    return !!player.isInWater && !!player.dimension.getBlock(head)?.isLiquid;
  } catch {
    return false;
  }
}

/** Tageslicht 0 bis 1 mit Dämmerung. */
const daylight = time => (time < 11800 ? 1 : time < 13600 ? (13600 - time) / 1800 : time < 22400 ? 0 : time < 23900 ? (time - 22400) / 1500 : 1);

function sense(player, s, first) {
  const { dimension } = player, head = player.getHeadLocation(), overworld = dimension.id === "minecraft:overworld";
  s.roofed = roofedAt(dimension, head.x, head.y, head.z);
  for (const ring of first ? [0, 1] : [(s.ring ^= 1)]) {
    s.rings[ring] = RINGS[ring].filter(([x, z]) => !roofedAt(dimension, head.x + x, head.y, head.z + z)).length / 4;
  }
  // unter dem Dach höchstens ein Viertel (und nur, wenn gleich daneben Himmel ist), draußen mindestens die Hälfte
  const near = (s.rings[0] + s.rings[1]) / 2;
  let open = s.roofed ? 0.25 * near : 0.5 + 0.5 * near;
  const light = LIGHT[dimension.id] ?? daylight(world.getTimeOfDay());
  try {
    // wohin bei Tag kein Himmelslicht kommt, ist nicht draußen (nachts und bei Regen sinkt es überall: Unter Bäumen wäre man sonst „drinnen“)
    if (overworld && light === 1 && !wet) {
      const sky = dimension.getSkyLightLevel(head);
      if (sky < 4) open = Math.min(open, sky / 16);
    }
  } catch {
    // Kopf über oder unter der Welt
  }
  const under = submerged(player, head) ? 1 : 0;
  const surface = ADRIFT.has(dimension.id) ? undefined : top(dimension, head.x, head.z);
  const towards = (name, value, rate) => void (s[name] += (value - s[name]) * (first ? 1 : rate));
  towards("outdoor", open, 0.87);
  towards("buried", surface === undefined ? 0 : clamp((surface - head.y - 4) / 12), 0.87);
  towards("day", light, 0.55);
  towards("rain", wet && overworld && !dry.has(s.biome) ? 1 : 0, 0.55);
  towards("altitude", clamp((head.y - 100) / 80), 0.7);
  towards("under", under, 1);
}

/** Zeit eines Klangs: immer, tags, nachts, in der Dämmerung und nachts. */
const timely = (s, time) => (time === 0 ? 1 : time === 1 ? s.day : time === 2 ? 1 - s.day : Math.max(1 - s.day, 4 * s.day * (1 - s.day)));

// ------------------------------------------------------------------------------------------------------------------ Teppiche
function drop(bed) {
  try {
    bed.sound.stop();
  } catch {
    // schon zu Ende
  }
}
export function hush(player) {
  const s = states.get(player.id);
  for (const bed of s?.beds.values() ?? []) drop(bed);
  s?.beds.clear();
}

/** Ein Teppich kommt und geht; in einem neuen Biom setzt er gleich ein (auch wenn er beim letzten Besuch mitten im Klingen war). */
function open(s, name, now, fresh) {
  let gate = s.gates.get(name);
  if (!gate || (fresh && (!gate.on || now >= gate.until))) s.gates.set(name, (gate = { on: true, until: now + between(ON) }));
  else if (now >= gate.until) s.gates.set(name, (gate = { on: !gate.on, until: now + between(gate.on ? OFF : ON) }));
  return gate.on;
}

function beds(player, s, now, volume, fresh) {
  const wanted = new Map();
  const master = volume * GAIN * (1 - 0.88 * s.under);
  for (const [name, loud, time, indoor, rainy, high] of PROFILES[s.profile]?.beds ?? []) {
    if (!open(s, name, now, fresh)) continue;
    const shelter = indoor >= 0.99 ? 1 : (indoor + (1 - indoor) * s.outdoor) * (1 - s.buried);
    wanted.set(name, loud * timely(s, time) * shelter * (1 + (rainy - 1) * s.rain) * (1 + high * s.altitude) * master);
  }
  // Im Sand- und Schneesturm heult der Wind, so stark er um ihn tobt (unter Dach leiser – das rechnet der Sturm selbst schon ein)
  const { sand, snow } = stormOf(player), storm = Math.max(sand, snow, now < s.stormUntil ? s.storm * (0.25 + 0.75 * s.outdoor) : 0);
  if (storm > 0.01) wanted.set("wind_gale", (wanted.get("wind_gale") ?? 0) + storm * 0.85 * master);
  for (const [name, bed] of s.beds) {
    const target = Math.min(1, wanted.get(name) ?? 0);
    wanted.delete(name);
    try {
      if (target < FAINT) {
        if (!bed.ends) {
          bed.sound.fade(3, 0);
          bed.volume = 0;
          bed.ends = now + 70;
        } else if (now >= bed.ends) {
          drop(bed);
          s.beds.delete(name);
        }
      } else if (bed.ends || Math.abs(target - bed.volume) > 0.15 * bed.volume) {
        bed.sound.fade(2, target);
        bed.volume = target;
        bed.ends = 0;
      }
    } catch {
      s.beds.delete(name);
    }
  }
  for (const [name, target] of wanted) {
    if (target < FAINT) continue;
    // ganz lautlos beginnt das Spiel keinen Klang, darum mit einem Hauch
    const sound = soundTo(player, `ambient.bed.${name}`, { volume: target * 0.15, loop: -1 });
    if (!sound) continue;
    sound.fade(3, Math.min(1, target));
    s.beds.set(name, { sound, volume: target, ends: 0 });
  }
}

// ------------------------------------------------------------------------------------------------------------------ Einzelklänge
/** Wie oft je Minute dieser Klang hier und jetzt passt. */
function fits(s, [, rate, time, , , low, , outdoors]) {
  if (s.roofed && outdoors && low > 4) return 0;                     // was hoch oben kreist, hört man drinnen nicht
  return rate * timely(s, time) * (outdoors ? s.outdoor * (1 - s.buried) : 1) * (time === 1 ? 1 - 0.8 * s.rain : 1);
}

function choose(s) {
  const { spots } = PROFILES[s.profile];
  if (s.welcome) {                                                   // der Gruß eines neuen Bioms: was hier am häufigsten klingt
    s.welcome = false;
    let best, most = 0;
    for (const spot of spots) {
      const rate = spot[7] && s.outdoor * (1 - s.buried) < 0.3 ? 0 : fits(s, spot);
      if (rate > most) [best, most] = [spot, rate];
    }
    return best;
  }
  let pick = Math.random() * 1200 / STEP;                            // je Minute im Schnitt so viele, wie die Zahlen zusammen sagen
  return spots.find(spot => (pick -= fits(s, spot)) < 0);
}

function spots(player, s, now, volume) {
  if (now < s.next || s.under > 0.5 || !PROFILES[s.profile]?.spots.length) return;
  const greeting = s.welcome;
  const spot = choose(s);
  if (!spot) return;
  const [name, , , near, far, low, high, outdoors, loud, pitch] = spot;
  if (now - (s.last.get(name) ?? -SAME) < SAME) return;
  const { dimension } = player, head = player.getHeadLocation(), reach = soundReach(`ambient.spot.${name}`);
  const audible = Math.min(far, 0.8 * reach);                        // weiter weg wäre er nur noch zu ahnen; der Gruß erklingt näher
  const angle = Math.random() * Math.PI * 2, distance = between([Math.min(near, audible), greeting ? (near + audible) / 2 : audible]);
  const at = { x: head.x + Math.cos(angle) * distance, y: head.y + between([low, high]), z: head.z + Math.sin(angle) * distance };
  if (s.roofed) {
    at.y = outdoors ? head.y - 0.5 + Math.random() * 1.5 : Math.min(at.y, head.y + 1);
  } else if (outdoors) {
    const ground = top(dimension, at.x, at.z);
    if (ground !== undefined) at.y = Math.max(at.y, ground + 1.5 + Math.random() * 3);
  }
  const away = Math.hypot(at.x - head.x, at.y - head.y, at.z - head.z);
  let strength = loud * (0.8 + Math.random() * 0.2) * volume * (outdoors && s.roofed ? 0.55 : 1);
  if (away >= reach) return;
  if (away > EAR) {                                                  // gleiche Richtung, gleiche Lautstärke am Ohr, nur näher
    const scale = EAR / away;
    for (const axis of ["x", "y", "z"]) at[axis] = head[axis] + (at[axis] - head[axis]) * scale;
    strength *= (1 - away / reach) / (1 - EAR / reach);
  }
  if (strength < 0.02) return;
  soundTo(player, `ambient.spot.${name}`, { at, volume: strength, pitch: pitch * (0.94 + Math.random() * 0.12) });
  s.last.set(name, now);
  s.next = now + between(GAP);
}

// ------------------------------------------------------------------------------------------------------------------ alle zwei Sekunden
/** Was in der Luft schwebt, ein Stück vor ihm in Blickrichtung. Im Wasser treibt nur, was ins Wasser gehört; in der Oberwelt nichts unter einem Dach. */
function air(player, rows) {
  const head = player.getHeadLocation(), view = player.getViewDirection();
  const at = { x: head.x + view.x * 6, y: head.y + 0.5, z: head.z + view.z * 6 };
  let wet;
  for (const [name, count] of rows) {
    if (name === "underwater" && !(wet ??= submerged(player, head))) continue;
    if (name !== "underwater" && player.dimension.id === "minecraft:overworld" && roofedAt(player.dimension, head.x, head.y, head.z)) return;
    particle(player, name, at, { mere: true, count, spread: { x: 6, y: 2.5, z: 6 } });
  }
}

/** Um ein Drachennest liegt sein eigener Dunst (Nebel der anderen Biome bringt das Biom selbst mit). Ein Ereignis (Sandsturm, Blutmond) geht vor. */
function haze(player, s) {
  const lair = lairOf(player) ?? "";
  if (lair === s.haze) return;
  try {
    if (s.haze !== "") player.fogSettings.remove(HAZE);              // beim ersten Mal auch, was vom letzten Besuch der Welt geblieben ist
    s.haze = "";
    if (!lair || player.fogSettings.getTags().includes("kaw_ereignis")) return;
    player.fogSettings.push(lair.replace(":", ":fog_"), HAZE);
    s.haze = lair;
  } catch (error) {
    report("Dunst am Nest", error);
  }
}

export function listen(player, now) {
  const s = state(player), volume = setting(player, "biomes") / 100;
  const { dimension } = player;
  let first = false;
  if (dimension.id !== s.dimension) {
    hush(player);
    Object.assign(s, { dimension: dimension.id, biome: "", profile: undefined });
    first = true;
  }
  let biome;
  try {
    biome = dimension.getBiome(player.location);
  } catch {
    return;                                                          // außerhalb der Welt oder noch nicht geladen
  }
  const land = landOf(player, biome);
  let fresh = false;
  if (land !== s.biome && !first) {                                  // erst, wenn er dort bleibt: An einer Grenze soll nichts flackern
    s.biome = land;
  } else {
    s.biome = land;
    haze(player, s);
    const profile = profileOf(land, biome);
    if (profile !== s.profile) {
      s.profile = profile;
      fresh = s.welcome = profile !== undefined;
      s.next = Math.min(s.next, now);
    }
  }
  const rows = AIR[land];
  if (rows) air(player, rows);
  if (volume <= 0) {                                                 // Regler auf null: still, und beim Aufdrehen beginnt alles von vorn
    s.profile = undefined;
    return hush(player);
  }
  sense(player, s, first);
  beds(player, s, now, volume, fresh);
  spots(player, s, now, volume);
}

export function stormWind(player, strength) {
  const s = state(player);
  s.storm = clamp(strength);
  s.stormUntil = system.currentTick + 100;
}

/** Was dieser Spieler gerade um sich hat (für Proben). */
export const surroundings = player => states.get(player.id);

// Vier Gruppen, alle zehn Ticks eine: So trifft nie alles auf denselben Tick.
let group = 0;
every(STEP / 4, () => {
  group = (group + 1) % 4;
  const players = everyone();
  for (let i = group; i < players.length; i += 4) listen(players[i], system.currentTick);
}, "Biom-Klänge");
world.afterEvents.playerLeave.subscribe(event => states.delete(event.playerId));
