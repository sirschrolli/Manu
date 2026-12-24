// Fenster. Alle warten, bis der Spieler frei ist (sonst ginge das Fenster verloren, wenn gerade der Chat offen ist).
import { system } from "@minecraft/server";
import { ActionFormData, FormCancelationReason, MessageFormData, ModalFormData } from "@minecraft/server-ui";
import { PAGES, SIZE, VEIL } from "../data/windows.js";
import { onGamepad } from "./device.js";
import { ink } from "./ink.js";
import { refresh } from "./screen.js";
import { report } from "./time.js";
import { join, raw, t } from "./text.js";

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

// Auf dem Prüfserver schreibt `seen` mit, was in jedem Fenster steht (tests/lib/augen.js); im fertigen Paket ist es leer.
let seen;
export const watchWindows = fn => void (seen = fn);

/** Wer gerade eines unserer Fenster offen hat oder in ein Minispiel vertieft ist (der Erzähler wartet solange). */
const open = new Set(), engaged = new Set();
export const windowOpen = player => open.has(player.id) || engaged.has(player.id);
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
const led = (signs, text) => ({ rawtext: [{ text: signs }, ...ink(text).rawtext] });
const veil = (player, page) => `${VEIL}${SIZE[page === PAGES.size ? "normal" : look.of(player) ?? "normal"]}${page}§r`;

/** So kurz nach dem Aufgehen (Ticks) gilt ein Klick noch als zweiter eines Doppelklicks: Er galt dem Fenster davor. Wie weit der Server weg ist, spielt keine
 *  Rolle – beide Klicks sind gleich lange unterwegs. */
const HASTY = 5;
/** Zeigt ein Formular, bis er wirklich etwas gewählt hat, und gibt die Nummer zurück. `quick`: ein Knopf, der auch gleich noch einmal gedrückt werden darf. */
async function pick(form, player, { quick, takes = () => true } = {}) {
  const inOurs = !!look.of(player);
  for (;;) {
    let since;
    const selection = (await show({ show: to => ((since = system.currentTick), form.show(to)) }, player))?.selection;
    if (selection === undefined) {
      if (inOurs && player.isValid) look.closed?.(player);
      return undefined;
    }
    if (inOurs) look.used?.(player);
    if (takes(selection) && (selection === quick || system.currentTick - since >= HASTY)) return selection;
  }
}

async function show(form, player) {
  open.add(player.id);
  try {
    return await waitFor(form, player);
  } finally {
    open.delete(player.id);
    if (player.isValid) refresh(player, 60);           // hinter einem Fenster zeichnet das Gerät seine Anzeigen nicht und vergisst sie womöglich
  }
}

async function waitFor(form, player) {
  for (let i = 0; i < 80; i++) {
    if (!player.isValid) return undefined;
    let response;
    try {
      response = await form.show(player);
    } catch (error) {
      if (!player.isValid || /quit/i.test(String(error))) return undefined;      // er ging, während es offen war
      throw error;
    }
    if (response.canceled && response.cancelationReason === FormCancelationReason.UserBusy) {
      await system.waitTicks(i < 20 ? 1 : 5);                                        // gleich nach einem Klick ist er oft nur einen Augenblick beschäftigt
      continue;
    }
    return response.canceled ? undefined : response;
  }
  return undefined;
}

// Ein Handy zeigt etwa acht Knöpfe auf einmal, und durch fünfhundert Fische rollt niemand: Was mehr als MOST Knöpfe hat, liegt auf Seiten zu je PAGE.
// Unten steht „Weiter“, auf den hinteren Seiten oben „Seite zurück“, bei sehr vielen auch „Seite wählen“. „Zurück“ bleibt auf jeder Seite, die Überschrift
// über den Knöpfen wiederholt sich, und wer von einem Eintrag zurückkommt, landet wieder auf derselben Seite.
const MOST = 24, PAGE = 16, MANY = 5;
const isBack = entry => !!entry.run && (/(^|\.)back$/.test(entry.text?.translate ?? "") || !!entry.text?.rawtext?.some(part => /^(gui|kaw\.hero)\.back$/.test(part.translate ?? "")));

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

