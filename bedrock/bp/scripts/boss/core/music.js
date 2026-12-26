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

every(20, () => {
  for (const guest of guests.values()) if (!guest.barOn) guest.loud = false;                 // der nächste Kampf beginnt wieder leise
  const bosses = [...allBosses(), ...guests.values()].filter(boss => boss.barOn && boss.def.music);
  if (!bosses.length && !hearing.size) return;
  for (const boss of bosses) if (boss.state !== "awakening" && boss.share < 0.5) boss.loud = true;       // (beim Erwachen füllt sich seine Leiste erst)
  for (const player of everyone()) {
    let best;
    for (const boss of bosses) {
      if (boss.dimension.id !== player.dimension.id) continue;
      const d = dist(boss.pos, player.location);
      if (d < (boss.range ?? RANGE) && (!best || d < best.d)) best = { d, boss };
    }
    const now = hearing.get(player.id), boss = best?.boss, stage = boss?.loud ? 2 : 1, theme = boss && (boss.data.music ?? boss.def.music);      // (`data.music`: neue Gestalt, neues Stück)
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
  for (const player of everyone()) {
    if (hearing.get(player.id)?.boss?.entity?.id !== entity.id) continue;
    hearing.delete(player.id);
    emit("fight_music", { player, theme: undefined, won: alive(player) });
  }
}
on("boss_defeated", ({ boss }) => boss && finale(boss));       // (ohne `boss`: angesagt, ohne dass hier einer kämpfte – Proben, Erzählung)
world.afterEvents.playerLeave.subscribe(event => hearing.delete(event.playerId));
