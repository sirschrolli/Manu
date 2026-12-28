// Karten, die zu einem Ort führen: Schatzkarten, die Seekarte, Sagenkarten, die Karten der Händler. Minecrafts eigenes Kartenblatt kann in Bedrock nichts zeigen, was noch
// niemand gesehen hat – hier merkt sich das Blatt sein Ziel. In der Hand zeigt es Pfeil und Entfernung und einen roten Punkt auf der Ortungsleiste, Antippen öffnet es: Dann
// ist das Land ringsum gezeichnet (town/landmap.js), mit einem roten X.
//
//   import { chart, mapTo } from "../finds/maps.js";
//   const map = await chart("dig_site", { dimension, from: trader.location, away: 48 })     // sucht das nächste, das passt; undefined, wenn es keins gibt
//   const map = mapTo("legend", place, { label: t("item.kingdomsatwar.legend_map", placeName("crypt")) })     // zu einem Ort, der schon feststeht
//
// Arten (Gegenstand, was gesucht wird): KINDS. Eine Karte ohne Ziel – aus einer Truhe, aus dem Kreativ-Inventar – sucht es sich selbst, sobald sie
// jemand in die Hand nimmt.
import { ItemStack, LocationWaypoint, WaypointTexture, world } from "@minecraft/server";
import { ask, emit, on } from "../core/bus.js";
import { hand } from "../core/coins.js";
import { everyone } from "../core/everyone.js";
import { sound } from "../core/fx.js";
import { drawn, list } from "../core/menu.js";
import { onUse } from "../core/press.js";
import { read } from "../core/store.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { every, guard, report, soon, wait } from "../core/time.js";
import { flat, yawTo } from "../core/vec.js";
import { legendsOf } from "../craft/campfire.js";
import { arrow, PIN } from "../story/icons.js";
import { placeName } from "../story/places.js";
import { NEAR, chartOf, mapRows, sketched, urgently } from "../town/landmap.js";
import { eagerly } from "../world/climate.js";
import { work } from "../world/pace.js";
import { SITES, WORLDS, placeById, placesNear, worldOf } from "../world/places.js";
import { estate, nearest } from "../world/plan.js";
import { seatsAround } from "../world/realms.js";

const MOD = "kingdomsatwar:", OVERWORLD = "minecraft:overworld", TARGET = "kaw:map";
const ELEMENTS = ["fire", "ice", "lightning", "nature", "earth", "water"];
/** So nah am Ziel ist man da. */
const HERE = 16;
const VILLAGES = ["village_timber", "village_clay", "village_nordic", "village_stilt"], TOWERS = ELEMENTS.map(e => `${e}_mage_tower`);
/** Davon handeln Gerüchte und Sagen, wenn niemand sagt, wovon: was es in jeder Gegend gibt (nach etwas Seltenem sucht er in einer neuen Welt eine halbe Minute). */
const TOLD = [...VILLAGES, ...TOWERS, "dungeon", "tide_shrine"];

/**
 * Art -> { item, sites: Bauwerke, fresh: jede Karte führt woandershin, away: so weit muss es vom Händler weg sein, label(place): genauer Name }.
 * `find(from)` sucht selbst (Reiche, Nester).
 */
