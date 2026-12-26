// Echte Dörfer in der erzeugten Welt: Der Spieler reist hin, das Dorf entsteht mit seinen Leuten, und dann vergeht dort ein ganzer Tag, vierfach gerafft.
// Gehen alle an die Arbeit, auf den Dorfplatz und nachts ins eigene Bett? Bleibt jemand hängen? Kommen abends Reisende in die Herberge?
// (Proben: tests/lang/town_village.js, town_village2.js)
import { system, world } from "@minecraft/server";
import { probe } from "./probe.js";
import { around } from "./umgebung.js";
import { bodyOf, everyBody } from "../../core/mind.js";
import { dist } from "../../core/vec.js";
import { course, tally, trouble, walking } from "../../core/walk.js";
import { P, clock } from "../../town/state.js";
import { doubts, laid } from "../../town/doorsteps.js";
import { registers } from "../../town/inn.js";
import { odds } from "../../town/villageinn.js";
import { TRAVELER } from "../../town/travelers.js";
import { VILLAGER } from "../../town/villagers.js";
import { withLoaded } from "../../world/load.js";
import { nearest, realize, reserve } from "../../world/plan.js";
import { PEOPLED } from "../../world/places.js";

const FAST = 6, DAY = 24000, say = text => console.warn(`[KAW] ${text}`);
const round = p => `${p.x.toFixed(1)} ${p.y.toFixed(1)} ${p.z.toFixed(1)}`;

/** Reist hin und wartet, bis es steht und bewohnt ist. */
export async function visit(kind, me, wait, look, wish) {
  let place;
  // (ein bestimmtes Muster an einer bestimmten Stelle: { v, x, z })
  if (wish) {
    place = await realize(reserve("overworld", kind, wish.x, wish.z, { v: wish.v }));
    if (!place?.standing) place = undefined;
    else me.teleport({ x: place.x + 0.5, y: 220, z: place.z + 0.5 });
  }
  for (let go = 0; go < 3 && !place && !wish; go++) {
    const goal = await nearest(kind, me.dimension, { x: me.location.x + go * 900, y: 0, z: me.location.z }, { within: go ? 700 : 6000 });
    if (!goal) continue;
    // (gleich bauen, statt zu warten, bis der Bauhof an der Reihe ist: Vor den Augen dessen, der schon dort steht, fängt er nicht an)
    const built = await realize(goal);
    if (built?.standing && built.kind === kind) place = built;
    me.teleport({ x: goal.x + 0.5, y: 220, z: goal.z + 0.5 });
  }
  return place && withLoaded(me.dimension, place.box, async () => {
    // (erst weit oben: Die Herberge entsteht nur, wo niemand zusieht)
    odds.inn = 1;
    me.teleport({ x: place.x + 0.5, y: place.y + 75, z: place.z + 0.5 });
    for (let i = 0; i < 80 && place.entry.s !== PEOPLED; i++) await wait(5);
    for (let i = 0; i < 60 && place.data.inn === undefined; i++) await wait(5);
    me.teleport({ x: place.x + 0.5, y: place.y + 30, z: place.z + 0.5 });
    await wait(40);
    say(`${kind} ${place.info.layout}: Herberge ${JSON.stringify(place.data.inn)}`);
    await look(place);
    return place;
  }, "town_probe");
}

