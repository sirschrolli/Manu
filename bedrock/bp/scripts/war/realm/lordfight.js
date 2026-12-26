// Der Herrscher eines Reichs ist unter den Kriegern der einzige, gegen den man kämpft wie gegen einen Boss (BossParty in Java): Wer ihm schadet – selbst oder mit
// seinen Soldaten und Drachen – oder von ihm getroffen wird, ist Mitstreiter. Mit jedem weiteren hält er mehr aus (`crowd` in warriors.js), der Anteil, der ihm
// noch bleibt, ändert sich dabei nicht. Fällt er, zählt der Sieg für jeden Mitstreiter, der noch lebt und in der Nähe ist: Was am Boden liegt, gehört dem, der
// ihn zuletzt traf; jeder andere würfelt seine eigene Beute und bekommt sie gleich ins Inventar. Ruht der Kampf fünf Minuten, beginnt er mit neuen Mitstreitern.
//
// Solange er kämpft, sieht jeder in der Nähe seine Leiste (28 Blöcke, wie in Java).
//
// Die Mitstreiter stehen in seinen Angaben (`f.w.m`: Kennungen, `f.w.mt`: wann zuletzt gekämpft wurde) und überstehen so auch einen Neustart des Realms.
import { system } from "@minecraft/server";
import { openGauge } from "../../boss/core/gauge.js";
import { REWARD_RANGE, owner } from "../../boss/core/party.js";
import { roll } from "../../boss/core/reward.js";
import { emit } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { hand } from "../../core/coins.js";
import { alive } from "../../core/combat.js";
import { afterDamage, onDamage } from "../../core/damage.js";
import { everyone } from "../../core/everyone.js";
import { BARS } from "../../data/bars.js";
import { actionbar, t, tell } from "../../core/text.js";
import { dist } from "../../core/vec.js";
import { fighterOf, share } from "../fighter.js";
import { kindOf, outOfPlay } from "../sides.js";
import { chores, deaths, keep } from "./warriors.js";

/** So lange (Ticks) darf der Kampf ruhen; so lange nach seinem letzten Treffer gehört einem die Beute am Boden. */
const FORGET = 6000, RECENT = 100;
const isLord = f => f?.role?.id === "lord" && !!f.w;

/** So weit sieht man seine Leiste, so lange nach dem letzten Treffer bleibt sie noch (Ticks). */
const SEEN = 28, LINGER = 100;
chores.push((f, now) => {
  if (!isLord(f)) return;
  const fights = !!f.target || now - f.lastHurt < LINGER, { entity } = f;
  if (fights && !f.gauge && BARS.realm_lord) {
    f.gauge = openGauge({
      bar: "realm_lord", range: SEEN, life: () => (entity.isValid ? share(f) : 0), at: () => (entity.isValid ? { where: entity.dimension, spot: entity.location } : undefined),
      state: () => ({ rage: f.brave > system.currentTick }),
    });
  } else if (!fights && f.gauge) {
    f.gauge.close();
    f.gauge = undefined;
  }
});

/** Die Mitstreiter, die noch leben und in der Nähe sind. */
export const partners = f => everyone().filter(p => p.isValid && f.w.m?.includes(p.id) && alive(p) && !outOfPlay(p) && p.dimension.id === f.entity.dimension.id && dist(p.location, f.entity.location) <= REWARD_RANGE);

/** Nimmt einen Spieler in den Kampf auf; wahr, wenn er neu dazukam. */
export function join(f, player) {
  if (!player?.isValid || outOfPlay(player) || f.dead || !alive(f.entity)) return false;
  const now = gameTime(), { w } = f;
  if (w.m?.length && now - (w.mt ?? 0) > FORGET) w.m = [];
  w.mt = now;
  if (w.m?.includes(player.id)) return false;
  w.m = [...(w.m ?? []), player.id];
  keep(f);
  f.fresh = false;
  if (w.m.length > 1) for (const mate of partners(f)) actionbar(mate, "§6", t("message.kingdomsatwar.party.grows", f.entity.nameTag, w.m.length));
  return true;
}

/** Er trifft härter als seine Zahlen (die Härte für Bosse, Java: rules/Hardness) – nur Ungeheuer nicht. */
const HARDER = 1.15;
onDamage("Härte des Herrschers", 30, hit => {
  if (hit.attacker && isLord(fighterOf(hit.attacker)) && !kindOf(hit.target).monster) hit.amount *= HARDER;
});

afterDamage("Mitstreiter gegen den Herrscher", hit => {
  if (hit.amount <= 0) return;
  const hurt = fighterOf(hit.target);
  if (isLord(hurt)) {
    const player = owner(hit.attacker);
    if (!player?.isValid) return;
    hurt.struck = { id: player.id, at: hit.now };
    join(hurt, player);
  } else if (hit.target.typeId === "minecraft:player" && hit.attacker) {
    const from = fighterOf(hit.attacker);
    if (isLord(from)) join(from, hit.target);
  }
});

deaths.push((f, by) => {
  if (!isLord(f) || !f.entity.isValid) return;
  f.gauge?.close({ fallen: true });
  const looter = by?.id ?? (f.struck && f.lastHurt - f.struck.at <= RECENT ? f.struck.id : undefined), { entity } = f, name = entity.nameTag;
  for (const player of partners(f)) {
    // (dem, der ihn selbst erschlug, schreibt core/bus.js den Sieg gut)
    if (player.id !== by?.id) emit("enemy_killed", { player, entity, id: entity.typeId, weapon: player.getComponent("minecraft:equippable")?.getEquipment("Mainhand"), boss: true });
    if (player.id === looter) continue;
    const stacks = roll("entities/realm_lord");
    stacks.forEach(stack => hand(player, stack));
    tell(player, "§6", t(stacks.length ? "message.kingdomsatwar.party.loot" : "message.kingdomsatwar.party.victory", name));
  }
});
