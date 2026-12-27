// Wer die Welt wechselt, ist nicht fort. Versetzt man ein Wesen in eine andere Welt (ein Gefährte folgt durch ein Tor, ein Soldat wird heimgeholt), meldet das Spiel in dieser Reihenfolge
// und im selben Tick: „geladen“ (drüben), dann „entfernt“ (hier). Jedes Verzeichnis, das bei „entfernt“ vergisst, vergaß damit jemanden, der noch da ist: Er stand drüben ohne Verstand
// herum, bis sein Land einmal entladen wurde (gemessen am 27.12.2026: tests/lang/welt_wechsel.js, tests/weltwechsel.js). Danach also noch einmal nachsehen:
//
//   world.afterEvents.entityRemove.subscribe(({ removedEntityId: id }) => (forget(id), stillThere(id, meet)));
import { system, world } from "@minecraft/server";
import { guard } from "./time.js";

/** Ruft `fn(entity)` im nächsten Tick, falls es dieses Wesen noch gibt. */
export const stillThere = (id, fn) => void system.run(guard("Weltwechsel", () => {
  const entity = world.getEntity(id);
  if (entity?.isValid) fn(entity);
}));
