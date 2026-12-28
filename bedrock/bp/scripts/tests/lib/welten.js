// Zusätzliche Prüfungen für die Bosse der Welten: ein freier Kampf (der Boss wählt selbst, der Spieler hält still oder läuft im Kreis).
import { BlockVolume, world } from "@minecraft/server";
import { stage, steel } from "./boss.js";
import { outcast } from "./heimkehr.js";
import { allBosses, arenaWorld, bossIn, endArena, fightAt, groundY, summonBoss } from "../../boss/core/index.js";
import { phaseOf, rouseLair } from "../../boss/welten/lairs.js";
import { ask } from "../../core/bus.js";
import { placesNear, WORLDS } from "../../world/places.js";
import { nearest, prepareUnique, realize } from "../../world/plan.js";

/** Lässt ihn `seconds` lang frei kämpfen und schreibt auf, was er tat. `walk`: der Spieler läuft hin und her. */
export async function brawl({ ok, wait }, boss, me, act, body, { seconds = 20, home = boss.home, walk = true, least = 3 } = {}) {
  const used = new Map(), trail = [], begin = boss.data.hits ?? 0, off = l => Math.hypot(l.x - home.x, l.z - home.z) > boss.reach - 6 || Math.abs(l.y - home.y) > 10;
  let last, still = 0, before = boss.pos, dealt = 0, begun = me.location;
  // (wer in der Runde davor von der Bühne fiel, beginnt wieder oben – sonst holte ihn jeder Rücksetzer nach unten)
  if (off(begun)) me.teleport((begun = { x: home.x + 8, y: groundY(boss.dimension, { x: home.x + 8, y: home.y + 2, z: home.z }, 1, 8) ?? home.y, z: home.z }));
  boss.idle = 5;
  for (let i = 0; i < seconds * 10 && boss.valid; i++) {
    await wait(2);
    if (!boss.valid) break;
    if (boss.attack && boss.attack !== last) used.set(boss.attack.name, (used.get(boss.attack.name) ?? 0) + 1);
    last = boss.attack;
    if (i % 20 === 19) {
      dealt += body.take().reduce((sum, v) => sum + v, 0);
      body.heal();
      trail.push([boss.pos.x - home.x, boss.pos.y - home.y, boss.pos.z - home.z].map(Math.round).join("/") + (boss.flying ? "L" : ""));
      const d = Math.hypot(me.location.x - boss.pos.x, me.location.z - boss.pos.z);
      if (!boss.attack && Math.hypot(boss.pos.x - before.x, boss.pos.z - before.z) < 0.4 && d > boss.body.width * 0.5 + 6) still++;
      before = boss.pos;
      if (off(me.location)) me.teleport(begun);
      else if (walk) await act("walk", 0, i % 80 < 40 ? 1 : -1, 0.6);
    }
  }
  await act("stop");
  const hits = (boss.data.hits ?? 0) - begin;
  console.warn(`[KAW] ${boss.name} frei: ${[...used].map(([n, k]) => `${n}×${k}`).join(" ")} | ${hits} Treffer, ${Math.round(dealt)} Schaden | Weg ${trail.join(" ")}`);
  // (der Zufall darf ihn ein paarmal dasselbe tun lassen, nur nicht herumstehen; `hits` zählt nur, was er selbst austeilt – seine Diener und Geschosse stehen im Schaden)
  const often = [...used.values()].reduce((sum, n) => sum + n, 0);
  ok((used.size >= least || often >= least + 2) && hits + dealt > 0, `${boss.name}: kämpft nicht (${often} Einsätze von ${used.size} Künsten, ${hits} Treffer, ${Math.round(dealt)} Schaden)`);
  ok(still < 3, `${boss.name}: steht herum (${still}-mal)`);
  return used;
}