export const village = (kind, wish) => probe(`Tag im Dorf: ${kind}${wish ? ` ${wish.v}` : ""}`, async ({ ok, player, dimension, wait }) => {
  const { me } = await player({ mode: "Creative" }), rule = world.gameRules.doMobSpawning;
  {
    world.setAbsoluteTime(DAY * 30 + 23800);
    const found = await visit(kind, me, wait, async place => {
      const box = place.box, folk = () => everyBody(VILLAGER).filter(({ entity: { location: p } }) => p.x > box.x0 - 20 && p.x < box.x1 + 20 && p.z > box.z0 - 20 && p.z < box.z1 + 20);
      const all = folk().length, beds = folk().filter(b => b.folk.bed).length, works = folk().filter(b => b.folk.work).length, hung = [], seen = new Map(), start = system.currentTick, from = world.getAbsoluteTime(), jumped = tally.jumps;
      say(`${kind} bei ${place.x} ${place.y} ${place.z}: ${all} Leute, ${beds} mit Bett, ${works} mit Arbeitsplatz`);
      if (!ok(all >= 8, `${kind}: nur ${all} Leute`)) return;
      const id = p => dimension.getBlock(p)?.typeId.replace(/^.*:/, ""), pile = p => [-1, 0, 1].map(dy => id({ x: p.x, y: Math.floor(p.y + 0.01) + dy, z: p.z })).join("/");
      trouble.tell = (walk, what) => {
        const p = walk.from ?? walk.entity.location, way = (walk.points ?? []).slice(Math.max(0, walk.index - 1), walk.index + 2).map(q => `${round(q)} [${pile(q)}]${q.gate ? " Tür" : ""}`);
        say(`Mühe um ${clock()}: ${bodyOf(walk.entity)?.folk?.job ?? walk.entity.typeId} (${bodyOf(walk.entity)?.doing}) ${what}; stand bei ${round(p)} [${pile(p)}], Weg ${way.join(" -> ")}, Ziel ${round(walk.to)} [${pile(walk.to)}], erreichbar ${walk.reached}`);
      };
      const dead = world.afterEvents.entityDie.subscribe(({ deadEntity, damageSource }) => say(`Tot um ${clock()}: ${bodyOf(deadEntity)?.folk.job} (${bodyOf(deadEntity)?.doing}, Bett ${bodyOf(deadEntity)?.folk.bed}) durch ${damageSource.cause} ${damageSource.damagingEntity?.typeId} bei ${round(deadEntity.location)}`), { entityTypes: [VILLAGER] });
      const timer = system.runInterval(() => world.setAbsoluteTime(world.getAbsoluteTime() + FAST), 1), mark = { work: 0, busy: 0, square: 0, bed: 0, late: [] };
      doubts.tell = text => say(`Stufen? ${text}`);
      let guests = 0;
      world.gameRules.doMobSpawning = true;
      try {
        while (world.getAbsoluteTime() < from + DAY + 2600 && system.currentTick - start < 7000) {
          await wait(10);
          // (Räuber halten sich heraus: Hier geht es um den Alltag, und ein Überfall kostete einen Weiler das halbe Dorf)
          for (const foe of dimension.getEntities({ families: ["monster"], location: { x: place.x, y: place.y, z: place.z }, maxDistance: 130 })) foe.remove();
          const time = world.getAbsoluteTime() % DAY, now = folk();
          for (const body of now) {
            const p = { ...body.entity.location }, w = seen.get(body.id) ?? { at: p, still: 0 };
            seen.set(body.id, w);
            if (!walking(body.entity) || dist(p, w.at) > 0.4) w.at = p, w.still = 0;
            else if (++w.still === 16) {
              const c = course(body.entity);
              hung.push(`${body.entity.nameTag} (${body.folk.job}, ${body.doing}) um ${time} bei ${round(p)} auf ${dimension.getBlock({ ...p, y: p.y - 0.2 })?.typeId}, Ziel ${c && round(c.to)}, Punkt ${c?.index}/${c?.points?.length} (${c?.points?.[c.index] && round(c.points[c.index])}), ${around(body.entity)}`);
            }
          }
          if (time > 5000 && time < 5100) mark.work = Math.max(mark.work, now.filter(b => b.doing === "arbeit").length), mark.busy = Math.max(mark.busy, now.filter(b => b.doing === "arbeit" && !walking(b.entity)).length);
          if (time > 10500 && time < 10600) mark.square = Math.max(mark.square, now.filter(b => b.doing === "dorfplatz").length);
          guests = Math.max(guests, everyBody(TRAVELER).length);
          if (time > 16000 && time < 22000 && !mark.late.length && !mark.bed) {
            const lying = now.filter(b => b.resting === 1 && b.folk.bed && dist(b.entity.location, P(b.folk.bed)) < 2.5);
            mark.bed = lying.length;
            mark.late = now.filter(b => b.folk.bed && !lying.includes(b)).map(b => `${b.entity.nameTag} (${b.folk.job}, ${b.doing}, ruht ${b.resting}) bei ${round(b.entity.location)}, Bett ${b.folk.bed}`);
          }
        }
      } finally {
        system.clearRun(timer);
        trouble.tell = doubts.tell = undefined;
        world.afterEvents.entityDie.unsubscribe(dead);
        world.gameRules.doMobSpawning = rule;
      }
      const near = [...registers.values()].filter(r => Math.hypot(r.x - place.x, r.z - place.z) < 120).length;
      say(`${kind}: um 5000 arbeiten ${mark.work} (${mark.busy} am Platz) von ${works}, um 10500 auf dem Dorfplatz ${mark.square}, nachts im eigenen Bett ${mark.bed} von ${beds}, Gästebücher ${near}, Reisende ${guests}, versetzt ${tally.jumps - jumped}, ${JSON.stringify(tally)}`);
      say(`${kind}: Stufen angelegt: ${laid.splice(0).join(", ") || "keine"}`);
      for (const line of hung.slice(0, 8)) say(`hängt: ${line}`);
      ok(!hung.length, `${kind}: ${hung.length}-mal blieb jemand acht Sekunden lang hängen`);
      ok(mark.work >= works * 0.85, `${kind}: um 5000 arbeiten nur ${mark.work} von ${works}`);
      ok(mark.bed === beds, `${kind}: nachts liegen nur ${mark.bed} von ${beds} im Bett: ${mark.late.slice(0, 4).join("; ")}`);
      ok(folk().length >= all - 1, `${kind}: ${all - folk().length} Leute sind verschwunden`);
    }, wish);
    ok(found, `${kind} fehlt`);
  }
  for (const { entity } of everyBody(TRAVELER)) entity.remove();
}, { seconds: 420 });
