// Fenster. Alle warten, bis der Spieler frei ist (sonst ginge das Fenster verloren, wenn gerade der Chat offen ist).
import { system } from "@minecraft/server";
import { ActionFormData, FormCancelationReason, MessageFormData, ModalFormData } from "@minecraft/server-ui";
import { BAR, FEET, FIRST_ICON, ICONS, PAGES, PAPER, PLACES, SIZE, VEIL, STONES } from "../data/windows.js";
import { onGamepad, onTouch } from "./device.js";
import { ink } from "./ink.js";
import { measured } from "./lag.js";
import { windowsOf } from "./press.js";
import { refresh } from "./screen.js";
import { report } from "./time.js";
import { join, raw, suited, t } from "./text.js";

// Nur für Proben: vorbereitete Antworten, denn ein simulierter Spieler hat keinen Bildschirm. Je Fenster eine: bei einer Liste ein Stück aus
// Text oder Schlüssel des Knopfs (oder seine Nummer), bei einem Formular die Werte, bei Ja/Nein true oder false.
const prepared = new Map();
export const answers = (player, list) => void prepared.set(player.id, [...list]);
/** Ebenso, aber jemand entscheidet erst, wenn das Fenster kommt: `decide({ title, buttons | fields | yes })` gibt die Nummer, die Werte oder Ja/Nein zurück. */
export const decides = (player, decide) => void prepared.set(player.id, decide);
const answer = (player, window) => {
  const given = prepared.get(player.id);
  return typeof given === "function" ? given(window) : given.shift();
};
export const clearAnswers = () => prepared.clear();
/** Antwortet hier eine Probe statt eines Menschen? */
export const rehearsed = player => prepared.has(player.id);

// Auf dem Prüfserver schreibt `seen` mit, was in jedem Fenster steht (tests/lib/augen.js); im fertigen Paket ist es leer.
let seen;
export const watchWindows = fn => void (seen = fn);

/** Spieler -> [{ name, since }]: welche unserer Fenster er offen hat oder gleich bekommt, und seit wann (Tick) */
const open = new Map(), engaged = new Set();
/** Wer gerade eines unserer Fenster offen hat oder in ein Minispiel vertieft ist (der Erzähler wartet solange). */
export const windowOpen = player => open.has(player.id) || engaged.has(player.id);
/** Hat er eines unserer Fenster vor sich, oder drückte er eben noch einen Knopf darin? (Die Zahlen tun dort beides zugleich: einen Knopf drücken und den Platz wechseln.) Wer läuft, hat keines:
 *  Dann ist es noch unterwegs oder ging verloren. */
export function inForm(player) {
  if (system.currentTick - (chose.get(player.id) ?? -100) <= 2) return true;
  const own = open.get(player.id), { x, y } = own ? player.inputInfo.getMovementVector() : {};
  if (own && (x || y) && !own.some(underway)) open.delete(player.id);
  return !!own && !x && !y;
}
/** Bis das Fenster über einen Realm auf seinem Bildschirm steht, vergeht eine Viertelsekunde: So lange (Ticks, reichlich) kann noch ankommen, was er davor gedrückt hat. */
const UNDERWAY = 40;
const underway = ({ since }) => system.currentTick - since < UNDERWAY;
// Solange gilt kein Antippen. Kommt später noch eines, hat er gar kein Fenster vor sich: Dann ging es unterwegs verloren.
windowsOf(player => {
  const own = open.get(player.id);
  if (!own || own.some(underway)) return !!own;
  open.delete(player.id);
  return false;
});
/** Woran man dasselbe Fenster erkennt: an der Überschrift, eine Frage auch an ihrem Text. */
const nameOf = ({ title, body, way }) => JSON.stringify(way ? [title, body] : title);
/** Kommt dieses Fenster gerade erst? Dann hat er noch einmal geklickt oder die Taste gehalten, und ein zweites ginge auf, sobald er das erste schließt. */
const coming = (player, name) => open.get(player.id)?.some(one => one.name === name && underway(one)) ?? false;
/** Merkt sich, dass es offen ist; was zurückkommt, vergisst es wieder. */
function opened(player, name) {
  const mine = { name, since: system.currentTick };
  open.set(player.id, [...open.get(player.id) ?? [], mine]);
  return () => {
    const rest = open.get(player.id)?.filter(one => one !== mine) ?? [];
    if (rest.length) open.set(player.id, rest);
    else open.delete(player.id);
  };
}
/** Ein Minispiel beginnt oder endet: Es braucht die Zeile über der Schnellleiste und die ganze Aufmerksamkeit. */
export const engage = (player, on) => void (on ? engaged.add(player.id) : engaged.delete(player.id));

