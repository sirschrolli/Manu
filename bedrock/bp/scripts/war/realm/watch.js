// Wachsame Augen – auf beiden Seiten. Die Wachen eines Reichs mustern, wer in seinen Farben zu ihnen kommt (disguise.js): Je näher und je höher ihr Rang,
// desto schneller schöpfen sie Verdacht; wer zuschlägt, ist sofort enttarnt. Und die eigenen Wachen melden Eindringlinge im Land ihrer Siedlung – hängt eine
// Glocke in der Nähe, läuten sie Sturm. Höchstens einmal je Minute und Siedlung.
import { BlockVolume } from "@minecraft/server";
import { emit, on } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { afterDamage } from "../../core/damage.js";
import { everyone } from "../../core/everyone.js";
import { sound } from "../../core/fx.js";
import { t, tell } from "../../core/text.js";
import { every, later } from "../../core/time.js";
import { wearing } from "../../items/outfit.js";
import { sees } from "../blows.js";
import { direction, rough } from "../compass.js";
import { everyFighter, fighterOf } from "../fighter.js";
import { onSpot } from "../army/brain.js";
import { FOLLOW } from "../army/types.js";
import { captiveOf } from "../bounty/captive.js";
import { allTowns, townOf } from "../links.js";
import { scene } from "../scene.js";
import { kindOf, sideOf } from "../sides.js";
import { bannerStack } from "./banners.js";
import { NEAR, THRONE, burnt, fools, suspected, unmask, watched, wears } from "./disguise.js";
import { landContains, watchers } from "./land.js";
import { enemies, fealty } from "./lords.js";
import { shortName } from "./realms.js";
import { atWar } from "./state.js";
import { deaths, engage, intrudes } from "./warriors.js";

// ------------------------------------------------------------------------------------------------ Verkleidet unter Wachen
const EYES = { knight: 2, captain: 2, lord: 3, hound: 3 }, ALARM = 24;
/** So weit riecht ihn ein Hund, auch ohne ihn zu sehen – außer er hat ihn heute gefüttert. */
const NOSE = 8;
const far = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
const plays = player => !["Creative", "Spectator"].includes(player.getGameMode());
/** Die Wache, die ihn am genauesten ansieht: { f, eye, throne } */
export function eyesOn(player) {
  let best, eye = 0, throne = false;
  const at = player.location;
  for (const f of everyFighter()) {
    if (!f.w || f.yields || f.w.lord || !f.entity.isValid || f.entity.dimension.id !== player.dimension.id) continue;
    const d = far(f.entity.location, at), nose = f.role.id === "hound";
    if (d > (nose ? NOSE : NEAR) || !fools(player, f.realm) || (nose ? f.man?.befriended?.(player.id) : !sees(f.entity, player))) continue;
    if ((EYES[f.role.id] ?? 1) > eye) {
      eye = EYES[f.role.id] ?? 1;
      best = f;
    }
    if (f.role.id === "lord" && d < THRONE && atWar(f.realm.id, player.id)) throne = true;
  }
  return { f: best, eye, throne };
}
/** Enttarnt: Wer in der Nähe ist und ihn nun für einen Eindringling hält, geht auf ihn los (nicht, wer mit ihm einen Vertrag hat). */
export function expose(player, realm) {
  unmask(player, realm);
  const { dimension, location } = player, seen = { e: player, id: player.id, p: location, kind: kindOf(player), side: sideOf(player) };
  for (const f of everyFighter()) {
    if (f.w?.r === realm.id && !f.target && !f.yields && !f.w.lord && f.entity.isValid && f.entity.dimension.id === dimension.id && far(f.entity.location, location) <= ALARM && intrudes(f, seen)) engage(f, player, true);
  }
}
const masked = new Map();
/** Ein Blick auf einen Verkleideten (einmal je Sekunde). Sieht ihn niemand mehr an, verfliegt der Verdacht nach und nach. */
export function inspect(player) {
  const { f, eye, throne } = eyesOn(player), realm = f?.realm ?? masked.get(player.id);
  if (!realm) return;
  if (watched(player, realm, eye)) {
    masked.delete(player.id);
    return void expose(player, realm);
  }
  if (suspected(player)) masked.set(player.id, realm);
  else masked.delete(player.id);
  if (throne) emit("feat", { player, id: "kingdoms/throne_spy" });
}
every(20, () => {
  for (const player of everyone()) {
    const { tabard, cloak } = wearing(player);
    if ((tabard > 1 || cloak > 1 || masked.has(player.id)) && plays(player)) inspect(player);
  }
}, "Verkleidung");
/** Er hat nach einem der Ihren geschlagen – auch, wenn der den Hieb abgefangen hat. */
function struck({ target, attacker }) {
  const f = attacker?.isValid && attacker.typeId === "minecraft:player" && target.isValid && fighterOf(target);
  if (f?.w && !f.w.lord && wears(attacker, f.realm) && !burnt(attacker, f.realm)) expose(attacker, f.realm);
}
afterDamage("Enttarnt", struck);
on("parried", struck);

