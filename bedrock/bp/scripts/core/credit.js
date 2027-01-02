// Wer an einem Gegner mitgekämpft hat (Java: hero/KillCredit, seit 1.1.2; gewünscht: „wenn Wachen von anderen ein Mob killen, obwohl eine Person auch Schaden gemacht hat,
// bekommt diese keine XP“). Der Sieg gehört jedem, der den Gegner in den letzten zwei Minuten selbst getroffen hat und noch in der Nähe ist, auch wenn eine Wache, ein Soldat, ein
// Mitspieler oder das Feuer den letzten Schlag setzt: volle Heldenerfahrung (hero/level.js), Erfahrung für den Zauberstab, wenn er mit ihm traf (magic/staff.js), und es zählt für
// seine Jagden (story). Wessen Soldaten, Drachen oder Wölfe mitkämpften, der bekommt das Viertel, das ihm auch für deren letzten Schlag zusteht.
//
//   fightersOf(entity)   Spieler, die es selbst trafen (Hand, Pfeil, Zauber)      lordsOf(entity)   deren Getreue es trafen      magesOf(entity)   die es mit ihrem Stab trafen
//   staffHit(entity, player)   sagt magic/staff.js      latestOf(entity)   { player, ago }: wer es zuletzt selbst traf, und vor wie vielen Ticks
//   on("enemy_fought", ({ players, entity, id, life, killer, late }) => …)   einmal je Tod: alle, die mitkämpften, ohne den, dem „enemy_killed“ gilt. `late`: Das Spiel selbst rechnet es
//                                                                            keinem Spieler mehr an (REMEMBERED)
//
// Bei Bossen, die ihren Tod ausspielen (boss/core), und beim Herrscher eines Reichs (`answer("party_boss", …)`) teilt deren eigene Rechnung, wer was bekommt; sie fragt hier nach.
import { system, world } from "@minecraft/server";
import { ask, emit } from "./bus.js";
import { alive, culprit } from "./combat.js";
import { afterDamage } from "./damage.js";
import { owner } from "./owner.js";
import { guard } from "./time.js";
import { dist } from "./vec.js";

/** So lange (Ticks) zählt ein Treffer, und so weit weg darf man beim Tod des Gegners höchstens sein. */
export const MEMORY = 2400, REACH = 128;
/** Was der Befehl /kill oder die Leere holt, hat niemand besiegt. */
const NOBODY = new Set(["selfDestruct", "void"]);
const isPlayer = entity => entity?.typeId === "minecraft:player";
/** Wesen -> { players: Map(Spieler -> wann er zuletzt traf: { own, follower, staff }), lords: Map(Getreuer -> Kennung seines Herrn oder nichts) } */
const fights = new Map();

function note(entity, playerId, how) {
  let fight = fights.get(entity.id);
  if (!fight) fights.set(entity.id, (fight = { players: new Map(), lords: new Map() }));
  const part = fight.players.get(playerId);
  if (part) part[how] = system.currentTick;
  else fight.players.set(playerId, { [how]: system.currentTick });
}
/** `player` hat `entity` mit seinem Zauberstab getroffen. */
export const staffHit = (entity, player) => note(entity, player.id, "staff");
afterDamage("Mitgekämpft", ({ target, attacker, amount }) => {
  if (!(amount > 0) || !attacker?.isValid || !target?.isValid || isPlayer(target) || attacker.id === target.id) return;
  if (isPlayer(attacker)) return void note(target, attacker.id, "own");
  // (wem er gehört, fragen wir je Gegner und Getreuen nur einmal: In einer Schlacht fallen viele Hiebe)
  const known = fights.get(target.id)?.lords;
  if (known?.has(attacker.id)) {
    const id = known.get(attacker.id);
    return void (id && note(target, id, "follower"));
  }
  const id = owner(attacker)?.id;
  if (id) note(target, id, "follower");
  fights.get(target.id)?.lords.set(attacker.id, id);
});

function present(entity, how) {
  const fight = fights.get(entity.id), found = [];
  if (!fight) return found;
  const now = system.currentTick, at = entity.location, world_ = entity.dimension.id;
  for (const [id, part] of fight.players) {
    if (part[how] === undefined || now - part[how] > MEMORY) continue;
    const player = world.getEntity(id);
    if (player?.isValid && alive(player) && player.getGameMode() !== "Spectator" && player.dimension.id === world_ && dist(player.location, at) <= REACH) found.push(player);
  }
  return found;
}
export const fightersOf = entity => present(entity, "own");
export const lordsOf = entity => present(entity, "follower");
export const magesOf = entity => present(entity, "staff");
export function latestOf(entity) {
  let last;
  for (const player of fightersOf(entity)) {
    const at = fights.get(entity.id).players.get(player.id).own;
    if (!last || at > last.at) last = { player, at };
  }
  return last && { player: last.player, ago: system.currentTick - last.at };
}
/** So lange (Ticks) weiß das Spiel selbst noch, dass ein Spieler ein Wesen traf: zwanzig Sekunden (in Java nur fünf; hier am 28.12. auf den Tick gemessen, tests/mitgekaempft.js). Fällt es
 *  danach durch einen anderen, gibt es weder Kugeln noch die Beute, die es nur für Spieler gibt. Dann legen craft/wisdom.js und mobs/spoils.js sie hin – vorher käme beides doppelt. Die Beute
 *  fällt mit dem Tod, die Kugeln erst, wenn das Wesen eine Sekunde später vergeht (im 21. Tick): Für sie endet es darum um so viel früher. */
export const REMEMBERED = 400, ORBS_REMEMBERED = REMEMBERED - 21;
/** Zählt dieser Tod überhaupt jemandem außer dem, der ihn herbeiführte? */
export const earned = cause => !NOBODY.has(cause);

world.afterEvents.entityDie.subscribe(guard("Mitgekämpft", ({ deadEntity: entity, damageSource }) => {
  if (!entity.isValid || isPlayer(entity) || !fights.has(entity.id) || !earned(damageSource.cause) || ask("party_boss", { entity }, false)) return;
  const killer = culprit(damageSource), players = fightersOf(entity).filter(player => player.id !== killer?.id);
  if (players.length) emit("enemy_fought", { players, entity, id: entity.typeId, killer, late: !isPlayer(killer) && latestOf(entity).ago >= REMEMBERED });
}));
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => fights.delete(removedEntityId));
