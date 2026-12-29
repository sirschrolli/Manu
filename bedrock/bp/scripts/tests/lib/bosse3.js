// Mehrere kleine Bosse zugleich auf dem Prüfstand: jeder auf seinem eigenen Platz mit seinem eigenen Spieler (Bedrock erlaubt zehn feste Gebiete). Weit
// auseinander: `clean()` räumt sonst den Nachbarn mit ab. Und hoch in der Luft: Jede Probenwelt ist eine andere, unten steht womöglich ein Berg.
import { world } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { flat } from "../../core/vec.js";
import { BODIES } from "../../data/bosses.js";
import { allBosses, clear, groundY } from "../../boss/core/index.js";
import { isFirm } from "../../world/ground.js";
import { watchBuilding } from "../../world/load.js";
import { CELL, entryAt, isSettled, placesNear, WORLDS } from "../../world/places.js";
import { nearest, prepareUnique, realize, reserve } from "../../world/plan.js";
import { steel, trial } from "./boss.js";
import { outcast } from "./heimkehr.js";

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

/** Was tief im Fels liegt, kommt unter festes Land: Das nächste passende Biom ist sonst womöglich ein tiefes Meer. */
const LAND = ["plains", "forest", "birch_forest", "taiga", "savanna", "meadow", "sunflower_plains", "desert", "roofed_forest"];
function underLand(kind, dimension) {
  for (const biome of LAND) {
    const at = dimension.calculateClosestBiomeFromSeed({ x: 0, y: 64, z: 0 }, `minecraft:${biome}`, { boundingSize: { x: 4000, y: 128, z: 4000 } });
    if (!at || Math.hypot(at.x, at.z) < 200) continue;
    const cx = Math.floor(at.x / CELL), cz = Math.floor(at.z / CELL);
    if (!isSettled("overworld", cx, cz) && !entryAt("overworld", cx, cz)) return reserve("overworld", kind, at.x, at.z);
  }
  return undefined;
}

/** Reist zum nächsten Bauwerk `kind` und wartet, bis es steht; `mark`: die Stelle des Blocks `core` darin, sonst die des Bewohners `guest`. Am Ende `home()` rufen. */
export async function journey({ ok, player, wait }, { realm, kind, core, guest, deep = false }) {
  const id = WORLDS[realm], { me } = await player({ mode: "Creative" }), body = steel(me);
  await wait(60);
  await prepareUnique();                                                                    // (vorher baut der Bauhof in einer neuen Welt nichts)
  const place = deep ? underLand(kind, world.getDimension(id)) : await nearest(kind, world.getDimension(id), { x: 0, y: 80, z: 0 });
  if (!ok(place, `${kind}: nicht zu finden`)) return undefined;
  const steps = [];
  watchBuilding(text => steps.push(text));
  const goal = { x: place.x + 30, y: realm === "overworld" ? 200 : 90, z: place.z + 30 }, here = () => placesNear(id, { x: place.x, z: place.z }, 400, kind)[0];
  if (/overworld|nether|end/.test(realm)) me.teleport(goal, { dimension: world.getDimension(id) });
  else await ask("travel", { player: me, to: id, at: goal });
  // (was der Weltgenerator setzt, meldet sich, sobald sein Land da ist. Ein wirklicher Spieler lädt es beim Hingehen, ein Probenspieler nicht)
  if (place.entry.g) await realize(place);
  for (let i = 0; i < 120 && !here(); i++) await wait(20);
  const built = here();
  watchBuilding(undefined);
  if (!ok(built, `${kind}: steht nach zwei Minuten nicht (${JSON.stringify(place.entry)}: ${steps.filter(s => /später|lädt nicht/.test(s) || s.includes(kind)).slice(-12).join(" / ")}; zuletzt: ${steps.slice(-6).join(" / ")})`)) return undefined;
  const { dimension } = me, area = `kaw_ort_${kind}`, spot = core ? built.marks(core)[0] : built.people().find(p => p.id === `kingdomsatwar:${guest}`);
  if (!ok(spot, `${kind}: ${core ?? guest} fehlt im Muster`)) return undefined;
  const mark = { x: Math.floor(spot.x), y: Math.floor(spot.y), z: Math.floor(spot.z) };
  // (gerade gibt der Bauhof dieses Land frei: Im selben Augenblick wieder verlangt, käme es nie an)
  await wait(20);
  dimension.runCommand(`tickingarea add circle ${mark.x} 0 ${mark.z} 3 ${area} true`);      // (simulierte Spieler laden in der Oberwelt nichts nach)
  return { me, body, dimension, mark, home: () => dimension.runCommand(`tickingarea remove ${area}`) };
}