export const KINDS = {
  dig_site: { item: "map_dig_site", sites: ["dig_site"], fresh: true, away: 48 },
  dungeon: { item: "map_dungeon", sites: ["dungeon"], fresh: true, away: 48, skip: place => (place.entry.w?.length ?? 0) > 0, label: place => dungeonName(place) },
  village: { item: "map_village", sites: VILLAGES, away: 150 },
  mage_tower: { item: "map_mage_tower", sites: TOWERS },
  nest: { item: "map_nest", find: from => nest(from) },
  realm: { item: "map_realm", find: from => castle(from) },
  seal_circle: { item: "map_seal_circle", sites: ["seal_circle"] },
  // (Gerüchte und Sagen bekommen ihr Ziel sonst von dem, der sie erzählt; aus dem Kreativ-Inventar haben sie keins)
  rumor: { item: "map_rumor", sites: TOLD, away: 48, label: place => placeName(place.kind) },
  expedition: { item: "map_expedition", sites: ["expedition"], away: 48 },
  legend: { item: "legend_map", sites: TOLD, away: 48, label: place => t("item.kingdomsatwar.legend_map", placeName(place.kind)) },
  pirate_treasure: { item: "pirate_treasure_map", sites: ["treasure_isle"], away: 150 },
  tide_shrine: { item: "tide_chart", sites: ["tide_shrine"], away: 80 },
  // Aus den Truhen der Köhlereien und Muschelfelder (craft/borrowed.js): jede führt woandershin, nur die Schatzkarte zum nächsten Schrein
  charcoal_camp: { item: "map_charcoal_camp", sites: ["charcoal_camp"], fresh: true, away: 48 },
  trial_arena: { item: "map_trial_arena", sites: ["trial_arena"], fresh: true, away: 48 },
  serpent_temple: { item: "map_serpent_temple", sites: ["serpent_temple"], fresh: true, away: 48 },
  robber_castle: { item: "map_robber_castle", sites: ["robber_castle"], fresh: true, away: 48 },
  aqueduct: { item: "map_aqueduct", sites: ["aqueduct"], fresh: true, away: 48 },
  silent_cathedral: { item: "map_silent_cathedral", sites: ["silent_cathedral"], fresh: true, away: 48 },
  caravanserai: { item: "map_caravanserai", sites: ["caravanserai"], fresh: true, away: 48 },
  clam_field: { item: "map_clam_field", sites: ["clam_field"], fresh: true, away: 48 },
  treasure: { item: "map_treasure", sites: ["tide_shrine"] },
};
const BY_ITEM = new Map(Object.entries(KINDS).map(([kind, { item }]) => [MOD + item, kind]));
export const isMap = id => BY_ITEM.has(id);

// ------------------------------------------------------------------------------------------------ Suchen
const THEMES = { clockwork: "clockwork", crypt: "crypt", forge: "forge", fungal: "fungal", ice: "ice", nest: "nest", sunken: "sunken", tomb: "tomb" };
/** Welches Tor es ist, steht erst fest, wenn es gebaut ist. */
function dungeonName(place) {
  if (!place.standing) return undefined;
  const theme = THEMES[/^dungeon_(\w+)$/.exec(place.info.sample ?? "")?.[1]];
  return theme && t(`item.kingdomsatwar.map.dungeon.${theme}`);
}

/** Das nächste Nest, dessen Drache noch lebt. */
async function nest(from) {
  const freed = read(world, "kaw:lairs_defeated", {}), dimension = world.getDimension(OVERWORLD);
  const found = [];
  for (const element of ELEMENTS) {
    if (freed[element]) continue;
    const place = await nearest(`${element}_dragon_lair`, dimension, from);
    if (place) found.push(place);
  }
  return found.sort((a, b) => a.distance(from) - b.distance(from))[0];
}

/** Die nächste Burg eines Reichs, die noch nicht erobert ist (was erobert ist, weiß der Krieg: `answer("conquered", ({ realm }) => …)`). Nicht jedes Reich auf der Landkarte hat
 *  eine: Wo sein Sitz im Meer läge oder an einem Steilhang, sagt der Weltsamen, bevor jemand hingeht. */
async function castle(from) {
  const dimension = world.getDimension(OVERWORLD), far = s => Math.hypot(s.x - from.x, s.z - from.z);
  for (const seat of seatsAround(from.x, from.z).filter(s => !ask("conquered", { realm: s.id }, false)).sort((a, b) => far(a) - far(b))) {
    const built = placesNear(dimension, seat, seat.great ? 2400 : 300, "realm_castle", true).find(p => p.entry.r === seat.id), at = built ?? (seat.great ? seat : await work(estate(dimension, seat), "Burgsuche"));
    if (at) return { x: at.x, y: built?.y, z: at.z, dimension: OVERWORLD, id: built?.id, label: seat.info.name && t("item.kingdomsatwar.map.realm_castle", seat.info.name) };
  }
  return undefined;
}

