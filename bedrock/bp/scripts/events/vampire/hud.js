// Die Anzeige des Vampirs: Er steigt nicht mehr auf, er lebt vom Blut. Wo sonst die Heldenstufe steht, hat er seine eigene Tafel (hero/hud.js fragt danach): die
// Fledermaus, zwanzig Tropfen, was gerade gilt (Sonne, Tag, Nacht) und freie Punkte des Blutpfads. Als Fledermaus sagt eine Zeile, wie lange ihn das Blut noch
// trägt. Wer die Tafel ausgestellt hat, bekommt alles als Zeile über der Schnellleiste.
import { answer, ask, emit } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { everyone } from "../../core/everyone.js";
import { t } from "../../core/text.js";
import { every } from "../../core/time.js";
import { batTicks, isBat } from "./bat.js";
import { pathLine } from "./path.js";
import { bloodOf, inSun, isVampire, MAX_BLOOD, mortal, of, phase, unspent } from "./state.js";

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
/** Was gerade gilt: brennt die Sonne, ist es Tag oder Nacht? */
function weather(player) {
  if (mortal(player) && inSun(player)) return ["§6§l", hud("sun"), "§r"];
  const now = phase(player);
  return [now === "day" ? "§6" : "§9", hud(now === "none" ? "timeless" : now)];
}
const points = player => (unspent(player) ? [` §6+${unspent(player)}`] : []);
answer("hero_panel", ({ player }) => {
  if (!isVampire(player)) return undefined;
  const blood = bloodOf(player);
  return { share: blood / MAX_BLOOD, count: blood, text: [...weather(player), ...points(player)] };
});

const shown = new Set();
every(20, () => {
  for (const player of everyone()) {
    const bat = isVampire(player) && isBat(player), line = bat || (isVampire(player) && !ask("hero_bar", { player }, false));
    if (!line) {
      if (shown.delete(player.id)) emit("hud_line", { player, source: "vampir" });
      continue;
    }
    shown.add(player.id);
    const blood = bloodOf(player);
    const content = bat ? ["§d", mortal(player) ? hud("bat", clock(remaining(player))) : hud("bat_free")]
      : [blood ? "§c" : "§7", hud("blood", blood, MAX_BLOOD), " §8· ", ...weather(player), " §8· §4", pathLine(player), ...points(player)];
    emit("hud_line", { player, source: "vampir", content, order: 40 });
  }
}, "Vampir: Anzeige");
