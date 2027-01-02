// Flüche und Segen, die die Gegner ändern: Pfeilfest, Schattenpirscher, Auferstehung, Rachsucht, Totenpriester, Untote Wächter. (Horde, Zähe Brut,
// Raserei, Gepanzerte Feinde und die Wut der Wächter stecken schon in ihrer Beschreibung: mobs.js und generated/rooms.js.)
import { system, world } from "@minecraft/server";
import { answer } from "../../core/bus.js";
import { alive, culprit, heal } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { line, particle, sound } from "../../core/fx.js";
import { every, guard, later } from "../../core/time.js";
import { bossOf } from "../../boss/core/index.js";
import { bane, over } from "../banes.js";
import { DungeonBane } from "../generated/bane.js";
import { noteOf, plain, summon } from "../mobs.js";
import { dungeonOf, visited } from "../record.js";
import { TAG } from "../tags.js";
import { hint } from "../words.js";

const RISEN = "kaw_risen", PRIEST = "kaw_death_priest", FOREVER = 2e7;
const up = (entity, share) => ({ ...entity.location, y: entity.location.y + share * (entity.getHeadLocation().y - entity.location.y + 0.3) });
const foes = (dimension, at, radius) => dimension.getEntities({ location: at, maxDistance: radius, tags: [TAG.mob] });

bane("ARROW_PROOF", { strike({ weak }, hit) {
  if (!hit.projectile || !noteOf(hit.target) || (weak && Math.random() < 0.5)) return;
  hit.cancel = true;
  const { dimension, location } = hit.target;
  system.run(() => sound(dimension, "SHIELD_BLOCK", location, { volume: 0.8, pitch: 1.2 }));
} });
bane("SHADOW_STALKERS", { tick({ player, dungeon }) {
  const { x, y, z } = player.location;
  for (const foe of foes(dungeon.dimension, player.location, 32)) {
    const p = foe.location;
    if ((p.x - x) ** 2 + (p.y - y) ** 2 + (p.z - z) ** 2 > 9) foe.addEffect("invisibility", 30, { showParticles: false });
    else if (foe.getEffect("invisibility")) foe.removeEffect("invisibility");
  }
} });

// ------------------------------------------------------------------------------------------------ Wenn einer fällt
/** Jeder steht einmal wieder auf, mit halbem Leben (Wächter und Spiegelbilder nicht). */
function rise(dungeon, dead) {
  const note = noteOf(dead), at = dead.location, room = dungeon.plan.rooms()[note?.room];
  if (!note?.spec || dead.hasTag(RISEN) || dead.hasTag(TAG.boss) || dead.typeId === "kingdomsatwar:mirror_image") return;
  later(50, () => {
    const base = plain(note.spec), risen = summon(dungeon, room, { ...base, at, yaw: 0, tags: [...base.tags, RISEN] }, { extra: true });
    if (!risen) return;
    // (halbes Leben, sobald das ganze feststeht: Die Härte der Monster kommt erst mit seinem Erscheinen)
    later(6, () => {
      const life = risen.isValid && alive(risen) ? risen.getComponent("minecraft:health") : undefined;
      life?.setCurrentValue(Math.min(life.currentValue, life.effectiveMax * 0.5));
    }, "Halbes Leben");
    particle(dungeon.dimension, "soul", { ...at, y: at.y + 0.8 }, { count: 16, spread: { x: 0.3, y: 0.5, z: 0.3 }, speed: 0.02 });
    sound(dungeon.dimension, "ZOMBIE_VILLAGER_CURE", at, { volume: 0.7, pitch: 0.6 });
  }, "Auferstehung");
}
/** Die anderen im Raum geraten in Raserei. */
function avenge(dungeon, dead) {
  const at = dead.location;
  let any = false;
  for (const other of foes(dungeon.dimension, at, 11)) {
    if (other.id === dead.id || !alive(other) || Math.abs(other.location.y - at.y) > 5) continue;
    for (const [id, most] of [["strength", 2], ["speed", 1]]) other.addEffect(id, FOREVER, { amplifier: Math.min(most, (other.getEffect(id)?.amplifier ?? -1) + 1), showParticles: false });
    particle(dungeon.dimension, "angry_villager", up(other, 1), { count: 3, spread: 0.3 });
    any = true;
  }
  if (!any) return;
  sound(dungeon.dimension, "RAVAGER_ROAR", at, { volume: 0.5, pitch: 1.4 });
  for (const player of dungeon.party) if (Math.hypot(player.location.x - at.x, player.location.z - at.z) < 16) hint(player, "§c", "vengeance");
}
world.afterEvents.entityDie.subscribe(guard("Fluch: Einer fällt", ({ deadEntity: dead, damageSource }) => {
  if (!dead.isValid || !dead.hasTag(TAG.mob)) return;
  const dungeon = dungeonOf(dead);
  if (!dungeon) return;
  if (dungeon.has(DungeonBane.RISEN_DEAD) && culprit(damageSource)?.typeId === "minecraft:player") rise(dungeon, dead);
  if (dungeon.has(DungeonBane.VENGEANCE)) avenge(dungeon, dead);
}));