// Unsere Fenster zeichnet das Ressourcenpaket selbst (rp/ui/kaw_fenster.json): Unsichtbare Farbzeichen am Anfang des Titels sagen ihm, welche Seite, und wie
// groß. Wie sie bei wem aussehen, bestimmt hero/look.js: of(player) = "normal", "big", "huge" oder nichts (dann sind es Mojangs graue Listen), first(player)
// fragt einmal nach der Größe, used und closed melden, ob jemand etwas angeklickt oder nur geschlossen hat.
let look = { of: () => undefined };
export const windowLook = how => void (look = { ...look, ...how });
/** "normal", "big" oder "huge", wenn er die gezeichneten Fenster hat. */
export const drawn = player => look.of(player);
/** Ein Text mit unsichtbaren Zeichen davor – so flach wie möglich, denn ein Fenster hat bis zu sechzig davon. */
const led = (signs, text, ground) => ({ rawtext: [{ text: signs }, ...ink(text, ground).rawtext] });
const veil = (player, page) => `${VEIL}${SIZE[page === PAGES.size ? "normal" : look.of(player) ?? "normal"]}${page}§r`;

// Zwei Häute, dieselben Seiten: Siedlung, Aufträge, Handel, Heer, Geschichte und Bücher liegen wie in Java auf Pergament; der Held, seine Zauber und Sterne,
// Dungeon, Einstellungen und alles für den Spielleiter bleiben dunkel mit goldenem Rand. Es zählt der erste Schlüssel im Titel (ein bloßer Name: Pergament).
const DARK = new RegExp(["^(accessory|constellation|hero|rune|spell|vampire|enchantment)\\.kingdomsatwar", "^kaw\\.(hero|options|admin|mode|magie|dungeon|helfer|hub\\.(admin|more|title)|events\\.(admin|vampire)|\\w+\\.admin)\\b",
  "^gui\\.kingdomsatwar\\.(accessories|blood_path|character|spell_wheel|star_chart|tarot|tree)\\b", "^container\\.(beacon$|kingdomsatwar\\.(magic_table|rune_forge))", "^screen\\.kingdomsatwar\\.dungeon_master",
  "^kingdomsatwar\\.configuration", "^entity\\.kingdomsatwar:vampire"].join("|"));
const firstKey = text => text?.translate ?? text?.rawtext?.map(firstKey).find(Boolean);
const onPaper = title => !DARK.test(firstKey(title) ?? "");

/** So kurz nach dem Aufgehen (Ticks) gilt ein Klick noch als zweiter eines Doppelklicks: Er galt dem Fenster davor. Wie weit der Server weg ist, spielt keine
 *  Rolle – beide Klicks sind gleich lange unterwegs. Kam das Fenster nicht aus einem anderen (die Buch-Taste, ein Händler), zählt auch der schnellste. */
const HASTY = 5;
/** Spieler -> Tick, in dem er zuletzt etwas gewählt hat */
const chose = new Map();
/** Jeder Knopf schließt das Fenster auf dem Gerät sofort, und bis das nächste dort ist, vergeht über einen Realm eine Viertelsekunde: So lange steht er wieder in der Welt. Klickt er da noch
 *  einmal (ein Doppelklick, Ungeduld), ist es ein Schlag auf das, was vor ihm steht. Kann dieser Schlag noch dem Fenster gegolten haben? (town/slip.js) */
const SLIP = 10;
export const slipped = player => system.currentTick - (chose.get(player.id) ?? -100) <= SLIP || (open.get(player.id)?.some(underway) ?? false);
/** Eben hat er in einem Fenster etwas gewählt oder ein Formular abgeschickt. (Proben sagen es selbst.) */
export const clicked = player => void chose.set(player.id, system.currentTick);
/** Zeigt ein Formular, bis er wirklich etwas gewählt hat, und gibt die Nummer zurück. `quick`: ein Knopf, der auch gleich noch einmal gedrückt werden darf (true: jeder). */
async function pick(form, player, name, { quick, takes = () => true } = {}) {
  const inOurs = !!look.of(player);
  let follows = system.currentTick - (chose.get(player.id) ?? -100) < 2 * HASTY;
  for (;;) {
    let since;
    const selection = (await show({ show: to => ((since = system.currentTick), form.show(to)) }, player, name))?.selection;
    if (selection === undefined) {
      if (inOurs && player.isValid) look.closed?.(player);
      return undefined;
    }
    if (inOurs) look.used?.(player);
    if (takes(selection) && (quick === true || selection === quick || quick?.has?.(selection) || !follows || system.currentTick - since >= HASTY)) return selection;
    follows = true;
  }
}

