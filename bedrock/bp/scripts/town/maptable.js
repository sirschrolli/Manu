// Der Kartentisch und die Handelskarawane: Auf der Karte wählt man ein Dorf, lädt Marktwaren auf, zahlt den Proviant (und, wenn man will, Geleitschutz) –
// und die Karawane zieht los. Sie ist so lange unterwegs, wie der Weg weit ist, auch wenn niemand hinsieht, und bringt den Erlös in die Kasse des Tischs.
// Weiter entfernte Dörfer zahlen mehr, was ein Dorf gerade sucht, bringt noch einmal mehr, vom Selben nimmt es nur das erste Bündel zum vollen Preis.
// Unterwegs können Banditen sie überfallen: Dann kommt nur die Hälfte heim. Den Führer und seine Lamas zeigt caravan.js.
import { system, world } from "@minecraft/server";
import { ask, emit } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { give, pay, price } from "../core/coins.js";
import { block } from "../core/components.js";
import { everyone } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { nameOf } from "../core/icons.js";
import { list, drawn as pictured } from "../core/menu.js";
import { book } from "../core/store.js";
import { actionbar, join, lines, t, tell } from "../core/text.js";
import { every, guard, report, soon, wait } from "../core/time.js";
import { picture } from "../core/trade.js";
import { octant, rough } from "../war/compass.js";
import { work as paced } from "../world/pace.js";
import { nearest } from "../world/plan.js";
import { placeById, placesNear } from "../world/places.js";
import { appear, setOff } from "./caravan.js";
import { COLS, WIDE, mapRows, mapped, sketched, survey, urgently } from "./landmap.js";
import { GROUPS, alike, groupOf, lotOf, worth } from "./market.js";
import { toward } from "./rumors.js";
import { piped, putOut, spill, takeBack, wareName } from "./stall.js";
import { today } from "./state.js";
import { villageName } from "./villagers.js";

export const TABLE = "kingdomsatwar:map_table";
const SHELVES = 9, GOLD = 81;
/** Blöcke je Sekunde, Ticks auf dem Markt, mehr für das Gesuchte, so nah und so weit darf ein Dorf sein. */
const SPEED = 6, MARKET = 1200, WANTED = 0.2, NEAREST = 150, FARTHEST = 4000;
/** So nah muss jemand sein, damit man sie heimkommen sieht; so lange hat sie dafür Zeit. */
const WATCH = 48, HOMECOMING = 1200;
const KINDS = ["village_timber", "village_clay", "village_nordic", "village_stilt"];

/** „Welt|x,y,z“ -> { o, on, g: Ladung, till, goal, escort, trip, last: { pay, robbed, to }, trips, total, scouted, land: die Landkarte (landmap.js) } */
const tables = book("kaw:tables", () => ({}));
const keyOf = (dimension, { x, y, z }) => `${dimension.id}|${x},${y},${z}`;
const placeOf = key => {
  const [dimension, at] = key.split("|"), [x, y, z] = at.split(",").map(Number);
  return { dimension: world.getDimension(dimension), at: { x, y, z } };
};
export function tableAt(dimension, at, player) {
  const own = (tables.data[keyOf(dimension, at)] ??= { g: [], till: 0, trips: 0, total: 0 });
  if (!own.o && player) {
    Object.assign(own, { o: player.id, on: player.name });
    tables.touch();
  }
  return own;
}

