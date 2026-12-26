// Unter welchen Flüchen und Segen jemand gerade steht. Was sie tun, melden die Dateien in curses/ hier an:
//
//   bane("HALF_HEART", { stats: { health_share: -0.5 } });
//   bane(["FEVER_DREAM", …], { tick(visit) { … }, strike(visit, hit) { … } });
//
//   stats          Werte des Spielers (core/stats.js)
//   enter, leave   er kommt darunter (auch nach einem Neuladen) / er ist wieder frei
//   tick           alle zehn Ticks, solange er mitspielt
//   strike, struck er schlägt zu / er wird getroffen (hit wie in core/damage.js, `hit.cancel` hält den Treffer auf)
//   landed, suffered       dasselbe, nachdem der Treffer saß
//
// `visit`: { player, dungeon, since (Tick des Betretens), weak, memo } – `weak`: Er trägt den Talisman der Wahrheit, dann trifft ihn ein Fluch nur halb
// (Werte halb, `tick` nur jedes zweite Mal). Verraten wird nie, welcher Fluch gilt; man merkt es an dem, was geschieht.
import { system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { sound } from "../core/fx.js";
import { setStats } from "../core/stats.js";
import { every, guard, report } from "../core/time.js";
import { DungeonBane } from "./generated/bane.js";
import { onArrive, onGone } from "./passage.js";
import { onDungeon, onVisit } from "./realm.js";
import { dungeonOf, plays } from "./record.js";
import { hint } from "./words.js";

const known = new Map(), groups = new Map();
export function bane(names, does) {
  for (const name of [names].flat()) {
    const key = DungeonBane[name];
    if (!key) throw new Error(`Fluch ${name} unbekannt`);
    known.set(key, { ...known.get(key), ...does });
  }
}
/** Was ein Gruppenfluch alle zehn Ticks tut, solange mindestens zwei mitspielen: fn(dungeon, party, visits); `alone(dungeon, party)`, wenn nicht. */
export const together = (name, tick, alone) => groups.set(DungeonBane[name], { tick, alone });

/** Spieler -> visit */
const visits = new Map();
export const visitOf = player => visits.get(player?.id);
/** Steht er gerade unter diesem Fluch oder Segen? */
export const under = (player, key) => !!visits.get(player?.id)?.banes.includes(key);
/** Dasselbe für ein Wesen (die Gegner stehen unter dem Fluch ihres Dungeons). */
export const over = (entity, key) => !!dungeonOf(entity)?.has(key);
export const truth = player => !!ask("sees_truth", { player }, false);

const run = (visit, key, name, ...args) => {
  const fn = known.get(key)?.[name];
  if (!fn) return;
  try {
    fn(visit, ...args);
  } catch (error) {
    report(`Fluch ${key.id()} (${name})`, error);
  }
};
/** Diese Werte werden malgenommen statt zusammengezählt (`share`, core/stats.js) – auch, wenn mehrere Flüche desselben Dungeons sie ändern. */
const WHOLE = new Set(["blow_share", "pace_share", "health_share"]);
function values({ banes, weak }) {
  const sum = {};
  for (const key of banes) for (const [name, value] of Object.entries(known.get(key)?.stats ?? {})) {
    const part = value * (weak && key.curse() ? 0.5 : 1), so = sum[name] ?? 0;
    sum[name] = WHOLE.has(name) ? (1 + so) * (1 + part) - 1 : so + part;
  }
  return sum;
}
function begin(player, dungeon) {
  const visit = { player, dungeon, banes: dungeon.banes, since: system.currentTick, weak: truth(player), memo: {} };
  visits.set(player.id, visit);
  setStats(player, "dungeon", values(visit));
  for (const key of visit.banes) run(visit, key, "enter");
  return visit;
}
function end(visit) {
  visits.delete(visit.player.id);
  for (const key of visit.banes) run(visit, key, "leave");
  if (visit.player.isValid) setStats(visit.player, "dungeon");
}
/** Er ist frei: hinaus, tot, abgemeldet. */
export function release(player) {
  const visit = visits.get(player.id);
  if (visit) end(visit);
}
onArrive((player, dungeon) => {
  release(player);
  if (plays(player)) begin(player, dungeon);
});
onGone(release);
world.beforeEvents.playerLeave.subscribe(guard("Flüche: Abschied", ({ player }) => {
  const visit = visits.get(player.id);
  if (!visit) return;
  visits.delete(player.id);
  // (was in der Welt von ihm übrig wäre – sein Licht, sein Verfolger – räumen die Flüche im nächsten Tick weg)
  system.run(() => visit.banes.forEach(key => run(visit, key, "leave")));
}));

onVisit((dungeon, player) => {
  if (!plays(player) || !alive(player)) return;
  let visit = visits.get(player.id);
  if (visit && visit.dungeon !== dungeon) {
    end(visit);
    visit = undefined;
  }
  visit ??= begin(player, dungeon);
  visit.player = player;
  visit.weak = truth(player);
  if (visit.banes !== dungeon.banes) {
    // Wechselnde Flüche: Man spürt, dass sich etwas ändert – was, sagt niemand
    const before = visit.banes;
    visit.banes = dungeon.banes;
    for (const key of before) if (!visit.banes.includes(key)) run(visit, key, "leave");
    for (const key of visit.banes) if (!before.includes(key)) run(visit, key, "enter");
    hint(player, "§5", "shifting");
    sound(player.dimension, "ILLUSIONER_PREPARE_MIRROR", player.location, { volume: 0.6, pitch: 0.6 });
  }
  setStats(player, "dungeon", { ...values(visit), ...visit.extra });
  const rests = visit.weak && Math.floor(system.currentTick / 10) % 2 === 1;
  for (const key of visit.banes) if (!rests || !key.curse()) run(visit, key, "tick");
});
onDungeon(dungeon => {
  for (const key of dungeon.banes) {
    const does = groups.get(key);
    if (!does) continue;
    const { party } = dungeon;
    if (party.length > 1) does.tick(dungeon, party);
    else does.alone?.(dungeon, party);
  }
});
// Wer ohne das Tor verschwand (ein Befehl, der Tod, der Kreativmodus), ist ebenso frei
every(20, () => {
  for (const visit of [...visits.values()]) if (!visit.player.isValid || !visit.dungeon.contains(visit.player) || !plays(visit.player)) end(visit);
}, "Flüche lösen");

/** Weitere Werte, die ein Fluch gerade braucht (Schlamm, Knochenhände): bleiben, bis man sie wieder nimmt. */
export function lay(visit, values_) {
  visit.extra = { ...visit.extra, ...values_ };
  for (const [name, value] of Object.entries(visit.extra)) if (!value) delete visit.extra[name];
  setStats(visit.player, "dungeon", { ...values(visit), ...visit.extra });
}

// ------------------------------------------------------------------------------------------------ Treffer
const striker = hit => visits.size && hit.attacker?.typeId === "minecraft:player" && hit.attacker.id !== hit.target.id ? visits.get(hit.attacker.id) : undefined;
const victim = hit => visits.size && hit.target.typeId === "minecraft:player" ? visits.get(hit.target.id) : undefined;
const each = (visit, name, hit) => {
  if (!visit) return;
  for (const key of visit.banes) {
    run(visit, key, name, hit);
    if (hit.cancel) return;
  }
};
onDamage("Dungeonflüche", 40, hit => each(striker(hit), "strike", hit));
onDamage("Dungeonflüche: getroffen", 140, hit => each(victim(hit), "struck", hit));
afterDamage("Dungeonflüche", hit => {
  each(striker(hit), "landed", hit);
  each(victim(hit), "suffered", hit);
});
