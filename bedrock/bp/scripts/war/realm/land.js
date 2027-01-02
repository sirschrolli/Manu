// Land und Grenzen: Wer eine Siedlung regiert, steckt mit Grenzsteinen ihr Land ab – auch auf Kosten eines Reichs, aber dann herrscht Krieg. An den Grenzen der
// Reiche stehen Steine mit beiden Namen; wer einen bricht, begeht Grenzfrevel. Wer ein Land betritt, erfährt, wem es gehört.
import { system, world } from "@minecraft/server";
import { ask, emit, on } from "../../core/bus.js";
import { block } from "../../core/components.js";
import { everyone } from "../../core/everyone.js";
import { particle, sound } from "../../core/fx.js";
import { book, playerBook } from "../../core/store.js";
import { actionbar, join, t, tell, title } from "../../core/text.js";
import { every, guard, later } from "../../core/time.js";
import { groundAt } from "../../world/ground.js";
import { placesNear } from "../../world/places.js";
import { townContains, townOf, townTier, allTowns } from "../links.js";
import { castleOf, announceWar } from "./warriors.js";
import { brief, castlePlace } from "./castle.js";
import { declareWar } from "./diplomacy.js";
import { MAX_STONES, MIN_STONES, MORGEN, area, hullOf, inHull, reachOf } from "./hull.js";
import { colored, fullName, realmAt, realmOf, ruler, shortName } from "./realms.js";
import { atWar, conqueror, isConquered, isLordless } from "./state.js";
import { standingBetween } from "./lords.js";
import { STONE_ARMS } from "../../data/war.js";

const STONE = "kingdomsatwar:border_stone", OVER = "minecraft:overworld";
/** lands: { Siedlung: [[x, y, z] …] }; marks: { "x,y,z": [Reich vorn, Reich hinten] }; done: Rasterstücke, die schon Steine haben */
const store = book("kaw:lands", () => ({ lands: {}, marks: {}, done: {} }));
const key = p => `${Math.floor(p.x)},${Math.floor(p.y)},${Math.floor(p.z)}`;
export const stonesOf = town => store.data.lands[town.id] ?? [];
const hulls = new Map();
export function hullFor(town) {
  const stones = stonesOf(town), known = hulls.get(town.id);
  if (known?.stones === stones) return known.hull;
  const hull = hullOf(stones);
  hulls.set(town.id, { stones, hull });
  return hull;
}
export const landContains = (town, dimension, p) => {
  if (townContains(town, dimension, p)) return true;
  const hull = dimension === town.dim && hullFor(town);
  return !!hull && inHull(hull, p.x, p.z);
};
/** Die Siedlung, in deren Land dieser Ort liegt. */
export const landAt = (dimension, p) => allTowns().find(town => town.up && landContains(town, dimension, p));
export const morgen = town => {
  const hull = hullFor(town);
  return hull ? Math.max(1, Math.round(area(hull) / MORGEN)) : 0;
};
/** Wie viele Dörfer in ihrem Land liegen. */
export function countFiefs(town) {
  if (town.dim !== OVER || stonesOf(town).length < MIN_STONES) return 0;
  const [x, , z] = town.banner;
  return placesNear(world.getDimension(OVER), { x, y: 64, z }, reachOf(townTier(town)) + 48).filter(place => place.kind.startsWith("village_") && place.kind !== "village_vampire" && landContains(town, OVER, place)).length;
}

