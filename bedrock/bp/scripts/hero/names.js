// Der Name über dem Kopf: „[47] Dev“, die Zahl golden. Andere Themen hängen Titel an (Weltenretter, Gottestöter):
//   nameTitle(player, "geschichte", t("title.kingdomsatwar.saviour"))      und wieder weg: nameTitle(player, "geschichte")
//   nameTitle(player, "geschichte", "§6Weltenretter", { before: true })    vor dem Namen: „[47] Weltenretter Dev“
// Das Namensschild kennt nur festen Text, darum bekommt es Titel schon übersetzt (deutsch, wie der Auftraggeber spielt, wenn nichts anderes geht).
import { world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { every } from "../core/time.js";
import { levelOf } from "./state.js";

const titles = new Map();

/** Setzt oder nimmt einen Titel hinter dem Namen – mit `before` davor (fertiger Text, auch mit Farbzeichen). */
export function nameTitle(player, source, text, { before = false } = {}) {
  const own = titles.get(player.id) ?? new Map();
  if (text) own.set(source, { text: String(text), before });
  else own.delete(source);
  titles.set(player.id, own);
  publish(player);
}

export function publish(player) {
  if (!player.isValid) return;
  const own = [...(titles.get(player.id)?.values() ?? [])], put = before => own.filter(title => title.before === before);
  const tag = `§6[§e${levelOf(player)}§6]§r ${put(true).map(({ text }) => `${text}§r `).join("")}${player.name}${put(false).map(({ text }) => ` ${text}§r`).join("")}`;
  if (player.nameTag !== tag) player.nameTag = tag;
}

world.afterEvents.playerLeave.subscribe(event => titles.delete(event.playerId));
// Jemand anderes (ein Befehl, ein Umhang, der den Namen verbirgt) kann das Schild ändern: ab und zu nachsehen
every(200, () => everyone().forEach(player => player.nameTag && publish(player)), "Namensschild");
