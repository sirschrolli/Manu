// Eigene Anzeigen am Bildschirm: JSON-UI liest den Titel mit und fängt ab, was mit „kaw:“ beginnt (den gewöhnlichen Titel blendet
// rp/ui/hud_screen.held.part.json dann aus). Es gibt nur diesen einen Kanal, und kommen zwei Nachrichten im selben Augenblick an, sieht das Gerät nur die
// letzte – darum geht alles hier hindurch, eine nach der anderen.
//
//   mark(player, "kaw:karte", ["§6", t("…")])     setzt das Feld; geschickt wird nur, was sich geändert hat. `{ first: true }` drängelt sich vor
//   unmark(player, "kaw:karte")                   leert es (dasselbe wie mark mit "")
//   refresh(player)                               alles noch einmal, bald
//   carry(player => "kaw:b…")                     was als UNTERTITEL mitreist: bei jeder Nachricht gefragt (muss fertig bereitliegen), "" für nichts
//   nudge(player)                                 der Untertitel hat sich geändert: bald etwas schicken, auch wenn sonst nichts ansteht
//   preload(player, "textures/kaw/item/crown")    gleich wird dieses Bild gebraucht: laden lassen (siehe BILDER)
//   arriving(player)                              er lädt wohl noch eine Welt: Meldungen warten besser
//   scene(player, "aufstieg", 68, { "kaw:stufe": […] })       eine Szene, die das Gerät von selbst abspielt (tools/kaw/szenen.py), samt den Worten darin
//   activation(player, "totem_ember")             ein Gegenstand wirbelt groß ins Bild und wieder fort (das Totem von Minecraft)
//   shimmer(player, "fae")                        er steht in einem Tor: Der Schimmer nimmt zu, bis `shimmer(player)` ihn beendet
//   large(player)                                 sein Bildschirm hat Platz für die große Fassung einer Anzeige (jede sagt es ihrem Feld selbst)
//
// DER ZUSTAND. Was dauernd zu sehen ist und feste Stellen hat (STATE), reist zusammen in einer einzigen Nachricht („kaw:z“), dahinter der eine Text, den das Gerät
// übersetzt („kaw:satz“). Geht eine Nachricht verloren, fehlt also nie die Hälfte, und nach einer einzigen steht alles wieder da.
//
// VERLUSTE. Die Leitung zu einem Realm bündelt Nachrichten, und nach jedem Weltwechsel oder Tod baut das Gerät seinen Bildschirm neu auf: Alles Gemerkte ist weg,
// ohne dass der Server davon erfährt. (Hinter einem Fenster bleibt es stehen, im Film vom 24.12. zu sehen.) Darum kommt jede Änderung nach einer Sekunde noch
// einmal, alles Sichtbare alle drei Sekunden, nach einem Wechsel eine Weile lang jede Sekunde – und was leer wird, dreimal. Teuer ist das nicht: Dieselbe
// Nachricht ändert am Bildschirm nichts.
//
// BILDER. Ein Bild, das die PS5 noch nicht geladen hat, fehlt 183 ms lang ganz (gemessen). Was sich im Spiel ändert, wechselt deshalb nie den Bildnamen; was
// erst später feststeht (das Bild einer Meldung), nennt `preload` mindestens zehn Ticks vorher. Alle anderen zeigt das Gerät nach jedem Neuaufbau ein paar Sekunden
// lang als fast durchsichtige Punkte („kaw:vorrat“, tools/kaw/anzeigen.py) und behält sie; dann verschwindet dieser Vorrat, denn auch ein Punkt kostet je Bild.
//
// INHALTE. Das Gerät macht aus allem, was mit einer Ziffer beginnt, eine Zahl („020“ wird 20, „inf…“ unendlich). Was ein Bildname oder ein Text werden soll, muss
// deshalb mit einem Buchstaben oder einer Farbe beginnen (`odd`; die Proben melden es).
//
// GROSSE TITEL (`title` in core/text.js) stehen als Karte im Feld „kaw:titel“: Ein echter Titel und unsere Nachrichten würden einander verdrängen. Nur wer in den
// Einstellungen die einfache Zeile gewählt hat (`ask("plain_screen")` – ein Bildschirm, den andere Pakete umgebaut haben), sieht weiter die des Spiels.
import { world } from "@minecraft/server";
import { ask } from "./bus.js";
import { onTouch } from "./device.js";
import { everyone } from "./everyone.js";
import { centre, join, titles } from "./text.js";
import { every, guard, later, report } from "./time.js";

