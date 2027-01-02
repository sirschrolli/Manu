// Getroffen werden, fallen, lernen: Schild und Panzer, der zweite Atem der Legende, Kampferfahrung und Aufstieg.
import { system, world } from "@minecraft/server";
import { guard as guarded } from "../../core/time.js";
import { afterDamage, onDamage } from "../../core/damage.js";
import { particle, sound } from "../../core/fx.js";
import { emit, on } from "../../core/bus.js";
import { hand } from "../../core/coins.js";
import { t } from "../../core/text.js";
import { chance, dist } from "../../core/vec.js";
import { isBoss } from "../../hero/foes.js";
import { everyFighter, isBarred, fighterOf, setShare, share } from "../fighter.js";
import { allied, alliedEntities, kindOf, sideOf } from "../sides.js";
import { grudge, setTarget } from "./brain.js";
import { cheer, keep, levelOf, lordOf, nameOf, report } from "./men.js";
import { isWomanName } from "./names.js";
import { strike } from "./roster.js";
import { raise } from "../fight.js";
import { HUNGRY_DAMAGE } from "./types.js";
import { LEGEND, MAX_LEVEL, PER_DAMAGE, SECOND_WIND, SHARE, SHARE_RANGE, killXp, levelFor, minLevel, total } from "./veterancy.js";

// ------------------------------------------------------------------------------------------------ Treffer
// Verbündete verletzen einander nicht – auch der Herr trifft seine Leute nicht aus Versehen; wer hungert, schlägt schwächer zu
onDamage("Heer: Freund und Feind", 5, hit => {
  const by = fighterOf(hit.attacker), to = fighterOf(hit.target);
  if (!by && !to || !hit.attacker || hit.attacker.id === hit.target.id) return;
  if (alliedEntities(hit.attacker, hit.target)) hit.cancel = true;
  else if (by?.me?.hu) hit.amount *= HUNGRY_DAMAGE;
});

/** Vor dem Treffer (nach dem Schild, vor der Rüstung): Am Plattenpanzer gleiten viele Pfeile ab. */
export function glance(f, hit) {
  if (f.type.id === "man_at_arms" && (hit.projectile || hit.cause === "projectile")) hit.amount *= 0.7;
}
export function blocked(f) {
  sound(f.entity.dimension, "item.shield.block", f.entity.location, { volume: 1, pitch: 0.8 + Math.random() * 0.4 });
}
const alarms = new Map();
export function hurt(f, hit) {
  const { entity, me, type } = f, foe = hit.attacker;
  voice(f, "hurt");
  if (me.r >= 4 && share(f) < 0.25 && system.currentTick - (f.wind ?? -SECOND_WIND) >= SECOND_WIND) secondWind(f);
  if (hit.projectile && type.shielded && !(f.shield > hit.now) && hit.now >= (f.unshield ?? 0)) raise(f, hit.now, 30);
  if (!foe?.isValid || foe.id === f.id || alliedEntities(foe, entity)) return;
  if (f.side.lord) grudge(f.side.lord, foe, 300);
  // Wer einem Befehl folgt, wehrt sich nur gegen den, der neben ihm steht – und führt den Befehl dann weiter aus (brain.js: resume). Und kein Schwertkämpfer
  // nimmt sich einen Schützen vor, zu dem gerade kein Weg führt
  const from = foe.location, near = dist(from, entity.location) < 4.5, vain = mate => !mate.type.ranged && isBarred(mate, foe.id, from);
  if (!vain(f) && (!f.target || foe.id !== f.target.id && (f.ordered === f.target.id ? near && chance(0.5) : chance(0.35)))) setTarget(f, foe);
  // die Kameraden daneben stehen ihm bei (zu demselben Angreifer höchstens zweimal in der Sekunde gerufen)
  if ((alarms.get(foe.id) ?? -100) > hit.now - 10) return;
  if (alarms.size > 100) alarms.clear();
  alarms.set(foe.id, hit.now);
  for (const mate of everyFighter()) {
    if (!mate.me || mate === f || mate.target || !mate.entity.isValid || !allied(f.side, mate.side) || dist(mate.entity.location, entity.location) > 16 || vain(mate)) continue;
    setTarget(mate, foe);
  }
}
/** Eigene Stimmen: Soldaten grunzen und stöhnen, Soldatinnen haben die Frauenstimme; gesprochen wird nicht. */
function voice(f, what) {
  const id = isWomanName(f.me.name) ? `entity.human_female.${what}` : `entity.soldier.${what}`;
  sound(f.entity.dimension, `kingdomsatwar:${id}`, f.entity.location, { pitch: 0.92 + (f.me.name.length * 37 % 16) / 100 });
}
function secondWind(f) {
  const { entity, me } = f, at = entity.location;
  f.wind = system.currentTick;
  setShare(f, 0.5);
  particle(entity.dimension, "totem_of_undying", { ...at, y: at.y + 1 }, { count: 40, spread: { x: 0.4, y: 0.7, z: 0.4 }, speed: 0.4 });
  sound(entity.dimension, "random.totem", at, { volume: 0.5, pitch: 1.15 });
  report(me, at, ["§6", t("message.kingdomsatwar.soldier.second_wind", nameOf(me))]);
}

