// Die Fortschritte als Listen (das gemalte Fenster ist window.js): vorn der ganze Stand, „fast geschafft“ und die Reiter; darin die Gruppen, darin die Einträge.
import { onTouch } from "../core/device.js";
import { menuEntry } from "../core/hub.js";
import { drawn, list, turnsOf } from "../core/menu.js";
import { join, lines, t } from "../core/text.js";
import * as icons from "../story/icons.js";
import { catalogue, description, title } from "./catalogue.js";
import { progress } from "./engine.js";
import { done, has, last } from "./store.js";
import { openWindow } from "./window.js";

const PAGE = 20;
const FRAME = { g: "§e", c: "§d" };
const back = run => ({ text: t("kaw.story.back"), run });
const doneOf = (player, entries) => entries.filter(entry => has(player, entry)).length;

/** Ein Eintrag als zwei Zeilen: Häkchen und Name, darunter, was zu tun ist (und wie weit man ist). */
function card(player, entry, where) {
  const mine = has(player, entry);
  if (entry.hidden && !mine) return [join(`${icons.LOCK} §8`, t("kaw.progress.hidden"), "§r")];
  const state = mine ? undefined : progress(player, entry);
  const share = state && state.of > 1 ? ` §e${state.now}/${state.of}` : "";
  return [
    join(mine ? `${icons.CHECK} ` : `${icons.OPEN} `, mine ? "§a" : FRAME[entry.frame] ?? "§f", title(entry), share, "§r"),
    join("§7    ", ...(where ? [title(where.root), " – "] : []), description(entry), "§r"),
  ];
}

/** Viele Einträge auf mehreren Seiten. */
function pages(player, { name, head = [], entries, from, page = 0, where = false }) {
  const count = Math.max(1, Math.ceil(entries.length / PAGE));
  const shown = entries.slice(page * PAGE, (page + 1) * PAGE);
  const go = to => p => pages(p, { name, head, entries, from, page: to, where }), own = drawn(player);
  const turn = to => ({ text: t(to > page ? "kaw.progress.next" : "kaw.progress.previous", to + 1, count), run: go(to) });
  const { tabs } = catalogue();
  return list(player, {
    title: name,
    body: lines(...head, ...(head.length ? [""] : []), ...shown.flatMap(entry => card(player, entry, where && tabs.find(tab => tab.id === entry.tab)))),
    turns: own && turnsOf(player, page, count, go), entries: [!own && page + 1 < count && turn(page + 1), !own && page > 0 && turn(page - 1), back(from)],
  });
}

/** Was am weitesten ist, zuerst – nur, was man zählen kann und noch nicht hat. */
export function almost(player, limit = 20) {
  const found = [];
  for (const entry of catalogue().all) {
    if (has(player, entry) || entry.hidden) continue;
    const state = progress(player, entry);
    if (!state || state.of < 2 || state.now <= 0) continue;
    found.push({ entry, share: state.now / state.of });
  }
  // (von einer Reihe wie „10, 50, 100 Fortschritte“ nur das Nächste)
  const rows = new Set(), next = ({ entry: { id, kind, list, meter } }) => {
    const row = meter ?? (list.length ? `${kind} ${list}` : id);
    return !rows.has(row) && rows.add(row);
  };
  return found.sort((a, b) => b.share - a.share).filter(next).slice(0, limit).map(({ entry }) => entry);
}

const lately = player => last(player).map(mark => catalogue().byMark.get(mark)).filter(Boolean);

export function openProgress(player) {
  // wer eine Maus oder einen Controller hat, sieht das Fenster aus Java; unter dem Finger gibt es keine Schildchen, dort bleiben die Listen
  if (drawn(player) && !onTouch(player)) return openWindow(player, { almost, last: lately });
  const { tabs, all } = catalogue();
  const mine = done(player).size;
  return list(player, {
    title: t("kaw.progress.title"),
    body: lines(join("§6", t("kaw.progress.count", mine, all.length), "§r"), `§f${icons.bar(mine / all.length)}§r`, "", t("kaw.progress.body")),
    entries: [
      { text: t("kaw.progress.almost"), icon: "textures/items/spyglass", run: openAlmost },
      { text: t("kaw.progress.last"), icon: "textures/items/book_writable", run: openLast },
      ...tabs.map(tab => {
        const n = doneOf(player, tab.entries);
        return { text: title(tab.root), info: t("kaw.progress.of", n, tab.entries.length), icon: tab.icon, run: p => openTab(p, tab) };
      }),
    ],
  });
}

const openAlmost = player => {
  const entries = almost(player);
  return pages(player, { name: t("kaw.progress.almost"), head: [t(entries.length ? "kaw.progress.almost.body" : "kaw.progress.almost.none")], entries, from: openProgress, where: true });
};
const openLast = player => {
  const entries = lately(player);
  return pages(player, { name: t("kaw.progress.last"), head: entries.length ? [] : [t("kaw.progress.last.none")], entries, from: openProgress, where: true });
};

export function openTab(player, tab) {
  const n = doneOf(player, tab.entries);
  const head = [join("§7", description(tab.root), "§r"), join("§6", t("kaw.progress.of", n, tab.entries.length), "§r"), `§f${icons.bar(n / tab.entries.length)}§r`];
  if (!tab.groups.length) return pages(player, { name: title(tab.root), head, entries: tab.entries.filter(entry => entry !== tab.root), from: openProgress });
  return list(player, {
    title: title(tab.root),
    body: lines(...head),
    entries: [
      ...tab.groups.map(group => {
        const got = doneOf(player, group.entries);
        return { text: join(got === group.entries.length ? `${icons.CHECK} ` : "", title(group.head)), info: t("kaw.progress.of", got, group.entries.length), icon: group.head.icon, run: p => openGroup(p, tab, group) };
      }),
      back(openProgress),
    ],
  });
}

const openGroup = (player, tab, group) =>
  pages(player, { name: title(group.head), head: [join("§7", description(group.head), "§r")], entries: group.entries, from: p => openTab(p, tab) });

menuEntry({ order: 63, text: t("kaw.progress.title"), tile: t("kaw.progress.tile"), icon: "textures/items/spyglass", run: openProgress });
