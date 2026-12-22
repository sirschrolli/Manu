// Eigene Anzeigen am Bildschirm: JSON-UI liest den Titel mit und fängt ab, was mit „kaw:“ beginnt (den gewöhnlichen Titel blendet
// rp/ui/hud_screen.held.part.json dann aus). Es gibt nur diesen einen Kanal, und zwei Nachrichten im selben Augenblick verschlucken einander –
// darum geht alles hier hindurch: eine nach der anderen, und nie, solange ein echter Titel in der Bildmitte steht.
//
//   mark(player, "kaw:hudX", "42")                  setzt das Feld; schickt nur, was sich geändert hat, und wiederholt es ab und zu von selbst
//   mark(player, "kaw:toast", inhalt, { once: true })   einmalig, wird nicht wiederholt (Meldungen); `first: true` drängelt sich vor
//   unmark(player, "kaw:bossN")                     vergisst das Feld (nichts wird mehr wiederholt)
//
// Kennzeichen: „kaw:hud…“ Held, „kaw:boss…“ Bosse, „kaw:toast…“ Meldungen. In JSON-UI nimmt man das Feld mit `(#titel - 'kaw:hudX')` heraus.
import { system, world } from "@minecraft/server";
import { free, join } from "./text.js";
import { every } from "./time.js";

/** Abstand zweier Nachrichten: So hat jedes Spiel sicher ein Bild dazwischen gezeichnet. */
const STEP = 2;
/** So oft wird ein Feld wiederholt (wer gerade erst dazukommt oder etwas verpasst hat, sieht es dann auch). */
const AGAIN = 160;

/** Spieler -> { fields: Map(Kennzeichen -> { text, content, dirty, sent }), queue: [] } */
const screens = new Map();
const screen = player => {
  let found = screens.get(player.id);
  if (!found) screens.set(player.id, (found = { fields: new Map(), queue: [] }));
  return found;
};

export function mark(player, name, content = "", { once = false, first = false } = {}) {
  const own = screen(player);
  if (once) {
    if (first) own.queue.unshift({ name, content });
    else own.queue.push({ name, content });
    return;
  }
  const text = JSON.stringify(content);
  const field = own.fields.get(name);
  if (field?.text === text) return;
  own.fields.set(name, { text, content, dirty: true, sent: field?.sent ?? 0 });
}

export function unmark(player, name) {
  screens.get(player.id)?.fields.delete(name);
}

/** Was gerade in einem Feld steht (für Proben). */
export const marked = (player, name) => screens.get(player.id)?.fields.get(name)?.content;

/** Alles noch einmal schicken (nach dem Betreten, nach einem Wiederbeleben, nach einem echten Titel). */
export function refresh(player) {
  for (const field of screens.get(player.id)?.fields.values() ?? []) field.dirty = true;
}

function send(player, name, content) {
  player.onScreenDisplay.setTitle(join(name, ...[content].flat()), { fadeInDuration: 0, stayDuration: 1, fadeOutDuration: 0 });
}

every(STEP, () => {
  const now = system.currentTick;
  for (const player of world.getAllPlayers()) {
    const own = screens.get(player.id);
    if (!own || !free(player, "title")) continue;                     // ein echter Titel steht in der Bildmitte
    const next = own.queue.shift();
    if (next) {
      send(player, next.name, next.content);
      continue;
    }
    // zuerst Geändertes, sonst das, was am längsten nicht mehr dran war
    let best;
    for (const [name, field] of own.fields) {
      if (!field.dirty && now - field.sent < AGAIN) continue;
      if (!best || (field.dirty && !best.field.dirty) || (field.dirty === best.field.dirty && field.sent < best.field.sent)) best = { name, field };
    }
    if (!best) continue;
    best.field.dirty = false;
    best.field.sent = now;
    send(player, best.name, best.field.content);
  }
}, "Anzeige");

world.afterEvents.playerLeave.subscribe(event => screens.delete(event.playerId));
world.afterEvents.playerSpawn.subscribe(({ player }) => refresh(player));
