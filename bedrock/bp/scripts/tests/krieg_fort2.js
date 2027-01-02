// Krieg, wenn mittendrin alle gehen (tests/krieg_fort.js, zweiter Teil): Turnier, bemanntes Katapult, Heerhaufen. Das Land wird entladen, jemand kommt wieder – und nichts ist doppelt,
// nichts übrig, nichts hängt fest.
import { BlockPermutation, system } from "@minecraft/server";
import { count, give } from "../core/coins.js";
import { clearAnswers, decides } from "../core/menu.js";
import { bodyOfMan, dismiss, raise } from "../war/army/men.js";
import { menOf } from "../war/army/roster.js";
import { HORSE } from "../war/army/steed.js";
import { march, raids } from "../war/realm/raids.js";
import { greatRealms } from "../war/realm/realms.js";
import { makeEnemy, reset } from "../war/realm/state.js";
import { warriorsOf } from "../war/realm/warriors.js";
import { man, soldiersOn } from "../war/siege/crew.js";
import { engineOf } from "../war/siege/engine.js";
import { setUp } from "../war/siege/kits.js";
import { SIEGE } from "../war/siege/types.js";
import { forgetDay } from "../war/tourney/ranking.js";
import { openBoard } from "../war/tourney/board.js";
import { abort, enlist, running } from "../war/tourney/tournament.js";
import { stage } from "./lib/boss.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown, storage } from "./lib/siedlung.js";

const Y = 120, Z = 300, say = (...x) => console.warn(`[KAW] Fort 2: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v))).join(" ")}`), wait = ticks => system.waitTicks(ticks);
const HOME = { x: 0.5, y: 120, z: 0.5 };
const there = (dimension, at) => {
  try {
    return !!dimension.getBlock(at);
  } catch {
    return false;
  }
};
async function until(ticks, done) {
  for (let i = 0; i <= ticks; i += 2) {
    if (done()) return i;
    await wait(2);
  }
  return undefined;
}
/** Alle gehen, bis das Land entladen ist – und einer kommt an diese Stelle zurück. */
async function away({ ok }, dimension, ground, me) {
  ground.drop();
  me.teleport(HOME);
  ok(await until(1600, () => !there(dimension, ground.at)) !== undefined, "das Land wird nicht entladen");
  await wait(40);
}
async function back({ ok }, dimension, ground, me, at = ground.at) {
  ground.claim();
  ok(await until(1000, () => there(dimension, ground.at)) !== undefined, "das Land kommt nicht wieder");
  me.teleport(at);
  await wait(200);
}
const tough = me => {
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  me.addEffect("slow_falling", 20000, { amplifier: 1, showParticles: false });
};

probe("Fort 2: Turnier und Katapult", async t => {
  const { ok, equal, player, dimension } = t, { me } = await player(), x = 8800, field = await stage(dimension, { x, y: Y, z: Z, size: 36 }), board = { x: x + 4, y: Y, z: Z };
  const riders = () => dimension.getEntities({ type: "kingdomsatwar:tourney_knight" }).length + dimension.getEntities({ type: HORSE }).length, engines = () => dimension.getEntities({ type: "kingdomsatwar:catapult" });
  const crew = () => engines().flatMap(one => (engineOf(one) ? soldiersOn(engineOf(one)) : []));
  try {
    tough(me);
    const tilt = BlockPermutation.resolve("kingdomsatwar:tilt", { "kaw:axis": "z" });
    for (let i = 0; i < 20; i++) dimension.setBlockPermutation({ x, y: Y, z: Z - 10 + i }, tilt);
    dimension.setBlockType(board, "kingdomsatwar:tourney_board");
    me.teleport({ x: x + 2.5, y: Y, z: Z - 13.5 });
    await wait(10);
    give(me, 60);
    forgetDay(me);
    const answer = enlist(dimension, board, me);
    if (!ok(answer.good, `melden: ${JSON.stringify(answer.text)}`)) return;
    ok(await until(400, () => running(dimension, board)?.phase === "ready") !== undefined, `der Ritter reitet nicht ein (${running(dimension, board)?.phase})`);
    equal(riders(), 2, "Ritter und Ross");
    const engine = setUp(dimension, { x: x + 20.5, y: Y, z: Z + 0.5 }, SIEGE.catapult, { owner: me.id }), knecht = raise(me, "engineer", dimension, { x: x + 18, y: Y, z: Z + 3 }).me;
    await wait(20);
    man(me, engineOf(engine));
    ok(await until(400, () => crew().length === 1) !== undefined, "niemand bemannt das Katapult");
    await away(t, dimension, field, me);
    ok(await until(500, () => !running(dimension, board)) !== undefined, "das Turnier läuft ohne ihn weiter");
    await back(t, dimension, field, me);
    say("nach der Rückkehr", { Ritter: riders(), Geräte: engines().length, Mannschaft: crew().length, Dienst: bodyOfMan(knecht)?.gun === engines()[0]?.id });
    equal([riders(), engines().length, crew().length, bodyOfMan(knecht)?.gun === engines()[0]?.id, dimension.getEntities({ families: ["kaw_soldier"] }).length], [0, 1, 1, true, 1], "nach der Rückkehr (Ritter und Ross, Geräte, Mannschaft, gehört dazu, Soldaten)");
    forgetDay(me);
    ok(enlist(dimension, board, me).good, "ein neues Turnier geht nicht");
    // das Fenster ist noch vom vorigen Turnier offen, und es hat schon ein neues begonnen: „Aufgeben“ gilt nur dem, für das es aufging
    const old = running(dimension, board);
    let asked = 0;
    decides(me, async ({ buttons }) => {
      if (asked++) return undefined;
      abort(old, "board");
      forgetDay(me);
      enlist(dimension, board, me);
      await wait(5);
      return buttons.findIndex(({ text }) => JSON.stringify(text).includes("tourney.leave"));
    });
    await openBoard(me, dimension, board);
    ok(running(dimension, board) && running(dimension, board) !== old, "ein altes Fenster beendet das neue Turnier");
  } finally {
    clearAnswers();
    dimension.setBlockType(board, "minecraft:air");
    await wait(10);
    menOf(me.id).forEach(dismiss);
    field.clean();
  }
}, { seconds: 200 });

