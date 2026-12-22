// Die Zeile des Vampirs über der Schnellleiste: Blut, was gerade gilt (Sonne, Tag, Nacht), der Blutpfad – als Fledermaus, wie lange ihn das Blut noch trägt.
import { world } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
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
const shown = new Set();
every(20, () => {
  for (const player of world.getAllPlayers()) {
    if (!isVampire(player)) {
      if (shown.delete(player.id)) emit("hud_line", { player, source: "vampir" });
      continue;
    }
    shown.add(player.id);
    const points = bloodOf(player), now = phase(player), free = unspent(player);
    const content = isBat(player) ? ["§5", mortal(player) ? hud("bat", clock(remaining(player))) : hud("bat_free")]
      : [points ? "§c" : "§7", hud("blood", points, MAX_BLOOD), " §8· ", ...(mortal(player) && inSun(player) ? ["§6§l", hud("sun"), "§r"] : [now === "day" ? "§6" : "§9", hud(now === "none" ? "timeless" : now)]),
        " §8· §4", pathLine(player), ...(free ? [` §6+${free}`] : [])];
    emit("hud_line", { player, source: "vampir", content, order: 40 });
  }
}, "Vampir: Anzeige");
