// Die Burgen der Reiche: Besatzung auf ihren Posten, Nachschub, solange niemand in der Nähe ist, der Gesandte am Hof – und die Eroberung: Ist der Herrscher
// gefallen und verteidigt niemand mehr das Reichsbanner hinter dem Thron, genügt ein Griff danach. Von da an liegt jeden Tag Tribut in der Schatztruhe.
//
// Die Burg selbst ist ein Bauwerk (world/places.js: Anker throne, standard, treasury, envoy; Posten aus dem Bauplan). `realm` steht am Eintrag des Bauwerks (r).
import { BlockVolume, ItemStack, world } from "@minecraft/server";
import { look } from "../../blocks/careful.js";
import { firm, STEP } from "../../blocks/ground.js";
import { emit, on } from "../../core/bus.js";
import { alive } from "../../core/combat.js";
import { gameTime } from "../../core/clock.js";
import { hand } from "../../core/coins.js";
import { everyone } from "../../core/everyone.js";
import { particle, sound } from "../../core/fx.js";
import { isLocked } from "../../core/locked.js";
import { playerBook, write } from "../../core/store.js";
import { actionbar, join, t, tell, title } from "../../core/text.js";
import { every, guard, job, later } from "../../core/time.js";
import { chance, rand, randInt } from "../../core/vec.js";
import { scatter } from "../../dungeon/loot.js";
import { unpack } from "../../items/stack.js";
import { placesNear, stepsIn } from "../../world/places.js";
import { everyFighter, setShare, share } from "../fighter.js";
import { BANNERS, bannerAt, bannerStack, isWall, rehang } from "./banners.js";
import { MAX_TRIBUTE_DAYS, DAY, garrisonOf } from "./diplomacy.js";
import { ensureEnvoy, envoysOf } from "./envoy.js";
import { colored, has, realmOf, reinforcementFactor, ruler, shortName, traits, tributeScale } from "./realms.js";
import { awaited, field, seated } from "../reich/dynasty.js";
import { spoils } from "../reich/lord.js";
import { post } from "./muster.js";
import { castleOf, chores, deaths, keep, muster, vanish, warriorsOf } from "./warriors.js";
import { conquer, conqueror, entry, isConquered, isLordless, losses, peek, sabotaged, save } from "./state.js";

const UNSEEN = 72, RELIEF = 1200, GUARD = 16;
export const realmOfCastle = place => realmOf(place.entry.r);

