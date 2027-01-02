// Was man sieht und hört. Orte außerhalb geladener Gebiete stören nicht: Dann geschieht einfach nichts.
import { MolangVariableMap, system, world } from "@minecraft/server";
import { LIVES } from "../data/lives.js";
import { BLOCK_COLORS, PARTICLES } from "../data/particles.js";
import { everyoneIn } from "./everyone.js";
import { soundId, soundVolume } from "./sounds.js";
import { report } from "./time.js";

/** Zahl 0xRRGGBB, [rot, grün, blau] (0 bis 1) oder { red, green, blue } -> { red, green, blue }. */
export const rgb = color =>
  typeof color === "number" ? { red: ((color >> 16) & 255) / 255, green: ((color >> 8) & 255) / 255, blue: (color & 255) / 255 }
    : Array.isArray(color) ? { red: color[0], green: color[1], blue: color[2] } : color;

/** Die Farbe der Splitter eines Blocks: Kennung („minecraft:stone“, „kingdomsatwar:faestone“), ein Block der Welt oder ein Blockzustand. */
export function blockColor(block) {
  const id = typeof block === "string" ? (block.includes(":") ? block : `minecraft:${block}`) : block?.typeId ?? block?.type?.id;
  if (BLOCK_COLORS[id] !== undefined) return rgb(BLOCK_COLORS[id]);
  try {
    return block.getComponent("minecraft:map_color").tintedColor;
  } catch {
    return rgb(0x8a8378);
  }
}

/** Das Bedrock-Teilchen zu einem Namen aus Java: „flame“, „minecraft:end_rod“, „ParticleTypes.CLOUD“; eigene („kingdomsatwar:boss_flame“) heißen gleich. */
export function particleId(name) {
  if (name.startsWith("kingdomsatwar:")) return name;
  const plain = name.slice(Math.max(name.indexOf(":"), name.lastIndexOf(".")) + 1).toLowerCase();
  return PARTICLES[plain] ? `kingdomsatwar:${PARTICLES[plain]}` : name;
}

// Wie viele Teilchen jemand sehen will (Hauptmenü, „Klänge und Teilchen“; ambience/settings.js trägt es hier ein): 1 alle, 0.35 wenige, 0 keine. Hier steht
// nur, wer nicht alle will. Dazu, wie viele sein Gerät zugleich verträgt (`most`).
const wishes = new Map();
const MOST = 600;
const limits = new Map();
export function particleWish(player, share, most = MOST) {
  if (share >= 1) wishes.delete(player.id);
  else wishes.set(player.id, share);
  limits.set(player.id, most);
}

const SEEN = 64;
let counted = -1;
const crowds = new Map();
/** Die Spieler einer Welt mit Ort und Wunsch, einmal je Tick gefragt. */
function crowd(id) {
  if (counted !== system.currentTick) {
    counted = system.currentTick;
    crowds.clear();
  }
  let found = crowds.get(id);
  if (!found) crowds.set(id, (found = everyoneIn(id).map(player => ({ player, at: player.location, share: wishes.get(player.id) ?? 1 }))));
  return found;
}
const within = (reach, at) => w => Math.abs(w.at.x - at.x) < reach && Math.abs(w.at.z - at.z) < reach && Math.abs(w.at.y - at.y) < reach;
const watchers = (id, at) => crowd(id).filter(within(SEEN, at));
/** Für die, die es nur von fern sehen (bis 128 Blöcke), genügt die Hälfte; ist da niemand, entsteht auch nichts. */
const afar = (id, at, n) => (crowd(id).some(within(128, at)) ? Math.ceil(n / 2) : 0);

/**
 * Der sparsamste Wunsch in der Nähe dieses Orts (0 bis 1) – für alles, was seine Teilchen selbst setzt: `n = Math.round(n * particleShare(dimension, at))`,
 * bei 0 gar nichts. Warnzeichen (Kreise, in die gleich etwas einschlägt) bleiben immer.
 */
export function particleShare(dimension, at) {
  if (!wishes.size) return 1;
  let least = 1;
  for (const { share } of watchers(dimension.id, at)) if (share < least) least = share;
  return least;
}

// Ein Handy verträgt nur so viel: Für jeden Spieler ist mitgezählt, wie viele Teilchen vor ihm gerade leben. Bis zur Hälfte seines Maßes kommen alle, danach immer
// weniger – die Wolken werden dünner, statt dass welche fehlen –, und über das Maß hinaus keine. (Gemessen: Bosse brachten es ohne dieses Maß auf 1.700 zugleich.)
const ledgers = new Map();
world.afterEvents.playerLeave.subscribe(({ playerId }) => [wishes, limits, ledgers].forEach(map => map.delete(playerId)));
function ledger(id, now) {
  let own = ledgers.get(id);
  if (!own || now - own.passed > 400) ledgers.set(id, (own = { alive: 0, mere: 0, dying: new Map(), passed: now }));      // so lange lebt keines
  while (own.passed < now) {
    const gone = own.dying.get(++own.passed);
    if (gone) {
      own.alive -= gone[0];
      own.mere -= gone[1];
      own.dying.delete(own.passed);
    }
  }
  return own;
}
/** Was von `n` Teilchen übrig bleibt, die `life` Sekunden leben, und schreibt es allen in der Nähe an; `least`: dieser Anteil kommt immer. `mere`: bloßes
 *  Beiwerk (Schneefall, Laub) – es füllt, was frei ist, und weicht, sobald etwas geschieht; alles andere zählt es nur halb. (Gemessen: Der Schneefall allein
 *  brachte es auf 524 von 600, von jedem Zauber wäre im Winter nur ein Viertel angekommen.) */
