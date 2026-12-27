// Künste, denen man in Java nicht entkommt, entkommt man auch hier nicht (Abgleich vom 26.12.): Druckwellen trifft kein Sprung ab, das Eisgefängnis läuft jedem nach, der
// Kettenblitz geht durch Fels, der Blitz des Magiers trifft den Laufenden, der Leerwandlerkönig steht, wo man jetzt ist. Dazu: wie sehr Kälte bremst und zehrt.
import { system } from "@minecraft/server";
import { AFFLICT, shockwave } from "../boss/core/index.js";
import { chill, coldness } from "../mobs/frost.js";
import { flat } from "../core/vec.js";
import { steel } from "./lib/boss.js";
import { field } from "./lib/welten.js";
import { probe } from "./lib/probe.js";

/** Alles steht still, der Spieler heil auf seinem Platz. */
async function calm(t, { boss, me, body, act, at }, far) {
  if (boss.attack) boss.endAttack();
  boss.idle = 1e6;
  boss.fury?.hold(1e6);
  boss.jobs = [];
  boss.data.hazard = 1e6;
  boss.modeTicks = 0;                                                      // (sonst hebt ein Drache nach einer halben Minute ab)
  boss.setMode(boss.still);
  boss.place(at, -90);
  await act("stop");
  me.clearVelocity();
  me.teleport({ x: at.x + far, y: at.y, z: at.z });
  for (let i = 0; i < 40 && !(me.isOnGround && i > 5); i++) await t.wait(1);
  boss.place(at, -90);                                                     // (inzwischen ging er ein paar Schritte auf ihn zu)
  body.heal();
  body.take();
}

