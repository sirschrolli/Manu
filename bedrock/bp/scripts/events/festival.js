// Dorffeste (wie Festivals in der Java-Mod): Alle acht Tage, drei Tage nach Vollmond, feiern die Dörfer von sieben Uhr früh bis halb zwölf in der Nacht –
// je nach Jahreszeit Maifest, Sonnwendfest, Erntedankfest, Lichterfest. Rings um den Dorfplatz stehen geschmückte Masten, dazwischen hängen Wimpelketten (Wesen, an den
// Blöcken des Dorfs ändert sich nichts), nach Einbruch der Nacht steigt Feuerwerk auf, und es gibt die Leckerei des Fests.
//
// Andere Themen:
//   answer("festival_places", ({ dimension, at, radius }) => [{ x, y, z, name }])     wo noch gefeiert wird (Siedlung: der Platz der Spielerstadt);
//                                                                                      y ist die Höhe, auf der man steht, name ein Text
//   ask("festival")  ->  { id, treat: { item, amount, price }, day } oder nichts        damit Händler die Leckerei verkaufen und Bewohner feiern
import { ItemStack } from "@minecraft/server";
import { FESTIVALS } from "../data/events.js";
import { answer, ask, emit } from "../core/bus.js";
import { hand, pay, price as priceText } from "../core/coins.js";
import { particle, sound } from "../core/fx.js";
import { kind } from "../core/kinds.js";
import { list } from "../core/menu.js";
import { playerBook } from "../core/store.js";
import { tappable } from "../core/tap.js";
import { join, t, tell } from "../core/text.js";
import { every, stop } from "../core/time.js";
import { buyPrice, discount } from "../core/trade.js";
import { chance, dist, pick, rand, randInt } from "../core/vec.js";
import { monthly, seasonOf, untilMonthly } from "./calendar.js";
import { day, time } from "./clock.js";
import { defineEvent, feat, memory, overworldPlayers, remember, running, tellAll, titleFor } from "./frame.js";
import { blockAt, isFirm, isLoaded, isPlant, overworld, surface } from "./land.js";
import { near } from "./places.js";
import { showAt } from "./sky.js";
import { rgb } from "./words.js";

/** So viele Tage nach Vollmond wird gefeiert. */
export const FEAST_DAY = 3;
const FROM = 1000, UNTIL = 17500, FIREWORKS = 13000, NEAR = 28, REACH = 80;
const HANG = 4.55, HEIGHT = 5;
const COLOR = { may: "§a", midsummer: "§6", harvest: "§6", lights: "§b" };
/** Die Leckerei des Fests: Gegenstand, Stück, Preis in Bronze. */
const TREATS = { may: ["may_punch", 1, 6], midsummer: ["stick_bread", 2, 5], harvest: ["candy_apple", 1, 5], lights: ["candied_almonds", 1, 6] };
const VILLAGES = ["village_timber", "village_nordic", "village_clay", "village_stilt"];

/** Das Fest dieser Jahreszeit. */
export const festivalIn = season => FESTIVALS.find(f => f.season === season);
export const festivalOf = d => festivalIn(seasonOf(d));
const own = () => memory("festival", { day: -1, squares: [] });
export const isFeastDay = d => monthly(d, FEAST_DAY) || d === own().day;
/** In wie vielen Tagen das nächste Fest ist (0: heute). */
export const daysUntil = (d = day()) => untilMonthly(FEAST_DAY, d);
export const nameOf = id => t(`festival.kingdomsatwar.${id}`);
export const treatOf = id => ({ item: `kingdomsatwar:${TREATS[id][0]}`, amount: TREATS[id][1], price: TREATS[id][2] });
/** Heute wird gefeiert, auch außer der Reihe (Befehl, Proben). */
export function callFestival(on) {
  own().day = on ? day() : -1;
  remember();
}

defineEvent("festival", {
  due: () => (time() >= FROM && time() < UNTIL && isFeastDay(day()) ? { day: day(), id: festivalOf(day()).id } : undefined),
  start(data, { resumed }) {
    if (resumed) return;
    clearSquares();
    tellAll("§7", ...today(data.id));
  },
  second(data, seconds) {
    if (seconds % 5 === 0) decorate(data);
    celebrate(data);
    rockets(data);
  },
  end() {
    clearSquares();
  },
  join: (player, data) => tell(player, "§7", ...today(data.id)),
});
const today = id => [t("message.kingdomsatwar.festival.today", join(COLOR[id], "§l", nameOf(id), "§r§7"))];
answer("festival", () => {
  const data = running("festival");
  return data && { id: data.id, day: data.day, treat: treatOf(data.id) };
});