/** Untote Wächter: Der Wächter jeder Ebene (nicht der Endgegner) steht einmal wieder auf – bevor sein Tod etwas auslöst. */
function rises(target, boss) {
  if (!target.hasTag(TAG.boss) || target.hasTag(RISEN) || !over(target, DungeonBane.UNDEAD_GUARDIANS)) return false;
  const dungeon = dungeonOf(target), floor = +(target.getTags().find(tag => tag.startsWith(TAG.floor)) ?? "").slice(TAG.floor.length);
  if (floor >= dungeon.plan.floors - 1 || (boss && (boss.state !== "fight" || boss.lastStand))) return false;
  system.run(() => {
    if (!target.isValid || target.hasTag(RISEN)) return;
    target.addTag(RISEN);
    const life = target.getComponent("minecraft:health");
    life.setCurrentValue(life.effectiveMax * 0.5);
    particle(dungeon.dimension, "soul", up(target, 0.5), { count: 40, spread: { x: 0.5, y: 0.9, z: 0.5 }, speed: 0.04 });
    particle(dungeon.dimension, "sculk_soul", up(target, 0.8), { count: 12, spread: 0.4, speed: 0.02 });
    sound(dungeon.dimension, "ZOMBIE_VILLAGER_CURE", target.location, { volume: 1.2, pitch: 0.5 });
    for (const player of dungeon.party) hint(player, "§4", "undead_guardian");
  });
  return true;
}
// (Wer am Bossgerüst hängt, hält mehr aus, als seine Leiste sagt: Ob ein Treffer ihn fällt, weiß nur das Gerüst – es fragt, bevor er fällt)
answer("boss_dies", ({ boss }) => rises(boss.entity, boss) || undefined);
onDamage("Untote Wächter", 209, hit => {
  if (hit.amount >= hit.health && !bossOf(hit.target) && rises(hit.target)) hit.cancel = true;
});

// ------------------------------------------------------------------------------------------------ Totenpriester
every(40, () => {
  for (const dungeon of visited()) {
    if (!dungeon.has(DungeonBane.DEATH_PRIEST)) continue;
    const { dimension, party } = dungeon;
    for (const priest of dimension.getEntities({ tags: [PRIEST] })) {
      const at = priest.location;
      if (!alive(priest) || !party.some(p => Math.hypot(p.location.x - at.x, p.location.y - at.y, p.location.z - at.z) < 32)) continue;
      let any = false;
      for (const other of foes(dimension, at, 9)) {
        const life = other.getComponent("minecraft:health");
        if (other.id === priest.id || !alive(other) || life.currentValue >= life.effectiveMax) continue;
        heal(other, 3);
        line(dimension, "minecraft:soul_particle", up(priest, 0.8), up(other, 0.6), 0.5);
        particle(dimension, "heart", up(other, 1));
        any = true;
      }
      if (any) sound(dimension, "EVOKER_CAST_SPELL", at, { volume: 0.6, pitch: 0.7 });
    }
  }
}, "Totenpriester");
