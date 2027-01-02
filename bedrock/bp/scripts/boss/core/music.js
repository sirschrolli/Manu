// Wer welche Kampfmusik hören soll. Das Stück spielt die Umgebung (ambience/): Hier wird nur angesagt, wenn sich für einen Spieler etwas ändert –
// `fight_music { player, theme, stage, boss, won }`. Themen wie in Java: dragon, magic, beast, dark, warrior; Stufe 2 ab der Hälfte des Lebens, und dabei
// bleibt es. Ohne `theme` ist der Kampf für ihn vorbei (`won`: der Boss ist gefallen).
//
// Auch zwei Kämpfe ohne Bossgerüst haben ihre Musik, der gegen den Wilden Jäger und der gegen den Herrscher eines Reichs:
//   accompany(entity, { theme: "dark", range: 48, share: () => 0.7, active: () => true })     solange `active` gilt; `share`: sein Leben
//   finale(entity)                                                                            er ist gefallen: Siegesklang
import { world } from "@minecraft/server";
import { emit, on } from "../../core/bus.js";
import { alive } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { every } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { allBosses } from "./define.js";

const RANGE = 96;
/** So viel weiter weg hört er das laufende Stück noch: An der Grenze soll es nicht kommen und gehen. */
const EDGE = 16;
/** Spieler -> { boss, theme, stage } */
const hearing = new Map();

/** Ein Kampf ohne Bossgerüst, in der Gestalt, die unten gebraucht wird. */
class Guest {
  constructor(entity, { theme, range = 48, share, active = () => true }) {
    Object.assign(this, { entity, id: entity.typeId, range, life: share, active, def: { music: theme }, data: {}, state: "fight", loud: false });
  }
  get barOn() {
    return this.entity.isValid && !!this.active();
  }
  get share() {
    return this.life();
  }
  get dimension() {
    return this.entity.dimension;
  }
  get pos() {
    return this.entity.location;
  }
}
const guests = new Map();
export function accompany(entity, options) {
  guests.set(entity.id, new Guest(entity, options));
}
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => guests.delete(removedEntityId));

/** Alle Kämpfe mit Musik: Sie spielt, solange die Leiste steht, und auch noch, während er seinen Tod ausspielt – erst wenn er liegt, erklingt der Sieg
 *  (in Java bleibt die Leiste so lange). */
const fights = () => [...allBosses(), ...guests.values()].filter(boss => boss.def.music && (boss.barOn || boss.state === "dying"));
const reach = boss => boss.range ?? RANGE;
const far = (boss, player) => (boss.dimension.id === player.dimension.id ? dist(boss.pos, player.location) : Infinity);

every(20, () => {
  for (const guest of guests.values()) if (!guest.barOn) guest.loud = false;                 // der nächste Kampf beginnt wieder leise
  const bosses = fights();
  if (!bosses.length && !hearing.size) return;
  for (const boss of bosses) if (boss.barOn && boss.state !== "awakening" && boss.share < 0.5) boss.loud = true;       // (beim Erwachen füllt sich seine Leiste erst)
  for (const player of everyone()) {
    // Kämpfen zwei, bleibt es beim Stück dessen, mit dem es begann (Java: die erste Leiste) – nach dem Nächsten zu gehen, finge die Musik bei jedem Schritt neu an
    const now = hearing.get(player.id);
    let best = now && bosses.includes(now.boss) && far(now.boss, player) < reach(now.boss) + EDGE ? { boss: now.boss } : undefined;
    if (!best) for (const boss of bosses) {
      const d = far(boss, player);
      if (boss.barOn && d < reach(boss) && (!best || d < best.d)) best = { d, boss };
    }
    const boss = best?.boss, stage = boss?.loud ? 2 : 1, theme = boss && (boss.data.music ?? boss.def.music);      // (`data.music`: neue Gestalt, neues Stück)
    if (now?.boss === boss && now?.stage === stage && now?.theme === theme && boss) continue;
    if (!boss) {
      if (now) {
        hearing.delete(player.id);
        emit("fight_music", { player, theme: undefined, won: false });
      }
      continue;
    }
    hearing.set(player.id, { boss, stage, theme });
    emit("fight_music", { player, theme, stage, boss: boss.entity, id: boss.id });
  }
}, "Kampfmusik");

/** Er ist gefallen: Wer seine Musik hörte, hört den Sieg – wer dabei selbst am Boden liegt, nur die Stille (wie in Java). */
export function finale(entity) {
  guests.delete(entity.id);                                // (im Umfallen ist er noch da: Sonst finge sein Stück über dem Siegesklang noch einmal an)
  for (const player of everyone()) {
    if (hearing.get(player.id)?.boss?.entity?.id !== entity.id) continue;
    // steht noch einer, ist nichts gewonnen: Dessen Stück legt der nächste Takt auf (wie in Java)
    if (fights().some(other => other.entity?.id !== entity.id && other.barOn && far(other, player) < reach(other))) continue;
    hearing.delete(player.id);
    emit("fight_music", { player, theme: undefined, won: alive(player) });
  }
}
on("boss_defeated", ({ boss }) => boss && finale(boss));       // (ohne `boss`: angesagt, ohne dass hier einer kämpfte – Proben, Erzählung)
world.afterEvents.playerLeave.subscribe(event => hearing.delete(event.playerId));
