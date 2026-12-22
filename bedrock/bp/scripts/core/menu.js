// Fenster. Alle warten, bis der Spieler frei ist (sonst ginge das Fenster verloren, wenn gerade der Chat offen ist).
import { system } from "@minecraft/server";
import { ActionFormData, FormCancelationReason, MessageFormData, ModalFormData } from "@minecraft/server-ui";
import { report } from "./time.js";
import { join, raw } from "./text.js";

async function show(form, player) {
  for (let i = 0; i < 60; i++) {
    if (!player.isValid) return undefined;
    const response = await form.show(player);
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
 * ist nur Text. Gibt zurück, was `run` zurückgibt.
 */
export async function list(player, { title, body, entries }) {
  const form = new ActionFormData().title(join(title));
  if (body !== undefined) form.body(join(body));
  const buttons = [];
  for (const entry of entries) {
    if (!entry) continue;
    if (!entry.run) {
      form.label(join(entry.text));
      continue;
    }
    form.button(entry.info === undefined ? raw(entry.text) : join(entry.text, "\n", entry.info), entry.icon);
    buttons.push(entry);
  }
  const response = await show(form, player);
  if (!response) return undefined;
  try {
    return await buttons[response.selection].run(player);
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
  return (await show(modal, player))?.formValues;
}

/** Ja oder nein. */
export async function confirm(player, { title, body, yes, no }) {
  const message = new MessageFormData().title(join(title)).body(join(body)).button1(raw(no)).button2(raw(yes));
  return (await show(message, player))?.selection === 1;
}