async function show(form, player, name) {
  const closed = opened(player, name);
  try {
    const response = await waitFor(form, player);
    if (response) clicked(player);
    return response;
  } finally {
    closed();
    if (player.isValid) refresh(player, 60);           // was unterwegs verloren ging, während das Fenster davor lag, kommt so noch einmal
  }
}

async function waitFor(form, player) {
  for (let i = 0; i < 80; i++) {
    if (!player.isValid) return undefined;
    const asked = Date.now();
    let response;
    try {
      response = await form.show(player);
    } catch (error) {
      if (!player.isValid || /quit/i.test(String(error))) return undefined;      // er ging, während es offen war
      throw error;
    }
    if (response.canceled && response.cancelationReason === FormCancelationReason.UserBusy) {
      if (player.isValid) measured(player, Date.now() - asked);                      // das sagt sein Gerät sofort, ohne ihn zu fragen: genau der Weg hin und zurück
      await system.waitTicks(i < 20 ? 1 : 5);                                        // gleich nach einem Klick ist er oft nur einen Augenblick beschäftigt
      continue;
    }
    return response.canceled ? undefined : response;
  }
  return undefined;
}

// Ein Handy zeigt etwa acht Knöpfe auf einmal, und durch fünfhundert Fische rollt niemand: Was mehr als MOST Knöpfe hat, liegt auf Seiten zu je PAGE.
// Gezeichnet blättern dann zwei Pfeile in der Leiste unten; in Mojangs Listen steht unten „Weiter“, auf den hinteren Seiten oben „Seite zurück“, bei sehr vielen
// auch „Seite wählen“. Die Überschrift über den Knöpfen wiederholt sich, und wer von einem Eintrag zurückkommt, landet wieder auf derselben Seite.
// „Zurück“ steht immer an derselben Stelle: gezeichnet unten links in der Leiste (gibt es kein Zurück, steht dort „Schließen“), sonst als letzter Knopf.
const MOST = 24, PAGE = 16, MANY = 5;
/** Der Schlüssel eines Textes, der sonst höchstens Farbzeichen enthält. */
const keyOf = text => {
  if (text?.translate) return text.with ? "" : text.translate;
  const told = text?.rawtext?.filter(part => part.text === undefined || part.text.replace(/§./g, "") !== "");
  return told?.length === 1 ? keyOf(told[0]) : "";
};
const ENDS = new Set(["gui.close", "gui.done", "kaw.war.close", "kaw.town.stall.close", "kaw.trade.bye", "kaw.riddle.close", "kaw.map.close", "kaw.dig.tablets.away"]);
/** Führt der Knopf eine Seite zurück (der Platz „Rücken“ heißt auch „back“)? Und schließt er nur? */
const isBack = ({ text, run }) => !!run && /(^|(?<!\.slot)\.)back$/.test(keyOf(text)), isEnd = ({ text, run }) => !!run && ENDS.has(keyOf(text));
const SIGNS = "textures/kaw/gui/fenster/";
/** „Zurück“ und „Schließen“ tragen überall dasselbe Zeichen; eine Reihe ohne Bild bekommt in unseren Fenstern einen Punkt. */
const signOf = entry => (isBack(entry) ? `${SIGNS}zurueck` : `${SIGNS}schluss`), DOT = `${SIGNS}punkt`;
const shut = { text: t("gui.close"), run: () => undefined };
/** Bilder für Reihen, die sagen, wie weit etwas ist: gesperrt, geschafft, hier geht es weiter. */
export const STATE = { locked: "textures/kaw/gui/hero/lock", done: `${SIGNS}gewaehlt`, active: `${SIGNS}weiter` };

function pagesOf(entries) {
  if (entries.filter(entry => entry.run && !isBack(entry)).length <= MOST) return [entries];
  const pages = [];
  let page = [], taps = 0, header;
  for (const entry of entries) {
    if (isBack(entry)) continue;
    const heads = !entry.run && entry.header !== undefined;
    if (taps === PAGE && (entry.run || heads || entry.divider)) {
      pages.push(page);
      page = header && entry.run ? [header] : [];
      taps = 0;
      if (entry.divider) continue;
    }
    if (heads) header = entry;
    page.push(entry);
    if (entry.run) taps++;
  }
  pages.push(page);
  return pages;
}

/** Spieler -> { deep: wie viele Listen ineinander offen sind, at: Map(Titel -> Seite) } */
const places = new Map();
/** Blättern: eine Seite zurück, eine weiter, zu einer beliebigen (für `list(…, { turns })`, wenn ein Fenster selbst Seiten hat). `turn(to)` gibt zurück, was der
 *  Knopf zur Seite `to` tut. */
