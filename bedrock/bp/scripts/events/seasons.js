// Die Jahreszeiten (wie Seasons in der Java-Mod; wann welche ist, weiß calendar.js). Im Winter schneit es in gemäßigten Landschaften statt zu regnen,
// Seen und Flüsse frieren zu, und draußen wächst nur halb so viel; im Frühling taut es, und die Felder sprießen etwas schneller (fields.js).
//
// Bedrock lässt es in einer Landschaft entweder regnen oder schneien. Darum hält der Winter den Regen des Spiels an und bringt seinen eigenen
// Schneefall: Flocken um jeden Spieler, dazu Schnee und Eis, die nach und nach liegen bleiben. Für alle Ereignisse zählt er als Regen (weather.js).
// Auch die Farbe des Laubs kann ein Addon zur Laufzeit nicht ändern – dafür fallen im Herbst rote, orange und goldene Blätter von den Bäumen, im
// Frühling Blüten.
import { BlockPermutation, BlockVolume, world } from "@minecraft/server";
import { LIGHTS } from "../data/events.js";
import { emit } from "../core/bus.js";
import { particle } from "../core/fx.js";
import { playerBook } from "../core/store.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, later, wait } from "../core/time.js";
import { chance, rand, randInt } from "../core/vec.js";
import { dayInSeason, days, nextStart, season, SEASON_COLOR, seasonOf, SEASONS, turnDays } from "./calendar.js";
import { DAY, day, time, wind } from "./clock.js";
import { feat, memory, onLeave, overworldPlayers, remember, titleAll } from "./frame.js";
import { biomeAt, crown, FROSTY, idAt, isAir, isFirm, isLeaves, isLoaded, isWater, openness, overworld, seasonal, temperatureAt } from "./land.js";
import { raining, realWeather, setSnowfall, snowfall, snowOn, thundering } from "./weather.js";
import { fog } from "./veil.js";

/** Um so viel ändert sich die Temperatur gemäßigter Landschaften (unter 0,15 schneit es). */
const SHIFT = { spring: 0, summer: 0.1, autumn: -0.15, winter: -0.7 };
/** So lange schneit es zu Winterbeginn. */
export const FIRST_SNOW = 24000;
const own = () => memory("season", { last: "" });
const nameOf = name => t(`season.kingdomsatwar.${name}`);

/** Temperatur an dieser Stelle – mit der Jahreszeit. */
export const temperature = (biome, y, now = season()) => temperatureAt(biome, y) + (seasonal(biome) ? SHIFT[now] : 0);
const freezes = (biome, y, now) => temperature(biome, y, now) < FROSTY;

// ------------------------------------------------------------------------------------------- Der Lauf des Jahres
const seen = playerBook("kaw:seasons", () => ({ seen: [] }));
/** Die Jahreszeit, jede Sekunde neu gerechnet – für alles, was öfter nachsieht. */
let current = "spring";
/** Sieht auf den Kalender: Hat eine neue Jahreszeit begonnen? */
export function checkSeason() {
  const now = (current = season());
  if (own().last !== now) {
    const first = !own().last;
    own().last = now;
    remember();
    if (!first) begin(now);
  }
  for (const player of overworldPlayers()) {
    const { seen: list } = seen.of(player);
    if (list.includes(now)) continue;
    list.push(now);
    seen.touch(player);
    if (list.length === SEASONS.length) feat(player, "adventure/four_seasons");
  }
}
every(20, checkSeason, "Jahreszeiten");

