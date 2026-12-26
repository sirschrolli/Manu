// Gegenprobe der Siedlung: drei Tage auf gewachsenem Land statt auf einer ebenen Platte, vierfach gerafft, und der Herr sieht zu. Ein Spieler hat
// gebaut, wie Spieler bauen – ein Zaun mit Toren um das Banner, ein Graben, eine Stufe von zwei Blöcken, eine Hecke. Bleibt jemand hängen? Muss jemand
// versetzt werden? Liegt nachts jeder im Bett, arbeitet er am Morgen wieder? Bleiben die Felder heil und die Tore zu?
// Läuft nur, wenn man sie nennt: --proben siedlung_tage (etwa 18 Minuten)
import { system, world } from "@minecraft/server";
import { bodyOf } from "../../core/mind.js";
import { dist } from "../../core/vec.js";
import { course, tally, trouble, walking } from "../../core/walk.js";
import { clearing, ground } from "../../story/ambush.js";
import { rescues } from "../../town/catchup.js";
import { doubts, laid } from "../../town/doorsteps.js";
import { citizensOf, idleReason, spawnCitizen, workHours } from "../../town/citizens.js";
import { grow } from "../../town/jobs/lumberjack.js";
import { alarm } from "../../town/life.js";
import { bounds, inside, planOf, spot } from "../../town/plans.js";
import { check, startSite } from "../../town/sites.js";
import { clock, P, today } from "../../town/state.js";
import { Relief, groundAt, isNatural } from "../../world/ground.js";
import { withLoaded } from "../../world/load.js";
import { CELL, placesNear, settle } from "../../world/places.js";
import { probe } from "../lib/probe.js";
import { endTown, newTown, raise, storage } from "../lib/siedlung.js";

const FAST = 4, DAY = 24000, DAYS = 3, REACH = 62;
const PEOPLE = ["builder", "builder", "farmer", "farmer", "farmer", "lumberjack", "lumberjack", "miner", "miner", "miner", "smith", "merchant", "innkeeper", "glassblower"];
const HOUSES = [["field", 0], ["field", 1], ["lumber_hut", 1], ["townhouse", 0], ["mine", 1], ["townhouse", 1], ["smithy", 1], ["market", 1], ["tavern", 1], ["lumber_hut", 3], ["field", 3], ["house", 8], ["glassworks", 1]];
const say = text => console.warn(`[KAW] ${text}`), round = p => `${p.x.toFixed(1)} ${p.y.toFixed(1)} ${p.z.toFixed(1)}`;

