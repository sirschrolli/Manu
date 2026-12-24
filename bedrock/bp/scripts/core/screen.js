// Eigene Anzeigen am Bildschirm: JSON-UI liest den Titel mit und fängt ab, was mit „kaw:“ beginnt (den gewöhnlichen Titel blendet
// rp/ui/hud_screen.held.part.json dann aus). Es gibt nur diesen einen Kanal, und kommen zwei Nachrichten im selben Augenblick an, sieht das Gerät nur die
// letzte – darum geht alles hier hindurch, eine nach der anderen.
//
//   mark(player, "kaw:karte", ["§6", t("…")])     setzt das Feld; geschickt wird nur, was sich geändert hat. `{ first: true }` drängelt sich vor
//   unmark(player, "kaw:karte")                   leert es (dasselbe wie mark mit "")
//   refresh(player)                               alles noch einmal, bald
//   carry(player => "kaw:b…")                     was als UNTERTITEL mitreist: bei jeder Nachricht gefragt (muss fertig bereitliegen), "" für nichts
//   nudge(player)                                 der Untertitel hat sich geändert: bald etwas schicken, auch wenn sonst nichts ansteht
//
// DER ZUSTAND. Was dauernd zu sehen ist und feste Stellen hat (STATE), reist zusammen in einer einzigen Nachricht („kaw:z“), dahinter der eine Text, den das Gerät
// übersetzt („kaw:satz“). Geht eine Nachricht verloren, fehlt also nie die Hälfte, und nach einer einzigen steht alles wieder da.
//
// VERLUSTE. Die Leitung zu einem Realm bündelt Nachrichten, und nach jedem Weltwechsel, einem Tod oder einem Fenster baut das Gerät seinen Bildschirm neu auf:
// Alles Gemerkte ist weg, ohne dass der Server davon erfährt. Darum kommt jede Änderung nach einer Sekunde noch einmal, alles Sichtbare alle drei Sekunden, nach
// einem Wechsel eine Weile lang jede Sekunde – und was leer wird, dreimal. Teuer ist das nicht: Dieselbe Nachricht ändert am Bildschirm nichts.
//
// INHALTE. Das Gerät macht aus allem, was mit einer Ziffer beginnt, eine Zahl („020“ wird 20, „inf…“ unendlich). Was ein Bildname oder ein Text werden soll, muss
// deshalb mit einem Buchstaben oder einer Farbe beginnen (`odd`; die Proben melden es).
//
// GROSSE TITEL (`title` in core/text.js) stehen als Karte im Feld „kaw:titel“: Ein echter Titel und unsere Nachrichten würden einander verdrängen. Nur wer in den
// Einstellungen die einfache Zeile gewählt hat (`ask("plain_screen")` – ein Bildschirm, den andere Pakete umgebaut haben), sieht weiter die des Spiels.
import { world } from "@minecraft/server";
import { ask } from "./bus.js";
import { everyone } from "./everyone.js";
import { join, titles } from "./text.js";
import { every, guard, later, report } from "./time.js";

/** Abstand zweier Nachrichten (Ticks): So hat auch ein langsames Gerät sicher ein Bild dazwischen gezeichnet, und die Leitung bündelt sie selten. */
const STEP = 4;
/** Wiederholungen (Ticks): eine Änderung einmal nach ECHO, Sichtbares alle BEAT, nach einem Wechsel FRESH lang alle ECHO; Leeres nach diesen Abständen. */
const ECHO = 20, BEAT = 60, FRESH = 240, GONE = [20, 60];

/** Die Zustandsnachricht: Feld -> Stellen (was kürzer ist, füllen Punkte auf). Dieselbe Tabelle steht in tools/kaw/leiste.py; check.py vergleicht beide. */
export const STATE = new Map([["kaw:held", 27], ["kaw:magie", 56], ["kaw:evS", 8], ["kaw:evT", 12], ["kaw:dunV", 4], ["kaw:dunU", 6], ["kaw:dunZ", 10]]);
const WHOLE = "kaw:z", TAIL = "kaw:satz";
/** Steht in diesen beiden nichts, reist trotzdem etwas mit: lauter Nullen. */
export const ZERO = { "kaw:held": "l0000a0x1000h000k00r00t0000", "kaw:magie": "a0x1000s0000mana" };
const width = text => {
  let n = 0;
  for (const c of text) n += c < "\u0080" ? 1 : c < "\u0800" ? 2 : c < "\u{10000}" ? 3 : 4;       // geschnitten wird nach Bytes
  return n;
};