probe("bosse_wie_java_drachen", async t => {
  const { ok, equal, wait, dimension } = t;
  await Promise.all([
    (async () => {
      const f = await field(t, "kingdomsatwar:earth_dragon_boss", { x: 5200, y: 200, size: 30, away: 9 }), { boss, me, act, body, at } = f;
      // Stampfen, neun Blöcke von der Mitte: im Stehen und mitten im Sprung
      const hits = [];
      for (const jump of [false, true]) {
        await calm(t, f, 9);
        if (jump) act("jump"), await wait(5);
        shockwave(boss, { ...at }, 10, 10);
        await wait(10);
        hits.push(body.take().map(v => Math.round(v * 100) / 100));
      }
      const [stands, jumps] = hits;
      ok(stands.length === 1 && jumps.length === 1 && Math.abs(stands[0] - jumps[0]) < stands[0] * 0.06, `Druckwelle: stehend ${stands}, im Sprung ${jumps}`);
      await calm(t, f, 11);
      shockwave(boss, { ...at }, 10, 10);
      await wait(10);
      equal(body.take(), [], "außerhalb trifft sie niemanden");
      f.place.clean();
    })(),
    (async () => {
      const f = await field(t, "kingdomsatwar:ice_dragon_boss", { x: 5200, y: 200, z: 300, size: 34, away: 9 }), { boss, me, act, body, at } = f;
      // Eisgefängnis gegen einen, der davonläuft
      await calm(t, f, 9);
      act("move", 0, 1, 1);
      boss.force("ice_prison", me);
      for (let i = 0; i < 45 && boss.t < 33; i++) await wait(1);
      await act("stop");
      const l = me.location, ice = [[1, 0], [-1, 0], [0, 1], [0, -1]].filter(([x, z]) => dimension.getBlock({ x: l.x + x, y: l.y + 0.1, z: l.z + z })?.typeId === "minecraft:packed_ice").length;
      ok(ice === 4 && flat(l, { x: at.x + 9, z: at.z }) > 3 && body.ills().includes("slowness"), `Eisgefängnis: ${ice} von vier Seiten zu, ${flat(l, { x: at.x + 9, z: at.z }).toFixed(1)} Blöcke gelaufen, ${body.ills()}`);
      const hurts = body.take();
      ok(hurts.every(v => v <= 1.01), `das Gefängnis selbst verletzt nicht, nur seine Kälte: ${hurts}`);
      await wait(90);
      // Eiswirbel: Er beginnt auf dem Ziel
      await calm(t, f, 11);
      boss.force("frost_spin", me);
      let first;
      for (let i = 0; i < 40 && first === undefined; i++) {
        await wait(1);
        if (body.take().length) first = boss.t;
      }
      ok(first <= 20, `Eiswirbel trifft den Stehenden erst in Tick ${first} (${boss.attack?.name} ${boss.t}, Abstand ${flat(me.location, boss.pos).toFixed(1)}, ${boss.mode})`);
      f.place.clean();
    })(),
    (async () => {
      const f = await field(t, "kingdomsatwar:lightning_dragon_boss", { x: 5200, y: 200, z: 600, size: 30, away: 14 }), { boss, me, body, at } = f;
      await calm(t, f, 14);
      const [x, y, z] = [Math.floor(at.x) + 12, at.y, Math.floor(at.z)];
      dimension.runCommand(`fill ${x} ${y} ${z - 4} ${x} ${y + 12} ${z + 4} stone`);
      await wait(2);
      boss.force("chain_lightning", me);
      await wait(34);
      ok(body.take().length > 0, "der Kettenblitz bleibt an der Mauer hängen");
      f.place.clean();
    })(),
    (async () => {
      // Der Biss eines Drachen, der den Kopf hoch trägt: über den am Boden hinweg, nicht über den, der vier Blöcke höher steht
      const f = await field(t, "kingdomsatwar:fire_dragon_boss", { x: 5200, y: 200, z: 900, size: 30, away: 12 }), { boss, me, body } = f, bitten = [], seen = [];
      for (const [high, back] of [[0], [4], [4, 173]]) {
        // (Anderthalb Blöcke vor dem Maul, das im Biss dreizehn weit reicht. Genau darunter fände der Kopf keine Richtung: Er zielt wie in Java vom Maul aus und dreht sich dann weg)
        await calm(t, f, 14);
        const l = me.location, [x, y, z] = [l.x, l.y, l.z].map(Math.floor), pillar = block => dimension.runCommand(`fill ${x} ${y} ${z} ${x} ${y + high - 1} ${z} ${block}`);
        if (high) {
          pillar("stone");
          me.teleport({ x: x + 0.5, y: y + high, z: z + 0.5 });
          await wait(6);
        }
        boss.place(f.at, -90);
        // (Eben noch blickte er in die andere Richtung, wie nach einem Sprung. Bis zum 27.12. blieb der Kopf dann für immer hinten, und kein Biss traf mehr)
        if (back) boss.head = boss.yaw + back;
        boss.force("bite", me);
        await wait(12);
        const off = p => p && ["x", "y", "z"].map(a => Math.round((p[a] - f.at[a]) * 10) / 10);
        seen.push([boss.attack?.name, boss.t, Math.round(boss.yaw), Math.round(boss.head), off(boss.pos), off(boss.mouth), off(me.location), boss.target?.id === me.id || off(boss.target?.location)]);
        await wait(8);
        bitten.push(body.take().length);
        if (high) pillar("air");
      }
      equal(bitten, [0, 1, 1], `Biss: am Boden, vier Blöcke höher, dort mit dem Kopf im Nacken (${JSON.stringify(seen)})`);
      f.place.clean();
    })(),
    (async () => {
      // Annis Gummiband: Jeder Sprung mehr (Fehlermodus, Anni 2.0) dauert acht Ticks, dann erst fällt der Hieb
      const f = await field(t, "kingdomsatwar:anni_troll", { x: 5200, y: 200, z: 1200, size: 30, away: 9 }), { boss, me, body } = f, struck = [];
      for (const keep of [undefined, { crashed: 1 }, { crashed: 1, v2: 1 }]) {
        await calm(t, f, 9);
        boss.data.keep = keep;
        boss.force("rubberband", me);
        let at;
        for (let i = 0; i < 60 && at === undefined; i++) {
          await wait(1);
          if (body.take().length) at = boss.t;
        }
        struck.push(at);
      }
      equal([struck[1] - struck[0], struck[2] - struck[1]], [8, 8], `Gummiband trifft in den Ticks ${struck}`);
      f.place.clean();
    })(),
  ]);
}, { seconds: 90 });

