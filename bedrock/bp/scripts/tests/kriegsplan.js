// Geplante Kriege (war/plans): der Rat in einer echten Burg – belauscht und gesprengt –, Späher und Brief, das Heerlager weit draußen, Vorräte, Angriff in Kolonnen, Rückzug, zweiter
// Sturm, Sieg, Abbau; was das den Server kostet. Dazu Kriegshund und Streitwagen (war/reich/hound.js, chariot.js).
import { system, world } from "@minecraft/server";
import { afterDamage } from "../core/damage.js";
import { fullLife, life } from "../war/fighter.js";
import { load } from "../war/reich/beings.js";
import { castlePlace, obstacle, postsOf } from "../war/realm/castle.js";
import { throneOf } from "../war/reich/dynasty.js";
import { realmsAround, realmOf, size } from "../war/realm/realms.js";
import { makeEnemy, reset } from "../war/realm/state.js";
import { muster, warriorsOf } from "../war/realm/warriors.js";
import { blocksOf, restore } from "../war/plans/camp.js";
import { HEARD, LETTER, book$, details, wars } from "../war/plans/common.js";
import { ambush } from "../war/plans/bounty.js";
import { call, dismiss, force, hurry, menOf } from "../war/plans/wars.js";
import { addTown } from "../town/state.js";
import { withLoaded } from "../world/load.js";
import { settleCell } from "../world/plan.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown } from "./lib/siedlung.js";
import { steel } from "./lib/boss.js";

const say = (...x) => console.warn(`[KAW] Krieg: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v))).join(" ")}`);
const clear = (dimension, at, far = 90) => dimension.getEntities({ location: at, maxDistance: far, excludeTypes: ["minecraft:player"] }).forEach(e => e.isValid && e.remove());
const taken = [];
afterDamage("Probe: Krieg", hit => {
  if (hit.target.typeId === "minecraft:player") taken.push({ by: hit.attacker?.typeId, n: Math.round(hit.amount * 10) / 10 });
});

