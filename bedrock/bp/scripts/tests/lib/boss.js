// Prüfstand für Bosse: Kampfplatz, Spieler, Boss – jeder Angriff einmal ausgelöst und gemessen, alle Phasen, der Sieg. So benutzt man ihn:
//
//   probe("karkinos", async t => {
//     await trial(t, "kingdomsatwar:reef_colossus", { x: 400, spots: { claw: 5 }, maybe: ["rain"] });
//   }, { seconds: 120 });
import { BlockVolume, system, world } from "@minecraft/server";
import { on } from "../../core/bus.js";
import { clearItem, definitionOf, summonBoss } from "../../boss/core/index.js";
import { CELL, settle, worldOf } from "../../world/places.js";
import { warnings } from "./ansage.js";
import { film } from "./film.js";
import { watches } from "../../boss/core/unveil.js";

const heard = [];
for (const name of ["boss_started", "boss_phase", "boss_defeated", "boss_left", "boss_asleep", "enemy_killed", "fight_music"]) on(name, data => heard.push({ name, ...data }));
const wounds = new Map();
world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage }) => {
  if (wounds.has(hurtEntity.id)) wounds.get(hurtEntity.id).push(damage);
});

/** So viele Kampfplätze gab es schon: Jeder verlangt sein Land unter einem neuen Namen. */
let stages = 0;
/**
 * Ein leerer Kampfplatz bei `x`, `z`: geladen, mit Steinboden (Halbmesser `size`). `water`: { radius, depth } – ein See in der Mitte, sein Spiegel einen
 * Block unter dem Ufer. `clean()` räumt ihn wieder ab, `drop()` und `claim()` geben nur sein Land frei und verlangen es wieder.
 */
export async function stage(dimension, { x = 300, y = 120, z = 0, size = 40, floor = "minecraft:stone", water } = {}) {
  const at = { x: x + 0.5, y, z: z + 0.5 };
  let name;
  // sonst hält der Bauhof den Kampfplatz für einen schönen ebenen Bauplatz und stellt ein Haus darauf
  const near = v => [...new Set([v - size - 64, v, v + size + 64].map(a => Math.floor(a / CELL)))];
  if (worldOf(dimension)) for (const cx of near(x)) for (const cz of near(z)) settle(worldOf(dimension), cx, cz);
  const drop = () => {
    if (name) dimension.runCommand(`tickingarea remove ${name}`);
    name = undefined;
  };
  // Nie zweimal derselbe Name: Hält eine frühere Probe an dieser Stelle noch ihr kleineres Gebiet, nimmt das Spiel das neue sonst nicht an, und der Rand fehlt für immer
  const claim = () => {
    drop();
    const next = `kaw_probe_${x}_${z}_${++stages}`;
    if (dimension.runCommand(`tickingarea add ${x - size} 0 ${z - size} ${x + size} 0 ${z + size} ${next} true`).successCount) name = next;
  };
  // Jeder Chunk muss da sein: Fehlt am Rand einer, bricht fillBlocks ab. Im Gesamtlauf baut nebenan der Bauhof, da dauert es – und waren gerade alle zehn Gebiete des Spiels
  // vergeben, gilt die Bitte erst beim nächsten Mal. Kommt nach zwanzig Sekunden noch immer nicht alles (eben erst entladenes Land), beginnt er von vorn, wie `openArea` in world/load.js
  const rows = v => [...Array.from({ length: Math.ceil(size / 8) }, (_, i) => v - size + i * 16), v + size], spots = rows(x).flatMap(a => rows(z).map(b => ({ x: a, y, z: b })));
  const there = () => {
    try {
      return spots.every(p => dimension.getBlock(p));
    } catch {
      return false;                                         // noch nicht
    }
  };
  for (let left = 2800, since = 0; left > 0 && !(name && there()); left -= 5, since += 5) {
    if (name && since >= 400) {
      drop();
      await system.waitTicks(40);
    }
    if (!name) {
      claim();
      since = 0;
    }
    await system.waitTicks(5);
  }
  if (!there()) throw new Error(`Kampfplatz ${x}, ${z}: Sein Land kommt nicht (${spots.length} Punkte)`);
  const fill = (y0, y1, block) => dimension.fillBlocks(new BlockVolume({ x: x - size, y: y0, z: z - size }, { x: x + size, y: y1, z: z + size }), block);
  if (floor) {
    fill(y - 1, y - 1, floor);
    // was hier wächst (hohe Fichten auf einem Berg), stünde sonst mitten im Kampfplatz
    const layers = Math.max(1, Math.floor(32000 / (2 * size + 1) ** 2));
    for (let h = y; h < y + 16; h += layers) fill(h, h + layers - 1, "minecraft:air");
  }
  const pool = (y0, y1, block, r) => dimension.fillBlocks(new BlockVolume({ x: x - r, y: y0, z: z - r }, { x: x + r, y: y1, z: z + r }), block);
  if (water) {
    const { radius, depth } = water;
    pool(y - depth - 2, y - 2, floor, radius + 2);
    for (let b = -radius; b <= radius; b++) {
      const wide = Math.floor(Math.sqrt(radius * radius - b * b)), row = (y0, y1, block) => dimension.fillBlocks(new BlockVolume({ x: x - wide, y: y0, z: z + b }, { x: x + wide, y: y1, z: z + b }), block);
      row(y - 1, y - 1, "minecraft:air");
      row(y - depth, y - 2, "minecraft:water");
    }
  }
  return {
    at,
    drop,
    claim,
    clean() {
      try {
        for (const e of dimension.getEntities({ location: at, maxDistance: size + 60 })) if (e.typeId !== "minecraft:player" && e.isValid) clearItem(e);
        if (water) pool(y - water.depth - 2, y - 2, "minecraft:air", water.radius + 2);
        fill(y - 1, y - 1, "minecraft:air");
      } finally {
        drop();
      }
    },
  };
}

