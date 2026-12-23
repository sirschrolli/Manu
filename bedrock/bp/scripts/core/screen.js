// Eigene Anzeigen am Bildschirm: JSON-UI liest den Titel mit und fängt ab, was mit „kaw:“ beginnt (den gewöhnlichen Titel blendet
// rp/ui/hud_screen.held.part.json dann aus). Es gibt nur diesen einen Kanal, und zwei Nachrichten im selben Augenblick verschlucken einander –
// darum geht alles hier hindurch: eine nach der anderen, und nie, solange ein echter Titel in der Bildmitte steht.
//
//   mark(player, "kaw:hudP", ["§7", t("…")])            setzt das Feld; geschickt wird nur, was sich geändert hat
//   mark(player, "kaw:toast", inhalt, { once: true })   einmalig, wird nicht nachgereicht (Meldungen); `first: true` drängelt sich vor
//   unmark(player, "kaw:bossN")                         vergisst das Feld (nichts wird mehr nachgereicht)
//
// Jede Nachricht ist Arbeit für das Gerät: Es legt einen (unsichtbaren) Titel an, rechnet seine Oberfläche neu und zeichnet sie. Darum: so selten wie
// möglich, was zusammengehört in ein Feld, und wer still steht, bekommt nichts. Ein Feld merkt sich das Gerät selbst (rp/ui/kaw_post.json, dort hat jedes
// sein Fach) – bis es seine Oberfläche neu aufbaut: nach dem Betreten, einem Tod, einem Weltwechsel oder wenn jemand die Größe umstellt. Dann wird
// gemächlich nachgereicht, was zu sehen sein soll: sofort nach den ersten dreien, sonst wenn sich jemand nach ein paar stillen Sekunden (so sieht ein offenes
// Menü von hier aus) wieder rührt – und ganz selten einfach so, ein Feld nach dem anderen.
import { world } from "@minecraft/server";
import { everyone } from "./everyone.js";
import { free, join } from "./text.js";
import { every, guard } from "./time.js";

/** Abstand zweier Nachrichten (Ticks): So hat auch ein langsames Gerät sicher ein Bild dazwischen gezeichnet. */
const STEP = 3;
/** Abstand beim Nachreichen; so oft höchstens nach stillen Sekunden (Ticks); so viele Sekunden Stille braucht es dafür. */
const GENTLE = 9, AGAIN = 1200, STILL = 4;
/** Ohne Anlass: So alt darf ein Feld werden, und so weit liegen zwei auseinander (Ticks). */
const OLD = 3600, APART = 600;
/** Ein geleertes Feld kommt einmal zur Sicherheit wieder: Ginge gerade diese Nachricht verloren, bliebe etwas stehen. */
const SURE = 60;

/**
 * Spieler -> { fields: Map(Kennzeichen -> { text, content, dirty: geändert, weak: nachzureichen, sure: dann zur Sicherheit noch einmal, sent,
 *   seen: war dort schon etwas zu sehen? }),
 *   queue: Einmaliges, due: ab wann wieder etwas zu schicken ist, soft: ab wann das nächste Nachgereichte, pose, still, again }
 */
const screens = new Map();
const screen = player => {
  let found = screens.get(player.id);
  if (!found) screens.set(player.id, (found = { fields: new Map(), queue: [], due: 0, soft: 0, pose: "", still: 0, again: 0 }));
  return found;
};

// Auf dem Prüfserver schreibt `shown` mit, welche Texte in den Feldern stehen (tests/lib/augen.js); im fertigen Paket ist es leer.
let shown;
export const watchFields = fn => void (shown = fn);

/** Was ein leeres Feld zeigt: Bilder, deren Pfad daraus entsteht, brauchen dafür ein Wort. */
const BLANK = { "kaw:evS": "aus", "kaw:evT": "aus", "kaw:dunV": "aus", "kaw:dunU": "aus", "kaw:bossE": "aus" };
const empty = text => text === "" || text === "aus" || text === "[]";
/** Was unter diesem Kennzeichen noch in der Schlange steht, ist überholt. */
const overtake = (own, name) => void (own.queue.some(entry => entry.name === name) && (own.queue = own.queue.filter(entry => entry.name !== name)));

export function mark(player, name, content = "", { once = false, first = false } = {}) {
  const own = screen(player);
  if (once) {
    if (!allowed(player, name)) return;
    shown?.(player, name, content);
    overtake(own, name);
    if (first) own.queue.unshift({ name, content });
    else own.queue.push({ name, content });
    if (empty(typeof content === "string" ? content : JSON.stringify(content))) own.queue.push({ name, content, at: now + SURE });
    own.due = 0;
    return;
  }
  const text = typeof content === "string" ? content : JSON.stringify(content);
  const field = own.fields.get(name);
  if (field?.text === text) return;
  overtake(own, name);
  // wo noch nie etwas zu sehen war, ist auch nichts zu leeren
  const seen = !!field?.seen || !empty(text);
  own.fields.set(name, { text, content, dirty: seen, weak: false, sure: 0, sent: field?.sent ?? now, seen });
  if (seen) own.due = 0;
  shown?.(player, name, content);
}

