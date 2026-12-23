// Fenster. Alle warten, bis der Spieler frei ist (sonst ginge das Fenster verloren, wenn gerade der Chat offen ist).
import { system } from "@minecraft/server";
import { ActionFormData, FormCancelationReason, MessageFormData, ModalFormData } from "@minecraft/server-ui";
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

async function show(form, player) {
  open.add(player.id);
  try {
    return await waitFor(form, player);
  } finally {
    open.delete(player.id);
  }
}

async function waitFor(form, player) {
  for (let i = 0; i < 60; i++) {
    if (!player.isValid) return undefined;
    let response;
    try {
      response = await form.show(player);
    } catch (error) {
      if (!player.isValid || /quit/i.test(String(error))) return undefined;      // er ging, während es offen war
      throw error;
    }
    if (response.canceled && response.cancelationReason === FormCancelationReason.UserBusy) {
      await system.waitTicks(5);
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
const isBack = entry => !!entry.run && /(^|\.)back$/.test(entry.text?.translate ?? "");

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

/**
 * Eine Liste zum Antippen. `entries`: { text, icon, run, info } – `icon` ist ein Bildpfad, `run` läuft beim Antippen; ein Eintrag ohne `run`
 * ist nur Text, { header } eine Überschrift, { divider: true } eine Trennlinie. Gibt zurück, was `run` zurückgibt.
 */
export async function list(player, { title, body, entries }) {
  const every = entries.filter(Boolean), pages = Array.isArray(prepared.get(player.id)) ? [every] : pagesOf(every);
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

async function choose(player, { title, body, entries }) {
  seen?.(player, { title: join(title), body: body === undefined ? undefined : join(body), entries: entries.map(({ text, info, icon, header, divider, run }) => ({ text, info, icon, header, divider, tap: !!run })) });
  const form = new ActionFormData().title(join(title));
  if (body !== undefined) form.body(join(body));
  const buttons = [];
  for (const entry of entries) {
    if (!entry.run) {
      if (entry.header !== undefined) form.header(join(entry.header));
      else if (entry.divider) form.divider();
      else form.label(join(entry.text));
      continue;
    }
    form.button(entry.info === undefined ? raw(entry.text) : join(entry.text, "\n", entry.info), entry.icon);
    buttons.push(entry);
  }
  let selection;
  if (prepared.has(player.id)) {
    const wanted = answer(player, { title, body, buttons });
    if (wanted === undefined) return undefined;
    selection = typeof wanted === "number" ? wanted : buttons.findIndex(b => JSON.stringify([raw(b.text), b.info]).includes(wanted));
    if (!buttons[selection]) return report("Fenster", `kein Knopf „${wanted}“, nur ${buttons.map(b => JSON.stringify(raw(b.text))).join(" ")}`);
  } else {
    selection = (await show(form, player))?.selection;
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
 * Ein Formular. `fields`: { type: "text"|"toggle"|"slider"|"choice", label, … }. Gibt die Werte in derselben Reihenfolge zurück oder
 * `undefined`, wenn der Spieler es schließt.
 */
export async function form(player, { title, fields, submit }) {
  seen?.(player, { title: join(title), fields: fields.map(({ type, label, options, hint }) => ({ type, label, options, hint })), submit });
  const modal = new ModalFormData().title(join(title));
  for (const f of fields) {
    if (f.type === "text") modal.textField(join(f.label), raw(f.hint ?? ""), { defaultValue: f.value ?? "" });
    else if (f.type === "toggle") modal.toggle(join(f.label), { defaultValue: !!f.value });
    else if (f.type === "slider") modal.slider(join(f.label), f.min, f.max, { valueStep: f.step ?? 1, defaultValue: f.value ?? f.min });
    else if (f.type === "choice") modal.dropdown(join(f.label), f.options.map(raw), { defaultValueIndex: f.value ?? 0 });
  }
  if (submit !== undefined) modal.submitButton(join(submit));
  if (prepared.has(player.id)) return answer(player, { title, fields });
  return (await show(modal, player))?.formValues;
}

/** Ja oder nein. */
export async function confirm(player, { title, body, yes, no }) {
  seen?.(player, { title: join(title), body: join(body), yes, no });
  if (prepared.has(player.id)) return !!answer(player, { title, body, yes });
  const message = new MessageFormData().title(join(title)).body(join(body)).button1(raw(no)).button2(raw(yes));
  return (await show(message, player))?.selection === 1;
}