probe("Krieg: Tiere", async ({ ok, player, dimension, at, wait }) => {
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { me } = await player({ at: spot }), body = steel(me), realm = realmOf("eisenmark");
  makeEnemy(realm.id, me.id);
  // ---- Hunde
  const hounds = [0, 1, 2].map(i => muster(dimension, "hound", realm, { x: at.x + 9, y: at.y, z: at.z - 3 + i * 3 }, {}, 90)), acts = {};
  await wait(5);
  for (const h of hounds) h.target = me;
  taken.length = 0;
  Object.assign(load, { ticks: 0, ms: 0, most: 0, count: 0 });
  let slow = 0;
  for (let i = 0; i < 500; i++) {
    if (i % 4 === 0) body.heal();
    if (i % 40 === 0) me.teleport(spot);
    if (me.getEffect("slowness")) slow++;
    for (const h of hounds) if (h.entity.isValid) acts[h.entity.getProperty("kingdomsatwar:tat")] = (acts[h.entity.getProperty("kingdomsatwar:tat")] ?? 0) + 1;
    await wait(1);
  }
  say("Hunde:", taken.length, "Bisse", taken.slice(0, 8).map(t => t.n), "Bilder", acts, `langsam ${slow} von 500`, `${(load.ms / load.ticks).toFixed(2)} ms je Tick, höchstens ${load.most}`);
  ok(taken.length > 5 && acts[2] && acts[3], "die Hunde springen oder beißen nicht");
  hounds[0].entity.applyDamage(30, { cause: "entityAttack", damagingEntity: me });
  await wait(2);
  say("Hund nach einem Hieb", hounds[0].man._way, Math.round(life(hounds[0])), "von", fullLife(hounds[0]));
  hounds.forEach(h => h.entity.applyDamage(3000, { cause: "entityAttack", damagingEntity: me }));
  await wait(30);
  ok(hounds.every(h => !h.entity.isValid), "ein Hund bleibt liegen");
  clear(dimension, at);
  // ---- Streitwagen: auf einem ebenen Feld
  for (const [x, z] of [[-48, -48], [1, -48], [-48, 1], [1, 1]]) dimension.runCommand(`fill ${at.x + x} ${at.y - 1} ${at.z + z} ${at.x + x + 48} ${at.y - 1} ${at.z + z + 48} grass_block`);
  const car = muster(dimension, "chariot", realm, { x: at.x + 26, y: at.y, z: at.z }, {}, 90);
  await wait(30);
  const seat = car.man._crew.map(g => {
    const p = g.entity.location, q = car.entity.location, a = car.entity.getRotation().y * Math.PI / 180, dx = p.x - q.x, dz = p.z - q.z;
    return `${g.role.id}${g.man._reins ? " (lenkt)" : ""}: vor ${(-Math.sin(a) * dx + Math.cos(a) * dz).toFixed(2)}, links ${(Math.cos(a) * dx + Math.sin(a) * dz).toFixed(2)}, hoch ${(p.y - q.y).toFixed(2)}`;
  });
  say("Wagen:", seat);
  ok(seat.length === 2, "Lenker und Schütze fehlen");
  car.target = me;
  taken.length = 0;
  Object.assign(load, { ticks: 0, ms: 0, most: 0, count: 0 });
  let top = 0, reared = 0;
  const way = [];
  for (let i = 0; i < 700 && car.entity.isValid; i++) {
    if (i % 4 === 0) body.heal();
    if (i % 40 === 0) me.teleport(spot);
    top = Math.max(top, Math.hypot(car.entity.getVelocity().x, car.entity.getVelocity().z));
    reared += car.entity.getProperty("kingdomsatwar:tat") === 1;
    if (i % 50 === 0) way.push(`${Math.round(car.entity.location.x - at.x)}/${Math.round(car.entity.location.z - at.z)}/${Math.round(car.entity.location.y - at.y)}`);
    await wait(1);
  }
  say("Fahrt:", way.join(" "), `überrannt ${car.man.overrun}, Tempo ${top.toFixed(2)}, gestiegen ${reared} Ticks`, "Treffer", Object.entries(taken.reduce((o, t) => ((o[t.by] = (o[t.by] ?? 0) + 1), o), {})), `${(load.ms / load.ticks).toFixed(2)} ms je Tick, höchstens ${load.most}`);
  ok(top > 0.3 && car.man.overrun > 0, "der Wagen überrennt niemanden");
  car.man._crew[0]?.entity.applyDamage(3000, { cause: "entityAttack", damagingEntity: me });
  await wait(60);
  say("nach dem Tod des Lenkers:", car.man._crew.map(g => g.role.id + (g.man._reins ? " lenkt" : "")));
  car.entity.applyDamage(5000, { cause: "entityAttack", damagingEntity: me });
  await wait(10);
  ok(car.entity.isValid && car.entity.getProperty("kingdomsatwar:tat") === 2, "er bricht nicht");
  await wait(60);
  const left = warriorsOf(realm.id);
  say("übrig:", left.map(f => `${f.role.id} auf ${(f.entity.location.y - at.y).toFixed(1)}`));
  ok(!car.entity.isValid && left.length === 1 && !left[0].man.aboard(), "der Schütze kämpft nicht zu Fuß weiter");
  clear(dimension, at);
  for (const [x, z] of [[-48, -48], [1, -48], [-48, 1], [1, 1]]) dimension.runCommand(`fill ${at.x + x} ${at.y - 1} ${at.z + z} ${at.x + x + 48} ${at.y - 1} ${at.z + z + 48} air`);
  reset(realm.id);
}, { seconds: 240 });

