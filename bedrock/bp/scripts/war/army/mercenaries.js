// Söldner: An der Tafel im Söldnerhaus jedes Dorfs warten jeden Morgen bis zu drei Kämpfer auf einen Herrn, fast immer ein Ritter darunter. Die Tafel
// (ein Block mit eigenem Takt) sieht nach, ob ein neuer Tag begonnen hat.
import { system } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { block } from "../../core/components.js";
import { particle } from "../../core/fx.js";
import { book } from "../../core/store.js";
import { chance, dist } from "../../core/vec.js";
import { standNear } from "../../core/walk.js";
import { everyFighter } from "../fighter.js";
import { embody, person } from "./men.js";
import { today } from "./roster.js";
import { HOLD, randomRank, randomType } from "./types.js";
import { minLevel, total } from "./veterancy.js";

const MOST = 3, RADIUS = 16;
/** Ort der Tafel -> { day } */
const boards = book("kaw:boards", () => ({}));
const keyOf = (dimension, { x, y, z }) => `${dimension.id}|${x},${y},${z}`;

/** Die Söldner, die an dieser Tafel warten, die nächsten zuerst. */
export const mercenariesAt = (dimension, at) => [...everyFighter()].filter(f => f.me?.hall && f.entity.isValid && f.entity.dimension.id === dimension.id && dist(f.entity.location, at) <= RADIUS + 4
  && f.me.hall[0] === at.x && f.me.hall[1] === at.y && f.me.hall[2] === at.z).sort((a, b) => dist(a.entity.location, at) - dist(b.entity.location, at));

/** Ein neuer Söldner dieser Art, der an diesem Platz wartet und zur Tafel schaut. */
export function spawnMercenary(dimension, board, spot, type, rank, { arrival = false, village } = {}) {
  const me = person(type, rank), low = total(minLevel(rank));
  me.x = low + Math.floor(Math.random() * Math.max(1, total(minLevel(rank) + 2) - low));
  me.hall = [board.x, board.y, board.z];
  me.m = HOLD;
  me.p = [Math.floor(spot.x), Math.floor(spot.y), Math.floor(spot.z)];
  me.y = Math.round(Math.atan2(spot.x - board.x - 0.5, board.z + 0.5 - spot.z) * 180 / Math.PI);
  if (village) me.guardName = village;
  const f = embody(me, dimension, spot, me.y);
  if (arrival) particle(dimension, "poof", { ...spot, y: spot.y + 0.8 }, { count: 8, spread: { x: 0.3, y: 0.5, z: 0.3 }, speed: 0.02 });
  return f;
}

/** Füllt die Tafel wieder auf drei auf. */
export function refill(dimension, board, { arrival = false, village } = {}) {
  const present = mercenariesAt(dimension, board), taken = present.map(f => f.entity.location);
  let knight = present.some(f => f.me.t === "knight"), came = 0;
  const side = { north: [0, -1], south: [0, 1], east: [1, 0], west: [-1, 0] }[dimension.getBlock(board)?.permutation.getState("minecraft:cardinal_direction")] ?? [0, 1];
  for (let i = present.length; i < MOST; i++) {
    const ahead = { x: board.x + side[0] * 3 + (Math.random() - 0.5) * 5, y: board.y, z: board.z + side[1] * 3 + (Math.random() - 0.5) * 5 };
    const spot = standNear(dimension, ahead, { to: 4, up: 1, down: 1, ok: (x, y, z) => !taken.some(p => Math.hypot(p.x - x - 0.5, p.z - z - 0.5) < 1.5) && Math.abs(x - board.x) + Math.abs(z - board.z) >= 2 });
    if (!spot) break;
    const type = !knight && chance(0.8) ? "knight" : randomType();
    knight ||= type === "knight";
    taken.push(spot);
    if (spawnMercenary(dimension, board, spot, type, randomRank(), { arrival, village })) came++;
  }
  return came;
}

/** Tafel -> { n, t }: wie viele beim vorigen Blick warteten, und wann das war. Von einem Takt zum nächsten vergehen neunzig bis hundertdreißig Ticks. */
const looks = new Map(), SOON = 40, LATE = 200;
/** Ein neuer Tag: neue Söldner. */
export function boardTick(dimension, board) {
  const key = keyOf(dimension, board), known = (boards.data[key] ??= {}), day = today(), now = system.currentTick;
  if (known.day === day) return;
  const first = known.day === undefined, here = mercenariesAt(dimension, board), before = looks.get(key);
  // Eben erst geladen, tickt die Tafel schon, aber die Wartenden von gestern kommen erst ein paar Ticks nach ihrem Land – mit jedem Besuch wären es drei mehr (auch die Java-Mod
  // wartet auf sie). Wer fehlt, muss darum auch beim nächsten Blick noch fehlen. Bis 1.0.10 kamen wirklich immer mehr: Wer zu viel ist, zieht weiter
  if (!first && here.length < MOST && !(before?.n === here.length && now - before.t >= SOON && now - before.t <= LATE)) return void looks.set(key, { n: here.length, t: now });
  looks.delete(key);
  for (const f of here.slice(MOST)) f.entity.remove();
  known.day = day;
  boards.touch();
  refill(dimension, board, { arrival: !first, village: String(ask("village_name", { dimension, at: board }, "")) || undefined });
}
block("kingdomsatwar:war_board", {
  onTick: ({ block: b, dimension }) => boardTick(dimension, b.location),
  onBreak: ({ dimension, block: b }) => {
    delete boards.data[keyOf(dimension, b.location)];
    boards.touch();
  },
});
