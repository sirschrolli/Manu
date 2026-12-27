// Bosse anmelden und die laufenden kennen. defineBoss(id, { … }) – alle Felder stehen in boss/README.md.
import { world } from "@minecraft/server";
import { emit, on } from "../../core/bus.js";
import { everyHit } from "../../core/combat.js";
import { kind } from "../../core/kinds.js";
import { report, soon } from "../../core/time.js";
import { showBar } from "./bar.js";
import { Boss } from "./boss.js";
import { stay } from "./parting.js";
import { rescale } from "./party.js";
import { ousted, settle, together, vacate } from "./seat.js";

const definitions = new Map();
const running = new Map();
/** Hier steht am Wesen, zu welchem Bauwerk es gehört (world/places.js, `populate`). */
const PLACE = "kaw:place";

/** Der Boss zu einem Wesen (oder undefined). */
export const bossOf = entity => (entity?.isValid ? running.get(entity.id) : undefined);
export const allBosses = () => [...running.values()].filter(boss => boss.valid);
export const definitionOf = id => definitions.get(id);

/** Gehört ein Boss, der eben wieder geladen wurde, hier nicht mehr hin (Kampfwelten: arena.js)? */
let astray = () => false;
export const watchStrays = test => void (astray = test);

function take(entity, fresh) {
  if (!entity.isValid || running.has(entity.id)) return running.get(entity.id);
  const def = definitions.get(entity.typeId);
  if (!def) return undefined;
  const boss = new Boss(entity, def);
  running.set(entity.id, boss);
  if (!boss.load()) {
    boss.home = { ...entity.location };
    if (fresh) def.onSpawn?.(boss);
    // Einen Augenblick später steht fest, woher er kommt. Weder von einem Script gerufen (`held`) noch von einem Bauwerk gesetzt: Dann war es ein Ei, das
    // Spielleiter-Menü oder ein Befehl – er ist gerufen, erwacht sofort und bleibt (home.js, `appear`). Wen ein Bauwerk setzt, der hält sich an seine Regeln.
    soon(() => {
      if (!boss.valid || boss.held) return;
      if (fresh && entity.getDynamicProperty(PLACE) === undefined && !def.placed?.(boss)) boss.appear();
      else if (boss.state === "sleep" && def.start !== "sleep") boss.awaken();
    });
    boss.save();
  } else if (!fresh && astray(boss)) soon(() => boss.valid && boss.leave());
  else if (boss.state === "dying") stay(boss);             // (Sieg und Beute stehen noch aus: Er stirbt zu Ende, gleich, wer dort inzwischen aufgestellt wurde)
  else if (boss.lair && !rejoin(boss)) soon(() => boss.valid && boss.leave());
  return boss;
}
/** Wer sonst noch zu seinem Platz gehört und nicht gerade stirbt. */
const rivals = boss => allBosses().filter(other => other !== boss && other.state !== "dying" && together(boss, other));
/** Er kommt aus dem Speicher zurück an seinen Platz. Zwei gibt es dort nie: Gehört der Platz inzwischen einem anderen oder ist er seit einem Sieg leer (seat.js), ist er übrig. Nur wer
 *  noch kämpft, geht dem vor, der seitdem dort aufgestellt wurde und bloß schläft. */
function rejoin(boss) {
  const others = rivals(boss);
  if (others.length ? boss.state === "sleep" || others.some(other => other.state !== "sleep") : ousted(boss)) return false;
  for (const other of others) other.leave();
  settle(boss);
  return true;
}
// Mit ihm ist sein Platz besiegt: Wer dort schon wieder stand, während er noch im Speicher starb, geht mit
on("boss_defeated", ({ boss: entity }) => {
  const boss = entity && running.get(entity.id);
  if (boss?.lair) for (const other of rivals(boss)) other.leave();
});

/** Meldet einen Boss an. */
export function defineBoss(id, def) {
  def.id = id;
  def.name ??= `entity.${id}.name`;
  def.attacks ??= [];
  definitions.set(id, def);
  if (def.everyHit) everyHit(id);
  kind(id, {
    every: 1,
    spawn: entity => take(entity, true),
    load: entity => take(entity, false),
    tick(entity) {
      const boss = running.get(entity.id) ?? take(entity, false);
      if (boss && !boss.gone && !boss.think()) running.delete(entity.id);
    },
    // getötet, ohne dass sein Script gefragt wurde (Befehl, Leere): Leiste, Diener und Geschosse müssen trotzdem fort
    die(entity) {
      const boss = running.get(entity.id);
      if (!boss || boss.gone) return;
      boss.gone = true;
      boss.fury?.stop();
      boss.dismiss();
      vacate(boss);
      emit("boss_left", { boss: entity, id: boss.id, gone: true, lair: boss.lair });
    },
  });
  return def;
}
world.afterEvents.entityRemove.subscribe(event => running.delete(event.removedEntityId));

/**
 * Ruft einen Boss herbei. `home`: sein Platz, `lair`: woran er gebunden ist (kommt in den Ansagen zurück), `awaken`: gleich erwachen (sonst schläft er,
 * wenn er das kann), `yaw`: Blickrichtung. `strength`: { health, damage } – Faktoren nur für dieses Wesen, `room`: { min, max } – sein Raum (Ecken in der
 * Welt): Nur wer darin steht, ist sein Gegner. Wer zu diesem `lair` schon da ist, macht ihm Platz (`heir`: nur dieser nicht, er verwandelt sich gerade).
 */
export function summonBoss(id, dimension, at, { home = at, lair, awaken = true, yaw = Math.random() * 360, target, strength, room, heir } = {}) {
  let entity;
  try {
    entity = dimension.spawnEntity(id, at);
  } catch (error) {
    report(`Boss ${id}`, error);
    return undefined;
  }
  const boss = take(entity, true);
  if (!boss) return undefined;
  boss.held = true;
  boss.home = { ...home };
  boss.lair = lair;
  for (const other of rivals(boss)) if (other !== heir) other.leave();
  settle(boss);
  boss.strength = strength;
  boss.room = room;
  boss.yaw = boss.head = yaw;
  if (awaken) boss.awaken(home);
  if (target) boss.target = target;
  boss.save();
  return boss;
}

/**
 * Verwandlung in ein anderes Wesen (zweite Gestalt): Der neue Boss steht an derselben Stelle, kennt dieselben Mitstreiter und Gegner und kämpft gleich
 * weiter – mit vollem Leben oder dem Anteil `share`. `awaken: true` spielt vorher sein Erwachen. Der alte verschwindet ohne Beute.
 */
export function transform(boss, id, { at = boss.pos, share = 1, awaken = false } = {}) {
  const next = summonBoss(id, boss.dimension, at, { home: boss.home, lair: boss.lair, awaken: false, yaw: boss.yaw, heir: boss });
  if (!next) return undefined;
  next.members = new Map(boss.members);
  next.threat = new Map(boss.threat);
  next.data.keep = boss.data.keep;
  next.strength = boss.strength;
  next.room = boss.room;
  next.called = boss.called;
  next.killer = boss.killer;
  emit("boss_transformed", { from: boss.entity, to: next.entity, id });
  boss.leave();
  if (awaken) next.awaken(next.home);
  else {
    next.tough = next.hardness();
    rescale(next);
    showBar(next);
    next.begin();
  }
  if (share < 1) next.health.setCurrentValue(Math.max(1, next.health.effectiveMax * share));
  next.save();
  return next;
}
