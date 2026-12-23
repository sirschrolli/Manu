// Fenster. Alle warten, bis der Spieler frei ist (sonst ginge das Fenster verloren, wenn gerade der Chat offen ist).
import { system } from "@minecraft/server";
import { ActionFormData, FormCancelationReason, MessageFormData, ModalFormData } from "@minecraft/server-ui";
import { report } from "./time.js";
import { join, raw } from "./text.js";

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

/**
 * Eine Liste zum Antippen. `entries`: { text, icon, run, info } – `icon` ist ein Bildpfad, `run` läuft beim Antippen; ein Eintrag ohne `run`
 * ist nur Text, { header } eine Überschrift, { divider: true } eine Trennlinie. Gibt zurück, was `run` zurückgibt.
 */
export async function list(player, { title, body, entries }) {
  const form = new ActionFormData().title(join(title));
  if (body !== undefined) form.body(join(body));
  const buttons = [];
  for (const entry of entries) {
    if (!entry) continue;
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
  if (prepared.has(player.id)) return !!answer(player, { title, body, yes });
  const message = new MessageFormData().title(join(title)).body(join(body)).button1(raw(no)).button2(raw(yes));
  return (await show(message, player))?.selection === 1;
}