function room(near, n, life, least = 0, mere = false) {
  const now = system.currentTick, own = near.map(({ player }) => ledger(player.id, now));
  let share = 1;
  own.forEach((each, i) => {
    const most = limits.get(near[i].player.id) ?? MOST, vital = each.alive - each.mere;
    share = Math.min(share, mere ? (2 - 2 * each.alive / most) * (vital > most / 8 ? 0.35 : 1) : 2 - (2 * vital + each.mere) / most);
  });
  let kept = n * Math.max(share, least);
  kept = kept >= 1 ? Math.round(kept) : Math.random() < kept ? 1 : 0;
  if (!kept) return 0;
  const end = now + Math.max(1, Math.min(400, Math.ceil(life * 20)));
  for (const each of own) {
    const same = each.dying.get(end);
    each.alive += kept;
    if (mere) each.mere += kept;
    if (same) same[0] += kept, same[1] += mere ? kept : 0;
    else each.dying.set(end, [kept, mere ? kept : 0]);
  }
  return kept;
}
/**
 * Für alles, was seine Teilchen selbst setzt: wie viele von `n` es an diesem Ort sein dürfen (sie leben `life` Sekunden) – gekürzt nach dem Wunsch der Spieler in
 * der Nähe und danach, was ihre Geräte noch vertragen. `sign`: zeigt eine Gefahr – ein Drittel kommt auch bei „keine“, ein Fünftel auch im dichtesten Getümmel.
 */
export function particleRoom(dimension, at, n, life = 1, sign = false) {
  const near = watchers(dimension.id, at);
  if (!near.length) return afar(dimension.id, at, n);
  let wish = 1;
  for (const { share } of near) if (share < wish) wish = share;
  return wish <= 0 && !sign ? 0 : room(near, n * (sign ? Math.max(0.35, wish) : wish), life, sign ? 0.2 : 0);
}
/** Wie viele gerade vor ihm leben (für Proben). */
export const particlesAlive = player => ledger(player.id, system.currentTick).alive;

function variables(options, at, count) {
  const map = new MolangVariableMap();
  for (const [key, value] of Object.entries(options)) {
    if (value === undefined || key === "ticks" || key === "sign" || key === "mere") continue;
    const variable = key.startsWith("variable.") ? key : `variable.${key}`;
    if (key === "block") map.setColorRGB("variable.color", blockColor(value));
    else if (key === "to") {
      const ticks = options.ticks ?? 10;
      map.setFloat("variable.life", ticks / 20);
      map.setVector3("variable.motion", { x: (value.x - at.x) / ticks, y: (value.y - at.y) / ticks, z: (value.z - at.z) / ticks });
    } else if (key === "color") map.setColorRGB(variable, rgb(value));
    else if (key === "spread" && typeof value === "number") map.setVector3(variable, { x: value, y: value, z: value });
    else if (key === "count") map.setFloat(variable, count);
    else if (typeof value === "number") map.setFloat(variable, value);
    else if ("red" in value) map.setColorRGB(variable, value);
    else map.setVector3(variable, value);
  }
  return map;
}

function put(where, id, at, options, count) {
  if (!count) return;
  if (options) where.spawnParticle(id, at, variables(options, at, count));
  else where.spawnParticle(id, at);
}
/** So lange (Sekunden) lebt eines. */
function lifeOf(id, options) {
  if (options?.to) return (options.ticks ?? 10) / 20;
  const [fixed, each] = LIVES[id] ?? [1, 0];
  return fixed + each * (options?.life ?? 1);
}

/** So viele Ticks hinkt auf den Geräten her, was sich bewegt: Das Spiel gleitet dort sanft von Stelle zu Stelle, Teilchen dagegen erscheinen sofort. Wolken, die
 *  an einem schnellen Wesen hängen sollen, rücken darum um seine Fahrt mal `LAG` zurück. */
export const LAG = 3;

