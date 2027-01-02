// Verhalten je Wesensart. Wer geladen ist, steht in einer Liste – so muss niemand jeden Tick alle Wesen der Welt durchsuchen.
import { system, world } from "@minecraft/server";
import { stillThere } from "./moved.js";
import { guard, report } from "./time.js";

/** Kennung -> { handlers, loaded: Map(id -> Wesen) } */
const kinds = new Map();
/** Die Arten, von denen gerade jemand da ist (von mehreren hundert meist nur ein paar) */
const present = new Set();

/**
 * Meldet ein Verhalten an: `kind("kingdomsatwar:troll", { every: 10, tick(e), spawn(e), hurt(e, event), die(e, event), interact(e, player) })`.
 * `tick` läuft alle `every` Ticks (Standard 20), je Wesen versetzt. Mehrere Anmeldungen für dieselbe Art sind erlaubt.
 */
export function kind(ids, handler) {
  for (const id of [ids].flat()) {
    if (!kinds.has(id)) kinds.set(id, { handlers: [], loaded: new Map() });
    kinds.get(id).handlers.push(handler);
  }
}

/** Alle Arten, für die jemand auf dieses Ereignis hört (für Proben: Haben alle, die man antippen kann, am Handy einen Knopf?). */
export const listening = name => [...kinds].filter(([, { handlers }]) => handlers.some(handler => handler[name])).map(([id]) => id);

/** Alle geladenen Wesen einer Art. */
export const all = id => [...(kinds.get(id)?.loaded.values() ?? [])].filter(e => e.isValid);

function call(name, entity, ...args) {
  for (const handler of kinds.get(entity.typeId)?.handlers ?? []) {
    if (!handler[name]) continue;
    try {
      handler[name](entity, ...args);
    } catch (error) {
      report(`${entity.typeId}.${name}`, error);
    }
  }
}

function enter(entity) {
  const own = kinds.get(entity.typeId);
  if (!own) return;
  own.loaded.set(entity.id, entity);
  present.add(own);
}

world.afterEvents.entitySpawn.subscribe(guard("entitySpawn", event => {
  if (!event.entity.isValid || !kinds.has(event.entity.typeId)) return;
  enter(event.entity);
  call("spawn", event.entity, event.cause);
}));
world.afterEvents.entityLoad.subscribe(guard("entityLoad", event => {
  if (!event.entity.isValid || !kinds.has(event.entity.typeId)) return;
  enter(event.entity);
  call("load", event.entity);
}));
world.afterEvents.entityRemove.subscribe(({ typeId, removedEntityId: id }) => {
  const own = kinds.get(typeId);
  if (!own?.loaded.delete(id)) return;
  // (in eine andere Welt versetzt? Dann beginnt er dort neu, wie nach dem Laden seiner Gegend)
  stillThere(id, entity => {
    if (own.loaded.has(id)) return;
    enter(entity);
    call("load", entity);
  });
});
world.afterEvents.entityHurt.subscribe(guard("entityHurt", event => {
  if (event.hurtEntity.isValid && kinds.has(event.hurtEntity.typeId)) call("hurt", event.hurtEntity, event);
}));
world.afterEvents.entityDie.subscribe(guard("entityDie", event => {
  if (event.deadEntity.isValid && kinds.has(event.deadEntity.typeId)) call("die", event.deadEntity, event);
}));
world.afterEvents.playerInteractWithEntity.subscribe(guard("interact", event => {
  if (event.target.isValid && kinds.has(event.target.typeId)) call("interact", event.target, event.player, event);
}));

system.runInterval(() => {
  const tick = system.currentTick;
  for (const own of present) {
    const { handlers, loaded } = own;
    if (!loaded.size) {
      present.delete(own);
      continue;
    }
    for (const handler of handlers) {
      if (!handler.tick) continue;
      const every = handler.every ?? 20;
      let i = 0;
      for (const [id, entity] of loaded) {
        if ((tick + i++) % every) continue;
        if (!entity.isValid) {
          loaded.delete(id);
          continue;
        }
        try {
          handler.tick(entity);
        } catch (error) {
          report(`${entity.typeId}.tick`, error);
        }
      }
    }
  }
}, 1);

/** Beim Start der Welt sind manche Wesen schon geladen. */
world.afterEvents.worldLoad.subscribe(guard("kinds", () => {
  for (const name of ["overworld", "nether", "the_end"]) {
    for (const entity of world.getDimension(name).getEntities()) if (kinds.has(entity.typeId)) enter(entity);
  }
}));