/** Ein Platz zum freien Kämpfen, wahlweise `water` Blöcke tief unter Wasser: { place, boss, me, act, body }. */
export async function field(t, id, { x = 700, y = 120, z = 0, size = 36, water = 0, floor, away = 8, awaken = true, tall = water } = {}) {
  const place = await stage(t.dimension, { x, y, z, size, floor }), { at } = place;
  if (water) {
    t.dimension.fillBlocks(new BlockVolume({ x: x - size, y, z: z - size }, { x: x + size, y: y + water - 1, z: z + size }), "minecraft:water");
    // ein Rand, damit es nicht ausläuft
    for (const [a, b, c, d] of [[-size - 1, -size - 1, -size - 1, size + 1], [size + 1, -size - 1, size + 1, size + 1], [-size, -size - 1, size, -size - 1], [-size, size + 1, size, size + 1]]) {
      t.dimension.fillBlocks(new BlockVolume({ x: x + a, y, z: z + b }, { x: x + c, y: y + tall, z: z + d }), "minecraft:glass");
    }
  }
  const { me, act } = await t.player({ at: { x: at.x + away, y, z: at.z } }), body = steel(me);
  body.heal();
  const boss = id && summonBoss(id, t.dimension, at, { home: at, awaken });
  for (let i = 0; boss && awaken && i < 80 && !boss.fighting; i++) await t.wait(5);
  const clean = place.clean;
  place.clean = () => {
    if (water) for (let h = 0; h <= tall; h += 4) t.dimension.fillBlocks(new BlockVolume({ x: x - size - 1, y: y + h, z: z - size - 1 }, { x: x + size + 1, y: y + Math.min(tall, h + 3), z: z + size + 1 }), "minecraft:air");
    clean();
  };
  return { place, at, boss, me, act, body };
}

// ------------------------------------------------------------------------------------------------------------ Echte Bauwerke
const OWN = "kingdomsatwar:";
/** Reist zum nächsten Bauwerk dieser Art, wartet, bis es steht, und sucht den Block seines Horts. */
async function journey({ ok, player, wait }, { realm, kind, core }) {
  const id = WORLDS[realm], { me } = await player({ mode: "Creative" }), body = steel(me);
  await wait(40);
  // (In einer neuen Welt sucht der Bauhof erst minutenlang die einmaligen Orte, vorher baut er nichts: hier geschieht das gleich)
  await prepareUnique();
  let place;
  for (let i = 0; i < 60 && !place; i++) {
    place = await nearest(kind, world.getDimension(id), { x: 0, y: 80, z: 0 });
    if (!place) await wait(20);
  }
  if (!ok(place, `${kind}: nicht zu finden`)) return undefined;
  const goal = { x: place.x + 30, y: realm === "overworld" ? 200 : 90, z: place.z + 30 }, here = () => placesNear(id, { x: place.x, z: place.z }, 400, kind)[0];
  if (/overworld|nether|end/.test(realm)) me.teleport(goal, { dimension: world.getDimension(id) });
  else await ask("travel", { player: me, to: id, at: goal });
  // (was der Weltgenerator setzt, meldet sich, sobald sein Land da ist. Ein wirklicher Spieler lädt es beim Hingehen, ein Probenspieler nicht)
  if (place.entry.g) await realize(place);
  for (let i = 0; i < 120 && !(here()?.entry.s >= 2); i++) await wait(20);
  const built = here(), box = built?.box;
  if (!ok(built?.entry.s >= 2, `${kind}: steht nach zwei Minuten nicht (${JSON.stringify(place.entry)})`)) return undefined;
  const { dimension } = me, area = `kaw_ort_${kind}`, middle = built.marks(core)[0] ?? { x: (box.x0 + box.x1) / 2, z: (box.z0 + box.z1) / 2 };
  dimension.runCommand(`tickingarea add circle ${Math.floor(middle.x)} 0 ${Math.floor(middle.z)} 4 ${area} true`);      // (ein Probenspieler lädt nichts nach)
  const home = () => void dimension.runCommand(`tickingarea remove ${area}`);
  let found = built.marks(core)[0];
  for (let i = 0; i < 30 && !found; i++) {
    await wait(10);
    for (let y = box.y0 ?? 0; y < (box.y1 ?? 200) && !found; y += 16) {
      try {
        found = [...dimension.getBlocks(new BlockVolume({ x: box.x0, y, z: box.z0 }, { x: box.x1, y: y + 15, z: box.z1 }), { includeTypes: [OWN + core] }, true).getBlockLocationIterator()][0];
      } catch {
        // noch nicht geladen
      }
    }
  }
  if (ok(found, `${kind}: ${core} fehlt im Bauwerk`)) return { me, body, dimension, mark: { x: Math.floor(found.x), y: Math.floor(found.y), z: Math.floor(found.z) }, home };
  home();
  return undefined;
}

