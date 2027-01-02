// Ein Fass mit Schloss (craft/barrel_lock.js) ist ein eigener Block, und in ihm liegt, was jemand weggeschlossen hat. Für alle anderen – Bürger, Baumeister, Plünderer, Belagerungsgeräte,
// neue Bauwerke in alten Welten – ist es weder Behälter noch Baustoff: Niemand leert, überbaut oder zerschlägt es.
import { BlockPermutation } from "@minecraft/server";

export const LOCKED = "kingdomsatwar:locked_barrel";
export const isLocked = block => block?.typeId === LOCKED;
/** Dasselbe Fass ohne Schloss: für Abbilder und Baupläne (dort wäre das Schloss niemandes). */
export const unlocked = permutation => BlockPermutation.resolve("minecraft:barrel", { facing_direction: permutation.getState("kaw:facing") });
