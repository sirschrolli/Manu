// Antworten auf Fragen anderer Themen, die nirgends sonst hingehören: was die Fortschritte zählen und ob jemand unsterblich ist.
import { answer } from "../core/bus.js";
import { BRANCHES } from "../data/hero.js";
import { has, hero } from "./state.js";
import { branchFull, spent, unspent } from "./tree.js";
import { jewelsWorn } from "./worn.js";

const OUTER = Object.keys(BRANCHES).filter(name => !name.startsWith("trunk"));
const METERS = {
  hearts: player => hero(player).crystals.heart,
  mana: player => hero(player).crystals.mana,
  branches: player => OUTER.filter(name => branchFull(hero(player), name)).length,
  jewels_worn: jewelsWorn,
};
answer("meter", ({ player, id }) => {
  if (METERS[id]) return METERS[id](player);
  const branch = id.startsWith("branch/") ? id.slice(7) : undefined;
  return BRANCHES[branch] ? Number(branchFull(hero(player), branch)) : undefined;
});
// Wer unsterblich ist, behält in einer Kampfwelt sein Hab und Gut (das regelt das Thema der Bosse)
answer("immortal", ({ player }) => has(player, "immortal") || undefined);
answer("talents", ({ player }) => ({ free: unspent(hero(player)), spent: spent(hero(player)) }));