// ------------------------------------------------------------------------------------------------ Besatzung
const roleOf = id => id.slice(id.indexOf("realm_") + 6);
/** Ein Bewohner der Burg (oder des Grenzturms) ist erschienen: Er bekommt seinen Auftrag. */
on("person_placed", ({ entity, place, details }) => {
  if (!entity.isValid || !entity.typeId.startsWith("kingdomsatwar:realm_") || !["realm_castle", "realm_tower"].includes(place.kind)) return;
  const realm = realmOfCastle(place), role = roleOf(entity.typeId), home = details.home;
  if (!realm) return void entity.remove();
  const p = home ? [Math.floor(home.x), Math.floor(home.y), Math.floor(home.z)] : [Math.floor(entity.location.x), Math.floor(entity.location.y), Math.floor(entity.location.z)];
  if (role === "envoy") {
    write(entity, "kaw:envoy", { r: realm.id, c: place.id, p, y: details.yaw ?? 0 });
    return;
  }
  // schwach besetzte Reiche: an jedem dritten einfachen Posten steht niemand
  if (place.kind === "realm_castle" && role !== "lord" && !hasPost(place, realm, p)) return void entity.remove();
  // (steht dort schon einer – ein Nachgerückter, der nicht zu den ersten Bewohnern zählt –, zieht nach einem Absturz kein zweiter ein)
  if (place.kind === "realm_castle" && warriorsOf(realm.id, f => f.entity.id !== entity.id && f.w.c === place.id && !!f.w.p && same(f.w.p, p)).length) return void entity.remove();
  const duty = { p, y: details.yaw, ...(place.kind === "realm_castle" ? { c: place.id, era: ERA } : { tower: [Math.floor(place.x), Math.floor(place.y), Math.floor(place.z)] }) };
  // (der Bauplan kennt nur Fußknechte, Schützen und Ritter: Welche Truppe den Posten wirklich besetzt, entscheidet das Reich)
  const wanted = place.kind === "realm_castle" && role !== "lord" ? post(realm, role) : role;
  if (wanted === role) return void write(entity, "kaw:warrior", { r: realm.id, v: details.variant ?? 0, ...duty });
  const man = muster(place.dimension, wanted, realm, entity.location, duty, entity.getRotation().y);
  if (man) stepsIn(entity, man.entity);
  entity.remove();
});
/** Burgleute aus der Zeit vor 2.0 überlassen ihren Posten vielleicht einem der neuen Krieger, damit auch die Burgen bestehender Welten die Truppen ihres Reichs haben. */
const ERA = 2;
chores.push(f => {
  const { w, role, realm, entity } = f;
  if (w.era === ERA || !w.c || !w.p || role.id === "lord" || w.raid || w.lord || f.target || f.yields || entity.nameTag) return false;
  w.era = ERA;
  keep(f);
  const wanted = post(realm, role.id), part = share(f);
  if (wanted === role.id) return false;
  const { r: _, v, ...duty } = w, g = muster(entity.dimension, wanted, realm, entity.location, duty, entity.getRotation().y);
  if (!g) return false;
  setShare(g, part);
  stepsIn(entity, g.entity);
  f.dead = true;
  entity.remove();
  return true;
});
/** Die Posten der Besatzung in der Welt: [{ role, p, yaw }] */
export const postsOf = (place, realm) => garrisonOf(realm).map(([id, x, y, z, , details]) => {
  const at = details?.home ?? [Math.floor(x), Math.floor(y), Math.floor(z)];
  return { role: roleOf(id), p: [place.x + at[0], place.y + at[1], place.z + at[2]], yaw: details?.yaw };
});
const same = (a, b) => a[0] === b[0] && Math.abs(a[1] - b[1]) <= 1 && a[2] === b[2];
const hasPost = (place, realm, p) => postsOf(place, realm).some(post => same(post.p, p));

/** Eine Burg steht: Das Reich merkt sie sich. */
on("place_built", ({ place }) => {
  if (place.kind !== "realm_castle" || !place.entry.r) return;
  const e = entry(place.entry.r), realm = realmOfCastle(place);
  e.castle = place.id;
  e.relief ??= gameTime();
  save();
  if (realm && wrongStores(place, realm).length) {
    place.data.stores = 1;
    place.save();
    restock(place, realm);
  }
});

/** In den Lagern eines hungrigen Reichs liegt wenig. Die Baupläne wissen das nicht: Alle kleinen Reiche teilen sich sechzehn, und in der Truhe der Vorratskammer liegt,
 *  was zu dem Reich gehört, für das ein Plan gezeichnet wurde. [[x, y, z, karg?], …] */
