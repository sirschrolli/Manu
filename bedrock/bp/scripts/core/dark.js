// Dauernde Nachtsicht nur dort, wo es finster ist. In Bedrock hellt sie nicht bloß das Land auf, sondern zieht auch Himmel und Dunst auf volle Helligkeit:
// Bei Regen wird der Himmel weiß, in einer Welt mit schwarzem Himmel grellbunt (gesehen auf der PS5, 24.12.2026). Heiligenschein, Eulenauge und
// Wolfspelz schenken sie darum nur, solange sie hilft – und zwischen „an“ und „aus“ liegt Abstand, damit an der Schwelle nichts flackert.
//
//   dim(player)   true, solange es um ihn dunkel ist
import { system, world } from "@minecraft/server";

/** Himmelslicht am Kopf: bei Tag 15, bei Regen 12, um Mitternacht 4, in Höhlen 0. Dunkel wird es bei DARK, wieder hell erst bei LIGHT. */
const DARK = 5, LIGHT = 9;
const states = new Map();
world.afterEvents.playerLeave.subscribe(({ playerId }) => states.delete(playerId));

export function dim(player) {
  let own = states.get(player.id);
  if (!own) states.set(player.id, (own = { dark: false, next: 0 }));
  const now = system.currentTick;
  if (now < own.next) return own.dark;
  own.next = now + 20;
  try {
    const light = player.dimension.getSkyLightLevel(player.getHeadLocation());
    if (light !== undefined) own.dark = light < (own.dark ? LIGHT : DARK + 1);
  } catch {
    // über der Welt oder noch nicht geladen: Es bleibt, wie es war
  }
  return own.dark;
}
