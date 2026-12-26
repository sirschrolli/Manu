// Reittiere am Boden: Pferd, Esel und Maultier, Schlachtross, Mammut und Urelch. Zähmen (aufsitzen, bis es sich fügt; Futter hilft), Sattel und Truhe
// führt das Spiel selbst wie bei einem Pferd – was dazu nötig ist, steht in tools/kaw/minds. Hier: was sie nebenbei tun.
import { pose } from "../core/body.js";
import { chance, randInt } from "../core/vec.js";
import { passengers } from "./ride.js";

/** Ab und zu senkt es den Kopf und grast – wenn es steht und niemand oben sitzt. Alle zwanzig Ticks rufen. */
export function grazes(state) {
  const { pet } = state, v = pet.getVelocity();
  if (state.grazes) {
    state.grazes = Math.max(0, state.grazes - 20);
    if (Math.hypot(v.x, v.z) > 0.03 || passengers(pet).length) state.grazes = 0;
    if (!state.grazes) pose(pet, "eat", false);
  } else if (pet.isOnGround && Math.hypot(v.x, v.z) < 0.02 && !passengers(pet).length && chance(1 / 8)) {
    state.grazes = randInt(3, 6) * 20;
    pose(pet, "eat", true);
  }
}
