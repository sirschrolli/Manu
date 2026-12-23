// Zusätzliche Prüfungen für die Bosse der Welten: ein freier Kampf (der Boss wählt selbst, der Spieler hält still oder läuft im Kreis).
import { BlockVolume } from "@minecraft/server";
import { stage, steel } from "./boss.js";
import { summonBoss } from "../../boss/core/index.js";

/** Lässt ihn `seconds` lang frei kämpfen und schreibt auf, was er tat. `walk`: der Spieler läuft hin und her. */
export async function brawl({ ok, wait }, boss, me, act, body, { seconds = 20, home = boss.home, walk = true, least = 3 } = {}) {
  const used = new Map(), trail = [], begin = boss.data.hits ?? 0, begun = me.location;
  let last, still = 0, before = boss.pos, dealt = 0;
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
      if (Math.hypot(me.location.x - home.x, me.location.z - home.z) > boss.reach - 6 || Math.abs(me.location.y - home.y) > 10) me.teleport(begun);
      else if (walk) await act("walk", 0, i % 80 < 40 ? 1 : -1, 0.6);
    }
  }
  await act("stop");
  const hits = (boss.data.hits ?? 0) - begin;
  console.warn(`[KAW] ${boss.name} frei: ${[...used].map(([n, k]) => `${n}×${k}`).join(" ")} | ${hits} Treffer, ${Math.round(dealt)} Schaden | Weg ${trail.join(" ")}`);
  // (der Zufall darf ihn ein paarmal dasselbe tun lassen, nur nicht herumstehen)
  const often = [...used.values()].reduce((sum, n) => sum + n, 0);
  ok((used.size >= least || often >= least + 2) && hits > 0, `${boss.name}: kämpft nicht (${often} Einsätze von ${used.size} Künsten, ${hits} Treffer)`);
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