// ------------------------------------------------------------------------------------------------ Was eine Fahrt kostet und bringt
export const distanceBonus = far => Math.min(0.4, far / 100 * 0.015);
export const fee = far => 2 + Math.floor(far / 200);
export const escortFee = far => 9 + Math.floor(far / 150);
export const risk = (far, escort) => Math.min(0.25, 0.04 + far / 15000) * (escort ? 0.4 : 1);
export const duration = far => Math.round(2 * far / SPEED * 20) + MARKET;
/** Was ein Dorf gerade sucht: zwei Warengruppen, alle drei Tage andere. */
export function demand({ x, z }, day = today()) {
  let h = (Math.imul(Math.round(x), 73856093) ^ Math.imul(Math.round(z), 19349663) ^ Math.imul(Math.floor(day / 3), 83492791)) >>> 0;
  h = Math.imul(h ^ h >>> 15, 2246822519) >>> 0;
  h = (h ^ h >>> 13) >>> 0;
  const n = GROUPS.length, first = h % n;
  return [GROUPS[first], GROUPS[(first + 1 + (h >>> 8) % (n - 1)) % n]];
}
const saturation = bundle => Math.max(0.4, 1 - 0.15 * bundle);
export function revenue(shelves, far, wanted) {
  let total = 0;
  const loaded = [];
  for (const shelf of shelves) {
    const each = worth({ ...shelf, n: 1 });
    if (!each) continue;
    let known = loaded.find(one => alike(one, shelf));
    if (!known) loaded.push((known = { ...shelf, n: 0 }));
    let units = 0;
    for (let i = 0; i < shelf.n; i++) units += saturation(Math.floor((known.n + i) / 64));
    known.n += shelf.n;
    total += each * units * (1 + distanceBonus(far) + (wanted.includes(groupOf(shelf.id)) ? WANTED : 0));
  }
  return total;
}
/** Hin (0), auf dem Markt (1), zurück (2), gleich da (3). */
export function leg({ start, back }, now = gameTime()) {
  const travel = (back - start - MARKET) / 2, t = now - start;
  return now >= back ? 3 : t < travel ? 0 : t < travel + MARKET ? 1 : 2;
}

