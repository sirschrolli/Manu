// Mehrere kleine Bosse zugleich auf dem Prüfstand: jeder auf seinem eigenen Platz mit seinem eigenen Spieler (Bedrock erlaubt zehn feste Gebiete). Weit
// auseinander: `clean()` räumt sonst den Nachbarn mit ab. Und hoch in der Luft: Jede Probenwelt ist eine andere, unten steht womöglich ein Berg.
import { world } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { flat } from "../../core/vec.js";
import { BODIES } from "../../data/bosses.js";
import { allBosses, clear, groundY } from "../../boss/core/index.js";
import { isFirm } from "../../world/ground.js";
import { placesNear, WORLDS } from "../../world/places.js";
import { nearest } from "../../world/plan.js";
import { steel, trial } from "./boss.js";

/** `list`: { kurzname: { spots, maybe, … } } – Felder wie bei `trial`. */
export const trials = (t, list, { z = 400, x = 400 } = {}) => Promise.all(Object.entries(list).map(async ([name, options], i) => {
  // versetzt anfangen: Acht Spieler in einem Augenblick mag der Server nicht
  await t.wait(i * 12);
  return trial(t, `kingdomsatwar:${name}`, {
    x: x + i * 130, y: 230, z, size: 26, linger: 20, ...options, spots: { hieb: BODIES[name].width * 0.5 + 1, ...options.spots },
    // zwischen den Künsten schlägt er sonst weiter zu, und der Hieb zählte für die Kunst davor
    prepare(boss, me, art) {
      boss.data.next = art === "hieb" ? 0 : 1e9;
      options.prepare?.(boss, me, art);
    },
  });
}));

/**
 * Ein Hüter in seinem echten Bauwerk: hinreisen, es entsteht, er schläft an seinem Platz, erwacht, kämpft frei zwischen dessen Mauern, fällt, und der
 * Platz (`core`: sein Block) merkt es sich.
 */
