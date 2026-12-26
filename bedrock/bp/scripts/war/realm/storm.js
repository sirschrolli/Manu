// Der Sturm auf eine Burg. In Java laufen Soldaten, denen ein Ziel hinter geschlossenen Mauern befohlen ist, stumm gegen das Tor. Hier sagen sie ihrem Herrn, dass
// kein Weg hineinführt – und merken sich den Befehl: Bricht das Tor oder klafft eine Bresche, ruft das Horn, die Angreifer strömen durch die Öffnung (auch wenn sie
// auf der anderen Seite der Burg liegt), und Fußknechte und Hauptmann werfen sich ihnen dort entgegen.
//
// Eine Öffnung gilt, wenn man durch sie hindurchgehen kann: Rammbock, Katapult und Tribok melden jeden Einschlag (Ereignis `wall_struck` aus siege/impacts.js),
// Spieler, die das Fallgitter mit der Spitzhacke öffnen, der Abbau.
import { system, world } from "@minecraft/server";
import { on } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { everyone } from "../../core/everyone.js";
import { particle, sound } from "../../core/fx.js";
import { join, t, tell, title } from "../../core/text.js";
import { guard, soon } from "../../core/time.js";
import { changed, standNear } from "../../core/walk.js";
import { isFirm } from "../../world/ground.js";
import { placeAt } from "../../world/places.js";
import { thwarted, ways } from "../army/brain.js";
import { cheer, lordOf, troops } from "../army/men.js";
import { FOLLOW } from "../army/types.js";
import { regions, unbar, wake } from "../fighter.js";
import { makeWay } from "../siege/crew.js";
import { realmOfCastle } from "./castle.js";
import { shortName } from "./realms.js";
import { atWar, isConquered } from "./state.js";
import { castleOf, warriorsOf } from "./warriors.js";

/** So lange (Ticks) gilt eine Öffnung; so weit hört man das Horn; so lange steht die Besatzung in der Bresche. */
const OPEN = 24000, HEARD = 80, MUSTER = 1200;
/** Burg -> [{ x, y, z (innen, hinter der Öffnung), t }] */
const breaches = new Map();
export const breachesOf = place => (breaches.get(place.id) ?? []).filter(b => gameTime() - b.t < OPEN);

/**
 * Steht das innerhalb der Mauern? Nach vorn reicht der Kasten einer Burg weiter hinaus (Torhaus, Vorbau), darum zählt der kürzeste Abstand von der Mitte zum Rand: An
 * allen zwanzig Entwürfen nachgemessen, liegt die Mauer etwa bei vier Fünfteln davon – und das Fallgitter immer jenseits von zwei Dritteln.
 */
export function within({ box, x, z }, p, part = 0.78) {
  const half = Math.min(x - box.x0, box.x1 - x, z - box.z0, box.z1 - z) * part;
  return Math.abs(p.x - x) < half && Math.abs(p.z - z) < half;
}
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const castleAt = (dimension, at) => {
  const place = dimension.id === "minecraft:overworld" ? placeAt(dimension, at, 2) : undefined;
  return place?.kind === "realm_castle" ? place : undefined;
};