export function turnsOf(player, now, count, turn) {
  if (count < 2) return undefined;
  const before = now > 0 ? turn(now - 1) : undefined, after = now < count - 1 ? turn(now + 1) : undefined;
  return { before, after, at: [now + 1, count], jump: count === 2 ? before ?? after : async () => {
    const wanted = await form(player, { title: t("kaw.menu.choose_page"), fields: [{ type: "slider", label: t("kaw.menu.page.slider"), min: 1, max: count, value: now + 1 }] });
    return turn(wanted ? Math.round(wanted[0]) - 1 : now)(player);
  } };
}

/** Spieler -> { home, title }: Was das Hauptmenü öffnet, bekommt unten „Zurück“ dorthin, wenn es selbst keins hat – nur sein erstes Fenster, nicht die dahinter. */
const homes = new Map();
export async function homeward(player, home, run) {
  const before = homes.get(player.id), mine = { home, title: undefined };
  homes.set(player.id, mine);
  try {
    return await run(player);
  } finally {
    if (homes.get(player.id) === mine) {
      if (before) homes.set(player.id, before);
      else homes.delete(player.id);
    }
  }
}
function withHome(player, title, entries) {
  const way = homes.get(player.id), name = way && JSON.stringify(title);
  if (!way || (way.title ??= name) !== name || entries.some(isBack)) return entries;
  return [...entries, { text: t("gui.back"), run: way.home }];
}
/** „Zurück“ zum Hauptmenü für ein Fenster, das keine Liste ist (core/board.js) – nichts, wenn er nicht von dort kam. */
export const homeOf = (player, title) => withHome(player, title, [])[0];

/**
 * Eine Liste zum Antippen. `entries`: { text, icon, run, info, focus } – `icon` ist ein Bildpfad, `run` läuft beim Antippen, `focus`: Hier beginnt man mit dem
 * Controller; ein Eintrag ohne `run` ist nur Text, { header } eine Überschrift, { divider: true } eine Trennlinie. Gibt zurück, was `run` zurückgibt.
 * `icons`: Es sind viele Dinge mit eigenem Bild (Fische, Waren, Gerichte) – gezeichnet liegen sie in Fächern nebeneinander wie in einer Truhe, und was es ist,
 * zeigt sich unter der Maus (`about()`: mehr als Text und Zusatz). `rows`: immer Reihen, auch wenn es nur zwei Knöpfe sind. `cards`: bis zu
 * vier große Karten nebeneinander, darauf das Bild `card` (sonst `icon`) und die Schrift; mit `bare` nur das Bild.
 * `wheel`: bis zu acht Dinge im Kreis, `focus` leuchtet, `closed` hat eine silberne Fassung, was kein `run` hat, ist nur Auskunft; `middle`: was in der Mitte steht (wheel_ui.py).
 * `sheet`: bis zu acht Kacheln neben der Figur des Spielers, `middle` steht unter ihr (sheet_ui.py). `chart`: eine Karte aus Bildzeichen (17 mal 11), sie bekommt
 * ihren eigenen Platz neben den Knöpfen; in Mojangs Listen steht sie über dem Text. `page`: ein Fenster, das es nur einmal gibt – "compass" (compass_ui.py) oder
 * "sky" (sky_ui.py); `middle` darf dort eine Reihe von Texten sein – oder "plan": links groß die Bauzeichnung `picture` (drawings.py), darunter der Text, rechts die
 * Knöpfe und unter ihnen die Zahlen (`facts`, sonst stehen sie hinter dem Text); ebenso "blueprint" mit `chart`: Ansicht und Grundriss eines eigenen Plans (town/planart.js). `picture` allein: Ist das Fenster ein Brief, hängt dieses Bild groß daneben. `turns`: Das Fenster hat selbst mehrere Seiten (siehe turnsOf).
 */
export async function list(player, { title, body, facts, entries, icons, rows, cards, wheel, sheet, page, middle, chart, picture, turns: own }) {
  if (!player.isValid) return undefined;                                              // er ging, während noch gesucht oder gerechnet wurde
  if (facts && (page === "plan" && picture || page === "blueprint" && chart) && look.of(player)) entries = [...entries, { text: facts }];
  else if (facts) body = body === undefined ? facts : join(body, "\n\n", facts);
  // (die Blaupause ist breiter als Mojangs Fenster: Dort bleibt es bei den Zahlen)
  if (chart && page === "blueprint" && !look.of(player)) chart = undefined;
  if (chart && !look.of(player)) body = body === undefined ? chart : join(chart, "\n\n", body);
  if (icons && look.of(player) && !onTouch(player)) return showcase(player, { title, body, entries: withHome(player, title, entries.filter(Boolean)) });
  const every = withHome(player, title, entries.filter(Boolean)), pages = Array.isArray(prepared.get(player.id)) ? [every] : pagesOf(every);
  if (pages.length === 1) return choose(player, { title, body, entries: every, rows, cards, wheel, sheet, page, middle, chart, picture, turns: own });
  const ways = every.filter(isBack);
  return leaf(player, title, pages.length, (now, turns) => choice(player, look.of(player) ? { title, body, entries: [...pages[now], ...ways], turns, chart, page: chart && page } : {
    title, body: now ? t("kaw.menu.page", now + 1, pages.length) : body,
    entries: [
      turns.before && { text: t("kaw.menu.previous"), run: turns.before },
      ...pages[now],
      turns.after && { text: t("kaw.menu.next"), info: t("kaw.menu.page", now + 2, pages.length), run: turns.after },
      pages.length > MANY && { text: t("kaw.menu.choose_page"), run: turns.jump },
      ...ways,
    ].filter(Boolean),
  }));
}

