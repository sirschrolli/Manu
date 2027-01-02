// Die Truppen der Reiche (war/reich/trooper.js): Jede Rolle kämpft mit ihrer eigenen Kunst, trifft, wird getroffen, taumelt, fällt; ein Hauptmann führt seinen Trupp; was eine Schlacht
// mit vierzig Mann den Server kostet.
import { system, world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { MOVES, ROLES as LOOKS } from "../data/reiche.js";
import { fullLife, share, stats } from "../war/fighter.js";
import { levelOf, load } from "../war/reich/beings.js";
import { muster, vanish, warriorsOf } from "../war/realm/warriors.js";
import { greatRealms } from "../war/realm/realms.js";
import { ROLES } from "../war/realm/roles.js";
import { probe } from "./lib/probe.js";
import { steel } from "./lib/boss.js";

const taken = [];
afterDamage("Probe: Truppen", hit => {
  if (hit.target.typeId === "minecraft:player") taken.push({ by: hit.attacker?.typeId, n: Math.round(hit.amount * 10) / 10 });
});
const nameOf = role => Object.fromEntries(Object.entries(MOVES[LOOKS[role].moves].clips).map(([name, [number]]) => [number, name]));
const HELPERS = new Set(["healer", "drummer", "bannerman"]);
const clear = (dimension, at) => dimension.getEntities({ location: at, maxDistance: 60, excludeTypes: ["minecraft:player"] }).forEach(e => e.isValid && e.remove());

probe("Truppen: Einzeln", async ({ ok, equal, player, dimension, at, wait }) => {
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { me } = await player({ at: spot }), body = steel(me), realm = greatRealms()[0], missed = [];
  for (const role of Object.keys(ROLES).filter(id => id !== "lord" && !ROLES[id].beast)) {
    const f = muster(dimension, role, realm, { x: at.x + (ROLES[role].ranged || ROLES[role].mounted ? 11.5 : 7.5), y: at.y, z: at.z + 0.5 }, {}, 90), names = nameOf(role), seen = new Map();
    equal([stats(f).armor, Math.round(share(f) * 100)], [ROLES[role].armor, 100], `${role}: Rüstung und Leben`);
    await wait(3);
    f.target = me;
    taken.length = 0;
    let last = 0;
    for (let i = 0; i < 240 && f.entity.isValid; i++) {
      if (i % 4 === 0) body.heal();
      if (i % 40 === 0) me.teleport(spot);
      const now = f.entity.getProperty("kingdomsatwar:zug");
      if (now !== last) {
        last = now;
        const name = names[now > 70 ? now - 70 : now];
        if (name) seen.set(name, (seen.get(name) ?? 0) + 1);
      }
      await wait(1);
    }
    const harm = taken.reduce((a, t) => a + t.n, 0);
    console.warn(`[KAW] ${role}: Leben ${Math.round(fullLife(f))}, ${taken.length} Treffer, ${harm.toFixed(0)} Schaden (${taken.slice(0, 8).map(t => t.n).join(" ")}) | ${[...seen].map(([k, n]) => `${k}×${n}`).join(" ")}`);
    if (!seen.size && !HELPERS.has(role)) missed.push(`${role}: keine Bewegung`);
    else if (!taken.length && !HELPERS.has(role)) missed.push(`${role}: trifft nie`);
    // Er steckt ein, wehrt ab, taumelt – und fällt
    let hits = 0;
    for (let i = 0; i < 40 && f.entity.isValid && !f.man?._dying; i++) {
      f.entity.applyDamage(30, { cause: "entityAttack", damagingEntity: me });
      hits++;
      await wait(11);
    }
    const fell = !f.entity.isValid || !!f.man?._dying || !!f.yields;
    if (!fell) missed.push(`${role}: fällt nicht (${share(f).toFixed(2)} nach ${hits} Hieben)`);
    for (let i = 0; i < 90 && f.entity.isValid; i++) await wait(1);
    if (f.entity.isValid && !f.entity.getComponent("minecraft:health")) missed.push(`${role}: liegt noch da`);
    clear(dimension, at);
    await wait(2);
  }
  equal(missed, [], "was fehlt");
}, { seconds: 600 });

/** Der Feuertopf: Wo zerspringt er, wenn sein Ziel steht, und trifft er es? Auch von weit her und am Boden vorbei. */
probe("Truppen: Feuertopf", async ({ ok, player, dimension, at, wait }) => {
  const spot = { x: at.x - 8.5, y: at.y, z: at.z + 0.5 }, { me } = await player({ at: spot }), body = steel(me), realm = greatRealms()[0], lines = [], bursts = [];
  const note = event => {
    try {
      if (event.projectile.typeId !== "kingdomsatwar:fire_pot") return;
      const p = event.location, l = me.location;
      bursts.push({ far: Math.hypot(p.x - l.x, p.z - l.z), high: p.y - l.y, on: event.getEntityHit ? "ihm" : "Boden", now: system.currentTick });
    } catch { /* (schon fort) */ }
  };
  const a = world.afterEvents.projectileHitBlock.subscribe(note), b = world.afterEvents.projectileHitEntity.subscribe(note);
  const tries = [];
  onDamage("Probe: Feuertopf, vorher", 0, hit => void (hit.target.id === me.id && tries.push([`${hit.now} ${hit.cause} ${hit.amount.toFixed(1)} über ${hit.over ?? "–"}`])));
  onDamage("Probe: Feuertopf, nachher", 299, hit => void (hit.target.id === me.id && tries[tries.length - 1]?.push(`${hit.cancel ? "abgesagt" : hit.amount.toFixed(1)}`)));
  for (const far of [6, 10, 14, 17]) {
    tries.length = 0;
    const f = muster(dimension, "firepot", realm, { x: spot.x + far, y: at.y, z: spot.z }, {}, 90);
    await wait(3);
    f.target = me;
    bursts.length = taken.length = 0;
    let threw = 0, last = 0;
    for (let i = 0; i < 260; i++) {
      if (i % 4 === 0) body.heal();
      me.teleport(spot);
      f.entity.clearVelocity();
      const now = f.entity.getProperty("kingdomsatwar:zug");
      if (now !== last && nameOf("firepot")[now > 70 ? now - 70 : now] === "wirft") threw++;
      last = now;
      await wait(1);
    }
    console.warn(`[KAW] Feuertopf aus ${far}: ${tries.map(t => t.join(" → ")).join(" | ")}`);
    lines.push(`aus ${far}: ${threw} Würfe, zersprungen ${bursts.map(p => `${p.now}: ${p.far.toFixed(1)}/${p.high.toFixed(1)} an ${p.on}`).join(" ")}, ${taken.length} Treffer (${taken.slice(0, 9).map(t => t.n).join(" ")})`);
    ok(bursts.length >= threw - 1 && bursts.every(p => p.far < 2.2), lines[lines.length - 1]);
    // (7,5 beim Zerspringen, in der Lache des vorigen noch 4,9, danach brennt sie alle zehn Ticks mit 2,6)
    ok(taken.filter(t => t.n >= 4.5).length >= bursts.length && taken.filter(t => t.n < 4.5).length >= bursts.length * 3, `aus ${far}: zu wenig Schaden bei ${bursts.length} Töpfen (${taken.map(t => t.n).join(" ")})`);
    clear(dimension, at);
    await wait(110);
  }
  world.afterEvents.projectileHitBlock.unsubscribe(a);
  world.afterEvents.projectileHitEntity.unsubscribe(b);
  console.warn(`[KAW] Feuertopf ${lines.join(" | ")}`);
}, { seconds: 160 });

/** Was nach dem letzten Hieb wann geschieht: Er liegt eine Weile, erst dann gibt es Beute und Erfahrung, und er ist fort. */
probe("Truppen: Ende", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), realm = greatRealms()[0];
  for (const role of ["footman", "hound"]) {
    const f = muster(dimension, role, realm, { x: at.x + 11.5, y: at.y, z: at.z + 0.5 }, {}, 90), seen = [];
    await wait(10);
    f.entity.applyDamage(9000, { cause: "entityAttack", damagingEntity: me });
    let last = "", orbs = 0;
    for (let i = 0; i < 110; i++) {
      const e = f.entity, things = {};
      for (const x of dimension.getEntities({ location: at, maxDistance: 20 })) if (/:(item|xp_orb)$/.test(x.typeId)) things[x.typeId.slice(10)] = (things[x.typeId.slice(10)] ?? 0) + 1;
      orbs = Math.max(orbs, things.xp_orb ?? 0);
      const now = `${e.isValid ? (e.getComponent("minecraft:health")?.currentValue > 0 ? "lebt" : "tot") : "fort"} ${JSON.stringify(things)}`;
      if (now !== last) seen.push(`${i}: ${(last = now)}`);
      await wait(1);
    }
    console.warn(`[KAW] Ende ${role}: ${seen.join(" | ")}`);
    ok(orbs > 0, `${role}: keine Erfahrung`);
    clear(dimension, at);
  }
}, { seconds: 60 });

