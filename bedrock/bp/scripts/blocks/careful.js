// Vorsichtig mit der Welt: Die Ereignisse eines Blocks kommen erst nach dem Tick. Bis dahin kann dort längst etwas anderes stehen, und am Rand des
// geladenen Gebiets gibt es den Nachbarn vielleicht gar nicht. Beides ist kein Fehler und gehört nicht ins Protokoll.
//
//   brick("kingdomsatwar:links", { onPlace, … })   meldet den Baustein an; er läuft nur, solange der Block noch dasteht
//   look(dimension, at)   near(block, x, y, z)      der Block dort oder undefined (nicht geladen oder außerhalb der Welt)
//   after(ticks, fn, name)   work(generator, name)  später bzw. nach und nach – ohne Meldung, wenn die Gegend inzwischen fort ist
import { system } from "@minecraft/server";
import { block } from "../core/components.js";
import { report } from "../core/time.js";

const EDGE = /^(LocationInUnloadedChunk|LocationOutOfWorldBoundaries|UnloadedChunks|InvalidEntity)Error/;
/** Kam der Fehler nur daher, dass die Gegend nicht (mehr) geladen oder das Wesen fort ist? */
export const edge = error => EDGE.test(String(error));

/** Dieselbe Funktion, nur ohne Meldung am Rand des Geladenen. */
export const quietly = fn => (...args) => {
  try {
    return fn(...args);
  } catch (error) {
    if (!edge(error)) throw error;
    return undefined;
  }
};

/** Diese Ereignisse kommen, bevor der Block steht oder nachdem er fort ist. */
const WITHOUT = /^before|Break$/;
export function brick(id, handlers) {
  block(id, Object.fromEntries(Object.entries(handlers).map(([name, fn]) => {
    const calm = quietly(fn);
    return [name, WITHOUT.test(name) ? calm : (event, data) => (event.block?.isValid && event.block.hasComponent(id) ? calm(event, data) : undefined)];
  })));
}

export const look = quietly((dimension, at) => dimension.getBlock(at));
export const near = quietly((from, x, y, z) => from.offset({ x, y, z }));

export function after(ticks, fn, name) {
  return system.runTimeout(() => {
    try {
      fn();
    } catch (error) {
      if (!edge(error)) report(name, error);
    }
  }, ticks);
}
export function work(generator, name) {
  return system.runJob((function* () {
    try {
      yield* generator;
    } catch (error) {
      if (!edge(error)) report(name, error);
    }
  })());
}