const wrongStores = (place, realm) => (place.info.stores ?? []).filter(chest => !!chest[3] !== has(realm, "hungry"));
/** Füllt sie neu, gleich nach dem Bau oder sobald die Kammer geladen ist – nur in Burgen, die eben erst entstanden sind: In den anderen war vielleicht schon jemand. */
export function restock(place, realm) {
  if (!place.data.stores) return;
  const { dimension } = place, manager = world.getLootTableManager(), table = manager.getLootTable(`chests/realm/${has(realm, "hungry") ? "meagre_stores" : "stores"}`);
  const chests = wrongStores(place, realm).map(chest => dimension.getBlock(place.at(chest)));
  if (chests.some(block => !block)) return;
  for (const block of chests) {
    if (block.typeId !== "minecraft:chest") continue;
    // (was das Spiel hineinlegen will, weiß die Truhe selbst: Nur eine frisch gesetzte vergisst es. Beim Abbau würfelt es seine Beute noch und lässt sie fallen –
    // gemessen –, die räumen wir weg)
    const { permutation } = block, center = block.center();
    block.getComponent("minecraft:inventory").container.clearAll();
    block.setType("minecraft:air");
    block.setPermutation(permutation);
    scatter(block.getComponent("minecraft:inventory").container, (table && manager.generateLootFromTable(table)) ?? []);
    later(1, () => {
      for (const drop of dimension.getEntities({ type: "minecraft:item", location: center, maxDistance: 3 })) drop.remove();
    }, "Vorratskammer");
  }
  delete place.data.stores;
  place.save();
}
/** Die Burg eines Reichs, wenn sie schon steht. */
export const castlePlace = realm => {
  const found = peek(realm.id)?.castle && castleOf(peek(realm.id).castle);
  return found?.place;
};
/** Alle Burgen in der Nähe von Spielern: [{ place, realm }] */
function castlesNear(radius = 160) {
  const out = new Map();
  for (const player of everyone()) {
    if (player.dimension.id !== "minecraft:overworld") continue;
    for (const place of placesNear(player.dimension, player.location, radius, "realm_castle")) {
      const realm = realmOfCastle(place);
      if (realm) out.set(place.id, { place, realm });
    }
  }
  return [...out.values()];
}
const nearest = at => Math.min(Infinity, ...everyone().filter(p => p.dimension.id === "minecraft:overworld" && p.getGameMode() !== "Spectator").map(p => Math.hypot(p.location.x - at.x, p.location.z - at.z)));

/** Für jede Minute, die niemand in der Nähe war, rückt einer nach – nie mehr, als gefallen sind, und der Herrscher kehrt nicht zurück. */
export function relieve(place, realm, now = gameTime(), force = false) {
  const e = entry(realm.id);
  if (isConquered(realm.id)) return 0;
  if (!force && (sabotaged(realm.id, now) || !(e.lost > 0) || nearest(place) < UNSEEN)) {
    e.relief = now;
    save();
    return 0;
  }
  const pause = RELIEF * reinforcementFactor(realm), due = force ? e.lost ?? 0 : Math.floor((now - (e.relief ?? now)) / pause);
  if (due <= 0) return 0;
  const taken = warriorsOf(realm.id, f => f.w.c === place.id).map(f => f.w.p);
  let came = 0;
  for (const { role, p, yaw } of postsOf(place, realm)) {
    if (came >= due || !(e.lost > 0)) break;
    if (role === "lord" || taken.some(q => q && same(p, q)) || !place.dimension.isChunkLoaded({ x: p[0], y: p[1], z: p[2] })) continue;
    muster(place.dimension, post(realm, role), realm, { x: p[0] + 0.5, y: p[1], z: p[2] + 0.5 }, { c: place.id, p, y: yaw, era: ERA }, yaw ?? 0);
    losses(realm.id, -1);
    came++;
  }
  e.relief = came >= due ? (e.relief ?? now) + came * pause : now;
  save();
  return came;
}

/** Wer auf dem Thron sitzen soll, sitzt dort: Ein Zurückgekehrter (oder ein Erbe) erscheint, sobald die Burg geladen ist; ein Herrscher, der inzwischen stärker wurde
 *  oder die Krone abgab, macht Platz. */
export function enthrone(place, realm) {
  if (!awaited(realm)) return undefined;
  const { p, yaw } = postsOf(place, realm).find(({ role }) => role === "lord") ?? {};
  if (!p || !place.dimension.isChunkLoaded({ x: p[0], y: p[1], z: p[2] })) return undefined;
  for (const f of warriorsOf(realm.id, g => g.role.id === "lord" && !g.w.raid && !g.w.guest && g.brain.fate() === 0)) f.entity.remove();
  const f = muster(place.dimension, "lord", realm, { x: p[0] + 0.5, y: p[1], z: p[2] + 0.5 }, { c: place.id, p, y: yaw }, yaw ?? 0);
  if (f) seated(realm);
  return f;
}
/** Seine Waffe bleibt liegen, abgenutzt vom Kampf; bei den kleineren Reichen nur manchmal, denn es gibt viele von ihnen. */
export function dropSword(f) {
  if (!chance(f.realm.great ? 1 : 0.25) || !f.entity.dimension.isChunkLoaded(f.entity.location)) return;
  // (das Schwert selbst festhalten: Ohne es gibt es auch seinen Bestandteil nicht mehr, und die Frage nach der Haltbarkeit wirft)
  const sword = new ItemStack("kingdomsatwar:steel_sword"), whole = sword.getComponent("minecraft:durability").maxDurability;
  f.entity.dimension.spawnItem(unpack({ id: "kingdomsatwar:steel_sword", damage: whole - 1 - randInt(0, randInt(0, whole - 4)), magic: [["sharpness", 2], ["unbreaking", 2]] }), f.entity.location);
}