/** Abstand zweier Nachrichten (Ticks): So hat auch ein langsames Gerät sicher ein Bild dazwischen gezeichnet, und die Leitung bündelt sie selten. */
const STEP = 4;
/** Wiederholungen (Ticks): eine Änderung einmal nach ECHO, Sichtbares alle BEAT, nach einem Wechsel FRESH lang alle ECHO; Leeres nach diesen Abständen. */
const ECHO = 20, BEAT = 60, FRESH = 240, GONE = [20, 60];
/** So lange (Ticks) steht nach einem Neuaufbau der Vorrat an Bildern da. */
const STOCK = 100;

/** Die Zustandsnachricht: Feld -> Stellen (was kürzer ist, füllen Punkte auf). Dieselbe Tabelle steht in tools/kaw/leiste.py; check.py vergleicht beide. */
export const STATE = new Map([["kaw:held", 17], ["kaw:neu", 6], ["kaw:blut", 9], ["kaw:leben", 17], ["kaw:gold", 17], ["kaw:panzer", 17], ["kaw:weh", 6], ["kaw:magie", 48], ["kaw:zauber", 19], ["kaw:ritt", 13], ["kaw:evS", 8], ["kaw:evT", 12], ["kaw:dunV", 4], ["kaw:dunU", 6], ["kaw:dunZ", 10], ["kaw:szene", 4], ["kaw:tor", 2], ["kaw:stein", 5], ["kaw:vorrat", 2], ["kaw:wirk", 16]]);
const WHOLE = "kaw:z", TAIL = "kaw:satz";
/** Steht in diesen nichts, reist trotzdem etwas mit: lauter Nullen. */
export const ZERO = { "kaw:held": "l1000a0x1000t1000", "kaw:neu": "n00000", "kaw:blut": "b10101010", "kaw:leben": "r0xx1000", "kaw:gold": "r0xx1000", "kaw:panzer": "r0xx1000", "kaw:weh": "w01000",
  "kaw:magie": "a0x1000s1000mana............m0c1000e1n0000r000h1", "kaw:zauber": "z0s1000fire.......1", "kaw:ritt": "m00x1000n0000", "kaw:szene": "a0b0", "kaw:tor": "t0", "kaw:stein": "s0000", "kaw:vorrat": "v0", "kaw:wirk": `w${"0".repeat(15)}` };
const width = text => {
  let n = 0;
  for (const c of text) n += c < "\u0080" ? 1 : c < "\u0800" ? 2 : c < "\u{10000}" ? 3 : 4;       // geschnitten wird nach Bytes
  return n;
};

/**
 * Spieler -> { fields: Map(Feld -> { text, content, since: ungeschickt seit, again: dann noch einmal, left: so oft wird das Leere noch wiederholt }),
 *   parts: Map(Feld des Zustands -> { text, content }), fresh: bis dahin öfter wiederholen, nudged: der Untertitel ist neu, last: letzte Nachricht,
 *   stock: bis dahin steht der Vorrat da (0: gar nicht), due: vorher ist sicher nichts zu tun, real: bis dahin steht ein echter Titel da, away: bis dahin lädt er wohl noch, pose: so stand er dabei, turn: welche Fabrik dran ist,
 *   words: die Felder der Szene, die gerade läuft, run: { name }: sie selbst, stage: bis dahin gehört die Bildmitte dem Aufstieg }
 */
