// Der Marktstand: Man legt Marktwaren aus (Feldfrüchte, Speisen, Getränke, Wolle, Leder, Holz, Stein …), und tagsüber kommen Leute aus dem Dorf oder der
// Siedlung, sehen sich um, kaufen einen Posten und gehen wieder. Die Münzen liegen in der Kasse. Er gehört dem, der ihn aufgestellt hat.
//   Leute im Umkreis von 24 Blöcken; im Schnitt alle anderthalbtausend Ticks einer, mit mehr Leuten ringsum öfter; nachts ist geschlossen.
import { ItemStack, world } from "@minecraft/server";
import { nameOf } from "../core/icons.js";
import { emit } from "../core/bus.js";
import { give, hand, price, split, stacks } from "../core/coins.js";
import { block } from "../core/components.js";
import { everyone } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { kind } from "../core/kinds.js";
import { everyBody, face, go, quit } from "../core/mind.js";
import { list, form } from "../core/menu.js";
import { book } from "../core/store.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { every, now as tick, soon } from "../core/time.js";
import { flat } from "../core/vec.js";
import { WALK, standable } from "../core/walk.js";
import { picture } from "../core/trade.js";
import { front, setState } from "../craft/station.js";
import { DYES, dyeItem } from "../craft/dyes.js";
import { spouts } from "../craft/hoppers.js";
import { SHELF } from "../data/town_shelf.js";
import { layOut, lotOf, restock, room, stackOf, wares, worth } from "./market.js";
import { gesture, hold, say } from "./people.js";
import { clock, now } from "./state.js";
import { DAY } from "./types.js";
import { CITIZEN } from "./citizens.js";
import { VILLAGER } from "./villagers.js";

export const STALL = "kingdomsatwar:market_stall";
export const SHELVES = 9;
const RADIUS = 24, INTERVAL = 1500, FIRST = 400, VISIT = 600, RETRY = 200, BROWSE = 40, FROM = 1000, UNTIL = 11500, GOLD = 81;

/** „Welt|x,y,z“ der unteren Hälfte -> { o, on (Besitzer), g: Auslage, till, rest: Bruchteile einer Münze, next, day, sold, earned, total } */
const stalls = book("kaw:stalls", () => ({}));
/** Was nur im Speicher steht: { visitor, until, status, people } */
const live = new Map();
const keyOf = (dimension, { x, y, z }) => `${dimension.id}|${x},${y},${z}`;
const placeOf = key => {
  const [dimension, at] = key.split("|"), [x, y, z] = at.split(",").map(Number);
  return { dimension: world.getDimension(dimension), at: { x, y, z } };
};
const lower = found => (found.permutation.getState("minecraft:multi_block_part") === 1 ? found.below() : found);
/** Der Stand an dieser Stelle; wer einen ohne Besitzer (aus einem Befehl) zuerst öffnet, dem gehört er. */
export function stallAt(dimension, at, player) {
  const key = keyOf(dimension, at), own = (stalls.data[key] ??= { g: [], till: 0, rest: 0, next: FIRST, day: -1, sold: 0, earned: 0, total: 0 });
  if (!own.o && player) {
    Object.assign(own, { o: player.id, on: player.name });
    stalls.touch();
  }
  return own;
}

/** Ist Markt? */
export const open = () => clock() >= FROM && clock() < UNTIL;
/** Wer in der Nähe einkaufen könnte: wache Dorfbewohner (keine Vampire) und Bürger – aber kein Baumeister mitten im Bau. */
export const customers = (dimension, at) => [...everyBody(VILLAGER), ...everyBody(CITIZEN)].filter(body => {
  const { entity } = body, p = entity.location;
  return entity.dimension.id === dimension.id && body.resting !== 1 && !body.vampire && !body.errand && !body.aloft && body.doing !== "arbeit builder" && !["fliehen", "schlafen", "bedienen", "aufstand", "verstecken", "krönung"].includes(body.doing)
    && Math.abs(p.x - at.x) <= RADIUS && Math.abs(p.z - at.z) <= RADIUS && Math.abs(p.y - at.y) <= 8;
});
/** Mit mehr Leuten ringsum öfter (höchstens fast doppelt so oft), gewürfelt ±25 %. */
const interval = people => Math.round(INTERVAL / (1 + 0.12 * Math.max(0, Math.min(7, people - 1))) * (0.75 + 0.5 * Math.random()));

