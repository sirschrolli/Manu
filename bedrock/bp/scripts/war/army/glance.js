// Wer ist das? Schaut man einen Soldaten an (bis sechzehn Blöcke weit), steht über der Schnellleiste sein Name, seine Stufe und wie weit es noch bis zur
// nächsten ist (Java: client/army/SoldierHud).
import { emit } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { join, t } from "../../core/text.js";
import { every } from "../../core/time.js";
import { everyFighter, fighterOf } from "../fighter.js";
import { levelOf, nameOf } from "./men.js";
import { MAX_LEVEL, progress } from "./veterancy.js";

const RANGE = 16, BAR = 10, LINE = "soldat";
/** Spieler -> was gerade dasteht */
const shown = new Map();
every(10, () => {
  const men = [];
  for (const f of everyFighter()) if (f.me?.t && f.entity.isValid) men.push([f.entity.dimension.id, f.entity.location]);
  for (const player of everyone()) {
    const p = player.location, here = player.dimension.id, near = men.length > 0 && men.some(([world, q]) => world === here && Math.abs(q.x - p.x) < RANGE + 2 && Math.abs(q.z - p.z) < RANGE + 2);
    const seen = near ? fighterOf(player.getEntitiesFromViewDirection({ maxDistance: RANGE, families: ["kaw_soldier"] })[0]?.entity) : undefined, me = seen?.me;
    if (!me?.t) {
      if (shown.delete(player.id)) emit("hud_line", { player, source: LINE });
      continue;
    }
    const level = levelOf(me), full = level >= MAX_LEVEL ? BAR : Math.round(progress(me.x) * BAR), text = `${me.n ?? seen.id}|${level}|${full}`;
    if (shown.get(player.id) === text) continue;
    shown.set(player.id, text);
    emit("hud_line", { player, source: LINE, order: 60, content: [join("§f", nameOf(me), " §7· ", t("soldier.kingdomsatwar.level", level), " ", level >= MAX_LEVEL ? "§6" : "§a", "▌".repeat(full), "§8", "▌".repeat(BAR - full))] });
  }
}, "Soldat im Blick");
