// Mitstreiter: Wer dem Boss schadet – selbst oder mit seinen Soldaten und Drachen – oder von ihm getroffen wird, kämpft mit. Mit jedem weiteren hält
// er mehr aus (seine Leiste bleibt gleich lang, dafür zählt jeder Treffer weniger).
import { world } from "@minecraft/server";
import { dist } from "../../core/vec.js";
import { actionbar, t } from "../../core/text.js";
import { fighter, isPlayer } from "./foes.js";

/** So viel mehr Leben je weiterem Mitstreiter; mehr als so viele machen ihn nicht noch stärker. */
export const PER_ALLY = 0.35;
export const MAX_PARTY = 8;
/** So weit darf ein Mitstreiter beim Sieg weg sein, um seinen Anteil zu bekommen. */
export const REWARD_RANGE = 160;

/** Der Spieler hinter einem Angriff: er selbst oder der Herr eines Soldaten, Drachen, Wolfs. */
export function owner(entity) {
  if (!entity?.isValid) return undefined;
  if (isPlayer(entity)) return entity;
  const id = entity.getComponent("minecraft:tameable")?.tamedToPlayerId ?? entity.getDynamicProperty("kaw:owner");
  return typeof id === "string" ? world.getAllPlayers().find(p => p.id === id || p.name === id) : undefined;
}

/** Rechnet aus, wie zäh er gegen so viele ist. */
export function rescale(boss, quiet = true) {
  const n = Math.max(1, boss.members.size);
  const more = boss.def.perAlly ?? PER_ALLY;
  const designed = (boss.def.health ?? boss.body.health) * boss.hardness() * (1 + more * (Math.min(MAX_PARTY, n) - 1));
  boss.tough = Math.max(0.05, designed / boss.health.effectiveMax);
  boss.dirty = true;
  if (quiet || n < 2) return;
  for (const player of near(boss)) actionbar(player, "§6", t("message.kingdomsatwar.party.grows", boss.title, n));
}

/** Die Mitstreiter, die noch leben und in der Nähe sind. */
export const near = boss => world.getAllPlayers().filter(p => boss.members.has(p.id) && fighter(p) && p.dimension.id === boss.dimension.id && dist(p.location, boss.pos) <= REWARD_RANGE);
