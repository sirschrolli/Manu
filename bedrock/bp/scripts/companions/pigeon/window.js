// Das Fenster der Brieftaube: Wer soll es bekommen? Mitspieler mit Entfernung und Flugzeit, dazu das eigene Bett und die eigene Stadt. Auf leeres Papier
// kann man gleich ein paar Zeilen schreiben – am Handy ist ein Buch dafür zu umständlich.
import { pictured } from "../../core/board.js";
import { ask } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { form, list } from "../../core/menu.js";
import { actionbar, join, t } from "../../core/text.js";
import { dist, flat } from "../../core/vec.js";
import { cry } from "../birds.js";
import { owns } from "../bond.js";
import { creatureOf } from "../creatures.js";
import { travels } from "./ledger.js";
import { dispatch, travel } from "./post.js";
import { showPigeon } from "./view.js";

const OVER = "minecraft:overworld", K = "message.kingdomsatwar.carrier_pigeon.", G = "gui.kingdomsatwar.pigeon.";
const LETTERS = new Set(["paper", "writable_book", "written_book", "filled_map", "map"].map(id => `minecraft:${id}`));
/** Post: Papier, ein Buch, eine Karte. */
export const isMail = id => LETTERS.has(id);
export const isBundle = id => /^minecraft:([a-z_]+_)?bundle$/.test(id ?? "");
/** Zu schwer für eine Taube – oder (Bündel) nichts für Scripts. */
const HEAVY = /bundle$|shulker_box$|backpack$|anvil$/, MOST = 16;
const handOf = player => player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand");

function duration(distance) {
  const seconds = travel(distance) / 20 + 3;
  return seconds < 60 ? t(`${G}seconds`, Math.max(5, Math.round(seconds / 5) * 5)) : t(`${G}minutes`, Math.max(1, Math.round(seconds / 60)));
}
const info = far => (far === undefined ? join("§8", t(`${G}elsewhere`), " · ", t(`${G}waits`)) : join("§8", t(`${G}blocks`, Math.round(far)), " · ", t(`${G}about`, duration(far))));

/** Wem und wohin sie etwas bringen kann. */
export function recipients(player) {
  const people = everyone().filter(p => p.id !== player.id && p.getGameMode() !== "Spectator").sort((a, b) => a.name.localeCompare(b.name))
    .map(p => ({ id: p.id, name: p.name, far: p.dimension.id === OVER ? dist(p.location, player.location) : undefined }));
  const places = [], bed = player.getSpawnPoint(), town = ask("town", { player });
  if (bed && bed.dimension.id === OVER) places.push({ id: "@bed", label: t("kaw.begleiter.post.bed"), place: { x: bed.x, y: bed.y, z: bed.z } });
  if (town?.center && (town.dimension ?? OVER) === OVER) places.push({ id: "@town", label: t("kaw.begleiter.post.town", town.name), town: town.name, place: town.center });
  return [...people, ...places.map(p => ({ ...p, name: p.town ?? t("kaw.begleiter.post.bed_name"), far: flat(p.place, player.location) }))];
}

/** Mit Post angetippt: das Fenster – oder warum es nicht geht. */
export async function offer(player, pigeon) {
  if (pigeon.dimension.id !== OVER) return actionbar(player, "§7", t(`${K}lost_way`));
  const choices = recipients(player), stack = handOf(player)?.getItem();
  if (!choices.length) {
    cry(creatureOf(pigeon));
    return actionbar(player, "§7", t(`${K}nobody`));
  }
  if (pictured(player)) return showPigeon(player, stack, choices, duration, to => write(player, pigeon, to));
  return list(player, {
    title: t(`${G}title`), body: join(stack?.nameTag || { translate: stack?.localizationKey ?? "item.paper.name" }, "\n", t(`${G}question`), "\n§7", t(`${G}hint`)),
    entries: choices.map(to => ({ text: to.label ?? to.name, info: info(to.far), run: () => write(player, pigeon, to) })),
  });
}
/** Was er beilegen könnte: höchstens sechzehn Stück einer Sache. */
function gifts(player) {
  const bag = player.getComponent("minecraft:inventory").container, found = [];
  for (let slot = 0; slot < bag.size; slot++) {
    const stack = bag.getItem(slot);
    if (stack && slot !== player.selectedSlotIndex && !HEAVY.test(stack.typeId) && stack.lockMode === "none") found.push({ slot, id: stack.typeId, amount: Math.min(MOST, stack.amount), name: stack.nameTag || { translate: stack.localizationKey } });
  }
  return found;
}
/** Ein paar Zeilen aufs leere Papier und eine Beilage (wer nichts angibt, schickt das Blatt so). */
async function write(player, pigeon, to) {
  const stack = handOf(player)?.getItem(), blank = stack?.typeId === "minecraft:paper" && !stack.getRawLore().length, choices = gifts(player), fields = [];
  if (blank) fields.push({ type: "text", label: t("kaw.begleiter.post.write"), hint: t("kaw.begleiter.post.write_hint") });
  if (choices.length) fields.push({ type: "choice", label: t("kaw.begleiter.post.gift"), options: [t("kaw.begleiter.post.no_gift"), ...choices.map(c => join(c.name, ` ×${c.amount}`))] });
  const values = fields.length ? await form(player, { title: t(`${G}title`), fields, submit: t("kaw.begleiter.post.send") }) : [];
  if (!values) return undefined;
  return send(player, pigeon, to, { note: blank ? `${values[0] ?? ""}`.trim().slice(0, 300) : "", gift: choices[(values[blank ? 1 : 0] ?? 0) - 1] });
}
/** Prüft alles noch einmal (das Fenster kann veraltet sein) und schickt sie los. */
export function send(player, pigeon, to, { note = "", gift } = {}) {
  const stack = handOf(player)?.getItem(), bag = player.getComponent("minecraft:inventory").container;
  if (!pigeon.isValid || !owns(player, pigeon) || travels(pigeon) || pigeon.dimension.id !== OVER || dist(player.location, pigeon.location) > 12 || !isMail(stack?.typeId)) return undefined;
  if (!to.place && !everyone().some(p => p.id === to.id)) return actionbar(player, "§7", t(`${K}gone`));
  const parcel = gift && gift.slot !== player.selectedSlotIndex && bag.getItem(gift.slot)?.typeId === gift.id ? gift : undefined;
  const lines = note && [t("kaw.begleiter.post.letter", player.name), ...note.match(/.{1,40}(\s|$)|\S{1,40}/g).map(line => ({ rawtext: [{ text: `§f${line.trim()}` }] }))];
  const flight = dispatch(player, pigeon, to, lines ? item => item.setLore(lines) : undefined, parcel);
  if (note) flight.note = note;
  return flight;
}