/** Das nächste Bauwerk einer dieser Arten: ein bekanntes, das passt, sonst wird eins vorgemerkt, das dort entsteht, sobald jemand hinkommt. */
export async function search(sites, dimension, from, { fresh = false, away = 0, skip = () => false } = {}) {
  const fits = place => place.distance(from) > away && !(fresh && place.data.mapped) && !skip(place);
  const known = sites.flatMap(site => placesNear(dimension, from, 6000, site, true).filter(fits).slice(0, 1)).sort((a, b) => a.distance(from) - b.distance(from))[0];
  if (known && known.distance(from) < 1500) return known;
  // die Arten in zufälliger Folge, erst in der Nähe, dann weit
  const order = sites.filter(site => SITES[site]).map(site => [Math.random(), site]).sort((a, b) => a[0] - b[0]).map(([, site]) => site);
  for (const reach of [1536, 3200]) {
    if (known && known.distance(from) < reach) return known;
    for (const site of order) {
      const place = await nearest(site, dimension, from, { within: 0, reach });
      if (place && fits(place)) return place;
    }
  }
  return known;
}

/**
 * Zeichnet eine Karte zum nächsten Ort dieser Art. `from`: von wo aus; `away`, `skip(place)` wie in KINDS. Gibt den Stapel zurück oder undefined,
 * wenn es keinen gibt.
 */
export async function chart(kind, { dimension = world.getDimension(OVERWORLD), from, ...more }) {
  const own = { ...KINDS[kind], ...more };
  if (!own.item) return void report("Karten", `keine Karte „${kind}“`);
  const place = await eagerly(own.find ? own.find(from) : own.sites && search(own.sites, dimension, from, own));
  if (!place) return undefined;
  if (own.fresh && place.save) {
    place.data.mapped = true;
    place.save();
  }
  return mapTo(kind, place, { label: place.label ?? own.label?.(place) });
}

/** Eine Karte zu diesem Ort: { x, y, z, dimension (Kennung oder Dimension), id }. `label`: ein Name, der genauer ist als der des Gegenstands. */
export function mapTo(kind, place, { label } = {}) {
  const stack = new ItemStack(MOD + KINDS[kind].item);
  bind(stack, kind, place, label);
  return stack;
}

function bind(target, kind, place, label) {
  const dimension = typeof place.dimension === "string" ? place.dimension : place.dimension?.id ?? OVERWORLD;
  target.setDynamicProperty(TARGET, JSON.stringify({ x: Math.round(place.x), y: place.y === undefined ? undefined : Math.round(place.y), z: Math.round(place.z), d: dimension, id: place.id, k: place.kind, label }));
  if (label) target.setLore([{ rawtext: [{ text: "§r§6" }, label] }]);
  return kind;
}

/** Gerüchte und Sagen handeln von allem Möglichen. Wovon, steht auf der Karte (`k`), bis 1.0.6 höchstens in ihrem Namen */
const TALES = new Set(["rumor", "legend"]);
const siteOf = ({ k, label }) => [k, /place\.kingdomsatwar\.(\w+)/.exec(JSON.stringify(label ?? ""))?.[1]].find(id => SITES[id]);
/** Wohin eine Karte führt: { x, y, z, d, id, k, label, place } – steht das Bauwerk schon, ist es der genaue Ort. `lost`: Den Ort gibt es nicht mehr. */
export function goal(stack) {
  const text = stack.getDynamicProperty(TARGET);
  if (typeof text !== "string") return undefined;
  const found = JSON.parse(text), kind = BY_ITEM.get(stack.typeId), place = found.id && placeById(found.id), sites = found.k ? [found.k] : TALES.has(kind) ? undefined : KINDS[kind]?.sites;
  // (ein Fach im Verzeichnis kann nacheinander zweierlei tragen: Dann zählt, wovon die Karte erzählt)
  if (place && (!sites || sites.includes(place.kind))) return { ...found, x: place.x, y: place.standing ? place.y : found.y, z: place.z, place };
  return found.id ? { ...found, lost: true } : found;
}

