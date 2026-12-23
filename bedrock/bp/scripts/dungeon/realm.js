// Was in den Welten der Dungeons geschieht, solange jemand darin ist: Räume entstehen und erwachen um die Spieler, Wächter sperren ein, der Abgrund
// speit aus, Spiegelkammern regen sich. Andere Dateien hängen sich hier ein (`onVisit`, `onDungeon`, `onRoom`).
import { world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { alive, hurt } from "../core/combat.js";
import { everyoneIn } from "../core/everyone.js";
import { sound } from "../core/fx.js";
import { every, guard, report } from "../core/time.js";
import { buildAround, lift } from "./construction.js";
import { DungeonRealm, DungeonShape } from "./generated/plan.js";
import { DungeonBuilder } from "./generated/rooms.js";
import { lairTick } from "./lairs.js";
import { wake } from "./mobs.js";
import { byIndex, plays } from "./record.js";
import { THEMES } from "./theme.js";
import { mendHoles } from "./traps.js";
import { hint } from "./words.js";

const visits = [], dungeons = [], rooms = [], strays = [];
/** Alle zehn Ticks je Spieler: fn(dungeon, player). */
export const onVisit = fn => visits.push(fn);
/** Alle zehn Ticks je Dungeon, in dem jemand ist: fn(dungeon, players). */
export const onDungeon = fn => dungeons.push(fn);
/** Alle zehn Ticks je Spieler, der mitspielt, mit dem Raum, in dem er steht: fn(dungeon, player, room). */
export const onRoom = fn => rooms.push(fn);
/** Wer in einer Dungeonwelt steht, aber in keinem Dungeon: fn(player). */
export const onStray = fn => strays.push(fn);
const all = (list, name, ...args) => {
  for (const fn of list) {
    try {
      if (fn(...args) === true) return true;
    } catch (error) {
      report(name, error);
    }
  }
  return false;
};

/** Der Ort, an dem man eine Ebene betritt: oben die Ankunft, sonst neben der Wendeltreppe. */
export function entryOf(dungeon, floor) {
  const { plan, index } = dungeon;
  if (floor <= 0) {
    const { x, y, z } = DungeonBuilder.arrival(index, plan);
    return { x: x + 0.5, y, z: z + 0.5 };
  }
  const entry = plan.entry(floor), { x, y, z } = DungeonRealm.cellCenter(index, floor, entry.i0, entry.j0);
  return { x: x + 0.5, y, z: z + 2.5 };
}

/** Inseln im Abgrund: Wer zwischen ihnen hinabstürzt, den speit der Abgrund am Eingang seiner Ebene wieder aus – verletzt. */
function abyss(dungeon, player) {
  if (player.isOnGround || player.getVelocity().y > -0.4) return false;
  const { plan } = dungeon, below = DungeonRealm.floorOf(player.location.y);
  if (below <= 0 || below > plan.floors) return false;
  const room = DungeonRealm.room(plan, dungeon.index, player.location.x, player.location.y, player.location.z);
  if (room && dungeon.built(room) && player.location.y < DungeonRealm.floorY(room.floor) + room.height) return false;
  player.teleport(entryOf(dungeon, below - 1), { keepVelocity: false });
  hurt(player, 6, undefined, "fall");
  hint(player, "§5", "abyss");
  sound(dungeon.dimension, "WARDEN_SONIC_BOOM", player.location, { volume: 0.4, pitch: 1.6 });
  return true;
}

every(10, () => {
  for (const theme of THEMES) {
    const inside = everyoneIn(theme.world);
    if (!inside.length) continue;
    /** Dungeon -> { people, floors } */
    const visited = new Map();
    for (const player of inside) {
      const dungeon = byIndex(DungeonRealm.index(player.location.x)), playing = plays(player);
      if (!dungeon || dungeon.theme !== theme) {
        if (playing) all(strays, "Verirrte", player);
        continue;
      }
      if (all(visits, "Dungeon betreten", dungeon, player)) continue;
      if (player.location.y < DungeonRealm.VOID_Y) {
        player.teleport(entryOf(dungeon, 0), { keepVelocity: false });
        continue;
      }
      if (playing && dungeon.plan.shape === DungeonShape.ISLANDS && alive(player) && abyss(dungeon, player)) continue;
      const floor = dungeon.floorOf(player.location), entry = visited.get(dungeon) ?? { people: [], floors: new Map() };
      entry.people.push(player);
      if (floor >= 0) entry.floors.set(floor, [...(entry.floors.get(floor) ?? []), player.location]);
      visited.set(dungeon, entry);
      if (!playing || !alive(player)) continue;
      const cell = DungeonRealm.cell(dungeon.index, player.location.x, player.location.z);
      if (floor >= 0 && cell && floor < dungeon.plan.floors) {
        let woken = 0;
        for (let i = -2; i <= 2 && !woken; i++) for (let j = -2; j <= 2 && !woken; j++) {
          const room = dungeon.plan.roomAt(floor, cell[0] + i, cell[1] + j);
          // (nur ein Raum je Blick, damit nicht alle auf einmal erwachen)
          if (room && dungeon.built(room) && (!dungeon.awake(room) || dungeon.data.rest?.[room.id])) {
            wake(dungeon, room);
            woken++;
          }
        }
      }
      const room = dungeon.roomAt(player.location);
      if (!room) continue;
      lift(dungeon, room);
      all(rooms, "Raum", dungeon, player, room);
    }
    for (const [dungeon, { people, floors }] of visited) {
      buildAround(dungeon, floors);
      lairTick(dungeon);
      mendHoles(dungeon);
      all(dungeons, "Dungeon", dungeon, people);
    }
  }
}, "Dungeons");

/** Im Dungeon baut und bricht niemand etwas (außer im Kreativmodus); andere Themen fragen vorher nach. */
export const forbidden = player => plays(player) && THEMES.some(theme => theme.world === player.dimension.id);
world.beforeEvents.playerBreakBlock.subscribe(guard("Dungeon: abbauen", event => {
  if (forbidden(event.player)) event.cancel = true;
}));
answer("may_break", ({ player }) => (forbidden(player) ? false : undefined));
