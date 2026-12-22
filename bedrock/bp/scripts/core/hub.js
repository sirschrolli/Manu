// Das Hauptmenü: Der Gegenstand „Chronik“ öffnet es (ein Handy hat keine Tasten wie K oder J). Jedes Thema meldet hier seine Einträge an:
//   menuEntry({ order: 10, text: t("kaw.hero.menu"), icon: "textures/kaw/item/…", run: player => openHero(player), show: player => true })
//   hubBody(player => t("…"))      eine Zeile über den Einträgen (die Geschichte nennt dort Kapitel und nächstes Ziel)
import { world } from "@minecraft/server";
import { list } from "./menu.js";
import { lines, t } from "./text.js";
import { guard, report, soon } from "./time.js";

const entries = [];

export function menuEntry(entry) {
  entries.push(entry);
  entries.sort((a, b) => (a.order ?? 100) - (b.order ?? 100));
}

const heads = [];
export const hubBody = fn => void heads.push(fn);
const body = player => heads.flatMap(fn => {
  try {
    return fn(player) ?? [];
  } catch (error) {
    report("Hauptmenü", error);
    return [];
  }
});

export function openHub(player) {
  const shown = entries.filter(entry => {
    try {
      return entry.show ? entry.show(player) : true;
    } catch (error) {
      report("Hauptmenü", error);
      return false;
    }
  });
  const head = body(player);
  return list(player, { title: t("kaw.hub.title"), body: head.length ? lines(...head) : t("kaw.hub.body"), entries: shown.map(({ text, icon, run }) => ({ text: typeof text === "function" ? text(player) : text, icon, run })) });
}

const BOOKS = new Set(["kingdomsatwar:chronicle"]);
world.afterEvents.itemUse.subscribe(guard("Hauptmenü", event => {
  if (BOOKS.has(event.itemStack.typeId)) soon(() => openHub(event.source));
}));
