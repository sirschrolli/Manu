// Das Turnier (Java: tourney/Tournament): Wer sich an der Turniertafel meldet (Startgeld, einmal am Tag), reitet nacheinander gegen drei Ritter der Reiche –
// einen aus dem schwächeren Drittel der Rangliste, einen aus der Mitte, im Finale einen der besten. Reiche, die mit ihm im Krieg liegen, schicken niemanden.
// Wer eine Tjost verliert, scheidet aus; wer das Finale erreicht, bekommt das Startgeld zurück, wer es gewinnt, ein Gold und einen Turniersieg.
//
// Ein laufendes Turnier (store.data.running, gespeichert):
//   { id, dim, board, player, name, opponents: [Kennung ×3], lists, fee, round, phase, timer, pass, sp/sk (Punkte), pp/pk (in diesem Gang, −1: keine Wertung),
//     fallen (der Ritter liegt am Boden), thrown (der Spieler), crossed, won, knight, horse, end, side, away }
import { emit } from "../../core/bus.js";
import { canAfford, give, pay, price as money } from "../../core/coins.js";
import { everyone } from "../../core/everyone.js";
import { sound } from "../../core/fx.js";
import { actionbar, join, t, tell, title } from "../../core/text.js";
import { later } from "../../core/time.js";
import { world } from "@minecraft/server";
import { TILES } from "../../data/war.js";
import * as festival from "../../events/festival.js";
import { gesture } from "../blows.js";
import { direction, rough } from "../compass.js";
import { standing } from "../realm/diplomacy.js";
import { realmsSeen } from "../realm/land.js";
import { barColor, realmOf } from "../realm/realms.js";
import { ROUNDS, dismiss, forgetLive, opponent } from "./joust.js";
import { MAX_LENGTH, MIN_LENGTH, at, center, count, find, longEnough, obstruction } from "./lists.js";
import { bout, ensureRoster, mayRide, nameOf, playerEntry, rankOf, riderOf, rode, save, sorted, store } from "./ranking.js";

export const FEE = 18, PRIZE = 81, RUNNER_UP = 18;
const HERALD_RANGE = 48;
const T = (key, ...args) => t(`tourney.kingdomsatwar.${key}`, ...args);
export const keyOf = (dimension, p) => `${dimension.id}|${p.x}|${p.y}|${p.z}`;
export const running = (dimension, p) => store.data.running[keyOf(dimension, p)];
export const ridingIn = player => Object.values(store.data.running).find(one => one.player === player.id);
const riderIn = one => everyone().find(p => p.id === one.player && p.isValid);

// ------------------------------------------------------------------------------------------------ Melden
/** Die Ritter, die gegen ihn reiten würden, schwächster zuerst. */
export function candidates(player) {
  return sorted().filter(([, e]) => e.r && standing(realmOf(e.r), player.id) !== "war").reverse();
}
/** Je einer aus dem schwächeren Drittel, der Mitte und dem stärksten Drittel. */
export function draw(list) {
  const n = list.length;
  return Array.from({ length: ROUNDS }, (_, i) => {
    const from = Math.floor(n * i / ROUNDS), to = Math.max(from + 1, Math.floor(n * (i + 1) / ROUNDS));
    return list[from + Math.floor(Math.random() * (to - from))][0];
  });
}
/** Warum er sich hier nicht melden kann: { text, at (Block, der stört), hint (in welcher Richtung er liegt) } – oder nichts, wenn er kann. */
export function refusal(dimension, board, player) {
  const now = running(dimension, board);
  if (now) return { text: T(now.player === player.id ? "refused.riding" : "refused.running") };
  if (ridingIn(player)) return { text: T("refused.riding") };
  const l = find(dimension, board);
  if (!l) return { text: T("refused.no_lists", MIN_LENGTH) };
  if (!longEnough(l)) return { text: count(l) < MIN_LENGTH ? T("refused.short", count(l), MIN_LENGTH) : T("refused.long", count(l), MAX_LENGTH) };
  const blocked = obstruction(dimension, l);
  if (blocked) {
    const dx = blocked.x + 0.5 - player.location.x, dz = blocked.z + 0.5 - player.location.z, block = dimension.getBlock(blocked);
    // (die Stelle wie in Java; wer es trotzdem versucht, liest dazu, in welcher Richtung sie liegt: Nicht jeder hat die Koordinaten am Bildschirm an)
    return { at: blocked, text: T("refused.blocked", blocked.x, blocked.y, blocked.z), hint: t(block && !block.isAir && blocked.y >= l.y ? "kaw.tourney.blocked" : "kaw.tourney.hole", rough(dx, dz), direction(dx, dz)) };
  }
  if (!mayRide(player)) return { text: T("refused.today") };
  if (!canAfford(player, FEE)) return { text: T("refused.poor", money(FEE)) };
  ensureRoster(realmsSeen(player));
  return candidates(player).length < ROUNDS ? { text: T("refused.feud") } : undefined;
}
/** Er meldet sich: Startgeld, drei Gegner, der erste reitet ein. Gibt { good, text } zurück. */
export function enlist(dimension, board, player) {
  const no = refusal(dimension, board, player);
  if (no?.hint) actionbar(player, "§c", no.hint);
  if (no) return { good: false, ...no };
  const l = find(dimension, board), id = keyOf(dimension, board), opponents = draw(candidates(player));
  pay(player, FEE, "tourney");
  playerEntry(player);
  rode(player);
  const { x, y, z } = board;
  store.data.running[id] = { id, dim: dimension.id, board: { x, y, z }, player: player.id, name: player.name, opponents, lists: l, round: 0, phase: "enter", timer: 0, pass: 0, sp: 0, sk: 0, pp: -1, pk: -1 };
  save();
  herald(store.data.running[id], T("herald.start", player.name));
  return { good: true, text: T("joined") };
}