/** Andere Regeln, ehe jemand fällt (Gefangenschaft): `fn(soldat, ereignis)` gibt wahr zurück, wenn er nicht einfach tot ist. */
export const lastRites = [];
export function fallen(f, event) {
  const { me, entity } = f;
  if (!entity.isValid) {
    // im selben Augenblick verschwunden: Aus dem Heer ist er trotzdem, und was ihm sein Herr gegeben hat, bekommt der zurück
    const lord = lordOf(me);
    for (const gear of [me.w, me.s]) {
      const stack = lord && gear && gearStack(gear);
      if (stack) hand(lord, stack);
    }
    return strike(me);
  }
  const at = entity.location;
  voice(f, "death");
  // was ihm sein Herr gegeben hat, fällt zu Boden – es sei denn, er wird gefangen und behält es
  if (!lastRites.some(fn => fn(f, event))) for (const gear of [me.w, me.s]) if (gear) dropGear(entity.dimension, at, gear);
  strike(me);
}
import { gearStack } from "./gear.js";
function dropGear(dimension, at, gear) {
  const stack = gearStack(gear);
  if (stack) dimension.spawnItem(stack, { ...at, y: at.y + 0.5 });
}

// ------------------------------------------------------------------------------------------------ Lernen
/** Lohnt dieser Kampf? Monster, Banditen, Krieger, fremde Soldaten, Bosse – nie Freunde, Vieh oder Dorfbewohner. */
function worthy(f, target) {
  const kind = kindOf(target);
  if (target.id === f.id || allied(f.side, sideOf(target))) return false;
  return kind.monster || kind.bandit || kind.realm || kind.soldier || kind.boss || target.id === f.target?.id && kind.player;
}
export function award(f, amount) {
  const { me } = f;
  if (!(amount > 0) || !me || me.x >= total(MAX_LEVEL)) return;
  if (me.r < 4 && f.taught > system.currentTick) amount *= LEGEND;         // eine Legende steht dabei (brain.js)
  f.learned = (f.learned ?? 0) + amount;
  const whole = Math.floor(f.learned);
  if (whole <= 0) return;
  f.learned -= whole;
  const before = levelOf(me), missing = 1 - share(f);
  me.x = Math.min(total(MAX_LEVEL), me.x + whole);
  const after = levelFor(me.x);
  keep(f);
  if (after <= before) return;
  f.fresh = false;
  setShare(f, 1 - missing);
  celebrate(f, before, after);
}
function celebrate(f, from, to) {
  const { entity, me } = f, at = entity.location;
  particle(entity.dimension, "totem_of_undying", { ...at, y: at.y + 1 }, { count: 26, spread: { x: 0.35, y: 0.6, z: 0.35 }, speed: 0.25 });
  sound(entity.dimension, "random.levelup", at, { volume: 0.55, pitch: 1.25 });
  report(me, at, ["§6", t("message.kingdomsatwar.soldier.level_up", nameOf(me), to)]);
  const need = minLevel(me.r + 1);
  if (me.r < 4 && from < need && to >= need) report(me, at, ["§e", t("message.kingdomsatwar.soldier.rank_ready", nameOf(me), t(`soldier.kingdomsatwar.rank.${me.r + 1}`))], { chat: true });
}
afterDamage("Kampferfahrung", ({ attacker, target, amount }) => {
  const f = attacker && fighterOf(attacker);
  if (!f?.me || !(amount > 0) || !worthy(f, target)) return;
  award(f, Math.min(amount, target.getComponent("minecraft:health")?.effectiveMax ?? amount) * PER_DAMAGE);
});
world.afterEvents.entityDie.subscribe(guarded("Sieg", ({ deadEntity, damageSource }) => won(damageSource.damagingEntity, deadEntity, deadEntity?.isValid ? deadEntity.getComponent("minecraft:health")?.effectiveMax : 0)));
// (Bosse spielen ihren Tod aus und gehen dann von selbst; `life`: so viel Leben haben sie in Java)
on("boss_defeated", ({ boss, killer, life }) => won(killer, boss, life));
/** Wer den letzten Hieb tat, lernt am meisten, seine Kameraden ringsum ein wenig. */
function won(victor, deadEntity, life = 20) {
  const f = fighterOf(victor);
  if (!f?.me || !f.entity.isValid || !deadEntity?.isValid || !worthy(f, deadEntity)) return;
  const xp = killXp(life, isBoss(deadEntity));
  award(f, xp);
  for (const mate of everyFighter()) {
    if (mate !== f && mate.me && mate.entity.isValid && allied(f.side, mate.side) && dist(mate.entity.location, f.entity.location) <= SHARE_RANGE) award(mate, xp * SHARE);
  }
  if (chance(0.5)) cheer(f);
  const lord = f.side.lord && world.getEntity(f.side.lord);
  if (lord) emit("soldier_kill", { player: lord, entity: f.entity, victim: deadEntity });
}
