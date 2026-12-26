// Der Erzähler (wie `ChapterCardOverlay` in Java): Die Titelkarte eines Kapitels steht im oberen Bildteil (rp/ui/kaw_geschichte.json, Feld
// „kaw:karte“), seine Sätze laufen als Untertitel über der Schnellleiste. Eins nach dem anderen; solange ein Fenster offen ist, wartet
// er – niemand soll etwas verpassen.
import { system, world } from "@minecraft/server";
import { answer, ask } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { windowOpen } from "../core/menu.js";
import { arriving, mark } from "../core/screen.js";
import { free, hold, para, t, tell } from "../core/text.js";
import { every, later } from "../core/time.js";
import { STORY } from "../data/story.js";
import { chapter } from "./chapters.js";
import { own } from "./state.js";

const STEP = 5;                   // so oft (Ticks) schaut der Erzähler nach
const FADE_IN = 25, HOLD = 150, FADE_OUT = 35;
const SETTLE = 30, GAP = 10;      // Pause nach einem Fenster und zwischen zwei Sätzen
const MOMENT_PATIENCE = 900;      // so lange wartet ein besonderer Augenblick auf ein freies Bild …
const BOSS_PATIENCE = 160;        // … und so lange die Ansage eines Bosses
const BOSS_AGAIN = 30000;         // zu demselben Boss spricht er erst nach 25 Minuten wieder
const REPEAT = 30;                // der Untertitel verblasst nach drei Sekunden, darum wird er so oft erneuert

const LINES = STORY.lines ?? {};

/** Spieler -> { queue, current, age, settle, sent } */
const stages = new Map();
const stage = player => {
  let found = stages.get(player.id);
  if (!found) stages.set(player.id, (found = { queue: [], current: null, age: 0, settle: 0, sent: -1, bosses: new Map() }));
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
  return current ? { chapter: current.chapter, line: lineAt(current, age)?.name } : undefined;
}
export const waiting = player => stages.get(player.id)?.queue.length ?? 0;

/** Oben steht das Leben eines Bosses – genau dort, wo die Titelkarte läge (boss/core/gauge.js). Sie wartet, bis der Kampf vorüber ist. */
const fighting = player => ask("line_busy", { player }, false);

/** Steht die Titelkarte eines Kapitels, oder ist sie als Nächstes dran? (Wartet sie auf das Ende eines Kampfs, darf sonst alles weitergehen.) */
answer("chapter_card", ({ player }) => {
  const { current, age, queue } = stages.get(player.id) ?? {};
  return current ? !!current.chapter && age < current.cardEnd : !!queue?.[0]?.chapter && !fighting(player);
});

export function silence(player) {
  const own = stages.get(player.id);
  if (!own) return;
  if (own.current?.chapter) hide(player);
  Object.assign(own, { queue: [], current: null, settle: 0 });
}

/** „Kapitel III“, „Prolog“ oder „Epilog“. */
export const chapterLabel = ({ id, numeral }) =>
  id === "prolog" ? t("chapter.kingdomsatwar.label.prolog") : id === "end" ? t("chapter.kingdomsatwar.label.epilog") : t("chapter.kingdomsatwar.label", numeral);
export const chapterName = ({ id }) => t(`chapter.kingdomsatwar.${id}`);
/** Was in diesem Kapitel zu tun ist (Prolog und Ende haben kein Ziel). */
export const chapterGoal = ({ id }) => (id === "prolog" || id === "end" ? undefined : t(`chapter.kingdomsatwar.${id}.goal`));

/** Wann jeder Satz beginnt und endet und wie lange die Karte bleibt (Ticks ab ihrem Beginn). */
function plan(card) {
  let at = card.chapter ? FADE_IN + 8 : 8;
  card.times = card.lines.map(name => {
    const from = at;
    at += LINES[name] + GAP;
    return { name, from, to: at - GAP };
  });
  card.cardEnd = card.chapter ? FADE_IN + HOLD + FADE_OUT : 0;
  card.end = Math.max(card.cardEnd, card.times.length ? at - GAP + 30 : 0);
}

const lineAt = (card, age) => card.times?.find(line => age >= line.from && age < line.to);

function show(player, found) {
  const goal = chapterGoal(found);
  mark(player, "kaw:karte", ["§r", chapterLabel(found), "\n§r", chapterName(found), "\n§r", goal ? t("chapter.kingdomsatwar.goal", goal) : t(`chapter.kingdomsatwar.${found.id}.card`)]);
  player.playSound("block.bell.hit", { volume: 0.5, pitch: 0.6 });
  player.playSound("resonate.amethyst_block", { volume: 0.7, pitch: 0.5 });
  // im Chat steht es zum Nachlesen – wer weggeschaut hat, weiß trotzdem, was als Nächstes zu tun ist
  tell(player, "§6", chapterLabel(found), " – ", chapterName(found), ...(goal ? ["§r\n§e", t("chapter.kingdomsatwar.goal", goal)] : []));
}

function hide(player) {
  mark(player, "kaw:karte", "");
}

/** Jetzt nicht: Ein Fenster ist offen, der Spieler liegt am Boden, wartet im Warteraum oder ist tot. */
function blocked(player) {
  if (windowOpen(player) || arriving(player) || ask("downed", { player }) || ask("waiting", { player })) return true;
  return (player.getComponent("minecraft:health")?.currentValue ?? 1) <= 0;
}

function run(player, mine) {
  const now = system.currentTick;
  if (mine.queue.length) mine.queue = mine.queue.filter(card => card.expires > now);
  if (!mine.current && !mine.queue.length) return;
  const busy = blocked(player);
  if (!mine.current) {
    // im Bosskampf wartet die Titelkarte, bloße Sätze des Erzählers gehen solange vor
    const at = fighting(player) ? mine.queue.findIndex(card => !card.chapter) : 0, next = mine.queue[at];
    if (!next) return void (mine.settle = SETTLE);
    // die Bildmitte gehört erst dem großen Titel (ein Boss, ein Aufstieg), falls gerade einer läuft
    // … und das Kärtchen oben rechts darf zu Ende gelesen werden (progress/toast.js): Beide zugleich lägen in schmalen Fenstern übereinander
    if (busy || (next.chapter && (!free(player, "title") || ask("toast_card", { player })))) return void (mine.settle = SETTLE);
    if (mine.settle > 0) return void (mine.settle -= STEP);
    [mine.current] = mine.queue.splice(at, 1);
    Object.assign(mine, { age: 0, sent: -REPEAT });
    plan(mine.current);
    if (mine.current.chapter) show(player, chapter(mine.current.chapter));
    return;
  }
  const card = mine.current;
  if (busy && mine.age >= FADE_IN) return void (mine.sent = -REPEAT);
  const before = mine.age;
  mine.age += STEP;
  if (card.chapter && before < card.cardEnd && mine.age >= card.cardEnd) hide(player);
  const line = lineAt(card, mine.age);
  const last = card.times.at(-1);
  if (last && mine.age < last.to) hold(player, STEP + 2);
  if (line && (line.name !== mine.line || (mine.age - mine.sent >= REPEAT && line.to - mine.age > 40))) {
    mine.line = line.name;
    mine.sent = mine.age;
    player.onScreenDisplay.setActionBar(para(`kaw.narr.${line.name}`));
  }
  if (mine.age >= card.end) Object.assign(mine, { current: null, line: undefined, settle: 20 });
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
  if (initialSpawn) later(20, () => player.isValid && hide(player), "Karte weg");
});