const HARMLESS = new Set(["health_boost", "saturation"]);
/** Macht den Probenspieler zäh genug für alles und misst, was er abbekommt. */
export function steel(me) {
  me.addEffect("health_boost", 24000, { amplifier: 199, showParticles: false });
  me.addEffect("saturation", 24000, { amplifier: 0, showParticles: false });
  wounds.set(me.id, []);
  const health = me.getComponent("minecraft:health");
  const foreign = () => me.getEffects().filter(e => !HARMLESS.has(e.typeId.replace("minecraft:", "")));
  return {
    heal() {
      health.resetToMaxValue();
      me.extinguishFire(false);
      for (const effect of foreign()) me.removeEffect(effect.typeId);
    },
    /** Zustände, die ihm jemand angehängt hat. */
    ills: () => foreign().map(e => e.typeId.replace("minecraft:", "")),
    take() {
      const list = wounds.get(me.id);
      wounds.set(me.id, []);
      return list;
    },
  };
}

const show = (p, at) => [p.x - at.x, p.y - at.y, p.z - at.z].map(v => v.toFixed(1)).join("/");

/** Der Abstand, bei dem der Boss diesen Angriff am liebsten wählt. */
function liking(boss, attack, me) {
  let best = 6, most = 0;
  for (const d of [4, 6, 8, 10, 13, 17, 22]) {
    const w = typeof attack.weight === "function" ? attack.weight(boss, me, d, 0) : attack.weight ?? 1;
    if (w > most) [best, most] = [d, w];
  }
  return best;
}

/**
 * Prüft einen Boss ganz: Erwachen, jeden Angriff (`spots`: Abstand je Angriff, `maybe`: darf danebengehen, `skip`: gar nicht, `linger`: so lange wirkt er nach –
 * eine Zahl oder je Angriff), alle Phasen, echter Schlag, Sieg. Ein Angriff gelang, wenn er traf, jemanden schwächte oder neue Diener da sind.
 * `prepare(boss, me, name, act)`: läuft vor jedem Angriff, `bare(boss)` vor dem Faustschlag, `before({ boss, me, act, body })` vor dem letzten Treffer, `after`
 * nach dem Sieg. Gibt den Boss und die gemessenen Werte zurück.
 */