// ------------------------------------------------------------------------------------------------ Nie ins Leere
// Bis 1.0.6 konnte ein Ort verloren gehen, zu dem jemand schon eine Karte hatte (der Weltgenerator setzte dort nach dem Update etwas anderes). Solche Karten bekommen den nächsten
// gleichartigen Ort, vom alten aus gesehen: sobald jemand die Welt betritt, und was in einer Truhe lag, sobald er es in die Hand nimmt.
/** Eine neue Karte für diese, deren Ort es nicht mehr gibt. Findet sich keiner, ist sie wieder leer und sucht sich ihr Ziel dort, wo sie jemand aufschlägt. */
async function redrawn(stack) {
  const was = goal(stack), { x, y = 64, z, d } = was, kind = BY_ITEM.get(stack.typeId), own = KINDS[kind], from = { x, y, z }, site = siteOf(was), sites = site ? [site] : own.sites;
  const place = await eagerly(own.find ? own.find(from) : search(sites, world.getDimension(d), from));
  if (place) bind(stack, kind, place, place.label ?? own.label?.(place));
  else {
    stack.setDynamicProperty(TARGET, undefined);
    stack.setLore([]);
  }
  return stack;
}
const drawing = new Set();
/** `read()`, `write(stack)`: der Platz, an dem die Karte steckt */
async function redraw(player, read, write) {
  const stack = read(), was = stack && isMap(stack.typeId) && goal(stack)?.lost && stack.getDynamicProperty(TARGET);
  if (!was || drawing.has(player.id + was)) return;
  drawing.add(player.id + was);
  try {
    const fresh = await redrawn(stack), now = player.isValid && read();
    if (now && now.typeId === fresh.typeId && now.getDynamicProperty(TARGET) === was) write(fresh);
  } finally {
    drawing.delete(player.id + was);
  }
}
async function redrawAll(player) {
  const bag = player.getComponent("minecraft:inventory")?.container, gear = player.getComponent("minecraft:equippable");
  for (let i = 0; bag?.isValid && i < bag.size; i++) await redraw(player, () => (bag.isValid ? bag.getItem(i) : undefined), stack => bag.setItem(i, stack));
  await redraw(player, () => gear?.getEquipment("Offhand"), stack => gear.setEquipment("Offhand", stack));
}
world.afterEvents.playerSpawn.subscribe(guard("Karten ohne Ort", ({ player, initialSpawn }) => {
  if (initialSpawn) redrawAll(player).catch(error => report("Karten ohne Ort", error));
}));

// Wer am Lagerfeuer eine Sage hört, bekommt den Ort auf eine Sagenkarte gezeichnet (craft/campfire.js)
on("saga_heard", ({ player, site }) => {
  const legend = site && legendsOf(player).find(l => l.site === site);
  if (legend) hand(player, mapTo("legend", { x: legend.x, z: legend.z, dimension: OVERWORLD }, { label: t("item.kingdomsatwar.legend_map", t(`place.kingdomsatwar.${site}`)) }));
});

// ------------------------------------------------------------------------------------------------ In der Hand
const SLOTS = ["Mainhand", "Offhand"];
/** Der Platz, in dem jemand gerade eine Karte hält. */
function held(player) {
  const gear = player.getComponent("minecraft:equippable");
  for (const slot of SLOTS) {
    const stack = gear?.getEquipment(slot);
    if (stack && isMap(stack.typeId)) return { slot, stack, kind: BY_ITEM.get(stack.typeId) };
  }
  return undefined;
}