// ------------------------------------------------------------------------------------------------ Grenzsteine setzen
const warnings = new Map();
/** Warum hier kein Stein stehen darf – oder nichts. */
function refusal(player, dimension, at, town) {
  if (!town) return ["§c", t("border.kingdomsatwar.no_town")];
  if (!town.up || dimension.id !== town.dim) return ["§c", t("border.kingdomsatwar.other_world", town.name)];
  const reach = reachOf(townTier(town));
  if (Math.hypot(at.x - town.banner[0], at.z - town.banner[2]) > reach) return ["§c", t("border.kingdomsatwar.too_far", reach, town.name)];
  if (stonesOf(town).length >= MAX_STONES) return ["§c", t("border.kingdomsatwar.too_many", MAX_STONES)];
  const other = landAt(dimension.id, at);
  if (other && other.id !== town.id) return ["§c", t("border.kingdomsatwar.foreign_town", other.name, other.ownerName ?? "?")];
  if (dimension.id !== OVER) return undefined;
  const realm = realmAt(at.x, at.z), by = realm && conqueror(realm.id);
  if (!realm || by && townOf(by)?.id === town.id) return undefined;
  const place = castlePlace(realm), castle = place && castleOf(place.id);
  if (castle && Math.hypot(at.x - castle.x, at.z - castle.z) < castle.half + 32) return ["§c", t("border.kingdomsatwar.castle", fullName(realm))];
  if (by) return ["§c", t("border.kingdomsatwar.conquered_by_other", fullName(realm))];
  if (atWar(realm.id, player.id)) return undefined;
  const warned = warnings.get(player.id);
  if (warned?.realm === realm.id && Date.now() - warned.time < 60000) {
    warnings.delete(player.id);
    announceWar(player, realm, declareWar(realm, player.id));
    declareWar(realm, town.owner);
    tell(player, "§c", t("border.kingdomsatwar.seized", fullName(realm)));
    sound(dimension, "event.raid.horn", at, { volume: 1.4 });
    return undefined;
  }
  warnings.set(player.id, { realm: realm.id, time: Date.now() });
  return ["§6", t("border.kingdomsatwar.seize_warning", fullName(realm))];
}
const OUTWARD = { north: [0, 1], south: [0, -1], east: [-1, 0], west: [1, 0] };
/** Malt beide Wappen auf den Stein: vorn das Land, in das er blickt, hinten das andere (Kennung eines Reichs, „army“ für das Land eines Spielers oder nichts). */
function paint(stone, facing, front, back) {
  const number = who => (who ? STONE_ARMS.indexOf(who === "army" ? who : realmOf(who)?.design) + 1 : 0), a = number(front), b = number(back);
  stone.setPermutation(stone.permutation.withState("minecraft:cardinal_direction", facing).withState("kaw:front", a % 16).withState("kaw:front_more", a >> 4).withState("kaw:back", b % 16).withState("kaw:back_more", b >> 4));
}
/** Ein eigener Stein blickt ins eigene Land; außen steht das Wappen des Nachbarn. */
function turnHome(stone, town) {
  const { dimension, location: { x, z } } = stone, dx = town.banner[0] - x, dz = town.banner[2] - z, facing = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "east" : "west") : dz > 0 ? "south" : "north";
  const [ox, oz] = OUTWARD[facing], out = { x: x + ox * 8, y: stone.location.y, z: z + oz * 8 }, realm = dimension.id === OVER ? realmAt(out.x, out.z) : undefined, next = landAt(dimension.id, out);
  paint(stone, facing, "army", next && next.id !== town.id || realm && conqueror(realm.id) ? "army" : realm?.id);
}
function placed(player, stone) {
  const { dimension, location: at } = stone, town = townOf(player.id), no = refusal(player, dimension, at, town);
  if (no) {
    stone.setType("minecraft:air");
    if (player.getGameMode() !== "Creative") later(1, () => player.isValid && player.runCommand(`give @s ${STONE} 1`), "Grenzstein zurück");
    return void tell(player, ...no);
  }
  turnHome(stone, town);
  const had = stonesOf(town).length >= MIN_STONES, stones = [...stonesOf(town), [at.x, at.y, at.z]];
  store.data.lands[town.id] = stones;
  store.touch();
  if (stones.length < MIN_STONES) return void tell(player, "§e", t("border.kingdomsatwar.placed_more", stones.length, MIN_STONES - stones.length));
  if (!had) {
    title(player, join("§6", t("border.kingdomsatwar.land_title")), t("border.kingdomsatwar.land_subtitle", town.name, morgen(town)), { stay: 60 });
    sound(dimension, "ui.toast.challenge_complete", at, { volume: 0.9, pitch: 1.1 });
  }
  tell(player, "§a", t("border.kingdomsatwar.placed", stones.length, MAX_STONES, morgen(town)));
  emit("feat", { player, id: "kingdoms/own_land" });
  town.rule && (town.rule.fiefs = countFiefs(town));
  return undefined;
}
function removed(dimension, at, player) {
  const id = key(at), mark = store.data.marks[id];
  if (mark && dimension.id === OVER) {
    delete store.data.marks[id];
    store.touch();
    if (player && player.getGameMode() !== "Creative") desecrate(player, mark, at);
    return;
  }
  for (const [townId, stones] of Object.entries(store.data.lands)) {
    const left = stones.filter(([x, y, z]) => x !== at.x || y !== at.y || z !== at.z);
    if (left.length === stones.length) continue;
    const town = allTowns().find(one => one.id === townId);
    if (town && town.dim !== dimension.id) continue;
    if (left.length) store.data.lands[townId] = left;
    else delete store.data.lands[townId];
    store.touch();
    const owner = town && everyone().find(p => p.id === town.owner);
    if (owner) tell(owner, "§6", t(`border.kingdomsatwar.${left.length >= MIN_STONES ? "lost" : "lost_land"}`, town.name, left.length));
    return;
  }
}
const offended = (player, mark) => [...new Set(mark)].map(realmOf).filter(realm => realm && conqueror(realm.id) !== player.id);
/** Grenzfrevel: Beide Reiche nehmen es übel. */
function desecrate(player, mark, at) {
  for (const realm of offended(player, mark)) {
    if (atWar(realm.id, player.id)) continue;
    announceWar(player, realm, declareWar(realm, player.id));
    tell(player, "§c", t("border.kingdomsatwar.desecrated", fullName(realm)));
  }
  sound(player.dimension, "event.raid.horn", at, { volume: 1.2, pitch: 1.3 });
}
const BEHIND = { north: "south", south: "north", east: "west", west: "east" };
const realmName = realm => (realm ? colored(realm, undefined, "§7") : t("border.kingdomsatwar.unknown")), landName = town => join("§6", t("border.kingdomsatwar.town", town.name, town.ownerName ?? "?"), "§7");
/** Was auf dem Stein steht: „Grenzstein – Norden: Grafschaft Eschenau · Süden: Herzogtum Hohenrode“. */
function describe(player, stone) {
  const { dimension, location: at } = stone, mark = store.data.marks[key(at)], land = !mark && landAt(dimension.id, at), facing = stone.permutation.getState("minecraft:cardinal_direction") ?? "north";
  const show = (front, back) => tell(player, "§7", t("border.kingdomsatwar.describe", ...[[facing, front], [BEHIND[facing], back]].map(([way, who]) => t("border.kingdomsatwar.side", t(`direction.kingdomsatwar.${way}`), who))));
  if (mark) {
    if (!stone.permutation.getState("kaw:front")) paint(stone, facing, ...mark);                 // (aus einer Welt vor den gemalten Wappen)
    show(...mark.map(id => realmName(realmOf(id))));
    emit("feat", { player, id: "kingdoms/border_stone" });
  } else if (land) {
    const [ox, oz] = OUTWARD[facing], out = { x: at.x + ox * 8, y: at.y, z: at.z + oz * 8 }, next = landAt(dimension.id, out);
    show(landName(land), next && next.id !== land.id ? landName(next) : realmName(dimension.id === OVER ? realmAt(out.x, out.z) : undefined));
  } else actionbar(player, "§7", t("border.kingdomsatwar.blank"));
  sound(dimension, "hit.stone", at, { volume: 0.6, pitch: 0.8 });
}
world.afterEvents.playerPlaceBlock.subscribe(guard("Grenzstein", ({ player, block: b }) => {
  if (b?.isValid && b.typeId === STONE) later(1, () => player.isValid && b.isValid && b.typeId === STONE && placed(player, b), "Grenzstein");
}));
world.afterEvents.playerBreakBlock.subscribe(guard("Grenzstein", ({ player, block: b, brokenBlockPermutation: p }) => void (p.type.id === STONE && removed(b.dimension, b.location, player))));
world.afterEvents.blockExplode.subscribe(guard("Grenzstein", ({ block: b, explodedBlockPermutation: p }) => void (p.type.id === STONE && removed(b.dimension, b.location))));
const warned = new Map();
world.afterEvents.entityHitBlock.subscribe(guard("Grenzstein", ({ damagingEntity: player, hitBlock: b }) => {
  if (player?.typeId !== "minecraft:player" || !b?.isValid || b.typeId !== STONE || player.getGameMode() === "Creative") return;
  const mark = store.data.marks[key(b.location)], realms = mark ? offended(player, mark).filter(realm => !atWar(realm.id, player.id)) : [];
  if (!realms.length || Date.now() - (warned.get(player.id) ?? 0) < 5000) return;
  warned.set(player.id, Date.now());
  actionbar(player, "§c", t("border.kingdomsatwar.warning", realms.length > 1 ? t("border.kingdomsatwar.and", shortName(realms[0]), shortName(realms[1])) : shortName(realms[0])));
}));
block("kingdomsatwar:border_stone", { onPlayerInteract: ({ player, block: b }) => void (player && describe(player, b)) });
on("town_disbanded", ({ town }) => {
  delete store.data.lands[town];
  store.touch();
});

