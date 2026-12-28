// Der Erzähler (wie `ChapterCardOverlay` in Java): Beginnt ein Kapitel, steht oben seine Titelkarte – darin schräg, was er gerade sagt, darunter golden das Ziel
// (rp/ui/kaw_geschichte.json, Feld „kaw:karte“) –, und sie bleibt, bis er zu Ende gesprochen hat. Zu besonderen Augenblicken spricht er ohne Karte, unten in der Mitte
// auf dunklem Grund („kaw:wort“). Eins nach dem anderen; solange ein Fenster offen ist, wartet er – niemand soll etwas verpassen.
import { system, world } from "@minecraft/server";
import { answer, ask } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { windowOpen } from "../core/menu.js";
import { arriving, lower, mark, raise } from "../core/screen.js";
import { free, hold, para, t, tell } from "../core/text.js";
import { every, later } from "../core/time.js";
import { STORY } from "../data/story.js";
import { chapter } from "./chapters.js";
import { own } from "./state.js";

const STEP = 5;                   // so oft (Ticks) schaut der Erzähler nach
const FADE_IN = 25, HOLD = 150, FADE_OUT = 35;
const LEAD = 6;                   // so viel früher steht ein Satz schon da, als seine Zeit beginnt
const SETTLE = 30, GAP = 10;      // Pause nach einem Fenster und zwischen zwei Sätzen
const MOMENT_PATIENCE = 900;      // so lange wartet ein besonderer Augenblick auf ein freies Bild …
const BOSS_PATIENCE = 160;        // … und so lange die Ansage eines Bosses
const BOSS_AGAIN = 30000;         // zu demselben Boss spricht er erst nach 25 Minuten wieder
const REPEAT = 30;                // wer unsere Anzeigen nicht hat, liest ihn über der Schnellleiste: Diese Zeile verblasst nach drei Sekunden, darum wird sie so oft erneuert

const LINES = STORY.lines ?? {};
/** Feld der Titelkarte und das des Erzählers ohne Karte. */
const CARD = "kaw:karte", WORDS = "kaw:wort";

/** Spieler -> { queue, current, age, settle, shown: was gerade dasteht, sent } */
const stages = new Map();
const stage = player => {
  let found = stages.get(player.id);
  if (!found) stages.set(player.id, (found = { queue: [], current: null, age: 0, settle: 0, shown: undefined, sent: -1, bosses: new Map() }));
  return found;
};

/** Stellt eine Karte in die Reihe: `chapter` (Kennung, sonst spricht nur der Erzähler), `lines` (Namen seiner Sätze), `patience` in Ticks. */
export function queue(player, { chapter: id, lines = [], patience = Infinity, first = false }) {
  const card = { chapter: id, lines: lines.filter(name => LINES[name]), expires: system.currentTick + patience };
  if (!id && !card.lines.length) return;
  const { queue } = stage(player);
  if (first) queue.unshift(card);
  else queue.push(card);
}

/** Ein besonderer Augenblick (abschaltbar): nur ein Satz, und nur, wenn bald Platz ist. */
export function moment(player, name) {
  if (own.of(player).moments) queue(player, { lines: [name], patience: MOMENT_PATIENCE });
}

/** Ein Boss erscheint: vor allem anderen, was noch wartet, oder gar nicht. */
export function boss(player, id) {
  const line = (STORY.bossLines ?? {})[id];
  const { bosses } = stage(player);
  if (!line || !own.of(player).moments || system.currentTick - (bosses.get(id) ?? -Infinity) < BOSS_AGAIN) return;
  bosses.set(id, system.currentTick);
  queue(player, { lines: [line], patience: BOSS_PATIENCE, first: true });
}

/** Was gerade zu sehen ist: { chapter, line } oder nichts (für Proben und die Musik). */
export function showing(player) {
  const { current, age } = stages.get(player.id) ?? {};
  return current ? { chapter: current.chapter, line: lineAt(current, age) } : undefined;
}
export const waiting = player => stages.get(player.id)?.queue.length ?? 0;

/** Oben steht das Leben eines Bosses – genau dort, wo die Titelkarte läge (boss/core/gauge.js). Sie wartet, bis der Kampf vorüber ist. */
const fighting = player => ask("line_busy", { player }, false);

/** Steht die Titelkarte eines Kapitels, oder ist sie als Nächstes dran? (Wartet sie auf das Ende eines Kampfs, darf sonst alles weitergehen.) */
answer("chapter_card", ({ player }) => {
  const { current, queue } = stages.get(player.id) ?? {};
  return current ? !!current.chapter : !!queue?.[0]?.chapter && !fighting(player);
});

export function silence(player) {
  const own = stages.get(player.id);
  if (!own) return;
  clear(player, own);
  Object.assign(own, { queue: [], current: null, settle: 0 });
}

/** „Kapitel III“, „Prolog“ oder „Epilog“. */
export const chapterLabel = ({ id, numeral }) =>
  id === "prolog" ? t("chapter.kingdomsatwar.label.prolog") : id === "end" ? t("chapter.kingdomsatwar.label.epilog") : t("chapter.kingdomsatwar.label", numeral);
export const chapterName = ({ id }) => t(`chapter.kingdomsatwar.${id}`);
/** Was in diesem Kapitel zu tun ist (Prolog und Ende haben kein Ziel). */
export const chapterGoal = ({ id }) => (id === "prolog" || id === "end" ? undefined : t(`chapter.kingdomsatwar.${id}.goal`));