/** Blättert, bis er etwas anderes wählt, und tut das. `show(Seite, turns)` zeigt eine Seite und gibt zurück, was er wählte. */
async function leaf(player, title, count, show) {
  const name = JSON.stringify(title), place = places.get(player.id) ?? { deep: 0, at: new Map() };
  places.set(player.id, place);
  place.deep++;
  try {
    for (;;) {
      let to;
      const now = Math.min(place.at.get(name) ?? 0, count - 1), turns = turnsOf(player, now, count, page => () => void (to = page));
      let chosen = show(now, turns);
      if (chosen instanceof Promise) chosen = await chosen;
      if (!turns || !chosen || ![turns.before, turns.after, turns.jump].includes(chosen.run)) {
        show = undefined;                                                              // (siehe follow)
        return await follow(player, chosen);
      }
      await follow(player, chosen);
      if (to === undefined) return undefined;
      place.at.set(name, to);
    }
  } finally {
    if (--place.deep <= 0) places.delete(player.id);
  }
}

/** Welche Seite ein Fenster bekommt: Ein Text mit höchstens zwei Antworten (neben „Zurück“) ist ein Brief, die Knöpfe stehen dann unten. Viel Text mit wenigen
 *  Knöpfen bekommt die ganze Breite; sonst stehen die Knöpfe links und der Text daneben, damit man beides sieht. */
function pageFor(body, entries, rows) {
  const told = body === undefined || body === "" ? "" : JSON.stringify(raw(body)), words = told.split('"translate"').length - 1;
  if (!entries.length || !rows && told && entries.length <= FEET && entries.every(({ run, info }) => run && info === undefined)) return PAGES.note;
  return PAGES[words > 8 && entries.filter(({ run }) => run).length < 4 ? "read" : "list"];
}

/** Die Leiste unten in unseren Fenstern: Zurück oder Schließen und, wenn es mehrere Seiten sind, das Blättern. Jeder Platz: [Text, Bild, was er tut]. */
function barOf(way, turns) {
  const cells = [[led(`${BAR.back}§r`, way.text), signOf(way), way]];
  if (!turns) return cells;
  const { before, after, jump, at } = turns, turn = (sign, key, run) => (run ? [`${sign}§r `, undefined, { text: t(key), run }] : ["§0§r"]);
  return [...cells, turn(BAR.before, "kaw.menu.previous", before), turn(BAR.after, "kaw.menu.next", after), [`${BAR.where}§r§7${at.join(" / ")}`, undefined, { text: t("kaw.menu.choose_page"), run: jump }]];
}

/** Das Formular dazu: { form, shown: was darin steht (für Proben), buttons: Nummer -> Eintrag, drawing: welche Seite }. `way`: was „Zurück“ tut, wenn es nicht
 *  unter den Einträgen steht; `turns`: das Blättern. */