// ------------------------------------------------------------------------------------------------ Steine an den Grenzen der Reiche
const GRID = 64, NEAR = 80, STEP = 16;
/** Wohin die Vorderseite blickt: zu `before`, möglichst quer zur Grenze. Dazu wird die Grenze auf einer Linie acht Blöcke daneben noch einmal gesucht. */
function facingOf(at, vertical, fixed, s, before) {
  const own = k => (vertical ? at(fixed + 8, k) : at(k, fixed + 8));
  let last = own(s - 16), slope = 0;
  for (let k = s - 14; k <= s + 16; k += 2) {
    const here = own(k);
    if (last === before && here !== before) {
      slope = k - 1 - s;
      break;
    }
    last = here;
  }
  if (Math.abs(slope) <= 8) return vertical ? "north" : "west";
  return vertical ? (slope > 0 ? "east" : "west") : slope > 0 ? "south" : "north";
}
/** Wo eine Linie des Rasters die Grenze zweier Reiche kreuzt: [{ x, z, a, b, facing }] – `at(x, z)` sagt, wem ein Ort gehört. */
export function crossings(at, vertical, line, segment) {
  const fixed = line * GRID, start = segment * GRID, own = s => (vertical ? at(fixed, s) : at(s, fixed)), out = [];
  let before = own(start);
  for (let s = start + STEP; s <= start + GRID; s += STEP) {
    const next = own(s);
    if (next !== before && next && before) {
      let lo = s - STEP, hi = s;
      while (hi - lo > 1) {
        const mid = (lo + hi) >> 1;
        if (own(mid) === before) lo = mid;
        else hi = mid;
      }
      out.push({ x: vertical ? fixed : lo, z: vertical ? lo : fixed, a: before, b: own(hi), facing: facingOf(at, vertical, fixed, lo, before) });
    }
    before = next;
  }
  return out;
}
const NATURAL = /grass_block|^minecraft:dirt$|coarse_dirt|dirt_with_roots|podzol|mycelium|moss_block|^minecraft:mud$|muddy_mangrove_roots|^minecraft:sand$|red_sand$|gravel|clay$|^minecraft:(stone|deepslate|tuff|andesite|diorite|granite|calcite|packed_ice)$|snow$|terracotta/;
/** Was wild wächst (RealmBorders.wild; ein Blumentopf nicht) – und was davon zwei Blöcke hoch ist: Dem weicht der Stein aus. */
const WILD = /short_grass|tall_grass|dry_grass|fern|dandelion|poppy|bush|snow_layer|flower(?!_pot)|bluet|allium|orchid|tulip|daisy|lily_of|eyeblossom|lilac|peony|rose$|leaf_litter|petals|sapling|propagule|azalea$|mushroom$|vine|lichen/;
const TALL = /tall_grass|large_fern|sunflower|lilac|peony|rose_bush/, GROWN = /leaves|_log$|_wood$/, open = block => block.isAir || WILD.test(block.typeId);
/** Ringsum nichts Gebautes und kein Wasser, wie in Java – also auch kein zweiter Grenzstein gleich daneben. */
function untouched(spot) {
  for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) for (let dy = -1; dy <= 1; dy++) {
    const near = spot.offset({ x: dx, y: dy, z: dz });
    if (near && !open(near) && !NATURAL.test(near.typeId) && !GROWN.test(near.typeId)) return false;
  }
  return true;
}
const standsIn = (player, dimension, { x, y, z }, p = player.location) => player.dimension.id === dimension.id && Math.abs(p.x - x - 0.5) < 0.85 && Math.abs(p.z - z - 0.5) < 0.85 && p.y < y + 1 && p.y > y - 1.9;
/** Der Platz für den Stein einer Marke: der Block, nichts (das Gelände erlaubt keinen) oder "later" (nicht geladen – ein Block am Rand hat manchmal Nachbarn, die es nicht sind –, oder es steht gerade ein Spieler dort: Der Stein schöbe ihn beiseite). */
export function placeFor(dimension, { x, z }) {
  try {
    for (const [dx, dz] of [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1], [1, 1], [-1, -1], [1, -1], [-1, 1]]) {
      const top = dimension.getTopmostBlock({ x: x + dx, z: z + dz });
      if (!top) return "later";
      let ground = top;                                                   // unter Kräutern und Baumkronen
      for (let i = 0; i < 28 && ground && (open(ground) || /leaves/.test(ground.typeId)); i++) ground = ground.below();
      const spot = ground?.above();
      if (!ground || !spot || !NATURAL.test(ground.typeId) || !open(spot) || TALL.test(spot.typeId) || !untouched(spot) || landAt(OVER, spot.location)) continue;
      return everyone().some(player => standsIn(player, dimension, spot.location)) ? "later" : spot;
    }
  } catch (error) {
    if (!/[Uu]nloaded/.test(`${error?.name}${error}`)) throw error;
    return "later";
  }
}
function plant(spot, { a, b, facing }) {
  spot.setType(STONE);
  paint(spot, facing, a, b);
  store.data.marks[key(spot.location)] = [a, b];
}
let turnAt = 0;
every(40, () => {
  const players = everyone().filter(p => p.dimension.id === OVER), player = players[turnAt++ % (players.length || 1)];
  if (!player) return;
  const { x, z } = player.location, at = (px, pz) => realmAt(px, pz)?.id, { done } = store.data;
  for (const vertical of [true, false]) {
    const across = vertical ? x : z, along = vertical ? z : x;
    for (let line = Math.floor((across - NEAR) / GRID); line <= Math.floor((across + NEAR) / GRID); line++) {
      for (let segment = Math.floor((along - NEAR) / GRID); segment <= Math.floor((along + NEAR) / GRID); segment++) {
        const id = `${vertical ? "v" : "h"}${line},${segment}`;
        if (done[id]) continue;
        const found = crossings(at, vertical, line, segment);
        if (!found.length) continue;
        const spots = found.map(mark => placeFor(player.dimension, mark));
        if (spots.includes("later")) continue;                            // erst wenn alle Plätze zu haben sind: Sonst stünde beim nächsten Mal ein zweiter Stein daneben
        found.forEach((mark, i) => spots[i] && untouched(spots[i]) && plant(spots[i], mark));
        done[id] = 1;
        store.touch();
        return;                                                           // einer je Durchgang genügt
      }
    }
  }
}, "Grenzsteine");