/** Wo ein Kunde steht: vor der Theke, sonst daneben. */
function counter(dimension, at) {
  const found = dimension.getBlock(at), f = front(found), side = { x: -f.z, z: f.x };
  for (const [a, b] of [[1, 0], [1, 1], [1, -1], [0, 1], [0, -1]]) {
    for (const dy of [0, -1]) {
      const spot = { x: at.x + f.x * a + side.x * b, y: at.y + dy, z: at.z + f.z * a + side.z * b };
      if (standable(dimension, spot)) return { x: spot.x + 0.5, y: spot.y, z: spot.z + 0.5 };
    }
  }
  return undefined;
}

/** Die Farbe der Krümel, je Warengruppe (market.js, GROUPS) */
const DUST = [0xd9b24a, 0xc8502e, 0xb5553f, 0x8fa3ad, 0x9a6a2c, 0xe0ddd2, 0x9a7a4f, 0xc08a4a];
/** Verkauft einen Posten (an diesen Kunden); wahr, wenn etwas über die Theke ging. */
export function sell(key, body) {
  const own = stalls.data[key], { dimension, at } = placeOf(key), state = live.get(key) ?? {};
  if (!own) return false;
  state.visitor = undefined;
  own.next = interval(state.people ?? 1);
  const goods = own.g.filter(({ id }) => lotOf(id));
  if (!open() || !goods.length) return false;
  const shelf = goods[Math.floor(Math.random() * goods.length)], n = Math.min(lotOf(shelf.id)[0], shelf.n), value = worth({ ...shelf, n }) + own.rest, bronze = Math.floor(value + 1e-6);
  shelf.n -= n;
  if (!shelf.n) own.g.splice(own.g.indexOf(shelf), 1);
  own.rest = Math.max(0, value - bronze);
  own.till += bronze;
  own.sold++;
  own.earned += bronze;
  own.total += bronze;
  stalls.touch();
  show(key);
  // Münzen klimpern, ein wenig von der Ware stäubt, der Kunde freut sich
  sound(dimension, "minecraft:block.chain.hit", at, { volume: 0.5, pitch: 1.7 });
  particle(dimension, "item", { x: at.x + 0.5, y: at.y + 0.85, z: at.z + 0.5 }, { color: DUST[lotOf(shelf.id)[2]], count: 6, spread: { x: 0.15, y: 0.05, z: 0.15 }, speed: 0.05 });
  if (body?.entity.isValid) {
    const p = body.entity.location;
    gesture(body.entity, "nod");
    say(body, "yes", 0.6);
    particle(dimension, "happy_villager", { ...p, y: p.y + 2.02 }, { count: 4, spread: { x: 0.25, y: 0.15, z: 0.25 } });
  }
  const owner = everyone().find(player => player.id === own.o);
  if (owner?.isValid) {
    emit("feat", { player: owner, id: "kingdoms/market_day" });
    if (own.total >= GOLD) emit("feat", { player: owner, id: "kingdoms/market_gold" });
  }
  return true;
}
/** Der Gang zum Stand: hin, sich umsehen, kaufen, wieder an die Arbeit. */
function visit(key, body, spot, at) {
  const end = tick() + VISIT;
  body.errand = function* () {
    try {
      hold(body, undefined);
      const there = yield* go(body, spot, { speed: WALK, reach: 0.9, jump: false, patience: VISIT });
      if (tick() > end || !there && flat(body.entity.location, spot) > 2.2) return;
      for (let i = 0; i < 2; i++) {
        face(body.entity, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
        if (i) gesture(body.entity, "talk");
        yield BROWSE / 2;
      }
      sell(key, body);
    } finally {
      body.errand = undefined;
    }
  };
  quit(body);
  body.ask = body.wake = 0;
}

/** Trichter am Marktstand und am Kartentisch: Einer von der Seite legt Waren nach, einer darunter holt die Münzen aus der Kasse (die größten zuerst). Wahr, wenn sich etwas getan hat. */
export const piped = (found, own, size) => spouts(found, stack => restock(own.g, stack, size), bag => {
  if (own.till < 1) return false;
  const { coin } = split(own.till).find(({ n }) => n);
  if (bag.addItem(new ItemStack(coin.item))) return false;
  own.till -= coin.value;
  return true;
});

/** Alle zwanzig Ticks, wie in Java. */
export function serve(key, own) {
  const { dimension, at } = placeOf(key);
  if (!dimension.isChunkLoaded(at)) return;
  const found = dimension.getBlock(at);
  if (!found?.typeId) return;                                             // (sein Land kommt oder geht gerade: Ob er noch steht, weiß niemand)
  if (found.typeId !== STALL) return void lost(key);
  if (!live.has(key)) live.set(key, {});
  if (piped(found, own, SHELVES)) stalls.touch();
  show(key);
  const state = live.get(key), today = Math.floor(now() / DAY.length);
  if (today !== own.day) Object.assign(own, { day: today, sold: 0, earned: 0 });
  const market = open(), around = market ? customers(dimension, at) : [];
  state.people = around.length + (state.visitor ? 1 : 0);
  state.status = !market ? "closed" : !own.g.some(({ id }) => lotOf(id)) ? "empty" : state.people ? "open" : "no_customers";
  // ein Kunde ist unterwegs: abwarten (kommt er nicht an, versucht es bald ein anderer)
  if (state.visitor) {
    if (tick() > state.until || state.status !== "open" || !state.visitor.errand) [state.visitor, own.next] = [undefined, RETRY];
    return;
  }
  if (state.status !== "open") return;
  own.next -= 20;
  if (own.next > 0) return;
  const body = around[Math.floor(Math.random() * around.length)], spot = counter(dimension, at);
  if (!spot) {
    // kein Platz vor der Theke: Dann kauft er im Vorbeigehen, wenn er nah genug ist
    if (flat(body.entity.location, at) < 6) sell(key, body);
    else own.next = RETRY;
    return;
  }
  state.visitor = body;
  state.until = tick() + VISIT + BROWSE;
  visit(key, body, spot, at);
}
every(20, () => {
  for (const [key, own] of Object.entries(stalls.data)) serve(key, own);
}, "Marktstände");
/** Für Proben: der nächste Kunde gleich. */
export const hurry = key => (stalls.data[key].next = 0);
export const visitorOf = key => live.get(key)?.visitor;

/** Auf der Theke liegt, was ausliegt: ein unsichtbares Wesen trägt die Waren (tools/kaw/shelf.py), denn ein Block kennt nur ein paar Zustände, der Markt vierhundert Dinge. */
const GOODS = "kingdomsatwar:market_goods", PLACES = 6;
/** Das Wesen dieses Stands: das von vorhin, eines, das hier schon steht, oder ein neues – aber erst beim dritten Mal: Nach dem Laden kommen die Wesen später als die Blöcke. */
function trayOf(key, found) {
  const state = live.get(key) ?? live.set(key, {}).get(key);
  if (state.tray?.isValid) return state.tray;
  const { x, y, z } = found.location, { dimension } = found, home = { x: x + 0.5, y, z: z + 0.5 }, [first, ...more] = dimension.getEntities({ type: GOODS, location: home, maxDistance: 0.7 });
  for (const one of more) one.remove();
  state.missing = first ? 0 : (state.missing ?? 0) + 1;
  if (!first && state.missing < 3) return undefined;
  const f = front(found), yaw = Math.atan2(-f.x, f.z) * 180 / Math.PI;
  state.tray = first ?? dimension.spawnEntity(GOODS, home, { initialPersistence: true, initialRotation: yaw });
  state.tray.setRotation({ x: 0, y: yaw });
  state.missing = 0;
  state.shown = undefined;
  return state.tray;
}
/** Zeigt die ersten sechs Waren (ab 8 und ab 32 Stück als Häufchen) und ein Türmchen aus der größten Münze der Kasse. */
function show(key) {
  const { dimension, at } = placeOf(key), found = dimension.isChunkLoaded(at) && dimension.getBlock(at), own = stalls.data[key];
  if (!found || found.typeId !== STALL || !own) return;
  // (bis zum 28.12.2026 lagen dort sechs Muster der häufigsten Warengruppe, gemalt als Blockzustand; beide Hälften zugleich, sonst hält das Spiel den Stand für zerbrochen)
  if (found.permutation.getState("kaw:goods")) for (const half of [found, found.above()]) if (half?.typeId === STALL) setState(half, "kaw:goods", 0);
  const tray = trayOf(key, found);
  if (!tray) return;
  const wares = own.g.filter(({ id }) => SHELF[id]).slice(0, PLACES).map(({ id, n }) => SHELF[id] + (n >= 32 ? 2 : n >= 8 ? 1 : 0)), coins = split(own.till), top = coins.findIndex(({ n }) => n);
  const till = top < 0 ? 0 : 4 * (coins.length - top) + Math.min(3, Math.floor(coins.reduce((sum, { n }) => sum + n, 0) / 8)), told = [...wares, till].join(), state = live.get(key);
  if (state.shown === told) return;
  state.shown = told;
  for (let i = 0; i < PLACES; i++) tray.setProperty(`kingdomsatwar:g${i}`, wares[i] ?? 0);
  tray.setProperty("kingdomsatwar:coins", till);
}
// Ist der Stand fort (gesprengt, mit einem Befehl weggeräumt), während sein Land nicht geladen war, gehen die Waren mit
kind(GOODS, {
  load: tray => soon(() => {
    if (!tray.isValid) return;
    const { x, y, z } = tray.location, at = { x: Math.floor(x), y: Math.floor(y + 0.01), z: Math.floor(z) };
    if (!stalls.data[keyOf(tray.dimension, at)]) tray.remove();
  }, "Auslage"),
});

// ------------------------------------------------------------------------------------------------ Aufstellen, umfärben, abbauen
/** Der Stand ist fort: Waren und Münzen fallen zu Boden. */
function lost(key) {
  const own = stalls.data[key], { dimension, at } = placeOf(key);
  delete stalls.data[key];
  live.delete(key);
  stalls.touch();
  if (dimension.isChunkLoaded(at)) for (const tray of dimension.getEntities({ type: GOODS, location: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, maxDistance: 0.7 })) tray.remove();
  if (own) spill(own, dimension, { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 });
}
/** Schüttet Auslage und Kasse aus (auch die des Kartentischs). Danach ist beides leer: Wer noch das Fenster davor offen hat, bekäme sonst alles ein zweites Mal. */
export function spill(own, dimension, at) {
  const { till } = own;
  own.till = 0;
  for (const shelf of own.g.splice(0)) dimension.spawnItem(stackOf(shelf, shelf.n), at);
  for (const coins of stacks(till)) dimension.spawnItem(coins, at);
}
block(STALL, {
  beforeOnPlayerPlace({ player, block: found, dimension }) {
    const at = found.location;
    if (player) soon(() => player.isValid && dimension.getBlock(at)?.typeId === STALL && stallAt(dimension, at, player));
  },
  onPlayerInteract({ player, block: found }) {
    if (!player) return;
    const base = lower(found), hand = player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand"), color = hand.hasItem() && Object.keys(DYES).find(name => dyeItem(name) === hand.typeId);
    if (color && base.permutation.getState("kaw:color") !== color) {
      for (const half of [base, base.above()]) if (half?.typeId === STALL) setState(half, "kaw:color", color);
      sound(base.dimension, "minecraft:item.dye.use", base.location);
      if (player.getGameMode() !== "Creative") hand.amount > 1 ? hand.amount-- : hand.setItem();
      return;
    }
    const own = stallAt(base.dimension, base.location, player);
    if (own.o !== player.id && player.getGameMode() !== "Creative") return void actionbar(player, "§6", t("message.kingdomsatwar.market_stall.foreign", own.on));
    openStall(player, keyOf(base.dimension, base.location));
  },
  onBreak({ block: found, dimension, brokenBlockPermutation }) {
    const { x, y, z } = found.location, key = keyOf(dimension, { x, y: y - (brokenBlockPermutation.getState("minecraft:multi_block_part") === 1 ? 1 : 0), z });
    soon(() => stalls.data[key] && dimension.getBlock(placeOf(key).at)?.typeId !== STALL && lost(key));
  },
});

// ------------------------------------------------------------------------------------------------ Fenster
const G = "gui.kingdomsatwar.market_stall.";
/** „12 × Brot“ – bei Getränken mit ihren Sternen. */
export const wareName = ({ id, n, s }) => join(`${n} × `, nameOf(id), s ? ` §6${s}★§r` : "");
const lotLine = id => join("§8", t(`${G}price`, lotOf(id)[0], price(Math.max(1, Math.round(worth({ id, n: lotOf(id)[0] }))))));

export async function openStall(player, key) {
  sound(player.dimension, "WOOL_PLACE", placeOf(key).at, { volume: 0.7, pitch: 1.1 });
  for (;;) {
    const own = stalls.data[key];
    if (!own || !player.isValid) return;
    serve(key, own);
    const state = live.get(key) ?? {}, status = state.status ?? "closed";
    const head = status === "open" ? [join("§2", t(`${G}open`, state.people)), join("§7", state.visitor ? t(`${G}coming`) : t(`${G}next`, Math.max(0, Math.round(own.next / 20))))] : [join("§c", t(`${G}${status}`)), join("§7", t(`${G}${status}.hint`))];
    const again = await list(player, {
      title: nameOf(STALL),
      body: lines(...head, join("§7", t(`${G}today`, own.sold), " · ", t(`${G}earned`), " ", price(own.earned))),
      entries: [
        { text: t("kaw.town.stall.add"), info: join("§8", t("kaw.town.stall.room", SHELVES - own.g.length)), icon: "textures/ui/color_plus", run: () => putOut(player, own.g, SHELVES, () => stalls.data[key] === own).then(() => (stalls.touch(), show(key), true)) },
        ...own.g.map(shelf => ({ text: wareName(shelf), info: join("§8", t("kaw.town.stall.back")), icon: picture([shelf.id]), run: () => (takeBack(player, own.g, shelf), stalls.touch(), show(key), true) })),
        own.till > 0 && { text: join(t(`${G}till`), ": ", price(own.till)), info: join("§8", t("kaw.town.stall.cash")), icon: "textures/kaw/item/gold_coin", run: () => (give(player, own.till, "market"), own.till = 0, stalls.touch(), sound(player.dimension, "minecraft:block.chain.hit", player.location, { volume: 0.6, pitch: 1.6 }), true) },
        { text: t("kaw.town.stall.close"), run: () => false },
      ],
    });
    if (!again) return;
  }
}
/** Was er bei sich hat und der Markt nimmt: antippen, wie viele – und es liegt in der Auslage (auch für den Kartentisch). `there()`: Steht sie noch, wenn er sich entschieden hat? */
export async function putOut(player, shelves, size, there) {
  const mine = wares(player).filter(ware => room(shelves, ware, size) > 0).sort((a, b) => worth(b) - worth(a));
  if (!mine.length) return void actionbar(player, "§6", t(shelves.length >= size ? "kaw.town.stall.full" : "kaw.town.stall.none"));
  const ware = await list(player, {
    title: t("kaw.town.stall.add"),
    entries: [...mine.map(one => ({ text: wareName(one), info: lotLine(one.id), icon: picture([one.id]), run: () => one })), { text: t("kaw.town.stall.close"), run: () => undefined }],
  });
  if (!ware) return;
  let n = Math.min(ware.n, room(shelves, ware, size));
  if (n > 1) {
    const answer = await form(player, { title: nameOf(ware.id), fields: [{ type: "slider", label: t("kaw.town.stall.amount"), min: 1, max: n, value: n }], submit: t("kaw.town.stall.add") });
    if (!answer) return;
    n = Math.round(answer[0]);
  }
  if (there() && layOut(player, shelves, ware, n, size)) sound(player.dimension, "random.pop", player.location, { volume: 0.4, pitch: 0.8 });
}
export function takeBack(player, shelves, shelf) {
  const i = shelves.indexOf(shelf);
  if (i < 0) return;
  shelves.splice(i, 1);
  hand(player, stackOf(shelf, shelf.n));
  sound(player.dimension, "random.pop", player.location, { volume: 0.4 });
}