function frame(player, { title, body, entries, turns, way, rows, cards, wheel, sheet, page, middle, chart, picture }) {
  const fitting = part => suited(player, part);
  [body, chart, middle] = [body, chart, middle].map(fitting);
  // auf Pergament und auf Mojangs hellen Knöpfen dunkle Schrift, sonst helle
  const own = look.of(player), paper = own && onPaper(title), ground = own && !paper ? "dark" : "light", plain = paper ? "light" : "dark";
  way ??= entries.find(isBack) ?? (own && (entries.find(isEnd) ?? shut));
  const plan = own && page === "plan" && !!picture, blue = page === "blueprint" && !!chart;
  const rest = entries.filter(entry => entry !== way), wanted = [page && !plan && !blue && PAGES[page], wheel && PAGES.wheel, wheel && PAGES.wheel_wide, sheet && PAGES.sheet, cards && PAGES.cards].filter(Boolean);
  // Karten, Rad, Blatt und Brief haben feste Plätze; passt es nicht darauf, wird es doch eine Liste
  const fit = own && (blue ? PAGES.blueprint : chart ? PAGES.chart : plan ? PAGES.plan : wanted.find(mark => rest.length && rest.length <= PLACES[mark] && (wheel || page || rest.every(({ run }) => run))) ?? pageFor(body, rest, rows));
  const drawing = picture && fit === PAGES.note ? PAGES.picture : fit, places = PLACES[drawing] ?? 0, round = !!drawing && (wheel || sheet || page) && wanted.includes(drawing);
  const shown = { grid: drawing, title: own ? led(veil(player, (paper && PAPER[drawing]) || drawing), title) : { rawtext: [{ text: "§r" }, ...ink(title, "light").rawtext] }, body: body === undefined ? undefined : led("§r", body, plain), entries: [] };
  const form = new ActionFormData().title(shown.title), buttons = [];
  if (shown.body) form.body(shown.body);
  const add = (label, icon, entry) => {
    form.button(label, icon);
    buttons.push(entry);
    shown.entries.push({ text: label, icon, tap: true });
  };
  const lower = own ? barOf(way, turns) : [];
  while (own && (chart || plan) && lower.length < 4) lower.push(["§0§r"]);
  if (own && chart) lower.push([{ rawtext: [{ text: "§0§m§r" }, ...ink(chart).rawtext] }]);
  if (plan) lower.push(["§0§m§r", picture]);
  lower.forEach(cell => add(...cell));
  for (const [at, entry] of (own || !way ? rest : [...rest, way]).entries()) {
    const { divider, run, focus } = entry, [text, info, header] = [entry.text, entry.info, entry.header].map(fitting);
    if (run || round) {
      const start = focus && own && (wheel || page || onGamepad(player)), fixed = places && `${run ? "§a" : "§c"}${start ? "§1" : entry.closed ? "§2" : "§0"}§r`;     // hier steht mit dem Controller die Auswahl
      const words = entry.bare && places ? { rawtext: [{ text: " " }] } : ink(info === undefined ? text : join(text, "\n", info), places && (drawing !== PAGES.compass || at >= STONES) ? "dark" : ground);
      const icon = (drawing === PAGES.cards && entry.card) || (isBack(entry) ? signOf(entry) : entry.icon ?? (own && !places ? DOT : undefined));
      add(start || places ? { rawtext: [{ text: fixed || "§a§1§r" }, ...words.rawtext] } : words, icon, run && entry);
    } else if (header !== undefined) {
      form.header(ink(header, plain));
      shown.entries.push({ header: ink(header, plain) });
    } else if (divider) {
      form.divider();
      shown.entries.push({ divider });
    } else {
      form.label(ink(text, plain));
      shown.entries.push({ text: ink(text, plain) });
    }
  }
  for (let i = rest.length; i < places; i++) add("");                                 // leere Plätze bleiben unsichtbar
  if (round) [middle ?? ""].flat().forEach(word => add(word === "" ? "" : led("§c§0§r", word)));
  if (drawing === PAGES.picture) add("", picture);
  return { form, shown, buttons, drawing };
}

/**
 * Tut, was er wählte. Das nächste Fenster läuft darin weiter: Wer eine halbe Stunde blättert, ohne einmal zu schließen, steht am Ende in Hunderten Fenstern ineinander.
 * Darum darf hier niemand mehr festhalten, was im Fenster stand – das Formular, seine Texte und alle anderen Einträge (gemessen: 140 KB je Fenster, und bei 250 MB
 * schließt der Server die Welt). Wer ein Fenster zeigt, tut das in einer eigenen Funktion, die nur das Gewählte zurückgibt, und vergisst vorher seinen Inhalt.
 */
async function follow(player, chosen) {
  try {
    return await chosen?.run(player);
  } catch (error) {
    report("Fenster", error);
    return undefined;
  }
}
async function choose(player, content) {
  let chosen = choice(player, content);
  if (chosen instanceof Promise) chosen = await chosen;
  content = undefined;
  return follow(player, chosen);
}

