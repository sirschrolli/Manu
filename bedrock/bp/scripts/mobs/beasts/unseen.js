// Merkt es jemand? Aus einer Truhe wird eine Mimik, und eine Mimik kehrt an ihren Platz zurück – beides nur, solange niemand hinsieht oder danebensteht (Java: MimicLairs.noticed).
import { everyoneIn } from "../../core/everyone.js";
import { clear } from "../../core/ray.js";
import { dist } from "../../core/vec.js";

/** So nahe (Blöcke) darf dabei niemand sein. */
const NEAR = 8;

/** Hat er den Block vor Augen, und nichts steht dazwischen? (Der Strahl endet kurz vor ihm, sonst träfe er ihn selbst.) */
function watched(player, { x, y, z }) {
  const eye = player.getHeadLocation(), view = player.getViewDirection(), to = { x: x + 0.5 - eye.x, y: y + 0.5 - eye.y, z: z + 0.5 - eye.z }, far = Math.hypot(to.x, to.y, to.z);
  if ((to.x * view.x + to.y * view.y + to.z * view.z) / far < 0.35) return false;
  const share = Math.max(0, 1 - 0.95 / far);
  return clear(player.dimension, eye, { x: eye.x + to.x * share, y: eye.y + to.y * share, z: eye.z + to.z * share });
}
/** Bekäme es jemand mit, wenn sich an dieser Stelle (einem Block) etwas ändert? */
export const noticed = (dimension, at) => everyoneIn(dimension.id).some(player => {
  const far = dist(player.location, at);
  return far < 64 && player.getGameMode() !== "Spectator" && (far < NEAR || watched(player, at));
});
