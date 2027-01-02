// Das Fenster der Fortschritte wie in Java (progress/window.js, tree.js, tools/kaw/feats_ui.py): Reiter, Baum, Linien, Namen der Gruppen, Blättern, Verborgenes – und seine
// Formulardaten fürs Nachzeichnen (tools/fenster.py PAKET PROTOKOLL ZIEL).
import { pretendDevice } from "../core/device.js";
import { decides } from "../core/menu.js";
import { FEATS, PAGES } from "../data/windows.js";
import { catalogue, find, tabOf } from "../progress/catalogue.js";
import { grant } from "../progress/engine.js";
import { openProgress } from "../progress/menu.js";
import { has, reset } from "../progress/store.js";
import { branches, seen, shelves } from "../progress/tree.js";
import { open, scene } from "./lib/augen.js";
import { probe } from "./lib/probe.js";

probe("Fenster der Fortschritte", async ({ ok, equal, player, wait }) => {
  const { me } = await player({ name: "Annika" });
  reset(me);
  open();
  pretendDevice(me, "KeyboardAndMouse");
  let page, costs = [];
  /** Öffnet das Fenster und klickt nacheinander auf diese Plätze; gibt das letzte, das zu sehen war. */
  const show = async (title, ...path) => {
    scene(title);
    let from = Date.now();
    decides(me, window => {
      costs.push(Date.now() - from);
      from = Date.now();
      page = window;
      return path.shift();
    });
    await openProgress(me);
    await wait(2);
    return page;
  };
  const text = (window, place) => JSON.stringify(window.buttons[place]?.ready ?? window.buttons[place]?.text ?? ""), icon = (window, place) => window.buttons[place]?.icon?.split("/").at(-1);
  const at = (x, y) => y * FEATS.columns + x, tab = id => FEATS.tabs + ["kingdoms", "hero", "adventure", "worlds", "bosses", "dragons", "bestiary", "hunt", "explorer", "armoury", "kitchen", "angler", "settlement", "milestones", "almost", "last"].indexOf(id);

  // --- die Reiter: vierzehn aus Java, zwei eigene; vorn der erste
  for (const { id } of catalogue().tabs) grant(me, `${id}/root`, { amount: 0 });
  const first = await show("zum ersten Mal");
  equal([first.page, first.buttons.length], [PAGES.feats, FEATS.count], "das gemalte Fenster");
  equal([text(first, tab("kingdoms")).includes("§c§1"), first.buttons.slice(FEATS.tabs, FEATS.tabs + 16).filter(one => one.run).length], [true, 15], "der erste ist offen, fünfzehn lassen sich wählen");
  ok(first.buttons.slice(0, FEATS.frames).some((_, i) => icon(first, FEATS.frames + i)?.startsWith("a1_")), "die Wurzel ist zu sehen, golden");

  // --- ein großer Reiter: links die Wurzel, daneben die Köpfe, rechts die Einträge zu sechst, in der Reihenfolge der Java-Mod
  for (const name of ["seen_cattle", "seen_pig", "seen_horse"]) grant(me, `bestiary/${name}`, { amount: 0 });
  const farm = await show("Bestiarium", tab("bestiary"));
  equal([icon(farm, FEATS.ground), icon(farm, FEATS.frames + at(0, 1))], ["grund_parchment", "a1_0"], "sein Grund, seine Wurzel");
  equal([1, 2, 3, 4].map(x => icon(farm, FEATS.frames + at(x, 1))), ["z0_11", "a1_11", "a1_3", "a0_3"], "Kopf, Rind, Schwein, Schaf: Rahmen und Linien");
  equal([icon(farm, FEATS.frames + at(2, 2)), icon(farm, FEATS.frames + at(1, 2))], ["a1_6", "n0_12"], "die zweite Reihe hängt an der Rinne; die Linie zu den nächsten Köpfen läuft durch");
  ok(text(farm, FEATS.captions).includes("kaw.a.bestiary/farm") && text(farm, FEATS.captions).includes("§c§0") && text(farm, FEATS.captions).includes("\"3\""), `über der Gruppe steht ihr Name mit dem Stand: ${text(farm, FEATS.captions)}`);
  ok(text(farm, at(2, 1)).includes("§a§2") && text(farm, at(4, 1)).includes("§a§3"), "geschafft und offen sind im Text gekennzeichnet");
  equal([!!farm.buttons[FEATS.up]?.run, !!farm.buttons[FEATS.down]?.run], [false, true], "auf der ersten Seite geht es nur hinab");
  const next = await show("Bestiarium, zweite Seite", FEATS.down);
  equal([text(next, FEATS.page).slice(1, 3), !!next.buttons[FEATS.up]?.run], ["2/", true], "geblättert (und beim Öffnen wieder dort, wo sie war)");

  // --- kein Platz ist doppelt besetzt, jede Gruppe ist ganz da, kein Name steht als letztes auf einer Seite
  for (const one of catalogue().tabs.filter(({ groups }) => groups.length)) {
    const { spots, captions } = shelves(one, FEATS.rows);
    equal([spots.length, new Set(spots.map(({ x, y }) => `${x},${y}`)).size, [...captions.keys()].filter(y => y % FEATS.rows === FEATS.rows - 1).length], [one.entries.length, one.entries.length, 0], `${one.id} ist aufgestellt`);
  }
  for (const one of catalogue().tabs.filter(({ groups }) => !groups.length)) {
    const { spots, rows } = branches(one, () => true);
    equal([spots.length, new Set(spots.map(({ x, y }) => `${x},${y}`)).size], [one.entries.length, one.entries.length], `${one.id} ist aufgestellt (${rows} Reihen)`);
    ok(spots.every(({ x }) => x < FEATS.columns), `${one.id} passt in die Breite`);
  }

  // --- was tiefer liegt oder geheim ist, zeigt sich erst mit der Zeit
  const tree = tabOf("hero"), names = () => [...seen(tree, entry => has(me, entry))].map(({ name }) => name), before = names(), secret = tree.entries.find(({ hidden }) => hidden);
  ok(!before.includes(secret.name) && before.length < tree.entries.length, `${secret.name} bleibt geheim (${before.length} von ${tree.entries.length} zu sehen)`);
  grant(me, find(secret.id).id, { amount: 0 });
  ok(names().includes(secret.name), "bis man ihn hat");
  await show("Heldenweg", tab("hero"));
  await show("Abenteuer", tab("adventure"));
  await show("Waffenkammer", tab("armoury"));
  equal(text(await show("Zuletzt erreicht", tab("last")), 0).includes("§a§2"), true, "zuletzt erreicht: der jüngste steht vorn");
  ok(Math.max(...costs) < 40, `höchstens ${Math.max(...costs)} ms bis zum Fenster, im Mittel ${(costs.reduce((a, b) => a + b, 0) / costs.length).toFixed(1)}`);
  reset(me);
}, { seconds: 40 });
