// Was Leute tun: Jedes Wesen hat immer eine Aufgabe – ein Generator, der wartet, geht und arbeitet, als stünde alles einfach untereinander:
//
//   mind("kingdomsatwar:citizen", {
//     adopt: entity => ({ … }),                    // sein Kopf: eigene Felder; undefined: um dieses Wesen kümmert sich niemand
//     decide: body => ["schlafen", sleep],         // was er jetzt tun sollte (Name, Aufgabe); gefragt wird einmal je Sekunde
//   });
//   function* sleep(body) { yield* go(body, bett); rest(body, "lie"); try { while (true) yield 40; } finally { rest(body); } }
//
// `yield n` wartet n Ticks. Ändert sich der Name, den `decide` nennt, bricht die alte Aufgabe ab (ihr `finally` räumt auf) und die neue beginnt.
// Will ein anderes Thema (oder eine Probe) ihn selbst lenken, ruft es vorher `lead(wesen)` – dann ruht sein Kopf bis `lead(wesen, false)`.
// Endet eine Aufgabe von selbst, wird neu gefragt. Fehler landen im Protokoll, und nach fünf Sekunden geht es weiter.
import { system, world } from "@minecraft/server";
import { stillThere } from "./moved.js";
import { report } from "./time.js";
import { STROLL, WALK, standNear, stopWalk, walkTo } from "./walk.js";

const minds = new Map();
/** Kennung des Wesens -> Kopf */
const bodies = new Map();

export function mind(id, handlers) {
  minds.set(id, handlers);
}
export const bodyOf = entity => bodies.get(entity.id);
/** Alle Köpfe einer Wesensart. */
export const everyBody = id => [...bodies.values()].filter(b => b.kind === id && b.entity.isValid);

function meet(entity) {
  const handlers = minds.get(entity.typeId);
  if (!handlers || bodies.has(entity.id)) return;
  try {
    const fields = handlers.adopt(entity);
    if (!fields) return;
    bodies.set(entity.id, { ...fields, entity, id: entity.id, kind: entity.typeId, handlers, wake: system.currentTick + 5 + Math.floor(Math.random() * 20), ask: 0, doing: undefined, task: undefined });
  } catch (error) {
    report(`Kopf von ${entity.typeId}`, error);
  }
}
/** Neu ansehen, um wen es sich handelt (etwa, wenn ein Bürger gerade erst seinen Beruf bekommen hat). */
export function rethink(entity) {
  const held = led.has(entity.id);
  forget(entity.id);
  if (held) led.add(entity.id);
  meet(entity);
}
function forget(id) {
  led.delete(id);
  const body = bodies.get(id);
  if (!body) return;
  bodies.delete(id);
  quit(body);
}

/** Bricht die Aufgabe ab; ihr `finally` läuft noch. */
export function quit(body) {
  const { task } = body;
  body.task = undefined;
  body.doing = undefined;
  if (!task) return;
  try {
    task.return();
  } catch (error) {
    if (body.entity.isValid) report(`Aufräumen von ${body.kind}`, error);
  }
}
/** Wen gerade jemand anderes lenkt. */
const led = new Set();
/** Übernimmt die Führung eines Wesens (sein Kopf ruht) oder gibt sie zurück. Zwei dürfen es nie zugleich lenken: Es liefe nur hin und her. */
export function lead(entity, on = true) {
  const body = bodies.get(entity.id);
  if (on) led.add(entity.id);
  else led.delete(entity.id);
  if (!body) return;
  quit(body);
  body.wake = body.ask = 0;
}

/** Sofort neu entscheiden. */
export function nudge(body) {
  body.ask = 0;
  body.wake = 0;
}

world.afterEvents.entitySpawn.subscribe(event => event.entity.isValid && minds.has(event.entity.typeId) && system.runTimeout(() => event.entity.isValid && meet(event.entity), 2));
world.afterEvents.entityLoad.subscribe(event => event.entity.isValid && minds.has(event.entity.typeId) && meet(event.entity));
world.afterEvents.entityRemove.subscribe(({ removedEntityId: id, typeId }) => {
  forget(id);
  if (minds.has(typeId)) stillThere(id, meet);
});
world.afterEvents.worldLoad.subscribe(() => {
  for (const name of ["overworld", "nether", "the_end"]) {
    for (const type of minds.keys()) for (const entity of world.getDimension(name).getEntities({ type })) meet(entity);
  }
});

system.runInterval(() => {
  const now = system.currentTick;
  for (const body of bodies.values()) {
    let due = now >= body.wake;                                           // sonst wartet seine Aufgabe noch; gefragt wird er trotzdem jede Sekunde
    if (!due && now < body.ask) continue;
    if (!body.entity.isValid) {
      forget(body.id);
      continue;
    }
    if (led.has(body.id)) {
      body.wake = body.ask = now + 20;
      continue;
    }
    try {
      if (now >= body.ask || !body.task) {
        body.ask = now + 20;
        const [name, task] = body.handlers.decide(body);
        if (name !== body.doing) {
          quit(body);
          stopWalk(body.entity);
          body.doing = name;
          body.since = now;
          body.task = task(body);
          due = true;
        } else if (!body.task && due) body.task = task(body);
      }
      if (!due) continue;
      const { value, done } = body.task.next();
      if (done) body.task = undefined;
      body.wake = now + Math.max(1, done ? 10 : value ?? 1);
    } catch (error) {
      if (body.entity.isValid) report(`${body.kind} (${body.doing})`, error);
      body.task = undefined;
      body.doing = undefined;
      body.wake = body.ask = now + 100;
    }
  }
}, 1);

// ------------------------------------------------------------------------------------------------ Bausteine für Aufgaben
/** Geht hin; `true`, sobald er da ist. Mit `jump: false` gibt er auf, wenn es keinen Weg gibt (`false`), sonst wird er zur Not hingesetzt. `strict`: ohne Weg geht er nicht erst los. */
export function* go(body, to, { speed = WALK, reach = 1, up = 1.6, jump = true, wait, strict, fields, patience = Infinity } = {}) {
  const start = system.currentTick;
  try {
    for (;;) {
      const state = walkTo(body.entity, to, { speed: speed * (body.pace ?? 1), reach, up, jump, wait, strict, fields });
      if (state === "there") return true;
      if (state === "lost" && !jump || system.currentTick - start > patience) return false;
      yield 4;
    }
  } finally {
    if (body.entity.isValid) stopWalk(body.entity);
  }
}

/** Schlendert ein wenig um einen Ort herum und bleibt zwischendurch stehen. */
export function* stroll(body, around, radius, { pauses = [60, 200], ok } = {}) {
  for (let i = 0; i < 4; i++) {
    const a = Math.random() * Math.PI * 2, d = Math.sqrt(Math.random()) * radius;
    const spot = standNear(body.entity.dimension, { x: around.x + Math.cos(a) * d, y: around.y, z: around.z + Math.sin(a) * d }, { to: 2, up: 3, down: 4 });
    if (spot && (!ok || ok(spot))) {
      yield* go(body, spot, { speed: STROLL, jump: false, patience: 400 });
      break;
    }
  }
  yield pauses[0] + Math.floor(Math.random() * (pauses[1] - pauses[0]));
}

/** Dreht ihn zu einer Stelle. */
export function face(entity, at) {
  const p = entity.location, dx = at.x - p.x, dz = at.z - p.z;
  if (dx * dx + dz * dz > 0.01) entity.setRotation({ x: 0, y: Math.atan2(-dx, dz) * 180 / Math.PI });
}
