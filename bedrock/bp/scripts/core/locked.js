// Ein Fass mit Schloss (craft/barrel_lock.js) ist ein eigener Block, und in ihm liegt, was jemand weggeschlossen hat. Für alle anderen – Bürger, Baumeister, Plünderer, Belagerungsgeräte,
// neue Bauwerke in alten Welten – ist es weder Behälter noch Baustoff: Niemand leert, überbaut oder zerschlägt es.
export const LOCKED = "kingdomsatwar:locked_barrel";
export const isLocked = block => block?.typeId === LOCKED;