spoils.push(dropSword);

/** Was man über ein Reich und seine Burg wissen muss: Das steht im Chat, sobald sich das Reich mit seinem großen Titel vorstellt (land.js). Jeder liest es einmal. */
const IN_SIGHT = 60, briefed = playerBook("kaw:castles_told", () => []);
export function brief(player, realm) {
  const known = briefed.of(player);
  if (isConquered(realm.id) || known.includes(realm.id)) return;
  known.push(realm.id);
  briefed.touch(player);
  tell(player, "§7", t("realm.kingdomsatwar.discover.hint", colored(realm, undefined, "§7"), ruler(realm)));
  tell(player, traits(realm));
  tell(player, "§8", t("realm.kingdomsatwar.discover.envoy"));
}
/** … und wer das Reich schon kannte, ehe es dort stand, liest es, wenn er auf die Burg zugeht. */
function approach({ x0, z0, x1, z1 }, realm) {
  for (const player of everyone()) {
    const { x, z } = player.location;
    if (player.dimension.id !== "minecraft:overworld" || player.getGameMode() === "Spectator" || Math.hypot(Math.max(x0 - x, 0, x - x1), Math.max(z0 - z, 0, z - z1)) > IN_SIGHT) continue;
    brief(player, realm);
  }
}

every(100, () => {
  for (const { place, realm } of castlesNear()) {
    approach(place.box, realm);
    const e = entry(realm.id);
    if (e.castle !== place.id) {
      e.castle = place.id;
      save();
    }
    restock(place, realm);
    enthrone(place, realm);
    relieve(place, realm);
    payTribute(place, realm);
    ensureEnvoy(place, realm);
  }
}, "Burgen");

// Fällt der Herrscher, ist das Reich ohne Kopf
deaths.push((f, by) => {
  if (f.role.id !== "lord") return;
  entry(f.realm.id).lordless = true;
  save();
  if (by) dropSword(f);
  for (const player of everyone()) {
    if (!f.entity.isValid || player.dimension.id !== f.entity.dimension.id || Math.hypot(player.location.x - f.entity.location.x, player.location.z - f.entity.location.z) > 96) continue;
    tell(player, "§6", t("realm.kingdomsatwar.lord_fallen", ruler(f.realm), shortName(f.realm)));
    tell(player, "§e", t("kaw.war.lord_fallen.hint"));
  }
});

// ------------------------------------------------------------------------------------------------ Das Reichsbanner
/** Die drei Bahnen des Banners hinter dem Thron und die Wand dahinter: [{ x, y, z }] */
const SIDES = { 0: [0, 1], 90: [-1, 0], 180: [0, -1], 270: [1, 0] };
/** Wohin das Banner schaut: vom Banner zum Thronsaal (der Thron steht davor). */
function facing(place) {
  const [sx, , sz] = place.spec.anchors.standard, [tx, , tz] = place.spec.anchors.throne, yaw = place.spec.people?.find(([id]) => id.endsWith("realm_lord"))?.[5]?.yaw;
  if (yaw !== undefined && SIDES[yaw]) return SIDES[yaw];
  return Math.abs(tx - sx) >= Math.abs(tz - sz) ? [Math.sign(tx - sx) || 1, 0] : [0, Math.sign(tz - sz) || 1];
}
export function inStandard(place, at) {
  const s = place.anchor("standard"), [fx, fz] = facing(place), dx = at.x - s.x, dy = at.y - s.y, dz = at.z - s.z, along = dx * -fz + dz * fx, back = dx * fx + dz * fz;
  return Math.abs(along) <= 1 && dy >= 0 && dy <= 1 && back <= 0 && back >= -1;
}
/** Wer das Banner noch verteidigt. */
export const defenders = (place, realm) => warriorsOf(realm.id, f => {
  const s = place.anchor("standard"), p = f.entity.location;
  return !f.yields && alive(f.entity) && Math.hypot(p.x - s.x, p.z - s.z) <= GUARD && Math.abs(p.y - s.y) <= 7;
});
const lordOf = (place, realm) => warriorsOf(realm.id, f => f.role.id === "lord" && !f.w.guest && alive(f.entity))[0];