/** Wer gerade eine Karte ohne Ziel studiert. */
const reading = new Set();
async function decipher(player, { slot, stack, kind }) {
  if (reading.has(player.id)) return;
  reading.add(player.id);
  try {
    const own = KINDS[kind], here = player.dimension;
    const place = await chart(kind, { dimension: here.id === OVERWORLD || own.find ? undefined : here, from: player.location });
    const now = player.isValid && player.getComponent("minecraft:equippable").getEquipmentSlot(slot);
    if (!now || !now.hasItem() || now.typeId !== stack.typeId || now.getDynamicProperty(TARGET)) return;
    if (!place) {
      now.setDynamicProperty("kaw:map_blurred", world.getAbsoluteTime() + 1200);
      return void actionbar(player, "§7", t("kaw.map.blurred"));
    }
    now.setItem(place);
  } finally {
    reading.delete(player.id);
  }
}

const name = (stack, found) => found.label ?? (found.place && KINDS[BY_ITEM.get(stack.typeId)].label?.(found.place)) ?? t(`item.${stack.typeId}`);
const roundish = blocks => (blocks < 200 ? Math.max(10, Math.round(blocks / 10) * 10) : Math.round(blocks / 50) * 50);
function pointer(player, stack, found) {
  if (found.d !== player.dimension.id) return ["§7", t("kaw.map.elsewhere")];
  const far = flat(player.location, found);
  if (far < HERE) return [PIN, " §6", name(stack, found), " §7– ", t("kaw.map.here")];
  const turn = (yawTo(player.location, { x: found.x + 0.5, z: found.z + 0.5 }) - player.getRotation().y) / 45;
  return [arrow(turn), " §6", name(stack, found), " §7– ", t("kaw.map.blocks", roundish(far))];
}

/** Der rote Punkt auf der Ortungsleiste, solange man die Karte hält: Spieler -> { key, waypoint } */
const marks = new Map();
function mark(player, found) {
  const key = found ? `${found.x},${found.z},${found.d}` : "", old = marks.get(player.id);
  if ((old?.key ?? "") === key) return;
  if (old?.waypoint.isValid && player.locatorBar.hasWaypoint(old.waypoint)) player.locatorBar.removeWaypoint(old.waypoint);
  marks.delete(player.id);
  if (!found || found.d !== player.dimension.id || player.locatorBar.count >= player.locatorBar.maxCount) return;
  const waypoint = new LocationWaypoint({ dimension: player.dimension, x: found.x + 0.5, y: found.y ?? player.location.y, z: found.z + 0.5 }, { textureBoundsList: [{ texture: WaypointTexture.Square, lowerBound: 0 }] }, { red: 0.82, green: 0.16, blue: 0.12 });
  player.locatorBar.addWaypoint(waypoint);
  marks.set(player.id, { key, waypoint });
}
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  marks.delete(playerId);
  reading.delete(playerId);
});

every(10, () => {
  for (const player of everyone()) {
    const own = held(player);
    if (!own) {
      if (marks.has(player.id)) mark(player);
      continue;
    }
    const found = goal(own.stack);
    if (!found) {
      if ((own.stack.getDynamicProperty("kaw:map_blurred") ?? 0) < world.getAbsoluteTime()) decipher(player, own).catch(error => report("Karte", error));
      if (reading.has(player.id)) actionbar(player, "§7", t("kaw.map.reading"));
      continue;
    }
    if (found.lost) {
      const gear = player.getComponent("minecraft:equippable");
      redraw(player, () => gear.getEquipment(own.slot), stack => gear.setEquipment(own.slot, stack)).catch(error => report("Karten ohne Ort", error));
      actionbar(player, "§7", t("kaw.map.reading"));
      continue;
    }
    mark(player, found);
    landAround(found);                                                    // (das Land ringsum wird schon vermessen, während er sie nur in der Hand hält)
    actionbar(player, ...pointer(player, own.stack, found));
  }
}, "Karten");

