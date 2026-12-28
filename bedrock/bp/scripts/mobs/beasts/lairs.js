// Wo Mimiken lauern (seit Java 1.1: MimicLairs): Wer unter Tage unterwegs ist, bei dem steht mitunter hinter der nächsten Biegung eine Truhe an der Wand – alle acht Minuten eine; gefunden wird
// davon nicht jede. Sie steht nie dort, wo gerade jemand hinsieht, nicht im Hellen, und nur, wo man auch hinkommt.
import { firm, next, OPPOSITE, SIDES, STEP } from "../../blocks/ground.js";
import { everyoneIn } from "../../core/everyone.js";
import { ownerId } from "../../core/owner.js";
import { reachable } from "../../core/walk.js";
import { dist, yawTo } from "../../core/vec.js";
import { lie } from "../../companions/beasts/mimic.js";
import { shuffled } from "./burrows.js";
import { encounters, floor, Pace, sees } from "./depths.js";

const MIMIC = "kingdomsatwar:mimic";
/** In diesem Umkreis darf noch keine wilde Mimik sein; so weit weg steht sie; so hell darf ihr Platz höchstens sein (in einer erleuchteten Halle steht keine). */
const CROWD = 48, NEAR = 11, FAR = 26, LIGHT = 7, TRIES = 160;
const crowded = (player, crowd) => player.dimension.getEntities({ type: MIMIC, location: player.location, maxDistance: crowd }).some(e => ownerId(e) === undefined);

/** Bekäme es jemand mit, wenn dort eben eine Truhe auftaucht: er selbst oder ein Freund, der anderswohin schaut oder daneben steht? */
const noticed = (player, spot) => everyoneIn(player.dimension.id).some(other => {
  const far = dist(other.location, spot);
  return far < 48 && other.getGameMode() !== "Spectator" && (other.id !== player.id && far < 6 || sees(other, spot));
});
/** Eine Wand, vor der eine Truhe stehen könnte – mit freiem Platz davor (die Seite, auf der sie ist). */
function wall(dimension, spot) {
  const block = dimension.getBlock(spot);
  return shuffled([...SIDES]).find(side => {
    const behind = next(block, side), front = next(block, OPPOSITE[side]);
    return !!behind && firm(behind, OPPOSITE[side]) && !!front?.isAir;
  });
}

/** Stellt eine Mimik als Truhe auf, `near` bis `far` Blöcke von einem Spieler, mit dem Rücken zur Wand; gibt sie zurück (nichts: kein Platz, oder in `crowd` Blöcken Umkreis ist schon eine wilde). */
export function* lurk(player, { crowd = CROWD, near = NEAR, far = FAR } = {}) {
  const { dimension } = player, home = { ...player.location };
  if (crowded(player, crowd)) return undefined;
  const spots = (yield* reachable(dimension, home, { far: 48, limit: 2400 })).filter(({ x, y, z }) => {
    const away = Math.hypot(x + 0.5 - home.x, z + 0.5 - home.z);
    return away >= near && away <= far && Math.abs(y - home.y) <= 7.5;
  });
  let looks = 0;
  for (const spot of shuffled(spots)) {
    if (++looks % 8 === 0) yield;
    if (!player.isValid || player.dimension.id !== dimension.id || looks > TRIES) return undefined;
    const side = floor(dimension, spot) && dimension.getLightLevel(spot) <= LIGHT && !noticed(player, spot) && wall(dimension, spot);
    if (!side) continue;
    const { x, z } = STEP[side], at = { x: spot.x + 0.5, y: spot.y, z: spot.z + 0.5 };
    return crowded(player, crowd) ? undefined : lie(dimension, at, yawTo({ x, z }, { x: 0, z: 0 }));
  }
  return undefined;
}

/** Erst nach zwei Minuten unterwegs, dann alle halbe Minute eins zu sechs, danach fünf Minuten Ruhe: im Mittel alle acht Minuten. */
export const pace = () => new Pace(120, 30, 6, 300);
/** Spieler -> sein Takt (für Proben) */
export const paces = encounters("Mimiken", pace, lurk);