export async function trial({ ok, player, dimension, wait }, id, { x = 300, y = 120, z = 0, size = 40, floor = "minecraft:stone", spots = {}, maybe = [], skip = [], only, prepare, finish = true, phases = true, linger = 30, after, water, bare, before } = {}) {
  const place = await stage(dimension, { x, y, z, size, floor, water });
  const { at } = place, short = id.split(":")[1], def = definitionOf(id);
  const rest = name => (typeof linger === "number" ? linger : linger[name] ?? 30);
  // Schwimmer liegen am Ufer ihres Sees, der Spieler steht davor
  const shore = def.swims ? water.radius - 3.5 : 0, post = air => ({ x: at.x + shore, y: air ? y + 12 : def.swims ? y - 3.6 : def.floats ? y + 0.55 : y, z: at.z }), mine = d => ({ x: at.x + shore + d, y, z: at.z });
  const { me, act } = await player({ at: mine(8) });
  const body = steel(me);
  body.heal();
  const from = heard.length;
  const said = name => heard.slice(from).filter(e => e.name === name && (e.id === id || name === "fight_music"));
  const boss = summonBoss(id, dimension, at, { home: at, awaken: true });
  if (!ok(boss, `${short}: erscheint nicht`)) return {};
  ok(said("boss_started").length === 1, `${short}: boss_started fehlt`);
  const patience = (def.awaken?.ticks ?? 0) + 60;
  let filmed = false;
  for (let i = 0; i < patience && !boss.fighting; i++) {      // (Tick für Tick: Gleich danach geht er schon auf sein Ziel zu)
    filmed ||= watches(me);
    await wait(1);
  }
  ok(filmed === ((def.awaken?.ticks ?? 0) >= 80 && def.scene !== false), `${short}: Kamerafahrt beim ersten Erwachen ${filmed ? "läuft, obwohl er keine hat" : "fehlt"}`);
  ok(!watches(me), `${short}: Die Kamera kehrt nicht zurück`);
  ok(boss.fighting, `${short}: erwacht nicht (${boss.state})`);
  ok(boss.mode === "air" || (Math.abs(boss.pos.y - post().y) < 3 && Math.hypot(boss.pos.x - at.x, boss.pos.z - at.z) < 4), `${short}: steht nach dem Erwachen falsch (${JSON.stringify(boss.pos)})`);
  body.take();

  const spotOf = () => `Spieler ${show(me.location, at)}, Boss ${boss.valid && show(boss.entity.location, at)} ${Math.round(boss.yaw)}°`;
  // jeder Angriff einmal
  const values = {};
  boss.phase = (def.phases ?? [0.6, 0.3]).length + 1;
  const quiet = () => (boss.idle = 1e6);
  boss.fury?.hold(1e6);
  boss.data.hazard = 1e6;
  const told = warnings(boss, me, size + 60), reel = globalThis.kawFilm && film(boss, me, at);
  // (geht eine Kunst daneben, bekommt sie am Schluss einen zweiten Versuch: Manche werfen, wohin der Zufall will)
  const order = [...def.attacks], again = new Set();
  for (const attack of order) {
    const { name } = attack;
    if (skip.includes(name) || (only && !only.includes(name)) || !boss.valid) continue;
    if (boss.attack) boss.endAttack();
    quiet();
    boss.modeTicks = 0;
    const air = attack.where === "air", d = spots[name] ?? liking(boss, attack, me);
    boss.setMode(air ? "air" : boss.still);
    boss.place(post(air), -90);
    boss.head = boss.yaw;
    me.teleport(mine(d), { facingLocation: boss.center });
    boss.dismiss();                                        // was die Diener anrichten, zählt nicht für die nächste Kunst
    await wait(3);
    quiet();
    body.heal();
    body.take();
    await prepare?.(boss, me, name, act);
    const errors = boss.data.hits ?? 0, servants = boss.minionCount(), begin = system.currentTick, trace = [spotOf()];
    told.begin(name);
    if (reel) reel.begin(name);
    if (!ok(boss.force(name, me), `${short}.${name}: lässt sich nicht auslösen`)) continue;
    for (let i = 0; i < 400 && boss.valid && (boss.attack?.name === name || i < 4); i++) {
      await wait(1);
      if (i === 12) trace.push(spotOf());
      if (Math.abs(me.location.y - y) > 14 || me.location.y < y - 3) me.teleport(mine(d));
    }
    quiet();
    const ticks = system.currentTick - begin;
    await wait(rest(name));
    trace.push(spotOf());
    told.end();
    if (reel) reel.end();
    const taken = body.take().map(v => Math.round(v * 10) / 10), hits = (boss.data.hits ?? 0) - errors, ills = body.ills();       // (Gebrüll schadet nicht, aber es schwächt)
    values[name] = { ticks, taken, hits, ills, marked: ills.length > 0 };
    const struck = hits > 0 || taken.length || ills.length || boss.valid && boss.minionCount() > servants || maybe.includes(name);
    if (!struck && !again.has(name)) {
      again.add(name);
      order.push(attack);
      console.warn(`[KAW] ${short}.${name}: ging daneben, noch einmal (${trace.join(" -> ")})`);
      continue;
    }
    ok(struck, `${short}.${name}: trifft nicht (Abstand ${d}, ${ticks} Ticks; ${trace.join(" -> ")})`);
  }
  console.warn(`[KAW] ${short}: ${Object.entries(values).map(([n, v]) => `${n} ${v.ticks}t/${v.hits}×${v.marked ? "*" : ""} [${v.taken.slice(0, 8).join(" ")}]${v.hits || v.taken.length ? "" : ` ${v.ills.join(" ")}`}`).join(" | ")}`);
  // im Film auch der Zorn: seine beiden Angriffe und die Vernichtung
  if (reel && boss.valid && boss.fury) for (const name of [...(def.fury?.attacks ?? []), "nova_"]) {
    if (boss.attack) boss.endAttack();
    quiet();
    boss.fury.stop();
    boss.setMode(boss.still);
    boss.place(post(false), -90);
    me.teleport(mine(8), { facingLocation: boss.center });
    await wait(4);
    body.heal();
    reel.begin(`zorn_${name.replace("_", "")}`);
    boss.fury.start(name);
    for (let i = 0; i < 240 && boss.valid && boss.fury.current === name; i++) await wait(1), quiet();
    await wait(12);
    reel.end();
    body.heal();
    body.take();
  }
  boss.fury?.hold(1e6);
  if (reel) reel.close();
  console.warn(`[KAW] Ansagen ${short}: ${told.line().text}`);
  if (!phases || !boss.valid) return { boss, me, act, body, place, values, said };

  // ein echter Schlag, dann mit Gewalt durch alle Phasen. Geschwächt (von seiner letzten Kunst), hinter seinen Dienern oder gleich nach einem anderen
  // Treffer täte eine Faust nichts: darum jedes Mal heil, allein und an seinem Platz – und bis zu fünfmal
  if (boss.attack) boss.endAttack();
  boss.setMode(boss.still);
  boss.phase = 1;
  let full, left, blows = 0;
  do {
    quiet();
    boss.dismiss();
    bare?.(boss);
    body.heal();
    boss.place(post(), -90);
    me.teleport(mine(boss.body.width * 0.5 + 1.6), { facingLocation: boss.center });
    await wait(15);
    full = boss.health.currentValue;
    await act("attack", boss.entity.id);
    await wait(4);
    left = boss.health.currentValue;
    if (left >= full) console.warn(`[KAW] ${short}: Faustschlag ${blows + 1} ohne Wirkung (${full} -> ${left}; ${spotOf()}, Zustände ${body.ills().join(" ") || "keine"}, ${boss.minionCount()} Diener)`);
  } while (left >= full && ++blows < 5);
  ok(left < full, `${short}: ein Faustschlag schadet nicht (${full} -> ${left}, ${blows} Versuche)`);
  ok(boss.members.has(me.id), `${short}: der Spieler zählt nicht als Mitstreiter`);
  const limits = def.phases ?? [0.6, 0.3];
  for (let i = 0; i <= limits.length && boss.valid; i++) {
    const goal = i < limits.length ? limits[i] - 0.02 : def.lastStand ? def.lastStand - 0.02 : undefined;
    if (goal === undefined) break;
    for (let k = 0; k < 40 && boss.valid && boss.share > goal; k++) {
      boss.health.setCurrentValue(Math.max(1, boss.health.effectiveMax * goal));
      await wait(1);
    }
    await wait((def.transition?.ticks ?? 0) + 6);
    if (boss.attack) boss.endAttack();
    quiet();
    body.heal();
    ok(i < limits.length ? boss.phase === i + 2 : boss.lastStand, `${short}: Phase ${i + 2} beginnt nicht (${boss.phase}, Leben ${boss.share.toFixed(2)})`);
  }
  if (!finish) return { boss, me, act, body, place, values, said };

  await before?.({ boss, me, act, body });
  // der letzte Treffer: Er spielt seinen Tod aus, dann gibt es Lohn. (Wen eine Kette noch zu ihm zieht, der hebt die Beute gleich auf: Sie zählt mit)
  const pack = me.getComponent("minecraft:inventory").container, held = () => Array.from({ length: pack.size }, (_, i) => pack.getItem(i)).filter(Boolean), had = new Map();
  for (const { typeId, amount } of held()) had.set(typeId, (had.get(typeId) ?? 0) + amount);
  boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  me.teleport(mine(15));                                   // sonst hebt er die Beute auf, ehe jemand sie zählt
  await wait(4);
  ok(boss.state === "dying" || !boss.valid, `${short}: fällt nicht (${boss.state}, ${boss.valid && boss.health.currentValue})`);
  for (let i = 0; i < (def.death?.ticks ?? 20) + 30 && boss.valid; i += 5) await wait(5);
  ok(!boss.valid, `${short}: verschwindet nach dem Tod nicht`);
  const won = said("boss_defeated")[0];
  ok(won?.players.some(p => p.id === me.id), `${short}: boss_defeated nennt den Sieger nicht`);
  ok(said("enemy_killed").length === 1, `${short}: enemy_killed kam ${said("enemy_killed").length}-mal`);
  const loot = dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: size + 20 }).map(e => e.getComponent("minecraft:item").itemStack).map(s => `${s.typeId.replace("kingdomsatwar:", "")}×${s.amount}`);
  for (const { typeId, amount } of held()) amount > (had.get(typeId) ?? 0) && loot.push(`${typeId.replace("kingdomsatwar:", "")}×${amount} (schon in seiner Tasche)`);
  console.warn(`[KAW] ${short}: Beute ${loot.join(", ")}`);
  ok(loot.length > 0, `${short}: keine Beute`);
  await after?.({ me, at, loot, place });
  place.clean();
  return { boss, me, act, body, values, loot, said };
}

