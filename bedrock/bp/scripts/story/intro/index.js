// Das Intro „Das Siegel“.
import { has, reach } from "../state.js";
export const seen = player => has(player, "intro_seen");
export const watching = () => false;
export function play(players, { done }) {
  for (const player of players) reach(player, "intro_seen");
  done();
}