// ------------------------------------------------------------------------------------------- Der Festplatz
const POLE = "kingdomsatwar:festival_pole", GARLAND = "kingdomsatwar:festival_garland", SINCE = "kaw:feast_day";
const base = (radius, phase, count, i) => ({ x: Math.cos(phase + (i * Math.PI * 2) / count) * radius, z: Math.sin(phase + (i * Math.PI * 2) / count) * radius });
export const sag = span => 0.25 + span * 0.08;
const open = block => !!block && (block.isAir || isPlant(block.typeId) || /snow_layer|carpet/.test(block.typeId));

/** Kann hier ein Mast stehen? Fester Boden ungefähr auf Höhe des Platzes (er darf am Hang liegen), darüber alles frei: wie viel höher er steht. */
const SLOPE = 3;
function stand(dimension, { x, y, z }) {
  for (let up = SLOPE + HEIGHT + 1, clear = 0; up >= -SLOPE - 1; up--) {
    const block = blockAt(dimension, { x, y: y + up, z });
    if (open(block)) clear++;
    else return clear > HEIGHT + 1 && up < SLOPE && isFirm(block) ? up + 1 : undefined;
  }
  return undefined;
}
/** Auf welcher Höhe man auf dem Dorfplatz steht: die mittlere rings um den Brunnen. (Manches Haus und mancher Platz steht höher oder tiefer als das Dorf.) */
export function levelOf(dimension, { x, y, z }) {
  const heights = [];
  for (let i = 0; i < 16; i++) {
    const { x: dx, z: dz } = base(i % 2 ? 5 : 7, 0, 16, i), land = surface(dimension, x + dx, z + dz);
    if (land && Math.abs(land.y - y) < 16) heights.push(land.y);
  }
  return heights.length ? heights.sort((a, b) => a - b)[heights.length >> 1] : y;
}
/** Hängt eine Kette zwischen diesen Punkten frei? */
function free(dimension, a, b) {
  const drop = sag(dist(a, b));
  for (let k = 1; k < 8; k++) {
    const s = k / 8, block = blockAt(dimension, { x: Math.floor(a.x + (b.x - a.x) * s), y: Math.floor(a.y + (b.y - a.y) * s - drop * 4 * s * (1 - s)), z: Math.floor(a.z + (b.z - a.z) * s) });
    if (!open(block)) return false;
  }
  return true;
}
/** Der Ring, in dem die meisten Masten und Ketten frei stehen: { poles: [Ort], chains: [[Ort, Ort]] } */
export function ring(dimension, centre) {
  let best, score = 0;
  const middle = { x: Math.floor(centre.x) + 0.5, y: Math.floor(centre.y), z: Math.floor(centre.z) + 0.5 };
  for (let radius = 8.5; radius >= 4.5; radius -= 1) {
    const count = radius >= 6 ? 8 : 6;
    for (let k = 0; k < 6; k++) {
      const spots = [];
      for (let i = 0; i < count; i++) {
        const { x, z } = base(radius, (k * Math.PI * 2) / count / 6, count, i), at = { x: Math.floor(middle.x + x), y: middle.y, z: Math.floor(middle.z + z) };
        const dy = stand(dimension, at);
        spots.push(dy === undefined ? undefined : { x: at.x + 0.5, y: at.y + dy, z: at.z + 0.5 });
      }
      const poles = spots.filter(Boolean);
      if (poles.length < 3) continue;
      const chains = [];
      for (let i = 0; i < count; i++) {
        if (!spots[i]) continue;
        const next = [1, 2, 3].map(step => spots[(i + step) % count]).find(Boolean);
        // (eine Kette hängt gerade: am Hang nur zwischen Masten, die fast gleich hoch stehen)
        if (!next || next === spots[i] || Math.abs(next.y - spots[i].y) > 1) continue;
        const a = { ...spots[i], y: spots[i].y + HANG }, b = { ...next, y: next.y + HANG };
        if (free(dimension, a, b)) chains.push([a, b]);
      }
      const worth = chains.length * 100 + poles.length * 10 + radius;
      if (worth > score) [best, score] = [{ poles, chains }, worth];
      // besser geht es nicht
      if (chains.length === 8) return best;
    }
  }
  return best;
}

