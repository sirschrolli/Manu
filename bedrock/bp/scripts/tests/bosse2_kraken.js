// Der Kraken auf dem Prüfstand; danach frei im Wasser, Befreiung aus dem Würgegriff, Arme abschlagen – und das Herz des Schlunds tief unter ihm.
import { probe } from "./lib/probe.js";
import { stage, steel, trial } from "./lib/boss.js";
import { brawl } from "./lib/welten.js";
import { ask, on } from "../core/bus.js";
import { flat } from "../core/vec.js";
import { allBosses, summonBoss } from "../boss/core/index.js";
import { phaseOf, rouseLair } from "../boss/welten/lairs.js";
import { propsOf } from "../boss/welten/props.js";
import { withLoaded } from "../world/load.js";
import { placesNear, WORLDS } from "../world/places.js";
import { nearest } from "../world/plan.js";

const ID = "kingdomsatwar:kraken";
const asleep = [];
on("boss_asleep", ({ lair }) => asleep.push(lair));

probe("kraken", async t => {
  let arms = 0, deep = 0;
  await trial(t, ID, { x: 500, size: 44, spots: { slam: 12, sweep: 11, grab: 13, ink: 12, whirl: 10, call: 12, wave: 14, charge: 14, breach: 8, geyser: 12, cage: 12 }, linger: { ink: 40, wave: 30, default: 30 },
    prepare(boss, me, name) {
      if (name === "cage") boss.after(20, () => (arms = propsOf(boss, "arm").length));
      if (name === "breach") boss.after(40, () => (deep = boss.home.y - boss.pos.y));
    } });
  t.ok(arms === 7, `Tentakelkäfig: ${arms} Arme`);
  t.ok(deep > 17, `taucht nur ${deep.toFixed(1)} Blöcke ab`);
  t.ok(!t.dimension.getEntities({ families: ["kaw_prop"], location: { x: 500, y: 120, z: 0 }, maxDistance: 100 }).length, "Arme bleiben zurück");
}, { seconds: 200 });

/** Ein See, darin er; der Spieler steht auf einem Floß. */
async function lake(t, x) {
  const place = await stage(t.dimension, { x, size: 42, water: { radius: 34, depth: 4 } }), home = { x: x + 0.5, y: 119, z: 0.5 };
  for (const [a, b] of [[-1, -1], [0, -1], [1, -1], [-1, 0], [0, 0], [1, 0], [-1, 1], [0, 1], [1, 1]]) t.dimension.getBlock({ x: x + 13 + a, y: 118, z: b }).setType("minecraft:oak_planks");
  const { me, act } = await t.player({ at: { x: x + 13.5, y: 119, z: 0.5 } }), body = steel(me);
  body.heal();
  const boss = summonBoss(ID, t.dimension, home, { home, awaken: true });
  let up = 0;
  for (let i = 0; i < 60 && !boss.fighting; i++) {
    if (i === 1) up = home.y - boss.pos.y;
    await t.wait(5);
  }
  return { place, home, me, act, body, boss, up };
}

probe("kraken_frei", async t => {
  const { ok, wait } = t, { place, home, me, act, body, boss, up } = await lake(t, 900);
  ok(up > 12 && boss.fighting && Math.abs(boss.pos.y - home.y) < 0.6, `steigt nicht empor (anfangs ${up.toFixed(1)} tief, dann ${(boss.pos.y - home.y).toFixed(1)})`);
  // Er schwimmt: träge, in seinem Becken, immer auf der Höhe des Wassers
  let way = 0, last = boss.pos, far = 0, off = 0;
  const watch = setTicks => boss.during(setTicks, () => {
    way += Math.min(3, flat(boss.pos, last));
    far = Math.max(far, flat(boss.pos, home));
    if (!boss.attack) off = Math.max(off, Math.abs(boss.pos.y - home.y));
    last = boss.pos;
  });
  boss.idle = 1e6;
  boss.fury.hold(1e6);
  watch(160);
  await wait(162);
  ok(way > 8 && way < 40, `schwimmt ${way.toFixed(1)} Blöcke in acht Sekunden`);
  boss.fury.held = 0;
  watch(700);
  await brawl(t, boss, me, act, body, { seconds: 35, walk: false, home, least: 3 });
  ok(far < 19.5 && off < 1.5, `verlässt sein Becken (${far.toFixed(1)} von der Mitte, ${off.toFixed(1)} neben dem Wasserspiegel)`);
  // in der Raserei: Flutwelle, sieben Arme …
  boss.phase = 3;
  await brawl(t, boss, me, act, body, { seconds: 30, walk: false, home, least: 3 });
  boss.leave();
  await wait(4);
  place.clean();
}, { seconds: 140 });