// ------------------------------------------------------------------------------------------------ Die Dörfer auf der Karte
const middle = at => ({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
export function villages(dimension, at) {
  return placesNear(dimension, at, FARTHEST, undefined, true).filter(place => KINDS.includes(place.kind) && place.distance(at) >= NEAREST);
}
/** Beim ersten Mal hört sich der Tisch in alle acht Richtungen um: Wo noch kein Dorf bekannt ist, wird eines vorgemerkt, das dort steht, wenn man hinkommt. */
export async function scout(dimension, at) {
  for (let i = 0; i < 8; i++) {
    const a = i * Math.PI / 4 + 0.3, r = i % 2 ? 1500 : 800, p = { x: Math.round(at.x + Math.cos(a) * r), y: 64, z: Math.round(at.z + Math.sin(a) * r) };
    if (villages(dimension, at).some(place => place.distance(p) < 600)) continue;
    for (let k = 0; k < KINDS.length; k++) if (await nearest(KINDS[(i + k) % KINDS.length], dimension, p, { within: 600, reach: 768 })) break;
  }
}

// ------------------------------------------------------------------------------------------------ Die Fahrt
export function cost(own, far) {
  return fee(far) + (own.escort ? escortFee(far) : 0);
}
const target = own => own.goal && placeById(own.goal);
/** Bricht auf; wahr, wenn sie unterwegs ist. */
export function dispatch(player, key) {
  const own = tables.data[key], { dimension, at } = placeOf(key), say = (what, ...args) => (actionbar(player, "§6", t(`message.kingdomsatwar.map_table.${what}`, ...args)), false);
  if (!own) return false;                                                 // (abgebaut, während sein Fenster offen stand)
  if (own.trip) return say("away");
  const to = target(own);
  if (!to) return say("no_target");
  const cargo = own.g.filter(({ id }) => lotOf(id));
  if (!cargo.length) return say("no_cargo");
  const far = to.distance(at), bill = cost(own, far);
  if (!pay(player, bill, "caravan")) return say("no_money", price(bill));
  const now = gameTime(), name = villageName(to);
  own.g = own.g.filter(one => !cargo.includes(one));
  own.trip = { to: name, x: Math.round(to.x), z: Math.round(to.z), start: now, back: now + duration(far), escort: !!own.escort, pay: Math.floor(revenue(cargo, far, demand(to))), robbed: Math.random() < risk(far, own.escort), load: cargo.map(({ id, n }) => [id, n]) };
  tables.now();
  setOff(dimension, middle(at), own.trip);
  sound(dimension, "VILLAGER_WORK_CARTOGRAPHER", at, { volume: 0.8 });
  tell(player, "§6", t("message.kingdomsatwar.map_table.departed", name, Math.max(1, Math.round((own.trip.back - now) / 1200))));
  emit("feat", { player, id: "kingdoms/caravan" });
  return true;
}
/** Sie ist zurück: Der Erlös liegt in der Kasse. */
export function arrive(key) {
  const own = tables.data[key], trip = own?.trip;
  if (!trip) return;
  const { dimension, at } = placeOf(key), payout = trip.robbed ? Math.floor(trip.pay / 2) : trip.pay;
  delete own.trip;
  delete own.by;
  own.till += payout;
  own.last = { pay: payout, robbed: trip.robbed, to: trip.to };
  own.trips++;
  own.total += payout;
  tables.now();
  if (dimension.isChunkLoaded(at)) {
    sound(dimension, "minecraft:block.chain.hit", at, { volume: 0.6, pitch: 1.6 });
    sound(dimension, "mob.llama.idle", at, { volume: 0.6, pitch: 1.1 });
    particle(dimension, trip.robbed ? "smoke" : "happy_villager", { x: at.x + 0.5, y: at.y + 1.1, z: at.z + 0.5 }, { count: 6, spread: { x: 0.3, y: 0.1, z: 0.3 } });
  }
  const player = everyone().find(p => p.id === own.o);
  if (trip.robbed) own.robbers = { x: trip.x, z: trip.z, loot: trip.pay - payout };
  if (player?.isValid) tell(player, trip.robbed ? "§c" : "§a", t(`message.kingdomsatwar.map_table.${trip.robbed ? "robbed" : "returned"}`, trip.to, price(payout)));
  poster(key, own, player);
  if (!player?.isValid) return;
  if (payout >= GOLD) emit("feat", { player, id: "kingdoms/caravan_gold" });
}
/** Die Bande, die sie überfiel, wird gesucht: Ihr Steckbrief liegt am Tisch (war niemand in der Nähe, dann, wenn man ihn das nächste Mal öffnet). */
function poster(key, own, player) {
  const { dimension, at } = placeOf(key), { robbers } = own;
  if (!robbers || !dimension.isChunkLoaded(at)) return;
  delete own.robbers;
  tables.touch();
  const paper = ask("robbed_caravan", { dimension, table: at, target: robbers, loot: robbers.loot });
  if (!paper) return;
  dimension.spawnItem(paper, { x: at.x + 0.5, y: at.y + 1.1, z: at.z + 0.5 });
  const gang = ask("trail", { player, poster: paper });
  if (!gang || !player?.isValid) return;
  const dx = gang.x - at.x, dz = gang.z - at.z;
  tell(player, "§6", t("message.kingdomsatwar.map_table.wanted", gang.name, t("bounty.kingdomsatwar.direction", rough(dx, dz), t(`bounty.kingdomsatwar.compass.${octant(dx, dz)}`))));
}
/** Ist ihre Zeit um, kommt sie sichtbar heim, wenn jemand da ist, der es sieht – sonst liegt der Erlös einfach in der Kasse. */
export function check(key, own, now = gameTime()) {
  if (!own.trip || now < own.trip.back) return;
  if (own.by) {
    if (now >= own.by || now < own.by - HOMECOMING) arrive(key);
    return;
  }
  const { dimension, at } = placeOf(key);
  const watched = dimension.isChunkLoaded(at) && everyone().some(p => p.isValid && p.dimension.id === dimension.id && p.getGameMode() !== "Spectator" && Math.hypot(p.location.x - at.x, p.location.y - at.y, p.location.z - at.z) < WATCH);
  if (watched && appear(dimension, middle(at), own.trip, () => arrive(key))) {
    own.by = now + HOMECOMING;
    tables.touch();
  } else arrive(key);
}
every(20, () => {
  for (const [key, own] of Object.entries(tables.data)) {
    check(key, own);
    const { dimension, at } = placeOf(key), found = dimension.isChunkLoaded(at) && dimension.getBlock(at);
    if (found && found.typeId === TABLE && piped(found, own, SHELVES)) tables.touch();
  }
}, "Karawanen");

// ------------------------------------------------------------------------------------------------ Aufstellen und Abbauen
function lost(key) {
  const own = tables.data[key], { dimension, at } = placeOf(key);
  delete tables.data[key];
  tables.touch();
  spill(own, dimension, { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 });
}
block(TABLE, {
  beforeOnPlayerPlace({ player, block: found, dimension }) {
    const at = found.location;
    if (player) soon(() => player.isValid && dimension.getBlock(at)?.typeId === TABLE && (tableAt(dimension, at, player), explore(keyOf(dimension, at))));
  },
  onPlayerInteract({ player, block: found }) {
    if (!player) return;
    const own = tableAt(found.dimension, found.location, player);
    if (own.o !== player.id && player.getGameMode() !== "Creative") return void actionbar(player, "§6", t("message.kingdomsatwar.map_table.foreign", own.on));
    openTable(player, keyOf(found.dimension, found.location)).catch(error => report("Kartentisch", error));
  },
  onBreak({ block: found, dimension }) {
    const key = keyOf(dimension, found.location);
    soon(() => tables.data[key] && dimension.getBlock(placeOf(key).at)?.typeId !== TABLE && lost(key));
  },
});
// Ist die Karawane unterwegs, hält der Tisch: Sie fände sonst nicht zurück
world.beforeEvents.playerBreakBlock.subscribe(guard("Kartentisch", event => {
  if (event.block.typeId !== TABLE || event.player.getGameMode() === "Creative" || !tables.data[keyOf(event.dimension, event.block.location)]?.trip) return;
  event.cancel = true;
  system.run(() => event.player.isValid && actionbar(event.player, "§6", t("message.kingdomsatwar.map_table.anchored")));
}), { blockTypes: [TABLE] });

// ------------------------------------------------------------------------------------------------ Fenster
const G = "gui.kingdomsatwar.map_table.";
const ARROWS = ["↑", "↗", "→", "↘", "↓", "↙", "←", "↖"], SPAN = Math.round(COLS * WIDE.across / 1000) * 1000;
const arrow = (from, to) => ARROWS[((Math.round(Math.atan2(to.x - from.x, from.z - to.z) * 4 / Math.PI) % 8) + 8) % 8];
const clockOf = ticks => `${Math.floor(ticks / 1200)}:${String(Math.floor(ticks / 20) % 60).padStart(2, "0")}`;
const percent = part => `${Math.round(part * 100)} %`;
/** Die Lager gesuchter Banden ringsum. */
const camps = at => ask("camps", { from: at, radius: FARTHEST }, []);
/** Bauart eines Dorfs -> sein Zeichen auf der Karte (in Java VillageStyle) */
const STYLES = { village_timber: 0, village_nordic: 1, village_clay: 2, village_stilt: 3 };
/** Die Karte als Zeilen aus Zeichen: das Land, in der Mitte das Fähnchen des Tischs, die Dörfer nach ihrer Bauart, das gewählte im goldenen Ring, Lager gesuchter Banden als Klingen. */
export function drawing(at, all, chosen, land, gangs = camps(at)) {
  const mark = (p, sign, must) => ({ x: p.x - at.x, z: p.z - at.z, sign, must }), goal = all.find(place => place.id === chosen);
  return mapRows(land, [mark(at, "flag", true), ...(goal ? [mark(goal, `chosen${STYLES[goal.kind] ?? 0}`, true)] : []), ...all.filter(place => place !== goal).map(place => mark(place, `village${STYLES[place.kind] ?? 0}`)),
    ...gangs.map(gang => mark(gang, "camp"))]);
}
const wants = place => join(...demand(place).flatMap((group, i) => [i ? ", " : "", t(`trade.kingdomsatwar.category.${group}`)]));
const trek = (at, place) => t(`${G}distance`, Math.round(place.distance(at)), Math.max(1, Math.round(duration(place.distance(at)) / 1200)));

/** Die Karte fürs Fenster. In den einfachen Fenstern wäre sie breiter als das Fenster und bräche um: Dort stehen Richtung und Entfernung bei jedem Dorf. */
const chartFor = (player, at, all, own) => (pictured(player) ? lines(...drawing(at, all, own.goal, own.land)) : undefined);
async function choose(player, own, at, dimension) {
  const all = villages(dimension, at).slice(0, 24);
  await list(player, {
    title: t(`${G}hint.1`), chart: all.length ? chartFor(player, at, all, own) : undefined, body: all.length ? pictured(player) && join("§8", t("kaw.town.table.scale", SPAN)) : lines(join("§c", t(`${G}no_villages.1`)), join("§7", t(`${G}no_villages.2`))),
    entries: [...all.map(place => ({
      text: join(place.id === own.goal ? "§2" : "", villageName(place), " §f", arrow(at, place), ` §8${Math.round(place.distance(at))}`), info: join("§8", t("kaw.town.table.wants", wants(place))), icon: `textures/items/${place.standing ? "map_filled" : "map_empty"}`,
      run: () => (own.goal = place.id, tables.touch()),
    })), { text: t("kaw.town.stall.close"), run: () => undefined }],
  });
}

/** Welche Tische sich gerade umhören, wer davor auf das erste Dorf wartet, und so nah muss er danach noch stehen, damit das Fenster aufgeht. */
const scouting = new Set(), patient = new Set(), REACH = 12;
/** Hört sich nebenher um: In neuem Land dauert das zwei Minuten (gemessen: tests/lang/siedlung_messung.js), so lange steht niemand davor. */
function listen(key, own) {
  if (own.scouted || scouting.has(key)) return;
  const { dimension, at } = placeOf(key);
  scouting.add(key);
  scout(dimension, at).then(() => {
    own.scouted = true;                                                   // (erst jetzt: Hält der Server dabei an, hört sich der Tisch beim nächsten Mal noch einmal um)
    tables.touch();
  }).catch(error => report("Kartentisch", error)).finally(() => scouting.delete(key));
}
/** Welche Tische gerade ihr Land vermessen. */
const charting = new Set();
/** Vermisst nebenher das Land ringsum (landmap.js), einmal je Tisch: gleich, wenn er aufgestellt wird, oder wenn ihn das erste Mal jemand öffnet. */
function explore(key) {
  const own = tables.data[key], { dimension, at } = placeOf(key);
  if (!own || mapped(own) || charting.has(key)) return;
  charting.add(key);
  paced(survey(dimension, at, own, WIDE, () => tables.touch(), () => tables.data[key] === own), "Landkarte").catch(error => report("Landkarte", error)).finally(() => charting.delete(key));
}
/** In groben Zügen soll die Karte stehen, bevor das Fenster aufgeht – aber länger als fünf Sekunden wartet darauf niemand. */
const LONGEST = 100;
/** Bis das erste Dorf auf der Karte steht und das Land in der Mitte – alles Weitere kommt dazu, während er schon liest. Wahr, wenn er dann noch davorsteht. */
async function drawn(player, key) {
  const { dimension, at } = placeOf(key), own = tables.data[key], since = system.currentTick;
  const done = () => (!scouting.has(key) || villages(dimension, at).length > 0) && (!charting.has(key) || sketched(own) || system.currentTick - since > LONGEST);
  if (done()) return true;
  if (patient.has(player.id)) return false;
  const { id } = player;
  patient.add(id);
  try {
    actionbar(player, "§7", t(`${G}drawing`));
    await urgently(own, (async () => {
      while (!done()) await wait(5);
    })());
  } finally {
    patient.delete(id);
  }
  return player.isValid && player.dimension.id === dimension.id && Math.hypot(player.location.x - at.x, player.location.y - at.y, player.location.z - at.z) < REACH;
}
export async function openTable(player, key) {
  const { dimension, at } = placeOf(key);
  sound(dimension, "BOOK_PAGE_TURN", at, { volume: 0.9, pitch: 0.9 });
  const first = tables.data[key];
  poster(key, first, player);
  listen(key, first);
  explore(key);
  if (!await drawn(player, key)) return;
  for (;;) {
    const own = tables.data[key];
    if (!own || !player.isValid) return;
    const now = gameTime(), { trip } = own, to = target(own), far = to?.distance(at), body = [], all = villages(dimension, at);
    if (trip) {
      const phase = ["outbound", "market", "homebound", "arriving"][own.by ? 3 : leg(trip, now)];
      body.push(join("§6", t(`${G}${phase}`), "§r ", t(`${G}${phase}.place`, trip.to)), phase === "arriving" ? join("§7", t(`${G}arriving.soon`)) : join("§7", t(`${G}left`, clockOf(trip.back - now)), " · ", t(`${G}${trip.escort ? "with" : "without"}_escort`)));
    } else if (to) {
      const wanted = demand(to), income = Math.floor(revenue(own.g, far, wanted));
      body.push(join("§6", villageName(to), "§r §7", toward(at, to), " · ", trek(at, to)), join("§7", t(`${G}wants.tip`, join("§a", wants(to), "§7"))), join("§2", t(`${G}wants.bonus`, Math.round(WANTED * 100))), join("§7", t(`${G}risk`, percent(risk(far, own.escort))), " · ", t(`${G}cost`), " ", price(cost(own, far))),
        own.g.length ? join("§7", t(`${G}estimate`), " ", price(income)) : join("§c", t(`${G}blocked.cargo`)));
    } else body.push(join("§7", t(`${G}blocked.target`)));
    for (const camp of camps(at).slice(0, 3)) body.push(join("§c", t(`${G}camp`, camp.name), " §f", arrow(at, camp), " §7", rough(camp.x - at.x, camp.z - at.z), " · ", t(`${G}camp.${camp.state}`), " · ", price(camp.reward)));
    if (own.last) body.push(join(own.last.robbed ? "§c" : "§7", t(`${G}${own.last.robbed ? "last.robbed" : "last"}`), " ", price(own.last.pay)));
    const again = await list(player, {
      title: nameOf(TABLE), chart: chartFor(player, at, all, own), body: lines(...body, ...(pictured(player) ? ["", join("§8", t("kaw.town.table.scale", SPAN))] : [])),
      entries: [
        !trip && { text: t(`${G}hint.1`), info: to ? join("§2", villageName(to)) : undefined, icon: "textures/items/map_filled", run: () => choose(player, own, at, dimension).then(() => true) },
        { text: t("kaw.town.table.load"), info: join("§8", t("kaw.town.stall.room", SHELVES - own.g.length)), icon: "textures/ui/color_plus", run: () => putOut(player, own.g, SHELVES, () => tables.data[key] === own).then(() => (tables.touch(), true)) },
        ...own.g.map(shelf => ({ text: wareName(shelf), info: join("§8", t("kaw.town.stall.back")), icon: picture([shelf.id]), run: () => (takeBack(player, own.g, shelf), tables.touch(), true) })),
        !trip && { text: join(own.escort ? "§2" : "", t(`${G}escort`), own.escort ? " ✔" : ""), info: join("§8", to ? t("kaw.town.table.escort", price(escortFee(far)), percent(risk(far, true))) : t("kaw.town.table.escort.none")), icon: "textures/items/iron_sword", run: () => (own.escort = !own.escort, tables.touch(), true) },
        !trip && to && { text: join("§l", t(`${G}dispatch`), "§r"), info: join("§8", t(`${G}cost`), " ", price(cost(own, far))), icon: "textures/items/lead", run: () => !dispatch(player, key) || true },
        own.till > 0 && { text: join(t(`${G}till`), ": ", price(own.till)), info: join("§8", t("kaw.town.stall.cash")), icon: "textures/kaw/item/gold_coin", run: () => (give(player, own.till, "caravan"), own.till = 0, tables.touch(), sound(dimension, "minecraft:block.chain.hit", player.location, { volume: 0.6, pitch: 1.6 }), true) },
        { text: t("kaw.town.stall.close"), run: () => false },
      ],
    });
    if (!again) return;
  }
}
/** Für Proben: Die Fahrt ist um. */
export function hurry(key) {
  const { trip } = tables.data[key], long = trip.back - trip.start;
  trip.back = gameTime();
  trip.start = trip.back - long;
}