function begin(name) {
  titleAll([SEASON_COLOR[name], nameOf(name)], ["§7", t(`title.kingdomsatwar.season.${name}`)], { fadeIn: 20, stay: 60, fadeOut: 30 });
  emit("season", { phase: "start", season: name });
  if (name === "winter") {
    if (!snowfall()) startSnow(FIRST_SNOW, false);
  } else if (snowfall()) {
    // Tauwetter: Aus dem Schnee wird Regen
    const { left, thunder } = snowfall();
    setSnowfall();
    overworld().setWeather(thunder ? "Thunder" : "Rain", Math.max(200, left));
  }
}
/** „Herbst – Tag 12 von 32“ */
export const todayLine = (d = day()) => t("message.kingdomsatwar.season.day", nameOf(seasonOf(d)), dayInSeason(d) + 1, days());
world.afterEvents.playerSpawn.subscribe(guard("Jahreszeiten", ({ player, initialSpawn }) => {
  if (initialSpawn) later(60, () => player.isValid && actionbar(player, SEASON_COLOR[season()], todayLine()), "Jahreszeit");
}));
/** Springt zum ersten Tag der nächsten solchen Jahreszeit (sie beginnt sofort); die Tageszeit bleibt. */
export function jumpTo(name) {
  const d = nextStart(name);
  world.setAbsoluteTime(d * DAY + time());
  checkSeason();
  return d;
}

// ------------------------------------------------------------------------------------------- Schnee statt Regen
export function startSnow(ticks, thunder = false) {
  if (realWeather() !== "Clear") overworld().setWeather("Clear", ticks);
  setSnowfall({ left: ticks, thunder });
}
world.beforeEvents.weatherChange.subscribe(guard("Winterwetter", event => {
  if (season() !== "winter" || event.newWeather === "Clear") return;
  event.cancel = true;
  const ticks = event.duration > 0 ? event.duration : randInt(6000, 18000), thunder = event.newWeather === "Thunder";
  later(1, () => setSnowfall({ left: ticks, thunder }), "Winterwetter");
}));
every(20, () => {
  if (snowfall()) snowOn(20);
  // Regen, der schon vor dem Winter begann
  else if (current === "winter" && realWeather() !== "Clear") startSnow(randInt(6000, 12000), realWeather() === "Thunder");
}, "Schneefall");

/** Flocken um jeden Spieler, der im Freien ist und wo es kalt genug ist. (Im Herbst regnet es in der Taiga noch nach dem Willen des Spiels: Schneeregen.) */
const snowy = new Set();
every(10, () => {
  const falling = !!snowfall(), sleet = !falling && current === "autumn" && raining();
  if (!falling && !sleet && !snowy.size) return;
  for (const player of overworldPlayers()) {
    const eye = player.getHeadLocation(), biome = biomeAt(player.dimension, eye);
    // (wo es ohnehin schneit, tut es das Spiel selbst)
    const cold = falling ? freezes(biome, eye.y) : sleet && freezes(biome, eye.y) && temperatureAt(biome, eye.y) >= FROSTY, open = cold ? openness(player) : 0;
    if (!cold || open < 0.12) {
      if (snowy.delete(player.id)) fog(player, "snowfall");
      continue;
    }
    snowy.add(player.id);
    fog(player, "snowfall", open > 0.4 ? "snowfall" : undefined, 8);
    const angle = wind(), breeze = (falling ? snowfall().thunder : thundering()) ? 0.09 : 0.025;
    particle(player, "kingdomsatwar:snowfall", { x: eye.x - Math.cos(angle) * 2, y: eye.y + 7, z: eye.z - Math.sin(angle) * 2 }, { mere: true, count: Math.round((26 + 24 * open) * (falling ? 1 : 0.6)), motion: { x: Math.cos(angle) * breeze, y: -0.14, z: Math.sin(angle) * breeze } });
  }
}, "Schneefall: Flocken");
world.afterEvents.playerLeave.subscribe(({ playerId }) => snowy.delete(playerId));
onLeave(player => snowy.delete(player.id) && fog(player, "snowfall"));

/** Hier liegt kein Schnee: Halbes, Schmales, Eis, Felder. */
const BARE = /_slab|stairs|_fence|_wall|farmland|grass_path|glass|door|chest|bed$|lantern|anvil|campfire|ice$|cactus|hopper|cauldron|composter|lectern|skull|head$|_pot|^kingdomsatwar:/;
const OWN = new Set(["kingdomsatwar:frozen_soil", "kingdomsatwar:rime_stone", "kingdomsatwar:burnt_soil", "kingdomsatwar:peat"]);
/** Brennt hier in der Nähe ein Licht, an dem Schnee schmilzt? (Am Tag verrät das Spiel das Licht der Fackeln nicht, darum nach den Blöcken.) */
const warmth = { includeTypes: LIGHTS };
function warm(dimension, { x, y, z }) {
  try {
    return dimension.containsBlock(new BlockVolume({ x: x - 3, y: y - 2, z: z - 3 }, { x: x + 3, y: y + 3, z: z + 3 }), warmth, true);
  } catch {
    return true;
  }
}
let layer;
/** Eine Stelle im Winter: Schnee bleibt liegen (`fall`: es schneit gerade), Wasser gefriert. Gibt zurück, was geschah – oder geschehen soll, wenn `act` die
 *  Änderung nur entgegennimmt; bis dahin kann dort jemand gebaut haben, darum sieht sie selbst noch einmal nach. */
