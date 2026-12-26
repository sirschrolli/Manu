// Bosse in Räumen (Dungeons, Festungen): Wer einen Raum baut, stellt mit startBossRoom einen Boss hinein und hört auf die Ansagen der Bosse – mehr muss
// er nicht wissen. Was der Boss kann, was er fallen lässt und wie seine Leiste aussieht, bringt er selbst mit.
//
//   const boss = startBossRoom("sand_pharaoh", {
//     dimension, at: { x, y, z },            // sein Platz (Füße, Blockmitte)
//     yaw: 90,                               // wohin er blickt
//     box: { min: {x,y,z}, max: {x,y,z} },   // das Innere des Raums: Er verlässt es nicht, und nur wer darin ist, zählt als Gegner
//     id: "gruft_7/ende",                    // woran du ihn wiedererkennst: kommt als `lair` in jeder Ansage zurück
//     health: 1.25, damage: 1.15,            // Faktoren (Stufe, Meisterschaft)
//     monsters: ["kingdomsatwar:scarab", …], // nur für Manuel: was er bei seinen Begegnungen würfelt (sonst Gegner der Gruft)
//   }, spieler);
//
// Manuel („dungeon_master“) erwacht nicht von selbst: Er lacht, sagt den Spielern, dass er wartet, und kämpft, sobald ihn jemand anspricht. Vor einen
// Schlund stellt ihn `placeManuel`, siehe manuel.js.
//
// `spieler`: wer hereinkam (einer, mehrere) – dann erwacht er sofort; ohne: Er schläft, bis jemand nah kommt oder ihn schlägt. Steht unter dieser `id`
// schon einer im Raum, kommt der zurück (und erwacht, wenn `spieler` da ist); so darf man es bei jedem Betreten aufrufen.
//
// Ansagen (core/bus.js), alle mit `id` (Art) und `lair` (deine Kennung): boss_started, boss_phase, boss_defeated { players, at, dimension },
// boss_left { gone } (niemand mehr da), boss_asleep (steht wieder heil an seinem Platz).
import { summonBoss, allBosses, bossOf, definitionOf } from "../core/index.js";

const full = id => (id.includes(":") ? id : `kingdomsatwar:${id}`);
const list = players => (players ? [players].flat() : []);

/** Der Boss, der unter dieser Kennung gerade in seinem Raum steht. */
export const roomBoss = id => allBosses().find(boss => boss.lair === id);

export function startBossRoom(boss, raum, spieler) {
  const { dimension, at, yaw = 0, box, id = `${dimension.id}/${Math.floor(at.x)}/${Math.floor(at.y)}/${Math.floor(at.z)}`, health = 1, damage = 1 } = raum;
  const kind = full(boss), players = list(spieler);
  if (!definitionOf(kind)) throw new Error(`startBossRoom: ${kind} ist kein Boss`);
  let found = roomBoss(id);
  if (!found) {
    found = summonBoss(kind, dimension, at, { home: at, lair: id, yaw, awaken: false, room: box, strength: { health, damage } });
    if (!found) return undefined;
    found.place(at, yaw);
    found.def.settle?.(found, players, raum);
  }
  if (players.length && found.state === "sleep") {
    if (found.def.enter) found.def.enter(found, players, raum);
    else {
      found.awaken();
      found.target = players[0];
    }
  }
  return found;
}

/** Bricht den Kampf ab (niemand lebt mehr im Raum): Er steht sofort geheilt und schlafend an seinem Platz. */
export function resetBossRoom(id) {
  const boss = roomBoss(id);
  if (!boss || boss.state === "sleep" || boss.state === "dying") return boss;
  boss.dismiss();
  boss.place(boss.home);
  boss.reset();
  return boss;
}

/** Nimmt ihn ohne Beute fort (der Dungeon vergeht). */
export const clearBossRoom = id => roomBoss(id)?.leave();
export { bossOf };