probe("Krieg: Lager und Sturm", async ({ ok, equal, player, dimension, wait }) => {
  const spot = { x: 2.5, y: 120, z: 2.5 }, { me } = await player({ at: spot }), body = steel(me);
  const town = newTown(me, dimension, { x: 0, y: 120, z: 0 }, "Probstadt"), meadow = async (box, block) => {
    await withLoaded(dimension, box, async () => {
      for (let x = box.x0; x <= box.x1; x += 32) for (let z = box.z0; z <= box.z1; z += 32) {
        dimension.runCommand(`fill ${x} 116 ${z} ${Math.min(box.x1, x + 31)} 119 ${Math.min(box.z1, z + 31)} ${block}`);
        await wait(1);
      }
    }, "probe");
  };
  const east = { x0: 56, z0: -38, x1: 132, z1: 38 };
  await meadow(east, "grass_block");
  await meadow({ x0: -56, z0: -56, x1: 55, z1: 56 }, "grass_block");
  dimension.runCommand("setblock 0 120 0 kingdomsatwar:town_banner");
  makeEnemy("eisenmark", me.id);
  makeEnemy("rabenstein", me.id);
  // ---- Späher und Brief
  world.setTimeOfDay(3000);
  const war = force(me.id, town, ["eisenmark", "rabenstein"], "scouts", 150);
  Object.assign(war, { sides: [0, 120], since: war.since - 1000, due: war.due + 100000 });
  await wait(45);
  const scouts = menOf(war);
  say("Späher", scouts.map(f => [f.role.id, Math.round(f.entity.location.x), Math.round(f.entity.location.z)]));
  if (ok(scouts.length > 0, "keine Späher")) {
    scouts[0].entity.applyDamage(3000, { cause: "entityAttack", damagingEntity: me });
    await wait(70);
    const books = dimension.getEntities({ type: "minecraft:item", location: spot, maxDistance: 90 }).map(e => e.getComponent("minecraft:item").itemStack).filter(s => /book/.test(s.typeId));
    equal([war.known & LETTER, war.total, books.length], [LETTER, 141, 1], "Brief des Spähers");
    say("Brief:", books[0]?.typeId, books[0]?.nameTag ?? "", books[0]?.getComponent("minecraft:book")?.contents?.length ?? 0, "Seiten");
  }
  // ---- das Lager
  hurry(war);
  const began = Date.now();
  for (let i = 0; i < 600 && (war.stage !== "camp" || war.building); i++) await wait(2);
  say("Lager", war.camp ?? "keins", `nach ${Math.round((Date.now() - began) / 1000)} s`, blocksOf(war), "Blöcke", war.supplies.length, "Vorräte", war.men.length, "Wachen");
  if (ok(!!war.camp, "kein Lager")) {
    ok(blocksOf(war) > 500 && war.supplies.length === 4 && war.men.length >= 14, "Lager unvollständig");
    const [cx, cy, cz] = war.camp;
    me.setGameMode("Creative");                                              // (die Lagerwache schießt gut)
    me.teleport({ x: cx - 24, y: cy + 14, z: cz });
    me.addEffect("slow_falling", 400, { showParticles: false });
    await wait(60);
    const men = menOf(war), kinds = {};
    for (let x = -15; x <= 15; x++) for (let z = -15; z <= 15; z++) for (let y = 0; y < 9; y++) {
      const id = dimension.getBlock({ x: cx + x, y: cy + y, z: cz + z })?.typeId;
      if (id && id !== "minecraft:air") kinds[id] = (kinds[id] ?? 0) + 1;
    }
    say("im Lager", men.map(f => f.role.id).join(","), kinds);
    ok(men.length >= 12 && kinds["kingdomsatwar:eisenmark_banner"] && kinds["kingdomsatwar:rabenstein_banner"] && kinds["kingdomsatwar:tent"] >= 8, "es fehlt etwas im Lager");
    const chest = dimension.getBlock({ x: war.supplies[0][0], y: war.supplies[0][1], z: war.supplies[0][2] })?.getComponent("minecraft:inventory")?.container;
    ok(chest && chest.emptySlotsCount < chest.size, "das Vorratsfass ist leer");
    const before = war.total;
    for (const [x, y, z] of war.supplies.slice(0, 2)) dimension.setBlockType({ x, y, z }, "minecraft:air");
    await wait(45);
    equal([war.supplies.length, war.total], [2, before - 2 * Math.round(before * 0.08)], "verbrannte Vorräte kosten Leute");
    me.teleport(spot);
    me.setGameMode("Survival");
    await wait(20);
  }
  // ---- der Sturm
  world.setTimeOfDay(23500);
  hurry(war);
  for (let i = 0; i < 100 && war.stage !== "assault"; i++) await wait(2);
  equal([war.stage, war.attempt], ["assault", 1], "der Angriff beginnt");
  Object.assign(load, { ticks: 0, ms: 0, most: 0, count: 0 });
  taken.length = 0;
  const roles = {}, start = Date.now(), tick = system.currentTick;
  let most = 0, worst = 0, last = Date.now();
  for (let i = 0; i < 1500 && war.stage === "assault"; i++) {
    if (i % 4 === 0) body.heal();
    if (i % 40 === 0) me.teleport(spot);
    if (i % 100 === 99) {
      const men = menOf(war);
      most = Math.max(most, men.length);
      for (const f of men) roles[f.role.id] = (roles[f.role.id] ?? 0) + 1;
    }
    await wait(1);
    worst = Math.max(worst, Date.now() - last);
    last = Date.now();
  }
  const ticks = system.currentTick - tick;
  say(`Sturm: höchstens ${most} im Feld, ${(load.ms / load.ticks).toFixed(2)} ms je Tick (höchstens ${load.most}), ${((Date.now() - start) / ticks).toFixed(1)} ms je Tick insgesamt, längster Tick ${worst} ms; ${taken.length} Treffer`, Object.entries(roles).map(([k, n]) => `${k} ${n}`).join(", "));
  ok(most >= 30 && (Date.now() - start) / ticks < 62, "zu wenige oder zu langsam");
  ok(taken.length > 20, "sie treffen kaum");
  // ---- Rückzug, zweiter Plan, Sieg
  const slay = async until => {
    for (let i = 0; i < 160 && !until(); i++) {
      for (const f of menOf(war)) if (f.entity.isValid && !f.man?._dying && !f.brain?.fate()) f.entity.applyDamage(9000, { cause: "entityAttack", damagingEntity: me });
      body.heal();
      if (i % 4 === 0) me.teleport(spot);
      await wait(11);
    }
  };
  await slay(() => war.stage === "regroup");
  say("Rückzug bei", war.fallen, "von", war.total, war.stage);
  equal(war.stage, "regroup", "sie ziehen sich nicht zurück");
  hurry(war);
  await wait(25);
  equal([war.stage, war.attempt, war.sides.length], ["assault", 2, 3], "der zweite Plan");
  await slay(() => !wars().includes(war));
  ok(!wars().includes(war), `der Krieg endet nicht: ${war.fallen} von ${war.total}, ${war.left} warten, ${war.men.length} im Feld`);
  say("Ende bei", war.fallen, "von", war.total, "Ruhe bis", book$().quiet[me.id]);
  // ---- Abbau
  await wait(20);
  let rest = await restore(true);
  for (let i = 0; i < 60 && rest < 0; i++) {                                 // (das Spiel räumt vielleicht schon selbst auf)
    await wait(10);
    rest = await restore(true);
  }
  say("Abbau, es fehlen noch", rest);
  equal(rest, 0, "das Lager bleibt stehen");
  await withLoaded(dimension, east, async () => {
    const odd = {};
    for (let x = 70; x <= 125; x++) for (let z = -34; z <= 34; z++) for (let y = 120; y < 130; y++) {
      const id = dimension.getBlock({ x, y, z })?.typeId;
      if (id && id !== "minecraft:air") odd[id] = (odd[id] ?? 0) + 1;
    }
    say("übrig vom Lager", odd);
    ok(Object.values(odd).reduce((a, b) => a + b, 0) < 12, "vom Lager bleibt zu viel stehen");
  }, "probe");
  // ---- Kopfgeld
  world.setTimeOfDay(15000);
  equal(ambush(me, realmOf("rabenstein")), 3, "drei Kopfgeldjäger");
  await wait(20);
  endTown(town);
  clear(dimension, spot, 120);
  await meadow(east, "air");
  await meadow({ x0: -56, z0: -56, x1: 55, z1: 56 }, "air");
  dimension.runCommand("fill -16 119 -16 16 119 16 stone");
  reset("eisenmark");
  reset("rabenstein");
}, { seconds: 420 });