/**
 * Eine Liste zum Antippen. `entries`: { text, icon, run, info, focus } – `icon` ist ein Bildpfad, `run` läuft beim Antippen, `focus`: Hier beginnt man mit dem
 * Controller; ein Eintrag ohne `run` ist nur Text, { header } eine Überschrift, { divider: true } eine Trennlinie. Gibt zurück, was `run` zurückgibt.
 */
export async function list(player, { title, body, entries }) {
  const every = withHome(player, title, entries.filter(Boolean)), pages = Array.isArray(prepared.get(player.id)) ? [every] : pagesOf(every);
  if (pages.length === 1) return choose(player, { title, body, entries: every });
  const name = JSON.stringify(title), place = places.get(player.id) ?? { deep: 0, at: new Map() };
  places.set(player.id, place);
  place.deep++;
  try {
    let go = true, result;
    while (go) {
      go = false;
      const now = Math.min(place.at.get(name) ?? 0, pages.length - 1);
      const turn = to => () => {
        place.at.set(name, to);
        go = true;
      };
      result = await choose(player, {
        title, body: now ? t("kaw.menu.page", now + 1, pages.length) : body,
        entries: [
          now > 0 && { text: t("kaw.menu.previous"), run: turn(now - 1) },
          ...pages[now],
          now < pages.length - 1 && { text: t("kaw.menu.next"), info: t("kaw.menu.page", now + 2, pages.length), run: turn(now + 1) },
          pages.length > MANY && { text: t("kaw.menu.choose_page"), run: async () => {
            const wanted = await form(player, { title: t("kaw.menu.choose_page"), fields: [{ type: "slider", label: t("kaw.menu.page.slider"), min: 1, max: pages.length, value: now + 1 }] });
            turn(wanted ? Math.round(wanted[0]) - 1 : now)();
          } },
          ...every.filter(isBack),
        ].filter(Boolean),
      });
    }
    return result;
  } finally {
    if (--place.deep <= 0) places.delete(player.id);
  }
}

/** Viel zu lesen und wenig zu wählen: Dann liegt der Text groß über den Knöpfen statt daneben. */
const wordy = body => JSON.stringify(raw(body ?? "")).split('"translate"').length > 9;

async function choose(player, { title, body, entries, page }) {
  if (look.of(player) && !prepared.has(player.id)) await look.first?.(player);
  // auf unseren dunklen Knöpfen helle Schrift, auf Mojangs hellen dunkle
  const own = look.of(player), ground = own ? "dark" : "light", drawing = own && (page ?? PAGES[wordy(body) ? "read" : "list"]);
  const shown = { grid: drawing, title: own ? led(veil(player, drawing), title) : { rawtext: [{ text: "§r" }, ...ink(title, "light").rawtext] }, body: body === undefined ? undefined : led("§r", body), entries: [] };
  const form = new ActionFormData().title(shown.title);
  if (shown.body) form.body(shown.body);
  const buttons = [];
  for (const { text, info, icon: picture, header, divider, run, focus } of entries) {
    if (run) {
      const icon = picture ?? (own && isBack({ text, run }) ? "textures/kaw/gui/fenster/zurueck" : undefined);
      const words = ink(info === undefined ? text : join(text, "\n", info), ground);
      const label = focus && own && onGamepad(player) ? join("§a§1§r", words) : words;   // hier steht mit dem Controller die Auswahl
      form.button(label, icon);
      buttons.push({ text, info, icon, run });
      shown.entries.push({ text: label, icon, tap: true });
    } else if (header !== undefined) {
      form.header(ink(header));
      shown.entries.push({ header: ink(header) });
    } else if (divider) {
      form.divider();
      shown.entries.push({ divider });
    } else {
      form.label(ink(text));
      shown.entries.push({ text: ink(text) });
    }
  }
  seen?.(player, shown);
  let selection;
  if (prepared.has(player.id)) {
    const wanted = answer(player, { title, body, buttons, page: drawing });
    if (wanted === undefined) return undefined;
    selection = typeof wanted === "number" ? wanted : buttons.findIndex(b => JSON.stringify([raw(b.text), b.info]).includes(wanted));
    if (!buttons[selection]) return report("Fenster", `kein Knopf „${wanted}“, nur ${buttons.map(b => JSON.stringify(raw(b.text))).join(" ")}`);
  } else {
    selection = await pick(form, player);
    if (selection === undefined) return undefined;
  }
  try {
    return await buttons[selection].run(player);
  } catch (error) {
    report("Fenster", error);
    return undefined;
  }
}