export function settle(dimension, x, z, { fall = true, now = season(), biome, act = change => change() } = {}) {
  const top = crown(dimension, x, z);
  if (!top) return undefined;
  const at = { x: top.x, y: top.y + 1, z: top.z }, place = biome ?? biomeAt(dimension, at);
  if (!seasonal(place) || !freezes(place, at.y, now)) return undefined;
  if (isWater(top.typeId)) {
    if (top.permutation.getState("liquid_depth") !== 0 || warm(dimension, at)) return undefined;
    const { location } = top;
    act(() => isWater(idAt(dimension, location)) && dimension.setBlockType(location, "minecraft:ice"));
    return "ice";
  }
  const { typeId } = top;
  // (Laub, dessen Baum gefällt wurde, vergeht gleich – dann fiele der Schnee darauf als Schneeball herunter: Um ein frisches Dorf lagen fast achtzig)
  if (isLeaves(typeId) && top.permutation.getState("update_bit")) return undefined;
  if (!fall || !(isLeaves(typeId) || (isFirm(top) && (!BARE.test(typeId) || OWN.has(typeId)))) || !isAir(idAt(dimension, at)) || warm(dimension, at)) return undefined;
  layer ??= BlockPermutation.resolve("minecraft:snow_layer", { height: 0 });
  act(() => isAir(idAt(dimension, at)) && dimension.setBlockPermutation(at, layer));
  return "snow";
}
/** Tauwetter an dieser Stelle: Schnee schmilzt Schicht um Schicht, Eis wird wieder Wasser. */
export function thaw(dimension, x, z, { now = season(), biome, act = change => change() } = {}) {
  const top = crown(dimension, x, z);
  if (!top) return undefined;
  const snow = top.typeId === "minecraft:snow_layer", ice = top.typeId === "minecraft:ice";
  if (!snow && !ice) return undefined;
  const place = biome ?? biomeAt(dimension, top.location);
  if (!seasonal(place) || freezes(place, top.y, now)) return undefined;
  const { location, typeId, permutation } = top, height = snow ? permutation.getState("height") ?? 0 : 0;
  act(() => {
    if (idAt(dimension, location) !== typeId) return;
    if (height > 0) dimension.setBlockPermutation(location, permutation.withState("height", height - 1));
    else dimension.setBlockType(location, ice ? "minecraft:water" : "minecraft:air");
  });
  return snow ? "snow" : "ice";
}
/**
 * Sieht in der Nähe jedes Spielers (bis `reach` weit) an `times` zufälligen Stellen nach; sagt, ob es irgendwo etwas zu tun gab. Alle liegen im selben Stück
 * Land (16 × 16): Jede Änderung lässt das Gerät ihr Stück neu bauen – zehn auf einmal kosten es so viel wie eine, über die Gegend verstreut zehnmal so viel.
 * Darum geschieht am Ende alles zugleich. Nachgesehen wird vorher, je Tick an drei Stellen: Alle in einem Tick hielten den Server alle zwei Sekunden an.
 */