/** Was der Eroberung noch im Weg steht: { text, show: [Krieger, die aufleuchten] } – oder nichts. */
export function obstacle(place, realm, player) {
  const by = conqueror(realm.id);
  if (by) return { text: ["§7", t(`realm.kingdomsatwar.conquer.${by === player.id ? "yours" : "taken"}`, shortName(realm))], show: [] };
  if (!isLordless(realm.id)) {
    // (Ein Erbe oder Zurückgekehrter setzt sich spätestens jetzt auf seinen Thron – und wer mit seinem Heer fort ist, lebt)
    const lord = lordOf(place, realm) ?? enthrone(place, realm);
    if (lord || peek(realm.id)?.throne?.vacant || field.led(realm) || field.marching(realm) || !place.dimension.isChunkLoaded(place.anchor("throne"))) return { text: ["§c", t("realm.kingdomsatwar.conquer.lord_alive", ruler(realm))], show: [lord, ...defenders(place, realm)].filter(Boolean) };
    entry(realm.id).lordless = true;                                      // verschwunden, ohne zu fallen: Er gilt als gefallen
    save();
  }
  const left = defenders(place, realm);
  return left.length ? { text: ["§c", t("realm.kingdomsatwar.conquer.defended", shortName(realm), left.length)], show: left } : undefined;
}
/** Ein Griff nach dem Reichsbanner. */
export function seize(player, place, realm) {
  const wall = obstacle(place, realm, player);
  if (!wall) return take(player, place, realm);
  actionbar(player, ...wall.text);
  for (const f of wall.show) shine(f.entity);
  if (wall.show.length) sound(player.dimension, "block.note_block.bass", player.location, { volume: 0.8, pitch: 0.6 });
  return false;
}
/** Leuchten durch Wände kennt Bedrock nicht: Zehn Sekunden steigt über ihnen Licht auf. */
function shine(entity, times = 10) {
  if (!entity.isValid || times <= 0) return;
  const p = entity.location;
  for (let i = 0; i < 6; i++) particle(entity.dimension, "end_rod", { x: p.x, y: p.y + 2.2 + i * 0.6, z: p.z }, { count: 1, spread: 0.05 });
  later(20, () => shine(entity, times - 1), "Leuchten");
}