const stages = new Map();
const allowed = (player, name) => !stages.has(player.id) || stages.get(player.id).some(start => name.startsWith(start));
/**
 * Bühne frei (Warteraum, Intro): Von jetzt an sieht der Spieler nur Felder, die so beginnen (`only(player, ["kaw:intro"])`); alle anderen sind leer
 * und kommen mit `only(player)` wieder.
 */
export function only(player, starts) {
  const own = screen(player);
  if (!starts) {
    if (stages.delete(player.id)) refresh(player);
    return;
  }
  stages.set(player.id, starts);
  own.queue = own.queue.filter(({ name }) => allowed(player, name));
  for (const [name, { seen, text }] of own.fields) if (seen && !empty(text) && !allowed(player, name)) own.queue.push({ name, content: BLANK[name] ?? "" });
  own.due = 0;
}

export function unmark(player, name) {
  screens.get(player.id)?.fields.delete(name);
}

/** Was gerade in einem Feld steht (für Proben). */
export const marked = (player, name) => screens.get(player.id)?.fields.get(name)?.content;
/** Wie viele Felder ihm noch zu schicken sind (für Proben). */
export const pending = player => {
  const own = screens.get(player.id);
  return own ? own.queue.length + [...own.fields.values()].filter(({ dirty, weak }) => dirty || weak).length : 0;
};

/** Reicht nach, was zu sehen sein soll (nach dem Betreten, einem Tod, einem Weltwechsel, einem Menü): eines nach dem anderen, das Leere nicht. */
export function refresh(player) {
  const own = screens.get(player.id);
  if (!own) return;
  for (const field of own.fields.values()) if (!empty(field.text)) field.weak = true;
  own.due = own.soft = 0;
}

function send(player, name, content) {
  player.onScreenDisplay.setTitle(join(name, ...[content].flat()), { fadeInDuration: 0, stayDuration: 1, fadeOutDuration: 0 });
}

/** Was als Nächstes dran ist: erst Geändertes, dann Nachzureichendes, sonst das Älteste – je das, was am längsten wartet. */
function choose(player, own) {
  let best;
  for (const [name, field] of own.fields) {
    if (!field.seen || !allowed(player, name)) continue;
    const rank = field.dirty ? 2 : now < own.soft ? 0 : field.weak || (field.sure && now >= field.sure) ? 1 : now - field.sent >= OLD && !empty(field.text) ? 0.5 : 0;
    if (rank && (!best || rank > best.rank || (rank === best.rank && field.sent < best.field.sent))) best = { name, field, rank };
  }
  return best;
}
function dueAt(player, own) {
  let due = own.queue.length ? 0 : Infinity;
  for (const [name, { dirty, weak, sure, sent, seen, text }] of own.fields) {
    if (seen && allowed(player, name)) due = Math.min(due, dirty ? 0 : Math.max(own.soft, weak ? 0 : sure || (empty(text) ? Infinity : sent + OLD)));
  }
  return due;
}

let now = 0;          // eigene Uhr in Ticks: spart eine Frage ans Spiel
every(STEP, () => {
  now += STEP;
  for (const player of everyone()) {
    const own = screens.get(player.id);
    if (!own || now < own.due) continue;
    if (!free(player, "title")) continue;                             // ein echter Titel steht in der Bildmitte
    const i = own.queue.findIndex(({ at }) => !at || now >= at);
    if (i >= 0) {
      const [{ name, content }] = own.queue.splice(i, 1);
      send(player, name, content);
      continue;
    }
    const best = choose(player, own);
    if (best) {
      const { name, field, rank } = best;
      field.sure = rank === 2 && empty(field.text) ? now + SURE : 0;
      field.dirty = field.weak = false;
      field.sent = now;
      if (rank < 2) own.soft = now + (rank === 1 ? GENTLE : APART);
      send(player, name, field.content);
    }
    own.due = dueAt(player, own);
  }
}, "Anzeige");

// Wer ein paar Sekunden weder ging noch schaute, hatte vielleicht ein Menü offen und darin die Größe umgestellt
every(20, () => {
  for (const player of everyone()) {
    const own = screens.get(player.id);
    if (!own) continue;
    const { x, y } = player.getRotation(), at = player.location, pose = `${x.toFixed(1)} ${y.toFixed(1)} ${at.x.toFixed(1)} ${at.z.toFixed(1)}`;
    if (pose === own.pose) {
      own.still++;
      continue;
    }
    if (own.still >= STILL && now >= own.again) {
      own.again = now + AGAIN;
      refresh(player);
    }
    own.pose = pose;
    own.still = 0;
  }
}, "Anzeige nachreichen");

world.afterEvents.playerLeave.subscribe(event => {
  screens.delete(event.playerId);
  stages.delete(event.playerId);
});
world.afterEvents.playerSpawn.subscribe(guard("Anzeige", ({ player }) => refresh(player)));
world.afterEvents.playerDimensionChange.subscribe(guard("Anzeige", ({ player }) => refresh(player)));
world.afterEvents.playerInputModeChange?.subscribe(guard("Anzeige", ({ player }) => refresh(player)));      // von Tasten zum Tippen: Die Leisten liegen anders