probe("siedlung_tage", async ({ ok, player, dimension, wait }) => {
  world.setAbsoluteTime(DAY * 10 + 23000);
  const { me } = await player({ mode: "Creative" });
  // Welches Land? Hügelig darf es sein, aber alle zwölf Häuser müssen Platz finden: das erste ohne See
  const lands = [];
  for (const [x, z] of [[0, 0], [2000, 0], [0, 2000], [-2000, 0], [0, -2000], [3000, 3000], [-3000, 3000], [3000, -3000]]) for (const id of ["plains", "savanna"]) {
    const found = dimension.calculateClosestBiomeFromSeed({ x, y: 64, z }, `minecraft:${id}`, { boundingSize: { x: 1800, y: 128, z: 1800 } });
    if (found && !lands.some(one => Math.hypot(one.x - found.x, one.z - found.z) < 400)) lands.push(found);
  }
  for (const [i, land] of lands.entries()) if (await visit(land, i === lands.length - 1)) return;

  /** Zieht dorthin; `false`: Das Land taugt nicht. */
  async function visit(land, last) {
  // (Der Bauhof der Welt ist hier schon gewesen: Sonst stellte er in diesen Tagen ein Räuberlager mitten auf die Felder.)
  const cells = v => [Math.floor((v - REACH - 60) / CELL), Math.floor((v + REACH + 60) / CELL)], [cx0, cx1] = cells(land.x), [cz0, cz1] = cells(land.z);
  for (let cx = cx0; cx <= cx1; cx++) for (let cz = cz0; cz <= cz1; cz++) settle("overworld", cx, cz);
  me.teleport({ x: land.x + 0.5, y: 160, z: land.z + 0.5 });
  return withLoaded(dimension, { x0: land.x - REACH - 40, z0: land.z - REACH - 40, x1: land.x + REACH + 40, z1: land.z + REACH + 40 }, async () => {
    const view = new Relief(dimension).survey(land.x - 56, land.z - 56, land.x + 56, land.z + 56, 8);
    say(`Land bei ${land.x} ${land.z}: Wasser ${view.water.toFixed(2)}, gebaut ${view.built.toFixed(2)}, Höhen ${view.low}..${view.high} (${view.spread})`);
    if (!last && (view.none || view.water > 0.02 || view.built > 0.03 || view.spread > 16)) return false;
    await live(land);
    return true;
  }, "tage");
  }

  async function live(land) {
    const banner = clearing(dimension, land.x, land.z, 5, 40), at = banner;
    if (!ok(at, "kein Platz für das Banner")) return;
    me.teleport({ x: at.x + 0.5, y: at.y + 13, z: at.z + 0.5 });
    const id = p => dimension.getBlock(p)?.typeId.replace(/^.*:/, ""), pile = p => [-1, 0, 1].map(dy => id({ x: p.x, y: Math.floor(p.y + 0.01) + dy, z: p.z })).join("/");
    const town = newTown(me, dimension, at, "Bergdorf");
    storage(town, dimension, { x: at.x, y: at.y, z: at.z + 2 }, [...Array(10).fill(["oak_planks", 64]), ...Array(8).fill(["cobblestone", 64]), ["iron_ingot", 64], ["bread", 64], ["bread", 64], ["bread", 64], ["bread", 64]]);
    // --- Häuser rings um das Banner, jedes auf der Höhe, die das Land dort hat, und nur, wo das Spiel es auch einem Spieler erlaubt
    const fits = b => check({ ...town, people: Array(40).fill({}), sites: [] }, b, dimension) === "placed";
    let placed = 0, steep = 0;
    for (let ring = 21; ring <= 60 && placed < HOUSES.length; ring += 19) {
      const n = Math.floor(ring * 6.28 / 21);
      for (let i = 0; i < n && placed < HOUSES.length; i++) {
        const a = i / n * Math.PI * 2 + ring, x = Math.round(at.x + Math.cos(a) * ring), z = Math.round(at.z + Math.sin(a) * ring), here = ground(dimension, x, z);
        const round_ = [[7, 7], [-7, 7], [7, -7], [-7, -7]].map(([dx, dz]) => ground(dimension, x + dx, z + dz));
        if (!here || round_.some(g => !g) || Math.abs(here.y - at.y) > 14) continue;
        const slope = Math.max(...round_.map(g => Math.abs(g.y - here.y))), [type, d] = HOUSES[placed];
        if (slope > 5 || !fits({ type, d, r: i % 4, at: [x, here.y, z] })) continue;
        const b = await raise(town, { type, d, r: i % 4, at: [x, here.y, z] }, wait);
        if (b) placed++, steep = Math.max(steep, slope);
      }
    }
    say(`Siedlung bei ${at.x} ${at.y} ${at.z} (${dimension.getBiome(at)?.id}): ${placed} Gebäude, größter Hang ${steep}`);
    ok(placed >= 9, `nur ${placed} Gebäude`);
    // --- was Spieler so bauen
    const put = (x, z, type, dy = 0) => {
      const g = ground(dimension, x, z);
      if (g) dimension.getBlock({ x: g.x, y: g.y + dy, z: g.z })?.setType(type);
      return g;
    };
    const gates = [];
    for (let i = -8; i <= 8; i++) for (const [x, z] of [[i, -8], [i, 8], [-8, i], [8, i]]) {
      if (Math.abs(i) === 8 && Math.abs(x) === 8 && Math.abs(z) === 8 && i < 0) continue;
      const gate = i === 0, g = put(at.x + x, at.z + z, gate ? "minecraft:fence_gate" : "minecraft:oak_fence");
      if (gate && g) gates.push(g);
    }
    for (const g of gates) {
      const block = dimension.getBlock(g);
      if (block?.typeId === "minecraft:fence_gate") block.setPermutation(block.permutation.withState("minecraft:cardinal_direction", Math.abs(g.x - at.x) > 4 ? "east" : "north"));
    }
    for (let i = -7; i <= 7; i++) if (i % 5) for (const dy of [-1, -2]) put(at.x + i, at.z + 12, "minecraft:air", dy);           // ein Graben, zwei tief, mit Übergängen
    for (let i = -6; i <= 6; i++) for (const dy of [0, 1]) put(at.x - 13, at.z + i, "minecraft:cobblestone", dy);                   // eine Mauer, zwei hoch
    for (let i = -6; i <= 6; i++) if (i !== 2) put(at.x + 13, at.z + i, "minecraft:oak_leaves");                                    // eine Hecke mit Lücke
    let trees = 0;
    for (let i = 0; i < 60 && trees < 8; i++) {
      const g = ground(dimension, at.x + Math.round(Math.random() * 80 - 40), at.z + Math.round(Math.random() * 80 - 40));
      if (g && !town.buildings.some(b => Math.hypot(b.at[0] - g.x, b.at[2] - g.z) < 9) && Math.hypot(g.x - at.x, g.z - at.z) > 15 && grow(dimension, g, "minecraft:oak_sapling")) trees++;
    }
    const spots = town.buildings.filter(b => b.type !== "field").map(b => b.at);
    for (let i = 0, made = 0; i < 40 && made < 2; i++) {
      const a = i * 2.4, r = 30 + i * 0.7, g = ground(dimension, at.x + Math.cos(a) * r, at.z + Math.sin(a) * r);
      const b = g && { type: "house", d: made ? 3 : 8, r: made, at: [g.x, g.y, g.z] };
      if (g && Math.abs(g.y - at.y) < 8 && !spots.some(s => Math.hypot(s[0] - g.x, s[2] - g.z) < 17) && !town.sites.some(s => Math.hypot(s.at[0] - g.x, s.at[2] - g.z) < 17) && fits(b)) startSite(town, b), made++;
    }
    for (const job of PEOPLE) {
      const p = spawnCitizen(town, job);
      if (p) p.fed = today();
      await wait(2);
    }
    await wait(60);
    const crew = () => citizensOf(town), all = town.people.length;
    // der Ackerboden jedes Felds, so wie er jetzt daliegt
    const fields = town.buildings.filter(b => b.type === "field"), soil = () => fields.reduce((n, b) => {
      for (let x = -9; x <= 9; x++) for (let z = -9; z <= 9; z++) for (let y = -2; y <= 2; y++) if (id({ x: b.at[0] + x, y: b.at[1] + y, z: b.at[2] + z }) === "farmland") n++;
      return n;
    }, 0);
    const acre = soil();
    say(`${all} Leute, ${town.people.filter(p => p.bed).length} mit Bett, ${town.people.filter(p => p.work).length} mit Werkstatt, ${town.sites.length} Baustellen, ${trees} Bäume, ${acre} Ackerboden, ${gates.length} Tore`);

    // --- drei Tage, jede halbe Sekunde nachgesehen
    const seen = new Map(), hung = [], pushed = [], from = today(), first = { ...tally }, days = Array.from({ length: DAYS }, () => ({ bed: 0, late: undefined, work: 0, idle: [], all, awake: [], open: 0 }));
    const cut = new Set(), doubt = [];                                    // Häuser, in die jemand versetzt werden musste
    doubts.tell = text => doubt.push(text);
    trouble.tell = (walk, what) => {
      const house = town.buildings.find(b => inside(bounds(b), { x: Math.floor(walk.to.x), y: Math.floor(walk.to.y), z: Math.floor(walk.to.z) }, 1));
      if (house) cut.add(house);
      const body = bodyOf(walk.entity), p = walk.from ?? walk.entity.location, way = (walk.points ?? []).slice(Math.max(0, walk.index - 1), walk.index + 2).map(q => `${round(q)} [${pile(q)}]${q.gate ? " Tür" : ""}`);
      pushed.push(`${body?.me?.job} (${body?.doing}) um ${clock()} ${what}; stand bei ${round(p)} [${pile(p)}], Weg ${way.join(" -> ")}, Ziel ${round(walk.to)} [${pile(walk.to)}]`);
    };
    // Wer stört den Frieden? (Ungeheuer erscheinen nicht, aber das Land ringsum hat seine eigenen Bewohner.)
    const blows = new Map(), alarms = [], note = key => blows.set(key, (blows.get(key) ?? 0) + 1);
    const hurts = world.afterEvents.entityHurt.subscribe(({ hurtEntity, damageSource: { cause, damagingEntity, damagingProjectile } }) => {
      if (hurtEntity.isValid && hurtEntity.typeId === "kingdomsatwar:citizen") note(`${cause} durch ${damagingEntity?.isValid ? damagingEntity.typeId : damagingProjectile?.isValid ? damagingProjectile.typeId : "nichts"}: ${bodyOf(hurtEntity)?.me?.job} (${bodyOf(hurtEntity)?.doing}) um ${clock()} bei ${round(hurtEntity.location)} auf ${id({ ...hurtEntity.location, y: hurtEntity.location.y - 0.5 })}`);
    });
    const bangs = world.afterEvents.explosion.subscribe(({ source }) => note(`Explosion von ${source?.isValid ? source.typeId : "nichts"}`));
    let rang = false;
    const driven = {}, jumps = [];
    let last = world.getAbsoluteTime();
    const timer = system.runInterval(() => world.setAbsoluteTime(world.getAbsoluteTime() + FAST), 1);
    const start = system.currentTick;
    try {
      while (world.getAbsoluteTime() < DAY * (from + DAYS + 1) + 2500 && system.currentTick - start < 24000) {
        await wait(10);
        // Gemessen wird der Alltag: Wer hier ringsum haust (ein Räuberlager in Sichtweite), bleibt fort. Den Überfall misst ueberfall.js.
        for (const family of ["kaw_bandit", "monster"]) for (const e of dimension.getEntities({ location: at, maxDistance: 110, families: [family] })) driven[e.typeId] = (driven[e.typeId] ?? 0) + 1, e.remove();
        const day = today() - from - 1, time = clock(), mark = days[day], real = world.getAbsoluteTime();
        if (Math.abs(real - last - 10 * (FAST + 1)) > 120) jumps.push(`${last} -> ${real} (Tag ${day}, die wahre Uhr ${time})`);
        last = real;
        if (alarm(town) !== rang) {
          rang = !rang;
          const near = {};
          for (const e of dimension.getEntities({ location: at, maxDistance: 70, excludeTypes: ["kingdomsatwar:citizen", "minecraft:item"] })) near[e.typeId.replace(/^.*:/, "")] = (near[e.typeId.replace(/^.*:/, "")] ?? 0) + 1;
          alarms.push(`${rang ? "Alarm" : "Ruhe"} an Tag ${day} um ${time}${rang ? `: ${JSON.stringify(near)}` : ""}`);
        }
        for (const body of crew()) {
          const p = { ...body.entity.location }, w = seen.get(body.id) ?? { at: p, still: 0, total: 0 };
          seen.set(body.id, w);
          if (!walking(body.entity) || dist(p, w.at) > 0.4) w.at = p, w.still = 0;
          else {
            w.total++;
            if (++w.still === 16) {
              const c = course(body.entity);
              hung.push(`${body.me.name} (${body.me.job}, ${body.doing}) Tag ${day} um ${time} bei ${round(p)} [${pile(p)}], Ziel ${c && round(c.to)} [${c && pile(c.to)}], Punkt ${c?.index}/${c?.points?.length}${c?.points?.[c.index] ? ` ${round(c.points[c.index])} [${pile(c.points[c.index])}]` : ""}, steht ${c?.stuck}, gesucht ${c?.tries}`);
            }
          }
        }
        if (!mark) continue;
        const lying = crew().filter(b => b.resting === 1);
        if (time > 13400 && time < 13600) mark.bed = Math.max(mark.bed, lying.length);
        if (time > 15500 && time < 22000 && mark.late === undefined) {
          mark.late = lying.length;
          mark.all = crew().length;                                       // (über Nacht zieht auch einmal jemand Neues ein)
          mark.awake = crew().filter(b => b.resting !== 1 || dist(b.entity.location, P(b.me.bed ?? town.banner)) > 2.5).map(b => `${b.me.job} (${b.doing}, ruht ${b.resting}) bei ${round(b.entity.location)}, Bett ${b.me.bed}`);
          mark.open = gates.filter(g => dimension.getBlock(g)?.permutation.getState("open_bit")).length;
        }
        if (time > 1200 && time < 1500) {
          const idle = crew().filter(b => !(workHours(b.me) && b.doing?.startsWith("arbeit") && !idleReason(town, b.me, b)));
          if (crew().length - idle.length > mark.work) mark.work = crew().length - idle.length, mark.idle = idle.map(b => `${b.me.job}: ${idleReason(town, b.me, b) ?? b.doing}`);
        }
      }
    } finally {
      system.clearRun(timer);
      world.afterEvents.entityHurt.unsubscribe(hurts);
      world.afterEvents.explosion.unsubscribe(bangs);
      trouble.tell = undefined;
      doubts.tell = undefined;
    }
    // Warum kam niemand zu Fuß hinein? Das Land ringsum von oben (Höhe über der Schwelle; ^ ist die Tür nach draußen) und der Schnitt vor der Tür
    for (const b of [...cut].slice(0, 3)) {
      const door = spot(b, planOf(b).door), back = spot(b, [planOf(b).door[0], 0, planOf(b).door[2] + 1]), dx = door.x - back.x, dz = door.z - back.z, box = bounds(b);
      say(`Haus ${b.type}/${b.d} bei ${b.at} r ${b.r}, Kasten ${box.x0}..${box.x1} ${box.z0}..${box.z1}, vor der Tür ${door.x} ${door.y} ${door.z}, hinaus ${dx} ${dz}`);
      for (let z = box.z0 - 12; z <= box.z1 + 12; z++) {
        let line = "";
        for (let x = box.x0 - 12; x <= box.x1 + 12; x++) {
          const g = groundAt(dimension, x, z), high = g ? g.y + 1 - door.y : NaN;
          line += x === door.x && z === door.z ? "^" : !g ? "?" : g.water ? "~" : !isNatural(g.id) ? (/stairs|cobble/.test(g.id) ? "=" : "#") : high === 0 ? "0" : high > 0 ? String.fromCharCode(96 + Math.min(26, high)) : String.fromCharCode(64 + Math.min(26, -high));
        }
        say(`Land ${String(z).padStart(5)} ${line}`);
      }
      for (let k = -2; k <= 11; k++) say(`Schnitt ${String(k).padStart(2)}: ${Array.from({ length: 13 }, (_, i) => (id({ x: door.x + dx * k, y: door.y - 6 + i, z: door.z + dz * k }) ?? "?").slice(0, 9)).join(" ")}`);
      for (const text of doubt.filter(text => { const [x, , z] = text.split(" ").map(Number); return x >= box.x0 - 2 && x <= box.x1 + 2 && z >= box.z0 - 2 && z <= box.z1 + 2; }).slice(0, 6)) say(`Suche ${text}`);
    }
    const moved = Object.fromEntries(Object.entries(tally).map(([key, n]) => [key, n - (first[key] ?? 0)]));
    days.forEach((mark, i) => say(`Tag ${i}: vormittags arbeiten ${mark.work} von ${mark.all}${mark.idle.length ? ` (nicht: ${mark.idle.join(", ")})` : ""}, um 13500 im Bett ${mark.bed}, um 15500 ${mark.late}, Tore offen ${mark.open}${mark.awake.length ? `; nicht im Bett: ${mark.awake.slice(0, 4).join("; ")}` : ""}`));
    say(`Gehen in ${DAYS} Tagen: ${JSON.stringify(moved)}, Baustelle angeschoben ${rescues.count}-mal; Ackerboden ${acre} -> ${soil()}; Gebäude ${town.buildings.length}, Baustellen ${town.sites.length}, Leute ${town.people.length}`);
    say(`Auf den Weg gewartet: im Mittel ${(moved.waited / Math.max(1, moved.searches)).toFixed(1)} Ticks je Suche`);
    say(`Stillstand beim Gehen (Sekunden): ${[...seen.values()].map(w => Math.round(w.total / 2)).sort((a, b) => b - a).join(" ")}`);
    say(`Stufen vor Türen: ${laid.join("; ") || "keine nötig"}`);
    if (jumps.length) say(`Sprünge der Uhr: ${jumps.slice(0, 6).join("; ")}`);
    say(`Bauwerke der Welt ringsum: ${placesNear(dimension, at, 160, undefined, true).map(one => `${one.kind} (${one.entry.s}) ${one.box.x0}..${one.box.x1} ${one.box.z0}..${one.box.z1}`).join("; ") || "keine"}`);
    if (Object.keys(driven).length) say(`Vertrieben: ${JSON.stringify(driven)}`);
    if (alarms.length || blows.size) say(`Unruhe: ${alarms.slice(0, 8).join("; ")}; Schläge ${JSON.stringify([...blows])}`);
    for (const line of hung.slice(0, 14)) say(`hängt: ${line}`);
    for (const line of pushed.slice(0, 24)) say(`Mühe: ${line}`);
    ok(!hung.length, `${hung.length}-mal blieb jemand acht Sekunden lang hängen`);
    ok(pushed.length <= DAYS, `${pushed.length}-mal wurde jemand versetzt`);
    for (const [i, mark] of days.entries()) ok(mark.late === mark.all, `Tag ${i}: um 15500 liegen nur ${mark.late} von ${mark.all} im Bett`);
    // wer am Vormittag nichts tut, hat wirklich nichts zu tun: der Baumeister ohne Baustelle, jemand ohne Werkstatt, der Holzfäller, der alles gefällt hat und Setzlinge zieht
    ok(days.every(mark => mark.idle.every(text => /no_project|no_workplace|no_tree/.test(text))), `vormittags ohne Grund untätig: ${days.map(mark => mark.idle.filter(text => !/no_project|no_workplace|no_tree/.test(text)).join(", ") || "niemand").join(" / ")}`);
    ok(soil() >= acre, `Ackerboden zertrampelt: ${acre} -> ${soil()}`);
    ok(days.every(mark => !mark.open), "nachts stehen Tore offen");
    ok(town.people.length >= all, `${all - town.people.length} Leute sind verschwunden`);
    endTown(town);
  }
}, { seconds: 1600 });
