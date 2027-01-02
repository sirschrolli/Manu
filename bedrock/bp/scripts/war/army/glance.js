// Wer ist das? Schaut man einen Soldaten an (bis sechzehn Blöcke weit), zeigt ein kleines Schild unter dem Fadenkreuz seinen Namen mit den Rangsternen, seine Stufe
// und wie weit er auf dem Weg zur nächsten ist – die eigenen in Gold, fremde in Weiß (Java: client/army/SoldierHud). Gezeichnet wird es von tools/kaw/mitte.py.
import { world } from "@minecraft/server";
import { everyone } from "../../core/everyone.js";
import { gone, large, mark, marked } from "../../core/screen.js";
import { t } from "../../core/text.js";
import { every } from "../../core/time.js";
import { everyFighter, fighterOf } from "../fighter.js";
import { levelOf, nameOf } from "./men.js";
import { MAX_LEVEL, progress, total } from "./veterancy.js";

const RANGE = 16, FIELD = "kaw:soldat";
/** So viele Prüfungen (Takte zu zehn Ticks) bleibt es stehen, wenn der Blick kurz daneben geht. */
const LINGER = 1;
/** Unter dem Fadenkreuz ist nur für eines Platz (in Java liegt es dann übereinander): Wer gerade jemandem aufhilft, eine Kombo schlägt oder in der Sonne brennt, sieht das. */
const taken = player => ["kaw:hilfe", "kaw:kombo", "kaw:warn"].some(name => marked(player, name));
/** Spieler -> Prüfungen, seit er keinen mehr ansieht */
const shown = new Map();
every(10, () => {
  const men = [];
  for (const f of everyFighter()) if (f.me?.t && f.entity.isValid) men.push([f.entity.dimension.id, f.entity.location]);
  for (const player of everyone()) {
    const p = player.location, here = player.dimension.id, near = men.length > 0 && men.some(([place, q]) => place === here && Math.abs(q.x - p.x) < RANGE + 2 && Math.abs(q.z - p.z) < RANGE + 2);
    const free = near && !taken(player), seen = free ? fighterOf(player.getEntitiesFromViewDirection({ maxDistance: RANGE, families: ["kaw_soldier"] })[0]?.entity) : undefined, me = seen?.me;
    if (!me?.t) {
      const past = shown.get(player.id);
      if (past === undefined) continue;
      if (past < LINGER && !taken(player)) shown.set(player.id, past + 1);
      else shown.delete(player.id), mark(player, FIELD, "");
      continue;
    }
    shown.set(player.id, 0);
    const level = levelOf(me), top = level >= MAX_LEVEL, own = me.o === player.id, xp = Math.floor(me.x);
    mark(player, FIELD, [`s${large(player) ? 1 : 0}${own ? 1 : 0}${gone(top ? 1 : progress(me.x))}`, own ? "§6" : "§f", nameOf(me), "\n§r", t("soldier.kingdomsatwar.level", level),
      "\n§r", ...(own || player.isSneaking ? [top ? String(xp) : `${xp} / ${total(level + 1)}`] : [])]);
  }
}, "Soldat im Blick");
world.afterEvents.playerLeave.subscribe(({ playerId }) => shown.delete(playerId));