probe("kraken_griff", async t => {
  const { ok, wait } = t, { place, home, me, body, boss } = await lake(t, 1200);
  const calm = async (yaw = -90) => {
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.fury.hold(1e6);
    boss.place(home, yaw);
    me.teleport({ x: home.x + 13, y: 119, z: 0.5 });
    await wait(6);
    body.heal();
    body.take();
  };
  const until = async (test, ticks = 160) => {
    for (let i = 0; i < ticks && !test(); i++) await wait(1);
    return test();
  };
  // Würgegriff: gepackt und herangezogen – ein harter Schlag befreit
  await calm();
  boss.force("grab", me);
  ok(await until(() => boss.run.victim), "packt nicht zu");
  await wait(26);
  const near = flat(me.location, boss.pos);
  boss.entity.applyDamage(30, { cause: "entityAttack", damagingEntity: me });
  ok(near < 10.5, `zieht ihn nicht heran (${near.toFixed(1)})`);
  ok(await until(() => !boss.attack, 12), `lässt nicht los (${boss.run.hurt})`);
  // ohne Hilfe beißt er zu
  await calm();
  boss.force("grab", me);
  await until(() => !boss.attack);
  const bites = body.take();
  ok(bites.length >= 4 && Math.max(...bites) > 12, `beißt nicht zu (${bites.map(v => v.toFixed(1))})`);
  // Tentakelkäfig: ein leichter Schlag tut nichts, ein harter trennt den Arm ab, und der Kraken spürt die Hälfte
  await calm();
  boss.force("cage", me);
  await until(() => propsOf(boss, "arm").length === 7, 30);
  await wait(10);
  const arms = propsOf(boss, "arm"), before = boss.health.currentValue;
  arms[0].entity.applyDamage(4, { cause: "entityAttack", damagingEntity: me });
  await wait(3);
  const light = boss.health.currentValue;
  arms[1].entity.applyDamage(20, { cause: "entityAttack", damagingEntity: me });
  await wait(3);
  ok(!arms[0].cut && light === before && arms[1].cut && boss.health.currentValue < before, `Arme: ${arms.map(p => !!p.cut)}, Leben ${before} -> ${light} -> ${boss.health.currentValue}`);
  await wait(16);
  ok(!arms[1].valid && arms[0].valid, "der abgeschlagene Arm versinkt nicht");
  await until(() => !boss.attack);
  ok(!propsOf(boss, "arm").length, "die Arme versinken nicht");
  // Unten trifft ihn nichts
  await calm();
  boss.force("breach", me);
  await until(() => boss.data.sink === 1, 40);
  const whole = boss.health.currentValue;
  boss.entity.applyDamage(50, { cause: "entityAttack", damagingEntity: me });
  await wait(2);
  ok(boss.health.currentValue === whole, "wird in der Tiefe verletzt");
  await until(() => !boss.attack);
  ok(Math.abs(boss.pos.y - home.y) < 0.6, `taucht nicht wieder auf (${(boss.pos.y - home.y).toFixed(1)})`);
  boss.leave();
  await wait(4);
  // aus dem Ei, auf dem Grund des Sees: Er steigt an der Oberfläche empor
  const egg = t.dimension.spawnEntity(ID, { x: home.x - 6, y: 116, z: 0.5 });
  await wait(6);
  const hatched = allBosses().find(b => b.entity.id === egg.id);
  ok(hatched?.state === "awakening" && hatched.home.y === home.y, `aus dem Ei: ${hatched?.state}, Heim ${hatched?.home.y} statt ${home.y}`);
  hatched?.leave();
  await wait(4);
  place.clean();
}, { seconds: 90 });

probe("kraken_hort", async t => {
  const { ok, wait, dimension } = t, x = 2550, place = await stage(dimension, { x, size: 34 }), at = { x, y: 48, z: 0 }, id = `${dimension.id}|${x},48,0`, king = () => allBosses().find(b => b.lair === id);
  const { me } = await t.player({ at: { x: x + 33, y: 120, z: 0.5 } }), body = steel(me), old = dimension.getBlock(at).permutation;
  body.heal();
  dimension.getBlock(at).setType("kingdomsatwar:kraken_core");
  await wait(25);
  ok(!king(), "erwacht zu früh");
  me.teleport({ x: x + 24.5, y: 120, z: 0.5 });
  for (let i = 0; i < 20 && !king(); i++) await wait(5);
  let boss = king();
  if (ok(boss, "erwacht nicht, wenn jemand den Felsenring betritt")) {
    ok(boss.home.y === 120 && phaseOf(dimension.getBlock(at)) === 1, `falscher Ort (${JSON.stringify(boss.home)}, Zustand ${phaseOf(dimension.getBlock(at))})`);
    for (let i = 0; i < 40 && !boss.fighting; i++) await wait(5);
    // alle fort: Er sinkt zurück; eine Minute lang rührt sich nichts
    boss.setState("slumber");
    for (let i = 0; i < 30 && boss.valid; i++) await wait(5);
    await wait(30);
    ok(asleep.includes(id) && !king() && phaseOf(dimension.getBlock(at)) === 0, `versinkt nicht (${asleep.length}, ${!!king()}, ${phaseOf(dimension.getBlock(at))})`);
    ok(ask("defeated_here", { id: ID, at, dimension }, false) !== true, "gilt schon als besiegt");
    await rouseLair(dimension.getBlock(at), me);
    for (let i = 0; i < 60 && !king()?.fighting; i++) await wait(5);
    boss = king();
    body.heal();
    boss.health.setCurrentValue(1);
    boss.entity.applyDamage(1e4, { cause: "entityAttack", damagingEntity: me });
    for (let i = 0; i < 50 && king(); i++) await wait(5);
    ok(ask("defeated_here", { id: ID, at, dimension }, false) === true, "das Gezeitenhorn hält ihn nicht für besiegt");
    ok(ask("recall_boss", { player: me, id: ID, at, dimension }, false) === true, "kommt nicht wieder");
    await wait(5);
    ok(king(), "zurückgerufen ist er nicht da");
    king()?.leave();
  }
  dimension.getBlock(at).setPermutation(old);
  await wait(5);
  place.clean();
}, { seconds: 110 });