function take(player, place, realm) {
  conquer(realm.id, player.id);
  const { dimension } = place, s = place.anchor("standard");
  hand(player, bannerStack(realm.design));                                // das alte Reichsbanner nimmt er mit, hinter dem Thron hängt fortan sein eigenes
  // (wie in Java alle seines Reichs in und um die Burg, auch die Wachen, die der Herrscher eben erst gerufen hat: Die gehören zu keiner Besatzung)
  const { x0, y0, z0, x1, y1, z1 } = place.box, near = ({ x, y, z }) => x >= x0 - 32 && x <= x1 + 33 && y >= y0 - 32 && y <= y1 + 33 && z >= z0 - 32 && z <= z1 + 33;
  for (const f of [...everyFighter()].filter(({ w, entity }) => w?.r === realm.id && (w.c === place.id || entity.isValid && entity.dimension.id === dimension.id && near(entity.location)))) vanish(f);
  for (const envoy of envoysOf(realm.id)) envoy.remove();
  repaint(place);
  sound(dimension, "ui.toast.challenge_complete", s, { volume: 1.2 });
  sound(dimension, "block.bell.use", s, { volume: 2, pitch: 0.9 });
  particle(dimension, "totem_of_undying", { ...player.location, y: player.location.y + 1.6 }, { count: 60, spread: { x: 0.6, y: 0.8, z: 0.6 }, speed: 0.4 });
  title(player, join("§6", t("realm.kingdomsatwar.conquer.title")), t("realm.kingdomsatwar.conquer.subtitle", colored(realm)), { fadeIn: 15, stay: 90, fadeOut: 25 });
  for (const other of world.getAllPlayers()) tell(other, "§6", t("realm.kingdomsatwar.conquer.announce", player.name, shortName(realm)));
  tell(player, "§6", t("realm.kingdomsatwar.conquer.trophy", shortName(realm)));
  tell(player, "§e", t("realm.kingdomsatwar.conquer.tribute"));
  emit("castle_taken", { player, realm: realm.id, castle: place.id });
  emit("moment", { player, id: "castle_taken" });
  return true;
}

// ------------------------------------------------------------------------------------------------ Neue Banner
/** Alle Banner der Burg, Würfel für Würfel gesucht (`yield` ohne Ort: Luft holen). */
export function* bannersOf({ dimension, box }) {
  for (let x = box.x0; x <= box.x1; x += 16) {
    for (let z = box.z0; z <= box.z1; z += 16) {
      for (let y = box.y0; y <= box.y1; y += 16) {
        let found;
        try {
          found = dimension.getBlocks(new BlockVolume({ x, y, z }, { x: Math.min(box.x1, x + 15), y: Math.min(box.y1, y + 15), z: Math.min(box.z1, z + 15) }), { includeTypes: BANNERS }, true);
        } catch {
          continue;                                                        // dort ist nichts geladen
        }
        for (const at of found.getBlockLocationIterator()) yield at;        // (`yield*` reicht `next` ein Argument weiter, daran scheitert der Zeiger des Spiels)
        yield;
      }
    }
  }
}
/** Sie tragen nun das Wappen der Spieler: blau mit goldener Krone und goldenem Rand. Fehlt eine Bahn des Reichsbanners (abgerissen, gesprengt), hängt sie neu. */
export function repaint(place) {
  const { dimension } = place;
  restoreStandard(place);
  job((function* () {
    for (const at of bannersOf(place)) {
      const block = at && dimension.getBlock(at);
      if (block && rehang(block, "army")) particle(dimension, "happy_villager", { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 }, { count: 4, spread: { x: 0.3, y: 0.6, z: 0.3 } });
      yield;
    }
  })(), "Neue Banner");
}
function restoreStandard(place) {
  const { dimension } = place, s = place.anchor("standard"), [fx, fz] = facing(place), front = Object.keys(STEP).find(side => STEP[side].x === fx && STEP[side].z === fz && !STEP[side].y);
  for (const k of [-1, 0, 1]) {
    const block = look(dimension, { x: s.x - fz * k, y: s.y + 1, z: s.z + fx * k });
    if (block?.isAir && firm(look(dimension, { x: block.x - fx, y: block.y, z: block.z - fz }), front)) block.setPermutation(bannerAt("army", { wall: true, front: front.toLowerCase() }));
  }
}

// Antippen oder abreißen: Wer nach dem Reichsbanner greift, will die Burg
const claims = (block, breaking) => {
  if (block.dimension.id !== "minecraft:overworld") return undefined;
  const banner = isWall(block);
  if (breaking && !banner) return undefined;
  for (const place of placesNear(block.dimension, block.location, 64, "realm_castle")) {
    const realm = realmOfCastle(place);
    if (realm && inStandard(place, block.location) && (banner || !isConquered(realm.id))) return { place, realm };
  }
  return undefined;
};
const hurried = new Map();
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Reichsbanner", event => {
  const { player, block } = event, found = claims(block, false);
  if (!found) return;
  event.cancel = true;
  if (Date.now() - (hurried.get(player.id) ?? 0) < 400) return;
  hurried.set(player.id, Date.now());
  later(1, () => player.isValid && seize(player, found.place, found.realm), "Reichsbanner");
}));
world.beforeEvents.playerBreakBlock.subscribe(guard("Reichsbanner", event => {
  if (!isWall(event.block)) return;
  const { player, block } = event, found = claims(block, true);
  if (!found || conqueror(found.realm.id) === player.id) return;
  event.cancel = true;
  later(1, () => player.isValid && seize(player, found.place, found.realm), "Reichsbanner");
}));