/**
 * Ein gezeichnetes Fenster mit festen Plätzen (nur, wenn `drawn(player)` etwas sagt): `cells[i]` ist { text, icon, run }, nur Auskunft (ohne `run`: Unter der
 * Maus zeigt sich der Text, ein Klick tut nichts) oder leer. `page`: welche Seite, `focus`: Auf diesem Platz steht mit dem Controller die Auswahl, wenn es
 * aufgeht (der zuletzt gewählte), `quick`: Diesen Platz darf man auch gleich noch einmal drücken.
 */
export async function grid(player, { page, title, body, cells, focus, quick }) {
  if (!prepared.has(player.id) && page !== PAGES.size) await look.first?.(player);
  if (!onGamepad(player)) focus = undefined;                                          // eine Maus steht schon irgendwo: Zwei leuchtende Plätze wären einer zu viel
  const list = Array.from(cells, cell => cell ?? {}), head = led(veil(player, page), title), text = led("§r", body ?? "");
  const form = new ActionFormData().title(head).body(text);
  const texts = list.map(({ text: own, run }, i) => (own === undefined || own === "" ? "" : led(`${run ? "§a" : "§c"}${i === focus ? "§1" : "§0"}§r`, own)));
  list.forEach(({ icon }, i) => form.button(texts[i], icon));
  seen?.(player, { grid: page, title: head, body: text, entries: list.map(({ icon, run }, i) => ({ text: texts[i], icon, tap: !!run })) });
  let cell;
  if (prepared.has(player.id)) {
    const wanted = answer(player, { title, body, buttons: list, page });
    if (wanted === undefined) return undefined;
    cell = typeof wanted === "number" ? list[wanted] : list.find(({ text: own, run }) => run && JSON.stringify(raw(own ?? "")).includes(wanted));
    if (!cell?.run) return report("Fenster", `kein Knopf „${wanted}“ im gezeichneten Fenster`);
  } else {
    const selection = await pick(form, player, { quick, takes: i => !!list[i]?.run });
    if (selection === undefined) return undefined;
    cell = list[selection];
  }
  try {
    return await cell.run(player);
  } catch (error) {
    report("Fenster", error);
    return undefined;
  }
}

/**
 * Ein Formular. `fields`: { type: "text"|"toggle"|"slider"|"choice", label, … }. Gibt die Werte in derselben Reihenfolge zurück oder
 * `undefined`, wenn der Spieler es schließt.
 */
export async function form(player, { title, fields, submit }) {
  seen?.(player, { title: ink(title, "light"), fields: fields.map(({ type, label, options, hint }) => ({ type, label: ink(label), options, hint })), submit });
  const modal = new ModalFormData().title(ink(title, "light"));
  for (const f of fields) {
    if (f.type === "text") modal.textField(ink(f.label), raw(f.hint ?? ""), { defaultValue: f.value ?? "" });
    else if (f.type === "toggle") modal.toggle(ink(f.label), { defaultValue: !!f.value });
    else if (f.type === "slider") modal.slider(ink(f.label), f.min, f.max, { valueStep: f.step ?? 1, defaultValue: f.value ?? f.min });
    else if (f.type === "choice") modal.dropdown(ink(f.label), f.options.map(raw), { defaultValueIndex: f.value ?? 0 });
  }
  if (submit !== undefined) modal.submitButton(ink(submit, "light"));
  if (prepared.has(player.id)) return answer(player, { title, fields });
  return (await show(modal, player))?.formValues;
}

/** Ja oder nein. */
export async function confirm(player, { title, body, yes, no }) {
  seen?.(player, { title: ink(title, "light"), body: ink(body), yes, no });
  if (prepared.has(player.id)) return !!answer(player, { title, body, yes });
  if (look.of(player)) return !!(await choose(player, { title, body, page: PAGES.read, entries: [{ text: yes, run: () => true }, { text: no, run: () => false }] }));
  const message = new MessageFormData().title(ink(title, "light")).body(ink(body)).button1(ink(no, "light")).button2(ink(yes, "light"));
  return (await show(message, player))?.selection === 1;
}