probe("Fort 2: Heerhaufen", async t => {
  const { ok, equal, player, dimension } = t, { me } = await player(), x = 9200, field = await stage(dimension, { x, y: Y, z: Z, size: 56 }), realm = greatRealms()[1];
  tough(me);
  me.teleport({ x: x + 12.5, y: Y, z: Z + 0.5 });
  const town = newTown(me, dimension, { x, y: Y, z: Z }), chest = { x: x + 2, y: Y, z: Z }, here = () => warriorsOf(realm.id).length;
  storage(town, dimension, chest, [["bread", 10]]);
  const silver = () => {
    const box = dimension.getBlock(chest).getComponent("minecraft:inventory").container;       // (jedes Mal neu: Nach dem Entladen gilt der alte Griff nicht mehr)
    return Array.from({ length: box.size }, (_, i) => box.getItem(i)).reduce((sum, stack) => sum + (stack?.typeId === "kingdomsatwar:silver_coin" ? stack.amount : 0), 0) + count(me, "kingdomsatwar:silver_coin");
  };
  try {
    makeEnemy(realm.id, me.id);
    let raid = march(realm, me, town, { roles: ["footman", "footman", "footman"] });
    if (!ok(raid, "kein Sammelplatz")) return;
    await wait(60);
    equal(here(), 3, "sie sind da");
    // alle gehen, und erst nach einer Viertelstunde kommt jemand wieder: Der Haufen ist weitergezogen
    await away(t, dimension, field, me);
    equal(raids().length, 1, "solange ist nichts entschieden");
    raid.started -= 20000;
    await wait(60);
    equal(raids().length, 0, "nach zwölf Minuten zieht er weiter");
    await back(t, dimension, field, me, { x: x + 12.5, y: Y, z: Z + 0.5 });
    equal(here(), 0, "und seine Leute stehen nicht für immer dort");
    // diesmal kommt er nach einer Minute wieder und schlägt sie: eine Kriegskasse
    raid = march(realm, me, town, { roles: ["footman", "footman", "footman"] });
    await wait(60);
    await away(t, dimension, field, me);
    await back(t, dimension, field, me, { x: x + 12.5, y: Y, z: Z + 0.5 });
    equal([here(), raids().length, raid.dead], [3, 1, 0], "sie warten noch (Krieger, Züge, gefallen)");
    for (const f of warriorsOf(realm.id)) f.entity.kill();
    await wait(100);
    equal([silver(), raids().length, here()], [2 + 2 * raid.number, 0, 0], "geschlagen (Silber, Züge, Krieger)");
  } finally {
    raids().splice(0);
    for (const f of warriorsOf(realm.id)) f.entity.remove();
    endTown(town);
    reset(realm.id);
    if (!there(dimension, field.at)) await back(t, dimension, field, me);
    field.clean();
  }
}, { seconds: 300 });
