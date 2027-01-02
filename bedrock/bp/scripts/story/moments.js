// Besondere Augenblicke (wie `Moments` in Java): die erste Nacht unter dem Blutmond, der erste Tod, eine neue Welt … Der Erzähler sagt einen
// Satz dazu, die meisten nur ein einziges Mal. Andere Themen melden einen Augenblick mit `emit("moment", { player, id })`; `again: true`: jedes Mal.
import { world } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { every, guard } from "../core/time.js";
import { moment } from "./narrator.js";
import { tellOnce } from "./state.js";

const WORLDS = new Map([["minecraft:nether", "world_nether"], ["minecraft:the_end", "world_end"], ["kingdomsatwar:fae_realm", "world_fae"],
  ["kingdomsatwar:urmeer", "world_urmeer"], ["kingdomsatwar:mirror_realm", "world_mirror"]]);
/** Fortschritt -> Augenblick; ein Stern am Ende steht für alles, was so beginnt. */
const ACHIEVEMENTS = [["dragons/hatch_*", "hatched"], ["dragons/ride", "first_flight"], ["adventure/griffin_flight", "first_flight"], ["hero/vampire", "vampire"],
  ["adventure/dungeon", "dungeon"]];
const TIERS = { 3: "town_village", 4: "town_market", 5: "town_city" };

/** Zum ersten Mal: Der Erzähler spricht, und der Spieler hört die Zeile nie wieder von selbst. */
export function once(player, name) {
  if (!tellOnce(player, name)) return false;
  moment(player, name);
  return true;
}
export const always = (player, name) => moment(player, name);

export const byAchievement = id => ACHIEVEMENTS.find(([key]) => (key.endsWith("*") ? id.startsWith(key.slice(0, -1)) : id === key))?.[1];
export const byTier = tier => TIERS[tier];
export const byHeroLevel = level => (level >= 1000 ? "hero_1000" : level >= 500 ? "hero_500" : level >= 100 ? "hero_100" : undefined);

on("moment", ({ player, id, again }) => void (again ? always(player, id) : once(player, id)));
on("achievement", ({ player, id }) => {
  const name = byAchievement(id);
  if (name) once(player, name);
});
on("castle_taken", ({ player }) => player && once(player, "castle_taken"));
// Ereignisse für alle: Wer sie ansagt, nennt die Spieler, die es angeht – sonst sind es alle in der Oberwelt
const crowd = players => players ?? everyone().filter(player => player.dimension.id === "minecraft:overworld");
for (const [event, name] of [["raid", "raid"], ["blood_moon", "blood_moon"], ["eclipse", "eclipse"], ["eruption", "eruption"]]) {
  on(event, ({ phase = "start", players }) => void (phase === "start" && crowd(players).forEach(player => always(player, name))));
}
on("wild_hunt", ({ phase = "start", players }) => void (phase === "start" && crowd(players).forEach(player => once(player, "wild_hunt"))));

const fallen = new Set();
world.afterEvents.entityDie.subscribe(guard("Augenblicke", ({ deadEntity }) => void (deadEntity.typeId === "minecraft:player" && fallen.add(deadEntity.id))));
world.afterEvents.playerSpawn.subscribe(guard("Augenblicke", ({ player }) => void (fallen.delete(player.id) && once(player, "first_death"))));

/** Alle zwei Sekunden: eine neue Welt, eine gewachsene Siedlung, eine große Heldenstufe? */
every(40, () => {
  for (const player of everyone()) {
    if (ask("waiting", { player })) continue;
    const found = [WORLDS.get(player.dimension.id), byTier(ask("town", { player })?.tier), byHeroLevel(ask("hero_level", { player }, 0))];
    for (const name of found) if (name) once(player, name);
  }
}, "Augenblicke");