/** Schmückt den Platz um `centre`; gibt { x, y, z, name, entities } zurück – oder nichts, wo kein Mast Platz hat. */
export function dress(dimension, centre, id, name) {
  const plan = ring(dimension, centre);
  if (!plan) return undefined;
  const number = FESTIVALS.findIndex(f => f.id === id), today = day();
  for (const at of plan.poles) {
    const pole = dimension.spawnEntity(POLE, at, { initialRotation: Math.atan2(at.x - centre.x, centre.z - at.z) * 180 / Math.PI });
    pole.setProperty("kingdomsatwar:festival", number);
    pole.setDynamicProperty(SINCE, today);
  }
  for (const [a, b] of plan.chains) {
    const chain = dimension.spawnEntity(GARLAND, { x: (a.x + b.x) / 2, y: (a.y + b.y) / 2, z: (a.z + b.z) / 2 }, { initialRotation: Math.atan2(b.z - a.z, b.x - a.x) * 180 / Math.PI });
    chain.setProperty("kingdomsatwar:festival", number);
    chain.setProperty("kingdomsatwar:span", Math.max(1, Math.min(12, dist(a, b))));
    chain.setDynamicProperty(SINCE, today);
  }
  return { x: centre.x, y: centre.y, z: centre.z, name: name ?? "", poles: plan.poles };
}

/** Die Dorfplätze um die Spieler. */
function places() {
  const dimension = overworld(), found = [];
  for (const player of overworldPlayers()) {
    for (const village of VILLAGES) {
      for (const place of near(dimension, player.location, REACH, village)) found.push({ x: place.x, y: place.y + 1, z: place.z, name: place.data?.name ?? "", village: true });
    }
    found.push(...ask("festival_places", { dimension, at: player.location, radius: REACH }, []));
  }
  return found;
}
function decorate(data) {
  const dimension = overworld(), { squares } = own();
  for (const place of places()) {
    if (squares.some(s => Math.hypot(s.x - place.x, s.z - place.z) < 16) || !isLoaded(dimension, place.x - 10, place.z - 10) || !isLoaded(dimension, place.x + 10, place.z + 10)) continue;
    const centre = { x: place.x, y: place.village ? levelOf(dimension, place) : place.y, z: place.z };
    const square = dress(dimension, centre, data.id, place.name) ?? { ...centre, name: place.name ?? "", poles: [] };
    squares.push(square);
    remember();
    emit("festival", { phase: "square", id: data.id, ...square });
  }
}
function clearSquares() {
  own().squares = [];
  remember();
  for (const type of [POLE, GARLAND]) for (const entity of overworld().getEntities({ type })) entity.remove();
}
/** Gehört dieser Mast (oder diese Kette) zu dem, was heute gefeiert wird? (Acht Tage später ist es oft dasselbe Fest: Darum weiß jeder, von welchem Tag er ist.) */
function todays(entity) {
  const data = running("festival"), { x, z } = entity.location;
  return !!data && (entity.getDynamicProperty(SINCE) ?? data.day) === data.day && entity.getProperty("kingdomsatwar:festival") === FESTIVALS.findIndex(f => f.id === data.id)
    && own().squares.some(square => Math.hypot(square.x - x, square.z - z) < 12);
}
kind([POLE, GARLAND], {
  // stand noch von einem früheren Fest da (das Dorf war nicht geladen, als es zu Ende ging) – auch wenn inzwischen das nächste gefeiert wird: Das stellt seine eigenen auf
  load: entity => todays(entity) || entity.remove(),
});
tappable(POLE, (entity, player) => {
  const data = running("festival");
  if (data) openTreat(player, data.id, entity);
});

