// Nachrichten zwischen den Themen: Wer etwas geschehen lässt, sagt es hier an; wer darauf reagieren will, hört zu. So muss kein Thema das
// andere kennen: `emit("boss_defeated", { boss, name, players })`, `on("boss_defeated", ({ players }) => …)`.
//
//   Name               Felder                                         sagt an
//   level_up           player, level, before                          Held
//   talent_learned     player, id                                     Held
//   enemy_killed       player, entity, id, weapon                     core (unten)
//   boss_started       boss, id, players                              Bosse
//   boss_defeated      boss, id, players                              Bosse
//   place_entered      player, id, first                              Bauwerke (Kennung wie in Java, „wizard_tower“)
//   dimension_entered  player, id, from                               core (unten)
//   dungeon_entered    player, theme, tier   dungeon_cleared  players, theme, tier, floors    Dungeons
//   crafted            player, id, count                              Handwerk (auch Werkbank)
//   cooked             player, id, quality                            Küche
//   fish_caught        player, id, rarity, length, first              Angeln
//   tamed              player, entity, id                             core (unten)
//   coins              player, amount, reason                         Münzen (amount kann negativ sein)
//   town_founded       player, town          town_building  town, player, id, level          Siedlung
//   castle_taken       player, realm, castle realm_treaty   player, realm, treaty            Reiche
//   quest_done         player, id                                     Aufträge
//   story              player, chapter                                Geschichte
//   achievement        player, id                                     Fortschritte
//   blood_moon, eclipse, meteor, sandstorm …  { phase: "start"|"end" }   Ereignisse
import { world } from "@minecraft/server";
import { guard, report } from "./time.js";

const listeners = new Map();

export function on(name, fn) {
  if (!listeners.has(name)) listeners.set(name, []);
  listeners.get(name).push(fn);
}

export function emit(name, data = {}) {
  for (const fn of listeners.get(name) ?? []) {
    try {
      const result = fn(data);
      if (result instanceof Promise) result.catch(error => report(`on ${name}`, error));
    } catch (error) {
      report(`on ${name}`, error);
    }
  }
}

// Was das Spiel selbst meldet, einmal für alle übersetzt
world.afterEvents.entityDie.subscribe(guard("enemy_killed", event => {
  const killer = event.damageSource.damagingEntity;
  if (killer?.isValid && killer.typeId === "minecraft:player" && event.deadEntity.isValid) {
    const weapon = killer.getComponent("minecraft:equippable")?.getEquipment("Mainhand");
    emit("enemy_killed", { player: killer, entity: event.deadEntity, id: event.deadEntity.typeId, weapon });
  }
}));
world.afterEvents.playerDimensionChange.subscribe(guard("dimension_entered", event => {
  emit("dimension_entered", { player: event.player, id: event.toDimension.id, from: event.fromDimension.id });
}));
world.afterEvents.entityTamed.subscribe(guard("tamed", event => {
  const { entity, tamingEntity: player } = event;
  if (player?.isValid && player.typeId === "minecraft:player" && entity?.isValid) emit("tamed", { player, entity, id: entity.typeId });
}));
