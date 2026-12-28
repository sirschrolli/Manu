// Die Anzeige des Vampirs (VampireHud in Java): Er steigt nicht mehr auf, er lebt vom Blut. Oben links, wo sonst kurz die Heldenstufe erscheint, steht bei ihm immer: die
// Fledermaus, „VAMPIR“, ob ihn der Tag schwächt oder die Nacht stärkt, zwanzig Tropfen (der nächste, der verfliegt, flackert in seinen letzten Sekunden), was das Blut
// gerade bringt, wann der Tropfen verfliegt, als Fledermaus, wie lange es sie noch trägt, und der Blutpfad. Gezeichnet wird sie von tools/kaw/leiste.py, geschickt von
// hero/hud.js, das hier danach fragt. Wer die Anzeigen ausgestellt hat, bekommt alles als Zeile über der Schnellleiste.
import { answer, ask, emit } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { everyone } from "../../core/everyone.js";
import { large, mark } from "../../core/screen.js";
import { decimal, t } from "../../core/text.js";
import { every } from "../../core/time.js";
import { batTicks, isBat } from "./bat.js";
import { bloodDamage, bloodSpeed, drainShare } from "./blood.js";
import { pathLine } from "./path.js";
import { bloodOf, inSun, isVampire, levelOf, MAX_BLOOD, MAX_LEVEL, mortal, nextExpiry, of, phase, total, unspent } from "./state.js";

const hud = (name, ...args) => t(`hud.kingdomsatwar.vampire.${name}`, ...args);
const clock = ticks => `${Math.floor(ticks / 1200)}:${String(Math.floor(ticks / 20) % 60).padStart(2, "0")}`;
/** Wie lange (Ticks) das Blut die Fledermaus noch trägt: Jeder Punkt eine Weile, und derweil verfliegen Punkte wie immer. */
export function remaining(player, now = gameTime()) {
  const own = of(player);
  let points = own.blood.filter(end => end > now), at = Math.max(now, own.bat.drain);
  for (let i = 0; i < 64; i++) {
    points = points.filter(end => end > at);
    if (!points.length) break;
    points.pop();
    at += batTicks(player);
  }
  return at - now;
}
const burns = player => mortal(player) && !player.isSleeping && !of(player).resting && inSun(player);
/** Was gerade gilt: brennt die Sonne, ist es Tag oder Nacht? */
function weather(player) {
  if (burns(player)) return ["§6§l", hud("sun"), "§r"];
  const now = phase(player);
  return [now === "day" ? "§6" : "§9", hud(now === "none" ? "timeless" : now)];
}
const points = player => (unspent(player) ? [` §6+${unspent(player)}`] : []);

/** Wie weit er auf dem Weg zur nächsten Blutstufe ist. */
function path(player) {
  const level = levelOf(player), from = total(level), { essence } = of(player);
  return level >= MAX_LEVEL ? 1 : (essence - from) / (total(level + 1) - from);
}
/** In den letzten fünfzehn Sekunden flackert der Tropfen, der als Nächster verfliegt; so lange zählt die Zeit jede Sekunde, sonst alle fünf (jede Änderung ist eine Nachricht). */
const LAST = 300;
const calmly = ticks => (ticks <= LAST ? ticks : Math.ceil(ticks / 100) * 100);
answer("hero_panel", ({ player }) => {
  if (!isVampire(player)) return undefined;
  const blood = bloodOf(player), left = nextExpiry(player), last = left > 0 && left < LAST, now = phase(player), sun = burns(player), bat = isBat(player), free = unspent(player);
  const way = [pathLine(player), ...(free ? ["  §p", t(free === 1 ? "kaw.hero.hud.point" : "hud.kingdomsatwar.hero.points", free)] : [])];
  const carried = bat && mortal(player) ? remaining(player) : 0;
  // (jede Zeile hat ihre Farbe schon in tools/kaw/leiste.py, `vampire`; hier steht nur, was sich davon abhebt)
  const lines = [
    [sun ? "§6" : "", hud("title")],
    [hud(now === "none" ? "timeless" : now)],
    blood ? [hud("bonus", decimal(bloodDamage(blood), 1), Math.round(100 * bloodSpeed(blood)), Math.round(100 * drainShare(player)))] : ["§7", hud("hungry")],
    left > 0 ? [last ? "§c" : "", hud("fades", clock(calmly(left)))] : [""],
    bat ? [mortal(player) && carried < 200 ? "§c" : "", mortal(player) ? hud("bat", clock(calmly(carried))) : hud("bat_free")] : way,
    bat ? way : [""],
  ];
  return { share: path(player), drops: [last ? blood - 1 : blood, blood], day: now === "day" ? 1 : now === "night" ? 2 : 3, sun, bat, lines };
});

const shown = new Set();
every(20, () => {
  for (const player of everyone()) {
    const vampire = isVampire(player), drawn = ask("hero_bar", { player }, false);
    // Mitten im Bild wie in Java: „DIE SONNE BRENNT!“ (der rote Rand kommt aus events/veil.js)
    mark(player, "kaw:warn", vampire && drawn && burns(player) ? [`w${large(player) ? 1 : 0}`, "§c", hud("sun")] : "");
    if (!vampire || drawn) {
      if (shown.delete(player.id)) emit("hud_line", { player, source: "vampir" });
      continue;
    }
    shown.add(player.id);
    const blood = bloodOf(player);
    const content = isBat(player) ? ["§d", mortal(player) ? hud("bat", clock(remaining(player))) : hud("bat_free")]
      : [blood ? "§c" : "§7", hud("blood", blood, MAX_BLOOD), " §8· ", ...weather(player), " §8· §4", pathLine(player), ...points(player)];
    emit("hud_line", { player, source: "vampir", content, order: 40 });
  }
}, "Vampir: Anzeige");
