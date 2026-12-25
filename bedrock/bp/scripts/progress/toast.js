// Die Meldung beim Erreichen: ein Kärtchen oben rechts (rp/ui/kaw_geschichte.json, Feld „kaw:toast“). Kommen mehrere auf einmal,
// teilen sie sich ein Kärtchen; sind es viele, nennt es zum Schluss nur noch ihre Zahl (wie `CollectionToast` in Java).
import { system, world } from "@minecraft/server";
import { answer, ask } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { windowOpen } from "../core/menu.js";
import { arriving, mark, preload } from "../core/screen.js";
import { raw, t } from "../core/text.js";
import { every } from "../core/time.js";
import { tabOf, title } from "./catalogue.js";

/** Stellen des Bildpfads vor dem Text (ICON in tools/kaw/anzeigen.py): So kommen Bild und Text zusammen an. */
const ICON = 56;
const SINGLE = 4, EACH = 40, LAST = 80, SPECIAL = 100;
const FRAME = { g: ["kaw.progress.toast.goal", "§e"], c: ["kaw.progress.toast.challenge", "§d"] };

/** So lange vor der Meldung lädt das Gerät schon ihr Bild (Ticks). */
const LOAD = 10;
const CHRONICLE = "textures/kaw/item/chronicle";
/** Spieler -> { queue, until (dann kommt das nächste), small (kleine bisher), open, loaded (dieses Bild ist unterwegs) } */
const cards = new Map();

export function toast(player, entry) {
  let mine = cards.get(player.id);
  if (!mine) cards.set(player.id, (mine = { queue: [], until: 0, small: 0, open: false }));
  // Ziele und Herausforderungen drängeln sich vor die vielen kleinen Einträge
  const small = mine.queue.findIndex(other => !other.frame);
  if (entry.frame && small >= 0) mine.queue.splice(small, 0, entry);
  else mine.queue.push(entry);
}

function show(player, heading, color, text, icon) {
  mark(player, "kaw:toast", [icon.padEnd(ICON, "."), color, raw(heading), "\n§f", raw(text)]);
}

function next(player, mine) {
  const now = system.currentTick;
  if (now < mine.until || windowOpen(player) || arriving(player) || ask("waiting", { player })) return;
  // Die Titelkarte eines Kapitels reicht in schmalen Fenstern bis unter das Kärtchen: Es tritt ab, die übrigen warten, bis sie vorüber ist
  if (ask("chapter_card", { player })) {
    if (mine.open) mark(player, "kaw:toast", "");
    mine.open = false;
    return;
  }
  if (!mine.queue.length) {
    if (mine.open) mark(player, "kaw:toast", "");
    cards.delete(player.id);
    return;
  }
  const small = mine.queue.filter(entry => !entry.frame).length, many = !mine.queue[0].frame && mine.small >= SINGLE && small > 1, icon = many ? CHRONICLE : mine.queue[0].icon;
  if (mine.loaded !== icon) {
    mine.loaded = icon;
    preload(player, icon);
    mine.until = now + LOAD;
    return;
  }
  if (many) {
    mine.queue = [];
    show(player, t("kaw.progress.toast.more", small), "§6", t("kaw.progress.toast.more.hint"), CHRONICLE);
    mine.until = now + LAST;
    return;
  }
  const entry = mine.queue.shift();
  if (!entry.frame) mine.small++;
  const [key, color] = FRAME[entry.frame] ?? [undefined, "§6"];
  show(player, key ? t(key) : title(tabOf(entry.tab).root), color, title(entry), entry.icon);
  player.playSound(entry.frame === "c" ? "random.levelup" : "random.toast", { volume: entry.frame ? 0.8 : 0.45, pitch: entry.frame === "c" ? 0.8 : 1 });
  mine.until = now + (entry.frame ? SPECIAL : mine.queue.length ? EACH : LAST);
  mine.open = true;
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
export const pending = player => cards.get(player.id)?.queue.length ?? 0;