// Ist der Herrscher gefallen, schimmert das Banner für jeden, der in die Nähe kommt
every(10, () => {
  for (const player of everyone()) {
    if (player.dimension.id !== "minecraft:overworld") continue;
    for (const place of placesNear(player.dimension, player.location, 64, "realm_castle")) {
      const realm = realmOfCastle(place);
      if (!realm || !isLordless(realm.id) || isConquered(realm.id)) continue;
      const s = place.anchor("standard"), [fx, fz] = facing(place);
      if (Math.hypot(s.x - player.location.x, s.y - player.location.y, s.z - player.location.z) > 28) continue;
      for (const k of [-1, 0, 1]) {
        const at = { x: s.x + 0.5 - fz * k - fx * 0.3, y: s.y + 1.05, z: s.z + 0.5 + fx * k - fz * 0.3 };
        particle(player.dimension, "end_rod", at, { count: 1, spread: { x: 0.22, y: 0.5, z: 0.22 }, speed: 0.008 });
        particle(player.dimension, "wax_on", at, { count: 3, spread: { x: 0.25, y: 0.55, z: 0.25 } });
      }
    }
  }
}, "Reichsbanner");

// ------------------------------------------------------------------------------------------------ Tribut
const GOODS = [["minecraft:wheat", 8, 16], ["minecraft:iron_ingot", 2, 4], ["kingdomsatwar:bread_roll", 4, 8], ["minecraft:leather", 2, 5], ["minecraft:emerald", 1, 2], ["minecraft:gold_nugget", 4, 9]];
/** Die Schatztruhe des Herrschers (sie steht am Anker oder gleich daneben) – oder nichts, wenn sie fehlt oder nicht geladen ist. */
export function treasury(place) {
  const at = place.anchor("treasury");
  try {
    for (const [dx, dy, dz] of [[0, 0, 0], [0, -1, 0], [0, 1, 0], [1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1]]) {
      const block = place.dimension.getBlock({ x: at.x + dx, y: at.y + dy, z: at.z + dz });
      if (/chest|barrel/.test(block?.typeId ?? "") && !isLocked(block)) return block.getComponent("minecraft:inventory")?.container;
    }
  } catch {
    // nicht geladen
  }
  return undefined;
}
/** Jeden Tag Tribut in die Schatztruhe: Bronze und Waren des Landes; höchstens eine Woche sammelt sich an. Gibt die bezahlten Tage zurück. */
export function payTribute(place, realm, now = gameTime()) {
  const e = peek(realm.id);
  if (!e?.by) return 0;
  const days = Math.floor((now - (e.tribute ?? now)) / DAY);
  if (days <= 0) return 0;
  const chest = treasury(place);
  if (!chest) return 0;
  const scale = tributeScale(realm), many = (n, factor) => Math.min(64, Math.max(1, Math.round(n * factor)));
  for (let day = 0; day < Math.min(days, MAX_TRIBUTE_DAYS); day++) {
    chest.addItem(new ItemStack("kingdomsatwar:bronze_coin", many(randInt(8, 16), scale)));
    if (rand(0, 1) >= Math.min(1, scale)) continue;
    const [id, low, high] = GOODS[randInt(0, GOODS.length - 1)];
    chest.addItem(new ItemStack(id, many(randInt(low, high), Math.max(1, scale))));
  }
  e.tribute += days * DAY;
  save();
  return Math.min(days, MAX_TRIBUTE_DAYS);
}
