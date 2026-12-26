// Der erste Abend eines Neulings: Welt betreten, Art der Welt wählen, Intro, erste Hinweise, das Menü mit allem dahinter, die ersten Heldenstufen, die ersten
// Kapitel der Geschichte. Schreibt alles mit, was er zu lesen bekommt (tools/augen.py zeigt es, wie es auf dem Handy steht).
// Läuft nur, wenn man sie nennt: --proben neuling
import { answers, clearAnswers, decides, watchWindows } from "../../core/menu.js";
import { openHub } from "../../core/hub.js";
import { begin, forgetMode } from "../../hero/rules/modes.js";
import { setXp } from "../../hero/level.js";
import { openHero } from "../../hero/menu_window.js";
import { total } from "../../hero/state.js";
import { setChapter } from "../../story/admin.js";
import { openBoard } from "../../story/board.js";
import { openChronicle } from "../../story/chronicle.js";
import { introAt, introOf, watching } from "../../story/intro/index.js";
import { arrive, resetStart, skipStart } from "../../story/start.js";
import { openPrimer } from "../../story/primer.js";
import { own } from "../../story/state.js";
import { openSteps } from "../../story/steps.js";
import { note, open, scene } from "../lib/augen.js";
import { probe } from "../lib/probe.js";

open();
/** So viele Knöpfe je Fenster drückt er: im Hauptmenü alle, dahinter immer weniger (die übrigen sehen gleich aus). */
const WIDE = [20, 8, 4];
/** Öffnet ein Fenster und tippt darin nacheinander die Knöpfe an, und in jedem Fenster dahinter wieder. Formulare sieht er nur an, auf Fragen sagt er nein. */
async function crawl(player, start, name, wait, { wide = WIDE, most = 400 } = {}) {
  let ways = 0;
  const step = async path => {
    if (ways++ >= most) return;
    const opened = [];
    watchWindows((who, window) => {
      note("fenster", { ...window, w: `${name}${path.length ? ` › ${path.map(n => n + 1).join(" › ")}` : ""}` });
      opened.push(window);
    });
    let turn = 0;
    decides(player, ({ buttons }) => {
      const next = path[turn++];
      return buttons ? next : next === undefined || turn > path.length ? undefined : false;
    });
    await start();
    await wait(1);
    const last = opened[path.length];
    if (!last?.entries || path.length >= wide.length) return;
    const taps = last.entries.filter(entry => entry.tap).length;
    for (let i = 0; i < Math.min(taps, wide[path.length]); i++) await step([...path, i]);
  };
  await step([]);
  open();
  clearAnswers();
  answers(player, []);
  console.warn(`[KAW] Neuling: ${name}: ${ways} Wege`);
}

probe("Neuling: Ankunft", async ({ ok, player, wait }) => {
  open();                                            // (eine Probe davor könnte das Mithören abgestellt haben)
  scene("Welt betreten");
  const { me, act } = await player({ name: "Neuling" });
  // (in einer frischen Welt kommt erst die Frage nach der Art der Welt, dann „allein oder gemeinsam“)
  forgetMode();
  answers(me, [0, true]);
  await begin(me);
  own.of(me).flags = [];
  resetStart();
  skipStart(false);
  answers(me, [0]);
  arrive(me);
  for (let i = 0; i < 60 && !watching(me); i++) await wait(5);
  if (!ok(watching(me), "das Intro beginnt nicht")) return;
  skipStart();
  scene("Intro");
  for (let i = 0; i < 100 && !introOf(me)?.t; i++) await wait(5);
  for (let s = 1; s < 134 && watching(me); s += 3) {
    introAt(me, s);
    await wait(6);
  }
  for (let i = 0; i < 40 && watching(me); i++) await wait(5);
  if (watching(me)) await act("sneak", true);
  for (let i = 0; i < 20 && watching(me); i++) await wait(5);
  await act("sneak", false);
  ok(!watching(me), "das Intro endet nicht");
  scene("Die erste Minute");
  answers(me, []);
  await wait(1300);
  await crawl(me, () => openChronicle(me), "Geschichte", wait, { wide: [1] });
  await crawl(me, () => openSteps(me, openChronicle), "Erste Schritte", wait, { wide: [9] });
  await crawl(me, () => openPrimer(me), "Was hier anders ist", wait, { wide: [8] });
  await crawl(me, () => openHub(me), "Menü", wait);
}, { seconds: 420 });

probe("Neuling: Aufstieg", async ({ ok, player, wait }) => {
  open();
  const { me } = await player({ name: "Neuling2" });
  answers(me, []);
  scene("Heldenstufen");
  for (const level of [1, 2, 5, 10, 20]) {
    setXp(me, total(level));
    await wait(130);
  }
  await crawl(me, () => openHero(me), "Held", wait, { wide: [12, 6, 4] });
  await crawl(me, () => openBoard(me), "Aufträge", wait, { wide: [8, 4] });
  for (const chapter of ["chronicle", "dragon_1", "dragon_2", "seal", "nyxar"]) {
    scene(`Kapitel ${chapter}`);
    setChapter(me, chapter);
    await wait(260);
  }
  ok(true);
}, { seconds: 240 });
