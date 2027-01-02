// Die Jahreszeiten (wie Seasons in der Java-Mod; wann welche ist, weiß calendar.js). Im Winter schneit es in gemäßigten Landschaften statt zu regnen,
// Seen und Flüsse frieren zu, und draußen wächst nur halb so viel; im Frühling taut es (thaw.js), und die Felder sprießen etwas schneller (fields.js).
//
// Bedrock lässt es in einer Landschaft entweder regnen oder schneien. Darum hält der Winter den Regen des Spiels an und bringt seinen eigenen
// Schneefall: Flocken um jeden Spieler, dazu Schnee und Eis, die nach und nach liegen bleiben. Für alle Ereignisse zählt er als Regen (weather.js).
// Auch die Farbe des Laubs kann ein Addon zur Laufzeit nicht ändern – dafür fallen im Herbst rote, orange und goldene Blätter von den Bäumen, im
// Frühling Blüten.
import { BlockPermutation, BlockVolume, system, world } from "@minecraft/server";
import { LIGHTS } from "../data/events.js";
import { emit } from "../core/bus.js";
import { particle } from "../core/fx.js";
import { playerBook } from "../core/store.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, later, wait } from "../core/time.js";
import { chance, pick, rand, randInt } from "../core/vec.js";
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
export const freezes = (biome, y, now) => temperature(biome, y, now) < FROSTY;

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

// ------------------------------------------------------------------------------------------- Laub und Blüten
/** Herbstlaub: je Landschaft rot, orange oder golden; Birken immer golden. In den ersten Tagen (turnDays) ist noch Grün darin, und es fällt erst wenig. */
const AUTUMN = [0xd8401e, 0xeb7f1f, 0xe5b12a], BIRCH = 0xf0c030, GREEN = 0x79a03c;
const hue = biome => [...biome].reduce((sum, c) => (sum * 31 + c.charCodeAt(0)) | 0, 7);
const blend = (a, b, f) => [16, 8, 0].reduce((sum, s) => sum | Math.round(((a >> s) & 255) * (1 - f) + ((b >> s) & 255) * f) << s, 0);
/** Wie weit sich das Laub in dieser Jahreszeit schon umgefärbt hat (bis 1). */
export const turned = (d = day()) => Math.min(1, (dayInSeason(d) + 1) / turnDays());
/** Spieler -> { color, until, gust }: in welcher Farbe es um ihn gerade fällt, bis wann das gilt, wann der nächste Windstoß kommt (Ticks) */
const groves = new Map();
every(12, () => {
  const now = current, share = turned(), autumn = now === "autumn";
  // (im Winter fällt in diesen Tagen das letzte)
  if (now === "summer" || (now === "winter" && dayInSeason(day()) >= turnDays()) || raining()) return;
  // Weil sich die Bäume selbst nicht umfärben lassen, regnet es im Herbst Laub (wie viel ein Gerät davon verträgt, rechnet core/fx.js: `mere`)
  const dimension = overworld(), tries = autumn ? 2 + Math.round(5 * share) : 2;
  for (const player of overworldPlayers()) {
    if (openness(player) < 0.3) continue;
    const look = player.getViewDirection(), at = player.location;
    for (let i = 0; i < tries; i++) {
      // vor allem dort, wohin er blickt, im Herbst auch ringsum
      const ahead = i % 3 === 2 ? 0 : 7, far = ahead ? 9 : 14, x = Math.floor(at.x + look.x * ahead + rand(-far, far)), z = Math.floor(at.z + look.z * ahead + rand(-far, far));
      const top = crown(dimension, x, z, at.y + 40);
      if (!top || !isLeaves(top.typeId) || /spruce|jungle|mangrove|_cherry|cherry_/.test(top.typeId) || !seasonal(biomeAt(dimension, top.location))) continue;
      // unter die Krone
      let y = top.y;
      while (y > top.y - 6 && isLeaves(idAt(dimension, { x, y: y - 1, z }))) y--;
      if (now === "spring") {
        if (chance(0.6)) particle(player, "cherry_leaves", { x: x + rand(0, 1), y: y - 0.1, z: z + rand(0, 1) }, { mere: true });
        continue;
      }
      // (jede Landschaft hat ihre Farbe, dazwischen fällt auch einmal ein andersfarbiges Blatt)
      const own = /birch/.test(top.typeId) ? BIRCH : AUTUMN[Math.abs(hue(biomeAt(dimension, top.location))) % 3], color = autumn ? blend(GREEN, chance(0.75) ? own : pick(AUTUMN), share) : 0x8a6a48;
      particle(player, "tinted_leaves", { x: x + rand(0, 1), y: y - 0.1, z: z + rand(0, 1) }, { mere: true, count: autumn ? 2 + Math.round(3 * share) : 2, spread: { x: 1.4, y: 0.2, z: 1.4 }, color });
      if (!autumn) continue;
      const grove = groves.get(player.id) ?? { gust: system.currentTick + randInt(60, 200) };
      groves.set(player.id, Object.assign(grove, { color, until: system.currentTick + 40 }));
    }
  }
}, "Laub");