// ------------------------------------------------------------------------------------------------ Wessen Land betrete ich?
const seenBook = playerBook("kaw:realms_seen", () => []);
/** Die Reiche, die ein Spieler schon betreten hat. */
export const realmsSeen = player => seenBook.of(player);
export const watchers = [];
/** Der große Titel beim ersten Betreten eines Reichs, dazu ein Hornstoß und im Chat, was man über Herrscher und Burg wissen muss. */
export function announceRealm(player, realm) {
  const owned = isConquered(realm.id);
  brief(player, realm);
  title(player, colored(realm), owned ? join("§6", t("realm.kingdomsatwar.discover.conquered")) : isLordless(realm.id) ? join("§7", t("realm.kingdomsatwar.discover.leaderless")) : join("§7", t("realm.kingdomsatwar.discover.ruler", ruler(realm))),
    { fadeIn: 15, stay: 80, fadeOut: 25 });
  sound(player.dimension, "event.raid.horn", player.location, { volume: 0.6, pitch: 1.15 });
}
/**
 * Gesagt wird es erst, wenn er auch bleibt: Wer über die Grafschaften hinwegfliegt oder an einer Grenze hin und her geht, bekam sonst bei jedem Wechsel das Banner. Groß stellt sich
 * ein Reich vor, wenn er das erste Mal darin verweilt, nie zwei in derselben Minute; eine Zeile nennt den Wechsel in ein bekanntes, dasselbe höchstens alle drei Minuten.
 * STAY: so lange muss er dort sein (Ticks); BRISK: wer schneller ist (Blöcke je Sekunde), reist nur durch.
 */