// ------------------------------------------------------------------------------------------------ Entscheidungen
const mine = one => riderOf(one.player);
/** Die Tjost ist entschieden: Ruhm, Verkündung, Jubel. */
export function boutOver(one, player, knight, won, judges = false) {
  const foe = opponent(one), me = player ? playerEntry(player) : mine(one), theirs = nameOf(foe, "§e"), name = { text: me?.n ?? one.name };
  if (foe && me) won ? bout(me, foe) : bout(foe, me);
  if (won && one.fallen) herald(one, T("herald.unhorse", name, theirs));
  else if (!won && one.thrown) herald(one, T("herald.unhorse", theirs, name));
  else if (judges) herald(one, T("herald.judges", one.pass + 1, theirs));
  else herald(one, won ? T("herald.won", name, theirs, one.sp, one.sk) : T("herald.won", theirs, name, one.sk, one.sp));
  if (player) {
    title(player, join(won ? "§6" : "§c", T(won ? "victory" : "defeat")), T("score", one.sp, one.sk, nameOf(foe)), { fadeIn: 5, stay: 60, fadeOut: 15 });
    if (won) emit("feat", { player, id: "kingdoms/joust" });
  }
  const c = center(one.lists);
  sound(world.getDimension(one.dim), "kingdomsatwar:entity.ventor.crowd", { ...c, y: c.y + 2 }, { volume: 1.2, pitch: won ? 1.05 : 0.9 });
  if (knight?.isValid && !one.fallen) gesture(knight, won ? "salute" : "cheer");
  Object.assign(one, { won, phase: "result", timer: 0 });
  save();
}
/** Nach der Verkündung: der nächste Gegner – oder das Ende des Turniers. */
export function nextRound(one, player) {
  if (!one.won || one.round >= ROUNDS - 1) return finish(one, player, one.won);
  Object.assign(one, { round: one.round + 1, pass: 0, sp: 0, sk: 0, pp: -1, pk: -1, fallen: false, thrown: false, crossed: false, won: false, phase: "enter", timer: 0 });
  save();
  return undefined;
}
function finish(one, player, champion) {
  const me = mine(one), name = { text: me?.n ?? one.name }, reward = n => player && give(player, n, "tourney");
  if (champion) {
    if (me) me.t++;
    reward(PRIZE);
    if (player) emit("feat", { player, id: "kingdoms/tourney" });
    herald(one, T("herald.champion", name, money(PRIZE)));
    fireworks(one);
  } else if (one.round === ROUNDS - 1) {
    reward(RUNNER_UP);
    herald(one, T("herald.runner_up", name, money(RUNNER_UP)));
  } else herald(one, T("herald.out", name));
  if (player && rankOf(player.id) === 1) emit("feat", { player, id: "kingdoms/first_knight" });
  end(one);
}
/** Er ist fort oder gibt auf: Die Tjost zählt als verloren, das Turnier ist aus. */
export function forfeit(one, player) {
  const foe = opponent(one), me = mine(one);
  if (foe && me && one.phase !== "result") bout(foe, me);
  herald(one, T("herald.forfeit", player?.name ?? one.name));
  end(one);
}
/** Das Turnier bricht ab (Tafel fort, Schranke zerbrochen) – ohne Wertung. `why`: "board" oder "lists" */
export function abort(one, why) {
  herald(one, T(`aborted.${why}`));
  end(one);
}
function end(one) {
  const player = riderIn(one);
  if (player) emit("plain_bar", { player, source: "turnier" });
  dismiss(one);
  forgetLive(one);
  delete store.data.running[one.id];
  save();
}

// ------------------------------------------------------------------------------------------------ Herold, Leiste, Feuerwerk
/** Der Herold ruft aus: an den Reiter und an alle in der Nähe der Schranken. */
export function herald(one, line) {
  const c = center(one.lists);
  for (const player of everyone()) {
    if (player.id === one.player || player.dimension.id === one.dim && Math.hypot(player.location.x - c.x, player.location.y - c.y, player.location.z - c.z) < HERALD_RANGE) tell(player, "§6", TILES.crown, " §e", line);
  }
}
/** Die Leiste oben: Runde, Gang, Punkte und der Gegner, in der Farbe seines Reichs – gefüllt mit dem Anteil des Spielers an den Punkten. */
export function bar(one, player) {
  const text = `${one.round}/${one.pass}/${one.sp}/${one.sk}/${one.phase === "result"}`;
  if (shown.get(one.id) === text && one.timer % 100) return;
  shown.set(one.id, text);
  const foe = opponent(one), realm = foe?.r && realmOf(foe.r);
  emit("plain_bar", { player, source: "turnier", order: 5, content: [TILES.lance, " ", t("kaw.tourney.bar", one.round + 1, one.pass + 1, one.sp, one.sk, nameOf(foe))], color: realm ? barColor(realm) : "yellow",
    share: (one.sp + 1) / (one.sp + one.sk + 2), notches: 0 });
}
const shown = new Map();
const COLORS = [[0xf2c23a, 0xffffff], [0xc0392b, 0xf2c23a], [0x2e5cb8, 0xffffff], [0xffffff, 0xf2c23a], [0x3a9d4f, 0xf2c23a]];
/** Fünf Raketen längs der Schranken, abwechselnd zu beiden Seiten. */
function fireworks(one) {
  const l = one.lists, dimension = world.getDimension(one.dim);
  COLORS.forEach((colors, i) => later(5 + i * 7, () => festival.firework?.(dimension, at(l, l.from + (count(l) + 1) * (i + 1) / (COLORS.length + 1), i % 2 ? 3.5 : -3.5, 0.5), colors, 14 + (i % 2) * 6), "Feuerwerk"));
}
