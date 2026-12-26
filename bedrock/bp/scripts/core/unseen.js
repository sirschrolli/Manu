// Wie weit Monster einen Spieler noch bemerken (in Java: LivingVisibilityEvent). Dämmerrüstung, Schattentotem, Fledermausgestalt … melden hier an, auf
// welchen Teil ihrer Reichweite sie die Monster drücken; mehrere Quellen zählen zusammen.
//
//   unseen(player, "daemmer", 0.72)       bemerken ihn erst aus 72 Prozent der Entfernung
//   unseen(player, "daemmer")             vorbei
//   seenShare(player)                     1 = ganz normal – für Scripts, die selbst Ziele suchen
//
// Die eigenen Monster suchen ihr Ziel im JSON: Dort hat jede Stufe ein Merkmal am Spieler und einen kleineren Umkreis (tools/kaw/magic.py). Die Monster
// von Minecraft lassen sich so nicht ändern; bei ihnen hilft nur Unsichtbarkeit.
import { world } from "@minecraft/server";
import { guard } from "./time.js";

/** Merkmal -> Anteil (dieselbe Tabelle steht in tools/kaw/magic.py) */
const STEPS = [["kaw_dim_85", 0.85], ["kaw_dim_72", 0.72], ["kaw_dim_61", 0.61], ["kaw_dim_52", 0.52], ["kaw_dim_21", 0.21]];
/** Spieler -> { sources: Map(Quelle -> Anteil), share, tag } */
const dimmed = new Map();

export const seenShare = player => dimmed.get(player.id)?.share ?? 1;

export function unseen(player, source, share) {
  const own = dimmed.get(player.id) ?? { sources: new Map(), share: 1, tag: undefined };
  if (own.sources.get(source) === share) return;
  if (share === undefined || share >= 1) own.sources.delete(source);
  else own.sources.set(source, share);
  own.share = [...own.sources.values()].reduce((product, part) => product * part, 1);
  // die Stufe, die am besten passt; ganz wenig verborgen gilt als gar nicht
  const [tag] = own.share > 0.93 ? [] : STEPS.reduce((best, step) => (Math.abs(step[1] - own.share) < Math.abs(best[1] - own.share) ? step : best));
  if (tag !== own.tag) {
    for (const [name] of STEPS) if (name !== tag && player.hasTag(name)) player.removeTag(name);
    if (tag) player.addTag(tag);
    if (!!tag !== player.hasTag("kaw_dim")) tag ? player.addTag("kaw_dim") : player.removeTag("kaw_dim");
    own.tag = tag;
  }
  if (own.sources.size) dimmed.set(player.id, own);
  else dimmed.delete(player.id);
}

// Merkmale bleiben gespeichert: Beim Betreten der Welt weg damit, wer sich verbirgt, meldet sich neu
world.afterEvents.playerSpawn.subscribe(guard("Verborgen beim Betreten", ({ player, initialSpawn }) => {
  if (!initialSpawn) return;
  dimmed.delete(player.id);
  for (const name of ["kaw_dim", ...STEPS.map(([tag]) => tag)]) if (player.hasTag(name)) player.removeTag(name);
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => dimmed.delete(playerId));
