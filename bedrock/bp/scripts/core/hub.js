// Das Hauptmenü: Der Gegenstand „Chronik“ öffnet es (ein Handy hat keine Tasten wie K oder J). Jedes Thema meldet hier seine Einträge an:
//   menuEntry({ order: 10, text: t("kaw.hero.menu"), icon: "textures/kaw/item/…", run: player => openHero(player), show: player => true })
import { world } from "@minecraft/server";
import { list } from "./menu.js";
import { t } from "./text.js";
import { guard, report, soon } from "./time.js";

const entries = [];

export function menuEntry(entry) {
  entries.push(entry);
  entries.sort((a, b) => (a.order ?? 100) - (b.order ?? 100));
}

export function openHub(player) {
  const shown = entries.filter(entry => {
    try {
      return entry.show ? entry.show(player) : true;
    } catch (error) {
      report("Hauptmenü", error);
      return false;
    }
  });
  return list(player, { title: t("kaw.hub.title"), body: t("kaw.hub.body"), entries: shown.map(({ text, icon, run }) => ({ text: typeof text === "function" ? text(player) : text, icon, run })) });
}

const BOOKS = new Set(["kingdomsatwar:chronicle"]);
world.afterEvents.itemUse.subscribe(guard("Hauptmenü", event => {
  if (BOOKS.has(event.itemStack.typeId)) soon(() => openHub(event.source));
}));