const STAY = 80, BRISK = 8, GAP = 1200, AGAIN = 3600;
/** Spieler -> { id: in wessen Land er steht, since: seit wann, spot und at: wo und wann er zuletzt gesehen wurde, told: wovon er zuletzt erfuhr, lines: { Kennung: wann zuletzt eine
 *  Zeile }, big: wann zuletzt groß, fresh: Reiche, die sich noch vorstellen, quiet: eben erst in die Welt gekommen } */
const where = new Map();
const nobody = () => ({ lines: {}, big: -GAP, fresh: new Set() });
/** Was ist jetzt zu sagen? „big“, „line“ oder nichts. `isNew`: Dieses Reich betritt er zum ersten Mal. */
export function tidings(own, id, { x, z }, t, isNew = false) {
  const { spot } = own, brisk = !!spot && Math.hypot(x - spot.x, z - spot.z) * 20 > BRISK * Math.max(1, t - own.at);
  own.spot = { x, z };
  own.at = t;
  if (id !== own.id) {
    own.quiet = own.id === undefined;                                     // über bekanntes Land kein Wort, wenn er eben erst kommt
    own.id = id;
    own.since = t;
    if (isNew) own.fresh.add(id);
  }
  if (own.told === id || brisk || t - own.since < STAY) return undefined;
  own.told = id;
  if (own.fresh.has(id) && t - own.big >= GAP) {
    own.fresh.delete(id);
    own.big = t;
    return "big";
  }
  if (own.quiet || t - (own.lines[id] ?? -AGAIN) < AGAIN) return undefined;
  own.lines[id] = t;
  return "line";
}
/** Der Gruß am Rand einer Siedlung. */
function greeting(player, land) {
  const mine = townOf(player.id), own = mine?.id === land.id, state = own ? "enter_own" : { alliance: "enter_town_allied", fellow: "enter_town_allied", war: "enter_town_enemy", vassal: "enter_town_vassal", liege: "enter_town_liege" }[mine && standingBetween(mine, land)] ?? "enter_town";
  return [{ enter_own: "§6", enter_town_allied: "§a", enter_town_enemy: "§c" }[state] ?? "§e", t(`border.kingdomsatwar.${state}`, land.name, land.ownerName ?? "?")];
}
function look(player) {
  const p = player.location, land = landAt(OVER, p), realm = land ? undefined : realmAt(p.x, p.z), id = land ? `town:${land.id}` : realm?.id;
  if (!id) return;
  if (!where.has(player.id)) where.set(player.id, nobody());
  const own = where.get(player.id), before = own.id, seen = realmsSeen(player), isNew = !!realm && !seen.includes(realm.id);
  if (isNew) {                                                            // (die Karte und die Turniere kennen es sofort)
    seen.push(realm.id);
    seenBook.touch(player);
  }
  const news = tidings(own, id, p, system.currentTick, isNew);
  if (land && before !== undefined && before !== id) for (const fn of watchers) fn(land, player);      // (und die Wachen sehen ihn sofort)
  if (news === "big") announceRealm(player, realm);
  else if (news === "line") actionbar(player, ...(land ? greeting(player, land) : [t("realm.kingdomsatwar.enter", colored(realm))]));
}
// Wer eben erst angekommen ist, soll in Ruhe lesen, was die Chronik ihm sagt: Bis dahin stellt sich kein Reich vor
const CALM = 900, calm = new Map();
every(40, () => {
  for (const player of everyone()) {
    if (player.dimension.id !== OVER || player.getGameMode() === "Spectator") continue;
    if (ask("waiting", { player }) || !calm.has(player.id)) calm.set(player.id, realmsSeen(player).length ? 0 : system.currentTick + CALM);
    else if (!(calm.get(player.id) > system.currentTick)) look(player);
  }
}, "Reiche entdecken");
world.afterEvents.playerLeave.subscribe(({ playerId }) => void (where.delete(playerId), calm.delete(playerId)));