// Der Hauptmann trägt das Banner seines Reichs: Wer ihn besiegt, nimmt es mit – die Farbe für einen falschen Waffenrock
deaths.push((f, by) => {
  if (!by || f.role.id !== "captain" || f.w.lord) return;
  const { dimension, location: { x, y, z } } = f.entity;
  dimension.spawnItem(bannerStack(f.realm.design), { x, y: y + 0.5, z });
});

// ------------------------------------------------------------------------------------------------ Die Wache meldet
const QUIET = 1200, BELL = 6, heard = new Map();
/** Wann eine Siedlung zuletzt gewarnt wurde (für Proben). */
export const lastReport = town => heard.get(town.id);
/** Meldet man diesen Gegner? Krieger der Reiche, Banditen, Plünderer und wer mit der Siedlung in Fehde liegt – nicht jeden Zombie der Nacht. */
export function intruder(town, entity) {
  const kind = kindOf(entity), f = fighterOf(entity);
  if (kind.bandit && captiveOf(entity)) return false;          // wer gefangen ist (ergeben, gefesselt, im Kerker), dringt nicht ein
  if (kind.realm || kind.bandit || kind.raider) return true;
  const lord = kind.player ? entity.id : f?.side.lord;
  return !!lord && enemies(town.owner, lord);
}
/** Eine Glocke bei der Wache: sechs Blöcke ringsum, drei darunter bis vier darüber. */
export function bellNear(dimension, { x, y, z }) {
  const from = { x: Math.floor(x) - BELL, y: Math.floor(y) - 3, z: Math.floor(z) - BELL }, to = { x: from.x + 2 * BELL, y: from.y + 7, z: from.z + 2 * BELL };
  try {
    return [...dimension.getBlocks(new BlockVolume(from, to), { includeTypes: ["minecraft:bell"] }, true).getBlockLocationIterator()][0];
  } catch {
    return undefined;
  }
}
/** Sagt Herrn, Mitregenten und Lehnsherrn, wer wo im Land ist. */
export function alert(town, dimension, enemy) {
  const now = gameTime();
  if (now - (heard.get(town.id) ?? -QUIET) < QUIET) return false;
  heard.set(town.id, now);
  const f = fighterOf(enemy), kind = kindOf(enemy), at = enemy.location, lord = kind.player ? enemy.id : f?.me && f.side.lord, foe = lord && townOf(lord), W = (id, ...args) => t(`border.kingdomsatwar.watch${id}`, ...args);
  const same = foe ? seen => !seen.kind.player && seen.side.lord === lord : f?.w ? seen => seen.side.realm === f.w.r : seen => seen.e.typeId === enemy.typeId;
  const n = Math.max(1, scene(dimension, at).filter(seen => seen.e.isValid && far(seen.p, at) <= 16 && same(seen)).length);
  const who = foe ? (kind.player ? W(".lord", enemy.name, foe.name) : W(".lord_men", n, foe.name)) : f?.w ? W(".warriors", n, shortName(f.realm)) : W(".enemies", n, { translate: enemy.localizationKey });
  const dx = at.x - town.banner[0] - 0.5, dz = at.z - town.banner[2] - 0.5, where = Math.hypot(dx, dz) < 24 ? W(".at_banner") : W(".where", rough(dx, dz), direction(dx, dz));
  const liege = allTowns().find(one => one.id === fealty(town.id)?.liege), rules = (one, id) => one && (one.owner === id || one.rulers.some(r => r.id === id));
  for (const player of everyone()) if (rules(town, player.id) || rules(liege, player.id)) tell(player, "§6", W("", town.name, who, where));
  return true;
}
onSpot((f, foe) => {
  if (!f.me?.n || f.me.m === FOLLOW || !f.side.lord || !foe.isValid) return;
  const town = townOf(f.side.lord), { dimension, location } = f.entity;
  if (!town?.up || !intruder(town, foe) || !landContains(town, dimension.id, location) || !alert(town, dimension, foe)) return;
  const at = bellNear(dimension, location);
  if (at) for (const wait of [1, 14, 28]) later(wait, () => sound(dimension, "block.bell.use", { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 }, { volume: 3 }), "Sturmglocke");
});
// Betritt ein Feind das Land, melden es die Wachen auch, ohne ihn anzugreifen
watchers.push((town, player) => {
  if (player.getGameMode() !== "Spectator" && enemies(town.owner, player.id)) alert(town, player.dimension, player);
});
