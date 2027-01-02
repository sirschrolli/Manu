// „Raserei“ macht alle Gegner eines Dungeons ein Viertel schneller, der Verfolger ist drei Zehntel langsamer als seinesgleichen (Java: dauerhafte Zusätze zum Tempo). Das gilt auch noch, wenn sie eine
// Kunst ausgeführt haben oder ihr eigenes Tempo wechseln – und wenn sie neu geladen werden (Nachprüfung vom 27.12.2026: Mit der ersten Kunst waren sie wieder wie alle anderen).
import { summon } from "../dungeon/mobs.js";
import { ARTS, fightOf } from "../mobs/fight.js";
import { probe } from "./lib/probe.js";

const share = mob => {
  const { currentValue, defaultValue } = mob.getComponent("minecraft:movement");
  return Math.round(currentValue / defaultValue * 100) / 100;
};

probe("Dungeon: Tempo der Gegner", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player();
  me.addEffect("resistance", 4000, { amplifier: 4 });
  const spec = { type: "minecraft:husk", at: { x: at.x + 6.5, y: at.y, z: at.z + 0.5 }, yaw: 0, tags: [], factor: { max_health: 1, attack_damage: 1, movement_speed: 1.25 }, armor: 0, worn: {}, name: undefined, data: {} };
  const foe = summon({ dimension }, undefined, spec), seen = [];
  await wait(4);
  const fight = fightOf(foe);
  fight.setStyle({ temper: "RASEND", move: null, tempo: 1 });                            // (kein Temperament, das ihn selbst schneller oder langsamer macht)
  await wait(4);
  seen.push(share(foe));
  fight.start(ARTS.SLAM, me);
  await wait(3);
  seen.push(share(foe));
  for (let i = 0; i < 80 && fight.phase !== "idle"; i++) await wait(2);
  seen.push(share(foe));
  console.warn(`[KAW] TEMPO Raserei: vorher, in der Kunst, danach ${seen}`);
  ok(Math.abs(seen[0] - 1.25) < 0.03 && seen[1] === 0 && Math.abs(seen[2] - 1.25) < 0.03, `Raserei: vorher, in der Kunst, danach ${seen} statt 1.25, 0, 1.25`);
  foe.remove();

  // Der Verfolger kommt schneller, solange man wegsieht, und langsam, wenn man ihn ansieht – beides von seinem eigenen Tempo
  const hunter = dimension.spawnEntity("kingdomsatwar:shade_stalker", { x: at.x + 0.5, y: at.y, z: at.z - 9.5 }), legs = hunter.getComponent("minecraft:movement");
  legs.setCurrentValue(legs.defaultValue * 0.7);                                         // (wie dungeon/curses/haunts.js)
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { rotation: { x: 0, y: 0 } });
  const calm = [0.7, 0.7 * 1.45, 0.7 * 0.45, 0.7 * 1.15 * 1.45, 0.7 * 1.06 * 1.45, 0.7 * 0.92 * 1.45, 0.7 * 1.15 * 0.45, 0.7 * 1.06 * 0.45, 0.7 * 0.92 * 0.45, 0.7 * 1.15, 0.7 * 1.06, 0.7 * 0.92], steps = [];
  for (let i = 0; i < 6; i++) await wait(8), hunter.isValid && steps.push(share(hunter));
  console.warn(`[KAW] TEMPO Verfolger: ${steps}`);
  ok(steps.length === 6 && steps.every(n => n === 0 || calm.some(m => Math.abs(m - n) < 0.02)) && Math.max(...steps) < 1.2, `Verfolger: ${steps}, sein eigenes Tempo (0.7) zählt nicht mit`);
  if (hunter.isValid) hunter.remove();
}, { seconds: 40 });