// Wer einen Grenzstein in der Hand hält, sieht sein Land: golden die Grenze, eine kleine Säule über jedem Stein – und blass den Kreis um das Stadtbanner, bis zu dem die
// Steine stehen dürfen. Alles liegt auf dem Boden, 64 Blöcke weit, und nur er sieht es.
const SHOW = 64, EDGE = { color: 0xf2c94c, size: 1.8 }, LIMIT = { color: 0xb8b8c8, size: 1.2 };
/** Wie hoch der Boden (oder das Wasser) an einer Stelle ist, zehn Sekunden lang gemerkt: Die Punkte liegen immer wieder an denselben Stellen. */
const heights = new Map();
function surface(dimension, x, z) {
  const key = `${Math.floor(x)},${Math.floor(z)}`, now = system.currentTick, known = heights.get(key);
  if (known && now - known.at < 200) return known.y;
  let y;
  try {
    const found = groundAt(dimension, Math.floor(x), Math.floor(z));
    if (found) y = found.y + 1 + (found.water || 0);
  } catch {
    // dort ist gerade nichts geladen
  }
  if (heights.size > 2000) heights.clear();
  heights.set(key, { at: now, y });
  return y;
}
every(20, () => {
  for (const player of everyone()) {
    const hands = player.getComponent("minecraft:equippable");
    if (hands?.getEquipment("Mainhand")?.typeId !== STONE && hands?.getEquipment("Offhand")?.typeId !== STONE) continue;
    const town = townOf(player.id), p = player.location;
    if (!town || town.dim !== player.dimension.id) continue;
    const near = (x, z) => Math.hypot(x - p.x, z - p.z) < SHOW, hull = hullFor(town), [bx, , bz] = town.banner, reach = reachOf(townTier(town));
    const dot = (x, z, look) => {
      const y = near(x, z) ? surface(player.dimension, x, z) : undefined;
      if (y !== undefined) particle(player, "dust", { x, y: y + 0.25, z }, look);
    };
    for (const [x, y, z] of stonesOf(town)) if (near(x, z)) for (let k = 1; k <= 3; k++) particle(player, "dust", { x: x + 0.5, y: y + 0.6 + k * 0.5, z: z + 0.5 }, EDGE);
    hull?.forEach((a, i) => {
      const b = hull[(i + 1) % hull.length], long = Math.hypot(b[0] - a[0], b[1] - a[1]);
      for (let s = 0; s <= long; s += 2) dot(a[0] + (b[0] - a[0]) * s / long, a[1] + (b[1] - a[1]) * s / long, EDGE);
    });
    for (let k = 0, n = Math.floor(2 * Math.PI * reach / 3); k < n; k++) dot(bx + 0.5 + Math.cos(k * 2 * Math.PI / n) * reach, bz + 0.5 + Math.sin(k * 2 * Math.PI / n) * reach, LIMIT);
  }
}, "Land zeigen");