async function sprinkle(reach, times, look) {
  const dimension = overworld(), piece = v => Math.floor((v + randInt(-reach, reach)) / 16) * 16, changes = [];
  const fields = overworldPlayers().map(({ location: { x, z } }) => [piece(x), piece(z)]);
  for (let i = 0; i < times; i++) {
    if (i && i % 3 === 0) await wait(1);
    for (const [x0, z0] of fields) {
      const x = x0 + randInt(0, 15), z = z0 + randInt(0, 15);
      if (isLoaded(dimension, x, z)) look(dimension, x, z, change => changes.push([x, z, change]));
    }
  }
  for (const [x, z, change] of changes) if (isLoaded(dimension, x, z)) change();
  return changes.length > 0;
}
/** Arbeitet mit vollem Eifer, solange es etwas zu tun gibt; nach `patience` vergeblichen Malen kommt nur noch jedes `rest`-te dran. */
function eager(patience, rest, work) {
  let idle = 0, turn = 0, busy = false;
  return async () => {
    if (busy || idle >= patience && ++turn % rest) return;
    busy = true;
    try {
      const worked = await work();
      if (worked !== undefined) idle = worked ? 0 : idle + 1;
    } finally {
      busy = false;
    }
  };
}
// Jedes dritte Mal nah beim Spieler: Dort sieht man es liegen bleiben
let near = 0;
const reach = far => (++near % 3 ? far : 24);
every(40, eager(6, 6, () => {
  const now = current, fall = raining();
  if (now !== "winter" && !(fall && now === "autumn")) return undefined;
  return sprinkle(reach(64), 30, (dimension, x, z, act) => settle(dimension, x, z, { fall, now, act }));
}), "Schnee und Eis");
every(40, eager(3, 6, () => {
  const now = current;
  return now === "winter" ? undefined : sprinkle(reach(72), 32, (dimension, x, z, act) => thaw(dimension, x, z, { now, act }));
}), "Tauwetter");

// ------------------------------------------------------------------------------------------- Laub und Blüten
/** Herbstlaub: je Landschaft rot, orange oder golden; Birken immer golden. In den ersten Tagen (turnDays) ist noch Grün darin, und es fällt erst wenig. */
const AUTUMN = [0xd8401e, 0xeb7f1f, 0xe5b12a], BIRCH = 0xf0c030, GREEN = 0x79a03c;
const hue = biome => [...biome].reduce((sum, c) => (sum * 31 + c.charCodeAt(0)) | 0, 7);
const blend = (a, b, f) => [16, 8, 0].reduce((sum, s) => sum | Math.round(((a >> s) & 255) * (1 - f) + ((b >> s) & 255) * f) << s, 0);
/** Wie weit sich das Laub in dieser Jahreszeit schon umgefärbt hat (bis 1). */
export const turned = (d = day()) => Math.min(1, (dayInSeason(d) + 1) / turnDays());
every(12, () => {
  const now = current, share = turned();
  // (im Winter fällt in diesen Tagen das letzte)
  if (now === "summer" || (now === "winter" && dayInSeason(day()) >= turnDays()) || raining()) return;
  const dimension = overworld();
  for (const player of overworldPlayers()) {
    if (openness(player) < 0.3) continue;
    const look = player.getViewDirection(), at = player.location;
    for (let i = 0; i < 2; i++) {
      const x = Math.floor(at.x + look.x * 7 + rand(-9, 9)), z = Math.floor(at.z + look.z * 7 + rand(-9, 9));
      const top = crown(dimension, x, z, at.y + 40);
      if (!top || !isLeaves(top.typeId) || /spruce|jungle|mangrove|_cherry|cherry_/.test(top.typeId) || !seasonal(biomeAt(dimension, top.location))) continue;
      // unter die Krone
      let y = top.y;
      while (y > top.y - 6 && isLeaves(idAt(dimension, { x, y: y - 1, z }))) y--;
      if (now === "spring") {
        if (chance(0.6)) particle(player, "cherry_leaves", { x: x + rand(0, 1), y: y - 0.1, z: z + rand(0, 1) }, { mere: true });
      } else particle(player, "tinted_leaves", { x: x + rand(0, 1), y: y - 0.1, z: z + rand(0, 1) },
        { mere: true, count: now === "autumn" ? 1 + Math.round(3 * share) : 2, spread: { x: 1.4, y: 0.2, z: 1.4 }, color: now === "winter" ? 0x8a6a48 : blend(GREEN, /birch/.test(top.typeId) ? BIRCH : AUTUMN[Math.abs(hue(biomeAt(dimension, top.location))) % 3], share) });
    }
  }
}, "Laub");