/**
 * Ein Hort in seinem echten Bauwerk: hinreisen, es entsteht, der Hort liegt richtig, der Boss erwacht (in seiner Kampfwelt, wo er eine hat), er kämpft, und wer
 * verliert, steht wieder am Hort. `step`: von hier aus weckt ihn der Spieler (Blöcke vom Block des Horts), `floats`: er schwebt, unter ihm muss kein Boden sein.
 * `extra(t, { foe, me, body })`: was nach dem freien Kampf noch zu sehen ist.
 */
export async function site(t, boss, { realm, kind, core: name, step = [3, 1, 3], floats = false, seconds = 14, extra }) {
  const { ok, wait } = t, trip = await journey(t, { realm, kind, core: name });
  if (!trip) return;
  const { me, body, dimension, mark } = trip, core = () => dimension.getBlock(mark), id = `${dimension.id}|${mark.x},${mark.y},${mark.z}`;
  for (let i = 0; i < 60 && core()?.typeId !== OWN + name; i++) await wait(5);
  if (!ok(core()?.typeId === OWN + name, `${name}: dort steht ${core()?.typeId}`)) return trip.home();
  me.teleport({ x: mark.x + 0.5 + step[0], y: mark.y + step[1], z: mark.z + 0.5 + step[2] });
  me.setGameMode("Survival");
  body.heal();
  await wait(10);
  if (!fightAt(id) && !allBosses().some(b => b.lair === id && b.state !== "sleep")) await rouseLair(core(), me);
  let fight, foe;
  for (let i = 0; i < 120 && !foe?.fighting; i++) {
    await wait(5);
    if (i % 4 === 0) body.heal();
    fight = fightAt(id);
    foe = fight ? bossIn(fight) : allBosses().find(b => b.lair === id);
  }
  if (!ok(foe?.fighting, `${boss}: erwacht nicht (${foe?.state}, Kampf ${!!fight}, Hort ${phaseOf(core())}, Spieler in ${me.dimension.id})`)) {
    if (fight) await endArena(fight, false);
    return trip.home();
  }
  ok(foe.id === OWN + boss && foe.dimension.id === me.dimension.id && (!fight || arenaWorld(me.dimension)), `${boss}: ${foe.id} in ${foe.dimension.id}, Spieler in ${me.dimension.id}`);
  // Er steht frei, sein Heim hat Boden, und der Spieler kommt zu ihm
  const far = Math.hypot(me.location.x - foe.home.x, me.location.z - foe.home.z), floor = groundY(foe.dimension, { ...foe.home, y: foe.home.y + 1 }, 2, 8), inside = foe.dimension.getBlock(foe.center);
  ok(far < 42 && Math.abs(me.location.y - foe.home.y) < 14, `${boss}: der Spieler steht ${far.toFixed(0)} Blöcke neben und ${(me.location.y - foe.home.y).toFixed(0)} über seinem Platz`);
  ok(floats || floor !== undefined, `${boss}: kein Boden unter seinem Platz`);
  ok(!inside || inside.isAir || inside.isLiquid || !/stone|deepslate|basalt|marble|netherrack|dirt|soul|sand|gravel|nylium|log|brick/.test(inside.typeId), `${boss}: steckt in ${inside?.typeId}`);
  console.warn(`[KAW] ${kind}: ${boss} kämpft in ${foe.dimension.id.replace(OWN, "")}, Boden ${floor === undefined ? "keiner" : (floor - foe.home.y).toFixed(1)}, Spieler ${far.toFixed(0)} entfernt, dort ${inside?.typeId}`);
  await brawl(t, foe, me, async () => {}, body, { seconds, walk: false, least: 2 });
  if (foe.valid && foe.fighting) await extra?.(t, { foe, me, body });
  // … und wer ins Bodenlose stürzt, steht gleich wieder an seinem Platz (boss/core/home.js)
  for (let i = 0; i < 80 && foe.valid && (foe.scene || foe.transition > 0); i++) await wait(5);
  if (foe.valid && foe.fighting) {
    const spot = me.location;
    await outcast(t, [foe], { down: 60 }, { each: () => (body.heal(), Math.abs(me.location.y - spot.y) > 6 && me.teleport(spot)) });
  }
  // verloren: zurück zum Hort, und der ruht wieder
  if (fight) await endArena(fight, false);
  else foe.leave();
  await wait(20);
  ok(me.dimension.id === dimension.id, `${boss}: der Spieler kehrt nicht zurück (${me.dimension.id})`);
  for (const b of allBosses()) if (b.lair === id) b.leave();
  me.setGameMode("Creative");
  trip.home();
}