/** Zeigt ein Fenster und verspricht den gewählten Eintrag (nichts: geschlossen). Eine Probe antwortet sofort, dann steht er gleich da. */
const choice = (player, content) => (prepared.has(player.id) ? choiceNow : choiceOf)(player, content);
async function choiceOf(player, content) {
  const name = nameOf(content);
  if (coming(player, name)) return undefined;
  if (look.of(player)) await sized(player, name);
  const { form, shown, buttons } = frame(player, content);
  seen?.(player, shown);
  const selection = await pick(form, player, name, { takes: i => !!buttons[i]?.run });
  return selection === undefined ? undefined : buttons[selection];
}
/** Vor dem allerersten Fenster die Frage nach der Größe (hero/look.js): Auch so lange ist das eigentliche schon unterwegs. */
async function sized(player, name) {
  const closed = opened(player, name);
  try {
    await look.first?.(player);
  } finally {
    closed();
  }
}
function choiceNow(player, content) {
  if (coming(player, nameOf(content))) return undefined;
  const { title, body, entries } = content, { shown, buttons, drawing } = frame(player, content);
  seen?.(player, shown);
  const given = [...new Set([...entries, ...buttons])].filter(entry => entry?.run && entry !== shut);
  return answered(player, nameOf(content), answer(player, { title, body, buttons: given.map(entry => ({ ...entry, icon: isBack(entry) ? signOf(entry) : entry.icon })), page: drawing, picture: content.picture, notes: entries.filter(entry => !entry?.run && entry?.text !== undefined).map(({ text }) => text) }), wanted => {
    const chosen = typeof wanted === "number" ? given[wanted] : given.find(({ text, info }) => JSON.stringify([raw(text), info]).includes(wanted));
    if (!chosen) report("Fenster", `kein Knopf „${wanted}“, nur ${given.map(({ text }) => JSON.stringify(raw(text))).join(" ")}`);
    return chosen;
  });
}
/** Die Antwort einer Probe – sie darf sich auch Zeit lassen wie ein Spieler (ein Versprechen): So lange steht das Fenster offen. */
function answered(player, name, wanted, find) {
  if (!(wanted instanceof Promise)) return wanted === undefined ? undefined : find(wanted);
  const closed = opened(player, name);
  return wanted.finally(closed).then(late => answered(player, name, late, find));
}

/** Lauter Bilder: ICONS Fächer auf einer Seite, darunter dieselbe Leiste. Was kein Bild hat, wird der Knopf unten rechts (höchstens einer) – sonst bleibt es bei
 *  der Liste. Überschriften und bloßer Text stehen dann rechts unter dem Text des Fensters. */
async function showcase(player, { title, body, entries }) {
  const way = entries.find(isBack) ?? entries.find(isEnd) ?? shut, things = entries.filter(entry => entry.run && entry.icon && entry !== way);
  const rest = entries.filter(entry => entry.run && !entry.icon && entry !== way);
  if (rest.length > 1) return choose(player, { title, body, entries });
  const count = Math.max(1, Math.ceil(things.length / ICONS)), words = entries.flatMap(({ run, header, text }) => (run ? [] : [header ?? text])).filter(Boolean);
  return leaf(player, title, count, (now, turns) => {
    const cells = barOf(way, turns).map(([ready, icon, entry]) => ({ ready, icon, text: entry?.text, run: entry?.run }));
    cells[FIRST_ICON - 1] = rest.length ? { text: rest[0].text, run: rest[0].run } : undefined;
    things.slice(now * ICONS, (now + 1) * ICONS).forEach(({ text, info, about, icon, run }, i) => void (cells[FIRST_ICON + i] = { text: about?.() ?? (info === undefined ? text : join(text, "\n", info)), icon, run }));
    cells.length = FIRST_ICON + ICONS;
    const told = [body, ...words].filter(part => part !== undefined && part !== "").flatMap(part => [part, "\n\n"]);
    return tap(player, { page: PAGES.icons, title, body: join(...told, "§7", t("kaw.menu.icons.hint")), cells, focus: FIRST_ICON });
  });
}

/**
 * Ein gezeichnetes Fenster mit festen Plätzen (nur, wenn `drawn(player)` etwas sagt): `cells[i]` ist { text, icon, run }, nur Auskunft (ohne `run`: Unter der
 * Maus zeigt sich der Text, ein Klick tut nichts) oder leer. `page`: welche Seite, `focus`: Auf diesem Platz steht mit dem Controller die Auswahl, wenn es
 * aufgeht (der zuletzt gewählte), `quick`: Diesen Platz (oder eine Menge davon) darf man auch gleich noch einmal drücken (true: jeden – ein Zahlenfeld tippt man schnell).
 * `way`: { text, run } für „Zurück“ in der Leiste unten (Platz 0).
 */
export async function grid(player, content) {
  if (!player.isValid) return undefined;
  if (content.way) {
    const [[ready, icon, { text, run }]] = barOf(content.way);
    content.cells[0] = { ready, icon, text, run };
  }
  let cell = tap(player, content);
  if (cell instanceof Promise) cell = await cell;
  content = undefined;                                                                 // (siehe follow)
  return follow(player, cell);
}

