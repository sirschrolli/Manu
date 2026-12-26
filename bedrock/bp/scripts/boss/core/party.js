// Mitstreiter: Wer dem Boss schadet – selbst oder mit seinen Soldaten und Drachen – oder von ihm getroffen wird, kämpft mit. Mit jedem weiteren hält
// er mehr aus (seine Leiste bleibt gleich lang, dafür zählt jeder Treffer weniger).
import { everyone } from "../../core/everyone.js";
import { owner as ownerOf } from "../../core/owner.js";
import { actionbar, t } from "../../core/text.js";
import { dist } from "../../core/vec.js";
import { fighter, isPlayer } from "./foes.js";

/** So viel mehr Leben je weiterem Mitstreiter; mehr als so viele machen ihn nicht noch stärker. */
export const PER_ALLY = 0.35;
export const MAX_PARTY = 8;
/** So weit darf ein Mitstreiter beim Sieg weg sein, um seinen Anteil zu bekommen. */
export const REWARD_RANGE = 160;

/** Der Spieler hinter einem Angriff: er selbst oder der Herr eines Soldaten, Drachen, Wolfs. */
export const owner = entity => (entity?.isValid && isPlayer(entity) ? entity : ownerOf(entity));

/** Rechnet aus, wie zäh er gegen so viele ist (`boss.data.keep.vigor`: Seine zweite Gestalt hat weniger oder mehr Kraft). */
export function rescale(boss, quiet = true, fighters = boss.members.size) {
  const n = Math.max(1, fighters);
  const more = boss.def.perAlly ?? PER_ALLY;
  const designed = (boss.def.health ?? boss.body.health) * (boss.strength?.health ?? 1) * boss.hardness() * (boss.data.keep?.vigor ?? 1) * (1 + more * (Math.min(MAX_PARTY, n) - 1));
  boss.tough = Math.max(0.05, designed / boss.health.effectiveMax);
  boss.dirty = true;
  if (quiet || n < 2) return;
  for (const player of near(boss)) actionbar(player, "§6", t("message.kingdomsatwar.party.grows", boss.title, n));
}

/** Die Mitstreiter, die noch leben und in der Nähe sind. */
export const near = boss => everyone().filter(p => boss.members.has(p.id) && fighter(p) && p.dimension.id === boss.dimension.id && dist(p.location, boss.pos) <= REWARD_RANGE);