probe("bosse_wie_java_magier", async t => {
  const { ok, equal, wait } = t;
  await Promise.all([
    (async () => {
      const f = await field(t, "kingdomsatwar:lightning_mage", { x: 5600, y: 200, size: 30, away: 9 }), { boss, me, act, body } = f;
      await calm(t, f, 9);
      act("move", 0, 1, 1);
      boss.force("spell", me);
      await wait(22);
      await act("stop");
      ok(body.take().length > 0, "wer läuft, entgeht Fulgors Blitz");
      f.place.clean();
    })(),
    (async () => {
      const f = await field(t, "kingdomsatwar:phasmor", { x: 5600, y: 200, z: 300, size: 26, away: 8 }), { boss, me, act, body } = f, struck = {};
      for (const [name, ticks] of [["blink", 26], ["storm", 74]]) {
        await calm(t, f, 6);
        boss.phase = 2;
        act("move", 0, 1, 0.6);
        boss.force(name, me);
        for (let i = 0; i < ticks; i++) {
          if (i % 20 === 10) act("move", 0, i % 40 === 10 ? -1 : 1, 0.6);
          await wait(1);
        }
        await act("stop");
        struck[name] = body.take().length;
      }
      ok(struck.blink >= 1 && struck.storm >= 2, `Phasmor trifft den, der geht, mit dem Sprung ${struck.blink}-mal, im Sturm ${struck.storm}-mal von fünf`);
      f.place.clean();
    })(),
  ]);
  // Kälte: durchgefroren kostet einen Spieler die Hälfte seines Tempos, „Langsam III“ kommt dazu (zusammen Stufe fünf); alle zwei Sekunden ein halbes Herz
  const { me } = await t.player({ name: "Frostbeule" }), body = steel(me), began = system.currentTick, levels = [];
  await wait(10);
  body.heal();
  body.take();
  AFFLICT.freeze(me, 3);
  equal([me.getEffect("slowness")?.amplifier, Math.round(coldness(me) * 140)], [2, 260], "erstarrt: Langsam III und durchgefroren");
  for (let i = 0; i < 16; i++) {
    await wait(10);
    levels.push(me.getEffect("slowness")?.amplifier ?? -1);
  }
  const most = Math.max(...levels), lost = body.take();
  console.warn(`[KAW] MESSUNG Kälte: Stufen alle zehn Ticks ${levels}, Schaden ${JSON.stringify(lost)} in ${system.currentTick - began} Ticks`);
  equal([most, levels.at(-1)], [4, -1], "beides zusammen bremst auf ein Viertel, danach taut er ab");
  ok(lost.length >= 1 && lost.length <= 2 && lost.every(v => v === 1), `Kälte kostet ${lost} Leben`);
  // Ein fremdes „Langsam“ bleibt, was es war, auch wenn die Kälte gerade ebenso bremst; und wer Feuer fängt, ist aufgetaut
  body.heal();
  chill(me, 126);
  await wait(12);
  const own = me.getEffect("slowness")?.amplifier;
  me.addEffect("slowness", 200, { amplifier: own ?? 2, showParticles: false });
  while (coldness(me) > 0) await wait(5);
  await wait(2);
  equal(me.getEffect("slowness")?.amplifier, own, "das fremde „Langsam“ überdauert die Kälte");
  AFFLICT.freeze(me, 3);
  me.setOnFire(3, true);
  await wait(12);
  equal(coldness(me), 0, "wer brennt, friert nicht");
  body.heal();
}, { seconds: 60 });