// ------------------------------------------------------------------------------------------- Mitfeiern
const book = playerBook("kaw:festivals", () => ({ greeted: -1, seen: [] }));
function celebrate(data) {
  for (const player of overworldPlayers()) {
    if (player.getGameMode() === "Spectator") continue;
    const square = own().squares.find(s => s.poles.length && Math.hypot(s.x - player.location.x, s.z - player.location.z) < NEAR && Math.abs(s.y - player.location.y) < 12);
    if (!square) continue;
    const me = book.of(player);
    if (me.greeted !== data.day) {
      me.greeted = data.day;
      titleFor(player, [COLOR[data.id], nameOf(data.id)], ["§7", square.name ? t("title.kingdomsatwar.festival.in", square.name) : t("title.kingdomsatwar.festival.village")], { fadeIn: 15, stay: 60, fadeOut: 25 });
      feat(player, "adventure/village_festival");
      book.touch(player);
    }
    if (me.seen.includes(data.id)) continue;
    me.seen.push(data.id);
    book.touch(player);
    if (me.seen.length === FESTIVALS.length) feat(player, "adventure/festival_year");
  }
}
/** Am Mast tippen: die Leckerei des Fests. */
export function openTreat(player, id, pole) {
  const { item, amount, price: base } = treatOf(id), price = buyPrice(base, discount(player, pole)), name = t(`item.${item}`);
  return list(player, {
    title: nameOf(id),
    body: t("kaw.events.festival.treat"),
    entries: [{
      text: join(amount > 1 ? `${amount}× ` : "", name), info: priceText(price), icon: `textures/kaw/item/${TREATS[id][0]}`,
      run() {
        if (!pay(player, price)) return tell(player, "§7", t("kaw.events.festival.poor"));
        hand(player, new ItemStack(item, amount));
        sound(player.dimension, "ITEM_PICKUP", player.location, { volume: 0.6, pitch: 1.2 });
        return pole.isValid ? openTreat(player, id, pole) : undefined;
      },
    }],
  });
}

// ------------------------------------------------------------------------------------------- Feuerwerk
/** Eine Rakete steigt von hier auf und zerspringt in den Farben des Fests. */
export function firework(dimension, from, colors, high = rand(16, 24)) {
  const top = { x: from.x + rand(-2.5, 2.5), y: from.y + high, z: from.z + rand(-2.5, 2.5) }, ticks = Math.round(high * 0.9);
  sound(dimension, "FIREWORK_ROCKET_LAUNCH", from, { volume: 3, pitch: rand(0.9, 1.1) });
  let age = 0;
  const run = every(1, () => {
    const f = ++age / ticks, at = { x: from.x + (top.x - from.x) * f, y: from.y + (top.y - from.y) * f, z: from.z + (top.z - from.z) * f };
    if (age < ticks) {
      if (age % 2) particle(dimension, "firework", at, { count: 2, spread: 0.05, motion: { x: 0, y: -0.08, z: 0 } });
      return;
    }
    stop(run);
    const shape = randInt(0, 3), twinkle = chance(0.4) ? 1 : 0;
    for (const color of colors) particle(dimension, "kingdomsatwar:firework_burst", at, { count: Math.round((shape === 0 ? 34 : 60) / colors.length) + 14, speed: shape === 0 ? 5 : rand(8, 11), "variable.shape": shape === 3 ? 1 : 0, "variable.twinkle": twinkle, color });
    showAt(dimension, at, { image: "halo", size: 5, color: rgb(colors[0]), life: 0.35 });
    sound(dimension, shape ? "FIREWORK_ROCKET_LARGE_BLAST" : "FIREWORK_ROCKET_BLAST", at, { volume: 6, pitch: rand(0.9, 1.1) });
    if (twinkle) sound(dimension, "FIREWORK_ROCKET_TWINKLE", at, { volume: 5, pitch: 1 });
  }, "Feuerwerk");
}
/** Festplatz -> Ticks bis zur nächsten Rakete */
const next = new Map();
function rockets(data) {
  if (time() < FIREWORKS) return;
  const dimension = overworld(), { colors } = FESTIVALS.find(f => f.id === data.id);
  for (const square of own().squares) {
    const key = `${square.x},${square.z}`, left = (next.get(key) ?? 0) - 20;
    next.set(key, left > 0 ? left : randInt(70, 220));
    if (left > 0 || !overworldPlayers().some(player => dist(player.location, square) < 72)) continue;
    const pole = pick(square.poles) ?? { x: square.x, y: square.y, z: square.z }, first = randInt(0, 4);
    firework(dimension, { ...pole, y: pole.y + HEIGHT + 0.6 }, Array.from({ length: randInt(1, 3) }, (_, i) => colors[(first + i) % colors.length]));
  }
}
