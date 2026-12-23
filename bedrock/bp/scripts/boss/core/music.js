// Wer welche Kampfmusik hören soll. Das Stück spielt die Umgebung (ambience/): Hier wird nur angesagt, wenn sich für einen Spieler etwas ändert –
// `fight_music { player, theme, stage, boss, won }`. Themen wie in Java: dragon, magic, beast, dark, warrior; Stufe 2 ab der Hälfte des Lebens, und dabei
// bleibt es. Ohne `theme` ist der Kampf für ihn vorbei (`won`: der Boss ist gefallen).
import { world } from "@minecraft/server";
import { emit, on } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { every } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { allBosses } from "./define.js";

const RANGE = 96;
/** Spieler -> { boss, theme, stage } */
const hearing = new Map();

every(20, () => {
  const bosses = allBosses().filter(boss => boss.barOn && boss.def.music);
  if (!bosses.length && !hearing.size) return;
  for (const boss of bosses) if (boss.state !== "awakening" && boss.share < 0.5) boss.loud = true;       // (beim Erwachen füllt sich seine Leiste erst)
  for (const player of everyone()) {
    let best;
    for (const boss of bosses) {
      if (boss.dimension.id !== player.dimension.id) continue;
      const d = dist(boss.pos, player.location);
      if (d < RANGE && (!best || d < best.d)) best = { d, boss };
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

on("boss_defeated", ({ boss }) => {
  if (!boss) return;                                       // angesagt, ohne dass hier einer kämpfte (Proben, Erzählung)
  for (const player of everyone()) {
    if (hearing.get(player.id)?.boss?.entity?.id !== boss.id) continue;
    hearing.delete(player.id);
    emit("fight_music", { player, theme: undefined, won: true });
  }
});
world.afterEvents.playerLeave.subscribe(event => hearing.delete(event.playerId));
