// Niemand sieht zu, wie in den eigenen Welten etwas entsteht: Der Dunst endet vor dem, was noch nicht fertig ist, auch wenn jemand geradewegs darauf zuläuft.
// Und wer sich ankündigt (ein Rahmen, ein Schlüssel in der Hand), wartet kaum noch. (docs/abdeckung/gegenprobe_welten.md)
import { system, world } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { WORLDS } from "../../world/places.js";
import { nearest } from "../../world/plan.js";
import { foresee } from "../../worlds/arrive.js";
import { realmOf } from "../../worlds/realms.js";
import { clearing, raising } from "../../worlds/settle.js";
import { probe } from "../lib/probe.js";

/** So weit sieht er gerade (Blöcke): steht im Namen des Dunsts */
const sight = player => {
  const fog = player.fogSettings.getStack().find(f => f.includes("land_"));
  return fog ? Number(/_(\d+)$/.exec(fog)?.[1] ?? (fog.endsWith("_nah") ? 92 : 144)) : 999;
};
const gaps = [];
let last = 0;
system.runInterval(() => {
  const now = Date.now();
  if (last) gaps.push(now - last);
  last = now;
}, 1);
const pace = () => {
  const n = gaps.length, late = gaps.filter(v => v > 55).length, most = Math.max(0, ...gaps);
  gaps.length = 0;
  return `${(100 * late / Math.max(1, n)).toFixed(0)} % spät, längster ${most} ms`;
};

probe("Vorausdenken", async ({ ok, player, wait, at }) => {
  const { me } = await player({ mode: "Survival" });
  await wait(100);
  pace();
  await wait(200);
  console.warn(`[KAW] Ruhe in der Oberwelt: ${pace()}`);
  for (const [name, x] of [["fae", 3000], ["urmeer", 3000], ["shadow", -3000], ["void", -3000]]) {
    foresee(name, { x, z: 1000 });
    pace();
    await wait(400);
    const quiet = pace(), from = system.currentTick;
    await ask("travel", { player: me, to: realmOf(name).id, at: { x, y: 90, z: 1000 } });
    const took = (system.currentTick - from) / 20;
    console.warn(`[KAW] ${name}: zwanzig Sekunden angekündigt (${quiet}), Reise ${took.toFixed(1)} s, Sicht bei der Ankunft ${sight(me)}`);
    ok(took < 8, `${name}: Reise trotz Ankündigung ${took.toFixed(1)} s`);
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { dimension: world.getDimension("overworld") });
    await wait(60);
  }
}, { seconds: 260 });

probe("Nebel vor dem Unfertigen", async ({ ok, player, wait }) => {
  const { me } = await player({ mode: "Creative" });
  await wait(100);
  for (const [name, kind] of [["urmeer", "kraken_maw"], ["shadow", "soul_pen"], ["void", "world_archive"]]) {
    const id = WORLDS[name], realm = realmOf(name), place = await nearest(kind, id, { x: 0, y: 80, z: 0 });
    if (!ok(place, `${kind}: nicht vorgemerkt`)) continue;
    await ask("travel", { player: me, to: id, at: { x: place.x + 170, y: 90, z: place.z } });
    const from = system.currentTick, first = sight(me);
    let { x, z } = me.location, stood, seen = 0, dense = 0, near = 999, clear;
    for (let t = 0; t < 1600 && !(stood && t > 560); t += 10) {
      const site = await nearest(kind, id, { x: place.x, y: 80, z: place.z }), b = site.box, d = Math.hypot(Math.max(b.x0 - x, 0, x - b.x1), Math.max(b.z0 - z, 0, z - b.z1)), far = sight(me);
      if (site.standing) stood ??= (system.currentTick - from) / 20;
      else {
        near = Math.min(near, d);
        if (far > Math.max(24, d)) seen++;
      }
      if (far > Math.max(24, clearing(realm, x, z, 144) + 24)) seen++;
      if (far <= 48) dense++;
      if (far >= 92) clear ??= (system.currentTick - from) / 20;
      // zwanzig Sekunden lang sieht er sich um, dann läuft er los
      if (t > 400 && d > 6) {
        const len = Math.hypot(place.x - x, place.z - z) || 1;
        x += (place.x - x) / len * 2.8;
        z += (place.z - z) / len * 2.8;
      }
      me.teleport({ x, y: 150, z });
      await wait(10);
    }
    console.warn(`[KAW] ${kind}: Sicht bei der Ankunft ${first}, frei (92 Blöcke) nach ${clear ?? "nie"} s, steht nach ${stood ?? "nie"} s, ${dense / 2} s dichter Nebel, Unfertiges gesehen ${seen}, so nah dran, als es noch entstand: ${near.toFixed(0)}; ${pace()}`);
    ok(stood !== undefined, `${kind}: steht nach anderthalb Minuten nicht`);
    ok(!seen, `${kind}: ${seen}-mal war etwas Unfertiges zu sehen`);
  }
}, { seconds: 330 });

probe("Reise, während drüben gebaut wird", async ({ ok, player, wait }) => {
  const { me } = await player({ mode: "Creative" }), place = await nearest("sea_village", WORLDS.urmeer, { x: 0, y: 80, z: 0 });
  if (!ok(place, "sea_village: nicht vorgemerkt")) return;
  await ask("travel", { player: me, to: WORLDS.urmeer, at: { x: place.x + 150, y: 90, z: place.z } });
  // sobald ringsum nur noch das Bauwerk fehlt, geht er in eine andere Welt
  let site;
  for (let i = 0; i < 80; i++) {
    site = await nearest("sea_village", WORLDS.urmeer, { x: place.x, y: 80, z: place.z });
    if (site.standing || raising()) break;
    await wait(10);
  }
  const at = raising(), from = system.currentTick;
  await ask("travel", { player: me, to: WORLDS.void, at: { x: -2600, y: 90, z: 2600 } });
  const took = (system.currentTick - from) / 20;
  console.warn(`[KAW] Während ${at ?? "nichts"} entsteht: Reise ${took.toFixed(1)} s, danach entsteht ${raising() ?? "nichts"}`);
  // (stand es schon, ehe er abreiste, hat die Probe nichts zu messen: Das ist kein Fehler)
  if (!at) return;
  ok(took < 25, `Reise ${took.toFixed(1)} s, während drüben gebaut wird`);
}, { seconds: 160 });
