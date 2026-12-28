// Die eigenen Welten: Feenreich, Schattenwelt, Leere, Abgrund und Urmeer. Bedrock kennt für eigene Welten ohne Experiment nur den leeren Erzeuger; ihr
// Land rechnen und setzen deshalb diese Scripts.
//
//   ask("land", { dimension: "kingdomsatwar:shadow_world", x, z, y }, undefined)     welche Gegend: „soul_marsh“ (y darf fehlen)
//   ask("travel", { player, to: "kingdomsatwar:the_void", at }, undefined)           bringt ihn sicher hin (Versprechen; undefined: keine eigene Welt)
import { answer } from "../core/bus.js";
import "./air.js";
import { travel } from "./arrive.js";
import "./gates.js";
import "./light.js";
import "./mirror.js";
import "./ores.js";
// (vor dem Bewuchs: Wo eine Höhle mündet, wächst nichts)
import "./depths.js";
import "./flora.js";
import { realmOf } from "./realms.js";
import "./rest.js";
import { landAt } from "./settle.js";
import "./tint.js";
import "./repaint.js";

answer("land", ({ dimension, x, z, y }) => {
  const realm = realmOf(dimension);
  return realm && landAt(realm, x, z, y);
});
answer("travel", ({ player, to, at }) => realmOf(to) && travel(player, to, at));