// ------------------------------------------------------------------------------------------------ Aufgeschlagen
const WINDS = ["n", "ne", "e", "se", "s", "sw", "w", "nw"];
/** „Im Nordosten, etwa 850 Blöcke von hier“ */
function where(player, found) {
  if (found.d !== player.dimension.id) return t("kaw.map.world", worldName(found.d));
  const far = flat(player.location, found);
  if (far < HERE) return t("kaw.map.here.long");
  const wind = WINDS[Math.round(((yawTo(player.location, found) + 180 + 360) % 360) / 45) % 8];
  return t("kaw.map.where", t(`direction.kingdomsatwar.${wind}`), roundish(far));
}
const worldName = id => t(`kaw.story.world.${id.split(":")[1]}`);

/** Die Mitte des Blatts, auf ein grobes Raster gelegt: Rückt das Ziel ein Stück (sobald das Bauwerk steht, ist es genau), muss niemand das Land neu vermessen. */
const GRID = 128, middleOf = ({ x, z }) => ({ x: Math.round(x / GRID) * GRID, z: Math.round(z / GRID) * GRID });
/** Das Land um das Ziel (town/landmap.js), so weit es schon gemessen ist; nur von der Oberwelt gibt es Landkarten. */
const landAround = found => (found.d === OVERWORLD ? chartOf(world.getDimension(OVERWORLD), middleOf(found)) : undefined);
/** In groben Zügen soll das Land zu sehen sein, bevor das Blatt aufgeht; länger als vier Sekunden (je Schritt vier Ticks) studiert es niemand. */
const STEPS = 20;
/** Wie in Java: das Land ringsum, darauf das rote X – und er selbst, wo er steht (weiter weg am Rand, in seiner Richtung). */
async function sketch(player, found) {
  // (wer die einfachen Fenster hat, bekommt wie bisher nur die Worte: Dort ist die Karte breiter als das Fenster und bräche um)
  const own = drawn(player) && landAround(found);
  if (!own) return undefined;
  if (!sketched(own)) {
    actionbar(player, "§7", t("kaw.map.reading"));
    await urgently(own, (async () => {
      for (let i = 0; i < STEPS && !sketched(own); i++) await wait(4);
    })());
  }
  if (!player.isValid) return undefined;
  const at = middleOf(found), on = (p, sign) => ({ x: p.x - at.x, z: p.z - at.z, sign, must: true });
  // (er selbst ist ein Zeiger, der dorthin zeigt, wohin er schaut: here0 nach Norden, dann im Uhrzeigersinn)
  const way = Math.round((player.getRotation().y + 180) / 45) & 7;
  return lines(...mapRows(own.land, [on(found, "cross"), ...(player.dimension.id === found.d ? [on(player.location, `here${way}`)] : [])], NEAR));
}
const opening = new Set();
export async function open(player, stack = held(player)?.stack) {
  const found = stack && goal(stack);
  if (!found || found.lost) return void actionbar(player, "§7", t("kaw.map.reading"));
  if (opening.has(player.id)) return undefined;
  sound(player.dimension, "minecraft:item.book.page_turn", player.location, { volume: 0.8 });
  const kind = BY_ITEM.get(stack.typeId), id = stack.typeId.slice(MOD.length), { id: who } = player;
  emit("map_read", { player, kind, place: found.id });
  opening.add(who);
  let chart;
  try {
    chart = await sketch(player, found);
  } finally {
    opening.delete(who);
  }
  if (!player.isValid) return undefined;
  const about = join("§7", t(`kaw.map.about.${kind}`)), there = join("§6", where(player, found)), hint = join("§8", t("kaw.map.hint")), picture = `textures/kaw/ui/${id}`;
  const close = { text: t("kaw.map.close"), icon: picture, run: () => undefined };
  return list(player, chart ? { title: name(stack, found), chart, body: there, entries: [{ text: about }, { text: hint }, close] } : { title: name(stack, found), body: lines(about, "", there, "", hint), picture, entries: [close] });
}
onUse(guard("Karte", ({ source, itemStack }) => {
  if (source.typeId === "minecraft:player" && isMap(itemStack.typeId)) soon(() => open(source, itemStack)?.catch(error => report("Karte", error)));
}));

export { WORLDS, worldOf };