const screens = new Map();
const screen = player => {
  let found = screens.get(player.id);
  if (!found) screens.set(player.id, (found = { fields: new Map(), parts: new Map(), fresh: 0, nudged: false, last: 0, stock: 0, due: 0, real: 0, away: 0, pose: "", turn: false, words: [], stage: 0 }));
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

/**
 * Hat sein Bildschirm Platz für die große Fassung unserer Anzeigen? Am Fernseher einer Konsole ist die Oberfläche 960 × 540 Punkte groß, in Java meist 480 × 270: Dort wäre
 * jede Schrift halb so groß wie dort. Sonst sagt es die Fenstergröße, die er gewählt hat (hero/look.js); mit dem Finger ist der Platz immer knapp.
 */
export function large(player) {
  if (onTouch(player)) return false;
  const chosen = ask("window_size", { player });
  if (chosen === "normal" || chosen === "big" || chosen === "huge") return chosen !== "normal";
  try {
    return player.clientSystemInfo.platformType === "Console";
  } catch {
    return false;                                                     // lädt noch
  }
}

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
  const before = own.fields.get(name)?.text ?? "";
  if (before === text || (empty(before) && empty(text))) return;      // „[]“ ist so leer wie „“: Sonst ginge ein leeres Feld, das jemand jede Sekunde nennt, ewig hinaus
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

const SOON = "kaw:bald";
/** Geht einmal hinaus und wird nicht wiederholt. */
export const preload = (player, path) => mark(player, SOON, path);

/** Was gerade in einem Feld steht (für Proben); undefined: nichts. */
export const marked = (player, name) => {
  const own = screens.get(player.id), found = own?.parts.get(name) ?? own?.fields.get(name);
  return found && !empty(found.text) ? found.content : undefined;
};
/** Wie viele Felder ihm noch zu schicken sind (für Proben). */
export const pending = player => [...screens.get(player.id)?.fields.values() ?? []].filter(({ since }) => since !== undefined).length;

/** Alles Sichtbare noch einmal, und eine Weile lang öfter: Sein Bildschirm ist wohl neu (nach dem Betreten, einem Tod, einem Weltwechsel; kürzer nach einem Fenster). */
export function refresh(player, ticks = FRESH) {
  const own = screens.get(player.id);
  if (!own) return;
  own.fresh = Math.max(own.fresh, now + ticks);
  if (ticks >= FRESH) {                                               // neu aufgebaut: Seine Bilder muss es wieder laden (nach einem Fenster nicht)
    own.stock = now + STOCK;
    mark(player, "kaw:vorrat", "v1");
  }
  own.nudged = true;
  for (const [name, field] of own.fields) if (name !== SOON && !empty(field.text) && allowed(player, name)) field.since ??= now;
}

/** So lange lädt ein Gerät höchstens an einer Welt (Ticks); rührt er sich vorher, ist er da. */
const LOADING = 160;
const poseOf = player => {
  const { x, y } = player.getRotation();
  return `${x.toFixed(1)} ${y.toFixed(1)}`;
};
function leave(player) {
  const own = screen(player);
  Object.assign(own, { away: now + LOADING, pose: poseOf(player) });
}
export function arriving(player) {
  const own = screens.get(player.id);
  if (!own || now >= own.away) return false;
  if (now > own.away - LOADING + 30 && poseOf(player) !== own.pose) own.away = 0;
  return now < own.away;
}

/** Im Feld steht eine Szene mit ihrem Platz hier (ab 1, nach der 9 kommt A); dieselbe Reihenfolge wie ORDER in tools/kaw/szenen.py. „_klein“: dieselbe für Bildschirme mit wenig Platz. */
const SCENES = ["aufstieg", "unsterblich", "firmament", "sun_heart", "aufstieg_offen", "aufstieg_gross", "relikt", "aufstieg_klein", "aufstieg_offen_klein", "aufstieg_gross_klein",
  "unsterblich_klein"];
/**
 * Zwei Fabriken je Szene wechseln sich ab: Nur was neu entsteht, bewegt sich von vorn. Falsch, wenn seine Anzeige keine Szenen kennt.
 * `words`: was darin steht (Feld -> Inhalt; geht vor ihr hinaus und verschwindet mit ihr).
 */
export function scene(player, name, ticks = 70, words = {}) {
  if (ask("plain_screen", { player }, false)) return false;
  const spot = !large(player) && SCENES.indexOf(`${name}_klein`) + 1 || SCENES.indexOf(name) + 1, sign = spot.toString(16).toUpperCase();
  const own = screen(player), run = { name }, drop = kept => own.words.filter(field => !(field in kept)).forEach(field => unmark(player, field));
  own.turn = !own.turn;
  drop(words);
  Object.assign(own, { words: Object.keys(words), run, stage: name.startsWith("aufstieg") ? now + ticks : 0 });
  for (const field of own.words) mark(player, field, words[field], { first: true });
  mark(player, "kaw:szene", own.turn ? `a${sign}b0` : `a0b${sign}`);
  later(ticks, () => {
    if (!player.isValid || own.run !== run) return;                               // (die nächste läuft schon, vielleicht mit denselben Feldern)
    mark(player, "kaw:szene", "");
    drop({});
    Object.assign(own, { words: [], run: undefined });
  }, "Szene");
  return true;
}
/** Welche Szene läuft bei ihm gerade (für Proben)? */
export const playing = player => screens.get(player.id)?.run?.name;
/** Ein Gegenstand (sein Bild in textures/kaw/item) wirbelt groß ins Bild und wieder fort, wie das Totem von Minecraft. */
export const activation = (player, item) => scene(player, "relikt", 44, { "kaw:relikt": item });
/** Läuft bei ihm gerade die Szene des Aufstiegs? Steht die Titelkarte eines Kapitels da (story/narrator.js)? Dann warten große Titel (`title` in core/text.js). */
export const rising = player => (screens.get(player.id)?.stage ?? 0) > now;
export const carded = player => !!marked(player, "kaw:karte") && !!ask("chapter_card", { player }, false);
centre(player => (rising(player) ? screen(player).stage - now : carded(player) ? 10 : 0));

/** Tore, deren Schimmer es gibt (dieselbe Reihenfolge wie GATES in tools/kaw/szenen.py). */
const GATES = ["", "fae", "tide", "shadow", "void", "abyss"];
export const shimmer = (player, gate = "") => mark(player, "kaw:tor", gate && `t${GATES.indexOf(gate)}`);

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

/** Die Bilder sind geladen: Der Vorrat verschwindet. Solange er noch lädt oder die Bühne einem Intro gehört, hat er sie nicht gesehen. */
function clear(player, own) {
  if (arriving(player) || !allowed(player, WHOLE)) own.stock = now + STOCK;
  else own.stock = 0, mark(player, "kaw:vorrat", "");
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
  field.since = undefined;
  if (name === SOON) field.again = undefined;
  else if (!none) field.again = now + (rank === 0 || now < own.fresh ? ECHO : BEAT);
  else if (field.left > 0) field.again = now + GONE[GONE.length - field.left--];
  else if (empty(field.text)) own.fields.delete(name);
  else field.again = undefined;                                       // darf er gerade nicht sehen
  // (zuletzt: Nimmt das Spiel einen Inhalt nicht an, hält er die anderen Felder nicht auf)
  send(player, own, name, none ? blank(name) : field.content);
}

let now = 1;          // eigene Uhr in Ticks: spart eine Frage ans Spiel
every(STEP, () => {
  now += STEP;
  for (const player of everyone()) {
    const own = screens.get(player.id);
    if (own?.stock && now >= own.stock) clear(player, own);
    if (own && now >= own.real && (own.nudged || now >= own.due || now >= own.last + BEAT)) step(player, own);
  }
}, "Anzeige");

// ------------------------------------------------------------------------------------------- Karten, die kommen und gehen
/**
 * Titelkarte, großer Titel, Kärtchen und Erzähler kommen sanft und verblassen sanft, in zwei Größen (tools/kaw/anzeigen.py, `staged`). Das erste Zeichen ihrer Nachricht sagt
 * beides: a steht, b steht groß, c und d sind dieselben im Gehen. (Das Dach dahinter braucht das Gerät: Es zieht das Vorzeichen ab, wo immer es im Text steht – ein bloßes „a“
 * verschwände aus jedem Wort.) Solange eine Karte steht, darf sich ihr Text ändern.
 */
export function raise(player, name, content, options) {
  const parts = [content].flat(), [start, ...others] = parts;
  mark(player, name, [`${large(player) ? "b" : "a"}^${typeof start === "string" ? start : ""}`, ...(typeof start === "string" ? others : parts)], options);
}
/** Lässt sie verblassen und räumt sie nach `ticks` weg. Kam inzwischen eine andere, bleibt die. */
export function lower(player, name, ticks = 12) {
  const [start = "", ...others] = [marked(player, name) ?? []].flat();
  if (!/^[ab]/.test(start)) return;
  const going = [`${start[0] === "a" ? "c" : "d"}${start.slice(1)}`, ...others];
  mark(player, name, going, { first: true });
  later(ticks, () => player.isValid && marked(player, name) === going && mark(player, name, ""), "Karte weg");
}

// ------------------------------------------------------------------------------------------- Große Titel
/** Der große Titel als gemalte Karte; seine letzten Ticks verblasst er. (Dass er wartet, solange die Bildmitte vergeben ist, regelt `title` in core/text.js mit `centre`.) */
const FAREWELL = 10;
titles((player, big, small, ticks) => {
  if (ask("plain_screen", { player }, false)) {
    screen(player).real = now + ticks;
    return false;
  }
  raise(player, "kaw:titel", small === undefined ? ["§r", big] : ["§r", big, "\n§r", small], { first: true });
  const standing = marked(player, "kaw:titel");
  later(Math.max(1, ticks - FAREWELL), () => player.isValid && marked(player, "kaw:titel") === standing && lower(player, "kaw:titel", FAREWELL), "Großer Titel");
  return true;
});

world.afterEvents.playerLeave.subscribe(event => {
  screens.delete(event.playerId);
  stages.delete(event.playerId);
});
// (Wer im selben Augenblick die Welt verlässt, ist hier schon fort)
world.afterEvents.playerSpawn.subscribe(guard("Anzeige", ({ player, initialSpawn }) => {
  if (!player.isValid) return;
  if (initialSpawn) leave(player);
  refresh(player);
}));
world.afterEvents.playerDimensionChange.subscribe(guard("Anzeige", ({ player }) => {
  if (!player.isValid) return;
  leave(player);
  refresh(player, 2 * FRESH);
}));
world.afterEvents.playerInputModeChange?.subscribe(guard("Anzeige", ({ player }) => player.isValid && refresh(player)));      // von Tasten zum Tippen: Die Leisten liegen anders