/** `stand(nah, fern)`: eine freie Stelle in Sichtweite seines Platzes, so weit von ihm. */
export const standBy = (dimension, home) => (near, far) => {
  for (let i = 0; i < 80; i++) {
    const a = Math.random() * Math.PI * 2, r = near + Math.random() * (far - near), p = { x: home.x + Math.cos(a) * r, y: home.y + 1.5, z: home.z + Math.sin(a) * r }, y = groundY(dimension, p, 1.5, 7);
    if (y !== undefined && y < home.y + 3.2 && clear(dimension, { ...p, y: y + 0.3 }, { ...p, y: y + 2 }) && clear(dimension, { ...p, y: y + 1.6 }, { ...home, y: home.y + 1.5 })) return { ...p, y };
  }
  return undefined;
};

/**
 * Ein Hüter (oder ein Mini-Boss, dann ohne `core`) in seinem echten Bauwerk: hinreisen, es entsteht, er schläft an seinem Platz, erwacht, kämpft frei
 * zwischen dessen Mauern, fällt, und der Platz (`core`: sein Block) merkt es sich.
 */
export async function visit(t, name, { realm, kind, core, deep, last = "defeated", hangs = 0, off = 1, seconds = 30 }) {
  const { ok, equal, wait } = t, trip = await journey(t, { realm, kind, core, deep, guest: name });
  if (!trip) return;
  const { me, body, dimension, mark } = trip;
  const find = () => allBosses().find(b => b.name === name && flat(b.pos, mark) < 40);
  me.teleport({ x: mark.x + 0.5, y: mark.y + 14, z: mark.z + 0.5 });
  let boss;
  for (let i = 0; i < 80 && !(boss = find()); i++) {
    await wait(5);
    if (i % 4 === 0) me.teleport({ x: mark.x + 0.5, y: mark.y + 14, z: mark.z + 0.5 });
  }
  if (!ok(boss, `${name}: erscheint nicht (${dimension.getBlock(mark)?.typeId} bei ${JSON.stringify(mark)})`)) return;
  // (sonst fällt ihm der Spieler auf den Kopf und schiebt ihn von seinem Platz: Im Kreativmodus weckt er ihn nicht)
  me.teleport({ x: mark.x + 9.5, y: mark.y + 14, z: mark.z + 0.5 });
  // so schläft er: an seinem Platz, auf festem Boden, nicht im Fels
  const drift = [];
  for (let i = 0; i < 15; i++) {
    const { x, y, z } = boss.pos, here = [x - boss.home.x, y - boss.home.y, z - boss.home.z].map(v => v.toFixed(1)).join("/");
    if (drift.at(-1) !== here) drift.push(here);
    await wait(2);
  }
  const { home, body: shape } = boss, spot = p => `${(p.x - mark.x - 0.5).toFixed(1)}/${(p.y - mark.y).toFixed(1)}/${(p.z - mark.z - 0.5).toFixed(1)}`;
  const floor = groundY(dimension, { ...home, y: home.y + 0.6 }, 0.6, 6), rock = [0.15, 0.5, 0.85].map(k => dimension.getBlock({ x: boss.pos.x, y: boss.pos.y + shape.height * k, z: boss.pos.z })).filter(b => isFirm(b) && !/slab|stairs/.test(b.typeId)).map(b => b.typeId);       // (der Gruftkönig sitzt)
  equal(boss.state, "sleep", `${name}: schläft nicht`);
  equal(rock, [], `${name}: steckt fest`);
  ok(flat(boss.pos, home) < off && Math.abs(boss.pos.y - home.y - hangs) < 1, `${name}: nicht an seinem Platz (${spot(boss.pos)}, Heim ${spot(home)}; Weg ${drift.join(" ")}; bei ihm ${dimension.getEntities({ location: boss.pos, maxDistance: 5 }).map(e => e.typeId)})`);
  ok(boss.def.floats || floor !== undefined && Math.abs(floor - home.y) < 0.8, `${name}: kein Boden unter seinem Platz (${floor === undefined ? "keiner" : (floor - home.y).toFixed(2)})`);
  const stand = standBy(dimension, home), first = stand(4, 8);
  if (!ok(first, `${name}: nirgends Platz für einen Spieler`)) return;
  me.setGameMode("Survival");
  body.heal();
  me.teleport(first, { facingLocation: boss.center });
  for (let i = 0; i < 80 && !boss.fighting; i++) {
    // (hinter einem Mast oder von der Reling gerutscht sieht er ihn nicht: dann von einer anderen Stelle, wie es ein Spieler auch täte)
    if (i % 20 === 19 && boss.state === "sleep") me.teleport(stand(4, 8) ?? first, { facingLocation: boss.center });
    await wait(5);
  }
  if (!ok(boss.fighting, `${name}: erwacht nicht (${boss.state}, Spieler ${spot(me.location)})`)) return;
  // ein freier Kampf, nach der Hälfte im Zorn; der Spieler weicht aus
  const used = new Map(), trail = [];
  let art, wounds = 0, out = 0, low = 0, below = 0, sunk = 0, still = 0, before = boss.pos;
  body.take();
  for (let i = 0; i < seconds * 10 && boss.valid; i++) {
    await wait(2);
    if (!boss.valid) break;
    if (boss.attack && boss.attack !== art) used.set(boss.attack.name, (used.get(boss.attack.name) ?? 0) + 1);
    art = boss.attack;
    out = Math.max(out, flat(boss.pos, home));
    low = Math.min(low, boss.pos.y - home.y);
    below = boss.pos.y < home.y - 8 ? below + 2 : 0;
    sunk = Math.max(sunk, below);
    if (i % 10 === 9) body.heal(), wounds += body.take().length;
    if (i % 30 === 29) {
      trail.push(spot(boss.pos));
      if (!boss.attack && flat(boss.pos, before) < 0.4 && flat(me.location, boss.pos) > 9) still++;
      before = boss.pos;
      me.teleport(stand(3, 13) ?? first, { facingLocation: boss.center });
    }
    if (i === seconds * 5) boss.health.setCurrentValue(boss.health.effectiveMax * ((boss.def.phases?.[0] ?? 0.5) - 0.03));
  }
  console.warn(`[KAW] ${name} in ${kind}: ${[...used].map(([n, k]) => `${n}×${k}`).join(" ")} | ${boss.data.hits ?? 0} Treffer, ${wounds} Wunden, Akt ${boss.phase} | Heim ${spot(home)}, Weg ${trail.join(" ")}`);
  if (!ok(boss.valid, `${name}: verschwunden`)) return;
  ok(used.size >= 3 && (boss.data.hits ?? 0) + wounds > 0, `${name}: kämpft nicht (${used.size} Künste)`);
  ok(boss.phase >= 2, `${name}: kein zweiter Akt (${boss.phase})`);
  ok(still < 3, `${name}: kommt nicht vom Fleck (${still}-mal)`);
  // (abrutschen darf er, von einem Turm im Leeren leicht: Dann steht er gleich wieder oben)
  ok(out < (boss.def.leash ?? boss.reach) + 1 && sunk < 40, `${name}: hat seinen Platz verlassen (${out.toFixed(1)} weit, ${low.toFixed(1)} tief, ${sunk} Ticks lang unter ihm)`);
  // stürzt er ins Bodenlose, steht er gleich wieder an seinem Platz (boss/core/home.js)
  for (let i = 0; i < 40 && boss.transition > 0; i++) await wait(5);
  if (boss.fighting) await outcast(t, [boss], { down: 60 }, { each: () => (body.heal(), Math.abs(me.location.y - home.y) > 8 && me.teleport(first)) });
  // der letzte Treffer
  for (let i = 0; i < 40 && boss.transition > 0; i++) await wait(5);
  if (boss.attack) boss.endAttack();
  boss.shield(undefined);
  await wait(2);
  boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  const at = boss.pos;
  me.teleport(stand(10, 16) ?? first);
  for (let i = 0; i < 300 && boss.valid; i++) await wait(1);
  ok(!boss.valid, `${name}: fällt nicht`);
  // (Tick für Tick: In der Lava des Nethers verbrennt manches gleich)
  let loot = 0;
  for (let i = 0; i < 12; i++) {
    loot = Math.max(loot, dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 30 }).length);
    await wait(1);
  }
  if (core) equal(dimension.getBlock(mark)?.permutation.getState("kaw:phase"), last, `${name}: sein Platz weiß nichts vom Sieg`);
  ok(loot > 0, `${name}: keine Beute`);
  trip.home();
}