/** Was wie in Java über die Köpfe derer am Boden hinweggeht: der Biss und der Odem im Flug aller Drachen, die den Kopf hoch tragen (nicht Terragon und Thalassa). */
export const OVERHEAD = ["bite", "air_breath"];
/** Ein Drache auf dem Prüfstand: Nach dem Sieg liegt sein Ei auf dem Nest, darüber der Siegelsplitter. */
export async function dragon(t, element, { maybe = [], ...more }) {
  const low = element === "earth" || element === "water", { values = {} } = await trial(t, `kingdomsatwar:${element}_dragon_boss`, {
    after({ at, loot }) {
      // über Wasser liegt es auf einem Sockel, auf Terragon auf dem Hügel, zu dem er wurde
      const column = Array.from({ length: 10 }, (_, i) => t.dimension.getBlock({ ...at, y: at.y - 1 + i })?.typeId);
      t.equal(column.filter(id => id === `kingdomsatwar:${element}_dragon_egg`).length, 1, `${element}: Drachenei auf dem Nest (${column.slice(0, 6)})`);
      t.ok(loot.some(s => s.startsWith(`${element}_seal_shard`)), `${element}: Siegelsplitter fehlt`);
    },
    maybe: low ? maybe : [...maybe, ...OVERHEAD],
    ...more,
  });
  if (!low) t.equal(OVERHEAD.map(name => values[name]?.hits), [0, 0], `${element}: Biss und Odem im Flug gehen über die Köpfe`);
}