/**
 * Teilchen wie `ServerLevel.sendParticles` in Java – ein Aufruf für die ganze Wolke, nicht einer je Teilchen:
 *
 *   particle(dimension, "flame", at, { count: 20, spread: 0.4, speed: 0.05 })        Streuung (Zahl oder { x, y, z }) und Tempo wie dort
 *   particle(dimension, "kingdomsatwar:boss_flame", mouth, { motion: { x, y, z } })  eines mit dieser Geschwindigkeit (Blöcke je Tick; in Java count 0)
 *   particle(dimension, "dust", at, { color: 0xffd35a, size: 1.2 })                  Farbe und Größe (DustParticleOptions)
 *   particle(dimension, "block", at, { block: "minecraft:sand", count: 12, spread: 0.3 })
 *   particle(dimension, "trail", eyes, { to: target, ticks: 9, color: 0x80ff60 })    fliegt in so vielen Ticks dorthin
 *   particle(player, …)                                                              nur dieser Spieler sieht sie
 *
 * Dazu `life` (Vielfaches der Dauer), `sign: true` für Zeichen, die man sehen muss (sie kommen auch, wenn jemand keine Teilchen will), und `mere: true` für
 * bloßes Beiwerk, das im Kampf Platz macht (Schneefall, Laub). Schlüssel, die mit
 * „variable.“ anfangen, gehen unverändert an Teilchen mit eigenen Variablen.
 */
export function particle(dimension, name, at, options) {
  try {
    const id = particleId(name), n = options?.count ?? 1, life = lifeOf(id, options);
    const near = dimension.typeId === "minecraft:player" ? [{ player: dimension, share: wishes.get(dimension.id) ?? 1 }] : watchers(dimension.id, at);
    if (!near.length) return put(dimension, id, at, options, afar(dimension.id, at, n));
    if (options?.sign) return put(dimension, id, at, options, room(near, n, life, 1));
    let least = 1;
    for (const { share } of near) if (share < least) least = share;
    const mere = options?.mere;
    if (near.every(({ share }) => share === least)) return put(dimension, id, at, options, least > 0 ? room(near, n * least, life, 0, mere) : 0);
    // verschiedene Wünsche: jedem seine eigene Wolke
    for (const each of near) if (each.share > 0) put(each.player, id, at, options, room([each], n * each.share, life, 0, mere));
  } catch (error) {
    if (!/unloaded|LocationInUnloaded|OutOfWorldBoundaries/i.test(String(error))) report("Teilchen", `${name}: ${error}`);      // (über der Welt gibt es keine Teilchen)
  }
}

export function ring(dimension, id, at, radius, count, vars) {
  for (let i = 0; i < count; i++) {
    const a = (i / count) * Math.PI * 2;
    particle(dimension, id, { x: at.x + Math.cos(a) * radius, y: at.y, z: at.z + Math.sin(a) * radius }, vars);
  }
}

export function line(dimension, id, from, to, step = 0.5, vars) {
  const n = Math.max(1, Math.ceil(Math.hypot(to.x - from.x, to.y - from.y, to.z - from.z) / step));
  for (let i = 0; i <= n; i++) {
    particle(dimension, id, { x: from.x + (to.x - from.x) * i / n, y: from.y + (to.y - from.y) * i / n, z: from.z + (to.z - from.z) * i / n }, vars);
  }
}

/** Wie oft dieser Klang in dieser Stimmlage im laufenden Tick schon erklang */
const struck = new Map();
let struckAt = -1;
/** Beginnt derselbe Klang mehrmals im selben Augenblick (sieben Steine schlagen zugleich auf), addieren sich die Wellen zu einem einzigen, viel zu lauten Schlag:
 *  Darum klingt jede Wiederholung ein wenig höher oder tiefer. */
function apart(name, pitch) {
  if (struckAt !== system.currentTick) {
    struckAt = system.currentTick;
    struck.clear();
  }
  const key = `${name} ${pitch}`, n = struck.get(key) ?? 0;
  struck.set(key, n + 1);
  return n ? pitch * (1 + (n % 2 ? 0.04 : -0.04) * Math.ceil(n / 2)) : pitch;
}

/**
 * Ein Klang für alle in der Nähe. `id`: Name aus der Java-Mod („entity.fire_dragon.roar“, „minecraft:block.anvil.land“, auch die Konstante
 * „ANVIL_LAND“) oder eine Kennung von Bedrock; Lautstärke und Stimmlage wie in Java – über 1 reicht er weiter, statt lauter zu werden.
 * `exact`: nicht weiter als dort (16 Blöcke mal Lautstärke), auch wenn die Klangdatei für mehr gemacht ist – für Wesen, die oft rufen.
 */
export function sound(dimension, id, at, { volume = 1, pitch = 1, exact = false } = {}) {
  const name = soundId(id);
  if (!name) return;
  try {
    dimension.playSound(name, at, { volume: exact ? volume : soundVolume(id, volume), pitch: apart(name, pitch) });
  } catch {
    // nicht geladen
  }
}

/** Ein Klang, den nur dieser Spieler hört; ohne `at` gleich bei ihm. Gibt die laufende Wiedergabe zurück (`stop()`, `fade(sekunden, 0)`). */
export function soundTo(player, id, { volume = 1, pitch = 1, at, loop = 0 } = {}) {
  const name = soundId(id);
  if (!name || !player.isValid) return undefined;
  return player.playSound(name, { volume: at ? soundVolume(id, volume) : volume, pitch, loopCount: loop, ...(at ? { location: at } : {}) });
}
