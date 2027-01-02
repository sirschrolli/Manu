// Die Meldung beim Erreichen: ein Kärtchen, das sich oben rechts hereinschiebt (rp/ui/kaw_geschichte.json, Feld „kaw:toast“). Ziele, Herausforderungen und alles aus den
// älteren Reitern melden sich einzeln („Fortschritt erzielt!“). Die vielen Einträge zum Sammeln teilen sich ein Kärtchen, das einen nach dem anderen zeigt („Bestiarium 2/3“);
// sind es viele, nennt es zum Schluss nur noch ihre Zahl (wie `CollectionToast` in Java).
import { system, world } from "@minecraft/server";
import { answer, ask } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { soundTo } from "../core/fx.js";
import { windowOpen } from "../core/menu.js";
import { arriving, lower, marked, preload, raise } from "../core/screen.js";
import { raw, t } from "../core/text.js";
import { every } from "../core/time.js";
import { OLDER, tabOf, title } from "./catalogue.js";

/** Stellen des Bildpfads vor dem Text (ICON in tools/kaw/anzeigen.py): So kommen Bild und Text zusammen an. */
const ICON = 56;
/** So viele Einträge zeigt das Kärtchen einzeln, und so lange steht jeder, wenn noch einer folgt – und der letzte (Ticks). */
const SINGLE = 4, EACH = 36, LAST = 72;
/** Die einzelnen Meldungen: Java stellt sie untereinander, hier folgen sie einander, dafür kürzer, solange noch eine wartet. */
const OWN = 100, NEXT = 52;
/** So lange schiebt es sich hinaus. */
const AWAY = 10;
const HEADING = { "": ["kaw.progress.toast.task", "§e"], g: ["kaw.progress.toast.goal", "§e"], c: ["kaw.progress.toast.challenge", "§d"] };

/** So lange vor der Meldung lädt das Gerät schon ihr Bild (Ticks). */
const LOAD = 10;
const CHRONICLE = "textures/kaw/item/chronicle";
/** Spieler -> { own: einzelne Meldungen, small: Einträge zum Sammeln, shown: wie viele davon er schon sah, until (dann kommt das nächste), open, loaded (dieses Bild ist unterwegs) } */
const cards = new Map();

export function toast(player, entry) {
  let mine = cards.get(player.id);
  if (!mine) cards.set(player.id, (mine = { own: [], small: [], shown: 0, until: 0, open: false }));
  (entry.frame || OLDER.has(entry.tab) ? mine.own : mine.small).push(entry);
}

/** Steht noch eines, wechselt nur, was darauf ist; sonst schiebt es sich herein. */
function show(player, mine, icon, heading, text, ticks) {
  raise(player, "kaw:toast", [icon.padEnd(ICON, "."), ...heading, "\n§f", raw(text)]);
  if (!mine.open) soundTo(player, "UI_TOAST_IN");
  Object.assign(mine, { open: true, until: system.currentTick + ticks });
}
function close(player, mine) {
  if (!mine.open) return;
  mine.open = false;
  lower(player, "kaw:toast", AWAY);
  soundTo(player, "UI_TOAST_OUT");
}

function next(player, mine) {
  const now = system.currentTick;
  if (now < mine.until || windowOpen(player) || arriving(player) || ask("waiting", { player })) return;
  // Die Titelkarte eines Kapitels reicht in schmalen Fenstern bis unter das Kärtchen: Es tritt ab, die übrigen warten, bis sie vorüber ist
  if (ask("chapter_card", { player })) return close(player, mine);
  const { own, small } = mine;
  if (!own.length && !small.length) {
    close(player, mine);
    // (erst wenn es fort ist – sonst nähme das Hinausschieben dem nächsten das Bild weg)
    if (!marked(player, "kaw:toast")) cards.delete(player.id);
    return;
  }
  const many = !own.length && mine.shown >= SINGLE && small.length > 1, entry = own[0] ?? small[0], icon = many ? CHRONICLE : entry.icon;
  if (mine.loaded !== icon) {
    mine.loaded = icon;
    preload(player, icon);
    mine.until = now + LOAD;
    return;
  }
  if (own.length) {
    own.shift();
    const [key, color] = HEADING[entry.frame];
    show(player, mine, icon, [color, raw(t(key))], title(entry), own.length || small.length ? NEXT : OWN);
    if (entry.frame === "c") soundTo(player, "UI_TOAST_CHALLENGE_COMPLETE");
    return;
  }
  if (many) {
    const rest = small.splice(0).length;
    mine.shown += rest;
    return show(player, mine, icon, ["§6", raw(t("kaw.progress.toast.more", rest))], t("kaw.progress.toast.more.hint"), LAST);
  }
  small.shift();
  // (rechts daneben, der wievielte es ist)
  const all = ++mine.shown + small.length;
  show(player, mine, icon, ["§6", raw(title(tabOf(entry.tab).root)), ...(all > 1 ? [`  §7${mine.shown}/${all}`] : [])], title(entry), small.length ? EACH : LAST);
}

every(4, () => {
  if (!cards.size) return;
  for (const player of everyone()) {
    const mine = cards.get(player.id);
    if (mine) next(player, mine);
  }
}, "Fortschrittsmeldung");
world.afterEvents.playerLeave.subscribe(({ playerId }) => cards.delete(playerId));
answer("toast_card", ({ player }) => !!cards.get(player.id)?.open);

/** Nur für Proben: wie viele Meldungen noch warten. */
export const pending = player => (cards.get(player.id)?.own.length ?? 0) + (cards.get(player.id)?.small.length ?? 0);
