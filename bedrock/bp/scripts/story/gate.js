// Jeder Abschnitt erst nach dem vorigen (wie `StoryGate` in Java): Wer noch nicht so weit ist, erfährt, was vorher zu tun ist. Andere Themen
// fragen über den Bus: `ask("may_fight", { player, id: "kingdomsatwar:fire_dragon_boss" }, true)`, `ask("may_enter", { player, id: "the_void" }, true)`.
import { system } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { t, tell } from "../core/text.js";
import { ELEMENTS, open } from "./chapters.js";
import { once } from "./moments.js";
import { stateOf, unbound } from "./state.js";

const short = id => String(id).replace(/^.*:/, "");

/** Boss -> Abschnitt, der dafür offen sein muss */
const FIGHTS = new Map([...ELEMENTS.map(element => [`${element}_dragon_boss`, "dragons"]), ["shadow_dragon_boss", "shadow"], ["nyxar", "shadow"],
  ["shattered_king", "void"], ["world_eater", "abyss"], ["schrolli", "creator"]]);
/** Welt -> Abschnitt */
const WORLDS = new Map([["shadow_world", "shadow"], ["the_void", "void"], ["the_abyss", "abyss"]]);
/** Zu diesen Schranken spricht beim ersten Mal auch der Erzähler. */
const TOLD = new Set(["dragons", "void", "creator"]);

const warned = new Map();
/** Ein Hinweis im Chat, damit man ihn nachlesen kann. */
export function hint(player, step) {
  if (system.currentTick - (warned.get(`${player.id}|${step}`) ?? -100) < 100) return;
  warned.set(`${player.id}|${step}`, system.currentTick);
  tell(player, "§d", t(`kaw.story.gate.${step}`));
}

/** Ist dieser Abschnitt für den Spieler offen? Wenn nicht, sagt ihm die Chronik, was fehlt (`quiet`: still). */
export function pass(player, step, { quiet = false } = {}) {
  if (!step || unbound(player) || open(step, stateOf(player))) return true;
  if (!quiet) {
    if (TOLD.has(step)) once(player, `gate_${step}`);
    hint(player, step);
  }
  return false;
}

/** Darf er diesen Boss schon wecken oder rufen? `boss`: Kennung, mit oder ohne Namensraum. */
export const mayFight = (player, boss, options) => pass(player, FIGHTS.get(short(boss)), options);

/** Darf er den Weg in diese Welt öffnen? `through`: Er tritt nur durch ein Tor, das schon offen steht – das darf jeder. */
export const mayEnter = (player, world, { through = false, ...options } = {}) => through || pass(player, WORLDS.get(short(world)), options);

answer("may_fight", ({ player, id, quiet }) => mayFight(player, id, { quiet }));
answer("may_enter", ({ player, id, quiet, through }) => mayEnter(player, id, { quiet, through }));