/** Wann jeder Satz beginnt, wann die Karte zu verblassen beginnt und wann sie fort ist (Ticks ab ihrem Beginn). Sie steht mindestens acht Sekunden und so lange, wie er spricht. */
function plan(card) {
  let at = card.chapter ? FADE_IN + 8 : 8, end = 0;
  card.times = card.lines.map(name => {
    const from = at;
    end = at + LINES[name];
    at = end + GAP;
    return { name, from };
  });
  card.leave = Math.max(card.chapter ? FADE_IN + HOLD : 0, end ? end + 30 : 0);
  card.end = card.leave + FADE_OUT;
}

/** Der Satz, der gerade zu lesen ist; der erste steht von Anfang an da. */
const lineAt = (card, age) => card.times?.findLast(({ from }) => age >= from - LEAD)?.name ?? card.lines[0];

/** Zeigt, was gerade zu lesen ist (nur, wenn es sich geändert hat). Wer unsere Anzeigen nicht hat, liest den Erzähler über der Schnellleiste. */
function show(player, mine) {
  const card = mine.current, line = lineAt(card, mine.age);
  if (ask("plain_screen", { player }, false)) {
    if (!line || mine.shown === line && mine.age - mine.sent < REPEAT) return;
    Object.assign(mine, { shown: line, sent: mine.age });
    hold(player, REPEAT + STEP);
    player.onScreenDisplay.setActionBar(para(`kaw.narr.${line}`));
    return;
  }
  if (mine.shown === (line ?? CARD)) return;
  mine.shown = line ?? CARD;
  if (!card.chapter) return void raise(player, WORDS, ["§r§o", para(`kaw.narr.${line}`)]);
  const found = chapter(card.chapter), goal = chapterGoal(found);
  raise(player, CARD, ["§r", t(`kaw.card.${found.id}`), "\n§r", chapterName(found), "\n§r§o", t(line ? `kaw.narr.${line}` : `chapter.kingdomsatwar.${found.id}.card`), ...(goal ? ["§r\n\n§p", t("chapter.kingdomsatwar.goal", goal)] : [])]);
}
/** Eine Titelkarte erscheint: zwei Klänge, und im Chat steht es zum Nachlesen – wer weggeschaut hat, weiß trotzdem, was als Nächstes zu tun ist. */
function announce(player, found) {
  const goal = chapterGoal(found);
  player.playSound("block.bell.hit", { volume: 0.5, pitch: 0.6 });
  player.playSound("resonate.amethyst_block", { volume: 0.7, pitch: 0.5 });
  tell(player, "§6", chapterLabel(found), " – ", chapterName(found), ...(goal ? ["§r\n§e", t("chapter.kingdomsatwar.goal", goal)] : []));
}
/** Nimmt sofort weg, was dasteht. */
function clear(player, mine) {
  if (mine.shown === undefined) return;
  mine.shown = undefined;
  mark(player, CARD, "");
  mark(player, WORDS, "");
}

/** Wer am Boden liegt, tot ist oder im Warteraum steht, liest jetzt keine Geschichte. */
const away = player => !!ask("downed", { player }) || !!ask("waiting", { player }) || (player.getComponent("minecraft:health")?.currentValue ?? 1) <= 0;
/** Jetzt nicht: Ein Fenster ist offen, oder er lädt noch. */
const busyNow = player => windowOpen(player) || arriving(player);

function run(player, mine) {
  const now = system.currentTick;
  if (mine.queue.length) mine.queue = mine.queue.filter(card => card.expires > now);
  if (!mine.current && !mine.queue.length) return;
  const gone = away(player), busy = gone || busyNow(player);
  if (!mine.current) {
    // im Bosskampf wartet die Titelkarte, bloße Sätze des Erzählers gehen solange vor
    const at = fighting(player) ? mine.queue.findIndex(card => !card.chapter) : 0, next = mine.queue[at];
    if (!next) return void (mine.settle = SETTLE);
    // die Bildmitte gehört erst dem großen Titel (ein Boss, ein Aufstieg), falls gerade einer läuft
    // … und das Kärtchen oben rechts darf zu Ende gelesen werden (progress/toast.js): Beide zugleich lägen in schmalen Fenstern übereinander
    if (busy || (next.chapter && (!free(player, "title") || ask("toast_card", { player })))) return void (mine.settle = SETTLE);
    if (mine.settle > 0) return void (mine.settle -= STEP);
    [mine.current] = mine.queue.splice(at, 1);
    Object.assign(mine, { age: 0, sent: -REPEAT, shown: undefined });
    plan(mine.current);
    if (mine.current.chapter) announce(player, chapter(mine.current.chapter));
    return show(player, mine);
  }
  if (gone) return clear(player, mine);
  const { leave, end, chapter: id } = mine.current;
  // (im Gehen läuft die Zeit weiter, auch wenn jetzt ein Fenster aufgeht: Zu lesen gibt es dann nichts mehr)
  if (busy && mine.age >= FADE_IN && mine.age < leave) return;
  const before = mine.age;
  mine.age += STEP;
  if (mine.age < leave) show(player, mine);
  else if (before < leave) lower(player, id ? CARD : WORDS, FADE_OUT);
  if (mine.age >= end) Object.assign(mine, { current: null, shown: undefined, settle: 20 });
}

every(STEP, () => {
  if (!stages.size) return;
  for (const player of everyone()) {
    const mine = stages.get(player.id);
    if (mine) run(player, mine);
  }
}, "Erzähler");
world.afterEvents.playerLeave.subscribe(({ playerId }) => stages.delete(playerId));
// Wer die Welt verlässt, während eine Karte steht, soll sie beim nächsten Mal nicht noch einmal sehen
world.afterEvents.playerSpawn.subscribe(({ player, initialSpawn }) => {
  if (initialSpawn) later(20, () => player.isValid && !stages.get(player.id)?.current && [CARD, WORDS].forEach(name => mark(player, name, "")), "Karte weg");
});
