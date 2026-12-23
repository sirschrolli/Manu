// Der erste Abend eines Neulings: Welt betreten, Art der Welt wählen, Intro, erste Hinweise, das Menü mit allem dahinter, die erste Heldenstufe, die ersten
// Kapitel der Geschichte. Schreibt alles mit, was er zu lesen bekommt (tools/augen.py zeigt es, wie es auf dem Handy steht).
// Läuft nur, wenn man sie nennt: --proben neuling
import { answers, watchWindows } from "../../core/menu.js";
import { openHub } from "../../core/hub.js";
import { begin, forgetMode } from "../../hero/rules/modes.js";
import { setXp } from "../../hero/level.js";
import { openHero } from "../../hero/menu_window.js";
import { total } from "../../hero/state.js";
import { setChapter } from "../../story/admin.js";
import { openBoard } from "../../story/board.js";
import { introAt, introOf, watching } from "../../story/intro/index.js";
import { arrive, resetStart, skipStart } from "../../story/start.js";
import { own } from "../../story/state.js";
import { note, open, scene } from "../lib/augen.js";
import { probe } from "../lib/probe.js";

open();
/** Öffnet ein Fenster und tippt darin nacheinander alles an, und in jedem Fenster dahinter wieder (`deep` Fenster tief, je höchstens `wide` Knöpfe). */
async function crawl(player, start, name, { deep = 3, wide = 14, most = 260 } = {}) {
  let left = most;
  const step = async path => {
    if (left-- <= 0) return;
    const opened = [];
    watchWindows((who, window) => {
      note("fenster", { ...window, w: `${name}${path.length ? ` › ${path.map(n => n + 1).join(" › ")}` : ""}` });
      opened.push(window);
    });
    answers(player, path);
    await start();
    const last = opened[path.length];
    if (!last?.entries || path.length >= deep) return;
    const taps = last.entries.filter(entry => entry.tap).length;
    for (let i = 0; i < Math.min(taps, wide); i++) await step([...path, i]);
  };
  await step([]);
  open();
  console.warn(`[KAW] Neuling: ${name}: ${most - left} Wege`);
}

probe("Neuling", async ({ ok, player, wait }) => {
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
  scene("Die ersten zwei Minuten");
  answers(me, []);
  await wait(2400);
  await crawl(me, () => openHub(me), "Menü");
  scene("Heldenstufen");
  for (const level of [1, 2, 5, 10]) {
    setXp(me, total(level));
    await wait(130);
  }
  await crawl(me, () => openHero(me), "Held");
  await crawl(me, () => openBoard(me), "Aufträge", { deep: 2 });
  for (const chapter of ["chronicle", "dragon_1", "dragon_2", "seal", "nyxar"]) {
    scene(`Kapitel ${chapter}`);
    setChapter(me, chapter);
    await wait(260);
  }
}, { seconds: 560 });
