// Das Fenster der Fortschritte, wie man es aus Java kennt (gezeichnet von tools/kaw/feats_ui.py): vierzehn Reiter mit ihren Bildern, darin der Baum. Wo jeder Fortschritt steht, weiß
// tree.js; hier steht, was auf welchen Platz kommt. Zwei Reiter gibt es nur in Bedrock: „Fast geschafft“ und „Zuletzt erreicht“.
import { world } from "@minecraft/server";
import { grid } from "../core/menu.js";
import { join, suited, t } from "../core/text.js";
import { FEATS, PAGES } from "../data/windows.js";
import { catalogue, description, title } from "./catalogue.js";
import { progress } from "./engine.js";
import { done, has } from "./store.js";
import { branches, heap, seen, shelves } from "./tree.js";

const { columns, rows } = FEATS;
/** Reihenfolge wie in Java: oben die älteren und die beiden ersten großen, unten die übrigen */
const ORDER = ["kingdoms", "hero", "adventure", "worlds", "bosses", "dragons", "bestiary", "hunt", "explorer", "armoury", "kitchen", "angler", "settlement", "milestones"];
const SHAPES = { "": "a", g: "z", c: "h" };
const MORE = { almost: "textures/items/spyglass", last: "textures/items/book_writable" };
/** Spieler -> { id, page }: Es geht dort wieder auf, wo man zuletzt war. */
const left = new Map();
world.afterEvents.playerLeave.subscribe(({ playerId }) => left.delete(playerId));

/** Die Aufstellung eines großen Reiters ist für alle dieselbe. */
const shelved = new Map();
function planOf(player, tab) {
  if (!tab.groups.length) return branches(tab, entry => has(player, entry));
  if (!shelved.has(tab.id)) shelved.set(tab.id, shelves(tab, rows));
  return shelved.get(tab.id);
}
const counted = (name, got, all) => t("gui.kingdomsatwar.advancements.caption", name, got, all);

/** Was das Schildchen sagt: Name (und wie weit man ist), darunter, was zu tun ist – bei Aufgaben und Zielen grün, bei Herausforderungen violett. */
function told(player, entry, mine) {
  const whole = entry.kind === "g" && entry.group.entries, state = whole ? { now: whole.filter(one => has(player, one)).length, of: whole.length } : mine ? undefined : progress(player, entry);
  const share = state?.of > 1 ? `  ${state.now}/${state.of}` : "";
  return suited(player, join(mine ? "§a§2§r" : "§a§3§r", title(entry), share, entry.frame === "c" ? "\n§d" : "\n§a", description(entry)));
}

/** `more`: was in den beiden eigenen Reitern steht ({ almost, last }: Spieler -> Einträge, menu.js); `id`, `page`: welcher Reiter, welche Seite */
export function openWindow(player, more, { id, page } = left.get(player.id) ?? { id: ORDER[0] }) {
  const { tabs } = catalogue(), byId = new Map(tabs.map(tab => [tab.id, tab])), tab = byId.get(id), mine = done(player), own = entry => mine.has(entry.mark);
  const loose = tab ? undefined : more[id](player), plan = tab ? planOf(player, tab) : heap(loose, columns), pages = Math.max(1, Math.ceil(plan.rows / rows));
  // in den älteren Reitern steht die Wurzel in der Mitte: Dort geht er auf, wie in Java
  page = Math.min(pages - 1, Math.max(0, page ?? Math.floor((plan.spots[0]?.y ?? 0) / rows)));
  left.set(player.id, { id, page });
  const go = (to, at) => () => openWindow(player, more, { id: to, page: at });
  const first = page * rows, cells = [], kinds = new Map(), at = (x, y) => (y - first) * columns + x;
  for (const { entry, x, y } of plan.spots) {
    if (y < first || y >= first + rows) continue;
    kinds.set(at(x, y), `${SHAPES[entry.frame] ?? "a"}${own(entry) ? 1 : 0}`);
    cells[FEATS.entries + at(x, y)] = { icon: entry.icon, ready: told(player, entry, own(entry)) };
  }
  for (let y = first; y < first + rows; y++) {
    for (let x = 0; x < columns; x++) {
      const kind = kinds.get(at(x, y)), lines = plan.lines.get(`${x},${y}`) ?? 0;
      if (kind || lines) cells[FEATS.frames + at(x, y)] = { icon: `${FEATS.art}/${kind ?? "n0"}_${lines}` };
    }
    const group = plan.captions.get(y);
    if (!group) continue;
    const got = group.entries.filter(own).length, all = group.entries.length;
    cells[FEATS.captions + y - first] = { ready: join(got >= all ? "§c§1§r" : "§c§0§r", counted(title(group.head), got, all)) };
  }
  if (loose && !loose.length) cells[FEATS.captions] = { ready: join("§c§0§r", t(`kaw.progress.${id}.none`)) };
  // (gezählt wird, was man sieht: Was tiefer im Baum liegt, zeigt sich erst mit der Zeit)
  const label = one => {
    if (!one.root) return t(`kaw.progress.${one.id}`);
    const known = one.groups.length ? one.entries : [...seen(one, own)];
    return counted(title(one.root), known.filter(own).length, known.length);
  };
  [...ORDER.map(name => byId.get(name)), ...Object.keys(MORE).map(name => ({ id: name, icon: MORE[name] }))].forEach((one, i) => {
    if (one) cells[FEATS.tabs + i] = { icon: one.icon, text: label(one), ready: join(one.id === id ? "§c§1§r" : "§a§0§r", label(one)), run: one.id === id ? undefined : go(one.id) };
  });
  cells[FEATS.ground] = { icon: `${FEATS.art}/grund_${FEATS.grounds[id] ?? "parchment"}` };
  if (page > 0) cells[FEATS.up] = { ready: "§a§0", run: go(id, page - 1) };
  if (page + 1 < pages) cells[FEATS.down] = { ready: "§a§0", run: go(id, page + 1) };
  if (pages > 1) cells[FEATS.page] = { ready: `${page + 1}/${pages}` };
  cells.length = FEATS.count;
  return grid(player, { page: PAGES.feats, title: label(tab ?? { id }), cells, quick: true });
}
