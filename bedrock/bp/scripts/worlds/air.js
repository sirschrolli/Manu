// Der Dunst der Gegenden: Jede eigene Welt hat auf Bedrock nur ein Biom, aber Moor, Wald und Ödland sollen verschieden aussehen. Darum bekommt jeder
// Spieler den Dunst der Gegend, in der er steht (tools/kaw/worlds.py); er endet, wo das Land endet – auf schwachen Geräten früher.
import { everyone } from "../core/everyone.js";
import { every } from "../core/time.js";
import { realmOf } from "./realms.js";
import { landAt, weak } from "./settle.js";
import { world } from "@minecraft/server";

const TAG = "kaw_gegend", shown = new Map();

every(20, () => {
  for (const player of everyone()) {
    if (!player.isValid) continue;
    const realm = realmOf(player.dimension), { x, y, z } = player.location;
    const land = realm && landAt(realm, x, z, y), before = shown.get(player.id);
    // (solange unbekannt ist, wo er steht, bleibt es, wie es ist)
    if (realm && !land) continue;
    const fog = land && `kingdomsatwar:land_${land}${weak(player) ? "_nah" : ""}`;
    if (fog === before) continue;
    if (before) player.fogSettings.remove(TAG);
    if (fog) player.fogSettings.push(fog, TAG);
    if (fog) shown.set(player.id, fog);
    else shown.delete(player.id);
  }
}, "Dunst der Gegenden");
world.afterEvents.playerSpawn.subscribe(({ player, initialSpawn }) => {
  // der Stapel übersteht das Verlassen der Welt, unsere Liste nicht
  if (initialSpawn && !shown.has(player.id)) player.fogSettings.remove(TAG);
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => shown.delete(playerId));