probe("Krieg: Rat der Herrscher", async ({ ok, equal, player, dimension, wait }) => {
  const { me } = await player();
  let realm, place;
  for (const one of realmsAround(0, 0, 3000).filter(r => !r.great).sort((a, b) => size(b) - size(a) || Math.hypot(a.x, a.z) - Math.hypot(b.x, b.z)).slice(0, 5)) {
    reset(one.id);
    me.teleport({ x: one.x, y: 220, z: one.z });
    await settleCell("overworld", Math.floor(one.x / 256), Math.floor(one.z / 256));
    if ((place = castlePlace(one))) {
      realm = one;
      break;
    }
  }
  if (!ok(!!place, "keine Burg")) return;
  await world.tickingAreaManager.createTickingArea("kaw_rat", { dimension: place.dimension, from: { x: place.x - 40, y: 0, z: place.z - 40 }, to: { x: place.x + 40, y: 0, z: place.z + 40 } });
  for (let i = 0; i < 40 && place.entry.s < 3; i++) {
    me.teleport({ x: place.x, y: place.y + 60, z: place.z });
    await wait(20);
  }
  const { p, yaw } = postsOf(place, realm).find(({ role }) => role === "lord"), throne = { x: p[0] + 0.5, y: p[1], z: p[2] + 0.5 }, a = yaw * Math.PI / 180, hall = { x: throne.x - Math.sin(a) * 9, y: throne.y, z: throne.z + Math.cos(a) * 9 };
  // (die Besatzung in den neuen Truppen des Reichs)
  const guard = {};
  for (const f of warriorsOf(realm.id)) guard[f.role.id] = (guard[f.role.id] ?? 0) + 1;
  say("Burg", realm.id, realm.seat, "Besatzung", guard);
  me.setGameMode("Spectator");
  me.teleport(hall);
  await wait(20);
  // Er sitzt auf seinem Thron, und ein Zurückgekehrter (oder ein Erbe) nimmt dort wieder Platz
  const ruler = () => warriorsOf(realm.id, f => f.role.id === "lord" && !f.w.guest)[0], sits = async what => {
    for (let i = 0; i < 25 && ruler()?.brain.moveName() !== "sitzt"; i++) await wait(20);
    const f = ruler(), seat = f?.brain._throne;
    say(what, f?.brain.moveName(), "Treppe", seat?.pos ? ["x", "y", "z"].map(k => Number((f.entity.location[k] - seat.pos[k]).toFixed(2))) : "keine", "Blick", Math.round(f?.entity.getRotation().y ?? 0), yaw);
    equal(f?.brain.moveName(), "sitzt", `${what}: er sitzt nicht`);
  };
  await sits("Thron:");
  ruler().entity.remove();
  throneOf(realm.id).vacant = true;
  equal(obstacle(place, realm, me)?.text?.[0], "§c", "wer nur fort ist, lebt");
  await sits("Zurück:");
  equal([throneOf(realm.id).vacant, warriorsOf(realm.id, f => f.role.id === "lord").length], [false, 1], "genau einer sitzt dort");
  // (weit fort: Wo kein Banner steht, vergeht eine Siedlung, sobald ihr Land geladen ist)
  const town = addTown({ owner: me.id, ownerName: me.name, name: "Probstadt", dim: dimension.id, banner: [Math.floor(hall.x) + 900, Math.floor(hall.y), Math.floor(hall.z)] });
  makeEnemy(realm.id, me.id);
  makeEnemy("eisenmark", me.id);
  makeEnemy("dornfels", me.id);
  const war = call(me, town, 105);
  if (!ok(!!war, "kein Krieg")) return;
  war.allies = [realm.id, "eisenmark", "dornfels"];
  war.due = war.since + 8000;
  await wait(60);
  const guests = warriorsOf("eisenmark", f => f.w.guest).concat(warriorsOf("dornfels", f => f.w.guest));
  say("Gäste", guests.map(f => [f.realm.id, ...["x", "y", "z"].map(k => Number((f.entity.location[k] - throne[k]).toFixed(1)))]), "Vorhaben", details(war));
  equal(guests.length, 2, "zwei Gäste");
  ok(guests.every(f => Math.abs(f.entity.location.y - throne.y) <= 2 && Math.hypot(f.entity.location.x - throne.x, f.entity.location.z - throne.z) < 6), "die Gäste stehen nicht in der Halle");
  for (let i = 0; i < 36 && !(war.known & HEARD); i++) {
    me.teleport(hall);
    await wait(20);
  }
  ok(war.known & HEARD, `nichts gehört (${war.heard})`);
  // wer die Hand gegen einen Gast erhebt, sprengt den Rat
  me.setGameMode("Survival");
  const before = [war.allies.length, war.total];
  guests[0]?.entity.applyDamage(5, { cause: "entityAttack", damagingEntity: me });
  await wait(10);
  say("gesprengt", war.disturbed, before, "->", [war.allies.length, war.total]);
  ok(war.disturbed && war.allies.length === 2 && guests.every(f => !f.entity.isValid), "der Rat tagt weiter");
  dismiss(war);
  endTown(town);
  me.setGameMode("Creative");
  world.tickingAreaManager.removeTickingArea("kaw_rat");
  for (const id of [realm.id, "eisenmark", "dornfels"]) reset(id);
}, { seconds: 300 });