probe("Truppen: Schlacht", async ({ ok, player, dimension, at, wait }) => {
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { me } = await player({ at: spot }), body = steel(me), realm = greatRealms()[0];
  const men = "captain knight knight footman footman footman footman pikeman pikeman pikeman halberdier halberdier greatsword greatsword berserker berserker archer archer archer longbowman crossbowman crossbowman pavisier firepot healer drummer bannerman battlemage assassin guard".split(" ");
  const troop = men.map((role, i) => muster(dimension, role, realm, { x: at.x + 14 + (i % 6) * 1.6, y: at.y, z: at.z - 8 + Math.floor(i / 6) * 3 }, {}, 90));
  await wait(5);
  for (const f of troop) f.target = me;
  Object.assign(load, { ticks: 0, ms: 0, most: 0, count: 0 });
  taken.length = 0;
  const plans = new Set(), began = Date.now(), tick = system.currentTick;
  for (let i = 0; i < 600; i++) {
    if (i % 4 === 0) body.heal();
    if (i % 40 === 0) me.teleport(spot);
    if (i % 5 === 0) plans.add(troop[0].man?.fighter().command()?.plan().name$);
    await wait(1);
  }
  const took = Date.now() - began, ticks = system.currentTick - tick;
  console.warn(`[KAW] Schlacht mit ${men.length}: ${(load.ms / load.ticks).toFixed(2)} ms je Tick, höchstens ${load.most} ms; ${(took / ticks).toFixed(1)} ms je Tick insgesamt; ${taken.length} Treffer, ${taken.reduce((a, t) => a + t.n, 0).toFixed(0)} Schaden; Pläne ${[...plans]}`);
  ok(took / ticks < 60, `der Server kommt nicht mit: ${(took / ticks).toFixed(1)} ms je Tick`);
  ok(taken.length > 10, "sie treffen kaum");
  ok(plans.size > 1, `der Hauptmann führt nicht (${[...plans]})`);
  ok(alive(me), "der Spieler lebt noch");
  void levelOf, warriorsOf, vanish;
  clear(dimension, at);
}, { seconds: 120 });