// ------------------------------------------------------------------------------------------------ Eine Öffnung in der Mauer
const airy = block => !!block && !isFirm(block);
/** Kann man hier durch die Mauer gehen? Von vier Blöcken davor bis sechs dahinter, `dir`: nach innen. Gibt die Stelle dahinter zurück. */
function passage(place, dimension, at, dir) {
  const long = Math.hypot(dir.x, dir.z) || 1, n = { x: dir.x / long, z: dir.z / long };
  let y = place.y, inner;
  for (let s = -4; s <= 6; s++) {
    const x = Math.floor(at.x + n.x * s), z = Math.floor(at.z + n.z * s), step = [0, 1, -1, 2, -2].find(d => airy(dimension.getBlock({ x, y: y + d, z })) && airy(dimension.getBlock({ x, y: y + d + 1, z })));
    // (vor der Mauer darf es bergab gehen)
    if (step === undefined) {
      if (s < -1) continue;
      return undefined;
    }
    y += step;
    for (const h of [0, 1]) changed(dimension, { x, y: y + h, z });       // die Wegsuche soll es sofort wissen
    inner = { x: x + 0.5, y, z: z + 0.5 };
  }
  return inner;
}
/** Die Mauer wurde getroffen: Ist sie jetzt offen, beginnt der Sturm. `gate`: Es war das Tor. */
export function struck({ dimension, at, dir, side, gate }) {
  const place = castleAt(dimension, at), realm = place && realmOfCastle(place), lord = side?.lord;
  if (!realm || isConquered(realm.id) || within(place, at, 0.65) || Math.abs(at.y - place.y) > 9) return false;
  // (steil von oben kommt ein Stein: Dann zählt die Richtung zur Mitte der Burg)
  const mid = { x: (place.box.x0 + place.box.x1) / 2 - at.x, z: (place.box.z0 + place.box.z1) / 2 - at.z }, way = Math.abs(mid.x) > Math.abs(mid.z) ? { x: Math.sign(mid.x), z: 0 } : { x: 0, z: Math.sign(mid.z) };
  const inner = passage(place, dimension, at, gate ? dir : way), known = breachesOf(place);
  if (!inner || known.some(b => flat(b, inner) < 7)) return false;
  breaches.set(place.id, [...known, { ...inner, t: gameTime() }]);
  unbar();
  sound(dimension, "event.raid.horn", at, { volume: 3, pitch: gate ? 1 : 0.9 });
  particle(dimension, "campfire_cosy_smoke", { ...at, y: at.y + 1 }, { count: 14, spread: { x: 1.6, y: 1.2, z: 1.6 }, speed: 0.02 });
  for (const player of everyone()) {
    if (player.dimension.id !== dimension.id || flat(player.location, at) > HEARD || player.id !== lord && !atWar(realm.id, player.id)) continue;
    title(player, join("§6", t(`kaw.war.storm.${gate ? "gate" : "breach"}`)), join("§e", t("kaw.war.storm.go", shortName(realm))), { fadeIn: 5, stay: 45, fadeOut: 15 });
  }
  makeWay(dimension, at);
  // die Besatzung stellt sich in die Lücke …
  for (const f of warriorsOf(realm.id, w => w.w.c === place.id && w.role.walks && !w.target)) {
    f.rally = { at: standNear(dimension, inner, { to: 4 }) ?? inner, until: system.currentTick + MUSTER };
    wake(f);
  }
  // … und wem ein Ziel in der Burg befohlen war, der stürmt
  if (lord) for (const f of troops(lord, dimension, at, HEARD)) storm(f);
  return true;
}
/** Er führt aus, was ihm befohlen war, ehe die Mauer im Weg stand (brain.js: resume). */
function storm(f) {
  if (f.wish) f.wish.again = 0;
  if (!f.target && f.me.m === FOLLOW) cheer(f);
  if (Math.random() < 0.25) sound(f.entity.dimension, "kingdomsatwar:entity.soldier.warcry", f.entity.location, { volume: 0.9, pitch: 0.9 + Math.random() * 0.2 });
  wake(f);
}
on("wall_struck", struck);
world.beforeEvents.playerBreakBlock.subscribe(guard("Fallgitter", ({ player, block }) => {
  if (block.typeId !== "minecraft:iron_bars") return;
  const { dimension, location } = block, at = { x: location.x + 0.5, y: location.y, z: location.z + 0.5 }, dir = player.getViewDirection(), side = { lord: player.id };
  soon(() => struck({ dimension, at, dir: { x: dir.x, y: 0, z: dir.z }, side, gate: true }), "Fallgitter");
}));

// Ob ein Weg zu jemandem führt, hängt rings um eine Burg nur davon ab, ob man drinnen oder draußen steht: Sucht ihn draußen einer vergeblich, wissen es alle
regions.push((dimension, p) => {
  const place = dimension.id === "minecraft:overworld" ? placeAt(dimension, p, 28) : undefined;
  return place?.kind === "realm_castle" ? `${place.id}|${!within(place, p) ? "draußen" : p.y > place.y + 6 ? "oben" : "drinnen"}` : undefined;
});

// ------------------------------------------------------------------------------------------------ Der Weg hinein
/** Wer von außen zu jemandem in der Burg will, läuft erst durch die nächste Öffnung. */
ways.push((f, target) => {
  if (!breaches.size || f.entity.dimension.id !== "minecraft:overworld") return undefined;
  const p = f.entity.location, q = target.location;
  for (const id of breaches.keys()) {
    const place = castleOf(id)?.place;
    if (!place || !within(place, q) || within(place, p) || flat(p, place) > 110) continue;
    return breachesOf(place).sort((a, b) => flat(a, p) - flat(b, p))[0];
  }
  return undefined;
});

/** Herr -> { men, since, told } */
const reports = new Map();
/** Drei finden keinen Weg zu dem, den sie angreifen sollen: Einer sagt es dem Herrn – und was gegen Mauern hilft. */
thwarted.push((f, target) => {
  const now = system.currentTick, lord = lordOf(f.me);
  if (!lord?.isValid) return;
  let r = reports.get(lord.id);
  if (!r || now - r.since > 300) reports.set(lord.id, (r = { men: new Set(), since: now, told: r?.told ?? -MUSTER }));
  r.men.add(f.id);
  if (now - r.told < MUSTER || r.men.size < Math.min(3, troops(lord.id, lord.dimension, lord.location, HEARD).length)) return;
  r.told = now;
  const place = castleAt(target.dimension, target.location), walled = place && within(place, target.location) && !breachesOf(place).length;
  tell(lord, "§e", t(walled ? "kaw.war.storm.shut" : "kaw.war.storm.no_way"));
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => void reports.delete(playerId));