/** So lange (Ticks) treibt ein Windstoß Laub vorbei. */
const GUST = 36;
every(4, () => {
  if (!groves.size) return;
  const now = system.currentTick, angle = wind(), wx = Math.cos(angle), wz = Math.sin(angle);
  for (const player of overworldPlayers()) {
    const grove = groves.get(player.id);
    if (!grove) continue;
    if (now > grove.until) {
      groves.delete(player.id);
      continue;
    }
    const { color } = grove, at = player.location;
    if (now > grove.gust + GUST) grove.gust = now + randInt(200, 460);
    else if (now >= grove.gust) {
      const eye = player.getHeadLocation(), look = player.getViewDirection(), d = rand(2, 8), speed = rand(0.35, 0.6);
      particle(player, "tinted_leaves", { x: eye.x + look.x * d - wx * 5, y: eye.y + rand(-0.6, 2.4), z: eye.z + look.z * d - wz * 5 },
        { mere: true, count: 5, spread: { x: 2.6, y: 1.4, z: 2.6 }, motion: { x: wx * speed, y: rand(-0.02, 0.06), z: wz * speed }, color });
    }
    // Wer unter den Bäumen läuft, wirbelt es auf
    const { x, z } = player.getVelocity();
    if (now % 8 < 4 && player.isOnGround && Math.hypot(x, z) > 0.12) {
      particle(player, "tinted_leaves", { x: at.x, y: at.y + 0.15, z: at.z }, { mere: true, count: 2, spread: { x: 0.5, y: 0.1, z: 0.5 }, motion: { x: x * 0.5, y: 0.16, z: z * 0.5 }, color });
    }
  }
}, "Laub im Wind");
world.afterEvents.playerLeave.subscribe(({ playerId }) => groves.delete(playerId));

/** Der Dunst der Jahreszeit, dort, wo man sie spürt: Im Herbst steht die Ferne in warmem Licht, und in den ersten Stunden des Tages hängt Nebel über dem Land; im Winter ist sie
 *  blass und kalt (rp/fogs/ereignis_autumn….json, ereignis_winter.json). Jeder andere Dunst – ein Sturm, der Schneefall – geht vor. */
const MISTY = [22800, 1500];
export function haze(now = current, share = turned(), at = time()) {
  if (now === "autumn") return at >= MISTY[0] || at < MISTY[1] ? "autumn_mist" : share < 0.5 ? "autumn_1" : "autumn_2";
  return now === "winter" && share === 1 ? "winter" : undefined;
}
every(40, () => {
  const wanted = haze();
  for (const player of overworldPlayers()) {
    const at = player.location, there = wanted && at.y > 50 && seasonal(biomeAt(player.dimension, at));
    fog(player, "season", there ? wanted : undefined, 1);
  }
}, "Dunst der Jahreszeit");
onLeave(player => fog(player, "season"));