// Am echten Ort: der Krakenschlund im Urmeer. Sein Herz liegt genau so tief, dass er an der Wasseroberfläche emporsteigt – und dort schwimmt er.
probe("kraken_ort", async t => {
  const { ok, wait } = t, { me } = await t.player({ mode: "Creative" }), id = WORLDS.urmeer;
  await wait(40);
  const place = await nearest("kraken_maw", id, { x: 0, y: 80, z: 0 });
  if (!ok(place, "kein Krakenschlund vorgemerkt")) return;
  await ask("travel", { player: me, to: id, at: { x: place.x + 30, y: 100, z: place.z + 30 } });
  const here = () => placesNear(id, { x: place.x, z: place.z }, 300, "kraken_maw")[0];
  for (let i = 0; i < 110 && !(here()?.entry.s >= 2); i++) await wait(20);
  const maw = here(), b = maw?.box, mark = maw?.marks().find(m => m.block === "kraken_core");
  if (!ok(mark, `der Schlund steht nicht (${JSON.stringify(maw?.entry)})`)) return;
  const { dimension } = me;
  await withLoaded(dimension, { x0: b.x0, z0: b.z0, x1: b.x1, z1: b.z1 }, async () => {
    const core = dimension.getBlock(mark), up = n => dimension.getBlock({ x: mark.x, y: mark.y + n, z: mark.z })?.typeId;
    ok(core?.typeId === "kingdomsatwar:kraken_core" && up(71) === "minecraft:water" && up(72) === "minecraft:air", `Herz und Wasserspiegel: ${core?.typeId}, ${[60, 70, 71, 72, 73].map(up)}`);
    const body = steel(me);
    me.setGameMode("Survival");
    me.teleport({ x: mark.x + 26, y: mark.y + 72, z: mark.z });
    let boss;
    for (let i = 0; i < 40 && !boss; i++) {
      await wait(5);
      body.heal();
      boss = allBosses().find(k => k.id === ID && k.dimension.id === id);
    }
    if (!ok(boss, "erwacht nicht")) return;
    let way = 0, off = 0, last;
    for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
    // auch sein Zorn wütet auf dem Wasser, nicht am Meeresgrund
    boss.fury.start("rain");
    ok(boss.fury.center.y === boss.home.y, `der Zorn liegt ${(boss.home.y - boss.fury.center.y).toFixed(1)} unter dem Wasserspiegel`);
    for (let i = 0; i < 100; i++) {
      await wait(4);
      if (i % 10 === 0) body.heal();
      // (ein Probenspieler schwimmt nicht von selbst: Er sänke, und so tief reichen die Arme nicht)
      if (Math.hypot(me.location.x - mark.x, me.location.z - mark.z) > 30) me.teleport({ x: mark.x + 14, y: mark.y + 72, z: mark.z });
      else if (me.location.y < mark.y + 70) me.teleport({ ...me.location, y: mark.y + 71 });
      if (!boss.valid) break;
      if (last) way += flat(boss.pos, last);
      if (!boss.data.sink) off = Math.max(off, Math.abs(boss.pos.y - boss.home.y));
      last = boss.pos;
    }
    console.warn(`[KAW] kraken_ort: ${Math.round(way)} Blöcke geschwommen, ${off.toFixed(2)} neben dem Wasserspiegel, ${boss.data.hits ?? 0} Treffer`);
    ok(boss.valid && way > 12 && off < 1.6 && boss.data.hits > 0, `kämpft im Meer nicht richtig (${Math.round(way)}, ${off.toFixed(2)}, ${boss.data.hits})`);
    if (boss.valid) boss.leave();
  }, "probe");
}, { seconds: 260 });