/** Zeigt das Raster und verspricht das gewählte Fach; eine Probe antwortet sofort. */
const tap = (player, content) => (prepared.has(player.id) ? tapNow : tapOf)(player, content);
async function tapOf(player, content) {
  const name = nameOf(content);
  if (coming(player, name)) return undefined;
  if (content.page !== PAGES.size) await sized(player, name);
  const { form, list } = board(player, content), selection = await pick(form, player, name, { quick: content.quick, takes: i => !!list[i]?.run });
  return selection === undefined ? undefined : list[selection];
}
function tapNow(player, content) {
  if (coming(player, nameOf(content))) return undefined;
  const { list } = board(player, content), { title, body, page } = content;
  return answered(player, nameOf(content), answer(player, { title, body, buttons: list, page }), wanted => {
    const cell = typeof wanted === "number" ? list[wanted] : list.find(({ place, run }) => run && place === wanted) ?? list.find(({ text: own, run }) => run && JSON.stringify(raw(own ?? "")).includes(wanted));
    if (cell?.run) return cell;
    report("Fenster", `kein Knopf „${wanted}“ im gezeichneten Fenster`);
    return undefined;
  });
}
/** Das Formular des Rasters und seine Fächer. */
function board(player, { page, title, body, cells, focus }) {
  const paper = PAPER[page] && onPaper(title), ground = paper ? "light" : "dark";
  if (!onGamepad(player)) focus = undefined;                                          // eine Maus steht schon irgendwo: Zwei leuchtende Plätze wären einer zu viel
  const list = Array.from(cells, cell => cell ?? {}), head = led(veil(player, paper ? PAPER[page] : page), title), text = led("§r", suited(player, body ?? ""), ground);
  const form = new ActionFormData().title(head).body(text);
  // `ready`: Der Text ist schon fertig (die Leiste unter dem Raster hat eigene Zeichen)
  const texts = list.map(({ text: own, run, ready }, i) => ready ?? (own === undefined || own === "" ? "" : led(`${run ? "§a" : "§c"}${i === focus ? "§1" : "§0"}§r`, suited(player, own), i < FIRST_ICON ? "dark" : ground)));
  list.forEach(({ icon }, i) => form.button(texts[i], icon));
  seen?.(player, { grid: page, title: head, body: text, entries: list.map(({ icon, run }, i) => ({ text: texts[i], icon, tap: !!run })) });
  return { form, list };
}

/**
 * Ein Formular. `fields`: { type: "text"|"toggle"|"slider"|"choice", label, … }. Gibt die Werte in derselben Reihenfolge zurück oder
 * `undefined`, wenn der Spieler es schließt.
 */
export async function form(player, { title, fields, submit }) {
  if (!player.isValid) return undefined;
  fields = fields.map(field => ({ ...field, label: suited(player, field.label), hint: suited(player, field.hint) }));
  seen?.(player, { title: ink(title, "light"), fields: fields.map(({ type, label, options, hint }) => ({ type, label: ink(label), options, hint })), submit });
  // Unser Kennzeichen vorn: Dann liegt es auf dunklem Grund mit goldenem Rand statt auf Mojangs grauem (rp/ui/kaw_gitter.json, formgrund)
  const modal = new ModalFormData().title(look.of(player) ? led(`${VEIL}§r§6`, title) : ink(title, "light"));
  for (const f of fields) {
    if (f.type === "text") modal.textField(ink(f.label), raw(f.hint ?? ""), { defaultValue: f.value ?? "" });
    else if (f.type === "toggle") modal.toggle(ink(f.label), { defaultValue: !!f.value });
    else if (f.type === "slider") modal.slider(ink(f.label), f.min, f.max, { valueStep: f.step ?? 1, defaultValue: f.value ?? f.min });
    else if (f.type === "choice") modal.dropdown(ink(f.label), f.options.map(raw), { defaultValueIndex: f.value ?? 0 });
  }
  if (submit !== undefined) modal.submitButton(ink(submit, "light"));
  if (prepared.has(player.id)) return answer(player, { title, fields });
  const name = nameOf({ title });
  return coming(player, name) ? undefined : (await show(modal, player, name))?.formValues;
}

/** Ja oder nein. */
export async function confirm(player, { title, body, yes, no, picture }) {
  if (!player.isValid) return false;
  if (look.of(player)) {
    const content = { title, body, picture, entries: [{ text: yes, run: () => true }], way: { text: no, run: () => false } };
    if (!prepared.has(player.id)) return !!(await choose(player, content));
    const { shown, drawing } = frame(player, content);
    seen?.(player, shown);
    return !!answer(player, { title, body, yes, page: drawing });
  }
  body = suited(player, body);
  seen?.(player, { title: ink(title, "light"), body: ink(body), yes, no });
  if (prepared.has(player.id)) return !!answer(player, { title, body, yes });
  const message = new MessageFormData().title(ink(title, "light")).body(ink(body)).button1(ink(no, "light")).button2(ink(yes, "light")), name = nameOf({ title, body, way: no });
  return !coming(player, name) && (await show(message, player, name))?.selection === 1;
}
