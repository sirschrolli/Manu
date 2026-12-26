// Tiere mit eigenem Verhalten aus Scripts – zahm oder wild. Jedes geladene hat einen Merkzettel (`state`): `state.pet` ist das Wesen, `state.kind`
// seine Art, `state.age` zählt Ticks. Was den Neustart überleben soll, steht am Wesen selbst (Eigenschaft, Haltung), nicht auf dem Zettel.
//
//   creature("kingdomsatwar:goose", { every: 10, tick: state => …, spawn: (state, cause) => …, load: state => …, hurt: (state, event) => …, die: … });
import { world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { kind } from "../core/kinds.js";

const species = new Map();
const states = new Map();

export function creatureOf(entity) {
  const k = species.get(entity?.typeId);
  if (!k) return undefined;
  let state = states.get(entity.id);
  if (!state) states.set(entity.id, (state = { id: entity.id, kind: k, age: Math.floor(Math.random() * 40), ready: false }));
  state.pet = entity;
  return state;
}
export const isCreature = entity => species.has(entity?.typeId);
export const creatures = () => states.values();
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => states.delete(removedEntityId));

/** Einmal, wenn es wieder da ist (Welt geladen, Gegend geladen). */
function ready(state) {
  if (state.ready) return;
  state.ready = true;
  state.kind.load?.(state);
}

export function creature(ids, k) {
  const list = [ids].flat(), every = k.every ?? 10;
  for (const id of list) species.set(id, k);
  kind(list, {
    spawn(entity, cause) {
      if (!entity.isValid) return undefined;                                 // (im selben Tick wieder verschwunden)
      const state = creatureOf(entity);
      if (cause === "Loaded") return ready(state);
      state.ready = true;
      return k.spawn?.(state, cause);
    },
    load: entity => entity.isValid && ready(creatureOf(entity)),
    ...(k.tick ? {                                                           // (wer keinen Takt braucht, kostet auch keinen)
      every,
      tick(entity) {
        if (!alive(entity)) return;
        const state = creatureOf(entity);
        ready(state);
        if (!entity.isValid) return;                                         // (eine Brieftaube auf Reisen geht dabei zurück ins Buch)
        state.age += every;
        k.tick(state);
      },
    } : {}),
    ...(k.hurt ? { hurt: (entity, event) => k.hurt(creatureOf(entity), event) } : {}),
    ...(k.die ? { die: (entity, event) => k.die(creatureOf(entity), event) } : {}),
  });
}

/** Der nächste Spieler, der es beunruhigt: im Überlebensmodus, nicht geduckt. */
export function intruder(entity, distance) {
  return entity.dimension.getPlayers({ location: entity.location, maxDistance: distance }).find(player => !player.isSneaking && ["Survival", "Adventure"].includes(player.getGameMode()) && alive(player));
}