/**
 * Spieler -> { fields: Map(Feld -> { text, content, since: ungeschickt seit, again: dann noch einmal, left: so oft wird das Leere noch wiederholt }),
 *   parts: Map(Feld des Zustands -> { text, content }), fresh: bis dahin öfter wiederholen, nudged: der Untertitel ist neu, last: letzte Nachricht,
 *   due: vorher ist sicher nichts zu tun, real: bis dahin steht ein echter Titel da }
 */
const screens = new Map();
const screen = player => {
  let found = screens.get(player.id);
  if (!found) screens.set(player.id, (found = { fields: new Map(), parts: new Map(), fresh: 0, nudged: false, last: 0, due: 0, real: 0 }));
  return found;
};

// Auf dem Prüfserver schreibt `shown` mit, welche Texte in den Feldern stehen (tests/lib/augen.js); im fertigen Paket ist es leer.
let shown;
export const watchFields = fn => void (shown = fn);

const empty = text => text === "" || text === "aus" || text === "[]";
/** Womit kein Inhalt beginnen darf (siehe oben). */
export const odd = text => /^(\d|inf|nan|[*+\-/<=>.#])/i.test(text) || /^(yes|no|true|false|and|or|not)$/i.test(text);

/** Eine Zahl auf festen Stellen; und was einer Leiste fehlt, in Tausendsteln (die Oberfläche schneidet weg, was fehlt). */
export const digits = (n, places) => String(Math.max(0, Math.min(10 ** places - 1, Math.round(n) || 0))).padStart(places, "0");
export const gone = share => digits(1000 - 1000 * Math.max(0, Math.min(1, share || 0)), 4);

export function mark(player, name, content = "", { first = false } = {}) {
  if (STATE.has(name)) content = [content].flat().join("");
  const own = screen(player), text = typeof content === "string" ? content : JSON.stringify(content), start = Array.isArray(content) ? content[0] : content;
  if (typeof start === "string" && odd(start)) report("Anzeige", new Error(`${name} beginnt mit „${start.slice(0, 12)}“: Das liest das Gerät als Zahl oder Rechenzeichen`));
  if (STATE.has(name) || name === TAIL) {
    if ((own.parts.get(name)?.text ?? "") === text) return;
    own.parts.set(name, { text, content });
    shown?.(player, name, content);
    return whole(player, own);
  }
  if ((own.fields.get(name)?.text ?? "") === text) return;
  shown?.(player, name, content);
  put(player, own, name, text, content, first);
}

/** Trägt einen neuen Inhalt ein. Wer ihn gerade nicht sehen darf (`only`), bekommt ihn erst danach. */
function put(player, own, name, text, content, first = false) {
  const old = own.fields.get(name), open = allowed(player, name);
  const wait = open ? { since: first ? 0 : old?.since ?? now, again: undefined, left: GONE.length } : { since: old?.since, again: old?.again, left: old?.left ?? 0 };
  own.fields.set(name, { text, content, ...wait });
  own.due = 0;
}

/** Setzt die Zustandsnachricht neu zusammen. */
function whole(player, own) {
  const tail = own.parts.get(TAIL);
  let head = "", seen = !empty(tail?.text ?? "");
  for (const [name, room] of STATE) {
    const text = own.parts.get(name)?.text ?? "";
    let piece = empty(text) ? ZERO[name] ?? "" : text;
    if (width(piece) > room) {
      report("Anzeige", new Error(`${name}: „${piece}“ hat ${width(piece)} Stellen statt ${room}`));
      piece = ZERO[name] ?? "";
    }
    seen ||= !empty(text);
    head += piece + ".".repeat(room - width(piece));
  }
  const text = seen ? JSON.stringify([head, tail?.content ?? ""]) : "";
  if ((own.fields.get(WHOLE)?.text ?? "") !== text) put(player, own, WHOLE, text, [head, ...[tail?.content ?? ""].flat()]);
}
const NOTHING = [...STATE].map(([name, room]) => (ZERO[name] ?? "").padEnd(room, ".")).join("");
/** Was ein leeres Feld schickt: Der Zustand hat auch dann seine Stellen. */
const blank = name => (name === WHOLE ? NOTHING : "");

const stages = new Map();
const allowed = (player, name) => !stages.has(player.id) || stages.get(player.id).some(start => name.startsWith(start));
/**
 * Bühne frei (Warteraum, Intro): Von jetzt an sieht der Spieler nur Felder, die so beginnen (`only(player, ["kaw:intro"])`); alle anderen sind leer
 * und kommen mit `only(player)` wieder.
 */
export function only(player, starts) {
  const own = screen(player);
  if (starts) stages.set(player.id, starts);
  else if (!stages.delete(player.id)) return;
  for (const [name, field] of own.fields) if (!empty(field.text) && (!starts || !allowed(player, name))) Object.assign(field, { since: now, left: GONE.length });
  own.due = 0;
}

export const unmark = (player, name) => mark(player, name, "");

/** Was gerade in einem Feld steht (für Proben); undefined: nichts. */
export const marked = (player, name) => {
  const own = screens.get(player.id), found = own?.parts.get(name) ?? own?.fields.get(name);
  return found && !empty(found.text) ? found.content : undefined;
};
/** Wie viele Felder ihm noch zu schicken sind (für Proben). */
export const pending = player => [...screens.get(player.id)?.fields.values() ?? []].filter(({ since }) => since !== undefined).length;

/** Alles Sichtbare noch einmal, und eine Weile lang öfter: Sein Bildschirm ist wohl neu (nach dem Betreten, einem Tod, einem Weltwechsel, einem Fenster). */
export function refresh(player, ticks = FRESH) {
  const own = screens.get(player.id);
  if (!own) return;
  own.fresh = Math.max(own.fresh, now + ticks);
  own.nudged = true;
  for (const [name, field] of own.fields) if (!empty(field.text) && allowed(player, name)) field.since ??= now;
}

// ------------------------------------------------------------------------------------------- Der Untertitel
const carriers = [];
export const carry = fn => void carriers.push(fn);
export const nudge = player => void (screen(player).nudged = true);
function carried(player) {
  for (const fn of carriers) {
    const content = fn(player);
    if (content !== undefined && content !== "") return typeof content === "string" ? content : join(...content);
  }
  return undefined;
}

// ------------------------------------------------------------------------------------------- Schicken
function send(player, own, name, content) {
  const subtitle = carried(player);
  own.nudged = false;
  own.last = now;
  player.onScreenDisplay.setTitle(join(name, ...[content].flat()), { fadeInDuration: 0, stayDuration: 1, fadeOutDuration: 0, ...(subtitle === undefined ? {} : { subtitle }) });
}

/** Was als Nächstes dran ist: das Geänderte, das am längsten wartet, sonst eine fällige Wiederholung. */
function choose(own) {
  let best, due = Infinity;
  for (const [name, field] of own.fields) {
    const at = field.since ?? field.again;
    if (at === undefined) continue;
    due = Math.min(due, at);
    const rank = field.since === undefined ? 1 : 0;
    if (at <= now && (!best || rank < best.rank || (rank === best.rank && at < best.at))) best = { name, field, rank, at };
  }
  own.due = best ? 0 : due;
  return best;
}

function step(player, own) {
  const best = choose(own);
  if (!best) {
    // Nur der Untertitel ist neu oder lange nicht wiederholt: mit dem Zustand hinaus
    if (own.nudged || (carriers.length && now >= own.last + BEAT && carried(player) !== undefined)) {
      const { text = "", content } = own.fields.get(WHOLE) ?? {};
      send(player, own, WHOLE, empty(text) || !allowed(player, WHOLE) ? NOTHING : content);
    }
    return;
  }
  const { name, field, rank } = best, none = empty(field.text) || !allowed(player, name);
  send(player, own, name, none ? blank(name) : field.content);
  field.since = undefined;
  if (!none) field.again = now + (rank === 0 || now < own.fresh ? ECHO : BEAT);
  else if (field.left > 0) field.again = now + GONE[GONE.length - field.left--];
  else if (empty(field.text)) own.fields.delete(name);
  else field.again = undefined;                                       // darf er gerade nicht sehen
}

let now = 1;          // eigene Uhr in Ticks: spart eine Frage ans Spiel
every(STEP, () => {
  now += STEP;
  for (const player of everyone()) {
    const own = screens.get(player.id);
    if (own && now >= own.real && (own.nudged || now >= own.due || now >= own.last + BEAT)) step(player, own);
  }
}, "Anzeige");

// ------------------------------------------------------------------------------------------- Große Titel
titles((player, big, small, ticks) => {
  if (ask("plain_screen", { player }, false)) {
    screen(player).real = now + ticks;
    return false;
  }
  const content = small === undefined ? ["§r", big] : ["§r", big, "\n§r", small], text = JSON.stringify(content);
  mark(player, "kaw:titel", content, { first: true });
  later(ticks, () => player.isValid && screens.get(player.id)?.fields.get("kaw:titel")?.text === text && mark(player, "kaw:titel", ""), "Großer Titel");
  return true;
});

world.afterEvents.playerLeave.subscribe(event => {
  screens.delete(event.playerId);
  stages.delete(event.playerId);
});
world.afterEvents.playerSpawn.subscribe(guard("Anzeige", ({ player }) => refresh(player)));
world.afterEvents.playerDimensionChange.subscribe(guard("Anzeige", ({ player }) => refresh(player, 2 * FRESH)));
world.afterEvents.playerInputModeChange?.subscribe(guard("Anzeige", ({ player }) => refresh(player)));      // von Tasten zum Tippen: Die Leisten liegen anders