export async function visit({ ok, equal, player, wait }, name, { realm, kind, core, last = "defeated", hangs = 0, off = 1, seconds = 30 }) {
  const id = WORLDS[realm], { me } = await player({ mode: "Creative" }), body = steel(me);
  await wait(60);
  const place = await nearest(kind, world.getDimension(id), { x: 0, y: 80, z: 0 });
  if (!ok(place, `${kind}: nicht zu finden`)) return;
  const goal = { x: place.x + 30, y: realm === "overworld" ? 200 : 90, z: place.z + 30 }, here = () => placesNear(id, { x: place.x, z: place.z }, 400, kind)[0];
  if (/overworld|nether|end/.test(realm)) me.teleport(goal, { dimension: world.getDimension(id) });
  else await ask("travel", { player: me, to: id, at: goal });
  for (let i = 0; i < 120 && !here(); i++) await wait(20);
  const built = here();
  if (!ok(built, `${kind}: steht nach zwei Minuten nicht (${JSON.stringify(place.entry)})`)) return;
  const { dimension } = me, [mark] = built.marks(core), area = `kaw_ort_${name}`;
  dimension.runCommand(`tickingarea add circle ${mark.x} 0 ${mark.z} 3 ${area} true`);      // (simulierte Spieler laden in der Oberwelt nichts nach)
  const find = () => allBosses().find(b => b.name === name && flat(b.pos, mark) < 40);
  me.teleport({ x: mark.x + 0.5, y: mark.y + 14, z: mark.z + 0.5 });
  let boss;
  for (let i = 0; i < 80 && !(boss = find()); i++) {
    await wait(5);
    if (i % 4 === 0) me.teleport({ x: mark.x + 0.5, y: mark.y + 14, z: mark.z + 0.5 });
  }
  if (!ok(boss, `${name}: erscheint nicht (${dimension.getBlock(mark)?.typeId} bei ${JSON.stringify(mark)})`)) return;
  await wait(30);
  // so schläft er: an seinem Platz, auf festem Boden, nicht im Fels
  const { home, body: shape } = boss, spot = p => `${(p.x - mark.x - 0.5).toFixed(1)}/${(p.y - mark.y).toFixed(1)}/${(p.z - mark.z - 0.5).toFixed(1)}`;
  const floor = groundY(dimension, { ...home, y: home.y + 0.6 }, 0.6, 6), rock = [0.15, 0.5, 0.85].map(k => dimension.getBlock({ x: boss.pos.x, y: boss.pos.y + shape.height * k, z: boss.pos.z })).filter(isFirm).map(b => b.typeId);
  equal(boss.state, "sleep", `${name}: schläft nicht`);
  equal(rock, [], `${name}: steckt fest`);
  ok(flat(boss.pos, home) < off && Math.abs(boss.pos.y - home.y - hangs) < 1, `${name}: nicht an seinem Platz (${spot(boss.pos)}, Heim ${spot(home)})`);
  ok(boss.def.floats || floor !== undefined && Math.abs(floor - home.y) < 0.8, `${name}: kein Boden unter seinem Platz (${floor === undefined ? "keiner" : (floor - home.y).toFixed(2)})`);
  // eine freie Stelle in Sichtweite seines Platzes
  const stand = (near, far) => {
    for (let i = 0; i < 80; i++) {
      const a = Math.random() * Math.PI * 2, r = near + Math.random() * (far - near), p = { x: home.x + Math.cos(a) * r, y: home.y + 1.5, z: home.z + Math.sin(a) * r }, y = groundY(dimension, p, 1.5, 7);
      if (y !== undefined && clear(dimension, { ...p, y: y + 0.3 }, { ...p, y: y + 2 }) && clear(dimension, { ...p, y: y + 1.6 }, { ...home, y: home.y + 1.5 })) return { ...p, y };
    }
    return undefined;
  };
  const first = stand(4, 8);
  if (!ok(first, `${name}: nirgends Platz für einen Spieler`)) return;
  me.setGameMode("Survival");
  body.heal();
  me.teleport(first, { facingLocation: boss.center });
  for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
  if (!ok(boss.fighting, `${name}: erwacht nicht (${boss.state}, Spieler ${spot(me.location)})`)) return;
  // ein freier Kampf, nach der Hälfte im Zorn; der Spieler weicht aus
  const used = new Map(), trail = [];
  let art, wounds = 0, out = 0, low = 0, still = 0, before = boss.pos;
  body.take();
  for (let i = 0; i < seconds * 10 && boss.valid; i++) {
    await wait(2);
    if (!boss.valid) break;
    if (boss.attack && boss.attack !== art) used.set(boss.attack.name, (used.get(boss.attack.name) ?? 0) + 1);
    art = boss.attack;
    out = Math.max(out, flat(boss.pos, home));
    low = Math.min(low, boss.pos.y - home.y);
    if (i % 10 === 9) body.heal(), wounds += body.take().length;
    if (i % 30 === 29) {
      trail.push(spot(boss.pos));
      if (!boss.attack && flat(boss.pos, before) < 0.4 && flat(me.location, boss.pos) > 9) still++;
      before = boss.pos;
      me.teleport(stand(3, 13) ?? first, { facingLocation: boss.center });
    }
    if (i === seconds * 5) boss.health.setCurrentValue(boss.health.effectiveMax * 0.47);
  }
  console.warn(`[KAW] ${name} in ${kind}: ${[...used].map(([n, k]) => `${n}×${k}`).join(" ")} | ${boss.data.hits ?? 0} Treffer, ${wounds} Wunden, Akt ${boss.phase} | Heim ${spot(home)}, Weg ${trail.join(" ")}`);
  if (!ok(boss.valid, `${name}: verschwunden`)) return;
  ok(used.size >= 3 && (boss.data.hits ?? 0) + wounds > 0, `${name}: kämpft nicht (${used.size} Künste)`);
  equal(boss.phase, 2, `${name}: zweiter Akt`);
  ok(still < 3, `${name}: kommt nicht vom Fleck (${still}-mal)`);
  ok(out < boss.def.leash + 1 && low > -8, `${name}: hat seinen Platz verlassen (${out.toFixed(1)} weit, ${low.toFixed(1)} tief)`);
  // der letzte Treffer
  for (let i = 0; i < 40 && boss.transition > 0; i++) await wait(5);
  if (boss.attack) boss.endAttack();
  boss.shield(undefined);
  await wait(2);
  boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  const at = boss.pos;
  me.teleport(stand(10, 16) ?? first);
  for (let i = 0; i < 60 && boss.valid; i++) await wait(5);
  ok(!boss.valid, `${name}: fällt nicht`);
  await wait(10);
  equal(dimension.getBlock(mark)?.permutation.getState("kaw:phase"), last, `${name}: sein Platz weiß nichts vom Sieg`);
  ok(dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 30 }).length > 0, `${name}: keine Beute`);
  dimension.runCommand(`tickingarea remove ${area}`);
}
